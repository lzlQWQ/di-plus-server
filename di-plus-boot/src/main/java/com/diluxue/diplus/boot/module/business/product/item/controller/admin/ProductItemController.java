package com.diluxue.diplus.boot.module.business.product.item.controller.admin;

import com.diluxue.diplus.boot.module.business.product.common.domain.dto.ProductDispatchDTO;
import com.diluxue.diplus.boot.module.business.product.item.constant.ProductItemFlowEnum;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import jakarta.annotation.Resource;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemExcelVO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductBatchDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductFormalizeDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductVolumeDTO;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemImporter;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemImportDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.vo.ExcelImportResultVO;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductOptionAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductOptionVO;
import java.util.List;
import cn.dev33.satoken.annotation.SaMode;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemActionDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemFileReviewDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductMaterialActionDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductSampleMaterialDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemQueryDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemVO;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 款号档案及货品规格管理端入口。
 *
 * @author Codex
 * @since 2026/12/22
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/admin/product/item")
@Tag(name = "款号档案")
public class ProductItemController {

    private final ProductItemService service;
    @Resource
    private PageDesignService pageDesign;

    @GetMapping("/extensions")
    @SaCheckPermission(value = {"product:item:query","product:item:add"}, mode = cn.dev33.satoken.annotation.SaMode.OR, type = "admin")
    @Operation(summary = "查询动态字段、选项和可用按钮")
    @OperateLog(recordResponseData = false)
    public ResponseDTO<PageDesignService.Schema> queryExtensions() {
        return ResponseDTO.ok(pageDesign.productItemSchema());
    }

    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.system.design.WebhookService hooks;

    /** 已发布按钮 -> 批量读取当前资源的已保存详情 -> 按授权映射并排队。 */
    @PostMapping("/webhook-events")
    @SaCheckPermission(value = {"product:item:query","product:item:webhook","system:webhook:send"}, type = "admin")
    @Operation(summary = "投递已发布按钮通知")
    @RepeatSubmit
    public ResponseDTO<String> sendEvents(@RequestBody com.diluxue.diplus.boot.module.system.design.WebhookService.Run input) {
        return ResponseDTO.ok(hooks.run("productItem",input));
    }

    @PostMapping("/{id}/webhook")
    @SaCheckPermission(value = {"product:item:query","product:item:webhook"}, type = "admin")
    @Operation(summary = "发送档案独立通知")
    @RepeatSubmit
    public ResponseDTO<Void> sendNotification(@PathVariable Long id, @RequestParam int revision) {
        service.queryDetail(id, null);
        pageDesign.manual("productItem",id,revision);
        return ResponseDTO.ok();
    }

    private final ProductItemImporter importer;

    /**
     * 查询款号分页。执行流程：接收请求 -> 委托服务核对范围和业务条件 -> 返回统一响应。
     *
     * @param query 筛选和分页条件
     * @return 查询款号分页结果
     */
    @GetMapping("/page")
    @SaCheckPermission(value = "product:item:query", type = "admin")
    @Operation(summary = "查询款号分页")
    @OperateLog(recordResponseData = false)
    public ResponseDTO<PageResult<ProductItemVO>> queryPage(@Valid @ModelAttribute ProductItemQueryDTO query) {
        // 交由款号服务执行查询款号分页，拒绝时由全局异常处理器响应
        return ResponseDTO.ok(service.queryPage(query));
    }

    /**
     * 读取款号档案。执行流程：接收请求 -> 委托服务核对范围 -> 在管理端详情附带规格范围兼容标记。
     *
     * @param id 待查款号
     * @param ownerSetId 内建款限定的套装 ID
     * @return 读取款号档案结果
     */
    @GetMapping("/{id}")
    @SaCheckPermission(value = "product:item:query", type = "admin")
    @Operation(summary = "读取款号档案")
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ProductItemVO> queryDetail(@PathVariable Long id, @RequestParam(required = false) Long ownerSetId) {
        // 交由款号服务执行读取款号档案，拒绝时由全局异常处理器响应
        var detail = service.queryDetail(id, ownerSetId);
        // 仅向已取得规格明细的管理端返回标记，避免新版界面在旧服务忽略范围参数时整款操作。
        if (detail.getSkus() != null && RequestUtil.getInterfaceEntry() == ApiEntryEnum.ADMIN
                && RequestUtil.getOpenAccount() == null) {
            detail.setSkuScopeSupported(true);
        }
        return ResponseDTO.ok(detail);
    }

