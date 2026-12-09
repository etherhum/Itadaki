<script lang="ts">
	let { label = '' }: { label?: string } = $props();
</script>

<span class="spinner" aria-hidden="true"></span>
{#if label}<span class="muted">{label}</span>{/if}

<style>
	.spinner {
		display: inline-block;
		width: 1rem;
		height: 1rem;
		border: 2px solid var(--line);
		border-top-color: var(--accent);
		border-radius: 50%;
		animation: spin 0.8s linear infinite;
		vertical-align: -0.15rem;
		margin-right: 0.4rem;
	}

	@keyframes spin {
		to {
			transform: rotate(360deg);
		}
	}
</style>
