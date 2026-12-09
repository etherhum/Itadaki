<script lang="ts">
	import { API_BASE } from '../api/client.js';
	import type { ItemSource } from '../api/types.js';
	import { foodEmoji } from '../utils/foodEmoji.js';

	let {
		name,
		code = null,
		source = null,
		size = 36
	}: { name: string; code?: string | null; source?: ItemSource | null; size?: number } = $props();

	let failed = $state(false);
	// Photo seulement pour les produits Open Food Facts ; icône pour le reste ou en cas d'échec.
	const src = $derived(
		code && !failed && source === 'OFF_DUMP'
			? `${API_BASE}/foods/${encodeURIComponent(code)}/image`
			: null
	);
</script>

<span
	class="thumb"
	style:width="{size}px"
	style:height="{size}px"
	style:font-size="{size * 0.55}px"
>
	{#if src}
		<img {src} alt="" loading="lazy" onerror={() => (failed = true)} />
	{:else}
		<span aria-hidden="true">{foodEmoji(name)}</span>
	{/if}
</span>

<style>
	.thumb {
		display: inline-grid;
		place-items: center;
		flex-shrink: 0;
		border-radius: 8px;
		background: var(--surface-2);
		border: 1px solid var(--line);
		overflow: hidden;
		line-height: 1;
	}

	img {
		width: 100%;
		height: 100%;
		object-fit: cover;
		background: white;
	}
</style>
