# 服务端字段权限接入规则

## 先向用户确认范围

新增模块、增改字段或改变授权范围时，列出业务字段及其读写入口，集中询问用户：**是否接入字段权限？哪些字段不单独控制，哪些仅可授予查看，哪些还可授予修改？可修改的字段允许在哪些操作中写入？** 未确认的部分等用户答复后再设计、实现，不得自行决定接入或跳过。已确认且未改变的范围直接沿用，跨端共用一次确认结果。

跨模块引用同一个业务字段，沿用原标识。比如部门负责人姓名是 `systemUser.realName`，即使返回属性叫 `managerName` 也不能另授一次权。登录和个人中心读取本人资料沿用原业务规则。

## 登记一份字段目录

在业务模型上用 [@FieldResource](../di-plus-base/src/main/java/com/diluxue/diplus/base/common/permission/FieldResource.java) 标记用途，用 [@FieldProperty](../di-plus-base/src/main/java/com/diluxue/diplus/base/common/permission/FieldProperty.java) 标记属性。`resourceCode` 和 `fieldCode` 各为 1～64 个字符，区分大小写。改显示名称不改标识，退役标识不复用；Java 属性改名时用 `value` 保留原字段标识。

| 位置 | 声明与用途 |
| --- | --- |
| 主输出 `OUTPUT` | 在主 VO 上给出资源标识和中文名。每个业务字段只用 `DEFINE` 定义一次，声明中文名、`editable` 和显示顺序。`editable` 表示业务允许授予修改权，不代表当前人有权修改。 |
| 关联输出、别名及导出 | 用 `MAP` 指向原定义。同名可省略 `value`，跨资源用 `resource` 指定来源。编号与对应名称属于同一授权项时共用同一标识。受控 `ExcelVO` 用 `EXPORT`。 |
| 新增 `CREATE`、编辑 `UPDATE` | 在本操作允许填写的属性上用 `MAP`，不重复声明名称或 `editable`，不映射只读字段。新增必须由用户填写的项标记 `requiredOnCreate = true`。 |
| 普通属性 | 按已确认用途，用 `PLAIN` 或类上的 `plain` 二选一声明，如定位用的主键。普通属性不受字段过滤，不能借此放行受控资料或绕过操作校验。密码、内部标记等不应对外提供的值不得放入展示模型。 |

`PLAIN` 属性不进入字段权限授权目录，`canViewField`/`canEditField` 对其恒为 `false`；不得用 `canViewField`/`canEditField` 作为 `PLAIN` 属性、所在列或来源引用的显示门禁。来源行的启停或可用性判断使用对应的受控字段（如 `disabledFlag`）或既有业务条件。

例如，[UserVO](../di-plus-boot/src/main/java/com/diluxue/diplus/boot/module/system/user/domain/vo/UserVO.java) 定义姓名，[DepartmentVO](../di-plus-boot/src/main/java/com/diluxue/diplus/boot/module/system/department/domain/vo/DepartmentVO.java) 和 [UserGroupMemberVO](../di-plus-boot/src/main/java/com/diluxue/diplus/boot/module/system/usergroup/domain/vo/UserGroupMemberVO.java) 引用它：

```java
// UserVO：类上声明 @FieldResource(value = "systemUser", name = "用户管理", purpose = FieldResource.Purpose.OUTPUT)
@FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "姓名", editable = true, order = 1)
private String realName;

// DepartmentVO：类上已指定资源 systemUser，负责人姓名复用同一查看权
@FieldProperty(kind = FieldProperty.Kind.MAP, value = "realName")
private String managerName;
```

将所有接入的输入、输出、关联和导出类型加入 [MvcConfig.fieldAccess()](../di-plus-boot/src/main/java/com/diluxue/diplus/boot/config/MvcConfig.java) 的同一个 [FieldAccess](../di-plus-base/src/main/java/com/diluxue/diplus/base/common/permission/FieldAccess.java) 注册表。核对继承属性、JSON 名称和别名。漏分类、重复定义、未知映射、别名冲突和只读字段写入须在启动时暴露。**只加注解不算完成注册。**

## 读取、导出与审计

