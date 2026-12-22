# DiPlus 数据库版本迁移

从后端仓库根目录运行。工具使用 Java 21、Maven 和 Flyway，目标为 MySQL 8 的 `di_plus`。业务服务启动时不运行迁移。工具不读取业务进程的连接配置，也不扫描全量初始化、测试数据或 XXL-JOB 脚本。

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

4. 完成可恢复备份，核对历史 SQL 和权限关系。经审阅后显式登记**已经完成**的版本。下面示例仅适用于完整安装款号管理的库。只完成字段权限的库应填写 `20261221.02`。工具拒绝与探测结果不符的基线。

```powershell
mvn -f sql/mysql/migration/pom.xml compile exec:java "-Dmigration.action=baseline" "-Dmigration.version=20261222.03"
```

基线登记会创建 `flyway_schema_history` 并写入一条基线记录，不重放此前 SQL。历史表属于迁移工具，单独计数，完整安装时共有 54 张业务及底座表，另有 1 张历史表。只需登记一次。接管检查覆盖底座表名、两组增量的表名、字段名、基本类型、索引名和已登记的字典、菜单及操作码。长度、默认值、完整索引定义、约束、业务数据和历史归属仍需按原脚本核对。基线以前的脚本没有逐条执行校验值。

## 后续升级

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

新 SQL 放入 [versions](versions/README.md)，例如 `V20261223.01__add_item_index.sql`。文件名使用有效日期和两位序号 01 至 99，版本高于已发布的最高版本。一天内按依赖顺序递增。已发布版本不重命名、不修改，纠错另加版本。同步领域设计、增量入口及验收说明。全量脚本当前基线为 `20261222.03`，后续增量单独执行。更新全量快照时必须同步调整基线识别和全新库测试，防止新库重放已包含的变更。

MySQL 建表或改表中断时，部分语句可能已经生效。先停写，保存失败日志和历史表，核对已生效的结构与数据。首次接管前若只完成一部分增量，先审阅并补齐缺失项再重新检测。已接管库优先恢复备份并重新验证，或经审阅制定针对实际状态的修复方案。不要整份重放、手改成功记录或直接清空历史。工具没有开放数据库清空、自动修复或自动删表回滚命令。

使用 PowerShell 7 和 Docker 运行隔离回归。脚本只连接新建的临时 MySQL 8.4 容器，结束后清理容器和临时目录。

```powershell
./sql/mysql/migration/verify.ps1
```
