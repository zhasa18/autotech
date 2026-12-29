import tailwindcss from '@tailwindcss/vite';
import react from '@vitejs/plugin-react';
import { defineConfig } from 'vitest/config';

// The React app lives in src/main/frontend. `npm run build` (run by Maven) writes it into
// target/classes/static, where Spring Boot serves it as static files.
export default defineConfig({
	root: 'src/main/frontend',
	plugins: [react(), tailwindcss()],
	build: {
		outDir: '../../../target/classes/static',
		emptyOutDir: true,
	},
	server: {
		port: 3000,
		// `npm run dev` serves the app on :3000 with hot reload and passes API calls to the
		// Spring Boot app on :8080, so cookies (session and CSRF) work as in production.
		proxy: {
			// Not localhost: Node may try ::1 first, and the dev app listens on 127.0.0.1 only.
			// Don't run Vite with --host: this proxy would expose the app, and its dev login, to the network.
			'/api': 'http://127.0.0.1:8080',
		},
	},
	test: {
		environment: 'jsdom',
	},
});
