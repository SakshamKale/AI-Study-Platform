"use client";

import Link from "next/link";
import { FormEvent, useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { DashboardHeader } from "@/components/DashboardHeader";
import { chatWithMoodleUnit, checkMoodleConnection, generateMoodleUnitNote, getMoodleCourses, getMoodleImportJob, MoodleConnectionCheck, MoodleCourse, MoodleImportJob, Note, startMoodleImport, SyllabusChatResponse } from "@/lib/api";
import { clearSession, getToken } from "@/lib/session";

function isUnauthorized(message: string): boolean {
  const normalized = message.toLowerCase();
  return normalized.includes("unauthorized") || normalized.includes("401");
}

export default function MoodleConnectionPage() {
  const router = useRouter();
  const [siteUrl, setSiteUrl] = useState("");
  const [moodleToken, setMoodleToken] = useState("");
  const [checking, setChecking] = useState(false);
  const [error, setError] = useState("");
  const [result, setResult] = useState<MoodleConnectionCheck | null>(null);
  const [courses, setCourses] = useState<MoodleCourse[]>([]);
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
      .then(setCourses)
      .catch(() => setCourses([]));
  }, [router]);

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
    setImporting(true);
    setError("");
    setSkipped([]);
    try {
      const started = await startMoodleImport(token, siteUrl.trim(), moodleToken.trim());
      setMoodleToken("");
      setJob(started);
      let current = started;
      while (current.status === "QUEUED" || current.status === "RUNNING") {
        await new Promise((resolve) => setTimeout(resolve, 1000));
        current = await getMoodleImportJob(token, started.id);
        setJob(current);
      }
      setSkipped(current.skipped);
      if (current.status === "COMPLETED") {
        setCourses(await getMoodleCourses(token));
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
            <button className="button button-secondary" type="button" disabled={checking || importing} onClick={() => void importCourses()}>
              {importing ? "Importing…" : "Import courses"}
            </button>
          </div>
        </form>

        {job && (
          <div className="alert" role="status">
            <p>{job.currentStep}</p>
            <p>{job.progressPercent}% · {job.completedCourses} of {job.totalCourses} courses</p>
          </div>
        )}
        {skipped.length > 0 && (
          <div className="alert" role="status">
            {skipped.map((item) => <p key={item}>{item}</p>)}
          </div>
        )}
        {courses.length > 0 && (
          <section aria-label="Imported Moodle courses">
            <h2>Imported courses</h2>
            <p>Each course is stored as a subject. Syllabus units become topics. Sections organize the course resources. Supported PDF and Office files are extracted.</p>
            {courses.map((course) => (
              <article key={course.id}>
                <h3>{course.subjectName}</h3>
                {(course.files ?? []).length > 0 && (
                  <div>
                    <p>Imported files</p>
                    <ul>
                      {course.files.map((file) => (
                        <li key={`${course.id}-${file.fileName}`}>{file.fileName} ({file.role.toLowerCase()})</li>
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
                                  {unitAnswers[topic.topicId].citations.map((citation) => (
                                    <li key={`${citation.fileName}-${citation.pageNumber}`}>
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
