# DiPlus 数据库版本迁移

从后端仓库根目录运行。工具使用 Java 21、Maven 和 Flyway，目标为 MySQL 8 的 `di_plus`。业务服务启动时不运行迁移。工具不读取业务进程的连接配置，也不扫描全量初始化、测试数据或 XXL-JOB 脚本。

开发交接可使用仓库内的 [di-plus-migrations Skill](../../../.agents/skills/di-plus-migrations/SKILL.md)，其中列出全量快照、增量脚本与验收需要同步的位置。

## 首次接管

1. 只在全新空库按[初始化步骤](../README.md#全新空库初始化步骤)导入 `di_plus.sql`。该脚本含删表语句。**已有业务数据的库跳过此步。**
2. 为当前终端设置 `DIPLUS_MIGRATION_URL`、`DIPLUS_MIGRATION_USER`、`DIPLUS_MIGRATION_PASSWORD`。URL 格式为 `jdbc:mysql://主机:端口/di_plus`。通过本机凭据管理或部署环境提供账号密码，避免写入仓库和命令历史。
3. 运行只读检查，核对目标实例、版本及待执行脚本。表、字典或菜单缺项时，停止接管，按下方中断处理步骤核实。

```powershell
mvn -f sql/mysql/migration/pom.xml compile exec:java
```

| 已完成的最后一步 | 应核对的基线版本 | 对应脚本 |
| --- | --- | --- |
| 原有 35 张底座表，无字段级权限增量 | `0` | 早期底座 |
| 两张授权表 | `20261221.01` | [字段权限](../261221_字段级权限.sql) |
| 个人授权、字段权限操作 | `20261221.02` | [权限菜单](../261221_字段级权限_菜单.sql) |
| 17 张产品表 | `20261222.01` | [款号管理](../261222_款号管理.sql) |
| 7 个字典目录 | `20261222.02` | [产品字典](../261222_款号管理_字典.sql) |
| 1 个目录、6 个页面、36 个操作 | `20261222.03` | [产品菜单](../261222_款号管理_菜单.sql) |
| 字典键唯一索引 | `20261222.04` | [同分类未删除选项的键唯一，停用仍保留键](versions/V20261222.04__dict_active_key.sql) |
| 主题字典 | `20261222.05` | [追加主题分类，将非空历史主题去重登记，原款号不变](versions/V20261222.05__product_theme.sql) |
| 新增字典选项 | `20261222.06` | [款号档案下增加共享操作，不自动分配权限](versions/V20261222.06__product_option_permission.sql) |
| 4 张物料表 | `20261223.01` | [物料表](versions/V20261223.01__material_schema.sql) |
| 共用计量单位、物料类型、默认流水 | `20261223.02` | [字典与初始规则](versions/V20261223.02__material_dictionaries.sql) |
| 1 个目录、4 个页面、20 个操作 | `20261223.03` | [物料菜单](versions/V20261223.03__material_menu.sql) |
| 通用单号、档案编码来源和导入权限 | `20261223.04` | [归档旧规则并隐藏序列号](versions/V20261223.04__system_code_rules.sql) |
| 面辅料独占明细 | `20261223.05` | [成分、扩展属性、风险评估、图档说明](versions/V20261223.05__material_item_details.sql) |
| 规格、字典、多单位、款号用料及导出和移动权限 | `20261223.06` | [用料快照及物料明细](versions/V20261223.06__material_variants_and_style_snapshots.sql) |
| 面辅料分档、款号技术资料及批量操作 | `20261223.07` | [分档与款号明细](versions/V20261223.07__material_archives_and_product_details.sql) |

4. 完成可恢复备份，核对历史 SQL 和权限关系。经审阅后显式登记**已经完成**的版本。下面示例仅适用于已安装原 36 个产品操作、尚未增加字典键索引的库。使用当前全量脚本的新库应登记 `20261223.07`。只完成字段权限的库应填写 `20261221.02`。工具拒绝与探测结果不符的基线。

```powershell
mvn -f sql/mysql/migration/pom.xml compile exec:java "-Dmigration.action=baseline" "-Dmigration.version=20261222.03"
```

基线登记会创建 `flyway_schema_history` 并写入一条基线记录，不重放此前 SQL。历史表属于迁移工具，单独计数，当前全量快照有 66 张业务及底座表，追加往来单位后为 77 张，另有 1 张历史表。只需登记一次。接管检查覆盖底座表名、两组增量的表名、字段名、基本类型、索引名和已登记的字典、菜单及操作码。长度、默认值、完整索引定义、约束、业务数据和历史归属仍需按原脚本核对。基线以前的脚本没有逐条执行校验值。

## 款号字典升级检查

从 `20261222.03` 升级前，暂停字典及菜单维护，备份主库并记录原有角色菜单关系。先执行以下只读检查，重复键、已存在的同名索引、分类或操作均须先人工核对。已执行过部分增量的库按实际历史继续。

```sql
SELECT dict_id, data_value, COUNT(*) FROM dict_data
WHERE deleted = 0 GROUP BY dict_id, data_value HAVING COUNT(*) > 1;
SHOW INDEX FROM dict_data WHERE Key_name = 'uk_dict_active_value';
SELECT id, deleted FROM dict WHERE dict_code = 'product_theme';
SELECT id, parent_id FROM menu WHERE api_perms = 'product:item:option:add' OR web_perms = 'product:item:option:add';
```

`20261222.04` 对全部字典限制同分类有效键唯一。发现重复时先核对业务引用，不自动删除或合并。索引 DDL 会隐式提交。后续新增主题目录和共享操作，历史非空主题去重导入，保留款号原文。中断时暂停写入并对照历史和各版本完成标志，尤其核对主题分类与历史键是否完整。无法确认一致时从升级前备份恢复，再运行检查与升级。禁止直接删除迁移历史或跳过失败版本。完成后对照[款号验收](../../../docs/02-业务领域/产品领域/款号管理验收.md)，再次运行 `up` 应报告 0 个版本。

## 后续升级

**已执行旧版往来单位脚本的库请先停下。** 如果迁移历史中的 `20261223.01～03` 对应往来单位而非物料，或已手工安装往来单位表、字典或菜单，请先备份，核对历史记录与实际结构，单独制定迁移方案。不要直接执行 `up`、重放脚本或改写历史。

在 `20261223.07` 之后，按顺序执行[往来单位建表、字典与菜单](../README.md#往来单位首期增量升级)（`20261223.08～10`）。

先看版本，再核验历史，最后由操作者确认备份和维护时段后执行。命令逐条运行，任一步失败立即停止。升级含字典、菜单的版本前暂停其他入口对相关表的写入，避免同时按最大 ID 分配主键。

```powershell
mvn -f sql/mysql/migration/pom.xml compile exec:java "-Dmigration.action=status"
mvn -f sql/mysql/migration/pom.xml compile exec:java "-Dmigration.action=validate"
mvn -f sql/mysql/migration/pom.xml compile exec:java "-Dmigration.action=up"
mvn -f sql/mysql/migration/pom.xml compile exec:java "-Dmigration.action=status"
```

- `status` 显示当前版本和各脚本状态。未接管时只显示探测结果。已接管时同时校验历史。
- `validate` 允许待执行版本，检查已执行增量的校验值和缺失版本。核对失败后不要继续。
- `up` 只执行待升级版本。重复运行且没有新版本时执行数为 0。脚本中的会话变量在同一文件内生效。
- [款号管理验收](../../../docs/02-业务领域/产品领域/款号管理验收.md)提供历史查询和权限验证步骤。脚本不授予业务角色权限。

## 新增版本与失败恢复

新 SQL 放入 [versions](versions/README.md)，例如 `V20261224.01__add_item_index.sql`。文件名使用有效日期和两位序号 01 至 99，版本高于已发布的最高版本。一天内按依赖顺序递增。已发布版本不重命名、不修改，纠错另加版本。同步领域设计、增量入口及验收说明。全量脚本当前基线为 `20261223.07`，后续增量单独执行。更新全量快照时必须同步调整基线识别和全新库测试，防止新库重放已包含的变更。

MySQL 建表或改表中断时，部分语句可能已经生效。先停写，保存失败日志和历史表，核对已生效的结构与数据。首次接管前若只完成一部分增量，先审阅并补齐缺失项再重新检测。已接管库优先恢复备份并重新验证，或经审阅制定针对实际状态的修复方案。不要整份重放、手改成功记录或直接清空历史。工具没有开放数据库清空、自动修复或自动删表回滚命令。

使用 PowerShell 7 和 Docker 运行隔离回归。脚本只连接新建的临时 MySQL 8.4 容器，结束后清理容器和临时目录。

```powershell
./sql/mysql/migration/verify.ps1
```
