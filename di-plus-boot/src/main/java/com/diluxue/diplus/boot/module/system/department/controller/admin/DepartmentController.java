package com.diluxue.diplus.boot.module.system.department.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.boot.constant.AdminSwaggerTagConst;
import com.diluxue.diplus.boot.module.system.department.domain.dto.DepartmentCreateDTO;
import com.diluxue.diplus.boot.module.system.department.domain.dto.DepartmentUpdateDTO;
import com.diluxue.diplus.boot.module.system.department.domain.vo.DepartmentTreeVO;
import com.diluxue.diplus.boot.module.system.department.domain.vo.DepartmentVO;
import com.diluxue.diplus.boot.module.system.department.service.DepartmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 部门管理接口。
 *
 * @author lzl
 * @since 2026-12-18
 */
@RestController
@OperateLog
@Tag(name = AdminSwaggerTagConst.System.SYSTEM_DEPARTMENT)
@RequestMapping("/admin/department")
public class DepartmentController {

    @Resource
    private DepartmentService departmentService;

    @Operation(summary = "查询部门树")
    @GetMapping("/tree")
    @SaCheckPermission(value = "system:department:query", type = "admin")
    public ResponseDTO<List<DepartmentTreeVO>> queryTree() {
        return ResponseDTO.ok(departmentService.queryTree());
    }

    @Operation(summary = "查询部门列表")
    @GetMapping("/list")
    @SaCheckPermission(value = "system:department:query", type = "admin")
    public ResponseDTO<List<DepartmentVO>> queryList() {
        return ResponseDTO.ok(departmentService.queryList());
    }

    @Operation(summary = "查询部门下拉树选项")
    @GetMapping("/options")
    public ResponseDTO<List<DepartmentTreeVO>> queryOptions() {
        return ResponseDTO.ok(departmentService.queryTree());
    }

    @Operation(summary = "查询部门详情")
    @GetMapping("/{id}")
    @SaCheckPermission(value = "system:department:query", type = "admin")
    public ResponseDTO<DepartmentVO> queryDetail(@PathVariable Long id) {
        return ResponseDTO.ok(departmentService.queryDetail(id));
    }

    @Operation(summary = "新增部门")
    @PostMapping
    @SaCheckPermission(value = "system:department:add", type = "admin")
    public ResponseDTO<Long> create(@Valid @RequestBody DepartmentCreateDTO createDTO) {
        return ResponseDTO.ok(departmentService.create(createDTO));
    }

    @Operation(summary = "更新部门")
    @PutMapping("/{id}")
    @SaCheckPermission(value = "system:department:update", type = "admin")
    public ResponseDTO<Void> update(@PathVariable Long id, @Valid @RequestBody DepartmentUpdateDTO updateDTO) {
        departmentService.update(id, updateDTO);
        return ResponseDTO.ok();
    }

    @Operation(summary = "删除部门")
    @DeleteMapping("/{id}")
    @SaCheckPermission(value = "system:department:delete", type = "admin")
    public ResponseDTO<Void> delete(@PathVariable Long id) {
        departmentService.delete(id);
        return ResponseDTO.ok();
    }
}
