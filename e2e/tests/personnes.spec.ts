import { randomUUID } from "node:crypto";

import { expect, test } from "./regles/support";

const api = process.env.E2E_API_URL ?? "http://localhost:8080";

test("student accounts cannot access people management pages", async ({
  page,
  request,
  scenario,
}) => {
  const email = `people-${randomUUID()}@example.test`;
  const password = "e2e-password-123";
  const csrfResponse = await request.get(`${api}/auth/csrf`);
  expect(csrfResponse.ok()).toBeTruthy();
  const { token } = (await csrfResponse.json()) as { token: string };
  const registration = await scenario.registerStudent(page, email, () =>
    request.post(`${api}/auth/register`, {
      data: {
        nom: "Test",
        prenom: "Personne",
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
  await page.goto("/etudiants");

  await expect(
    page.getByText("La gestion des étudiants est réservée aux administrateurs."),
  ).toBeVisible();
  await expect(page.getByRole("link", { name: "Ajouter" })).toHaveCount(0);

  await page.goto("/formateurs");

  await expect(
    page.getByText("La gestion des formateurs est réservée aux administrateurs."),
  ).toBeVisible();
  await expect(page.getByRole("link", { name: "Ajouter" })).toHaveCount(0);
});
