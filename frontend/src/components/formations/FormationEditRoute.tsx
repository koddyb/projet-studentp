"use client";

import { useParams } from "next/navigation";

import { FormationForm } from "./FormationForm";

export function FormationEditRoute() {
  const { id } = useParams<{ id: string }>();
  return <FormationForm formationId={id} />;
}
