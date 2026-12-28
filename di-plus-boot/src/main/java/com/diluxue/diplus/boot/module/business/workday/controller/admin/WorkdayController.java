package com.diluxue.diplus.boot.module.business.workday.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.workday.domain.dto.WorkdayDTO;
import com.diluxue.diplus.boot.module.business.workday.domain.vo.WorkdayExcelVO;
import com.diluxue.diplus.boot.module.business.workday.domain.vo.WorkdayVO;
import com.diluxue.diplus.boot.module.business.workday.service.WorkdayService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 自然月查询和工作周配置。当前操作不自动改写已保存的业务排期。
 * @author Codex
 * @since 2026/12/28
 */
@RestController
@RequestMapping("/admin/workday")
@RequiredArgsConstructor
@SaCheckLogin(type = "admin")
@Tag(name = "年月周工作日历")
@OperateLog(recordResponseData = false)
public class WorkdayController {
    private final WorkdayService service;

    /** 验证月份 -> 查询当月的自然日和已授权配置。 */
    @GetMapping
    @SaCheckPermission(value = "basic:workday:query", type = "admin")
    @Operation(summary = "查询年月周工作日历")
    public ResponseDTO<List<WorkdayVO>> queryMonth(@Valid @ModelAttribute WorkdayDTO query) {
        return ResponseDTO.ok(service.query(query));
    }

    /** 验证生成方案 -> 保留已有例外 -> 返回生成天数。 */
    @PostMapping("/generations")
    @RepeatSubmit
    @SaCheckPermission(value = {"basic:workday:query", "basic:workday:generate"}, type = "admin")
    @Operation(summary = "生成当月缺失的日期配置")
    public ResponseDTO<Integer> generate(@Valid @RequestBody WorkdayDTO.Generate input) {
        return ResponseDTO.ok(service.generate(input));
    }

    /** 校验日期版本 -> 同事务修改所选工作日规则，冲突全部回滚。 */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"basic:workday:query", "basic:workday:update"}, type = "admin")
    @Operation(summary = "调整工作日及放假安排")
    public ResponseDTO<Integer> update(@Valid @RequestBody WorkdayDTO.Update input) {
        return ResponseDTO.ok(service.update(input));
    }

    /** 验证天数 -> 计算首尾可工作日期，不产生真实排产。 */
    @GetMapping("/estimates")
    @SaCheckPermission(value = "basic:workday:query", type = "admin")
    @Operation(summary = "按工作日试算起止日期")
    public ResponseDTO<WorkdayService.Period> queryEstimate(@Valid @ModelAttribute WorkdayDTO.Estimate input) {
        return ResponseDTO.ok(service.plan(input.startDate(), List.of(input.days())).getFirst());
    }

    /** 校验月份 -> 按当前筛选投影授权日期及扩展值 -> 写出 Excel。 */
    @GetMapping("/exports")
    @SaCheckPermission(value = {"basic:workday:query", "basic:workday:export"}, type = "admin")
    @Operation(summary = "按筛选导出工作日历")
    public void export(@Valid @ModelAttribute WorkdayDTO query, HttpServletResponse response) throws IOException {
        var data = service.exportRows(query);
        ExcelUtil.exportExcelWithDynamicColumns(response, "年月周工作日历.xlsx", WorkdayExcelVO.class,
                data.rows(), data.columns());
    }
}
