"use client";

import { useCallback, useEffect, useState, type FormEvent } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";

import { Alert } from "@/components/ui/Alert";
import { Button } from "@/components/ui/Button";
import { Input } from "@/components/ui/Input";
import { useToast } from "@/components/ui/Toast";
import { ApiRequestError, api } from "@/lib/api";
import { useSession } from "@/lib/session";
import type { Etudiant, Formateur, Niveau } from "@/lib/types";

type PersonneType = "etudiant" | "formateur";
type Personne = Etudiant | Formateur;

const emptyValues = {
  nom: "",
  prenom: "",
  email: "",
  motDePasse: "",
  niveau: "L1" as Niveau,
  specialite: "",
};

// The API uses the same code for every 409: only the message identifies a duplicate.
const DUPLICATE_EMAIL_MESSAGE = "Adresse email déjà utilisée.";

export function PersonneForm({
  type,
  id,
}: {
  type: PersonneType;
  id?: string;
}) {
  const router = useRouter();
  const { session, status, error: sessionError } = useSession();
  const { showToast } = useToast();
  const path = type === "etudiant" ? "/etudiants" : "/formateurs";
  const title = type === "etudiant" ? "étudiant" : "formateur";
  const [values, setValues] = useState(emptyValues);
  const [loading, setLoading] = useState(Boolean(id));
  const [saving, setSaving] = useState(false);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});

  useEffect(() => {
    if (status === "unauthenticated") router.replace("/login");
  }, [router, status]);

  // The route may be kept alive by Next.js: do not retain the password or the input.
  const resetForm = useCallback(() => {
    setValues(emptyValues);
    setFieldErrors({});
    setError(null);
  }, []);

  // Runs when the route is hidden or unmounted, browser back button included.
  useEffect(() => resetForm, [id, resetForm]);

  useEffect(() => {
    if (!id || status !== "authenticated" || session?.role !== "ADMIN") return;
    let active = true;
    api
      .get<Personne>(`${path}/${id}`)
      .then((personne) => {
        if (!active) return;
        setValues((current) => ({
          ...current,
          nom: personne.nom,
          prenom: personne.prenom,
          email: personne.email,
          niveau: "niveau" in personne ? personne.niveau : current.niveau,
          specialite: "specialite" in personne ? personne.specialite : current.specialite,
        }));
      })
      .catch((requestError: unknown) => {
        if (active) {
          setLoadError(
            requestError instanceof Error
              ? requestError.message
              : `Impossible de charger le profil du ${title}.`,
          );
        }
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
      // Start the next load from a clean state, without the previous error.
      setLoadError(null);
      setLoading(true);
    };
  }, [id, path, session?.role, status, title]);

  function update(field: keyof typeof values, value: string) {
    setValues((current) => ({ ...current, [field]: value }));
    setFieldErrors((current) => {
      if (!(field in current)) return current;
      const next = { ...current };
      delete next[field];
      return next;
    });
  }

  function leave() {
    resetForm();
    router.push(path);
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(null);
    setFieldErrors({});
    setSaving(true);
    const body = {
      nom: values.nom.trim(),
      prenom: values.prenom.trim(),
      email: values.email.trim(),
      ...(type === "etudiant"
        ? { niveau: values.niveau }
        : { specialite: values.specialite.trim() }),
      ...(!id ? { motDePasse: values.motDePasse } : {}),
    };
    try {
      if (id) await api.put<Personne>(`${path}/${id}`, body);
      else await api.post<Personne>(path, body);
      showToast(`Profil du ${title} ${id ? "modifié" : "créé"}.`, "success");
      leave();
    } catch (requestError) {
      if (
        requestError instanceof ApiRequestError &&
        requestError.status === 409 &&
        requestError.message === DUPLICATE_EMAIL_MESSAGE
      ) {
        setFieldErrors({ email: requestError.message });
      } else if (requestError instanceof ApiRequestError) {
        setFieldErrors(
          Object.fromEntries(
            requestError.fieldErrors.map(({ field, message }) => [field, message]),
          ),
        );
        setError(requestError.message);
      } else {
        setError(
          requestError instanceof Error
            ? requestError.message
            : `Impossible d'enregistrer le profil du ${title}.`,
        );
      }
    } finally {
      setSaving(false);
    }
  }

  if (status === "loading") {
    return <p role="status" className="p-6">Vérification des droits…</p>;
  }
  if (status === "unauthenticated") return null;
  if (status === "error") {
    return (
      <main className="mx-auto flex w-full max-w-2xl flex-1 flex-col gap-4 p-6 sm:p-10">
        <h1 className="text-2xl font-semibold">Session indisponible</h1>
        <Alert variant="error">{sessionError}</Alert>
      </main>
    );
  }
  if (session?.role !== "ADMIN") {
    return (
      <main className="mx-auto flex w-full max-w-2xl flex-1 flex-col gap-4 p-6 sm:p-10">
        <Alert variant="error">Cette action est réservée aux administrateurs.</Alert>
        <Link className="text-primary underline" href={path}>Retour à la liste</Link>
      </main>
    );
  }
  if (loading) return <p role="status" className="p-6">Chargement du profil…</p>;
  if (loadError) {
    return (
      <main className="mx-auto flex w-full max-w-2xl flex-1 flex-col gap-4 p-6 sm:p-10">
        <Alert variant="error">{loadError}</Alert>
        <Link className="text-primary underline" href={path}>Retour à la liste</Link>
      </main>
    );
  }

  return (
    <main className="mx-auto flex w-full max-w-2xl flex-1 flex-col gap-6 p-6 sm:p-10">
      <h1 className="text-3xl font-semibold">{id ? "Modifier" : "Ajouter"} un {title}</h1>
      {error && <Alert variant="error">{error}</Alert>}
      <form onSubmit={submit} className="grid gap-5 rounded-lg border border-border bg-surface p-5 sm:grid-cols-2">
        <Input label="Prénom" name="prenom" required value={values.prenom} error={fieldErrors.prenom} onChange={(event) => update("prenom", event.target.value)} />
        <Input label="Nom" name="nom" required value={values.nom} error={fieldErrors.nom} onChange={(event) => update("nom", event.target.value)} />
        <Input label="Adresse e-mail" name="email" type="email" autoComplete="email" required value={values.email} error={fieldErrors.email} onChange={(event) => update("email", event.target.value)} />
        {!id && (
          <Input label="Mot de passe" name="motDePasse" type="password" autoComplete="new-password" minLength={8} required value={values.motDePasse} error={fieldErrors.motDePasse} onChange={(event) => update("motDePasse", event.target.value)} />
        )}
        {type === "etudiant" ? (
          <label className="flex flex-col gap-1 text-sm font-medium sm:col-span-2">
            Niveau
            <select name="niveau" value={values.niveau} onChange={(event) => update("niveau", event.target.value)} className="min-h-10 rounded-md border border-input-border bg-surface px-3 text-sm">
              {(["L1", "L2", "L3", "M1", "M2"] as const).map((niveau) => <option key={niveau} value={niveau}>{niveau}</option>)}
            </select>
          </label>
        ) : (
          <Input label="Spécialité" name="specialite" required value={values.specialite} error={fieldErrors.specialite} wrapperClassName="sm:col-span-2" onChange={(event) => update("specialite", event.target.value)} />
        )}
        <div className="flex flex-wrap gap-3 sm:col-span-2">
          <Button type="submit" loading={saving}>Enregistrer</Button>
          <Button type="button" variant="secondary" onClick={leave}>Annuler</Button>
        </div>
      </form>
    </main>
  );
}
