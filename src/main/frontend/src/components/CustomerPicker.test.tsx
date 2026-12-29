import { cleanup, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { useState } from 'react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { api, ApiError } from '../api';
import { newCustomer, pickCustomer, type InvoiceFields } from '../invoiceForm';
import type { CustomerSearchResult } from '../types';
import { CustomerPicker } from './CustomerPicker';

const customers: CustomerSearchResult[] = [
	{ id: 1, name: 'Maria Gonzalez', phone: '555-0187', email: null, address: '802 Elm St', vehicleCount: 1, version: 0 },
	{ id: 2, name: 'Mario Rossi', phone: null, email: 'mario@example.com', address: null, vehicleCount: 2, version: 0 },
];

const blank = {
	customerId: null, vehicleId: null, customerName: '', customerPhone: '', customerEmail: '', customerAddress: '',
} as InvoiceFields;

let latest: InvoiceFields;
let submitted: boolean;

function Form({ start = blank }: { start?: InvoiceFields }) {
	const [fields, setFields] = useState(start);
	latest = fields;
	return (
		<form onSubmit={(event) => { event.preventDefault(); submitted = true; }}>
			<CustomerPicker selectedName={fields.customerId === null ? null : fields.customerName}
				onPick={(customer) => setFields((current) => pickCustomer(current, customer))}
				onNew={() => setFields(newCustomer)} />
			<button type="submit">Save</button>
		</form>
	);
}

const search = () => screen.getByRole<HTMLInputElement>('combobox');

describe('CustomerPicker', () => {
	beforeEach(() => {
		submitted = false;
		vi.spyOn(api, 'get').mockImplementation(async (path) => {
			if (path === '/api/customers?q=mar') {
				return customers as never;
			}
			if (path === '/api/customers?q=zzz') {
				return [] as never;
			}
			throw new ApiError(500, 'Server error');
		});
	});

	afterEach(() => {
		cleanup();
		vi.restoreAllMocks();
	});

	it('searches once typing pauses and lists the matches', async () => {
		render(<Form />);
		await userEvent.type(search(), 'mar');
		const options = await screen.findAllByRole('option');
		expect(options.map((option) => option.textContent)).toEqual([
			'Maria Gonzalez555-0187 · 1 vehicle',
			'Mario Rossimario@example.com · 2 vehicles',
		]);
		expect(search().getAttribute('aria-expanded')).toBe('true');
		expect(api.get).toHaveBeenCalledExactlyOnceWith('/api/customers?q=mar');
	});

	it('picks a customer with the keyboard without submitting the form', async () => {
		render(<Form />);
		await userEvent.type(search(), 'mar');
		await screen.findAllByRole('option');
		await userEvent.keyboard('{ArrowDown}{ArrowDown}{ArrowUp}{ArrowDown}');
		expect(search().getAttribute('aria-activedescendant')).toBe('customer-option-2');
		await userEvent.keyboard('{Enter}');
		expect(latest).toMatchObject({ customerId: 2, customerName: 'Mario Rossi', customerPhone: '', customerEmail: 'mario@example.com' });
		expect(screen.getByText('Mario Rossi')).toBeTruthy();
		expect(document.activeElement).toBe(screen.getByRole('button', { name: 'New customer' }));
		expect(submitted).toBe(false);
	});

	it('picks a customer with the mouse', async () => {
		render(<Form />);
		await userEvent.type(search(), 'mar');
		await userEvent.click(await screen.findByRole('option', { name: /Maria Gonzalez/ }));
		expect(latest).toMatchObject({ customerId: 1, customerAddress: '802 Elm St' });
	});

	it('closes the list on Escape and clears the text on a second one', async () => {
		render(<Form />);
		await userEvent.type(search(), 'mar');
		await screen.findAllByRole('option');
		await userEvent.keyboard('{Escape}');
		expect(screen.queryByRole('option')).toBeNull();
		expect(search().value).toBe('mar');
		await userEvent.keyboard('{Escape}');
		expect(search().value).toBe('');
	});

	it('says when nothing matches and when the search fails', async () => {
		render(<Form />);
		await userEvent.type(search(), 'zzz');
		await screen.findByText(/No matching customers/);
		await userEvent.clear(search());
		await userEvent.type(search(), 'broken');
		await screen.findByText(/Could not search customers/);
	});

	it('clears the ids and details for a new customer', async () => {
		render(<Form start={{ ...blank, customerId: 1, vehicleId: 7, customerName: 'Maria Gonzalez', vehicleMake: 'Honda' }} />);
		await userEvent.click(screen.getByRole('button', { name: 'New customer' }));
		expect(latest).toMatchObject({ customerId: null, vehicleId: null, customerName: '', vehicleMake: '' });
		await waitFor(() => expect(document.activeElement).toBe(search()));
	});
});
