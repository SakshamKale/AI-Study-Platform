"use client";

import Link from "next/link";
import { FormEvent, useCallback, useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { DashboardHeader } from "@/components/DashboardHeader";
import {
  deleteStudyPlan,
  generateStudyPlanDraft,
  generateStudyPlanDraftFromText,
  getStudyPlans,
  saveStudyPlan,
  StudyAvailabilityWindow,
  StudyPlan,
  StudyPlanSaveInput,
  StudyPlanSession,
  Weekday,
} from "@/lib/api";
import { clearSession, getToken } from "@/lib/session";

const weekdays: { value: Weekday; label: string }[] = [
  { value: "MONDAY", label: "Monday" },
  { value: "TUESDAY", label: "Tuesday" },
  { value: "WEDNESDAY", label: "Wednesday" },
  { value: "THURSDAY", label: "Thursday" },
  { value: "FRIDAY", label: "Friday" },
  { value: "SATURDAY", label: "Saturday" },
  { value: "SUNDAY", label: "Sunday" },
];

type AvailabilityForm = { dayOfWeek: Weekday | ""; startTime: string; endTime: string };

function formatDate(date: string) {
  return new Date(`${date}T12:00:00`).toLocaleDateString(undefined, {
    weekday: "long", month: "short", day: "numeric", year: "numeric",
  });
}

function messageFor(error: unknown, fallback: string) {
  return error instanceof Error && error.message.trim() ? error.message : fallback;
}

export function StudyPlanClient() {
  const router = useRouter();
  const [plans, setPlans] = useState<StudyPlan[]>([]);
  const [examDate, setExamDate] = useState("");
  const [freeTimeText, setFreeTimeText] = useState("");
  const [timetableText, setTimetableText] = useState("");
  const [availability, setAvailability] = useState<AvailabilityForm[]>([
    { dayOfWeek: "", startTime: "", endTime: "" },
  ]);
  const [draftSessions, setDraftSessions] = useState<StudyPlanSession[] | null>(null);
  const [loadingPlans, setLoadingPlans] = useState(true);
  const [generating, setGenerating] = useState(false);
  const [saving, setSaving] = useState(false);
  const [deletingId, setDeletingId] = useState<number | null>(null);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");

  const refreshPlans = useCallback(async (activeToken: string) => {
    setLoadingPlans(true);
    try {
      setPlans(await getStudyPlans(activeToken));
    } catch (caught) {
      const message = messageFor(caught, "Could not load saved study plans.");
      if (message.includes("401") || message.toLowerCase().includes("unauthorized")) {
        clearSession();
        router.replace("/login");
        return;
      }
      setError(message);
    } finally {
      setLoadingPlans(false);
    }
  }, [router]);

  useEffect(() => {
    const activeToken = getToken();
    if (!activeToken) {
      router.replace("/login");
      return;
    }
    void Promise.resolve().then(() => refreshPlans(activeToken));
  }, [refreshPlans, router]);

  function updateAvailability(index: number, field: keyof AvailabilityForm, value: string) {
    setAvailability((current) => current.map((window, row) =>
      row === index ? { ...window, [field]: value } : window));
  }

  function addAvailability() {
    setAvailability((current) => [...current, { dayOfWeek: "", startTime: "", endTime: "" }]);
  }

  function removeAvailability(index: number) {
    setAvailability((current) => current.filter((_, row) => row !== index));
  }

  function buildAvailability(): StudyAvailabilityWindow[] {
    return availability.map((window) => ({
      dayOfWeek: window.dayOfWeek as Weekday,
      startTime: window.startTime,
      endTime: window.endTime,
    }));
  }

  async function makeDraft(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const activeToken = getToken();
    if (!activeToken) return;
    setError("");
    setNotice("");
    setDraftSessions(null);
    if (availability.length === 0 || availability.some((window) => !window.dayOfWeek || !window.startTime || !window.endTime)) {
      setError("Add a day and a start and end time for each available study window.");
      return;
    }
    if (availability.some((window) => window.endTime <= window.startTime)) {
      setError("Each available study window must end after it starts.");
      return;
    }

    setGenerating(true);
    try {
      const draft = await generateStudyPlanDraft(activeToken, {
        examDate,
        weeklyAvailability: buildAvailability(),
      });
      setDraftSessions(draft.sessions);
      if (draft.sessions.length === 0) setNotice("No sessions were suggested. Try adding more available study time.");
    } catch (caught) {
      setError(messageFor(caught, "Could not draft a plan. Please try again."));
    } finally {
      setGenerating(false);
    }
  }

  async function makeDraftFromText(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const activeToken = getToken();
    if (!activeToken) return;
    setError("");
    setNotice("");
    setDraftSessions(null);
    setGenerating(true);
    try {
      const draft = await generateStudyPlanDraftFromText(activeToken, freeTimeText.trim(), timetableText.trim());
      setExamDate(draft.examDate);
      setDraftSessions(draft.sessions);
      if (draft.sessions.length === 0) setNotice("No sessions were suggested. Try adding more available study time.");
    } catch (caught) {
      setError(messageFor(caught, "Could not draft a plan from that text. Edit the text and try again."));
    } finally {
      setGenerating(false);
    }
  }

  function updateDraft(index: number, field: keyof StudyPlanSession, value: string) {
    setDraftSessions((current) => current?.map((session, row) =>
      row === index ? { ...session, [field]: value } : session) ?? null);
  }

  function removeDraftSession(index: number) {
    setDraftSessions((current) => current?.filter((_, row) => row !== index) ?? null);
  }

  async function saveDraft() {
    const activeToken = getToken();
    if (!activeToken || !draftSessions) return;
    setError("");
    setNotice("");
    setSaving(true);
    try {
      const saved = await saveStudyPlan(activeToken, { examDate, sessions: draftSessions } satisfies StudyPlanSaveInput);
      setPlans((current) => [saved, ...current]);
      setDraftSessions(null);
      setNotice("Your reviewed plan is saved.");
    } catch (caught) {
      setError(messageFor(caught, "Could not save this plan. Check the sessions and try again."));
    } finally {
      setSaving(false);
    }
  }

  async function removePlan(plan: StudyPlan) {
    const activeToken = getToken();
    if (!activeToken || !window.confirm("Delete this saved study plan?")) return;
    setError("");
    setDeletingId(plan.id);
    try {
      await deleteStudyPlan(activeToken, plan.id);
      setPlans((current) => current.filter((item) => item.id !== plan.id));
    } catch (caught) {
      setError(messageFor(caught, "Could not delete this plan."));
    } finally {
      setDeletingId(null);
    }
  }

  return (
    <div className="app-shell">
      <DashboardHeader />
      <main className="page study-plan-page">
        <Link className="back-link" href="/topics">← Back to subjects</Link>
        <section className="hero study-plan-hero">
          <div>
            <p className="eyebrow">Study coach</p>
            <h1>Plan for your exam</h1>
            <p>Tell us when you can study. The coach uses your saved topics, syllabus pages, and quiz results to suggest a schedule you can review before saving.</p>
          </div>
          <Link className="button button-secondary" href="/chat">Ask your PDFs</Link>
        </section>

        {error && <div className="alert" role="alert">{error}</div>}
        {notice && <div className="alert success" role="status">{notice}</div>}

        <div className="study-plan-layout">
          <section className="panel">
            <h2>Describe your plan in ordinary language</h2>
            <p>Type when you can study and your exam timetable. The coach extracts the details, checks them against your saved topics, and returns an unsaved draft. If a date or unit is wrong, edit the text and try again.</p>
            <form className="form" onSubmit={makeDraftFromText}>
              <div className="field">
                <label htmlFor="free-time-text">Free time</label>
                <textarea id="free-time-text" maxLength={2000} value={freeTimeText} onChange={(event) => setFreeTimeText(event.target.value)} required />
              </div>
              <div className="field">
                <label htmlFor="timetable-text">Exam timetable</label>
                <textarea id="timetable-text" maxLength={4000} value={timetableText} onChange={(event) => setTimetableText(event.target.value)} required />
              </div>
              <button className="button button-primary" type="submit" disabled={generating || loadingPlans}>
                {generating ? "Making your draft…" : "Create draft from typed plan"}
              </button>
            </form>
          </section>

          <section className="panel">
            <h2>1. Set your exam and available times</h2>
            <p>The times repeat each week until the exam date. Your schedule stays a draft until you choose to save it.</p>
            <form className="form" onSubmit={makeDraft}>
              <div className="field">
                <label htmlFor="exam-date">Exam date</label>
                <input id="exam-date" type="date" value={examDate} onChange={(event) => setExamDate(event.target.value)} required />
              </div>
              <div className="availability-heading">
                <h3>When can you study?</h3>
                <button className="text-button" type="button" onClick={addAvailability}>Add another time</button>
              </div>
              <div className="availability-list">
                {availability.map((window, index) => (
                  <div className="availability-row" key={index}>
                    <div className="field">
                      <label htmlFor={`study-day-${index}`}>Day</label>
                      <select id={`study-day-${index}`} value={window.dayOfWeek} onChange={(event) => updateAvailability(index, "dayOfWeek", event.target.value)} required>
                        <option value="">Choose a day</option>
                        {weekdays.map((day) => <option key={day.value} value={day.value}>{day.label}</option>)}
                      </select>
                    </div>
                    <div className="field">
                      <label htmlFor={`study-start-${index}`}>From</label>
                      <input id={`study-start-${index}`} type="time" value={window.startTime} onChange={(event) => updateAvailability(index, "startTime", event.target.value)} required />
                    </div>
                    <div className="field">
                      <label htmlFor={`study-end-${index}`}>To</label>
                      <input id={`study-end-${index}`} type="time" value={window.endTime} onChange={(event) => updateAvailability(index, "endTime", event.target.value)} required />
                    </div>
                    {availability.length > 1 && <button className="button button-secondary button-small availability-remove" type="button" aria-label={`Remove time ${index + 1}`} onClick={() => removeAvailability(index)}>Remove</button>}
                  </div>
                ))}
              </div>
              <button className="button button-primary" type="submit" disabled={generating || loadingPlans}>
                {generating ? "Making your draft…" : "Create study plan draft"}
              </button>
            </form>
          </section>

          <section className="study-plan-draft-section" aria-live="polite">
            {draftSessions && (
              <div className="panel">
                <div className="study-plan-section-heading">
                  <div><p className="eyebrow">Review before saving</p><h2>Your draft plan</h2></div>
                  <span className="subject-count">{draftSessions.length} sessions</span>
                </div>
                <p>Adjust dates, times, topics, or goals, and remove sessions you do not want. Saving is a separate step.</p>
                {draftSessions.length > 0 ? (
                  <div className="draft-session-list">
                    {draftSessions.map((session, index) => (
                      <article className="draft-session" key={`${session.studyDate}-${session.startTime}-${index}`}>
                        <div className="draft-session-time"><strong>Study session {index + 1}</strong><button className="text-button" type="button" onClick={() => removeDraftSession(index)}>Remove session</button></div>
                        <div className="draft-session-times">
                          <div className="field"><label htmlFor={`draft-date-${index}`}>Date</label><input id={`draft-date-${index}`} type="date" value={session.studyDate} onChange={(event) => updateDraft(index, "studyDate", event.target.value)} /></div>
                          <div className="field"><label htmlFor={`draft-start-${index}`}>From</label><input id={`draft-start-${index}`} type="time" value={session.startTime.slice(0, 5)} onChange={(event) => updateDraft(index, "startTime", event.target.value)} /></div>
                          <div className="field"><label htmlFor={`draft-end-${index}`}>To</label><input id={`draft-end-${index}`} type="time" value={session.endTime.slice(0, 5)} onChange={(event) => updateDraft(index, "endTime", event.target.value)} /></div>
                        </div>
                        <div className="field"><label htmlFor={`draft-topic-${index}`}>Topic</label><input id={`draft-topic-${index}`} maxLength={200} value={session.topicName} onChange={(event) => updateDraft(index, "topicName", event.target.value)} /></div>
                        <div className="field"><label htmlFor={`draft-goal-${index}`}>Study goal</label><textarea id={`draft-goal-${index}`} maxLength={500} value={session.goal} onChange={(event) => updateDraft(index, "goal", event.target.value)} /></div>
                      </article>
                    ))}
                    <button className="button button-primary" type="button" onClick={() => void saveDraft()} disabled={saving || draftSessions.length === 0}>
                      {saving ? "Saving…" : "Save reviewed plan"}
                    </button>
                  </div>
                ) : <p>No sessions to save yet.</p>}
              </div>
            )}
          </section>
        </div>

        <section className="saved-plans-section">
          <div className="study-plan-section-heading"><div><p className="eyebrow">Your plans</p><h2>Saved study plans</h2></div></div>
          {loadingPlans ? <p className="loading">Loading saved plans…</p> : plans.length === 0 ? (
            <div className="empty"><h2>No saved plans yet</h2><p>Create a draft, review it, and save it to see it here.</p></div>
          ) : (
            <div className="saved-plan-list">
              {plans.map((plan) => (
                <article className="saved-plan-card" key={plan.id}>
                  <div className="saved-plan-heading">
                    <div><p className="topic-subject">Exam date</p><h3>{formatDate(plan.examDate)}</h3></div>
                    <button className="button button-danger button-small" type="button" onClick={() => void removePlan(plan)} disabled={deletingId === plan.id}>{deletingId === plan.id ? "Deleting…" : "Delete plan"}</button>
                  </div>
                  <ol className="saved-plan-sessions">
                    {plan.sessions.map((session, index) => <li key={`${plan.id}-${index}`}><time>{formatDate(session.studyDate)}, {session.startTime.slice(0, 5)}–{session.endTime.slice(0, 5)}</time><strong>{session.topicName}</strong><span>{session.goal}</span></li>)}
                  </ol>
                </article>
              ))}
            </div>
          )}
        </section>
      </main>
    </div>
  );
}
