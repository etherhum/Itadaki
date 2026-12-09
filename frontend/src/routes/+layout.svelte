<script lang="ts">
	import '../app.css';
	import favicon from '#lib/assets/favicon.svg';
	import { page } from '$app/state';
	import type { LayoutProps } from './$types';

	let { children }: LayoutProps = $props();

	const links = [
		{ href: '/', label: "Aujourd'hui", icon: '🍱' },
		{ href: '/analyze', label: 'Analyser', icon: '📷' },
		{ href: '/history', label: 'Historique', icon: '🗂' },
		{ href: '/stats', label: 'Évolution', icon: '📈' },
		{ href: '/coach', label: 'Coach', icon: '💬' },
		{ href: '/profile', label: 'Profil', icon: '⚙️' }
	];
	const active = (href: string) =>
		href === '/' ? page.url.pathname === '/' : page.url.pathname.startsWith(href);
</script>

<svelte:head>
	<link rel="icon" href={favicon} />
	<title>Itadaki いただき</title>
</svelte:head>

<header>
	<div class="inner">
		<a href="/" class="brand">
			<span class="logo">いただき</span>
			<span class="name">Itadaki</span>
		</a>
		<nav>
			{#each links as l (l.href)}
				<a href={l.href} class:active={active(l.href)}>
					<span class="icon" aria-hidden="true">{l.icon}</span><span class="label">{l.label}</span>
				</a>
			{/each}
		</nav>
	</div>
</header>

<main>
	{@render children()}
</main>

<style>
	header {
		position: sticky;
		top: 0;
		z-index: 10;
		background: color-mix(in srgb, var(--bg) 88%, transparent);
		backdrop-filter: blur(8px);
		border-bottom: 1px solid var(--line);
	}

	.inner,
	main {
		max-width: 1080px;
		margin: 0 auto;
		padding: 0 1.25rem;
	}

	.inner {
		display: flex;
		align-items: center;
		justify-content: space-between;
		gap: 1rem;
		height: 64px;
	}

	main {
		padding-top: 1.5rem;
		padding-bottom: 4rem;
	}

	.brand {
		display: flex;
		align-items: baseline;
		gap: 0.5rem;
		text-decoration: none;
	}

	.logo {
		font-size: 1.35rem;
		font-weight: 800;
		color: var(--accent);
	}

	.name {
		font-weight: 700;
		letter-spacing: 0.02em;
	}

	nav {
		display: flex;
		gap: 0.25rem;
	}

	nav a {
		display: flex;
		align-items: center;
		gap: 0.35rem;
		padding: 0.45rem 0.75rem;
		border-radius: 999px;
		text-decoration: none;
		font-weight: 600;
		font-size: 0.92rem;
		color: var(--muted);
	}

	nav a:hover {
		background: var(--surface);
		color: var(--ink);
	}

	nav a.active {
		background: var(--ink);
		color: white;
	}

	@media (max-width: 820px) {
		.label {
			display: none;
		}

		.name {
			display: none;
		}

		nav a {
			padding: 0.45rem 0.6rem;
		}
	}
</style>
