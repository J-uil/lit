-- ============================================================
-- 校园接单服务平台 · 数据库初始化脚本（MySQL 8）
-- 说明：项目启动时会由 JPA（ddl-auto=update）自动建表，
--       本脚本仅用于「手动建库 / 查看表结构 / 答辩讲解」。
-- 默认连接：localhost:3306  用户名 root  密码 root
-- ============================================================

CREATE DATABASE IF NOT EXISTS campus_order_platform
    DEFAULT CHARACTER SET utf8mb4
    COLLATE utf8mb4_general_ci;

USE campus_order_platform;

-- 1. 用户表（学生 + 管理员）
CREATE TABLE IF NOT EXISTS t_user (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    username      VARCHAR(32)  NOT NULL COMMENT '登录账号',
    password      VARCHAR(100) NOT NULL COMMENT 'BCrypt 密文',
    nickname      VARCHAR(40)  DEFAULT NULL COMMENT '昵称',
    phone         VARCHAR(20)  DEFAULT NULL COMMENT '手机号',
    avatar        VARCHAR(255) DEFAULT NULL COMMENT '头像路径',
    student_no    VARCHAR(32)  DEFAULT NULL COMMENT '学号',
    college       VARCHAR(60)  DEFAULT NULL COMMENT '学院',
    role          VARCHAR(16)  NOT NULL COMMENT 'STUDENT / ADMIN',
    user_type     VARCHAR(16)  DEFAULT NULL COMMENT '平台身份：TAKER 接单者 / PUBLISHER 发布者',
    gender        VARCHAR(16)  DEFAULT 'UNKNOWN' COMMENT '性别：MALE 男 / FEMALE 女 / UNKNOWN 未设置',
    verified      TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '是否实名认证通过',
    gender_verified TINYINT(1) NOT NULL DEFAULT 0 COMMENT '性别是否经管理员审核确认',
    gender_verified_at DATETIME(6) DEFAULT NULL COMMENT '性别认证时间',
    super_admin TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否超级管理员',
    profile_updated_at DATETIME(6) DEFAULT NULL COMMENT '最近一次资料修改时间（15 天冷静期）',
    credit_score  INT          NOT NULL DEFAULT 100 COMMENT '信用分',
    status        VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE / BANNED',
    created_at    DATETIME(6)  NOT NULL COMMENT '注册时间',
    last_login_at DATETIME(6)  DEFAULT NULL COMMENT '最后登录时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_username (username)
) ENGINE = InnoDB COMMENT ='用户表';

-- 2. 服务分类表（代拿 / 代跑腿 / 代写 / 代处理）
CREATE TABLE IF NOT EXISTS t_category (
    id          BIGINT        NOT NULL AUTO_INCREMENT,
    code        VARCHAR(32)   NOT NULL COMMENT '分类编码',
    name        VARCHAR(40)   NOT NULL COMMENT '分类名称',
    icon        VARCHAR(20)   DEFAULT NULL COMMENT '图标',
    description VARCHAR(200)  DEFAULT NULL COMMENT '说明',
    base_price  DECIMAL(10,2) DEFAULT 0.00 COMMENT '建议起步价',
    price_range VARCHAR(40)   DEFAULT NULL COMMENT '参考价格区间，如 ¥3-8/件',
    sort_order  INT           DEFAULT 0,
    enabled     TINYINT(1)    NOT NULL DEFAULT 1,
    PRIMARY KEY (id),
    UNIQUE KEY uk_category_code (code)
) ENGINE = InnoDB COMMENT ='服务分类表';

