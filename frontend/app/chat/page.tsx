"use client";

import Link from "next/link";
import { FormEvent, useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { DashboardHeader } from "@/components/DashboardHeader";
import { chatWithSavedPdfs, SyllabusChatResponse } from "@/lib/api";
import { clearSession, getToken } from "@/lib/session";

type ChatMessage = { question: string; response: SyllabusChatResponse };

function isUnauthorized(message: string): boolean {
  const normalized = message.toLowerCase();
  return normalized.includes("unauthorized") || normalized.includes("401");
}

export default function PdfChatPage() {
  const router = useRouter();
  const [question, setQuestion] = useState("");
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    const savedToken = getToken();
    if (!savedToken) {
      router.replace("/login");
      return;
    }
  }, [router]);

  async function sendQuestion(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const trimmed = question.trim();
    const token = getToken();
    if (!token || !trimmed || loading) return;

    setLoading(true);
    setError("");
    try {
      const response = await chatWithSavedPdfs(token, trimmed);
      setMessages((current) => [...current, { question: trimmed, response }]);
      setQuestion("");
    } catch (caught) {
      const message = caught instanceof Error ? caught.message : "Unable to answer from your PDFs.";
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

  return (
    <div className="app-shell">
      <DashboardHeader />
      <main className="page pdf-chat-page">
        <Link className="back-link" href="/topics">← Back to subjects</Link>
        <section className="pdf-chat-heading">
          <p className="eyebrow">Study with your materials</p>
          <h1>Ask your PDFs</h1>
          <p>Ask a question and the platform will search your saved PDFs for useful passages.</p>
        </section>

        <section className="pdf-chat-card" aria-label="Chat with saved PDFs">
          {messages.length === 0 ? (
            <div className="empty pdf-chat-empty">
              <div className="empty-icon">▤</div>
              <h2>Ask about your saved PDFs</h2>
              <p>Your answer will show the PDF file and page used as a source.</p>
            </div>
          ) : (
            <div className="pdf-chat-messages" aria-live="polite">
              {messages.map((message, index) => (
                <article className="pdf-chat-turn" key={`${index}-${message.question}`}>
                  <div className="pdf-chat-question"><strong>You</strong><p>{message.question}</p></div>
                  <div className="pdf-chat-answer">
                    <strong>Answer</strong>
                    <p>{message.response.answer}</p>
                    {message.response.citations.length > 0 && (
                      <div className="pdf-chat-citations">
                        <strong>Sources</strong>
                        <ul>
                          {message.response.citations.map((citation, citationIndex) => (
                            <li key={`${citation.fileName}-${citation.pageNumber}-${citationIndex}`}>
                              {citation.fileName}, page {citation.pageNumber}
                            </li>
                          ))}
                        </ul>
                      </div>
                    )}
                  </div>
                </article>
              ))}
            </div>
          )}

          {error && <div className="alert" role="alert">{error}</div>}
          {loading && <p className="loading" role="status">Searching your PDFs and preparing any missing embeddings…</p>}
          <form className="pdf-chat-form" onSubmit={sendQuestion}>
            <label className="sr-only" htmlFor="pdf-chat-question">Your question</label>
            <textarea
              id="pdf-chat-question"
              value={question}
              maxLength={2000}
              onChange={(event) => setQuestion(event.target.value)}
              placeholder="Ask a question about your saved PDFs"
              required
              rows={3}
            />
            <button className="button button-primary" type="submit" disabled={loading || !question.trim()}>
              {loading ? "Searching…" : "Ask"}
            </button>
          </form>
          <p className="pdf-chat-note">Your chat messages are temporary and clear when you leave this page.</p>
        </section>
      </main>
    </div>
  );
}
