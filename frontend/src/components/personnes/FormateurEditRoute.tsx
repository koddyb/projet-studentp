"use client";

import { useParams } from "next/navigation";

import { PersonneForm } from "./PersonneForm";

export function FormateurEditRoute() {
  const { id } = useParams<{ id: string }>();
  return <PersonneForm type="formateur" id={id} />;
}
