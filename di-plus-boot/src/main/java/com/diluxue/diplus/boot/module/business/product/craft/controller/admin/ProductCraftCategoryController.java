package com.diluxue.diplus.boot.module.business.product.craft.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import com.diluxue.diplus.boot.module.business.product.craft.domain.dto.ProductCraftCategoryActionDTO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.dto.ProductCraftCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.dto.ProductCraftCategoryOrderMoveDTO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.dto.ProductCraftCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.vo.ProductCraftCategoryLogVO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.vo.ProductCraftCategoryVO;
import com.diluxue.diplus.boot.module.business.product.craft.service.ProductCraftCategoryService;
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

import java.util.List;

/**
 * 工艺说明分类树管理端 RESTful 控制器。
 *
 * <p>固定基址 {@code /admin/product/craft-category}，承载工艺说明左侧无虚拟根分类树管理。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "产品档案·工艺说明分类")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/product/craft-category")
public class ProductCraftCategoryController {

    private final ProductCraftCategoryService productCraftCategoryService;

    /**
     * 查询无虚拟根完整工艺说明分类树（支持关键字定位）。
     *
     * <p>执行流程：步骤一 -> 校验分类查询权 -> 步骤二 -> 委托服务层返回多级分类树。</p>
     *
     * @param keyword 可选定位关键字
     * @return 顶级分类节点列表
     */
    @GetMapping("/tree")
    @SaCheckPermission(value = ProductArchiveEnums.PERM_CRAFT_CATEGORY_QUERY, type = "admin")
    @Operation(summary = "查询工艺说明分类树")
    public ResponseDTO<List<ProductCraftCategoryVO>> queryTree(@RequestParam(required = false) String keyword) {
        return ResponseDTO.ok(productCraftCategoryService.queryTree(keyword));
    }

    /**
     * 查询单条工艺说明分类详情。
     *
     * <p>执行流程：步骤一 -> 校验分类查询权 -> 步骤二 -> 委托服务层读取分类详情并返回。</p>
     *
     * @param id 分类主键 ID
     * @return 分类详情视图
     */
    @GetMapping("/{id}")
    @SaCheckPermission(value = ProductArchiveEnums.PERM_CRAFT_CATEGORY_QUERY, type = "admin")
    @Operation(summary = "查询工艺说明分类详情")
    public ResponseDTO<ProductCraftCategoryVO> queryDetail(@PathVariable Long id) {
        return ResponseDTO.ok(productCraftCategoryService.queryDetail(id));
    }

    /**
     * 新建工艺说明分类节点。
     *
     * <p>执行流程：步骤一 -> 校验防重、新建权与入参 -> 步骤二 -> 委托服务层建档并返回主键 ID。</p>
     *
     * @param input 新增请求参数
     * @return 新建分类雪花主键 ID
     */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = ProductArchiveEnums.PERM_CRAFT_CATEGORY_CREATE, type = "admin")
    @Operation(summary = "新建工艺说明分类")
    public ResponseDTO<Long> create(@Valid @RequestBody ProductCraftCategoryAddDTO input) {
        return ResponseDTO.ok(productCraftCategoryService.create(input));
    }

    /**
     * 编辑工艺说明分类节点。
     *
     * <p>执行流程：步骤一 -> 校验防重、编辑权与定位版本 -> 步骤二 -> 委托服务层差异更新。</p>
     *
     * @param input 编辑请求参数
     * @return 空成功响应
     */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = ProductArchiveEnums.PERM_CRAFT_CATEGORY_UPDATE, type = "admin")
    @Operation(summary = "编辑工艺说明分类")
    public ResponseDTO<Void> update(@Valid @RequestBody ProductCraftCategoryUpdateDTO input) {
        productCraftCategoryService.update(input);
        return ResponseDTO.ok();
    }

    /**
     * 同级上移或下移调整工艺说明分类排序。
     *
     * <p>执行流程：步骤一 -> 校验防重、排序权与入参 -> 步骤二 -> 委托服务层原子调整同级排序。</p>
     *
     * @param input 调序请求参数
     * @return 空成功响应
     */
    @PutMapping("/sort")
    @RepeatSubmit
    @SaCheckPermission(value = ProductArchiveEnums.PERM_CRAFT_CATEGORY_SORT, type = "admin")
    @Operation(summary = "调整工艺说明分类排序")
    public ResponseDTO<Void> updateSort(@Valid @RequestBody ProductCraftCategoryOrderMoveDTO input) {
        productCraftCategoryService.sort(input);
        return ResponseDTO.ok();
    }

    /**
     * 跨级子树移动工艺说明分类至目标上级。
     *
     * <p>执行流程：步骤一 -> 校验防重、移动权与入参 -> 步骤二 -> 委托服务层锁树防环移动至目标末尾。</p>
     *
     * @param input 移动请求参数
     * @return 空成功响应
     */
    @PutMapping("/move")
    @RepeatSubmit
    @SaCheckPermission(value = ProductArchiveEnums.PERM_CRAFT_CATEGORY_MOVE, type = "admin")
    @Operation(summary = "移动工艺说明分类")
    public ResponseDTO<Void> updateMove(@Valid @RequestBody ProductCraftCategoryActionDTO.Move input) {
        productCraftCategoryService.move(input);
        return ResponseDTO.ok();
    }

    /**
     * 单条逻辑删除工艺说明分类。
     *
     * <p>执行流程：步骤一 -> 校验防重、删除权与定位参数 -> 步骤二 -> 委托服务层锁检无子分类且无工艺说明后删除。</p>
     *
     * @param input 单条删除定位参数
     * @return 空成功响应
     */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = ProductArchiveEnums.PERM_CRAFT_CATEGORY_DELETE, type = "admin")
    @Operation(summary = "删除工艺说明分类")
    public ResponseDTO<Void> delete(@Valid @RequestBody ProductCraftCategoryActionDTO input) {
        productCraftCategoryService.delete(input);
        return ResponseDTO.ok();
    }

    /**
     * 分页查询指定工艺说明分类的受控变更摘要日志。
     *
     * <p>执行流程：步骤一 -> 校验工艺说明日志查询权 -> 步骤二 -> 委托服务层绑定业务类型 103 查询受控摘要。</p>
     *
     * @param id    分类主键 ID
     * @param query 日志分页筛选参数
     * @return 受控变更摘要日志分页结果
     */
    @GetMapping("/{id}/logs")
    @SaCheckPermission(value = ProductArchiveEnums.PERM_CRAFT_LOG_QUERY, type = "admin")
    @Operation(summary = "查询工艺说明分类变更记录")
    public ResponseDTO<PageResult<ProductCraftCategoryLogVO>> queryLogs(@PathVariable Long id,
                                                                        @Valid @ModelAttribute DataChangeLogQueryDTO query) {
        return ResponseDTO.ok(productCraftCategoryService.queryLogs(id, query));
    }
}
