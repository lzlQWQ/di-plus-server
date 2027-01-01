package com.diluxue.diplus.boot.module.business.personnel.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.personnel.domain.dto.EmployeeSkillDTO;
import com.diluxue.diplus.boot.module.business.personnel.domain.vo.EmployeeSkillExcelVO;
import com.diluxue.diplus.boot.module.business.personnel.domain.vo.EmployeeSkillVO;
import com.diluxue.diplus.boot.module.business.personnel.service.EmployeeSkillService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** 已建档员工的工序技能。每条路由单独授权，应用还需获准对应员工和工序来源。 */
@RestController
@RequiredArgsConstructor
@Tag(name = "业务员工工序技能")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/business/personnel/employees")
public class EmployeeSkillController {

    private final EmployeeSkillService service;
    private final PageWorkbook workbook;

    /** 仅查询一名已授权员工，返回稳定行号与版本。 */
    @GetMapping("/{id}/operation-skills")
    @SaCheckPermission(value = {"personnel:employee:query", "personnel:employee:skillQuery", "process:operation:query"}, type = "admin")
    @Operation(summary = "查询业务员工工序技能")
    public ResponseDTO<EmployeeSkillVO> queryDetail(@PathVariable @Positive Long id) {
        return ResponseDTO.ok(service.query(id));
    }

    /** 只提供可新增且本员工未登记的工序选项。 */
    @GetMapping("/{id}/operation-skills/options")
    @SaCheckPermission(value = {"personnel:employee:query", "personnel:employee:update", "personnel:employee:skillQuery",
            "personnel:employee:skillAdd", "process:operation:query"}, type = "admin")
    @Operation(summary = "选择业务员工可评定工序")
    public ResponseDTO<List<SelectOptionVO>> queryOptions(@PathVariable @Positive Long id,
            @RequestParam(required = false) @Size(max = 100) String keyword) {
        return ResponseDTO.ok(service.options(id, keyword));
    }

    /** 只接收新关系，不接受调用方指定行主键。 */
    @PostMapping("/operation-skills")
    @RepeatSubmit
    @SaCheckPermission(value = {"personnel:employee:query", "personnel:employee:update", "personnel:employee:skillQuery",
            "personnel:employee:skillAdd", "process:operation:query"}, type = "admin")
    @Operation(summary = "登记业务员工工序技能")
    public ResponseDTO<Void> addSkills(@Valid @RequestBody EmployeeSkillDTO input) {
        service.save(input.getEmployeeId(), input, true);
        return ResponseDTO.ok();
    }

    /** 只修改已保存行，不支持新增、移除或换绑工序。 */
    @PutMapping("/operation-skills")
    @RepeatSubmit
    @SaCheckPermission(value = {"personnel:employee:query", "personnel:employee:update", "personnel:employee:skillQuery",
            "personnel:employee:skillUpdate", "process:operation:query"}, type = "admin")
    @Operation(summary = "修改业务员工工序技能")
    public ResponseDTO<Void> updateSkills(@Valid @RequestBody EmployeeSkillDTO input) {
        service.save(input.getEmployeeId(), input, false);
        return ResponseDTO.ok();
    }

    /** 移除单项评定，零分应走新增或修改。 */
    @DeleteMapping("/operation-skills")
    @RepeatSubmit
    @SaCheckPermission(value = {"personnel:employee:query", "personnel:employee:update", "personnel:employee:skillQuery",
            "personnel:employee:skillDelete", "process:operation:query"}, type = "admin")
    @Operation(summary = "移除业务员工工序技能")
    public ResponseDTO<Void> removeSkill(@Valid @RequestBody EmployeeSkillDTO.Removal input) {
        service.remove(input.getEmployeeId(), input.getRowId(), input);
        return ResponseDTO.ok();
    }

    /** 普通清单含当前可见的分项和明细扩展列。 */
    @GetMapping("/{id}/operation-skills/export")
    @SaCheckPermission(value = {"personnel:employee:query", "personnel:employee:skillQuery",
            "personnel:employee:export", "process:operation:query"}, type = "admin")
    @Operation(summary = "导出业务员工工序技能")
    public void exportSkills(@PathVariable @Positive Long id, HttpServletResponse response) throws IOException {
        // 服务负责转换工序、等级与公司动态值。
        var result = service.export(id);
        ExcelUtil.exportExcelWithDynamicColumns(response, "员工工序技能.xlsx", EmployeeSkillExcelVO.class, result.rows(), result.columns());
    }

    /** 下载当前员工已保存明细的维护模板。 */
    @GetMapping("/{id}/row-fields/export")
    @SaCheckPermission(value = {"personnel:employee:query", "personnel:employee:skillQuery",
            "personnel:employee:export", "process:operation:query"}, type = "admin")
    @Operation(summary = "员工工序技能·导出明细动态字段")
    public void exportRowFields(@PathVariable @Positive Long id, @RequestParam String section,
            HttpServletResponse response) throws IOException {
        // 使用已核准行键，不接收前端提供的员工资料或工序标签。
        var doc = service.workbook(id, section, false);
        workbook.exportRows(PageModule.personnelEmployee, section, doc, doc.getVersion(), response);
    }

    /** 校验工作簿并返回按明细主键识别的待确认草稿。 */
    @PostMapping(value = "/{id}/row-fields/import", consumes = "multipart/form-data")
    @RepeatSubmit
    @SaCheckPermission(value = {"personnel:employee:query", "personnel:employee:update", "personnel:employee:skillQuery",
            "personnel:employee:skillUpdate", "personnel:employee:import", "process:operation:query"}, type = "admin")
    @Operation(summary = "员工工序技能·预览明细动态字段导入")
    public ResponseDTO<Map<String, Map<String, List<String>>>> previewRowFields(@PathVariable @Positive Long id,
            @RequestParam String section, @RequestParam("file") MultipartFile file) {
        // 禁止未保存的新行或其他员工的明细借工作簿进入当前草稿。
        var doc = service.workbook(id, section, true);
        return ResponseDTO.ok(workbook.previewRows(PageModule.personnelEmployee, section, doc, doc.getVersion(), file));
    }
}
