"use client";

import Link from "next/link";
import { FormEvent, useCallback, useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { DashboardHeader } from "@/components/DashboardHeader";
import {
  deleteStudyPlan,
  extractStudyPlanFromImage,
  extractStudyPlanFromText,
  generateStudyPlanDraft,
  generateStudyPlanDraftFromDetails,
  getStudyPlans,
  saveStudyPlan,
  StudyAvailabilityWindow,
  StudyPlan,
  StudyPlanSaveInput,
  StudyPlanExtract,
  StudyPlanSession,
  Weekday,
  PlannerExam,
  PlannerAvailability,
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
  const [timetableImage, setTimetableImage] = useState<File | null>(null);
  const [extracted, setExtracted] = useState<StudyPlanExtract | null>(null);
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

  async function extractPlanDetails(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const activeToken = getToken();
    if (!activeToken) return;
    setError("");
    setNotice("");
    setDraftSessions(null);
    setExtracted(null);
    if (!timetableText.trim() && !timetableImage) {
      setError("Type an exam timetable or upload one timetable image.");
      return;
    }
    setGenerating(true);
    try {
      const details = timetableImage
        ? await extractStudyPlanFromImage(activeToken, freeTimeText.trim(), timetableImage)
        : await extractStudyPlanFromText(activeToken, freeTimeText.trim(), timetableText.trim());
      setExtracted(details);
      setNotice("Review the extracted details, correct anything that is wrong, and then create the draft.");
    } catch (caught) {
      setError(messageFor(caught, "Could not extract planning details. Edit the input and try again."));
    } finally {
      setGenerating(false);
    }
  }

  function addExtractedExam() {
    setExtracted((current) => current ? {
      ...current,
      exams: [...current.exams, { subject: "", examDate: "", units: [] }],
    } : current);
  }

  function addExtractedWindow() {
    setExtracted((current) => current ? {
      ...current,
      weeklyAvailability: [...current.weeklyAvailability, { dayOfWeek: "MONDAY", startTime: "17:00:00", endTime: "18:00:00" }],
    } : current);
  }

  function withSeconds(time: string) {
    return time.length === 5 ? `${time}:00` : time;
  }

  function updateExtractedExam(index: number, field: keyof PlannerExam, value: string) {
    setExtracted((current) => current ? {
      ...current,
      exams: current.exams.map((exam, row) => row === index
        ? { ...exam, [field]: field === "units" ? value.split(",").map((unit) => unit.trim()).filter(Boolean) : value }
        : exam),
    } : current);
  }

  function updateExtractedWindow(index: number, field: keyof PlannerAvailability, value: string) {
    setExtracted((current) => current ? {
      ...current,
      weeklyAvailability: current.weeklyAvailability.map((window, row) =>
        row === index ? { ...window, [field]: value } : window),
    } : current);
  }

  async function makeDraftFromCorrectedDetails() {
    const activeToken = getToken();
    if (!activeToken || !extracted) return;
    setError("");
    setNotice("");
    setGenerating(true);
    try {
      const draft = await generateStudyPlanDraftFromDetails(activeToken, {
        exams: extracted.exams,
        weeklyAvailability: extracted.weeklyAvailability.map((window) => ({
          ...window,
          startTime: withSeconds(window.startTime),
          endTime: withSeconds(window.endTime),
        })),
      });
      setExamDate(draft.examDate);
      setDraftSessions(draft.sessions);
      if (draft.sessions.length === 0) setNotice("No sessions were suggested. Try adding more available study time.");
    } catch (caught) {
      setError(messageFor(caught, "Correct the extracted details and try again."));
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
        <Link className="back-link" href="/study">← Back to study workspace</Link>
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
            <p>Type when you can study, then type the exam timetable or upload one JPEG or PNG image. Review and correct the extracted details before the coach creates an unsaved draft.</p>
            <form className="form" onSubmit={extractPlanDetails}>
              <div className="field">
                <label htmlFor="free-time-text">Free time</label>
                <textarea id="free-time-text" maxLength={2000} value={freeTimeText} onChange={(event) => setFreeTimeText(event.target.value)} required />
              </div>
              <div className="field">
                <label htmlFor="timetable-text">Exam timetable</label>
                <textarea id="timetable-text" maxLength={4000} value={timetableText} onChange={(event) => setTimetableText(event.target.value)} />
              </div>
              <div className="field">
                <label htmlFor="timetable-image">Or upload one timetable image</label>
                <input id="timetable-image" type="file" accept="image/jpeg,image/png" onChange={(event) => setTimetableImage(event.target.files?.[0] ?? null)} />
              </div>
              <button className="button button-primary" type="submit" disabled={generating || loadingPlans}>
                {generating ? "Extracting details…" : "Extract planning details"}
              </button>
            </form>
            {extracted && (
              <div className="form">
                {extracted.issues.length > 0 && (
                  <div className="alert" role="status">
                    {extracted.issues.map((issue) => <p key={issue}>{issue}</p>)}
                  </div>
                )}
                {extracted.exams.map((exam, index) => (
                  <div className="field" key={`exam-${index}`}>
                    <label htmlFor={`exam-subject-${index}`}>Exam subject</label>
                    <input id={`exam-subject-${index}`} value={exam.subject} onChange={(event) => updateExtractedExam(index, "subject", event.target.value)} />
                    <label htmlFor={`exam-date-${index}`}>Exam date</label>
                    <input id={`exam-date-${index}`} type="date" value={exam.examDate ?? ""} onChange={(event) => updateExtractedExam(index, "examDate", event.target.value)} />
                    <label htmlFor={`exam-units-${index}`}>Units, separated by commas</label>
                    <input id={`exam-units-${index}`} value={exam.units.join(", ")} onChange={(event) => updateExtractedExam(index, "units", event.target.value)} />
                  </div>
                ))}
                {extracted.weeklyAvailability.map((window, index) => (
                  <div className="availability-row" key={`window-${index}`}>
                    <div className="field">
                      <label htmlFor={`extract-day-${index}`}>Day</label>
                      <select id={`extract-day-${index}`} value={window.dayOfWeek} onChange={(event) => updateExtractedWindow(index, "dayOfWeek", event.target.value)}>
                        {weekdays.map((day) => <option key={day.value} value={day.value}>{day.label}</option>)}
                      </select>
                    </div>
                    <div className="field">
                      <label htmlFor={`extract-start-${index}`}>From</label>
                      <input id={`extract-start-${index}`} type="time" value={window.startTime.slice(0, 5)} onChange={(event) => updateExtractedWindow(index, "startTime", event.target.value)} />
                    </div>
                    <div className="field">
                      <label htmlFor={`extract-end-${index}`}>To</label>
                      <input id={`extract-end-${index}`} type="time" value={window.endTime.slice(0, 5)} onChange={(event) => updateExtractedWindow(index, "endTime", event.target.value)} />
                    </div>
                  </div>
                ))}
                <div className="availability-heading">
                  <button className="text-button" type="button" onClick={addExtractedExam}>Add an exam</button>
                  <button className="text-button" type="button" onClick={addExtractedWindow}>Add a study window</button>
                </div>
                <button className="button button-primary" type="button" disabled={generating} onClick={() => void makeDraftFromCorrectedDetails()}>
                  {generating ? "Making your draft…" : "Create draft from corrected details"}
                </button>
              </div>
            )}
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
