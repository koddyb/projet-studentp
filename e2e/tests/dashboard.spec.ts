import { randomUUID } from "node:crypto";
import type { Page } from "@playwright/test";

import { expect, test } from "./regles/support";

const api = process.env.E2E_API_URL ?? "http://localhost:8080";

test("student dashboard shows personal metrics, not admin statistics", async ({
  page,
  request,
  scenario,
}) => {
  const email = `dashboard-${randomUUID()}@example.test`;
  const password = "e2e-password-123";
  const csrfResponse = await request.get(`${api}/auth/csrf`);
  expect(csrfResponse.ok()).toBeTruthy();
  const { token } = (await csrfResponse.json()) as { token: string };
  const registration = await scenario.registerStudent(page, email, () =>
    request.post(`${api}/auth/register`, {
      data: {
        nom: "Test",
        prenom: "Dashboard",
        email,
        motDePasse: password,
        niveau: "L1",
      },
      headers: { "X-CSRF-Token": token },
    }),
  );
  expect(registration.status()).toBe(201);

  await page.goto("/login");
  await page.getByLabel("Adresse e-mail").fill(email);
  await page.getByLabel("Mot de passe").fill(password);
  await page.getByRole("button", { name: "Se connecter" }).click();
  await page.waitForURL("/");
  await page.goto("/dashboard");

  await expect(page.getByRole("heading", { name: "Tableau de bord" })).toBeVisible();
  await expect(page.getByRole("heading", { name: "Mon parcours" })).toBeVisible();
  await expect(page.getByText("Vue personnalisée pour Étudiant.")).toBeVisible();
  await expect(page.getByText(/Votre moyenne est indisponible/)).toBeVisible();
  await expect(page.getByText("Moyenne générale")).toBeVisible();
  await expect(page.getByText("Formateurs", { exact: true })).toHaveCount(0);
  await expect(page.getByText("Formations par catégorie")).toHaveCount(0);
});

type Reply = { status?: number; body: unknown };

/** Answers every API call from fixed replies, to reach states the seed lacks. */
async function mockApi(page: Page, replies: Record<string, () => Reply>) {
  const appUrl = process.env.E2E_BASE_URL ?? "http://localhost:3000";
  // Only a presence check for the proxy: the mocked API never reads it.
  await page
    .context()
    .addCookies([{ name: "formation_session", value: "mocked", url: appUrl }]);
  await page.route(`${api}/**`, async (route) => {
    const path = new URL(route.request().url()).pathname;
    const reply = replies[path]?.() ?? apiError(404, "Ressource introuvable.");
    await route.fulfill({
      status: reply.status ?? 200,
      json: reply.body,
      headers: {
        "Access-Control-Allow-Origin": new URL(appUrl).origin,
        "Access-Control-Allow-Credentials": "true",
      },
    });
  });
}

function apiError(status: number, message: string): Reply {
  return { status, body: { status, code: "ERROR", message, fieldErrors: [] } };
}

function sessionAs(role: string): () => Reply {
  return () => ({
    body: { id: "user-1", email: "mock@example.test", role, statut: "ACTIF" },
  });
}

test("student grades show course titles, with a fallback", async ({ page }) => {
  const grade = (formationId: string, note: number) => ({
    id: `inscription-${formationId}`,
    etudiantId: "user-1",
    formationId,
    dateInscription: "2026-01-01T00:00:00Z",
    statut: "CONFIRMEE",
    note,
  });
  await mockApi(page, {
    "/auth/me": sessionAs("ETUDIANT"),
    "/etudiants/user-1/notes": () => ({
      body: {
        etudiantId: "user-1",
        notes: [grade("course-closed", 10.5), grade("course-abc123", 8)],
        moyenne: 9.25,
      },
    }),
    "/formations/course-closed": () => ({
      body: { id: "course-closed", titre: "Bases MongoDB", statut: "TERMINEE" },
    }),
  });
  await page.goto("/dashboard");

  const chart = page.getByRole("group", { name: /^Mes notes/ });
  const first = chart.getByRole("listitem").filter({ hasText: "Bases MongoDB" });
  await expect(first).toContainText("10,50 / 20");
  await expect(first.locator("[style]")).toHaveAttribute("style", /width:\s*52\.5%/);
  await expect(chart.getByText("Titre indisponible (réf. abc123)")).toBeVisible();
  await expect(chart.getByText("8,00 / 20")).toBeVisible();
});

