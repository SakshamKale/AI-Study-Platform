export type AuthResponse = { token: string; email: string; name: string };
export type UserResponse = { id: number; name: string; email: string };
export type Topic = { id: number; subject: string; topic: string; important: boolean };
export type TopicInput = { subject: string; topic: string; important?: boolean };
export type RenameSubjectInput = { currentSubject: string; newSubject: string };
export type NoteSource = "MANUAL" | "AI";
export type Note = {
  id: number;
  topicId: number;
  title: string;
  summary: string;
  keyConcepts: string[];
  examples: string[];
  practiceQuestions: string[];
  diagram: string | null;
  source: NoteSource;
  createdAt: string;
  updatedAt: string;
};
export type NoteInput = {
  title: string;
  summary: string;
  keyConcepts: string[];
  examples: string[];
  practiceQuestions: string[];
  diagram?: string | null;
};
export type SyllabusPage = { pageNumber: number; text: string };
export type SyllabusDocument = {
  id: number;
  fileName: string;
  contentType: string;
  sizeBytes: number;
  pageCount: number;
  characterCount: number;
  createdAt: string;
  updatedAt: string;
  pages: SyllabusPage[];
};
export type SyllabusTopicSuggestion = { topic: string; pageNumbers: number[] };
export type SyllabusTopicSuggestionResponse = {
  documentId: number;
  subject: string;
  suggestions: SyllabusTopicSuggestion[];
};
export type SyllabusCitation = { fileName: string; pageNumber: number };
export type SyllabusChatResponse = { answer: string; citations: SyllabusCitation[] };
export type QuizSource = "MANUAL" | "AI";
export type QuizQuestion = { id: number; position: number; prompt: string; options: string[] };
export type Quiz = {
  id: number;
  topicId: number;
  title: string;
  source: QuizSource;
  sourceNoteId: number | null;
  questions: QuizQuestion[];
  attemptCount: number;
  latestCorrectCount: number | null;
  latestQuestionCount: number | null;
  latestSubmittedAt: string | null;
};
export type QuizQuestionInput = {
  prompt: string;
  options: string[];
  correctOptionIndex: number;
  explanation?: string | null;
};
export type QuizInput = { title: string; questions: QuizQuestionInput[] };
export type QuizAttemptInput = {
  answers: { questionId: number; selectedOptionIndex: number }[];
};
export type QuizAttemptResult = {
  questionId: number;
  selectedOptionIndex: number;
  correctOptionIndex: number;
  correct: boolean;
  explanation: string | null;
};
export type QuizAttempt = {
  id: number;
  quizId: number;
  correctCount: number;
  questionCount: number;
  submittedAt: string;
  answers: QuizAttemptResult[];
};
export type QuizAttemptSummary = {
  id: number;
  correctCount: number;
  questionCount: number;
  submittedAt: string;
};
export type Flashcard = {
  id: number;
  topicId: number;
  front: string;
  back: string;
  createdAt: string;
  updatedAt: string;
};
export type FlashcardInput = { front: string; back: string };
export type FlashcardRating = "AGAIN" | "HARD" | "GOOD" | "EASY";
export type FlashcardReview = {
  id: number;
  flashcardId: number;
  rating: FlashcardRating;
  reviewedAt: string;
};
export type Weekday = "MONDAY" | "TUESDAY" | "WEDNESDAY" | "THURSDAY" | "FRIDAY" | "SATURDAY" | "SUNDAY";
export type StudyAvailabilityWindow = { dayOfWeek: Weekday; startTime: string; endTime: string };
export type StudyPlanSession = {
  studyDate: string;
  startTime: string;
  endTime: string;
  topicName: string;
  goal: string;
};
export type StudyPlanDraftInput = { examDate: string; weeklyAvailability: StudyAvailabilityWindow[] };
export type PlannerExam = { subject: string; examDate: string; units: string[] };
export type PlannerAvailability = { dayOfWeek: Weekday; startTime: string; endTime: string };
export type StudyPlanExtract = { exams: PlannerExam[]; weeklyAvailability: PlannerAvailability[]; issues: string[] };
export type StudyPlanDraft = { examDate: string; sessions: StudyPlanSession[] };
export type StudyPlan = StudyPlanDraft & { id: number; createdAt: string };
export type StudyPlanSaveInput = { examDate: string; sessions: StudyPlanSession[] };
export type MoodleConnectionCheck = {
  siteUrl: string;
  siteName: string;
  ready: boolean;
  downloadFiles: boolean;
  missingFunctions: string[];
  message: string;
};
export type MoodleModule = {
  moodleModuleId: number;
  name: string;
  moduleType: string;
  description: string;
  resourceUrl: string;
};
export type MoodleSection = {
  moodleSectionId: number;
  position: number;
  name: string;
  summary: string;
  modules: MoodleModule[];
};
export type MoodleUnitTopic = { topicId: number; name: string };
export type MoodleCourse = {
  id: number;
  siteHost: string;
  moodleCourseId: number;
  subjectName: string;
  shortName: string;
  summary: string;
  sections: MoodleSection[];
  unitTopics: MoodleUnitTopic[];
  files: { id: number | null; fileName: string; role: string; pageCount: number; characterCount: number }[];
};
export type MoodleAvailableCourse = { moodleCourseId: number; fullName: string; shortName: string };
export type MoodleCourseImport = { courses: MoodleCourse[]; skipped: string[] };
export type MoodleImportedFile = { id: number | null; fileName: string; role: string; pageCount: number; characterCount: number };
export type MoodleUnitWorkspace = {
  topicId: number;
  subject: string;
  unitName: string;
  listedTopics: string[];
  files: MoodleImportedFile[];
};
export type MoodleImportJob = {
  id: number;
  status: string;
  progressPercent: number;
  completedCourses: number;
  totalCourses: number;
  currentStep: string;
  importedCount: number;
  skipped: string[];
  errorMessage: string | null;
};

