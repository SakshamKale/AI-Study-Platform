"use client";

import Link from "next/link";
import { FormEvent, useCallback, useEffect, useMemo, useState, useSyncExternalStore } from "react";
import { useRouter, useSearchParams } from "next/navigation";
import { ActionMenu } from "@/components/ActionMenu";
import { DashboardHeader } from "@/components/DashboardHeader";
import {
  createSyllabus,
  createTopic,
  deleteTopic,
  getTopics,
  renameSubject,
  suggestSyllabusTopics,
  SyllabusTopicSuggestion,
  Topic,
  updateTopic,
} from "@/lib/api";
import { clearSession, getToken } from "@/lib/session";

function isUnauthorized(message: string): boolean {
  const normalized = message.toLowerCase();
  return normalized.includes("unauthorized") || normalized.includes("401");
}

type ReviewSuggestion = SyllabusTopicSuggestion & { selected: boolean };
type PendingSyllabusRetry = { documentId: number; subjectName: string };

const PENDING_SYLLABUS_RETRIES_KEY = "focused-study.pending-syllabus-retries";
const pendingSyllabusRetryListeners = new Set<() => void>();

function parsePendingSyllabusRetries(raw: string | null): Record<string, PendingSyllabusRetry> {
  try {
    if (!raw) return {};
    const parsed: unknown = JSON.parse(raw);
    if (!parsed || typeof parsed !== "object" || Array.isArray(parsed)) return {};
    return Object.fromEntries(
      Object.entries(parsed).filter((entry): entry is [string, PendingSyllabusRetry] => {
        const value = entry[1] as Partial<PendingSyllabusRetry> | null;
        return Boolean(
          value &&
          typeof value.documentId === "number" &&
          Number.isSafeInteger(value.documentId) &&
          value.documentId > 0 &&
          typeof value.subjectName === "string" &&
          value.subjectName === entry[0]
        );
      })
    );
  } catch {
    return {};
  }
}

function subscribePendingSyllabusRetries(listener: () => void) {
  pendingSyllabusRetryListeners.add(listener);
  return () => {
    pendingSyllabusRetryListeners.delete(listener);
  };
}

function notifyPendingSyllabusRetryListeners() {
  pendingSyllabusRetryListeners.forEach((listener) => listener());
}

function getPendingSyllabusRetriesSnapshot() {
  return sessionStorage.getItem(PENDING_SYLLABUS_RETRIES_KEY);
}

function savePendingSyllabusRetry(retry: PendingSyllabusRetry) {
  const pending = parsePendingSyllabusRetries(getPendingSyllabusRetriesSnapshot());
  pending[retry.subjectName] = retry;
  sessionStorage.setItem(PENDING_SYLLABUS_RETRIES_KEY, JSON.stringify(pending));
  notifyPendingSyllabusRetryListeners();
}

function removePendingSyllabusRetry(subject: string) {
  const pending = parsePendingSyllabusRetries(getPendingSyllabusRetriesSnapshot());
  delete pending[subject];
  if (Object.keys(pending).length === 0) {
    sessionStorage.removeItem(PENDING_SYLLABUS_RETRIES_KEY);
  } else {
    sessionStorage.setItem(PENDING_SYLLABUS_RETRIES_KEY, JSON.stringify(pending));
  }
  notifyPendingSyllabusRetryListeners();
}

