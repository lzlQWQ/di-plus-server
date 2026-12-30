package com.diluxue.diplus.boot.module.business.schedule.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.schedule.domain.dto.ScheduleDTO;
import com.diluxue.diplus.boot.module.business.schedule.domain.dto.ScheduleTeamDTO;
import com.diluxue.diplus.boot.module.business.schedule.domain.vo.ScheduleCapacityVO;
import com.diluxue.diplus.boot.module.business.schedule.domain.vo.ScheduleTeamVO;
import com.diluxue.diplus.boot.module.business.schedule.domain.vo.ScheduleExcelVO;
import com.diluxue.diplus.boot.module.business.supply.domain.dto.SupplyQueryDTO;
import com.diluxue.diplus.boot.module.business.supply.service.ScheduleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/** 对已有生产排产单提供日容量配置和原子排程动作。 */
@RestController
@RequestMapping("/admin/production/schedule")
@Tag(name = "订单拆分排期")
@SaCheckLogin(type = "admin")
@OperateLog(recordResponseData = false)
@RequiredArgsConstructor
public class ScheduleController {
    private final ScheduleService service;

    /** 读取班组及产线同日的授权数据，供用户核对后选择。 */
    @GetMapping("/workloads/personnel")
    @SaCheckPermission(value = {"supply:schedule:query", "supply:schedule:capacityQuery", "supply:schedule:workload",
            "supply:schedule:refreshTeam", "personnel:team:query", "personnel:capacity:query"}, type = "admin")
    @Operation(summary = "预览班组日人力与产线工时差异")
    public ResponseDTO<List<ScheduleTeamVO>> previewTeam(@Valid @ModelAttribute ScheduleTeamDTO input) {
        // 保持原日历及产线授权。
        return ResponseDTO.ok(service.previewTeam(input));
    }

    /** 保存前锁内重读班组和既有日容量，任一冲突整批撤销。 */
    @PutMapping("/workloads/personnel")
    @RepeatSubmit
    @SaCheckPermission(value = {"supply:schedule:query", "supply:schedule:capacityQuery", "supply:schedule:workload",
            "supply:schedule:refreshTeam", "personnel:team:query", "personnel:capacity:query"}, type = "admin")
    @Operation(summary = "按选定班组日人力刷新产线工时")
    public ResponseDTO<Integer> executeRefreshTeam(@Valid @RequestBody ScheduleTeamDTO.Refresh input) {
        // 仅返回实际变更的日期数。
        return ResponseDTO.ok(service.refreshTeam(input));
    }

    /** 核对入口及参数 -> 按最早完工和最少同日分单试排多条产线 -> 返回受控结果。 */
    @PostMapping("/cross/previews")
    @SaCheckPermission(value = {"supply:schedule:query",
            "supply:schedule:capacityQuery", "supply:schedule:split", "supply:schedule:add", "supply:schedule:transfer", "supply:schedule:optimize"}, type = "admin")
    @Operation(summary = "按最早完工和最少同日分单试排多条产线")
    public ResponseDTO<List<ScheduleDTO.Placement>> previewCross(@Valid @RequestBody ScheduleDTO.Cross input) {
        // 业务权限、来源与状态均由排产服务复核。
        return ResponseDTO.ok(service.previewCross(input));
    }

    /** 核对入口及参数 -> 确认跨线试排并创建排产草稿 -> 返回受控结果。 */
    @PostMapping("/cross/splits")
    @RepeatSubmit
    @SaCheckPermission(value = {"supply:schedule:query",
            "supply:schedule:capacityQuery", "supply:schedule:split", "supply:schedule:add", "supply:schedule:transfer", "supply:schedule:optimize"}, type = "admin")
    @Operation(summary = "确认跨线试排并创建排产草稿")
    public ResponseDTO<List<String>> executeCross(@Valid @RequestBody ScheduleDTO.Cross input) {
        // 业务权限、来源与状态均由排产服务复核。
        return ResponseDTO.ok(service.splitCross(input));
    }

