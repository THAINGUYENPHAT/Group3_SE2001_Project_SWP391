export function cart(saved) {
    const selectAll =
            document.getElementById("selectAll");

    const selectedTotal =
            document.getElementById("selectedTotal");

    const selectedCount =
            document.getElementById("selectedCount");

    const checkboxes = Array.from(
            document.querySelectorAll(
                    ".cart-check:not(:disabled)"
                    )
            );

    if (!selectAll
            || !selectedTotal
            || !selectedCount) {

        return;
    }

    const formatter = new Intl.NumberFormat(
            "vi-VN",
            {
                maximumFractionDigits: 2
            }
    );

    function updateSummary() {

        let total = 0;

        let count = 0;

        checkboxes.forEach(function (checkbox) {

            if (checkbox.checked) {

                total += Number(
                        checkbox.dataset.subtotal
                        ) || 0;

                count++;
            }
        });

        selectedCount.textContent =
                String(count);

        selectedTotal.textContent =
                formatter.format(total) + " ₫";

        selectAll.disabled =
                checkboxes.length === 0;

        selectAll.checked =
                checkboxes.length > 0
                && count === checkboxes.length;

        selectAll.indeterminate =
                count > 0
                && count < checkboxes.length;
    }

    selectAll.addEventListener(
            "change",
            function () {

                checkboxes.forEach(function (checkbox) {

                    checkbox.checked =
                            selectAll.checked;
                });

                updateSummary();
            }
    );

    checkboxes.forEach(function (checkbox) {

        checkbox.addEventListener(
                "change",
                updateSummary
                );
    });

    if (saved) {
        for (const checkbox of checkboxes) checkbox.checked = saved.includes(checkbox.value);
    }
    updateSummary();
    return () => checkboxes.filter(item => item.checked).map(item => item.value);
}

export function customerDetail() {
    const cancelDialog =
            document.getElementById('cancelModal');

    const cancelButton =
            document.getElementById('cancel-order');

    if (!cancelButton) return;

    cancelButton.onclick = () => cancelDialog.showModal();

    document.getElementById('keepOrder').onclick =
            () => cancelDialog.close();

    cancelDialog.onclose = () => cancelButton.focus();

    cancelDialog.querySelector('form').onsubmit = event => {

        event.currentTarget
                .querySelector('[type="submit"]')
                .disabled = true;
    };

    if (location.hash === '#cancel-order') {
        cancelDialog.showModal();
    }
}

