import { randomUUID } from "node:crypto";
import { expect, test } from "@playwright/test";

const api = process.env.E2E_API_URL ?? "http://localhost:8080";

test("student dashboard shows personal metrics, not admin statistics", async ({
  page,
  request,
}) => {
  const email = `dashboard-${randomUUID()}@example.test`;
  const password = "e2e-password-123";
  const csrfResponse = await request.get(`${api}/auth/csrf`);
  expect(csrfResponse.ok()).toBeTruthy();
  const { token } = (await csrfResponse.json()) as { token: string };
  const registration = await request.post(`${api}/auth/register`, {
    data: {
      nom: "Test",
      prenom: "Dashboard",
      email,
      motDePasse: password,
      niveau: "L1",
    },
    headers: { "X-CSRF-Token": token },
  });
  expect(registration.status()).toBe(201);

  await page.goto("/login");
  await page.getByLabel("Adresse e-mail").fill(email);
  await page.getByLabel("Mot de passe").fill(password);
  await page.getByRole("button", { name: "Se connecter" }).click();
  await page.goto("/dashboard");

  await expect(page.getByRole("heading", { name: "Tableau de bord" })).toBeVisible();
  await expect(page.getByRole("heading", { name: "Mon parcours" })).toBeVisible();
  await expect(page.getByText("Moyenne générale")).toBeVisible();
  await expect(page.getByText("Formateurs", { exact: true })).toHaveCount(0);
  await expect(page.getByText("Formations par catégorie")).toHaveCount(0);
});
