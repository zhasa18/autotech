import { FileText, LogOut, Settings, Wrench } from 'lucide-react';
import { Link, NavLink, Outlet, useLocation } from 'react-router';
import { useAuth } from '../auth';

const linkBase =
	'flex items-center gap-3 rounded-lg px-3 py-2 text-sm font-medium focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-orange-500';
const linkIdle = linkBase + ' text-stone-400 hover:bg-white/5 hover:text-white';
const linkActive = linkBase + ' bg-white/10 text-white';

/**
 * Main navigation on every signed-in page except the print view: a dark sidebar on wide
 * screens and a bar across the top on phones.
 */
export function NavBar() {
	const { username, signOut } = useAuth();
	const { pathname } = useLocation();
	// "Invoices" covers the list, the new-invoice form and any single invoice.
	const onInvoices = pathname.startsWith('/invoices');

	return (
		<header className="bg-stone-950 print:hidden md:sticky md:top-0 md:h-screen md:w-60 md:shrink-0">
			<nav aria-label="Main" className="flex flex-wrap items-center gap-x-4 gap-y-2 px-4 py-3 md:h-full md:flex-col md:flex-nowrap md:items-stretch md:py-5">
				<Link to="/invoices" className="flex items-center gap-2.5 rounded-lg focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-orange-500">
					<span aria-hidden="true" className="grid size-9 place-items-center rounded-xl bg-orange-500 text-white shadow-lg shadow-orange-500/30">
						<Wrench className="size-5" />
					</span>
					<span className="text-[15px] font-bold tracking-tight text-white">Autotech</span>
				</Link>

				<div className="flex flex-wrap items-center gap-1 md:mt-8 md:flex-col md:items-stretch">
					<Link to="/invoices" className={onInvoices ? linkActive : linkIdle} aria-current={onInvoices ? 'page' : undefined}>
						<FileText aria-hidden="true" className="size-[18px]" />
						Invoices
					</Link>
					<NavLink to="/settings" className={({ isActive }) => (isActive ? linkActive : linkIdle)}>
						<Settings aria-hidden="true" className="size-[18px]" />
						Settings
					</NavLink>
				</div>

				<div className="ml-auto flex items-center gap-3 md:mt-auto md:ml-0 md:rounded-xl md:border md:border-white/10 md:bg-white/5 md:p-3">
					{username && (
						<>
							<span aria-hidden="true" className="hidden size-8 place-items-center rounded-full bg-stone-700 text-xs font-semibold uppercase text-white md:grid">
								{username.slice(0, 2)}
							</span>
							<span className="text-sm font-medium text-stone-300">{username}</span>
						</>
					)}
					<button type="button" onClick={signOut} aria-label="Sign out" title="Sign out"
						className="ml-auto grid size-8 place-items-center rounded-lg text-stone-400 hover:bg-white/10 hover:text-white focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-orange-500">
						<LogOut aria-hidden="true" className="size-[18px]" />
					</button>
				</div>
			</nav>
		</header>
	);
}

/** Layout route: the navigation beside (or above, on phones) whichever page matches. */
export function NavLayout() {
	return (
		<div className="md:flex">
			<NavBar />
			<div className="min-w-0 flex-1">
				<Outlet />
			</div>
		</div>
	);
}
