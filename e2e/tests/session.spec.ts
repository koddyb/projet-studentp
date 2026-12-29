import type { Locator, Page } from "@playwright/test";

import { LoginPage } from "../pages/login";
import {
  demo,
  expect,
  seedId,
  seedStudent,
  seedTrainer,
  test,
  type Credentials,
} from "./regles/support";

const api = process.env.E2E_API_URL ?? "http://localhost:8080";
const appUrl = process.env.E2E_BASE_URL ?? "http://localhost:3000";
const courseId = seedId(205);

/**
 * Leaves a session cookie that the API refuses, as after its expiry. It is still
 * present, so the proxy lets the page render and only the API answers 401.
 */
async function expireSession(page: Page) {
  await page
    .context()
    .addCookies([{ name: "formation_session", value: "expired", url: appUrl }]);
}

/**
 * Records the page that sent each session check from now on. The end of a
 * session loads /login as a new document, which runs its own first check.
 */
function watchSessionChecks(page: Page): string[] {
  const checks: string[] = [];
  page.on("request", (request) => {
    if (request.url() !== `${api}/auth/me`) return;
    checks.push(new URL(request.frame().url()).pathname);
  });
  return checks;
}

const sentBeforeLogin = (checks: string[]) =>
  checks.filter((path) => path !== "/login");

/** Answers one API path with an error, or cuts the connection without status. */
async function failApi(page: Page, path: string, status?: number) {
  await page.route(
    (url) => url.origin === new URL(api).origin && url.pathname === path,
    async (route) => {
      if (route.request().method() === "OPTIONS") return route.fallback();
      if (!status) return route.abort();
      await route.fulfill({
        status,
        headers: {
          "Access-Control-Allow-Origin": new URL(appUrl).origin,
          "Access-Control-Allow-Credentials": "true",
        },
        json: { status, code: "MOCKED", message: `Erreur ${status}`, path, fieldErrors: [] },
      });
    },
  );
}

const heading = (page: Page) => page.getByRole("heading", { name: "Connexion" });
const nav = (page: Page) =>
  page.getByRole("navigation", { name: "Navigation principale" });
/**
 * Next.js also announces the page titles in a role="alert" element, and keeps
 * the last pages mounted but hidden.
 */
const alert = (page: Page) =>
  page
    .locator('[role="alert"]:not(#__next-route-announcer__)')
    .filter({ visible: true });

async function expectLogin(page: Page) {
  await expect(page).toHaveURL(/\/login$/);
  await expect(heading(page)).toBeVisible();
}

async function openCourses(page: Page) {
  await page.goto("/formations");
  await expect(nav(page)).toBeVisible();
  await expect(page.getByRole("link", { name: /Formation/ }).first()).toBeVisible();
  await page.waitForLoadState("networkidle");
}

const search = (page: Page) =>
  page.getByRole("button", { name: "Rechercher" }).click();

for (const path of [
  "/formations",
  `/formations/${courseId}`,
  "/formations/nouvelle",
  `/formations/${courseId}/modifier`,
  "/etudiants",
  "/formateurs",
  "/dashboard",
  "/inscriptions",
  "/mes-notes",
]) {
  test(`opening ${path} with an expired session leads to /login`, async ({ page }) => {
    await expireSession(page);
    const checks = watchSessionChecks(page);
    await page.goto(path);
    await expectLogin(page);
    await page.waitForLoadState("networkidle");
    // Development mode runs the first check of each document twice.
    expect(sentBeforeLogin(checks).length).toBeLessThanOrEqual(2);
    expect(checks.length).toBeLessThanOrEqual(4);
  });
}

test("a search after the session cookie is gone leads to /login", async ({
  page,
  scenario,
}) => {
  await scenario.signIn(page, demo.admin);
  await openCourses(page);
  await page.context().clearCookies({ name: "formation_session" });
  await search(page);
  await expectLogin(page);
});

for (const [account, links] of [
  ["admin", ["Tableau de bord", "Étudiants", "Formateurs", "Inscriptions"]],
  ["formateur", ["Tableau de bord", "Inscriptions"]],
  ["etudiant", ["Tableau de bord", "Mes inscriptions", "Mes notes"]],
] as const) {
  for (const link of links) {
    test(`${account}: "${link}" after an expiry leads to /login with one check`, async ({
      page,
      scenario,
    }) => {
      await scenario.signIn(page, demo[account]);
      await openCourses(page);
      const checks = watchSessionChecks(page);
      await expireSession(page);
      await nav(page).getByRole("link", { name: link, exact: true }).click();
      await expectLogin(page);
      await page.waitForLoadState("networkidle");
      // The administrator dashboard alone receives several 401 at once.
      expect(sentBeforeLogin(checks)).toHaveLength(1);
    });
  }
}

