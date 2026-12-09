<script lang="ts">
	// Attente d'une réponse de l'IA : simple compteur de secondes (le backend ne renvoie qu'un résultat final).
	import { onDestroy } from 'svelte';
	import Spinner from './Spinner.svelte';

	let { label }: { label: string } = $props();
	let elapsed = $state(0);
	const timer = setInterval(() => (elapsed += 1), 1000);
	onDestroy(() => clearInterval(timer));
</script>

<p><Spinner {label} /></p>
<p class="muted small">
	{elapsed} s · l'IA tourne en local, cela prend généralement 10 à 40 secondes.
</p>
