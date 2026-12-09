<script lang="ts">
	let {
		grade,
		score,
		size = 'md'
	}: { grade: string | null; score?: number; size?: 'sm' | 'md' | 'lg' } = $props();
	const colors: Record<string, string> = {
		A: '#2f8a57',
		B: '#7bb33a',
		C: '#e2a93b',
		D: '#e07a2f',
		E: '#d9573f'
	};
</script>

{#if grade}
	<span
		class="badge {size}"
		style:background={colors[grade] ?? '#999'}
		title={score !== undefined ? `Score d'équilibre : ${score}/100` : `Score ${grade}`}
	>
		{grade}{#if score !== undefined && size === 'lg'}<small>{score}</small>{/if}
	</span>
{/if}

<style>
	.badge {
		display: inline-flex;
		align-items: baseline;
		justify-content: center;
		gap: 0.15rem;
		color: white;
		font-weight: 800;
		border-radius: 8px;
		line-height: 1;
	}

	.sm {
		font-size: 0.75rem;
		padding: 0.2rem 0.4rem;
	}

	.md {
		font-size: 0.95rem;
		padding: 0.3rem 0.55rem;
	}

	.lg {
		font-size: 1.6rem;
		padding: 0.45rem 0.7rem;
		border-radius: 12px;
	}

	small {
		font-size: 0.7rem;
		opacity: 0.85;
	}
</style>
