import { cleanup, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { AuthProvider } from '../auth';
import LoginPage from './LoginPage';

async function signInAnswering(response: Response) {
	vi.stubGlobal('fetch', vi.fn(async (path: string) =>
		path === '/api/login' ? response : new Response(null, { status: 401 })));
	render(
		<MemoryRouter>
			<AuthProvider>
				<LoginPage />
			</AuthProvider>
		</MemoryRouter>,
	);
	await userEvent.type(screen.getByLabelText('Username'), 'staff');
	await userEvent.type(screen.getByLabelText('Password'), 'wrong');
	await userEvent.click(screen.getByRole('button', { name: 'Sign in' }));
	return (await screen.findByRole('alert')).textContent;
}

describe('LoginPage', () => {
	afterEach(() => {
		cleanup();
		vi.unstubAllGlobals();
	});

	it('says how long to wait after too many attempts', async () => {
		const problem = { title: 'Too many sign-in attempts', status: 429, detail: 'Try again in 12 minutes.' };
		const message = await signInAnswering(new Response(JSON.stringify(problem), {
			status: 429,
			headers: { 'Content-Type': 'application/problem+json' },
		}));
		expect(message).toBe('Too many sign-in attempts. Try again in 12 minutes.');
	});

	it('says when the password is wrong', async () => {
		expect(await signInAnswering(new Response(null, { status: 401 }))).toBe('Incorrect username or password.');
	});
});
