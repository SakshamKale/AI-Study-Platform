"use client";

import Link from "next/link";
import { FormEvent, useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { DashboardHeader } from "@/components/DashboardHeader";
import { chatWithMoodleUnit, checkMoodleConnection, generateMoodleUnitNote, getMoodleCourses, getMoodleImportJob, getNotes, listAvailableMoodleCourses, MoodleAvailableCourse, MoodleConnectionCheck, MoodleCourse, MoodleImportJob, Note, startMoodleImport, SyllabusChatResponse } from "@/lib/api";
import { clearSession, getToken } from "@/lib/session";

function isUnauthorized(message: string): boolean {
  const normalized = message.toLowerCase();
  return normalized.includes("unauthorized") || normalized.includes("401");
}

function visibleSkipped(items: string[]): string[] {
  return items.filter((item) => !item.endsWith(" could not be imported."));
}

export default function MoodleConnectionPage() {
  const router = useRouter();
  const [siteUrl, setSiteUrl] = useState("");
  const [moodleToken, setMoodleToken] = useState("");
  const [checking, setChecking] = useState(false);
  const [error, setError] = useState("");
  const [result, setResult] = useState<MoodleConnectionCheck | null>(null);
  const [courses, setCourses] = useState<MoodleCourse[]>([]);
  const [availableCourses, setAvailableCourses] = useState<MoodleAvailableCourse[]>([]);
  const [selectedCourseIds, setSelectedCourseIds] = useState<number[]>([]);
  const [skipped, setSkipped] = useState<string[]>([]);
  const [importing, setImporting] = useState(false);
  const [job, setJob] = useState<MoodleImportJob | null>(null);
  const [unitNotes, setUnitNotes] = useState<Record<number, Note>>({});
  const [unitQuestions, setUnitQuestions] = useState<Record<number, string>>({});
  const [unitAnswers, setUnitAnswers] = useState<Record<number, SyllabusChatResponse>>({});
  const [busyTopicId, setBusyTopicId] = useState<number | null>(null);

  useEffect(() => {
    const token = getToken();
    if (!token) {
      router.replace("/login");
      return;
    }
    getMoodleCourses(token)
      .then((loaded) => {
        setCourses(loaded);
        void loadUnitNotes(token, loaded);
      })
      .catch(() => setCourses([]));
  }, [router]);

  async function loadUnitNotes(token: string, loaded: MoodleCourse[]) {
    const notes: Record<number, Note> = {};
    for (const course of loaded) {
      for (const topic of course.unitTopics ?? []) {
        try {
          const topicNotes = await getNotes(token, String(topic.topicId));
          if (topicNotes[0]) notes[topic.topicId] = topicNotes[0];
        } catch {
          // Keep the imported course visible even if one unit note cannot be loaded.
        }
      }
    }
    setUnitNotes(notes);
  }

  function toggleCourse(courseId: number) {
    setSelectedCourseIds((current) => current.includes(courseId)
      ? current.filter((id) => id !== courseId)
      : [...current, courseId]);
  }

  async function checkConnection(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const token = getToken();
    if (!token) {
      router.replace("/login");
      return;
    }

    setChecking(true);
    setError("");
    setResult(null);
    try {
      const response = await checkMoodleConnection(token, siteUrl.trim(), moodleToken.trim());
      setResult(response);
      if (response.ready) {
        const listed = await listAvailableMoodleCourses(token, siteUrl.trim(), moodleToken.trim());
        setAvailableCourses(listed);
        setSelectedCourseIds([]);
      } else {
        setAvailableCourses([]);
        setSelectedCourseIds([]);
      }
    } catch (caught) {
      const message = caught instanceof Error ? caught.message : "Unable to check this Moodle site.";
      if (isUnauthorized(message)) {
        clearSession();
        router.replace("/login");
        return;
      }
      setError(message);
    } finally {
      setChecking(false);
    }
  }

  async function importCourses() {
    const token = getToken();
    if (!token) {
      router.replace("/login");
      return;
    }
    if (selectedCourseIds.length === 0) {
      setError("Choose at least one Moodle course to import.");
      return;
    }
    setImporting(true);
    setError("");
    setSkipped([]);
    try {
      const started = await startMoodleImport(token, siteUrl.trim(), moodleToken.trim(), selectedCourseIds);
      setMoodleToken("");
      setJob(started);
      let current = started;
      while (current.status === "QUEUED" || current.status === "RUNNING") {
        await new Promise((resolve) => setTimeout(resolve, 1000));
        current = await getMoodleImportJob(token, started.id);
        setJob(current);
      }
      setSkipped(visibleSkipped(current.skipped));
      if (current.status === "COMPLETED") {
        const loaded = await getMoodleCourses(token);
        setCourses(loaded);
        await loadUnitNotes(token, loaded);
      } else {
        setError(current.errorMessage || "Moodle import did not finish.");
      }
    } catch (caught) {
      const message = caught instanceof Error ? caught.message : "Unable to import Moodle courses.";
      if (isUnauthorized(message)) {
        clearSession();
        router.replace("/login");
        return;
      }
      setError(message);
    } finally {
      setImporting(false);
    }
  }

  async function generateUnitNote(topicId: number) {
    const token = getToken();
    if (!token) {
      router.replace("/login");
      return;
    }
    setBusyTopicId(topicId);
    setError("");
    try {
      const note = await generateMoodleUnitNote(token, topicId);
      setUnitNotes((current) => ({ ...current, [topicId]: note }));
    } catch (caught) {
      const message = caught instanceof Error ? caught.message : "Unable to generate this unit note.";
      if (isUnauthorized(message)) {
        clearSession();
        router.replace("/login");
        return;
      }
      setError(message);
    } finally {
      setBusyTopicId(null);
    }
  }

  async function askUnitQuestion(event: FormEvent<HTMLFormElement>, topicId: number) {
    event.preventDefault();
    const token = getToken();
    if (!token) {
      router.replace("/login");
      return;
    }
    const question = (unitQuestions[topicId] ?? "").trim();
    if (!question) {
      return;
    }
    setBusyTopicId(topicId);
    setError("");
    try {
      const answer = await chatWithMoodleUnit(token, topicId, question);
      setUnitAnswers((current) => ({ ...current, [topicId]: answer }));
    } catch (caught) {
      const message = caught instanceof Error ? caught.message : "Unable to answer this unit question.";
      if (isUnauthorized(message)) {
        clearSession();
        router.replace("/login");
        return;
      }
      setError(message);
    } finally {
      setBusyTopicId(null);
    }
  }

  return (
    <div className="app-shell">
      <DashboardHeader />
      <main className="page">
        <Link className="back-link" href="/topics">← Back to subjects</Link>
        <section className="hero">
          <div>
            <p className="eyebrow">Read-only connection</p>
            <h1>Connect Moodle</h1>
            <p>
              Enter a public HTTPS Moodle address and a web-service token. The token is checked
              and then cleared. It is not saved.
            </p>
          </div>
        </section>

        {error && <div className="alert" role="alert">{error}</div>}
        {result && (
          <div className={result.ready ? "alert success" : "alert"} role="status">
            <strong>{result.siteName}</strong>
            <p>{result.message}</p>
          </div>
        )}

        <form className="form" onSubmit={(event) => void checkConnection(event)}>
          <div className="field">
            <label htmlFor="moodle-url">Moodle site URL</label>
            <input
              id="moodle-url"
              type="url"
              inputMode="url"
              placeholder="https://moodle.example.edu"
              value={siteUrl}
              onChange={(event) => setSiteUrl(event.target.value)}
              required
            />
          </div>
          <div className="field">
            <label htmlFor="moodle-token">Web-service token</label>
            <input
              id="moodle-token"
              type="password"
              autoComplete="off"
              value={moodleToken}
              onChange={(event) => setMoodleToken(event.target.value)}
              required
            />
          </div>
          <div className="form-actions">
            <button className="button button-primary" type="submit" disabled={checking || importing}>
              {checking ? "Checking…" : "Check connection"}
            </button>
            <button className="button button-secondary" type="button" disabled={checking || importing || selectedCourseIds.length === 0} onClick={() => void importCourses()}>
              {importing ? "Importing…" : "Import selected courses"}
            </button>
          </div>
        </form>
        {availableCourses.length > 0 && (
          <section aria-label="Choose Moodle courses">
            <h2>Choose courses to import</h2>
            <p>Only the selected courses are imported. After import, unit notes are generated automatically.</p>
            <ul>
              {availableCourses.map((course) => (
                <li key={course.moodleCourseId}>
                  <label>
                    <input
                      type="checkbox"
                      checked={selectedCourseIds.includes(course.moodleCourseId)}
                      onChange={() => toggleCourse(course.moodleCourseId)}
                    />
                    {" "}{course.fullName || course.shortName || `Moodle course ${course.moodleCourseId}`}
                  </label>
                </li>
              ))}
            </ul>
          </section>
        )}

        {job && (
          <div className="alert" role="status">
            <p>{job.currentStep}</p>
            <p>{job.progressPercent}% · {job.completedCourses} of {job.totalCourses} courses</p>
          </div>
        )}
        {skipped.length > 0 && (
          <div className="alert" role="status">
            {skipped.map((item, index) => <p key={`${item}-${index}`}>{item}</p>)}
          </div>
        )}
        {courses.length > 0 && (
          <section aria-label="Imported Moodle courses">
            <h2>Imported courses</h2>
            <p>Each course is stored as a subject. Syllabus units become topics even when the course has no teacher notes. Sections organize the course resources. Supported PDF and Office notes are extracted. Unit notes are generated after import only when teacher notes are present.</p>
            {courses.map((course) => (
              <article key={course.id}>
                <h3>{course.subjectName}</h3>
                {(course.files ?? []).length > 0 && (
                  <div>
                    <p>Imported files</p>
                    <ul>
                      {course.files.map((file, index) => (
                        <li key={file.id ?? `${course.id}-${file.fileName}-${index}`}>{file.fileName} ({file.role.toLowerCase()})</li>
                      ))}
                    </ul>
                  </div>
                )}
                {(course.unitTopics ?? []).length > 0 && (
                  <div>
                    <p>Unit topics</p>
                    <ul>
                      {course.unitTopics.map((topic) => (
                        <li key={`${course.id}-${topic.topicId}`}>
                          <p>{topic.name}</p>
                          <button
                            className="button button-secondary button-small"
                            type="button"
                            disabled={busyTopicId === topic.topicId}
                            onClick={() => void generateUnitNote(topic.topicId)}
                          >
                            {busyTopicId === topic.topicId ? "Working…" : "Generate note"}
                          </button>
                          {unitNotes[topic.topicId] && (
                            <div>
                              <strong>{unitNotes[topic.topicId].title}</strong>
                              <p>{unitNotes[topic.topicId].summary}</p>
                              <Link href={`/topics/${topic.topicId}`}>Open topic notes</Link>
                            </div>
                          )}
                          <form className="form" onSubmit={(event) => void askUnitQuestion(event, topic.topicId)}>
                            <div className="field">
                              <label htmlFor={`unit-question-${topic.topicId}`}>Ask about this unit</label>
                              <input
                                id={`unit-question-${topic.topicId}`}
                                value={unitQuestions[topic.topicId] ?? ""}
                                onChange={(event) => setUnitQuestions((current) => ({
                                  ...current,
                                  [topic.topicId]: event.target.value,
                                }))}
                                maxLength={2000}
                              />
                            </div>
                            <button className="button button-primary button-small" type="submit" disabled={busyTopicId === topic.topicId}>
                              Ask
                            </button>
                          </form>
                          {unitAnswers[topic.topicId] && (
                            <div>
                              <p>{unitAnswers[topic.topicId].answer}</p>
                              {unitAnswers[topic.topicId].citations.length > 0 && (
                                <ul>
                                  {unitAnswers[topic.topicId].citations.map((citation, citationIndex) => (
                                    <li key={`${citation.fileName}-${citation.pageNumber}-${citationIndex}`}>
                                      {citation.fileName}, page {citation.pageNumber}
                                    </li>
                                  ))}
                                </ul>
                              )}
                            </div>
                          )}
                        </li>
                      ))}
                    </ul>
                  </div>
                )}
                <ul>
                  {course.sections.map((section) => (
                    <li key={`${course.id}-${section.moodleSectionId}`}>
                      {section.name}
                      {section.modules.length > 0 && (
                        <ul>
                          {section.modules.map((module) => (
                            <li key={module.moodleModuleId}>{module.name}</li>
                          ))}
                        </ul>
                      )}
                    </li>
                  ))}
                </ul>
              </article>
            ))}
          </section>
        )}
      </main>
    </div>
  );
}
