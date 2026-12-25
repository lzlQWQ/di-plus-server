package com.diluxue.diplus.boot.module.business.supply.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.order.dao.*;
import com.diluxue.diplus.boot.module.business.order.domain.dto.query.MaterialPlanQueryDTO;
import com.diluxue.diplus.boot.module.business.order.domain.entity.*;
import com.diluxue.diplus.boot.module.business.order.domain.vo.MaterialPlanLineVO;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.order.service.impl.MaterialPlanService;
import com.diluxue.diplus.boot.module.business.product.item.dao.*;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.*;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.*;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.business.basic.location.dao.BasicLocationDao;
import com.diluxue.diplus.boot.module.business.basic.location.domain.entity.BasicLocationEntity;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Stream;
import static java.math.BigDecimal.ZERO;
import static com.diluxue.diplus.boot.module.business.supply.service.SupplyKind.*;

/** 分批履约。业务行按来源串联，流程操作只接受版本和动作，不接受计算值。 */
@Service
@RequiredArgsConstructor
public class SupplyService {
    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.system.design.PageDesignService pageFields;

    private final SupplyDao dao;
    private final com.diluxue.diplus.boot.module.business.partner.supplieraddress.dao.PartnerSupplierAddressDao suppliers;
    private final FieldAccess fields;
    private final BizNoUtil numbers;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final TradeOrderDao orders;
    private final OrderLineDao lines;
    private final MaterialPlanService plans;
    private final ProductItemDao styles;
    private final ProductItemMaterialDao materials;
    private final MaterialItemDao items;
    private final BasicWarehouseDao warehouses;
    private final BasicLocationDao locations;
    private final ObjectMapper json;
    private static final List<String> ACTIVE = List.of("DRAFT","APPROVED","POSTED");
    private static final String DRAFT = "DRAFT", APPROVED = "APPROVED", POSTED = "POSTED";

    public record Command(Long id, Integer version, Map<String,String> values,
                          @com.diluxue.diplus.base.module.support.audit.security.AuditField(
                                  policy=com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
                          Map<String,List<String>> extensions) {}
    public record Option(String value, String label) {}
    static void check(boolean valid, String message) {
        if (!valid) throw new BusinessException(UserErrorCode.PARAM_ERROR, message);
    }
    private static boolean admin() {
        return Boolean.TRUE.equals(RequestUtil.getRequestUser().getAdministratorFlag());
    }
    static boolean allowed(String code) {
        var grants = RequestUtil.getUserPermission();
        return admin() || grants != null && grants.getPermissionList() != null && grants.getPermissionList().contains(code);
    }
    static void require(boolean ok) {
        if (!ok) throw new BusinessException(UserErrorCode.NO_PERMISSION,"请检查操作权限、可见范围及关联字段权限");
    }
    private boolean view(SupplyKind k,String key) { return fields.canView(k.resource,key); }
    private boolean see(String resource,String... keys) {
        return Arrays.stream(keys).allMatch(key -> fields.canView(resource,key));
    }
    private static boolean blank(String s) {return s==null || s.isBlank();}
    private static String txt(Object s) {return s==null ? "" : s.toString();}
    private static BigDecimal num(BigDecimal v) {return v==null ? ZERO : v;}
    private static BigDecimal good(SupplyRecord r) {return r.quantity.subtract(num(r.rejected));}
    private static boolean live(SupplyRecord r) {
        return r != null && (valueOf(r.kind).posting ? POSTED : APPROVED).equals(r.status);
    }
    private List<ProductItemEntity> styles(Long id,String search) {
        if (!allowed("product:item:query") || !see("productItem","code","name")) return List.of();
        var q=Wrappers.lambdaQuery(ProductItemEntity.class).eq(id!=null,ProductItemEntity::getId,id)
            .eq(ProductItemEntity::getDisabledFlag,false).isNull(ProductItemEntity::getOwnerSetId)
            .and(!blank(search),t -> t.like(ProductItemEntity::getName,search).or().like(ProductItemEntity::getCode,search))
            .orderByDesc(ProductItemEntity::getId);
        return styles.selectList(scopes.query(q,DataScopeTypeEnum.PRODUCT_ITEM,ProductItemEntity::getDepartmentId));
    }
    private List<MaterialItemEntity> items(Long id,String search) {
        List<MaterialItemEntity> output=new ArrayList<>();
        for (var type:MaterialArchive.values()) {
            if (!allowed(type.permission+"query") || !see(type.resource,"name","code")) continue;
            var q=Wrappers.lambdaQuery(MaterialItemEntity.class).eq(MaterialItemEntity::getAccessoryFlag,type.accessory())
                .eq(id!=null,MaterialItemEntity::getId,id).eq(MaterialItemEntity::getDisabledFlag,false)
                .and(!blank(search),t -> t.like(MaterialItemEntity::getCode,search).or().like(MaterialItemEntity::getName,search))
                .orderByDesc(MaterialItemEntity::getId);
            output.addAll(items.selectPage(new Page<>(1,100,false),scopes.query(q,type.scope,MaterialItemEntity::getDepartmentId)).getRecords());
        }
        return output;
    }

    /** 单据记录范围、仓库可见范围和版本的共同判定。 */
    private Page<SupplyRecord> find(SupplyKind k,Long id,String search,String status,long page,long size) {
        return find(k,id,search,status,page,size,null);
    }
    private Page<SupplyRecord> find(SupplyKind k,Long id,String search,String status,long page,long size,String extensionFilter) {
        require(allowed(k.permission+"query"));
        var query=Wrappers.lambdaQuery(SupplyRecord.class).eq(SupplyRecord::getKind,k.name())
            .eq(id!=null,SupplyRecord::getId,id)
            .eq(!blank(status),SupplyRecord::getStatus,status);
        if (!blank(status)) require(view(k,"status"));
        if (!blank(search)) {
            require(view(k,"number"));
            query.and(q -> q.like(SupplyRecord::getNumber,search)
                .or().like(k.inputs.contains("name") && view(k,"name"),SupplyRecord::getName,search));
        }
        if (!k.archive()) {
            // 未关联仓库的生产类记录仍按各自的单据范围控制。
            var scope=resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY);
            if (scope.kind()!=ResolvedDataScope.Kind.ALL) {
                // 指定仓库和无仓库分支须置于同一括号内，防止绕开单据范围。
                query.and(q -> q.isNull(SupplyRecord::getWarehouseId)
                        .or(!scope.warehouseIds().isEmpty()).in(!scope.warehouseIds().isEmpty(),SupplyRecord::getWarehouseId,scope.warehouseIds()));
            }
        }
        if (k==Bom || k==Substitute) {
            var ids=styles(null,null).stream().map(ProductItemEntity::getId).toList();
            if (ids.isEmpty()) return new Page<>(page,size);
            query.in(SupplyRecord::getStyleId,ids);
        }
        query.orderByDesc(SupplyRecord::getCreateTime,SupplyRecord::getId);
        if (!blank(extensionFilter)) pageFields.restrict(query,k.resource,extensionFilter);
        return dao.selectPage(new Page<>(page,size),k.scope==null ? query :
                scopes.query(query,k.scope,SupplyRecord::getDepartmentId,SupplyRecord::getCreateBy));
    }
    private SupplyRecord read(SupplyKind k,Long id,boolean lock) {
        check(id!=null,"请先选择来源");
        if (lock) check(dao.lock(id)!=null,"来源不存在");
        var rows=find(k,id,null,null,1,1).getRecords();
        check(!rows.isEmpty(),"记录不存在或不可见");
        return rows.getFirst();
    }
    private SupplyRecord origin(Long id,List<String> types,boolean lock) {
        check(id!=null,"请选择来源单据");
        var r=dao.selectById(id);
        check(r!=null && types.contains(r.kind),"所选来源类型不匹配");
        var k=valueOf(r.kind);
        require(see(k.resource,"number","status"));
        r=read(k,id,lock);
        check(live(r),"来源未生效或已失效");
        return r;
    }

