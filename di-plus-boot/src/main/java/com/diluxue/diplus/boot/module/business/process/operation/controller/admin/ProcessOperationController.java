package com.diluxue.diplus.boot.module.business.process.operation.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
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
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import com.diluxue.diplus.boot.module.business.process.operation.domain.dto.ProcessOperationAddDTO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.dto.ProcessOperationBatchDTO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.dto.ProcessOperationImportDTO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.dto.ProcessOperationOrderMoveDTO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.dto.ProcessOperationUpdateDTO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.dto.query.ProcessOperationQueryDTO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.vo.ProcessOperationExcelVO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.vo.ProcessOperationLogVO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.vo.ProcessOperationVO;
import com.diluxue.diplus.boot.module.business.process.operation.service.ProcessOperationImporter;
import com.diluxue.diplus.boot.module.business.process.operation.service.ProcessOperationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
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
 * 工序档案管理端 RESTful 控制器。
 *
 * <p>固定基址 {@code /admin/process/operation}，完整提供分页（兼容部位右侧反查）、详情、新增、编辑、
 * 批量启停、批量审核/撤审、同分类调序、批量移动分类、前置工序生成、批量删除、19 列同步导入、
 * CURRENT/ALL 全量导出、防泄露下拉选项与受控变更日志端点。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "工序档案·工序主档")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/process/operation")
public class ProcessOperationController {

    /** 导出文件名前缀。 */
    private static final String EXPORT_FILE_PREFIX = "工序档案_";

    /** 导出工作表名称。 */
    private static final String EXPORT_SHEET_NAME = "工序档案";

    /** 导出文件扩展名。 */
    private static final String EXPORT_FILE_SUFFIX = ".xlsx";

    private final ProcessOperationService processOperationService;
    private final ProcessOperationImporter processOperationImporter;

    /**
     * 同源分页查询工序档案列表（支持分类含子孙、工序组、部位反查及表头筛选排序）。
     *
     * <p>执行流程：步骤一 -> 校验查询权与入参 -> 步骤二 -> 委托服务层执行分页并组装关联展示字段返回。</p>
     *
     * @param query 分页筛选与排序参数
     * @return 工序档案分页视图结果
     */
    @GetMapping("/page")
    @SaCheckPermission(value = ProcessEnums.PERM_OPERATION_QUERY, type = "admin")
    @Operation(summary = "分页查询工序档案")
    public ResponseDTO<PageResult<ProcessOperationVO>> queryPage(@Valid @ModelAttribute ProcessOperationQueryDTO query) {
        // 同时复用于部位档案右侧只读关联工序分页反查（传 partId）
        return ResponseDTO.ok(processOperationService.queryPage(query));
    }

    /**
     * 查询单条工序档案详情。
     *
     * <p>执行流程：步骤一 -> 校验查询权 -> 步骤二 -> 委托服务层返回带关联部位有序明细的详情视图。</p>
     *
     * @param id 工序主键 ID
     * @return 工序档案详情视图
     */
    @GetMapping("/{id}")
    @SaCheckPermission(value = ProcessEnums.PERM_OPERATION_QUERY, type = "admin")
    @Operation(summary = "查询工序档案详情")
    public ResponseDTO<ProcessOperationVO> queryDetail(@PathVariable Long id) {
        // 委托服务层查询详情并按字段权限裁剪
        return ResponseDTO.ok(processOperationService.queryDetail(id));
    }

