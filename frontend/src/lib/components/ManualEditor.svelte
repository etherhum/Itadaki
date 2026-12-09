<script lang="ts">
	// Ajout / retrait d'aliments à la main : on part des ingrédients de l'analyse, on coche / décoche,
	// on ajoute des produits trouvés par la recherche, et on voit le total avant d'enregistrer.
	// À l'enregistrement, le backend crée une nouvelle tentative (MANUAL_EDIT) et recalcule tout.
	import { foods } from '../api/endpoints.js';
	import type { AnalysisView, Food, ItemSource, ManualItem } from '../api/types.js';
	import FoodThumb from './FoodThumb.svelte';
	import { SOURCES } from '../utils/format.js';

	let {
		analysis,
		onsave,
		oncancel,
		saving = false
	}: {
		analysis: AnalysisView;
		onsave: (dishName: string, items: ManualItem[]) => void;
		oncancel: () => void;
		saving?: boolean;
	} = $props();

	/** Ligne de la sélection : ingrédient de l'analyse ou produit ajouté depuis la recherche. */
	interface Row {
		key: string;
		name: string;
		grams: number;
		selected: boolean;
		foodCode: string | null;
		/** Produit d'origine, pour la vignette (les ingrédients de l'analyse restent recalculés par nom). */
		thumb: { code: string | null; source: ItemSource | null };
		detail: string;
		/** kcal, P, G, L pour 1 g : sert à l'aperçu des totaux. */
		perGram: { kcal: number; p: number; c: number; f: number };
		added: boolean;
	}

	const per = (v: number, g: number) => (g > 0 ? v / g : 0);

	// Copie de travail initialisée une seule fois à partir de la tentative affichée.
	function initialRows(): Row[] {
		return analysis.items.map((i) => ({
			key: `item-${i.id}`,
			name: i.name,
			grams: Math.round(i.grams),
			selected: true,
			foodCode: null,
			thumb: { code: i.foodCode, source: i.source },
			detail: `${SOURCES[i.source].label}${i.foodName && i.foodName !== i.name ? ` · ≈ ${i.foodName}` : ''}`,
			perGram: {
				kcal: per(i.nutrients.kcal, i.grams),
				p: per(i.nutrients.proteins, i.grams),
				c: per(i.nutrients.carbs, i.grams),
				f: per(i.nutrients.fat, i.grams)
			},
			added: false
		}));
	}
	const initialDish = () => analysis.dishName;

	let dishName = $state(initialDish());
	let rows = $state<Row[]>(initialRows());

	let query = $state('');
	let results = $state<Food[]>([]);
	let searching = $state(false);
	let searched = $state(false);
	let debounce: ReturnType<typeof setTimeout> | undefined;

	const totals = $derived(
		rows
			.filter((r) => r.selected && r.grams > 0)
			.reduce(
				(t, r) => ({
					kcal: t.kcal + r.perGram.kcal * r.grams,
					p: t.p + r.perGram.p * r.grams,
					c: t.c + r.perGram.c * r.grams,
					f: t.f + r.perGram.f * r.grams
				}),
				{ kcal: 0, p: 0, c: 0, f: 0 }
			)
	);
	const selectedCount = $derived(rows.filter((r) => r.selected).length);
	const original = $derived(analysis.totals.kcal);

	function onQuery() {
		clearTimeout(debounce);
		if (query.trim().length < 2) {
			results = [];
			searched = false;
			return;
		}
		debounce = setTimeout(() => void runSearch(), 300);
	}

	async function runSearch() {
		searching = true;
		try {
			results = await foods.search(query.trim(), 12);
			searched = true;
		} finally {
			searching = false;
		}
	}

	const isPicked = (f: Food) => rows.some((r) => r.foodCode === f.code);

	function toggleFood(f: Food) {
		const i = rows.findIndex((r) => r.foodCode === f.code && r.added);
		if (i >= 0) {
			rows.splice(i, 1);
			return;
		}
		rows.push({
			key: `food-${f.code}`,
			name: f.name,
			grams: Math.round(
				f.servingGrams && f.servingGrams >= 5 && f.servingGrams <= 250 ? f.servingGrams : 100
			),
			selected: true,
			foodCode: f.code,
			thumb: { code: f.code, source: f.source },
			detail: `${f.brands ?? SOURCES[f.source].label} · ${Math.round(f.kcal100g)} kcal/100 g`,
			perGram: {
				kcal: f.kcal100g / 100,
				p: f.proteins100g / 100,
				c: f.carbs100g / 100,
				f: f.fat100g / 100
			},
			added: true
		});
	}

	// Seuls le nom, les grammes et le code de l'aliment choisi sont envoyés : le backend recalcule les valeurs.
	function save() {
		onsave(
			dishName,
			rows
				.filter((r) => r.selected && r.name.trim() && r.grams > 0)
				.map((r) => ({ name: r.name.trim(), grams: Number(r.grams), foodCode: r.foodCode }))
		);
	}
