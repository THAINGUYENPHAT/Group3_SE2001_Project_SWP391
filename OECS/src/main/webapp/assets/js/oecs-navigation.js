// S04.2 — customer profile and review navigation; profile and review mutations stay native.
import * as Turbo from "https://cdn.jsdelivr.net/npm/@hotwired/turbo@8.0.18/dist/turbo.es2017-esm.js";

Turbo.session.drive = false;
Turbo.config.drive.progressBarDelay = 100;
let suggestionsObserver = null;

function initNavigation() {
    suggestionsObserver?.disconnect();
    suggestionsObserver = null;
    const contextPath = document.body.dataset.oecsContextPath;
    if (contextPath === undefined || document.body.classList.contains('oecs-management')) return;
    const allowed = new Set([contextPath + '/', contextPath + '/home', contextPath + '/guide', contextPath + '/shop', contextPath + '/cart', contextPath + '/checkout', contextPath + '/my-orders', contextPath + '/my-orders/detail', contextPath + '/return-exchange', contextPath + '/profile', contextPath + '/review']);
    if (!allowed.has(location.pathname)) return;

    function isAllowed(url) {
        if (url.origin !== location.origin || !allowed.has(url.pathname) || url.hash) return false;
        const params = url.searchParams;
        const only = (...keys) => [...params.keys()].every(key => keys.includes(key));
        const positiveId = key => params.getAll(key).length === 1 && /^[1-9]\d*$/.test(params.get(key));
        if (url.pathname === contextPath + '/shop') {
            const action = params.get('action');
            return action === null || action === 'detail';
        }
        if (url.pathname === contextPath + '/profile') return !url.search;
        if (url.pathname === contextPath + '/review') {
            const view = params.get('view');
            if (params.getAll('view').length > 1) return false;
            if (view === null || view === 'create' || view === '') {
                return only('view', 'orderItemId') && positiveId('orderItemId');
            }
            if (view === 'edit' || view === 'delete') {
                return only('view', 'id') && positiveId('id');
            }
            return false;
        }
        if (url.pathname === contextPath + '/my-orders') return only('status', 'q', 'page');
        if (url.pathname === contextPath + '/my-orders/detail') return only('id') && positiveId('id');
        if (url.pathname === contextPath + '/return-exchange') {
            const view = params.get('view');
            if (params.getAll('view').length > 1) return false;
            if (view === 'list') return only('view');
            if (view === 'detail') return only('view', 'id') && positiveId('id');
            if (view === null || view === 'create') return only('view', 'orderId') && positiveId('orderId');
            return false; // refundPreview returns JSON, not a page.
        }
        return !url.search;
    }

    function enableLink(link) {
        if (link.hasAttribute('download') || link.hasAttribute('target') ||
            link.hasAttribute('onclick') || link.hasAttribute('data-bs-toggle') ||
            link.hasAttribute('data-turbo') || link.hasAttribute('data-turbo-method') ||
            link.hasAttribute('data-turbo-frame') || link.closest('[contenteditable="true"]')) return;
        const url = new URL(link.href, location.href);
        if (isAllowed(url) && url.href !== location.href) link.setAttribute('data-turbo', 'true');
    }

    document.querySelectorAll('a[href]').forEach(enableLink);

    // Only these two read-only GET forms may use Turbo.
    const forms = [document.getElementById('headerSearchInput')?.form,
                   document.getElementById('catalogFilterForm')];
    for (const form of forms) {
        if (!form || form.hasAttribute('data-turbo') || form.method.toLowerCase() !== 'get' ||
            form.hasAttribute('target')) continue;
        const url = new URL(form.getAttribute('action') || location.href, location.href);
        if (url.origin === location.origin && url.pathname === contextPath + '/shop' && !url.search && !url.hash) {
            form.setAttribute('data-turbo', 'true');
        }
    }

    // Customer order list: search, status filter and pagination are GET only.
    if (location.pathname === contextPath + '/my-orders') {
        for (const form of document.querySelectorAll('form')) {
            if (form.method.toLowerCase() !== 'get' || form.hasAttribute('target') || form.hasAttribute('data-turbo')) continue;
            const url = new URL(form.getAttribute('action') || location.href, location.href);
            if (url.origin === location.origin && url.pathname === contextPath + '/my-orders' && !url.search && !url.hash) {
                form.setAttribute('data-turbo', 'true');
            }
        }
    }

    // Opt in only to the audited cart mutations. Quantity uses existing AJAX;
    // checkout selection is opt-in; login/logout and payments stay native.
    const cartForms = [document.getElementById('addToCartForm'),
                       ...document.querySelectorAll('.cart-page form')];
    for (const form of cartForms) {
        if (!form || form.hasAttribute('data-turbo') || form.method.toLowerCase() !== 'post' ||
            form.hasAttribute('target')) continue;
        const url = new URL(form.getAttribute('action') || location.href, location.href);
        if (url.origin !== location.origin || url.pathname !== contextPath + '/cart' || url.search || url.hash) continue;
        const action = form.elements.namedItem('action')?.value;
        if ((action === 'add' && form.id === 'addToCartForm' && form.dataset.canBuy === 'true') ||
            ((action === 'remove' || action === 'clear') && form.closest('.cart-page')) ||
            (action === 'select' && form.id === 'selectCartForm' && form.closest('.cart-page'))) {
            form.setAttribute('data-turbo', 'true');
        }
    }

    // Checkout JSON address actions and final order placement are not Turbo forms.
    if (location.pathname === contextPath + '/checkout') {
        for (const id of ['voucherForm', 'editorForm']) {
            const form = document.getElementById(id);
            if (!form || form.method.toLowerCase() !== 'post' || form.hasAttribute('target')) continue;
            const url = new URL(form.getAttribute('action'), location.href);
            if (url.origin === location.origin && url.pathname === contextPath + '/checkout' && !url.search && !url.hash) {
                form.setAttribute('data-turbo', 'true');
            }
        }
    }

    // Search suggestions arrive asynchronously after turbo:load.
    const suggestions = document.getElementById('searchSuggestions');
    if (suggestions) {
        suggestionsObserver = new MutationObserver(() => {
            suggestions.querySelectorAll('a[href]').forEach(enableLink);
        });
        suggestionsObserver.observe(suggestions, {childList: true, subtree: true});
    }
}

document.addEventListener('turbo:before-render', () => {
    suggestionsObserver?.disconnect();
    suggestionsObserver = null;
});
document.addEventListener('turbo:load', initNavigation);
initNavigation();
