const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_111";
const MEMBER_UID = "member_222";
const OUTSIDER_UID = "outsider_333";
const HOUSE_ID = "house_abc";
const INVITE_CODE = "K7M4P2";
const NEW_CODE = "R9N3Q5";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const pastTs = (msAgo = 5000) => new Date(Date.now() - msAgo);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

async function seedHousehold(ownerDb, includeMember = false) {
  const created = pastTs(10000);
  const batch = ownerDb.batch();
  batch.set(ownerDb.collection("households").doc(HOUSE_ID), {
    name: "Ev Kahve Barı",
    inviteCode: INVITE_CODE,
    memberIds: includeMember ? [OWNER_UID, MEMBER_UID] : [OWNER_UID],
    blockedIds: [],
    ownerId: OWNER_UID,
    createdAt: created,
    updatedAt: created,
  });
  batch.set(ownerDb.collection("inviteCodes").doc(INVITE_CODE), {
    householdId: HOUSE_ID,
    householdName: "Ev Kahve Barı",
    createdBy: OWNER_UID,
    createdAt: created,
  });
  batch.set(
    ownerDb.collection("households").doc(HOUSE_ID).collection("members").doc(OWNER_UID),
    {
      uid: OWNER_UID,
      displayName: "Barista A",
      joinedAt: created,
    }
  );
  if (includeMember) {
    batch.set(
      ownerDb.collection("households").doc(HOUSE_ID).collection("members").doc(MEMBER_UID),
      {
        uid: MEMBER_UID,
        displayName: "Barista B",
        joinedAt: created,
      }
    );
  }
  await batch.commit();
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(OWNER_UID).get());
  await assertFails(unauth.collection("inviteCodes").doc(INVITE_CODE).get());
  await assertFails(unauth.collection("households").doc(HOUSE_ID).get());
  await assertFails(unauth.collection("households").where("memberIds", "array-contains", OWNER_UID).get());
});

test("User profile PII is strictly isolated to owner", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const now = pastTs();

  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).set({
      uid: OWNER_UID,
      displayName: "Barista A",
      email: "a@example.com",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(ownerDb.collection("users").doc(OWNER_UID).get());
  await assertFails(outsiderDb.collection("users").doc(OWNER_UID).get());
  await assertFails(ownerDb.collection("users").get());
  await assertFails(
    ownerDb.collection("users").doc(OWNER_UID).update({
      activeHouseholdId: HOUSE_ID,
      updatedAt: new Date(Date.now() + 60000), // future timestamp rejected
    })
  );
});

test("Household creation, invite code lookup, and enumeration block", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();

  await assertSucceeds(seedHousehold(ownerDb, false));

  // Single-doc invite lookup allowed, list denied
  await assertSucceeds(memberDb.collection("inviteCodes").doc(INVITE_CODE).get());
  await assertFails(memberDb.collection("inviteCodes").get());

  // Unfiltered household list denied; member-scoped query allowed for owner only
  await assertFails(memberDb.collection("households").get());
  await assertFails(memberDb.collection("households").doc(HOUSE_ID).get());
  await assertSucceeds(
    ownerDb.collection("households").where("memberIds", "array-contains", OWNER_UID).get()
  );
});

test("Member can join via valid invite code, cannot join once blocked", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await seedHousehold(ctx.firestore(), false);
  });

  // Member joins atomically
  const joinBatch = memberDb.batch();
  joinBatch.update(memberDb.collection("households").doc(HOUSE_ID), {
    memberIds: [OWNER_UID, MEMBER_UID],
    updatedAt: pastTs(1000),
  });
  joinBatch.set(
    memberDb.collection("households").doc(HOUSE_ID).collection("members").doc(MEMBER_UID),
    {
      uid: MEMBER_UID,
      displayName: "Barista B",
      joinedAt: pastTs(1000),
    }
  );
  await assertSucceeds(joinBatch.commit());

  // Owner removes member WITHOUT blocking (member can rejoin later)
  const removeOnlyBatch = ownerDb.batch();
  removeOnlyBatch.update(ownerDb.collection("households").doc(HOUSE_ID), {
    memberIds: [OWNER_UID],
    updatedAt: pastTs(750),
  });
  removeOnlyBatch.delete(
    ownerDb.collection("households").doc(HOUSE_ID).collection("members").doc(MEMBER_UID)
  );
  await assertSucceeds(removeOnlyBatch.commit());

  // Removed (non-blocked) member CAN rejoin atomically
  const rejoinBatch = memberDb.batch();
  rejoinBatch.update(memberDb.collection("households").doc(HOUSE_ID), {
    memberIds: [OWNER_UID, MEMBER_UID],
    updatedAt: pastTs(600),
  });
  rejoinBatch.set(
    memberDb.collection("households").doc(HOUSE_ID).collection("members").doc(MEMBER_UID),
    {
      uid: MEMBER_UID,
      displayName: "Barista B",
      joinedAt: pastTs(600),
    }
  );
  await assertSucceeds(rejoinBatch.commit());

  // Owner removes & blocks member
  const blockBatch = ownerDb.batch();
  blockBatch.update(ownerDb.collection("households").doc(HOUSE_ID), {
    memberIds: [OWNER_UID],
    blockedIds: [MEMBER_UID],
    updatedAt: pastTs(500),
  });
  blockBatch.delete(
    ownerDb.collection("households").doc(HOUSE_ID).collection("members").doc(MEMBER_UID)
  );
  await assertSucceeds(blockBatch.commit());

  // Blocked member cannot re-join
  await assertFails(
    memberDb.collection("households").doc(HOUSE_ID).update({
      memberIds: [OWNER_UID, MEMBER_UID],
      updatedAt: pastTs(100),
    })
  );

  // Outsider cannot sneak in someone else
  await assertFails(
    outsiderDb.collection("households").doc(HOUSE_ID).update({
      memberIds: [OWNER_UID, MEMBER_UID],
      updatedAt: pastTs(100),
    })
  );
});

