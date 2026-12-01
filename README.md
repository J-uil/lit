# 校园接单服务平台（campus-order-platform）

一个面向大学生的校园互助接单平台，服务类型覆盖 **代拿 / 代跑腿 / 代写 / 代处理**。
学生可以发布需求、抢单接单、提交完成说明、双方互评；管理员可以在后台完成实名认证审核、订单监管、违约与举报处理、公告发布和数据看板。

> 全站服务端渲染（Thymeleaf），不依赖前端框架；代码中带有完整中文注释，适合课程作业、毕业设计与答辩演示。

---

## 一、技术栈

| 层次 | 选型 |
|---|---|
| 运行环境 | JDK 21（IntelliJ IDEA 自带 `ms-21.0.12.1` 即可） |
| 框架 | **Spring Boot 4.1.1**（Spring MVC 7 / Spring Data JPA） |
| 数据库 | **MySQL 8.0**（`jdbc:mysql://localhost:3306/campus_order_platform`） |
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
| 首页 | `/` | 英雄区 + 平台统计（累计需求/待接单/已完成/实名人数/累计浏览）+ 四大服务分类 + 最新待接需求 + 平台保障 |
| 订单大厅 | `/orders` | 状态 Tab、关键词/分类/状态筛选、每页 8 条分页 |
| 订单详情 | `/orders/{id}` | 状态条、报酬、元数据、需求描述、**全流程操作日志时间轴**、双方互评、举报入口、参与方信用条 |
| 发布需求 | `/orders/new` | 四类服务单选卡片、表单校验、未实名禁止提交 |
| 我的订单 | `/my/orders` | 「我发布的 / 我接的单」双 Tab + 表格 + 分页 + 统计卡 |
| **浏览记录** | `/my/history` | 浏览过的需求去重统计 + 累计次数 + 每次浏览时间（“几分钟前”） |
| **实名认证** | `/my/auth` | 三步流程条、学生证照片上传、待审核/驳回原因/已认证脱敏信息展示 |
| 个人中心 | `/my/profile` | 信用条、昵称与手机号修改、收到的评价、违约记录、评分与浏览统计 |
| 公告 | `/announcements`、`/announcements/{id}` | 公告列表（置顶标记）+ 正文详情 |
| 登录 / 注册 | `/login`、`/register` | 注册即登录可用，首次使用需实名认证 |

### 管理端（后台）

| 页面 | 路径 | 说明 |
|---|---|---|
| 数据看板 | `/admin/dashboard` | 8 个 KPI + 近 7 天订单柱状图 + 订单状态环图 + 服务类型玫瑰图（ECharts）+ 最新订单 + 待审核认证 + 热门订单排行 |
| 用户管理 | `/admin/users` | 关键词/状态查询、信用分加减（带原因）、封禁/解封 |
| 实名认证审核 | `/admin/auths` | 待审核/已通过/已驳回筛选、学生证大图查看、通过/驳回（可填原因） |
| 订单监管 | `/admin/orders` | 全量订单查询、状态筛选、进入详情 |
| 订单详情 | `/admin/orders/{id}` | 订单完整信息 + 不可删除的操作日志 + 互评 + 参与方信用 + **强制取消** |
| 违约记录 | `/admin/violations` | 逃单/中途取消/超时等违约明细与扣分 |
| 举报处理 | `/admin/reports` | 待处理/已处理/驳回筛选，填写处理说明 |
| **浏览记录** | `/admin/browse` | 全站浏览明细（用户 × 订单去重、浏览次数）+ 热门订单排行 |
| 系统公告 | `/admin/announcements` | 发布公告（支持置顶）、置顶切换、删除 |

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
4. **自动确认兜底**
   接单者提交满 24 小时发布者仍未确认，系统定时任务自动确认，避免“发布者拖着不确认”造成接单者白干。
5. **信用分与违约记录**
   | 行为 | 后果 |
   |---|---|
   | 接单后放弃（逃单） | 扣 **10** 分，订单回到大厅，写违约记录 |
   | 发布者被接单后取消 | 扣 **5** 分，写违约记录 |
   | 超过截止时间仍无人接单 | 订单标记超时（不影响信用） |
   | 信用分 < 60 / 未实名 / 被封禁 | 禁止发布与接单 |
6. **实名认证前置**
   发布和接单都要求实名认证通过，认证资料（姓名、身份证、学号、学生证照片）仅管理员可见，前台只展示“已实名认证”标识，个人页面对身份证做脱敏。
7. **举报与管理员介入**
   任意一方可对订单发起举报，管理员在后台处理并回填说明，形成闭环。

---

## 四、目录结构