-- 3. 实名认证表
CREATE TABLE IF NOT EXISTS t_realname_auth (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    user_id        BIGINT       NOT NULL COMMENT '申请人',
    real_name      VARCHAR(40)  NOT NULL COMMENT '真实姓名',
    id_card        VARCHAR(32)  NOT NULL COMMENT '身份证号',
    student_no     VARCHAR(32)  NOT NULL COMMENT '学号',
    college        VARCHAR(60)  DEFAULT NULL COMMENT '院系',
    card_image     VARCHAR(200) DEFAULT NULL COMMENT '学生证照片路径',
    face_image     VARCHAR(200) DEFAULT NULL COMMENT '本人自拍照片路径',
    face_status    VARCHAR(16)  DEFAULT NULL COMMENT 'PASS/MANUAL/FAIL/DEMO',
    face_similarity DOUBLE      DEFAULT NULL COMMENT '人脸相似度 0~100',
    face_gender    VARCHAR(8)   DEFAULT NULL COMMENT 'AI 预测性别 MALE/FEMALE/UNKNOWN',
    face_gender_score DOUBLE    DEFAULT NULL COMMENT '性别预测置信度 0~1',
    confirmed_gender VARCHAR(8) DEFAULT NULL COMMENT '管理员确认的性别',
    face_provider  VARCHAR(60)  DEFAULT NULL COMMENT '识别引擎',
    face_detail    VARCHAR(300) DEFAULT NULL COMMENT '核验说明',
    status         VARCHAR(16)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/APPROVED/REJECTED',
    reject_reason  VARCHAR(200) DEFAULT NULL COMMENT '驳回原因',
    submit_time    DATETIME(6)  NOT NULL COMMENT '提交时间',
    audit_time     DATETIME(6)  DEFAULT NULL COMMENT '审核时间',
    auditor        VARCHAR(32)  DEFAULT NULL COMMENT '审核人',
    PRIMARY KEY (id),
    UNIQUE KEY uk_auth_user (user_id),
    CONSTRAINT fk_auth_user FOREIGN KEY (user_id) REFERENCES t_user (id)
) ENGINE = InnoDB COMMENT ='实名认证表';

-- 4. 服务订单表
CREATE TABLE IF NOT EXISTS t_order (
    id               BIGINT        NOT NULL AUTO_INCREMENT,
    order_no         VARCHAR(32)   NOT NULL COMMENT '订单编号',
    title            VARCHAR(60)   NOT NULL COMMENT '需求标题',
    description      TEXT          NOT NULL COMMENT '需求详情',
    category_id      BIGINT        NOT NULL COMMENT '服务分类',
    publisher_id     BIGINT        NOT NULL COMMENT '发布者',
    accepter_id      BIGINT        DEFAULT NULL COMMENT '接单者',
    pickup_address   VARCHAR(100)  DEFAULT NULL COMMENT '取件/起点',
    delivery_address VARCHAR(100)  DEFAULT NULL COMMENT '送达/终点',
    reward           DECIMAL(10,2) NOT NULL COMMENT '报酬',
    deadline         DATETIME(6)   DEFAULT NULL COMMENT '截止时间',
    status           VARCHAR(16)   NOT NULL DEFAULT 'PENDING' COMMENT '订单状态',
    finish_proof     TEXT          DEFAULT NULL COMMENT '完成说明',
    created_at       DATETIME(6)   NOT NULL,
    accepted_at      DATETIME(6)   DEFAULT NULL,
    submitted_at     DATETIME(6)   DEFAULT NULL,
    completed_at     DATETIME(6)   DEFAULT NULL,
    cancelled_at     DATETIME(6)   DEFAULT NULL,
    cancel_reason    VARCHAR(200)  DEFAULT NULL,
    view_count       INT           NOT NULL DEFAULT 0 COMMENT '浏览次数',
    PRIMARY KEY (id),
    UNIQUE KEY uk_order_no (order_no),
    KEY idx_order_status (status),
    KEY idx_order_publisher (publisher_id),
    KEY idx_order_accepter (accepter_id),
    CONSTRAINT fk_order_category FOREIGN KEY (category_id) REFERENCES t_category (id),
    CONSTRAINT fk_order_publisher FOREIGN KEY (publisher_id) REFERENCES t_user (id),
    CONSTRAINT fk_order_accepter FOREIGN KEY (accepter_id) REFERENCES t_user (id)
) ENGINE = InnoDB COMMENT ='服务订单表';

