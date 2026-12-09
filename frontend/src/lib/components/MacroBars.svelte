<script lang="ts">
	import type { Nutrients, NutritionTargets } from '../api/types.js';

	let { totals, targets = null }: { totals: Nutrients; targets?: NutritionTargets | null } =
		$props();

	const rows = $derived([
		{
			key: 'Protéines',
			value: totals.proteins,
			target: targets?.proteinsG,
			color: 'var(--protein)'
		},
		{ key: 'Glucides', value: totals.carbs, target: targets?.carbsG, color: 'var(--carbs)' },
		{ key: 'Lipides', value: totals.fat, target: targets?.fatG, color: 'var(--fat)' },
		{ key: 'Fibres', value: totals.fiber, target: targets?.fiberG, color: 'var(--fiber)' }
	]);
	const energy = $derived(Math.max(1, 4 * totals.proteins + 4 * totals.carbs + 9 * totals.fat));
</script>

<div class="bars">
	{#each rows as row (row.key)}
		{@const pct = row.target
			? Math.min(100, (row.value / row.target) * 100)
			: row.key === 'Fibres'
				? Math.min(100, row.value * 3)
				: ((row.key === 'Lipides' ? 9 : 4) * row.value * 100) / energy}
		<div class="bar">
			<div class="label">
				<span><i style:background={row.color}></i>{row.key}</span>
				<span class="num">
					<strong>{Math.round(row.value)} g</strong>{#if row.target}<span class="muted">
							/ {row.target} g
						</span>{/if}
				</span>
			</div>
			<div class="track">
				<div class="fill" style:width="{pct}%" style:background={row.color}></div>
			</div>
		</div>
	{/each}
</div>

<style>
	.bars {
		display: grid;
		gap: 0.65rem;
	}

	.label {
		display: flex;
		justify-content: space-between;
		font-size: 0.88rem;
		margin-bottom: 0.25rem;
	}

	i {
		display: inline-block;
		width: 0.6rem;
		height: 0.6rem;
		border-radius: 50%;
		margin-right: 0.4rem;
	}

	.num {
		font-variant-numeric: tabular-nums;
	}

	.track {
		height: 8px;
		background: var(--surface-2);
		border: 1px solid var(--line);
		border-radius: 999px;
		overflow: hidden;
	}

	.fill {
		height: 100%;
		border-radius: 999px;
		transition: width 0.5s ease;
	}
</style>
