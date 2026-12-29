package com.diluxue.diplus.boot.module.business.partner.supplier.controller.admin;

import com.diluxue.diplus.boot.module.system.design.PartnerRows;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import java.util.Map;
import com.diluxue.diplus.base.common.exception.BusinessException;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.vo.ExcelImportResultVO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.vo.PartnerConfigurationVO;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.vo.PartnerLogVO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierActionDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierAddDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierExternalAddDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierExternalUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierAttachmentAddDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierAttachmentUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierExportDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierImportDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierPayTypeAddDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierPayTypeUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerTranslationImportDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.query.PartnerSupplierQueryDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo.PartnerSupplierAttachmentVO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo.PartnerSupplierExcelVO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo.PartnerSupplierPayTypeVO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo.PartnerSupplierVO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo.PartnerTranslationExcelVO;
import com.diluxue.diplus.boot.module.business.partner.supplier.service.PartnerSupplierImporter;
import com.diluxue.diplus.boot.module.business.partner.supplier.service.PartnerSupplierService;
import com.diluxue.diplus.boot.module.business.partner.supplier.service.PartnerTranslationImporter;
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
 * 往来单位供应商档案管理端控制器。
 *
 * <p>固定承担供应商档案身份全部 HTTP 接口（不含收款账户，后者由 {@code PartnerAccountController} 承载），
 * 仅负责参数绑定、操作权限与防重复提交声明及响应包装。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "往来单位·供应商档案")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/partner/supplier")
public class PartnerSupplierController {

    /** 普通导出默认下载文件名（基础名兼作页签名）。 */
    private static final String EXPORT_FILE_NAME = "供应商档案.xlsx";

    /** 多语言跨页导出默认下载文件名与工作表名。 */
    private static final String TRANSLATION_EXPORT_FILE_NAME = "供应商多语言.xlsx";

    /** 多语言跨页导出工作表名。 */
    private static final String TRANSLATION_EXPORT_SHEET_NAME = "供应商多语言";

    private final PartnerSupplierService partnerSupplierService;
    private final PartnerSupplierImporter partnerSupplierImporter;
    private final PartnerTranslationImporter partnerTranslationImporter;

    /**
     * 读取供应商档案页面生效配置与已确认导入模板契约。
     *
     * <p>执行流程：步骤一 -> 校验供应商查询权 -> 步骤二 -> 调用服务读取配置并包装响应。</p>
     *
     * @return 页面生效配置视图
     */
    @GetMapping("/configuration")
    @SaCheckPermission(value = "partner:supplier:query", type = "admin")
    @Operation(summary = "查询供应商档案生效配置")
    public ResponseDTO<PartnerConfigurationVO> queryConfiguration() {
        // 固定按供应商档案身份读取生效配置与模板列序
        return ResponseDTO.ok(partnerSupplierService.queryConfiguration());
    }

    /**
     * 分页查询供应商档案列表。
     *
     * <p>执行流程：步骤一 -> 校验供应商查询权与分页筛选参数 -> 步骤二 -> 委托服务查询并返回分页结果。</p>
     *
     * @param query 分页与筛选参数
     * @return 供应商分页视图结果
     */
    @GetMapping("/page")
    @SaCheckPermission(value = "partner:supplier:query", type = "admin")
    @Operation(summary = "分页查询供应商档案")
    public ResponseDTO<PageResult<PartnerSupplierVO>> queryPage(@Valid @ModelAttribute PartnerSupplierQueryDTO query) {
        // 服务层执行分类子树展开、表头白名单校验与受控组装
        return ResponseDTO.ok(partnerSupplierService.queryPage(query));
    }

    /**
     * 查询单个供应商档案详情。
     *
     * <p>执行流程：步骤一 -> 校验详情查看权 -> 步骤二 -> 委托服务按主键读取受控详情并包装响应。</p>
     *
     * @param id 供应商档案主键 ID
     * @return 供应商详情视图
     */
    @GetMapping("/{id}")
    @SaCheckPermission(value = "partner:supplier:detail", type = "admin")
    @Operation(summary = "查询供应商档案详情")
    public ResponseDTO<PartnerSupplierVO> queryDetail(@PathVariable Long id) {
        // 按固定供应商身份读取并裁剪受控字段详情
        return ResponseDTO.ok(partnerSupplierService.queryDetail(id));
    }

