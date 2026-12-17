import { Link, NavLink, Outlet, useLocation } from 'react-router';
import { useAuth } from '../auth';

const linkBase =
	'rounded-md px-3 py-2 text-sm font-medium focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600';
const linkIdle = linkBase + ' text-slate-300 hover:bg-slate-800 hover:text-white';
const linkActive = linkBase + ' bg-slate-800 text-white';

/** Top navigation shown on every signed-in page except the print view. */
export function NavBar() {
	const { username, signOut } = useAuth();
	const { pathname } = useLocation();
	// "Invoices" covers the list, the new-invoice form and any single invoice.
	const onInvoices = pathname.startsWith('/invoices');

	return (
		<header className="bg-slate-900 print:hidden">
			<nav aria-label="Main" className="mx-auto flex max-w-5xl flex-wrap items-center gap-x-6 gap-y-2 px-4 py-3">
				<Link to="/invoices" className="text-lg font-semibold tracking-tight text-white">
					Autotech
				</Link>
				<div className="flex flex-wrap items-center gap-1">
					<Link
						to="/invoices"
						className={onInvoices ? linkActive : linkIdle}
						aria-current={onInvoices ? 'page' : undefined}
					>
						Invoices
					</Link>
					<NavLink to="/settings" className={({ isActive }) => (isActive ? linkActive : linkIdle)}>
						Settings
					</NavLink>
				</div>
				<div className="ml-auto flex items-center gap-3">
					{username && <span className="text-sm text-slate-400">{username}</span>}
					<button type="button" onClick={signOut} className={linkIdle}>
						Sign out
					</button>
				</div>
			</nav>
		</header>
	);
}

/** Layout route: the navbar above whichever page matches. */
export function NavLayout() {
	return (
		<>
			<NavBar />
			<Outlet />
		</>
	);
}
