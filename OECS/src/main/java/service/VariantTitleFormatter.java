package service;

import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;
import model.SkuAttributeValue;

/** Formats product titles for storefront cards, checkout and customer orders. */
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

    /**
     * UC-08.1, UC-08.2 and UC-08.3 share the same product title at checkout and in order history.
     * Separates color before calling {@link #format} so even a color-only variant
     * shows its color below the product name.
     *
     * @param productName the base product name
     * @param variantLabel attribute pairs such as {@code Storage: 512GB | Color: Silver}
     * @return the configured {@code displayName} and a separate {@code color}, empty if absent
     */
    public static Map<String, String> formatOrderItem(String productName, String variantLabel) {
        String name = productName == null || productName.isBlank() ? "Sản phẩm đã đặt" : productName;
        List<SkuAttributeValue> configuration = new ArrayList<>();
        StringJoiner colors = new StringJoiner(" / ");
        String label = variantLabel == null ? "" : variantLabel;

        for (String part : label.split("\\|")) {
            String[] pair = part.split(":", 2);
            if (pair.length != 2 || pair[1].isBlank()) {
                continue;
            }
            String key = pair[0].trim();
            String value = pair[1].trim();
            if (color(key)) {
                colors.add(value);
            } else {
                configuration.add(new SkuAttributeValue(0, configuration.size(), value,
                        null, null, key, "TEXT", null));
            }
        }
        return Map.of("displayName", format(name, configuration), "color", colors.toString());
    }

    /**
     * Appends up to three distinct values to the product name, prioritizing storage and RAM.
     * Skips values already in the name and uses color only when no other attribute has a value.
     *
     * @param productName the base product name
     * @param attributes the selected variant's attributes
     * @return the product title with its available configuration
     */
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
