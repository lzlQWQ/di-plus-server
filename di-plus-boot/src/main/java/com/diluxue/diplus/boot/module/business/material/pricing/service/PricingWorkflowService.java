package com.diluxue.diplus.boot.module.business.material.pricing.service;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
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
import lombok.Getter;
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

    /** 仅返回处理结论，不通过预览泄露既有报价或其他来源明细。 */
    @Getter
    @RequiredArgsConstructor
    private enum Decision implements BaseEnum {
        ADD("新增草稿"), MERGE("同档同价合并"), EXISTS("报价已存在"),
        CONFLICT("同档异价"), UNAVAILABLE("物料不可用或无权引用"), INVALID("计价字段缺失或不符合报价规则");

        /** 面向使用者的核对结论。 */
        private final String desc;

        /** 返回稳定的逐行结论编码。 */
        @Override
        public String getValue() {
            return name();
        }
    }

    /** 同档所有行共用核价结论，展示和写入均保留第一条同价来源，冲突标记整个档位。 */
    private static List<Decision> decisions(List<MaterialPricingEntity> existing, List<MaterialPricingEntity> imported) {
        // 只核对明确选择的档位。不同规格或币种的旧报价不参与本次引价。
        var requested = new HashMap<Key, BigDecimal>();
        // 标记同一批选中行内部的价格冲突，以及旧草稿与新价格不一致的档位。
        var conflicts = new HashSet<Key>();
        for (var row : imported) {
            // 首行保留原始精度，比较时忽略无意义的末尾零。
            var key = Key.of(row);
            var first = requested.putIfAbsent(key, row.getPrice());
            if (first != null && !samePrice(row.getPrice(), first)) conflicts.add(key);
        }
        // 对照档位可能含多个历史报价，任意一条异价都不能被后续同价掩盖。
        var known = new HashSet<Key>();
        for (var row : existing) {
            // 未选择的档位不阻断本次提交。
            var key = Key.of(row);
            if (!requested.containsKey(key)) continue;
            known.add(key);
            if (!samePrice(row.getPrice(), requested.get(key))) conflicts.add(key);
        }
        // 仅新档位的首条明细产生草稿。
        var added = new HashSet<Key>();
        return imported.stream().map(Key::of).map(key -> {
            if (conflicts.contains(key)) return Decision.CONFLICT;
            if (known.contains(key)) return Decision.EXISTS;
            return added.add(key) ? Decision.ADD : Decision.MERGE;
        }).toList();
    }

    /** 相同条款同价合并，异价整批拒绝，避免部分落库。 */
    static List<MaterialPricingEntity> additions(List<MaterialPricingEntity> existing, List<MaterialPricingEntity> imported) {
        // 确认时基于锁内的现价重新核对，禁止依赖客户端预览结论。
        var results = decisions(existing, imported);
        // 使用原始对象保留采购审核生成草稿时的行关联和供方颜色。
        var added = new ArrayList<MaterialPricingEntity>();
        for (int i = 0; i < imported.size(); i++) {
            check(results.get(i) != Decision.CONFLICT, "同一档位存在不同报价，请拆分生效日期或核对原单");
            if (results.get(i) == Decision.ADD) added.add(imported.get(i));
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

    /** 读取选定原单并逐一复核行号和版本。预览不加锁，保存时必须再次锁定原单。 */
    private List<MaterialPricingVO> sources(MaterialPricingImportDTO input, boolean lock) {
        // 枚举限定了五种原单的操作授权、字段目录和单据范围。
        var kind = OrderKind.valueOf(input.getKind());
        requireSources(kind);
        RequestUtil.requireOpenRoute("GET /openapi/order/" + kind.name().toLowerCase(Locale.ROOT).replace('_', '-') + "/{id}");
        RequestUtil.requireOpenRoute("POST /openapi/material/pricing");
        if (!lock) RequestUtil.requireOpenRoute("POST /openapi/material/pricing/purchase-imports");
        // 每个原单号必须在符合权限和状态的结果中出现，不能默默丢弃被撤审的原单。
        var numbers = new HashSet<>(input.getOrderNos());
        check(numbers.size() == input.getOrderNos().size(), "请勿重复填写原单号");
        // 原有整单调用可省略 rows，按行预览与新页面提交都必须明确选择。
        var selected = input.getRows();
        if (selected != null) {
            check(selected.stream().map(MaterialPricingImportDTO.SourceRow::getLineId).distinct().count() == selected.size(),
                    "同一条原单明细只能选择一次");
        } else check(lock, "请先选择要核对的原单明细");
        // 相同查询条件和数据范围，只有正式提交才获取排他锁。
        var scope = resolver.resolve(kind.scope);
        var sources = lock ? rules.importSources(input, scope) : rules.previewSources(input, scope);
        check(sources.size() <= 100, "引价明细超过一百行，请分批办理");
        check(selected == null || selected.size() == sources.size(), "原单明细、版本或可用范围已变化，请重新选择");
        check(numbers.equals(sources.stream().map(MaterialPricingVO::getOrderNo).collect(Collectors.toSet())),
                "请核对原单号、审核状态、供应商及来源权限");
        return sources;
    }

    /** 逐行核对可用性、精度与同档价格。按客户端选择顺序返回结论，不创建任何业务记录。 */
    @Transactional(readOnly = true)
    public List<String> previewImports(MaterialPricingImportDTO input) {
        // 检查原单字段后，针对面料和辅料各查一次授权档案范围。
        var selected = sources(input, false);
        var ids = selected.stream().map(MaterialPricingVO::getMaterialId).filter(Objects::nonNull).collect(Collectors.toSet());
        var available = new HashSet<Long>();
        for (var archive : MaterialArchive.values()) {
            if (!ids.isEmpty() && pricing.readable(archive)) {
                available.addAll(rules.importMaterials(ids, archive.accessory(), resolver.resolve(archive.scope)));
            }
        }
        // 按查询次序核价，确保同档合并行与锁定写入时一致；回传前按请求行号重排。
        var candidates = new LinkedHashMap<Long, MaterialPricingEntity>();
        var result = new HashMap<Long, Decision>();
        for (var row : selected) {
            if (!available.contains(row.getMaterialId())) {
                result.put(row.getId(), Decision.UNAVAILABLE);
            } else if (row.getPrice() == null || row.getPrice().signum() < 0 || row.getUnitName() == null || row.getUnitName().isBlank()) {
                result.put(row.getId(), Decision.INVALID);
            } else {
                // 与正式引价共用生产订单色号提取和报价精度校验。
                var candidate = draft(input, row);
                if (validDraft(candidate)) candidates.put(row.getId(), candidate);
                else result.put(row.getId(), Decision.INVALID);
            }
        }
        if (!candidates.isEmpty()) {
            // 只读取符合物料范围及报价输入规则的档位。
            var materials = candidates.values().stream().map(MaterialPricingEntity::getMaterialId).collect(Collectors.toSet());
            var verdicts = decisions(rules.previewExisting(input, materials), List.copyOf(candidates.values())).iterator();
            candidates.keySet().forEach(id -> result.put(id, verdicts.next()));
        }
        RequestUtil.verifyCurrentSession();
        return input.getRows().stream().map(row -> result.get(row.getLineId()).getValue()).toList();
    }

    /** 批次读取原单、逐一核验来源、只写入未重复的草稿。 */
    @Transactional(rollbackFor = Exception.class)
    public int importPrices(MaterialPricingImportDTO input) {
        // 手工引价与采购自动引价复用同一套冲突检测，手工不建立反审关联。
        return saveDrafts(input, sources(input, true).stream().map(row -> draft(input, row)).toList());
    }

    /** 复用报价新增约束，避免导入超长规格、色号或超精度单价。 */
    private boolean validDraft(MaterialPricingEntity row) {
        return validator.validate(BeanUtil.copy(row, MaterialPricingAddDTO.class)).isEmpty();
    }

    /** 校验所有来源后按同档同价去重。由采购审核生成的草稿单独保存原单行关联。 */
    private int saveDrafts(MaterialPricingImportDTO input, List<MaterialPricingEntity> rows) {
        // 同供应商首次引价时，READ COMMITTED 下空集无法互斥。先锁唯一的供方主键，再取来源共享锁及同档现价。
        require(input.getSupplierId() != null && input.getSupplierId().equals(rules.lockImportSupplier(input.getSupplierId())));
        for (var row : rows) {
            pricing.validateSources(row);
            check(validDraft(row),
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
