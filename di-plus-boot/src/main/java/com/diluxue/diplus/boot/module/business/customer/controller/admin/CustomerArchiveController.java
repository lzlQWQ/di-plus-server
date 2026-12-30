package com.diluxue.diplus.boot.module.business.customer.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.util.DateFormatterEnum;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.vo.ExcelImportResultVO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.customer.constant.CustomerStatusEnum;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.CustomerActionDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.CustomerArchiveAddDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.CustomerArchiveUpdateDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.CustomerImportDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.CustomerOrderDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.CustomerTranslationImportDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.query.CustomerArchiveQueryDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.vo.CustomerArchiveVO;
import com.diluxue.diplus.boot.module.business.customer.domain.vo.CustomerConfigurationVO;
import com.diluxue.diplus.boot.module.business.customer.domain.vo.CustomerExcelVO;
import com.diluxue.diplus.boot.module.business.customer.domain.vo.CustomerLogVO;
import com.diluxue.diplus.boot.module.business.customer.domain.vo.CustomerTranslationExcelVO;
import com.diluxue.diplus.boot.module.business.customer.service.CustomerArchiveImporter;
import com.diluxue.diplus.boot.module.business.customer.service.CustomerArchiveService;
import com.diluxue.diplus.boot.module.business.customer.service.CustomerTranslationImporter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

