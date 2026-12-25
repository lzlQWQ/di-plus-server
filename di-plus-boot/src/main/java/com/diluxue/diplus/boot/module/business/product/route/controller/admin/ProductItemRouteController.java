package com.diluxue.diplus.boot.module.business.product.route.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import com.diluxue.diplus.boot.module.business.product.route.domain.dto.ProductItemRouteAuditDTO;
import com.diluxue.diplus.boot.module.business.product.route.domain.dto.ProductItemRouteCopyDTO;
import com.diluxue.diplus.boot.module.business.product.route.domain.dto.ProductItemRouteSaveDTO;
import com.diluxue.diplus.boot.module.business.product.route.domain.dto.query.ProductItemRouteItemQueryDTO;
import com.diluxue.diplus.boot.module.business.product.route.domain.vo.ProductItemRouteDetailVO;
import com.diluxue.diplus.boot.module.business.product.route.domain.vo.ProductItemRouteHeaderVO;
import com.diluxue.diplus.boot.module.business.product.route.domain.vo.ProductItemRouteItemSummaryVO;
import com.diluxue.diplus.boot.module.business.product.route.domain.vo.ProductItemRouteLogVO;
import com.diluxue.diplus.boot.module.business.product.route.service.ProductItemRouteService;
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

import java.io.IOException;

