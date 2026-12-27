// What to do with the car details a VIN lookup returns.
import type { InvoiceFields } from './invoiceForm';
import type { VinDetails } from './types';

/** 17 letters and digits without I, O or Q; the same rule as InvoiceForm.java. */
export const isFullVin = (vin: string) => /^[A-HJ-NPR-Z0-9]{17}$/i.test(vin.trim());

const same = (typed: string, found: string | number | null) =>
	typed.trim() === '' || found === null || typed.trim().toLowerCase() === String(found).toLowerCase();

/** The car the VIN belongs to, when its year or make differs from what was typed; else null. */
export function vinMismatch(fields: InvoiceFields, vin: VinDetails): string | null {
	if (same(fields.vehicleYear, vin.year) && same(fields.vehicleMake, vin.make)) {
		return null;
	}
	return [vin.year, vin.make, vin.model].filter((part) => part !== null).join(' ');
}

/** Fills only blank fields, and nothing at all when the VIN looks like another car's. */
export function fillFromVin(fields: InvoiceFields, vin: VinDetails): Partial<InvoiceFields> {
	if (vinMismatch(fields, vin)) {
		return {};
	}
	const orFound = (typed: string, found: string | number | null) => (typed.trim() === '' ? String(found ?? '') : typed);
	return {
		vehicleYear: orFound(fields.vehicleYear, vin.year),
		vehicleMake: orFound(fields.vehicleMake, vin.make),
		vehicleModel: orFound(fields.vehicleModel, vin.model),
		// VIN records can list several trims in one long value; the field holds 50 characters.
		vehicleTrim: orFound(fields.vehicleTrim, vin.trim).slice(0, 50),
	};
}
