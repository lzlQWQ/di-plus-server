# 业务 Excel 导入接入手册（服务端）

> 基础档案允许导入历史业务编码。编码按文本保留，可为空，空白在写入阶段经 `BizNoUtil` 发号。非空时要求编码修改权并检查长度及数据库唯一范围。主键、自动编码来源、审计和归属字段继续由服务端控制。


## 适用范围和复用入口

新增业务 Excel 导入时，必须继承 `AbstractExcelImporter<T, P>`，复用模板生成、文件解析、整批校验编排和结果协议。不得在 Controller 或业务 Service 重新用 FastExcel、POI 编写同类解析、错误汇总和模板逻辑。

路径均相对服务端工程根目录：

| 文件或目录 | 职责 |
| --- | --- |
| `di-plus-base/src/main/java/com/heying/base/module/support/excelimport/` | 公共 DTO、VO、枚举、列定义、错误集合及导入基类 |
| `di-plus-boot/src/main/java/com/heying/boot/module/business/mall/goods/service/GoodsImporter.java` | 具体业务扩展参考 |
| `di-plus-boot/src/main/java/com/heying/boot/module/business/mall/goods/domain/dto/GoodsImportDTO.java` | 原始字符串输入及字段约束 |
| `di-plus-boot/src/main/java/com/heying/boot/module/business/mall/goods/domain/bo/GoodsPreparedBO.java` | 仅内部传递的准备对象 |
| `di-plus-boot/src/main/java/com/heying/boot/module/business/mall/goods/controller/admin/GoodsController.java` | 现有三个 HTTP 入口 |
| `di-plus-boot/src/main/java/com/heying/boot/module/business/mall/goods/service/GoodsImportSaveService.java` | `saveImported` 整批事务保存 |

前端契约见 [管理端接入手册](../../di-plus-admin/.project-rules/excel-import.md)。商品 Controller 位于 `controller/admin`，新业务按主约束放入对应使用方包。

## 接入前明确职责

| 层次 | 应实现的内容 |
| --- | --- |
| 输入 DTO | 仅模板可填写的原始字符串和 Jakarta 字段约束 |
| 业务 Importer | 有序列定义、业务访问校验、转换及整批业务校验、保存委托 |
| 准备 BO | 类型转换后的业务对象及必要关联快照，不对外绑定 |
| 业务 Service | 经 Spring 代理一次事务保存全部准备对象及关联数据 |
| Controller | 三个接口、权限、防重复提交、操作审计、统一响应 |
| 前端 | 列与编辑器、API 适配、列表打开及刷新 |

先列出字段与表头、必填和长度、枚举及日期格式、唯一性及查重范围、关联资料规则、登录机构与写入权限、保存后的状态和关联写入。以上业务语义不能由公共框架推断，也不能直接套用商品专属规则。

## 第一步：定义原始输入和有序列

- 定义独立 `XxxImportDTO`，提供可实例化的无参构造和可写属性；所有模板属性必须是直接的 `String` 字段。非法枚举、日期、数字必须能先作为原文进入 DTO，再汇总行错误，不能在反序列化阶段转为数字、日期或实体。
- 不接收主键、归属机构、状态、编号、审计字段等服务端控制字段。不要复用包含这些属性的新增 DTO 或 Entity。
- 必填使用 `@NotBlank`，长度使用 `@Size`。公共父类从 DTO 校验元数据派生模板的 `required`、`maxLength`，业务手工填写这两个列属性不会成为依据。其他 Jakarta 约束仍参与逐行校验，但不会自动成为模板格式说明。
- `columns()` 返回按模板顺序排列的 `List<ExcelImportTemplateColumnBO>`；每列声明 `fieldName`、中文 `title`，按需声明 `options`（可选文本）与 `formatDescription`。字段、标题均须非空且唯一；字段必须存在、可写且为字符串，不支持嵌套属性路径。
- 例如 `ExcelImportTemplateColumnBO.builder().fieldName("name").title("姓名").build()`；枚举选项从业务枚举产生，不重复维护另一份固定映射。
- 列定义统一驱动表头、解析、错误排序和模板说明；前端列字段、标题、顺序同步。模板选项和格式说明只是填写辅助，业务仍须在服务端校验合法值。
- DTO 无法实例化或列配置非法属于内部配置错误，不能伪装成用户上传错误。

## 第二步：实现业务 Importer

具体导入器注册为 Spring Bean，继承 `AbstractExcelImporter<XxxImportDTO, XxxPreparedBO>`。构造函数接收 `jakarta.validation.Validator` 并调用 `super(validator)`，同时注入现有业务服务。父类自身不注册为独立 Bean，Controller 注入具体导入器；业务保存 Service 不反向注入导入器。

