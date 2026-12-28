-- 公司自动化配置。升级前备份，按版本顺序在目标 DI Plus 库执行一次；不修改原业务单据及授权。
-- 单库即一个公司配置边界，档案中的开票公司、部门与仓库不划分新的账号空间。
-- 安装后确认仅一行，版本为 1，settings 为空对象。无显式值的开关均由后端解释为关闭。
-- MySQL DDL 隐式提交。异常时停写，回退本批应用及版本记录，按升级前备份恢复，不重复执行。
CREATE TABLE business_automation (
    id bigint(20) unsigned NOT NULL COMMENT '配置主键',
    settings json NOT NULL COMMENT '公司自动化策略参数',
    version int unsigned NOT NULL DEFAULT 1 COMMENT '并发版本',
    create_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    CONSTRAINT chk_business_automation_single CHECK (id = 1),
    CONSTRAINT chk_business_automation_values CHECK (JSON_TYPE(settings) = 'OBJECT' AND version > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='公司自动化配置';

SET @business_automation_id = (SELECT COALESCE(MAX(id), 0) FROM business_automation);
SET @business_automation_id = @business_automation_id + 1;
INSERT INTO business_automation (id, settings, create_time)
VALUES (@business_automation_id, JSON_OBJECT(), CURRENT_TIMESTAMP);
