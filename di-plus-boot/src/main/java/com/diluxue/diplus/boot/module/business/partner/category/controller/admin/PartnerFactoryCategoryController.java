package com.diluxue.diplus.boot.module.business.partner.category.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.vo.PartnerConfigurationVO;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.partner.category.domain.dto.PartnerFactoryCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.partner.category.domain.dto.PartnerFactoryCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.category.domain.vo.PartnerFactoryCategoryVO;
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
 * 加工厂分类管理端接口。
 *
 * <p>固定绑定 {@link PartnerArchiveEnum#FACTORY} 身份与 {@code partnerFactoryCategory} 字段资源，
 * 仅提供查询、配置、新建、编辑、删除、移动与同级调序能力（不提供分类 Excel 导入）。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "往来单位·加工厂分类")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/partner/factory/category")
public class PartnerFactoryCategoryController {

    private final PartnerCategoryService partnerCategoryService;
    private final PartnerArchiveService partnerArchiveService;

    /**
     * 读取加工厂分类入口生效配置。
     *
     * <p>执行流程：步骤一 -> 校验加工厂分类查询权 ->
     * 步骤二 -> 调用共用档案配置服务读取本树生效条件并返回。</p>
     *
     * @return 加工厂分类页面生效配置
     */
    @GetMapping("/configuration")
    @SaCheckPermission(value = "partner:factoryCategory:query", type = "admin")
    @Operation(summary = "查询加工厂分类配置")
    public ResponseDTO<PartnerConfigurationVO> queryConfiguration() {
        // 固定以加工厂分类树身份读取多语言等生效配置，不开放导入
        return ResponseDTO.ok(partnerArchiveService.queryConfiguration(PartnerArchiveEnum.FACTORY, true));
    }

    /**
     * 查询加工厂分类整棵有效分类树节点列表。
     *
     * <p>执行流程：步骤一 -> 校验加工厂分类查询权 ->
     * 步骤二 -> 调用分类服务返回静态绑定的加工厂分类视图列表。</p>
     *
     * @return 按展示顺序排列的加工厂分类列表
     */
    @GetMapping("/tree")
    @SaCheckPermission(value = "partner:factoryCategory:query", type = "admin")
    @Operation(summary = "查询加工厂分类树")
    public ResponseDTO<List<PartnerFactoryCategoryVO>> queryTree() {
        // 固定使用加工厂身份与 PartnerFactoryCategoryVO 防止跨树字段权限串用
        return ResponseDTO.ok(partnerCategoryService.queryTree(PartnerArchiveEnum.FACTORY, PartnerFactoryCategoryVO.class));
    }

    /**
     * 新建加工厂分类节点。
     *
     * <p>执行流程：步骤一 -> 校验新增权与输入参数 ->
     * 步骤二 -> 调用分类服务创建节点并返回生成主键。</p>
     *
     * @param input 加工厂分类新增参数
     * @return 新建分类主键 ID（经全局序列化输出为字符串）
     */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = "partner:factoryCategory:create", type = "admin")
    @Operation(summary = "新建加工厂分类")
    public ResponseDTO<Long> create(@Valid @RequestBody PartnerFactoryCategoryAddDTO input) {
        // 固定传入加工厂可信身份执行新建事务
        return ResponseDTO.ok(partnerCategoryService.create(PartnerArchiveEnum.FACTORY, input));
    }

    /**
     * 编辑加工厂分类节点属性。
     *
     * <p>执行流程：步骤一 -> 校验编辑权与定位参数 ->
     * 步骤二 -> 调用分类服务合并差异并保存后返回空成功响应。</p>
     *
     * @param input 加工厂分类编辑参数
     * @return 空成功响应
     */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = "partner:factoryCategory:update", type = "admin")
    @Operation(summary = "编辑加工厂分类")
    public ResponseDTO<Void> update(@Valid @RequestBody PartnerFactoryCategoryUpdateDTO input) {
        // 固定传入加工厂可信身份执行受控编辑
        partnerCategoryService.update(PartnerArchiveEnum.FACTORY, input);
        return ResponseDTO.ok();
    }

    /**
     * 删除加工厂分类节点。
     *
     * <p>执行流程：步骤一 -> 校验删除权与定位版本参数 ->
     * 步骤二 -> 调用分类服务核验无下级与无引用后逻辑删除。</p>
     *
     * @param input 仅含主键与版本的删除参数
     * @return 空成功响应
     */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = "partner:factoryCategory:delete", type = "admin")
    @Operation(summary = "删除加工厂分类")
    public ResponseDTO<Void> delete(@Valid @RequestBody PartnerFactoryCategoryUpdateDTO input) {
        // 固定传入加工厂可信身份执行安全删除
        partnerCategoryService.delete(PartnerArchiveEnum.FACTORY, input);
        return ResponseDTO.ok();
    }

    /**
     * 移动加工厂分类节点及其子树至目标上级。
     *
     * <p>执行流程：步骤一 -> 校验移动权与定位参数 ->
     * 步骤二 -> 调用分类服务执行防环校验与上级更新。</p>
     *
     * @param input 仅含主键、版本与目标上级的移动参数
     * @return 空成功响应
     */
    @PutMapping("/parent")
    @RepeatSubmit
    @SaCheckPermission(value = "partner:factoryCategory:move", type = "admin")
    @Operation(summary = "移动加工厂分类")
    public ResponseDTO<Void> updateCategory(@Valid @RequestBody PartnerFactoryCategoryUpdateDTO input) {
        // 固定传入加工厂可信身份执行子树移动
        partnerCategoryService.move(PartnerArchiveEnum.FACTORY, input);
        return ResponseDTO.ok();
    }

    /**
     * 调整加工厂分类同级顺序（上移或下移）。
     *
     * <p>执行流程：步骤一 -> 校验具备上移或下移任一操作权及入参定位 ->
     * 步骤二 -> 交由分类服务按具体方向精准复核权限并交换同级相邻项顺序。</p>
     *
     * @param input 当前项、相邻项定位与调序方向参数
     * @return 空成功响应
     */
    @PutMapping("/order")
    @RepeatSubmit
    @SaCheckPermission(value = {"partner:factoryCategory:up", "partner:factoryCategory:down"}, mode = SaMode.OR, type = "admin")
    @Operation(summary = "调整加工厂分类顺序")
    public ResponseDTO<Void> updateOrder(@Valid @RequestBody PartnerFactoryCategoryUpdateDTO input) {
        // 服务端内部会按 direction 精确复核上移或下移操作权
        partnerCategoryService.changeOrder(PartnerArchiveEnum.FACTORY, input);
        return ResponseDTO.ok();
    }
}
