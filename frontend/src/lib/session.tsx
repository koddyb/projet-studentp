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

import { ApiRequestError, api, resetCsrfToken } from "./api";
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

export function SessionProvider({ children }: { children: ReactNode }) {
  const [state, setState] = useState<SessionState>({
    session: null,
    status: "loading",
    error: null,
  });
  const requestVersion = useRef(0);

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
      if (error instanceof ApiRequestError && error.status === 401) {
        setState({ session: null, status: "unauthenticated", error: null });
        return;
      }
      setState({ session: null, status: "error", error: messageFor(error) });
    }
  }, []);

  const login = useCallback(async (credentials: LoginRequest) => {
    const version = ++requestVersion.current;
    setState({ session: null, status: "loading", error: null });
    try {
      const session = await api.post<SessionResponse>("/auth/login", credentials);
      resetCsrfToken();
      if (version === requestVersion.current) {
        setState({ session, status: "authenticated", error: null });
      }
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
      if (version === requestVersion.current) {
        setState({ session: null, status: "unauthenticated", error: null });
      }
    } catch (error) {
      if (version === requestVersion.current) {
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