test("admin dashboard lists every course, including empty ones", async ({
  page,
}) => {
  const busy = { formationId: "f1", titre: "Bases MongoDB", nombre: 3 };
  const empty = { formationId: "f2", titre: "Formation sans inscrit", nombre: 0 };
  await mockApi(page, {
    "/auth/me": sessionAs("ADMIN"),
    "/stats/totaux": () => ({
      body: { etudiants: 3, formateurs: 1, formations: 2, inscriptions: 3 },
    }),
    "/stats/formations-par-categorie": () => ({ body: [] }),
    "/stats/top-formations": () => ({ body: [busy] }),
    "/stats/inscriptions-par-formation": () => ({ body: [busy, empty] }),
    "/stats/top-etudiants": () => ({
      body: [{ etudiantId: "e1", nom: "Martin", prenom: "Marie", moyenne: 17, nombreNotes: 2 }],
    }),
    "/stats/moyenne-generale": () => ({ body: { moyenne: null } }),
    "/stats/prix-moyen": () => ({ body: { prixMoyen: null } }),
  });
  await page.goto("/dashboard");

  await expect(page.getByText("Vue personnalisée pour Administrateur.")).toBeVisible();
  await expect(page.getByText(/au moins deux notes/)).toBeVisible();
  await expect(page.getByText(/La moyenne générale est indisponible/)).toBeVisible();
  await expect(page.getByRole("group", { name: "Top 5 des étudiants (moyenne)" })).toContainText("17,00 / 20");
  await expect(page.getByRole("table", { name: "Top 5 des étudiants" })).toContainText("17,00 / 20");
  const rows = page
    .getByRole("group", { name: "Inscriptions confirmées par formation" })
    .getByRole("listitem");
  await expect(rows).toHaveCount(2);
  await expect(rows.nth(1)).toContainText("Formation sans inscrit");
  await expect(rows.nth(1)).toContainText("0 inscription(s)");
});

test("a failed dashboard request can be retried", async ({ page }) => {
  let failing = true;
  await mockApi(page, {
    "/auth/me": sessionAs("FORMATEUR"),
    "/stats/mes-formations": () =>
      failing ? apiError(500, "Statistiques indisponibles.") : { body: [] },
  });
  await page.goto("/dashboard");

  await expect(page.getByText("Statistiques indisponibles.")).toBeVisible();
  failing = false;
  await page.getByRole("button", { name: "Réessayer" }).click();
  await expect(page.getByRole("heading", { name: "Mes formations" })).toBeVisible();
  await expect(page.getByText("Vue personnalisée pour Formateur.")).toBeVisible();
  await expect(page.getByText("Statistiques indisponibles.")).toHaveCount(0);
});

test("one grade already gives a personal average", async ({ page }) => {
  await mockApi(page, {
    "/auth/me": sessionAs("ETUDIANT"),
    "/etudiants/user-1/notes": () => ({
      body: {
        etudiantId: "user-1",
        notes: [{ id: "i1", etudiantId: "user-1", formationId: "f1", statut: "CONFIRMEE", note: 17 }],
        moyenne: 17,
      },
    }),
    "/formations/f1": () => ({ body: { id: "f1", titre: "Formation" } }),
  });
  await page.goto("/dashboard");
  await expect(page.getByText("17,00 / 20")).toHaveCount(2);
  await expect(page.getByText(/Votre moyenne est indisponible/)).toHaveCount(0);
});

test("a student sees why their average is missing", async ({ page }) => {
  await mockApi(page, {
    "/auth/me": sessionAs("ETUDIANT"),
    "/etudiants/user-1/notes": () => ({
      body: { etudiantId: "user-1", notes: [], moyenne: null },
    }),
  });
  await page.goto("/dashboard");
  await expect(page.getByText(/Votre moyenne est indisponible/)).toBeVisible();
});

test("a trainer sees why a course average is missing", async ({ page }) => {
  await mockApi(page, {
    "/auth/me": sessionAs("FORMATEUR"),
    "/stats/mes-formations": () => ({
      body: [{ formationId: "f1", titre: "Formation", inscriptionsConfirmees: 1, moyenne: null }],
    }),
  });
  await page.goto("/dashboard");
  await expect(page.getByText("Aucune inscription confirmée n'est notée.")).toBeVisible();
});

test("dashboard reports a session error instead of loading forever", async ({
  page,
}) => {
  await mockApi(page, {
    "/auth/me": () => apiError(500, "Session illisible."),
  });
  await page.goto("/dashboard");

  await expect(
    page.getByRole("heading", { name: "Session indisponible" }),
  ).toBeVisible();
  await expect(page.getByText("Session illisible.")).toBeVisible();
});

test("dashboard sends an expired session back to login", async ({ page }) => {
  await mockApi(page, {
    "/auth/me": () => apiError(401, "Authentification requise."),
  });
  await page.goto("/dashboard");

  await expect(page).toHaveURL(/\/login$/);
});
