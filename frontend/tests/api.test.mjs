import { test, beforeEach } from "node:test";
import assert from "node:assert/strict";
import {
  api,
  request,
  resetCsrfToken,
  onUnauthorized,
  pageQuery,
  ApiRequestError,
} from "../src/lib/api.ts";

let calls;
let queue;

function json(status, body) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

beforeEach(() => {
  calls = [];
  queue = [];
  resetCsrfToken();
  globalThis.fetch = async (url, init = {}) => {
    calls.push({ url: String(url), init });
    const next = queue.shift();
    if (next instanceof Error) throw next;
    return next;
  };
});

const csrf = (token) => json(200, { token });
const forbidden = () =>
  json(403, { status: 403, code: "FORBIDDEN", message: "csrf", path: "/x", fieldErrors: [] });

test("returns typed JSON and sends credentials include", async () => {
  queue.push(json(200, { id: "1" }));
  const data = await api.get("/formations/1");
  assert.deepEqual(data, { id: "1" });
  assert.equal(calls[0].url, "http://localhost:8080/formations/1");
  assert.equal(calls[0].init.credentials, "include");
});

test("204 resolves to undefined", async () => {
  queue.push(csrf("t1"), new Response(null, { status: 204 }));
  assert.equal(await api.post("/auth/logout"), undefined);
});

test("JSON error exposes status, code, message and fieldErrors", async () => {
  queue.push(
    json(400, {
      status: 400,
      code: "VALIDATION_ERROR",
      message: "invalid",
      path: "/formations",
      fieldErrors: [{ field: "prix", message: "min 0" }],
    }),
  );
  await assert.rejects(api.get("/formations"), (e) => {
    assert.ok(e instanceof ApiRequestError);
    assert.equal(e.status, 400);
    assert.equal(e.code, "VALIDATION_ERROR");
    assert.deepEqual(e.fieldErrors, [{ field: "prix", message: "min 0" }]);
    return true;
  });
});

test("non JSON body gives a synthetic error with empty fieldErrors", async () => {
  queue.push(new Response("<html>oops</html>", { status: 502 }));
  await assert.rejects(api.get("/x"), (e) => {
    assert.equal(e.status, 502);
    assert.equal(e.code, "INVALID_RESPONSE");
    assert.deepEqual(e.fieldErrors, []);
    return true;
  });
});

test("network failure gives NETWORK_ERROR", async () => {
  queue.push(new TypeError("fetch failed"));
  await assert.rejects(api.get("/x"), (e) => {
    assert.ok(e instanceof ApiRequestError);
    assert.equal(e.code, "NETWORK_ERROR");
    assert.deepEqual(e.fieldErrors, []);
    return true;
  });
});

test("CSRF header on POST, absent on GET; token cached", async () => {
  queue.push(json(200, {}));
  await api.get("/a");
  assert.equal(calls[0].init.headers["X-CSRF-Token"], undefined);

  queue.push(csrf("t1"), json(201, {}), json(201, {}));
  await api.post("/a", { x: 1 });
  await api.put("/a", { x: 2 });
  assert.equal(calls[1].url, "http://localhost:8080/auth/csrf");
  assert.equal(calls[1].init.credentials, "include");
  assert.equal(calls[2].init.headers["X-CSRF-Token"], "t1");
  assert.equal(calls[2].init.body, '{"x":1}');
  assert.equal(calls[3].init.headers["X-CSRF-Token"], "t1");
  assert.equal(calls.length, 4);
});

test("resetCsrfToken forces a new token", async () => {
  queue.push(csrf("t1"), json(200, {}), csrf("t2"), json(200, {}));
  await api.post("/a");
  resetCsrfToken();
  await api.delete("/a");
  assert.equal(calls[3].init.headers["X-CSRF-Token"], "t2");
});

test("403 FORBIDDEN with a cached token retries once with a fresh token", async () => {
  queue.push(csrf("old"), json(200, {}));
  await api.post("/warm");
  calls.length = 0;
  queue.push(forbidden(), csrf("new"), json(200, { ok: true }));
  const data = await request("/a", { method: "POST" });
  assert.deepEqual(data, { ok: true });
  assert.equal(calls[0].init.headers["X-CSRF-Token"], "old");
  assert.equal(calls[2].init.headers["X-CSRF-Token"], "new");
});

test("second 403 after a retry is thrown, no third attempt", async () => {
  queue.push(csrf("old"), json(200, {}));
  await api.post("/warm");
  calls.length = 0;
  queue.push(forbidden(), csrf("new"), forbidden());
  await assert.rejects(api.post("/a"), (e) => e.code === "FORBIDDEN");
  assert.equal(calls.length, 3);
});

test("403 with a token fetched for this request is not retried nor reset", async () => {
  queue.push(csrf("t1"), forbidden(), json(200, {}));
  await assert.rejects(api.post("/a"), (e) => e.code === "FORBIDDEN");
  assert.equal(calls.length, 2);
  await api.post("/b"); // token still cached: no new /auth/csrf call
  assert.equal(calls.length, 3);
  assert.equal(calls[2].init.headers["X-CSRF-Token"], "t1");
});

test("resetCsrfToken during an in-flight token fetch does not cache the old token", async () => {
  let release;
  const gate = new Promise((resolve) => (release = resolve));
  globalThis.fetch = async (url, init = {}) => {
    calls.push({ url: String(url), init });
    if (String(url).endsWith("/auth/csrf")) {
      await gate;
      return csrf(calls.filter((c) => c.url.endsWith("/auth/csrf")).length === 1 ? "stale" : "new");
    }
    return json(200, {});
  };
  const first = api.post("/a");
  await new Promise((r) => setTimeout(r, 0));
  resetCsrfToken();
  release();
  await first;
  await api.post("/b");
  const posts = calls.filter((c) => !c.url.endsWith("/auth/csrf"));
  assert.equal(posts[1].init.headers["X-CSRF-Token"], "new");
});

