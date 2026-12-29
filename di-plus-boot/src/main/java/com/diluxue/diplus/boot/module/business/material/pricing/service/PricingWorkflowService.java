package com.diluxue.diplus.boot.module.business.material.pricing.service;

import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.material.pricing.dao.MaterialPricingDao;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.dto.*;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.entity.MaterialPricingEntity;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.vo.MaterialPricingVO;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import jakarta.validation.Validator;
import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.diluxue.diplus.boot.module.business.material.pricing.service.MaterialPricingService.*;

/** 询报价批次仅编排行动作，单行沿用定价服务的来源锁、字段权限、版本和变更审计。 */
@Service
@RequiredArgsConstructor
public class PricingWorkflowService {
    private final MaterialPricingService pricing;
    private final MaterialPricingDao rules;
    private final DataScopeResolver resolver;
    private final FieldAccess fields;
    private final Validator validator;

    /** 同一批次按主键顺序锁定，任意一行被撤权或已变化时整批回滚。 */
    @Transactional(rollbackFor = Exception.class)
    public void review(String action, MaterialPricingReviewDTO input) {
        require(REVIEW_ACTIONS.contains(action) && allowed(PREFIX + "query") && allowed(PREFIX + action));
        var rows = input.getRows();
        check(rows.stream().map(MaterialPricingActionDTO::getId).distinct().count() == rows.size(), "请勿重复选择同一规则");
        var policy = pricing.reviewPolicy();
        rows.stream().sorted(Comparator.comparing(MaterialPricingActionDTO::getId))
                .forEach(row -> pricing.review(row, action, policy));
    }

    /** 同批刷新只锁定已校验草稿，失效来源使整批撤销。 */
    @Transactional(rollbackFor = Exception.class)
    public void refreshColors(MaterialPricingReviewDTO input) {
        var rows = input.getRows();
        check(rows.stream().map(MaterialPricingActionDTO::getId).distinct().count() == rows.size(), "请勿重复选择同一规则");
        rows.stream().sorted(Comparator.comparing(MaterialPricingActionDTO::getId)).forEach(pricing::refreshColor);
    }

    /** 原单与目标列独立核对。供应商不能替换已有采购的往来方。 */
    private void requireSources(OrderKind kind) {
        boolean bom = kind == OrderKind.PRODUCTION_ORDER;
        String head = kind.resource;
        require(allowed(PREFIX + "query") && allowed(PREFIX + "add") && allowed(PREFIX + "importPrice")
                && allowed("order:" + head.toLowerCase(Locale.ROOT) + ":query")
                && Stream.of("orderNo", "status", "currencyId", bom ? "productionBom" : "lines")
                        .allMatch(k -> fields.canView(head, k)));
        if (!bom) require(fields.canView(head, "partyId") && (kind.requisition() || allowed(PREFIX + "history")));
        require(Stream.of("price", "unitName", bom ? "materialId" : "itemId", bom ? "specName" : "spec",
                        bom ? "colorNumber" : "colorCode").allMatch(k -> fields.canView(head + (bom ? "Bom" : "Line"), k)));
        pricing.requireMatchFields(true);
        require(Stream.of("materialId", "supplierId", "currencyId", "spec", "colorCode", "unitName",
                "price", "minQty", "validFrom").allMatch(k -> fields.canEdit(RESOURCE + "Create", k)));
    }

    /** 单据只提供已落库的价格，不接受客户端上传的成本、币种和物料。 */
    static MaterialPricingEntity draft(MaterialPricingImportDTO input, MaterialPricingVO source) {
        check(source.getPrice() != null, "原单存在未定价明细，请先核对来源");
        var row = new MaterialPricingEntity();
        row.setMaterialId(source.getMaterialId());
        row.setSupplierId(input.getSupplierId());
        row.setCurrencyId(source.getCurrencyId());
        row.setUnitName(source.getUnitName());
        row.setSpec(source.getSpec());
        row.setColorCode("PRODUCTION_ORDER".equals(input.getKind())
                ? PricingMatch.colorCode(source.getColorCode()) : source.getColorCode());
        row.setPrice(source.getPrice());
        row.setValidFrom(input.getValidFrom());
        row.setMinQty(BigDecimal.ZERO);
        normalize(row);
        row.setRemark(null);
        return row;
    }