    /** 采购行和生产行均须先通过单头范围，关联资料按实际业务类型查询。 */
    private List<OrderLineEntity> orderLines(boolean production,Long id,String search,boolean lock) {
        var focus=id==null ? null : lines.selectById(id);
        if (id!=null && focus==null) return List.of();
        if (lock && focus!=null) check(dao.lockOrder(focus.getOrderId())!=null,"来源单已移除");
        var result=new ArrayList<OrderLineEntity>();
        for (var type: OrderKind.values()) {
            if (type.requisition() || production!=(type==OrderKind.PRODUCTION_ORDER)) continue;
            if (!allowed("order:"+type.resource.toLowerCase(Locale.ROOT)+":query") ||
                !see(type.resource,"orderNo","lines","status") || !see(type.resource+"Line","itemId","quantity","itemName")) continue;
            var q=Wrappers.lambdaQuery(TradeOrderEntity.class).eq(TradeOrderEntity::getKind,type.name())
                .eq(id!=null,TradeOrderEntity::getId,focus==null?null:focus.getOrderId())
                .in(TradeOrderEntity::getStatus,"APPROVED","FINANCED")
                .like(!blank(search),TradeOrderEntity::getOrderNo,search).orderByDesc(TradeOrderEntity::getId);
            var heads=orders.selectPage(new Page<>(1,100,false),scopes.query(q,type.scope,TradeOrderEntity::getDepartmentId)).getRecords();
            if (heads.isEmpty()) continue;
            var children=lines.selectList(Wrappers.lambdaQuery(OrderLineEntity.class)
                .in(OrderLineEntity::getOrderId,heads.stream().map(TradeOrderEntity::getId).toList())
                .eq(id!=null,OrderLineEntity::getId,id).orderByAsc(OrderLineEntity::getPositionNo));
            for (var child:children) {
                if (production ? !styles(child.getItemId(),null).isEmpty() : !items(child.getItemId(),null).isEmpty()) result.add(child);
                if (result.size()>=100) return result;
            }
        }
        return result;
    }
    private List<MaterialPlanLineVO> demand(Long order,String search) {
        require(allowed("order:materialplan:query") && see("materialPlanLine","itemId","itemName","sourceOrderNo","plannedQty","remainingQty"));
        var query=new MaterialPlanQueryDTO();
        query.setOrderId(order);
        query.setKeyword(search);
        query.setPageNum(1L);
        query.setPageSize(20L);
        return plans.queryPage(query).getList().stream().flatMap(r->r.getLines().stream())
            .filter(l->l.getPlannedQty()!=null).toList();
    }
    private String demandKey(MaterialPlanLineVO v) {
        return v.getSourceOrderId()+"/"+v.getSourceBomId()+"/"+v.getSourceLineIds().getFirst();
    }
    private String demandKey(SupplyRecord r) {
        return r.bomId==null ? null : r.orderId+"/"+r.bomId+"/"+r.styleLineId;
    }

    static String label(SupplyRecord r) {
        return r.number+(blank(r.name)?"":" · "+r.name);
    }
    private String lineLabel(OrderLineEntity l) {
        var h=orders.selectById(l.getOrderId());
        return h.getOrderNo()+" · 第"+l.getPositionNo()+"行 · "+l.getItemName()+" × "+l.getQuantity().stripTrailingZeros().toPlainString();
    }
    private List<Option> references(String field,Long parent,Long id,String search) {
        switch (field) {
            case "lineId" -> require(allowed("partner:factory:lineQuery") && see("partnerFactoryLine","groupName")
                    && !references("factoryId",null,parent,null).isEmpty());
            case "factoryId" -> require(allowed("partner:factory:query") && see("partnerFactory","code","name"));
            case "accountId" -> require(allowed("basic:bankaccount:query") && see("basicBankAccount","name"));
            case "processId" -> require(allowed("process:outsource:query") && see("processOutsource","name"));
            default -> throw new IllegalArgumentException(field);
        }
        return dao.references(field,parent,id,search).stream().map(r->new Option(txt(r.id),r.name)).toList();
    }

    /** 仓库标签和候选都须具备来源查询、编码与名称权限。 */
    private boolean canReadWarehouse() {
        // 单据字段权不能代替被引用档案的查看权限。
        return allowed("basic:warehouse:query") && see("basicWarehouse","code","name");
    }

    /** 库位标签由库位档案授权，不能用仓库查看权代替。 */
    private boolean canReadLocation() {
        // 按独立的库位字段目录判断。
        return allowed("basic:location:query") && see("basicLocation","code","name");
    }

    /** 指定仓库仅允许命中自身，不能继承上级范围。 */
    static boolean includes(ResolvedDataScope scope, Long warehouseId) {
        // 即使已授权全部，也不允许空主键作为业务仓。
        return warehouseId!=null && (scope.kind()==ResolvedDataScope.Kind.ALL
                || scope.kind()==ResolvedDataScope.Kind.WAREHOUSES && scope.warehouseIds().contains(warehouseId));
    }

