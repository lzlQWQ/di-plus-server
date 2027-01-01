package com.diluxue.diplus.boot.module.business.personnel.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.personnel.domain.dto.EmployeeGradeDTO;
import com.diluxue.diplus.boot.module.business.personnel.domain.vo.EmployeeGradeExcelVO;
import com.diluxue.diplus.boot.module.business.personnel.domain.vo.EmployeeGradeVO;
import com.diluxue.diplus.boot.module.business.personnel.service.EmployeeGradeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 从业务员工打开职务等级关联，独立动作不允许修改原员工的等级文字、部门和工资。 */
@RestController
@RequiredArgsConstructor
@Tag(name = "业务员工职务等级")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/business/personnel/employees")
public class EmployeeGradeController {
    private final EmployeeGradeService service;

    /** 指定员工 -> 授权历史 -> 按变更版本倒序返回。 */
    @GetMapping("/{id}/grades")
    @SaCheckPermission(value = {"personnel:employee:query", "personnel:employee:gradeQuery", "personnel:grade:query"}, type = "admin")
    @Operation(summary = "查询员工职务等级及变更记录")
    public ResponseDTO<EmployeeGradeVO> query(@PathVariable @Positive Long id) {
        return ResponseDTO.ok(service.query(id));
    }

    /** 新关联或换档 -> 复核员工与来源版本 -> 留存快照。 */
    @PostMapping("/grades")
    @RepeatSubmit
    @SaCheckPermission(value = {"personnel:employee:query", "personnel:employee:update", "personnel:employee:gradeQuery",
            "personnel:employee:gradeAssign", "personnel:grade:query"}, type = "admin")
    @Operation(summary = "关联员工职务等级")
    public ResponseDTO<Void> createAssignment(@Valid @RequestBody EmployeeGradeDTO input) {
        service.assign(input);
        return ResponseDTO.ok();
    }

    /** 仅能解除当前关联，过往快照保留。 */
    @DeleteMapping("/grades")
    @RepeatSubmit
    @SaCheckPermission(value = {"personnel:employee:query", "personnel:employee:update", "personnel:employee:gradeQuery",
            "personnel:employee:gradeRelease", "personnel:grade:query"}, type = "admin")
    @Operation(summary = "解除员工职务等级")
    public ResponseDTO<Void> removeAssignment(@Valid @RequestBody EmployeeGradeDTO input) {
        service.release(input);
        return ResponseDTO.ok();
    }

    /** 原员工与全部历史来源核权通过后输出。金额字段另核职务等级薪资授权。 */
    @GetMapping("/{id}/grades/export")
    @SaCheckPermission(value = {"personnel:employee:query", "personnel:employee:gradeQuery",
            "personnel:employee:gradeExport", "personnel:grade:query"}, type = "admin")
    @Operation(summary = "导出员工职务等级变更记录")
    public void export(@PathVariable @Positive Long id, HttpServletResponse response) throws IOException {
        var sheet = service.export(id);
        ExcelUtil.exportExcelWithDynamicColumns(response, "员工职务等级变更记录.xlsx",
                EmployeeGradeExcelVO.class, sheet.rows(), sheet.keys(), List.of());
    }
}
