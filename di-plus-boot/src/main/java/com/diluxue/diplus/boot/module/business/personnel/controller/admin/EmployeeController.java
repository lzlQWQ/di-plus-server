package com.diluxue.diplus.boot.module.business.personnel.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.personnel.domain.dto.EmployeeAddDTO;
import com.diluxue.diplus.boot.module.business.personnel.domain.dto.EmployeeUpdateDTO;
import com.diluxue.diplus.boot.module.business.personnel.domain.dto.query.EmployeeQueryDTO;
import com.diluxue.diplus.boot.module.business.personnel.domain.vo.EmployeeVO;
import com.diluxue.diplus.boot.module.business.personnel.service.PersonnelService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import org.springframework.web.bind.annotation.RequestParam;
import java.util.List;

/** 业务员工管理入口。 */
@RestController
@RequiredArgsConstructor
@Tag(name = "业务员工")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/business/personnel/employees")
public class EmployeeController {
    private final PersonnelService service;

    /** 分页条件校验 -> 应用字段和部门范围 -> 返回同条件总数。 */
    @GetMapping("/page")
    @SaCheckPermission(value = "personnel:employee:query", type = "admin")
    @Operation(summary = "分页查询业务员工")
    public ResponseDTO<PageResult<EmployeeVO>> queryPage(@Valid @ModelAttribute EmployeeQueryDTO query) {
        // 在领域侧完成授权投影。
        return ResponseDTO.ok(service.queryEmployeePage(query));
    }

    /** 校验查询权 -> 按权限读取单条记录，范围外拒绝。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = "personnel:employee:query", type = "admin")
    @Operation(summary = "查询业务员工详情")
    public ResponseDTO<EmployeeVO> queryDetail(@PathVariable Long id) {
        // 与分页复用领域侧授权。
        return ResponseDTO.ok(service.queryEmployee(id));
    }

    /** 接收关键字 -> 仅返回当前可选来源。 */
    @GetMapping("/options")
    @SaCheckPermission(value = "personnel:employee:query", type = "admin")
    @Operation(summary = "选择业务员工")
    public ResponseDTO<List<SelectOptionVO>> queryOptions(@RequestParam(required = false) String keyword) {
        // 名称、编码分别复核查看权。
        return ResponseDTO.ok(service.queryEmployeeOptions(keyword));
    }

    /** 校验新增权 -> 提交主档与动态字段 -> 返回新主键。 */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"personnel:employee:query", "personnel:employee:add"}, type = "admin")
    @Operation(summary = "新增业务员工")
    public ResponseDTO<String> create(@Valid @RequestBody EmployeeAddDTO input) {
        // 业务失败由全局异常处理接管。
        return ResponseDTO.ok(service.createEmployee(input));
    }

    /** 校验修改权 -> 按版本合并授权提交项，冲突拒绝。 */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"personnel:employee:query", "personnel:employee:update"}, type = "admin")
    @Operation(summary = "修改业务员工")
    public ResponseDTO<Void> update(@Valid @RequestBody EmployeeUpdateDTO input) {
        // 仅在更新事务成功时确认。
        service.updateEmployee(input);
        return ResponseDTO.ok();
    }
}
