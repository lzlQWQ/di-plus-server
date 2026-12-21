# DiPlus MySQL 初始化脚本说明

本目录维护 DiPlus 后端通用底座的 MySQL 8.x 全量初始化脚本，默认数据库名为 `di_plus`（字符集 `utf8mb4`，排序规则 `utf8mb4_0900_as_cs`）。

## 脚本清单

| 文件路径 | 用途 |
| :--- | :--- |
| `di_plus.sql` | DiPlus 底座主库全量结构与初始化数据（共 35 张表：10 张系统管理表 + 25 张公共支撑表） |
| `xxl-job/3.4.2/tables_xxl_job.sql` | XXL-JOB 3.4.2 调度中心官方建表脚本（按需部署定时任务调度中心时导入） |

## 底座表清单（35 张）

### 系统管理（10 张）

- `department`：部门表（树形结构，内置默认根部门 `id=1`「总公司」）
- `user`：后台用户表（归属 `department_id`，内置默认超级管理员 `admin`）
- `position`：岗位表
- `role`：角色表（内置系统管理员角色 `ADMIN`）
- `menu`：菜单与权限表（含系统管理、部门管理与支撑模块基础菜单）
- `role_menu`：角色菜单关联表
- `role_data_scope`：角色数据权限范围表（支持全部、本部门、本部门及以下、指定部门、仅本人）
- `user_role`：用户角色关联表
- `user_group`：用户组表
- `user_group_member`：用户组成员表

### 公共支撑（25 张）

- 配置与字典：`config`、`dict`、`dict_data`
- 审计与日志：`operate_log`、`login_log`、`error_log`、`data_change_log`、`password_log`、`login_fail`
- 文件与消息：`file`、`business_message`、`mail_template`、`feedback`
- 文档与更新日志：`help_doc`、`help_doc_catalog`、`help_doc_relation`、`help_doc_view_record`、`change_log`
- 通用基础设施：`code_generator_config`、`serial_number`、`serial_number_record`、`reload_item`、`reload_result`、`heart_beat_record`、`table_column`

## 初始化步骤

1. 创建数据库：
   ```sql
   CREATE DATABASE IF NOT EXISTS `di_plus` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_as_cs;
   ```
2. 导入 `di_plus.sql`。
3. 如需启用分布式任务调度，另行建库导入 `xxl-job/3.4.2/tables_xxl_job.sql`。
