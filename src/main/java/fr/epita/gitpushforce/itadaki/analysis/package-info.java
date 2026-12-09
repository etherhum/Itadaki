/**
 * Cœur du projet : un repas = une photo + ses tentatives d'analyse successives.
 * Pipeline d'une analyse : {@code PlateVisionService} (vision) → {@code NutritionGrounder} (tool calling)
 * → {@code AnalysisAssembler} (calculs en Java). Une correction ajoute avant {@code CorrectionInterpreter}
 * et après {@code CorrectionGuard}. Le tout est orchestré par {@code MealService}.
 */
package fr.epita.gitpushforce.itadaki.analysis;
