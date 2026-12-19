/**
 * Chatbot SaaS Web Chat Widget
 * Nhúng vào website khách hàng:
 *   <script src="https://YOUR_BACKEND/widget.js" data-public-key="ww_xxx"></script>
 */
(function () {
    'use strict';

    var script = document.currentScript;
    if (!script) return;
    var publicKey = script.getAttribute('data-public-key');
    if (!publicKey) {
        console.error('[ChatWidget] Missing data-public-key');
        return;
    }

    var API_BASE = script.src.replace(/\/widget\.js.*$/, '');
    var STORAGE_KEY = 'chatbot_visitor_' + publicKey;
    var CONSENT_KEY = 'chatbot_consent_' + publicKey;
    var consent = localStorage.getItem(CONSENT_KEY); // 'accepted' | 'declined' | null

    // Visitor đã từ chối consent trước đó → không render widget
    if (consent === 'declined') return;

    var visitorId = localStorage.getItem(STORAGE_KEY);
    if (!visitorId) {
        visitorId = 'v_' + Date.now().toString(36) + '_' + Math.random().toString(36).slice(2, 10);
        localStorage.setItem(STORAGE_KEY, visitorId);
    }

    var lastMessageId = 0;
    var pollTimer = null;

    // ---------- UI ----------
    var css = document.createElement('style');
    css.textContent =
        '#cw-bubble{position:fixed;bottom:20px;right:20px;width:56px;height:56px;border-radius:50%;' +
        'background:#2563eb;color:#fff;border:none;font-size:24px;cursor:pointer;box-shadow:0 4px 12px rgba(0,0,0,.25);z-index:99999}' +
        '#cw-panel{position:fixed;bottom:90px;right:20px;width:340px;height:480px;background:#fff;' +
        'border-radius:12px;box-shadow:0 8px 30px rgba(0,0,0,.2);display:none;flex-direction:column;z-index:99999;overflow:hidden}' +
        '#cw-header{background:#2563eb;color:#fff;padding:12px 16px;font-family:sans-serif;font-size:15px}' +
        '#cw-messages{flex:1;overflow-y:auto;padding:12px;font-family:sans-serif;font-size:14px}' +
        '.cw-msg{margin-bottom:8px;padding:8px 12px;border-radius:10px;max-width:80%;word-wrap:break-word}' +
        '.cw-msg.user{background:#2563eb;color:#fff;margin-left:auto}' +
        '.cw-msg.bot,.cw-msg.agent{background:#f1f5f9;color:#1e293b}' +
        '#cw-input-row{display:flex;border-top:1px solid #e2e8f0}' +
        '#cw-input{flex:1;border:none;padding:10px;font-size:14px;outline:none}' +
        '#cw-send{border:none;background:#2563eb;color:#fff;padding:0 16px;cursor:pointer}' +
        '#cw-consent{position:fixed;bottom:90px;right:20px;width:340px;background:#fff;' +
        'border-radius:12px;box-shadow:0 8px 30px rgba(0,0,0,.2);padding:14px;font-family:sans-serif;' +
        'font-size:13px;color:#334155;z-index:99998}' +
        '#cw-consent p{margin:0 0 10px}' +
        '#cw-consent .cw-consent-btns{display:flex;gap:8px;justify-content:flex-end}' +
        '#cw-consent button{border:none;border-radius:6px;padding:6px 14px;font-size:13px;cursor:pointer}' +
        '#cw-consent .cw-accept{background:#2563eb;color:#fff}' +
        '#cw-consent .cw-decline{background:#e2e8f0;color:#334155}';
    document.head.appendChild(css);

    var bubble = document.createElement('button');
    bubble.id = 'cw-bubble';
    bubble.textContent = '💬';
    bubble.setAttribute('aria-label', 'Open chat');

    var panel = document.createElement('div');
    panel.id = 'cw-panel';
    panel.innerHTML =
        '<div id="cw-header">Chat</div>' +
        '<div id="cw-messages"></div>' +
        '<div id="cw-input-row"><input id="cw-input" placeholder="Nhập tin nhắn..."/>' +
        '<button id="cw-send">Gửi</button></div>';

    document.body.appendChild(bubble);
    document.body.appendChild(panel);

    // ---------- Consent banner ----------
    var consentBanner = null;
    if (consent !== 'accepted') {
        consentBanner = document.createElement('div');
        consentBanner.id = 'cw-consent';
        consentBanner.innerHTML =
            '<p>Chúng tôi sử dụng cookie và lưu trữ thông tin phiên chat để cải thiện trải nghiệm. ' +
            'Bạn có đồng ý không?</p>' +
            '<div class="cw-consent-btns">' +
            '<button class="cw-decline" type="button">Từ chối</button>' +
            '<button class="cw-accept" type="button">Đồng ý</button>' +
            '</div>';
        document.body.appendChild(consentBanner);

        consentBanner.querySelector('.cw-accept').addEventListener('click', function () {
            localStorage.setItem(CONSENT_KEY, 'accepted');
            consentBanner.remove();
            consentBanner = null;
            startPolling();
        });
        consentBanner.querySelector('.cw-decline').addEventListener('click', function () {
            localStorage.setItem(CONSENT_KEY, 'declined');
            bubble.style.display = 'none';
            panel.style.display = 'none';
            consentBanner.remove();
            consentBanner = null;
        });
    }

    var messagesEl = panel.querySelector('#cw-messages');
    var inputEl = panel.querySelector('#cw-input');
    var sendBtn = panel.querySelector('#cw-send');
    var headerEl = panel.querySelector('#cw-header');

    function addMessage(sender, content) {
        var div = document.createElement('div');
        div.className = 'cw-msg ' + (sender === 'user' ? 'user' : 'bot');
        div.textContent = content;
        messagesEl.appendChild(div);
        messagesEl.scrollTop = messagesEl.scrollHeight;
    }

    function api(path, options) {
        return fetch(API_BASE + '/api/webchat/public/' + publicKey + path, options)
            .then(function (r) { return r.ok ? r.json() : null; })
            .catch(function () { return null; });
    }

    function poll() {
        if (consent !== 'accepted' && consentBanner) return;
        api('/messages?visitorId=' + encodeURIComponent(visitorId) + '&sinceId=' + lastMessageId)
            .then(function (res) {
                if (!res || !res.data) return;
                res.data.forEach(function (m) {
                    if (m.id > lastMessageId) {
                        lastMessageId = m.id;
                        addMessage(m.sender === 'user' ? 'user' : 'bot', m.content);
                    }
                });
            });
    }

    function send() {
        if (consent !== 'accepted' && consentBanner) return;
        var text = inputEl.value.trim();
        if (!text) return;
        inputEl.value = '';
        addMessage('user', text);
        api('/messages', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
                visitorId: visitorId,
                content: text,
                clientMessageId: 'c_' + Date.now() + '_' + Math.random().toString(36).slice(2, 8)
            })
        });
    }

    bubble.addEventListener('click', function () {
        var open = panel.style.display === 'flex';
        panel.style.display = open ? 'none' : 'flex';
        if (!open) poll();
    });
    sendBtn.addEventListener('click', send);
    inputEl.addEventListener('keydown', function (e) {
        if (e.key === 'Enter') send();
    });

    function startPolling() {
        if (!pollTimer) {
            pollTimer = setInterval(poll, 3000);
        }
    }

    // Load config (tên widget + welcome message)
    api('/config').then(function (res) {
        if (res && res.data) {
            if (res.data.name) headerEl.textContent = res.data.name;
            if (res.data.welcomeMessage) addMessage('bot', res.data.welcomeMessage);
        }
    });

    if (consent === 'accepted') {
        startPolling();
    }
})();
