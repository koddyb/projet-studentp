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
