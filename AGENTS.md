# DiPlus 服务端工程约束

## 模块归属与数据库命名

任何功能与数据库设计前须明确所属模块、数据所有权及跨模块依赖。建表语句统一使用所属模块规定的表前缀，表注释说明所属模块及业务用途。系统管理（`module.system`）和公共支撑（`module.support`）既有表沿用原表名，新增业务模块位于 `di-plus-boot/src/main/java/com/diluxue/diplus/boot/module/business/`，按业务域组织子包与表前缀。

## 后端系统模块结构

- `di-plus-base`（`com.diluxue.diplus.base`）：通用基础设施、公共枚举、异常与响应模型、JSON/安全/缓存/分页/加解密配置，以及公共支撑能力（`module.support`）的领域模型与服务层。
- `di-plus-boot`（`com.diluxue.diplus.boot`）：启动入口（`DiPlusApplication`）、系统管理模块（`module.system`，包含部门、用户、岗位、角色、菜单、数据权限、用户组、认证登录）、公共支撑管理端 Controller，以及后续扩展的业务模块（`module.business`）。

## 构建与测试

工程基于 Java 21 构建。运行环境默认已配置好 Maven 环境变量与 `$MAVEN_HOME/conf/settings.xml`（含本地仓库）。执行构建或测试时，直接以独立 `mvn` 命令执行，无需前置核验路径，也不额外传递 `-s`、`-Dmaven.repo.local` 等环境路径参数；禁止使用 `& "<绝对路径>\mvn.cmd"`、绝对路径调用、`$VAR` 变量展开或与其他命令串联。仅当 `mvn` 执行报环境或仓库路径异常时再排查并报告，禁止回退到 `~/.m2`。

```powershell
mvn verify
mvn -pl di-plus-boot -am test
```

## 配置与安全基线

