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
    role          VARCHAR(16)  NOT NULL COMMENT 'STUDENT / ADMIN',
    user_type     VARCHAR(16)  DEFAULT NULL COMMENT '平台身份：TAKER 接单者 / PUBLISHER 发布者',
    verified      TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '是否实名认证通过',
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
