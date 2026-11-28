export type AuthResponse = { token: string; email: string; name: string };
export type UserResponse = { id: number; name: string; email: string };
export type Topic = { id: number; subject: string; topic: string };
export type TopicInput = { subject: string; topic: string };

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
export const deleteTopic = (token: string, id: number) => request<void>(`/topics/${id}`, { method: "DELETE", headers: authHeaders(token) });
