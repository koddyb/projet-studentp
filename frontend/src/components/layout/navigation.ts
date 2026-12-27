import type { Role } from "@/lib/types";

export interface NavItem {
  href: string;
  label: string;
}

export const ROLE_LABELS: Record<Role, string> = {
  ADMIN: "Administrateur",
  FORMATEUR: "Formateur",
  ETUDIANT: "Étudiant",
};

const dashboard: NavItem = { href: "/dashboard", label: "Tableau de bord" };
const courses: NavItem = { href: "/formations", label: "Formations" };

/** Menu entries only: access is enforced by the pages and the backend. */
export const NAV_ITEMS: Record<Role, NavItem[]> = {
  ADMIN: [
    dashboard,
    courses,
    { href: "/etudiants", label: "Étudiants" },
    { href: "/formateurs", label: "Formateurs" },
    { href: "/inscriptions", label: "Inscriptions" },
  ],
  FORMATEUR: [
    dashboard,
    courses,
    { href: "/inscriptions", label: "Inscriptions" },
  ],
  ETUDIANT: [
    dashboard,
    courses,
    { href: "/inscriptions", label: "Mes inscriptions" },
    { href: "/mes-notes", label: "Mes notes" },
  ],
};

const PAGES_WITHOUT_NAV = ["/login", "/register"];

export function hidesNavigation(pathname: string): boolean {
  return PAGES_WITHOUT_NAV.includes(pathname);
}

export function isActive(pathname: string, href: string): boolean {
  return pathname === href || pathname.startsWith(`${href}/`);
}
