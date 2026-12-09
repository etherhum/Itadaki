<script lang="ts">
	let { value, target, size = 160 }: { value: number; target: number; size?: number } = $props();
	const stroke = 14;
	const r = $derived((size - stroke) / 2);
	const circumference = $derived(2 * Math.PI * r);
	const pct = $derived(target > 0 ? value / target : 0);
	const dash = $derived(circumference * Math.min(pct, 1));
	const over = $derived(pct > 1.05);
</script>

<div class="ring" style:width="{size}px" style:height="{size}px">
	<svg
		width={size}
		height={size}
		viewBox="0 0 {size} {size}"
		role="img"
		aria-label="{Math.round(value)} sur {target} kcal"
	>
		<circle
			cx={size / 2}
			cy={size / 2}
			{r}
			fill="none"
			stroke="var(--line)"
			stroke-width={stroke}
		/>
		<circle
			cx={size / 2}
			cy={size / 2}
			{r}
			fill="none"
			stroke={over ? 'var(--accent)' : 'var(--ok)'}
			stroke-width={stroke}
			stroke-linecap="round"
			stroke-dasharray="{dash} {circumference}"
			transform="rotate(-90 {size / 2} {size / 2})"
		/>
	</svg>
	<div class="center">
		<strong>{Math.round(value)}</strong>
		<span class="muted small">/ {target} kcal</span>
	</div>
</div>

<style>
	.ring {
		position: relative;
		flex-shrink: 0;
	}

	circle {
		transition: stroke-dasharray 0.6s ease;
	}

	.center {
		position: absolute;
		inset: 0;
		display: grid;
		place-content: center;
		text-align: center;
	}

	strong {
		font-size: 1.9rem;
		line-height: 1;
	}
</style>
