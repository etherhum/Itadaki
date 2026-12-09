<script lang="ts">
	import type { DayPoint } from '../api/types.js';
	import { shortDate } from '../utils/format.js';

	let {
		days,
		target,
		mode = 'kcal'
	}: { days: DayPoint[]; target: number; mode?: 'kcal' | 'macros' } = $props();

	const W = 720;
	const H = 240;
	const pad = { l: 40, r: 10, t: 12, b: 28 };
	const innerW = W - pad.l - pad.r;
	const innerH = H - pad.t - pad.b;

	const max = $derived(
		Math.max(
			mode === 'kcal' ? target * 1.25 : 50,
			...days.map((d) =>
				mode === 'kcal' ? d.totals.kcal : d.totals.proteins + d.totals.carbs + d.totals.fat
			)
		) * 1.05
	);
	const slot = $derived(innerW / Math.max(1, days.length));
	const barW = $derived(Math.max(4, slot * 0.65));
	const y = (v: number) => pad.t + innerH - (v / max) * innerH;
	const ticks = $derived([0, 0.25, 0.5, 0.75, 1].map((f) => Math.round((max * f) / 10) * 10));
	const labelEvery = $derived(Math.ceil(days.length / 10));
</script>

<svg viewBox="0 0 {W} {H}" role="img" aria-label="Évolution de la consommation">
	{#each ticks as t (t)}
		<line x1={pad.l} x2={W - pad.r} y1={y(t)} y2={y(t)} class="grid" />
		<text x={pad.l - 6} y={y(t) + 4} text-anchor="end" class="axis">{t}</text>
	{/each}

	{#each days as d, i (d.date)}
		{@const x = pad.l + i * slot + (slot - barW) / 2}
		{#if mode === 'kcal'}
			{@const over = d.totals.kcal > target * 1.1}
			<rect
				{x}
				y={y(d.totals.kcal)}
				width={barW}
				height={Math.max(0, pad.t + innerH - y(d.totals.kcal))}
				rx="3"
				fill={d.mealCount === 0 ? 'transparent' : over ? 'var(--accent)' : 'var(--ok)'}
			>
				<title>{shortDate(d.date)} : {Math.round(d.totals.kcal)} kcal ({d.mealCount} repas)</title>
			</rect>
		{:else}
			{@const p = d.totals.proteins}
			{@const c = d.totals.carbs}
			{@const f = d.totals.fat}
			<g>
				<title>
					{shortDate(d.date)} : P {Math.round(p)} g · G {Math.round(c)} g · L {Math.round(f)} g
				</title>
				<rect {x} y={y(p)} width={barW} height={pad.t + innerH - y(p)} fill="var(--protein)" />
				<rect {x} y={y(p + c)} width={barW} height={y(p) - y(p + c)} fill="var(--carbs)" />
				<rect
					{x}
					y={y(p + c + f)}
					width={barW}
					height={y(p + c) - y(p + c + f)}
					fill="var(--fat)"
				/>
			</g>
		{/if}
		{#if i % labelEvery === 0}
			<text x={x + barW / 2} y={H - 8} text-anchor="middle" class="axis">{shortDate(d.date)}</text>
		{/if}
	{/each}

	{#if mode === 'kcal'}
		<line x1={pad.l} x2={W - pad.r} y1={y(target)} y2={y(target)} class="target" />
		<text x={W - pad.r} y={y(target) - 5} text-anchor="end" class="target-label">
			objectif {target}
		</text>
	{/if}
</svg>

<style>
	svg {
		width: 100%;
		height: auto;
		display: block;
	}

	.grid {
		stroke: var(--line);
		stroke-width: 1;
	}

	.axis {
		font-size: 11px;
		fill: var(--muted);
	}

	.target {
		stroke: var(--ink);
		stroke-dasharray: 5 4;
		stroke-width: 1.5;
	}

	.target-label {
		font-size: 11px;
		font-weight: 600;
		fill: var(--ink);
	}
</style>
