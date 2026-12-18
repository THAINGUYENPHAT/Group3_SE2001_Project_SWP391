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

                } else if (newStatus.value === 'SUCCESS') {
                    OECSDialog.confirmSubmit(event, 'Xác nhận khách hàng đã nhận tiền? Trạng thái này không thể thay đổi.', {title: 'Xác nhận hoàn tiền'});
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

    function confirmReceiveProduct(event, form) {

        if (form.dataset.submitting === "true") {

            return false;
        }

        const confirmed = OECSDialog.confirmSubmit(event, 
                "Xác nhận cửa hàng đã nhận đủ số lượng "
                + "sản phẩm trả lại? "
                + "Sản phẩm sẽ chuyển sang chờ "
                + "kiểm tra chất lượng.", {title: "Xác nhận đã nhận hàng"});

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

    function updateQCButton(form) {
        const destination = form.querySelector(".qc-destination")?.value;
        const button = form.querySelector(".qc-submit");
        if (!button) return;
        const valid = ["GOOD", "DEFECTIVE", "REJECT"].includes(destination);
        button.disabled = !valid;
        button.className = "btn btn-sm qc-submit " + (!valid ? "btn-secondary" : destination === "REJECT" ? "btn-danger" : "btn-success");
        button.textContent = destination === "REJECT" ? "Xác nhận từ chối" : valid ? "Xác nhận đạt QC" : "Xác nhận kết quả";
    }
    function validateQCForm(event, form) {
        if (form.dataset.submitting === "true") return false;
        const actionInput = form.querySelector(".qc-action");
        const destination = form.querySelector(".qc-destination")?.value;
        const note = form.querySelector(".qc-note");
        const button = form.querySelector(".qc-submit");
        clearQCError(form);
        if (!actionInput || !["GOOD", "DEFECTIVE", "REJECT"].includes(destination)) {
            showQCError(form, "Vui lòng chọn kết quả kiểm tra chất lượng.");
            form.querySelector(".qc-destination")?.focus();
            return false;
        }
        if (!note || !note.value.trim() || note.value.trim().length > 900) {
            showQCError(form, "Ghi chú QC phải từ 1 đến 900 ký tự.");
            note?.focus();
            return false;
        }
        note.value = note.value.trim();
        const reject = destination === "REJECT";
        const message = reject ? "Xác nhận từ chối trả hàng? Hệ thống không nhập kho và không hoàn tiền."
                : "Xác nhận đạt QC, nhập " + (destination === "GOOD" ? "kho bán" : "kho lỗi") + " và tạo hồ sơ hoàn tiền?";
        if (!OECSDialog.confirmSubmit(event, message, {title: "Xác nhận kiểm tra chất lượng"})) return false;
        actionInput.value = reject ? "qcFail" : "qcPass";
        form.dataset.submitting = "true";
        if (button) { button.disabled = true; button.textContent = "Đang xử lý..."; }
        return true;
    }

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
                            form.querySelector(".qc-destination");

                    if (restockInput) {
                        updateQCButton(form);
                        restockInput.addEventListener("change", function () {
                            clearQCError(form);
                            updateQCButton(form);
                        }, {signal: controller.signal});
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
    const pages = {returnDetail, refundDetail};
    function initialize(kind) {
        dispose();
        if (Object.hasOwn(pages, kind)) pages[kind]();
    }
    window.OECSManagementDetails = {initialize, dispose};
    if (auto) initialize(auto);
})();
