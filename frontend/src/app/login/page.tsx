"use client";

import { useEffect, useState, type FormEvent } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";

import { Alert } from "@/components/ui/Alert";
import { Button } from "@/components/ui/Button";
import { Input } from "@/components/ui/Input";
import { useSession } from "@/lib/session";

export default function LoginPage() {
  const router = useRouter();
  const { status, error, clearError, login } = useSession();
  const [email, setEmail] = useState("");
  const [motDePasse, setMotDePasse] = useState("");
  const [pending, setPending] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);

  useEffect(() => {
    if (status === "authenticated") {
      router.replace("/");
    }
  }, [router, status]);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setPending(true);
    setFormError(null);
    clearError();
    try {
      // Stays pending on success: the provider is loading the home page.
      await login({ email, motDePasse });
    } catch (submitError) {
      setFormError(
        submitError instanceof Error
          ? submitError.message
          : "La connexion a échoué.",
      );
      setPending(false);
    }
  }

  return (
    <main className="flex flex-1 items-center justify-center p-6">
      <section className="w-full max-w-md rounded-xl border border-border bg-surface p-6 shadow-sm sm:p-8">
        <div className="mb-6">
          <h1 className="text-2xl font-semibold">Connexion</h1>
          <p className="mt-2 text-sm text-muted-foreground">
            Connectez-vous à votre espace de formation.
          </p>
        </div>
        {(formError || error) && (
          <Alert variant="error" className="mb-5">
            {formError ?? error}
          </Alert>
        )}
        {/* method="post": before hydration, never put the password in the URL. */}
        <form
          className="flex flex-col gap-5"
          method="post"
          onSubmit={handleSubmit}
        >
          <Input
            label="Adresse e-mail"
            name="email"
            type="email"
            autoComplete="username"
            required
            value={email}
            onChange={(event) => setEmail(event.target.value)}
          />
          <Input
            label="Mot de passe"
            name="motDePasse"
            type="password"
            autoComplete="current-password"
            required
            value={motDePasse}
            onChange={(event) => setMotDePasse(event.target.value)}
          />
          <Button type="submit" loading={pending} className="w-full">
            Se connecter
          </Button>
        </form>
        <p className="mt-5 text-center text-sm text-muted-foreground">
          Étudiant sans compte ?{" "}
          <Link className="text-primary underline" href="/register">
            Créer un compte
          </Link>
        </p>
      </section>
    </main>
  );
}
