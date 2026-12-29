// Converts between the invoice JSON the API uses and the all-text state the form edits.
// Inputs hold exactly what was typed; the server validates and converts on save.
import { parseAmount, previewLineTotalCents } from './money';
import type { InvoiceFormJson, LineItemFormJson, LineItemType, PaymentMethod } from './types';

export const MAX_LINE_ITEMS = 100;

export interface LineFields {
	/** Stable React key, so removing a row doesn't shift what is typed in the others. */
	key: number;
	type: LineItemType | '';
	description: string;
	quantity: string;
	/** A flat line charges unitPrice as the whole amount; quantity is not sent. */
	flat: boolean;
	unitPrice: string;
	notes: string;
}

export interface InvoiceFields {
	customerName: string;
	customerPhone: string;
	customerEmail: string;
	customerAddress: string;
	vehicleYear: string;
	vehicleMake: string;
	vehicleModel: string;
	vehicleTrim: string;
	vehiclePlate: string;
	vehicleVin: string;
	invoiceDate: string;
	odometer: string;
	paymentMethod: PaymentMethod | '';
	amountPaid: string;
	notes: string;
	lineItems: LineFields[];
}

let nextKey = 1;

export function blankLine(type: LineItemType): LineFields {
	return { key: nextKey++, type, description: '', quantity: '1', flat: false, unitPrice: '', notes: '' };
}

const text = (value: string | number | null | undefined) => (value === null || value === undefined ? '' : String(value));

// JSON numbers lose trailing zeros (45.50 arrives as 45.5), so show money with 2 places.
const dollars = (value: string | number | null) => (value === null || value === '' ? '' : Number(value).toFixed(2));

export function toFields(json: InvoiceFormJson): InvoiceFields {
	return {
		customerName: text(json.customerName),
		customerPhone: text(json.customerPhone),
		customerEmail: text(json.customerEmail),
		customerAddress: text(json.customerAddress),
		vehicleYear: text(json.vehicleYear),
		vehicleMake: text(json.vehicleMake),
		vehicleModel: text(json.vehicleModel),
		vehicleTrim: text(json.vehicleTrim),
		vehiclePlate: text(json.vehiclePlate),
		vehicleVin: text(json.vehicleVin),
		invoiceDate: text(json.invoiceDate),
		odometer: text(json.odometer),
		paymentMethod: json.paymentMethod ?? '',
		amountPaid: dollars(json.amountPaid),
		notes: text(json.notes),
		lineItems: json.lineItems.map((line) => ({
			key: nextKey++,
			type: line.type ?? '',
			description: text(line.description),
			quantity: text(line.quantity),
			flat: line.flat,
			unitPrice: dollars(line.unitPrice),
			notes: text(line.notes),
		})),
	};
}

// Blank optional fields are sent as null. Numbers are sent as the typed text so no
// precision is lost; Spring reads "45.50" into a BigDecimal.
const orNull = (value: string) => (value.trim() === '' ? null : value.trim());

export function toPayload(fields: InvoiceFields): InvoiceFormJson {
	return {
		customerName: fields.customerName,
		customerPhone: fields.customerPhone,
		customerEmail: orNull(fields.customerEmail),
		customerAddress: fields.customerAddress,
		vehicleYear: orNull(fields.vehicleYear),
		vehicleMake: fields.vehicleMake,
		vehicleModel: fields.vehicleModel,
		vehicleTrim: fields.vehicleTrim,
		vehiclePlate: fields.vehiclePlate,
		vehicleVin: fields.vehicleVin,
		invoiceDate: orNull(fields.invoiceDate),
		odometer: orNull(fields.odometer),
		paymentMethod: fields.paymentMethod === '' ? null : fields.paymentMethod,
		amountPaid: orNull(fields.amountPaid),
		notes: fields.notes,
		lineItems: fields.lineItems.map(
			(line): LineItemFormJson => ({
				type: line.type === '' ? null : line.type,
				description: line.description,
				quantity: line.flat ? null : orNull(line.quantity),
				flat: line.flat,
				unitPrice: orNull(line.unitPrice),
				notes: line.notes,
			}),
		),
	};
}

export interface PreviewTotals {
	partsCents: number;
	laborCents: number;
	totalCents: number;
	amountPaidCents: number;
	balanceCents: number;
}

/** Running totals shown while typing; rows with a number not typed yet count as zero. */
export function previewTotals(fields: InvoiceFields): PreviewTotals {
	let partsCents = 0;
	let laborCents = 0;
	for (const line of fields.lineItems) {
		const cents = previewLineTotalCents(line.quantity, line.unitPrice, line.flat) ?? 0;
		if (line.type === 'LABOR') {
			laborCents += cents;
		}
		else {
			partsCents += cents;
		}
	}
	const totalCents = partsCents + laborCents;
	const amountPaidCents = Math.round((parseAmount(fields.amountPaid) ?? 0) * 100);
	return { partsCents, laborCents, totalCents, amountPaidCents, balanceCents: totalCents - amountPaidCents };
}