    /**
     * 新增款号。执行流程：接收请求 -> 委托服务核对范围和业务条件 -> 返回统一响应。
     *
     * @param input 本次新增款号请求
     * @return 新增款号结果
     */
    @PostMapping
    @SaCheckPermission(value = "product:item:add", type = "admin")
    @Operation(summary = "新增款号")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<String> create(@Valid @RequestBody ProductItemAddDTO input) {
        // 交由款号服务执行新增款号，拒绝时由全局异常处理器响应
        var result = service.create(input);
        pageDesign.notifySuccess("productItem","create",java.util.List.of(Long.valueOf(result)));
        return ResponseDTO.ok(result);
    }

    /**
     * 编辑款号。执行流程：接收请求 -> 委托服务核对范围和业务条件 -> 返回统一响应。
     *
     * @param input 本次编辑款号请求
     * @return 编辑款号结果
     */
    @PutMapping
    @SaCheckPermission(value = "product:item:update", type = "admin")
    @Operation(summary = "编辑款号")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> update(@Valid @RequestBody ProductItemUpdateDTO input) {
        // 交由款号服务执行编辑款号，拒绝时由全局异常处理器响应
        service.update(input);
        // 事务成功后无须回传业务数据
        pageDesign.notifySuccess("productItem","update",java.util.List.of(input.getId()));
        return ResponseDTO.ok();
    }

    /** 审核款图行，同批次只处理一个款号的一类文件。 */
    @PutMapping("/images/rows/approve")
    @SaCheckPermission(value = {"product:item:query", "product:item:imagesRowApprove"}, type = "admin", mode = SaMode.AND)
    @Operation(summary = "审核款图行")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> updateImagesRowApprove(@Valid @RequestBody ProductItemFileReviewDTO input) {
        service.reviewFileRows(input, "images", true);
        pageDesign.notifySuccess("productItem", "update", List.of(input.getId()));
        return ResponseDTO.ok();
    }

    /** 撤审款图行，同批次只处理一个款号的一类文件。 */
    @PutMapping("/images/rows/revoke")
    @SaCheckPermission(value = {"product:item:query", "product:item:imagesRowRevoke"}, type = "admin", mode = SaMode.AND)
    @Operation(summary = "撤审款图行")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> updateImagesRowRevoke(@Valid @RequestBody ProductItemFileReviewDTO input) {
        service.reviewFileRows(input, "images", false);
        pageDesign.notifySuccess("productItem", "update", List.of(input.getId()));
        return ResponseDTO.ok();
    }

    /** 审核技术附件行，同批次只处理一个款号的一类文件。 */
    @PutMapping("/attachments/rows/approve")
    @SaCheckPermission(value = {"product:item:query", "product:item:attachmentsRowApprove"}, type = "admin", mode = SaMode.AND)
    @Operation(summary = "审核技术附件行")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> updateAttachmentsRowApprove(@Valid @RequestBody ProductItemFileReviewDTO input) {
        service.reviewFileRows(input, "attachments", true);
        pageDesign.notifySuccess("productItem", "update", List.of(input.getId()));
        return ResponseDTO.ok();
    }

    /** 撤审技术附件行，同批次只处理一个款号的一类文件。 */
    @PutMapping("/attachments/rows/revoke")
    @SaCheckPermission(value = {"product:item:query", "product:item:attachmentsRowRevoke"}, type = "admin", mode = SaMode.AND)
    @Operation(summary = "撤审技术附件行")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> updateAttachmentsRowRevoke(@Valid @RequestBody ProductItemFileReviewDTO input) {
        service.reviewFileRows(input, "attachments", false);
        pageDesign.notifySuccess("productItem", "update", List.of(input.getId()));
        return ResponseDTO.ok();
    }

    /** 审核款图，整体提交成功后再发出更新通知。 */
    @PutMapping("/images/approve")
    @SaCheckPermission(value = {"product:item:query", "product:item:imagesApprove"}, type = "admin", mode = SaMode.AND)
    @Operation(summary = "审核款图")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> updateImagesApprove(@Valid @RequestBody ProductItemActionDTO input) {
        service.reviewGroup(input, "images", true);
        pageDesign.notifySuccess("productItem", "update", List.of(input.getId()));
        return ResponseDTO.ok();
    }

    /** 撤审款图，整体提交成功后再发出更新通知。 */
    @PutMapping("/images/revoke")
    @SaCheckPermission(value = {"product:item:query", "product:item:imagesRevoke"}, type = "admin", mode = SaMode.AND)
    @Operation(summary = "撤审款图")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> updateImagesRevoke(@Valid @RequestBody ProductItemActionDTO input) {
        service.reviewGroup(input, "images", false);
        pageDesign.notifySuccess("productItem", "update", List.of(input.getId()));
        return ResponseDTO.ok();
    }

