# 校园接单服务平台（campus-order-platform）

一个面向大学生的校园互助接单平台，服务类型覆盖 **代拿 / 代跑腿 / 代写 / 代处理**。
学生可以发布需求、抢单接单、提交完成说明（可附送达照片）、双方互评；还可以在站内 **聊天交友、发随手拍、逛闲置集市、看社团活动、失物招领、查信誉分排行榜**；管理员可以在后台完成实名认证审核、订单监管、违约与举报处理、公告发布、客服会话和数据看板。

> 全站服务端渲染（Thymeleaf），不依赖前端框架；代码中带有完整中文注释，适合课程作业、毕业设计与答辩演示。
> 支持 **MySQL 8** 正常部署，也支持 **H2 离线演示模式**（无需装数据库，双击即可跑）。

---

## 一、技术栈

| 层次 | 选型 |
|---|---|
| 运行环境 | JDK 21（IntelliJ IDEA 自带 `ms-21.0.12.1` 即可） |
| 框架 | **Spring Boot 4.1.1**（Spring MVC 7 / Spring Data JPA） |
| 数据库 | **MySQL 8.0**（`jdbc:mysql://localhost:3306/campus_order_platform`）；可选 **H2 2.3.232** 文件库离线运行 |
| 模板引擎 | **Thymeleaf 3.1**（服务端渲染，非前后端分离） |
| ORM | Spring Data JPA + Hibernate 7（`ddl-auto: update` 自动建表） |
| 密码加密 | `spring-security-crypto` 的 BCrypt（不引入整套 Security 过滤器链） |
| 图表 | ECharts 5.5.1（已本地化在 `static/js/echarts.min.js`，**离线可用**） |
| 构建 | Maven（IDEA 自带 Maven 3.9.x） |

---

## 二、功能清单

### 学生端（前台）

| 页面 | 路径 | 说明 |
|---|---|---|
| 首页 | `/` | 英雄区（信任徽章 + 热门参考价条）+ 平台统计（累计需求/待接单/已完成/实名人数/累计浏览）+ 四大服务分类（带校内参考价角标）+ 最新待接需求 + 平台保障 |
| 订单大厅 | `/orders` | 状态 Tab、关键词/分类/状态筛选、每页 8 条分页 |
| 订单详情 | `/orders/{id}` | 状态条、报酬、元数据（含**买家/卖家性别徽章**）、需求描述、**送达照片**、**全流程操作日志时间轴**、**三方订单沟通（买家·卖家·管理员）**、双方互评、举报入口、参与方信用条 |
| 发布需求 | `/orders/new` | 四类服务单选卡片、**校内参考价卡片 + 报酬输入联动提示**、表单校验、未实名禁止提交 |
| 我的订单 | `/my/orders` | 「我发布的 / 我接的单」双 Tab + 表格 + 分页 + 统计卡 + **⬇ 导出交易明细（CSV）** |
| 浏览记录 | `/my/history` | 浏览过的需求去重统计 + 累计次数 + 每次浏览时间（“几分钟前”） |
| 实名认证 | `/my/auth` | 三步流程条、学生证照片 + 本人自拍上传、人脸核验结果、待审核/驳回原因/已认证脱敏信息展示 |
| 个人中心 | `/my/profile` | 信用条、昵称与手机号修改（15 天冷静期）、收到的评价、违约记录、评分与浏览统计 |
| 公告 | `/announcements`、`/announcements/{id}` | 公告列表（置顶标记）+ 正文详情 |
| **闲置集市** | `/market` | 校园二手/闲置商品卡片墙（带实拍图、成色、价格、状态），可进入频道聊天 |
| **市集聊天** | `/market/chat` | 左侧商品频道列表，右侧聊天室；登录用户可发言 |
| **社团活动** | `/clubs` | 带实拍图的卡片网格（社团角标、状态标签、讨论条数），点击进入讨论区 |
| **社团讨论区** | `/clubs/{id}/discuss` | 左侧切换活动、右侧讨论；右上角可播放**本场活动实拍视频**（小播放器 + 放大弹层，支持全屏） |
| **失物招领** | `/lostfound` | 瀑布流卡片墙 + 实拍照片 + 每条失物挂一个共享留言板 |
| **信誉分排行榜** | `/ranking` | 全体普通用户按信用分排名，展示学院与**学号脱敏**、本人当前名次 |
| **聊天** | `/chat` | 群聊大厅（`?room=lobby`）与私聊（`?to={用户id}`）合并为一个页面；导航显示未读角标，2 秒轮询刷新 |
| **好友搜索** | `/friends/search` | 按昵称/账号搜索同学、发送好友申请、接受/拒绝/删除好友 |
| **用户主页** | `/u/{id}` | 查看同学资料、发起私聊、加好友 |
| **随手拍** | `/moments` | 发布图文动态（最多 9 张图）、点赞、评论、删除；页面带**背景音乐播放器（单曲循环）** |
| **在线客服** | `/my/support` | 不依赖订单的独立咨询会话，可与管理员客服工作台对话 |
| 登录 / 注册 | `/login`、`/register` | 注册即登录可用，首次使用需实名认证；学号 11 位、手机号 11 位、身份证 18 位校验 |

