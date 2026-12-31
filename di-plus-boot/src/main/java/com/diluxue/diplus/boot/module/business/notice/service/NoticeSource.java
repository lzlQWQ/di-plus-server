package com.diluxue.diplus.boot.module.business.notice.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationAllocationDao;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationLineDao;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationLine;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationReferences;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.notice.controller.admin.NoticeController.OptionQuery;
import com.diluxue.diplus.boot.module.business.notice.dao.NoticeSourceDao;
import com.diluxue.diplus.boot.module.business.notice.domain.entity.NoticeDocument;
import com.diluxue.diplus.boot.module.business.order.dao.OrderLineDao;
import com.diluxue.diplus.boot.module.business.order.dao.ProductionBomDao;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.dto.query.MaterialPlanQueryDTO;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.ProductionBomEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.service.impl.MaterialPlanService;
import com.diluxue.diplus.boot.module.business.order.service.impl.OrderBomPolicies;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;
import org.springframework.stereotype.Service;

import static com.diluxue.diplus.boot.module.business.order.service.OrderKind.PRODUCTION_ORDER;
import static com.diluxue.diplus.boot.module.business.order.service.OrderReferences.check;
import static java.math.BigDecimal.ZERO;

/**
 * 面辅料通知与生产计划、制单和外协工单的来源交集。选单、工作簿及保存统一使用来源权限和占用。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Service
@RequiredArgsConstructor
public class NoticeSource {
    /** 生产、物料加工与外协加工三类来源中，只有生产来源允许附加制单。 */
    private static final String PLAN = NoticeKind.Source.plan.name();
    /** 候选仅按权限返回首批，用户可通过单号缩小范围。 */
    private static final int LIMIT = 100;
    /** 外协根单只有已审核状态能被转出。 */
    private static final String APPROVED = "APPROVED";
    /** 外协领用只能取耗用物料行，排除本工单产出。 */
    private static final String BOM = "BOM";
    private final FieldAccess fields;
    private final DataScopeOperations scopes;
    private final TradeOrderDao orders;
    private final OrderLineDao details;
    private final ProductionBomDao bom;
    private final MaterialPlanService plans;
    private final MpsService mps;
    private final CooperationDocumentDao cooperation;
    private final CooperationLineDao lines;
    private final CooperationReferences references;
    private final CooperationAllocationDao allocations;
    private final MaterialItemDao materials;
    private final NoticeSourceDao usage;
    private final AutomationService automation;
    /** 独立领用只经原仓库和款号授权选料。 */
    private final NoticeIndependent independent;

    /** 可供通知回显的来源单号、可选制单号和按稳定键组织的授权明细。 */
    public record Source(String label, String mpsLabel, Map<String, Demand> rows) {}

    /** 需求行额按来源口径计算，领料实际核对真实物料、规格、色号和单位。 */
    public record Demand(String key, String label, Long materialId, String materialLabel,
                         String spec, String color, String unit, BigDecimal remaining, String colorName, String batch) {
        /** 原生产需求仍按原色名核对历史采购行，不指定库存批号。 */
        public Demand(String key, String label, Long materialId, String materialLabel,
                      String spec, String color, String unit, BigDecimal remaining, String colorName) {
            this(key, label, materialId, materialLabel, spec, color, unit, remaining, colorName, null);
        }

        /** 对没有色名快照的外协工单 -> 保留空色名，禁止用档案猜测。 */
        public Demand(String key, String label, Long materialId, String materialLabel,
                      String spec, String color, String unit, BigDecimal remaining) {
            this(key, label, materialId, materialLabel, spec, color, unit, remaining, null);
        }
    }

    /** 只按当前执行身份判定操作 -> 一旦无权立即终止，错误不含已选单号。 */
    private static void grant(String permission) {
        // Web 与 API 共用已绑定会话，代办人员不能越过本次授权。
        var user = RequestUtil.getRequestUser();
        // 当前用户和授权明细必须属于同一请求。
        var grants = RequestUtil.getUserPermission();
        // 仅平台管理员免查列表。
        require(user != null && (Boolean.TRUE.equals(user.getAdministratorFlag())
                || grants != null && grants.getPermissionList() != null && grants.getPermissionList().contains(permission)));
    }

    /** 对权限和范围统一失败 -> 不区分记录不存在、撤权和跨部门。 */
    private static void require(boolean valid) {
        if (!valid) throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对领料通知的来源、字段权限和可见范围");
    }

    /** 对拼接标签、推导数量依赖的每个来源字段分别校验 -> 缺一即拒绝。 */
    private void see(String resource, String... keys) {
        // 无查看权时不能由选项或工作簿反查。
        require(Arrays.stream(keys).allMatch(key -> fields.canView(resource, key)));
    }

    /** 来源表头须有可查看的上游入口，制单只接受生产订单授权。记录范围仍由 headers 逐单核对。 */
    void requireHeaderAccess(NoticeKind kind, boolean productionOnly) {
        if (productionOnly) {
            access(kind, PLAN);
            return;
        }
        for (var type : NoticeKind.Source.values()) {
            try {
                access(kind, type.name());
                return;
            } catch (BusinessException denied) {
                // 同一来源编号列可能只允许其中一种入口。
            }
        }
        require(false);
    }

    /** 校验通知的来源入口 -> 生产单复核计划与原单权限，外协单按固定两类根单分流。 */
    private void access(NoticeKind kind, String type) {
        // 来源类型也参与筛选，必须同时可见。
        grant(kind.permission + "query");
        see(kind.resource, "sourceType", "sourceId");
        if (NoticeKind.Source.independent(type)) {
            grant("stock:otherout:query");
            grant("basic:warehouse:query");
            see(kind.resource, "warehouseId");
            see("basicWarehouse", "code", "name");
            see("stockOtherout", "warehouseId", "status");
            RequestUtil.requireOpenRoute("GET /openapi/stock/otherout/options/{field}");
            if ("style".equals(type)) {
                grant("product:item:query");
                see("productItem", "code", "designFlag", "materials", "disabledFlag");
            }
            return;
        }
        if (PLAN.equals(type)) {
            // 原始单号和状态不能由订单物料计划权限替代。
            grant("order:materialplan:query");
            grant("order:productionorder:query");
            see("materialPlan", "orderNo");
            see(PRODUCTION_ORDER.resource, "orderNo", "status");
        } else {
            // 禁止使用其他同表外协种类作为上游。
            check(CooperationKind.process.name().equals(type) || CooperationKind.material.name().equals(type),
                    "请选择生产、外协或物料加工来源");
            // 已通过来源白名单，以下操作不接受任意枚举名称。
            var from = CooperationKind.valueOf(type);
            grant(from.permission + "query");
            see(from.resource, "number", "status");
        }
    }

    /** 单条来源或单号搜索 -> 与批量单头共用原始记录范围。 */
    private List<TradeOrderEntity> production(Long id, String keyword, boolean live) {
        // 只在单号搜索时允许没有明确来源主键。
        return productionBatch(id == null ? null : List.of(id), keyword, live);
    }

    /** 受控查询生产单 -> 历史显示允许旧状态，写入及候选只取已审、财审且无待审调整的订单。 */
    private List<TradeOrderEntity> productionBatch(List<Long> ids, String keyword, boolean live) {
        // 不读取成本、售价等无关字段。
        if (live) see(PRODUCTION_ORDER.resource, "adjustmentStatus");
        // 检索生产单号只读取有权主单的最少字段。
        var filter = Wrappers.lambdaQuery(TradeOrderEntity.class)
                .select(TradeOrderEntity::getId, TradeOrderEntity::getOrderNo)
                .eq(TradeOrderEntity::getKind, PRODUCTION_ORDER.name())
                .in(ids != null, TradeOrderEntity::getId, ids)
                .like(StringUtils.isNotBlank(keyword), TradeOrderEntity::getOrderNo, keyword)
                .in(live, TradeOrderEntity::getStatus, APPROVED, "FINANCED")
                .and(live, w -> w.isNull(TradeOrderEntity::getAdjustmentStatus)
                        .or().ne(TradeOrderEntity::getAdjustmentStatus, "PENDING"))
                .orderByDesc(TradeOrderEntity::getCreateTime, TradeOrderEntity::getId);
        // 只用原部门和创建人范围，不扩展人员关联查看权。
        return orders.selectPage(new Page<>(1, LIMIT, false),
                scopes.query(filter, PRODUCTION_ORDER.scope, TradeOrderEntity::getDepartmentId)).getRecords();
    }

    /** 单笔工单查询 -> 复用批量工单筛选，保留仓库权限。 */
    private List<CooperationDocument> external(CooperationKind from, Long id, String keyword, boolean live) {
        // 只在单号搜索时允许没有明确工单主键。
        return externalBatch(from, id == null ? null : List.of(id), keyword, live);
    }

    /** 按原业务类型限定外协工单 -> 检查单头权限及仓库授权 -> 返回可见根单。 */
    private List<CooperationDocument> externalBatch(CooperationKind from, List<Long> ids, String keyword, boolean live) {
        // 只取选择器和后续来源校验所需的字段。
        var filter = Wrappers.lambdaQuery(CooperationDocument.class)
                .select(CooperationDocument::getId, CooperationDocument::getNumber, CooperationDocument::getWarehouseId,
                        CooperationDocument::getProductionId)
                .eq(CooperationDocument::getKind, from.name()).in(ids != null, CooperationDocument::getId, ids)
                .eq(live, CooperationDocument::getStatus, APPROVED)
                .like(StringUtils.isNotBlank(keyword), CooperationDocument::getNumber, keyword)
                .orderByDesc(CooperationDocument::getCreateTime, CooperationDocument::getId);
        // 原始部门和创建人范围先取交集，受仓库控制的历史工单再复核仓库。
        return cooperation.selectPage(new Page<>(1, LIMIT, false),
                scopes.query(filter, from.scope, CooperationDocument::getDepartmentId)).getRecords()
                .stream().filter(doc -> doc.warehouseId == null || references.canSeeWarehouse(doc.warehouseId)).toList();
    }

    /** 校验查询和字段 -> 根据来源类别检查原单记录范围，筛选时保留已作废通知的历史来源。 */
    public void requireSource(NoticeKind kind, String type, Long id) {
        // 不允许无条件查询来试探授权。
        access(kind, type);
        if (NoticeKind.Source.independent(type)) {
            require(id != null && independent.headers(kind, type, List.of(id), null, false, false).containsKey(id));
            return;
        }
        require(id != null && (PLAN.equals(type) ? !production(id, null, false).isEmpty()
                : !external(CooperationKind.valueOf(type), id, null, false).isEmpty()));
    }

    /** 读取授权制单 -> 制单与生产订单必须是同一来源，保存时锁制单。 */
    private MpsService.Source dispatch(NoticeKind kind, NoticeDocument doc, boolean lock, boolean history) {
        if (doc.mpsId == null) return null;
        // 不能对外协来源伪造制单，不能借制单字段推导无权制单的余量。
        require(PLAN.equals(doc.sourceType));
        see(kind.resource, "mpsId");
        // 此处沿用制单领域的范围、版本、审核和 BOM 校验。
        var snapshot = history ? mps.historySource(doc.mpsId) : mps.source(doc.mpsId, lock);
        require(snapshot != null && doc.sourceId.equals(snapshot.productionId()));
        return snapshot;
    }

    /** 仅查询单头 -> 原单标签受范围限制 -> 有权制单附加显示，不展开明细。 */
    public Source header(NoticeKind kind, NoticeDocument doc) {
        // 历史来源不以当前可领状态筛选。
        access(kind, doc.sourceType);
        require(doc.sourceId != null);
        if (NoticeKind.Source.independent(doc.sourceType)) {
            NoticeIndependent.checkHeader(doc);
            var label = independent.headers(kind, doc.sourceType, List.of(doc.sourceId), null, false, false).get(doc.sourceId);
            require(label != null);
            return new Source(label, null, Map.of());
        }
        if (PLAN.equals(doc.sourceType)) {
            // 先查原生产单，防止从制单反查不可见生产订单。
            var orders = production(doc.sourceId, null, false);
            require(!orders.isEmpty());
            // 单头同时带制单号时复核归属。
            var snapshot = dispatch(kind, doc, false, true);
            return new Source(orders.getFirst().getOrderNo(), snapshot == null ? null : snapshot.number(), Map.of());
        }
        // 外协单只能走对应档案范围。
        var found = external(CooperationKind.valueOf(doc.sourceType), doc.sourceId, null, false);
        require(!found.isEmpty() && doc.mpsId == null);
        return new Source(found.getFirst().number, null, Map.of());
    }

    /**
     * 已授权通知列表按来源类型分组 -> 按批校验原业务及仓库授权 -> 逐条核对生产制单归属。
     * 仅名单中的通知可展示关联单号或用于工作簿，撤权时其余授权记录不受影响。
     */
    public Map<Long, Source> headers(NoticeKind kind, List<NoticeDocument> documents) {
        // 结果按通知主键定位，同一订单可对应不同制单。
        Map<Long, Source> result = new HashMap<>();
        for (var type : NoticeKind.Source.values()) {
            // 只处理已从本通知范围查出的真实单据，绝不根据客户端提交的记录扩展范围。
            var group = documents.stream().filter(doc -> kind.name().equals(doc.kind) && type.name().equals(doc.sourceType)
                    && doc.sourceId != null).toList();
            if (group.isEmpty()) continue;
            try {
                // 每种来源先核菜单与字段权，缺权时该分组不返回任何关联。
                access(kind, type.name());
            } catch (BusinessException denied) {
                // 来源权限缺失仅隐藏该类关联，不影响其他已授权来源。
                continue;
            }
            // 限定 IN 参数数目；同批重复来源只查一次。
            for (int start = 0; start < group.size(); start += LIMIT) {
                // 与选单接口沿用同样的上限，避免截断有权来源。
                var batch = group.subList(start, Math.min(group.size(), start + LIMIT));
                var ids = batch.stream().map(doc -> doc.sourceId).distinct().toList();
                // 同一批只属于一种来源，不在生产和外协之间复用相同数值主键。
                var labels = NoticeKind.Source.independent(type.name())
                        ? independent.headers(kind, type.name(), ids, null, false, false)
                        : type == NoticeKind.Source.plan
                        ? productionBatch(ids, null, false).stream()
                            .collect(Collectors.toMap(TradeOrderEntity::getId, TradeOrderEntity::getOrderNo))
                        : externalBatch(CooperationKind.valueOf(type.name()), ids, null, false).stream()
                            .collect(Collectors.toMap(CooperationDocument::getId, CooperationDocument::getNumber));
                // 仅对授权生产单批量加载制单标签，外协不识别制单键。
                var dispatched = type == NoticeKind.Source.plan ? history(kind, batch, labels) : Map.<Long, MpsService.Source>of();
                for (var doc : batch) {
                    // 来源单和制单都必须可见，不得由来源标签反推出无权制单。
                    var label = labels.get(doc.sourceId);
                    if (label == null) continue;
                    if (doc.mpsId == null) {
                        result.put(doc.id, new Source(label, null, Map.of()));
                    } else {
                        // 原单允许多次拆分，每份制单只能对应唯一的生产订单。
                        var snapshot = dispatched.get(doc.mpsId);
                        if (snapshot != null && doc.sourceId.equals(snapshot.productionId())) {
                            result.put(doc.id, new Source(label, snapshot.number(), Map.of()));
                        }
                    }
                }
            }
        }
        return result;
    }

    /** 提取本批生产单有权制单键 -> 批量复核制单自身范围，授权撤销时仅隐藏带制单的通知来源。 */
    private Map<Long, MpsService.Source> history(NoticeKind kind, List<NoticeDocument> documents, Map<Long, String> labels) {
        // 制单字段无权时禁止依赖主键推导制单。
        if (!fields.canView(kind.resource, "mpsId")) return Map.of();
        // 不向制单服务请求不可见生产单的任何关联。
        var ids = documents.stream().filter(doc -> doc.mpsId != null && labels.containsKey(doc.sourceId))
                .map(doc -> doc.mpsId).collect(Collectors.toSet());
        if (ids.isEmpty()) return Map.of();
        try {
            // 权限和历史有效性由制单模块统一校验。
            return mps.historySources(ids);
        } catch (BusinessException denied) {
            // 禁止在未授权时以原始制单键作展示文案。
            return Map.of();
        }
    }

    /** 返回前端可选键 -> 关联主键统一转字符串保留长整数。 */
    private static Map<String, Object> option(Long id, String label) {
        // 单号是来源唯一业务标签，不拼接无关字段。
        return Map.of("value", id.toString(), "label", label);
    }

    /** 按授权类别查来源单或制单 -> 限定编辑草稿 -> 加载并裁剪需求行，查询时不锁数据。 */
    public List<Map<String, Object>> options(NoticeKind kind, OptionQuery query) {
        // 计划候选和转出复用原物料计划转单授权。
        access(kind, query.sourceType());
        if (PLAN.equals(query.sourceType())) grant("order:materialplan:transfer");
        // 仅对当前可见的业务标签做匹配。
        var keyword = StringUtils.trimToEmpty(query.keyword());
        if ("sourceId".equals(query.field())) {
            if (NoticeKind.Source.independent(query.sourceType())) {
                var ids = query.sourceId() == null ? null : List.of(query.sourceId());
                return independent.headers(kind, query.sourceType(), ids, keyword, true, false).entrySet().stream()
                        .map(entry -> option(entry.getKey(), entry.getValue())).toList();
            }
            // 生产订单含待审调整的不允许产生新占量。
            if (PLAN.equals(query.sourceType())) return production(query.sourceId(), keyword, true).stream()
                    .map(h -> option(h.getId(), h.getOrderNo())).toList();
            // 两类外协入口在 access 中已通过白名单限定。
            return external(CooperationKind.valueOf(query.sourceType()), query.sourceId(), keyword, true).stream()
                    .map(h -> option(h.id, h.number)).toList();
        }
        // 子选项只能在指定父单下请求。
        check(query.sourceId() != null, "请先选择领料来源单");
        if ("mpsId".equals(query.field())) {
            // 制单不能在其他生产订单或外协单下搜索。
            see(kind.resource, "mpsId");
            require(PLAN.equals(query.sourceType()) && !production(query.sourceId(), null, true).isEmpty());
            // 制单领域校验其自身范围，制单号始终按文字搜索。
            return mps.choices(query.sourceId()).stream()
                    .filter(h -> query.sourceId().equals(h.productionId()) && Strings.CI.contains(h.number(), keyword))
                    .map(h -> option(h.id(), h.number())).toList();
        }
        // 无权查看余量时禁止借筛选「有余额」探测其他部门的占用。
        check("demand".equals(query.field()), "不支持此领料选项");
        see(kind.resource, "lines", "demand", "remaining", "quantity", "materialId");
        // 编辑仅能排除本人有权且仍处草稿状态的同类通知。
        var doc = new NoticeDocument();
        // NoticeService.options 已验证该通知属于当前入口、仓库、可写范围和草稿状态。
        doc.id = query.id();
        // 只根据服务端重新定位过的来源读取授权物料。
        doc.sourceType = query.sourceType();
        doc.sourceId = query.sourceId();
        doc.mpsId = query.mpsId();
        doc.warehouseId = query.warehouseId();
        // 先按可见物料、需求标签过滤，再提供候选；已转或无可领数量留给历史详情显示。
        return read(kind, doc, false, true).rows().values().stream().filter(row -> row.remaining().signum() > 0)
                .filter(row -> Strings.CI.contains(row.label(), keyword)
                        || Strings.CI.contains(row.materialLabel(), keyword) || row.key().equals(keyword))
                .map(row -> option(kind, row)).toList();
    }

    /** 写入已授权的基本候选 -> 再逐字段裁剪规格、色号和单位。 */
    private Map<String, Object> option(NoticeKind kind, Demand row) {
        // 键使用来源主键组合，标签只含有权看到的业务信息。
        Map<String, Object> option = new LinkedHashMap<>();
        // 数量按十进制字符串提供，避免浏览器丢失精度。
        option.put("value", row.key());
        option.put("label", row.label());
        option.put("materialId", row.materialId().toString());
        option.put("materialIdLabel", row.materialLabel());
        option.put("remaining", row.remaining().stripTrailingZeros().toPlainString());
        // 相邻列的读取授权不能互相替代。
        if (fields.canView(kind.resource, "spec")) option.put("spec", row.spec());
        if (fields.canView(kind.resource, "color")) option.put("color", row.color());
        if (fields.canView(kind.resource, "unit")) option.put("unit", row.unit());
        return option;
    }

    /** 详情只读回显 -> 保存、审核、配库及转单时启用锁与有效性复核。 */
    public Source load(NoticeKind kind, NoticeDocument doc, boolean lock) {
        // 只读允许已停用档案回显；写入锁及选择器只接收有效来源。
        return read(kind, doc, lock, lock);
    }

    /** 检查原始来源 -> 写时锁定后重读 -> 按授权加载面料或辅料的生产、外协用量。 */
    private Source read(NoticeKind kind, NoticeDocument doc, boolean lock, boolean live) {
        // 锁及额度均以本次请求身份的原始范围为准。
        access(kind, doc.sourceType);
        require(doc.sourceId != null);
        // 两类业务的档案权限完全隔离。
        var archive = MaterialArchive.of(kind == NoticeKind.accessory);
        grant(archive.permission + "query");
        see(archive.resource, "code", "name");
        if (NoticeKind.Source.independent(doc.sourceType)) {
            grant("supply:inbound:inventory");
            see("stockOtherout", "lines", "lotId", "materialId", "quantity", "available", "spec", "color", "unit");
            see("supplyInbound", "warehouseId", "materialId", "batch", "quantity", "available", "spec", "color", "unit");
            see(archive.resource, "colors", "specifications", "purchaseUnitId");
            see(kind.resource, "lines", "demand", "quantity", "materialId", "spec", "color", "unit", "lotId", "allocations");
            if (live) see(kind.resource, "remaining");
            return independent.read(kind, doc, lock, live, ids -> labels(archive, ids, live));
        }
        if (PLAN.equals(doc.sourceType)) {
            // 计划详情允许查看，生成占用必须额外授权。
            if (live) grant("order:materialplan:transfer");
            if (lock) {
                // 先验生产单原范围，再串行通知与直接领料并清除旧查询缓存。
                require(!production(doc.sourceId, null, true).isEmpty() && usage.lockPlan(doc.sourceId) != null);
            }
            // 复核等待锁期间发生的调整、撤审及授权变化。
            var heads = production(doc.sourceId, null, live);
            require(!heads.isEmpty());
            // 先生产再制单，防止不同来源同时预占同一需求。
            var snapshot = dispatch(kind, doc, lock, !live && NoticeKind.Status.VOID.name().equals(doc.status));
            return plan(doc, archive, heads.getFirst().getOrderNo(), snapshot, live);
        }
        // 外协根单不得借生产制单增加独立额度。
        require(doc.mpsId == null);
        var from = CooperationKind.valueOf(doc.sourceType);
        if (lock) {
            // 与直接外协领料和退料持有同一把来源单锁。
            require(!external(from, doc.sourceId, null, true).isEmpty() && cooperation.lock(doc.sourceId) != null);
        }
        // 锁后以最新状态检查来源并展开实际用料。
        var heads = external(from, doc.sourceId, null, live);
        require(!heads.isEmpty());
        return externalRows(heads.getFirst(), from, archive, live, doc.id);
    }

    /** 依据得到授权的上游明细集合 -> 按类型、部门、人员过滤物料 -> 仅返回可见的编码名称。 */
    private Map<Long, String> labels(MaterialArchive archive, List<Long> ids, boolean live) {
        // 空集合不能触发无条件物料查询。
        if (ids.isEmpty()) return Map.of();
        // 旧单按可见范围保留停用物料名称，新建不允许继续领用。
        var query = Wrappers.lambdaQuery(MaterialItemEntity.class)
                .select(MaterialItemEntity::getId, MaterialItemEntity::getCode, MaterialItemEntity::getName)
                .in(MaterialItemEntity::getId, ids).eq(MaterialItemEntity::getAccessoryFlag, archive.accessory())
                .eq(live, MaterialItemEntity::getDisabledFlag, false);
        // 仅取面料或辅料当前范围内的记录，排除跨类手工提交。
        return materials.selectList(scopes.query(query, archive.scope, MaterialItemEntity::getDepartmentId))
                .stream().collect(Collectors.toMap(MaterialItemEntity::getId, item -> item.getCode() + " · " + item.getName()));
    }

    /** 生产订单、BOM 行和成衣行三者组合 -> 与生产领料的 demand 键逐项对齐。 */
    private static String demand(Long order, Long bomId, Long styleLineId) {
        return order + "/" + bomId + "/" + styleLineId;
    }

    /** 净额度受生产计划及对应制单双重限制 -> 任一额度耗尽时按零处理。 */
    static BigDecimal remaining(BigDecimal planned, BigDecimal used, BigDecimal issuedForMps, BigDecimal mpsUsed) {
        // 订单的可领数与「可转申购量」口径独立，采购入库不影响已审用量上限。
        var left = planned.subtract(used);
        // 未绑定制单时只检查订单；制单分批下达还需扣除本批占用。
        return (issuedForMps == null ? left : left.min(issuedForMps.subtract(mpsUsed))).max(ZERO);
    }

    /** 按生产单或指定制单合并领料与未转通知 -> 仅排除当前单自身的原始占量。 */
    private Map<String, BigDecimal> occupied(NoticeDocument doc, Long mpsId) {
        // 跨部门合计只有数量，不向本次调用方返回下游单号。
        return usage.occupied(doc.sourceId, mpsId, doc.id).stream().collect(Collectors.toMap(
                row -> demand(doc.sourceId, row.bomId, row.styleLineId), row -> row.quantity));
    }
    /** 读取授权生产计划明细 -> 复核制单与批次 -> 按原始稳定行号组装授权来源。 */
    private Source plan(NoticeDocument doc, MaterialArchive archive, String number, MpsService.Source snapshot, boolean live) {
        // 从原生产行用量推导剩余可领量，避免取到被裁剪的规格后错误放宽配库维度。
        see("materialPlan", "lines");
        see("materialPlanLine", "sourceOrderNo", "itemId", "itemName", "accessoryFlag", "plannedQty",
                "issuedQty", "spec", "colorCode", "color", "unitName");
        see("productionOrderBom", "accessoryFlag", "materialName", "specName", "colorNumber", "unitName");
        see(archive.resource, "specifications", "colors", "processUnitId");
        // 直接复用生产单的适用 PO、配色及尺码匹配器，禁止手工拼完整笛卡尔积。
        var query = new MaterialPlanQueryDTO();
        query.setOrderId(doc.sourceId);
        query.setAccessoryFlag(archive.accessory());
        query.setPageNum(1L);
        query.setPageSize(1L);
        // 历史单据的来源已经失效时只保留已授权的原单标签。
        var headers = plans.queryPage(query).getList();
        if (headers.isEmpty()) {
            check(!live, "来源生产单已失效");
            return new Source(number, snapshot == null ? null : snapshot.number(), Map.of());
        }
        // 面料、辅料分别检查编码名称可见范围。
        var header = headers.getFirst();
        var candidates = header.getLines();
        // 通知草稿已占领料额度。选择和持锁保存均按公司开关复核，不能将被裁剪的审核要求当作免审。
        if (live && Boolean.TRUE.equals(automation.get(OrderBomPolicies.APPROVAL))) {
            see("materialPlan", "approvalRequired", "approved");
            if (!Boolean.TRUE.equals(header.getApproved())) {
                // 仅单行已审且具备该状态查看权的配码可领，历史回读及逆向释放保留原入口。
                see("materialPlanLine", "approved");
                candidates = candidates.stream().filter(line -> Boolean.TRUE.equals(line.getApproved())).toList();
            }
        }
        var names = labels(archive, candidates.stream().map(row -> row.getItemId()).distinct().toList(), live);
        // 下拉标签按真实单内序号定位，避免撤权后可见行重排造成 Excel 误匹配。
        var positions = details.selectList(Wrappers.lambdaQuery(OrderLineEntity.class)
                .select(OrderLineEntity::getId, OrderLineEntity::getPositionNo).eq(OrderLineEntity::getOrderId, doc.sourceId))
                .stream().collect(Collectors.toMap(OrderLineEntity::getId, OrderLineEntity::getPositionNo));
        // 生产明细与用料清单的原行号缺一不可。
        var indexes = bom.selectList(Wrappers.lambdaQuery(ProductionBomEntity.class)
                .select(ProductionBomEntity::getId, ProductionBomEntity::getPositionNo)
                .eq(ProductionBomEntity::getOrderId, doc.sourceId))
                .stream().collect(Collectors.toMap(ProductionBomEntity::getId, ProductionBomEntity::getPositionNo));
        // 订单总额度计所有制单和未指定制单的领料。
        var totals = occupied(doc, null);
        // 制单按分批下达的实际生产行单独限量，缺失用料不回退到订单全额。
        var batch = snapshot == null ? Map.<String, BigDecimal>of() : snapshot.materials().stream()
                .collect(Collectors.toMap(row -> demand(doc.sourceId, row.bomId(), row.styleLineId()),
                        MpsService.Bom::quantity, BigDecimal::add));
        // 已转领料沿实际有效下游扣减，作废目标释放相应行。
        var used = snapshot == null ? Map.<String, BigDecimal>of() : occupied(doc, snapshot.id());
        // 保留生产计划自己的顺序。
        Map<String, Demand> rows = new LinkedHashMap<>();
        for (var row : candidates) {
            // 任何失效物料或无法计算毛需求的计划行都不可选。
            if (!names.containsKey(row.getItemId()) || row.getPlannedQty() == null
                    || !Objects.equals(archive.accessory(), row.getAccessoryFlag())) continue;
            // 每项计划对应一个确切生产行。
            var style = Long.valueOf(row.getSourceLineIds().getFirst());
            var key = demand(doc.sourceId, row.getSourceBomId(), style);
            // 制单可将生产单拆成不同批次，不允许跨批取用另一条生产明细。
            if (snapshot != null && !batch.containsKey(key) && !NoticeKind.Status.VOID.name().equals(doc.status)) continue;
            // 只用原始业务行号作展示标签，明细主键另行保存。
            var label = number + " · 第" + positions.get(style) + "行 · 用料" + indexes.get(row.getSourceBomId());
            // 两个余额取较小值，不能用制单绕过生产订单的领料上限。
            var available = NoticeKind.Status.VOID.name().equals(doc.status) ? ZERO
                    : remaining(row.getPlannedQty(), totals.getOrDefault(key, ZERO), batch.get(key),
                    used.getOrDefault(key, ZERO));
            // 批次匹配优先按色号，不能将显示颜色替代原始色号。
            rows.put(key, new Demand(key, label, row.getItemId(), names.get(row.getItemId()), row.getSpec(),
                    row.getColorCode(), row.getUnitName(), available, row.getColor()));
        }
        // 仅授权集合供后续校验和投影。
        return new Source(number, snapshot == null ? null : snapshot.number(), rows);
    }

    /** 按有效工单取耗料行 -> 核实用料和生产关联 -> 用共享外协领退余额加回当前有效通知。 */
    private Source externalRows(CooperationDocument doc, CooperationKind from, MaterialArchive archive,
                                boolean live, Long except) {
        // 外协加工与物料加工分别授权，独立的物料档案校验不能代替工单本身。
        see(from.resource, "lines", "lineType", "quantity", "materialId", "spec");
        // 工单单头已通过同一来源范围检查，行继承工单范围并按原行号排序。
        var candidates = lines.selectList(Wrappers.lambdaQuery(CooperationLine.class)
                .eq(CooperationLine::getDocumentId, doc.id).eq(CooperationLine::getLineType, BOM)
                .orderByAsc(CooperationLine::getSeq).orderByDesc(CooperationLine::getCreateTime));
        // 原生产单的名称及关联行由外协模块批量检查，手工用料无需依赖生产订单。
        if (doc.productionId != null) references.preload(from, List.of(doc), candidates);
        // 按当前入口过滤工单里的其他类型耗料。
        var names = labels(archive, candidates.stream().map(row -> row.materialId).distinct().toList(), live);
        // 外协领料草稿、已审、已过账和待转通知共用占用；原批次已过账退料已由外协查询抵减。
        Map<Long, BigDecimal> usageByLine = new HashMap<>();
        for (var booked : allocations.reserved(doc.id, null)) {
            // 仅按来源行聚合，不读取其他部门领料单内容。
            usageByLine.merge(booked.id, booked.quantity, BigDecimal::add);
        }
        if (except != null) {
            // 本通知编辑和转出前复核，必须加回锁定前有效占用。
            for (var own : usage.original(doc.id, except)) {
                usageByLine.merge(own.sourceLineId, own.quantity.negate(), BigDecimal::add);
            }
        }
        // 输出与外协直接领料一致的可选行和业务标签。
        Map<String, Demand> rows = new LinkedHashMap<>();
        for (var row : candidates) {
            // 限制多级引用，禁止通过不可见生产行或上游单据读取工单用料。
            if (!names.containsKey(row.materialId) || row.sourceLineId != null) continue;
            if (row.productionLineId != null && (references.label(from, "productionId", doc.productionId) == null
                    || references.label(from, "productionLineId", row.productionLineId) == null)) continue;
            // 已领超出上限的历史行只能展示零。
            var left = row.quantity.subtract(usageByLine.getOrDefault(row.id, ZERO)).max(ZERO);
            // 外协用料无颜色、单位快照，不得从档案猜测后传入下游。
            var key = row.id.toString();
            rows.put(key, new Demand(key, doc.number + " · 第" + row.seq + "行", row.materialId,
                    names.get(row.materialId), row.spec, null, null, left));
        }
        return new Source(doc.number, null, rows);
    }
}
