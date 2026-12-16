// Storefront integration: team view modules + opt-in Turbo. Checkout is a separate shell.
import { initStoreHeader } from './store-header.js?v=2';
import { cart, customerDetail } from './order-views.js?v=2';
import { home } from './home.js';

let turbo = null;
let lifecycle = null;
let mountedBody = null;
let observer = null;
let busy = false;
let refreshCount = 0;
let refreshing = false;
const ctx = document.body.dataset.oecsContextPath;
const storePaths = new Set(['/', '/home', '/guide', '/shop', '/cart', '/my-orders', '/my-orders/detail', '/return-exchange', '/profile', '/review'].map(path => ctx + path));
function pilot() {
    return document.body.dataset.oecsStorePilot === 'true' && storePaths.has(location.pathname);
}
function allowed(url) {
    if (url.origin !== location.origin || !storePaths.has(url.pathname) || url.hash) return false;
    const path = url.pathname.slice(ctx.length);
    const params = url.searchParams;
    const only = (...keys) => [...params.keys()].every(key => keys.includes(key));
    const id = key => params.getAll(key).length === 1 && /^[1-9]\d*$/.test(params.get(key));
    if (path === '/shop') return params.getAll('action').length <= 1 && (!params.has('action') || params.get('action') === 'detail');
    if (path === '/my-orders') return only('status', 'q', 'page');
    if (path === '/my-orders/detail') return only('id') && id('id');
    if (path === '/review') {
        const view = params.get('view');
        if (params.getAll('view').length > 1) return false;
        if (!view || view === 'create') return only('view', 'orderItemId') && id('orderItemId');
        return ['edit', 'delete'].includes(view) && only('view', 'id') && id('id');
    }
    if (path === '/return-exchange') {
        const view = params.get('view');
        if (params.getAll('view').length > 1) return false;
        if (view === 'list') return only('view');
        if (view === 'detail') return only('view', 'id') && id('id');
        return (!view || view === 'create') && only('view', 'orderId') && id('orderId');
    }
    return !url.search;
}
function enableLink(link) {
    if (!turbo || !pilot() || link.hasAttribute('download') || link.hasAttribute('target') ||
        link.hasAttribute('onclick') || link.hasAttribute('data-bs-toggle') || link.hasAttribute('data-turbo') ||
        link.hasAttribute('data-turbo-method') || link.hasAttribute('data-turbo-frame') || link.closest('[contenteditable="true"]')) return;
    const url = new URL(link.href, location.href);
    if (allowed(url) && url.href !== location.href) link.setAttribute('data-turbo', 'true');
}
function optIn() {
    if (!turbo || !pilot()) return;
    document.querySelectorAll('a[href]').forEach(enableLink);
    for (const form of document.querySelectorAll('form')) {
        if (form.hasAttribute('target') || form.hasAttribute('data-turbo')) continue;
        const url = new URL(form.getAttribute('action') || location.href, location.href);
        if (url.origin !== location.origin || url.hash || url.search) continue;
        const path = url.pathname.slice(ctx.length);
        const method = form.method.toLowerCase();
        if (method === 'get' && ((path === '/shop' && (form.id === 'catalogFilterForm' || form === document.getElementById('headerSearchInput')?.form)) || (path === '/my-orders' && location.pathname === url.pathname))) {
            form.setAttribute('data-turbo', 'true');
        }
        // Quantity remains AJAX; checkout selection and Buy Now cross the layout boundary natively.
        if (method === 'post' && path === '/cart') {
            const field = form.elements.namedItem('action');
            if ((form.id === 'addToCartForm' && form.dataset.canBuy === 'true' && field?.value === 'add') ||
                (form.closest('.cart-page') && ['remove', 'clear', 'removeSelected'].includes(field?.value))) {
                form.setAttribute('data-turbo', 'true');
            }
        }
    }
    observer?.disconnect();
    const suggestions = document.getElementById('searchSuggestions');
    if (suggestions) {
        observer = new MutationObserver(() => suggestions.querySelectorAll('a[href]').forEach(enableLink));
        observer.observe(suggestions, {childList: true, subtree: true});
    }
}
function cleanup() {
    lifecycle?.abort(); lifecycle = null;
    observer?.disconnect(); observer = null;
    mountedBody = null;
    document.querySelectorAll('dialog[open]').forEach(dialog => dialog.close());
}
function orderStates(root) {
    return [...root.querySelectorAll('[data-order-state]')].map(el => el.dataset.orderState).join(';');
}
// Preserve team's bounded order monitoring. Refresh only on a changed server state,
// and never interrupt editing, an open dialog, or another navigation/submission.
function watchOrders(marker, signal) {
    if (!['orders', 'detail'].includes(marker?.dataset.orderPage) || !marker.dataset.account) return;
    refreshCount = 0;
    const canRefresh = () => !!turbo && !signal.aborted && !busy && !document.hidden &&
        !document.querySelector('dialog[open], .modal.show, main :focus:is(input, textarea, select)') &&
        ![...document.querySelectorAll('#my-orders input[type=search]')].some(el => el.value !== el.defaultValue);
    const refresh = async () => {
        if (!canRefresh() || refreshing || refreshCount >= 20) return;
        refreshing = true; refreshCount++;
        const url = location.href;
        try {
            const response = await fetch(url, {signal, credentials:'same-origin', cache:'no-store', headers:{'X-OECS-Layout':'store','X-OECS-Refresh':'1',Accept:'text/html'}});
            if (!response.ok || response.redirected || !response.headers.get('content-type')?.includes('text/html')) return;
            const next = new DOMParser().parseFromString(await response.text(), 'text/html');
            const nextMarker = next.querySelector('[data-order-page]');
            if (canRefresh() && location.href === url && nextMarker?.dataset.account === marker.dataset.account &&
                nextMarker.dataset.orderPage === marker.dataset.orderPage && orderStates(next) !== orderStates(document)) {
                turbo.visit(url, {action:'replace'});
            }
        } catch (error) {
            if (!signal.aborted) console.debug('Order refresh deferred', error);
        } finally { refreshing = false; }
    };
    const timer = setInterval(() => { if (refreshCount >= 20) clearInterval(timer); else void refresh(); }, 30000);
    document.addEventListener('visibilitychange', refresh, {signal});
    signal.addEventListener('abort', () => clearInterval(timer), {once:true});
}
function mount() {
    if (document.body.classList.contains('oecs-management') || ctx === undefined || document.body.dataset.oecsContextPath !== ctx) return;
    if (mountedBody === document.body) { optIn(); return; }
    cleanup();
    mountedBody = document.body;
    lifecycle = new AbortController();
    const {signal} = lifecycle;
    busy = false;
    const marker = document.querySelector('[data-order-page]');
    if (marker?.dataset.title) document.title = marker.dataset.title + ' · OECS';
    initStoreHeader(ctx, signal, url => {
        if (turbo && pilot() && allowed(url)) turbo.visit(url.href);
        else location.assign(url.href);
    });
    switch (marker?.dataset.orderPage) {
        case 'home': home(signal); break;
        case 'cart': cart(); break;
        case 'detail': customerDetail(); break;
        case 'orders': {
            const filter = document.querySelector('#my-orders select[name=status]');
            filter?.addEventListener('change', () => filter.form.requestSubmit(), {signal});
            break;
        }
    }
    watchOrders(marker, signal);
    optIn();
}
document.addEventListener('turbo:before-render', cleanup);
document.addEventListener('turbo:load', mount);
document.addEventListener('turbo:before-visit', () => { busy = true; });
document.addEventListener('turbo:submit-start', () => { busy = true; });
document.addEventListener('turbo:submit-end', () => { busy = false; });
document.addEventListener('turbo:fetch-request-error', () => { busy = false; });
window.addEventListener('pagehide', cleanup);
window.addEventListener('pageshow', event => { if (event.persisted) mount(); });
mount();
// Local modules still work if the Turbo CDN cannot be reached.
if (pilot()) {
    import('https://cdn.jsdelivr.net/npm/@hotwired/turbo@8.0.18/dist/turbo.es2017-esm.js').then(module => {
        turbo = module;
        turbo.session.drive = false;
        turbo.config.drive.progressBarDelay = 100;
        optIn();
    }).catch(error => console.warn('Turbo unavailable; native navigation retained', error));
}
