"use client";

import Link from "next/link";
import { FormEvent, useEffect, useMemo, useState } from "react";
import { useRouter } from "next/navigation";
import { DashboardHeader } from "@/components/DashboardHeader";
import { getTopics, Topic } from "@/lib/api";
import { clearSession, getToken } from "@/lib/session";

type SubjectSummary = {
  name: string;
  topicCount: number;
  importantCount: number;
};

function groupSubjects(topics: Topic[]): SubjectSummary[] {
  const groups = new Map<string, { topicCount: number; importantCount: number }>();

  for (const item of topics) {
    const existing = groups.get(item.subject);
    if (existing) {
      existing.topicCount += 1;
      if (item.important) existing.importantCount += 1;
    } else {
      groups.set(item.subject, {
        topicCount: 1,
        importantCount: item.important ? 1 : 0,
      });
    }
  }

  return Array.from(groups.entries()).map(([name, counts]) => ({
    name,
    topicCount: counts.topicCount,
    importantCount: counts.importantCount,
  }));
}

function isUnauthorized(message: string): boolean {
  const normalized = message.toLowerCase();
  return normalized.includes("unauthorized") || normalized.includes("401");
}

export default function TopicsPage() {
  const router = useRouter();
  const [topics, setTopics] = useState<Topic[]>([]);
  const [newSubject, setNewSubject] = useState("");
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  useEffect(() => {
    async function loadTopics() {
      const token = getToken();
      if (!token) {
        router.replace("/login");
        return;
      }

      try {
        setError("");
        setLoading(true);
        setTopics(await getTopics(token));
      } catch (caught) {
        const message = caught instanceof Error ? caught.message : "Something went wrong.";
        if (isUnauthorized(message)) {
          clearSession();
          router.replace("/login");
          return;
        }
        setError(message);
      } finally {
        setLoading(false);
      }
    }

    void loadTopics();
  }, [router]);

  const subjects = useMemo(() => groupSubjects(topics), [topics]);

  function openNewSubject(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const trimmed = newSubject.trim();
    if (!trimmed) {
      setError("Please enter a subject name.");
      return;
    }

    setError("");
    router.push(`/subjects?name=${encodeURIComponent(trimmed)}`);
  }

  return (
    <div className="app-shell">
      <DashboardHeader />
      <main className="page">
        <section className="hero">
          <div>
            <p className="eyebrow">Study workspace</p>
            <h1>My Subjects</h1>
            <p>
              Browse your study subjects, open one to manage its topics, or start a new subject.
              Everything stays private to your account.
            </p>
          </div>
          <div className="hero-actions">
            <Link className="button button-secondary" href="/study-plan">Make a study plan</Link>
            <Link className="button button-secondary" href="/chat">Ask your PDFs</Link>
            <Link className="button button-secondary" href="/moodle">Connect Moodle</Link>
          </div>
        </section>

        {error && <div className="alert" role="alert">{error}</div>}

        <div className="topic-workspace">
          <section>
            <h2 className="section-title">Your subjects</h2>
            {loading ? (
              <p className="loading">Loading your subjects…</p>
            ) : subjects.length === 0 ? (
              <div className="empty">
                <div className="empty-icon">▤</div>
                <h2>No subjects yet</h2>
                <p>
                  Enter a subject name on the right to open it, then add your first topic to save it
                  to your account.
                </p>
              </div>
            ) : (
              <div className="topic-list">
                {subjects.map((subject) => (
                  <article className="topic-card" key={subject.name}>
                    <div>
                      <p className="topic-subject">Subject</p>
                      <h3 className="topic-name">
                        <Link href={`/subjects?name=${encodeURIComponent(subject.name)}`}>
                          {subject.name}
                        </Link>
                      </h3>
                      <div className="subject-meta">
                        <span className="subject-count">
                          {subject.topicCount} {subject.topicCount === 1 ? "topic" : "topics"}
                        </span>
                        {subject.importantCount > 0 && (
                          <span className="topic-important">
                            ★ {subject.importantCount} important
                          </span>
                        )}
                      </div>
                    </div>
                    <div className="topic-actions">
                      <Link
                        className="button button-secondary button-small"
                        href={`/subjects?name=${encodeURIComponent(subject.name)}`}
                      >
                        Open
                      </Link>
                    </div>
                  </article>
                ))}
              </div>
            )}
          </section>

          <aside className="panel">
            <h2>Start a subject</h2>
            <p>
              Enter a subject name to open its workspace. A new subject is saved as soon as you add
              its first topic.
            </p>
            <form className="form" onSubmit={openNewSubject}>
              <div className="field">
                <label htmlFor="new-subject">Subject</label>
                <input
                  id="new-subject"
                  value={newSubject}
                  onChange={(event) => setNewSubject(event.target.value)}
                  placeholder="For example, Java"
                  required
                />
              </div>
              <div className="form-actions">
                <button className="button button-primary" type="submit">
                  Open subject
                </button>
              </div>
            </form>
          </aside>
        </div>
      </main>
    </div>
  );
}
