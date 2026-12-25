"use client";

import { useEffect, useRef, useState, type FormEvent } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";

import { Alert } from "@/components/ui/Alert";
import { Button } from "@/components/ui/Button";
import { Input } from "@/components/ui/Input";
import { useToast } from "@/components/ui/Toast";
import { ApiRequestError, api } from "@/lib/api";
import { useSession } from "@/lib/session";
import type { Niveau } from "@/lib/types";

const niveaux: Niveau[] = ["L1", "L2", "L3", "M1", "M2"];

interface FormValues {
  nom: string;
  prenom: string;
  email: string;
  motDePasse: string;
  niveau: Niveau | "";
}

type FieldErrors = Partial<Record<keyof FormValues, string>>;

const emptyValues: FormValues = {
  nom: "",
  prenom: "",
  email: "",
  motDePasse: "",
  niveau: "",
};

/** Mirrors the backend constraints of `POST /auth/register`. */
function validate(values: FormValues): FieldErrors {
  const errors: FieldErrors = {};
  if (!values.nom.trim()) errors.nom = "Le nom est obligatoire.";
  if (!values.prenom.trim()) errors.prenom = "Le prénom est obligatoire.";
  if (!/^[^\s@]+@[^\s@]+$/.test(values.email.trim())) {
    errors.email = "Saisissez une adresse e-mail valide.";
  }
  if (!values.motDePasse.trim() || values.motDePasse.length < 8) {
    errors.motDePasse = "Le mot de passe doit contenir au moins 8 caractères.";
  } else if (new TextEncoder().encode(values.motDePasse).length > 72) {
    errors.motDePasse = "Le mot de passe est trop long.";
  }
  if (!values.niveau) errors.niveau = "Choisissez un niveau.";
  return errors;
}

export default function RegisterPage() {
  const router = useRouter();
  const { status } = useSession();
  const { showToast } = useToast();
  const formRef = useRef<HTMLFormElement>(null);
  const [values, setValues] = useState<FormValues>(emptyValues);
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [pending, setPending] = useState(false);

  useEffect(() => {
    if (status === "authenticated") {
      router.replace("/");
    }
  }, [router, status]);

  // Move focus to the first invalid field so keyboard users land on the error.
  useEffect(() => {
    formRef.current
      ?.querySelector<HTMLElement>('[aria-invalid="true"]')
      ?.focus();
  }, [fieldErrors]);

  function update<K extends keyof FormValues>(key: K, value: FormValues[K]) {
    setValues((current) => ({ ...current, [key]: value }));
    setFieldErrors((current) =>
      current[key] ? { ...current, [key]: undefined } : current,
    );
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setFormError(null);
    const errors = validate(values);
    setFieldErrors(errors);
    if (Object.keys(errors).length > 0) return;

    setPending(true);
    try {
      await api.post("/auth/register", {
        nom: values.nom.trim(),
        prenom: values.prenom.trim(),
        email: values.email.trim(),
        motDePasse: values.motDePasse,
        niveau: values.niveau,
      });
      showToast("Compte créé. Vous pouvez vous connecter.", "success");
      // The route may be kept alive by Next.js: do not retain the password.
      setValues(emptyValues);
      router.replace("/login");
    } catch (error) {
      if (error instanceof ApiRequestError && error.status === 409) {
        setFieldErrors({ email: "Cette adresse e-mail est déjà utilisée." });
      } else if (error instanceof ApiRequestError) {
        setFieldErrors(
          Object.fromEntries(
            error.fieldErrors.map(({ field, message }) => [field, message]),
          ),
        );
        setFormError(error.message);
      } else {
        setFormError("La création du compte a échoué.");
      }
    } finally {
      setPending(false);
    }
  }

  return (
    <main className="flex flex-1 items-center justify-center p-6">
      <section className="w-full max-w-md rounded-xl border border-border bg-surface p-6 shadow-sm sm:p-8">
        <div className="mb-6">
          <h1 className="text-2xl font-semibold">Créer un compte</h1>
          <p className="mt-2 text-sm text-muted-foreground">
            Inscription réservée aux étudiants. Tous les champs sont
            obligatoires.
          </p>
        </div>
        {formError && (
          <Alert variant="error" className="mb-5">
            {formError}
          </Alert>
        )}
        <form
          ref={formRef}
          className="flex flex-col gap-5"
          noValidate
          // Before hydration, never put the password in the URL.
          method="post"
          onSubmit={handleSubmit}
        >
          <Input
            label="Nom"
            name="nom"
            autoComplete="family-name"
            required
            value={values.nom}
            error={fieldErrors.nom}
            onChange={(event) => update("nom", event.target.value)}
          />
          <Input
            label="Prénom"
            name="prenom"
            autoComplete="given-name"
            required
            value={values.prenom}
            error={fieldErrors.prenom}
            onChange={(event) => update("prenom", event.target.value)}
          />
          <Input
            label="Adresse e-mail"
            name="email"
            type="email"
            autoComplete="email"
            required
            value={values.email}
            error={fieldErrors.email}
            onChange={(event) => update("email", event.target.value)}
          />
          <Input
            label="Mot de passe"
            name="motDePasse"
            type="password"
            autoComplete="new-password"
            hint="8 caractères minimum."
            required
            value={values.motDePasse}
            error={fieldErrors.motDePasse}
            onChange={(event) => update("motDePasse", event.target.value)}
          />
          <div className="flex flex-col gap-1">
            <label htmlFor="niveau" className="text-sm font-medium">
              Niveau
              <span aria-hidden="true" className="text-danger">
                {" "}
                *
              </span>
            </label>
            <select
              id="niveau"
              name="niveau"
              required
              value={values.niveau}
              onChange={(event) =>
                update("niveau", event.target.value as Niveau | "")
              }
              aria-invalid={fieldErrors.niveau ? true : undefined}
              aria-describedby={fieldErrors.niveau ? "niveau-error" : undefined}
              className={`min-h-10 rounded-md border bg-surface px-3 text-sm focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-ring ${
                fieldErrors.niveau ? "border-danger" : "border-input-border"
              }`}
            >
              <option value="">Sélectionner un niveau</option>
              {niveaux.map((niveau) => (
                <option key={niveau} value={niveau}>
                  {niveau}
                </option>
              ))}
            </select>
            {fieldErrors.niveau && (
              <p
                id="niveau-error"
                role="alert"
                className="text-xs font-medium text-danger"
              >
                {fieldErrors.niveau}
              </p>
            )}
          </div>
          <Button type="submit" loading={pending} className="w-full">
            Créer mon compte
          </Button>
        </form>
        <p className="mt-5 text-center text-sm text-muted-foreground">
          Déjà un compte ?{" "}
          <Link className="text-primary underline" href="/login">
            Se connecter
          </Link>
        </p>
      </section>
    </main>
  );
}
