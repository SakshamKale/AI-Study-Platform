"use client";

import { FormEvent, useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import {
  createFlashcard,
  deleteFlashcard,
  Flashcard,
  FlashcardInput,
  FlashcardRating,
  FlashcardReview,
  generateFlashcards,
  getFlashcardReviews,
  getFlashcards,
  reviewFlashcard,
  updateFlashcard,
} from "@/lib/api";
import { clearSession, getToken } from "@/lib/session";

const ratings: FlashcardRating[] = ["AGAIN", "HARD", "GOOD", "EASY"];
const ratingLabels: Record<FlashcardRating, string> = { AGAIN: "Again", HARD: "Hard", GOOD: "Good", EASY: "Easy" };

function isUnauthorized(message: string) {
  const normalized = message.toLowerCase();
  return normalized.includes("unauthorized") || normalized.includes("401");
}

export function FlashcardPanel({ topicId }: { topicId: number }) {
  const router = useRouter();
  const [cards, setCards] = useState<Flashcard[]>([]);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [showForm, setShowForm] = useState(false);
  const [editingId, setEditingId] = useState<number | null>(null);
  const [front, setFront] = useState("");
  const [back, setBack] = useState("");
  const [revealed, setRevealed] = useState<Record<number, boolean>>({});
  const [history, setHistory] = useState<Record<number, FlashcardReview[]>>({});
  const [historyOpen, setHistoryOpen] = useState<Record<number, boolean>>({});

  function tokenOrRedirect() {
    const token = getToken();
    if (!token) router.replace("/login");
    return token;
  }

  useEffect(() => {
    const token = getToken();
    if (!token) { router.replace("/login"); return; }
    let active = true;
    getFlashcards(token, topicId).then((loaded) => {
      if (active) setCards(loaded);
    }).catch((caught: unknown) => {
      if (!active) return;
      const message = caught instanceof Error ? caught.message : "Unable to load flashcards.";
      if (isUnauthorized(message)) { clearSession(); router.replace("/login"); }
      else setError(message);
    }).finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [topicId, router]);

  function startCreate() {
    setEditingId(null); setFront(""); setBack(""); setShowForm(true); setError(""); setNotice("");
  }

  function startEdit(card: Flashcard) {
    setEditingId(card.id); setFront(card.front); setBack(card.back); setShowForm(true); setError(""); setNotice("");
  }

  async function saveCard(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const token = tokenOrRedirect();
    if (!token) return;
    const input: FlashcardInput = { front: front.trim(), back: back.trim() };
    setBusy(true); setError(""); setNotice("");
    try {
      const saved = editingId === null
        ? await createFlashcard(token, topicId, input)
        : await updateFlashcard(token, editingId, input);
      setCards((current) => editingId === null ? [saved, ...current] : current.map((card) => card.id === saved.id ? saved : card));
      setShowForm(false); setNotice(editingId === null ? "Flashcard added." : "Flashcard updated.");
    } catch (caught) {
      const message = caught instanceof Error ? caught.message : "Unable to save this flashcard.";
      if (isUnauthorized(message)) { clearSession(); router.replace("/login"); }
      else setError(message);
    } finally { setBusy(false); }
  }

  async function createAiCards() {
    const token = tokenOrRedirect();
    if (!token) return;
    setBusy(true); setError(""); setNotice("");
    try {
      const generated = await generateFlashcards(token, topicId);
      setCards((current) => [...generated, ...current]);
      setRevealed({});
      setNotice(`${generated.length} AI flashcards generated and saved.`);
    } catch (caught) {
      const message = caught instanceof Error ? caught.message : "Unable to generate flashcards.";
      if (isUnauthorized(message)) { clearSession(); router.replace("/login"); }
      else setError(message);
    } finally { setBusy(false); }
  }

  async function removeCard(card: Flashcard) {
    if (!window.confirm("Delete this flashcard and its review history?")) return;
    const token = tokenOrRedirect();
    if (!token) return;
    setBusy(true); setError("");
    try {
      await deleteFlashcard(token, card.id);
      setCards((current) => current.filter((item) => item.id !== card.id));
      setNotice("Flashcard and its review history deleted.");
    } catch (caught) {
      const message = caught instanceof Error ? caught.message : "Unable to delete this flashcard.";
      if (isUnauthorized(message)) { clearSession(); router.replace("/login"); }
      else setError(message);
    } finally { setBusy(false); }
  }

  async function rateCard(card: Flashcard, rating: FlashcardRating) {
    const token = tokenOrRedirect();
    if (!token) return;
    setBusy(true); setError("");
    try {
      const created = await reviewFlashcard(token, card.id, rating);
      setHistory((current) => ({ ...current, [card.id]: [created, ...(current[card.id] ?? [])] }));
      setNotice(`Review saved: ${ratingLabels[rating]}.`);
    } catch (caught) {
      const message = caught instanceof Error ? caught.message : "Unable to save this review.";
      if (isUnauthorized(message)) { clearSession(); router.replace("/login"); }
      else setError(message);
    } finally { setBusy(false); }
  }

  async function toggleHistory(card: Flashcard) {
    if (historyOpen[card.id]) {
      setHistoryOpen((current) => ({ ...current, [card.id]: false }));
      return;
    }
    const token = tokenOrRedirect();
    if (!token) return;
    setBusy(true); setError("");
    try {
      const reviews = await getFlashcardReviews(token, card.id);
      setHistory((current) => ({ ...current, [card.id]: reviews }));
      setHistoryOpen((current) => ({ ...current, [card.id]: true }));
    } catch (caught) {
      const message = caught instanceof Error ? caught.message : "Unable to load review history.";
      if (isUnauthorized(message)) { clearSession(); router.replace("/login"); }
      else setError(message);
    } finally { setBusy(false); }
  }

  return <section className="study-panel" aria-labelledby="flashcards-heading">
    <div className="study-panel-toolbar"><div><p className="eyebrow">Review and remember</p><h2 className="section-title" id="flashcards-heading">Flashcards</h2></div><span className="notes-count">{cards.length} {cards.length === 1 ? "card" : "cards"}</span></div>
    {error && <div className="alert" role="alert">{error}</div>}{notice && <div className="alert success" role="status">{notice}</div>}
    <div className="form-actions study-actions"><button className="button button-primary" type="button" onClick={startCreate} disabled={busy}>Add flashcard</button><button className="button button-secondary" type="button" onClick={() => void createAiCards()} disabled={busy}>{busy ? "Working…" : "Generate with AI"}</button></div>
    {showForm && <form className="learning-form flashcard-editor" onSubmit={(event) => void saveCard(event)}><h3>{editingId === null ? "Add a flashcard" : "Edit flashcard"}</h3><div className="field"><label htmlFor="flashcard-front">Front</label><textarea id="flashcard-front" value={front} maxLength={1000} onChange={(event) => setFront(event.target.value)} required /></div><div className="field"><label htmlFor="flashcard-back">Answer</label><textarea id="flashcard-back" value={back} maxLength={5000} onChange={(event) => setBack(event.target.value)} required /></div><div className="form-actions"><button className="button button-primary" type="submit" disabled={busy}>{busy ? "Saving…" : "Save flashcard"}</button><button className="button button-secondary" type="button" onClick={() => setShowForm(false)}>Cancel</button></div></form>}
    {loading ? <p className="loading">Loading flashcards…</p> : cards.length === 0 ? <div className="note-empty"><h3>No flashcards yet</h3><p>Add cards yourself or generate a set from this topic.</p></div> : <div className="learning-list">{cards.map((card) => <article className="learning-card flashcard-card" key={card.id}><div className="flashcard-face"><p className="eyebrow">{revealed[card.id] ? "Answer" : "Question"}</p><p>{revealed[card.id] ? card.back : card.front}</p></div><div className="note-actions"><button className="button button-primary button-small" type="button" onClick={() => setRevealed((current) => ({ ...current, [card.id]: !current[card.id] }))}>{revealed[card.id] ? "Show question" : "Show answer"}</button><button className="button button-secondary button-small" type="button" onClick={() => startEdit(card)}>Edit</button><button className="button button-danger button-small" type="button" onClick={() => void removeCard(card)} disabled={busy}>Delete</button></div>{revealed[card.id] && <div className="flashcard-ratings"><p className="input-help">How well did you remember?</p>{ratings.map((rating) => <button className="button button-secondary button-small" type="button" key={rating} onClick={() => void rateCard(card, rating)} disabled={busy}>{ratingLabels[rating]}</button>)}</div>}<button className="text-button" type="button" onClick={() => void toggleHistory(card)} disabled={busy}>{historyOpen[card.id] ? "Hide review history" : "Review history"}</button>{historyOpen[card.id] && <div className="flashcard-history">{(history[card.id] ?? []).length === 0 ? <p>No reviews yet.</p> : <ol className="history-list">{history[card.id].map((review) => <li key={review.id}><strong>{ratingLabels[review.rating]}</strong><time dateTime={review.reviewedAt}>{new Date(review.reviewedAt).toLocaleString()}</time></li>)}</ol>}</div>}</article>)}</div>}
  </section>;
}
