import adapter from '@sveltejs/adapter-static';
import { sveltekit } from '@sveltejs/kit/vite';
import { defineConfig, loadEnv } from 'vite';

export default defineConfig(({ mode }) => {
	const env = loadEnv(mode, process.cwd(), '');
	// URL du backend Spring Boot, utilisée uniquement par le proxy du serveur de dev.
	const apiTarget = env.ITADAKI_API_URL ?? 'http://localhost:8080';

	return {
		plugins: [
			sveltekit({
				compilerOptions: {
					// Force runes mode for the project, except for libraries. Can be removed in svelte 6.
					runes: ({ filename }) =>
						filename.split(/[/\\]/).includes('node_modules') ? undefined : true
				},
				// SPA : build statique (ssr désactivé dans +layout.ts), fallback sur index.html.
				adapter: adapter({ fallback: 'index.html' })
			})
		],
		server: {
			port: 5173,
			strictPort: true,
			proxy: {
				// Le front appelle toujours /api/... ; en dev, Vite relaie vers Spring Boot
				// (pas de CORS nécessaire dans ce mode).
				'/api': { target: apiTarget, changeOrigin: true }
			}
		}
	};
});
