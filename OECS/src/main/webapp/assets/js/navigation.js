import { initStoreHeader } from './store-header.js';
import { cart, customerDetail, staffOrders, staffDetail, refundDetail } from './order-views.js?v=2';
import { checkout } from './checkout.js?v=2';
import { home } from './home.js';
import { payment } from './payment.js';
import { orderSuccess } from './order-success.js';

// A shared header can enter the order flow. Only known views can be mounted.
const context = new URL('../../', import.meta.url).pathname.slice(0, -1);
const marker = '[data-order-page]';
const initial = document.querySelector(marker + ', [data-order-entry]')?.dataset || {};
if (initial.layout !== 'checkout') throw new Error('Checkout navigation loaded outside its layout');
const management = initial.layout === 'management';
const paths = ['/checkout', '/payment', '/order-success'];
const routes = new Set(paths.map(path => context + path));
const pathOf = url => url.pathname.replace(/;jsessionid=[^/;]+$/i, '');
function supports(url) {
    if (!initial.account || url.origin !== location.origin) return false;
    const path = pathOf(url);
    return routes.has(path);
}

let layout = initial.layout;
let shell = new AbortController();
let view = new AbortController();
let pending;
let submitting = false;
let readViewState;
let serial = 0;
const newEntry = () => performance.timeOrigin + ':' + serial++;
const firstEntry = newEntry();
let entry = firstEntry;
const positions = new Map();
const detailOf = { detail: 'orders', 'staff-detail': 'staff-orders', 'refund-detail': 'refunds' };
let currentPage = initial.orderPage;
let currentURL = location.href;
const progress = document.createElement('div');
progress.setAttribute('role', 'progressbar');
progress.setAttribute('aria-label', 'Đang tải nội dung');
Object.assign(progress.style, {position:'fixed', top:'0', left:'0', height:'3px', width:'0%', background:'#0076ff', zIndex:'2147483647', pointerEvents:'none', transition:'width 180ms ease-out, opacity 180ms ease-out', display:'none'});
document.body.append(progress);
let progressTimer, progressHide, progressValue, progressStarted;
function startProgress() {
    clearInterval(progressTimer); clearTimeout(progressHide);
    progressStarted = performance.now(); progressValue = 12;
    progress.style.display = 'block'; progress.style.opacity = '1'; progress.style.width = '12%';
    progressTimer = setInterval(() => { progressValue = Math.min(92, progressValue + (100-progressValue)*.12); progress.style.width = progressValue+'%'; },180);
}
function finishProgress() {
    clearInterval(progressTimer); clearTimeout(progressHide);
    if (progress.style.display === 'none') return;
    progress.style.width = '100%';
    progressHide = setTimeout(() => {progress.style.opacity = '0'; progressHide = setTimeout(() => {progress.style.display='none';},180);}, Math.max(180,240-(performance.now()-progressStarted)));
}

// Don't interrupt searches, SKU assignment or cancellation while the user is editing.
function canRefresh() {
    return !document.hidden && !document.querySelector('dialog[open], .modal.show, main :focus:is(input, textarea, select)')
        && ![...document.querySelectorAll('#my-orders input[type=search]')].some(el => el.value !== el.defaultValue)
        && ![...document.querySelectorAll('#orderAdvanceForm select')].some(el => el.value);
}

function orderStates(root) {
    return [...root.querySelectorAll('[data-order-state]')].map(el => el.dataset.orderState).join(';');
}

function watchOrders(signal) {
    const refresh = () => {
        if (!pending && canRefresh()) navigate(new URL(location.href), { refresh: true });
    };
    document.addEventListener('visibilitychange', refresh, { signal });
    // Limit polling so an idle tab won't keep the session alive indefinitely.
    let checks = 0;
    const timer = setInterval(() => {
        if (++checks >= 20) clearInterval(timer);
        refresh();
    }, 30000);
    signal.addEventListener('abort', () => clearInterval(timer), { once: true });
}

function mount(page, saved) {
    currentPage = page;
    currentURL = location.href;
    readViewState = null;
    if (!page) return;
    document.querySelector('main')?.classList.remove('home-main');
    switch (page) {
        case 'home': home(view.signal); break;
        case 'cart': readViewState = cart(saved); break;
        case 'orders': {
            const filter = document.querySelector('#my-orders select[name=status]');
            filter?.addEventListener('change', () => filter.form.requestSubmit());
            break;
        }
        case 'detail': customerDetail(); break;
        case 'checkout': readViewState = checkout(view.signal, saved); break;
        case 'payment': payment(view.signal); break;
        case 'order-success': orderSuccess(view.signal); break;
        case 'staff-orders': readViewState = staffOrders(saved); break;
        case 'staff-detail': staffDetail(); break;
        case 'refund-detail': refundDetail(); break;
    }
    if (['orders', 'detail', 'staff-orders', 'staff-detail'].includes(page)) watchOrders(view.signal);
    const backLink = document.querySelector('[data-order-back]');
    if (backLink && history.state?.orderList && supports(new URL(history.state.orderList))) {
        backLink.href = history.state.orderList;
    }
    if (management && page !== 'home') {
        const active = page === 'staff-detail' ? context + '/admin/orders' : pathOf(location);
        for (const link of document.querySelectorAll('#management-sidebar a')) {
            link.classList.toggle('is-active', pathOf(link) === active);
        }
        document.body.classList.remove('sidebar-open');
        document.getElementById('management-menu-toggle')?.setAttribute('aria-expanded', 'false');
    }
}

