# 审计日志编码规则

## 适用范围

本规则适用于以下四类审计日志：

- 登录日志：`login_log`
- 操作日志：`operate_log`
- 错误日志：`error_log`
- 数据变更日志：`data_change_log`

系统通过 `AuditEventPublisher`、专用异步执行器和 `AuditPersistenceConsumer` 统一落库。业务代码不得直接调用日志 Mapper 或直接保存日志实体，登录日志规定的 `LoginLogService.log()` 入口除外。

## 公共前置条件

- `DiPlusApplication` 必须继续扫描 `com.diluxue.diplus`，并保持 `@EnableAspectJAutoProxy`，否则统一 Filter、异步组件及审计切面可能无法注册。
- 四类日志没有总启用开关。`audit.async.*` 仅用于调节执行器线程数、队列、关闭等待时间和失败重试次数；未配置时使用代码默认值。
- 审计队列满时会丢弃新任务并打印告警，不会回退到业务线程写库。日志写入失败按 `audit.async.max-retries` 重试，最终失败不影响已经完成的业务请求。
- 反向代理部署需要配置 `audit.client-ip.trusted-proxies`；未配置时不得信任转发请求头中的客户端地址。
- 请求、响应、异常和数据快照统一经过 `AuditContentSanitizer`。密码、Token、验证码、密钥、Cookie、Authorization 等硬拒绝字段不得通过任何注解恢复明文。
- 硬拒绝名单之外的敏感字段必须在 DTO、VO 或实体字段上使用 `@AuditField(policy = AuditFieldPolicy.MASK)` 或 `IGNORE`；自定义脱敏算法实现 `AuditMaskStrategy` 后通过 `strategy` 指定。
- 四张日志表记录操作人 ID、姓名与时间快照，供管理端统一查询与审计追踪。

## 登录日志

### 触发方式

登录相关路径被 `AuditHttpFilter` 排除，不会自动生成登录日志。登录、退出和强制下线流程必须显式构造 `LoginLogEntity`，再调用 `LoginLogService.log()`；无需添加日志注解，也无需启用配置。

必须覆盖以下结果：

- 登录成功：`LoginLogResultEnum.LOGIN_SUCCESS`
- 登录失败：`LoginLogResultEnum.LOGIN_FAIL`
- 主动退出：`LoginLogResultEnum.LOGIN_OUT`
- 强制下线：`LoginLogResultEnum.FORCE_OUT`

### 必填语义

- 始终填写 `loginResult`、`authType`、`loginName`、`occurTime`、客户端 IP 和 User-Agent；失败场景填写稳定错误码 `failureCode` 和安全的失败原因 `remark`。
- `authType` 必须与真实认证方式一致，使用 `LoginAuthTypeEnum.PASSWORD`、`WEIXIN_PHONE`、`SUPER_PASSWORD` 或 `OTHER`，不得根据登录设备猜测认证方式。
- 已找到用户时填写用户 ID 与用户名称；未知账号、验证码失败等场景保留用户输入的 `loginName`，不得伪造 `userId` 或用户名称。
- 登录失败会由 `LoginLogService.log()` 额外发布认证类错误日志，调用方不得再次手工记录同一错误。
- 日志调用必须放在每个终止分支返回之前。新增认证方式时，需要逐项检查成功、失败、退出和管理员强制下线链路是否都有记录。

示例：

```java
LoginLogEntity entity = LoginLogEntity.builder()
        .loginName(loginName)
        .loginResult(LoginLogResultEnum.LOGIN_FAIL.getValue())
        .authType(LoginAuthTypeEnum.PASSWORD.getValue())
        .failureCode("PASSWORD_INVALID")
        .remark("登录名或密码错误")
        .loginIp(ip)
        .userAgent(userAgent)
        .occurTime(LocalDateTime.now())
        .build();
loginLogService.log(entity);
```

## 操作日志

### 自动记录边界

`AuditHttpFilter` 会为非排除路径的已认证 HTTP 请求自动发布操作日志。`AdminInterceptor` 必须把 `RequestUser` 写入 `AuditRequestState`；没有认证用户时不生成操作日志。

以下路径及静态资源默认排除：`/login`、`/admin/login`、`/captcha`、`/actuator/health`、接口文档路径及常见静态资源后缀。给排除路径添加 `@OperateLog` 也不会强制记录。

