// BAS-03 — Full local game journey smoke test.
//
// Exercises the running stack through the API gateway (REST + STOMP):
// signup, login, room creation, joins, Tic-Tac-Toe / Hangman / Dots and
// Boxes rooms, chat (JOIN snapshot + MESSAGE deltas), and statistics.
// Two isolated users are created per run. Every flow records PASS/FAIL with
// evidence; the process exits non-zero if any flow fails.
//
// Usage:  node docs/smoke-test/smoke-test.mjs [gateway-url] [frontend-url]
// Requires: docker infra up, all 12 services up, frontend serving.
// @stomp/stompjs comes from the client-side node_modules (NODE_PATH or default).
import { createRequire } from "node:module";
import { writeFileSync } from "node:fs";

const require = createRequire(import.meta.url);
const { Client } = require("@stomp/stompjs");
const SockJS = require("sockjs-client");

const GATEWAY = process.argv[2] || "http://localhost:8080";
const FRONTEND = process.argv[3] || "http://localhost:3000";
const results = [];

function record(flow, ok, evidence) {
  results.push({ flow, ok, evidence });
  console.log(`${ok ? "PASS" : "FAIL"}  ${flow} — ${evidence}`);
}

async function api(path, { method = "GET", token, body } = {}) {
  const res = await fetch(`${GATEWAY}${path}`, {
    method,
    headers: {
      "Content-Type": "application/json",
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
    },
    body: body ? JSON.stringify(body) : undefined,
  });
  const text = await res.text();
  let data = null;
  try {
    data = JSON.parse(text);
  } catch {
    data = text; // text/plain responses (e.g. /api/v1/auth/me)
  }
  return { status: res.status, data };
}

function stompConnect(wsPath, token) {
  return new Promise((resolve, reject) => {
    // The JWT rides in the STOMP CONNECT frame's Authorization header,
    // never in the URL (SEC-09; see StompChannelInterceptor).
    const client = new Client({
      webSocketFactory: () => new SockJS(`${GATEWAY}${wsPath}`),
      connectHeaders: token ? { Authorization: `Bearer ${token}` } : {},
      reconnectDelay: 0,
      onConnect: () => resolve(adapter),
      onStompError: (frame) => reject(new Error(String(frame))),
      onWebSocketError: (event) => reject(new Error(String(event))),
    });
    // Adapter matching the legacy Stomp client surface used below.
    const adapter = {
      subscribe: (destination, handler) => client.subscribe(destination, handler),
      send: (destination, _headers, body) => client.publish({ destination, body }),
      disconnect: () => client.deactivate(),
    };
    client.activate();
    setTimeout(() => reject(new Error(`STOMP connect timeout: ${wsPath}`)), 15000);
  });
}

function waitFor(predicate, timeoutMs, label) {
  return new Promise((resolve, reject) => {
    const start = Date.now();
    const tick = () => {
      if (predicate()) return resolve();
      if (Date.now() - start > timeoutMs) return reject(new Error(`timeout waiting for ${label}`));
      setTimeout(tick, 200);
    };
    tick();
  });
}

const suffix = Date.now().toString(36);
const userA = { username: `smoke_a_${suffix}`, email: `smoke_a_${suffix}@example.com`, password: "SmokePass1!" };
const userB = { username: `smoke_b_${suffix}`, email: `smoke_b_${suffix}@example.com`, password: "SmokePass1!" };

