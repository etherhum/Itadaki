export type MealType = 'BREAKFAST' | 'LUNCH' | 'SNACK' | 'DINNER';
export type AnalysisTrigger = 'INITIAL' | 'CORRECTION' | 'MANUAL_EDIT';
export type ItemSource = 'GENERIC' | 'OFF_DUMP' | 'AI_ESTIMATE';

export interface Nutrients {
	kcal: number;
	proteins: number;
	carbs: number;
	fat: number;
	fiber: number;
}

export interface MealScore {
	score: number;
	grade: string;
	positives: string[];
	negatives: string[];
}

export interface ItemView {
	id: number;
	name: string;
	grams: number;
	nutrients: Nutrients;
	source: ItemSource;
	foodCode: string | null;
	foodName: string | null;
	confidence: number;
	note: string | null;
}

export interface ItemChange {
	name: string;
	gramsBefore: number;
	gramsAfter: number;
	kcalBefore: number;
	kcalAfter: number;
}

export interface AnalysisDiff {
	fromAttempt: number;
	toAttempt: number;
	fromDish: string;
	toDish: string;
	dishChanged: boolean;
	added: string[];
	removed: string[];
	changed: ItemChange[];
	delta: Nutrients;
}

export interface AnalysisView {
	id: number;
	attemptNumber: number;
	trigger: AnalysisTrigger;
	current: boolean;
	userFeedback: string | null;
	correctionUnderstood: string | null;
	changeSummary: string | null;
	dishName: string;
	description: string | null;
	cuisine: string | null;
	confidence: number;
	alternatives: string[];
	totals: Nutrients;
	totalGrams: number;
	score: MealScore;
	warnings: string[];
	aiModel: string | null;
	durationMs: number | null;
	promptTokens: number | null;
	completionTokens: number | null;
	createdAt: string;
	items: ItemView[];
	diffFromPrevious: AnalysisDiff | null;
}

export interface MealDetail {
	id: number;
	photoUrl: string;
	mealType: MealType;
	eatenAt: string;
	createdAt: string;
	userHint: string | null;
	currentAnalysisId: number | null;
	analyses: AnalysisView[];
}

export interface MealSummary {
	id: number;
	photoUrl: string;
	mealType: MealType;
	eatenAt: string;
	dishName: string;
	totals: Nutrients;
	healthGrade: string | null;
	healthScore: number;
	attempts: number;
	corrected: boolean;
}

export interface PageResult<T> {
	content: T[];
	page: number;
	size: number;
	totalElements: number;
	totalPages: number;
}

export interface NutritionTargets {
	bmr: number;
	tdee: number;
	kcal: number;
	proteinsG: number;
	carbsG: number;
	fatG: number;
	fiberG: number;
	custom: boolean;
}

export interface DailySummary {
	date: string;
	totals: Nutrients;
	targets: NutritionTargets;
	kcalRemaining: number;
	kcalProgressPct: number;
	mealCount: number;
	averageHealthScore: number | null;
	meals: MealSummary[];
}

export interface DayPoint {
	date: string;
	totals: Nutrients;
	mealCount: number;
	averageHealthScore: number | null;
}

export interface Trend {
	from: string;
	to: string;
	targetKcal: number;
	days: DayPoint[];
}

export interface PeriodSummary {
	from: string;
	to: string;
	loggedDays: number;
	totalMeals: number;
	averagePerLoggedDay: Nutrients;
	macroSplitPct: { proteins: number; carbs: number; fat: number };
	daysWithinTarget: number;
	currentStreak: number;
	averageHealthScore: number | null;
	topDishes: { dishName: string; count: number; averageKcal: number }[];
	mealsByType: Record<string, number>;
	correctedMeals: number;
}

export type Sex = 'MALE' | 'FEMALE';
export type ActivityLevel = 'SEDENTARY' | 'LIGHT' | 'MODERATE' | 'ACTIVE' | 'VERY_ACTIVE';
export type Goal = 'LOSE' | 'MAINTAIN' | 'GAIN';

export interface Profile {
	displayName: string;
	sex: Sex;
	age: number;
	heightCm: number;
	weightKg: number;
	activityLevel: ActivityLevel;
	goal: Goal;
	customKcalTarget: number | null;
	proteinPct: number;
	carbsPct: number;
	fatPct: number;
	targets?: NutritionTargets;
}

export interface Tip {
	title: string;
	advice: string;
	category: string;
}

export interface InsightsResponse {
	from: string;
	to: string;
	mealCount: number;
	insights: { summary: string; strengths: string[]; tips: Tip[] };
}

export interface ChatMessage {
	role: 'user' | 'assistant';
	text: string;
	/** Rendu HTML du Markdown (réponses du coach uniquement), déjà échappé côté serveur. */
	html?: string | null;
}

export interface ConversationMessage {
	role: string;
	text: string;
	withImage: boolean;
}

export interface Food {
	code: string;
	name: string;
	brands: string | null;
	category: string | null;
	source: ItemSource;
	kcal100g: number;
	proteins100g: number;
	carbs100g: number;
	fat100g: number;
	nutriscoreGrade: string | null;
	servingGrams: number | null;
}

export interface ManualItem {
	name: string;
	grams: number;
	foodCode: string | null;
}
