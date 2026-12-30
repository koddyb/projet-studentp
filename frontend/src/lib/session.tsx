"use client";

import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
  type ReactNode,
} from "react";

import { hidesNavigation } from "@/components/layout/navigation";

import { ApiRequestError, api, onUnauthorized, resetCsrfToken } from "./api";
import type { LoginRequest, SessionResponse } from "./types";

export type SessionStatus =
  | "loading"
  | "authenticated"
  | "unauthenticated"
  | "error";

interface SessionContextValue {
  session: SessionResponse | null;
  status: SessionStatus;
  error: string | null;
  clearError: () => void;
  login: (credentials: LoginRequest) => Promise<void>;
  logout: () => Promise<void>;
  refresh: () => Promise<void>;
}

interface SessionState {
  session: SessionResponse | null;
  status: SessionStatus;
  error: string | null;
}

const SessionContext = createContext<SessionContextValue | null>(null);

function messageFor(error: unknown): string {
  if (error instanceof ApiRequestError || error instanceof Error) {
    return error.message;
  }
  return "Une erreur inattendue est survenue.";
}

function isUnauthorized(error: unknown): boolean {
  return error instanceof ApiRequestError && error.status === 401;
}

const SIGNED_OUT: SessionState = {
  session: null,
  status: "unauthenticated",
  error: null,
};

/**
 * State after the end of a session. Next.js keeps the last pages mounted with
 * their data and errors, so a private page is left by loading /login as a new
 * document: nothing of this session reaches the next one. The status stays
 * "loading" until then, otherwise the pages would start their own redirect.
 */
function leaveSession(): SessionState {
  resetCsrfToken();
  if (hidesNavigation(window.location.pathname)) return SIGNED_OUT;
  window.location.replace("/login");
  return { ...SIGNED_OUT, status: "loading" };
}

export function SessionProvider({ children }: { children: ReactNode }) {
  const [state, setState] = useState<SessionState>({
    session: null,
    status: "loading",
    error: null,
  });
  const requestVersion = useRef(0);
  /** Request version for which an expiry check is running, if any. */
  const expiryCheck = useRef<number | null>(null);

  const refresh = useCallback(async () => {
    const version = ++requestVersion.current;
    setState((current) => ({ ...current, status: "loading", error: null }));
    try {
      const session = await api.get<SessionResponse>("/auth/me");
      if (version === requestVersion.current) {
        setState({ session, status: "authenticated", error: null });
      }
    } catch (error) {
      if (version !== requestVersion.current) return;
      if (isUnauthorized(error)) {
        setState(leaveSession());
        return;
      }
      setState({ session: null, status: "error", error: messageFor(error) });
    }
  }, []);

  /**
   * Asks /auth/me whether the session is really over after a 401. The status
   * stays as it is meanwhile, otherwise the forms would unmount and lose their
   * values; any other answer than a 401 keeps the user signed in.
   */
  const confirmExpiry = useCallback(async () => {
    const version = requestVersion.current;
    if (expiryCheck.current === version) return;
    expiryCheck.current = version;
    try {
      await api.get<SessionResponse>("/auth/me");
    } catch (error) {
      // A login, logout or refresh started since then has the last word.
      if (version === requestVersion.current && isUnauthorized(error)) {
        // Not released: more 401 can arrive before the listener is removed.
        setState(leaveSession());
        return;
      }
    }
    if (expiryCheck.current === version) expiryCheck.current = null;
  }, []);

  /**
   * A session can end without any answer from the API: once the cookie is gone,
   * the proxy alone leads to /login and the kept pages survive. Every login thus
   * loads the home page as a new document; the status stays "loading" until then.
   */
  const login = useCallback(async (credentials: LoginRequest) => {
    const version = ++requestVersion.current;
    setState({ session: null, status: "loading", error: null });
    try {
      await api.post<SessionResponse>("/auth/login", credentials);
      resetCsrfToken();
      window.location.replace("/");
    } catch (error) {
      if (version === requestVersion.current) {
        setState({
          session: null,
          status: "unauthenticated",
          error: messageFor(error),
        });
      }
      throw error;
    }
  }, []);

  const logout = useCallback(async () => {
    const version = ++requestVersion.current;
    try {
      await api.post<void>("/auth/logout");
      resetCsrfToken();
      if (version === requestVersion.current) setState(leaveSession());
    } catch (error) {
      if (version !== requestVersion.current) return;
      if (isUnauthorized(error)) {
        // The session was already over: signing out has nothing left to do.
        setState(leaveSession());
      } else {
        setState((current) => ({
          ...current,
          status: current.session ? "authenticated" : "error",
          error: messageFor(error),
        }));
      }
    }
  }, []);

  const clearError = useCallback(() => {
    setState((current) => ({ ...current, error: null }));
  }, []);

  useEffect(() => {
    void refresh();
    return () => {
      requestVersion.current += 1;
    };
  }, [refresh]);

  // The browser can bring a whole document back, with the data of a session that
  // ended since: hide it and load it again.
  useEffect(() => {
    function reloadRestored(event: PageTransitionEvent) {
      if (!event.persisted) return;
      document.documentElement.style.visibility = "hidden";
      window.location.reload();
    }
    window.addEventListener("pageshow", reloadRestored);
    return () => window.removeEventListener("pageshow", reloadRestored);
  }, []);

  // While loading, the running request settles the status by itself.
  const { status } = state;
  useEffect(() => {
    if (status === "loading" || status === "unauthenticated") return;
    return onUnauthorized(() => void confirmExpiry());
  }, [confirmExpiry, status]);

  const value = useMemo(
    () => ({ ...state, clearError, login, logout, refresh }),
    [state, clearError, login, logout, refresh],
  );

  return (
    <SessionContext.Provider value={value}>{children}</SessionContext.Provider>
  );
}

export function useSession(): SessionContextValue {
  const context = useContext(SessionContext);
  if (!context) {
    throw new Error("useSession must be used within a SessionProvider");
  }
  return context;
}
