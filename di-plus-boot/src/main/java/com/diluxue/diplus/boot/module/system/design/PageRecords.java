package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.basic.warehouse.service.BasicWarehouseRuleService;
import com.diluxue.diplus.base.module.support.audit.security.*;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationService;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceService;
import com.diluxue.diplus.boot.module.business.task.service.OrderTaskService;
import com.diluxue.diplus.boot.module.business.finished.service.FinishedInspectionService;
import com.diluxue.diplus.boot.module.business.material.pricing.service.MaterialPricingService;
import com.diluxue.diplus.boot.module.business.quality.service.QualityPlanService;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.notice.service.NoticeService;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.workday.service.WorkdayService;
import com.diluxue.diplus.boot.module.business.sales.service.SalesService;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.diluxue.diplus.boot.module.business.supply.service.*;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import static com.diluxue.diplus.boot.module.system.design.PageDesignService.*;
import static com.diluxue.diplus.boot.module.system.design.PageModule.*;
import static com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum.*;

@Service
@RequiredArgsConstructor
public class PageRecords {
    private final PageDesignService design;
    private final PageDesignDao layouts;
    private final PageRecordDao dao;
    private final FieldAccess fields;
    private final DataScopeResolver scopes;
    private final SupplyService supply;
    private final ObjectProvider<StockService> stock;
    private final ObjectProvider<CooperationService> cooperation;
    private final ObjectProvider<BasicWarehouseRuleService> warehouseRules;
    private final ObjectProvider<FinanceService> finance;
    private final ObjectProvider<SalesService> sales;
    private final ObjectProvider<OrderTaskService> tasks;
    private final ObjectProvider<FinishedInspectionService> inspections;
    private final ObjectProvider<MaterialPricingService> pricing;
    private final ObjectProvider<QualityPlanService> plans;
    private final ObjectProvider<MpsService> mps;
    private final ObjectProvider<NoticeService> notices;
    private final ObjectProvider<WorkdayService> workdays;
    private final PlatformTransactionManager transactions;

    /** 仅在专用来源的真实请求中解析领域服务，避免构造设计服务时反向初始化原业务。 */
    @Autowired
    private ObjectProvider<ReferenceSource> referenceSources;

    /**
     * 独立业务的授权查询契约。仅为登记过的真实来源提供主键范围，不由客户端选择实现。
     * @author Codex
     * @since 2026/12/30
     */
    public interface ReferenceSource {
        /**
         * 声明当前业务服务独占负责的来源，不读取当前账号或数据库。
         * @return 固定的独立来源枚举集合，同一来源缺少实现或重复登记将被拒绝
         */
        Set<PageModule> referenceModules();

        /**
         * 按来源自身的查询权、记录范围及真实类别批量复核。缺失、越界、错类别的键不得返回。
         * @param module 当前服务声明的来源
         * @param ids 已去重的正数主键，最多一百个，空集合只检查额外权限且禁止查询全表
         * @return 输入中有权读取的本地主档键子集，不能为空引用；不得返回标题、动态值或其他主键
         * @throws com.diluxue.diplus.base.common.exception.BusinessException 业务入口无权或该来源无法安全授权
         */
        Collection<Long> referenceIds(PageModule module, List<Long> ids);
    }

    @Data
    public static class Entry implements Row {
        /** 旧单号段也使用字符串主键，便于与原单详情及动态字段映射严格匹配。 */
        @JsonSerialize(using = ToStringSerializer.class)
        private Long id;
        /** 仅用于 SKU 读取来源款号动态值，不将内部关联键带到响应或操作日志。 */
        @JsonIgnore
        @AuditField(policy=AuditFieldPolicy.IGNORE)
        private Long itemId;
        private Integer version;
        private String code;
        private String label;
        private boolean editable;
        @AuditField(policy=AuditFieldPolicy.IGNORE)
        private Map<String,List<String>> extensions=Map.of();
    }
    public record Listing(long total,List<Entry> rows) {}

    /** 与 HTTP 参数同名，列表按公司表头设置，卡片按公司详情设置。 */
    public enum ReferenceView { list, detail }

    /** 来源动态列只提供稳定键和可见标题，不提供写权限、选项或绑定规则。 */
    public record ReferenceColumn(String code, String label) {}

    /** 只包含当前来源主键和可显示的文本。避免在审计中记录来源资料。 */
    public record ReferenceRow(String id, @AuditField(policy = AuditFieldPolicy.IGNORE) Map<String, String> values) {}