// Checkout uses a different header and CSS from the store. Stage its styles
// before changing the visible layout. Never evaluate scripts from fetched HTML.
async function prepareLayout(doc, signal) {
    const oldLinks = [...document.head.querySelectorAll('link[rel=stylesheet]')];
    const added = [];
    const ready = [];
    const discard = () => added.forEach(link => link.remove());
    signal.addEventListener('abort', discard, { once: true });
    try {
        for (const item of doc.head.querySelectorAll('link[rel=stylesheet]')) {
            const link = document.createElement('link');
            link.rel = 'stylesheet';
            link.media = 'not all';
            link.href = item.href;
            if (new URL(link.href).origin === location.origin) {
                ready.push(new Promise((resolve, reject) => {
                    link.onload = resolve;
                    link.onerror = reject;
                    signal.addEventListener('abort', reject, { once: true });
                }));
            }
            added.push(link);
            document.head.append(link);
        }
        if (layout === 'checkout' && !window.bootstrap && doc.querySelector('main.page-main')) {
            ready.push(import('./bootstrap.bundle.js'));
        }
        await Promise.all(ready);
        return () => {
            signal.removeEventListener('abort', discard);
            oldLinks.forEach(link => link.remove());
            added.forEach(link => link.media = 'all');
        };
    } catch (error) {
        discard();
        throw error;
    }
}

async function navigate(url, { back = false, body = null, refresh = false } = {}) {
    if (submitting && !back) return;
    if (!refresh) {
        window.dispatchEvent(new Event('oecs:navigate'));
        history.scrollRestoration = 'manual';
    }
    pending?.abort();
    const request = new AbortController();
    const { signal } = request;
    pending = request;
    submitting = !!body;
    const main = document.querySelector('main');
    if (!refresh) { main.setAttribute('aria-busy', 'true'); startProgress(); }
    const timeout = setTimeout(() => request.abort('timeout'), 15000);
    let destination = url;
    try {
        const response = await fetch(url, {
            method: body ? 'POST' : 'GET', body, signal, cache: 'no-store', mode: 'same-origin',
            headers: { 'X-OECS-Layout': layout, Accept: 'text/html',
                ...(refresh ? { 'X-OECS-Refresh': '1' } : {}) }
        });
        if (response.redirected) destination = new URL(response.url);
        if (response.redirected && response.ok && destination.origin === location.origin && !supports(destination)) {
            location.assign(destination.href);
            return;
        }
        if (!response.ok || !supports(destination) || !response.headers.get('content-type')?.includes('text/html')) {
            throw new Error('Expected an order page');
        }
        const doc = new DOMParser().parseFromString(await response.text(), 'text/html');
        const next = doc.querySelector(marker)?.dataset;
        const content = doc.querySelector('main');
        if (!next || !content || next.account !== initial.account || (next.layout === 'management') !== management) {
            throw new Error('Session or page changed');
        }
        if (refresh && (response.redirected || !canRefresh() || next.orderPage !== currentPage
                || orderStates(content) === orderStates(main))) return;
        doc.querySelectorAll('script').forEach(script => script.remove());
        const changeLayout = layout !== next.layout ||
            (layout === 'checkout' && document.querySelector(marker).dataset.orderPage !== next.orderPage);
        const applyStyles = changeLayout ? await prepareLayout(doc, signal) : null;
        if (signal.aborted) return;

        // Re-fetch HTML on Back/Forward. Only scroll and local UI choices are retained,
        // never stale orders, payment deadlines or one-time tokens.
        positions.set(entry, { top: scrollY, state: readViewState?.() });
        if (back) {
            entry = history.state.orderEntry;
            if (response.redirected) history.replaceState({ orderEntry: entry }, '', destination);
        } else if (destination.href !== location.href) {
            const state = {};
            if (detailOf[next.orderPage] && detailOf[next.orderPage] === currentPage) {
                state.orderList = currentURL;
            }
            entry = newEntry();
            // A payment return URL must never be revisited to reconstruct an order screen.
            if (document.querySelector('.payment-result')) history.replaceState({ orderEntry: entry }, '', destination);
            else history.pushState({ ...state, orderEntry: entry }, '', destination);
        }
        const saved = back || refresh || (body && next.orderPage === 'cart' && currentPage === 'cart')
            ? positions.get(entry) : null;
        view.abort();
        view = new AbortController();
        if (changeLayout) {
            shell.abort();
            shell = new AbortController();
            applyStyles();
            document.body.replaceChildren(...doc.body.childNodes);
            document.body.append(progress);
            layout = next.layout;
            if (layout === 'store') initStoreHeader(context, shell.signal, navigate);
        } else if (layout === 'checkout') {
            // Refresh the checkout summary and its dialogs together after a voucher change.
            document.querySelectorAll('body > dialog, body > #copyStatus').forEach(node => node.remove());
            main.replaceWith(content);
            document.body.append(...doc.querySelectorAll('body > dialog, body > #copyStatus'));
        } else {
            main.replaceChildren(...content.childNodes);
        }
        document.title = next.title ? next.title + ' · OECS' : doc.title;
        mount(next.orderPage, saved?.state);
        const heading = document.querySelector('main h1, main h2') || document.querySelector('main');
        heading.tabIndex = -1;
        if (!refresh && !document.querySelector('dialog[open]')) heading.focus({ preventScroll: true });
        const restoreTop = saved?.top ?? (body && next.orderPage === 'checkout' && !changeLayout
            ? positions.get(entry)?.top : 0);
        window.scrollTo({ top: restoreTop ?? 0, behavior: 'instant' });
    } catch (error) {
        if (pending !== request || refresh) return;
        // Do not replay a POST, even if its response was lost.
        if (body && !responseWasLogin(destination)) {
            const placed = body.get('action') === 'placeOrder';
            window.alert(placed ? 'Chưa xác nhận được kết quả đặt hàng. Hãy kiểm tra lịch sử mua hàng trước khi đặt lại.'
                : 'Chưa xác nhận được kết quả. Hãy kiểm tra dữ liệu sau khi tải lại trang.');
            location.replace(placed ? context + '/my-orders' : location.href);
        } else if (back || destination.href === location.href) {
            location.replace(destination);
        } else {
            location.assign(destination);
        }
    } finally {
        clearTimeout(timeout);
        if (pending === request) {
            pending = null;
            submitting = false;
            main.removeAttribute('aria-busy');
            document.querySelector('main')?.removeAttribute('aria-busy');
            if (!refresh) finishProgress();
        }
    }
}