| 方法 | 必须实现或默认值 | 实现要求 |
| --- | --- | --- |
| `inputType()` | 必须实现 | 返回原始输入 DTO 的 `Class` |
| `columns()` | 必须实现 | 返回本业务的有序列定义 |
| `validateAndConvert(rows, errors)` | 必须实现 | 无写入地校验全部行并返回准备对象 |
| `save(prepared)` | 必须实现 | 只委托另一 Bean 的整批事务保存方法 |
| `checkAccess()` | 默认无操作 | 按业务校验登录上下文、有效机构及写入资格；不能误以为默认已授权 |
| `templateFileName()` | 默认 `导入模板.xlsx` | 可覆盖业务文件名，保留后缀 |
| `templateInstructions()` | 默认空列表 | 只补充业务专属填写说明，公共限制由父类生成 |

三个公开入口 `downloadTemplate(response)`、`importExcel(file)`、`importRows(request)` 均为 `final`，每次先调用 `checkAccess()`，不能覆盖公共流程。不要另建解析器、注册中心或平行导入框架。

`validateAndConvert` 的具体要求：

1. 参数为 `List<ExcelImportRowDTO<T>> rows, ExcelImportErrors errors`。每次从可信登录上下文取得机构等服务端字段，请求数据、错误、准备对象和关联缓存都用本次调用的局部变量，不保存在单例成员中。
2. 对全部行做格式转换和业务检查，错误通过 `errors.add(rowNumber, "字段名", "安全的中文原因")` 累积；不要因第一条可修正错误抛异常终止整批。
3. 转换写入独立准备 BO 或实体，保留原始 DTO 内容供前端回显。该回调发生在公共 Jakarta Validation **之前**，因此必须能够处理空白、空值和非法格式，不能假设注解已经过滤输入。
4. 按整批键集合查询关联数据与冲突，校验批内重复和数据库现状。修正重传时同样重新查库，不能信任之前通过的行或客户端的 `valid`。重复判定采用业务统一标准化值，必要时标记所有重复行。
5. 错误字段使用真实模板属性名，前端才能允许修正；多个字段都需要修改时分别登记。未声明字段或整行错误可显示原因，但不会扩大 `invalidFields`，可能没有可编辑单元格。
6. 没有任何错误时，返回列表必须与输入行数相等且没有空元素，否则父类判定内部配置错误并拒绝保存。存在错误时公共流程绝不调用保存。
7. 权限、配置、数据库及其他系统异常直接进入统一异常链，不转换为行错误；错误原因不得拼接完整证件号、电话或其他机构详情。

## 第三步：实现整批事务保存

`save(prepared)` 调用另一 Spring Bean 的公开 `saveImported(List<XxxPreparedBO>)` 等方法，该方法使用 `@Transactional(rollbackFor = Exception.class)`，一次调用内保存全部行和关联数据。

- 公共基类只保证“整批无错误才调用一次保存”，**不替业务开启事务**。依靠 Importer 内部 `save()` 上的事务注解会遇到自调用边界，不能保证代理生效。
- 禁止校验阶段写库、逐行独立事务、异步写入、吞掉写入异常或捕获后返回成功；任一写入失败必须让整批回滚。
- 不在保存循环重新调用包含校验的普通新增方法。复用业务已有的持久化步骤，但输入必须是本轮服务端产生的准备对象，不能让 Controller 直接绑定 BO。
- 主键、工单编号、审计字段及业务状态继续遵循项目统一能力；涉及关联实体的复用与新增必须放在同一事务中。
- 查重后到保存前仍可能发生并发竞争，当前框架没有严格幂等和并发唯一性保证。业务有此要求时单独设计数据库约束或一致性方案，不能把前端互斥或 `@RepeatSubmit` 当作保证。

## 第四步：接入 Controller、权限和审计

在业务 Controller 的类级 `@RequestMapping("/admin/<业务资源>")` 下提供以下相对路径；商品的基础路径为 `/admin/mall/goods`。

| 方法和相对路径 | 方法参数 | 委托及返回 |
| --- | --- | --- |
| `GET /import-template` | `HttpServletResponse response` | `importer.downloadTemplate(response)`，直接文件响应 |
| `POST /imports/excel` | `@RequestParam("file") MultipartFile file` | `ResponseDTO.ok(importer.importExcel(file))` |
| `POST /imports` | `@RequestBody ExcelImportRequestDTO<XxxImportDTO> request` | `ResponseDTO.ok(importer.importRows(request))` |

- 三个入口全部配置同一业务导入权限 `@SaCheckPermission`；商品为 `mall:goods:importGoods`，其他模块替换为本模块权限。同步 `sql/mysql/seed.sql` 菜单权限及角色关系，角色授权仍按部署流程完成。
- 两个 POST 入口参考现有实现配置 `@RepeatSubmit`、`@OperateLog`，并提供准确的 `@Operation` 与 Controller `@Tag`；按审计子约束核对操作语义。
- 不在 Controller 给整批业务行增加级联 `@Valid` 提前中断；DTO 字段继续保留 Jakarta 注解，由公共流程程序化校验以汇总全部错误。请求结构由公共入口统一检查。
- Importer 返回 `ExcelImportResultVO<T>`，统一 `ResponseDTO` 外壳只在 Controller 组装。字段校验失败是正常的导入结果，不要把 `VALIDATION_FAILED` 转成拦截器无法交给组件处理的通用失败响应。
- 公共请求的 `rows`、行 `data` 和结果 `rows` 已使用 `@AuditField(policy = AuditFieldPolicy.IGNORE)`。复用这些类型，不记录全量输入、响应、公式或含敏感值的异常；业务日志只保留操作语义、数量等必要信息。
- 模板生成直接复用父类及 `ExcelUtil.exportImportTemplate`，不另维护静态模板。公共模板包含数据页、说明页、隐藏选项页、文本格式、下拉和填写提示。

