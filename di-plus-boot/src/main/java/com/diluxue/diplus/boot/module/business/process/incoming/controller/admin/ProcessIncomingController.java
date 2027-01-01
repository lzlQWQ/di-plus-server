package com.diluxue.diplus.boot.module.business.process.incoming.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.process.incoming.domain.dto.ProcessIncomingAddDTO;
import com.diluxue.diplus.boot.module.business.process.incoming.domain.dto.ProcessIncomingUpdateDTO;
import com.diluxue.diplus.boot.module.business.process.incoming.domain.dto.query.ProcessIncomingQueryDTO;
import com.diluxue.diplus.boot.module.business.process.incoming.domain.vo.ProcessIncomingExcelVO;
import com.diluxue.diplus.boot.module.business.process.incoming.domain.vo.ProcessIncomingVO;
import com.diluxue.diplus.boot.module.business.process.incoming.service.ProcessIncomingService;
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
 * 来料加工工序独立档案维护。
 * @author DiPlus
 * @since 2026/12/31
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "工序档案·来料加工工序")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/process/incoming")
public class ProcessIncomingController {

    private final ProcessIncomingService service;

    /** 来料加工工序·分页查询，校验入参 -> 调用同范围业务服务 -> 返回授权结果。 */
    @GetMapping("/page")
    @SaCheckPermission(value = {"process:incoming:query"}, type = "admin")
    @Operation(summary = "来料加工工序·分页查询")
    public ResponseDTO<PageResult<ProcessIncomingVO>> queryPage(@Valid @ModelAttribute ProcessIncomingQueryDTO query) {
        // 服务层处理来源、字段和状态校验。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /** 校验档案查询权限 -> 仅取当前身份有权查看的启用工序。 */
    @GetMapping("/options")
    @SaCheckPermission(value = {"process:incoming:query"}, type = "admin")
    @Operation(summary = "来料加工工序·可选工序")
    public ResponseDTO<List<SelectOptionVO>> queryOptions(@RequestParam(required = false) @Size(max = 100) String keyword) {
        // 编码、名称、启用状态和档案范围由来源服务复核。
        return ResponseDTO.ok(service.options(keyword));
    }

    /** 核对启停权 -> 服务按原主键及版本调整选用状态 -> 返回成功。 */
    @PutMapping("/availability")
    @RepeatSubmit
    @SaCheckPermission(value = {"process:incoming:query", "process:incoming:availability"}, type = "admin")
    @Operation(summary = "来料加工工序·启停")
    public ResponseDTO<Void> updateAvailability(@Valid @RequestBody ProcessIncomingUpdateDTO.Availability input) {
        // 不允许普通资料编辑提交状态。
        service.availability(input);
        return ResponseDTO.ok();
    }

    /** 来料加工工序·查询详情，校验入参 -> 调用同范围业务服务 -> 返回授权结果。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = {"process:incoming:query"}, type = "admin")
    @Operation(summary = "来料加工工序·查询详情")
    public ResponseDTO<ProcessIncomingVO> queryDetail(@PathVariable Long id) {
        // 服务层处理来源、字段和状态校验。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /** 来料加工工序·新增，校验入参 -> 调用同范围业务服务 -> 返回授权结果。 */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"process:incoming:query", "process:incoming:add"}, type = "admin")
    @Operation(summary = "来料加工工序·新增")
    public ResponseDTO<String> create(@Valid @RequestBody ProcessIncomingAddDTO input) {
        // 服务层处理来源、字段和状态校验。
        return ResponseDTO.ok(service.create(input));
    }

    /** 来料加工工序·修改，校验入参 -> 调用同范围业务服务 -> 返回授权结果。 */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"process:incoming:query", "process:incoming:update"}, type = "admin")
    @Operation(summary = "来料加工工序·修改")
    public ResponseDTO<Void> update(@Valid @RequestBody ProcessIncomingUpdateDTO input) {
        // 服务层处理来源、字段和状态校验。
        service.update(input);
        // 更新不回显受控数据，调用方重新读取当前版本。
        return ResponseDTO.ok();
    }

    /** 来料加工工序·删除，校验入参 -> 调用同范围业务服务 -> 返回授权结果。 */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"process:incoming:query", "process:incoming:delete"}, type = "admin")
    @Operation(summary = "来料加工工序·删除")
    public ResponseDTO<Void> delete(@Valid @RequestBody ProcessIncomingUpdateDTO.Action input) {
        // 服务层处理来源、字段和状态校验。
        service.delete(input);
        // 删除成功不返回旧内容。
        return ResponseDTO.ok();
    }

    /** 来料加工工序·导出，校验入参 -> 调用同范围业务服务 -> 返回授权结果。 */
    @GetMapping("/exports")
    @SaCheckPermission(value = {"process:incoming:query", "process:incoming:export"}, type = "admin")
    @Operation(summary = "来料加工工序·导出")
    public void export(@Valid @ModelAttribute ProcessIncomingQueryDTO query, HttpServletResponse response) throws IOException {
        // 服务层处理来源、字段和状态校验。
        var sheet = service.exportRows(query);
        // 固定列由统一字段注册裁剪，动态列按同次查询的授权布局追加。
        ExcelUtil.exportExcelWithDynamicColumns(response, "来料加工工序.xlsx", ProcessIncomingExcelVO.class, sheet.rows(), sheet.columns());
    }
}
