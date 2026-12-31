package com.diluxue.diplus.boot.module.business.order.custom.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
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
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Key;
import com.diluxue.diplus.boot.module.business.customer.dao.CustomerArchiveDao;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import com.diluxue.diplus.boot.module.business.order.custom.dao.*;
import com.diluxue.diplus.boot.module.business.order.custom.domain.dto.CustomOrderUpdateDTO;
import com.diluxue.diplus.boot.module.business.order.custom.domain.dto.CustomOrderQueryDTO;
import com.diluxue.diplus.boot.module.business.order.custom.domain.entity.*;
import com.diluxue.diplus.boot.module.business.order.custom.domain.entity.CustomOrder.Technical;
import com.diluxue.diplus.boot.module.business.order.custom.domain.vo.CustomOrderVO;
import com.diluxue.diplus.boot.module.business.order.custom.domain.vo.CustomOrderExcelVO;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductCustomerPriceDao.Visibility;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductSetPartDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductSetSkuDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemTechDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductTechDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemTechEntity;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemService;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductSetPartEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductSetSkuEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductCustomerPriceVO;
import com.diluxue.diplus.boot.module.business.sales.dao.SalesLineDao;
import com.diluxue.diplus.boot.module.business.sales.dao.SalesOrderDao;
import com.diluxue.diplus.boot.module.business.sales.dao.SalesProductionDao;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesProduction;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesOrder;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesLine;
import com.diluxue.diplus.boot.module.business.sales.service.SalesService;
import com.diluxue.diplus.boot.module.business.sales.service.SalesAutomation;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationReferences;
import org.springframework.beans.factory.ObjectProvider;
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
public class CustomOrderService implements PageRecords.ReferenceSource {
    /** 对应主表与明细的字段资源。 */
    private static final String RESOURCE = "orderCustom";
    /** 状态在操作入口受控，禁止通过普通编辑修改。 */
    private static final Map<String,String> STATUS = Map.of("DRAFT","草稿","SUBMITTED","已提交",
            "APPROVED","已审核","FINANCED","已财审","PART_PRODUCED","部分转产","PRODUCED","已转产","VOID","已作废");
    /** 通知必须引入销售明细，另两类由业务人员填写。 */
    private static final Map<String,String> KINDS = Map.of("CUSTOM","定制单","PRODUCTION","生产定制单","NOTICE","生产通知");
    /** 公司级开关，沿用旧系统键名。 */
    private static final Key<Boolean> AUTO_PARTS = Key.flag("imsOrderDetailItemGenSubItem","销售订单",
            "销售明细按子款生成","保存、导入或调量时按套装组成和规格对照同步子款件数，缺失配码或权限时整单回滚。");
    /** 启用后仅首次提交时自动带入，不覆盖经办人已核对的版本。 */
    private static final Key<Boolean> AUTO_TECH = Key.flag("customOrderTechnicalOnSubmit","定制单与生产通知",
            "提交时带入款号技术资料","单据未带入资料时，按款复制尺寸表、工艺说明、二次工艺与附件引用。缺少带入权限时停止提交。");
    /** 原单技术资料只读字段。 */
    private static final String TECHNICAL = "technicalData";
    /** 原款号的四组独立查看权。 */
    private static final List<String> TECH_GROUPS = List.of("measurements","crafts","operations","attachments");

    /** 自动化服务先装配策略目录，独立无状态注册避免反向初始化业务服务。 */
    @Component
    public static final class Policies implements AutomationService.Policies {
        /** 登记销售拆分与技术资料开关 -> 由公司页管理。 */
        @Override public List<Key<?>> keys() {
            // 不自动启用历史公司。
            return List.of(AUTO_PARTS, AUTO_TECH);
        }
    }

    /** 锁定的上一步、下一步及对应审计文案。 */
    @RequiredArgsConstructor
    public enum Action {
        /** 新增。 */
        add("新增", null, "DRAFT"),
        /** 修改。 */
        update("修改", "DRAFT", "DRAFT"),
        /** 仅草稿可以按来源重新带入，不直接改变审批状态。 */
        technical("带入款号技术资料", "DRAFT", "DRAFT"),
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
    private final SalesProductionDao productionLinks;
    private final TradeOrderDao targets;
    @org.springframework.beans.factory.annotation.Autowired
    private ObjectProvider<CooperationReferences> cooperation;
    private final CustomerArchiveDao customers;
    private final ProductSetPartDao relations;
    private final ProductSetSkuDao mappings;
    private final ProductItemDao styles;
    private final ProductItemTechDao technical;
    private final FileService files;
    private final ObjectProvider<ProductItemService> productItems;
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

