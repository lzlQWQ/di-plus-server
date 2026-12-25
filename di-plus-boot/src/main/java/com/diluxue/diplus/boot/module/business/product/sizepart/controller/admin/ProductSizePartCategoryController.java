package com.diluxue.diplus.boot.module.business.product.sizepart.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto.ProductSizePartCategoryActionDTO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto.ProductSizePartCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto.ProductSizePartCategoryOrderMoveDTO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto.ProductSizePartCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo.ProductSizePartCategoryLogVO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo.ProductSizePartCategoryVO;
import com.diluxue.diplus.boot.module.business.product.sizepart.service.ProductSizePartCategoryService;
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
 * 尺寸部位分类树管理端 RESTful 控制器。
 *
 * <p>固定基址 {@code /admin/product/size-part-category}，承载尺寸部位档案左侧分类树维护。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "产品档案·尺寸部位分类")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/product/size-part-category")
public class ProductSizePartCategoryController {

    private final ProductSizePartCategoryService productSizePartCategoryService;

    /**
     * 查询无虚拟根完整尺寸部位分类树（支持关键字定位）。
     *
     * <p>执行流程：步骤一 -> 校验分类查询权 -> 步骤二 -> 委托服务层返回多级分类树。</p>
     *
     * @param keyword 可选定位关键字
     * @return 顶级分类节点列表
     */
    @GetMapping("/tree")
    @SaCheckPermission(value = ProductArchiveEnums.PERM_SIZE_PART_CATEGORY_QUERY, type = "admin")
    @Operation(summary = "查询尺寸部位分类树")
    public ResponseDTO<List<ProductSizePartCategoryVO>> queryTree(@RequestParam(required = false) String keyword) {
        return ResponseDTO.ok(productSizePartCategoryService.queryTree(keyword));
    }

    /**
     * 查询单条尺寸部位分类详情。
     *
     * <p>执行流程：步骤一 -> 校验分类查询权 -> 步骤二 -> 委托服务层读取详情并返回。</p>
     *
     * @param id 分类主键 ID
     * @return 分类详情视图
     */
    @GetMapping("/{id}")
    @SaCheckPermission(value = ProductArchiveEnums.PERM_SIZE_PART_CATEGORY_QUERY, type = "admin")
    @Operation(summary = "查询尺寸部位分类详情")
    public ResponseDTO<ProductSizePartCategoryVO> queryDetail(@PathVariable Long id) {
        return ResponseDTO.ok(productSizePartCategoryService.queryDetail(id));
    }

    /**
     * 新建尺寸部位分类。
     *
     * <p>执行流程：步骤一 -> 校验防重、新建权与入参 -> 步骤二 -> 委托服务层建档并返回主键 ID。</p>
     *
     * @param input 新增请求参数
     * @return 新建分类雪花主键 ID
     */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = ProductArchiveEnums.PERM_SIZE_PART_CATEGORY_CREATE, type = "admin")
    @Operation(summary = "新建尺寸部位分类")
    public ResponseDTO<Long> create(@Valid @RequestBody ProductSizePartCategoryAddDTO input) {
        return ResponseDTO.ok(productSizePartCategoryService.create(input));
    }

    /**
     * 编辑尺寸部位分类（含更换/清空尺码组 D01 权限校验与级联清空）。
     *
     * <p>执行流程：步骤一 -> 校验防重、编辑权与定位版本 -> 步骤二 -> 委托服务层差异更新。</p>
     *
     * @param input 编辑请求参数
     * @return 空成功响应
     */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = ProductArchiveEnums.PERM_SIZE_PART_CATEGORY_UPDATE, type = "admin")
    @Operation(summary = "编辑尺寸部位分类")
    public ResponseDTO<Void> update(@Valid @RequestBody ProductSizePartCategoryUpdateDTO input) {
        productSizePartCategoryService.update(input);
        return ResponseDTO.ok();
    }

    /**
     * 同级上移或下移调整尺寸部位分类排序。
     *
     * <p>执行流程：步骤一 -> 校验防重、排序权与入参 -> 步骤二 -> 委托服务层原子调整同级排序。</p>
     *
     * @param input 调序请求参数
     * @return 空成功响应
     */
    @PutMapping("/sort")
    @RepeatSubmit
    @SaCheckPermission(value = ProductArchiveEnums.PERM_SIZE_PART_CATEGORY_SORT, type = "admin")
    @Operation(summary = "调整尺寸部位分类排序")
    public ResponseDTO<Void> updateSort(@Valid @RequestBody ProductSizePartCategoryOrderMoveDTO input) {
        productSizePartCategoryService.sort(input);
        return ResponseDTO.ok();
    }

    /**
     * 跨级子树移动尺寸部位分类至目标上级。
     *
     * <p>执行流程：步骤一 -> 校验防重、移动权与入参 -> 步骤二 -> 委托服务层锁树防环移动至目标末尾。</p>
     *
     * @param input 移动请求参数
     * @return 空成功响应
     */
    @PutMapping("/move")
    @RepeatSubmit
    @SaCheckPermission(value = ProductArchiveEnums.PERM_SIZE_PART_CATEGORY_MOVE, type = "admin")
    @Operation(summary = "移动尺寸部位分类")
    public ResponseDTO<Void> updateMove(@Valid @RequestBody ProductSizePartCategoryActionDTO.Move input) {
        productSizePartCategoryService.move(input);
        return ResponseDTO.ok();
    }

    /**
     * 单条逻辑删除尺寸部位分类。
     *
     * <p>执行流程：步骤一 -> 校验防重、删除权与定位参数 -> 步骤二 -> 委托服务层锁检无子分类且无尺寸部位后删除。</p>
     *
     * @param input 单条删除定位参数
     * @return 空成功响应
     */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = ProductArchiveEnums.PERM_SIZE_PART_CATEGORY_DELETE, type = "admin")
    @Operation(summary = "删除尺寸部位分类")
    public ResponseDTO<Void> delete(@Valid @RequestBody ProductSizePartCategoryActionDTO input) {
        productSizePartCategoryService.delete(input);
        return ResponseDTO.ok();
    }

    /**
     * 分页查询指定尺寸部位分类的受控变更摘要日志。
     *
     * <p>执行流程：步骤一 -> 校验尺寸部位日志查询权 -> 步骤二 -> 委托服务层绑定业务类型 105 查询受控摘要。</p>
     *
     * @param id    分类主键 ID
     * @param query 日志分页筛选参数
     * @return 受控变更摘要日志分页结果
     */
    @GetMapping("/{id}/logs")
    @SaCheckPermission(value = ProductArchiveEnums.PERM_SIZE_PART_LOG_QUERY, type = "admin")
    @Operation(summary = "查询尺寸部位分类变更记录")
    public ResponseDTO<PageResult<ProductSizePartCategoryLogVO>> queryLogs(@PathVariable Long id,
                                                                           @Valid @ModelAttribute DataChangeLogQueryDTO query) {
        return ResponseDTO.ok(productSizePartCategoryService.queryLogs(id, query));
    }
}