test("submitting the course form after an expiry leads to /login", async ({
  page,
  scenario,
}) => {
  await scenario.signIn(page, demo.admin);
  await page.goto(`/formations/${courseId}/modifier`);
  await expect(page.getByLabel("Titre")).not.toHaveValue("");
  await expireSession(page);
  await page.getByRole("button", { name: "Enregistrer" }).click();
  await expectLogin(page);
});

test("signing out after an expiry leads to /login without an error", async ({
  page,
  scenario,
}) => {
  await scenario.signIn(page, demo.admin);
  await openCourses(page);
  await expireSession(page);
  await page.getByRole("button", { name: "Se déconnecter" }).click();
  await expectLogin(page);
  await expect(alert(page)).toHaveCount(0);
});

test("signing in again after an expiry works", async ({ page, scenario }) => {
  await scenario.signIn(page, demo.admin);
  await openCourses(page);
  await expireSession(page);
  await search(page);
  await expectLogin(page);
  await new LoginPage(page).signIn(demo.admin.email, demo.admin.password);
  await expect(page).toHaveURL("/");
  await expect(nav(page)).toBeVisible();
});

for (const status of [403, 409, 500, undefined]) {
  test(`${status ?? "an unreachable server"} keeps its alert and the session`, async ({
    page,
    scenario,
  }) => {
    await scenario.signIn(page, demo.admin);
    await openCourses(page);
    const checks = watchSessionChecks(page);
    await failApi(page, "/formations", status);
    await search(page);
    await expect(alert(page)).toContainText(
      status ? `Erreur ${status}` : "Le serveur est injoignable.",
    );
    await page.waitForLoadState("networkidle");
    await expect(page).toHaveURL(/\/formations$/);
    await expect(nav(page)).toBeVisible();
    expect(checks).toHaveLength(0);
  });
}

for (const status of [500, undefined]) {
  test(`a 401 is not an expiry when /auth/me gives ${status ?? "no answer"}`, async ({
    page,
    scenario,
  }) => {
    await scenario.signIn(page, demo.admin);
    await page.goto(`/formations/${courseId}/modifier`);
    const title = page.getByLabel("Titre");
    await expect(title).not.toHaveValue("");
    await title.fill("Titre non enregistré");
    const checks = watchSessionChecks(page);
    await failApi(page, "/auth/me", status);
    await failApi(page, `/formations/${courseId}`, 401);
    await page.getByRole("button", { name: "Enregistrer" }).click();
    await expect(alert(page)).toContainText("Erreur 401");
    await expect.poll(() => checks.length).toBe(1);
    await page.waitForLoadState("networkidle");
    await expect(page).toHaveURL(/\/modifier$/);
    await expect(nav(page)).toBeVisible();
    // The form was not unmounted by the check.
    await expect(title).toHaveValue("Titre non enregistré");
  });
}

test("without a session /login and /register stay open, without a loop", async ({
  page,
}) => {
  const checks = watchSessionChecks(page);
  const login = new LoginPage(page);
  await login.open();
  await login.signIn(demo.admin.email, "incorrect-password");
  await expect(
    login.error("Identifiants invalides ou compte inactif."),
  ).toBeVisible();
  await expect(page).toHaveURL(/\/login$/);

  await page.getByRole("link", { name: "Créer un compte" }).click();
  await expect(page.getByRole("heading", { name: "Créer un compte" })).toBeVisible();
  await page.waitForLoadState("networkidle");
  await expect(page).toHaveURL(/\/register$/);
  expect(checks.length).toBeLessThanOrEqual(2);
});

const main = (page: Page) => page.locator("main").filter({ visible: true });
const menu = (page: Page, name: string) =>
  nav(page).getByRole("link", { name, exact: true }).click();
const firstCourse = (page: Page) =>
  main(page).getByRole("link", { name: /Formation/ }).first();

/** Signs in through the form, in the tab where the last session ended. */
async function signInAgain(page: Page, account: Credentials) {
  await expectLogin(page);
  // The form may belong to a new document: let it hydrate before typing.
  await page.waitForLoadState("networkidle");
  await new LoginPage(page).signIn(account.email, account.password);
  await expect(page).toHaveURL("/");
  await expect(nav(page)).toBeVisible();
}

/** Holds the answers of one API path until the returned function is called. */
async function holdApi(page: Page, path: string): Promise<() => void> {
  let release = () => {};
  const released = new Promise<void>((resolve) => {
    release = resolve;
  });
  await page.route(
    (url) => url.origin === new URL(api).origin && url.pathname === path,
    async (route) => {
      await released;
      await route.continue();
    },
  );
  return release;
}

