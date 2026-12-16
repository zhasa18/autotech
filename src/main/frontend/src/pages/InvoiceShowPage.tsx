import { Link, useParams } from 'react-router';
import { ApiError } from '../api';
import { card, LoadError, NotFoundPage, primaryButton, quietLink, secondaryButton, useTitle } from '../components/ui';
import { formatDate, formatMiles, formatMoney } from '../money';
import type { InvoiceView } from '../types';
import { useApi } from '../useApi';

export default function InvoiceShowPage() {
	const { id } = useParams();
	const { data: invoice, error } = useApi<InvoiceView>(`/api/invoices/${id}`);
	useTitle(invoice ? `${invoice.formattedNumber} - Autotech` : null);

	if (error instanceof ApiError && error.status === 404) {
		return <NotFoundPage />;
	}
	if (error) {
		return <LoadError error={error} />;
	}
	if (!invoice) {
		return null;
	}

	const hasVehicle = [invoice.vehicleYear, invoice.vehicleMake, invoice.vehicleModel, invoice.vehiclePlate,
		invoice.vehicleVin].some((value) => value !== null);
	const { totals } = invoice;

	return (
		<main className="mx-auto max-w-5xl space-y-6 px-4 py-8">
			<div className={card}>
				<div className="flex flex-wrap items-baseline justify-between gap-2">
					<h1 className="text-3xl font-semibold tracking-tight">Invoice {invoice.formattedNumber}</h1>
					<p className="text-sm text-slate-600">
						Date: <span className="font-medium text-slate-900">{formatDate(invoice.invoiceDate)}</span>
					</p>
				</div>

				<div className="mt-6 grid grid-cols-1 gap-6 md:grid-cols-2">
					<section>
						<h2 className="mb-2 text-sm font-semibold uppercase tracking-wide text-slate-600">Customer</h2>
						<p className="font-medium">{invoice.customerName}</p>
						{invoice.customerPhone && <p className="text-sm text-slate-700">{invoice.customerPhone}</p>}
						{invoice.customerEmail && <p className="text-sm text-slate-700">{invoice.customerEmail}</p>}
						{invoice.customerAddress && <p className="text-sm text-slate-700">{invoice.customerAddress}</p>}
					</section>

					{hasVehicle && (
						<section>
							<h2 className="mb-2 text-sm font-semibold uppercase tracking-wide text-slate-600">Vehicle</h2>
							<p className="font-medium">
								{[invoice.vehicleYear, invoice.vehicleMake, invoice.vehicleModel].filter((v) => v !== null).join(' ')}
							</p>
							{invoice.vehiclePlate && <p className="text-sm text-slate-700">Plate: {invoice.vehiclePlate}</p>}
							{invoice.vehicleVin && <p className="text-sm text-slate-700">VIN: {invoice.vehicleVin}</p>}
							{invoice.odometer !== null && (
								<p className="text-sm text-slate-700">
									Odometer: <span className="tabular-nums">{formatMiles(invoice.odometer)}</span> miles
								</p>
							)}
						</section>
					)}
				</div>
			</div>

			<section className={card}>
				<h2 className="mb-3 text-base font-semibold">Line items</h2>
				<div className="overflow-x-auto">
					<table className="w-full border-collapse text-left text-sm">
						<thead>
							<tr className="border-b border-slate-200 text-xs font-semibold uppercase tracking-wide text-slate-600">
								<th scope="col" className="px-2 py-2">Type</th>
								<th scope="col" className="px-2 py-2">Description</th>
								<th scope="col" className="px-2 py-2 text-right">Qty / hours</th>
								<th scope="col" className="px-2 py-2 text-right">Unit price</th>
								<th scope="col" className="px-2 py-2 text-right">Total</th>
							</tr>
						</thead>
						<tbody className="divide-y divide-slate-100">
							{invoice.lineItems.map((line, index) => (
								<tr key={index} className="align-top">
									<td className="px-2 py-2">{line.typeLabel}</td>
									<td className="px-2 py-2">
										<span>{line.description}</span>
										{line.notes && <small className="block text-xs text-slate-600">{line.notes}</small>}
									</td>
									<td className="px-2 py-2 text-right tabular-nums">{line.quantity}</td>
									<td className="px-2 py-2 text-right tabular-nums">{formatMoney(line.unitPriceCents)}</td>
									<td className="px-2 py-2 text-right tabular-nums">{formatMoney(line.lineTotalCents)}</td>
								</tr>
							))}
						</tbody>
					</table>
				</div>

				<div className="mt-6 flex justify-end">
					<div className="w-full max-w-xs rounded-md border border-slate-200 bg-slate-50 p-4">
						<h2 className="sr-only">Totals</h2>
						<dl className="grid grid-cols-2 gap-y-2 text-sm">
							<dt className="text-slate-700">Parts</dt>
							<dd className="text-right tabular-nums">{formatMoney(totals.partsCents)}</dd>
							<dt className="text-slate-700">Labor</dt>
							<dd className="text-right tabular-nums">{formatMoney(totals.laborCents)}</dd>
							<dt className="border-t border-slate-200 pt-2 font-semibold">Total</dt>
							<dd className="border-t border-slate-200 pt-2 text-right font-semibold tabular-nums">{formatMoney(totals.totalCents)}</dd>
							<dt className="text-slate-700">
								Paid {invoice.paymentMethodLabel && <span>({invoice.paymentMethodLabel})</span>}
							</dt>
							<dd className="text-right tabular-nums">{formatMoney(totals.amountPaidCents)}</dd>
							<dt className="border-t border-slate-200 pt-2 text-base font-semibold">Balance due</dt>
							<dd className="border-t border-slate-200 pt-2 text-right text-base font-semibold tabular-nums">{formatMoney(totals.balanceCents)}</dd>
						</dl>
					</div>
				</div>
			</section>

			{invoice.notes && (
				<section className={card}>
					<h2 className="mb-2 text-base font-semibold">Notes</h2>
					<p className="whitespace-pre-line text-sm text-slate-700">{invoice.notes}</p>
				</section>
			)}

			<p className="flex items-center gap-3">
				<Link to="/invoices/new" className={primaryButton}>New invoice</Link>
				<Link to={`/invoices/${invoice.id}/print`} className={secondaryButton}>Print</Link>
				<Link to={`/invoices/${invoice.id}/edit`} className={secondaryButton}>Edit</Link>
				<Link to="/invoices" className={quietLink + ' ml-auto'}>All invoices</Link>
				<Link to="/settings" className={quietLink}>Settings</Link>
			</p>
		</main>
	);
}
