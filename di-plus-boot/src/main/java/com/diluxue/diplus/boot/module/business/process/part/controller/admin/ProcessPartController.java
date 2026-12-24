package com.diluxue.diplus.boot.module.business.process.part.controller.admin;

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
import com.diluxue.diplus.boot.module.business.process.part.domain.dto.ProcessPartAddDTO;
import com.diluxue.diplus.boot.module.business.process.part.domain.dto.ProcessPartBatchDTO;
import com.diluxue.diplus.boot.module.business.process.part.domain.dto.ProcessPartImportDTO;
import com.diluxue.diplus.boot.module.business.process.part.domain.dto.ProcessPartMoveDTO;
import com.diluxue.diplus.boot.module.business.process.part.domain.dto.ProcessPartOrderMoveDTO;
import com.diluxue.diplus.boot.module.business.process.part.domain.dto.ProcessPartUpdateDTO;
import com.diluxue.diplus.boot.module.business.process.part.domain.dto.query.ProcessPartQueryDTO;
import com.diluxue.diplus.boot.module.business.process.part.domain.vo.ProcessPartExcelVO;
import com.diluxue.diplus.boot.module.business.process.part.domain.vo.ProcessPartLogVO;
import com.diluxue.diplus.boot.module.business.process.part.domain.vo.ProcessPartVO;
import com.diluxue.diplus.boot.module.business.process.part.service.ProcessPartImporter;
import com.diluxue.diplus.boot.module.business.process.part.service.ProcessPartService;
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
 * 部位档案管理端 RESTful 控制器。
 *
 * <p>固定基址 {@code /admin/process/part}，承载 4 种固定部位类型独立多级树管理、
 * 启停、调序、同类型防环移动、删前核验、11 列仅新增导入、树序全量导出与受控变更日志；
 * 右侧只读关联工序反查直接复用 {@code GET /admin/process/operation/page?partId={id}}。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "工序档案·部位档案")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/process/part")
public class ProcessPartController {

    /** 导出文件名前缀。 */
    private static final String EXPORT_FILE_PREFIX = "部位档案_";

    /** 导出工作表名称。 */
    private static final String EXPORT_SHEET_NAME = "部位档案";

    /** 导出文件扩展名。 */
    private static final String EXPORT_FILE_SUFFIX = ".xlsx";

    private final ProcessPartService processPartService;
    private final ProcessPartImporter processPartImporter;

    /**
     * 按部位类型查询无虚拟根多级树表。
     *
     * <p>执行流程：步骤一 -> 校验部位查询权与部位类型参数 -> 步骤二 -> 委托服务层返回多级树视图。</p>
     *
     * @param query 部位类型（必填）与筛选条件
     * @return 顶级部位树节点列表
     */
    @GetMapping("/tree")
    @SaCheckPermission(value = ProcessEnums.PERM_PART_QUERY, type = "admin")
    @Operation(summary = "查询部位档案树")
    public ResponseDTO<List<ProcessPartVO>> queryTree(@Valid @ModelAttribute ProcessPartQueryDTO query) {
        // 委托服务层按部位类型返回隔离的多级树视图
        return ResponseDTO.ok(processPartService.queryTree(query));
    }

    /**
     * 查询单条部位档案详情。
     *
     * <p>执行流程：步骤一 -> 校验部位查询权 -> 步骤二 -> 委托服务层读取详情并填充默认工序跨资源码名。</p>
     *
     * @param id 部位主键 ID
     * @return 部位详情视图
     */
    @GetMapping("/{id}")
    @SaCheckPermission(value = ProcessEnums.PERM_PART_QUERY, type = "admin")
    @Operation(summary = "查询部位档案详情")
    public ResponseDTO<ProcessPartVO> queryDetail(@PathVariable Long id) {
        // 委托服务层返回受控详情视图
        return ResponseDTO.ok(processPartService.queryDetail(id));
    }