-- 5. 订单操作日志表（接单透明化的核心）
CREATE TABLE IF NOT EXISTS t_order_log (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    order_id    BIGINT      NOT NULL,
    operator_id BIGINT      DEFAULT NULL COMMENT '操作人，系统任务为空',
    action      VARCHAR(24) NOT NULL COMMENT 'CREATE/ACCEPT/START/SUBMIT/CONFIRM/CANCEL/VIOLATION...',
    content     VARCHAR(300) DEFAULT NULL COMMENT '操作说明',
    created_at  DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_log_order (order_id, created_at),
    CONSTRAINT fk_log_order FOREIGN KEY (order_id) REFERENCES t_order (id),
    CONSTRAINT fk_log_operator FOREIGN KEY (operator_id) REFERENCES t_user (id)
) ENGINE = InnoDB COMMENT ='订单操作日志表';

-- 6. 浏览记录表
CREATE TABLE IF NOT EXISTS t_browse_history (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    user_id    BIGINT      NOT NULL,
    order_id   BIGINT      NOT NULL,
    viewed_at  DATETIME(6) NOT NULL COMMENT '最近浏览时间',
    view_times INT         NOT NULL DEFAULT 1 COMMENT '浏览次数',
    PRIMARY KEY (id),
    UNIQUE KEY uk_browse_user_order (user_id, order_id),
    KEY idx_browse_time (viewed_at),
    CONSTRAINT fk_browse_user FOREIGN KEY (user_id) REFERENCES t_user (id),
    CONSTRAINT fk_browse_order FOREIGN KEY (order_id) REFERENCES t_order (id)
) ENGINE = InnoDB COMMENT ='浏览记录表';

-- 7. 违约记录表
CREATE TABLE IF NOT EXISTS t_violation (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    user_id     BIGINT       NOT NULL COMMENT '被记录用户',
    order_id    BIGINT       DEFAULT NULL,
    type        VARCHAR(24)  NOT NULL COMMENT 'ACCEPTER_ABANDON/PUBLISHER_ABANDON/TIMEOUT/FAKE_ORDER',
    reason      VARCHAR(300) DEFAULT NULL,
    score_delta INT          NOT NULL COMMENT '信用分变化',
    operator    VARCHAR(32)  DEFAULT NULL,
    created_at  DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    KEY idx_violation_user (user_id),
    CONSTRAINT fk_violation_user FOREIGN KEY (user_id) REFERENCES t_user (id),
    CONSTRAINT fk_violation_order FOREIGN KEY (order_id) REFERENCES t_order (id)
) ENGINE = InnoDB COMMENT ='违约记录表';

-- 8. 评价表
CREATE TABLE IF NOT EXISTS t_review (
    id           BIGINT      NOT NULL AUTO_INCREMENT,
    order_id     BIGINT      NOT NULL,
    from_user_id BIGINT      NOT NULL COMMENT '评价人',
    to_user_id   BIGINT      NOT NULL COMMENT '被评价人',
    rating       INT         NOT NULL COMMENT '1-5 星',
    content      VARCHAR(300) DEFAULT NULL,
    created_at   DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_review_to (to_user_id),
    CONSTRAINT fk_review_order FOREIGN KEY (order_id) REFERENCES t_order (id),
    CONSTRAINT fk_review_from FOREIGN KEY (from_user_id) REFERENCES t_user (id),
    CONSTRAINT fk_review_to FOREIGN KEY (to_user_id) REFERENCES t_user (id)
) ENGINE = InnoDB COMMENT ='互评表';

-- 9. 系统公告表
CREATE TABLE IF NOT EXISTS t_announcement (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    title      VARCHAR(80) NOT NULL,
    content    TEXT        NOT NULL,
    publisher  VARCHAR(32) DEFAULT NULL,
    top_flag   TINYINT(1)  NOT NULL DEFAULT 0 COMMENT '是否置顶',
    views      INT         NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id)
) ENGINE = InnoDB COMMENT ='系统公告表';

