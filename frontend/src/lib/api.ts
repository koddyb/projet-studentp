import type { FieldError } from "./types";

const DEFAULT_API_URL = "http://localhost:8080";
const CSRF_HEADER = "X-CSRF-Token";
const MUTATING_METHODS = new Set(["POST", "PUT", "PATCH", "DELETE"]);

/** Typed error thrown for API errors, non-JSON bodies and network failures. */
export class ApiRequestError extends Error {
  status: number;
  code: string;
  fieldErrors: FieldError[];

  constructor(
    status: number,
    code: string,
    message: string,
    fieldErrors: FieldError[] = [],
  ) {
    super(message);
    this.name = "ApiRequestError";
    this.status = status;
    this.code = code;
    this.fieldErrors = fieldErrors;
  }
}

export interface RequestOptions {
  method?: string;
  body?: unknown;
  query?: Record<string, string | number | boolean | undefined | null>;
  signal?: AbortSignal;
}

export interface PageParams {
  page?: number;
  size?: number;
  sort?: string;
}

let csrfToken: string | null = null;
let csrfPending: Promise<string> | null = null;
let csrfGeneration = 0;

/** Forget the cached CSRF token; call after login and logout. */
export function resetCsrfToken(): void {
  csrfToken = null;
  csrfPending = null;
  csrfGeneration += 1;
}

/** Their 401 is an expected answer (wrong password, no session), not an expiry. */
const EXPECTED_UNAUTHORIZED = new Set(["/auth/login", "/auth/me"]);
const unauthorizedListeners = new Set<() => void>();

/**
 * Calls the listener whenever the API refuses a request with a 401, except on
 * /auth/login and /auth/me. Returns the function that removes it.
 */
export function onUnauthorized(listener: () => void): () => void {
  unauthorizedListeners.add(listener);
  return () => {
    unauthorizedListeners.delete(listener);
  };
}

/** Build page/size/sort query parameters, omitting unset values. */
export function pageQuery(params: PageParams = {}): Record<string, string | number> {
  const query: Record<string, string | number> = {};
  if (params.page !== undefined) query.page = params.page;
  if (params.size !== undefined) query.size = params.size;
  if (params.sort) query.sort = params.sort;
  return query;
}

function baseUrl(): string {
  const url = process.env.NEXT_PUBLIC_API_URL || DEFAULT_API_URL;
  return url.replace(/\/+$/, "");
}

function buildUrl(path: string, query?: RequestOptions["query"]): string {
  const params = new URLSearchParams();
  for (const [key, value] of Object.entries(query ?? {})) {
    if (value !== undefined && value !== null) params.append(key, String(value));
  }
  const qs = params.toString();
  const prefix = path.startsWith("/") ? path : `/${path}`;
  return `${baseUrl()}${prefix}${qs ? `?${qs}` : ""}`;
}

function networkError(): ApiRequestError {
  return new ApiRequestError(0, "NETWORK_ERROR", "Le serveur est injoignable.");
}

async function send(url: string, init: RequestInit): Promise<Response> {
  try {
    return await fetch(url, { ...init, credentials: "include" });
  } catch (error) {
    if (error instanceof DOMException && error.name === "AbortError") throw error;
    throw networkError();
  }
}

async function toError(response: Response): Promise<ApiRequestError> {
  let data: unknown;
  try {
    data = await response.json();
  } catch {
    return new ApiRequestError(
      response.status,
      "INVALID_RESPONSE",
      "Réponse inattendue du serveur.",
    );
  }
  const body = (data && typeof data === "object" ? data : {}) as Record<string, unknown>;
  const fieldErrors: FieldError[] = Array.isArray(body.fieldErrors)
    ? body.fieldErrors.filter(
        (item): item is FieldError =>
          !!item &&
          typeof item === "object" &&
          typeof (item as FieldError).field === "string" &&
          typeof (item as FieldError).message === "string",
      )
    : [];
  return new ApiRequestError(
    typeof body.status === "number" ? body.status : response.status,
    typeof body.code === "string" ? body.code : "INVALID_RESPONSE",
    typeof body.message === "string" ? body.message : "Réponse inattendue du serveur.",
    fieldErrors,
  );
}