    /** 引用与原单的 extensions、rowExtensions 分离，不允许回写。 */
    public record References(List<ReferenceColumn> columns, List<ReferenceRow> rows) {}
    public record Patch(Long id,Integer version,Integer revision,
                        @AuditField(policy=AuditFieldPolicy.IGNORE) Map<String,List<String>> values) {}
    public record Query(String module,String source,String table,String kind,boolean route,boolean style,
                        boolean showCode,boolean showName,boolean writable,ResolvedDataScope scope,
                        List<ResolvedDataScope> warehouses,List<Long> ids,String keyword,List<Filter> filters,
                        int offset,int limit,Long id,boolean lock,boolean canTransfer,ResolvedDataScope warehouseEdit) {
        /**
         * 取原档资源 -> 核对实际请求身份 -> 由 SQL 逐行判断可信来源，供列表、导入和直接修改共用。
         * @return 普通开放入口须排除外部档案时为 true
         */
        public boolean restrictExternalWrite() {
            // 加工厂主档及独立的供应商地址沿用自身业务权限，不继承供应商主档的同步限制。
            return (partnerSupplier.name().equals(source) || customer.name().equals(source)
                    || partnerSupplierCategory.name().equals(source) || partnerFactoryCategory.name().equals(source))
                    && PartnerArchiveService.isOpenRequest();
        }

        /** 只由当前生效权限确定。设计款保留原普通编辑权限，正式款另验专权。 */
        public boolean canEditFormal() {
            return granted("product:item:editFormalItem");
        }

        /** 调拨与盘点共用库存明细，但使用各自的分类权限。 */
        public boolean transferFabric() {
            // 不信任外部传入的类别或筛选值。
            return granted((stockCount.name().equals(module) ? stockCount : stockTransfer).prefix + "fabric");
        }

        /** 与库存调拨原单一致，按当前请求读取辅料授权 -> 混合行须同时通过。 */
        public boolean transferAccessory() {
            // 类别权限与仓库查询和操作权限分别求交。
            return granted((stockCount.name().equals(module) ? stockCount : stockTransfer).prefix + "accessory");
        }

        /** 成品盘点独立授权，未授权时不得通过动态工作区选中成品批次。 */
        public boolean countFinished() {
            return stockCount.name().equals(module) && granted(stockCount.prefix + "finished");
        }
    }

    /** 核对入口和实际来源 -> 校验仓库、规格或来源限制 -> 普通页面返回原配置，SKU 只提供已授权的只读主字段及列布局。 */
    public Schema schema(PageModule m) {
        // 保持工作簿和业务扩展入口的原有投影布局。
        return schema(m, false);
    }

    /** 原单按关联归属开放读取。空引用与实际选行均须核验，不改变原档编辑所需的定义权限。 */
    private void requireReadOwner(PageModule module) {
        // 仓库动作独立于仓库范围。原货位可只展示自身字段，无须额外查看仓库名称和编码。
        if (module == basicLocation) require(granted("basic:warehouse:query"));
        // 与供应商地址详情的归属要求一致。供应商编码仅用于补充标签。
        if (module == partnerSupplierAddress) require(fields.canView("partnerSupplier", "name")
                && fields.canView("partnerSupplierAddress", "supplierId"));
    }

    /** 规格仅在目标的款号关联和来源的款号编码同时可见时读取原档动态字段。 */
    private boolean skuOwnerVisible(PageModule module) {
        return fields.canView(module.name(), "itemId") && fields.canView(module.source, "code");
    }

