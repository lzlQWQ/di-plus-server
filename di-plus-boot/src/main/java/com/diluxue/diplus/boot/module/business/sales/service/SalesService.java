package com.diluxue.diplus.boot.module.business.sales.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.boot.module.business.customer.constant.CustomerStatusEnum;
import com.diluxue.diplus.boot.module.business.customer.dao.CustomerArchiveDao;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.order.custom.service.CustomOrderService;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductCustomerPriceDao.Visibility;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductCustomerPriceVO;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemPolicyService;
import com.diluxue.diplus.boot.module.business.sales.domain.dto.SalesQueryDTO;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesProduction;
import com.diluxue.diplus.boot.module.business.sales.dao.SalesLineDao;
import com.diluxue.diplus.boot.module.business.sales.dao.SalesOrderDao;
import com.diluxue.diplus.boot.module.business.sales.domain.dto.SalesUpdateDTO;
import com.diluxue.diplus.boot.module.business.sales.domain.dto.SalesCorrectionDTO;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesLine;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesOrder;
import com.diluxue.diplus.boot.module.business.sales.domain.vo.SalesVO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

import static com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum.SALES_ORDER;

/** 销售单按客户、店铺和订单明细核算，库存和价格不从文字猜配。 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SalesService {
    public static final List<String> TRANSITIONS = List.of("approve","unapprove","close","reopen","void",
            "submit","withdraw","finance","unfinance");
    private static final String RESOURCE = "salesOrder";
    /** MySQL ER_LOCK_NOWAIT 可能未被驱动翻译为 Spring 锁冲突异常。 */
    private static final int ER_LOCK_NOWAIT = 3572;
    public static final Set<String> HEAD = Set.of("date","dueDate","shop","customerId","remark");
    public static final Set<String> LINE = Set.of("skuId","po","quantity","price","lineRemark");
    private final com.diluxue.diplus.boot.module.business.finance.dao.FinanceDocumentDao financeDocuments;
    private final SalesOrderDao orders;
    private final SalesLineDao lines;
    private final CustomerArchiveDao customers;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final FieldAccess fields;
    private final SnowflakeIdGenerator ids;
    private final BizNoUtil numbers;
    private final PageDesignService design;
    private final SalesAudit audit;
    /** 配货服务也引用销售校验，在业务流转时再解析编排器。 */
    private final org.springframework.beans.factory.ObjectProvider<SalesAutomation> automation;
    private final SalesCosts costs;
    @jakarta.annotation.Resource
    private ProductItemPolicyService itemPolicy;
    private final org.springframework.beans.factory.ObjectProvider<CustomOrderService> custom;

    static void check(boolean ok, String message) {
        if (!ok) throw new BusinessException(UserErrorCode.PARAM_ERROR, message);
    }

    static void permit(boolean ok) {
        if (!ok) throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对销售订单、来源及字段权限");
    }

    boolean granted(String key) {
        var user = RequestUtil.getRequestUser();
        var rights = RequestUtil.getUserPermission();
        return user != null && Boolean.TRUE.equals(user.getAdministratorFlag())
                || rights != null && rights.getPermissionList() != null && rights.getPermissionList().contains(key);
    }

    /** 始终核对入口查询权和当前动作授权。 */
    public void require(String action) {
        permit(granted("sales:order:query") && granted("sales:order:" + action));
    }

    private boolean sees(String resource, String... keys) {
        return Arrays.stream(keys).allMatch(k -> fields.canView(resource,k));
    }

    /** 关联文本与衍生金额不得绕过原字段和来源字段。 */
    public boolean authorized(String key) {
        return switch (key) {
            case "costMaterialName" -> authorized("costMaterialId");
            case "costMaterialId" -> sees(RESOURCE, "costs", key)
                    && Arrays.stream(MaterialArchive.values()).anyMatch(this::canReadMaterial);
            case "costItem","costQuantity","costPrice","costRemark" -> sees(RESOURCE,"costs",key);
            case "costAmount","costTotal" -> sees(RESOURCE,"costs",key,"costQuantity","costPrice");
            case "estimatedProfit" -> sees(RESOURCE,key) && authorized("costTotal") && authorized("totalAmount");
            case "customerName" -> authorized("customerId");
            case "customerId" -> sees(RESOURCE,key) && granted("customer:archive:query") && sees("customer","name");
            case "skuId" -> sees(RESOURCE,"lines",key) && granted("product:item:query") && granted("product:barcode:query")
                    && sees("productItem","code","colors","sizes","skus")
                    && sees("productBarcode","itemId","itemColorId","itemSizeId");
            case "styleCode","color","size","skuLabel" -> authorized("skuId");
            case "styleName" -> authorized("skuId") && sees("productItem","name");
            case "brandName" -> authorized("skuId") && sees("productBarcode","itemBrandId")
                    && sees("productItem","brands") && granted("product:brand:query") && sees("productBrand","name");
            case "subItemCode","barcode" -> authorized("skuId") && sees("productBarcode",key);
            case "totalAmount","amount" -> sees(RESOURCE,key,"lines","quantity","price");
            case "totalQuantity","used","available" -> sees(RESOURCE,key,"lines","quantity")
                    && (!"available".equals(key) || sees(RESOURCE,"used","status","lineClosed"));
            case "financeApproved" -> sees(RESOURCE, "status", key);
            case "styleFinanceApproved" -> authorized("financeApproved") && sees(RESOURCE,"lines",key);
            case "styleApproved","lineClosed" -> sees(RESOURCE,"lines","status",key);
            case "po","quantity","price","lineRemark" -> sees(RESOURCE,"lines",key);
            default -> sees(RESOURCE,key);
        };
    }

    /** 物料投影需同时具备档案查询与编码名称权限。 */
    boolean canReadMaterial(MaterialArchive type) {
        return granted(type.permission + "query") && sees(type.resource, "code", "name");
    }

    List<ProductCustomerPriceVO> products(Collection<Long> keys, String word, boolean active, boolean lock, boolean exact) {
        if (!authorized("skuId") || keys != null && keys.isEmpty()) return List.of();
        var visibility = new Visibility(authorized("brandName") ? resolver.resolve(DataScopeTypeEnum.PRODUCT_BRAND) : null,
                authorized("subItemCode"), false, null);
        return lines.skus(resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM),visibility,keys,word,active,lock,
                authorized("barcode"),authorized("styleName"),exact);
    }

    /** 生产单追溯销售规格也必须经过销售来源和审码后的条码查看授权。 */
    public boolean canReadProductionSource() {
        // 不因取得生产明细路由就给外部应用增加销售条码读取能力。
        return RequestUtil.getOpenAccount() == null && granted("sales:order:query") && authorized("barcode");
    }

    /**
     * 有效转产行 → 可见销售单及原行 → 仍属于同一款的已审销售条码。
     * 该值是销售档案当前条码，不写入生产订单的原规格快照。
     *
     * @param rows 已按生产订单范围加载的原始明细
     * @return 生产行主键对应的可见销售条码
     */
    public Map<Long, String> productionSourceBarcodes(Collection<OrderLineEntity> rows) {
        if (rows.isEmpty() || !canReadProductionSource()) return Map.of();
        var targets = rows.stream().filter(row -> row.getId() != null && row.getItemId() != null)
                .collect(Collectors.toMap(OrderLineEntity::getId, row -> row));
        if (targets.isEmpty()) return Map.of();
        var links = lines.productionSources(targets.keySet()).stream()
                .filter(link -> targets.containsKey(link.getId()) && link.getProductionId() != null
                        && link.getProductionId().equals(targets.get(link.getId()).getOrderId())).toList();
        if (links.isEmpty()) return Map.of();
        RequestUtil.requireOpenRoute("GET /openapi/sales/order/{id}");
        var ids = links.stream().map(SalesProduction::getSalesId).collect(Collectors.toSet());
        var ordersRead = orders.selectList(query(true).select(SalesOrder::getId).in(SalesOrder::getId, ids))
                .stream().map(SalesOrder::getId).collect(Collectors.toSet());
        var keys = links.stream().filter(link -> ordersRead.contains(link.getSalesId()))
                .map(SalesProduction::getSalesLineId).collect(Collectors.toSet());
        if (keys.isEmpty()) return Map.of();
        var sources = lines.selectList(Wrappers.lambdaQuery(SalesLine.class)
                .select(SalesLine::getId, SalesLine::getOrderId, SalesLine::getSkuId)
                .in(SalesLine::getOrderId, ordersRead).in(SalesLine::getId, keys)).stream()
                .collect(Collectors.toMap(SalesLine::getId, row -> row));
        var products = products(sources.values().stream().map(SalesLine::getSkuId).distinct().toList(),
                null, false, false, false).stream().collect(Collectors.toMap(ProductCustomerPriceVO::getSkuId, row -> row));
        var result = new HashMap<Long, String>();
        for (var link : links) {
            var source = sources.get(link.getSalesLineId());
            if (source == null || !source.orderId.equals(link.getSalesId())) continue;
            var product = products.get(source.skuId);
            if (product != null && targets.get(link.getId()).getItemId().equals(product.getItemId())
                    && product.getBarcode() != null && !product.getBarcode().isBlank()) {
                result.put(link.getId(), product.getBarcode());
            }
        }
        return result;
    }

    List<CustomerArchiveEntity> clients(Collection<Long> keys, String word, boolean active, boolean lock, boolean exact) {
        if (!authorized("customerId") || keys != null && keys.isEmpty()) return List.of();
        var q = Wrappers.lambdaQuery(CustomerArchiveEntity.class).select(CustomerArchiveEntity::getId, CustomerArchiveEntity::getName)
                .eq(active,CustomerArchiveEntity::getStatus,1).in(keys != null,CustomerArchiveEntity::getId,keys)
                .eq(exact,CustomerArchiveEntity::getName,word)
                .like(!exact && word != null,CustomerArchiveEntity::getName,word).orderByAsc(CustomerArchiveEntity::getId);
        if (keys == null) q.last("LIMIT 100");
        else if (lock) q.last("FOR SHARE");
        return customers.selectList(q);
    }

    Map<String,Object> identity(ProductCustomerPriceVO sku) {
        Map<String,Object> data = new LinkedHashMap<>();
        data.put("skuId",sku.getSkuId().toString());
        data.put("styleCode",sku.getItemCode());
        data.put("color",sku.getColorName());
        data.put("size",sku.getSizeName());
        if (authorized("styleName")) data.put("styleName",sku.getItemName());
        if (authorized("brandName")) data.put("brandName",sku.getBrandName());
        if (authorized("subItemCode")) data.put("subItemCode",sku.getSubItemCode());
        if (authorized("barcode")) data.put("barcode",sku.getBarcode());
        data.put("skuLabel",List.of("styleCode","styleName","color","size","brandName","subItemCode","barcode").stream()
                .map(data::get).filter(Objects::nonNull).map(Object::toString).filter(s -> !s.isBlank()).collect(Collectors.joining(" · ")));
        return data;
    }

    /** 订单的客户与规格选项返回同一格式，选择已停用项时拒绝。 */
    public List<Map<String,Object>> options(String field, String keyword, Long id) {
        require("query");
        permit(Set.of("skuId","customerId","costMaterialId").contains(field) && authorized(field));
        var keys = id == null ? null : List.of(id);
        String word = clean(keyword,150);
        if ("costMaterialId".equals(field)) return costs.options(this, word, id);
        if (field.equals("customerId")) return clients(keys,word,true,false,false).stream()
                .map(c -> Map.<String,Object>of("id",c.getId().toString(),"label",c.getName(),"customerName",c.getName())).toList();
        return products(keys,word,true,false,false).stream().map(s -> {
            var m = identity(s);
            // 规格选中后仅按该行真实款主键调用定价候选，禁止用显示值解析款号。
            m.put("itemId", s.getItemId().toString());
            m.put("id",m.get("skuId"));
            m.put("label",m.get("skuLabel"));
            return m;
        }).toList();
    }

    /** 只接受唯一精确匹配，不能在分页结果中任取首行。 */
    public String importReference(String key,String text) {
        require("import");
        permit(authorized(key));
        if (text == null || text.isBlank()) return null;
        if ("customerId".equals(key)) {
            var matches = clients(null,text,true,false,true);
            return matches.size()==1 ? matches.getFirst().getId().toString() : null;
        }
        permit("skuId".equals(key) && authorized("barcode"));
        var matches = products(null,text,true,false,true);
        return matches.size()==1 ? matches.getFirst().getSkuId().toString() : null;
    }

    LambdaQueryWrapper<SalesOrder> query(boolean read) {
        require("query");
        var q = Wrappers.lambdaQuery(SalesOrder.class);
        return read ? scopes.read(q,SALES_ORDER,SalesOrder::getDepartmentId,SalesOrder::getCreateBy)
                : scopes.query(q,SALES_ORDER,SalesOrder::getDepartmentId,SalesOrder::getCreateBy);
    }

    SalesOrder get(Long id, boolean lock) {
        var q = query(!lock).eq(SalesOrder::getId,id);
        if (lock) q.last("FOR UPDATE");
        var doc = orders.selectOne(q);
        check(doc != null, "订单不存在或不可见");
        return doc;
    }

    /**
     * 核对查询权 -> 限定单头及操作范围 -> 库存持锁后非阻塞反查，避免与销售结案调拨互等。
     *
     * @param id 库存明细关联的销售单主键
     * @return 当前事务锁定的销售单，冲突时中断本次库存操作
     */
    SalesOrder lockForStock(Long id) {
        // 只接受可办理范围，禁止通过库存侧取得额外的关联只读范围。
        require("query");
        var query = Wrappers.lambdaQuery(SalesOrder.class).eq(SalesOrder::getId, id);
        try {
            // 锁与读取同一条语句完成，保证预发件码使用最新版本。
            var order = orders.lockForStock(scopes.query(query, SALES_ORDER, SalesOrder::getDepartmentId));
            check(order != null, "订单不存在或不可见");
            return order;
        } catch (DataAccessException ex) {
            // 保留其他数据库异常，避免掩盖 SQL 或连接错误。
            if (!(ex instanceof PessimisticLockingFailureException)
                    && !(ex.getMostSpecificCause() instanceof SQLException sql && sql.getErrorCode() == ER_LOCK_NOWAIT)) {
                throw ex;
            }
            log.warn("库存操作锁定销售订单冲突，订单ID={}", id);
            throw new BusinessException(UserErrorCode.AUTHORIZATION_CONFLICT, "销售订单正在办理，请刷新后重试");
        }
    }

    List<SalesLine> children(Long id) {
        return lines.selectList(Wrappers.lambdaQuery(SalesLine.class).eq(SalesLine::getOrderId,id).orderByAsc(SalesLine::getSeq));
    }

    /** 加入授权扩展条件 -> 若涉及明细，要求全部规格可见并启用来源投影。 */
    private boolean restrict(LambdaQueryWrapper<SalesOrder> q, String raw) {
        // 动态值包含、组选项及同一明细行筛选统一使用页面设计能力。
        design.restrict(q, RESOURCE, raw);
        // 明细动态值不可用于推断不可见规格。
        var filters = design.filters(RESOURCE, raw).stream().map(v -> v.code()).collect(Collectors.toSet());
        var groups = design.schema(RESOURCE).fields().stream()
                .filter(v -> v.field().detail() && filters.contains(v.field().code()))
                .map(v -> v.field().anchor()).collect(Collectors.toSet());
        if (groups.isEmpty()) return false;
        if (groups.contains("rows.costs")) {
            permit(authorized("costs"));
            costs.restrict(this, q, resolver);
        }
        if (groups.contains("rows.lines")) permit(authorized("lines"));
        q.apply("all_lines_visible = 1");
        return true;
    }

    /** 应用销售范围及查询区 -> 校验并叠加表头 -> 合计或明细筛选查完整来源，其余查单表 -> 同序分页。 */
    private Page<SalesOrder> search(SalesQueryDTO input, boolean export) {
        var q = query(true);
        if (input.getKeyword()!=null && !input.getKeyword().isBlank()) {
            permit(authorized("number"));
            q.like(SalesOrder::getNumber,input.getKeyword().trim());
        }
        if (input.getShop()!=null && !input.getShop().isBlank()) {
            permit(authorized("shop"));
            q.like(SalesOrder::getShop,input.getShop().trim());
        }
        if (input.getCustomerId()!=null) {
            permit(!clients(List.of(input.getCustomerId()),null,false,false,false).isEmpty());
            q.eq(SalesOrder::getCustomerId,input.getCustomerId());
        }
        if (input.getStatus()!=null && !input.getStatus().isBlank()) {
            permit(authorized("status"));
            q.eq(SalesOrder::getStatus,input.getStatus());
        }
        if (input.getStartDate()!=null || input.getEndDate()!=null) {
            permit(authorized("date"));
            q.ge(input.getStartDate()!=null,SalesOrder::getDate,input.getStartDate())
                    .le(input.getEndDate()!=null,SalesOrder::getDate,input.getEndDate());
        }
        // 先验证单头字段和依赖的关联查看权，禁止无权限条件进入数据查询。
        var headers = input.requestedHeaders();
        headers.forEach(key -> permit(authorized(key)));
        // 动态明细、数量、金额都依赖完整的可见规格集合。
        boolean detail = input.getExtensionFilter() != null && !input.getExtensionFilter().isBlank()
                && restrict(q, input.getExtensionFilter());
        boolean scoped = detail || headers.contains("totalAmount") || headers.contains("totalQuantity");
        if (scoped) permit(authorized("skuId"));
        // 表头为首排序，同值保留创建时间和主键倒序。
        if (!headers.isEmpty()) input.applyHeaders(q);
        q.orderByDesc(SalesOrder::getCreateTime, SalesOrder::getId);
        // 导出使用完整条件从第一页读取，原 1000 单上限由调用方检查。
        var page = new Page<SalesOrder>(export ? 1 : input.getPageNum(), export ? 1001 : input.getPageSize());
        if (!scoped) return orders.selectPage(page, q);
        // 授权表达式与详情读取规格的品牌和子款来源一致。
        var visibility = new Visibility(authorized("brandName") ? resolver.resolve(DataScopeTypeEnum.PRODUCT_BRAND) : null,
                authorized("subItemCode"), false, null);
        return orders.selectScopedPage(page, q, resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM), visibility);
    }

    void project(Map<String,Object> target, Object source, String... keys) {
        var reader = new BeanWrapperImpl(source);
        for (String key : keys) if (authorized(key)) {
            var v = reader.getPropertyValue(key);
            if (v != null) target.put(key,v instanceof BigDecimal n ? n.toPlainString() : v instanceof java.time.LocalDateTime t ? t.toString().replace('T',' ') : v.toString());
        }
    }

    Map<Long,BigDecimal> used(List<Long> keys,Long exclude) {
        if (keys.isEmpty()) return Map.of();
        return lines.occupied(keys,exclude).stream().collect(Collectors.toMap(SalesLine::getId,SalesLine::getQuantity));
    }

    private List<Map<String,Object>> output(List<SalesOrder> docs,boolean details) {
        if (docs.isEmpty()) return List.of();
        if (docs.size()>50) {
            // 每批最多 25,000 个行键，避免突破数据库预处理参数上限。
            List<Map<String,Object>> result = new ArrayList<>();
            for (int from=0; from<docs.size(); from+=50) {
                result.addAll(output(docs.subList(from,Math.min(docs.size(),from+50)),details));
            }
            return result;
        }
        design.fill(RESOURCE,docs);
        var names = clients(docs.stream().map(SalesOrder::getCustomerId).distinct().toList(),null,false,false,false)
                .stream().collect(Collectors.toMap(CustomerArchiveEntity::getId,CustomerArchiveEntity::getName));
        var condition = Wrappers.lambdaQuery(SalesLine.class)
                .in(SalesLine::getOrderId,docs.stream().map(SalesOrder::getId).toList()).orderByAsc(SalesLine::getSeq);
        if (!details) condition.select(SalesLine::getOrderId,SalesLine::getSkuId);
        List<SalesLine> rows = authorized("skuId") && (details || authorized("totalQuantity") || authorized("totalAmount"))
                ? lines.selectList(condition) : List.of();
        var grouped = rows.stream().collect(Collectors.groupingBy(SalesLine::getOrderId));
        var skus = products(rows.stream().map(SalesLine::getSkuId).distinct().toList(),null,false,false,false)
                .stream().collect(Collectors.toMap(ProductCustomerPriceVO::getSkuId,this::identity));
        var quantities = details ? used(rows.stream().map(SalesLine::getId).toList(),null) : Map.<Long,BigDecimal>of();
        List<Map<String,Object>> result = new ArrayList<>();
        for (var doc : docs) {
            Map<String,Object> data = new LinkedHashMap<>();
            data.put("id",doc.id.toString());
            data.put("version",doc.version);
            data.put("extensions",doc.extensions);
            project(data,doc,"number","date","status","financeApproved","dueDate","shop","remark","totalQuantity","totalAmount","createTime","updateTime");
            if (names.containsKey(doc.customerId)) {
                data.put("customerId",doc.customerId.toString());
                data.put("customerName",names.get(doc.customerId));
            }
            var all = grouped.getOrDefault(doc.id,List.of());
            var children = all.stream().filter(row->skus.containsKey(row.skuId)).toList();
            if (children.isEmpty() || children.size()!=all.size()) {
                data.remove("totalQuantity");
                data.remove("totalAmount");
            }
            if (details && authorized("lines")) {
                design.fillRows(RESOURCE,doc.id,"lines",children,SalesLine::getId);
                List<Map<String,Object>> rendered = new ArrayList<>();
                for (var row : children) {
                    Map<String,Object> m = new LinkedHashMap<>();
                    m.put("id",row.id.toString());
                    m.put("rowExtensions",row.rowExtensions);
                    if (skus.containsKey(row.skuId)) m.putAll(skus.get(row.skuId));
                    project(m,row,"po","quantity","price","amount","lineRemark","lineClosed");
                    // 历史整单审核没有逐款标记，直接按已审单头显示，避免篡改历史行。
                    if (authorized("styleApproved")) m.put("styleApproved", Boolean.toString(
                            Set.of("APPROVED", "CLOSED").contains(doc.status) || Boolean.TRUE.equals(row.styleApproved)));
                    if (authorized("styleFinanceApproved")) m.put("styleFinanceApproved", Boolean.toString(
                            Boolean.TRUE.equals(doc.financeApproved) || Boolean.TRUE.equals(row.styleFinanceApproved)));
                    var consumed = quantities.getOrDefault(row.id,BigDecimal.ZERO);
                    if (authorized("used")) m.put("used",consumed.toPlainString());
                    if (authorized("available")) m.put("available","APPROVED".equals(doc.status) && !Boolean.TRUE.equals(row.lineClosed)
                            ? row.quantity.subtract(consumed).toPlainString() : "0");
                    rendered.add(m);
                }
                data.put("lines",rendered);
            }
            result.add(data);
        }
        if (details && authorized("costs")) costs.fill(this, docs, result);
        return result;
    }

    /** 款号反查。限定可读规格后，在原销售订单范围内按单头分页，多个款色码只计一次。 */
    public SalesVO.Listing styleUsage(Long styleId, SalesQueryDTO input) {
        require("query");
        permit(styleId != null && authorized("number") && authorized("skuId"));
        var headers = input.requestedHeaders();
        headers.forEach(key -> permit(authorized(key)));
        var visibility = new Visibility(authorized("brandName") ? resolver.resolve(DataScopeTypeEnum.PRODUCT_BRAND) : null,
                authorized("subItemCode"), false, null);
        var skus = lines.usageSkus(resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM), visibility, styleId);
        if (skus.isEmpty()) return new SalesVO.Listing(0, List.of());
        // 仅生成参数槽，规格主键由 MyBatis 绑定。EXISTS 过滤发生在单头计数和分页之前。
        var slots = new StringJoiner(",");
        for (int i = 0; i < skus.size(); i++) slots.add("{" + i + "}");
        var filter = Wrappers.lambdaQuery(SalesOrder.class)
                .exists("SELECT 1 FROM sales_order_line sl WHERE sl.order_id = sales_order.id"
                        + " AND sl.deleted = 0 AND sl.sku_id IN (" + slots + ")", skus.toArray());
        if (!headers.isEmpty()) input.applyHeaders(filter);
        filter.orderByDesc(SalesOrder::getCreateTime, SalesOrder::getId);
        var scoped = scopes.read(filter, SALES_ORDER, SalesOrder::getDepartmentId, SalesOrder::getCreateBy);
        var page = new Page<SalesOrder>(input.getPageNum(), input.getPageSize());
        // 金额与数量需复用整单规格可见性，避免通过表头反推已遮蔽的行。
        var result = headers.contains("totalAmount") || headers.contains("totalQuantity")
                ? orders.selectScopedPage(page, scoped, resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM), visibility)
                : orders.selectPage(page, scoped);
        return new SalesVO.Listing(result.getTotal(), output(result.getRecords(), false).stream().map(SalesVO::new).toList());
    }

    /**
     * 待预收来源及历史回显。普通范围读单，复用销售单完整规格和客户投影，
     * 指定主键时包括已关闭的历史来源。候选保留还有至少一分可预收的已审订单。
     */
    public List<Map<String, Object>> advanceSources(Collection<Long> ids, String keyword) {
        // 限制可作为预收来源的销售字段，候选不借用本人扩展权限。
        permit(List.of("number", "customerId", "status", "totalAmount", "skuId").stream().allMatch(this::authorized));
        if (ids != null && ids.isEmpty()) return List.of();
        // 先按销售单普通范围授权，再追加固定占用条件及候选条数上限。
        var order = query(false);
        if (ids != null) order.in(SalesOrder::getId, ids);
        else order.eq(SalesOrder::getStatus, "APPROVED")
                .gt(SalesOrder::getTotalAmount, BigDecimal.ZERO)
                .like(keyword != null && !keyword.isBlank(), SalesOrder::getNumber, keyword)
                .notExists("SELECT 1 FROM finance_advance_pool p WHERE p.sales_id=sales_order.id AND p.document_id IS NOT NULL"
                        + " AND sales_order.total_amount - (SELECT COALESCE(SUM(f.total_amount), 0) FROM finance_document f"
                        + " WHERE f.kind='advance' AND f.partner_type='CUSTOMER' AND f.partner_id=sales_order.customer_id"
                        + " AND f.advance_sales_id=p.sales_id AND f.deleted=0 AND f.status IN ('DRAFT','APPROVED','POSTED')) < 0.01")
                .last("LIMIT 100");
        order.orderByDesc(SalesOrder::getCreateTime, SalesOrder::getId);
        // 只返回客户和完整金额均已获授权的来源，防止缺明细时推断订单金额。
        return output(orders.selectList(order), false).stream()
                .filter(row -> row.get("customerName") != null && row.get("totalAmount") != null).toList();
    }

    /** 结案不撤销既有预收。作废、冲销时仍锁定原销售单，新增和修改继续使用 lockApproved。 */
    @Transactional(propagation = Propagation.MANDATORY)
    public void lockAdvanceRelease(Long id) {
        permit(authorized("status"));
        check(Set.of("APPROVED", "CLOSED").contains(get(id, true).status), "销售订单状态已变化");
    }

    public SalesVO.Listing page(SalesQueryDTO q) {
        var page = search(q,false);
        return new SalesVO.Listing(page.getTotal(),output(page.getRecords(),false).stream().map(SalesVO::new).toList());
    }
    public List<Map<String,Object>> export(SalesQueryDTO q) {
        require("export");
        var page = search(q,true);
        check(page.getTotal()<=1000,"单次最多导出 1000 张销售订单，请缩小查询条件");
        return output(page.getRecords(),true);
    }
    /**
     * 加载销售详情。执行流程：核对可见单头与明细 -> 无组成权限时保持原投影，
     * 否则按可见父行和规格补齐对应的套装信息 -> 返回当前授权内容。
     * @param id 销售单主键
     * @return 已按来源和销售订单授权裁剪的详情
     * @throws BusinessException 缺少销售查询权或原单不在范围内
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Map<String,Object> detail(Long id) {
        // 父行、组成及来源规格在同一快照内读取，避免修改期间拼入其他版本的来源。
        var data = output(List.of(get(id,false)),true).getFirst();
        if (authorized("subItems") && authorized("skuId") && data.get("lines") instanceof List<?> rows && !rows.isEmpty()) {
            // 仅把本次真实输出的父行与规格配对，历史子款不能借用另一可见行的规格。
            Map<String, String> parents = new HashMap<>();
            for (var row : rows) {
                if (row instanceof Map<?, ?> line && line.get("id") instanceof String lineId
                        && line.get("skuId") instanceof String skuId) {
                    // 行与规格保持十进制字符串，后续不按款号、颜色或尺码重建关联。
                    parents.put(lineId, skuId);
                }
            }
            // 组成服务另核对数量、款号范围和映射权限。
            data.put("subItems", custom.getObject().parts(id, parents));
        }
        return data;
    }

    /**
     * 加载已保存销售明细供工作簿使用，不将原实体直接返回调用方。
     * 执行流程：检查查询、工作簿及明细组权限 -> 按原范围查单 ->
     * 导入时额外要求可改草稿，导出时保留历史状态 -> 复核全部来源并按原行主键回填授权列。
     *
     * @param id 已保存销售订单主键
     * @param writing 为真时只解析草稿补丁，原单保存再加锁校验
     * @return 销售单及其完整可用明细
     * @throws BusinessException 单据、来源或字段无权，或草稿状态不符
     */
    @Transactional(readOnly = true)
    public SalesOrder rowWorkbook(Long id, boolean writing) {
        return rowWorkbook(id, "lines", writing);
    }

    /** 校验销售行或费用工作簿，单独加载所选分组和团队授权的原始行。 */
    @Transactional(readOnly = true)
    public SalesOrder rowWorkbook(Long id, String section, boolean writing) {
        // 仅凭工作簿权限不能越过销售查询权限或访问隐藏的明细组。
        require(writing ? "import" : "export");
        permit(Set.of("lines", "costs").contains(section) && authorized(section));
        // 排除仅通过人员关联可查看的单据，避免扩大批量导出和维护范围。
        var document = orders.selectOne(query(false).eq(SalesOrder::getId, id));
        check(document != null, "订单不存在或不可用");
        if (writing) {
            // 已审单的调价与调整是独立操作，工作簿不接受此类变更。
            require("update");
            writable(section, false);
            permit(authorized("status"));
            check("DRAFT".equals(document.status), "仅销售订单草稿可导入明细动态列");
        }
        // 按保存顺序整批读取，禁止只保留可见规格后将部分明细误当作整单。
        document.lines = children(id);
        // 与原单保存使用同一套客户及规格验证，预览要求来源仍可用。
        verifySources(document, document.lines, writing, false);
        // 行身份取自本单主键关系，不信任上传的顺序和显示说明。
        if ("costs".equals(section)) costs.load(this, document, writing, false, false);
        else design.fillRows(RESOURCE, id, "lines", document.lines, SalesLine::getId);
        // 日志仅标记读取的订单，明细值不记录。
        log.info("销售订单明细工作簿 - 读取原单, orderId: {}", id);
        return document;
    }

    /** 待预收关单状态归属原销售单，单独记录来源版本，不修改销售单版本。 */
    public void recordAdvancePool(Long id, Integer poolVersion, boolean closed) {
        // 只传递已锁定的来源标识和来源状态版本。
        var state = new SalesOrder();
        state.id = id;
        state.version = poolVersion;
        audit.record(state, closed ? "closeAdvance" : "reopenAdvance", null);
    }

    public List<SalesVO.History> history(Long id) {
        permit(authorized("status"));
        // 待预收状态记录只对同时拥有预收池查询及状态查看权限的人开放。
        boolean pool = granted("finance:advance:query") && granted("finance:advance:pool")
                && sees("financeAdvance", "poolClosed", "advanceSalesId");
        return audit.history(get(id,false).id).stream()
                .filter(item -> pool || !item.operation().contains("待预收")).toList();
    }

    void requireTransfer() {
        require("transfer");
        for (String key : List.of("status","number","customerId","lines","skuId","quantity","used","available")) permit(authorized(key));
    }

    /** 可打印的待装标签同时受原订单、款色码以及成品装箱件码查看权保护。 */
    void codeAccess(String operation) {
        require(operation);
        permit(granted("stock:packing:query") && sees("stockPacking", "pieces", "pieceCode", "sku", "quantity")
                && List.of("status", "number", "customerId", "skuId", "quantity", "lineClosed").stream().allMatch(this::authorized));
    }

    /** 不开放隐性补发，避免同件持有多个可用标签。 */
    static int issueQuantity(List<SalesLine> rows) {
        // 以原始明细为准，禁止对已关闭、非整件或存量待领件码重新签发。
        int total = 0;
        for (var row : rows) {
            check(!Boolean.TRUE.equals(row.lineClosed) && !pending(row), "存在已关闭行或未领用件码，请先核对");
            check(row.quantity.signum() > 0 && row.quantity.stripTrailingZeros().scale() <= 0
                    && row.quantity.compareTo(BigDecimal.valueOf(5000 - total)) <= 0, "预发件码仅支持整件订单，整单最多 5000 件");
            total += row.quantity.intValueExact();
        }
        check(total > 0, "订单没有可发件码的明细");
        return total;
    }

    /** 仅判断尚未分配给实物的码，已领用件码由装箱计划持有。 */
    static boolean pending(SalesLine row) {
        return row.pendingPieceCodes != null && !row.pendingPieceCodes.isEmpty();
    }

    /** 订单头锁下变更待分配标签，整单版本和审计与明细同一事务提交。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String changeCodes(SalesUpdateDTO.Transition input, boolean issue) {
        // 发码及清理使用不同的授权，清理不依赖当前客户仍启用。
        var action = issue ? "issueCodes" : "discardCodes";
        codeAccess(action);
        var doc = get(input.id(), true);
        check("APPROVED".equals(doc.status) && Objects.equals(doc.version, input.version()), "请选择当前版本的已审核销售订单");
        var rows = children(doc.id);
        verifySources(doc, rows, issue, true);
        if (issue) {
            permit(authorized("used"));
            var total = issueQuantity(rows);
            check(used(rows.stream().map(SalesLine::getId).toList(), null).values().stream().noneMatch(v -> v.signum() > 0),
                    "订单已有配货或出库，请在原库存单的装箱计划中发码");
            // 一次分配全单，保持行内发码顺序，库存装箱按该顺序领用。
            var codes = numbers.generateOrderNos(BizOrderTypeEnum.STOCK_PIECE, total).iterator();
            for (var row : rows) {
                row.pendingPieceCodes = new ArrayList<>();
                for (int i = 0; i < row.quantity.intValueExact(); i++) row.pendingPieceCodes.add(codes.next());
            }
        } else {
            check(rows.stream().anyMatch(SalesService::pending), "没有待装件码可作废");
        }
        for (var row : rows) {
            if (!pending(row)) continue;
            if (!issue) row.pendingPieceCodes = List.of();
            check(lines.updateById(row) == 1, "件码已变化，请刷新");
        }
        persist(doc, doc.status);
        audit.record(doc, action, doc.status);
        return doc.id.toString();
    }

    /**
     * 件码预览。执行流程：验证独立预览权及销售状态 -> 批量读取授权规格 ->
     * 跳过已领用的码，其余仅在管理端附可见规格键 -> 返回可领标签。
     * @param id 销售单主键
     * @return 有权查看的件码，不含销售行主键或客户资料
     * @throws BusinessException 无预览权、未审核或来源不可用
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<SalesVO.PieceCode> pieceCodes(Long id) {
        codeAccess("previewCodes");
        var doc = get(id, false);
        check("APPROVED".equals(doc.status), "请选择已审核销售订单");
        var rows = children(id);
        verifySources(doc, rows, false, false);
        // 批量取已授权的规格文字，禁止从未裁剪对象拼接标签。
        var names = products(rows.stream().map(SalesLine::getSkuId).distinct().toList(), null, false, false, false)
                .stream().collect(Collectors.toMap(ProductCustomerPriceVO::getSkuId, p -> identity(p).get("skuLabel").toString()));
        // 开放调用或缺少入口身份时保留原件码响应，不能通过代办员工取得管理端附加键。
        boolean admin = RequestUtil.getInterfaceEntry() == ApiEntryEnum.ADMIN && RequestUtil.getOpenAccount() == null;
        // 保持原件码次序，同一规格的多张码不重复发起来源查询。
        var labels = new ArrayList<SalesVO.PieceCode>();
        for (var row : rows) {
            if (!pending(row)) continue;
            // 授权规格查询有对应结果才附键，不能从标签、行序或条码文本反查。
            var name = names.get(row.skuId);
            // 无可见规格名或来源丢失时不得补键。
            var skuId = admin && name != null && !name.isBlank() ? row.skuId.toString() : null;
            // 仅传输引用身份，动态值由独立授权的只读接口查询。
            for (String code : row.pendingPieceCodes) labels.add(new SalesVO.PieceCode(row.seq, name, code, skuId));
        }
        return labels;
    }

    /** 按已加锁的销售单和原销售行领码，多个出库行分别领用，历史已分配件码不再发放。 */
    void takeCodes(SalesOrder doc, List<SalesLine> changed) {
        for (var row : changed) {
            check(lines.updateById(row) == 1, "销售件码已变化，请刷新");
        }
        persist(doc, doc.status);
        audit.record(doc, "packCodes", doc.status);
    }

    /**
     * 销售来源锁供定制单、生产通知及资金单据在各自事务内使用。
     * 仅供内部判断来源归属，各业务投影及写入须另核对销售字段。
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public SalesOrder lockApproved(Long id, Integer version) {
        permit(authorized("status"));
        var doc = get(id, true);
        check("APPROVED".equals(doc.status) && (version == null || version.equals(doc.version)), "销售订单状态或版本已变化");
        doc.lines = children(doc.id);
        verifySources(doc, doc.lines, true, true);
        return doc;
    }

    /** 锁内转产和撤销均推进版本，避免先前表单继续提交。 */
    void recordProduction(SalesOrder doc, boolean reverse) {
        persist(doc, doc.status);
        audit.record(doc, reverse ? "cancelProduce" : "produce", doc.status);
    }

    /** 销售页面整单手工转产，不允许绕过定制与通知占用。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String produce(SalesUpdateDTO.Transition input) {
        require("produce");
        var doc = lockApproved(input.id(), input.version());
        check(!custom.getObject().occupied(doc.id), "销售单已用于定制或生产通知，请从原通知办理");
        automation.getObject().produceSelected(doc.id, doc.version, doc.lines.stream().map(SalesLine::getId).toList());
        return doc.id.toString();
    }

    /**
     * 按已审核款手工转生产。锁销售单和来源档案，按实际款主键展开全部色码与 PO，再复用手工转产的占用和版本检查。
     *
     * @param input 同一销售订单的当前版本及勾选的销售行键
     * @return 已推进版本的销售订单主键
     * @throws BusinessException 授权、来源、款审或目标单据校验未通过时整批回滚
     */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String produceStyles(SalesUpdateDTO.Selection input) {
        require("produce");
        permit(authorized("status") && authorized("styleApproved") && authorized("lineClosed"));
        var doc = get(input.id(), true);
        check(Objects.equals(doc.version, input.version()) && Set.of("SUBMITTED", "APPROVED").contains(doc.status),
                "销售订单状态或版本已变化");
        check(input.lineIds() != null && !input.lineIds().isEmpty() && input.lineIds().size() <= 500, "请选择销售明细");
        // 即使只勾选一个规格也不能遗漏筛选外的同款明细，亦不能依赖客户端款号文本。
        var rows = children(doc.id);
        var styles = verifiedProducts(doc, rows, true, true).stream().collect(Collectors.toMap(
                ProductCustomerPriceVO::getSkuId, ProductCustomerPriceVO::getItemId));
        var targets = selection(rows, input.lineIds(), styles);
        // 历史整单直审没有逐行款审标记，语义与详情的款审状态相同。
        check("APPROVED".equals(doc.status) || targets.stream().allMatch(row -> Boolean.TRUE.equals(row.styleApproved)),
                "请选择已通过款审的款号，同款全部明细须已审核");
        check(!custom.getObject().occupied(doc.id), "销售单已用于定制或生产通知，请从原通知办理");
        automation.getObject().produceLocked(doc, targets, null, null);
        return doc.id.toString();
    }

    @SuppressWarnings("unchecked")
    public List<Map<String,Object>> quotas(Long id) {
        requireTransfer();
        var doc = get(id,true);
        check("APPROVED".equals(doc.status),"仅已审核的订单可以配货");
        verifySources(doc,children(doc.id),true,false);
        var result = (List<Map<String,Object>>) output(List.of(doc),true).getFirst().get("lines");
        return result.stream().filter(m -> m.containsKey("skuId") && new BigDecimal(m.get("available").toString()).signum()>0).toList();
    }

    /** 整批外发前复核原始来源，禁止对越权来源使用裁剪后的空值。 */
    public Map<String,Object> snapshot(Long id) {
        var doc = orders.selectOne(query(false).eq(SalesOrder::getId,id));
        check(doc!=null,"订单不存在或无权外发");
        verifySources(doc,children(id),false,false);
        if (authorized("costs")) costs.load(this, doc, false, false, false);
        return output(List.of(doc),true).getFirst();
    }

    /**
     * 执行流程：按操作复核客户 -> 核对完整规格集合，历史查询、审核和反向操作不重新申请下单许可。
     * @param doc 销售单头
     * @param rows 当前销售明细
     * @param active 是否要求启用来源
     * @param lock 是否持有共享锁
     * @throws BusinessException 来源缺失或越权
     */
    void verifySources(SalesOrder doc,List<SalesLine> rows,boolean active, boolean lock) {
        // 只在保存新引用时消费来源的款号归属，其他操作保持原有授权检查。
        verifiedProducts(doc, rows, active, lock);
    }

    /**
     * 执行流程：校验客户及明细 -> 去重并按规格顺序查询，写入时同时锁定来源 -> 数量匹配后返回可信规格。
     * @param doc 销售单头
     * @param rows 当前销售明细
     * @param active 为真时不允许停用来源
     * @param lock 保存时锁定客户、规格和对应款号
     * @return 已通过范围、规格和关联权限的商品
     * @throws BusinessException 客户或规格不可用，不透露具体来源
     */
    private List<ProductCustomerPriceVO> verifiedProducts(SalesOrder doc, List<SalesLine> rows, boolean active, boolean lock) {
        // 任何来源检查都基于完整明细和实际客户。
        check(doc.customerId != null && !rows.isEmpty(), "请选择客户并填写明细");
        // 先核对客户，避免无权访问客户时继续读取商品。
        permit(!clients(List.of(doc.customerId),null,active,lock,false).isEmpty());
        // 同一规格在多行重复时只检查一次。
        var keys = rows.stream().map(SalesLine::getSkuId).distinct().sorted().toList();
        // 复用原规格来源查询，禁止从请求传入所属款号。
        var skus = products(keys,null,active,lock,false);
        // 缺失或无权访问任意规格时整单拒绝。
        permit(skus.size()==keys.size());
        return skus;
    }

    static String clean(String v,int max) {
        if (v==null || v.isBlank()) return null;
        check(v.trim().length()<=max,"文本过长，最多允许 "+max+" 字");
        return v.trim();
    }

    static Long identifier(String value) {
        check(value!=null && value.matches("[1-9][0-9]{0,18}"),"请重新选择客户或货品规格");
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException ex) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR,"无效来源");
        }
    }

    static BigDecimal decimal(String v) {
        check(v!=null && v.matches("[0-9]{1,16}(\\.[0-9]{1,8})?"),"请输入非负数，整数最多 16 位、小数最多 8 位");
        return new BigDecimal(v);
    }

    static void calculate(SalesOrder doc,List<SalesLine> rows) {
        check(!rows.isEmpty() && rows.size()<=500,"请填写 1 至 500 条明细");
        doc.totalQuantity = BigDecimal.ZERO;
        doc.totalAmount = BigDecimal.ZERO;
        for (var row : rows) {
            check(row.skuId!=null && row.quantity!=null && row.quantity.signum()>0,"请填写货品规格和正数数量");
            if (row.price==null) row.price = BigDecimal.ZERO;
            row.amount = row.quantity.multiply(row.price).setScale(10,RoundingMode.HALF_UP);
            doc.totalQuantity = doc.totalQuantity.add(row.quantity);
            doc.totalAmount = doc.totalAmount.add(row.amount);
            check(doc.totalAmount.precision()<=36,"金额超出范围，请核对数量和单价");
        }
    }

    void writable(String key, boolean add) {
        permit(authorized(key) && fields.canEdit(RESOURCE+(add?"Create":""),key));
    }

    private void patch(SalesOrder doc,Map<String,String> values,boolean add) {
        values.forEach((key,v)->{
            permit(HEAD.contains(key));
            writable(key,add);
            switch (key) {
                case "shop" -> doc.shop = clean(v,120);
                case "remark" -> doc.remark = clean(v,500);
                case "customerId" -> doc.customerId = identifier(v);
                case "date" -> doc.date = date(v);
                case "dueDate" -> doc.dueDate = date(v);
            }
        });
        check(doc.date!=null && doc.dueDate!=null && !doc.date.isAfter(doc.dueDate),"请核对开单日期与交货日期");
    }

    private static LocalDate date(String v) {
        try {
            var parsed = LocalDate.parse(Objects.toString(v,""));
            check(parsed.getYear()>=1000 && parsed.getYear()<=9999,"请核对日期年份");
            return parsed;
        } catch (java.time.DateTimeException ex) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR,"请输入有效日期");
        }
    }

    private List<SalesLine> merge(SalesUpdateDTO input,List<SalesLine> stored,boolean add) {
        if (input.getLines()==null) return stored;
        writable("lines",add);
        var existing = stored.stream().collect(Collectors.toMap(SalesLine::getId,row->row));
        var rows = new ArrayList<SalesLine>();
        for (var item : input.getLines()) {
            var row = item.getId()==null ? new SalesLine() : existing.remove(item.getId());
            check(row!=null,"明细重复、已变化或不属于当前订单");
            row.rowExtensions = item.getRowExtensions();
            row.seq = rows.size()+1;
            item.getValues().forEach((key,v)->{
                permit(LINE.contains(key));
                writable(key,add);
                switch (key) {
                    case "po" -> row.po = clean(v,100);
                    case "lineRemark" -> row.lineRemark = clean(v,500);
                    case "quantity" -> row.quantity = decimal(v);
                    case "price" -> row.price = v==null || v.isBlank() ? BigDecimal.ZERO : decimal(v);
                    case "skuId" -> row.skuId = identifier(v);
                }
            });
            rows.add(row);
        }
        if (!existing.isEmpty()) LINE.forEach(key->writable(key,false));
        return rows;
    }

    private SalesOrder init() {
        var doc = new SalesOrder();
        doc.departmentId = RequestUtil.getRequestUser().getDepartmentId();
        check(doc.departmentId!=null,"请先配置建档部门");
        var scope = resolver.resolve(SALES_ORDER);
        permit(switch (scope.kind()) {
            case ALL, SELF_OR_DEPARTMENTS -> true;
            case SELF -> scope.departmentId()==null || doc.departmentId.equals(scope.departmentId());
            case DEPARTMENTS -> scope.departmentIds().contains(doc.departmentId);
            default -> false;
        });
        doc.id = ids.nextLongId();
        doc.status = "DRAFT";
        doc.version = 0;
        doc.deleted = false;
        return doc;
    }

    private void persist(SalesOrder doc,String previous) {
        RequestUtil.verifyCurrentSession();
        if (previous==null) {
            check(orders.insert(doc)==1,"创建销售订单失败");
            return;
        }
        var q = Wrappers.lambdaUpdate(SalesOrder.class).eq(SalesOrder::getId,doc.id).eq(SalesOrder::getStatus,previous);
        check(orders.update(doc,scopes.update(q,SALES_ORDER,SalesOrder::getDepartmentId,SalesOrder::getCreateBy))==1,
                "销售订单或授权已变化，请刷新重试");
    }

    private void persistLines(SalesOrder doc,List<SalesLine> rows,List<SalesLine> stored,boolean add) {
        var old = rows.stream().map(SalesLine::getId).toList();
        var removed = stored.stream().map(SalesLine::getId).filter(k->!old.contains(k)).toList();
        if (!removed.isEmpty()) check(lines.deleteByIds(removed)==removed.size(),"明细已变化，请刷新");
        for (var row : rows) {
            if (row.id==null) {
                row.id = ids.nextLongId();
                row.orderId = doc.id;
                row.version = 0;
                row.deleted = false;
                check(lines.insert(row)==1,"新建明细失败");
            } else check(lines.updateById(row)==1,"明细已变化，请刷新");
        }
        design.saveRows(RESOURCE,doc.id,"lines",rows,old,rows.stream().map(SalesLine::getId).toList(),add);
    }

    /**
     * 执行流程：校验入口 -> 编辑时先锁定草稿并保留原行款号，新单无原行 ->
     * 合并、计价并复核来源 -> 只检查新增行与换款行的下单许可 -> 保存销售单、成本和关联。
     * @param input 本次提交的草稿字段及明细
     * @param add 是否新建
     * @return 保存的销售单主键
     * @throws BusinessException 版本、来源、下单许可或保存校验失败，整单回滚
     */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public String save(SalesUpdateDTO input,boolean add) {
        require(add?"add":"update");
        permit(authorized("status"));
        check(add ? input.getId()==null && input.getVersion()==null : input.getId()!=null && input.getVersion()!=null,
                "请核对单据标识和版本");
        var previous = add ? null : get(input.getId(),true);
        var doc = add ? init() : new SalesOrder();
        var stored = add ? List.<SalesLine>of() : children(previous.id);
        // merge 会直接修改原行，须在合并前按行主键保留旧款号，不能靠修改后的规格反推。
        var originalStyles = new HashMap<Long, Long>();
        if (!add) {
            check("DRAFT".equals(previous.status) && Objects.equals(previous.version,input.getVersion()),"草稿已变化，请刷新");
            // 保留对原始来源的检查，并复用同一次锁定查询取得规格归属。
            var prior = verifiedProducts(previous,stored,false,true);
            if (input.getLines() != null) {
                // 单头维护不比较款号。同一行换同款色码仍属于旧款。
                var bySku = prior.stream().collect(Collectors.toMap(ProductCustomerPriceVO::getSkuId, ProductCustomerPriceVO::getItemId));
                // 只按原单行键记录，复制行、删后新增均不享有旧行的保留条件。
                stored.forEach(line -> originalStyles.put(line.id, bySku.get(line.skuId)));
            }
            BeanUtils.copyProperties(previous,doc);
        }
        patch(doc,input.getValues(),add);
        var rows = merge(input,stored,add);
        calculate(doc,rows);
        // 新旧规格均已持锁，复用本次实际选择的规格归属，逐行区分新增、换款和历史保留。
        var current = verifiedProducts(doc,rows,true,true);
        if (input.getLines() != null) {
            // 颜色、尺码不同可能仍是同一主款，禁止仅按 SKU 变更判断换款。
            var bySku = current.stream().collect(Collectors.toMap(ProductCustomerPriceVO::getSkuId, ProductCustomerPriceVO::getItemId));
            // 原行即使调换显示顺序也按行键比较，新增的同款行仍须纳入许可检查。
            var newStyles = rows.stream().filter(line -> line.id == null
                            || !Objects.equals(originalStyles.get(line.id), bySku.get(line.skuId)))
                    .map(line -> bySku.get(line.skuId)).collect(Collectors.toSet());
            if (!newStyles.isEmpty()) {
                // 保存前一次性校验，销售例外仅作用于当前销售单。
                itemPolicy.requireOrderable(BizOrderTypeEnum.SALES_ORDER, newStyles);
            }
        }
        design.validateRequired(RESOURCE,doc,previous);
        if (add) doc.number = numbers.generateOrderNo(BizOrderTypeEnum.SALES_ORDER);
        persist(doc,add?null:"DRAFT");
        if (input.getLines()!=null) persistLines(doc,rows,stored,add);
        costs.save(this, doc, input.getCosts(), add);
        design.save(RESOURCE,doc.id,input.getExtensions(),add);
        custom.getObject().syncParts(doc, rows);
        audit.record(doc,add?"add":"update",add?null:"DRAFT");
        return doc.id.toString();
    }

    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public void importBatch(List<SalesUpdateDTO> docs) {
        require("import");
        for (var input : docs) save(input,true);
    }

    static String next(String status,String action) {
        String next = switch (action) {
            case "submit" -> "DRAFT".equals(status) ? "SUBMITTED" : null;
            case "withdraw" -> "SUBMITTED".equals(status) ? "DRAFT" : null;
            case "finance", "unfinance" -> "APPROVED".equals(status) ? status : null;
            case "approve" -> Set.of("DRAFT", "SUBMITTED").contains(status) ? "APPROVED" : null;
            case "unapprove" -> "APPROVED".equals(status)?"DRAFT":null;
            case "close" -> "APPROVED".equals(status)?"CLOSED":null;
            case "reopen" -> "CLOSED".equals(status)?"APPROVED":null;
            case "void" -> "DRAFT".equals(status)?"VOID":null;
            default -> null;
        };
        check(next!=null,"当前状态不允许此操作");
        return next;
    }

    /**
     * 执行流程：关闭授信检查时直接跳过 -> 启用时校验客户和金额查看权 -> 先独占客户行再复核来源。
     * 同一客户两单同时审批不能同时持有共享锁再升级，否则双方等待且无法可靠核对未收额。
     * @param doc 在写入范围内锁定的销售订单
     * @return 客户授信额度，未启用或未维护时为空
     * @throws BusinessException 无权读取客户或客户已失效
     */
    private BigDecimal lockCreditLimit(SalesOrder doc) {
        // 跟随当前公司的自动化配置，未启用时不增加审批人的权限要求。
        if (!automation.getObject().creditControlled()) return null;
        // 授信不能从前端传入，来源客户及本单合计必须可见。
        if (!authorized("customerId") || !authorized("totalAmount")
                || !fields.canView(CustomerStatusEnum.RESOURCE_CUSTOMER, "creditLimit")) {
            // 仅提示需申请的权限，缺权时不锁客户或查询任何授信数据。
            log.error("销售订单 - 缺少授信核验权限, orderId: {}", doc.id);
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "授信检查需要查看客户、客户授信额度及销售合计金额，请核对字段权限");
        }
        // 复用客户主档的当前读行锁，使后续汇总能看到先完成审核的同客户订单。
        var customer = customers.selectForUpdate(doc.customerId);
        // 只对原销售单的有效客户核验，不按名称匹配或使用历史值。
        check(customer != null && CustomerStatusEnum.ENABLED.getValue().equals(customer.getStatus()), "客户已失效，请核对客户档案");
        // 向后续检查仅传递锁内额度，客户资料不进入单据快照。
        return customer.getCreditLimit();
    }

    /**
     * 执行流程：空或零授信跳过 -> 按客户检查应收和未收两个上限 -> 超限中断本次审批及联动。
     * @param doc 本次将生效的整单金额所在单据
     * @param limit 经授权从客户行锁内读取的本位币上限
     * @param increment 审核时取全额，恢复时只重算未收占用，已审调整取增量
     * @throws BusinessException 任一额度不足
     */
    private void verifyCredit(SalesOrder doc, BigDecimal limit, BigDecimal increment) {
        // 与原业务一致，仅正数授信构成限制。
        if (limit == null || limit.signum() <= 0) return;
        // 客户共享一份信用额度，只判断超限，不向审批人或日志暴露其他订单与财务明细。
        if (orders.exceedsCredit(doc.customerId, doc.id, doc.totalAmount, increment, limit)) {
            // 拒绝原因仅定位本单，不附带客户授信或欠款金额。
            log.error("销售订单 - 客户授信超限, orderId: {}", doc.id);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "超出客户授信额度，请与财务核对客户应收及已审未收金额");
        }
        // 核验通过后仍由原流程检查版本并推进状态。
        log.info("销售订单 - 客户授信通过, orderId: {}", doc.id);
    }

    /** 与配货、直销按相同顺序锁定销售单，阻断并发反审核改量。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public String transition(String action,SalesUpdateDTO.Transition input) {
        permit(TRANSITIONS.contains(action) && authorized("status"));
        require(action);
        var doc = get(input.id(),true);
        check(Objects.equals(doc.version,input.version()),"版本已变化，请刷新");
        var previous = doc.status;
        doc.status = next(previous,action);
        var rows = children(doc.id);
        // 审核与恢复会增加已审占用，先于客户来源的共享锁取授信锁。
        var limit = Set.of("approve", "reopen").contains(action) ? lockCreditLimit(doc) : null;
        verifySources(doc,rows,Set.of("approve","submit","finance","reopen").contains(action),true);
        if (Set.of("approve","submit","finance").contains(action)) {
            costs.load(this, doc, true, true, "finance".equals(action));
        }
        if ("approve".equals(action) && "DRAFT".equals(previous)) {
            check(!automation.getObject().submissionRequired(), "请先提交销售订单");
        }
        if (Set.of("approve","withdraw").contains(action)) {
            check(rows.stream().noneMatch(row -> Boolean.TRUE.equals(row.styleApproved)), "已有款审核，请继续按款审核或先按款撤审");
        }
        // 恢复不重复增加已在财务入账的应收，只恢复整单未收占用。
        if (limit != null) verifyCredit(doc, limit, "approve".equals(action) ? doc.totalAmount : BigDecimal.ZERO);
        if (Set.of("finance","unfinance").contains(action)) {
            // 财审不重跑销售审核及自动化，不改写生产单或历史成交价。
            permit(authorized("financeApproved") && authorized("quantity") && authorized("price") && authorized("totalAmount"));
            boolean approve = "finance".equals(action);
            check(Boolean.TRUE.equals(doc.financeApproved) != approve, "财审状态已变化，请刷新");
            if (rows.stream().anyMatch(row -> Boolean.TRUE.equals(row.styleFinanceApproved))) {
                check(!approve, "已有款财审，请继续按款财审或先按款撤销财审");
                require("unfinanceStyle");
                permit(authorized("styleFinanceApproved"));
                for (var row : rows) {
                    row.styleFinanceApproved = false;
                    check(lines.updateById(row) == 1, "明细已变化，请刷新");
                }
            }
            doc.financeApproved = approve;
        }
        if ("unapprove".equals(action)) {
            checkUnapprove(doc, rows);
            // 完成逐款审核后走整单反审，避免保留上版明细审批结果。
            for (var row : rows) if (Boolean.TRUE.equals(row.styleApproved)) {
                require("unapproveStyle");
                permit(authorized("styleApproved"));
                row.styleApproved = false;
                check(lines.updateById(row) == 1, "明细已变化，请刷新");
            }
        }
        if ("close".equals(action)) {
            check(rows.stream().noneMatch(SalesService::pending), "请先领用或作废待装件码");
            check(!custom.getObject().occupied(doc.id), "销售订单已用于定制单或生产通知");
        }
        persist(doc,previous);
        // 只在草稿审核触发，不在重新打开余量时重复下达。
        if ("approve".equals(action)) automation.getObject().approved(doc,rows);
        audit.record(doc,action,previous);
        return doc.id.toString();
    }

    /** 反审前统一拦截有效财审、下游引用及已关闭的明细。 */
    private void checkUnapprove(SalesOrder doc, List<SalesLine> rows) {
        check(rows.stream().noneMatch(SalesService::pending), "请先作废待装件码");
        check(!custom.getObject().occupied(doc.id), "定制单或生产通知仍占用销售订单，请先撤销");
        // 单头撤审会让全单退出可配状态，不允许绕过部分财审。
        check(!Boolean.TRUE.equals(doc.financeApproved) && rows.stream().noneMatch(row ->
                Boolean.TRUE.equals(row.styleFinanceApproved)), "请先撤销财审");
        check(!financeDocuments.activeAdvances(doc.id), "请先作废或冲销关联预收单");
        check(!lines.hasDownstream(doc.id), "下游单据仍有引用，不能反审核");
        check(rows.stream().noneMatch(row -> Boolean.TRUE.equals(row.lineClosed)), "请先恢复已关闭明细");
    }

    /**
     * 核验选中行均属于本单，再以授权规格的实际款号归组。
     * 按款时覆盖同款所有颜色、尺码和 PO，关行时严格保持选中范围。
     */
    static List<SalesLine> selection(List<SalesLine> rows, List<Long> keys, Map<Long, Long> styles) {
        // 主键重复、跨单或失效均拒绝整次操作，不接受空选择。
        var selected = new HashSet<>(keys);
        var chosen = rows.stream().filter(row -> selected.contains(row.id)).toList();
        check(!keys.isEmpty() && keys.size() == selected.size() && chosen.size() == keys.size(), "选择的明细无效，请刷新");
        if (styles == null) return chosen;
        // 只使用服务端查询到的真实款主键，禁止依赖款号文本或前端传来的分组。
        permit(rows.stream().allMatch(row -> styles.get(row.skuId) != null));
        var items = chosen.stream().map(row -> styles.get(row.skuId)).collect(Collectors.toSet());
        return rows.stream().filter(row -> items.contains(styles.get(row.skuId))).toList();
    }

    /**
     * 批量款审或明细关行。先锁同一单头，校验版本与来源，再逐行更新。
     * 全部款审核通过时才执行原整单自动化，任一目标失败整笔回滚。
     */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String review(String action, SalesUpdateDTO.Selection input) {
        // 细分动作不能替代原审批和关单授权。
        String base = switch (action) {
            case "approveStyle" -> "approve";
            case "unapproveStyle" -> "unapprove";
            case "financeStyle" -> "finance";
            case "unfinanceStyle" -> "unfinance";
            case "closeLine" -> "close";
            case "reopenLine" -> "reopen";
            default -> throw new IllegalArgumentException("未知销售明细操作");
        };
        require(action);
        require(base);
        boolean style = action.endsWith("Style");
        boolean financial = "finance".equals(base) || "unfinance".equals(base);
        boolean enable = Set.of("approve", "finance", "close").contains(base);
        permit(authorized(financial ? "styleFinanceApproved" : style ? "styleApproved" : "lineClosed"));
        if (financial) permit(authorized("totalAmount") && authorized("price") && authorized("quantity"));
        var doc = get(input.id(), true);
        var previous = doc.status;
        check(Objects.equals(doc.version, input.version()), "版本已变化，请刷新");
        boolean undoComplete = "unapproveStyle".equals(action) && "APPROVED".equals(previous);
        check(undoComplete || (style && !financial ? "SUBMITTED" : "APPROVED").equals(previous), "单据状态不允许此操作");
        var rows = children(doc.id);
        // 撤审与关闭允许历史停用档案；审核和恢复仍要求来源有效。
        boolean active = style == enable;
        // 按款与整单审核使用相同授信锁序，财审和撤销不重复占用。
        var limit = "approveStyle".equals(action) ? lockCreditLimit(doc) : null;
        verifySources(doc, rows, active, true);
        if (style && enable) costs.load(this, doc, true, true, financial);
        if (undoComplete) checkUnapprove(doc, rows);
        var styles = style ? products(rows.stream().map(SalesLine::getSkuId).distinct().sorted().toList(),
                null, active, true, false).stream().collect(Collectors.toMap(
                ProductCustomerPriceVO::getSkuId, ProductCustomerPriceVO::getItemId)) : null;
        var targets = selection(rows, input.lineIds(), styles);
        // 每次确认均核对完整销售单，最后一款必须重新检查期间被其他订单占用的额度。
        if (limit != null) verifyCredit(doc, limit, doc.totalAmount);
        // 整单审批没有逐款标记。首次局部撤销时，将未选中的款显式保留为已审。
        boolean materialize = undoComplete || financial && Boolean.TRUE.equals(doc.financeApproved);
        var selected = targets.stream().map(SalesLine::getId).collect(Collectors.toSet());
        // 已审整单撤款走上面的全单下游检查，尚未整审时仅阻止撤回已转产的款。
        if ("unapproveStyle".equals(action) && !undoComplete) {
            check(!lines.hasProduction(doc.id, selected), "所选款已转生产，请先作废关联生产订单");
        }
        // 调拨草稿只允许随其全部关联行恢复。暂存原关联，待明细重新开放后再核量恢复库存。
        var restoring = new HashMap<Long, Set<Long>>();
        if ("closeLine".equals(action)) {
            // 关闭前拒绝混入已关闭或仍有调拨关联的明细，避免在重复请求中生成新下游。
            check(!custom.getObject().occupied(doc.id, selected), "明细已用于定制单或生产通知");
            check(targets.stream().noneMatch(row -> Boolean.TRUE.equals(row.lineClosed) || row.closeTransferIds != null),
                    "选中项包含已关闭明细，请重新选择");
            // 先确认可关闭并生成配货调拨，再把关联连同关闭标记一次落行。
            check(targets.stream().noneMatch(SalesService::pending), "请先领用或作废所选行的待装件码");
            automation.getObject().closeAllocations(targets);
        }
        for (var row : rows) {
            boolean chosen = selected.contains(row.id);
            if (!chosen && !materialize) continue;
            // 一次操作不能同时包含已办和待办明细，防止前端过期选择造成误审。
            var state = financial ? row.styleFinanceApproved : style ? row.styleApproved : row.lineClosed;
            if (chosen) check((materialize || Boolean.TRUE.equals(state)) != enable, "选中项包含已办理明细，请重新选择");
            if (financial) row.styleFinanceApproved = !chosen || enable;
            else if (style) row.styleApproved = !chosen || enable;
            else {
                // 同一明细可能分多仓，每个调拨也可能覆盖多行，按真实调拨键合并恢复。
                if (!enable && row.closeTransferIds != null) {
                    for (var transferId : row.closeTransferIds) {
                        restoring.computeIfAbsent(transferId, key -> new HashSet<>()).add(row.id);
                    }
                    row.closeTransferIds = null;
                }
                row.lineClosed = enable;
            }
            check(lines.updateById(row) == 1, "明细已变化，请刷新");
        }
        // 库存恢复会重新检查销售明细状态，必须在本事务更新行后执行，库存失败时原关闭和关联一起保留。
        if (!restoring.isEmpty()) automation.getObject().restoreAllocations(restoring);
        // 最后一款让单头只流转一次，以单头版本阻止重复下达。
        if (financial) doc.financeApproved = rows.stream().allMatch(row -> Boolean.TRUE.equals(row.styleFinanceApproved));
        if (undoComplete) doc.status = "SUBMITTED";
        boolean complete = style && !financial && enable && rows.stream().allMatch(row -> Boolean.TRUE.equals(row.styleApproved));
        if (complete) doc.status = next(previous, "approve");
        persist(doc, previous);
        if (complete) automation.getObject().approved(doc, rows);
        audit.record(doc, action, previous);
        return doc.id.toString();
    }

    /** 锁定已审订单 -> 逐字段授权 -> 校验有效占用 -> 重算金额并按公司配置同步下游。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String adjust(SalesCorrectionDTO input) {
        require("update");
        permit(authorized("status"));
        writable("lines", false);
        var doc = get(input.id(), true);
        check(!financeDocuments.activeAdvances(doc.id), "请先作废或冲销关联预收单");
        check("APPROVED".equals(doc.status) && Objects.equals(doc.version, input.version()), "仅可调整当前版本的已审核订单");
        check(!Boolean.TRUE.equals(doc.financeApproved), "请先撤销财审");
        var rows = children(doc.id);
        // 固定销售单、客户锁序，防止并发调价绕过授信检查。
        var limit = lockCreditLimit(doc);
        verifySources(doc, rows, true, true);
        var row = rows.stream().filter(line -> line.id.equals(input.lineId())).findFirst().orElse(null);
        check(row != null && (input.quantity() != null ^ input.price() != null), "请选择单行并且每次只调整数量或单价");
        check(!Boolean.TRUE.equals(row.lineClosed), "请先恢复明细");
        check(!Boolean.TRUE.equals(row.styleFinanceApproved), "请先撤销该款财审");
        check(!custom.getObject().occupied(doc.id, List.of(row.id)), "明细已用于定制单或生产通知");
        boolean quantity = input.quantity() != null;
        require(quantity ? "adjust" : "reprice");
        writable(quantity ? "quantity" : "price", false);
        if (quantity) {
            check(!pending(row), "请先领用或作废待装件码再调量");
            permit(authorized("used"));
            var value = decimal(input.quantity());
            check(value.compareTo(row.quantity) != 0, "数量未变化");
            check(value.compareTo(used(List.of(row.id), null).getOrDefault(row.id, BigDecimal.ZERO)) >= 0,
                    "调整后数量不能低于已占用数量");
            row.quantity = value;
        } else {
            var value = decimal(input.price());
            check(value.compareTo(row.price) != 0, "价格未变化");
            row.price = value;
        }
        // 原订单已占额度，只对调高部分追加应收检查，允许下降纠正已有超额。
        var originalAmount = doc.totalAmount;
        // 始终按服务端行金额重算，不采用客户端声称的差额。
        calculate(doc, rows);
        // 累计未收额按新总额替换本单，历史金额不会重复计算。
        if (limit != null && doc.totalAmount.compareTo(originalAmount) > 0) {
            verifyCredit(doc, limit, doc.totalAmount.subtract(originalAmount));
        }
        persist(doc, doc.status);
        check(lines.updateById(row) == 1, "销售明细已变化，请刷新");
        automation.getObject().synchronize(doc, row, quantity);
        if (quantity) custom.getObject().syncParts(doc, rows);
        audit.record(doc, quantity ? "adjust" : "reprice", doc.status);
        return doc.id.toString();
    }

    @Transactional(propagation=Propagation.MANDATORY)
    public void lockExtensionUpdates(Collection<Long> keys) {
        require("update");
        permit(authorized("status"));
        for (var key : new TreeSet<>(keys)) {
            var doc = get(key,true);
            check("DRAFT".equals(doc.status),"只有草稿可以修改动态字段");
            verifySources(doc,children(doc.id),true,true);
        }
    }

    @Transactional(propagation=Propagation.MANDATORY)
    public void recordExtensionChange(Long id,Integer version) {
        require("update");
        var doc = get(id,true);
        check("DRAFT".equals(doc.status) && Objects.equals(doc.version,version),"单据已变化，请刷新");
        audit.record(doc,"update","DRAFT");
    }
}
