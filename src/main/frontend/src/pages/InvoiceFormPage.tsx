import { useEffect, useRef, useState, type FormEvent } from 'react';
import { Link, useNavigate, useParams } from 'react-router';
import { api, ApiError } from '../api';
import {
	Alert,
	FieldError,
	LoadError,
	NotFoundPage,
	SelectField,
	TextField,
	errorProps,
	inputClass,
	primaryButton,
	quietLink,
	useTitle,
} from '../components/ui';
import {
	blankLine,
	MAX_LINE_ITEMS,
	previewTotals,
	toFields,
	toPayload,
	type InvoiceFields,
	type LineFields,
} from '../invoiceForm';
import { formatMoney, previewLineTotalCents } from '../money';
import { LINE_ITEM_TYPES, PAYMENT_METHODS, type InvoiceFormJson } from '../types';
import { useApi } from '../useApi';

type EditResponse = { formattedNumber: string | null; form: InvoiceFormJson };

/** New invoice (/invoices/new) and edit invoice (/invoices/:id/edit). */
export default function InvoiceFormPage() {
	const { id } = useParams();
	const editing = id !== undefined;
	const { data, error: loadError } = useApi<EditResponse | InvoiceFormJson>(
		editing ? `/api/invoices/${id}/form` : '/api/invoices/blank',
	);
	const formattedNumber = data && 'form' in data ? data.formattedNumber : null;
	const heading = editing ? (formattedNumber ? `Edit invoice ${formattedNumber}` : 'Edit invoice') : 'New invoice';
	useTitle(`${editing ? 'Edit invoice' : 'New invoice'} - Autotech`);

	const [fields, setFields] = useState<InvoiceFields | null>(null);
	const [errors, setErrors] = useState<Record<string, string>>({});
	const [saveError, setSaveError] = useState<string | null>(null);
	const [saving, setSaving] = useState(false);
	const alertRef = useRef<HTMLDivElement>(null);
	const navigate = useNavigate();

	useEffect(() => {
		if (data) {
			setFields(toFields('form' in data ? data.form : data));
			setErrors({});
			setSaveError(null);
		}
	}, [data]);

	useEffect(() => {
		if (saveError) {
			alertRef.current?.scrollIntoView({ block: 'center' });
		}
	}, [saveError]);

	if (loadError instanceof ApiError && loadError.status === 404) {
		return <NotFoundPage />;
	}
	if (loadError) {
		return <LoadError error={loadError} />;
	}
	if (!fields) {
		return null;
	}

	const set = (name: Exclude<keyof InvoiceFields, 'lineItems'>) => (value: string) =>
		setFields({ ...fields, [name]: value });

	const setLine = (index: number, name: keyof Omit<LineFields, 'key'>) => (value: string) =>
		setFields({
			...fields,
			lineItems: fields.lineItems.map((line, i) => (i === index ? { ...line, [name]: value } : line)),
		});

	// Errors are keyed by row position, so they no longer line up once rows move.
	function addLine() {
		setFields({ ...fields!, lineItems: [...fields!.lineItems, blankLine()] });
		setErrors({});
	}

	function removeLine(index: number) {
		const remaining = fields!.lineItems.filter((_, i) => i !== index);
		// Keep one empty row so there is always somewhere to type.
		setFields({ ...fields!, lineItems: remaining.length > 0 ? remaining : [blankLine()] });
		setErrors({});
	}

	async function save(event: FormEvent) {
		event.preventDefault();
		setSaving(true);
		try {
			const payload = toPayload(fields!);
			let savedId = id;
			if (editing) {
				await api.put(`/api/invoices/${id}`, payload);
			}
			else {
				savedId = String((await api.post<{ id: number }>('/api/invoices', payload)).id);
			}
			navigate(`/invoices/${savedId}`);
		}
		catch (e) {
			if (e instanceof ApiError && e.status === 400) {
				setErrors(e.errors);
				setSaveError('Please fix the highlighted fields.');
			}
			else if (e instanceof ApiError && e.status === 404) {
				setSaveError('This invoice no longer exists.');
			}
			else {
				setSaveError('Could not save the invoice. Please try again.');
			}
		}
		finally {
			setSaving(false);
		}
	}

	const totals = previewTotals(fields);

	return (
		<main className="mx-auto max-w-5xl px-4 py-8">
			<div className="mb-6 flex items-baseline justify-between">
				<h1 className="text-2xl font-semibold tracking-tight">{heading}</h1>
				<div className="flex gap-4">
					<Link to="/invoices" className={quietLink}>All invoices</Link>
					<Link to="/settings" className={quietLink}>Settings</Link>
				</div>
			</div>

			<form onSubmit={save} noValidate className="space-y-6">
				<div ref={alertRef} className="empty:hidden">
					{saveError && <Alert kind="error">{saveError}</Alert>}
				</div>

				<fieldset className="rounded-lg border border-slate-200 bg-white p-6 shadow-sm">
					<legend className="px-2 text-base font-semibold text-slate-900">Customer</legend>
					<div className="grid grid-cols-1 gap-4 md:grid-cols-2">
						<TextField id="customerName" label="Name" value={fields.customerName} onValueChange={set('customerName')} error={errors.customerName} maxLength={200} required />
						<TextField id="customerPhone" label="Phone" value={fields.customerPhone} onValueChange={set('customerPhone')} error={errors.customerPhone} maxLength={30} />
						<TextField id="customerEmail" label="Email" value={fields.customerEmail} onValueChange={set('customerEmail')} error={errors.customerEmail} maxLength={254} />
						<TextField id="customerAddress" label="Address" value={fields.customerAddress} onValueChange={set('customerAddress')} error={errors.customerAddress} maxLength={300} />
					</div>
				</fieldset>

				<fieldset className="rounded-lg border border-slate-200 bg-white p-6 shadow-sm">
					<legend className="px-2 text-base font-semibold text-slate-900">Vehicle</legend>
					<div className="grid grid-cols-1 gap-4 md:grid-cols-3">
						<TextField id="vehicleYear" label="Year" inputMode="numeric" value={fields.vehicleYear} onValueChange={set('vehicleYear')} error={errors.vehicleYear} maxLength={4} />
						<TextField id="vehicleMake" label="Make" value={fields.vehicleMake} onValueChange={set('vehicleMake')} error={errors.vehicleMake} maxLength={50} />
						<TextField id="vehicleModel" label="Model" value={fields.vehicleModel} onValueChange={set('vehicleModel')} error={errors.vehicleModel} maxLength={50} />
						<TextField id="vehiclePlate" label="License plate" value={fields.vehiclePlate} onValueChange={set('vehiclePlate')} error={errors.vehiclePlate} maxLength={15} />
						<TextField id="vehicleVin" label="VIN" className="md:col-span-2" value={fields.vehicleVin} onValueChange={set('vehicleVin')} error={errors.vehicleVin} maxLength={17} />
					</div>
				</fieldset>

				<fieldset className="rounded-lg border border-slate-200 bg-white p-6 shadow-sm">
					<legend className="px-2 text-base font-semibold text-slate-900">Invoice details</legend>
					<div className="grid grid-cols-1 gap-4 md:grid-cols-3">
						<TextField id="invoiceDate" label="Date" type="date" value={fields.invoiceDate} onValueChange={set('invoiceDate')} error={errors.invoiceDate} required />
						<TextField id="odometer" label="Odometer (miles)" inputMode="numeric" value={fields.odometer} onValueChange={set('odometer')} error={errors.odometer} />
						<SelectField id="paymentMethod" label="Payment method" value={fields.paymentMethod} onValueChange={set('paymentMethod')} error={errors.paymentMethod}>
							<option value="">Not paid yet</option>
							{PAYMENT_METHODS.map((method) => (
								<option key={method.value} value={method.value}>{method.label}</option>
							))}
						</SelectField>
					</div>
				</fieldset>

				<fieldset className="rounded-lg border border-slate-200 bg-white p-6 shadow-sm">
					<legend className="px-2 text-base font-semibold text-slate-900">Line items</legend>
					<FieldError id="lineItems-error" message={errors.lineItems} />
					<div className="overflow-x-auto">
						<table className="w-full min-w-[52rem] border-collapse text-left">
							<thead>
								<tr className="border-b border-slate-200 text-xs font-semibold uppercase tracking-wide text-slate-600">
									<th scope="col" className="w-28 px-2 py-2">Type</th>
									<th scope="col" className="px-2 py-2">Description</th>
									<th scope="col" className="w-28 px-2 py-2 text-right">Qty / hours</th>
									<th scope="col" className="w-32 px-2 py-2 text-right">Unit price ($)</th>
									<th scope="col" className="px-2 py-2">Notes</th>
									<th scope="col" className="w-28 px-2 py-2 text-right">Total</th>
									<th scope="col" className="w-20 px-2 py-2"><span className="sr-only">Actions</span></th>
								</tr>
							</thead>
							<tbody className="divide-y divide-slate-100">
								{fields.lineItems.map((line, index) => (
									<LineRow
										key={line.key}
										line={line}
										index={index}
										errors={errors}
										onChange={(name) => setLine(index, name)}
										onRemove={() => removeLine(index)}
									/>
								))}
							</tbody>
						</table>
					</div>
					<button type="button" onClick={addLine} disabled={fields.lineItems.length >= MAX_LINE_ITEMS}
						className="mt-4 rounded-md border border-slate-300 bg-white px-3 py-2 text-sm font-medium text-slate-700 shadow-sm hover:bg-slate-50 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600 disabled:opacity-60">
						Add line
					</button>
				</fieldset>

				<fieldset className="rounded-lg border border-slate-200 bg-white p-6 shadow-sm">
					<legend className="px-2 text-base font-semibold text-slate-900">Payment and notes</legend>
					<div className="grid grid-cols-1 gap-4 md:grid-cols-3">
						<TextField id="amountPaid" label="Amount paid ($)" inputMode="decimal" placeholder="0.00" value={fields.amountPaid} onValueChange={set('amountPaid')} error={errors.amountPaid} />
						<div className="md:col-span-2 md:row-span-2">
							<h2 className="mb-1 text-sm font-medium text-slate-700">Totals (updated as you type)</h2>
							<dl className="grid max-w-xs grid-cols-2 gap-y-1 rounded-md border border-slate-200 bg-slate-50 p-3 text-sm" aria-live="polite">
								<dt className="text-slate-700">Parts</dt>
								<dd className="text-right tabular-nums">{formatMoney(totals.partsCents)}</dd>
								<dt className="text-slate-700">Labor</dt>
								<dd className="text-right tabular-nums">{formatMoney(totals.laborCents)}</dd>
								<dt className="font-semibold">Total</dt>
								<dd className="text-right font-semibold tabular-nums">{formatMoney(totals.totalCents)}</dd>
								<dt className="text-slate-700">Balance due</dt>
								<dd className="text-right tabular-nums">{formatMoney(totals.balanceCents)}</dd>
							</dl>
						</div>
						<div className="md:col-span-3">
							<label htmlFor="notes" className="mb-1 block text-sm font-medium text-slate-700">Notes</label>
							<textarea id="notes" name="notes" rows={3} maxLength={1000} value={fields.notes}
								onChange={(e) => set('notes')(e.target.value)}
								className={inputClass(Boolean(errors.notes))} {...errorProps('notes', errors.notes)} />
							<FieldError id="notes-error" message={errors.notes} />
						</div>
					</div>
				</fieldset>

				<div className="flex items-center justify-end gap-4">
					{editing && <Link to={`/invoices/${id}`} className="text-sm font-medium text-slate-600 underline hover:text-slate-900">Cancel</Link>}
					<button type="submit" disabled={saving} className={primaryButton}>Save invoice</button>
				</div>
			</form>
		</main>
	);
}

