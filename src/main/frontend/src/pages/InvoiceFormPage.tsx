import { useEffect, useRef, useState, type FormEvent } from 'react';
import { Link, useNavigate, useParams } from 'react-router';
import { api, ApiError } from '../api';
import { CustomerPicker } from '../components/CustomerPicker';
import {
	Alert,
	Box,
	FieldError,
	LoadError,
	NotFoundPage,
	SelectField,
	TextField,
	errorProps,
	inputClass,
	PageHeader,
	pageColumn,
	primaryButton,
	secondaryButton,
	tableHead,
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
	// A new key starts over: the form and the pickers' lists are all fetched again.
	const [reloads, setReloads] = useState(0);
	return <InvoiceEditor key={reloads} onReload={() => setReloads(reloads + 1)} />;
}

function InvoiceEditor({ onReload }: { onReload(): void }) {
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
	// Set when the server rejected the save because something changed in the meantime.
	const [conflict, setConflict] = useState<ApiError | null>(null);
	const [saving, setSaving] = useState(false);
	const alertRef = useRef<HTMLDivElement>(null);
	const navigate = useNavigate();

	useEffect(() => {
		if (data) {
			setFields(toFields('form' in data ? data.form : data));
			setErrors({});
			setSaveError(null);
			setConflict(null);
		}
	}, [data]);

	useEffect(() => {
		if (saveError || conflict) {
			alertRef.current?.scrollIntoView({ block: 'center' });
		}
	}, [saveError, conflict]);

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
		setConflict(null);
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
			else if (e instanceof ApiError && e.status === 409) {
				setSaveError(null);
				setConflict(e);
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
			Save invoice
		</button>
	);

	return (
		<main className={pageColumn}>
			<PageHeader
				crumb={
					<>
						<Link to="/invoices" className="hover:text-ink hover:underline">Invoices</Link>
						{editing && formattedNumber && <> / <Link to={`/invoices/${id}`} className="hover:text-ink hover:underline">{formattedNumber}</Link></>}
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
				className="grid grid-cols-1 gap-5 lg:grid-cols-[minmax(0,1fr)_290px]">
				<div className="space-y-5">
					<div ref={alertRef} className="empty:hidden">
						{saveError && <Alert kind="error">{saveError}</Alert>}
						{conflict && (
							<Alert kind="error">
								<p className="font-semibold">{conflict.message}</p>
								<p>{conflict.detail}</p>
								<button type="button" onClick={onReload} className={secondaryButton + ' mt-3'}>
									Reload latest
								</button>
							</Alert>
						)}
					</div>

					<Box title="1. Customer" bodyClassName="space-y-4 p-4">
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
							<TextField id="customerPhone" label="Phone" type="tel" value={fields.customerPhone} onValueChange={set('customerPhone')} error={errors.customerPhone} maxLength={30} />
							<TextField id="customerEmail" label="Email" type="email" value={fields.customerEmail} onValueChange={set('customerEmail')} error={errors.customerEmail} maxLength={254} />
							<TextField id="customerAddress" label="Address" value={fields.customerAddress} onValueChange={set('customerAddress')} error={errors.customerAddress} maxLength={300} />
						</div>
					</Box>

					<Box title="2. Vehicle" aside="Plate and VIN appear on the printed invoice." bodyClassName="space-y-4 p-4">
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
						<div className="grid grid-cols-1 gap-4 sm:grid-cols-2 md:grid-cols-3">
							<VehicleFields fields={fields} errors={errors}
								onChange={(change) => setFields((current) => current && { ...current, ...change(current) })} />
							<TextField id="odometer" label="Odometer (miles)" inputMode="numeric" value={fields.odometer} onValueChange={set('odometer')} error={errors.odometer} />
							<TextField id="invoiceDate" label="Invoice date" type="date" value={fields.invoiceDate} onValueChange={set('invoiceDate')} error={errors.invoiceDate} required />
						</div>
					</Box>

					<Box title="3. Work performed" aside="Totals update as you type." bodyClassName="">
						<FieldError id="lineItems-error" message={errors.lineItems} />
						{/* Column names for wide screens; each input also has its own label. */}
						<div aria-hidden="true" className={tableHead + ' hidden gap-2 px-3 py-2 md:grid ' + LINE_COLUMNS}>
							<span className="font-semibold">Item</span>
							<span className="text-right font-semibold">Qty / hrs</span>
							<span className="text-right font-semibold">Unit price ($)</span>
							<span className="text-right font-semibold">Total</span>
							<span />
						</div>
						<ul>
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
						</ul>
						<div className="flex flex-wrap gap-2 border-t-2 border-ink bg-cream-light p-3">
							{LINE_ITEM_TYPES.map((type) => (
								<button key={type.value} type="button" onClick={() => addLine(type.value)} disabled={fields.lineItems.length >= MAX_LINE_ITEMS}
									className={secondaryButton + ' text-[15px]'}>
									+ Add {type.label.toLowerCase()}
								</button>
							))}
						</div>
					</Box>

					<Box title="4. Notes" aside="Shown on the invoice." bodyClassName="p-4">
						<label htmlFor="notes" className="sr-only">Notes</label>
						<textarea id="notes" name="notes" rows={3} maxLength={1000} value={fields.notes}
							onChange={(e) => set('notes')(e.target.value)}
							className={inputClass(Boolean(errors.notes))} {...errorProps('notes', errors.notes)} />
						<FieldError id="notes-error" message={errors.notes} />
					</Box>
				</div>

				<aside>
					<section className="border-2 border-ink bg-white shadow-block lg:sticky lg:top-6">
						<div className="bg-maroon px-5 py-4 text-white" aria-live="polite">
							<h2 className="font-display text-[15px] font-semibold uppercase tracking-widest text-maroon-light">Balance due</h2>
							<p className="font-display text-[40px] leading-none font-bold tabular-nums">{formatMoney(totals.balanceCents)}</p>
						</div>
						<div className="space-y-4 px-5 py-4">
							<dl className="space-y-2 text-[15px]" aria-live="polite">
								{hasParts && <div className="flex justify-between"><dt>Parts</dt><dd className="tabular-nums">{formatMoney(totals.partsCents)}</dd></div>}
								<div className="flex justify-between"><dt>Labor</dt><dd className="tabular-nums">{formatMoney(totals.laborCents)}</dd></div>
								<div className="flex justify-between border-t-2 border-ink pt-2 font-semibold"><dt>Total</dt><dd className="tabular-nums">{formatMoney(totals.totalCents)}</dd></div>
							</dl>
							<SelectField id="paymentMethod" label="Payment method" value={fields.paymentMethod} onValueChange={set('paymentMethod')} error={errors.paymentMethod}>
								<option value="">Not paid yet</option>
								{PAYMENT_METHODS.map((method) => (
									<option key={method.value} value={method.value}>{method.label}</option>
								))}
							</SelectField>
							<TextField id="amountPaid" label="Amount paid ($)" inputMode="decimal" placeholder="0.00" value={fields.amountPaid} onValueChange={set('amountPaid')} error={errors.amountPaid} />
							<div className="[&>button]:w-full">{saveButton}</div>
						</div>
					</section>
				</aside>
			</form>
		</main>
	);
}

/** Item, quantity, price, total and remove, shared by the header and every line on wide screens. */
const LINE_COLUMNS = 'md:grid-cols-[minmax(0,1fr)_5rem_6.5rem_6rem_2.5rem]';

/** A square segmented control made of radio buttons. */
function Segmented<T>({ label, name, options, value, onPick, soft = false }: {
	label: string;
	/** A quieter selected style, for the secondary choice on a line. */
	soft?: boolean;
	name: string;
	options: { value: T; label: string }[];
	value: T;
	onPick(value: T): void;
}) {
	return (
		<div role="radiogroup" aria-label={label} className="inline-flex shrink-0 border border-ink font-display text-sm font-semibold uppercase tracking-wider">
			{options.map((option) => (
				<label key={option.label}
					className={'cursor-pointer px-2.5 py-1 not-first:border-l not-first:border-ink has-focus-visible:ring-2 has-focus-visible:ring-gold has-focus-visible:ring-inset ' +
						(option.value === value ? (soft ? 'bg-cream text-ink' : 'bg-ink text-white') : 'bg-white text-muted hover:text-ink')}>
					<input type="radio" className="sr-only" name={name} checked={option.value === value} onChange={() => onPick(option.value)} />
					{option.label}
				</label>
			))}
		</div>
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
		<li className={'grid grid-cols-[1fr_1fr_auto_auto] items-start gap-2 border-t border-rule px-3 py-3 first:border-t-0 even:bg-cream-light ' + LINE_COLUMNS}>
			<div className="col-span-4 space-y-2 md:col-span-1">
				<div className="flex flex-wrap items-start gap-2" id={id('type')} {...errorProps(id('type'), error('type'))}>
					<Segmented label={`Type, line ${n}`} name={id('type')} options={LINE_ITEM_TYPES} value={line.type}
						onPick={(type) => onChange('type')(type)} />
					<Segmented soft label={`Pricing, line ${n}`} name={id('flat')} value={line.flat} onPick={onFlatChange}
						options={pricingModes.map((mode) => ({ value: mode.flat, label: mode.label }))} />
				</div>
				<FieldError id={`${id('type')}-error`} message={error('type')} />
				{input('description', 'Description', { maxLength: 300, required: true, placeholder: 'Description' })}
				{input('notes', 'Notes', { maxLength: 1000, placeholder: 'Notes (optional)' }, 'py-1.5 text-sm')}
			</div>
			<div>
				<span aria-hidden="true" className="mb-1 block font-display text-xs font-semibold uppercase tracking-wider text-muted md:hidden">Qty / hrs</span>
				{line.flat
					? <span className="block py-2 text-right text-muted">—</span>
					: input('quantity', 'Quantity', { inputMode: 'decimal', placeholder: '1', required: true })}
			</div>
			<div>
				<span aria-hidden="true" className="mb-1 block font-display text-xs font-semibold uppercase tracking-wider text-muted md:hidden">{line.flat ? 'Amount ($)' : 'Unit price ($)'}</span>
				{input('unitPrice', line.flat ? 'Amount in dollars' : 'Unit price in dollars', { inputMode: 'decimal', placeholder: '0.00', required: true })}
			</div>
			<div className="min-w-[5rem] text-right">
				<span aria-hidden="true" className="mb-1 block font-display text-xs font-semibold uppercase tracking-wider text-muted md:hidden">Total</span>
				<span className="block py-2 font-semibold tabular-nums">{lineTotal === null ? '' : formatMoney(lineTotal)}</span>
			</div>
			<div className="self-end md:self-start">
				<button type="button" onClick={onRemove} aria-label={`Remove line ${n}`} title="Remove line"
					className="grid size-10 place-items-center border border-transparent text-xl leading-none text-muted hover:border-red-800 hover:bg-red-50 hover:text-red-800 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-700">
					<span aria-hidden="true">×</span>
				</button>
			</div>
		</li>
	);
}
