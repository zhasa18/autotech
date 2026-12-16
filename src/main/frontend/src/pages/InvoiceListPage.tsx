import { Link, useSearchParams } from 'react-router';
import { useAuth } from '../auth';
import { card, LoadError, primaryButton, quietLink, useTitle } from '../components/ui';
import { formatDate, formatMoney } from '../money';
import type { InvoiceSummary, Page } from '../types';
import { useApi } from '../useApi';

export default function InvoiceListPage() {
	useTitle('Invoices - Autotech');
	const [params] = useSearchParams();
	const requested = Math.max(Number(params.get('page')) || 0, 0);
	const { data, error } = useApi<Page<InvoiceSummary>>(`/api/invoices?page=${requested}`);
	const { signOut } = useAuth();

	if (error) {
		return <LoadError error={error} />;
	}

	return (
		<main className="mx-auto max-w-5xl px-4 py-8">
			<div className="mb-6 flex flex-wrap items-center justify-between gap-2">
				<h1 className="text-2xl font-semibold tracking-tight">Invoices</h1>
				<div className="flex items-center gap-4">
					<Link to="/settings" className={quietLink}>Settings</Link>
					<button type="button" onClick={signOut} className={quietLink}>Sign out</button>
					<Link to="/invoices/new" className={primaryButton}>New invoice</Link>
				</div>
			</div>

			{data && data.totalElements === 0 && (
				<section className={card + ' text-sm text-slate-700'}>
					<p>
						No invoices yet.{' '}
						<Link to="/invoices/new" className="font-semibold underline hover:text-slate-900">Create the first one.</Link>
					</p>
				</section>
			)}

			{data && data.totalElements > 0 && (
				<section className={card}>
					<div className="overflow-x-auto">
						<table className="w-full border-collapse text-left text-sm">
							<thead>
								<tr className="border-b border-slate-200 text-xs font-semibold uppercase tracking-wide text-slate-600">
									<th scope="col" className="px-2 py-2">Invoice #</th>
									<th scope="col" className="px-2 py-2">Date</th>
									<th scope="col" className="px-2 py-2">Customer</th>
									<th scope="col" className="px-2 py-2">Vehicle</th>
									<th scope="col" className="px-2 py-2 text-right">Total</th>
									<th scope="col" className="px-2 py-2 text-right">Balance</th>
									<th scope="col" className="px-2 py-2"><span className="sr-only">Actions</span></th>
								</tr>
							</thead>
							<tbody className="divide-y divide-slate-100">
								{data.content.map((invoice) => (
									<tr key={invoice.id} className="align-top">
										<td className="px-2 py-2 font-medium">{invoice.formattedNumber}</td>
										<td className="px-2 py-2">{formatDate(invoice.invoiceDate)}</td>
										<td className="px-2 py-2">{invoice.customerName}</td>
										<td className="px-2 py-2">{invoice.vehicleDescription}</td>
										<td className="px-2 py-2 text-right tabular-nums">{formatMoney(invoice.totalCents)}</td>
										<td className="px-2 py-2 text-right tabular-nums">{formatMoney(invoice.balanceCents)}</td>
										<td className="whitespace-nowrap px-2 py-2 text-right">
											<Link to={`/invoices/${invoice.id}`} aria-label={`View ${invoice.formattedNumber}`} className="text-slate-700 underline hover:text-slate-900">View</Link>
											<Link to={`/invoices/${invoice.id}/edit`} aria-label={`Edit ${invoice.formattedNumber}`} className="ml-3 text-slate-700 underline hover:text-slate-900">Edit</Link>
											<Link to={`/invoices/${invoice.id}/print`} aria-label={`Print ${invoice.formattedNumber}`} className="ml-3 text-slate-700 underline hover:text-slate-900">Print</Link>
										</td>
									</tr>
								))}
							</tbody>
						</table>
					</div>

					<nav aria-label="Pagination" className="mt-4 flex items-center justify-between text-sm text-slate-700">
						<span>
							{data.page > 0 && (
								<Link to={`/invoices?page=${data.page - 1}`} className="font-semibold underline hover:text-slate-900">Previous</Link>
							)}
						</span>
						<span>Page {data.page + 1} of {data.totalPages}</span>
						<span>
							{data.page + 1 < data.totalPages && (
								<Link to={`/invoices?page=${data.page + 1}`} className="font-semibold underline hover:text-slate-900">Next</Link>
							)}
						</span>
					</nav>
				</section>
			)}
		</main>
	);
}
