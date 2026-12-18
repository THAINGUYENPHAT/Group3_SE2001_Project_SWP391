(() => {
    'use strict';
    const states = new WeakMap();
    const active = new Set();
    const contextPath = document.body.dataset.oecsContextPath;
    if (contextPath === undefined) return;

    function context(doc = document, url = new URL(location.href)) {
        if (!doc.body.classList.contains('oecs-management')) return null;
        const main = doc.querySelector('main.management-main');
        const form = main?.querySelector('form.management-filters, form#report-filter, form.dashboard-filter, form[action$="/staff/dashboard"]');
        const root = form?.closest('.management-screen') || (form ? main : null);
        if (!root || !form || form.method.toLowerCase() !== 'get') return null;
        const action = new URL(form.getAttribute('action') || url.href, url);
        const view = form.querySelector('input[type="hidden"][name="view"]')?.value || '';
        return {root, form, action, key: action.pathname + ':' + (form.id || view || 'list')};
    }

    function accepts(ctx, url) {
        if (url.origin !== location.origin || url.pathname !== ctx.action.pathname || url.hash) return false;
        const names = new Set([...ctx.form.elements].map(field => field.name).filter(Boolean));
        names.add('page');
        if ([...url.searchParams.keys()].some(name => !names.has(name))) return false;
        for (const field of ctx.form.querySelectorAll('input[type="hidden"]')) {
            if (!['view', 'productId', 'categoryId'].includes(field.name)) continue;
            if (field.name === 'view' && field.value === 'list' && !url.searchParams.has('view')) continue;
            if (url.searchParams.get(field.name) !== field.value) return false;
        }
        return true;
    }

    function syncControls(before, after) {
        const controls = [...after.querySelectorAll('input, select, textarea')];
        for (const field of before.querySelectorAll('input, select, textarea')) {
            const next = controls.find(candidate => field.id ? candidate.id === field.id :
                candidate.tagName === field.tagName && candidate.name === field.name && candidate.type === field.type &&
                (!['checkbox', 'radio'].includes(field.type) || candidate.value === field.value));
            if (!next) continue;
            if (field.tagName === 'SELECT') field.innerHTML = next.innerHTML;
            field.value = next.value;
            if ('checked' in field) { field.checked = next.checked; field.defaultChecked = next.defaultChecked; }
            if ('defaultValue' in field) field.defaultValue = next.defaultValue;
            field.disabled = next.disabled;
        }
    }

    function updateResults(current, next) {
        syncControls(current.form, next.form);
        const retained = new Set([current.form]);
        const anchors = new Map();
        const targets = new Set();
        let before = current.form, after = next.form;
        while (before !== current.root && after !== next.root) {
            anchors.set(before, after);
            targets.add(after);
            before = before.parentElement;
            after = after.parentElement;
        }
        const compatible = (before, after) =>
            (!anchors.has(before) && !targets.has(after) || anchors.get(before) === after) && before.nodeType === after.nodeType &&
            (before.nodeType !== Node.ELEMENT_NODE ||
                (before.tagName === after.tagName && before.id === after.id));

        function update(before, after) {
            if (retained.has(before)) {
                syncControls(before, after);
                return;
            }
            if (before.isEqualNode(after)) return;
            if (before.nodeType !== Node.ELEMENT_NODE) {
                before.nodeValue = after.nodeValue;
                return;
            }
            [...before.attributes].forEach(attribute => {
                if (!after.hasAttribute(attribute.name)) before.removeAttribute(attribute.name);
            });
            [...after.attributes].forEach(attribute => {
                if (before.getAttribute(attribute.name) !== attribute.value) before.setAttribute(attribute.name, attribute.value);
            });
            const oldChildren = [...before.childNodes].filter(node => node.nodeName !== 'SCRIPT');
            const newChildren = [...after.childNodes].filter(node => node.nodeName !== 'SCRIPT');
            let cursor = 0;
            newChildren.forEach(child => {
                let existing = oldChildren[cursor];
                if (existing && compatible(existing, child)) {
                    update(existing, child);
                    cursor++;
                } else {
                    const position = oldChildren.findIndex((candidate, index) => index > cursor &&
                        candidate.nodeType === Node.ELEMENT_NODE && (anchors.get(candidate) === child || candidate.id && candidate.id === child.id) && compatible(candidate, child));
                    if (position >= 0) {
                        const match = oldChildren.splice(position, 1)[0];
                        before.insertBefore(match, existing || null);
                        oldChildren.splice(cursor, 0, match);
                        update(match, child);
                        cursor++;
                    } else {
                        before.insertBefore(document.importNode(child, true), existing || null);
                    }
                }
            });
            oldChildren.slice(cursor).forEach(child => child.remove());
        }

        update(current.root, next.root);
    }

    function message(root, text) {
        let output = root.querySelector('[data-filter-message]');
        if (!output) {
            output = document.createElement('p');
            output.dataset.filterMessage = '';
            output.className = 'alert alert-warning my-3';
            output.setAttribute('role', 'alert');
            root.prepend(output);
        }
        output.textContent = text;
    }

    async function visit(ctx, url, push = true) {
        if (window.OECSManagementFilterBusy?.()) return;
        const previous = states.get(ctx.root);
        previous?.controller?.abort();
        const controller = new AbortController();
        const state = {controller, url: previous?.url || new URL(location.href)};
        states.set(ctx.root, state);
        active.add(controller);
        ctx.root.setAttribute('aria-busy', 'true');
        try {
            const response = await fetch(url, {method: 'GET', credentials: 'same-origin', cache: 'no-store', signal: controller.signal, headers: {Accept: 'text/html'}});
            if (response.redirected && new URL(response.url).pathname === contextPath + '/login') {
                location.assign(response.url); return;
            }
            if (!response.ok || !response.headers.get('content-type')?.includes('text/html')) throw new Error('Filter response unavailable');
            const nextDoc = new DOMParser().parseFromString(await response.text(), 'text/html');
            const next = context(nextDoc, url);
            const accountKey = 'oecsManagementAccount';
            if (!next || next.key !== ctx.key ||
                nextDoc.body.dataset.oecsContextPath !== contextPath ||
                nextDoc.body.dataset[accountKey] !== document.body.dataset[accountKey]) throw new Error('Filter layout changed');
            const lifecycle = await window.OECSManagementPrepareFilter(nextDoc, url);
            if (controller.signal.aborted || !ctx.root.isConnected) return;
            const focused = document.activeElement;
            lifecycle?.beforeRender();
            ctx.root.querySelector('[data-filter-message]')?.remove();
            next.root.querySelectorAll('script').forEach(script => script.remove());
            updateResults(ctx, next);
            if (push) {
                history.replaceState({...history.state, oecsFilter: ctx.key}, '');
                if (location.href !== url.href) history.pushState({oecsFilter: ctx.key}, '', url);
            }
            state.url = new URL(url);
            document.title = nextDoc.title;
            lifecycle?.afterRender();
            if (focused?.isConnected) focused.focus({preventScroll: true});
        } catch (error) {
            if (!controller.signal.aborted && ctx.root.isConnected) {
                if (!push) history.replaceState({...history.state, oecsFilter: ctx.key}, '', state.url);
                message(ctx.root, 'Không tải được kết quả lọc. Vui lòng thử lại.');
            }
        } finally {
            active.delete(controller);
            if (states.get(ctx.root) === state) ctx.root.removeAttribute('aria-busy');
        }
    }

    document.addEventListener('submit', event => {
        const form = event.target;
        if (!(form instanceof HTMLFormElement)) return;
        if (form.method.toLowerCase() !== 'get') { active.forEach(controller => controller.abort()); return; }
        const ctx = context();
        if (!ctx || !(form === ctx.form || ctx.root.contains(form)) || form.target || form.hasAttribute('onsubmit')) return;
        const url = new URL(form.getAttribute('action') || location.href, location.href);
        url.search = new URLSearchParams(new FormData(form, event.submitter || undefined)).toString();
        if (!accepts(ctx, url)) return;
        event.preventDefault();
        event.stopImmediatePropagation();
        void visit(ctx, url);
    }, true);
    document.addEventListener('click', event => {
        if (event.defaultPrevented || event.button !== 0 || event.metaKey || event.ctrlKey || event.shiftKey || event.altKey) return;
        const link = event.target.closest('a[href]');
        if (!link || link.target || link.hasAttribute('download') || link.hasAttribute('data-bs-toggle')) return;
        const ctx = context();
        if (!ctx || !ctx.root.contains(link)) return;
        const url = new URL(link.href);
        if (!accepts(ctx, url)) return;
        event.preventDefault();
        event.stopImmediatePropagation();
        void visit(ctx, url);
    }, true);
    window.addEventListener('popstate', event => {
        const ctx = context(), url = new URL(location.href);
        if (!ctx || !accepts(ctx, url) || event.state?.oecsFilter !== ctx.key) return;
        event.stopImmediatePropagation();
        void visit(ctx, url, false);
    }, true);
    window.addEventListener('pagehide', () => active.forEach(controller => controller.abort()));
})();
