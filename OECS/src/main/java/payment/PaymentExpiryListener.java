package payment;

import dao.PaymentDAO;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;

import java.sql.SQLException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

@WebListener
public class PaymentExpiryListener implements ServletContextListener {

    private static final Logger LOGGER =
            Logger.getLogger(PaymentExpiryListener.class.getName());

    private static final int SCAN_DELAY_SECONDS = 30;

    private final PaymentDAO payments = new PaymentDAO();

    private ScheduledExecutorService worker;

    /**
     * UC-10 (FR-06) starts one scan immediately and waits 30 seconds after each completed scan.
     * The delay never extends the payment deadline.
     */
    @Override
    public void contextInitialized(ServletContextEvent event) {

        if (!PaymentDAO.isPaymentEnabled() || worker != null) {
            return;
        }

        worker = Executors.newSingleThreadScheduledExecutor(task -> {
            Thread thread = new Thread(task, "oecs-payment-expiry");
            thread.setDaemon(true);
            return thread;
        });

        worker.scheduleWithFixedDelay(
                this::scanExpiredOrders,
                0,
                SCAN_DELAY_SECONDS,
                TimeUnit.SECONDS
        );
    }

    /** UC-10 (FR-06): Recheck unsettled attempts before expiring unpaid orders. */
    private void scanExpiredOrders() {

        try {

            payments.expireBatch();

        } catch (SQLException | RuntimeException ex) {

            // An uncaught exception would prevent all subsequent scans.
            LOGGER.log(
                    Level.SEVERE,
                    "Lỗi khi quét đơn hết hạn. Hệ thống sẽ thử lại ở lượt sau.",
                    ex
            );
        }
    }

    @Override
    public void contextDestroyed(ServletContextEvent event) {

        if (worker == null) {
            return;
        }

        worker.shutdownNow();

        try {

            if (!worker.awaitTermination(5, TimeUnit.SECONDS)) {

                LOGGER.warning(
                        "Tác vụ quét đơn hết hạn chưa dừng sau 5 giây."
                );
            }

        } catch (InterruptedException ex) {

            Thread.currentThread().interrupt();
        }
    }
}