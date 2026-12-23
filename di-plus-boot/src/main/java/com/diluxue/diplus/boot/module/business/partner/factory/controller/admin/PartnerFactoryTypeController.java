package com.diluxue.diplus.boot.module.business.partner.factory.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryTypeAddDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryTypeUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.vo.PartnerFactoryTypeVO;
import com.diluxue.diplus.boot.module.business.partner.factory.service.PartnerFactoryTypeService;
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
 * 加工厂专管加工类型管理端接口。
 *
 * <p>仅开放于加工厂档案入口，固定操作专管字典目录 {@code partner_factory_type}，
 * 与通用字典入口完全隔离，且不接收调用方指定字典目录或分类身份。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "往来单位·加工类型")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/partner/factory/type")
public class PartnerFactoryTypeController {

    private final PartnerFactoryTypeService partnerFactoryTypeService;

    /**
     * 查询全部有效加工类型有序列表。
     *
     * <p>执行流程：步骤一 -> 校验加工类型查询权限 ->
     * 步骤二 -> 调用加工类型服务查询专管目录有效项并返回。</p>
     *
     * @return 有序加工类型展示列表
     */
    @GetMapping("/list")
    @SaCheckPermission(value = "partner:factoryType:query", type = "admin")
    @Operation(summary = "查询加工类型列表")
    public ResponseDTO<List<PartnerFactoryTypeVO>> queryList() {
        // 固定从专管字典目录读取并按字段权限输出
        return ResponseDTO.ok(partnerFactoryTypeService.queryList());
    }

    /**
     * 新增加工类型项。
     *
     * <p>执行流程：步骤一 -> 校验新增权与入参 ->
     * 步骤二 -> 委托服务写入专管字典目录并返回新主键。</p>
     *
     * @param input 加工类型新增参数
     * @return 新建加工类型主键 ID
     */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = "partner:factoryType:create", type = "admin")
    @Operation(summary = "新增加工类型")
    public ResponseDTO<Long> create(@Valid @RequestBody PartnerFactoryTypeAddDTO input) {
        // 固定写入专管字典目录，返回生成的主键 ID
        return ResponseDTO.ok(partnerFactoryTypeService.create(input));
    }

    /**
     * 编辑加工类型项（需提交可见字段原值进行并发核对）。
     *
     * <p>执行流程：步骤一 -> 校验编辑权与定位参数 ->
     * 步骤二 -> 委托服务锁行比对原值并保存变更后返回空成功响应。</p>
     *
     * @param input 加工类型编辑参数
     * @return 空成功响应
     */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = "partner:factoryType:update", type = "admin")
    @Operation(summary = "编辑加工类型")
    public ResponseDTO<Void> update(@Valid @RequestBody PartnerFactoryTypeUpdateDTO input) {
        // 服务层锁行比对可见原值并合并有修改权的差异字段
        partnerFactoryTypeService.update(input);
        return ResponseDTO.ok();
    }

    /**
     * 删除无有效加工厂引用的加工类型项（需提交可见字段原值进行并发核对）。
     *
     * <p>执行流程：步骤一 -> 校验删除权与定位参数 ->
     * 步骤二 -> 委托服务锁行比对原值并核验无引用后逻辑删除。</p>
     *
     * @param input 仅含主键与可见原值的删除参数
     * @return 空成功响应
     */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = "partner:factoryType:delete", type = "admin")
    @Operation(summary = "删除加工类型")
    public ResponseDTO<Void> delete(@Valid @RequestBody PartnerFactoryTypeUpdateDTO input) {
        // 服务层锁行比对可见原值并检查全部有效加工厂引用
        partnerFactoryTypeService.delete(input);
        return ResponseDTO.ok();
    }
}
