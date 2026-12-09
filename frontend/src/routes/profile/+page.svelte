<script lang="ts">
	import { profile as api } from '#lib/api/endpoints.js';
	import type { Profile } from '#lib/api/types.js';
	import Spinner from '#lib/components/Spinner.svelte';

	let p = $state<Profile | null>(null);
	let saving = $state(false);
	let saved = $state(false);
	let error = $state('');

	const activities = {
		SEDENTARY: 'Sédentaire (bureau, peu de marche)',
		LIGHT: 'Légère (1–3 séances / semaine)',
		MODERATE: 'Modérée (3–5 séances / semaine)',
		ACTIVE: 'Active (6–7 séances / semaine)',
		VERY_ACTIVE: 'Très active (physique quotidien)'
	};
	const goals = {
		LOSE: 'Perdre du poids (−500 kcal)',
		MAINTAIN: 'Maintenir',
		GAIN: 'Prendre du poids (+300 kcal)'
	};
	const sum = $derived(p ? p.proteinPct + p.carbsPct + p.fatPct : 100);

	async function save() {
		if (!p) return;
		saving = true;
		error = '';
		saved = false;
		try {
			p = await api.update({ ...p, customKcalTarget: p.customKcalTarget || null });
			saved = true;
		} catch (e) {
			error = (e as Error).message;
		} finally {
			saving = false;
		}
	}

	void api.get().then((r) => (p = r));
</script>

<h1>Profil & objectifs</h1>
<p class="muted">
	Vos objectifs journaliers sont calculés avec la formule de Mifflin-St Jeor, ajustée à votre
	activité.
</p>

{#if p}
	<div class="grid layout">
		<form
			class="card form"
			onsubmit={(e) => {
				e.preventDefault();
				void save();
			}}
		>
			<label>Prénom <input bind:value={p.displayName} /></label>
			<div class="cols">
				<label>
					Sexe
					<select bind:value={p.sex}>
						<option value="FEMALE">Femme</option><option value="MALE">Homme</option>
					</select>
				</label>
				<label>Âge <input type="number" min="10" max="110" bind:value={p.age} /></label>
				<label>
					Taille (cm) <input type="number" min="100" max="250" bind:value={p.heightCm} />
				</label>
				<label>
					Poids (kg) <input type="number" min="25" max="350" step="0.1" bind:value={p.weightKg} />
				</label>
			</div>
			<label>
				Activité
				<select bind:value={p.activityLevel}>
					{#each Object.entries(activities) as [v, l] (v)}<option value={v}>{l}</option>{/each}
				</select>
			</label>
			<label>
				Objectif
				<select bind:value={p.goal}>
					{#each Object.entries(goals) as [v, l] (v)}<option value={v}>{l}</option>{/each}
				</select>
			</label>
			<label>
				Objectif calorique personnalisé <span class="muted small">
					(laisser vide pour le calcul automatique)
				</span>
				<input type="number" min="800" max="6000" bind:value={p.customKcalTarget} />
			</label>
			<fieldset>
				<legend>
					Répartition de l'énergie (%) <span class:bad={sum !== 100}>total {sum} %</span>
				</legend>
				<div class="cols three">
					<label>
						Protéines <input type="number" min="5" max="60" bind:value={p.proteinPct} />
					</label>
					<label>Glucides <input type="number" min="5" max="80" bind:value={p.carbsPct} /></label>
					<label>Lipides <input type="number" min="5" max="70" bind:value={p.fatPct} /></label>
				</div>
			</fieldset>
			{#if error}<div class="alert">{error}</div>{/if}
			<div class="row">
				<button class="btn primary" type="submit" disabled={saving || sum !== 100}>
					{saving ? 'Enregistrement…' : 'Enregistrer'}
				</button>
				{#if saved}<span class="chip ok">✓ Enregistré</span>{/if}
			</div>
		</form>

		{#if p.targets}
			<aside class="card targets">
				<h2>Vos objectifs journaliers</h2>
				<div class="big">{p.targets.kcal} <span class="muted">kcal</span></div>
				<ul>
					<li><span>Protéines</span><strong>{p.targets.proteinsG} g</strong></li>
					<li><span>Glucides</span><strong>{p.targets.carbsG} g</strong></li>
					<li><span>Lipides</span><strong>{p.targets.fatG} g</strong></li>
					<li><span>Fibres</span><strong>{p.targets.fiberG} g</strong></li>
				</ul>
				<p class="small muted">
					Métabolisme de base : {p.targets.bmr} kcal · dépense totale estimée : {p.targets.tdee} kcal{p
						.targets.custom
						? ' · objectif personnalisé'
						: ''}.
				</p>
			</aside>
		{/if}
	</div>
{:else}
	<Spinner label="Chargement…" />
{/if}

<style>
	.layout {
		grid-template-columns: 1.4fr 1fr;
		align-items: start;
		margin-top: 1rem;
	}

	.form {
		display: grid;
		gap: 1rem;
	}

	.cols {
		display: grid;
		grid-template-columns: repeat(4, 1fr);
		gap: 0.75rem;
	}

	.cols.three {
		grid-template-columns: repeat(3, 1fr);
	}

	fieldset {
		border: 1px solid var(--line);
		border-radius: 10px;
		padding: 0.75rem;
	}

	legend {
		font-weight: 600;
		font-size: 0.9rem;
		padding: 0 0.3rem;
	}

	.bad {
		color: var(--accent);
	}

	.big {
		font-size: 2.4rem;
		font-weight: 800;
	}

	.targets ul {
		list-style: none;
		padding: 0;
		display: grid;
		gap: 0.4rem;
	}

	.targets li {
		display: flex;
		justify-content: space-between;
		border-bottom: 1px solid var(--line);
		padding-bottom: 0.4rem;
	}

	@media (max-width: 800px) {
		.layout,
		.cols {
			grid-template-columns: 1fr 1fr;
		}

		.layout {
			grid-template-columns: 1fr;
		}
	}
</style>
