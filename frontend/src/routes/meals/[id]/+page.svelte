<script lang="ts">
	import { goto } from '$app/navigation';
	import { page } from '$app/state';
	import { meals } from '#lib/api/endpoints.js';
	import type { ConversationMessage, ManualItem, MealDetail, MealType } from '#lib/api/types.js';
	import AnalysisPanel from '#lib/components/AnalysisPanel.svelte';
	import AiProgress from '#lib/components/AiProgress.svelte';
	import DiffView from '#lib/components/DiffView.svelte';
	import ManualEditor from '#lib/components/ManualEditor.svelte';
	import Spinner from '#lib/components/Spinner.svelte';
	import { dateLabel, MEAL_TYPES, timeLabel } from '#lib/utils/format.js';

	const id = $derived(Number(page.params.id));

	// Un repas contient toutes ses tentatives d'analyse. On en affiche une (viewed) ;
	// celle retenue pour les statistiques est marquée « current » par le backend.
	let meal = $state<MealDetail | null>(null);
	let viewedId = $state<number | null>(null);
	let error = $state('');
	let feedback = $state('');
	let correcting = $state(false);
	let editing = $state(false);
	let saving = $state(false);
	let conversation = $state<ConversationMessage[] | null>(null);
	let showConversation = $state(false);

	const viewed = $derived(
		meal?.analyses.find((a) => a.id === viewedId) ??
			meal?.analyses.find((a) => a.current) ??
			meal?.analyses.at(-1)
	);
	const latest = $derived(meal?.analyses.at(-1));

	function apply(m: MealDetail, focusLast = true) {
		meal = m;
		if (focusLast || viewedId === null) viewedId = m.analyses.at(-1)?.id ?? null;
		if (showConversation) void loadConversation();
	}

	async function load() {
		try {
			apply(await meals.get(id), false);
			viewedId = meal?.currentAnalysisId ?? null;
		} catch (e) {
			error = (e as Error).message;
		}
	}

	// « Ce n'est pas ça, c'est … » : le backend relance l'IA et renvoie le repas avec une tentative de plus.
	async function correct(text = feedback) {
		if (!text.trim() || !meal) return;
		correcting = true;
		error = '';
		try {
			apply(await meals.correct(meal.id, text.trim()));
			feedback = '';
		} catch (e) {
			error = (e as Error).message;
		} finally {
			correcting = false;
		}
	}

	async function saveManual(dishName: string, items: ManualItem[]) {
		if (!meal) return;
		saving = true;
		error = '';
		try {
			apply(await meals.manual(meal.id, dishName, items));
			editing = false;
		} catch (e) {
			error = (e as Error).message;
		} finally {
			saving = false;
		}
	}

	async function select(analysisId: number) {
		if (!meal) return;
		apply(await meals.select(meal.id, analysisId), false);
		viewedId = analysisId;
	}

	async function updateType(type: MealType) {
		if (meal) apply(await meals.update(meal.id, { mealType: type }), false);
	}

	async function remove() {
		if (!meal || !confirm('Supprimer ce repas, sa photo et toutes ses analyses ?')) return;
		await meals.remove(meal.id);
		await goto('/history');
	}

	async function loadConversation() {
		if (meal) conversation = await meals.conversation(meal.id);
	}

	const examples = [
		"Ce n'est pas du riz, c'est du quinoa",
		"Ce n'est pas un burger, c'est un kebab",
		"Il n'y a pas de fromage",
		'La portion est deux fois plus petite'
	];

	$effect(() => {
		if (id) void load();
	});
</script>

