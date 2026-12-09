/** Icône de secours pour un aliment sans photo (aliments génériques, estimations de l'IA). */
const RULES: [RegExp, string][] = [
	[/sauce|mayo|ketchup|aioli|vinaigrette|harissa|pesto|tzatziki/, '🥫'],
	[/huile|beurre/, '🧈'],
	[/frite|pomme de terre|patate/, '🍟'],
	[/riz|risotto/, '🍚'],
	[/pate|spaghetti|nouille|tagliatelle|lasagne|ramen/, '🍝'],
	[/pain|baguette|toast|sandwich|wrap|tortilla|galette/, '🥖'],
	[/pizza/, '🍕'],
	[/burger/, '🍔'],
	[/kebab|doner|shawarma|gyros/, '🥙'],
	[/taco|burrito/, '🌮'],
	[/poulet|dinde|volaille|canard/, '🍗'],
	[/boeuf|steak|veau|agneau|porc|viande|jambon|lard|saucisse|merguez/, '🥩'],
	[/saumon|thon|poisson|cabillaud|crevette|sushi|maki|fruits de mer/, '🐟'],
	[/oeuf|omelette/, '🥚'],
	[/fromage|mozzarella|emmental|cheddar|feta|parmesan|chevre/, '🧀'],
	[/yaourt|skyr|lait|creme/, '🥛'],
	[/salade|laitue|epinard|roquette|mache/, '🥬'],
	[/tomate/, '🍅'],
	[/carotte/, '🥕'],
	[/concombre|cornichon|courgette/, '🥒'],
	[/brocoli|chou/, '🥦'],
	[/avocat/, '🥑'],
	[/champignon/, '🍄'],
	[/oignon|ail|echalote/, '🧅'],
	[/mais/, '🌽'],
	[/haricot|lentille|pois|chiche|quinoa|boulgour|semoule/, '🫘'],
	[/pomme|poire/, '🍎'],
	[/banane/, '🍌'],
	[/fraise|framboise|myrtille|fruit rouge/, '🍓'],
	[/orange|citron|clementine/, '🍊'],
	[/chocolat|nutella|cacao/, '🍫'],
	[/gateau|cake|patisserie|tarte|croissant|brioche|viennoiserie/, '🥐'],
	[/biscuit|cookie/, '🍪'],
	[/glace/, '🍨'],
	[/soupe|veloute/, '🍲'],
	[/cafe/, '☕'],
	[/jus|soda|boisson|coca|the/, '🥤'],
	[/noix|amande|cacahuete|noisette/, '🥜']
];

export function foodEmoji(name: string): string {
	const n = name.toLowerCase().normalize('NFD').replace(/[̀-ͯ]/g, '');
	return RULES.find(([re]) => re.test(n))?.[1] ?? '🍽️';
}