    /** 审核套装组成，整体提交成功后再发出更新通知。 */
    @PutMapping("/parts/approve")
    @SaCheckPermission(value = {"product:item:query", "product:item:partsApprove"}, type = "admin", mode = SaMode.AND)
    @Operation(summary = "审核套装组成")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> updatePartsApprove(@Valid @RequestBody ProductItemActionDTO input) {
        service.reviewGroup(input, "parts", true);
        pageDesign.notifySuccess("productItem", "update", List.of(input.getId()));
        return ResponseDTO.ok();
    }

    /** 撤审套装组成，整体提交成功后再发出更新通知。 */
    @PutMapping("/parts/revoke")
    @SaCheckPermission(value = {"product:item:query", "product:item:partsRevoke"}, type = "admin", mode = SaMode.AND)
    @Operation(summary = "撤审套装组成")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> updatePartsRevoke(@Valid @RequestBody ProductItemActionDTO input) {
        service.reviewGroup(input, "parts", false);
        pageDesign.notifySuccess("productItem", "update", List.of(input.getId()));
        return ResponseDTO.ok();
    }

    /** 审核尺寸表，主档版本推进成功后才通知订阅方。 */
    @PutMapping("/measurements/approve")
    @SaCheckPermission(value = {"product:item:query", "product:item:measurementsApprove"}, type = "admin", mode = SaMode.AND)
    @Operation(summary = "审核尺寸表")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> updateMeasurementsApprove(@Valid @RequestBody ProductItemActionDTO input) {
        service.reviewGroup(input, "measurements", true);
        pageDesign.notifySuccess("productItem", "update", List.of(input.getId()));
        return ResponseDTO.ok();
    }

    /** 撤审尺寸表，主档版本推进成功后才通知订阅方。 */
    @PutMapping("/measurements/revoke")
    @SaCheckPermission(value = {"product:item:query", "product:item:measurementsRevoke"}, type = "admin", mode = SaMode.AND)
    @Operation(summary = "撤审尺寸表")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> updateMeasurementsRevoke(@Valid @RequestBody ProductItemActionDTO input) {
        service.reviewGroup(input, "measurements", false);
        pageDesign.notifySuccess("productItem", "update", List.of(input.getId()));
        return ResponseDTO.ok();
    }

    /** 审核工艺说明，主档版本推进成功后才通知订阅方。 */
    @PutMapping("/crafts/approve")
    @SaCheckPermission(value = {"product:item:query", "product:item:craftsApprove"}, type = "admin", mode = SaMode.AND)
    @Operation(summary = "审核工艺说明")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> updateCraftsApprove(@Valid @RequestBody ProductItemActionDTO input) {
        service.reviewGroup(input, "crafts", true);
        pageDesign.notifySuccess("productItem", "update", List.of(input.getId()));
        return ResponseDTO.ok();
    }

    /** 撤审工艺说明，主档版本推进成功后才通知订阅方。 */
    @PutMapping("/crafts/revoke")
    @SaCheckPermission(value = {"product:item:query", "product:item:craftsRevoke"}, type = "admin", mode = SaMode.AND)
    @Operation(summary = "撤审工艺说明")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> updateCraftsRevoke(@Valid @RequestBody ProductItemActionDTO input) {
        service.reviewGroup(input, "crafts", false);
        pageDesign.notifySuccess("productItem", "update", List.of(input.getId()));
        return ResponseDTO.ok();
    }

    /** 审核技术附件，整体提交成功后再发出更新通知。 */
    @PutMapping("/attachments/approve")
    @SaCheckPermission(value = {"product:item:query", "product:item:attachmentsApprove"}, type = "admin", mode = SaMode.AND)
    @Operation(summary = "审核技术附件")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> updateAttachmentsApprove(@Valid @RequestBody ProductItemActionDTO input) {
        service.reviewGroup(input, "attachments", true);
        pageDesign.notifySuccess("productItem", "update", List.of(input.getId()));
        return ResponseDTO.ok();
    }

    /** 撤审技术附件，整体提交成功后再发出更新通知。 */
    @PutMapping("/attachments/revoke")
    @SaCheckPermission(value = {"product:item:query", "product:item:attachmentsRevoke"}, type = "admin", mode = SaMode.AND)
    @Operation(summary = "撤审技术附件")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> updateAttachmentsRevoke(@Valid @RequestBody ProductItemActionDTO input) {
        service.reviewGroup(input, "attachments", false);
        pageDesign.notifySuccess("productItem", "update", List.of(input.getId()));
        return ResponseDTO.ok();
    }

