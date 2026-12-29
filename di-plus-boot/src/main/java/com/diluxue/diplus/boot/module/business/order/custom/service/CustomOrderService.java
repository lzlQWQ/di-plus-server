package com.diluxue.diplus.boot.module.business.order.custom.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.*;
import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.context.AuditContextHolder;
import com.diluxue.diplus.base.module.support.audit.event.AuditChangeSourceTypeEnum;
import com.diluxue.diplus.base.module.support.audit.event.AuditFieldChange;
import com.diluxue.diplus.base.module.support.audit.event.DataChangeAuditEventCommand;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Key;
import com.diluxue.diplus.boot.module.business.customer.dao.CustomerArchiveDao;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import com.diluxue.diplus.boot.module.business.order.custom.dao.*;
import com.diluxue.diplus.boot.module.business.order.custom.domain.dto.CustomOrderUpdateDTO;
import com.diluxue.diplus.boot.module.business.order.custom.domain.dto.CustomOrderQueryDTO;
import com.diluxue.diplus.boot.module.business.order.custom.domain.entity.*;
import com.diluxue.diplus.boot.module.business.order.custom.domain.vo.CustomOrderVO;
import com.diluxue.diplus.boot.module.business.order.custom.domain.vo.CustomOrderExcelVO;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductCustomerPriceDao.Visibility;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductSetPartDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductSetSkuDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductSetPartEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductSetSkuEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductCustomerPriceVO;
import com.diluxue.diplus.boot.module.business.sales.dao.SalesLineDao;
import com.diluxue.diplus.boot.module.business.sales.dao.SalesOrderDao;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesOrder;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesLine;
import com.diluxue.diplus.boot.module.business.sales.service.SalesService;
import com.diluxue.diplus.boot.module.business.sales.service.SalesAutomation;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum.ORDER_CUSTOM;

/** 定制单与通知的单据边界。来源与目标由原服务锁定，任何一行失败回滚整单。 */
@Service
@Slf4j
@RequiredArgsConstructor
public class CustomOrderService {
    /** 对应主表与明细的字段资源。 */
    private static final String RESOURCE = "orderCustom";
    /** 状态在操作入口受控，禁止通过普通编辑修改。 */
    private static final Map<String,String> STATUS = Map.of("DRAFT","草稿","SUBMITTED","已提交",
            "APPROVED","已审核","FINANCED","已财审","PRODUCED","已转产","VOID","已作废");
    /** 通知必须引入销售明细，另两类由业务人员填写。 */
    private static final Map<String,String> KINDS = Map.of("CUSTOM","定制单","PRODUCTION","生产定制单","NOTICE","生产通知");
    /** 公司级开关，沿用旧系统键名。 */
    private static final Key<Boolean> AUTO_PARTS = Key.flag("imsOrderDetailItemGenSubItem","销售订单",
            "销售明细按子款生成","保存、导入或调量时按套装组成和规格对照同步子款件数，缺失配码或权限时整单回滚。");

    /** 自动化服务先装配策略目录，独立无状态注册避免反向初始化业务服务。 */
    @Component
    public static final class Policies implements AutomationService.Policies {
        /** 登记本业务唯一开关 -> 由公司页管理。 */
        @Override public List<Key<?>> keys() {
            // 不自动启用历史公司。
            return List.of(AUTO_PARTS);
        }
    }

    /** 锁定的上一步、下一步及对应审计文案。 */
    @RequiredArgsConstructor
    public enum Action {
        /** 新增。 */
        add("新增", null, "DRAFT"),
        /** 修改。 */
        update("修改", "DRAFT", "DRAFT"),
        /** 提交。 */
        submit("提交", "DRAFT", "SUBMITTED"),
        /** 撤回。 */
        withdraw("撤回", "SUBMITTED", "DRAFT"),
        /** 审核。 */
        approve("审核", "SUBMITTED", "APPROVED"),
        /** 撤审。 */
        unapprove("撤审", "APPROVED", "SUBMITTED"),
        /** 财审。 */
        finance("财审", "APPROVED", "FINANCED"),
        /** 撤销财审。 */
        unfinance("撤销财审", "FINANCED", "APPROVED"),
        /** 确认转生产。 */
        produce("确认转生产", "FINANCED", "PRODUCED"),
        /** 撤销转生产。 */
        reverse("撤销转生产", "PRODUCED", "FINANCED"),
        /** 作废。 */
        cancel("作废", "DRAFT", "VOID");
        /** 固定审计名称。 */
        final String title;
        /** 必须命中的状态。 */
        final String from;
        /** 成功后的状态。 */
        final String to;
    }

    private final CustomOrderDao orders;
    private final CustomOrderLineDao lines;
    private final SalesSubItemDao subItems;
    private final SalesService sales;
    private final SalesAutomation production;
    private final SalesLineDao salesLines;
    private final SalesOrderDao salesOrders;
    private final TradeOrderDao targets;
    private final CustomerArchiveDao customers;
    private final ProductSetPartDao relations;
    private final ProductSetSkuDao mappings;
    private final ProductItemDao styles;
    private final FieldAccess fields;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final PageDesignService design;
    private final BizNoUtil numbers;
    private final AutomationService policies;
    private final AuditEventPublisher publisher;
    private final DataChangeLogDao logs;

