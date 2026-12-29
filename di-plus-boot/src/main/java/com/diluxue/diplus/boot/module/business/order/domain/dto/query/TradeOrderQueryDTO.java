package com.diluxue.diplus.boot.module.business.order.domain.dto.query;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.enums.SqlKeyword;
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

    /** 绑定生产周期方案名表头列标识。 */
    private static final String PERIOD_NAME_FIELD = "periodName";

    /** 周期排序表达式的 MyBatis 参数前缀，避免与框架生成的 MPGENVAL 键冲突。 */
    private static final String PERIOD_SORT_PARAM_PREFIX = "APS_PERIOD_SORT_";

    /** 仅匹配有权查看的业务字段，调用方必须追加类型、部门与创建人范围。 */
    public LambdaQueryWrapper<TradeOrderEntity> toWrapper(List<Long> itemIds, ResolvedDataScope sourceScope) {
        return toWrapper(itemIds, sourceScope, null, false);
    }

    /**
     * 构造受控查询条件，并在生产订单中按来源周期可见规则隔离绑定方案名的关键词、表头筛选与排序。
     *
     * 执行流程：步骤一 -> 校验并组装单头日期、状态、申购类型、往来单位及明细条件 ->
     * 步骤二 -> 为生产订单构建统一的绑定方案名可见表达式（不可见绑定方案视作 NULL，未绑定历史文本保留） ->
     * 步骤三 -> 对关键词搜索与表头筛选/排序应用该可见表达式，再追加默认稳定排序。
     *
     * @param itemIds       按物料或款号关键词匹配的档案主键列表
     * @param sourceScope   采购按 PO 筛选时的来源生产订单数据范围
     * @param periodScope   生产订单关联生产周期的只读数据范围
     * @param canReadPeriod 当前用户是否具备生产周期查询权及周期名称查看权
     * @return 尚未追加单头类型与单头数据范围的查询包装器
     */
    public LambdaQueryWrapper<TradeOrderEntity> toWrapper(List<Long> itemIds, ResolvedDataScope sourceScope,
                                                          ResolvedDataScope periodScope, boolean canReadPeriod) {
        // 读取当前请求的字段权限注册表，控制单头与明细可见筛选分支
        var fields = FieldAccess.current();
        // 初始化单表查询条件构造器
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
        // 应用明细行关联筛选条件（PO、颜色、物料或款号）
        filterLines(wrapper, fields, itemIds, sourceScope);
        // 判断当前入口是否为生产订单，仅生产订单需要按排产周期可见性隔离绑定方案名
        boolean production = OrderKind.current() == OrderKind.PRODUCTION_ORDER;
        // 构建生产订单绑定方案名的统一可见 SQL 表达式及绑定参数
        PeriodVisibility periodVisibility = production ? buildPeriodVisibility(periodScope, canReadPeriod) : null;
        // 清理关键词首尾空白，避免全空词构造无效 OR 条件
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
            var searchKeys = production
                    ? List.of("orderNo", "externalNo", "difficulty", "priority", "wave", "orderClass", PERIOD_NAME_FIELD, "sizeUnit")
                    : List.of("orderNo", "externalNo", "onlineOrderNo", "purchaseSeason", "purchaseWave", "paymentStages");
            // 仅保留当前用户有权查看的搜索字段，生产订单的 periodName 分支改走来源可见表达式
            var visibleKeys = searchKeys.stream()
                    .filter(key -> fields.canView("fabricPurchase", key)).toList();
            if (visibleKeys.isEmpty()) wrapper.isNull(TradeOrderEntity::getId);
            else wrapper.and(group -> {
                for (String key : visibleKeys) {
                    if (production && PERIOD_NAME_FIELD.equals(key)) {
                        // 仅限制绑定方案名分支，不影响同订单其他可见字段命中
                        applyVisiblePeriodLike(group.or(), periodVisibility, "%" + term + "%");
                    } else {
                        group.or().like(columns.get(key), term);
                    }
                }
            });
        }
        // 统一校验并应用表头筛选与表头排序，确保 periodName 使用同一来源可见表达式
        applyHeaderConditions(wrapper, columns, production, periodVisibility);
        return wrapper.orderByDesc(TradeOrderEntity::getCreateTime, TradeOrderEntity::getId);
    }

    /**
     * 校验并应用表头筛选与表头排序；生产订单的 periodName 列使用来源可见表达式替代裸列。
     *
     * 执行流程：步骤一 -> 若非生产订单或未涉及 periodName 表头条件，直接委托 PageUtil.applyHeaders ->
     * 步骤二 -> 否则先调用 PageUtil.validateHeaders 整体验证全部表头白名单、权限与方向 ->
     * 步骤三 -> 拆分非 periodName 条件交由 PageUtil.applyHeaders 处理，再对 periodName 筛选和排序分别绑定同一可见表达式。
     *
     * @param wrapper          当前单据查询条件
     * @param columns          页面列到实体属性的映射表
     * @param production       当前是否为生产订单入口
     * @param periodVisibility 生产订单绑定方案名可见表达式
     */
    private void applyHeaderConditions(LambdaQueryWrapper<TradeOrderEntity> wrapper,
                                       Map<String, SFunction<TradeOrderEntity, ?>> columns,
                                       boolean production,
                                       PeriodVisibility periodVisibility) {
        // 判断本次表头筛选或排序是否涉及 periodName 列
        boolean hasPeriodFilter = production && getHeaderFilters() != null
                && getHeaderFilters().stream().anyMatch(f -> f != null && PERIOD_NAME_FIELD.equals(f.getField()));
        boolean hasPeriodSort = production && getHeaderSort() != null
                && PERIOD_NAME_FIELD.equals(getHeaderSort().getField());
        if (!hasPeriodFilter && !hasPeriodSort) {
            // 未触及生产订单方案名列时，直接沿用通用表头逻辑
            PageUtil.applyHeaders(this, wrapper, columns);
            return;
        }
        // 先整体校验原始表头请求的全部字段白名单、重复项、查看权及排序方向
        PageUtil.validateHeaders(this);
        // 构造不含 periodName 的副本交给公共表头工具，不修改原始请求对象
        TradeOrderQueryDTO ordinary = new TradeOrderQueryDTO();
        if (getHeaderFilters() != null) {
            ordinary.setHeaderFilters(getHeaderFilters().stream()
                    .filter(f -> !PERIOD_NAME_FIELD.equals(f.getField())).toList());
        }
        if (!hasPeriodSort) {
            ordinary.setHeaderSort(getHeaderSort());
        }
        PageUtil.applyHeaders(ordinary, wrapper, columns);
        if (hasPeriodFilter) {
            for (HeaderFilter filter : getHeaderFilters()) {
                if (!PERIOD_NAME_FIELD.equals(filter.getField())) continue;
                // 按 PageUtil 相同规则转义通配符，使表头筛选按字面匹配可见方案名
                String escaped = filter.getTerm().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
                applyVisiblePeriodLike(wrapper, periodVisibility, "%" + escaped + "%");
            }
        }
        if (hasPeriodSort) {
            // 使用同一可见表达式进行排序（不可见绑定方案名视作 NULL），参数经 MyBatis 安全绑定
            String sortSql = bindOrderExpression(wrapper, periodVisibility);
            wrapper.getExpression().add(SqlKeyword.ORDER_BY, () -> sortSql,
                    Boolean.TRUE.equals(getHeaderSort().getAsc()) ? SqlKeyword.ASC : SqlKeyword.DESC);
        }
    }

    /**
     * 构造生产订单绑定方案名的统一可见 SQL 表达式及绑定参数列表。
     *
     * 执行流程：步骤一 -> 若无周期查询权、无周期名称查看权或周期范围为 NONE，仅放行未绑定历史纯文本（period_id IS NULL） ->
     * 步骤二 -> 若周期范围为 ALL，放行未绑定或关联有效周期记录 ->
     * 步骤三 -> 若周期范围为本人、部门或组合范围，以参数占位符构造 EXISTS 子查询限定可见周期。
     *
     * @param periodScope   当前用户 APS_PERIOD 读数据范围
     * @param canReadPeriod 当前用户是否具备 aps:period:query 与 apsPeriod.name 查看权
     * @return 带参数占位符的可见方案名表达式及参数值列表
     */
    private static PeriodVisibility buildPeriodVisibility(ResolvedDataScope periodScope, boolean canReadPeriod) {
        if (!canReadPeriod || periodScope == null || periodScope.kind() == null
                || periodScope.kind() == ResolvedDataScope.Kind.NONE) {
            return new PeriodVisibility(
                    "CASE WHEN trade_order.period_id IS NULL THEN trade_order.period_name ELSE NULL END",
                    List.of());
        }
        if (periodScope.kind() == ResolvedDataScope.Kind.ALL) {
            return new PeriodVisibility(
                    "CASE WHEN trade_order.period_id IS NULL OR EXISTS ("
                            + "SELECT 1 FROM aps_period ap WHERE ap.id = trade_order.period_id AND ap.deleted = 0"
                            + ") THEN trade_order.period_name ELSE NULL END",
                    List.of());
        }
        // 判断本人与部门范围分支是否具备有效绑定参数，缺失参数时降级为仅未绑定历史文本可见
        boolean hasSelf = (periodScope.kind() == ResolvedDataScope.Kind.SELF
                || periodScope.kind() == ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS)
                && periodScope.userId() != null;
        boolean hasDepartments = (periodScope.kind() == ResolvedDataScope.Kind.DEPARTMENTS
                || periodScope.kind() == ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS)
                && periodScope.departmentIds() != null && !periodScope.departmentIds().isEmpty();
        if (!hasSelf && !hasDepartments) {
            return new PeriodVisibility(
                    "CASE WHEN trade_order.period_id IS NULL THEN trade_order.period_name ELSE NULL END",
                    List.of());
        }
        // 按参数序号顺序收集 EXISTS 子查询绑定值
        List<Object> args = new ArrayList<>();
        StringBuilder sql = new StringBuilder(
                "CASE WHEN trade_order.period_id IS NULL OR EXISTS ("
                        + "SELECT 1 FROM aps_period ap WHERE ap.id = trade_order.period_id AND ap.deleted = 0 AND (");
        if (hasSelf) {
            sql.append("ap.create_by = {").append(args.size()).append('}');
            args.add(periodScope.userId());
        }
        if (hasDepartments) {
            if (hasSelf) sql.append(" OR ");
            sql.append("ap.department_id IN (");
            for (int i = 0; i < periodScope.departmentIds().size(); i++) {
                if (i > 0) sql.append(',');
                sql.append('{').append(args.size()).append('}');
                args.add(periodScope.departmentIds().get(i));
            }
            sql.append(')');
        }
        sql.append(")) THEN trade_order.period_name ELSE NULL END");
        return new PeriodVisibility(sql.toString(), List.copyOf(args));
    }

    /**
     * 对可见方案名表达式追加参数化 LIKE 谓词。
     *
     * 执行流程：步骤一 -> 复制可见表达式参数并追加 LIKE 模式串 ->
     * 步骤二 -> 通过 LambdaQueryWrapper.apply 绑定全部参数并生成 LIKE 条件。
     *
     * @param wrapper          目标查询条件包装器
     * @param periodVisibility 可见方案名表达式与基础参数
     * @param pattern          带通配符的 LIKE 匹配值
     */
    private static void applyVisiblePeriodLike(LambdaQueryWrapper<TradeOrderEntity> wrapper,
                                               PeriodVisibility periodVisibility,
                                               String pattern) {
        // 组合前置范围参数与末尾 LIKE 模式参数
        List<Object> params = new ArrayList<>(periodVisibility.args().size() + 1);
        params.addAll(periodVisibility.args());
        params.add(pattern);
        // 使用 apply 参数占位符绑定全部值，避免直接拼接用户输入或主键
        wrapper.apply(periodVisibility.sql() + " LIKE {" + periodVisibility.args().size() + "}", params.toArray());
    }

    /**
     * 将可见方案名表达式中的序号占位符注册到 Wrapper 参数表，生成可用于 ORDER BY 的参数化 SQL 片段。
     *
     * 执行流程：步骤一 -> 读取当前 Wrapper 的参数映射与别名 ->
     * 步骤二 -> 将每个序号占位符替换为独立命名参数引用并写入参数值 ->
     * 步骤三 -> 返回可直接加入 ORDER BY 段的安全表达式。
     *
     * @param wrapper          当前查询条件包装器
     * @param periodVisibility 可见方案名表达式与基础参数
     * @return 完成参数占位符绑定的 ORDER BY 表达式
     */
    private static String bindOrderExpression(LambdaQueryWrapper<TradeOrderEntity> wrapper,
                                              PeriodVisibility periodVisibility) {
        // 读取可见表达式模板，无参数时直接返回
        String expression = periodVisibility.sql();
        if (periodVisibility.args().isEmpty()) {
            return expression;
        }
        // 获取 Wrapper 别名与参数容器，将每个范围参数登记为独立命名键
        String alias = wrapper.getParamAlias();
        Map<String, Object> pairs = wrapper.getParamNameValuePairs();
        for (int i = 0; i < periodVisibility.args().size(); i++) {
            String paramKey = PERIOD_SORT_PARAM_PREFIX + i;
            pairs.put(paramKey, periodVisibility.args().get(i));
            expression = expression.replace("{" + i + "}", "#{" + alias + ".paramNameValuePairs." + paramKey + "}");
        }
        return expression;
    }

    /**
     * 生产订单绑定方案名可见 SQL 表达式与参数载体。
     *
     * @param sql  使用 {@code {0}} 序号占位的 CASE WHEN 表达式
     * @param args 对应占位符的参数值列表
     */
    private record PeriodVisibility(String sql, List<Object> args) {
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