    /**
     * 新建供应商档案。
     *
     * <p>执行流程：步骤一 -> 校验防重、新建权与受控入参 -> 步骤二 -> 委托服务建档并返回新主键 ID。</p>
     *
     * @param input 新增供应商请求体
     * @return 新建供应商档案主键 ID
     */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = "partner:supplier:create", type = "admin")
    @Operation(summary = "新建供应商档案")
    public ResponseDTO<Long> create(@Valid @RequestBody PartnerSupplierAddDTO input) {
        // 委托服务在同一事务写入主档、供应商扩展及分类关系
        return ResponseDTO.ok(partnerSupplierService.create(input));
    }

    /** 校验专用开放接口授权和来源标识 -> 写入主扩展和可选首批供货组合。 */
    @PostMapping("/external")
    @RepeatSubmit
    @SaCheckPermission(value = "partner:supplier:create", type = "admin")
    @Operation(summary = "外部系统同步新供应商")
    public ResponseDTO<Long> createExternal(@Valid @RequestBody PartnerSupplierExternalAddDTO input) {
        return ResponseDTO.ok(partnerSupplierService.createExternal(input));
    }

    /** 校验来源和版本 -> 更新外部拥有字段，保留本地组合、历史评分和审核。 */
    @PutMapping("/external")
    @RepeatSubmit
    @SaCheckPermission(value = "partner:supplier:update", type = "admin")
    @Operation(summary = "外部系统更新供应商及接入状态")
    public ResponseDTO<Void> updateExternal(@Valid @RequestBody PartnerSupplierExternalUpdateDTO input) {
        partnerSupplierService.updateExternal(input);
        return ResponseDTO.ok();
    }

    /**
     * 编辑供应商档案。
     *
     * <p>执行流程：步骤一 -> 校验防重、编辑权与定位参数 -> 步骤二 -> 委托服务合并差异更新后返回空成功响应。</p>
     *
     * @param input 编辑供应商请求体
     * @return 空成功响应
     */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = "partner:supplier:update", type = "admin")
    @Operation(summary = "编辑供应商档案")
    public ResponseDTO<Void> update(@Valid @RequestBody PartnerSupplierUpdateDTO input) {
        // 实际改名、改简称或改译名由服务层另验 partner:supplier:rename
        partnerSupplierService.update(input);
        return ResponseDTO.ok();
    }

    /**
     * 批量启停供应商档案。
     *
     * <p>执行流程：步骤一 -> 校验防重与启停任一入口权 -> 步骤二 -> 服务层按目标状态复核精确启停权与条件更新。</p>
     *
     * @param input 启停请求体
     * @return 空成功响应
     */
    @PutMapping("/status")
    @RepeatSubmit
    @SaCheckPermission(value = {"partner:supplier:enable", "partner:supplier:disable"}, mode = SaMode.OR, type = "admin")
    @Operation(summary = "启停供应商档案")
    public ResponseDTO<Void> updateStatus(@Valid @RequestBody PartnerSupplierActionDTO input) {
        // 服务层按目标 status 精确校验启用/停用权与 status 字段修改权
        partnerSupplierService.changeStatus(input);
        return ResponseDTO.ok();
    }

    /**
     * 批量快捷修改供应商备用字段 1。
     *
     * <p>执行流程：步骤一 -> 校验防重与修改备用字段权 -> 步骤二 -> 委托服务校验来源、审核锁及字段权并更新。</p>
     *
     * @param input 快捷修改备用字段 1 请求体
     * @return 空成功响应
     */
    @PutMapping("/extension")
    @RepeatSubmit
    @SaCheckPermission(value = "partner:supplier:extension", type = "admin")
    @Operation(summary = "修改供应商备用字段1")
    public ResponseDTO<Void> updateExtension(@Valid @RequestBody PartnerSupplierActionDTO input) {
        // 仅允许修改 extendStr1 并严格受来源与审核锁约束
        partnerSupplierService.changeExtension(input);
        return ResponseDTO.ok();
    }

    /**
     * 交换当前列表页相邻两行供应商排序号（上移或下移）。
     *
     * <p>执行流程：步骤一 -> 校验防重与上下移任一入口权 -> 步骤二 -> 委托服务重查本页核验相邻性并交换 sortOrder。</p>
     *
     * @param input 本页调序请求体
     * @return 空成功响应
     */
    @PutMapping("/order")
    @RepeatSubmit
    @SaCheckPermission(value = {"partner:supplier:up", "partner:supplier:down"}, mode = SaMode.OR, type = "admin")
    @Operation(summary = "调整供应商本页排序")
    public ResponseDTO<Void> updateOrder(@Valid @RequestBody PartnerSupplierActionDTO input) {
        // 服务层按方向精准复核 up/down 权限、筛选限制与相邻两行双版本
        partnerSupplierService.changeOrder(input);
        return ResponseDTO.ok();
    }

    /**
     * 批量办理供应商普通审核或撤销普通审核。
     *
     * <p>执行流程：步骤一 -> 校验防重与审/撤审任一入口权 -> 步骤二 -> 委托服务按 approved 精确校验与条件流转。</p>
     *
     * @param input 普通审核请求体
     * @return 空成功响应
     */
    @PutMapping("/approval")
    @RepeatSubmit
    @SaCheckPermission(value = {"partner:supplier:approve", "partner:supplier:revoke"}, mode = SaMode.OR, type = "admin")
    @Operation(summary = "审核或撤审供应商档案")
    public ResponseDTO<Void> updateApproval(@Valid @RequestBody PartnerSupplierActionDTO input) {
        // 审核流转由服务层条件更新 00 <-> 10 并写入或清空审核人与时间
        partnerSupplierService.changeApproval(input);
        return ResponseDTO.ok();
    }

    /**
     * 批量办理供应商财务审核或撤销财务审核。
     *
     * <p>执行流程：步骤一 -> 校验防重与财审/撤财审任一入口权 -> 步骤二 -> 委托服务按 approved 精确校验与条件流转。</p>
     *
     * @param input 财务审核请求体
     * @return 空成功响应
     */
    @PutMapping("/finance-approval")
    @RepeatSubmit
    @SaCheckPermission(value = {"partner:supplier:financeApprove", "partner:supplier:financeRevoke"}, mode = SaMode.OR, type = "admin")
    @Operation(summary = "财务审核或撤销财务审核供应商档案")
    public ResponseDTO<Void> updateFinanceApproval(@Valid @RequestBody PartnerSupplierActionDTO input) {
        // 财审流转由服务层条件更新 10 <-> 11 并写入或清空财审人与时间
        partnerSupplierService.changeFinanceApproval(input);
        return ResponseDTO.ok();
    }

    /**
     * 批量办理供应商附件列表独立审核或撤销附件审核。
     *
     * <p>执行流程：步骤一 -> 校验防重与附件审核/撤审任一入口权 -> 步骤二 -> 委托服务核对附件存在并条件流转。</p>
     *
     * @param input 附件审核请求体
     * @return 空成功响应
     */
    @PutMapping("/attachment-approval")
    @RepeatSubmit
    @SaCheckPermission(value = {"partner:supplier:attachmentApprove", "partner:supplier:attachmentRevoke"}, mode = SaMode.OR, type = "admin")
    @Operation(summary = "审核或撤审供应商附件列表")
    public ResponseDTO<Void> updateAttachmentApproval(@Valid @RequestBody PartnerSupplierActionDTO input) {
        // 附件审核独立于主档普通审核，审核前须至少存在 1 条已保存有效附件
        partnerSupplierService.changeAttachmentApproval(input);
        return ResponseDTO.ok();
    }

    /**
     * 查询指定供应商全部有效付款方式明细。
     *
     * <p>执行流程：步骤一 -> 校验付款方式查询权 -> 步骤二 -> 委托服务读取并返回列表。</p>
     *
     * @param id 供应商档案主键 ID
     * @return 付款方式明细列表
     */
    @GetMapping("/{id}/pay-types")
    @SaCheckPermission(value = "partner:supplier:payTypeQuery", type = "admin")
    @Operation(summary = "查询供应商付款方式明细")
    public ResponseDTO<List<PartnerSupplierPayTypeVO>> queryPayTypes(@PathVariable Long id) {
        // 按所属供应商主键读取有效付款方式明细
        return ResponseDTO.ok(partnerSupplierService.queryPayTypes(id));
    }

    /**
     * 批量新增供应商付款方式明细。
     *
     * <p>执行流程：步骤一 -> 校验防重、付款方式维护权与入参 -> 步骤二 -> 委托服务新增并按默认项回写主档。</p>
     *
     * @param input 付款方式明细新增请求体
     * @return 空成功响应
     */
    @PostMapping("/pay-types")
    @RepeatSubmit
    @SaCheckPermission(value = "partner:supplier:payTypeUpdate", type = "admin")
    @Operation(summary = "新增供应商付款方式明细")
    public ResponseDTO<Void> createPayTypes(@Valid @RequestBody PartnerSupplierPayTypeAddDTO input) {
        // 锁定未审父档后校验字典、默认项唯一性并同事务回写主档
        partnerSupplierService.createPayTypes(input);
        return ResponseDTO.ok();
    }

    /**
     * 批量保存（更新或混合新增）供应商付款方式明细。
     *
     * <p>执行流程：步骤一 -> 校验防重、付款方式维护权与入参 -> 步骤二 -> 委托服务保存并按默认项回写主档。</p>
     *
     * @param input 付款方式明细保存请求体
     * @return 空成功响应
     */
    @PutMapping("/pay-types")
    @RepeatSubmit
    @SaCheckPermission(value = "partner:supplier:payTypeUpdate", type = "admin")
    @Operation(summary = "保存供应商付款方式明细")
    public ResponseDTO<Void> updatePayTypes(@Valid @RequestBody PartnerSupplierPayTypeUpdateDTO input) {
        // 逐行按 setter 核权并校验最终集合最多一个默认项
        partnerSupplierService.updatePayTypes(input);
        return ResponseDTO.ok();
    }

    /**
     * 批量逻辑删除供应商付款方式明细。
     *
     * <p>执行流程：步骤一 -> 校验防重、付款方式维护权与定位入参 -> 步骤二 -> 委托服务按行版本条件删除。</p>
     *
     * @param input 付款方式明细删除请求体
     * @return 空成功响应
     */
    @DeleteMapping("/pay-types")
    @RepeatSubmit
    @SaCheckPermission(value = "partner:supplier:payTypeUpdate", type = "admin")
    @Operation(summary = "删除供应商付款方式明细")
    public ResponseDTO<Void> deletePayTypes(@Valid @RequestBody PartnerSupplierPayTypeUpdateDTO input) {
        // 校验未审父档与行版本后整批逻辑删除
        partnerSupplierService.deletePayTypes(input);
        return ResponseDTO.ok();
    }

    /**
     * 查询指定供应商附件列表（同时校验附件查询权与附件列表页签权）。
     *
     * <p>执行流程：步骤一 -> 同时校验 attachmentQuery 与 attachmentList -> 步骤二 -> 委托服务读取供应商附件列表。</p>
     *
     * @param id 供应商档案主键 ID
     * @return 供应商附件明细列表
     */
    @GetMapping("/{id}/attachments")
    @SaCheckPermission(value = {"partner:supplier:attachmentQuery", "partner:supplier:attachmentList"}, mode = SaMode.AND, type = "admin")
    @Operation(summary = "查询供应商附件列表")
    public ResponseDTO<List<PartnerSupplierAttachmentVO>> queryAttachments(@PathVariable Long id) {
        // 仅返回 supplier_id 归属且 file_type = 2 的有效附件行
        return ResponseDTO.ok(partnerSupplierService.queryAttachments(id));
    }

    /**
     * 批量新增供应商附件列表行。
     *
     * <p>执行流程：步骤一 -> 校验防重、附件维护权与入参 -> 步骤二 -> 委托服务锁父档校验附件未审并绑定文件。</p>
     *
     * @param input 供应商附件新增请求体
     * @return 空成功响应
     */
    @PostMapping("/attachments")
    @RepeatSubmit
    @SaCheckPermission(value = "partner:supplier:attachmentUpdate", type = "admin")
    @Operation(summary = "新增供应商附件")
    public ResponseDTO<Void> createAttachments(@Valid @RequestBody PartnerSupplierAttachmentAddDTO input) {
        // 支持单行建行与批传建行，均核验 filesState == 0 与文件绑定安全
        partnerSupplierService.createAttachments(input);
        return ResponseDTO.ok();
    }

    /**
     * 批量保存（更新或混合新增）供应商附件列表行。
     *
     * <p>执行流程：步骤一 -> 校验防重、附件维护权与入参 -> 步骤二 -> 委托服务锁父档与附件行后差异更新。</p>
     *
     * @param input 供应商附件保存请求体
     * @return 空成功响应
     */
    @PutMapping("/attachments")
    @RepeatSubmit
    @SaCheckPermission(value = "partner:supplier:attachmentUpdate", type = "admin")
    @Operation(summary = "保存供应商附件")
    public ResponseDTO<Void> updateAttachments(@Valid @RequestBody PartnerSupplierAttachmentUpdateDTO input) {
        // 严格限定归属与 file_type = 2，核验附件锁与行版本
        partnerSupplierService.updateAttachments(input);
        return ResponseDTO.ok();
    }

    /**
     * 批量逻辑删除供应商附件列表行。
     *
     * <p>执行流程：步骤一 -> 校验防重、附件维护权与定位入参 -> 步骤二 -> 委托服务锁父档与目标行条件逻辑删除。</p>
     *
     * @param input 供应商附件删除请求体
     * @return 空成功响应
     */
    @DeleteMapping("/attachments")
    @RepeatSubmit
    @SaCheckPermission(value = "partner:supplier:attachmentUpdate", type = "admin")
    @Operation(summary = "删除供应商附件")
    public ResponseDTO<Void> deleteAttachments(@Valid @RequestBody PartnerSupplierAttachmentUpdateDTO input) {
        // 核验 filesState == 0 与行版本后整批逻辑删除
        partnerSupplierService.deleteAttachments(input);
        return ResponseDTO.ok();
    }

    /**
     * 分页查询指定供应商受控操作摘要日志。
     *
     * <p>执行流程：步骤一 -> 校验日志查询权 -> 步骤二 -> 委托服务按固定供应商身份读取摘要日志。</p>
     *
     * @param id    供应商档案主键 ID
     * @param query 分页与筛选参数
     * @return 受控操作日志分页结果
     */
    @GetMapping("/{id}/logs")
    @SaCheckPermission(value = "partner:supplier:logQuery", type = "admin")
    @Operation(summary = "查询供应商操作日志")
    public ResponseDTO<PageResult<PartnerLogVO>> queryLogs(@PathVariable Long id,
                                                           @Valid @ModelAttribute DataChangeLogQueryDTO query) {
        // 委托共用档案服务强制限定业务类型与目标档案主键
        return ResponseDTO.ok(partnerSupplierService.queryLogs(id, query));
    }

    /**
     * 下载供应商普通 31 列导入模板。
     *
     * <p>执行流程：步骤一 -> 校验导入权 -> 步骤二 -> 委托普通导入器输出模板工作簿。</p>
     *
     * @param response HTTP 下载响应
     * @throws IOException 写入响应流失败时抛出
     */
    @GetMapping("/import-template")
    @SaCheckPermission(value = "partner:supplier:import", type = "admin")
    @Operation(summary = "下载供应商导入模板")
    public void downloadTemplate(HttpServletResponse response) throws IOException {
        // 复用公共导入基类动态生成带下拉与说明的 31 列模板
        partnerSupplierImporter.downloadTemplate(response);
    }

    /**
     * 上传 Excel 执行供应商普通 31 列整批校验与导入。
     *
     * <p>执行流程：步骤一 -> 校验防重与导入权 -> 步骤二 -> 委托导入器解析校验并返回统一结果。</p>
     *
     * @param file 上传的 Excel 文件
     * @return 全量校验与导入结果
     */
    @PostMapping("/imports/excel")
    @RepeatSubmit
    @SaCheckPermission(value = "partner:supplier:import", type = "admin")
    @Operation(summary = "上传文件导入供应商档案")
    public ResponseDTO<ExcelImportResultVO<PartnerSupplierImportDTO>> importExcel(@RequestParam("file") MultipartFile file) {
        // 任一行校验失败均不落库并返回完整可修正结果
        return ResponseDTO.ok(partnerSupplierImporter.importExcel(file));
    }

    /**
     * 修正重传全量行执行供应商普通 31 列导入。
     *
     * <p>执行流程：步骤一 -> 校验防重与导入权 -> 步骤二 -> 委托导入器全量重验并在无错时保存。</p>
     *
     * @param request 全量原始行请求体
     * @return 全量校验与导入结果
     */
    @PostMapping("/imports")
    @RepeatSubmit
    @SaCheckPermission(value = "partner:supplier:import", type = "admin")
    @Operation(summary = "重传修正行导入供应商档案")
    public ResponseDTO<ExcelImportResultVO<PartnerSupplierImportDTO>> importRows(
            @RequestBody ExcelImportRequestDTO<PartnerSupplierImportDTO> request) {
        // 不加级联 @Valid，由公共基类程序化汇总全部行错误
        return ResponseDTO.ok(partnerSupplierImporter.importRows(request));
    }

    /**
     * 按当前已加载页行集与可见业务列顺序受控导出供应商 Excel。
     *
     * <p>执行流程：步骤一 -> 校验导出权与请求体参数 ->
     * 步骤二 -> 委托服务重查当前页并按行序转换为导出模型 ->
     * 步骤三 -> 交由 ExcelUtil 有序列重载执行会话复核、权限裁剪并写出工作簿。</p>
     *
     * @param input    当前页查询条件、有序行主键与有序可见列键
     * @param response HTTP 下载响应
     * @throws IOException 写入响应流失败时抛出
     */
    @PostMapping("/exports")
    @SaCheckPermission(value = "partner:supplier:export", type = "admin")
    @Operation(summary = "导出当前页供应商档案")
    public void exportExcel(@Valid @RequestBody PartnerSupplierExportDTO input, HttpServletResponse response) throws IOException {
        // 服务端重查本页并转换可读文字，拒绝客户端单元格内容与页外 ID
        List<PartnerSupplierExcelVO> rows = partnerSupplierService.queryExport(input);
        ExcelUtil.exportExcel(response, EXPORT_FILE_NAME, PartnerSupplierExcelVO.class, rows, input.getColumnKeys());
    }

    /**
     * 下载供应商多语言 6 列导入模板（仅启用多语言时放行）。
     *
     * <p>执行流程：步骤一 -> 校验多语言导入权 -> 步骤二 -> 委托多语言导入器检查配置并输出 6 列模板。</p>
     *
     * @param response HTTP 下载响应
     * @throws IOException 写入响应流失败时抛出
     */
    @GetMapping("/translations/import-template")
    @SaCheckPermission(value = "partner:supplier:translationImport", type = "admin")
    @Operation(summary = "下载供应商多语言导入模板")
    public void downloadTranslationTemplate(HttpServletResponse response) throws IOException {
        // 导入器内部 checkAccess 强制校验 useIntl 开启
        partnerTranslationImporter.downloadTemplate(response);
    }

    /**
     * 上传 Excel 执行供应商多语言 6 列导入。
     *
     * <p>执行流程：步骤一 -> 校验防重与多语言导入权 -> 步骤二 -> 委托多语言导入器解析校验并保存。</p>
     *
     * @param file 上传的 Excel 文件
     * @return 全量校验与导入结果
     */
    @PostMapping("/translations/imports/excel")
    @RepeatSubmit
    @SaCheckPermission(value = "partner:supplier:translationImport", type = "admin")
    @Operation(summary = "上传文件导入供应商多语言")
    public ResponseDTO<ExcelImportResultVO<PartnerTranslationImportDTO>> importTranslationsExcel(
            @RequestParam("file") MultipartFile file) {
        // 仅更新既有供应商非空白译名，空串与纯空白保留原值
        return ResponseDTO.ok(partnerTranslationImporter.importExcel(file));
    }

    /**
     * 修正重传全量行执行供应商多语言 6 列导入。
     *
     * <p>执行流程：步骤一 -> 校验防重与多语言导入权 -> 步骤二 -> 委托多语言导入器全量重验并保存。</p>
     *
     * @param request 全量原始行请求体
     * @return 全量校验与导入结果
     */
    @PostMapping("/translations/imports")
    @RepeatSubmit
    @SaCheckPermission(value = "partner:supplier:translationImport", type = "admin")
    @Operation(summary = "重传修正行导入供应商多语言")
    public ResponseDTO<ExcelImportResultVO<PartnerTranslationImportDTO>> importTranslationRows(
            @RequestBody ExcelImportRequestDTO<PartnerTranslationImportDTO> request) {
        // 不加级联 @Valid，由公共基类程序化汇总全部行错误
        return ResponseDTO.ok(partnerTranslationImporter.importRows(request));
    }

    /**
     * 按当前筛选条件跨页受控导出供应商多语言固定 6 列（至多 10,000 行）。
     *
     * <p>执行流程：步骤一 -> 校验多语言导出权与查询条件 ->
     * 步骤二 -> 委托服务核验多语言开关与 10,000 行边界并取数 ->
     * 步骤三 -> 交由 ExcelUtil 按固定 6 列权限裁剪并写出工作簿。</p>
     *
     * @param query    供应商筛选条件
     * @param response HTTP 下载响应
     * @throws IOException 写入响应流失败时抛出
     */
    @GetMapping("/translations/exports")
    @SaCheckPermission(value = "partner:supplier:translationExport", type = "admin")
    @Operation(summary = "导出供应商多语言")
    public void exportTranslations(@Valid @ModelAttribute PartnerSupplierQueryDTO query,
                                   HttpServletResponse response) throws IOException {
        // 服务端校验 useIntl 与 10,000 行上限后按固定 6 列裁权导出
        List<PartnerTranslationExcelVO> rows = partnerSupplierService.queryTranslations(query);
        ExcelUtil.exportExcelWithAutoWidth(
                response,
                TRANSLATION_EXPORT_FILE_NAME,
                TRANSLATION_EXPORT_SHEET_NAME,
                PartnerTranslationExcelVO.class,
                rows
        );
    }

    @jakarta.annotation.Resource
    private PageWorkbook rowWorkbook;

    /** 先查档案及实际分组，再导出当前身份可见的已保存明细列。 */
    @GetMapping("/{id}/row-fields/export")
    @Operation(summary = "导出供应商付款方式及附件动态列")
    @SaCheckPermission(value = {"partner:supplier:query", "partner:supplier:export"}, type = "admin")
    public void exportRowFields(@PathVariable Long id, @RequestParam String section,
                                HttpServletResponse response) throws IOException {
        var detail = rowSheet(id, section, false);
        rowWorkbook.exportRows(PageModule.partnerSupplier, section, detail, detail.getVersion(), response);
    }

    /** 仅生成草稿补丁，保存仍须经过明细原接口的父档及行版本校验。 */
    @PostMapping(value = "/{id}/row-fields/import", consumes = "multipart/form-data")
    @Operation(summary = "预览供应商付款方式及附件动态列导入")
    @SaCheckPermission(value = {"partner:supplier:query", "partner:supplier:import", "partner:supplier:update"}, type = "admin")
    public ResponseDTO<Map<String, Map<String, List<String>>>> previewRowFields(
            @PathVariable Long id, @RequestParam String section, @RequestParam("file") MultipartFile file) {
        var detail = rowSheet(id, section, true);
        return ResponseDTO.ok(detail.patches(rowWorkbook.previewRows(
                PageModule.partnerSupplier, section, detail, detail.getVersion(), file)));
    }

    private PartnerRows.Sheet rowSheet(Long id, String section, boolean writing) {
        var group = PartnerRows.authorize(PageModule.partnerSupplier, section, writing);
        var detail = partnerSupplierService.queryDetail(id);
        boolean files = group == PartnerRows.ATTACHMENTS;
        if (writing && (detail.getSourceTenantId() != null && !detail.getSourceTenantId().isBlank()
                || detail.getSourceId() != null && !detail.getSourceId().isBlank()
                || !Integer.valueOf(0).equals(files ? detail.getFilesState() : detail.getCheckState()))) {
            throw new BusinessException("外企业下发或已审核的明细不允许导入");
        }
        return new PartnerRows.Sheet(id, detail.getVersion(), detail.getExtensionVersion(),
                files ? partnerSupplierService.queryAttachments(id) : partnerSupplierService.queryPayTypes(id));
    }
}
