"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";

import { BarChart, type BarChartItem } from "@/components/charts/BarChart";
import { ROLE_LABELS } from "@/components/layout/navigation";
import { Alert } from "@/components/ui/Alert";
import { Button } from "@/components/ui/Button";
import { Table } from "@/components/ui/Table";
import { api } from "@/lib/api";
import { formatNote } from "@/lib/formatNote";
import { useSession } from "@/lib/session";
import type {
  Formation,
  FormationsParCategorie,
  InscriptionsParFormation,
  MoyenneGenerale,
  NotesEtudiant,
  PrixMoyen,
  SessionResponse,
  StatistiquesFormation,
  TopEtudiant,
  Totaux,
} from "@/lib/types";

interface AdminDashboard {
  role: "ADMIN";
  totals: Totaux;
  categories: FormationsParCategorie[];
  topFormations: InscriptionsParFormation[];
  enrolments: InscriptionsParFormation[];
  topStudents: TopEtudiant[];
  average: MoyenneGenerale;
  price: PrixMoyen;
}

interface TeacherDashboard {
  role: "FORMATEUR";
  formations: StatistiquesFormation[];
}

interface StudentDashboard {
  role: "ETUDIANT";
  grades: NotesEtudiant;
  /** Course titles by id; a title that could not be loaded is missing. */
  titles: Record<string, string>;
}

type DashboardData = AdminDashboard | TeacherDashboard | StudentDashboard;

function gradedEnrolments(grades: NotesEtudiant) {
  return grades.notes.filter(
    (inscription) =>
      inscription.statut === "CONFIRMEE" && inscription.note !== null,
  );
}

/**
 * Reads each course by id: the /formations list only returns open courses to a
 * student. One failing title must not hide the grades.
 */
async function loadTitles(ids: string[]): Promise<Record<string, string>> {
  const entries = await Promise.all(
    [...new Set(ids)].map(async (id) => {
      try {
        const formation = await api.get<Formation>(
          `/formations/${encodeURIComponent(id)}`,
        );
        return [[id, formation.titre]];
      } catch {
        return [];
      }
    }),
  );
  return Object.fromEntries(entries.flat());
}

function AdminView({ data }: { data: AdminDashboard }) {
  const categories: BarChartItem[] = data.categories.map((item) => ({
    label: item.categorie,
    value: item.nombre,
  }));
  const courses: BarChartItem[] = data.topFormations.map((item) => ({
    label: item.titre,
    value: item.nombre,
  }));
  const students: BarChartItem[] = data.topStudents.map((item) => ({
    label: `${item.prenom} ${item.nom}`,
    value: item.moyenne,
  }));
  const columns = [
    {
      key: "student",
      header: "Étudiant",
      render: (student: TopEtudiant) => `${student.prenom} ${student.nom}`,
    },
    {
      key: "average",
      header: "Moyenne",
      render: (student: TopEtudiant) => formatNote(student.moyenne),
    },
    {
      key: "grades",
      header: "Notes",
      render: (student: TopEtudiant) => student.nombreNotes,
    },
  ];

  return (
    <div className="flex flex-col gap-6">
      <section
        aria-label="Indicateurs clés"
        className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4"
      >
        <Metric label="Étudiants" value={data.totals.etudiants} />
        <Metric label="Formateurs" value={data.totals.formateurs} />
        <Metric label="Formations" value={data.totals.formations} />
        <Metric label="Inscriptions confirmées" value={data.totals.inscriptions} />
        <Metric label="Moyenne générale" value={formatNote(data.average.moyenne)} />
        <Metric
          label="Prix moyen des formations"
          value={
            data.price.prixMoyen === null
              ? "—"
              : new Intl.NumberFormat("fr-FR", {
                  style: "currency",
                  currency: "EUR",
                }).format(data.price.prixMoyen)
          }
        />
      </section>
      {data.average.moyenne === null && (
        <p className="text-sm text-muted-foreground">
          La moyenne générale est indisponible : aucune inscription confirmée n&apos;est notée.
        </p>
      )}
      <section className="grid gap-4 lg:grid-cols-2">
        <BarChart
          title="Formations par catégorie"
          items={categories}
          valueLabel="formation(s)"
        />
        <BarChart
          title="Top 5 des formations (inscriptions confirmées)"
          items={courses}
          valueLabel="inscription(s)"
        />
        <BarChart
          title="Top 5 des étudiants (moyenne)"
          items={students}
          valueLabel="/ 20"
          max={20}
          formatValue={formatNote}
        />
        <BarChart
          title="Inscriptions confirmées par formation"
          items={data.enrolments.map((item) => ({
            label: item.titre,
            value: item.nombre,
          }))}
          valueLabel="inscription(s)"
        />
      </section>
      <section className="flex flex-col gap-3">
        <h2 className="text-xl font-semibold">Meilleurs étudiants</h2>
        <p className="text-sm text-muted-foreground">
          Le classement inclut uniquement les étudiants ayant au moins deux notes.
        </p>
        <Table
          caption="Top 5 des étudiants"
          columns={columns}
          rows={data.topStudents}
          getRowKey={(student) => student.etudiantId}
          emptyMessage="Aucun étudiant n'a au moins deux notes pour établir le classement."
        />
      </section>
    </div>
  );
}