async function request<T>(path: string, options: RequestInit = {}): Promise<T> {
  const headers = new Headers(options.headers);
  if (!(options.body instanceof FormData)) {
    headers.set("Content-Type", "application/json");
  }

  const response = await fetch(`/backend-api${path}`, {
    ...options,
    headers,
  });
  const responseText = await response.text();
  if (!response.ok) throw new Error(responseText || "Something went wrong. Please try again.");
  if (response.status === 204 || responseText.trim() === "") return undefined as T;
  return JSON.parse(responseText) as T;
}

export const registerUser = (input: { name: string; email: string; password: string }) => request<UserResponse>("/auth/register", { method: "POST", body: JSON.stringify(input) });
export const loginUser = (input: { email: string; password: string }) => request<AuthResponse>("/auth/login", { method: "POST", body: JSON.stringify(input) });
const authHeaders = (token: string) => ({ Authorization: `Bearer ${token}` });
export const getTopics = (token: string) => request<Topic[]>("/topics", { headers: authHeaders(token) });
export const getTopic = (token: string, id: string) => request<Topic>(`/topics/${id}`, { headers: authHeaders(token) });
export const createTopic = (token: string, input: TopicInput) => request<Topic>("/topics", { method: "POST", headers: authHeaders(token), body: JSON.stringify(input) });
export const updateTopic = (token: string, id: number, input: TopicInput) => request<Topic>(`/topics/${id}`, { method: "PUT", headers: authHeaders(token), body: JSON.stringify(input) });
export const renameSubject = (token: string, input: RenameSubjectInput) => request<Topic[]>("/topics/subjects/rename", { method: "PUT", headers: authHeaders(token), body: JSON.stringify(input) });
export const deleteTopic = (token: string, id: number) => request<void>(`/topics/${id}`, { method: "DELETE", headers: authHeaders(token) });
export const getNotes = (token: string, topicId: string) => request<Note[]>(`/topics/${topicId}/notes`, { headers: authHeaders(token) });
export const generateNote = (token: string, topicId: number) => request<Note>(`/topics/${topicId}/notes/generate`, { method: "POST", headers: authHeaders(token) });
export const updateNote = (token: string, noteId: number, input: NoteInput) => request<Note>(`/notes/${noteId}`, { method: "PUT", headers: authHeaders(token), body: JSON.stringify(input) });
export const deleteNote = (token: string, noteId: number) => request<void>(`/notes/${noteId}`, { method: "DELETE", headers: authHeaders(token) });
export const getQuizzes = (token: string, topicId: number) => request<Quiz[]>(`/topics/${topicId}/quizzes`, { headers: authHeaders(token) });
export const createQuiz = (token: string, topicId: number, input: QuizInput) => request<Quiz>(`/topics/${topicId}/quizzes`, { method: "POST", headers: authHeaders(token), body: JSON.stringify(input) });
export const generateQuiz = (token: string, topicId: number) => request<Quiz>(`/topics/${topicId}/quizzes/generate`, { method: "POST", headers: authHeaders(token) });
export const getQuiz = (token: string, quizId: number) => request<Quiz>(`/quizzes/${quizId}`, { headers: authHeaders(token) });
export const updateQuiz = (token: string, quizId: number, input: QuizInput) => request<Quiz>(`/quizzes/${quizId}`, { method: "PUT", headers: authHeaders(token), body: JSON.stringify(input) });
export const deleteQuiz = (token: string, quizId: number) => request<void>(`/quizzes/${quizId}`, { method: "DELETE", headers: authHeaders(token) });
export const submitQuizAttempt = (token: string, quizId: number, input: QuizAttemptInput) => request<QuizAttempt>(`/quizzes/${quizId}/attempts`, { method: "POST", headers: authHeaders(token), body: JSON.stringify(input) });
export const getQuizAttempts = (token: string, quizId: number) => request<QuizAttemptSummary[]>(`/quizzes/${quizId}/attempts`, { headers: authHeaders(token) });
export const getFlashcards = (token: string, topicId: number) => request<Flashcard[]>(`/topics/${topicId}/flashcards`, { headers: authHeaders(token) });
export const createFlashcard = (token: string, topicId: number, input: FlashcardInput) => request<Flashcard>(`/topics/${topicId}/flashcards`, { method: "POST", headers: authHeaders(token), body: JSON.stringify(input) });
export const generateFlashcards = (token: string, topicId: number) => request<Flashcard[]>(`/topics/${topicId}/flashcards/generate`, { method: "POST", headers: authHeaders(token) });
export const updateFlashcard = (token: string, flashcardId: number, input: FlashcardInput) => request<Flashcard>(`/flashcards/${flashcardId}`, { method: "PUT", headers: authHeaders(token), body: JSON.stringify(input) });
export const deleteFlashcard = (token: string, flashcardId: number) => request<void>(`/flashcards/${flashcardId}`, { method: "DELETE", headers: authHeaders(token) });
export const reviewFlashcard = (token: string, flashcardId: number, rating: FlashcardRating) => request<FlashcardReview>(`/flashcards/${flashcardId}/reviews`, { method: "POST", headers: authHeaders(token), body: JSON.stringify({ rating }) });
export const getFlashcardReviews = (token: string, flashcardId: number) => request<FlashcardReview[]>(`/flashcards/${flashcardId}/reviews`, { headers: authHeaders(token) });
export const generateStudyPlanDraft = (token: string, input: StudyPlanDraftInput) =>
  request<StudyPlanDraft>("/study-plans/draft", { method: "POST", headers: authHeaders(token), body: JSON.stringify(input) });
