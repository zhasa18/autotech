// Shared building blocks so every page uses the same Tailwind styles.
import { useEffect, type InputHTMLAttributes, type ReactNode, type SelectHTMLAttributes } from 'react';
import { Link } from 'react-router';

const focusRing = 'focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-orange-500 focus-visible:ring-offset-2';
const buttonBase = 'inline-flex items-center justify-center gap-2 rounded-lg px-3.5 py-2 text-sm font-semibold shadow-sm disabled:opacity-60 ' + focusRing;
export const primaryButton = buttonBase + ' bg-stone-900 text-white hover:bg-stone-700';
export const secondaryButton = buttonBase + ' border border-stone-300 bg-white text-stone-800 hover:bg-stone-50';
export const quietLink = 'text-sm text-stone-600 underline hover:text-stone-900';
export const card = 'rounded-2xl border border-stone-200 bg-white p-6 shadow-sm';
/** Small uppercase heading used above groups of details. */
export const eyebrow = 'text-xs font-semibold uppercase tracking-wider text-stone-500';

export function inputClass(invalid: boolean, extra = '') {
	return (
		'block w-full rounded-lg border bg-white px-3 py-2 text-sm shadow-sm focus:outline-none focus:ring-4 ' +
		(invalid
			? 'border-red-500 focus:border-red-500 focus:ring-red-500/15'
			: 'border-stone-300 focus:border-orange-400 focus:ring-orange-500/15') +
		(extra ? ' ' + extra : '')
	);
}

/** Page title bar: breadcrumb, heading and the page's main actions. */
export function PageHeader({ crumb, title, badge, subtitle, actions }: {
	crumb?: ReactNode;
	title: ReactNode;
	badge?: ReactNode;
	subtitle?: ReactNode;
	actions?: ReactNode;
}) {
	return (
		<header className="border-b border-stone-200 bg-white/70 px-4 pt-6 pb-5 md:px-10 md:pt-7 md:pb-6">
			{crumb && <div className="text-xs font-medium text-stone-500">{crumb}</div>}
			<div className="mt-1.5 flex flex-wrap items-end justify-between gap-4">
				<div>
					<div className="flex flex-wrap items-center gap-3">
						<h1 className="text-2xl font-bold tracking-tight md:text-[26px]">{title}</h1>
						{badge}
					</div>
					{subtitle && <p className="mt-1 text-sm text-stone-500">{subtitle}</p>}
				</div>
				{actions && <div className="flex flex-wrap items-center gap-2">{actions}</div>}
			</div>
		</header>
	);
}

export type PaymentStatus = 'Paid' | 'Partial' | 'Unpaid';

/** Paid when nothing is owed, Unpaid when nothing has been paid, Partial in between. */
export function paymentStatus(totalCents: number, balanceCents: number): PaymentStatus {
	if (balanceCents <= 0) {
		return 'Paid';
	}
	return balanceCents >= totalCents ? 'Unpaid' : 'Partial';
}

export function StatusBadge({ totalCents, balanceCents }: { totalCents: number; balanceCents: number }) {
	const status = paymentStatus(totalCents, balanceCents);
	const styles = {
		Paid: ['bg-emerald-50 text-emerald-700 ring-emerald-600/20', 'bg-emerald-500'],
		Partial: ['bg-amber-50 text-amber-800 ring-amber-600/25', 'bg-amber-500'],
		Unpaid: ['bg-rose-50 text-rose-700 ring-rose-600/20', 'bg-rose-500'],
	}[status];
	return (
		<span className={`inline-flex items-center gap-1.5 rounded-full px-2 py-0.5 text-xs font-medium ring-1 ring-inset ${styles[0]}`}>
			<span aria-hidden="true" className={`size-1.5 rounded-full ${styles[1]}`} />
			{status}
		</span>
	);
}

