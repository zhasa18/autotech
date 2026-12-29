import { Link, useSearchParams } from 'react-router';
import { card, LoadError, PageHeader, pageColumn, primaryButton, secondaryButton, StatusBadge, tableHead, useTitle } from '../components/ui';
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
		<main className={pageColumn}>
			<PageHeader
				title="Invoices"
				actions={<Link to="/invoices/new" className={primaryButton}>New invoice</Link>}
			/>

			{data && data.totalElements === 0 && (
				<section className={card + ' py-12 text-center'}>
					<p className="font-display text-xl font-bold uppercase tracking-wide">No invoices yet</p>
					<p className="mt-1 text-muted">Invoices you create will show up here.</p>
					<Link to="/invoices/new" className={primaryButton + ' mt-5'}>Create the first one</Link>
				</section>
			)}

			{data && data.totalElements > 0 && (
				<>
					{/* Phones get a stacked list; wider screens get the table. */}
					<ul className="border-2 border-ink bg-white md:hidden">
						{data.content.map((invoice) => (
							<li key={invoice.id} className="border-t border-rule first:border-t-0">
								<Link to={`/invoices/${invoice.id}`} aria-label={`View ${invoice.formattedNumber}`}
									className="block px-3 py-3 hover:bg-cream-light focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-gold focus-visible:ring-inset">
									<div className="flex items-center justify-between gap-3">
										<span className="font-display text-[19px] font-bold">
											{invoice.formattedNumber}
											<span className="ml-2 font-sans text-[13px] font-normal text-muted">{formatDate(invoice.invoiceDate)}</span>
										</span>
										<StatusBadge totalCents={invoice.totalCents} balanceCents={invoice.balanceCents} />
									</div>
									<div className="mt-1 flex items-end justify-between gap-3">
										<div className="min-w-0">
											<div className="font-semibold">{invoice.customerName}</div>
											{invoice.vehicleDescription && <div className="text-sm text-muted">{invoice.vehicleDescription}</div>}
										</div>
										<div className="shrink-0 text-right tabular-nums">
											<div className="font-semibold">{formatMoney(invoice.totalCents)}</div>
											{invoice.balanceCents > 0 && <div className="text-[13px] font-semibold text-maroon">{formatMoney(invoice.balanceCents)} due</div>}
										</div>
									</div>
								</Link>
							</li>
						))}
					</ul>

					<div className="hidden overflow-x-auto border-2 border-ink bg-white md:block">
						<table className="w-full text-[15px]">
							<thead className={tableHead}>
								<tr>
									<th scope="col" className="px-4 py-2 font-semibold">Invoice #</th>
									<th scope="col" className="px-3 font-semibold">Date</th>
									<th scope="col" className="px-3 font-semibold">Customer</th>
									<th scope="col" className="px-3 font-semibold">Vehicle</th>
									<th scope="col" className="px-3 text-right font-semibold">Total</th>
									<th scope="col" className="px-3 text-right font-semibold">Balance</th>
									<th scope="col" className="px-3 font-semibold">Status</th>
									<th scope="col" className="px-4"><span className="sr-only">Actions</span></th>
								</tr>
							</thead>
							<tbody>
								{data.content.map((invoice) => (
									<tr key={invoice.id} className="border-t border-rule even:bg-cream-light">
										<td className="px-4 py-2.5 whitespace-nowrap">
											<Link to={`/invoices/${invoice.id}`} aria-label={`View ${invoice.formattedNumber}`}
												className="font-display text-[18px] font-semibold underline-offset-2 hover:underline">
												{invoice.formattedNumber}
											</Link>
										</td>
										<td className="px-3 whitespace-nowrap text-muted">{formatDate(invoice.invoiceDate)}</td>
										<td className="px-3 font-semibold">{invoice.customerName}</td>
										<td className="px-3">{invoice.vehicleDescription}</td>
										<td className="px-3 text-right tabular-nums">{formatMoney(invoice.totalCents)}</td>
										<td className="px-3 text-right font-semibold tabular-nums">
											{invoice.balanceCents > 0 ? formatMoney(invoice.balanceCents) : <span className="font-normal text-muted">—</span>}
										</td>
										<td className="px-3"><StatusBadge totalCents={invoice.totalCents} balanceCents={invoice.balanceCents} /></td>
										<td className="px-4 text-right text-sm whitespace-nowrap text-muted">
											<Link to={`/invoices/${invoice.id}/edit`} aria-label={`Edit ${invoice.formattedNumber}`} className="underline hover:text-ink">Edit</Link>
											<span aria-hidden="true"> · </span>
											<Link to={`/invoices/${invoice.id}/print`} aria-label={`Print ${invoice.formattedNumber}`} className="underline hover:text-ink">Print</Link>
										</td>
									</tr>
								))}
							</tbody>
						</table>
					</div>

					<nav aria-label="Pagination" className="mt-3 flex items-center justify-between gap-3">
						<span className="font-display text-base font-semibold uppercase tracking-wider text-muted">
							Page {data.page + 1} / {data.totalPages}
						</span>
						<span className="flex gap-2">
							{data.page > 0 && <Link to={`/invoices?page=${data.page - 1}`} className={secondaryButton}>← Previous</Link>}
							{data.page + 1 < data.totalPages && <Link to={`/invoices?page=${data.page + 1}`} className={secondaryButton}>Next →</Link>}
						</span>
					</nav>
				</>
			)}
		</main>
	);
}
