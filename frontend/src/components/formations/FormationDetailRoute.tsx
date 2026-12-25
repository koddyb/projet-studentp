"use client";

import { useParams } from "next/navigation";

import { FormationDetail } from "./FormationDetail";

export function FormationDetailRoute() {
  const { id } = useParams<{ id: string }>();
  return <FormationDetail id={id} />;
}
