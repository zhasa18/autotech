// Picks one of a saved customer's vehicles, a new one, or none.
import { useState } from 'react';
import type { InvoiceFields } from '../invoiceForm';
import type { CustomerVehicle } from '../types';
import { useApi } from '../useApi';
import { SelectField } from './ui';

interface VehicleChoiceProps {
	customerId: number;
	fields: InvoiceFields;
	error?: string;
	onPick(vehicle: CustomerVehicle): void;
	/** Empties the vehicle fields, for both "New vehicle" and "No vehicle". */
	onClear(): void;
}

export function VehicleChoice({ customerId, fields, error, onPick, onClear }: VehicleChoiceProps) {
	const { data: vehicles, error: loadError } = useApi<CustomerVehicle[]>(`/api/customers/${customerId}/vehicles`);
	// With the fields still blank, this is all that tells "New vehicle" from "No vehicle".
	const [choseNew, setChoseNew] = useState(false);

	const typed = [fields.vehicleYear, fields.vehicleMake, fields.vehicleModel, fields.vehicleTrim, fields.vehiclePlate,
		fields.vehicleVin].some((value) => value.trim() !== '');
	const value = fields.vehicleId !== null ? String(fields.vehicleId) : typed || choseNew ? 'new' : 'none';
	const listed = vehicles?.some((vehicle) => vehicle.id === fields.vehicleId);

	function choose(next: string) {
		const vehicle = vehicles?.find((candidate) => String(candidate.id) === next);
		setChoseNew(next === 'new');
		if (vehicle) {
			onPick(vehicle);
		}
		else {
			onClear();
		}
	}

	return (
		<div className="md:max-w-md">
			<SelectField id="vehicleId" label="Customer's vehicles" value={value} onValueChange={choose} error={error}>
				{vehicles?.map((vehicle) => (
					<option key={vehicle.id} value={vehicle.id}>{label(vehicle)}</option>
				))}
				{/* Holds the selection while the list is loading or could not be loaded. */}
				{fields.vehicleId !== null && !listed && <option value={fields.vehicleId}>Current vehicle</option>}
				<option value="new">New vehicle</option>
				<option value="none">No vehicle</option>
			</SelectField>
			<p role="status" className="mt-1 text-xs text-stone-500">
				{loadError ? "Could not load this customer's vehicles." : !vehicles && 'Loading vehicles...'}
			</p>
		</div>
	);
}

// The plate tells apart two vehicles with the same description.
function label(vehicle: CustomerVehicle) {
	return [vehicle.description, vehicle.plate].filter(Boolean).join(' · ') || vehicle.vin || 'Unnamed vehicle';
}