### 管理端（后台）

导航栏「退出」右侧显示「⚙ 后台管理」入口，仅管理员 / 超级管理员可见（悬停提示区分身份）。

| 页面 | 路径 | 说明 |
|---|---|---|
| 数据看板 | `/admin/dashboard` | 8 个 KPI + 近 7 天订单柱状图 + 订单状态环图 + 服务类型玫瑰图（ECharts）+ 最新订单 + 待审核认证 + 热门订单排行 |
| 用户管理 | `/admin/users` | 关键词/状态查询、信用分加减（带原因）、封禁/解封 |
| 实名认证审核 | `/admin/auths` | 待审核/已通过/已驳回筛选、学生证大图与自拍查看、人脸核验结果、通过时确认性别、驳回可填原因 |
| 订单监管 | `/admin/orders` | 全量订单查询、状态筛选、进入详情，**⬇ 按当前筛选导出交易明细（CSV）** |
| 订单详情 | `/admin/orders/{id}` | 订单完整信息 + 不可删除的操作日志 + 互评 + 参与方信用 + **强制取消** + 「💬 进入订单沟通」 |
| 订单沟通 | `/admin/chat` | 左侧全部带沟通记录的订单会话列表，右侧聊天室；管理员以「管理员」身份发言，买家/卖家实时可见 |
| 消息检索 | `/admin/chat/search` | 按关键词 / 订单 / 发送人 / 日期 / 仅预警筛选，`GET /admin/chat/export` 导出 UTF-8 BOM CSV |
| 敏感词预警 | `/admin/chat/alerts` | 命中敏感词的消息预警列表，可填备注并标记已处理 |
| 客服工作台 | `/admin/support` | 不依赖订单的独立客服会话，可主动选择学生发起咨询、回复、结束会话 |
| 违约记录 | `/admin/violations` | 逃单/中途取消/超时等违约明细与扣分 |
| 举报处理 | `/admin/reports` | 待处理/已处理/驳回筛选，填写处理说明 |
| 浏览记录 | `/admin/browse` | 全站浏览明细（用户 × 订单去重、浏览次数）+ 热门订单排行 |
| 系统公告 | `/admin/announcements` | 发布公告（支持置顶）、置顶切换、删除 |
| 导出数据（Word） | `/admin/export/docx` | 顶栏一键下载 `.docx` 报告（平台概览 + 用户信息 + 订单明细 + 最近 100 条沟通记录） |

### 全站通用

| 能力 | 说明 |
|---|---|
| AI 助手 | 页面右下角悬浮入口，`POST /api/ai/chat`。采用「关键词打分 + 平台知识库 + 登录用户订单统计」规则式实现，**完全离线可跑**，不依赖任何第三方大模型 API |
| 导航栏横向滑动 | 菜单项较多时，导航区支持左右箭头、鼠标滚轮横滚、按住拖动、触屏滑动，始终保持单行不换行 |
| 未读角标 | `static/js/notify.js` 定时拉取 `/chat/unread`，在导航「💬 聊天」上显示群聊 + 私聊未读总数 |
| 交易明细 CSV 导出 | 学生端「我的订单」与后台「订单监管」均可导出 UTF-8 BOM CSV |

