package com.diluxue.diplus.boot.module.business.basic.contract.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.dto.BasicCapacityAddDTO;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.dto.BasicCapacityQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.dto.BasicCapacityUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.vo.BasicCapacityVO;
import com.diluxue.diplus.boot.module.business.basic.contract.service.BasicCapacityService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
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

/** 工厂产能计划业务接口。 */
@RestController
@RequiredArgsConstructor
@Tag(name = "基础档案·工厂产能计划")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/basic/capacity")
public class BasicCapacityController {
    private final BasicCapacityService service;

    /** 分页查询工厂产能计划。校验权限及输入 -> 领域服务复核 -> 返回授权结果。 */
    @GetMapping("/page")
    @SaCheckPermission(value = {"basic:capacity:query"}, type = "admin")
    @Operation(summary = "分页查询工厂产能计划")
    public ResponseDTO<PageResult<BasicCapacityVO>> queryPage(@Valid @ModelAttribute BasicCapacityQueryDTO query) {
        // 来源范围和业务状态由服务复核。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /** 查看工厂产能计划。校验权限及输入 -> 领域服务复核 -> 返回授权结果。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = {"basic:capacity:query"}, type = "admin")
    @Operation(summary = "查看工厂产能计划")
    public ResponseDTO<BasicCapacityVO> queryDetail(@PathVariable Long id) {
        // 来源范围和业务状态由服务复核。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /** 新增工厂产能计划。校验权限及输入 -> 领域服务复核 -> 返回授权结果。 */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"basic:capacity:query", "basic:capacity:add"}, type = "admin")
    @Operation(summary = "新增工厂产能计划")
    public ResponseDTO<String> create(@Valid @RequestBody BasicCapacityAddDTO input) {
        // 来源范围和业务状态由服务复核。
        return ResponseDTO.ok(service.create(input));
    }

    /** 修改工厂产能计划。校验权限及输入 -> 领域服务复核 -> 返回授权结果。 */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"basic:capacity:query", "basic:capacity:update"}, type = "admin")
    @Operation(summary = "修改工厂产能计划")
    public ResponseDTO<Void> update(@Valid @RequestBody BasicCapacityUpdateDTO input) {
        // 来源范围和业务状态由服务复核。
        service.update(input);
        return ResponseDTO.ok();
    }

    /** 分期生成工厂产能计划。校验权限及输入 -> 领域服务复核 -> 返回授权结果。 */
    @PostMapping("/periods")
    @RepeatSubmit
    @SaCheckPermission(value = {"basic:capacity:query", "basic:capacity:add", "basic:capacity:generate"}, type = "admin")
    @Operation(summary = "分期生成工厂产能计划")
    public ResponseDTO<List<String>> generate(@Valid @RequestBody BasicCapacityAddDTO input, @RequestParam @Min(2) @Max(24) int months) {
        // 来源范围和业务状态由服务复核。
        return ResponseDTO.ok(service.generate(input, months));
    }
}
