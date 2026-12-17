import { cleanup, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { NavBar } from './NavBar';

const signOut = vi.fn();
vi.mock('../auth', () => ({
	useAuth: () => ({ username: 'staff', signedOut: false, signIn: vi.fn(), signOut }),
}));

function renderAt(path: string) {
	render(
		<MemoryRouter initialEntries={[path]}>
			<NavBar />
		</MemoryRouter>,
	);
}

function current() {
	return screen
		.getAllByRole('link')
		.filter((link) => link.getAttribute('aria-current') === 'page')
		.map((link) => link.textContent);
}

describe('NavBar', () => {
	afterEach(cleanup);

	it('marks Invoices current on the list, the new-invoice form and a single invoice', () => {
		for (const path of ['/invoices', '/invoices/new', '/invoices/42/edit']) {
			renderAt(path);
			expect(current()).toEqual(['Invoices']);
			cleanup();
		}
	});

	it('has no New invoice link', () => {
		renderAt('/invoices');
		expect(screen.queryByRole('link', { name: 'New invoice' })).toBeNull();
	});

	it('marks Settings current on the settings page', () => {
		renderAt('/settings');
		expect(current()).toEqual(['Settings']);
	});

	it('shows the signed-in user and signs out', async () => {
		renderAt('/invoices');
		expect(screen.getByText('staff')).toBeTruthy();
		await userEvent.click(screen.getByRole('button', { name: 'Sign out' }));
		expect(signOut).toHaveBeenCalledOnce();
	});
});