- 用户指定本地配置文件、配置位置或默认值时，直接按要求修改。线上配置由用户手动处理。未经用户明确要求，不得以保护敏感信息为由改变配置方式，包括拆分环境、另建配置或备份文件、清空默认值，或强制改用环境变量。日志和交付说明中不得回显敏感值。
- 调整配置时，核对直接调用方与前后端配对值，新增代码中不得暴露密码、令牌、私钥等敏感凭据。
- 任务需要连接迪加测试数据库或访问迪加测试服时，必须先读取[迪加系统测试环境](迪加系统测试环境.md)，再按文档取用相应的连接信息进行操作。
- 访问 Flink 管理端前，先读[迪加系统测试环境的 Flink 管理端说明](迪加系统测试环境.md#flink-管理端)，通过 `archive-sync/check-flink.ps1` 读取同目录下不提交的 `application-local.yaml` 并校验证书。不得回显凭据。作业运行所需的数据库和接口配置见[节点配置](archive-sync/README.md#节点配置)。
- 使用 SSH 或 SFTP 连接 [Flink Lab 服务器](迪加系统测试环境.md#flink-lab-服务器)前，读取 `archive-sync/application-local.yaml` 的 `ssh` 节。先核对 ED25519 主机指纹，匹配后再认证。不要使用 `flink` 节的网页密码，不输出密码或整份配置。

## 子约束路由

子约束统一存放在 `.project-rules/` 下。当任务涉及以下任一场景时，**必须先读取对应的子约束文件**，再给出方案、编写 SQL 或修改代码；实施后、交付前必须对照已触发的子约束核对本次 diff（多个子约束同时触发时一并核对，存在冲突时显式说明取舍理由），不符合时先修正再交付：

- **实现决策与反膨胀**：当涉及阅读分析现有实现、设计实现方案、新增/修改/重构代码、修复缺陷或性能优化时，必须先读取 `.project-rules/implementation-decisions.md`，明确上下文证据、复用候选、最小变更范围及非标类豁免依据后再实施。
- **Java 编码、注释、日志、枚举、时区与业务编号**：当涉及新增或修改 Java 类、接口、枚举、`src/main/resources` 下配置文件，或设计、新增、修改自动生成的业务编号、编码或邀请码时，必须先读取 `.project-rules/java-backend-style.md`，再给出方案或修改代码。
- **RESTful 路径、Controller/Service 边界与 DTO/VO 契约**：当涉及设计或调整 Controller、DTO、VO、参数校验、HTTP 方法、返回结构或 `/options` 下拉接口时，必须先读取 `.project-rules/api-contract.md`，再给出方案或修改代码。
- **新业务页面与动态字段**：新建、改造或复制业务档案、单据、分类、矩阵和只读来源页面前，必须读取[动态字段复用规范](.project-rules/dynamic-fields.md)，复用已有设计、授权、保存和筛选能力，交付前逐项验收。
- **字段权限**：新增业务模块、新增或修改业务字段，或涉及 DTO/VO、列表与详情、关联查询与选项、写入、Excel 导出、角色与个人授权、数据范围或登录态时，必须先读取 [字段权限接入规则](.project-rules/field-permission.md) 再设计、开发或审查。是否接入及各字段可授予的权限须由用户确认；未明确时先询问用户，不得自行决定。交付前按末尾清单核对。
- **数据库操作、建表归档、SQL、MyBatis-Plus、JSON 字段、主键与数据权限**：当涉及连接数据库、查询数据、查看表结构、设计或修改表结构、生成数据变更 SQL、编写或调整 MP/XML 查询更新、处理数据库 JSON 字段或接入 `DataScopeOperations`/`ResolvedDataScope` 数据权限时，必须先读取 `.project-rules/persistence-and-sql.md`，再连接数据库、执行只读查询、设计或修改文件。
- **认证、操作审计与数据变更审计**：当涉及登录认证生命周期、`@OperateLog` 操作审计、异常/提前错误响应、数据变更快照与脱敏或审计配置时，必须先读取 `.project-rules/audit-logging.md`，再给出方案或修改代码。
- **Redis 与缓存 Key**：当涉及新增或修改 Redis key、`@Cacheable`/`@CachePut`/`@CacheEvict`、`RedisKeyConst`/`CacheKeyConst`/`AdminCacheConst`、防重 ticket、分布式锁或缓存前缀时，必须先读取 `.project-rules/redis-key.md`，再给出方案或修改代码。
- **防重复提交与关键状态流转**：当涉及新建业务单据写入口、关键状态流转与外部回调补查、`@RepeatSubmit` 或唯一键兜底时，必须先读取 `.project-rules/duplicate-submission.md`，再给出方案或修改代码，并按末尾清单逐项核对。
- **Excel 导入与导出**：当涉及业务 Excel 导入、导入模板或 `AbstractExcelImporter` 时，必须先读取 `.project-rules/excel-import.md`；当涉及 Excel 导出端点、`ExcelVO` 或 `ExcelUtil` 时，必须先读取 `.project-rules/excel-export.md`，读取后再给出方案或修改代码。

## 新功能交付

新增功能须同步更新[正式文档](docs/README.md)与所属领域索引，列明使用方法、字段与记录范围及外部依赖。涉及档案引用须明确实时引用或快照、跨档案授权、停用与移除、导入兼容和日志裁剪。升级影响、适用条件与恢复步骤写入[数据库说明](sql/mysql/README.md)，遵守[SQL 版本规则](.project-rules/persistence-and-sql.md#sql-版本管理)和[多人协作](sql/mysql/README.md#多人协作)要求。验收记录和未完成项按[文档归属](../AGENTS.md#文档归属)归档。

## 开放平台与验收

- 所有面向业务用户的功能均须支持通过受控 API 完成，既有模块补齐时同步执行。新增接口默认不授予应用。每项操作同步登记可授权路径、名称、参数和返回模型，校验专用账号、代办人员、字段、来源、记录范围与状态。系统内部特权操作不得直接转为外部业务入口。
- 外部调用必须提供应用内唯一的 X-Request-Id。成功、失败分别按应用策略保留脱敏摘要，禁止记录或回显密钥。网页表单沿用原防重规范。接口更新同步接入指南、权限说明、测试和 DEMO 样本，验证无权、重号、限速、代办及反向引用。
- 新菜单放入已有业务分组。菜单排序使用拖动或键盘调整，保留原节点、操作点及授权。角色与个人批量修改明确影响范围、联动项与最终差异，保留个人和角色授权的区别。
- 新增和修改现有业务接口都要同步更新开放平台。对外只使用 `/openapi/`，后台配置使用 `/admin/`。按业务分类、模块和操作分层，先取分类统计，再按模块和单接口取数。禁止管理页面初始化加载全量接口及模型。
- 每个操作须有可独立查阅的文档，包含中文名称、方法路径、授权点、请求头、参数位置及必填项、输入示例、返回模型、成功与错误示例。特殊场景明确文件格式、状态和版本要求。示例脱敏，新增接口默认关闭。按[开放平台接入指南](docs/03-开放平台/开放平台接入指南.md)执行契约检查、更新分组手册并验证受影响操作。
