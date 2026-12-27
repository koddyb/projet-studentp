import { Suspense } from "react";

import { FormateurEditRoute } from "@/components/personnes/FormateurEditRoute";

export default function EditFormateurPage() {
  return (
    <Suspense fallback={<p role="status" className="p-6">Chargement…</p>}>
      <FormateurEditRoute />
    </Suspense>
  );
}