    /** 审核款号用料，整体提交成功后再发出更新通知。 */
    @PutMapping("/material/approve")
    @SaCheckPermission(value = {"product:item:query", "product:item:materialApprove"}, type = "admin", mode = SaMode.AND)
    @Operation(summary = "审核款号用料")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> updateMaterialApprove(@Valid @RequestBody ProductMaterialActionDTO input) {
        service.reviewMaterial(input, true);
        pageDesign.notifySuccess("productItem", "update", List.of(input.getId()));
        return ResponseDTO.ok();
    }

    /** 撤审款号用料，整体提交成功后再发出更新通知。 */
    @PutMapping("/material/revoke")
    @SaCheckPermission(value = {"product:item:query", "product:item:materialRevoke"}, type = "admin", mode = SaMode.AND)
    @Operation(summary = "撤审款号用料")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> updateMaterialRevoke(@Valid @RequestBody ProductMaterialActionDTO input) {
        service.reviewMaterial(input, false);
        pageDesign.notifySuccess("productItem", "update", List.of(input.getId()));
        return ResponseDTO.ok();
    }

    /** 从已审样品订单复制实际选中用料，拒绝客户端替换源字段。 */
    @PutMapping("/material/sample")
    @SaCheckPermission(value = {"product:item:query", "product:item:update", "product:item:importSample",
            "sample:order:query"}, type = "admin", mode = SaMode.AND)
    @Operation(summary = "回拷已审样单用料", description = "可显式选择按原号转正式款，并另选同步补齐原款规格。")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> updateSampleMaterials(@Valid @RequestBody ProductSampleMaterialDTO input) {
        service.copySampleMaterials(input);
        pageDesign.notifySuccess("productItem", "update", List.of(input.getId()));
        return ResponseDTO.ok();
    }

    /** 确认选中的款号面辅料，成功后刷新关联页面。 */
    @PutMapping("/material/confirm")
    @SaCheckPermission(value = {"product:item:query", "product:item:confirmMaterial"}, type = "admin", mode = SaMode.AND)
    @Operation(summary = "确认款号用料")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> updateMaterialConfirmation(@Valid @RequestBody ProductMaterialActionDTO input) {
        service.confirmMaterial(input);
        pageDesign.notifySuccess("productItem", "update", List.of(input.getId()));
        return ResponseDTO.ok();
    }

    /** 反确认选中的款号面辅料，批内任一行失败则整批回滚。 */
    @PutMapping("/material/unconfirm")
    @SaCheckPermission(value = {"product:item:query", "product:item:unconfirmMaterial"}, type = "admin", mode = SaMode.AND)
    @Operation(summary = "反确认款号用料")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> updateMaterialRevocation(@Valid @RequestBody ProductMaterialActionDTO input) {
        service.unconfirmMaterial(input);
        pageDesign.notifySuccess("productItem", "update", List.of(input.getId()));
        return ResponseDTO.ok();
    }

    /**
     * 删除款号。执行流程：接收请求 -> 委托服务核对范围和业务条件 -> 返回统一响应。
     *
     * @param input 本次删除款号请求
     * @return 删除款号结果
     */
    @DeleteMapping
    @SaCheckPermission(value = "product:item:delete", type = "admin")
    @Operation(summary = "删除款号")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> delete(@Valid @RequestBody ProductItemActionDTO input) {
        // 交由款号服务执行删除款号，拒绝时由全局异常处理器响应
        service.delete(input);
        // 事务成功后无须回传业务数据
        pageDesign.notifySuccess("productItem","delete",java.util.List.of(input.getId()));
        return ResponseDTO.ok();
    }

    /**
     * 切换款号启停。执行流程：接收请求 -> 委托服务核对范围和业务条件 -> 返回统一响应。
     *
     * @param input 本次切换款号启停请求
     * @return 切换款号启停结果
     */
    @PutMapping("/status")
    @SaCheckPermission(value = "product:item:status", type = "admin")
    @Operation(summary = "切换款号启停")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> updateStatus(@Valid @RequestBody ProductItemActionDTO input) {
        // 交由款号服务执行切换款号启停，拒绝时由全局异常处理器响应
        service.updateStatus(input);
        // 事务成功后无须回传业务数据
        pageDesign.notifySuccess("productItem","updateStatus",java.util.List.of(input.getId()),Boolean.TRUE.equals(input.getDisabledFlag())?"disable":"enable");
        return ResponseDTO.ok();
    }

