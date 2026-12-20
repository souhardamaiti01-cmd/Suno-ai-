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

function validSongPayload(uid, visibility = "PRIVATE") {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    creatorName: "Alice Rivera",
    title: "Midnight Sunset Drive",
    prompt: "Dreamy synthwave track for late night driving",
    lyrics: "[Verse 1]\nNeon lights reflect across the bay\n[Chorus]\nKeep driving till the break of day",
    style: "synthwave, analog pads, punchy drums",
    excludeStyles: "metal",
    genre: "Synthwave",
    mood: "Dreamy",
    vocalMode: "FEMALE",
    instrumental: false,
    modelVersion: "Sonora v4.5 Pro",
    bpm: 118,
    musicalKey: "A Minor",
    transpose: 0,
    weirdness: 45,
    styleInfluence: 70,
    durationSeconds: 180,
    coverKey: "synthwave",
    visibility,
    playCount: 0,
    likeCount: 0,
    chordProgression: ["Am", "F", "C", "G"],
    sections: [{ name: "Verse 1", bars: 8, energy: 65, lyricsExcerpt: "Neon lights reflect" }],
    melodyNotes: [69, 72, 76, 74, 72],
    bassLine: [45, 41, 48, 43],
    drumPattern: ["K", "H", "S", "H", "K", "H", "S", "H"],
    stemVocals: 85,
    stemDrums: 80,
    stemBass: 75,
    stemChords: 70,
    stemLead: 75,
    createdAt: now,
    updatedAt: now,
  };
}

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

test("Unauthenticated user: denied access to songs, users, and creators", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("songs").where("visibility", "==", "PUBLIC").get());
  await assertFails(unauthDb.collection("songs").doc("song_1").set(validSongPayload(ALICE_UID)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("creators").doc(ALICE_UID).get());
});

test("Private user profile PII isolation and immutable fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      displayName: "Alice",
      handle: "alice_beats",
      bio: "Producer",
      avatarColor: "#FF6B35",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      bio: "Electronic producer",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Songs: owner create, update, query, and reject invalid/ghost fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(aliceDb.collection("songs").doc("song_1").set(validSongPayload(ALICE_UID, "PRIVATE")));
  await assertSucceeds(aliceDb.collection("songs").where("userId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("songs").get()); // Unfiltered query rejected
  await assertFails(
    aliceDb.collection("songs").doc("song_id_bad").set({
      ...validSongPayload(ALICE_UID),
      id: "song_id_bad",
    })
  );
  await assertFails(
    aliceDb.collection("songs").doc("song_ghost").set({
      ...validSongPayload(ALICE_UID),
      isAdmin: true,
    })
  );
  await assertSucceeds(
    aliceDb.collection("songs").doc("song_1").update({
      title: "Midnight Sunset Drive (Studio Mix)",
      bpm: 122,
      stemDrums: 90,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("songs").doc("song_1").update({
      bpm: 999,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Songs: cross-user isolation on private songs and scoped likes/plays on public songs", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("songs").doc("priv_1").set(validSongPayload(BOB_UID, "PRIVATE"));
    await ctx.firestore().collection("songs").doc("pub_1").set(validSongPayload(BOB_UID, "PUBLIC"));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("songs").doc("priv_1").get());
  await assertFails(aliceDb.collection("songs").doc("priv_1").update({ title: "Hijack", updatedAt: new Date(Date.now() - 1000) }));
  await assertSucceeds(aliceDb.collection("songs").where("visibility", "==", "PUBLIC").get());
  await assertSucceeds(aliceDb.collection("songs").doc("pub_1").get());
  await assertSucceeds(
    aliceDb.collection("songs").doc("pub_1").update({
      likeCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("songs").doc("pub_1").update({
      likeCount: 100,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("songs").doc("pub_1").update({
      title: "Hijacked Title",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("User-scoped playlists, likedSongs, and following subcollections", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("playlists").doc("pl_1").set({
      name: "Late Night Vibes",
      description: "Synthwave & Lo-Fi",
      songIds: ["song_1"],
      coverKey: "lofi",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("playlists").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("playlists").get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("likedSongs").doc("pub_1").set({
      songId: "pub_1",
      title: "Midnight Sunset Drive",
      creatorName: "Bob",
      genre: "Synthwave",
      coverKey: "synthwave",
      createdAt: now,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("likedSongs").get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("following").doc(BOB_UID).set({
      creatorId: BOB_UID,
      displayName: "Bob",
      handle: "bob_beats",
      avatarColor: "#E84393",
      createdAt: now,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("following").get());
});
