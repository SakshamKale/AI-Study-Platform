"use client";

import Link from "next/link";
import { FormEvent, useCallback, useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { DashboardHeader } from "@/components/DashboardHeader";
import { FlashcardPanel } from "@/components/FlashcardPanel";
import { QuizPanel } from "@/components/QuizPanel";
import {
  deleteNote,
  deleteTopic,
  generateNote,
  getNotes,
  getTopic,
  Note,
  NoteInput,
  Topic,
  updateNote,
  updateTopic,
} from "@/lib/api";
import { clearSession, getToken } from "@/lib/session";

type NoteEditorState = {
  title: string;
  summary: string;
  keyConcepts: string;
  examples: string;
  practiceQuestions: string;
  diagram: string;
};

function noteToEditor(note: Note): NoteEditorState {
  return {
    title: note.title,
    summary: note.summary,
    keyConcepts: note.keyConcepts.join("\n"),
    examples: note.examples.join("\n"),
    practiceQuestions: note.practiceQuestions.join("\n"),
    diagram: note.diagram ?? "",
  };
}

function lines(value: string): string[] {
  return value.split(/\r?\n/).map((item) => item.trim()).filter(Boolean);
}

function editorToInput(editor: NoteEditorState): NoteInput {
  return {
    title: editor.title,
    summary: editor.summary,
    keyConcepts: lines(editor.keyConcepts),
    examples: lines(editor.examples),
    practiceQuestions: lines(editor.practiceQuestions),
    diagram: editor.diagram.trim() || null,
  };
}

function isUnauthorized(message: string): boolean {
  const normalized = message.toLowerCase();
  return normalized.includes("unauthorized") || normalized.includes("401");
}

export function TopicDetailClient({ id }: { id: string }) {
  const router = useRouter();
  const [topic, setTopic] = useState<Topic | null>(null);
  const [notes, setNotes] = useState<Note[]>([]);
  const [loading, setLoading] = useState(true);
  const [notesLoading, setNotesLoading] = useState(true);
  const [generating, setGenerating] = useState(false);
  const [topicSaving, setTopicSaving] = useState(false);
  const [editingNoteId, setEditingNoteId] = useState<number | null>(null);
  const [editor, setEditor] = useState<NoteEditorState | null>(null);
  const [noteSaving, setNoteSaving] = useState(false);
  const [deletingNoteId, setDeletingNoteId] = useState<number | null>(null);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [activeTab, setActiveTab] = useState<"notes" | "quizzes" | "flashcards">("notes");

  const handleFailure = useCallback((caught: unknown, fallback: string) => {
    const message = caught instanceof Error ? caught.message : fallback;
    if (isUnauthorized(message)) {
      clearSession();
      router.replace("/login");
      return;
    }
    setError(message);
  }, [router]);

  useEffect(() => {
    async function loadTopicWorkspace() {
      const token = getToken();
      if (!token) {
        router.replace("/login");
        return;
      }

      try {
        setError("");
        setLoading(true);
        setNotesLoading(true);
        const [loadedTopic, loadedNotes] = await Promise.all([
          getTopic(token, id),
          getNotes(token, id),
        ]);
        setTopic(loadedTopic);
        setNotes(loadedNotes);
      } catch (caught) {
        handleFailure(caught, "Unable to load this topic and its notes.");
      } finally {
        setLoading(false);
        setNotesLoading(false);
      }
    }

    void loadTopicWorkspace();
  }, [id, router, handleFailure]);

  async function toggleImportant() {
    if (!topic) return;
    const token = getToken();
    if (!token) {
      router.replace("/login");
      return;
    }

    try {
      setError("");
      setNotice("");
      setTopicSaving(true);
      const updated = await updateTopic(token, topic.id, {
        subject: topic.subject,
        topic: topic.topic,
        important: !topic.important,
      });
      setTopic(updated);
      setNotice(updated.important ? "Topic marked as important." : "Topic removed from important topics.");
    } catch (caught) {
      handleFailure(caught, "Unable to update this topic.");
    } finally {
      setTopicSaving(false);
    }
  }

  async function createAiNote() {
    if (!topic) return;
    const token = getToken();
    if (!token) {
      router.replace("/login");
      return;
    }

    try {
      setError("");
      setNotice("");
      setGenerating(true);
      const generated = await generateNote(token, topic.id);
      setNotes((current) => [generated, ...current]);
      setNotice("AI note generated and saved.");
    } catch (caught) {
      handleFailure(caught, "Unable to generate an AI note.");
    } finally {
      setGenerating(false);
    }
  }

  function beginEditing(note: Note) {
    setError("");
    setNotice("");
    setEditingNoteId(note.id);
    setEditor(noteToEditor(note));
  }

  function cancelEditing() {
    setEditingNoteId(null);
    setEditor(null);
  }

  async function saveNote(event: FormEvent<HTMLFormElement>, noteId: number) {
    event.preventDefault();
    if (!editor) return;
    const token = getToken();
    if (!token) {
      router.replace("/login");
      return;
    }

    try {
      setError("");
      setNotice("");
      setNoteSaving(true);
      const updated = await updateNote(token, noteId, editorToInput(editor));
      setNotes((current) => current.map((note) => note.id === updated.id ? updated : note));
      cancelEditing();
      setNotice("Note updated.");
    } catch (caught) {
      handleFailure(caught, "Unable to update this note.");
    } finally {
      setNoteSaving(false);
    }
  }

  async function removeNote(note: Note) {
    if (!window.confirm(`Delete “${note.title}”? This cannot be undone.`)) return;
    const token = getToken();
    if (!token) {
      router.replace("/login");
      return;
    }

    try {
      setError("");
      setNotice("");
      setDeletingNoteId(note.id);
      await deleteNote(token, note.id);
      setNotes((current) => current.filter((item) => item.id !== note.id));
      if (editingNoteId === note.id) cancelEditing();
      setNotice("Note deleted.");
    } catch (caught) {
      handleFailure(caught, "Unable to delete this note.");
    } finally {
      setDeletingNoteId(null);
    }
  }

  async function removeTopic() {
    if (!topic || !window.confirm(`Delete “${topic.topic}”? This also deletes its notes, quizzes, flashcards, and review history.`)) return;
    const token = getToken();
    if (!token) {
      router.replace("/login");
      return;
    }

    try {
      setError("");
      await deleteTopic(token, topic.id);
      router.replace(`/subjects?name=${encodeURIComponent(topic.subject)}`);
    } catch (caught) {
      handleFailure(caught, "Unable to delete this topic.");
    }
  }

  return <div className="app-shell"><DashboardHeader /><main className="page"><Link className="back-link" href={topic ? `/subjects?name=${encodeURIComponent(topic.subject)}` : "/topics"}>{topic ? `← Back to ${topic.subject}` : "← Back to Subjects"}</Link>{error && <div className="alert" role="alert" style={{ marginTop: 24 }}>{error}</div>}{notice && <div className="alert success" role="status" style={{ marginTop: 24 }}>{notice}</div>}{loading || !topic ? <p className="loading">Loading topic…</p> : <>
    <article className="detail-card topic-detail-card">
      <div className="detail-heading">
        <div><p className="eyebrow">{topic.subject}</p><h1>{topic.topic}</h1><p className="detail-description">Your private study workspace for this topic.</p></div>
        <button className={`important-toggle${topic.important ? " active" : ""}`} type="button" aria-pressed={topic.important} onClick={() => void toggleImportant()} disabled={topicSaving}>{topic.important ? "★ Important" : "☆ Mark important"}</button>
      </div>
      <div className="form-actions"><button className="button button-primary" type="button" onClick={() => void createAiNote()} disabled={generating}>{generating ? "Generating…" : "Generate notes with AI"}</button><button className="button button-danger" type="button" onClick={() => void removeTopic()}>Delete topic</button></div>
    </article>
    <div className="study-tabs" aria-label="Topic study tools">{(["notes", "quizzes", "flashcards"] as const).map((tab) => <button className={`study-tab${activeTab === tab ? " active" : ""}`} type="button" aria-pressed={activeTab === tab} key={tab} onClick={() => setActiveTab(tab)}>{tab === "notes" ? "Notes" : tab === "quizzes" ? "Quizzes" : "Flashcards"}</button>)}</div>
    <div>
    {activeTab === "quizzes" ? <QuizPanel topicId={topic.id} /> : activeTab === "flashcards" ? <FlashcardPanel topicId={topic.id} /> : <section className="notes-section" aria-labelledby="notes-heading"><div className="notes-toolbar"><div><p className="eyebrow">Study notes</p><h2 className="section-title" id="notes-heading">Saved notes</h2></div><span className="notes-count">{notes.length} {notes.length === 1 ? "note" : "notes"}</span></div>{notesLoading ? <p className="loading">Loading notes…</p> : notes.length === 0 ? <div className="note-empty"><h3>No notes yet</h3><p>Generate your first structured study note from this topic.</p><button className="button button-primary" type="button" onClick={() => void createAiNote()} disabled={generating}>{generating ? "Generating…" : "Generate your first note"}</button></div> : <div className="note-list">{notes.map((note) => <article className="note-card" key={note.id}>{editingNoteId === note.id && editor ? <form className="note-editor" onSubmit={(event) => void saveNote(event, note.id)}><div className="note-card-header"><div><span className={`note-source ${note.source === "AI" ? "note-source-ai" : ""}`}>{note.source === "AI" ? "AI generated" : "Manual note"}</span><h3>Edit note</h3></div></div><div className="field"><label htmlFor={`note-title-${note.id}`}>Title</label><input id={`note-title-${note.id}`} value={editor.title} maxLength={200} onChange={(event) => setEditor({ ...editor, title: event.target.value })} required /></div><div className="field"><label htmlFor={`note-summary-${note.id}`}>Summary</label><textarea id={`note-summary-${note.id}`} value={editor.summary} maxLength={5000} onChange={(event) => setEditor({ ...editor, summary: event.target.value })} required /></div><div className="note-editor-grid"><div className="field"><label htmlFor={`note-concepts-${note.id}`}>Key concepts <span className="input-help">one per line</span></label><textarea id={`note-concepts-${note.id}`} value={editor.keyConcepts} onChange={(event) => setEditor({ ...editor, keyConcepts: event.target.value })} required /></div><div className="field"><label htmlFor={`note-examples-${note.id}`}>Examples <span className="input-help">one per line</span></label><textarea id={`note-examples-${note.id}`} value={editor.examples} onChange={(event) => setEditor({ ...editor, examples: event.target.value })} required /></div></div><div className="field"><label htmlFor={`note-questions-${note.id}`}>Practice questions <span className="input-help">one per line</span></label><textarea id={`note-questions-${note.id}`} value={editor.practiceQuestions} onChange={(event) => setEditor({ ...editor, practiceQuestions: event.target.value })} required /></div><div className="field"><label htmlFor={`note-diagram-${note.id}`}>Diagram <span className="input-help">optional Mermaid text</span></label><textarea id={`note-diagram-${note.id}`} value={editor.diagram} onChange={(event) => setEditor({ ...editor, diagram: event.target.value })} /></div><div className="form-actions"><button className="button button-primary" type="submit" disabled={noteSaving}>{noteSaving ? "Saving…" : "Save note"}</button><button className="button button-secondary" type="button" onClick={cancelEditing}>Cancel</button></div></form> : <><div className="note-card-header"><div><span className={`note-source ${note.source === "AI" ? "note-source-ai" : ""}`}>{note.source === "AI" ? "AI generated" : "Manual note"}</span><h3>{note.title}</h3></div><div className="note-actions"><button className="button button-secondary button-small" type="button" onClick={() => beginEditing(note)}>Edit</button><button className="button button-danger button-small" type="button" onClick={() => void removeNote(note)} disabled={deletingNoteId === note.id}>{deletingNoteId === note.id ? "Deleting…" : "Delete"}</button></div></div><p className="note-summary">{note.summary}</p><div className="note-grid"><div><h4>Key concepts</h4><ul className="note-list-items">{note.keyConcepts.map((item, index) => <li key={`${note.id}-concept-${index}`}>{item}</li>)}</ul></div><div><h4>Examples</h4><ul className="note-list-items">{note.examples.map((item, index) => <li key={`${note.id}-example-${index}`}>{item}</li>)}</ul></div><div><h4>Practice questions</h4><ul className="note-list-items">{note.practiceQuestions.map((item, index) => <li key={`${note.id}-question-${index}`}>{item}</li>)}</ul></div></div>{note.diagram && <div className="note-diagram"><h4>Diagram</h4><pre>{note.diagram}</pre></div>}</>}</article>)}</div>}</section>}
    </div>
  </>}</main></div>;
}
