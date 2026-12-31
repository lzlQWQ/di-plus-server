package com.diluxue.diplus.boot.module.business.cooperation.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsLine;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.basic.covenant.dao.BasicCovenantDao;
import com.diluxue.diplus.boot.module.business.basic.covenant.domain.entity.BasicCovenantEntity;
import com.diluxue.diplus.boot.module.business.basic.location.dao.BasicLocationDao;
import com.diluxue.diplus.boot.module.business.basic.location.domain.entity.BasicLocationEntity;
import com.diluxue.diplus.boot.module.business.basic.warehouse.service.WarehouseUsage;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationLine;
import com.diluxue.diplus.base.module.support.dict.dao.DictDataDao;
import com.diluxue.diplus.boot.module.business.material.conversion.service.MaterialConversionService;
import com.diluxue.diplus.boot.module.business.material.conversion.service.MaterialConversionService.Ratio;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.order.dao.OrderLineDao;
import com.diluxue.diplus.boot.module.business.order.dao.ProductionBomDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.ProductionBomEntity;
import java.math.BigDecimal;
import jakarta.annotation.Resource;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.partner.factory.dao.PartnerFactoryDao;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.entity.PartnerFactoryEntity;
import com.diluxue.diplus.boot.module.business.partner.supplier.dao.PartnerSupplierDao;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.entity.PartnerSupplierEntity;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import com.diluxue.diplus.boot.module.business.process.outsource.dao.ProcessOutsourceDao;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.entity.ProcessOutsourceEntity;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemColorDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemSizeDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemColorEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemSizeEntity;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

