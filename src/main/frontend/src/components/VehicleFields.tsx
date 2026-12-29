// The vehicle part of the invoice form. Year, make and model offer a list to pick from but
// also accept anything typed, for cars the list doesn't have.
import { useEffect, useRef, useState, type ReactNode } from 'react';
import { api } from '../api';
import type { InvoiceFields } from '../invoiceForm';
import type { VinDetails } from '../types';
import { useApi } from '../useApi';
import { fillFromVin, isFullVin, vinMismatch } from '../vehicle';
import { TextField } from './ui';

const OLDEST_LISTED_YEAR = 1950;

interface VehicleFieldsProps {
	fields: InvoiceFields;
	errors: Record<string, string>;
	/** Takes a function of the latest fields, because VIN lookups finish after more typing. */
	onChange(change: (current: InvoiceFields) => Partial<InvoiceFields>): void;
}

export function VehicleFields({ fields, errors, onChange }: VehicleFieldsProps) {
	const { data: makes = [] } = useApi<string[]>('/api/vehicle-catalog/makes');
	const findMake = (text: string) => makes.find((make) => make.toLowerCase() === text.trim().toLowerCase());

	const make = findMake(fields.vehicleMake);
	const { data: models = [] } = useApi<string[]>(modelsPath(make, fields.vehicleYear.trim()));

	// The last make from the list, so switching from one make to another can clear the old
	// model. Correcting a misspelled make keeps the model.
	const lastMake = useRef(make);
	useEffect(() => {
		if (make) {
			lastMake.current = make;
		}
	}, [make]);

	function changeMake(value: string) {
		const next = findMake(value);
		const switched = next && lastMake.current && next !== lastMake.current;
		onChange(() => (switched ? { vehicleMake: value, vehicleModel: '', vehicleTrim: '' } : { vehicleMake: value }));
	}

	const [vinResult, setVinResult] = useState<{ vin: string; details: VinDetails } | null>(null);
	const latestVin = useRef(fields.vehicleVin);
	// The VIN also changes when a saved vehicle is picked, which makes an earlier lookup stale.
	useEffect(() => {
		latestVin.current = fields.vehicleVin;
	}, [fields.vehicleVin]);

	async function changeVin(value: string) {
		onChange(() => ({ vehicleVin: value }));
		latestVin.current = value;
		setVinResult(null);
		if (!isFullVin(value)) {
			return;
		}
		try {
			const details = await api.get<VinDetails>(`/api/vehicle-catalog/vins/${value.trim()}`);
			if (latestVin.current === value) {
				setVinResult({ vin: value, details });
				onChange((current) => fillFromVin(current, details));
			}
		}
		catch {
			// The lookup is only a shortcut; the details can still be typed.
		}
	}

	const mismatch = vinResult?.vin === fields.vehicleVin ? vinMismatch(fields, vinResult.details) : null;
	const years = Array.from({ length: new Date().getFullYear() + 2 - OLDEST_LISTED_YEAR }, (_, i) => String(OLDEST_LISTED_YEAR + i)).reverse();

	return (
		<>
			<TextField id="vehicleYear" label="Year" inputMode="numeric" list="vehicle-years" autoComplete="off" value={fields.vehicleYear}
				onValueChange={(value) => onChange(() => ({ vehicleYear: value }))} error={errors.vehicleYear} maxLength={4} />
			<Options id="vehicle-years" values={years} />
			<TextField id="vehicleMake" label="Make" list="vehicle-makes" autoComplete="off" value={fields.vehicleMake}
				onValueChange={changeMake} error={errors.vehicleMake} maxLength={50} />
			<Options id="vehicle-makes" values={makes} />
			<TextField id="vehicleModel" label="Model" list="vehicle-models" autoComplete="off" value={fields.vehicleModel}
				onValueChange={(value) => onChange(() => ({ vehicleModel: value }))} error={errors.vehicleModel} maxLength={50} />
			<Options id="vehicle-models" values={models} />
			<TextField id="vehicleTrim" label="Trim (optional)" autoComplete="off" value={fields.vehicleTrim}
				onValueChange={(value) => onChange(() => ({ vehicleTrim: value }))} error={errors.vehicleTrim} maxLength={50} />
			<TextField id="vehiclePlate" label="License plate" value={fields.vehiclePlate}
				onValueChange={(value) => onChange(() => ({ vehiclePlate: value }))} error={errors.vehiclePlate} maxLength={15} />
			<div>
				<TextField id="vehicleVin" label="VIN" value={fields.vehicleVin} onValueChange={changeVin} error={errors.vehicleVin} maxLength={17} />
				<Hint>{mismatch ? `This VIN is for a ${mismatch}. Check the vehicle details.` : 'A full VIN fills in blank vehicle details.'}</Hint>
			</div>
		</>
	);
}

// Null while there is nothing to look up: no listed make yet, or a half-typed year.
function modelsPath(make: string | undefined, year: string): string | null {
	if (!make || (year !== '' && !/^(19|20)\d\d$/.test(year))) {
		return null;
	}
	const query = new URLSearchParams(year ? { make, year } : { make });
	return `/api/vehicle-catalog/models?${query}`;
}

function Options({ id, values }: { id: string; values: string[] }) {
	return <datalist id={id}>{values.map((value) => <option key={value} value={value} />)}</datalist>;
}

function Hint({ children }: { children: ReactNode }) {
	return <p role="status" className="mt-1 text-xs text-stone-500">{children}</p>;
}
