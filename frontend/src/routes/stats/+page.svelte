<script lang="ts">
	import { stats } from '#lib/api/endpoints.js';
	import type { PeriodSummary, Trend } from '#lib/api/types.js';
	import ScoreBadge from '#lib/components/ScoreBadge.svelte';
	import Spinner from '#lib/components/Spinner.svelte';
	import TrendChart from '#lib/components/TrendChart.svelte';
	import { isoDate, MEAL_TYPES } from '#lib/utils/format.js';

	let days = $state(30);
	let mode = $state<'kcal' | 'macros'>('kcal');
	let trend = $state<Trend | null>(null);
	let summary = $state<PeriodSummary | null>(null);
	let error = $state('');

	async function load() {
		error = '';
		try {
			const to = new Date();
			const from = new Date();
			from.setDate(to.getDate() - (days - 1));
			[trend, summary] = await Promise.all([
				stats.trend(isoDate(from), isoDate(to)),
				stats.summary(days)
			]);
		} catch (e) {
			error = (e as Error).message;
		}
	}

	const grade = (s: number | null) =>
		s === null ? null : s >= 80 ? 'A' : s >= 65 ? 'B' : s >= 50 ? 'C' : s >= 35 ? 'D' : 'E';

	$effect(() => {
		void days;
		void load();
	});
</script>

<div class="spread">
	<div>
		<h1>Évolution</h1>
		<p class="muted">
			Votre consommation dans le temps, calculée sur l'analyse retenue de chaque repas.
		</p>
	</div>
	<div class="row">
		{#each [7, 30, 90] as d (d)}
			<button class="btn small" class:primary={days === d} onclick={() => (days = d)}>
				{d} jours
			</button>
		{/each}
	</div>
</div>

{#if error}<div class="alert">{error}</div>{/if}

{#if trend && summary}
	<div class="kpis">
		<div class="card kpi">
			<span class="muted small">Moyenne / jour renseigné</span>
			<strong>{Math.round(summary.averagePerLoggedDay.kcal)} kcal</strong>
			<span class="small muted">objectif {trend.targetKcal}</span>
		</div>
		<div class="card kpi">
			<span class="muted small">Jours dans l'objectif (±10 %)</span>
			<strong>{summary.daysWithinTarget} / {summary.loggedDays}</strong>
			<span class="small muted">{summary.totalMeals} repas analysés</span>
		</div>
		<div class="card kpi">
			<span class="muted small">Série en cours</span>
			<strong>🔥 {summary.currentStreak} j</strong>
			<span class="small muted">jours consécutifs suivis</span>
		</div>
		<div class="card kpi">
			<span class="muted small">Équilibre moyen</span>
			<strong class="row">
				<ScoreBadge grade={grade(summary.averageHealthScore)} />{summary.averageHealthScore ??
					'–'}/100
			</strong>
			<span class="small muted">{summary.correctedMeals} repas corrigés</span>
		</div>
	</div>

	<section class="card">
		<div class="spread">
			<h2>{mode === 'kcal' ? 'Calories par jour' : 'Macronutriments par jour (g)'}</h2>
			<div class="row">
				<button class="btn small" class:primary={mode === 'kcal'} onclick={() => (mode = 'kcal')}>
					Calories
				</button>
				<button
					class="btn small"
					class:primary={mode === 'macros'}
					onclick={() => (mode = 'macros')}
				>
					Macros
				</button>
			</div>
		</div>
		<TrendChart days={trend.days} target={trend.targetKcal} {mode} />
		{#if mode === 'macros'}
			<div class="row small legend">
				<span><i style:background="var(--protein)"></i>Protéines</span>
				<span><i style:background="var(--carbs)"></i>Glucides</span>
				<span><i style:background="var(--fat)"></i>Lipides</span>
			</div>
		{/if}
	</section>

	<div class="grid two">
		<section class="card">
			<h2>Répartition de l'énergie</h2>
			<div class="split">
				<div style:flex={summary.macroSplitPct.proteins || 1} style:background="var(--protein)">
					P {summary.macroSplitPct.proteins} %
				</div>
				<div style:flex={summary.macroSplitPct.carbs || 1} style:background="var(--carbs)">
					G {summary.macroSplitPct.carbs} %
				</div>
				<div style:flex={summary.macroSplitPct.fat || 1} style:background="var(--fat)">
					L {summary.macroSplitPct.fat} %
				</div>
			</div>
			<p class="small muted">Repères : protéines 15–25 %, glucides 40–55 %, lipides 30–40 %.</p>
			<h3>Repas par type</h3>
			<div class="row">
				{#each Object.entries(summary.mealsByType) as [type, n] (type)}
					<span class="chip">{MEAL_TYPES[type as keyof typeof MEAL_TYPES]} · {n}</span>
				{/each}
			</div>
		</section>
		<section class="card">
			<h2>Plats les plus fréquents</h2>
			{#if summary.topDishes.length}
				<table>
					<tbody>
						{#each summary.topDishes as d (d.dishName)}
							<tr>
								<td>{d.dishName}</td><td class="num">{d.count}×</td><td class="num">
									{d.averageKcal} kcal
								</td>
							</tr>
						{/each}
					</tbody>
				</table>
			{:else}
				<p class="muted">Pas encore de données.</p>
			{/if}
		</section>
	</div>
{:else if !error}
	<Spinner label="Chargement…" />
{/if}

<style>
	.kpis {
		display: grid;
		grid-template-columns: repeat(auto-fit, minmax(200px, 1fr));
		gap: 1rem;
		margin: 1rem 0;
	}

	.kpi {
		display: grid;
		gap: 0.25rem;
	}

	.kpi strong {
		font-size: 1.5rem;
	}

	.two {
		grid-template-columns: 1fr 1fr;
		margin-top: 1rem;
	}

	.split {
		display: flex;
		height: 2.2rem;
		border-radius: 10px;
		overflow: hidden;
		margin: 0.5rem 0;
	}

	.split div {
		display: grid;
		place-items: center;
		color: white;
		font-weight: 700;
		font-size: 0.8rem;
		white-space: nowrap;
	}

	.legend i {
		display: inline-block;
		width: 0.7rem;
		height: 0.7rem;
		border-radius: 3px;
		margin-right: 0.3rem;
	}

	@media (max-width: 800px) {
		.two {
			grid-template-columns: 1fr;
		}
	}
</style>
