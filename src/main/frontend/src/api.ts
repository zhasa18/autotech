// A small wrapper around fetch for the Spring Boot API: sends the CSRF token, parses
// JSON, and turns error responses into ApiError.

export class ApiError extends Error {
	readonly status: number;

	/** Field path (such as "lineItems[0].unitPrice") to message, for 400 responses. */
	readonly errors: Record<string, string>;

	/** The server's longer explanation, when it sends one. */
	readonly detail?: string;

	constructor(status: number, message: string, errors: Record<string, string> = {}, detail?: string) {
		super(message);
		this.status = status;
		this.errors = errors;
		this.detail = detail;
	}
}

let unauthorizedHandler: () => void = () => {};

/** Called when the session has expired, so the app can show the sign-in screen. */
export function onUnauthorized(handler: () => void) {
	unauthorizedHandler = handler;
}

// Spring Security puts the CSRF token in this cookie and expects it back in a header.
function csrfToken(): string | null {
	const match = document.cookie.match(/(?:^|;\s*)XSRF-TOKEN=([^;]*)/);
	return match ? decodeURIComponent(match[1]) : null;
}

type Body = { json: unknown } | { form: Record<string, string> };

export async function request<T>(method: string, path: string, body?: Body): Promise<T> {
	const headers: Record<string, string> = { Accept: 'application/json' };
	const token = csrfToken();
	if (token && method !== 'GET') {
		headers['X-XSRF-TOKEN'] = token;
	}
	let payload: BodyInit | undefined;
	if (body && 'json' in body) {
		headers['Content-Type'] = 'application/json';
		payload = JSON.stringify(body.json);
	}
	else if (body) {
		payload = new URLSearchParams(body.form);
	}

	const response = await fetch(path, { method, headers, body: payload, credentials: 'same-origin' });
	if (response.status === 401 && path !== '/api/login' && path !== '/api/session') {
		unauthorizedHandler();
	}
	if (!response.ok) {
		const problem = await response.json().catch(() => ({}));
		throw new ApiError(response.status, problem.title ?? response.statusText, problem.errors ?? {}, problem.detail);
	}
	if (response.status === 204 || response.headers.get('Content-Length') === '0') {
		return undefined as T;
	}
	return (await response.json()) as T;
}

export const api = {
	get: <T>(path: string) => request<T>('GET', path),
	post: <T>(path: string, json: unknown) => request<T>('POST', path, { json }),
	put: <T>(path: string, json: unknown) => request<T>('PUT', path, { json }),
};
