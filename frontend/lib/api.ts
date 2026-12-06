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

async function request<T>(path: string, options: RequestInit = {}): Promise<T> {
  const response = await fetch(`/backend-api${path}`, {
    ...options,
    headers: { "Content-Type": "application/json", ...options.headers },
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
