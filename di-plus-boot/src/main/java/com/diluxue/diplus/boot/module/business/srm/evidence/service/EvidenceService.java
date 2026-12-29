package com.diluxue.diplus.boot.module.business.srm.evidence.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.cooperation.controller.admin.CooperationController;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationService;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.FinanceLedgerQueryDTO;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceKind;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceLedgerService;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.material.item.service.MaterialItemService;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.dto.MaterialPricingQueryDTO;
import com.diluxue.diplus.boot.module.business.material.pricing.service.MaterialPricingService;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.progress.domain.dto.query.PurchaseProgressQueryDTO;
import com.diluxue.diplus.boot.module.business.progress.domain.vo.PurchaseProgressVO;
import com.diluxue.diplus.boot.module.business.progress.domain.vo.PurchaseTraceVO;
import com.diluxue.diplus.boot.module.business.progress.service.PurchaseProgressService;
import com.diluxue.diplus.boot.module.business.sample.dao.SampleDocumentDao;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleDocument;
import com.diluxue.diplus.boot.module.business.sample.service.SampleKind;
import com.diluxue.diplus.boot.module.business.sample.service.SampleService;
import com.diluxue.diplus.boot.module.business.srm.directory.constant.SrmMainEnum;
import com.diluxue.diplus.boot.module.business.srm.directory.domain.vo.SrmDirectoryVO;
import com.diluxue.diplus.boot.module.business.srm.directory.service.SrmDirectoryService;
import com.diluxue.diplus.boot.module.business.srm.evidence.constant.EvidenceKind;
import com.diluxue.diplus.boot.module.business.srm.evidence.domain.dto.query.EvidenceQueryDTO;
import com.diluxue.diplus.boot.module.business.srm.evidence.domain.vo.EvidenceRowVO;
import com.diluxue.diplus.boot.module.business.srm.evidence.domain.vo.EvidenceVO;
import com.diluxue.diplus.boot.module.business.srm.relation.service.RelationService;
import com.diluxue.diplus.boot.module.business.supply.constant.InboundMode;
import com.diluxue.diplus.boot.module.business.supply.constant.InspectionSource;
import com.diluxue.diplus.boot.module.business.supply.constant.InspectionType;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

import static com.diluxue.diplus.boot.module.business.srm.evidence.constant.EvidenceKind.*;

