// Search-as-you-type for a saved customer (ARIA combobox with a listbox).
import { useEffect, useRef, useState, type KeyboardEvent } from 'react';
import { api } from '../api';
import type { CustomerSearchResult } from '../types';
import { errorProps, FieldError, inputClass, secondaryButton } from './ui';

const DEBOUNCE_MS = 250;

interface CustomerPickerProps {
	/** Name of the saved customer on the invoice, or null when it is for a new one. */
	selectedName: string | null;
	error?: string;
	onPick(customer: CustomerSearchResult): void;
	onNew(): void;
}

export function CustomerPicker({ selectedName, error, onPick, onNew }: CustomerPickerProps) {
	const [query, setQuery] = useState('');
	const [open, setOpen] = useState(false);
	const [active, setActive] = useState(-1);
	// The answer to the query it names; a null list means the request failed.
	const [result, setResult] = useState<{ query: string; customers: CustomerSearchResult[] | null } | null>(null);
	const searchRef = useRef<HTMLInputElement>(null);
	const newRef = useRef<HTMLButtonElement>(null);
	// Picking and clearing swap the search box and the button, so focus has to follow.
	const moveFocus = useRef(false);
	const selected = selectedName !== null;
	const term = query.trim();

	useEffect(() => {
		if (term === '') {
			return;
		}
		let current = true;
		const timer = setTimeout(() => {
			api.get<CustomerSearchResult[]>(`/api/customers?${new URLSearchParams({ q: term })}`).then(
				(customers) => current && setResult({ query: term, customers }),
				() => current && setResult({ query: term, customers: null }),
			);
		}, DEBOUNCE_MS);
		return () => {
			current = false;
			clearTimeout(timer);
		};
	}, [term]);

	useEffect(() => {
		if (moveFocus.current) {
			moveFocus.current = false;
			(selected ? newRef : searchRef).current?.focus();
		}
	}, [selected]);

	// Answers to earlier queries are not shown.
	const answer = term !== '' && result?.query === term ? result : null;
	const customers = answer?.customers ?? [];
	const expanded = open && customers.length > 0;
	const activeCustomer = expanded ? customers[active] : undefined;

	let status = '';
	if (open && term !== '') {
		if (!answer) {
			status = 'Searching...';
		}
		else if (!answer.customers) {
			status = 'Could not search customers. You can still enter the details below.';
		}
		else if (customers.length === 0) {
			status = 'No matching customers. Enter the details below to add a new one.';
		}
	}

	function pick(customer: CustomerSearchResult) {
		moveFocus.current = true;
		setQuery('');
		setOpen(false);
		setActive(-1);
		onPick(customer);
	}

	function onKeyDown(event: KeyboardEvent) {
		if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
			event.preventDefault();
			setOpen(true);
			const count = customers.length;
			if (count > 0) {
				const down = event.key === 'ArrowDown';
				setActive((index) => (index < 0 || !expanded ? (down ? 0 : count - 1) : (index + (down ? 1 : count - 1)) % count));
			}
		}
		else if (event.key === 'Enter') {
			// Enter in the search box must never save the invoice.
			event.preventDefault();
			if (activeCustomer) {
				pick(activeCustomer);
			}
		}
		else if (event.key === 'Escape') {
			event.preventDefault();
			if (!open) {
				setQuery('');
			}
			setOpen(false);
			setActive(-1);
		}
	}

	if (selected) {
		return (
			<div>
				<div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-stone-200 bg-stone-50 px-4 py-3">
					<p className="text-sm">Existing customer: <span className="font-semibold">{selectedName}</span></p>
					<button ref={newRef} type="button" className={secondaryButton}
						onClick={() => {
							moveFocus.current = true;
							onNew();
						}}>
						New customer
					</button>
				</div>
				<p className="mt-1 text-xs text-stone-500">
					Changes here also update this customer's record for future invoices. Past invoices keep their details.
				</p>
				<FieldError id="customerId-error" message={error} />
			</div>
		);
	}

	return (
		<div>
			<label htmlFor="customerSearch" className="mb-1.5 block text-[13px] font-medium text-stone-700">
				Find an existing customer
			</label>
			<div className="relative">
				<input
					ref={searchRef}
					type="text"
					id="customerSearch"
					role="combobox"
					aria-autocomplete="list"
					aria-expanded={expanded}
					aria-controls="customerSearch-list"
					aria-activedescendant={activeCustomer ? `customer-option-${activeCustomer.id}` : undefined}
					autoComplete="off"
					placeholder="Search by name, phone or email"
					maxLength={254}
					value={query}
					onChange={(event) => {
						setQuery(event.target.value);
						setOpen(true);
						setActive(-1);
					}}
					onKeyDown={onKeyDown}
					onFocus={() => setOpen(true)}
					onBlur={() => setOpen(false)}
					className={inputClass(Boolean(error))}
					{...errorProps('customerId', error)}
				/>
				<ul id="customerSearch-list" role="listbox" aria-label="Matching customers" hidden={!expanded}
					className="absolute z-10 mt-1 max-h-72 w-full overflow-y-auto rounded-lg border border-stone-200 bg-white py-1 shadow-lg">
					{customers.map((customer, index) => (
						<li key={customer.id} id={`customer-option-${customer.id}`} role="option" aria-selected={index === active}
							// Keeps focus in the search box, so blur doesn't close the list before the click.
							onMouseDown={(event) => event.preventDefault()}
							onMouseEnter={() => setActive(index)}
							onClick={() => pick(customer)}
							className={'cursor-pointer px-3 py-2 text-sm ' + (index === active ? 'bg-orange-50' : '')}>
							<span className="block font-medium">{customer.name}</span>
							<span className="block text-xs text-stone-500">
								{[customer.phone, customer.email, `${customer.vehicleCount} ${customer.vehicleCount === 1 ? 'vehicle' : 'vehicles'}`]
									.filter(Boolean)
									.join(' · ')}
							</span>
						</li>
					))}
				</ul>
			</div>
			<p role="status" className="mt-1 text-xs text-stone-500">{status}</p>
			<FieldError id="customerId-error" message={error} />
		</div>
	);
}
