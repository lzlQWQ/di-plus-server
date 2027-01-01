package com.diluxue.diplus.boot.module.business.personnel.grade.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.personnel.grade.domain.dto.PersonnelGradeAddDTO;
import com.diluxue.diplus.boot.module.business.personnel.grade.domain.dto.PersonnelGradeUpdateDTO;
import com.diluxue.diplus.boot.module.business.personnel.grade.domain.dto.query.PersonnelGradeQueryDTO;
import com.diluxue.diplus.boot.module.business.personnel.grade.domain.vo.PersonnelGradeExcelVO;
import com.diluxue.diplus.boot.module.business.personnel.grade.domain.vo.PersonnelGradeVO;
import com.diluxue.diplus.boot.module.business.personnel.service.PersonnelGradeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 职务等级独立档案维护。
 * @author DiPlus
 * @since 2026/12/31
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "人事考勤·职务等级")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/personnel/grade")
public class PersonnelGradeController {

    private final PersonnelGradeService service;

    /** 职务等级·分页查询，校验入参 -> 调用同范围业务服务 -> 返回授权结果。 */
    @GetMapping("/page")
    @SaCheckPermission(value = {"personnel:grade:query"}, type = "admin")
    @Operation(summary = "职务等级·分页查询")
    public ResponseDTO<PageResult<PersonnelGradeVO>> queryPage(@Valid @ModelAttribute PersonnelGradeQueryDTO query) {
        // 服务层处理来源、字段和状态校验。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /** 校验档案查询权限 -> 仅取当前身份有权查看的启用等级。 */
    @GetMapping("/options")
    @SaCheckPermission(value = {"personnel:grade:query"}, type = "admin")
    @Operation(summary = "职务等级·可选等级")
    public ResponseDTO<List<SelectOptionVO>> queryOptions(@RequestParam(required = false) @Size(max = 100) String keyword) {
        // 编码、名称、启用状态和档案范围由来源服务复核。
        return ResponseDTO.ok(service.options(keyword));
    }

    /** 复核职务等级查询与薪资操作 -> 核字段和范围 -> 返回已授权的最低薪资。 */
    @GetMapping("/{id}/salary")
    @SaCheckPermission(value = {"personnel:grade:query", "personnel:grade:salary"}, type = "admin")
    @Operation(summary = "职务等级·查看最低薪资")
    public ResponseDTO<PersonnelGradeVO.Salary> querySalary(@PathVariable Long id) {
        return ResponseDTO.ok(service.querySalary(id));
    }

    /** 核对启停权 -> 服务按原主键及版本调整选用状态 -> 返回成功。 */
    @PutMapping("/availability")
    @RepeatSubmit
    @SaCheckPermission(value = {"personnel:grade:query", "personnel:grade:availability"}, type = "admin")
    @Operation(summary = "职务等级·启停")
    public ResponseDTO<Void> updateAvailability(@Valid @RequestBody PersonnelGradeUpdateDTO.Availability input) {
        // 不允许普通资料编辑提交状态。
        service.availability(input);
        return ResponseDTO.ok();
    }

    /** 职务等级·查询详情，校验入参 -> 调用同范围业务服务 -> 返回授权结果。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = {"personnel:grade:query"}, type = "admin")
    @Operation(summary = "职务等级·查询详情")
    public ResponseDTO<PersonnelGradeVO> queryDetail(@PathVariable Long id) {
        // 服务层处理来源、字段和状态校验。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /** 职务等级·新增，校验入参 -> 调用同范围业务服务 -> 返回授权结果。 */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"personnel:grade:query", "personnel:grade:add"}, type = "admin")
    @Operation(summary = "职务等级·新增")
    public ResponseDTO<String> create(@Valid @RequestBody PersonnelGradeAddDTO input) {
        // 服务层处理来源、字段和状态校验。
        return ResponseDTO.ok(service.create(input));
    }

    /** 职务等级·修改，校验入参 -> 调用同范围业务服务 -> 返回授权结果。 */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"personnel:grade:query", "personnel:grade:update"}, type = "admin")
    @Operation(summary = "职务等级·修改")
    public ResponseDTO<Void> update(@Valid @RequestBody PersonnelGradeUpdateDTO input) {
        // 服务层处理来源、字段和状态校验。
        service.update(input);
        // 更新不回显受控数据，调用方重新读取当前版本。
        return ResponseDTO.ok();
    }

    /** 职务等级·删除，校验入参 -> 调用同范围业务服务 -> 返回授权结果。 */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"personnel:grade:query", "personnel:grade:delete"}, type = "admin")
    @Operation(summary = "职务等级·删除")
    public ResponseDTO<Void> delete(@Valid @RequestBody PersonnelGradeUpdateDTO.Action input) {
        // 服务层处理来源、字段和状态校验。
        service.delete(input);
        // 删除成功不返回旧内容。
        return ResponseDTO.ok();
    }

    /** 职务等级·导出，校验入参 -> 调用同范围业务服务 -> 返回授权结果。 */
    @GetMapping("/exports")
    @SaCheckPermission(value = {"personnel:grade:query", "personnel:grade:export"}, type = "admin")
    @Operation(summary = "职务等级·导出")
    public void export(@Valid @ModelAttribute PersonnelGradeQueryDTO query, HttpServletResponse response) throws IOException {
        // 服务层处理来源、字段和状态校验。
        var sheet = service.exportRows(query);
        // 固定列由统一字段注册裁剪，动态列按同次查询的授权布局追加。
        ExcelUtil.exportExcelWithDynamicColumns(response, "职务等级.xlsx", PersonnelGradeExcelVO.class, sheet.rows(), sheet.keys(), sheet.columns());
    }
}
