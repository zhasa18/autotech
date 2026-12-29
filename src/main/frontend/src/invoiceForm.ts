// Converts between the invoice JSON the API uses and the all-text state the form edits.
// Inputs hold exactly what was typed; the server validates and converts on save.
import { parseAmount, previewLineTotalCents } from './money';
import type {
	CustomerSearchResult,
	CustomerVehicle,
	InvoiceFormJson,
	LineItemFormJson,
	LineItemType,
	PaymentMethod,
} from './types';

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
	/** The saved customer and vehicle picked on the form; null means a new one. */
	customerId: number | null;
	vehicleId: number | null;
	/** Versions of the invoice and the picked records, sent back unchanged. */
	version: number | null;
	customerVersion: number | null;
	vehicleVersion: number | null;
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
		customerId: json.customerId,
		vehicleId: json.vehicleId,
		version: json.version,
		customerVersion: json.customerVersion,
		vehicleVersion: json.vehicleVersion,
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
		customerId: fields.customerId,
		vehicleId: fields.vehicleId,
		version: fields.version,
		customerVersion: fields.customerVersion,
		vehicleVersion: fields.vehicleVersion,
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

const noVehicle = {
	vehicleId: null,
	vehicleVersion: null,
	vehicleYear: '',
	vehicleMake: '',
	vehicleModel: '',
	vehicleTrim: '',
	vehiclePlate: '',
	vehicleVin: '',
};

/**
 * Fills in a saved customer. A saved vehicle belongs to the previous customer, so it is
 * cleared; details typed for a new vehicle stay.
 */
export function pickCustomer(fields: InvoiceFields, customer: CustomerSearchResult): InvoiceFields {
	return {
		...fields,
		...(fields.vehicleId === null ? {} : noVehicle),
		customerId: customer.id,
		customerVersion: customer.version,
		customerName: customer.name,
		customerPhone: text(customer.phone),
		customerEmail: text(customer.email),
		customerAddress: text(customer.address),
	};
}

export function newCustomer(fields: InvoiceFields): InvoiceFields {
	return {
		...fields,
		...noVehicle,
		customerId: null,
		customerVersion: null,
		customerName: '',
		customerPhone: '',
		customerEmail: '',
		customerAddress: '',
	};
}

export function pickVehicle(fields: InvoiceFields, vehicle: CustomerVehicle): InvoiceFields {
	return {
		...fields,
		vehicleId: vehicle.id,
		vehicleVersion: vehicle.version,
		vehicleYear: text(vehicle.year),
		vehicleMake: text(vehicle.make),
		vehicleModel: text(vehicle.model),
		vehicleTrim: text(vehicle.trim),
		vehiclePlate: text(vehicle.plate),
		vehicleVin: text(vehicle.vin),
	};
}

/** Clears the vehicle, whether the next one typed is new or there is none. */
export function clearVehicle(fields: InvoiceFields): InvoiceFields {
	return { ...fields, ...noVehicle };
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
