package com.diluxue.diplus.boot.module.business.product.item.controller.admin;

import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import jakarta.annotation.Resource;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemExcelVO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductBatchDTO;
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
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemActionDTO;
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
        return ResponseDTO.ok(pageDesign.schema("productItem"));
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
     * 读取款号档案。执行流程：接收请求 -> 委托服务核对范围和业务条件 -> 返回统一响应。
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
        return ResponseDTO.ok(service.queryDetail(id, ownerSetId));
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
     * 生成缺失规格。执行流程：接收请求 -> 委托服务核对范围和业务条件 -> 返回统一响应。
     *
     * @param input 本次生成缺失规格请求
     * @return 生成缺失规格结果
     */
    @PostMapping("/sku")
    @SaCheckPermission(value = "product:item:generate", type = "admin")
    @Operation(summary = "生成缺失规格", description = "仅补齐原款组合。分品牌款可用 itemBrandIds 指定本款品牌关系主键，省略按全部启用品牌补齐。rowExtensions 只初始化新增行。子款通过条码管理单独发号。")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Integer> generateSkus(@Valid @RequestBody ProductItemActionDTO input) {
        // 交由款号服务执行生成缺失规格，拒绝时由全局异常处理器响应
        var result = service.generateSkus(input);
        pageDesign.notifySuccess("productItem","generateSkus",java.util.List.of(input.getId()));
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
     * 按默认价刷新未审规格。执行流程：接收请求 -> 委托服务核对范围和业务条件 -> 返回统一响应。
     *
     * @param input 本次按默认价刷新未审规格请求
     * @return 按默认价刷新未审规格结果
     */
    @PutMapping("/sku/price")
    @SaCheckPermission(value = "product:item:price", type = "admin")
    @Operation(summary = "按默认价刷新未审规格", description = "仅刷新子款号为空且价格未审的原款，子款通过价格管理独立调价。")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Integer> updatePrices(@Valid @RequestBody ProductItemActionDTO input) {
        // 交由款号服务执行按默认价刷新未审规格，拒绝时由全局异常处理器响应
        var result = service.updatePrices(input);
        pageDesign.notifySuccess("productItem","updatePrices",java.util.List.of(input.getId()));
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

    @PutMapping("/pictures")
    @RepeatSubmit
    @SaCheckPermission(value = {"product:item:pictures","product:item:query","product:item:update","support:file:upload"}, type = "admin")
    @Operation(summary = "批量导入款式图与款色图")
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
}
