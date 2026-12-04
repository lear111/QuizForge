-- 账号表。user_id 是长期稳定的账号标识，供会话和后续业务数据关联。
CREATE TABLE users (
    user_id BIGINT NOT NULL AUTO_INCREMENT,

    -- 保留用户注册时输入的大小写，用于页面显示。
    username VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,

    -- 数据库自动生成小写比较值，用于登录查询和用户名去重。
    username_normalized VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin
        GENERATED ALWAYS AS (LOWER(username)) STORED,

    -- 保存密码的编码哈希。
    password_hash VARCHAR(255) CHARACTER SET ascii NOT NULL,

    -- 由应用写入 UTC 创建时间。
    created_at DATETIME(6) NOT NULL,

    PRIMARY KEY (user_id),

    -- 即使注册请求并发到达，Alice 和 alice 也只能创建一个账号。
    UNIQUE KEY uk_users_username_normalized (username_normalized)
) ENGINE=InnoDB;