<script lang="ts">
	import type { AnalysisView } from '../api/types.js';
	import { SOURCES } from '../utils/format.js';
	import FoodThumb from './FoodThumb.svelte';
	import MacroBars from './MacroBars.svelte';
	import ScoreBadge from './ScoreBadge.svelte';

	let { analysis }: { analysis: AnalysisView } = $props();
	let showScore = $state(false);
	const confidencePct = $derived(Math.round(analysis.confidence * 100));
</script>

<div class="panel">
	<div class="spread">
		<div>
			<h2>{analysis.dishName}</h2>
			<div class="row small">
				{#if analysis.cuisine}<span class="chip">{analysis.cuisine}</span>{/if}
				<span
					class="chip"
					class:ok={confidencePct >= 75}
					class:warn={confidencePct < 75}
					title="Confiance de l'IA dans l'identification"
				>
					confiance {confidencePct} %
				</span>
				<span class="muted">{Math.round(analysis.totalGrams)} g dans l'assiette</span>
			</div>
		</div>
		<button class="score" onclick={() => (showScore = !showScore)} title="Détail du score">
			<ScoreBadge grade={analysis.score.grade} score={analysis.score.score} size="lg" />
		</button>
	</div>

	{#if analysis.description}<p class="muted">{analysis.description}</p>{/if}

	{#if showScore}
		<div class="score-detail small">
			<strong>Score d'équilibre : {analysis.score.score}/100</strong>
			<ul>
				{#each analysis.score.positives as p (p)}<li class="pos">＋ {p}</li>{/each}
				{#each analysis.score.negatives as n (n)}<li class="neg">－ {n}</li>{/each}
			</ul>
		</div>
	{/if}

	<div class="totals">
		<div class="kcal">
			<strong>{Math.round(analysis.totals.kcal)}</strong>
			<span class="muted">kcal</span>
		</div>
		<div class="macros"><MacroBars totals={analysis.totals} /></div>
	</div>

	<table>
		<thead>
			<tr>
				<th>Ingrédient</th>
				<th class="num">Poids</th>
				<th class="num">kcal</th>
				<th class="num">P</th>
				<th class="num">G</th>
				<th class="num">L</th>
				<th>Source</th>
			</tr>
		</thead>
		<tbody>
			{#each analysis.items as item (item.id)}
				<tr>
					<td>
						<div class="ingredient">
							<FoodThumb
								name={item.foodName ?? item.name}
								code={item.foodCode}
								source={item.source}
							/>
							<div>
								{item.name}
								{#if item.foodName && item.foodName !== item.name}<div class="muted small">
										≈ {item.foodName}
									</div>{/if}
								{#if item.note}<div class="note small">{item.note}</div>{/if}
							</div>
						</div>
					</td>
					<td class="num">{Math.round(item.grams)} g</td>
					<td class="num"><strong>{Math.round(item.nutrients.kcal)}</strong></td>
					<td class="num">{Math.round(item.nutrients.proteins)}</td>
					<td class="num">{Math.round(item.nutrients.carbs)}</td>
					<td class="num">{Math.round(item.nutrients.fat)}</td>
					<td>
						<span
							class="chip"
							class:ok={item.source === 'GENERIC' || item.source.startsWith('OFF')}
							class:warn={item.source === 'AI_ESTIMATE'}
							title={SOURCES[item.source].title}
						>
							{SOURCES[item.source].label}
						</span>
					</td>
				</tr>
			{/each}
		</tbody>
	</table>

	{#each analysis.warnings as w (w)}
		<div class="alert warn small">⚠ {w}</div>
	{/each}

	{#if analysis.aiModel}
		<div class="muted small">
			🤖 {analysis.aiModel} · {((analysis.durationMs ?? 0) / 1000).toFixed(1)} s · {(analysis.promptTokens ??
				0) + (analysis.completionTokens ?? 0)} tokens
		</div>
	{/if}
</div>

<style>
	.panel {
		display: grid;
		gap: 1rem;
	}

	.score {
		border: none;
		background: none;
		padding: 0;
		cursor: pointer;
	}

	.score-detail {
		background: var(--surface-2);
		border-radius: 10px;
		padding: 0.75rem;
	}

	.score-detail ul {
		margin: 0.4rem 0 0;
		padding: 0;
		list-style: none;
		display: grid;
		gap: 0.2rem;
	}

	.pos {
		color: var(--ok);
	}

	.neg {
		color: var(--accent);
	}

	.totals {
		display: grid;
		grid-template-columns: auto 1fr;
		gap: 1.5rem;
		align-items: center;
	}

	.kcal {
		display: grid;
		text-align: center;
	}

	.kcal strong {
		font-size: 2.6rem;
		line-height: 1;
	}

	.ingredient {
		display: flex;
		align-items: center;
		gap: 0.6rem;
	}

	.note {
		color: var(--warn);
	}

	@media (max-width: 560px) {
		.totals {
			grid-template-columns: 1fr;
		}

		th:nth-child(4),
		td:nth-child(4),
		th:nth-child(5),
		td:nth-child(5),
		th:nth-child(6),
		td:nth-child(6) {
			display: none;
		}
	}
</style>
