package service;

import dao.ProductSkuDAO;
import model.ProductSku;

import java.sql.SQLException;
import java.util.List;

public class SkuBulkService {

    private static final int MAX_SKUS_PER_BATCH = 200;

    public List<Integer> insertBulk(
            int productId,
            List<ProductSku> skuList)
            throws SQLException {

        validateBatchInput(
                productId,
                skuList
        );

        ProductSkuDAO skuDAO
                = new ProductSkuDAO();

        return skuDAO.insertBulk(
                productId,
                skuList
        );
    }

    private void validateBatchInput(
            int productId,
            List<ProductSku> skuList) {

        if (productId <= 0) {

            throw new IllegalArgumentException(
                    "Product ID không hợp lệ."
            );
        }

        if (skuList == null || skuList.isEmpty()) {

            throw new IllegalArgumentException(
                    "Danh sách SKU không được để trống."
            );
        }

        if (skuList.size() > MAX_SKUS_PER_BATCH) {

            throw new IllegalArgumentException(
                    "Chỉ được tạo tối đa "
                    + MAX_SKUS_PER_BATCH
                    + " SKU trong một lần."
            );
        }

        for (ProductSku sku : skuList) {

            if (sku == null
                    || sku.getProductId() != productId) {

                throw new IllegalArgumentException(
                        "Danh sách chứa SKU không hợp lệ."
                );
            }

            if (sku.getSkuId() != 0
                    || sku.getVariantId() != 0) {

                throw new IllegalArgumentException(
                        "Chỉ được tạo SKU mới."
                );
            }
        }
    }
}