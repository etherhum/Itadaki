import { api, json } from './client.js';
import type {
	ChatMessage,
	ConversationMessage,
	DailySummary,
	Food,
	InsightsResponse,
	ManualItem,
	MealDetail,
	MealSummary,
	MealType,
	PageResult,
	PeriodSummary,
	Profile,
	Trend
} from './types.js';

export const meals = {
	create(photo: Blob, opts: { mealType?: MealType; eatenAt?: string; hint?: string }) {
		const form = new FormData();
		form.append('photo', photo, 'photo.jpg');
		if (opts.mealType) form.append('mealType', opts.mealType);
		if (opts.eatenAt) form.append('eatenAt', opts.eatenAt);
		if (opts.hint) form.append('hint', opts.hint);
		return api<MealDetail>('/meals', { method: 'POST', body: form });
	},
	list(params: { from?: string; to?: string; page?: number; size?: number } = {}) {
		const q = new URLSearchParams();
		Object.entries(params).forEach(([k, v]) => v !== undefined && v !== '' && q.set(k, String(v)));
		return api<PageResult<MealSummary>>(`/meals?${q}`);
	},
	get: (id: number) => api<MealDetail>(`/meals/${id}`),
	update: (id: number, body: { mealType?: MealType; eatenAt?: string }) =>
		api<MealDetail>(`/meals/${id}`, json('PATCH', body)),
	remove: (id: number) => api<void>(`/meals/${id}`, { method: 'DELETE' }),
	correct: (id: number, feedback: string) =>
		api<MealDetail>(`/meals/${id}/corrections`, json('POST', { feedback })),
	manual: (id: number, dishName: string, items: ManualItem[]) =>
		api<MealDetail>(`/meals/${id}/analyses/manual`, json('PUT', { dishName, items })),
	select: (id: number, analysisId: number) =>
		api<MealDetail>(`/meals/${id}/analyses/${analysisId}/select`, { method: 'POST' }),
	conversation: (id: number) => api<ConversationMessage[]>(`/meals/${id}/conversation`)
};

export const stats = {
	daily: (date?: string) => api<DailySummary>(`/stats/daily${date ? `?date=${date}` : ''}`),
	trend: (from?: string, to?: string) => {
		const q = new URLSearchParams();
		if (from) q.set('from', from);
		if (to) q.set('to', to);
		return api<Trend>(`/stats/trend?${q}`);
	},
	summary: (days = 7) => api<PeriodSummary>(`/stats/summary?days=${days}`)
};

export const profile = {
	get: () => api<Profile>('/profile'),
	update: (p: Profile) => api<Profile>('/profile', json('PUT', p))
};

export const insights = {
	get: (days = 7, refresh = false) =>
		api<InsightsResponse>(`/insights?days=${days}&refresh=${refresh}`)
};

export const coach = {
	chat: (message: string) => api<ChatMessage>('/coach/chat', json('POST', { message })),
	history: () => api<ChatMessage[]>('/coach/history'),
	reset: () => api<void>('/coach/history', { method: 'DELETE' })
};

export const foods = {
	search: (q: string, limit = 8) =>
		api<Food[]>(`/foods/search?q=${encodeURIComponent(q)}&limit=${limit}`)
};