    /**
     * 复核销售与款号字段权 -> 批量读取父子规格 -> 仅管理端按可见销售行配对附加规格键。
     * @param salesId 已通过原单范围核验的销售单
     * @param parents 销售详情本次已投影的明细主键与父规格主键
     * @return 授权范围内的套装组成及换算件数，缺失匹配的历史行不补键
     */
    public List<CustomOrderVO.Part> parts(Long salesId, Map<String, String> parents) {
        // 不允许通过子款明细推断隐藏的订单数量或套装组成。
        if (!sales.authorized("subItems") || !sales.authorized("skuId") || !sales.authorized("quantity")
                || !fields.canView("productItem","parts") || !fields.canView("productItem","mappings")) return List.of();
        // 销售单已在调用点执行原单查询，子行继承单头范围。
        var children = subItems.selectList(Wrappers.lambdaQuery(SalesSubItem.class).eq(SalesSubItem::getSalesId,salesId)
                .select(SalesSubItem::getId, SalesSubItem::getSalesLineId, SalesSubItem::getParentSkuId,
                        SalesSubItem::getSkuId, SalesSubItem::getQuantity)
                .orderByDesc(SalesSubItem::getCreateTime,SalesSubItem::getId));
        // 销售规格和组成规格有不同的归属规则，分别按真实外键一次取齐。
        var visible = products(children.stream().map(SalesSubItem::getParentSkuId).distinct().toList(),false);
        var childSkus = children(children.stream().map(SalesSubItem::getSkuId).distinct().toList(),false);
        // 仅管理端详情需要读取动态字段。开放接口与未绑定入口沿用既有文本。
        boolean admin = RequestUtil.getInterfaceEntry() == ApiEntryEnum.ADMIN && RequestUtil.getOpenAccount() == null;
        // 不沿用无权档案的标签，更不能把其他行的规格键补到历史行。
        return children.stream().filter(c -> visible.containsKey(c.parentSkuId) && childSkus.containsKey(c.skuId))
                .map(c -> {
                    // 先保留原有文本，只有存在可见文字的真实关联才可以显示扩展。
                    String parent = label(visible.get(c.parentSkuId));
                    String child = label(childSkus.get(c.skuId));
                    // 同一父规格可重复下单，必须以本次可见的行键与父规格共同核对。
                    String lineId = c.salesLineId.toString();
                    boolean linked = admin && !parent.isBlank() && !child.isBlank()
                            && c.parentSkuId.toString().equals(parents.get(lineId));
                    // 附加键与历史文字分别输出，不改变件数及持久化的关联记录。
                    return new CustomOrderVO.Part(c.id.toString(), lineId, parent, child, c.quantity.toPlainString(),
                            linked ? c.parentSkuId.toString() : null, linked ? c.skuId.toString() : null);
                }).toList();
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
        boolean part = "PART_PRODUCED".equals(doc.status) && (action == Action.produce || action == Action.reverse);
        check(Objects.equals(doc.version,version) && (part || Objects.equals(doc.status,action.from)),"状态或版本已变化，请刷新单据");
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
    private Map<Long,ProductCustomerPriceVO> verify(CustomOrder doc,List<CustomOrderLine> rows,SalesOrder sale,boolean active) {
        permit(view("customerId") && view("dueDate") && view("lines") && view("skuId") && view("quantity"));
        // 来源接口只暴露已授权客户和规格，写入必须具备对应的外部路由授权。
        RequestUtil.requireOpenRoute("GET /openapi/sales/order/customerId/options");
        RequestUtil.requireOpenRoute("GET /openapi/sales/order/skuId/options");
        check(!rows.isEmpty(),"至少保留一行明细");
        var client = customers.selectOne(Wrappers.lambdaQuery(CustomerArchiveEntity.class)
                .eq(CustomerArchiveEntity::getId,doc.customerId).eq(active,CustomerArchiveEntity::getStatus,1).last("FOR SHARE"));
        check(client != null,"客户不存在或已停用");
        var ids = rows.stream().map(CustomOrderLine::getSkuId).distinct().sorted().toList();
        // 使用本次校验过的款色码定位款号，避免再次查询或信任调用方传入的款号。
        var authorized = products(ids,active);
        check(authorized.size() == ids.size(),"规格失效或无权使用");
        if (sale == null) return authorized;
        check(Objects.equals(doc.customerId,sale.customerId) && Objects.equals(doc.dueDate,sale.dueDate),"来源客户或交期已变化");
        var original = sale.lines.stream().collect(Collectors.toMap(SalesLine::getId,Function.identity()));
        var seen = new HashSet<Long>();
        for (var row : rows) {
            // 不允许手工篡改引入的数量或将其他销售单行混入本单。
            var src = original.get(row.salesLineId);
            check(src != null && seen.add(row.salesLineId) && !Boolean.TRUE.equals(src.lineClosed)
                    && row.skuId.equals(src.skuId) && row.quantity.compareTo(src.quantity) == 0,"销售行重复、已关闭或内容已变化");
        }
        // 已在本通知下达的行保持占用，分组确认只复核尚未下达的销售行。
        var pending = rows.stream().filter(row -> row.productionId == null).map(CustomOrderLine::getSalesLineId).toList();
        if (active && !pending.isEmpty()) check(!salesLines.hasProduction(sale.id,pending),"所选明细已转生产");
        return authorized;
    }

    /**
     * 技术资料不继承款号明细主键及动态列。
     * 执行流程：空组返回空清单 -> 按同一类型复制原生值 -> 排除归属和动态字段。
     * @param source 款号原始行
     * @param type 原生行类型
     * @return 与源档相互独立的行
     */
    static <T extends ProductTechDTO.TechLine> List<T> copyTechnicalRows(List<T> source,Class<T> type) {
        // 空组保留空列表，避免与无权查看时的缺键混淆。
        if (source == null) return List.of();
        return source.stream().map(row -> {
            // 不在来源对象上清理明细元数据，以免污染同一事务的后续读取。
            var copy = BeanUtil.copy(row,type);
            // 排除属于原款号的动态字段和明细键。
            copy.setId(null);
            copy.setRowExtensions(null);
            return copy;
        }).toList();
    }

    /**
     * 按实际来源版本检查完整性。
     * 执行流程：比较款号集合 -> 逐款验证原版本 -> 版本不同或缺款时要求回到草稿重新带入。
     * @param frozen 本单保存的各款资料
     * @param current 按当前授权及有效状态锁定的款号
     */
    static void checkTechnicalVersions(List<Technical> frozen, List<ProductItemEntity> current) {
        // 不能只比较款号数量，替换为另一个同版本的款号也必须拒绝。
        var versions = current.stream().collect(Collectors.toMap(ProductItemEntity::getId, ProductItemEntity::getVersion));
        // 已生成资料每款唯一，不能拆量复用或覆盖原审批结果。
        check(versions.size() == frozen.size() && frozen.stream().allMatch(row -> row.version().equals(versions.remove(row.itemId()))),
                "款号或技术资料版本已变化，请回到草稿重新带入款号技术资料");
    }

    /**
     * 整单带入或校验已保存资料。
     * 执行流程：手工带入或首次自动带入检查写权限 -> 按实际规格去重锁款 -> 已有版本仅校验，
     * 带入时逐款复制标准字段 -> 检查附件有效性 -> 交由原单事务保存。
     * @param doc 已锁定原单
     * @param skus 已通过客户、来源和操作范围检查的规格
     * @param action 当前带入、提交或转产操作
     */
    private void prepareTechnical(CustomOrder doc, Collection<ProductCustomerPriceVO> skus, Action action) {
        // 撤回和撤转不以源资料仍有效为前提，避免阻死历史单据。
        if (action != Action.technical && action != Action.submit && action != Action.produce) return;
        // 自动化只填补空缺，不刷新经办人已经带入的技术资料。
        boolean capture = action == Action.technical
                || action == Action.submit && doc.technicalData == null && policies.get(AUTO_TECH);
        if (!capture && doc.technicalData == null) return;
        // 带入及正向转产需同等来源读取权限，不允许通过内部调用扩大可读范围。
        RequestUtil.requireOpenRoute("GET /openapi/product/item/{id}");
        permit(view(TECHNICAL) && granted("product:item:query") && TECH_GROUPS.stream().allMatch(key -> fields.canView("productItem",key)));
        if (capture) {
            // 自动化同样需取得独立操作及开放接口授权。
            permit(granted("order:custom:update") && granted("order:custom:technical"));
            RequestUtil.requireOpenRoute("PUT /openapi/order/custom/technical-snapshot");
        }
        // 同一款的多个色码共用一份资料，锁顺序与其他生产来源一致。
        var ids = skus.stream().map(ProductCustomerPriceVO::getItemId).distinct().sorted().toList();
        // 锁定来源版本，禁止使用其他套装的内建款及停用款。
        var query = Wrappers.lambdaQuery(ProductItemEntity.class).select(ProductItemEntity::getId,ProductItemEntity::getVersion)
                .in(ProductItemEntity::getId,ids).eq(ProductItemEntity::getDisabledFlag,false)
                .isNull(ProductItemEntity::getOwnerSetId).orderByAsc(ProductItemEntity::getId);
        // 款号主表与技术资料共享同一版本锁。
        var current = styles.selectList(scopes.query(query,DataScopeTypeEnum.PRODUCT_ITEM,ProductItemEntity::getDepartmentId)
                .last("FOR SHARE"));
        // 任一款不可用时整单停止，不允许只带入有权的部分。
        check(current.size() == ids.size(),"款号已停用或无权使用");
        if (!capture) {
            // 不自动更新已确认过的资料，变动时退回草稿由经办人重新核对。
            checkTechnicalVersions(doc.technicalData,current);
        }
        // 无资料款号也保留版本，避免某些款号被静默遗漏。
        var sources = technical.selectByIds(ids).stream().collect(Collectors.toMap(ProductItemTechEntity::getId,Function.identity()));
        if (capture) {
            // 只传递四组原生值，附件保持源档所有权，不生成副本或长期访问地址。
            var next = current.stream().map(item -> {
                // 尚未建技术资料的款号保留空组。
                var source = sources.getOrDefault(item.getId(),new ProductItemTechEntity());
                // 同款各组必须出自上述锁定的同一版。
                return new Technical(item.getId(),item.getVersion(),
                        copyTechnicalRows(source.getMeasurements(),ProductTechDTO.Measurement.class),
                        copyTechnicalRows(source.getCrafts(),ProductTechDTO.Craft.class),
                        copyTechnicalRows(source.getOperations(),ProductTechDTO.Operation.class),
                        source.getAttachments() == null ? List.of() : List.copyOf(source.getAttachments()));
            }).toList();
            // 重复手工操作不产生虚假变更记录。
            check(!next.equals(doc.technicalData),"已是当前款号技术资料，无需重复带入");
            doc.technicalData = next;
        }
        // 文件可能独立于款号停用，提交及转产时仍须重新核实。
        resolveTechnicalFiles(doc.technicalData,sources,true);
        if (capture) {
            // 不记录明文工艺、文件名或文件地址。
            log.info("定制单与生产通知 - 带入款号技术资料, orderId: {}",doc.id);
        }
    }

    /**
     * 获取仍归属于原款的文件。
     * 执行流程：剔除已解除关系 -> 按文件主键批量查询并核对原访问权 -> 只投影预览必需数据。
     * @param saved 已获授权的款号资料
     * @param current 当前同款资料
     * @param strict 写入时缺失任何附件均拒绝整单，详情仅返回仍有效的附件
     * @return 按款号索引的可见附件
     */
    private Map<Long,List<FileVO>> resolveTechnicalFiles(List<Technical> saved, Map<Long,ProductItemTechEntity> current, boolean strict) {
        // 先核对每个款号的实际绑定，防止其他款号上复用同一附件绕过撤销。
        var bound = new LinkedHashMap<Long,List<String>>();
        for (var item : saved) {
            // 当前解除关联的附件不再通过历史单据提供下载。
            var ids = attached(item,current.get(item.itemId()));
            if (strict) check(ids.size() == item.attachments().size(),"技术附件已变更，请重新带入");
            // 保留原款附件顺序并排除已解除的关系。
            bound.put(item.itemId(),ids);
        }
        // 文件服务只查询一次，每个文件按原款号附件访问规则复核。
        var keys = bound.values().stream().flatMap(Collection::stream).distinct().map(Long::valueOf).toList();
        if (keys.isEmpty()) return Map.of();
        // 文件服务自动排除已删除文件，特殊用途的文件不得借此变为通用附件。
        var visible = new HashMap<String,FileVO>();
        for (var file : files.getFileListByIds(keys)) {
            // 不返回创建人、业务归属或可直接访问的临时链接。
            if (!FileFolderTypeEnum.COMMON.equalsValue(file.getFolderType()) || file.getFileKey() == null) continue;
            // 复用款号文件授权，严禁以单据查询权限替代。
            productItems.getObject().checkImageAccess(file.getFileKey());
            // 重新组装预览模型，不修改共享文件对象。
            var preview = new FileVO();
            // 使用文件管理组件按对象键重新鉴权，避免旧签名在撤权后被继续使用。
            preview.setId(file.getId());
            preview.setFileName(file.getFileName());
            preview.setFileType(file.getFileType());
            preview.setFileKey(file.getFileKey());
            visible.put(file.getId().toString(),preview);
        }
        if (strict) check(visible.size() == keys.size(),"部分技术附件已失效，请核对款号附件");
        // 仅在原本引用该文件的款号下返回。
        return bound.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey,
                e -> e.getValue().stream().map(visible::get).filter(Objects::nonNull).toList()));
    }

