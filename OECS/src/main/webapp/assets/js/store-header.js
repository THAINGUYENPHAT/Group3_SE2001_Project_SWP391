// The store header survives order navigation, but is removed for the checkout layout.
export function initStoreHeader(contextPath, signal, navigate) {
    initSearch(contextPath, signal);
    initNotifications(contextPath, signal, navigate);
}

function initSearch(contextPath, signal) {
    function escapeHTML(str) {
        if (!str)
            return '';
        return String(str).replace(/[&<>'"]/g, function (tag) {
            const charsToReplace = {
                '&': '&amp;',
                '<': '&lt;',
                '>': '&gt;',
                "'": '&#39;',
                '"': '&quot;'
            };
            return charsToReplace[tag] || tag;
        });
    }

    const searchInput = document.getElementById('headerSearchInput');
    const searchSuggestions = document.getElementById('searchSuggestions');
    if (!searchInput || !searchSuggestions) return;
    let timeoutId = null;
    let revision = 0;
    signal.addEventListener('abort', () => clearTimeout(timeoutId), { once: true });
    function searchNotice(message) {
        const notice = document.createElement('div');
        notice.className = 'suggestion-empty';
        notice.textContent = message;
        searchSuggestions.replaceChildren(notice);
        searchSuggestions.classList.remove('d-none');
    }
    searchInput.form.addEventListener('submit', function (event) {
        if (!searchInput.value.trim()) {
            event.preventDefault();
            searchNotice('Vui lòng nhập từ khóa tìm kiếm.');
            searchInput.focus();
        }
    }, { signal });

    searchInput.addEventListener('input', function () {
        const keyword = this.value.trim();
        const current = ++revision;
        clearTimeout(timeoutId);
        searchSuggestions.classList.add('d-none');

        if (keyword.length < 2) {
            searchSuggestions.classList.add('d-none');
            return;
        }

        timeoutId = setTimeout(() => {
            fetch(`${contextPath}/api/search?q=` + encodeURIComponent(keyword))
                    .then(response => {
                        if (!response.ok) throw new Error(String(response.status));
                        return response.json();
                    })
                    .then(data => {
                        if (current !== revision) return;
                        searchSuggestions.innerHTML = '';

                        if (data.length === 0) {
                            searchSuggestions.innerHTML = '<div class="suggestion-empty">Không tìm thấy sản phẩm nào!</div>';
                        } else {
                            data.forEach(item => {
                                const priceStr = item.price > 0
                                        ? new Intl.NumberFormat('vi-VN').format(item.price) + ' ₫'
                                        : 'Liên hệ';

                                const safeName = escapeHTML(item.name);

                                let imageHtml = '';
                                if (item.imageUrl && item.imageUrl.trim() !== '') {
                                    const safeImgUrl = escapeHTML(item.imageUrl);
                                    imageHtml = `<img src="${contextPath}/${safeImgUrl}" alt="${safeName}" style="width: 100%; height: 100%; object-fit: contain; border-radius: 4px;">`;
                                } else {
                                    imageHtml = `<i class="bi bi-box-seam fs-5 text-secondary"></i>`;
                                }

                                const html = `
                    <a href="${contextPath}/shop?action=detail&id=${item.id}" class="suggestion-item">
                        <div class="suggestion-img d-flex align-items-center justify-content-center bg-light border p-1">
                            ${imageHtml}
                        </div>
                        <div class="suggestion-info">
                            <span class="suggestion-name">${safeName}</span>
                            <span class="suggestion-price">${priceStr}</span>
                        </div>
                    </a>
                    `;
                                searchSuggestions.insertAdjacentHTML('beforeend', html);
                            });
                        }
                        searchSuggestions.classList.remove('d-none');
                    })
                    .catch(err => {
                        if (current !== revision) return;
                        searchNotice(err.message === '400'
                                ? 'Vui lòng nhập từ khóa có chữ hoặc số.'
                                : 'Không thể tải gợi ý. Vui lòng thử lại hoặc nhấn Enter để tìm kiếm.');
                    });
        }, 300);
    });

    document.addEventListener('click', function (e) {
        if (!searchInput.contains(e.target) && !searchSuggestions.contains(e.target)) {
            ++revision;
            clearTimeout(timeoutId);
            searchSuggestions.classList.add('d-none');
        }
    }, { signal });

    document.addEventListener('keydown', function (e) {
        if (e.ctrlKey && e.key === 'k') {
            e.preventDefault();
            searchInput.focus();
        }
    }, { signal });
}

