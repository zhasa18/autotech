import { ChevronLeft, Printer } from 'lucide-react';
import { Link, useParams } from 'react-router';
import { ApiError } from '../api';
import { LoadError, NotFoundPage, primaryButton, useTitle } from '../components/ui';
import { formatDate, formatMiles, formatMoney } from '../money';
import type { PrintResponse } from '../types';
import { useApi } from '../useApi';

const label = 'text-[10px] font-semibold uppercase tracking-wider text-stone-400';
const printLink = 'inline-flex items-center gap-1 text-sm font-medium text-stone-600 hover:text-stone-900 hover:underline';

/** Letter-size printable invoice. The server splits the line items into pages (PrintLayout.java). */
export default function InvoicePrintPage() {
	const { id } = useParams();
	const { data, error } = useApi<PrintResponse>(`/api/invoices/${id}/print`);
	useTitle(data ? data.invoice.formattedNumber + (data.shop.configured ? ` - ${data.shop.name}` : '') : null);

	if (error instanceof ApiError && error.status === 404) {
		return <NotFoundPage />;
	}
	if (error) {
		return <LoadError error={error} />;
	}
	if (!data) {
		return null;
	}

	const { invoice, pages, shop } = data;
	const { totals } = invoice;
	const hasParts = invoice.lineItems.some((line) => line.type === 'PART');
	const vehicleName = [invoice.vehicleYear, invoice.vehicleMake, invoice.vehicleModel, invoice.vehicleTrim].filter((v) => v !== null).join(' ');
	const vehicleDetails = [invoice.vehiclePlate && `Plate ${invoice.vehiclePlate}`,
		invoice.odometer !== null && `${formatMiles(invoice.odometer)} miles`].filter(Boolean).join(' · ');

	return (
		<div className="min-h-screen bg-stone-200 text-xs text-stone-900 [print-color-adjust:exact] [-webkit-print-color-adjust:exact] print:bg-white">
			<div className="mx-auto max-w-[8.5in] px-2 py-6 print:max-w-none print:p-0">
				{!shop.configured && (
					<div role="status" className="mb-4 rounded-xl border border-amber-200 bg-amber-50 p-3 text-sm text-amber-900 print:hidden">
						Shop details aren't set up yet. <Link to="/settings" className="font-semibold underline">Add them in Settings.</Link>
					</div>
				)}
				<div className="mb-4 flex flex-wrap items-center justify-between gap-2 print:hidden">
					<div className="flex gap-4">
						<Link to={`/invoices/${invoice.id}`} className={printLink}><ChevronLeft aria-hidden="true" className="size-4" /> Back to invoice</Link>
						<Link to="/invoices" className={printLink}>All invoices</Link>
						<Link to="/settings" className={printLink}>Settings</Link>
					</div>
					<button type="button" onClick={() => window.print()} className={primaryButton}>
						<Printer aria-hidden="true" className="size-4" /> Print
					</button>
				</div>

				{pages.map((page) => (
					<section key={page.pageNumber}
						className={'mb-6 flex min-h-[11in] flex-col bg-white p-[0.6in] shadow-2xl print:mb-0 print:min-h-0 print:p-0 print:shadow-none' + (page.last ? '' : ' break-after-page')}>
						{page.first ? (
							<div>
								<div className="flex items-start justify-between gap-6">
									<div>
										{shop.configured && (
											<>
												<h1 className="text-lg font-bold tracking-tight">{shop.name}</h1>
												{shop.tagline && <p className="text-stone-500">{shop.tagline}</p>}
											</>
										)}
									</div>
									<div className="text-right">
										<p className="text-3xl font-extrabold tracking-tight">INVOICE</p>
										<p className="mt-1 text-sm font-semibold text-orange-700">{invoice.formattedNumber}</p>
									</div>
								</div>
								<div className="mt-3 flex justify-between gap-6 border-b-2 border-stone-900 pb-4 text-stone-600">
									<span>{shop.address}</span>
									<span>{shop.phone}</span>
								</div>

								<div className="mt-6 grid grid-cols-3 gap-6">
									<div>
										<h2 className={label}>Billed to</h2>
										<p className="mt-1.5 font-semibold">{invoice.customerName}</p>
										{invoice.customerAddress && <p className="text-stone-600">{invoice.customerAddress}</p>}
										{invoice.customerPhone && <p className="text-stone-600">{invoice.customerPhone}</p>}
									</div>
									<div>
										<h2 className={label}>Vehicle</h2>
										<p className="mt-1.5 font-semibold">{vehicleName}</p>
										{vehicleDetails && <p className="text-stone-600">{vehicleDetails}</p>}
										{invoice.vehicleVin && <p className="font-mono text-[11px] text-stone-600">VIN {invoice.vehicleVin}</p>}
									</div>
									<div className="text-right">
										<h2 className={label}>Invoice date</h2>
										<p className="mt-1.5 font-semibold">{formatDate(invoice.invoiceDate)}</p>
										<h2 className={label + ' mt-2'}>Payment method</h2>
										<p className="font-semibold">{invoice.paymentMethodLabel ?? 'Not paid yet'}</p>
									</div>
								</div>
							</div>
						) : (
							<p className="mb-3 text-center text-sm font-semibold text-stone-600">
								{(shop.configured ? `${shop.name} — ` : '') + `${invoice.formattedNumber} (continued) — Page ${page.pageNumber} of ${page.pageCount}`}
							</p>
						)}

						<table className="mt-8 w-full table-fixed text-left">
							<thead>
								<tr className="border-b border-stone-300 text-[10px] uppercase tracking-wider text-stone-500">
									<th scope="col" className="w-[5%] py-2 font-semibold">#</th>
									<th scope="col" className="font-semibold">Description</th>
									<th scope="col" className="w-[9%] font-semibold">Type</th>
									<th scope="col" className="w-[10%] text-right font-semibold">Qty / hrs</th>
									<th scope="col" className="w-[13%] text-right font-semibold">Unit price</th>
									<th scope="col" className="w-[14%] text-right font-semibold">Amount</th>
								</tr>
							</thead>
							<tbody>
								{page.rows.flatMap(({ number, item }) => item ? [(
									<tr key={number} className="break-inside-avoid border-b border-stone-100">
										<td className="py-2.5 align-top tabular-nums text-stone-400">{number}</td>
										<td className="py-2.5 pr-2 align-top">
											<span className="font-medium">{item.description}</span>
											{item.notes && <span className="block text-[11px] text-stone-500">{item.notes}</span>}
										</td>
										<td className="py-2.5 align-top text-stone-600">{item.typeLabel}</td>
										<td className="py-2.5 text-right align-top tabular-nums">{item.flat ? '—' : item.quantity}</td>
										<td className="py-2.5 text-right align-top tabular-nums">{item.flat ? '—' : formatMoney(item.unitPriceCents)}</td>
										<td className="py-2.5 text-right align-top font-medium tabular-nums">{formatMoney(item.lineTotalCents)}</td>
									</tr>
								)] : [])}
							</tbody>
						</table>

						{page.last && (
							<div className="mt-6 flex justify-between gap-10 break-inside-avoid">
								<div className="max-w-[3.2in]">
									{invoice.notes && (
										<>
											<h2 className={label}>Notes</h2>
											<p className="mt-1.5 whitespace-pre-line text-stone-600">{invoice.notes}</p>
										</>
									)}
								</div>
								<dl className="w-[2.8in] shrink-0 space-y-1.5">
									{hasParts && <div className="flex justify-between"><dt className="text-stone-500">Parts</dt><dd className="tabular-nums">{formatMoney(totals.partsCents)}</dd></div>}
									<div className="flex justify-between"><dt className="text-stone-500">Labor</dt><dd className="tabular-nums">{formatMoney(totals.laborCents)}</dd></div>
									<div className="flex justify-between"><dt className="text-stone-500">Sales tax</dt><dd></dd></div>
									<div className="flex justify-between border-t border-stone-200 pt-1.5 font-semibold"><dt>Total</dt><dd className="tabular-nums">{formatMoney(totals.totalCents)}</dd></div>
									<div className="flex justify-between">
										<dt className="text-stone-500">Paid{invoice.paymentMethodLabel && ` (${invoice.paymentMethodLabel})`}</dt>
										<dd className="tabular-nums">{formatMoney(totals.amountPaidCents)}</dd>
									</div>
									<div className="mt-3! flex items-center justify-between rounded-lg bg-stone-900 px-3 py-2.5 text-white">
										<dt className="text-[11px] font-semibold uppercase tracking-wider">Balance due</dt>
										<dd className="text-lg font-bold tabular-nums">{formatMoney(totals.balanceCents)}</dd>
									</div>
								</dl>
							</div>
						)}

						<div className="mt-auto flex items-end justify-between gap-6 pt-8">
							{page.last ? (
								<div className="text-stone-500">
									<p className="font-semibold text-stone-800">Thank you for your business!</p>
									{shop.phone && <p>Questions about this invoice? Call {shop.phone}.</p>}
								</div>
							) : <span />}
							{page.pageCount > 1 && <p className="text-stone-500">Page {page.pageNumber} of {page.pageCount}</p>}
						</div>
					</section>
				))}
			</div>
		</div>
	);
}
