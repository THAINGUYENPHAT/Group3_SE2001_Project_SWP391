// S06.4: audited management POST actions; never retry a mutation automatically.
(() => {
    'use strict';
    const body = document.body;
    const ctx = body.dataset.oecsContextPath;
    const account = body.dataset.oecsManagementAccount;
    if (!body.classList.contains('oecs-management') || ctx === undefined || !account) return;

    const rules = new Map([
        ['/staff/dashboard', ['status']],
        ['/staff/customers', ['view', 'keyword', 'status', 'sort']],
        ['/admin/dashboard', ['startDate', 'endDate', 'groupBy']],
        ['/admin/report', ['startDate', 'endDate']],
        ['/brand', ['view', 'keyword', 'page']],
        ['/product', ['view', 'search', 'page', 'categoryId']],
        ['/category', ['view', 'keyword', 'page', 'categoryId']],
        ['/inventory', ['keyword', 'status', 'page']],
        ['/product-sku', ['filterProductId', 'scope', 'q', 'page']],
        ['/staff/refunds', ['keyword', 'reason', 'status', 'page']],
        ['/user', ['view', 'keyword', 'sort', 'status', 'page']],
        ['/admin/audit-log', ['keyword', 'action', 'entityType']],
        ['/admin/orders', []],
        ['/staff/return-exchange', ['view']],
        ['/staff/voucher', ['view', 'status']],
        ['/staff/reviews', ['reviewStatus', 'reportStatus']]
    ]);
    const listViews = new Set(['/brand', '/product', '/user', '/staff/customers', '/staff/return-exchange']);
    const attributeViews = new Set(['variantAttributes', 'specificationAttributes']);
    // GET endpoints verified against doGet in Brand/Category/Product/User/StaffCustomerServlet.
    // 'delete' here opens confirmation only. The destructive action stays POST.
    const actionViews = new Map([
        ['/brand', new Map([['create', false], ['edit', true], ['delete', true]])],
        ['/category', new Map([['create', false], ['edit', true], ['delete', true]])],
        ['/product', new Map([['detail', true], ['delete', true], ['edit', true]])],
        ['/staff/customers', new Map([['detail', true]])],
        ['/user', new Map([['create', false]])]
    ]);
    function allowedAction(path, params) {
        const views = actionViews.get(path);
        const view = params.get('view');
        if (!views?.has(view)) return null;
        const needsId = views.get(view);
        const keys = [...params.keys()];
        if (params.getAll('view').length !== 1) return false;
        if (!needsId) return keys.length === 1;
        return keys.length === 2 && params.getAll('id').length === 1 &&
            /^[1-9]\d*$/.test(params.get('id')) && Number(params.get('id')) <= 2147483647;
    }

    // Flash parameters are emitted by the audited Servlet redirects, not commands.
    function allowed(url) {
        const flash = {
            '/brand': ['error', 'success'],
            '/category': ['error', 'success', 'specSaved', 'roleSaved', 'hardDeleted', 'definitionOnly'],
            '/staff/return-exchange': ['error', 'message']
        }[url.pathname.slice(ctx.length)] || [];
        const clean = new URL(url.href);
        // Older category links included an anchor. It is safe to leave this page by Fetch.
        if (isCategoryList(clean) && /^#category-[1-9]\d*$/.test(clean.hash)) clean.hash = '';
        for (const key of flash) {
            if (clean.searchParams.getAll(key).length > 1) return false;
            clean.searchParams.delete(key);
        }
        return allowedGet(clean);
    }
    function allowedGet(url) {
        if (url.origin !== location.origin || url.hash || !url.pathname.startsWith(ctx + '/')) return false;
        const path = url.pathname.slice(ctx.length);
        const params = url.searchParams;
        const unique = [...params.keys()].every(key => params.getAll(key).length === 1);
        const only = (...keys) => [...params.keys()].every(key => keys.includes(key));
        const id = key => /^[1-9]\d*$/.test(params.get(key) || '') && Number(params.get(key)) <= 2147483647;
        if (!unique) return false;
        if (path === '/admin/orders/detail') return only('id') && id('id');
        if (path === '/staff/return-exchange' && params.get('view') === 'detail')
            return only('view', 'id') && id('id');
        if (path === '/staff/refunds' && params.get('view') === 'detail') {
            const refundId = params.get('refundId') || '';
            return only('view', 'refundId') && /^[1-9]\d{0,18}$/.test(refundId) &&
                BigInt(refundId) <= 9223372036854775807n;
        }

        if (path === '/product' && params.get('view') === 'create') {
            return only('view', 'categoryId') && (!params.has('categoryId') || id('categoryId'));
        }
        if (path === '/product' && params.has('categoryId') && !id('categoryId')) return false;
        if (path === '/product' && params.get('view') === 'detail') {
            return only('view', 'id', 'categoryId', 'search') && id('id');
        }
        if (path === '/product-sku' && params.has('view')) {
            if (params.get('view') === 'create') {
                return only('view', 'productId') && (!params.get('productId') || id('productId'));
            }
            if (params.get('view') === 'edit') return only('view', 'skuId') && id('skuId');
            return false;
        }
        if (path === '/product-sku' && params.has('confirm')) {
            return only('confirm', 'productId', 'skuId', 'returnTo') &&
                ['delete', 'hardDelete'].includes(params.get('confirm')) && id('productId') && id('skuId') &&
                (!params.has('returnTo') || params.get('returnTo') === 'index');
        }
        if (path === '/product-sku' && params.has('productId')) {
            return only('productId', 'variantId', 'scope', 'q', 'page') && id('productId') &&
                (!params.has('variantId') || ['', '0'].includes(params.get('variantId')) || id('variantId')) &&
                (!params.has('scope') || ['all', 'available'].includes(params.get('scope'))) &&
                (!params.has('page') || id('page'));
        }
        if (path === '/sku-bulk') return only('productId') && id('productId');
        const actionAllowed = allowedAction(path, url.searchParams);
        if (actionAllowed !== null) return actionAllowed;
        const keys = rules.get(path);
        if (!keys || [...url.searchParams.keys()].some(key => !keys.includes(key))) return false;
        if ([...url.searchParams.keys()].some(key => url.searchParams.getAll(key).length !== 1)) return false;
        if (listViews.has(path) && url.searchParams.has('view') && url.searchParams.get('view') !== 'list') return false;
        if (path === '/staff/customers') {
            return ['', 'active', 'locked'].includes(params.get('status') ?? '') &&
                ['', 'newest', 'oldest', 'username_asc', 'username_desc'].includes(params.get('sort') ?? '');
        }
        if (path === '/category' && url.searchParams.has('view') &&
            url.searchParams.get('view') !== 'list' && !attributeViews.has(url.searchParams.get('view'))) return false;
        if (path === '/staff/voucher' && url.searchParams.has('view') &&
            !['list', 'usage'].includes(url.searchParams.get('view'))) return false;
        if (path === '/admin/dashboard' && url.searchParams.has('groupBy') &&
            !['day', 'month'].includes(url.searchParams.get('groupBy'))) return false;
        return true;
    }

    // The sidebar and the customer filter reset can both point to the current URL.
    const isCustomerPage = url => url.pathname === ctx + '/staff/customers';
    const main = () => document.querySelector('main.management-main');
    // Only these exact source scripts are recognized. Never evaluate fetched JS.
    // Any changed/unrecognized script falls back to a normal document visit.
    const normalize = text => text.replace(/\r\n/g, '\n').split('\n').map(line => line.trim()).join('\n').trim();
    const audited = {
        categoryEdit: normalize("(function () {\n                    const form = document.getElementById('categorySpecsForm');\n                    if (!form)\n                        return;\n                    form.querySelectorAll('.oecs-spec-row').forEach(function (row) {\n                        const checkbox = row.querySelector('.oecs-spec-selected');\n                        const fields = row.querySelectorAll('.oecs-spec-field');\n                        function update() {\n                            const locked = row.dataset.locked === 'true';\n                            fields.forEach(function (field) {\n                                field.disabled = locked || !checkbox.checked;\n                            });\n                        }\n                        checkbox.addEventListener('change', update);\n                        update();\n                    });\n                }());"),
        returns: normalize("document.addEventListener(\"DOMContentLoaded\", function () {\n\n    const searchInput =\n            document.getElementById(\"searchRequest\");\n\n    const statusFilter =\n            document.getElementById(\"filterStatus\");\n\n    const fromDateFilter =\n            document.getElementById(\"filterFromDate\");\n\n    const toDateFilter =\n            document.getElementById(\"filterToDate\");\n\n    const resetButton =\n            document.getElementById(\"resetFilters\");\n\n    const resultLabel =\n            document.getElementById(\"filterResult\");\n\n    const noResultRow =\n            document.getElementById(\"noFilterResult\");\n\n    const rows =\n            document.querySelectorAll(\".request-row\");\n\n\n    function filterRequests() {\n\n        const keyword =\n                searchInput.value.trim().toLowerCase();\n\n        const selectedStatus =\n                statusFilter.value;\n\n        const fromDate =\n                fromDateFilter.value;\n\n        const toDate =\n                toDateFilter.value;\n\n        let visibleCount = 0;\n\n        rows.forEach(function (row) {\n\n\n            const customerName =\n                    row.cells[2].innerText\n                    .trim()\n                    .toLowerCase();\n\n            const rowStatus =\n                    row.dataset.status;\n\n            const dateElement =\n                    row.querySelector(\".filter-date\");\n\n            const rowDate =\n                    dateElement\n                    ? dateElement.textContent.trim()\n                    : \"\";\n\n            const matchesKeyword =\n                    customerName.includes(keyword);\n\n            const matchesStatus =\n                    selectedStatus === \"\"\n                    || rowStatus === selectedStatus;\n\n            const matchesFromDate =\n                    fromDate === \"\"\n                    || rowDate >= fromDate;\n\n            const matchesToDate =\n                    toDate === \"\"\n                    || rowDate <= toDate;\n\n            const isMatched =\n                    matchesKeyword\n                    && matchesStatus\n                    && matchesFromDate\n                    && matchesToDate;\n\n            row.style.display =\n                    isMatched ? \"\" : \"none\";\n\n            if (isMatched) {\n                visibleCount++;\n            }\n        });\n\n        if (noResultRow) {\n\n            noResultRow.style.display =\n                    rows.length > 0 && visibleCount === 0\n                    ? \"\"\n                    : \"none\";\n        }\n\n        if (resultLabel) {\n\n            resultLabel.textContent =\n                    \"Hiển thị \"\n                    + visibleCount\n                    + \" / \"\n                    + rows.length\n                    + \" yêu cầu\";\n        }\n    }\n\n\n    searchInput.addEventListener(\n            \"input\",\n            filterRequests\n    );\n\n    statusFilter.addEventListener(\n            \"change\",\n            filterRequests\n    );\n\n    fromDateFilter.addEventListener(\n            \"change\",\n            filterRequests\n    );\n\n    toDateFilter.addEventListener(\n            \"change\",\n            filterRequests\n    );\n\n\n    resetButton.addEventListener(\n            \"click\",\n            function () {\n\n                searchInput.value = \"\";\n                statusFilter.value = \"\";\n                fromDateFilter.value = \"\";\n                toDateFilter.value = \"\";\n\n                filterRequests();\n            }\n    );\n\n    filterRequests();\n\n});"),
        attributes: normalize("function confirmAttributeHardDelete(form) {\n        var name = form.getAttribute('data-attribute-name');\n        var answer = window.prompt(\n                'XÓA VĨNH VIỄN thuộc tính \"' + name + '\" khỏi toàn hệ thống?\\n'\n                + 'Mọi liên kết của nó với danh mục sẽ bị gỡ.\\n'\n                + 'Nếu đã có giá trị Product/SKU, hệ thống sẽ không cho xóa.\\n\\n'\n                + 'Để xác nhận, nhập chính xác tên thuộc tính:');\n        if (answer === null || answer !== name) {\n            if (answer !== null)\n                window.alert('Tên xác nhận không khớp. Đã hủy thao tác.');\n            return false;\n        }\n        form.elements['confirmedAttributeName'].value = answer;\n        return true;\n    }"),
    };
    function expectedScript(url) {
        const path = url.pathname.slice(ctx.length);
        if (path === '/staff/return-exchange') return 'returns';
        if (path === '/category' && attributeViews.has(url.searchParams.get('view'))) return 'attributes';
        if (path === '/category' && url.searchParams.get('view') === 'edit') return 'categoryEdit';
        return null;
    }
    const chartLibrary = ctx + '/assets/vendor/chartjs/chart.umd.js';
    const chartPages = {
        dashboard: { script: ctx + '/assets/slidebar/js/admin-dashboard.js', canvas: 'dashboard-revenue-chart' },
        report: { script: ctx + '/assets/js/report.js', canvas: 'report-revenue-chart' }
    };
    const scriptLoads = new Map();

    function chartKind(url) {
        const path = url.pathname.slice(ctx.length);
        return path === '/admin/dashboard' ? 'dashboard' : path === '/admin/report' ? 'report' : null;
    }
    function inspectChartScripts(node, scripts, kind, requireScript) {
        const page = chartPages[kind];
        const hasCanvas = !!node.querySelector('#' + page.canvas);
        // After a Fetch render, script nodes are deliberately absent.
        if (!scripts.length) return requireScript ? null : [];
        const expected = kind === 'dashboard' || hasCanvas
            ? [chartLibrary, page.script] : [page.script];
        if (scripts.length !== expected.length) return null;
        for (let i = 0; i < scripts.length; i++) {
            const script = scripts[i];
            if (!script.hasAttribute('src') || script.textContent.trim() ||
                (script.type && !['text/javascript', 'application/javascript'].includes(script.type))) return null;
            const source = new URL(script.getAttribute('src'), location.origin + ctx + '/');
            if (source.origin !== location.origin || source.pathname !== expected[i] || source.hash ||
                (source.search && !(expected[i] === page.script && source.search === '?v=2'))) return null;
        }
        return hasCanvas ? [kind] : [];
    }
    function loadKnownScript(path) {
        if (scriptLoads.has(path)) return scriptLoads.get(path);
        const promise = new Promise((resolve, reject) => {
            const script = document.createElement('script');
            script.src = path;
            script.onload = resolve;
            script.onerror = () => { script.remove(); reject(new Error('Cannot load ' + path)); };
            document.head.appendChild(script);
        });
        scriptLoads.set(path, promise);
        promise.catch(() => scriptLoads.delete(path));
        return promise;
    }
    async function prepareCharts(initializers) {
        for (const kind of initializers) {
            if (!chartPages[kind]) continue;
            if (typeof window.Chart !== 'function') await loadKnownScript(chartLibrary);
            if (typeof window.Chart?.getChart !== 'function') throw new Error('Chart.js unavailable');
            if (typeof window.OECSManagementCharts?.[kind] !== 'function') {
                await loadKnownScript(chartPages[kind].script + '?v=2');
            }
            if (typeof window.OECSManagementCharts?.[kind] !== 'function') throw new Error('Chart initializer unavailable');
        }
    }
    function destroyPageCharts(node) {
        if (typeof window.Chart?.getChart !== 'function') return;
        for (const canvas of node.querySelectorAll('#dashboard-revenue-chart, #report-revenue-chart')) {
            window.Chart.getChart(canvas)?.destroy();
        }
    }
    const formScript = ctx + '/assets/slidebar/js/management-forms.js';
    const quillScript = 'https://cdn.jsdelivr.net/npm/quill@2.0.3/dist/quill.js';
    function formKind(url) {
        const path = url.pathname.slice(ctx.length);
        if (path === '/product') {
            if (url.searchParams.get('view') === 'create') return 'productCreate';
            if (url.searchParams.get('view') === 'edit') return 'productEdit';
        }
        if (path === '/product-sku' && url.searchParams.has('productId') &&
            !url.searchParams.has('view') && !url.searchParams.has('confirm')) return 'skuList';
        if (path === '/sku-bulk') return 'skuBulk';
        return null;
    }
    function inspectFormScripts(scripts, kind, requireScript) {
        if (!scripts.length) return requireScript ? null : [];
        const product = kind === 'productCreate' || kind === 'productEdit';
        if (scripts.length !== (product ? 2 : 1)) return null;
        for (const script of scripts) {
            if (!script.hasAttribute('src') || script.textContent.trim() ||
                (script.type && !['text/javascript', 'application/javascript'].includes(script.type))) return null;
        }
        if (product && new URL(scripts[0].getAttribute('src'), location.href).href !== quillScript) return null;
        const script = scripts[scripts.length - 1];
        const source = new URL(script.getAttribute('src'), location.href);
        if (source.origin !== location.origin || source.pathname !== formScript || source.search !== '?v=1' || source.hash ||
            script.getAttribute('data-oecs-form') !== kind) return null;
        return [kind];
    }
    async function prepareForms(initializers) {
        for (const kind of initializers) {
            if (!['productCreate', 'productEdit', 'skuList', 'skuBulk'].includes(kind)) continue;
            if ((kind === 'productCreate' || kind === 'productEdit') && typeof window.Quill !== 'function') {
                // Native form retains its textarea fallback if the CDN is unavailable.
                await loadKnownScript(quillScript).catch(() => {});
            }
            if (typeof window.OECSManagementForms?.initialize !== 'function') await loadKnownScript(formScript + '?v=1');
            if (typeof window.OECSManagementForms?.initialize !== 'function') throw new Error('Form initializer unavailable');
        }
    }
    function destroyPageForms(node) {
        window.OECSManagementForms?.dispose();
        if (window.bootstrap?.Modal) {
            node.querySelectorAll('.modal').forEach(modal => window.bootstrap.Modal.getInstance(modal)?.dispose());
        }
    }
    const detailScript = ctx + '/assets/slidebar/js/management-details.js';
    const detailKinds = new Set(['returnDetail', 'refundDetail']);
    function detailKind(url) {
        const path = url.pathname.slice(ctx.length);
        if (url.searchParams.get('view') !== 'detail') return null;
        if (path === '/staff/return-exchange') return 'returnDetail';
        if (path === '/staff/refunds') return 'refundDetail';
        return null;
    }
    function inspectDetailScripts(node, scripts, kind, requireScript) {
        // On Fetch-rendered pages, known scripts have already been removed.
        if (!scripts.length) return requireScript ? null : [];
        if (scripts.length !== 1) return null;
        const script = scripts[0];
        if (!script.hasAttribute('src') || script.textContent.trim() ||
            (script.type && !['text/javascript', 'application/javascript'].includes(script.type))) return null;
        const source = new URL(script.getAttribute('src'), location.href);
        if (source.origin !== location.origin || source.pathname !== detailScript || source.search !== '?v=2' || source.hash ||
            script.getAttribute('data-oecs-detail') !== kind) return null;
        if (kind === 'returnDetail' && !node.querySelector('.return-detail')) return null;
        if (kind === 'refundDetail' && node.querySelector('#refundStatusForm:not([data-has-refund-amount])')) return null;
        return [kind];
    }
    async function prepareDetails(initializers) {
        if (!initializers.some(kind => detailKinds.has(kind))) return;
        if (typeof window.OECSManagementDetails?.initialize !== 'function') await loadKnownScript(detailScript + '?v=2');
        if (typeof window.OECSManagementDetails?.initialize !== 'function') throw new Error('Detail initializer unavailable');
    }
    const teamOrderPages = { 'staff-orders': 'teamOrders', 'staff-detail': 'teamOrderDetail', 'refund-detail': 'teamRefundDetail' };
    let teamViews, teamInitialReady = true, teamReadState = null;
    const teamStateByUrl = new Map();
    let teamRefreshTimer, teamRefreshChecks = 0;
    function teamKind(node, url) {
        const marker = node?.querySelector('[data-order-page]');
        if (!marker || marker.dataset.layout !== 'management' || marker.dataset.account !== account) return null;
        const path = url.pathname.slice(ctx.length);
        const page = marker.dataset.orderPage;
        if (page === 'staff-orders' && path === '/admin/orders') return teamOrderPages[page];
        if (page === 'staff-detail' && path === '/admin/orders/detail') return teamOrderPages[page];
        if (page === 'refund-detail' && path === '/staff/refunds' && url.searchParams.get('view') === 'detail') return teamOrderPages[page];
        return null;
    }
    async function prepareTeamViews(initializers) {
        if (initializers.some(kind => Object.values(teamOrderPages).includes(kind))) {
            teamViews ||= await import(ctx + '/assets/js/order-views.js?v=2');
        }
    }
    function inspect(node, url, requireScript = false) {
        if (!node || node.querySelector('iframe, object, embed, base')) return null;
        const scripts = [...node.querySelectorAll('script')];
        const team = teamKind(node, url);
        if (team) return scripts.length ? null : [team];
        if ([ctx + '/admin/orders', ctx + '/admin/orders/detail'].includes(url.pathname)) return null;
        const detail = detailKind(url);
        if (detail) return inspectDetailScripts(node, scripts, detail, requireScript);
        const form = formKind(url);
        if (form) return inspectFormScripts(scripts, form, requireScript);
        const kind = chartKind(url);
        if (kind) return inspectChartScripts(node, scripts, kind, requireScript);
        const expected = expectedScript(url);
        if (!scripts.length) {
            // The category JSP emits its script only when the specification editor exists.
            if (expected === 'categoryEdit') {
                return requireScript && node.querySelector('#categorySpecsForm') ? null : [];
            }
            return requireScript && expected ? null : [];
        }
        if (!expected || scripts.length !== 1) return null;
        const script = scripts[0];
        if (script.hasAttribute('src') || (script.type && !['text/javascript', 'application/javascript'].includes(script.type)) ||
            normalize(script.textContent) !== audited[expected]) return null;
        return [expected];
    }
    function initializePage(kind, saved) {
        if (kind === 'teamOrders') {
            teamReadState = teamViews.staffOrders(saved);
        } else if (kind === 'teamOrderDetail') {
            teamViews.staffDetail();
        } else if (kind === 'teamRefundDetail') {
            teamViews.refundDetail();
        } else if (detailKinds.has(kind)) {
            window.OECSManagementDetails.initialize(kind);
        } else if (['productCreate', 'productEdit', 'skuList', 'skuBulk'].includes(kind)) {
            window.OECSManagementForms.initialize(kind);
        } else if (kind === 'dashboard' || kind === 'report') {
            window.OECSManagementCharts[kind]();
        } else if (kind === 'returns') {
                const searchInput =
                        document.getElementById("searchRequest");

                const statusFilter =
                        document.getElementById("filterStatus");

                const fromDateFilter =
                        document.getElementById("filterFromDate");

                const toDateFilter =
                        document.getElementById("filterToDate");

                const resetButton =
                        document.getElementById("resetFilters");

                const resultLabel =
                        document.getElementById("filterResult");

                const noResultRow =
                        document.getElementById("noFilterResult");

                const rows =
                        document.querySelectorAll(".request-row");


                function filterRequests() {

                    const keyword =
                            searchInput.value.trim().toLowerCase();

                    const selectedStatus =
                            statusFilter.value;

                    const fromDate =
                            fromDateFilter.value;

                    const toDate =
                            toDateFilter.value;

                    let visibleCount = 0;

                    rows.forEach(function (row) {


                        const customerName =
                                row.cells[2].innerText
                                .trim()
                                .toLowerCase();

                        const rowStatus =
                                row.dataset.status;

                        const dateElement =
                                row.querySelector(".filter-date");

                        const rowDate =
                                dateElement
                                ? dateElement.textContent.trim()
                                : "";

                        const matchesKeyword =
                                customerName.includes(keyword);

                        const matchesStatus =
                                selectedStatus === ""
                                || rowStatus === selectedStatus;

                        const matchesFromDate =
                                fromDate === ""
                                || rowDate >= fromDate;

                        const matchesToDate =
                                toDate === ""
                                || rowDate <= toDate;

                        const isMatched =
                                matchesKeyword
                                && matchesStatus
                                && matchesFromDate
                                && matchesToDate;

                        row.style.display =
                                isMatched ? "" : "none";

                        if (isMatched) {
                            visibleCount++;
                        }
                    });

                    if (noResultRow) {

                        noResultRow.style.display =
                                rows.length > 0 && visibleCount === 0
                                ? ""
                                : "none";
                    }

                    if (resultLabel) {

                        resultLabel.textContent =
                                "Hiển thị "
                                + visibleCount
                                + " / "
                                + rows.length
                                + " yêu cầu";
                    }
                }


                searchInput.addEventListener(
                        "input",
                        filterRequests
                );

                statusFilter.addEventListener(
                        "change",
                        filterRequests
                );

                fromDateFilter.addEventListener(
                        "change",
                        filterRequests
                );

                toDateFilter.addEventListener(
                        "change",
                        filterRequests
                );


                resetButton.addEventListener(
                        "click",
                        function () {

                            searchInput.value = "";
                            statusFilter.value = "";
                            fromDateFilter.value = "";
                            toDateFilter.value = "";

                            filterRequests();
                        }
                );

                filterRequests();
        } else if (kind === 'categoryEdit') {
            (function () {
                                const form = document.getElementById('categorySpecsForm');
                                if (!form)
                                    return;
                                form.querySelectorAll('.oecs-spec-row').forEach(function (row) {
                                    const checkbox = row.querySelector('.oecs-spec-selected');
                                    const fields = row.querySelectorAll('.oecs-spec-field');
                                    function update() {
                                        const locked = row.dataset.locked === 'true';
                                        fields.forEach(function (field) {
                                            field.disabled = locked || !checkbox.checked;
                                        });
                                    }
                                    checkbox.addEventListener('change', update);
                                    update();
                                });
                            }());
        } else if (kind === 'attributes') {
            window.confirmAttributeHardDelete = function (form) {
                    var name = form.getAttribute('data-attribute-name');
                    var answer = window.prompt(
                            'XÓA VĨNH VIỄN thuộc tính "' + name + '" khỏi toàn hệ thống?\n'
                            + 'Mọi liên kết của nó với danh mục sẽ bị gỡ.\n'
                            + 'Nếu đã có giá trị Product/SKU, hệ thống sẽ không cho xóa.\n\n'
                            + 'Để xác nhận, nhập chính xác tên thuộc tính:');
                    if (answer === null || answer !== name) {
                        if (answer !== null)
                            window.alert('Tên xác nhận không khớp. Đã hủy thao tác.');
                        return false;
                    }
                    form.elements['confirmedAttributeName'].value = answer;
                    return true;
                };
        }
    }
    const sidebarLinks = root => [...root.querySelectorAll('#management-sidebar a[href]')];
    let renderedUrl = new URL(location.href);
    let pending = null;
    let posting = false;
    let postUncertain = false;

    // Management progress feedback: Turbo-like appearance, independent of navigation logic.
    const loadingStyle = document.createElement('style');
    loadingStyle.textContent = `
        #oecs-management-loading {
            position: fixed;
            top: 0;
            left: 0;
            width: 0;
            height: 3px;
            z-index: 2147483647;
            background: #0076ff;
            opacity: 1;
            pointer-events: none;
            transition: width 180ms ease-out, opacity 180ms ease-out;
        }
        #oecs-management-loading[hidden] { display: none !important; }
        @media (prefers-reduced-motion: reduce) {
            #oecs-management-loading { transition: none; }
        }
    `;
    document.head.appendChild(loadingStyle);
    const loadingBar = document.createElement('div');
    loadingBar.id = 'oecs-management-loading';
    loadingBar.setAttribute('role', 'progressbar');
    loadingBar.setAttribute('aria-label', 'Đang tải nội dung');
    loadingBar.hidden = true;
    body.appendChild(loadingBar);
    let loadingStarted = 0;
    let loadingHideTimer = null;
    let loadingTrickleTimer = null;
    let loadingValue = 0;

    function showLoading() {
        hideLoading();
        loadingStarted = performance.now();
        loadingValue = 12;
        loadingBar.style.width = loadingValue + '%';
        loadingBar.style.opacity = '1';
        loadingBar.hidden = false;
        loadingTrickleTimer = setInterval(() => {
            loadingValue = Math.min(92, loadingValue + (100 - loadingValue) * 0.12);
            loadingBar.style.width = loadingValue + '%';
        }, 180);
    }
    function hideLoading() {
        clearTimeout(loadingHideTimer);
        clearInterval(loadingTrickleTimer);
        loadingHideTimer = null;
        loadingTrickleTimer = null;
        loadingBar.hidden = true;
        loadingBar.style.width = '0%';
        loadingBar.style.opacity = '1';
    }
    function finishLoading() {
        clearTimeout(loadingHideTimer);
        clearInterval(loadingTrickleTimer);
        loadingTrickleTimer = null;
        loadingBar.style.width = '100%';
        // Let the completion animation finish, even for a fast response.
        loadingHideTimer = setTimeout(() => {
            loadingBar.style.opacity = '0';
            loadingHideTimer = setTimeout(hideLoading, 180);
        }, Math.max(180, 240 - (performance.now() - loadingStarted)));
    }

    // The category list already contains the product rows. A button simply toggles
    // the matching row. Delegation also works after a management Fetch navigation.
    function isCategoryList(url) {
        return url.origin === location.origin && url.pathname === ctx + '/category' &&
            (!url.searchParams.has('view') || url.searchParams.get('view') === 'list');
    }

    function setCategoryOpen(panel, open) {
        const row = panel.previousElementSibling;
        if (!row || row.dataset.categoryId !== panel.dataset.categoryPanel) return;
        panel.hidden = !open;
        row.classList.toggle('table-primary', open);
        for (const button of row.querySelectorAll('button[data-category-toggle]')) {
            button.setAttribute('aria-expanded', String(open));
            button.title = open ? 'Thu gọn danh sách' : 'Xem sản phẩm';
        }
        const icon = row.querySelector('.bi-chevron-up, .bi-chevron-down');
        if (icon) icon.className = open ? 'bi bi-chevron-up text-primary small' : 'bi bi-chevron-down text-muted small';
    }

    function toggleCategory(button) {
        const list = button.closest('tbody[data-category-list]');
        const panel = document.getElementById(button.getAttribute('aria-controls'));
        if (!list || panel?.parentElement !== list || !panel.hasAttribute('data-category-panel')) return;
        if (posting || postUncertain) return;
        cancelPending();

        const row = panel.previousElementSibling;
        const top = row.getBoundingClientRect().top;
        const opening = panel.hidden;
        const previous = list.querySelector('tr[data-category-panel]:not([hidden])');
        if (previous && previous !== panel) setCategoryOpen(previous, false);
        setCategoryOpen(panel, opening);
        if (button.hasAttribute('data-category-close')) {
            row.querySelector('button[data-category-toggle]')?.focus({preventScroll: true});
        }
        main().querySelector('[data-category-error]')?.remove();

        // Keep the selected row in place when the previous panel above it closes.
        const delta = row.getBoundingClientRect().top - top;
        if (delta) {
            const container = main();
            if (container.scrollHeight > container.clientHeight && /auto|scroll/.test(getComputedStyle(container).overflowY)) {
                container.scrollTop += delta;
            } else {
                window.scrollBy({top: delta, behavior: 'instant'});
            }
        }

        // Keep an existing deep link consistent, without navigating or creating history.
        const url = new URL(location.href);
        if (isCategoryList(url) && (url.searchParams.has('categoryId') || url.hash)) {
            url.hash = '';
            if (opening) url.searchParams.set('categoryId', panel.dataset.categoryPanel);
            else url.searchParams.delete('categoryId');
            history.replaceState(history.state, '', url.href);
            renderedUrl = url;
        }
    }

    function alreadyOnCategoryList(link, url) {
        if (!isCategoryList(url) || !link.closest('#management-sidebar') ||
            !isCategoryList(renderedUrl) || !main()?.querySelector('tbody[data-category-list]')) return false;
        // A filtered list still needs the unfiltered data when returning via the menu.
        return !renderedUrl.searchParams.get('keyword') && !url.searchParams.has('keyword') &&
            !url.searchParams.has('categoryId') && !url.hash && allowed(url);
    }

    function cancelPending() {
        if (posting) return; // Never abort a mutation because of another navigation.
        if (pending) pending.abort();
        pending = null;
        main()?.removeAttribute('aria-busy');
        hideLoading();
    }
    function ready() {
        return teamInitialReady && !posting && !postUncertain && allowed(renderedUrl) && inspect(main(), renderedUrl) !== null && !document.querySelector('.modal.show, .offcanvas.show, dialog[open], #reviewModal.show');
    }
    function native(url, restore) {
        if (restore) location.reload();
        else location.assign(url.href);
    }
    function sameShell(next) {
        if (!next.body.classList.contains('oecs-management') ||
            next.body.dataset.oecsContextPath !== ctx || next.body.dataset.oecsManagementAccount !== account) return false;
        const before = sidebarLinks(document), after = sidebarLinks(next);
        return before.length === after.length && before.every((link, i) =>
            link.getAttribute('href') === after[i].getAttribute('href'));
    }
    function syncSidebar(next) {
        const after = sidebarLinks(next);
        sidebarLinks(document).forEach((link, i) => {
            const active = after[i].classList.contains('is-active');
            link.classList.toggle('is-active', active);
            if (active) link.setAttribute('aria-current', 'page');
            else link.removeAttribute('aria-current');
        });
    }

    function canRefreshTeam() {
        return !posting && !postUncertain && !document.hidden &&
            !document.querySelector('dialog[open], .modal.show, main :focus:is(input, textarea, select)') &&
            ![...document.querySelectorAll('#orderAdvanceForm select')].some(el => el.value);
    }
    function teamOrderStates(node) {
        return [...node.querySelectorAll('[data-order-state], [data-order-stock]')]
            .map(el => el.dataset.orderState || el.dataset.orderStock).join(';');
    }
    function restartTeamWatch() {
        clearInterval(teamRefreshTimer); teamRefreshChecks = 0;
        if (!['teamOrders','teamOrderDetail'].includes(teamKind(main(), renderedUrl))) return;
        teamRefreshTimer = setInterval(() => {
            if (++teamRefreshChecks > 20) { clearInterval(teamRefreshTimer); return; }
            if (!pending && ready() && canRefreshTeam()) void navigate(new URL(renderedUrl.href), true, true);
        }, 30000);
    }
    async function navigate(url, restore = false, refresh = false) {
        if (posting || (refresh && !canRefreshTeam())) return;
        cancelPending();
        const controller = new AbortController();
        pending = controller;
        // A fast category navigation should not flash the page-wide progress bar.
        let progressTimer;
        if (!refresh) {
            main()?.setAttribute('aria-busy', 'true');
            if (isCategoryList(url)) {
                progressTimer = setTimeout(() => {
                    if (pending === controller && !controller.signal.aborted) showLoading();
                }, 350);
            } else showLoading();
        }
        try {
            const response = await fetch(url.href, {
                method: 'GET', credentials: 'same-origin', cache: 'no-store',
                headers: { Accept: 'text/html' }, signal: controller.signal
            });
            if (controller.signal.aborted) return;
            if (!response.ok || response.redirected || !response.headers.get('content-type')?.includes('text/html')) {
                if (!refresh) native(url, restore); return;
            }
            const next = new DOMParser().parseFromString(await response.text(), 'text/html');
            if (controller.signal.aborted) return;
            const nextMain = next.querySelector('main.management-main');
            const initializers = inspect(nextMain, url, true);
            if (!sameShell(next) || initializers === null || !ready()) {
                if (!refresh) native(url, restore); return;
            }
            if (refresh && (!canRefreshTeam() || teamOrderStates(nextMain) === teamOrderStates(main()))) return;
            await prepareCharts(initializers);
            await prepareForms(initializers);
            await prepareDetails(initializers);
            await prepareTeamViews(initializers);
            if (controller.signal.aborted) return;
            if (!ready() || (refresh && !canRefreshTeam())) { if (!refresh) native(url, restore); return; }
            // Preserve the existing mobile menu handlers; ask its own close button to close it.
            if (document.getElementById('management-menu-toggle')?.getAttribute('aria-expanded') === 'true') {
                document.getElementById('management-menu-overlay')?.click();
            }
            const dropdown = document.querySelector('.management-account.show');
            if (dropdown && window.bootstrap?.Dropdown) window.bootstrap.Dropdown.getInstance(dropdown)?.hide();
            const replacement = document.importNode(nextMain, true);
            replacement.querySelectorAll('script').forEach(script => script.remove());
            const currentMain = main();
            if (teamReadState) teamStateByUrl.set(renderedUrl.href, teamReadState());
            const saved = restore ? teamStateByUrl.get(url.href) : undefined;
            teamReadState = null;
            const scroll = window.scrollY;
            destroyPageCharts(currentMain);
            destroyPageForms(currentMain);
            window.OECSManagementDetails?.dispose();
            currentMain.replaceChildren(...replacement.childNodes);
            initializers.forEach(kind => initializePage(kind, saved));
            if (!restore && (!isCustomerPage(url) || url.href !== location.href)) {
                history.pushState({ oecsManagement: true }, '', url.href);
            }
            document.title = next.title;
            syncSidebar(next);
            renderedUrl = new URL(url.href);
            if (!refresh) restartTeamWatch();
            window.scrollTo(0, refresh ? scroll : 0);
            if (!refresh) currentMain.scrollTop = 0;
        } catch (error) {
            if (!controller.signal.aborted && !refresh) native(url, restore);
        } finally {
            clearTimeout(progressTimer);
            if (pending === controller) {
                pending = null;
                main()?.removeAttribute('aria-busy');
                if (!refresh && !loadingBar.hidden) finishLoading();
            }
        }
    }


    // Endpoints and action names checked against the supplied Servlet source.
    const postRules = new Map([
        ['/brand', ['create', 'edit', 'delete']],
        ['/category', ['create', 'edit', 'delete', 'saveSpecifications', 'saveRoleMapping', 'removeRoleMapping', 'updateRoleDefinition', 'hardDeleteAttribute']],
        ['/product', ['create', 'edit', 'delete']],
        ['/user', ['create', 'toggleStatus']],
        ['/product-sku', ['create', 'update', 'createVariant', 'delete', 'hardDelete']],
        ['/sku-bulk', ['preview', 'commit', 'clear']],
        ['/sku-images', ['upload', 'setPrimary', 'reorder', 'delete']],
        ['/inventory', ['IN', 'OUT', 'SET']],
        ['/admin/orders', ['confirm', 'nextStep', 'cancel', 'approveCancel', 'rejectCancel']],
        ['/staff/return-exchange', ['approve', 'reject', 'receive', 'qcPass', 'qcFail', 'createRefund']],
        ['/staff/reviews', ['visibility']],
        ['/staff/voucher', ['create', 'update', 'delete']]
    ]);
    function postAllowed(url, data) {
        if (url.origin !== location.origin || url.hash || url.search || !url.pathname.startsWith(ctx + '/')) return false;
        const path = url.pathname.slice(ctx.length);
        if (path === '/staff/refunds') {
            return data.getAll('refundId').length === 1 && /^[1-9]\d{0,18}$/.test(data.get('refundId') || '') &&
                data.getAll('csrfToken').length === 1 && !!data.get('csrfToken') && data.getAll('newStatus').length === 1;
        }
        return data.getAll('action').length === 1 && !!postRules.get(path)?.includes(data.get('action'));
    }
    function resultAllowed(url, target) {
        const path = target.pathname.slice(ctx.length);
        const resultPath = url.pathname.slice(ctx.length);
        if (!allowed(url)) return false;
        if (path === '/admin/orders') return resultPath === '/admin/orders/detail' || resultPath === path;
        if (path === '/sku-images' || path === '/sku-bulk') return resultPath === '/product-sku' || resultPath === path || (path === '/sku-bulk' && resultPath === '/product');
        return resultPath === path;
    }
    function forwardUrl(target, data, sourceUrl) {
        // Only these audited POST handlers forward to the same JSP instead of redirecting.
        const path = target.pathname.slice(ctx.length);
        if (path === '/category' && sourceUrl.pathname === target.pathname) {
            const view = sourceUrl.searchParams.get('view');
            const action = data.get('action');
            if ((view === 'create' && action === 'create') ||
                (view === 'edit' && ['edit', 'saveSpecifications'].includes(action)) ||
                (attributeViews.has(view) && ['saveRoleMapping', 'removeRoleMapping', 'updateRoleDefinition', 'hardDeleteAttribute'].includes(action))) {
                const url = new URL(sourceUrl.href);
                for (const key of ['error','success','specSaved','roleSaved','hardDeleted','definitionOnly']) url.searchParams.delete(key);
                return url;
            }
        }
        if (path === '/sku-bulk' && sourceUrl.pathname === target.pathname && data.get('productId') === sourceUrl.searchParams.get('productId')) return new URL(sourceUrl.href);
        return null;
    }
    function getPostRequest(form, submitter) {
        if (posting || postUncertain || !allowed(renderedUrl) || inspect(main(), renderedUrl) === null ||
            !(form instanceof HTMLFormElement) || !form.closest('main.management-main') ||
            form.method.toLowerCase() !== 'post' || form.hasAttribute('target') ||
            form.closest('[data-management-navigation="false"]') ||
            ['formaction','formmethod','formtarget','formenctype'].some(key => submitter?.hasAttribute(key))) return null;
        // Some handlers use submitter-specific values. FormData preserves successful controls,
        // including repeated SKU IDs, CSRF tokens, and files; do not synthesize missing values.
        const data = new FormData(form, submitter || undefined);
        const target = new URL(form.getAttribute('action') || location.href, location.href);
        if (!postAllowed(target, data)) return null;
        let payload;
        if (form.enctype === 'multipart/form-data') payload = data;
        else if (form.enctype === 'application/x-www-form-urlencoded' && [...data.values()].every(value => typeof value === 'string')) payload = new URLSearchParams(data);
        else return null;
        // Do not replace an active modal unless Bootstrap can close it cleanly.
        if ([...document.querySelectorAll('.modal.show')].some(modal => !window.bootstrap?.Modal?.getInstance(modal))) return null;
        if (document.querySelector('.offcanvas.show')) return null;
        return { target, data, payload };
    }
    function closePostModals() {
        return Promise.all([...document.querySelectorAll('.modal.show')].map(modal => new Promise((resolve, reject) => {
            const instance = window.bootstrap?.Modal?.getInstance(modal);
            if (!instance) { reject(new Error('Modal not available')); return; }
            const done = () => { clearTimeout(timer); resolve(); };
            const timer = setTimeout(() => { modal.removeEventListener('hidden.bs.modal', done); reject(new Error('Modal did not close')); }, 1600);
            modal.addEventListener('hidden.bs.modal', done, { once: true });
            instance.hide();
        })));
    }
    function showPostUncertain(url, status) {
        postUncertain = true;
        const notice = document.createElement('div');
        notice.className = 'alert alert-warning m-3';
        notice.setAttribute('role', 'alert');
        const text = document.createElement('p');
        text.textContent = status
            ? 'Máy chủ trả về HTTP ' + status + '. Chưa thể xác nhận kết quả thao tác. Hãy kiểm tra dữ liệu trước khi gửi lại.'
            : 'Chưa thể xác nhận kết quả thao tác. Dữ liệu có thể đã được lưu. Hãy tải lại để kiểm tra trước khi gửi lại.';
        const link = document.createElement('a');
        link.className = 'btn btn-outline-dark btn-sm';
        link.href = url.href;
        link.dataset.managementNavigation = 'false';
        link.textContent = 'Tải lại và kiểm tra dữ liệu';
        notice.append(text, link);
        // Keep this outside the old form/modal, visible even when a dialog is open.
        const currentMain = main();
        currentMain?.querySelectorAll('dialog[open]').forEach(dialog => dialog.close());
        document.getElementById('reviewModal')?.classList.remove('show');
        currentMain?.prepend(notice);
        notice.scrollIntoView({ block: 'start' });
    }
    async function submitPost(request) {
        cancelPending();
        posting = true;
        const sourceUrl = new URL(renderedUrl.href);
        const currentMain = main();
        currentMain?.setAttribute('aria-busy', 'true');
        if (currentMain) currentMain.inert = true;
        showLoading();
        let resultUrl = sourceUrl;
        let status;
        try {
            // No automatic retry, no abort-on-navigation, no form.submit() fallback.
            const response = await fetch(request.target.href, {
                method: 'POST', credentials: 'same-origin', cache: 'no-store',
                headers: { Accept: 'text/html' }, body: request.payload
            });
            status = response.status;
            const finalUrl = new URL(response.url || request.target.href);
            if (response.redirected && finalUrl.origin === location.origin &&
                [ctx + '/login', ctx + '/home'].includes(finalUrl.pathname)) {
                // Authentication/authorization redirect: navigate by GET only.
                posting = false; location.assign(finalUrl.href); return;
            }
            if (response.redirected && resultAllowed(finalUrl, request.target)) resultUrl = finalUrl;
            else if (!response.redirected) resultUrl = forwardUrl(request.target, request.data, sourceUrl) || sourceUrl;
            if (!response.ok || !response.headers.get('content-type')?.includes('text/html') ||
                (response.redirected ? !resultAllowed(finalUrl, request.target) : !forwardUrl(request.target, request.data, sourceUrl))) throw new Error('Unexpected POST response');
            const next = new DOMParser().parseFromString(await response.text(), 'text/html');
            const nextMain = next.querySelector('main.management-main');
            const initializers = inspect(nextMain, resultUrl, true);
            if (!sameShell(next) || initializers === null) throw new Error('Unsupported result page');
            await prepareCharts(initializers);
            await prepareForms(initializers);
            await prepareDetails(initializers);
            await prepareTeamViews(initializers);
            const replacement = document.importNode(nextMain, true);
            replacement.querySelectorAll('script').forEach(script => script.remove());
            await closePostModals();
            if (teamReadState) teamStateByUrl.set(renderedUrl.href, teamReadState());
            teamReadState = null;
            destroyPageCharts(currentMain);
            destroyPageForms(currentMain);
            window.OECSManagementDetails?.dispose();
            currentMain.replaceChildren(...replacement.childNodes);
            currentMain.inert = false;
            initializers.forEach(kind => initializePage(kind));
            // History always records a GET URL, never a POST body.
            if (resultUrl.href !== location.href) history.pushState({ oecsManagement: true }, '', resultUrl.href);
            document.title = next.title;
            syncSidebar(next);
            renderedUrl = new URL(resultUrl.href);
            restartTeamWatch();
            window.scrollTo(0, 0);
            currentMain.scrollTop = 0;
        } catch (error) {
            console.error('Management POST: check result before retrying', error);
            await closePostModals().catch(() => {});
            showPostUncertain(resultUrl, status && status >= 400 ? status : null);
        } finally {
            posting = false;
            if (main()) { main().inert = false; main().removeAttribute('aria-busy'); }
            finishLoading();
        }
    }
    // Used only by the audited return approval modal after its existing confirmation.
    window.OECSManagementSubmitConfirmed = form => {
        if (posting || postUncertain) return true;
        const request = getPostRequest(form, null);
        if (!request) return false;
        void submitPost(request);
        return true;
    };
    // Window bubble listener runs after inline onsubmit and existing validation listeners.
    window.addEventListener('submit', event => {
        if (event.defaultPrevented || event.target?.method?.toLowerCase() !== 'post') return;
        if (posting || postUncertain) { event.preventDefault(); return; }
        let request;
        try { request = getPostRequest(event.target, event.submitter); }
        catch (error) { console.warn('Unsupported form; native submission retained', error); return; }
        if (!request) return;
        event.preventDefault();
        void submitPost(request);
    });
    // Block competing actions during the mutation, even if a form has its own handlers.
    document.addEventListener('submit', event => {
        if (posting || (postUncertain && event.target?.method?.toLowerCase() === 'post')) {
            event.preventDefault(); event.stopImmediatePropagation();
        }
    }, true);
    document.addEventListener('click', event => {
        if (posting && event.target.closest?.('a[href], button, input[type="submit"], input[type="image"]')) {
            event.preventDefault(); event.stopImmediatePropagation();
        }
    }, true);
    window.addEventListener('beforeunload', event => {
        if (posting) { event.preventDefault(); event.returnValue = ''; }
    });

    window.OECSManagementCancelPending = cancelPending;
    window.OECSManagementNavigate = href => {
        const url = new URL(href, location.href);
        if (!ready() || !allowed(url)) return false;
        if (url.href !== location.href) navigate(url);
        else cancelPending();
        return true;
    };

    document.addEventListener('click', event => {
        if (event.defaultPrevented || event.button !== 0 || event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return;
        const button = event.target.closest?.('button[data-category-toggle], button[data-category-close]');
        if (button && button.closest('main.management-main')) {
            event.preventDefault();
            toggleCategory(button);
            return;
        }
        const link = event.target.closest?.('a[href]');
        if (!link || link.hasAttribute('target') || link.hasAttribute('download') ||
            link.hasAttribute('onclick') || link.hasAttribute('data-bs-toggle') ||
            link.hasAttribute('data-turbo-method') || link.closest('[data-management-navigation="false"], [contenteditable="true"]')) return;
        const url = new URL(link.href, location.href);
        if (alreadyOnCategoryList(link, url)) {
            event.preventDefault();
            cancelPending();
            if (document.getElementById('management-menu-toggle')?.getAttribute('aria-expanded') === 'true') {
                document.getElementById('management-menu-overlay')?.click();
            }
            return;
        }
        if (!ready() || !allowed(url) || (url.href === location.href && !isCustomerPage(url))) {
            if (url.origin === location.origin && !url.hash) cancelPending();
            return;
        }
        event.preventDefault();
        navigate(url);
    });

    document.addEventListener('submit', event => {
        const form = event.target;
        if (event.defaultPrevented || !(form instanceof HTMLFormElement)) return;
        if (!ready() || !form.closest('main.management-main') || form.method.toLowerCase() !== 'get' ||
            form.hasAttribute('target') || form.hasAttribute('onsubmit') || form.closest('[data-management-navigation="false"]') ||
            event.submitter?.hasAttribute('formaction') || event.submitter?.hasAttribute('formmethod') || event.submitter?.hasAttribute('formtarget')) {
            cancelPending(); return;
        }
        const url = new URL(form.getAttribute('action') || location.href, location.href);
        const data = new FormData(form, event.submitter || undefined);
        if ([...data.values()].some(value => typeof value !== 'string')) return;
        url.search = new URLSearchParams(data).toString();
        if (!allowed(url)) { cancelPending(); return; }
        event.preventDefault();
        navigate(url);
    });

    window.addEventListener('popstate', () => {
        if (posting) { if (location.href !== renderedUrl.href) history.pushState({ oecsManagement: true }, '', renderedUrl.href); return; }
        const url = new URL(location.href);
        if (url.href === renderedUrl.href) { cancelPending(); return; }
        if (url.pathname === renderedUrl.pathname && url.search === renderedUrl.search && url.hash) return;
        if (!ready() || !allowed(url)) { cancelPending(); location.reload(); return; }
        navigate(url, true);
    });
    window.addEventListener('pagehide', () => {cancelPending(); clearInterval(teamRefreshTimer);});
    window.addEventListener('pageshow', event => {if (event.persisted) restartTeamWatch();});
    const initialKind = teamKind(main(), renderedUrl);
    if (initialKind) {
        teamInitialReady = false;
        const initialMain = main();
        prepareTeamViews([initialKind]).then(() => {
            if (main() === initialMain) initializePage(initialKind);
            teamInitialReady = true;
            restartTeamWatch();
        }).catch(error => {
            console.error('Cannot initialize team order view', error);
            // Keep native links usable. Do not enable unaudited async mutation.
            teamInitialReady = false;
        });
    } else if (main()?.querySelector('[data-order-page="home"]')) {
        import(ctx + '/assets/js/home.js').then(module => module.home(new AbortController().signal)).catch(console.error);
    }
})();
