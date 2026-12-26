"use client";

import { useEffect, type ReactNode } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";

import { Alert } from "@/components/ui/Alert";
import { useSession } from "@/lib/session";
import type { Role, SessionResponse } from "@/lib/types";

export interface RoleGateProps {
  roles: Role[];
  /** Shown to a signed-in user whose role is not in `roles`. */
  deniedMessage: string;
  children: (session: SessionResponse) => ReactNode;
}

/** Session states shared by the private pages; the API still enforces access. */
export function RoleGate({ roles, deniedMessage, children }: RoleGateProps) {
  const router = useRouter();
  const { session, status, error } = useSession();

  useEffect(() => {
    if (status === "unauthenticated") router.replace("/login");
  }, [router, status]);

  if (status === "loading") {
    return <p role="status" className="p-6">Vérification des droits…</p>;
  }
  if (status === "error") {
    return (
      <main className="mx-auto flex w-full max-w-3xl flex-1 flex-col gap-4 p-6 sm:p-10">
        <h1 className="text-2xl font-semibold">Session indisponible</h1>
        <Alert variant="error">{error}</Alert>
      </main>
    );
  }
  if (!session) return null;
  if (!roles.includes(session.role)) {
    return (
      <main className="mx-auto flex w-full max-w-3xl flex-1 flex-col gap-4 p-6 sm:p-10">
        <Alert variant="error">{deniedMessage}</Alert>
        <Link className="text-primary underline" href="/">
          Retour à l’accueil
        </Link>
      </main>
    );
  }
  return children(session);
}
