import { Suspense } from "react";

import { FormationDetailRoute } from "@/components/formations/FormationDetailRoute";

export default function FormationDetailPage() {
  return (
    <Suspense fallback={<p role="status" className="p-6">Chargement…</p>}>
      <FormationDetailRoute />
    </Suspense>
  );
}
