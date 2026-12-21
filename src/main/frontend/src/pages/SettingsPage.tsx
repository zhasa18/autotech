import { useEffect, useRef, useState, type FormEvent } from 'react';
import { api, ApiError } from '../api';
import { Alert, card, LoadError, PageHeader, primaryButton, TextField, useTitle } from '../components/ui';
import type { ShopSettingsForm } from '../types';
import { useApi } from '../useApi';

type Fields = Record<keyof ShopSettingsForm, string>;

export default function SettingsPage() {
	useTitle('Shop settings');
	const { data, error: loadError } = useApi<ShopSettingsForm>('/api/settings');
	const [fields, setFields] = useState<Fields | null>(null);
	const [errors, setErrors] = useState<Record<string, string>>({});
	const [status, setStatus] = useState<'idle' | 'saving' | 'saved' | 'invalid' | 'failed'>('idle');
	const bannerRef = useRef<HTMLDivElement>(null);

	useEffect(() => {
		if (data) {
			setFields({
				name: data.name ?? '',
				tagline: data.tagline ?? '',
				address: data.address ?? '',
				phone: data.phone ?? '',
			});
		}
	}, [data]);

	if (loadError) {
		return <LoadError error={loadError} />;
	}
	if (!fields) {
		return null;
	}

	const set = (name: keyof Fields) => (value: string) => setFields({ ...fields, [name]: value });

	async function save(event: FormEvent) {
		event.preventDefault();
		setStatus('saving');
		try {
			await api.put('/api/settings', fields);
			setErrors({});
			setStatus('saved');
		}
		catch (e) {
			if (e instanceof ApiError && e.status === 400) {
				setErrors(e.errors);
				setStatus('invalid');
			}
			else {
				setStatus('failed');
			}
		}
		bannerRef.current?.scrollIntoView({ block: 'nearest' });
	}

	return (
		<main>
			<PageHeader title="Shop settings" subtitle="Your shop's details, shown at the top of printed invoices." />

			<form onSubmit={save} noValidate className="max-w-2xl space-y-6 px-4 py-6 md:px-10 md:py-8">
				<div ref={bannerRef} className="empty:hidden">
					{status === 'saved' && <Alert kind="success">Settings saved.</Alert>}
					{status === 'invalid' && <Alert kind="error">Please fix the highlighted fields.</Alert>}
					{status === 'failed' && <Alert kind="error">Could not save. Please try again.</Alert>}
				</div>

				<section className={card}>
					<h2 className="mb-4 font-semibold">Shop details</h2>
					<div className="grid grid-cols-1 gap-4">
						<TextField id="name" label="Shop name" value={fields.name} onValueChange={set('name')} error={errors.name} maxLength={200} required />
						<TextField id="tagline" label="Tagline" value={fields.tagline} onValueChange={set('tagline')} error={errors.tagline} maxLength={200} />
						<TextField id="address" label="Address" value={fields.address} onValueChange={set('address')} error={errors.address} maxLength={300} />
						<TextField id="phone" label="Phone" value={fields.phone} onValueChange={set('phone')} error={errors.phone} maxLength={30} />
					</div>
				</section>

				<div className="flex justify-end">
					<button type="submit" disabled={status === 'saving'} className={primaryButton}>Save</button>
				</div>
			</form>
		</main>
	);
}
