const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_user_123";
const BOB_UID = "bob_user_456";
const ADMIN_UID = "admin_rasmoni_789";
const ADMIN_TOKEN = {
  email: "rasmoniroy.8005@gmail.com",
  email_verified: true,
};

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

test("Unauthenticated users cannot read or write profiles, transactions, reminders, chat, or catalog", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .get()
  );
  await assertFails(
    unauthDb
      .collection("streams")
      .doc("movie_neon_horizon")
      .collection("messages")
      .get()
  );
  await assertFails(unauthDb.collection("catalogMovies").get());
  await assertFails(unauthDb.collection("catalogSeries").get());
});

test("User profile: owner create, partial preference update, ₹29 upgrade, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Roy",
      email: "alice@example.com",
      subscriptionTier: "FREE",
      subscriptionExpiresAtMs: 0,
      premiereAlerts: true,
      episodeAlerts: true,
      downloadAlerts: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      premiereAlerts: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      subscriptionTier: "PREMIUM_29",
      subscriptionExpiresAtMs: Date.now() + 30 * 24 * 60 * 60 * 1000,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      email: "hacked@example.com",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      subscriptionTier: "FREE",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("UPI ₹29 transactions: enforce exact 29 INR amount, terminal state locking, and owner isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_bad")
      .set({
        userId: ALICE_UID,
        txRef: "CP_BAD_01",
        planId: "PREMIUM_29",
        amountInr: 1,
        upiVpa: "rasmoniroy.8005@okhdfcbank",
        upiApp: "UPI Intent",
        status: "INITIATED",
        createdAt: past,
        updatedAt: past,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_29")
      .set({
        userId: ALICE_UID,
        txRef: "CP_29_1001",
        planId: "PREMIUM_29",
        amountInr: 29,
        upiVpa: "rasmoniroy.8005@okhdfcbank",
        upiApp: "GPay",
        status: "INITIATED",
        createdAt: past,
        updatedAt: past,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_29")
      .update({
        status: "SUCCESS",
        responseNote: "UPI Ref 991234",
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_29")
      .update({
        status: "FAILED",
        updatedAt: new Date(Date.now() - 500),
      })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("transactions").get()
  );
});

test("Stream watch-party chat: authenticated users can post own messages, list room, and cannot spoof or edit", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb
      .collection("streams")
      .doc("movie_neon_horizon")
      .collection("messages")
      .doc("msg_1")
      .set({
        userId: ALICE_UID,
        streamId: "movie_neon_horizon",
        senderName: "Alice",
        senderTier: "PREMIUM_29",
        text: "That neon skyline shot is unreal!",
        reactionTag: "FIRE",
        createdAt: past,
      })
  );

  await assertSucceeds(
    bobDb
      .collection("streams")
      .doc("movie_neon_horizon")
      .collection("messages")
      .orderBy("createdAt", "asc")
      .limit(100)
      .get()
  );

  await assertFails(
    bobDb
      .collection("streams")
      .doc("movie_neon_horizon")
      .collection("messages")
      .doc("msg_spoof")
      .set({
        userId: ALICE_UID,
        streamId: "movie_neon_horizon",
        senderName: "Alice",
        senderTier: "FREE",
        text: "Spoofed!",
        createdAt: past,
      })
  );

  await assertFails(
    bobDb
      .collection("streams")
      .doc("movie_neon_horizon")
      .collection("messages")
      .doc("msg_1")
      .delete()
  );
  await assertSucceeds(
    aliceDb
      .collection("streams")
      .doc("movie_neon_horizon")
      .collection("messages")
      .doc("msg_1")
      .delete()
  );
});

test("Premiere reminders: owner create, list, delete succeed; cross-user fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("reminders")
      .doc("movie_neon_horizon")
      .set({
        userId: ALICE_UID,
        streamId: "movie_neon_horizon",
        streamTitle: "Neon Horizon 2099",
        createdAt: past,
      })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("reminders").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("reminders").get()
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("reminders")
      .doc("movie_neon_horizon")
      .delete()
  );
});

