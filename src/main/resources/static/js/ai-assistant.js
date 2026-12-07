/* 校园接单 · 页面 AI 助手（纯前端组件，接口 /api/ai/chat）
   规则式问答在后端完成，这里只负责界面、会话状态与打字效果。 */
(function () {
    'use strict';

    // 后台页面不挂助手，避免和后台工作台抢位置
    if (location.pathname.indexOf('/admin') === 0) return;

    var WELCOME = '你好，我是校园接单 AI 助手。\n发布需求、接单、实名认证、导出明细都能问我，也可以直接说“我的订单”看进度。';
    var QUICK = ['怎么发布需求', '怎么接单赚钱', '我的订单', '实名认证怎么弄', '平台收费吗', '联系人工客服'];
    var STORE_KEY = 'campus_ai_history_v1';

    var root, panel, listEl, inputEl, sendBtn, badge;

    function el(tag, cls, html) {
        var d = document.createElement(tag);
        if (cls) d.className = cls;
        if (html != null) d.innerHTML = html;
        return d;
    }

    function esc(s) {
        return String(s == null ? '' : s)
            .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;');
    }

    function textToHtml(s) {
        return esc(s).replace(/\n/g, '<br>');
    }

    function loadHistory() {
        try { return JSON.parse(sessionStorage.getItem(STORE_KEY)) || []; } catch (e) { return []; }
    }

    function saveHistory() {
        try {
            var rows = [];
            listEl.querySelectorAll('.ai-msg').forEach(function (m) {
                if (m.dataset.raw) rows.push({ role: m.dataset.role, text: m.dataset.raw });
            });
            sessionStorage.setItem(STORE_KEY, JSON.stringify(rows.slice(-30)));
        } catch (e) { /* 隐私模式下忽略 */ }
    }

    function addMsg(role, text, opts) {
        opts = opts || {};
        var row = el('div', 'ai-msg ' + role);
        row.dataset.role = role;
        row.dataset.raw = text;
        var bubble = el('div', 'ai-bubble');
        bubble.innerHTML = textToHtml(text);
        row.appendChild(bubble);

        if (opts.linkLabel && opts.linkUrl) {
            var a = el('a', 'ai-link', esc(opts.linkLabel) + ' →');
            a.href = opts.linkUrl;
            row.appendChild(a);
        }
        listEl.appendChild(row);
        listEl.scrollTop = listEl.scrollHeight;
        saveHistory();
        return row;
    }

    function addQuick(items) {
        var old = listEl.querySelector('.ai-quick-row');
        if (old) old.remove();
        if (!items || !items.length) return;
        var row = el('div', 'ai-quick-row');
        items.forEach(function (q) {
            var b = el('button', 'ai-chip', esc(q));
            b.type = 'button';
            b.addEventListener('click', function () { send(q); });
            row.appendChild(b);
        });
        listEl.appendChild(row);
        listEl.scrollTop = listEl.scrollHeight;
    }

    function addTyping() {
        var row = el('div', 'ai-msg bot ai-typing');
        row.innerHTML = '<div class="ai-bubble"><span class="dot"></span><span class="dot"></span><span class="dot"></span></div>';
        listEl.appendChild(row);
        listEl.scrollTop = listEl.scrollHeight;
        return row;
    }

    function send(text) {
        var msg = (text == null ? inputEl.value : text).trim();
        if (!msg) return;
        inputEl.value = '';
        addMsg('user', msg);
        addQuick([]);
        sendBtn.disabled = true;
        var typing = addTyping();

        var body = new URLSearchParams();
        body.append('message', msg);

        fetch('/api/ai/chat', {
            method: 'POST',
            headers: { 'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8' },
            body: body.toString()
        }).then(function (r) { return r.json(); })
            .then(function (data) {
                typing.remove();
                var reply = data && data.reply ? data.reply : '暂时没拿到回答，请稍后再试。';
                addMsg('bot', reply, { linkLabel: data.linkLabel, linkUrl: data.linkUrl });
                addQuick(data.quick || []);
            })
            .catch(function () {
                typing.remove();
                addMsg('bot', '网络好像断了，检查一下连接，或者去「在线客服」留言。');
                addQuick(['联系人工客服']);
            })
            .finally(function () { sendBtn.disabled = false; inputEl.focus(); });
    }

    function build() {
        root = el('div', 'ai-root');

        var fab = el('button', 'ai-fab');
        fab.type = 'button';
        fab.setAttribute('aria-label', '打开 AI 助手');
        fab.innerHTML = '<span class="ai-fab-icon">AI</span><span class="ai-fab-text">助手</span>';
        badge = el('span', 'ai-fab-dot');
        fab.appendChild(badge);

        panel = el('section', 'ai-panel');
        panel.setAttribute('aria-hidden', 'true');
        panel.innerHTML =
            '<header class="ai-head">' +
            '  <div class="ai-head-main">' +
            '    <span class="ai-avatar">AI</span>' +
            '    <div><strong>校园接单小助手</strong><small>在线 · 秒回</small></div>' +
            '  </div>' +
            '  <button class="ai-close" type="button" aria-label="关闭">×</button>' +
            '</header>' +
            '<div class="ai-body"></div>' +
            '<form class="ai-input"><input type="text" maxlength="200" placeholder="问点什么，比如：怎么接单？"><button class="ai-send" type="submit">发送</button></form>' +
            '<div class="ai-foot">回答由平台知识库生成，复杂问题请转在线客服</div>';

        root.appendChild(fab);
        root.appendChild(panel);
        document.body.appendChild(root);

        listEl = panel.querySelector('.ai-body');
        inputEl = panel.querySelector('.ai-input input');
        sendBtn = panel.querySelector('.ai-send');

        fab.addEventListener('click', function () {
            var open = panel.classList.toggle('open');
            panel.setAttribute('aria-hidden', open ? 'false' : 'true');
            root.classList.toggle('open', open);
            if (open) {
                badge.style.display = 'none';
                if (!loadHistory().length) {
                    addMsg('bot', WELCOME);
                    addQuick(QUICK);
                }
                setTimeout(function () { inputEl.focus(); }, 120);
            }
        });

        panel.querySelector('.ai-close').addEventListener('click', function () {
            panel.classList.remove('open');
            root.classList.remove('open');
            panel.setAttribute('aria-hidden', 'true');
        });

        panel.querySelector('.ai-input').addEventListener('submit', function (e) {
            e.preventDefault();
            send(null);
        });

        // 还原上次会话（同一标签页内）
        var history = loadHistory();
        if (history.length) {
            history.forEach(function (h) { addMsg(h.role, h.text); });
        }

        // 支持 /#ai 直达展开，方便演示和截图
        if (location.hash === '#ai') {
            setTimeout(function () { fab.click(); }, 60);
        }
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', build);
    } else {
        build();
    }
})();
