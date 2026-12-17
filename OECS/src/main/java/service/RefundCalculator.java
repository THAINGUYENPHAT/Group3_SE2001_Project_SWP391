package service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** BR-48/50: shared VND calculation for preview and official allocation. */
public final class RefundCalculator {
    private RefundCalculator() { }

    public static final class Amounts {
        public final BigDecimal gross, discount, merchandise, shipping, total;
        private Amounts(BigDecimal gross, BigDecimal merchandise, BigDecimal shipping) {
            this.gross = gross;
            this.merchandise = merchandise;
            this.discount = gross.subtract(merchandise);
            this.shipping = shipping;
            this.total = merchandise.add(shipping);
        }
    }

    public static Amounts calculateCumulative(BigDecimal subtotal, BigDecimal discount,
            BigDecimal shipping, BigDecimal paidTotal, BigDecimal previousGross,
            BigDecimal previousMerchandise, BigDecimal previousShipping,
            BigDecimal newGross, boolean fullRequestEligible) {
        for (BigDecimal amount : new BigDecimal[]{subtotal, discount, shipping, paidTotal,
                previousGross, previousMerchandise, previousShipping, newGross}) {
            if (amount == null || amount.signum() < 0) {
                throw new IllegalArgumentException("Dữ liệu tiền hoàn không hợp lệ.");
            }
        }
        BigDecimal net = subtotal.subtract(discount);
        BigDecimal paidMerchandise = paidTotal.subtract(shipping);
        BigDecimal cumulativeGross = previousGross.add(newGross);
        if (net.signum() < 0 || paidMerchandise.signum() < 0
                || net.add(shipping).setScale(0, RoundingMode.HALF_UP).compareTo(paidTotal) != 0
                || cumulativeGross.compareTo(subtotal) > 0
                || previousMerchandise.compareTo(paidMerchandise) > 0
                || previousShipping.compareTo(shipping) > 0) {
            throw new IllegalArgumentException("Dữ liệu đơn hàng hoặc tiền hoàn cần đối soát.");
        }
        BigDecimal cumulative = subtotal.signum() == 0 ? BigDecimal.ZERO
                : net.multiply(cumulativeGross).divide(subtotal, 0, RoundingMode.HALF_UP);
        cumulative = cumulative.min(paidMerchandise);
        BigDecimal merchandise = cumulative.subtract(previousMerchandise);
        if (merchandise.signum() < 0) {
            throw new IllegalArgumentException("Khoản hoàn trước đó vượt mức tích lũy. Cần đối soát.");
        }
        BigDecimal shipRefund = fullRequestEligible && previousShipping.signum() == 0
                ? shipping : BigDecimal.ZERO;
        if (previousMerchandise.add(previousShipping).add(merchandise).add(shipRefund)
                .compareTo(paidTotal) > 0) {
            throw new IllegalArgumentException("Tổng tiền hoàn vượt số tiền đã thanh toán.");
        }
        return new Amounts(newGross, merchandise, shipRefund);
    }
}
