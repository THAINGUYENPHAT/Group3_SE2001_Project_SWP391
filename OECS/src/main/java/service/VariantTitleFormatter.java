package service;

import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;
import model.SkuAttributeValue;

/** Formats the selected variant's configuration for storefront card titles. */
public final class VariantTitleFormatter {
    private VariantTitleFormatter() {}

    private static String normalize(String s) {
        if (s == null) return "";
        return Normalizer.normalize(s, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").replace('đ', 'd').replace('Đ', 'D')
                .toLowerCase(Locale.ROOT).trim();
    }

    private static boolean color(String name) {
        String n = normalize(name);
        return n.contains("mau") || n.contains("color") || n.contains("colour");
    }

    private static int priority(String name) {
        String n = normalize(name);
        if (n.contains("storage") || n.contains("luu tru") || n.contains("rom")
                || n.contains("ssd") || n.contains("o cung")) return 0;
        if (n.contains("ram")) return 1;
        return 2;
    }

    public static String format(String productName, List<SkuAttributeValue> attributes) {
        String base = productName == null ? "" : productName.trim();
        if (attributes == null || attributes.isEmpty()) return base;
        List<SkuAttributeValue> rows = new ArrayList<>();
        for (SkuAttributeValue a : attributes) {
            if (a != null && a.getDisplayValue() != null && !a.getDisplayValue().trim().isEmpty()) rows.add(a);
        }
        boolean hasNonColor = rows.stream().anyMatch(a -> !color(a.getAttributeName()));
        rows.sort(Comparator.comparingInt((SkuAttributeValue a) -> priority(a.getAttributeName()))
                .thenComparingInt(SkuAttributeValue::getAttributeId));
        Set<String> used = new HashSet<>();
        StringJoiner suffix = new StringJoiner(" / ");
        int count = 0;
        for (SkuAttributeValue a : rows) {
            if (hasNonColor && color(a.getAttributeName())) continue;
            String value = a.getDisplayValue().trim().replaceAll("(?i)(\\d)\\s+(GB|TB|MB)\\b", "$1$2");
            String key = normalize(value);
            if (key.isEmpty() || key.length() > 40 || !used.add(key)) continue;
            if (Pattern.compile("(?<![\\p{L}\\p{N}])" + Pattern.quote(key) + "(?![\\p{L}\\p{N}])")
                    .matcher(normalize(base)).find()) continue;
            suffix.add(value);
            if (++count == 3) break;
        }
        return count == 0 ? base : base + " " + suffix;
    }
}