业务代码不得调用 `OperateLogService` 或 `OperateLogDao` 写操作日志。`OperateLogService` 只提供查询能力。

### 中文业务语义

未添加 `@OperateLog` 的已认证接口仍会记录请求、响应、路由和处理器，但 `module`、`content` 可能为空。需要完整业务语义时：

1. 在整个 Controller 均需记录语义时给类添加 `@OperateLog`；只需覆盖个别接口时给方法添加。
2. Controller 类必须提供 `@Tag(name = ...)`，其名称写入 `module`。
3. Controller 方法必须提供 `@Operation(summary = ...)`，其摘要写入 `content`。
4. `@OperateLog` 应用于 Controller，不得放在普通 Service 或无法取得当前 HTTP 请求的后台方法上。

`di-plus-boot` 已通过 `OperateLogAspectConfig` 注册语义增强切面。`OperateLogConfig` 中的 `corePoolSize`、`queueCapacity` 和 `saveFunction` 是兼容字段，不控制当前统一审计执行器，也不是日志启用开关。

## 错误日志

### 自动记录边界

以下情况由 HTTP 审计链自动生成错误日志：

- `ResponseDTO` 的 `ok` 为 `false`；未提前分类时按业务拒绝、`WARN` 处理。
- HTTP 状态码不小于 400。
- 异常穿过 Filter。
- `GlobalExceptionHandler` 或 `AdminInterceptor` 使用 `AuditErrorMarker` 标记参数、认证、权限、业务或系统错误。

业务代码不得调用 `ErrorLogService` 或 `ErrorLogDao` 写错误日志。`ErrorLogService` 只提供查询能力。

### 自定义错误处理

- 新增全局或局部异常处理器时，返回响应前必须调用 `AuditErrorMarker.markCurrent(type, level)`。
- 在拦截器、Filter 等持有 `HttpServletRequest` 的提前返回点，必须调用 `AuditErrorMarker.mark(request, type, level)`。
- 分类使用 `PARAM_VALIDATION`、`AUTHENTICATION`、`AUTHORIZATION`、`BUSINESS_REJECTION`、`SYSTEM_EXCEPTION`；前四类通常使用 `WARN`，未预期系统异常使用 `ERROR`。
- `AuditErrorMarker` 只记录分类，不携带异常对象。业务代码不得捕获异常后返回成功；未预期异常应进入统一异常链，并按 Java 日志规范打印 `error` 日志。
- 同一请求只保留首次错误分类。登录失败已由登录日志入口同步发布错误事件，不得重复发布。
- 定时任务、消息消费等非 HTTP 场景不会自动生成错误日志。确需进入错误日志表时，使用 `AuditEventPublisher` 发布包含不可变 `AuditContext` 的 `ErrorAuditEventCommand`，不得直接写表。

## 数据变更日志

### 必需组件

记录新增、修改或删除的字段级差异时，必须同时具备：

1. Spring 管理的公开 Service 实现方法上的 `@DataChangeAudit`。
2. 对应快照类型的 `DataChangeLogSnapshotProvider` Spring Bean。
3. `DataChangeLogBusinessTypeEnum` 中的稳定业务类型定义。
4. 可解析为 `Long` 或数字字符串的目标 ID 与快照 ID。
5. 写操作事务；需要确保业务提交成功后才记录时，方法必须使用 `@Transactional`。

注解必须放在实际实现方法上，并由 Spring 代理从外部调用。本类内部直接调用带注解方法不会触发切面。

### 注解字段

- `businessType`：日志归属的业务类型持久化值，必须与 `DataChangeLogBusinessTypeEnum` 一致。
- `action`：使用 `DataChangeLogActionEnum.INSERT`、`UPDATE` 或 `DELETE`。
- `targetDataId`：目标业务数据 ID 的 SpEL 表达式。
- `operation`：明确的中文业务动作。
- `targetDataName`：可选的目标名称 SpEL 表达式。
- `snapshotBusinessType`、`snapshotDataId`：日志归属对象与实际快照对象不一致时必须填写。

SpEL 可使用命名参数、`#args` 和 `#result`。推荐规则：