function initNotifications(contextPath, signal, navigate) {
    const bell = document.getElementById('notificationBell');
    const panel = document.getElementById('notificationPanel');
    const badge = document.getElementById('notificationBadge');
    const list = document.getElementById('notificationList');
    const total = document.getElementById('notificationTotal');
    const errorMessage = document.getElementById('notificationError');
    if (!bell || !panel || !badge || !list || !total || !errorMessage) return;

    function showError(error) {
        if (signal.aborted) return;
        errorMessage.textContent = error.message || 'Không tải được thông báo. Vui lòng thử lại.';
        errorMessage.hidden = false;
    }

    async function requestJson(url, options = {}) {
        const response = await fetch(url, {credentials: 'same-origin', signal, ...options});
        signal.throwIfAborted();
        if (response.status === 401 || response.redirected) {
            window.location.href = contextPath + '/login';
            throw new Error('Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.');
        }
        let data;
        try {
            data = await response.json();
        } catch (error) {
            throw new Error('Không tải được thông báo. Vui lòng thử lại.');
        }
        signal.throwIfAborted();
        if (!response.ok) throw new Error(data.error || 'Không xử lý được thông báo. Vui lòng thử lại.');
        return data;
    }

    async function loadCount() {
        const data = await requestJson(contextPath + '/notification?action=count');
        const count = Number(data.count) || 0;
        badge.textContent = count > 99 ? '99+' : String(count);
        badge.hidden = count === 0;
        total.textContent = count > 0 ? count + ' chưa đọc' : '';
    }

    async function loadList() {
        const loading = document.createElement('p');
        loading.className = 'notification-empty';
        loading.textContent = 'Đang tải thông báo...';
        list.replaceChildren(loading);
        let notifications;
        try {
            notifications = await requestJson(contextPath + '/notification?action=list');
        } catch (error) {
            if (!signal.aborted) list.replaceChildren();
            throw error;
        }
        list.replaceChildren();
        if (notifications.length === 0) {
            const empty = document.createElement('p');
            empty.className = 'notification-empty';
            empty.textContent = 'Bạn chưa có thông báo nào.';
            list.appendChild(empty);
            return;
        }
        notifications.forEach(notification => {
            const item = document.createElement('button');
            item.type = 'button';
            item.className = 'notification-item' + (notification.read ? '' : ' unread');
            const title = document.createElement('span');
            title.className = 'notification-item-title';
            title.textContent = notification.title || 'Thông báo';
            const message = document.createElement('span');
            message.className = 'notification-item-message';
            message.textContent = notification.message || '';
            const time = document.createElement('span');
            time.className = 'notification-item-time';
            time.textContent = notification.createdAt || '';
            item.append(title, message, time);

            item.addEventListener('click', async () => {
                if (item.disabled) return;
                item.disabled = true;
                errorMessage.hidden = true;
                try {
                    if (!notification.read) {
                        const result = await requestJson(contextPath + '/notification', {
                            method: 'POST',
                            headers: {
                                'Content-Type': 'application/x-www-form-urlencoded',
                                'X-Requested-With': 'XMLHttpRequest'
                            },
                            body: new URLSearchParams({action: 'read', id: String(notification.id)}).toString()
                        });
                        if (result.success !== true) throw new Error('Chưa đánh dấu được thông báo đã đọc.');
                        notification.read = true;
                        item.classList.remove('unread');
                    }
                    if (notification.orderId != null) {
                        const url = contextPath + '/my-orders/detail?id=' + encodeURIComponent(notification.orderId);
                        if (!navigate) window.location.assign(url);
                        else {
                            panel.hidden = true;
                            bell.setAttribute('aria-expanded', 'false');
                            loadCount().catch(showError);
                            navigate(new URL(url, location.href));
                        }
                    } else {
                        await Promise.all([loadList(), loadCount()]);
                    }
                } catch (error) {
                    showError(error);
                } finally {
                    item.disabled = false;
                }
            }, { signal });
            list.appendChild(item);
        });
    }

    bell.addEventListener('click', async () => {
        const isOpening = panel.hidden;
        panel.hidden = !isOpening;
        bell.setAttribute('aria-expanded', String(isOpening));
        if (isOpening) {
            errorMessage.hidden = true;
            try {
                await Promise.all([loadList(), loadCount()]);
            } catch (error) {
                showError(error);
            }
        }
    }, { signal });
    document.addEventListener('click', event => {
        if (!event.target.closest('.notification-wrapper')) {
            panel.hidden = true;
            bell.setAttribute('aria-expanded', 'false');
        }
    }, { signal });
    loadCount().catch(showError);
}
