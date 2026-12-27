import type { Locator, Page } from "@playwright/test";

const api = process.env.E2E_API_URL ?? "http://localhost:8080";

/**
 * Opens a public form page and waits for its session check, sent once the app
 * is hydrated: before that, a click submits the plain HTML form and the typed
 * values are lost.
 */
export async function openHydrated(page: Page, path: string) {
  const sessionCheck = page.waitForResponse(`${api}/auth/me`);
  await page.goto(path);
  await sessionCheck;
}

export class LoginPage {
  constructor(private readonly page: Page) {}

  /** Any private path also ends on the login form without a session. */
  async open(path = "/login") {
    await openHydrated(this.page, path);
  }

  async signIn(email: string, password: string) {
    await this.page.getByLabel("Adresse e-mail").fill(email);
    await this.page.getByLabel("Mot de passe").fill(password);
    await this.page.getByRole("button", { name: "Se connecter" }).click();
  }

  /** Filtered by text: Next.js also renders an empty role="alert" announcer. */
  error(message: string): Locator {
    return this.page.getByRole("alert").filter({ hasText: message });
  }
}
