package com.diluxue.diplus.boot.module.business.stock.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO.Transition;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockVO;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 辅料框关系独立授权，库存单据本身复用库存控制器。 */
@RestController
@RequestMapping("/admin/stock/frame")
@RequiredArgsConstructor
@Tag(name = "辅料唯一码与装框")
@OperateLog(recordResponseData = false)
public class StockFrameController {
    private final StockService service;

    /** 装框仅接收当前单版本和框码，禁止覆盖库存明细。 */
    public record Binding(@NotNull @Positive Long id, @NotNull @PositiveOrZero Integer version,
                          @AuditField(policy = AuditFieldPolicy.IGNORE) @NotBlank @Size(max = 100) String frameCode) {}

    /** 指定仓库及完整框码，禁止按模糊批号扩选。 */
    public record Query(@NotNull @Positive Long warehouseId, @AuditField(policy = AuditFieldPolicy.IGNORE) @NotBlank @Size(max = 100) String frameCode) {}

    /** 核对出库和查询权限 -> 按当前框读取出库候选。 */
    @GetMapping("/lots")
    @Operation(summary = "查询整框可出库辅料批次")
    @SaCheckPermission(value = {"stock:frame:query", "stock:otherout:query", "basic:warehouse:query"}, type = "admin")
    public ResponseDTO<List<StockVO>> queryFrameLots(@Valid Query query) {
        return ResponseDTO.ok(service.frameOutbound(query.warehouseId(), query.frameCode()));
    }

    /** 接受目标框码 -> 绑定当前单的所有唯一码批次。 */
    @PutMapping("/bindings")
    @RepeatSubmit
    @Operation(summary = "已过账辅料装框")
    @SaCheckPermission(value = {"stock:frame:query", "stock:frame:pack", "basic:warehouse:query"}, type = "admin")
    public ResponseDTO<String> executePack(@Valid @RequestBody Binding input) {
        return ResponseDTO.ok(service.bindFrame(new Transition(input.id(), input.version()), input.frameCode()));
    }

    /** 校验单据版本 -> 释放原框，不改变批次余额。 */
    @PutMapping("/releases")
    @RepeatSubmit
    @Operation(summary = "清空辅料框")
    @SaCheckPermission(value = {"stock:frame:query", "stock:frame:unpack", "basic:warehouse:query"}, type = "admin")
    public ResponseDTO<String> executeUnpack(@Valid @RequestBody Transition input) {
        return ResponseDTO.ok(service.bindFrame(input, null));
    }
}
