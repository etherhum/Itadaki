<script lang="ts">
	import { tick } from 'svelte';
	import { coach } from '#lib/api/endpoints.js';
	import type { ChatMessage } from '#lib/api/types.js';
	import Spinner from '#lib/components/Spinner.svelte';

	let messages = $state<ChatMessage[]>([]);
	let input = $state('');
	let busy = $state(false);
	let error = $state('');
	let list: HTMLDivElement | undefined = $state();

	const suggestions = [
		"Combien de protéines ai-je mangé aujourd'hui ?",
		'Que pourrais-je manger ce soir pour équilibrer ma journée ?',
		'Comment se passe ma semaine par rapport à mon objectif ?',
		'Combien de calories dans 100 g de quinoa cuit ?'
	];

	async function scroll() {
		await tick();
		list?.scrollTo({ top: list.scrollHeight, behavior: 'smooth' });
	}

	async function send(text = input) {
		const message = text.trim();
		if (!message || busy) return;
		messages.push({ role: 'user', text: message });
		input = '';
		busy = true;
		error = '';
		void scroll();
		try {
			messages.push(await coach.chat(message));
		} catch (e) {
			error = (e as Error).message;
		} finally {
			busy = false;
			void scroll();
		}
	}

	async function reset() {
		await coach.reset();
		messages = [];
	}

	void coach.history().then((h) => {
		messages = h;
		void scroll();
	});
</script>

<div class="spread">
	<div>
		<h1>Coach nutrition</h1>
		<p class="muted">
			Une IA qui connaît vos repas et vos objectifs (outils sur votre historique, mémoire de
			conversation).
		</p>
	</div>
	{#if messages.length}<button class="btn small" onclick={reset}>Nouvelle conversation</button>{/if}
</div>

<div class="card chat">
	<div class="messages" bind:this={list}>
		{#each messages as m, i (i)}
			{#if m.html}
				<!-- HTML produit par MarkdownConverter (HTML brut échappé, URL assainies) -->
				<!-- eslint-disable-next-line svelte/no-at-html-tags -->
				<div class="msg {m.role} md">{@html m.html}</div>
			{:else}
				<div class="msg {m.role}">{m.text}</div>
			{/if}
		{:else}
			<div class="empty">
				<p>Posez une question sur votre alimentation :</p>
				<div class="row center">
					{#each suggestions as s (s)}
						<button class="chip ask" onclick={() => send(s)}>{s}</button>
					{/each}
				</div>
			</div>
		{/each}
		{#if busy}<div class="msg assistant"><Spinner label="Le coach réfléchit…" /></div>{/if}
	</div>
	{#if error}<div class="alert">{error}</div>{/if}
	<form
		onsubmit={(e) => {
			e.preventDefault();
			void send();
		}}
	>
		<input placeholder="Votre question…" bind:value={input} maxlength="2000" disabled={busy} />
		<button class="btn primary" type="submit" disabled={busy || !input.trim()}>Envoyer</button>
	</form>
</div>

<style>
	.chat {
		display: grid;
		grid-template-rows: 1fr auto;
		gap: 0.75rem;
		height: calc(100vh - 240px);
		min-height: 420px;
		margin-top: 1rem;
	}

	.messages {
		overflow: auto;
		display: flex;
		flex-direction: column;
		gap: 0.6rem;
		padding-right: 0.25rem;
	}

	.msg {
		max-width: 78%;
		padding: 0.65rem 0.95rem;
		border-radius: 16px;
		white-space: pre-wrap;
		line-height: 1.45;
	}

	.msg.user {
		align-self: flex-end;
		background: var(--ink);
		color: white;
		border-bottom-right-radius: 4px;
	}

	.msg.assistant {
		align-self: flex-start;
		background: var(--surface-2);
		border: 1px solid var(--line);
		border-bottom-left-radius: 4px;
	}

	/* Réponses rendues depuis le Markdown : le HTML gère lui-même les retours à la ligne */
	.msg.md {
		white-space: normal;
	}

	.md :global(p) {
		margin: 0 0 0.5rem;
	}

	.md :global(:last-child) {
		margin-bottom: 0;
	}

	.md :global(ul),
	.md :global(ol) {
		margin: 0 0 0.5rem;
		padding-left: 1.25rem;
	}

	.md :global(table) {
		border-collapse: collapse;
		margin: 0.25rem 0 0.5rem;
		font-size: 0.9rem;
	}

	.md :global(th),
	.md :global(td) {
		border: 1px solid var(--line);
		padding: 0.3rem 0.6rem;
		text-align: left;
	}

	.md :global(th) {
		background: var(--surface);
	}

	.md :global(code) {
		font-size: 0.85em;
		background: var(--surface);
		padding: 0.05rem 0.3rem;
		border-radius: 4px;
	}

	.center {
		justify-content: center;
	}

	.ask {
		cursor: pointer;
		font: inherit;
		font-size: 0.85rem;
		padding: 0.4rem 0.8rem;
	}

	form {
		display: flex;
		gap: 0.5rem;
	}
</style>
