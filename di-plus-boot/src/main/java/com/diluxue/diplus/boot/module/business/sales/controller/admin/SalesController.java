package com.diluxue.diplus.boot.module.business.sales.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.sales.domain.dto.SalesUpdateDTO;
import com.diluxue.diplus.boot.module.business.sales.domain.vo.SalesVO;
import com.diluxue.diplus.boot.module.business.sales.service.SalesService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/** 销售订单及可配货明细。无审批或转单权限时拒绝相应专用操作。 */
@RestController
@RequestMapping("/admin/sales/order")
@RequiredArgsConstructor
@SaCheckLogin(type = "admin")
@Tag(name = "销售订单")
@OperateLog(recordResponseData = false)
public class SalesController {
    private final SalesService service;

    /** 关键字、店铺与日期由服务端统一过滤。 */
    public record Query(@Min(1) @Max(1000000) Integer pageNum, @Min(1) @Max(500) Integer pageSize,
                        @Size(max=100) String keyword, @Size(max=120) String shop, @Positive Long customerId,
                        @Size(max=16) String status, LocalDate startDate, LocalDate endDate, String extensionFilter) {
        public Query {
            if (pageNum == null) pageNum = 1;
            if (pageSize == null) pageSize = 20;
        }
    }

    /** 只读查询，登录会话与开放应用均受单据和字段范围裁剪。 */
    @GetMapping("/page")
    @Operation(summary = "查询销售订单列表")
    public ResponseDTO<SalesVO.Listing> queryPage(@Valid Query query) {
        return ResponseDTO.ok(service.page(query));
    }

    /** 按销售订单主键返回可见头行。 */
    @GetMapping("/{id}")
    @Operation(summary = "查询销售订单详情")
    public ResponseDTO<SalesVO> queryDetail(@PathVariable Long id) {
        return ResponseDTO.ok(new SalesVO(service.detail(id)));
    }

    /** 实时查询客户、货品规格。 */
    @GetMapping("/{field}/options")
    @Operation(summary = "查询销售订单关联候选")
    public ResponseDTO<List<Map<String,Object>>> queryOptions(@PathVariable String field,
        @RequestParam(required=false) String keyword, @RequestParam(required=false) Long id) {
        return ResponseDTO.ok(service.options(field,keyword,id));
    }

    /** 变更记录不含价格及客户原文。 */
    @GetMapping("/{id}/history")
    @Operation(summary = "查询销售订单变更记录")
    public ResponseDTO<List<SalesVO.History>> queryHistory(@PathVariable Long id) {
        return ResponseDTO.ok(service.history(id));
    }

    /** 只提供当前可用的来源行，不产生库存或销售占用。 */
    @GetMapping("/{id}/quotas")
    @Operation(summary = "查询销售订单可配货行")
    public ResponseDTO<List<Map<String,Object>>> queryQuotas(@PathVariable Long id) {
        return ResponseDTO.ok(service.quotas(id));
    }

    /** 新建销售草稿。 */
    @PostMapping
    @RepeatSubmit
    @Operation(summary = "新建销售订单")
    public ResponseDTO<String> createRecord(@Valid @RequestBody SalesUpdateDTO input) {
        return ResponseDTO.ok(service.save(input,true));
    }

    /** 版本校验后仅合并显式提交的字段。 */
    @PutMapping
    @RepeatSubmit
    @Operation(summary = "修改销售订单")
    public ResponseDTO<String> updateRecord(@Valid @RequestBody SalesUpdateDTO input) {
        return ResponseDTO.ok(service.save(input,false));
    }

    /** 专用动作只提交单据键与版本。 */
    @PostMapping("/transitions/{transition}")
    @RepeatSubmit
    @Operation(summary = "流转销售订单")
    public ResponseDTO<String> executeTransition(@PathVariable String transition,
        @Valid @RequestBody SalesUpdateDTO.Transition input) {
        return ResponseDTO.ok(service.transition(transition,input));
    }
}