    /**
     * 生成缺失规格。执行流程：核对范围并生成 -> 仅新增后通知页面 -> 返回实际新增数量。
     *
     * @param input 本次生成缺失规格请求
     * @return 生成缺失规格结果
     */
    @PostMapping("/sku")
    @SaCheckPermission(value = "product:item:generate", type = "admin")
    @Operation(summary = "生成缺失规格", description = "skuCombinations 精确指定缺失原款的款色、款码和可选品牌关系。"
            + "分品牌可用 itemBrandIds 进一步限定品牌。省略组合时沿用旧的按品牌补齐方式，范围不能为 null 或空数组。"
            + "barcodes 只能为本批组合指定外码。rowExtensions 只初始化新增行。子款通过条码管理单独发号。")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Integer> generateSkus(@Valid @RequestBody ProductItemActionDTO input) {
        // 交由款号服务执行生成缺失规格，拒绝时由全局异常处理器响应
        var result = service.generateSkus(input);
        // 旧版整款补发可幂等返回零，未新增时不触发页面通知和关联 Webhook。
        if (result > 0) {
            pageDesign.notifySuccess("productItem", "generateSkus", List.of(input.getId()));
        }
        return ResponseDTO.ok(result);
    }

    /**
     * 切换规格启停。执行流程：接收请求 -> 委托服务核对范围和业务条件 -> 返回统一响应。
     *
     * @param input 本次切换规格启停请求
     * @return 切换规格启停结果
     */
    @PutMapping("/sku/status")
    @SaCheckPermission(value = {"product:item:status", "product:barcode:status"}, type = "admin")
    @Operation(summary = "切换规格启停")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> updateSkuStatus(@Valid @RequestBody ProductItemActionDTO input) {
        // 交由款号服务执行切换规格启停，拒绝时由全局异常处理器响应
        service.updateSkuStatus(input);
        // 事务成功后无须回传业务数据
        pageDesign.notifySuccess("productItem","updateSkuStatus",java.util.List.of(input.getId()),Boolean.TRUE.equals(input.getDisabledFlag())?"skuDisable":"skuEnable");
        return ResponseDTO.ok();
    }

    /**
     * 按默认价刷新未审规格。执行流程：核对范围并更新 -> 仅改价后通知页面 -> 返回实际更新数量。
     *
     * @param input 本次按默认价刷新未审规格请求
     * @return 按默认价刷新未审规格结果
     */
    @PutMapping("/sku/price")
    @SaCheckPermission(value = "product:item:price", type = "admin")
    @Operation(summary = "按默认价刷新未审规格", description = "priceTargets 以规格 id 和 version 限定原款未审核行，不能为 null 或空数组。"
            + "省略范围沿用整款未审原款。款码出货价优先，缺价保留原值，零价生效。子款通过价格管理独立调价。")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Integer> updatePrices(@Valid @RequestBody ProductItemActionDTO input) {
        // 交由款号服务执行按默认价刷新未审规格，拒绝时由全局异常处理器响应
        var result = service.updatePrices(input);
        // 所有来源价缺失或与原价相同时不产生价格变更事件。
        if (result > 0) {
            pageDesign.notifySuccess("productItem", "updatePrices", List.of(input.getId()));
        }
        return ResponseDTO.ok(result);
    }

    /**
     * 变更规格价格审核状态。执行流程：接收请求 -> 委托服务核对范围和业务条件 -> 返回统一响应。
     *
     * @param input 本次变更规格价格审核状态请求
     * @return 变更规格价格审核状态结果
     */
    @PutMapping("/sku/approval")
    @SaCheckPermission(value = "product:item:approve", type = "admin")
    @Operation(summary = "变更规格价格审核状态")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> updatePriceApproval(@Valid @RequestBody ProductItemActionDTO input) {
        // 交由款号服务执行变更规格价格审核状态，拒绝时由全局异常处理器响应
        service.approvePrice(input);
        // 事务成功后无须回传业务数据
        pageDesign.notifySuccess("productItem","updatePriceApproval",java.util.List.of(input.getId()),Boolean.TRUE.equals(input.getPriceApprovedFlag())?"approvePrice":"revokePrice");
        return ResponseDTO.ok();
    }

