const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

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

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("watchlist").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("watchlist").doc("item_1").set({
      userId: ALICE_UID,
      stableId: "item_1",
      title: "Dune",
      contentUrl: "https://example.com/dune",
      mediaType: "MOVIE",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("User profile: owner can create and update; cross-user and extra keys rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Cinema",
      updatedAt: pastDate(1000),
    })
  );

  // Immutable createdAt rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Cross-user read/write rejected
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hacked", updatedAt: pastDate() }));

  // Ghost field / @DocumentId 'id' rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("watchlist").doc("m_1").set({
      id: "m_1",
      userId: ALICE_UID,
      stableId: "m_1",
      title: "Test",
      contentUrl: "https://example.com/m1",
      mediaType: "MOVIE",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Watchlist: owner CRUD succeeds; cross-user and invalid payload rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("watchlist").doc("movie_1").set({
      userId: ALICE_UID,
      stableId: "movie_1",
      title: "Pather Panchali",
      contentUrl: "https://example.com/pather",
      mediaType: "MOVIE",
      quality: "1080p",
      language: "Bangla",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Unfiltered list on own subcollection succeeds (even if empty for another user)
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("watchlist").get());
  await assertSucceeds(bobDb.collection("users").doc(BOB_UID).collection("watchlist").get());

  // Cross-user list/get/delete fails
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("watchlist").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("watchlist").doc("movie_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("watchlist").doc("movie_1").delete());

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("watchlist").doc("movie_2").set({
      userId: ALICE_UID,
      stableId: "movie_2",
      title: "Future Film",
      contentUrl: "https://example.com/future",
      mediaType: "MOVIE",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("watchlist").doc("movie_1").delete());
});

test("Watch progress: owner create, partial update, list, delete succeed; negative position fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("watchProgress").doc("prog_1").set({
      userId: ALICE_UID,
      progressKey: "prog_1",
      mediaId: "series_1",
      episodeId: "ep_2",
      title: "Feluda",
      subtitle: "S1 E2",
      contentUrl: "https://example.com/ep2",
      seriesUrl: "https://example.com/feluda",
      mediaType: "SERIES",
      positionMs: 120000,
      durationMs: 2400000,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("watchProgress").doc("prog_1").update({
      positionMs: 360000,
      updatedAt: pastDate(1000),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("watchProgress").doc("prog_1").update({
      positionMs: -10,
      updatedAt: pastDate(500),
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("watchProgress").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("watchProgress").doc("prog_1").delete());
});

test("Search history & preferences: owner writes and queries succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("searchHistory").doc("q_1").set({
      userId: ALICE_UID,
      query: "Satyajit Ray",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("preferences").doc("playback").set({
      userId: ALICE_UID,
      preferredAudioLanguage: "Bangla",
      preferredSubtitleLanguage: "Off",
      subtitlesEnabledByDefault: false,
      qualityPreference: "AUTO",
      preloadDuration: "MIN_2",
      defaultPlaybackSpeed: 1.0,
      seekStepSeconds: 10,
      autoPlayNextEpisode: true,
      dataSaverEnabled: false,
      gesturesEnabled: true,
      doubleTapSeekEnabled: true,
      horizontalSwipeSeekEnabled: true,
      singleTapToggleControls: true,
      longPressSpeedBoostEnabled: true,
      wifiOnlyDownloads: false,
      subtitleFontScale: "NORMAL",
      subtitleBgOpaque: true,
      subtitleBgOpacity: 0.75,
      subtitleTextColor: "WHITE",
      subtitleCustomColorArgb: -1,
      subtitleEdgeStyle: "DROP_SHADOW",
      subtitleFontFamily: "SANS_BOLD",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("preferences").doc("playback").update({
      qualityPreference: "FHD_1080P",
      updatedAt: pastDate(1000),
    })
  );
});
