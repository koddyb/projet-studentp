"use client";

import { useParams } from "next/navigation";

import { PersonneForm } from "./PersonneForm";

export function EtudiantEditRoute() {
  const { id } = useParams<{ id: string }>();
  return <PersonneForm type="etudiant" id={id} />;
}
