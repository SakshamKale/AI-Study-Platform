"use client";

import { FormEvent, useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import {
  createQuiz,
  deleteQuiz,
  generateQuiz,
  getQuizAttempts,
  getQuizzes,
  Quiz,
  QuizAttempt,
  QuizAttemptSummary,
  QuizInput,
  QuizQuestionInput,
  submitQuizAttempt,
  updateQuiz,
} from "@/lib/api";
import { clearSession, getToken } from "@/lib/session";

type DraftQuestion = { prompt: string; options: string[]; correctOptionIndex: number | null; explanation: string };
type QuizView = "list" | "edit" | "take" | "result" | "history";

function newQuestion(): DraftQuestion {
  return { prompt: "", options: ["", "", "", ""], correctOptionIndex: null, explanation: "" };
}

function quizInput(title: string, questions: DraftQuestion[]): QuizInput {
  return {
    title: title.trim(),
    questions: questions.map((question): QuizQuestionInput => ({
      prompt: question.prompt.trim(),
      options: question.options.map((option) => option.trim()),
      correctOptionIndex: question.correctOptionIndex ?? -1,
      explanation: question.explanation.trim() || null,
    })),
  };
}

function isUnauthorized(message: string) {
  const normalized = message.toLowerCase();
  return normalized.includes("unauthorized") || normalized.includes("401");
}

export function QuizPanel({ topicId }: { topicId: number }) {
  const router = useRouter();
  const [quizzes, setQuizzes] = useState<Quiz[]>([]);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [view, setView] = useState<QuizView>("list");
  const [activeQuiz, setActiveQuiz] = useState<Quiz | null>(null);
  const [title, setTitle] = useState("");
  const [questions, setQuestions] = useState<DraftQuestion[]>(Array.from({ length: 5 }, newQuestion));
  const [editingId, setEditingId] = useState<number | null>(null);
  const [answers, setAnswers] = useState<Record<number, number>>({});
  const [attempt, setAttempt] = useState<QuizAttempt | null>(null);
  const [history, setHistory] = useState<QuizAttemptSummary[]>([]);

  function tokenOrRedirect() {
    const token = getToken();
    if (!token) router.replace("/login");
    return token;
  }

  useEffect(() => {
    const token = getToken();
    if (!token) { router.replace("/login"); return; }
    let active = true;
    getQuizzes(token, topicId).then((loaded) => {
      if (active) setQuizzes(loaded);
    }).catch((caught: unknown) => {
      if (!active) return;
      const message = caught instanceof Error ? caught.message : "Unable to load quizzes.";
      if (isUnauthorized(message)) { clearSession(); router.replace("/login"); }
      else setError(message);
    }).finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [topicId, router]);

  function beginCreate() {
    setEditingId(null);
    setTitle("");
    setQuestions(Array.from({ length: 5 }, newQuestion));
    setError("");
    setNotice("");
    setView("edit");
  }

  function beginEdit(quiz: Quiz) {
    setEditingId(quiz.id);
    setTitle(quiz.title);
    // The take API deliberately hides correct answers. Ask the owner to select
    // every answer again before saving an edit.
    setQuestions(quiz.questions.map((question) => ({
      prompt: question.prompt,
      options: [...question.options],
      correctOptionIndex: null,
      explanation: "",
    })));
    setError("");
    setNotice("Choose the correct answer again for every question before saving.");
    setView("edit");
  }

  async function saveQuiz(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const token = tokenOrRedirect();
    if (!token) return;
    if (questions.some((question) => question.correctOptionIndex === null)) {
      setError("Choose the correct answer for every question.");
      return;
    }
    setBusy(true);
    setError("");
    try {
      const input = quizInput(title, questions);
      const saved = editingId === null
        ? await createQuiz(token, topicId, input)
        : await updateQuiz(token, editingId, input);
      setQuizzes((current) => editingId === null ? [saved, ...current] : current.map((quiz) => quiz.id === saved.id ? saved : quiz));
      setActiveQuiz(saved);
      setNotice(editingId === null ? "Quiz created." : "Quiz updated.");
      setView("list");
    } catch (caught) {
      const message = caught instanceof Error ? caught.message : "Unable to save the quiz.";
      if (isUnauthorized(message)) { clearSession(); router.replace("/login"); }
      else setError(message);
    } finally {
      setBusy(false);
    }
  }

  async function createAiQuiz() {
    const token = tokenOrRedirect();
    if (!token) return;
    setBusy(true); setError(""); setNotice("");
    try {
      const created = await generateQuiz(token, topicId);
      setQuizzes((current) => [created, ...current]);
      setNotice("AI quiz generated and saved.");
    } catch (caught) {
      const message = caught instanceof Error ? caught.message : "Unable to generate a quiz.";
      if (isUnauthorized(message)) { clearSession(); router.replace("/login"); }
      else setError(message);
    } finally { setBusy(false); }
  }

  async function removeQuiz(quiz: Quiz) {
    if (!window.confirm(`Delete “${quiz.title}” and its attempt history?`)) return;
    const token = tokenOrRedirect();
    if (!token) return;
    setBusy(true); setError("");
    try {
      await deleteQuiz(token, quiz.id);
      setQuizzes((current) => current.filter((item) => item.id !== quiz.id));
      setNotice("Quiz and its attempt history deleted.");
    } catch (caught) {
      const message = caught instanceof Error ? caught.message : "Unable to delete the quiz.";
      if (isUnauthorized(message)) { clearSession(); router.replace("/login"); }
      else setError(message);
    } finally { setBusy(false); }
  }

  async function openQuiz(quiz: Quiz) {
    setActiveQuiz(quiz);
    setAnswers({}); setAttempt(null); setError(""); setNotice(""); setView("take");
  }

  async function submitAttempt(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!activeQuiz || Object.keys(answers).length !== activeQuiz.questions.length) {
      setError("Answer every question before submitting.");
      return;
    }
    const token = tokenOrRedirect();
    if (!token) return;
    setBusy(true); setError("");
    try {
      const submitted = await submitQuizAttempt(token, activeQuiz.id, {
        answers: activeQuiz.questions.map((question) => ({ questionId: question.id, selectedOptionIndex: answers[question.id] })),
      });
      setAttempt(submitted); setView("result");
      setQuizzes(await getQuizzes(token, topicId));
    } catch (caught) {
      const message = caught instanceof Error ? caught.message : "Unable to submit this attempt.";
      if (isUnauthorized(message)) { clearSession(); router.replace("/login"); }
      else setError(message);
    } finally { setBusy(false); }
  }

  async function openHistory(quiz: Quiz) {
    const token = tokenOrRedirect();
    if (!token) return;
    setBusy(true); setError(""); setActiveQuiz(quiz);
    try { setHistory(await getQuizAttempts(token, quiz.id)); setView("history"); }
    catch (caught) {
      const message = caught instanceof Error ? caught.message : "Unable to load attempt history.";
      if (isUnauthorized(message)) { clearSession(); router.replace("/login"); }
      else setError(message);
    } finally { setBusy(false); }
  }

  function updateQuestion(index: number, change: Partial<DraftQuestion>) {
    setQuestions((current) => current.map((question, itemIndex) => itemIndex === index ? { ...question, ...change } : question));
  }

  return <section className="study-panel" aria-labelledby="quizzes-heading">
    <div className="study-panel-toolbar"><div><p className="eyebrow">Check what you learned</p><h2 className="section-title" id="quizzes-heading">Quizzes</h2></div><span className="notes-count">{quizzes.length} {quizzes.length === 1 ? "quiz" : "quizzes"}</span></div>
    {error && <div className="alert" role="alert">{error}</div>}{notice && <div className="alert success" role="status">{notice}</div>}
    {view === "list" && <>
      <div className="form-actions study-actions"><button className="button button-primary" type="button" onClick={beginCreate} disabled={busy}>Create quiz</button><button className="button button-secondary" type="button" onClick={() => void createAiQuiz()} disabled={busy}>{busy ? "Working…" : "Generate with AI"}</button></div>
      {loading ? <p className="loading">Loading quizzes…</p> : quizzes.length === 0 ? <div className="note-empty"><h3>No quizzes yet</h3><p>Create a quiz yourself or ask AI to make one from this topic.</p></div> : <div className="learning-list">{quizzes.map((quiz) => <article className="learning-card" key={quiz.id}><div className="learning-card-heading"><div><span className={`note-source ${quiz.source === "AI" ? "note-source-ai" : ""}`}>{quiz.source === "AI" ? "AI generated" : "Manual quiz"}</span><h3>{quiz.title}</h3><p>{quiz.questions.length} questions · {quiz.attemptCount} {quiz.attemptCount === 1 ? "attempt" : "attempts"}{quiz.latestCorrectCount !== null && quiz.latestQuestionCount !== null ? ` · latest ${quiz.latestCorrectCount}/${quiz.latestQuestionCount}` : ""}</p></div></div><div className="note-actions"><button className="button button-primary button-small" type="button" onClick={() => void openQuiz(quiz)}>Take quiz</button><button className="button button-secondary button-small" type="button" onClick={() => void openHistory(quiz)}>History</button>{quiz.attemptCount === 0 && <button className="button button-secondary button-small" type="button" onClick={() => beginEdit(quiz)}>Edit</button>}<button className="button button-danger button-small" type="button" onClick={() => void removeQuiz(quiz)} disabled={busy}>Delete</button></div></article>)}</div>}
    </>}
    {view === "edit" && <form className="learning-form" onSubmit={(event) => void saveQuiz(event)}><div className="study-panel-toolbar"><h3>{editingId === null ? "Create a quiz" : "Edit quiz"}</h3><span className="input-help">5–10 questions · 4 options each</span></div><div className="field"><label htmlFor="quiz-title">Quiz title</label><input id="quiz-title" value={title} maxLength={200} onChange={(event) => setTitle(event.target.value)} required /></div>{questions.map((question, questionIndex) => <fieldset className="quiz-question-editor" key={questionIndex}><legend>Question {questionIndex + 1}</legend><div className="field"><label htmlFor={`quiz-prompt-${questionIndex}`}>Question</label><textarea id={`quiz-prompt-${questionIndex}`} value={question.prompt} maxLength={1000} onChange={(event) => updateQuestion(questionIndex, { prompt: event.target.value })} required /></div><div className="quiz-option-grid">{question.options.map((option, optionIndex) => <div className="field" key={optionIndex}><label htmlFor={`quiz-option-${questionIndex}-${optionIndex}`}>Option {optionIndex + 1}{optionIndex === question.correctOptionIndex ? " · correct" : ""}</label><input id={`quiz-option-${questionIndex}-${optionIndex}`} value={option} maxLength={500} onChange={(event) => updateQuestion(questionIndex, { options: question.options.map((value, index) => index === optionIndex ? event.target.value : value) })} required /></div>)}</div><fieldset className="correct-option-group"><legend>Which option is correct?</legend>{question.options.map((_, optionIndex) => <label className="checkbox-field" key={optionIndex}><input type="radio" name={`correct-${questionIndex}`} checked={question.correctOptionIndex === optionIndex} onChange={() => updateQuestion(questionIndex, { correctOptionIndex: optionIndex })} />Option {optionIndex + 1}</label>)}</fieldset><div className="field"><label htmlFor={`quiz-explanation-${questionIndex}`}>Explanation <span className="input-help">optional</span></label><textarea id={`quiz-explanation-${questionIndex}`} value={question.explanation} maxLength={1000} onChange={(event) => updateQuestion(questionIndex, { explanation: event.target.value })} /></div>{questions.length > 5 && <button className="button button-danger button-small" type="button" onClick={() => setQuestions((current) => current.filter((_, index) => index !== questionIndex))}>Remove question</button>}</fieldset>)}<div className="form-actions"><button className="button button-secondary" type="button" disabled={questions.length >= 10} onClick={() => setQuestions((current) => [...current, newQuestion()])}>Add question</button><button className="button button-primary" type="submit" disabled={busy}>{busy ? "Saving…" : "Save quiz"}</button><button className="button button-secondary" type="button" onClick={() => setView("list")}>Cancel</button></div></form>}
    {view === "take" && activeQuiz && <form className="learning-form" onSubmit={(event) => void submitAttempt(event)}><div className="study-panel-toolbar"><div><p className="eyebrow">Quiz</p><h3>{activeQuiz.title}</h3></div><button className="button button-secondary button-small" type="button" onClick={() => setView("list")}>Back to quizzes</button></div>{activeQuiz.questions.map((question) => <fieldset className="quiz-take-question" key={question.id}><legend>{question.position + 1}. {question.prompt}</legend>{question.options.map((option, optionIndex) => <label className="quiz-answer-option" key={optionIndex}><input type="radio" name={`answer-${question.id}`} checked={answers[question.id] === optionIndex} onChange={() => setAnswers((current) => ({ ...current, [question.id]: optionIndex }))} />{option}</label>)}</fieldset>)}<button className="button button-primary" type="submit" disabled={busy}>{busy ? "Scoring…" : "Submit answers"}</button></form>}
    {view === "result" && activeQuiz && attempt && <div className="learning-form"><div className="study-panel-toolbar"><div><p className="eyebrow">Your result</p><h3>{attempt.correctCount} / {attempt.questionCount} correct</h3></div><button className="button button-secondary button-small" type="button" onClick={() => setView("list")}>Back to quizzes</button></div>{activeQuiz.questions.map((question) => { const result = attempt.answers.find((answer) => answer.questionId === question.id); return <article className={`quiz-result-item${result?.correct ? " correct" : " incorrect"}`} key={question.id}><h4>{question.prompt}</h4><p>Your answer: {question.options[result?.selectedOptionIndex ?? -1] ?? "—"}</p><p>Correct answer: {question.options[result?.correctOptionIndex ?? -1] ?? "—"}</p>{result?.explanation && <p>{result.explanation}</p>}</article>; })}<div className="form-actions"><button className="button button-primary" type="button" onClick={() => void openQuiz(activeQuiz)}>Try again</button><button className="button button-secondary" type="button" onClick={() => void openHistory(activeQuiz)}>View history</button></div></div>}
    {view === "history" && activeQuiz && <div className="learning-form"><div className="study-panel-toolbar"><div><p className="eyebrow">Past results</p><h3>{activeQuiz.title}</h3></div><button className="button button-secondary button-small" type="button" onClick={() => setView("list")}>Back to quizzes</button></div>{history.length === 0 ? <p>No attempts yet.</p> : <ol className="history-list">{history.map((item) => <li key={item.id}><strong>{item.correctCount}/{item.questionCount}</strong><time dateTime={item.submittedAt}>{new Date(item.submittedAt).toLocaleString()}</time></li>)}</ol>}</div>}
  </section>;
}
