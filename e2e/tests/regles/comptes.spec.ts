import { LoginPage, openHydrated } from "../../pages/login";
import { demo, expect, expectRefusal, test } from "./support";

const menus = [
  {
    account: demo.admin,
    role: "Administrateur",
    links: ["Tableau de bord", "Formations", "Étudiants", "Formateurs", "Inscriptions"],
  },
  {
    account: demo.formateur,
    role: "Formateur",
    links: ["Tableau de bord", "Formations", "Inscriptions"],
  },
  {
    account: demo.etudiant,
    role: "Étudiant",
    links: ["Tableau de bord", "Formations", "Mes inscriptions", "Mes notes"],
  },
];

for (const { account, role, links } of menus) {
  test(`demo account ${account.email} signs in and sees its menu`, async ({ page }) => {
    const login = new LoginPage(page);
    await login.open();
    await login.signIn(account.email, account.password);

    await expect(page).toHaveURL("/");
    await expect(page.getByText(`Rôle : ${role}`)).toBeVisible();
    await expect(
      page
        .getByRole("navigation", { name: "Navigation principale" })
        .getByRole("link"),
    ).toHaveText(links);
  });
}

test("an e-mail address already in use cannot register again", async ({
  page,
  scenario,
}) => {
  const student = await scenario.newStudent();
  // Same address for the API, which ignores the case.
  const email = student.email.toUpperCase();

  await openHydrated(page, "/register");
  await page.getByRole("textbox", { name: "Nom", exact: true }).fill("Doublon");
  await page.getByRole("textbox", { name: "Prénom" }).fill("E2E");
  const emailInput = page.getByRole("textbox", { name: "Adresse e-mail" });
  await emailInput.fill(email);
  await page.getByLabel("Mot de passe").fill(student.password);
  await page.getByRole("combobox", { name: "Niveau" }).selectOption("M1");
  const answer = page.waitForResponse(
    (response) =>
      response.url().endsWith("/auth/register") &&
      response.request().method() === "POST",
  );
  await page.getByRole("button", { name: "Créer mon compte" }).click();

  expect((await answer).status()).toBe(409);
  await expect(emailInput).toHaveAccessibleDescription(
    "Cette adresse e-mail est déjà utilisée.",
  );
  await expect(page).toHaveURL(/\/register$/);

  // The same rule protects the accounts created by an administrator.
  await expectRefusal(
    await scenario.admin.send("POST", "/formateurs", {
      nom: "Doublon",
      prenom: "E2E",
      email,
      motDePasse: student.password,
      specialite: "Tests",
    }),
    409,
    "CONFLICT",
  );
  const found = await scenario.admin.read<{ totalElements: number }>(
    `/etudiants?q=${encodeURIComponent(student.email)}`,
  );
  expect(found.totalElements).toBe(1);
});
