import type { ReactNode } from 'react';
import { Link, useParams } from 'react-router';
import { ApiError } from '../api';
import { Box, eyebrow, LoadError, NotFoundPage, PageHeader, pageColumn, primaryButton, secondaryButton, StatusBadge, tableHead, TypeBadge, useTitle } from '../components/ui';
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
	const detail = (label: string, value: ReactNode) => (
		<>
			<dt className={eyebrow + ' pt-0.5 text-[13px]'}>{label}</dt>
			<dd>{value}</dd>
		</>
	);

	return (
		<main className={pageColumn}>
			<PageHeader
				crumb={<><Link to="/invoices" className="hover:text-ink hover:underline">Invoices</Link> / {invoice.formattedNumber}</>}
				title={`Invoice ${invoice.formattedNumber}`}
				badge={<StatusBadge totalCents={totals.totalCents} balanceCents={totals.balanceCents} />}
				subtitle={<>Dated {formatDate(invoice.invoiceDate)}{invoice.paymentMethodLabel && <> · Paid by {invoice.paymentMethodLabel}</>}</>}
				actions={
					<div className="grid w-full grid-cols-3 gap-2 sm:flex sm:w-auto sm:gap-3">
						<Link to={`/invoices/${invoice.id}/edit`} className={secondaryButton}>Edit</Link>
						<Link to={`/invoices/${invoice.id}/print`} className={secondaryButton}>Print</Link>
						<Link to="/invoices/new" className={primaryButton}><span className="sm:hidden">New</span><span className="hidden sm:inline">New invoice</span></Link>
					</div>
				}
			/>

			<div className="grid grid-cols-1 gap-5 lg:grid-cols-[minmax(0,1fr)_minmax(0,1fr)_330px]">
				{/* Balance first on phones, in the right-hand column on wide screens. */}
				<section className="self-start border-2 border-ink bg-white shadow-block lg:col-start-3 lg:row-span-2 lg:row-start-1">
					<div className="bg-maroon px-5 py-4 text-white">
						<h2 className="font-display text-[15px] font-semibold uppercase tracking-widest text-maroon-light">Balance due</h2>
						<p className="font-display text-[44px] leading-none font-bold tabular-nums">{formatMoney(totals.balanceCents)}</p>
					</div>
					<dl className="space-y-2 px-5 py-4 text-[15px]">
						{hasParts && <div className="flex justify-between"><dt>Parts</dt><dd className="tabular-nums">{formatMoney(totals.partsCents)}</dd></div>}
						<div className="flex justify-between"><dt>Labor</dt><dd className="tabular-nums">{formatMoney(totals.laborCents)}</dd></div>
						<div className="flex justify-between border-t-2 border-ink pt-2 font-semibold"><dt>Total</dt><dd className="tabular-nums">{formatMoney(totals.totalCents)}</dd></div>
						<div className="flex justify-between">
							<dt>Paid{invoice.paymentMethodLabel && ` (${invoice.paymentMethodLabel})`}</dt>
							<dd className="tabular-nums">{formatMoney(totals.amountPaidCents)}</dd>
						</div>
					</dl>
				</section>

				<Box title="Customer" className={hasVehicle ? '' : 'lg:col-span-2'}>
					<dl className="grid grid-cols-[110px_1fr] gap-y-1.5 text-[15px]">
						{detail('Name', <b>{invoice.customerName}</b>)}
						{invoice.customerPhone && detail('Phone', <a href={`tel:${invoice.customerPhone}`} className="underline-offset-2 hover:underline">{invoice.customerPhone}</a>)}
						{invoice.customerEmail && detail('Email', <span className="break-all">{invoice.customerEmail}</span>)}
						{invoice.customerAddress && detail('Address', invoice.customerAddress)}
					</dl>
				</Box>

				{hasVehicle && (
					<Box title="Vehicle">
						<dl className="grid grid-cols-[110px_1fr] gap-y-1.5 text-[15px]">
							{vehicleName && detail('Vehicle', <b>{vehicleName}</b>)}
							{invoice.vehiclePlate && detail('Plate', invoice.vehiclePlate)}
							{invoice.vehicleVin && detail('VIN', <span className="break-all tracking-wide">{invoice.vehicleVin}</span>)}
							{invoice.odometer !== null && detail('Odometer', <><span className="tabular-nums">{formatMiles(invoice.odometer)}</span> miles</>)}
						</dl>
					</Box>
				)}

				<section className="border-2 border-ink bg-white lg:col-span-2">
					<h2 className="sr-only">Work performed</h2>
					{/* Phones: one line per item. */}
					<ul className="md:hidden">
						{invoice.lineItems.map((line, index) => (
							<li key={index} className="flex justify-between gap-3 border-t border-rule px-4 py-2.5 first:border-t-0">
								<div className="min-w-0">
									<div className="font-semibold">{line.description}</div>
									<div className="text-[13px] text-muted">
										<TypeBadge label={line.typeLabel} />
										{!line.flat && <> · {line.quantity} × {formatMoney(line.unitPriceCents)}</>}
										{line.notes && <> · {line.notes}</>}
									</div>
								</div>
								<div className="shrink-0 font-semibold tabular-nums">{formatMoney(line.lineTotalCents)}</div>
							</li>
						))}
					</ul>
					<div className="hidden overflow-x-auto md:block">
						<table className="w-full text-[15px]">
							<thead className={tableHead}>
								<tr>
									<th scope="col" className="px-4 py-2 font-semibold">Description</th>
									<th scope="col" className="px-3 font-semibold">Type</th>
									<th scope="col" className="px-3 text-right font-semibold">Qty / hrs</th>
									<th scope="col" className="px-3 text-right font-semibold">Unit price</th>
									<th scope="col" className="px-4 text-right font-semibold">Total</th>
								</tr>
							</thead>
							<tbody>
								{invoice.lineItems.map((line, index) => (
									<tr key={index} className="border-t border-rule even:bg-cream-light">
										<td className="px-4 py-2.5">
											<span className="font-semibold">{line.description}</span>
											{line.notes && <small className="block text-[13px] text-muted">{line.notes}</small>}
										</td>
										<td className="px-3"><TypeBadge label={line.typeLabel} /></td>
										<td className="px-3 text-right tabular-nums">{line.flat ? '—' : line.quantity}</td>
										<td className="px-3 text-right tabular-nums">{line.flat ? '—' : formatMoney(line.unitPriceCents)}</td>
										<td className="px-4 text-right font-semibold tabular-nums">{formatMoney(line.lineTotalCents)}</td>
									</tr>
								))}
							</tbody>
						</table>
					</div>
					{invoice.notes && (
						<div className="border-t-2 border-ink px-4 py-3">
							<h3 className={eyebrow + ' text-[13px]'}>Notes</h3>
							<p className="mt-1 whitespace-pre-line text-[15px]">{invoice.notes}</p>
						</div>
					)}
				</section>
			</div>
		</main>
	);
}
