# 持久层、SQL 与数据更新规则

## 适用场景
- 连接数据库、查询数据、查看表结构或生成数据变更 SQL
- 生成菜单权限、字典等新增数据 SQL
- 设计或调整数据库表结构
- 编写 MyBatis-Plus 查询、更新逻辑，设计或调整查询排序
- 编写 DAO XML、处理数据库 JSON 字段、设计局部更新

## 数据库操作权限

默认可通过 DBX MCP 自主只读查询开发实例 `mysql8` 的 `di_plus` 库，包括业务数据、表结构、索引和执行计划。任务有更严限制时从严执行。临时隔离库验证仅限用户明确授权的库和操作范围。AI 不连接生产库，生产变更按[SQL 版本管理](#sql-版本管理)归档，只交人工执行。

**迪加测试库授权（2026-12-30）。** 用户允许通过 DBX 连接 `迪加测试库` 操作 `192.168.1.243:3306/di_plus_coop_qa`，包括本次档案互通所需的查询、已确认的升级和测试数据读写。先核对[迪加系统测试环境](../迪加系统测试环境.md)，每次显式指定库名。用户已备份，本次无需另行备份或安排回滚。此授权只适用于该测试库；执行变更仍核对具体脚本、审核结果、目标对象和影响范围，不在日志中输出凭据。

允许通过 DBX 连接 `衣智测试库` 访问 `cy` 库。DBX 的操作范围、独立 Flink 作业的双库读写授权及 DiPlus 后端的连接边界见[衣智测试库访问](../../AGENTS.md#衣智测试库访问)。以下变更审核和执行规则同样适用。

数据增删改（DML）和结构变更（DDL）必须生成 SQL 文件。用户未明确授权执行时，只交人工执行。只有用户明确授权开发环境、实例、库名、业务范围和允许的操作，且变更 SQL 经独立审核通过，才可在授权范围内通过 DBX 执行。结构变更还须用户事先确认具体 SQL；批准内容不等于授权执行。

**SQL 审核标准：** 核对语法、业务必要性和归属、权限、作用范围及影响上限。查询只取必要字段，限制敏感信息和返回量；变更还须评估旧数据兼容、权限变化、锁表和重复执行风险，明确备份、恢复及核验办法。

连接前用实际地址、端口和库名核对开发环境配置，不能只看连接别名或库名，无法确认目标就不连接。写前核实授权、可恢复备份、版本、对象和业务键。条件不符、影响超限、失败或结果不明立即停止，核清结果前不得重发。只有确认未提交且可回滚的事务才按已审方案回滚。

**DBX 调用限制：**

- 独立的单句只读用 `dbx_query`；写入用 `dbx_execute_query` 或 `dbx_execute_batch`。依赖会话变量或事务的语句（含检查）须绑定同一 `session_id`。批量默认逐句提交，遇 SQL 错误即停，不能开启 `continue_on_error`。下一步依赖上一步的影响行数、对象状态或查询结果时，必须分次调用，核实符合条件再继续。
- 批量事务 `use_transaction` 不能与 `session_id` 混用。MySQL DDL 会隐式提交，不适用批量事务，不能假定已回滚。涉及存储过程或 `DELIMITER`，先在获准的隔离开发库验证兼容性；不支持时交人工脚本，标明未验证项。

## SQL 版本管理

- 按[安装与升级说明](../sql/mysql/README.md)核对目标库、备份、已应用版本与分支。按[数据库操作权限](#数据库操作权限)执行脚本，不能假定服务启动会迁移。全量只用于全新空库，存量库只补缺失的增量。
- 多人协作开发在建分支和合并前核对目标分支最新版本、脚本所涉对象与业务键。同号、重复内容、缺失历史或校验冲突不得绕过。已执行的分支脚本也不得改号重放。
- 主库版本入口为 [主库升级顺序](../sql/mysql/README.md#主库升级顺序)。已发布的增量保持原名和原内容。新版本写入 `sql/mysql/migration/versions/VyyyyMMdd.NN__英文短名.sql`，版本全局唯一且递增。同一功能的结构、字典和菜单按依赖顺序分开，记录版本、适用条件、验收与中断恢复方式。
- 全量初始化脚本有独立的基线版本。调整全量快照时，同步更新基线判定和新库、存量库验证，避免已包含的 SQL 被重放。增量目录不放全量初始化、测试样本、授权副本或备份文件。
- 在数据库说明中登记并链接每个增量。交付前用获授权的隔离库核对升级结果、重复执行行为、原有角色授权和脚本校验。未执行时须说明影响。

## 数据库设计规范
- 平台 MySQL 数据库统一使用字符集 `utf8mb4` 和排序规则 `utf8mb4_0900_as_cs`；建库语句必须同时明确指定两者，以 `sql/mysql/di_plus.sql` 的建库设置为准。
- 每条 `CREATE TABLE` 必须在表级明确声明 `DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs`，与建库设置一致，不依赖目标环境的默认配置。
- 字符字段（含字符类型的生成列）默认继承表设置，不重复声明 `CHARACTER SET` 或 `COLLATE`。确需使用其他字符集或比较方式时，必须说明具体业务理由并取得用户确认，再单独设置和同步文档；JSON、二进制类型按 MySQL 自身规则处理。
- `utf8mb4_0900_as_cs` 区分大小写和重音，字符串查询及唯一索引按此规则比较。调整字符集或排序规则时，须核对查询、唯一索引及生成列的比较行为；修改数据库默认设置不会自动修改已有表和字段，已有库须通过明确的结构变更或备份后重建处理。
- 所有业务表主键统一使用 `bigint(20)`，由 MyBatis-Plus 生成 ID；建表 SQL 禁止使用 `AUTO_INCREMENT`。
- 主键生成策略统一在 `application.yaml` 配置为 `ASSIGN_ID`，实体与代码生成器模板统一使用 `@TableId` 跟随全局策略（调用方提供主键时显式声明 `@TableId(type = IdType.INPUT)`）。仅在新增数据前确需预取主键供关联数据或前置步骤使用时，才允许注入并调用 `SnowflakeIdGenerator`（复用 `id-generator.snowflake` 节点配置）；禁止直接调用 `IdWorker.getId()`、`IdWorker.getIdStr()` 绕过节点配置。
- 持久化实体统一继承 `BaseEntity`，公共审计属性 `createBy`、`createTime`、`updateBy`、`updateTime` 只由基类承载，子实体与代码生成模板不得重复声明；`deleted` 等非基类字段由具体实体声明。
- 生成 `INSERT` 等新增数据 SQL 时，用户提供示例的，遵循示例结构；默认生成 `INSERT ... VALUES`。若用户未明确指定主键值或生成策略，直接在 SQL 脚本中使用 `SET @目标表_id = (SELECT COALESCE(MAX(id), 0) FROM 目标表);` 获取当前最大主键，每条新增记录前使用独立的 `SET @目标表_id = @目标表_id + 1;` 赋值，再在 `INSERT` 中引用该变量，空表从 `1` 开始。获取、递增与插入须在同一数据库会话中执行，不依赖多行 `VALUES` 内变量赋值的求值顺序。不得因无法连接数据库而询问用户当前最大 ID，也不得把示例 ID 或历史脚本最大值当成数据库当前最大值。用户明确指定主键值或生成策略时，以用户要求为准。
- 未明确要求可重复执行时，不得为新增数据 SQL 增加动态 SQL、存在性判断、自动更新或修复逻辑；允许主键初始化和递增所需的 `SET` 语句，菜单权限脚本除此之外只包含菜单权限新增语句。
- 所有业务上判断不可能小于 0 的数值类型字段，都必须添加 `unsigned`，包括主键 ID、外键 ID、金额、数量、次数、状态码、排序号、版本号等；只有明确存在负值语义时才允许不加，并在设计说明中写明原因。
- 所有新建表必须添加表注释，所有字段必须逐个添加字段注释，不允许缺省。
- 冗余保存的业务字段直接按业务含义命名，字段名、对应 Java 属性名和字段注释中不使用“快照”、`snapshot` 等字样。例如使用 `package_name`、`packageName` 和“套餐名称”。数据保存时机及后续是否随来源变化，在业务说明中写清；调整命名时同步更新字段表格、建表 SQL、属性映射及相关引用，数据内容和保存规则保持一致。
- SQL 中存放枚举值属性的字段，字段注释只描述字段含义，不在字段注释中罗列枚举值；必须在对应 `CREATE TABLE` 语句结束后，用独立 SQL 注释集中列出该表所有枚举字段及枚举值含义。
- 新增业务字段必须放在合适的业务字段之后，并位于 `version`、`create_time` 等公共字段之前；禁止在 `ALTER TABLE` 中不指定字段位置导致字段全部追加到表尾。
- 除主键索引外，每张表的索引数量不得超过 5 个；新增索引前必须先论证查询场景，能复用复合索引时不得重复创建低收益索引。
- 如无明确例外，所有新建业务表必须包含以下通用审计字段，字段定义保持一致：

```sql
`create_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
`create_time` datetime NOT NULL COMMENT '创建时间',
`update_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
`update_time` datetime DEFAULT NULL COMMENT '更新时间',
```

- 根据业务设置字段非空约束和合理默认值（如 `''`、`0`），提升索引效率并降低查询风险。

## 表结构设计归档

- 设计或调整表结构时，同步更新[全量数据库表结构](../docs/01-全局架构/数据库表结构.md)、所属分册和[数据库关系图](../docs/01-全局架构/数据库关系图.md)。分册位于 `docs/01-全局架构/数据库表结构/<领域>.md`，每张表只在所属分册维护一次。区分基线、主线增量和有条件的兼容脚本。
- 每张表必须用 Markdown 表格展示全部字段，包括实体从父类继承的持久化字段和数据库生成列；至少写清字段名、对应 Java 属性、数据库类型与长度、是否允许为空、默认值或生成规则，以及字段含义。主键、索引、唯一约束及枚举取值须一并说明。
- 每个领域用一张 Mermaid 实体关系图展示全部表的主键、关联字段及主要业务字段。标明引用方向、数量、可选性、数据库是否有外键约束；多对多画出中间表，自关联画出父子关系。独立表也要纳入，跨领域引用在图旁列出目标表及字段。尚未确定的关联记入需求目录。
- 结合实体、父类、枚举和 SQL 核对字段、索引及约束，逐表比对总览、分册和关系图。分册链接建表与变更脚本，完整可执行语句只维护在 `sql/mysql/`。已定稿的业务流程、数据含义和操作限制归[业务领域](../docs/02-业务领域/README.md)。

## MyBatis 与 MyBatis-Plus 规范
- DAO XML 位置：`src/main/resources/mapper/**/*Dao.xml`；文件名须与 DAO 接口使用同一业务前缀。
- 禁止在 DAO、Mapper 接口方法上使用 `@Select`、`@Insert`、`@Update`、`@Delete` 及对应的 `Provider` 注解实现 SQL。
- `@Param` 等仅用于参数绑定、不承载 SQL 实现的注解允许使用。
- MyBatis-Plus 无法满足、确需手写 SQL 时，SQL 必须声明在对应的 DAO XML 中，DAO 接口只保留方法签名。

### 自定义 SQL 的逻辑删除

- MyBatis-Plus 仅会为框架内置 CRUD 自动追加逻辑删除条件；DAO XML 中的自定义 SQL 必须手动处理所有包含 `deleted` 字段的表。
- 常规查询和不改变删除状态的自定义更新默认只能作用于未删除数据，必须明确限定 `表别名.deleted = 0`。确需查询已删除数据时，必须通过语义明确的参数显式指定删除状态。
- 多表 SQL 必须逐表处理逻辑删除条件；不得只过滤主表而遗漏关联的逻辑删除表。
- `LEFT JOIN` 关联逻辑删除表时，关联表的 `deleted = 0` 必须写在对应的 `ON` 中，避免在 `WHERE` 中过滤而错误排除主表记录。
- 专门执行逻辑删除的自定义更新必须显式设置 `deleted`；该类语句视为已处理删除状态，其他自定义更新仍须限定未删除数据。

- 数据库 `json` 类型字段的根对象必须定义专用 Java 类承载字段结构，例如 DTO、BO、VO 或明确命名的嵌套对象；根数组允许使用带具体泛型参数的 `List<T>`，其中 `T` 必须是明确的基础包装类型或专用 Java 类。禁止使用裸 `List`、`Map`、`JSONObject`、`Object` 等弱类型对象创建、承载或返回数据库 JSON 字段。
- 实体类映射数据库 `json` 字段时，必须使用 MyBatis-Plus 类型转换能力，例如在实体类上声明 `@TableName(autoResultMap = true)`，并在字段上通过 `@TableField(typeHandler = XxxTypeHandler.class)` 绑定 `JacksonTypeHandler` 或自定义 TypeHandler。
- 禁止在 Controller、Service、Converter 中手写 `JSON.toJSONString`、`JSON.parseObject`、`JSON.parseArray`、`ObjectMapper.readValue` 等字符串与 JSON 对象互转逻辑来处理数据库 JSON 字段；读写转换必须收敛在 MyBatis-Plus TypeHandler。

### 自定义 XML SQL 的 JSON 映射检查

- 编写自定义 XML SQL 前，必须逐项识别该 SQL 涉及的数据库 JSON 列、对应的目标 Java 字段及映射路径（实体映射、`resultMap` 返回映射或参数映射）；未形成该对应关系前不得直接编写 SQL。
- 优先选择可复用实体 `@TableName(autoResultMap = true)` 与字段 `JacksonTypeHandler` 的映射路径；基础包装类型数组优先复用 base 模块的精确泛型共享 TypeHandler。
- XML 直接映射到 VO 或 DTO，且现有处理器无法保留所需自定义对象或泛型信息时，必须在编写该 SQL 的同时创建字段专用 TypeHandler，并在 `resultMap` 或参数映射中显式绑定该 TypeHandler；不得依赖 MyBatis 的原始类型推断。
- 字段专用 TypeHandler 必须随实际 SQL 同步创建、绑定和验证，禁止依赖代码生成器预生成或假定生成产物已存在。

- MyBatis 与 Spring 不提供原生的通用数据库 JSON 基础类型处理器；`di-plus-base` 的 `com.diluxue.diplus.base.common.json.typehandler` 提供 `List<Boolean>`、`List<Integer>`、`List<Long>`、`List<Double>`、`List<BigDecimal>`、`List<LocalDate>`、`List<LocalDateTime>` 的精确泛型共享处理器。优先复用 MyBatis-Plus 的 `JacksonTypeHandler` 与这些 base 共享处理器，不得为已可正确映射的字段重复生成处理器。
- 实体字段使用 `@TableName(autoResultMap = true)` 与 `@TableField(typeHandler = JacksonTypeHandler.class)` 时，MyBatis-Plus 可从实体 `Field` 保留 `List<T>` 泛型，因此单个自定义对象、`List<String>`、`List<自定义类>` 均可复用 `JacksonTypeHandler`。
- DAO XML 直接通过 `resultMap` 映射到 VO 时，MyBatis 通常只取得原始 `Class`：单个自定义对象和 `List<String>` 按当前自然映射约定可复用 `JacksonTypeHandler`；`List<Boolean>`、`List<Integer>`、`List<Long>`、`List<Double>`、`List<BigDecimal>`、`List<LocalDate>`、`List<LocalDateTime>` 必须复用 base 模块的精确泛型共享 TypeHandler；`List<自定义类>` 必须使用字段专用 TypeHandler，或改走能够保留字段泛型的实体映射路径。字段专用 TypeHandler 由编写该 XML SQL 的变更同步提供，不依赖代码生成器。
- Spring 配置的 `ObjectMapper` 不会自动注入 `JacksonTypeHandler`；如需统一 Jackson 模块或序列化配置，必须显式设置 `JacksonTypeHandler` 使用的 `ObjectMapper`。
- 只有普通临时索引、分组归集、第三方接口原始参数等非数据库 JSON 字段场景才允许使用 `Map`；一旦该数据需要持久化到业务表 JSON 字段，必须先建模为 Java 类。
- 当 Java VO 或 DTO 使用驼峰字段时，优先依赖 MyBatis 下划线转驼峰映射能力，不要为了贴合驼峰属性名在 XML 中大量使用驼峰别名。
- 字段查询最小化：查询语句只选择当前业务真正需要的字段，不要因为实体或 VO 字段较多就直接查询全字段。
- 当场景仅需部分字段时，必须显式收敛 `select` 字段集合，避免增加网络传输、结果映射和后续字段变更维护成本。
- 简单查询优先使用 MyBatis-Plus Lambda API：如果查询仅涉及单表、条件过滤、排序、分页，且能在 Service 层直接通过 MyBatis-Plus Lambda API 实现，则必须优先使用 `super.lambdaQuery()`、`super.list(wrapper)`、`super.page(page, wrapper)`（无需数据权限时可用 `super.getById(id)`）等父类方法，不要优先使用 `mapper` 或 `baseMapper` 查询，也不要额外编写 XML SQL。
- 这样做的目的，是提升代码扩展性；当表字段变更时，优先通过实体类映射承接变化，避免再去逐个维护 XML 中的字段名。
- 只有在复杂聚合、多表联查、性能敏感 SQL、框架能力明显不足时，才编写 XML SQL，并在评审说明原因。
- 领域边界约束：业务 Service 查询其他领域业务表时，能通过 MyBatis-Plus Lambda API 完成的简单单表查询，优先注入目标实体所属的 Service 调用；涉及复杂联查、聚合、子查询、`UNION` 或性能敏感 SQL 时，允许注入目标领域 DAO 并在该业务表所属领域的 DAO XML 中实现自定义 SQL（仍须遵守逻辑删除与数据权限），禁止把 B 领域真实业务表的 SQL 直接写进 A 领域 DAO。
- 统计场景约束：统计、报表、导出等编排类 Service 可以组合调用多个领域 DAO，但统计 DAO 自身只负责统计快照表或统计领域专属表，不直接承载订单、会员、支付等真实业务表查询。

### 单表更新 API 与乐观锁

- **单表更新优先使用带 `entity` 的 API**：单表常规更新（包括仅更新部分业务字段）优先构造承载待更新字段的 `entity`，通过 `super.updateById(entity)`（无需数据权限时）、`super.update(entity, updateWrapper)` 或 `super.lambdaUpdate()...update(entity)` 执行，而不是优先使用无 `entity` 的 `super.update(lambdaUpdateWrapper)` / `super.lambdaUpdate()...update()`。这样可统一触发 `@Version` 乐观锁插件、审计字段自动填充（`updateBy`、`updateTime`）以及实体字段 `TypeHandler`（如数据库 JSON 字段映射）。
- **显式置空可空字段的配合方式**：带 `entity` 更新默认忽略 `entity` 中的 `null` 属性；若需将个别可空字段显式置为 `NULL`，在 `LambdaUpdateWrapper` 或 `LambdaUpdateChainWrapper` 上追加 `.set(Entity::getXxx, null)` 并配合 `super.update(entity, wrapper)` / `chain.update(entity)`（使用 `update(entity, wrapper)` 时清空 `entity.setId(null)` 避免误写主键列），不得为此退回无 `entity` 更新。
- **无 `entity` 更新与自定义 XML 更新的适用边界**：仅当不需要触发乐观锁与实体字段自动填充，或需要数据库表达式原子计算（如 `setSql` 增减库存/余额）、复杂多条件状态推进、跨列原子更新时，才使用无 `entity` 的 `UpdateWrapper` 或自定义 DAO XML SQL。
- **新增与后续接入乐观锁必须使用 `@Version`**：全局 `MybatisPlusConfig` 已注册 `OptimisticLockerInnerInterceptor`（乐观锁内部拦截器）。新增表及后续接入乐观锁的实体，必须在 `version` 字段标注 `@Version` 注解，并由框架在带 `entity` 的 `updateById(entity)`、`update(entity, wrapper)` 或 `lambdaUpdate()...update(entity)` 中自动校验旧版本号并递增 `+1`。
- **`@Version` 调用契约**：调用上述带 `entity` 的框架更新方法时，必须将期望的旧版本号赋值给 `entity.version`（`version` 为 `null` 时插件会静默跳过乐观锁校验和递增），**禁止**在业务代码中同时手动 `entity.setVersion(old + 1)` 或在 Wrapper 中重复追加 `.eq(Entity::getVersion, old)`；执行后必须检查更新返回值（`true` 或影响行数 `1`），冲突时按业务规则快速失败或重试。
- **自定义 SQL 与无 `entity` 更新的手动版本号**：`OptimisticLockerInnerInterceptor` 不会拦截自定义 DAO XML SQL，也不会拦截无 `entity` 的纯 `UpdateWrapper` 更新。此类更新涉及乐观锁时，必须在 SQL 或 Wrapper 中显式校验 `version = #{expectedVersion}` 并更新 `version = version + 1`，同时校验受影响行数。
- **存量实体平滑演进**：既有尚未标注 `@Version` 且通过手工 `version + 1` 维护版本号的存量实体维持现状不变，不得仅给实体批量添加 `@Version`；后续若将某个存量实体迁移为 `@Version`，必须同步改造该实体的全部 Service 更新点以及手建 `SqlSessionFactory` 的集成测试拦截器配置（补充 `OptimisticLockerInnerInterceptor`）。

### 查询排序

- 用户明确指定排序字段和排序规则时，优先遵从用户要求；否则必须执行以下默认排序规则。
- 查询主体存在用于控制展示顺序的排序号字段（如 `sort`、`sort_order`）时，默认排序号越小越靠前，必须在数据库查询中按排序号升序排列，即 `ORDER BY sort ASC`、`ORDER BY sort_order ASC` 或对应实体排序号属性的 `orderByAsc`；排序号相同时，再按下述创建时间或主键规则排列。
- 列表、分页及导出明细等返回业务记录集合的查询，存在创建时间字段时，没有排序号字段的按创建时间降序排列，有排序号字段的在排序号升序后追加创建时间降序。MyBatis-Plus 使用对应实体创建时间属性的 `orderByDesc`。
- 默认排序下，只有查询主体表不存在创建时间字段时，才必须改用主键 ID 降序排列，即 `ORDER BY id DESC` 或对应实体主键属性的 `orderByDesc`；创建时间值为空不属于字段不存在，不得据此改用 ID 排序。
- 未获用户明确指定时，不得省略默认排序、改变上述排序方向、使用其他字段替代或让请求参数覆盖。排序必须在数据库查询中实现，不得依赖数据库默认返回顺序或查询后的内存排序。联表查询使用业务记录主体表的字段并明确表别名。
- 接入数据权限时，必须先设置上述排序，再调用数据权限 API，并在权限增强后直接执行查询。

### 表头查询与分页

- 管理端分页 DTO 继承 `PageParam`，用 `@PageParam.Headers` 登记可筛选及排序的页面字段。受字段权限控制的资源须登记资源名和别名，先校验查看权。禁止把客户端字段名直接拼入 SQL。
- 查询区、表头条件及数据范围一起进入计数和明细 SQL。先按表头指定排序，再保留业务顺序和唯一键，最后分页。导出复用同一过滤和排序，继续执行导出上限与权限检查。
- 复用 `PageUtil` 校验。Lambda 查询用静态属性映射，XML 用静态分支和绑定参数。表头筛选值不写审计日志。生成器和手写接口遵循相同约定。
- 分页选项由 `page_settings` 统一维护。分页请求在认证后、参数绑定前由 `PageSizeInterceptor` 校验，非法值返回 HTTP 403。登录和权限版本响应使用 `X-Page-Settings` 同步设置。缺失、重复、非整数或不在允许范围内时一并返回当前设置；非分页接口复用 DTO 时可省略条数。操作说明见[分页设置](../docs/02-业务领域/系统管理领域/分页设置.md)。

### 显式数据权限接入

#### 判断是否接入与关联收敛

- 实现查询、统计、导出、修改或删除前，先核对用户确认的记录范围与 `DataScopeTypeEnum`。是否接入、权限主体或是否新增业务类型未明确时，必须先询问用户，不得套用相似模块的范围。涉及字段可见、可改时，同时遵守[字段权限接入规则](field-permission.md)。
- 角色和个人的数据范围按业务取并集。仅当所有有效角色都未配置该业务（含无角色）时，角色侧补“仅本人”；个人未设不追加。由框架统一解析，禁止业务代码只取最高等级、只看角色或用登录部门代替授权范围。
- 数据权限不会自动应用到 MyBatis-Plus 或自定义 SQL。业务 Service 须显式接入，分页与总数、详情、统计、导出、锁定读取、修改和删除使用同一范围。批量写入先核实全部目标，越界整批拒绝。新增没有 `DataScopeOperations` 入口，按写入要求单独校验归属。
- 根据主记录查询关联候选或详情时，先取得范围内的主记录，使用其可信归属和关联标识约束查询，不能改用请求参数。关联对象另有范围要求时还须单独限制。例如展示部门负责人姓名，要在员工范围内且有姓名查看权；不满足时保留部门记录和负责人关系。

#### MyBatis-Plus API 选择（`DataScopeOperations`）

| 业务调用方式 | 数据权限 API 入口 | 后续调用方式 |
| --- | --- | --- |
| `super.lambdaQuery()` | `dataScopeOperations.query(LambdaQueryChainWrapper, type, departmentGetter[, selfGetter])` | 先在链式对象上配置查询投影、业务条件与排序，再直接调用 `one`、`list`、`count` 或 `page` |
| `Wrappers.lambdaQuery(Entity.class)` | `dataScopeOperations.query(LambdaQueryWrapper, type, departmentGetter[, selfGetter / Consumer])` | 先配置查询结构与业务条件（或用普通 Wrapper 的 4 参 `Consumer` 补充条件），增强后传给 Service/Mapper |
| `super.lambdaUpdate()` | `dataScopeOperations.update(LambdaUpdateChainWrapper, type, departmentGetter[, selfGetter])` | 先设置业务过滤条件（及必要的显式置空列），增强后优先调用 `update(entity)` 传入待更新实体；仅特殊无实体场景调用无参 `update()` |
| `Wrappers.lambdaUpdate(Entity.class)` | `dataScopeOperations.update(LambdaUpdateWrapper, type, departmentGetter[, selfGetter / Consumer])` | 先设置业务过滤条件（及必要的显式置空列），增强后优先传给 `super.update(entity, wrapper)` |
| `remove(wrapper)` / `delete(wrapper)` 逻辑删除 | `dataScopeOperations.query(LambdaQueryWrapper, type, departmentGetter[, selfGetter])` | 先定义删除目标业务条件，将增强后的 Wrapper 传给删除入口 |
| `getById`、`listByIds`、`updateById`、`removeById` 等无 Wrapper 快捷 API | **禁止直接用于需要数据权限的操作** | 改为带主键等业务条件的受控查询、更新（`super.update(entity, wrapper)` / `chain.update(entity)`）或删除 Wrapper |

- **参数签名规则**：默认本人范围回退到 `BaseEntity::getCreateBy`，默认场景直接调用 **3 参入口** `(wrapper, dataScopeType, departmentGetter)`；仅当本人权限字段不是 `createBy`（或实体未继承 `BaseEntity`）时才调用 **4 参入口** `(wrapper, dataScopeType, departmentGetter, selfGetter)`，默认场景禁止重复传入 `Entity::getCreateBy`。注意：链式 `LambdaQueryChainWrapper` / `LambdaUpdateChainWrapper` 没有 `Consumer` 回调重载，业务条件直接在链式对象上构造后再调用 `query` / `update`。
- **用户管理例外**：`DataScopeTypeEnum.USER` 的“本人”是员工账号本身，不是其创建的账号。查询、更新及逻辑删除的范围条件使用 `UserEntity::getDepartmentId` 和 `UserEntity::getId`，例如 `dataScopeOperations.query(wrapper, DataScopeTypeEnum.USER, UserEntity::getDepartmentId, UserEntity::getId)`。其他业务按各自确认的本人列处理。
- **安全约束**：普通 Wrapper 必须显式指定实体类型（如 `Wrappers.lambdaQuery(Entity.class)`）；部门字段与本人字段必须由业务 Service 以编译期 Lambda getter 指定，禁止由请求 DTO 传入字段名或拼接 SQL；Wrapper 本身禁止携带实体对象（即不得通过 `Wrappers.lambdaUpdate(entity)` 在 Wrapper 内部写入隐式条件），待更新字段应作为 `super.update(entity, wrapper)` 或 `chain.update(entity)` 的实体参数传入；同时禁止 `first`、`last`、`comment` 等原始 SQL 片段；权限增强完成后必须立即执行，禁止清空、继续追加条件或跨请求复用。

链式查询、受控带实体更新与逻辑删除示例：

```java
// 1. 链式查询（3 参默认使用 BaseEntity::getCreateBy）
LambdaQueryChainWrapper<BusinessEntity> query = super.lambdaQuery()
        .select(BusinessEntity::getId, BusinessEntity::getStatus)
        .eq(BusinessEntity::getStatus, status)
        .orderByDesc(BusinessEntity::getCreateTime);
return dataScopeOperations.query(query, dataScopeType, BusinessEntity::getDepartmentId).list();

// 2. 链式带实体更新（传入承载待更新字段与旧 version 的 entity，触发 @Version 乐观锁与自动填充）
BusinessEntity entity = new BusinessEntity();
entity.setStatus(status);
entity.setVersion(expectedVersion);
LambdaUpdateChainWrapper<BusinessEntity> update = super.lambdaUpdate()
        .eq(BusinessEntity::getId, id);
return dataScopeOperations.update(update, dataScopeType, BusinessEntity::getDepartmentId).update(entity);

// 3. 普通 Wrapper 带实体更新（需要显式置空可空字段时在 Wrapper 中 .set(..., null)）
LambdaUpdateWrapper<BusinessEntity> updateWrapper = Wrappers.lambdaUpdate(BusinessEntity.class)
        .eq(BusinessEntity::getId, id)
        .set(entity.getRemark() == null, BusinessEntity::getRemark, null);
return super.update(entity, dataScopeOperations.update(updateWrapper, dataScopeType, BusinessEntity::getDepartmentId));

// 4. 受控逻辑删除
LambdaQueryWrapper<BusinessEntity> wrapper = Wrappers.lambdaQuery(BusinessEntity.class)
        .eq(BusinessEntity::getId, id);
return super.remove(dataScopeOperations.query(wrapper, dataScopeType, BusinessEntity::getDepartmentId));
```

#### 自定义 XML SQL 接入（`DataScopeResolver` + `ResolvedDataScope`）

- 自定义 SQL 先由业务 Service 调用 `dataScopeResolver.resolve(dataScopeType)` 得到不可变的 `ResolvedDataScope`，再通过 DAO 独立的 `@Param("dataScope")` 参数传入；权限对象禁止来自请求 DTO。
- 按 [ResolvedDataScope.Kind](../di-plus-base/src/main/java/com/diluxue/diplus/base/common/domain/ResolvedDataScope.java) 处理五种范围。`ALL` 不追加范围条件；`SELF` 匹配本人列；`DEPARTMENTS` 匹配授权部门集合；`SELF_OR_DEPARTMENTS` 保留本人或授权部门，整个 `OR` 加括号后再与业务条件做 `AND`；`NONE` 匹配零行。范围缺失、无效或需要部门但集合为空时，拒绝操作或匹配零行。
- 联查、聚合、子查询和 `UNION` 必须明确权限主体及条件作用层级；自定义更新和删除必须在同一条 SQL 的 `WHERE` 中校验权限，禁止“先查权限后无条件写入”。

以下示例用于员工表别名 `u`，与 [UserDao.xml](../di-plus-boot/src/main/resources/mapper/system/user/UserDao.xml) 中的 `userDataScopeCondition` 同义。其他业务须按主体替换为固定的表别名、本人列及部门列，值用 `#{}` 绑定，不拼接请求提供的列名。

```xml
<sql id="userDataScopeCondition">
    <choose>
        <when test="dataScope != null and dataScope.kind != null and dataScope.kind.name() == 'ALL'"/>
        <when test="dataScope != null and dataScope.kind != null and dataScope.kind.name() == 'SELF'
                and dataScope.userId != null">
            AND u.id = #{dataScope.userId}
        </when>
        <when test="dataScope != null and dataScope.kind != null and dataScope.kind.name() == 'DEPARTMENTS'
                and dataScope.departmentIds != null and !dataScope.departmentIds.isEmpty()">
            AND u.department_id IN
            <foreach collection="dataScope.departmentIds" item="departmentId" open="(" separator="," close=")">
                #{departmentId}
            </foreach>
        </when>
        <when test="dataScope != null and dataScope.kind != null and dataScope.kind.name() == 'SELF_OR_DEPARTMENTS'
                and dataScope.userId != null and dataScope.departmentIds != null and !dataScope.departmentIds.isEmpty()">
            AND (u.id = #{dataScope.userId} OR u.department_id IN
                <foreach collection="dataScope.departmentIds" item="departmentId" open="(" separator="," close=")">
                    #{departmentId}
                </foreach>
            )
        </when>
        <otherwise>
            AND 1 = 0
        </otherwise>
    </choose>
</sql>
```

## 库存记账与跨模块占用

- 新增库存来源、预留或扣减时，复用[库存管理](../docs/02-业务领域/仓储与生产执行领域/库存管理.md)的批次、可用量和流水规则。在同一事务中重查单据状态、版本、来源和仓库操作权，按确定顺序锁批次并合并同批需求。编辑时只排除当前单据的占用。不得只检查实存，或只扣本模块的草稿。
- 过账和冲销追加带符号的流水。调拨与拆卷必须在同一事务完成来源扣减和新批次增加，保留原批次身份、流向和版本。不得直接覆盖余额、删除历史流水或复用历史卷号。新增动作要复核 `uk_supply_event` 的唯一分组、台账及收发存归类。
- 台账、预警、导出、选项与下钻先按仓库范围和来源授权收敛，再筛选、分组及统计。新增业务须检查上游冲销、下游占用、并发争量和跨仓越权，并按批次核对实际流水、余额和可用量。盘点须验证期间发生反向等额流水时仍能识别变动。

## 演示数据

开发演示样本单独维护于 `sql/mysql/demo/demo.sql`，不加入版本目录或全量初始化。演示记录使用专用 ID 和明确标识，重复执行不得覆盖用户记录，不授予真实用户权限。变更档案结构时复核新库初始化、增量升级、连续执行演示脚本、文件可读性和关键关系。运行时数据仅通过所属模块产生。
