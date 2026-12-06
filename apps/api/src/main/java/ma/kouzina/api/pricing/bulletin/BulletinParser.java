package ma.kouzina.api.pricing.bulletin;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Extracts wholesale price bands (MAD per kg) from the French prose of the weekly Casablanca wholesale-market
 * bulletin as reported by H24info. Pure Java, no I/O.
 *
 * <p>The articles are written by journalists, not generated from a template, so this parser is deliberately
 * conservative: whenever a value cannot be attributed with certainty (two ranges in one clause, a lone number with
 * no "plancher"/"plafond", conflicting mentions) the product is <b>skipped with a reason</b>, never guessed.</p>
 *
 * <p>Handled phrasings (all seen in real bulletins): "à 2,50-6,50 DH/kg", "(2,00-5,50 DH/kg)", "entre 3,00 et
 * 4,50", "fourchette de 110,00 à 118,00", "passe de A à B" (B kept), "porté à B contre A" (A dropped),
 * "par rapport aux A" (A dropped), "plafond … à X" / "plancher … à Y", "respectivement à R1 et R2".
 * When only one bound is reported (the other "unchanged"), a partial band is returned for the caller to complete.</p>
 */
public final class BulletinParser {

    /** French aliases (accent-free, lower case) of catalog ingredients sold by weight. */
    private static final Map<String, String> MAPPED = Map.ofEntries(
            Map.entry("tomates", "tomato"), Map.entry("tomate", "tomato"),
            Map.entry("carottes", "carrot"),
            Map.entry("courgettes", "zucchini"),
            Map.entry("oignons secs", "onion"),
            Map.entry("pommes de terre", "potato"),
            Map.entry("aubergines", "eggplant"),
            Map.entry("chou-fleur", "cauliflower"), Map.entry("choux-fleurs", "cauliflower"),
            Map.entry("chou blanc", "cabbage"),
            Map.entry("poivrons", "bell_pepper"),
            Map.entry("navets", "turnip"),
            Map.entry("epinards", "spinach"),
            Map.entry("viande bovine", "beef"),
            Map.entry("viande ovine", "lamb"));

    /** Products we do not import but must recognise, so their numbers are never attributed to a neighbour. */
    private static final List<String> BOUNDARIES = List.of(
            "oignons frais", "courges", "concombres", "clementines", "avocats", "avocat", "oranges", "bananes",
            "pommes", "kaki", "grenades", "raisins", "raisin", "melons", "pasteques", "peches", "poires",
            "fraises", "figues", "mandarines", "citrons", "piments", "haricots", "petits pois", "feves",
            "betteraves", "artichauts", "laitues", "ail", "dattes", "prunes", "abricots", "nectarines", "coings",
            "bovin", "ovin", "volaille", "poulet", "dinde");

    private static final String N = "\\d{1,3}(?:,\\d{1,2})?";
    private static final String R = N + "\\s*-\\s*" + N;
    private static final Pattern RANGE = Pattern.compile("(" + N + ")\\s*-\\s*(" + N + ")\\s*dh/kg");
    private static final Pattern SINGLE = Pattern.compile("(" + N + ")\\s*dh/kg");
    private static final Pattern FLOOR = Pattern.compile("plancher|prix minimal|prix minimum|minimum");
    private static final Pattern CEILING = Pattern.compile("plafond|prix maximal|prix maximum|maximum");
    private static final Pattern PRONOUN_START = Pattern.compile("^(leur|leurs|son|sa|ses|celle|celui)\\b.*");

    public record Band(String ingredientCode, Long minCentimes, Long maxCentimes, String snippet) {

        public boolean complete() {
            return minCentimes != null && maxCentimes != null;
        }
    }

    public record Skipped(String ingredientCode, String reason, String snippet) {
    }

    public record Result(List<Band> bands, List<Skipped> skipped) {
    }

    private record Alias(String text, String code) {
    }

    private record Clause(String code, String text) {
    }

    private static final List<Alias> ALIASES;

    static {
        List<Alias> all = new ArrayList<>();
        MAPPED.forEach((text, code) -> all.add(new Alias(text, code)));
        BOUNDARIES.forEach(text -> all.add(new Alias(text, null)));
        all.sort(Comparator.comparingInt((Alias a) -> a.text().length()).reversed());
        ALIASES = List.copyOf(all);
    }

    private BulletinParser() {
    }