</script>

<div class="editor">
	<label>Nom du plat <input bind:value={dishName} /></label>

	<div>
		<div class="spread">
			<h3>Aliments pris en compte</h3>
			<span class="muted small">{selectedCount} / {rows.length} sélectionnés</span>
		</div>
		<ul class="rows">
			{#each rows as row (row.key)}
				<li class:off={!row.selected}>
					<input
						type="checkbox"
						bind:checked={row.selected}
						aria-label="Prendre en compte {row.name}"
					/>
					<FoodThumb name={row.name} code={row.thumb.code} source={row.thumb.source} size={34} />
					<div class="what">
						<input class="name" bind:value={row.name} aria-label="Nom" disabled={!row.selected} />
						<span class="muted small">{row.added ? '＋ ' : ''}{row.detail}</span>
					</div>
					<div class="qty">
						<input
							type="number"
							min="1"
							bind:value={row.grams}
							aria-label="Grammes"
							disabled={!row.selected}
						/>
						<span class="muted small">g</span>
					</div>
					<span class="kcal">
						{row.selected ? Math.round(row.perGram.kcal * row.grams) : '–'} kcal
					</span>
				</li>
			{/each}
		</ul>
	</div>

	<div class="search">
		<h3>Chercher un aliment ou un produit</h3>
		<input
			type="search"
			placeholder="ex. poulet carrefour, skyr myrtille, sauce samouraï…"
			bind:value={query}
			oninput={onQuery}
		/>
		{#if searching}<div class="muted small">Recherche…</div>{/if}
		{#if results.length}
			<ul class="results">
				{#each results as f (f.code)}
					{@const picked = isPicked(f)}
					<li>
						<button class:picked onclick={() => toggleFood(f)}>
							<span class="check" aria-hidden="true">{picked ? '✓' : '＋'}</span>
							<FoodThumb name={f.name} code={f.code} source={f.source} size={40} />
							<span class="info">
								<strong>{f.name}</strong>
								<span class="muted small">
									{f.brands ?? (f.source === 'GENERIC' ? 'Aliment générique' : 'Open Food Facts')}
									{#if f.servingGrams}· portion {Math.round(f.servingGrams)} g{/if}
								</span>
							</span>
							<span class="macros small">
								<strong>{Math.round(f.kcal100g)}</strong> kcal
								<span class="muted">
									P {Math.round(f.proteins100g)} · G {Math.round(f.carbs100g)} · L {Math.round(
										f.fat100g
									)}
								</span>
							</span>
							{#if f.nutriscoreGrade && 'abcde'.includes(f.nutriscoreGrade)}
								<span class="ns ns-{f.nutriscoreGrade}" title="Nutri-Score">
									{f.nutriscoreGrade.toUpperCase()}
								</span>
							{/if}
						</button>
					</li>
				{/each}
			</ul>
		{:else if searched && !searching}
			<div class="muted small">Aucun résultat pour « {query} ».</div>
		{/if}
	</div>

	<div class="preview">
		<div>
			<span class="muted small">Nouveau total</span>
			<strong>{Math.round(totals.kcal)} kcal</strong>
			<span class="small" class:up={totals.kcal > original} class:down={totals.kcal < original}>
				({totals.kcal >= original ? '+' : '−'}{Math.abs(Math.round(totals.kcal - original))} kcal)
			</span>
		</div>
		<span class="muted small">
			P {Math.round(totals.p)} g · G {Math.round(totals.c)} g · L {Math.round(totals.f)} g
		</span>
	</div>

	<p class="muted small">
		Les aliments décochés sont exclus de l'analyse. Un produit choisi dans la recherche utilise ses
		valeurs Open Food Facts. L'IA garde cette sélection en mémoire pour les corrections suivantes.
	</p>
	<div class="row">
		<button class="btn primary" onclick={save} disabled={saving || selectedCount === 0}>
			{saving ? 'Enregistrement…' : 'Appliquer comme nouvelle tentative'}
		</button>
		<button class="btn ghost" onclick={oncancel}>Annuler</button>
	</div>
</div>

<style>
	.editor {
		display: grid;
		gap: 1.1rem;
	}

	.rows,
	.results {
		list-style: none;
		margin: 0;
		padding: 0;
		display: grid;
		gap: 0.35rem;
	}

	.rows li {
		display: grid;
		grid-template-columns: auto auto 1fr auto 5.5rem;
		gap: 0.7rem;
		align-items: center;
		padding: 0.45rem 0.6rem;
		border: 1px solid var(--line);
		border-radius: 10px;
		background: var(--surface);
		transition: opacity 0.15s;
	}

	.rows li.off {
		opacity: 0.5;
		background: var(--surface-2);
	}

	.rows li.off .name {
		text-decoration: line-through;
	}

	input[type='checkbox'] {
		width: 1.15rem;
		height: 1.15rem;
		accent-color: var(--accent);
	}

	.what {
		display: grid;
		min-width: 0;
	}

	.name {
		border-color: transparent;
		padding: 0.2rem 0.35rem;
		font-weight: 600;
	}

	.name:hover:not(:disabled) {
		border-color: var(--line);
	}

	.qty {
		display: flex;
		align-items: center;
		gap: 0.3rem;
	}

	.qty input {
		width: 5rem;
		text-align: right;
	}

	.kcal {
		text-align: right;
		font-weight: 700;
		font-variant-numeric: tabular-nums;
	}

	.search {
		display: grid;
		gap: 0.5rem;
	}

	.results {
		max-height: 340px;
		overflow: auto;
		border: 1px solid var(--line);
		border-radius: 10px;
		padding: 0.3rem;
	}

	.results button {
		width: 100%;
		display: grid;
		grid-template-columns: auto auto 1fr auto auto;
		gap: 0.7rem;
		align-items: center;
		text-align: left;
		border: 1px solid transparent;
		background: none;
		padding: 0.5rem;
		border-radius: 8px;
		cursor: pointer;
		font: inherit;
	}

	.results button:hover {
		background: var(--surface-2);
	}

	.results button.picked {
		background: var(--ok-soft);
		border-color: color-mix(in srgb, var(--ok) 35%, transparent);
	}

	.check {
		width: 1.6rem;
		height: 1.6rem;
		display: grid;
		place-items: center;
		border-radius: 50%;
		border: 2px solid var(--line);
		font-weight: 700;
		color: var(--muted);
	}

	.picked .check {
		background: var(--ok);
		border-color: var(--ok);
		color: white;
	}

	.info {
		display: grid;
		min-width: 0;
	}

	.macros {
		display: grid;
		text-align: right;
		white-space: nowrap;
	}

	.ns {
		color: white;
		font-weight: 800;
		font-size: 0.75rem;
		border-radius: 6px;
		padding: 0.2rem 0.4rem;
	}

	.ns-a {
		background: #038141;
	}

	.ns-b {
		background: #85bb2f;
	}

	.ns-c {
		background: #fecb02;
		color: #333;
	}

	.ns-d {
		background: #ee8100;
	}

	.ns-e {
		background: #e63e11;
	}

	.preview {
		display: flex;
		justify-content: space-between;
		align-items: center;
		flex-wrap: wrap;
		gap: 0.5rem;
		background: var(--surface-2);
		border-radius: 10px;
		padding: 0.75rem 1rem;
	}

	.preview strong {
		font-size: 1.3rem;
		margin: 0 0.3rem;
	}

	.up {
		color: var(--accent);
	}

	.down {
		color: var(--ok);
	}

	@media (max-width: 560px) {
		.rows li {
			grid-template-columns: auto auto 1fr auto;
		}

		.rows .kcal {
			grid-column: 3 / -1;
		}

		.results button {
			grid-template-columns: auto auto 1fr auto;
		}

		.ns {
			display: none;
		}
	}
</style>
