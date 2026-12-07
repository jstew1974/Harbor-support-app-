const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("mood_entries").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("journal_entries").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("medications").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("dose_logs").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("coping_sessions").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("clinical_assessments").get());
  await assertFails(unauthDb.collection("community_posts").where("visibility", "==", "COMMUNITY").get());
});

test("Owner can manage user profile, mood entries, journal, medications, dose logs, emergency contacts, and coping favorites", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      communityAlias: "QuietWillow42",
      forumReadOnly: false,
      hideTriggerWarnings: true,
      journalLockEnabled: true,
      blockedAliases: [],
      aiName: "Harbor",
      interactionStyle: "Empathetic",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Partial update of AI companion preferences succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      aiName: "Anchor",
      interactionStyle: "Calming",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Partial update of Personal Safety Plan fields succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      safetyWarningSigns: "Tight chest, withdrawing from messages, racing thoughts at night.",
      safetyCalmingSteps: "60-second Box Breathing, cold water on wrists, step onto the porch.",
      safetyDistractions: "Call Maya, listen to rain sounds, walk to the neighborhood park.",
      safetyEnvironmentReminders: "Keep bedroom dim and quiet; keep phone charged with 988 saved.",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("mood_entries").doc("mood_1").set({
      userId: ALICE_UID,
      moodScore: 4,
      energyLevel: 3,
      sleepHours: 7.5,
      emotions: ["Calm", "Hopeful"],
      note: "Morning walk helped.",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("journal_entries").doc("journal_1").set({
      userId: ALICE_UID,
      title: "Evening reflection",
      body: "Felt grounded after breathing exercises.",
      moodTag: "Steady",
      gratitude: "Warm tea and quiet evening.",
      promptUsed: "What helped you feel safe today?",
      promptCategory: "Grounding & Calm",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("medications").doc("med_1").set({
      userId: ALICE_UID,
      name: "Sertraline",
      dosage: "50 mg",
      reminderHour: 8,
      reminderMinute: 30,
      frequency: "Daily",
      instructions: "Take with breakfast",
      active: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("dose_logs").doc("log_1").set({
      userId: ALICE_UID,
      medicationId: "med_1",
      medicationName: "Sertraline",
      dosage: "50 mg",
      status: "TAKEN",
      scheduledTime: "08:30 AM",
      notes: "Taken on time",
      loggedAt: past,
      createdAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("emergency_contacts").doc("contact_1").set({
      userId: ALICE_UID,
      name: "Sam Rivera",
      relationship: "Sister",
      phoneNumber: "555-0192",
      primaryContact: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("coping_favorites").doc("cope_1").set({
      userId: ALICE_UID,
      title: "Box Breathing",
      category: "Breathing",
      steps: "Inhale 4s, hold 4s, exhale 4s, hold 4s.",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("coping_sessions").doc("sess_1").set({
      userId: ALICE_UID,
      strategyId: "box_breathing",
      strategyTitle: "Box Breathing (4-4-4-4)",
      category: "Nervous System Reset",
      durationMinutes: 4,
      reliefRating: 5,
      completedAt: past,
      createdAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("clinical_assessments").doc("phq9_1").set({
      userId: ALICE_UID,
      scaleType: "PHQ9",
      responses: [1, 1, 1, 1, 0, 1, 1, 0, 0],
      totalScore: 6,
      severityBand: "Mild",
      item9Score: 0,
      item9Flagged: false,
      weekLabel: "",
      completedAt: past,
      createdAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("clinical_assessments").doc("gad2_w1").set({
      userId: ALICE_UID,
      scaleType: "GAD2",
      responses: [1, 1],
      totalScore: 2,
      severityBand: "Low / Below threshold",
      item9Score: 0,
      item9Flagged: false,
      weekLabel: "Week 1",
      completedAt: past,
      createdAt: past,
    })
  );

  // List queries and delete succeed on owner subcollections
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("dose_logs").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("medications").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("coping_sessions").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("clinical_assessments").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("clinical_assessments").doc("gad2_w1").delete());
});

test("Cross-user isolation blocks Bob from reading or writing Alice's private data", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("journal_entries").doc("j1").set({
      userId: ALICE_UID,
      title: "Private",
      body: "Confidential thoughts",
      moodTag: "Low",
      gratitude: "",
      promptUsed: "",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("journal_entries").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("journal_entries").doc("j1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("dose_logs").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("coping_sessions").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("clinical_assessments").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("clinical_assessments").doc("ca_hack").set({
      userId: ALICE_UID,
      scaleType: "PHQ9",
      responses: [0, 0, 0, 0, 0, 0, 0, 0, 0],
      totalScore: 0,
      severityBand: "Minimal",
      item9Score: 0,
      item9Flagged: false,
      weekLabel: "",
      completedAt: past,
      createdAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      communityAlias: "QuietWillow42",
      forumReadOnly: false,
      hideTriggerWarnings: true,
      journalLockEnabled: true,
      blockedAliases: [],
      safetyWarningSigns: "Tight chest",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      safetyWarningSigns: "Tampered by Bob",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("medications").doc("m_hack").set({
      userId: ALICE_UID,
      name: "Hijack",
      dosage: "10 mg",
      reminderHour: 9,
      reminderMinute: 0,
      frequency: "Daily",
      instructions: "",
      active: true,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Validation rejects shadow fields, future timestamps, invalid enum values, and @DocumentId leaks", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 2000);
  const future = new Date(Date.now() + 60000);

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("mood_entries").doc("m_future").set({
      userId: ALICE_UID,
      moodScore: 3,
      energyLevel: 3,
      sleepHours: 7,
      emotions: [],
      note: "",
      createdAt: future,
      updatedAt: future,
    })
  );

  // Invalid dose status rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("dose_logs").doc("log_bad").set({
      userId: ALICE_UID,
      medicationId: "med_1",
      medicationName: "Sertraline",
      dosage: "50 mg",
      status: "INVALID_STATUS",
      scheduledTime: "08:30 AM",
      notes: "",
      loggedAt: past,
      createdAt: past,
    })
  );

  // Oversized journal promptCategory rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("journal_entries").doc("j_bad_cat").set({
      userId: ALICE_UID,
      title: "Reflection",
      body: "Testing category length",
      moodTag: "Steady",
      gratitude: "",
      promptUsed: "Prompt",
      promptCategory: "A".repeat(65),
      createdAt: past,
      updatedAt: past,
    })
  );

  // Ghost / shadow field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("medications").doc("med_ghost").set({
      userId: ALICE_UID,
      id: "med_ghost",
      name: "Sertraline",
      dosage: "50 mg",
      reminderHour: 8,
      reminderMinute: 0,
      frequency: "Daily",
      instructions: "",
      active: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Out-of-range coping session duration / relief rating rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("coping_sessions").doc("sess_bad").set({
      userId: ALICE_UID,
      strategyId: "box_breathing",
      strategyTitle: "Box Breathing",
      category: "Nervous System Reset",
      durationMinutes: 0,
      reliefRating: 6,
      completedAt: past,
      createdAt: past,
    })
  );

  // Invalid interactionStyle on user profile rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      communityAlias: "QuietWillow42",
      forumReadOnly: false,
      hideTriggerWarnings: true,
      journalLockEnabled: true,
      blockedAliases: [],
      aiName: "Harbor",
      interactionStyle: "Sarcastic",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Oversized Personal Safety Plan field (> 1000 chars) rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      communityAlias: "QuietWillow42",
      forumReadOnly: false,
      hideTriggerWarnings: true,
      journalLockEnabled: true,
      blockedAliases: [],
      safetyWarningSigns: "W".repeat(1005),
      createdAt: past,
      updatedAt: past,
    })
  );

  // Clinical assessment invalid scaleType rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("clinical_assessments").doc("ca_bad_scale").set({
      userId: ALICE_UID,
      scaleType: "PHQ99",
      responses: [1, 1],
      totalScore: 2,
      severityBand: "Minimal",
      item9Score: 0,
      item9Flagged: false,
      weekLabel: "",
      completedAt: past,
      createdAt: past,
    })
  );

  // Clinical assessment out-of-range totalScore (> 27) rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("clinical_assessments").doc("ca_bad_score").set({
      userId: ALICE_UID,
      scaleType: "PHQ9",
      responses: [3, 3, 3, 3, 3, 3, 3, 3, 3],
      totalScore: 30,
      severityBand: "Severe",
      item9Score: 3,
      item9Flagged: true,
      weekLabel: "",
      completedAt: past,
      createdAt: past,
    })
  );

  // Clinical assessment future timestamp and shadow field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("clinical_assessments").doc("ca_future").set({
      userId: ALICE_UID,
      scaleType: "GAD7",
      responses: [1, 1, 1, 1, 0, 1, 0],
      totalScore: 5,
      severityBand: "Mild",
      item9Score: 0,
      item9Flagged: false,
      weekLabel: "",
      completedAt: future,
      createdAt: future,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("clinical_assessments").doc("ca_shadow").set({
      userId: ALICE_UID,
      id: "ca_shadow",
      scaleType: "GAD7",
      responses: [1, 1, 1, 1, 0, 1, 0],
      totalScore: 5,
      severityBand: "Mild",
      item9Score: 0,
      item9Flagged: false,
      weekLabel: "",
      completedAt: past,
      createdAt: past,
    })
  );
});

