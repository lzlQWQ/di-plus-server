package com.diluxue.diplus.boot.module.business.personnel.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.personnel.domain.dto.CapacityAddDTO;
import com.diluxue.diplus.boot.module.business.personnel.domain.dto.CapacityPlanDTO;
import com.diluxue.diplus.boot.module.business.personnel.domain.dto.CapacityUpdateDTO;
import com.diluxue.diplus.boot.module.business.personnel.domain.dto.query.CapacityQueryDTO;
import com.diluxue.diplus.boot.module.business.personnel.domain.vo.CapacityVO;
import com.diluxue.diplus.boot.module.business.personnel.domain.vo.CapacityPlanVO;
import com.diluxue.diplus.boot.module.business.personnel.service.PersonnelService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 班组日人力管理入口。 */
@RestController
@RequiredArgsConstructor
@Tag(name = "班组日人力")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/business/personnel/capacities")
public class CapacityController {
    private final PersonnelService service;

    /** 读取当前班组标准与已有日期，只供勾选预览。 */
    @GetMapping("/standards")
    @SaCheckPermission(value = {"personnel:capacity:query", "personnel:capacity:update",
            "personnel:capacity:applyStandards", "personnel:team:query"}, type = "admin")
    @Operation(summary = "预览班组标准工时与日人力差异")
    public ResponseDTO<List<CapacityPlanVO>> previewStandards(@Valid @ModelAttribute CapacityPlanDTO input) {
        // 不触发实际写入。
        return ResponseDTO.ok(service.previewPlan(input, false));
    }

    /** 按主键和版本校验所选日期并应用当前班组标准。 */
    @PutMapping("/standards")
    @RepeatSubmit
    @SaCheckPermission(value = {"personnel:capacity:query", "personnel:capacity:update",
            "personnel:capacity:applyStandards", "personnel:team:query"}, type = "admin")
    @Operation(summary = "应用所选日期的班组标准工时")
    public ResponseDTO<Integer> executeApplyStandards(@Valid @RequestBody CapacityPlanDTO.Apply input) {
        // 返回实际变更天数。
        return ResponseDTO.ok(service.applyStandards(input));
    }

    /** 分页条件校验 -> 应用字段和部门范围 -> 返回同条件总数。 */
    @GetMapping("/page")
    @SaCheckPermission(value = "personnel:capacity:query", type = "admin")
    @Operation(summary = "分页查询班组日人力")
    public ResponseDTO<PageResult<CapacityVO>> queryPage(@Valid @ModelAttribute CapacityQueryDTO query) {
        // 在领域侧完成授权投影。
        return ResponseDTO.ok(service.queryCapacityPage(query));
    }

    /** 校验查询权 -> 按权限读取单条记录，范围外拒绝。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = "personnel:capacity:query", type = "admin")
    @Operation(summary = "查询班组日人力详情")
    public ResponseDTO<CapacityVO> queryDetail(@PathVariable Long id) {
        // 与分页复用领域侧授权。
        return ResponseDTO.ok(service.queryCapacity(id));
    }

    /** 校验新增权 -> 提交主档与动态字段 -> 返回新主键。 */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"personnel:capacity:query", "personnel:capacity:add"}, type = "admin")
    @Operation(summary = "新增班组日人力")
    public ResponseDTO<String> create(@Valid @RequestBody CapacityAddDTO input) {
        // 业务失败由全局异常处理接管。
        return ResponseDTO.ok(service.createCapacity(input));
    }

    /** 校验修改权 -> 按版本合并授权提交项，冲突拒绝。 */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"personnel:capacity:query", "personnel:capacity:update"}, type = "admin")
    @Operation(summary = "修改班组日人力")
    public ResponseDTO<Void> update(@Valid @RequestBody CapacityUpdateDTO input) {
        // 仅在更新事务成功时确认。
        service.updateCapacity(input);
        return ResponseDTO.ok();
    }
}