    /** 收货可选仓库由仓库操作范围决定；入库库位只取所选质检单的直属仓。 */
    private List<Option> storageOptions(SupplyKind kind, String field, Long parent, String search) {
        // 无权看来源标签的账号不能通过搜索接口反查仓库。
        require(canReadWarehouse());
        // 查询授权只用于历史回显，不允许作为新单据可操作范围。
        var scope=resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE);
        if ("warehouseId".equals(field)) {
            // 使用档案树同一套编码和名称匹配，根、停用节点都不作为业务仓。
            return warehouses.selectTree(scope,search,null).stream()
                    .filter(w->w.getParentId()!=null && Boolean.TRUE.equals(w.getEnabled())).limit(100)
                    .map(w->new Option(txt(w.getId()),w.getCode()+" · "+w.getName())).toList();
        }
        // 未选来源时不返回跨仓候选；不得把前端传入的单号直接当作仓库编号。
        if (parent==null) return List.of();
        // 复核来源单与库位查询权限，再从已生效的质检记录取仓库。
        require(canReadLocation() && view(kind,"sourceId") && view(Quality,"warehouseId"));
        var warehouseId=origin(parent,kind.sources,false).warehouseId;
        // 范围外及停用仓不允许新建入库关联。
        require(includes(scope,warehouseId));
        var warehouse=warehouses.selectById(warehouseId);
        if (warehouse==null || warehouse.getParentId()==null || !Boolean.TRUE.equals(warehouse.getEnabled())) return List.of();
        // 先限制仓库，再在直属启用库位内按编码、名称搜索。
        var query=Wrappers.lambdaQuery(BasicLocationEntity.class)
                .eq(BasicLocationEntity::getWarehouseId,warehouseId).eq(BasicLocationEntity::getEnabled,true)
                .and(!blank(search),q->q.like(BasicLocationEntity::getCode,search).or().like(BasicLocationEntity::getName,search))
                .orderByAsc(BasicLocationEntity::getCode,BasicLocationEntity::getId);
        // 与单据候选接口一致，最多返回一百条。
        return locations.selectPage(new Page<>(1,100,false),query).getRecords().stream()
                .map(l->new Option(txt(l.getId()),l.getCode()+" · "+l.getName())).toList();
    }

    /** 按已通过单据与仓库范围校验的当页记录批量回填标签，停用历史仍可回显。 */
    private void bindStorage(SupplyKind kind,List<SupplyRecord> rows,List<Map<String,Object>> output) {
        // 只从可信的已有记录取主键，单据页和库存页都已先限定本人仓库范围。
        var ids=rows.stream().map(SupplyRecord::getWarehouseId).filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty() || !canReadWarehouse()) return;
        if (view(kind,"warehouseId")) {
            // 无启停查看权时不在标签中泄露状态。
            boolean status=fields.canView("basicWarehouse","enabled");
            // 仓库代码、名称实时回显，同一页的相同仓库只读取一次。
            var labels=new HashMap<Long,String>();
            for (var w:warehouses.selectByIds(ids)) {
                // 根节点不能作为业务仓。
                if (w.getParentId()!=null) labels.put(w.getId(),w.getCode()+" · "+w.getName()
                        +(status && Boolean.FALSE.equals(w.getEnabled())?"（停用）":""));
            }
            // 结果与本页记录同序，未命中的记录不返回关联键。
            for (int i=0;i<rows.size();i++) {
                // 标签取自已核实的仓库，不能拿内部主键代替。
                var id=rows.get(i).warehouseId;
                link(output.get(i),kind,"warehouseId",id,labels.get(id));
            }
        }
        // 未带库位的单据无需查询库位字段目录。
        var bins=rows.stream().map(SupplyRecord::getBinId).filter(Objects::nonNull).distinct().toList();
        if (bins.isEmpty() || !view(kind,"binId") || !canReadLocation()) return;
        // 历史库位必须仍属单据所指仓库，不能跨仓回显。
        var byId=new HashMap<Long,BasicLocationEntity>();
        for (var l:locations.selectByIds(bins)) byId.put(l.getId(),l);
        // 单独检查库位状态字段权限。
        boolean status=fields.canView("basicLocation","enabled");
        for (int i=0;i<rows.size();i++) {
            // 单据中继承的库位按原仓库归属核对。
            var row=rows.get(i);
            var location=byId.get(row.binId);
            if (location==null || !location.getWarehouseId().equals(row.warehouseId)) continue;
            // 关联与标签同时返回。
            link(output.get(i),kind,"binId",row.binId,location.getCode()+" · "+location.getName()
                    +(status && Boolean.FALSE.equals(location.getEnabled())?"（停用）":""));
        }
    }

    /** 锁定实际业务仓和本次入库选择的库位，拦截根、停用和跨仓引用。 */
    private void validateStorage(SupplyRecord row, boolean inbound) {
        // 来源继承的仓库也必须可操作，不能借来源单扩大权限。
        require(canReadWarehouse() && includes(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE),row.warehouseId));
        // 当前读保证档案删除、停用与新建引用不会交错通过。
        var owners=warehouses.lockByIds(List.of(row.warehouseId));
        check(!owners.isEmpty() && owners.getFirst().getParentId()!=null && Boolean.TRUE.equals(owners.getFirst().getEnabled()),
                "请重新选择启用的业务仓库");
        if (inbound) {
            // 只有入库单能自行选库位，其他单据继承已核验的入库批次。
            require(canReadLocation() && view(Quality,"warehouseId"));
            // 拦截绕过前端联动直接提交的异仓、停用库位。
            var bins=locations.lockByIds(List.of(row.binId));
            check(!bins.isEmpty() && row.warehouseId.equals(bins.getFirst().getWarehouseId())
                    && Boolean.TRUE.equals(bins.getFirst().getEnabled()),"请选择收货仓库的启用库位");
        }
    }

    /** 依单据可写关联类型取得本人可选项，仓库、库位与来源单据分别检查权限。 */
    public List<Option> options(SupplyKind k,String field,Long parent,String search) {
        require(allowed(k.permission+"query") && k.inputs.contains(field) && view(k,field));
        // 仓库和库位来自基础档案，不作为供货单据枚举解析。
        if ("warehouseId".equals(field) || "binId".equals(field)) return storageOptions(k,field,parent,search);
        // 凭证科目没有外键，名称候选直接来自可查看的已审核科目。
        if (k==Subject && "name".equals(field)) {
            return find(k,null,search,APPROVED,1,100).getRecords().stream()
                    .map(row -> new Option(txt(row.id),row.name)).toList();
        }
        check(field.endsWith("Id") || field.equals("demand"),"该字段不支持查询关联选项");
        if ("demand".equals(field)) return demand(null,search).stream()
            .map(v->new Option(demandKey(v),v.getSourceOrderNo()+" · "+v.getItemName()+" · "+v.getPlannedQty().stripTrailingZeros().toPlainString()
                +(see("materialPlanLine","po")?" "+txt(v.getPo()):"")
                +(see("materialPlanLine","orderColor","orderSize")?" "+txt(v.getOrderColor())+" "+txt(v.getOrderSize()):""))).toList();
        if ("productionId".equals(field)||"purchaseId".equals(field)) return orderLines("productionId".equals(field),null,search,false)
            .stream().map(l->new Option(txt(l.getId()),lineLabel(l))).toList();
        if ("styleId".equals(field)) return styles(null,search).stream().limit(100)
            .map(s->new Option(txt(s.getId()),s.getCode()+" · "+s.getName())).toList();
        if ("materialId".equals(field)||"originalId".equals(field)) return items(null,search).stream()
            .map(i->new Option(txt(i.getId()),i.getCode()+" · "+i.getName())).toList();
        List<String> types=switch(field) {
            case "sourceId" -> k.sources;
            case "reservationId" -> List.of("Hold","Transit");
            case "subjectId" -> List.of("Subject");
            default -> List.of();
        };
        if (types.isEmpty()) return references(field,parent,null,search);
        var result=new ArrayList<Option>();
        for (var type:types) {
            var source=valueOf(type);
            if (!allowed(source.permission+"query") || !see(source.resource,"number","status")) continue;
            for (var r:find(source,null,search,source.posting?POSTED:APPROVED,1,100).getRecords()) {
                String title=view(source,"name") && source.inputs.contains("name") ? label(r) : r.number;
                if (r.materialId!=null && seeMaterial(source)) {
                    var visible=items(r.materialId,null);
                    if (visible.isEmpty()) continue;
                    title+=" · "+visible.getFirst().getName();
                }
                if (r.batch!=null && viewBatch(source)) title+=" · "+r.batch;
                if (r.quantity!=null && source.inputs.contains("quantity") && view(source,"quantity")) {
                    var shown=r.quantity;
                    String prefix=" × ";
                    if (source==Quality && view(source,"rejected")) {
                        shown=k==Inbound ? good(r) : num(r.rejected);
                        prefix=k==Inbound?" · 合格 ":" · 不合格 ";
                    }
                    if (source==Inbound && view(source,"available") && k!=Settlement) {
                        shown=available(r,null);
                        prefix=" · 可用 ";
                    }
                    title+=prefix+shown.stripTrailingZeros().toPlainString();
                }
                result.add(new Option(txt(r.id),title));
            }
        }
        return result;
    }
    private boolean viewBatch(SupplyKind k) {
        return k!=Substitute && view(k,"batch");
    }
    private boolean seeMaterial(SupplyKind k) {
        return view(k,"materialId");
    }

    public Map<String,Object> page(SupplyKind k,String search,String status,int page,int size) {
        return page(k,search,status,page,size,null);
    }
    public Map<String,Object> page(SupplyKind k,String search,String status,int page,int size,String extensionFilter) {
        check(page>=1 && size>=1 && size<=500,"页码或每页数量无效");
        var result=find(k,null,search,status,page,size,extensionFilter);
        // 先裁剪单据字段，再批量补齐仓库与库位标签。
        var records=result.getRecords().stream().map(r->project(k,r,false)).toList();
        bindStorage(k,result.getRecords(),records);
        return Map.of("list",records,"total",result.getTotal());
    }
    /** 读取授权记录 -> 沿用列表可见性与历史标签，不因未授权关联影响普通详情。 */
    public Map<String,Object> detail(SupplyKind k,Long id) {
        return detail(k,read(k,id,false));
    }

    /** 核验原单范围 -> 以同一记录组装详情 -> 仅检查模板实际引用的字段是否被裁剪。 */
    public Map<String,Object> webhookSnapshot(SupplyKind k, Long id, Set<String> paths) {
        // 原值只作权限裁剪判断，不向外发模块暴露实体或未授权主键。
        var row = read(k, id, false);
        // 完成仓库和库位授权后再比对，防止把未填充的标签认成无权限。
        var output = detail(k, row);
        verifySnapshot(row, output, paths);
        return output;
    }

    /** 按已验证路径检查来源 -> 原记录为空允许留空 -> 非空却不可见、用料缺行或缺列均拒发。 */
    static void verifySnapshot(SupplyRecord row, Map<String,Object> output, Set<String> paths) {
        for (String path : paths) {
            if (path.equals("revision") || path.startsWith("revision.")) {
                // 保存时 BOM 必须有用料，任一物料超出范围时 visibleRevision 会裁剪成空数组。
                require(output.get("revision") instanceof List<?> rows && !rows.isEmpty());
                if (path.startsWith("revision.")) {
                    // revisionFields 对每一行按面、辅料各自的来源权限移除列。
                    String key = path.substring("revision.".length());
                    for (Object line : (List<?>) output.get("revision")) {
                        require(line instanceof Map<?,?> fields && fields.containsKey(key));
                    }
                }
                continue;
            }
            if (output.containsKey(path)) continue;
            // 仅检查投影中会因关联、价格或仓库权限消失的键，不执行模板提供的属性表达式。
            boolean hasSource = switch (path) {
                case "sourceId" -> row.sourceId != null;
                case "reservationId" -> row.reservationId != null;
                case "subjectId" -> row.subjectId != null;
                case "warehouseId" -> row.warehouseId != null;
                case "binId" -> row.binId != null;
                case "productionId" -> row.productionId != null;
                case "demand" -> row.orderId != null;
                case "processId" -> row.processId != null;
                case "factoryId" -> row.factoryId != null;
                case "lineId" -> row.lineId != null;
                case "accountId" -> row.accountId != null;
                case "styleId" -> row.styleId != null;
                case "originalId" -> row.originalId != null;
                case "materialId" -> row.materialId != null;
                case "purchaseId" -> row.purchaseId != null;
                case "unit" -> row.unit != null;
                case "spec" -> row.spec != null;
                case "color" -> row.color != null;
                case "batch" -> row.batch != null;
                case "price" -> row.price != null;
                case "amount" -> row.amount != null;
                case "currency" -> row.currencyId != null;
                case "party" -> row.partyId != null || row.factoryId != null;
                case "balance", "available" -> true;
                default -> false;
            };
            require(!hasSource);
        }
    }

    /** 按业务字段组装静态值 -> 补全已授权仓库与库位标签。 */
    private Map<String,Object> detail(SupplyKind k, SupplyRecord row) {
        // 列表、详情和外发均通过同一字段裁剪入口。
        var output=project(k,row,true);
        bindStorage(k,List.of(row),List.of(output));
        return output;
    }
    private void text(Map<String,Object> output,SupplyKind k,String key,Object value) {
        if (value!=null && view(k,key)) output.put(key,value instanceof BigDecimal n?n.stripTrailingZeros().toPlainString():txt(value));
    }
    private void link(Map<String,Object> output,SupplyKind k,String key,Object value,String label) {
        if (value==null || blank(label) || !view(k,key)) return;
        output.put(key,txt(value));
        output.put(key+"Label",label);
    }
    private void bind(Map<String,Object> output,SupplyKind k,String key,Long id,SupplyKind type) {
        if (id==null || !view(k,key) || !allowed(type.permission+"query") || !view(type,"number")) return;
        var list=find(type,id,null,null,1,1).getRecords();
        if (!list.isEmpty()) link(output,k,key,id,type.inputs.contains("name") && view(type,"name")?label(list.getFirst()):list.getFirst().number);
    }

    private Map<String,Object> project(SupplyKind k,SupplyRecord r,boolean detail) {
        var out=new LinkedHashMap<String,Object>();
        out.put("id",txt(r.id));
        out.put("version",r.version);
        text(out,k,"number",r.number);
        text(out,k,"status",r.status);
        text(out,k,"createTime",r.getCreateTime());
        text(out,k,"updateTime",r.getUpdateTime());
        for (String key:k.inputs) {
            if (!view(k,key)) continue;
            Object v=property(r,key);
            if (v==null) continue;
            switch (key) {
                case "warehouseId","binId","sourceId","reservationId","subjectId","styleId","purchaseId","originalId","materialId" -> {}
                case "amount" -> { if (canPrice(r)) text(out,k,key,v); }
                case "productionId" -> orderLines(true,r.productionId,null,false).stream().findFirst()
                        .ifPresent(l->link(out,k,key,r.productionId,lineLabel(l)));
                case "demand" -> {
                    if (allowed("order:materialplan:query") && see("materialPlanLine","itemName","sourceOrderNo","plannedQty","remainingQty","itemId")) {
                        demand(r.orderId,null).stream().filter(l->demandKey(l).equals(v)).findFirst()
                            .ifPresent(l->link(out,k,key,v,l.getSourceOrderNo()+" · "+l.getItemName()));
                    }
                }
                case "processId","factoryId","lineId","accountId" -> {
                    try {
                        references(key,r.factoryId,(Long)v,null).stream().findFirst().ifPresent(o->link(out,k,key,v,o.label()));
                    } catch (BusinessException denied) { /* 无来源权限不返回主键和名称 */ }
                }
                default -> text(out,k,key,v);
            }
        }
        if (r.sourceId!=null) bind(out,k,"sourceId",r.sourceId,valueOf(dao.selectById(r.sourceId).kind));
        if (r.reservationId!=null) bind(out,k,"reservationId",r.reservationId,valueOf(dao.selectById(r.reservationId).kind));
        bind(out,k,"subjectId",r.subjectId,Subject);
        if (k==Bom) {
            styles(r.styleId,null).stream().findFirst().ifPresent(s->link(out,k,"styleId",r.styleId,s.getName()));
            if (detail && view(k,"revision") && see("productItem","materials")) out.put("revision",revisionFields(r,null,false));
        }
        if (k==Substitute) items(r.originalId,null).stream().findFirst().ifPresent(i->link(out,k,"originalId",r.originalId,i.getName()));
        if (r.materialId!=null && seeMaterial(k)) items(r.materialId,null).stream().findFirst()
                .ifPresent(i->link(out,k,"materialId",r.materialId,i.getCode()+" · "+i.getName()));
        if (r.purchaseId!=null && List.of(Receipt,Quality,Inbound,Return,Reject,Hold,Transit,Issue,Extra,Refund).contains(k)) {
            var line=orderLines(false,r.purchaseId,null,false);
            if (!line.isEmpty()) {
                link(out,k,"purchaseId",r.purchaseId,lineLabel(line.getFirst()));
                var resource=OrderKind.valueOf(orders.selectById(r.purchaseOrderId).getKind()).resource+"Line";
                if (see(resource,"unitName")) text(out,k,"unit",r.unit);
                if (see(resource,"spec")) text(out,k,"spec",r.spec);
                if (see(resource,"colorCode","color")) text(out,k,"color",r.color);
                text(out,k,"batch",r.batch);
            }
        }
        if (r.purchaseOrderId!=null && (view(k,"party") || view(k,"currency"))) {
            var order=orders.selectById(r.purchaseOrderId);
            if (order!=null && !orderLines(false,r.purchaseId,null,false).isEmpty()) {
                String res=OrderKind.valueOf(order.getKind()).resource;
                if (r.partyId!=null && see(res,"partyId") && allowed("partner:supplier:query") && see("partnerSupplier","name")
                        && !suppliers.suppliers(false,false,Set.of(r.partyId)).isEmpty()) text(out,k,"party",order.getPartyName());
                if (see(res,"currencyId") && allowed("basic:currency:query") && see("basicCurrency","name","code"))
                    text(out,k,"currency",order.getCurrencyName());
            }
        } else if (r.factoryId!=null && view(k,"party") && allowed("partner:factory:query") && see("partnerFactory","name","code")
                && view(Rate,"factoryId") && allowed(Rate.permission+"query")) {
            references("factoryId",null,r.factoryId,null).stream().findFirst().ifPresent(v->text(out,k,"party",v.label()));
        }
        if (k==Inbound && view(k,"quantity")) {
            text(out,k,"balance",dao.balance(r.id));
            text(out,k,"available",available(r,null));
        }
        if (k==Outsource || k==Accept || k==Settlement || k==Payment) {
            if (canPrice(r)) {
                text(out,k,"price",r.price);
                text(out,k,"amount",r.amount);
            }
        }
        if (detail && view(k,"status")) {
            out.put("history",dao.history(r.id,false).stream().map(x->Map.of("time",x.get("time"),"action",x.get("action"))).toList());
            if (k==Inbound && view(k,"balance") && view(k,"quantity")) out.put("movements",dao.history(r.id,true));
        }
        return out;
    }

    private Object property(SupplyRecord row,String key) {
        if ("demand".equals(key)) return demandKey(row);
        return org.springframework.beans.PropertyAccessorFactory.forBeanPropertyAccess(row).getPropertyValue(key);
    }
    private void patch(SupplyKind k,SupplyRecord r,Map<String,String> values,boolean create) {
        check(values!=null && k.inputs.containsAll(values.keySet()),"存在不允许提交的字段");
        var bean=org.springframework.beans.PropertyAccessorFactory.forBeanPropertyAccess(r);
        for (var entry:values.entrySet()) {
            String key=entry.getKey(), raw=entry.getValue();
            require(view(k,key));
            fields.requireEdit(k.resource+(create?"Create":""),key);
            String s=blank(raw)?null:raw.strip();
            try {
                if ("demand".equals(key)) {
                    check(s!=null && s.matches("[0-9]+/[0-9]+/[0-9]+"),"请从订单计划选择需求");
                    var parts=s.split("/");
                    r.orderId=Long.valueOf(parts[0]);
                    r.bomId=Long.valueOf(parts[1]);
                    r.styleLineId=Long.valueOf(parts[2]);
                } else if (s==null) bean.setPropertyValue(key,null);
                else if (key.endsWith("Id")) bean.setPropertyValue(key,Long.valueOf(s));
                else if (key.endsWith("Date")) bean.setPropertyValue(key,LocalDate.parse(s));
                else if (bean.getPropertyType(key)==BigDecimal.class) {
                    check(s.matches("[0-9]{1,14}([.][0-9]{1,10})?"),"数值最多 14 位整数、10 位小数");
                    bean.setPropertyValue(key,new BigDecimal(s));
                } else {
                    check(s.length()<=("remark".equals(key)?1000:200),"填写内容过长");
                    bean.setPropertyValue(key,s);
                }
            } catch (NumberFormatException | java.time.format.DateTimeParseException ex) {
                throw new BusinessException(UserErrorCode.PARAM_ERROR,"日期、数字或关联选择无效");
            }
        }
        for (var key:k.required) {
            require(view(k,key));
            check(property(r,key)!=null,"请完整填写必填项");
        }
    }

    /** 在同一事务内锁定单据和来源，复核版本、占用及字段权限。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public String execute(SupplyKind k,String action,Command command) {
        require(allowed(k.permission+"query") && allowed(k.permission+action) && view(k,"status"));
        boolean add="add".equals(action), update="update".equals(action);
        var r=add ? new SupplyRecord() : read(k,command.id(),true);
        if (add) {
            check(command.id()==null,"新增不能指定主键");
            r.id=IdWorker.getId();
            r.kind=k.name();
            r.departmentId=RequestUtil.getRequestUser().getDepartmentId();
            check(r.departmentId!=null,"请先设置建档部门");
            if (k.scope!=null) {
                var scope=resolver.resolve(k.scope);
                require(!"NONE".equals(scope.kind().name()) &&
                    (!"DEPARTMENTS".equals(scope.kind().name())||scope.departmentIds().contains(r.departmentId)));
            }
            r.status=DRAFT;
            r.version=0;
            r.deleted=false;
            r.number=numbers.generateOrderNo(BizOrderTypeEnum.valueOf("SUPPLY_"+k.name().toUpperCase(Locale.ROOT)));
        } else check(Objects.equals(command.version(),r.version),"版本已变化，请刷新");
        // 作废、冲销和换仓都须能操作原仓，防止将只读仓的单据转到本人仓库。
        if (!add && r.warehouseId!=null) require(includes(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE),r.warehouseId));
        var old=r.status;
        if (add || update) {
            check(DRAFT.equals(old),"只有草稿可以编辑");
            if (k.requiresTransfer()) require(allowed(k.permission+"transfer"));
            var values=command.values();
            if (update && values==null && command.extensions()!=null && !command.extensions().isEmpty()) {
                values=Map.of();
            }
            patch(k,r,values,add);
        } else {
            check(command.extensions()==null && (command.values()==null || command.values().isEmpty()),"流程操作不能修改表单");
            r.status=next(k,old,action);
        }
        boolean release="void".equals(action)||"reverse".equals(action);
        if (release) {
            check(!dao.usedRecord(r.id),"存在有效下游，请先撤销下游单据");
            if (k==Inbound) {
                check(dao.balance(r.id).compareTo(POSTED.equals(old)?r.quantity:ZERO)==0,"入库批次已发生出库");
            }
            if (r.lotId!=null) dao.lock(r.lotId);
            if (k==Refund && POSTED.equals(old)) check(available(dao.selectById(r.lotId),null).compareTo(r.quantity)>=0,"冲销退料将导致库存不足");
        } else if (!"disable".equals(action)) {
            validate(k,r,add,update);
        }
        RequestUtil.verifyCurrentSession();
        if (add) check(dao.insert(r)==1,"未能保存");
        else {
            var condition=Wrappers.lambdaUpdate(SupplyRecord.class).eq(SupplyRecord::getId,r.id)
                    .eq(SupplyRecord::getKind,r.kind).eq(SupplyRecord::getStatus,old);
            // 更新时再次限定原记录的仓库，未关联仓库的单据继续按本人或部门授权处理。
            var scope=resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE);
            if (scope.kind()!=ResolvedDataScope.Kind.ALL) {
                // 用户可操作的仓库覆盖原仓与新仓，先前已校验实际更新目标。
                condition.and(q -> q.isNull(SupplyRecord::getWarehouseId)
                        .or(!scope.warehouseIds().isEmpty()).in(!scope.warehouseIds().isEmpty(),SupplyRecord::getWarehouseId,scope.warehouseIds()));
            }
            if (k==Bom || k==Substitute) condition.in(SupplyRecord::getStyleId,styles(null,null).stream().map(ProductItemEntity::getId).toList());
            check(dao.update(r,k.scope==null?condition:scopes.update(condition,k.scope,SupplyRecord::getDepartmentId,
                    SupplyRecord::getCreateBy))==1,"记录已变化或无操作权限");
        }
        BigDecimal delta=ZERO;
        if (r.lotId!=null && ("post".equals(action)||("reverse".equals(action)&&POSTED.equals(old)))) {
            delta=(k==Inbound || k==Refund)?r.quantity:r.quantity.negate();
            if (release) delta=delta.negate();
        }
        if (delta.signum()<0) {
            check(dao.balance(r.lotId).add(delta).signum()>=0,"过账后库存不足");
        }
        check(dao.event(IdWorker.getId(),r,action,delta,RequestUtil.getRequestUserId(),java.time.LocalDateTime.now())==1,"记账失败");
        // 新增和草稿编辑沿用同一事务、版本与仓库范围，流程操作不得夹带动态字段。
        if (add || update && command.extensions()!=null) {
            pageFields.save(k.resource,r.id,command.extensions(),add);
        }
        return txt(r.id);
    }

    static String next(SupplyKind k,String old,String action) {
        String next=switch(action) {
            case "approve" -> DRAFT.equals(old)?APPROVED:null;
            case "post" -> k.posting && APPROVED.equals(old)?POSTED:null;
            case "reverse" -> !k.archive() && (APPROVED.equals(old)||POSTED.equals(old))?"REVERSED":null;
            case "void" -> DRAFT.equals(old)?"VOID":null;
            case "disable" -> k.archive() && APPROVED.equals(old)?"DISABLED":null;
            case "enable" -> k.archive() && "DISABLED".equals(old)?APPROVED:null;
            default -> null;
        };
        check(next!=null,"当前状态不允许此操作");
        return next;
    }
    private static BigDecimal sum(Stream<SupplyRecord> stream) {
        return stream.map(r->num(r.quantity)).reduce(ZERO,BigDecimal::add);
    }
    private Stream<SupplyRecord> others(SupplyRecord r,SupplyKind kind) {
        return dao.children(r.sourceId).stream().filter(v->!v.id.equals(r.id)&&kind.name().equals(v.kind));
    }
    private List<SupplyRecord> matching(SupplyRecord r) {
        var query=Wrappers.lambdaQuery(SupplyRecord.class).eq(SupplyRecord::getKind,r.kind)
            .ne(SupplyRecord::getId,r.id).in(SupplyRecord::getStatus,ACTIVE);
        switch(valueOf(r.kind)) {
            case Subject -> query.eq(SupplyRecord::getName,r.name);
            case Bom -> query.eq(SupplyRecord::getStyleId,r.styleId).eq(SupplyRecord::getName,r.name);
            case Schedule,Outsource -> query.eq(SupplyRecord::getProductionId,r.productionId)
                    .eq(r.processId!=null,SupplyRecord::getProcessId,r.processId);
            case Issue -> query.eq(SupplyRecord::getBomId,r.bomId).eq(SupplyRecord::getStyleLineId,r.styleLineId);
            case Substitute -> query.eq(SupplyRecord::getSourceId,r.sourceId).eq(SupplyRecord::getOriginalId,r.originalId)
                    .eq(SupplyRecord::getMaterialId,r.materialId);
            default -> throw new IllegalArgumentException(r.kind);
        }
        return dao.selectList(query);
    }
    private OrderLineEntity order(SupplyRecord r,boolean production) {
        var list=orderLines(production,production?r.productionId:r.purchaseId,null,true);
        check(!list.isEmpty(),"请选择可见的已审订单明细");
        var l=list.getFirst();
        var h=orders.selectById(l.getOrderId());
        check(!"PENDING".equals(h.getAdjustmentStatus()),"请先完成订单调整审批");
        if (production) {
            r.orderId=h.getId();
            r.styleId=l.getItemId();
            return l;
        }
        var resource=OrderKind.valueOf(h.getKind()).resource+"Line";
        require(see(resource,"unitName","colorCode","color","spec"));
        r.purchaseOrderId=h.getId();
        r.materialId=l.getItemId();
        r.partyId=h.getPartyId();
        r.currencyId=h.getCurrencyId();
        r.unitCost=l.getPrice();
        r.unit=l.getUnitName();
        r.color=blank(l.getColorCode())?l.getColor():l.getColorCode();
        r.spec=l.getSpec();
        return l;
    }
    private void inherit(SupplyKind k,SupplyRecord r,SupplyRecord from) {
        var source=valueOf(from.kind);
        require(view(k,"sourceId"));
        if (source.inputs.contains("quantity")) require(view(source,"quantity"));
        if (source.inputs.contains("rejected")) require(view(source,"rejected"));
        r.warehouseId=from.warehouseId;
        if (k!=Inbound) r.binId=from.binId;
        r.materialId=k==Substitute?r.materialId:from.materialId;
        r.batch=from.batch;
        r.spec=from.spec;
        r.color=from.color;
        r.unit=from.unit;
        r.purchaseId=from.purchaseId;
        r.purchaseOrderId=from.purchaseOrderId;
        r.partyId=from.partyId;
        r.currencyId=from.currencyId;
        r.unitCost=from.unitCost;
        r.lotId=from.lotId;
        r.styleId=from.styleId;
        r.factoryId=from.factoryId;
        r.processId=from.processId;
        if (k==Progress || k==Accept) r.productionId=from.productionId;
        if (k==Refund) {
            r.bomId=from.bomId;
            r.styleLineId=from.styleLineId;
        }
        if (k==Refund || r.bomId==null) r.orderId=from.orderId;
        if (r.purchaseId!=null) {
            var visible=orderLines(false,r.purchaseId,null,true);
            check(!visible.isEmpty(),"采购来源不可用");
        }
        if (r.lotId!=null) dao.lock(r.lotId);
    }
    private void validate(SupplyKind k,SupplyRecord r,boolean add,boolean update) {
        if (r.quantity!=null) check(r.quantity.signum()>0,"数量或替代系数必须大于零");
        if (r.rejected!=null) check(good(r).signum()>=0,"不合格数不能超过总数");
        if (k==Quality && num(r.rejected).signum()>0) check(!blank(r.defect),"请说明不合格原因");
        if (r.dueDate!=null) check(!r.dueDate.isBefore(r.bizDate),"交期不能早于业务日期");
        for (String key:List.of("factoryId","lineId","processId","accountId")) {
            if (k.inputs.contains(key) && property(r,key)!=null) {
                require(view(k,key));
                check(!references(key,r.factoryId,(Long)property(r,key),null).isEmpty(),"关联资料不可用");
            }
        }
        SupplyRecord parent=null;
        if (!k.sources.isEmpty()) {
            parent=origin(r.sourceId,k.sources,true);
            inherit(k,r,parent);
        }
        // 来源单据可能已换仓，按本次实际继承的归属再校验操作范围。
        if (r.warehouseId!=null) validateStorage(r, k==Inbound);
        if (k.archive()) {
            check(matching(r).isEmpty(),"已存在同名科目");
            return;
        }
        switch(k) {
            case Receipt,Transit -> {
                var l=order(r,false);
                var claims=dao.reservations(r.purchaseId).stream().filter(x->!r.id.equals(x.id)).toList();
                if (k==Receipt) {
                    var received=sum(claims.stream().filter(x->"Receipt".equals(x.kind)));
                    check(received.add(r.quantity).compareTo(l.getQuantity())<=0,"收货超过采购剩余量");
                } else {
                    check(l.getDemandShares()==null || l.getDemandShares().portions().isEmpty(),"该采购已分摊订单需求，不能重复抵扣");
                    var used=sum(claims.stream().filter(x->"Transit".equals(x.kind) || "Receipt".equals(x.kind)));
                    check(used.add(r.quantity).compareTo(l.getQuantity())<=0,"在途可用量不足，请改用实存批次");
                    plan(k,r,add);
                }
            }
            case Quality,Inbound,Reject,Accept,Progress -> {
                var limit=k==Inbound ? good(parent) : k==Reject ? parent.rejected : parent.quantity;
                check(sum(others(r,k)).add(r.quantity).compareTo(num(limit))<=0,"超过来源剩余数量");
                if (k==Inbound) {
                    r.lotId=r.id;
                }
                if (k==Accept) {
                    require(canPrice(parent));
                    r.price=parent.price;
                    r.amount=money(good(r),r.price);
                }
            }
            case Return,Issue,Extra,Hold -> {
                if (k==Extra) order(r,true);
                if (k==Issue || k==Hold) plan(k,r,add);
                if (k==Return) {
                    var settled=sum(others(r,Settlement));
                    check(settled.add(sum(others(r,Return))).add(r.quantity).compareTo(parent.quantity)<=0,"已有结算占用，请先处理结算");
                }
                var free=available(parent,r.id);
                if (k==Issue && r.reservationId!=null) free=free.add(reservation(r));
                check(free.compareTo(r.quantity)>=0,"可用库存不足，已扣除其他草稿和预留");
            }
            case Refund -> check(sum(others(r,k)).add(r.quantity).compareTo(parent.quantity)<=0,"退料超过原领料数量");
            case Bom -> {
                require(view(k,"revision"));
                check(!styles(r.styleId,null).isEmpty() && dao.lockStyle(r.styleId)!=null,"款号不可用");
                check(matching(r).isEmpty(),"该款号已有同名版本");
                if (add || update) { require(see("supplyBomLine","materialId","quantity")); snapshot(r); }
                else check(!visibleRevision(r).isEmpty(),"版本用料不可用");
            }
            case Substitute -> {
                check(!r.originalId.equals(r.materialId) && matching(r).isEmpty(),"原料与替代料不能相同或重复");
                require(view(Bom,"revision") && see("supplyBomLine","materialId"));
                check(visibleRevision(parent).stream().anyMatch(x->txt(r.originalId).equals(x.get("materialId"))),"原料不属于该版本");
                check(!items(r.materialId,null).isEmpty(),"替代料不可用");
            }
            case Rate -> check(r.price.signum()>0,"工价必须大于零");
            case Schedule,Outsource -> {
                var l=order(r,true);
                check(sum(matching(r).stream()).add(r.quantity).compareTo(l.getQuantity())<=0,"超过生产明细可安排数量");
                if (k==Schedule) capacity(r);
                else {
                    require(view(Rate,"price"));
                    r.price=parent.price;
                    r.amount=money(r.quantity,r.price);
                }
            }
            case Settlement -> {
                origin(r.subjectId,List.of("Subject"),true);
                var returned=sum(others(r,Return));
                check(sum(others(r,k)).add(r.quantity).add(returned).compareTo(good(parent))<=0,"可结算数量不足");
                require(canPrice(parent));
                r.price=parent.unitCost!=null?parent.unitCost:parent.price;
                r.amount=money(r.quantity,r.price);
                r.lotId=null;
            }
            case Payment -> {
                require(canPrice(parent) && view(Settlement,"amount"));
                var used=others(r,Payment).map(x->x.amount).reduce(ZERO,BigDecimal::add);
                check(r.amount.signum()>0 && used.add(r.amount).compareTo(parent.amount)<=0,"金额必须为正且不超过未付余额");
                r.lotId=null;
            }
            default -> throw new IllegalArgumentException(r.kind);
        }
    }

    static BigDecimal money(BigDecimal qty,BigDecimal price) {
        check(price!=null && price.signum()>0,"来源没有有效单价");
        var result=qty.multiply(price).setScale(10,RoundingMode.HALF_UP);
        check(result.precision()<=36,"计算金额超出范围");
        return result;
    }
    private boolean canPrice(SupplyRecord r) {
        if (r.purchaseOrderId!=null) {
            var h=orders.selectById(r.purchaseOrderId);
            return h!=null && see(OrderKind.valueOf(h.getKind()).resource+"Line","price")
                && !orderLines(false,r.purchaseId,null,false).isEmpty();
        }
        if (!allowed(Rate.permission+"query") || !view(Rate,"price")) return false;
        SupplyRecord origin=r;
        while (origin!=null && !"Rate".equals(origin.kind) && origin.sourceId!=null) {
            var next=dao.selectById(origin.sourceId);
            if (next==null || !allowed(valueOf(next.kind).permission+"query")
                    || find(valueOf(next.kind),next.id,null,null,1,1).getRecords().isEmpty()) return false;
            origin=next;
        }
        return origin!=null && "Rate".equals(origin.kind);
    }
    private void capacity(SupplyRecord r) {
        check(r.capacity.signum()>0,"当日产能必须大于零");
        check(dao.lockLine(r.lineId,r.factoryId)!=null,"生产线不可用");
        var rows=dao.selectList(Wrappers.lambdaQuery(SupplyRecord.class).eq(SupplyRecord::getLineId,r.lineId)
            .eq(SupplyRecord::getBizDate,r.bizDate).eq(SupplyRecord::getKind,r.kind)
            .ne(SupplyRecord::getId,r.id).in(SupplyRecord::getStatus,ACTIVE));
        check(rows.stream().allMatch(v->v.capacity.compareTo(r.capacity)==0),"同一生产线当日产能须一致");
        check(sum(rows.stream()).add(r.quantity).compareTo(r.capacity)<=0,"超过该生产线当日剩余产能");
    }
    private List<MaterialPlanLineVO> visiblePlan(SupplyRecord r) {
        return demand(r.orderId,null).stream().filter(v->demandKey(v).equals(demandKey(r))).toList();
    }
    private void plan(SupplyKind k,SupplyRecord r,boolean add) {
        check(dao.lockOrder(r.orderId)!=null,"需求来源不可用");
        var list=visiblePlan(r);
        check(!list.isEmpty(),"需求不存在或不在授权范围内");
        var target=list.getFirst();
        var purchase=lines.selectById(r.purchaseId);
        require(see("materialPlanLine","spec","unitName","colorCode","color","itemId"));
        check(Objects.equals(target.getItemId(),r.materialId) && Objects.equals(txt(target.getUnitName()),txt(r.unit))
            && (blank(target.getSpec())||target.getSpec().equals(r.spec))
            && (blank(target.getColorCode())||target.getColorCode().equals(r.color)
                    || (blank(purchase.getColorCode()) && !blank(target.getColor()) && target.getColor().equals(purchase.getColor()))),"物料、单位、规格或颜色与计划不符");
        if (k==Issue) {
            var issued=sum(matching(r).stream());
            check(issued.add(r.quantity).compareTo(target.getPlannedQty())<=0,"超过订单用量，额外领用请走生产补料");
        } else {
            var old=add?null:dao.selectById(r.id);
            var self=old!=null && Objects.equals(demandKey(old),demandKey(r)) ? old.quantity : ZERO;
            check(target.getRemainingQty().add(self).compareTo(r.quantity)>=0,"超过待覆盖需求");
            if (k==Hold) check(orders.selectById(r.purchaseOrderId)!=null &&
                (lines.selectById(r.purchaseId).getDemandShares()==null || lines.selectById(r.purchaseId).getDemandShares().portions().isEmpty()),
                "采购已关联用料计划，不可重复抵扣");
        }
    }

    /** 同一采购行到货后，按入库先后把在途预留分配给在库批次。 */
    private BigDecimal reserved(SupplyRecord lot,Long except,Long specific) {
        var docs=dao.reservations(lot.purchaseId);
        BigDecimal local=ZERO,transit=ZERO;
        for (var hold:docs) {
            if (hold.id.equals(except) || !List.of("Hold","Transit").contains(hold.kind)) continue;
            var used=sum(docs.stream().filter(x->!x.id.equals(except)&&hold.id.equals(x.reservationId)));
            var left=hold.quantity.subtract(used).max(ZERO);
            if ("Transit".equals(hold.kind)) transit=transit.add(left);
            else if (lot.id.equals(hold.sourceId) && (specific==null || specific.equals(hold.id))) local=local.add(left);
        }
        if (specific!=null && docs.stream().anyMatch(h->specific.equals(h.id)&&"Hold".equals(h.kind))) return local;
        var earlier=ZERO;
        for (var d:docs) {
            if (!"Inbound".equals(d.kind)||!POSTED.equals(d.status)||d.id>=lot.id) continue;
            var occupied=sum(docs.stream().filter(x->d.id.equals(x.sourceId)&&"Hold".equals(x.kind)));
            earlier=earlier.add(dao.balance(d.id).subtract(occupied).max(ZERO));
        }
        var onLot=transit.subtract(earlier).max(ZERO).min(dao.balance(lot.id).subtract(local).max(ZERO));
        return specific==null?local.add(onLot):onLot;
    }
    private BigDecimal available(SupplyRecord lot,Long except) {
        var pending=sum(dao.children(lot.id).stream().filter(v->!v.id.equals(except) && !POSTED.equals(v.status)
                && List.of("Issue","Extra","Return").contains(v.kind)));
        return dao.balance(lot.id).subtract(pending).subtract(reserved(lot,except,null)).max(ZERO);
    }
    private BigDecimal reservation(SupplyRecord r) {
        var hold=origin(r.reservationId,List.of("Hold","Transit"),true);
        check(demandKey(hold).equals(demandKey(r)) && r.purchaseId.equals(hold.purchaseId)
                && ("Transit".equals(hold.kind)||r.sourceId.equals(hold.sourceId)),"抵扣单与订单需求或批次不匹配");
        var used=sum(dao.reservations(r.purchaseId).stream().filter(x->!r.id.equals(x.id)&&hold.id.equals(x.reservationId)));
        check(used.add(r.quantity).compareTo(hold.quantity)<=0,"抵扣单剩余数量不足");
        var qty=reserved(dao.selectById(r.sourceId),r.id,hold.id);
        check(qty.compareTo(r.quantity)>=0,"本批次分配到的抵扣数不足");
        return r.quantity;
    }

    /** 版本只保存已核验的生产用料快照。来源更新后须显式新建版本。 */
    private void snapshot(SupplyRecord r) {
        require(see("productItem","materials"));
        var source=materials.selectList(Wrappers.lambdaQuery(ProductItemMaterialEntity.class)
            .eq(ProductItemMaterialEntity::getItemId,r.styleId).orderByAsc(ProductItemMaterialEntity::getSortOrder,ProductItemMaterialEntity::getId));
        check(!source.isEmpty(),"当前款号没有用料");
        List<Map<String,String>> data=new ArrayList<>();
        for (var m:source) {
            check(!items(m.getMaterialId(),null).isEmpty(),"款号用料不可用");
            var v=new LinkedHashMap<String,String>();
            v.put("materialId",txt(m.getMaterialId()));
            v.put("quantity",txt(m.getQuantity()));
            v.put("unitName",m.getSnapshot()==null?"":txt(m.getSnapshot().getProcessUnit()));
            v.put("specName",txt(m.getSpecName()));
            v.put("colorNumber",txt(m.getColorNumber()));
            v.put("styleColor",txt(m.getStyleColor()));
            v.put("styleSize",txt(m.getStyleSize()));
            v.put("usageName",txt(m.getUsageName()));
            v.put("lossRate",txt(m.getLossRate()));
            data.add(v);
        }
        try { r.revision=json.writeValueAsString(data); }
        catch (java.io.IOException ex) {throw new IllegalStateException("用料快照保存失败",ex);}
    }
    private List<Map<String,String>> visibleRevision(SupplyRecord r) {
        try {
            List<Map<String,String>> data=json.readValue(r.revision,new TypeReference<>(){});
            for (var v:data) {
                var selected=items(Long.valueOf(v.get("materialId")),null);
                if (selected.isEmpty()) return List.of();
                var material=selected.getFirst();
                v.put("materialName",material.getName());
                v.put("materialCode",material.getCode());
                v.put("sourceVersion",txt(material.getVersion()));
                v.put("accessoryFlag",txt(material.getAccessoryFlag()));
            }
            return data;
        } catch (java.io.IOException ex) {throw new IllegalStateException("用料快照读取失败",ex);}
    }

    /** 按可见款号列出审核版本，替代审批作为可选方案，永不静默改原物料。 */
    public List<Option> versions(SupplyKind k,Long styleId) {
        require(k==Bom && allowed(Bom.permission+"transfer") && allowed(Bom.permission+"query")
                && allowed("order:productionorder:query") && see("productionOrder","productionBom")
                && see(Bom.resource,"number","status","name","styleId","revision") && see("productItem","materials"));
        check(!styles(styleId,null).isEmpty(),"款号不在授权范围内");
        var rows=dao.selectList(Wrappers.lambdaQuery(SupplyRecord.class).eq(SupplyRecord::getStyleId,styleId)
                .eq(SupplyRecord::getKind,"Bom").eq(SupplyRecord::getStatus,APPROVED)
                .orderByDesc(SupplyRecord::getCreateTime));
        var result=new ArrayList<Option>();
        for (var row:rows) {
            result.add(new Option(txt(row.id),label(row)));
            if (!substitutionAllowed()) continue;
            for (var sub:dao.children(row.id)) {
                if (!APPROVED.equals(sub.status)||!"Substitute".equals(sub.kind)) continue;
                var a=items(sub.originalId,null);
                var b=items(sub.materialId,null);
                if (!a.isEmpty()&&!b.isEmpty()) result.add(new Option(row.id+"/"+sub.id,
                        label(row)+" · "+a.getFirst().getName()+" → "+b.getFirst().getName()+" × "+
                                sub.quantity.stripTrailingZeros().toPlainString()));
            }
        }
        return result;
    }

    private boolean substitutionAllowed() {
        return allowed(Substitute.permission+"query") && see(Substitute.resource,"sourceId","originalId",
                "materialId","status","number","quantity") && see("supplyBomLine","materialId","quantity");
    }

    public List<Map<String,String>> transfer(SupplyKind k,Long styleId,Long id,Long substitute) {
        String selected=id+(substitute==null?"":"/"+substitute);
        require(versions(k,styleId).stream().anyMatch(v->v.value().equals(selected)));
        var bom=origin(id,List.of("Bom"),false);
        var sub=substitute==null?null:origin(substitute,List.of("Substitute"),false);
        require(see("productionOrderBom","itemId","materialId","quantity","accessoryFlag"));
        var result=revisionFields(bom,sub,true);
        check(!result.isEmpty(),"版本用料失效，请检查物料档案");
        return result;
    }

    private List<Map<String,String>> revisionFields(SupplyRecord r,SupplyRecord sub,boolean transfer) {
        var data=visibleRevision(r);
        for (var row:data) {
            if (sub!=null && txt(sub.originalId).equals(row.get("materialId"))) {
                var before=items(sub.originalId,null).getFirst();
                var after=items(sub.materialId,null).getFirst();
                check(Objects.equals(before.getProcessUnitId(),after.getProcessUnitId())
                        && before.getProcessUnitId()!=null,"替代物料工艺单位不一致，请先换算");
                var qty=new BigDecimal(row.get("quantity")).multiply(sub.quantity).stripTrailingZeros();
                check(qty.scale()<=8,"替代后的单耗超过订单精度，请核对系数");
                row.put("quantity",qty.toPlainString());
                row.put("materialId",txt(after.getId()));
                row.put("materialName",after.getName());
                row.put("materialCode",after.getCode());
                row.put("accessoryFlag",txt(after.getAccessoryFlag()));
                row.put("sourceVersion",txt(after.getVersion()));
                row.remove("specName");
                row.remove("colorNumber");
            }
            var source=MaterialArchive.of(Boolean.valueOf(row.get("accessoryFlag"))).resource;
            if (!see(source,"specifications")) row.remove("specName");
            if (!see(source,"colors")) row.remove("colorNumber");
            if (!see(source,"processUnitId")) row.remove("unitName");
            row.keySet().removeIf(key->!see("supplyBomLine",key) || (transfer&&!see("productionOrderBom",key)));
            if (transfer) {
                check(row.keySet().containsAll(List.of("materialId","quantity","accessoryFlag")),"缺少用料字段权限");
                row.put("itemId",txt(r.styleId));
                if (see("productionOrderBom","itemCode")) row.put("itemCode",styles(r.styleId,null).getFirst().getCode());
            }
        }
        return data;
    }

    /** 批次库存按仓库授权读取。禁止借库存查询返回其他部门的采购及入库单头。 */
    public Map<String,Object> inventory(SupplyKind kind,Long id,String keyword,Long warehouseId,int page,int size) {
        return inventory(kind,id,keyword,warehouseId,page,size,null);
    }
    public Map<String,Object> inventory(SupplyKind kind,Long id,String keyword,Long warehouseId,int page,int size,String extensionFilter) {
        require(kind==Inbound && allowed(Inbound.permission+"inventory") && see(Inbound.resource,"warehouseId","materialId")
                && canReadWarehouse());
        check(size>0 && size<=500 && page>0,"分页范围无效");
        var q=Wrappers.lambdaQuery(SupplyRecord.class).eq(SupplyRecord::getKind,"Inbound")
                .eq(SupplyRecord::getStatus,POSTED).eq(id!=null,SupplyRecord::getId,id)
                .eq(warehouseId!=null,SupplyRecord::getWarehouseId,warehouseId)
                .orderByDesc(SupplyRecord::getId);
        // 应用代办在绑定身份时已按双方仓库范围求交，批次查询与业务单据使用同一权限来源。
        var scope=resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY);
        if (scope.kind()!=ResolvedDataScope.Kind.ALL) {
            if (scope.warehouseIds().isEmpty()) return Map.of("list",List.of(),"total",0);
            // 分页前限制仓库，以免总数泄露范围外库存。
            q.in(SupplyRecord::getWarehouseId,scope.warehouseIds());
        }
        // 筛选和总数同样只使用可见物料。
        var materialMap=new HashMap<Long,MaterialItemEntity>();
        for (var type:MaterialArchive.values()) {
            if (!allowed(type.permission+"query") || !see(type.resource,"code","name")) continue;
            var source=Wrappers.lambdaQuery(MaterialItemEntity.class).select(MaterialItemEntity::getId,
                    MaterialItemEntity::getName,MaterialItemEntity::getCode,MaterialItemEntity::getAccessoryFlag)
                    .eq(MaterialItemEntity::getAccessoryFlag,type.accessory());
            items.selectList(scopes.query(source,type.scope,MaterialItemEntity::getDepartmentId))
                    .forEach(item->materialMap.put(item.getId(),item));
        }
        if (materialMap.isEmpty()) return Map.of("list",List.of(),"total",0);
        q.in(SupplyRecord::getMaterialId,materialMap.keySet());
        if (!blank(keyword)) {
            var ids=materialMap.values().stream().filter(i->txt(i.getName()).contains(keyword)||txt(i.getCode()).contains(keyword))
                    .map(MaterialItemEntity::getId).toList();
            if (ids.isEmpty()&&!view(kind,"batch")) return Map.of("list",List.of(),"total",0);
            q.and(filter->{
                if (!ids.isEmpty()) filter.in(SupplyRecord::getMaterialId,ids);
                if (view(kind,"batch")) filter.or().like(SupplyRecord::getBatch,keyword);
            });
        }
        if (!blank(extensionFilter)) {
            require(allowed(Inbound.permission+"query"));
            pageFields.restrict(q,Inbound.resource,extensionFilter);
        }
        var result=dao.selectPage(new Page<>(page,size),q);
        var records=new ArrayList<Map<String,Object>>();
        for (var r:result.getRecords()) {
            var row=new LinkedHashMap<String,Object>();
            row.put("id",txt(r.id));
            var material=materialMap.get(r.materialId);
            String res=MaterialArchive.of(material.getAccessoryFlag()).resource;
            link(row,kind,"materialId",r.materialId,material.getCode()+" · "+material.getName());
            text(row,kind,"batch",r.batch);
            if (see(res,"specifications")) text(row,kind,"spec",r.spec);
            if (see(res,"colors")) text(row,kind,"color",r.color);
            if (see(res,"purchaseUnitId")) text(row,kind,"unit",r.unit);
            if (view(kind,"balance")) {
                text(row,kind,"balance",dao.balance(r.id));
                if (id!=null) row.put("movements",dao.history(r.id,true));
            }
            if (view(kind,"available")) text(row,kind,"available",available(r,null));
            records.add(row);
        }
        // 批次展示沿用入库单仓库、库位字段授权。
        bindStorage(kind,result.getRecords(),records);
        return Map.of("total",result.getTotal(),"list",records);
    }
}