/**
 * 客户档案管理端 RESTful 控制器（共 20 个端点）。
 *
 * <p>固定基址 {@code /admin/customer}，仅负责参数绑定、鉴权、防重、操作日志语义与响应包装，
 * 所有业务校验、状态流转、二次精确鉴权与导出组装均下沉至服务层与导入器。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "往来单位·客户档案")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/customer")
public class CustomerArchiveController {

    /** 普通全量筛选导出文件名前缀。 */
    private static final String EXPORT_FILE_PREFIX = "客户档案_";

    /** 普通导出工作表名称。 */
    private static final String EXPORT_SHEET_NAME = "客户档案";

    /** 多语言全量筛选导出文件名前缀。 */
    private static final String TRANSLATION_EXPORT_FILE_PREFIX = "客户多语言_";

    /** 多语言导出工作表名称。 */
    private static final String TRANSLATION_EXPORT_SHEET_NAME = "客户多语言";

    /** 导出文件扩展名。 */
    private static final String EXPORT_FILE_SUFFIX = ".xlsx";

    private final CustomerArchiveService customerArchiveService;
    private final CustomerArchiveImporter customerArchiveImporter;
    private final CustomerTranslationImporter customerTranslationImporter;

    /**
     * 1. 查询客户档案入口生效配置（多语言开关与导入模板元信息）。
     *
     * <p>执行流程：步骤一 -> 校验查询权限 -> 步骤二 -> 调用客户服务返回生效配置视图。</p>
     *
     * @return 客户档案生效配置视图
     */
    @GetMapping("/configuration")
    @SaCheckPermission(value = CustomerStatusEnum.PERM_QUERY, type = "admin")
    @Operation(summary = "查询客户档案配置")
    public ResponseDTO<CustomerConfigurationVO> queryConfiguration() {
        // 读取动态多语言开关与 29 列普通/6 列多语言导入模板契约
        return ResponseDTO.ok(customerArchiveService.queryConfiguration());
    }

    /**
     * 2. 分页查询客户档案列表。
     *
     * <p>执行流程：步骤一 -> 校验查询权限与查询参数 -> 步骤二 -> 委托客户服务执行同源分页查询并按权补齐关联展示字段。</p>
     *
     * @param query 分页、筛选与表头条件
     * @return 客户档案分页结果
     */
    @GetMapping("/page")
    @SaCheckPermission(value = CustomerStatusEnum.PERM_QUERY, type = "admin")
    @Operation(summary = "分页查询客户档案")
    public ResponseDTO<PageResult<CustomerArchiveVO>> queryPage(@Valid @ModelAttribute CustomerArchiveQueryDTO query) {
        // 委托服务层执行表头校验、默认排序分页与关联档案受控填充
        return ResponseDTO.ok(customerArchiveService.queryPage(query));
    }

    /**
     * 3. 查询单个客户档案详情。
     *
     * <p>执行流程：步骤一 -> 校验查询权限 -> 步骤二 -> 委托客户服务读取详情并按字段权填充关联名称与图片预览。</p>
     *
     * @param id 客户档案主键 ID
     * @return 客户档案详情视图
     */
    @GetMapping("/{id}")
    @SaCheckPermission(value = CustomerStatusEnum.PERM_QUERY, type = "admin")
    @Operation(summary = "查询客户档案详情")
    public ResponseDTO<CustomerArchiveVO> queryDetail(@PathVariable Long id) {
        // 委托服务层读取有效客户详情并按审计人展示规则处理 ID 置空
        return ResponseDTO.ok(customerArchiveService.queryDetail(id));
    }

    /**
     * 4. 查询客户档案下拉可选项。
     *
     * <p>执行流程：步骤一 -> 校验查询权限 -> 步骤二 -> 委托客户服务按筛选参数与字段查看权构造选项列表。</p>
     *
     * @param parentCompanyOnly 是否仅返回母公司
     * @param includeDisabled   是否包含已停用客户
     * @param excludeId         需排除的客户 ID
     * @return 客户下拉可选项列表
     */
    @GetMapping("/options")
    @SaCheckPermission(value = CustomerStatusEnum.PERM_QUERY, type = "admin")
    @Operation(summary = "查询客户下拉选项")
    public ResponseDTO<List<SelectOptionVO>> queryOptions(
            @RequestParam(required = false) Boolean parentCompanyOnly,
            @RequestParam(required = false) Boolean includeDisabled,
            @RequestParam(required = false) Long excludeId) {
        // 委托服务层按字段查看权组装编码/名称或回退客户 ID
        return ResponseDTO.ok(customerArchiveService.queryOptions(parentCompanyOnly, includeDisabled, excludeId));
    }

    /**
     * 5. 受控查询指定启用业务员所属部门。
     *
     * <p>执行流程：步骤一 -> 校验客户查询权限 -> 步骤二 -> 委托客户服务核验员工范围、部门字段查看权与启用态后返回部门选项。</p>
     *
     * @param userId 目标业务员用户 ID
     * @return 业务员所属部门选项
     */
    @GetMapping("/salesman/{userId}/department")
    @SaCheckPermission(value = CustomerStatusEnum.PERM_QUERY, type = "admin")
    @Operation(summary = "查询业务员所属部门")
    public ResponseDTO<SelectOptionVO> querySalesmanDepartment(@PathVariable Long userId) {
        // 委托服务层依次执行 system:user:query、USER 数据范围与字段查看权门禁
        return ResponseDTO.ok(customerArchiveService.querySalesmanDepartment(userId));
    }

    /**
     * 6. 新增客户档案。
     *
     * <p>执行流程：步骤一 -> 校验防重、新增权限与受控请求体 -> 步骤二 -> 委托客户服务事务建档并返回新建主键 ID。</p>
     *
     * @param input 客户档案新增请求参数
     * @return 新建客户档案主键 ID（经全局序列化为字符串）
     */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = CustomerStatusEnum.PERM_CREATE, type = "admin")
    @Operation(summary = "新增客户档案")
    public ResponseDTO<Long> create(@Valid @RequestBody CustomerArchiveAddDTO input) {
        // 委托服务层在事务内完成自动发号、唯一性核验、母公司行锁与品牌/图片绑定
        return ResponseDTO.ok(customerArchiveService.create(input));
    }

    /**
     * 7. 编辑客户档案。
     *
     * <p>执行流程：步骤一 -> 校验防重、编辑权限与定位版本号 -> 步骤二 -> 委托客户服务锁行合并差异并事务落库。</p>
     *
     * @param input 客户档案编辑请求参数
     * @return 空成功响应
     */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = CustomerStatusEnum.PERM_UPDATE, type = "admin")
    @Operation(summary = "编辑客户档案")
    public ResponseDTO<Void> update(@Valid @RequestBody CustomerArchiveUpdateDTO input) {
        // 委托服务层按升序锁目标行与母公司行，校验审核锁、开放应用来源限制与受控字段差异
        customerArchiveService.update(input);
        return ResponseDTO.ok();
    }

    /**
     * 8. 批量启用或停用客户档案。
     *
     * <p>执行流程：步骤一 -> 校验防重与启停任一入口权 -> 步骤二 -> 委托客户服务按目标状态二次精确鉴权并条件更新。</p>
     *
     * @param input 仅含定位列表与目标状态的请求体
     * @return 空成功响应
     */
    @PutMapping("/status")
    @RepeatSubmit
    @SaCheckPermission(value = {CustomerStatusEnum.PERM_ENABLE, CustomerStatusEnum.PERM_DISABLE},
            mode = SaMode.OR, type = "admin")
    @Operation(summary = "启停客户档案")
    public ResponseDTO<Void> updateStatus(@Valid @RequestBody CustomerActionDTO input) {
        // 委托服务层按目标 status 二次校验精确启停操作权与 status 字段修改权
        customerArchiveService.changeStatus(input);
        return ResponseDTO.ok();
    }

    /**
     * 9. 批量业务审核或撤销业务审核（0/0 ↔ 1/0）。
     *
     * <p>执行流程：步骤一 -> 校验防重与审核/撤审任一入口权 -> 步骤二 -> 委托客户服务按动作方向二次鉴权并逐级流转。</p>
     *
     * @param input 仅含定位列表与审核动作标记的请求体
     * @return 空成功响应
     */
    @PutMapping("/approval")
    @RepeatSubmit
    @SaCheckPermission(value = {CustomerStatusEnum.PERM_APPROVE, CustomerStatusEnum.PERM_REVOKE},
            mode = SaMode.OR, type = "admin")
    @Operation(summary = "业务审核或撤审客户档案")
    public ResponseDTO<Void> updateApproval(@Valid @RequestBody CustomerActionDTO input) {
        // 委托服务层按 approved 二次鉴权并执行严格两级状态机条件更新
        customerArchiveService.changeApproval(input);
        return ResponseDTO.ok();
    }

    /**
     * 10. 批量财务审核或撤销财务审核（1/0 ↔ 1/1）。
     *
     * <p>执行流程：步骤一 -> 校验防重与财审/撤财审任一入口权 -> 步骤二 -> 委托客户服务按动作方向二次鉴权并逐级流转。</p>
     *
     * @param input 仅含定位列表与财审动作标记的请求体
     * @return 空成功响应
     */
    @PutMapping("/finance-approval")
    @RepeatSubmit
    @SaCheckPermission(value = {CustomerStatusEnum.PERM_FINANCE_APPROVE, CustomerStatusEnum.PERM_FINANCE_REVOKE},
            mode = SaMode.OR, type = "admin")
    @Operation(summary = "财务审核或撤审客户档案")
    public ResponseDTO<Void> updateFinanceApproval(@Valid @RequestBody CustomerActionDTO input) {
        // 委托服务层按 approved 二次鉴权并更新财审状态及财审人/姓名/时间
        customerArchiveService.changeFinanceApproval(input);
        return ResponseDTO.ok();
    }

    /**
     * 11. 列表上下移调整客户排序序号。
     *
     * <p>执行流程：步骤一 -> 校验防重与上移/下移任一入口权 -> 步骤二 -> 委托客户服务按方向二次鉴权并锁行复核本页相邻性调序。</p>
     *
     * @param input 调序请求参数
     * @return 空成功响应
     */
    @PutMapping("/order")
    @RepeatSubmit
    @SaCheckPermission(value = {CustomerStatusEnum.PERM_UP, CustomerStatusEnum.PERM_DOWN},
            mode = SaMode.OR, type = "admin")
    @Operation(summary = "上下移调整客户排序")
    public ResponseDTO<Void> updateOrder(@Valid @RequestBody CustomerOrderDTO input) {
        // 委托服务层校验默认排序、二次方向鉴权、sortOrder 修改权及最小连续行段保护
        customerArchiveService.changeOrder(input);
        return ResponseDTO.ok();
    }

    /**
     * 12. 按当前完整筛选条件跨页导出客户档案（上限 10,000 行）。
     *
     * <p>执行流程：步骤一 -> 校验导出权限与筛选条件 -> 步骤二 -> 委托服务查数并校验上限与非空 ->
     * 步骤三 -> 委托 ExcelUtil 按字段查看权裁剪列并写出自适应列宽工作簿。</p>
     *
     * @param query    客户档案筛选与表头排序参数
     * @param response HTTP 下载响应
     * @throws IOException 写入响应流失败时抛出
     */
    @GetMapping("/exports")
    @SaCheckPermission(value = CustomerStatusEnum.PERM_EXPORT, type = "admin")
    @Operation(summary = "导出客户档案")
    public void exportExcel(@Valid @ModelAttribute CustomerArchiveQueryDTO query,
                            HttpServletResponse response) throws IOException {
        // 服务层执行上限判界与业务字段文字转换，空数据直接抛业务异常不生成空文件
        List<CustomerExcelVO> rows = customerArchiveService.queryExport(query);
        // 使用上海时区业务日期拼接下载文件名
        String fileName = EXPORT_FILE_PREFIX
                + DateUtil.format(DateUtil.today(), DateFormatterEnum.YMD)
                + EXPORT_FILE_SUFFIX;
        // 交由 ExcelUtil 在开流前完成会话复核与无权列裁剪（无可见列返回 30005）
        ExcelUtil.exportExcelWithAutoWidth(response, fileName, EXPORT_SHEET_NAME, CustomerExcelVO.class, rows,
                customerArchiveService.exportColumns());
    }

    /**
     * 13. 下载客户档案普通 29 列 Excel 导入模板。
     *
     * <p>执行流程：步骤一 -> 校验导入权限 -> 步骤二 -> 委托普通导入器输出 29 列模板工作簿。</p>
     *
     * @param response HTTP 下载响应
     * @throws IOException 写入响应流失败时抛出
     */
    @GetMapping("/import-template")
    @SaCheckPermission(value = CustomerStatusEnum.PERM_IMPORT, type = "admin")
    @Operation(summary = "下载客户档案导入模板")
    public void downloadTemplate(HttpServletResponse response) throws IOException {
        // 复用公共导入基类生成固定 29 列文本模板与填写说明
        customerArchiveImporter.downloadTemplate(response);
    }

    /**
     * 14. 上传 Excel 文件执行客户档案 29 列整批校验与导入。
     *
     * <p>执行流程：步骤一 -> 校验防重与导入权限 -> 步骤二 -> 委托普通导入器解析校验并在全部通过后单事务保存。</p>
     *
     * @param file 上传的 .xls 或 .xlsx 文件
     * @return 全量校验与导入结果视图
     */
    @PostMapping("/imports/excel")
    @RepeatSubmit
    @SaCheckPermission(value = CustomerStatusEnum.PERM_IMPORT, type = "admin")
    @Operation(summary = "上传 Excel 导入客户档案")
    public ResponseDTO<ExcelImportResultVO<CustomerImportDTO>> importExcel(@RequestParam("file") MultipartFile file) {
        // 任一行错误整批不写并返回完整可修正明细
        return ResponseDTO.ok(customerArchiveImporter.importExcel(file));
    }

    /**
     * 15. 修正错误行后全量重传执行客户档案 29 列导入。
     *
     * <p>执行流程：步骤一 -> 校验防重与导入权限 -> 步骤二 -> 委托普通导入器全量重验并在全部通过后单事务保存。</p>
     *
     * @param request 包含全部物理行号与原始文本行的重传请求体
     * @return 全量校验与导入结果视图
     */
    @PostMapping("/imports")
    @RepeatSubmit
    @SaCheckPermission(value = CustomerStatusEnum.PERM_IMPORT, type = "admin")
    @Operation(summary = "修正重传导入客户档案")
    public ResponseDTO<ExcelImportResultVO<CustomerImportDTO>> importRows(
            @RequestBody ExcelImportRequestDTO<CustomerImportDTO> request) {
        // 不加控制器级联 @Valid 提前中断，由公共导入框架程序化汇总全批行错误
        return ResponseDTO.ok(customerArchiveImporter.importRows(request));
    }

    /**
     * 16. 按当前完整筛选条件跨页导出客户多语言 6 列（受 {@code partner.use_intl} 开关与 10,000 行上限控制）。
     *
     * <p>执行流程：步骤一 -> 校验多语言导出权限与筛选参数 -> 步骤二 -> 委托服务校验多语言开关与上限取数 ->
     * 步骤三 -> 委托 ExcelUtil 按 6 列权限裁剪写出工作簿。</p>
     *
     * @param query    客户档案筛选与表头排序参数
     * @param response HTTP 下载响应
     * @throws IOException 写入响应流失败时抛出
     */
    @GetMapping("/translations/exports")
    @SaCheckPermission(value = CustomerStatusEnum.PERM_TRANSLATION_EXPORT, type = "admin")
    @Operation(summary = "导出客户多语言")
    public void exportTranslations(@Valid @ModelAttribute CustomerArchiveQueryDTO query,
                                   HttpServletResponse response) throws IOException {
        // 服务层核验多语言开关开启、10,000 行上限与非空数据集
        List<CustomerTranslationExcelVO> rows = customerArchiveService.queryTranslationExport(query);
        // 使用上海时区业务日期构造下载文件名
        String fileName = TRANSLATION_EXPORT_FILE_PREFIX
                + DateUtil.format(DateUtil.today(), DateFormatterEnum.YMD)
                + EXPORT_FILE_SUFFIX;
        // 交由 ExcelUtil 在开流前完成会话复核与 6 列权限裁剪
        ExcelUtil.exportExcelWithAutoWidth(
                response, fileName, TRANSLATION_EXPORT_SHEET_NAME, CustomerTranslationExcelVO.class, rows);
    }

    /**
     * 17. 下载客户多语言 6 列 Excel 导入模板。
     *
     * <p>执行流程：步骤一 -> 校验多语言导入权限 -> 步骤二 -> 委托多语言导入器核验开关并输出 6 列模板。</p>
     *
     * @param response HTTP 下载响应
     * @throws IOException 写入响应流失败时抛出
     */
    @GetMapping("/translations/import-template")
    @SaCheckPermission(value = CustomerStatusEnum.PERM_TRANSLATION_IMPORT, type = "admin")
    @Operation(summary = "下载客户多语言导入模板")
    public void downloadTranslationTemplate(HttpServletResponse response) throws IOException {
        // 多语言导入器内部 checkAccess 强制校验 partner.use_intl 开启
        customerTranslationImporter.downloadTemplate(response);
    }

    /**
     * 18. 上传 Excel 文件执行客户多语言 6 列整批校验与导入。
     *
     * <p>执行流程：步骤一 -> 校验防重与多语言导入权限 -> 步骤二 -> 委托多语言导入器解析校验并在全部通过后单事务保存。</p>
     *
     * @param file 上传的 .xls 或 .xlsx 文件
     * @return 全量校验与导入结果视图
     */
    @PostMapping("/translations/imports/excel")
    @RepeatSubmit
    @SaCheckPermission(value = CustomerStatusEnum.PERM_TRANSLATION_IMPORT, type = "admin")
    @Operation(summary = "上传 Excel 导入客户多语言")
    public ResponseDTO<ExcelImportResultVO<CustomerTranslationImportDTO>> importTranslationsExcel(
            @RequestParam("file") MultipartFile file) {
        // 仅按编码匹配既有客户核对中文名后回写非空译名列
        return ResponseDTO.ok(customerTranslationImporter.importExcel(file));
    }

    /**
     * 19. 修正错误行后全量重传执行客户多语言 6 列导入。
     *
     * <p>执行流程：步骤一 -> 校验防重与多语言导入权限 -> 步骤二 -> 委托多语言导入器全量重验并在全部通过后单事务保存。</p>
     *
     * @param request 包含全部物理行号与原始文本行的重传请求体
     * @return 全量校验与导入结果视图
     */
    @PostMapping("/translations/imports")
    @RepeatSubmit
    @SaCheckPermission(value = CustomerStatusEnum.PERM_TRANSLATION_IMPORT, type = "admin")
    @Operation(summary = "修正重传导入客户多语言")
    public ResponseDTO<ExcelImportResultVO<CustomerTranslationImportDTO>> importTranslationRows(
            @RequestBody ExcelImportRequestDTO<CustomerTranslationImportDTO> request) {
        // 不加控制器级联 @Valid 提前中断，由公共导入框架程序化汇总全批行错误
        return ResponseDTO.ok(customerTranslationImporter.importRows(request));
    }

    /**
     * 20. 分页查询指定客户档案的受控操作变更摘要日志。
     *
     * <p>执行流程：步骤一 -> 校验变更记录查询权限 -> 步骤二 -> 委托服务强制绑定业务类型 6 与路径主键查询受控摘要日志。</p>
     *
     * @param id    客户档案主键 ID
     * @param query 分页与日志筛选参数
     * @return 受控操作日志分页结果
     */
    @GetMapping("/{id}/logs")
    @SaCheckPermission(value = CustomerStatusEnum.PERM_LOG_QUERY, type = "admin")
    @Operation(summary = "查询客户档案变更记录")
    public ResponseDTO<PageResult<CustomerLogVO>> queryLogs(@PathVariable Long id,
                                                            @Valid @ModelAttribute DataChangeLogQueryDTO query) {
        // 强制绑定业务类型 6 与路径客户主键，直接通过 queryByTarget 读取受控摘要
        return ResponseDTO.ok(customerArchiveService.queryLogs(id, query));
    }

    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.system.design.PageWorkbook rowWorkbook;

    @GetMapping("/{id}/row-fields/export")
    @Operation(summary = "导出客户收货地址明细动态列")
    @SaCheckPermission(value = {CustomerStatusEnum.PERM_QUERY, CustomerStatusEnum.PERM_EXPORT}, type = "admin")
    public void exportRowFields(@PathVariable Long id, @RequestParam String section,
                                HttpServletResponse response) throws IOException {
        var detail = customerArchiveService.queryDetail(id);
        rowWorkbook.exportRows(com.diluxue.diplus.boot.module.system.design.PageModule.customer,
                section, detail, detail.getVersion(), response);
    }

    @PostMapping(value = "/{id}/row-fields/import", consumes = "multipart/form-data")
    @Operation(summary = "预览收货地址明细动态列导入，随客户保存生效")
    @SaCheckPermission(value = {CustomerStatusEnum.PERM_QUERY, CustomerStatusEnum.PERM_IMPORT,
            CustomerStatusEnum.PERM_UPDATE}, type = "admin")
    public ResponseDTO<java.util.Map<String, java.util.Map<String, java.util.List<String>>>> previewRowFields(
            @PathVariable Long id, @RequestParam String section, @RequestParam("file") MultipartFile file) {
        var detail = customerArchiveService.editableDetail(id);
        return ResponseDTO.ok(rowWorkbook.previewRows(com.diluxue.diplus.boot.module.system.design.PageModule.customer,
                section, detail, detail.getVersion(), file));
    }
}