    public static Result parse(String html) {
        String text = normalize(html);
        Map<String, List<long[]>> found = new LinkedHashMap<>();   // code -> [min|-1, max|-1]
        Map<String, String> snippets = new LinkedHashMap<>();
        List<Skipped> skipped = new ArrayList<>();

        Clause carried = null;
        for (String sentence : text.split("(?<=[.;!?])\\s+")) {
            List<Clause> clauses = clauses(sentence);
            if (clauses.isEmpty()) {
                // "Leur plafond passe de …" continues the previous sentence's last product.
                if (carried != null && PRONOUN_START.matcher(sentence).matches()) {
                    record(new Clause(carried.code(), sentence), found, snippets, skipped);
                }
                continue;
            }
            distributeRespectivement(clauses, found, snippets, skipped);
            carried = clauses.get(clauses.size() - 1);
        }

        List<Band> bands = new ArrayList<>();
        for (Map.Entry<String, List<long[]>> e : found.entrySet()) {
            String code = e.getKey();
            if (skipped.stream().anyMatch(s -> code.equals(s.ingredientCode()))) {
                continue; // an ambiguous mention may hold the real value: do not trust the clean one alone
            }
            List<long[]> values = e.getValue().stream().distinct().toList();
            long[] first = values.get(0);
            boolean conflict = values.stream().anyMatch(v -> v[0] != first[0] || v[1] != first[1]);
            if (conflict) {
                skipped.add(new Skipped(code, "Valeurs contradictoires dans l'article.", snippets.get(code)));
                continue;
            }
            bands.add(new Band(code, first[0] < 0 ? null : first[0], first[1] < 0 ? null : first[1], snippets.get(code)));
        }
        return new Result(List.copyOf(bands), List.copyOf(skipped));
    }

    /** "les concombres et les aubergines, respectivement à R1 et R2": hand R1 / R2 to the listed products in order. */
    private static void distributeRespectivement(List<Clause> clauses, Map<String, List<long[]>> found,
            Map<String, String> snippets, List<Skipped> skipped) {
        for (int i = 0; i < clauses.size(); i++) {
            Clause clause = clauses.get(i);
            String cleaned = dropOldValues(clause.text());
            if (cleaned.contains("respectivement")) {
                List<long[]> ranges = ranges(cleaned);
                int k = ranges.size();
                boolean previousEmpty = k >= 2 && i - (k - 1) >= 0;
                for (int j = i - (k - 1); previousEmpty && j < i; j++) {
                    previousEmpty = !SINGLE.matcher(dropOldValues(clauses.get(j).text())).find();
                }
                if (previousEmpty) {
                    for (int j = 0; j < k; j++) {
                        Clause target = clauses.get(i - (k - 1) + j);
                        if (target.code() != null) {
                            found.computeIfAbsent(target.code(), c -> new ArrayList<>()).add(ranges.get(j));
                            snippets.putIfAbsent(target.code(), clause.text());
                        }
                    }
                    continue;
                }
            }
            record(clause, found, snippets, skipped);
        }
    }

    private static void record(Clause clause, Map<String, List<long[]>> found, Map<String, String> snippets,
            List<Skipped> skipped) {
        if (clause.code() == null) {
            return;
        }
        String cleaned = dropOldValues(clause.text());
        List<long[]> ranges = ranges(cleaned);
        String withoutRanges = RANGE.matcher(cleaned).replaceAll(" ");
        List<Integer> singlePositions = new ArrayList<>();
        List<Long> singleValues = new ArrayList<>();
        Matcher m = SINGLE.matcher(withoutRanges);
        while (m.find()) {
            singlePositions.add(m.start());
            singleValues.add(centimes(m.group(1)));
        }
        if (ranges.isEmpty() && singleValues.isEmpty()) {
            return; // mentioned without a price (intro, conclusion, "demeurent stables")
        }
        if (ranges.size() > 1 || (ranges.size() == 1 && !singleValues.isEmpty())) {
            skipped.add(new Skipped(clause.code(), "Plusieurs prix pour ce produit dans la meme phrase.", clause.text()));
            return;
        }
        long[] value;
        if (ranges.size() == 1) {
            value = ranges.get(0);
        } else {
            long min = -1;
            long max = -1;
            for (int i = 0; i < singleValues.size(); i++) {
                String before = withoutRanges.substring(0, singlePositions.get(i));
                int floorAt = lastIndex(FLOOR, before);
                int ceilingAt = lastIndex(CEILING, before);
                if (floorAt < 0 && ceilingAt < 0) {
                    skipped.add(new Skipped(clause.code(), "Prix sans indication plancher/plafond.", clause.text()));
                    return;
                }
                boolean isFloor = floorAt > ceilingAt;
                if ((isFloor && min >= 0) || (!isFloor && max >= 0)) {
                    skipped.add(new Skipped(clause.code(), "Plancher ou plafond cite deux fois.", clause.text()));
                    return;
                }
                if (isFloor) {
                    min = singleValues.get(i);
                } else {
                    max = singleValues.get(i);
                }
            }
            value = new long[] {min, max};
        }
        found.computeIfAbsent(clause.code(), c -> new ArrayList<>()).add(value);
        snippets.putIfAbsent(clause.code(), clause.text());
    }

