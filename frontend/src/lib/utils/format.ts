import type { ItemSource, MealType } from '../api/types.js';

export const MEAL_TYPES: Record<MealType, string> = {
	BREAKFAST: 'Petit-déjeuner',
	LUNCH: 'Déjeuner',
	SNACK: 'Collation',
	DINNER: 'Dîner'
};

export const SOURCES: Record<ItemSource, { label: string; title: string }> = {
	GENERIC: {
		label: 'Aliment générique',
		title: 'Aliment cuisiné, valeurs moyennes pour 100 g tel que servi'
	},
	OFF_DUMP: { label: 'Open Food Facts', title: 'Produit du référentiel Open Food Facts' },
	AI_ESTIMATE: {
		label: 'Estimation IA',
		title: "Valeurs estimées par l'IA (aucune référence trouvée)"
	}
};

export const kcal = (v: number) => `${Math.round(v)} kcal`;
export const grams = (v: number) => `${Math.round(v * 10) / 10} g`;
export const signed = (v: number, unit = '') =>
	`${v > 0 ? '+' : v < 0 ? '−' : '±'}${Math.abs(Math.round(v * 10) / 10)}${unit}`;

export function dateLabel(iso: string): string {
	return new Date(iso).toLocaleDateString('fr-FR', {
		weekday: 'long',
		day: 'numeric',
		month: 'long'
	});
}

export function timeLabel(iso: string): string {
	return new Date(iso).toLocaleTimeString('fr-FR', { hour: '2-digit', minute: '2-digit' });
}

export function shortDate(iso: string): string {
	return new Date(iso).toLocaleDateString('fr-FR', { day: '2-digit', month: '2-digit' });
}

export function isoDate(d: Date): string {
	const off = d.getTimezoneOffset();
	return new Date(d.getTime() - off * 60000).toISOString().slice(0, 10);
}

/** Valeur pour un <input type="datetime-local"> à partir d'une date locale. */
export function localDateTime(d: Date): string {
	const off = d.getTimezoneOffset();
	return new Date(d.getTime() - off * 60000).toISOString().slice(0, 16);
}
