"use client";

import { useEffect } from "react";
import { useRouter } from "next/navigation";
import { getToken } from "@/lib/session";

export default function Home() {
  const router = useRouter();

  useEffect(() => {
    router.replace(getToken() ? "/moodle" : "/login");
  }, [router]);

  return <p className="loading">Opening Moodle import…</p>;
}
