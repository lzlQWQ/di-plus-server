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
import com.diluxue.diplus.boot.module.business.basic.warehouse.service.WarehouseUsage;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.order.service.impl.MaterialPlanService;
import com.diluxue.diplus.boot.module.business.product.item.dao.*;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.*;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.constant.InspectionType;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.annotation.Resource;
import org.springframework.beans.BeanUtils;
import org.apache.commons.lang3.StringUtils;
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
    @Resource
    private UserDao users;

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
    /** 内部批次仅可用于生产与库存预留，不能作为采购退货、应付结算来源。 */
    private static final Set<SupplyKind> LOT_CONSUMERS = Set.of(Issue, Extra, Hold);

    public record Command(Long id, Integer version, @AuditField(policy = AuditFieldPolicy.IGNORE) Map<String,String> values,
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
    /** 校验单据字段 -> 对检验单继承的收货属性追加来源权限，列表、详情、转单和外发保持一致。 */
    private boolean view(SupplyKind k, String key) {
        // 与继承值同名的原始输入（例如检验数量）仍由当前检验单独立控制。
        if (!fields.canView(k.resource, key)) return false;
        // 收货带入的批次、仓库和采购属性不得通过检验单重新放行。
        return !k.inspection() || switch (key) {
            case "materialId", "unit", "spec", "color", "purchaseId", "batch", "warehouseId", "party" ->
                    fields.canView(Receipt.resource, key);
            default -> true;
        };
    }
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

    /**
     * 校验收货、采购、物料三重来源权限 -> 查询可引用的收货主键或对应检验单主键。
     * @param kind 独立的面料或辅料检验入口
     * @param documents 为空引用时取收货，传集合时按检验主键收敛
     * @return 来源可见的主键，缺少来源权限时返回空集合
     */
    private List<Long> inspectionReferences(SupplyKind kind, List<Long> documents) {
        // 采购单和物料必须与当前检验类别逐项匹配。
        boolean accessory = kind == AccessoryQuality;
        // 用路径决定采购单权限与范围。
        var order = accessory ? OrderKind.ACCESSORY_PURCHASE : OrderKind.FABRIC_PURCHASE;
        // 面料、辅料授权隔离，不能采用调用方提交的类别。
        var material = MaterialArchive.of(accessory);
        // 查询、下拉和写入复用相同的来源字段，防止间接看到收货单号或物料。
        if (!canReadInspectionSources(order, fields)) {
            // 上游任一授权缺失，候选与列表都不可发现关联记录。
            return List.of();
        }
        // 来源只能按实际操作范围引用，不使用额外本人关联查看权。
        return dao.inspectionReferences(accessory, resolver.resolve(Receipt.scope), resolver.resolve(order.scope),
                resolver.resolve(material.scope), documents);
    }

    /** 按采购类型 -> 核验收货、采购与物料查看权。订单合格量汇总也须遵守相同规则。 */
    public static boolean canReadInspectionSources(OrderKind order, FieldAccess fields) {
        // 验证物料实际入口和字段，不以采购字段代替档案授权。
        var material = MaterialArchive.of(order.accessory());
        // 仅当所有必要字段均可读时，允许进入具体记录范围核对。
        return allowed(Receipt.permission + "query")
                && Stream.of("number", "status", "quantity", "materialId").allMatch(key -> fields.canView(Receipt.resource, key))
                && allowed("order:" + order.resource.toLowerCase(Locale.ROOT) + ":query")
                && Stream.of("orderNo", "lines", "status").allMatch(key -> fields.canView(order.resource, key))
                && Stream.of("itemId", "itemName", "quantity").allMatch(key -> fields.canView(order.resource + "Line", key))
                && allowed(material.permission + "query") && fields.canView(material.resource, "code")
                && fields.canView(material.resource, "name");
    }

    /**
     * 核对入口 -> 按来源权限收敛待查的检验单，目标范围由列表及工作簿各自追加。
     * @param kind 面辅料检验单
     * @param subset 指定检验单集合，空引用表示所有
     * @return 来源有效的主键交集，非检验入口拒绝
     */
    public List<Long> inspectionIds(SupplyKind kind, List<Long> subset) {
        // 仅能由本类及通用动态字段查询调用。
        require(kind.inspection() && allowed(kind.permission + "query"));
        // 保留上层已判定无结果的筛选语义。
        if (subset != null && subset.isEmpty()) return List.of();
        // DAO 使用空集合表示全部历史检验单，空引用另用于收货候选。
        return inspectionReferences(kind, subset == null ? List.of() : subset);
    }

    /**
     * 筛掉无权来源 -> 按可操作仓与收货范围搜索 -> 批量组装可见物料和批次。
     * @param kind 当前检验单类型
     * @param search 收货单号关键字
     * @return 仍有可检数量的收货批次
     */
    private List<Option> receiptOptions(SupplyKind kind, String search) {
        // 只允许选择已审、未检完的收货行。
        var ids = inspectionReferences(kind, null);
        // 与保存一致，仓库须可查看且可操作。
        if (ids.isEmpty() || !canReadWarehouse()) return List.of();
        // 先在数据库收敛类别和批次，再限制下拉条数。
        var q = Wrappers.lambdaQuery(SupplyRecord.class)
                .select(SupplyRecord::getId, SupplyRecord::getNumber, SupplyRecord::getBatch,
                        SupplyRecord::getMaterialId, SupplyRecord::getQuantity)
                .eq(SupplyRecord::getKind, Receipt.name()).eq(SupplyRecord::getStatus, APPROVED)
                .in(SupplyRecord::getId, ids).like(!blank(search), SupplyRecord::getNumber, search);
        // 分别取交集，查询授权不能代替该仓库的操作授权。
        for (var type : List.of(DataScopeTypeEnum.WAREHOUSE_QUERY, DataScopeTypeEnum.WAREHOUSE_OPERATE)) {
            // 服务端仓库集合来自登录态，空范围不能省略过滤。
            var scope = resolver.resolve(type);
            if (scope.kind() != ResolvedDataScope.Kind.ALL) {
                // 未获得任何仓库时不提供候选。
                if (scope.warehouseIds().isEmpty()) return List.of();
                // 限制当前批次的实际业务仓。
                q.in(SupplyRecord::getWarehouseId, scope.warehouseIds());
            }
        }
        // 默认先展示最新收货批次。
        q.orderByDesc(SupplyRecord::getCreateTime, SupplyRecord::getId);
        // 收货自身范围也在最终取数时复核。
        var rows = dao.selectPage(new Page<>(1, 100, false),
                scopes.query(q, Receipt.scope, SupplyRecord::getDepartmentId)).getRecords();
        // 只加载当前页同一类别且有权的物料。
        var labels = inspectionLabels(kind, rows);
        // 批次和收货量各自受来源和目标字段控制。
        boolean batch = view(kind, "batch");
        // 选单显示的是收货总量，最终限额在写事务内按其他单据重新计算。
        boolean quantity = view(kind, "quantity");
        // 禁止把物料主键作为名称回退显示。
        return rows.stream().map(row -> new Option(txt(row.id), row.number
                + (labels.containsKey(row.materialId) ? " · " + labels.get(row.materialId) : "")
                + (batch && !blank(row.batch) ? " · " + row.batch : "")
                + (quantity ? " · 收货 " + row.quantity.stripTrailingZeros().toPlainString() : ""))).toList();
    }

    /**
     * 校验员工来源 -> 仅选择启用且有姓名的员工，历史回显保留已停用员工 -> 按本人或部门范围限制。
     * @param ids 精确匹配员工，空引用时为候选搜索
     * @param search 姓名关键字
     * @param active 新增与审批须为启用人员
     * @return 可见员工，缺少员工权限时返回空
     */
    private List<UserEntity> inspectors(List<Long> ids, String search, boolean active) {
        // 不能仅凭原单的检验员字段权获取人员姓名。
        if (!allowed("system:user:query") || !see("systemUser", "realName") || ids != null && ids.isEmpty()) return List.of();
        // 系统接口账号不属于业务人员。
        var q = Wrappers.lambdaQuery(UserEntity.class).select(UserEntity::getId, UserEntity::getRealName)
                .eq(UserEntity::getDeleted, 0).eq(active, UserEntity::getDisabledFlag, false)
                .isNotNull(UserEntity::getRealName).ne(UserEntity::getRealName, "")
                .notLikeRight(UserEntity::getUserUid, "open:")
                .like(!blank(search), UserEntity::getRealName, search).in(ids != null, UserEntity::getId, ids)
                .orderByDesc(UserEntity::getCreateTime, UserEntity::getId);
        // 本人定义为账号本身，不能回退为创建账号的人。
        return users.selectPage(new Page<>(1, ids == null ? 100 : ids.size(), false),
                scopes.query(q, DataScopeTypeEnum.USER, UserEntity::getDepartmentId, UserEntity::getId)).getRecords();
    }

    /** 读取本页检验员 -> 排除无权员工 -> 将关联键和姓名同步回填到同序输出。 */
    private void bindInspectors(SupplyKind kind, List<SupplyRecord> rows, List<Map<String, Object>> output) {
        // 其他类型不查人员，检验员隐藏时也不输出其主键。
        if (!kind.inspection() || !view(kind, "inspectorId")) return;
        // 仅按已通过主表授权的记录收集人员主键。
        var ids = rows.stream().map(SupplyRecord::getInspectorId).filter(Objects::nonNull).distinct().toList();
        // 当前员工记录及姓名都在可见范围内才输出关联。
        var names = new HashMap<Long, String>();
        // 员工停用不抹去已保存的业务姓名。
        inspectors(ids, null, false).forEach(user -> names.put(user.getId(), user.getRealName()));
        // 与投影后的行保持一一对应，不依赖查询员工的顺序。
        for (int index = 0; index < rows.size(); index++) {
            // 用同一键回填有权姓名，不向无权人员暴露裸主键。
            var id = rows.get(index).inspectorId;
            // 关联字段未获授权时 link 不写入键和标签。
            link(output.get(index), kind, "inspectorId", id, names.get(id));
        }
    }

    /** 单据记录范围、仓库可见范围和版本的共同判定。 */
    private Page<SupplyRecord> find(SupplyKind k,Long id,String search,String status,long page,long size) {
        return find(k,id,search,status,page,size,null,false);
    }
    private Page<SupplyRecord> find(SupplyKind k,Long id,String search,String status,long page,long size,String extensionFilter,boolean display) {
        require(allowed(k.permission+"query"));
        var query=Wrappers.lambdaQuery(SupplyRecord.class).eq(SupplyRecord::getKind,k.name())
            .eq(id!=null,SupplyRecord::getId,id)
            .eq(!blank(status),SupplyRecord::getStatus,status);
        if (!blank(status)) require(view(k,"status"));
        if (k.inspection()) {
            // 先复核上游范围再统计，避免撤销采购或物料权限后仍能通过总数推测检验记录。
            var ids = inspectionIds(k, id == null ? null : List.of(id));
            // 空范围不能交给可省略条件的 IN 构造器。
            if (ids.isEmpty()) return new Page<>(page, size);
            // 目标单据的部门、创建人和仓库范围继续由下方公共查询处理。
            query.in(SupplyRecord::getId, ids);
        }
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
                display ? scopes.read(query,k.scope,SupplyRecord::getDepartmentId,SupplyRecord::getCreateBy) :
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

    /** 默认仓推荐只允许引用经采购行、来源档案及字段范围核验的物料。 */
    public Long purchaseMaterial(Long purchaseId) {
        if (purchaseId == null) return null;
        return orderLines(false, purchaseId, null, false).stream()
                .map(OrderLineEntity::getItemId).findFirst().orElse(null);
    }

    /** 从可信物料档案确定面辅料属性，不能使用请求中自报的货品种类。 */
    private String warehouseGoods(Long materialId) {
        require(materialId != null);
        var materials = items(materialId, null);
        require(!materials.isEmpty());
        return Boolean.TRUE.equals(materials.getFirst().getAccessoryFlag()) ? "accessory" : "fabric";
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

    /** 校验台账入口 -> 确认批次、仓库、物料可见；缺少任一条件时不提供库存候选。 */
    public boolean canReadLots() {
        // 只提供库存维度，不借用采购单或内部来源单的操作权限。
        return allowed(Inbound.permission+"inventory") && canReadWarehouse()
                && see(Inbound.resource,"warehouseId","materialId","batch");
    }

    /** 检查授权仓库 -> 校验物料档案范围 -> 仅读取已过账的本仓本料批次。 */
    public List<SupplyRecord> cooperationLots(MaterialArchive archive, Long warehouse, Long material, String keyword) {
        // 选项不能跨仓或用另一个档案的主键探测可选库存。
        if (warehouse == null || material == null || !canReadLots()
                || !includes(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY),warehouse)
                || !includes(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE),warehouse)
                || items(material,null).stream().noneMatch(r -> MaterialArchive.of(r.getAccessoryFlag()) == archive)) {
            return List.of();
        }
        // 只读取授权批次选项和服务内重算可用数所需的关联键，不读取采购价格等单据字段。
        var query = Wrappers.lambdaQuery(SupplyRecord.class)
                .select(SupplyRecord::getId, SupplyRecord::getKind, SupplyRecord::getPurchaseId,
                        SupplyRecord::getBatch, SupplyRecord::getSpec, SupplyRecord::getColor, SupplyRecord::getUnit)
                .in(SupplyRecord::getKind, Inbound.name(), SupplyRecord.PROCESSED_LOT, SupplyRecord.STOCK_LOT)
                .eq(SupplyRecord::getStatus, POSTED).eq(SupplyRecord::getWarehouseId, warehouse)
                .eq(SupplyRecord::getMaterialId, material).like(!blank(keyword), SupplyRecord::getBatch, keyword)
                .orderByDesc(SupplyRecord::getCreateTime, SupplyRecord::getId);
        // 与供货来源选项保持相同的数量上限。
        return dao.selectPage(new Page<>(1,100,false),query).getRecords();
    }

    /** 按授权检查批次 -> 验证仓库与物料 -> 写入时还需操作仓库，类别为空时接受面辅料两类。 */
    public boolean canUseLot(SupplyRecord lot, MaterialArchive archive, boolean writing) {
        // 仅允许真实的入库批次，拒绝从其他过账业务记录冒用 lotId。
        return lot != null && canReadLots() && POSTED.equals(lot.status)
                && (Inbound.name().equals(lot.kind) || SupplyRecord.internalLot(lot.kind))
                && lot.id.equals(lot.lotId) && lot.materialId != null && !blank(lot.batch)
                && includes(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY),lot.warehouseId)
                && (!writing || includes(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE),lot.warehouseId))
                && items(lot.materialId,null).stream().anyMatch(i -> archive == null
                    || MaterialArchive.of(i.getAccessoryFlag()) == archive);
    }

    /** 按批次检索内部批次来源 -> 限定可操作仓 -> 查验物料授权后再拼接标签。 */
    private void addInternalLots(List<Option> options, String search) {
        // 采购来源的权限不隐式授予内部批次。
        if (!canReadLots()) return;
        // 仓库范围先参与 SQL 过滤，再决定候选上限。
        var query = Wrappers.lambdaQuery(SupplyRecord.class).in(SupplyRecord::getKind,
                        SupplyRecord.PROCESSED_LOT,SupplyRecord.STOCK_LOT)
                .eq(SupplyRecord::getStatus,POSTED).like(!blank(search),SupplyRecord::getBatch,search)
                .orderByDesc(SupplyRecord::getCreateTime, SupplyRecord::getId);
        for (var type : List.of(DataScopeTypeEnum.WAREHOUSE_QUERY,DataScopeTypeEnum.WAREHOUSE_OPERATE)) {
            // 两种授权须同时满足，缺少任一授权时不补充候选。
            var scope = resolver.resolve(type);
            if (scope.kind() == ResolvedDataScope.Kind.ALL) continue;
            if (scope.warehouseIds().isEmpty()) return;
            // 查询和操作的范围取交集。
            query.in(SupplyRecord::getWarehouseId,scope.warehouseIds());
        }
        // 按物料档案范围复核名称，不显示不可见档案。
        for (var lot : dao.selectPage(new Page<>(1,100,false),query).getRecords()) {
            // 材料编码、名称和档案范围由原选料流程校验。
            var visible = items(lot.materialId,null);
            if (visible.isEmpty()) continue;
            // 仅在有单独可用量查看权时展示已扣预留的数字。
            String title = (SupplyRecord.STOCK_LOT.equals(lot.kind) ? "库存 · " : "加工 · ") + lot.batch + " · " + visible.getFirst().getName();
            if (view(Inbound,"available")) title += " · 可用 " + available(lot).stripTrailingZeros().toPlainString();
            // 选项仅返回批次主键和授权后的标签。
            options.add(new Option(txt(lot.id),title));
        }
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
            if (parent != null) require(view(kind, "purchaseId"));
            var types = WarehouseUsage.types("receipt", parent == null ? null : warehouseGoods(purchaseMaterial(parent)));
            // 候选先按物料用途收敛，避免无效仓库挤占结果。
            return warehouses.selectTree(scope,search,null).stream()
                    .filter(w->w.getParentId()!=null && Boolean.TRUE.equals(w.getEnabled()))
                    .filter(w -> w.getType() != null && types.contains(w.getType())).limit(100)
                    .map(w->new Option(txt(w.getId()),w.getCode()+" · "+w.getName())).toList();
        }
        // 未选来源时不返回跨仓候选；不得把前端传入的单号直接当作仓库编号。
        if (parent==null) return List.of();
        // 复核来源单与库位查询权限，再从已生效的质检记录取仓库。
        require(canReadLocation() && view(kind,"sourceId"));
        // 按实际质检类型检查仓库权限，不能由旧来料质检权限替代。
        var inspection = origin(parent, kind.sources, false);
        // 未授权看该类质检仓库时不返回库位。
        require(view(valueOf(inspection.kind), "warehouseId"));
        // 仓库只能取自已生效的质检记录。
        var warehouseId = inspection.warehouseId;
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
    private void validateStorage(SupplyRecord row, SupplyKind kind) {
        // 来源继承的仓库也必须可操作，不能借来源单扩大权限。
        require(canReadWarehouse() && includes(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE),row.warehouseId));
        // 当前读保证档案删除、停用与新建引用不会交错通过。
        var owners=warehouses.shareByIds(List.of(row.warehouseId));
        check(!owners.isEmpty() && owners.getFirst().getParentId()!=null && Boolean.TRUE.equals(owners.getFirst().getEnabled()),
                "请重新选择启用的业务仓库");
        // 退回原仓不经推荐重新选仓。收货和入库则在仓库锁内复核真实物料和用途。
        if (kind == Receipt || kind == Inbound) {
            WarehouseUsage.check(owners.getFirst().getType(), "receipt", warehouseGoods(row.materialId));
        }
        if (kind == Inbound) {
            // 只有入库单能自行选库位，其他单据继承已核验的入库批次。
            // 来源仓库字段在继承实际质检单时已按对应入口校验。
            require(canReadLocation());
            // 拦截绕过前端联动直接提交的异仓、停用库位。
            var bins=locations.shareByIds(List.of(row.binId));
            check(!bins.isEmpty() && row.warehouseId.equals(bins.getFirst().getWarehouseId())
                    && Boolean.TRUE.equals(bins.getFirst().getEnabled()),"请选择收货仓库的启用库位");
        }
    }

    /**
     * 收紧查询与操作仓库 -> 核验各质检入口和间接来源 -> 在数据库扣除占用后再取候选。
     * @param target 入库按合格数，退货按不良数
     * @param search 来源检验单号关键字
     * @return 尚有额度的检验单，旧单回显另走详情关联查询
     */
    private List<Option> qualityOptions(SupplyKind target, String search) {
        // 仓库档案不可见时，不借用单据向外展示其来源批次。
        if (!canReadWarehouse()) return List.of();
        // 两种仓库范围都必须在查询中生效。
        var warehouseScopes = List.of(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY),
                resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE));
        // 无可操作仓库时，不必额外查询质检与上游来源。
        if (warehouseScopes.stream().anyMatch(scope -> scope.kind() != ResolvedDataScope.Kind.ALL
                && scope.warehouseIds().isEmpty())) return List.of();
        // 各个质检入口独立核验操作、字段和记录权限。
        var sources = new HashMap<String, ResolvedDataScope>();
        // 仅新面辅料检验单另有收货、采购、物料三重来源范围。
        var documents = new ArrayList<Long>();
        for (var name : target.sources) {
            // 目标单据的允许来源由白名单确定。
            var source = valueOf(name);
            // 与保存时的 inherit 和 origin 使用相同的质检字段授权。
            if (!allowed(source.permission + "query") || !see(source.resource, "number", "status", "quantity", "rejected")
                    || target == Inbound && (!view(source, "warehouseId") || source.inspection() && !view(source, "accepted"))) {
                continue;
            }
            // 分档检验单附加来源范围，旧质检仍沿用原记录范围。
            if (source.inspection()) documents.addAll(inspectionIds(source, null));
            // 不得将仅本人关联可见的单据用作转单来源。
            sources.put(name, resolver.resolve(source.scope));
        }
        // 无权的类别不进入 SQL，避免从数量和搜索反查记录。
        if (sources.isEmpty()) return List.of();
        // 只查询核心候选列，返回的数量是扣除所有部门有效占用后的实余量。
        var rows = dao.qualityOptions(target.name(), search, sources, warehouseScopes, documents);
        // 取本页涉及的有权物料，分别批量查询两类档案，不允许跨档案借权。
        var labels = inspectionLabels(target, rows);
        // 已在 SQL 中按新旧质检统一排序和截断，保持原顺序组装标签。
        var result = new ArrayList<Option>();
        for (var row : rows) {
            // 同一物料可能由不同授权入口引用，按实际记录逐一裁剪标签。
            var source = valueOf(row.kind);
            // 检验单编号是最小可识别标签。
            String title = row.number;
            // 附加物料、批次和余额都须复核来源与目标字段授权。
            if (row.materialId != null && seeMaterial(source)) {
                // 保持原有物料范围过滤，隐藏目标字段时也不能放行无权档案。
                if (!labels.containsKey(row.materialId)) continue;
                // 目标和来源均可见时才向前端提供名称。
                if (seeMaterial(target)) title += " · " + labels.get(row.materialId);
            }
            if (row.batch != null && viewBatch(source) && viewBatch(target)) title += " · " + row.batch;
            // 不再把原合格数或不良数误标为可用量。
            if (view(target, "quantity")) title += (target == Inbound ? " · 可入库 " : " · 可退货 ")
                    + row.quantity.stripTrailingZeros().toPlainString();
            // 使用字符串主键保留精度。
            result.add(new Option(txt(row.id), title));
        }
        return result;
    }

    /** 按本页主键取交集 -> 仅查询有权档案类别 -> 生成收货或检验来源的物料标签。 */
    private Map<Long, String> inspectionLabels(SupplyKind target, List<SupplyRecord> rows) {
        // 收货转检验只涉及一种档案，检验转入退库允许两类供货批次。
        var ids = rows.stream().filter(row -> target.inspection() ? seeMaterial(target) : seeMaterial(valueOf(row.kind)))
                .map(SupplyRecord::getMaterialId).filter(Objects::nonNull).distinct().toList();
        // 空页不得触发无主键限制的查询。
        if (ids.isEmpty()) return Map.of();
        // 单个档案只可能归属一种类别。
        var labels = new HashMap<Long, String>();
        // 按面辅料两种档案的操作权和记录范围分别批量查询。
        for (var archive : MaterialArchive.values()) {
            // 新检验单仅选取同类已审收货批次。
            if (target.inspection() && archive.accessory() != (target == AccessoryQuality)) continue;
            // 档案授权不足时不显示该类别物料名称。
            if (!allowed(archive.permission + "query") || !see(archive.resource, "code", "name")) continue;
            // 限定本页有权物料集合。
            var query = Wrappers.lambdaQuery(MaterialItemEntity.class)
                    .select(MaterialItemEntity::getId, MaterialItemEntity::getCode, MaterialItemEntity::getName)
                    .in(MaterialItemEntity::getId, ids).eq(MaterialItemEntity::getAccessoryFlag, archive.accessory())
                    .eq(MaterialItemEntity::getDisabledFlag, false);
            // 保留现有候选名称展示方式，收货转检验时附带物料编码。
            items.selectList(scopes.query(query, archive.scope, MaterialItemEntity::getDepartmentId))
                    .forEach(item -> labels.put(item.getId(), target.inspection()
                            ? item.getCode() + " · " + item.getName() : item.getName()));
        }
        return labels;
    }

    /** 依单据可写关联类型取得本人可选项，仓库、库位与来源单据分别检查权限。 */
    public List<Option> options(SupplyKind k,String field,Long parent,String search) {
        require(allowed(k.permission+"query") && k.inputs.contains(field) && view(k,field));
        if (k == Inbound || k == Reject) {
            // 来源质检及依赖来源的库位都要求当前目标单据的转单授权。
            require(allowed(k.permission + "transfer"));
            // 仅可选来源使用余额限制，已保存单据关联继续由 bind 按历史主键读取。
            if ("sourceId".equals(field)) return qualityOptions(k, search);
        }
        if (k.inspection()) {
            // 新检验单只有员工和收货两种可选关联，均走独立来源范围。
            require(allowed(k.permission + "transfer"));
            if ("inspectorId".equals(field)) {
                // 员工候选不含专用接口账户和停用人员。
                return inspectors(null, search, true).stream()
                        .map(user -> new Option(txt(user.getId()), user.getRealName())).toList();
            }
            // 只允许从实际匹配类别的已审收货转入。
            check("sourceId".equals(field), "该字段不支持查询关联选项");
            // 搜索在范围收敛后执行，避免另一类物料占满候选页。
            return receiptOptions(k, search);
        }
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
        // 内部批次走台账来源，不冒充采购单据。
        if ("sourceId".equals(field) && LOT_CONSUMERS.contains(k)) addInternalLots(result,search);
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
                    if (source==Inbound && view(source,"available") && k!=Settlement) {
                        shown=available(r);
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
        var result=find(k,null,search,status,page,size,extensionFilter,true);
        // 先裁剪单据字段，再批量补齐仓库与库位标签。
        var records=result.getRecords().stream().map(r->project(k,r,false)).toList();
        bindStorage(k,result.getRecords(),records);
        // 只查询本页检验员，按姓名权限和员工范围同时裁剪关联键及名称。
        bindInspectors(k, result.getRecords(), records);
        return Map.of("list",records,"total",result.getTotal());
    }
    /** 读取授权记录 -> 沿用列表可见性与历史标签，不因未授权关联影响普通详情。 */
    public Map<String,Object> detail(SupplyKind k,Long id) {
        check(id!=null,"请先选择记录");
        var rows=find(k,id,null,null,1,1,null,true).getRecords();
        check(!rows.isEmpty(),"记录不存在或不可见");
        return detail(k,rows.getFirst());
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
                case "inspectorId" -> row.inspectorId != null;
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
        // 详情和 Webhook 与列表使用相同的人员范围。
        bindInspectors(k, List.of(row), List.of(output));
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

    /** 内部批次的历史单据回显 -> 复核台账来源与物料授权 -> 按字段逐项追加单位、规格和批次。 */
    private void bindInternalLot(Map<String,Object> out, SupplyKind k, SupplyRecord source) {
        // 首次领用和退料都要指向可见批次，原单据范围不替代库存查看权限。
        if (source == null || !SupplyRecord.internalLot(source.kind) || !canUseLot(source,null,false)) return;
        // 生产退料的直接来源是领料单，不能用库存批次替换其来源。
        if (LOT_CONSUMERS.contains(k)) link(out,k,"sourceId",source.id,source.batch);
        // 批次单独授权，单位和规格还需核验物料列授权。
        text(out,k,"batch",source.batch);
        // 使用已复核范围的真实档案类别，不能由供货单据类型猜测面辅料。
        String resource = MaterialArchive.of(items.accessory(source.materialId)).resource;
        if (view(Inbound,"unit") && see(resource,"purchaseUnitId")) text(out,k,"unit",source.unit);
        if (view(Inbound,"spec") && see(resource,"specifications")) text(out,k,"spec",source.spec);
        if (view(Inbound,"color") && see(resource,"colors")) text(out,k,"color",source.color);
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
                case "warehouseId","binId","sourceId","reservationId","subjectId","styleId","purchaseId","originalId","materialId","inspectorId" -> {}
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
        if (r.sourceId!=null) {
            // 内部批次仅是内部库存标识，不作为可直接路由的供货单据类型。
            var source = dao.selectById(r.sourceId);
            if (source != null && SupplyRecord.internalLot(source.kind)) {
                // 历史引用在仓库或物料撤权后不再显示批次信息。
                if (LOT_CONSUMERS.contains(k)) bindInternalLot(out,k,source);
            } else if (source != null) {
                // 保留原业务来源的单据和字段授权。
                bind(out,k,"sourceId",source.id,valueOf(source.kind));
                // 退料沿原领料批次反查，原领料不可见时不显示来源库存维度。
                if (k == Refund && r.purchaseId == null && r.lotId != null && out.containsKey("sourceId")) {
                    bindInternalLot(out,k,dao.selectById(r.lotId));
                }
            }
        }
        if (r.reservationId!=null) bind(out,k,"reservationId",r.reservationId,valueOf(dao.selectById(r.reservationId).kind));
        bind(out,k,"subjectId",r.subjectId,Subject);
        if (k==Bom) {
            styles(r.styleId,null).stream().findFirst().ifPresent(s->link(out,k,"styleId",r.styleId,s.getName()));
            if (detail && view(k,"revision") && see("productItem","materials")) out.put("revision",revisionFields(r,null,false));
        }
        if (k==Substitute) items(r.originalId,null).stream().findFirst().ifPresent(i->link(out,k,"originalId",r.originalId,i.getName()));
        if (r.materialId!=null && seeMaterial(k)) items(r.materialId,null).stream().findFirst()
                .ifPresent(i->link(out,k,"materialId",r.materialId,i.getCode()+" · "+i.getName()));
        if (k.inspection()) {
            // 结果与合格数各自受只读字段权限约束；不向调用方暴露计算所需的隐藏原值。
            text(out, k, "accepted", good(r));
            // 只要本批存在不合格量就标记为不合格，仍允许合格部分办理入库。
            text(out, k, "result", r.rejected.signum() == 0 ? "合格" : "不合格");
        }
        if (r.purchaseId!=null && (k.quality() || List.of(Receipt,Inbound,Return,Reject,Hold,Transit,Issue,Extra,Refund).contains(k))) {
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
            text(out,k,"available",available(r));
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
                    // 检验项目可逐行记录实测情况，缺陷说明长度与原数据库列一致。
                    int maximum = switch (key) {
                        case "remark" -> 1000;
                        case "inspectionItems" -> 2000;
                        case "defect" -> 500;
                        default -> 200;
                    };
                    // 在写入前拒绝超长文本，防止数据库截断。
                    check(s.length() <= maximum, "填写内容过长");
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

    /**
     * 转换来源时校验数量编辑权 -> 切换全检时仅允许有权清除旧抽检数 -> 校验检验方式和数量。
     * @param kind 新检验入口
     * @param row 合并后的记录
     * @param previous 编辑前的记录，新增时为空
     * @param values 客户端提交的授权字段
     */
    private void validateInspectionPatch(SupplyKind kind, SupplyRecord row, SupplyRecord previous, Map<String, String> values) {
        if (previous != null && !Objects.equals(previous.sourceId, row.sourceId)) {
            // 变更收货批次同时重分配合格和不良额度，不能间接改写无权数量。
            fields.requireEdit(kind.resource, "quantity");
            // 不合格数会直接改变下游退货余额。
            fields.requireEdit(kind.resource, "rejected");
        }
        if (InspectionType.FULL.equalsValue(row.inspectionType) && row.sampleQuantity != null) {
            // 全检时不能提交另一份实抽量。
            check(previous != null && !values.containsKey("sampleQuantity")
                    && InspectionType.SAMPLE.equalsValue(previous.inspectionType), "全检无需填写抽检数");
            // 切换检验方式引起实际数据变更，仍须核验原抽检字段权限。
            fields.requireEdit(kind.resource, "sampleQuantity");
            // 不保留失效的抽检数量。
            row.sampleQuantity = null;
        }
        // 数量和不良原因在来源加锁前先快速失败。
        checkInspection(row);
    }

    /** 核对全检或抽检 -> 约束实抽量、可退数量和缺陷说明，任一不符拒绝整单。 */
    static void checkInspection(SupplyRecord row) {
        // 全检和抽检的批次覆盖量均须为正。
        check(row.quantity != null && row.quantity.signum() > 0, "检验数量必须大于零");
        // 实检量决定本单可登记的最大不合格量。
        BigDecimal inspected = row.quantity;
        if (InspectionType.SAMPLE.equalsValue(row.inspectionType)) {
            // 实抽量独立授权，不允许为零或超过批次量。
            check(row.sampleQuantity != null && row.sampleQuantity.signum() > 0
                    && row.sampleQuantity.compareTo(row.quantity) <= 0, "抽检数必须大于零且不能超过检验数量");
            // 抽检按实抽数量限制不良数。
            inspected = row.sampleQuantity;
        } else {
            // 不允许未知方式或全检附带抽检数。
            check(InspectionType.FULL.equalsValue(row.inspectionType) && row.sampleQuantity == null, "检验方式或抽检数无效");
        }
        // 收货占用按批次计算，不良品必须来自实际检验量。
        check(row.rejected != null && row.rejected.signum() >= 0 && row.rejected.compareTo(inspected) <= 0,
                "不合格数不能为负数或超过实检数");
        // 允许零不良，非零时需能追溯原因。
        check(row.rejected.signum() == 0 || !blank(row.defect), "请说明不合格原因");
    }

    /** 校验来源权限 -> 核对采购和档案实际类别 -> 复核检验员及检验量。 */
    private void verifyInspection(SupplyKind kind, SupplyRecord row) {
        // 继承记录时已锁住收货与采购，并由 orderLines 校验采购、物料权限和有效状态。
        require(see(Receipt.resource, "number", "status", "quantity", "materialId"));
        // 采购头和实际档案类别必须同时匹配；不能从另一入口提交相同收货主键。
        var purchase = orders.selectById(row.purchaseOrderId);
        // 按路径决定对应的采购类型。
        var expected = kind == AccessoryQuality ? OrderKind.ACCESSORY_PURCHASE : OrderKind.FABRIC_PURCHASE;
        // 同时比较物料表实际分类，避免采购历史异常造成混用。
        check(purchase != null && expected.name().equals(purchase.getKind())
                && Boolean.valueOf(expected.accessory()).equals(items.accessory(row.materialId)), "请选择对应类别的收货单");
        // 先核实员工字段权限，不能仅凭检验单授权写入其他人员。
        require(row.inspectorId != null && view(kind, "inspectorId")
                && allowed("system:user:query") && see("systemUser", "realName"));
        // 与员工删除共用同一目标锁，锁定后重新校验真实员工状态及范围。
        var inspector = users.lockTarget(row.inspectorId, resolver.resolve(DataScopeTypeEnum.USER));
        // 开放平台专用账号、停用、删除、缺少姓名和越界的用户都不能作为检验员。
        require(inspector != null && Boolean.FALSE.equals(inspector.getDisabledFlag()) && !blank(inspector.getRealName())
                && inspector.getUserUid() != null && !StringUtils.startsWithIgnoreCase(inspector.getUserUid(), "open:"));
        // 即使没有表单补丁，审核和工作簿也要复核实际保存的数值。
        checkInspection(row);
    }

    /**
     * 工作簿更新前复核操作 -> 锁定本人可写的草稿 -> 按原单校验来源、仓库和人员。
     * @param kind 独立检验单类型
     * @param id 工作簿目标主键
     * @throws BusinessException 来源失效、状态不允许或超出范围时拒绝整批
     */
    public void verifyExtensionUpdate(SupplyKind kind, Long id) {
        // 动态字段不能绕过原单的修改及转单授权。
        require(kind.inspection() && allowed(kind.permission + "update") && allowed(kind.permission + "transfer")
                && view(kind, "status"));
        // 原主单和来源必须按写范围复查，禁止使用本人关联只读范围。
        var row = read(kind, id, true);
        // 仅允许草稿写入。
        check(DRAFT.equals(row.status), "只有草稿可以编辑");
        // 与普通编辑共用来源和占用校验，但不直接更新主单。
        validate(kind, row, false, true);
    }

    /** 按有效下游列表排除本单 -> 汇总所有新旧检验单，避免同批跨入口超检。 */
    static BigDecimal inspected(List<SupplyRecord> children, Long current) {
        // 子记录也可能是内部批次，按明确允许的三种类型计入。
        return sum(children.stream().filter(row -> !Objects.equals(row.id, current)
                && Inbound.sources.contains(row.kind) && ACTIVE.contains(row.status)));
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
            // 旧值参与必填和规则差异校验，不能直接引用即将被补丁修改的实体。
            SupplyRecord previous = null;
            if (k.inspection() && update) {
                // 仅保留本次修改前的受控字段用于规则校验。
                previous = new SupplyRecord();
                // 实体只有不可变的标量值，无额外深拷贝需求。
                BeanUtils.copyProperties(r, previous);
            }
            // 只合并当前操作获授权的字段。
            patch(k,r,values,add);
            if (k.inspection()) {
                // 切换收货批次或检验方式时，禁止把原物料的无权数值挪给其他批次。
                validateInspectionPatch(k, r, previous, values);
                // 公司设计的附加约束与主单保存共享事务。
                pageFields.validateRequired(k.resource, r, previous);
            }
        } else {
            check(command.extensions()==null && (command.values()==null || command.values().isEmpty()),"流程操作不能修改表单");
            r.status=next(k,old,action);
        }
        boolean release="void".equals(action)||"reverse".equals(action);
        if (release) {
            check(!dao.usedRecord(r.id),"存在有效下游，请先撤销下游单据");
            if (k==Inbound) {
                // 未过账外协领料没有实存流水，但已经占用此批次。
                check(!dao.cooperationUsed(r.id),"存在有效外协领料，请先撤销领料单");
                // 零差盘点和调增也依赖该批次，不能只用余额判断是否有下游。
                check(!dao.stockUsed(r.id),"入库批次已有库存单据引用，请先撤销下游");
                check(dao.balance(r.id).compareTo(POSTED.equals(old)?r.quantity:ZERO)==0,"入库批次已发生出库");
            }
            if (r.lotId!=null) dao.lock(r.lotId);
            if (k==Refund && POSTED.equals(old)) check(available(dao.selectById(r.lotId)).compareTo(r.quantity)>=0,"冲销退料将导致库存不足");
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
        // 内部批次和采购批次使用相同库存字段，只有实际采购单据才受采购数量字段约束。
        boolean internal = SupplyRecord.internalLot(from.kind);
        // 内部库存类型不能传给路由枚举。
        var source=internal ? Inbound : valueOf(from.kind);
        if (k == Inbound) {
            // 按服务端锁定的实际来源决定质检仓库权限，禁止跨入口借用。
            require(view(source, "warehouseId"));
            // 入库量上限直接使用合格数，不能只检查输入的两项数量。
            if (source.inspection()) require(view(source, "accepted"));
        }
        require(view(k,"sourceId"));
        if (!internal && source.inputs.contains("quantity")) require(view(source,"quantity"));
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
        // 使用内部批次来源的退料仍需操作原仓和原批次，不能仅凭领料单可见就回补。
        if (k == Refund && r.purchaseId == null) {
            require(r.lotId != null && canUseLot(dao.selectById(r.lotId),null,true));
        }
    }
    private void validate(SupplyKind k,SupplyRecord r,boolean add,boolean update) {
        if (r.quantity!=null) check(r.quantity.signum()>0,"数量或替代系数必须大于零");
        if (r.rejected!=null) check(good(r).signum()>=0,"不合格数不能超过总数");
        // 各类质检均要求不合格时填写原因。
        if (k.quality() && num(r.rejected).signum()>0) check(!blank(r.defect),"请说明不合格原因");
        if (r.dueDate!=null) check(!r.dueDate.isBefore(r.bizDate),"交期不能早于业务日期");
        for (String key:List.of("factoryId","lineId","processId","accountId")) {
            if (k.inputs.contains(key) && property(r,key)!=null) {
                require(view(k,key));
                check(!references(key,r.factoryId,(Long)property(r,key),null).isEmpty(),"关联资料不可用");
            }
        }
        SupplyRecord parent=null;
        if (!k.sources.isEmpty()) {
            // 在同一批次锁内复核内部批次授权，其他来源仍走原单据范围。
            if (LOT_CONSUMERS.contains(k) && r.sourceId != null && dao.lock(r.sourceId) != null) {
                // 锁后重读，不接受尚未过账或已经冲销的内部批次。
                var candidate = dao.selectById(r.sourceId);
                if (candidate != null && SupplyRecord.internalLot(candidate.kind)) {
                    // 该来源仅接受生产领用、补料和库存抵扣。
                    require(canUseLot(candidate,null,true));
                    parent = candidate;
                }
            }
            // 普通来源仍要求原单查询、字段权限和部门范围。
            if (parent == null) parent=origin(r.sourceId,k.sources,true);
            inherit(k,r,parent);
            if (k.inspection()) {
                // 加锁继承实际批次后复核来源类型、检验员和抽样关系，审核也执行相同校验。
                verifyInspection(k, r);
            }
        }
        // 来源单据可能已换仓，按本次实际继承的归属再校验操作范围。
        if (r.warehouseId!=null && k!=Receipt) validateStorage(r, k);
        if (k.archive()) {
            check(matching(r).isEmpty(),"已存在同名科目");
            return;
        }
        switch(k) {
            case Receipt,Transit -> {
                var l=order(r,false);
                var claims=dao.reservations(r.purchaseId).stream().filter(x->!r.id.equals(x.id)).toList();
                if (k==Receipt) {
                    validateStorage(r, k);
                    var received=sum(claims.stream().filter(x->"Receipt".equals(x.kind)));
                    check(received.add(r.quantity).compareTo(l.getQuantity())<=0,"收货超过采购剩余量");
                } else {
                    check(l.getDemandShares()==null || l.getDemandShares().portions().isEmpty(),"该采购已分摊订单需求，不能重复抵扣");
                    var used=sum(claims.stream().filter(x->"Transit".equals(x.kind) || "Receipt".equals(x.kind)));
                    check(used.add(r.quantity).compareTo(l.getQuantity())<=0,"在途可用量不足，请改用实存批次");
                    plan(k,r,add);
                }
            }
            case Quality,FabricQuality,AccessoryQuality,Inbound,Reject,Accept,Progress -> {
                var limit=k==Inbound ? good(parent) : k==Reject ? parent.rejected : parent.quantity;
                // 同一收货行由三种质检共用，草稿也占量，编辑时只排除当前记录。
                var used = k.quality() ? inspected(dao.children(r.sourceId), r.id) : sum(others(r,k));
                // 采购入库、不良退货仍分别按该张质检的合格、不合格量核算。
                check(used.add(r.quantity).compareTo(num(limit))<=0,"超过来源剩余数量");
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
                // 若其他单已占量，在途预留再转实存可能超配。先按实数扣减，再返还本次领料使用的预留。
                var free=k==Issue && r.reservationId!=null ? reservation(r,parent) : reserved(parent,r.id,null,null).available();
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
            if (next==null || SupplyRecord.internalLot(next.kind) || !allowed(valueOf(next.kind).permission+"query")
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
        // 内部批次没有采购行，颜色直接匹配批次自身值。
        var purchase=r.purchaseId == null ? null : lines.selectById(r.purchaseId);
        require(see("materialPlanLine","spec","unitName","colorCode","color","itemId"));
        check(Objects.equals(target.getItemId(),r.materialId) && Objects.equals(txt(target.getUnitName()),txt(r.unit))
            && (blank(target.getSpec())||target.getSpec().equals(r.spec))
            && (blank(target.getColorCode())||target.getColorCode().equals(r.color)
                    || (purchase != null && blank(purchase.getColorCode()) && !blank(target.getColor()) && target.getColor().equals(purchase.getColor()))),"物料、单位、规格或颜色与计划不符");
        if (k==Issue) {
            var issued=sum(matching(r).stream());
            check(issued.add(r.quantity).compareTo(target.getPlannedQty())<=0,"超过订单用量，额外领用请走生产补料");
        } else {
            var old=add?null:dao.selectById(r.id);
            var self=old!=null && Objects.equals(demandKey(old),demandKey(r)) ? old.quantity : ZERO;
            check(target.getRemainingQty().add(self).compareTo(r.quantity)>=0,"超过待覆盖需求");
            if (k==Hold && r.purchaseId != null) check(orders.selectById(r.purchaseOrderId)!=null &&
                (lines.selectById(r.purchaseId).getDemandShares()==null || lines.selectById(r.purchaseId).getDemandShares().portions().isEmpty()),
                "采购已关联用料计划，不可重复抵扣");
        }
    }

    /** 扣完预留后的可用差额和本批已分配的在途预留。 */
    record LotCapacity(BigDecimal available, BigDecimal transit) {}

    /** 同一采购行的所有批次共用在途池。先扣实际占量，再按批次顺序分配剩余在途。 */
    LotCapacity reserved(SupplyRecord lot,Long except,Long cooperationDoc,Long stockDoc) {
        // 内部批次仅有单一批次锁；采购行跨批次分摊，使用同一语句快照，避免读取不同事务版本。
        var docs=lot.purchaseId==null ? dao.children(lot.id) : dao.purchasePool(lot.purchaseId,cooperationDoc,stockDoc);
        // 领料即使还在草稿，也会消耗关联的抵扣额度并预占所在批次。过账后改由余额体现，不重复扣减。
        Map<Long,BigDecimal> used=new HashMap<>(), occupied=new HashMap<>();
        for (var row:docs) {
            if (row.id.equals(except)) continue;
            if (row.reservationId!=null) used.merge(row.reservationId,row.quantity,BigDecimal::add);
            if (!POSTED.equals(row.status) && List.of("Issue","Extra","Return").contains(row.kind)) {
                occupied.merge(row.sourceId,row.quantity,BigDecimal::add);
            }
        }
        // 库存抵扣仅余量继续占本批，已经领用的部分由草稿预占或实存体现。
        BigDecimal transit=ZERO;
        for (var hold:docs) {
            if (hold.id.equals(except) || !List.of("Hold","Transit").contains(hold.kind)) continue;
            var left=hold.quantity.subtract(used.getOrDefault(hold.id,ZERO)).max(ZERO);
            if ("Transit".equals(hold.kind)) transit=transit.add(left);
            else occupied.merge(hold.sourceId,left,BigDecimal::add);
        }
        // 内部批次不关联采购行，无在途预留，写入时本批次已锁定。
        if (lot.purchaseId==null) {
            var free=dao.balance(lot.id).subtract(occupied.getOrDefault(lot.id,ZERO))
                    .subtract(dao.cooperationPending(lot.id,cooperationDoc)).subtract(dao.stockPending(lot.id,stockDoc));
            return new LotCapacity(free,ZERO);
        }
        // 所有前序批次都先扣未过账的领料、退货、外协和库存单，不可把已经占用的空间再次分配给在途。
        BigDecimal free=ZERO;
        for (var batch:docs) {
            if (!"Inbound".equals(batch.kind)||!POSTED.equals(batch.status)||batch.id>lot.id) continue;
            var capacity=batch.beforeSupply.subtract(occupied.getOrDefault(batch.id,ZERO));
            if (batch.id.equals(lot.id)) free=capacity;
            else transit=transit.subtract(capacity.max(ZERO)).max(ZERO);
        }
        var onLot=transit.min(free.max(ZERO));
        return new LotCapacity(free.subtract(onLot),onLot);
    }

    /** 按库存来源选择预留池 -> 内部批次取本批子单 -> 采购批次保留原采购行的在途分配。 */
    private List<SupplyRecord> claims(SupplyRecord lot) {
        // 禁止以空采购主键把不同内部批次合为一个预留池。
        return lot.purchaseId == null ? dao.children(lot.id) : dao.reservations(lot.purchaseId);
    }

    /** 查询时不排除任何草稿或预留，已超配时可用数量显示为零。 */
    private BigDecimal available(SupplyRecord lot) {
        return reserved(lot,null,null,null).available().max(ZERO);
    }

    /** 对外协重算整单可用数 -> 只排除原外协单 -> 其他供货预留仍然有效。 */
    public BigDecimal cooperationAvailable(SupplyRecord lot, Long document) {
        // 仅供已按仓库授权选出的批次使用。
        return reserved(lot,null,document,null).available().max(ZERO);
    }

    /**
     * 用于已核验权限的物料批次，写入前调用方需先锁定该批次。
     * @param lot 已核验的物料批次
     * @param exceptStockDocumentId 整单重算时排除的原库存单主键，其他入口传空
     * @return 全部部门共用的可用数量，最低为零
     */
    public BigDecimal availableForStock(SupplyRecord lot,Long exceptStockDocumentId) {
        // 仅排除本库存单，保留全部供货与外协占用。
        return reserved(lot,null,null,exceptStockDocumentId).available().max(ZERO);
    }

    /** 锁定抵扣单 -> 核验本次可用额度和批次分摊 -> 返还本次领用的预留。 */
    private BigDecimal reservation(SupplyRecord r,SupplyRecord lot) {
        var hold=origin(r.reservationId,List.of("Hold","Transit"),true);
        check(demandKey(hold).equals(demandKey(r)) && Objects.equals(r.purchaseId,hold.purchaseId)
                && ("Transit".equals(hold.kind)||r.sourceId.equals(hold.sourceId)),"抵扣单与订单需求或批次不匹配");
        // 排除当前供货行，避免修改后重复占量。库存抵扣的剩余额度仅归本批。
        var used=sum(claims(lot).stream().filter(x->!r.id.equals(x.id)&&hold.id.equals(x.reservationId)));
        check(used.add(r.quantity).compareTo(hold.quantity)<=0,"抵扣单剩余数量不足");
        var capacity=reserved(lot,r.id,null,null);
        if ("Transit".equals(hold.kind)) {
            check(capacity.transit().compareTo(r.quantity)>=0,"本批次分配到的抵扣数不足");
        }
        return capacity.available().add(r.quantity);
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
        // 内部批次和采购批次按同一仓库授权与分页规则进入库存台账。
        var q=Wrappers.lambdaQuery(SupplyRecord.class).in(SupplyRecord::getKind, Inbound.name(), SupplyRecord.PROCESSED_LOT, SupplyRecord.STOCK_LOT)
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
            if (view(kind,"available")) text(row,kind,"available",available(r));
            records.add(row);
        }
        // 批次展示沿用入库单仓库、库位字段授权。
        bindStorage(kind,result.getRecords(),records);
        return Map.of("total",result.getTotal(),"list",records);
    }
}
