"use client";

import { useEffect, useId, useRef, useState, useSyncExternalStore } from "react";
import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";

import { Button } from "@/components/ui/Button";
import { useToast } from "@/components/ui/Toast";
import { useSession } from "@/lib/session";

import { hidesNavigation, isActive, NAV_ITEMS, ROLE_LABELS } from "./navigation";

const focusRing =
  "focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-ring";

const subscribeToNothing = () => () => {};

/** False on the server and while hydrating, true afterwards. */
function useHydrated(): boolean {
  return useSyncExternalStore(
    subscribeToNothing,
    () => true,
    () => false,
  );
}

export function NavBar() {
  const hydrated = useHydrated();
  const router = useRouter();
  const pathname = usePathname();
  const { session, status, error, clearError, logout } = useSession();
  const { showToast } = useToast();
  const [open, setOpen] = useState(false);
  const [menuPath, setMenuPath] = useState(pathname);
  const [loggingOut, setLoggingOut] = useState(false);
  const logoutRequested = useRef(false);
  const toggleRef = useRef<HTMLButtonElement>(null);
  const menuId = useId();

  // Any navigation closes the menu, whether it starts from the bar or not.
  if (menuPath !== pathname) {
    setMenuPath(pathname);
    setOpen(false);
  }

  useEffect(() => {
    if (!open) return;
    function closeOnEscape(event: KeyboardEvent) {
      if (event.key !== "Escape") return;
      setOpen(false);
      toggleRef.current?.focus();
    }
    document.addEventListener("keydown", closeOnEscape);
    return () => document.removeEventListener("keydown", closeOnEscape);
  }, [open]);

  // Some pages do not watch the session: leave them once signed out from here.
  useEffect(() => {
    if (status !== "unauthenticated" || !logoutRequested.current) return;
    logoutRequested.current = false;
    router.replace("/login");
  }, [router, status]);

  // While signed in, the only session error is a failed logout.
  useEffect(() => {
    if (status !== "authenticated" || !error) return;
    logoutRequested.current = false;
    showToast(error, "error");
    clearError();
  }, [clearError, error, showToast, status]);

  if (hidesNavigation(pathname)) return null;

  // Keep the height of the bar so the page does not jump when it appears. The
  // session can be known before this boundary hydrates: the first client render
  // must still match the server one.
  if (!hydrated || status === "loading") {
    return (
      <div aria-hidden="true" className="border-b border-border bg-surface py-3">
        <div className="h-10" />
      </div>
    );
  }

  if (status !== "authenticated" || !session) {
    return null;
  }

  async function handleLogout() {
    logoutRequested.current = true;
    setLoggingOut(true);
    await logout();
    setLoggingOut(false);
  }

  return (
    <header className="border-b border-border bg-surface">
      <div className="mx-auto flex w-full max-w-7xl flex-wrap items-center justify-between gap-x-6 px-6 py-3 sm:px-10 xl:flex-nowrap">
        <Link
          href="/"
          aria-current={pathname === "/" ? "page" : undefined}
          onClick={() => setOpen(false)}
          className={`rounded font-semibold whitespace-nowrap ${focusRing}`}
        >
          Gestion de formations
        </Link>
        <button
          ref={toggleRef}
          type="button"
          aria-expanded={open}
          aria-controls={menuId}
          onClick={() => setOpen(!open)}
          className={`inline-flex min-h-10 items-center gap-2 rounded-md border border-border px-3 text-sm font-medium hover:bg-muted xl:hidden ${focusRing}`}
        >
          <svg
            aria-hidden="true"
            viewBox="0 0 16 16"
            className="size-4 stroke-current"
            strokeWidth="2"
            strokeLinecap="round"
          >
            <path d={open ? "M3 3l10 10M13 3L3 13" : "M2 4h12M2 8h12M2 12h12"} />
          </svg>
          Menu
        </button>
        <div
          id={menuId}
          className={`${open ? "flex" : "hidden"} min-w-0 basis-full flex-col gap-4 pt-4 xl:flex xl:flex-1 xl:basis-auto xl:flex-row xl:items-center xl:justify-between xl:pt-0`}
        >
          <nav aria-label="Navigation principale">
            <ul className="flex flex-col gap-1 xl:flex-row">
              {NAV_ITEMS[session.role].map(({ href, label }) => {
                const active = isActive(pathname, href);
                return (
                  <li key={href}>
                    <Link
                      href={href}
                      aria-current={active ? "page" : undefined}
                      onClick={() => setOpen(false)}
                      className={`flex min-h-10 items-center rounded-md px-3 text-sm whitespace-nowrap hover:bg-muted ${focusRing} ${
                        active
                          ? "bg-muted font-semibold text-foreground underline decoration-primary decoration-2 underline-offset-8"
                          : "font-medium text-muted-foreground"
                      }`}
                    >
                      {label}
                    </Link>
                  </li>
                );
              })}
            </ul>
          </nav>
          <div className="flex min-w-0 flex-wrap items-center justify-between gap-3 border-t border-border pt-4 xl:flex-nowrap xl:border-t-0 xl:pt-0">
            <div className="min-w-0 text-sm xl:text-right">
              <p className="break-all xl:truncate" title={session.email}>
                {session.email}
              </p>
              <p className="text-xs text-muted-foreground">
                {ROLE_LABELS[session.role]}
              </p>
            </div>
            <Button
              variant="secondary"
              loading={loggingOut}
              onClick={() => void handleLogout()}
              className="shrink-0"
            >
              Se déconnecter
            </Button>
          </div>
        </div>
      </div>
    </header>
  );
}
