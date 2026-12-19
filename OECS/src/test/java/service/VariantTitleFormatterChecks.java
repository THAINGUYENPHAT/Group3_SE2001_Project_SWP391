package service;

import java.util.Arrays;
import java.util.Collections;
import model.SkuAttributeValue;

public final class VariantTitleFormatterChecks {
    private static SkuAttributeValue attr(int id, String name, String value) {
        return new SkuAttributeValue(0, id, value, null, null, name, "TEXT", null);
    }
    private static void expect(String expected, String actual) {
        if (!expected.equals(actual)) throw new AssertionError(expected + " != " + actual);
    }
    public static void main(String[] args) {
        expect("iPhone 15 Pro 128GB", VariantTitleFormatter.format("iPhone 15 Pro", Arrays.asList(
                attr(1, "Màu", "Đen"), attr(2, "Dung lượng lưu trữ", "128 GB"))));
        expect("Laptop 512GB / 16GB", VariantTitleFormatter.format("Laptop", Arrays.asList(
                attr(1, "RAM", "16GB"), attr(2, "SSD", "512 GB"))));
        expect("Watch Đen", VariantTitleFormatter.format("Watch", Collections.singletonList(attr(1, "Màu", "Đen"))));
        expect("Phone 128GB", VariantTitleFormatter.format("Phone 128GB", Collections.singletonList(attr(1, "ROM", "128GB"))));
        expect("Phone", VariantTitleFormatter.format("Phone", Collections.emptyList()));
        System.out.println("Variant title checks passed.");
    }
}
