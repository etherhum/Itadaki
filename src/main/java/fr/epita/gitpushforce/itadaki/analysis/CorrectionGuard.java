package fr.epita.gitpushforce.itadaki.analysis;

import java.util.ArrayList;
import java.util.List;

import fr.epita.gitpushforce.itadaki.ai.output.CorrectionIntent;
import fr.epita.gitpushforce.itadaki.ai.output.PlateRecognition;
import fr.epita.gitpushforce.itadaki.common.TextNormalizer;

/**
 * Garde-fou déterministe : vérifie qu'une ré-analyse respecte bien les corrections
 * (remplacements faits, ingrédients retirés absents, ingrédients ajoutés présents).
 * En cas d'écart, le service relance le modèle avec la liste des problèmes.
 */
final class CorrectionGuard {

    private CorrectionGuard() {
    }

    static List<String> violations(PlateRecognition rec, List<CorrectionIntent> intents) {
        var problems = new ArrayList<String>();
        String haystack = TextNormalizer.normalize(rec.dishName() + " " + String.join(" ",
                rec.ingredients().stream().map(PlateRecognition.RecognizedIngredient::name).toList()));
        List<String> names = rec.ingredients().stream().map(i -> TextNormalizer.normalize(i.name())).toList();

        CorrectionIntent latest = intents.isEmpty() ? null : intents.getLast();
        for (CorrectionIntent intent : intents) {
            boolean isLatest = intent == latest;
            for (var r : intent.replacements()) {
                if (r.to() != null && !r.to().isBlank() && !containsAnyWord(haystack, r.to())) {
                    problems.add("« " + r.to() + " » devrait apparaître à la place de « " + r.from() + " »");
                }
                if (isLatest && r.from() != null && !r.from().isBlank() && !mentions(r.to(), r.from())
                        && names.stream().anyMatch(n -> n.equals(TextNormalizer.normalize(r.from())))) {
                    problems.add("« " + r.from() + " » est encore présent alors que l'utilisateur dit que c'est « " + r.to() + " »");
                }
            }
            for (String removed : intent.removed()) {
                if (names.stream().anyMatch(n -> n.contains(TextNormalizer.normalize(removed)))) {
                    problems.add("« " + removed + " » doit être retiré de l'assiette");
                }
            }
            for (String added : intent.added()) {
                if (!containsAnyWord(haystack, added)) {
                    problems.add("« " + added + " » doit faire partie des ingrédients");
                }
            }
        }
        return problems;
    }

    /** Au moins un mot significatif (≥ 4 lettres) du terme est présent dans le texte. */
    private static boolean containsAnyWord(String haystack, String term) {
        var words = TextNormalizer.normalize(term).split(" ");
        boolean any = false;
        for (String w : words) {
            if (w.length() >= 4) {
                any = true;
                String stem = w.endsWith("s") || w.endsWith("x") ? w.substring(0, w.length() - 1) : w;
                if (haystack.contains(stem)) {
                    return true;
                }
            }
        }
        return !any; // terme trop court pour être vérifié : on ne bloque pas
    }

    private static boolean mentions(String text, String term) {
        return text != null && TextNormalizer.normalize(text).contains(TextNormalizer.normalize(term));
    }
}