-- 10. 举报表
CREATE TABLE IF NOT EXISTS t_report (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    order_id      BIGINT       DEFAULT NULL,
    reporter_id   BIGINT       NOT NULL COMMENT '举报人',
    target_id     BIGINT       DEFAULT NULL COMMENT '被举报人',
    reason        VARCHAR(60)  NOT NULL,
    detail        TEXT         DEFAULT NULL,
    status        VARCHAR(16)  NOT NULL DEFAULT 'PENDING',
    handle_remark VARCHAR(200) DEFAULT NULL,
    handler       VARCHAR(32)  DEFAULT NULL,
    created_at    DATETIME(6)  NOT NULL,
    handled_at    DATETIME(6)  DEFAULT NULL,
    PRIMARY KEY (id),
    KEY idx_report_status (status),
    CONSTRAINT fk_report_order FOREIGN KEY (order_id) REFERENCES t_order (id),
    CONSTRAINT fk_report_reporter FOREIGN KEY (reporter_id) REFERENCES t_user (id),
    CONSTRAINT fk_report_target FOREIGN KEY (target_id) REFERENCES t_user (id)
) ENGINE = InnoDB COMMENT ='举报表';

-- 11. 订单沟通表（买家 / 卖家 / 管理员三方，按订单分房间）
CREATE TABLE IF NOT EXISTS t_chat_message (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    order_id   BIGINT       NOT NULL COMMENT '所属订单（房间）',
    sender_id  BIGINT       NOT NULL COMMENT '发送人',
    content    VARCHAR(500) NOT NULL COMMENT '消息内容',
    risk_flag  TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '是否命中敏感词',
    hit_words  VARCHAR(200) DEFAULT NULL COMMENT '命中的敏感词',
    risk_handled TINYINT(1) NOT NULL DEFAULT 0 COMMENT '预警是否已处理',
    risk_handler VARCHAR(32) DEFAULT NULL COMMENT '处理人',
    risk_handle_at DATETIME(6) DEFAULT NULL COMMENT '处理时间',
    risk_remark VARCHAR(200) DEFAULT NULL COMMENT '处理备注',
    created_at DATETIME(6)  NOT NULL COMMENT '发送时间',
    PRIMARY KEY (id),
    KEY idx_chat_order (order_id),
    KEY idx_chat_risk (risk_flag, risk_handled),
    CONSTRAINT fk_chat_order FOREIGN KEY (order_id) REFERENCES t_order (id),
    CONSTRAINT fk_chat_sender FOREIGN KEY (sender_id) REFERENCES t_user (id)
) ENGINE = InnoDB COMMENT ='订单沟通消息表';

-- 12. 聊天已读位置表（未读统计）
CREATE TABLE IF NOT EXISTS t_chat_read_mark (
    id             BIGINT      NOT NULL AUTO_INCREMENT,
    user_id        BIGINT      NOT NULL,
    order_id       BIGINT      NOT NULL,
    last_message_id BIGINT     NOT NULL DEFAULT 0 COMMENT '已读到的最后一条消息 id',
    read_at        DATETIME(6) DEFAULT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_chat_read_user_order (user_id, order_id),
    CONSTRAINT fk_read_user FOREIGN KEY (user_id) REFERENCES t_user (id),
    CONSTRAINT fk_read_order FOREIGN KEY (order_id) REFERENCES t_order (id)
) ENGINE = InnoDB COMMENT ='聊天已读位置表';

-- 13. 独立客服会话表
CREATE TABLE IF NOT EXISTS t_support_conversation (
    id                BIGINT      NOT NULL AUTO_INCREMENT,
    student_id        BIGINT      NOT NULL COMMENT '咨询学生',
    title             VARCHAR(100) NOT NULL COMMENT '咨询主题',
    status            VARCHAR(16) NOT NULL DEFAULT 'OPEN' COMMENT 'OPEN / CLOSED',
    created_by        VARCHAR(32) DEFAULT NULL COMMENT '发起人账号',
    created_at        DATETIME(6) NOT NULL,
    closed_at         DATETIME(6) DEFAULT NULL,
    admin_last_read_id BIGINT     NOT NULL DEFAULT 0,
    student_last_read_id BIGINT   NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_support_status (status),
    CONSTRAINT fk_support_student FOREIGN KEY (student_id) REFERENCES t_user (id)
) ENGINE = InnoDB COMMENT ='独立客服会话表';