---

## 三、接单透明化 & 防逃单机制（核心设计）

平台把“口头约定”变成“可追溯的订单状态机”，双方在同一个页面上看到同一份事实：

1. **订单状态机**
   `PENDING 待接单 → ACCEPTED 已接单 → IN_PROGRESS 进行中 → SUBMITTED 待确认 → COMPLETED 已完成`
   异常分支：`CANCELLED 已取消`、`TIMEOUT 已超时`。任何一步都不允许跳级。
2. **全流程操作日志（`t_order_log`）**
   发布、接单、开始、提交、确认、取消、超时、违约、管理员介入都会写一条日志（操作人 + 动作 + 说明 + 时间），订单详情页渲染成时间轴，**只增不删**，双方与管理员看到的是同一份记录。
3. **提交—确认双确认制**
   接单者必须填写“完成说明”才能提交；发布者确认后才算完成并进入互评。任一环节缺失，订单都不会自动结算。
   提交完成时可附一张**送达照片**（选填，jpg/png/gif/webp，≤5MB），发布者在订单详情里点开就能核对是否送到了正确地址。
4. **自动确认兜底**
   接单者提交满 24 小时发布者仍未确认，系统定时任务自动确认，避免“发布者拖着不确认”造成接单者白干。
5. **定时任务（`ScheduledTaskService`）**
   - 每 10 分钟扫描超过截止时间仍未被接单的订单 → 标记 `TIMEOUT`；
   - 每 10 分钟扫描提交满 24 小时仍未确认的订单 → 自动确认；
   - 每 10 分钟扫描超过 **48 小时**仍未被卖家确认的意向交易订单 → 自动取消。
6. **信用分与违约记录**
   | 行为 | 后果 |
   |---|---|
   | 接单后放弃（逃单） | 扣 **10** 分，订单回到大厅，写违约记录 |
   | 发布者被接单后取消 | 扣 **5** 分，写违约记录 |
   | 超过截止时间仍无人接单 | 订单标记超时（不影响信用） |
   | 信用分 < 60 / 未实名 / 被封禁 | 禁止发布与接单 |
7. **实名认证前置**
   发布和接单都要求实名认证通过，认证资料（姓名、身份证、学号、学生证照片）仅管理员可见，前台只展示“已实名认证”标识，个人页面对身份证做脱敏。
8. **举报与管理员介入**
   任意一方可对订单发起举报，管理员在后台处理并回填说明，形成闭环。

---

## 四、校园社区模块

### 4.1 聊天（群聊 + 私聊合并）

- 入口：导航「💬 聊天」→ `/chat`。
  - `?room=lobby`：群聊大厅，所有登录用户可见；
  - `?to={用户id}`：与某位同学的私聊（需互为好友，或通过用户主页/好友列表进入）。
- 消息接口：`GET /chat/{peerId}/messages`、`POST /chat/{peerId}/messages`；大厅：`GET/POST /lobby/messages`、`GET /lobby/unread`、`POST /lobby/clear`。
- 未读统计：`GET /chat/unread` 汇总群聊 + 私聊未读数，`notify.js` 定时刷新导航角标。
- 好友：`/friends/search` 搜索用户，`POST /friends/request/{id}`、`/friends/accept/{id}`、`/friends/reject/{id}`、`/friends/remove/{id}`；用户主页 `/u/{id}`。

### 4.2 随手拍（朋友圈）

- `/moments`：发布图文动态（最多 9 张图、单图 ≤5MB，总请求 ≤60MB）、点赞、评论、删除自己的动态。
- 背景音乐：页面顶部**液态玻璃播放器**（播放/暂停、上一首、下一首、进度条、跳转 QQ 音乐），音频 `static/audio/zhiji.ogg` 单曲循环播放。
- 相关表：`t_moment`、`t_moment_like`、`t_moment_comment`。

