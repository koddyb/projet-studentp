import { Suspense } from "react";

import { EtudiantEditRoute } from "@/components/personnes/EtudiantEditRoute";

export default function EditEtudiantPage() {
  return (
    <Suspense fallback={<p role="status" className="p-6">Chargement…</p>}>
      <EtudiantEditRoute />
    </Suspense>
  );
}
