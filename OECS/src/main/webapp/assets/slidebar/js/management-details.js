// S06.3: native + Fetch detail initializers. Business rules and POST remain on the server.
(() => {
    'use strict';
    const auto = document.currentScript?.dataset.oecsDetail;
    let cleanups = [];
    function dispose() {
        const callbacks = cleanups;
        cleanups = [];
        callbacks.forEach(fn => fn());
    }
    function orderDetail() {

(() => {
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
            document.getElementById('decisionTitle').textContent = button.textContent + ' · #' + document.getElementById('orderDetail').dataset.orderId;
            document.getElementById('confirmDecision').textContent = button.textContent;
            reason.value = '';
            reason.setCustomValidity('');
            dialog.showModal();
        };
    });
    reason.oninput = () => reason.setCustomValidity(reason.value.trim() ? '' : 'Vui lòng nhập lý do.');
    document.getElementById('closeDecision').onclick = () => dialog.close();
})();

    }
    function refundDetail() {

    (function () {
        const form = document.getElementById('refundStatusForm');

        if (form) {
            const currentStatus = form.elements.namedItem('currentStatus').value;
            const hasRefundAmount = form.dataset.hasRefundAmount === 'true';

            const newStatus = document.getElementById('newStatus');
            const referenceCode = document.getElementById('referenceCode');
            const referenceCodeGroup = document.getElementById('referenceCodeGroup');
            const referenceRequired = document.getElementById('referenceRequired');

            const note = document.getElementById('refundNote');
            const noteRequired = document.getElementById('noteRequired');

            const confirmed = document.getElementById('refundConfirmed');
            const confirmationGroup = document.getElementById('refundConfirmationGroup');
            const confirmationLabel = document.getElementById('refundConfirmationLabel');

            const warning = document.getElementById('refundStatusWarning');

            function updateForm() {
                const success = newStatus.value === 'SUCCESS';
                const failed = newStatus.value === 'FAILED';
                const retry = currentStatus === 'FAILED'
                        && newStatus.value === 'PROCESSING';

                const requireConfirmation = success || failed || retry;

                referenceCodeGroup.hidden = !(success || failed);
                referenceCode.disabled = !(success || failed);
                referenceCode.required = success && hasRefundAmount;
                referenceRequired.hidden = !referenceCode.required;

                note.required = requireConfirmation;
                noteRequired.hidden = !note.required;

                confirmationGroup.hidden = !requireConfirmation;
                confirmed.disabled = !requireConfirmation;
                confirmed.required = requireConfirmation;
                confirmed.checked = false;

                warning.hidden = false;

                if (success) {
                    confirmationLabel.textContent =
                            'Tôi xác nhận khách hàng đã nhận được khoản hoàn tiền.';

                    warning.textContent =
                            'Sau khi xác nhận thành công, trạng thái hoàn tiền không thể thay đổi.';

                } else if (failed) {
                    confirmationLabel.textContent =
                            'Tôi đã xác minh giao dịch hoàn tiền chưa thành công.';

                    warning.textContent =
                            'Chỉ xác nhận thất bại khi đã kiểm tra kết quả giao dịch thực tế.';

                } else if (retry) {
                    confirmationLabel.textContent =
                            'Tôi đã xác minh lần hoàn tiền trước chưa thành công.';

                    warning.textContent =
                            'Cần kiểm tra kỹ giao dịch trước đó để tránh hoàn tiền trùng lặp.';

                } else {
                    warning.hidden = true;
                }

                validateFields();
            }

            function validateFields() {
                referenceCode.setCustomValidity('');
                note.setCustomValidity('');

                if (referenceCode.required && referenceCode.value.trim() === '') {
                    referenceCode.setCustomValidity('Vui lòng nhập mã đối soát hoàn tiền.');
                }

                if (note.required && note.value.trim() === '') {
                    note.setCustomValidity('Vui lòng nhập ghi chú xử lý.');
                }
            }

            newStatus.addEventListener('change', updateForm);
            referenceCode.addEventListener('input', validateFields);
            note.addEventListener('input', validateFields);

            form.addEventListener('submit', function (event) {
                validateFields();

                if (!form.checkValidity()) {
                    event.preventDefault();
                    form.reportValidity();

                } else if (newStatus.value === 'SUCCESS'
                        && !window.confirm('Xác nhận khách hàng đã nhận tiền? Trạng thái này không thể thay đổi.')) {
                    event.preventDefault();
                }
            });

            updateForm();
        }
    })();
    }
    function returnDetail() {
        const controller = new AbortController();
        const timers = new Set();
        function later(fn, ms) {
            const timer = setTimeout(() => { timers.delete(timer); fn(); }, ms);
            timers.add(timer);
            return timer;
        }
        cleanups.push(() => {
            controller.abort();
            timers.forEach(clearTimeout);
            timers.clear();
        });


    // =========================================
    // 1. REVIEW REQUEST MODAL
    // =========================================

    let reviewAction = null;

    function validateReviewNote(action) {

        const note = document.getElementById("staffNote");
        const error = document.getElementById("noteError");
        const errorText = document.getElementById("noteErrorText");

        if (!note) {
            return false;
        }

        const value = note.value.trim();

        let message = "";

        if (action === "reject" && value === "") {

            message = "Vui lòng nhập lý do từ chối.";

        } else if (value.length > 1000) {

            message = "Ghi chú không được vượt quá 1000 ký tự.";
        }

        if (message !== "") {

            if (errorText) {
                errorText.textContent = message;
            }

            if (error) {
                error.classList.add("show");
            }

            note.focus();

            return false;
        }

        if (error) {
            error.classList.remove("show");
        }

        return true;
    }

    function showReviewModal(action) {

        if (action !== "approve" && action !== "reject") {
            return;
        }

        const form = document.getElementById("reviewForm");

        if (!form) {
            return;
        }

        if (form.dataset.submitting === "true") {
            return;
        }

        if (!validateReviewNote(action)) {
            return;
        }

        reviewAction = action;

        const modal = document.getElementById("reviewModal");

        const icon = document.getElementById("reviewModalIcon");

        const title = document.getElementById("reviewModalTitle");

        const message = document.getElementById("reviewModalMessage");

        const confirmButton =
                document.getElementById("confirmReviewButton");

        confirmButton.disabled = false;

        if (action === "approve") {

            icon.className = "review-modal-icon";

            icon.innerHTML =
                    '<i class="bi bi-check-circle-fill"></i>';

            title.textContent =
                    "Xác nhận chấp nhận yêu cầu trả hàng";

            message.textContent =
                    "Bạn có chắc chắn muốn chấp nhận "
                    + "yêu cầu trả hàng này không? "
                    + "Sau khi chấp nhận, sản phẩm sẽ được "
                    + "chuyển sang chờ khách gửi hàng. "
                    + "Hệ thống chưa thực hiện nhập kho "
                    + "hoặc hoàn tiền.";

            confirmButton.className =
                    "review-modal-btn review-modal-btn-approve";

            confirmButton.textContent = "Chấp nhận";

        } else {

            icon.className = "review-modal-icon reject";

            icon.innerHTML =
                    '<i class="bi bi-exclamation-triangle-fill"></i>';

            title.textContent =
                    "Xác nhận từ chối yêu cầu trả hàng";

            message.textContent =
                    "Bạn có chắc chắn muốn từ chối "
                    + "yêu cầu này không? "
                    + "Vui lòng kiểm tra lý do từ chối.";

            confirmButton.className =
                    "review-modal-btn review-modal-btn-reject";

            confirmButton.textContent = "Từ chối";
        }

        modal.classList.add("show");

        confirmButton.focus();
    }

    function closeReviewModal() {

        const modal = document.getElementById("reviewModal");

        const form = document.getElementById("reviewForm");

        if (!modal) {
            return;
        }

        if (form && form.dataset.submitting === "true") {
            return;
        }

        modal.classList.remove("show");

        reviewAction = null;
    }

    function confirmReview() {

        if (reviewAction !== "approve"
                && reviewAction !== "reject") {

            return;
        }

        const form = document.getElementById("reviewForm");

        if (!form || form.dataset.submitting === "true") {

            return;
        }

        if (!validateReviewNote(reviewAction)) {

            closeReviewModal();

            return;
        }

        const actionInput =
                document.getElementById("reviewAction");

        const confirmButton =
                document.getElementById("confirmReviewButton");

        actionInput.value = reviewAction;

        form.dataset.submitting = "true";

        confirmButton.disabled = true;

        confirmButton.textContent = "Đang xử lý...";

        if (!window.OECSManagementSubmitConfirmed?.(form)) {
            window.OECSManagementCancelPending?.();
            form.submit(); // native fallback only BEFORE any Fetch POST starts
        }
    }

    // =========================================
    // 2. RECEIVE RETURN PRODUCT
    // =========================================

    function confirmReceiveProduct(form) {

        if (form.dataset.submitting === "true") {

            return false;
        }

        const confirmed = window.confirm(
                "Xác nhận cửa hàng đã nhận đủ số lượng "
                + "sản phẩm trả lại? "
                + "Sản phẩm sẽ chuyển sang chờ "
                + "kiểm tra chất lượng."
                );

        if (!confirmed) {

            return false;
        }

        form.dataset.submitting = "true";

        const button = form.querySelector(
                'button[type="submit"]'
                );

        if (button) {

            button.disabled = true;

            button.textContent = "Đang xử lý...";
        }

        return true;
    }

    // =========================================
    // 3. QUALITY CONTROL VALIDATION
    // =========================================

    function showQCError(form, message) {

        const error = form.querySelector(".qc-error");

        const errorText = form.querySelector(
                ".qc-error-text"
                );

        if (errorText) {

            errorText.textContent = message;
        }

        if (error) {

            error.classList.add("show");
        }
    }

    function clearQCError(form) {

        const error = form.querySelector(".qc-error");

        const errorText = form.querySelector(
                ".qc-error-text"
                );

        if (error) {

            error.classList.remove("show");
        }

        if (errorText) {

            errorText.textContent = "";
        }
    }

    function validateQCForm(event, form) {

        if (form.dataset.submitting === "true") {

            return false;
        }

        const actionInput = form.querySelector(
                ".qc-action"
                );

        const restockInput = form.querySelector(
                ".restock-checkbox"
                );

        const noteInput = form.querySelector(".qc-note");

        const submitter = event.submitter;

        const action = submitter
                ? submitter.dataset.qcAction
                : null;

        clearQCError(form);

        if (!actionInput || !restockInput) {

            showQCError(
                    form,
                    "Thông tin biểu mẫu QC không hợp lệ."
                    );

            return false;
        }

        if (action !== "qcPass" && action !== "qcFail") {

            showQCError(
                    form,
                    "Vui lòng chọn kết quả kiểm tra chất lượng."
                    );

            return false;
        }

        if (!noteInput || noteInput.value.trim().length < 1
                || noteInput.value.trim().length > 900) {
            showQCError(form, "Ghi chú QC phải từ 1 đến 900 ký tự.");
            if (noteInput) {
                noteInput.focus();
            }
            return false;
        }
        noteInput.value = noteInput.value.trim();

        // QC Fail không được nhập lại kho.

        if (action === "qcFail" && restockInput.checked) {

            showQCError(
                    form,
                    "Sản phẩm không đạt QC không được nhập kho. "
                    + "Vui lòng bỏ chọn nhập kho."
                    );

            restockInput.focus();

            return false;
        }

        let confirmMessage;

        if (action === "qcPass") {

            if (restockInput.checked) {

                confirmMessage =
                        "Xác nhận sản phẩm đạt QC "
                        + "và đủ điều kiện bán lại? "
                        + "Hệ thống sẽ nhập lại số lượng "
                        + "sản phẩm trả vào kho "
                        + "và tự động tạo hồ sơ hoàn tiền.";

            } else {

                confirmMessage =
                        "Xác nhận sản phẩm đạt QC? "
                        + "Sản phẩm sẽ không được nhập lại kho "
                        + "và hệ thống sẽ tự động tạo hồ sơ hoàn tiền.";
            }

        } else {

            confirmMessage =
                    "Xác nhận sản phẩm không đạt QC? "
                    + "Sản phẩm sẽ không được nhập kho "
                    + "và không được hoàn tiền.";
        }

        if (!window.confirm(confirmMessage)) {

            return false;
        }

        // Sử dụng hidden input để giữ action
        // khi các nút submit bị disable.

        actionInput.value = action;

        form.dataset.submitting = "true";

        form.querySelectorAll(
                'button[type="submit"]'
                ).forEach(function (button) {

            button.disabled = true;
        });

        if (submitter) {

            submitter.textContent = "Đang xử lý...";
        }

        return true;
    }

    // =========================================
    // 4. INITIALIZATION
    // =========================================

    (function () {

                const note =
                        document.getElementById("staffNote");

                const error =
                        document.getElementById("noteError");

                if (note && error) {

                    note.addEventListener(
                            "input",
                            function () {

                                if (this.value.trim() !== ""
                                        && this.value.trim().length <= 1000) {

                                    error.classList.remove("show");
                                }
                            }
                    );
                }

                // Xóa lỗi QC khi Staff thay đổi dữ liệu.

                document.querySelectorAll(
                        ".return-detail .qc-form"
                        ).forEach(function (form) {

                    const restockInput =
                            form.querySelector(".restock-checkbox");

                    if (restockInput) {

                        restockInput.addEventListener(
                                "change",
                                function () {

                                    clearQCError(form);
                                }
                        );
                    }
                });

                // Tự động ẩn thông báo.

                document.querySelectorAll(
                        ".return-detail .notification"
                        ).forEach(function (notification) {

                    later(function () {

                        notification.classList.add(
                                "notification-hide"
                                );

                        later(function () {

                            notification.remove();

                        }, 300);

                    }, 3500);
                });

                // Đóng modal khi click bên ngoài.

                const modal =
                        document.getElementById("reviewModal");

                if (modal) {

                    modal.addEventListener(
                            "click",
                            function (event) {

                                if (event.target === modal) {

                                    closeReviewModal();
                                }
                            }
                    );
                }
            })();

    // Đóng modal bằng phím Escape.

    document.addEventListener('keydown', event => {
        if (event.key === 'Escape') closeReviewModal();
    }, {signal: controller.signal});


        // Existing JSP inline handlers call these exact names.
        const handlers = {showReviewModal, closeReviewModal, confirmReview, confirmReceiveProduct, validateQCForm};
        for (const [name, fn] of Object.entries(handlers)) {
            const prior = window[name];
            window[name] = fn;
            cleanups.push(() => {
                if (window[name] !== fn) return;
                if (prior === undefined) delete window[name];
                else window[name] = prior;
            });
        }
    }
    const pages = {orderDetail, returnDetail, refundDetail};
    function initialize(kind) {
        dispose();
        if (Object.hasOwn(pages, kind)) pages[kind]();
    }
    window.OECSManagementDetails = {initialize, dispose};
    if (auto) initialize(auto);
})();