    /** 同批供应商、日期及起点固定，其余维度按数据库精确文本匹配。 */
    private record Key(Long material, Long currency, String unit, String spec, String color) {
        static Key of(MaterialPricingEntity row) {
            return new Key(row.getMaterialId(), row.getCurrencyId(), row.getUnitName(), row.getSpec(), row.getColorCode());
        }
    }

    /** 相同条款同价合并，异价拒绝，避免最后一行覆盖前面已核准的值。 */
    static List<MaterialPricingEntity> additions(List<MaterialPricingEntity> existing, List<MaterialPricingEntity> imported) {
        var seen = new HashMap<Key, BigDecimal>();
        // 先只登记本次实际引入的档位。旧草稿若存在多个不同价格，不得让最后一条掩盖冲突。
        var requested = imported.stream().map(Key::of).collect(Collectors.toSet());
        for (var row : existing) {
            // 其他档位不参与本次核价，不因无关冲突阻断引价。
            var key = Key.of(row);
            if (!requested.contains(key)) continue;
            // 同档的每一条既有报价都必须一致，比较时忽略末尾零。
            var previous = seen.putIfAbsent(key, row.getPrice());
            check(previous == null || samePrice(row.getPrice(), previous), "同一档位存在不同报价，请拆分生效日期或核对原单");
        }
        var added = new ArrayList<MaterialPricingEntity>();
        for (var row : imported) {
            var previous = seen.putIfAbsent(Key.of(row), row.getPrice());
            if (previous == null) added.add(row);
            else check(samePrice(row.getPrice(), previous), "同一档位存在不同报价，请拆分生效日期或核对原单");
        }
        return added;
    }

    /**
     * 采购首次审核后按原单引价。复核已锁定的单据与新增权限，校验原单字段，再整批写入待核报价。
     * @param order 通过采购状态及版本条件更新的单头
     * @param lines 同一事务读取的原单明细
     */
    @Transactional(rollbackFor = Exception.class)
    public void fromPurchase(TradeOrderEntity order, List<OrderLineEntity> lines) {
        // 仅接受采购审核入口，禁止使用其他单据来源的物料或价格。
        var kind = OrderKind.current();
        require((kind == OrderKind.FABRIC_PURCHASE || kind == OrderKind.ACCESSORY_PURCHASE)
                && kind.name().equals(order.getKind()) && "APPROVED".equals(order.getStatus()));
        // 开放平台不得借采购审核越过原单、引价和报价新增授权。
        RequestUtil.requireOpenRoute("GET /openapi/order/" + (kind.accessory() ? "accessory" : "fabric") + "-purchase/{id}");
        RequestUtil.requireOpenRoute("POST /openapi/material/pricing/purchase-imports");
        RequestUtil.requireOpenRoute("POST /openapi/material/pricing");
        requireSources(kind);
        require(fields.canView(kind.resource, "orderDate"));
        // 按采购开单日生效。缺价与精度超限时整张采购审核回滚。
        var input = new MaterialPricingImportDTO();
        input.setKind(kind.name());
        input.setValidFrom(order.getOrderDate());
        input.setSupplierId(order.getPartyId());
        // 只比较该单中同档的颜色快照，防止同价不同供方色号被静默合并。
        var indexed = new LinkedHashMap<Key, MaterialPricingEntity>();
        for (var line : lines) {
            // 来源行须与本次采购单一致，不能绑定跨单明细。
            check(order.getId().equals(line.getOrderId()) && line.getId() != null, "采购明细来源已变化，请刷新");
            // 复用原单引价的币种、规格、物料色号、数量起点和有效期校验。
            var source = BeanUtil.copy(line, MaterialPricingVO.class);
            source.setMaterialId(line.getItemId());
            source.setCurrencyId(order.getCurrencyId());
            var row = draft(input, source);
            // 明确绑定首个同档采购行，两侧供方颜色字段单独复核。
            row.setPurchaseId(order.getId());
            row.setPurchaseLineId(line.getId());
            row.setSupplierColor(line.getSupplierColor());
            row.setSupplierColorCode(line.getSupplierColorCode());
            normalize(row);
            if (row.getSupplierColor() != null || row.getSupplierColorCode() != null) {
                require(Stream.of("supplierColor", "supplierColorCode").allMatch(key -> fields.canView(kind.resource + "Line", key)
                        && fields.canView(RESOURCE, key) && fields.canEdit(RESOURCE + "Create", key)));
            }
            // 同一报价不跨规格、币种或单位合并，异价或颜色冲突时提示经办人先核对。
            var prior = indexed.putIfAbsent(Key.of(row), row);
            check(prior == null || samePrice(prior.getPrice(), row.getPrice())
                    && Objects.equals(prior.getSupplierColor(), row.getSupplierColor())
                    && Objects.equals(prior.getSupplierColorCode(), row.getSupplierColorCode()),
                    "同一采购档位的报价或供方颜色不一致，请核对采购明细");
        }
        // 沿用手工引价的已有报价冲突检查，生成的草稿不会自动审核或立即生效。
        check(!indexed.isEmpty(), "采购单缺少可引价明细");
        saveDrafts(input, List.copyOf(indexed.values()));
    }

