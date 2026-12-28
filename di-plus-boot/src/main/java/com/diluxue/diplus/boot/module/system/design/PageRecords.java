package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.basic.warehouse.service.BasicWarehouseRuleService;
import com.diluxue.diplus.base.module.support.audit.security.*;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationService;
import com.diluxue.diplus.boot.module.business.supply.service.*;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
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
    private final PlatformTransactionManager transactions;

    @Data
    public static class Entry implements Row {
        private Long id;
        private Integer version;
        private String code;
        private String label;
        private boolean editable;
        @AuditField(policy=AuditFieldPolicy.IGNORE)
        private Map<String,List<String>> extensions=Map.of();
    }
    public record Listing(long total,List<Entry> rows) {}
    public record Patch(Long id,Integer version,Integer revision,
                        @AuditField(policy=AuditFieldPolicy.IGNORE) Map<String,List<String>> values) {}
    public record Query(String module,String source,String table,String kind,boolean route,boolean style,
                        boolean showCode,boolean showName,boolean writable,ResolvedDataScope scope,
                        List<ResolvedDataScope> warehouses,List<Long> ids,String keyword,List<Filter> filters,
                        int offset,int limit,Long id,boolean lock,boolean canTransfer,ResolvedDataScope warehouseEdit) {}

    public Schema schema(PageModule m) {
        require(granted(m.queryPermission()) && allowed(m.source,"query"));

        // 通用工作区和动态列工作簿也要求仓库档案、编码和名称权限。
        if (m.stock()!=null) stock.getObject().requirePageQuery(m.stock());
        if (m==materialPlan) require(fields.canView("materialPlan","orderNo")
                && fields.canView(m.source,"orderNo") && fields.canView(m.source,"status"));
        if (m==supplyInventory) supply.inventory(SupplyKind.Inbound,null,null,null,1,1);
        if (m==partnerSupplierAddress) require(allowed("partnerSupplier","query"));
        var result = design.schema(m.source);
        if (!m.projection()) return result;
        return new Schema(result.revision(),result.fields().stream().filter(v -> !v.field().detail()).toList(),
                result.buttons(),result.appearance().withPreset(null));
    }

    private boolean writable(PageModule m) {
        if (m==basicWarehouseRule) return granted(m.updatePermission()) && granted("basic:warehouse:query")
                && fields.canView("basicWarehouse","code") && fields.canView("basicWarehouse","name");
        // 自制入库必须从已审报工转入，动态工作簿同样不能跳过转单权限。
        if (m.stock()!=null) return granted(m.updatePermission()) && fields.canView(m.source,"status")
                && (m!=stockSelfin || granted(m.prefix+"transfer"));
        if (m.cooperation()!=null) {
            // 根单 process 可能手工开单，仅关联生产单的行需要转单权，由 SQL 逐单判定。
            return granted(m.updatePermission()) && fields.canView(m.source,"status")
                    && (!m.cooperation().posting || granted(m.prefix+"transfer"));
        }
        return !m.projection() && granted(m.updatePermission()) && (m.supply()==null && !"sample_document".equals(m.table) || fields.canView(m.source,"status"))
                && (m.supply()==null || !m.supply().requiresTransfer() || granted(m.prefix+"transfer"));
    }

    @SuppressWarnings("unchecked")
    private List<Long> inventory() {
        var ids=new ArrayList<Long>();
        for (int page=1;;page++) {
            var data=supply.inventory(SupplyKind.Inbound,null,null,null,page,500);
            var rows=(List<Map<String,Object>>)data.get("list");
            for (var r:rows) ids.add(Long.valueOf(r.get("id").toString()));
            if (rows.size()<500) return ids;
        }
    }

    private Query query(PageModule m,Long id,List<Long> subset,String keyword,String filter,int offset,int limit) {
        boolean route=m==productItemRoute;
        boolean style=m==supplyBom || m==supplySubstitute;
        if (style || route) require(allowed("productItem","query") && fields.canView("productItem","code")
                && fields.canView("productItem","name"));
        var warehouses=new ArrayList<ResolvedDataScope>();
        // 工作区和维护模板需要区分仓库可查与可操作。写入时另在锁定查询的 WHERE 中强制应用操作范围。
        ResolvedDataScope warehouseEdit=null;
        // 默认规则在全公司共享，仓库操作范围只限制编辑，不限制规则查询。
        if (m==basicWarehouseRule) warehouseEdit=scopes.resolve(WAREHOUSE_OPERATE);
        if (m.stock()!=null || m==basicWarehouse || m==basicLocation || m.supply()!=null && m!=supplySubject
                || m.cooperation()!=null && m.cooperation().headers.contains("warehouseId")) {
            warehouses.add(scopes.resolve(WAREHOUSE_QUERY));
            if (id!=null) warehouses.add(scopes.resolve(WAREHOUSE_OPERATE));
            else if (m.stock()!=null || m.cooperation()!=null) warehouseEdit=scopes.resolve(WAREHOUSE_OPERATE);
        }
        var scope=style ? PRODUCT_ITEM : m.scope();
        if (m==supplyInventory) {
            var permitted=inventory();
            if (subset!=null) permitted.retainAll(subset);
            subset=permitted;
        }
        var criteria = design.filters(m.source,filter);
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
        return new Query(m.name(),m.source,m.table,m.kind,route,style,
                route || !m.codeField.isEmpty() && fields.canView(m.source,m.codeField),
                route || !m.nameField.isEmpty() && fields.canView(m.source,m.nameField),
                writable(m),scope==null ? null : id==null && !style && !route && !m.projection()
                        ? scopes.read(scope) : scopes.resolve(scope),warehouses,subset,keyword,
                criteria,offset,limit,id,id!=null,m==cooperationProcess && granted(m.prefix+"transfer"),warehouseEdit);
    }

    @Transactional(readOnly=true)
    public Listing list(PageModule m,String keyword,String filter,int page,int size,List<Long> ids) {
        schema(m);
        check(page>0 && page<=1000000 && size>0 && size<=1000 && (ids==null || ids.size()<=1000)
                && (keyword==null || keyword.length()<=100),"分页或筛选范围无效");
        var q=query(m,null,ids,keyword,filter,(page-1)*size,size);
        long total=dao.count(q);
        List<Entry> rows=total==0 ? List.of() : dao.rows(q);
        design.fill(m.source,rows);
        return new Listing(total,rows);
    }

    public Schema excel(PageModule m,boolean writing) {
        require(granted(m.prefix+(writing ? "import" : "export")));
        if (writing) require(writable(m));
        if (m.projection()) require(allowed(m.source,"export"));
        return schema(m);
    }

    /** 按主键顺序加锁，共享原单版本。任一行不可写或有冲突，全批回滚。 */
    public int update(PageModule m,List<Patch> patches) {
        // 库存和外协等待仓锁后需要重读来源与状态，其他模块沿用默认隔离级别。每次创建独立模板，避免影响并发请求。
        var tx=new TransactionTemplate(transactions);
        if (m.stock()!=null || m.cooperation()!=null) tx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        return tx.execute(status -> updateLocked(m,patches));
    }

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
        int changed=0;
        for (var p:sorted.values()) {
            // 外协单据含多级来源，写入前按原单锁定并核对仓库、来源权限和可用额度。
            if (m.cooperation()!=null) cooperation.getObject().verifyExtensionUpdate(m.cooperation(),p.id());
            // 默认规则共享查看，但修改同原档案一样要求所指仓库的操作范围。
            if (m==basicWarehouseRule) warehouseRules.getObject().verifyExtensionUpdate(p.id(),p.version());
            var matches=dao.rows(query(m,p.id(),null,null,null,0,1));
            require(matches.size()==1);
            var record=matches.getFirst();
            check(record.isEditable(),"记录已锁定，不能修改动态字段");
            check(Objects.equals(record.version,p.version()),"记录版本已变化，请刷新或重新导出");
            if (design.save(m.source,p.id(),p.values(),false)) {
                check(dao.touch(m.table,m==productItemRoute,p.id(),p.version(),RequestUtil.getRequestUserId())==1,
                        "记录版本已变化，请刷新或重新导出");
                if (m.stock()!=null) stock.getObject().recordExtensionChange(m.stock(),p.id(),p.version()+1);
                changed++;
            }
        }
        RequestUtil.verifyCurrentSession();
        return changed;
    }
}
