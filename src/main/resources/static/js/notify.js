/* ============================================================
   全站消息提醒：任何页面都能收到「有新消息」的提示
   - 每 10 秒查一次未读（订单沟通 / 在线客服 / 公共聊天室）
   - 未读数变多时：播放提示音 + 右上角浮动提示 + 标签页标题闪光
   - 导航栏 / 后台侧边栏对应入口显示红色角标数字
   页面内的聊天框（chat.js）也复用这里的提示音，避免同一条消息响两次。
   ============================================================ */
(function () {
    'use strict';

    var POLL_MS = 10000;
    var prev = null;
    var baseTitle = document.title;
    var titleTimer = null;
    var audioCtx = null;
    var lastBeep = 0;

    /* ---------- 提示音：用 WebAudio 现场合成，不依赖音频文件 ---------- */
    function ensureAudio() {
        if (audioCtx) {
            return audioCtx;
        }
        var Ctx = window.AudioContext || window.webkitAudioContext;
        if (!Ctx) {
            return null;
        }
        try {
            audioCtx = new Ctx();
        } catch (e) {
            audioCtx = null;
        }
        return audioCtx;
    }

    function beep() {
        var now = Date.now();
        if (now - lastBeep < 1200) {   // 1.2 秒内只响一次，多个入口同时发现新消息也不吵
            return;
        }
        lastBeep = now;
        var ctx = ensureAudio();
        if (!ctx) {
            return;
        }
        if (ctx.state === 'suspended') {
            ctx.resume();
        }
        // 两声“叮咚”，清脆但不刺耳
        [[880, 0], [1174, 0.16]].forEach(function (note) {
            var osc = ctx.createOscillator();
            var gain = ctx.createGain();
            osc.type = 'sine';
            osc.frequency.value = note[0];
            var start = ctx.currentTime + note[1];
            gain.gain.setValueAtTime(0.0001, start);
            gain.gain.exponentialRampToValueAtTime(0.18, start + 0.02);
            gain.gain.exponentialRampToValueAtTime(0.0001, start + 0.28);
            osc.connect(gain);
            gain.connect(ctx.destination);
            osc.start(start);
            osc.stop(start + 0.3);
        });
    }

    // 浏览器要求先有用户操作才允许出声，第一次点击 / 按键时解锁
    function unlock() {
        var ctx = ensureAudio();
        if (ctx && ctx.state === 'suspended') {
            ctx.resume();
        }
        document.removeEventListener('pointerdown', unlock);
        document.removeEventListener('keydown', unlock);
    }
    document.addEventListener('pointerdown', unlock);
    document.addEventListener('keydown', unlock);

    /* ---------- 标签页标题闪光 ---------- */
    function flashTitle(text) {
        if (!document.hidden) {
            return;
        }
        var on = false;
        if (titleTimer) {
            clearInterval(titleTimer);
        }
        titleTimer = setInterval(function () {
            on = !on;
            document.title = on ? text : baseTitle;
        }, 1000);
    }

    function stopFlash() {
        if (titleTimer) {
            clearInterval(titleTimer);
            titleTimer = null;
        }
        document.title = baseTitle;
    }

    document.addEventListener('visibilitychange', function () {
        if (!document.hidden) {
            stopFlash();
        }
    });

    /* ---------- 右上角浮动提示 ---------- */
    var toastEl = null;
    var toastTimer = null;

    function toast(text) {
        if (!toastEl) {
            toastEl = document.createElement('div');
            toastEl.className = 'notify-toast';
            toastEl.innerHTML = '<span class="notify-toast-icon">🔔</span><span class="notify-toast-text"></span>';
            toastEl.addEventListener('click', function () {
                toastEl.classList.remove('show');
            });
            document.body.appendChild(toastEl);
        }
        toastEl.querySelector('.notify-toast-text').textContent = text;
        toastEl.classList.add('show');
        if (toastTimer) {
            clearTimeout(toastTimer);
        }
        toastTimer = setTimeout(function () {
            toastEl.classList.remove('show');
        }, 5000);
    }

    /* ---------- 角标 ---------- */
    function paint(selector, count) {
        var links = document.querySelectorAll(selector);
        for (var i = 0; i < links.length; i++) {
            var link = links[i];
            var badge = link.querySelector('.unread-badge');
            if (!badge) {
                badge = document.createElement('span');
                badge.className = 'unread-badge';
                link.appendChild(badge);
            }
            badge.textContent = count > 99 ? '99+' : String(count);
            badge.style.display = count > 0 ? '' : 'none';
        }
    }

    function applyBadges(d) {
        // 聊天室与私聊已合并为一个「聊天」入口：群聊未读 + 好友私聊未读合在一起显示
        paint('a[data-chat-nav]', (d.lobbyUnread || 0) + (d.privateUnread || 0));
    }

    /* ---------- 轮询 ---------- */
    function getJSON(url) {
        return fetch(url, {headers: {'Accept': 'application/json'}, credentials: 'same-origin'})
            .then(function (r) { return r.ok ? r.json() : null; })
            .catch(function () { return null; });
    }

    function poll() {
        Promise.all([getJSON('/chat/unread'), getJSON('/lobby/unread')]).then(function (res) {
            var chat = res[0] || {};
            var lobby = res[1] || {};
            if (!chat.ok && !lobby.ok) {
                return;   // 未登录或无权限
            }
            var data = {
                chatUnread: chat.chatUnread || 0,
                supportUnread: chat.supportUnread || 0,
                privateUnread: chat.privateUnread || 0,
                lobbyUnread: lobby.count || 0
            };
            applyBadges(data);

            if (prev) {
                var addChat = Math.max(0, data.chatUnread - prev.chat);
                var addSupport = Math.max(0, data.supportUnread - prev.support);
                var addPriv = Math.max(0, data.privateUnread - prev.priv);
                var addLobby = Math.max(0, data.lobbyUnread - prev.lobby);
                var add = addChat + addSupport + addPriv + addLobby;
                if (add > 0) {
                    var where = [];
                    if (addChat > 0) { where.push('订单沟通'); }
                    if (addSupport > 0) { where.push('在线客服'); }
                    if (addPriv > 0) { where.push('好友私聊'); }
                    if (addLobby > 0) { where.push('公共聊天室'); }
                    beep();
                    toast('有 ' + add + ' 条新消息' + (where.length ? '（' + where.join(' / ') + '）' : ''));
                    flashTitle('🔔 新消息 · ' + baseTitle);
                }
            }
            prev = {chat: data.chatUnread, support: data.supportUnread, priv: data.privateUnread, lobby: data.lobbyUnread};
        });
    }

    // 暴露给 chat.js：页面内聊天框发现新消息时也能“叮”一声，但不会重复响
    window.campusNotifyBeep = beep;
    window.campusNotifyToast = toast;

    function start() {
        poll();
        setInterval(poll, POLL_MS);
        window.addEventListener('focus', poll);
        document.addEventListener('visibilitychange', function () {
            if (!document.hidden) {
                poll();
            }
        });
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', start);
    } else {
        start();
    }
})();

