export function checkout(signal, saved) {
    const orderForm = document.getElementById('orderForm');
    const orderButton = document.getElementById('placeOrderButton');
    const orderAddressId = document.getElementById('orderAddressId');
    const addressForm = document.getElementById('addressForm');
    const addressDialog = document.getElementById('addressDialog');
    const editor = document.getElementById('addressEditor');
    const editorForm = document.getElementById('editorForm');
    let editingOption = null;

<<<<<<< HEAD
// S03.2: One initialization per rendered Checkout page (native or Turbo).
(() => {
    const initialized = new WeakSet();
    const paymentKey = 'checkoutPayment';
    function clearPayment() {
        try { sessionStorage.removeItem(paymentKey); } catch (_) {}
    }
    function initCheckout() {
        const orderForm = document.getElementById('orderForm');
        if (!orderForm) { clearPayment(); return; }
        if (initialized.has(orderForm)) return;
        const orderButton = document.getElementById('placeOrderButton');
        const orderAddressId = document.getElementById('orderAddressId');
        const addressForm = document.getElementById('addressForm');
        const addressDialog = document.getElementById('addressDialog');
        const editor = document.getElementById('addressEditor');
        const editorForm = document.getElementById('editorForm');
        const voucherForm = document.getElementById('voucherForm');
        const notice = document.getElementById('checkoutNavigationNotice');
        const methods = document.querySelector('.methods');
        const deadline = document.getElementById('deadline');
        if (!orderButton || !orderAddressId || !addressForm || !addressDialog || !editor ||
                !editorForm || !voucherForm || !notice || !methods || !deadline) return;
        initialized.add(orderForm);
        const lifecycle = new AbortController();
        const signal = lifecycle.signal;
        let editingOption = null;
        let addressBusy = false;
        let formBusy = false;
        let stale = false;
        const originallyDisabled = orderButton.disabled;
        const connected = () => orderForm.isConnected && !signal.aborted;

        function showNotice(message) {
            notice.textContent = message;
            notice.hidden = false;
        }
        function updateControls() {
            orderButton.disabled = originallyDisabled || addressBusy || formBusy || stale;
        }
        function rememberPayment() {
            try { sessionStorage.setItem(paymentKey, orderForm.elements.paymentMethod.value); }
            catch (_) { /* Browser storage may be disabled. */ }
        }
        function updatePaymentMethod() {
            const online = orderForm.elements.paymentMethod.value === 'VNPAY';
            deadline.hidden = !online;
            if (!orderButton.dataset.submitting) {
                orderButton.querySelector('span').textContent = online ? 'Đặt hàng và thanh toán' : 'Đặt hàng';
            }
        }
        try {
            const vnpay = methods.querySelector('input[value="VNPAY"]');
            if (vnpay && !vnpay.disabled && sessionStorage.getItem(paymentKey) === 'VNPAY') vnpay.checked = true;
        } catch (_) {}
        clearPayment();
        methods.onchange = updatePaymentMethod;
        updatePaymentMethod();
        updateControls();

        document.querySelectorAll('[data-open]').forEach(button => {
            button.onclick = () => {
                if (addressBusy || formBusy || stale) return;
                document.getElementById(button.dataset.open)?.showModal();
            };
        });
        document.querySelectorAll('[data-close]').forEach(button => {
            button.onclick = () => { if (!addressBusy && !formBusy) button.closest('dialog')?.close(); };
        });
        document.querySelectorAll('.thumbnail img').forEach(image => {
            image.onerror = () => image.remove();
            if (image.complete && !image.naturalWidth) image.remove();
        });

        // Do not allow a second write while a server response is outstanding.
        // Do not abort a write when leaving: it may already have committed.
        document.addEventListener('click', event => {
            if (!addressBusy && !formBusy) return;
            const link = event.target instanceof Element ? event.target.closest('a[href]') : null;
            if (!link || event.ctrlKey || event.metaKey || event.shiftKey || event.altKey || link.hasAttribute('target')) return;
            event.preventDefault();
            showNotice('Đang xử lý yêu cầu. Vui lòng chờ phản hồi.');
        }, {capture: true, signal});
        document.addEventListener('turbo:before-visit', event => {
            // The Turbo POST itself may need to follow its server redirect.
            if (!addressBusy) return;
            event.preventDefault();
        }, {signal});
        document.addEventListener('turbo:before-render', () => {
            document.querySelectorAll('dialog[open]').forEach(dialog => dialog.close());
            lifecycle.abort();
        }, {once: true, signal});

        function beginRedirectForm(event) {
            if (addressBusy || formBusy || stale) { event.preventDefault(); return false; }
            rememberPayment();
            formBusy = true;
            updateControls();
            // Do not disable the voucher submitter: its name/value identifies apply/remove.
            return true;
        }
        voucherForm.onsubmit = beginRedirectForm;
        for (const form of [voucherForm, editorForm]) {
            form.addEventListener('turbo:submit-end', event => {
                if (!connected() || event.detail.success) return;
                formBusy = false;
                stale = true;
                clearPayment();
                form.closest('dialog')?.close();
                showNotice('Chưa xác nhận được kết quả. Hãy tải lại trang để kiểm tra trước khi đặt hàng hoặc thử lại.');
                updateControls();
            }, {signal});
        }

        // Place Order and payment remain native POST. Existing checkoutToken is unchanged.
        orderForm.onsubmit = event => {
            if (orderButton.disabled || addressBusy || formBusy || stale) { event.preventDefault(); return; }
            clearPayment();
            formBusy = true;
            orderButton.disabled = true;
            orderButton.dataset.submitting = 'true';
            orderButton.querySelector('span').textContent = 'Đang đặt hàng…';
        };

        /** Address select/edit/delete keep the existing JSON endpoint and token. */
        async function postAddressAction(dialog, action, addressId, fields = {}) {
            if (addressBusy || formBusy || stale || dialog.inert) return;
            const error = dialog.querySelector('[role="alert"]');
            error.hidden = true;
            addressBusy = true;
            updateControls();
            dialog.inert = true;
            dialog.oncancel = event => event.preventDefault();
            try {
                const response = await fetch(addressForm.getAttribute('action'), {
                    method: 'POST', credentials: 'same-origin',
                    headers: { Accept: 'application/json' },
                    body: new URLSearchParams({
                        action, addressId, ...fields,
                        addressActionToken: addressForm.elements.addressActionToken.value
                    })
                });
                if (!connected()) return;
                if (response.redirected || !(response.headers.get('content-type') || '').includes('application/json')) {
                    throw new Error('Unexpected response');
                }
                const result = await response.json();
                if (!connected()) return;
                if (!response.ok || !result.success) {
                    error.textContent = result.message || 'Không thể cập nhật địa chỉ.';
                    error.hidden = false;
                    if (response.status === 401 || response.status === 403 || response.status >= 500) stale = true;
                    return;
                }
                return result;
            } catch (_) {
                if (connected()) {
                    stale = true;
                    error.textContent = 'Chưa nhận được phản hồi. Vui lòng tải lại trang để kiểm tra địa chỉ.';
                    error.hidden = false;
                }
            } finally {
                addressBusy = false;
                dialog.inert = false;
                dialog.oncancel = null;
                if (connected()) updateControls();
            }
        }
        function displayAddress(container, address) {
            if (!container || !address) return;
            container.querySelector('strong').textContent = address.recipientName;
            container.querySelector('.phone').textContent = address.phoneNumber;
            container.querySelector('.address').textContent = address.addressLine;
        }
        function findRadio(id) {
            return Array.from(addressForm.querySelectorAll('input[type="radio"]')).find(radio => radio.value === String(id));
        }
        document.getElementById('changeAddress')?.addEventListener('click', () => {
            if (addressBusy || formBusy || stale) return;
            const radio = findRadio(orderAddressId.value);
            if (radio) radio.checked = true;
            addressDialog.querySelector('[role="alert"]').hidden = true;
            addressDialog.showModal();
        }, {signal});
        addressForm.onsubmit = async event => {
            event.preventDefault();
            const selected = addressForm.querySelector('input[type="radio"]:checked');
            if (!selected) return;
            const result = await postAddressAction(addressDialog, 'selectAddress', selected.value);
            if (!result || !connected()) return;
            orderAddressId.value = result.selectedAddress.addressId;
            const recipient = document.getElementById('recipient');
            displayAddress(recipient, result.selectedAddress);
            if (recipient) recipient.querySelector('.tag').hidden = false;
            addressForm.querySelectorAll('.address-option').forEach(option => {
                const current = option.contains(selected);
                option.querySelector('.tag').hidden = !current;
                option.querySelector('[data-delete]').hidden = current;
            });
            addressDialog.close();
        };
        function openAddressEditor(option) {
            if (addressBusy || formBusy || stale) return;
            editingOption = option;
            editorForm.reset();
            editor.querySelector('[role="alert"]').hidden = true;
            document.getElementById('editTitle').textContent = option ? 'Sửa địa chỉ' : 'Thêm địa chỉ';
            if (option) {
                editorForm.elements.recipientName.value = option.querySelector('strong').textContent;
                editorForm.elements.phoneNumber.value = option.querySelector('.phone').textContent;
                editorForm.elements.addressLine.value = option.querySelector('.address').textContent;
            }
            editor.showModal();
        }
        document.getElementById('addAddress')?.addEventListener('click', () => openAddressEditor(null), {signal});
        document.getElementById('newAddress').onclick = () => openAddressEditor(null);
        editorForm.onsubmit = async event => {
            if (addressBusy || formBusy || stale) { event.preventDefault(); return; }
            const fields = editorForm.elements;
            const values = {
                recipientName: fields.recipientName.value.trim(),
                phoneNumber: fields.phoneNumber.value.trim(),
                addressLine: fields.addressLine.value.trim()
            };
            for (const name in values) fields[name].value = values[name];
            if (!editorForm.reportValidity()) { event.preventDefault(); return; }
            if (!editingOption) {
                beginRedirectForm(event);
                // Native POST fallback when Turbo is unavailable.
                return;
            }
            event.preventDefault();
            const option = editingOption;
            const id = option.querySelector('input').value;
            const result = await postAddressAction(editor, 'editAddress', id, values);
            if (!result || !connected()) return;
            displayAddress(option, result.address);
            if (orderAddressId.value === id) displayAddress(document.getElementById('recipient'), result.address);
            editor.close();
        };
        addressForm.querySelectorAll('.address-option').forEach(option => {
            option.querySelector('[data-edit]').onclick = () => openAddressEditor(option);
            option.querySelector('[data-delete]').onclick = async () => {
                const radio = option.querySelector('input');
                if (addressBusy || formBusy || stale || radio.value === orderAddressId.value ||
                        !confirm('Bạn có chắc muốn xóa địa chỉ này?')) return;
                const result = await postAddressAction(addressDialog, 'deleteAddress', radio.value);
                if (!result || !connected()) return;
                option.remove();
                const current = findRadio(orderAddressId.value);
                if (radio.checked && current) current.checked = true;
            };
        });
    }
    document.addEventListener('turbo:load', initCheckout);
    if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', initCheckout, {once: true});
    else initCheckout();
    // Native history restoration may contain an expired one-time checkout token.
    window.addEventListener('pageshow', event => {
        if (event.persisted && document.getElementById('orderForm')) location.reload();
    });
})();
=======
    document.querySelectorAll('[data-open]').forEach(button => {
        button.onclick = () => document.getElementById(button.dataset.open).showModal();
    });
    document.querySelectorAll('[data-close]').forEach(button => {
        button.onclick = () => button.closest('dialog').close();
    });
    document.querySelectorAll('.thumbnail img').forEach(image => {
        image.onerror = () => image.remove();
        if (image.complete && !image.naturalWidth) image.remove();
    });

    // BR-09 / BR-51: Payment Method
    function updatePaymentMethod() {
        const online = orderForm.elements.paymentMethod.value === 'VNPAY';
        document.getElementById('deadline').hidden = !online;
        orderButton.querySelector('span').textContent = online ? 'Đặt hàng và thanh toán' : 'Đặt hàng';
    }
    document.querySelector('.methods').onchange = updatePaymentMethod;

    // Keep the selection across a voucher or add-address redirect in this tab.
    function rememberPayment() {
        try {
            sessionStorage.setItem('checkoutPayment', orderForm.elements.paymentMethod.value);
        } catch {
            // Checkout still works when browser storage is disabled.
        }
    }
    document.getElementById('voucherForm').onsubmit = rememberPayment;
    function restoreMethod() {
        const vnpay = document.querySelector('input[value="VNPAY"]');
        let method = saved?.paymentMethod;
        saved = null;
        try {
            method ??= sessionStorage.getItem('checkoutPayment');
            sessionStorage.removeItem('checkoutPayment');
        } catch {
            // Use the current form selection.
        }
        if (!vnpay.disabled && method === 'VNPAY') vnpay.checked = true;
        if (orderButton.dataset.submitting) {
            delete orderButton.dataset.submitting;
            orderButton.disabled = false;
        }
        updatePaymentMethod();
    }
    restoreMethod();
    window.addEventListener('pageshow', restoreMethod, { signal });

    // UC-8.1: Place Order via CheckoutServlet. Only VNPay needs top-level navigation.
    orderForm.onsubmit = event => {
        if (orderButton.disabled) {
            event.preventDefault();
            return;
        }
        orderButton.disabled = true;
        orderButton.dataset.submitting = 'true';
        orderButton.querySelector('span').textContent = 'Đang đặt hàng…';
    };

    /** Send one address action at a time and display server errors inside the active dialog. */
    async function postAddressAction(dialog, action, addressId, fields = {}) {
        if (dialog.inert) return;
        const error = dialog.querySelector('[role="alert"]');
        error.hidden = true;
        dialog.inert = true;
        dialog.oncancel = event => event.preventDefault();
        try {
            const response = await fetch(addressForm.getAttribute('action'), {
                method: 'POST',
                headers: { Accept: 'application/json' },
                body: new URLSearchParams({
                    action, addressId, ...fields,
                    addressActionToken: addressForm.elements.addressActionToken.value
                })
            });
            const result = await response.json();
            if (signal.aborted) return;
            if (!response.ok || !result.success) {
                error.textContent = result.message || 'Không thể cập nhật địa chỉ.';
                error.hidden = false;
                return;
            }
            return result;
        } catch {
            error.textContent = 'Chưa nhận được phản hồi. Vui lòng tải lại trang để kiểm tra địa chỉ.';
            error.hidden = false;
        } finally {
            dialog.inert = false;
            dialog.oncancel = null;
        }
    }

    function displayAddress(container, address) {
        container.querySelector('strong').textContent = address.recipientName;
        container.querySelector('.phone').textContent = address.phoneNumber;
        container.querySelector('.address').textContent = address.addressLine;
    }

    // Select Address
    document.getElementById('changeAddress')?.addEventListener('click', () => {
        addressForm.querySelector('input[type=radio][value="' + orderAddressId.value + '"]').checked = true;
        addressDialog.querySelector('[role="alert"]').hidden = true;
        addressDialog.showModal();
    });

    /** Update the order only after the server has confirmed the selected delivery address. */
    addressForm.onsubmit = async event => {
        event.preventDefault();
        const selected = addressForm.querySelector('input:checked');
        const result = await postAddressAction(addressDialog, 'selectAddress', selected.value);
        if (!result) return;

        orderAddressId.value = result.selectedAddress.addressId;
        const recipient = document.getElementById('recipient');
        displayAddress(recipient, result.selectedAddress);
        recipient.querySelector('.tag').hidden = false;
        addressForm.querySelectorAll('.address-option').forEach(option => {
            const current = option.contains(selected);
            option.querySelector('.tag').hidden = !current;
            option.querySelector('[data-delete]').hidden = current;
        });
        addressDialog.close();
    };

    // Add Address / Edit Address
    function openAddressEditor(option) {
        editingOption = option;
        editorForm.reset();
        editor.querySelector('[role="alert"]').hidden = true;
        document.getElementById('editTitle').textContent = option ? 'Sửa địa chỉ' : 'Thêm địa chỉ';
        if (option) {
            editorForm.elements.recipientName.value = option.querySelector('strong').textContent;
            editorForm.elements.phoneNumber.value = option.querySelector('.phone').textContent;
            editorForm.elements.addressLine.value = option.querySelector('.address').textContent;
        }
        editor.showModal();
    }
    document.getElementById('addAddress')?.addEventListener('click', () => openAddressEditor(null));
    document.getElementById('newAddress').onclick = () => openAddressEditor(null);

    /** Add follows the servlet redirect. Edit updates the matching row locally. */
    editorForm.onsubmit = async event => {
        const fields = editorForm.elements;
        const values = {
            recipientName: fields.recipientName.value.trim(),
            phoneNumber: fields.phoneNumber.value.trim(),
            addressLine: fields.addressLine.value.trim()
        };
        for (const name in values) fields[name].value = values[name];
        if (!editorForm.reportValidity()) {
            event.preventDefault();
            return;
        }
        if (!editingOption) {
            rememberPayment();
            editorForm.querySelector('button').disabled = true;
            return;
        }
        event.preventDefault();
        const id = editingOption.querySelector('input').value;
        const result = await postAddressAction(editor, 'editAddress', id, values);
        if (!result) return;
        displayAddress(editingOption, result.address);
        if (orderAddressId.value === id) {
            displayAddress(document.getElementById('recipient'), result.address);
        }
        editor.close();
    };

    // Delete Address: the current delivery address cannot be removed.
    addressForm.querySelectorAll('.address-option').forEach(option => {
        option.querySelector('[data-edit]').onclick = () => openAddressEditor(option);
        option.querySelector('[data-delete]').onclick = async () => {
            const radio = option.querySelector('input');
            if (radio.value === orderAddressId.value || !confirm('Bạn có chắc muốn xóa địa chỉ này?')) return;
            const result = await postAddressAction(addressDialog, 'deleteAddress', radio.value);
            if (!result) return;
            option.remove();
            if (radio.checked) addressForm.querySelector('input[type=radio][value="' + orderAddressId.value + '"]').checked = true;
        };
    });
    return () => ({ paymentMethod: orderForm.elements.paymentMethod.value });
}
>>>>>>> 510a8900166de6fc29aab0c66e48b19553f37f6b
