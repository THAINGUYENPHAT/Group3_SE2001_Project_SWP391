(() => {
    const charts = window.OECSManagementCharts ||= {};
    charts.dashboard = function initDashboardChart() {
    const canvas = document.getElementById('dashboard-revenue-chart');
    const table = document.getElementById('dashboard-revenue-data');
    const chartArea = document.getElementById('dashboard-chart-area');
    const fallback = document.getElementById('dashboard-chart-fallback');
    if (!canvas || !table || !chartArea || !fallback) return;
    if (typeof Chart === 'undefined') {
        chartArea.hidden = true;
        return;
    }
    if (Chart.getChart(canvas)) return;
    const data = Array.from(table.querySelectorAll('tbody tr')).map(row => ({
        date: row.dataset.period,
        revenue: Number(row.dataset.amount)
    }));
    const byMonth = table.dataset.group === 'month';
    const start = new Date(table.dataset.start + 'T00:00:00Z');
    const end = new Date(table.dataset.end + 'T00:00:00Z');
    const count = byMonth
        ? (end.getUTCFullYear() - start.getUTCFullYear()) * 12 + end.getUTCMonth() - start.getUTCMonth() + 1
        : Math.round((end - start) / 86400000) + 1;
    if (count > 0 && count <= (byMonth ? 1200 : 3660)) {
        const amounts = new Map(data.map(row => [row.date, row.revenue]));
        const date = new Date(start);
        if (byMonth) date.setUTCDate(1);
        data.length = 0;
        for (let i = 0; i < count; i++) {
            const label = date.toISOString().slice(0, byMonth ? 7 : 10);
            data.push({date: label, revenue: amounts.get(label) || 0});
            if (byMonth) date.setUTCMonth(date.getUTCMonth() + 1);
            else date.setUTCDate(date.getUTCDate() + 1);
        }
    }
    try {
        const money = new Intl.NumberFormat('vi-VN', {style: 'currency', currency: 'VND'});
        const theme = getComputedStyle(document.body);
        chartArea.hidden = false;
        new Chart(canvas, {
            type: 'bar',
            data: {labels: data.map(row => row.date), datasets: [{
                label: 'Doanh thu', data: data.map(row => row.revenue),
                backgroundColor: theme.getPropertyValue('--management-blue').trim(), borderRadius: 3, maxBarThickness: 38
            }]},
            options: {
                responsive: true, maintainAspectRatio: false,
                plugins: {legend: {display: false}, tooltip: {callbacks: {label: context => money.format(context.parsed.y)}}},
                scales: {x: {grid: {display: false}, ticks: {maxTicksLimit: 12}},
                    y: {beginAtZero: true, ticks: {callback: value => new Intl.NumberFormat('vi-VN', {notation: 'compact'}).format(value)}, grid: {color: theme.getPropertyValue('--border-color').trim()}}}
            }
        });
        fallback.hidden = true;
    } catch (error) {
        Chart.getChart(canvas)?.destroy();
        chartArea.hidden = true;
        fallback.hidden = false;
    }
    };
    charts.dashboard();
})();
