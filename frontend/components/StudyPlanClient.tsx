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
  StudyPlanDraft,
  Weekday,
} from "@/lib/api";
import { clearSession, getToken } from "@/lib/session";

const weekdays: Weekday[] = [
  "MONDAY",
  "TUESDAY",
  "WEDNESDAY",
  "THURSDAY",
  "FRIDAY",
  "SATURDAY",
  "SUNDAY",
];

function formatDate(date: string) {
  return new Date(`${date}T12:00:00`).toLocaleDateString(undefined, {
    weekday: "long", month: "short", day: "numeric", year: "numeric",
  });
}

function messageFor(error: unknown, fallback: string) {
  return error instanceof Error && error.message.trim() ? error.message : fallback;
}

function hoursToAvailability(hours: number): StudyAvailabilityWindow[] {
  const startHour = 9;
  const endHour = startHour + hours;
  const startTime = `${String(startHour).padStart(2, "0")}:00:00`;
  const endTime = `${String(endHour).padStart(2, "0")}:00:00`;
  return weekdays.map((dayOfWeek) => ({ dayOfWeek, startTime, endTime }));
}

function isTextTimetable(file: File) {
  return file.type === "text/plain" || file.name.toLowerCase().endsWith(".txt");
}

function planText(plan: StudyPlanDraft) {
  const lines = [`Exam date: ${formatDate(plan.examDate)}`];
  if (plan.sessions.length === 0) {
    lines.push("No study sessions were created.");
    return lines.join("\n");
  }
  plan.sessions.forEach((session, index) => {
    lines.push("");
    lines.push(`${index + 1}. ${formatDate(session.studyDate)}, ${session.startTime.slice(0, 5)}–${session.endTime.slice(0, 5)}`);
    lines.push(session.topicName);
    lines.push(session.goal);
  });
  return lines.join("\n");
}

export function StudyPlanClient() {
  const router = useRouter();
  const [plans, setPlans] = useState<StudyPlan[]>([]);
  const [hoursPerDay, setHoursPerDay] = useState("2");
  const [examDate, setExamDate] = useState("");
  const [timetableFile, setTimetableFile] = useState<File | null>(null);
  const [createdPlan, setCreatedPlan] = useState<StudyPlan | null>(null);
  const [loadingPlans, setLoadingPlans] = useState(true);
  const [creating, setCreating] = useState(false);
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

  async function createPlan(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const activeToken = getToken();
    if (!activeToken) return;
    setError("");
    setNotice("");
    setCreatedPlan(null);

    const hours = Number(hoursPerDay);
    if (!Number.isInteger(hours) || hours < 1 || hours > 8) {
      setError("Enter a whole number of hours per day from 1 to 8.");
      return;
    }
    if (!examDate) {
      setError("Enter the exam date.");
      return;
    }

    const weeklyAvailability = hoursToAvailability(hours);
    const freeTimeText = `I can study ${hours} hours every day.`;
    setCreating(true);
    try {
      let draft: StudyPlanDraft;
      if (timetableFile) {
        const extracted = isTextTimetable(timetableFile)
          ? await extractStudyPlanFromText(activeToken, freeTimeText, (await timetableFile.text()).trim().slice(0, 4000))
          : await extractStudyPlanFromImage(activeToken, freeTimeText, timetableFile);
        if (extracted.issues.length > 0) {
          throw new Error(extracted.issues[0]);
        }
        if (extracted.exams.length === 0) {
          throw new Error("The timetable file did not include an exam.");
        }
        draft = await generateStudyPlanDraftFromDetails(activeToken, {
          exams: extracted.exams.map((exam) => ({
            ...exam,
            examDate: exam.examDate || examDate,
          })),
          weeklyAvailability,
        });
      } else {
        draft = await generateStudyPlanDraft(activeToken, { examDate, weeklyAvailability });
      }

      if (draft.sessions.length === 0) {
        setNotice("No sessions were suggested. Try a later exam date or more hours per day.");
        return;
      }

      const saved = await saveStudyPlan(activeToken, {
        examDate: draft.examDate,
        sessions: draft.sessions,
      });
      setCreatedPlan(saved);
      setPlans((current) => [saved, ...current.filter((plan) => plan.id !== saved.id)]);
      setNotice("Your study plan is ready.");
    } catch (caught) {
      const message = messageFor(caught, "Could not create this plan. Please try again.");
      if (message.includes("401") || message.toLowerCase().includes("unauthorized")) {
        clearSession();
        router.replace("/login");
        return;
      }
      setError(message);
    } finally {
      setCreating(false);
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
      if (createdPlan?.id === plan.id) setCreatedPlan(null);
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
            <p>Enter how many hours you can study each day and the exam date. You can also upload a timetable image or file. The plan is created from those details.</p>
          </div>
        </section>

        {error && <div className="alert" role="alert">{error}</div>}
        {notice && <div className="alert success" role="status">{notice}</div>}

        <section className="panel study-plan-form-panel">
          <h2>Create a plan</h2>
          <p>The hours repeat each day until the exam. A timetable file is optional.</p>
          <form className="form" onSubmit={(event) => void createPlan(event)}>
            <div className="field">
              <label htmlFor="hours-per-day">Hours per day</label>
              <input
                id="hours-per-day"
                type="number"
                min={1}
                max={8}
                step={1}
                value={hoursPerDay}
                onChange={(event) => setHoursPerDay(event.target.value)}
                required
              />
            </div>
            <div className="field">
              <label htmlFor="exam-date">Exam date</label>
              <input
                id="exam-date"
                type="date"
                value={examDate}
                onChange={(event) => setExamDate(event.target.value)}
                required
              />
            </div>
            <div className="field">
              <label htmlFor="timetable-file">Timetable image or file</label>
              <input
                id="timetable-file"
                type="file"
                accept="image/jpeg,image/png,application/pdf,text/plain,.jpg,.jpeg,.png,.pdf,.txt"
                onChange={(event) => setTimetableFile(event.target.files?.[0] ?? null)}
              />
              <p className="input-help">Optional. JPEG, PNG, PDF, or a text file.</p>
            </div>
            <button className="button button-primary" type="submit" disabled={creating || loadingPlans}>
              {creating ? "Creating your plan…" : "Create plan"}
            </button>
          </form>
        </section>

        {createdPlan && (
          <section className="panel study-plan-result" aria-live="polite">
            <div className="study-plan-section-heading">
              <div>
                <p className="eyebrow">Your plan</p>
                <h2>Study plan</h2>
              </div>
            </div>
            <pre className="study-plan-text">{planText(createdPlan)}</pre>
          </section>
        )}

        <section className="saved-plans-section">
          <div className="study-plan-section-heading"><div><p className="eyebrow">Your plans</p><h2>Saved study plans</h2></div></div>
          {loadingPlans ? <p className="loading">Loading saved plans…</p> : plans.length === 0 ? (
            <div className="empty"><h2>No saved plans yet</h2><p>Create a plan to see it here.</p></div>
          ) : (
            <div className="saved-plan-list">
              {plans.map((plan) => (
                <article className="saved-plan-card" key={plan.id}>
                  <div className="saved-plan-heading">
                    <div><p className="topic-subject">Exam date</p><h3>{formatDate(plan.examDate)}</h3></div>
                    <button className="button button-danger button-small" type="button" onClick={() => void removePlan(plan)} disabled={deletingId === plan.id}>{deletingId === plan.id ? "Deleting…" : "Delete plan"}</button>
                  </div>
                  <pre className="study-plan-text">{planText(plan)}</pre>
                </article>
              ))}
            </div>
          )}
        </section>
      </main>
    </div>
  );
}