export function SubjectDetailClient() {
  const router = useRouter();
  const searchParams = useSearchParams();
  const subjectName = searchParams.get("name") ?? "";

  const [allTopics, setAllTopics] = useState<Topic[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");

  const [topicName, setTopicName] = useState("");
  const [important, setImportant] = useState(false);
  const [adding, setAdding] = useState(false);

  const [syllabusFile, setSyllabusFile] = useState<File | null>(null);
  const [syllabusUploading, setSyllabusUploading] = useState(false);
  const [syllabusError, setSyllabusError] = useState("");
  const [syllabusNotice, setSyllabusNotice] = useState("");
  const [reviewSuggestions, setReviewSuggestions] = useState<ReviewSuggestion[]>([]);
  const [savingSuggestions, setSavingSuggestions] = useState(false);
  const [syllabusRetrying, setSyllabusRetrying] = useState(false);

  const pendingSyllabusRetriesJson = useSyncExternalStore(
    subscribePendingSyllabusRetries,
    getPendingSyllabusRetriesSnapshot,
    () => null
  );
  const pendingSyllabusRetry = useMemo(
    () => parsePendingSyllabusRetries(pendingSyllabusRetriesJson)[subjectName] ?? null,
    [pendingSyllabusRetriesJson, subjectName]
  );

  const [renaming, setRenaming] = useState(false);
  const [renameValue, setRenameValue] = useState("");
  const [renameSaving, setRenameSaving] = useState(false);

  const [editingTopicId, setEditingTopicId] = useState<number | null>(null);
  const [editTopicName, setEditTopicName] = useState("");
  const [editImportant, setEditImportant] = useState(false);
  const [editSaving, setEditSaving] = useState(false);

  const handleFailure = useCallback((caught: unknown, fallback: string, onMessage?: (message: string) => void) => {
    const message = caught instanceof Error ? caught.message : fallback;
    if (isUnauthorized(message)) {
      clearSession();
      router.replace("/login");
      return;
    }
    if (onMessage) {
      onMessage(message);
      return;
    }
    setError(message);
  }, [router]);

  useEffect(() => {
    async function load() {
      if (!subjectName) {
        router.replace("/topics");
        return;
      }

      const token = getToken();
      if (!token) {
        router.replace("/login");
        return;
      }

      try {
        setError("");
        setLoading(true);
        setAllTopics(await getTopics(token));
      } catch (caught) {
        handleFailure(caught, "Unable to load topics for this subject.");
      } finally {
        setLoading(false);
      }
    }

    void load();
  }, [subjectName, router, handleFailure]);

  const subjectTopics = useMemo(
    () => allTopics.filter((item) => item.subject === subjectName),
    [allTopics, subjectName]
  );

  const isDraft = !loading && subjectTopics.length === 0;

  async function addTopic(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!subjectName) return;

    const trimmed = topicName.trim();
    if (!trimmed) {
      setError("Please enter a topic name.");
      return;
    }

    const token = getToken();
    if (!token) {
      router.replace("/login");
      return;
    }

    try {
      setError("");
      setNotice("");
      setAdding(true);
      const created = await createTopic(token, {
        subject: subjectName,
        topic: trimmed,
        important,
      });
      setAllTopics((current) => [created, ...current]);
      setTopicName("");
      setImportant(false);
      setNotice(`Topic “${created.topic}” added under ${subjectName}.`);
    } catch (caught) {
      handleFailure(caught, "Unable to add this topic.");
    } finally {
      setAdding(false);
    }
  }

  async function uploadSyllabus(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!syllabusFile) {
      setSyllabusError("Choose a PDF syllabus first.");
      return;
    }
    if (syllabusFile.size > 10 * 1024 * 1024) {
      setSyllabusError("The syllabus PDF must be 10 MB or smaller.");
      return;
    }

    const token = getToken();
    if (!token) {
      router.replace("/login");
      return;
    }

    try {
      setError("");
      setNotice("");
      setSyllabusError("");
      setSyllabusNotice("");
      setReviewSuggestions([]);
      setSyllabusUploading(true);
      const document = await createSyllabus(token, syllabusFile);
      const retry = { documentId: document.id, subjectName };
      savePendingSyllabusRetry(retry);
      const result = await suggestSyllabusTopics(token, document.id, subjectName);
      setReviewSuggestions(
        result.suggestions.map((suggestion) => ({ ...suggestion, selected: true }))
      );
      removePendingSyllabusRetry(subjectName);
      setSyllabusNotice(`Gemini found ${result.suggestions.length} suggestions. Review them before saving.`);
      setSyllabusFile(null);
    } catch (caught) {
      handleFailure(caught, "Unable to analyze this syllabus.", setSyllabusError);
    } finally {
      setSyllabusUploading(false);
    }
  }

  async function retrySyllabusSuggestions() {
    if (!pendingSyllabusRetry || syllabusRetrying) return;
    const token = getToken();
    if (!token) {
      router.replace("/login");
      return;
    }

    try {
      setSyllabusError("");
      setSyllabusNotice("");
      setSyllabusRetrying(true);
      const result = await suggestSyllabusTopics(
        token,
        pendingSyllabusRetry.documentId,
        pendingSyllabusRetry.subjectName
      );
      setReviewSuggestions(
        result.suggestions.map((suggestion) => ({ ...suggestion, selected: true }))
      );
      removePendingSyllabusRetry(pendingSyllabusRetry.subjectName);
      setSyllabusNotice(`Gemini found ${result.suggestions.length} suggestions. Review them before saving.`);
    } catch (caught) {
      handleFailure(caught, "Unable to analyze this syllabus.", setSyllabusError);
    } finally {
      setSyllabusRetrying(false);
    }
  }

  function dismissSyllabusRetry() {
    if (!pendingSyllabusRetry) return;
    removePendingSyllabusRetry(pendingSyllabusRetry.subjectName);
    setSyllabusNotice("Retry details cleared. The saved syllabus text remains in your account.");
  }

  function updateSuggestion(index: number, topic: string) {
    setReviewSuggestions((current) =>
      current.map((suggestion, currentIndex) =>
        currentIndex === index ? { ...suggestion, topic } : suggestion
      )
    );
  }

  function toggleSuggestion(index: number) {
    setReviewSuggestions((current) =>
      current.map((suggestion, currentIndex) =>
        currentIndex === index
          ? { ...suggestion, selected: !suggestion.selected }
          : suggestion
      )
    );
  }

  async function saveApprovedSuggestions() {
    const approved = reviewSuggestions
      .filter((suggestion) => suggestion.selected)
      .map((suggestion) => ({ ...suggestion, topic: suggestion.topic.trim() }))
      .filter((suggestion) => suggestion.topic.length > 0);
    if (approved.length === 0) {
      setSyllabusError("Select at least one topic with a name.");
      return;
    }

    const token = getToken();
    if (!token) {
      router.replace("/login");
      return;
    }

    const knownTopics = new Set(subjectTopics.map((item) => item.topic.trim().toLowerCase()));
    const createdTopics: Topic[] = [];

    try {
      setError("");
      setNotice("");
      setSyllabusError("");
      setSyllabusNotice("");
      setSavingSuggestions(true);
      for (const suggestion of approved) {
        const key = suggestion.topic.toLowerCase();
        if (knownTopics.has(key)) continue;
        const created = await createTopic(token, {
          subject: subjectName,
          topic: suggestion.topic,
        });
        knownTopics.add(key);
        createdTopics.push(created);
        setAllTopics((current) => [created, ...current]);
      }

      setReviewSuggestions([]);
      setSyllabusNotice(
        createdTopics.length === 0
          ? "All selected topics already exist; nothing new was added."
          : createdTopics.length === 1
            ? "1 topic was added to this subject."
            : `${createdTopics.length} topics were added to this subject.`
      );
    } catch (caught) {
      handleFailure(caught, "Some approved topics could not be saved.", setSyllabusError);
    } finally {
      setSavingSuggestions(false);
    }
  }

  function startRenaming() {
    setError("");
    setNotice("");
    setRenaming(true);
    setRenameValue(subjectName);
  }

  function cancelRenaming() {
    setRenaming(false);
    setRenameValue("");
  }

  async function submitRename(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const trimmed = renameValue.trim();
    if (!trimmed) {
      setError("Subject name cannot be empty.");
      return;
    }

    if (trimmed === subjectName) {
      cancelRenaming();
      return;
    }

    if (subjectTopics.length === 0) {
      const targetExists = allTopics.some((item) => item.subject === trimmed);
      if (targetExists) {
        setError(`A subject named “${trimmed}” already exists.`);
        return;
      }
      setError("");
      setRenaming(false);
      router.replace(`/subjects?name=${encodeURIComponent(trimmed)}`);
      return;
    }

    const token = getToken();
    if (!token) {
      router.replace("/login");
      return;
    }

    try {
      setError("");
      setNotice("");
      setRenameSaving(true);
      const updated = await renameSubject(token, {
        currentSubject: subjectName,
        newSubject: trimmed,
      });
      const updatedById = new Map(updated.map((item) => [item.id, item]));
      setAllTopics((current) =>
        current.map((item) => updatedById.get(item.id) ?? item)
      );
      setRenaming(false);
      setNotice(`Subject renamed to “${trimmed}”.`);
      router.replace(`/subjects?name=${encodeURIComponent(trimmed)}`);
    } catch (caught) {
      handleFailure(caught, "Unable to rename this subject.");
    } finally {
      setRenameSaving(false);
    }
  }

  function startEditingTopic(item: Topic) {
    setError("");
    setNotice("");
    setEditingTopicId(item.id);
    setEditTopicName(item.topic);
    setEditImportant(item.important);
  }

  function cancelEditingTopic() {
    setEditingTopicId(null);
    setEditTopicName("");
    setEditImportant(false);
  }

  async function submitTopicEdit(event: FormEvent<HTMLFormElement>, item: Topic) {
    event.preventDefault();
    const trimmed = editTopicName.trim();
    if (!trimmed) {
      setError("Topic name cannot be empty.");
      return;
    }

    const token = getToken();
    if (!token) {
      router.replace("/login");
      return;
    }

    try {
      setError("");
      setNotice("");
      setEditSaving(true);
      const updated = await updateTopic(token, item.id, {
        subject: subjectName,
        topic: trimmed,
        important: editImportant,
      });
      setAllTopics((current) =>
        current.map((topic) => (topic.id === updated.id ? updated : topic))
      );
      cancelEditingTopic();
      setNotice("Topic updated.");
    } catch (caught) {
      handleFailure(caught, "Unable to update this topic.");
    } finally {
      setEditSaving(false);
    }
  }

  async function removeTopic(item: Topic) {
    if (!window.confirm(`Delete “${item.topic}”? This also deletes its notes.`)) return;

    const token = getToken();
    if (!token) {
      router.replace("/login");
      return;
    }

    try {
      setError("");
      setNotice("");
      await deleteTopic(token, item.id);
      setAllTopics((current) => current.filter((topic) => topic.id !== item.id));
      if (editingTopicId === item.id) cancelEditingTopic();
      setNotice(`Topic “${item.topic}” deleted.`);
    } catch (caught) {
      handleFailure(caught, "Unable to delete this topic.");
    }
  }

  if (!subjectName) {
    return null;
  }

  return (
    <div className="app-shell">
      <DashboardHeader />
      <main className="page">
        <Link className="back-link" href="/topics">← Back to Subjects</Link>

        <section className="subject-header">
          <div className="subject-header-row">
            <div>
              <p className="eyebrow">Subject</p>
              <h1>{subjectName}</h1>
              <p className="subject-subtitle">
                {loading
                  ? "Loading topics…"
                  : isDraft
                    ? "Draft subject — add its first topic to save it."
                    : `${subjectTopics.length} ${subjectTopics.length === 1 ? "topic" : "topics"}`}
              </p>
            </div>
            <ActionMenu
              label={`Actions for subject ${subjectName}`}
              items={[
                {
                  id: "rename-subject",
                  label: "Rename subject",
                  onSelect: startRenaming,
                },
              ]}
            />
          </div>

          {renaming && (
            <form className="rename-form" onSubmit={(event) => void submitRename(event)}>
              <div className="field">
                <label htmlFor="rename-subject-input">New subject name</label>
                <input
                  id="rename-subject-input"
                  value={renameValue}
                  onChange={(event) => setRenameValue(event.target.value)}
                  required
                />
              </div>
              <div className="form-actions">
                <button className="button button-primary button-small" type="submit" disabled={renameSaving}>
                  {renameSaving ? "Renaming…" : "Save subject name"}
                </button>
                <button className="button button-secondary button-small" type="button" onClick={cancelRenaming}>
                  Cancel
                </button>
              </div>
            </form>
          )}
        </section>

        {error && <div className="alert" role="alert">{error}</div>}
        {notice && <div className="alert success" role="status">{notice}</div>}

        <div className="topic-workspace">
          <section>
            <h2 className="section-title">Topics in {subjectName}</h2>
            {loading ? (
              <p className="loading">Loading topics…</p>
            ) : subjectTopics.length === 0 ? (
              <div className="empty">
                <div className="empty-icon">▤</div>
                <h2>No topics under {subjectName} yet</h2>
                <p>
                  Because subjects are grouped from your topics, {subjectName} stays temporary until
                  you add your first topic on the right.
                </p>
              </div>
            ) : (
              <div className="topic-list">
                {subjectTopics.map((item) => (
                  <article className="topic-card" key={item.id}>
                    {editingTopicId === item.id ? (
                      <form
                        className="inline-topic-edit"
                        onSubmit={(event) => void submitTopicEdit(event, item)}
                      >
                        <div className="field">
                          <label htmlFor={`edit-topic-${item.id}`}>Topic name</label>
                          <input
                            id={`edit-topic-${item.id}`}
                            value={editTopicName}
                            onChange={(event) => setEditTopicName(event.target.value)}
                            required
                          />
                        </div>
                        <label className="checkbox-field">
                          <input
                            type="checkbox"
                            checked={editImportant}
                            onChange={(event) => setEditImportant(event.target.checked)}
                          />
                          Mark as important
                        </label>
                        <div className="form-actions">
                          <button
                            className="button button-primary button-small"
                            type="submit"
                            disabled={editSaving}
                          >
                            {editSaving ? "Saving…" : "Save"}
                          </button>
                          <button
                            className="button button-secondary button-small"
                            type="button"
                            onClick={cancelEditingTopic}
                          >
                            Cancel
                          </button>
                        </div>
                      </form>
                    ) : (
                      <>
                        <div>
                          <h3 className="topic-name">
                            <Link href={`/topics/${item.id}`}>{item.topic}</Link>
                          </h3>
                          {item.important && (
                            <span className="topic-important" title="Important topic">
                              ★ Important
                            </span>
                          )}
                        </div>
                        <div className="topic-actions">
                          <Link className="button button-secondary button-small" href={`/topics/${item.id}`}>
                            Open notes
                          </Link>
                          <ActionMenu
                            label={`Actions for topic ${item.topic}`}
                            items={[
                              {
                                id: "edit-topic",
                                label: "Edit topic",
                                onSelect: () => startEditingTopic(item),
                              },
                              {
                                id: "delete-topic",
                                label: "Delete topic",
                                danger: true,
                                onSelect: () => void removeTopic(item),
                              },
                            ]}
                          />
                        </div>
                      </>
                    )}
                  </article>
                ))}
              </div>
            )}
          </section>

          <aside className="panel">
            <h2>Add a topic</h2>
            <p>
              Adding to <strong>{subjectName}</strong>. Just enter the topic name below.
            </p>
            <form className="form" onSubmit={(event) => void addTopic(event)}>
              <div className="field">
                <label htmlFor="topic-name">Topic</label>
                <input
                  id="topic-name"
                  value={topicName}
                  onChange={(event) => setTopicName(event.target.value)}
                  placeholder="For example, Collections"
                  required
                />
              </div>
              <label className="checkbox-field">
                <input
                  type="checkbox"
                  checked={important}
                  onChange={(event) => setImportant(event.target.checked)}
                />
                Mark as important
              </label>
              <div className="form-actions">
                <button className="button button-primary" type="submit" disabled={adding}>
                  {adding ? "Adding…" : "Add topic"}
                </button>
              </div>
            </form>

            <div className="syllabus-panel">
              <h2>Import a syllabus</h2>
              <p>
                Upload a PDF for <strong>{subjectName}</strong>. Gemini will suggest topics, but
                nothing is saved until you review and approve them.
              </p>
              {syllabusError && <div className="alert" role="alert">{syllabusError}</div>}
              {syllabusNotice && <div className="alert success" role="status">{syllabusNotice}</div>}
              {pendingSyllabusRetry ? (
                <>
                  <p>Your uploaded syllabus is saved. Retry topic suggestions without uploading it again.</p>
                  <div className="form-actions">
                    <button
                      className="button button-primary"
                      type="button"
                      onClick={() => void retrySyllabusSuggestions()}
                      disabled={syllabusRetrying}
                    >
                      {syllabusRetrying ? "Retrying…" : "Retry topic suggestions"}
                    </button>
                    <button
                      className="button button-secondary"
                      type="button"
                      onClick={dismissSyllabusRetry}
                      disabled={syllabusRetrying}
                    >
                      Clear retry
                    </button>
                  </div>
                </>
              ) : (
                <form className="form" onSubmit={(event) => void uploadSyllabus(event)}>
                  <div className="field">
                    <label htmlFor="syllabus-file">Syllabus PDF</label>
                    <input
                      id="syllabus-file"
                      type="file"
                      accept="application/pdf,.pdf"
                      onChange={(event) => setSyllabusFile(event.target.files?.[0] ?? null)}
                    />
                    <span className="input-help">Maximum size: 10 MB.</span>
                  </div>
                  <div className="form-actions">
                    <button className="button button-secondary" type="submit" disabled={syllabusUploading}>
                      {syllabusUploading ? "Analyzing…" : "Upload and suggest topics"}
                    </button>
                  </div>
                </form>
              )}

              {reviewSuggestions.length > 0 && (
                <div className="suggestion-review">
                  <h3>Review suggestions</h3>
                  <p className="input-help">Edit names or unselect topics you do not want to save.</p>
                  <div className="suggestion-list">
                    {reviewSuggestions.map((suggestion, index) => (
                      <div className="suggestion-item" key={`${suggestion.topic}-${index}`}>
                        <input
                          type="checkbox"
                          checked={suggestion.selected}
                          onChange={() => toggleSuggestion(index)}
                          aria-label={`Select ${suggestion.topic}`}
                        />
                        <div className="suggestion-content">
                          <input
                            value={suggestion.topic}
                            onChange={(event) => updateSuggestion(index, event.target.value)}
                            aria-label={`Edit ${suggestion.topic}`}
                          />
                          <span className="input-help">
                            Pages: {suggestion.pageNumbers.join(", ")}
                          </span>
                        </div>
                      </div>
                    ))}
                  </div>
                  <div className="form-actions">
                    <button
                      className="button button-primary"
                      type="button"
                      onClick={() => void saveApprovedSuggestions()}
                      disabled={savingSuggestions}
                    >
                      {savingSuggestions ? "Saving…" : "Save approved topics"}
                    </button>
                    <button
                      className="button button-secondary"
                      type="button"
                      onClick={() => setReviewSuggestions([])}
                      disabled={savingSuggestions}
                    >
                      Discard
                    </button>
                  </div>
                </div>
              )}
            </div>
          </aside>
        </div>
      </main>
    </div>
  );
}
