# 服务端 Excel 导出统一规则

## 适用场景

- 新增或修改服务端 Excel 导出接口、导出查询逻辑、`ExcelVO` 模型或单元格转换逻辑

## 接口与权限契约

- Excel 导出端点统一使用 `GET /exports`（仅在请求体确有必要时才使用 `POST`），查询条件复用列表查询 DTO 并通过 `@ModelAttribute @Valid` 绑定。
- 必须配置与对应业务模块一致的 `@SaCheckPermission` 权限注解，操作审计沿用 Controller 既有的 `@OperateLog` 机制。
- Controller 只负责接收查询条件、调用 Service、处理空结果以及写入下载响应；全部筛选数据由 Service / DAO 按完整筛选条件查询（遵守默认排序与数据权限范围），禁止复用分页接口的当前页结果。
- 空结果统一通过 `ResponseUtil`、`ResponseDTO` 返回前端可识别的业务错误响应，禁止输出空 Excel 文件伪装导出成功。

## ExcelUtil 复用与数据转换

- Excel 生成必须复用 `com.diluxue.diplus.base.common.util.ExcelUtil`：普通导出使用 `exportExcel`；需要水印、统一样式和自适应列宽时使用 `exportExcelWithWatermark` 或 `exportExcelWithWatermarkAndAutoWidth`。禁止在业务 Controller 或 Service 中直接调用 FastExcel、POI 重复编写响应头、样式、水印或列宽逻辑。
- 导出模型使用独立的 `XxxExcelVO` 承载最终单元格内容。枚举、数据字典、日期时间、行政区划编码等必须在服务端 Service 中转换为可读文字后再交给 `ExcelUtil`；禁止依赖前端组件转换，也禁止接收前端回传的展示文字作为可信导出数据。
- 行政区划等服务端导出所需的基础数据或编码转换能力按实际调用模块集中维护复用，禁止从前端源码目录读取 TypeScript 数据，也禁止在多个业务 Service 中复制编码名称映射；仅当出现跨服务端模块的真实复用点时，才将转换能力与资源一并下沉到 `di-plus-base`。