if (layout === 'store') initStoreHeader(context, shell.signal, navigate);
if (initial.title) document.title = initial.title + ' · OECS';
if (initial.account) {
    history.replaceState({ ...history.state, orderEntry: entry }, '', location.href);
    if (initial.orderPage) history.scrollRestoration = 'manual';
}
mount(initial.orderPage);
function responseWasLogin(url) {
    return url.origin === location.origin && url.pathname === context + '/login';
}

window.addEventListener('popstate', event => {
    const url = new URL(location.href);
    if (!initial.account) return;
    if (event.state?.orderEntry === entry) {
        // Rapid Back then Forward can return before the first GET completes.
        if (pending && !submitting) {
            pending.abort();
            pending = null;
            document.querySelector('main')?.removeAttribute('aria-busy');
            finishProgress();
        }
        return;
    }
    if (!supports(url) || !event.state?.orderEntry) {
        if (currentPage && currentURL.split('#')[0] !== url.href.split('#')[0]) location.replace(url);
        return;
    }
    navigate(url, { back: true });
});

document.addEventListener('click', event => {
    const link = event.target.closest('a[href]');
    if (!link || event.defaultPrevented || event.button !== 0 || event.metaKey || event.ctrlKey
            || event.shiftKey || event.altKey || link.hasAttribute('download')
            || (link.target && link.target !== '_self') || link.getAttribute('href').startsWith('#')) return;
    const url = new URL(link.href);
    if (!supports(url)) return;
    event.preventDefault();
    if (link.hasAttribute('data-order-back') && history.state?.orderList === url.href
            && entry !== firstEntry) {
        history.back();
        return;
    }
    navigate(url);
});

document.addEventListener('submit', event => {
    const form = event.target;
    if (!initial.account || event.defaultPrevented || form.target || form.method === 'dialog'
            || form.enctype !== 'application/x-www-form-urlencoded') return;
    const url = new URL(form.getAttribute('action') || location.href, location.href);
    if (url.origin !== location.origin) return;
    const localPost = form.method === 'post' && (
        (!management && pathOf(url) === context + '/cart' && form.matches('.cart-page form, #addToCartForm'))
        || (form.matches('#orderForm') && form.elements.paymentMethod.value === 'COD')
        || (form.matches('#payment-form') && ['cod', 'cancel'].includes(event.submitter?.value))
        || (currentPage && form.matches('#voucherForm, #editorForm, #cancelModal form, #orderAdvanceForm, #cancelDialog form, #refundStatusForm'))
    );
    if (submitting) {
        event.preventDefault();
        return;
    }
    // Keep gateway submission and forms outside this flow under browser control.
    if (!localPost && !(form.method === 'get' && supports(url))) {
        pending?.abort();
        pending = null;
        return;
    }
    const fields = new URLSearchParams(new FormData(form));
    const button = event.submitter;
    if (button?.name) fields.append(button.name, button.value);
    event.preventDefault();
    if (localPost) {
        navigate(url, { body: fields });
    } else {
        url.search = fields;
        navigate(url);
    }
});
