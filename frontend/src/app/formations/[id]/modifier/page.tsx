import { Suspense } from "react";

import { FormationEditRoute } from "@/components/formations/FormationEditRoute";

export default function EditFormationPage() {
  return (
    <Suspense fallback={<p role="status" className="p-6">Chargement…</p>}>
      <FormationEditRoute />
    </Suspense>
  );
}
