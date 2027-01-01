"use client";

import { useEffect, useRef, useState } from "react";

import { Button, type ButtonVariant } from "@/components/ui/Button";
import { useToast } from "@/components/ui/Toast";
import { ApiRequestError, api } from "@/lib/api";
import type { Inscription, Role } from "@/lib/types";

import { messageOf } from "./format";

type ActionName = "valider" | "refuser" | "annuler";

const actions: Record<
  ActionName,
  { label: string; variant: ButtonVariant; done: string; confirm?: string }
> = {
  valider: { label: "Valider", variant: "primary", done: "Inscription validée." },
  refuser: {
    label: "Refuser",
    variant: "danger",
    done: "Inscription refusée.",
    confirm: "Refuser cette inscription",
  },
  annuler: {
    label: "Annuler",
    variant: "danger",
    done: "Inscription annulée.",
    confirm: "Annuler cette inscription",
  },
};

function availableActions(
  role: Role,
  inscription: Inscription,
  courseStarted: boolean,
): ActionName[] {
  if (role === "ADMIN" && inscription.statut === "EN_ATTENTE") {
    return ["valider", "refuser"];
  }
  if (
    role === "ETUDIANT" &&
    inscription.statut !== "ANNULEE" &&
    inscription.note === null &&
    !courseStarted
  ) {
    return ["annuler"];
  }
  return [];
}

export interface InscriptionActionsProps {
  inscription: Inscription;
  role: Role;
  /** Names the row in confirmations and accessible labels. */
  description: string;
  /** Hides the student cancellation; the API stays the judge. */
  courseStarted: boolean;
  /** True while the list reloads: the row may be out of date. */
  disabled: boolean;
  onDone: () => void;
  onConflict: (message: string) => void;
}

export function InscriptionActions({
  inscription,
  role,
  description,
  courseStarted,
  disabled,
  onDone,
  onConflict,
}: InscriptionActionsProps) {
  const { showToast } = useToast();
  const [pending, setPending] = useState<ActionName | null>(null);
  const [error, setError] = useState<string | null>(null);
  const restoreFocus = useRef<HTMLButtonElement | null>(null);
  const available = availableActions(role, inscription, courseStarted);

  useEffect(() => {
    if (pending !== null || !restoreFocus.current) return;
    const trigger = restoreFocus.current;
    restoreFocus.current = null;
    if (document.activeElement === document.body && trigger.isConnected) {
      trigger.focus();
    }
  });

  async function run(name: ActionName, trigger: HTMLButtonElement) {
    const action = actions[name];
    if (action.confirm && !window.confirm(`${action.confirm} (${description}) ?`)) {
      return;
    }
    setPending(name);
    setError(null);
    try {
      await api.post<Inscription>(`/inscriptions/${inscription.id}/${name}`);
      showToast(action.done, "success");
      onDone();
    } catch (requestError) {
      const message = messageOf(requestError, "L’action n’a pas pu être effectuée.");
      if (requestError instanceof ApiRequestError && requestError.status === 409) {
        onConflict(message);
      } else {
        setError(message);
      }
    } finally {
      if (document.activeElement === document.body && trigger.isConnected) {
        restoreFocus.current = trigger;
      }
      setPending(null);
    }
  }

  if (available.length === 0) {
    return <span className="text-muted-foreground">—</span>;
  }
  return (
    <div className="flex flex-col gap-2">
      <div className="flex flex-wrap gap-2">
        {available.map((name) => (
          <Button
            key={name}
            variant={actions[name].variant}
            loading={pending === name}
            disabled={disabled || pending !== null}
            aria-label={`${actions[name].label} : ${description}`}
            onClick={(event) => void run(name, event.currentTarget)}
          >
            {actions[name].label}
          </Button>
        ))}
      </div>
      {error && (
        <p role="alert" className="text-sm font-medium text-danger">
          {error}
        </p>
      )}
    </div>
  );
}