    /**
     * 步骤一 -> 复核入口及来源查询权 -> 步骤二 -> 取得当前字段目录 -> 步骤三 -> 只读引用使用原档显隐。
     * @param m 请求的实际业务模块
     * @param reference 为引用投影，库存台账另用本次主键集合在原服务核验，避免扫描库存
     * @return 当前请求获授权的动态字段目录
     */
    private Schema schema(PageModule m, boolean reference) {
        require(granted(m.queryPermission()) && allowed(m.source,"query"));
        // 撤销最后一项款类授权后，空选择、候选列、打印与工作簿也不得读出款号布局。
        if (m.scope() == PRODUCT_ITEM || m == supplyBom || m == supplySubstitute) {
            require(granted("product:item:queryFormalItem") || granted("product:item:queryDesignItem"));
        }
        // 规格列表还受款号的规格组查看权约束。
        if (m.sku()) require(fields.canView(m.source, "skus"));
        // 规格基本列各自授权。未获款号关联权时不读取来源布局、选项和默认筛选，独立引用直接拒绝。
        if (m.sku() && !skuOwnerVisible(m)) {
            require(!reference);
            return new Schema(0, List.of(), List.of(), Appearance.safe(null));
        }
        // 工作日历按日期定位，工作簿也必须具备日期查看权。
        if (m==workday) require(fields.canView(m.source,"day"));

        // 通用工作区和动态列工作簿也要求仓库档案、编码和名称权限。
        if (m.stock()!=null) stock.getObject().requirePageQuery(m.stock());
        if (m==materialPlan) require(fields.canView("materialPlan","orderNo")
                && fields.canView(m.source,"orderNo") && fields.canView(m.source,"status"));
        if (m==supplyInventory && !reference) supply.inventoryReferenceIds(List.of());
        if (m==partnerSupplierAddress) require(allowed("partnerSupplier","query"));
        if (reference) requireReadOwner(m);
        // 无主键时也要核验依赖款号的来源权，不能用空列查询绕过工作簿的关联检查。
        if (reference && (m == productItemRoute || m == supplyBom || m == supplySubstitute)) {
            require(allowed("productItem", "query") && fields.canView("productItem", "code")
                    && fields.canView("productItem", "name"));
        }
        // 引用只读原档授权定义，不批量拉取无关的人员目录、候选和按钮。
        if (reference) return design.referenceSchema(m.source);
        var result = design.schema(m.source);
        if (!m.projection()) return result;
        // 规格、订单物料计划与库存台账只读来源主表，不继承原档的写入权、按钮或默认筛选。
        var visible = result.fields().stream().filter(v -> !v.field().detail())
                .map(v -> new Visible(v.field(), false, false, v.options())).toList();
        var keys = visible.stream().map(v -> v.field().code()).collect(java.util.stream.Collectors.toSet());
        // 仅保留投影已获权的动态列顺序和显隐，原档固定列不影响当前业务页。
        var layout = result.appearance();
        return new Schema(result.revision(), visible, List.of(), new Appearance(
                layout.order().stream().filter(keys::contains).toList(),
                layout.hidden().stream().filter(keys::contains).toList(),
                layout.formHidden().stream().filter(keys::contains).toList(), List.of(), List.of(), List.of()));
    }

    /**
     * 校验原页查询权 -> 以不含人员关联扩展的原范围及仓库范围求交 -> 任一缺失拒绝全批。
     * @param module 已核验独立打印权限的来源
     * @param ids 非空且无重复的已保存主键
     * @return 当前可见的动态字段目录
     */
    Schema printSchema(PageModule module, List<Long> ids) {
        require(!module.extensionOnly());
        // 包含原单查询、投影和仓库档案权限检查。
        var visible = schema(module);
        // 先收窄来源集合，再用同一组被选主键核对真实记录数，禁用本人关联额外读取。
        var criteria = query(module, null, ids, null, null, 0, ids.size(), QueryUse.STRICT);
        require(criteria.ids() != null && ids.containsAll(criteria.ids()) && dao.count(criteria) == ids.size());
        return visible;
    }

    /** 历史只允许由原单入口读取。用原始范围复核记录，不把本人关联只读扩展为历史访问。 */
    List<Field> historyFields(PageModule module, Long id) {
        require(!module.projection() && !module.extensionOnly());
        var schema = schema(module);
        var matches = dao.rows(query(module,null,List.of(id),null,null,0,1,QueryUse.STRICT));
        require(matches.size()==1 && id.equals(matches.getFirst().getId()));
        var result = new ArrayList<Field>();
        for (var visible : schema.fields()) {
            var column = visible.field();
            // 不记录历史人员值，无法逐个复查旧人员范围；只有全员可见时允许查看名单数量。
            if (column.person()) {
                var scope = scopes.employeeNameScope();
                if (scope == null || scope.kind() != ResolvedDataScope.Kind.ALL) continue;
            }
            result.add(column);
        }
        return result;
    }

    /** 核对编辑权和状态字段 -> 需要转单的入口附加转单要求，排产三档按原档更新权判定，投影一律拒绝。 */
    private boolean writable(PageModule m) {
        // 排产三档详情编辑态按更新权判断可写标记，禁用周期另由 SQL 与原服务拦下。
        if (m.aps()) return granted(m.updatePermission());
        // 已发布的品质方案只读，业务服务还会在锁后复核当前状态和来源。
        if (m==qualityPlan) return granted(m.updatePermission()) && fields.canView(m.source,"published");
        if (m==finishedInspection) return granted(m.updatePermission()) && fields.canView(m.source,"status")
                && inspections.getObject().extensionWritable();
        if (m==orderTask || m==materialPricing)
            return granted(m.updatePermission()) && fields.canView(m.source,"status");
        // 财务单据按自身状态控制，禁止通过工作簿绕开状态查看权。
        if (m.finance()!=null || m==salesOrder || m==mpsOrder || m.notice()!=null)
            return granted(m.updatePermission()) && fields.canView(m.source,"status")
                && (m!=mpsOrder || mps.getObject().extensionWritable())
                && (m.finance()==null || !m.finance().linked() || granted(m.prefix+"source"));
        if (m==basicWarehouseRule) return granted(m.updatePermission()) && granted("basic:warehouse:query")
                && fields.canView("basicWarehouse","code") && fields.canView("basicWarehouse","name");
        // 自制入库、退厂和客户退货均强制关联来源，销售出库的可选配货来源另在 SQL 逐单检查。
        if (m.stock()!=null) return granted(m.updatePermission()) && fields.canView(m.source,"status")
                && (m!=stockSelfin && m!=stockFactoryreject && m!=stockSalereturn || granted(m.prefix+"transfer"));
        if (m.cooperation()!=null) {
            // 根单 process 可能手工开单，仅关联生产单的行需要转单权，由 SQL 逐单判定。
            return granted(m.updatePermission()) && fields.canView(m.source,"status")
                    && (!m.cooperation().posting || granted(m.prefix+"transfer"));
        }
        return !m.projection() && granted(m.updatePermission()) && (m.supply()==null && !"sample_document".equals(m.table) || fields.canView(m.source,"status"))
                && (m.supply()==null || !m.supply().requiresTransfer() || granted(m.prefix+"transfer"));
    }

