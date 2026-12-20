"use client";

import { useEffect, useState, type FormEvent } from "react";
import Link from "next/link";

import { Alert } from "@/components/ui/Alert";
import { Button } from "@/components/ui/Button";
import { Input } from "@/components/ui/Input";
import { Table } from "@/components/ui/Table";
import { api } from "@/lib/api";
import type {
  Formation,
  Niveau,
  Page,
  StatutFormation,
} from "@/lib/types";
import { useSession } from "@/lib/session";

const niveaux: Niveau[] = ["L1", "L2", "L3", "M1", "M2"];
const statuts: StatutFormation[] = [
  "BROUILLON",
  "OUVERTE",
  "TERMINEE",
  "ANNULEE",
];

interface Filters {
  q: string;
  categorie: string;
  niveau: string;
  statut: string;
  sort: string;
}

const initialFilters: Filters = {
  q: "",
  categorie: "",
  niveau: "",
  statut: "",
  sort: "titre,asc",
};

function formatDate(value: string): string {
  return new Intl.DateTimeFormat("fr-FR", { dateStyle: "medium" }).format(
    new Date(value),
  );
}

export function FormationList() {
  const { session } = useSession();
  const [filters, setFilters] = useState(initialFilters);
  const [appliedFilters, setAppliedFilters] = useState(initialFilters);
  const [page, setPage] = useState(0);
  const [result, setResult] = useState<Page<Formation> | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    api
      .get<Page<Formation>>("/formations", {
        q: appliedFilters.q || undefined,
        categorie: appliedFilters.categorie || undefined,
        niveau: appliedFilters.niveau || undefined,
        statut: appliedFilters.statut || undefined,
        page,
        size: 20,
        sort: appliedFilters.sort,
      })
      .then((response) => {
        if (active) setResult(response);
      })
      .catch((requestError: unknown) => {
        if (active) {
          setError(
            requestError instanceof Error
              ? requestError.message
              : "Impossible de charger les formations.",
          );
        }
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [appliedFilters, page]);

  function applyFilters(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setLoading(true);
    setError(null);
    setPage(0);
    setAppliedFilters({ ...filters });
  }

  const columns = [
    {
      key: "titre",
      header: "Formation",
      render: (formation: Formation) => (
        <Link
          className="font-medium text-primary underline-offset-4 hover:underline"
          href={`/formations/${formation.id}`}
        >
          {formation.titre}
        </Link>
      ),
    },
    {
      key: "categorie",
      header: "Catégorie",
      render: (formation: Formation) => formation.categorie,
    },
    {
      key: "niveau",
      header: "Niveau",
      render: (formation: Formation) => formation.niveau,
    },
    {
      key: "debut",
      header: "Début",
      render: (formation: Formation) => formatDate(formation.dateDebut),
    },
    {
      key: "prix",
      header: "Prix",
      render: (formation: Formation) =>
        new Intl.NumberFormat("fr-FR", {
          style: "currency",
          currency: "EUR",
        }).format(formation.prix),
    },
    {
      key: "statut",
      header: "Statut",
      render: (formation: Formation) => formation.statut,
    },
  ];

  return (
    <main className="mx-auto flex w-full max-w-6xl flex-1 flex-col gap-6 p-6 sm:p-10">
      <header className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <h1 className="text-3xl font-semibold">Formations</h1>
          <p className="mt-2 text-sm text-muted-foreground">
            Recherchez et consultez les formations disponibles.
          </p>
        </div>
        {session?.role === "ADMIN" && (
          <Link
            href="/formations/nouvelle"
            className="inline-flex min-h-10 items-center justify-center rounded-md bg-primary px-4 py-2 text-sm font-medium text-primary-foreground hover:bg-primary-hover focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-ring"
          >
            Ajouter une formation
          </Link>
        )}
      </header>

      <form
        onSubmit={applyFilters}
        className="grid gap-4 rounded-lg border border-border bg-surface p-4 sm:grid-cols-2 lg:grid-cols-5"
      >
        <Input
          label="Recherche"
          name="q"
          value={filters.q}
          onChange={(event) =>
            setFilters((current) => ({ ...current, q: event.target.value }))
          }
          placeholder="Titre ou description"
        />
        <Input
          label="Catégorie"
          name="categorie"
          value={filters.categorie}
          onChange={(event) =>
            setFilters((current) => ({
              ...current,
              categorie: event.target.value,
            }))
          }
        />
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
            {niveaux.map((niveau) => (
              <option key={niveau} value={niveau}>
                {niveau}
              </option>
            ))}
          </select>
        </label>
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
            {statuts.map((statut) => (
              <option key={statut} value={statut}>
                {statut}
              </option>
            ))}
          </select>
        </label>
        <label className="flex flex-col gap-1 text-sm font-medium">
          Trier par
          <select
            name="sort"
            value={filters.sort}
            onChange={(event) =>
              setFilters((current) => ({ ...current, sort: event.target.value }))
            }
            className="min-h-10 rounded-md border border-input-border bg-surface px-3 text-sm"
          >
            <option value="titre,asc">Titre (A-Z)</option>
            <option value="titre,desc">Titre (Z-A)</option>
            <option value="categorie,asc">Catégorie</option>
            <option value="niveau,asc">Niveau</option>
            <option value="prix,asc">Prix croissant</option>
            <option value="prix,desc">Prix décroissant</option>
            <option value="dateDebut,asc">Date de début</option>
          </select>
        </label>
        <div className="flex items-end gap-2 sm:col-span-2 lg:col-span-5">
          <Button type="submit" loading={loading}>
            Rechercher
          </Button>
          <Button
            type="button"
            variant="secondary"
            onClick={() => {
              setLoading(true);
              setError(null);
              setFilters(initialFilters);
              setAppliedFilters({ ...initialFilters });
              setPage(0);
            }}
          >
            Réinitialiser
          </Button>
        </div>
      </form>

      {error && <Alert variant="error">{error}</Alert>}
      {loading && <p role="status">Chargement des formations…</p>}
      {!loading && result && (
        <>
          <p className="text-sm text-muted-foreground">
            {result.totalElements} formation(s)
          </p>
          <Table
            caption="Liste des formations"
            columns={columns}
            rows={result.content}
            getRowKey={(formation) => formation.id}
            emptyMessage="Aucune formation ne correspond à votre recherche."
          />
          <nav
            aria-label="Pagination des formations"
            className="flex items-center justify-between gap-4"
          >
            <p className="text-sm text-muted-foreground">
              Page {result.totalPages === 0 ? 0 : page + 1} sur {result.totalPages}
            </p>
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
