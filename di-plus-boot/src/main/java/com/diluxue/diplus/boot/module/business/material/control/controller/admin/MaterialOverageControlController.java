package com.diluxue.diplus.boot.module.business.material.control.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.DateFormatterEnum;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.vo.ExcelImportResultVO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.material.control.constant.MaterialOverageControlEnums;
import com.diluxue.diplus.boot.module.business.material.control.domain.dto.MaterialOverageControlActionDTO;
import com.diluxue.diplus.boot.module.business.material.control.domain.dto.MaterialOverageControlBatchSaveDTO;
import com.diluxue.diplus.boot.module.business.material.control.domain.dto.MaterialOverageControlImportDTO;
import com.diluxue.diplus.boot.module.business.material.control.domain.dto.query.MaterialOverageControlQueryDTO;
import com.diluxue.diplus.boot.module.business.material.control.domain.dto.query.MaterialOverageSupplierQueryDTO;
import com.diluxue.diplus.boot.module.business.material.control.domain.vo.MaterialOverageControlExcelVO;
import com.diluxue.diplus.boot.module.business.material.control.domain.vo.MaterialOverageControlLogVO;
import com.diluxue.diplus.boot.module.business.material.control.domain.vo.MaterialOverageControlSupplierVO;
import com.diluxue.diplus.boot.module.business.material.control.domain.vo.MaterialOverageControlVO;
import com.diluxue.diplus.boot.module.business.material.control.service.MaterialOverageControlImporter;
import com.diluxue.diplus.boot.module.business.material.control.service.MaterialOverageControlService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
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
 * 物料超数控制管理端 RESTful 控制器。
 *
 * <p>固定基址 {@code /admin/material/overage-control}，承接供应商列表、规则分页、批量保存（仅增改）、
 * 独立带版本逻辑删除、单条/批量审核与撤消审核、15 列同步 Excel 导入、跨页全量导出及变更记录查询。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "档案·物料超数控制")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/material/overage-control")
public class MaterialOverageControlController {

    /** 跨页全量导出文件名前缀。 */
    private static final String EXPORT_FILE_PREFIX = "物料超数控制_";

    /** 跨页全量导出文件扩展名。 */
    private static final String EXPORT_FILE_SUFFIX = ".xlsx";

    /** 供应商列表联合校验的供应商查询权限码。 */
    private static final String PERM_PARTNER_SUPPLIER_QUERY = "partner:supplier:query";

    private final MaterialOverageControlService materialOverageControlService;
    private final MaterialOverageControlImporter materialOverageControlImporter;

    /**
     * 分页查询「供应商」模式下的左侧供应商摘要列表。
     *
     * <p>执行流程：步骤一 -> 联合校验物料超数控制查询权与供应商查询权 -> 步骤二 -> 委托服务层分页返回供应商摘要。</p>
     *
     * @param query 供应商编码/名称分页查询参数
     * @return 供应商摘要分页结果
     */
    @GetMapping("/suppliers/page")
    @SaCheckPermission(
            value = {MaterialOverageControlEnums.PERM_QUERY, PERM_PARTNER_SUPPLIER_QUERY},
            mode = SaMode.AND,
            type = "admin"
    )
    @Operation(summary = "分页查询超数控制左侧供应商列表")
    public ResponseDTO<PageResult<MaterialOverageControlSupplierVO>> querySupplierPage(
            @Valid @ModelAttribute MaterialOverageSupplierQueryDTO query) {
        return ResponseDTO.ok(materialOverageControlService.querySupplierPage(query));
    }

    /**
     * 分页查询物料超数控制规则列表。
     *
     * <p>执行流程：步骤一 -> 校验查询权与查询参数 -> 步骤二 -> 委托服务层执行分页查询并裁剪受限面辅料。</p>
     *
     * @param query 维度筛选、审核状态与表头筛选排序参数
     * @return 物料超数控制分页视图结果
     */
    @GetMapping("/page")
    @SaCheckPermission(value = MaterialOverageControlEnums.PERM_QUERY, type = "admin")
    @Operation(summary = "分页查询物料超数控制规则")
    public ResponseDTO<PageResult<MaterialOverageControlVO>> queryPage(
            @Valid @ModelAttribute MaterialOverageControlQueryDTO query) {
        return ResponseDTO.ok(materialOverageControlService.queryPage(query));
    }