    /** 核对入口及参数 -> 按甘特指定日期和产线调整排产草稿 -> 返回受控结果。 */
    @PutMapping("/moves")
    @RepeatSubmit
    @SaCheckPermission(value = {"supply:schedule:query",
            "supply:schedule:capacityQuery", "supply:schedule:move", "supply:schedule:update", "supply:schedule:transfer"}, type = "admin")
    @Operation(summary = "按甘特指定日期和产线调整排产草稿")
    public ResponseDTO<String> executeMove(@Valid @RequestBody ScheduleDTO.Move input) {
        // 业务权限、来源与状态均由排产服务复核。
        return ResponseDTO.ok(service.move(input));
    }

    /** 核对入口及参数 -> 分组审核下达排产单 -> 返回受控结果。 */
    @PutMapping("/groups/releases")
    @RepeatSubmit
    @SaCheckPermission(value = {"supply:schedule:query",
            "supply:schedule:releaseGroup", "supply:schedule:approve"}, type = "admin")
    @Operation(summary = "分组审核下达排产单")
    public ResponseDTO<Integer> executeReleaseGroup(@Valid @RequestBody ScheduleDTO.Group input) {
        // 业务权限、来源与状态均由排产服务复核。
        return ResponseDTO.ok(service.processGroup(input, true));
    }

    /** 核对入口及参数 -> 分组冲销已下达排产单 -> 返回受控结果。 */
    @PutMapping("/groups/reversals")
    @RepeatSubmit
    @SaCheckPermission(value = {"supply:schedule:query",
            "supply:schedule:reverseGroup", "supply:schedule:reverse"}, type = "admin")
    @Operation(summary = "分组冲销已下达排产单")
    public ResponseDTO<Integer> executeReverseGroup(@Valid @RequestBody ScheduleDTO.Group input) {
        // 业务权限、来源与状态均由排产服务复核。
        return ResponseDTO.ok(service.processGroup(input, false));
    }

    /** 核对入口及参数 -> 按人员和工时批量设置产线日容量 -> 返回受控结果。 */
    @PutMapping("/workloads")
    @RepeatSubmit
    @SaCheckPermission(value = {"supply:schedule:query",
            "supply:schedule:capacityQuery", "supply:schedule:workload"}, type = "admin")
    @Operation(summary = "按人员和工时批量设置产线日容量")
    public ResponseDTO<Integer> updateWorkloads(@Valid @RequestBody ScheduleDTO.Workloads input) {
        // 业务权限、来源与状态均由排产服务复核。
        return ResponseDTO.ok(service.updateWorkloads(input));
    }

    /** 核对入口及参数 -> 查询产线日容量变更记录 -> 返回受控结果。 */
    @GetMapping("/capacities/history")
    @SaCheckPermission(value = {"supply:schedule:query",
            "supply:schedule:capacityQuery", "support:dataChangeLog:query"}, type = "admin")
    @Operation(summary = "查询产线日容量变更记录")
    public ResponseDTO<List<ScheduleCapacityVO.History>> queryHistory(@Valid @ModelAttribute ScheduleDTO.History input) {
        // 业务权限、来源与状态均由排产服务复核。
        return ResponseDTO.ok(service.history(input));
    }


    /** 读取可见产线 -> 按日返回可安排数量。 */
    @GetMapping("/capacities")
    @SaCheckPermission(value = {"supply:schedule:query", "supply:schedule:capacityQuery"}, type = "admin")
    @Operation(summary = "查询产线每日产能与占用")
    public ResponseDTO<List<ScheduleCapacityVO>> queryCapacities(@Valid @ModelAttribute ScheduleDTO.Calendar input) {
        // 汇总不包含订单、工厂人员等授权外的明细。
        return ResponseDTO.ok(service.capacities(input));
    }

    /** 校验产能查询授权和统计周期 -> 返回期间负载及可见生产订单明细。 */
    @GetMapping("/macro-plans")
    @SaCheckPermission(value = {"supply:schedule:query", "supply:schedule:capacityQuery"}, type = "admin")
    @Operation(summary = "查询生产线宏观计划与可见排产明细")
    public ResponseDTO<List<ScheduleCapacityVO.Macro>> queryMacroPlans(@Valid @ModelAttribute ScheduleDTO.Calendar input,
            @RequestParam("period") @Pattern(regexp = "DAY|WEEK|MONTH", message = "请选择日、周或月") String period) {
        // 日历、全线占用和授权排产读取同一事务内的数据。
        return ResponseDTO.ok(service.macroPlans(input, period));
    }

