"use client";

import { useEffect, useState, type FormEvent } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";

import { Alert } from "@/components/ui/Alert";
import { Button } from "@/components/ui/Button";
import { Input } from "@/components/ui/Input";
import { useToast } from "@/components/ui/Toast";
import { ApiRequestError, api } from "@/lib/api";
import { useSession } from "@/lib/session";
import type {
  Formation,
  FormationWrite,
  Niveau,
  Page,
  StatutFormation,
} from "@/lib/types";

interface FormationFormProps {
  formationId?: string;
}

interface InstructorOption {
  id: string;
  nom: string;
  prenom: string;
  statut: string;
}

interface FormValues {
  titre: string;
  description: string;
  categorie: string;
  niveau: Niveau;
  prix: string;
  dureeHeures: string;
  capaciteMax: string;
  formateurId: string;
  dateDebut: string;
  dateFin: string;
  statut: StatutFormation;
}

const niveaux: Niveau[] = ["L1", "L2", "L3", "M1", "M2"];
const statuts: StatutFormation[] = [
  "BROUILLON",
  "OUVERTE",
  "TERMINEE",
  "ANNULEE",
];

function emptyValues(): FormValues {
  return {
    titre: "",
    description: "",
    categorie: "",
    niveau: "L1",
    prix: "0",
    dureeHeures: "1",
    capaciteMax: "1",
    formateurId: "",
    dateDebut: "",
    dateFin: "",
    statut: "BROUILLON",
  };
}