### 4.3 闲置集市 / 社团活动 / 失物招领

| 模块 | 路径 | 交互 |
|---|---|---|
| 闲置集市 | `/market` | 商品卡片（实拍图 + 成色 + 价格 + 状态标签）；`/market/chat` 按商品分频道的聊天，`POST /market/chat/{id}/send` |
| 社团活动 | `/clubs` | 带实拍图的卡片网格，卡片显示讨论条数；`/clubs/{id}/discuss` 讨论区，`POST /clubs/{id}/discuss/send` |
| 社团活动视频 | `/clubs/{id}/discuss` 右上角 | 播放本场活动的实拍 MP4（`static/videos/club-*.mp4`），小窗 + 放大弹层，支持暂停、进度拖动、全屏 |
| 失物招领 | `/lostfound` | 瀑布流卡片墙 + 实拍照片（`static/images/lost/`）+ 每条失物的留言板 `POST /lostfound/{id}/message` |

三个入口共用同一套顶部导航与背景图（`static/images/backgrounds/clubs-bg.jpg` + `.platform-bg`）。

### 4.4 信誉分排行榜

- `GET /ranking`：按信用分从高到低列出全体普通用户（不含管理员），展示排名、头像、昵称、学院、**脱敏学号**（保留前 8 位，末尾 3 位显示为 `***`，如 `20230101***`）、信用分；当前登录用户高亮显示自己的名次。

---

## 五、商品与意向交易订单（`/trade/**`）

面向“闲置物品 / 服务打包”的轻量交易流程，与主订单（`t_order`）互不影响。

1. **商品发布**：`GET /trade/products` 商品列表（在售），`POST /trade/products` 发布商品。
2. **意向订单流程**：
   `INTENT 意向中 → CONFIRMED 已确认 → COMPLETED 已完成`
   异常分支：`REJECTED 已拒绝`、`CANCELLED 已取消`。
   - 买家 `POST /trade/orders/intent` 发起意向；
   - 卖家 `POST /trade/orders/{id}/confirm` 确认（商品转为 `RESERVED 已预留`，其余意向单失效）或 `/reject` 拒绝；
   - 买家 `POST /trade/orders/{id}/complete` 确认完成（商品转为 `OFF_SALE 已售出/下架`）；
   - 任一方 `POST /trade/orders/{id}/cancel` 取消。
3. **并发与一致性**：状态合法性由 `OrderStatusMachine` 统一校验；商品库存/预留用 **悲观锁 + 事务 + 数据库唯一索引**（MySQL 8 生成列 `reserved_flag`）兜底，防止同一商品被两笔订单同时锁定。
4. **超时兜底**：意向单超过 **48 小时**未被卖家确认，定时任务自动取消。
5. **列表与详情**：`GET /trade/orders` 我的交易订单、`GET /trade/orders/{id}` 订单详情（含鉴权，仅买卖双方可见）。
6. **单元测试**：`src/test/java/com/campus/order/TradeOrderServiceTest.java` 覆盖状态流转与超时取消。

---

## 六、校内参考价体系与界面优化

- **服务分类参考价**：`Category.priceRange`（如 `¥3-8/件`、`¥5-12/单`、`¥30-150/份`、`¥10-30/次`），随分类一起展示。
- **首页**：标题上方信任徽章（实名认证 / 全程留痕 / 反逃单机制 / 校内行情价）+ 搜索框下方热门价格条。
- **发布需求页**：右侧「校内参考价」卡片列出四类行情；选中服务类型后，报酬输入框下方联动显示该类型的参考价提示。
- **老库平滑升级**：`DataInitializer.refreshCategories()` 启动时按分类编码更新描述、起步价与参考价区间，不改动业务数据。
- **导航栏可横向滑动**：`ui.js` 的 `initNavScroll()` 检测溢出后显示 `‹` / `›` 箭头，支持滚轮横滚、按住拖动、触屏滑动；导航保持单行不换行。
- **后台管理入口**：放在导航「退出」按钮右侧，仅 `ADMIN` 可见，悬停提示区分「管理员后台 / 超级管理员后台」。

