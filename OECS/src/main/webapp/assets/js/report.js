(() => {
    const charts = window.OECSManagementCharts ||= {};
    charts.report = function initReportChart() {
    const table = document.getElementById('report-revenue-data');
    const canvas = document.getElementById('report-revenue-chart');
    if (!table || !canvas || typeof Chart === 'undefined' || Chart.getChart(canvas)) return;

    const rows = Array.from(table.querySelectorAll('tbody tr[data-date]')).map(row => ({
        date: row.dataset.date, gross: Number(row.dataset.gross),
        refund: Number(row.dataset.refund), net: Number(row.dataset.net)
    }));
    if (!rows.length) return;
    const shell = document.getElementById('report-chart-shell');
    const fallback = document.getElementById('report-chart-fallback');
    const buttons = document.querySelectorAll('[data-report-group]');
    const money = new Intl.NumberFormat('vi-VN', {style: 'currency', currency: 'VND', maximumFractionDigits: 2});
    const compact = new Intl.NumberFormat('vi-VN', {notation: 'compact'});

    function series(group) {
        const monthly = group === 'month';
        const values = new Map();
        rows.forEach(row => {
            const key = monthly ? row.date.slice(0, 7) : row.date;
            const value = values.get(key) || {gross: 0, refund: 0, net: 0};
            value.gross += row.gross;
            value.refund += row.refund;
            value.net += row.net;
            values.set(key, value);
        });
        const start = new Date(table.dataset.start + 'T00:00:00Z');
        const end = new Date(table.dataset.end + 'T00:00:00Z');
        const count = monthly
            ? (end.getUTCFullYear() - start.getUTCFullYear()) * 12 + end.getUTCMonth() - start.getUTCMonth() + 1
            : Math.round((end - start) / 86400000) + 1;
        let labels = Array.from(values.keys());
        if (count > 0 && count <= (monthly ? 1200 : 3660)) {
            labels = [];
            const cursor = new Date(start);
            if (monthly) cursor.setUTCDate(1);
            for (let index = 0; index < count; index++) {
                labels.push(cursor.toISOString().slice(0, monthly ? 7 : 10));
                if (monthly) cursor.setUTCMonth(cursor.getUTCMonth() + 1);
                else cursor.setUTCDate(cursor.getUTCDate() + 1);
            }
        }
        const amounts = field => labels.map(label => values.get(label)?.[field] || 0);
        return {labels, gross: amounts('gross'), refund: amounts('refund'), net: amounts('net')};
    }

    function dateLabel(value) {
        const parts = value.split('-');
        return parts.length === 3 ? `${parts[2]}/${parts[1]}/${parts[0]}` : `${parts[1]}/${parts[0]}`;
    }

    try {
        const initial = series('day');
        shell.hidden = false;
        const chart = new Chart(canvas, {
            type: 'line',
            data: {
                labels: initial.labels,
                datasets: [
                    {label: 'Sau hoàn', data: initial.net, borderColor: '#16876f', backgroundColor: 'rgba(22, 135, 111, .06)', fill: true, borderWidth: 2.5, pointRadius: 0, pointHoverRadius: 4, tension: .15, order: 1},
                    {label: 'Trước hoàn', data: initial.gross, borderColor: '#3978ed', backgroundColor: '#3978ed', borderDash: [4, 4], borderWidth: 2, pointRadius: 0, pointHoverRadius: 4, tension: .15, order: 2},
                    {type: 'bar', label: 'Tiền hoàn', data: initial.refund, backgroundColor: '#e4ad65', borderRadius: 3, maxBarThickness: 16, order: 3}
                ]
            },
            options: {
                responsive: true, maintainAspectRatio: false,
                interaction: {mode: 'index', intersect: false},
                plugins: {
                    legend: {position: 'bottom', labels: {usePointStyle: true, boxWidth: 7, boxHeight: 7, padding: 20, color: '#718096', font: {size: 11}}},
                    tooltip: {backgroundColor: '#15253e', padding: 12, callbacks: {
                        title: items => dateLabel(items[0].label),
                        label: context => `${context.dataset.label}: ${money.format(context.parsed.y)}`
                    }}
                },
                scales: {
                    x: {grid: {display: false}, border: {display: false}, ticks: {maxTicksLimit: 7, maxRotation: 0, color: '#8492a6', font: {size: 10}, callback: function(value) {
                        const label = this.getLabelForValue(value);
                        return label.length === 10 ? label.slice(8) + '/' + label.slice(5, 7) : dateLabel(label);
                    }}},
                    y: {beginAtZero: true, border: {display: false}, grid: {color: '#f0f3f7'}, ticks: {maxTicksLimit: 6, color: '#8492a6', padding: 8, font: {size: 10}, callback: value => compact.format(value)}}
                }
            }
        });
        fallback.hidden = true;
        buttons.forEach(button => {
            button.disabled = false;
            button.onclick = () => {
                const data = series(button.dataset.reportGroup);
                chart.data.labels = data.labels;
                chart.data.datasets[0].data = data.net;
                chart.data.datasets[1].data = data.gross;
                chart.data.datasets[2].data = data.refund;
                chart.update();
                buttons.forEach(item => item.setAttribute('aria-pressed', String(item === button)));
            };
        });
    } catch {
        Chart.getChart(canvas)?.destroy();
        shell.hidden = true;
        fallback.hidden = false;
    }
    };
    charts.report();
})();
