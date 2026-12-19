export function checkout(signal, saved) {
    const orderForm = document.getElementById('orderForm');
    const orderButton = document.getElementById('placeOrderButton');
    const orderAddressId = document.getElementById('orderAddressId');
    const addressForm = document.getElementById('addressForm');
    const addressDialog = document.getElementById('addressDialog');
    const editor = document.getElementById('addressEditor');
    const editorForm = document.getElementById('editorForm');
    let editingOption = null;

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

    // BR-11 / BR-17: Payment Method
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
        const warning = document.getElementById('addressWarning');
        if (warning) warning.hidden = true;
        orderButton.disabled = orderButton.dataset.enabled !== 'true';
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
            const line = option.querySelector('.address').textContent.trim();
            const citySuffix = /,\s*(?:(?:TP\.?|Thành phố)\s*)?Cần Thơ(?:\s*,\s*Việt Nam)?\s*$/iu;
            if (citySuffix.test(line)) {
                editorForm.elements.deliveryCity.value = 'Cần Thơ';
                editorForm.elements.addressLine.value = line.replace(citySuffix, '');
            } else {
                editorForm.elements.deliveryCity.value = '';
                editorForm.elements.addressLine.value = line;
            }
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
            addressLine: fields.addressLine.value.trim(),
            deliveryCity: fields.deliveryCity.value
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
            if (radio.value === orderAddressId.value || !await OECSDialog.confirm('Bạn có chắc muốn xóa địa chỉ này?', {title: 'Xóa địa chỉ'})) return;
            const result = await postAddressAction(addressDialog, 'deleteAddress', radio.value);
            if (!result) return;
            option.remove();
            if (radio.checked) addressForm.querySelector('input[type=radio][value="' + orderAddressId.value + '"]').checked = true;
        };
    });
    return () => ({ paymentMethod: orderForm.elements.paymentMethod.value });
}