---

## 七、目录结构

```
campus-order-platform/
├── pom.xml                          # Spring Boot 4.1.1 + Java 21
├── README.md                        # 本文件
├── 项目说明.md                       # 需求 / 设计 / 实现 / 测试说明（答辩用）
├── 使用说明.txt                      # 离线运行包使用说明
├── 背景音乐修改说明.txt               # 随手拍背景音乐修改记录
├── sql/
│   └── init.sql                     # 建库建表脚本（也可由 JPA 自动建表）
├── scripts/                         # 冒烟/流程自测脚本（可选）
├── uploads/                         # 上传目录（学生证照片、送达照片等），映射为 /uploads/**
│   └── demo-student-card.svg        # 演示用占位学生证
└── src/main/
    ├── java/com/campus/order/
    │   ├── CampusOrderApplication.java   # 启动类（@EnableScheduling）
    │   ├── common/        # 枚举与工具：Role/UserType/UserStatus/Gender/AuthStatus/FaceCheckStatus/OrderStatus/OrderAction/
    │   │                  #   ProductStatus/TradeOrderStatus/ViolationType/ReportStatus/FriendStatus/SupportStatus、BizException、TimeUtil、PageUtil
    │   ├── entity/        # 22 张表实体：User、RealNameAuth、Category、ServiceOrder、OrderLog、BrowseHistory、Violation、Review、
    │   │                  #   Announcement、Report、ChatMessage、ChatReadMark、SupportConversation、SupportMessage、LobbyMessage、
    │   │                  #   Friendship、PrivateMessage、Moment、MomentLike、MomentComment、Product、TradeOrder
    │   ├── repository/    # Spring Data JPA 仓储接口
    │   ├── dto/           # OrderForm（发布需求表单）、FaceCheckResult（人脸核验结果）
    │   ├── service/       # UserService、OrderService、OrderStatusMachine、TradeOrderService、AnnouncementService、ReportService、
    │   │                  #   StatsService、UploadService、ScheduledTaskService、ChatService、FriendService、MomentService、
    │   │                  #   MarketChatService、ClubChatService、LostFoundChatService、AiAssistantService、SensitiveWordService、
    │   │                  #   SupportService、ExportService、DocxService、FaceRecognitionService/BaiduFaceService 等
    │   ├── config/        # 拦截器、WebConfig、全局异常、当前用户注入、SchemaMigrationRunner、DataInitializer（演示数据初始化）
    │   └── controller/    # AuthController、HomeController、OrderController、MyController、AdminController、ExportController、
    │                      #   ChatController、FriendController、LobbyController、MomentController、PlatformController、
    │                      #   RankingController、TradeOrderController、AiAssistantController、ProofCardController
    └── resources/
        ├── application.yml         # MySQL 配置（默认）
        ├── application-h2.yml      # H2 离线演示配置（--spring.profiles.active=h2）
        ├── sql 脚本见根目录 sql/init.sql
        ├── static/
        │   ├── css/               # app.css（前台）、admin.css（后台）
        │   ├── js/                # ui.js、notify.js、chat.js、ai-assistant.js、echarts.min.js（离线）
        │   ├── audio/             # zhiji.ogg（随手拍背景音乐）、audio-bg.mp3、moment-theme.mp3
        │   ├── images/            # 分类图、背景图、失物实拍（lost/）、集市商品图（market/）、社团实拍（clubs/）
        │   ├── videos/            # 社团活动实拍视频（club-*.mp4）
        │   ├── avatars/           # 预置头像
        │   └── backgrounds/       # 大厅背景图
        └── templates/             # 学生端 25 个 + 后台 13 个 + fragments（common / admin）
```

---

## 八、快速启动

### 方式一：IDEA 运行（推荐，便于改代码）