    @SuppressWarnings("unchecked")
    private List<Long> inventory(List<Long> requested) {
        // 选行键已知时直接交给来源服务批量核验，避免遍历其他仓库中的批次。
        if (requested != null) return supply.inventoryReferenceIds(requested);
        var ids=new ArrayList<Long>();
        for (int page=1;;page++) {
            var data=supply.inventory(SupplyKind.Inbound,null,null,null,page,500);
            var rows=(List<Map<String,Object>>)data.get("list");
            // 库存包含内部批次和停用物料，不能直接拿来读取或导出采购入库扩展。
            if (!rows.isEmpty()) ids.addAll(supply.inventoryReferenceIds(rows.stream()
                    .map(row -> Long.valueOf(row.get("id").toString())).toList()));
            if (rows.size()<500) return ids;
        }
    }

    /** 原始范围用于写入及严格来源检查。规格的本人关联查看仅适用于按键引用。 */
    private enum QueryUse { STRICT, LIST, REFERENCE }

    /** 解析单据及仓库范围 -> 交集筛选指定主键 -> 按是否允许本人关联选择查看范围或原始范围。 */
    private Query query(PageModule m,Long id,List<Long> subset,String keyword,String filter,int offset,int limit,QueryUse use) {
        // 引用已在选择列前检查。历史、工作簿、导出及预览同样读取业务行，锁定写入仍走原操作校验。
        if (id == null && use != QueryUse.REFERENCE) requireReadOwner(m);
        boolean linkedRead = use != QueryUse.STRICT;
        boolean route=m==productItemRoute;
        boolean style=m==supplyBom || m==supplySubstitute;
        if (style || route) require(allowed("productItem","query") && fields.canView("productItem","code")
                && fields.canView("productItem","name"));
        var warehouses=new ArrayList<ResolvedDataScope>();
        // 工作区和维护模板需要区分仓库可查与可操作。写入时另在锁定查询的 WHERE 中强制应用操作范围。
        ResolvedDataScope warehouseEdit=null;
        // 默认规则在全公司共享，仓库操作范围只限制编辑，不限制规则查询。
        if (m==basicWarehouseRule) warehouseEdit=scopes.resolve(WAREHOUSE_OPERATE);
        if (m.stock()!=null || m.notice()!=null || m==basicWarehouse || m==basicLocation || m.supply()!=null && m!=supplySubject && !m.supply().delivery()
                || m.cooperation()!=null && m.cooperation().headers.contains("warehouseId")) {
            warehouses.add(scopes.resolve(WAREHOUSE_QUERY));
            if (id!=null) warehouses.add(scopes.resolve(WAREHOUSE_OPERATE));
            // 检验单的模板也应剔除仅有仓库查看权的记录。
            else if (m.stock()!=null || m.notice()!=null || m.cooperation()!=null || m.supply()!=null && m.supply().inspection()) {
                // 用于工作区可编辑标识，写入时仍需重新复核。
                warehouseEdit=scopes.resolve(WAREHOUSE_OPERATE);
            }
        }
        // 只读检验单列表和模板均在计数前按收货、采购及物料的可见范围收敛。写入由原业务服务锁定并复核。
        if (id==null && m.supply()!=null && m.supply().inspection()) {
            // 既有指定主键只允许取交集。
            subset=supply.inspectionIds(m.supply(),subset);
        }
        if (id==null && m.supply()!=null && m.supply().delivery()) {
            // 送货不产生仓库记录，读取范围由采购来源和送货单共同决定。
            subset=supply.deliveryIds(m.supply(),subset);
        }
        // 物料加工复核生产订单，入库触发的领料复核实际触发单。动态列列表、导出和模板均在计数之前求交。
        if (m==cooperationMaterial || m==cooperationFabricissue || m==cooperationAccessoryissue) {
            subset=Objects.requireNonNull(cooperation.getObject().extensionIssueIds(m.cooperation(),
                    id==null ? subset : List.of(id), id==null && linkedRead));
        }
        // 生产订单、制单、仓库等来源范围在业务服务精确求交，必须先过滤再计数分页。
        if (m==orderTask) subset=Objects.requireNonNull(tasks.getObject().extensionIds(id==null ? subset : List.of(id)));
        if (m==materialPricing) subset=Objects.requireNonNull(pricing.getObject().extensionIds(id==null ? subset : List.of(id)));
        if (m==qualityPlan) subset=Objects.requireNonNull(plans.getObject().extensionIds(id==null ? subset : List.of(id)));
        if (m==mpsOrder) subset=Objects.requireNonNull(mps.getObject().extensionIds(id==null ? subset : List.of(id)));
        if (id==null && m.notice()!=null)
            subset=Objects.requireNonNull(notices.getObject().extensionIds(m.notice(),subset));
        var scope=style ? PRODUCT_ITEM : m.scope();
        if (m==supplyInventory) subset=inventory(id==null ? subset : List.of(id));
        // 先验关联再解析条件，避免通过字段存在性、候选或匹配数量推断原款号。
        if (m.sku() && hasProjectionFilter(filter)) {
            require(skuOwnerVisible(m));
        }
        var criteria = design.filters(m.source,filter);
        if (m==finishedInspection) {
            // 明细筛选命中的行也必须在技术来源可见范围内，不得通过总数推断受限项目。
            boolean withLines=!criteria.isEmpty() && design.schema(m.source).fields().stream()
                    .anyMatch(v -> v.field().detail() && criteria.stream().anyMatch(f -> f.code().equals(v.field().code())));
            subset=Objects.requireNonNull(inspections.getObject().extensionIds(id==null ? subset : List.of(id),withLines));
        }
        if (m.stock()!=null && !criteria.isEmpty()) {
            // 明细动态筛选只接受来源可见的命中行，业务入口已同时复核同一行上的组合条件。
            var matches=stock.getObject().filterDocuments(m.stock(),filter);
            if (matches!=null) {
                var selected=subset==null ? null : new HashSet<>(subset);
                subset=selected==null ? matches : matches.stream().filter(selected::contains).toList();
            }
        }
        if (m.projection() && !criteria.isEmpty()) {
            var available = schema(m).fields().stream().map(v -> v.field().code()).toList();
            require(criteria.stream().allMatch(f -> available.contains(f.code())));
        }
        // 投影展示款号与款名须同时获得规格页和款号原档字段权，隐藏时也禁止关键字推断。
        return new Query(m.name(),m.source,m.table,m.kind,route,style,
                route || !m.codeField.isEmpty() && fields.canView(m.source,m.codeField)
                        && (!m.sku() || fields.canView(m.name(),"itemId")),
                route || !m.nameField.isEmpty() && fields.canView(m.source,m.nameField)
                        && (!m.sku() || fields.canView(m.name(),"itemName")),
                writable(m),scope==null ? null : linkedRead && id==null && !style && !route
                        && (!m.projection() || use == QueryUse.REFERENCE && m.sku())
                        ? scopes.read(scope) : scopes.resolve(scope),warehouses,subset,keyword,
                criteria,offset,limit,id,id!=null,(m==cooperationProcess || m==stockSale) && granted(m.prefix+"transfer"),warehouseEdit);
    }

