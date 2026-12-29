import { cleanup, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { api, ApiError } from '../api';
import type { InvoiceFormJson } from '../types';
import InvoiceFormPage from './InvoiceFormPage';

const saved: InvoiceFormJson = {
	customerId: null, vehicleId: null, version: 0, customerVersion: null, vehicleVersion: null,
	customerName: 'Jordan Example', customerPhone: null, customerEmail: null, customerAddress: null,
	vehicleYear: null, vehicleMake: null, vehicleModel: null, vehicleTrim: null, vehiclePlate: null, vehicleVin: null,
	invoiceDate: '2026-03-10', odometer: null, paymentMethod: null, amountPaid: null, notes: null,
	lineItems: [{ type: 'LABOR', description: 'Body work', quantity: 1, flat: false, unitPrice: 85, notes: null }],
};

const name = () => screen.getByLabelText<HTMLInputElement>('Name');

describe('InvoiceFormPage', () => {
	let latest: InvoiceFormJson;

	beforeEach(() => {
		// jsdom has no layout, so no scrolling.
		Element.prototype.scrollIntoView = vi.fn();
		latest = saved;
		vi.spyOn(api, 'get').mockImplementation(async (path) =>
			(path === '/api/invoices/7/form' ? { formattedNumber: 'INV-1001', form: latest } : []) as never);
		vi.spyOn(api, 'put').mockRejectedValue(
			new ApiError(409, 'This invoice was changed by someone else', {}, 'It changed after you opened it.'));
	});

	afterEach(() => {
		cleanup();
		vi.restoreAllMocks();
	});

	it('keeps the typed input after a stale save until the latest version is asked for', async () => {
		render(
			<MemoryRouter initialEntries={['/invoices/7/edit']}>
				<Routes>
					<Route path="/invoices/:id/edit" element={<InvoiceFormPage />} />
				</Routes>
			</MemoryRouter>,
		);
		await screen.findByLabelText('Name');
		await userEvent.clear(name());
		await userEvent.type(name(), 'My edit');
		await userEvent.click(screen.getAllByRole('button', { name: 'Save invoice' })[0]);

		const alert = await screen.findByRole('alert');
		expect(alert.textContent).toContain('This invoice was changed by someone else');
		expect(alert.textContent).toContain('It changed after you opened it.');
		expect(name().value).toBe('My edit');

		latest = { ...saved, version: 1, customerName: 'Their edit' };
		await userEvent.click(screen.getByRole('button', { name: 'Reload latest' }));
		expect(await screen.findByDisplayValue('Their edit')).toBeTruthy();
		expect(screen.queryByRole('alert')).toBeNull();
	});
});