- 分别校验接口操作权、[记录范围](persistence-and-sql.md#显式数据权限接入)和字段权。先按业务条件和范围取数；隐藏字段仍可参与原有搜索、筛选、排序、分组和统计。展示关联资料时也要核对来源记录的范围。
- 分页、详情、嵌套对象及加密前的 JSON 统一使用项目配置的 Jackson。无查看权就省略整个键，不返回 `null` 或占位值；有权时保留原脱敏规则及 `Long`、`BigDecimal` 字符串格式。不要修改共享对象来隐藏字段。
- 选项、拼接标签等在组装前逐项调用 `fieldAccess.canView(resourceCode, fieldCode)`。不得把受限值拼进普通字符串、未登记的对象或 `Map`。例如员工选项只拼可见姓名和部门，无可用文字时留空，不以员工 ID 代替姓名。
- 按[导出规范](excel-export.md)把已登记的表头类型和完整筛选范围内的数据交给 [ExcelUtil](../di-plus-base/src/main/java/com/diluxue/diplus/base/common/util/ExcelUtil.java)。普通、自动列宽、水印及组合导出都须在开流前同步裁剪表头和单元格；无可见列返回 `30005`，空数据按原业务报错，均不生成文件。
- [审计](audit-logging.md)可能发生在最终序列化前，须独立忽略或脱敏受控资料。授权日志只记录操作者、来源、目标、实际权限差异和事务及清理结果。不得记录员工资料原值、合并对象或创建和重置时返回的密码。

## 写入：普通表单与专用动作分开处理

1. **普通表单**：使用已登记的 `@RequestBody` DTO。[FieldRequestAdvice](../di-plus-base/src/main/java/com/diluxue/diplus/base/common/permission/FieldRequestAdvice.java) 在解密后、绑定前过滤。未知属性、重复键或同一属性通过别名重复提交返回 `30001`；已识别但无修改权或本操作不允许写的字段忽略，其他合法输入照常处理。不要把请求体过滤当作对查询参数、导入或内部调用的授权检查。
2. **新增**：先核实 `requiredOnCreate` 项的修改权，缺权返回 `30005`；再用 `@Valid` 校验过滤后的输入。可由系统赋值的项按业务规则赋值。参考 [UserAddDTO](../di-plus-boot/src/main/java/com/diluxue/diplus/boot/module/system/user/domain/dto/UserAddDTO.java)。
3. **编辑**：`@Valid` 校验定位参数，受控业务属性使用 `FieldAccess.Update` 校验组。事务内锁定范围内的最新记录和必要关联，用未脱敏原值构造与输入同类型的更新 DTO，例如 [UserUpdateDTO](../di-plus-boot/src/main/java/com/diluxue/diplus/boot/module/system/user/domain/dto/UserUpdateDTO.java)。调用 `fieldAccess.merge(original, input)` 仅覆盖并校验实际提交且有权写的属性；传入绑定得到的原始 `input`，用 `fieldAccess.submitted(input, "属性名")` 区分未提交与显式清空。
4. **保存差异**：保留 `false` 和 `0`，按字段约定处理 `null`、空串及空集合。规范化后比较新旧值，用合并结果校验跨字段规则。写入前复核 `RequestUtil.verifyCurrentSession()`，写入条件保留数据范围并核对影响行数。只更新实际变化的列和关系，清空可空列须显式写 `NULL`。无变化不改时间、不清缓存、不下线。参考 [UserServiceImpl](../di-plus-boot/src/main/java/com/diluxue/diplus/boot/module/system/user/service/impl/UserServiceImpl.java) 的 `updateUser`。
5. **专用动作**：启停、批量调部门等以改变受控字段为目的的入口，除原操作权和数据范围外，必须用 `fieldAccess.requireEdit(...)` 校验目标字段，缺权直接拒绝。角色设置中独立增减成员沿用分配权限，不套用员工表单的角色修改权。

## 修改授权或登录链路时

- 页面、操作、数据范围、字段分别合并有效角色与个人直接授权。字段权限适用于合并后的全部记录；修改包含查看。普通账号默认不授字段，不能从菜单推算；超级管理员也不能修改业务只读字段。复用当前请求的权限，读取失败中止，不跨账号缓存字段判断。
- 角色字段查询须有 `system:role:query` 或 `system:role:field:update`，保存须有后者。个人授权读写须有 `system:user:permission:update` 且目标在 `USER` 范围内。可授项目取自完整业务目录，不按操作者拥有的字段裁剪。
- 角色字段和个人授权按变更项核对原值，角色功能和数据范围各按整栏核对。事务加锁后读取最新关系、受影响账号及保存结果，不使用等锁前的旧快照；原值冲突整批回滚并返回 `30038`。预览按目标用户重算，不能用操作者的权限或部门代替。
- 有实际授权变化时在事务内按来源收齐账号并去重，即使其他来源仍授予相同权限也要处理。改角色覆盖全部有效成员，不受操作者的员工展示范围限制；改个人授权或成员关系处理实际受影响的账号；菜单变更造成授权增减时，合并角色成员和直接获授者。提交后复用 [SessionRevocationService](../di-plus-boot/src/main/java/com/diluxue/diplus/boot/module/system/login/service/SessionRevocationService.java) 刷新授权代次和身份、权限缓存，保留普通授权调整时的有效登录。停用、删除、改密等安全操作仍需注销全部终端。回滚不执行；部分清理失败返回 `30039` 和 `data.failedUserIds`，只重试清理。
- 整合登录与缓存时，身份和权限使用同一账号缓存代次，防止旧请求覆盖新授权。关键写入口同时按[防重复提交规则](duplicate-submission.md)处理。

## 交付检查

按改动覆盖以下场景，参考 [FieldAccessTest](../di-plus-base/src/test/java/com/diluxue/diplus/base/common/permission/FieldAccessTest.java) 和 [FieldPermissionContractTest](../di-plus-boot/src/test/java/com/diluxue/diplus/boot/module/system/user/FieldPermissionContractTest.java)。

- [ ] 接入范围及各字段可授予的动作有用户确认依据；关联属性、别名和导出模型均能追溯到同一声明，注册校验通过。
- [ ] 用无权、只读、可修改账号核对实际响应键、关联标签、导出内容和日志；范围外记录不返回、不计数、不可写。
- [ ] 直接请求覆盖新增缺权、越权夹带、合法与非法输入、未提交与主动清空、无变化、专用动作缺权及批量越界。
- [ ] 涉及授权变更时验证不同来源的授予与撤销、并发等待后读取、旧会话失效、回滚及已提交但清理失败。

## 档案复制和引用

复制新增仅使用本人可读且可写的业务值，编码和审计信息重新生成。款号用料快照由服务器按来源 ID、版本、范围和启用状态复制。历史快照受款号权限及对应来源字段查看权保护。同步只处理本次明确勾选的目标，同时校验来源和目标的范围及版本。受控 Excel 表头缺少字段注册时必须在打开文件流之前拒绝，不能降级成全列输出。

## 面料、辅料与款号引用

- 同一个物料模型由两个独立入口复用。面料权限为 `material:item:*`、`materialItem`、范围 201，辅料权限为 `material:accessory:*`、`materialAccessory`、范围 202。新增字段同步登记两份目录，不相互继承角色授权。分类和单位换算仍全公司共享。
- 服务端依据已匹配入口及持久化类别确定授权，不信任请求体中的类别。列表、详情、变更记录、写入、选料、导出、批量移动和同步均检查所属档案。面料和纱线归面料，其余类型归辅料。
- 款号用料采用快照。客户端只提交来源标识、版本和本款业务值。复制历史用料再验证原行归属、原款范围和来源权限。只有面料可作主面料。禁止在源档编辑时直接改写款号。
- 款号技术资料分别按尺寸表、工艺说明、二次工艺、附件控制。附件只引用文件管理 ID。变更接入系统支撑日志。新款不得沿用已生成的 SKU 和审核状态。

## 人员信息输出

- 创建人、更新人、审核人姓名是原业务资源的只读审计字段，使用 `MAP` 指向原授权，不新增可写权。按页批量解析姓名，无权限或无可用姓名不输出该值。日志保留记录时的操作人姓名。表头筛选、排序只允许登记过的姓名表达式，仍检查原业务字段权限。
- 对负责人、工艺师、消息接收人等人员关联，除业务查看权外，复核 `systemUser.realName` 及员工数据范围。查询、详情、嵌入、选择、导出及导入反查遵守同一规则。不可见、重名或无法解析的员工不能直接取第一条。
- 列表、选择文案和导出不展示人员 ID。普通详情清除人员审计主键，仅超级管理员且有原字段查看权时可在详情额外输出只读 ID。行主键及有权选择、提交、重试所需关联键作为内部标识保留，禁止拼进名称、错误提示或导出。
- 沿用现有角色、新增和修改权限。测试至少覆盖无员工姓名权仍有审计查看权、独立关联越界、无业务字段权、管理员列表与详情差异及历史数据缺失人员。

## 往来单位引用

款号 `factories` 按整组控制，绑定、回显、过滤和导出另查加工厂查询、编码与名称授权。面辅料供应商键复用各档案 `supplierName`，关联名称和键须复核供应商查询、名称授权与来源范围。两类档案按现有公司共享规则处理。新关联锁定身份并核验有效扩展、启用状态。日志按读取时权限再次裁剪。供货料号独立。不得按同名自动绑定手填写入的历史值。详见[往来单位领域说明](../docs/02-业务领域/往来单位领域/往来单位领域说明.md)。

### 衣智业务档案扩展

新增主档列和独占明细列逐字段登记，继承父档范围。独占明细列同时核对父组权限，面料与辅料、加工厂分类与供应商分类分开授权。普通角色无自动新增授权。读取、选择器、复制、快照、导入、导出和日志同步核对。对整组保存的明细按原行匹配，省略及无写权字段保留，明确提交空值且有权时才清空。版本、原行主键和归属由后端核验。新列应补可见、只读、可写、无权、旧客户端及授权隔离测试。

## 档案动态字段和按钮

新增页面应先确认字段和操作权限、记录范围及来源约束。登记资源、锚点和动作白名单，提供元数据查询，按原范围批量读取，服务端逐键鉴权后在主档事务内增量写入。复用字段权限目录和原主档版本，不接收来自浏览器的任意地址或执行代码。同步更新授权说明、开放接口示例和回归用例。 资源、字段键和动作权限见[动态字段契约](../docs/03-开放平台/档案动态字段与按钮通知.md#资源和授权)。

新增业务页面或调整字段授权时，同时执行[动态字段复用规范](dynamic-fields.md)。公司布局、个人列偏好和字段权限各自独立。隐藏和移动不能代替授权，新增填写权与已有记录修改权分别校验。
