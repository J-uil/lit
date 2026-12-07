/* ============================================================
   订单沟通（买家 / 卖家 / 管理员三方聊天）
   学生端订单详情页与后台聊天工作台共用：页面放好 #chatBox / #chatForm / #chatText，
   在 #chatBox 上写 data-url（消息接口）与 data-me（当前用户 id）即可。
   每 4 秒轮询一次，切回页面时立即刷新；无 WebSocket，部署简单。
   ============================================================ */
(function () {
    'use strict';

    var POLL_MS = 2000;
    var timer = null;

    function byId(id) {
        return document.getElementById(id);
    }

    function buildEmpty(text) {
        var d = document.createElement('div');
        d.className = 'chat-empty';
        d.textContent = text;
        return d;
    }

    function buildMsg(m) {
        var wrap = document.createElement('div');
        wrap.className = 'chat-msg' + (m.mine ? ' mine' : '') + (m.admin ? ' adm' : '');

        // 头像在气泡外侧：有图用图，没有就用昵称首字兜底（微信风：方形小圆角）
        // 点头像 / 昵称可以进入对方主页（含信誉分）
        var avaBox;
        if (m.avatar) {
            avaBox = document.createElement('img');
            avaBox.className = 'chat-ava';
            avaBox.src = m.avatar;
            avaBox.alt = '';
        } else {
            avaBox = document.createElement('span');
            avaBox.className = 'chat-ava chat-ava-text';
            avaBox.textContent = m.avatarText || '?';
        }
        if (m.senderId) {
            var avaLink = document.createElement('a');
            avaLink.className = 'chat-ava-link';
            avaLink.href = '/u/' + m.senderId;
            avaLink.title = '查看主页与信誉分';
            avaLink.appendChild(avaBox);
            wrap.appendChild(avaLink);
        } else {
            wrap.appendChild(avaBox);
        }

        var main = document.createElement('div');
        main.className = 'chat-main';

        var head = document.createElement('div');
        head.className = 'chat-name';

        var name = m.senderId ? document.createElement('a') : document.createElement('b');
        if (m.senderId) {
            name.href = '/u/' + m.senderId;
        }
        name.textContent = m.sender || '同学';
        head.appendChild(name);

        var role = document.createElement('span');
        role.className = 'chip ' + (m.roleColor || 'chip-blue');
        role.textContent = m.role || '同学';
        head.appendChild(role);

        var g = document.createElement('span');
        g.textContent = m.gender || '';
        head.appendChild(g);

        if (m.riskFlag) {
            var risk = document.createElement('span');
            risk.className = 'chip chip-red';
            risk.textContent = m.hitWords ? ('敏感词：' + m.hitWords) : '敏感词预警';
            head.appendChild(risk);
        }

        var content = document.createElement('div');
        content.className = 'chat-content';
        // 一律用 textContent，避免消息里的 HTML 被执行
        content.textContent = m.content || '';

        var time = document.createElement('div');
        time.className = 'chat-time';
        time.textContent = m.time || '';

        main.appendChild(head);
        main.appendChild(content);
        main.appendChild(time);
        wrap.appendChild(main);
        return wrap;
    }

    function init() {
        var box = byId('chatBox');
        var form = byId('chatForm');
        var input = byId('chatText');
        if (!box || !form || !input) {
            return;
        }
        var url = box.getAttribute('data-url');
        var pollMs = parseInt(box.getAttribute('data-poll-ms') || String(POLL_MS), 10) || POLL_MS;
        var emptyText = box.getAttribute('data-empty') || '还没有消息，先约一下取件时间吧';
        var tip = byId('chatTip');
        var lastCount = -1;
        var maxId = 0;
        var firstLoad = true;
        var baseTitle = document.title;
        var titleTimer = null;

        /* 页面内新消息提醒：提示音 + 标签页标题闪光 + 右上角小提示 */
        function pingNew(count) {
            if (window.campusNotifyBeep) {
                window.campusNotifyBeep();
            }
            if (window.campusNotifyToast) {
                window.campusNotifyToast('聊天框收到 ' + count + ' 条新消息');
            }
            if (!document.hidden) {
                return;
            }
            var on = false;
            if (titleTimer) {
                clearInterval(titleTimer);
            }
            titleTimer = setInterval(function () {
                on = !on;
                document.title = on ? '🔔 (新消息) ' + baseTitle : baseTitle;
            }, 1000);
        }

        document.addEventListener('visibilitychange', function () {
            if (!document.hidden && titleTimer) {
                clearInterval(titleTimer);
                titleTimer = null;
                document.title = baseTitle;
            }
        });

        function render(list) {
            // 先找出比上次多出来的「别人发的」消息，用于提示音与角标
            var incoming = 0;
            var newMax = maxId;
            for (var i = 0; i < list.length; i++) {
                var mid = list[i].id || 0;
                if (mid > maxId) {
                    if (!list[i].mine) {
                        incoming++;
                    }
                    if (mid > newMax) {
                        newMax = mid;
                    }
                }
            }
            if (!firstLoad && incoming > 0) {
                pingNew(incoming);
            }
            firstLoad = false;
            if (newMax > maxId) {
                maxId = newMax;
            }
            // 条数没变就不重绘，避免打字时闪烁
            if (list.length === lastCount) {
                return;
            }
            lastCount = list.length;
            var atBottom = box.scrollHeight - box.scrollTop - box.clientHeight < 40;
            box.textContent = '';
            if (!list.length) {
                box.appendChild(buildEmpty(emptyText));
                return;
            }
            list.forEach(function (m) {
                box.appendChild(buildMsg(m));
            });
            if (atBottom) {
                box.scrollTop = box.scrollHeight;
            }
        }

        function load() {
            fetch(url, {headers: {'Accept': 'application/json'}, credentials: 'same-origin'})
                .then(function (r) {
                    if (!r.ok) {
                        throw new Error('HTTP ' + r.status);
                    }
                    return r.json();
                })
                .then(function (d) {
                    if (d && d.ok && d.messages) {
                        render(d.messages);
                    }
                })
                .catch(function () {
                    /* 网络抖动时静默失败，下一轮自动重试 */
                });
        }

        function send() {
            var text = input.value.trim();
            if (!text) {
                return;
            }
            var body = new URLSearchParams();
            body.append('content', text);
            if (tip) {
                tip.textContent = '正在发送…';
            }
            fetch(url, {
                method: 'POST',
                headers: {'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8'},
                body: body.toString(),
                credentials: 'same-origin'
            })
                .then(function (r) {
                    return r.json();
                })
                .then(function (d) {
                    if (d && d.ok) {
                        input.value = '';
                        lastCount = -1;   // 强制重绘
                        load();
                        if (tip) {
                            tip.textContent = '消息已发送，买家 / 卖家 / 管理员都能看到。';
                        }
                    } else if (tip) {
                        tip.textContent = (d && d.msg) || '发送失败，请稍后重试。';
                    }
                })
                .catch(function () {
                    if (tip) {
                        tip.textContent = '发送失败，请检查网络后重试。';
                    }
                });
        }

        form.addEventListener('submit', function (e) {
            e.preventDefault();
            send();
        });

        input.addEventListener('keydown', function (e) {
            if (e.key === 'Enter' && !e.shiftKey) {
                e.preventDefault();
                send();
            }
        });

        // 切回页面 / 窗口获得焦点时立即刷新，不必等下一轮
        document.addEventListener('visibilitychange', function () {
            if (!document.hidden) {
                load();
            }
        });
        window.addEventListener('focus', load);

        // 提示音与标题闪交由全站提醒统一处理；这里不再给导航 / 客服入口加角标
        load();
        timer = setInterval(load, pollMs);
        window.addEventListener('pagehide', function () {
            if (timer) { clearInterval(timer); }
        });
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', init);
    } else {
        init();
    }
})();