function toLocalDateTime(value: string): string {
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return "";
  const pad = (part: number) => String(part).padStart(2, "0");
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`;
}

function fromLocalDateTime(value: string): string {
  return new Date(value).toISOString();
}

function toValues(formation: Formation): FormValues {
  return {
    titre: formation.titre,
    description: formation.description,
    categorie: formation.categorie,
    niveau: formation.niveau,
    prix: String(formation.prix),
    dureeHeures: String(formation.dureeHeures),
    capaciteMax: String(formation.capaciteMax),
    formateurId: formation.formateurId,
    dateDebut: toLocalDateTime(formation.dateDebut),
    dateFin: toLocalDateTime(formation.dateFin),
    statut: formation.statut,
  };
}

function fieldErrorsFrom(error: unknown): Record<string, string> {
  if (!(error instanceof ApiRequestError)) return {};
  return Object.fromEntries(
    error.fieldErrors.map(({ field, message }) => [field, message]),
  );
}

export function FormationForm({ formationId }: FormationFormProps) {
  const router = useRouter();
  const { session, status } = useSession();
  const { showToast } = useToast();
  const [values, setValues] = useState<FormValues>(emptyValues);
  const [instructors, setInstructors] = useState<InstructorOption[]>([]);
  const [loading, setLoading] = useState(Boolean(formationId));
  const [saving, setSaving] = useState(false);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [submitError, setSubmitError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});

  useEffect(() => {
    if (status !== "authenticated" || session?.role !== "ADMIN") return;
    let active = true;
    async function load() {
      setLoading(true);
      setLoadError(null);
      try {
        const [instructorPage, formation] = await Promise.all([
          api.get<Page<InstructorOption>>("/formateurs", {
            statut: "ACTIF",
            page: 0,
            size: 100,
            sort: "nom,asc",
          }),
          formationId
            ? api.get<Formation>(`/formations/${formationId}`)
            : Promise.resolve(null),
        ]);
        const options = [...instructorPage.content];
        // Keep the current instructor selectable even when it is not ACTIF:
        // the API accepts an unchanged assignment.
        if (formation && !options.some(({ id }) => id === formation.formateurId)) {
          options.push(
            await api
              .get<InstructorOption>(`/formateurs/${formation.formateurId}`)
              .catch(() => ({
                id: formation.formateurId,
                prenom: "Formateur",
                nom: "actuel (indisponible)",
                statut: "",
              })),
          );
        }
        if (!active) return;
        setInstructors(options);
        if (formation) setValues(toValues(formation));
      } catch (error) {
        if (active) {
          setLoadError(
            error instanceof Error
              ? error.message
              : "Impossible de charger les données du formulaire.",
          );
        }
      } finally {
        if (active) setLoading(false);
      }
    }
    void load();
    return () => {
      active = false;
    };
  }, [formationId, session?.role, status]);

  function update<K extends keyof FormValues>(key: K, value: FormValues[K]) {
    setValues((current) => ({ ...current, [key]: value }));
    setFieldErrors((current) => {
      if (!(key in current)) return current;
      const next = { ...current };
      delete next[key];
      return next;
    });
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSubmitError(null);
    setFieldErrors({});

    if (new Date(values.dateFin) <= new Date(values.dateDebut)) {
      setFieldErrors({ dateFin: "La date de fin doit être après la date de début." });
      return;
    }

    const body: FormationWrite = {
      titre: values.titre.trim(),
      description: values.description.trim(),
      categorie: values.categorie.trim(),
      niveau: values.niveau,
      prix: Number(values.prix),
      dureeHeures: Number(values.dureeHeures),
      capaciteMax: Number(values.capaciteMax),
      formateurId: values.formateurId,
      dateDebut: fromLocalDateTime(values.dateDebut),
      dateFin: fromLocalDateTime(values.dateFin),
      statut: values.statut,
    };

    setSaving(true);
    try {
      const saved = formationId
        ? await api.put<Formation>(`/formations/${formationId}`, body)
        : await api.post<Formation>("/formations", body);
      showToast(
        formationId ? "Formation mise à jour." : "Formation créée.",
        "success",
      );
      router.replace(`/formations/${saved.id}`);
    } catch (error) {
      setFieldErrors(fieldErrorsFrom(error));
      setSubmitError(
        error instanceof Error
          ? error.message
          : "Impossible d'enregistrer la formation.",
      );
    } finally {
      setSaving(false);
    }
  }

  if (status === "loading") {
    return <p role="status" className="p-6">Vérification des droits…</p>;
  }
  if (status !== "authenticated" || session?.role !== "ADMIN") {
    return (
      <main className="mx-auto flex w-full max-w-2xl flex-1 flex-col gap-4 p-6 sm:p-10">
        <Alert variant="error">Cette action est réservée aux administrateurs.</Alert>
        <Link className="text-primary underline" href="/formations">
          Retour aux formations
        </Link>
      </main>
    );
  }
  if (loading) {
    return <p role="status" className="p-6">Chargement du formulaire…</p>;
  }
  if (loadError) {
    return (
      <main className="mx-auto flex w-full max-w-2xl flex-1 flex-col gap-4 p-6 sm:p-10">
        <Alert variant="error">{loadError}</Alert>
        <Link className="text-primary underline" href="/formations">
          Retour aux formations
        </Link>
      </main>
    );
  }

  const title = formationId ? "Modifier la formation" : "Ajouter une formation";

  return (
    <main className="mx-auto flex w-full max-w-3xl flex-1 flex-col gap-6 p-6 sm:p-10">
      <header>
        <h1 className="text-3xl font-semibold">{title}</h1>
      </header>
      {submitError && <Alert variant="error">{submitError}</Alert>}
      <form
        className="grid gap-5 rounded-lg border border-border bg-surface p-5 sm:grid-cols-2"
        onSubmit={submit}
      >
        <Input
          label="Titre"
          name="titre"
          required
          value={values.titre}
          error={fieldErrors.titre}
          onChange={(event) => update("titre", event.target.value)}
        />
        <Input
          label="Catégorie"
          name="categorie"
          required
          value={values.categorie}
          error={fieldErrors.categorie}
          onChange={(event) => update("categorie", event.target.value)}
        />
        <label className="flex flex-col gap-1 text-sm font-medium">
          Description
          <textarea
            name="description"
            required
            rows={5}
            value={values.description}
            onChange={(event) => update("description", event.target.value)}
            aria-invalid={Boolean(fieldErrors.description)}
            aria-describedby={fieldErrors.description ? "description-error" : undefined}
            className="rounded-md border border-input-border bg-surface px-3 py-2 text-sm"
          />
          {fieldErrors.description && (
            <span id="description-error" role="alert" className="text-xs text-danger">
              {fieldErrors.description}
            </span>
          )}
        </label>
        <label className="flex flex-col gap-1 text-sm font-medium">
          Niveau
          <select
            name="niveau"
            value={values.niveau}
            onChange={(event) => update("niveau", event.target.value as Niveau)}
            className="min-h-10 rounded-md border border-input-border bg-surface px-3 text-sm"
          >
            {niveaux.map((niveau) => (
              <option key={niveau} value={niveau}>{niveau}</option>
            ))}
          </select>
        </label>
        <Input
          label="Prix (€)"
          name="prix"
          type="number"
          min="0"
          step="0.01"
          required
          value={values.prix}
          error={fieldErrors.prix}
          onChange={(event) => update("prix", event.target.value)}
        />
        <Input
          label="Durée (heures)"
          name="dureeHeures"
          type="number"
          min="1"
          step="1"
          required
          value={values.dureeHeures}
          error={fieldErrors.dureeHeures}
          onChange={(event) => update("dureeHeures", event.target.value)}
        />
        <Input
          label="Capacité maximale"
          name="capaciteMax"
          type="number"
          min="1"
          step="1"
          required
          value={values.capaciteMax}
          error={fieldErrors.capaciteMax}
          onChange={(event) => update("capaciteMax", event.target.value)}
        />
        <label className="flex flex-col gap-1 text-sm font-medium">
          Formateur
          <select
            name="formateurId"
            required
            value={values.formateurId}
            onChange={(event) => update("formateurId", event.target.value)}
            aria-invalid={Boolean(fieldErrors.formateurId)}
            className="min-h-10 rounded-md border border-input-border bg-surface px-3 text-sm"
          >
            <option value="">Sélectionner un formateur</option>
            {instructors.map((instructor) => (
              <option key={instructor.id} value={instructor.id}>
                {instructor.prenom} {instructor.nom}
                {instructor.statut === "INACTIF" ? " (inactif)" : ""}
              </option>
            ))}
          </select>
          {fieldErrors.formateurId && (
            <span role="alert" className="text-xs text-danger">
              {fieldErrors.formateurId}
            </span>
          )}
        </label>
        <Input
          label="Date et heure de début"
          name="dateDebut"
          type="datetime-local"
          required
          value={values.dateDebut}
          error={fieldErrors.dateDebut}
          onChange={(event) => update("dateDebut", event.target.value)}
        />
        <Input
          label="Date et heure de fin"
          name="dateFin"
          type="datetime-local"
          required
          value={values.dateFin}
          error={fieldErrors.dateFin}
          onChange={(event) => update("dateFin", event.target.value)}
        />
        <label className="flex flex-col gap-1 text-sm font-medium">
          Statut
          <select
            name="statut"
            value={values.statut}
            onChange={(event) =>
              update("statut", event.target.value as StatutFormation)
            }
            className="min-h-10 rounded-md border border-input-border bg-surface px-3 text-sm"
          >
            {statuts.map((statut) => (
              <option key={statut} value={statut}>{statut}</option>
            ))}
          </select>
        </label>
        <div className="flex flex-wrap gap-3 sm:col-span-2">
          <Button type="submit" loading={saving}>
            Enregistrer
          </Button>
          <Button
            type="button"
            variant="secondary"
            onClick={() =>
              router.push(
                formationId ? `/formations/${formationId}` : "/formations",
              )
            }
          >
            Annuler
          </Button>
        </div>
      </form>
    </main>
  );
}
