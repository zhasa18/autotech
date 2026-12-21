import { Car, ChevronLeft, ChevronRight, Eye, Pencil, Plus, Printer } from 'lucide-react';
import { Link, useSearchParams } from 'react-router';
import { card, LoadError, PageHeader, primaryButton, secondaryButton, StatusBadge, useTitle } from '../components/ui';
import { formatDate, formatMoney } from '../money';
import type { InvoiceSummary, Page } from '../types';
import { useApi } from '../useApi';

export default function InvoiceListPage() {
	useTitle('Invoices - Autotech');
	const [params] = useSearchParams();
	const requested = Math.max(Number(params.get('page')) || 0, 0);
	const { data, error } = useApi<Page<InvoiceSummary>>(`/api/invoices?page=${requested}`);

	if (error) {
		return <LoadError error={error} />;
	}

	return (
		<main>
			<PageHeader
				title="Invoices"
				subtitle={data && data.totalElements > 0 ? `${data.totalElements} ${data.totalElements === 1 ? 'invoice' : 'invoices'}` : undefined}
				actions={<Link to="/invoices/new" className={primaryButton}><Plus aria-hidden="true" className="size-4" /> New invoice</Link>}
			/>

			<div className="px-4 py-6 md:px-10 md:py-8">
				{data && data.totalElements === 0 && (
					<section className={card + ' py-12 text-center'}>
						<p className="font-semibold">No invoices yet</p>
						<p className="mt-1 text-sm text-stone-500">Invoices you create will show up here.</p>
						<Link to="/invoices/new" className={primaryButton + ' mt-5'}><Plus aria-hidden="true" className="size-4" /> Create the first one</Link>
					</section>
				)}

				{data && data.totalElements > 0 && (
					<section className="overflow-hidden rounded-2xl border border-stone-200 bg-white shadow-sm">
						<div className="overflow-x-auto">
							<table className="w-full text-left text-sm">
								<thead className="bg-stone-50 text-xs text-stone-500">
									<tr>
										<th scope="col" className="py-2.5 pr-3 pl-5 font-medium">Invoice</th>
										<th scope="col" className="px-3 font-medium">Customer</th>
										<th scope="col" className="px-3 font-medium">Vehicle</th>
										<th scope="col" className="px-3 font-medium">Status</th>
										<th scope="col" className="px-3 text-right font-medium">Total</th>
										<th scope="col" className="px-3 text-right font-medium">Balance</th>
										<th scope="col" className="pr-5"><span className="sr-only">Actions</span></th>
									</tr>
								</thead>
								<tbody className="divide-y divide-stone-100">
									{data.content.map((invoice) => (
										<tr key={invoice.id} className="group hover:bg-orange-50/40">
											<td className="py-3 pr-3 pl-5 whitespace-nowrap">
												<Link to={`/invoices/${invoice.id}`} className="font-semibold hover:underline">{invoice.formattedNumber}</Link>
												<div className="text-xs text-stone-500">{formatDate(invoice.invoiceDate)}</div>
											</td>
											<td className="px-3">
												<div className="flex items-center gap-3">
													<span aria-hidden="true" className={'grid size-8 shrink-0 place-items-center rounded-full text-xs font-semibold ' + avatarColor(invoice.customerName)}>
														{initials(invoice.customerName)}
													</span>
													<span className="font-medium">{invoice.customerName}</span>
												</div>
											</td>
											<td className="px-3 text-stone-600">
												{invoice.vehicleDescription && (
													<span className="inline-flex items-center gap-1.5">
														<Car aria-hidden="true" className="size-4 shrink-0 text-stone-400" />
														{invoice.vehicleDescription}
													</span>
												)}
											</td>
											<td className="px-3"><StatusBadge totalCents={invoice.totalCents} balanceCents={invoice.balanceCents} /></td>
											<td className="px-3 text-right font-medium tabular-nums">{formatMoney(invoice.totalCents)}</td>
											<td className={'px-3 text-right tabular-nums ' + (invoice.balanceCents > 0 ? 'font-semibold' : 'text-stone-400')}>
												{formatMoney(invoice.balanceCents)}
											</td>
											<td className="pr-5">
												<div className="flex justify-end gap-1 text-stone-500 md:opacity-0 md:group-hover:opacity-100 md:focus-within:opacity-100">
													<Link to={`/invoices/${invoice.id}`} aria-label={`View ${invoice.formattedNumber}`} title="View" className={iconButton}><Eye className="size-4" /></Link>
													<Link to={`/invoices/${invoice.id}/edit`} aria-label={`Edit ${invoice.formattedNumber}`} title="Edit" className={iconButton}><Pencil className="size-4" /></Link>
													<Link to={`/invoices/${invoice.id}/print`} aria-label={`Print ${invoice.formattedNumber}`} title="Print" className={iconButton}><Printer className="size-4" /></Link>
												</div>
											</td>
										</tr>
									))}
								</tbody>
							</table>
						</div>

						<nav aria-label="Pagination" className="flex items-center justify-between gap-4 border-t border-stone-200 px-5 py-3 text-sm text-stone-500">
							<span>Page <b className="font-semibold text-stone-800">{data.page + 1}</b> of <b className="font-semibold text-stone-800">{data.totalPages}</b></span>
							<span className="flex gap-2">
								{data.page > 0 && (
									<Link to={`/invoices?page=${data.page - 1}`} className={secondaryButton}><ChevronLeft aria-hidden="true" className="size-4" /> Previous</Link>
								)}
								{data.page + 1 < data.totalPages && (
									<Link to={`/invoices?page=${data.page + 1}`} className={secondaryButton}>Next <ChevronRight aria-hidden="true" className="size-4" /></Link>
								)}
							</span>
						</nav>
					</section>
				)}
			</div>
		</main>
	);
}

const iconButton =
	'grid size-8 place-items-center rounded-lg ring-1 ring-stone-200 bg-white hover:bg-stone-100 hover:text-stone-900 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-orange-500';

const AVATAR_COLORS = [
	'bg-orange-100 text-orange-800',
	'bg-sky-100 text-sky-800',
	'bg-violet-100 text-violet-800',
	'bg-emerald-100 text-emerald-800',
	'bg-rose-100 text-rose-800',
];

function initials(name: string): string {
	return name.split(/\s+/).filter(Boolean).slice(0, 2).map((part) => part[0]).join('').toUpperCase();
}

/** The same customer name always gets the same colour. */
function avatarColor(name: string): string {
	let hash = 0;
	for (const char of name) {
		hash = (hash * 31 + char.charCodeAt(0)) | 0;
	}
	return AVATAR_COLORS[Math.abs(hash) % AVATAR_COLORS.length];
}
