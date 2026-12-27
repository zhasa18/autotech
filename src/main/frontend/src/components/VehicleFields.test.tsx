import { cleanup, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { useState } from 'react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { api, ApiError } from '../api';
import type { InvoiceFields } from '../invoiceForm';
import { VehicleFields } from './VehicleFields';

const blank = {
	vehicleYear: '', vehicleMake: '', vehicleModel: '', vehicleTrim: '', vehiclePlate: '', vehicleVin: '',
} as InvoiceFields;

const VIN = '1HGCM82633A004352';

let responses: Record<string, unknown>;

function Form({ start }: { start: Partial<InvoiceFields> }) {
	const [fields, setFields] = useState({ ...blank, ...start });
	return <VehicleFields fields={fields} errors={{}} onChange={(change) => setFields((current) => ({ ...current, ...change(current) }))} />;
}

const input = (label: string) => screen.getByLabelText<HTMLInputElement>(label);
const options = (id: string) => [...document.querySelectorAll<HTMLOptionElement>(`#${id} option`)].map((option) => option.value);

describe('VehicleFields', () => {
	beforeEach(() => {
		responses = {
			'/api/vehicle-catalog/makes': ['Honda', 'Toyota'],
			'/api/vehicle-catalog/models?make=Honda&year=2015': ['Accord', 'Civic'],
			'/api/vehicle-catalog/models?make=Honda': ['Accord', 'Civic', 'Prelude'],
			'/api/vehicle-catalog/models?make=Toyota&year=2015': ['Camry'],
			[`/api/vehicle-catalog/vins/${VIN}`]: { year: 2003, make: 'Honda', model: 'Accord', trim: 'EX-V6' },
		};
		vi.spyOn(api, 'get').mockImplementation(async (path) => {
			if (!(path in responses)) {
				throw new ApiError(502, 'Bad Gateway');
			}
			return responses[path] as never;
		});
	});

	afterEach(() => {
		cleanup();
		vi.restoreAllMocks();
	});

	it('offers the models of the chosen year and make', async () => {
		render(<Form start={{ vehicleYear: '2015' }} />);
		await waitFor(() => expect(options('vehicle-makes')).toEqual(['Honda', 'Toyota']));
		await userEvent.type(input('Make'), 'honda');
		await waitFor(() => expect(options('vehicle-models')).toEqual(['Accord', 'Civic']));
	});

	it('clears the model and trim when switching to another make', async () => {
		render(<Form start={{ vehicleYear: '2015', vehicleMake: 'Honda', vehicleModel: 'Civic', vehicleTrim: 'EX' }} />);
		await waitFor(() => expect(options('vehicle-models')).toContain('Civic'));
		await userEvent.clear(input('Make'));
		await userEvent.type(input('Make'), 'Toyota');
		expect(input('Model').value).toBe('');
		expect(input('Trim (optional)').value).toBe('');
	});

	it('keeps the model when a misspelled make is corrected', async () => {
		render(<Form start={{ vehicleMake: 'Hnda', vehicleModel: 'Civic' }} />);
		await waitFor(() => expect(options('vehicle-makes')).toContain('Honda'));
		await userEvent.clear(input('Make'));
		await userEvent.type(input('Make'), 'Honda');
		expect(input('Model').value).toBe('Civic');
	});

	it('leaves typed details alone when the VIN lookup fails', async () => {
		delete responses[`/api/vehicle-catalog/vins/${VIN}`];
		render(<Form start={{ vehicleModel: 'Civic' }} />);
		await userEvent.type(input('VIN'), VIN);
		await userEvent.type(input('Model'), ' Si');
		expect(input('VIN').value).toBe(VIN);
		expect(input('Model').value).toBe('Civic Si');
	});

	it('fills blank details from a full VIN and keeps typed ones', async () => {
		render(<Form start={{ vehicleModel: 'Accord Coupe' }} />);
		await userEvent.type(input('VIN'), VIN);
		await waitFor(() => expect(input('Trim (optional)').value).toBe('EX-V6'));
		expect(input('Year').value).toBe('2003');
		expect(input('Make').value).toBe('Honda');
		expect(input('Model').value).toBe('Accord Coupe');
	});

	it('changes nothing and says so when the VIN is for another car', async () => {
		render(<Form start={{ vehicleYear: '2015', vehicleMake: 'Honda' }} />);
		await userEvent.type(input('VIN'), VIN);
		await screen.findByText(/This VIN is for a 2003 Honda Accord/);
		expect(input('Trim (optional)').value).toBe('');
		expect(input('Year').value).toBe('2015');
	});
});