const returns: {
  name: string;
  open: (page: Page) => Promise<void>;
  data: (page: Page) => Locator;
}[] = [
  {
    name: "/dashboard",
    open: (page) => menu(page, "Tableau de bord"),
    data: (page) => main(page).getByText("Prix moyen des formations"),
  },
  {
    name: "/formations",
    open: (page) => menu(page, "Formations"),
    data: firstCourse,
  },
  {
    name: "/formations/{id}",
    open: async (page) => {
      if (new URL(page.url()).pathname !== "/formations") {
        await menu(page, "Formations");
      }
      await firstCourse(page).click();
      await expect(page).toHaveURL(/\/formations\/\d+$/);
    },
    data: (page) => main(page).getByRole("heading", { level: 1, name: /Formation/ }),
  },
  {
    name: "/etudiants",
    open: (page) => menu(page, "Étudiants"),
    data: (page) => main(page).getByText(/@demo\.test/).first(),
  },
];

for (const { name, open, data } of returns) {
  for (const entry of ["from the menu", "by its address"]) {
    test(`${name} refused ${entry} has no stale alert after signing in again`, async ({
      page,
      scenario,
    }) => {
      await scenario.signIn(page, demo.admin);
      await openCourses(page);
      const path = name.replace(
        "/formations/{id}",
        (await firstCourse(page).getAttribute("href")) ?? "",
      );
      await expireSession(page);
      if (entry === "by its address") await page.goto(path);
      else if (name === "/formations") await search(page);
      else if (name === "/formations/{id}") await firstCourse(page).click();
      else await open(page);

      await signInAgain(page, demo.admin);
      await open(page);
      await expect(data(page)).toBeVisible();
      await expect(alert(page)).toHaveCount(0);
    });
  }
}

const studentGrades = (number: number) => `/etudiants/${seedId(number)}/notes`;

for (const { change, first, second, view, path } of [
  {
    change: "student 001 then 002",
    first: demo.etudiant,
    second: seedStudent(2),
    view: "Mon parcours",
    path: studentGrades(2),
  },
  {
    change: "administrator then student",
    first: demo.admin,
    second: demo.etudiant,
    view: "Prix moyen des formations",
    path: studentGrades(1),
  },
  {
    change: "trainer 01 then 02",
    first: demo.formateur,
    second: seedTrainer(2),
    view: "Mes formations",
    path: "/stats/mes-formations",
  },
]) {
  for (const end of ["a logout", "an expiry", "a logout once expired"]) {
    test(`${change} after ${end}: the dashboard shows nothing of the first`, async ({
      page,
      scenario,
    }) => {
      await scenario.signIn(page, first);
      await openCourses(page);
      await menu(page, "Tableau de bord");
      await expect(main(page).getByText(view)).toBeVisible();
      if (end !== "a logout") await expireSession(page);
      // Stay on the dashboard: other pages would push it out of the kept ones.
      await page
        .getByRole("button", {
          name: end === "an expiry" ? "Actualiser" : "Se déconnecter",
        })
        .click();

      await signInAgain(page, second);
      const release = await holdApi(page, path);
      await menu(page, "Tableau de bord");
      await expect(page).toHaveURL(/\/dashboard$/);
      // Until its own data arrives, the second account only sees the loading.
      await expect(main(page)).toHaveText("Chargement du tableau de bord…");
      release();
      await expect(main(page).getByRole("heading", { level: 2 }).first()).toBeVisible();
      await expect(alert(page)).toHaveCount(0);
    });
  }
}

for (const { change, first, second, view, path } of [
  {
    change: "student 001 then 002",
    first: demo.etudiant,
    second: seedStudent(2),
    view: "Mon parcours",
    path: studentGrades(2),
  },
  {
    change: "administrator then student",
    first: demo.admin,
    second: demo.etudiant,
    view: "Prix moyen des formations",
    path: studentGrades(1),
  },
]) {
  // Past the navigation cache of Next.js, then past the 8 hours of a session.
  for (const minutes of [10, 481]) {
    test(`${change}, cookie gone for ${minutes} min: the dashboard shows nothing of the first`, async ({
      page,
      scenario,
    }) => {
      await page.clock.install();
      await scenario.signIn(page, first);
      await openCourses(page);
      await menu(page, "Tableau de bord");
      await expect(main(page).getByText(view)).toBeVisible();
      await page.waitForLoadState("networkidle");
      await page.context().clearCookies({ name: "formation_session" });
      await page.clock.fastForward(minutes * 60_000);
      // The proxy redirects this click to /login: the API never answers a 401.
      await menu(page, "Formations");

      await signInAgain(page, second);
      const release = await holdApi(page, path);
      await menu(page, "Tableau de bord");
      await expect(page).toHaveURL(/\/dashboard$/);
      await expect(main(page)).toHaveText("Chargement du tableau de bord…");
      release();
      await expect(main(page).getByRole("heading", { level: 2 }).first()).toBeVisible();
      await expect(alert(page)).toHaveCount(0);
    });
  }
}

