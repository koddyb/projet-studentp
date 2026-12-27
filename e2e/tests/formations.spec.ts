import { randomUUID } from "node:crypto";

import { expect, test } from "./regles/support";

const api = process.env.E2E_API_URL ?? "http://localhost:8080";

test("students can browse and filter formations without admin actions", async ({
  page,
  request,
  scenario,
}) => {
  const email = `formations-${randomUUID()}@example.test`;
  const password = "e2e-password-123";
  const csrfResponse = await request.get(`${api}/auth/csrf`);
  expect(csrfResponse.ok()).toBeTruthy();
  const { token } = (await csrfResponse.json()) as { token: string };
  const registration = await scenario.registerStudent(page, email, () =>
    request.post(`${api}/auth/register`, {
      data: {
        nom: "Test",
        prenom: "Formation",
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
  await page.goto("/formations");

  await expect(
    page.getByRole("heading", { name: "Formations", exact: true }),
  ).toBeVisible();
  await expect(
    page.getByRole("button", { name: "Ajouter une formation" }),
  ).toHaveCount(0);
  await page.getByLabel("Recherche").fill("aucun résultat probable");
  await page.getByRole("button", { name: "Rechercher" }).click();
  await expect(
    page.getByText("Aucune formation ne correspond à votre recherche."),
  ).toBeVisible();
});
