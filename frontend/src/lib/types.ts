// Common API types shared by every page (see docs/api-contract.md).

export interface FieldError {
  field: string;
  message: string;
}

export interface ApiError {
  timestamp: string;
  status: number;
  code: string;
  message: string;
  path: string;
  fieldErrors: FieldError[];
}

export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export type Role = "ADMIN" | "FORMATEUR" | "ETUDIANT";

export type StatutCompte = "ACTIF" | "INACTIF";

export interface SessionResponse {
  id: string;
  email: string;
  role: Role;
  statut: StatutCompte;
}

export interface LoginRequest {
  email: string;
  motDePasse: string;
}

export interface Totaux {
  etudiants: number;
  formateurs: number;
  formations: number;
  inscriptions: number;
}

export interface InscriptionsParFormation {
  formationId: string;
  titre: string;
  nombre: number;
}

export interface FormationsParCategorie {
  categorie: string;
  nombre: number;
}

export interface PrixMoyen {
  prixMoyen: number | null;
}

export interface MoyenneGenerale {
  moyenne: number | null;
}

export interface TopEtudiant {
  etudiantId: string;
  nom: string;
  prenom: string;
  moyenne: number;
  nombreNotes: number;
}

export interface StatistiquesFormation {
  formationId: string;
  titre: string;
  inscriptionsConfirmees: number;
  moyenne: number | null;
}

export interface InscriptionResponse {
  id: string;
  etudiantId: string;
  formationId: string;
  dateInscription: string;
  statut: "EN_ATTENTE" | "CONFIRMEE" | "ANNULEE";
  note: number | null;
}

export interface NotesEtudiant {
  etudiantId: string;
  notes: InscriptionResponse[];
  moyenne: number | null;
}
