import { test, expect } from "@playwright/test";

const api = process.env.E2E_API_URL ?? "http://localhost:8080";

test("backend is healthy", async ({ request }) => {
  const res = await request.get(`${api}/actuator/health`);
  expect(res.ok()).toBeTruthy();
  expect((await res.json()).status).toBe("UP");
});

test("unauthenticated visitors are redirected to login", async ({ page }) => {
  const res = await page.goto("/");
  expect(res?.ok()).toBeTruthy();
  await expect(page).toHaveURL(/\/login$/);
});
