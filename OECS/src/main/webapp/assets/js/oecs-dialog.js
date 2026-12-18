(() => {
    'use strict';
    if (window.OECSDialog) return;
    const approved = new WeakSet();
    let queue = Promise.resolve();
    const danger = message => /xóa|hủy|từ chối|khóa tài khoản|vĩnh viễn/i.test(message);

    function display(message, options = {}) {
        const run = () => new Promise(resolve => {
            const previous = document.activeElement;
            const dialog = document.createElement('dialog');
            dialog.className = 'oecs-dialog';
            dialog.dataset.tone = options.tone || (danger(message) ? 'danger' : 'primary');
            dialog.setAttribute('aria-labelledby', 'oecs-dialog-title');
            dialog.setAttribute('aria-describedby', 'oecs-dialog-message');
            dialog.innerHTML = '<div class="oecs-dialog-icon" aria-hidden="true">'
                + '<svg viewBox="0 0 40 40" fill="none"><circle cx="20" cy="20" r="16" fill="currentColor"/>'
                + '<path d="M13 20l5 5 9-10" stroke="white" stroke-width="3" stroke-linecap="round" stroke-linejoin="round"/></svg></div>'
                + '<h2 id="oecs-dialog-title"></h2><p id="oecs-dialog-message"></p>'
                + '<input aria-label="Tên xác nhận" autocomplete="off" hidden>'
                + '<div class="oecs-dialog-actions"><button type="button" class="oecs-dialog-cancel">Hủy bỏ</button>'
                + '<button type="button" class="oecs-dialog-confirm">Xác nhận</button></div>';
            const title = dialog.querySelector('h2'), body = dialog.querySelector('p');
            const input = dialog.querySelector('input'), cancel = dialog.querySelector('.oecs-dialog-cancel');
            const confirm = dialog.querySelector('.oecs-dialog-confirm');
            title.textContent = options.title || (options.notice ? 'Thông báo' : 'Xác nhận thao tác');
            body.textContent = message;
            cancel.hidden = !!options.notice;
            confirm.textContent = options.confirmText || (options.notice ? 'Đã hiểu' : 'Xác nhận');
            input.hidden = options.expected === undefined;
            if (!input.hidden) {
                input.placeholder = 'Nhập chính xác tên để xác nhận';
                confirm.disabled = true;
                input.addEventListener('input', () => { confirm.disabled = input.value !== options.expected; });
                input.addEventListener('keydown', event => {
                    if (event.key === 'Enter' && !confirm.disabled) { event.preventDefault(); confirm.click(); }
                });
            }
            let finished = false;
            function finish(result) {
                if (finished) return;
                finished = true;
                if (dialog.open) dialog.close();
                dialog.remove();
                if (previous?.isConnected) previous.focus({preventScroll: true});
                resolve(result);
            }
            cancel.addEventListener('click', () => finish(false));
            confirm.addEventListener('click', () => finish(input.hidden ? true : input.value));
            dialog.addEventListener('cancel', event => {
                event.preventDefault();
                finish(!!options.notice);
            });
            dialog.addEventListener('close', () => finish(!!options.notice), {once: true});
            document.body.append(dialog);
            dialog.showModal();
            (input.hidden ? (options.notice ? confirm : cancel) : input).focus();
        });
        const result = queue.then(run, run);
        queue = result.catch(() => {});
        return result;
    }
    function resubmit(form, submitter) {
        approved.add(form);
        try {
            if (submitter?.form === form) form.requestSubmit(submitter);
            else form.requestSubmit();
        } finally { approved.delete(form); }
    }
    function guard(event, getAnswer, onAnswer) {
        const form = event.target;
        if (approved.has(form)) { approved.delete(form); return true; }
        event.preventDefault();
        event.stopImmediatePropagation();
        const submitter = event.submitter;
        getAnswer().then(answer => {
            if (answer !== false && answer !== null && form.isConnected) {
                if (onAnswer) onAnswer(answer);
                resubmit(form, submitter);
            }
        });
        return false;
    }
    window.OECSDialog = {
        confirm: (message, options) => display(message, options),
        alert: (message, options = {}) => display(message, {...options, notice: true}),
        confirmSubmit: (event, message, options) => guard(event, () => display(message, options)),
        typedSubmit: (event, form, name) => guard(event, () => display(
            'Xóa vĩnh viễn thuộc tính "' + name + '" khỏi hệ thống? Các liên kết danh mục sẽ bị gỡ. Nhập tên thuộc tính để xác nhận.',
            {title: 'Xóa thuộc tính', tone: 'danger', confirmText: 'Xóa', expected: name}),
            answer => { form.elements.confirmedAttributeName.value = answer; })
    };
})();
