export function cart(saved) {
    const page = document.querySelector(".cart-page");
    const selectAll = document.getElementById("selectAll");
    const selectedTotal = document.getElementById("selectedTotal");
    const selectedCount = document.getElementById("selectedCount");
    const cartTotal = document.getElementById("cartTotal");
    const checkout = document.getElementById("checkoutButton");
    const notice = document.getElementById("cartAjaxMessage");
    if (!selectAll || !checkout || !page) return;

    const forms = Array.from(page.querySelectorAll(".quantity-form"));
    const rows = Array.from(page.querySelectorAll("tr[data-cart-id]"));
    const formatter = new Intl.NumberFormat("vi-VN", {maximumFractionDigits: 2});
    const money = value => formatter.format(Number(value)) + " ₫";
    let busy = false;
    let stale = false;

    function showMessage(message, type) {
        notice.className = "alert alert-" + type;
        notice.textContent = message;
    }
    function clearMessage() {
        notice.className = "alert d-none";
        notice.textContent = "";
    }
    function availableChecks() {
        return Array.from(page.querySelectorAll(".cart-check:not(:disabled)"));
    }
    function updateSummary() {
        const checks = availableChecks();
        const chosen = checks.filter(c => c.checked);
        selectedCount.textContent = String(chosen.length);
        selectedTotal.textContent = money(chosen.reduce((sum, c) =>
            sum + Number(c.dataset.subtotal), 0));
        selectAll.disabled = checks.length === 0;
        selectAll.checked = checks.length > 0 && chosen.length === checks.length;
        selectAll.indeterminate = chosen.length > 0 && chosen.length < checks.length;
        checkout.disabled = busy || stale || chosen.length === 0;
    }
    function updateControls() {
        forms.forEach(form => {
            const input = form.elements.namedItem("quantity");
            const locked = busy || stale || form.dataset.editable !== "true";
            input.disabled = locked;
            form.querySelector(".qty-minus").disabled = locked || Number(input.value) <= 1;
            form.querySelector(".qty-plus").disabled = locked || Number(input.value) >= Number(input.max);
        });
        updateSummary();
    }
    function applySnapshot(data) {
        if (!Array.isArray(data.items) || !Number.isFinite(Number(data.total))) {
            throw new Error("Invalid cart snapshot");
        }
        const byId = new Map(data.items.map(item => [String(item.id), item]));
        // Nếu giỏ thay đổi ở tab khác thì không tiếp tục với giao diện cũ.
        if (byId.size !== rows.length || rows.some(row => !byId.has(row.dataset.cartId))) {
            throw new Error("Cart changed in another tab");
        }
        rows.forEach(row => {
            const item = byId.get(row.dataset.cartId);
            const form = row.querySelector(".quantity-form");
            const input = form.elements.namedItem("quantity");
            input.value = item.quantity;
            input.dataset.saved = String(item.quantity);
            input.max = item.available;
            form.dataset.editable = String(item.active && item.available > 0);
            const checkbox = row.querySelector(".cart-check");
            checkbox.dataset.subtotal = String(item.subtotal);
            checkbox.disabled = !item.purchasable;
            if (!item.purchasable) checkbox.checked = false;
            row.querySelector(".cart-unit-price").textContent = money(item.price);
            row.querySelector(".cart-subtotal").textContent = money(item.subtotal);
            const stock = row.querySelector(".cart-stock-label");
            stock.className = "cart-stock-label " + (item.purchasable ? "text-success" : "text-danger");
            stock.textContent = !item.active ? "Ngừng kinh doanh" : item.available <= 0 ? "Hết hàng"
                : item.quantity > item.available ? "Không đủ tồn kho. Còn " + item.available
                : "Còn " + item.available + " sản phẩm";
        });
        cartTotal.textContent = money(data.total);
    }
    async function saveQuantity(form, value) {
        const input = form.elements.namedItem("quantity");
        const previous = Number(input.dataset.saved);
        if (busy || stale) return;
        if (!Number.isInteger(value) || value < 1 || value > Number(input.max)) {
            input.value = previous;
            showMessage("Số lượng phải từ 1 đến " + input.max + ".", "warning");
            updateControls();
            return;
        }
        if (value === previous) return;
        // Lấy dữ liệu form trước khi khóa input (disabled không được submit).
        const body = new URLSearchParams(new FormData(form));
        body.set("quantity", String(value));
        busy = true;
        clearMessage();
        input.value = value;
        updateControls();
        try {
            const response = await fetch(form.getAttribute("action"), {
                method: "POST", credentials: "same-origin",
                headers: {"X-Requested-With": "XMLHttpRequest", "Accept": "application/json"},
                body: body
            });
            if (response.redirected || response.status === 401 || response.status === 403) {
                throw new Error("Session expired");
            }
            if (!response.ok && response.status !== 409) throw new Error("Update failed");
            const data = await response.json();
            applySnapshot(data);
            if (!data.success) {
                showMessage("Không thể cập nhật số lượng. Vui lòng kiểm tra tồn kho.", "warning");
            }
        } catch (error) {
            // Request có thể đã ghi DB nhưng response bị mất: không giả định đã rollback.
            input.value = previous;
            stale = true;
            showMessage("Không xác nhận được dữ liệu giỏ hàng. Vui lòng tải lại trang (hoặc đăng nhập lại) trước khi thanh toán.", "danger");
        } finally {
            busy = false;
            updateControls();
        }
    }
    forms.forEach(form => {
        const input = form.elements.namedItem("quantity");
        form.addEventListener("submit", event => {
            event.preventDefault();
            saveQuantity(form, Number(input.value));
        });
        input.addEventListener("change", () => saveQuantity(form, Number(input.value)));
        input.addEventListener("keydown", event => {
            if (event.key === "Enter") {
                event.preventDefault();
                saveQuantity(form, Number(input.value));
            }
        });
        form.querySelector(".qty-minus").addEventListener("click", () =>
            saveQuantity(form, Number(input.dataset.saved) - 1));
        form.querySelector(".qty-plus").addEventListener("click", () =>
            saveQuantity(form, Number(input.dataset.saved) + 1));
    });
    // Không cho thao tác xóa hoặc checkout trong khi request cập nhật đang chạy.
    page.addEventListener("submit", event => {
        if (event.target.classList.contains("quantity-form")) return;
        if (busy || stale) {
            event.preventDefault();
            showMessage(stale ? "Vui lòng tải lại trang trước khi tiếp tục." : "Đang cập nhật số lượng, vui lòng thử lại sau khi lưu xong.", "warning");
        } else if (event.target.id === "selectCartForm" && !availableChecks().some(c => c.checked)) {
            event.preventDefault();
        }
    }, true);
    selectAll.addEventListener("change", () => {
        availableChecks().forEach(c => c.checked = selectAll.checked);
        updateSummary();
    });
    page.querySelectorAll(".cart-check").forEach(c => c.addEventListener("change", updateSummary));
    if (saved) {
        for (const checkbox of availableChecks()) checkbox.checked = saved.includes(checkbox.value);
    }
    updateControls();
    return () => availableChecks().filter(c => c.checked).map(c => c.value);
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
    const search = byId('orderSearch'), status = byId('orderStatus');
    const scope = search.closest('.management-filters');
    const rows = Array.from(document.querySelectorAll('#orderList tbody tr'));
    const normalize = window.OECSManagementFilters.normalize;
    const pageSize = 10;
    let page = saved?.page || 0;
    if (saved) {
        search.value = saved.draftTerm ?? saved.term;
        status.value = saved.draftStatus ?? saved.status;
    }
    let appliedTerm = saved?.term ?? search.value;
    let appliedStatus = saved?.status ?? status.value;
    function filterOrders() {
        const term = normalize(appliedTerm.trim()).replace(/^#/, '');
        let count = 0;
        const start = page * pageSize;
        for (const row of rows) {
            const data = row.dataset;
            const matches = (data.id.includes(term) || normalize(data.recipient).includes(term))
                && (!appliedStatus || (appliedStatus === 'cancel-request'
                    ? data.cancel === 'true' : appliedStatus === data.status));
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
    scope.addEventListener('management:filter', () => {
        appliedTerm = search.value;
        appliedStatus = status.value;
        page = 0;
        filterOrders();
    });
    byId('resetFilters').onclick = () => {
        search.value = status.value = '';
        appliedTerm = appliedStatus = '';
        page = 0;
        filterOrders();
        search.focus();
    };
    byId('prevPage').onclick = () => { page--; filterOrders(); };
    byId('nextPage').onclick = () => { page++; filterOrders(); };
    filterOrders();
    return () => ({ page, term: appliedTerm, draftTerm: search.value, status: appliedStatus, draftStatus: status.value });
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
            for (const group of form.querySelectorAll('.so-skus')) {
                const count = group.querySelector('[data-available-skus]');
                if (!count) continue;
                const chosen = new Set(Array.from(group.querySelectorAll('[name="physicalSku"]'),
                    field => field.value).filter(Boolean));
                count.textContent = String(Math.max(0, Number(count.dataset.availableSkus) - chosen.size));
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

        if (!OECSDialog.confirmSubmit(event, message, {title: 'Xác nhận hoàn tiền'})) return;

        form.dataset.submitting = 'true';
        submitButton.disabled = true;
        submitButton.textContent = 'Đang lưu...';
    });

    updateForm();
}
