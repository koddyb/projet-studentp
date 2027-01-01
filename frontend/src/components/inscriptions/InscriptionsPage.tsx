"use client";

import { useEffect, useRef, useState, type FormEvent } from "react";
import Link from "next/link";

import { Alert } from "@/components/ui/Alert";
import { Button } from "@/components/ui/Button";
import { Table, type TableColumn } from "@/components/ui/Table";
import { api } from "@/lib/api";
import { createResourceLookups } from "@/lib/resourceLookups";
import type {
  Etudiant,
  Formation,
  Inscription,
  Page,
  Role,
  StatutInscription,
} from "@/lib/types";

import {
  courseTitle,
  formatDate,
  formatNote,
  messageOf,
  shortRef,
  statutLabels,
} from "./format";
import { InscriptionActions } from "./InscriptionActions";
import { NoteForm } from "./NoteForm";
import { RoleGate } from "./RoleGate";

const statuts = Object.keys(statutLabels) as StatutInscription[];

const headings: Record<Role, { title: string; intro: string }> = {
  ADMIN: {
    title: "Inscriptions",
    intro: "Validez ou refusez les demandes en attente.",
  },
  FORMATEUR: {
    title: "Inscriptions à mes formations",
    intro: "Notez les inscriptions confirmées de vos formations.",
  },
  ETUDIANT: {
    title: "Mes inscriptions",
    intro: "Suivez vos demandes et annulez une inscription.",
  },
};

interface Result {
  page: Page<Inscription>;
  courses: Record<string, Formation>;
  students: Record<string, Etudiant>;
  loadedAt: number;
}

export function InscriptionsPage() {
  return (
    <RoleGate
      roles={["ADMIN", "FORMATEUR", "ETUDIANT"]}
      deniedMessage="Vous n’avez pas accès aux inscriptions."
    >
      {(session) => <InscriptionsList key={session.id} role={session.role} />}
    </RoleGate>
  );
}

