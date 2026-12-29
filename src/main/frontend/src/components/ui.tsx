// Shared building blocks so every page uses the same Tailwind styles.
import { useEffect, type InputHTMLAttributes, type ReactNode, type SelectHTMLAttributes } from 'react';
import { Link } from 'react-router';

const focusRing = 'focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-gold focus-visible:ring-offset-2 focus-visible:ring-offset-ink';
const buttonBase = 'inline-flex items-center justify-center gap-2 border-2 border-ink px-4 py-1.5 font-display text-[17px] font-bold uppercase tracking-wider disabled:opacity-60 ' + focusRing;
/** Gold with a hard shadow: the one main action on a page. */
export const primaryButton = buttonBase + ' bg-gold text-gold-ink shadow-block hover:brightness-105 active:translate-x-px active:translate-y-px active:shadow-none';
export const secondaryButton = buttonBase + ' bg-white text-ink hover:bg-cream-light';
export const quietLink = 'text-sm text-muted underline hover:text-ink';
export const card = 'border-2 border-ink bg-white p-5';
/** Condensed uppercase label used above values and groups of details. */
export const eyebrow = 'font-display text-sm font-semibold uppercase tracking-widest text-muted';
/** Black table head row. */
export const tableHead = 'bg-ink text-left font-display text-[15px] uppercase tracking-widest text-white';

export function inputClass(invalid: boolean, extra = '') {
	return (
		'block w-full rounded-none border bg-white px-3 py-2 text-[15px] focus:outline-none focus:ring-2 ' +
		(invalid
			? 'border-red-700 ring-1 ring-red-700 focus:ring-red-700'
			: 'border-ink/60 focus:border-ink focus:ring-gold') +
		(extra ? ' ' + extra : '')
	);
}

/** A ruled box with a title strip, like a section of a paper form. */
export function Box({ title, aside, children, className = '', bodyClassName = 'px-4 py-3' }: {
	title: ReactNode;
	aside?: ReactNode;
	children: ReactNode;
	className?: string;
	bodyClassName?: string;
}) {
	return (
		<section className={'border-2 border-ink bg-white ' + className}>
			<div className="flex items-center justify-between gap-3 border-b-2 border-ink bg-cream-light px-4 py-1.5">
				<h2 className="font-display text-[15px] font-bold uppercase tracking-widest">{title}</h2>
				{aside && <div className="hidden text-right text-sm text-muted sm:block">{aside}</div>}
			</div>
			<div className={bodyClassName}>{children}</div>
		</section>
	);
}

/** Page title: breadcrumb, heading and the page's main actions. */
export function PageHeader({ crumb, title, badge, subtitle, actions }: {
	crumb?: ReactNode;
	title: ReactNode;
	badge?: ReactNode;
	subtitle?: ReactNode;
	actions?: ReactNode;
}) {
	return (
		<header className="mb-6">
			{crumb && <div className="font-display text-[15px] font-semibold uppercase tracking-wider text-muted">{crumb}</div>}
			<div className="mt-1 flex flex-wrap items-end justify-between gap-4">
				<div className="flex flex-wrap items-center gap-3">
					<h1 className="font-display text-[34px] leading-none font-bold uppercase tracking-wide md:text-[44px]">{title}</h1>
					{badge}
				</div>
				{actions && <div className="flex flex-wrap items-center gap-3">{actions}</div>}
			</div>
			{subtitle && <p className="mt-1.5 text-[15px] text-muted">{subtitle}</p>}
		</header>
	);
}

/** Every signed-in page sits in the same centred column. */
export const pageColumn = 'mx-auto max-w-[1180px] px-4 py-5 md:px-8 md:py-7';

export type PaymentStatus = 'Paid' | 'Partial' | 'Unpaid';

/** Paid when nothing is owed, Unpaid when nothing has been paid, Partial in between. */
export function paymentStatus(totalCents: number, balanceCents: number): PaymentStatus {
	if (balanceCents <= 0) {
		return 'Paid';
	}
	return balanceCents >= totalCents ? 'Unpaid' : 'Partial';
}

/** A rubber-stamp style label: PAID, OPEN or PART PAID. */
export function StatusBadge({ totalCents, balanceCents }: { totalCents: number; balanceCents: number }) {
	const status = paymentStatus(totalCents, balanceCents);
	const [label, styles] = {
		Paid: ['Paid', 'bg-maroon text-white'],
		Partial: ['Part paid', 'border border-ink bg-white text-ink'],
		Unpaid: ['Open', 'bg-gold text-gold-ink'],
	}[status];
	return (
		<span className={`inline-block px-2 py-0.5 font-display text-[13px] leading-snug font-bold whitespace-nowrap uppercase tracking-widest ${styles}`}>
			{label}
		</span>
	);
}

/** Part or Labor, in the condensed label face. */
export function TypeBadge({ label }: { label: string }) {
	return <span className="font-display text-[15px] font-semibold uppercase tracking-wider">{label}</span>;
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
		<p id={id} className="mt-1 text-sm font-medium text-red-700">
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
			<label htmlFor={id} className="mb-1 block font-display text-sm font-semibold uppercase tracking-wider text-muted">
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
			<label htmlFor={id} className="mb-1 block font-display text-sm font-semibold uppercase tracking-wider text-muted">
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
		error: 'border-red-800 bg-red-50 text-red-900',
		success: 'border-ink bg-white text-ink',
		warning: 'border-ink bg-gold/30 text-ink',
	}[kind];
	return (
		<div role={kind === 'error' ? 'alert' : 'status'} className={`border-2 p-4 text-[15px] ${styles}`}>
			{children}
		</div>
	);
}

export function NotFoundPage() {
	useTitle('Page not found - Autotech');
	return (
		<main className="mx-auto max-w-2xl px-4 py-16 text-center">
			<h1 className="font-display text-4xl font-bold uppercase tracking-wide">Page not found</h1>
			<p className="mt-3 text-muted">That page or invoice doesn't exist.</p>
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