1. IDEA 打开项目根目录，等待 Maven 依赖下载完成。
2. Project SDK 选 JDK 21，Language level 21。
3. 确认 MySQL 服务已启动，root 密码为 `root`（如不同，改 `application.yml`）。
4. 运行 `CampusOrderApplication`，控制台出现 `Started CampusOrderApplication` 即成功。
5. 浏览器访问 <http://localhost:8080>。

### 方式二：直接运行 jar（MySQL）

```bash
# 1) 建库（只需一次；表由 JPA 自动创建）
"C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -uroot -proot < sql\init.sql

# 2) 启动
java -jar campus-order-platform.jar
```

### 方式三：H2 离线演示模式（无需 MySQL）

```bash
java -jar campus-order-platform.jar --spring.profiles.active=h2
```

数据保存在运行目录 `data/campus.mv.db`，首次启动由 `DataInitializer` 自动初始化演示数据。

> 项目自带的 Maven 命令（需先设置 `JAVA_HOME` 指向 JDK 21）：
> ```bash
> set JAVA_HOME=C:\Users\%USERNAME%\.jdks\ms-21.0.12.1
> mvn -DskipTests package
> ```

### 演示账号

| 账号 | 密码 | 身份 | 演示用途 |
|---|---|---|---|
| `admin` | `admin123` | 管理员 | 登录后自动进入 `/admin/dashboard` |
| `whh123` | `12345678` | 超级管理员 | 后台管理入口提示「超级管理员后台」 |
| `student01` | `123456` | 罗锦涛 | 已实名、信用 100，接单主力 |
| `student02` | `123456` | 李哲 | 已实名、信用 95，发布者 |
| `student03` | `123456` | 王雨 | **初始未实名 + 有一条待审核认证**，用于演示后台审核 |
| `student04` | `123456` | 陈晨 | 已实名、信用 90，有一条历史违约记录 |
| `taker01` | `123456` | 周子航 | 接单者，计算机学院，学号 20230101201，已实名 |
| `taker02` | `123456` | 杨思远 | 接单者，机械工程学院，学号 20230215202，已实名 |
| `taker03` | `123456` | 赵一鸣 | 接单者，外国语学院，学号 20230308203，已实名 |
| `taker04` | `123456` | 黄雅琪 | 接单者，经济管理学院，学号 20230412204，已实名 |

四位接单者资料齐全：手机号 11 位、学号 11 位、身份证 18 位（校验位正确），实名认证均为已通过，学生证卡面按本人信息自动生成。

首次启动时 `DataInitializer` 会自动写入：4 个服务分类（带校内参考价）、10 个账号（2 位管理员 + 4 位学生 + 4 位接单者）、9 个覆盖全部状态的示例订单及配套日志、浏览记录、2 条公告、1 条待处理举报，以及好友与私聊示例。
**数据库已有用户时不会重复初始化**，需要重造数据可删除数据库后重启。

---

## 九、关键配置（application.yml）

| 配置 | 默认值 | 说明 |
|---|---|---|
| `server.port` | 8080 | 端口占用可改这里 |
| `server.forward-headers-strategy` | framework | 反向代理 / 内网穿透后按 `X-Forwarded-Proto` 生成正确地址 |
| `server.servlet.session.timeout` | 120m | 登录会话时长 |
| `server.servlet.session.tracking-modes` | cookie | 只用 Cookie 跟踪会话，避免 URL 里出现 `;jsessionid` 导致路由异常 |
| `spring.datasource.url` | `...campus_order_platform...` | 数据库地址 |
| `spring.datasource.username/password` | root / root | 改成你本机密码 |
| `spring.jpa.hibernate.ddl-auto` | update | 自动建表/补字段 |
| `spring.servlet.multipart.max-file-size` | 5MB | 单张图片上限（学生证 / 送达照片 / 随手拍） |
| `spring.servlet.multipart.max-request-size` | 60MB | 随手拍一次最多 9 张图 |
| `campus.upload-dir` | uploads | 上传目录（相对运行目录） |
| `campus.face.api-key` / `secret-key` | 空 | 百度智能云人脸核验密钥（也可用环境变量 `BAIDU_FACE_API_KEY` / `BAIDU_FACE_SECRET_KEY`；留空则为演示模式） |