## 公共输入与结果协议

首次上传是 `multipart/form-data`，文件字段必须叫 `file`；修正重传是以下结构，`data` 内容替换为真实业务字符串字段：

```json
{
  "rows": [
    { "rowNumber": 2, "data": { "name": "示例姓名", "submitDate": "2026-09-17" } }
  ]
}
```

- 文件仅 `.xls`、`.xlsx`，上限 10 MiB；读取第一张工作表，第一行表头的文字、数量和顺序须与列定义一致。模板列之外的非空数据会被拒绝。
- 全空行忽略，部分为空的行保留，公式不执行而返回可修正的字段错误。保留原始物理行号，表头为第 1 行，数据通常从第 2 行开始。
- 文件及 JSON 均要求 1 至 1000 行；JSON 中每行及 `data` 非空，`rowNumber` 为唯一正整数，不能传数字字符串、小数或分页序号。
- 重传必须携带上一轮全部行，包括正确行；协议没有批次标识，服务端不能验证调用方是否遗漏了原批次行，只会校验本次收到的整批数据。因此前端必须复用公共全量重传实现。

| 结果字段 | 含义 |
| --- | --- |
| `status` | `VALIDATION_FAILED` 或 `SUCCESS` |
| `totalCount / validCount / invalidCount` | 本次总行数、正确行数、错误行数，后两者之和等于总数 |
| `savedCount` | 校验失败为 0；保存成功等于总行数 |
| `rows` | 全部行，每行包含 `rowNumber`、原始 `data`、`valid`、`validationFailureReasons`、`invalidFields` |

错误按模板字段顺序归并去重，正确行的两个错误数组为空。任一行错误时整批不保存；全部通过时自动保存，保存正常返回后才生成 `SUCCESS`。文件结构、授权、内部配置及系统异常走项目统一错误响应，不伪装成 `SUCCESS` 或可编辑行错误。

## 商品示例与通用框架的区别

商品的五列为商品名称、分类路径、产地、价格、备注，输入全部保留字符串原文。`GoodsImporter` 按完整分类路径和有效字典名称转换，处理分隔符转义、未知名称、歧义和非负元金额；新增状态统一预约中、下架。`GoodsImportSaveService.saveImported` 在独立事务内统一锁定分类及祖先、逐条委托真实写入和审计，任一失败整批回滚。这些是商城规则，新业务按自身领域实现。
## 接入验收清单

1. 核对输入 DTO、后端列定义、生成模板与前端列配置一致；新业务模板实际填写后能够导入。
2. 校验错误能一次返回全部行及准确字段；原文保留；任一错误不调用保存；修正后与原正确行一起重算批内及数据库冲突。
3. 正确整批只调用一次保存；通过真实 Spring 代理验证第二行或关联写入失败时整体回滚，成功时全部提交。模拟回滚资源测试不等于真实数据库联调。
4. 核对三个入口权限、有效机构或写入资格、伪造系统字段隔离、敏感审计忽略、异常传播及前端成功刷新。
5. 修改公共框架时参考 `AbstractExcelImporterTest`，覆盖模板、错误汇总、行号、容量、公式、空行及配置边界；业务参考 `GoodsImporterTest` 与 `GoodsMysqlIntegrationTest`。新业务按自己的规则补充验证，不机械复制商品专属断言。
6. 执行 Maven 前按主约束解析并确认可执行文件、配置和本地仓库，再执行受影响检查；记录未执行的数据库、浏览器或真实联调项，不引用历史测试记录声称本次通过。

当前实现是同步整批导入，没有服务端暂存、批次查询、异步任务、断点恢复或部分成功保存。新增模块首先复用上述现有边界，额外需求须明确范围后另行设计。

## 面辅料整档导入

面辅料按 30 列固定表头导入，明细按单元格内换行和竖线分列。字段、权限、转义、旧模板与往返示例见服务端 `docs/02-业务领域/物料领域/面辅料与款号操作指南.md`。面辅料显式兼容旧版四列表头，不放宽其他业务表头校验。导入不可覆盖现有编码，导出不会携带款号快照。

## 款号整档

54 列工作表显式兼容原编码与名称两列，详见服务端 `docs/02-业务领域/产品领域/款号档案操作与待办.md`。新增字段时同步核对 DTO、导出 VO、导出注册、模板、前端纠错列和权限。明细使用公共 ExcelDetailCells 转义。业务字段只接收固定白名单，禁用客户端提交快照正文。导出按已执行查询及字段权限裁剪。保留自动编号和历史非标准编码兼容性。