    /** 核对同款关系 -> 取原始附件与现有绑定的交集，不带入后加文件。 */
    static List<String> attached(Technical item,ProductItemTechEntity current) {
        // 来源已移除或未绑定附件时完全隐藏原文件。
        if (current == null || !item.itemId().equals(current.getId()) || current.getAttachments() == null) return List.of();
        // 以历史顺序显示仍存在的绑定。
        return item.attachments().stream().filter(current.getAttachments()::contains).toList();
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
        persist(doc, action, action.to);
    }

    /** 分组可能仍停留在部分转产状态，更新和审计均使用实际的前后状态。 */
    private void persist(CustomOrder doc, Action action, String next) {
        RequestUtil.verifyCurrentSession();
        var previous = doc.status;
        doc.status = next;
        if (action == Action.add) {
            check(orders.insert(doc) == 1,"新建单据失败");
        } else {
            // @Version 由乐观锁插件处理，原状态及操作范围作为附加条件。
            var q = Wrappers.lambdaUpdate(CustomOrder.class).eq(CustomOrder::getId,doc.id).eq(CustomOrder::getStatus,previous);
            check(orders.update(doc,scopes.update(q,ORDER_CUSTOM,CustomOrder::getDepartmentId)) == 1,"版本、状态或权限已变化");
        }
        record(doc,action,previous);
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

    /** 传统单据状态操作不接受转产专用的选择字段。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String transition(CustomOrderUpdateDTO.Action input, Action action) {
        return transition(input, action, null);
    }

    /**
     * 生产通知转产和撤销使用原动作接口。无分组参数时保留整单语义。
     * 执行流程：限制动作专属参数 → 校验通知与销售版本 → 转入同一事务处理。
     */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String productionAction(CustomOrderUpdateDTO.ProductionAction input, Action action) {
        check(action == Action.produce || action == Action.reverse, "请核对通知转产动作");
        if (input.rows() == null) {
            if (input.salesVersion() != null) {
                permit(RequestUtil.getInterfaceEntry() == ApiEntryEnum.ADMIN && RequestUtil.getOpenAccount() == null);
            }
            check(input.factoryId() == null && input.periodId() == null && input.targetVersion() == null, "请先选定通知明细组");
        } else {
            // 分组入口只向管理端开放，外部应用继续沿用已授权的整单动作。
            permit(RequestUtil.getInterfaceEntry() == ApiEntryEnum.ADMIN && RequestUtil.getOpenAccount() == null);
            check(input.salesVersion() != null, "请刷新销售单版本");
            check(action == Action.produce ? input.targetVersion() == null
                    : input.factoryId() == null && input.periodId() == null && input.targetVersion() != null,
                    "请核对加工厂、生产周期及撤销目标版本");
        }
        return transition(new CustomOrderUpdateDTO.Action(input.id(), input.version()), action, input);
    }

    /** 按当前有效目标数区分已财审、部分转产和整单转产。 */
    static String productionStatus(long count, int size) {
        check(size > 0 && count >= 0 && count <= size, "通知转产行数不一致");
        return count == 0 ? "FINANCED" : count == size ? "PRODUCED" : "PART_PRODUCED";
    }

    /**
     * 锁定原行后按通知行键选择，行序由原单确定。整单操作处理全部待办行。
     * 撤销不允许只撤一张生产单中的部分明细，也不允许分组选中多个目标。
     */
    static List<CustomOrderLine> productionGroup(List<CustomOrderLine> rows, Action action,
                                                 List<CustomOrderUpdateDTO.Selection> selection) {
        boolean produce = action == Action.produce;
        var pending = rows.stream().filter(row -> (row.productionId == null) == produce).toList();
        check(!pending.isEmpty(), "没有符合当前状态的生产通知明细");
        if (selection == null) return pending;
        var keys = selection.stream().map(CustomOrderUpdateDTO.Selection::id).collect(Collectors.toSet());
        check(!keys.isEmpty() && keys.size() == selection.size() && keys.size() <= 500, "重复或无效的通知行");
        var chosen = pending.stream().filter(row -> keys.contains(row.id)).toList();
        check(chosen.size() == keys.size(), "明细不属于该通知或已经办理，请刷新");
        if (!produce) {
            var target = chosen.getFirst().productionId;
            check(chosen.stream().allMatch(row -> target.equals(row.productionId))
                    && pending.stream().filter(row -> target.equals(row.productionId)).count() == chosen.size(),
                    "请选择同一张生产单的全部通知行撤销");
        }
        return chosen;
    }

    /** 锁定通知及来源 → 核对技术资料和行归属 → 更新状态、生产关系并在同一事务记录审计。 */
    private String transition(CustomOrderUpdateDTO.Action input, Action action, CustomOrderUpdateDTO.ProductionAction group) {
        permit(action != Action.add && action != Action.update && granted("order:custom:query")
                && granted("order:custom:"+action) && view("status") && view("kind"));
        var doc = get(input.id(),true);
        validate(doc,input.version(),action);
        var rows = rows(doc.id);
        var sale = source(doc,group == null ? null : group.salesVersion());
        var authorized = verify(doc,rows,sale,action != Action.cancel && action != Action.reverse);
        prepareTechnical(doc,authorized.values(),action);
        if (action == Action.produce || action == Action.reverse) {
            permit(view("productionId"));
            check(sale != null, "缺少销售来源");
            RequestUtil.requireOpenRoute("POST /openapi/sales/order/produce");
            // 旧版调用方不认识部分转产，不能按整单语义悄悄办理剩余行。
            if ("PART_PRODUCED".equals(doc.status)) {
                permit(RequestUtil.getInterfaceEntry() == ApiEntryEnum.ADMIN && RequestUtil.getOpenAccount() == null);
                check(group != null && group.salesVersion() != null, "请重新读取部分转产通知");
            }
            var selected = productionGroup(rows,action,group == null ? null : group.rows());
            long count = rows.stream().filter(row -> row.productionId != null).count();
            check(productionStatus(count,rows.size()).equals(doc.status), "通知状态与转产记录不符，请核对");
            long next = action == Action.produce ? count + selected.size() : count - selected.size();
            persist(doc,action,productionStatus(next,rows.size()));
            if (action == Action.produce) {
                var keys = selected.stream().map(CustomOrderLine::getSalesLineId).toList();
                var generated = group == null || group.rows() == null
                        ? production.produceSelected(sale.id,sale.version,keys)
                        : production.produceSelected(sale.id,sale.version,keys,group.factoryId(),group.periodId());
                // 生产行与销售行按转产关系一一对应，不能按显示顺序推断。
                check(!generated.isEmpty() && generated.size() <= keys.size(), "缺少转产目标");
                var mapped = productionLinks.selectList(Wrappers.lambdaQuery(SalesProduction.class)
                        .eq(SalesProduction::getSalesId,sale.id).in(SalesProduction::getProductionId,generated));
                check(mapped.size() == keys.size(), "生成生产单与通知行数不匹配");
                var lookup = mapped.stream().collect(Collectors.toMap(SalesProduction::getSalesLineId,SalesProduction::getProductionId));
                for (var row : selected) {
                    row.productionId = lookup.get(row.salesLineId);
                    check(row.productionId != null, "生成生产单与通知明细不匹配");
                }
            } else {
                reverse(sale.id,selected,group == null ? null : group.targetVersion());
                selected.forEach(row -> row.productionId = null);
            }
            for (var row : selected) check(lines.updateById(row) == 1,"更新通知明细失败");
        } else {
            persist(doc,action);
            if (action == Action.cancel) {
                // 作废后保留原引用供历史查看，但释放销售占用。
                for (var row : rows) {
                    row.reserved = false;
                    check(lines.updateById(row) == 1,"更新通知明细失败");
                }
            }
        }
        return doc.id.toString();
    }

    /** 生产端允许直接作废或删除销售转产草稿。锁定所有目标后，仅对仍有效的草稿执行作废。 */
    private void reverse(Long salesId,List<CustomOrderLine> rows,Integer targetVersion) {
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
        verifyTargetVersion(current,targetVersion);
        // 既核实通知行齐全，也核实生产单确实只来自本组。未按销售单过滤，避免漏掉不属于本组的关联。
        var linked = productionLinks.selectList(Wrappers.lambdaQuery(SalesProduction.class)
                .in(SalesProduction::getProductionId,ids));
        verifyTargetLinks(salesId,rows,linked);
        if (!pending.isEmpty()) production.reverseSelected(salesId,pending);
    }

    /** 分组撤销必须使用打开通知时读到的生产单版本。 */
    static void verifyTargetVersion(List<TradeOrderEntity> current,Integer version) {
        if (version == null) return;
        check(current.size() == 1 && version.equals(current.getFirst().getVersion()),
                "目标生产单版本已变化，请刷新生产通知");
    }

    /** 按销售头、销售明细及目标生产单三项校验全部关联，禁止拆销或混撤。 */
    static void verifyTargetLinks(Long salesId, List<CustomOrderLine> rows, List<SalesProduction> linked) {
        var expected = new HashMap<Long,Long>();
        for (var row : rows) {
            check(salesId.equals(row.salesId) && row.salesLineId != null && row.productionId != null
                    && expected.put(row.salesLineId,row.productionId) == null, "通知销售来源失效或重复");
        }
        check(!expected.isEmpty() && expected.size() == linked.size(), "生产单与通知的全部原行不一致");
        var seen = new HashSet<Long>();
        for (var link : linked) {
            check(link.getId() != null && seen.add(link.getId()) && salesId.equals(link.getSalesId())
                    && link.getProductionId() != null && link.getProductionId().equals(expected.remove(link.getSalesLineId())),
                    "生产单与通知的销售来源不一致");
        }
    }

    /** 核实目标完整性 -> 排除已解除的目标 -> 拒绝任一已审或已执行的生产单。 */
    static List<Long> pendingTargets(List<Long> ids,List<TradeOrderEntity> current) {
        permit(current.size() == ids.size() && new HashSet<>(ids).size() == ids.size()
                && current.stream().map(TradeOrderEntity::getId).collect(Collectors.toSet()).equals(new HashSet<>(ids)));
        var active = current.stream().filter(t -> !Boolean.TRUE.equals(t.getDeleted()) && !"CANCELLED".equals(t.getStatus())).toList();
        check(active.stream().allMatch(t -> "DRAFT".equals(t.getStatus())),"请先撤销生产审核及后续业务");
        return active.stream().map(TradeOrderEntity::getId).toList();
    }

    /**
     * 执行流程：确认两项来源均有全量操作范围 -> 确认款号同时覆盖两个阶段。
     * @param salesScope 执行人的销售单范围
     * @param itemScope 执行人的款号范围
     * @return 是否可使用独立于销售行的明细动态条件
     */
    static boolean allowsDetailFilter(ResolvedDataScope salesScope, ResolvedDataScope itemScope) {
        // 只读关联或未解析阶段不能补足来源范围。
        return salesScope != null && salesScope.links() == null && salesScope.kind() == ResolvedDataScope.Kind.ALL
                && itemScope != null && itemScope.links() == null && itemScope.kind() == ResolvedDataScope.Kind.ALL
                && itemScope.productStage() == ResolvedDataScope.ProductStage.BOTH;
    }

    /** 统一查询筛选和导出，明细动态字段先复核来源权限。 */
    private Page<CustomOrder> search(CustomOrderQueryDTO input,boolean exporting) {
        permit(granted("order:custom:query"));
        check(input.getPageNum() > 0 && input.getPageSize() > 0,"页码和条数必须为正数");
        // 列表及单头导出不读取大体积的技术资料，只有详情和写入时才需要。
        var q = Wrappers.lambdaQuery(CustomOrder.class).select(CustomOrder.class, field -> !TECHNICAL.equals(field.getProperty()));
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
                                + " WHEN 'FINANCED' THEN '已财审' WHEN 'PART_PRODUCED' THEN '部分转产' WHEN 'PRODUCED' THEN '已转产' ELSE '已作废' END"));
        if (input.getExtensionFilter() != null && !input.getExtensionFilter().isBlank()) {
            // 原始明细动态值不能用于反推无权查看的销售行。
            var detail = design.schema(RESOURCE).fields().stream().filter(v -> v.field().detail())
                    .map(v -> v.field().code()).collect(Collectors.toSet());
            if (design.filters(RESOURCE,input.getExtensionFilter()).stream().anyMatch(v -> detail.contains(v.code()))) {
                permit(view("lines") && view("skuId") && view("salesId") && view("salesLineId"));
                // 明细动态条件在整单上匹配，未获全部部门和双阶段时不能借查询结果反推隐藏销售行。
                permit(allowsDetailFilter(resolver.resolve(DataScopeTypeEnum.SALES_ORDER),
                        resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM)));
            }
            design.restrict(q,RESOURCE,input.getExtensionFilter());
        }
        q.orderByDesc(CustomOrder::getCreateTime,CustomOrder::getId);
        var page = new Page<CustomOrder>(exporting ? 1 : input.getPageNum(),exporting ? 1000 : input.getPageSize());
        return orders.selectPage(page,scopes.read(q,ORDER_CUSTOM,CustomOrder::getDepartmentId));
    }

    /** 来源记录范围及原字段权限均满足时才展示来源。 */
    private Map<Long,SalesOrder> salesSources(List<CustomOrder> docs) {
        var ids = docs.stream().map(CustomOrder::getSalesId).filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty() || !view("salesId")) return Map.of();
        RequestUtil.requireOpenRoute("GET /openapi/sales/order/{id}");
        var q = Wrappers.lambdaQuery(SalesOrder.class).select(SalesOrder::getId,SalesOrder::getNumber,SalesOrder::getVersion).in(SalesOrder::getId,ids);
        return salesOrders.selectList(scopes.query(q,DataScopeTypeEnum.SALES_ORDER,SalesOrder::getDepartmentId)).stream()
                .collect(Collectors.toMap(SalesOrder::getId,Function.identity()));
    }

    /** 批量解析可见客户和来源 -> 单头投影 -> 详情追加受控明细。 */
    private List<CustomOrderVO> render(List<CustomOrder> docs,boolean details) {
        if (docs.isEmpty()) return List.of();
        design.fill(RESOURCE,docs);
        var sources = salesSources(docs);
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
                    data.put("salesNumber",sources.get(doc.salesId).number);
                if (details && view("salesLineId") && view("lines") && RequestUtil.getInterfaceEntry() == ApiEntryEnum.ADMIN
                        && RequestUtil.getOpenAccount() == null) data.put("salesVersion",sources.get(doc.salesId).version);
                }
                if (names.containsKey(doc.customerId)) {
                    data.put("customerId",doc.customerId.toString());
                    data.put("customerName",names.get(doc.customerId));
                }
                if (view("dueDate") && (doc.salesId == null || sales.authorized("dueDate"))) data.put("dueDate",doc.dueDate.toString());
                if (details && view("lines") && view("skuId") && (doc.salesId == null || view("salesLineId"))) {
                    // 详情复用同一批可见规格，不对每个款号单独查询。
                    data.put("lines",renderLines(doc,data));
                }
            }
            result.add(new CustomOrderVO(data));
        }
        return result;
    }

    /** 只投影有权查看的款色码 -> 按实际生产单可读范围回填单号。 */
    private List<Map<String,Object>> renderLines(CustomOrder doc, Map<String,Object> header) {
        RequestUtil.requireOpenRoute("GET /openapi/sales/order/skuId/options");
        var stored = rows(doc.id);
        var visible = products(stored.stream().map(CustomOrderLine::getSkuId).distinct().toList(),false);
        // 销售来源、客户、明细和规格已在上层核对，技术资料仍需独立核对四组来源权。
        if (doc.technicalData != null && view(TECHNICAL) && granted("product:item:query")) {
            // 原款号详情未授权的开放应用不得通过本单绕过读取。
            RequestUtil.requireOpenRoute("GET /openapi/product/item/{id}");
            header.put(TECHNICAL,renderTechnical(doc.technicalData,visible.values()));
        }
        var selected = stored.stream().filter(r -> visible.containsKey(r.skuId)).toList();
        design.fillRows(RESOURCE,doc.id,"lines",selected,CustomOrderLine::getId);
        var ids = selected.stream().map(CustomOrderLine::getProductionId).filter(Objects::nonNull).distinct().toList();
        // 一次收敛本通知所有目标的可操作范围，避免逐明细查询生产单。
        var documents = new HashMap<Long,TradeOrderEntity>();
        if (!ids.isEmpty() && view("productionId")) {
            RequestUtil.requireOpenRoute("GET /openapi/order/production-order/{id}");
            // 生产版本和状态仅用于下游转单可用性判断。
            var q = Wrappers.lambdaQuery(TradeOrderEntity.class).select(TradeOrderEntity::getId,TradeOrderEntity::getOrderNo,
                            TradeOrderEntity::getStatus,TradeOrderEntity::getAdjustmentStatus,TradeOrderEntity::getVersion,
                    TradeOrderEntity::getFactoryId).in(TradeOrderEntity::getId,ids).eq(TradeOrderEntity::getKind,"PRODUCTION_ORDER");
            // 仅使用原生产订单操作范围。
            targets.selectList(scopes.query(q,DataScopeTypeEnum.PRODUCTION_ORDER,TradeOrderEntity::getDepartmentId))
                    .forEach(t -> documents.put(t.getId(),t));
        }
        // 有不可见明细时不做部分转单，避免经办人误以为已下达整单。
        var links = selected.size() == stored.size() ? transferLinks(doc,documents) : Map.<Long,SalesProduction>of();
        var factories = noticeFactories(links.values(), documents);
        // 只有整份通知、目标单和销售明细均可见时才提供分组入口。
        boolean groups = doc.salesId != null && selected.size() == stored.size() && ids.size() == documents.size()
                && view("productionId") && view("status") && view("quantity") && view("kind")
                && sales.authorized("quantity") && sales.authorized("lineClosed")
                && granted("sales:order:produce") && (granted("order:custom:produce") || granted("order:custom:reverse"))
                && RequestUtil.getInterfaceEntry() == ApiEntryEnum.ADMIN && RequestUtil.getOpenAccount() == null;
        if (groups) header.put("productionGroups", true);
        var result = new ArrayList<Map<String,Object>>();
        for (var row : selected) {
            var data = new LinkedHashMap<String,Object>();
            data.put("id",row.id.toString());
            data.put("rowExtensions",row.rowExtensions);
            data.put("skuId",row.skuId.toString());
            data.put("skuLabel",label(visible.get(row.skuId)));
            if (groups) {
                var sku = visible.get(row.skuId);
                data.put("itemId",sku.getItemId().toString());
                data.put("itemCode",sku.getItemCode());
            }
            if (row.salesLineId != null) data.put("salesLineId",row.salesLineId.toString());
            if (view("quantity") && (doc.salesId == null || sales.authorized("quantity"))) data.put("quantity",row.quantity.toPlainString());
            if (view("lineRemark")) data.put("lineRemark",row.lineRemark);
            // 仅对具有完整目标操作及来源权限的行提供转单定位。
            var target = documents.get(row.productionId);
            if (target != null) {
                data.put("productionId",row.productionId.toString());
                data.put("productionNo",target.getOrderNo());
                if (groups && granted("order:custom:reverse") && granted("order:productionorder:cancel")
                        && fields.canView("productionOrder","status")) {
                    data.put("targetVersion",target.getVersion());
                    data.put("reversible","DRAFT".equals(target.getStatus()) || "CANCELLED".equals(target.getStatus()));
                }
                // 防止已撤转后的旧关系串到重新生成的生产单。
                var link = links.get(row.salesLineId);
                if (link != null && row.productionId.equals(link.getProductionId())) {
                    data.put("productionVersion",target.getVersion());
                    data.put("productionLineId",link.getId().toString());
                    if (target.getFactoryId() != null && factories.containsKey(target.getFactoryId())) {
                        data.put("productionFactoryId", target.getFactoryId().toString());
                        data.put("productionFactoryName", factories.get(target.getFactoryId()));
                    }
                }
            }
            result.add(data);
        }
        return result;
    }

    /**
     * 解析生产通知可转外协的生产行。
     * 执行流程：核对来源与转单权限 -> 排除未审和调整中目标 -> 按真实销售与生产关系取回行键。
     * @param doc 有权读取的原通知
     * @param documents 已按生产单操作范围筛选的目标
     * @return 按销售明细索引的候选行，实际转单前由生产与外协再次校验
     */
    private Map<Long,SalesProduction> transferLinks(CustomOrder doc,Map<Long,TradeOrderEntity> documents) {
        // 不给普通详情查看者附加生产状态、下游行号或转单权限。
        if (documents.isEmpty() || doc.salesId == null || !("PRODUCED".equals(doc.status) || "PART_PRODUCED".equals(doc.status)) || !view("status")
                || !granted("order:productionorder:transfer") || !granted("cooperation:process:query")
                || !granted("cooperation:process:add") || !granted("cooperation:process:transfer")
                || !List.of("status","lines","adjustmentStatus").stream().allMatch(key -> fields.canView("productionOrder",key))
                || !List.of("itemId","itemName","quantity","po","color","sizeName").stream()
                .allMatch(key -> fields.canView("productionOrderLine",key))) return Map.of();
        // 与生产转单预览使用相同状态门槛，目标版本以预览时再次检查为准。
        var eligible = documents.values().stream().filter(order -> ("APPROVED".equals(order.getStatus())
                || "FINANCED".equals(order.getStatus())) && !"PENDING".equals(order.getAdjustmentStatus()))
                .map(TradeOrderEntity::getId).toList();
        if (eligible.isEmpty()) return Map.of();
        // sales_production 主键即真实生产行键，禁止按款色、数量或列表顺序推断。
        return ownedTargetLinks(doc.salesId, productionLinks.selectList(Wrappers.lambdaQuery(SalesProduction.class)
                .in(SalesProduction::getProductionId, eligible)));
    }

    /** 先查全目标关联，再按原销售单核实。混入其他销售行或关联不唯一时整张目标不可带入。 */
    static Map<Long, SalesProduction> ownedTargetLinks(Long salesId, List<SalesProduction> links) {
        var excluded = new HashSet<Long>();
        var candidates = new HashMap<Long, SalesProduction>();
        for (var row : links) {
            if (row.getId() == null || row.getSalesLineId() == null || !salesId.equals(row.getSalesId())) {
                excluded.add(row.getProductionId());
                continue;
            }
            var other = candidates.putIfAbsent(row.getSalesLineId(), row);
            if (other != null) {
                excluded.add(row.getProductionId());
                excluded.add(other.getProductionId());
            }
        }
        candidates.values().removeIf(row -> excluded.contains(row.getProductionId()));
        return candidates;
    }

    /** 只有同时允许查看生产厂和在外协加工单选择厂家时，才按可转出的生产单查厂。 */
    private Map<Long, String> noticeFactories(Collection<SalesProduction> links, Map<Long, TradeOrderEntity> targets) {
        if (links.isEmpty() || RequestUtil.getInterfaceEntry() != ApiEntryEnum.ADMIN || RequestUtil.getOpenAccount() != null
                || !fields.canView("productionOrder", "factoryId") || !fields.canEdit("cooperationProcessCreate", "factoryId")
                || !fields.canView("cooperationProcess", "factoryId")) return Map.of();
        var keys = links.stream().map(SalesProduction::getProductionId).map(targets::get).filter(Objects::nonNull)
                .map(TradeOrderEntity::getFactoryId).filter(Objects::nonNull).collect(Collectors.toSet());
        return keys.isEmpty() ? Map.of() : cooperation.getObject().noticeFactories(keys);
    }

    /**
     * 同厂分单在批量保存事务中再次核对通知归属、销售行关系及生产单版本，按真实生产单返回完整配码行键。
     * 锁顺序与通知撤转一致。生产单范围、调整状态、目标工厂任一变化都不允许部分保存。
     *
     * @param id 已保存的生产通知主键
     * @param version 经办人打开通知时的版本
     * @param factoryId 选定的实际加工厂
     * @param versions 本次明确选中的生产单与各自版本
     * @return 生产单与生产行主键的对应关系
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Map<Long, Set<Long>> lockFactoryBatch(Long id, Integer version, Long factoryId, Map<Long, Integer> versions) {
        permit(RequestUtil.getInterfaceEntry() == ApiEntryEnum.ADMIN && RequestUtil.getOpenAccount() == null
                && granted("order:custom:query") && List.of("kind", "status", "lines", "salesId", "salesLineId", "skuId", "productionId")
                .stream().allMatch(this::view));
        check(versions.size() >= 2 && versions.size() <= 30, "按厂分单须选择 2 至 30 张生产单");
        var notice = get(id, true);
        check("NOTICE".equals(notice.kind) && notice.salesId != null && Objects.equals(notice.version, version)
                && ("PRODUCED".equals(notice.status) || "PART_PRODUCED".equals(notice.status)), "生产通知状态或版本已变化");
        permit(salesSources(List.of(notice)).containsKey(notice.salesId));
        var all = rows(id);
        var styles = all.stream().map(CustomOrderLine::getSkuId).distinct().toList();
        permit(!styles.isEmpty() && products(styles, false).size() == styles.size());
        var selected = all.stream().filter(row -> row.productionId != null && versions.containsKey(row.productionId)).toList();
        check(selected.stream().map(CustomOrderLine::getProductionId).collect(Collectors.toSet()).equals(versions.keySet()),
                "选择的生产单不属于当前通知");
        var query = Wrappers.lambdaQuery(TradeOrderEntity.class)
                .select(TradeOrderEntity::getId, TradeOrderEntity::getVersion, TradeOrderEntity::getFactoryId,
                        TradeOrderEntity::getStatus, TradeOrderEntity::getAdjustmentStatus)
                .in(TradeOrderEntity::getId, versions.keySet()).eq(TradeOrderEntity::getKind, "PRODUCTION_ORDER")
                .orderByAsc(TradeOrderEntity::getId);
        var documents = targets.selectList(scopes.query(query, DataScopeTypeEnum.PRODUCTION_ORDER,
                TradeOrderEntity::getDepartmentId).last("FOR UPDATE")).stream()
                .collect(Collectors.toMap(TradeOrderEntity::getId, Function.identity()));
        verifyFactoryTargets(documents, versions, factoryId);
        var links = transferLinks(notice, documents);
        verifyTargetLinks(notice.salesId, selected, List.copyOf(links.values()));
        permit(noticeFactories(links.values(), documents).containsKey(factoryId));
        return links.values().stream().collect(Collectors.groupingBy(SalesProduction::getProductionId,
                Collectors.mapping(SalesProduction::getId, Collectors.toSet())));
    }

    /** 同名工厂、相同订单号或相同款号均不能替代来源主键。 */
    static void verifyFactoryTargets(Map<Long, TradeOrderEntity> targets, Map<Long, Integer> versions, Long factoryId) {
        permit(targets.keySet().equals(versions.keySet()));
        check(factoryId != null && targets.values().stream().allMatch(row -> factoryId.equals(row.getFactoryId())
                && row.getVersion() != null && row.getVersion().equals(versions.get(row.getId()))
                && ("APPROVED".equals(row.getStatus()) || "FINANCED".equals(row.getStatus()))
                && !"PENDING".equals(row.getAdjustmentStatus())), "生产单工厂、版本、审核或调整状态已变化");
    }

    /**
     * 展示当前可见款号的历史技术资料。
     * 执行流程：与原单可见明细取交集 -> 仅有附件权时重查当前文件关系 -> 分组裁剪输出。
     * @param saved 当前单据保存的各款原生资料
     * @param visible 当前有权查看的款色码
     * @return 每款一次的受控资料，不暴露隐藏组和其他款号
     */
    private List<Map<String,Object>> renderTechnical(List<Technical> saved, Collection<ProductCustomerPriceVO> visible) {
        // 复用明细已校验的款号编码，同款多个色码仅展示一次。
        var names = visible.stream().collect(Collectors.toMap(ProductCustomerPriceVO::getItemId,
                ProductCustomerPriceVO::getItemCode,(a,b) -> a));
        // 编辑过的草稿可能已移除某款，不能从旧资料中看到移除的款号。
        var allowed = saved.stream().filter(item -> names.containsKey(item.itemId())).toList();
        // 查看某组不代表有其他组的权限。
        var groups = TECH_GROUPS.stream().filter(key -> fields.canView("productItem",key)).collect(Collectors.toSet());
        if (allowed.isEmpty() || groups.isEmpty()) return List.of();
        // 只在存在可读附件时额外查询绑定。
        Map<Long,List<FileVO>> previews = Map.of();
        if (groups.contains("attachments") && allowed.stream().anyMatch(row -> !row.attachments().isEmpty())) {
            // 当前绑定用于撤权校验，技术说明等业务内容仍展示原值。
            var live = technical.selectByIds(allowed.stream().map(Technical::itemId).toList()).stream()
                    .collect(Collectors.toMap(ProductItemTechEntity::getId,Function.identity()));
            // 对撤回或移除的文件不提供预览。
            previews = resolveTechnicalFiles(allowed,live,false);
        }
        // 使用原定制单已授权字典的投影方式，未授权的字段完全缺键。
        var result = new ArrayList<Map<String,Object>>();
        for (var item : allowed) {
            // 当前可见款号及带入时版本为核对依据。
            var entry = new LinkedHashMap<String,Object>();
            entry.put("itemCode",names.get(item.itemId()));
            entry.put("version",item.version());
            // 仅输出有权的原生资料，缺组时不回退到实时值。
            if (groups.contains("measurements")) entry.put("measurements",item.measurements());
            if (groups.contains("crafts")) entry.put("crafts",item.crafts());
            if (groups.contains("operations")) entry.put("operations",item.operations());
            if (groups.contains("attachments")) entry.put("attachmentFiles",previews.getOrDefault(item.itemId(),List.of()));
            result.add(entry);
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

    /**
     * 核对原单范围 -> 按当前字段权取可见类型 -> 只返回最近百条操作及发生时间。
     * @param id 原单主键
     * @return 当前用户可见的变更摘要
     */
    public List<CustomOrderVO.History> history(Long id) {
        // 保持原单、审计和状态的查看要求，类型不可见时仍可核对动作。
        permit(granted("order:custom:query") && granted("support:dataChangeLog:query") && view("status"));
        // 原单创建后类型不可变，先核对读取范围，再决定是否向当前查看者展示类型。
        var doc = get(id,false);
        var kind = view("kind") ? doc.kind : null;
        // 同一主键在不同模块可能重复，始终按业务类型和原单键共同查询。
        var query = new DataChangeLogQueryDTO();
        query.setBusinessType(DataChangeLogBusinessTypeEnum.ORDER_CUSTOM_VALUE);
        query.setTargetDataId(doc.id);
        // 摘要只做读取时的文案整理，不修改审计原文。
        return logs.queryByTarget(new Page<>(1,100,false),query).stream()
                .map(row -> new CustomOrderVO.History(row.getOccurTime(),historyOperation(kind,row.getOperation()))).toList();
    }

    /**
     * 精确识别新旧固定动作 -> 有类型查看权时标明单据种类 -> 其他历史文案原样保留。
     * @param kind 原单类型，无查看权时传空
     * @param operation 审计中保存的原始动作
     * @return 仅供原单变更记录使用的动作文字
     */
    static String historyOperation(String kind, String operation) {
        // 旧版在动作后直接拼接整个模块名。只处理已知组合，避免截断其他记录。
        for (var action : Action.values()) {
            if (action.title.equals(operation) || (action.title + DataChangeLogBusinessTypeEnum.ORDER_CUSTOM.getDesc()).equals(operation)) {
                // 类型未授权或无法识别时仅保留固定动作，禁止以内部代码代替名称。
                var label = kind == null ? null : KINDS.get(kind);
                return label == null ? action.title : label + " · " + action.title;
            }
        }
        return operation;
    }

    /** 冻结动作、版本及状态 -> 仅在事务成功提交后投递审计，失败整单不留成功记录。 */
    private void record(CustomOrder doc,Action action,String previous) {
        var type = action == Action.add ? DataChangeLogActionEnum.INSERT : DataChangeLogActionEnum.UPDATE;
        var source = RequestUtil.getOpenAccount() == null ? AuditChangeSourceTypeEnum.HUMAN : AuditChangeSourceTypeEnum.THIRD_PARTY;
        // 业务类型已由事件独立记录。动作及摘要不固化查看权限可能变化的单据类型。
        var operation = action.title;
        var changes = new ArrayList<AuditFieldChange>();
        changes.add(AuditFieldChange.builder().field("version").label("版本")
                .before(action == Action.add ? null : Integer.toString(doc.version-1)).after(doc.version.toString()).build());
        if (!Objects.equals(previous,doc.status)) changes.add(AuditFieldChange.builder().field("status").label("状态")
                .before(previous).after(doc.status).build());
        var event = new DataChangeAuditEventCommand(AuditContextHolder.get(),doc.id,DataChangeLogBusinessTypeEnum.ORDER_CUSTOM_VALUE,
                type.getValue(),source.getValue(),null,operation,null,null,null,null,operation,changes);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            /** 成功提交后投递一次。 */
            @Override public void afterCommit() {
                publisher.publish(event);
            }
        });
    }

    /**
     * 登记定制单与生产通知的只读扩展来源。
     * 执行流程：选定本服务拥有的主档 -> 返回固定来源集合。
     * @return 可复用现有范围校验的来源
     */
    @Override
    public Set<PageModule> referenceModules() {
        // 仅声明业务归属，注册阶段不读取用户、设计或业务资料。
        return Set.of(PageModule.orderCustom);
    }

    /**
     * 验证定制单与生产通知主键所属的可见记录。
     * 执行流程：复核定制入口及单头查看范围 -> 空请求只校验授权 -> 有键时只交付定制单键，不返回销售单和客户资料。
     * @param module 固定的本地业务资源
     * @param ids 公共入口已去重、限量的来源主键
     * @return 授权范围内仍存在的本地记录键
     * @throws BusinessException 入口不匹配或缺少原业务读取权限时拒绝
     */
    @Override
    public Collection<Long> referenceIds(PageModule module, List<Long> ids) {
        // 与定制单详情保持相同的查看权，销售原单及其明细扩展不在本入口读取。
        permit(module == PageModule.orderCustom && granted(module.queryPermission()));
        if (ids.isEmpty()) return List.of();
        // 定制单、生产定制单和生产通知共用一份单头，不使用目标生产单主键。
        var query = Wrappers.lambdaQuery(CustomOrder.class).select(CustomOrder::getId).in(CustomOrder::getId, ids);
        // 仅复用原单详情允许的查看范围，包括明确授予的本人关联只读权。
        return orders.selectList(scopes.read(query, ORDER_CUSTOM, CustomOrder::getDepartmentId))
                .stream().map(CustomOrder::getId).toList();
    }
}