    /** 业务条件失败 -> 记录固定原因并中断事务。 */
    private static void check(boolean ok, String reason) {
        if (!ok) {
            // 禁止记录单据正文。
            log.error("定制单与生产通知 - 校验失败, reason: {}", reason);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, reason);
        }
    }

    /** 权限失败 -> 统一拒绝，不泄漏单据是否存在。 */
    private static void permit(boolean ok) {
        if (!ok) {
            // 不附带来源标识。
            log.error("定制单与生产通知 - 授权校验失败");
            throw new BusinessException(UserErrorCode.NO_PERMISSION,"请核对单据、来源和字段权限");
        }
    }

    /** 获取会话 -> 复核当前业务动作授权。 */
    private boolean granted(String key) {
        // 开放账号沿用被代理人的实际权限。
        var user = RequestUtil.getRequestUser();
        var permissions = RequestUtil.getUserPermission();
        return user != null && Boolean.TRUE.equals(user.getAdministratorFlag()) || permissions != null
                && permissions.getPermissionList() != null && permissions.getPermissionList().contains(key);
    }

    /** 自有字段及关联字段同步裁剪。 */
    private boolean view(String key) {
        // 关联名称依赖原查询和字段权。
        return fields.canView(RESOURCE,key) && switch (key) {
            case "customerId","skuId" -> granted("sales:order:query") && sales.authorized(key);
            case "salesId","salesLineId" -> granted("sales:order:query") && sales.authorized("number") && sales.authorized("lines");
            case "productionId" -> granted("order:productionorder:query") && fields.canView("productionOrder","orderNo");
            default -> true;
        };
    }

    /** 新增和编辑字段分别核对 -> 即使来源引入也不得写入无权字段。 */
    private void write(boolean add, String... keys) {
        for (var key : keys) {
            // 写入还需有权查看原值。
            permit(view(key));
            fields.requireEdit(add ? RESOURCE + "Create" : RESOURCE,key);
        }
    }

    /** 按授权规格查询 -> 创建、引入与流转操作额外锁定有效档案。 */
    private Map<Long,ProductCustomerPriceVO> products(Collection<Long> ids, boolean lock) {
        if (ids.isEmpty() || !sales.authorized("skuId")) return Map.of();
        // 仅查询款号、颜色与尺码，不带出附加条码或品牌名称。
        return salesLines.skus(resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM),visibility(),
                ids,null,lock,lock,false,false,false).stream().collect(Collectors.toMap(ProductCustomerPriceVO::getSkuId,Function.identity()));
    }

    /** 分品牌规格及子款号在原字段可见时才参与匹配。 */
    private Visibility visibility() {
        return new Visibility(sales.authorized("brandName") ? resolver.resolve(DataScopeTypeEnum.PRODUCT_BRAND) : null,
                sales.authorized("subItemCode"),false,null);
    }

    /** 内建子款只在所属套装来源可见时按组成映射读取。 */
    private Map<Long,ProductCustomerPriceVO> children(List<Long> ids,boolean lock) {
        if (ids.isEmpty()) return Map.of();
        return subItems.children(resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM),visibility(),ids,lock).stream()
                .collect(Collectors.toMap(ProductCustomerPriceVO::getSkuId,Function.identity()));
    }

    /** 读取主表 -> 区分只读附加范围与实际操作范围。 */
    private CustomOrder get(Long id, boolean lock) {
        // 锁定原单使状态、明细和来源校验一致。
        var q = Wrappers.lambdaQuery(CustomOrder.class).eq(CustomOrder::getId,id);
        var doc = orders.selectOne(lock ? scopes.query(q,ORDER_CUSTOM,CustomOrder::getDepartmentId).last("FOR UPDATE")
                : scopes.read(q,ORDER_CUSTOM,CustomOrder::getDepartmentId));
        check(doc != null,"单据不存在或不可访问");
        return doc;
    }

    /** 上层已授权单头 -> 按保存行序读取有效明细。 */
    private List<CustomOrderLine> rows(Long id) {
        // 明细继承原单权限。
        return lines.selectList(Wrappers.lambdaQuery(CustomOrderLine.class).eq(CustomOrderLine::getOrderId,id)
                .orderByAsc(CustomOrderLine::getSeq).orderByDesc(CustomOrderLine::getCreateTime));
    }

    /** 销售入口持有来源锁 -> 按整单判定有效占用。 */
    public boolean occupied(Long salesId) {
        // 空集合约定为整单检查。
        return occupied(salesId, List.of());
    }

    /** 反向保护跨部门来源，不向销售方披露通知内容。 */
    public boolean occupied(Long salesId, Collection<Long> keys) {
        // 先校验销售单，按需限制到真实行键。
        return lines.exists(Wrappers.lambdaQuery(CustomOrderLine.class).eq(CustomOrderLine::getSalesId,salesId)
                .eq(CustomOrderLine::getReserved,true).in(!keys.isEmpty(),CustomOrderLine::getSalesLineId,keys));
    }

    /** 规格投影 -> 固定显示款号、色码，无原始主键。 */
    private static String label(ProductCustomerPriceVO sku) {
        // 对缺失的可选色码不补虚构值。
        return Stream.of(sku.getItemCode(),sku.getColorName(),sku.getSizeName(),sku.getBrandName(),sku.getSubItemCode())
                .filter(v -> v != null && !v.isBlank())
                .collect(Collectors.joining(" · "));
    }

    /** 销售页读取原单后按当前可见的父子规格返回换算件数。 */
    public List<CustomOrderVO.Part> parts(Long salesId) {
        // 不允许通过子款明细推断隐藏的订单数量或套装组成。
        if (!sales.authorized("subItems") || !sales.authorized("skuId") || !sales.authorized("quantity")
                || !fields.canView("productItem","parts") || !fields.canView("productItem","mappings")) return List.of();
        // 销售单已在调用点执行原单查询，子行继承单头范围。
        var children = subItems.selectList(Wrappers.lambdaQuery(SalesSubItem.class).eq(SalesSubItem::getSalesId,salesId)
                .orderByDesc(SalesSubItem::getCreateTime,SalesSubItem::getId));
        var visible = products(children.stream().map(SalesSubItem::getParentSkuId).distinct().toList(),false);
        var childSkus = children(children.stream().map(SalesSubItem::getSkuId).distinct().toList(),false);
        return children.stream().filter(c -> visible.containsKey(c.parentSkuId) && childSkus.containsKey(c.skuId))
                .map(c -> new CustomOrderVO.Part(c.id.toString(),c.salesLineId.toString(),label(visible.get(c.parentSkuId)),
                        label(childSkus.get(c.skuId)),c.quantity.toPlainString())).toList();
    }

    /** 从已锁定销售行取得套装 -> 按真实的规格对照换算 -> 同一来源行及组成复用原主键。 */
    @Transactional(propagation = Propagation.MANDATORY)
    public void syncParts(SalesOrder doc, List<SalesLine> source) {
        // 关闭开关不再新增子款；有历史结果时仍按原来源更新或移除，避免陈旧件数。
        var enabled = policies.get(AUTO_PARTS);
        var old = subItems.selectList(Wrappers.lambdaQuery(SalesSubItem.class).eq(SalesSubItem::getSalesId,doc.id)
                .orderByAsc(SalesSubItem::getId).last("FOR UPDATE"));
        if (!enabled && old.isEmpty()) return;
        // 已生成的行保留用量依据，关闭配置后的新销售行不自动生成。
        var previous = old.stream().collect(Collectors.groupingBy(SalesSubItem::getSalesLineId,
                Collectors.toMap(SalesSubItem::getPartId,Function.identity())));
        var active = source.stream().filter(s -> enabled || previous.containsKey(s.id)).toList();
        var keep = new HashSet<Long>();
        if (!active.isEmpty()) {
            // 无权读取套装组成时不得以空集替代。
            permit(sales.authorized("skuId") && sales.authorized("quantity") && fields.canView("productItem","setFlag"));
            var skuIds = active.stream().map(SalesLine::getSkuId).distinct().sorted().toList();
            var parents = products(skuIds,true);
            check(parents.size() == skuIds.size(),"销售规格已失效或不可用");
            // 档案以当前公司的可操作范围为准，普通款不生成子行。
            var itemIds = parents.values().stream().map(ProductCustomerPriceVO::getItemId).distinct().sorted().toList();
            var q = Wrappers.lambdaQuery(ProductItemEntity.class).in(ProductItemEntity::getId,itemIds)
                    .eq(ProductItemEntity::getSetFlag,true).orderByAsc(ProductItemEntity::getId);
            var sets = styles.selectList(scopes.query(q,DataScopeTypeEnum.PRODUCT_ITEM,ProductItemEntity::getDepartmentId)
                    .last("FOR SHARE")).stream().map(ProductItemEntity::getId).toList();
            if (!sets.isEmpty()) {
                // 仅在存在套装时需要组成及规格映射查看权。
                permit(fields.canView("productItem","parts") && fields.canView("productItem","mappings"));
                var parts = relations.selectList(Wrappers.lambdaQuery(ProductSetPartEntity.class)
                        .in(ProductSetPartEntity::getSetItemId,sets).orderByAsc(ProductSetPartEntity::getId).last("FOR SHARE"));
                var grouped = parts.stream().collect(Collectors.groupingBy(ProductSetPartEntity::getSetItemId));
                check(grouped.size() == sets.size(),"套装缺少组成");
                // 每个套装只能有一个主件，每个组成和父规格只能对应一个子规格。
                check(grouped.values().stream().allMatch(g -> g.stream().filter(p -> Boolean.TRUE.equals(p.getPrimaryFlag())).count() == 1),
                        "套装缺少唯一主件");
                var links = mappings.selectList(Wrappers.lambdaQuery(ProductSetSkuEntity.class)
                        .in(ProductSetSkuEntity::getSetSkuId,skuIds).orderByAsc(ProductSetSkuEntity::getId).last("FOR SHARE"));
                var bySku = links.stream().collect(Collectors.groupingBy(ProductSetSkuEntity::getSetSkuId,
                        Collectors.toMap(ProductSetSkuEntity::getPartId, ProductSetSkuEntity::getChildSkuId)));
                var children = children(links.stream().map(ProductSetSkuEntity::getChildSkuId).distinct().sorted().toList(),true);
                // 内建款只能属于本套装。独立普通款允许被多套装引用。
                var childIds = parts.stream().map(ProductSetPartEntity::getChildItemId).distinct().sorted().toList();
                var childQuery = Wrappers.lambdaQuery(ProductItemEntity.class)
                        .select(ProductItemEntity::getId,ProductItemEntity::getOwnerSetId)
                        .in(ProductItemEntity::getId,childIds).eq(ProductItemEntity::getSetFlag,false)
                        .eq(ProductItemEntity::getDisabledFlag,false).orderByAsc(ProductItemEntity::getId);
                var childStyles = styles.selectList(scopes.query(childQuery,DataScopeTypeEnum.PRODUCT_ITEM,
                        ProductItemEntity::getDepartmentId).last("FOR SHARE")).stream()
                        .collect(Collectors.toMap(ProductItemEntity::getId,Function.identity()));
                for (var part : parts) {
                    var child = childStyles.get(part.getChildItemId());
                    check(child != null && (child.getOwnerSetId() == null || child.getOwnerSetId().equals(part.getSetItemId())),
                            "子款已停用、归属不符或无权使用");
                }
                for (var sale : active) {
                    // 同一销售行的 PO 不与另一行合并。
                    for (var part : grouped.getOrDefault(parents.get(sale.skuId).getItemId(),List.of())) {
                        var sku = bySku.getOrDefault(sale.skuId,Map.of()).get(part.getId());
                        check(sku != null && children.containsKey(sku) && part.getChildItemId().equals(children.get(sku).getItemId()),
                                "套装子款规格未配对、失效或无权使用");
                        var row = previous.getOrDefault(sale.id,Map.of()).get(part.getId());
                        if (row == null && !enabled) continue;
                        if (row == null) row = new SalesSubItem();
                        // 更新旧结果或生成新行，不修改原始销售套数及金额。
                        row.salesId = doc.id;
                        row.salesLineId = sale.id;
                        row.partId = part.getId();
                        row.parentSkuId = sale.skuId;
                        row.skuId = sku;
                        row.quantity = multiply(sale.quantity,part.getQuantity());
                        check((row.id == null ? subItems.insert(row) : subItems.updateById(row)) == 1,"销售子款已变化");
                        keep.add(row.id);
                    }
                }
            }
        }
        // 仅删除不再存在于本次销售明细中的子款。
        var removed = old.stream().map(SalesSubItem::getId).filter(k -> !keep.contains(k)).toList();
        if (!removed.isEmpty()) check(subItems.deleteByIds(removed) == removed.size(),"销售子款已变化");
    }

    /** 校验套装用量 -> 按精确件数相乘，禁止隐式四舍五入。 */
    static BigDecimal multiply(BigDecimal quantity, Integer factor) {
        // 销售数量已在原服务校验，组成用量仍需复核。
        check(factor != null && factor > 0,"套装组成用量必须为正数");
        return quantity.multiply(BigDecimal.valueOf(factor));
    }

    /** 校验原单类型、版本和状态 -> 防止重复操作产生副作用。 */
    static void validate(CustomOrder doc, Integer version, Action action) {
        check(Objects.equals(doc.version,version) && Objects.equals(doc.status,action.from),"状态或版本已变化，请刷新单据");
        if (action == Action.produce || action == Action.reverse) check("NOTICE".equals(doc.kind),"请从生产通知办理转产");
    }

    /** 实际业务行锁 -> 核对原始来源与当前选择，校验可见的客户、交期和明细。 */
    private SalesOrder source(CustomOrder doc, Integer version) {
        if (doc.salesId == null) return null;
        // 避免应用只取得通知写授权就能读取销售数据。
        RequestUtil.requireOpenRoute("GET /openapi/sales/order/{id}");
        permit(view("salesId") && view("salesLineId") && sales.authorized("customerId")
                && sales.authorized("dueDate") && sales.authorized("skuId") && sales.authorized("quantity")
                && sales.authorized("lineClosed"));
        // 原单锁串行化销售调量、关行、撤审和重复占用。
        return sales.lockApproved(doc.salesId,version);
    }

    /** 构造单头 -> 仅合并显式可写字段，来源绑定后不得无痕换单。 */
    private SalesOrder header(CustomOrder doc, CustomOrderUpdateDTO input, boolean add) {
        if (add) {
            // 创建时只允许三种已登记业务类型。
            write(true,"kind");
            check(input.kind() != null && KINDS.containsKey(input.kind()),"请选择单据类型");
            doc.kind = input.kind();
            doc.salesId = input.salesId();
            check("NOTICE".equals(doc.kind) == (doc.salesId != null),"仅生产通知必须引入销售单");
        } else {
            // 原类型及来源是单据身份的一部分。
            check(input.kind() == null && input.salesId() == null,"原单类型与来源不得变更");
        }
        if (input.remark() != null) {
            write(add,"remark");
            doc.remark = input.remark().strip();
        }
        if (doc.salesId != null) {
            // 锁定来源后，所有引入值从真实行重算。
            check(input.customerId() == null && input.dueDate() == null,"生产通知客户和交期由销售单提供");
            if (add || input.lines() != null) {
                if (add || input.lines().stream().anyMatch(r -> r.id() == null)) permit(granted("order:custom:importSales"));
                check(input.salesVersion() != null,"请重新读取销售单版本");
            }
            var sale = source(doc,input.salesVersion());
            if (add) {
                write(true,"salesId","customerId","dueDate");
                doc.customerId = sale.customerId;
                doc.dueDate = sale.dueDate;
            }
            return sale;
        }
        check(input.salesVersion() == null,"定制单不可指定销售版本");
        if (input.customerId() != null) {
            write(add,"customerId");
            doc.customerId = input.customerId();
        }
        if (input.dueDate() != null) {
            write(add,"dueDate");
            doc.dueDate = input.dueDate();
        }
        check(doc.customerId != null && doc.dueDate != null,"请选择客户并填写交货日期");
        return null;
    }

    /** 锁定客户和规格 -> 核实每行所属、关闭状态、数量与真实销售明细一致。 */
    private void verify(CustomOrder doc,List<CustomOrderLine> rows,SalesOrder sale,boolean active) {
        permit(view("customerId") && view("dueDate") && view("lines") && view("skuId") && view("quantity"));
        // 来源接口只暴露已授权客户和规格，写入必须具备对应的外部路由授权。
        RequestUtil.requireOpenRoute("GET /openapi/sales/order/customerId/options");
        RequestUtil.requireOpenRoute("GET /openapi/sales/order/skuId/options");
        check(!rows.isEmpty(),"至少保留一行明细");
        var client = customers.selectOne(Wrappers.lambdaQuery(CustomerArchiveEntity.class)
                .eq(CustomerArchiveEntity::getId,doc.customerId).eq(active,CustomerArchiveEntity::getStatus,1).last("FOR SHARE"));
        check(client != null,"客户不存在或已停用");
        var ids = rows.stream().map(CustomOrderLine::getSkuId).distinct().sorted().toList();
        check(products(ids,active).size() == ids.size(),"规格失效或无权使用");
        if (sale == null) return;
        check(Objects.equals(doc.customerId,sale.customerId) && Objects.equals(doc.dueDate,sale.dueDate),"来源客户或交期已变化");
        var original = sale.lines.stream().collect(Collectors.toMap(SalesLine::getId,Function.identity()));
        var seen = new HashSet<Long>();
        for (var row : rows) {
            // 不允许手工篡改引入的数量或将其他销售单行混入本单。
            var src = original.get(row.salesLineId);
            check(src != null && seen.add(row.salesLineId) && !Boolean.TRUE.equals(src.lineClosed)
                    && row.skuId.equals(src.skuId) && row.quantity.compareTo(src.quantity) == 0,"销售行重复、已关闭或内容已变化");
        }
        if (active && !"PRODUCED".equals(doc.status)) check(!salesLines.hasProduction(sale.id,seen),"所选明细已转生产");
    }

    /** 原行键匹配 -> 合并逐字段变更，新增通知行按来源取值。 */
    private List<CustomOrderLine> merge(CustomOrderUpdateDTO input,List<CustomOrderLine> stored,SalesOrder sale,boolean add) {
        if (input.lines() == null) return stored;
        write(add,"lines");
        var previous = stored.stream().collect(Collectors.toMap(CustomOrderLine::getId, Function.identity()));
        var sources = sale == null ? Map.<Long,SalesLine>of() : sale.lines.stream().collect(Collectors.toMap(SalesLine::getId,Function.identity()));
        var result = new ArrayList<CustomOrderLine>();
        for (var patch : input.lines()) {
            // 仅允许当前单据真实主键，重复主键第二次移除后立即失败。
            var row = patch.id() == null ? new CustomOrderLine() : previous.remove(patch.id());
            check(row != null,"明细行重复或不属于本单");
            row.seq = result.size()+1;
            row.rowExtensions = patch.rowExtensions();
            row.reserved = sale != null;
            if (sale != null) {
                check(patch.skuId() == null && patch.quantity() == null,"通知单规格和件数由销售明细提供");
                if (row.id == null) {
                    write(add,"salesLineId","skuId","quantity");
                    var src = sources.get(patch.salesLineId());
                    check(src != null,"请选择本销售单明细");
                    row.salesId = sale.id;
                    row.salesLineId = src.id;
                    row.skuId = src.skuId;
                    row.quantity = src.quantity;
                } else check(patch.salesLineId() == null,"原销售行不得改绑");
            } else {
                check(patch.salesLineId() == null,"定制单不得提交销售明细");
                if (patch.skuId() != null) {
                    write(add,"skuId");
                    row.skuId = patch.skuId();
                }
                if (patch.quantity() != null) {
                    write(add,"quantity");
                    row.quantity = patch.quantity();
                }
                check(row.skuId != null && row.quantity != null,"请选择规格并填写件数");
            }
            if (patch.lineRemark() != null) {
                write(add,"lineRemark");
                row.lineRemark = patch.lineRemark().strip();
            }
            result.add(row);
        }
        // 移除来源行等同解除占用，需同时拥有相应的明细修改权限。
        if (!previous.isEmpty()) {
            write(false,"skuId","quantity");
            if (sale != null) {
                permit(granted("order:custom:importSales"));
                write(false,"salesLineId");
            }
        }
        return result;
    }

    /** 绑定建档部门 -> 复核当前操作范围 -> 为新单生成内部单号。 */
    private CustomOrder create() {
        var doc = new CustomOrder();
        doc.departmentId = RequestUtil.getRequestUser().getDepartmentId();
        check(doc.departmentId != null,"请配置建档部门");
        var scope = resolver.resolve(ORDER_CUSTOM);
        permit(switch (scope.kind()) {
            case ALL, SELF_OR_DEPARTMENTS -> true;
            case SELF -> scope.departmentId() == null || doc.departmentId.equals(scope.departmentId());
            case DEPARTMENTS -> scope.departmentIds().contains(doc.departmentId);
            default -> false;
        });
        doc.number = numbers.generateOrderNo(BizOrderTypeEnum.ORDER_CUSTOM);
        doc.version = 0;
        return doc;
    }

    /** 保存前重验会话 -> 带旧状态和版本原子更新 -> 审计随事务提交。 */
    private void persist(CustomOrder doc,Action action) {
        RequestUtil.verifyCurrentSession();
        doc.status = action.to;
        if (action == Action.add) {
            check(orders.insert(doc) == 1,"新建单据失败");
        } else {
            // @Version 由乐观锁插件处理，原状态及操作范围作为附加条件。
            var q = Wrappers.lambdaUpdate(CustomOrder.class).eq(CustomOrder::getId,doc.id).eq(CustomOrder::getStatus,action.from);
            check(orders.update(doc,scopes.update(q,ORDER_CUSTOM,CustomOrder::getDepartmentId)) == 1,"版本、状态或权限已变化");
        }
        record(doc,action);
    }

    /** 锁定原单 -> 合并草稿 -> 锁销售来源 -> 写单头、明细与扩展，同步占用。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String save(CustomOrderUpdateDTO input,Action action) {
        var add = action == Action.add;
        permit((add || action == Action.update) && granted("order:custom:query") && granted("order:custom:"+action)
                && view("status") && view("kind"));
        check(add ? input.id() == null && input.version() == null : input.id() != null && input.version() != null,"请核对主键与版本");
        var original = add ? null : get(input.id(),true);
        var doc = add ? create() : new CustomOrder();
        var stored = add ? List.<CustomOrderLine>of() : rows(input.id());
        if (!add) {
            validate(original,input.version(),action);
            BeanUtils.copyProperties(original,doc);
        }
        // 来源一次锁定，替换明细前同时核实原行的授权。
        var sale = header(doc,input,add);
        if (!add) verify(original,stored,sale,false);
        var updated = merge(input,stored,sale,add);
        verify(doc,updated,sale,true);
        if (sale != null) {
            // 销售头锁内去重，数据库唯一索引兜底。
            var ids = updated.stream().map(CustomOrderLine::getSalesLineId).toList();
            check(!lines.exists(Wrappers.lambdaQuery(CustomOrderLine.class).eq(CustomOrderLine::getSalesId,sale.id)
                    .ne(!add,CustomOrderLine::getOrderId,doc.id).eq(CustomOrderLine::getReserved,true)
                    .in(CustomOrderLine::getSalesLineId,ids)),"销售明细已被其他通知占用");
        }
        design.validateRequired(RESOURCE,doc,original);
        persist(doc,action);
        if (input.lines() != null) {
            // 通过新旧行键完成行扩展更新，删除时仅释放本单被移除行。
            var keys = updated.stream().map(CustomOrderLine::getId).toList();
            var removed = stored.stream().map(CustomOrderLine::getId).filter(k -> !keys.contains(k)).toList();
            if (!removed.isEmpty()) check(lines.deleteByIds(removed) == removed.size(),"原行已变化");
            for (var row : updated) {
                row.orderId = doc.id;
                check((row.id == null ? lines.insert(row) : lines.updateById(row)) == 1,"保存明细失败");
            }
            design.saveRows(RESOURCE,doc.id,"lines",updated,keys,updated.stream().map(CustomOrderLine::getId).toList(),add);
        }
        design.save(RESOURCE,doc.id,input.extensions(),add);
        return doc.id.toString();
    }

    /** 在原单范围内按状态和版本更新 -> 按来源行转产或撤销 -> 同事务记录目标和占用。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String transition(CustomOrderUpdateDTO.Action input,Action action) {
        permit(action != Action.add && action != Action.update && granted("order:custom:query")
                && granted("order:custom:"+action) && view("status") && view("kind"));
        var doc = get(input.id(),true);
        validate(doc,input.version(),action);
        var rows = rows(doc.id);
        var sale = source(doc,null);
        verify(doc,rows,sale,action != Action.cancel && action != Action.reverse);
        persist(doc,action);
        if (action == Action.produce || action == Action.reverse) {
            // 通知转产不复用销售自动审核，只允许生成和撤销原草稿。
            permit(view("productionId"));
            RequestUtil.requireOpenRoute("POST /openapi/sales/order/produce");
            if (action == Action.produce) {
                var generated = production.produceSelected(sale.id,sale.version,rows.stream().map(CustomOrderLine::getSalesLineId).toList());
                // 生产行与销售行按原系统真实映射关联，不按显示顺序猜测。
                for (var row : rows) {
                    var link = salesLines.activeProduction(sale.id,row.salesLineId);
                    check(link != null && generated.contains(link.getProductionId()),"生成生产单与通知明细不匹配");
                    row.productionId = link.getProductionId();
                }
            } else {
                reverse(sale.id,rows);
                rows.forEach(r -> r.productionId = null);
            }
        }
        if (action == Action.produce || action == Action.reverse || action == Action.cancel) {
            for (var row : rows) {
                // 作废后保留原引用供历史查看，但释放销售占用。
                if (action == Action.cancel) row.reserved = false;
                check(lines.updateById(row) == 1,"更新通知明细失败");
            }
        }
        return doc.id.toString();
    }

    /** 生产端允许直接作废或删除销售转产草稿。锁定所有目标后，仅对仍有效的草稿执行作废。 */
    private void reverse(Long salesId,List<CustomOrderLine> rows) {
        sales.require("produce");
        permit(granted("order:productionorder:cancel") && fields.canView("productionOrder","status"));
        RequestUtil.requireOpenRoute("PUT /openapi/order/production-order/cancel");
        // 只接受当前通知保存的关联，不接受客户端指定目标。
        var ids = rows.stream().map(CustomOrderLine::getProductionId).distinct().toList();
        check(!ids.isEmpty() && ids.stream().noneMatch(Objects::isNull),"生产通知缺少原始下达记录");
        var condition = Wrappers.lambdaQuery(TradeOrderEntity.class)
                .in(TradeOrderEntity::getId,ids).eq(TradeOrderEntity::getKind,"PRODUCTION_ORDER")
                .in(TradeOrderEntity::getDeleted,false,true).orderByAsc(TradeOrderEntity::getId);
        var current = lines.lockTargetsIncludingDeleted(scopes.query(condition,DataScopeTypeEnum.PRODUCTION_ORDER,
                TradeOrderEntity::getDepartmentId).last("FOR UPDATE"));
        var pending = pendingTargets(ids,current);
        if (!pending.isEmpty()) production.reverseSelected(salesId,pending);
    }

    /** 核实目标完整性 -> 排除已解除的目标 -> 拒绝任一已审或已执行的生产单。 */
    static List<Long> pendingTargets(List<Long> ids,List<TradeOrderEntity> current) {
        permit(current.size() == ids.size() && current.stream().allMatch(t -> ids.contains(t.getId())));
        var active = current.stream().filter(t -> !Boolean.TRUE.equals(t.getDeleted()) && !"CANCELLED".equals(t.getStatus())).toList();
        check(active.stream().allMatch(t -> "DRAFT".equals(t.getStatus())),"请先撤销生产审核及后续业务");
        return active.stream().map(TradeOrderEntity::getId).toList();
    }

    /** 统一查询筛选和导出，明细动态字段先复核来源权限。 */
    private Page<CustomOrder> search(CustomOrderQueryDTO input,boolean exporting) {
        permit(granted("order:custom:query"));
        check(input.getPageNum() > 0 && input.getPageSize() > 0,"页码和条数必须为正数");
        var q = Wrappers.lambdaQuery(CustomOrder.class);
        if (input.getNumber() != null && !input.getNumber().isBlank()) {
            permit(view("number"));
            q.like(CustomOrder::getNumber,input.getNumber().strip());
        }
        if (input.getKind() != null) {
            permit(view("kind"));
            q.eq(CustomOrder::getKind,input.getKind());
        }
        if (input.getStatus() != null) {
            permit(view("status"));
            q.eq(CustomOrder::getStatus,input.getStatus());
        }
        // 仅通过白名单映射中文显示值。
        PageUtil.applyHeaders(input,q,Map.of("number",CustomOrder::getNumber,"remark",CustomOrder::getRemark,
                "createTime",CustomOrder::getCreateTime,"updateTime",CustomOrder::getUpdateTime),
                Map.of("kind","CASE kind WHEN 'CUSTOM' THEN '定制单' WHEN 'PRODUCTION' THEN '生产定制单' ELSE '生产通知' END",
                        "status","CASE status WHEN 'DRAFT' THEN '草稿' WHEN 'SUBMITTED' THEN '已提交' WHEN 'APPROVED' THEN '已审核'"
                                + " WHEN 'FINANCED' THEN '已财审' WHEN 'PRODUCED' THEN '已转产' ELSE '已作废' END"));
        if (input.getExtensionFilter() != null && !input.getExtensionFilter().isBlank()) {
            // 原始明细动态值不能用于反推无权查看的销售行。
            var detail = design.schema(RESOURCE).fields().stream().filter(v -> v.field().detail())
                    .map(v -> v.field().code()).collect(Collectors.toSet());
            if (design.filters(RESOURCE,input.getExtensionFilter()).stream().anyMatch(v -> detail.contains(v.code()))) {
                permit(view("lines") && view("skuId") && view("salesId") && view("salesLineId"));
                // 将销售范围、款号范围在数据库分页前收敛，权限不完整时拒绝跨来源的明细筛选。
                permit(resolver.resolve(DataScopeTypeEnum.SALES_ORDER).kind().name().equals("ALL")
                        && resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM).kind().name().equals("ALL"));
            }
            design.restrict(q,RESOURCE,input.getExtensionFilter());
        }
        q.orderByDesc(CustomOrder::getCreateTime,CustomOrder::getId);
        var page = new Page<CustomOrder>(exporting ? 1 : input.getPageNum(),exporting ? 1000 : input.getPageSize());
        return orders.selectPage(page,scopes.read(q,ORDER_CUSTOM,CustomOrder::getDepartmentId));
    }

    /** 来源记录范围及原字段权限均满足时才展示来源。 */
    private Map<Long,String> salesNames(List<CustomOrder> docs) {
        var ids = docs.stream().map(CustomOrder::getSalesId).filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty() || !view("salesId")) return Map.of();
        RequestUtil.requireOpenRoute("GET /openapi/sales/order/{id}");
        var q = Wrappers.lambdaQuery(SalesOrder.class).select(SalesOrder::getId,SalesOrder::getNumber).in(SalesOrder::getId,ids);
        return salesOrders.selectList(scopes.query(q,DataScopeTypeEnum.SALES_ORDER,SalesOrder::getDepartmentId)).stream()
                .collect(Collectors.toMap(SalesOrder::getId,SalesOrder::getNumber));
    }

    /** 批量解析可见客户和来源 -> 单头投影 -> 详情追加受控明细。 */
    private List<CustomOrderVO> render(List<CustomOrder> docs,boolean details) {
        if (docs.isEmpty()) return List.of();
        design.fill(RESOURCE,docs);
        var sources = salesNames(docs);
        var names = new HashMap<Long,String>();
        if (view("customerId")) {
            RequestUtil.requireOpenRoute("GET /openapi/sales/order/customerId/options");
            customers.selectList(Wrappers.lambdaQuery(CustomerArchiveEntity.class)
                    .select(CustomerArchiveEntity::getId,CustomerArchiveEntity::getName)
                    .in(CustomerArchiveEntity::getId,docs.stream().map(CustomOrder::getCustomerId).distinct().toList()))
                    .forEach(c -> names.put(c.getId(),c.getName()));
        }
        var result = new ArrayList<CustomOrderVO>();
        for (var doc : docs) {
            var data = new LinkedHashMap<String,Object>();
            data.put("id",doc.id.toString());
            data.put("version",doc.version);
            data.put("extensions",doc.extensions);
            if (view("number")) data.put("number",doc.number);
            if (view("kind")) data.put("kind",doc.kind);
            if (view("status")) data.put("status",doc.status);
            if (view("remark")) data.put("remark",doc.remark);
            if (view("createTime")) data.put("createTime",doc.getCreateTime());
            if (view("updateTime")) data.put("updateTime",doc.getUpdateTime());
            if (doc.salesId == null || sources.containsKey(doc.salesId)) {
                if (doc.salesId != null) {
                    data.put("salesId",doc.salesId.toString());
                    data.put("salesNumber",sources.get(doc.salesId));
                }
                if (names.containsKey(doc.customerId)) {
                    data.put("customerId",doc.customerId.toString());
                    data.put("customerName",names.get(doc.customerId));
                }
                if (view("dueDate") && (doc.salesId == null || sales.authorized("dueDate"))) data.put("dueDate",doc.dueDate.toString());
                if (details && view("lines") && view("skuId") && (doc.salesId == null || view("salesLineId"))) {
                    data.put("lines",renderLines(doc));
                }
            }
            result.add(new CustomOrderVO(data));
        }
        return result;
    }

    /** 只投影有权查看的款色码 -> 按实际生产单可读范围回填单号。 */
    private List<Map<String,Object>> renderLines(CustomOrder doc) {
        RequestUtil.requireOpenRoute("GET /openapi/sales/order/skuId/options");
        var stored = rows(doc.id);
        var visible = products(stored.stream().map(CustomOrderLine::getSkuId).distinct().toList(),false);
        var selected = stored.stream().filter(r -> visible.containsKey(r.skuId)).toList();
        design.fillRows(RESOURCE,doc.id,"lines",selected,CustomOrderLine::getId);
        var ids = selected.stream().map(CustomOrderLine::getProductionId).filter(Objects::nonNull).distinct().toList();
        var targetNames = new HashMap<Long,String>();
        if (!ids.isEmpty() && view("productionId")) {
            RequestUtil.requireOpenRoute("GET /openapi/order/production-order/{id}");
            var q = Wrappers.lambdaQuery(TradeOrderEntity.class).select(TradeOrderEntity::getId,TradeOrderEntity::getOrderNo)
                    .in(TradeOrderEntity::getId,ids).eq(TradeOrderEntity::getKind,"PRODUCTION_ORDER");
            targets.selectList(scopes.query(q,DataScopeTypeEnum.PRODUCTION_ORDER,TradeOrderEntity::getDepartmentId))
                    .forEach(t -> targetNames.put(t.getId(),t.getOrderNo()));
        }
        var result = new ArrayList<Map<String,Object>>();
        for (var row : selected) {
            var data = new LinkedHashMap<String,Object>();
            data.put("id",row.id.toString());
            data.put("rowExtensions",row.rowExtensions);
            data.put("skuId",row.skuId.toString());
            data.put("skuLabel",label(visible.get(row.skuId)));
            if (row.salesLineId != null) data.put("salesLineId",row.salesLineId.toString());
            if (view("quantity") && (doc.salesId == null || sales.authorized("quantity"))) data.put("quantity",row.quantity.toPlainString());
            if (view("lineRemark")) data.put("lineRemark",row.lineRemark);
            if (targetNames.containsKey(row.productionId)) {
                data.put("productionId",row.productionId.toString());
                data.put("productionNo",targetNames.get(row.productionId));
            }
            result.add(data);
        }
        return result;
    }

    /** 执行范围分页 -> 统一单头投影。 */
    public CustomOrderVO.Listing page(CustomOrderQueryDTO input) {
        var page = search(input,false);
        return new CustomOrderVO.Listing(page.getTotal(),render(page.getRecords(),false));
    }

    /** 查询原单 -> 复核明细来源。 */
    public CustomOrderVO detail(Long id) {
        permit(granted("order:custom:query"));
        return render(List.of(get(id,false)),true).getFirst();
    }

    /** 复核分组和原单操作范围 -> 校验客户、销售、规格 -> 交给统一行工作簿。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public CustomOrder rowWorkbook(Long id,String section,boolean writing) {
        permit("lines".equals(section) && granted("order:custom:query") && view("status")
                && granted(writing ? "order:custom:import" : "order:custom:export"));
        var doc = get(id,true);
        if (writing) {
            permit(granted("order:custom:update"));
            write(false,"lines");
            check("DRAFT".equals(doc.status),"仅草稿可导入明细动态列");
        }
        doc.lines = rows(id);
        verify(doc,doc.lines,source(doc,null),writing);
        design.fillRows(RESOURCE,id,"lines",doc.lines,CustomOrderLine::getId);
        return doc;
    }

    /** 与列表共用完整筛选 -> 按可见列生成单头工作表，不使用业务主键。 */
    public CustomOrderExcelVO export(CustomOrderQueryDTO input) {
        permit(granted("order:custom:export"));
        var page = search(input,true);
        check(page.getTotal() <= 1000,"单次最多导出 1000 张单据，请缩小查询范围");
        var rows = render(page.getRecords(),false).stream().map(CustomOrderVO::fields).toList();
        var columns = new ArrayList<DynamicColumn>();
        for (var key : List.of("number","kind","status","customerId","salesId","dueDate","remark","createTime","updateTime")) {
            if (!view(key)) continue;
            var title = Map.of("number","单号","kind","类型","status","状态","customerId","客户","salesId","销售单号",
                    "dueDate","交货日期","remark","定制要求","createTime","创建时间","updateTime","更新时间").get(key);
            columns.add(new DynamicColumn(title,rows.stream().map(r -> switch (key) {
                case "customerId" -> r.get("customerName");
                case "salesId" -> r.get("salesNumber");
                case "kind" -> KINDS.get(r.get(key));
                case "status" -> STATUS.get(r.get(key));
                default -> r.get(key);
            }).toList()));
        }
        // 只读单头按当前授权和公司布局取列，保留文本原有的前导井号。
        for (var v : PageWorkbook.reportColumns(design.schema(RESOURCE))) {
            columns.add(new DynamicColumn(v.field().name(),page.getRecords().stream().<Object>map(doc ->
                    PageWorkbook.reportText(v,doc.extensions.getOrDefault(v.field().code(),List.of()))).toList()));
        }
        check(!columns.isEmpty(),"缺少可导出字段");
        return new CustomOrderExcelVO(rows.stream().map(r -> Map.<String,String>of()).toList(),columns);
    }

    /** 核对原单范围 -> 最近百条状态操作摘要。 */
    public List<CustomOrderVO.History> history(Long id) {
        permit(granted("order:custom:query") && granted("support:dataChangeLog:query") && view("status"));
        var query = new DataChangeLogQueryDTO();
        query.setBusinessType(DataChangeLogBusinessTypeEnum.ORDER_CUSTOM_VALUE);
        query.setTargetDataId(get(id,false).id);
        return logs.queryByTarget(new Page<>(1,100,false),query).stream()
                .map(row -> new CustomOrderVO.History(row.getOccurTime(),row.getOperation())).toList();
    }

    /** 冻结动作、版本及状态 -> 仅在事务成功提交后投递审计，失败整单不留成功记录。 */
    private void record(CustomOrder doc,Action action) {
        var type = action == Action.add ? DataChangeLogActionEnum.INSERT : DataChangeLogActionEnum.UPDATE;
        var source = RequestUtil.getOpenAccount() == null ? AuditChangeSourceTypeEnum.HUMAN : AuditChangeSourceTypeEnum.THIRD_PARTY;
        var operation = action.title+"定制单与生产通知";
        var changes = new ArrayList<AuditFieldChange>();
        changes.add(AuditFieldChange.builder().field("version").label("版本")
                .before(action == Action.add ? null : Integer.toString(doc.version-1)).after(doc.version.toString()).build());
        if (!Objects.equals(action.from,action.to)) changes.add(AuditFieldChange.builder().field("status").label("状态")
                .before(action.from).after(action.to).build());
        var event = new DataChangeAuditEventCommand(AuditContextHolder.get(),doc.id,DataChangeLogBusinessTypeEnum.ORDER_CUSTOM_VALUE,
                type.getValue(),source.getValue(),null,operation,null,null,null,null,operation,changes);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            /** 成功提交后投递一次。 */
            @Override public void afterCommit() {
                publisher.publish(event);
            }
        });
    }
}
