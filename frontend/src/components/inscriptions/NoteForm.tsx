"use client";

import { useState, type FormEvent } from "react";

import { Button } from "@/components/ui/Button";
import { Input } from "@/components/ui/Input";
import { useToast } from "@/components/ui/Toast";
import { ApiRequestError, api } from "@/lib/api";
import type { Inscription, NoteUpdate } from "@/lib/types";

import { messageOf } from "./format";

/** Accepts "12", "12.5" or "12,5"; null when it is not a grade from 0 to 20. */
function parseNote(value: string): number | null {
  const text = value.trim();
  if (!/^\d{1,2}([.,]\d{1,2})?$/.test(text)) return null;
  const note = Number(text.replace(",", "."));
  return note <= 20 ? note : null;
}

export interface NoteFormProps {
  inscription: Inscription;
  description: string;
  onDone: () => void;
  onConflict: (message: string) => void;
  disabled: boolean;
}

export function NoteForm({ inscription, description, onDone, onConflict, disabled }: NoteFormProps) {
  const { showToast } = useToast();
  const [value, setValue] = useState(
    inscription.note === null ? "" : String(inscription.note).replace(".", ","),
  );
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | undefined>();

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = event.currentTarget;
    const note = parseNote(value);
    if (note === null) {
      setError("Saisissez une note entre 0 et 20, avec deux décimales au plus.");
      return;
    }
    const body: NoteUpdate = { note };
    setSaving(true);
    setError(undefined);
    try {
      await api.put<Inscription>(`/inscriptions/${inscription.id}/note`, body);
      showToast("Note enregistrée.", "success");
      onDone();
    } catch (requestError) {
      const fieldMessage =
        requestError instanceof ApiRequestError
          ? requestError.fieldErrors[0]?.message
          : undefined;
      const message = fieldMessage ??
        messageOf(requestError, "La note n’a pas pu être enregistrée.");
      if (requestError instanceof ApiRequestError && requestError.status === 409) {
        onConflict(message);
      } else {
        setError(message);
      }
    } finally {
      setSaving(false);
      // Disabling the button drops its focus: stay on this row, unless the
      // user has already moved on.
      const focused = document.activeElement;
      if (!focused || focused === document.body || form.contains(focused)) {
        form.querySelector("input")?.focus();
      }
    }
  }

  return (
    <form
      noValidate
      onSubmit={(event) => void submit(event)}
      className="flex flex-wrap items-end gap-2"
    >
      <Input
        label="Note sur 20"
        aria-label={`Note sur 20 : ${description}`}
        name="note"
        inputMode="decimal"
        autoComplete="off"
        value={value}
        error={error}
        onChange={(event) => setValue(event.target.value)}
        wrapperClassName="w-40"
      />
      <Button
        type="submit"
        variant="secondary"
        loading={saving}
        disabled={disabled}
        aria-label={`Enregistrer la note : ${description}`}
      >
        Enregistrer
      </Button>
    </form>
  );
}
