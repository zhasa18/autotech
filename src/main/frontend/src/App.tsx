import { Navigate, Route, Routes } from 'react-router';
import { RequireAuth } from './auth';
import { NavLayout } from './components/NavBar';
import { NotFoundPage } from './components/ui';
import InvoiceFormPage from './pages/InvoiceFormPage';
import InvoiceListPage from './pages/InvoiceListPage';
import InvoicePrintPage from './pages/InvoicePrintPage';
import InvoiceShowPage from './pages/InvoiceShowPage';
import LoginPage from './pages/LoginPage';
import SettingsPage from './pages/SettingsPage';

// Page routes. Spring's SpaController must list the same paths so a refresh on any of
// them loads the app.
export default function App() {
	return (
		<Routes>
			<Route path="/login" element={<LoginPage />} />
			<Route element={<RequireAuth />}>
				<Route path="/" element={<Navigate to="/invoices" replace />} />
				{/* The print view stays bare so it looks like the paper invoice. */}
				<Route path="/invoices/:id/print" element={<InvoicePrintPage />} />
				<Route element={<NavLayout />}>
					<Route path="/invoices" element={<InvoiceListPage />} />
					<Route path="/invoices/new" element={<InvoiceFormPage />} />
					<Route path="/invoices/:id" element={<InvoiceShowPage />} />
					<Route path="/invoices/:id/edit" element={<InvoiceFormPage />} />
					<Route path="/settings" element={<SettingsPage />} />
					<Route path="*" element={<NotFoundPage />} />
				</Route>
			</Route>
		</Routes>
	);
}