- 新增：方法必须返回新增 ID，使用 `targetDataId = "#result"`；返回 `ResponseDTO` 时使用 `#result.data`。
- 修改：使用请求对象或参数中的 ID，例如 `#args[0].id`。
- 删除：使用删除参数中的 ID，例如 `#args[0]`。
- 父资源记录子资源变化：`targetDataId` 指向父资源，`snapshotBusinessType` 与 `snapshotDataId` 指向子资源。

### 快照提供器

- 每个快照业务类型只能有一个 Provider 返回 `true`，避免选择结果依赖 Bean 顺序。
- `snapshot(Long targetDataId)` 必须按主键读取当前完整快照；数据不存在时返回 `null`。
- 新增在业务执行后读取快照；修改在执行前后各读取一次；删除在执行前读取，执行后快照固定为空。
- Provider 不得改变数据，不得复用会附带写操作或权限副作用的查询方法。

示例：

```java
@Transactional(rollbackFor = Exception.class)
@DataChangeAudit(
        businessType = 1,
        action = DataChangeLogActionEnum.UPDATE,
        targetDataId = "#args[0].id",
        operation = "修改商品"
)
public String update(GoodsUpdateDTO updateDTO) {
    // 业务更新
}
```

```java
@Component
public class GoodsDataChangeLogSnapshotProvider implements DataChangeLogSnapshotProvider {

    @Resource
    private GoodsDao goodsDao;

    @Override
    public boolean supports(int businessType) {
        return businessType == DataChangeLogBusinessTypeEnum.GOODS.getValue();
    }

    @Override
    public Object snapshot(Long targetDataId) {
        return goodsDao.selectById(targetDataId);
    }
}
```

### 字段与跳过条件

- 快照字段需要在实体或快照类上添加 `@DataChangeLogFieldLabel("中文名称")`，否则详情显示 Java 字段名。
- 自定义敏感字段同时使用 `@AuditField`；数据变更模式还会自动掩码常见手机号、证件号、银行卡号和地址字段。
- 当前 `DataChangeAuditAspect` 只使用 `@DataChangeLogFieldLabel` 生成结构化字段差异。不得依赖旧的 `@DataChangeLogFieldEnum`、`@DataChangeLogFieldDict`、`@DataChangeLogFieldSql` 或 `@DataChangeLogFieldBigDecimal` 转换当前审计详情展示值。
- 目标 ID 无法解析、找不到 Provider、前后快照没有字段差异、业务方法抛出异常或事务回滚时，不生成数据变更日志。
- 有事务时事件在事务提交后发布；无事务时方法成功返回后立即发布。
- `@DataChangeAudit` 当前固定记录为人员操作来源。系统任务或第三方调用需要正确区分来源时，应发布 `DataChangeAuditEventCommand` 并填写对应来源类型，不得冒充人员操作。

### 业务档案及独占明细

- 档案的字段变更记录统一接入系统支撑的数据变更日志。操作日志保留请求轨迹。新增、导入、修改、启停、删除等写入入口使用能够被代理拦截的方法，批量导入在同一事务中逐档投递，失败不留成功记录。
- 独占明细随已授权的主档读取，以业务字段和稳定行序比较。文件仅记录文件管理 ID 和业务说明。动态明细键在日志读取时映射到所属字段的中文名称与查看权限。列表、统计、详情、导出均按当前业务记录范围过滤，原始快照权限不能绕过字段授权。
- 先按完整脱敏 JSON 计算差异，再限制快照存储。超过 20,000 字符时该侧原始快照不落库，保留结构化差异。验证时覆盖大档案末行修改、无变化提交、越权查看与回滚。

## 修改后验证

- 登录功能：逐个检查成功、失败、退出、强制下线终止分支及认证方式。
- Controller：确认是否需要 `@OperateLog`，并检查 `@Tag`、`@Operation` 是否提供准确语义。
- 自定义异常链：确认所有提前返回点已调用正确的 `AuditErrorMarker`。
- 数据写功能：确认注解位于代理可拦截的方法、ID 表达式可解析、业务类型唯一、Provider 可读取前后快照、事务提交后才投递。
- 敏感数据：检查请求、响应、异常和快照中是否存在硬拒绝名单之外的敏感字段，并补充 `@AuditField`。
- 数据库：确认目标环境存在四张日志表及对应时间索引。