test("signing in loads one new document and keeps the button busy until then", async ({
  page,
}) => {
  const documents: string[] = [];
  page.on("request", (request) => {
    if (request.resourceType() !== "document") return;
    documents.push(new URL(request.url()).pathname);
  });
  const login = new LoginPage(page);
  await page.goto("/register");
  await login.open();
  await login.signIn(demo.admin.email, "incorrect-password");
  await expect(
    login.error("Identifiants invalides ou compte inactif."),
  ).toBeVisible();
  await expect(page.getByLabel("Adresse e-mail")).toHaveValue(demo.admin.email);
  expect(documents).toEqual(["/register", "/login"]);

  // Playwright cannot read a page that is being left: it notes its own changes.
  await page.getByRole("button", { name: "Se connecter" }).evaluate((button) => {
    const states: boolean[] = [];
    new MutationObserver(() => {
      states.push(button.hasAttribute("disabled"));
      sessionStorage.setItem("disabled", JSON.stringify(states));
    }).observe(button, { attributeFilter: ["disabled"] });
  });
  await login.signIn(demo.admin.email, demo.admin.password);
  await expect(page).toHaveURL("/");
  await expect(nav(page)).toBeVisible();
  await page.waitForLoadState("networkidle");
  expect(documents).toEqual(["/register", "/login", "/"]);
  // Disabled once, never enabled again before the new document.
  expect(await page.evaluate(() => sessionStorage.getItem("disabled"))).toBe("[true]");

  // The home page took the place of the form in the history.
  await page.goBack();
  await expect(page).toHaveURL("/");
  await expect(nav(page)).toBeVisible();
  await expect(heading(page)).toHaveCount(0);
});

test("a late 401 of the ended session does not end the next one", async ({
  page,
  scenario,
}) => {
  await scenario.signIn(page, demo.admin);
  await openCourses(page);
  let answer = () => {};
  const answered = new Promise<void>((resolve) => {
    answer = resolve;
  });
  let done = () => {};
  const settled = new Promise<void>((resolve) => {
    done = resolve;
  });
  await page.route(
    (url) => url.origin === new URL(api).origin && url.pathname === "/formations",
    async (route) => {
      await answered;
      // The browser may have dropped this request with its document.
      await route
        .fulfill({
          status: 401,
          headers: {
            "Access-Control-Allow-Origin": new URL(appUrl).origin,
            "Access-Control-Allow-Credentials": "true",
          },
          json: { status: 401, code: "UNAUTHORIZED", message: "Late", fieldErrors: [] },
        })
        .catch(() => {});
      done();
    },
    { times: 1 },
  );
  await search(page);
  await expireSession(page);
  await menu(page, "Étudiants");
  await signInAgain(page, demo.admin);

  answer();
  await settled;
  await expect(page).toHaveURL("/");
  await menu(page, "Formations");
  await expect(firstCourse(page)).toBeVisible();
  await expect(alert(page)).toHaveCount(0);
});

for (const end of ["a logout", "an expiry"]) {
  test(`the back button after ${end} shows nothing of the ended session`, async ({
    page,
    scenario,
  }) => {
    await scenario.signIn(page, demo.etudiant);
    await openCourses(page);
    await menu(page, "Tableau de bord");
    await expect(main(page).getByText("Mon parcours")).toBeVisible();
    await menu(page, "Mes notes");
    await expect(page).toHaveURL(/\/mes-notes$/);
    // Its last requests are over: none of them meets the expired session.
    await expect(main(page).getByText(/Formation Demo/).first()).toBeVisible();
    if (end === "a logout") {
      await page.getByRole("button", { name: "Se déconnecter" }).click();
    } else {
      await expireSession(page);
      await menu(page, "Formations");
    }
    await expectLogin(page);
    await page.goBack();
    await expectLogin(page);
    await expect(page.getByText("Mon parcours")).toHaveCount(0);
    await expect(nav(page)).toHaveCount(0);
  });
}

test("a page restored by the browser is loaded again", async ({ page, scenario }) => {
  await scenario.signIn(page, demo.etudiant);
  await page.goto("/dashboard");
  await expect(main(page).getByText("Mon parcours")).toBeVisible();
  // Meanwhile, another document of the tab changed the account.
  await scenario.signIn(page, demo.admin);
  // Playwright turns the back/forward cache off: replay its event.
  await page.evaluate(() => {
    window.dispatchEvent(new PageTransitionEvent("pageshow", { persisted: true }));
  });
  await expect(main(page).getByText("Prix moyen des formations")).toBeVisible();
  await expect(page.getByText("Mon parcours")).toHaveCount(0);
});