    /**
     * 从当前来源独立批读显示值。步骤一 -> 限制模块与请求大小 -> 步骤二 -> 校验原档权限和列显隐，
     * 无键或无列时只返回列 -> 步骤三 -> 按原档范围求交并批量加载可见主档字段 -> 步骤四 -> 转为只读显示值。
     * @param module 档案来源，投影按其业务选行键读取，禁止历史键
     * @param ids 本地来源主键，缺省时不允许查询业务记录
     * @param view 来源页面可见列的使用位置
     * @return 原档授权下可显示的列和记录，不含总数及不可见的记录
     */
    @Transactional(readOnly = true)
    public References references(PageModule module, List<Long> ids, ReferenceView view) {
        // 仅允许具有真实归属主键的模块，管理员也不能通过本入口读取业务组合备注。
        require(module.references());
        // 原始请求先限量，重复主键不能规避上限。
        check(ids == null || ids.size() <= 100 && ids.stream().allMatch(id -> id != null && id > 0),
                "来源主键须为正整数，且最多 100 项");
        // 原档操作点、员工范围、动态字段权和来源额外约束全部沿用工作簿。
        var original = RequestUtil.getUserPermission();
        List<Visible> visible = referenceColumns(module, view);
        // 空集合不读取业务记录，但独立业务仍须检查其额外入口授权。
        List<Long> keys = ids == null || visible.isEmpty() ? List.of() : ids.stream().distinct().toList();
        List<Entry> rows = referenceEntries(module, keys);
        // 业务适配中可能要求额外开放路由。网关切换到更窄权限源后，空表列和非空值都要按交集复核。
        if (original != RequestUtil.getUserPermission()) {
            var initial = visible.stream().map(column -> column.field().code()).toList();
            visible = referenceColumns(module, view).stream().filter(item -> initial.contains(item.field().code())).toList();
        }
        // 单独返回可见定义，空页无需查询值。
        List<ReferenceColumn> columns = visible.stream()
                .map(item -> new ReferenceColumn(item.field().code(), item.field().name())).toList();
        if (rows.isEmpty() || visible.isEmpty()) return new References(columns, List.of());
        // 规格只接收服务端查出的款号归属。其他来源按真实主键读取，不通过明细键或历史快照回退。
        var owners = rows.stream().map(row -> module.sku() ? row.getItemId() : row.getId()).distinct().toList();
        var values = design.referenceValues(module.source, owners, visible);
        // 显示键保留原选择键。多条规格共用同一个款号值，不输出后台归属键。
        List<ReferenceRow> result = new ArrayList<>();
        for (Entry row : rows) {
            var display = values.get(module.sku() ? row.getItemId() : row.getId());
            if (display != null) result.add(new ReferenceRow(row.getId().toString(), display));
        }
        return new References(columns, result);
    }

