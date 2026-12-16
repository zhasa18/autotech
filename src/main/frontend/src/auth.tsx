import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from 'react';
import { Navigate, Outlet, useLocation } from 'react-router';
import { ApiError, onUnauthorized, request } from './api';

interface AuthState {
	/** undefined while checking the session, null when signed out. */
	username: string | null | undefined;
	/** True right after signing out, so the sign-in screen can say so. */
	signedOut: boolean;
	signIn(username: string, password: string): Promise<void>;
	signOut(): Promise<void>;
}

const AuthContext = createContext<AuthState | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
	const [username, setUsername] = useState<string | null | undefined>(undefined);
	const [signedOut, setSignedOut] = useState(false);

	useEffect(() => {
		onUnauthorized(() => setUsername(null));
		request<{ username: string }>('GET', '/api/session')
			.then((session) => setUsername(session.username))
			.catch(() => setUsername(null));
	}, []);

	const signIn = useCallback(async (user: string, password: string) => {
		await request('POST', '/api/login', { form: { username: user, password } });
		const session = await request<{ username: string }>('GET', '/api/session');
		setSignedOut(false);
		setUsername(session.username);
	}, []);

	const signOut = useCallback(async () => {
		await request('POST', '/api/logout').catch((error) => {
			if (!(error instanceof ApiError)) {
				throw error;
			}
		});
		setSignedOut(true);
		setUsername(null);
	}, []);

	return <AuthContext.Provider value={{ username, signedOut, signIn, signOut }}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthState {
	const auth = useContext(AuthContext);
	if (!auth) {
		throw new Error('useAuth must be used inside AuthProvider');
	}
	return auth;
}

/** Wraps the signed-in pages: sends anyone without a session to /login and back afterwards. */
export function RequireAuth() {
	const { username, signedOut } = useAuth();
	const location = useLocation();
	if (username === undefined) {
		return null;
	}
	if (username === null) {
		// After signing out, start fresh at the invoice list next time.
		const from = signedOut ? undefined : location.pathname + location.search;
		return <Navigate to="/login" replace state={{ from }} />;
	}
	return <Outlet />;
}
