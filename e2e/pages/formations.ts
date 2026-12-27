import type { Locator, Page } from "@playwright/test";

export interface CourseForm {
  titre: string;
  description: string;
  categorie: string;
  niveau: string;
  prix: number;
  dureeHeures: number;
  capaciteMax: number;
  formateurId: string;
  /** Local date and time, as typed in the form: "2030-01-31T09:00". */
  dateDebut: string;
  dateFin: string;
  statut: string;
}

/** Course creation form and course detail page. */
export class FormationsPage {
  readonly enrolButton: Locator;
  readonly deleteButton: Locator;

  constructor(private readonly page: Page) {
    this.enrolButton = page.getByRole("button", { name: "S’inscrire" });
    this.deleteButton = page.getByRole("button", { name: "Supprimer" });
  }

  async open(id: string, titre: string) {
    await this.page.goto(`/formations/${id}`);
    await this.heading(titre).waitFor();
  }

  heading(titre: string): Locator {
    return this.page.getByRole("heading", { name: titre, exact: true });
  }

  /** Fills and submits the creation form. */
  async create(course: CourseForm) {
    await this.page.goto("/formations/nouvelle");
    await this.page.getByLabel("Titre").fill(course.titre);
    await this.page.getByLabel("Catégorie").fill(course.categorie);
    await this.page.getByLabel("Description").fill(course.description);
    await this.page.getByLabel("Niveau").selectOption(course.niveau);
    await this.page.getByLabel("Prix (€)").fill(String(course.prix));
    await this.page.getByLabel("Durée (heures)").fill(String(course.dureeHeures));
    await this.page.getByLabel("Capacité maximale").fill(String(course.capaciteMax));
    await this.page.getByLabel("Formateur").selectOption(course.formateurId);
    await this.page.getByLabel("Date et heure de début").fill(course.dateDebut);
    await this.page.getByLabel("Date et heure de fin").fill(course.dateFin);
    await this.page.getByLabel("Statut").selectOption(course.statut);
    await this.page.getByRole("button", { name: "Enregistrer" }).click();
  }

  /** Clicks "Supprimer" and accepts the browser confirmation. */
  async delete() {
    this.page.once("dialog", (dialog) => void dialog.accept());
    await this.deleteButton.click();
  }

  error(message: string): Locator {
    return this.page.getByRole("alert").filter({ hasText: message });
  }

  success(message: string): Locator {
    return this.page.getByRole("status").filter({ hasText: message });
  }
}
