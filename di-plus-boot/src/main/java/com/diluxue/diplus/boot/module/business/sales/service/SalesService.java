package com.diluxue.diplus.boot.module.business.sales.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.boot.module.business.customer.dao.CustomerArchiveDao;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductCustomerPriceDao.Visibility;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductCustomerPriceVO;
import com.diluxue.diplus.boot.module.business.sales.controller.admin.SalesController.Query;
import com.diluxue.diplus.boot.module.business.sales.dao.SalesLineDao;
import com.diluxue.diplus.boot.module.business.sales.dao.SalesOrderDao;
import com.diluxue.diplus.boot.module.business.sales.domain.dto.SalesUpdateDTO;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesLine;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesOrder;
import com.diluxue.diplus.boot.module.business.sales.domain.vo.SalesVO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

import static com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum.SALES_ORDER;

/** 销售单按客户、店铺和订单明细核算，库存和价格不从文字猜配。 */
@Service
@RequiredArgsConstructor
public class SalesService {
    public static final List<String> TRANSITIONS = List.of("approve","unapprove","close","reopen","void");
    private static final String RESOURCE = "salesOrder";
    public static final Set<String> HEAD = Set.of("date","dueDate","shop","customerId","remark");
    public static final Set<String> LINE = Set.of("skuId","po","quantity","price","lineRemark");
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
                    && (!"available".equals(key) || sees(RESOURCE,"used","status"));
            case "po","quantity","price","lineRemark" -> sees(RESOURCE,"lines",key);
            default -> sees(RESOURCE,key);
        };
    }

    List<ProductCustomerPriceVO> products(Collection<Long> keys, String word, boolean active, boolean lock, boolean exact) {
        if (!authorized("skuId") || keys != null && keys.isEmpty()) return List.of();
        var visibility = new Visibility(authorized("brandName") ? resolver.resolve(DataScopeTypeEnum.PRODUCT_BRAND) : null,
                authorized("subItemCode"));
        return lines.skus(resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM),visibility,keys,word,active,lock,
                authorized("barcode"),authorized("styleName"),exact);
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
        permit(Set.of("skuId","customerId").contains(field) && authorized(field));
        var keys = id == null ? null : List.of(id);
        String word = clean(keyword,150);
        if (field.equals("customerId")) return clients(keys,word,true,false,false).stream()
                .map(c -> Map.<String,Object>of("id",c.getId().toString(),"label",c.getName(),"customerName",c.getName())).toList();
        return products(keys,word,true,false,false).stream().map(s -> {
            var m = identity(s);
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

    List<SalesLine> children(Long id) {
        return lines.selectList(Wrappers.lambdaQuery(SalesLine.class).eq(SalesLine::getOrderId,id).orderByAsc(SalesLine::getSeq));
    }

    /** 明细动态值命中时也须复核完整来源，禁止用命中数量探测不可见行。 */
    private void restrict(LambdaQueryWrapper<SalesOrder> q,String raw) {
        design.restrict(q,RESOURCE,raw);
        var columns = design.schema(RESOURCE).fields().stream().filter(v->v.field().detail())
                .map(v->v.field().code()).collect(Collectors.toSet());
        if (design.filters(RESOURCE,raw).stream().noneMatch(v->columns.contains(v.code()))) return;
        permit(authorized("skuId"));
        var heads = orders.selectList(q.clone().select(SalesOrder::getId));
        List<Long> allowed = new ArrayList<>();
        for (int offset=0; offset<heads.size(); offset+=50) {
            var keys = heads.subList(offset,Math.min(offset+50,heads.size())).stream().map(SalesOrder::getId).toList();
            var rows = lines.selectList(Wrappers.lambdaQuery(SalesLine.class)
                    .select(SalesLine::getOrderId,SalesLine::getSkuId).in(SalesLine::getOrderId,keys));
            var skus = products(rows.stream().map(SalesLine::getSkuId).distinct().toList(),null,false,false,false)
                    .stream().map(ProductCustomerPriceVO::getSkuId).collect(Collectors.toSet());
            rows.stream().collect(Collectors.groupingBy(SalesLine::getOrderId)).forEach((id,items)->{
                if (items.stream().allMatch(row->skus.contains(row.skuId))) allowed.add(id);
            });
        }
        if (allowed.isEmpty()) q.eq(SalesOrder::getId,0L);
        else q.in(SalesOrder::getId,allowed);
    }

    private Page<SalesOrder> search(Query input, boolean export) {
        var q = query(true);
        if (input.keyword()!=null && !input.keyword().isBlank()) {
            permit(authorized("number"));
            q.like(SalesOrder::getNumber,input.keyword().trim());
        }
        if (input.shop()!=null && !input.shop().isBlank()) {
            permit(authorized("shop"));
            q.like(SalesOrder::getShop,input.shop().trim());
        }
        if (input.customerId()!=null) {
            permit(!clients(List.of(input.customerId()),null,false,false,false).isEmpty());
            q.eq(SalesOrder::getCustomerId,input.customerId());
        }
        if (input.status()!=null && !input.status().isBlank()) {
            permit(authorized("status"));
            q.eq(SalesOrder::getStatus,input.status());
        }
        if (input.startDate()!=null || input.endDate()!=null) {
            permit(authorized("date"));
            q.ge(input.startDate()!=null,SalesOrder::getDate,input.startDate())
                    .le(input.endDate()!=null,SalesOrder::getDate,input.endDate());
        }
        if (input.extensionFilter()!=null && !input.extensionFilter().isBlank()) restrict(q,input.extensionFilter());
        q.orderByDesc(SalesOrder::getCreateTime,SalesOrder::getId);
        return orders.selectPage(new Page<>(export?1:input.pageNum(),export?1001:input.pageSize()),q);
    }

    private void project(Map<String,Object> target, Object source, String... keys) {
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
            project(data,doc,"number","date","status","dueDate","shop","remark","totalQuantity","totalAmount","createTime","updateTime");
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
                    project(m,row,"po","quantity","price","amount","lineRemark");
                    var consumed = quantities.getOrDefault(row.id,BigDecimal.ZERO);
                    if (authorized("used")) m.put("used",consumed.toPlainString());
                    if (authorized("available")) m.put("available","APPROVED".equals(doc.status)
                            ? row.quantity.subtract(consumed).toPlainString() : "0");
                    rendered.add(m);
                }
                data.put("lines",rendered);
            }
            result.add(data);
        }
        return result;
    }

    /** 款号反查。限定可读规格后，在原销售订单范围内按单头分页，多个款色码只计一次。 */
    public SalesVO.Listing styleUsage(Long styleId, int page, int size) {
        require("query");
        permit(styleId != null && authorized("number") && authorized("skuId"));
        var visibility = new Visibility(authorized("brandName") ? resolver.resolve(DataScopeTypeEnum.PRODUCT_BRAND) : null,
                authorized("subItemCode"));
        var skus = lines.usageSkus(resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM), visibility, styleId);
        if (skus.isEmpty()) return new SalesVO.Listing(0, List.of());
        // 仅生成参数槽，规格主键由 MyBatis 绑定。EXISTS 过滤发生在单头计数和分页之前。
        var slots = new StringJoiner(",");
        for (int i = 0; i < skus.size(); i++) slots.add("{" + i + "}");
        var filter = Wrappers.lambdaQuery(SalesOrder.class)
                .exists("SELECT 1 FROM sales_order_line sl WHERE sl.order_id = sales_order.id"
                        + " AND sl.deleted = 0 AND sl.sku_id IN (" + slots + ")", skus.toArray())
                .orderByDesc(SalesOrder::getCreateTime, SalesOrder::getId);
        var result = orders.selectPage(new Page<>(page, size),
                scopes.read(filter, SALES_ORDER, SalesOrder::getDepartmentId, SalesOrder::getCreateBy));
        return new SalesVO.Listing(result.getTotal(), output(result.getRecords(), false).stream().map(SalesVO::new).toList());
    }

    public SalesVO.Listing page(Query q) {
        var page = search(q,false);
        return new SalesVO.Listing(page.getTotal(),output(page.getRecords(),false).stream().map(SalesVO::new).toList());
    }
    public List<Map<String,Object>> export(Query q) {
        require("export");
        var page = search(q,true);
        check(page.getTotal()<=1000,"单次最多导出 1000 张销售订单，请缩小查询条件");
        return output(page.getRecords(),true);
    }
    public Map<String,Object> detail(Long id) {
        return output(List.of(get(id,false)),true).getFirst();
    }

    public List<SalesVO.History> history(Long id) {
        permit(authorized("status"));
        return audit.history(get(id,false).id);
    }

    void requireTransfer() {
        require("transfer");
        for (String key : List.of("status","number","customerId","lines","skuId","quantity","used","available")) permit(authorized(key));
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
        return output(List.of(doc),true).getFirst();
    }

    void verifySources(SalesOrder doc,List<SalesLine> rows,boolean active, boolean lock) {
        check(doc.customerId != null && !rows.isEmpty(), "请选择客户并填写明细");
        permit(!clients(List.of(doc.customerId),null,active,lock,false).isEmpty());
        var keys = rows.stream().map(SalesLine::getSkuId).distinct().sorted().toList();
        permit(products(keys,null,active,lock,false).size()==keys.size());
    }

    private static String clean(String v,int max) {
        if (v==null || v.isBlank()) return null;
        check(v.trim().length()<=max,"文本过长，最多允许 "+max+" 字");
        return v.trim();
    }

    private static Long identifier(String value) {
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

    private void writable(String key, boolean add) {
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

    /** 只允许草稿合并提交字段，覆盖关联前也必须能访问原来源。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public String save(SalesUpdateDTO input,boolean add) {
        require(add?"add":"update");
        permit(authorized("status"));
        check(add ? input.getId()==null && input.getVersion()==null : input.getId()!=null && input.getVersion()!=null,
                "请核对单据标识和版本");
        var previous = add ? null : get(input.getId(),true);
        var doc = add ? init() : new SalesOrder();
        var stored = add ? List.<SalesLine>of() : children(previous.id);
        if (!add) {
            check("DRAFT".equals(previous.status) && Objects.equals(previous.version,input.getVersion()),"草稿已变化，请刷新");
            verifySources(previous,stored,false,true);
            BeanUtils.copyProperties(previous,doc);
        }
        patch(doc,input.getValues(),add);
        var rows = merge(input,stored,add);
        calculate(doc,rows);
        verifySources(doc,rows,true,true);
        design.validateRequired(RESOURCE,doc,previous);
        if (add) doc.number = numbers.generateOrderNo(BizOrderTypeEnum.SALES_ORDER);
        persist(doc,add?null:"DRAFT");
        if (input.getLines()!=null) persistLines(doc,rows,stored,add);
        design.save(RESOURCE,doc.id,input.getExtensions(),add);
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
            case "approve" -> "DRAFT".equals(status)?"APPROVED":null;
            case "unapprove" -> "APPROVED".equals(status)?"DRAFT":null;
            case "close" -> "APPROVED".equals(status)?"CLOSED":null;
            case "reopen" -> "CLOSED".equals(status)?"APPROVED":null;
            case "void" -> "DRAFT".equals(status)?"VOID":null;
            default -> null;
        };
        check(next!=null,"当前状态不允许此操作");
        return next;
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
        verifySources(doc,children(doc.id),"APPROVED".equals(doc.status),true);
        if ("unapprove".equals(action)) check(!lines.hasDownstream(doc.id),"下游单据仍有引用，不能反审核");
        persist(doc,previous);
        audit.record(doc,action,previous);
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