export const generateStudyPlanDraftFromText = (token: string, freeTimeText: string, timetableText: string) =>
  request<StudyPlanDraft>("/study-plans/from-text", {
    method: "POST",
    headers: authHeaders(token),
    body: JSON.stringify({ freeTimeText, timetableText }),
  });
export const extractStudyPlanFromText = (token: string, freeTimeText: string, timetableText: string) =>
  request<StudyPlanExtract>("/study-plans/extract-text", {
    method: "POST",
    headers: authHeaders(token),
    body: JSON.stringify({ freeTimeText, timetableText }),
  });
export const extractStudyPlanFromImage = (token: string, freeTimeText: string, file: File) => {
  const body = new FormData();
  body.append("freeTimeText", freeTimeText);
  body.append("file", file);
  return request<StudyPlanExtract>("/study-plans/extract-image", {
    method: "POST",
    headers: authHeaders(token),
    body,
  });
};
export const generateStudyPlanDraftFromDetails = (token: string, input: { exams: PlannerExam[]; weeklyAvailability: PlannerAvailability[] }) =>
  request<StudyPlanDraft>("/study-plans/from-details", {
    method: "POST",
    headers: authHeaders(token),
    body: JSON.stringify(input),
  });
export const saveStudyPlan = (token: string, input: StudyPlanSaveInput) =>
  request<StudyPlan>("/study-plans", { method: "POST", headers: authHeaders(token), body: JSON.stringify(input) });