    /**
     * 批量保存物料超数控制规则（仅新增与修改，不含删除；服务层按新增/修改行分别精确校验 create/update 权限）。
     *
     * <p>执行流程：步骤一 -> 校验防重与新建或编辑权限之一 -> 步骤二 -> 委托服务层在 REPEATABLE_READ 事务内原子保存。</p>
     *
     * @param input 维度上下文及待新增/修改的规则行列表
     * @return 空成功响应
     */
    @PutMapping("/batch")
    @RepeatSubmit
    @SaCheckPermission(
            value = {MaterialOverageControlEnums.PERM_CREATE, MaterialOverageControlEnums.PERM_UPDATE},
            mode = SaMode.OR,
            type = "admin"
    )
    @Operation(summary = "批量保存物料超数控制规则")
    public ResponseDTO<Void> batchSave(@Valid @RequestBody MaterialOverageControlBatchSaveDTO input) {
        materialOverageControlService.saveBatch(input);
        return ResponseDTO.ok();
    }

    /**
     * 独立批量逻辑删除待审核规则（全部须待审核且版本匹配，任一不符整批拒绝）。
     *
     * <p>执行流程：步骤一 -> 校验防重、删除权与带版本定位列表 -> 步骤二 -> 委托服务层按 ID 升序锁行逻辑删除。</p>
     *
     * @param input 带版本号的目标规则定位列表
     * @return 空成功响应
     */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = MaterialOverageControlEnums.PERM_DELETE, type = "admin")
    @Operation(summary = "删除物料超数控制规则")
    public ResponseDTO<Void> delete(@Valid @RequestBody MaterialOverageControlActionDTO input) {
        materialOverageControlService.delete(input);
        return ResponseDTO.ok();
    }

    /**
     * 单条或批量审核物料超数控制规则。
     *
     * <p>执行流程：步骤一 -> 校验防重、审核权与带版本定位列表 -> 步骤二 -> 委托服务层执行带前置状态条件更新。</p>
     *
     * @param input 带版本号的目标规则定位列表
     * @return 空成功响应
     */
    @PutMapping("/audit")
    @RepeatSubmit
    @SaCheckPermission(value = MaterialOverageControlEnums.PERM_AUDIT, type = "admin")
    @Operation(summary = "审核物料超数控制规则")
    public ResponseDTO<Void> updateAudit(@Valid @RequestBody MaterialOverageControlActionDTO input) {
        materialOverageControlService.audit(input);
        return ResponseDTO.ok();
    }

    /**
     * 单条或批量撤消审核物料超数控制规则。
     *
     * <p>执行流程：步骤一 -> 校验防重、撤审权与带版本定位列表 -> 步骤二 -> 委托服务层执行带前置状态条件更新。</p>
     *
     * @param input 带版本号的目标规则定位列表
     * @return 空成功响应
     */
    @PutMapping("/unaudit")
    @RepeatSubmit
    @SaCheckPermission(value = MaterialOverageControlEnums.PERM_UNAUDIT, type = "admin")
    @Operation(summary = "撤消审核物料超数控制规则")
    public ResponseDTO<Void> updateUnaudit(@Valid @RequestBody MaterialOverageControlActionDTO input) {
        materialOverageControlService.unaudit(input);
        return ResponseDTO.ok();
    }

    /**
     * 下载 15 列物料超数控制标准 Excel 导入模板。
     *
     * <p>执行流程：步骤一 -> 校验导入权 -> 步骤二 -> 委托公共导入器写出标准模板文件。</p>
     *
     * @param response HTTP 下载响应
     * @throws IOException 响应写入失败时抛出
     */
    @GetMapping("/import-template")
    @SaCheckPermission(value = MaterialOverageControlEnums.PERM_IMPORT, type = "admin")
    @Operation(summary = "下载物料超数控制导入模板")
    public void downloadImportTemplate(HttpServletResponse response) throws IOException {
        materialOverageControlImporter.downloadTemplate(response);
    }

    /**
     * 上传 Excel 执行物料超数控制 15 列同步仅新增导入（1–1,000 行）。
     *
     * <p>执行流程：步骤一 -> 校验防重与导入权 -> 步骤二 -> 委托导入器解析、全批校验并在零错误时单事务落库。</p>
     *
     * @param file 上传的 Excel 文件
     * @return 导入校验与落库结果
     */
    @PostMapping("/imports/excel")
    @RepeatSubmit
    @SaCheckPermission(value = MaterialOverageControlEnums.PERM_IMPORT, type = "admin")
    @Operation(summary = "从 Excel 导入物料超数控制规则")
    public ResponseDTO<ExcelImportResultVO<MaterialOverageControlImportDTO>> importExcel(
            @RequestParam("file") MultipartFile file) {
        return ResponseDTO.ok(materialOverageControlImporter.importExcel(file));
    }

    /**
     * 修正错误行后全量重传 JSON 执行物料超数控制同步仅新增导入。
     *
     * <p>执行流程：步骤一 -> 校验防重与导入权 -> 步骤二 -> 委托导入器复验全批并在零错误时单事务落库。</p>
     *
     * @param request 全量导入行请求
     * @return 导入校验与落库结果
     */
    @PostMapping("/imports")
    @RepeatSubmit
    @SaCheckPermission(value = MaterialOverageControlEnums.PERM_IMPORT, type = "admin")
    @Operation(summary = "修正重传导入物料超数控制规则")
    public ResponseDTO<ExcelImportResultVO<MaterialOverageControlImportDTO>> importRows(
            @RequestBody ExcelImportRequestDTO<MaterialOverageControlImportDTO> request) {
        return ResponseDTO.ok(materialOverageControlImporter.importRows(request));
    }

    /**
     * 按当前筛选排序跨页全量导出物料超数控制规则（上限 10,000 行）。
     *
     * <p>执行流程：步骤一 -> 校验导出权与查询条件 -> 步骤二 -> 服务层查询并转换为受控导出视图 ->
     * 步骤三 -> 调用 ExcelUtil.exportExcel 裁剪授权列并写出工作簿。</p>
     *
     * @param query    筛选与表头排序参数
     * @param response HTTP 下载响应
     * @throws IOException 响应写入失败时抛出
     */
    @GetMapping("/exports")
    @SaCheckPermission(value = MaterialOverageControlEnums.PERM_EXPORT, type = "admin")
    @Operation(summary = "导出物料超数控制规则")
    public void exportExcel(@Validated(PageParam.Filter.class) @ModelAttribute MaterialOverageControlQueryDTO query,
                            HttpServletResponse response) throws IOException {
        // 委托服务层按非分页筛选条件查询受控物料超数控制导出行
        List<MaterialOverageControlExcelVO> rows = materialOverageControlService.queryExportData(query);
        // 拼接上海时区业务日期导出文件名
        String fileName = EXPORT_FILE_PREFIX
                + DateUtil.format(DateUtil.today(), DateFormatterEnum.YMD)
                + EXPORT_FILE_SUFFIX;
        // 交由 ExcelUtil 按字段查看权裁剪列并写出工作簿
        ExcelUtil.exportExcel(response, fileName, "物料超数控制", MaterialOverageControlExcelVO.class, rows);
    }

    /**
     * 分页查询指定物料超数控制规则的受控变更摘要日志。
     *
     * <p>执行流程：步骤一 -> 校验日志查询权 -> 步骤二 -> 委托服务层强制绑定业务类型 202 查询受控摘要。</p>
     *
     * @param id    规则主键 ID
     * @param query 日志分页与筛选参数
     * @return 受控变更摘要日志分页结果
     */
    @GetMapping("/{id}/logs")
    @SaCheckPermission(value = MaterialOverageControlEnums.PERM_LOG_QUERY, type = "admin")
    @Operation(summary = "查询物料超数控制变更记录")
    public ResponseDTO<PageResult<MaterialOverageControlLogVO>> queryLogs(
            @PathVariable Long id,
            @Valid @ModelAttribute DataChangeLogQueryDTO query) {
        return ResponseDTO.ok(materialOverageControlService.queryLogs(id, query));
    }
}