function InscriptionsList({ role }: { role: Role }) {
  const initialStatut = role === "FORMATEUR" ? "CONFIRMEE" : "";
  const [statut, setStatut] = useState<string>(initialStatut);
  // A new object always reloads the list, even with identical values.
  const [query, setQuery] = useState({ statut: initialStatut as string, page: 0 });
  const [result, setResult] = useState<Result | null>(null);
  const [loading, setLoading] = useState(true);
  /** Background reload after an action; the table stays visible. */
  const [reloading, setReloading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [conflict, setConflict] = useState<string | null>(null);
  const summaryRef = useRef<HTMLParagraphElement>(null);
  const lookups = useRef(createResourceLookups());

  useEffect(() => {
    let active = true;
    async function load() {
      try {
        const page = await api.get<Page<Inscription>>("/inscriptions", {
          statut: query.statut || undefined,
          page: query.page,
          size: 20,
          sort: "dateInscription,desc",
        });
        if (!active) return;
        if (page.content.length === 0 && query.page > 0) {
          // The last row of the last page left the filter: step back.
          setQuery({
            ...query,
            page: Math.min(query.page - 1, Math.max(0, page.totalPages - 1)),
          });
          return;
        }
        const [courses, students] = await Promise.all([
          lookups.current.loadCourses(page.content.map((item) => item.formationId)),
          role === "ADMIN"
            ? lookups.current.loadStudents(page.content.map((item) => item.etudiantId))
            : {},
        ]);
        if (!active) return;
        setResult({ page, courses, students, loadedAt: Date.now() });
        setError(null);
      } catch (requestError) {
        if (!active) return;
        setResult(null);
        setError(messageOf(requestError, "Impossible de charger les inscriptions."));
      }
      setLoading(false);
      setReloading(false);
    }
    void load();
    return () => {
      active = false;
    };
  }, [query, role]);

  function show(next: { statut: string; page: number }) {
    setError(null);
    setLoading(true);
    setQuery({ ...next });
  }

  function applyFilter(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    show({ statut, page: 0 });
  }

  function reload() {
    setReloading(true);
    setQuery((current) => ({ ...current }));
  }

  /** The clicked button is about to disappear: keep the focus on the page. */
  function afterAction() {
    setConflict(null);
    summaryRef.current?.focus({ preventScroll: true });
    reload();
  }

  function afterConflict(message: string) {
    setConflict(message);
    lookups.current.clear();
    summaryRef.current?.focus({ preventScroll: true });
    reload();
  }

  const titleOf = (item: Inscription) =>
    courseTitle(result?.courses[item.formationId], item.formationId);
  const studentOf = (item: Inscription) => {
    const student = result?.students[item.etudiantId];
    return student
      ? `${student.prenom} ${student.nom}`
      : `Étudiant ${shortRef(item.etudiantId)}`;
  };
  // An unknown start date does not block the student: the API decides.
  const hasStarted = (item: Inscription) => {
    const start = result?.courses[item.formationId]?.dateDebut;
    return !!result && !!start && Date.parse(start) <= result.loadedAt;
  };
  const describe = (item: Inscription) =>
    role === "ETUDIANT" ? titleOf(item) : `${studentOf(item)}, ${titleOf(item)}`;

  const columns: TableColumn<Inscription>[] = [
    {
      key: "formation",
      header: "Formation",
      // A course the user can no longer read would be a dead link.
      render: (item) =>
        result?.courses[item.formationId] ? (
          <Link
            href={`/formations/${item.formationId}`}
            className="text-primary underline"
          >
            {titleOf(item)}
          </Link>
        ) : (
          titleOf(item)
        ),
    },
    ...(role === "ETUDIANT"
      ? []
      : [{ key: "etudiant", header: "Étudiant", render: studentOf }]),
    {
      key: "date",
      header: "Date d’inscription",
      render: (item) => formatDate(item.dateInscription),
    },
    {
      key: "statut",
      header: "Statut",
      render: (item) => statutLabels[item.statut],
    },
    {
      key: "note",
      header: "Note",
      render: (item) =>
        role === "FORMATEUR" && item.statut === "CONFIRMEE" ? (
          <NoteForm
            inscription={item}
            description={describe(item)}
            onDone={reload}
            onConflict={afterConflict}
            disabled={reloading}
          />
        ) : (
          formatNote(item.note)
        ),
    },
    ...(role === "FORMATEUR"
      ? []
      : [
          {
            key: "actions",
            header: "Actions",
            render: (item: Inscription) => (
              <InscriptionActions
                inscription={item}
                role={role}
                description={describe(item)}
                courseStarted={hasStarted(item)}
                disabled={reloading}
                onDone={afterAction}
                onConflict={afterConflict}
              />
            ),
          },
        ]),
  ];

  return (
    <main className="mx-auto flex w-full max-w-6xl flex-1 flex-col gap-6 p-6 sm:p-10">
      <header className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <h1 className="text-3xl font-semibold">{headings[role].title}</h1>
          <p className="mt-2 text-sm text-muted-foreground">
            {headings[role].intro}
          </p>
        </div>
        {role === "ETUDIANT" && (
          <Link href="/mes-notes" className="text-primary underline">
            Voir mes notes
          </Link>
        )}
      </header>
      <form
        onSubmit={applyFilter}
        className="flex flex-wrap items-end gap-4 rounded-lg border border-border bg-surface p-4"
      >
        <label className="flex flex-col gap-1 text-sm font-medium">
          Statut
          <select
            name="statut"
            value={statut}
            onChange={(event) => setStatut(event.target.value)}
            className="min-h-10 rounded-md border border-input-border bg-surface px-3 text-sm"
          >
            <option value="">Tous les statuts</option>
            {statuts.map((item) => (
              <option key={item} value={item}>
                {statutLabels[item]}
              </option>
            ))}
          </select>
        </label>
        <Button type="submit" loading={loading}>
          Filtrer
        </Button>
      </form>
      {error && (
        <Alert variant="error">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <span>{error}</span>
            <Button variant="secondary" onClick={() => show(query)}>
              Réessayer
            </Button>
          </div>
        </Alert>
      )}
      {conflict && (
        <Alert variant="error">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <span>{conflict}</span>
            <Button variant="secondary" onClick={() => setConflict(null)}>
              Fermer le message
            </Button>
          </div>
        </Alert>
      )}
      {loading && <p role="status">Chargement des inscriptions…</p>}
      {!loading && result && (
        <>
          <p
            ref={summaryRef}
            tabIndex={-1}
            className="text-sm text-muted-foreground"
          >
            {result.page.totalElements} inscription(s)
          </p>
          <Table
            caption={headings[role].title}
            columns={columns}
            rows={result.page.content}
            getRowKey={(item) => item.id}
            emptyMessage="Aucune inscription à afficher."
          />
          <nav
            aria-label="Pagination"
            className="flex items-center justify-between gap-4"
          >
            <span className="text-sm text-muted-foreground">
              Page {result.page.totalPages === 0 ? 0 : query.page + 1} sur{" "}
              {result.page.totalPages}
            </span>
            <div className="flex gap-2">
              <Button
                variant="secondary"
                disabled={query.page === 0}
                onClick={() => show({ ...query, page: query.page - 1 })}
              >
                Précédent
              </Button>
              <Button
                variant="secondary"
                disabled={query.page + 1 >= result.page.totalPages}
                onClick={() => show({ ...query, page: query.page + 1 })}
              >
                Suivant
              </Button>
            </div>
          </nav>
        </>
      )}
    </main>
  );
}