test("Creator Studio catalog: signed-in users can read; only verified admin can create/update/delete movies, series, and episodes", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, ADMIN_TOKEN).firestore();
  const unverifiedAdminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: "rasmoniroy.8005@gmail.com", email_verified: false })
    .firestore();
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true })
    .firestore();
  const past = new Date(Date.now() - 4000);

  const moviePayload = {
    ownerId: ADMIN_UID,
    title: "Monsoon Protocol",
    tagline: "New AI Webseries • Episode 1",
    synopsis: "A rooftop satellite relay picks up a cinema broadcast from tomorrow.",
    category: "SCI_FI",
    durationLabel: "18m • HD",
    releaseYear: 2026,
    streamUrl: "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4",
    downloadableUrl: "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4",
    liveBroadcast: true,
    activeViewers: 120,
    requiredTier: "PREMIUM_29",
    coverPreset: "CYBERPUNK",
    directorAiModel: "CinePulse Studio",
    rating: "4.9",
    createdAt: past,
    updatedAt: past,
  };

  // Non-admin & unverified admin cannot create
  await assertFails(
    aliceDb.collection("catalogMovies").doc("cloud_movie_1").set({ ...moviePayload, ownerId: ALICE_UID })
  );
  await assertFails(
    unverifiedAdminDb.collection("catalogMovies").doc("cloud_movie_1").set(moviePayload)
  );

  // Reject non-HTTPS stream URL even for admin
  await assertFails(
    adminDb
      .collection("catalogMovies")
      .doc("cloud_movie_bad")
      .set({ ...moviePayload, streamUrl: "http://insecure.example.com/video.mp4" })
  );

  // Admin create succeeds
  await assertSucceeds(
    adminDb.collection("catalogMovies").doc("cloud_movie_1").set(moviePayload)
  );

  // Signed-in regular user can read/list
  await assertSucceeds(aliceDb.collection("catalogMovies").get());

  // Non-admin cannot update or delete
  await assertFails(
    aliceDb.collection("catalogMovies").doc("cloud_movie_1").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(aliceDb.collection("catalogMovies").doc("cloud_movie_1").delete());

  // Admin update succeeds
  await assertSucceeds(
    adminDb.collection("catalogMovies").doc("cloud_movie_1").update({
      title: "Monsoon Protocol: Director's Cut",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Admin creates audio series and episode
  const seriesPayload = {
    ownerId: ADMIN_UID,
    title: "Midnight Express Tales",
    creator: "Rasmoni Originals",
    description: "Late-night sleeper train mysteries across eastern India.",
    category: "AUDIO_FICTION",
    kind: "AUDIO_STORY",
    totalEpisodesLabel: "1 Episode • 6m",
    rating: "4.8",
    requiredTier: "FREE",
    coverPreset: "THRILLER",
    createdAt: past,
    updatedAt: past,
  };
  await assertFails(
    aliceDb.collection("catalogSeries").doc("cloud_series_1").set({ ...seriesPayload, ownerId: ALICE_UID })
  );
  await assertSucceeds(
    adminDb.collection("catalogSeries").doc("cloud_series_1").set(seriesPayload)
  );
  await assertSucceeds(aliceDb.collection("catalogSeries").get());

  const episodePayload = {
    ownerId: ADMIN_UID,
    seriesId: "cloud_series_1",
    seriesTitle: "Midnight Express Tales",
    episodeNumber: 1,
    title: "Compartment B7",
    summary: "An unscheduled halt reveals an abandoned tape recorder.",
    category: "AUDIO_FICTION",
    kind: "AUDIO_STORY",
    durationSeconds: 360,
    audioUrl: "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3",
    requiredTier: "FREE",
    coverPreset: "THRILLER",
    createdAt: past,
    updatedAt: past,
  };
  await assertFails(
    aliceDb
      .collection("catalogSeries")
      .doc("cloud_series_1")
      .collection("episodes")
      .doc("ep_1")
      .set({ ...episodePayload, ownerId: ALICE_UID })
  );
  await assertSucceeds(
    adminDb
      .collection("catalogSeries")
      .doc("cloud_series_1")
      .collection("episodes")
      .doc("ep_1")
      .set(episodePayload)
  );
  await assertSucceeds(
    aliceDb
      .collection("catalogSeries")
      .doc("cloud_series_1")
      .collection("episodes")
      .get()
  );

  // Admin can delete episode, series, and movie
  await assertSucceeds(
    adminDb
      .collection("catalogSeries")
      .doc("cloud_series_1")
      .collection("episodes")
      .doc("ep_1")
      .delete()
  );
  await assertSucceeds(adminDb.collection("catalogSeries").doc("cloud_series_1").delete());
  await assertSucceeds(adminDb.collection("catalogMovies").doc("cloud_movie_1").delete());
});
