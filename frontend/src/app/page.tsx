"use client";

import { useEffect } from "react";
import { useRouter } from "next/navigation";

import { ROLE_LABELS } from "@/components/layout/navigation";
import { Alert } from "@/components/ui/Alert";
import { useSession } from "@/lib/session";

export default function Home() {
  const router = useRouter();
  const { session, status, error } = useSession();

  useEffect(() => {
    if (status === "unauthenticated") {
      router.replace("/login");
    }
  }, [router, status]);

  if (status === "loading") {
    return (
      <main className="flex flex-1 items-center justify-center p-6">
        <p role="status">Vérification de la session…</p>
      </main>
    );
  }

  if (status === "error") {
    return (
      <main className="mx-auto flex w-full max-w-xl flex-1 flex-col justify-center gap-4 p-6">
        <h1 className="text-2xl font-semibold">Session indisponible</h1>
        <Alert variant="error">{error}</Alert>
      </main>
    );
  }

  if (!session) return null;

  return (
    <main className="mx-auto flex w-full max-w-3xl flex-1 flex-col gap-6 p-6 sm:p-10">
      <h1 className="text-2xl font-semibold">Gestion de formations</h1>
      <section className="rounded-lg border border-border bg-surface p-6">
        <h2 className="text-lg font-medium">Votre espace</h2>
        <p className="mt-2 text-sm text-muted-foreground">
          Rôle : <span className="font-medium text-foreground">{ROLE_LABELS[session.role]}</span>
        </p>
      </section>
    </main>
  );
}
