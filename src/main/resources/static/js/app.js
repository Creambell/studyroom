document.addEventListener('DOMContentLoaded', () => {
    document.querySelectorAll('input[type="password"][name="password"]').forEach(input => {
        input.addEventListener('input', () => {
            const tooLong = new TextEncoder().encode(input.value).length > 72;
            input.setCustomValidity(tooLong
                ? '비밀번호는 UTF-8 기준 72바이트 이하로 입력해 주세요.' : '');
        });
    });
    const dialog = document.getElementById('delete-dialog');
    document.querySelector('[data-open-delete]')?.addEventListener('click', () => {
        dialog.showModal();
        document.getElementById('delete-password').focus();
    });
    document.querySelector('[data-close-delete]')?.addEventListener('click', () => dialog.close());
    dialog?.addEventListener('close', () => {
        const password = document.getElementById('delete-password');
        password.value = '';
        password.dispatchEvent(new Event('input', { bubbles: true }));
    });

    const input = document.querySelector('[data-image-input]');
    if (input) {
        const previews = document.querySelector('[data-previews]');
        const feedback = document.querySelector('[data-upload-feedback]');
        let objectUrls = [];
        function validatePhotoCount() {
            const remaining = document.querySelectorAll('[data-remove-image]:not(:checked)').length;
            const message = input.files.length + remaining > 4
                ? '기존 사진을 포함해 최대 4장까지 올릴 수 있어요.' : '';
            input.setCustomValidity(message);
            feedback.textContent = message;
        }
        function refresh() {
            objectUrls.forEach(url => URL.revokeObjectURL(url));
            objectUrls = [];
            previews.replaceChildren();
            Array.from(input.files).forEach((file, index) => {
                const item = document.createElement('div');
                item.className = 'preview-item';
                const image = document.createElement('img');
                image.src = URL.createObjectURL(file);
                objectUrls.push(image.src);
                image.alt = file.name;
                const remove = document.createElement('button');
                remove.type = 'button';
                remove.textContent = '×';
                remove.setAttribute('aria-label', file.name + ' 선택 취소');
                remove.addEventListener('click', () => {
                    const transfer = new DataTransfer();
                    Array.from(input.files).filter((_, position) => position !== index)
                        .forEach(selected => transfer.items.add(selected));
                    input.files = transfer.files;
                    refresh();
                    validatePhotoCount();
                });
                item.append(image, remove);
                previews.append(item);
            });
        }
        input.addEventListener('change', () => {
            feedback.textContent = '';
            input.setCustomValidity('');
            const files = Array.from(input.files);
            if (files.some(file => file.size > 5 * 1024 * 1024)) {
                feedback.textContent = '사진 한 장의 크기는 5MB 이하여야 해요.';
                input.value = '';
            } else if (files.some(file => !['image/jpeg', 'image/png'].includes(file.type))) {
                feedback.textContent = 'JPG 또는 PNG 사진을 선택해 주세요.';
                input.value = '';
            } else {
                validatePhotoCount();
            }
            refresh();
        });
        document.querySelectorAll('[data-remove-image]').forEach(checkbox => {
            checkbox.addEventListener('change', validatePhotoCount);
        });
    }
    document.querySelectorAll('form[data-post-form], #delete-dialog form').forEach(form => {
        const button = form.querySelector('button[type="submit"]');
        const label = button?.textContent;
        window.addEventListener('pageshow', event => {
            if (event.persisted && button) {
                button.disabled = false;
                button.textContent = label;
            }
        });
        form.addEventListener('submit', () => {
            if (!form.checkValidity()) { return; }
            if (button) {
                button.disabled = true;
                button.textContent = '저장 중…';
            }
        });
    });
});

