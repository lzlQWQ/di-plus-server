package com.diluxue.diplus.boot.module.business.cooperation.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.material.conversion.service.MaterialConversionService.Ratio;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.order.domain.vo.MaterialPlanLineVO;
import com.diluxue.diplus.boot.module.business.order.service.impl.MaterialPlanService;
import jakarta.annotation.Resource;
import org.springframework.context.annotation.Lazy;
import java.math.RoundingMode;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationAllocationDao;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationLineDao;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationLine;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsLine;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind.*;

/**
 * 跨生产订单、成品外购、外协加工、物料加工及结算的来源分配。
 * 来源选择与转单共用原始数据范围，人员关联追加的查看范围不得用于转单。
 * @author DiPlus
 * @since 2026/12/28
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CooperationAllocation {
    @Resource
    @Lazy
    private MaterialPlanService materialPlans;
    @Resource
    private AutomationService automation;

    /** 反向保护外协加工、物料加工通知的单头与需求行。 */
    @org.springframework.beans.factory.annotation.Autowired
    private com.diluxue.diplus.boot.module.business.notice.dao.NoticeDao noticeDocuments;
    private final CooperationDocumentDao documents;
    private final CooperationLineDao details;
    private final CooperationAllocationDao allocations;
    private final SupplyDao supply;
    private final DataScopeOperations scopes;
    private final FieldAccess fields;
    private final CooperationReferences references;
    private final CooperationStock stock;

    /** 候选单号按最近建档时间限量，单据明细须整单提供。 */
    private static final int DOCUMENT_LIMIT = 100;
    /** 只允许按已投影的业务文字过滤，主键、价格、可用数量不得用于模糊反查。 */
    private static final List<String> LINE_SEARCH = List.of("label", "styleName", "materialName", "po", "color", "size", "spec");
    /** 失效动作不能越过下游的有效占用。 */
    private static final Set<String> INVALIDATING = Set.of("void", "delete", "unapprove", "reverse");
    /** 写入来源引用的两个入口。 */
    private static final Set<String> EDITING = Set.of("create", "update");
    /** 仅已审根单、已过账入库单可作为来源。 */
    private static final String APPROVED = "APPROVED", POSTED = "POSTED", VOID = "VOID";
    /** 领用原料须来自 BOM，其他单据只能引用产出。 */
    private static final String BOM = "BOM", OUTPUT = "OUTPUT";

    /** 读取当前请求授权 -> 管理员或具备所需操作点时允许，否则拒绝。 */
    private static boolean allowed(String key) {
        // 接口与管理端复用已绑定的请求身份和有效授权。
        var user = RequestUtil.getRequestUser();
        // 仅使用当前请求权限，不跨用户共享。
        var grants = RequestUtil.getUserPermission();
        return user != null && (Boolean.TRUE.equals(user.getAdministratorFlag())
                || grants != null && grants.getPermissionList() != null && grants.getPermissionList().contains(key));
    }

    /** 权限或记录不可见时统一拒绝 -> 不暴露单号、是否存在或其他用户占用详情。 */
    private static void require(boolean ok) {
        if (!ok) {
            // 日志不保存受限业务值。
            log.error("外协转单 - 来源权限不足, 操作人: {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对转单权限、来源单据及字段范围");
        }
    }

    /** 发现状态、维度或数量冲突 -> 终止外层事务并提示业务原因。 */
    private static void check(boolean ok, String reason) {
        if (!ok) {
            // 只使用固定的脱敏错误说明。
            log.error("外协转单 - 来源校验未通过, 原因: {}", reason);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, reason);
        }
    }

    /** 取固定来源类别 -> 校验两侧查询权与单号 -> 行引用额外校验两侧明细组。 */
    boolean visible(CooperationKind k, String field) {
        // 根单、其他业务关联字段都不能被通用来源接口查询。
        if (k.source.isEmpty() || !allowed(k.permission + "query") || !fields.canView(k.resource, "sourceId")) return false;
        // 退料和核销可用的四类来源按各自字段与部门权限独立求交。
        return k.sources().stream().anyMatch(from -> visible(k, field, from));
    }

    /** 逐类核对来源权限 -> 仅允许同一类别同时满足单头和明细授权。 */
    private boolean visible(CooperationKind k, String field, CooperationKind from) {
        // 来源单号同样受字段权限保护。
        if (!allowed(from.permission + "query") || !fields.canView(from.resource, "number")
                || !fields.canView(from.resource, "status")) return false;
        // 行号属于明细组，不借助明细主键跨过组权限。
        return "sourceId".equals(field) || "sourceLineId".equals(field) && fields.canView(k.resource, "lines")
                && fields.canView(k.resource, field) && fields.canView(from.resource, "lines")
                && fields.canView(from.resource, "lineType") && fields.canView(from.resource, "quantity");
    }

    /**
     * 筛出入库触发的领料 -> 分品类批量复核审批来源及原仓 -> 仅保留仍关联同一加工单的记录。
     * @param kind 当前单据类别
     * @param docs 已核对领料单范围的一批单头
     * @return 保持原顺序的有权记录，手工单与加工单直接生成的领料不受入库权限影响
     */
    List<CooperationDocument> readableIssues(CooperationKind kind, List<CooperationDocument> docs) {
        // 管理端和转单选择器都按生产订单原范围批量裁剪已关联的物料加工单。
        if (kind == material && docs.stream().anyMatch(doc -> doc.productionId != null)) {
            // 仅命中实际生产来源的单据需要额外的计划和生产订单查看权。
            references.preload(kind, docs, List.of());
            return docs.stream().filter(doc -> doc.productionId == null || references.visible(kind, "sourceBomId")
                    && references.label(kind, "productionId", doc.productionId) != null).toList();
        }
        // 仅两个加工领料入口存在此类间接来源。
        if (kind != fabricissue && kind != accessoryissue) return docs;
        // 同一批次可有多仓领料引用同一入库单，按触发主键去重。
        var ids = docs.stream().filter(doc -> doc.autoTriggerId != null && !doc.autoTriggerId.equals(doc.sourceId))
                .map(CooperationDocument::getAutoTriggerId).collect(Collectors.toSet());
        if (ids.isEmpty()) return docs;
        // 使用入库原始操作范围，不允许人员关联查看扩大。
        var sources = new HashMap<Long, Long>();
        for (var origin : List.of(fabricin, accessoryin)) {
            if (!visible(origin, "sourceId") || !fields.canView(origin.resource, "number")
                    || !fields.canView(origin.resource, "status") || !references.visible(origin, "warehouseId")) continue;
            // 只取校验所需来源键，不读取跨仓入库数量、价格或单号。
            var query = Wrappers.lambdaQuery(CooperationDocument.class)
                    .select(CooperationDocument::getId, CooperationDocument::getSourceId, CooperationDocument::getWarehouseId)
                    .eq(CooperationDocument::getKind, origin.name())
                    .in(CooperationDocument::getId, ids).isNotNull(CooperationDocument::getWarehouseId);
            // 复用来源单据的仓库查询授权，批次内共享本次请求范围。
            for (var receipt : documents.selectList(scopes.query(query, origin.scope,
                    CooperationDocument::getDepartmentId, CooperationDocument::getCreateBy))) {
                if (references.canSeeWarehouse(receipt.warehouseId)) sources.put(receipt.id, receipt.sourceId);
            }
        }
        // 逐单核对，防止同一触发号关联到另一张加工单或因双空值放行。
        return docs.stream().filter(doc -> doc.autoTriggerId == null || doc.autoTriggerId.equals(doc.sourceId)
                || doc.sourceId != null && doc.sourceId.equals(sources.get(doc.autoTriggerId))).toList();
    }

    /** 查询指定类别的来源 -> 限建档部门和创建人 -> 仓库不可见时一律忽略。 */
    private CooperationDocument source(CooperationKind from, Long id) {
        if (id == null) return null;
        // 不使用仅限展示的人员关联扩展范围。
        var query = Wrappers.lambdaQuery(CooperationDocument.class)
                .eq(CooperationDocument::getKind, from.name()).eq(CooperationDocument::getId, id);
        // 单头同时限定类别，防止以其他同表记录冒充本模块。
        var doc = documents.selectOne(scopes.query(query, from.scope, CooperationDocument::getDepartmentId));
        // 单据范围与仓库权限取交集。
        return doc != null && (doc.warehouseId == null || references.canSeeWarehouse(doc.warehouseId))
                && !readableIssues(from, List.of(doc)).isEmpty() ? doc : null;
    }

    /** 由受控记录反查真实领料类别 -> 严格按该来源的范围和字段鉴权。 */
    CooperationKind originKind(CooperationKind k, String field, Long parent) {
        // 单一类别仍由调用者用原查询核对记录，不重复访问数据库。
        if (!k.outside()) return valueOf(k.source);
        // 仅复用本次请求预加载的有权来源；不信任目标单据或客户端提交的类别。
        var request = RequestContextHolder.getRequestAttributes();
        if (request != null && request.getAttribute(key(k, "kind", parent), RequestAttributes.SCOPE_REQUEST)
                instanceof CooperationKind known) return visible(k, field, known) ? known : null;
        // 对四类授权范围分别查询，不能把一种领料的授权用到另一种。
        return k.sources().stream().filter(from -> visible(k, field, from) && source(from, parent) != null)
                .findFirst().orElse(null);
    }

    /** 检查已知来源字段 -> 校验本单维度的多级可见性，保护批量导出和通知。 */
    boolean dimension(CooperationKind k, Long parent, String field) {
        // 只允许读取该领料单及其原始加工单均已授权的字段。
        var from = originKind(k, "sourceLineId", parent);
        return from != null && ("stockId".equals(field) ? stock.visible(from) : canCopy(k, from, field));
    }

    /** 锁前鉴权 -> 串行同来源操作 -> 重新读取最新状态，失效或不可见则中止。 */
    private CooperationDocument lockSource(CooperationKind from, Long id) {
        // 先确认当前人可引用该主单，再获取数据库锁。
        require(source(from, id) != null && documents.lock(id) != null);
        // 等锁期间可能已被撤审，必须重新取数。
        var current = source(from, id);
        require(current != null);
        // 根单审核、入库过账之后方可继续向下转单。
        check((from.posting ? POSTED : APPROVED).equals(current.status), "来源单据尚未生效或已失效");
        return current;
    }

    /** 仅对已通过范围校验的单头取有效行 -> 按原业务顺序返回。 */
    private List<CooperationLine> children(Long sourceId) {
        // 序号顺序也是导入、回显标签使用的顺序。
        return details.selectList(Wrappers.lambdaQuery(CooperationLine.class)
                .eq(CooperationLine::getDocumentId, sourceId).orderByAsc(CooperationLine::getSeq)
                .orderByDesc(CooperationLine::getCreateTime));
    }

    /** 拼接允许展示的单号和原行序号 -> 为 Excel 与下拉提供相同的稳定名称。 */
    private static String lineName(CooperationDocument doc, CooperationLine line) {
        return doc.number + " · 第" + line.seq + "行";
    }

    /** 业务类别、当前用户及应用共同隔离请求内已授权的回显标签，持久化校验不读取此缓存。 */
    private static String key(CooperationKind k, String field, Long id) {
        return CooperationAllocation.class.getName() + ":" + RequestUtil.getRequestUserId() + ":"
                + RequestUtil.getOpenAccount() + ":" + k.name() + ":" + field + ":" + id;
    }

    /** 取列表真实来源主键 -> 一次查有权来源单和可见明细 -> 当前请求内复用标签，无权也不重复查询。 */
    public void preload(CooperationKind k, List<CooperationDocument> docs, List<CooperationLine> rows) {
        // 无 HTTP 请求时回到逐条来源校验，不引入跨请求的缓存。
        var request = RequestContextHolder.getRequestAttributes();
        if (request == null || !visible(k, "sourceId")) return;
        // 只接收已查到的业务关联主键，不允许客户端指定标签。
        var ids = docs.stream().map(CooperationDocument::getSourceId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) return;
        // 先对未命中键登记空投影，每个领料类别只覆盖该类别命中的键。
        var keys = rows.stream().map(CooperationLine::getSourceLineId).filter(Objects::nonNull).collect(Collectors.toSet());
        ids.forEach(id -> request.setAttribute(key(k, "sourceId", id), Optional.empty(), RequestAttributes.SCOPE_REQUEST));
        keys.forEach(id -> request.setAttribute(key(k, "sourceLineId", id), Optional.empty(), RequestAttributes.SCOPE_REQUEST));
        // 来源按各自权限独立批查，禁止把面料领料的授权套用到辅料。
        for (var from : k.sources()) {
            if (visible(k, "sourceId", from)) preloadKind(k, from, ids, keys, request);
        }
    }

    /** 加载指定类别来源和仓库 -> 复核间接来源 -> 记录可见的标签及来源类别。 */
    private void preloadKind(CooperationKind k, CooperationKind from, Set<Long> ids, Set<Long> keys, RequestAttributes request) {
        var query = Wrappers.lambdaQuery(CooperationDocument.class)
                .select(CooperationDocument::getId, CooperationDocument::getNumber, CooperationDocument::getWarehouseId,
                        CooperationDocument::getSourceId, CooperationDocument::getProductionId, CooperationDocument::getMpsId,
                        CooperationDocument::getAutoTriggerId)
                .eq(CooperationDocument::getKind, from.name()).in(CooperationDocument::getId, ids);
        // 上游依然有独立的建档范围，入库记录还须校验仓库。
        var candidates = documents.selectList(scopes.query(query, from.scope, CooperationDocument::getDepartmentId));
        var parents = readableIssues(from, candidates).stream()
                .filter(d -> d.warehouseId == null || references.canSeeWarehouse(d.warehouseId))
                .collect(Collectors.toMap(CooperationDocument::getId, d -> d));
        // 同一主键只能属于一个来源类别，本次回显只复用通过记录范围的类别。
        parents.forEach((id, parent) -> {
            request.setAttribute(key(k, "sourceId", id), Optional.ofNullable(parent.number), RequestAttributes.SCOPE_REQUEST);
            request.setAttribute(key(k, "kind", id), from, RequestAttributes.SCOPE_REQUEST);
        });
        if (keys.isEmpty() || !visible(k, "sourceLineId", from)) return;
        // 未授权的行留空，不查其他单据。
        Map<Long, String> names = new HashMap<>();
        if (!parents.isEmpty()) {
            // 批量读取行序，不投影单价、数量等受限信息。
            var linked = details.selectList(Wrappers.lambdaQuery(CooperationLine.class)
                    .select(CooperationLine::getId, CooperationLine::getDocumentId, CooperationLine::getSeq,
                            CooperationLine::getProductionLineId, CooperationLine::getSourceLineId)
                    .in(CooperationLine::getId, keys).in(CooperationLine::getDocumentId, parents.keySet()));
            // 退货或结算指向入库，入库可能再追溯到生产单；每层只批量查询一次。
            var heads = List.copyOf(parents.values());
            if (!from.source.isEmpty()) preload(from, heads, linked);
            if (from == process) references.preload(from, heads, linked);
            // 只有整条引用链仍可读的明细才参与标签和快照投影。
            linked.stream().filter(row -> readableOrigin(from, parents.get(row.documentId), row))
                    .forEach(row -> names.put(row.id, lineName(parents.get(row.documentId), row)));
        }
        names.forEach((id, name) -> request.setAttribute(key(k, "sourceLineId", id), Optional.of(name),
                RequestAttributes.SCOPE_REQUEST));
    }

    /** 按引用种类查来源 -> 回到单头核验权限 -> 只返回有权的标签，失权返回空。 */
    public String label(CooperationKind k, String field, Long id) {
        // 先限制模块与字段，再通过行主键定位所属主单。
        if (id == null || !visible(k, field)) return null;
        // 仅列表和导出等展示入口复用本次请求已经核验过的快照。
        var request = RequestContextHolder.getRequestAttributes();
        if (request != null && request.getAttribute(key(k, field, id), RequestAttributes.SCOPE_REQUEST)
                instanceof Optional<?> cached) return (String) cached.orElse(null);
        // 行主键只供反查，尚未鉴权时不返回其数据。
        var line = "sourceLineId".equals(field) ? details.selectById(id) : null;
        if ("sourceLineId".equals(field) && line == null) return null;
        // 回显历史来源只要求权限，状态限制在重新转单时生效。
        var parent = line == null ? id : line.documentId;
        // 按真实来源单号与类别复核范围。
        var from = originKind(k, field, parent);
        if (from == null) return null;
        var doc = source(from, parent);
        if (doc == null || line != null && !readableOrigin(from, doc, line)) return null;
        // 授权的单号和行号不额外拼接受限款号或物料内容。
        return line == null ? doc.number : lineName(doc, line);
    }

    /** 根据查询字段区分来源单与明细 -> 复查转单和来源权 -> 按权限提供快照。 */
    public List<Map<String, Object>> options(CooperationKind k, String field, String keyword, Long parent) {
        return options(k, field, keyword, parent, null);
    }

    /** 本单排除参数已在业务入口校验修改权、草稿状态和仓库范围。 */
    List<Map<String, Object>> options(CooperationKind k, String field, String keyword, Long parent, Long editingId) {
        // 单号兼作列表筛选，来源明细带入才要求独立转单权。
        require(visible(k, field) && ("sourceId".equals(field) || allowed(k.permission + "transfer")));
        // 使用原始搜索词，不在日志中保存筛选值。
        String filter = keyword == null ? "" : keyword.strip();
        if ("sourceId".equals(field)) {
            // 每个上游菜单各取其本人可见的来源。
            return k.sources().stream().filter(from -> visible(k, field, from))
                    .flatMap(from -> headers(k, from, filter).stream()).toList();
        }
        // 明细只对指定单据加载，禁止按未知单号枚举全部明细。
        if (parent == null) return List.of();
        // 重查来源状态，已撤审的单据不再可选。
        var from = originKind(k, field, parent);
        require(from != null);
        var doc = source(from, parent);
        require(doc != null);
        if (!(from.posting ? POSTED : APPROVED).equals(doc.status)) return List.of();
        // 可用量须同时具备来源数量和目标可用量权限。
        boolean showAvailable = fields.canView(from.resource, "quantity") && fields.canView(k.resource, "quantity")
                && fields.canView(k.resource, "available");
        // 仅需要显示时按整单一次读取净占用。
        var reserved = showAvailable ? quantities(allocations.reserved(doc.id, editingId)) : Map.<Long, BigDecimal>of();
        // 单据明细不截断，保证完整的分批选择。
        List<Map<String, Object>> result = new ArrayList<>();
        // 批量验证对应类别的档案，避免每行往返查询同一款号。
        var rows = children(doc.id);
        preloadTransfer(k, from, doc, rows);
        // 选子件和计算余量共用一次已授权的制单读取，规格沿用入库及货品档案权限。
        var selected = k == processin && doc.mpsId != null && rows.stream().anyMatch(row ->
                OUTPUT.equals(row.lineType) && readableOrigin(from, doc, row))
                ? receiptLines(doc, false) : Map.<Long, MpsLine>of();
        var skus = selected.isEmpty() ? Map.<Long, String>of() : references.receiptSkus(selected.values());
        // 仅在获授产出行与生产行数量时读取跨工序、跨自制来源的剩余额度。
        var production = showAvailable && k == processin && doc.productionId != null
                ? receiptRemaining(doc, rows, editingId, selected) : Map.<Long, BigDecimal>of();
        // 英文款号、PO 保留大小写回显，搜索不区分大小写。
        String needle = filter.toLowerCase(Locale.ROOT);
        for (var row : rows) {
            // 领料只选 BOM，入库等只选产出，并隔离面辅料。
            if (!matchesType(k, row) || !readableOrigin(from, doc, row)) continue;
            // 返回目标有权接收且来源有权提供的快照。
            var item = snapshot(k, from, doc, row);
            // 先投影再过滤，无权字段即使猜中内容也不能探测命中。
            if (item.isEmpty() || !needle.isEmpty() && LINE_SEARCH.stream().map(item::get).filter(Objects::nonNull)
                    .noneMatch(value -> value.toString().toLowerCase(Locale.ROOT).contains(needle))) continue;
            // 子款同色同码也可能有多个规格，入库应带入制单锁定的规格。
            var line = row.mpsLineId == null ? null : selected.get(row.mpsLineId);
            if (line != null && line.setItemId != null && line.childSkuId != null && skus.containsKey(line.childSkuId)
                    && canCopy(k, from, "color") && canCopy(k, from, "size")) {
                item.put("skuId", line.childSkuId.toString());
                item.put("skuName", skus.get(line.childSkuId));
            }
            if (showAvailable) {
                // 跨权限统计仅返回净数，不展示占用方信息。零余额行保留以便已有草稿编辑。
                var remaining = row.quantity.subtract(reserved.getOrDefault(row.id, BigDecimal.ZERO));
                if (k == processin && (doc.productionId != null || row.productionLineId != null)) {
                    // 原工单已绑定生产单时，生产来源失效不按手工加工处理。
                    remaining = remaining.min(production.getOrDefault(row.id, BigDecimal.ZERO));
                }
                if (k == buyreturn || k == processreturn) {
                    // 可退同时受入库额度和批次可用库存约束；结算只占来源额度。
                    remaining = remaining.min(finishedAvailable(row.id, null));
                }
                item.put("available", remaining.max(BigDecimal.ZERO).stripTrailingZeros().toPlainString());
            }
            result.add(item);
        }
        return result;
    }

    /** 对有权的生产明细批量汇总跨单占用，只返回每个加工行对应的剩余数。 */
    private Map<Long, BigDecimal> receiptRemaining(CooperationDocument doc, List<CooperationLine> rows, Long editingId,
                                                   Map<Long, MpsLine> selected) {
        // 生产行可见性包含生产单、数量字段及建档范围。未获授权不查询跨单占用。
        var readable = rows.stream().filter(row -> OUTPUT.equals(row.lineType) && row.productionLineId != null
                        && readableOrigin(process, doc, row))
                .collect(Collectors.toMap(CooperationLine::getId, CooperationLine::getProductionLineId));
        if (readable.isEmpty()) return Map.of();
        // 来源行必须仍对应同一生产单和同一生产行。
        Map<Long, BigDecimal> remaining = new HashMap<>();
        for (var source:supply.receiptSources(doc.id, false)) {
            if (source.productionId != null && source.productionId.equals(readable.get(source.sourceId))
                    && doc.productionId.equals(source.orderId) && source.quantity != null) {
                remaining.put(source.productionId, source.quantity);
            }
        }
        if (remaining.isEmpty()) return Map.of();
        // 子件只消耗已锁定的制单配码，不能与其他子件按生产行合并。
        var ordinary = new HashSet<>(remaining.keySet());
        selected.values().stream().filter(line -> line.setItemId != null).forEach(line -> ordinary.remove(line.productionLineId));
        if (!ordinary.isEmpty()) {
            for (var used : supply.finishedUsedBatch(ordinary, null, editingId)) {
                remaining.computeIfPresent(used.productionId, (id, total) -> total.subtract(used.quantity));
            }
        }
        // 保存时仍由 ProductionReceiptLimit 在生产单锁中汇总本次所有拆分行重新校验。
        var byMps = selected.isEmpty() ? Map.<Long, BigDecimal>of() : mpsRemaining(selected, editingId);
        Map<Long, BigDecimal> result = new HashMap<>();
        for (var row : rows) {
            if (!readable.containsKey(row.id) || !remaining.containsKey(row.productionLineId)) continue;
            var total = remaining.get(row.productionLineId);
            if (doc.mpsId != null) {
                var line = row.mpsLineId == null ? null : selected.get(row.mpsLineId);
                if (line == null || !row.productionLineId.equals(line.productionLineId)) continue;
                var rest = byMps.get(line.id);
                total = line.setItemId == null ? total.min(rest) : rest;
            }
            result.put(row.id, total);
        }
        return result;
    }

    /** 状态、范围和关键字筛选 -> 校验仓库 -> 退货按两端字段权回填原仓。 */
    private List<Map<String, Object>> headers(CooperationKind k, CooperationKind from, String filter) {
        // 不取价格、费用和备注等与选单无关的字段。
        var query = Wrappers.lambdaQuery(CooperationDocument.class)
                .select(CooperationDocument::getId, CooperationDocument::getNumber, CooperationDocument::getWarehouseId,
                        CooperationDocument::getSourceId, CooperationDocument::getAutoTriggerId)
                .eq(CooperationDocument::getKind, from.name())
                .eq(CooperationDocument::getStatus, from.posting ? POSTED : APPROVED)
                .like(!filter.isEmpty(), CooperationDocument::getNumber, filter)
                .orderByDesc(CooperationDocument::getCreateTime, CooperationDocument::getId);
        // 限制候选量，不返回其他部门的单据数量。
        var candidates = documents.selectPage(new Page<>(1, DOCUMENT_LIMIT, false),
                scopes.query(query, from.scope, CooperationDocument::getDepartmentId)).getRecords();
        // 退料与核销选单也需要原触发入库单可读。
        var docs = readableIssues(from, candidates);
        // 预取选单所需的仓库授权与名称，按当前入口裁剪。
        references.preload(k, docs, List.of());
        // 仓库为另一层权限，不能通过跨部门来源选择绕过。
        List<Map<String, Object>> result = new ArrayList<>();
        for (var doc : docs) {
            if (doc.warehouseId != null && !references.canSeeWarehouse(doc.warehouseId)) continue;
            // 主键转字符串防止浏览器损失长整型精度。
            Map<String, Object> option = new LinkedHashMap<>();
            option.put("value", doc.id.toString());
            option.put("label", doc.number);
            if (k.outside()) option.put("sourceKind", from.name());
            if (doc.warehouseId != null && k.headers.contains("warehouseId") && allowed(k.permission + "transfer")
                    && fields.canView(k.resource, "warehouseId") && fields.canView(from.resource, "warehouseId")) {
                // 退货只能退回对应仓，不以仓库主键代替不可见名称。
                var name = references.label(k, "warehouseId", doc.warehouseId);
                if (name == null) continue;
                option.put("warehouseId", doc.warehouseId.toString());
                option.put("warehouseName", name);
            }
            result.add(option);
        }
        return result;
    }

    /** 按来源行用途判定 -> 面辅料按真实档案类别区分 -> 禁止串用产出与原料。 */
    private boolean matchesType(CooperationKind k, CooperationLine row) {
        if (!(k.pick() ? BOM : OUTPUT).equals(row.lineType)) return false;
        // 未指定物料类别的是按款号流转的成品。
        return k.columns.contains("styleId") ? row.styleId != null
                : row.materialId != null && references.label(k, "materialId", row.materialId) != null;
    }

    /** 批量加载目标档案 -> 来源单自身带有生产行或前序入库关系时，按来源单权限另查标签。 */
    private void preloadTransfer(CooperationKind k, CooperationKind from, CooperationDocument doc, List<CooperationLine> rows) {
        // 目标档案权限和来源的生产、外协关联不得互相替代。
        references.preload(k, List.of(), rows);
        if (doc.productionId != null) references.preload(from, List.of(doc), rows);
        if (doc.sourceId != null) preload(from, List.of(doc), rows);
    }

    /** 与来源详情的裁剪一致 -> 生产单或上游单头、明细不可见时，不得借转单重建受限快照。 */
    private boolean readableOrigin(CooperationKind from, CooperationDocument doc, CooperationLine row) {
        if (from == material && doc.productionId != null) {
            // 挂原单的产出与其用料均须复核原单范围，产出还要有冻结用料的可见标签。
            return references.label(from, "productionId", doc.productionId) != null
                    && (BOM.equals(row.lineType) || references.label(from, "sourceBomId", row.sourceBomId) != null);
        }
        // 工单的手工用料没有生产行，不按整张工单一刀切。
        if (doc.mpsId != null && references.label(from, "mpsId", doc.mpsId) == null) return false;
        if (row.productionLineId != null) {
            return references.label(from, "productionId", doc.productionId) != null
                    && references.label(from, "productionLineId", row.productionLineId) != null;
        }
        // 退货与结算读取入库快照时，不能越过原加工或外购单的授权。
        if (from.source.isEmpty()) return row.sourceLineId == null;
        return row.sourceLineId != null && label(from, "sourceId", doc.sourceId) != null
                && label(from, "sourceLineId", row.sourceLineId) != null;
    }

    /** 确认两端字段与关联资料 -> 仅拼接允许带出的行快照 -> 无权定位的行不暴露。 */
    private Map<String, Object> snapshot(CooperationKind k, CooperationKind from, CooperationDocument doc, CooperationLine row) {
        // 成品和物料流向由目标单据类别决定。
        boolean product = k.columns.contains("styleId");
        // 只取该业务可用的引用字段。
        String field = product ? "styleId" : "materialId";
        // 来源档案的真实主键，不能接受请求覆盖。
        Long id = product ? row.styleId : row.materialId;
        if (!canCopy(k, from, field)) return Map.of();
        // 核对款号、面料或辅料的原始范围和名称权限。
        String name = references.label(k, field, id);
        if (name == null) return Map.of();
        // 主键和名称遵守同一权限；敏感字段不保留空占位符。
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("value", row.id.toString());
        item.put("label", lineName(doc, row));
        item.put(field, id.toString());
        item.put(product ? "styleName" : "materialName", name);
        if (fields.canView(k.resource, "lineType")) item.put("lineType", OUTPUT);
        // 价格是可选快照，不能在缺少来源价权时带出。
        if (k.columns.contains("price")) copy(k, from, item, "price", row.price);
        if (k.outside() && stock.visible(from) && stock.visible(k)) {
            // 批次仅回显，不接受客户自行指定，名称不拼接受控的规格或颜色。
            var title = stock.label(k, row.stockId);
            if (title != null) {
                item.put("stockId", row.stockId.toString());
                item.put("stockName", title);
            }
        }
        if (product) {
            copy(k, from, item, "po", row.po);
            copy(k, from, item, "color", row.color);
            copy(k, from, item, "size", row.size);
        } else {
            copy(k, from, item, "spec", row.spec);
        }
        return item;
    }

    /** 两侧业务列均可读 -> 颜色和尺码再复核对应款号组权限，与详情、写入保持一致。 */
    private boolean canCopy(CooperationKind k, CooperationKind from, String key) {
        if (!fields.canView(from.resource, key) || !fields.canView(k.resource, key)) return false;
        // 不可改写的维度沿入库单追溯到加工或外购单。单价各单可独立填写，只看直接来源。
        if (!"price".equals(key) && !from.source.isEmpty() && !canCopy(from, valueOf(from.source), key)) return false;
        // 选择器与详情共用来源档案的查询、款号字段及款色、款码组校验。
        return switch (key) {
            case "styleId", "materialId", "color", "size" -> references.visible(from, key) && references.visible(k, key);
            default -> true;
        };
    }

    /** 来源和目标均可读才写入快照 -> 小数使用无指数表示，空值省略。 */
    private void copy(CooperationKind k, CooperationKind from, Map<String, Object> result, String key, Object value) {
        if (value != null && canCopy(k, from, key)) {
            result.put(key, value instanceof BigDecimal decimal ? decimal.stripTrailingZeros().toPlainString() : value);
        }
    }

    /** 将按唯一来源行汇总的结果转为可扣减数 -> 重复分摊时对同一余额累计扣减。 */
    private static Map<Long, BigDecimal> quantities(List<CooperationLine> rows) {
        // 每行是以源行主键为唯一键的数据库汇总。
        Map<Long, BigDecimal> result = new HashMap<>();
        for (var row : rows) result.put(row.id, row.quantity);
        return result;
    }

    /** 仅补充已鉴权生产行 -> 按可选工序求净额 -> 两侧均有数量权时才展示。 */
    public void productionAvailability(Long parent, Long processId, List<Map<String, Object>> options) {
        productionAvailability(parent, processId, options, null);
    }

    /** 编辑草稿按已授权当前单号排除原生产行占用。 */
    void productionAvailability(Long parent, Long processId, List<Map<String, Object>> options, Long editingId) {
        if (parent == null || options.isEmpty() || !fields.canView(process.resource, "available")
                || !fields.canView(process.resource, "quantity") || !fields.canView("productionOrderLine", "quantity")) return;
        // 生产行已有来源权限过滤，再核对用于计算的工序，禁止任意工序探测占用。
        require(allowed(process.permission + "transfer") && references.label(process, "productionId", parent) != null);
        if (processId != null) require(fields.canView(process.resource, "processId")
                && references.label(process, "processId", processId) != null);
        // 可选行仅做非锁定预览，实际占用必须在保存时重新锁定计算。
        var remaining = quantities(allocations.productionAvailable(parent, processId, editingId, false));
        for (var item : options) {
            // 仅对已裁剪后的选项追加信息，按生产行主键匹配。
            var quantity = remaining.get(Long.valueOf(item.get("value").toString()));
            if (quantity != null && item.containsKey("quantity")) {
                item.put("available", quantity.max(BigDecimal.ZERO).stripTrailingZeros().toPlainString());
            }
        }
    }

    /**
     * 单据持久化前在主服务的 READ_COMMITTED 事务内执行。
     * 失效动作先检查下游 -> 根单复核生产行占用 -> 其他单据锁来源并按行核算 -> 退货冲销再验原入库额度。
     * @param k 当前入口
     * @param doc 已合并的单头
     * @param rows 已合并的有效明细
     * @param action 保存或状态动作
     * @return 本事务已锁定并核对占用的加工制单行，供档案校验复用，不直接对外返回
     */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public Map<Long, MpsLine> verify(CooperationKind k, CooperationDocument doc, List<CooperationLine> rows, String action) {
        // 仅记录单据类别，避免泄露其他部门单号或数量。
        log.info("外协转单 - 复核来源, 单据类别: {}", k);
        // 领料冲销、作废不删除历史，原加工单不能再反审转厂或换料。兼顾升级前已退回草稿的旧单。
        if (doc.id != null && k.bom() && Set.of("unapprove", "update", "delete").contains(action)) {
            check(!documents.hasIssueHistory(doc.id), "加工单已有领料流水，请保留原工厂和用料明细，另开新单");
        }
        if (doc.id != null && INVALIDATING.contains(action)) {
            if (k.bom()) {
                check(!noticeDocuments.inUseBySource(k.name(), doc.id, "delete".equals(action)),
                        "加工单已被领料通知引用，请先处理相关通知");
            }
            // 当前单头已被外层锁定，取全部部门有效引用的存在性，不返回任何一张下游单。
            check(documents.selectCount(Wrappers.lambdaQuery(CooperationDocument.class)
                    .eq(CooperationDocument::getSourceId, doc.id).ne(CooperationDocument::getStatus, VOID)) == 0,
                    "已有有效下游单据，请先处理下游");
            // 作废已经释放所有占用，清理历史记录不能要求原单仍然生效。
            if ("delete".equals(action) && VOID.equals(doc.status)) return Map.of();
        }
        // 仅首次转入与草稿修改需额外转单操作权，审核等走各自独立操作点。
        if (EDITING.contains(action) && (k.posting || doc.productionId != null)) {
            require(allowed(k.permission + "transfer"));
        }
        if (k.source.isEmpty()) {
            // 三种根单没有外协来源，外协加工单可按生产明细和工序分批加工。
            check(doc.sourceId == null && rows.stream().noneMatch(r -> r.sourceLineId != null), "根单不能引用外协来源");
            if (k == material) {
                // 手工单与生产来源不可混用。用料是加工投入，不得占用订单的产出额度。
                check(rows.stream().allMatch(row -> (doc.productionId != null && OUTPUT.equals(row.lineType))
                        == (row.sourceBomId != null)), "请按同一生产订单带入全部产出行，投入用料不能绑定产出来源");
                if (doc.productionId != null) {
                    // 正向锁定需求，反向只复核原单和权限，不用最新限额阻止撤销。
                    verifyOutput(doc, rows, action);
                    return Map.of();
                }
            }
            if (k == process && doc.productionId != null) {
                if (doc.mpsId != null && INVALIDATING.contains(action)) {
                    // 生产订单结案或调整中仍允许撤审、释放，不用可执行状态阻断旧单退出。
                    references.lockMpsHistory(doc);
                } else {
                    return verifyProduction(doc, rows, EDITING.contains(action));
                }
            } else {
                check(doc.productionId == null && doc.mpsId == null && rows.stream().noneMatch(r -> r.productionLineId != null),
                        "请核对生产订单与生产明细的归属");
                if (EDITING.contains(action)) rows.forEach(row -> row.mpsLineId = null);
            }
            return Map.of();
        }
        // 来源明细组、数量与单据状态都是有效转单必需的读取权限。
        require(visible(k, "sourceLineId"));
        // 真实领料类别由授权范围下的来源单据决定。
        var from = originKind(k, "sourceLineId", doc.sourceId);
        require(from != null);
        // 同一来源下的所有占用在此锁内序列化，退货与结算共用入库行余额。
        var parent = lockSource(from, doc.sourceId);
        if (k == buyreturn || k == processreturn || k.outside()) {
            // 退货与原入库须为同一授权仓，结算不直接操作仓库。
            require(fields.canView(from.resource, "warehouseId"));
            check(parent.warehouseId != null && Objects.equals(doc.warehouseId, parent.warehouseId),
                    k.outside() ? "退料或核销仓库须与原领料仓库一致" : "退货仓库须与原入库仓库一致");
            // 已过账退货影响上一级可入库数量，释放与冲销都需串行。
            if (k != CooperationKind.consume && ("post".equals(action) || "reverse".equals(action))) {
                verifyReturn(parent, doc.id, "reverse".equals(action));
            }
        }
        // 删除和作废仅释放，不以旧额不足阻止释放。
        if ("delete".equals(action) || "void".equals(action)) return Map.of();
        // 原始行必须取自同一来源单，不能只信提交的行主键。
        var origin = children(parent.id);
        // 按整单预取关联授权，并在每次使用前按当前单据品类校验。
        preloadTransfer(k, from, parent, origin);
        // 按唯一来源键索引，允许同一明细按多个库存批次拆出。
        Map<Long, CooperationLine> byId = new HashMap<>();
        for (var line : origin) byId.put(line.id, line);
        // 扣减其他有效单的合计，当前单整体排除后用提交值重新累计。
        var remaining = quantities(origin);
        for (var used : allocations.reserved(parent.id, doc.id)) {
            remaining.computeIfPresent(used.id, (key, total) -> total.subtract(used.quantity));
        }
        if ((k == buyreturn || k == processreturn) && !"reverse".equals(action)) {
            // 与库存出库单共用原入库单头锁。仅核验本次退货的批次，按行累计扣减，冲销退货会增加实存。
            rows.stream().map(row -> row.sourceLineId).distinct().forEach(id ->
                    remaining.computeIfPresent(id, (key, total) -> total.min(finishedAvailable(key, doc.id))));
        }
        for (var row : rows) {
            // 明细来源须与所属单据、用途、档案、PO 和规格全部对应。
            var line = byId.get(row.sourceLineId);
            check(line != null && OUTPUT.equals(row.lineType) && matchesType(k, line), "来源明细归属或用途不匹配");
            require(readableOrigin(from, parent, line));
            checkDimensions(k, from, line, row);
            if (k.outside()) {
                // 原领料批次由来源强制继承，已保存单据不能在状态流转时换批次。
                require(stock.visible(from) && line.stockId != null);
                if (EDITING.contains(action)) row.stockId = line.stockId;
                check(Objects.equals(line.stockId, row.stockId), "请核对原领料库存批次");
            }
            // 核销实耗和损耗共同占量，分行不能绕过同一来源行上限。
            consume(remaining, row.sourceLineId, row.occupiedQuantity());
        }
        if (k == processin && (EDITING.contains(action) || "approve".equals(action) || "post".equals(action))
                || k == processreturn && "reverse".equals(action)) {
            // 与自制成品入库共用生产行上限，见同一数据库事务内的锁定查询。
            Set<Long> children = new HashSet<>();
            var batches = verifyMpsReceipts(k, doc, rows, parent, byId, children);
            ProductionReceiptLimit.verify(supply, k, doc, rows, action, children);
            // 工序来自已锁定的加工单。退货、冲销均沿用入库时记录，不再引用现行档案。
            if (k == processin && "post".equals(action)) {
                doc.wholeOutsourceAtPost = references.wholeOutsourceAtPost(parent.processId);
            }
            return batches;
        } else if (k == processin && "reverse".equals(action)
                || k == processreturn && "post".equals(action)
                || k == CooperationKind.consume && (from == fabricpick || from == accessorypick)
                    && ("post".equals(action) || "reverse".equals(action))) {
            // 入库冲销、退货过账和用料核销改变制单成本，以与核算同序的锁串行化。
            var work = k == processin ? parent : source(process, parent.sourceId);
            require(work != null);
            if (work.mpsId != null) references.lockMpsHistory(work);
        }
        return Map.of();
    }

    /** 从实存扣库存单和其他未过账退货 -> 不重复扣已过账退货，不把结算当作出库。 */
    private BigDecimal finishedAvailable(Long lot, Long exceptReturnId) {
        // 仅返回跨部门合计，不暴露占用方或来源单号。
        return supply.balance(lot).subtract(supply.stockPending(lot, null))
                .subtract(supply.finishedReturnPending(lot, exceptReturnId));
    }

    /** 先复核来源字段授权 -> 成品核款色码与 PO，原料核档案与规格 -> 维度不符须重新选择。 */
    private void checkDimensions(CooperationKind k, CooperationKind from, CooperationLine line, CooperationLine row) {
        // 除了字段授权，还要验证真实关联档案查询和范围，不能猜测隐藏关联值。
        boolean product = k.columns.contains("styleId");
        // 只校验该业务实际使用的来源键。
        String field = product ? "styleId" : "materialId";
        require(canCopy(k, from, field) && references.label(k, field, product ? line.styleId : line.materialId) != null);
        if (product) {
            // 非空快照要求其来源可见，零值和空字段不可被改写成另一维度。
            require((line.po == null || canCopy(k, from, "po"))
                    && (line.color == null || canCopy(k, from, "color"))
                    && (line.size == null || canCopy(k, from, "size")));
            check(Objects.equals(line.styleId, row.styleId) && Objects.equals(line.po, row.po)
                    && Objects.equals(line.color, row.color) && Objects.equals(line.size, row.size),
                    "请按来源选择相同的款号、PO、颜色和尺码");
        } else {
            // 领料按物料规格限制，库存批次在库存服务中单独检查。
            require(line.spec == null || canCopy(k, from, "spec"));
            check(Objects.equals(line.materialId, row.materialId) && Objects.equals(line.spec, row.spec),
                    "物料与规格须与来源明细一致");
        }
    }

    /** 锁原加工或外购单 -> 冲销时排除本退货单重算净入库 -> 有补入占用则拒绝冲销。 */
    private void verifyReturn(CooperationDocument receipt, Long returnId, boolean reverse) {
        // 原单据只用于锁与额度核算，主键来自已授权入库单，不能由客户端指定。
        require(receipt.sourceId != null && documents.lock(receipt.sourceId) != null);
        if (!reverse) return;
        // 冲销后原退货释放的余额失效，必须连同其他人的草稿一起校验。
        var capacity = quantities(children(receipt.sourceId));
        for (var used : allocations.reserved(receipt.sourceId, returnId)) {
            check(capacity.containsKey(used.id) && capacity.get(used.id).compareTo(used.quantity) >= 0,
                    "退回额度已被再次使用，请先处理补入或重新领料单据");
        }
    }

    /** 工艺量乘采购基数 -> 除工艺基数 -> 与物料档案试算一致只在最终结果四舍五入。 */
    static BigDecimal toPurchase(BigDecimal amount, Ratio ratio) {
        // 避免提前四舍五入换算率导致数量累计超限。
        return amount.multiply(ratio.purchase()).divide(ratio.process(), 8, RoundingMode.HALF_UP);
    }

    /** 汇总需求乘百分比 -> 四舍五入至四位 -> 与固定量均正取小，否则取大 -> 加回原需求。 */
    static BigDecimal outputLimit(BigDecimal demand, BigDecimal percent, BigDecimal fixed) {
        // 必须先按订单用料汇总，再做舍入，避免分拆色码扩大额度。
        var ratio = demand.multiply(percent).movePointLeft(2).setScale(4, RoundingMode.HALF_UP);
        return demand.add(ratio.signum() > 0 && fixed.signum() > 0 ? ratio.min(fixed) : ratio.max(fixed));
    }

    /** 校验同一订单、冻结用料、物料与规格 -> 复核单位 -> 选择面辅参数并按已审累计判定。 */
    private void verifyOutput(CooperationDocument doc, List<CooperationLine> rows, String action) {
        // 生产单锁与撤回、变更共用，来源必须在当前用户原数据范围。
        require(references.visible(material, "sourceBomId")
                && references.label(material, "productionId", doc.productionId) != null);
        require(supply.lockOrder(doc.productionId) != null);
        if (INVALIDATING.contains(action)) return;
        if (EDITING.contains(action)) {
            // 计划与生产订单的转出权限不能以目标加工单的新增、修改权代替。
            require(allowed("order:materialplan:transfer") && allowed("order:productionorder:transfer"));
        }
        // 每个冻结用料覆盖所有适用配码。计划入口复核范围、路由和审核状态，不能凭部分审批放大额度。
        var selected = rows.stream().filter(row -> OUTPUT.equals(row.lineType))
                .map(CooperationLine::getSourceBomId).collect(Collectors.toSet());
        var plan = materialPlans.assertProcessingAllowed(doc.productionId, selected);
        require(plan != null && fields.canView(material.resource, "quantity") && fields.canView(material.resource, "spec"));
        // 明细视图与汇总视图都按冻结用料主键汇总，不按同名物料跨规格取数。
        var demand = plan.getLines().stream().collect(Collectors.groupingBy(MaterialPlanLineVO::getSourceBomId));
        // 同一 BOM 可以分多行交货，须合计本次全部产出。
        var requested = new HashMap<Long, BigDecimal>();
        // 原批次按采购单位计，缺字段、单位或换算依据时一律不按一比一放行。
        var units = new HashMap<Long, Ratio>();
        for (var row : rows) {
            if (!OUTPUT.equals(row.lineType)) continue;
            // 来源行必须属于单头订单且仍适用于当前订单款色码。
            var parts = demand.get(row.sourceBomId);
            check(parts != null, "订单用料已变化或不属于本单，请重新带入产出");
            // 同一冻结用料只有一组物料和规格，生产行仅影响数量。
            var first = parts.getFirst();
            require(first.getAccessoryFlag() != null);
            // 规格和单位被隐藏时不允许以空规格冒充真实值。
            var archive = MaterialArchive.of(first.getAccessoryFlag());
            require(allowed(archive.permission + "query") && fields.canView(archive.resource, "specifications")
                    && fields.canView(archive.resource, "processUnitId") && fields.canView(archive.resource, "purchaseUnitId"));
            check(Objects.equals(first.getItemId(), row.materialId) && Objects.equals(first.getSpec(), row.spec),
                    "产出物料或规格与原生产订单用料不匹配");
            // 每个冻结用料独立核对单位，避免同物料不同历史单位使用同一换算关系。
            units.computeIfAbsent(row.sourceBomId, key -> references.outputRatio(archive, row.materialId, first.getUnitName()));
            // 本次相同用料的多行必须一并判断，不能逐行绕过限额。
            requested.merge(row.sourceBomId, row.quantity, BigDecimal::add);
        }
        // 与旧系统一致，草稿只校验来源，不提前消耗审核额度。审后调整也复用 approve。
        if (!"approve".equals(action) || !automation.get(ProcessingPolicies.LIMIT)) return;
        // 已持有原单锁，仅聚合金额以外的全公司已审占用，避免分部门越限。
        var used = quantities(allocations.processed(doc.productionId, doc.id));
        for (var entry : requested.entrySet()) {
            // 合并所有适用色码的毛需求，再选择该物料类型的两项配置。
            var parts = demand.get(entry.getKey());
            var gross = parts.stream().map(MaterialPlanLineVO::getPlannedQty).reduce(BigDecimal.ZERO, BigDecimal::add);
            var accessory = parts.getFirst().getAccessoryFlag();
            var percent = automation.get(accessory ? ProcessingPolicies.ACCESS_PERCENT : ProcessingPolicies.FABRIC_PERCENT);
            var fixed = automation.get(accessory ? ProcessingPolicies.ACCESS_LIMIT : ProcessingPolicies.FABRIC_LIMIT);
            // 固定超量使用订单的工艺单位，求得总上限后才折算为加工入库用的采购单位。
            var limit = toPurchase(outputLimit(gross, percent, fixed), units.get(entry.getKey()));
            check(used.getOrDefault(entry.getKey(), BigDecimal.ZERO).add(entry.getValue())
                    .compareTo(limit) <= 0, "加工产出合计超过订单用料允许量，请核对已审数量及公司超量设置");
        }
    }

    /** 先按生产来源权限确认单号 -> 锁生产单及生产行 -> 按工序、生产行累计产出，用料不占生产件数。 */
    private Map<Long, MpsLine> verifyProduction(CooperationDocument doc, List<CooperationLine> rows, boolean editing) {
        // 共用生产订单锁，具体款色码、PO 和调整状态在调用方同事务内复核。
        require(references.visible(process, "productionLineId")
                && fields.canView("productionOrderLine", "quantity") && references.label(process, "productionId", doc.productionId) != null);
        require(supply.lockOrder(doc.productionId) != null);
        // 以生产行 + 工序为粒度，整单排除自身后重算每条产出行。
        var remaining = quantities(allocations.productionAvailable(doc.productionId, doc.processId, doc.id, true));
        // 整套与子件互斥。制单行先逐条核验归属及本工序件数，再判断是否还须扣减整套数量。
        var split = references.splitProductionLines(remaining.keySet());
        var selected = verifyMps(doc, rows, editing);
        for (var row : rows) {
            if (OUTPUT.equals(row.lineType)) {
                // 不允许伪造无权款色、款码，再借数量反馈反推生产明细。
                require((row.color == null || references.visible(process, "color"))
                        && (row.size == null || references.visible(process, "size")));
                var line = row.mpsLineId == null ? null : selected.get(row.mpsLineId);
                boolean child = line != null && line.setItemId != null;
                check(row.productionLineId != null && remaining.containsKey(row.productionLineId)
                        && split.contains(row.productionLineId) == child, "生产行已拆分或配码已变化，请按对应制单带入");
                if (!child) consume(remaining, row.productionLineId, row.quantity);
            } else {
                check(row.productionLineId == null, "BOM 用料不能占用生产订单行数量");
            }
        }
        return selected;
    }

    /** 普通行取生产行与制单行较小余额，子件按制单配码独立扣减，不能拿套数限制件数。 */
    List<Map<String, Object>> mpsOptions(Long productionId, Long mpsId, Long processId,
                                         List<Map<String, Object>> options, Long editingId, List<MpsLine> lines) {
        var selected = lines.stream()
                .collect(Collectors.toMap(MpsLine::getProductionLineId, row -> row));
        boolean available = options.stream().anyMatch(item -> item.containsKey("available"));
        var used = available ? quantities(allocations.mpsUsed(productionId, mpsId, processId, editingId))
                : Map.<Long, BigDecimal>of();
        var result = new ArrayList<Map<String, Object>>();
        for (var option : options) {
            var line = selected.get(Long.valueOf(option.get("value").toString()));
            if (line == null) continue;
            if (option.containsKey("available")) {
                var rest = line.quantity.subtract(used.getOrDefault(line.id, BigDecimal.ZERO));
                var total = line.setItemId == null ? new BigDecimal(option.get("available").toString()) : line.quantity;
                option.put("available", total.min(rest).max(BigDecimal.ZERO).stripTrailingZeros().toPlainString());
            }
            result.add(option);
        }
        return result;
    }

    /** 原生产单和制单两道上限分别校验。制单行由服务端推导，审核不改写已保存的来源。 */
    private Map<Long, MpsLine> verifyMps(CooperationDocument doc, List<CooperationLine> rows, boolean editing) {
        if (doc.mpsId == null) {
            if (editing) rows.forEach(row -> row.mpsLineId = null);
            return Map.of();
        }
        var selected = references.execution(doc.mpsId, doc.productionId, true);
        var used = allocations.mpsUsed(doc.productionId, doc.mpsId, doc.processId, doc.id);
        bindMps(rows, selected, used, editing);
        return selected.stream().collect(Collectors.toMap(MpsLine::getId, row -> row));
    }

    /** 合并同一生产行的分批加工，本工序其他单据已占用的数量不能再次使用。 */
    static void bindMps(List<CooperationLine> rows, List<MpsLine> selected, List<CooperationLine> used, boolean editing) {
        var bySource = selected.stream().collect(Collectors.toMap(MpsLine::getProductionLineId, row -> row));
        var remaining = selected.stream().collect(Collectors.toMap(MpsLine::getId, MpsLine::getQuantity));
        for (var prior : used) consume(remaining, prior.id, prior.quantity);
        for (var row : rows) {
            if (BOM.equals(row.lineType)) {
                if (editing) row.mpsLineId = null;
                continue;
            }
            var line = bySource.get(row.productionLineId);
            check(line != null && Objects.equals(line.itemId, row.styleId), "请选择制单内的款号及生产明细");
            if (editing) row.mpsLineId = line.id;
            check(line.id.equals(row.mpsLineId), "来源制单明细已变化，请重新核对");
            consume(remaining, line.id, row.quantity);
        }
    }

    /** 已选制单整单取行，历史加工行只允许匹配原制单内的同一条配码。 */
    private Map<Long, MpsLine> receiptLines(CooperationDocument source, boolean lock) {
        return references.execution(source.mpsId, source.productionId, lock).stream()
                .collect(Collectors.toMap(MpsLine::getId, line -> line));
    }

    /** 同一生产单锁内计算制单净入库剩余，选单时只作预览。 */
    private Map<Long, BigDecimal> mpsRemaining(Map<Long, MpsLine> selected, Long exclude) {
        var limits = selected.values().stream()
                .collect(Collectors.toMap(MpsLine::getId, MpsLine::getQuantity));
        for (var used : allocations.mpsReceived(limits.keySet(), null, exclude)) {
            limits.computeIfPresent(used.id, (id, total) -> total.subtract(used.quantity));
        }
        return limits;
    }

    /** 退货冲销按退货行→入库行→加工行还原制单份额，已抵减的库存必须能全部加回。 */
    private Map<Long, MpsLine> verifyMpsReceipts(CooperationKind kind, CooperationDocument doc, List<CooperationLine> rows,
                                   CooperationDocument parent, Map<Long, CooperationLine> origin, Set<Long> children) {
        boolean returning = kind == processreturn;
        var work = returning ? source(process, parent.sourceId) : parent;
        require(work != null);
        if (work.mpsId == null) return Map.of();
        var output = returning ? children(work.id).stream()
                .collect(Collectors.toMap(CooperationLine::getId, row -> row)) : origin;
        var selected = receiptLines(work, true);
        var limits = mpsRemaining(selected, returning ? null : doc.id);
        for (var row : rows) {
            var direct = origin.get(row.sourceLineId);
            var line = returning ? output.get(direct.sourceLineId) : direct;
            check(line != null && line.mpsLineId != null, "加工来源已变化，请核对制单配码");
            var batch = selected.get(line.mpsLineId);
            check(batch != null && batch.productionLineId.equals(line.productionLineId)
                    && batch.itemId.equals(line.styleId), "加工来源与制单配码不符");
            if (batch.setItemId != null) {
                // 冲销退货按原入库行核规格，前端不提交退货行规格。
                var receipt = returning ? direct : row;
                check(batch.childSkuId != null && batch.childSkuId.equals(receipt.skuId), "请按子款制单选择对应的货品规格");
                children.add(row.sourceLineId);
            }
            consume(limits, line.mpsLineId, row.quantity);
        }
        return selected;
    }

    /** 查询同一来源行上次扣减后的余额 -> 仅接受正数 -> 本批次累计超量即整单失败。 */
    private static void consume(Map<Long, BigDecimal> remaining, Long key, BigDecimal quantity) {
        check(key != null && remaining.containsKey(key), "请选择当前来源单内的有效明细");
        check(quantity != null && quantity.signum() > 0, "转单数量必须大于零");
        // 使用精确十进制，不按行四舍五入。
        var left = remaining.get(key).subtract(quantity);
        check(left.signum() >= 0, "本次合计超过来源可用数量，请刷新后重试");
        remaining.put(key, left);
    }
}
