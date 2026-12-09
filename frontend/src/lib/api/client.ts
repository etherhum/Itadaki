/** Toutes les requêtes passent par /api : en dev, le proxy Vite les envoie au backend (port 8080). */
export const API_BASE = '/api';

/** Appel REST : renvoie le JSON, ou lève une erreur avec le message renvoyé par le backend (ProblemDetail). */
export async function api<T>(path: string, init: RequestInit = {}): Promise<T> {
	let res: Response;
	try {
		res = await fetch(`${API_BASE}${path}`, init);
	} catch {
		throw new Error('Serveur injoignable : le backend est-il démarré ?');
	}
	if (!res.ok) {
		const problem = (await res.json().catch(() => ({}))) as { detail?: string; title?: string };
		throw new Error(problem.detail ?? problem.title ?? res.statusText);
	}
	if (res.status === 204) return undefined as T;
	return res.json() as Promise<T>;
}

export function json(method: string, body: unknown): RequestInit {
	return { method, headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) };
}
