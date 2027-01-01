package com.diluxue.diplus.boot.module.business.track.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.boot.module.business.track.domain.dto.query.OrderTrackQueryDTO;
import com.diluxue.diplus.boot.module.business.track.domain.dto.OrderTrackNoteDTO;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import com.diluxue.diplus.boot.module.business.track.domain.vo.OrderTrackExcelVO;
import com.diluxue.diplus.boot.module.business.track.domain.vo.OrderTrackVO;
import com.diluxue.diplus.boot.module.business.track.service.OrderTrackService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 以已审核生产订单为起点，查看配码、齐料以及完工情况。
 * @author DiPlus
 * @since 2026/12/28
 */
@RestController
@RequestMapping("/admin/order/track")
@Tag(name = "生产订单进度")
@OperateLog(recordResponseData = false)
@RequiredArgsConstructor
public class OrderTrackController {
    private final OrderTrackService service;

    /** 只允许真实生产订单配码行，按版本检查新增或修改操作。 */
    @PutMapping("/notes")
    @Operation(summary = "保存生产订单配码扩展备注")
    @SaCheckPermission(value = {"order:track:query", "order:productionorder:query"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<Void> updateNote(@Valid @RequestBody OrderTrackNoteDTO body) {
        service.saveNote(body);
        return ResponseDTO.ok();
    }

    /** 校验分页参数 -> 生成授权范围内的单头汇总或分色分码明细。 */
    @GetMapping("/page")
    @Operation(summary = "分页查询生产订单进度")
    @SaCheckPermission(value = {"order:track:query", "order:productionorder:query"}, type = "admin")
    public ResponseDTO<PageResult<OrderTrackVO>> queryPage(@Valid @ModelAttribute OrderTrackQueryDTO query) {
        // 返回筛选后的行与总数。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /**
     * 定位生产单 -> 按列表选定的节点快照加载可见分码和用料。
     * @param id 生产订单主键
     * @param milestoneName 可选的节点名称，未指定时使用当前节点
     * @param selfReceipts 仅显式请求时核对同一快照内的已过账自制整件入库
     * @return 授权后的订单进度，来源或节点不可见时拒绝
     */
    @GetMapping("/{id}")
    @Operation(summary = "查询生产订单分色分码与齐料详情")
    @SaCheckPermission(value = {"order:track:query", "order:productionorder:query"}, type = "admin")
    public ResponseDTO<OrderTrackVO> queryDetail(@PathVariable @Positive Long id,
            @RequestParam(required = false) @Size(max = 100) String milestoneName,
            @RequestParam(defaultValue = "false") boolean selfReceipts) {
        // 明细回到原生产单。查看自制整件单号时由原进度服务复核来源权限和范围。
        return ResponseDTO.ok(service.queryDetail(id, milestoneName, selfReceipts));
    }

    /** 复核查询及导出权限 -> 按完整条件输出进度及生产单动态字段。 */
    @GetMapping("/exports")
    @Operation(summary = "导出生产订单进度")
    @SaCheckPermission(value = {"order:track:query", "order:track:export",
            "order:productionorder:query", "order:productionorder:export"}, type = "admin")
    public void exportExcel(@Validated(PageParam.Filter.class) @ModelAttribute OrderTrackQueryDTO query,
                            HttpServletResponse response) throws IOException {
        // 仅使用服务端返回的授权数据。
        var sheet = service.export(query);
        // 公共导出器按字段授权复核表头并处理空结果。
        // 工厂汇总不导出单据专用列，原单与配码模式使用原始列序。
        var factory = Boolean.TRUE.equals(query.getByFactory());
        ExcelUtil.exportExcelWithDynamicColumns(response, factory ? "加工厂生产进度.xlsx" : "生产订单进度.xlsx",
                OrderTrackExcelVO.class, sheet.rows(), factory ? java.util.List.of("factoryName", "quantity", "issuedQty",
                        "scheduledQty", "reportedQty", "outsourcedQty", "stockInQty", "pendingQty", "completionRate") : null,
                sheet.columns());
    }
}
