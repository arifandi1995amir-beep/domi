const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require("@firebase/rules-unit-testing");

const DB_ID = "ai-studio-android-dominoar-4aeed107-82f7-4acd-a540-8d7dae5b3cc9";
const PROJECT_ID = "demo-no-project";
const ROOM_CODE = "AB12CD";

let testEnv;

function pastNow() {
  return new Date(Date.now() - 2000);
}

function buildWaitingRoom(hostUid = "host-uid", roomCode = ROOM_CODE, overrides = {}) {
  const ts = pastNow();
  return {
    roomCode,
    hostUid,
    gameFormat: "SOLO",
    status: "WAITING",
    memberUids: [hostUid],
    seatUids: [hostUid, "", "", ""],
    seatNames: ["Andi", "", "", ""],
    seatIsBot: [false, false, false, false],
    seatScores: [0, 0, 0, 0],
    seatRoundWins: [0, 0, 0, 0],
    teamScores: [0, 0],
    roundNumber: 0,
    currentTurnSeat: 0,
    anchorIndex: 0,
    lastPlacedOrder: 0,
    mustPlayDoubleSix: true,
    consecutivePasses: 0,
    previousRoundWinnerSeat: -1,
    boardChain: [],
    hand0: [],
    hand1: [],
    hand2: [],
    hand3: [],
    lastActionText: "Menunggu pemain lain...",
    lastActionSeat: -1,
    lastActionType: "NONE",
    lastTileKey: "",
    roundOutcomeLabel: "",
    roundOutcomeType: "",
    roundWinnerSeat: -1,
    roundBlockerSeat: -1,
    roundDeltas: [0, 0, 0, 0],
    roundTeamDeltas: [0, 0],
    roundBadges: ["", "", "", ""],
    roundHistory: [],
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

before(async () => {
  const rules = fs.readFileSync("firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      host: "127.0.0.1",
      port: 8085,
      rules,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

function dbFor(uid) {
  return testEnv.authenticatedContext(uid).firestore(DB_ID);
}

function unauthDb() {
  return testEnv.unauthenticatedContext().firestore(DB_ID);
}

test("unauthenticated users cannot read, create, or list rooms", async () => {
  const guest = unauthDb();
  await assertFails(guest.doc(`onlineRooms/${ROOM_CODE}`).get());
  await assertFails(guest.doc(`onlineRooms/${ROOM_CODE}`).set(buildWaitingRoom("anon")));
  await assertFails(guest.collection("onlineRooms").get());
});

test("host can create, read, list own rooms, and delete waiting room", async () => {
  const hostDb = dbFor("host-uid");
  const roomRef = hostDb.doc(`onlineRooms/${ROOM_CODE}`);

  await assertSucceeds(roomRef.set(buildWaitingRoom("host-uid")));
  await assertSucceeds(roomRef.get());
  await assertSucceeds(
    hostDb.collection("onlineRooms").where("memberUids", "array-contains", "host-uid").get()
  );
  // Blanket list without memberUids filter must fail
  await assertFails(hostDb.collection("onlineRooms").get());

  await assertSucceeds(roomRef.delete());
});

test("create rejects invalid roomCode, spoofed hostUid, extra fields, future timestamp, or wrong initial status", async () => {
  const hostDb = dbFor("host-uid");
  await assertFails(
    hostDb.doc("onlineRooms/bad").set(buildWaitingRoom("host-uid", "bad"))
  );
  await assertFails(
    hostDb.doc(`onlineRooms/${ROOM_CODE}`).set(buildWaitingRoom("other-uid"))
  );
  await assertFails(
    hostDb.doc(`onlineRooms/${ROOM_CODE}`).set(buildWaitingRoom("host-uid", ROOM_CODE, { status: "PLAYING" }))
  );
  await assertFails(
    hostDb.doc(`onlineRooms/${ROOM_CODE}`).set(buildWaitingRoom("host-uid", ROOM_CODE, { id: ROOM_CODE }))
  );
  await assertFails(
    hostDb.doc(`onlineRooms/${ROOM_CODE}`).set(
      buildWaitingRoom("host-uid", ROOM_CODE, { updatedAt: new Date(Date.now() + 600000) })
    )
  );
});

test("friend can join waiting room by code, leave, and cannot delete or impersonate", async () => {
  const hostDb = dbFor("host-uid");
  const friendDb = dbFor("friend-uid");
  const strangerDb = dbFor("stranger-uid");
  const roomRefHost = hostDb.doc(`onlineRooms/${ROOM_CODE}`);
  const roomRefFriend = friendDb.doc(`onlineRooms/${ROOM_CODE}`);
  const roomRefStranger = strangerDb.doc(`onlineRooms/${ROOM_CODE}`);

  await assertSucceeds(roomRefHost.set(buildWaitingRoom("host-uid")));

  // Friend can preview a WAITING room by exact code
  await assertSucceeds(roomRefFriend.get());

  // Friend joins seat 1
  await assertSucceeds(
    roomRefFriend.update({
      memberUids: ["host-uid", "friend-uid"],
      seatUids: ["host-uid", "friend-uid", "", ""],
      seatNames: ["Andi", "Sari", "", ""],
      seatIsBot: [false, false, false, false],
      lastActionText: "Sari bergabung ke meja",
      updatedAt: pastNow(),
    })
  );

  // Friend cannot delete room
  await assertFails(roomRefFriend.delete());

  // Friend cannot kick host while leaving
  await assertFails(
    roomRefFriend.update({
      memberUids: ["friend-uid"],
      seatUids: ["", "friend-uid", "", ""],
      seatNames: ["", "Sari", "", ""],
      seatIsBot: [false, false, false, false],
      lastActionText: "invalid",
      updatedAt: pastNow(),
    })
  );

  // Stranger cannot start the round
  await assertFails(
    roomRefStranger.update({
      status: "PLAYING",
      roundNumber: 1,
      updatedAt: pastNow(),
    })
  );

  // Host leave via update is rejected (host deletes room instead)
  await assertFails(
    roomRefHost.update({
      memberUids: ["friend-uid"],
      seatUids: ["", "friend-uid", "", ""],
      seatNames: ["", "Sari", "", ""],
      seatIsBot: [false, false, false, false],
      lastActionText: "Andi keluar",
      updatedAt: pastNow(),
    })
  );

  // Friend leaves cleanly
  await assertSucceeds(
    roomRefFriend.update({
      memberUids: ["host-uid"],
      seatUids: ["host-uid", "", "", ""],
      seatNames: ["Andi", "", "", ""],
      seatIsBot: [false, false, false, false],
      lastActionText: "Sari meninggalkan meja",
      updatedAt: pastNow(),
    })
  );
});

test("host starts round, enforces turn ownership for humans and host-driven bots, and blocks outsiders", async () => {
  const hostDb = dbFor("host-uid");
  const friendDb = dbFor("friend-uid");
  const strangerDb = dbFor("stranger-uid");
  const roomRefHost = hostDb.doc(`onlineRooms/${ROOM_CODE}`);
  const roomRefFriend = friendDb.doc(`onlineRooms/${ROOM_CODE}`);
  const roomRefStranger = strangerDb.doc(`onlineRooms/${ROOM_CODE}`);

  await assertSucceeds(roomRefHost.set(buildWaitingRoom("host-uid")));
  await assertSucceeds(
    roomRefFriend.update({
      memberUids: ["host-uid", "friend-uid"],
      seatUids: ["host-uid", "friend-uid", "", ""],
      seatNames: ["Andi", "Sari", "", ""],
      seatIsBot: [false, false, false, false],
      lastActionText: "Sari bergabung ke meja",
      updatedAt: pastNow(),
    })
  );

  // Host fills seats 2 & 3 with bots and starts round 1 with seat 1 (friend) going first
  await assertSucceeds(
    roomRefHost.update({
      status: "PLAYING",
      seatNames: ["Andi", "Sari", "Raka (Bot)", "Budi (Bot)"],
      seatIsBot: [false, false, true, true],
      roundNumber: 1,
      currentTurnSeat: 1,
      anchorIndex: 0,
      lastPlacedOrder: 0,
      mustPlayDoubleSix: true,
      consecutivePasses: 0,
      boardChain: [],
      hand0: ["0-1", "1-2", "2-3", "3-4", "4-5", "0-6", "1-5"],
      hand1: ["6-6", "0-2", "1-3", "2-4", "3-5", "4-6", "0-5"],
      hand2: ["0-0", "1-1", "2-2", "3-3", "4-4", "5-5", "0-3"],
      hand3: ["0-4", "1-4", "1-6", "2-5", "2-6", "3-6", "5-6"],
      lastActionText: "Ronde 1 dimulai • Giliran Sari",
      lastActionSeat: -1,
      lastActionType: "ROUND_START",
      lastTileKey: "",
      roundOutcomeLabel: "",
      roundOutcomeType: "",
      roundWinnerSeat: -1,
      roundBlockerSeat: -1,
      roundDeltas: [0, 0, 0, 0],
      roundTeamDeltas: [0, 0],
      roundBadges: ["", "", "", ""],
      updatedAt: pastNow(),
    })
  );

  // Stranger CANNOT read active PLAYING room
  await assertFails(roomRefStranger.get());

  // Host CANNOT move on friend's human turn (seat 1)
  await assertFails(
    roomRefHost.update({
      boardChain: ["6,6,6,6,1,1"],
      hand1: ["0-2", "1-3", "2-4", "3-5", "4-6", "0-5"],
      currentTurnSeat: 2,
      lastPlacedOrder: 1,
      mustPlayDoubleSix: false,
      lastActionText: "Andi curang",
      lastActionSeat: 1,
      lastActionType: "PLAY",
      lastTileKey: "6-6",
      updatedAt: pastNow(),
    })
  );

  // Friend plays [6|6] on their turn and passes turn to bot seat 2
  await assertSucceeds(
    roomRefFriend.update({
      boardChain: ["6,6,6,6,1,1"],
      hand1: ["0-2", "1-3", "2-4", "3-5", "4-6", "0-5"],
      currentTurnSeat: 2,
      lastPlacedOrder: 1,
      mustPlayDoubleSix: false,
      lastActionText: "Sari menaruh [6|6]",
      lastActionSeat: 1,
      lastActionType: "PLAY",
      lastTileKey: "6-6",
      updatedAt: pastNow(),
    })
  );

  // Non-host (friend) CANNOT play for bot seat 2
  await assertFails(
    roomRefFriend.update({
      currentTurnSeat: 3,
      consecutivePasses: 1,
      lastActionText: "Raka (Bot) lewat!",
      lastActionSeat: 2,
      lastActionType: "PASS",
      lastTileKey: "",
      updatedAt: pastNow(),
    })
  );

  // Host CAN execute bot seat 2's turn
  await assertSucceeds(
    roomRefHost.update({
      currentTurnSeat: 3,
      consecutivePasses: 1,
      lastActionText: "Raka (Bot) lewat!",
      lastActionSeat: 2,
      lastActionType: "PASS",
      lastTileKey: "",
      updatedAt: pastNow(),
    })
  );

  // Tampering with immutable hostUid must fail
  await assertFails(
    roomRefHost.update({
      hostUid: "friend-uid",
      updatedAt: pastNow(),
    })
  );
});

test("onlineLeaderboard enforces ownership, valid period keys, +1 increment, and no duplicate round", async () => {
  const hostDb = dbFor("host-uid");
  const friendDb = dbFor("friend-uid");
  const guest = unauthDb();

  const entry = (overrides = {}) => ({
    displayName: "Andi",
    dayKey: "2026-12-20",
    monthKey: "2026-12",
    yearKey: "2026",
    dailyWins: 1,
    monthlyWins: 1,
    yearlyWins: 1,
    totalWins: 1,
    totalLosses: 0,
    totalDraws: 0,
    lastRecordedRoomRound: "AB12CD_1",
    updatedAt: pastNow(),
    ...overrides,
  });

  // Unauthenticated cannot read or write leaderboard
  await assertFails(guest.collection("onlineLeaderboard").get());
  await assertFails(guest.doc("onlineLeaderboard/host-uid").set(entry()));

  // Cannot create another user's entry
  await assertFails(friendDb.doc("onlineLeaderboard/host-uid").set(entry()));

  // Cannot inflate initial score > 1
  await assertFails(
    hostDb.doc("onlineLeaderboard/host-uid").set(entry({ totalWins: 10, dailyWins: 10 }))
  );

  // Valid initial win
  await assertSucceeds(hostDb.doc("onlineLeaderboard/host-uid").set(entry()));

  // Signed-in friend can read & query leaderboard
  await assertSucceeds(friendDb.collection("onlineLeaderboard").where("dayKey", "==", "2026-12-20").get());
  await assertSucceeds(friendDb.collection("onlineLeaderboard").get());

  // Friend cannot edit host's entry
  await assertFails(
    friendDb.doc("onlineLeaderboard/host-uid").update({
      totalLosses: 1,
      lastRecordedRoomRound: "AB12CD_2",
      updatedAt: pastNow(),
    })
  );

  // Duplicate round key must fail
  await assertFails(
    hostDb.doc("onlineLeaderboard/host-uid").set(
      entry({ dailyWins: 2, monthlyWins: 2, yearlyWins: 2, totalWins: 2, lastRecordedRoomRound: "AB12CD_1" })
    )
  );

  // Jump > +1 must fail
  await assertFails(
    hostDb.doc("onlineLeaderboard/host-uid").set(
      entry({ dailyWins: 3, monthlyWins: 3, yearlyWins: 3, totalWins: 3, lastRecordedRoomRound: "AB12CD_2" })
    )
  );

  // Valid +1 loss on next round
  await assertSucceeds(
    hostDb.doc("onlineLeaderboard/host-uid").set(
      entry({ totalLosses: 1, lastRecordedRoomRound: "AB12CD_2" })
    )
  );
});

