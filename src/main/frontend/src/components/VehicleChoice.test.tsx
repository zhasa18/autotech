import { cleanup, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { useState } from 'react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { api } from '../api';
import { clearVehicle, pickVehicle, type InvoiceFields } from '../invoiceForm';
import type { CustomerVehicle } from '../types';
import { VehicleChoice } from './VehicleChoice';

const civic: CustomerVehicle = {
	id: 7, year: 2018, make: 'Honda', model: 'Civic', trim: null, plate: 'LKT4821', vin: null, description: '2018 Honda Civic', version: 0,
};

const blank = {
	customerId: 1, vehicleId: null, vehicleYear: '', vehicleMake: '', vehicleModel: '', vehicleTrim: '', vehiclePlate: '',
	vehicleVin: '',
} as InvoiceFields;

let latest: InvoiceFields;

function Form() {
	const [fields, setFields] = useState(blank);
	latest = fields;
	return (
		<VehicleChoice customerId={1} fields={fields} onPick={(vehicle) => setFields((current) => pickVehicle(current, vehicle))}
			onClear={() => setFields(clearVehicle)} />
	);
}

const select = () => screen.getByLabelText<HTMLSelectElement>("Customer's vehicles");

describe('VehicleChoice', () => {
	beforeEach(() => {
		vi.spyOn(api, 'get').mockResolvedValue([civic] as never);
	});

	afterEach(() => {
		cleanup();
		vi.restoreAllMocks();
	});

	it('fills the fields from a saved vehicle and clears them for a new one or none', async () => {
		render(<Form />);
		await screen.findByRole('option', { name: '2018 Honda Civic · LKT4821' });
		expect(select().value).toBe('none');

		await userEvent.selectOptions(select(), '7');
		expect(latest).toMatchObject({ vehicleId: 7, vehicleYear: '2018', vehicleMake: 'Honda', vehiclePlate: 'LKT4821' });

		await userEvent.selectOptions(select(), 'new');
		expect(latest).toMatchObject({ vehicleId: null, vehicleMake: '', vehiclePlate: '' });
		expect(select().value).toBe('new');

		await userEvent.selectOptions(select(), 'none');
		expect(select().value).toBe('none');
	});
});
