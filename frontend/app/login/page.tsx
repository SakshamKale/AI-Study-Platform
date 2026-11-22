"use client";
import Link from "next/link";
import { FormEvent, useState } from "react";
import { useRouter } from "next/navigation";
import { Brand } from "@/components/Brand";
import { loginUser } from "@/lib/api";
import { saveSession } from "@/lib/session";

export default function LoginPage() {
  const router = useRouter(); const [email, setEmail] = useState(""); const [password, setPassword] = useState(""); const [error, setError] = useState(""); const [submitting, setSubmitting] = useState(false);
  async function submit(event: FormEvent<HTMLFormElement>) { event.preventDefault(); setError(""); setSubmitting(true); try { const result = await loginUser({ email, password }); saveSession(result.token, result.name); router.replace("/topics"); } catch (caught) { setError(caught instanceof Error ? caught.message : "Unable to log in."); } finally { setSubmitting(false); } }
  return <main className="auth-page"><section className="auth-intro"><Brand /><h1>Your study space, organised and calm.</h1><p>Keep subjects and topics in one simple workspace. AI features will join this foundation later.</p><ul className="feature-list"><li>Organise subjects and topics</li><li>Keep every topic private to your account</li><li>Build a focused study habit</li></ul></section><section className="auth-panel"><div className="auth-card"><h2>Welcome back</h2><p>Log in to continue your study workspace.</p>{error && <div className="alert" role="alert">{error}</div>}<form className="form" onSubmit={submit}><div className="field"><label htmlFor="email">Email</label><input id="email" type="email" autoComplete="email" value={email} onChange={(e) => setEmail(e.target.value)} required /></div><div className="field"><label htmlFor="password">Password</label><input id="password" type="password" autoComplete="current-password" minLength={8} value={password} onChange={(e) => setPassword(e.target.value)} required /></div><button className="button button-primary" disabled={submitting}>{submitting ? "Logging in…" : "Log in"}</button></form><p className="form-footer">New to Focused Study? <Link href="/register">Create an account</Link></p></div></section></main>;
}