test("aborted signal after token wait throws without sending the request", async () => {
  const controller = new AbortController();
  queue.push(csrf("t1"));
  const promise = request("/a", { method: "POST", body: {}, signal: controller.signal });
  controller.abort();
  await assert.rejects(promise, (e) => e.name === "AbortError");
  assert.equal(calls.length, 1);
});

test("malformed fieldErrors items are filtered", async () => {
  queue.push(
    json(400, {
      status: 400,
      code: "VALIDATION_ERROR",
      message: "m",
      fieldErrors: [{ field: "a", message: "ok" }, null, "x", { field: 1, message: "n" }, { field: "b" }],
    }),
  );
  await assert.rejects(api.get("/a"), (e) => {
    assert.deepEqual(e.fieldErrors, [{ field: "a", message: "ok" }]);
    return true;
  });
});

test("pageQuery and query string", async () => {
  assert.deepEqual(pageQuery({ page: 0, size: 20, sort: "nom,asc" }), {
    page: 0,
    size: 20,
    sort: "nom,asc",
  });
  queue.push(json(200, {}));
  await api.get("/formations", pageQuery({ page: 1, sort: "nom,desc" }));
  assert.equal(calls[0].url, "http://localhost:8080/formations?page=1&sort=nom%2Cdesc");
});

async function warmCsrf() {
  queue.push(csrf("cached"), json(200, {}));
  await api.post("/warm");
  calls.length = 0;
}

test("two simultaneous POSTs without a token fetch it only once", async () => {
  queue.push(csrf("t1"), json(200, {}), json(200, {}));
  await Promise.all([api.post("/a"), api.post("/b")]);
  assert.equal(calls.filter((c) => c.url.endsWith("/auth/csrf")).length, 1);
  assert.equal(calls.length, 3);
});

test("403 with a non JSON body is INVALID_RESPONSE and not retried", async () => {
  await warmCsrf();
  queue.push(new Response("forbidden", { status: 403 }));
  await assert.rejects(api.post("/a"), (e) => {
    assert.ok(e instanceof ApiRequestError);
    assert.equal(e.status, 403);
    assert.equal(e.code, "INVALID_RESPONSE");
    return true;
  });
  assert.equal(calls.length, 1);
});

test("403 with another code is not retried", async () => {
  await warmCsrf();
  queue.push(json(403, { status: 403, code: "OTHER", message: "m", fieldErrors: [] }));
  await assert.rejects(api.post("/a"), (e) => e.code === "OTHER");
  assert.equal(calls.length, 1);
});

test("200 with an empty body is INVALID_RESPONSE", async () => {
  queue.push(new Response("", { status: 200 }));
  await assert.rejects(api.get("/a"), (e) => {
    assert.ok(e instanceof ApiRequestError);
    assert.equal(e.status, 200);
    assert.equal(e.code, "INVALID_RESPONSE");
    assert.deepEqual(e.fieldErrors, []);
    return true;
  });
});

test("AbortError from fetch is rethrown as is", async () => {
  const abort = new DOMException("aborted", "AbortError");
  queue.push(abort);
  await assert.rejects(api.get("/a"), (e) => e === abort);
});

const unauthorized = () =>
  json(401, { status: 401, code: "UNAUTHORIZED", message: "no session", path: "/x", fieldErrors: [] });

/** Counts the notifications received while the callback runs. */
async function countUnauthorized(run) {
  let count = 0;
  const unsubscribe = onUnauthorized(() => (count += 1));
  try {
    await run();
  } finally {
    unsubscribe();
  }
  return count;
}

test("401 notifies the listeners on reads and writes, and is still thrown", async () => {
  const count = await countUnauthorized(async () => {
    queue.push(unauthorized(), csrf("t1"), unauthorized());
    await assert.rejects(api.get("/formations", { q: "sql" }), (e) => e.status === 401);
    await assert.rejects(api.post("/inscriptions", {}), (e) => e.code === "UNAUTHORIZED");
  });
  assert.equal(count, 2);
});

test("401 after a CSRF retry notifies once", async () => {
  await warmCsrf();
  const count = await countUnauthorized(async () => {
    queue.push(forbidden(), csrf("new"), unauthorized());
    await assert.rejects(api.post("/a"), (e) => e.status === 401);
  });
  assert.equal(count, 1);
});

test("401 from /auth/login and /auth/me does not notify", async () => {
  const count = await countUnauthorized(async () => {
    queue.push(unauthorized(), csrf("t1"), unauthorized());
    await assert.rejects(api.get("/auth/me"), (e) => e.status === 401);
    await assert.rejects(api.post("/auth/login", {}), (e) => e.status === 401);
  });
  assert.equal(count, 0);
});

test("other errors do not notify", async () => {
  const count = await countUnauthorized(async () => {
    for (const status of [400, 403, 404, 409, 500]) {
      queue.push(json(status, { status, code: "OTHER", message: "m", fieldErrors: [] }));
      await assert.rejects(api.get("/a"), (e) => e.status === status);
    }
    queue.push(new TypeError("fetch failed"));
    await assert.rejects(api.get("/a"), (e) => e.code === "NETWORK_ERROR");
  });
  assert.equal(count, 0);
});

test("a removed listener is no longer notified", async () => {
  let count = 0;
  const unsubscribe = onUnauthorized(() => (count += 1));
  unsubscribe();
  queue.push(unauthorized());
  await assert.rejects(api.get("/a"), (e) => e.status === 401);
  assert.equal(count, 0);
});
