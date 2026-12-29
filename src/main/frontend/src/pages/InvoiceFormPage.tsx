import { Check, Plus, Trash2 } from 'lucide-react';
import { useEffect, useRef, useState, type FormEvent, type ReactNode } from 'react';
import { Link, useNavigate, useParams } from 'react-router';
import { api, ApiError } from '../api';
import { CustomerPicker } from '../components/CustomerPicker';
import {
	Alert,
	FieldError,
	LoadError,
	NotFoundPage,
	SelectField,
	TextField,
	errorProps,
	inputClass,
	PageHeader,
	primaryButton,
	secondaryButton,
	useTitle,
} from '../components/ui';
import { VehicleChoice } from '../components/VehicleChoice';
import { VehicleFields } from '../components/VehicleFields';
import {
	blankLine,
	clearVehicle,
	MAX_LINE_ITEMS,
	newCustomer,
	pickCustomer,
	pickVehicle,
	previewTotals,
	toFields,
	toPayload,
	type InvoiceFields,
	type LineFields,
} from '../invoiceForm';
import { formatMoney, previewLineTotalCents } from '../money';
import { LINE_ITEM_TYPES, PAYMENT_METHODS, type InvoiceFormJson, type LineItemType } from '../types';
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

	const set = (name: Exclude<keyof InvoiceFields, 'lineItems' | 'customerId' | 'vehicleId'>) => (value: string) =>
		setFields({ ...fields, [name]: value });

	const changeLine = (index: number, change: (line: LineFields) => Partial<LineFields>) =>
		setFields({
			...fields,
			lineItems: fields.lineItems.map((line, i) => (i === index ? { ...line, ...change(line) } : line)),
		});

	const setLine = (index: number, name: keyof Omit<LineFields, 'key' | 'flat'>) => (value: string) =>
		changeLine(index, () => ({ [name]: value }));

	// A saved flat line has no quantity, so going back to quantity × price starts at 1.
	const setFlat = (index: number) => (flat: boolean) =>
		changeLine(index, (line) => ({ flat, quantity: flat || line.quantity.trim() !== '' ? line.quantity : '1' }));

	const change = (update: (current: InvoiceFields) => InvoiceFields) =>
		setFields((current) => current && update(current));

	// A "not found" error no longer applies once something else is picked.
	const clearPickErrors = () => setErrors(({ customerId: _customer, vehicleId: _vehicle, ...rest }) => rest);

	// Errors are keyed by row position, so they no longer line up once rows move.
	function addLine(type: LineItemType) {
		setFields({ ...fields!, lineItems: [...fields!.lineItems, blankLine(type)] });
		setErrors({});
	}

	function removeLine(index: number) {
		const remaining = fields!.lineItems.filter((_, i) => i !== index);
		// Keep one empty row so there is always somewhere to type.
		setFields({ ...fields!, lineItems: remaining.length > 0 ? remaining : [blankLine('LABOR')] });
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
	const hasParts = fields.lineItems.some((line) => line.type === 'PART');

	const saveButton = (
		<button type="submit" form="invoice-form" disabled={saving} className={primaryButton}>
			<Check aria-hidden="true" className="size-4" /> Save invoice
		</button>
	);

	return (
		<main>
			<PageHeader
				crumb={
					<>
						<Link to="/invoices" className="hover:text-stone-900 hover:underline">Invoices</Link>
						{editing && formattedNumber && <> / <Link to={`/invoices/${id}`} className="hover:text-stone-900 hover:underline">{formattedNumber}</Link></>}
						{' / '}{editing ? 'Edit' : 'New'}
					</>
				}
				title={heading}
				actions={
					<>
						{editing && <Link to={`/invoices/${id}`} className={secondaryButton}>Cancel</Link>}
						{saveButton}
					</>
				}
			/>

			<form id="invoice-form" onSubmit={save} noValidate
				className="grid grid-cols-1 gap-6 px-4 py-6 md:px-10 lg:grid-cols-[minmax(0,1fr)_280px]">
				<div className="space-y-6">
					<div ref={alertRef} className="empty:hidden">
						{saveError && <Alert kind="error">{saveError}</Alert>}
					</div>

					<div className="divide-y divide-stone-200 rounded-2xl border border-stone-200 bg-white px-5 shadow-sm">
						<Section number={1} title="Customer" description="Who the work is for.">
							<CustomerPicker
								selectedName={fields.customerId === null ? null : fields.customerName}
								error={errors.customerId}
								onPick={(customer) => {
									change((current) => pickCustomer(current, customer));
									clearPickErrors();
								}}
								onNew={() => {
									change(newCustomer);
									clearPickErrors();
								}}
							/>
							<div className="grid grid-cols-1 gap-4 md:grid-cols-2">
								<TextField id="customerName" label="Name" value={fields.customerName} onValueChange={set('customerName')} error={errors.customerName} maxLength={200} required />
								<TextField id="customerPhone" label="Phone" value={fields.customerPhone} onValueChange={set('customerPhone')} error={errors.customerPhone} maxLength={30} />
								<TextField id="customerEmail" label="Email" value={fields.customerEmail} onValueChange={set('customerEmail')} error={errors.customerEmail} maxLength={254} />
								<TextField id="customerAddress" label="Address" value={fields.customerAddress} onValueChange={set('customerAddress')} error={errors.customerAddress} maxLength={300} />
							</div>
						</Section>

						<Section number={2} title="Vehicle" description="Plate and VIN appear on the printed invoice.">
							{fields.customerId !== null && (
								<VehicleChoice
									key={fields.customerId}
									customerId={fields.customerId}
									fields={fields}
									error={errors.vehicleId}
									onPick={(vehicle) => {
										change((current) => pickVehicle(current, vehicle));
										clearPickErrors();
									}}
									onClear={() => {
										change(clearVehicle);
										clearPickErrors();
									}}
								/>
							)}
							<div className="grid grid-cols-1 gap-4 md:grid-cols-3">
								<VehicleFields fields={fields} errors={errors}
									onChange={(change) => setFields((current) => current && { ...current, ...change(current) })} />
								<TextField id="odometer" label="Odometer (miles)" inputMode="numeric" value={fields.odometer} onValueChange={set('odometer')} error={errors.odometer} />
								<TextField id="invoiceDate" label="Invoice date" type="date" value={fields.invoiceDate} onValueChange={set('invoiceDate')} error={errors.invoiceDate} required />
							</div>
						</Section>

						<Section number={3} title="Work performed" description="Parts and labor. Totals update as you type.">
							<FieldError id="lineItems-error" message={errors.lineItems} />
							<div className="overflow-hidden rounded-xl border border-stone-200">
								<div className="overflow-x-auto">
									<table className="w-full min-w-[34rem] text-left">
										<thead className="bg-stone-50 text-xs text-stone-500">
											<tr>
												<th scope="col" className="py-2 pr-2 pl-3 font-medium">Item</th>
												<th scope="col" className="w-[4.5rem] px-1.5 text-right font-medium">Qty / hrs</th>
												<th scope="col" className="w-24 px-1.5 text-right font-medium">Unit price ($)</th>
												<th scope="col" className="w-[5.5rem] px-1.5 text-right font-medium">Total</th>
												<th scope="col" className="w-11 pr-2"><span className="sr-only">Actions</span></th>
											</tr>
										</thead>
										<tbody className="divide-y divide-stone-100">
											{fields.lineItems.map((line, index) => (
												<LineRow
													key={line.key}
													line={line}
													index={index}
													errors={errors}
													onChange={(name) => setLine(index, name)}
													onFlatChange={setFlat(index)}
													onRemove={() => removeLine(index)}
												/>
											))}
										</tbody>
									</table>
								</div>
								<div className="flex gap-1 border-t border-dashed border-stone-300 bg-stone-50/60 p-2.5">
									{LINE_ITEM_TYPES.map((type) => (
										<button key={type.value} type="button" onClick={() => addLine(type.value)} disabled={fields.lineItems.length >= MAX_LINE_ITEMS}
											className="inline-flex items-center gap-1.5 rounded-md px-2.5 py-1.5 text-sm font-semibold text-orange-700 hover:bg-orange-50 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-orange-500 disabled:opacity-60">
											<Plus aria-hidden="true" className="size-4" /> Add {type.label.toLowerCase()}
										</button>
									))}
								</div>
							</div>
						</Section>

						<Section number={4} title="Notes" description="Shown on the invoice.">
							<label htmlFor="notes" className="sr-only">Notes</label>
							<textarea id="notes" name="notes" rows={3} maxLength={1000} value={fields.notes}
								onChange={(e) => set('notes')(e.target.value)}
								className={inputClass(Boolean(errors.notes))} {...errorProps('notes', errors.notes)} />
							<FieldError id="notes-error" message={errors.notes} />
						</Section>
					</div>
				</div>

				<aside>
					<div className="space-y-4 rounded-2xl border border-stone-200 bg-white p-5 shadow-sm lg:sticky lg:top-6">
						<h2 className="text-sm font-semibold">Summary</h2>
						<dl className="space-y-2 text-sm" aria-live="polite">
							{hasParts && <div className="flex justify-between"><dt className="text-stone-500">Parts</dt><dd className="tabular-nums">{formatMoney(totals.partsCents)}</dd></div>}
							<div className="flex justify-between"><dt className="text-stone-500">Labor</dt><dd className="tabular-nums">{formatMoney(totals.laborCents)}</dd></div>
							<div className="flex justify-between border-t border-stone-200 pt-2 text-base font-semibold"><dt>Total</dt><dd className="tabular-nums">{formatMoney(totals.totalCents)}</dd></div>
						</dl>
						<div className="space-y-4 border-t border-stone-200 pt-4">
							<SelectField id="paymentMethod" label="Payment method" value={fields.paymentMethod} onValueChange={set('paymentMethod')} error={errors.paymentMethod}>
								<option value="">Not paid yet</option>
								{PAYMENT_METHODS.map((method) => (
									<option key={method.value} value={method.value}>{method.label}</option>
								))}
							</SelectField>
							<TextField id="amountPaid" label="Amount paid ($)" inputMode="decimal" placeholder="0.00" value={fields.amountPaid} onValueChange={set('amountPaid')} error={errors.amountPaid} />
						</div>
						<div className="flex items-center justify-between rounded-xl bg-orange-50 px-4 py-3 ring-1 ring-orange-200 ring-inset" aria-live="polite">
							<span className="text-sm font-medium text-orange-900">Balance due</span>
							<span className="text-xl font-bold tabular-nums text-orange-700">{formatMoney(totals.balanceCents)}</span>
						</div>
						<div className="[&>button]:w-full">{saveButton}</div>
					</div>
				</aside>
			</form>
		</main>
	);
}

