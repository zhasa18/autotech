// Shapes of the JSON the Spring Boot API sends and accepts. Keep these in step with the
// Java records and form classes named in each comment.

export type LineItemType = 'PART' | 'LABOR';
export type PaymentMethod = 'CASH' | 'CARD' | 'CHECK' | 'OTHER';

export const LINE_ITEM_TYPES: { value: LineItemType; label: string }[] = [
	{ value: 'PART', label: 'Part' },
	{ value: 'LABOR', label: 'Labor' },
];

export const PAYMENT_METHODS: { value: PaymentMethod; label: string }[] = [
	{ value: 'CASH', label: 'Cash' },
	{ value: 'CARD', label: 'Card' },
	{ value: 'CHECK', label: 'Check' },
	{ value: 'OTHER', label: 'Other' },
];

/** PageResponse.java */
export interface Page<T> {
	content: T[];
	page: number;
	totalPages: number;
	totalElements: number;
}

/** InvoiceSummary.java */
export interface InvoiceSummary {
	id: number;
	formattedNumber: string;
	invoiceDate: string;
	customerName: string;
	vehicleDescription: string | null;
	totalCents: number;
	balanceCents: number;
}

/** LineItemView.java */
export interface LineItemView {
	type: LineItemType;
	typeLabel: string;
	description: string;
	/** Null for a flat line. */
	quantity: string | null;
	flat: boolean;
	unitPriceCents: number;
	lineTotalCents: number;
	notes: string | null;
}

/** InvoiceTotals.java */
export interface InvoiceTotals {
	partsCents: number;
	laborCents: number;
	totalCents: number;
	amountPaidCents: number;
	balanceCents: number;
}

/** InvoiceView.java */
export interface InvoiceView {
	id: number;
	invoiceNumber: number;
	formattedNumber: string;
	invoiceDate: string;
	customerName: string;
	customerPhone: string | null;
	customerEmail: string | null;
	customerAddress: string | null;
	vehicleYear: number | null;
	vehicleMake: string | null;
	vehicleModel: string | null;
	vehicleTrim: string | null;
	vehiclePlate: string | null;
	vehicleVin: string | null;
	odometer: number | null;
	paymentMethodLabel: string | null;
	notes: string | null;
	lineItems: LineItemView[];
	totals: InvoiceTotals;
}

/** ShopSettingsView.java */
export interface ShopSettingsView {
	name: string | null;
	tagline: string | null;
	address: string | null;
	phone: string | null;
	configured: boolean;
}

/** PrintPage.java and PrintRow.java; item is null for blank padding rows. */
export interface PrintPage {
	pageNumber: number;
	pageCount: number;
	rows: { number: number; item: LineItemView | null }[];
	first: boolean;
	last: boolean;
}

/** InvoiceApiController.PrintResponse */
export interface PrintResponse {
	invoice: InvoiceView;
	pages: PrintPage[];
	shop: ShopSettingsView;
}

/** LineItemForm.java as JSON. Numbers may arrive as numbers and are sent back as strings. */
export interface LineItemFormJson {
	type: LineItemType | null;
	description: string | null;
	quantity: number | string | null;
	flat: boolean;
	unitPrice: number | string | null;
	notes: string | null;
}

/** InvoiceForm.java as JSON. */
export interface InvoiceFormJson {
	/** The saved customer and vehicle picked on the form; null means a new one. */
	customerId: number | null;
	vehicleId: number | null;
	/** As loaded, so a stale save is rejected; the invoice's is null for a new one. */
	version: number | null;
	customerVersion: number | null;
	vehicleVersion: number | null;
	customerName: string | null;
	customerPhone: string | null;
	customerEmail: string | null;
	customerAddress: string | null;
	vehicleYear: number | string | null;
	vehicleMake: string | null;
	vehicleModel: string | null;
	vehicleTrim: string | null;
	vehiclePlate: string | null;
	vehicleVin: string | null;
	invoiceDate: string | null;
	odometer: number | string | null;
	paymentMethod: PaymentMethod | null;
	amountPaid: number | string | null;
	notes: string | null;
	lineItems: LineItemFormJson[];
}

/** CustomerSearchResult.java */
export interface CustomerSearchResult {
	id: number;
	name: string;
	phone: string | null;
	email: string | null;
	address: string | null;
	vehicleCount: number;
	version: number;
}

/** CustomerVehicle.java */
export interface CustomerVehicle {
	id: number;
	year: number | null;
	make: string | null;
	model: string | null;
	trim: string | null;
	plate: string | null;
	vin: string | null;
	description: string | null;
	version: number;
}

/** VinDetails.java */
export interface VinDetails {
	year: number | null;
	make: string | null;
	model: string | null;
	trim: string | null;
}

/** ShopSettingsForm.java */
export interface ShopSettingsForm {
	name: string | null;
	tagline: string | null;
	address: string | null;
	phone: string | null;
}