    /** Splits a sentence into one clause per product mention (longest alias first, no overlaps). */
    private static List<Clause> clauses(String sentence) {
        List<int[]> hits = new ArrayList<>();   // start, end, aliasIndex
        for (int a = 0; a < ALIASES.size(); a++) {
            Matcher m = Pattern.compile("\\b" + Pattern.quote(ALIASES.get(a).text()) + "\\b").matcher(sentence);
            while (m.find()) {
                int start = m.start();
                int end = m.end();
                boolean overlaps = hits.stream().anyMatch(h -> start < h[1] && end > h[0]);
                if (!overlaps) {
                    hits.add(new int[] {start, end, a});
                }
            }
        }
        hits.sort(Comparator.comparingInt(h -> h[0]));
        List<Clause> clauses = new ArrayList<>();
        for (int i = 0; i < hits.size(); i++) {
            int end = i + 1 < hits.size() ? hits.get(i + 1)[0] : sentence.length();
            clauses.add(new Clause(ALIASES.get(hits.get(i)[2]).code(), sentence.substring(hits.get(i)[0], end)));
        }
        return clauses;
    }

    /** Removes previous-week values so only the current ones remain. */
    static String dropOldValues(String clause) {
        String c = clause;
        c = c.replaceAll("(contre|par rapport aux?)\\s+(?:" + R + "|" + N + ")(?:\\s*dh/kg)?", " ");
        c = c.replaceAll("fourchette\\s+de\\s+(" + N + ")(?:\\s*dh/kg)?\\s+a\\s+(" + N + ")", "fourchette $1-$2");
        c = c.replaceAll("\\bde\\s+(?:" + R + "|" + N + ")(?:\\s*dh/kg)?\\s+a\\s+", " a ");
        c = c.replaceAll("entre\\s+(" + N + ")\\s+et\\s+(" + N + ")", "$1-$2");
        return c;
    }

    private static List<long[]> ranges(String cleaned) {
        List<long[]> out = new ArrayList<>();
        Matcher m = RANGE.matcher(cleaned);
        while (m.find()) {
            out.add(new long[] {centimes(m.group(1)), centimes(m.group(2))});
        }
        return out;
    }

    private static int lastIndex(Pattern pattern, String text) {
        int last = -1;
        Matcher m = pattern.matcher(text);
        while (m.find()) {
            last = m.start();
        }
        return last;
    }

    private static long centimes(String number) {
        return new BigDecimal(number.replace(',', '.')).movePointRight(2).longValueExact();
    }

    /** HTML to lower-case, accent-free text with one dash kind and "dh/kg" as the only unit spelling. */
    static String normalize(String html) {
        String t = html == null ? "" : html;
        t = t.replaceAll("(?is)<(script|style)[^>]*>.*?</\\1>", " ");
        t = t.replaceAll("<[^>]+>", " ");
        t = decodeEntities(t);
        t = Normalizer.normalize(t, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        t = t.toLowerCase(java.util.Locale.ROOT);
        t = t.replaceAll("[\\u2010-\\u2015\\u2212]", "-");
        t = t.replace('\u00a0', ' ').replace('\u202f', ' ').replace('\u2019', '\'');
        t = t.replaceAll("dirhams?\\s+(?:le|par)\\s+kilogrammes?\\s*\\(\\s*dh\\s*/\\s*kg\\s*\\)", "dh/kg");
        t = t.replaceAll("dirhams?\\s+(?:le|par)\\s+kilogrammes?", "dh/kg");
        t = t.replaceAll("dh\\s*/\\s*kg", "dh/kg");
        t = t.replaceAll("\\s+", " ").trim();
        return t;
    }

    private static String decodeEntities(String s) {
        Matcher m = Pattern.compile("&#(x?)([0-9a-fA-F]+);").matcher(s);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            int code = Integer.parseInt(m.group(2), m.group(1).isEmpty() ? 10 : 16);
            m.appendReplacement(out, Matcher.quoteReplacement(new String(Character.toChars(code))));
        }
        m.appendTail(out);
        return out.toString()
                .replace("&nbsp;", " ").replace("&rsquo;", "'").replace("&lsquo;", "'").replace("&laquo;", "\"")
                .replace("&raquo;", "\"").replace("&ndash;", "-").replace("&mdash;", "-").replace("&amp;", "&")
                .replace("&eacute;", "e").replace("&egrave;", "e").replace("&agrave;", "a").replace("&ccedil;", "c");
    }
}
