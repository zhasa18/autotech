import type { ReactNode } from 'react';
import { Link, useParams } from 'react-router';
import { ApiError } from '../api';
import { LoadError, NotFoundPage, primaryButton, useTitle } from '../components/ui';
import { formatDate, formatMiles, formatMoney } from '../money';
import type { PrintResponse } from '../types';
import { useApi } from '../useApi';

const label = 'font-display text-[12px] font-semibold uppercase tracking-wider';
const boxTitle = 'border-b-2 border-black px-3 py-1 font-display text-[13px] font-bold uppercase tracking-widest';
const detailList = 'grid grid-cols-[1.1in_1fr] gap-y-1 px-3 py-2';
const totalRow = 'flex justify-between border-b border-black/40 px-3 py-1';
const printLink = 'font-display text-base font-semibold uppercase tracking-wider text-ink underline hover:text-maroon';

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

	const detail = (name: string, value: ReactNode) => (
		<>
			<dt className={label}>{name}</dt>
			<dd>{value}</dd>
		</>
	);

	// The paper itself is black ink on white only, so it prints well in black and white.
	return (
		<div className="min-h-screen bg-[#d9cfbd] text-xs text-black print:bg-white">
			<div className="mx-auto max-w-[8.5in] px-2 py-6 print:max-w-none print:p-0">
				{!shop.configured && (
					<div role="status" className="mb-4 border-2 border-ink bg-gold/30 p-3 text-sm print:hidden">
						Shop details aren't set up yet. <Link to="/settings" className="font-semibold underline">Add them in Settings.</Link>
					</div>
				)}
				<div className="mb-4 flex flex-wrap items-center justify-between gap-3 print:hidden">
					<div className="flex flex-wrap gap-4">
						<Link to={`/invoices/${invoice.id}`} className={printLink}>← Back to invoice</Link>
						<Link to="/invoices" className={printLink}>All invoices</Link>
						<Link to="/settings" className={printLink}>Settings</Link>
					</div>
					<button type="button" onClick={() => window.print()} className={primaryButton}>Print</button>
				</div>

				{pages.map((page) => (
					<section key={page.pageNumber}
						className={'mb-6 flex min-h-[11in] flex-col bg-white p-[0.5in] shadow-xl print:mb-0 print:min-h-0 print:p-0 print:shadow-none' + (page.last ? '' : ' break-after-page')}>
						{page.first ? (
							<div>
								<div className="flex items-stretch border-2 border-black">
									<div className="flex-1 px-4 py-3">
										{shop.configured && (
											<>
												<h1 className="font-display text-[26px] leading-none font-bold uppercase tracking-wide">{shop.name}</h1>
												{shop.tagline && <p className="mt-1">{shop.tagline}</p>}
											</>
										)}
										{(shop.address || shop.phone) && (
											<p className="mt-2">{[shop.address, shop.phone].filter(Boolean).join(' · ')}</p>
										)}
									</div>
									<div className="w-[2.1in] border-l-2 border-black px-4 py-3 text-right">
										<p className="font-display text-[28px] leading-none font-bold uppercase tracking-wide">Invoice</p>
										<p className="mt-1 font-display text-[20px] font-bold">{invoice.formattedNumber}</p>
										<p className="mt-1">{formatDate(invoice.invoiceDate)}</p>
									</div>
								</div>

								<div className="mt-3 grid grid-cols-2 border-2 border-black">
									<div>
										<h2 className={boxTitle}>Customer</h2>
										<dl className={detailList}>
											{detail('Name', <b>{invoice.customerName}</b>)}
											{invoice.customerPhone && detail('Phone', invoice.customerPhone)}
											{invoice.customerAddress && detail('Address', invoice.customerAddress)}
										</dl>
									</div>
									<div className="border-l-2 border-black">
										<h2 className={boxTitle}>Vehicle</h2>
										<dl className={detailList}>
											{vehicleName && detail('Vehicle', <b>{vehicleName}</b>)}
											{vehicleDetails && detail('Plate · miles', vehicleDetails)}
											{invoice.vehicleVin && detail('VIN', invoice.vehicleVin)}
											{detail('Payment', invoice.paymentMethodLabel ?? 'Not paid yet')}
										</dl>
									</div>
								</div>
							</div>
						) : (
							<p className="mb-3 text-center font-display text-sm font-semibold uppercase tracking-wider">
								{(shop.configured ? `${shop.name} — ` : '') + `${invoice.formattedNumber} (continued) — Page ${page.pageNumber} of ${page.pageCount}`}
							</p>
						)}

						<table className="mt-3 w-full table-fixed border-2 border-black text-left">
							<thead>
								<tr className="border-b-2 border-black font-display text-[13px] uppercase tracking-widest">
									<th scope="col" className="w-[5%] px-2 py-1.5 font-bold">#</th>
									<th scope="col" className="font-bold">Description</th>
									<th scope="col" className="w-[9%] font-bold">Type</th>
									<th scope="col" className="w-[10%] text-right font-bold">Qty / hrs</th>
									<th scope="col" className="w-[13%] text-right font-bold">Unit price</th>
									<th scope="col" className="w-[14%] px-2 text-right font-bold">Amount</th>
								</tr>
							</thead>
							<tbody>
								{page.rows.flatMap(({ number, item }) => item ? [(
									<tr key={number} className="break-inside-avoid border-t border-black/40 first:border-t-0">
										<td className="px-2 py-2 align-top tabular-nums">{number}</td>
										<td className="py-2 pr-2 align-top">
											<span className="font-semibold">{item.description}</span>
											{item.notes && <span className="block text-[11px]">{item.notes}</span>}
										</td>
										<td className="py-2 align-top">{item.typeLabel}</td>
										<td className="py-2 text-right align-top tabular-nums">{item.flat ? '—' : item.quantity}</td>
										<td className="py-2 text-right align-top tabular-nums">{item.flat ? '—' : formatMoney(item.unitPriceCents)}</td>
										<td className="px-2 py-2 text-right align-top font-semibold tabular-nums">{formatMoney(item.lineTotalCents)}</td>
									</tr>
								)] : [])}
							</tbody>
						</table>

						{page.last && (
							<div className="mt-3 grid grid-cols-[1fr_2.6in] gap-3 break-inside-avoid">
								<div className="border-2 border-black">
									<h2 className={boxTitle}>Notes</h2>
									<p className="whitespace-pre-line px-3 py-2">{invoice.notes}</p>
								</div>
								<dl className="border-2 border-black">
									{hasParts && <div className={totalRow}><dt>Parts</dt><dd className="tabular-nums">{formatMoney(totals.partsCents)}</dd></div>}
									<div className={totalRow}><dt>Labor</dt><dd className="tabular-nums">{formatMoney(totals.laborCents)}</dd></div>
									<div className={totalRow}><dt>Sales tax</dt><dd></dd></div>
									<div className={totalRow + ' font-semibold'}><dt>Total</dt><dd className="tabular-nums">{formatMoney(totals.totalCents)}</dd></div>
									<div className={totalRow}>
										<dt>Paid{invoice.paymentMethodLabel && ` (${invoice.paymentMethodLabel})`}</dt>
										<dd className="tabular-nums">{formatMoney(totals.amountPaidCents)}</dd>
									</div>
									<div className="flex items-center justify-between border-t-4 border-double border-black px-3 py-2">
										<dt className="font-display text-[15px] font-bold uppercase tracking-widest">Balance due</dt>
										<dd className="font-display text-[24px] font-bold tabular-nums">{formatMoney(totals.balanceCents)}</dd>
									</div>
								</dl>
							</div>
						)}

						<div className="mt-auto flex items-end justify-between gap-6 border-t-2 border-black pt-3">
							{page.last ? (
								<div>
									<p className="font-display text-base font-bold uppercase tracking-wide">Thank you for your business!</p>
									{shop.phone && <p>Questions about this invoice? Call {shop.phone}.</p>}
								</div>
							) : <span />}
							{page.pageCount > 1 && <p>Page {page.pageNumber} of {page.pageCount}</p>}
						</div>
					</section>
				))}
			</div>
		</div>
	);
}