/** Part or Labor, with its own colour so the two are easy to tell apart. */
export function TypeBadge({ label }: { label: string }) {
	const labor = label === 'Labor';
	return (
		<span className={'inline-flex items-center rounded-md px-2 py-0.5 text-xs font-medium ring-1 ring-inset ' +
			(labor ? 'bg-sky-50 text-sky-700 ring-sky-600/20' : 'bg-violet-50 text-violet-700 ring-violet-600/20')}>
			{label}
		</span>
	);
}

export function useTitle(title: string | null) {
	useEffect(() => {
		if (title) {
			document.title = title;
		}
	}, [title]);
}

export function FieldError({ id, message }: { id: string; message?: string }) {
	if (!message) {
		return null;
	}
	return (
		<p id={id} className="mt-1 text-sm text-red-600">
			{message}
		</p>
	);
}

/** Error props for an input: marks it invalid and points screen readers at the message. */
export function errorProps(id: string, message?: string) {
	return message ? { 'aria-invalid': true as const, 'aria-describedby': `${id}-error` } : {};
}

type TextFieldProps = {
	id: string;
	label: string;
	value: string;
	onValueChange(value: string): void;
	error?: string;
	className?: string;
} & Omit<InputHTMLAttributes<HTMLInputElement>, 'value' | 'onChange' | 'id' | 'className'>;

export function TextField({ id, label, value, onValueChange, error, className, ...rest }: TextFieldProps) {
	return (
		<div className={className}>
			<label htmlFor={id} className="mb-1.5 block text-[13px] font-medium text-stone-700">
				{label}
			</label>
			<input
				type="text"
				id={id}
				name={id}
				value={value}
				onChange={(event) => onValueChange(event.target.value)}
				className={inputClass(Boolean(error), rest.inputMode === 'decimal' ? 'text-right tabular-nums' : '')}
				{...errorProps(id, error)}
				{...rest}
			/>
			<FieldError id={`${id}-error`} message={error} />
		</div>
	);
}

type SelectFieldProps = {
	id: string;
	label: string;
	value: string;
	onValueChange(value: string): void;
	error?: string;
	children: ReactNode;
} & Omit<SelectHTMLAttributes<HTMLSelectElement>, 'value' | 'onChange' | 'id'>;

export function SelectField({ id, label, value, onValueChange, error, children, ...rest }: SelectFieldProps) {
	return (
		<div>
			<label htmlFor={id} className="mb-1.5 block text-[13px] font-medium text-stone-700">
				{label}
			</label>
			<select
				id={id}
				name={id}
				value={value}
				onChange={(event) => onValueChange(event.target.value)}
				className={inputClass(Boolean(error), 'bg-white')}
				{...errorProps(id, error)}
				{...rest}
			>
				{children}
			</select>
			<FieldError id={`${id}-error`} message={error} />
		</div>
	);
}

export function Alert({ kind, children }: { kind: 'error' | 'success' | 'warning'; children: ReactNode }) {
	const styles = {
		error: 'border-red-200 bg-red-50 text-red-800',
		success: 'border-emerald-200 bg-emerald-50 text-emerald-800',
		warning: 'border-amber-200 bg-amber-50 text-amber-900',
	}[kind];
	return (
		<div role={kind === 'error' ? 'alert' : 'status'} className={`rounded-xl border p-4 text-sm ${styles}`}>
			{children}
		</div>
	);
}

export function NotFoundPage() {
	useTitle('Page not found - Autotech');
	return (
		<main className="mx-auto max-w-2xl px-4 py-16 text-center">
			<h1 className="text-3xl font-semibold tracking-tight">Page not found</h1>
			<p className="mt-3 text-stone-600">That page or invoice doesn't exist.</p>
			<p className="mt-6">
				<Link to="/invoices" className={primaryButton}>
					Back to all invoices
				</Link>
			</p>
		</main>
	);
}

export function LoadError({ error }: { error: unknown }) {
	return (
		<main className="mx-auto max-w-2xl px-4 py-16">
			<Alert kind="error">Something went wrong loading this page. {String(error)}</Alert>
		</main>
	);
}
