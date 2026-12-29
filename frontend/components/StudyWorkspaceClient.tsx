"use client";

import Link from "next/link";
import { FormEvent, KeyboardEvent, useEffect, useMemo, useRef, useState } from "react";
import { useRouter } from "next/navigation";
import { DashboardHeader } from "@/components/DashboardHeader";
import { FlashcardPanel } from "@/components/FlashcardPanel";
import { QuizPanel } from "@/components/QuizPanel";
import {
  chatWithMoodleUnit,
  deleteMoodleCourse,
  getMoodleCourses,
  getMoodleUnitWorkspace,
  MoodleCourse,
  MoodleUnitTopic,
  MoodleUnitWorkspace,
  SyllabusChatResponse,
  uploadMoodleUnitFile,
} from "@/lib/api";
import { clearSession, getToken } from "@/lib/session";

type ChatMessage = { question: string; response: SyllabusChatResponse };
type Overlay = "quiz" | "flashcards" | null;

function isUnauthorized(message: string): boolean {
  const normalized = message.toLowerCase();
  return normalized.includes("unauthorized") || normalized.includes("401");
}

export function StudyWorkspaceClient() {
  const router = useRouter();
  const [courses, setCourses] = useState<MoodleCourse[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [openCourseId, setOpenCourseId] = useState<number | null>(null);
  const [selectedUnit, setSelectedUnit] = useState<MoodleUnitTopic | null>(null);
  const [workspace, setWorkspace] = useState<MoodleUnitWorkspace | null>(null);
  const [question, setQuestion] = useState("");
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [asking, setAsking] = useState(false);
  const [uploading, setUploading] = useState(false);
  const [overlay, setOverlay] = useState<Overlay>(null);
  const [deletingCourseId, setDeletingCourseId] = useState<number | null>(null);
  const fileInputRef = useRef<HTMLInputElement>(null);
  const messagesRef = useRef<HTMLDivElement>(null);

  const selectedCourse = useMemo(
    () => courses.find((course) => (course.unitTopics ?? []).some((unit) => unit.topicId === selectedUnit?.topicId)) ?? null,
    [courses, selectedUnit],
  );

  useEffect(() => {
    const token = getToken();
    if (!token) {
      router.replace("/login");
      return;
    }
    getMoodleCourses(token)
      .then((loaded) => {
        setCourses(loaded);
        const firstCourse = loaded.find((course) => (course.unitTopics ?? []).length > 0) ?? loaded[0] ?? null;
        if (firstCourse) {
          setOpenCourseId(firstCourse.id);
          const firstUnit = firstCourse.unitTopics?.[0] ?? null;
          setSelectedUnit(firstUnit);
        }
      })
      .catch((caught) => {
        const message = caught instanceof Error ? caught.message : "Unable to load imported courses.";
        if (isUnauthorized(message)) {
          clearSession();
          router.replace("/login");
          return;
        }
        setError(message);
      })
      .finally(() => setLoading(false));
  }, [router]);

  useEffect(() => {
    const token = getToken();
    if (!token || !selectedUnit) {
      return;
    }
    let cancelled = false;
    getMoodleUnitWorkspace(token, selectedUnit.topicId)
      .then((loaded) => {
        if (!cancelled) setWorkspace(loaded);
      })
      .catch((caught) => {
        if (cancelled) return;
        const message = caught instanceof Error ? caught.message : "Unable to load this unit.";
        if (isUnauthorized(message)) {
          clearSession();
          router.replace("/login");
          return;
        }
        setError(message);
      });
    return () => {
      cancelled = true;
    };
  }, [router, selectedUnit]);

  useEffect(() => {
    const pane = messagesRef.current;
    if (!pane) return;
    pane.scrollTop = pane.scrollHeight;
  }, [messages, asking]);

  function selectUnit(unit: MoodleUnitTopic) {
    setSelectedUnit(unit);
    setWorkspace(null);
    setMessages([]);
    setQuestion("");
    setOverlay(null);
    setError("");
  }

  async function askQuestion(event?: FormEvent<HTMLFormElement>) {
    event?.preventDefault();
    const token = getToken();
    const trimmed = question.trim();
    if (!token || !selectedUnit || !trimmed || asking) return;
    setAsking(true);
    setError("");
    try {
      const response = await chatWithMoodleUnit(token, selectedUnit.topicId, trimmed);
      setMessages((current) => [...current, { question: trimmed, response }]);
      setQuestion("");
    } catch (caught) {
      const message = caught instanceof Error ? caught.message : "Unable to ask about this unit.";
      if (isUnauthorized(message)) {
        clearSession();
        router.replace("/login");
        return;
      }
      setError(message);
    } finally {
      setAsking(false);
    }
  }

  async function uploadPdf(file: File | undefined) {
    const token = getToken();
    if (!token || !selectedUnit || !file) return;
    setUploading(true);
    setError("");
    try {
      await uploadMoodleUnitFile(token, selectedUnit.topicId, file);
      setWorkspace(await getMoodleUnitWorkspace(token, selectedUnit.topicId));
    } catch (caught) {
      const message = caught instanceof Error ? caught.message : "Unable to upload this PDF.";
      if (isUnauthorized(message)) {
        clearSession();
        router.replace("/login");
        return;
      }
      setError(message);
    } finally {
      setUploading(false);
    }
  }

  function handleComposerKey(event: KeyboardEvent<HTMLTextAreaElement>) {
    if (event.key === "Enter" && !event.shiftKey) {
      event.preventDefault();
      void askQuestion();
    }
  }

  function deleteChat() {
    if (!window.confirm("Delete this chat? This cannot be undone.")) return;
    setMessages([]);
    setQuestion("");
    setError("");
  }

  async function deleteSubject(course: MoodleCourse) {
    const token = getToken();
    if (!token) return;
    if (!window.confirm(`Delete “${course.subjectName}”? This also deletes its units, notes, quizzes, flashcards, and imported files.`)) {
      return;
    }
    setDeletingCourseId(course.id);
    setError("");
    try {
      await deleteMoodleCourse(token, course.id);
      const loaded = await getMoodleCourses(token);
      setCourses(loaded);
      const remainingSelected = loaded.some((item) =>
        (item.unitTopics ?? []).some((unit) => unit.topicId === selectedUnit?.topicId),
      );
      if (!remainingSelected) {
        const firstCourse = loaded.find((item) => (item.unitTopics ?? []).length > 0) ?? loaded[0] ?? null;
        setOpenCourseId(firstCourse?.id ?? null);
        setSelectedUnit(firstCourse?.unitTopics?.[0] ?? null);
        setWorkspace(null);
        setMessages([]);
        setQuestion("");
        setOverlay(null);
      }
    } catch (caught) {
      const message = caught instanceof Error ? caught.message : "Unable to delete this subject.";
      if (isUnauthorized(message)) {
        clearSession();
        router.replace("/login");
        return;
      }
      setError(message);
    } finally {
      setDeletingCourseId(null);
    }
  }

  return (
    <div className="app-shell study-workspace-shell">
      <DashboardHeader />
      <div className={`study-workspace${overlay ? " is-blurred" : ""}`}>
        <aside className="study-left" aria-label="Imported courses">
          <div className="study-left-heading">
            <p className="eyebrow">Courses</p>
            <h1>Study workspace</h1>
            <Link className="back-link" href="/moodle">Import from Moodle</Link>
          </div>
          {loading ? <p className="loading">Loading courses…</p> : courses.length === 0 ? (
            <div className="empty">
              <h2>No imported courses yet</h2>
              <p>Import a Moodle course to start studying its units.</p>
              <Link className="button button-primary" href="/moodle">Open Moodle import</Link>
            </div>
          ) : courses.map((course) => (
            <details
              key={course.id}
              className="course-dropdown"
              open={openCourseId === course.id}
              onToggle={(event) => {
                if (event.currentTarget.open) setOpenCourseId(course.id);
              }}
            >
              <summary>{course.subjectName}</summary>
              <button
                className="course-delete"
                type="button"
                disabled={deletingCourseId === course.id}
                onClick={(event) => {
                  event.preventDefault();
                  event.stopPropagation();
                  void deleteSubject(course);
                }}
              >
                {deletingCourseId === course.id ? "Deleting…" : "Delete subject"}
              </button>
              <ul>
                {(course.unitTopics ?? []).map((unit) => (
                  <li key={unit.topicId}>
                    <button
                      className={`unit-button${selectedUnit?.topicId === unit.topicId ? " active" : ""}`}
                      type="button"
                      onClick={() => selectUnit(unit)}
                    >
                      {unit.name}
                    </button>
                  </li>
                ))}
              </ul>
            </details>
          ))}
        </aside>

        <section className="study-center" aria-label="Unit chat">
          {error && <div className="alert" role="alert">{error}</div>}
          {selectedUnit ? (
            <>
              <div className="study-center-heading">
                <div>
                  <p className="eyebrow">{selectedCourse?.subjectName ?? workspace?.subject}</p>
                  <h2>{selectedUnit.name}</h2>
                  <p>Ask about this unit. Syllabus and notes are context; answers are generated.</p>
                </div>
                <button className="button button-secondary button-small" type="button" onClick={deleteChat}>
                  Delete chat
                </button>
              </div>
              <div className="pdf-chat-messages" ref={messagesRef}>
                {messages.length === 0 ? (
                  <p className="loading">Ask a question about this unit.</p>
                ) : messages.map((message, index) => (
                  <div className="pdf-chat-turn" key={`${message.question}-${index}`}>
                    <div className="pdf-chat-question"><strong>You</strong><p>{message.question}</p></div>
                    <div className="pdf-chat-answer">
                      <strong>Study chat</strong>
                      <p>{message.response.answer}</p>
                      {message.response.citations.length > 0 && (
                        <div className="pdf-chat-citations">
                          <span>Sources</span>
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
                  </div>
                ))}
              </div>
              <form className="study-composer" onSubmit={(event) => void askQuestion(event)}>
                {(workspace?.files ?? []).length > 0 && (
                  <ul className="study-composer-files">
                    {workspace?.files.map((file) => (
                      <li key={file.id ?? file.fileName}>{file.fileName}</li>
                    ))}
                  </ul>
                )}
                <div className="study-composer-box">
                  <input
                    ref={fileInputRef}
                    id="unit-pdf"
                    className="sr-only"
                    type="file"
                    accept="application/pdf"
                    disabled={uploading}
                    onChange={(event) => {
                      const file = event.target.files?.[0];
                      event.target.value = "";
                      void uploadPdf(file);
                    }}
                  />
                  <button
                    className="study-composer-plus"
                    type="button"
                    aria-label={`Upload a PDF for ${selectedUnit.name}`}
                    disabled={uploading}
                    onClick={() => fileInputRef.current?.click()}
                  >
                    {uploading ? "…" : "+"}
                  </button>
                  <label className="sr-only" htmlFor="unit-chat-question">Question</label>
                  <textarea
                    id="unit-chat-question"
                    value={question}
                    maxLength={2000}
                    rows={1}
                    onChange={(event) => setQuestion(event.target.value)}
                    onKeyDown={handleComposerKey}
                    placeholder="Ask about this unit"
                  />
                  <button
                    className="study-composer-send"
                    type="submit"
                    aria-label={asking ? "Sending" : "Send"}
                    disabled={asking || !question.trim()}
                  >
                    <span aria-hidden="true">↑</span>
                  </button>
                </div>
              </form>
            </>
          ) : (
            <p className="loading">Select a unit to start chatting.</p>
          )}
        </section>

        <aside className="study-right" aria-label="Study context">
          <p className="eyebrow">Study context</p>
          <h2>{selectedUnit?.name ?? "Select a unit"}</h2>
          <div className="study-tools">
            <p className="study-tools-label">Study tools</p>
            <ul className="study-tools-list">
              <li><Link href="/study-plan">Create plan</Link></li>
              <li>
                <button type="button" disabled={!selectedUnit} onClick={() => setOverlay("quiz")}>
                  Quiz
                </button>
              </li>
              <li>
                <button type="button" disabled={!selectedUnit} onClick={() => setOverlay("flashcards")}>
                  Flashcards
                </button>
              </li>
            </ul>
          </div>
          <p className="eyebrow">This unit</p>
          {(workspace?.listedTopics ?? []).length === 0 ? (
            <p className="loading">No headings were listed under this unit.</p>
          ) : (
            <ul className="unit-heading-list">
              {workspace?.listedTopics.map((heading) => <li key={heading}>{heading}</li>)}
            </ul>
          )}
        </aside>
      </div>

      {overlay && selectedUnit && (
        <div className="study-overlay" role="dialog" aria-modal="true" aria-label={overlay === "quiz" ? "Quiz" : "Flashcards"}>
          <div className="study-overlay-panel">
            <div className="study-overlay-toolbar">
              <h2>{overlay === "quiz" ? "Quiz" : "Flashcards"}</h2>
              <button className="button button-secondary button-small" type="button" onClick={() => setOverlay(null)}>Close</button>
            </div>
            {overlay === "quiz" ? <QuizPanel topicId={selectedUnit.topicId} /> : <FlashcardPanel topicId={selectedUnit.topicId} />}
          </div>
        </div>
      )}
    </div>
  );
}