/**
 * 款工艺路线管理端 RESTful 控制器。
 *
 * <p>固定基址 {@code /admin/product/item-route}，同时服务于独立菜单「款工艺路线」与款号档案详情
 * 「款工艺路线」页签，所有写入口均接入防重复提交，受保护图片与附件经业务鉴权流式返回。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "基础档案·款工艺路线")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/product/item-route")
public class ProductItemRouteController {

    /** 款号档案查询权限码（左侧款号摘要列表同步校验）。 */
    private static final String PERM_PRODUCT_ITEM_QUERY = "product:item:query";

    private final ProductItemRouteService productItemRouteService;

    /**
     * 分页查询左侧款号摘要列表（按 {@code PRODUCT_ITEM} 数据范围过滤并附路线条数与审核状态）。
     *
     * <p>执行流程：步骤一 -> 联合校验款工艺路线查询权与款号查询权 -> 步骤二 -> 委托服务层执行分页查询并返回。</p>
     *
     * @param query 款号筛选条件与表头筛选排序参数
     * @return 款号摘要分页视图结果
     */
    @GetMapping("/items/page")
    @SaCheckPermission(value = {ProductArchiveEnums.PERM_ROUTE_QUERY, PERM_PRODUCT_ITEM_QUERY}, mode = SaMode.AND, type = "admin")
    @Operation(summary = "分页查询款工艺路线款号列表")
    public ResponseDTO<PageResult<ProductItemRouteItemSummaryVO>> queryItemPage(
            @Valid @ModelAttribute ProductItemRouteItemQueryDTO query) {
        return ResponseDTO.ok(productItemRouteService.queryItemPage(query));
    }

    /**
     * 查询指定款号的完整工艺路线、审核头与授权裁剪后的本款子款和款色候选。
     *
     * <p>执行流程：步骤一 -> 校验查询权 -> 步骤二 -> 委托服务层按 {@code PRODUCT_ITEM} 范围读取详情并返回。</p>
     *
     * @param itemId 款号主键 ID
     * @return 整款工艺路线详情视图
     */
    @GetMapping("/{itemId}")
    @SaCheckPermission(value = ProductArchiveEnums.PERM_ROUTE_QUERY, type = "admin")
    @Operation(summary = "查询指定款号工艺路线详情")
    public ResponseDTO<ProductItemRouteDetailVO> queryDetail(@PathVariable Long itemId) {
        return ResponseDTO.ok(productItemRouteService.queryDetail(itemId));
    }

    /**
     * 整款原子保存工艺路线（新增、逐行受控编辑及带版本逻辑删除）。
     *
     * <p>执行流程：步骤一 -> 校验防重、保存权与请求参数 -> 步骤二 -> 委托服务层在事务内原子保存并返回最新详情。</p>
     *
     * @param input 整款工艺路线保存参数
     * @return 保存后的最新整款工艺路线详情视图
     */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = ProductArchiveEnums.PERM_ROUTE_SAVE, type = "admin")
    @Operation(summary = "保存款工艺路线")
    public ResponseDTO<ProductItemRouteDetailVO> update(@Valid @RequestBody ProductItemRouteSaveDTO input) {
        return ResponseDTO.ok(productItemRouteService.saveRoutes(input));
    }

    /**
     * 从源款号复制工艺路线到目标款号（支持追加或覆盖）。
     *
     * <p>执行流程：步骤一 -> 校验防重、复制权与请求参数 -> 步骤二 -> 委托服务层执行跨款复制。</p>
     *
     * @param input 复制工艺路线参数
     * @return 空成功响应
     */
    @PostMapping("/copy")
    @RepeatSubmit
    @SaCheckPermission(value = ProductArchiveEnums.PERM_ROUTE_COPY, type = "admin")
    @Operation(summary = "复制款工艺路线")
    public ResponseDTO<Void> createCopy(@Valid @RequestBody ProductItemRouteCopyDTO input) {
        productItemRouteService.copyRoutes(input);
        return ResponseDTO.ok();
    }

    /**
     * 审核指定款号工艺路线并锁定编辑。
     *
     * <p>执行流程：步骤一 -> 校验防重、审核权与头版本号 -> 步骤二 -> 委托服务层条件审核并返回最新头视图。</p>
     *
     * @param input 审核定位参数
     * @return 最新聚合审核头视图
     */
    @PutMapping("/audit")
    @RepeatSubmit
    @SaCheckPermission(value = ProductArchiveEnums.PERM_ROUTE_AUDIT, type = "admin")
    @Operation(summary = "审核款工艺路线")
    public ResponseDTO<ProductItemRouteHeaderVO> updateAudit(@Valid @RequestBody ProductItemRouteAuditDTO input) {
        return ResponseDTO.ok(productItemRouteService.audit(input));
    }

    /**
     * 撤消审核指定款号工艺路线并解锁编辑。
     *
     * <p>执行流程：步骤一 -> 校验防重、撤审权与头版本号 -> 步骤二 -> 委托服务层条件撤审并返回最新头视图。</p>
     *
     * @param input 撤审定位参数
     * @return 最新聚合审核头视图
     */
    @PutMapping("/unaudit")
    @RepeatSubmit
    @SaCheckPermission(value = ProductArchiveEnums.PERM_ROUTE_UNAUDIT, type = "admin")
    @Operation(summary = "撤消审核款工艺路线")
    public ResponseDTO<ProductItemRouteHeaderVO> updateUnaudit(@Valid @RequestBody ProductItemRouteAuditDTO input) {
        return ResponseDTO.ok(productItemRouteService.unaudit(input));
    }

    /**
     * 流式读取款工艺路线受保护图片或附件（支持 {@code ?download=true} 切换附件下载头）。
     *
     * <p>执行流程：步骤一 -> 校验查询权 -> 步骤二 -> 委托服务层校验草稿归属或款号范围与文件字段查看权后输出流。</p>
     *
     * @param fileId   公共文件主键 ID
     * @param download 是否以附件下载方式响应
     * @param response HTTP 响应对象
     * @throws IOException 流读取或写出失败时抛出
     */
    @GetMapping("/files/{fileId}/content")
    @SaCheckPermission(value = ProductArchiveEnums.PERM_ROUTE_QUERY, type = "admin")
    @Operation(summary = "流式读取款工艺路线受保护文件")
    public void previewFile(@PathVariable Long fileId,
                            @RequestParam(defaultValue = "false") boolean download,
                            HttpServletResponse response) throws IOException {
        productItemRouteService.streamFile(fileId, download, response);
    }

    /**
     * 分页查询指定款号工艺路线的受控变更摘要日志。
     *
     * <p>执行流程：步骤一 -> 校验日志查询权 -> 步骤二 -> 委托服务层按款号范围查询业务类型 107 变更摘要。</p>
     *
     * @param itemId 所属款号主键 ID
     * @param query  日志分页与筛选参数
     * @return 受控变更摘要日志分页结果
     */
    @GetMapping("/{itemId}/logs")
    @SaCheckPermission(value = ProductArchiveEnums.PERM_ROUTE_LOG_QUERY, type = "admin")
    @Operation(summary = "查询款工艺路线变更记录")
    public ResponseDTO<PageResult<ProductItemRouteLogVO>> queryLogs(
            @PathVariable Long itemId,
            @Valid @ModelAttribute DataChangeLogQueryDTO query) {
        return ResponseDTO.ok(productItemRouteService.queryLogs(itemId, query));
    }
    @org.springframework.beans.factory.annotation.Autowired
    private com.diluxue.diplus.boot.module.system.design.PageWorkbook rowWorkbook;

    @GetMapping("/{id}/row-fields/export")
    @Operation(summary = "导出当前记录的明细动态列")
    @SaCheckPermission(value = {"product:route:query","product:route:export"},type = "admin")
    public void exportRowFields(@PathVariable Long id,@RequestParam String section,
                                jakarta.servlet.http.HttpServletResponse response) throws java.io.IOException {
        var detail=productItemRouteService.queryDetail(id);
        rowWorkbook.exportRows(com.diluxue.diplus.boot.module.system.design.PageModule.productItemRoute,section,detail,detail.getHeader()==null ? null : detail.getHeader().getVersion(),response);
    }

    @PostMapping(value = "/{id}/row-fields/import", consumes = "multipart/form-data")
    @Operation(summary = "预览明细动态列导入，随原单保存生效")
    @SaCheckPermission(value = {"product:route:query","product:route:import","product:route:save"},type = "admin")
    @com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog(recordResponseData=false)
    public ResponseDTO<java.util.Map<String,java.util.Map<String,java.util.List<String>>>> previewRowFields(
            @PathVariable Long id,@RequestParam String section,@RequestParam("file") org.springframework.web.multipart.MultipartFile file) {
        var detail=productItemRouteService.queryDetail(id);
        return ResponseDTO.ok(rowWorkbook.previewRows(com.diluxue.diplus.boot.module.system.design.PageModule.productItemRoute,
                section,detail,detail.getHeader()==null ? null : detail.getHeader().getVersion(),file));
    }
}
