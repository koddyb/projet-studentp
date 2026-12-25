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

export type Niveau = "L1" | "L2" | "L3" | "M1" | "M2";

export interface Etudiant {
  id: string;
  nom: string;
  prenom: string;
  email: string;
  niveau: Niveau;
  statut: StatutCompte;
  dateCreation: string;
}

export interface EtudiantCreate {
  nom: string;
  prenom: string;
  email: string;
  motDePasse: string;
  niveau: Niveau;
}

export type EtudiantUpdate = Omit<EtudiantCreate, "motDePasse">;

export interface Formateur {
  id: string;
  nom: string;
  prenom: string;
  email: string;
  specialite: string;
  statut: StatutCompte;
}

export interface FormateurCreate {
  nom: string;
  prenom: string;
  email: string;
  motDePasse: string;
  specialite: string;
}

export type FormateurUpdate = Omit<FormateurCreate, "motDePasse">;

export type StatutFormation =
  | "BROUILLON"
  | "OUVERTE"
  | "TERMINEE"
  | "ANNULEE";

export interface Formation {
  id: string;
  titre: string;
  description: string;
  categorie: string;
  niveau: Niveau;
  prix: number;
  dureeHeures: number;
  capaciteMax: number;
  formateurId: string;
  dateDebut: string;
  dateFin: string;
  statut: StatutFormation;
}

export type FormationWrite = Omit<Formation, "id">;