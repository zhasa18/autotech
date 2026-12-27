import { describe, expect, it } from 'vitest';
import { blankLine, previewTotals, toFields, toPayload } from './invoiceForm';
import type { InvoiceFormJson } from './types';

const saved: InvoiceFormJson = {
	customerName: 'Jordan Example',
	customerPhone: null,
	customerEmail: null,
	customerAddress: null,
	vehicleYear: 2015,
	vehicleMake: 'Honda',
	vehicleModel: 'Accord',
	vehicleTrim: null,
	vehiclePlate: null,
	vehicleVin: null,
	invoiceDate: '2026-03-10',
	odometer: null,
	paymentMethod: 'CARD',
	amountPaid: 20,
	notes: null,
	lineItems: [
		{ type: 'PART', description: 'Front bumper cover', quantity: 2, unitPrice: 45.5, notes: null },
		{ type: 'LABOR', description: 'Body work', quantity: 1, unitPrice: 85, notes: 'Paint match' },
	],
};

describe('toFields', () => {
	it('turns nulls into empty text and shows money with two decimals', () => {
		const fields = toFields(saved);
		expect(fields.customerPhone).toBe('');
		expect(fields.vehicleYear).toBe('2015');
		expect(fields.amountPaid).toBe('20.00');
		expect(fields.lineItems[0].unitPrice).toBe('45.50');
		expect(fields.lineItems[1].notes).toBe('Paint match');
	});

	it('gives every line its own key', () => {
		const [first, second] = toFields(saved).lineItems;
		expect(first.key).not.toBe(second.key);
	});
});

describe('toPayload', () => {
	it('sends blank optional values as null and numbers as the typed text', () => {
		const fields = { ...toFields(saved), odometer: ' ', amountPaid: '20.50', paymentMethod: '' as const };
		const payload = toPayload(fields);
		expect(payload.odometer).toBeNull();
		expect(payload.amountPaid).toBe('20.50');
		expect(payload.paymentMethod).toBeNull();
		expect(payload.lineItems[0]).toEqual({
			type: 'PART',
			description: 'Front bumper cover',
			quantity: '2',
			unitPrice: '45.50',
			notes: '',
		});
	});
});

describe('previewTotals', () => {
	it('adds parts and labor and subtracts the amount paid', () => {
		expect(previewTotals(toFields(saved))).toEqual({
			partsCents: 9100,
			laborCents: 8500,
			totalCents: 17600,
			amountPaidCents: 2000,
			balanceCents: 15600,
		});
	});

	it('counts a row that is still being typed as zero', () => {
		const fields = { ...toFields(saved), lineItems: [blankLine()], amountPaid: '' };
		expect(previewTotals(fields).totalCents).toBe(0);
	});
});
