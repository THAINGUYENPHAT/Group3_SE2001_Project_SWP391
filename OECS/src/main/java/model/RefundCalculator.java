package service;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class RefundCalculator {

    private RefundCalculator() {
    }

    public static BigDecimal calculate(
            BigDecimal subtotal,
            BigDecimal discountAmount,
            BigDecimal shippingFee,
            BigDecimal totalAmount,
            BigDecimal grossBefore,
            BigDecimal unitPrice,
            int purchasedQuantity,
            int previousQuantity,
            int returnQuantity) {

        // 1. Validate dữ liệu tiền.

        validateMoney(subtotal);
        validateMoney(discountAmount);
        validateMoney(shippingFee);
        validateMoney(totalAmount);
        validateMoney(grossBefore);
        validateMoney(unitPrice);

        if (discountAmount.compareTo(subtotal) > 0) {

            throw new IllegalArgumentException(
                    "Giá trị giảm giá vượt tổng tiền hàng."
            );
        }

        // 2. Validate số lượng trả.

        if (purchasedQuantity <= 0
                || previousQuantity < 0
                || returnQuantity <= 0
                || (long) previousQuantity + returnQuantity
                > purchasedQuantity) {

            throw new IllegalArgumentException(
                    "Số lượng hoàn trả không hợp lệ."
            );
        }

        BigDecimal lineGross = unitPrice.multiply(
                BigDecimal.valueOf(purchasedQuantity)
        );

        if (grossBefore.add(lineGross)
                .compareTo(subtotal) > 0) {

            throw new IllegalArgumentException(
                    "Giá trị sản phẩm không khớp đơn hàng."
            );
        }

        // 3. Đối chiếu tổng tiền ban đầu.

        BigDecimal expectedTotal = subtotal
                .subtract(discountAmount)
                .add(shippingFee)
                .setScale(0, RoundingMode.HALF_UP);

        if (expectedTotal.compareTo(totalAmount) != 0) {

            throw new IllegalArgumentException(
                    "Tổng tiền đơn hàng không khớp. "
                    + "Cần kiểm tra dữ liệu trước khi hoàn tiền."
            );
        }

        // 4. Không hoàn phí vận chuyển.

        BigDecimal paidGoods = totalAmount
                .subtract(shippingFee);

        if (paidGoods.signum() < 0) {

            throw new IllegalArgumentException(
                    "Số tiền hàng thực tế không hợp lệ."
            );
        }

        paidGoods = paidGoods.setScale(
                0,
                RoundingMode.UNNECESSARY
        );

        if (subtotal.signum() == 0) {

            return BigDecimal.ZERO;
        }

        // 5. Xác định khoảng giá trị sản phẩm trả
        // trong tổng giá trị đơn hàng.

        BigDecimal start = grossBefore.add(
                unitPrice.multiply(
                        BigDecimal.valueOf(previousQuantity)
                )
        );

        BigDecimal end = start.add(
                unitPrice.multiply(
                        BigDecimal.valueOf(returnQuantity)
                )
        );

        // 6. Phân bổ tích lũy để tránh sai số
        // khi hoàn tiền nhiều lần.

        BigDecimal before = paidGoods
                .multiply(start)
                .divide(
                        subtotal,
                        0,
                        RoundingMode.DOWN
                );

        BigDecimal after = paidGoods
                .multiply(end)
                .divide(
                        subtotal,
                        0,
                        RoundingMode.DOWN
                );

        BigDecimal refundAmount = after.subtract(before);

        // 7. Kiểm tra giới hạn tiền hoàn.

        if (refundAmount.signum() < 0
                || refundAmount.compareTo(paidGoods) > 0) {

            throw new IllegalStateException(
                    "Số tiền hoàn vượt giới hạn cho phép."
            );
        }

        return refundAmount;
    }

    private static void validateMoney(BigDecimal amount) {

        if (amount == null || amount.signum() < 0) {

            throw new IllegalArgumentException(
                    "Dữ liệu số tiền không hợp lệ."
            );
        }
    }
}