```
campus-order-platform/
├── campus-order-platform.jar        # 可直接运行的打包产物
├── pom.xml                          # Spring Boot 4.1.1 + Java 21
├── README.md                        # 本文件
├── 项目说明.md                       # 需求 / 设计 / 实现 / 测试说明（答辩用）
├── sql/
│   └── init.sql                     # 建库建表脚本（也可由 JPA 自动建表）
├── uploads/                         # 上传目录（学生证照片），映射为 /uploads/**
│   └── demo-student-card.svg        # 演示用占位学生证
├── logs/                            # 运行日志（打包时已排除）
└── src/main/
    ├── java/com/campus/order/
    │   ├── CampusOrderApplication.java   # 启动类（@EnableScheduling）
    │   ├── common/        # 枚举与工具：Role/UserStatus/AuthStatus/OrderStatus/OrderAction/ViolationType/ReportStatus、BizException、TimeUtil、PageUtil
    │   ├── entity/        # 10 张表实体：User、RealNameAuth、Category、ServiceOrder、OrderLog、BrowseHistory、Violation、Review、Announcement、Report
    │   ├── repository/    # Spring Data JPA 仓储接口
    │   ├── dto/           # OrderForm（发布需求表单）
    │   ├── service/       # UserService、OrderService、AnnouncementService、ReportService、StatsService、UploadService、ScheduledTaskService
    │   ├── config/        # 拦截器、WebConfig、全局异常、当前用户注入、演示数据初始化
    │   └── controller/    # AuthController、HomeController、OrderController、MyController、AdminController
    └── resources/
        ├── application.yml
        ├── static/css/    # app.css（前台）、admin.css（后台）
        ├── static/js/     # echarts.min.js（离线）
        └── templates/     # 学生端 9 个 + 后台 9 个 + fragments
```

---

## 五、快速启动

### 方式一：IDEA 运行（推荐，便于改代码）

1. IDEA 打开项目根目录，等待 Maven 依赖下载完成。
2. Project SDK 选 JDK 21，Language level 21。
3. 确认 MySQL 服务已启动，root 密码为 `root`（如不同，改 `application.yml`）。
4. 运行 `CampusOrderApplication`，控制台出现 `Started CampusOrderApplication` 即成功。
5. 浏览器访问 <http://localhost:8080>。

### 方式二：直接运行 jar

```bash
# 1) 建库（只需一次；表由 JPA 自动创建）
"C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -uroot -proot < sql\init.sql

# 2) 启动
java -jar campus-order-platform.jar
```
> 项目自带的 Maven 命令（需先设置 `JAVA_HOME` 指向 JDK 21）：
> ```bash
> set JAVA_HOME=C:\Users\%USERNAME%\.jdks\ms-21.0.12.1
> mvn -DskipTests package
> ```

### 演示账号

| 账号 | 密码 | 身份 | 演示用途 |
|---|---|---|---|
| `admin` | `admin123` | 管理员 | 登录后自动进入 `/admin/dashboard` |
| `student01` | `123456` | 罗锦涛 | 已实名、信用 100，接单主力 |
| `student02` | `123456` | 李哲 | 已实名、信用 95，发布者 |
| `student03` | `123456` | 王雨 | **初始未实名 + 有一条待审核认证**，用于演示后台审核 |
| `student04` | `123456` | 陈晨 | 已实名、信用 90，有一条历史违约记录 |

首次启动时 `DataInitializer` 会自动写入：4 个服务分类、5 个账号、9 个覆盖全部状态的示例订单及配套日志、浏览记录、2 条公告、1 条待处理举报。
**数据库已有用户时不会重复初始化**，需要重造数据可删除数据库后重启。

---

## 六、关键配置（application.yml）

| 配置 | 默认值 | 说明 |
|---|---|---|
| `server.port` | 8080 | 端口占用可改这里 |
| `server.servlet.session.timeout` | 120m | 登录会话时长 |
| `server.servlet.session.tracking-modes` | cookie | 只用 Cookie 跟踪会话，避免 URL 里出现 `;jsessionid` 导致路由异常 |
| `spring.datasource.url` | `...campus_order_platform...` | 数据库地址 |
| `spring.datasource.username/password` | root / root | 改成你本机密码 |
| `spring.jpa.hibernate.ddl-auto` | update | 自动建表/补字段 |
| `spring.servlet.multipart.max-file-size` | 5MB | 学生证照片上限 |
| `campus.upload-dir` | uploads | 上传目录（相对运行目录） |

---

## 七、数据表一览

| 表 | 说明 |
|---|---|
| `t_user` | 用户（学生/管理员）、信用分、实名标记、封禁状态 |
| `t_realname_auth` | 实名认证（真实姓名、身份证、学号、院系、学生证照片、审核状态与驳回原因） |
| `t_category` | 服务分类（代拿/代跑腿/代写/代处理，含起步价与排序） |
| `t_order` | 订单（编号、状态、报酬、截止时间、取送地址、各节点时间戳、完成说明、浏览次数） |
| `t_order_log` | 订单操作日志（透明化核心，只增不删） |
| `t_browse_history` | 浏览记录（用户 + 订单唯一，浏览次数累加） |
| `t_violation` | 违约记录（类型、原因、扣分、关联订单） |
| `t_review` | 双方互评（1–5 星 + 文字） |
| `t_announcement` | 系统公告（置顶、浏览量） |
| `t_report` | 举报（原因、说明、处理状态与处理备注） |

---

## 八、常见问题

1. **启动报 `Access denied for user 'root'`**：改 `application.yml` 里的密码；或确认 MySQL80 服务已启动。
2. **8080 端口被占用**：改 `server.port`，或结束占用进程。
3. **页面能开但学生证图片不显示**：确认运行目录下存在 `uploads/`，且 `campus.upload-dir` 未被改到不存在的位置。
4. **首次登录后台没有数据**：说明数据库不是空的（跳过了初始化），可先备份再清库，或手动执行 `sql/init.sql` 之外的清空语句。
5. **中文乱码**：数据库已使用 `utf8mb4`，连接串带 `characterEncoding=utf8`；若自行建库请沿用 `sql/init.sql`。

---

本项目仅用于课程学习与毕业设计演示，禁止用于真实交易场景。
