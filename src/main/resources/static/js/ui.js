/* ============================================================
   校园接单平台 · 全站 UI 动效脚本
   由 fragments/common.html 与 fragments/admin.html 的 head 片段统一引入（defer）。
   所有效果都做了“降级保护”：拿不到元素、浏览器不支持或用户开启省电模式时自动跳过，
   不会影响正常浏览与业务操作。
   ============================================================ */
(function () {
    'use strict';

    var reduceMotion = window.matchMedia &&
        window.matchMedia('(prefers-reduced-motion: reduce)').matches;

    /* ---------------- 1) 滚动入场：进入视口才播放，同组元素错开时间 ---------------- */
    function initReveal() {
        if (reduceMotion || !('IntersectionObserver' in window)) {
            return;
        }
        var selector = '.hero, .cat-card, .order-card, .order-row, .notice-bar,' +
            '.stat-card, .kpi, .admin-card';
        var nodes = Array.prototype.slice.call(document.querySelectorAll(selector));
        if (!nodes.length) {
            return;
        }
        nodes.forEach(function (node) {
            // 同一个父容器里的兄弟元素依次延迟，形成“阶梯式”浮现
            var index = node.parentNode ? Array.prototype.indexOf.call(node.parentNode.children, node) : 0;
            node.style.animationDelay = (Math.min(Math.max(index, 0), 6) * 0.07).toFixed(2) + 's';
            node.classList.add('rv');
        });

        var io = new IntersectionObserver(function (entries) {
            entries.forEach(function (entry) {
                if (entry.isIntersecting) {
                    entry.target.classList.add('rv-in');
                    io.unobserve(entry.target);
                }
            });
        }, {threshold: 0.06, rootMargin: '0px 0px -6% 0px'});

        nodes.forEach(function (node) {
            io.observe(node);
            // 动画播完后清掉动画类，把 transform 控制权还给 :hover
            node.addEventListener('animationend', function () {
                node.classList.remove('rv', 'rv-in');
                node.classList.add('rv-done');
            }, {once: true});
        });

        // 兜底：个别环境（无滚动事件、截图渲染等）观察器可能不回调，
        // 2 秒后强制显示仍在隐藏态的元素，保证内容永远不会“看不见”。
        setTimeout(function () {
            nodes.forEach(function (node) {
                if (node.classList.contains('rv') && !node.classList.contains('rv-in')) {
                    node.classList.remove('rv');
                    node.classList.add('rv-done');
                }
            });
        }, 2000);
    }

    /* ---------------- 2) 导航滑动胶囊：鼠标移到哪个菜单，胶囊就滑到哪 ---------------- */
    function initNavGlide() {
        var wrap = document.querySelector('.nav-links');
        if (!wrap) {
            return;
        }
        var glide = wrap.querySelector('.nav-glide');
        if (!glide) {
            glide = document.createElement('span');
            glide.className = 'nav-glide';
            glide.setAttribute('aria-hidden', 'true');
            wrap.insertBefore(glide, wrap.firstChild);
        }
        // 后台管理是深色胶囊，不参与滑动
        var links = Array.prototype.filter.call(wrap.querySelectorAll('a'), function (a) {
            return !a.classList.contains('nav-admin');
        });

        function moveTo(link) {
            var r = link.getBoundingClientRect();
            var w = wrap.getBoundingClientRect();
            glide.style.left = (r.left - w.left) + 'px';
            glide.style.width = r.width + 'px';
            glide.classList.add('show');
        }

        links.forEach(function (link) {
            link.addEventListener('mouseenter', function () {
                moveTo(link);
            });
            link.addEventListener('focus', function () {
                moveTo(link);
            });
        });
        wrap.addEventListener('mouseleave', function () {
            glide.classList.remove('show');
        });
    }

    /* ---------------- 3) 按钮涟漪：按下时从点击点扩散一圈波纹 ---------------- */
    function initRipple() {
        document.addEventListener('pointerdown', function (event) {
            var btn = event.target && event.target.closest ? event.target.closest('.btn') : null;
            if (!btn) {
                return;
            }
            var rect = btn.getBoundingClientRect();
            var size = Math.max(rect.width, rect.height);
            var ripple = document.createElement('span');
            ripple.className = 'ripple';
            ripple.style.width = size + 'px';
            ripple.style.height = size + 'px';
            ripple.style.left = (event.clientX - rect.left - size / 2) + 'px';
            ripple.style.top = (event.clientY - rect.top - size / 2) + 'px';
            btn.appendChild(ripple);
            setTimeout(function () {
                if (ripple.parentNode) {
                    ripple.parentNode.removeChild(ripple);
                }
            }, 640);
        });
    }

    /* ---------------- 4) 数字滚动：首页英雄区 / 后台 KPI 的纯数字从 0 滚上去 ---------------- */
    function animateNumber(el) {
        var text = (el.textContent || '').trim();
        if (!/^\d+$/.test(text)) {
            return;
        }
        var finalValue = parseInt(text, 10);
        if (!isFinite(finalValue) || finalValue <= 0) {
            return;
        }
        var duration = 900;
        var startTime = null;
        el.textContent = '0';
        function step(now) {
            if (!startTime) {
                startTime = now;
            }
            var progress = Math.min((now - startTime) / duration, 1);
            // 缓出曲线，结尾更稳
            var eased = 1 - Math.pow(1 - progress, 3);
            el.textContent = String(Math.round(finalValue * eased));
            if (progress < 1) {
                window.requestAnimationFrame(step);
            } else {
                el.textContent = String(finalValue);
            }
        }
        window.requestAnimationFrame(step);
    }

    function initCountUp() {
        if (reduceMotion) {
            return;
        }
        var targets = document.querySelectorAll('.hero-stats strong, .kpi strong, .stat-card strong');
        Array.prototype.forEach.call(targets, animateNumber);
    }

    /* ---------------- 5) Hero 视差：鼠标在英雄区移动时背景轻微跟随 ---------------- */
    function initHeroParallax() {
        var hero = document.querySelector('.hero');
        if (!hero || reduceMotion || !window.matchMedia) {
            return;
        }
        if (!window.matchMedia('(hover: hover) and (pointer: fine)').matches) {
            return;
        }
        // 鼠标移动只记坐标，背景位置的写入放到 rAF 里，避免每帧触背景重绘
        var pending = null;
        var raf = 0;
        function flush() {
            raf = 0;
            if (!pending) {
                return;
            }
            var rect = hero.getBoundingClientRect();
            if (rect.width && rect.height) {
                var dx = (pending.x - rect.left) / rect.width - 0.5;
                var dy = (pending.y - rect.top) / rect.height - 0.5;
                hero.style.backgroundPosition =
                    'calc(100% + ' + (dx * 26).toFixed(1) + 'px) calc(50% + ' + (dy * 14).toFixed(1) + 'px)';
            }
            pending = null;
        }
        hero.addEventListener('mousemove', function (event) {
            pending = {x: event.clientX, y: event.clientY};
            if (!raf) {
                raf = window.requestAnimationFrame(flush);
            }
        }, {passive: true});
        hero.addEventListener('mouseleave', function () {
            if (raf) {
                window.cancelAnimationFrame(raf);
                raf = 0;
            }
            pending = null;
            hero.style.backgroundPosition = '';
        });
    }

    /* ---------------- 6) 卡皮巴拉挂件：跟随鼠标跑动，点击会弹跳 ----------------
       1. 鼠标移动时，宠物以“弹性跟随”的方式贴到鼠标右下侧（留出偏移，不挡指针）；
       2. 鼠标停下 2.6 秒，自己慢慢跑回右下角原位；
       3. 跟随期间 pointer-events:none，保证一颗 64px 的圆永远不吃点击；
       4. 触屏设备 / 省电模式直接保持原来的定点漂浮，不做跟随。 */
    function initPetFollow() {
        var pet = document.querySelector('.capybara');
        if (!pet) {
            return;
        }
        /* 固定钉在页面右下角：不再监听鼠标、不做跟随插值，
           位置完全交给 CSS 的 right:22px / bottom:26px，窗口缩放也自动贴边 */
        pet.style.left = 'auto';
        pet.style.top = 'auto';
        pet.classList.remove('following', 'near-left');
        return;

        var SIZE = 64;          // 与 css 中的宽高一致
        var EDGE = 10;          // 离屏幕边缘的安全距离
        var OFF_X = 26;         // 相对鼠标的横向偏移
        var OFF_Y = 22;         // 相对鼠标的纵向偏移
        var IDLE_MS = 2600;     // 停多久后回原位

        var canFollow = !reduceMotion && window.matchMedia &&
            window.matchMedia('(hover: hover) and (pointer: fine)').matches;

        function homePoint() {
            return {
                x: Math.max(EDGE, window.innerWidth - 22 - SIZE),
                y: Math.max(EDGE, window.innerHeight - 26 - SIZE)
            };
        }

        var home = homePoint();
        var cur = {x: home.x, y: home.y};
        var tgt = {x: home.x, y: home.y};
        var raf = null;
        var idleTimer = null;
        var following = false;
        var body = pet.querySelector('.capybara-body');   // 身体层：用来做跑动时的小倾斜

        // 交给 JS 用 left/top 控制位置，先抹掉 css 的 right/bottom 锚点
        pet.style.right = 'auto';
        pet.style.bottom = 'auto';

        function paint() {
            pet.style.left = cur.x.toFixed(1) + 'px';
            pet.style.top = cur.y.toFixed(1) + 'px';
            var nearLeft = cur.x < 140;
            if (pet.classList.contains('near-left') !== nearLeft) {
                pet.classList.toggle('near-left', nearLeft);
            }
        }

        // 逐帧向目标点插值：跟随状态系数大（跟得紧），回家时系数小（慢慢走）
        function tick() {
            var k = following ? 0.16 : 0.1;
            cur.x += (tgt.x - cur.x) * k;
            cur.y += (tgt.y - cur.y) * k;
            // 身体顺着横向运动方向后倾，像被牵着跑
            if (body) {
                var lean = Math.max(-9, Math.min(9, (tgt.x - cur.x) * 0.06));
                body.style.setProperty('--pet-lean', lean.toFixed(2) + 'deg');
            }
            if (Math.abs(tgt.x - cur.x) < 0.4 && Math.abs(tgt.y - cur.y) < 0.4) {
                cur.x = tgt.x;
                cur.y = tgt.y;
                paint();
                if (body) {
                    body.style.setProperty('--pet-lean', '0deg');
                }
                raf = null;
                return;
            }
            paint();
            raf = window.requestAnimationFrame(tick);
        }

        function kick() {
            if (!raf) {
                raf = window.requestAnimationFrame(tick);
            }
        }

        function goHome() {
            following = false;
            pet.classList.remove('following');
            home = homePoint();
            tgt.x = home.x;
            tgt.y = home.y;
            kick();
        }

        paint();

        if (!canFollow) {
            return;   // 触屏 / 减少动态效果：保持定点漂浮
        }

        document.addEventListener('pointermove', function (event) {
            if (event.pointerType === 'touch') {
                return;
            }
            following = true;
            pet.classList.add('following');
            // 目标点做边界收拢，宠物不会被拖出屏幕
            tgt.x = Math.min(Math.max(event.clientX + OFF_X, EDGE), window.innerWidth - SIZE - EDGE);
            tgt.y = Math.min(Math.max(event.clientY + OFF_Y, EDGE), window.innerHeight - SIZE - EDGE);
            kick();
            clearTimeout(idleTimer);
            idleTimer = setTimeout(goHome, IDLE_MS);
        }, {passive: true});

        // 鼠标离开窗口 / 窗口尺寸变化：立即回原位
        document.addEventListener('mouseleave', function () {
            clearTimeout(idleTimer);
            goHome();
        });
        window.addEventListener('resize', function () {
            clearTimeout(idleTimer);
            goHome();
        }, {passive: true});
    }

    /* ---------------- 6.1) 宠物互动 + 自带动作 ----------------
       互动：点它冒一句随机台词、1.2 秒内连点两下 = 摸它（冒爱心）、双击 = 转圈；
       自带动作：没人搭理时每 4~9 秒随机眨眼 / 歪头 / 伸懒腰 / 张望 / 抖毛；
       冷落 22 秒自动打瞌睡（Z 飘出来），鼠标一动或点一下就醒。 */
    function initCapybara() {
        var capy = document.querySelector('.capybara');
        if (!capy) {
            return;
        }
        var body = capy.querySelector('.capybara-body');
        var tip = capy.querySelector('.capybara-tip');
        var heartsLayer = capy.querySelector('.pet-hearts');
        var tipTimer = null;
        var actTimer = null;
        var taps = [];
        var lastTouch = Date.now();

        var PHRASES = ['呱！需要帮忙吗？', '跑腿、代拿都交给我～', '记得先实名认证哦',
            '订单大厅有新活儿！', '累了就摸我一下', '今天的单接了吗？'];
        var ACTS = [['act-blink', 700], ['act-tilt', 1400], ['act-stretch', 1600],
            ['act-look', 2000], ['act-squash', 1000]];

        function following() {
            return capy.classList.contains('following');
        }

        function sleeping() {
            return capy.classList.contains('sleeping');
        }

        function wake() {
            capy.classList.remove('sleeping');
        }

        function showTip(text, ms) {
            if (!tip) {
                return;
            }
            tip.textContent = text;
            tip.classList.add('show');
            clearTimeout(tipTimer);
            tipTimer = setTimeout(function () {
                tip.classList.remove('show');
            }, ms || 1600);
        }

        function playAct(name, ms) {
            if (!body || reduceMotion) {
                return;
            }
            body.classList.remove('act-blink', 'act-tilt', 'act-stretch', 'act-look', 'act-squash', 'act-spin');
            void body.offsetWidth;   // 强制回流，保证连续动作都能重新播放
            body.classList.add(name);
            setTimeout(function () {
                body.classList.remove(name);
            }, ms);
        }

        function spawnHearts() {
            if (!heartsLayer || reduceMotion) {
                return;
            }
            // 五颗爱心从头顶散开，位置靠 --hx 控制，动画结束自动移除
            for (var i = -2; i <= 2; i++) {
                (function (idx) {
                    var h = document.createElement('span');
                    h.className = 'pet-heart';
                    h.style.setProperty('--hx', (idx * 15) + 'px');
                    h.style.animationDelay = ((idx + 2) * 0.07) + 's';
                    heartsLayer.appendChild(h);
                    setTimeout(function () {
                        if (h.parentNode) {
                            h.parentNode.removeChild(h);
                        }
                    }, 1900);
                })(i);
            }
        }

        // 自带动作调度：隔几秒随机来一个，跟随 / 睡着 / 页面不可见时跳过
        function scheduleAct() {
            clearTimeout(actTimer);
            actTimer = setTimeout(function () {
                if (!reduceMotion && !following() && !sleeping() && document.visibilityState === 'visible') {
                    var act = ACTS[Math.floor(Math.random() * ACTS.length)];
                    playAct(act[0], act[1]);
                }
                scheduleAct();
            }, 4200 + Math.random() * 4600);
        }

        document.addEventListener('pointermove', function () {
            lastTouch = Date.now();
            wake();
        }, {passive: true});

        document.addEventListener('pointerdown', function (event) {
            lastTouch = Date.now();
            wake();
            if (!reduceMotion) {
                capy.classList.remove('bounce');
                void capy.offsetWidth;
                capy.classList.add('bounce');
                setTimeout(function () {
                    capy.classList.remove('bounce');
                }, 700);
            }
            // 跟随状态下宠物是 pointer-events:none，点不中它，
            // 所以用几何位置判断“这一下是不是点在宠物身上”
            var rect = capy.getBoundingClientRect();
            var inside = event && event.clientX >= rect.left && event.clientX <= rect.right &&
                event.clientY >= rect.top && event.clientY <= rect.bottom;
            if (!inside) {
                return;
            }
            if (event.detail >= 2) {           // 双击：原地转圈 + 冒爱心
                playAct('act-spin', 1000);
                spawnHearts();
                showTip('转圈圈给你看～');
                taps = [];
                return;
            }
            var now = Date.now();
            taps = taps.filter(function (t) {
                return now - t < 1200;
            });
            taps.push(now);
            if (taps.length >= 2) {            // 1.2 秒内连点两下：摸它
                spawnHearts();
                playAct('act-squash', 1000);
                showTip('好舒服～');
                taps = [];
            } else {
                showTip(PHRASES[Math.floor(Math.random() * PHRASES.length)]);
            }
        }, {passive: true});

        // 冷落 22 秒 → 打瞌睡；一有动静就醒
        setInterval(function () {
            var idle = Date.now() - lastTouch;
            if (idle > 22000 && !following()) {
                capy.classList.add('sleeping');
            } else if (sleeping() && (idle <= 22000 || following())) {
                capy.classList.remove('sleeping');
            }
        }, 2500);

        scheduleAct();
    }

    /* ---------------- 7) 四季氛围粒子 + 科技数据网络 ----------------
       原来只有冬天下雪；现在改成一套“四季引擎”，同一块画布换形态、换配色：
         spring 花瓣飘落 + 上升的嫩绿光点
         summer 斜向雨丝 + 呼吸的青蓝萤火
         autumn 翻转的枫叶 + 暖黄光点
         winter 三层霜雪（近景带三线星芒）
       另外始终叠加一层缓慢漂移的“数据节点网络”：节点之间按距离连线，
       连线上再跑一颗光点，做出科技感。季节配色同步写到 html[data-season]，
       网格地面、光晕、扫描带（都在 CSS 里）跟着一起换色。 */
    function initSeasons() {
        var canvas = document.getElementById('snow-canvas');
        if (!canvas) {
            return;
        }
        var ctx = canvas.getContext('2d');
        if (!ctx) {
            return;
        }

        var MOBILE = window.innerWidth < 720;
        var dpr = Math.min(window.devicePixelRatio || 1, 2);
        var W = 0;
        var H = 0;
        var parts = [];
        var nodes = [];
        var streams = [];
        var season = '';
        var raf = 0;
        var live = false;
        var cycleTimer = 0;
        var CYCLE_MS = 20000;
        var ORDER = ['spring', 'summer', 'autumn', 'winter'];

        // 每个季节：粒子形态、配色、密度、光点比例
        var PALETTE = {
            spring: {name: '春 · 抽芽', kind: 'petal', glowMix: 0.20, a: '255, 158, 196', b: '255, 208, 226', glow: '122, 214, 166', net: '126, 198, 168', count: 32},
            summer: {name: '夏 · 流光', kind: 'rain', glowMix: 0.34, a: '74, 158, 240', b: '176, 228, 255', glow: '104, 244, 220', net: '92, 176, 236', count: 34},
            autumn: {name: '秋 · 落叶', kind: 'leaf', glowMix: 0.15, a: '244, 162, 88', b: '226, 118, 92', glow: '255, 198, 122', net: '228, 164, 108', count: 28},
            winter: {name: '冬 · 霜雪', kind: 'snow', glowMix: 0.08, a: '168, 204, 242', b: '222, 240, 255', glow: '196, 226, 255', net: '150, 194, 236', count: 42}
        };

        function pal(key) {
            return PALETTE[key] || PALETTE.winter;
        }

        // 默认跟着真实月份走：3-5 春 / 6-8 夏 / 9-11 秋 / 12-2 冬
        function monthSeason() {
            var m = new Date().getMonth() + 1;
            if (m >= 3 && m <= 5) {
                return 'spring';
            }
            if (m >= 6 && m <= 8) {
                return 'summer';
            }
            if (m >= 9 && m <= 11) {
                return 'autumn';
            }
            return 'winter';
        }

        function storeGet(k) {
            try {
                return window.localStorage.getItem(k);
            } catch (e) {
                return null;
            }
        }

        function storeSet(k, v) {
            try {
                window.localStorage.setItem(k, v);
            } catch (e) {
                /* 隐私模式下 localStorage 可能不可用，忽略即可 */
            }
        }

        function resize() {
            W = window.innerWidth;
            H = window.innerHeight;
            canvas.width = Math.floor(W * dpr);
            canvas.height = Math.floor(H * dpr);
            canvas.style.width = W + 'px';
            canvas.style.height = H + 'px';
            ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
            buildParticles();
            buildNodes();
            buildStreams();
            if (!live) {
                paint(0);
            }
        }

        // 三层景深：0 远景小而淡、1 中景、2 近景大而亮
        function buildParticles() {
            var p = pal(season);
            parts = [];
            var total = Math.round(p.count * (MOBILE ? 0.6 : 1));
            for (var i = 0; i < total; i++) {
                var kind = Math.random() < p.glowMix ? 'glow' : p.kind;
                var layer = Math.random() < 0.3 ? 0 : (Math.random() < 0.55 ? 1 : 2);
                var scale = layer === 0 ? 0.66 : (layer === 1 ? 1 : 1.35);
                var size;
                if (kind === 'snow') {
                    size = (1.4 + Math.random() * 2.0) * scale;
                } else if (kind === 'rain') {
                    size = 1.3 + Math.random() * 1.9;
                } else if (kind === 'glow') {
                    size = (1.6 + Math.random() * 2.4) * scale;
                } else {
                    size = (4.2 + Math.random() * 5.2) * scale;
                }
                var vy;
                if (kind === 'rain') {
                    vy = 7 + Math.random() * 7;
                } else if (kind === 'glow') {
                    vy = -(0.22 + Math.random() * 0.5) * scale;
                } else {
                    vy = (0.45 + Math.random() * 1.0) * scale;
                }
                parts.push({
                    kind: kind,
                    x: Math.random() * W,
                    y: Math.random() * H,
                    s: size,
                    vy: vy,
                    vx: kind === 'rain' ? -(1.1 + Math.random() * 1.5) : 0,
                    rot: Math.random() * Math.PI * 2,
                    vr: (Math.random() - 0.5) * (kind === 'leaf' ? 0.09 : 0.035),
                    sway: 0.3 + Math.random() * 0.8,
                    phase: Math.random() * Math.PI * 2,
                    alpha: (0.34 + Math.random() * 0.42) * (layer === 0 ? 0.75 : 1),
                    layer: layer
                });
            }
        }

        // 数据网络：十几个漂浮节点，只在移动端减少数量
        function buildNodes() {
            nodes = [];
            var cnt = MOBILE ? 7 : 11;
            for (var i = 0; i < cnt; i++) {
                nodes.push({
                    x: Math.random() * W,
                    y: Math.random() * H,
                    vx: (Math.random() - 0.5) * 0.24,
                    vy: (Math.random() - 0.5) * 0.24,
                    r: 1.2 + Math.random() * 1.5,
                    phase: Math.random() * Math.PI * 2
                });
            }
        }

        // 数据流线：几道很淡的竖向光带缓慢下落，像数据在管道里流动
        function buildStreams() {
            streams = [];
            var cnt = MOBILE ? 4 : 7;
            for (var i = 0; i < cnt; i++) {
                streams.push({
                    x: Math.random() * W,
                    y: Math.random() * H,
                    len: 60 + Math.random() * 110,
                    vy: 1.4 + Math.random() * 2.6,
                    alpha: 0.1 + Math.random() * 0.14,
                    phase: Math.random() * Math.PI * 2
                });
            }
        }

        function drawStreams(time, p) {
            for (var i = 0; i < streams.length; i++) {
                var s = streams[i];
                s.y += s.vy;
                if (s.y > H + s.len) {
                    s.y = -s.len;
                    s.x = Math.random() * W;
                }
                var a = s.alpha * (0.7 + 0.3 * Math.sin(time / 1600 + s.phase));
                var g = ctx.createLinearGradient(s.x, s.y - s.len, s.x, s.y);
                g.addColorStop(0, 'rgba(' + p.b + ',0)');
                g.addColorStop(0.65, 'rgba(' + p.b + ',' + a.toFixed(3) + ')');
                g.addColorStop(1, 'rgba(' + p.glow + ',0)');
                ctx.strokeStyle = g;
                ctx.lineWidth = 1.4;
                ctx.beginPath();
                ctx.moveTo(s.x, s.y - s.len);
                ctx.lineTo(s.x, s.y);
                ctx.stroke();
            }
        }

        function drawStar(x, y, r, a, color) {
            ctx.save();
            ctx.translate(x, y);
            ctx.strokeStyle = 'rgba(' + color + ',' + a.toFixed(3) + ')';
            ctx.lineWidth = 0.9;
            for (var i = 0; i < 3; i++) {
                ctx.rotate(Math.PI / 3);
                ctx.beginPath();
                ctx.moveTo(-r, 0);
                ctx.lineTo(r, 0);
                ctx.stroke();
            }
            ctx.restore();
        }

        function drawParticle(f, time, p) {
            // ---- 先按种类更新位置 ----
            if (f.kind === 'glow') {
                f.y += f.vy;
                f.x += Math.sin(time / 1100 + f.phase) * 0.55;
                if (f.y < -12) {
                    f.y = H + 12;
                    f.x = Math.random() * W;
                }
            } else if (f.kind === 'rain') {
                f.y += f.vy;
                f.x += f.vx;
                if (f.y > H + 24) {
                    f.y = -24;
                    f.x = Math.random() * W;
                }
                if (f.x < -24) {
                    f.x = W + 12;
                }
            } else {
                f.y += f.vy;
                f.x += Math.sin(time / 1500 + f.phase) * f.sway;
                f.rot += f.vr;
                if (f.y > H + 20) {
                    f.y = -20;
                    f.x = Math.random() * W;
                }
                if (f.x < -30) {
                    f.x = W + 24;
                } else if (f.x > W + 30) {
                    f.x = -24;
                }
            }

            // ---- 再按种类绘制 ----
            if (f.kind === 'glow') {
                var pulse = 0.6 + 0.4 * Math.sin(time / 1200 + f.phase);
                var g = ctx.createRadialGradient(f.x, f.y, 0, f.x, f.y, f.s * 3.6);
                g.addColorStop(0, 'rgba(' + p.glow + ',' + (0.55 * pulse * f.alpha).toFixed(3) + ')');
                g.addColorStop(0.45, 'rgba(' + p.glow + ',' + (0.16 * pulse * f.alpha).toFixed(3) + ')');
                g.addColorStop(1, 'rgba(' + p.glow + ',0)');
                ctx.fillStyle = g;
                ctx.beginPath();
                ctx.arc(f.x, f.y, f.s * 3.6, 0, Math.PI * 2);
                ctx.fill();
                ctx.fillStyle = 'rgba(255,255,255,' + (0.7 * pulse * f.alpha).toFixed(3) + ')';
                ctx.beginPath();
                ctx.arc(f.x, f.y, Math.max(0.8, f.s * 0.42), 0, Math.PI * 2);
                ctx.fill();
                return;
            }

            if (f.kind === 'rain') {
                var len = f.s * 11;
                var rg = ctx.createLinearGradient(f.x, f.y, f.x + f.vx * 1.3, f.y - len);
                rg.addColorStop(0, 'rgba(' + p.a + ',' + (0.9 * f.alpha).toFixed(3) + ')');
                rg.addColorStop(0.7, 'rgba(' + p.b + ',' + (0.5 * f.alpha).toFixed(3) + ')');
                rg.addColorStop(1, 'rgba(' + p.b + ',0)');
                ctx.strokeStyle = rg;
                ctx.lineWidth = Math.max(1.1, f.s * 0.6);
                ctx.beginPath();
                ctx.moveTo(f.x, f.y);
                ctx.lineTo(f.x + f.vx * 1.3, f.y - len);
                ctx.stroke();
                return;
            }

            if (f.kind === 'snow') {
                var tw = 0.78 + 0.22 * Math.sin(time / 900 + f.phase);
                if (f.layer === 2) {
                    drawStar(f.x, f.y, f.s * 1.15, f.alpha * tw, p.net);
                } else {
                    ctx.beginPath();
                    ctx.arc(f.x, f.y, f.s, 0, Math.PI * 2);
                    ctx.fillStyle = 'rgba(' + p.a + ',' + (f.alpha * tw).toFixed(3) + ')';
                    ctx.fill();
                }
                return;
            }

            // 花瓣 / 枫叶：带旋转的有机形状
            ctx.save();
            ctx.translate(f.x, f.y);
            ctx.rotate(f.rot);
            var s = f.s;
            if (f.kind === 'petal') {
                ctx.beginPath();
                ctx.moveTo(0, -s);
                ctx.quadraticCurveTo(s * 0.98, -s * 0.12, 0, s);
                ctx.quadraticCurveTo(-s * 0.98, -s * 0.12, 0, -s);
                ctx.fillStyle = 'rgba(' + p.a + ',' + (0.78 * f.alpha).toFixed(3) + ')';
                ctx.fill();
                ctx.strokeStyle = 'rgba(255,255,255,' + (0.34 * f.alpha).toFixed(3) + ')';
                ctx.lineWidth = 0.8;
                ctx.stroke();
            } else {
                // 叶片：两端收尖，中间一条叶脉
                ctx.beginPath();
                ctx.moveTo(0, -s);
                ctx.bezierCurveTo(s * 0.92, -s * 0.55, s * 0.72, s * 0.55, 0, s);
                ctx.bezierCurveTo(-s * 0.72, s * 0.55, -s * 0.92, -s * 0.55, 0, -s);
                var lg = ctx.createLinearGradient(0, -s, 0, s);
                lg.addColorStop(0, 'rgba(' + p.a + ',' + (0.82 * f.alpha).toFixed(3) + ')');
                lg.addColorStop(1, 'rgba(' + p.b + ',' + (0.7 * f.alpha).toFixed(3) + ')');
                ctx.fillStyle = lg;
                ctx.fill();
                ctx.strokeStyle = 'rgba(255,255,255,' + (0.3 * f.alpha).toFixed(3) + ')';
                ctx.lineWidth = 0.9;
                ctx.beginPath();
                ctx.moveTo(0, -s * 0.82);
                ctx.lineTo(0, s * 0.82);
                ctx.stroke();
            }
            ctx.restore();
        }

        // 节点连线 + 沿线流动的光点 + 节点外圈呼吸光环
        function drawNetwork(time, p) {
            var maxD = MOBILE ? 120 : 170;
            var i;
            for (i = 0; i < nodes.length; i++) {
                var n = nodes[i];
                n.x += n.vx;
                n.y += n.vy;
                if (n.x < -24) {
                    n.x = W + 24;
                } else if (n.x > W + 24) {
                    n.x = -24;
                }
                if (n.y < -24) {
                    n.y = H + 24;
                } else if (n.y > H + 24) {
                    n.y = -24;
                }
            }
            for (i = 0; i < nodes.length; i++) {
                for (var j = i + 1; j < nodes.length; j++) {
                    var a = nodes[i];
                    var b = nodes[j];
                    var dx = a.x - b.x;
                    var dy = a.y - b.y;
                    var d = Math.sqrt(dx * dx + dy * dy);
                    if (d > maxD) {
                        continue;
                    }
                    var k = 1 - d / maxD;
                    ctx.strokeStyle = 'rgba(' + p.net + ',' + (k * 0.2).toFixed(3) + ')';
                    ctx.lineWidth = 0.7;
                    ctx.beginPath();
                    ctx.moveTo(a.x, a.y);
                    ctx.lineTo(b.x, b.y);
                    ctx.stroke();
                    // 每三条连线挑一条，让光点沿它跑过去（周期性循环）
                    if ((i + j) % 3 === 0 && k > 0.42) {
                        var t = (time / 2800 + i * 0.37 + j * 0.53) % 1;
                        ctx.fillStyle = 'rgba(' + p.glow + ',' + (k * 0.8).toFixed(3) + ')';
                        ctx.beginPath();
                        ctx.arc(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t, 1.4, 0, Math.PI * 2);
                        ctx.fill();
                    }
                }
            }
            for (i = 0; i < nodes.length; i++) {
                var nd = nodes[i];
                var pl = 0.5 + 0.5 * Math.sin(time / 1300 + nd.phase);
                ctx.fillStyle = 'rgba(' + p.net + ',' + (0.5 * pl).toFixed(3) + ')';
                ctx.beginPath();
                ctx.arc(nd.x, nd.y, nd.r, 0, Math.PI * 2);
                ctx.fill();
                ctx.strokeStyle = 'rgba(' + p.net + ',' + (0.26 * pl).toFixed(3) + ')';
                ctx.lineWidth = 1;
                ctx.beginPath();
                ctx.arc(nd.x, nd.y, nd.r + 3, 0, Math.PI * 2);
                ctx.stroke();
            }
        }

        function paint(time) {
            var p = pal(season);
            ctx.clearRect(0, 0, W, H);
            drawStreams(time, p);
            drawNetwork(time, p);
            for (var i = 0; i < parts.length; i++) {
                drawParticle(parts[i], time, p);
            }
        }

        function loop(t) {
            if (!live) {
                return;
            }
            paint(t);
            raf = window.requestAnimationFrame(loop);
        }

        function start() {
            if (live || reduceMotion) {
                return;
            }
            live = true;
            raf = window.requestAnimationFrame(loop);
        }

        function stop() {
            live = false;
            if (raf) {
                window.cancelAnimationFrame(raf);
                raf = 0;
            }
        }

        function updateHud() {
            var hud = document.getElementById('season-hud');
            if (!hud) {
                return;
            }
            var state = hud.querySelector('.hud-state');
            if (state) {
                state.textContent = pal(season).name;
            }
            var btns = hud.querySelectorAll('[data-season]');
            for (var i = 0; i < btns.length; i++) {
                if (btns[i].getAttribute('data-season') === season) {
                    btns[i].classList.add('on');
                } else {
                    btns[i].classList.remove('on');
                }
            }
            var cycleBtn = hud.querySelector('[data-cycle]');
            if (cycleBtn) {
                if (cycleTimer) {
                    cycleBtn.classList.add('on');
                    cycleBtn.title = '四季循环中（20 秒一换），再点一次暂停';
                } else {
                    cycleBtn.classList.remove('on');
                    cycleBtn.title = '每 20 秒自动轮换四季';
                }
            }
        }

        // persist=true 时把选择写进 localStorage，下次进来还是这个季节
        function setSeason(key, persist, fade) {
            if (!PALETTE[key]) {
                return;
            }
            if (persist) {
                storeSet('campus_season', key);
            }
            if (key === season) {
                updateHud();
                return;
            }
            var doApply = function () {
                season = key;
                document.documentElement.setAttribute('data-season', key);
                buildParticles();
                if (!live) {
                    paint(0);
                }
                updateHud();
                try {
                    document.dispatchEvent(new CustomEvent('seasonchange', {detail: {season: key, name: pal(key).name}}));
                } catch (e) {
                }
            };
            if (fade === false || reduceMotion) {
                doApply();
                return;
            }
            // 先淡出旧画面再换，避免两套粒子瞬间跳变
            canvas.style.transition = 'opacity .2s ease';
            canvas.style.opacity = '0';
            window.setTimeout(function () {
                doApply();
                canvas.style.opacity = '1';
            }, 200);
        }

        function toggleCycle(on) {
            if (cycleTimer) {
                window.clearInterval(cycleTimer);
                cycleTimer = 0;
            }
            if (on) {
                storeSet('campus_season_cycle', '1');
                cycleTimer = window.setInterval(function () {
                    // 后台标签页不推进，回来接着转
                    if (document.visibilityState !== 'visible') {
                        return;
                    }
                    var idx = ORDER.indexOf(season);
                    setSeason(ORDER[(idx + 1) % ORDER.length], false, true);
                }, CYCLE_MS);
            } else {
                storeSet('campus_season_cycle', '0');
            }
            updateHud();
        }

        function bindHud() {
            var hud = document.getElementById('season-hud');
            if (!hud) {
                return;
            }
            var btns = hud.querySelectorAll('[data-season]');
            for (var i = 0; i < btns.length; i++) {
                btns[i].addEventListener('click', function () {
                    if (cycleTimer) {
                        toggleCycle(false);
                    }
                    setSeason(this.getAttribute('data-season'), true, true);
                });
            }
            var cycleBtn = hud.querySelector('[data-cycle]');
            if (cycleBtn) {
                cycleBtn.addEventListener('click', function () {
                    toggleCycle(!cycleTimer);
                });
            }
        }

        /* ---- 初始化 ---- */
        // 支持 /?season=spring 直接指定季节（截图、演示、分享链接都方便）
        var urlSeason = null;
        var urlCycle = false;
        try {
            var qs = new URLSearchParams(window.location.search);
            urlSeason = qs.get('season');
            urlCycle = qs.get('cycle') === '1';
        } catch (e) {
            urlSeason = null;
            urlCycle = false;
        }
        season = urlSeason && PALETTE[urlSeason] ? urlSeason : storeGet('campus_season');
        if (!season || !PALETTE[season]) {
            season = monthSeason();
        }
        document.documentElement.setAttribute('data-season', season);
        resize();
        bindHud();
        updateHud();
        if (urlCycle || storeGet('campus_season_cycle') === '1') {
            toggleCycle(true);
        }

        // 切到后台就停帧，回来再续，避免白烧 CPU
        document.addEventListener('visibilitychange', function () {
            if (document.visibilityState === 'visible') {
                start();
            } else {
                stop();
            }
        });

        // 窗口变化时重建粒子（防抖，拖动窗口不会疯狂重建）
        var resizeTimer = 0;
        window.addEventListener('resize', function () {
            if (resizeTimer) {
                window.clearTimeout(resizeTimer);
            }
            resizeTimer = window.setTimeout(resize, 160);
        });

        if (reduceMotion) {
            paint(0);
        } else {
            start();
        }
    }

    /* ---------------- 8) 顶部滚动进度条 + 导航吸顶态 ----------------
       滚动时：顶部 3px 渐变条按滚动比例增长；导航栏越过 8px 后加深阴影。
       用 requestAnimationFrame 节流，滚动事件不会拖慢页面。 */
    function initScrollFx() {
        var bar = document.getElementById('scroll-progress');
        if (!bar) {
            bar = document.createElement('div');
            bar.id = 'scroll-progress';
            bar.setAttribute('aria-hidden', 'true');
            document.body.appendChild(bar);
        }
        var nav = document.querySelector('.nav');
        var ticking = false;

        function update() {
            ticking = false;
            var doc = document.documentElement;
            var scrollTop = window.pageYOffset || doc.scrollTop || 0;
            var total = doc.scrollHeight - doc.clientHeight;
            var ratio = total > 0 ? Math.min(Math.max(scrollTop / total, 0), 1) : 0;

            bar.style.width = (ratio * 100).toFixed(2) + '%';
            // 还没滚动时隐藏，避免顶部多一根线影响观感
            if (scrollTop > 4) {
                bar.classList.add('on');
            } else {
                bar.classList.remove('on');
            }
            if (nav) {
                if (scrollTop > 8) {
                    nav.classList.add('is-scrolled');
                } else {
                    nav.classList.remove('is-scrolled');
                }
            }
        }

        function onScroll() {
            if (ticking) {
                return;
            }
            ticking = true;
            window.requestAnimationFrame(update);
        }

        window.addEventListener('scroll', onScroll, {passive: true});
        window.addEventListener('resize', onScroll, {passive: true});
        update();
    }

    /* ---------------- 9) 卡片 3D 微倾斜 + 内部跟随柔光 ----------------
       鼠标横向移动 → 卡片绕 Y 轴轻微转动；纵向 → 绕 X 轴转动，幅度都很小，
       只在有真实鼠标的设备上启用，触屏与省电模式自动跳过。 */
    function initCardTilt() {
        if (reduceMotion || !window.matchMedia) {
            return;
        }
        if (!window.matchMedia('(hover: hover) and (pointer: fine)').matches) {
            return;
        }
        var cards = document.querySelectorAll('.cat-card, .order-card');

        Array.prototype.forEach.call(cards, function (card) {
            // pointermove 只记录目标坐标，样式写入统一放到 rAF 里，避免高频写样式拖帧
            var pending = null;
            var raf = 0;

            function flush() {
                raf = 0;
                if (!pending) {
                    return;
                }
                var rect = card.getBoundingClientRect();
                if (rect.width && rect.height) {
                    var px = (pending.x - rect.left) / rect.width;
                    var py = (pending.y - rect.top) / rect.height;
                    card.style.setProperty('--mx', (px * 100).toFixed(1) + '%');
                    card.style.setProperty('--my', (py * 100).toFixed(1) + '%');
                    card.style.setProperty('--ty', ((px - 0.5) * 8).toFixed(2) + 'deg');
                    card.style.setProperty('--tx', ((0.5 - py) * 6).toFixed(2) + 'deg');
                }
                pending = null;
            }

            card.addEventListener('pointermove', function (event) {
                pending = {x: event.clientX, y: event.clientY};
                if (!raf) {
                    raf = window.requestAnimationFrame(flush);
                }
            }, {passive: true});
            card.addEventListener('pointerleave', function () {
                if (raf) {
                    window.cancelAnimationFrame(raf);
                    raf = 0;
                }
                pending = null;
                card.style.setProperty('--ty', '0deg');
                card.style.setProperty('--tx', '0deg');
            });
        });
    }

    /* ---------------- 10) 小节标题下的绿线，进入视口时从左长出 ---------------- */
    function initTitleLine() {
        var titles = document.querySelectorAll('.section-head h2');
        if (!titles.length) {
            return;
        }
        if (!('IntersectionObserver' in window) || reduceMotion) {
            Array.prototype.forEach.call(titles, function (t) {
                t.classList.add('line-grow');
            });
            return;
        }
        var io = new IntersectionObserver(function (entries) {
            entries.forEach(function (entry) {
                if (entry.isIntersecting) {
                    entry.target.classList.add('line-grow');
                    io.unobserve(entry.target);
                }
            });
        }, {threshold: 0.5});
        Array.prototype.forEach.call(titles, function (t) {
            io.observe(t);
        });
        // 兜底：1.6 秒后仍未触发的标题直接显示，保证不会缺一条线
        setTimeout(function () {
            Array.prototype.forEach.call(titles, function (t) {
                t.classList.add('line-grow');
            });
        }, 1600);
    }

    /* ---------------- 11) 图片性能：异步解码 + 信息流大图懒加载 ---------------- */
    function initImagePerf() {
        var imgs = document.querySelectorAll('img');
        Array.prototype.forEach.call(imgs, function (img) {
            // 不阻塞主线程解码；头像等首屏小图也受益
            if (!img.decoding) {
                img.decoding = 'async';
            }
            // 信息流 / 卡片里的内容大图懒加载，头像保持即时显示
            var inFeed = img.closest('.moment-imgs, .order-card, .review-item, .moment-card, .chat-msg');
            if (inFeed && !img.classList.contains('chat-ava') && !img.classList.contains('moment-ava')) {
                img.loading = 'lazy';
            }
        });
    }

    /* ---------------- 12) 头像加载失败兜底：隐藏裂图，露出占位底色 ---------------- */
    function initAvatarFallback() {
        document.addEventListener('error', function (e) {
            var t = e.target;
            if (t && t.tagName === 'IMG') {
                t.style.display = 'none';
            }
        }, true);
    }

    /* ---------------- 13) 导航可滑动：滚轮横向滚动 + 按住拖动 + 左右箭头 ---------------- */
    function initNavScroll() {
        var wrap = document.querySelector('.nav-scroll');
        if (!wrap) { return; }
        var links = wrap.querySelector('.nav-links');
        if (!links) { return; }
        var arrowL = wrap.querySelector('.nav-arrow-left');
        var arrowR = wrap.querySelector('.nav-arrow-right');

        function overflowing() {
            return links.scrollWidth - links.clientWidth > 1;
        }
        function measureOverflow() {
            wrap.classList.remove('has-overflow');
            if (overflowing()) {
                wrap.classList.add('has-overflow');
                // 加上箭头后菜单区变窄，若此刻已放得下就不用显示箭头
                if (!overflowing()) { wrap.classList.remove('has-overflow'); }
            }
        }
        function update() {
            var max = links.scrollWidth - links.clientWidth;
            wrap.classList.toggle('can-left', links.scrollLeft > 2);
            wrap.classList.toggle('can-right', links.scrollLeft < max - 2);
        }
        function step(dir) {
            var amount = Math.max(160, Math.round(links.clientWidth * 0.6));
            links.scrollBy({ left: dir * amount, behavior: 'smooth' });
        }
        if (arrowL) { arrowL.addEventListener('click', function () { step(-1); }); }
        if (arrowR) { arrowR.addEventListener('click', function () { step(1); }); }

        // 鼠标滚轮：在导航上滚 = 横向滑动导航
        links.addEventListener('wheel', function (e) {
            if (!overflowing()) { return; }
            var delta = Math.abs(e.deltaX) > Math.abs(e.deltaY) ? e.deltaX : e.deltaY;
            if (!delta) { return; }
            e.preventDefault();
            links.scrollLeft += delta;
        }, { passive: false });

        // 按住鼠标左右拖动
        var dragging = false, moved = false, startX = 0, startLeft = 0;
        links.addEventListener('pointerdown', function (e) {
            if (e.pointerType === 'touch' || e.button !== 0 || !overflowing()) { return; }
            dragging = true;
            moved = false;
            startX = e.clientX;
            startLeft = links.scrollLeft;
        });
        window.addEventListener('pointermove', function (e) {
            if (!dragging) { return; }
            var dx = e.clientX - startX;
            if (!moved && Math.abs(dx) > 5) {
                moved = true;
                links.classList.add('is-dragging');
            }
            if (moved) {
                links.scrollLeft = startLeft - dx;
            }
        });
        function endDrag() {
            if (!dragging) { return; }
            dragging = false;
            links.classList.remove('is-dragging');
            if (moved) {
                // 拖完松手不算点击，避免误跳页面
                var swallow = function (ev) { ev.preventDefault(); ev.stopPropagation(); };
                links.addEventListener('click', swallow, true);
                setTimeout(function () { links.removeEventListener('click', swallow, true); }, 0);
            }
            moved = false;
        }
        window.addEventListener('pointerup', endDrag);
        window.addEventListener('pointercancel', endDrag);

        links.addEventListener('scroll', update, { passive: true });
        window.addEventListener('resize', function () { measureOverflow(); update(); });

        // 链接不参与原生拖拽，否则按住滑动会拖出链接幽灵图
        Array.prototype.forEach.call(links.querySelectorAll('a'), function (a) { a.draggable = false; });

        measureOverflow();
        // 当前页面对应的菜单项先滑到可见位置（如进入「随手拍」页时自动露出 📷 随手拍）
        var activeLink = links.querySelector('a.on');
        if (activeLink && overflowing()) {
            var target = activeLink.offsetLeft - (links.clientWidth - activeLink.offsetWidth) / 2;
            links.scrollLeft = Math.max(0, Math.min(target, links.scrollWidth - links.clientWidth));
        }
        update();
    }

    /* ---------------- 启动 ---------------- */
    function boot() {
        try { initReveal(); } catch (e) { }
        try { initNavGlide(); } catch (e) { }
        try { initNavScroll(); } catch (e) { }
        try { initRipple(); } catch (e) { }
        try { initCountUp(); } catch (e) { }
        try { initHeroParallax(); } catch (e) { }
        try { initPetFollow(); } catch (e) { }
        try { initCapybara(); } catch (e) { }
        try { initSeasons(); } catch (e) { }
        try { initScrollFx(); } catch (e) { }
        try { initCardTilt(); } catch (e) { }
        try { initTitleLine(); } catch (e) { }
        try { initImagePerf(); } catch (e) { }
        try { initAvatarFallback(); } catch (e) { }
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', boot);
    } else {
        boot();
    }
})();
