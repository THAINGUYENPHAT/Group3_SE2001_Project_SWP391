(() => {
    const toggle = document.getElementById('management-menu-toggle');
    const overlay = document.getElementById('management-menu-overlay');
    if (!toggle || !overlay) return;
    const setOpen = open => {
        document.body.classList.toggle('sidebar-open', open);
        toggle.setAttribute('aria-expanded', String(open));
    };
    toggle.addEventListener('click', () => setOpen(!document.body.classList.contains('sidebar-open')));
    overlay.addEventListener('click', () => setOpen(false));
    document.addEventListener('keydown', event => { if (event.key === 'Escape') setOpen(false); });
    window.addEventListener('resize', () => { if (window.innerWidth >= 768) setOpen(false); });
})();

(() => {
    if (!document.body.classList.contains('oecs-management')) return;
    const initialized = new WeakSet();
    const keywordControllers = new WeakMap();
    const normalize = value => value.toLocaleLowerCase('vi').normalize('NFD').replace(/[\u0300-\u036f]/g, '').replace(/đ/g, 'd');

    function initializeKeyword(scope, input) {
        keywordControllers.get(scope)?.();
        const rows = [...document.querySelectorAll('[data-filter-row="' + input.dataset.localSearch + '"]')];
        if (!rows.length) return;
        const empty = document.createElement('tr');
        const cell = document.createElement('td');
        cell.colSpan = rows[0].cells.length;
        cell.className = 'text-center text-muted py-5';
        cell.textContent = 'Không tìm thấy kết quả phù hợp.';
        empty.append(cell);
        rows[0].parentElement.append(empty);
        const searchable = rows.map(row => normalize(row.dataset.filterText ?? [...row.cells].slice(0, -1).map(cell => cell.textContent).join(' ')));
        function apply() {
            const term = normalize(input.value.trim());
            let count = 0;
            rows.forEach((row, index) => { row.hidden = !searchable[index].includes(term); if (!row.hidden) count++; });
            empty.hidden = count > 0;
        }
        scope.addEventListener('management:filter', apply);
        keywordControllers.set(scope, () => scope.removeEventListener('management:filter', apply));
        apply();
    }

    function initializeReturns(scope) {
        const input = scope.querySelector('input[type="search"]');
        const status = scope.querySelector('#filterStatus');
        const rows = [...document.querySelectorAll('.request-row')];
        const result = document.getElementById('filterResult');
        const empty = document.getElementById('noFilterResult');
        function apply() {
            const term = normalize(input.value.trim());
            const selected = status.value;
            let count = 0;
            for (const row of rows) {
                const matches = normalize(row.cells[2].textContent).includes(term)
                    && (!selected || row.dataset.status === selected);
                row.hidden = !matches;
                if (matches) count++;
            }
            if (result) result.textContent = 'Hiển thị ' + count + ' / ' + rows.length + ' yêu cầu';
            if (empty) empty.style.display = rows.length > 0 && count === 0 ? '' : 'none';
        }
        scope.addEventListener('management:filter', apply);
        scope.querySelector('#resetFilters')?.addEventListener('click', () => {
            input.value = status.value = '';
            apply();
            input.focus();
        });
        apply();
    }

    function initializeFilters(refresh = false) {
        for (const select of document.querySelectorAll('.management-filters select')) {
            if (initialized.has(select) && !refresh) continue;
            initialized.add(select);
            const selected = select.value;
            const rows = select.dataset.statusRows;
            const states = rows ? new Set([...document.querySelectorAll(rows)].map(row => row.dataset.status)) : null;
            for (const option of [...select.options]) {
                if (!option.value || option.value.toLowerCase() === 'all' || option.value === selected || option.hasAttribute('data-filter-keep')) continue;
                if ((states && !states.has(option.value)) || (option.hasAttribute('data-option-count') && Number(option.dataset.optionCount) === 0)) option.remove();
            }
        }
        for (const scope of document.querySelectorAll('.management-filters')) {
            const existing = initialized.has(scope);
            if (existing && !refresh) continue;
            initialized.add(scope);
            const input = scope.querySelector('input[type="search"]');
            if (!input) continue;
            if (scope.dataset.filterLocal === 'returns' && !existing) initializeReturns(scope);
            else if (input.dataset.localSearch) initializeKeyword(scope, input);
        }
    }
    document.addEventListener('click', event => {
        const button = event.target.closest('[data-filter-apply], [data-filter-reset]');
        const scope = button?.closest('.management-filters');
        if (!scope) return;
        if (button.hasAttribute('data-filter-reset')) scope.querySelector('input[type="search"]').value = '';
        scope.dispatchEvent(new CustomEvent('management:filter'));
    });
    document.addEventListener('keydown', event => {
        if (event.key !== 'Enter' || event.isComposing || !event.target.matches('input[type="search"]')) return;
        const scope = event.target.closest('.management-filters');
        if (!scope || scope.tagName === 'FORM') return;
        const button = scope.querySelector('[data-filter-apply]');
        if (button) { event.preventDefault(); button.click(); }
    });
    window.OECSManagementFilters = initializeFilters;
    window.OECSManagementFilters.normalize = normalize;
    if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', initializeFilters, {once: true});
    else initializeFilters();
})();
