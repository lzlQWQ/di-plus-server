-- 仅新增开放平台对象，不重置角色、应用密钥或调用记录。
CREATE TABLE open_app (
 id bigint unsigned NOT NULL PRIMARY KEY,
 app_id varchar(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL UNIQUE,
 name varchar(40) NOT NULL UNIQUE,
 account_id bigint unsigned NOT NULL UNIQUE,
 key_hash binary(32) DEFAULT NULL,
 enabled tinyint NOT NULL DEFAULT 0,
 rpm int NOT NULL DEFAULT 60,
 success_days int NOT NULL DEFAULT 7,
 failure_days int NOT NULL DEFAULT 30,
 access_level varchar(10) NOT NULL DEFAULT 'READ',
 version int NOT NULL DEFAULT 0,
 create_by bigint unsigned NOT NULL,
 create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
 update_by bigint unsigned NOT NULL,
 update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 key_time datetime DEFAULT NULL
) COMMENT='系统管理 开放平台应用及限速留存策略';
CREATE TABLE open_endpoint (
 app_id bigint unsigned NOT NULL,
 route varchar(255) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 PRIMARY KEY(app_id,route)
) COMMENT='系统管理 开放平台逐接口授权';
CREATE TABLE open_delegate (
 app_id bigint unsigned NOT NULL, user_id bigint unsigned NOT NULL,
 PRIMARY KEY(app_id,user_id)
) COMMENT='系统管理 开放平台指定人员白名单';
CREATE TABLE open_request (
 app_id bigint unsigned NOT NULL,
 request_id varchar(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 PRIMARY KEY(app_id,request_id)
) COMMENT='系统管理 开放平台防重键，独立于日志保留期';
CREATE TABLE open_quota (
 app_id bigint unsigned PRIMARY KEY, bucket bigint NOT NULL, used int NOT NULL
) COMMENT='系统管理 按应用共享分钟计数';
CREATE TABLE open_call (
 id bigint unsigned NOT NULL PRIMARY KEY,
 app_id bigint unsigned NOT NULL,
 request_id varchar(64) CHARACTER SET ascii COLLATE ascii_bin DEFAULT NULL,
 route varchar(255) NOT NULL,
 actor_id bigint unsigned DEFAULT NULL,
 delegated tinyint NOT NULL DEFAULT 0,
 result_code varchar(40) NOT NULL,
 http_status int DEFAULT NULL,
 duration_ms bigint DEFAULT NULL,
 success tinyint NOT NULL DEFAULT 0,
 create_time datetime(3) DEFAULT CURRENT_TIMESTAMP(3),
 KEY idx_app_time(app_id,create_time,id),
 KEY idx_request(app_id,request_id), KEY idx_expiry(success,create_time)
) COMMENT='系统管理 开放平台脱敏调用日志，零号为未知应用';
