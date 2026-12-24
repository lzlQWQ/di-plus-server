package com.diluxue.diplus.boot.module.business.process.category.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.process.category.domain.dto.ProcessCategoryActionDTO;
import com.diluxue.diplus.boot.module.business.process.category.domain.dto.ProcessCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.process.category.domain.dto.ProcessCategoryMoveDTO;
import com.diluxue.diplus.boot.module.business.process.category.domain.dto.ProcessCategoryOrderMoveDTO;
import com.diluxue.diplus.boot.module.business.process.category.domain.dto.ProcessCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.process.category.domain.vo.ProcessCategoryLogVO;
import com.diluxue.diplus.boot.module.business.process.category.domain.vo.ProcessCategoryVO;
import com.diluxue.diplus.boot.module.business.process.category.service.ProcessCategoryService;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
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
 * 工序分类树管理端 RESTful 控制器。
 *
 * <p>固定基址 {@code /admin/process/category}，承载工序档案左侧无虚拟根分类树管理。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "工序档案·工序分类")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/process/category")
public class ProcessCategoryController {

    private final ProcessCategoryService processCategoryService;

    /**
     * 查询无虚拟根完整工序分类树（支持关键字定位）。
     *
     * <p>执行流程：步骤一 -> 校验分类查询权 -> 步骤二 -> 委托服务层返回多级树视图。</p>
     *
     * @param keyword 可选定位关键字
     * @return 顶级工序分类节点列表
     */
    @GetMapping("/tree")
    @SaCheckPermission(value = ProcessEnums.PERM_CATEGORY_QUERY, type = "admin")
    @Operation(summary = "查询工序分类树")
    public ResponseDTO<List<ProcessCategoryVO>> queryTree(@RequestParam(required = false) String keyword) {
        // 委托服务层返回无虚拟根多级树，并按权限解析关联名称
        return ResponseDTO.ok(processCategoryService.queryTree(keyword));
    }

    /**
     * 查询单条工序分类详情。
     *
     * <p>执行流程：步骤一 -> 校验分类查询权 -> 步骤二 -> 委托服务层读取分类详情并返回。</p>
     *
     * @param id 工序分类主键 ID
     * @return 工序分类详情视图
     */
    @GetMapping("/{id}")
    @SaCheckPermission(value = ProcessEnums.PERM_CATEGORY_QUERY, type = "admin")
    @Operation(summary = "查询工序分类详情")
    public ResponseDTO<ProcessCategoryVO> queryDetail(@PathVariable Long id) {
        // 委托服务层按主键返回受控详情视图
        return ResponseDTO.ok(processCategoryService.queryDetail(id));
    }

    /**
     * 新建工序分类节点。
     *
     * <p>执行流程：步骤一 -> 校验防重、新建权与入参 -> 步骤二 -> 委托服务层建档并返回雪花主键 ID。</p>
     *
     * @param input 工序分类新增参数
     * @return 新建分类主键 ID
     */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = ProcessEnums.PERM_CATEGORY_CREATE, type = "admin")
    @Operation(summary = "新建工序分类")
    public ResponseDTO<Long> create(@Valid @RequestBody ProcessCategoryAddDTO input) {
        // 委托服务层执行自动发 PC 码、款号全局独占核验与入库
        return ResponseDTO.ok(processCategoryService.create(input));
    }

    /**
     * 编辑工序分类节点。
     *
     * <p>执行流程：步骤一 -> 校验防重、编辑权与定位版本 -> 步骤二 -> 委托服务层合并差异并更新。</p>
     *
     * @param input 工序分类编辑参数
     * @return 空成功响应
     */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = ProcessEnums.PERM_CATEGORY_UPDATE, type = "admin")
    @Operation(summary = "编辑工序分类")
    public ResponseDTO<Void> update(@Valid @RequestBody ProcessCategoryUpdateDTO input) {
        // 委托服务层锁行合并受控差异字段并保护历史不可见/停用关联
        processCategoryService.update(input);
        return ResponseDTO.ok();
    }

    /**
     * 同级上移或下移调整工序分类排序。
     *
     * <p>执行流程：步骤一 -> 校验防重、排序权与入参 -> 步骤二 -> 委托服务层校验 sortOrder 改权并原子重排。</p>
     *
     * @param input 同级调序请求参数
     * @return 空成功响应
     */
    @PutMapping("/move-order")
    @RepeatSubmit
    @SaCheckPermission(value = ProcessEnums.PERM_CATEGORY_SORT, type = "admin")
    @Operation(summary = "调整工序分类排序")
    public ResponseDTO<Void> updateOrder(@Valid @RequestBody ProcessCategoryOrderMoveDTO input) {
        // 委托服务层锁同级节点交换并处理撞号最小连续行段重排
        processCategoryService.moveOrder(input);
        return ResponseDTO.ok();
    }

    /**
     * 跨级子树移动工序分类至目标上级。
     *
     * <p>执行流程：步骤一 -> 校验防重、移动权与入参 -> 步骤二 -> 委托服务层锁树防环移动至目标上级末尾。</p>
     *
     * @param input 移动请求参数
     * @return 空成功响应
     */
    @PutMapping("/move")
    @RepeatSubmit
    @SaCheckPermission(value = ProcessEnums.PERM_CATEGORY_MOVE, type = "admin")
    @Operation(summary = "移动工序分类")
    public ResponseDTO<Void> updateParent(@Valid @RequestBody ProcessCategoryMoveDTO input) {
        // 委托服务层校验 parentId 修改权、防成环并置于目标上级末尾
        processCategoryService.move(input);
        return ResponseDTO.ok();
    }

    /**
     * 单条逻辑删除工序分类。
     *
     * <p>执行流程：步骤一 -> 校验防重、删除权与定位参数 -> 步骤二 -> 委托服务层核验无子分类与无归属工序后删除。</p>
     *
     * @param input 单条删除定位参数
     * @return 空成功响应
     */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = ProcessEnums.PERM_CATEGORY_DELETE, type = "admin")
    @Operation(summary = "删除工序分类")
    public ResponseDTO<Void> delete(@Valid @RequestBody ProcessCategoryActionDTO input) {
        // 委托服务层锁内核验无子分类且无工序引用后逻辑删除
        processCategoryService.delete(input);
        return ResponseDTO.ok();
    }

    /**
     * 分页查询指定工序分类的受控变更摘要日志。
     *
     * <p>执行流程：步骤一 -> 校验工序日志查询权 -> 步骤二 -> 委托服务层强制绑定业务类型 402 查询受控摘要。</p>
     *
     * @param id    工序分类主键 ID
     * @param query 日志分页筛选参数
     * @return 受控变更摘要日志分页结果
     */
    @GetMapping("/{id}/logs")
    @SaCheckPermission(value = ProcessEnums.PERM_OPERATION_LOG_QUERY, type = "admin")
    @Operation(summary = "查询工序分类变更记录")
    public ResponseDTO<PageResult<ProcessCategoryLogVO>> queryLogs(@PathVariable Long id,
                                                                   @Valid @ModelAttribute DataChangeLogQueryDTO query) {
        // 委托服务层绑定业务类型 402 与路径主键返回安全变更摘要
        return ResponseDTO.ok(processCategoryService.queryLogs(id, query));
    }
}