-- 14. 客服消息表
CREATE TABLE IF NOT EXISTS t_support_message (
    id             BIGINT      NOT NULL AUTO_INCREMENT,
    conversation_id BIGINT     NOT NULL,
    sender_id      BIGINT      NOT NULL,
    content        VARCHAR(500) NOT NULL,
    risk_flag      TINYINT(1)  NOT NULL DEFAULT 0,
    hit_words      VARCHAR(200) DEFAULT NULL,
    created_at     DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_support_msg_conv (conversation_id),
    CONSTRAINT fk_support_msg_conv FOREIGN KEY (conversation_id) REFERENCES t_support_conversation (id),
    CONSTRAINT fk_support_msg_sender FOREIGN KEY (sender_id) REFERENCES t_user (id)
) ENGINE = InnoDB COMMENT ='客服消息表';

-- ============================================================
-- 已有数据库升级语句（如果是旧库，可手动执行下面这些 ALTER）
-- ============================================================
-- ALTER TABLE t_user
--   ADD COLUMN avatar VARCHAR(255) NULL,
--   ADD COLUMN student_no VARCHAR(32) NULL,
--   ADD COLUMN college VARCHAR(60) NULL,
--   ADD COLUMN gender_verified TINYINT(1) NOT NULL DEFAULT 0,
--   ADD COLUMN gender_verified_at DATETIME(6) NULL,
--   ADD COLUMN profile_updated_at DATETIME(6) NULL;
-- ALTER TABLE t_realname_auth
--   ADD COLUMN face_image VARCHAR(200) NULL,
--   ADD COLUMN face_status VARCHAR(16) NULL,
--   ADD COLUMN face_similarity DOUBLE NULL,
--   ADD COLUMN face_gender VARCHAR(8) NULL,
--   ADD COLUMN face_gender_score DOUBLE NULL,
--   ADD COLUMN confirmed_gender VARCHAR(8) NULL,
--   ADD COLUMN face_provider VARCHAR(60) NULL,
--   ADD COLUMN face_detail VARCHAR(300) NULL;
-- ALTER TABLE t_chat_message
--   ADD COLUMN risk_flag TINYINT(1) NOT NULL DEFAULT 0,
--   ADD COLUMN hit_words VARCHAR(200) NULL,
--   ADD COLUMN risk_handled TINYINT(1) NOT NULL DEFAULT 0,
--   ADD COLUMN risk_handler VARCHAR(32) NULL,
--   ADD COLUMN risk_handle_at DATETIME(6) NULL,
--   ADD COLUMN risk_remark VARCHAR(200) NULL;