    /**
     * 新建工序档案（兼管复制新建提交）。
     *
     * <p>执行流程：步骤一 -> 校验防重、新建权与入参 -> 步骤二 -> 委托服务层事务建档并返回雪花主键 ID。</p>
     *
     * @param input 工序新增请求参数
     * @return 新建工序主键 ID
     */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = ProcessEnums.PERM_OPERATION_CREATE, type = "admin")
    @Operation(summary = "新建工序档案")
    public ResponseDTO<Long> create(@Valid @RequestBody ProcessOperationAddDTO input) {
        // 委托服务层计算只读工序单价、校验互斥与组末唯一并同步部位关联
        return ResponseDTO.ok(processOperationService.create(input));
    }

    /**
     * 编辑工序档案。
     *
     * <p>执行流程：步骤一 -> 校验防重、编辑权与定位版本 -> 步骤二 -> 委托服务层核验未审核锁定并合并更新。</p>
     *
     * @param input 工序编辑请求参数
     * @return 空成功响应
     */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = ProcessEnums.PERM_OPERATION_UPDATE, type = "admin")
    @Operation(summary = "编辑工序档案")
    public ResponseDTO<Void> update(@Valid @RequestBody ProcessOperationUpdateDTO input) {
        // 委托服务层执行已审核锁定、编码唯一性校验、重算工序单价与部位同步
        processOperationService.update(input);
        return ResponseDTO.ok();
    }

    /**
     * 批量启用工序档案。
     *
     * <p>执行流程：步骤一 -> 校验防重与启用权 -> 步骤二 -> 委托服务层校验 status 字段改权并按前置停用态条件更新。</p>
     *
     * @param input 批量定位参数
     * @return 空成功响应
     */
    @PutMapping("/enable")
    @RepeatSubmit
    @SaCheckPermission(value = ProcessEnums.PERM_OPERATION_ENABLE, type = "admin")
    @Operation(summary = "批量启用工序档案")
    public ResponseDTO<Void> batchEnable(@Valid @RequestBody ProcessOperationBatchDTO input) {
        // 委托服务层核验 status 修改权并执行停用 -> 启用流转
        processOperationService.changeStatus(input, ProcessEnums.EnableStatus.ENABLED.getValue());
        return ResponseDTO.ok();
    }

    /**
     * 批量停用工序档案。
     *
     * <p>执行流程：步骤一 -> 校验防重与停用权 -> 步骤二 -> 委托服务层校验 status 字段改权并按前置启用态条件更新。</p>
     *
     * @param input 批量定位参数
     * @return 空成功响应
     */
    @PutMapping("/disable")
    @RepeatSubmit
    @SaCheckPermission(value = ProcessEnums.PERM_OPERATION_DISABLE, type = "admin")
    @Operation(summary = "批量停用工序档案")
    public ResponseDTO<Void> batchDisable(@Valid @RequestBody ProcessOperationBatchDTO input) {
        // 委托服务层核验 status 修改权并执行启用 -> 停用流转
        processOperationService.changeStatus(input, ProcessEnums.EnableStatus.DISABLED.getValue());
        return ResponseDTO.ok();
    }

    /**
     * 批量单级审核工序档案（0 -> 1）。
     *
     * <p>执行流程：步骤一 -> 校验防重与审核权 -> 步骤二 -> 委托服务层执行未审核 -> 已审核流转并记录审核人时间。</p>
     *
     * @param input 批量定位参数
     * @return 空成功响应
     */
    @PutMapping("/audit")
    @RepeatSubmit
    @SaCheckPermission(value = ProcessEnums.PERM_OPERATION_AUDIT, type = "admin")
    @Operation(summary = "批量审核工序档案")
    public ResponseDTO<Void> batchAudit(@Valid @RequestBody ProcessOperationBatchDTO input) {
        // 委托服务层执行 0 -> 1 单级审核并锁定记录
        processOperationService.changeAudit(input, true);
        return ResponseDTO.ok();
    }

    /**
     * 批量撤销审核工序档案（1 -> 0）。
     *
     * <p>执行流程：步骤一 -> 校验防重与撤审权 -> 步骤二 -> 委托服务层执行已审核 -> 未审核流转并清空审核人时间。</p>
     *
     * @param input 批量定位参数
     * @return 空成功响应
     */
    @PutMapping("/unaudit")
    @RepeatSubmit
    @SaCheckPermission(value = ProcessEnums.PERM_OPERATION_UNAUDIT, type = "admin")
    @Operation(summary = "批量撤销审核工序档案")
    public ResponseDTO<Void> batchUnaudit(@Valid @RequestBody ProcessOperationBatchDTO input) {
        // 委托服务层执行 1 -> 0 撤审解锁
        processOperationService.changeAudit(input, false);
        return ResponseDTO.ok();
    }

    /**
     * 同分类上下移调整工序排序号。
     *
     * <p>执行流程：步骤一 -> 校验防重、排序权与入参 -> 步骤二 -> 委托服务层核验 sortOrder 改权、未审核与最小段重排。</p>
     *
     * @param input 调序请求参数
     * @return 空成功响应
     */
    @PutMapping("/move-order")
    @RepeatSubmit
    @SaCheckPermission(value = ProcessEnums.PERM_OPERATION_SORT, type = "admin")
    @Operation(summary = "调整工序排序")
    public ResponseDTO<Void> updateOrder(@Valid @RequestBody ProcessOperationOrderMoveDTO input) {
        // 委托服务层锁同分类工序并保护已审核记录
        processOperationService.moveOrder(input);
        return ResponseDTO.ok();
    }

    /**
     * 批量移动工序至目标未删除工序分类。
     *
     * <p>执行流程：步骤一 -> 校验防重与移动分类权 -> 步骤二 -> 委托服务层核验 categoryId 改权、未审核及组末唯一后移动。</p>
     *
     * @param input 移动分类参数
     * @return 空成功响应
     */
    @PutMapping("/move-category")
    @RepeatSubmit
    @SaCheckPermission(value = ProcessEnums.PERM_OPERATION_MOVE, type = "admin")
    @Operation(summary = "批量移动工序分类")
    public ResponseDTO<Void> batchMoveCategory(@Valid @RequestBody ProcessOperationBatchDTO input) {
        // 委托服务层锁检未审核与目标分类组末唯一后原子移动
        processOperationService.moveCategory(input);
        return ResponseDTO.ok();
    }

    /**
     * 按默认展示序生成前置工序。
     *
     * <p>执行流程：步骤一 -> 校验防重与前置工序生成权 -> 步骤二 -> 委托服务层核验 preOperationId 改权与未审核后批量生成。</p>
     *
     * @param input 前置工序生成参数
     * @return 空成功响应
     */
    @PostMapping("/generate-pre")
    @RepeatSubmit
    @SaCheckPermission(value = ProcessEnums.PERM_OPERATION_GENERATE_PRE, type = "admin")
    @Operation(summary = "按默认序生成前置工序")
    public ResponseDTO<Void> generatePre(@Valid @RequestBody ProcessOperationBatchDTO input) {
        // 委托服务层按默认序串接上一条为下一条的前置工序，遇已审整批拒绝
        processOperationService.generatePre(input);
        return ResponseDTO.ok();
    }

    /**
     * 批量逻辑删除工序档案。
     *
     * <p>执行流程：步骤一 -> 校验防重与删除权 -> 步骤二 -> 委托服务层锁检未审与三类跨表引用并同步软删部位关联。</p>
     *
     * @param input 批量删除定位参数
     * @return 空成功响应
     */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = ProcessEnums.PERM_OPERATION_DELETE, type = "admin")
    @Operation(summary = "批量删除工序档案")
    public ResponseDTO<Void> delete(@Valid @RequestBody ProcessOperationBatchDTO input) {
        // 委托服务层锁内核验未审及前置/部位默认/外发工序引用后逻辑删除
        processOperationService.delete(input);
        return ResponseDTO.ok();
    }

    /**
     * 下载工序档案 19 列 Excel 导入模板。
     *
     * <p>执行流程：步骤一 -> 校验导入权 -> 步骤二 -> 委托导入器写出固定 19 列模板工作簿。</p>
     *
     * @param response HTTP 下载响应
     * @throws IOException 响应流写出失败时抛出
     */
    @GetMapping("/import-template")
    @SaCheckPermission(value = ProcessEnums.PERM_OPERATION_IMPORT, type = "admin")
    @Operation(summary = "下载工序档案导入模板")
    public void downloadTemplate(HttpServletResponse response) throws IOException {
        // 复用 AbstractExcelImporter 生成固定 19 列文本模板
        processOperationImporter.downloadTemplate(response);
    }

    /**
     * 上传 Excel 文件执行工序档案 19 列整批校验与导入。
     *
     * <p>执行流程：步骤一 -> 校验防重与导入权 -> 步骤二 -> 委托导入器解析校验并在全部通过后单事务保存。</p>
     *
     * @param file 上传的 Excel 文件
     * @return 整批校验与导入结果视图
     */
    @PostMapping("/imports/excel")
    @RepeatSubmit
    @SaCheckPermission(value = ProcessEnums.PERM_OPERATION_IMPORT, type = "admin")
    @Operation(summary = "上传 Excel 导入工序档案")
    public ResponseDTO<ExcelImportResultVO<ProcessOperationImportDTO>> importExcel(@RequestParam("file") MultipartFile file) {
        // 任一行错误不落库并返回完整行级错误
        return ResponseDTO.ok(processOperationImporter.importExcel(file));
    }

    /**
     * 修正错误行后全量重传执行工序档案 19 列导入。
     *
     * <p>执行流程：步骤一 -> 校验防重与导入权 -> 步骤二 -> 委托导入器全量重验并在全部通过后单事务保存。</p>
     *
     * @param request 全量重传请求体
     * @return 整批校验与导入结果视图
     */
    @PostMapping("/imports")
    @RepeatSubmit
    @SaCheckPermission(value = ProcessEnums.PERM_OPERATION_IMPORT, type = "admin")
    @Operation(summary = "修正重传导入工序档案")
    public ResponseDTO<ExcelImportResultVO<ProcessOperationImportDTO>> importRows(
            @RequestBody ExcelImportRequestDTO<ProcessOperationImportDTO> request) {
        // 不加控制器级联 @Valid，交由公共导入框架程序化汇总全批行错误
        return ResponseDTO.ok(processOperationImporter.importRows(request));
    }

    /**
     * 按 CURRENT 或 ALL 范围跨页全量导出工序档案（上限 10,000 行）。
     *
     * <p>执行流程：步骤一 -> 校验导出权与筛选参数 -> 步骤二 -> 委托服务查数并转换文本 ->
     * 步骤三 -> 调用 ExcelUtil 按字段查看权裁剪列写出工作簿。</p>
     *
     * @param query    导出筛选及范围参数（scope=CURRENT|ALL）
     * @param response HTTP 下载响应
     * @throws IOException 响应流写出失败时抛出
     */
    @GetMapping("/exports")
    @SaCheckPermission(value = ProcessEnums.PERM_OPERATION_EXPORT, type = "admin")
    @Operation(summary = "导出工序档案")
    public void exportExcel(@Valid @ModelAttribute ProcessOperationQueryDTO query,
                            HttpServletResponse response) throws IOException {
        // 服务层依据 scope=CURRENT|ALL 执行全量筛选、上限判界与枚举转换
        List<ProcessOperationExcelVO> rows = processOperationService.queryExport(query);
        String fileName = EXPORT_FILE_PREFIX
                + DateUtil.format(DateUtil.today(), DateFormatterEnum.YMD)
                + EXPORT_FILE_SUFFIX;
        ExcelUtil.exportExcelWithAutoWidth(response, fileName, EXPORT_SHEET_NAME, ProcessOperationExcelVO.class, rows);
    }

    /**
     * 查询工序档案下拉选项列表。
     *
     * <p>执行流程：步骤一 -> 校验查询权 -> 步骤二 -> 委托服务层按字段查看权组装防泄露选项列表。</p>
     *
     * @param onlyEnabled 是否仅返回启用态工序
     * @param groupId     可选按所属工序组过滤
     * @param excludeId   可选排除指定工序 ID
     * @return 工序下拉选项列表
     */
    @GetMapping("/options")
    @SaCheckPermission(value = ProcessEnums.PERM_OPERATION_QUERY, type = "admin")
    @Operation(summary = "查询工序下拉选项")
    public ResponseDTO<List<SelectOptionVO>> queryOptions(@RequestParam(required = false) Boolean onlyEnabled,
                                                          @RequestParam(required = false) Long groupId,
                                                          @RequestParam(required = false) Long excludeId) {
        // 供部位默认工序、前置工序与外发工序选择复用
        return ResponseDTO.ok(processOperationService.queryOptions(onlyEnabled, groupId, excludeId));
    }

    /**
     * 分页查询指定工序档案的受控变更摘要日志。
     *
     * <p>执行流程：步骤一 -> 校验日志查询权 -> 步骤二 -> 委托服务层绑定业务类型 403 查询安全变更摘要。</p>
     *
     * @param id    工序主键 ID
     * @param query 日志分页筛选参数
     * @return 受控变更摘要日志分页结果
     */
    @GetMapping("/{id}/logs")
    @SaCheckPermission(value = ProcessEnums.PERM_OPERATION_LOG_QUERY, type = "admin")
    @Operation(summary = "查询工序档案变更记录")
    public ResponseDTO<PageResult<ProcessOperationLogVO>> queryLogs(@PathVariable Long id,
                                                                    @Valid @ModelAttribute DataChangeLogQueryDTO query) {
        // 强制绑定业务类型 403 与路径主键返回安全摘要日志
        return ResponseDTO.ok(processOperationService.queryLogs(id, query));
    }
}
