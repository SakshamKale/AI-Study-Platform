"use client";

import Link from "next/link";
import { FormEvent, useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { DashboardHeader } from "@/components/DashboardHeader";
import { checkMoodleConnection, getMoodleCourses, getMoodleImportJob, listAvailableMoodleCourses, MoodleAvailableCourse, MoodleConnectionCheck, MoodleCourse, MoodleImportJob, startMoodleImport } from "@/lib/api";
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
        router.replace("/study");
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

  return (
    <div className="app-shell">
      <DashboardHeader />
      <main className="page">
        <section className="hero">
          <div>
            <p className="eyebrow">Read-only connection</p>
            <h1>Connect Moodle</h1>
            <p>
              Enter a public HTTPS Moodle address and a web-service token. The token is checked
              and then cleared. It is not saved.
            </p>
          </div>
          {courses.length > 0 && (
            <Link className="button button-secondary" href="/study">Open study workspace</Link>
          )}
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
            <p>Only the selected courses are imported. After import, the study workspace opens.</p>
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
      </main>
    </div>
  );
}