-- 公共聊天室（大厅）消息：发布者 / 接单者 / 管理员 / 超级管理员共用一个聊天室
CREATE TABLE IF NOT EXISTS t_lobby_message (
    id BIGINT NOT NULL AUTO_INCREMENT,
    sender_id BIGINT NOT NULL,
    content VARCHAR(300) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_lobby_created (created_at),
    CONSTRAINT fk_lobby_sender FOREIGN KEY (sender_id) REFERENCES t_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='公共聊天室消息';

-- 随手拍（类朋友圈）：一条动态可带最多 9 张图，配文 500 字，其他人可点赞、评论
CREATE TABLE IF NOT EXISTS t_moment (
    id BIGINT NOT NULL AUTO_INCREMENT,
    author_id BIGINT NOT NULL,
    content VARCHAR(500) NULL,
    image_urls VARCHAR(1200) NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_moment_created (created_at),
    CONSTRAINT fk_moment_author FOREIGN KEY (author_id) REFERENCES t_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='随手拍动态';

CREATE TABLE IF NOT EXISTS t_moment_like (
    id BIGINT NOT NULL AUTO_INCREMENT,
    moment_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_moment_user (moment_id, user_id),
    CONSTRAINT fk_like_moment FOREIGN KEY (moment_id) REFERENCES t_moment (id),
    CONSTRAINT fk_like_user FOREIGN KEY (user_id) REFERENCES t_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='随手拍点赞';

CREATE TABLE IF NOT EXISTS t_moment_comment (
    id BIGINT NOT NULL AUTO_INCREMENT,
    moment_id BIGINT NOT NULL,
    author_id BIGINT NOT NULL,
    content VARCHAR(300) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_mc_moment (moment_id),
    CONSTRAINT fk_mc_moment FOREIGN KEY (moment_id) REFERENCES t_moment (id),
    CONSTRAINT fk_mc_author FOREIGN KEY (author_id) REFERENCES t_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='随手拍评论';

-- ============================================================
-- 意向交易模块：商品 + 意向订单
-- ============================================================

-- 商品表：卖家发布的可售服务/物品
CREATE TABLE IF NOT EXISTS t_product (
    id          BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    product_no  VARCHAR(32)   NOT NULL COMMENT '商品编号',
    title       VARCHAR(60)   NOT NULL COMMENT '标题',
    description TEXT          NOT NULL COMMENT '描述',
    price       DECIMAL(10,2) NOT NULL COMMENT '标价（元）',
    seller_id   BIGINT        NOT NULL COMMENT '卖家',
    status      VARCHAR(16)   NOT NULL DEFAULT 'ON_SALE' COMMENT 'ON_SALE 在售 / RESERVED 已预留 / OFF_SALE 售出下架',
    stock       INT           NOT NULL DEFAULT 1 COMMENT '可售数量',
    created_at  DATETIME(6)   NOT NULL,
    updated_at  DATETIME(6)   DEFAULT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_product_no (product_no),
    KEY idx_product_seller (seller_id),
    KEY idx_product_status (status),
    CONSTRAINT fk_product_seller FOREIGN KEY (seller_id) REFERENCES t_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品表';

-- 意向订单表：买家发起意向 → 卖家确认/拒绝 → 买家确认完成 → 取消
CREATE TABLE IF NOT EXISTS t_trade_order (
    id            BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    order_no      VARCHAR(32)   NOT NULL COMMENT '订单编号',
    buyer_id      BIGINT        NOT NULL COMMENT '买家',
    seller_id     BIGINT        NOT NULL COMMENT '卖家',
    product_id    BIGINT        NOT NULL COMMENT '商品',
    status        VARCHAR(16)   NOT NULL DEFAULT 'INTENT' COMMENT 'INTENT/CONFIRMED/REJECTED/COMPLETED/CANCELLED',
    message       VARCHAR(200)  DEFAULT NULL COMMENT '买家留言',
    created_at    DATETIME(6)   NOT NULL,
    confirmed_at  DATETIME(6)   DEFAULT NULL,
    rejected_at   DATETIME(6)   DEFAULT NULL,
    completed_at  DATETIME(6)   DEFAULT NULL,
    cancelled_at  DATETIME(6)   DEFAULT NULL,
    cancel_reason VARCHAR(200) DEFAULT NULL COMMENT '取消原因',
    -- MySQL 8 生成列唯一索引兜底：仅 CONFIRMED 行占用 product_id，
    -- 同一商品最多一笔确认（预留）订单；NULL 不参与唯一约束，其余状态不冲突。
    reserved_flag BIGINT GENERATED ALWAYS AS
        (CASE WHEN status = 'CONFIRMED' THEN product_id ELSE NULL END) VIRTUAL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_trade_order_no (order_no),
    UNIQUE KEY uk_product_reserved (reserved_flag),
    KEY idx_trade_buyer (buyer_id),
    KEY idx_trade_seller (seller_id),
    KEY idx_trade_product (product_id),
    CONSTRAINT fk_trade_buyer FOREIGN KEY (buyer_id) REFERENCES t_user (id),
    CONSTRAINT fk_trade_seller FOREIGN KEY (seller_id) REFERENCES t_user (id),
    CONSTRAINT fk_trade_product FOREIGN KEY (product_id) REFERENCES t_product (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='意向订单表';
