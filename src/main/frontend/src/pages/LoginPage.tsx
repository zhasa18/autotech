import { useState, type FormEvent } from 'react';
import { Navigate, useLocation } from 'react-router';
import { ApiError } from '../api';
import { useAuth } from '../auth';
import { Alert, inputClass, primaryButton, useTitle } from '../components/ui';

export default function LoginPage() {
	useTitle('Sign in');
	const { username, signedOut, signIn } = useAuth();
	const location = useLocation();
	const state = location.state as { from?: string } | null;
	const [user, setUser] = useState('');
	const [password, setPassword] = useState('');
	const [showPassword, setShowPassword] = useState(false);
	const [error, setError] = useState<string | null>(null);
	const [busy, setBusy] = useState(false);

	if (username) {
		return <Navigate to={state?.from ?? '/invoices'} replace />;
	}

	async function submit(event: FormEvent) {
		event.preventDefault();
		setBusy(true);
		setError(null);
		try {
			await signIn(user, password);
		}
		catch (e) {
			setError(e instanceof ApiError && e.status === 401
				? 'Incorrect username or password.'
				: 'Could not sign in. Please try again.');
		}
		finally {
			setBusy(false);
		}
	}

	return (
		<main className="mx-auto flex min-h-screen max-w-sm items-center px-4 py-8">
			<div className="w-full rounded-lg border border-slate-200 bg-white p-6 shadow-sm">
				<h1 className="mb-6 text-2xl font-semibold tracking-tight">Sign in</h1>

				<div className="mb-4 empty:hidden">
					{error && <Alert kind="error">{error}</Alert>}
					{!error && signedOut && <Alert kind="success">You have been signed out.</Alert>}
				</div>

				<form onSubmit={submit} className="space-y-4">
					<div>
						<label htmlFor="username" className="mb-1 block text-sm font-medium text-slate-700">Username</label>
						<input type="text" id="username" name="username" autoComplete="username" required autoFocus
							value={user} onChange={(e) => setUser(e.target.value)} className={inputClass(false)} />
					</div>
					<div>
						<label htmlFor="password" className="mb-1 block text-sm font-medium text-slate-700">Password</label>
						<div className="flex gap-2">
							<input type={showPassword ? 'text' : 'password'} id="password" name="password"
								autoComplete="current-password" required value={password}
								onChange={(e) => setPassword(e.target.value)} className={inputClass(false)} />
							<button type="button" aria-controls="password" aria-pressed={showPassword}
								onClick={() => setShowPassword(!showPassword)}
								className="w-16 shrink-0 rounded-md border border-slate-300 px-3 py-2 text-sm font-medium text-slate-700 hover:bg-slate-100 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600">
								{showPassword ? 'Hide' : 'Show'}
							</button>
						</div>
					</div>
					<button type="submit" disabled={busy} className={primaryButton + ' w-full'}>Sign in</button>
				</form>
			</div>
		</main>
	);
}
