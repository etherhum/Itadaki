package fr.epita.gitpushforce.itadaki.common;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/** Normalisation des noms d'aliments pour la recherche : minuscules, sans accents ni ponctuation. */
public final class TextNormalizer {

    private static final Pattern DIACRITICS = Pattern.compile("\\p{M}+");
    private static final Pattern NON_ALNUM = Pattern.compile("[^a-z0-9]+");

    private TextNormalizer() {
    }

    public static String normalize(String text) {
        if (text == null) {
            return "";
        }
        String s = Normalizer.normalize(text, Normalizer.Form.NFD);
        s = DIACRITICS.matcher(s).replaceAll("").toLowerCase(Locale.ROOT);
        return NON_ALNUM.matcher(s).replaceAll(" ").trim();
    }
}
