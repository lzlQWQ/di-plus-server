package com.diluxue.diplus.boot.module.business.partner.category.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.vo.PartnerConfigurationVO;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.partner.category.domain.dto.PartnerSupplierCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.partner.category.domain.dto.PartnerSupplierCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.category.domain.vo.PartnerSupplierCategoryVO;
import com.diluxue.diplus.boot.module.business.partner.category.service.PartnerCategoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 供应商分类管理端接口。
 *
 * <p>固定绑定 {@link PartnerArchiveEnum#SUPPLIER} 身份与 {@code partnerSupplierCategory} 字段资源，
 * 仅提供查询、配置、新建、编辑、删除、移动与同级调序能力（不提供分类 Excel 导入）。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "往来单位·供应商分类")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/partner/supplier/category")
public class PartnerSupplierCategoryController {

    private final PartnerCategoryService partnerCategoryService;
    private final PartnerArchiveService partnerArchiveService;

    /**
     * 读取供应商分类入口生效配置。
     *
     * <p>执行流程：步骤一 -> 校验供应商分类查询权 ->
     * 步骤二 -> 调用共用档案配置服务读取本树生效条件并返回。</p>
     *
     * @return 供应商分类页面生效配置
     */
    @GetMapping("/configuration")
    @SaCheckPermission(value = "partner:supplierCategory:query", type = "admin")
    @Operation(summary = "查询供应商分类配置")
    public ResponseDTO<PartnerConfigurationVO> queryConfiguration() {
        // 固定以供应商分类树身份读取多语言等生效配置，不开放导入
        return ResponseDTO.ok(partnerArchiveService.queryConfiguration(PartnerArchiveEnum.SUPPLIER, true));
    }

    /**
     * 查询供应商分类整棵有效分类树节点列表。
     *
     * <p>执行流程：步骤一 -> 校验供应商分类查询权 ->
     * 步骤二 -> 调用分类服务返回静态绑定的供应商分类视图列表。</p>
     *
     * @return 按展示顺序排列的供应商分类列表
     */
    @GetMapping("/tree")
    @SaCheckPermission(value = "partner:supplierCategory:query", type = "admin")
    @Operation(summary = "查询供应商分类树")
    public ResponseDTO<List<PartnerSupplierCategoryVO>> queryTree() {
        // 固定使用供应商身份与 PartnerSupplierCategoryVO 防止跨树字段权限串用
        return ResponseDTO.ok(partnerCategoryService.queryTree(PartnerArchiveEnum.SUPPLIER, PartnerSupplierCategoryVO.class));
    }

    /**
     * 新建供应商分类节点。
     *
     * <p>执行流程：步骤一 -> 校验新增权与输入参数 ->
     * 步骤二 -> 调用分类服务创建节点并返回生成主键。</p>
     *
     * @param input 供应商分类新增参数
     * @return 新建分类主键 ID（经全局序列化输出为字符串）
     */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = "partner:supplierCategory:create", type = "admin")
    @Operation(summary = "新建供应商分类")
    public ResponseDTO<Long> create(@Valid @RequestBody PartnerSupplierCategoryAddDTO input) {
        // 固定传入供应商可信身份执行新建事务
        return ResponseDTO.ok(partnerCategoryService.create(PartnerArchiveEnum.SUPPLIER, input));
    }

    /**
     * 编辑供应商分类节点属性。
     *
     * <p>执行流程：步骤一 -> 校验编辑权与定位参数 ->
     * 步骤二 -> 调用分类服务合并差异并保存后返回空成功响应。</p>
     *
     * @param input 供应商分类编辑参数
     * @return 空成功响应
     */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = "partner:supplierCategory:update", type = "admin")
    @Operation(summary = "编辑供应商分类")
    public ResponseDTO<Void> update(@Valid @RequestBody PartnerSupplierCategoryUpdateDTO input) {
        // 固定传入供应商可信身份执行受控编辑
        partnerCategoryService.update(PartnerArchiveEnum.SUPPLIER, input);
        return ResponseDTO.ok();
    }

    /**
     * 删除供应商分类节点。
     *
     * <p>执行流程：步骤一 -> 校验删除权与定位版本参数 ->
     * 步骤二 -> 调用分类服务核验无下级与无引用后逻辑删除。</p>
     *
     * @param input 仅含主键与版本的删除参数
     * @return 空成功响应
     */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = "partner:supplierCategory:delete", type = "admin")
    @Operation(summary = "删除供应商分类")
    public ResponseDTO<Void> delete(@Valid @RequestBody PartnerSupplierCategoryUpdateDTO input) {
        // 固定传入供应商可信身份执行安全删除
        partnerCategoryService.delete(PartnerArchiveEnum.SUPPLIER, input);
        return ResponseDTO.ok();
    }

    /**
     * 移动供应商分类节点及其子树至目标上级。
     *
     * <p>执行流程：步骤一 -> 校验移动权与定位参数 ->
     * 步骤二 -> 调用分类服务执行防环校验与上级更新。</p>
     *
     * @param input 仅含主键、版本与目标上级的移动参数
     * @return 空成功响应
     */
    @PutMapping("/parent")
    @RepeatSubmit
    @SaCheckPermission(value = "partner:supplierCategory:move", type = "admin")
    @Operation(summary = "移动供应商分类")
    public ResponseDTO<Void> updateCategory(@Valid @RequestBody PartnerSupplierCategoryUpdateDTO input) {
        // 固定传入供应商可信身份执行子树移动
        partnerCategoryService.move(PartnerArchiveEnum.SUPPLIER, input);
        return ResponseDTO.ok();
    }

    /**
     * 调整供应商分类同级顺序（上移或下移）。
     *
     * <p>执行流程：步骤一 -> 校验具备上移或下移任一操作权及入参定位 ->
     * 步骤二 -> 交由分类服务按具体方向精准复核权限并交换同级相邻项顺序。</p>
     *
     * @param input 当前项、相邻项定位与调序方向参数
     * @return 空成功响应
     */
    @PutMapping("/order")
    @RepeatSubmit
    @SaCheckPermission(value = {"partner:supplierCategory:up", "partner:supplierCategory:down"}, mode = SaMode.OR, type = "admin")
    @Operation(summary = "调整供应商分类顺序")
    public ResponseDTO<Void> updateOrder(@Valid @RequestBody PartnerSupplierCategoryUpdateDTO input) {
        // 服务端内部会按 direction 精确复核上移或下移操作权
        partnerCategoryService.changeOrder(PartnerArchiveEnum.SUPPLIER, input);
        return ResponseDTO.ok();
    }
}