---

## 十、数据表一览

| 表 | 说明 |
|---|---|
| `t_user` | 用户（学生/管理员/超管）、信用分、实名标记、性别、用户类型、封禁状态 |
| `t_realname_auth` | 实名认证（真实姓名、身份证、学号、院系、学生证照片、自拍、人脸核验结果、审核状态与驳回原因） |
| `t_category` | 服务分类（代拿/代跑腿/代写/代处理，含起步价、**参考价区间 price_range**、排序） |
| `t_order` | 订单（编号、状态、报酬、截止时间、取送地址、各节点时间戳、完成说明、**送达照片**、浏览次数） |
| `t_order_log` | 订单操作日志（透明化核心，只增不删） |
| `t_browse_history` | 浏览记录（用户 + 订单唯一，浏览次数累加） |
| `t_violation` | 违约记录（类型、原因、扣分、关联订单） |
| `t_review` | 双方互评（1–5 星 + 文字） |
| `t_announcement` | 系统公告（置顶、浏览量） |
| `t_report` | 举报（原因、说明、处理状态与处理备注） |
| `t_chat_message` | 订单沟通消息（订单房间、发送人、内容 ≤500 字、时间，买家/卖家/管理员三方共用；含敏感词风险标记字段） |
| `t_chat_read_mark` | 聊天已读位置（按用户记录，用于未读统计） |
| `t_support_conversation` | 客服会话（不依赖订单，学生与管理员客服） |
| `t_support_message` | 客服消息 |
| `t_lobby_message` | 群聊大厅消息 |
| `t_friendship` | 好友关系（申请/接受/拒绝/删除状态） |
| `t_private_message` | 私聊消息 |
| `t_moment` | 随手拍动态（文字、图片列表、作者、时间） |
| `t_moment_like` | 随手拍点赞 |
| `t_moment_comment` | 随手拍评论 |
| `t_product` | 闲置集市商品（标题、价格、成色、图片、状态：在售/已预留/已售出或下架） |
| `t_trade_order` | 意向交易订单（买家、卖家、商品、状态：意向中/已确认/已拒绝/已完成/已取消，含预留唯一索引生成列 `reserved_flag`） |

> `sql/init.sql` 覆盖主流程表；`t_friendship`、`t_private_message` 等后加表由 `ddl-auto: update` 自动创建，旧库首次启动新版本即可自动补表补列。

---

## 十一、既有增强功能

### 11.1 交易明细导出（下载到自己的电脑）

两个入口，点一下浏览器就弹出下载，文件存到**操作者本机**（不落在服务器磁盘上），换一台电脑登录同一平台同样能导：

| 入口 | 地址 | 范围 |
|---|---|---|
| 学生端「我的订单」→ ⬇ 导出交易明细 | `/my/orders/export` | 我发布的 + 我接的全部订单，多一列「我的角色」 |
| 后台「订单监管」→ ⬇ 导出明细 | `/admin/orders/export` | 全站订单，按当前关键字 / 状态筛选导出 |

导出字段：订单号、我的角色（仅学生端）、服务类型、需求标题、买家(发布者)、买家性别、卖家(接单者)、卖家性别、报酬(元)、订单状态、发布时间、截止时间、接单时间、提交时间、完成时间、取消时间、取消原因、完成说明、浏览次数。

技术要点：
- 输出 **UTF-8 CSV（带 BOM）**，Excel / WPS 双击直接打开不乱码，无需额外依赖。
- 响应头 `Content-Disposition: attachment; filename*=UTF-8''…`，文件名形如 `我的交易明细_student01_20261203_1922.csv`。
- 字段按 RFC4180 转义：含逗号/引号加双引号包裹，换行替换为空格，保证一行一条记录。
- 鉴权沿用拦截器：学生只能导自己的订单，后台仅管理员可导全站。

### 11.2 资料冷静期与 Word 数据导出

