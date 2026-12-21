# 接口设计与返回值规则

## 适用场景

- 新增或调整 Controller 接口
- 设计 DTO、VO、入参校验、返回结构
- 处理 Controller 与 Service 的职责边界

## Controller 与 Service 职责边界

- Controller 只负责接收参数、调用 Service、组装统一 `ResponseDTO`，不允许编写业务逻辑、分页包装计算、实体或 VO 转换、状态判断、金额计算、外部依赖查询等业务编排；这些逻辑必须下沉到 Service 层。
- 除非属于认证登录、验证码/密码安全校验、文件与邮件存储适配、代码生成兼容接口等既有基础设施特殊情况，新增或修改的业务 Service 公开方法不得返回 `ResponseDTO`（应直接返回领域数据/查询结果或通过 `BusinessException` 表达业务失败），也禁止把 `ResponseDTO` 在层间嵌套传递。

## 参数校验规则

- 基本参数校验必须按以下优先级处理：第一优先级使用 `jakarta.validation` 原生注解，其中字符串、集合、数组的长度校验统一使用 `@Size`，不再新增使用 Hibernate 的 `@Length`；第二优先级在 `jakarta.validation` 原生注解无法表达时，使用 Hibernate Validator 扩展注解或自定义 `ConstraintValidator`；第三优先级（兜底）为以上都无法实现时，才允许在 Controller 中做兜底校验。
- 存量代码中已存在的 `@Length` 等 Hibernate 注解不要求即时替换，本条优先级仅约束新增和修改的代码。
- 业务参数校验必须放在 Service 中，包括依赖数据库、当前登录用户、状态流转、业务可用性、跨表关系、权限归属等无法静态表达的校验。

## RESTful 约束

- 新增或调整接口时，必须优先遵循 RESTful API 风格，按资源语义选择 HTTP 方法：查询使用 `GET`，新增使用 `POST`，整体替换使用 `PUT`，删除使用 `DELETE`。
- 请求参数不得全部散落在 `@RequestParam` 中。除路径资源标识外，复杂参数、更新内容和表单数据必须通过 `@RequestBody` DTO 承载。

## 返回值规则

- Controller 接口禁止返回 `Map<String, Object>` 或其他 Map 类型作为业务数据载体。
- 必须使用 DTO 或 VO 封装返回数据，确保结构可维护、可追踪、可导航。

## DTO 与 VO 最小化复用规则

同一业务表默认只维护代码生成器产出的 `XxxAddDTO`、`XxxUpdateDTO`、`XxxQueryDTO` 与 `XxxVO` 四类契约模型：

- **优先扩展既有 DTO / VO**：在不破坏领域边界与安全隔离的前提下，接口新增或调整少量字段时，直接修改既有 `XxxAddDTO`、`XxxUpdateDTO`、`XxxQueryDTO` 或 `XxxVO`；主子表聚合提交时优先复用子表既有的 `SubAddDTO` / `SubUpdateDTO`（或单表单保存结构），禁止再造字段高度重合的 `SubSaveDTO`。
- **分页、列表与详情默认共用 `XxxVO`**：只要不存在敏感字段泄露、严重 N+1 关联查询或超大字段（如长富文本在大分页列表中造成明显传输退化），详情查询与列表/分页查询统一复用 `XxxVO`（列表不填充的详情专有字段保持 `null`），禁止机械拆分 `XxxDetailVO`、`XxxSimpleVO`、`XxxListItemVO`。
- **允许新建额外 DTO 的边界**：
  1. 独立局部更新接口（如仅传主键与目标状态的启停/上下架端点）若复用含大量必填约束的 `XxxUpdateDTO` 会触发 `@Valid` 校验冲突，或允许客户端覆写本操作禁止修改的敏感业务字段；
  2. 不同账号域（如 `ADMIN` 管理端与 `USER` 用户端）入参语义不同，共用 DTO 存在越权批量赋值（Mass Assignment）风险。
- **允许新建额外 VO 的边界**：
  1. 项目公共规范明确规定的专用模型（如下拉选项固定使用 `SelectOptionVO`，Excel 导出固定使用 `XxxExcelVO`）；
  2. 不同角色权限返回字段存在明确的数据安全或商业敏感信息隔离要求；
  3. 纯统计汇总看板、跨表异构报表等返回结构与单表业务记录无主体重合，或详情包含重度富文本/多维大集合导致列表复用出现已证实的性能退化。

## RESTful 路径与更新参数细则

- 资源路径只使用名词和层级关系，禁止 `query`、`add`、`update`、`delete`、`get`、`download` 等动作片段；确属聚合接口时保留领域名词（例如 `current`、`archive`、`content`）。旧路径不保留兼容映射；RESTful 改造须保持权限码、响应结构和业务逻辑不变，并同步更新调用链中的公开 Service、DAO、Mapper 方法命名。
- 管理端 Controller 使用 `controller/admin` 与 `/admin` 前缀。通用支撑实现留在 `di-plus-base`，HTTP 入口在 `di-plus-boot` 的 `module/support/<feature>/controller/admin` 装配，统一使用 `/admin/support/**` 前缀。
- 客户端前缀和当前 Controller 的资源基础路径必须统一写在类级 `@RequestMapping`。方法级 `@GetMapping`、`@PostMapping`、`@PutMapping`、`@DeleteMapping` 只写相对子路径，例如 `/page`、`/{id}`；基础资源操作使用空路径，不得重复类级的客户端前缀或资源路径。
- Controller 接口方法名必须带动作动词，且不重复当前接口的业务资源名词。单资源接口统一优先使用 `queryPage`、`queryList`、`queryDetail`、`create`、`update`、`delete`；同一 Controller 管理多个子资源或关系时，允许保留区分重载所必需的子资源或关系语义。
- 示例：商品分页查询由类级 `@RequestMapping("/admin/goods")` 与方法级 `@GetMapping("/page")` 组成，完整接口为 `GET /admin/goods/page`；禁止使用 `queryGoodsPage` 或 `GET /admin/goods/queryPage`。
- 分页、列表及筛选查询统一采用 `GET`，复杂查询 DTO 使用 `@ModelAttribute`（或等价 query params）绑定，不得在 GET 请求中使用 `@RequestBody`。
- 新增使用 `POST`，整体替换使用 `PUT`，删除使用 `DELETE`。所有更新场景（含启停、状态变更、密码重置）将资源 ID 放在请求体 DTO 中，不再使用 `@PathVariable` 传递更新 ID。
- DELETE 的批量标识或多字段条件使用 `@RequestBody` DTO/`ValidateList` 承载，避免多个独立 `@RequestParam` 造成契约漂移。

## 下拉框选项查询接口

- 在 Controller 中创建供通用业务下拉框使用的选项查询接口时，方法级映射路径后缀统一使用 `@GetMapping("/options")`；完整接口路径由 Controller 类级 `@RequestMapping` 与方法级 `/options` 组合，不假定固定的客户端前缀或资源路径。
- Controller 接口方法统一命名为 `queryOptions`，只负责接收查询参数、调用所属领域 Service，并将返回结果组装为 `ResponseDTO`。
- Service 返回 `List<SelectOptionVO>`，负责业务可选范围和选项 `label` 的组装；不得使用完整业务 VO、持久化实体或 `Map` 替代轻量选项契约。
- `SelectOptionVO` 的 Long 类型 `value` 必须使用 `@SerializeAsString`，保证前端按字符串 ID 接收，避免 JavaScript 长整型精度丢失。
- DAO 只查询选项实际需要的字段；普通列表接口与下拉选项接口按各自用途独立设计，不对现有 `/list` 接口进行机械替换。
