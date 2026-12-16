export function orderSuccess(signal) {
    // Copy the order number, or select it for manual copying on unsupported browsers.
    const copyOrder = document.getElementById('copyOrder');
    const copyStatus = document.getElementById('copyStatus');
    let clearMessage;
    signal.addEventListener('abort', () => clearTimeout(clearMessage), { once: true });

    copyOrder.addEventListener('click', async () => {
        const number = document.getElementById('orderNumber');
        try {
            await navigator.clipboard.writeText(number.textContent);
            copyStatus.textContent = 'Đã sao chép mã đơn hàng #' + number.textContent;
        } catch {
            const range = document.createRange();
            range.selectNodeContents(number);
            const selection = window.getSelection();
            selection.removeAllRanges();
            selection.addRange(range);
            copyStatus.textContent = 'Đã chọn mã đơn hàng. Hãy sao chép phần được chọn.';
        }
        clearTimeout(clearMessage);
        clearMessage = setTimeout(() => copyStatus.textContent = '', 3000);
    });

    // Keep the normal order-detail link for new tabs and browsers without dialog support.
    const preview = document.getElementById('orderPreview');
    if (preview && typeof preview.showModal === 'function') {
        document.getElementById('viewOrder').addEventListener('click', event => {
            if (event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return;
            event.preventDefault();
            preview.showModal();
        });
    }
}
