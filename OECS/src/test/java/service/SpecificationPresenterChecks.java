package service;

import controller.ShopServlet.SpecificationPresenter;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import model.ProductSpec;
import model.ProductVariant;
import model.SkuAttributeValue;

public class SpecificationPresenterChecks {
    public static void main(String[] args) {
        Map<Integer, ProductSpec> definitions = new LinkedHashMap<>();
        definitions.put(1, new ProductSpec(0, 1, "RAM", null, null, null, "Performance", "GB", 2));
        definitions.put(2, new ProductSpec(0, 2, "CPU", null, null, null, "Performance", null, 1));
        Map<Integer, SpecificationPresenter.Row> metadata =
                SpecificationPresenter.definitions("Laptop", definitions);
        List<SpecificationPresenter.Row> base = SpecificationPresenter.baseRows(
                Arrays.asList(new ProductSpec(1, "RAM", "8 GB"),
                        new ProductSpec(2, "CPU", "Core i5")), metadata, "Laptop");
        ProductVariant variant = new ProductVariant();
        SkuAttributeValue ram = new SkuAttributeValue();
        ram.setAttributeId(1);
        ram.setAttributeName("RAM");
        ram.setTextValue("16 GB");
        variant.setAttributeValues(Arrays.asList(ram));
        List<SpecificationPresenter.Row> merged =
                SpecificationPresenter.merge(base, variant, metadata, "Laptop");
        if (merged.size() != 2 || !"CPU".equals(merged.get(0).getName())
                || !"16 GB".equals(merged.get(1).getValue())
                || SpecificationPresenter.groups(merged).size() != 1
                || !"CPU".equals(SpecificationPresenter.featured(merged).get(0).getName())) {
            throw new AssertionError("Specification merge or ordering failed");
        }
        if (!"8 GB".equals(SpecificationPresenter.merge(base, null, metadata, "Laptop")
                .get(1).getValue())) {
            throw new AssertionError("Base specifications were modified");
        }
        System.out.println("Specification presentation checks passed");
    }
}
