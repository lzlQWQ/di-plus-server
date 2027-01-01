package com.diluxue.diplus.boot.module.business.stock.incoming.domain.dto;

import com.diluxue.diplus.base.common.permission.*;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.stock.incoming.constant.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.util.Map;
import java.util.List;
import com.diluxue.diplus.base.module.support.audit.security.*;
import lombok.Data;
import jakarta.validation.constraints.*;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.util.PageUtil;
import org.apache.commons.lang3.StringUtils;
import lombok.Getter;
import lombok.Setter;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.diluxue.diplus.boot.module.business.stock.incoming.domain.entity.IncomingEntity;

/**
 * 来料单据列表和导出的共用条件。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
@PageParam.Headers(resource = "stockIncoming", value = {"number", "kind", "status", "boardNumber", "sourceNumber", "customerName", "warehouseName", "processName", "date", "customerItem", "unit", "contractNo", "processRemark", "part", "colorCode", "sizeCode", "barcode", "quantity", "price", "amount", "reserved", "used", "available", "returnReserved", "returned", "remark", "createTime", "updateTime"})
public class IncomingQueryDTO extends ExtensionQuery {
    /** 关键字只命中授权列。 */
    @Size(max = 100)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String keyword;
    /** 板号追溯，含做板单本身。 */
    @Positive
    @SerializeAsString
    private Long boardId;
    /** 单据类型，见 {@link IncomingKind}。 */
    private IncomingKind kind;
    /** 仅取已过账且有可转数量的单据。 */
    private Boolean pending;
    /** 仅列出退货量与退货占用合计仍小于发货量的已过账发货单，和 pending 互斥。 */
    private Boolean returnable;

    /** 限定板号及业务 -> 可退按退货余额筛选，待转按普通余量筛选 -> 授权列搜索 -> 表头过滤及稳定排序。 */
    public LambdaQueryWrapper<IncomingEntity> toWrapper() {
        // 静态映射，客户端不能传入 SQL 列名。
        var columns = Map.<String, SFunction<IncomingEntity, ?>>ofEntries(
                Map.entry("number", IncomingEntity::getNumber),
                Map.entry("kind", IncomingEntity::getKind),
                Map.entry("status", IncomingEntity::getStatus),
                Map.entry("boardNumber", IncomingEntity::getBoardNumber),
                Map.entry("sourceNumber", IncomingEntity::getSourceNumber),
                Map.entry("customerName", IncomingEntity::getCustomerName),
                Map.entry("warehouseName", IncomingEntity::getWarehouseName),
                Map.entry("processName", IncomingEntity::getProcessName),
                Map.entry("date", IncomingEntity::getDate),
                Map.entry("customerItem", IncomingEntity::getCustomerItem),
                Map.entry("unit", IncomingEntity::getUnit),
                Map.entry("contractNo", IncomingEntity::getContractNo),
                Map.entry("processRemark", IncomingEntity::getProcessRemark),
                Map.entry("part", IncomingEntity::getPart),
                Map.entry("colorCode", IncomingEntity::getColorCode),
                Map.entry("sizeCode", IncomingEntity::getSizeCode),
                Map.entry("barcode", IncomingEntity::getBarcode),
                Map.entry("quantity", IncomingEntity::getQuantity),
                Map.entry("price", IncomingEntity::getPrice),
                Map.entry("amount", IncomingEntity::getAmount),
                Map.entry("reserved", IncomingEntity::getReserved),
                Map.entry("used", IncomingEntity::getUsed),
                Map.entry("available", IncomingEntity::getAvailable),
                Map.entry("returnReserved", IncomingEntity::getReturnReserved),
                Map.entry("returned", IncomingEntity::getReturned),
                Map.entry("remark", IncomingEntity::getRemark),
                Map.entry("createTime", IncomingEntity::getCreateTime),
                Map.entry("updateTime", IncomingEntity::getUpdateTime)
        );
        // 按板追溯只返回做板及其下游，直收批次没有板号且不能充当做板单。
        var query = Wrappers.lambdaQuery(IncomingEntity.class).eq(kind != null, IncomingEntity::getKind, kind)
                .and(boardId != null, q -> q.eq(IncomingEntity::getBoardId, boardId)
                        .or().eq(IncomingEntity::getKind, IncomingKind.BOARD).eq(IncomingEntity::getId, boardId));
        if (Boolean.TRUE.equals(returnable)) {
            // 发货结清仍可退。按固定列比较，避免无符号数相减、浮点换算及分页后补筛。
            query.eq(IncomingEntity::getKind, IncomingKind.SHIPMENT)
                    .eq(IncomingEntity::getStatus, IncomingStatus.POSTED)
                    .gtSql(IncomingEntity::getQuantity, "returned + return_reserved");
        } else if (Boolean.TRUE.equals(pending)) {
            // 结算单不产生后续可转数量。
            query.eq(IncomingEntity::getStatus, IncomingStatus.POSTED)
                    .in(IncomingEntity::getKind, IncomingKind.BOARD, IncomingKind.RECEIPT, IncomingKind.SHIPMENT, IncomingKind.RETURN)
                    .gt(IncomingEntity::getAvailable, BigDecimal.ZERO);
        }
        if (StringUtils.isNotBlank(keyword)) {
            // 关键字只在当前身份的可见列中取并集，全部隐藏时不返回数据。
            var keys = List.of("number", "boardNumber", "sourceNumber", "customerItem", "barcode", "contractNo").stream()
                    .filter(k -> !k.endsWith("Number") || FieldAccess.current().canView("stockIncoming", "number"))
                    .filter(k -> FieldAccess.current().canView("stockIncoming", k)).map(columns::get).toList();
            if (keys.isEmpty()) query.isNull(IncomingEntity::getId);
            else query.and(w -> keys.forEach(c -> w.or().like(c, keyword.strip())));
        }
        // 所有排序均先于分页。
        return PageUtil.applyHeaders(this, query, columns).orderByDesc(IncomingEntity::getCreateTime, IncomingEntity::getId);
    }
}