interface LineRowProps {
	line: LineFields;
	index: number;
	errors: Record<string, string>;
	onChange(name: keyof Omit<LineFields, 'key'>): (value: string) => void;
	onRemove(): void;
}

function LineRow({ line, index, errors, onChange, onRemove }: LineRowProps) {
	const n = index + 1;
	const path = (name: string) => `lineItems[${index}].${name}`;
	// ids like "lineItems0.type" are unique per row and valid in CSS selectors.
	const id = (name: string) => `lineItems${index}.${name}`;
	const error = (name: string) => errors[path(name)];
	const lineTotal = previewLineTotalCents(line.quantity, line.unitPrice);

	const cell = (name: 'description' | 'quantity' | 'unitPrice' | 'notes', label: string, extra: object = {}) => (
		<td className="px-2 py-2">
			<input
				type="text"
				id={id(name)}
				aria-label={`${label}, line ${n}`}
				value={line[name]}
				onChange={(e) => onChange(name)(e.target.value)}
				className={inputClass(Boolean(error(name)), name === 'quantity' || name === 'unitPrice' ? 'text-right tabular-nums' : '')}
				{...errorProps(id(name), error(name))}
				{...extra}
			/>
			<FieldError id={`${id(name)}-error`} message={error(name)} />
		</td>
	);

	return (
		<tr className="align-top">
			<td className="px-2 py-2">
				<select
					id={id('type')}
					aria-label={`Type, line ${n}`}
					value={line.type}
					onChange={(e) => onChange('type')(e.target.value)}
					className={inputClass(Boolean(error('type')), 'bg-white')}
					{...errorProps(id('type'), error('type'))}
				>
					{LINE_ITEM_TYPES.map((type) => (
						<option key={type.value} value={type.value}>{type.label}</option>
					))}
				</select>
				<FieldError id={`${id('type')}-error`} message={error('type')} />
			</td>
			{cell('description', 'Description', { maxLength: 300, required: true })}
			{cell('quantity', 'Quantity', { inputMode: 'decimal', placeholder: '1', required: true })}
			{cell('unitPrice', 'Unit price in dollars', { inputMode: 'decimal', placeholder: '0.00', required: true })}
			{cell('notes', 'Notes', { maxLength: 1000 })}
			<td className="px-2 py-4 text-right text-sm tabular-nums text-slate-700">
				{lineTotal === null ? '' : formatMoney(lineTotal)}
			</td>
			<td className="px-2 py-2">
				<button type="button" onClick={onRemove} aria-label={`Remove line ${n}`}
					className="rounded-md px-2 py-2 text-sm font-medium text-red-700 hover:bg-red-50 hover:text-red-800 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-600">
					Remove
				</button>
			</td>
		</tr>
	);
}
