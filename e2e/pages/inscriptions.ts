import { expect, type Locator, type Page } from "@playwright/test";

/** Enrolment list, as seen by each role. */
export class InscriptionsPage {
  constructor(private readonly page: Page) {}

  /** Opens the list and waits for its rows. */
  async open() {
    await this.page.goto("/inscriptions");
    await expect(this.page.getByText(/^\d+ inscription\(s\)$/)).toBeVisible();
  }

  row(text: string): Locator {
    return this.page.getByRole("row").filter({ hasText: text });
  }

  cancelButton(titre: string): Locator {
    return this.page.getByRole("button", { name: `Annuler : ${titre}` });
  }

  /** Clicks "Annuler" and accepts the browser confirmation. */
  async cancel(titre: string) {
    this.page.once("dialog", (dialog) => void dialog.accept());
    await this.cancelButton(titre).click();
  }

  /** Trainers read a short student reference, never the student's name. */
  gradeInput(studentId: string, titre: string): Locator {
    return this.page.getByRole("textbox", {
      name: `Note sur 20 : ${this.describe(studentId, titre)}`,
    });
  }

  async grade(studentId: string, titre: string, note: string) {
    await this.gradeInput(studentId, titre).fill(note);
    await this.page
      .getByRole("button", {
        name: `Enregistrer la note : ${this.describe(studentId, titre)}`,
      })
      .click();
  }

  success(message: string): Locator {
    return this.page.getByRole("status").filter({ hasText: message });
  }

  private describe(studentId: string, titre: string): string {
    return `Étudiant réf. ${studentId.slice(-6)}, ${titre}`;
  }
}
