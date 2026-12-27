"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";

import { Alert } from "@/components/ui/Alert";
import { Button } from "@/components/ui/Button";
import { useToast } from "@/components/ui/Toast";
import { api } from "@/lib/api";
import { useSession } from "@/lib/session";
import type { Formation, Inscription, InscriptionCreate } from "@/lib/types";

function formatDate(value: string): string {
  return new Intl.DateTimeFormat("fr-FR", {
    dateStyle: "long",
    timeStyle: "short",
  }).format(new Date(value));
}

export function FormationDetail({ id }: { id: string }) {
  const router = useRouter();
  const { session } = useSession();
  const { showToast } = useToast();
  const [formation, setFormation] = useState<Formation | null>(null);
  const [loading, setLoading] = useState(true);
  const [deleting, setDeleting] = useState(false);
  const [enrolling, setEnrolling] = useState(false);
  const [enrolled, setEnrolled] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    api
      .get<Formation>(`/formations/${id}`)
      .then((response) => {
        if (active) setFormation(response);
      })
      .catch((requestError: unknown) => {
        if (active) {
          setError(
            requestError instanceof Error
              ? requestError.message
              : "Impossible de charger cette formation.",
          );
        }
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [id]);

  async function deleteFormation() {
    if (!formation || !window.confirm(`Supprimer « ${formation.titre} » ?`)) {
      return;
    }
    setDeleting(true);
    setError(null);
    try {
      await api.delete(`/formations/${formation.id}`);
      showToast("Formation supprimée.", "success");
      router.replace("/formations");
    } catch (requestError) {
      setError(
        requestError instanceof Error
          ? requestError.message
          : "Impossible de supprimer cette formation.",
      );
    } finally {
      setDeleting(false);
    }
  }

  async function enrol() {
    if (!formation || session?.role !== "ETUDIANT") return;
    const body: InscriptionCreate = {
      etudiantId: session.id,
      formationId: formation.id,
    };
    setEnrolling(true);
    setError(null);
    try {
      await api.post<Inscription>("/inscriptions", body);
      setEnrolled(true);
      showToast("Demande d’inscription enregistrée.", "success");
    } catch (requestError) {
      setError(
        requestError instanceof Error
          ? requestError.message
          : "Impossible de vous inscrire à cette formation.",
      );
    } finally {
      setEnrolling(false);
    }
  }

  if (loading) {
    return <p role="status" className="p-6">Chargement de la formation…</p>;
  }

  return (
    <main className="mx-auto flex w-full max-w-4xl flex-1 flex-col gap-6 p-6 sm:p-10">
      <Link href="/formations" className="text-sm text-primary underline">
        ← Toutes les formations
      </Link>
      {error && <Alert variant="error">{error}</Alert>}
      {enrolled && (
        <Alert variant="success">
          Votre demande est en attente de validation.{" "}
          <Link href="/inscriptions" className="underline">
            Voir mes inscriptions
          </Link>
        </Alert>
      )}
      {!formation && !error && (
        <Alert variant="error">Formation introuvable.</Alert>
      )}
      {formation && (
        <>
          <header className="flex flex-wrap items-start justify-between gap-4">
            <div>
              <p className="text-sm font-medium text-primary">{formation.categorie}</p>
              <h1 className="mt-1 text-3xl font-semibold">{formation.titre}</h1>
              <p className="mt-2 text-sm text-muted-foreground">
                {formation.niveau} · {formation.statut}
              </p>
            </div>
            {session?.role === "ADMIN" && (
              <div className="flex flex-wrap gap-2">
                <Link
                  href={`/formations/${formation.id}/modifier`}
                  className="inline-flex min-h-10 items-center rounded-md border border-border bg-surface px-4 py-2 text-sm font-medium hover:bg-muted"
                >
                  Modifier
                </Link>
                <Button
                  variant="danger"
                  loading={deleting}
                  onClick={() => void deleteFormation()}
                >
                  Supprimer
                </Button>
              </div>
            )}
            {session?.role === "ETUDIANT" &&
              formation.statut === "OUVERTE" &&
              !enrolled && (
                <Button loading={enrolling} onClick={() => void enrol()}>
                  S’inscrire
                </Button>
              )}
          </header>
          <section className="grid gap-6 rounded-lg border border-border bg-surface p-6 sm:grid-cols-2">
            <div className="sm:col-span-2">
              <h2 className="font-medium">Description</h2>
              <p className="mt-2 whitespace-pre-wrap text-sm text-muted-foreground">
                {formation.description}
              </p>
            </div>
            <Detail label="Formateur (référence)" value={formation.formateurId} />
            <Detail
              label="Prix"
              value={new Intl.NumberFormat("fr-FR", {
                style: "currency",
                currency: "EUR",
              }).format(formation.prix)}
            />
            <Detail label="Durée" value={`${formation.dureeHeures} heures`} />
            <Detail label="Capacité maximale" value={String(formation.capaciteMax)} />
            <Detail label="Début" value={formatDate(formation.dateDebut)} />
            <Detail label="Fin" value={formatDate(formation.dateFin)} />
          </section>
        </>
      )}
    </main>
  );
}

function Detail({ label, value }: { label: string; value: string }) {
  return (
    <div>
      <h2 className="text-sm font-medium">{label}</h2>
      <p className="mt-1 break-all text-sm text-muted-foreground">{value}</p>
    </div>
  );
}