    /**
     * 新建部位档案。
     *
     * <p>执行流程：步骤一 -> 校验防重、新建权与入参 -> 步骤二 -> 委托服务层建档并返回雪花主键 ID。</p>
     *
     * @param input 部位新增请求参数
     * @return 新建部位主键 ID
     */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = ProcessEnums.PERM_PART_CREATE, type = "admin")
    @Operation(summary = "新建部位档案")
    public ResponseDTO<Long> create(@Valid @RequestBody ProcessPartAddDTO input) {
        // 委托服务层发 PT 码、按类型查重且不反写工序关联表
        return ResponseDTO.ok(processPartService.create(input));
    }

    /**
     * 编辑部位档案。
     *
     * <p>执行流程：步骤一 -> 校验防重、编辑权与定位版本 -> 步骤二 -> 委托服务层合并差异并更新。</p>
     *
     * @param input 部位编辑请求参数
     * @return 空成功响应
     */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = ProcessEnums.PERM_PART_UPDATE, type = "admin")
    @Operation(summary = "编辑部位档案")
    public ResponseDTO<Void> update(@Valid @RequestBody ProcessPartUpdateDTO input) {
        // 编辑禁改 partType，默认工序不反向写 process_operation_part
        processPartService.update(input);
        return ResponseDTO.ok();
    }

    /**
     * 批量启用部位档案。
     *
     * <p>执行流程：步骤一 -> 校验防重与启用权 -> 步骤二 -> 委托服务层核验 status 改权并条件更新。</p>
     *
     * @param input 批量定位参数
     * @return 空成功响应
     */
    @PutMapping("/enable")
    @RepeatSubmit
    @SaCheckPermission(value = ProcessEnums.PERM_PART_ENABLE, type = "admin")
    @Operation(summary = "批量启用部位档案")
    public ResponseDTO<Void> batchEnable(@Valid @RequestBody ProcessPartBatchDTO input) {
        // 停用 -> 启用，批内任一前置状态不符整批拒绝
        processPartService.changeStatus(input, ProcessEnums.EnableStatus.ENABLED.getValue());
        return ResponseDTO.ok();
    }

    /**
     * 批量停用部位档案。
     *
     * <p>执行流程：步骤一 -> 校验防重与停用权 -> 步骤二 -> 委托服务层核验 status 改权并条件更新。</p>
     *
     * @param input 批量定位参数
     * @return 空成功响应
     */
    @PutMapping("/disable")
    @RepeatSubmit
    @SaCheckPermission(value = ProcessEnums.PERM_PART_DISABLE, type = "admin")
    @Operation(summary = "批量停用部位档案")
    public ResponseDTO<Void> batchDisable(@Valid @RequestBody ProcessPartBatchDTO input) {
        // 启用 -> 停用，批内任一前置状态不符整批拒绝
        processPartService.changeStatus(input, ProcessEnums.EnableStatus.DISABLED.getValue());
        return ResponseDTO.ok();
    }

    /**
     * 同类型同级上移或下移调整部位排序号。
     *
     * <p>执行流程：步骤一 -> 校验防重、排序权与入参 -> 步骤二 -> 委托服务层校验 sortOrder 改权并原子重排。</p>
     *
     * @param input 调序请求参数
     * @return 空成功响应
     */
    @PutMapping("/move-order")
    @RepeatSubmit
    @SaCheckPermission(value = ProcessEnums.PERM_PART_SORT, type = "admin")
    @Operation(summary = "调整部位排序")
    public ResponseDTO<Void> updateOrder(@Valid @RequestBody ProcessPartOrderMoveDTO input) {
        // 限定同一部位类型与同一上级下相邻调序
        processPartService.moveOrder(input);
        return ResponseDTO.ok();
    }

    /**
     * 同类型内跨级移动部位子树。
     *
     * <p>执行流程：步骤一 -> 校验防重、移动权与入参 -> 步骤二 -> 委托服务层锁树核验同类型防环后移动。</p>
     *
     * @param input 移动请求参数
     * @return 空成功响应
     */
    @PutMapping("/move")
    @RepeatSubmit
    @SaCheckPermission(value = ProcessEnums.PERM_PART_MOVE, type = "admin")
    @Operation(summary = "移动部位")
    public ResponseDTO<Void> updateParent(@Valid @RequestBody ProcessPartMoveDTO input) {
        // 禁止跨部位类型移动与成环移动
        processPartService.move(input);
        return ResponseDTO.ok();
    }

    /**
     * 批量逻辑删除部位档案。
     *
     * <p>执行流程：步骤一 -> 校验防重与删除权 -> 步骤二 -> 委托服务层锁检无批外子部位及无工序关联后删除。</p>
     *
     * @param input 批量删除定位参数
     * @return 空成功响应
     */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = ProcessEnums.PERM_PART_DELETE, type = "admin")
    @Operation(summary = "批量删除部位档案")
    public ResponseDTO<Void> delete(@Valid @RequestBody ProcessPartBatchDTO input) {
        // 锁内核验无批外子部位与无 process_operation_part 有效关联
        processPartService.delete(input);
        return ResponseDTO.ok();
    }

    /**
     * 下载部位档案 11 列 Excel 导入模板。
     *
     * <p>执行流程：步骤一 -> 校验导入权 -> 步骤二 -> 委托导入器写出固定 11 列仅新增模板。</p>
     *
     * @param response HTTP 下载响应
     * @throws IOException 响应流写出失败时抛出
     */
    @GetMapping("/import-template")
    @SaCheckPermission(value = ProcessEnums.PERM_PART_IMPORT, type = "admin")
    @Operation(summary = "下载部位档案导入模板")
    public void downloadTemplate(HttpServletResponse response) throws IOException {
        // 复用 AbstractExcelImporter 生成固定 11 列文本模板
        processPartImporter.downloadTemplate(response);
    }

    /**
     * 上传 Excel 文件执行部位档案 11 列整批仅新增导入。
     *
     * <p>执行流程：步骤一 -> 校验防重与导入权 -> 步骤二 -> 委托导入器解析校验并在零错误后单事务保存。</p>
     *
     * @param file 上传的 Excel 文件
     * @return 整批校验与导入结果视图
     */
    @PostMapping("/imports/excel")
    @RepeatSubmit
    @SaCheckPermission(value = ProcessEnums.PERM_PART_IMPORT, type = "admin")
    @Operation(summary = "上传 Excel 导入部位档案")
    public ResponseDTO<ExcelImportResultVO<ProcessPartImportDTO>> importExcel(@RequestParam("file") MultipartFile file) {
        // 支持批内先父后子任意行序，任一错误整批不落库
        return ResponseDTO.ok(processPartImporter.importExcel(file));
    }

    /**
     * 修正错误行后全量重传执行部位档案 11 列导入。
     *
     * <p>执行流程：步骤一 -> 校验防重与导入权 -> 步骤二 -> 委托导入器全量重验并在零错误后单事务保存。</p>
     *
     * @param request 全量重传请求体
     * @return 整批校验与导入结果视图
     */
    @PostMapping("/imports")
    @RepeatSubmit
    @SaCheckPermission(value = ProcessEnums.PERM_PART_IMPORT, type = "admin")
    @Operation(summary = "修正重传导入部位档案")
    public ResponseDTO<ExcelImportResultVO<ProcessPartImportDTO>> importRows(
            @RequestBody ExcelImportRequestDTO<ProcessPartImportDTO> request) {
        // 不加控制器级联 @Valid，由公共导入框架程序化汇总全部行错误
        return ResponseDTO.ok(processPartImporter.importRows(request));
    }

    /**
     * 按部位类型与筛选条件按树形展示序展平全量导出（上限 10,000 行）。
     *
     * <p>执行流程：步骤一 -> 校验导出权与参数 -> 步骤二 -> 委托服务层按树序展平取数 ->
     * 步骤三 -> 调用 ExcelUtil 按字段查看权裁剪列写出工作簿。</p>
     *
     * @param query    部位类型与筛选条件
     * @param response HTTP 下载响应
     * @throws IOException 响应流写出失败时抛出
     */
    @GetMapping("/exports")
    @SaCheckPermission(value = ProcessEnums.PERM_PART_EXPORT, type = "admin")
    @Operation(summary = "导出部位档案")
    public void exportExcel(@Valid @ModelAttribute ProcessPartQueryDTO query,
                            HttpServletResponse response) throws IOException {
        // 服务层核验非空与上限并按树形展示序展平
        List<ProcessPartExcelVO> rows = processPartService.queryExport(query);
        String fileName = EXPORT_FILE_PREFIX
                + DateUtil.format(DateUtil.today(), DateFormatterEnum.YMD)
                + EXPORT_FILE_SUFFIX;
        ExcelUtil.exportExcelWithAutoWidth(response, fileName, EXPORT_SHEET_NAME, ProcessPartExcelVO.class, rows);
    }

    /**
     * 查询部位下拉选项列表。
     *
     * <p>执行流程：步骤一 -> 校验查询权 -> 步骤二 -> 委托服务层按字段查看权组装防泄露选项列表。</p>
     *
     * @param partType    可选部位类型过滤
     * @param onlyEnabled 是否仅返回启用态部位
     * @param excludeId   可选排除部位 ID
     * @return 下拉选项列表
     */
    @GetMapping("/options")
    @SaCheckPermission(value = ProcessEnums.PERM_PART_QUERY, type = "admin")
    @Operation(summary = "查询部位下拉选项")
    public ResponseDTO<List<SelectOptionVO>> queryOptions(@RequestParam(required = false) Integer partType,
                                                          @RequestParam(required = false) Boolean onlyEnabled,
                                                          @RequestParam(required = false) Long excludeId) {
        // 供工序档案多选关联部位复用
        return ResponseDTO.ok(processPartService.queryOptions(partType, onlyEnabled, excludeId));
    }

    /**
     * 分页查询指定部位档案的受控变更摘要日志。
     *
     * <p>执行流程：步骤一 -> 校验日志查询权 -> 步骤二 -> 委托服务层绑定业务类型 404 查询安全摘要日志。</p>
     *
     * @param id    部位主键 ID
     * @param query 日志分页筛选参数
     * @return 受控变更摘要日志分页结果
     */
    @GetMapping("/{id}/logs")
    @SaCheckPermission(value = ProcessEnums.PERM_PART_LOG_QUERY, type = "admin")
    @Operation(summary = "查询部位档案变更记录")
    public ResponseDTO<PageResult<ProcessPartLogVO>> queryLogs(@PathVariable Long id,
                                                               @Valid @ModelAttribute DataChangeLogQueryDTO query) {
        // 强制绑定业务类型 404 与路径主键返回安全变更摘要
        return ResponseDTO.ok(processPartService.queryLogs(id, query));
    }
}