async function main() {
  // 1. Signup (two isolated users)
  const signA = await api("/api/v1/auth/registrations", { method: "POST", body: userA });
  record("signup user A", signA.status === 200, `HTTP ${signA.status}`);
  const signB = await api("/api/v1/auth/registrations", { method: "POST", body: userB });
  record("signup user B", signB.status === 200, `HTTP ${signB.status}`);

  // 2. Login
  const loginA = await api("/api/v1/auth/tokens", { method: "POST", body: { username: userA.username, password: userA.password } });
  const loginB = await api("/api/v1/auth/tokens", { method: "POST", body: { username: userB.username, password: userB.password } });
  const tokenA = loginA.data?.accessToken;
  const tokenB = loginB.data?.accessToken;
  record("login user A", loginA.status === 200 && !!tokenA, `HTTP ${loginA.status}, userId=${loginA.data?.userId}`);
  record("login user B", loginB.status === 200 && !!tokenB, `HTTP ${loginB.status}, userId=${loginB.data?.userId}`);
  if (!tokenA || !tokenB) throw new Error("cannot continue without tokens");

  // 3. Authenticated context (SEC-12: minimal current-user representation)
  const ctx = await api("/api/v1/auth/me", { token: tokenA });
  record("authenticated context", ctx.status === 200 && ctx.data?.username === userA.username && Array.isArray(ctx.data?.authorities) && ctx.data.authorities.includes("ROLE_USER"), `HTTP ${ctx.status}, body=${JSON.stringify(ctx.data)}`);

  // 4. Tic-Tac-Toe room: create + join + fetch
  const tttCreate = await api("/api/v1/tictactoe/rooms", { method: "POST", token: tokenA, body: { gameRoomName: `smoke-ttt-${suffix}`, firstUserId: loginA.data.userId } });
  const tttRoomId = tttCreate.data?.id ?? tttCreate.data?.gameRoomId;
  record("tictactoe room creation", (tttCreate.status === 200 || tttCreate.status === 201) && !!tttRoomId, `HTTP ${tttCreate.status}, roomId=${tttRoomId}`);
  // Creation ignores firstUserId: the first join takes the first-player slot.
  const tttJoinA = await api(`/api/v1/tictactoe/rooms/${tttRoomId}/players`, { method: "POST", token: tokenA, body: { userId: loginA.data.userId } });
  record("tictactoe room join (user A, first player)", tttJoinA.status === 200, `HTTP ${tttJoinA.status}`);
  const tttJoin = await api(`/api/v1/tictactoe/rooms/${tttRoomId}/players`, { method: "POST", token: tokenB, body: { userId: loginB.data.userId } });
  record("tictactoe room join (user B)", tttJoin.status === 200, `HTTP ${tttJoin.status}`);
  const tttRoom = await api(`/api/v1/tictactoe/rooms/${tttRoomId}/game`, { token: tokenA });
  record("tictactoe room fetch", tttRoom.status === 200, `HTTP ${tttRoom.status}`);

  // 5. Tic-Tac-Toe move over STOMP
  try {
    const client = await stompConnect("/tictactoe-ws", tokenA);
    const received = [];
    client.subscribe(`/tictactoe/${tttRoomId}`, (msg) => received.push(JSON.parse(msg.body)));
    client.send(`/app/message/tictactoe/${tttRoomId}`, {}, JSON.stringify({ senderId: loginA.data.userId, status: "JOIN" }));
    await waitFor(() => received.length >= 1, 10000, "tictactoe JOIN broadcast");
    // Wire contract: message is the square as a digit string ("0"-"8").
    client.send(`/app/message/tictactoe/${tttRoomId}`, {}, JSON.stringify({ senderId: loginA.data.userId, message: "0", squares: Array(9).fill(null), status: "MESSAGE" }));
    await waitFor(() => received.some((r) => Array.isArray(r.squares) && r.squares[0] === "X"), 10000, "tictactoe move broadcast");
    record("tictactoe move over STOMP", true, `broadcast squares[0]=X, ${received.length} messages`);
    client.disconnect();
  } catch (err) {
    record("tictactoe move over STOMP", false, String(err));
  }

  // 6. Hangman room: create + join
  const hangCreate = await api("/api/v1/hangman/rooms", { method: "POST", token: tokenA, body: { gameRoomName: `smoke-hang-${suffix}`, firstUserId: loginA.data.userId } });
  const hangRoomId = hangCreate.data?.id ?? hangCreate.data?.gameRoomId;
  record("hangman room creation", (hangCreate.status === 200 || hangCreate.status === 201) && !!hangRoomId, `HTTP ${hangCreate.status}, roomId=${hangRoomId}`);
  const hangJoin = await api(`/api/v1/hangman/rooms/${hangRoomId}/players`, { method: "POST", token: tokenB, body: { userId: loginB.data.userId } });
  record("hangman room join (user B)", hangJoin.status === 200, `HTTP ${hangJoin.status}`);

  // 7. Dots and Boxes room: create + join
  const dotsCreate = await api("/api/v1/dots-and-boxes/rooms", { method: "POST", token: tokenA, body: { gameRoomName: `smoke-dots-${suffix}`, firstUserId: loginA.data.userId } });
  const dotsRoomId = dotsCreate.data?.id ?? dotsCreate.data?.gameRoomId;
  record("dots-and-boxes room creation", (dotsCreate.status === 200 || dotsCreate.status === 201) && !!dotsRoomId, `HTTP ${dotsCreate.status}, roomId=${dotsRoomId}`);
  const dotsJoin = await api(`/api/v1/dots-and-boxes/rooms/${dotsRoomId}/players`, { method: "POST", token: tokenB, body: { userId: loginB.data.userId } });
  record("dots-and-boxes room join (user B)", dotsJoin.status === 200, `HTTP ${dotsJoin.status}`);

  // 8. Chat: JOIN snapshot, then two MESSAGE deltas must both survive
  try {
    const chatRoomId = String(tttRoomId);
    const client = await stompConnect("/chat-ws", tokenA);
    const received = [];
    client.subscribe(`/chatroom/${chatRoomId}`, (msg) => received.push(JSON.parse(msg.body)));
    client.send(`/app/message/${chatRoomId}`, {}, JSON.stringify({ senderName: userA.username, status: "JOIN" }));
    await waitFor(() => received.some((r) => r.status === "JOIN"), 10000, "chat JOIN snapshot");
    client.send(`/app/message/${chatRoomId}`, {}, JSON.stringify({ senderName: userA.username, message: "first smoke message", status: "MESSAGE" }));
    await waitFor(() => received.some((r) => r.status === "MESSAGE" && r.messages?.[0]?.message === "first smoke message"), 10000, "chat first MESSAGE");
    client.send(`/app/message/${chatRoomId}`, {}, JSON.stringify({ senderName: userB.username, message: "second smoke message", status: "MESSAGE" }));
    await waitFor(() => received.some((r) => r.status === "MESSAGE" && r.messages?.[0]?.message === "second smoke message"), 10000, "chat second MESSAGE");
    record("chat JOIN snapshot + two MESSAGE deltas", true, `${received.length} broadcasts, both messages received`);
    client.disconnect();
  } catch (err) {
    record("chat JOIN snapshot + two MESSAGE deltas", false, String(err));
  }

  // 9. Statistics
  const stats = await api("/api/v1/statistics", { token: tokenA });
  record("statistics endpoint", stats.status === 200, `HTTP ${stats.status}`);

  // 10. Frontend serves
  try {
    const res = await fetch(FRONTEND, { signal: AbortSignal.timeout(10000) });
    record("frontend serves HTML", res.status === 200 && (await res.text()).includes("<div id=\"root\""), `HTTP ${res.status}`);
  } catch (err) {
    record("frontend serves HTML", false, String(err));
  }

  const failed = results.filter((r) => !r.ok);
  const report = `# BAS-03 smoke test — ${new Date().toISOString()}\n\n| Flow | Result | Evidence |\n|---|---|---|\n${results.map((r) => `| ${r.flow} | ${r.ok ? "PASS" : "FAIL"} | ${String(r.evidence).replace(/\|/g, "/")} |`).join("\n")}\n\n${failed.length === 0 ? "All flows passed." : `${failed.length} flow(s) FAILED.`}\n`;
  const out = `docs/smoke-test/smoke-${new Date().toISOString().slice(0, 10)}.md`;
  writeFileSync(out, report);
  console.log(`\nReport written to ${out}`);
  process.exit(failed.length === 0 ? 0 : 1);
}

main().catch((err) => {
  console.error("SMOKE TEST ABORTED:", err.message);
  process.exit(2);
});
