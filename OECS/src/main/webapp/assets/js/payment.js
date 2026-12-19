/** UC-10, BR-17: Show the server deadline and stop the timer when leaving this order. */
export function payment(signal) {
    const form = document.getElementById('payment-form');
    if (form) {
        form.addEventListener('submit', function (event) {
            const action = event.submitter && event.submitter.value;
            if (action === 'cancel') {
                OECSDialog.confirmSubmit(event, 'Bạn chắc chắn muốn hủy đơn hàng này?', {title: 'Hủy đơn hàng'});
            } else if (action === 'cod') {
                OECSDialog.confirmSubmit(event, 'Chuyển đơn sang thanh toán khi nhận hàng?', {title: 'Đổi phương thức thanh toán'});
            }
        });
    }

    // BR-17: Always use the time left on the order, including on retries.
    const expiry = document.getElementById('payment-expiry');
    if (!expiry) return;
    const remainingValue = expiry.dataset.remainingMs;
    const remainingMs = Number(remainingValue);
    // The 15-minute upper bound also accepts older orders. It never sets a new deadline.
    if (typeof remainingValue !== 'string' || remainingValue.trim() === ''
            || !Number.isFinite(remainingMs) || remainingMs > 15 * 60 * 1000) {
        expiry.textContent = '--:--';
        return;
    }
    // Use the server's remaining duration so the customer's clock does not affect expiry.
    const expiryDeadline = performance.now() + remainingMs;
    function updateExpiry() {
        const seconds = Math.max(0, Math.ceil((expiryDeadline - performance.now()) / 1000));
        expiry.textContent = String(Math.floor(seconds / 60)).padStart(2, '0')
                + ':' + String(seconds % 60).padStart(2, '0');
        if (seconds === 0) {
            document.getElementById('payment-pay-button').disabled = true;
            document.getElementById('payment-cod-button').disabled = true;
            // BR-18: Only the server can confirm nonpayment and release the reservation.
            document.getElementById('payment-status').textContent = 'Chờ xác minh';
            document.getElementById('payment-hint').hidden = true;
            document.getElementById('payment-expired-message').hidden = false;
            return false;
        }
        return true;
    }
    if (updateExpiry()) {
        const expiryTimer = window.setInterval(function () {
            if (!updateExpiry()) window.clearInterval(expiryTimer);
        }, 250);
        signal.addEventListener('abort', () => clearInterval(expiryTimer), { once: true });
    }
}
