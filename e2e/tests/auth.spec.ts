import { randomUUID } from "node:crypto";
import { expect, test } from "@playwright/test";

const api = process.env.E2E_API_URL ?? "http://localhost:8080";

test("protects private routes and supports login and logout", async ({
  page,
  request,
}) => {
  const email = `e2e-${randomUUID()}@example.test`;
  const password = "e2e-password-123";
  const csrfResponse = await request.get(`${api}/auth/csrf`);
  expect(csrfResponse.ok()).toBeTruthy();
  const { token } = (await csrfResponse.json()) as { token: string };

  const registration = await request.post(`${api}/auth/register`, {
    data: {
      nom: "Test",
      prenom: "E2E",
      email,
      motDePasse: password,
      niveau: "L1",
    },
    headers: { "X-CSRF-Token": token },
  });
  expect(registration.status()).toBe(201);

  await page.goto("/");
  await expect(page).toHaveURL(/\/login$/);

  await page.getByLabel("Adresse e-mail").fill(email);
  await page.getByLabel("Mot de passe").fill("incorrect-password");
  await page.getByRole("button", { name: "Se connecter" }).click();
  await expect(page.getByRole("alert")).toBeVisible();

  await page.getByLabel("Mot de passe").fill(password);
  await page.getByRole("button", { name: "Se connecter" }).click();
  await expect(page).toHaveURL("/");
  await expect(page.getByText(email)).toBeVisible();
  await expect(page.getByText("ETUDIANT")).toBeVisible();

  await page.getByRole("button", { name: "Se déconnecter" }).click();
  await expect(page).toHaveURL(/\/login$/);
  await expect(
    page.getByRole("heading", { name: "Connexion" }),
  ).toBeVisible();
});
