import { Link, NavLink, Outlet, useLocation } from 'react-router';
import { useAuth } from '../auth';

const linkBase =
	'px-2.5 py-1 font-display text-[15px] font-semibold uppercase tracking-wider focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-gold md:px-3 md:text-[17px]';
const linkIdle = linkBase + ' text-white/70 hover:bg-white/10 hover:text-white';
const linkActive = linkBase + ' bg-white/15 text-white';

/** Maroon bar across the top of every signed-in page except the print view. */
export function NavBar() {
	const { username, signOut } = useAuth();
	const { pathname } = useLocation();
	// "Invoices" covers the list, the new-invoice form and any single invoice.
	const onInvoices = pathname.startsWith('/invoices');

	return (
		<header className="border-b-4 border-gold bg-maroon text-white print:hidden">
			<nav aria-label="Main" className="mx-auto flex max-w-[1180px] flex-wrap items-center gap-x-6 gap-y-1 px-4 py-2.5 md:px-8 md:py-3">
				<Link to="/invoices" className="font-display text-[22px] leading-none font-bold uppercase tracking-wide focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-gold md:text-[26px]">
					Auto<span className="text-maroon-light">tech</span>
				</Link>
				<div className="ml-auto flex items-center gap-1 md:ml-0">
					<Link to="/invoices" className={onInvoices ? linkActive : linkIdle} aria-current={onInvoices ? 'page' : undefined}>
						Invoices
					</Link>
					<NavLink to="/settings" className={({ isActive }) => (isActive ? linkActive : linkIdle)}>
						Settings
					</NavLink>
				</div>
				<div className="flex w-full items-center justify-end gap-3 text-sm text-white/70 md:ml-auto md:w-auto">
					{username && <span>Signed in as <span className="text-white">{username}</span></span>}
					<button type="button" onClick={signOut}
						className="text-white underline hover:text-maroon-light focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-gold">
						Sign out
					</button>
				</div>
			</nav>
		</header>
	);
}

/** Layout route: the top bar above whichever page matches. */
export function NavLayout() {
	return (
		<>
			<NavBar />
			<Outlet />
		</>
	);
}