    /**
     * 维护套装规格对照。执行流程：接收请求 -> 委托服务核对范围和业务条件 -> 返回统一响应。
     *
     * @param input 本次维护套装规格对照请求
     * @return 维护套装规格对照结果
     */
    @PutMapping("/sku/mapping")
    @SaCheckPermission(value = "product:item:mapping", type = "admin")
    @Operation(summary = "维护套装规格对照")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> updateMappings(@Valid @RequestBody ProductItemActionDTO input) {
        // 交由款号服务执行维护套装规格对照，拒绝时由全局异常处理器响应
        service.updateMappings(input);
        // 事务成功后无须回传业务数据
        pageDesign.notifySuccess("productItem","updateMappings",java.util.List.of(input.getId()));
        return ResponseDTO.ok();
    }

    /** 加载表单字典。执行流程：核对页面入口 -> 裁剪可见分类。 */
    @GetMapping("/options")
    @SaCheckPermission(value = {"product:item:query", "product:item:add"}, mode = SaMode.OR, type = "admin")
    @Operation(summary = "查询款号字典选项")
    @OperateLog(recordResponseData = false)
    public ResponseDTO<List<ProductOptionVO>> queryOptions() {
        return ResponseDTO.ok(service.options());
    }

    /** 新增单项。执行流程：校验独立操作权 -> 由服务核对目标字段及记录。 */
    @PostMapping("/options")
    @SaCheckPermission(value = "product:item:option:add", type = "admin")
    @Operation(summary = "新增款号字典选项")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<ProductOptionVO> addOption(@Valid @RequestBody ProductOptionAddDTO input) {
        return ResponseDTO.ok(service.addOption(input));
    }

    /** 执行流程：验证导入权限并输出公共模板。 */
    @Operation(summary = "下载款号导入模板")
    @GetMapping("/import-template")
    @SaCheckPermission(value = "product:item:import", type = "admin")
    public void downloadTemplate(HttpServletResponse response) throws IOException {
        importer.downloadTemplate(response);
    }

    /** 执行流程：解析文件，整批校验并保存。 */
    @Operation(summary = "导入款号整档资料")
    @PostMapping("/imports/excel")
    @SaCheckPermission(value = "product:item:import", type = "admin")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ExcelImportResultVO<ProductItemImportDTO>> importExcel(@RequestParam("file") MultipartFile file) {
        return ResponseDTO.ok(importer.importExcel(file));
    }

    /** 执行流程：按原行号重新校验并保存全部修正行。 */
    @Operation(summary = "提交修正后的款号整档资料")
    @PostMapping("/imports")
    @SaCheckPermission(value = "product:item:import", type = "admin")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ExcelImportResultVO<ProductItemImportDTO>> importRows(@RequestBody ExcelImportRequestDTO<ProductItemImportDTO> request) {
        return ResponseDTO.ok(importer.importRows(request));
    }
    @PutMapping("/category")
    @RepeatSubmit
    @SaCheckPermission(value = {"product:item:move","product:item:query","product:item:update","product:category:query"}, type = "admin")
    @Operation(summary = "批量移动款号分类")
    public ResponseDTO<Void> updateCategory(@Valid @RequestBody ProductBatchDTO input) {
        service.batch(input, false);
        pageDesign.notifySuccess("productItem","updateCategory",input.getRows().stream().map(row -> row.getId()).toList());
        return ResponseDTO.ok();
    }

    @PutMapping("/volumes")
    @RepeatSubmit
    @SaCheckPermission(value = {"product:item:query", "product:item:update"}, type = "admin", mode = SaMode.AND)
    @Operation(summary = "批量填写款号体积")
    @OperateLog(recordResponseData = false)
    public ResponseDTO<Void> updateVolumes(@Valid @RequestBody ProductVolumeDTO input) {
        service.updateVolumes(input);
        pageDesign.notifySuccess("productItem", "updateVolumes", input.getRows().stream().map(ProductVolumeDTO.Row::getId).toList());
        return ResponseDTO.ok();
    }

    @PutMapping("/pictures")
    @RepeatSubmit
    @SaCheckPermission(value = {"product:item:query","product:item:update","support:file:upload"}, type = "admin")
    @Operation(summary = "批量导入款式图、款色图和技术附件")
    @OperateLog(recordResponseData = false)
    public ResponseDTO<Void> updatePictures(@Valid @RequestBody ProductBatchDTO input) {
        service.batch(input, true);
        pageDesign.notifySuccess("productItem","updatePictures",input.getRows().stream().map(row -> row.getId()).toList());
        return ResponseDTO.ok();
    }
    @GetMapping("/exports")
    @SaCheckPermission(value = {"product:item:query", "product:item:export"}, type = "admin")
    @Operation(summary = "按当前筛选条件导出款号整档资料")
    public void exportExcel(@Valid @ModelAttribute ProductItemQueryDTO query, HttpServletResponse response) throws IOException {
        ExcelUtil.exportExcel(response, "款号档案.xlsx", "款号档案", ProductItemExcelVO.class, importer.exportRows(query));
    }

