(function () {
    'use strict';

    var redirectCounter = document.getElementById('payment-redirect-countdown');
    var homeLink = document.getElementById('payment-home-link');
    if (redirectCounter && homeLink) {
        var redirectDeadline = Date.now() + 3000;
        var redirectTimer = window.setInterval(function () {
            var seconds = Math.max(0, Math.ceil((redirectDeadline - Date.now()) / 1000));
            redirectCounter.textContent = String(seconds);
            if (seconds === 0) {
                window.clearInterval(redirectTimer);
                homeLink.click();
            }
        }, 100);
        window.addEventListener('oecs:navigate', () => clearInterval(redirectTimer), { once: true });
    }

})();
