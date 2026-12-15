// S06.2: existing Product/SKU handlers, reusable on native and Fetch visits.
(() => {
    'use strict';
    const auto = document.currentScript?.dataset.oecsForm;
    let cleanups = [];
    function onDispose(fn) { cleanups.push(fn); }
    function dispose() {
        const callbacks = cleanups;
        cleanups = [];
        callbacks.forEach(fn => { try { fn(); } catch (error) { console.warn(error); } });
    }
    function visit(href) {
        if (typeof window.OECSManagementNavigate === 'function' && window.OECSManagementNavigate(href)) return;
        location.assign(href);
    }

    function productCreate() {
        (() => {
            const categorySelect =
                    document.getElementById("categoryId");

            const productForm =
                    document.getElementById("createProductForm");

            const imageInput =
                    document.getElementById("imageFile");

            const galleryInput =
                    document.getElementById("galleryFiles");

            const imagePreview =
                    document.getElementById("imagePreview");

            const previewImage =
                    document.getElementById("previewImage");

            const galleryPreview =
                    document.getElementById("galleryPreview");



            let lastCategoryId = categorySelect.value;

            categorySelect.addEventListener("change", function () {

                const categoryId = this.value;

                const nameInput = document.getElementById("productName");
                const descriptionInput = document.getElementById("description");
                const modelInput = document.getElementById("modelCode");
                const brandInput = document.getElementById("brandId");

                const hasEnteredData =
                        nameInput.value.trim() !== ""
                        || descriptionInput.value.trim() !== ""
                        || modelInput.value.trim() !== ""
                        || brandInput.value !== ""
                        || imageInput.files.length > 0
                        || galleryInput.files.length > 0;

                if (hasEnteredData) {

                    const confirmed = confirm(
                            "Thay đổi danh mục sẽ tải lại trang " +
                            "và làm mất dữ liệu chưa lưu. Tiếp tục?"
                            );

                    if (!confirmed) {
                        categorySelect.value = lastCategoryId;
                        return;
                    }
                }

                const baseUrl =
                        document.body.dataset.oecsContextPath + "/product?view=create";

                if (categoryId) {
                    visit(baseUrl + "&categoryId=" + encodeURIComponent(categoryId));
                } else {
                    visit(baseUrl);
                }
            });



            let imagePreviewUrl = null;

            imageInput.addEventListener("change", function () {

                if (imagePreviewUrl) {
                    URL.revokeObjectURL(imagePreviewUrl);
                    imagePreviewUrl = null;
                }

                const file = this.files[0];

                if (!file) {
                    imagePreview.classList.add("d-none");
                    previewImage.removeAttribute("src");
                    return;
                }

                imagePreviewUrl = URL.createObjectURL(file);

                previewImage.src = imagePreviewUrl;
                imagePreview.classList.remove("d-none");
            });


            let galleryPreviewUrls = [];

            galleryInput.addEventListener("change", function () {

                galleryPreviewUrls.forEach(function (url) {
                    URL.revokeObjectURL(url);
                });

                galleryPreviewUrls = [];
                galleryPreview.replaceChildren();

                Array.from(this.files).forEach(function (file) {

                    const url = URL.createObjectURL(file);
                    galleryPreviewUrls.push(url);

                    const img = document.createElement("img");

                    img.src = url;
                    img.alt = "Ảnh gallery";
                    img.className = "img-thumbnail";

                    img.style.width = "90px";
                    img.style.height = "90px";
                    img.style.objectFit = "cover";

                    galleryPreview.appendChild(img);
                });
            });



            productForm.addEventListener("submit", function (event) {

                const categoryId = categorySelect.value;

                const selectedCategoryId =
                        productForm.dataset.selectedCategoryId;

                if (!categoryId
                        || categoryId !== selectedCategoryId) {

                    event.preventDefault();

                    alert(
                            "Vui lòng chọn danh mục và tải " +
                            "thông số kỹ thuật trước khi lưu."
                            );

                    return;
                }

                const saveButton =
                        document.getElementById("saveProductBtn");

                if (productForm.checkValidity()) {

                    saveButton.disabled = true;
                    saveButton.innerHTML =
                            "Đang lưu sản phẩm...";
                }
            });

            onDispose(function () {

                if (imagePreviewUrl) {
                    URL.revokeObjectURL(imagePreviewUrl);
                }

                galleryPreviewUrls.forEach(function (url) {
                    URL.revokeObjectURL(url);
                });
            });
        })();
        (() => {
            const editorElement =
                document.getElementById("descriptionEditor");

            const description =
                document.getElementById("description");

            if (!editorElement || !description) {
                return;
            }

            if (typeof Quill === "undefined") {
                console.error("Khong tai duoc Quill Editor.");
                return;
            }

            editorElement.style.display = "block";

            try {
                const quill = new Quill("#descriptionEditor", {
                    theme: "snow",
                    placeholder: "Nhập mô tả sản phẩm...",
                    modules: {
                        toolbar: [
                            [{ header: [2, 3, false] }],
                            ["bold", "italic", "underline"],
                            [
                                { list: "ordered" },
                                { list: "bullet" }
                            ],
                            ["link"],
                            ["clean"]
                        ]
                    },
                    formats: [
                        "header",
                        "bold",
                        "italic",
                        "underline",
                        "list",
                        "link"
                    ]
                });

                if (description.value.trim()) {
                    const delta = quill.clipboard.convert({
                        html: description.value
                    });

                    quill.setContents(delta, "silent");
                }

                description.classList.add("d-none");

                function syncDescription() {
                    const text = quill.getText().trim();

                    description.value = text
                        ? quill.getSemanticHTML()
                        : "";
                }

                quill.on("text-change", syncDescription);
                    onDispose(() => { quill.off("text-change", syncDescription); quill.disable(); });

                const form = description.closest("form");

                if (form) {
                    form.addEventListener(
                        "submit",
                        syncDescription,
                        true
                    );
                }

                syncDescription();

            } catch (error) {
                console.error("Loi khoi tao Quill:", error);

                editorElement.style.display = "none";
                description.classList.remove("d-none");
            }
        })();
    }

    function productEdit() {
        (() => {
            const form =
                    document.getElementById("editProductForm");

            const imageInput =
                    document.getElementById("imageFile");

            const galleryInput =
                    document.getElementById("galleryFiles");

            const imagePreview =
                    document.getElementById("imagePreview");

            const previewImage =
                    document.getElementById("previewImage");

            const galleryPreview =
                    document.getElementById("galleryPreview");



            let previewUrl = null;

            imageInput.addEventListener("change", function () {

                if (previewUrl) {
                    URL.revokeObjectURL(previewUrl);
                    previewUrl = null;
                }

                const file = this.files[0];

                if (!file) {

                    imagePreview.classList.add("d-none");
                    previewImage.removeAttribute("src");
                    return;
                }

                previewUrl = URL.createObjectURL(file);

                previewImage.src = previewUrl;
                imagePreview.classList.remove("d-none");
            });


            let galleryUrls = [];

            galleryInput.addEventListener("change", function () {

                galleryUrls.forEach(function (url) {
                    URL.revokeObjectURL(url);
                });

                galleryUrls = [];
                galleryPreview.replaceChildren();

                Array.from(this.files).forEach(function (file) {

                    const url = URL.createObjectURL(file);

                    galleryUrls.push(url);

                    const img = document.createElement("img");

                    img.src = url;
                    img.alt = "Ảnh gallery mới";
                    img.className = "img-thumbnail";

                    img.style.width = "90px";
                    img.style.height = "90px";
                    img.style.objectFit = "cover";

                    galleryPreview.appendChild(img);
                });
            });


            form.addEventListener("submit", function (event) {

                const selectedImages =
                        form.querySelectorAll(
                                'input[name="deleteImageIds"]:checked'
                                );

                if (selectedImages.length > 0) {

                    const confirmed = confirm(
                            "Bạn đã chọn gỡ "
                            + selectedImages.length
                            + " ảnh gallery. Tiếp tục lưu thay đổi?"
                            );

                    if (!confirmed) {
                        event.preventDefault();
                        return;
                    }
                }

                if (form.checkValidity()) {

                    const saveButton =
                            document.getElementById("saveProductBtn");

                    saveButton.disabled = true;
                    saveButton.textContent = "Đang lưu thay đổi...";
                }
            });


            onDispose(function () {

                if (previewUrl) {
                    URL.revokeObjectURL(previewUrl);
                }

                galleryUrls.forEach(function (url) {
                    URL.revokeObjectURL(url);
                });
            });
        })();
        (() => {
            const editorElement =
                    document.getElementById("descriptionEditor");

            const description =
                    document.getElementById("description");

            if (!editorElement || !description) {
                return;
            }

            if (typeof Quill === "undefined") {
                console.error("Khong tai duoc Quill Editor.");
                return;
            }

            editorElement.style.display = "block";

            try {
                const quill = new Quill("#descriptionEditor", {
                    theme: "snow",
                    placeholder: "Nhập mô tả sản phẩm...",
                    modules: {
                        toolbar: [
                            [{header: [2, 3, false]}],
                            ["bold", "italic", "underline"],
                            [
                                {list: "ordered"},
                                {list: "bullet"}
                            ],
                            ["link"],
                            ["clean"]
                        ]
                    },
                    formats: [
                        "header",
                        "bold",
                        "italic",
                        "underline",
                        "list",
                        "link"
                    ]
                });

                if (description.value.trim()) {
                    const delta = quill.clipboard.convert({
                        html: description.value
                    });

                    quill.setContents(delta, "silent");
                }

                description.classList.add("d-none");

                function syncDescription() {
                    const text = quill.getText().trim();

                    description.value = text
                            ? quill.getSemanticHTML()
                            : "";
                }

                quill.on("text-change", syncDescription);
                    onDispose(() => { quill.off("text-change", syncDescription); quill.disable(); });

                const form = description.closest("form");

                if (form) {
                    form.addEventListener(
                            "submit",
                            syncDescription,
                            true
                            );
                }

                syncDescription();

            } catch (error) {
                console.error("Loi khoi tao Quill:", error);

                editorElement.style.display = "none";
                description.classList.remove("d-none");
            }
        })();
    }

    function skuBulk() {
        (() => {
            // =====================================
            // 7.1. FORMAT GIÁ VNĐ
            // =====================================

            function formatMoney(input) {

                const digits = input.value.replace(/\D/g, "");

                if (digits === "") {
                    input.value = "";
                    return;
                }

                input.value = digits.replace(
                        /\B(?=(\d{3})+(?!\d))/g,
                        "."
                        );
            }

            document.querySelectorAll(".money-input")
                    .forEach(function (input) {

                        formatMoney(input);

                        input.addEventListener("input", function () {
                            formatMoney(this);
                        });
                    });

            // =====================================
            // 7.2. ĐỌC GIÁ TRỊ TỪ MỘT THUỘC TÍNH
            // =====================================

            function getDimensionValues(name) {

                const inputs = document.querySelectorAll(
                        '[name="' + name + '"]'
                        );

                const values = [];

                inputs.forEach(function (input) {

                    if (input.type === "checkbox") {

                        if (input.checked) {
                            values.push(input.value);
                        }

                    } else {

                        // Sửa regex:
                        // Tách theo dấu phẩy hoặc xuống dòng.
                        input.value.split(/[,\r\n]+/)
                                .forEach(function (value) {

                                    value = value.trim();

                                    if (value !== "") {
                                        values.push(value);
                                    }
                                });
                    }
                });

                return Array.from(new Set(values));
            }

            // =====================================
            // 7.3. TÍNH SỐ TỔ HỢP
            // =====================================

            const estimatedElement =
                    document.getElementById("estimatedCombinations");

            const previewForm =
                    document.getElementById("bulkPreviewForm");

            function calculateCombinations() {

                if (!estimatedElement || !previewForm) {
                    return 0;
                }

                const dimensionNames = new Set();

                previewForm.querySelectorAll('[name^="option_"]')
                        .forEach(function (input) {
                            dimensionNames.add(input.name);
                        });

                let total = 1;
                let selectedDimensions = 0;

                dimensionNames.forEach(function (name) {

                    const values = getDimensionValues(name);

                    if (values.length > 0) {

                        selectedDimensions++;

                        total *= values.length;
                    }
                });

                if (selectedDimensions === 0) {
                    total = 0;
                }

                estimatedElement.textContent =
                        total.toLocaleString("vi-VN");

                if (total > 200) {

                    estimatedElement.classList.add("text-danger");
                    estimatedElement.classList.remove("text-primary");

                } else {

                    estimatedElement.classList.add("text-primary");
                    estimatedElement.classList.remove("text-danger");
                }

                return total;
            }

            // =====================================
            // 7.4. VALIDATE FORM PREVIEW
            // =====================================

            if (previewForm) {

                previewForm.querySelectorAll('[name^="option_"]')
                        .forEach(function (input) {

                            input.addEventListener(
                                    "input",
                                    calculateCombinations
                                    );

                            input.addEventListener(
                                    "change",
                                    calculateCombinations
                                    );
                        });

                calculateCombinations();

                previewForm.addEventListener("submit", function (event) {

                    const total = calculateCombinations();

                    if (total === 0) {

                        event.preventDefault();

                        alert(
                                "Vui lòng nhập ít nhất một giá trị biến thể."
                                );

                        return;
                    }

                    if (total > 200) {

                        event.preventDefault();

                        alert(
                                "Số tổ hợp vượt quá 200 SKU. "
                                + "Hãy giảm số lượng giá trị."
                                );

                        return;
                    }

                    // Backend tiếp tục kiểm tra
                    // kiểu dữ liệu và thuộc tính bắt buộc.

                    if (!previewForm.checkValidity()) {
                        return;
                    }

                    const button =
                            document.getElementById("generatePreviewBtn");

                    if (button) {

                        button.disabled = true;

                        button.textContent =
                                "Đang tạo bản xem trước...";
                    }
                });
            }

            // =====================================
            // 7.5. FORM XÁC NHẬN LƯU SKU
            // =====================================

            const commitForm =
                    document.getElementById("bulkCommitForm");

            if (commitForm) {

                commitForm.addEventListener("submit", function (event) {

                    const skuInputs =
                            commitForm.querySelectorAll(".sku-code-input");

                    const usedCodes = new Set();

                    for (const input of skuInputs) {

                        const code = input.value.trim();
                        if (code === "") {

                            event.preventDefault();

                            alert("Mã vật lý đầu tiên không được để trống.");

                            input.focus();
                            return;
                        }

                        const normalized = code.toUpperCase();

                        if (usedCodes.has(normalized)) {

                            event.preventDefault();

                            alert(
                                    "Mã vật lý bị trùng trong danh sách: "
                                    + code
                                    );

                            input.focus();
                            return;
                        }

                        usedCodes.add(normalized);
                    }

                    if (!commitForm.checkValidity()) {
                        return;
                    }

                    const confirmed = confirm(
                            "Xác nhận lưu "
                            + skuInputs.length
                            + " SKU vào hệ thống?"
                            );

                    if (!confirmed) {

                        event.preventDefault();
                        return;
                    }

                    const button =
                            document.getElementById("commitBulkBtn");

                    if (button) {

                        button.disabled = true;

                        button.textContent =
                                "Đang lưu SKU...";
                    }
                });
            }

            // =====================================
            // 7.6. CUỘN ĐẾN PREVIEW
            // =====================================

            const previewSection =
                    document.getElementById("previewSection");

            if (previewSection
                    && window.location.hash === "#preview") {

                previewSection.scrollIntoView({
                    behavior: "smooth",
                    block: "start"
                });
            }
        })();
    }

    function skuList() {
        (() => {
            // ========================================
            // 1. ĐỊNH DẠNG TIỀN VNĐ
            // ========================================

            function formatMoney(input) {
                const digits = input.value.replace(/\D/g, "");

                input.value = digits === ""
                        ? ""
                        : digits.replace(
                                /\B(?=(\d{3})+(?!\d))/g, "."
                                );
            }

            document.querySelectorAll(".money-input").forEach(
                    function (input) {
                        formatMoney(input);

                        input.addEventListener("input", function () {
                            formatMoney(this);
                        });
                    }
            );

            // ========================================
            // 2. PREVIEW ẢNH UPLOAD
            // ========================================

            document.querySelectorAll(".sku-image-upload-form")
                    .forEach(function (form) {

                        const input = form.querySelector(".sku-image-input");
                        const preview = form.querySelector(".sku-upload-preview");

                        let objectUrls = [];

                        function clearPreview() {
                            objectUrls.forEach(function (url) {
                                URL.revokeObjectURL(url);
                            });

                            objectUrls = [];
                            preview.replaceChildren();
                        }

                        input.addEventListener("change", function () {
                            clearPreview();

                            const files = Array.from(input.files);

                            if (files.length > 10) {
                                alert("Chỉ được upload tối đa 10 ảnh/lần.");
                                input.value = "";
                                return;
                            }

                            const allowed = [
                                "image/jpeg", "image/png", "image/webp"
                            ];

                            for (const file of files) {
                                if (!allowed.includes(file.type)
                                        || file.size > 10 * 1024 * 1024) {

                                    alert("Ảnh không hợp lệ hoặc vượt 10MB.");
                                    input.value = "";
                                    clearPreview();
                                    return;
                                }

                                const url = URL.createObjectURL(file);
                                objectUrls.push(url);

                                const image = document.createElement("img");
                                image.src = url;
                                image.alt = "Xem trước ảnh biến thể";
                                image.className = "img-thumbnail";
                                image.style.width = "85px";
                                image.style.height = "85px";
                                image.style.objectFit = "cover";

                                preview.appendChild(image);
                            }
                        });

                        form.addEventListener("submit", function (event) {
                            const files = Array.from(input.files);

                            if (!files.length || files.length > 10
                                    || files.some(function (file) {
                                        return file.size > 10 * 1024 * 1024
                                                || !["image/jpeg",
                                                    "image/png",
                                                    "image/webp"].includes(file.type);
                                    })) {

                                event.preventDefault();
                                alert("Danh sách ảnh upload không hợp lệ.");
                                return;
                            }

                            if (form.checkValidity()) {
                                const button = form.querySelector(
                                        'button[type="submit"]'
                                        );
                                button.disabled = true;
                                button.textContent = "Đang upload...";
                            }
                        });

                        onDispose(clearPreview);
                    });

            // ========================================
            // 3. SẮP XẾP ẢNH
            // ========================================

            function refreshPositions(list) {
                const items = list.querySelectorAll(".sku-image-item");

                items.forEach(function (item, index) {

                    item.querySelector(".sku-image-position")
                            .textContent = index + 1;

                    item.querySelector(".move-image-up")
                            .disabled = index === 0;

                    item.querySelector(".move-image-down")
                            .disabled = index === items.length - 1;
                });
            }

            document.querySelectorAll(".sku-image-order-list")
                    .forEach(function (list) {

                        refreshPositions(list);

                        list.addEventListener("click", function (event) {

                            const up = event.target.closest(".move-image-up");
                            const down = event.target.closest(".move-image-down");

                            if (!up && !down)
                                return;

                            const item = event.target.closest(".sku-image-item");

                            if (up && item.previousElementSibling) {
                                list.insertBefore(
                                        item, item.previousElementSibling
                                        );
                            }

                            if (down && item.nextElementSibling) {
                                list.insertBefore(
                                        item.nextElementSibling, item
                                        );
                            }

                            refreshPositions(list);
                        });
                    });

            // ========================================
            // 4. GỬI THỨ TỰ ẢNH VỀ SERVLET
            // ========================================

            document.querySelectorAll(".sku-reorder-form")
                    .forEach(function (form) {

                        form.addEventListener("submit", function (event) {

                            const modal = document.getElementById(
                                    "imagesModal" + form.dataset.skuId
                                    );

                            const list = modal.querySelector(
                                    ".sku-image-order-list"
                                    );

                            const container = form.querySelector(
                                    ".reorder-hidden-inputs"
                                    );

                            if (!list) {
                                event.preventDefault();
                                return;
                            }

                            container.replaceChildren();

                            list.querySelectorAll(".sku-image-item")
                                    .forEach(function (item) {

                                        const input = document.createElement("input");
                                        input.type = "hidden";
                                        input.name = "imageIds";
                                        input.value = item.dataset.imageId;

                                        container.appendChild(input);
                                    });
                        });
                    });

            // ========================================
            // 5. CHẶN SUBMIT SKU TRÙNG
            // ========================================

            document.querySelectorAll(".sku-form")
                    .forEach(function (form) {

                        form.addEventListener("submit", function () {

                            if (!form.checkValidity())
                                return;

                            const button = form.querySelector(
                                    'button[type="submit"]'
                                    );

                            if (button) {
                                button.disabled = true;
                                button.textContent = "Đang lưu...";
                            }
                        });
                    });
        })();
    }

    const handlers = { productCreate, productEdit, skuBulk, skuList };
    function initialize(kind) {
        if (!Object.hasOwn(handlers, kind)) throw new Error('Unknown management form');
        dispose();
        handlers[kind]();
    }
    window.OECSManagementForms = { initialize, dispose };
    window.addEventListener('pagehide', event => { if (!event.persisted) dispose(); });
    if (auto) {
        // Deferred script runs after parsing, even on a native POST redirect.
        initialize(auto);
    }
})();
