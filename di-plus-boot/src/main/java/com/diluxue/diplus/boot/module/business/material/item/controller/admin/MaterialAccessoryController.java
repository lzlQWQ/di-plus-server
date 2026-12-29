package com.diluxue.diplus.boot.module.business.material.item.controller.admin;

import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import jakarta.annotation.Resource;
import com.diluxue.diplus.boot.module.business.material.item.domain.vo.MaterialItemExcelVO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialBatchDTO;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.query.ProductUsageQueryDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductUsagePageVO;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductUsageService;
import jakarta.validation.constraints.Positive;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductMaterialService;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemVO;
import java.util.List;
import com.diluxue.diplus.boot.module.business.material.item.service.MaterialItemImporter;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialItemImportDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.vo.ExcelImportResultVO;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialItemAddDTO;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialItemUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.query.MaterialItemQueryDTO;
import com.diluxue.diplus.boot.module.business.material.item.domain.vo.MaterialItemVO;
import com.diluxue.diplus.boot.module.business.material.item.service.MaterialItemService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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
import org.springframework.web.bind.annotation.RestController;

/**
 * 辅料档案管理接口。
 *
 * @author Codex
 * @since 2026/12/23
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "物料管理·辅料档案")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/material/accessory")
public class MaterialAccessoryController {

    private final MaterialItemService service;

    /** 查询规格条码，按入口固定辅料边界。 */
    @GetMapping("/{id}/barcodes")
    @SaCheckPermission(value = "material:accessory:query", type = "admin")
    @Operation(summary = "查询规格条码（辅料）")
    public ResponseDTO<List<MaterialBatchDTO.Barcode>> queryBarcodes(@PathVariable @Positive Long id) {
        // 业务层统一复核字段权限、记录归属和状态。
        return ResponseDTO.ok(service.queryBarcodes(id, MaterialArchive.ACCESSORY));
    }

    /** 生成规格条码，按入口固定辅料边界。 */
    @PostMapping("/barcodes")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    @SaCheckPermission(value = {"material:accessory:query", "material:accessory:barcode"}, type = "admin")
    @Operation(summary = "生成规格条码（辅料）")
    public ResponseDTO<Void> generateBarcodes(@Valid @RequestBody MaterialBatchDTO.Target input) {
        // 业务层统一复核字段权限、记录归属和状态。
        service.generateBarcodes(input);
        return ResponseDTO.ok();
    }

    /** 提交变更申请，按入口固定辅料边界。 */
    @PostMapping("/changes")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    @SaCheckPermission(value = {"material:accessory:query", "material:accessory:apply"}, type = "admin")
    @Operation(summary = "提交变更申请（辅料）")
    public ResponseDTO<Void> createChange(@Valid @RequestBody MaterialBatchDTO.Change input) {
        // 业务层统一复核字段权限、记录归属和状态。
        service.applyChange(input);
        return ResponseDTO.ok();
    }

    /** 审核变更申请，按入口固定辅料边界。 */
    @PutMapping("/changes/approval")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    @SaCheckPermission(value = {"material:accessory:query", "material:accessory:approve", "material:accessory:update"}, type = "admin")
    @Operation(summary = "审核变更申请（辅料）")
    public ResponseDTO<Void> executeApproveChange(@Valid @RequestBody MaterialBatchDTO.Target input) {
        // 业务层统一复核字段权限、记录归属和状态。
        service.approveChange(input);
        return ResponseDTO.ok();
    }

    /** 撤销变更申请，按入口固定辅料边界。 */
    @DeleteMapping("/changes/approval")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    @SaCheckPermission(value = {"material:accessory:query", "material:accessory:revoke", "material:accessory:update"}, type = "admin")
    @Operation(summary = "撤销变更申请（辅料）")
    public ResponseDTO<Void> executeRevokeChange(@Valid @RequestBody MaterialBatchDTO.Target input) {
        // 业务层统一复核字段权限、记录归属和状态。
        service.revokeChange(input);
        return ResponseDTO.ok();
    }

    /** 合并物料并重定向款号用料，按入口固定辅料边界。 */
    @PutMapping("/merger")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    @SaCheckPermission(value = {"material:accessory:query", "material:accessory:merge", "material:accessory:update", "material:accessory:disabled"}, type = "admin")
    @Operation(summary = "合并物料并重定向款号用料（辅料）")
    public ResponseDTO<Void> executeMerge(@Valid @RequestBody MaterialBatchDTO.Merge input) {
        // 业务层统一复核字段权限、记录归属和状态。
        service.mergeMaterial(input);
        return ResponseDTO.ok();
    }
    @Resource
    private PageDesignService pageDesign;
    @Resource
    private ProductUsageService usageService;

    /**
     * 检查辅料使用记录操作权，再查授权内的目标记录。
     *
     * @param id 辅料主键
     * @param query 目标业务和分页条件
     * @return 可见记录及列
     */
    @GetMapping("/{id}/usage")
    @SaCheckPermission(value = {"material:accessory:query", "material:accessory:usage"}, type = "admin")
    @Operation(summary = "分页查询辅料使用记录")
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ProductUsagePageVO> queryUsage(@PathVariable @Positive Long id,
            @Valid @ModelAttribute ProductUsageQueryDTO query) {
        return ResponseDTO.ok(usageService.queryMaterial(MaterialArchive.ACCESSORY, id, query));
    }

    @GetMapping("/extensions")
    @SaCheckPermission(value = {"material:accessory:query","material:accessory:add"}, mode = cn.dev33.satoken.annotation.SaMode.OR, type = "admin")
    @Operation(summary = "查询动态字段、选项和可用按钮")
    @OperateLog(recordResponseData = false)
    public ResponseDTO<PageDesignService.Schema> queryExtensions() {
        return ResponseDTO.ok(pageDesign.schema("materialAccessory"));
    }

    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.system.design.WebhookService hooks;

    /** 已发布按钮 -> 批量读取当前资源的已保存详情 -> 按授权映射并排队。 */
    @PostMapping("/webhook-events")
    @SaCheckPermission(value = {"material:accessory:query","material:accessory:webhook","system:webhook:send"}, type = "admin")
    @Operation(summary = "投递已发布按钮通知")
    @RepeatSubmit
    public ResponseDTO<String> sendEvents(@RequestBody com.diluxue.diplus.boot.module.system.design.WebhookService.Run input) {
        return ResponseDTO.ok(hooks.run("materialAccessory",input));
    }

    @PostMapping("/{id}/webhook")
    @SaCheckPermission(value = {"material:accessory:query","material:accessory:webhook"}, type = "admin")
    @Operation(summary = "发送档案独立通知")
    @RepeatSubmit
    public ResponseDTO<Void> sendNotification(@PathVariable Long id, @RequestParam int revision) {
        service.queryDetail(id);
        pageDesign.manual("materialAccessory",id,revision);
        return ResponseDTO.ok();
    }

    private final MaterialItemImporter importer;
    private final ProductMaterialService links;

    @PutMapping("/category")
    @RepeatSubmit
    @SaCheckPermission(value = {"material:accessory:move", "material:accessory:update", "material:accessory:query", "material:category:query"}, type = "admin")
    @Operation(summary = "批量移动辅料分类")
    public ResponseDTO<Void> updateCategory(@Valid @RequestBody MaterialBatchDTO.Move input) {
        service.move(input);
        pageDesign.notifySuccess("materialAccessory","updateCategory",input.getRows().stream().map(row -> row.getId()).toList());
        return ResponseDTO.ok();
    }

    @GetMapping("/{id}/references")
    @SaCheckPermission(value = "material:accessory:query", type = "admin")
    @Operation(summary = "查询待更新的款号辅料快照")
    public ResponseDTO<List<ProductItemVO>> queryReferences(@PathVariable Long id) {
        return ResponseDTO.ok(links.targets(id));
    }

    @PutMapping("/references")
    @RepeatSubmit
    @SaCheckPermission(value = "material:accessory:update", type = "admin")
    @Operation(summary = "同步选中的款号辅料快照")
    public ResponseDTO<Void> updateReferences(@Valid @RequestBody MaterialBatchDTO.Sync input) {
        links.sync(input);
        pageDesign.notifySuccess("materialAccessory","updateReferences",java.util.List.of(input.getMaterialId()));
        return ResponseDTO.ok();
    }

    @GetMapping("/page")
    @SaCheckPermission(value = "material:accessory:query", type = "admin")
    @Operation(summary = "分页查询辅料档案")
    public ResponseDTO<PageResult<MaterialItemVO>> queryPage(@Valid @ModelAttribute MaterialItemQueryDTO query) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.queryPage(query));
    }

    @GetMapping("/{id}")
    @SaCheckPermission(value = "material:accessory:query", type = "admin")
    @Operation(summary = "查询辅料档案详情")
    public ResponseDTO<MaterialItemVO> queryDetail(@PathVariable Long id) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = "material:accessory:add", type = "admin")
    @Operation(summary = "新增辅料档案")
    public ResponseDTO<String> create(@Valid @RequestBody MaterialItemAddDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        var result = service.create(input);
        pageDesign.notifySuccess("materialAccessory","create",java.util.List.of(Long.valueOf(result)));
        return ResponseDTO.ok(result);
    }

    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = "material:accessory:update", type = "admin")
    @Operation(summary = "编辑辅料档案")
    public ResponseDTO<Void> update(@Valid @RequestBody MaterialItemUpdateDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        service.update(input);
        // 事务成功后统一返回空成功结果。
        pageDesign.notifySuccess("materialAccessory","update",java.util.List.of(input.getId()));
        return ResponseDTO.ok();
    }

    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = "material:accessory:delete", type = "admin")
    @Operation(summary = "删除辅料档案")
    public ResponseDTO<Void> delete(@Valid @RequestBody MaterialItemUpdateDTO input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        service.delete(input);
        // 事务成功后统一返回空成功结果。
        pageDesign.notifySuccess("materialAccessory","delete",java.util.List.of(input.getId()));
        return ResponseDTO.ok();
    }

    @PutMapping("/disabled")
    @RepeatSubmit
    @SaCheckPermission(value = "material:accessory:disabled", type = "admin")
    @Operation(summary = "辅料档案启停")
    public ResponseDTO<Void> updateStatus(@Valid @RequestBody MaterialItemUpdateDTO.Status input) {
        // 服务层统一执行数据范围、关联和业务约束校验。
        service.updateStatus(input);
        // 事务成功后统一返回空成功结果。
        pageDesign.notifySuccess("materialAccessory","updateStatus",java.util.List.of(input.getId()),Boolean.TRUE.equals(input.getDisabledFlag())?"disable":"enable");
        return ResponseDTO.ok();
    }

    @Operation(summary = "下载辅料导入模板")
    @GetMapping("/import-template")
    @SaCheckPermission(value = "material:accessory:import", type = "admin")
    public void downloadTemplate(HttpServletResponse response) throws IOException {
        importer.downloadTemplate(response);
    }

    @Operation(summary = "导入辅料整档资料")
    @PostMapping("/imports/excel")
    @SaCheckPermission(value = "material:accessory:import", type = "admin")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ExcelImportResultVO<MaterialItemImportDTO>> importExcel(@RequestParam("file") MultipartFile file) {
        return ResponseDTO.ok(importer.importExcel(file));
    }

    @Operation(summary = "提交修正后的辅料整档资料")
    @PostMapping("/imports")
    @SaCheckPermission(value = "material:accessory:import", type = "admin")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ExcelImportResultVO<MaterialItemImportDTO>> importRows(@RequestBody ExcelImportRequestDTO<MaterialItemImportDTO> request) {
        return ResponseDTO.ok(importer.importRows(request));
    }
    @GetMapping("/exports")
    @SaCheckPermission(value = "material:accessory:export", type = "admin")
    @Operation(summary = "导出辅料整档资料")
    public void exportExcel(@Valid @ModelAttribute MaterialItemQueryDTO query, HttpServletResponse response) throws IOException {
        var rows = importer.exportRows(query);
        // 明细组或来源缺权时，连同表头一起去掉货位。
        ExcelUtil.exportExcel(response, "辅料档案.xlsx", MaterialItemExcelVO.class, rows, importer.exportColumns());
    }
    @GetMapping("/conversion-result")
    @SaCheckPermission(value = "material:accessory:query", type = "admin")
    @Operation(summary = "辅料多单位试算")
    public ResponseDTO<java.math.BigDecimal> queryConversionResult(@Valid @ModelAttribute MaterialBatchDTO.Trial input) {
        return ResponseDTO.ok(service.calculate(input));
    }

    @org.springframework.beans.factory.annotation.Autowired
    private com.diluxue.diplus.boot.module.system.design.PageWorkbook rowWorkbook;

    @GetMapping("/{id}/row-fields/export")
    @Operation(summary = "导出当前记录的明细动态列")
    @SaCheckPermission(value = {"material:accessory:query","material:accessory:export"},type = "admin")
    public void exportRowFields(@PathVariable Long id,@RequestParam String section,
                                jakarta.servlet.http.HttpServletResponse response) throws java.io.IOException {
        var detail=service.queryDetail(id);
        rowWorkbook.exportRows(com.diluxue.diplus.boot.module.system.design.PageModule.materialAccessory,section,detail,detail.getVersion(),response);
    }

    @PostMapping(value = "/{id}/row-fields/import", consumes = "multipart/form-data")
    @Operation(summary = "预览明细动态列导入，随原单保存生效")
    @SaCheckPermission(value = {"material:accessory:query","material:accessory:import","material:accessory:update"},type = "admin")
    @com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog(recordResponseData=false)
    public ResponseDTO<java.util.Map<String,java.util.Map<String,java.util.List<String>>>> previewRowFields(
            @PathVariable Long id,@RequestParam String section,@RequestParam("file") org.springframework.web.multipart.MultipartFile file) {
        var detail=service.queryDetail(id);
        return ResponseDTO.ok(rowWorkbook.previewRows(com.diluxue.diplus.boot.module.system.design.PageModule.materialAccessory,
                section,detail,detail.getVersion(),file));
    }
}
