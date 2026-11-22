const TOKEN_KEY = "ai-study-token";
const NAME_KEY = "ai-study-name";
export function saveSession(token: string, name: string) { sessionStorage.setItem(TOKEN_KEY, token); sessionStorage.setItem(NAME_KEY, name); }
export function getToken() { return sessionStorage.getItem(TOKEN_KEY); }
export function getName() { return sessionStorage.getItem(NAME_KEY); }
export function clearSession() { sessionStorage.removeItem(TOKEN_KEY); sessionStorage.removeItem(NAME_KEY); }