test("Owner can rotate invite code; non-owner cannot", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await seedHousehold(ctx.firestore(), true);
  });

  // Non-owner cannot rotate
  await assertFails(
    memberDb.collection("households").doc(HOUSE_ID).update({
      inviteCode: NEW_CODE,
      updatedAt: pastTs(500),
    })
  );

  // Owner rotates invite code
  const rotate = ownerDb.batch();
  rotate.delete(ownerDb.collection("inviteCodes").doc(INVITE_CODE));
  rotate.set(ownerDb.collection("inviteCodes").doc(NEW_CODE), {
    householdId: HOUSE_ID,
    householdName: "Ev Kahve Barı",
    createdBy: OWNER_UID,
    createdAt: pastTs(500),
  });
  rotate.update(ownerDb.collection("households").doc(HOUSE_ID), {
    inviteCode: NEW_CODE,
    updatedAt: pastTs(500),
  });
  await assertSucceeds(rotate.commit());
});

test("Stations, non-deletable beans, and brew logs ownership / sweet spot rules", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const created = pastTs(8000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await seedHousehold(ctx.firestore(), true);
  });

  const stationRef = ownerDb.collection("households").doc(HOUSE_ID).collection("stations").doc("st_1");
  const beanRef = ownerDb.collection("households").doc(HOUSE_ID).collection("beans").doc("bn_1");
  const logRef = ownerDb.collection("households").doc(HOUSE_ID).collection("brewLogs").doc("lg_1");

  // Create station with optional grinderCalibrationNote
  await assertSucceeds(
    stationRef.set({
      name: "Mutfak Barı",
      method: "ESPRESSO",
      machineName: "Makine",
      grinderName: "Değirmen",
      grindUnit: "click",
      shotCount: 0,
      maintenanceThreshold: 50,
      grinderCalibrationNote: "Zero at touch; 0.07mm per click.",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject oversized grinderCalibrationNote
  await assertFails(
    stationRef.update({
      grinderCalibrationNote: "x".repeat(1201),
      updatedAt: pastTs(4500),
    })
  );

  // Maintenance counter undo (restore previous count without touching lastCleanedAt)
  await assertSucceeds(
    memberDb.collection("households").doc(HOUSE_ID).collection("stations").doc("st_1").update({
      shotCount: 14,
      updatedAt: pastTs(4200),
    })
  );

  // Create bean with origin metadata & PerkUp aroma notes (NO id field)
  await assertSucceeds(
    beanRef.set({
      name: "Etiyopya Yıkanmış",
      roaster: "Kavurucu A",
      method: "ESPRESSO",
      stationId: "st_1",
      roastDate: "2026-12-10",
      initialWeightG: 250,
      remainingWeightG: 250,
      degassingDays: 4,
      expectedTastingNotes: ["fruity", "sweet", "Bergamot", "Limon Çiçeği", "Şeftali"],
      region: "Yirgacheffe",
      variety: "Heirloom",
      process: "Yıkanmış",
      altitude: "1800–2100 m",
      restockCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Update origin metadata works
  await assertSucceeds(
    beanRef.update({
      region: "Oromia",
      variety: "Kurume",
      process: "Naturel",
      altitude: "2050 m",
      updatedAt: pastTs(4000),
    })
  );

  // Reject oversize altitude or >12 tasting notes
  await assertFails(
    beanRef.update({
      altitude: "1".repeat(45),
      updatedAt: pastTs(3500),
    })
  );
  await assertFails(
    beanRef.update({
      expectedTastingNotes: Array.from({ length: 13 }, (_, i) => `n${i}`),
      updatedAt: pastTs(3500),
    })
  );

  // Outsider cannot delete bean; household member can delete a bean
  await assertFails(
    outsiderDb.collection("households").doc(HOUSE_ID).collection("beans").doc("bn_1").delete()
  );
  await assertSucceeds(
    memberDb.collection("households").doc(HOUSE_ID).collection("beans").doc("bn_temp").set({
      name: "Yanlış Çekirdek",
      roaster: "Test",
      method: "ESPRESSO",
      roastDate: "2026-12-10",
      initialWeightG: 250,
      remainingWeightG: 250,
      degassingDays: 4,
      expectedTastingNotes: [],
      restockCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    memberDb.collection("households").doc(HOUSE_ID).collection("beans").doc("bn_temp").delete()
  );

  // Restock bean works
  await assertSucceeds(
    memberDb.collection("households").doc(HOUSE_ID).collection("beans").doc("bn_1").update({
      initialWeightG: 250,
      remainingWeightG: 482,
      roastDate: "2026-12-18",
      restockCount: 1,
      updatedAt: pastTs(3000),
    })
  );

  // Reject ghost field / id field on create
  await assertFails(
    ownerDb.collection("households").doc(HOUSE_ID).collection("beans").doc("bn_bad").set({
      id: "bn_bad",
      name: "Bad",
      roaster: "Bad",
      method: "ESPRESSO",
      roastDate: "2026-12-10",
      initialWeightG: 250,
      remainingWeightG: 250,
      degassingDays: 4,
      expectedTastingNotes: [],
      restockCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Create brew log by owner with optional brew details
  await assertSucceeds(
    logRef.set({
      userId: OWNER_UID,
      brewerName: "Barista A",
      beanId: "bn_1",
      stationId: "st_1",
      isPinnedSweetSpot: false,
      doseG: 18.0,
      yieldG: 36.0,
      timeSeconds: 28,
      grindSetting: 12.0,
      waterTempC: 93.0,
      waterProfile: "65 ppm soft",
      equipmentDetail: "18g VST basket",
      tdsPercent: 9.8,
      tastingNotes: ["sweet", "balanced"],
      rating: 5,
      notes: "Çok dengeli aktı",
      recommendationKey: "rec_espresso_sweet_spot",
      recommendation: "Harika denge!",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject out-of-bounds brew details
  await assertFails(
    logRef.update({
      tdsPercent: 30.0,
      updatedAt: pastTs(1500),
    })
  );
  await assertFails(
    logRef.update({
      waterProfile: "w".repeat(121),
      updatedAt: pastTs(1500),
    })
  );
  await assertFails(
    logRef.update({
      equipmentDetail: "e".repeat(121),
      updatedAt: pastTs(1500),
    })
  );

  // Member can read shared brew logs & pin Sweet Spot
  await assertSucceeds(
    memberDb.collection("households").doc(HOUSE_ID).collection("brewLogs").get()
  );
  await assertSucceeds(
    memberDb.collection("households").doc(HOUSE_ID).collection("brewLogs").doc("lg_1").update({
      isPinnedSweetSpot: true,
      updatedAt: pastTs(1000),
    })
  );

  // Member CANNOT edit owner's notes/rating or delete owner's log
  await assertFails(
    memberDb.collection("households").doc(HOUSE_ID).collection("brewLogs").doc("lg_1").update({
      rating: 1,
      updatedAt: pastTs(500),
    })
  );
  await assertFails(
    memberDb.collection("households").doc(HOUSE_ID).collection("brewLogs").doc("lg_1").delete()
  );

  // Outsider cannot read anything inside household
  await assertFails(
    outsiderDb.collection("households").doc(HOUSE_ID).collection("brewLogs").get()
  );

  // Owner can edit & delete own log
  await assertSucceeds(
    logRef.update({
      notes: "Güncellenmiş not",
      rating: 4,
      updatedAt: pastTs(200),
    })
  );
  await assertSucceeds(logRef.delete());
});

test("Owner can atomically delete entire household including beans and member logs; non-owner cannot", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const created = pastTs(8000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await seedHousehold(db, true);
    await db.collection("households").doc(HOUSE_ID).collection("stations").doc("st_1").set({
      name: "Mutfak",
      method: "ESPRESSO",
      machineName: "Makine",
      grinderName: "Değirmen",
      grindUnit: "click",
      shotCount: 1,
      maintenanceThreshold: 50,
      createdAt: created,
      updatedAt: created,
    });
    await db.collection("households").doc(HOUSE_ID).collection("beans").doc("bn_1").set({
      name: "Etiyopya",
      roaster: "Kavurucu",
      method: "ESPRESSO",
      roastDate: "2026-12-10",
      initialWeightG: 250,
      remainingWeightG: 232,
      degassingDays: 4,
      expectedTastingNotes: ["sweet"],
      restockCount: 0,
      createdAt: created,
      updatedAt: created,
    });
    await db.collection("households").doc(HOUSE_ID).collection("brewLogs").doc("lg_member").set({
      userId: MEMBER_UID,
      brewerName: "Barista B",
      beanId: "bn_1",
      stationId: "st_1",
      isPinnedSweetSpot: false,
      doseG: 18,
      yieldG: 36,
      timeSeconds: 28,
      grindSetting: 10,
      tastingNotes: ["sweet"],
      rating: 4,
      notes: "",
      recommendationKey: "rec_espresso_keep",
      recommendation: "İyi",
      createdAt: created,
      updatedAt: created,
    });
  });

  const houseRef = memberDb.collection("households").doc(HOUSE_ID);
  // Non-owner cannot delete household
  await assertFails(houseRef.delete());

  const ownerHouseRef = ownerDb.collection("households").doc(HOUSE_ID);
  // Owner cannot delete member's brew log standalone
  await assertFails(ownerHouseRef.collection("brewLogs").doc("lg_member").delete());

  // Owner CAN atomically delete the entire household, invite code, beans, stations, members, and member brew logs
  const deleteBatch = ownerDb.batch();
  deleteBatch.delete(ownerHouseRef.collection("members").doc(OWNER_UID));
  deleteBatch.delete(ownerHouseRef.collection("members").doc(MEMBER_UID));
  deleteBatch.delete(ownerHouseRef.collection("stations").doc("st_1"));
  deleteBatch.delete(ownerHouseRef.collection("beans").doc("bn_1"));
  deleteBatch.delete(ownerHouseRef.collection("brewLogs").doc("lg_member"));
  deleteBatch.delete(ownerDb.collection("inviteCodes").doc(INVITE_CODE));
  deleteBatch.delete(ownerHouseRef);
  await assertSucceeds(deleteBatch.commit());
});

test("Devices, transient photoRelay, and photoRequests rules enforce household membership and bounds", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const now = pastTs(4000);
  const sampleDataUri = "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD/";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await seedHousehold(ctx.firestore(), true);
  });

  const ownerHouse = ownerDb.collection("households").doc(HOUSE_ID);
  const memberHouse = memberDb.collection("households").doc(HOUSE_ID);
  const outsiderHouse = outsiderDb.collection("households").doc(HOUSE_ID);

  // Device registration
  await assertSucceeds(
    ownerHouse.collection("devices").doc("dev_owner_1").set({
      deviceId: "dev_owner_1",
      uid: OWNER_UID,
      platform: "android",
      lastSeenAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    memberHouse.collection("devices").doc("dev_owner_1").update({
      lastSeenAt: pastTs(1000),
      updatedAt: pastTs(1000),
    })
  );
  await assertSucceeds(
    memberHouse.collection("devices").doc("dev_member_1").set({
      deviceId: "dev_member_1",
      uid: MEMBER_UID,
      platform: "android",
      lastSeenAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    outsiderHouse.collection("devices").doc("dev_out").set({
      deviceId: "dev_out",
      uid: OUTSIDER_UID,
      platform: "android",
      lastSeenAt: now,
      updatedAt: now,
    })
  );

  // Station/Bean with photoId
  await assertSucceeds(
    ownerHouse.collection("stations").doc("st_p").set({
      name: "Bar",
      method: "ESPRESSO",
      machineName: "Makine",
      grinderName: "Değirmen",
      grindUnit: "click",
      shotCount: 0,
      maintenanceThreshold: 50,
      photoId: "ph_station_1",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    ownerHouse.collection("beans").doc("bn_p").set({
      name: "Kenya",
      roaster: "Roaster",
      method: "FILTER",
      roastDate: "2026-12-10",
      initialWeightG: 250,
      remainingWeightG: 250,
      degassingDays: 4,
      expectedTastingNotes: ["fruity"],
      photoId: "ph_bean_1",
      restockCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // PhotoRelay create, ACK update, outsider block, and cleanup delete
  await assertSucceeds(
    ownerHouse.collection("photoRelay").doc("ph_bean_1").set({
      photoId: "ph_bean_1",
      uploaderUid: OWNER_UID,
      uploaderDeviceId: "dev_owner_1",
      dataUri: sampleDataUri,
      targetDeviceIds: ["dev_owner_1", "dev_member_1"],
      ackedDeviceIds: ["dev_owner_1"],
      expiresAtMs: Date.now() + 14 * 86400 * 1000,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(outsiderHouse.collection("photoRelay").doc("ph_bean_1").get());
  await assertFails(
    ownerHouse.collection("photoRelay").doc("ph_bad").set({
      photoId: "ph_bad",
      uploaderUid: OWNER_UID,
      uploaderDeviceId: "dev_owner_1",
      dataUri: "not-a-jpeg-data-uri",
      targetDeviceIds: ["dev_owner_1"],
      ackedDeviceIds: ["dev_owner_1"],
      expiresAtMs: Date.now() + 1000,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    memberHouse.collection("photoRelay").doc("ph_bean_1").update({
      ackedDeviceIds: ["dev_owner_1", "dev_member_1"],
      updatedAt: pastTs(500),
    })
  );
  await assertSucceeds(memberHouse.collection("photoRelay").doc("ph_bean_1").delete());

  // PhotoRequest create, claim lock update, and delete
  await assertSucceeds(
    memberHouse.collection("photoRequests").doc("ph_bean_1").set({
      photoId: "ph_bean_1",
      requesterDeviceIds: ["dev_member_1"],
      status: "PENDING",
      claimDeviceId: "",
      claimExpiresAtMs: 0,
      missingConfirmDeviceIds: [],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    ownerHouse.collection("photoRequests").doc("ph_bean_1").update({
      status: "CLAIMED",
      claimDeviceId: "dev_owner_1",
      claimExpiresAtMs: Date.now() + 120000,
      updatedAt: pastTs(200),
    })
  );
  await assertFails(outsiderHouse.collection("photoRequests").doc("ph_bean_1").get());
  await assertSucceeds(ownerHouse.collection("photoRequests").doc("ph_bean_1").delete());
});

test("Verified app admin has global audit/cleanup and appConfig write access; spoofed or regular users denied", async () => {
  const adminDb = testEnv.authenticatedContext("admin_uid_01", {
    email: "RidvanKuntug@gmail.com",
    email_verified: true,
  }).firestore();
  const spoofedDb = testEnv.authenticatedContext("spoof_uid_02", {
    email: "ridvankuntug@gmail.com",
    email_verified: false,
  }).firestore();
  const userDb = testEnv.authenticatedContext(MEMBER_UID, {
    email: "other@example.com",
    email_verified: true,
  }).firestore();
  const now = pastTs(3000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await seedHousehold(ctx.firestore(), true);
    await ctx.firestore().collection("users").doc(MEMBER_UID).set({
      uid: MEMBER_UID,
      displayName: "Barista B",
      email: "other@example.com",
      createdAt: now,
      updatedAt: now,
    });
  });

  // Verified admin can list global collections and delete orphan invite code
  await assertSucceeds(adminDb.collection("users").get());
  await assertSucceeds(adminDb.collection("inviteCodes").get());
  await assertSucceeds(adminDb.collection("households").get());
  await assertSucceeds(
    adminDb.collection("households").doc(HOUSE_ID).collection("members").get()
  );

  // Regular and unverified spoofed users are denied global lists
  await assertFails(spoofedDb.collection("users").get());
  await assertFails(spoofedDb.collection("inviteCodes").get());
  await assertFails(spoofedDb.collection("households").get());
  await assertFails(userDb.collection("users").get());
  await assertFails(userDb.collection("inviteCodes").get());

  // appConfig/global writable only by verified admin; readable by any signed-in user
  await assertSucceeds(
    adminDb.collection("appConfig").doc("global").set({
      bannerEnabled: true,
      bannerMessage: "Yeni sürüm yayında",
      maintenanceMode: false,
      minRecommendedVersion: "18.0",
      blockedGeminiModels: ["gemini-2.5-flash"],
      updatedBy: "RidvanKuntug@gmail.com",
      updatedAt: now,
    })
  );
  await assertSucceeds(userDb.collection("appConfig").doc("global").get());
  await assertFails(
    userDb.collection("appConfig").doc("global").update({
      bannerEnabled: false,
      updatedAt: pastTs(500),
    })
  );
  await assertFails(
    spoofedDb.collection("appConfig").doc("global").update({
      maintenanceMode: true,
      updatedAt: pastTs(500),
    })
  );

  // Device registration supports optional appVersion
  await assertSucceeds(
    userDb.collection("households").doc(HOUSE_ID).collection("devices").doc("dev_ver_1").set({
      deviceId: "dev_ver_1",
      uid: MEMBER_UID,
      platform: "android",
      appVersion: "18.0",
      lastSeenAt: now,
      updatedAt: now,
    })
  );
});

test("Co-admins, feedback inbox, telemetry, audit logs, and admin edits/invite rotation", async () => {
  const adminDb = testEnv.authenticatedContext("admin_uid_01", {
    email: "RidvanKuntug@gmail.com",
    email_verified: true,
  }).firestore();
  const coAdminDb = testEnv.authenticatedContext("co_admin_99", {
    email: "helper@example.com",
    email_verified: true,
  }).firestore();
  const userDb = testEnv.authenticatedContext(MEMBER_UID, {
    email: "other@example.com",
    email_verified: true,
  }).firestore();
  const now = pastTs(3000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await seedHousehold(ctx.firestore(), true);
    await ctx.firestore().collection("households").doc(HOUSE_ID).collection("beans").doc("bn_1").set({
      name: "Etiyopya",
      roaster: "Kavurucu",
      method: "ESPRESSO",
      roastDate: "2026-12-10",
      initialWeightG: 250,
      remainingWeightG: 200,
      degassingDays: 4,
      expectedTastingNotes: [],
      restockCount: 0,
      createdAt: now,
      updatedAt: now,
    });
  });

  // Feedback: signed-in user can create OPEN feedback, cannot list or update
  await assertSucceeds(
    userDb.collection("appFeedback").doc("fb_1").set({
      userId: MEMBER_UID,
      userName: "Barista B",
      userEmail: "other@example.com",
      category: "BUG",
      message: "Test bug report message",
      status: "OPEN",
      appVersion: "18.0",
      deviceModel: "Pixel 8",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(userDb.collection("appFeedback").get());
  await assertFails(
    userDb.collection("appFeedback").doc("fb_1").update({
      status: "RESOLVED",
      updatedAt: pastTs(500),
    })
  );

  // Admin can list and resolve feedback
  await assertSucceeds(adminDb.collection("appFeedback").get());
  await assertSucceeds(
    adminDb.collection("appFeedback").doc("fb_1").update({
      status: "RESOLVED",
      updatedAt: pastTs(500),
    })
  );

  // Telemetry: signed-in user can create, cannot read/list
  await assertSucceeds(
    userDb.collection("appTelemetry").doc("ev_1").set({
      type: "AI_FALLBACK",
      source: "scan_bean_label",
      provider: "GEMINI",
      modelId: "gemini-3.8-flash",
      fallbackFromModel: "gemini-2.5-flash",
      appVersion: "18.0",
      createdAt: now,
    })
  );
  await assertFails(userDb.collection("appTelemetry").get());
  await assertSucceeds(adminDb.collection("appTelemetry").get());

  // Audit log: only admin can create/read
  await assertFails(
    userDb.collection("adminAuditLogs").doc("au_bad").set({
      actorEmail: "other@example.com",
      action: "TEST",
      target: "x",
      summary: "nope",
      createdAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection("adminAuditLogs").doc("au_1").set({
      actorEmail: "RidvanKuntug@gmail.com",
      action: "SAVE_CONFIG",
      target: "appConfig/global",
      summary: "Updated banner",
      createdAt: now,
    })
  );

  // Co-admin management: primary admin adds co_admin_99, who then gets admin access
  await assertFails(
    userDb.collection("admins").doc(MEMBER_UID).set({
      uid: MEMBER_UID,
      addedBy: "other@example.com",
      createdAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection("admins").doc("co_admin_99").set({
      uid: "co_admin_99",
      email: "helper@example.com",
      displayName: "Helper",
      addedBy: "RidvanKuntug@gmail.com",
      createdAt: now,
    })
  );
  await assertSucceeds(coAdminDb.collection("appFeedback").get());

  // Admin can edit bean & rotate household invite code
  await assertSucceeds(
    adminDb.collection("households").doc(HOUSE_ID).collection("beans").doc("bn_1").update({
      remainingWeightG: 250,
      updatedAt: pastTs(400),
    })
  );
  const rotate = adminDb.batch();
  rotate.delete(adminDb.collection("inviteCodes").doc(INVITE_CODE));
  rotate.set(adminDb.collection("inviteCodes").doc(NEW_CODE), {
    householdId: HOUSE_ID,
    householdName: "Ev Kahve Barı",
    createdBy: "admin_uid_01",
    createdAt: pastTs(300),
  });
  rotate.update(adminDb.collection("households").doc(HOUSE_ID), {
    inviteCode: NEW_CODE,
    updatedAt: pastTs(300),
  });
  await assertSucceeds(rotate.commit());

  // Revoke co-admin
  await assertSucceeds(adminDb.collection("admins").doc("co_admin_99").delete());
  await assertFails(coAdminDb.collection("appFeedback").get());
});

test("SharedBrew snapshots support unlisted get-by-ID, author-only writes, and brewLog share toggling", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const adminDb = testEnv.authenticatedContext("admin_uid_01", {
    email: "RidvanKuntug@gmail.com",
    email_verified: true,
  }).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = pastTs(3000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await seedHousehold(db, true);
    await db.collection("households").doc(HOUSE_ID).collection("stations").doc("st_1").set({
      name: "V60",
      method: "FILTER",
      machineName: "V60",
      grinderName: "C40",
      grindUnit: "click",
      shotCount: 0,
      maintenanceThreshold: 0,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("households").doc(HOUSE_ID).collection("beans").doc("bn_1").set({
      name: "Etiyopya",
      roaster: "Kavurucu",
      method: "FILTER",
      roastDate: "2026-12-10",
      initialWeightG: 250,
      remainingWeightG: 235,
      degassingDays: 4,
      expectedTastingNotes: ["fruity"],
      restockCount: 0,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("households").doc(HOUSE_ID).collection("brewLogs").doc("lg_owner").set({
      userId: OWNER_UID,
      brewerName: "Barista A",
      beanId: "bn_1",
      stationId: "st_1",
      isPinnedSweetSpot: false,
      isShared: false,
      shareId: "",
      doseG: 15,
      yieldG: 240,
      timeSeconds: 165,
      grindSetting: 24,
      tastingNotes: ["balanced"],
      rating: 5,
      notes: "Çiçeksi",
      recommendationKey: "rec_filter_sweet_spot",
      recommendation: "Harika",
      createdAt: now,
      updatedAt: now,
    });
  });

  const shareId = "K7M4P2Q8X3";
  const shareDocRef = ownerDb.collection("sharedBrews").doc(shareId);
  const validSharedPayload = {
    shareId,
    authorUid: OWNER_UID,
    authorName: "Barista A",
    sourceLogId: "lg_owner",
    beanName: "Etiyopya",
    beanRoaster: "Kavurucu",
    beanOriginSummary: "Yirgacheffe",
    method: "FILTER",
    machineName: "V60",
    grinderName: "C40",
    grindUnit: "click",
    doseG: 15.0,
    yieldG: 240.0,
    timeSeconds: 165,
    grindSetting: 24.0,
    waterTempC: 93.0,
    waterProfile: "60 ppm",
    equipmentDetail: "V60-02",
    tdsPercent: 1.35,
    tastingNotes: ["balanced"],
    rating: 5,
    notes: "Çiçeksi",
    isPinnedSweetSpot: false,
    createdAt: now,
    updatedAt: now,
  };

  // Author creates sharedBrew snapshot and marks brewLog shared
  const publishBatch = ownerDb.batch();
  publishBatch.set(shareDocRef, validSharedPayload);
  publishBatch.update(
    ownerDb.collection("households").doc(HOUSE_ID).collection("brewLogs").doc("lg_owner"),
    { isShared: true, shareId, updatedAt: pastTs(1500) }
  );
  await assertSucceeds(publishBatch.commit());

  // Unauthenticated cannot read or write sharedBrews
  await assertFails(unauthDb.collection("sharedBrews").doc(shareId).get());

  // Any signed-in user (even outsider from another household) can get single doc by ID
  await assertSucceeds(outsiderDb.collection("sharedBrews").doc(shareId).get());
  await assertSucceeds(memberDb.collection("sharedBrews").doc(shareId).get());

  // Enumeration (list) is denied for non-admins, allowed for verified admin
  await assertFails(outsiderDb.collection("sharedBrews").get());
  await assertFails(ownerDb.collection("sharedBrews").get());
  await assertSucceeds(adminDb.collection("sharedBrews").get());

  // Another member CANNOT modify owner's brewLog isShared/shareId or sharedBrews doc
  await assertFails(
    memberDb.collection("households").doc(HOUSE_ID).collection("brewLogs").doc("lg_owner").update({
      isShared: false,
      shareId: "",
      updatedAt: pastTs(1000),
    })
  );
  await assertFails(
    outsiderDb.collection("sharedBrews").doc(shareId).update({
      notes: "hacked",
      updatedAt: pastTs(1000),
    })
  );
  await assertFails(outsiderDb.collection("sharedBrews").doc(shareId).delete());

  // Author can update and unshare (delete snapshot + clear brewLog flags)
  await assertSucceeds(
    shareDocRef.update({
      notes: "Güncellenmiş tarif notu",
      updatedAt: pastTs(800),
    })
  );
  const unshareBatch = ownerDb.batch();
  unshareBatch.delete(shareDocRef);
  unshareBatch.update(
    ownerDb.collection("households").doc(HOUSE_ID).collection("brewLogs").doc("lg_owner"),
    { isShared: false, shareId: "", updatedAt: pastTs(400) }
  );
  await assertSucceeds(unshareBatch.commit());
});

test("Shared grinders CRUD, counter sync, reset, outsider denial, and station/brewLog grinderId", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const created = pastTs(9000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await seedHousehold(ctx.firestore(), true);
  });

  const grinderRef = ownerDb.collection("households").doc(HOUSE_ID).collection("grinders").doc("gr_c40");
  const stationV60Ref = ownerDb.collection("households").doc(HOUSE_ID).collection("stations").doc("st_v60");
  const beanRef = ownerDb.collection("households").doc(HOUSE_ID).collection("beans").doc("bn_flt");
  const logRef = ownerDb.collection("households").doc(HOUSE_ID).collection("brewLogs").doc("lg_v60");

  // Create shared grinder by member
  await assertSucceeds(
    memberDb.collection("households").doc(HOUSE_ID).collection("grinders").doc("gr_c40").set({
      name: "Comandante C40",
      grindUnit: "click",
      cleanCount: 0,
      cleanThreshold: 100,
      calibrationNote: "Standard axle, zero at burr lock",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Outsider cannot read, list, write, or delete grinders
  await assertFails(outsiderDb.collection("households").doc(HOUSE_ID).collection("grinders").doc("gr_c40").get());
  await assertFails(outsiderDb.collection("households").doc(HOUSE_ID).collection("grinders").get());
  await assertFails(
    outsiderDb.collection("households").doc(HOUSE_ID).collection("grinders").doc("gr_c40").update({
      cleanCount: 1,
      updatedAt: pastTs(5000),
    })
  );
  await assertFails(outsiderDb.collection("households").doc(HOUSE_ID).collection("grinders").doc("gr_c40").delete());

  // Member can read and list household grinders
  await assertSucceeds(memberDb.collection("households").doc(HOUSE_ID).collection("grinders").get());

  // Invalid unit or oversized calibration note denied
  await assertFails(
    grinderRef.update({
      grindUnit: "invalid_unit",
      updatedAt: pastTs(4500),
    })
  );
  await assertFails(
    grinderRef.update({
      calibrationNote: "x".repeat(1201),
      updatedAt: pastTs(4500),
    })
  );

  // Link station & brewLog with grinderId
  await assertSucceeds(
    stationV60Ref.set({
      name: "V60",
      method: "FILTER",
      machineName: "Hario V60",
      grinderId: "gr_c40",
      grinderName: "Comandante C40",
      grindUnit: "click",
      shotCount: 0,
      maintenanceThreshold: 0,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    beanRef.set({
      name: "Kenya",
      roaster: "Roaster B",
      method: "FILTER",
      stationId: "st_v60",
      roastDate: "2026-12-10",
      initialWeightG: 250,
      remainingWeightG: 250,
      degassingDays: 4,
      expectedTastingNotes: ["fruity"],
      restockCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    logRef.set({
      userId: OWNER_UID,
      brewerName: "Barista A",
      beanId: "bn_flt",
      stationId: "st_v60",
      grinderId: "gr_c40",
      isPinnedSweetSpot: false,
      doseG: 15,
      yieldG: 250,
      timeSeconds: 180,
      grindSetting: 26,
      tastingNotes: ["fruity"],
      rating: 4,
      notes: "Bright cup",
      recommendationKey: "rec_filter_keep",
      recommendation: "Keep",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Increment shared grinder counter
  await assertSucceeds(
    grinderRef.update({
      cleanCount: 1,
      updatedAt: pastTs(4000),
    })
  );

  // Edit shared grinder metadata
  await assertSucceeds(
    grinderRef.update({
      name: "Comandante C40 MK4",
      grindUnit: "click",
      cleanThreshold: 120,
      calibrationNote: "Updated note",
      updatedAt: pastTs(3500),
    })
  );

  // Reset cleaning counter (cleanCount must be 0 when touching lastCleanedAt)
  await assertFails(
    grinderRef.update({
      cleanCount: 1,
      lastCleanedAt: pastTs(3000),
      updatedAt: pastTs(3000),
    })
  );
  await assertSucceeds(
    grinderRef.update({
      cleanCount: 0,
      lastCleanedAt: pastTs(2500),
      updatedAt: pastTs(2500),
    })
  );

  // Member can delete grinder
  await assertSucceeds(
    memberDb.collection("households").doc(HOUSE_ID).collection("grinders").doc("gr_c40").delete()
  );
});


