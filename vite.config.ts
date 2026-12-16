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
			'/api': 'http://localhost:8080',
		},
	},
	test: {
		environment: 'jsdom',
	},
});
