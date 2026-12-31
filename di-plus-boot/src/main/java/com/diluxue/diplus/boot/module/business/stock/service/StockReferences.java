package com.diluxue.diplus.boot.module.business.stock.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.dict.service.DictService;
import com.diluxue.diplus.boot.module.business.material.category.service.MaterialCategoryService;
import org.springframework.beans.factory.annotation.Autowired;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.dict.dao.DictDataDao;
import com.diluxue.diplus.boot.module.business.basic.location.dao.BasicLocationDao;
import com.diluxue.diplus.boot.module.business.basic.location.domain.entity.BasicLocationEntity;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.business.basic.warehouse.service.WarehouseUsage;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationAllocationDao;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsLine;
import com.diluxue.diplus.boot.module.business.mps.domain.vo.MpsSampleVO;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationLineDao;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationLine;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationAllocation;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationReferences;
import com.diluxue.diplus.boot.module.business.customer.dao.CustomerArchiveDao;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockController.Lookup;
import com.diluxue.diplus.boot.module.business.stock.dao.StockDocumentDao;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.order.dao.OrderLineDao;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.sales.service.SalesBridge;
import com.diluxue.diplus.boot.module.business.stock.dao.StockLineDao;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemColorDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemSizeDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemColorEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemSizeEntity;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductCustomerPriceService;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockLine;
import com.diluxue.diplus.boot.module.business.stock.service.StockLots.Lot;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.math.BigDecimal;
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
    @org.springframework.beans.factory.annotation.Autowired
    private com.diluxue.diplus.boot.module.business.stock.service.StockSkuCatalog skus;
    @org.springframework.beans.factory.annotation.Autowired
    private SalesBridge sales;
    @org.springframework.beans.factory.annotation.Autowired
    private MpsService mps;
    @org.springframework.beans.factory.annotation.Autowired
    private CooperationAllocationDao receipts;
    /** 关键词候选上限，单据完整明细与历史 ID 回查不受此限制。 */
    private static final int OPTION_LIMIT = 100;
    /** 关联选项编码与名称分隔符，导入匹配沿用同一格式。 */
    private static final String SEP = " · ";
    @Autowired
    private MaterialCategoryService stockCategories;
    @Autowired
    private DictService stockDictionary;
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
    private final SupplyDao supplyRecords;
    private final OrderLineDao orderLines;
    private final StockLineDao stockLines;
    private final StockDocumentDao stockDocuments;
    private final CooperationDocumentDao cooperationDocuments;
    private final CooperationLineDao cooperationLines;
    private final CooperationReferences cooperation;
    private final CooperationAllocation allocation;
    private final PartnerArchiveService partners;
    private final ProductCustomerPriceService customerPrices;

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

    /** 只对已登录的管理端补展示键，未识别入口和开放应用均保持原契约。 */
    static boolean adminReferences() {
        // 同时排除带开放账号的代办请求。
        return RequestUtil.getInterfaceEntry() == ApiEntryEnum.ADMIN && RequestUtil.getOpenAccount() == null
                && RequestUtil.getRequestUser() != null;
    }

    /** 同一标签包含的多个字段 -> 逐个核准 -> 缺一即拒绝。 */
    private boolean see(String resource, String... keys) {
        // 字段不可见时禁止通过拼接标签间接读取。
        return Arrays.stream(keys).allMatch(key -> fields.canView(resource, key));
    }

    /** 业务类型 -> 物料分类 -> 档案查询和标签字段。卷匹只使用面料。 */
    private boolean materialAllowed(StockKind k, MaterialArchive type) {
        return (k.dedicatedLedger() == null || type.accessory() && granted("material:category:query")
                && see(type.resource, "categoryId") && see("materialCategory", "kindId"))
                && !k.finishedOnly() && (k != StockKind.roll || !type.accessory())
                && (k != StockKind.frame || type.accessory())
                && (k != StockKind.transfer && k != StockKind.count || granted(k.permission + (type.accessory() ? "accessory" : "fabric")))
                && granted(type.permission + "query") && see(type.resource, "code", "name");
    }

    /** 批次由库存台账提供 -> 分别核对台账和档案 -> 不借用入库单的权限。 */
    private boolean ledger(StockKind k, boolean finished) {
        if (finished) {
            return sourceAllowed(k, "styleId") && granted("stock:finished:query")
                    && see("stockFinished", "warehouseName", "itemCode", "itemName", "batch");
        }
        // 工具和易耗品批次还须取得对应专用台账的查看权。
        var dedicated = k.dedicatedLedger();
        return sourceAllowed(k, "materialId") && supply.canReadLots()
                && (dedicated == null || granted(dedicated.permission + "query")
                && see(dedicated.resource, "warehouseName", "itemCode", "itemName", "batch"));
    }

    /** 明确允许的引用字段 -> 复核来源模块与字段 -> 未登记来源拒绝。 */
    private boolean sourceAllowed(StockKind k, String field) {
        return switch (field) {
            case "warehouseId", "targetWarehouseId" -> granted("basic:warehouse:query") && see("basicWarehouse", "code", "name");
            case "mpsLineId" -> granted("mps:order:query") && mps.authorized("number")
                    && mps.authorized("productionId") && mps.authorized("productionLineId") && mps.authorized("status")
                    && (k == StockKind.selfin ? see(SupplyKind.Progress.resource, field)
                    && see(SupplyKind.Schedule.resource, field) && sourceAllowed(k, "progressId")
                    : (k.lot() || k == StockKind.otherin) && ledger(k, true) && see("stockFinished", "mpsNo"));
            case "progressId" -> k == StockKind.selfin && see(k.resource, "styleId")
                    && sourceAllowed(k, "styleId")
                    && granted(SupplyKind.Progress.permission + "query")
                    && see(SupplyKind.Progress.resource, "number", "status", "sourceId", "quantity", "rejected")
                    && granted(SupplyKind.Schedule.permission + "query")
                    && see(SupplyKind.Schedule.resource, "number", "status", "productionId")
                    && granted("order:productionorder:query") && see("productionOrder", "orderNo", "lines", "status")
                    && see("productionOrderLine", "itemId", "quantity");
            case "sourceLineId" -> k.source() != null && granted(k.source().permission + "query")
                    && see(k.source().resource, "number", "status", "warehouseId", "customerId", "lines", "styleId", "lotId", "quantity")
                    && see(k.resource, "warehouseId", "customerId", "lotId", "styleId")
                    && sourceAllowed(k, "customerId") && sourceAllowed(k, "lotId");
            case "factoryId" -> k == StockKind.factoryreject && cooperation.visible(CooperationKind.process, field);
            case "customerId" -> granted("customer:archive:query") && see("customer", "name");
            case "binId", "targetBinId" -> sourceAllowed(k, "warehouseId")
                    && granted("basic:location:query") && see("basicLocation", "code", "name");
            case "salesLineId" -> see(k.resource, "customerId", "skuId") && sourceAllowed(k, "customerId") && sourceAllowed(k, "skuId");
            case "skuId" -> see(k.resource, "styleId", "color", "size") && sourceAllowed(k, "styleId")
                    && (k != StockKind.factoryreject || see(CooperationKind.processin.resource, "skuId", "color", "size")
                    && see(CooperationKind.process.resource, "color", "size"))
                    && skus.allowed() && (!k.lot() || see("stockFinished", "skuId", "color", "size"));
            case "styleId" -> k.dedicatedLedger() == null && k != StockKind.frame && k != StockKind.roll && (k != StockKind.count || granted(k.permission + "finished"))
                    && granted("product:item:query") && see("productItem", "code", "name");
            case "materialId" -> Arrays.stream(MaterialArchive.values()).anyMatch(type -> materialAllowed(k, type));
            case "lotId" -> sourceAllowed(k, "warehouseId") && (ledger(k, true) || ledger(k, false))
                    && (k != StockKind.factoryreject || factoryAllowed());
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

    /** 管理端可选参考价与实际出库单价分别受控，不能因缺价权拦住无价业务。 */
    private boolean canQuoteSale(StockKind k, boolean allocated) {
        // 只有明确的销售订单行才有来源价。经配货承接时还要核对配货的销售行与 PO。
        return k == StockKind.sale && adminReferences() && see(k.resource, "price", "po")
                && see("stockFinished", "po") && visible(k, "skuId")
                && (allocated ? visible(k, "sourceLineId") && visible(StockKind.allocate, "salesLineId")
                && sourceDimension(k, false, "po") : visible(k, "salesLineId"));
    }

    /** 复核精确规格，已取批次时还要复核原销售 PO。参考价不占用实际出库价。 */
    private static void putSalePrice(Map<String, Object> out, SalesBridge.ReferencePrice source, boolean lot) {
        if (source == null || source.skuId() == null || !source.skuId().toString().equals(out.get("skuId"))) return;
        // 未指定 PO 的销售订单可以选任一符合条件的同规格批次。
        if (lot && source.po() != null && !source.po().equals(out.get("po"))) return;
        // 直销候选尚无目标批次，返回已授权的原行 PO 供选中时核对，不能从组合标签解析。
        if (!lot && source.po() != null) out.put("salesOrderPo", source.po());
        out.put("salesOrderPrice", source.price().stripTrailingZeros().toPlainString());
    }

    /** 仅当前详情使用，复用已获授权的配货行键，不把间接销售行键返回给客户端。 */
    void displaySalePrices(StockKind k, Object customer, List<Map<String, Object>> rows) {
        if (k != StockKind.sale || !(customer instanceof String id) || rows.isEmpty() || !adminReferences()) return;
        boolean direct = canQuoteSale(k, false);
        boolean allocated = canQuoteSale(k, true);
        if (!direct && !allocated) return;
        var sources = new HashMap<Long, List<Map<String, Object>>>();
        // 从完成标签和主档权限裁剪的明细批量定位，两种来源互斥，不按单号或批次反推。
        for (var row : rows) {
            if (row.get("skuId") == null || row.get("lotId") == null) continue;
            String line;
            if (row.get("sourceLineId") instanceof String source) {
                if (row.get("sourceDocumentId") == null || row.get("salesLineId") != null
                        || !allocated
                        || !(cached(k.resource + ".salePriceLine." + id, Long.valueOf(source)) instanceof String key)) continue;
                line = key;
            } else {
                if (row.get("salesOrderId") == null || !(row.get("salesLineId") instanceof String key)
                        || !direct) continue;
                line = key;
            }
            sources.computeIfAbsent(Long.valueOf(line), ignored -> new ArrayList<>()).add(row);
        }
        if (sources.isEmpty()) return;
        // 同一销售行可跨批次分多行，分别核对规格和 PO。
        var prices = sales.referencePrices(Long.valueOf(id), sources.keySet());
        sources.forEach((key, items) -> items.forEach(row -> putSalePrice(row, prices.get(key), true)));
    }

    /** 核对转单权限和客户范围 -> 复用同批已验权销售行 -> 管理端附带该行实际所属的单头。 */
    List<Map<String, Object>> salesOptions(StockKind k, Long customer, Long skuId, String keyword) {
        require(granted(k.permission + "transfer") && visible(k, "salesLineId"));
        if (customer == null) return List.of();
        require(lookup(k, "customerId", Set.of(customer), null, true).containsKey(customer));
        // 销售桥已对单头、行及规格授权，选中值始终是销售行键。
        var options = sales.options(customer, skuId, keyword, null);
        var prices = canQuoteSale(k, false)
                ? sales.referencePrices(customer, options.stream().map(SalesBridge.Option::id).toList())
                : Map.<Long, SalesBridge.ReferencePrice>of();
        return options.stream().map(o -> {
            // 主键只随有权的销售标签回显，不把单头拼入标签。
            var out = option(o.id().toString(), o.label());
            out.put("skuId", o.skuId().toString());
            if (adminReferences() && o.orderId() != null && StringUtils.isNotBlank(o.label())) {
                out.put("salesOrderId", o.orderId().toString());
                putSalePrice(out, prices.get(o.id()), false);
            }
            return Collections.unmodifiableMap(out);
        }).toList();
    }

    /** 按字段验证权限 -> 仓库内选库位或批次、款号内选颜色尺码 -> 返回字符串主键。 */
    public List<Map<String, Object>> options(StockKind k, String field, String keyword, Long parent, Long warehouseId) {
        if ("warehouseFilter".equals(field)) {
            // 只读人员可筛选有权查询的历史仓，不能据此开单。
            require(visible(k, "warehouseId"));
            return options(lookup(k, "warehouseId", null, keyword, false));
        }
        require(visible(k, field));
        if ("skuId".equals(field)) {
            require(k.columns.contains(field));
            return skus.options(parent, keyword);
        }
        if ("salesLineId".equals(field)) return salesOptions(k, parent, null, keyword);
        if ("color".equals(field) || "size".equals(field)) {
            require(k.columns.contains(field));
            return variants(k, field, parent, keyword);
        }
        // 只读派生字段禁止作为独立档案选择器调用。
        require(k.headers.contains(field) || k.columns.contains(field));
        if (Set.of("lotId", "binId", "targetBinId").contains(field)) {
            if (warehouseId == null) return List.of();
            if ("lotId".equals(field)) {
                // 退厂候选必须同时指定仓库及原加工厂，按工厂区分请求缓存。
                if (k == StockKind.factoryreject) {
                    require(granted(k.permission + "transfer") && visible(k, "factoryId"));
                    if (parent == null) return List.of();
                }
                return lotOptions(k, warehouseId, keyword, k == StockKind.factoryreject ? parent : null,
                        k == StockKind.allocate || k == StockKind.sale ? parent : null);
            }
            require(lookup(k, "warehouseId", Set.of(warehouseId), null, true).containsKey(warehouseId));
            return options(bins(null, warehouseId, keyword, true));
        }
        if ("progressId".equals(field)) {
            // 转单选项只提供有效报工，排除单据由上层按原操作范围校验。
            require(granted(k.permission + "transfer"));
            return progressOptions(keyword, parent);
        }
        // 往来单位身份、启用及编码名称沿用加工单的同一规则。
        if ("factoryId".equals(field)) return cooperation.options(CooperationKind.process, field, keyword, null);
        if ("materialId".equals(field)) return materialOptions(k, keyword);
        var result = options(lookup(k, field, null, keyword, true));
        if ("styleId".equals(field) && see(k.resource, "unit")) {
            result.forEach(row -> row.put("unit", "件"));
        }
        return result;
    }

    /**
     * 执行流程：按建档范围区分已审报工及历史来源 -> 限定主键或按报工号向前翻页 -> 读取来源键与合格数。
     * 精确回查不截断；候选分段读取，避免前一百条均已入库后找不到更早的报工。
     */
    private List<SupplyRecord> reports(Set<Long> ids, String keyword, Long before, boolean active) {
        // 未指定任务来源时继续使用原报工选择范围。
        return reports(ids, keyword, before, active, null);
    }

    /** 在已有报工范围内先按任务生产单过滤再取候选页，避免旧报工被其他订单挤掉。 */
    private List<SupplyRecord> reports(Set<Long> ids, String keyword, Long before, boolean active, Long taskOrderId) {
        if (ids != null && ids.isEmpty()) return List.of();
        // 按实际来源键精确查询或按报工号匹配，历史只读允许已失效来源。
        var q = Wrappers.lambdaQuery(SupplyRecord.class)
                .select(SupplyRecord::getId, SupplyRecord::getNumber, SupplyRecord::getSourceId,
                        SupplyRecord::getOrderId, SupplyRecord::getProductionId, SupplyRecord::getStyleId, SupplyRecord::getMpsLineId,
                        SupplyRecord::getQuantity, SupplyRecord::getRejected)
                .eq(SupplyRecord::getKind, SupplyKind.Progress.name()).eq(active, SupplyRecord::getStatus, "APPROVED")
                .eq(taskOrderId != null, SupplyRecord::getOrderId, taskOrderId)
                .in(ids != null, SupplyRecord::getId, ids).lt(before != null, SupplyRecord::getId, before)
                .like(StringUtils.isNotBlank(keyword), SupplyRecord::getNumber, keyword)
                .orderByDesc(SupplyRecord::getId);
        // 人员关联仅扩大本单查看，无法用来选择无操作范围的来源。
        return fetch(supplyRecords, scopes.query(q, SupplyKind.Progress.scope, SupplyRecord::getDepartmentId,
                SupplyRecord::getCreateBy), ids != null);
    }

    /** 报工来源。子件使用制单上的实际款色码和件数，PO 始终属于生产订单。 */
    record ReceiptSource(OrderLineEntity order, MpsLine line, String number) {
        /** 有制单不一定是子件，普通制单仍受生产总数限制。 */
        boolean split() {
            return line != null && line.setItemId != null;
        }

        /** 按制单快照取子件颜色，普通行沿用原生产单。 */
        String color() {
            return split() ? line.color : order.getColor();
        }

        /** 按制单快照取子件尺码，普通行沿用原生产单。 */
        String size() {
            return split() ? line.sizeName : order.getSizeName();
        }

        /** 先核排产、报工和制单归属 -> 再核整套互斥和实际子款，历史追溯不要求现仍在执行。 */
        boolean matches(SupplyRecord report, SupplyRecord schedule, boolean active, boolean splitOrder) {
            if (schedule == null || order.getItemId() == null || report.styleId == null
                    || !order.getOrderId().equals(report.orderId) || !order.getOrderId().equals(schedule.orderId)
                    || !order.getId().equals(schedule.productionId) || !order.getId().equals(report.productionId)
                    || !report.styleId.equals(schedule.styleId) || !Objects.equals(schedule.mpsLineId, report.mpsLineId)
                    || !Objects.equals(line == null ? null : line.id, report.mpsLineId)
                    || active && splitOrder != split()) return false;
            if (line != null && (!order.getId().equals(line.productionLineId) || !report.styleId.equals(line.itemId))) return false;
            if (!split()) return order.getItemId().equals(report.styleId);
            return order.getItemId().equals(line.setItemId) && line.childSkuId != null
                    && line.piecesPerSet != null && line.piecesPerSet > 0;
        }

        /** 锁后复核当前制单配码，禁止用其他子件或同色同码的其他规格替代。 */
        void checkLocked(MpsLine locked) {
            StockService.check(Objects.equals(line.itemId, locked.itemId) && Objects.equals(line.setItemId, locked.setItemId)
                    && (!split() || Objects.equals(line.childSkuId, locked.childSkuId)
                    && Objects.equals(line.piecesPerSet, locked.piecesPerSet)
                    && Objects.equals(line.color, locked.color) && Objects.equals(line.sizeName, locked.sizeName)),
                    "制单配码已变更，请重新选择报工");
        }
    }

    /** 子件的身份及标签只能在套装对照、制单配码、目标规格均可见时使用。 */
    private boolean canReadChild() {
        return visible(StockKind.selfin, "skuId") && see("productItem", "parts", "mappings", "skus")
                && mps.authorized("itemId") && mps.authorized("color") && mps.authorized("sizeName");
    }

    /**
     * 执行流程：从报工取直接排产及生产单 -> 按各自部门、创建人限制 -> 核对行归属、款号和来源状态。
     * @return 以报工主键为键的有效生产明细，缺失或失权的来源不返回
     */
    private Map<Long, ReceiptSource> production(List<SupplyRecord> reports, boolean active) {
        return production(reports, active, null);
    }

    /** 仅在同一轮历史预载中接收已授权的制单映射。候选和写入路径始终独立查询。 */
    private Map<Long, ReceiptSource> production(List<SupplyRecord> reports, boolean active,
                                               Map<Long, MpsService.Source> history) {
        // 每笔报工的直接来源只能是同一生产行的排产单。
        var parents = keys(reports, SupplyRecord::getSourceId);
        // 生产单主键先过单头记录范围，避免跨部门借用生产行。
        var orderIds = keys(reports, SupplyRecord::getOrderId);
        // 生产行标识决定成品款色码和多次入库总上限。
        var lineIds = keys(reports, SupplyRecord::getProductionId);
        if (parents.isEmpty() || orderIds.isEmpty() || lineIds.isEmpty()) return Map.of();
        // 排产只用于核实来源链，不向外暴露单号和生产数量。
        var schedules = Wrappers.lambdaQuery(SupplyRecord.class)
                .select(SupplyRecord::getId, SupplyRecord::getProductionId, SupplyRecord::getOrderId, SupplyRecord::getStyleId, SupplyRecord::getMpsLineId)
                .eq(SupplyRecord::getKind, SupplyKind.Schedule.name()).in(SupplyRecord::getId, parents)
                .eq(active, SupplyRecord::getStatus, "APPROVED");
        // 排产的操作范围独立于报工，失权记录不能进入投影。
        var scheduleMap = supplyRecords.selectList(scopes.query(schedules, SupplyKind.Schedule.scope,
                SupplyRecord::getDepartmentId, SupplyRecord::getCreateBy)).stream()
                .collect(Collectors.toMap(SupplyRecord::getId, Function.identity()));
        // 排产关联到已结案订单后仍可查历史，但调整中的订单不能新增、审核或过账。
        var q = Wrappers.lambdaQuery(TradeOrderEntity.class).select(TradeOrderEntity::getId)
                .eq(TradeOrderEntity::getKind, OrderKind.PRODUCTION_ORDER.name()).in(TradeOrderEntity::getId, orderIds)
                .in(active, TradeOrderEntity::getStatus, "APPROVED", "FINANCED")
                .and(active, w -> w.isNull(TradeOrderEntity::getAdjustmentStatus)
                        .or().ne(TradeOrderEntity::getAdjustmentStatus, "PENDING"));
        // 排除无关生产单，即便知道行主键也无法直接使用该行。
        var allowed = keys(orders.selectList(scopes.query(q, OrderKind.PRODUCTION_ORDER.scope,
                TradeOrderEntity::getDepartmentId)), TradeOrderEntity::getId);
        if (allowed.isEmpty() || scheduleMap.isEmpty()) return Map.of();
        // 仅取授权单头中的指定行，款色和尺码由实际来源投影决定能否展示。
        var details = orderLines.selectList(Wrappers.lambdaQuery(OrderLineEntity.class)
                .select(OrderLineEntity::getId, OrderLineEntity::getOrderId, OrderLineEntity::getItemId,
                        OrderLineEntity::getPo, OrderLineEntity::getColor, OrderLineEntity::getSizeName, OrderLineEntity::getQuantity)
                .in(OrderLineEntity::getOrderId, allowed).in(OrderLineEntity::getId, lineIds)).stream()
                .collect(Collectors.toMap(OrderLineEntity::getId, Function.identity()));
        // 只从已通过制单、来源订单及款号范围的键读取配码，缺少权限不能降级成普通行。
        var linked = keys(reports, SupplyRecord::getMpsLineId);
        Map<Long, MpsService.Source> heads = Map.of();
        if (!linked.isEmpty() && visible(StockKind.selfin, "mpsLineId")) {
            // 只取当前报工引用的配码。原入库行独有的制单键不参与报工来源判定。
            heads = active || history == null ? mps.historyLines(linked) : linked.stream()
                    .filter(history::containsKey).collect(Collectors.toMap(Function.identity(), history::get));
        }
        // 已结案制单仍能追溯，不能再进入新入库候选。
        var lines = heads.isEmpty() ? Map.<Long, MpsLine>of() : stockLines.progressMps(heads.keySet(), active)
                .stream().collect(Collectors.toMap(MpsLine::getId, Function.identity()));
        // 整套互斥按所有部门的有效制单判断，不能因看不到其他部门子单而继续按整套入库。
        var split = active ? mps.splitProductionLines(details.keySet()) : Set.<Long>of();
        // 结果按报工主键区分，两次报工可能共享同一条生产明细。
        var result = new HashMap<Long, ReceiptSource>();
        for (var report : reports) {
            // 排产与报工的款号、生产单和生产行都要一致。
            var schedule = scheduleMap.get(report.sourceId);
            // 生产行已删除或发生归属变化时禁止继续转单。
            var row = details.get(report.productionId);
            if (row == null) continue;
            // 制单必须属于当前生产单。未带制单的历史报工保留原逻辑。
            var head = report.mpsLineId == null ? null : heads.get(report.mpsLineId);
            var line = head == null ? null : lines.get(report.mpsLineId);
            if (line != null && (!head.id().equals(line.orderId) || !row.getOrderId().equals(head.productionId()))) continue;
            var source = new ReceiptSource(row, line, head == null ? null : head.number());
            if (source.matches(report, schedule, active, split.contains(row.getId()))
                    && (!source.split() || canReadChild())) result.put(report.id, source);
        }
        // 调用方还要按自身入口核对款号档案的可见性和启用状态。
        return result;
    }

    /** 按报工选择来源 -> 过滤无权及无剩余量的报工 -> 按字段返回款色、尺码和可入库量。 */
    private List<Map<String, Object>> progressOptions(String keyword, Long exclude) {
        // 普通下拉仍按原游标检索。
        return progressOptions(keyword, exclude, null);
    }

    /** 复核报工转入权限 -> 按精确主键重取预约余量，避免只在最新一页中查找。 */
    public List<Map<String, Object>> appointmentProgress(Long id, boolean lock) {
        // 先核对直接和间接来源完整授权，拒绝无权记录加锁。
        require(visible(StockKind.selfin, "progressId") && granted(StockKind.selfin.permission + "transfer")
                && label(StockKind.selfin, "progressId", id) != null);
        if (lock) {
            // 报工撤审和新增预约互斥。
            require(stockLines.lockProgress(Set.of(id)).size() == 1);
        }
        // 不回加任何自制入库占用。
        return progressOptions(null, null, Set.of(id));
    }

    /** 对指定报工或普通下拉按同一来源范围计算可预约数量。 */
    private List<Map<String, Object>> progressOptions(String keyword, Long exclude, Set<Long> exact) {
        // 普通选择及精确预约都保留原有条件。
        return progressOptions(keyword, exclude, exact, null);
    }

    /** 按已核实的任务来源 -> 复核自制入库与报工字段 -> 仅返回本单可入库的报工。 */
    public List<Map<String, Object>> taskProgress(Long orderId, String keyword) {
        // 任务查看不能代替自制入库转单及报工来源权限。
        require(orderId != null && visible(StockKind.selfin, "progressId") && granted(StockKind.selfin.permission + "transfer"));
        // 新单不排除任何已有草稿占用。
        return progressOptions(keyword, null, null, orderId);
    }

    /** 先限定任务来源或预约主键 -> 复核排产、制单与报工余量 -> 按授权投影。 */
    private List<Map<String, Object>> progressOptions(String keyword, Long exclude, Set<Long> exact, Long taskOrderId) {
        // 只允许按自制成品入口的字段投影，不能借其他库存权限查询。
        var k = StockKind.selfin;
        // 候选列表不包含已用尽或不再可见的来源。
        var result = new ArrayList<Map<String, Object>>();
        // 空游标从最新报工开始，连续过滤时按主键递减避免跳页。
        Long before = null;
        do {
            // 本页先由报工范围裁剪，随后再批量核对排产和生产行。
            var page = reports(exact, StringUtils.trimToNull(keyword), before, true, taskOrderId);
            // 不读取超出生产单范围的明细。
            var sources = production(page, true);
            if (!sources.isEmpty()) {
                // 款号标签使用当前可选的有效档案，不从报工文本回退。
                var labels = lookup(k, "styleId", keys(page, SupplyRecord::getStyleId), null, true);
                // 报工维度只扣已占用的合格数。
                var byReport = usedReports(sources.keySet(), exclude);
                // 生产行维度还要扣除外协成品净占用。
                var byLine = usedProduction(sources.values(), exclude);
                // 同一制单分码行即使经多次报工，也只享有一份自制和外协共用的入库余量。
                var linked = sources.values().stream().map(ReceiptSource::line).filter(Objects::nonNull).toList();
                var remaining = linked.isEmpty() || !mps.authorized("quantity")
                        ? Map.<Long, BigDecimal>of() : mpsRemaining(linked, exclude);
                // 精确取制单映射的子件规格，停用或不在当前范围内的规格不可转单。
                var owners = childOwners(sources.values());
                var catalog = owners.isEmpty() ? Map.<Long, StockSkuCatalog.Entry>of() : skus.activeLabels(owners);
                for (var report : page) {
                    // 三层来源均有效时才生成可转单选项。
                    var row = sources.get(report.id);
                    if (row == null || !labels.containsKey(report.styleId)) continue;
                    // 子件数不能与整套数比较；普通行仍检查生产行总量。
                    var available = goodRemaining(report, byReport);
                    if (!row.split()) available = available.min(row.order().getQuantity()
                            .subtract(byLine.getOrDefault(row.order().getId(), BigDecimal.ZERO)));
                    if (report.mpsLineId != null) {
                        if (!remaining.containsKey(report.mpsLineId)) continue;
                        available = available.min(remaining.get(report.mpsLineId));
                    }
                    if (available.signum() <= 0) continue;
                    // 传输主键保持完整十进制字符串，标签只含授权报工号。
                    var out = option(report.id.toString(), report.number);
                    if (report.mpsLineId != null) {
                        out.put("mpsLineId", report.mpsLineId.toString());
                        out.put("mpsLineName", row.number());
                        // 仅库存报工候选使用已核对生产单及制单归属的配码，预约和任务投影不变。
                        if (exact == null && taskOrderId == null && adminReferences() && StringUtils.isNotBlank(row.number())) {
                            out.put("mpsId", row.line().orderId.toString());
                        }
                    }
                    if (row.split()) {
                        // 入库选择器只携带获授权的标签与精确规格键。
                        var sku = catalog.get(row.line().childSkuId);
                        if (sku == null || !sku.matches(report.styleId, row.color(), row.size())) continue;
                        out.put("skuId", sku.id().toString());
                        out.put("skuName", sku.label());
                    }
                    out.put("styleId", report.styleId.toString());
                    out.put("styleName", labels.get(report.styleId));
                    // 复用出入库候选的字段授权与数字序列化，禁止在标签中拼接受限字段。
                    var lot = new Lot();
                    lot.styleId = report.styleId;
                    put(k, lot, out, "po", row.order().getPo());
                    put(k, lot, out, "color", row.color());
                    put(k, lot, out, "size", row.size());
                    put(k, lot, out, "unit", "件");
                    if (see(k.resource, "quantity")) put(k, lot, out, "available", available);
                    result.add(out);
                    if (result.size() >= OPTION_LIMIT) return result;
                }
            }
            if (page.size() < OPTION_LIMIT) return result;
            // 使用本次查询的末行主键，不能使用过滤后可能为空的候选列表。
            before = page.getLast().id;
        } while (true);
    }

    /** 区分本次编辑和新增 -> 合并各部门的报工占用，防止越权查询其他入库单号。 */
    private Map<Long, BigDecimal> usedReports(Set<Long> ids, Long exclude) {
        return stockLines.progressUsed(ids, exclude).stream()
                .collect(Collectors.toMap(StockLine::getProgressId, StockLine::getQuantity));
    }

    /** 按同一生产行扣除自制和外协共用的净入库量 -> 自制编辑只排除自身。 */
    private Map<Long, BigDecimal> usedProduction(Collection<ReceiptSource> sources, Long exclude) {
        // 拆单生产行只按实际子件的制单行累计，禁止把不同子件相加当作套数。
        var ids = sources.stream().filter(source -> !source.split()).map(source -> source.order().getId()).collect(Collectors.toSet());
        if (ids.isEmpty()) return Map.of();
        return supplyRecords.finishedUsedBatch(ids, exclude, null).stream()
                .collect(Collectors.toMap(SupplyRecord::getProductionId, SupplyRecord::getQuantity));
    }

    /** 已核权的分码行扣除外协和自制共用占用，负余量不能用于抵减其他行。 */
    private Map<Long, BigDecimal> mpsRemaining(Collection<MpsLine> lines, Long exclude) {
        // 多次报工可共用一条制单行，初始件数只取一次。写入用持锁重读的值。
        var remaining = lines.stream().collect(Collectors.toMap(MpsLine::getId, MpsLine::getQuantity, (first, other) -> first));
        for (var row : receipts.mpsReceived(remaining.keySet(), exclude, null)) {
            remaining.computeIfPresent(row.id, (id, quantity) -> quantity.subtract(row.quantity));
        }
        return remaining;
    }

    /** 合并不同报工对同一制单行的需求，另有报工和生产单限额，三者互不抵扣。 */
    static void checkMpsReceipts(List<StockLine> rows, Map<Long, BigDecimal> remaining) {
        var requested = new HashMap<Long, BigDecimal>();
        for (var row : rows) {
            if (row.mpsLineId != null) requested.merge(row.mpsLineId, row.quantity, BigDecimal::add);
        }
        requested.forEach((id, quantity) -> StockService.check(remaining.containsKey(id)
                && quantity.compareTo(remaining.get(id)) <= 0, "同一制单配码行超出可入库量，请核对自制与外协入库占用"));
    }

    /** 报工总数扣除不合格数量 -> 再减已占报工数量。 */
    private static BigDecimal goodRemaining(SupplyRecord report, Map<Long, BigDecimal> used) {
        return report.quantity.subtract(Objects.requireNonNullElse(report.rejected, BigDecimal.ZERO))
                .subtract(used.getOrDefault(report.id, BigDecimal.ZERO));
    }

    /** 从核实后的子件提取规格与套装关联；独立款可供多个套装引用，内建款须唯一归属。 */
    private static Map<Long, Long> childOwners(Collection<ReceiptSource> sources) {
        return sources.stream().filter(ReceiptSource::split).map(ReceiptSource::line)
                .collect(Collectors.toMap(MpsLine::getChildSkuId, MpsLine::getSetItemId, (first, other) -> first));
    }

    /**
     * 先按范围验证来源 -> 与外协共锁生产单，按报工主键升序加锁 -> 重查归属和状态 -> 校验报工、生产行及已关联的制单行额度。
     * 释放历史占用仍要复核来源权限，不因报工已用尽而禁止冲销。
     */
    private Map<Long, Long> verifyProgress(StockDocument doc, List<StockLine> rows, String action, boolean active) {
        require(visible(StockKind.selfin, "progressId") && rows.stream().allMatch(row -> row.progressId != null));
        // 同一张报工可分批、分库位入库，只需锁定一次。
        var ids = keys(rows, StockLine::getProgressId);
        // 先验证可见状态再申请锁，避免锁住无权操作的生产单。
        var before = reports(ids, null, null, active);
        var priorSources = production(before, active);
        require(priorSources.keySet().equals(ids));
        var priorLinks = keys(before, SupplyRecord::getMpsLineId);
        // 上一步已同时核对制单、生产单和款号范围，释放时无需再限制可用数。
        if (!active) return childOwners(priorSources.values());
        // 生产单锁与外协共用，主键升序防止同一批订单反向持锁。
        var orderIds = keys(before, SupplyRecord::getOrderId);
        // 顺序与外协收货一致。锁后清除预读，再读库存额度和报工状态。
        for (Long id : orderIds) require(supplyRecords.lockOrder(id) != null);
        require(stockLines.lockProgress(ids).size() == ids.size());
        // 持锁后重读，等待期间变更的归属与状态不能沿用旧快照。
        var current = reports(ids, null, null, true);
        // 报工与真实生产行一一映射，前端不参与生产行归属计算。
        var sources = production(current, true);
        require(sources.keySet().equals(ids) && orderIds.equals(keys(current, SupplyRecord::getOrderId)));
        // 同单可以从同一报工拆出多个批号或库位，也可以从同一订单收多次报工。
        var byReport = usedReports(ids, doc.id);
        // 共用额度排除本单原来的占用，重复保存不会双扣。
        var byLine = usedProduction(sources.values(), doc.id);
        // 先校验整批总量，再回填任一行，避免部分更新。
        checkReceipts(rows, sources, current, byReport, byLine);
        // 生产单已按序锁定。制单行按编号去重，再复核来源和制单状态。
        var links = new TreeMap<Long, Long>();
        var reportsById = new HashMap<Long, SupplyRecord>();
        for (var report : current) {
            reportsById.put(report.id, report);
            if (report.mpsLineId == null) continue;
            var previous = links.put(report.mpsLineId, report.productionId);
            require(previous == null || previous.equals(report.productionId));
        }
        require(links.keySet().equals(priorLinks));
        // 以锁定后的实际配码数量核销，不能继续使用候选时的件数。
        var locked = new HashMap<Long, MpsLine>();
        links.forEach((line, production) -> locked.put(line, mps.executionLine(line, production, true)));
        for (var row : rows) {
            // 每一入库行都绑定其已核准的生产单明细。
            var source = sources.get(row.progressId);
            var report = reportsById.get(row.progressId);
            var mpsLineId = report.mpsLineId;
            if (mpsLineId != null) source.checkLocked(locked.get(mpsLineId));
            if (source.split()) StockService.check(source.line().childSkuId.equals(row.skuId),
                    "入库规格必须与子款制单配码一致，请重新选择报工");
            if ("save".equals(action)) row.mpsLineId = mpsLineId;
            else StockService.check(Objects.equals(row.mpsLineId, mpsLineId), "制单来源已变化，请重新保存并核对");
            if ("save".equals(action)) {
                // 按用户选定的报工关联生成款色码，不接受前端传值。
                row.styleId = report.styleId;
                row.po = source.order().getPo();
                row.color = source.color();
                row.size = source.size();
            } else {
                // 审核、过账不自动改写原单快照，要求重新保存核对。
                StockService.check(Objects.equals(row.styleId, report.styleId) && Objects.equals(row.po, source.order().getPo())
                        && Objects.equals(row.color, source.color()) && Objects.equals(row.size, source.size()),
                        "生产行资料已变化，请重新保存并核对款色尺码");
            }
        }
        if (!links.isEmpty()) checkMpsReceipts(rows, mpsRemaining(locked.values(), doc.id));
        return childOwners(sources.values());
    }

    /**
     * 同报工合并行数 -> 检查本次合格余量 -> 同生产行汇总，叠加其他自制和外协入库净占用。
     * @throws BusinessException 任一上限不足，拒绝整单且不泄露其他部门数量
     */
    static void checkReceipts(List<StockLine> rows, Map<Long, ReceiptSource> sources, List<SupplyRecord> reports,
                              Map<Long, BigDecimal> byReport, Map<Long, BigDecimal> byLine) {
        // 合格量按报工分开累计，避免同单拆行突破剩余额度。
        var demand = new HashMap<Long, BigDecimal>();
        // 不同报工共享同一生产行时须汇总后统一核验。
        var total = new HashMap<Long, BigDecimal>();
        for (var row : rows) {
            // 禁止用零数或负数抵消入库占用。
            StockService.check(row.quantity != null && row.quantity.signum() > 0, "入库数量必须大于零");
            // 每条报工都要校验，子件只累计制单配码的额度。
            demand.merge(row.progressId, row.quantity, BigDecimal::add);
            var source = sources.get(row.progressId);
            if (!source.split()) total.merge(source.order().getId(), row.quantity, BigDecimal::add);
        }
        for (var report : reports) {
            // 报工不可超出自身合格数，提示不列出其他来源的编号或数量。
            StockService.check(demand.get(report.id).compareTo(goodRemaining(report, byReport)) <= 0,
                    "同一报工合计入库数超出剩余合格数量，请核对已保存的入库单");
            // 整套或普通生产行仍是自制与外协订单共同的最终上限。
            if (sources.get(report.id).split()) continue;
            var row = sources.get(report.id).order();
            StockService.check(total.get(row.getId()).add(byLine.getOrDefault(row.getId(), BigDecimal.ZERO))
                    .compareTo(row.getQuantity()) <= 0, "同一生产明细合计超过剩余数量，请核对自制和外协入库占用");
        }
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
            if (!restrictCategory(k, q, false)) continue;
            if (materials.exists(scopes.query(q, type.scope, MaterialItemEntity::getDepartmentId))) {
                return type.accessory() ? "accessory" : "fabric";
            }
        }
        return null;
    }

    /** 根据受控库存入口选择专用物料分类 -> 未匹配分类拒绝选用 -> 返回可继续查询标志。 */
    private boolean restrictCategory(StockKind kind, LambdaQueryWrapper<MaterialItemEntity> query, boolean active) {
        // 普通物料单据保留原有历史分类口径。
        var ledger = kind.dedicatedLedger();
        if (ledger == null) return true;
        // 空集合不能传给条件构造器，否则会忽略分类条件。
        var ids = ledger.categoryIds(stockDictionary, stockCategories, active);
        if (ids.isEmpty()) return false;
        // 同时覆盖按码选料、导入和按主键复核。
        query.in(MaterialItemEntity::getCategoryId, ids);
        return true;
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
            if (!restrictCategory(k, q, active)) continue;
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
        if ("skuId".equals(field)) {
            if (ids == null) return Map.of();
            // 复用已授权的规格档案，装箱行另按真实所属款号核对，不能根据同名规格推算。
            var entries = skus.labels(ids).values();
            entries.forEach(sku -> rememberHead(k, "packingSkuItemId", sku.id(), sku.styleId()));
            return entries.stream().collect(Collectors.toMap(StockSkuCatalog.Entry::id, sku -> skuLabel(k, sku)));
        }
        if ("salesLineId".equals(field)) {
            if (ids == null) return Map.of();
            // 开放接口保持原标签契约，不为其建立单头索引。
            if (!adminReferences()) return sales.labels(ids);
            // 一次批量核对单头、客户及规格，不按行补查单头。
            var options = sales.historyOptions(ids);
            options.forEach(row -> rememberHead(k, "salesOrderId", row.id(), row.orderId()));
            return options.stream().collect(Collectors.toMap(row -> row.id(), row -> row.label()));
        }
        if ("mpsLineId".equals(field)) {
            if (ids == null) return Map.of();
            // 同一次历史核验同时提供可见制单号和真实主档键。
            var history = mps.historyLines(ids);
            history.forEach((line, head) -> rememberHead(k, "mpsId", line, head.id()));
            return history.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, entry -> entry.getValue().number()));
        }
        // ID 模式按需要的所有主键查询，关键词模式用于下拉框。
        boolean exact = ids != null;
        // 用完整标签反查时先按编码筛选，精确匹配交给导入契约。
        String term = StringUtils.trimToNull(keyword);
        String code = StringUtils.substringBefore(term, SEP);
        // 主键只作为关联索引，不得出现在标签中。
        Map<Long, String> out = new LinkedHashMap<>();
        switch (field) {
            case "styleId" -> {
                // 套装内隐藏款号不可作为独立库存商品，只有报工与批次的精确引用可回显。
                var q = Wrappers.lambdaQuery(ProductItemEntity.class)
                        .select(ProductItemEntity::getId, ProductItemEntity::getCode, ProductItemEntity::getName)
                        .in(exact, ProductItemEntity::getId, ids).isNull(ProductItemEntity::getOwnerSetId)
                        .eq(active, ProductItemEntity::getDisabledFlag, false)
                        .and(term != null, w -> w.like(ProductItemEntity::getCode, code).or().like(ProductItemEntity::getName, term))
                        .orderByDesc(ProductItemEntity::getId);
                // 来源范围使用原授权，不能用本人参与查看权限占用关联。
                fetch(styles, scopes.query(q, DataScopeTypeEnum.PRODUCT_ITEM, ProductItemEntity::getDepartmentId), exact)
                        .forEach(v -> out.put(v.getId(), v.getCode() + SEP + v.getName()));
                if (exact && (k == StockKind.selfin || k.lot()) && out.size() < ids.size()) {
                    // 缺失的款号还须有可追溯的子件配码，所属套装也须可见。
                    var missing = ids.stream().filter(id -> !out.containsKey(id)).toList();
                    skus.embeddedStyles(missing, active).forEach(v -> out.put(v.getId(), v.getCode() + SEP + v.getName()));
                }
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
                        .in(active, BasicWarehouseEntity::getType, WarehouseUsage.types(
                                "targetWarehouseId".equals(field) ? "transferin" : warehouseRule(k), null))
                        .and(term != null, w -> w.like(BasicWarehouseEntity::getCode, code).or().like(BasicWarehouseEntity::getName, term))
                        .orderByAsc(BasicWarehouseEntity::getCode, BasicWarehouseEntity::getId);
                fetch(warehouses, q, exact).forEach(v -> out.put(v.getId(), v.getCode() + SEP + v.getName()));
            }
            case "factoryId" -> {
                // 仅按已保存的工厂回查历史名称，不允许通过空主键扫描档案。
                if (ids == null) return Map.of();
                // 复用外协模块已有身份及批量标签核验。
                var heads = ids.stream().map(id -> {
                    // 只传关联键，不构造任何用于保存的外协单。
                    var head = new CooperationDocument();
                    head.factoryId = id;
                    return head;
                }).toList();
                cooperation.preload(CooperationKind.process, heads, List.of());
                for (var id : ids) {
                    // 缺少原档案不能仅凭主键显示。
                    var name = cooperation.label(CooperationKind.process, field, id);
                    if (name != null) out.put(id, name);
                }
            }
            case "sourceLineId" -> {
                // 原销售行可能承接配货，继续核验上一级来源。
                if (ids != null) return sourceLabels(k, ids);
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
            case "progressId" -> {
                // 只有报工、排产、生产行、款号仍可见时才回显报工编号。
                if (ids == null) return Map.of();
                var reports = reports(ids, null, null, false);
                var sources = production(reports, false);
                for (var report : reports) {
                    if (!sources.containsKey(report.id)) continue;
                    // 仅供同请求的详情标识不可换规格，写入时另查制单与真实配码。
                    remember("selfin.childSku", report.id, sources.get(report.id).split());
                    out.put(report.id, report.number);
                }
            }
            case "lotId" -> {
                // 历史批次可追溯，禁止用此分支无条件扫描所有仓库。
                if (ids != null) {
                    authorizedLots(k, candidates(k, ids, !active), active)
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

    /**
     * 配货跨仓匹配，核对源仓库位 -> 一次查询调入仓同名启用库位 -> 拒绝歧义并由调拨保存复查归属。
     * @param original 已授权配货单
     * @param rows 本次调拨的剩余行
     * @param target 调入仓库，调用方已锁定并复核查看和操作范围
     * @return 来源库位到目标库位的唯一映射，来源无库位则留空
     */
    Map<Long, Long> matchAllocationBins(StockDocument original, List<StockLine> rows, Long target) {
        // 不根据无权查看的库位推导目标。
        var ids = keys(rows, StockLine::getBinId);
        if (ids.isEmpty()) return Map.of();
        require(visible(StockKind.allocate, "binId") && visible(StockKind.transfer, "targetBinId")
                && rows.stream().allMatch(row -> canSeeDimension(StockKind.allocate, row, "binId")));
        // 锁定原仓下有效来源库位，调拨时不允许用旧名称猜测位置。
        var sources = locations.shareByIds(List.copyOf(ids));
        require(sources.size() == ids.size() && sources.stream().allMatch(b -> Boolean.TRUE.equals(b.getEnabled())
                && original.warehouseId.equals(b.getWarehouseId())));
        // 目标查询只接受已授权仓库及来源名称，复查时排除停用、改名和迁移。
        var candidates = locations.selectList(Wrappers.lambdaQuery(BasicLocationEntity.class)
                .select(BasicLocationEntity::getId, BasicLocationEntity::getName)
                .eq(BasicLocationEntity::getWarehouseId, target).eq(BasicLocationEntity::getEnabled, true)
                .in(BasicLocationEntity::getName, sources.stream().map(BasicLocationEntity::getName).distinct().toList()));
        // 相同名称匹配多条时要求显式选择目标库位。
        StockService.check(!candidates.isEmpty(), "调入仓没有同名库位，请指定目标库位");
        var matches = locations.shareByIds(candidates.stream().map(BasicLocationEntity::getId).sorted().toList());
        // 返回按来源主键定位的映射，不按显示顺序回写。
        var mapping = new LinkedHashMap<Long, Long>();
        for (var source : sources) {
            // 只允许唯一且启用的同名库位。
            var options = matches.stream().filter(b -> target.equals(b.getWarehouseId()) && Boolean.TRUE.equals(b.getEnabled())
                    && source.getName() != null && source.getName().equals(b.getName())).toList();
            StockService.check(options.size() == 1, "同名库位未唯一匹配，请指定目标库位");
            mapping.put(source.getId(), options.getFirst().getId());
        }
        return mapping;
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

    /**
     * 装箱展示核实已批量回查的款号与规格归属。
     * 执行流程为检查入口和原字段 -> 对照规格的所属款号 -> 核对同请求内款号可见性，不追加单行查询。
     * @param k 真实装箱来源业务
     * @param skuId 已授权的规格键
     * @param styleId 该行实际保存的款号键
     * @return 只有两者可见且所属关系一致时为真
     */
    public boolean packingItemVisible(StockKind k, Long skuId, Long styleId) {
        // 与 StockService.packingSources 的成品入库、其他入库及销售出库范围一致。
        if (!adminReferences() || skuId == null || styleId == null
                || k != StockKind.selfin && k != StockKind.otherin && k != StockKind.sale
                || !visible(k, "skuId") || !visible(k, "styleId")) return false;
        // 不为缓存缺失的记录补查，也不从其他单据类型借用档案。
        return styleId.toString().equals(cached(k.resource + ".packingSkuItemId", skuId))
                && cached(k.resource + ".styleId", styleId) instanceof Optional<?> name && name.isPresent();
    }

    /** 仅历史回显及类别分流使用请求内结果 -> 保存和状态变更始终重新查询。 */
    private static Object cached(String field, Long id) {
        // 进程内批处理不假定存在 Web 请求。
        var request = RequestContextHolder.getRequestAttributes();
        return request == null ? null : request.getAttribute(cacheKey(field, id), RequestAttributes.SCOPE_REQUEST);
    }

    /** 同一次来源查询已核准单头 -> 按库存业务、目标字段和原行键隔离，仅保存当前请求。 */
    private static void rememberHead(StockKind k, String key, Long lineId, Long headId) {
        // 不保存空来源，也不使用明细键代替主档。
        if (headId != null && adminReferences()) remember(k.resource + "." + key, lineId, headId.toString());
    }

    /**
     * 管理端详情完成逐行裁剪后，随可见的行键及名称补充所属单头。
     * 执行流程为核对入口 -> 逐项匹配本次授权行 -> 缺少标签或来源时省略该键。
     * @param k 当前库存类型
     * @param row 已通过明细组、字段和来源范围核验的展示行
     */
    static void displayHeads(StockKind k, Map<String, Object> row) {
        // 外部应用不能通过管理端的内部索引获取主档标识。
        if (!adminReferences()) return;
        // 仅处理现有三个明确的来源关系，行主键由服务端的库存投影生成。
        displayHead(k, row, "sourceLine", "sourceDocumentId");
        displayHead(k, row, "mpsLine", "mpsId");
        displayHead(k, row, "salesLine", "salesOrderId");
    }

    /** 按原行和可见名称查找同请求的单头 -> 不能定位时不反查、不生成空值。 */
    private static void displayHead(StockKind k, Map<String, Object> row, String source, String key) {
        // 未投影行键或标签意味着该项不能回显。
        if (!(row.get(source + "Id") instanceof String lineId)
                || !(row.get(source + "Name") instanceof String name) || StringUtils.isBlank(name)) return;
        // 单头与标签来自同一次批量读取，避免逐行重复往返。
        if (cached(k.resource + "." + key, Long.valueOf(lineId)) instanceof String headId) row.put(key, headId);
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

    /** 执行流程：核对加工厂身份 -> 核对外协入库及原加工单关联字段，缺一则禁止选用该批。 */
    private boolean factoryAllowed() {
        // 外协入库单本身不存工厂，必须追溯原加工单及原产出行。
        var receipt = CooperationKind.processin;
        var process = CooperationKind.process;
        // 原行可能带有生产来源，具体行的生产范围交给外协转单入口核对。
        return cooperation.visible(process, "factoryId") && granted(receipt.permission + "query")
                && see(receipt.resource, "status", "warehouseId", "sourceId", "lines", "sourceLineId", "styleId")
                && see(process.resource, "status", "number", "lines", "lineType", "styleId", "quantity");
    }

    /** 执行流程：限定外协类别及建档范围 -> 当前操作要求原单有效，历史只查权限 -> 按单头索引。 */
    private Map<Long, CooperationDocument> origins(CooperationKind kind, Set<Long> ids, boolean active) {
        if (ids.isEmpty()) return Map.of();
        // 仅提取原厂归属和来源定位所需字段，不接受人员关联扩大的只读范围。
        var query = Wrappers.lambdaQuery(CooperationDocument.class)
                .select(CooperationDocument::getId, CooperationDocument::getSourceId,
                        CooperationDocument::getWarehouseId, CooperationDocument::getFactoryId)
                .eq(CooperationDocument::getKind, kind.name()).in(CooperationDocument::getId, ids)
                .eq(active, CooperationDocument::getStatus, kind.posting ? "POSTED" : "APPROVED");
        // 明细继承当前获准的建档部门与创建人交集。
        return cooperationDocuments.selectList(scopes.query(query, kind.scope, CooperationDocument::getDepartmentId,
                CooperationDocument::getCreateBy)).stream().collect(Collectors.toMap(CooperationDocument::getId, Function.identity()));
    }

    /**
     * 执行流程：沿调拨原批逐层查找 -> 批量验证外协根批 -> 只将工厂归属传回已授权的子批。
     * @param approved 已按当前仓和款号授权的候选
     * @param active 写入要求原单持续有效，读取允许历史状态
     */
    private void attachFactories(Map<Long, AuthorizedLot> approved, boolean active) {
        if (approved.isEmpty()) return;
        // 一张单的多个调拨行可以引用同一原批，按主键去重，环路和断链都无法到达外协根批。
        var seen = new HashMap<Long, Lot>();
        for (var row : approved.values()) {
            row.lot.factoryId = null;
            seen.put(row.lot.id, row.lot);
        }
        if (!factoryAllowed()) return;
        // 只沿明确存储的调拨出库批次回溯，不按批号、款号或同色同码推断。
        var descendants = new HashMap<Long, List<Lot>>();
        var level = new HashMap<>(seen);
        while (!level.isEmpty()) {
            level.values().removeIf(lot -> !StockKind.transfer.name().equals(lot.originKind));
            if (level.isEmpty()) break;
            var parents = transferParents(level, active);
            var next = new HashMap<Long, Lot>();
            for (var edge : parents.entrySet()) {
                // 保留所有已复核的父子关系，遇到已展开的父批时无需再次查库。
                var parent = edge.getValue();
                descendants.computeIfAbsent(parent.id, ignored -> new ArrayList<>()).add(level.get(edge.getKey()));
                if (seen.putIfAbsent(parent.id, parent) == null) next.put(parent.id, parent);
            }
            level = next;
        }
        // 只有真实外协入库根批可设置工厂，其他入库、闭环调拨、跨权限断链均不返回。
        seen.values().removeIf(lot -> !CooperationKind.processin.name().equals(lot.originKind));
        if (seen.isEmpty()) return;
        rootFactories(seen, active);
        var queue = new ArrayDeque<>(seen.values());
        while (!queue.isEmpty()) {
            var parent = queue.remove();
            if (parent.factoryId == null) continue;
            for (var child : descendants.getOrDefault(parent.id, List.of())) {
                child.factoryId = parent.factoryId;
                queue.add(child);
            }
        }
    }

    /** 执行流程：校验调拨字段及操作范围 -> 逐单核对两仓 -> 按明细主键匹配原批和款色码。 */
    Map<Long, Lot> transferParents(Map<Long, Lot> level, boolean active) {
        // 调拨方无权查看原批或商品维度时，同样禁止从次品退厂反查。
        var k = StockKind.transfer;
        if (level.isEmpty() || !granted(k.permission + "query") || !see(k.resource, "status", "warehouseId",
                "targetWarehouseId", "lines", "lotId", "styleId", "po", "color", "size", "unit")) return Map.of();
        var ids = keys(List.copyOf(level.values()), lot -> lot.originId);
        if (ids.isEmpty()) return Map.of();
        // 同时校验原仓、调入仓和调拨单的建档范围。
        var query = Wrappers.lambdaQuery(StockDocument.class)
                .select(StockDocument::getId, StockDocument::getWarehouseId, StockDocument::getTargetWarehouseId)
                .eq(StockDocument::getKind, k.name()).in(StockDocument::getId, ids)
                .eq(active, StockDocument::getStatus, "POSTED");
        var heads = stockDocuments.selectList(scopes.query(query, k.scope, StockDocument::getDepartmentId,
                StockDocument::getCreateBy)).stream().filter(head -> canSeeWarehouse(head.warehouseId)
                        && canSeeWarehouse(head.targetWarehouseId) && !head.warehouseId.equals(head.targetWarehouseId))
                .collect(Collectors.toMap(StockDocument::getId, Function.identity()));
        if (heads.isEmpty()) return Map.of();
        // 调拨新批键就是调拨行键，来源批次仅取该行的 lotId。历史跨来源主键冲突按不可用处理。
        var rows = sourceRows(level.keySet(), heads.keySet());
        var candidates = lots.byIds(keys(rows, StockLine::getLotId), !active).stream().collect(Collectors.groupingBy(lot -> lot.id));
        var result = new HashMap<Long, Lot>();
        for (var row : rows) {
            var head = heads.get(row.documentId);
            var child = level.get(row.id);
            var parents = candidates.getOrDefault(row.lotId, List.of());
            if (parents.size() != 1 || !row.documentId.equals(child.originId)
                    || !head.targetWarehouseId.equals(child.warehouseId)) continue;
            // 调拨只允许修改仓、库位和批号。中途身份变化视为断链。
            var parent = parents.getFirst();
            if (parent.skuId != null && !see(k.resource, "skuId")) continue;
            if (head.warehouseId.equals(parent.warehouseId) && parent.styleId != null && parent.materialId == null
                    && parent.styleId.equals(child.styleId) && Objects.equals(parent.skuId, child.skuId) && Objects.equals(parent.po, child.po)
                    && Objects.equals(parent.color, child.color) && Objects.equals(parent.size, child.size)
                    && Objects.equals(parent.unit, child.unit)) result.put(child.id, parent);
        }
        return result;
    }

    /** 执行流程：按根批查已授权外协入库 -> 按原加工行复核生产来源 -> 仅在来源吻合时带出真实工厂。 */
    private void rootFactories(Map<Long, Lot> approved, boolean active) {
        // 根批必须直接来自外协成品入库，外购、自制或手工入库没有可据以退厂的原厂。
        var kind = CooperationKind.processin;
        var receipts = origins(kind, keys(List.copyOf(approved.values()), lot -> lot.originId), active);
        if (receipts.isEmpty()) return;
        // 来自历史入库的来源同样按原加工单授权，审核后不可更换原厂。
        var processes = origins(CooperationKind.process, keys(List.copyOf(receipts.values()), CooperationDocument::getSourceId), active);
        if (processes.isEmpty()) return;
        // 只有已授权的入库行才能反查原生产行，不直接拼接未授权来源标签。
        var details = cooperationLines.selectList(Wrappers.lambdaQuery(CooperationLine.class)
                .select(CooperationLine::getId, CooperationLine::getDocumentId, CooperationLine::getSourceLineId,
                        CooperationLine::getStyleId, CooperationLine::getSkuId)
                .in(CooperationLine::getId, approved.keySet()).in(CooperationLine::getDocumentId, receipts.keySet())
                .eq(CooperationLine::getLineType, "OUTPUT"));
        // 多厂同款入库一起回显时，原加工行也必须属于该入库单声明的加工单。
        var lineIds = keys(details, CooperationLine::getSourceLineId);
        if (lineIds.isEmpty()) return;
        var outputs = cooperationLines.selectList(Wrappers.lambdaQuery(CooperationLine.class)
                .select(CooperationLine::getId, CooperationLine::getDocumentId, CooperationLine::getStyleId)
                .in(CooperationLine::getId, lineIds).in(CooperationLine::getDocumentId, processes.keySet())
                .eq(CooperationLine::getLineType, "OUTPUT")).stream()
                .collect(Collectors.toMap(CooperationLine::getId, Function.identity()));
        // 批量复用外协两级来源检查，避免每行重读原单与生产行。
        allocation.preload(kind, List.copyOf(receipts.values()), details);
        for (var line : details) {
            // 入库所属仓、真实款号和原始工厂缺一不可。
            var lot = approved.get(line.id);
            var receipt = receipts.get(line.documentId);
            var process = processes.get(receipt.sourceId);
            var output = outputs.get(line.sourceLineId);
            // 失去间接生产行权限时同样不可选用或回显该批次。
            if (process != null && output != null && process.id.equals(output.documentId)
                    && Objects.equals(output.styleId, line.styleId) && line.documentId.equals(lot.originId)
                    && lot.warehouseId.equals(receipt.warehouseId)
                    && Objects.equals(lot.styleId, line.styleId) && Objects.equals(lot.skuId, line.skuId) && allocation.label(kind, "sourceLineId", line.sourceLineId) != null) {
                lot.factoryId = process.factoryId;
            }
        }
    }

    /** 标签仍是库存字段的投影，不能用 SKU 文本绕开台账单列授权。 */
    String skuLabel(StockKind k, StockSkuCatalog.Entry sku) {
        if (!k.lot()) return sku.label();
        return new StockSkuCatalog.Entry(sku.id(), sku.styleId(),
                see("stockFinished", "brandName") ? sku.brandName() : null,
                see("stockFinished", "subItemCode") ? sku.subItemCode() : null,
                see("stockFinished", "subItemName") ? sku.subItemName() : null,
                sku.color(), sku.size()).label();
    }

    /** 原批次与经授权的档案标签，仅限服务内部传递。 */
    private record AuthorizedLot(Lot lot, String label, String skuName) {}

    /**
     * 按专用来源单分组 -> 校验来源字段、单据范围与两仓可见性 -> 保留有权批次。
     * 专用台账仅接受本类别入库、调拨生成的批次。
     * @param ledger 当前工具或易耗品台账
     * @param rows 候选批次，来源类别只取数据库查询结果
     * @return 允许参与选批、投影、汇总与流水查询的批次
     */
    List<Lot> dedicatedSources(StockReportKind ledger, List<Lot> rows) {
        // 本类入库单与调拨单是专用库存的两种直接建批来源。
        var permitted = new HashSet<Long>();
        var hidden = new HashMap<String, Set<String>>();
        // 跨类别物料变更不能令易耗品专属批次自动成为工具批次。
        var kinds = List.of(StockKind.toolin, StockKind.consumein, StockKind.tooltransfer, StockKind.consumetransfer);
        for (var origin : kinds) {
            if (origin.dedicatedLedger() != ledger || !granted(origin.permission + "query")
                    || !see(origin.resource, "warehouseId", "lines", "materialId", "batch", "quantity")
                    || origin.warehouseTransfer() && !see(origin.resource, "targetWarehouseId")) continue;
            // 归属键只取本批次在源单上的原始记录，防止同仓其他部门的批次串入。
            var ids = rows.stream().filter(lot -> origin.name().equals(lot.originKind))
                    .map(lot -> lot.originId).filter(Objects::nonNull).collect(Collectors.toSet());
            if (ids.isEmpty()) continue;
            // 建批时调入货位来自目标列。仅隐藏未授权的来源维度，不改仓库和核量所用的原始值。
            var denied = new HashSet<String>();
            for (var field : List.of("color", "spec", "unit")) if (!see(origin.resource, field)) denied.add(field);
            if (!see(origin.resource, origin.warehouseTransfer() ? "targetBinId" : "binId")) denied.add("binId");
            hidden.put(origin.name(), Set.copyOf(denied));
            // 历史记录可以读取已冲销的批次，活动状态另由 StockLots 的源表投影约束。
            var query = Wrappers.lambdaQuery(StockDocument.class)
                    .select(StockDocument::getId, StockDocument::getWarehouseId, StockDocument::getTargetWarehouseId)
                    .eq(StockDocument::getKind, origin.name()).in(StockDocument::getId, ids);
            // 只有两侧仓库都能访问的调拨批次才参与后续汇总。
            stockDocuments.selectList(scopes.query(query, origin.scope, StockDocument::getDepartmentId, StockDocument::getCreateBy))
                    .stream().filter(doc -> canSeeWarehouse(doc.warehouseId)
                            && (!origin.warehouseTransfer() || canSeeWarehouse(doc.targetWarehouseId)))
                    .map(StockDocument::getId).forEach(permitted::add);
        }
        // 专用来源缺少有效归属则直接舍弃，普通物料不随档案分类改动而转账。
        var accepted = rows.stream().filter(lot -> lot.dedicatedLedger() == ledger
                && permitted.contains(lot.originId)).toList();
        for (var lot : accepted) lot.hiddenSourceFields = hidden.get(lot.originKind);
        return accepted;
    }

    /** 以服务端确定的单据类别选择台账，不允许客户端跨台账指定批次。 */
    private List<Lot> candidates(StockKind kind, Collection<Long> ids, boolean history) {
        var ledger = kind.dedicatedLedger();
        return ledger == null ? lots.byIds(ids, history) : lots.dedicated(ledger, null, ids, history);
    }

    /** 批次的真实商品及所在仓 -> 按分类批量验权 -> 仅保留可见且类别相符的行。 */
    private Map<Long, AuthorizedLot> authorizedLots(StockKind k, List<Lot> rows, boolean active) {
        if (rows.isEmpty()) return Map.of();
        // 不能用批次主键绕过专用单据来源范围。
        if (k.dedicatedLedger() != null) {
            rows = dedicatedSources(k.dedicatedLedger(), rows);
            for (var lot : rows) remember(k.resource + ".hiddenSource", lot.id, lot.hiddenSourceFields);
        }
        boolean finished = ledger(k, true);
        boolean material = ledger(k, false);
        // 按库内实际类别判权，不能用提交的款号或物料覆盖批次来源。
        var candidates = rows.stream().filter(v -> (v.styleId != null) != (v.materialId != null))
                .filter(v -> v.styleId != null ? finished : material)
                .filter(v -> k.dedicatedLedger() == v.dedicatedLedger())
                .filter(v -> canSeeWarehouse(v.warehouseId) && StringUtils.isNotBlank(v.batch)).toList();
        var styleLabels = lookup(k, "styleId", keys(candidates, v -> v.styleId), null, active);
        var materialLabels = lookup(k, "materialId", keys(candidates, v -> v.materialId), null, active);
        var skuIds = keys(candidates, v -> v.skuId);
        var catalog = !skuIds.isEmpty() && visible(k, "skuId") ? skus.labels(skuIds) : Map.<Long, StockSkuCatalog.Entry>of();
        Map<Long, AuthorizedLot> accepted = new LinkedHashMap<>();
        for (var lot : candidates) {
            String label = lot.styleId != null ? styleLabels.get(lot.styleId) : materialLabels.get(lot.materialId);
            if (label == null) continue;
            var sku = lot.skuId == null ? null : catalog.get(lot.skuId);
            if (lot.skuId != null && (sku == null || !Objects.equals(sku.styleId(), lot.styleId))) continue;
            accepted.put(lot.id, new AuthorizedLot(lot, label, sku == null ? null : skuLabel(k, sku)));
        }
        if (k == StockKind.factoryreject) {
            // 所有读取和回显路径都要验证原外协入库、加工单和生产行的授权。
            rows.stream().collect(Collectors.groupingBy(lot -> lot.id, Collectors.counting())).forEach((id, count) -> {
                if (count > 1) accepted.remove(id);
            });
            attachFactories(accepted, active);
            accepted.values().removeIf(row -> row.lot.factoryId == null);
        }
        return accepted;
    }

    /** 取历史单据和行的实际引用 -> 批量加载标签和批次 -> 不向外返回无权来源。 */
    public void preload(StockKind k, List<StockDocument> heads, List<StockLine> lines) {
        if (RequestContextHolder.getRequestAttributes() == null) return;
        preload(k, "warehouseId", keys(heads, StockDocument::getWarehouseId));
        preload(k, "targetWarehouseId", keys(heads, StockDocument::getTargetWarehouseId));
        preload(k, "customerId", keys(heads, StockDocument::getCustomerId));
        preload(k, "factoryId", keys(heads, StockDocument::getFactoryId));
        preload(k, "sourceLineId", keys(lines, StockLine::getSourceLineId));
        preload(k, "styleId", keys(lines, StockLine::getStyleId));
        preload(k, "skuId", keys(lines, StockLine::getSkuId));
        preload(k, "salesLineId", keys(lines, StockLine::getSalesLineId));
        preloadReceipts(k, keys(lines, StockLine::getProgressId), keys(lines, StockLine::getMpsLineId));
        preload(k, "materialId", keys(lines, StockLine::getMaterialId));
        preload(k, "binId", keys(lines, StockLine::getBinId));
        preload(k, "targetBinId", keys(lines, StockLine::getTargetBinId));
        // 来源行权限独立于单据是否展示批次列，缺少批次字段查看权不能跳过来源校验。
        var ids = keys(lines, StockLine::getLotId);
        if (ids.isEmpty()) return;
        var allowed = authorizedLots(k, candidates(k, ids, true), false);
        for (Long id : ids) {
            var result = allowed.get(id);
            remember(k.resource + ".allowedLot", id, result != null);
            remember(k.resource + ".lotId", id, Optional.ofNullable(result == null ? null : result.lot.batch));
        }
    }

    /** 自制入库的报工和原行可能引用相同制单。两列均获授权才合并历史查询，其他入口保持原逻辑。 */
    private void preloadReceipts(StockKind k, Set<Long> progress, Set<Long> lineIds) {
        if (k != StockKind.selfin || progress.isEmpty() || lineIds.isEmpty()
                || !visible(k, "progressId") || !visible(k, "mpsLineId")) {
            preload(k, "progressId", progress);
            preload(k, "mpsLineId", lineIds);
            return;
        }
        var reports = reports(progress, null, null, false);
        var all = new HashSet<>(lineIds);
        all.addAll(keys(reports, SupplyRecord::getMpsLineId));
        var history = mps.historyLines(all);
        // 合并报工和库存配码查询时只索引当前入库行实际引用的有权制单。
        history.forEach((id, head) -> {
            if (lineIds.contains(id)) rememberHead(k, "mpsId", id, head.id());
        });
        var sources = production(reports, false, history);
        Map<Long, String> labels = new HashMap<>();
        for (var report : reports) {
            var source = sources.get(report.id);
            if (source == null) continue;
            remember("selfin.childSku", report.id, source.split());
            labels.put(report.id, report.number);
        }
        progress.forEach(id -> remember(k.resource + ".progressId", id, Optional.ofNullable(labels.get(id))));
        lineIds.forEach(id -> remember(k.resource + ".mpsLineId", id,
                Optional.ofNullable(history.get(id)).map(MpsService.Source::number)));
    }

    /**
     * 管理端预约列表核对仓库来源。
     * 执行流程为限定配货或成品入库 -> 检查原单仓库列和档案权 -> 批量回查查看范围内的仓库。
     * @param kind 预约对应的库存业务
     * @param ids 已通过预约记录及字段授权的仓库主键
     * @return 可见仓库键和标签，无法核实时省略
     */
    public Map<Long, String> transportWarehouseLabels(StockKind kind, Set<Long> ids) {
        // 预约不能借用其他业务入口的仓库字段权。
        if (!adminReferences() || ids.isEmpty() || kind != StockKind.allocate && kind != StockKind.selfin
                || !visible(kind, "warehouseId")) return Map.of();
        // 历史回显保留停用档案，查询条件仍限制仓库范围。
        return lookup(kind, "warehouseId", ids, null, false);
    }

    /**
     * 管理端预约明细按实际成品批次定位款号和规格。
     * 执行流程为核对配货仓库和列权限 -> 排除重复键及异仓批次 -> 批量复核档案和制单 -> 返回可见主键。
     * @param warehouseId 预约原单已授权的仓库
     * @param ids 同一预约单中已授权的批次主键
     * @return 以批次主键索引的款号及规格主键，缺少授权或身份不明时不回显
     */
    public Map<Long, Map<String, String>> transportLotReferences(Long warehouseId, Set<Long> ids) {
        // 预约成品批次只使用配货对应的台账和来源权限。
        var k = StockKind.allocate;
        if (!adminReferences() || ids.isEmpty() || !visible(k, "warehouseId") || !visible(k, "lotId")
                || !visible(k, "styleId") || !canSeeWarehouse(warehouseId)) return Map.of();
        // 先按全部来源统计同键冲突，不能因先筛仓或款号而错误接受不唯一的批次。
        var rows = candidates(k, ids, true);
        var counts = rows.stream().collect(Collectors.groupingBy(lot -> lot.id, Collectors.counting()));
        // 仅接受预约仓内唯一、确有成品款号且通过台账、档案、规格权限的批次。
        var approved = authorizedLots(k, rows.stream().filter(lot -> ids.contains(lot.id) && counts.get(lot.id) == 1L
                && warehouseId.equals(lot.warehouseId) && lot.styleId != null && lot.materialId == null).toList(), false);
        // 与配货选批一致，有制单的批次不能绕过配码所属制单的查看范围。
        var linked = keys(approved.values().stream().map(AuthorizedLot::lot).toList(), lot -> lot.mpsLineId);
        var heads = !linked.isEmpty() && visible(k, "mpsLineId")
                ? mps.historyLines(linked) : Map.<Long, MpsService.Source>of();
        // 只向预约业务传递已核验的档案标识，不附带仓库以外的业务信息。
        var result = new HashMap<Long, Map<String, String>>();
        for (var candidate : approved.values()) {
            // 旧批次可能没有规格键，不按款色码或标签推算。
            var lot = candidate.lot();
            if (StringUtils.isBlank(candidate.label()) || lot.mpsLineId != null && !heads.containsKey(lot.mpsLineId)) continue;
            // 只复用同仓且唯一的授权批号，预约原有的逐行来源检查仍会独立核验字段权限。
            remember(k.resource + ".lotId", lot.id, Optional.of(lot.batch));
            // 已核准的规格名称和键必须来自同一款号。
            result.put(lot.id, lot.skuId == null || StringUtils.isBlank(candidate.skuName())
                    ? Map.of("itemId", lot.styleId.toString())
                    : Map.of("itemId", lot.styleId.toString(), "skuId", lot.skuId.toString()));
        }
        return result;
    }

    /** 财务引用销售批次 -> 按原销售来源校验，避免借用调拨的类别权限。 */
    public boolean canSeeLot(Long id) {
        // 对账和费用以销售行所属库存为准。
        return canSeeLot(StockKind.sale, id);
    }

    /** 仅核对来源授权 -> 已冲销的批次用于历史展示 -> 不放宽本单字段权限。 */
    public boolean canSeeLot(StockKind k, Long id) {
        if (id == null) return false;
        if (cached(k.resource + ".allowedLot", id) instanceof Boolean allowed) return allowed;
        // 使用调用方类别，避免调拨专属类别权限影响非调拨业务。
        return authorizedLots(k, candidates(k, Set.of(id), true), false).containsKey(id);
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

    /** 读取已过来源授权的报工标记，仅作规格编辑提示。 */
    boolean pinnedSku(Long progressId) {
        return progressId != null && Boolean.TRUE.equals(cached("selfin.childSku", progressId));
    }

    /** 行投影和下拉共用来源字段校验 -> 防止在单据回显中绕开台账和档案字段。 */
    public boolean canSeeDimension(StockKind k, StockLine row, String field) {
        // 按该行的真实建批单再次裁剪，不允许借用同类其他来源的字段权限。
        if (k.dedicatedLedger() != null && k.lot() && Set.of("color", "spec", "unit", "binId").contains(field)) {
            if (!(cached(k.resource + ".hiddenSource", row.lotId) instanceof Set<?> hidden) || hidden.contains(field)) return false;
        }
        if (k == StockKind.transfer && ("targetColor".equals(field) || "targetSpec".equals(field))) {
            // 目标色规不能借新列泄露原批次受限的档案维度。
            return row.materialId != null && dimension(k, null, row.materialId, "targetColor".equals(field) ? "color" : "spec");
        }
        if ("materialBarcode".equals(field)) {
            if (k != StockKind.safety || row.materialId == null || !see(k.resource, "materialId", "color", "spec")) return false;
            var type = materialType(k, row.materialId);
            return type != null && see(MaterialArchive.of("accessory".equals(type)).resource, "barcodes", "colors", "specifications");
        }
        // 直接销售无上游配货。客户退货通过本次请求预载的销售行标记复核间接配货字段。
        if (row.sourceLineId != null && !sourceDimension(k,
                Boolean.TRUE.equals(cached("allocatedSale", row.sourceLineId)), field)) return false;
        return dimension(k, row.styleId, row.materialId, field);
    }

    /** 执行流程：过滤非继承列 -> 核对直接上游 -> 若来源销售行带配货则复查配货维度权限。 */
    private boolean sourceDimension(StockKind k, boolean allocatedSale, String field) {
        if (!Set.of("po", "color", "size", "unit", "binId", "skuId", "mpsLineId").contains(field)) return true;
        // 只对真实来源字段附加校验，客户退货量是本单独立录入的业务值。
        if ("skuId".equals(field) && (k.source() == null || !see(k.source().resource, "color", "size")
                || allocatedSale && !see(StockKind.allocate.resource, "color", "size"))) return false;
        return k.source() != null && see(k.source().resource, field)
                && (!allocatedSale || see(StockKind.allocate.resource, field));
    }

    /** 当前批次的商品分类 -> 当前单据字段 -> 台账对应字段 -> 档案的来源列。 */
    private boolean dimension(StockKind k, Long style, Long material, String field) {
        if (!Set.of("po", "size", "color", "spec", "unit", "binId", "balance", "available",
                "bookQuantity", "difference").contains(field)) return true;
        boolean finished = style != null;
        if (!see(k.resource, finished ? "styleId" : "materialId")) return false;
        if (k == StockKind.factoryreject && Set.of("po", "color", "size", "binId").contains(field)
                && (!see(CooperationKind.processin.resource, field)
                || !"binId".equals(field) && !see(CooperationKind.process.resource, field))) return false;
        if (k == StockKind.selfin && Set.of("po", "size", "color").contains(field)
                && !see("productionOrderLine", "size".equals(field) ? "sizeName" : field)) return false;
        if (k.lot()) {
            String key = switch (field) {
                case "binId" -> finished ? "binName" : "binId";
                case "bookQuantity", "difference" -> "balance";
                default -> field;
            };
            // 账面、差异等不能通过计算列反推台账实存。
            if (!finished && ("po".equals(key) || "size".equals(key))) return false;
            if (!see(finished ? "stockFinished" : SupplyKind.Inbound.resource, key)) return false;
            // 盘点差异及账面数按专用台账实存字段复核。
            if (k.dedicatedLedger() != null && !see(k.dedicatedLedger().resource, "binId".equals(key) ? "binName" : key)) return false;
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

    /**
     * 执行流程：按可用仓与原厂核准候选 -> 按授权条码定位规格 -> 在已裁剪批次中精确匹配款色码。
     * @param k 具备选批入口的单据类型
     * @param lookup 必须指定仓库和完整条码，可再按批号缩小范围
     * @return 匹配规格的候选，不能据此推断无权批次或自动取价
     */
    List<Map<String, Object>> barcodeLots(StockKind k, Lookup lookup) {
        require(visible(k, "lotId") && k.columns.contains("lotId") && visible(k, "styleId")
                && visible(k, "color") && visible(k, "size") && see("stockFinished", "color", "size"));
        require(lookup.warehouseId() != null && StringUtils.isNotBlank(lookup.barcode()));
        // 次品退厂仍要求转单权限和唯一原厂，不能通过条码入口省略。
        if (k == StockKind.factoryreject) {
            require(granted(k.permission + "transfer") && visible(k, "factoryId") && lookup.parent() != null);
        }
        // 先核验授权及已审条码，再确认旧批次有限的维度能唯一定位规格。禁止按用户可见品牌推断历史归属。
        var barcode = lookup.barcode().strip();
        var variants = customerPrices.queryBarcode(barcode);
        // 取价目录排除内建款。对子件只允许匹配当前仓获授权的制单批次，禁止回推旧批次。
        var sku = variants.isEmpty() ? null : variants.getFirst();
        StockService.check(sku == null || variants.size() == 1 && sku.getItemId() != null
                        && StringUtils.isNotBlank(sku.getColorName()) && StringUtils.isNotBlank(sku.getSizeName()),
                "该条码无法唯一对应库存规格，请改用完整批次标签选择");
        boolean legacy = sku != null && stockLines.uniqueVariant(sku.getItemId(), sku.getColorName(), sku.getSizeName(), barcode);
        Long scanned = skus.scan(barcode);
        if (sku == null && (scanned == null || !visible(k, "mpsLineId") || !visible(k, "skuId"))) return List.of();
        StockService.check(scanned != null, "该条码无法唯一对应库存规格，请改用完整批次标签选择");
        if ((k == StockKind.allocate || k == StockKind.sale) && lookup.parent() != null
                && !lookup.parent().equals(scanned)) return List.of();
        // 先对符合授权的全部批次应用条码条件，再截断候选；避免百行之后的匹配批次无法进入选项。
        var factory = k == StockKind.factoryreject ? lookup.parent() : null;
        var keyword = StringUtils.trimToNull(lookup.keyword());
        return visibleLots(k, lookup.warehouseId(), factory).stream()
                .filter(row -> sku == null ? row.get("mpsLineId") != null && scanned.toString().equals(row.get("skuId"))
                        : matchesScan(row, scanned, legacy, sku.getItemId(), sku.getColorName(), sku.getSizeName()))
                .filter(row -> matches(row.get("label").toString(), keyword)).limit(OPTION_LIMIT).toList();
    }

    /** 已分账批次只比规格主键，旧批次才使用全历史唯一的款色码。 */
    static boolean matchesScan(Map<String, Object> row, Long scanned, boolean unique, Long style, String color, String size) {
        if (row.get("skuId") != null) return scanned.toString().equals(row.get("skuId"));
        return unique && style.toString().equals(row.get("styleId"))
                && color.equals(row.get("color")) && size.equals(row.get("size"));
    }

    /** 同一工作簿中，批号和条码查询复用按原厂、仓库、商品与来源权限裁剪后的候选。 */
    List<Map<String, Object>> visibleLots(StockKind k, Long warehouseId, Long factoryId) {
        // 同一工作簿可引用数百个批号，每仓只构造一次候选集。
        // 将管理端批次展示与开放接口的原投影分开，防止同请求切换身份时串用。
        boolean displayMps = adminReferences();
        String key = k.resource + ".lotOptions." + factoryId + "." + displayMps;
        LotOptions options;
        if (cached(key, warehouseId) instanceof LotOptions hit) {
            options = hit;
        } else {
            // 库存选批和按条件建盘允许管理端展示有权制单主档。
            options = new LotOptions(buildOptions(k, warehouseId, factoryId, null, displayMps));
            remember(key, warehouseId, options);
        }
        return options.rows;
    }

    /** 仅查已核准仓库 -> 校验来源档案 -> 先裁剪标签和字段再匹配关键词，精确批号优先。 */
    private List<Map<String, Object>> lotOptions(StockKind k, Long warehouseId, String keyword, Long factoryId, Long skuId) {
        String text = StringUtils.trimToNull(keyword);
        var rows = visibleLots(k, warehouseId, factoryId).stream()
                .filter(row -> skuId == null || skuId.toString().equals(row.get("skuId"))).filter(row -> matches(row.get("label").toString(), text));
        if (text != null) {
            // 扫码按原文区分大小写，即使模糊匹配命中上百条也优先保留精确批号。
            rows = rows.sorted(Comparator.comparing(row -> !text.equals(row.get("lotName"))
                    && !text.equals(row.get("label"))));
        }
        return rows.limit(OPTION_LIMIT).toList();
    }

    /** 锁仓后为销售自动配货重读完整授权批次，不复用下拉缓存或截断到搜索上限。 */
    public List<Map<String, Object>> allocationLots(Long warehouseId) {
        require(warehouseId != null && visible(StockKind.allocate, "lotId"));
        lockFinishedWarehouse(warehouseId);
        // 自动配货只保留原操作所需的候选字段。
        return buildOptions(StockKind.allocate, warehouseId, null, null, false);
    }

    /** 生产订单成品预留与配货都要求在用的成品仓，并复核查询和操作范围。 */
    void lockFinishedWarehouse(Long warehouseId) {
        var warehouse = lockWarehouses(List.of(warehouseId), true, false).getFirst();
        WarehouseUsage.check(warehouse.getType(), StockKind.allocate.name(), "finished");
    }

    /** 制单样衣共用其他出库选仓，按真实仓库操作范围过滤。 */
    public Map<Long, String> sampleWarehouses(String keyword, Long selectedId) {
        require(visible(StockKind.otherout, "warehouseId"));
        return lookup(StockKind.otherout, "warehouseId", selectedId == null ? null : Set.of(selectedId), keyword, true);
    }

    /**
     * 制单样衣来源只接受成品批次。先核仓库、台账、SKU 和制单范围，再核实际配码身份。
     * @param warehouseId 选批仓库，按历史批次键查询时可以省略
     * @param selected 已指定的批次键；为空集合必须返回空
     * @param active 选批时限定启用档案和操作仓库，历史追溯允许已停用来源
     * @return 以原成品批次行键为索引的可见资料
     */
    public Map<Long, MpsSampleVO.Lot> sampleLots(Long warehouseId, Set<Long> selected, boolean active) {
        var kind = StockKind.otherout;
        require(ledger(kind, true) && List.of("warehouseId", "lotId", "mpsLineId", "skuId", "styleId", "color", "size")
                .stream().allMatch(field -> visible(kind, field)) && mps.authorized("itemId")
                && mps.authorized("color") && mps.authorized("sizeName"));
        if (selected != null && selected.isEmpty()) return Map.of();
        if (active) require(warehouseId != null && sampleWarehouses(null, warehouseId).containsKey(warehouseId)
                && see(kind.resource, "available", "quantity") && see("stockFinished", "available"));
        require(selected != null || active);
        var candidates = selected == null ? lots.list(Set.of(warehouseId), false) : lots.byIds(selected, !active);
        var finished = candidates.stream().filter(lot -> lot.mpsLineId != null && lot.styleId != null && lot.skuId != null
                && (warehouseId == null || warehouseId.equals(lot.warehouseId)) && StringUtils.isNotBlank(lot.color)
                && StringUtils.isNotBlank(lot.size)).toList();
        var allowed = authorizedLots(kind, finished, active);
        if (allowed.isEmpty()) return Map.of();
        var rows = allowed.values().stream().map(AuthorizedLot::lot).toList();
        var heads = mps.historyLines(keys(rows, lot -> lot.mpsLineId));
        if (heads.isEmpty()) return Map.of();
        // 已有实物可来自已结案制单，不以制单仍可生产为条件。
        var lines = stockLines.progressMps(heads.keySet(), false).stream().collect(Collectors.toMap(MpsLine::getId, v -> v));
        var ids = keys(rows, lot -> lot.skuId);
        var entries = active ? skus.sampleLabels(ids) : skus.labels(ids);
        var stores = lookup(kind, "warehouseId", keys(rows, lot -> lot.warehouseId), null, active);
        var binNames = visible(kind, "binId") ? bins(keys(rows, lot -> lot.binId), warehouseId, null, active)
                : Map.<Long, String>of();
        var result = new LinkedHashMap<Long, MpsSampleVO.Lot>();
        for (var lot : rows) {
            var line = lines.get(lot.mpsLineId);
            var sku = entries.get(lot.skuId);
            if (sku == null || !sku.matches(lot.styleId, lot.color, lot.size) || !sampleVariant(line, lot)
                    || !stores.containsKey(lot.warehouseId)) continue;
            if (lot.binId != null && (!binNames.containsKey(lot.binId) || !see("stockFinished", "binName"))) continue;
            if (lot.po != null && (!see(kind.resource, "po") || !see("stockFinished", "po"))) continue;
            var item = allowed.get(lot.id);
            var head = heads.get(lot.mpsLineId);
            if (StringUtils.isBlank(item.skuName()) || !head.id().equals(line.orderId)) continue;
            var label = String.join(SEP, lot.batch, head.number(), item.label(), item.skuName());
            result.put(lot.id, new MpsSampleVO.Lot(lot.id, label, lot.batch, lot.mpsLineId, head.number(), lot.styleId,
                    item.label(), lot.skuId, item.skuName(), lot.binId, lot.binId == null ? null : binNames.get(lot.binId), lot.color, lot.size,
                    lot.po, active ? lot.available : null, lot.warehouseId, stores.get(lot.warehouseId)));
        }
        return result;
    }

    /** 成品与制单须同一款色码，拆套时还须核对已冻结的子款规格。 */
    static boolean sampleVariant(MpsLine line, Lot lot) {
        return line != null && Objects.equals(line.id, lot.mpsLineId) && Objects.equals(line.itemId, lot.styleId)
                && Objects.equals(line.color, lot.color) && Objects.equals(line.sizeName, lot.size)
                && (line.setItemId == null || line.childSkuId != null && line.childSkuId.equals(lot.skuId));
    }

    /** 样衣归还继承借出时的配码行，库存单不得自行增加此来源。 */
    private Map<Long, Long> sampleOwners(StockKind kind, StockDocument doc, List<StockLine> rows) {
        if (kind != StockKind.otherin) return Map.of();
        if (doc.mpsSampleId == null) {
            require(rows.stream().noneMatch(row -> row.mpsLineId != null));
            return Map.of();
        }
        require(rows.size() == 1 && visible(kind, "mpsLineId"));
        var row = rows.getFirst();
        require(row.mpsLineId != null && row.skuId != null && mps.historyLines(Set.of(row.mpsLineId)).containsKey(row.mpsLineId));
        var source = stockLines.progressMps(Set.of(row.mpsLineId), false);
        require(source.size() == 1);
        var line = source.getFirst();
        require(Objects.equals(line.itemId, row.styleId) && Objects.equals(line.color, row.color)
                && Objects.equals(line.sizeName, row.size));
        if (line.setItemId == null) return Map.of();
        require(row.skuId.equals(line.childSkuId));
        return Map.of(row.skuId, line.setItemId);
    }

    /** 读取已核验的入库条码批次 -> 按实际仓库和类别、物料、字段权限构造选项。 */
    List<Map<String, Object>> inboundOptions(StockKind kind, Long warehouseId, Set<Long> ids) {
        // 复用原选批逻辑，不按批号模糊搜索。
        return buildOptions(kind, warehouseId, null, ids, false);
    }

    /** 取框单行键 -> 逐个校验仓库和商品权限 -> 禁止只返回局部可见的框内容。 */
    List<Map<String, Object>> frameOptions(StockKind kind, Long warehouseId, Set<Long> ids) {
        require(!ids.isEmpty());
        // 批次只查本框，避免通用下拉的关键词和条数限制截断结果。
        var options = buildOptions(kind, warehouseId, null, ids, false);
        require(options.size() == ids.size() && options.stream().allMatch(row -> "accessory".equals(row.get("materialType"))));
        return options;
    }

    /** 选择库存作业 -> 框内只能是辅料，复用现有固定辅料仓集合。 */
    private static String warehouseRule(StockKind kind) {
        // 专用单据按物理收发方向复用仓库用途规则，调入仓另按 transferin 校验。
        return switch (kind) {
            case toolin, consumein, frame -> WarehouseUsage.accessoryin.name();
            case toolout, consumeout -> WarehouseUsage.otherout.name();
            case tooltransfer, consumetransfer -> WarehouseUsage.transfer.name();
            case toolcount, consumecount -> WarehouseUsage.count.name();
            default -> kind.name();
        };
    }

    /**
     * 原单已在操作范围核准，按原始调出批或实际调入批限定候选。单号和版本只在本次管理端查批时返回。
     * @param head 已过账的调拨单
     * @param rows 已整单核对来源权限的调拨行
     * @param inbound 取调入新批时为真
     * @return 再次通过当前仓、类别、档案和台账字段授权的选择项
     */
    List<Map<String, Object>> transferOptions(StockDocument head, List<StockLine> rows, boolean inbound) {
        require(adminReferences());
        var ids = keys(rows, inbound ? StockLine::getId : StockLine::getLotId);
        if (ids.isEmpty()) return List.of();
        var matched = transferCandidates(head, rows, inbound, lots.byIds(ids, false));
        if (matched.isEmpty()) return List.of();
        var warehouseId = inbound ? head.targetWarehouseId : head.warehouseId;
        var options = buildOptions(StockKind.transfer, warehouseId, null, ids, true, matched);
        var result = new ArrayList<Map<String, Object>>();
        for (var option : options) {
            // 台账可用量未授权时不允许通过“是否有余量”推断库存。草稿原有占用由普通选批组件回加。
            if (option.get("available") == null) continue;
            var projected = new LinkedHashMap<>(option);
            projected.put("transferSide", inbound ? "IN" : "OUT");
            projected.put("transferNumber", head.number);
            projected.put("transferVersion", head.version);
            projected.put("transferId", head.id.toString());
            result.add(Collections.unmodifiableMap(projected));
        }
        return result;
    }

    /** 调出按 lotId 去重，调入按本单行主键定位。跨业务键冲突、错仓或商品不符不能通过同名批号兜底。 */
    static List<Lot> transferCandidates(StockDocument head, List<StockLine> rows, boolean inbound, List<Lot> candidates) {
        var grouped = candidates.stream().collect(Collectors.groupingBy(lot -> lot.id));
        var warehouseId = inbound ? head.targetWarehouseId : head.warehouseId;
        var result = new LinkedHashMap<Long, Lot>();
        for (var row : rows) {
            if (!head.id.equals(row.documentId) || row.lotId == null || row.id == null) return List.of();
            var options = grouped.get(inbound ? row.id : row.lotId);
            if (options == null || options.size() != 1) continue;
            var lot = options.getFirst();
            if (inbound && (!"stock".equals(lot.origin) || !StockKind.transfer.name().equals(lot.originKind)
                    || !head.id.equals(lot.originId))) continue;
            if (!warehouseId.equals(lot.warehouseId) || !Objects.equals(inbound ? row.targetBinId : row.binId, lot.binId)
                    || !Objects.equals(row.materialId, lot.materialId) || !Objects.equals(row.styleId, lot.styleId)
                    || !Objects.equals(row.skuId, lot.skuId) || !Objects.equals(row.mpsLineId, lot.mpsLineId)) continue;
            result.putIfAbsent(lot.id, lot);
        }
        return List.copyOf(result.values());
    }

    /** 业务单据和台账双重授权 -> 按商品类别附加已授权的派生值 -> 生成可搜索标签。 */
    private List<Map<String, Object>> buildOptions(StockKind k, Long warehouseId, Long factoryId, Set<Long> selected,
                                                   boolean displayMps) {
        return buildOptions(k, warehouseId, factoryId, selected, displayMps, null);
    }

    /** 原单选批传入已核实键及归属的候选，继续共用实际仓用途、档案和台账字段校验。 */
    private List<Map<String, Object>> buildOptions(StockKind k, Long warehouseId, Long factoryId, Set<Long> selected,
                                                    boolean displayMps, List<Lot> transferLots) {
        require(lookup(k, "warehouseId", Set.of(warehouseId), null, true).containsKey(warehouseId));
        // 当前仓可能已从通用仓改为专用仓，候选按现有用途过滤历史批次。
        var warehouse = warehouses.selectOne(Wrappers.lambdaQuery(BasicWarehouseEntity.class)
                .select(BasicWarehouseEntity::getType).eq(BasicWarehouseEntity::getId, warehouseId));
        require(warehouse != null && warehouse.getType() != null);
        // 仓库与批次可见之后，仍逐批核对物料或款号档案。
        var candidates = transferLots != null ? transferLots : k.dedicatedLedger() == null
                ? selected == null ? lots.list(Set.of(warehouseId), false) : lots.byIds(selected, false)
                : lots.dedicated(k.dedicatedLedger(), Set.of(warehouseId), selected, false);
        // 即使明确给出了来源行也只能选择当前仓内实际存在的批次。
        var approved = authorizedLots(k, candidates.stream().filter(l -> warehouseId.equals(l.warehouseId)).toList(), true);
        if (factoryId != null) {
            // 候选按当前原厂过滤，避免同仓同款跨工厂混发。
            if (approved.isEmpty()) return List.of();
            approved.values().removeIf(row -> !factoryId.equals(row.lot.factoryId));
        }
        var ids = keys(approved.values().stream().map(AuthorizedLot::lot).toList(), lot -> lot.binId);
        var labels = ids.isEmpty() || !sourceAllowed(k, "binId") ? Map.<Long, String>of()
                : bins(ids, warehouseId, null, true);
        boolean showBin = visible(k, "binId");
        var linked = keys(approved.values().stream().map(AuthorizedLot::lot).toList(), lot -> lot.mpsLineId);
        // 一次核验配码、制单及生产单范围，避免用批次的物料归属键代替成品制单。
        var heads = !linked.isEmpty() && visible(k, "mpsLineId")
                ? mps.historyLines(linked) : Map.<Long, MpsService.Source>of();
        var result = new ArrayList<Map<String, Object>>();
        // 关键词只在授权文本内匹配，隐藏字段不进入下拉搜索。
        for (var candidate : approved.values()) {
            Lot lot = candidate.lot;
            // 无法使用对应库位的批次不能被选中，标签另按单据列权限裁剪。
            if (lot.binId != null && !labels.containsKey(lot.binId)) continue;
            String key = lot.styleId == null ? "material" : "style";
            if (!visible(k, key + "Id")) continue;
            // 商品分类取自已授权档案，不能使用客户端声称的种类。
            var goods = lot.styleId == null ? materialType(k, lot.materialId) : "finished";
            if (goods == null || !WarehouseUsage.types(warehouseRule(k), goods).contains(warehouse.getType())) continue;
            // 只返回可供该业务操作的批次。
            var out = option(lot.id.toString(), lot.batch);
            if (lot.mpsLineId != null) {
                // 只接受按真实配码行命中的当前授权制单，缺失时该批次不可选。
                var head = heads.get(lot.mpsLineId);
                if (head == null || StringUtils.isBlank(head.number())) continue;
                out.put("mpsLineId", lot.mpsLineId.toString());
                out.put("mpsLineName", head.number());
                if (displayMps && head.id() != null) out.put("mpsId", head.id().toString());
            }
            out.put("lotName", lot.batch);
            out.put(key + "Id", (lot.styleId == null ? lot.materialId : lot.styleId).toString());
            out.put(key + "Name", candidate.label);
            if (candidate.skuName != null) {
                out.put("skuId", lot.skuId.toString());
                out.put("skuName", candidate.skuName);
            }
            if (lot.materialId != null) out.put("materialType", goods);
            if (showBin && lot.binId != null && !lot.hiddenSourceFields.contains("binId")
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
            if (k.stocktake()) out.put("eventMark", Objects.toString(lot.eventMark, "0"));
            StringJoiner label = new StringJoiner(SEP).add(lot.batch).add(candidate.label);
            for (String name : List.of("skuName", "color", "size", "spec", "po", "mpsLineName")) {
                if (out.containsKey(name)) label.add(out.get(name).toString());
            }
            out.put("label", label.toString());
            result.add(Collections.unmodifiableMap(out));
        }
        return result;
    }

    /** 仅允许本业务定义的派生项 -> 复核来源 -> 使用无精度损失的文本格式。 */
    private void put(StockKind k, Lot lot, Map<String, Object> out, String key, Object value) {
        if (value != null && k.derived.contains(key) && !lot.hiddenSourceFields.contains(key) && see(k.resource, key)
                && dimension(k, lot.styleId, lot.materialId, key)) {
            out.put(key, value instanceof java.math.BigDecimal n ? n.stripTrailingZeros().toPlainString() : value.toString());
        }
    }

    /** 执行流程：按目标业务限定上游 -> 只取当前操作范围内单头，关联本人只读权不能用于转单。 */
    private LambdaQueryWrapper<StockDocument> sourceQuery(StockKind k) {
        // 配货和销售共表，来源类型只能由调用方传入的目标枚举决定。
        return Wrappers.lambdaQuery(StockDocument.class)
                .select(StockDocument::getId, StockDocument::getNumber, StockDocument::getWarehouseId,
                        StockDocument::getCustomerId, StockDocument::getStatus)
                .eq(StockDocument::getKind, k.source().name());
    }

    /** 执行流程：按已定位单头或行键取得来源行 -> 锁后另行查询时只允许本批已验权单头。 */
    private List<StockLine> sourceRows(Set<Long> ids, Set<Long> documents) {
        if (ids != null && ids.isEmpty() || documents != null && documents.isEmpty()) return List.of();
        // 仅取定位、批次、单价和限量信息；数字和单价不进入普通标签。
        return stockLines.selectList(Wrappers.lambdaQuery(StockLine.class)
                .select(StockLine::getId, StockLine::getDocumentId, StockLine::getSequence, StockLine::getLotId,
                        StockLine::getSourceLineId, StockLine::getSalesLineId, StockLine::getQuantity, StockLine::getPrice,
                        StockLine::getMpsLineId)
                .in(ids != null, StockLine::getId, ids).in(documents != null, StockLine::getDocumentId, documents)
                .orderByAsc(StockLine::getSequence));
    }

    /** 销售直转及间接转单均须验证销售来源。调用者仍负责按完整请求校验行数。 */
    private List<StockLine> linkedRows(StockKind k, Set<Long> ids, Set<Long> heads, boolean strict) {
        var rows = sourceRows(ids, heads);
        var links = keys(rows, StockLine::getSalesLineId);
        if (links.isEmpty()) return rows;
        var allowed = visible(k.source(), "salesLineId") ? sales.operationLabels(links).keySet() : Set.<Long>of();
        if (strict) require(allowed.containsAll(links));
        return rows.stream().filter(row -> row.salesLineId == null || allowed.contains(row.salesLineId)).toList();
    }

    /** 执行流程：按上游已存单头键核实范围 -> 批量复核来源仓库 -> 仅返回可用单头。 */
    private Map<Long, StockDocument> sourceHeads(StockKind k, List<StockLine> rows) {
        if (rows.isEmpty()) return Map.of();
        // 读取时不锁定其他部门的数据，写入在核权后另以主键升序锁定，再回查最新版本。
        var query = sourceQuery(k).in(StockDocument::getId, keys(rows, StockLine::getDocumentId));
        return stockDocuments.selectList(scopes.query(query, k.source().scope, StockDocument::getDepartmentId,
                StockDocument::getCreateBy)).stream().filter(doc -> canSeeWarehouse(doc.warehouseId))
                .collect(Collectors.toMap(StockDocument::getId, Function.identity()));
    }

    /** 执行流程：校验直接来源 -> 对销售承接行继续查配货 -> 只拼接获授权的单号与行序。 */
    private Map<Long, String> sourceLabels(StockKind k, Set<Long> ids) {
        if (ids.isEmpty() || !visible(k, "sourceLineId")) return Map.of();
        // 标签只使用单号和行序，不能以主键代替。
        var rows = linkedRows(k, ids, null, false);
        var heads = sourceHeads(k, rows);
        // 仅当退货对应的销售行实际承接过配货时，才需要追加配货权限。
        var parents = indirect(k, rows);
        var labels = new HashMap<Long, String>();
        for (var row : rows) {
            // 任一上游失权，整行不参与回显和汇总。
            var head = heads.get(row.documentId);
            if (head != null && (row.sourceLineId == null || parents.contains(row.sourceLineId))) {
                if (k == StockKind.salereturn) remember("allocatedSale", row.id, row.sourceLineId != null);
                // 仅在直接及间接来源均获授权后，记住直接上游的真实单头。
                if (StringUtils.isNotBlank(head.number)) rememberHead(k, "sourceDocumentId", row.id, head.id);
                if (k == StockKind.sale && head.customerId != null && row.salesLineId != null) {
                    rememberHead(k, "salePriceLine." + head.customerId, row.id, row.salesLineId);
                }
                labels.put(row.id, head.number + "#" + row.sequence);
            }
        }
        return labels;
    }

    /** 执行流程：检查两级转单链 -> 已装配的销售行再复核原配货，普通销售行无间接来源。 */
    private Set<Long> indirect(StockKind k, List<StockLine> rows) {
        // 使用限定的单向链，不能按客户端来源类型递归。
        return k == StockKind.salereturn ? sourceLabels(StockKind.sale, keys(rows, StockLine::getSourceLineId)).keySet()
                : Set.of();
    }

    /** 执行流程：汇总各部门占用 -> 只排除已验权的当前草稿 -> 按来源行返回累计量。 */
    private Map<Long, BigDecimal> distributed(Set<Long> ids, Long exclude) {
        if (ids.isEmpty()) return Map.of();
        // 下游主键和业务资料不对调用者返回。
        return stockLines.sourceUsed(ids, exclude).stream()
                .collect(Collectors.toMap(StockLine::getSourceLineId, StockLine::getQuantity));
    }

    /** 转单候选和保存共用制单授权。逐行查选时过滤，批转和落单时拒绝整批。 */
    boolean allowedSourceMps(StockKind k, StockLine source, boolean strict) {
        // 已关联制单的销售行若来自配货，退货时也必须拥有原配货制单列的查看权限。
        boolean allowed = source.mpsLineId == null || sourceDimension(k, source.sourceLineId != null, "mpsLineId");
        if (strict) require(allowed);
        return allowed;
    }

    /** 执行流程：校验转单和仓库 -> 分批读取已过账来源 -> 扣除所有有效占用 -> 仅按授权字段投影。 */
    List<Map<String, Object>> sourceOptions(StockKind k, Lookup lookup) {
        // 强制使用目标单据当前选择的客户及仓库。
        require(visible(k, "sourceLineId") && granted(k.permission + "transfer"));
        // 从列表批选时必须逐单验证，不能静默忽略不可转的来源或退化为全仓查询。
        var selected = lookup.sourceDocumentIds();
        if (selected != null) {
            StockService.check(!selected.isEmpty() && selected.size() <= 50 && new HashSet<>(selected).size() == selected.size()
                    && StringUtils.isBlank(lookup.keyword()) && lookup.documentId() == null,
                    "请从列表选择不超过 50 张不重复的来源单转入新单");
            require(lookup.warehouseId() != null && lookup.parent() != null && see(k.resource, "quantity", "available"));
        }
        if (lookup.warehouseId() == null || lookup.parent() == null) return List.of();
        require(lookup(k, "customerId", Set.of(lookup.parent()), null, true).containsKey(lookup.parent()));
        require(lookup(k, "warehouseId", Set.of(lookup.warehouseId()), null, true).containsKey(lookup.warehouseId()));
        // 以单号#行序反查时，先按单号定位，再匹配完整行名，避免大单一百行后的来源无法导入。
        var keyword = StringUtils.trimToNull(lookup.keyword());
        var number = StringUtils.substringBefore(keyword, "#");
        var exact = keyword != null && keyword.contains("#");
        // 限制候选条数，前一页全部用完时继续找更早的来源。
        var result = new ArrayList<Map<String, Object>>();
        for (int page = 1; ; page++) {
            // 只查目标客户、仓库的已过账记录，排序按登记时间以及主键。
            var query = sourceQuery(k).eq(StockDocument::getStatus, "POSTED")
                    .in(selected != null, StockDocument::getId, selected)
                    .eq(StockDocument::getWarehouseId, lookup.warehouseId()).eq(StockDocument::getCustomerId, lookup.parent())
                    .eq(exact, StockDocument::getNumber, number).like(!exact && number != null, StockDocument::getNumber, number)
                    .orderByDesc(StockDocument::getCreateTime, StockDocument::getId);
            // 先应用建档范围，避免未授权的来源进入候选分页。
            var heads = stockDocuments.selectPage(new Page<>(page, OPTION_LIMIT, false), scopes.query(query, k.source().scope,
                    StockDocument::getDepartmentId, StockDocument::getCreateBy)).getRecords();
            if (selected != null) require(heads.size() == selected.size());
            if (heads.isEmpty()) return result;
            // 原单内按已保存行序取数，同款同码的重复行不合并。
            var rows = linkedRows(k, null, keys(heads, StockDocument::getId), selected != null);
            var grouped = rows.stream().collect(Collectors.groupingBy(StockLine::getDocumentId));
            // 配货承接的可销售量与客户可退量来自原行业务限额，库存可用量不能代替。
            var used = distributed(keys(rows, StockLine::getId), lookup.documentId());
            var parents = indirect(k, rows);
            // 仅补充真实配货来源的销售单价，客户退货仍锁定销售出库实际价。
            var prices = canQuoteSale(k, true)
                    ? sales.referencePrices(lookup.parent(), keys(rows, StockLine::getSalesLineId))
                    : Map.<Long, SalesBridge.ReferencePrice>of();
            // 复用真实批次的仓库、库位、商品、颜色与尺码授权，不扩大到其他批次。
            var batches = buildOptions(k, lookup.warehouseId(), null, keys(rows, StockLine::getLotId), adminReferences()).stream()
                    .collect(Collectors.toMap(item -> Long.valueOf(item.get("value").toString()), Function.identity()));
            for (var head : heads) {
                // 批转必须保证每个所选单据都有可承接明细，避免一张失效导致不完整交付。
                int before = result.size();
                for (var row : grouped.getOrDefault(head.id, List.of())) {
                    // 任何间接来源越权或可转余量用尽的行均不可选。
                    var remaining = row.quantity.subtract(used.getOrDefault(row.id, BigDecimal.ZERO));
                    if (remaining.signum() <= 0) continue;
                    if (!allowedSourceMps(k, row, selected != null)) continue;
                    var batch = batches.get(row.lotId);
                    if ((row.sourceLineId != null && !parents.contains(row.sourceLineId)) || batch == null
                            || !Objects.equals(Objects.toString(row.mpsLineId, null), batch.get("mpsLineId"))) {
                        require(selected == null);
                        continue;
                    }
                    var name = head.number + "#" + row.sequence;
                    if (exact && !name.equals(keyword)) continue;
                    // 复制批次投影，不能用第一条配货行的余量污染同批其他行。
                    var out = new LinkedHashMap<>(batch);
                    out.put("lotId", row.lotId.toString());
                    out.put("value", row.id.toString());
                    out.put("sourceLineName", name);
                    // 选择值仍为原行，主档取已按客户、仓库、范围及真实来源行归属核准的当前单头。
                    if (adminReferences() && StringUtils.isNotBlank(head.number)) out.put("sourceDocumentId", head.id.toString());
                    // 受限维度既不进入字段，也不能借标签泄露。
                    for (var key : List.of("po", "color", "size", "unit", "binId", "skuId")) {
                        if (!sourceDimension(k, row.sourceLineId != null, key)) {
                            out.remove(key);
                            if ("binId".equals(key)) out.remove("binName");
                            if ("skuId".equals(key)) out.remove("skuName");
                        }
                    }
                    out.put("label", name + SEP + out.get("styleName") + SEP + out.get("lotName"));
                    out.remove("available");
                    if (see(k.resource, "quantity", "available")) out.put("available", remaining.stripTrailingZeros().toPlainString());
                    if (row.salesLineId != null && out.containsKey("sourceDocumentId")) {
                    putSalePrice(out, prices.get(row.salesLineId), true);
                }
                if (k == StockKind.salereturn && row.price != null && see(k.resource, "price") && see(k.source().resource, "price")) {
                        out.put("price", row.price.stripTrailingZeros().toPlainString());
                    }
                    result.add(out);
                    if (selected == null && result.size() >= OPTION_LIMIT) return result;
                    StockService.check(result.size() <= 500, "可转明细超过 500 行，请分批选择来源单");
                }
                StockService.check(selected == null || result.size() > before, "所选来源中存在无可转余量的单据，请重新选择");
            }
            if (heads.size() < OPTION_LIMIT) return result;
        }
    }

    /** 仅对已核准范围的来源使用。先核对全部仓库和客户，确认可见后才提示关闭状态。 */
    private void verifySourceHeads(StockKind k, StockDocument doc, Collection<StockDocument> heads, String action) {
        require(heads.stream().allMatch(head -> head.warehouseId.equals(doc.warehouseId)
                && Objects.equals(head.customerId, doc.customerId)));
        if (k == StockKind.sale && "reverse".equals(action)) {
            // 冲销将恢复配货预留，须先重新核验原配货余量，不能把已释放的库存直接占回。
            StockService.check(heads.stream().noneMatch(head -> "CLOSED".equals(head.status)),
                    "请先恢复已关闭的原配货单，再冲销销售出库单");
        }
        require(heads.stream().allMatch(head -> "POSTED".equals(head.status)));
    }

    /** 执行流程：先核原行范围 -> 锁上游主单后重读 -> 核仓库、客户、批次和整单限量 -> 退货继承原价。 */
    void verifyDistribution(StockKind k, StockDocument doc, List<StockLine> rows, String action) {
        // 销售可直接开单，退货每行必须指定原销售行。
        var ids = keys(rows, StockLine::getSourceLineId);
        if (k == StockKind.salereturn) require(rows.stream().allMatch(row -> row.sourceLineId != null));
        if (ids.isEmpty()) return;
        require(visible(k, "sourceLineId"));
        // 原单冲销与下游转单共用同一单头锁，多个来源一律按原单主键升序。
        var before = linkedRows(k, ids, null, true);
        var original = sourceHeads(k, before);
        require(before.size() == ids.size() && before.stream().allMatch(row -> original.containsKey(row.documentId)));
        // 拒绝跨仓和跨客户来源后再申请原单锁，禁止通过伪造引用锁住本批未预锁的仓库。
        verifySourceHeads(k, doc, original.values(), action);
        for (var id : new TreeSet<>(original.keySet())) require(stockDocuments.lock(id) != null);
        // 等锁期间可能撤回或修改，必须在最后一次锁定之后重新取数。
        var current = linkedRows(k, ids, original.keySet(), true);
        var heads = sourceHeads(k, current);
        var parents = indirect(k, current);
        require(current.size() == ids.size() && current.stream().allMatch(row ->
                heads.containsKey(row.documentId) && (row.sourceLineId == null || parents.contains(row.sourceLineId))));
        // 目标仓、客户一律由来源约束，不可混入其他客户的同款销售行。
        verifySourceHeads(k, doc, heads.values(), action);
        // 先核同单多个重复行的总需求，再与其他有效单据合计。
        var byId = current.stream().collect(Collectors.toMap(StockLine::getId, Function.identity()));
        var used = distributed(ids, doc.id);
        for (var row : rows) {
            if (row.sourceLineId == null) continue;
            // 退货只能沿用原销售行的批次、单价，销售则必须使用已预留的配货批次。
            var source = byId.get(row.sourceLineId);
            // 新开退货未必预载过销售标签，来自配货的销售行要直接校验两级来源。
            allowedSourceMps(k, source, true);
            if ("save".equals(action)) row.mpsLineId = source.mpsLineId;
            else require(Objects.equals(row.mpsLineId, source.mpsLineId));
            if (k == StockKind.salereturn && "save".equals(action)) {
                row.lotId = source.lotId;
                row.price = source.price;
            } else if (k == StockKind.salereturn && Set.of("approve", "post").contains(action)) {
                // 审核和过账只复核，不暗改已保存退货价，历史单仍可走退回或撤销。
                StockService.check(row.price == null ? source.price == null
                        : source.price != null && row.price.compareTo(source.price) == 0,
                        "退货价与原出库单价不一致，请退回并重新保存");
            }
            require(source.lotId != null && source.lotId.equals(row.lotId));
            // 释放时不增加占用，正向核验不允许重复行或跨单超转。
            if (Set.of("save", "approve", "post").contains(action)) {
                StockService.check(used.merge(source.id, row.quantity, BigDecimal::add).compareTo(source.quantity) <= 0,
                        "超过原单可用数量，请核对配货已发量或销售已退量及其他草稿");
            }
        }
    }

    /** 退厂改变制单成本的净入库数，过账和冲销与成本确认按同一顺序串行。 */
    void lockRejectCosts(StockKind kind, String action, Map<Long, MpsService.Source> sources) {
        if (kind != StockKind.factoryreject || !Set.of("post", "reverse").contains(action)) return;
        // 一张退厂单可含多制单、多个生产订单，始终先锁全部生产单，再按制单主键锁单头。
        var parents = new TreeSet<Long>();
        var orders = new TreeMap<Long, Long>();
        for (var source : sources.values()) {
            parents.add(source.productionId());
            orders.put(source.id(), source.productionId());
        }
        for (var parent : parents) require(supplyRecords.lockOrder(parent) != null);
        orders.forEach((id, parent) -> require(parent.equals(mps.get(id, true).productionId)));
    }

    /** 默认新增、修改 -> 禁止使用停用档案。 */
    public void verify(StockKind k, StockDocument doc, List<StockLine> rows) {
        verify(k, doc, rows, "save");
    }

    /** 按流转方向判断启用要求 -> 按序核对仓库、库位及来源 -> 锁定真实商品。 */
    public void verify(StockKind k, StockDocument doc, List<StockLine> rows, String action) {
        // 释放草稿或冲销仍要求原权限，允许已停用资料，不能放宽任意未知操作。
        boolean active = !Set.of("unapprove", "void", "delete", "reverse", "close").contains(action);
        require(!rows.isEmpty());
        var lockedWarehouses = verifyWarehouses(k, doc, active);
        // 自制成品由报工填充真实款号，然后复用共用档案和仓库校验。
        var owners = k == StockKind.selfin ? verifyProgress(doc, rows, action, active) : sampleOwners(k, doc, rows);
        if (k == StockKind.factoryreject) {
            // 原厂必须拥有加工厂身份并仍在授权范围，冲销不因档案停用受阻。
            require(doc.factoryId != null && visible(k, "factoryId") && visible(k, "lotId"));
            if (active) partners.referenceName(PartnerArchiveEnum.FACTORY, doc.factoryId);
            else require(label(k, "factoryId", doc.factoryId) != null);
        } else require(doc.factoryId == null);
        // 先锁原单再锁共同客户，防止下游保存和上游冲销反向等待。
        if (k.source() != null) verifyDistribution(k, doc, rows, action);
        if (k.headers.contains("customerId") && (k != StockKind.selfin || doc.customerId != null)) {
            require(doc.customerId != null && sourceAllowed(k, "customerId"));
            // 业务单只读取客户身份及状态。共享锁防止停用和移除，同时允许其他仓库引用同一客户。
            var customer = customers.selectOne(Wrappers.lambdaQuery(CustomerArchiveEntity.class)
                    .select(CustomerArchiveEntity::getId, CustomerArchiveEntity::getStatus)
                    .eq(CustomerArchiveEntity::getId, doc.customerId).last("FOR SHARE"));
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
            var allowed = authorizedLots(k, candidates(k, ids, !active), active);
            require(allowed.keySet().equals(ids));
            // 不接受客户端指定制单。释放、冲销和调拨同样按源批次核对制单范围。
            var links = keys(allowed.values().stream().map(AuthorizedLot::lot).toList(), lot -> lot.mpsLineId);
            if (!links.isEmpty()) {
                require(visible(k, "mpsLineId"));
                var sources = mps.historyLines(links);
                require(sources.keySet().equals(links));
                lockRejectCosts(k, action, sources);
            }
            for (var row : rows) {
                Long linked = allowed.get(row.lotId).lot.mpsLineId;
                if ("save".equals(action) && row.sourceLineId == null) row.mpsLineId = linked;
                else require(Objects.equals(row.mpsLineId, linked));
            }
            if (k == StockKind.factoryreject) {
                // 拒绝伪造原厂或混入其他加工厂的同款批次。
                require(allowed.values().stream().allMatch(row -> doc.factoryId.equals(row.lot.factoryId)));
            }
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
            require(k.receipt() || sourceBins.isEmpty());
        }
        // 调入仓和原仓库位分开核对，不能用任一授权仓的库位替换另一侧。
        var targets = keys(rows, StockLine::getTargetBinId);
        require(k.warehouseTransfer() || targets.isEmpty());
        verifyBins(k, doc, sourceBins, targets, active);
        // 仅服务端绑定样衣来源的归还单可按原制单回查内建款，普通入库仍只接受独立款号。
        verifyItems(k == StockKind.otherin && doc.mpsSampleId != null ? StockKind.otherout : k, "styleId", styleIds, active);
        if (k.receipt()) {
            var skuIds = keys(rows, StockLine::getSkuId);
            if (!skuIds.isEmpty()) {
                require(visible(k, "skuId"));
                var entries = owners.isEmpty() ? skus.lock(skuIds, active) : skus.lock(skuIds, active, owners);
                rows.forEach(row -> StockSkuCatalog.verify(entries, row.skuId, row.styleId, row.color, row.size));
            }
        }
        verifyItems(k, "materialId", materialIds, active);
        // 仅正向流转检查仓库用途，历史冲销不受当前类型调整影响。
        if (active) verifyUsage(k, doc, lockedWarehouses, !styleIds.isEmpty(), materialIds);
    }

    /** 单据形态检查 -> 排除智能调拨同仓 -> 锁内校验启用状态。手工同仓逐行由库存引擎限制。 */
    private List<BasicWarehouseEntity> verifyWarehouses(StockKind k, StockDocument doc, boolean active) {
        require(doc.warehouseId != null && k.warehouseTransfer() == (doc.targetWarehouseId != null));
        // 通知必须跨仓，预留抵扣必须同仓，物料重分类在锁定源批次后复核。
        require(doc.warehouseId.equals(doc.targetWarehouseId) ? doc.noticeAllotId == null : doc.reservationHoldId == null);
        return lockWarehouses(Arrays.asList(doc.warehouseId, doc.targetWarehouseId), active, k == StockKind.safety);
    }

    /** 锁单前先锁新旧仓库，防止相反方向调拨、批次冲销时反序持锁。此处允许停用仓释放。 */
    public void lockWarehouses(StockKind k, List<Long> warehouseIds) {
        lockWarehouses(warehouseIds, false, k == StockKind.safety);
    }

    /** 预约写入先按仓库独占 -> 核对成品用仓 -> 同仓同批次的预约总量串行复核。 */
    public void lockAppointmentWarehouse(StockKind kind, Long id, boolean active) {
        // 与库存批次变动共用仓库锁，撤销时允许停用仓释放占量。
        require(kind == StockKind.allocate || kind == StockKind.selfin);
        var warehouse = lockWarehouses(List.of(id), active, true).getFirst();
        if (active) WarehouseUsage.check(warehouse.getType(), kind.name(), "finished");
    }

    /** 预警转单和恢复都属于新增占用，先按安全库存的锁顺序复核操作范围与有效仓库。 */
    void lockWarningWarehouse(Long warehouseId) {
        lockWarehouses(List.of(warehouseId), true, true);
    }

    /**
     * 采购单历史仓库为文本 → 精确匹配唯一子仓 → 锁定并复核启用、查询及操作范围。
     * @param label 仓库编码、名称或预警转采购的仓库显示值，未指定仓库则无关联
     */
    public void requirePurchaseWarehouse(String label) {
        requirePurchaseWarehouse(label, true);
    }

    /** 释放已有预留仍核对唯一仓及操作范围，停用仓只允许释放历史占用。 */
    public Long requirePurchaseWarehouse(String label, boolean active) {
        if (StringUtils.isBlank(label)) return null;
        require(granted("basic:warehouse:query") && see("basicWarehouse", "code", "name"));
        var matches = purchaseWarehouses(label);
        require(matches.size() == 1);
        var locked = lockWarehouses(List.of(matches.get(0).getId()), active, false).get(0);
        require(label.equals(locked.getCode()) || label.equals(locked.getName())
                || label.equals(locked.getCode() + " · " + locked.getName()));
        return locked.getId();
    }

    /** 采购来源只读回显 -> 按完整档案解析唯一仓 -> 核对查询范围。 */
    public boolean visiblePurchaseWarehouse(String label) {
        // 历史未指定仓库时不引入新的仓库关联。
        if (StringUtils.isBlank(label)) return true;
        if (!granted("basic:warehouse:query") || !see("basicWarehouse", "code", "name")) return false;
        var matches = purchaseWarehouses(label);
        return matches.size() == 1 && canSeeWarehouse(matches.getFirst().getId());
    }

    /** 单用名称无法区分同名仓，不可先按个人范围过滤后选中错误仓库。 */
    private List<BasicWarehouseEntity> purchaseWarehouses(String label) {
        // 至多读两条，重名一律不能引用。
        return warehouses.selectList(Wrappers.lambdaQuery(BasicWarehouseEntity.class)
                .select(BasicWarehouseEntity::getId).isNotNull(BasicWarehouseEntity::getParentId)
                .and(q -> q.eq(BasicWarehouseEntity::getCode, label).or().eq(BasicWarehouseEntity::getName, label)
                        .or().apply("CONCAT(code, ' · ', name) = {0}", label)).last("LIMIT 2"));
    }

    /** 执行流程：多单成品写入先按仓库升序独占 -> 再允许逐单锁定上游与批次，避免跨单反向等待。 */
    void lockDistributionWarehouses(List<Long> warehouseIds) {
        // 页面批改可涉及停用仓库的旧单，逐单验证再决定启用要求。
        lockWarehouses(warehouseIds, false, true);
    }

    /** 同时核对仓库查询和操作范围 -> 按主键顺序锁定 -> 拒绝根节点及缺失仓。 */
    private List<BasicWarehouseEntity> lockWarehouses(List<Long> warehouseIds, boolean active, boolean exclusive) {
        var ids = warehouseIds.stream().filter(Objects::nonNull).collect(Collectors.toCollection(TreeSet::new));
        require(!ids.isEmpty());
        var scope = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE);
        require(ids.stream().allMatch(this::canSeeWarehouse) && (scope.kind() == ResolvedDataScope.Kind.ALL
                || scope.kind() == ResolvedDataScope.Kind.WAREHOUSES && scope.warehouseIds().containsAll(ids)));
        // 安全库存和涉及多张成品流转单的整批写入按仓串行；其他单据共享仓库读锁。
        var keys = List.copyOf(ids);
        var locked = exclusive ? warehouses.lockByIds(keys) : warehouses.shareByIds(keys);
        require(locked.size() == ids.size() && locked.stream().allMatch(v -> v.getParentId() != null
                && (!active || Boolean.TRUE.equals(v.getEnabled()))));
        return locked;
    }

    /**
     * 执行流程：取已验权且锁定的商品类别 -> 分类去重 -> 按源仓及目标仓逐一检查。
     * 调拨不能把不兼容的物料移入成品仓，冲销及释放旧占用不受新规则影响。
     */
    private void verifyUsage(StockKind k, StockDocument doc, List<BasicWarehouseEntity> locked,
                             boolean finished, Set<Long> materialIds) {
        // 一张单据可混合多个分类，仓库用途必须全部兼容。
        var goods = new HashSet<String>();
        if (finished) goods.add("finished");
        if (!materialIds.isEmpty()) {
            // 原料类型从已经复核范围并持锁的档案读取，不接收客户端的分类声明。
            var rows = materials.selectList(Wrappers.lambdaQuery(MaterialItemEntity.class)
                    .select(MaterialItemEntity::getAccessoryFlag).in(MaterialItemEntity::getId, materialIds));
            require(rows.size() == materialIds.size());
            for (var item : rows) {
                require(item.getAccessoryFlag() != null);
                goods.add(item.getAccessoryFlag() ? "accessory" : "fabric");
            }
        }
        for (var warehouse : locked) {
            // 调拨分别使用源仓和目标仓规则。
            String action = warehouse.getId().equals(doc.targetWarehouseId) ? "transferin" : warehouseRule(k);
            for (var type : goods) WarehouseUsage.check(warehouse.getType(), action, type);
            if (doc.warehouseId.equals(doc.targetWarehouseId)) {
                for (var type : goods) WarehouseUsage.check(warehouse.getType(), "transfer", type);
            }
        }
    }

    /** 统一锁定全部库位 -> 检查所属仓 -> 不接受停用或跨仓的新增引用。 */
    private void verifyBins(StockKind k, StockDocument doc, Set<Long> source, Set<Long> targets, boolean active) {
        if (source.isEmpty() && targets.isEmpty()) return;
        // 同仓改批不移动库位，允许省略目标，由锁内批次带回。
        require(sourceAllowed(k, "binId") && (doc.warehouseId.equals(doc.targetWarehouseId)
                ? source.containsAll(targets) : Collections.disjoint(source, targets)));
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
        if (active) {
            // 新引用按真实款号范围加锁，物料仍沿用原有授权。
            boolean product = "styleId".equals(field);
            require(orders.lockItems(ids, product, product ? resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM) : null)
                    .size() == ids.size());
        }
        // 分类变更与选批可并发，锁定来源后再复核专用入口的实际分类。
        if (active && k.dedicatedLedger() != null) require(lookup(k, field, ids, null, true).keySet().equals(ids));
    }
}