test("Community forum enforces visibility query, pseudonymous writes, atomic support batches, and ownership", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("community_posts").doc("post_1").set({
      authorId: ALICE_UID,
      authorAlias: "QuietWillow42",
      category: "Coping Wins",
      title: "Made it through a tough morning",
      body: "Used box breathing for 5 minutes and took my morning dose.",
      contentWarning: "",
      visibility: "COMMUNITY",
      supportCount: 0,
      replyCount: 0,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Unfiltered list fails; filtered visibility query succeeds
  await assertFails(bobDb.collection("community_posts").get());
  await assertSucceeds(bobDb.collection("community_posts").where("visibility", "==", "COMMUNITY").get());

  // Bob cannot spoof Alice's authorId or directly manipulate supportCount without atomic support doc
  await assertFails(
    bobDb.collection("community_posts").doc("post_1").update({ supportCount: 1 })
  );
  await assertFails(
    bobDb.collection("community_posts").doc("post_1").update({ title: "Hijacked" })
  );

  // Atomic batch support increment + marker doc succeeds
  const supportBatch = bobDb.batch();
  supportBatch.set(
    bobDb.collection("community_posts").doc("post_1").collection("supports").doc(BOB_UID),
    { userId: BOB_UID, createdAt: past }
  );
  supportBatch.update(
    bobDb.collection("community_posts").doc("post_1"),
    { supportCount: 1 }
  );
  await assertSucceeds(supportBatch.commit());

  // Bob can reply and increment replyCount
  await assertSucceeds(
    bobDb.collection("community_posts").doc("post_1").collection("replies").doc("rep_1").set({
      authorId: BOB_UID,
      authorAlias: "GentleCedar19",
      body: "Proud of you for taking that step!",
      visibility: "COMMUNITY",
      createdAt: past,
    })
  );
  await assertSucceeds(
    bobDb.collection("community_posts").doc("post_1").update({ replyCount: 1 })
  );

  // Bob cannot delete Alice's post; Alice can
  await assertFails(bobDb.collection("community_posts").doc("post_1").delete());
  await assertSucceeds(aliceDb.collection("community_posts").doc("post_1").delete());
});
