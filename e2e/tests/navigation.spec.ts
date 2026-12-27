import { expect, test, type Page } from "@playwright/test";

const api = process.env.E2E_API_URL ?? "http://localhost:8080";
const appUrl = process.env.E2E_BASE_URL ?? "http://localhost:3000";

type Role = "ADMIN" | "FORMATEUR" | "ETUDIANT";
type Reply = { status?: number; body: unknown };

const email = "prenom.nom-compose.tres-long@etablissement.example.test";
const longTitle = "Conception et administration de bases de données documentaires";

const course = {
  id: "f1",
  titre: longTitle,
  description: "Introduction",
  categorie: "Données",
  niveau: "M1",
  prix: 100,
  dureeHeures: 10,
  capaciteMax: 5,
  formateurId: "trainer-1",
  dateDebut: new Date(Date.now() + 30 * 86_400_000).toISOString(),
  dateFin: new Date(Date.now() + 60 * 86_400_000).toISOString(),
  statut: "OUVERTE",
};

const enrolment = {
  id: "i1",
  etudiantId: "user-1",
  formationId: "f1",
  dateInscription: "2026-01-01T00:00:00Z",
  statut: "CONFIRMEE",
  note: 15,
};

const person = {
  id: "user-1",
  nom: "Nom-Composé",
  prenom: "Prénom",
  email,
  niveau: "M1",
  specialite: "Bases de données",
  statut: "ACTIF",
  dateCreation: "2026-01-01T00:00:00Z",
};

const perCourse = [{ formationId: "f1", titre: longTitle, nombre: 3 }];

function pageOf(item: unknown): Reply {
  return {
    body: { content: [item], page: 0, size: 20, totalElements: 1, totalPages: 1 },
  };
}

/** Answers every API call from fixed replies; no data is written. */
async function mockApi(
  page: Page,
  role: Role | null,
  replies: Record<string, Reply> = {},
) {
  const all: Record<string, Reply> = {
    "GET /auth/me": role
      ? { body: { id: "user-1", email, role, statut: "ACTIF" } }
      : { status: 401, body: { status: 401, code: "UNAUTHORIZED", message: "Non connecté.", fieldErrors: [] } },
    "GET /auth/csrf": { body: { token: "csrf-mock" } },
    "GET /formations": pageOf(course),
    "GET /formations/f1": { body: course },
    "GET /etudiants": pageOf(person),
    "GET /etudiants/user-1": { body: person },
    "GET /etudiants/user-1/notes": {
      body: { etudiantId: "user-1", notes: [enrolment], moyenne: 15 },
    },
    "GET /formateurs": pageOf(person),
    "GET /inscriptions": pageOf(enrolment),
    "GET /stats/totaux": {
      body: { etudiants: 1, formateurs: 1, formations: 1, inscriptions: 1 },
    },
    "GET /stats/formations-par-categorie": {
      body: [{ categorie: "Données", nombre: 1 }],
    },
    "GET /stats/top-formations": { body: perCourse },
    "GET /stats/inscriptions-par-formation": { body: perCourse },
    "GET /stats/top-etudiants": {
      body: [{ etudiantId: "user-1", nom: person.nom, prenom: person.prenom, moyenne: 15, nombreNotes: 1 }],
    },
    "GET /stats/mes-formations": {
      body: [{ formationId: "f1", titre: longTitle, inscriptionsConfirmees: 3, moyenne: 15 }],
    },
    "GET /stats/moyenne-generale": { body: { moyenne: 15 } },
    "GET /stats/prix-moyen": { body: { prixMoyen: 100 } },
    ...replies,
  };
  if (role) {
    // Only a presence check for the proxy: the mocked API never reads it.
    await page
      .context()
      .addCookies([{ name: "formation_session", value: "mocked", url: appUrl }]);
  }
  await page.route(`${api}/**`, async (route) => {
    const request = route.request();
    const cors = {
      "Access-Control-Allow-Origin": new URL(appUrl).origin,
      "Access-Control-Allow-Credentials": "true",
      "Access-Control-Allow-Headers": "content-type,x-csrf-token",
      "Access-Control-Allow-Methods": "GET,POST,PUT,DELETE",
    };
    const key = `${request.method()} ${new URL(request.url()).pathname}`;
    const reply = all[key] ?? {
      status: 404,
      body: { status: 404, code: "NOT_FOUND", message: "Ressource introuvable.", fieldErrors: [] },
    };
    await route.fulfill({ status: reply.status ?? 200, json: reply.body, headers: cors });
  });
}

const nav = (page: Page) =>
  page.getByRole("navigation", { name: "Navigation principale" });

