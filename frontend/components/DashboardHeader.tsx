"use client";
import { useRouter } from "next/navigation";
import { Brand } from "./Brand";
import { clearSession } from "@/lib/session";

export function DashboardHeader() {
  const router = useRouter();
  function logout() { clearSession(); router.replace("/login"); }
  return <header className="site-header"><div className="header-inner"><Brand /><div className="header-actions"><span className="user-name">Your private workspace</span><button className="button button-secondary button-small" onClick={logout}>Log out</button></div></div></header>;
}
