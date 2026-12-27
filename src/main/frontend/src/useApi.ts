import { useEffect, useState } from 'react';
import { api } from './api';

/** Loads JSON from the API whenever path changes. A null path loads nothing. */
export function useApi<T>(path: string | null) {
	const [state, setState] = useState<{ path: string | null; data?: T; error?: unknown }>({ path });

	useEffect(() => {
		if (path === null) {
			return;
		}
		let current = true;
		api.get<T>(path).then(
			(data) => current && setState({ path, data }),
			(error) => current && setState({ path, error }),
		);
		return () => {
			current = false;
		};
	}, [path]);

	// Ignore a result that belongs to the previous path while the new one loads.
	return state.path === path ? state : { path };
}
