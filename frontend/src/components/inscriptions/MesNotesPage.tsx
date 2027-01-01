"use client";

import { useEffect, useState } from "react";
import Link from "next/link";

import { Alert } from "@/components/ui/Alert";
import { Button } from "@/components/ui/Button";
import { Table, type TableColumn } from "@/components/ui/Table";
import { api } from "@/lib/api";
import { createResourceLookups } from "@/lib/resourceLookups";
import type { Formation, Inscription, NotesEtudiant } from "@/lib/types";

import {
  courseTitle,
  formatDate,
  formatNote,
  messageOf,
} from "./format";
import { RoleGate } from "./RoleGate";

interface Result {
  grades: NotesEtudiant;
  courses: Record<string, Formation>;
}

export function MesNotesPage() {
  return (
    <RoleGate
      roles={["ETUDIANT"]}
      deniedMessage="La page des notes personnelles est réservée aux étudiants."
    >
      {(session) => <MesNotes key={session.id} etudiantId={session.id} />}
    </RoleGate>
  );
}

function MesNotes({ etudiantId }: { etudiantId: string }) {
  const [result, setResult] = useState<Result | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    let active = true;
    const { loadCourses } = createResourceLookups();
    async function load() {
      try {
        const grades = await api.get<NotesEtudiant>(
          `/etudiants/${encodeURIComponent(etudiantId)}/notes`,
        );
        const courses = await loadCourses(
          grades.notes.map((item) => item.formationId),
        );
        if (active) setResult({ grades, courses });
      } catch (requestError) {
        if (active) {
          setError(messageOf(requestError, "Impossible de charger vos notes."));
        }
      }
    }
    void load();
    return () => {
      active = false;
    };
  }, [attempt, etudiantId]);

  function retry() {
    setError(null);
    setAttempt((current) => current + 1);
  }

  const columns: TableColumn<Inscription>[] = [
    {
      key: "formation",
      header: "Formation",
      render: (item) =>
        courseTitle(result?.courses[item.formationId], item.formationId),
    },
    {
      key: "date",
      header: "Date d’inscription",
      render: (item) => formatDate(item.dateInscription),
    },
    { key: "note", header: "Note", render: (item) => formatNote(item.note) },
  ];

  return (
    <main className="mx-auto flex w-full max-w-4xl flex-1 flex-col gap-6 p-6 sm:p-10">
      <header className="flex flex-wrap items-start justify-between gap-4">
        <h1 className="text-3xl font-semibold">Mes notes</h1>
        <Link href="/inscriptions" className="text-primary underline">
          Voir mes inscriptions
        </Link>
      </header>
      {error && (
        <Alert variant="error">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <span>{error}</span>
            <Button variant="secondary" onClick={retry}>
              Réessayer
            </Button>
          </div>
        </Alert>
      )}
      {!error && !result && <p role="status">Chargement de vos notes…</p>}
      {!error && result && (
        <>
          <section className="rounded-lg border border-border bg-surface p-5">
            <h2 className="text-sm font-medium text-muted-foreground">
              Moyenne générale
            </h2>
            <p className="mt-2 text-2xl font-semibold">
              {formatNote(result.grades.moyenne)}
            </p>
          </section>
          <Table
            caption="Mes notes par formation"
            columns={columns}
            rows={result.grades.notes}
            getRowKey={(item) => item.id}
            emptyMessage="Aucune note pour le moment."
          />
        </>
      )}
    </main>
  );
}