    /**
     * 步骤一 -> 只读当前源档已获权的头字段 -> 步骤二 -> 列表和卡片按各自的公司显隐选择。
     * @param module 已登记来源
     * @param view 需要展示的位置
     * @return 允许显示的字段，不包含明细列或选项目录
     */
    private List<Visible> referenceColumns(PageModule module, ReferenceView view) {
        // 详情布局和列表表头分别配置，不能用明细定义提升为主档列。
        Schema layout = schema(module, true);
        return view == ReferenceView.list ? PageWorkbook.reportColumns(layout)
                : layout.fields().stream().filter(item -> !layout.appearance().formHidden().contains(item.field().code())).toList();
    }

    /**
     * 步骤一 -> 专属资源及库存批次交给唯一的业务来源复核 -> 步骤二 -> 其他资源复用原单查询，
     * 空键跳过读取 -> 步骤三 -> 严格按已通过授权的本次输入集合回填。
     * @param module 经过查询权核验的实际来源
     * @param keys 已去重限量的本地来源键
     * @return 原单主键与真实归属键，不包含其他业务属性
     */
    private List<Entry> referenceEntries(PageModule module, List<Long> keys) {
        // 只保留已授权的真实主键。规格投影的原款号键也随同一查询取回。
        Map<Long, Entry> readable = new HashMap<>();
        if (module.extensionOnly() || module == supplyInventory) {
            // 独立来源必须使用原档的合法读取链路，缺失或重复登记均拒绝。
            Collection<Long> allowed;
            if (module == supplyInventory) {
                allowed = supply.inventoryReferenceIds(keys);
            } else {
                // 延迟解析，避免业务服务与动态字段工作簿互相构造。禁止用声明顺序覆盖来源。
                require(referenceSources != null);
                List<ReferenceSource> sources = referenceSources.stream()
                        .filter(source -> source.referenceModules().contains(module)).limit(2).toList();
                require(sources.size() == 1);
                allowed = sources.getFirst().referenceIds(module, keys);
            }
            // 登记的业务只允许收窄主键集合，不可替换为其他实体或备注主键。
            require(allowed != null && keys.containsAll(allowed));
            for (Long id : allowed) {
                Entry row = new Entry();
                row.setId(id);
                readable.put(id, row);
            }
        } else {
            if (keys.isEmpty()) return List.of();
            // 沿用原档只读范围和共表类别，不经过工作簿分页、总数和编辑状态读取。
            Query criteria = query(module, null, keys, null, null, 0, keys.size(), QueryUse.REFERENCE);
            require(criteria.ids() != null && keys.containsAll(criteria.ids()));
            require(module.scope() == null && !criteria.style() || criteria.scope() != null);
            if (criteria.ids().isEmpty()) return List.of();
            // 一次读取已收窄的来源，禁止缺失归属的规格行使用自身主键读取款号值。
            for (Entry row : dao.referenceIds(criteria)) {
                require(criteria.ids().contains(row.getId()) && (!module.sku() || row.getItemId() != null && row.getItemId() > 0));
                readable.put(row.getId(), row);
            }
        }
        // 按输入首次出现顺序返回，权限外和已删除的键不对外区分。
        return keys.stream().map(readable::get).filter(Objects::nonNull).toList();
    }