- **15 天冷静期**：接单者 / 发布者在个人中心修改昵称、手机号、性别后，15 天内不能再次修改；页面会置灰表单并显示「还剩 N 天、某日之后可改」，服务端同样拦截。
- **后台导出数据（Word）**：后台顶栏「退出」旁「⬇ 导出数据」，一键下载 `.docx` 报告（平台概览 + 用户信息 + 订单明细 + 最近 100 条沟通记录），Word / WPS 任意电脑可打开；地址 `GET /admin/export/docx`。

### 11.3 人脸核验与性别认证

- 学生提交实名认证时需额外上传**本人自拍**。服务端调用人脸核验服务，对学生证照片与自拍做人脸比对，并对自拍做性别预测。
- 核验结果（相似度、AI 预测性别、置信度、引擎、说明）写入 `t_realname_auth`，学生端「我的认证」与后台「实名认证审核」均可见。
- **AI 预测只作参考，不会自动写入用户性别**：管理员审核通过时必须在审批表单里选择“确认性别（男/女）”，确认后写入 `t_user.gender` 并置 `gender_verified=true`。未确认则不算性别认证。
- 未配置云密钥时自动降级为**演示模式**：结果按身份证规则推断并明确标注“演示结果，不作为认证依据”，离线包仍可完整走通提交与审核流程。
- **百度智能云接入方式**：配置优先级：环境变量 `BAIDU_FACE_API_KEY` / `BAIDU_FACE_SECRET_KEY` > `application.yml` 的 `campus.face.api-key` / `campus.face.secret-key`；接口 `oauth/2.0/token` 换 token（带缓存）、`rest/2.0/face/v3/detect` 做检测与性别预测、`rest/2.0/face/v3/match` 做人脸比对；`campus.face.match-threshold` 默认 75，低于阈值或接口异常一律转“需人工复核”，绝不阻断提交。
- 抽象为 `FaceRecognitionService` 接口，后续替换为其他厂商无需改业务代码。

### 11.4 聊天后台四项增强

| 能力 | 入口 | 说明 |
|---|---|---|
| 消息检索与导出 | 后台「消息检索」 | 按关键词 / 订单 / 发送人 / 日期 / 仅预警筛选；`GET /admin/chat/export` 导出 UTF-8 BOM CSV |
| 敏感词过滤与预警 | 后台「敏感词预警」 | 默认 `MARK` 只标记不拦截；改成 `BLOCK` 则直接拒绝发送。预警可填备注并标记已处理 |
| 实时性与未读统计 | 订单沟通 / 客服会话 / 统一聊天 | 轮询间隔 2 秒；按用户记录已读位置，会话列表与导航角标显示未读数，打开会话自动已读 |
| 独立客服工作台 | 后台「客服工作台」/ 学生端「在线客服」 | 不依赖订单，管理员可主动选择学生发起咨询，学生可新建咨询，支持结束会话 |

---

## 十二、常见问题

1. **启动报 `Access denied for user 'root'`**：改 `application.yml` 里的密码；或确认 MySQL80 服务已启动。
2. **不想装 MySQL**：用离线模式 `--spring.profiles.active=h2`，数据落在 `data/campus.mv.db`。
3. **8080 端口被占用**：改 `server.port`，或结束占用进程。
4. **页面能开但学生证图片不显示**：确认运行目录下存在 `uploads/`，且 `campus.upload-dir` 未被改到不存在的位置。
5. **首次登录后台没有数据**：说明数据库不是空的（跳过了初始化），可先备份再清库，或手动执行 `sql/init.sql` 之外的清空语句。
6. **中文乱码**：数据库已使用 `utf8mb4`，连接串带 `characterEncoding=utf8`；若自行建库请沿用 `sql/init.sql`。
7. **社团活动视频不播放**：确认 `static/videos/club-*.mp4` 已随源码存在（约 24MB），且浏览器允许自动播放策略下手动点「▶ 开始」。

---

本项目仅用于课程学习与毕业设计演示，禁止用于真实交易场景。