export const getStudyPlans = (token: string) => request<StudyPlan[]>("/study-plans", { headers: authHeaders(token) });
export const getStudyPlan = (token: string, id: number) => request<StudyPlan>(`/study-plans/${id}`, { headers: authHeaders(token) });
export const deleteStudyPlan = (token: string, id: number) => request<void>(`/study-plans/${id}`, { method: "DELETE", headers: authHeaders(token) });
export const createSyllabus = (token: string, file: File) => {
  const body = new FormData();
  body.append("file", file);
  return request<SyllabusDocument>("/syllabi", {
    method: "POST",
    headers: authHeaders(token),
    body,
  });
};
export const suggestSyllabusTopics = (token: string, documentId: number, subject: string) =>
  request<SyllabusTopicSuggestionResponse>(`/syllabi/${documentId}/suggest-topics`, {
    method: "POST",
    headers: authHeaders(token),
    body: JSON.stringify({ subject }),
  });
export const importMoodleCourses = (token: string, siteUrl: string, moodleToken: string, courseIds: number[]) =>
  request<MoodleCourseImport>("/moodle/courses/import", {
    method: "POST",
    headers: authHeaders(token),
    body: JSON.stringify({ siteUrl, token: moodleToken, courseIds }),
  });
export const listAvailableMoodleCourses = (token: string, siteUrl: string, moodleToken: string) =>
  request<MoodleAvailableCourse[]>("/moodle/courses/available", {
    method: "POST",
    headers: authHeaders(token),
    body: JSON.stringify({ siteUrl, token: moodleToken }),
  });
export const startMoodleImport = (token: string, siteUrl: string, moodleToken: string, courseIds: number[]) =>
  request<MoodleImportJob>("/moodle/imports", {
    method: "POST",
    headers: authHeaders(token),
    body: JSON.stringify({ siteUrl, token: moodleToken, courseIds }),
  });
export const getMoodleImportJob = (token: string, jobId: number) =>
  request<MoodleImportJob>(`/moodle/imports/${jobId}`, { headers: authHeaders(token) });
export const getMoodleCourses = (token: string) =>
  request<MoodleCourse[]>("/moodle/courses", { headers: authHeaders(token) });
export const deleteMoodleCourse = (token: string, courseId: number) =>
  request<void>(`/moodle/courses/${courseId}`, { method: "DELETE", headers: authHeaders(token) });
export const generateMoodleUnitNote = (token: string, topicId: number) =>
  request<Note>(`/moodle/units/${topicId}/notes`, { method: "POST", headers: authHeaders(token) });
export const chatWithMoodleUnit = (token: string, topicId: number, question: string) =>
  request<SyllabusChatResponse>(`/moodle/units/${topicId}/chat`, {
    method: "POST",
    headers: authHeaders(token),
    body: JSON.stringify({ question }),
  });
export const getMoodleUnitWorkspace = (token: string, topicId: number) =>
  request<MoodleUnitWorkspace>(`/moodle/units/${topicId}`, { headers: authHeaders(token) });
export const uploadMoodleUnitFile = (token: string, topicId: number, file: File) => {
  const body = new FormData();
  body.append("file", file);
  return request<MoodleImportedFile>(`/moodle/units/${topicId}/files`, {
    method: "POST",
    headers: authHeaders(token),
    body,
  });
};
export const checkMoodleConnection = (token: string, siteUrl: string, moodleToken: string) =>
  request<MoodleConnectionCheck>("/moodle/connection-check", {
    method: "POST",
    headers: authHeaders(token),
    body: JSON.stringify({ siteUrl, token: moodleToken }),
  });
export const chatWithSavedPdfs = (token: string, question: string) =>
  request<SyllabusChatResponse>("/syllabi/chat", {
    method: "POST",
    headers: authHeaders(token),
    body: JSON.stringify({ question }),
  });