    /** 核对主表及来源权限 -> 按相同条件计数与分页 -> 规格按款号回填，普通单据按主键回填。 */
    @Transactional(readOnly=true)
    public Listing list(PageModule m,String keyword,String filter,int page,int size,List<Long> ids) {
        require(!m.extensionOnly());
        schema(m);
        check(page>0 && page<=1000000 && size>0 && size<=1000 && (ids==null || ids.size()<=1000)
                && (keyword==null || keyword.length()<=100),"分页或筛选范围无效");
        // 人员关联仅作为普通查看范围的补充。
        return fetch(m,query(m,null,ids,keyword,filter,(page-1)*size,size,QueryUse.LIST));
    }

    /** 复核导出权 -> 财务、制单和通知使用原始范围，其他入口保留原策略 -> 按同一范围计数及回填。 */
    @Transactional(readOnly=true)
    public Listing exportRows(PageModule m,String keyword,String filter) {
        require(!m.extensionOnly());
        // 模板和直接导出均须取得对应模块和投影来源的导出权。
        excel(m,false);
        check(keyword==null || keyword.length()<=100,"筛选范围无效");
        // 这些业务明确禁止将本人关联查看自动扩展为导出权。
        boolean linkedRead=m.finance()==null && m!=orderTask && m!=finishedInspection && m!=mpsOrder && m.notice()==null;
        return fetch(m,query(m,null,null,keyword,filter,0,1000,linkedRead ? QueryUse.LIST : QueryUse.STRICT));
    }

    /** 在已复核范围内计数 -> 查询当页 -> 仅回填授权动态值。 */
    private Listing fetch(PageModule m,Query q) {
        // 计数与数据共用一份受控条件，避免将不可见的来源计入总数。
        long total=dao.count(q);
        // 空集合无需再次读取业务表。
        List<Entry> rows=total==0 ? List.of() : dao.rows(q);
        // 规格只按查询返回的真实款号取值，缺少关联权时保留其他可见的基础列。
        if (m.sku()) {
            if (skuOwnerVisible(m)) {
                require(rows.stream().allMatch(row -> row.getItemId() != null && row.getItemId() > 0));
                design.fill(m.source,rows,Entry::getItemId);
            } else {
                rows.forEach(row -> row.setExtensions(Map.of()));
            }
        } else design.fill(m.source,rows);
        return new Listing(total,rows);
    }

    /**
     * 校验工作簿导出或草稿导入权限并返回当前可见字段结构。
     *
     * 执行流程：步骤一 -> 拦截无明细工作簿的排产节点 ->
     * 步骤二 -> 校验模块导入或导出操作权，写模式统一复核 writable 可写权 ->
     * 步骤三 -> 投影模块复核来源导出权后返回字段结构。
     *
     * @param m 页面模块
     * @param writing 是否为导入或维护模板写模式
     * @return 当前身份可见的动态字段结构
     */
    public Schema excel(PageModule m,boolean writing) {
        require(!m.extensionOnly());
        // 生产节点无明细工作簿，主档导出仅走原档专用接口。
        check(m != apsNode, "请使用业务档案原入口");
        require(granted(m.prefix+(writing ? "import" : "export")));
        // 写模式与可编辑标记共用同一可写权判定，通用主档导入已在控制器和更新入口拦截。
        if (writing) require(writable(m));
        if (m.projection()) require(allowed(m.source,"export"));
        if (m.sku()) require(skuOwnerVisible(m));
        return schema(m);
    }

    /** 选择原单隔离级别 -> 拦截排产三档通用写入口 -> 按主键顺序加锁并写入，任一行不可写或有冲突则全批回滚。 */
    public int update(PageModule m,List<Patch> patches) {
        require(!m.extensionOnly());
        // 禁止通过通用入口修改排产三档主档或绕过周期禁用状态校验。
        check(!m.aps(), "请使用业务档案原入口");
        // 有来源的单据等待锁后需要重读来源与状态，其他模块沿用默认隔离级别。
        var tx=new TransactionTemplate(transactions);
        // 各请求独立设置事务隔离级别，避免影响并发请求。
        if (m.stock()!=null || m.cooperation()!=null || m.finance()!=null || m==salesOrder || m==mpsOrder || m.notice()!=null
                || m==orderTask || m==finishedInspection || m==materialPricing || m==qualityPlan
                || m.supply()!=null && m.supply().verifyExtensions())
            tx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        return tx.execute(status -> updateLocked(m,patches));
    }

