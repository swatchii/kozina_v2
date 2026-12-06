package ma.kouzina.api.catalog;

import java.util.Set;

/** Resolves an ingredient's display name for a locale, falling back to French. */
public final class IngredientNames {

    private static final Set<String> SUPPORTED = Set.of("fr", "ar", "en");

    private IngredientNames() {
    }

    public static String of(Ingredient ingredient, String locale) {
        String wanted = locale == null || !SUPPORTED.contains(locale) ? "fr" : locale;
        String fallback = ingredient.getCode();
        for (IngredientTranslation t : ingredient.getTranslations()) {
            if (wanted.equals(t.getLocale())) {
                return t.getName();
            }
            if ("fr".equals(t.getLocale())) {
                fallback = t.getName();
            }
        }
        return fallback;
    }
}