{#if error && !meal}
	<div class="alert">{error}</div>
{:else if !meal || !viewed}
	<Spinner label="Chargement…" />
{:else}
	<div class="spread head">
		<div>
			<a href="/history" class="small muted">← Historique</a>
			<h1>{viewed.dishName}</h1>
			<p class="muted">{dateLabel(meal.eatenAt)} · {timeLabel(meal.eatenAt)}</p>
		</div>
		<div class="row">
			<select
				value={meal.mealType}
				onchange={(e) => updateType(e.currentTarget.value as MealType)}
				aria-label="Type de repas"
			>
				{#each Object.entries(MEAL_TYPES) as [value, label] (value)}<option {value}>
						{label}
					</option>{/each}
			</select>
			<button class="btn ghost" onclick={remove} title="Supprimer">🗑</button>
		</div>
	</div>

	<div class="layout">
		<aside>
			<img class="photo" src={meal.photoUrl} alt={viewed.dishName} />
			{#if meal.userHint}<p class="small muted">Indice donné : « {meal.userHint} »</p>{/if}

			<div class="card attempts">
				<h3>Tentatives d'analyse</h3>
				{#each [...meal.analyses].reverse() as a (a.id)}
					<button
						class="attempt"
						class:viewed={a.id === viewed.id}
						onclick={() => (viewedId = a.id)}
					>
						<span class="num">#{a.attemptNumber}</span>
						<span class="what">
							<strong>{a.dishName}</strong>
							<span class="small muted">
								{a.trigger === 'INITIAL'
									? 'Analyse initiale'
									: a.trigger === 'CORRECTION'
										? 'Correction IA'
										: 'Édition manuelle'}
								· {Math.round(a.totals.kcal)} kcal
							</span>
						</span>
						{#if a.current}<span class="chip ok">retenue</span>{/if}
					</button>
				{/each}
			</div>

			<div class="card">
				<button
					class="btn small"
					onclick={() => {
						showConversation = !showConversation;
						if (showConversation) void loadConversation();
					}}
				>
					🧠 {showConversation ? 'Masquer' : 'Voir'} la mémoire de l'IA
				</button>
				{#if showConversation}
					<p class="small muted">
						Fil conservé par la session Spring AI de ce repas : c'est ce que le modèle « se rappelle
						» à chaque correction.
					</p>
					<div class="convo">
						{#each conversation ?? [] as m, i (i)}
							<div class="msg {m.role}">
								<span class="who">
									{m.role === 'user' ? 'Itadaki → IA' : 'IA'}{m.withImage ? ' · 📷 photo' : ''}
								</span>
								<pre>{m.text}</pre>
							</div>
						{/each}
					</div>
				{/if}
			</div>
		</aside>

		<section class="main">
			{#if viewed.trigger !== 'INITIAL'}
				<div class="card story">
					{#if viewed.userFeedback}
						<div class="bubble user">🗣 « {viewed.userFeedback} »</div>
					{/if}
					{#if viewed.correctionUnderstood}
						<div class="bubble ai">🤖 {viewed.correctionUnderstood}</div>
					{/if}
					{#if viewed.changeSummary}<p class="small">{viewed.changeSummary}</p>{/if}
					{#if viewed.diffFromPrevious}<DiffView diff={viewed.diffFromPrevious} />{/if}
				</div>
			{/if}

			<div class="card">
				{#if editing}
					<h2>Ajuster les aliments</h2>
					<ManualEditor
						analysis={viewed}
						{saving}
						onsave={saveManual}
						oncancel={() => (editing = false)}
					/>
				{:else}
					<AnalysisPanel analysis={viewed} />
					<div class="row actions">
						{#if !viewed.current}
							<button class="btn" onclick={() => select(viewed.id)}>
								✓ Retenir cette tentative
							</button>
						{/if}
						<button class="btn" onclick={() => (editing = true)}>
							🔎 Ajouter / retirer des aliments
						</button>
					</div>
				{/if}
			</div>

			<div class="card correction">
				<h2>Ce n'est pas ça ?</h2>
				{#if correcting}
					<AiProgress label="L'IA relance l'analyse avec votre correction…" />
				{:else}
					<p class="muted small">
						Dites à l'IA ce qui ne va pas : elle relance l'analyse de la même photo en tenant compte
						de votre correction et de toutes les précédentes (tentative n°{(latest?.attemptNumber ??
							0) + 1}).
					</p>
					{#if latest && latest.alternatives.length}
						<div class="row">
							<span class="small muted">L'IA hésitait avec :</span>
							{#each latest.alternatives as alt (alt)}
								<button
									class="chip suggest"
									onclick={() => correct(`Ce n'est pas ça, c'est : ${alt}`)}
								>
									{alt}
								</button>
							{/each}
						</div>
					{/if}
					<form
						onsubmit={(e) => {
							e.preventDefault();
							void correct();
						}}
					>
						<textarea
							rows="2"
							maxlength="1000"
							placeholder="Ce n'est pas du riz, c'est du quinoa…"
							bind:value={feedback}></textarea>
						<div class="spread">
							<div class="row examples">
								{#each examples as ex (ex)}
									<button type="button" class="chip" onclick={() => (feedback = ex)}>{ex}</button>
								{/each}
							</div>
							<button class="btn primary" type="submit" disabled={!feedback.trim()}>
								Relancer l'analyse
							</button>
						</div>
					</form>
				{/if}
				{#if error}<div class="alert">{error}</div>{/if}
			</div>
		</section>
	</div>
{/if}

<style>
	.head {
		margin-bottom: 1rem;
		align-items: end;
	}

	.head select {
		width: auto;
	}

	.layout {
		display: grid;
		grid-template-columns: 340px 1fr;
		gap: 1.25rem;
		align-items: start;
	}

	aside {
		display: grid;
		gap: 1rem;
		position: sticky;
		top: 80px;
	}

	.photo {
		width: 100%;
		border-radius: var(--radius);
		box-shadow: var(--shadow);
		display: block;
	}

	.main {
		display: grid;
		gap: 1rem;
	}

	.attempts {
		display: grid;
		gap: 0.4rem;
		padding: 0.9rem;
	}

	.attempt {
		display: grid;
		grid-template-columns: auto 1fr auto;
		gap: 0.6rem;
		align-items: center;
		text-align: left;
		border: 1px solid transparent;
		background: none;
		border-radius: 10px;
		padding: 0.5rem;
		cursor: pointer;
		font: inherit;
	}

	.attempt:hover {
		background: var(--surface-2);
	}

	.attempt.viewed {
		border-color: var(--accent);
		background: var(--accent-soft);
	}

	.attempt .num {
		font-weight: 800;
		color: var(--accent);
	}

	.what {
		display: grid;
		min-width: 0;
	}

	.what strong {
		overflow: hidden;
		text-overflow: ellipsis;
		white-space: nowrap;
	}

	.story {
		display: grid;
		gap: 0.6rem;
	}

	.bubble {
		border-radius: 14px;
		padding: 0.6rem 0.9rem;
		max-width: 90%;
	}

	.bubble.user {
		background: var(--ink);
		color: white;
		justify-self: end;
	}

	.bubble.ai {
		background: var(--ok-soft);
		color: #1d5a37;
	}

	.actions {
		margin-top: 1rem;
	}

	.correction {
		display: grid;
		gap: 0.7rem;
		border-color: color-mix(in srgb, var(--accent) 35%, var(--line));
	}

	form {
		display: grid;
		gap: 0.6rem;
	}

	.examples .chip,
	.suggest {
		cursor: pointer;
		font: inherit;
		font-size: 0.78rem;
	}

	.suggest {
		background: var(--accent-soft);
		color: var(--accent);
		border-color: transparent;
	}

	.convo {
		display: grid;
		gap: 0.5rem;
		max-height: 420px;
		overflow: auto;
	}

	.msg {
		border-radius: 10px;
		padding: 0.5rem;
		background: var(--surface-2);
		font-size: 0.78rem;
	}

	.msg.assistant {
		background: var(--ok-soft);
	}

	.who {
		font-weight: 700;
		font-size: 0.72rem;
		text-transform: uppercase;
		color: var(--muted);
	}

	pre {
		white-space: pre-wrap;
		word-break: break-word;
		margin: 0.3rem 0 0;
		font-size: 0.75rem;
		max-height: 160px;
		overflow: auto;
	}

	@media (max-width: 900px) {
		.layout {
			grid-template-columns: 1fr;
		}

		aside {
			position: static;
		}
	}
</style>