function TeacherView({ data }: { data: TeacherDashboard }) {
  return (
    <section className="flex flex-col gap-4">
      <h2 className="text-xl font-semibold">Mes formations</h2>
      <BarChart
        title="Inscriptions confirmées par formation"
        valueLabel="inscription(s)"
        items={data.formations.map((formation) => ({
          label: formation.titre,
          value: formation.inscriptionsConfirmees,
        }))}
      />
      <div className="grid gap-4 sm:grid-cols-2">
        {data.formations.map((formation) => (
          <article
            key={formation.formationId}
            className="rounded-lg border border-border bg-surface p-5"
          >
            <h3 className="font-semibold">{formation.titre}</h3>
            <p className="mt-2 text-sm text-muted-foreground">
              {formation.inscriptionsConfirmees} inscription(s) confirmée(s)
            </p>
            <p className="text-sm text-muted-foreground">
              Moyenne : {formatNote(formation.moyenne)}
            </p>
            {formation.moyenne === null && (
              <p className="text-sm text-muted-foreground">
                Aucune inscription confirmée n&apos;est notée.
              </p>
            )}
          </article>
        ))}
      </div>
    </section>
  );
}

function StudentView({ data }: { data: StudentDashboard }) {
  const graded = gradedEnrolments(data.grades);
  return (
    <section className="flex flex-col gap-5">
      <h2 className="text-xl font-semibold">Mon parcours</h2>
      <div className="grid gap-4 sm:grid-cols-2">
        <Metric label="Moyenne générale" value={formatNote(data.grades.moyenne)} />
        <Metric label="Notes disponibles" value={graded.length} />
      </div>
      {data.grades.moyenne === null && (
        <p className="text-sm text-muted-foreground">
          Votre moyenne est indisponible : aucune inscription confirmée n&apos;est notée.
        </p>
      )}
      <BarChart
        title="Mes notes (inscriptions confirmées)"
        valueLabel="/ 20"
        max={20}
        formatValue={formatNote}
        items={graded.map((inscription) => ({
          label:
            data.titles[inscription.formationId] ??
            `Titre indisponible (réf. ${inscription.formationId.slice(-6)})`,
          value: inscription.note ?? 0,
        }))}
      />
      <Link href="/formations" className="text-primary underline">
        Parcourir les formations
      </Link>
    </section>
  );
}

function Metric({ label, value }: { label: string; value: string | number }) {
  return (
    <article className="rounded-lg border border-border bg-surface p-5">
      <h2 className="text-sm font-medium text-muted-foreground">{label}</h2>
      <p className="mt-2 text-2xl font-semibold">{value}</p>
    </article>
  );
}

