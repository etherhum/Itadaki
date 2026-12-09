<script lang="ts">
	import type { AnalysisDiff } from '../api/types.js';
	import { signed } from '../utils/format.js';

	let { diff }: { diff: AnalysisDiff } = $props();
	const deltas = $derived([
		{ label: 'kcal', value: diff.delta.kcal, unit: '' },
		{ label: 'protéines', value: diff.delta.proteins, unit: ' g' },
		{ label: 'glucides', value: diff.delta.carbs, unit: ' g' },
		{ label: 'lipides', value: diff.delta.fat, unit: ' g' }
	]);
	const nothing = $derived(
		!diff.dishChanged && !diff.added.length && !diff.removed.length && !diff.changed.length
	);
</script>

<div class="diff">
	<div class="small muted">Par rapport à la tentative n°{diff.fromAttempt}</div>
	{#if nothing}
		<p class="small muted">Aucun changement notable.</p>
	{:else}
		<ul>
			{#if diff.dishChanged}
				<li><span class="tag mod">plat</span> {diff.fromDish} → <strong>{diff.toDish}</strong></li>
			{/if}
			{#each diff.removed as r (r)}
				<li><span class="tag del">retiré</span> <s>{r}</s></li>
			{/each}
			{#each diff.added as a (a)}
				<li><span class="tag add">ajouté</span> {a}</li>
			{/each}
			{#each diff.changed as c (c.name)}
				<li>
					<span class="tag mod">modifié</span>
					{c.name} : {Math.round(c.gramsBefore)} → {Math.round(c.gramsAfter)} g ({Math.round(
						c.kcalBefore
					)} → {Math.round(c.kcalAfter)} kcal)
				</li>
			{/each}
		</ul>
	{/if}
	<div class="row">
		{#each deltas as d (d.label)}
			<span
				class="chip"
				class:ok={d.value < 0 && d.label !== 'protéines'}
				class:accent={d.value > 0 && d.label !== 'protéines'}
			>
				{signed(d.value, d.unit)}
				{d.label}
			</span>
		{/each}
	</div>
</div>

<style>
	.diff {
		display: grid;
		gap: 0.5rem;
		background: var(--surface-2);
		border: 1px dashed var(--line);
		border-radius: 10px;
		padding: 0.75rem;
	}

	ul {
		margin: 0;
		padding: 0;
		list-style: none;
		display: grid;
		gap: 0.3rem;
		font-size: 0.9rem;
	}

	.tag {
		display: inline-block;
		min-width: 4.2rem;
		text-align: center;
		font-size: 0.7rem;
		font-weight: 700;
		text-transform: uppercase;
		border-radius: 6px;
		padding: 0.1rem 0.35rem;
		margin-right: 0.3rem;
	}

	.add {
		background: var(--ok-soft);
		color: var(--ok);
	}

	.del {
		background: var(--accent-soft);
		color: var(--accent);
	}

	.mod {
		background: var(--warn-soft);
		color: var(--warn);
	}
</style>
