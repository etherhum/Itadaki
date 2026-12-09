<script lang="ts">
	import { goto } from '$app/navigation';
	import { meals } from '#lib/api/endpoints.js';
	import type { MealType } from '#lib/api/types.js';
	import AiProgress from '#lib/components/AiProgress.svelte';
	import { localDateTime, MEAL_TYPES } from '#lib/utils/format.js';

	let file = $state<File | null>(null);
	let preview = $state('');
	let mealType = $state<MealType | ''>('');
	let eatenAt = $state(localDateTime(new Date()));
	let hint = $state('');
	let busy = $state(false);
	let error = $state('');
	let dragging = $state(false);

	function pick(f: File | undefined | null) {
		if (!f) return;
		if (!f.type.startsWith('image/')) {
			error = 'Choisissez une image (JPEG, PNG, HEIC…)';
			return;
		}
		error = '';
		file = f;
		if (preview) URL.revokeObjectURL(preview);
		preview = URL.createObjectURL(f);
	}

	async function submit() {
		if (!file) return;
		busy = true;
		error = '';
		try {
			const meal = await meals.create(file, {
				mealType: mealType || undefined,
				eatenAt: eatenAt ? `${eatenAt}:00` : undefined,
				hint: hint.trim() || undefined
			});
			await goto(`/meals/${meal.id}`);
		} catch (e) {
			error = (e as Error).message;
			busy = false;
		}
	}
</script>

<h1>Analyser un plat</h1>
<p class="muted">
	Photographiez votre assiette, un produit emballé ou une boisson : l'IA identifie ce que vous
	mangez, estime la portion et calcule les calories.
</p>

<div class="grid layout">
	<label
		class="drop card"
		class:dragging
		ondragover={(e) => {
			e.preventDefault();
			dragging = true;
		}}
		ondragleave={() => (dragging = false)}
		ondrop={(e) => {
			e.preventDefault();
			dragging = false;
			pick(e.dataTransfer?.files?.[0]);
		}}
	>
		{#if preview}
			<img src={preview} alt="Aperçu du plat" />
		{:else}
			<span class="big">📷</span>
			<strong>Prendre ou déposer une photo</strong>
			<span class="muted small">JPEG, PNG ou HEIC · cliquez ou glissez-déposez</span>
		{/if}
		<input
			type="file"
			accept="image/jpeg,image/png"
			capture="environment"
			onchange={(e) => pick(e.currentTarget.files?.[0])}
			disabled={busy}
		/>
	</label>

	<div class="card form">
		{#if busy}
			<h2>Analyse en cours…</h2>
			<AiProgress label="Lecture de la photo, recherche des aliments, calcul des calories…" />
		{:else}
			<label>
				Type de repas
				<select bind:value={mealType}>
					<option value="">Déduit de l'heure</option>
					{#each Object.entries(MEAL_TYPES) as [value, label] (value)}
						<option {value}>{label}</option>
					{/each}
				</select>
			</label>
			<label>Date et heure <input type="datetime-local" bind:value={eatenAt} /></label>
			<label>
				Un indice pour l'IA ? <span class="muted small">(facultatif)</span>
				<input
					placeholder="ex. plat libanais, fait maison, sauce au curry…"
					bind:value={hint}
					maxlength="300"
				/>
			</label>
			{#if error}<div class="alert">{error}</div>{/if}
			<button class="btn primary" onclick={submit} disabled={!file}>
				✨ Analyser mon assiette
			</button>
		{/if}
	</div>
</div>

<style>
	.layout {
		grid-template-columns: 1.2fr 1fr;
		margin-top: 1rem;
		align-items: start;
	}

	.drop {
		display: grid;
		place-items: center;
		text-align: center;
		gap: 0.4rem;
		min-height: 360px;
		cursor: pointer;
		border: 2px dashed var(--line);
		position: relative;
		overflow: hidden;
		font-weight: 400;
	}

	.drop.dragging {
		border-color: var(--accent);
		background: var(--accent-soft);
	}

	.drop input {
		position: absolute;
		inset: 0;
		opacity: 0;
		cursor: pointer;
	}

	.drop img {
		width: 100%;
		max-height: 480px;
		object-fit: contain;
		border-radius: 10px;
	}

	.big {
		font-size: 3rem;
	}

	.form {
		display: grid;
		gap: 1rem;
	}

	@media (max-width: 800px) {
		.layout {
			grid-template-columns: 1fr;
		}
	}
</style>