export function staffOrders(saved) {
    const byId = id => document.getElementById(id);
    const search = byId('orderSearch'), status = byId('orderStatus'), review = byId('orderReview');
    const rows = Array.from(document.querySelectorAll('#orderList tbody tr'));
    const pageSize = 10;
    let page = saved?.page || 0;
    if (saved) {
        search.value = saved.term;
        status.value = saved.status;
        review.value = saved.review;
    }

    function filterOrders() {
        const term = search.value.trim().toLocaleLowerCase('vi').replace(/^#/, '');
        let count = 0;
        const start = page * pageSize;
        for (const row of rows) {
            const data = row.dataset;
            const matches = (data.id.includes(term) || data.recipient.toLocaleLowerCase('vi').includes(term))
                && (!status.value || status.value === data.status)
                && (!review.value || data[review.value] === 'true');
            row.hidden = !matches || count < start || count >= start + pageSize;
            if (matches) count++;
        }
        if (page > 0 && count <= start) {
            page = Math.max(0, Math.ceil(count / pageSize) - 1);
            return filterOrders();
        }
        byId('orderCount').textContent = count ? (start + 1) + '–' + Math.min(start + pageSize, count) + ' / ' + count + ' đơn' : '0 đơn';
        byId('noOrders').hidden = count > 0;
        byId('prevPage').disabled = page === 0;
        byId('nextPage').disabled = start + pageSize >= count;
    }

    for (const field of [search, status, review]) {
        field.addEventListener('input', () => { page = 0; filterOrders(); });
    }
    byId('resetFilters').onclick = () => {
        search.value = status.value = review.value = '';
        page = 0;
        filterOrders();
        search.focus();
    };
    byId('prevPage').onclick = () => { page--; filterOrders(); };
    byId('nextPage').onclick = () => { page++; filterOrders(); };
    filterOrders();
    return () => ({ page, term: search.value, status: status.value, review: review.value });
}

export function staffDetail() {
    const form = document.getElementById('orderAdvanceForm');
    const progress = document.getElementById('skuSelectionStatus');
    if (progress) {
        const selects = Array.from(form.querySelectorAll('[name="physicalSku"]'));
        function updateSkuChoices() {
            const selected = new Set(selects.map(field => field.value).filter(Boolean));
            for (const field of selects) {
                for (const option of field.options) {
                    option.disabled = option.value !== field.value && selected.has(option.value);
                }
            }
            const blocked = progress.dataset.blocked === 'true' || !selects.length;
            document.getElementById('orderAdvanceSubmit').disabled = blocked || selected.size !== selects.length;
            progress.textContent = blocked ? 'Chưa đủ điều kiện gán SKU cho đơn này.'
                : 'Đã chọn ' + selected.size + '/' + selects.length + ' mã SKU';
        }
        form.addEventListener('change', updateSkuChoices);
        updateSkuChoices();
    }

    const dialog = document.getElementById('cancelDialog');
    if (!dialog) return;
    const reason = document.getElementById('staffCancelReason');
    document.querySelectorAll('#orderDetail [data-action]').forEach(button => {
        button.onclick = () => {
            document.getElementById('cancelAction').value = button.dataset.action;
            document.getElementById('decisionTitle').textContent = button.textContent + ' · #' + dialog.querySelector('[name=orderId]').value;
            document.getElementById('confirmDecision').textContent = button.textContent;
            reason.value = '';
            reason.setCustomValidity('');
            dialog.showModal();
        };
    });
    reason.oninput = () => reason.setCustomValidity(reason.value.trim() ? '' : 'Vui lòng nhập lý do.');
    document.getElementById('closeDecision').onclick = () => dialog.close();
}

export function refundDetail() {
    const form = document.getElementById('refundStatusForm');
    if (!form) {
        return;
    }

    const hasRefundAmount = form.dataset.hasRefundAmount === 'true';
    const currentStatus = form.elements.currentStatus.value;
    const newStatus = document.getElementById('newStatus');
    const referenceCode = document.getElementById('referenceCode');
    const referenceCodeGroup = document.getElementById('referenceCodeGroup');
    const referenceRequired = document.getElementById('referenceRequired');
    const note = document.getElementById('refundNote');
    const noteLabel = document.getElementById('noteLabel');
    const submitButton = form.querySelector('button[type="submit"]');

    function validateFields() {
        referenceCode.setCustomValidity(referenceCode.required && !referenceCode.value.trim()
                ? 'Vui lòng nhập mã giao dịch hoàn tiền.' : '');
        note.setCustomValidity(note.required && !note.value.trim()
                ? 'Vui lòng nhập lý do hoàn tiền thất bại.' : '');
    }

    function updateForm() {
        const success = newStatus.value === 'SUCCESS';
        const failed = newStatus.value === 'FAILED';

        referenceCodeGroup.hidden = !success;
        referenceCode.disabled = !success;
        referenceCode.required = success && hasRefundAmount;
        referenceRequired.hidden = !referenceCode.required;

        note.required = failed;
        noteLabel.textContent = failed ? 'Lý do hoàn tiền thất bại *' : 'Ghi chú (không bắt buộc)';
        note.placeholder = failed ? 'Nhập lý do hoàn tiền thất bại' : 'Nhập ghi chú nếu cần';
        validateFields();
    }

    newStatus.addEventListener('change', updateForm);
    referenceCode.addEventListener('input', validateFields);
    note.addEventListener('input', validateFields);

    form.addEventListener('submit', function (event) {
        if (form.dataset.submitting === 'true') {
            event.preventDefault();
            return;
        }

        referenceCode.value = referenceCode.value.trim();
        note.value = note.value.trim();
        validateFields();
        if (!form.reportValidity()) {
            event.preventDefault();
            return;
        }

        const success = newStatus.value === 'SUCCESS';
        let message = success
                ? 'Xác nhận giao dịch hoàn tiền đã thành công? Trạng thái này không thể thay đổi.'
                : 'Xác nhận đã kiểm tra và giao dịch hoàn tiền thực sự thất bại?';

        if (success && currentStatus === 'FAILED') {
            message = 'Xác nhận giao dịch trước đã thất bại và lần hoàn tiền lại đã thành công? Trạng thái này không thể thay đổi.';
        }

        if (!window.confirm(message)) {
            event.preventDefault();
            return;
        }

        form.dataset.submitting = 'true';
        submitButton.disabled = true;
        submitButton.textContent = 'Đang lưu...';
    });

    updateForm();
}