const menus: Record<Role, { label: string; links: [string, string][] }> = {
  ADMIN: {
    label: "Administrateur",
    links: [
      ["Tableau de bord", "/dashboard"],
      ["Formations", "/formations"],
      ["Étudiants", "/etudiants"],
      ["Formateurs", "/formateurs"],
      ["Inscriptions", "/inscriptions"],
    ],
  },
  FORMATEUR: {
    label: "Formateur",
    links: [
      ["Tableau de bord", "/dashboard"],
      ["Formations", "/formations"],
      ["Inscriptions", "/inscriptions"],
    ],
  },
  ETUDIANT: {
    label: "Étudiant",
    links: [
      ["Tableau de bord", "/dashboard"],
      ["Formations", "/formations"],
      ["Mes inscriptions", "/inscriptions"],
      ["Mes notes", "/mes-notes"],
    ],
  },
};
const roles = Object.keys(menus) as Role[];

test("without a session there is no bar and private pages redirect", async ({
  page,
}) => {
  await mockApi(page, null);
  await page.goto("/formations");
  await expect(page).toHaveURL(/\/login$/);
  await expect(page.getByRole("heading", { name: "Connexion" })).toBeVisible();
  await expect(nav(page)).toHaveCount(0);

  await page.goto("/register");
  await expect(page.getByRole("heading", { name: "Créer un compte" })).toBeVisible();
  await expect(nav(page)).toHaveCount(0);
});

test("a signed-in visitor leaves /login for the home page and its bar", async ({
  page,
}) => {
  await mockApi(page, "ADMIN");
  await page.goto("/login");
  await expect(page).toHaveURL("/");
  await expect(nav(page)).toBeVisible();
  await expect(page.getByRole("button", { name: "Se déconnecter" })).toBeVisible();
});