function Section({ number, title, description, children }: { number: number; title: string; description: string; children: ReactNode }) {
	return (
		<section className="space-y-4 py-7">
			<div>
				<h2 className="flex items-center gap-2 font-semibold">
					<span aria-hidden="true" className="grid size-6 place-items-center rounded-full bg-stone-900 text-xs font-semibold text-white">{number}</span>
					{title}
				</h2>
				<p className="mt-1 pl-8 text-sm text-stone-500">{description}</p>
			</div>
			{children}
		</section>
	);
}

interface LineRowProps {
	line: LineFields;
	index: number;
	errors: Record<string, string>;
	onChange(name: keyof Omit<LineFields, 'key' | 'flat'>): (value: string) => void;
	onFlatChange(flat: boolean): void;
	onRemove(): void;
}

function LineRow({ line, index, errors, onChange, onFlatChange, onRemove }: LineRowProps) {
	const n = index + 1;
	const path = (name: string) => `lineItems[${index}].${name}`;
	// ids like "lineItems0.type" are unique per row and valid in CSS selectors.
	const id = (name: string) => `lineItems${index}.${name}`;
	const error = (name: string) => errors[path(name)];
	const lineTotal = previewLineTotalCents(line.quantity, line.unitPrice, line.flat);
	const pricingModes = [
		{ flat: false, label: line.type === 'LABOR' ? 'Hourly' : 'Qty × price' },
		{ flat: true, label: 'Flat amount' },
	];

	const input = (name: 'description' | 'quantity' | 'unitPrice' | 'notes', label: string, extra: object = {}, className = '') => (
		<>
			<input
				type="text"
				id={id(name)}
				aria-label={`${label}, line ${n}`}
				value={line[name]}
				onChange={(e) => onChange(name)(e.target.value)}
				className={inputClass(Boolean(error(name)), (name === 'quantity' || name === 'unitPrice' ? 'px-2 text-right tabular-nums ' : '') + className)}
				{...errorProps(id(name), error(name))}
				{...extra}
			/>
			<FieldError id={`${id(name)}-error`} message={error(name)} />
		</>
	);

	return (
		<tr className="align-top">
			<td className="space-y-1.5 py-2 pr-1.5 pl-3">
				<div className="flex items-start gap-2">
					<div role="radiogroup" aria-label={`Type, line ${n}`} id={id('type')} {...errorProps(id('type'), error('type'))}
						className="inline-flex shrink-0 rounded-lg bg-stone-100 p-0.5 text-xs font-semibold">
						{LINE_ITEM_TYPES.map((type) => (
							<label key={type.value}
								className={'cursor-pointer rounded-md px-2.5 py-1.5 has-focus-visible:ring-2 has-focus-visible:ring-orange-500 ' +
									(line.type === type.value
										? 'bg-white shadow-sm ' + (type.value === 'LABOR' ? 'text-sky-700' : 'text-violet-700')
										: 'text-stone-500 hover:text-stone-800')}>
								<input type="radio" className="sr-only" name={id('type')} value={type.value}
									checked={line.type === type.value} onChange={() => onChange('type')(type.value)} />
								{type.label}
							</label>
						))}
					</div>
					<div className="min-w-0 flex-1">
						{input('description', 'Description', { maxLength: 300, required: true })}
					</div>
				</div>
				<FieldError id={`${id('type')}-error`} message={error('type')} />
				<div role="radiogroup" aria-label={`Pricing, line ${n}`}
					className="inline-flex rounded-lg bg-stone-100 p-0.5 text-xs font-semibold">
					{pricingModes.map((mode) => (
						<label key={mode.label}
							className={'cursor-pointer rounded-md px-2.5 py-1 has-focus-visible:ring-2 has-focus-visible:ring-orange-500 ' +
								(line.flat === mode.flat ? 'bg-white text-stone-900 shadow-sm' : 'text-stone-500 hover:text-stone-800')}>
							<input type="radio" className="sr-only" name={id('flat')} checked={line.flat === mode.flat}
								onChange={() => onFlatChange(mode.flat)} />
							{mode.label}
						</label>
					))}
				</div>
				{/* Notes sit under the description, so the table fits beside the summary. */}
				{input('notes', 'Notes', { maxLength: 1000, placeholder: 'Notes (optional)' }, 'py-1.5 text-xs text-stone-600')}
			</td>
			<td className="px-1.5 py-2">
				{line.flat
					? <span className="block py-2 text-right text-sm text-stone-400">—</span>
					: input('quantity', 'Quantity', { inputMode: 'decimal', placeholder: '1', required: true })}
			</td>
			<td className="px-1.5 py-2">{input('unitPrice', line.flat ? 'Amount in dollars' : 'Unit price in dollars', { inputMode: 'decimal', placeholder: '0.00', required: true })}</td>
			<td className="px-1.5 py-4 text-right text-sm font-medium tabular-nums">
				{lineTotal === null ? '' : formatMoney(lineTotal)}
			</td>
			<td className="py-2 pr-2">
				<button type="button" onClick={onRemove} aria-label={`Remove line ${n}`} title="Remove line"
					className="grid size-9 place-items-center rounded-lg text-stone-400 hover:bg-red-50 hover:text-red-700 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-600">
					<Trash2 aria-hidden="true" className="size-4" />
				</button>
			</td>
		</tr>
	);
}