    @org.springframework.beans.factory.annotation.Autowired
    private com.diluxue.diplus.boot.module.system.design.PageWorkbook rowWorkbook;

    @GetMapping("/{id}/row-fields/export")
    @Operation(summary = "导出当前记录的明细动态列")
    @SaCheckPermission(value = {"product:item:query","product:item:export"},type = "admin")
    public void exportRowFields(@PathVariable Long id,@RequestParam String section,
                                @RequestParam(required = false) Long ownerSetId,
                                @RequestParam(required = false) Long skuId,
                                HttpServletResponse response) throws IOException {
        var detail=service.queryDetail(id, ownerSetId);
        rowWorkbook.scopeProductRows(detail,section,skuId,false);
        rowWorkbook.exportRows(com.diluxue.diplus.boot.module.system.design.PageModule.productItem,section,detail,detail.getVersion(),response);
    }

    @PostMapping(value = "/{id}/row-fields/import", consumes = "multipart/form-data")
    @Operation(summary = "预览明细动态列导入，随原单保存生效")
    @SaCheckPermission(value = {"product:item:query","product:item:import","product:item:update"},type = "admin")
    @com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog(recordResponseData=false)
    public ResponseDTO<java.util.Map<String,java.util.Map<String,java.util.List<String>>>> previewRowFields(
            @PathVariable Long id,@RequestParam String section,
            @RequestParam(required = false) Long ownerSetId,
            @RequestParam(required = false) Long skuId,
            @RequestParam("file") MultipartFile file) {
        var detail=service.queryDetail(id, ownerSetId);
        rowWorkbook.scopeProductRows(detail,section,skuId,true);
        return ResponseDTO.ok(rowWorkbook.previewRows(com.diluxue.diplus.boot.module.system.design.PageModule.productItem,
                section,detail,detail.getVersion(),file));
    }

    /** 执行流程：校验设计转正授权和输入 -> 事务执行 -> 返回空成功响应。 */
    @PutMapping("/formalizations")
    @Operation(summary = "设计转正", description = "默认保留原码。可按规则自动发号或为单款指定新号，并选择同时补齐原款规格。")
    @SaCheckPermission(value = {"product:item:query", "product:item:formalize"}, type = "admin")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<Void> executeFormalize(@Valid @RequestBody ProductFormalizeDTO input) {
        // 版本与范围由款号服务逐一复核。
        service.applyFlow(input, ProductItemFlowEnum.FORMALIZE);
        return ResponseDTO.ok();
    }

    /** 执行流程：校验转设计款授权和输入 -> 事务执行 -> 返回空成功响应。 */
    @PutMapping("/designs")
    @Operation(summary = "转设计款")
    @SaCheckPermission(value = {"product:item:query", "product:item:design"}, type = "admin")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<Void> executeDesign(@Valid @RequestBody ProductBatchDTO input) {
        // 版本与范围由款号服务逐一复核。
        service.applyFlow(input, ProductItemFlowEnum.DESIGN);
        return ResponseDTO.ok();
    }

    /** 执行流程：校验批量审核款号授权和输入 -> 事务执行 -> 返回空成功响应。 */
    @PutMapping("/approvals")
    @Operation(summary = "批量审核款号")
    @SaCheckPermission(value = {"product:item:query", "product:item:batchApprove"}, type = "admin")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<Void> batchApprove(@Valid @RequestBody ProductBatchDTO input) {
        // 版本与范围由款号服务逐一复核。
        service.applyFlow(input, ProductItemFlowEnum.APPROVE);
        return ResponseDTO.ok();
    }

    /** 执行流程：校验批量撤审款号授权和输入 -> 事务执行 -> 返回空成功响应。 */
    @PutMapping("/revocations")
    @Operation(summary = "批量撤审款号")
    @SaCheckPermission(value = {"product:item:query", "product:item:batchRevoke"}, type = "admin")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<Void> batchRevoke(@Valid @RequestBody ProductBatchDTO input) {
        // 版本与范围由款号服务逐一复核。
        service.applyFlow(input, ProductItemFlowEnum.REVOKE);
        return ResponseDTO.ok();
    }