test("signed-in pages hydrate without a server/client mismatch", async ({ page }) => {
  test.slow();
  const errors: string[] = [];
  page.on("pageerror", (error) => errors.push(`${page.url()} ${error.message}`));
  page.on("console", (message) => {
    if (message.type() === "error") errors.push(`${page.url()} ${message.text()}`);
  });
  await mockApi(page, "ADMIN");
  for (const path of ["/", "/dashboard", "/formations", "/etudiants", "/inscriptions"]) {
    await page.goto(path);
    await expect(nav(page)).toBeVisible();
    await page.waitForLoadState("networkidle");
  }
  // #418 is the production code of React's hydration error.
  expect(errors.filter((text) => /#418|hydrat/i.test(text))).toEqual([]);
});

for (const role of roles) {
  test(`${role} sees its own menu, account and active link`, async ({ page }) => {
    await page.setViewportSize({ width: 1280, height: 800 });
    await mockApi(page, role);
    await page.goto("/formations/f1");

    const { label, links } = menus[role];
    const items = nav(page).getByRole("link");
    await expect(items).toHaveText(links.map(([text]) => text));
    for (const [index, [, href]] of links.entries()) {
      await expect(items.nth(index)).toHaveAttribute("href", href);
    }
    await expect(page.getByText(email)).toBeVisible();
    await expect(page.getByText(label, { exact: true })).toBeVisible();
    await expect(page.getByRole("button", { name: "Menu" })).toBeHidden();

    // A detail page keeps its section active.
    const current = nav(page).locator('[aria-current="page"]');
    await expect(current).toHaveText(["Formations"]);
    await items.first().click();
    await expect(page).toHaveURL(/\/dashboard$/);
    await expect(current).toHaveText(["Tableau de bord"]);
  });

  test(`${role} pages never scroll sideways`, async ({ page }) => {
    test.slow();
    await mockApi(page, role);
    for (const path of ["/", "/formations/f1", ...menus[role].links.map(([, href]) => href)]) {
      await page.goto(path);
      await expect(page.getByRole("banner")).toBeVisible();
      await page.waitForLoadState("networkidle");
      // Measure the real content, not the error state of a missing mock.
      await expect(page.getByText("Ressource introuvable.")).toHaveCount(0);
      for (const width of [375, 768, 1280]) {
        await page.setViewportSize({ width, height: 800 });
        const extra = await page.evaluate(
          () => document.documentElement.scrollWidth - window.innerWidth,
        );
        expect(extra, `${path} at ${width}px`).toBeLessThanOrEqual(0);
      }
    }
  });
}

test("the home page shows a readable role and the email once", async ({ page }) => {
  await mockApi(page, "ETUDIANT");
  await page.goto("/");
  await expect(page.getByText("Rôle : Étudiant")).toBeVisible();
  await expect(page.getByText(email)).toBeVisible();
});

test("the menu folds at 375 px and works from the keyboard", async ({ page }) => {
  await page.setViewportSize({ width: 375, height: 700 });
  await mockApi(page, "ETUDIANT");
  await page.goto("/formations");

  const toggle = page.getByRole("button", { name: "Menu" });
  await expect(toggle).toHaveAttribute("aria-expanded", "false");
  await expect(nav(page)).toBeHidden();

  await toggle.focus();
  await page.keyboard.press("Enter");
  await expect(toggle).toHaveAttribute("aria-expanded", "true");
  const panelId = await toggle.getAttribute("aria-controls");
  await expect(page.locator(`[id="${panelId}"]`)).toBeVisible();
  await expect(page.getByRole("button", { name: "Se déconnecter" })).toBeVisible();

  await page.keyboard.press("Tab");
  await expect(nav(page).getByRole("link").first()).toBeFocused();
  await page.keyboard.press("Escape");
  await expect(toggle).toHaveAttribute("aria-expanded", "false");
  await expect(nav(page)).toBeHidden();
  await expect(toggle).toBeFocused();

  await toggle.click();
  await nav(page).getByRole("link", { name: "Mes notes" }).click();
  await expect(page).toHaveURL(/\/mes-notes$/);
  await expect(nav(page)).toBeHidden();
  await expect(toggle).toHaveAttribute("aria-expanded", "false");
});

test("the menu stays closed when coming back to the page it was opened on", async ({
  page,
}) => {
  await page.setViewportSize({ width: 375, height: 700 });
  await mockApi(page, "ETUDIANT");
  await page.goto("/formations");
  const toggle = page.getByRole("button", { name: "Menu" });
  await toggle.click();
  await expect(nav(page)).toBeVisible();

  // Leave through the page content, not through the bar.
  await page.getByRole("main").locator('a[href="/formations/f1"]').first().click();
  await expect(page).toHaveURL(/\/formations\/f1$/);
  await expect(nav(page)).toBeHidden();
  await page.goBack();
  await expect(page).toHaveURL(/\/formations$/);
  await expect(toggle).toHaveAttribute("aria-expanded", "false");
  await expect(nav(page)).toBeHidden();
});

test("signing out leaves any page for the login form", async ({ page }) => {
  await mockApi(page, "ETUDIANT", { "POST /auth/logout": { body: null } });
  // This page does not watch the session by itself.
  await page.goto("/formations");
  await page.getByRole("button", { name: "Se déconnecter" }).click();
  await expect(page).toHaveURL(/\/login$/);
  await expect(nav(page)).toHaveCount(0);
});

test("a toast waits while it is focused or hovered, then goes away", async ({
  page,
}) => {
  await page.clock.install();
  await mockApi(page, "ETUDIANT", {
    "POST /inscriptions": { status: 201, body: { ...enrolment, statut: "EN_ATTENTE" } },
  });
  await page.goto("/formations/f1");
  await page.getByRole("button", { name: "S’inscrire" }).click();
  const close = page.getByRole("button", { name: "Fermer la notification" });

  await close.focus();
  await page.clock.fastForward(20_000);
  await expect(close).toBeVisible();

  // The mouse leaving must not restart the timer under the focus.
  await close.hover();
  await page.mouse.move(0, 0);
  await page.clock.fastForward(20_000);
  await expect(close).toBeVisible();

  // Nor the focus leaving while the mouse is still there.
  await close.hover();
  await close.blur();
  await page.clock.fastForward(20_000);
  await expect(close).toBeVisible();

  await page.mouse.move(0, 0);
  await page.clock.fastForward(6_000);
  await expect(close).toHaveCount(0);
});

test("toasts share position and width, with a role per severity", async ({
  page,
}) => {
  await page.setViewportSize({ width: 375, height: 700 });
  await mockApi(page, "ETUDIANT", {
    "POST /inscriptions": { status: 201, body: { ...enrolment, statut: "EN_ATTENTE" } },
    "POST /auth/logout": {
      status: 500,
      body: { status: 500, code: "ERROR", message: "Déconnexion impossible.", fieldErrors: [] },
    },
  });
  await page.goto("/formations/f1");
  const close = page.getByRole("button", { name: "Fermer la notification" });

  await page.getByRole("button", { name: "S’inscrire" }).click();
  const success = page
    .getByRole("status")
    .filter({ hasText: "Demande d’inscription enregistrée." });
  await expect(success).toBeVisible();
  const successBox = await success.boundingBox();
  await close.press("Enter");
  await expect(close).toHaveCount(0);

  await page.getByRole("button", { name: "Menu" }).click();
  await page.getByRole("button", { name: "Se déconnecter" }).click();
  const failure = page
    .getByRole("alert")
    .filter({ hasText: "Déconnexion impossible." });
  await expect(failure).toHaveCount(1);
  await expect(failure).toBeVisible();
  const failureBox = await failure.boundingBox();
  // Still signed in: the bar remains usable.
  await expect(nav(page)).toBeVisible();

  expect(failureBox?.x).toBe(successBox?.x);
  expect(failureBox?.width).toBe(successBox?.width);
  expect((failureBox?.y ?? 0) + (failureBox?.height ?? 0)).toBe(
    (successBox?.y ?? 0) + (successBox?.height ?? 0),
  );
  await close.press("Enter");
  await expect(failure).toHaveCount(0);
});