/** Returns the token and whether it was fetched for this very request. */
async function getCsrfToken(): Promise<{ token: string; fresh: boolean }> {
  if (csrfToken) return { token: csrfToken, fresh: false };
  return { token: await fetchCsrfToken(), fresh: true };
}

function fetchCsrfToken(): Promise<string> {
  if (!csrfPending) {
    const generation = csrfGeneration;
    const pending: Promise<string> = (async () => {
      const response = await send(buildUrl("/auth/csrf"), { method: "GET" });
      if (!response.ok) throw await toError(response);
      let data: { token?: unknown };
      try {
        data = await response.json();
      } catch {
        throw new ApiRequestError(
          response.status,
          "INVALID_RESPONSE",
          "Réponse inattendue du serveur.",
        );
      }
      if (typeof data.token !== "string") {
        throw new ApiRequestError(
          response.status,
          "INVALID_RESPONSE",
          "Réponse inattendue du serveur.",
        );
      }
      // A reset during the fetch makes this token stale: do not cache it.
      if (generation === csrfGeneration) csrfToken = data.token;
      return data.token;
    })();
    csrfPending = pending;
    pending.catch(() => {
      if (csrfPending === pending) csrfPending = null;
    });
  }
  return csrfPending as Promise<string>;
}

/** Perform a request and return the parsed JSON body (undefined on 204). */
export async function request<T = unknown>(
  path: string,
  options: RequestOptions = {},
): Promise<T> {
  const method = (options.method ?? "GET").toUpperCase();
  const mutating = MUTATING_METHODS.has(method);
  const url = buildUrl(path, options.query);

  let tokenWasFresh = false;
  const attempt = async (): Promise<Response> => {
    const headers: Record<string, string> = { Accept: "application/json" };
    if (options.body !== undefined) headers["Content-Type"] = "application/json";
    if (mutating) {
      const { token, fresh } = await getCsrfToken();
      tokenWasFresh = fresh;
      headers[CSRF_HEADER] = token;
    }
    options.signal?.throwIfAborted();
    return send(url, {
      method,
      headers,
      body: options.body !== undefined ? JSON.stringify(options.body) : undefined,
      signal: options.signal,
    });
  };

  let response = await attempt();
  // Retry only if the token came from the cache (possibly stale); a 403 with a
  // token fetched for this request is a genuine refusal.
  if (mutating && response.status === 403 && !tokenWasFresh) {
    const error = await toError(response.clone());
    if (error.code === "FORBIDDEN") {
      resetCsrfToken();
      response = await attempt();
    }
  }

  if (!response.ok) {
    if (response.status === 401 && !EXPECTED_UNAUTHORIZED.has(path)) {
      unauthorizedListeners.forEach((listener) => listener());
    }
    throw await toError(response);
  }
  if (response.status === 204) return undefined as T;
  try {
    return (await response.json()) as T;
  } catch {
    throw new ApiRequestError(
      response.status,
      "INVALID_RESPONSE",
      "Réponse inattendue du serveur.",
    );
  }
}

export const api = {
  get: <T = unknown>(path: string, query?: RequestOptions["query"]) =>
    request<T>(path, { method: "GET", query }),
  post: <T = unknown>(path: string, body?: unknown) =>
    request<T>(path, { method: "POST", body }),
  put: <T = unknown>(path: string, body?: unknown) =>
    request<T>(path, { method: "PUT", body }),
  patch: <T = unknown>(path: string, body?: unknown) =>
    request<T>(path, { method: "PATCH", body }),
  delete: <T = unknown>(path: string) => request<T>(path, { method: "DELETE" }),
};
