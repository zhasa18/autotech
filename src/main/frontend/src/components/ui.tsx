// Shared building blocks so every page uses the same Tailwind styles.
import { useEffect, type InputHTMLAttributes, type ReactNode, type SelectHTMLAttributes } from 'react';
import { Link } from 'react-router';

export const primaryButton =
	'inline-block rounded-md bg-slate-900 px-5 py-2.5 text-sm font-semibold text-white shadow-sm hover:bg-slate-700 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600 focus-visible:ring-offset-2 disabled:opacity-60';
export const secondaryButton =
	'inline-block rounded-md border border-slate-300 bg-white px-5 py-2.5 text-sm font-semibold text-slate-900 shadow-sm hover:bg-slate-100 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600 focus-visible:ring-offset-2';
export const quietLink = 'text-sm text-slate-600 underline hover:text-slate-900';
export const card = 'rounded-lg border border-slate-200 bg-white p-6 shadow-sm';

export function inputClass(invalid: boolean, extra = '') {
	return (
		'block w-full rounded-md border px-3 py-2 text-sm shadow-sm focus:outline-none focus:ring-2 ' +
		(invalid
			? 'border-red-500 focus:border-red-500 focus:ring-red-500'
			: 'border-slate-300 focus:border-blue-600 focus:ring-blue-600') +
		(extra ? ' ' + extra : '')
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
			<label htmlFor={id} className="mb-1 block text-sm font-medium text-slate-700">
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
			<label htmlFor={id} className="mb-1 block text-sm font-medium text-slate-700">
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
		error: 'border-red-300 bg-red-50 text-red-800',
		success: 'border-green-300 bg-green-50 text-green-800',
		warning: 'border-amber-300 bg-amber-50 text-amber-900',
	}[kind];
	return (
		<div role={kind === 'error' ? 'alert' : 'status'} className={`rounded border p-4 text-sm ${styles}`}>
			{children}
		</div>
	);
}

export function NotFoundPage() {
	useTitle('Page not found - Autotech');
	return (
		<main className="mx-auto max-w-2xl px-4 py-16 text-center">
			<h1 className="text-3xl font-semibold tracking-tight">Page not found</h1>
			<p className="mt-3 text-slate-700">That page or invoice doesn't exist.</p>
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