/**
 * 外购、外协、物料加工共用的档案选用、转单核验及历史标签。只读关联扩展范围不用于占用来源。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CooperationReferences {
    @org.springframework.beans.factory.annotation.Autowired
    private com.diluxue.diplus.boot.module.business.stock.service.StockSkuCatalog skus;
    /** 关键词候选上限，单据完整明细与历史 ID 回查不受此限制。 */
    private static final int OPTION_LIMIT = 100;
    /** 生产单只有已审核或已财审且无待调整时允许外协。 */
    private static final List<String> PRODUCTION_STATES = List.of("APPROVED", "FINANCED");
    /** 生产单处于调整申请中时禁止新增占用。 */
    private static final String ADJUSTING = "PENDING";
    /** 生产单明细独立于单头的字段目录。 */
    private static final String PRODUCTION_LINE = "productionOrderLine";
    /** 旧衣智外协加工合同类型。 */
    private static final String LEGACY_PROCESS = "4";
    /** 关联选项编码与名称分隔符，导入匹配沿用同一格式。 */
    private static final String SEP = " · ";
    private final FieldAccess fields;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final ProductItemDao styles;
    private final ProductItemColorDao colors;
    private final ProductItemSizeDao sizes;
    private final MaterialItemDao materials;
    private final PartnerArchiveService partners;
    private final PartnerFactoryDao factories;
    private final PartnerSupplierDao suppliers;
    private final ProcessOutsourceDao processes;
    private final BasicCovenantDao contracts;
    private final BasicWarehouseDao warehouses;
    private final UserDao users;
    @Resource
    private MaterialConversionService conversions;
    @Resource
    private DictDataDao unitLabels;
    @Resource
    private ProductionBomDao orderBoms;
    private final TradeOrderDao orders;
    private final OrderLineDao orderLines;
    private final BasicLocationDao locations;
    /** 来源按生产单和制单原范围取交集，不能借人员关联查看转单。 */
    @org.springframework.beans.factory.annotation.Autowired
    private MpsService mps;

    /** 入库过账时锁定加工单所引用的工序。无工序或档案已删除的入库不计入整件达量结案。 */
    boolean wholeOutsourceAtPost(Long processId) {
        // 仅供收发结案计算，档案字段不通过入库单对外返回。
        var process = processId == null ? null : processes.selectForUpdate(processId);
        return process != null && Integer.valueOf(ProcessEnums.FLAG_YES).equals(process.getIsWholeOutsource());
    }

    /** 历史制单文字筛选仅在有权访问的生产单、制单及款号范围内进行。 */
    List<Long> mpsIds(String keyword) {
        require(visible(CooperationKind.process, "mpsId"));
        return mps.historyIdsByNo(keyword);
    }

    /** 制单行只供服务端核量，禁止直接将实体拼入选项。 */
    List<MpsLine> execution(Long mpsId, Long productionId, boolean lock) {
        require(productionId != null && visible(CooperationKind.process, "mpsId")
                && visible(CooperationKind.process, "productionLineId"));
        return mps.execution(mpsId, productionId, lock);
    }

    /** 只用于过滤已鉴权的生产行和锁内防重，不向客户端返回其他制单的标识。 */
    Set<Long> splitProductionLines(Set<Long> lineIds) {
        return lineIds.isEmpty() ? Set.of() : mps.splitProductionLines(lineIds);
    }

    /** 仅按当前可见配码批量查询入库规格，实际保存时由库存档案复查启停和归属。 */
    Map<Long, String> receiptSkus(Collection<MpsLine> lines) {
        var ids = keys(lines, MpsLine::getChildSkuId);
        if (ids.isEmpty() || !visible(CooperationKind.processin, "skuId")) return Map.of();
        return lookup(CooperationKind.processin, "skuId", ids, null, true);
    }

    /** 历史冲销、撤审及成本来源变动与核算使用同一锁序，不要求原生产订单仍可新增业务。 */
    void lockMpsHistory(CooperationDocument work) {
        require(work.productionId != null && label(CooperationKind.process, "mpsId", work.mpsId) != null);
        var head = mps.get(work.mpsId, true);
        require(work.productionId.equals(head.productionId));
    }

    /** 来源不可用时统一拒绝 -> 不透露无权主键、人员姓名、单号及状态。 */
    private static void require(boolean allowed) {
        if (!allowed) {
            // 记录失败类型，仅用于定位权限与档案异常。
            log.error("外协管理 - 来源拒绝, 原因: {}", "关联权限、状态或范围不符");
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "来源不可用，请核对档案启用状态、授权范围及来源字段权限");
        }
    }

    /** 当前请求身份 -> 管理员直接通过 -> 普通用户及 API 取生效权限。 */
    private static boolean granted(String permission) {
        // 仅使用服务端认证身份，不能从单据传入。
        var user = RequestUtil.getRequestUser();
        if (user == null) return false;
        // 超管免菜单校验，来源记录状态仍须检查。
        if (Boolean.TRUE.equals(user.getAdministratorFlag())) return true;
        // 开放平台与普通登录均按实际授权判断。
        var grants = RequestUtil.getUserPermission();
        return grants != null && grants.getPermissionList() != null && grants.getPermissionList().contains(permission);
    }

    /** 同一标签包含的多个字段 -> 逐个核准 -> 缺一即拒绝。 */
    private boolean see(String resource, String... keys) {
        // 字段不可见时禁止通过拼接标签间接读取。
        return Arrays.stream(keys).allMatch(key -> fields.canView(resource, key));
    }

    /** 单据物料限制 -> 检查对应档案查询和编码名称 -> 拒绝跨面辅料借权。 */
    private boolean materialAllowed(CooperationKind k, MaterialArchive type) {
        // 加工产出和领用必须匹配所属工单的类别。
        return (k.materialType().isEmpty() || k.materialType().equals(type.accessory() ? "accessory" : "fabric"))
                && granted(type.permission + "query") && see(type.resource, "code", "name");
    }

    /** 按关联字段定位来源 -> 分别检查查询和对应展示值 -> 未登记字段不提供查询。 */
    private boolean sourceAllowed(CooperationKind k, String field) {
        // 生产行必须能读取整套唯一匹配属性，禁止通过单头读取受限明细。
        return switch (field) {
            case "factoryId" -> partners.canReference(PartnerArchiveEnum.FACTORY);
            case "supplierId" -> partners.canReference(PartnerArchiveEnum.SUPPLIER);
            case "processId" -> granted(ProcessEnums.PERM_OUTSOURCE_QUERY) && see(ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, "name");
            case "contractId" -> granted("basic:covenant:query") && see("basicCovenant", "name", "covenantType");
            case "employeeId" -> granted("system:user:query") && see("systemUser", "realName");
            case "binId" -> sourceAllowed(k, "warehouseId")
                    && granted("basic:location:query") && see("basicLocation", "code", "name");
            case "warehouseId" -> granted("basic:warehouse:query") && see("basicWarehouse", "code", "name");
            case "skuId" -> see(k.resource, "styleId", "color", "size") && sourceAllowed(k, "styleId")
                    && skus.allowed();
            case "styleId" -> granted("product:item:query") && see("productItem", "code", "name");
            case "materialId" -> Arrays.stream(MaterialArchive.values()).anyMatch(type -> materialAllowed(k, type));
            // 批量回显要与制单历史查询的配码、生产明细及款号授权一致，失权时只隐藏关联。
            case "mpsId" -> sourceAllowed(k, "productionId") && see(k.resource, "productionId")
                    && granted("mps:order:query") && see("mpsOrder", "number", "status", "productionId")
                    && mps.authorized("lines");
            case "sourceBomId" -> k == CooperationKind.material && visible(k, "productionId")
                    && granted("order:materialplan:query") && granted("product:item:query")
                    && see("materialPlan", "orderNo", "lines")
                    && see("materialPlanLine", "itemId", "plannedQty", "accessoryFlag", "unitName", "spec")
                    && see("productionOrder", "lines", "productionBom")
                    && see("productionOrderBom", "materialId", "accessoryFlag", "quantity", "lossRate", "specName", "unitName");
            case "productionId" -> granted("order:productionorder:query")
                    && see(OrderKind.PRODUCTION_ORDER.resource, "orderNo", "status", "adjustmentStatus");
            case "productionLineId" -> sourceAllowed(k, "productionId") && sourceAllowed(k, "styleId")
                    && see(OrderKind.PRODUCTION_ORDER.resource, "lines")
                    && see(PRODUCTION_LINE, "itemId", "quantity", "po", "color", "sizeName");
            case "color", "size" -> sourceAllowed(k, "styleId") && see("productItem", field + "s");
            default -> false;
        };
    }

    /** 单据操作 -> 本单可见列及父组 -> 来源字段，三者同时满足才允许展示。 */
    public boolean visible(CooperationKind k, String field) {
        // 生产行标签含生产单号与款号，款色尺码选项以款号为父级。
        return granted(k.permission + "query")
                && (k.headers.contains(field) || k.columns.contains(field) && see(k.resource, "lines")
                        && (!k.bom() || see(k.resource, "lineType")))
                && see(k.resource, field) && sourceAllowed(k, field)
                && switch (field) {
                    case "binId" -> see(k.resource, "warehouseId");
                    case "productionLineId" -> see(k.resource, "productionId", "styleId");
                    case "color", "size" -> see(k.resource, "styleId");
                    default -> true;
                };
    }

    /** 选项授权 -> 分支读取已审生产行、款色码或通用档案 -> 关联键以字符串返回。 */
    public List<Map<String, Object>> options(CooperationKind k, String field, String keyword, Long parent) {
        // 不能通过切换路由、字段或父记录探测无权来源。
        require(visible(k, field));
        if ("skuId".equals(field)) {
            require(k.columns.contains(field));
            return skus.options(parent, keyword);
        }
        // 生产单和行的整单带入独立于普通档案查询。
        if (Set.of("productionId", "productionLineId", "mpsId").contains(field)) require(granted(k.permission + "transfer"));
        log.info("外协管理 - 读取关联选项, field: {}", field);
        // 生产行支持整单带入，不受普通搜索条数上限截断。
        if ("mpsId".equals(field)) {
            if (parent == null) return List.of();
            require(visible(k, "productionLineId"));
            return mps.executions(parent, keyword, null).stream().map(row -> option(row.id(), row.number())).toList();
        }
        if ("productionLineId".equals(field)) return productionOptions(k, parent, keyword, List.of());
        // 款色款码实际值为名称，兼容历史手填。
        if ("color".equals(field) || "size".equals(field)) return variants(k, field, parent, keyword);
        if ("binId".equals(field)) {
            // 当前仓须启用且同时具备操作范围和查询范围，未选仓库不提供跨仓候选。
            if (parent == null || !canSeeWarehouse(parent)
                    || !lookup(k,"warehouseId",Set.of(parent),null,true).containsKey(parent)) return List.of();
            return bins(null, parent, keyword).entrySet().stream()
                    .map(e -> option(e.getKey().toString(), e.getValue())).toList();
        }
        // 基础档案只返回标识与可见的标签。
        return lookup(k, field, null, keyword, true).entrySet().stream()
                .map(e -> option(e.getKey().toString(), e.getValue())).toList();
    }

    /** 查询可见仓范围 -> 候选限当前启用仓直属库位，历史回显仅查给定库位 -> 按编码输出。 */
    private Map<Long, String> bins(Set<Long> ids, Long warehouseId, String keyword) {
        // 只允许指定仓候选或按已保存的行批查。
        if (warehouseId == null && (ids == null || ids.isEmpty())) return Map.of();
        // 所有展示场景均取仓库查询范围，选项另已校验操作范围。
        var scope = warehouseQuery();
        if (scope.kind() != ResolvedDataScope.Kind.ALL && (scope.kind() != ResolvedDataScope.Kind.WAREHOUSES
                || scope.warehouseIds().isEmpty())) return Map.of();
        // 支持导入时按业务编码精确匹配。
        var term = StringUtils.trimToNull(keyword);
        var query = Wrappers.lambdaQuery(BasicLocationEntity.class)
                .select(BasicLocationEntity::getId, BasicLocationEntity::getCode, BasicLocationEntity::getName)
                .in(ids != null, BasicLocationEntity::getId, ids)
                .in(scope.kind() == ResolvedDataScope.Kind.WAREHOUSES, BasicLocationEntity::getWarehouseId, scope.warehouseIds())
                .eq(warehouseId != null, BasicLocationEntity::getWarehouseId, warehouseId)
                .eq(warehouseId != null, BasicLocationEntity::getEnabled, true)
                .and(term != null, q -> q.like(BasicLocationEntity::getCode, StringUtils.substringBefore(term, SEP))
                        .or().like(BasicLocationEntity::getName, term))
                .orderByAsc(BasicLocationEntity::getCode, BasicLocationEntity::getId);
        // 逐仓选择，候选上限与其他关联档案一致。
        Map<Long, String> result = new LinkedHashMap<>();
        fetch(locations, query, ids != null).forEach(bin -> result.put(bin.getId(), bin.getCode() + SEP + bin.getName()));
        return result;
    }

    /** 建立独立的选项 -> 生产行由后续分支按权限追加字段。 */
    private static Map<String, Object> option(String value, String label) {
        // 避免修改数据库实体或历史标签缓存。
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("value", value);
        item.put("label", label);
        return item;
    }

    /** 款号存在且属于原范围 -> 按档案顺序读取启用值 -> 去重后保留名称。 */
    private List<Map<String, Object>> variants(CooperationKind k, String field, Long parent, String keyword) {
        if (parent == null) return List.of();
        // 校验款号归属后才可访问无独立范围的款色与款码。
        require(lookup(k, "styleId", Set.of(parent), null, true).containsKey(parent));
        // 同名款色或尺码在当前单据都是同一文本选项。
        Set<String> names = new LinkedHashSet<>();
        if ("color".equals(field)) {
            // 使用当前款号的款色，不取全局颜色库。
            colors.selectList(Wrappers.lambdaQuery(ProductItemColorEntity.class).select(ProductItemColorEntity::getName)
                    .eq(ProductItemColorEntity::getItemId, parent).eq(ProductItemColorEntity::getDisabledFlag, false)
                    .orderByAsc(ProductItemColorEntity::getSortOrder, ProductItemColorEntity::getId))
                    .forEach(v -> names.add(v.getName()));
        } else {
            // 尺码以本款定义为准，不要求尺码组仍和历史款码一致。
            sizes.selectList(Wrappers.lambdaQuery(ProductItemSizeEntity.class).select(ProductItemSizeEntity::getName)
                    .eq(ProductItemSizeEntity::getItemId, parent).eq(ProductItemSizeEntity::getDisabledFlag, false)
                    .orderByAsc(ProductItemSizeEntity::getSortOrder, ProductItemSizeEntity::getId))
                    .forEach(v -> names.add(v.getName()));
        }
        // 保留档案中确实可读的名称，不能用原始 ID 补位。
        return names.stream().filter(StringUtils::isNotBlank).filter(name -> matches(name, keyword))
                .map(name -> option(name, name)).toList();
    }

    /** 外协选择额外支持完整标签匹配 -> 空关键词保留原顺序。 */
    private static boolean matches(String label, String keyword) {
        // 用于已在单据或授权集合内的选项。
        return StringUtils.isBlank(keyword) || StringUtils.containsIgnoreCase(label, keyword.strip());
    }

    /** 关键词查询限制数量 -> 已确定的主键集合完整批量回查，避免来自最后一页的旧值消失。 */
    private static <T> List<T> fetch(BaseMapper<T> dao, LambdaQueryWrapper<T> query, boolean exact) {
        // 受控范围已进入查询，不追加任何 SQL 条件。
        return exact ? dao.selectList(query) : dao.selectPage(new Page<>(1, OPTION_LIMIT, false), query).getRecords();
    }

    /** 可信字段白名单 -> 分别按主体查询授权档案 -> 历史保留停用标签，新关联限定启用。 */
    private Map<Long, String> lookup(CooperationKind k, String field, Set<Long> ids, String keyword, boolean active) {
        return lookup(k, field, ids, keyword, active, Map.of(), false);
    }

    /** 内建款只能从已授权制单、原入库单或历史精确键回显。普通款号选项永不返回内建款。 */
    private Map<Long, String> lookup(CooperationKind k, String field, Set<Long> ids, String keyword, boolean active,
                                     Map<Long, Long> owners, boolean fromReceipt) {
        // 空集合禁止退化为无条件扫描，历史来源撤权时整列无标签。
        if (ids != null && ids.isEmpty() || !sourceAllowed(k, field)) return Map.of();
        if ("skuId".equals(field)) return ids == null ? Map.of() : skus.labels(ids).values().stream()
                .collect(java.util.stream.Collectors.toMap(e -> e.id(), e -> e.label()));
        // ID 模式按需要的所有主键查询，关键词模式用于下拉框。
        boolean exact = ids != null;
        // 用完整标签反查时先按编码筛选，精确匹配交给导入契约。
        String term = StringUtils.trimToNull(keyword);
        String code = StringUtils.substringBefore(term, SEP);
        // 主键只作为关联索引，不得出现在标签中。
        Map<Long, String> out = new LinkedHashMap<>();
        switch (field) {
            case "factoryId", "supplierId" -> {
                // 必须同时命中真实身份、有效扩展和非对侧身份。
                return partnerLabels(field, ids, term, active);
            }
            case "styleId" -> {
                // 内建款限定已核验的制单行。退货、结算与历史回显仅可查精确来源，不允许独立搜索。
                boolean inherited = fromReceipt || !active && Set.of(CooperationKind.process, CooperationKind.processin,
                        CooperationKind.processreturn, CooperationKind.settle).contains(k);
                boolean nested = exact && (!owners.isEmpty() || inherited)
                        && see("productItem", "setFlag", "parts", "mappings", "skus") && visible(CooperationKind.process, "mpsId");
                var q = Wrappers.lambdaQuery(ProductItemEntity.class)
                        .select(ProductItemEntity::getId, ProductItemEntity::getCode, ProductItemEntity::getName,
                                ProductItemEntity::getOwnerSetId)
                        .in(exact, ProductItemEntity::getId, ids).isNull(!nested, ProductItemEntity::getOwnerSetId)
                        .eq(active, ProductItemEntity::getDisabledFlag, false)
                        .and(term != null, w -> w.like(ProductItemEntity::getCode, code).or().like(ProductItemEntity::getName, term))
                        .orderByDesc(ProductItemEntity::getId);
                // 来源范围使用原授权，不能用本人参与查看权限占用关联。
                var found = fetch(styles, scopes.query(q, DataScopeTypeEnum.PRODUCT_ITEM, ProductItemEntity::getDepartmentId), exact);
                // 复核套装范围。即使已持有子款主键，也不允许借用另一套装下的内建款。
                var sets = nested ? keys(found, ProductItemEntity::getOwnerSetId) : Set.<Long>of();
                var allowed = sets.isEmpty() ? Set.<Long>of() : lookup(CooperationKind.process, field, sets, null, true).keySet();
                for (var style : found) {
                    var owner = style.getOwnerSetId();
                    if (owner != null && (!nested || !allowed.contains(owner)
                            || !inherited && !owner.equals(owners.get(style.getId())))) continue;
                    out.put(style.getId(), style.getCode() + SEP + style.getName());
                }
            }
            case "materialId" -> {
                // 两种档案分别应用范围及字段授权，再合并结果。
                for (var type : MaterialArchive.values()) {
                    if (!materialAllowed(k, type)) continue;
                    // 面辅料同表，不信任请求提供的类别。
                    var q = Wrappers.lambdaQuery(MaterialItemEntity.class)
                            .select(MaterialItemEntity::getId, MaterialItemEntity::getCode, MaterialItemEntity::getName)
                            .in(exact, MaterialItemEntity::getId, ids).eq(MaterialItemEntity::getAccessoryFlag, type.accessory())
                            .eq(active, MaterialItemEntity::getDisabledFlag, false)
                            .and(term != null, w -> w.like(MaterialItemEntity::getCode, code).or().like(MaterialItemEntity::getName, term))
                            .orderByDesc(MaterialItemEntity::getId);
                    // 分类在档案建立时固定，供领料和入库分流复用。
                    fetch(materials, scopes.query(q, type.scope, MaterialItemEntity::getDepartmentId), exact)
                            .forEach(v -> {
                                out.put(v.getId(), v.getCode() + SEP + v.getName());
                                remember("type", v.getId(), type.accessory());
                            });
                }
            }
            case "employeeId" -> {
                // 禁用人员保留历史回显；应用专用账号不作为业务员工。
                var q = Wrappers.lambdaQuery(UserEntity.class).select(UserEntity::getId, UserEntity::getRealName)
                        .eq(UserEntity::getDeleted, 0).eq(active, UserEntity::getDisabledFlag, false)
                        .notLikeRight(UserEntity::getUserUid, "open:").in(exact, UserEntity::getId, ids)
                        .isNotNull(UserEntity::getRealName).ne(UserEntity::getRealName, "")
                        .like(term != null, UserEntity::getRealName, term).orderByDesc(UserEntity::getId);
                // 员工本人范围匹配用户主键，不能用员工创建人代替。
                fetch(users, scopes.query(q, DataScopeTypeEnum.USER, UserEntity::getDepartmentId, UserEntity::getId), exact)
                        .forEach(v -> out.put(v.getId(), v.getRealName()));
            }
            case "contractId" -> {
                // 旧版只给外协加工单分配过数字编号，其余使用单据中文名。
                var types = k == CooperationKind.process ? List.of(k.title, LEGACY_PROCESS) : List.of(k.title);
                // 不输出条款正文和付款方式等独立字段。
                var q = Wrappers.lambdaQuery(BasicCovenantEntity.class).select(BasicCovenantEntity::getId, BasicCovenantEntity::getName)
                        .in(exact, BasicCovenantEntity::getId, ids).in(BasicCovenantEntity::getCovenantType, types)
                        .eq(active, BasicCovenantEntity::getDisabledFlag, false)
                        .like(term != null, BasicCovenantEntity::getName, term).orderByDesc(BasicCovenantEntity::getId);
                fetch(contracts, q, exact).forEach(v -> out.put(v.getId(), v.getName()));
            }
            case "processId" -> {
                // 仅外发工序可选，不读取一般工序和工价。
                var q = Wrappers.lambdaQuery(ProcessOutsourceEntity.class).select(ProcessOutsourceEntity::getId, ProcessOutsourceEntity::getName)
                        .in(exact, ProcessOutsourceEntity::getId, ids)
                        .eq(active, ProcessOutsourceEntity::getStatus, ProcessEnums.EnableStatus.ENABLED.getValue())
                        .like(term != null, ProcessOutsourceEntity::getName, term).orderByDesc(ProcessOutsourceEntity::getId);
                fetch(processes, q, exact).forEach(v -> out.put(v.getId(), v.getName()));
            }
            case "binId" -> {
                return bins(ids, null, null);
            }
            case "warehouseId" -> {
                // 操作范围属于查询范围的子集，历史仅需查看。
                var scope = active ? resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE) : warehouseQuery();
                // 无仓库范围时直接返回，空集合不能变成全仓。
                if (scope.kind() != ResolvedDataScope.Kind.ALL && (scope.kind() != ResolvedDataScope.Kind.WAREHOUSES
                        || scope.warehouseIds().isEmpty())) return Map.of();
                // 根仅作树形目录，不可选作业务仓。
                var q = Wrappers.lambdaQuery(BasicWarehouseEntity.class)
                        .select(BasicWarehouseEntity::getId, BasicWarehouseEntity::getCode, BasicWarehouseEntity::getName)
                        .isNotNull(BasicWarehouseEntity::getParentId).in(exact, BasicWarehouseEntity::getId, ids)
                        .in(scope.kind() == ResolvedDataScope.Kind.WAREHOUSES, BasicWarehouseEntity::getId, scope.warehouseIds())
                        .eq(active, BasicWarehouseEntity::getEnabled, true)
                        .and(term != null, w -> w.like(BasicWarehouseEntity::getCode, code).or().like(BasicWarehouseEntity::getName, term))
                        .orderByAsc(BasicWarehouseEntity::getCode, BasicWarehouseEntity::getId);
                // 仅对新选仓做用途限制；退货、退料和核销必须回到原仓。
                if (active && (k.pick() || k.columns.contains("binId"))) {
                    q.in(BasicWarehouseEntity::getType, WarehouseUsage.types(k.name(), null));
                }
                fetch(warehouses, q, exact).forEach(v -> out.put(v.getId(), v.getCode() + SEP + v.getName()));
            }
            case "mpsId" -> {
                if (ids == null) return Map.of();
                var sources = mps.historySources(ids);
                var parents = sources.values().stream().map(MpsService.Source::productionId).collect(Collectors.toSet());
                var labels = lookup(k, "productionId", parents, null, false);
                sources.forEach((id, src) -> {
                    if (labels.containsKey(src.productionId())) out.put(id, src.number());
                });
            }
            case "sourceBomId" -> {
                // 只对已授权单据的已有来源回显行序，不能用按名搜索替代计划选择器。
                if (!exact) return Map.of();
                // 仅取定位用的行键、单头和稳定业务行号，标签不暴露内部主键。
                var rows = orderBoms.selectList(Wrappers.lambdaQuery(ProductionBomEntity.class)
                        .select(ProductionBomEntity::getId, ProductionBomEntity::getOrderId, ProductionBomEntity::getPositionNo)
                        .in(ProductionBomEntity::getId, ids));
                // 按生产订单原范围过滤，撤权后不再返回对应单号和行序。
                var labels = lookup(k, "productionId", keys(rows, ProductionBomEntity::getOrderId), null, false);
                rows.stream().filter(row -> labels.containsKey(row.getOrderId())).forEach(row ->
                        out.put(row.getId(), labels.get(row.getOrderId()) + SEP + "用料行 " + row.getPositionNo()));
            }
            case "productionId" -> {
                // 类型与部门范围必须在分页前限定。
                var q = Wrappers.lambdaQuery(TradeOrderEntity.class).select(TradeOrderEntity::getId, TradeOrderEntity::getOrderNo)
                        .eq(TradeOrderEntity::getKind, OrderKind.PRODUCTION_ORDER.name()).in(exact, TradeOrderEntity::getId, ids)
                        .in(active, TradeOrderEntity::getStatus, PRODUCTION_STATES)
                        .and(active, w -> w.isNull(TradeOrderEntity::getAdjustmentStatus).or()
                                .ne(TradeOrderEntity::getAdjustmentStatus, ADJUSTING))
                        .like(term != null, TradeOrderEntity::getOrderNo, term).orderByDesc(TradeOrderEntity::getId);
                fetch(orders, scopes.query(q, OrderKind.PRODUCTION_ORDER.scope, TradeOrderEntity::getDepartmentId), exact)
                        .forEach(v -> out.put(v.getId(), v.getOrderNo()));
            }
            case "productionLineId" -> {
                // 只按有权单头、款号返回历史行标签，不以原有明细 ID 代替。
                var rows = productionRows(ids, null);
                var heads = lookup(k, "productionId", keys(rows, OrderLineEntity::getOrderId), null, active);
                var names = lookup(k, "styleId", keys(rows, OrderLineEntity::getItemId), null, active);
                for (var row : rows) {
                    if (heads.containsKey(row.getOrderId()) && names.containsKey(row.getItemId())) {
                        out.put(row.getId(), lineLabel(row, heads.get(row.getOrderId()), names.get(row.getItemId())));
                    }
                }
            }
            default -> require(false);
        }
        return out;
    }

    /**
     * 仅向有外协加工单以及加工厂字段权限的生产通知提供可用厂名。
     * 查询只接受已通过生产单范围授权的实际工厂主键，沿用加工单原选项的身份、启用及编码权限校验。
     */
    public Map<Long, String> noticeFactories(Set<Long> ids) {
        if (ids.isEmpty() || !visible(CooperationKind.process, "factoryId")) return Map.of();
        return partnerLabels("factoryId", ids, null, true);
    }

    /** 可信身份 -> 主表初筛 -> 一次查两侧扩展，剔除双重身份和缺失扩展。 */
    private Map<Long, String> partnerLabels(String field, Set<Long> ids, String term, boolean active) {
        // 供应商名称授权不等同于编码授权，不能用编码搜索探测。
        boolean factory = "factoryId".equals(field);
        var type = factory ? PartnerArchiveEnum.FACTORY : PartnerArchiveEnum.SUPPLIER;
        boolean code = factory || see(type.getFieldResourceCode(), "code");
        // 未授权编码不出现在 SELECT 或 LIKE 条件中。
        var q = Wrappers.lambdaQuery(PartnerArchiveEntity.class);
        if (code) {
            q.select(PartnerArchiveEntity::getId, PartnerArchiveEntity::getName, PartnerArchiveEntity::getCode);
        } else {
            q.select(PartnerArchiveEntity::getId, PartnerArchiveEntity::getName);
        }
        // 按持久化身份与启用状态过滤，名称始终可查，编码只在有权时参与条件。
        q.eq(PartnerArchiveEntity::getArchiveType, type.getValue()).in(ids != null, PartnerArchiveEntity::getId, ids)
                .eq(active, PartnerArchiveEntity::getStatus, PartnerArchiveEnum.STATUS_ENABLED)
                .and(term != null, w -> w.like(PartnerArchiveEntity::getName, term)
                        .or(code).like(code, PartnerArchiveEntity::getCode, StringUtils.substringBefore(term, SEP)))
                .orderByDesc(PartnerArchiveEntity::getId);
        // 有效身份必须拥有同侧扩展且没有另一侧未删除扩展。
        var candidates = fetch(partners.getBaseMapper(), q, ids != null);
        if (candidates.isEmpty()) return Map.of();
        var keys = keys(candidates, PartnerArchiveEntity::getId);
        var factoryIds = keys(factories.selectList(Wrappers.lambdaQuery(PartnerFactoryEntity.class)
                .select(PartnerFactoryEntity::getId).in(PartnerFactoryEntity::getId, keys)), PartnerFactoryEntity::getId);
        var supplierIds = keys(suppliers.selectList(Wrappers.lambdaQuery(PartnerSupplierEntity.class)
                .select(PartnerSupplierEntity::getId).in(PartnerSupplierEntity::getId, keys)), PartnerSupplierEntity::getId);
        // 身份异常时不返回任何可用于探测主键的选项。
        Map<Long, String> labels = new LinkedHashMap<>();
        for (var row : candidates) {
            if (factoryIds.contains(row.getId()) == factory && supplierIds.contains(row.getId()) != factory) {
                labels.put(row.getId(), code ? row.getCode() + SEP + row.getName() : row.getName());
            }
        }
        return labels;
    }

    /** 从合法行集合取关联主键 -> 去空并按主键排序，供批量回查或锁定。 */
    private static <T> Set<Long> keys(Collection<T> rows, Function<T, Long> id) {
        // 相同款号或物料只查一次。
        return rows.stream().map(id).filter(Objects::nonNull).collect(Collectors.toCollection(TreeSet::new));
    }

    /** 按生产单或指定明细主键查询 -> 校验时两者同时生效，防止跨单借行。 */
    private List<OrderLineEntity> productionRows(Set<Long> ids, Long parent) {
        // 不允许未指定生产单和行时扫描整表。
        if (ids == null ? parent == null : ids.isEmpty()) return List.of();
        // 行 ID 查找用于回溯单头；调用方必须通过单头范围后方可展示。
        return orderLines.selectList(Wrappers.lambdaQuery(OrderLineEntity.class)
                .select(OrderLineEntity::getId, OrderLineEntity::getOrderId, OrderLineEntity::getPositionNo,
                        OrderLineEntity::getItemId, OrderLineEntity::getPo, OrderLineEntity::getColor,
                        OrderLineEntity::getSizeName, OrderLineEntity::getQuantity, OrderLineEntity::getProcessingPrice)
                .eq(parent != null, OrderLineEntity::getOrderId, parent).in(ids != null, OrderLineEntity::getId, ids)
                .orderByAsc(OrderLineEntity::getPositionNo, OrderLineEntity::getId));
    }

    /** 取当前授权的单号、行序与款号资料 -> 生成可区分同款不同生产行的标签。 */
    private static String lineLabel(OrderLineEntity row, String order, String style) {
        // 不将 PO、价格、颜色等额外字段隐式拼入标题。
        return order + SEP + "第" + row.getPositionNo() + "行" + SEP + style;
    }

    /** 单头实名授权 -> 全部生产行批量复查款号 -> 逐列裁剪生产行带入值。 */
    List<Map<String, Object>> productionOptions(CooperationKind k, Long parent, String keyword, List<MpsLine> selected) {
        if (parent == null) return List.of();
        require(visible(k, "productionLineId") && granted(k.permission + "transfer"));
        // 查询生产单时复核已审核、无待调整和建档范围。
        String number = lookup(k, "productionId", Set.of(parent), null, true).get(parent);
        require(number != null);
        // 先查明细，再按当前授权款号批量取标签。
        var rows = productionRows(null, parent);
        // 同一制单每个生产行只对应一条配码。成套直转需排除其他部门已下达的子件。
        var bySource = selected.stream().collect(Collectors.toMap(MpsLine::getProductionLineId, Function.identity()));
        var split = splitProductionLines(keys(rows, OrderLineEntity::getId));
        var styles = new HashSet<>(keys(rows, OrderLineEntity::getItemId));
        styles.addAll(keys(selected, MpsLine::getItemId));
        var labels = lookup(k, "styleId", styles, null, true, childOwners(selected, MpsLine::getItemId), false);
        // 不复用订单售价，单价仅允许取生产加工单价。
        boolean price = see(k.resource, "price") && see(PRODUCTION_LINE, "processingPrice");
        // 与本单回显共用款色、款码来源权限，不能通过生产行选项读取未授权字段。
        boolean color = visible(k, "color");
        boolean size = visible(k, "size");
        // 单据字段在同一次查询中对所有行有效，避免逐行重新查授权目录。
        boolean po = see(k.resource, "po");
        boolean quantity = see(k.resource, "quantity");
        boolean lineType = see(k.resource, "lineType");
        List<Map<String, Object>> result = new ArrayList<>();
        for (var row : rows) {
            // 停用款号或无权款号一律跳过。
            String style = labels.get(row.getItemId());
            if (style == null) continue;
            var line = bySource.get(row.getId());
            boolean child = line != null && line.setItemId != null;
            if (!selected.isEmpty() && line == null || split.contains(row.getId()) != child) continue;
            if (child && !row.getItemId().equals(line.setItemId)) continue;
            // 保留生产单和套装的来源标签，实际加工款号、色码和件数来自已授权的子件配码。
            Long itemId = child ? line.itemId : row.getItemId();
            String name = labels.get(itemId);
            String label = lineLabel(row, number, style);
            if (name == null || !matches(label, keyword) && !matches(name, keyword)) continue;
            var hue = child ? line.color : row.getColor();
            var code = child ? line.sizeName : row.getSizeName();
            var count = child ? line.quantity : row.getQuantity();
            var item = option(row.getId().toString(), label);
            item.put("styleId", itemId.toString());
            item.put("styleName", name);
            if (lineType) item.put("lineType", "OUTPUT");
            if (po && row.getPo() != null) item.put("po", row.getPo());
            if (color && hue != null) item.put("color", hue);
            if (size && code != null) item.put("size", code);
            if (quantity && count != null) item.put("quantity", count.toPlainString());
            // 整套工价不能作为单个子件的工价。
            if (!child && price && row.getProcessingPrice() != null) item.put("price", row.getProcessingPrice().toPlainString());
            result.add(item);
        }
        return result;
    }

    /** 当前用户和应用隔离 -> 同请求下，历史标签与物料类别各使用独立键。 */
    private static String cacheKey(String field, Long id) {
        // 禁止不同用户或不同应用共享请求级名称。
        return CooperationReferences.class.getName() + ":" + RequestUtil.getRequestUserId() + ":"
                + RequestUtil.getOpenAccount() + ":" + field + ":" + id;
    }

    /** 绑定当前 HTTP 请求 -> 无请求的内部调用不使用缓存。 */
    private static void remember(String field, Long id, Object value) {
        // 请求结束后随容器销毁，不跨请求保存员工或档案信息。
        var request = RequestContextHolder.getRequestAttributes();
        if (request != null) request.setAttribute(cacheKey(field, id), value, RequestAttributes.SCOPE_REQUEST);
    }

    /** 仅历史回显及类别分流使用请求内结果 -> 保存和状态变更始终重新查询。 */
    private static Object cached(String field, Long id) {
        // 进程内批处理不假定存在 Web 请求。
        var request = RequestContextHolder.getRequestAttributes();
        return request == null ? null : request.getAttribute(cacheKey(field, id), RequestAttributes.SCOPE_REQUEST);
    }

    /** 归集当前页主从表的关联键 -> 对可见字段按组批量回查 -> 缓存未命中防止逐行反查。 */
    public void preload(CooperationKind k, List<CooperationDocument> heads, List<CooperationLine> lines) {
        // 明确允许绑定的字段，跨单来源和库存批次交给专属流程。
        if (RequestContextHolder.getRequestAttributes() == null) return;
        preload(k, "supplierId", keys(heads, CooperationDocument::getSupplierId));
        preload(k, "factoryId", keys(heads, CooperationDocument::getFactoryId));
        preload(k, "employeeId", keys(heads, CooperationDocument::getEmployeeId));
        preload(k, "contractId", keys(heads, CooperationDocument::getContractId));
        preload(k, "processId", keys(heads, CooperationDocument::getProcessId));
        preload(k, "productionId", keys(heads, CooperationDocument::getProductionId));
        preload(k, "mpsId", keys(heads, CooperationDocument::getMpsId));
        preload(k, "warehouseId", keys(heads, CooperationDocument::getWarehouseId));
        // 仅当前页返回的子行涉及款号、物料与生产行。
        preload(k, "styleId", keys(lines, CooperationLine::getStyleId));
        preload(k, "skuId", keys(lines, CooperationLine::getSkuId));
        preload(k, "materialId", keys(lines, CooperationLine::getMaterialId));
        preload(k, "binId", keys(lines, CooperationLine::getBinId));
        preload(k, "sourceBomId", keys(lines, CooperationLine::getSourceBomId));
        preload(k, "productionLineId", keys(lines, CooperationLine::getProductionLineId));
    }

    /** 排除未授权字段 -> 按业务类型分组保存标签，未命中也标记为不可见。 */
    private void preload(CooperationKind k, String field, Set<Long> ids) {
        if (ids.isEmpty() || !visible(k, field)) return;
        // 历史允许停用资料，不能绕过来源权限和范围。
        var labels = lookup(k, field, ids, null, false);
        ids.forEach(id -> remember(k.resource + "." + field, id, Optional.ofNullable(labels.get(id))));
    }

    /** 复核当前操作与字段权 -> 读取预加载或单条结果 -> 失权不返回 ID 对应的任何文本。 */
    public String label(CooperationKind k, String field, Long id) {
        // 无查看权时不访问缓存。
        if (id == null || !field.endsWith("Id") || !visible(k, field)) return null;
        String key = k.resource + "." + field;
        // 已判定不可见的来源用空 Optional 表示。
        if (cached(key, id) instanceof Optional<?> hit) return (String) hit.orElse(null);
        // 单条详情或独立来源核验没有预载结果时回查。
        String value = lookup(k, field, Set.of(id), null, false).get(id);
        remember(key, id, Optional.ofNullable(value));
        return value;
    }

    /** 核定物料范围并锁定档案 -> 同单位直接返回 -> 否则仅按已授权工艺到采购的启用换算关系取值。 */
    Ratio outputRatio(MaterialArchive archive, Long id, String unit) {
        // 生产计划快照只保存单位名，不能在档案改名后按关键字近似匹配。
        require(materialAllowed(CooperationKind.material, archive) && unit != null && !unit.isBlank());
        require(materials.lockVersion(id, resolver.resolve(archive.scope)) != null);
        // 重新按真实品类和数据范围读取锁定后的有效档案。
        var query = Wrappers.lambdaQuery(MaterialItemEntity.class)
                .select(MaterialItemEntity::getId, MaterialItemEntity::getPurchaseUnitId, MaterialItemEntity::getProcessUnitId,
                        MaterialItemEntity::getGramWeight, MaterialItemEntity::getFabricWidth)
                .eq(MaterialItemEntity::getId, id).eq(MaterialItemEntity::getDisabledFlag, false)
                .eq(MaterialItemEntity::getAccessoryFlag, archive.accessory());
        var item = materials.selectOne(scopes.query(query, archive.scope, MaterialItemEntity::getDepartmentId));
        require(item != null && item.getPurchaseUnitId() != null);
        // 同单位不读取换算参数。异单位须能明确匹配原单工艺单位。
        var purchase = item.getPurchaseUnitId();
        if (unit.equals(unitLabels.lockActiveLabel("product_unit", purchase))) return new Ratio(BigDecimal.ONE, BigDecimal.ONE);
        var processUnit = item.getProcessUnitId();
        require(processUnit != null && unit.equals(unitLabels.lockActiveLabel("product_unit", processUnit))
                && granted("material:conversion:query"));
        // 复用已锁定换算公式和方向，克重、幅宽未授权时不向公式提供真实参数。
        return conversions.ratio(purchase, processUnit,
                see(archive.resource, "gramWeight") ? item.getGramWeight() : null,
                see(archive.resource, "fabricWidth") ? item.getFabricWidth() : null);
    }

    /** 使用已授权真实物料类别 -> 首次访问查询原档案范围 -> 缺失或越权均禁止分流。 */
    public boolean accessory(Long materialId) {
        // 分类仅内部选择领料账本使用，不返回其他类别的名称。
        require(materialId != null);
        if (cached("type", materialId) instanceof Boolean flag) return flag;
        // 单条来源没有预载时按两种类别的各自范围核对。
        for (var type : MaterialArchive.values()) {
            if (!materialAllowed(CooperationKind.material, type)) continue;
            var q = Wrappers.lambdaQuery(MaterialItemEntity.class).select(MaterialItemEntity::getId)
                    .eq(MaterialItemEntity::getId, materialId).eq(MaterialItemEntity::getAccessoryFlag, type.accessory());
            if (materials.selectOne(scopes.query(q, type.scope, MaterialItemEntity::getDepartmentId)) != null) {
                remember("type", materialId, type.accessory());
                return type.accessory();
            }
        }
        // 不存在或无权不能按面料兜底。
        log.error("外协管理 - 物料分类不可用, 原因: {}", "物料来源不在授权范围");
        throw new BusinessException(UserErrorCode.NO_PERMISSION, "物料来源不可用");
    }

    /** 批量判仓时仅解析一次查询范围 -> 按请求和身份隔离，写入另行解析操作范围。 */
    private ResolvedDataScope warehouseQuery() {
        // 跨多张入库单复用只读范围，避免每行重查员工状态及部门。
        if (cached("warehouseQuery", null) instanceof ResolvedDataScope scope) return scope;
        var current = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY);
        remember("warehouseQuery", null, current);
        return current;
    }

    /** 仓库查询权与资料权 -> 按查询范围判断，不以父仓推断下级权限。 */
    public boolean canSeeWarehouse(Long id) {
        // 仓库查询范围已包含获授的操作仓，只有指定仓或全部仓可命中。
        if (id == null || !granted("basic:warehouse:query") || !see("basicWarehouse", "code", "name")) return false;
        var scope = warehouseQuery();
        return scope.kind() == ResolvedDataScope.Kind.ALL
                || scope.kind() == ResolvedDataScope.Kind.WAREHOUSES && scope.warehouseIds().contains(id);
    }

    /** 单据存盘或流转 -> 锁定关联档案并核验来源 -> 复核生产行归属、款号及 PO 配码。 */
    void verify(CooperationKind k, CooperationDocument doc, List<CooperationLine> lines, Map<Long, MpsLine> selected) {
        // 调用方完成单据本身的写权限和来源锁定，不能信任来源回显值或历史标签缓存。
        log.info("外协管理 - 复核关联, kind: {}", k);
        if (doc.supplierId != null) {
            // 验供应商状态和单一身份，锁扩展避免同时切换身份。
            require(k.headers.contains("supplierId"));
            partners.referenceName(PartnerArchiveEnum.SUPPLIER, doc.supplierId);
        }
        if (doc.factoryId != null) {
            // 加工厂与供应商不能混用。
            require(k.headers.contains("factoryId"));
            partners.referenceName(PartnerArchiveEnum.FACTORY, doc.factoryId);
        }
        if (doc.processId != null) {
            // 转单和直接录入均要求有效外发工序。
            require(k.headers.contains("processId") && sourceAllowed(k, "processId"));
            var process = processes.selectForUpdate(doc.processId);
            require(process != null && ProcessEnums.EnableStatus.ENABLED.getValue().equals(process.getStatus()));
        }
        if (doc.contractId != null) {
            // 锁内复查合同所属单据，禁止借用面辅料采购等其他条款。
            require(k.headers.contains("contractId") && sourceAllowed(k, "contractId"));
            require(contracts.lockVersion(doc.contractId) != null
                    && lookup(k, "contractId", Set.of(doc.contractId), null, true).containsKey(doc.contractId));
        }
        if (doc.employeeId != null) {
            // 选择普通在职员工，身份锁与员工管理共用同一范围。
            require(k.headers.contains("employeeId") && sourceAllowed(k, "employeeId"));
            var user = users.lockTarget(doc.employeeId, resolver.resolve(DataScopeTypeEnum.USER));
            require(user != null && Boolean.FALSE.equals(user.getDisabledFlag()) && StringUtils.isNotBlank(user.getRealName())
                    && user.getUserUid() != null && !StringUtils.startsWithIgnoreCase(user.getUserUid(), "open:"));
        }
        if (doc.warehouseId != null) {
            // 仅有查询权限不能开单，锁内还须确认业务仓本身仍启用。
            require(k.headers.contains("warehouseId") && canSeeWarehouse(doc.warehouseId));
            require(lookup(k, "warehouseId", Set.of(doc.warehouseId), null, true).containsKey(doc.warehouseId));
            var locked = warehouses.shareByIds(List.of(doc.warehouseId));
            require(locked.size() == 1 && locked.getFirst().getParentId() != null && Boolean.TRUE.equals(locked.getFirst().getEnabled()));
            // 按已锁定仓库类型判断用途，接口、转单和 Excel 均不能绕过候选范围。
            if (k.pick() || k.columns.contains("binId")) WarehouseUsage.check(locked.getFirst().getType(), k.name(), null);
            verifyBins(k, doc.warehouseId, keys(lines, CooperationLine::getBinId));
        }
        // 批量复核实际关联的全体款号和物料，不能按任一可用行判断整单可用。
        verifyItems(k, "styleId", keys(lines, CooperationLine::getStyleId), childOwners(selected.values(), MpsLine::getItemId));
        var skuIds = keys(lines, CooperationLine::getSkuId);
        if (!skuIds.isEmpty()) {
            require(visible(k, "skuId"));
            var owners = childOwners(selected.values(), MpsLine::getChildSkuId);
            var entries = owners.isEmpty() ? skus.lock(skuIds, true) : skus.lock(skuIds, true, owners);
            lines.forEach(row -> com.diluxue.diplus.boot.module.business.stock.service.StockSkuCatalog.verify(
                    entries, row.skuId, row.styleId, row.color, row.size));
        }
        verifyItems(k, "materialId", keys(lines, CooperationLine::getMaterialId), Map.of());
        if (doc.productionId == null) {
            // 手工外协不允许夹带生产行。
            require(lines.stream().noneMatch(row -> row.productionLineId != null));
            return;
        }
        if (k == CooperationKind.material) {
            // 冻结用料、规格及上限由占用服务在同一订单锁内核验。这里只允许生效且未调整中的生产单。
            require(sourceAllowed(k, "sourceBomId") && lookup(k, "productionId", Set.of(doc.productionId), null, true)
                    .containsKey(doc.productionId));
            return;
        }
        // 已由占用服务锁生产单及明细，此处按相同来源范围、类型、状态独立复核。
        require(k == CooperationKind.process && sourceAllowed(k, "productionLineId")
                && lookup(k, "productionId", Set.of(doc.productionId), null, true).containsKey(doc.productionId));
        var ids = keys(lines, CooperationLine::getProductionLineId);
        var byId = productionRows(ids, doc.productionId).stream().collect(Collectors.toMap(OrderLineEntity::getId, Function.identity()));
        // 复用本事务已锁定的制单行。子件按子款配码核对，普通行仍按原生产行逐项核对。
        for (var line : lines) {
            var batch = line.mpsLineId == null ? null : selected.get(line.mpsLineId);
            boolean matches = batch != null && batch.setItemId != null
                    ? matchesChild(line, byId.get(line.productionLineId), batch) : matchesProduction(line, byId);
            if (!matches) {
                // 只提示本单业务字段，不呈现越权的生产行或数量。
                log.error("外协管理 - 生产明细校验未通过, kind: {}", k);
                throw new BusinessException(UserErrorCode.PARAM_ERROR, "生产行与款号、PO、颜色或尺码不一致，请重新选择生产行");
            }
        }
    }

    /** 按库位升序共享锁 -> 复核库位启用状态与直属仓，防止跨仓或同时移仓。 */
    void verifyBins(CooperationKind k, Long warehouseId, Set<Long> ids) {
        if (ids.isEmpty()) return;
        // 只能通过指定入库单的已授权字段关联库位。
        require(visible(k, "binId") && canSeeWarehouse(warehouseId));
        // 锁后重验，整个单据的库位须全部属于本仓。
        var locked = locations.shareByIds(List.copyOf(ids));
        require(locked.size() == ids.size() && locked.stream().allMatch(bin ->
                warehouseId.equals(bin.getWarehouseId()) && Boolean.TRUE.equals(bin.getEnabled())));
    }

    /** 检查业务列与类别范围 -> 集合必须完整匹配 -> 在同事务内锁定有效档案。 */
    private void verifyItems(CooperationKind k, String field, Set<Long> ids, Map<Long, Long> owners) {
        if (ids.isEmpty()) return;
        // 防止跨模块伪造物料或款号，范围不全时不发起无授权的锁操作。
        boolean fromReceipt = k == CooperationKind.processreturn || k == CooperationKind.settle;
        require(k.columns.contains(field) && lookup(k, field, ids, null, true, owners, fromReceipt).keySet().equals(ids));
        // 只锁本批实际引用的款号和制单确认的所属套装，物料不附加款号权限。
        boolean product = "styleId".equals(field);
        var lockedIds = new TreeSet<>(ids);
        if (product) {
            ids.stream().map(owners::get).filter(Objects::nonNull).forEach(lockedIds::add);
        }
        // 复用生产模块的范围锁，防止锁前并发转款、停用或删除。
        require(orders.lockItems(lockedIds, product, product ? resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM) : null)
                .size() == lockedIds.size());
    }

    /** 按已锁定或已核权的制单行生成款号或规格所属套装映射，禁止从调用方提交值构造。 */
    private static Map<Long, Long> childOwners(Collection<MpsLine> rows, Function<MpsLine, Long> key) {
        Map<Long, Long> result = new HashMap<>();
        for (var line : rows) {
            if (line.setItemId != null && key.apply(line) != null) result.put(key.apply(line), line.setItemId);
        }
        return result;
    }

    /** BOM 不占生产数量 -> 产出按已过滤的生产单行核对 -> 仅忽略空白兼容旧单。 */
    static boolean matchesProduction(CooperationLine row, Map<Long, OrderLineEntity> sources) {
        if ("BOM".equals(row.lineType)) return row.productionLineId == null;
        if (!"OUTPUT".equals(row.lineType) || row.productionLineId == null) return false;
        // 生产行已按当前生产订单过滤。同款不同 PO、颜色或尺码不共享占用。
        var source = sources.get(row.productionLineId);
        return source != null && row.styleId != null && row.styleId.equals(source.getItemId())
                && Objects.equals(StringUtils.stripToNull(row.po), StringUtils.stripToNull(source.getPo()))
                && Objects.equals(StringUtils.stripToNull(row.color), StringUtils.stripToNull(source.getColor()))
                && Objects.equals(StringUtils.stripToNull(row.size), StringUtils.stripToNull(source.getSizeName()));
    }

    /** 原生产行校验套装和 PO，子件行校验实际加工的款色码，禁止串用其他子单。 */
    static boolean matchesChild(CooperationLine row, OrderLineEntity source, MpsLine child) {
        return "OUTPUT".equals(row.lineType) && child != null && source != null && child.setItemId != null
                && child.setItemId.equals(source.getItemId()) && source.getId().equals(child.productionLineId)
                && child.productionLineId.equals(row.productionLineId)
                && child.id.equals(row.mpsLineId) && child.itemId.equals(row.styleId)
                && Objects.equals(StringUtils.stripToNull(row.po), StringUtils.stripToNull(source.getPo()))
                && Objects.equals(StringUtils.stripToNull(row.color), StringUtils.stripToNull(child.color))
                && Objects.equals(StringUtils.stripToNull(row.size), StringUtils.stripToNull(child.sizeName));
    }
}