export function Dashboard() {
  const router = useRouter();
  const { session, status, error: sessionError } = useSession();
  const currentSession = session;
  const [data, setData] = useState<DashboardData | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [refresh, setRefresh] = useState(0);

  useEffect(() => {
    if (status === "unauthenticated") router.replace("/login");
  }, [router, status]);

  useEffect(() => {
    const activeSession = currentSession;
    if (status !== "authenticated" || !activeSession) return;
    let active = true;
    async function load(activeSession: SessionResponse) {
      try {
        if (activeSession.role === "ADMIN") {
          const [
            totals,
            categories,
            topFormations,
            enrolments,
            topStudents,
            average,
            price,
          ] = await Promise.all([
            api.get<Totaux>("/stats/totaux"),
            api.get<FormationsParCategorie[]>("/stats/formations-par-categorie"),
            api.get<InscriptionsParFormation[]>("/stats/top-formations"),
            api.get<InscriptionsParFormation[]>("/stats/inscriptions-par-formation"),
            api.get<TopEtudiant[]>("/stats/top-etudiants"),
            api.get<MoyenneGenerale>("/stats/moyenne-generale"),
            api.get<PrixMoyen>("/stats/prix-moyen"),
          ]);
          if (active) {
            setData({
              role: "ADMIN",
              totals,
              categories,
              topFormations,
              enrolments,
              topStudents,
              average,
              price,
            });
          }
        } else if (activeSession.role === "FORMATEUR") {
          const formations = await api.get<StatistiquesFormation[]>(
            "/stats/mes-formations",
          );
          if (active) setData({ role: "FORMATEUR", formations });
        } else {
          const grades = await api.get<NotesEtudiant>(
            `/etudiants/${activeSession.id}/notes`,
          );
          const titles = await loadTitles(
            gradedEnrolments(grades).map((inscription) => inscription.formationId),
          );
          if (active) setData({ role: "ETUDIANT", grades, titles });
        }
      } catch (requestError) {
        if (active) {
          setError(
            requestError instanceof Error
              ? requestError.message
              : "Impossible de charger le tableau de bord.",
          );
        }
      } finally {
        if (active) setLoading(false);
      }
    }
    void load(activeSession);
    return () => {
      active = false;
    };
  }, [currentSession, refresh, status]);

  function reload() {
    setError(null);
    setLoading(true);
    setRefresh((current) => current + 1);
  }

  if (status === "unauthenticated") return null;
  if (status === "error") {
    return (
      <main className="mx-auto flex w-full max-w-3xl flex-1 flex-col gap-4 p-6 sm:p-10">
        <h1 className="text-2xl font-semibold">Session indisponible</h1>
        <Alert variant="error">{sessionError}</Alert>
      </main>
    );
  }
  if (status === "loading" || loading) {
    return (
      <main className="mx-auto w-full max-w-7xl flex-1 p-6 sm:p-10">
        <p role="status">Chargement du tableau de bord…</p>
      </main>
    );
  }
  if (!session) return null;

  return (
    <main className="mx-auto flex w-full max-w-7xl flex-1 flex-col gap-6 p-6 sm:p-10">
      <header className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <h1 className="text-3xl font-semibold">Tableau de bord</h1>
          <p className="mt-2 text-sm text-muted-foreground">
            Vue personnalisée pour {ROLE_LABELS[session.role]}.
          </p>
        </div>
        <Button
          type="button"
          variant="secondary"
          onClick={reload}
        >
          Actualiser
        </Button>
      </header>
      {error && (
        <Alert variant="error">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <span>{error}</span>
            <Button
              type="button"
              variant="secondary"
              onClick={reload}
            >
              Réessayer
            </Button>
          </div>
        </Alert>
      )}
      {!error && data?.role === "ADMIN" && <AdminView data={data} />}
      {!error && data?.role === "FORMATEUR" && <TeacherView data={data} />}
      {!error && data?.role === "ETUDIANT" && <StudentView data={data} />}
    </main>
  );
}
