import { Link, useParams } from 'react-router';
import { ApiError } from '../api';
import { LoadError, NotFoundPage, useTitle } from '../components/ui';
import { formatDate, formatMiles, formatMoney } from '../money';
import type { PrintResponse } from '../types';
import { useApi } from '../useApi';

const sectionHeading = 'bg-[#1f3864] px-2 py-1 text-xs font-semibold uppercase tracking-wide text-white';
const sectionBody = 'grid grid-cols-2 gap-x-4 bg-[#f3f6fb] px-2 py-1';
const printLink = 'text-sm font-semibold text-slate-700 underline hover:text-slate-900';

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

	return (
		<div className="min-h-screen bg-slate-200 font-sans text-xs text-slate-900 [print-color-adjust:exact] [-webkit-print-color-adjust:exact] print:bg-white">
			<div className="mx-auto max-w-[7.5in] px-2 py-4 print:p-0">
				{!shop.configured && (
					<div role="status" className="mb-4 rounded border border-amber-300 bg-amber-50 p-3 text-sm text-amber-900 print:hidden">
						Shop details aren't set up yet. <Link to="/settings" className="font-semibold underline">Add them in Settings.</Link>
					</div>
				)}
				<div className="mb-4 flex items-center justify-between print:hidden">
					<div className="flex gap-4">
						<Link to={`/invoices/${invoice.id}`} className={printLink}>Back to invoice</Link>
						<Link to="/invoices" className={printLink}>All invoices</Link>
						<Link to="/settings" className={printLink}>Settings</Link>
					</div>
					<button type="button" onClick={() => window.print()} className="rounded-md bg-slate-900 px-5 py-2.5 text-sm font-semibold text-white shadow-sm hover:bg-slate-700 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600 focus-visible:ring-offset-2">
						Print
					</button>
				</div>

				{pages.map((page) => (
					<section key={page.pageNumber} className={'mb-6 bg-white p-4 shadow-md print:mb-0 print:p-0 print:shadow-none' + (page.last ? '' : ' break-after-page')}>
						{page.first ? (
							<div>
								{shop.configured && (
									<h1 className="mb-3 text-center text-sm font-semibold text-slate-600">
										{shop.tagline ? `${shop.name} | ${shop.tagline}` : shop.name}
									</h1>
								)}

								<h2 className={sectionHeading}>Shop information</h2>
								<div className={sectionBody}>
									<p><span className="text-slate-700">Shop name:</span> <span className="font-semibold">{shop.name}</span></p>
									<p><span className="text-slate-700">Phone:</span> <span>{shop.phone}</span></p>
									<p className="col-span-2"><span className="text-slate-700">Address:</span> <span>{shop.address}</span></p>
								</div>

								<h2 className={sectionHeading}>Customer information</h2>
								<div className={sectionBody}>
									<p><span className="text-slate-700">Customer name:</span> <span>{invoice.customerName}</span></p>
									<p><span className="text-slate-700">Phone:</span> <span>{invoice.customerPhone}</span></p>
									<p className="col-span-2"><span className="text-slate-700">Address:</span> <span>{invoice.customerAddress}</span></p>
								</div>

								<h2 className={sectionHeading}>Vehicle information</h2>
								<div className={sectionBody}>
									<p>
										<span className="text-slate-700">Year / Make / Model:</span>{' '}
										{[invoice.vehicleYear, invoice.vehicleMake, invoice.vehicleModel].filter((v) => v !== null).join(' ')}
									</p>
									<p><span className="text-slate-700">License plate:</span> <span>{invoice.vehiclePlate}</span></p>
									<p className="col-span-2"><span className="text-slate-700">VIN:</span> <span>{invoice.vehicleVin}</span></p>
								</div>

								<div className="grid grid-cols-3 gap-x-4 px-2 py-2">
									<p><span className="text-slate-700">Invoice #:</span> <span className="font-semibold">{invoice.formattedNumber}</span></p>
									<p><span className="text-slate-700">Invoice date:</span> <span>{formatDate(invoice.invoiceDate)}</span></p>
									<p><span className="text-slate-700">Odometer:</span> <span className="tabular-nums">{invoice.odometer === null ? '' : formatMiles(invoice.odometer)}</span></p>
								</div>
							</div>
						) : (
							<p className="mb-3 text-center text-sm font-semibold text-slate-600">
								{(shop.configured ? `${shop.name} — ` : '') + `${invoice.formattedNumber} (continued) — Page ${page.pageNumber} of ${page.pageCount}`}
							</p>
						)}

						<table className="w-full table-fixed border-collapse text-left">
							<thead>
								<tr className="bg-[#1f3864] text-white">
									<th scope="col" className="w-[5%] whitespace-nowrap px-2 py-1.5 text-center font-semibold">#</th>
									<th scope="col" className="px-2 py-1.5 font-semibold">Description / Service</th>
									<th scope="col" className="w-[11%] whitespace-nowrap px-2 py-1.5 text-right font-semibold">Qty / Hours</th>
									<th scope="col" className="w-[13%] whitespace-nowrap px-2 py-1.5 text-right font-semibold">Unit Price ($)</th>
									<th scope="col" className="w-[13%] whitespace-nowrap px-2 py-1.5 text-right font-semibold">Line Total ($)</th>
									<th scope="col" className="w-[24%] px-2 py-1.5 font-semibold">Notes</th>
								</tr>
							</thead>
							<tbody>
								{page.rows.map(({ number, item }) => (
									<tr key={number} className={'h-8 border-b border-slate-300' + (number % 2 === 1 ? ' bg-[#eef2f8]' : '')}>
										<td className="px-2 text-center tabular-nums">{number}</td>
										<td className="px-2">{item?.description}</td>
										<td className="px-2 text-right tabular-nums">{item?.quantity}</td>
										<td className="px-2 text-right tabular-nums">{item && formatMoney(item.unitPriceCents)}</td>
										<td className="px-2 text-right tabular-nums">{item && formatMoney(item.lineTotalCents)}</td>
										<td className="px-2">{item?.notes}</td>
									</tr>
								))}
							</tbody>
						</table>

						{page.last && (
							<div>
								<div className="mt-4 ml-auto w-64">
									<div className="grid grid-cols-2 border-b border-slate-300 px-2 py-1">
										<span className="text-right text-slate-700">Parts &amp; labor subtotal:</span>
										<span className="text-right tabular-nums">{formatMoney(totals.totalCents)}</span>
									</div>
									<div className="grid grid-cols-2 border-b border-slate-300 px-2 py-1">
										<span className="text-right text-slate-700">Tax rate:</span>
										<span className="text-right"></span>
									</div>
									<div className="grid grid-cols-2 border-b border-slate-300 px-2 py-1">
										<span className="text-right text-slate-700">Sales tax ($):</span>
										<span className="text-right"></span>
									</div>
									<div className="grid grid-cols-2 border-y-4 border-[#1f3864] bg-[#f4b183] px-2 py-1 font-semibold">
										<span className="text-right">TOTAL DUE:</span>
										<span className="text-right tabular-nums">{formatMoney(totals.totalCents)}</span>
									</div>
								</div>

								<h2 className={'mt-4 ' + sectionHeading}>Payment &amp; notes</h2>
								<div className="grid grid-cols-2 gap-x-4 gap-y-1 bg-[#f3f6fb] px-2 py-1">
									<p><span className="text-slate-700">Payment method:</span> <span>{invoice.paymentMethodLabel}</span></p>
									<p><span className="text-slate-700">Amount paid ($):</span> <span className="tabular-nums">{formatMoney(totals.amountPaidCents)}</span></p>
									<p><span className="text-slate-700">Balance ($):</span> <span className="tabular-nums">{formatMoney(totals.balanceCents)}</span></p>
									<p className="text-right font-semibold">Thank you for your business!</p>
									<p className="col-span-2"><span className="text-slate-700">Notes:</span> <span className="whitespace-pre-line">{invoice.notes}</span></p>
								</div>
							</div>
						)}

						{page.pageCount > 1 && (
							<p className="mt-2 text-right text-slate-600">Page {page.pageNumber} of {page.pageCount}</p>
						)}
					</section>
				))}
			</div>
		</div>
	);
}
