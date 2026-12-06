import { Suspense } from "react";
import { SubjectDetailClient } from "@/components/SubjectDetailClient";

export default function SubjectPage() {
  return (
    <Suspense
      fallback={
        <div className="app-shell">
          <main className="page">
            <p className="loading">Loading subject…</p>
          </main>
        </div>
      }
    >
      <SubjectDetailClient />
    </Suspense>
  );
}
