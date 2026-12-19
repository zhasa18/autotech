import { Wrench } from 'lucide-react';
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
		<main className="grid min-h-screen bg-white md:grid-cols-2">
			<div className="relative hidden overflow-hidden bg-stone-950 p-12 text-white md:block">
				<div aria-hidden="true" className="absolute -top-24 -right-24 size-96 rounded-full bg-orange-500/25 blur-3xl" />
				<div aria-hidden="true" className="absolute inset-0 bg-[linear-gradient(#fff_1px,transparent_1px),linear-gradient(90deg,#fff_1px,transparent_1px)] bg-[size:40px_40px] opacity-[.06]" />
				<div className="relative flex h-full flex-col">
					<Logo />
					<div className="mt-auto max-w-md">
						<p className="text-4xl leading-tight font-bold tracking-tight">Invoices done before the car leaves the lift.</p>
						<p className="mt-4 text-stone-400">Parts, labor, payments and a clean printout for every job.</p>
					</div>
				</div>
			</div>

			<div className="grid place-items-center px-6 py-12">
				<div className="w-full max-w-sm">
					<div className="mb-10 md:hidden"><Logo dark={false} /></div>
					<h1 className="text-2xl font-bold tracking-tight">Welcome back</h1>
					<p className="mt-1 text-sm text-stone-500">Sign in to the shop workspace.</p>

					<div className="mt-6 empty:hidden">
						{error && <Alert kind="error">{error}</Alert>}
						{!error && signedOut && <Alert kind="success">You have been signed out.</Alert>}
					</div>

					<form onSubmit={submit} className="mt-8 space-y-4">
						<div>
							<label htmlFor="username" className="mb-1.5 block text-[13px] font-medium text-stone-700">Username</label>
							<input type="text" id="username" name="username" autoComplete="username" required autoFocus
								value={user} onChange={(e) => setUser(e.target.value)} className={inputClass(false, 'py-2.5')} />
						</div>
						<div>
							<label htmlFor="password" className="mb-1.5 block text-[13px] font-medium text-stone-700">Password</label>
							<div className="relative">
								<input type={showPassword ? 'text' : 'password'} id="password" name="password"
									autoComplete="current-password" required value={password}
									onChange={(e) => setPassword(e.target.value)} className={inputClass(false, 'py-2.5 pr-16')} />
								<button type="button" aria-controls="password" aria-pressed={showPassword}
									onClick={() => setShowPassword(!showPassword)}
									className="absolute inset-y-1 right-1 w-14 rounded-md text-xs font-semibold text-stone-500 hover:bg-stone-100 hover:text-stone-800 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-orange-500">
									{showPassword ? 'Hide' : 'Show'}
								</button>
							</div>
						</div>
						<button type="submit" disabled={busy} className={primaryButton + ' w-full py-2.5'}>Sign in</button>
					</form>
				</div>
			</div>
		</main>
	);
}

function Logo({ dark = true }: { dark?: boolean }) {
	return (
		<div className="flex items-center gap-2.5">
			<span aria-hidden="true" className="grid size-9 place-items-center rounded-xl bg-orange-500 text-white shadow-lg shadow-orange-500/30">
				<Wrench className="size-5" />
			</span>
			<span className={'text-[15px] font-bold tracking-tight ' + (dark ? 'text-white' : 'text-stone-900')}>Autotech</span>
		</div>
	);
}
