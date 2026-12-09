<script lang="ts">
	import { insights, stats } from '#lib/api/endpoints.js';
	import type { DailySummary, InsightsResponse, Trend } from '#lib/api/types.js';
	import KcalRing from '#lib/components/KcalRing.svelte';
	import MacroBars from '#lib/components/MacroBars.svelte';
	import MealCard from '#lib/components/MealCard.svelte';
	import Spinner from '#lib/components/Spinner.svelte';
	import TrendChart from '#lib/components/TrendChart.svelte';
	import { dateLabel, isoDate } from '#lib/utils/format.js';

	let day = $state<DailySummary | null>(null);
	let trend = $state<Trend | null>(null);
	let tips = $state<InsightsResponse | null>(null);
	let tipsLoading = $state(false);
	let tipsError = $state('');
	let error = $state('');

	async function load() {
		try {
			const today = new Date();
			const from = new Date(today);
			from.setDate(today.getDate() - 6);
			[day, trend] = await Promise.all([stats.daily(), stats.trend(isoDate(from), isoDate(today))]);
		} catch (e) {
			error = (e as Error).message;
		}
	}

	async function loadTips(refresh = false) {
		tipsLoading = true;
		tipsError = '';
		try {
			tips = await insights.get(7, refresh);
		} catch (e) {
			tipsError = (e as Error).message;
		} finally {
			tipsLoading = false;
		}
	}

	void load();
</script>

<div class="spread head">
	<div>
		<h1>Aujourd'hui</h1>
		<p class="muted">{dateLabel(new Date().toISOString())}</p>
	</div>
	<a class="btn primary" href="/analyze">📷 Analyser un plat</a>
</div>

{#if error}<div class="alert">{error}</div>{/if}

{#if day}
	<div class="grid top">
		<section class="card summary">
			<KcalRing value={day.totals.kcal} target={day.targets.kcal} />
			<div class="side">
				<div class="spread">
					<h2>Bilan du jour</h2>
					<span class="chip" class:ok={day.kcalRemaining >= 0} class:accent={day.kcalRemaining < 0}>
						{day.kcalRemaining >= 0
							? `${Math.round(day.kcalRemaining)} kcal restantes`
							: `${Math.round(-day.kcalRemaining)} kcal au-delà`}
					</span>
				</div>
				<MacroBars totals={day.totals} targets={day.targets} />
			</div>
		</section>

		<section class="card">
			<div class="spread">
				<h2>Cette semaine</h2>
				<a href="/stats" class="small">Voir l'évolution →</a>
			</div>
			{#if trend}<TrendChart days={trend.days} target={trend.targetKcal} />{/if}
		</section>
	</div>

	<section class="section">
		<h2>Repas du jour ({day.mealCount})</h2>
		{#if day.meals.length}
			<div class="meals">
				{#each day.meals as meal (meal.id)}<MealCard {meal} />{/each}
			</div>
		{:else}
			<div class="card empty">
				<p>Aucun repas aujourd'hui.</p>
				<a class="btn primary" href="/analyze">Photographier mon assiette</a>
			</div>
		{/if}
	</section>

	<section class="card section">
		<div class="spread">
			<h2>💡 Conseils de votre coach IA</h2>
			{#if tips}
				<button class="btn small" onclick={() => loadTips(true)} disabled={tipsLoading}>
					Régénérer
				</button>
			{/if}
		</div>
		{#if tipsLoading}
			<Spinner label="Analyse de votre semaine…" />
		{:else if tipsError}
			<div class="alert">{tipsError}</div>
		{:else if tips}
			<p>{tips.insights.summary}</p>
			{#if tips.insights.strengths?.length}
				<ul class="strengths">
					{#each tips.insights.strengths as s (s)}<li>✓ {s}</li>{/each}
				</ul>
			{/if}
			<div class="tips">
				{#each tips.insights.tips ?? [] as t (t.title)}
					<div class="tip">
						<span class="chip">{t.category}</span>
						<strong>{t.title}</strong>
						<p class="small">{t.advice}</p>
					</div>
				{/each}
			</div>
		{:else}
			<p class="muted">
				L'IA analyse vos 7 derniers jours de repas et vous propose des habitudes saines
				personnalisées.
			</p>
			<button class="btn" onclick={() => loadTips()}>Générer mes conseils</button>
		{/if}
	</section>
{:else if !error}
	<Spinner label="Chargement…" />
{/if}

<style>
	.head {
		margin-bottom: 1rem;
	}

	.top {
		grid-template-columns: 1.1fr 1fr;
	}

	.summary {
		display: flex;
		gap: 1.5rem;
		align-items: center;
	}

	.side {
		flex: 1;
		display: grid;
		gap: 0.75rem;
	}

	.section {
		margin-top: 1.5rem;
	}

	.meals {
		display: grid;
		grid-template-columns: repeat(auto-fill, minmax(300px, 1fr));
		gap: 0.75rem;
	}

	.strengths {
		list-style: none;
		padding: 0;
		color: var(--ok);
		display: grid;
		gap: 0.25rem;
	}

	.tips {
		display: grid;
		grid-template-columns: repeat(auto-fill, minmax(230px, 1fr));
		gap: 0.75rem;
	}

	.tip {
		display: grid;
		gap: 0.35rem;
		align-content: start;
		background: var(--surface-2);
		border-radius: 12px;
		padding: 0.85rem;
	}

	.tip .chip {
		justify-self: start;
	}

	@media (max-width: 860px) {
		.top {
			grid-template-columns: 1fr;
		}

		.summary {
			flex-direction: column;
		}
	}
</style>
