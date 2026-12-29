import { describe, expect, it } from 'vitest';
import { blankLine, clearVehicle, newCustomer, pickCustomer, pickVehicle, previewTotals, toFields, toPayload } from './invoiceForm';
import type { InvoiceFormJson } from './types';

const saved: InvoiceFormJson = {
	customerId: 3,
	vehicleId: 7,
	version: 4,
	customerVersion: 2,
	vehicleVersion: 1,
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
		{ type: 'PART', description: 'Front bumper cover', quantity: 2, flat: false, unitPrice: 45.5, notes: null },
		{ type: 'LABOR', description: 'Body work', quantity: 1, flat: false, unitPrice: 85, notes: 'Paint match' },
	],
};

const flatSaved: InvoiceFormJson = {
	...saved,
	amountPaid: null,
	lineItems: [
		{ type: 'LABOR', description: 'Body repair', quantity: null, flat: true, unitPrice: 427, notes: null },
		{ type: 'PART', description: 'Trim kit', quantity: null, flat: true, unitPrice: 35, notes: null },
	],
};

describe('blankLine', () => {
	it('starts a line of the given type priced by quantity', () => {
		expect(blankLine('LABOR')).toMatchObject({ type: 'LABOR', quantity: '1', flat: false, unitPrice: '' });
		expect(blankLine('PART').type).toBe('PART');
	});
});

describe('toFields', () => {
	it('reads a flat line with an empty quantity', () => {
		expect(toFields(flatSaved).lineItems[0]).toMatchObject({ flat: true, quantity: '', unitPrice: '427.00' });
	});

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
	it('sends no quantity for a flat line, even if one was typed', () => {
		const fields = toFields(flatSaved);
		fields.lineItems[0].quantity = '3';
		expect(toPayload(fields).lineItems[0]).toMatchObject({ flat: true, quantity: null, unitPrice: '427.00' });
	});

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
			flat: false,
			unitPrice: '45.50',
			notes: '',
		});
	});
});

describe('customer and vehicle ids', () => {
	const customer = { id: 9, name: 'Sam Rivera', phone: null, email: 'sam@example.com', address: null, vehicleCount: 1, version: 5 };

	it('are carried from the saved form into the payload', () => {
		expect(toPayload(toFields(saved))).toMatchObject({ customerId: 3, vehicleId: 7 });
		expect(toPayload(toFields({ ...saved, customerId: null, vehicleId: null }))).toMatchObject({ customerId: null, vehicleId: null });
	});

	it('drop the saved vehicle when another customer is picked', () => {
		expect(pickCustomer(toFields(saved), customer)).toMatchObject({
			customerId: 9, customerName: 'Sam Rivera', customerPhone: '', vehicleId: null, vehicleMake: '', vehicleModel: '',
		});
	});

	it('keep details typed for a new vehicle when a customer is picked', () => {
		const typed = { ...toFields(saved), customerId: null, vehicleId: null };
		expect(pickCustomer(typed, customer)).toMatchObject({ customerId: 9, vehicleId: null, vehicleMake: 'Honda' });
	});

	it('follow the picked vehicle and are cleared with it', () => {
		const picked = pickVehicle(toFields(saved), {
			id: 8, year: null, make: 'Ford', model: null, trim: null, plate: 'ABC', vin: null, description: 'Ford', version: 6,
		});
		expect(picked).toMatchObject({ vehicleId: 8, vehicleYear: '', vehicleMake: 'Ford', vehiclePlate: 'ABC' });
		expect(clearVehicle(picked)).toMatchObject({ customerId: 3, vehicleId: null, vehicleMake: '' });
		expect(newCustomer(picked)).toMatchObject({ customerId: null, vehicleId: null, customerName: '', odometer: '' });
	});
});

describe('record versions', () => {
	const customer = { id: 9, name: 'Sam Rivera', phone: null, email: null, address: null, vehicleCount: 1, version: 5 };
	const vehicle = { id: 8, year: null, make: 'Ford', model: null, trim: null, plate: null, vin: null, description: 'Ford', version: 6 };

	it('are carried from the saved form into the payload', () => {
		expect(toPayload(toFields(saved))).toMatchObject({ version: 4, customerVersion: 2, vehicleVersion: 1 });
	});

	it('are taken from a picked customer and vehicle, keeping the invoice\'s own', () => {
		const picked = pickVehicle(pickCustomer(toFields(saved), customer), vehicle);
		expect(toPayload(picked)).toMatchObject({ version: 4, customerVersion: 5, vehicleVersion: 6 });
	});

	it('drop the vehicle\'s when another customer is picked', () => {
		expect(pickCustomer(toFields(saved), customer)).toMatchObject({ customerVersion: 5, vehicleVersion: null });
	});

	it('are cleared with a new customer, a new vehicle or none', () => {
		expect(clearVehicle(toFields(saved))).toMatchObject({ version: 4, customerVersion: 2, vehicleVersion: null });
		expect(newCustomer(toFields(saved))).toMatchObject({ version: 4, customerVersion: null, vehicleVersion: null });
	});
});

describe('previewTotals', () => {
	it('counts a flat line as its amount', () => {
		expect(previewTotals(toFields(flatSaved))).toMatchObject({ laborCents: 42700, partsCents: 3500, totalCents: 46200 });
	});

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
		const fields = { ...toFields(saved), lineItems: [blankLine('PART')], amountPaid: '' };
		expect(previewTotals(fields).totalCents).toBe(0);
	});
});