    /**
     * 允许下单。执行流程：校验查询和允许权限 -> 按版本逐款授予下单许可。
     * @param input 选中款号及版本
     * @return 空成功响应
     */
    @PutMapping("/order-allowances")
    @Operation(summary = "允许下单")
    @SaCheckPermission(value = {"product:item:query", "product:item:allowOrder"}, type = "admin", mode = SaMode.AND)
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<Void> batchAllowOrder(@Valid @RequestBody ProductBatchDTO input) {
        // 由服务端确定允许时间，整批在同一事务中保存。
        service.applyFlow(input, ProductItemFlowEnum.ALLOW_ORDER);
        return ResponseDTO.ok();
    }

    /**
     * 取消下单。执行流程：校验查询和取消权限 -> 按版本逐款清除下单许可及时间。
     * @param input 选中款号及版本
     * @return 空成功响应
     */
    @PutMapping("/order-cancellations")
    @Operation(summary = "取消下单")
    @SaCheckPermission(value = {"product:item:query", "product:item:cancelOrder"}, type = "admin", mode = SaMode.AND)
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<Void> batchCancelOrder(@Valid @RequestBody ProductBatchDTO input) {
        // 取消单独验权，不改变已有单据或款号审核状态。
        service.applyFlow(input, ProductItemFlowEnum.CANCEL_ORDER);
        return ResponseDTO.ok();
    }

    /** 执行流程：校验送审报价授权和输入 -> 事务执行 -> 返回空成功响应。 */
    @PutMapping("/quotations")
    @Operation(summary = "送审报价")
    @SaCheckPermission(value = {"product:item:query", "product:item:quote", "customer:archive:query"}, type = "admin")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<Void> executeQuote(@Valid @RequestBody ProductBatchDTO input) {
        // 版本与范围由款号服务逐一复核。
        service.applyFlow(input, ProductItemFlowEnum.QUOTE);
        return ResponseDTO.ok();
    }

    /** 执行流程：校验撤回送审报价授权和输入 -> 事务执行 -> 返回空成功响应。 */
    @PutMapping("/quotation-withdrawals")
    @Operation(summary = "撤回送审报价")
    @SaCheckPermission(value = {"product:item:query", "product:item:unquote", "customer:archive:query"}, type = "admin")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<Void> executeUnquote(@Valid @RequestBody ProductBatchDTO input) {
        // 版本与范围由款号服务逐一复核。
        service.applyFlow(input, ProductItemFlowEnum.UNQUOTE);
        return ResponseDTO.ok();
    }

    /** 执行流程：校验同步同类款授权和输入 -> 事务执行 -> 返回空成功响应。 */
    @PutMapping("/peers")
    @Operation(summary = "同步同类款")
    @SaCheckPermission(value = {"product:item:query", "product:item:syncPeers", "product:item:update"}, type = "admin")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<Void> executePeerSync(@Valid @RequestBody ProductBatchDTO input) {
        // 版本与范围由款号服务逐一复核。
        service.applyFlow(input, ProductItemFlowEnum.SYNC);
        return ResponseDTO.ok();
    }

    /** 执行流程：校验生成款色授权和输入 -> 事务执行 -> 返回空成功响应。 */
    @PutMapping("/generated-colors")
    @Operation(summary = "生成款色")
    @SaCheckPermission(value = {"product:item:query", "product:item:generateColors", "product:color:query", "product:item:update"}, type = "admin")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<Void> generateColors(@Valid @RequestBody ProductBatchDTO input) {
        // 版本与范围由款号服务逐一复核。
        service.applyFlow(input, ProductItemFlowEnum.COLORS);
        return ResponseDTO.ok();
    }

    /** 执行流程：校验强制修改款号授权和输入 -> 事务执行 -> 返回空成功响应。 */
    @PutMapping("/corrections")
    @Operation(summary = "强制修改款号")
    @SaCheckPermission(value = {"product:item:query", "product:item:force", "product:item:update"}, type = "admin")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<Void> executeCorrection(@Valid @RequestBody ProductItemUpdateDTO input) {
        // 版本与范围由款号服务逐一复核。
        service.forceUpdate(input);
        return ResponseDTO.ok();
    }

    /** 执行流程：校验独立授权 -> 服务核验当前记录 -> 只返回模拟发送条数。 */
    @PostMapping("/dispatch-preview")
    @Operation(summary = "模拟发送")
    @SaCheckPermission(value = {"product:item:query", "product:item:send"}, type = "admin")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    public ResponseDTO<Integer> previewDispatch(@Valid @RequestBody ProductDispatchDTO input) {
        // 只生成本次模拟的记录数量。
        return ResponseDTO.ok(service.previewTransfer(input,true));
    }
}
