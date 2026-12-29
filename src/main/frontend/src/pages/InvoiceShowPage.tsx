import { Car, Mail, MapPin, Pencil, Phone, Plus, Printer, User } from 'lucide-react';
import { Link, useParams } from 'react-router';
import { ApiError } from '../api';
import { card, eyebrow, LoadError, NotFoundPage, PageHeader, primaryButton, secondaryButton, StatusBadge, TypeBadge, useTitle } from '../components/ui';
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

	const hasVehicle = [invoice.vehicleYear, invoice.vehicleMake, invoice.vehicleModel, invoice.vehicleTrim, invoice.vehiclePlate,
		invoice.vehicleVin].some((value) => value !== null);
	const { totals } = invoice;
	const hasParts = invoice.lineItems.some((line) => line.type === 'PART');

	const vehicleName = [invoice.vehicleYear, invoice.vehicleMake, invoice.vehicleModel, invoice.vehicleTrim].filter((v) => v !== null).join(' ');
	const paidPercent = totals.totalCents > 0
		? Math.min(100, Math.max(0, Math.round((totals.amountPaidCents / totals.totalCents) * 100)))
		: 100;

	return (
		<main>
			<PageHeader
				crumb={<><Link to="/invoices" className="hover:text-stone-900 hover:underline">Invoices</Link> / {invoice.formattedNumber}</>}
				title={`Invoice ${invoice.formattedNumber}`}
				badge={<StatusBadge totalCents={totals.totalCents} balanceCents={totals.balanceCents} />}
				subtitle={<>Issued {formatDate(invoice.invoiceDate)}{invoice.paymentMethodLabel && <> · Paid by {invoice.paymentMethodLabel}</>}</>}
				actions={
					<>
						<Link to={`/invoices/${invoice.id}/edit`} className={secondaryButton}><Pencil aria-hidden="true" className="size-4" /> Edit</Link>
						<Link to={`/invoices/${invoice.id}/print`} className={secondaryButton}><Printer aria-hidden="true" className="size-4" /> Print</Link>
						<Link to="/invoices/new" className={primaryButton}><Plus aria-hidden="true" className="size-4" /> New invoice</Link>
					</>
				}
			/>

			<div className="grid grid-cols-1 gap-6 px-4 py-6 md:px-10 md:py-8 lg:grid-cols-[minmax(0,1fr)_320px]">
				<div className="space-y-6">
					<div className="grid grid-cols-1 gap-6 md:grid-cols-2">
						<section className={card + ' p-5'}>
							<h2 className={eyebrow + ' flex items-center gap-2'}><User aria-hidden="true" className="size-4" /> Customer</h2>
							<p className="mt-3 text-lg font-semibold">{invoice.customerName}</p>
							<div className="mt-3 space-y-2 text-sm text-stone-600">
								{invoice.customerPhone && <p className="flex items-center gap-2.5"><Phone aria-hidden="true" className="size-4 text-stone-400" />{invoice.customerPhone}</p>}
								{invoice.customerEmail && <p className="flex items-center gap-2.5"><Mail aria-hidden="true" className="size-4 text-stone-400" />{invoice.customerEmail}</p>}
								{invoice.customerAddress && <p className="flex items-center gap-2.5"><MapPin aria-hidden="true" className="size-4 shrink-0 text-stone-400" />{invoice.customerAddress}</p>}
							</div>
						</section>

						{hasVehicle && (
							<section className={card + ' p-5'}>
								<h2 className={eyebrow + ' flex items-center gap-2'}><Car aria-hidden="true" className="size-4" /> Vehicle</h2>
								{vehicleName && <p className="mt-3 text-lg font-semibold">{vehicleName}</p>}
								<dl className="mt-3 grid grid-cols-2 gap-3 text-sm">
									{invoice.vehiclePlate && (
										<div>
											<dt className="text-xs text-stone-500">Plate</dt>
											<dd className="mt-0.5"><span className="rounded border border-stone-300 bg-stone-50 px-1.5 py-0.5 font-mono text-xs font-semibold">{invoice.vehiclePlate}</span></dd>
										</div>
									)}
									{invoice.odometer !== null && (
										<div>
											<dt className="text-xs text-stone-500">Odometer</dt>
											<dd className="mt-0.5 font-medium"><span className="tabular-nums">{formatMiles(invoice.odometer)}</span> miles</dd>
										</div>
									)}
									{invoice.vehicleVin && (
										<div className="col-span-2">
											<dt className="text-xs text-stone-500">VIN</dt>
											<dd className="mt-0.5 font-mono text-xs">{invoice.vehicleVin}</dd>
										</div>
									)}
								</dl>
							</section>
						)}
					</div>

					<section className="overflow-hidden rounded-2xl border border-stone-200 bg-white shadow-sm">
						<div className="flex items-center justify-between px-5 py-4">
							<h2 className="font-semibold">Work performed</h2>
							<span className="text-sm text-stone-500">{invoice.lineItems.length} {invoice.lineItems.length === 1 ? 'item' : 'items'}</span>
						</div>
						<div className="overflow-x-auto">
							<table className="w-full text-left text-sm">
								<thead className="bg-stone-50 text-xs text-stone-500">
									<tr>
										<th scope="col" className="py-2.5 pr-3 pl-5 font-medium">Description</th>
										<th scope="col" className="px-3 font-medium">Type</th>
										<th scope="col" className="px-3 text-right font-medium">Qty / hours</th>
										<th scope="col" className="px-3 text-right font-medium">Unit price</th>
										<th scope="col" className="pr-5 pl-3 text-right font-medium">Total</th>
									</tr>
								</thead>
								<tbody className="divide-y divide-stone-100">
									{invoice.lineItems.map((line, index) => (
										<tr key={index}>
											<td className="py-3.5 pr-3 pl-5">
												<span className="font-medium">{line.description}</span>
												{line.notes && <small className="block text-xs text-stone-500">{line.notes}</small>}
											</td>
											<td className="px-3"><TypeBadge label={line.typeLabel} /></td>
											<td className="px-3 text-right tabular-nums text-stone-600">{line.flat ? '—' : line.quantity}</td>
											<td className="px-3 text-right tabular-nums text-stone-600">{line.flat ? '—' : formatMoney(line.unitPriceCents)}</td>
											<td className="pr-5 pl-3 text-right font-medium tabular-nums">{formatMoney(line.lineTotalCents)}</td>
										</tr>
									))}
								</tbody>
							</table>
						</div>
					</section>

					{invoice.notes && (
						<section className="rounded-2xl border border-amber-200 bg-amber-50/60 p-5">
							<h2 className="text-xs font-semibold uppercase tracking-wider text-amber-800">Notes</h2>
							<p className="mt-2 whitespace-pre-line text-sm text-stone-700">{invoice.notes}</p>
						</section>
					)}
				</div>

				<aside>
					<section className="rounded-2xl bg-stone-950 p-6 text-white shadow-xl lg:sticky lg:top-6">
						<h2 className="sr-only">Totals</h2>
						<p className="text-sm text-stone-400">Balance due</p>
						<p className="mt-1 text-4xl font-bold tracking-tight tabular-nums">{formatMoney(totals.balanceCents)}</p>
						<div className="mt-4 h-2 overflow-hidden rounded-full bg-white/10" aria-hidden="true">
							<div className="h-full rounded-full bg-orange-500" style={{ width: `${paidPercent}%` }} />
						</div>
						<p className="mt-2 flex justify-between text-xs text-stone-400">
							<span>{formatMoney(totals.amountPaidCents)} paid</span>
							<span>{paidPercent}%</span>
						</p>
						<dl className="mt-6 space-y-2.5 border-t border-white/10 pt-5 text-sm">
							{hasParts && <div className="flex justify-between"><dt className="text-stone-400">Parts</dt><dd className="tabular-nums">{formatMoney(totals.partsCents)}</dd></div>}
							<div className="flex justify-between"><dt className="text-stone-400">Labor</dt><dd className="tabular-nums">{formatMoney(totals.laborCents)}</dd></div>
							<div className="flex justify-between border-t border-white/10 pt-2.5 font-semibold"><dt>Total</dt><dd className="tabular-nums">{formatMoney(totals.totalCents)}</dd></div>
							<div className="flex justify-between">
								<dt className="text-stone-400">Paid{invoice.paymentMethodLabel && ` (${invoice.paymentMethodLabel})`}</dt>
								<dd className="tabular-nums text-emerald-400">{formatMoney(totals.amountPaidCents)}</dd>
							</div>
						</dl>
					</section>
				</aside>
			</div>
		</main>
	);
}
