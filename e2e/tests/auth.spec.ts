import { randomUUID } from "node:crypto";

import { LoginPage } from "../pages/login";
import { expect, test } from "./regles/support";

const api = process.env.E2E_API_URL ?? "http://localhost:8080";

test("protects private routes and supports login and logout", async ({
  page,
  request,
  scenario,
}) => {
  const email = `e2e-${randomUUID()}@example.test`;
  const password = "e2e-password-123";
  const csrfResponse = await request.get(`${api}/auth/csrf`);
  expect(csrfResponse.ok()).toBeTruthy();
  const { token } = (await csrfResponse.json()) as { token: string };

  const registration = await scenario.registerStudent(page, email, () =>
    request.post(`${api}/auth/register`, {
      data: {
        nom: "Test",
        prenom: "E2E",
        email,
        motDePasse: password,
        niveau: "L1",
      },
      headers: { "X-CSRF-Token": token },
    }),
  );
  expect(registration.status()).toBe(201);

  const login = new LoginPage(page);
  await login.open("/");
  await expect(page).toHaveURL(/\/login$/);

  await page.getByLabel("Adresse e-mail").fill(email);
  await page.getByLabel("Mot de passe").fill("incorrect-password");
  await page.getByRole("button", { name: "Se connecter" }).click();
  await expect(
    login.error("Identifiants invalides ou compte inactif."),
  ).toBeVisible();

  await page.getByLabel("Mot de passe").fill(password);
  await page.getByRole("button", { name: "Se connecter" }).click();
  await expect(page).toHaveURL("/");
  await expect(page.getByText(email)).toBeVisible();
  await expect(page.getByText("Rôle : Étudiant")).toBeVisible();

  await page.getByRole("button", { name: "Se déconnecter" }).click();
  await expect(page).toHaveURL(/\/login$/);
  await expect(
    page.getByRole("heading", { name: "Connexion" }),
  ).toBeVisible();
});

test("lets a student register, then sign in", async ({
  page,
  scenario,
}) => {
  const email = `register-${randomUUID()}@example.test`;
  const password = "e2e-password-123";

  async function submitRegistration() {
    await page.getByRole("textbox", { name: "Nom", exact: true }).fill("Test");
    await page.getByRole("textbox", { name: "Prénom" }).fill("Inscription");
    await page.getByRole("textbox", { name: "Adresse e-mail" }).fill(email);
    await page.getByLabel("Mot de passe").filter({ visible: true }).fill(password);
    await page.getByRole("combobox", { name: "Niveau" }).selectOption("M1");
    await page.getByRole("button", { name: "Créer mon compte" }).click();
  }

  await page.goto("/login");
  await page.getByRole("link", { name: "Créer un compte" }).click();
  await expect(page).toHaveURL(/\/register$/);
  await scenario.registerStudent(page, email, submitRegistration);
  await expect(page).toHaveURL(/\/login$/);
  await expect(page.getByText("Compte créé.")).toBeVisible();

  await page.getByRole("link", { name: "Créer un compte" }).click();
  await submitRegistration();
  await expect(
    page.getByRole("textbox", { name: "Adresse e-mail" }),
  ).toHaveAccessibleDescription("Cette adresse e-mail est déjà utilisée.");

  await page.goto("/login");
  await page.getByLabel("Adresse e-mail").fill(email);
  await page.getByLabel("Mot de passe").fill(password);
  await page.getByRole("button", { name: "Se connecter" }).click();
  await expect(page).toHaveURL("/");
  await expect(page.getByText(email)).toBeVisible();
});

test("opens only the login and register pages without a session", async ({
  page,
}) => {
  await page.goto("/register");
  await expect(page).toHaveURL(/\/register$/);
  await expect(
    page.getByRole("heading", { name: "Créer un compte" }),
  ).toBeVisible();

  for (const path of ["/formations", "/registerx", "/loginfoo"]) {
    await page.goto(path);
    await expect(page).toHaveURL(/\/login$/);
  }
});

test("rejects a password longer than 72 bytes on registration", async ({
  page,
}) => {
  await page.goto("/register");
  await page.getByRole("textbox", { name: "Nom", exact: true }).fill("Test");
  await page.getByRole("textbox", { name: "Prénom" }).fill("Inscription");
  await page
    .getByRole("textbox", { name: "Adresse e-mail" })
    .fill(`long-${randomUUID()}@example.test`);
  await page.getByRole("combobox", { name: "Niveau" }).selectOption("M1");
  // 37 characters but 74 UTF-8 bytes.
  const password = page.getByLabel("Mot de passe");
  await password.fill("é".repeat(37));
  await page.getByRole("button", { name: "Créer mon compte" }).click();

  await expect(password).toHaveAccessibleDescription(/trop long/);
  await expect(page).toHaveURL(/\/register$/);
});
