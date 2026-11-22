"use client";
import Link from "next/link";
import { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { DashboardHeader } from "@/components/DashboardHeader";
import { deleteTopic, getTopic, Topic } from "@/lib/api";
import { clearSession, getToken } from "@/lib/session";

export function TopicDetailClient({ id }: { id: string }) {
  const router = useRouter(); const [topic, setTopic] = useState<Topic | null>(null); const [error, setError] = useState("");
  useEffect(() => { async function load() { const token = getToken(); if (!token) { router.replace("/login"); return; } try { setTopic(await getTopic(token, id)); } catch (caught) { const message = caught instanceof Error ? caught.message : "Unable to load this topic."; if (message.toLowerCase().includes("unauthorized")) { clearSession(); router.replace("/login"); } else setError(message); } } void load(); }, [id, router]);
  async function remove() { if (!topic || !window.confirm(`Delete “${topic.topic}”? This cannot be undone.`)) return; const token = getToken(); if (!token) { router.replace("/login"); return; } try { await deleteTopic(token, topic.id); router.replace("/topics"); } catch (caught) { setError(caught instanceof Error ? caught.message : "Unable to delete this topic."); } }
  return <div className="app-shell"><DashboardHeader /><main className="page"><Link className="back-link" href="/topics">← Back to My Topics</Link>{error ? <div className="alert" role="alert" style={{ marginTop: 24 }}>{error}</div> : !topic ? <p className="loading">Loading topic…</p> : <article className="detail-card"><p className="eyebrow">{topic.subject}</p><h1>{topic.topic}</h1><p style={{ color: "var(--muted)", lineHeight: 1.6, marginBottom: 32 }}>This is your topic detail space. Notes and AI study tools will be added in later roadmap phases.</p><div className="form-actions"><Link className="button button-primary" href="/topics">Edit from My Topics</Link><button className="button button-danger" onClick={() => void remove()}>Delete topic</button></div></article>}</main></div>;
}
