package com.diluxue.diplus.boot.module.business.progress.service;

import com.diluxue.diplus.boot.module.business.progress.domain.dto.query.PurchaseProgressQueryDTO;
import com.diluxue.diplus.boot.module.business.progress.domain.vo.PurchaseProgressVO;
import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Stream;
import org.apache.commons.lang3.StringUtils;

/**
 * 权限裁剪后的报表筛选和排序。不同采购类型、不同来源权限均不能借计数或排序反推隐藏值。
 * @author DiPlus
 * @since 2026/12/29
 */
final class ProgressFilters {
    private ProgressFilters() {}

    /** 静态排序与筛选白名单，避免反射和 SQL 字段拼接。 */
    private static final Map<String, Function<PurchaseProgressVO, ?>> COLUMNS = Map.ofEntries(
            Map.entry("orderNo", PurchaseProgressVO::getOrderNo),
            Map.entry("status", PurchaseProgressVO::getStatus),
            Map.entry("orderDate", PurchaseProgressVO::getOrderDate),
            Map.entry("supplierName", PurchaseProgressVO::getSupplierName),
            Map.entry("itemCode", PurchaseProgressVO::getItemCode),
            Map.entry("itemName", PurchaseProgressVO::getItemName),
            Map.entry("spec", PurchaseProgressVO::getSpec),
            Map.entry("color", PurchaseProgressVO::getColor),
            Map.entry("unitName", PurchaseProgressVO::getUnitName),
            Map.entry("po", PurchaseProgressVO::getPo),
            Map.entry("productionNo", PurchaseProgressVO::getProductionNo),
            Map.entry("requisitionNo", PurchaseProgressVO::getRequisitionNo),
            Map.entry("shares", PurchaseProgressVO::getShares),
            Map.entry("plannedQty", PurchaseProgressVO::getPlannedQty),
            Map.entry("quantity", PurchaseProgressVO::getQuantity),
            Map.entry("deliveredQty", PurchaseProgressVO::getDeliveredQty),
            Map.entry("receivedQty", PurchaseProgressVO::getReceivedQty),
            Map.entry("inspectedQty", PurchaseProgressVO::getInspectedQty),
            Map.entry("qualifiedQty", PurchaseProgressVO::getQualifiedQty),
            Map.entry("rejectedQty", PurchaseProgressVO::getRejectedQty),
            Map.entry("rejectedReturnQty", PurchaseProgressVO::getRejectedReturnQty),
            Map.entry("stockInQty", PurchaseProgressVO::getStockInQty),
            Map.entry("returnedQty", PurchaseProgressVO::getReturnedQty),
            Map.entry("netQty", PurchaseProgressVO::getNetQty),
            Map.entry("transitQty", PurchaseProgressVO::getTransitQty),
            Map.entry("reservedQty", PurchaseProgressVO::getReservedQty),
            Map.entry("pendingQty", PurchaseProgressVO::getPendingQty),
            Map.entry("dueDate", PurchaseProgressVO::getDueDate),
            Map.entry("lastReceiptDate", PurchaseProgressVO::getLastReceiptDate),
            Map.entry("delayDays", PurchaseProgressVO::getDelayDays),
            Map.entry("reviewerName", PurchaseProgressVO::getReviewerName),
            Map.entry("reviewTime", PurchaseProgressVO::getReviewTime),
            Map.entry("remark1", PurchaseProgressVO::getRemark1),
            Map.entry("remark2", PurchaseProgressVO::getRemark2),
            Map.entry("remark3", PurchaseProgressVO::getRemark3),
            Map.entry("remark4", PurchaseProgressVO::getRemark4),
            Map.entry("replyOverDays", PurchaseProgressVO::getReplyOverDays),
            Map.entry("replyPoints", PurchaseProgressVO::getReplyPoints),
            Map.entry("replyReason", PurchaseProgressVO::getReplyReason),
            Map.entry("replyRegisteredAt", PurchaseProgressVO::getReplyRegisteredAt),
            Map.entry("replyRemindedAt", PurchaseProgressVO::getReplyRemindedAt),
            Map.entry("lineClosedAt", PurchaseProgressVO::getLineClosedAt),
            Map.entry("lineClosedBy", PurchaseProgressVO::getLineClosedBy),
            Map.entry("lineCloseReason", PurchaseProgressVO::getLineCloseReason),
            Map.entry("remark5", PurchaseProgressVO::getRemark5));

    /** 字段权限已由 PageUtil 校验。额外过滤条件和关键词依然只读授权后的值。 */
    static boolean matches(PurchaseProgressQueryDTO q, PurchaseProgressVO row) {
        if (q.getReviewed() != null && !q.getReviewed().equals(row.getReviewed())) return false;
        // 只看当前快照中的催复时间，已撤销登记的历史提醒不应再次命中。
        if (q.getReminded() != null && q.getReminded() != (row.getReplyRemindedAt() != null)) return false;
        if (q.getPending() != null || q.getOverdue() != null) {
            if (row.getPendingQty() == null) return false;
            boolean pending = new BigDecimal(row.getPendingQty()).signum() > 0;
            if (q.getPending() != null && q.getPending() != pending) return false;
            if (q.getOverdue() != null && (row.getDelayDays() == null
                    || q.getOverdue() != (pending && row.getDelayDays() > 0))) return false;
        }
        if (q.getDateStart() != null && (row.getDueDate() == null || row.getDueDate().isBefore(q.getDateStart()))) return false;
        if (q.getDateEnd() != null && (row.getDueDate() == null || row.getDueDate().isAfter(q.getDateEnd()))) return false;
        if (StringUtils.isNotBlank(q.getKeyword()) && Stream.of(row.getOrderNo(), row.getItemCode(),
                row.getItemName(), row.getSupplierName(), row.getProductionNo(), row.getRequisitionNo(), row.getPo())
                .noneMatch(v -> StringUtils.containsIgnoreCase(v, q.getKeyword().strip()))) return false;
        if (q.getHeaderFilters() != null) {
            for (var filter : q.getHeaderFilters()) {
                var raw = COLUMNS.get(filter.getField()).apply(row);
                if (raw == null) return false;
                String value = raw.toString();
                if ("status".equals(filter.getField())) {
                    value = switch (value) {
                        case "APPROVED" -> "已审核 APPROVED";
                        case "FINANCED" -> "已财审 FINANCED";
                        case "CLOSED" -> "已结案 CLOSED";
                        default -> value;
                    };
                }
                if (!StringUtils.containsIgnoreCase(value, filter.getTerm())
                        && !(raw instanceof java.time.LocalDateTime
                        && value.replace('T', ' ').contains(filter.getTerm()))) return false;
            }
        }
        return true;
    }

    /** 仅在已校验的表头中取值，十进制字符串使用精确数值排序。 */
    static void sort(PurchaseProgressQueryDTO query, List<PurchaseProgressVO> rows) {
        var order = query.getHeaderSort();
        if (order == null) return;
        String key = order.getField();
        var getter = COLUMNS.get(key);
        boolean numeric = key.endsWith("Qty") || key.equals("quantity") || key.equals("delayDays")
                || key.equals("replyPoints") || key.equals("replyOverDays");
        Comparator<Object> comparator = numeric
                ? Comparator.comparing(value -> new BigDecimal(value.toString()))
                : Comparator.comparing(Object::toString, String.CASE_INSENSITIVE_ORDER);
        rows.sort(Comparator.comparing(getter, Comparator.nullsLast(order.getAsc() ? comparator : comparator.reversed())));
    }
}