    /** 检查页面版本和批量主键 -> 原服务锁定并复核来源 -> 更新动态值和单据版本，失败整批回滚。 */
    private int updateLocked(PageModule m,List<Patch> patches) {
        schema(m);
        require(writable(m));
        check(patches!=null && !patches.isEmpty() && patches.size()<=1000,"请提交 1 至 1000 条记录");
        int revision=layouts.current(m.source).revision();
        var sorted=new TreeMap<Long,Patch>();
        for (Patch p:patches) {
            check(p!=null && p.id()!=null && p.version()!=null && p.values()!=null
                    && sorted.put(p.id(),p)==null,"记录重复或缺少版本");
            check(Objects.equals(p.revision(),revision),"页面设计已变更，请刷新后重新导出");
        }
        // 库存统一先锁涉及的仓库，再锁单据并复核来源，和原单保存、过账保持同一顺序。
        if (m.stock()!=null) stock.getObject().lockExtensionUpdates(m.stock(),sorted.keySet());
        // 批改销售订单复用原单的锁顺序和客户、规格、状态复核。
        if (m==salesOrder) sales.getObject().lockExtensionUpdates(sorted.keySet());
        int changed=0;
        for (var p:sorted.values()) {
            // 财务动态值只能修改仍可维护的单据，引用权限也以锁定后的原单为准。
            if (m.finance()!=null) finance.getObject().verifyExtensionUpdate(m.finance(),p.id());
            // 单独维护扩展值仍锁定原单并校验实时来源、状态及仓库操作范围。
            if (m==orderTask) tasks.getObject().verifyExtensionUpdate(p.id());
            if (m==finishedInspection) inspections.getObject().verifyExtensionUpdate(p.id());
            if (m==materialPricing) pricing.getObject().verifyExtensionUpdate(p.id());
            // 方案审计由原写服务生成，须在同一事务内完成版本和动态值更新。
            if (m==qualityPlan) {
                if (plans.getObject().updateExtensions(p.id(),p.version(),p.values())) changed++;
                continue;
            }
            if (m==mpsOrder) mps.getObject().verifyExtensionUpdate(p.id());
            if (m.notice()!=null) notices.getObject().verifyExtensionUpdate(m.notice(),p.id());
            // 日历在原写服务锁定已生成日期并记录逐日审计，避免走通用版本更新时丢失历史。
            if (m==workday) {
                if (workdays.getObject().updateExtensions(p.id(),p.version(),p.values())) changed++;
                continue;
            }
            // 所有转单入口在原单锁内复核状态和来源。收货、质检及入退库还要沿上游追到实际采购行。
            if (m.supply()!=null && m.supply().verifyExtensions()) supply.verifyExtensionUpdate(m.supply(),p.id());
            // 外协单据含多级来源，写入前按原单锁定并核对仓库、来源权限和可用额度。
            if (m.cooperation()!=null) cooperation.getObject().verifyExtensionUpdate(m.cooperation(),p.id());
            // 默认规则共享查看，但修改同原档案一样要求所指仓库的操作范围。
            if (m==basicWarehouseRule) warehouseRules.getObject().verifyExtensionUpdate(p.id(),p.version());
            // 锁定和更新复用同一份服务端范围，不能由请求指定部门、仓库或单据类别。
            var locked=query(m,p.id(),null,null,null,0,1,QueryUse.STRICT);
            // 只处理同一模块和可写范围内唯一命中的原单。
            var matches=dao.rows(locked);
            require(matches.size()==1);
            var record=matches.getFirst();
            check(record.isEditable(),"记录已锁定，不能修改动态字段");
            check(Objects.equals(record.version,p.version()),"记录版本已变化，请刷新或重新导出");
            if (design.save(m.source,p.id(),p.values(),false)) {
                // 版本或可写范围变化时回滚前面的动态值。
                check(dao.touch(locked,p.version(),RequestUtil.getRequestUserId())==1,
                        "记录版本已变化，请刷新或重新导出");
                if (m.stock()!=null) stock.getObject().recordExtensionChange(m.stock(),p.id(),p.version()+1);
                // 仅实际发生动态值变更的财务单记录新版本，审计不保存字段明文。
                if (m.finance()!=null) finance.getObject().recordExtensionChange(m.finance(),p.id(),p.version()+1);
                if (m==salesOrder) sales.getObject().recordExtensionChange(p.id(),p.version()+1);
                // 仅对实际改变并已推进版本的单据追加历史。
                if (m==orderTask) tasks.getObject().recordExtensionChange(p.id(),p.version()+1);
                if (m==finishedInspection) inspections.getObject().recordExtensionChange(p.id(),p.version()+1);
                if (m==materialPricing) pricing.getObject().recordExtensionChange(p.id(),p.version()+1);
                if (m==mpsOrder) mps.getObject().recordExtensionChange(p.id(),p.version()+1);
                if (m.notice()!=null) notices.getObject().recordExtensionChange(m.notice(),p.id(),p.version()+1);
                changed++;
            }
        }
        RequestUtil.verifyCurrentSession();
        return changed;
    }
}
