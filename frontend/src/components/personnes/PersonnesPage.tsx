"use client";

import { useEffect, useState, type FormEvent } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";

import { Alert } from "@/components/ui/Alert";
import { Button } from "@/components/ui/Button";
import { Input } from "@/components/ui/Input";
import { Table } from "@/components/ui/Table";
import { api } from "@/lib/api";
import type { Etudiant, Formateur, Niveau, Page, StatutCompte } from "@/lib/types";
import { useSession } from "@/lib/session";

type Personne = Etudiant | Formateur;
type PersonneType = "etudiant" | "formateur";
const niveaux: Niveau[] = ["L1", "L2", "L3", "M1", "M2"];
const statuts: StatutCompte[] = ["ACTIF", "INACTIF"];

function isEtudiant(personne: Personne): personne is Etudiant {
  return "niveau" in personne;
}

export function PersonnesPage({ type }: { type: PersonneType }) {
  const router = useRouter();
  const { session, status, error: sessionError } = useSession();
  const [filters, setFilters] = useState({ query: "", niveau: "", statut: "" });
  const [applied, setApplied] = useState(filters);
  const [page, setPage] = useState(0);
  const [result, setResult] = useState<Page<Personne> | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const path = type === "etudiant" ? "/etudiants" : "/formateurs";
  const title = type === "etudiant" ? "Étudiants" : "Formateurs";

  useEffect(() => {
    if (status === "unauthenticated") router.replace("/login");
  }, [router, status]);

  useEffect(() => {
    if (status !== "authenticated" || session?.role !== "ADMIN") return;
    let active = true;
    api
      .get<Page<Personne>>(path, {
        q: applied.query || undefined,
        statut: applied.statut || undefined,
        ...(type === "etudiant" ? { niveau: applied.niveau || undefined } : {}),
        page,
        size: 20,
        sort: "nom,asc",
      })
      .then((response) => {
        if (active) setResult(response);
      })
      .catch((requestError: unknown) => {
        if (active) {
          setError(
            requestError instanceof Error
              ? requestError.message
              : `Impossible de charger les ${title.toLowerCase()}.`,
          );
        }
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [applied, page, path, session?.role, status, title, type]);

  function applyFilters(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(null);
    setLoading(true);
    setPage(0);
    setApplied({ ...filters });
  }

  if (status === "loading") {
    return <p role="status" className="p-6">Vérification des droits…</p>;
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
  if (session?.role !== "ADMIN") {
    return (
      <main className="mx-auto flex w-full max-w-3xl flex-1 flex-col gap-4 p-6 sm:p-10">
        <Alert variant="error">
          La gestion des {title.toLowerCase()} est réservée aux administrateurs.
        </Alert>
        <Link className="text-primary underline" href="/">
          Retour à l’accueil
        </Link>
      </main>
    );
  }

  const columns = [
    {
      key: "nom",
      header: "Nom",
      render: (personne: Personne) => `${personne.prenom} ${personne.nom}`,
    },
    {
      key: "email",
      header: "E-mail",
      render: (personne: Personne) => personne.email,
    },
    ...(type === "etudiant"
      ? [{
          key: "niveau",
          header: "Niveau",
          render: (personne: Personne) =>
            isEtudiant(personne) ? personne.niveau : "",
        }]
      : [{
          key: "specialite",
          header: "Spécialité",
          render: (personne: Personne) =>
            !isEtudiant(personne) ? personne.specialite : "",
        }]),
    {
      key: "statut",
      header: "Statut",
      render: (personne: Personne) => personne.statut,
    },
    {
      key: "actions",
      header: "Actions",
      render: (personne: Personne) => (
        <Link
          href={`/${type === "etudiant" ? "etudiants" : "formateurs"}/${personne.id}/modifier`}
          className="text-primary underline"
        >
          Modifier
        </Link>
      ),
    },
  ];

  return (
    <main className="mx-auto flex w-full max-w-6xl flex-1 flex-col gap-6 p-6 sm:p-10">
      <header className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <h1 className="text-3xl font-semibold">{title}</h1>
          <p className="mt-2 text-sm text-muted-foreground">
            Recherchez et gérez les profils.
          </p>
        </div>
        <Link
          href={`/${type === "etudiant" ? "etudiants" : "formateurs"}/nouveau`}
          className="inline-flex min-h-10 items-center justify-center rounded-md bg-primary px-4 py-2 text-sm font-medium text-primary-foreground hover:bg-primary-hover focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-ring"
        >
          Ajouter
        </Link>
      </header>
      <form
        onSubmit={applyFilters}
        className="grid gap-4 rounded-lg border border-border bg-surface p-4 sm:grid-cols-2 lg:grid-cols-4"
      >
        <Input
          label="Recherche"
          name="q"
          value={filters.query}
          onChange={(event) =>
            setFilters((current) => ({ ...current, query: event.target.value }))
          }
          placeholder={
            type === "etudiant"
              ? "Nom, prénom ou e-mail"
              : "Nom, prénom, e-mail ou spécialité"
          }
        />
        {type === "etudiant" && (
          <label className="flex flex-col gap-1 text-sm font-medium">
            Niveau
            <select
              name="niveau"
              value={filters.niveau}
              onChange={(event) =>
                setFilters((current) => ({ ...current, niveau: event.target.value }))
              }
              className="min-h-10 rounded-md border border-input-border bg-surface px-3 text-sm"
            >
              <option value="">Tous les niveaux</option>
              {niveaux.map((item) => <option key={item} value={item}>{item}</option>)}
            </select>
          </label>
        )}
        <label className="flex flex-col gap-1 text-sm font-medium">
          Statut
          <select
            name="statut"
            value={filters.statut}
            onChange={(event) =>
              setFilters((current) => ({ ...current, statut: event.target.value }))
            }
            className="min-h-10 rounded-md border border-input-border bg-surface px-3 text-sm"
          >
            <option value="">Tous les statuts</option>
            {statuts.map((item) => <option key={item} value={item}>{item}</option>)}
          </select>
        </label>
        <div className="flex items-end">
          <Button type="submit" loading={loading}>Rechercher</Button>
        </div>
      </form>
      {error && <Alert variant="error">{error}</Alert>}
      {loading && <p role="status">Chargement des profils…</p>}
      {!loading && result && (
        <>
          <p className="text-sm text-muted-foreground">{result.totalElements} profil(s)</p>
          <Table
            caption={`Liste des ${title.toLowerCase()}`}
            columns={columns}
            rows={result.content}
            getRowKey={(personne) => personne.id}
            emptyMessage="Aucun profil ne correspond à la recherche."
          />
          <nav aria-label="Pagination" className="flex items-center justify-between gap-4">
            <span className="text-sm text-muted-foreground">
              Page {result.totalPages === 0 ? 0 : page + 1} sur {result.totalPages}
            </span>
            <div className="flex gap-2">
              <Button
                type="button"
                variant="secondary"
                disabled={page === 0}
                onClick={() => {
                  setLoading(true);
                  setError(null);
                  setPage((current) => Math.max(0, current - 1));
                }}
              >
                Précédent
              </Button>
              <Button
                type="button"
                variant="secondary"
                disabled={page + 1 >= result.totalPages}
                onClick={() => {
                  setLoading(true);
                  setError(null);
                  setPage((current) => current + 1);
                }}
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
