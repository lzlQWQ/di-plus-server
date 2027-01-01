package com.diluxue.diplus.boot.module.business.workstation.equipment.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.workstation.equipment.domain.dto.WorkstationEquipmentAddDTO;
import com.diluxue.diplus.boot.module.business.workstation.equipment.domain.dto.WorkstationEquipmentUpdateDTO;
import com.diluxue.diplus.boot.module.business.workstation.equipment.domain.dto.query.WorkstationEquipmentQueryDTO;
import com.diluxue.diplus.boot.module.business.workstation.equipment.domain.vo.WorkstationEquipmentExcelVO;
import com.diluxue.diplus.boot.module.business.workstation.equipment.domain.vo.WorkstationEquipmentVO;
import com.diluxue.diplus.boot.module.business.workstation.equipment.service.WorkstationEquipmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 设备组与机台分层维护。
 * @author Codex
 * @since 2026/12/31
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "生产执行·设备组与机台")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/workstation/equipment")
public class WorkstationEquipmentController {

    private final WorkstationEquipmentService service;

    /** 设备组与机台·分页查询，校验入参 -> 调用同范围业务服务 -> 返回授权结果。 */
    @GetMapping("/page")
    @SaCheckPermission(value = {"workstation:equipment:query"}, type = "admin")
    @Operation(summary = "设备组与机台·分页查询")
    public ResponseDTO<PageResult<WorkstationEquipmentVO>> queryPage(@Valid @ModelAttribute WorkstationEquipmentQueryDTO query) {
        // 服务层处理来源、字段和状态校验。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /** 设备组与机台·查询详情，校验入参 -> 调用同范围业务服务 -> 返回授权结果。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = {"workstation:equipment:query"}, type = "admin")
    @Operation(summary = "设备组与机台·查询详情")
    public ResponseDTO<WorkstationEquipmentVO> queryDetail(@PathVariable Long id) {
        // 服务层处理来源、字段和状态校验。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /** 设备组与机台·新增，校验入参 -> 调用同范围业务服务 -> 返回授权结果。 */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"workstation:equipment:query", "workstation:equipment:add"}, type = "admin")
    @Operation(summary = "设备组与机台·新增")
    public ResponseDTO<String> create(@Valid @RequestBody WorkstationEquipmentAddDTO input) {
        // 服务层处理来源、字段和状态校验。
        return ResponseDTO.ok(service.create(input));
    }

    /** 设备组与机台·修改，校验入参 -> 调用同范围业务服务 -> 返回授权结果。 */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"workstation:equipment:query", "workstation:equipment:update"}, type = "admin")
    @Operation(summary = "设备组与机台·修改")
    public ResponseDTO<Void> update(@Valid @RequestBody WorkstationEquipmentUpdateDTO input) {
        // 服务层处理来源、字段和状态校验。
        service.update(input);
        // 更新不回显受控数据，调用方重新读取当前版本。
        return ResponseDTO.ok();
    }

    /** 设备组与机台·删除，校验入参 -> 调用同范围业务服务 -> 返回授权结果。 */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"workstation:equipment:query", "workstation:equipment:delete"}, type = "admin")
    @Operation(summary = "设备组与机台·删除")
    public ResponseDTO<Void> delete(@Valid @RequestBody WorkstationEquipmentUpdateDTO.Action input) {
        // 服务层处理来源、字段和状态校验。
        service.delete(input);
        // 删除成功不返回旧内容。
        return ResponseDTO.ok();
    }

    /** 设备组与机台·导出，校验入参 -> 调用同范围业务服务 -> 返回授权结果。 */
    @GetMapping("/exports")
    @SaCheckPermission(value = {"workstation:equipment:query", "workstation:equipment:export"}, type = "admin")
    @Operation(summary = "设备组与机台·导出")
    public void export(@Valid @ModelAttribute WorkstationEquipmentQueryDTO query, HttpServletResponse response) throws IOException {
        // 服务层处理来源、字段和状态校验。
        var sheet = service.exportRows(query);
        // 固定列由统一字段注册裁剪，动态列按同次查询的授权布局追加。
        ExcelUtil.exportExcelWithDynamicColumns(response, "设备组与机台.xlsx", WorkstationEquipmentExcelVO.class, sheet.rows(), sheet.columns());
    }
}