    /** 核对产线 -> 按有效配置逐项复核新增或修改权。 */
    @PutMapping("/capacities")
    @RepeatSubmit
    @SaCheckPermission(value = {"supply:schedule:query", "supply:schedule:capacityQuery"}, type = "admin")
    @Operation(summary = "按日期批量维护单条生产线的产能")
    public ResponseDTO<Integer> updateCapacities(@Valid @RequestBody ScheduleDTO.Capacities input) {
        // 任一天冲突即回滚。
        return ResponseDTO.ok(service.updateCapacities(input));
    }

    /** 输入需求与日产能 -> 只读试排。 */
    @PostMapping("/preview")
    @SaCheckPermission(value = {"supply:schedule:query", "supply:schedule:capacityQuery", "supply:schedule:split",
            "supply:schedule:add", "supply:schedule:transfer"}, type = "admin")
    @Operation(summary = "按工作日及剩余产能试排生产订单行")
    public ResponseDTO<List<ScheduleDTO.Allocation>> preview(@Valid @RequestBody ScheduleDTO input) {
        // 预览不产生真实占用。
        return ResponseDTO.ok(service.preview(input));
    }

    /** 校验分单预览 -> 返回所有草稿主键。 */
    @PostMapping("/splits")
    @RepeatSubmit
    @SaCheckPermission(value = {"supply:schedule:query", "supply:schedule:capacityQuery", "supply:schedule:split",
            "supply:schedule:add", "supply:schedule:transfer"}, type = "admin")
    @Operation(summary = "按已确认试排结果拆分生产排产草稿")
    public ResponseDTO<List<String>> executeSplit(@Valid @RequestBody ScheduleDTO input) {
        // 不使用客户端分配数量直接记账。
        return ResponseDTO.ok(service.split(input));
    }

    /** 验证排产版本 -> 返回最终工作日。 */
    @PutMapping("/shifts")
    @RepeatSubmit
    @SaCheckPermission(value = {"supply:schedule:query", "supply:schedule:capacityQuery", "supply:schedule:shift",
            "supply:schedule:update", "supply:schedule:transfer"}, type = "admin")
    @Operation(summary = "顺延未锁排的排产草稿")
    public ResponseDTO<LocalDate> executeShift(@Valid @RequestBody ScheduleDTO.Shift input) {
        // 在目标日期后逐日寻找足量产能。
        return ResponseDTO.ok(service.shift(input));
    }

    /** 校验草稿 -> 置为锁排。 */
    @PutMapping("/locks")
    @RepeatSubmit
    @SaCheckPermission(value = {"supply:schedule:query", "supply:schedule:lock"}, type = "admin")
    @Operation(summary = "锁定排产草稿")
    public ResponseDTO<String> executeLock(@Valid @RequestBody ScheduleDTO.Lock input) {
        // 只执行锁排操作。
        return ResponseDTO.ok(service.changeLock(input, true));
    }

    /** 校验已锁草稿 -> 解除锁排。 */
    @PutMapping("/unlocks")
    @RepeatSubmit
    @SaCheckPermission(value = {"supply:schedule:query", "supply:schedule:unlock"}, type = "admin")
    @Operation(summary = "解除排产草稿锁定")
    public ResponseDTO<String> executeUnlock(@Valid @RequestBody ScheduleDTO.Lock input) {
        // 独立于锁排授权。
        return ResponseDTO.ok(service.changeLock(input, false));
    }

    /** 执行排产列表筛选 -> 按固定字段权与动态列权输出。 */
    @GetMapping("/exports")
    @SaCheckPermission(value = {"supply:schedule:query", "supply:schedule:exportPlan"}, type = "admin")
    @Operation(summary = "按完整筛选条件导出生产排产")
    public void export(@Validated(PageParam.Filter.class) @ModelAttribute SupplyQueryDTO filter,
                       HttpServletResponse response) throws IOException {
        // 仅固定导出列与已经裁剪的扩展值可写入文件。
        var data = service.exportRows(filter);
        ExcelUtil.exportExcelWithDynamicColumns(response, "生产排产.xlsx", ScheduleExcelVO.class,
                data.rows(), data.columns());
    }
}
