<script lang="ts">
	import { meals } from '#lib/api/endpoints.js';
	import type { MealSummary, PageResult } from '#lib/api/types.js';
	import MealCard from '#lib/components/MealCard.svelte';
	import Spinner from '#lib/components/Spinner.svelte';
	import { dateLabel } from '#lib/utils/format.js';

	let from = $state('');
	let to = $state('');
	let result = $state<PageResult<MealSummary> | null>(null);
	let all = $state<MealSummary[]>([]);
	let loading = $state(false);
	let error = $state('');

	const groups = $derived.by(() => {
		const map = new Map<string, MealSummary[]>();
		for (const m of all) {
			const day = m.eatenAt.slice(0, 10);
			map.set(day, [...(map.get(day) ?? []), m]);
		}
		return [...map.entries()];
	});

	async function load(page = 0) {
		loading = true;
		error = '';
		try {
			result = await meals.list({ from, to, page, size: 24 });
			all = page === 0 ? result.content : [...all, ...result.content];
		} catch (e) {
			error = (e as Error).message;
		} finally {
			loading = false;
		}
	}

	void load();
</script>

<div class="spread">
	<div>
		<h1>Historique</h1>
		<p class="muted">Toutes vos photos, analyses et calories, jour par jour.</p>
	</div>
	<form
		class="row filters"
		onsubmit={(e) => {
			e.preventDefault();
			void load();
		}}
	>
		<label>Du <input type="date" bind:value={from} /></label>
		<label>Au <input type="date" bind:value={to} /></label>
		<button class="btn" type="submit">Filtrer</button>
	</form>
</div>

{#if error}<div class="alert">{error}</div>{/if}

{#each groups as [day, list] (day)}
	{@const total = list.reduce((s, m) => s + m.totals.kcal, 0)}
	<section>
		<div class="spread day">
			<h2>{dateLabel(day)}</h2>
			<span class="chip">{Math.round(total)} kcal · {list.length} repas</span>
		</div>
		<div class="meals">
			{#each list as meal (meal.id)}<MealCard {meal} />{/each}
		</div>
	</section>
{:else}
	{#if !loading}
		<div class="card empty">
			<p>Aucun repas pour cette période.</p>
			<a class="btn primary" href="/analyze">Analyser un plat</a>
		</div>
	{/if}
{/each}

{#if loading}
	<Spinner label="Chargement…" />
{:else if result && result.page + 1 < result.totalPages}
	<button class="btn more" onclick={() => load(result!.page + 1)}>Voir plus</button>
{/if}

<style>
	.filters label {
		display: flex;
		align-items: center;
		gap: 0.4rem;
	}

	.filters input {
		width: auto;
	}

	section {
		margin-top: 1.5rem;
	}

	.day h2 {
		text-transform: capitalize;
		margin: 0;
	}

	.day {
		margin-bottom: 0.6rem;
	}

	.meals {
		display: grid;
		grid-template-columns: repeat(auto-fill, minmax(300px, 1fr));
		gap: 0.75rem;
	}

	.more {
		margin: 1.5rem auto 0;
		display: flex;
	}
</style>
