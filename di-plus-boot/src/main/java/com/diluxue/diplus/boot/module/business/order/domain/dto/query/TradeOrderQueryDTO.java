package com.diluxue.diplus.boot.module.business.order.domain.dto.query;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import java.util.Map;
import java.util.List;
import java.util.ArrayList;
import java.time.LocalDate;
import jakarta.validation.constraints.Positive;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

/**
 * 业务单据查询条件，搜索词仅在当前数据范围内匹配。
 *
 * @author Codex
 * @since 2026/12/24
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "fabricPurchase", value = {"orderNo", "requestType", "status", "recheckedAt", "factoryFinancedAt", "orderDate", "deliveryDate", "externalNo", "onlineOrderNo", "purchaseSeason", "purchaseWave",
        "orderClass", "plannedOfflineDate", "sizeUnit", "periodName", "paymentStages", "exFactoryDate", "shipDate", "extendedDate", "cycleDays", "difficulty", "priority", "wave", "totalQty", "totalAmount", "localAmount", "createTime", "updateTime"})
public class TradeOrderQueryDTO extends PageParam {
    /** 动态筛选使用字段编码到字符串数组的 JSON 映射，实际授权和类型由设计服务校验。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 6000)
    private String extensionFilter;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 120)
    private String keyword;
    private String status;
    /** 当前订单、申购或采购的审批待办，排除仅具关联查看权限的单据。 */
    private Boolean approvalOnly;
    /** 收件人只能筛选本人收到的审批抄送，原单范围仍然有效。 */
    private Boolean copiedToMe;
    /** 转采购选单使用，已审核和已财审的申购都可继续转单。 */
    private Boolean transferableOnly;

    /** 订单、独立或补料申购，非申购入口不得按此字段检索。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 16)
    private String requestType;
    /** 开单日期起。 */
    private LocalDate beginDate;
    /** 开单日期止。 */
    private LocalDate endDate;
    /** 交货日期起。 */
    private LocalDate deliveryBeginDate;
    /** 交货日期止。 */
    private LocalDate deliveryEndDate;
    /** 当前单据类型对应的供应商或客户。 */
    @Positive
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long partyId;
    /** 采购可查历史组合 PO。 */
    @Size(max = 500)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String po;
    /** 有权查看的物料或款号编码、名称。 */
    @Size(max = 160)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String itemKeyword;
    /** 颜色、色号及各自业务的客户或供应商色号。 */
    @Size(max = 180)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String color;

    /** 仅匹配有权查看的业务字段，调用方必须追加类型、部门与创建人范围。 */
    public LambdaQueryWrapper<TradeOrderEntity> toWrapper(List<Long> itemIds, ResolvedDataScope sourceScope) {
        var fields = FieldAccess.current();
        var wrapper = Wrappers.lambdaQuery(TradeOrderEntity.class);
        if (Boolean.TRUE.equals(transferableOnly)) {
            require(OrderKind.current().requisition() && fields.canView("fabricPurchase", "status"));
            wrapper.in(TradeOrderEntity::getStatus, "APPROVED", "FINANCED");
        }
        if (StringUtils.isNotBlank(status)) {
            if (!fields.canView("fabricPurchase", "status")) wrapper.isNull(TradeOrderEntity::getId);
            wrapper.eq(TradeOrderEntity::getStatus, status);
        }
        if (beginDate != null || endDate != null) {
            if (!fields.canView("fabricPurchase", "orderDate")) wrapper.isNull(TradeOrderEntity::getId);
            wrapper.ge(beginDate != null, TradeOrderEntity::getOrderDate, beginDate)
                    .le(endDate != null, TradeOrderEntity::getOrderDate, endDate);
        }
        if (beginDate != null && endDate != null && beginDate.isAfter(endDate)
                || deliveryBeginDate != null && deliveryEndDate != null && deliveryBeginDate.isAfter(deliveryEndDate)) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "开始日期不能晚于结束日期");
        }
        if (deliveryBeginDate != null || deliveryEndDate != null) {
            require(fields.canView("fabricPurchase","deliveryDate"));
            wrapper.ge(deliveryBeginDate != null, TradeOrderEntity::getDeliveryDate, deliveryBeginDate)
                    .le(deliveryEndDate != null, TradeOrderEntity::getDeliveryDate, deliveryEndDate);
        }
        // 只允许按可见申购类型筛选，避免通过计数猜测类型。
        if (StringUtils.isNotBlank(requestType)) {
            require(OrderKind.current().requisition() && fields.canView("fabricPurchase", "requestType"));
            wrapper.eq(TradeOrderEntity::getRequestType, requestType);
        }
        if (partyId != null) {
            require(fields.canView("fabricPurchase","partyId"));
            wrapper.eq(TradeOrderEntity::getPartyId, partyId);
        }
        filterLines(wrapper, fields, itemIds, sourceScope);
        var term = StringUtils.stripToNull(keyword);
        var columns = Map.<String, SFunction<TradeOrderEntity, ?>>ofEntries(
                Map.entry("orderNo", TradeOrderEntity::getOrderNo),
                Map.entry("requestType", TradeOrderEntity::getRequestType),
                Map.entry("status", TradeOrderEntity::getStatus),
                Map.entry("recheckedAt", TradeOrderEntity::getRecheckedAt),
                Map.entry("factoryFinancedAt", TradeOrderEntity::getFactoryFinancedAt),
                Map.entry("orderDate", TradeOrderEntity::getOrderDate),
                Map.entry("deliveryDate", TradeOrderEntity::getDeliveryDate),
                Map.entry("externalNo", TradeOrderEntity::getExternalNo),
                Map.entry("onlineOrderNo", TradeOrderEntity::getOnlineOrderNo),
                Map.entry("orderClass", TradeOrderEntity::getOrderClass),
                Map.entry("plannedOfflineDate", TradeOrderEntity::getPlannedOfflineDate),
                Map.entry("sizeUnit", TradeOrderEntity::getSizeUnit),
                Map.entry("periodName", TradeOrderEntity::getPeriodName),
                Map.entry("paymentStages", TradeOrderEntity::getPaymentStages),
                Map.entry("purchaseSeason", TradeOrderEntity::getPurchaseSeason),
                Map.entry("purchaseWave", TradeOrderEntity::getPurchaseWave),
                Map.entry("exFactoryDate", TradeOrderEntity::getExFactoryDate),
                Map.entry("shipDate", TradeOrderEntity::getShipDate),
                Map.entry("extendedDate", TradeOrderEntity::getExtendedDate),
                Map.entry("cycleDays", TradeOrderEntity::getCycleDays),
                Map.entry("difficulty", TradeOrderEntity::getDifficulty),
                Map.entry("priority", TradeOrderEntity::getPriority),
                Map.entry("wave", TradeOrderEntity::getWave),
                Map.entry("totalQty", TradeOrderEntity::getTotalQty),
                Map.entry("totalAmount", TradeOrderEntity::getTotalAmount),
                Map.entry("localAmount", TradeOrderEntity::getLocalAmount),
                Map.entry("createTime", TradeOrderEntity::getCreateTime),
                Map.entry("updateTime", TradeOrderEntity::getUpdateTime));
        if (term != null) {
            var searchKeys = OrderKind.current() == OrderKind.PRODUCTION_ORDER
                    ? List.of("orderNo", "externalNo", "difficulty", "priority", "wave", "orderClass", "periodName", "sizeUnit")
                    : List.of("orderNo", "externalNo", "onlineOrderNo", "purchaseSeason", "purchaseWave", "paymentStages");
            var visible = searchKeys.stream()
                    .filter(key -> fields.canView("fabricPurchase", key)).map(columns::get).toList();
            if (visible.isEmpty()) wrapper.isNull(TradeOrderEntity::getId);
            else wrapper.and(group -> visible.forEach(column -> group.or().like(column, term)));
        }
        return PageUtil.applyHeaders(this, wrapper, columns)
                .orderByDesc(TradeOrderEntity::getCreateTime, TradeOrderEntity::getId);
    }

    /** 一次相关子查询确保 PO、颜色与物料匹配同一条明细；所有值均经 MyBatis 参数绑定。 */
    private void filterLines(LambdaQueryWrapper<TradeOrderEntity> wrapper, FieldAccess fields, List<Long> itemIds,
                             ResolvedDataScope sourceScope) {
        if (StringUtils.isAllBlank(po, color, itemKeyword)) return;
        require(fields.canView("fabricPurchase", "lines"));
        boolean production = OrderKind.current() == OrderKind.PRODUCTION_ORDER;
        StringBuilder condition = new StringBuilder("SELECT 1 FROM trade_order_line d WHERE d.order_id=trade_order.id AND d.deleted=0");
        List<Object> args = new ArrayList<>();
        if (StringUtils.isNotBlank(po)) {
            require(fields.canView("fabricPurchaseLine", "po"));
            condition.append(" AND d.po LIKE {0}");
            args.add("%" + po.strip() + "%");
            if (!production) filterSource(condition, args, sourceScope);
        }
        if (StringUtils.isNotBlank(color)) {
            var names = new ArrayList<String>();
            if (fields.canView("fabricPurchaseLine","color")) names.add("d.color");
            if (fields.canView("fabricPurchaseLine","colorCode")) names.add("d.color_code");
            if (production && fields.canView("fabricPurchaseLine","customerColor")) names.add("d.customer_color");
            // 明细关键字检索不借用客户颜色权限，英文色须单独可见。
            if (production && fields.canView("fabricPurchaseLine", "colorNameEn")) names.add("d.color_name_en");
            if (production && fields.canView("fabricPurchaseLine","customerColorCode")) names.add("d.customer_color_code");
            if (!production && fields.canView("fabricPurchaseLine","supplierColorCode")) names.add("d.supplier_color_code");
            if (!production && fields.canView("fabricPurchaseLine","supplierColor")) names.add("d.supplier_color");
            require(!names.isEmpty());
            condition.append(" AND (");
            for (int i = 0; i < names.size(); i++) {
                if (i > 0) condition.append(" OR ");
                condition.append(names.get(i)).append(" LIKE {").append(args.size()).append("}");
                args.add("%" + color.strip() + "%");
            }
            condition.append(")");
        }
        if (StringUtils.isNotBlank(itemKeyword)) {
            if (itemIds.isEmpty()) {
                wrapper.isNull(TradeOrderEntity::getId);
                return;
            }
            condition.append(" AND d.item_id IN (");
            for (int i = 0; i < itemIds.size(); i++) {
                if (i > 0) condition.append(',');
                condition.append("{").append(args.size()).append("}");
                args.add(itemIds.get(i));
            }
            condition.append(")");
        }
        wrapper.exists(condition.toString(), args.toArray());
    }

    /** 在同一明细子查询中复核已关联 PO 的来源范围，避免筛选推断被隐藏的生产 PO。 */
    private void filterSource(StringBuilder sql, List<Object> args, ResolvedDataScope scope) {
        if (scope == null || scope.kind() == ResolvedDataScope.Kind.NONE) {
            sql.append(" AND d.source_order_id IS NULL");
            return;
        }
        sql.append(" AND (d.source_order_id IS NULL OR EXISTS (SELECT 1 FROM trade_order s")
                .append(" WHERE s.id=d.source_order_id AND s.kind='PRODUCTION_ORDER' AND s.deleted=0 AND s.status<>'CANCELLED'");
        boolean self = scope.kind() == ResolvedDataScope.Kind.SELF || scope.kind() == ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS;
        boolean departments = scope.kind() == ResolvedDataScope.Kind.DEPARTMENTS || scope.kind() == ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS;
        if (self || departments) {
            sql.append(" AND (");
            if (self) {
                sql.append("s.create_by={").append(args.size()).append("}");
                args.add(scope.userId());
            }
            if (departments) {
                if (self) sql.append(" OR ");
                sql.append("s.department_id IN (");
                for (int i = 0; i < scope.departmentIds().size(); i++) {
                    if (i > 0) sql.append(',');
                    sql.append("{").append(args.size()).append("}");
                    args.add(scope.departmentIds().get(i));
                }
                sql.append(")");
            }
            sql.append(")");
        }
        sql.append("))");
    }

    private void require(boolean allowed) {
        if (!allowed) throw new BusinessException(UserErrorCode.NO_PERMISSION, "无权使用此筛选条件");
    }
}