    /**
     * 采购撤审或审后拒绝时，先锁定本单的未停用报价，逐一检查授权、状态与版本，再经原停用服务记录审计。
     * @param order 受原采购数据范围及版本保护的单头
     */
    @Transactional(rollbackFor = Exception.class)
    public void revokePurchase(TradeOrderEntity order) {
        // 只按已锁定采购单的真实供应商和主键反查，手工引价及其他单据不参与。
        var linked = rules.lockPurchasePrices(order.getPartyId(), order.getId());
        if (linked.isEmpty()) return;
        // 不允许在看不到全部下游的情况下撤销部分价格。
        RequestUtil.requireOpenRoute("PUT /openapi/material/pricing/disables");
        require(allowed(PREFIX + "query") && allowed(PREFIX + "disable") && fields.canView(RESOURCE, "status"));
        var ids = linked.stream().map(MaterialPricingEntity::getId).toList();
        require(pricing.extensionIds(ids).size() == ids.size());
        // 报价一经修改、提交或审核，须经办人主动退回草稿或确认停用，不得由采购反审抹去。
        check(linked.stream().allMatch(row -> "DRAFT".equals(row.getStatus()) && Integer.valueOf(0).equals(row.getVersion())),
                "采购生成的报价已修改或已办理，请先在阶梯损耗与采购价中停用关联报价");
        for (var row : linked) {
            // 只停用仍保留初始版本的草稿，任一失败均撤销整批及采购单状态变更。
            var action = new MaterialPricingActionDTO();
            action.setId(row.getId());
            action.setVersion(row.getVersion());
            pricing.disable(action);
        }
    }

    /** 批次读取原单、逐一核验来源、只写入未重复的草稿。 */
    @Transactional(rollbackFor = Exception.class)
    public int importPrices(MaterialPricingImportDTO input) {
        var kind = OrderKind.valueOf(input.getKind());
        requireSources(kind);
        var numbers = new HashSet<>(input.getOrderNos());
        check(numbers.size() == input.getOrderNos().size(), "请勿重复填写原单号");
        var sources = rules.importSources(input, resolver.resolve(kind.scope));
        check(sources.size() <= 100, "引价明细超过一百行，请分批办理");
        check(numbers.equals(sources.stream().map(MaterialPricingVO::getOrderNo).collect(Collectors.toSet())),
                "请核对原单号、审核状态、供应商及来源权限");
        // 手工引价与采购自动引价复用同一套冲突检测，手工不建立反审关联。
        return saveDrafts(input, sources.stream().map(row -> draft(input, row)).toList());
    }

    /** 校验所有来源后按同档同价去重。由采购审核生成的草稿单独保存原单行关联。 */
    private int saveDrafts(MaterialPricingImportDTO input, List<MaterialPricingEntity> rows) {
        // 同供应商首次引价时，READ COMMITTED 下空集无法互斥。先锁唯一的供方主键，再取来源共享锁及同档现价。
        require(input.getSupplierId() != null && input.getSupplierId().equals(rules.lockImportSupplier(input.getSupplierId())));
        for (var row : rows) {
            pricing.validateSources(row);
            check(validator.validate(BeanUtil.copy(row, MaterialPricingAddDTO.class)).isEmpty(),
                    "原单存在超出报价长度或精度的明细，请核对规格、色号、单位和价格");
        }
        var ids = rows.stream().map(MaterialPricingEntity::getMaterialId).collect(Collectors.toSet());
        var added = additions(rules.importExisting(input, ids), rows);
        for (var row : added) {
            // 普通手工引价不受源单后续撤审影响。
            var draft = BeanUtil.copy(row, MaterialPricingAddDTO.class);
            if (row.getPurchaseId() == null) pricing.create(draft);
            else pricing.createPurchaseDraft(draft, row.getPurchaseId(), row.getPurchaseLineId());
        }
        RequestUtil.verifyCurrentSession();
        return added.size();
    }
}
