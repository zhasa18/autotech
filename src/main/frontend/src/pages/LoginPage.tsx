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
			setError(errorMessage(e));
		}
		finally {
			setBusy(false);
		}
	}

	return (
		<main className="min-h-screen bg-cream">
			<div className="border-b-4 border-gold bg-maroon px-4 py-3 text-white md:px-8">
				<p className="mx-auto max-w-[1180px] font-display text-[26px] leading-none font-bold uppercase tracking-wide">
					Auto<span className="text-maroon-light">tech</span>
				</p>
			</div>

			<div className="mx-auto max-w-md px-4 py-12">
				<section className="border-2 border-ink bg-white shadow-block">
					<div className="border-b-2 border-ink bg-cream-light px-5 py-2">
						<h1 className="font-display text-2xl font-bold uppercase tracking-wide">Sign in</h1>
					</div>
					<div className="px-5 py-5">
						<div className="mb-4 empty:hidden">
							{error && <Alert kind="error">{error}</Alert>}
							{!error && signedOut && <Alert kind="success">You have been signed out.</Alert>}
						</div>

						<form onSubmit={submit} className="space-y-4">
							<div>
								<label htmlFor="username" className={fieldLabel}>Username</label>
								<input type="text" id="username" name="username" autoComplete="username" required autoFocus
									value={user} onChange={(e) => setUser(e.target.value)} className={inputClass(false, 'py-2.5')} />
							</div>
							<div>
								<label htmlFor="password" className={fieldLabel}>Password</label>
								<div className="flex">
									<input type={showPassword ? 'text' : 'password'} id="password" name="password"
										autoComplete="current-password" required value={password}
										onChange={(e) => setPassword(e.target.value)} className={inputClass(false, 'py-2.5')} />
									<button type="button" aria-controls="password" aria-pressed={showPassword}
										onClick={() => setShowPassword(!showPassword)}
										className="w-16 shrink-0 border border-l-0 border-ink/60 bg-cream-light font-display text-sm font-semibold uppercase tracking-wider hover:bg-cream focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-gold">
										{showPassword ? 'Hide' : 'Show'}
									</button>
								</div>
							</div>
							<button type="submit" disabled={busy} className={primaryButton + ' w-full py-2'}>Sign in</button>
						</form>
					</div>
				</section>
			</div>
		</main>
	);
}

function errorMessage(error: unknown) {
	if (error instanceof ApiError && error.status === 401) {
		return 'Incorrect username or password.';
	}
	// Too many attempts: the server says how long to wait.
	if (error instanceof ApiError && error.status === 429 && error.detail) {
		return `${error.message}. ${error.detail}`;
	}
	return 'Could not sign in. Please try again.';
}

const fieldLabel = 'mb-1 block font-display text-sm font-semibold uppercase tracking-wider text-muted';
