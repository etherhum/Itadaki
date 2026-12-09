<script lang="ts">
	import type { MealSummary } from '../api/types.js';
	import { MEAL_TYPES, timeLabel } from '../utils/format.js';
	import ScoreBadge from './ScoreBadge.svelte';

	let { meal }: { meal: MealSummary } = $props();
</script>

<a class="meal" href="/meals/{meal.id}">
	<img src={meal.photoUrl} alt={meal.dishName} loading="lazy" />
	<div class="body">
		<div class="spread">
			<span class="muted small">{MEAL_TYPES[meal.mealType]} · {timeLabel(meal.eatenAt)}</span>
			<ScoreBadge grade={meal.healthGrade} score={meal.healthScore} size="sm" />
		</div>
		<strong class="dish">{meal.dishName}</strong>
		<div class="row small">
			<span class="kcal">{Math.round(meal.totals.kcal)} kcal</span>
			<span class="muted">
				P {Math.round(meal.totals.proteins)} · G {Math.round(meal.totals.carbs)} · L {Math.round(
					meal.totals.fat
				)}
			</span>
		</div>
		{#if meal.corrected}
			<span class="chip accent">✎ corrigé · {meal.attempts} tentatives</span>
		{/if}
	</div>
</a>

<style>
	.meal {
		display: grid;
		grid-template-columns: 96px 1fr;
		gap: 0.9rem;
		text-decoration: none;
		background: var(--surface);
		border: 1px solid var(--line);
		border-radius: var(--radius);
		padding: 0.6rem;
		transition:
			box-shadow 0.15s,
			transform 0.15s;
	}

	.meal:hover {
		box-shadow: var(--shadow);
		transform: translateY(-1px);
	}

	img {
		width: 96px;
		height: 96px;
		object-fit: cover;
		border-radius: 10px;
		background: var(--surface-2);
	}

	.body {
		display: grid;
		gap: 0.3rem;
		align-content: start;
		min-width: 0;
	}

	.dish {
		overflow: hidden;
		text-overflow: ellipsis;
		white-space: nowrap;
	}

	.kcal {
		font-weight: 700;
	}

	.chip {
		justify-self: start;
	}
</style>
