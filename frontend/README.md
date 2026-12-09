# Itadaki · frontend

SvelteKit 3 (Svelte 5 en mode runes, TypeScript), buildé en **SPA statique** (`adapter-static`, `ssr = false`).

```bash
npm install
npm run dev      # http://localhost:5173 ; /api/* relayé vers http://localhost:8080
npm run check    # svelte-check
npm run lint     # prettier + eslint
npm run build    # sortie statique dans build/
```

- Les appels REST passent par `src/lib/api/client.ts` (`fetch` sur `/api/...`).
- En dev, le proxy Vite (`vite.config.ts`) évite tout problème de CORS. La cible se change via `ITADAKI_API_URL`.

Voir `.env.example`.
