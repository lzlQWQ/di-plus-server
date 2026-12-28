package com.diluxue.diplus.boot.module.business.stock.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.dict.dao.DictDataDao;
import com.diluxue.diplus.boot.module.business.basic.location.dao.BasicLocationDao;
import com.diluxue.diplus.boot.module.business.basic.location.domain.entity.BasicLocationEntity;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.business.customer.dao.CustomerArchiveDao;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemColorDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemSizeDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemColorEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemSizeEntity;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockLine;
import com.diluxue.diplus.boot.module.business.stock.service.StockLots.Lot;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

/**
 * 库存单据关联入口。资料和台账分别授权，查历史保留停用值，写入时使用当前操作范围。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StockReferences {
    /** 关键词候选上限，单据完整明细与历史 ID 回查不受此限制。 */
    private static final int OPTION_LIMIT = 100;
    /** 关联选项编码与名称分隔符，导入匹配沿用同一格式。 */
    private static final String SEP = " · ";
    private final FieldAccess fields;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final ProductItemDao styles;
    private final ProductItemColorDao colors;
    private final ProductItemSizeDao sizes;
    private final MaterialItemDao materials;
    private final BasicWarehouseDao warehouses;
    private final TradeOrderDao orders;
    private final BasicLocationDao locations;
    private final CustomerArchiveDao customers;
    private final StockLots lots;
    private final SupplyService supply;
    private final DictDataDao dictionary;

    /** 来源不可用时统一拒绝 -> 不透露无权主键、人员姓名、单号及状态。 */
    private static void require(boolean allowed) {
        if (!allowed) {
            // 记录失败类型，仅用于定位权限与档案异常。
            log.error("库存管理 - 来源拒绝, 原因: {}", "关联权限、状态或范围不符");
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

    /** 业务类型 -> 物料分类 -> 档案查询和标签字段。卷匹只使用面料。 */
    private boolean materialAllowed(StockKind k, MaterialArchive type) {
        return k != StockKind.sale && (k != StockKind.roll || !type.accessory())
                && granted(type.permission + "query") && see(type.resource, "code", "name");
    }

    /** 批次由库存台账提供 -> 分别核对台账和档案 -> 不借用入库单的权限。 */
    private boolean ledger(StockKind k, boolean finished) {
        if (finished) {
            return sourceAllowed(k, "styleId") && granted("stock:finished:query")
                    && see("stockFinished", "warehouseName", "itemCode", "itemName", "batch");
        }
        return sourceAllowed(k, "materialId") && supply.canReadLots();
    }

    /** 明确允许的引用字段 -> 复核来源模块与字段 -> 未登记来源拒绝。 */
    private boolean sourceAllowed(StockKind k, String field) {
        return switch (field) {
            case "warehouseId", "targetWarehouseId" -> granted("basic:warehouse:query") && see("basicWarehouse", "code", "name");
            case "customerId" -> granted("customer:archive:query") && see("customer", "name");
            case "binId", "targetBinId" -> sourceAllowed(k, "warehouseId")
                    && granted("basic:location:query") && see("basicLocation", "code", "name");
            case "styleId" -> k != StockKind.roll && granted("product:item:query") && see("productItem", "code", "name");
            case "materialId" -> Arrays.stream(MaterialArchive.values()).anyMatch(type -> materialAllowed(k, type));
            case "lotId" -> sourceAllowed(k, "warehouseId") && (ledger(k, true) || ledger(k, false));
            case "color", "size" -> sourceAllowed(k, "styleId") && see("productItem", field + "s");
            default -> false;
        };
    }

    /** 查询权限 -> 明细父组及本列 -> 选项还需复核父选择项及来源权限。 */
    public boolean visible(StockKind k, String field) {
        return granted(k.permission + "query") && (k.headers.contains(field)
                || (k.columns.contains(field) || k.derived.contains(field)) && see(k.resource, "lines"))
                && see(k.resource, field) && sourceAllowed(k, field)
                && switch (field) {
                    case "lotId", "binId" -> see(k.resource, "warehouseId");
                    case "targetBinId" -> see(k.resource, "targetWarehouseId");
                    case "color", "size" -> see(k.resource, "styleId");
                    default -> true;
                };
    }

    /** 按字段验证权限 -> 仓库内选库位或批次、款号内选颜色尺码 -> 返回字符串主键。 */
    public List<Map<String, Object>> options(StockKind k, String field, String keyword, Long parent, Long warehouseId) {
        if ("warehouseFilter".equals(field)) {
            // 只读人员可筛选有权查询的历史仓，不能据此开单。
            require(visible(k, "warehouseId"));
            return options(lookup(k, "warehouseId", null, keyword, false));
        }
        require(visible(k, field));
        if ("color".equals(field) || "size".equals(field)) {
            require(k.columns.contains(field));
            return variants(k, field, parent, keyword);
        }
        // 只读派生字段禁止作为独立档案选择器调用。
        require(k.headers.contains(field) || k.columns.contains(field));
        if (Set.of("lotId", "binId", "targetBinId").contains(field)) {
            if (warehouseId == null) return List.of();
            if ("lotId".equals(field)) return lotOptions(k, warehouseId, keyword);
            require(lookup(k, "warehouseId", Set.of(warehouseId), null, true).containsKey(warehouseId));
            return options(bins(null, warehouseId, keyword, true));
        }
        if ("materialId".equals(field)) return materialOptions(k, keyword);
        var result = options(lookup(k, field, null, keyword, true));
        if ("styleId".equals(field) && see(k.resource, "unit")) {
            result.forEach(row -> row.put("unit", "件"));
        }
        return result;
    }

    /** 先限定物料分类和档案范围 -> 批量读取允许查看的采购单位 -> 返回业务标签。 */
    private List<Map<String, Object>> materialOptions(StockKind k, String keyword) {
        var units = new HashMap<Long, Long>();
        var labels = materials(k, null, StringUtils.trimToNull(keyword), true, units);
        Map<Long, String> names = new HashMap<>();
        if (!units.isEmpty()) {
            dictionary.selectByDictDataIds(new HashSet<>(units.values()))
                    .forEach(d -> names.put(d.getId(), d.getDataLabel()));
        }
        return labels.entrySet().stream().limit(OPTION_LIMIT).map(entry -> {
            var row = option(entry.getKey().toString(), entry.getValue());
            row.put("materialType", materialType(k, entry.getKey()));
            String label = names.get(units.get(entry.getKey()));
            if (label != null) row.put("unit", label);
            return row;
        }).toList();
    }

    /** 历史行与批次选择器 -> 只在物料本身可见时暴露类别 -> 分类键不作为授权来源。 */
    public String materialType(StockKind k, Long id) {
        if (id == null || !visible(k, "materialId")) return null;
        if (cached("type", id) instanceof Boolean accessory) {
            return accessory ? "accessory" : "fabric";
        }
        // 无 HTTP 上下文时同样只查授权档案。
        for (var type : MaterialArchive.values()) {
            if (!materialAllowed(k, type)) continue;
            var q = Wrappers.lambdaQuery(MaterialItemEntity.class)
                    .eq(MaterialItemEntity::getId, id).eq(MaterialItemEntity::getAccessoryFlag, type.accessory());
            if (materials.exists(scopes.query(q, type.scope, MaterialItemEntity::getDepartmentId))) {
                return type.accessory() ? "accessory" : "fabric";
            }
        }
        return null;
    }

    /** 两类物料分别应用授权范围 -> 保存授权标签 -> 仅主动选用时按需加载单位。 */
    private Map<Long, String> materials(StockKind k, Set<Long> ids, String term, boolean active, Map<Long, Long> units) {
        Map<Long, String> out = new LinkedHashMap<>();
        String code = StringUtils.substringBefore(term, SEP);
        for (var type : MaterialArchive.values()) {
            if (!materialAllowed(k, type)) continue;
            // 不按传入类型放权，采购单位还需逐档案复核。
            boolean withUnit = units != null && see(k.resource, "unit") && see(type.resource, "purchaseUnitId");
            var q = Wrappers.lambdaQuery(MaterialItemEntity.class);
            if (withUnit) {
                q.select(MaterialItemEntity::getId, MaterialItemEntity::getCode, MaterialItemEntity::getName,
                        MaterialItemEntity::getPurchaseUnitId);
            } else {
                q.select(MaterialItemEntity::getId, MaterialItemEntity::getCode, MaterialItemEntity::getName);
            }
            q.in(ids != null, MaterialItemEntity::getId, ids).eq(MaterialItemEntity::getAccessoryFlag, type.accessory())
                    .eq(active, MaterialItemEntity::getDisabledFlag, false)
                    .and(term != null, w -> w.like(MaterialItemEntity::getCode, code).or().like(MaterialItemEntity::getName, term))
                    .orderByDesc(MaterialItemEntity::getId);
            fetch(materials, scopes.query(q, type.scope, MaterialItemEntity::getDepartmentId), ids != null).forEach(v -> {
                out.put(v.getId(), v.getCode() + SEP + v.getName());
                remember("type", v.getId(), type.accessory());
                if (withUnit && v.getPurchaseUnitId() != null) units.put(v.getId(), v.getPurchaseUnitId());
            });
        }
        return out;
    }

    /** 档案主键和授权标签 -> 保持候选顺序 -> 不复制任何原始对象。 */
    private static List<Map<String, Object>> options(Map<Long, String> values) {
        return values.entrySet().stream().limit(OPTION_LIMIT)
                .map(e -> option(e.getKey().toString(), e.getValue())).toList();
    }

    /** 建立独立的选项 -> 批次由后续分支按权限追加字段。 */
    private static Map<String, Object> option(String value, String label) {
        // 避免修改数据库实体或历史标签缓存。
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("value", value);
        item.put("label", label);
        return item;
    }

    /** 款号存在且属于原范围 -> 按档案顺序读取启用值 -> 去重后保留名称。 */
    private List<Map<String, Object>> variants(StockKind k, String field, Long parent, String keyword) {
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

    /** 库存选择额外支持完整标签匹配 -> 空关键词保留原顺序。 */
    private static boolean matches(String label, String keyword) {
        // 用于已在单据或授权集合内的选项。
        return StringUtils.isBlank(keyword) || Strings.CI.contains(label, keyword.strip());
    }

    /** 关键词查询限制数量 -> 已确定的主键集合完整批量回查，避免来自最后一页的旧值消失。 */
    private static <T> List<T> fetch(BaseMapper<T> dao, LambdaQueryWrapper<T> query, boolean exact) {
        // 受控范围已进入查询，不追加任何 SQL 条件。
        return exact ? dao.selectList(query) : dao.selectPage(new Page<>(1, OPTION_LIMIT, false), query).getRecords();
    }

    /** 可信字段白名单 -> 分别按主体查询授权档案 -> 历史保留停用标签，新关联限定启用。 */
    private Map<Long, String> lookup(StockKind k, String field, Set<Long> ids, String keyword, boolean active) {
        // 空集合禁止退化为无条件扫描，历史来源撤权时整列无标签。
        if (ids != null && ids.isEmpty() || !sourceAllowed(k, field)) return Map.of();
        // ID 模式按需要的所有主键查询，关键词模式用于下拉框。
        boolean exact = ids != null;
        // 用完整标签反查时先按编码筛选，精确匹配交给导入契约。
        String term = StringUtils.trimToNull(keyword);
        String code = StringUtils.substringBefore(term, SEP);
        // 主键只作为关联索引，不得出现在标签中。
        Map<Long, String> out = new LinkedHashMap<>();
        switch (field) {
            case "styleId" -> {
                // 套装内隐藏款号不可作为独立库存商品。
                var q = Wrappers.lambdaQuery(ProductItemEntity.class)
                        .select(ProductItemEntity::getId, ProductItemEntity::getCode, ProductItemEntity::getName)
                        .in(exact, ProductItemEntity::getId, ids).isNull(ProductItemEntity::getOwnerSetId)
                        .eq(active, ProductItemEntity::getDisabledFlag, false)
                        .and(term != null, w -> w.like(ProductItemEntity::getCode, code).or().like(ProductItemEntity::getName, term))
                        .orderByDesc(ProductItemEntity::getId);
                // 来源范围使用原授权，不能用本人参与查看权限占用关联。
                fetch(styles, scopes.query(q, DataScopeTypeEnum.PRODUCT_ITEM, ProductItemEntity::getDepartmentId), exact)
                        .forEach(v -> out.put(v.getId(), v.getCode() + SEP + v.getName()));
            }
            case "materialId" -> {
                return materials(k, ids, term, active, null);
            }
            case "warehouseId", "targetWarehouseId" -> {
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
                fetch(warehouses, q, exact).forEach(v -> out.put(v.getId(), v.getCode() + SEP + v.getName()));
            }
            case "customerId" -> {
                // 客户档案公司共享，只有编码可见时才允许按编码搜索与拼接。
                boolean withCode = see("customer", "code");
                var q = Wrappers.lambdaQuery(CustomerArchiveEntity.class);
                if (withCode) {
                    q.select(CustomerArchiveEntity::getId, CustomerArchiveEntity::getName, CustomerArchiveEntity::getCode);
                } else {
                    q.select(CustomerArchiveEntity::getId, CustomerArchiveEntity::getName);
                }
                q.in(exact, CustomerArchiveEntity::getId, ids).eq(active, CustomerArchiveEntity::getStatus, 1)
                        .and(term != null, w -> w.like(CustomerArchiveEntity::getName, term)
                                .or(withCode).like(withCode, CustomerArchiveEntity::getCode, code))
                        .orderByAsc(CustomerArchiveEntity::getName, CustomerArchiveEntity::getId);
                fetch(customers, q, exact).forEach(v -> out.put(v.getId(),
                        withCode ? v.getCode() + SEP + v.getName() : v.getName()));
            }
            case "binId", "targetBinId" -> {
                return bins(ids, null, keyword, active);
            }
            case "lotId" -> {
                // 历史批次可追溯，禁止用此分支无条件扫描所有仓库。
                if (ids != null) {
                    authorizedLots(k, lots.byIds(ids, !active), active)
                            .forEach((id, result) -> out.put(id, result.lot.batch));
                }
            }
            default -> { return Map.of(); }
        }
        return out;
    }

    /** 先限定直属仓及仓库范围 -> 过滤可用库位 -> 历史模式允许停用。 */
    private Map<Long, String> bins(Set<Long> ids, Long warehouseId, String keyword, boolean active) {
        if (ids == null && warehouseId == null || ids != null && ids.isEmpty()) return Map.of();
        var scope = active ? resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE) : warehouseQuery();
        if (scope.kind() != ResolvedDataScope.Kind.ALL && (scope.kind() != ResolvedDataScope.Kind.WAREHOUSES
                || scope.warehouseIds().isEmpty())) return Map.of();
        String term = StringUtils.trimToNull(keyword);
        var q = Wrappers.lambdaQuery(BasicLocationEntity.class)
                .select(BasicLocationEntity::getId, BasicLocationEntity::getCode, BasicLocationEntity::getName)
                .in(ids != null, BasicLocationEntity::getId, ids)
                .eq(warehouseId != null, BasicLocationEntity::getWarehouseId, warehouseId)
                .in(scope.kind() == ResolvedDataScope.Kind.WAREHOUSES, BasicLocationEntity::getWarehouseId, scope.warehouseIds())
                .eq(active, BasicLocationEntity::getEnabled, true)
                .and(term != null, w -> w.like(BasicLocationEntity::getCode, StringUtils.substringBefore(term, SEP))
                        .or().like(BasicLocationEntity::getName, term))
                .orderByAsc(BasicLocationEntity::getCode, BasicLocationEntity::getId);
        Map<Long, String> result = new LinkedHashMap<>();
        fetch(locations, q, ids != null).forEach(v -> result.put(v.getId(), v.getCode() + SEP + v.getName()));
        return result;
    }

    /** 从合法行集合取关联主键 -> 去空并按主键排序，供批量回查或锁定。 */
    private static <T> Set<Long> keys(List<T> rows, Function<T, Long> id) {
        // 相同款号或物料只查一次。
        return rows.stream().map(id).filter(Objects::nonNull).collect(Collectors.toCollection(TreeSet::new));
    }

    /** 当前用户和应用隔离 -> 同请求下，历史标签与物料类别各使用独立键。 */
    private static String cacheKey(String field, Long id) {
        // 禁止不同用户或不同应用共享请求级名称。
        return StockReferences.class.getName() + ":" + RequestUtil.getRequestUserId() + ":"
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

    /** 原批次与经授权的档案标签，仅限服务内部传递。 */
    private record AuthorizedLot(Lot lot, String label) {}

    /** 批次的真实商品及所在仓 -> 按分类批量验权 -> 仅保留可见且类别相符的行。 */
    private Map<Long, AuthorizedLot> authorizedLots(StockKind k, List<Lot> rows, boolean active) {
        if (rows.isEmpty()) return Map.of();
        boolean finished = ledger(k, true);
        boolean material = ledger(k, false);
        // 按库内实际类别判权，不能用提交的款号或物料覆盖批次来源。
        var candidates = rows.stream().filter(v -> (v.styleId != null) != (v.materialId != null))
                .filter(v -> v.styleId != null ? finished : material)
                .filter(v -> canSeeWarehouse(v.warehouseId) && StringUtils.isNotBlank(v.batch)).toList();
        var styleLabels = lookup(k, "styleId", keys(candidates, v -> v.styleId), null, active);
        var materialLabels = lookup(k, "materialId", keys(candidates, v -> v.materialId), null, active);
        Map<Long, AuthorizedLot> accepted = new LinkedHashMap<>();
        for (var lot : candidates) {
            String label = lot.styleId != null ? styleLabels.get(lot.styleId) : materialLabels.get(lot.materialId);
            if (label == null) continue;
            accepted.put(lot.id, new AuthorizedLot(lot, label));
        }
        return accepted;
    }

    /** 取历史单据和行的实际引用 -> 批量加载标签和批次 -> 不向外返回无权来源。 */
    public void preload(StockKind k, List<StockDocument> heads, List<StockLine> lines) {
        if (RequestContextHolder.getRequestAttributes() == null) return;
        preload(k, "warehouseId", keys(heads, StockDocument::getWarehouseId));
        preload(k, "targetWarehouseId", keys(heads, StockDocument::getTargetWarehouseId));
        preload(k, "customerId", keys(heads, StockDocument::getCustomerId));
        preload(k, "styleId", keys(lines, StockLine::getStyleId));
        preload(k, "materialId", keys(lines, StockLine::getMaterialId));
        preload(k, "binId", keys(lines, StockLine::getBinId));
        preload(k, "targetBinId", keys(lines, StockLine::getTargetBinId));
        // 来源行权限独立于单据是否展示批次列，缺少批次字段查看权不能跳过来源校验。
        var ids = keys(lines, StockLine::getLotId);
        if (ids.isEmpty()) return;
        var allowed = authorizedLots(k, lots.byIds(ids, true), false);
        for (Long id : ids) {
            var result = allowed.get(id);
            remember("allowedLot", id, result != null);
            remember(k.resource + ".lotId", id, Optional.ofNullable(result == null ? null : result.lot.batch));
        }
    }

    /** 仅核对来源授权 -> 已冲销的批次用于历史展示 -> 不放宽本单字段权限。 */
    public boolean canSeeLot(Long id) {
        if (id == null) return false;
        if (cached("allowedLot", id) instanceof Boolean allowed) return allowed;
        // 无预加载时按支持全部类别的调拨口径校验来源，不依赖调拨功能权限。
        return authorizedLots(StockKind.transfer, lots.byIds(Set.of(id), true), false).containsKey(id);
    }

    /** 排除未授权字段 -> 按业务类型分组保存标签，未命中也标记为不可见。 */
    private void preload(StockKind k, String field, Set<Long> ids) {
        if (ids.isEmpty() || !visible(k, field)) return;
        // 历史允许停用资料，不能绕过来源权限和范围。
        var labels = lookup(k, field, ids, null, false);
        ids.forEach(id -> remember(k.resource + "." + field, id, Optional.ofNullable(labels.get(id))));
    }

    /** 复核当前操作与字段权 -> 读取预加载或单条结果 -> 失权不返回 ID 对应的任何文本。 */
    public String label(StockKind k, String field, Long id) {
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

    /** 行投影和下拉共用来源字段校验 -> 防止在单据回显中绕开台账和档案字段。 */
    public boolean canSeeDimension(StockKind k, StockLine row, String field) {
        return dimension(k, row.styleId, row.materialId, field);
    }

    /** 当前批次的商品分类 -> 当前单据字段 -> 台账对应字段 -> 档案的来源列。 */
    private boolean dimension(StockKind k, Long style, Long material, String field) {
        if (!Set.of("po", "size", "color", "spec", "unit", "binId", "balance", "available",
                "bookQuantity", "difference").contains(field)) return true;
        boolean finished = style != null;
        if (!see(k.resource, finished ? "styleId" : "materialId")) return false;
        if (k.lot()) {
            String key = switch (field) {
                case "binId" -> finished ? "binName" : "binId";
                case "bookQuantity", "difference" -> "balance";
                default -> field;
            };
            // 账面、差异等不能通过计算列反推台账实存。
            if (!finished && ("po".equals(key) || "size".equals(key))) return false;
            if (!see(finished ? "stockFinished" : SupplyKind.Inbound.resource, key)) return false;
        }
        if (finished) {
            return switch (field) {
                case "color", "size" -> see("productItem", field + "s");
                case "spec" -> false;
                default -> true;
            };
        }
        // 物料档案使用同一物理表，授权按真实类型区分。
        String key = switch (field) {
            case "color" -> "colors";
            case "spec" -> "specifications";
            case "unit" -> "purchaseUnitId";
            default -> null;
        };
        if (key == null) return true;
        if (material == null) return false;
        String type = materialType(k, material);
        return type != null && see(MaterialArchive.of("accessory".equals(type)).resource, key);
    }

    /** 只缓存本请求内已裁剪的候选行。不能用来验证保存或过账时的实时可用量。 */
    private record LotOptions(List<Map<String, Object>> rows) {}

    /** 仅查已核准仓库 -> 校验来源档案 -> 先裁剪标签和字段再匹配关键词，精确批号优先。 */
    private List<Map<String, Object>> lotOptions(StockKind k, Long warehouseId, String keyword) {
        // 同一工作簿可引用数百个批号，每仓只构造一次候选集。
        String key = k.resource + ".lotOptions";
        LotOptions options;
        if (cached(key, warehouseId) instanceof LotOptions hit) {
            options = hit;
        } else {
            options = new LotOptions(buildOptions(k, warehouseId));
            remember(key, warehouseId, options);
        }
        String text = StringUtils.trimToNull(keyword);
        var rows = options.rows.stream().filter(row -> matches(row.get("label").toString(), text));
        if (text != null) {
            // 扫码按原文区分大小写，即使模糊匹配命中上百条也优先保留精确批号。
            rows = rows.sorted(Comparator.comparing(row -> !text.equals(row.get("lotName"))
                    && !text.equals(row.get("label"))));
        }
        return rows.limit(OPTION_LIMIT).toList();
    }

    /** 业务单据和台账双重授权 -> 按商品类别附加已授权的派生值 -> 生成可搜索标签。 */
    private List<Map<String, Object>> buildOptions(StockKind k, Long warehouseId) {
        require(lookup(k, "warehouseId", Set.of(warehouseId), null, true).containsKey(warehouseId));
        var approved = authorizedLots(k, lots.list(Set.of(warehouseId), false), true);
        var ids = keys(approved.values().stream().map(AuthorizedLot::lot).toList(), lot -> lot.binId);
        var labels = ids.isEmpty() || !sourceAllowed(k, "binId") ? Map.<Long, String>of()
                : bins(ids, warehouseId, null, true);
        boolean showBin = visible(k, "binId");
        var result = new ArrayList<Map<String, Object>>();
        // 关键词只在授权文本内匹配，隐藏字段不进入下拉搜索。
        for (var candidate : approved.values()) {
            Lot lot = candidate.lot;
            // 无法使用对应库位的批次不能被选中，标签另按单据列权限裁剪。
            if (lot.binId != null && !labels.containsKey(lot.binId)) continue;
            String key = lot.styleId == null ? "material" : "style";
            if (!visible(k, key + "Id")) continue;
            var out = option(lot.id.toString(), lot.batch);
            out.put("lotName", lot.batch);
            out.put(key + "Id", (lot.styleId == null ? lot.materialId : lot.styleId).toString());
            out.put(key + "Name", candidate.label);
            if (lot.materialId != null) out.put("materialType", materialType(k, lot.materialId));
            if (showBin && lot.binId != null
                    && dimension(k, lot.styleId, lot.materialId, "binId")) {
                out.put("binId", lot.binId.toString());
                out.put("binName", labels.get(lot.binId));
            }
            // 权限不含库存数量时不通过余额、可用量或者下拉文本透露数量。
            put(k, lot, out, "po", lot.po);
            put(k, lot, out, "color", lot.color);
            put(k, lot, out, "size", lot.size);
            put(k, lot, out, "spec", lot.spec);
            put(k, lot, out, "unit", lot.unit);
            if (see(k.resource, "quantity")) {
                put(k, lot, out, "balance", lot.balance);
                put(k, lot, out, "available", lot.available);
            }
            if (k == StockKind.count) out.put("eventMark", Objects.toString(lot.eventMark, "0"));
            StringJoiner label = new StringJoiner(SEP).add(lot.batch).add(candidate.label);
            for (String name : List.of("color", "size", "spec", "po")) {
                if (out.containsKey(name)) label.add(out.get(name).toString());
            }
            out.put("label", label.toString());
            result.add(Collections.unmodifiableMap(out));
        }
        return result;
    }

    /** 仅允许本业务定义的派生项 -> 复核来源 -> 使用无精度损失的文本格式。 */
    private void put(StockKind k, Lot lot, Map<String, Object> out, String key, Object value) {
        if (value != null && k.derived.contains(key) && see(k.resource, key)
                && dimension(k, lot.styleId, lot.materialId, key)) {
            out.put(key, value instanceof java.math.BigDecimal n ? n.stripTrailingZeros().toPlainString() : value.toString());
        }
    }

    /** 默认新增、修改 -> 禁止使用停用档案。 */
    public void verify(StockKind k, StockDocument doc, List<StockLine> rows) {
        verify(k, doc, rows, "save");
    }

    /** 按流转方向判断启用要求 -> 按序核对仓库、库位及来源 -> 锁定真实商品。 */
    public void verify(StockKind k, StockDocument doc, List<StockLine> rows, String action) {
        // 释放草稿或冲销仍要求原权限，允许已停用资料，不能放宽任意未知操作。
        boolean active = !Set.of("unapprove", "void", "delete", "reverse").contains(action);
        require(!rows.isEmpty());
        verifyWarehouses(k, doc, active);
        if (k == StockKind.sale) {
            require(doc.customerId != null && sourceAllowed(k, "customerId"));
            var customer = customers.selectForUpdate(doc.customerId);
            require(customer != null && (!active || Integer.valueOf(1).equals(customer.getStatus())));
        } else {
            require(doc.customerId == null);
        }
        var styleIds = new TreeSet<Long>();
        var materialIds = new TreeSet<Long>();
        var sourceBins = new TreeSet<Long>();
        if (k.lot()) {
            // 只采用服务端批次维度，不能信任原行保留的旧商品或库位。
            var ids = keys(rows, StockLine::getLotId);
            require(rows.stream().allMatch(row -> row.lotId != null));
            var allowed = authorizedLots(k, lots.byIds(ids, !active), active);
            require(allowed.keySet().equals(ids));
            for (var accepted : allowed.values()) {
                Lot lot = accepted.lot;
                require(doc.warehouseId.equals(lot.warehouseId));
                if ("save".equals(action)) require(visible(k, lot.styleId != null ? "styleId" : "materialId"));
                if (lot.styleId != null) styleIds.add(lot.styleId);
                if (lot.materialId != null) materialIds.add(lot.materialId);
                if (lot.binId != null) sourceBins.add(lot.binId);
            }
        } else {
            require(rows.stream().allMatch(row -> row.lotId == null && (row.styleId == null) != (row.materialId == null)));
            styleIds.addAll(keys(rows, StockLine::getStyleId));
            materialIds.addAll(keys(rows, StockLine::getMaterialId));
            sourceBins.addAll(keys(rows, StockLine::getBinId));
            require(k == StockKind.otherin || sourceBins.isEmpty());
        }
        // 调入仓和原仓库位分开核对，不能用任一授权仓的库位替换另一侧。
        var targets = keys(rows, StockLine::getTargetBinId);
        require(k == StockKind.transfer || targets.isEmpty());
        verifyBins(k, doc, sourceBins, targets, active);
        verifyItems(k, "styleId", styleIds, active);
        verifyItems(k, "materialId", materialIds, active);
    }

    /** 单据形态检查 -> 拒绝同仓调拨 -> 锁内校验启用状态。 */
    private void verifyWarehouses(StockKind k, StockDocument doc, boolean active) {
        require(doc.warehouseId != null && (k == StockKind.transfer) == (doc.targetWarehouseId != null));
        require(!doc.warehouseId.equals(doc.targetWarehouseId));
        lockWarehouses(k, Arrays.asList(doc.warehouseId, doc.targetWarehouseId), active);
    }

    /** 锁单前先锁新旧仓库，防止相反方向调拨、批次冲销时反序持锁。此处允许停用仓释放。 */
    public void lockWarehouses(StockKind k, List<Long> warehouseIds) {
        lockWarehouses(k, warehouseIds, false);
    }

    /** 同时核对仓库查询和操作范围 -> 按主键顺序锁定 -> 拒绝根节点及缺失仓。 */
    private void lockWarehouses(StockKind k, List<Long> warehouseIds, boolean active) {
        var ids = warehouseIds.stream().filter(Objects::nonNull).collect(Collectors.toCollection(TreeSet::new));
        require(!ids.isEmpty());
        var scope = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE);
        require(ids.stream().allMatch(this::canSeeWarehouse) && (scope.kind() == ResolvedDataScope.Kind.ALL
                || scope.kind() == ResolvedDataScope.Kind.WAREHOUSES && scope.warehouseIds().containsAll(ids)));
        // 安全库存按仓串行核验唯一有效设置；其余单据共享仓库读锁，批次余额由记账层加锁。
        var keys = List.copyOf(ids);
        var locked = k == StockKind.safety ? warehouses.lockByIds(keys) : warehouses.shareByIds(keys);
        require(locked.size() == ids.size() && locked.stream().allMatch(v -> v.getParentId() != null
                && (!active || Boolean.TRUE.equals(v.getEnabled()))));
    }

    /** 统一锁定全部库位 -> 检查所属仓 -> 不接受停用或跨仓的新增引用。 */
    private void verifyBins(StockKind k, StockDocument doc, Set<Long> source, Set<Long> targets, boolean active) {
        if (source.isEmpty() && targets.isEmpty()) return;
        require(sourceAllowed(k, "binId") && Collections.disjoint(source, targets));
        var ids = new TreeSet<>(source);
        ids.addAll(targets);
        var locked = locations.shareByIds(List.copyOf(ids));
        require(locked.size() == ids.size());
        for (var bin : locked) {
            Long expected = targets.contains(bin.getId()) ? doc.targetWarehouseId : doc.warehouseId;
            require(expected != null && expected.equals(bin.getWarehouseId())
                    && (!active || Boolean.TRUE.equals(bin.getEnabled())));
        }
    }

    /** 带范围复核每个商品 -> 共享锁排除并发删除、停用 -> 释放时允许使用已停用商品。 */
    private void verifyItems(StockKind k, String field, Set<Long> ids, boolean active) {
        if (ids.isEmpty()) return;
        require(lookup(k, field, ids, null, active).keySet().equals(ids));
        if (active) require(orders.lockItems(ids, "styleId".equals(field)).size() == ids.size());
    }
}