/**
 * 评分页只读联查。先识别真实往来身份，再使用原记录范围及字段权计算，不产生评分或财务动作。
 * @author DiPlus
 * @since 2026/12/29
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class EvidenceService {
    /** 与采购进度、外协和定价原列表的批量上限一致。 */
    private static final int BATCH = 500;
    /** 允许查询完整闰年的记录。 */
    private static final int MAX_DAYS = 366;
    /** 证据授权与来源列授权独立。 */
    private static final String EVIDENCE = "srmEvidence";
    /** 采购行投影列来自已裁剪的进度报表。 */
    private static final String PROGRESS = "purchaseProgress";
    /** 业务追溯的逐列权限独立于采购进度。 */
    private static final String TRACE = "purchaseTrace";
    /** 已审单据才可形成样品、外协、收货与质检依据。 */
    private static final String APPROVED = "APPROVED";
    /** 特采以采购入库单当前过账状态为准。 */
    private static final String POSTED = "POSTED";
    /** 采购价格走财审流程时的生效状态。 */
    private static final String FINANCED = "FINANCED";
    /** 权限不可用时不披露底层原单是否存在。 */
    private static final String UNAVAILABLE = "来源或字段未授权，无法核实";
    private final FieldAccess fields;
    private final RelationService relations;
    private final SrmDirectoryService directory;
    private final PartnerArchiveService partners;
    private final MaterialItemService materials;
    private final DataScopeOperations scopes;
    private final PurchaseProgressService progress;
    private final SupplyDao supply;
    private final MaterialPricingService prices;
    private final CooperationService cooperation;
    private final FinanceLedgerService ledger;
    private final SampleService samples;
    private final SampleDocumentDao sampleDocuments;
    private final SupplyService supplyService;

    /**
     * 校验区间与入口 -> 在组合权限内重读往来身份和分类 -> 分别查证采购、样单、外协与财务。
     * @param input 正整数关系键和闭区间
     * @return 七类来源，越权拒绝，无可用样本的分组不补零
     */
    @Transactional(readOnly = true)
    public List<EvidenceVO> queryList(EvidenceQueryDTO input) {
        // 限制业务日期范围，防止跨年超长查询。
        if (input.getDateStart().getYear() < 1000 || input.getDateEnd().getYear() > 9999
                || input.getDateEnd().isBefore(input.getDateStart())
                || ChronoUnit.DAYS.between(input.getDateStart(), input.getDateEnd()) >= MAX_DAYS) {
            // 审计仅留组合定位键。
            log.error("评分证据 - 统计区间不合法, relationId: {}", input.getRelationId());
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "请选择起止有序、最多366天的统计区间");
        }
        // 组合与分类均须获准，客户端不可越过组合直接指定供应商。
        require(allowed("srm:evidence:query") && allowed("srm:score:query") && allowed("srm:relation:query")
                && allowed("srm:directory:query") && see("srmScore", "relationId", "items", "code")
                && see("srmRelation", "archiveId", "categoryId") && see("srmDirectory", "mainName", "firstName", "name"));
        // 外部调用不能凭联查授权绕过原组合、目录接口。
        RequestUtil.requireOpenRoute("GET /openapi/srm/score/page");
        RequestUtil.requireOpenRoute("GET /openapi/srm/relation/{id}");
        RequestUtil.requireOpenRoute("GET /openapi/srm/directory/{id}");
        // 详情服务按本人可见的原记录回查。
        var relation = relations.queryDetail(input.getRelationId());
        require(relation.getArchiveId() != null && relation.getCategoryId() != null);
        // 档案与规范分类分开判定，供应商和同名加工厂不能混算。
        var category = directory.queryDetail(relation.getCategoryId());
        var archive = partners.lambdaQuery().select(PartnerArchiveEntity::getArchiveType)
                .eq(PartnerArchiveEntity::getId, relation.getArchiveId()).one();
        // 以真实档案类型、原档案引用权共同决定来源范围。
        var role = archive == null ? null : PartnerArchiveEnum.fromValue(archive.getArchiveType());
        require(role != null && partners.canReference(role));
        // 统一时间仅标记实时查证，不能伪装成业务冻结快照。
        var cutoff = DateUtil.now();
        var groups = new EnumMap<EvidenceKind, EvidenceVO>(EvidenceKind.class);
        for (var kind : EvidenceKind.values()) {
            // 缺权时仅保留固定类别和提示，不给出零样本。
            var group = new EvidenceVO();
            group.setKind(kind.getValue());
            group.setTitle(kind.getDesc());
            group.setCutoff(cutoff);
            group.setExclusion(UNAVAILABLE);
            group.setRows(new ArrayList<>());
            groups.put(kind, group);
        }
        // 不提供任何证据列时，禁止借剔除理由反查业务记录是否存在。
        if (!see(EVIDENCE, "rows") || !List.of("source", "sourceNo", "businessDate", "itemName", "detail").stream()
                .anyMatch(key -> see(EVIDENCE, key))) {
            groups.values().forEach(group -> group.setRows(null));
            return List.copyOf(groups.values());
        }
        // 只有具有独立查看权的分类映射可以用来归集本类采购。
        if (role == PartnerArchiveEnum.SUPPLIER && !SrmMainEnum.FACTORY.getValue().equals(category.getMainName())) {
            // 物料归集和采购价共同使用相同的供应商与分类口径。
            materialEvidence(input, relation.getArchiveId(), category, groups);
        } else {
            // 工厂不借用供应商采购与价格数据。
            for (var kind : List.of(DELIVERY, QUALITY, PURCHASE, PRICE)) {
                groups.get(kind).setExclusion("非面辅料供应商组合，不能按供应商采购归集");
            }
        }
        // 无二级分类键的原单只作为同档待核记录，不计入组合评分。
        sampleEvidence(input, relation.getArchiveId(), role, groups.get(SAMPLE));
        cooperationEvidence(input, relation.getArchiveId(), role, groups.get(COOPERATION));
        financeEvidence(input, relation.getArchiveId(), role, groups.get(FINANCE));
        // 对下钻行、派生数和摘要同时复核目标列，避免合计透露已隐藏的依据。
        groups.values().forEach(this::protect);
        log.info("评分证据 - 只读查证, relationId: {}", input.getRelationId());
        return List.copyOf(groups.values());
    }

    /** 检查主入口 -> 越权且记录不存在时统一拒绝，避免反查。 */
    private static void require(boolean condition) {
        if (!condition) {
            // 不记录来源号、金额或其他证据。
            log.error("评分证据 - 无可见组合或来源, userId: {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对供货组合、分类和往来单位授权");
        }
    }

    /** 读取请求主体 -> 普通账号使用本次授权交集，未登录拒绝。 */
    private static boolean allowed(String action) {
        // 使用与原业务服务相同的请求上下文。
        var actor = RequestUtil.getRequestUser();
        var grants = RequestUtil.getUserPermission();
        return actor != null && (Boolean.TRUE.equals(actor.getAdministratorFlag())
                || grants != null && grants.getPermissionList() != null && grants.getPermissionList().contains(action));
    }

    /** 枚举必需列 -> 任一不可见时拒绝对应指标。 */
    private boolean see(String resource, String... keys) {
        // 未知字段和未授权字段一律不能用于拼接与计算。
        return Arrays.stream(keys).allMatch(key -> fields.canView(resource, key));
    }

    /** 核对汇总的基础列 -> 无明细或样本权则隐藏依赖的派生值，具体列由统一序列化器继续裁剪。 */
    private void protect(EvidenceVO group) {
        // 数量和摘要不得用来反查无权来源。
        if (!see(EVIDENCE, "rows", "source", "businessDate", "detail")) {
            group.setSampleCount(null);
            group.setSummary(null);
        }
        if (!see(EVIDENCE, "sampleCount")) group.setSummary(null);
        // 只有编号和来源都可见时才有可操作的下钻定位。
        if (!see(EVIDENCE, "source", "sourceNo")) {
            group.getRows().forEach(row -> row.setSourceId(null));
        }
        if (!see(EVIDENCE, "rows")) group.setRows(null);
    }

    /** 取可信来源主键与说明 -> 建立仅用于下钻的明细，调用方另按授权填入业务内容。 */
    private static EvidenceRowVO row(Long id, String kind, String title, String number, LocalDate date) {
        // 单行即单头的来源使用同一主键，采购行和财务流水另设主单键。
        var out = new EvidenceRowVO();
        out.setId(id);
        out.setSourceKind(kind);
        out.setSource(title);
        out.setSourceNo(number);
        out.setSourceId(number == null ? null : id);
        out.setBusinessDate(date);
        return out;
    }

    /** 读取有效样本数量 -> 无样本只返回原因，有样本则附摘要。 */
    private static void finish(EvidenceVO group, int count, String summary, String reason) {
        // 保留不可计算的空状态，不能与有判定但分子为零混同。
        if (count > 0) {
            group.setSampleCount(count);
            group.setSummary(summary);
        }
        group.setExclusion(count > 0 ? reason : "无可核实样本。" + reason);
    }

    /** 检查可用物料节点 -> 取档案范围交集 -> 分别计算报价与采购进度。 */
    private void materialEvidence(EvidenceQueryDTO input, Long supplier, SrmDirectoryVO category,
                                  Map<EvidenceKind, EvidenceVO> groups) {
        // 服务端从分类读取面辅类型，不能借面料权限读取辅料。
        var source = MaterialArchive.of(SrmMainEnum.ACCESSORY.getValue().equals(category.getMainName()));
        if (!allowed(source.permission + "query") || !see(source.resource, "code", "name", "categoryId")
                || !see("srmDirectory", "materialCategoryIds") || !allowed("material:category:query")
                || !see("materialCategory", "name", "parentId", "disabledFlag")) return;
        // 物料分类和档案各自校验开放接口。
        RequestUtil.requireOpenRoute("GET /openapi/material/category/page");
        RequestUtil.requireOpenRoute(source.accessory() ? "GET /openapi/material/accessory/page" : "GET /openapi/material/item/page");
        // 当前映射仅按分类主键匹配，不按同名物料或手填供应商名称归集。
        var nodes = category.getMaterialCategoryIds();
        if (nodes == null || nodes.isEmpty()) {
            for (var kind : List.of(DELIVERY, PRICE, QUALITY, PURCHASE)) {
                groups.get(kind).setExclusion("无可用物料节点映射，待核实");
            }
            return;
        }
        // 使用常规范围而非个人关联扩展，避免扩大采购和定价来源。
        var query = materials.lambdaQuery().select(MaterialItemEntity::getId)
                .eq(MaterialItemEntity::getAccessoryFlag, source.accessory())
                .in(MaterialItemEntity::getCategoryId, nodes);
        var ids = scopes.query(query, source.scope, MaterialItemEntity::getDepartmentId).list().stream()
                .map(MaterialItemEntity::getId).collect(Collectors.toSet());
        // 定价有独立授权，不依赖采购单查看权。
        priceEvidence(input, supplier, source, ids, groups.get(PRICE));
        // 进度报表和实际采购单头、明细授权同时生效。
        var order = source.accessory() ? OrderKind.ACCESSORY_PURCHASE : OrderKind.FABRIC_PURCHASE;
        if (!allowed("order:purchaseprogress:query") || !allowed("order:" + order.resource.toLowerCase(Locale.ROOT) + ":query")
                || !see(PROGRESS, "accessoryFlag", "status", "supplierName", "orderNo", "dueDate", "quantity", "unitName")
                || !see(order.resource, "orderNo", "status", "lines", "partyId", "deliveryDate")
                || !see(order.resource + "Line", "itemId", "dueDate", "quantity", "unitName")) return;
        // 服务端查证既使用采购进度也使用原单，逐层复核开放应用权限。
        RequestUtil.requireOpenRoute(source.accessory() ? "GET /openapi/order/accessory-purchase/page" : "GET /openapi/order/fabric-purchase/page");
        RequestUtil.requireOpenRoute("GET /openapi/order/purchase-progress/page");
        // 进度链统一按采购行交期归期，明细优先，空值再取单头。
        var period = new PurchaseProgressQueryDTO();
        period.setAccessoryFlag(source.accessory());
        period.setDateStart(input.getDateStart());
        period.setDateEnd(input.getDateEnd());
        var purchases = progress.evidence(period, supplier, ids);
        // 原报表已复核单据、物料、仓库与所有间接来源。
        purchaseEvidence(purchases, order, groups.get(PURCHASE));
        if (!see(PROGRESS, "traces") || !see(TRACE, "kind", "status", "quantity", "bizDate")) return;
        // 逐笔收货和检验记录还需复核进度详情及对应的原单入口。
        RequestUtil.requireOpenRoute("GET /openapi/order/purchase-progress/{id}");
        // 收货和质检的样本相互独立，不用入库时间替代交期。
        if (see(PROGRESS, "receivedQty") && allowed(SupplyKind.Receipt.permission + "query")
                && see(SupplyKind.Receipt.resource, "bizDate", "quantity")) {
            RequestUtil.requireOpenRoute("GET /openapi/supply/Receipt/page");
            deliveryEvidence(purchases, order, groups.get(DELIVERY), DateUtil.today());
        }
        if (see(PROGRESS, "qualifiedQty", "rejectedQty", "inspectedQty") && see(TRACE, "rejected", "number")) {
            qualityEvidence(purchases, groups.get(QUALITY));
            // 特采入库及其复检为独立旁证，不进入合格数量或批次分母。
            qualityFollowUp(purchases, order, groups.get(QUALITY));
        }
    }

    /** 复用已裁剪的采购行 -> 明确来源版本和交期，不把原单备注拼成证据。 */
    private static EvidenceRowVO purchaseRow(PurchaseProgressVO source, OrderKind kind) {
        // 原行键用于定位，单头键用于打开源单。
        var out = row(source.getId(), kind.name(), kind.title, source.getOrderNo(), source.getDueDate());
        out.setSourceId(source.getOrderId());
        out.setItemName(source.getItemName());
        return out;
    }

    /** 逐行读取已授权进度 -> 只显示真实可用数量和最新回复扣点，不跨单位汇总。 */
    private void purchaseEvidence(List<PurchaseProgressVO> purchases, OrderKind order, EvidenceVO group) {
        // 原报表部分派生数在 Java 组装时仍有值，必须先核对所有参与展示的原列。
        boolean delivery = see(PROGRESS, "deliveredQty");
        boolean receipt = see(PROGRESS, "receivedQty");
        boolean net = see(PROGRESS, "netQty", "stockInQty", "returnedQty");
        boolean reply = see(PROGRESS, "replyPoints");
        for (var source : purchases) {
            // 无完整业务量时不以零代替。
            if (source.getQuantity() == null || source.getUnitName() == null) continue;
            var out = purchaseRow(source, order);
            // 未入库的不良退货不再从净入库中扣减。
            var detail = new StringJoiner("，");
            detail.add("采购 " + source.getQuantity() + " " + source.getUnitName());
            if (delivery && source.getDeliveredQty() != null) detail.add("已送 " + source.getDeliveredQty());
            if (receipt && source.getReceivedQty() != null) detail.add("已收 " + source.getReceivedQty());
            if (net && source.getNetQty() != null) {
                detail.add("入库 " + source.getStockInQty() + " − 退货 " + source.getReturnedQty() + " = 净入库 " + source.getNetQty());
            }
            if (reply && source.getReplyPoints() != null) detail.add("最新回复扣点 " + source.getReplyPoints());
            out.setDetail(detail.toString());
            group.getRows().add(out);
        }
        // 区间按约定交期归属，进度截止查证时点。
        finish(group, group.getRows().size(), "按有效采购行列示当前进度，数量不跨单位相加",
                "按应交日归期及当前物料分类核对。送收货取已审，入库与退货取已过账，冲销不计。缺权或链路不全的指标不展示。");
    }

    /** 核对已到期采购行 -> 按收货主键去重并累计至承诺日 -> 仅对完整的收货证据计算足量率。 */
    static void deliveryEvidence(List<PurchaseProgressVO> purchases, OrderKind order, EvidenceVO group, LocalDate today) {
        // 分子为截止承诺日已足量的行数，分母仅包括能完整核实的到期行。
        int onTime = 0;
        for (var purchase : purchases) {
            // 不用未到期、执行链越权或无采购量的行充当未达标样本。
            if (purchase.getDueDate() == null || purchase.getDueDate().isAfter(today) || purchase.getTraces() == null
                    || purchase.getReceivedQty() == null || purchase.getQuantity() == null
                    || purchase.getUnitName() == null || new BigDecimal(purchase.getQuantity()).signum() <= 0) continue;
            // 只读实际收货，剔除草稿、作废、入库和重复来源。
            var receipts = new LinkedHashMap<Long, PurchaseTraceVO>();
            for (var trace : purchase.getTraces()) {
                if (SupplyKind.Receipt.name().equals(trace.getKind()) && APPROVED.equals(trace.getStatus())) {
                    receipts.putIfAbsent(trace.getId(), trace);
                }
            }
            // 每笔有效收货必须有可见业务日期和数量，全部来源与已裁剪进度交叉核对。
            if (receipts.values().stream().anyMatch(r -> r.getBizDate() == null || r.getQuantity() == null)) continue;
            var all = receipts.values().stream().map(r -> new BigDecimal(r.getQuantity())).reduce(BigDecimal.ZERO, BigDecimal::add);
            if (all.compareTo(new BigDecimal(purchase.getReceivedQty())) != 0) continue;
            // 交期含当日，超期收货不计入。
            var received = receipts.values().stream().filter(r -> !r.getBizDate().isAfter(purchase.getDueDate()))
                    .map(r -> new BigDecimal(r.getQuantity())).reduce(BigDecimal.ZERO, BigDecimal::add);
            boolean enough = received.compareTo(new BigDecimal(purchase.getQuantity())) >= 0;
            if (enough) onTime++;
            // 版本仅标识本次所查原单，未冻结的历史承诺不得据此倒推。
            var out = purchaseRow(purchase, order);
            out.setDetail("采购版本 " + purchase.getVersion() + "，按期收货 " + received.toPlainString()
                    + " / " + purchase.getQuantity() + " " + purchase.getUnitName() + (enough ? "，足量" : "，未足量"));
            group.getRows().add(out);
        }
        // 只有可验证的行才构成分母。
        int due = group.getRows().size();
        finish(group, due, due == 0 ? null : "按期足量 " + rate(BigDecimal.valueOf(onTime), BigDecimal.valueOf(due)),
                "按现有采购版本的应交日期归期，明细优先。剔除未到期、缺承诺日或收货依据不完整的行。历史改期需回查原单。");
    }

    /** 用原始十进制计算 -> 只在显示百分数时保留两位，零分母由调用方排除。 */
    private static String rate(BigDecimal part, BigDecimal total) {
        // 显示分子与分母供人工复算。
        return part.stripTrailingZeros().toPlainString() + " / " + total.stripTrailingZeros().toPlainString()
                + "（" + part.movePointRight(2).divide(total, 2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString() + "%）";
    }

    /** 取原进度链已核实的检验键 -> 复核分档检验方式和范围 -> 排除免检及抽检后分单位统计。 */
    private void qualityEvidence(List<PurchaseProgressVO> purchases, EvidenceVO group) {
        // 仅使用进度追溯开放的收货质检，前检和复检已被源服务排除。
        var inspections = new LinkedHashMap<Long, PurchaseTraceVO>();
        var sources = new HashMap<Long, PurchaseProgressVO>();
        for (var purchase : purchases) {
            // 受限的采购行不能用可见的部分检验替代完整合格率。
            if (purchase.getTraces() == null || purchase.getQualifiedQty() == null || purchase.getUnitName() == null) continue;
            for (var trace : purchase.getTraces()) {
                // 已审单据按检验单主键去重，历史来料质检与分档检验不混用方式字段。
                var kind = SupplyKind.valueOf(trace.getKind());
                if (!kind.quality() || !APPROVED.equals(trace.getStatus()) || trace.getBizDate() == null
                        || kind.inspection() && !see(kind.resource, "inspectionType")) continue;
                inspections.putIfAbsent(trace.getId(), trace);
                sources.putIfAbsent(trace.getId(), purchase);
            }
        }
        // 对展示的真实检验入口各自核对应用授权，不能借另一种物料类型读取。
        inspections.values().stream().map(PurchaseTraceVO::getKind).distinct()
                .forEach(kind -> RequestUtil.requireOpenRoute("GET /openapi/supply/" + kind + "/page"));
        // 仅补查已通过原进度、间接来源和仓库检查的检验单；每类沿用独立范围。
        var types = new HashMap<Long, String>();
        for (var kind : List.of(SupplyKind.FabricQuality, SupplyKind.AccessoryQuality)) {
            var ids = inspections.values().stream().filter(t -> kind.name().equals(t.getKind())).map(PurchaseTraceVO::getId).toList();
            for (int start = 0; start < ids.size(); start += BATCH) {
                // 限定本类和已验证的主键集合；范围增强后立即查库。
                var query = Wrappers.lambdaQuery(SupplyRecord.class).select(SupplyRecord::getId, SupplyRecord::getInspectionType)
                        .eq(SupplyRecord::getKind, kind.name()).in(SupplyRecord::getId, ids.subList(start, Math.min(start + BATCH, ids.size())));
                supply.selectList(scopes.query(query, kind.scope, SupplyRecord::getDepartmentId))
                        .forEach(r -> types.put(r.getId(), r.getInspectionType()));
            }
        }
        // 聚合算法只接收上述已裁剪的来源。
        qualityRows(inspections.values(), sources, types, group);
    }

    /** 按真实检验方式区分样本 -> 同单位计算合格数量占比，跨单位只比较整批检验结论。 */
    static void qualityRows(Collection<PurchaseTraceVO> inspections, Map<Long, PurchaseProgressVO> sources,
                            Map<Long, String> types, EvidenceVO group) {
        // 数量始终按单位分桶，未判批次不得参与任何分母。
        var tested = new LinkedHashMap<String, BigDecimal>();
        var accepted = new HashMap<String, BigDecimal>();
        int decided = 0;
        int passed = 0;
        for (var trace : inspections) {
            // 原进度只允许收货检验进入追溯，入口类型与检验方式不可互换。
            var kind = SupplyKind.valueOf(trace.getKind());
            var type = types.get(trace.getId());
            var source = sources.get(trace.getId());
            var out = row(trace.getId(), kind.name(), kind.title, trace.getNumber(), trace.getBizDate());
            out.setItemName(source.getItemName());
            group.getRows().add(out);
            // 历史来料质检只有已检与拒收量，分档检验必须明确判为全检。
            if (kind.inspection() && !InspectionType.FULL.equalsValue(type)) {
                out.setDetail(InspectionType.EXEMPT.equalsValue(type) ? "免检，不计入" :
                        InspectionType.SAMPLE.equalsValue(type) ? "抽检，不能按整批计算" : "检验方式待核");
                continue;
            }
            if (trace.getQuantity() == null || trace.getRejected() == null) {
                out.setDetail("缺少检验判定");
                continue;
            }
            // 拒收量须能从已检量中扣除，无效或零分母单列。
            var inspected = new BigDecimal(trace.getQuantity());
            var rejected = new BigDecimal(trace.getRejected());
            if (inspected.signum() <= 0 || rejected.signum() < 0 || rejected.compareTo(inspected) > 0) {
                out.setDetail("检验数量待核");
                continue;
            }
            // 批次口径为检验单，整批无拒收才计合格批次。
            decided++;
            if (rejected.signum() == 0) passed++;
            var unit = source.getUnitName();
            tested.merge(unit, inspected, BigDecimal::add);
            accepted.merge(unit, inspected.subtract(rejected), BigDecimal::add);
            out.setDetail("已检 " + trace.getQuantity() + " " + unit + "，拒收 " + trace.getRejected() + " " + unit);
        }
        // 跨单位不加总数量。
        String summary = null;
        if (decided > 0) {
            var unit = tested.keySet().iterator().next();
            summary = tested.size() == 1 ? "数量合格率（" + unit + "）" + rate(accepted.get(unit), tested.get(unit))
                    : "无拒收检验单占比 " + rate(BigDecimal.valueOf(passed), BigDecimal.valueOf(decided));
        }
        finish(group, decided, summary, "按采购应交日的收货检验单统计。排除前检、复检、免检、抽检、未判及不完整来源。特采入库不改变检验结论。");
    }

    /** 取本期有权查看的入库键 -> 原检验单标明已过账特采 -> 独立列示经核实的入库复检。 */
    private void qualityFollowUp(List<PurchaseProgressVO> purchases, OrderKind order, EvidenceVO group) {
        // 仅有采购进度合计权限不能查看来源入库模式。
        var inbound = SupplyKind.Inbound;
        if (!allowed(inbound.permission + "query") || !see(PROGRESS, "stockInQty")
                || !see(inbound.resource, "sourceId", "purchaseId", "inboundMode", "quantity", "status")) return;
        // 入库键来自已验证的原单链，沿用完整进度及仓库范围。
        var ids = purchases.stream().filter(p -> p.getTraces() != null && p.getStockInQty() != null)
                .flatMap(p -> p.getTraces().stream()).filter(t -> inbound.name().equals(t.getKind())
                        && POSTED.equals(t.getStatus())).map(PurchaseTraceVO::getId).distinct().toList();
        if (ids.isEmpty()) return;
        RequestUtil.requireOpenRoute("GET /openapi/supply/Inbound/page");
        // 先建立原已审检验单索引，不允许特采反推无权质检。
        var rows = group.getRows().stream().collect(Collectors.toMap(EvidenceRowVO::getId, r -> r));
        var deviations = new HashMap<Long, BigDecimal>();
        for (int offset = 0; offset < ids.size(); offset += BATCH) {
            // 分批取已过账的特采量，按质检单聚合，不计入合格数。
            var batch = ids.subList(offset, Math.min(offset + BATCH, ids.size()));
            var query = Wrappers.lambdaQuery(SupplyRecord.class).select(SupplyRecord::getSourceId, SupplyRecord::getQuantity)
                    .eq(SupplyRecord::getKind, inbound.name()).eq(SupplyRecord::getInboundMode, InboundMode.DEVIATION.getValue())
                    .in(SupplyRecord::getId, batch);
            supply.selectList(scopes.query(query, inbound.scope, SupplyRecord::getDepartmentId))
                    .forEach(r -> deviations.merge(r.getSourceId(), r.getQuantity(), BigDecimal::add));
            // 复检按已授权的入库键取数，不与收货检验重复计算。
            reinspections(batch, order.accessory() ? SupplyKind.AccessoryQuality : SupplyKind.FabricQuality, group);
        }
        deviations.forEach((id, quantity) -> {
            // 特采只作为实际已审质检单的备注，永不改动检验判定。
            var original = rows.get(id);
            if (original != null) original.setDetail(original.getDetail() + "，另有特采入库 " + quantity.toPlainString());
        });
    }

    /** 复核分档检验字段 -> 按入库取复检 -> 交由供货服务二次收窄原档案、来源和采购范围。 */
    private void reinspections(List<Long> inboundIds, SupplyKind kind, EvidenceVO group) {
        // 原始检验与复检可能分属不同人员或部门，不能复用首检主键代替。
        if (!allowed(kind.permission + "query") || !see(kind.resource, "number", "status", "sourceType",
                "sourceId", "bizDate", "purchaseId", "materialId")) return;
        RequestUtil.requireOpenRoute("GET /openapi/supply/" + kind.name() + "/page");
        // 仅查询本类已审、明确来自入库的记录，避免同一来源键碰撞。
        var query = Wrappers.lambdaQuery(SupplyRecord.class)
                .select(SupplyRecord::getId, SupplyRecord::getNumber, SupplyRecord::getBizDate)
                .eq(SupplyRecord::getKind, kind.name()).eq(SupplyRecord::getStatus, APPROVED)
                .eq(SupplyRecord::getSourceType, InspectionSource.INBOUND.getValue()).in(SupplyRecord::getSourceId, inboundIds)
                .orderByDesc(SupplyRecord::getCreateTime, SupplyRecord::getId);
        var candidates = supply.selectList(scopes.query(query, kind.scope, SupplyRecord::getDepartmentId));
        if (candidates.isEmpty()) return;
        // 独立检验的间接来源必须仍可查。
        var visible = new HashSet<>(supplyService.inspectionIds(kind, candidates.stream().map(SupplyRecord::getId).toList()));
        for (var candidate : candidates) {
            if (!visible.contains(candidate.id)) continue;
            var out = row(candidate.id, kind.name(), kind.title, candidate.number, candidate.bizDate);
            out.setDetail("入库复检，单列不计入收货检验合格率");
            group.getRows().add(out);
        }
    }

    /** 先验价格与币种授权 -> 复用原分页 -> 只取对应物料、同档供应商与统计区间重叠的生效价。 */
    private void priceEvidence(EvidenceQueryDTO input, Long supplier, MaterialArchive source, Set<Long> ids, EvidenceVO group) {
        // 防止借证据反查价格、物料、颜色或隐藏的币种名称。
        if (!allowed("material:pricing:query") || !allowed("basic:currency:query") || !see("basicCurrency", "name")
                || !see("materialPricing", "materialId", "supplierId", "currencyId", "unitName", "spec", "colorCode",
                "minQty", "price", "validFrom", "validTo", "status")) return;
        // 复核价格和币种原接口授权。
        RequestUtil.requireOpenRoute("GET /openapi/material/pricing/page");
        RequestUtil.requireOpenRoute("GET /openapi/basic/currency/page");
        // 价格只作查证，不以今日新价回写旧单。
        var query = new MaterialPricingQueryDTO();
        query.setSupplierId(supplier);
        query.setAccessoryFlag(source.accessory());
        query.setPageSize((long) BATCH);
        query.setPageNum(1L);
        while (!ids.isEmpty()) {
            // 每页由定价服务复核实际物料、供应商与币种范围。
            var page = prices.queryPage(query);
            for (var price : page.getList()) {
                // 零价可用；空价、未生效及不相交的有效期排除。
                if (!ids.contains(price.getMaterialId()) || !supplier.equals(price.getSupplierId())
                        || !APPROVED.equals(price.getStatus()) && !FINANCED.equals(price.getStatus())
                        || price.getPrice() == null || price.getValidFrom() == null || price.getValidFrom().isAfter(input.getDateEnd())
                        || price.getValidTo() != null && price.getValidTo().isBefore(input.getDateStart())) continue;
                // 阶梯档位无独立业务单号，以规则主键定位原价。
                var out = row(price.getId(), "MATERIAL_PRICING", "物料采购价", null, price.getValidFrom());
                out.setSourceId(price.getId());
                out.setItemName(price.getMaterialName());
                out.setDetail(price.getPrice().toPlainString() + " " + Objects.toString(price.getCurrencyName(), "币种未定")
                        + "/" + price.getUnitName() + "，起订 " + price.getMinQty().toPlainString()
                        + "，规格 " + Objects.toString(price.getSpec(), "") + "，色号 " + Objects.toString(price.getColorCode(), "")
                        + "，截止 " + Objects.toString(price.getValidTo(), "长期"));
                group.getRows().add(out);
            }
            // 服务端分页完整遍历，不截断可用档位。
            if (page.getList().isEmpty() || query.getPageNum() * BATCH >= page.getTotal()) break;
            query.setPageNum(query.getPageNum() + 1);
        }
        finish(group, group.getRows().size(), "当前分类内有效期与窗口相交的生效采购价档位",
                "空价不计，零价保留。规格、颜色、工艺、税运、数量档或币种未经同口径核实，不计算偏差率。");
    }

    /** 只按加工厂主键筛选样品订单 -> 沿授权来源键回查已审排期和评审 -> 无可靠分类时只作为待核依据。 */
    private void sampleEvidence(EvidenceQueryDTO input, Long archive, PartnerArchiveEnum role, EvidenceVO group) {
        if (role != PartnerArchiveEnum.FACTORY) {
            group.setExclusion("样品订单仅能直接关联加工厂，缺少本供应商可靠依据，待人工核实");
            return;
        }
        // 样单没有按加工厂筛选的现成列表参数，使用与原单相同的权限、字段和常规范围。
        var order = SampleKind.order;
        if (!sampleReadable(order, "factoryId") || !samples.authorized(order, "dueDate")) return;
        var query = Wrappers.lambdaQuery(SampleDocument.class)
                .select(SampleDocument::getId, SampleDocument::getNumber, SampleDocument::getDate, SampleDocument::getDueDate)
                .eq(SampleDocument::getKind, order.name()).eq(SampleDocument::getStatus, APPROVED)
                .eq(SampleDocument::getFactoryId, archive).between(SampleDocument::getDate, input.getDateStart(), input.getDateEnd())
                .orderByDesc(SampleDocument::getCreateTime, SampleDocument::getId);
        // 只从已核实的加工厂样单建立下级来源索引。
        var visible = sampleDocuments.selectList(scopes.query(query, order.scope, SampleDocument::getDepartmentId));
        var numbers = new LinkedHashMap<Long, String>();
        for (var doc : visible) {
            // 模拟送厂不构成实际交样。
            var out = row(doc.id, order.name(), order.title, doc.number, doc.date);
            out.setDetail("预计出样 " + Objects.toString(doc.dueDate, "待核"));
            group.getRows().add(out);
            numbers.put(doc.id, doc.number);
        }
        // 子单范围独立复核，不凭父单授权直接读取评审内容。
        if (!numbers.isEmpty()) {
            sampleChildren(SampleKind.schedule, numbers, group);
            sampleChildren(SampleKind.review, numbers, group);
        }
        finish(group, visible.size(), "按样单日期列示本加工厂已审样单及关联记录",
                "仅同档待核，样单缺规范二级分类，实际交样与改样次数需核实。排除模拟送厂、客户报价及未审记录。");
    }

    /** 检查独立入口 -> 核对样单和来源所需每列，任一不足不查询。 */
    private boolean sampleReadable(SampleKind kind, String link) {
        // 复用样衣模块对关联单据的二次校验。
        if (!allowed(kind.permission + "query") || !List.of("number", "date", "status", link).stream()
                .allMatch(key -> samples.authorized(kind, key))) return false;
        // 样单、排期、评审各自按原模块和应用授权判断。
        RequestUtil.requireOpenRoute("GET /openapi/sample/" + kind.name() + "/page");
        return true;
    }

    /** 核验来源授权 -> 按样单主键分批读取 -> 仅展示可见的排期或评审结论。 */
    private void sampleChildren(SampleKind kind, Map<Long, String> numbers, EvidenceVO group) {
        if (!sampleReadable(kind, "sourceId")) return;
        // 评审结论独立授权，排期单不借用评审字段。
        boolean result = kind == SampleKind.review && samples.authorized(kind, "result");
        var ids = List.copyOf(numbers.keySet());
        for (int offset = 0; offset < ids.size(); offset += BATCH) {
            // 先限定原单和单据类型，再按本单的部门及创建人过滤。
            var query = Wrappers.lambdaQuery(SampleDocument.class)
                    .select(SampleDocument::getId, SampleDocument::getNumber, SampleDocument::getDate,
                            SampleDocument::getSourceId, SampleDocument::getResult)
                    .eq(SampleDocument::getKind, kind.name()).eq(SampleDocument::getStatus, APPROVED)
                    .in(SampleDocument::getSourceId, ids.subList(offset, Math.min(offset + BATCH, ids.size())))
                    .orderByDesc(SampleDocument::getCreateTime, SampleDocument::getId);
            var children = sampleDocuments.selectList(scopes.query(query, kind.scope, SampleDocument::getDepartmentId));
            for (var child : children) {
                // 关联单号继续服从证据单号授权。
                var out = row(child.id, kind.name(), kind.title, child.number, child.date);
                out.setDetail((see(EVIDENCE, "sourceNo") ? "关联样单 " + numbers.get(child.sourceId) : "已审")
                        + (result && child.result != null ? "，评审 " + child.result : ""));
                group.getRows().add(out);
            }
        }
    }

    /** 按真实身份选取外购或加工入口 -> 原服务按来源及范围分页 -> 只显示已审头单。 */
    private void cooperationEvidence(EvidenceQueryDTO input, Long archive, PartnerArchiveEnum role, EvidenceVO group) {
        // 成品外购仅使用供应商身份，两类加工只按加工厂身份查询。
        boolean factory = role == PartnerArchiveEnum.FACTORY;
        var kinds = factory ? List.of(CooperationKind.process, CooperationKind.material) : List.of(CooperationKind.buy);
        boolean accessible = false;
        for (var kind : kinds) {
            // 使用外协服务原有的来源档案与实际单据字段判断。
            if (!allowed(kind.permission + "query") || !List.of("number", "status", "date", factory ? "factoryId" : "supplierId")
                    .stream().allMatch(key -> cooperation.authorized(kind, key))) continue;
            // 外购、物料加工和加工分别核验原入口。
            RequestUtil.requireOpenRoute("GET /openapi/cooperation/" + kind.name() + "/page");
            accessible = true;
            for (int page = 1; ; page++) {
                // Query 中工厂键与供应商键互斥，使用服务端从组合取得的主键。
                var query = new CooperationController.Query(page, BATCH, null, APPROVED, null, null, null,
                        factory ? archive : null, factory ? null : archive, input.getDateStart(), input.getDateEnd(), null);
                var listing = cooperation.page(kind, query);
                for (var item : listing.list()) {
                    // 原服务只返回本次授权的字段和来源显示值。
                    var values = item.fields();
                    if (!archive.toString().equals(values.get(factory ? "factoryId" : "supplierId"))) continue;
                    var out = row(Long.valueOf((String) values.get("id")), kind.name(), kind.title,
                            (String) values.get("number"), LocalDate.parse((String) values.get("date")));
                    out.setDetail(values.get("dueDate") == null ? "已审核" : "约定交期 " + values.get("dueDate"));
                    group.getRows().add(out);
                }
                if (listing.list().isEmpty() || (long) page * BATCH >= listing.total()) break;
            }
        }
        if (accessible) finish(group, group.getRows().size(), "本档案可查的已审单据，按开单日归期",
                "仅同档待核，未确认本二级分类，不作为分类交付率。采购与加工身份分开。");
    }

    /** 按真实身份及记账区间读取授权流水 -> 复用原单金额裁剪 -> 另列授权未结原单上的已结金额。 */
    private void financeEvidence(EvidenceQueryDTO input, Long archive, PartnerArchiveEnum role, EvidenceVO group) {
        // 业务账的每个分组、定位与金额字段均需单独授权。
        if (!allowed("finance:ledger:query") || !see("financeLedger", "payable", "partnerType", "partnerId", "partnerName",
                "currencyCode", "number", "kind", "entryTime", "eventType", "net")) return;
        // 台账接口独立于来源单权限。
        RequestUtil.requireOpenRoute("GET /openapi/finance/ledger/page");
        // 台账自身计算跨期及冲销，查证只列本期真实记账事件。
        var query = new FinanceLedgerQueryDTO();
        query.setView(FinanceLedgerQueryDTO.View.DETAIL);
        query.setPartnerType(FinanceKind.Partner.valueOf(role.name()));
        query.setPartnerId(archive);
        query.setStartDate(input.getDateStart());
        query.setEndDate(input.getDateEnd());
        query.setPageNum(1L);
        query.setPageSize((long) BATCH);
        var events = ledger.queryPage(query);
        // 核销与实际流水区分，未结视图只用于按同单回查已结、未结，绝不另算一笔付款。
        var balances = new HashMap<Long, String>();
        if (!events.getList().isEmpty() && see("financeLedger", "settledAmount", "unsettledAmount")) {
            query.setView(FinanceLedgerQueryDTO.View.OPEN);
            var open = ledger.queryPage(query);
            for (var entry : open.getList()) {
                if (entry.getDocumentId() != null && entry.getSettledAmount() != null && entry.getUnsettledAmount() != null) {
                    balances.put(entry.getDocumentId(), "，当前已结 " + entry.getSettledAmount().toPlainString()
                            + "，未结 " + entry.getUnsettledAmount().toPlainString());
                }
            }
        }
        // 同类来源只校验一次授权，避免逐流水调用外部身份复核。
        events.getList().stream().filter(e -> e.getDocumentId() != null).map(e -> FinanceKind.valueOf(e.getKind()))
                .distinct().forEach(kind -> RequestUtil.requireOpenRoute("GET /openapi/finance/" + kind.name() + "/page"));
        // 只展示有原单下钻权限的流水，来源号或定位权缺失时不披露该行。
        for (var entry : events.getList()) {
            if (entry.getDocumentId() == null || entry.getNumber() == null || entry.getNet() == null) continue;
            var kind = FinanceKind.valueOf(entry.getKind());
            var out = row(Long.valueOf(entry.getId()), kind.name(), kind.title, entry.getNumber(), entry.getEntryTime().toLocalDate());
            out.setSourceId(entry.getDocumentId());
            out.setDetail(FinanceKind.Status.valueOf(entry.getEventType()).title + " " + entry.getNet().toPlainString()
                    + " " + entry.getCurrencyCode() + balances.getOrDefault(entry.getDocumentId(), ""));
            group.getRows().add(out);
        }
        finish(group, group.getRows().size(), "按记账日列示有权回查的往来流水，保留冲销方向和原币",
                "仅同档待核，未按分类归因。分期与预付占用不作付款。仅展示有权未结原单的已结信息。"
                        + (events.getTotal() > BATCH ? "仅列最近500笔范围，请缩短区间查看其余流水。" : ""));
    }
}
