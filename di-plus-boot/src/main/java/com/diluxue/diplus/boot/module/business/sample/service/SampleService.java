package com.diluxue.diplus.boot.module.business.sample.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.*;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import com.diluxue.diplus.boot.module.business.customer.service.CustomerArchiveService;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.dao.*;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.*;
import com.diluxue.diplus.boot.module.business.sample.controller.admin.SampleController.Query;
import com.diluxue.diplus.boot.module.business.sample.dao.*;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleUpdateDTO;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleReturnDTO;
import com.diluxue.diplus.boot.module.business.sample.domain.vo.SampleReturnVO;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.*;
import com.diluxue.diplus.boot.module.business.sample.domain.vo.SampleVO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.*;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
import static com.diluxue.diplus.boot.module.business.sample.service.SampleKind.*;
import static java.math.BigDecimal.ZERO;

/** 样衣单据服务。先限定入口和范围，再按权限投影；借还、审批和行变更共享订单锁。 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SampleService {
    private final SampleDocumentDao documents;
    private final SampleLineDao lines;
    private final FieldAccess fields;
    private final PageDesignService design;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final ProductItemDao styles;
    private final ProductItemColorDao colors;
    private final ProductItemSizeDao sizes;
    private final ProductItemMaterialDao styleMaterials;
    private final MaterialItemDao materials;
    private final CustomerArchiveService customers;
    private final UserDao users;
    private final BizNoUtil numbers;
    /** 审核前可编辑，已借记录必须归还，不能作废逃避占用。 */
    private static final String DRAFT="DRAFT", APPROVED="APPROVED", RETURNED="RETURNED", VOID="VOID";
    /** 工资金额与单价即使有字段权限也单独控制。 */
    private static final Set<String> MONEY=Set.of("amount","price","lineAmount");
    /** 关联选项的值一律为字符串，员工只展示可见名称。 */
    public record Option(String id, String label) {}

    /** 失败信息不包含受限单号、人员或金额。 */
    private static void check(boolean ok, String reason) {
        if (!ok) {
            log.error("样衣管理 - 校验未通过, 原因: {}",reason);
            throw new BusinessException(UserErrorCode.PARAM_ERROR,reason);
        }
    }

    /** 有效权限交集不允许用数据存在性提示绕过。 */
    private static void require(boolean ok) {
        if (!ok) {
            log.error("样衣管理 - 权限被拒绝, 操作人: {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.NO_PERMISSION,"请核对操作、来源、记录范围和字段权限");
        }
    }

    /** 原生账号和开放平台使用相同的权限上下文。 */
    private static boolean granted(String permission) {
        var user=RequestUtil.getRequestUser();
        var grants=RequestUtil.getUserPermission();
        return user!=null && Boolean.TRUE.equals(user.getAdministratorFlag()) ||
                grants!=null && grants.getPermissionList()!=null && grants.getPermissionList().contains(permission);
    }

    /** 面辅料按档案类型分别判断，防止按面料权读取辅料。 */
    private boolean materialAllowed(MaterialArchive type) {
        return granted(type.permission+"query") && fields.canView(type.resource,"code") && fields.canView(type.resource,"name");
    }

    /** 映射目录和真实读写共用字段权限，关联名称继承其来源字段。 */
    public boolean authorized(SampleKind k,String key) {
        if (!fields.canView(k.resource,key) || k==wage && MONEY.contains(key) && !granted(k.permission+"amount")) return false;
        if ((k.columns.contains(key) || key.equals("lineAmount")) && !fields.canView(k.resource,"lines")) return false;
        return switch (key) {
            case "sourceId" -> granted(order.permission+"query") && fields.canView(order.resource,"number")
                    && fields.canView(order.resource,"status");
            case "employeeId" -> granted("system:user:query") && fields.canView("systemUser","realName");
            case "customerId" -> granted("customer:archive:query") && fields.canView("customer","name");
            case "styleId" -> granted("product:item:query") && fields.canView("productItem","code") && fields.canView("productItem","name");
            case "materialId" -> Arrays.stream(MaterialArchive.values()).anyMatch(this::materialAllowed);
            case "nodeId" -> granted("support:dict:query");
            case "color","size" -> k==loan ? authorized(k,"sourceId") && fields.canView(order.resource,"lines")
                    && authorized(order,key) : authorized(k,"styleId") && fields.canView("productItem",key+"s");
            default -> true;
        };
    }

    /** 从已授权单据中读取指定记录。主键、业务类别、部门与创建人共同限定范围。 */
    private SampleDocument read(SampleKind k, Long id, boolean lock) {
        return read(k,id,lock,false);
    }
    private SampleDocument read(SampleKind k,Long id,boolean lock,boolean display) {
        require(granted(k.permission+"query") && id!=null && id>0);
        if (lock) require(documents.lock(id)!=null);
        var where=Wrappers.lambdaQuery(SampleDocument.class).eq(SampleDocument::getKind,k.name()).eq(SampleDocument::getId,id);
        var doc=documents.selectOne(display ? scopes.read(where,k.scope,SampleDocument::getDepartmentId,SampleDocument::getCreateBy) : scopes.query(where,k.scope,SampleDocument::getDepartmentId,SampleDocument::getCreateBy));
        require(doc!=null);
        return doc;
    }

    /** 子行只由已校验的单头主键读取，借还占用附加条件在专用 DAO 汇总。 */
    private List<SampleLine> children(long id) {
        return lines.selectList(Wrappers.lambdaQuery(SampleLine.class).eq(SampleLine::getDocumentId,id).orderByAsc(SampleLine::getSeq));
    }

    /** 查询可用关联项。颜色尺码始终取指定款号或已审样品的记录。 */
    public List<Option> options(SampleKind k, String field, String keyword, Long parent) {
        require(granted(k.permission+"query") && (k.headers.contains(field) || k.columns.contains(field))
                && authorized(k,field));
        if (field.equals("color") || field.equals("size")) {
            if (parent==null) return List.of();
            return variants(k,field,parent).stream().map(name -> new Option(name,name)).toList();
        }
        if (parent!=null && Set.of("styleId","customerId").contains(field)) return lookup(field,Set.of(parent),keyword,true);
        check(!field.equals("workLineId"),"请从已审进度或产能中选择计件行");
        if (field.equals("materialId") && parent!=null) {
            require(k==quote && authorized(k,"styleId") && fields.canView("productItem","materials")
                    && !lookup("styleId",Set.of(parent),null,true).isEmpty());
            // 款号快照保留历史用料。转作新报价时，按原档案类型、当前范围和启用状态重新取交集。
            var ids=styleMaterials.selectList(Wrappers.lambdaQuery(ProductItemMaterialEntity.class)
                    .select(ProductItemMaterialEntity::getMaterialId)
                    .eq(ProductItemMaterialEntity::getItemId,parent))
                    .stream().map(ProductItemMaterialEntity::getMaterialId).collect(Collectors.toSet());
            return lookup(field,ids,keyword,true);
        }
        return lookup(field,null,keyword,true);
    }

    /** 区分选用与回显。回显可读取停用记录的名称，缺失范围的记录不返回。 */
    private List<Option> lookup(String key, Set<Long> ids, String keyword, boolean active) {
        if (ids!=null && ids.isEmpty()) return List.of();
        boolean filter=keyword!=null && !keyword.isBlank();
        boolean exact=ids!=null;
        long limit=exact ? ids.size() : 100;
        List<Option> values=new ArrayList<>();
        switch (key) {
            case "workLineId" -> {
                if (exact) workSources(ids).forEach((id,source) -> values.add(new Option(id.toString(),source.label())));
            }
            case "sourceId" -> {
                var q=Wrappers.lambdaQuery(SampleDocument.class).eq(SampleDocument::getKind,order.name())
                        .eq(active,SampleDocument::getStatus,APPROVED).in(exact,SampleDocument::getId,ids)
                        .like(filter,SampleDocument::getNumber,keyword).orderByDesc(SampleDocument::getId);
                documents.selectPage(new Page<>(1,limit,false),scopes.query(q,order.scope,SampleDocument::getDepartmentId,SampleDocument::getCreateBy))
                        .getRecords().forEach(v -> values.add(new Option(v.id.toString(),v.number)));
            }
            case "styleId" -> {
                var q=Wrappers.lambdaQuery(ProductItemEntity.class).isNull(ProductItemEntity::getOwnerSetId)
                        .eq(active,ProductItemEntity::getDisabledFlag,false).in(exact,ProductItemEntity::getId,ids)
                        .and(filter,b -> b.like(ProductItemEntity::getCode,keyword).or().like(ProductItemEntity::getName,keyword))
                        .orderByDesc(ProductItemEntity::getId);
                styles.selectPage(new Page<>(1,limit,false),scopes.query(q,DataScopeTypeEnum.PRODUCT_ITEM,ProductItemEntity::getDepartmentId))
                        .getRecords().forEach(v -> values.add(new Option(v.getId().toString(),v.getCode()+" · "+v.getName())));
            }
            case "customerId" -> customers.lambdaQuery().select(CustomerArchiveEntity::getId,CustomerArchiveEntity::getName)
                    .in(exact,CustomerArchiveEntity::getId,ids).eq(active,CustomerArchiveEntity::getStatus,1)
                    .like(filter,CustomerArchiveEntity::getName,keyword).orderByDesc(CustomerArchiveEntity::getId)
                    .page(new Page<>(1,limit,false)).getRecords().forEach(v -> values.add(new Option(v.getId().toString(),v.getName())));
            case "employeeId" -> {
                var q=Wrappers.lambdaQuery(UserEntity.class).select(UserEntity::getId,UserEntity::getRealName)
                        .eq(UserEntity::getDeleted,0).eq(active,UserEntity::getDisabledFlag,false)
                        .isNotNull(UserEntity::getRealName).ne(UserEntity::getRealName,"")
                        .notLikeRight(UserEntity::getUserUid,"open:")
                        .like(filter,UserEntity::getRealName,keyword).in(exact,UserEntity::getId,ids)
                        .orderByDesc(UserEntity::getId);
                users.selectPage(new Page<>(1,limit,false),scopes.query(q,DataScopeTypeEnum.USER,UserEntity::getDepartmentId,UserEntity::getId))
                        .getRecords().forEach(v -> values.add(new Option(v.getId().toString(),v.getRealName())));
            }
            case "materialId" -> {
                for (var type:MaterialArchive.values()) {
                    if (!materialAllowed(type)) continue;
                    var q=Wrappers.lambdaQuery(MaterialItemEntity.class).eq(MaterialItemEntity::getAccessoryFlag,type.accessory())
                            .eq(active,MaterialItemEntity::getDisabledFlag,false).in(exact,MaterialItemEntity::getId,ids)
                            .and(filter,b -> b.like(MaterialItemEntity::getCode,keyword).or().like(MaterialItemEntity::getName,keyword))
                            .orderByDesc(MaterialItemEntity::getId);
                    materials.selectPage(new Page<>(1,limit,false),scopes.query(q,type.scope,MaterialItemEntity::getDepartmentId))
                            .getRecords().forEach(v -> values.add(new Option(v.getId().toString(),v.getCode()+" · "+v.getName())));
                }
            }
            case "nodeId" -> documents.nodes().stream().filter(v -> !exact || ids.contains(Long.valueOf(v.id())))
                    .filter(v -> !filter || v.label().contains(keyword)).forEach(values::add);
            default -> check(false,"请选择可查询的来源字段");
        }
        return values;
    }

    /** 样品订单读取授权款色/款码，借单只读来源样品订单实际选过的颜色尺码。 */
    private Set<String> variants(SampleKind k, String key, Long parent) {
        require(authorized(k,key));
        boolean color=key.equals("color");
        if (k==loan) {
            var src=read(order,parent,false);
            check(APPROVED.equals(src.status),"请选择已审核样品订单");
            require(sourceStyleVisible(src));
            return children(parent).stream().map(v -> color?v.color:v.size).collect(Collectors.toCollection(LinkedHashSet::new));
        }
        require(k==order && !lookup("styleId",Set.of(parent),null,true).isEmpty());
        var result=new LinkedHashSet<String>();
        if (color) colors.selectList(Wrappers.lambdaQuery(ProductItemColorEntity.class)
                .eq(ProductItemColorEntity::getItemId,parent).eq(ProductItemColorEntity::getDisabledFlag,false)).forEach(v -> result.add(v.getName()));
        else sizes.selectList(Wrappers.lambdaQuery(ProductItemSizeEntity.class)
                .eq(ProductItemSizeEntity::getItemId,parent).eq(ProductItemSizeEntity::getDisabledFlag,false)).forEach(v -> result.add(v.getName()));
        result.removeIf(s -> s==null || s.isBlank());
        return result;
    }

    /** 款色、尺码即使经借单引用，也不得穿透原款号范围。 */
    private boolean sourceStyleVisible(SampleDocument orderDoc) {
        return orderDoc.styleId!=null && !lookup("styleId",Set.of(orderDoc.styleId),null,false).isEmpty();
    }

    /** 按记录批量取关联标签，避免列表逐行跨模块查询。 */
    private Map<String,Map<String,String>> labels(SampleKind k, List<?> records, List<String> keys, boolean active) {
        Map<String,Map<String,String>> out=new HashMap<>();
        for (var key:keys) {
            if (!key.endsWith("Id")) continue;
            var ids=records.stream().map(v -> (Long)new BeanWrapperImpl(v).getPropertyValue(key))
                    .filter(Objects::nonNull).collect(Collectors.toSet());
            if (ids.isEmpty() || !authorized(k,key)) continue;
            var selected=lookup(key,ids,null,active);
            out.put(key,selected.stream().collect(Collectors.toMap(Option::id,Option::label)));
        }
        return out;
    }

    /** 只有本表与来源同时可见才输出主键和名称。外发遇到已选择但越权的来源整单拒发。 */
    private Map<String,Object> visible(SampleKind k, Object value, List<String> keys,
                                       Map<String,Map<String,String>> names, boolean strict) {
        var out=new LinkedHashMap<String,Object>();
        var bean=new BeanWrapperImpl(value);
        out.put("id",bean.getPropertyValue("id").toString());
        for (var key:keys) {
            if (!authorized(k,key)) continue;
            var v=bean.getPropertyValue(key);
            if (v==null) continue;
            if (key.endsWith("Id")) {
                var label=names.getOrDefault(key,Map.of()).get(v.toString());
                if (strict) require(label!=null);
                if (label==null) continue;
                out.put(key.substring(0,key.length()-2)+"Name",label);
            }
            out.put(key,v instanceof BigDecimal n ? n.stripTrailingZeros().toPlainString() : v.toString());
        }
        return out;
    }

    /** 单头展示与明细权限分离，不通过列表泄露额外行值。 */
    private List<Map<String,Object>> headers(SampleKind k, List<SampleDocument> records, boolean strict) {
        var keys=new ArrayList<>(k.headers);
        keys.addAll(List.of("number","status","createTime","updateTime"));
        if (k==quote || k==wage) keys.add("amount");
        if (k==loan) keys.add("returnDate");
        var names=labels(k,records,keys,false);
        design.fill(k.resource,records);
        return records.stream().map(doc -> {
            var out=visible(k,doc,keys,names,strict);
            out.put("version",doc.version);
            out.put("extensions",doc.extensions==null ? Map.of() : doc.extensions);
            return out;
        }).toList();
    }

    /** 历史记录允许回查停用款号，不将不可见来源或错误单据类型降级为全量查询。 */
    private void requireReference(SampleKind kind, String field, Long id) {
        require((kind.headers.contains(field) || kind.columns.contains(field)) && authorized(kind,field)
                && !lookup(field,Set.of(id),null,false).isEmpty());
    }

    /** 计件行与详情共用来源裁剪，来源撤权后不能从样品订单的筛选计数反推工资单。 */
    private Set<Long> wagesWithVisibleWork(Long orderId) {
        if (!authorized(wage,"workLineId") || !(canReadWork(progress) || canReadWork(capacity))) return Set.of();
        var linked=lines.selectList(Wrappers.lambdaQuery(SampleLine.class)
                .select(SampleLine::getDocumentId,SampleLine::getWorkLineId)
                .eq(SampleLine::getSourceId,orderId).isNotNull(SampleLine::getWorkLineId));
        var visible=new HashSet<Long>();
        for (int start=0;start<linked.size();start+=500) {
            var batch=linked.subList(start,Math.min(start+500,linked.size()));
            var work=workSources(batch.stream().map(SampleLine::getWorkLineId).collect(Collectors.toSet()));
            visible.addAll(visibleWageDocuments(batch,work,orderId));
        }
        return visible;
    }

    /** 只收录原始来源仍属于所选样品的关联工资，手工行由主查询另行匹配。 */
    static Set<Long> visibleWageDocuments(List<SampleLine> linked,Map<Long,WorkSource> work,Long orderId) {
        var visible=new HashSet<Long>();
        for (var row:linked) {
            var source=work.get(row.workLineId);
            if (source!=null && orderId.equals(source.document.sourceId)) visible.add(row.documentId);
        }
        return visible;
    }

    /** 只支持授权列检索，范围及动态筛选都在分页前执行。 */
    @Transactional(readOnly=true)
    public SampleVO.Listing page(SampleKind k, Query input) {
        require(granted(k.permission+"query"));
        var q=Wrappers.lambdaQuery(SampleDocument.class).eq(SampleDocument::getKind,k.name());
        // 先校验来源范围再计数。明细过滤采用存在性判定，避免重复行导致分页失真。
        if (input.styleId()!=null) {
            requireReference(k,"styleId",input.styleId());
            q.eq(SampleDocument::getStyleId,input.styleId());
        }
        if (input.sourceId()!=null) {
            requireReference(k,"sourceId",input.sourceId());
            if (k==wage) {
                var docs=wagesWithVisibleWork(input.sourceId());
                q.and(where -> {
                    where.exists("SELECT 1 FROM sample_line l WHERE l.document_id=sample_document.id AND l.deleted=0 "
                            + "AND l.work_line_id IS NULL AND l.source_id={0}",input.sourceId());
                    if (!docs.isEmpty()) where.or().in(SampleDocument::getId,docs);
                });
            } else q.eq(SampleDocument::getSourceId,input.sourceId());
        }
        if (input.employeeId()!=null) {
            requireReference(k,"employeeId",input.employeeId());
            if (k.columns.contains("employeeId")) q.exists("SELECT 1 FROM sample_line l WHERE l.document_id=sample_document.id AND l.deleted=0 AND l.employee_id={0}",input.employeeId());
            else q.eq(SampleDocument::getEmployeeId,input.employeeId());
        }
        if (input.keyword()!=null && !input.keyword().isBlank()) {
            require(authorized(k,"number"));
            q.like(SampleDocument::getNumber,input.keyword().strip());
        }
        if (input.status()!=null && !input.status().isBlank()) {
            require(authorized(k,"status"));
            q.eq(SampleDocument::getStatus,input.status());
        }
        if (input.extensionFilter()!=null && !input.extensionFilter().isBlank()) design.restrict(q,k.resource,input.extensionFilter());
        q.orderByDesc(SampleDocument::getCreateTime,SampleDocument::getId);
        var page=documents.selectPage(new Page<>(input.pageNum(),input.pageSize()),
                scopes.read(q,k.scope,SampleDocument::getDepartmentId,SampleDocument::getCreateBy));
        return new SampleVO.Listing(page.getTotal(),headers(k,page.getRecords(),false).stream().map(SampleVO::new).toList());
    }

    /** 只返回调用人当前可以查看的字段。 */
    @Transactional(readOnly=true)
    public Map<String,Object> detail(SampleKind k, Long id) {
        return project(k,id,false);
    }

    /** 只允许从常规记录范围中主动带入，不借用本人关联的只读范围。 */
    @Transactional(readOnly=true)
    public Map<String,Object> transferSource(SampleKind k, Long id) {
        require(k==quote ? authorized(quote,"styleId") && authorized(quote,"status")
                && (granted(quote.permission+"add") || granted(quote.permission+"update"))
                : canReadWork(k) && granted(wage.permission+"transfer") && granted(wage.permission+"query")
                && (granted(wage.permission+"add") || granted(wage.permission+"update"))
                && List.of("workLineId","sourceId","employeeId","quantity","workName").stream().allMatch(key -> authorized(wage,key)));
        return project(k,id,false,true);
    }

    /** 通知使用与详情一致的授权来源，引用失效不自动发送空值。 */
    @Transactional(readOnly=true)
    public Map<String,Object> snapshot(SampleKind k, Long id) {
        return project(k,id,true);
    }

    /** 先核对原单再取明细及子表动态值，无整组权限时不返回任何行标识。 */
    private Map<String,Object> project(SampleKind k, Long id, boolean strict) {
        return project(k,id,strict,false);
    }

    /** 转单预览剔除失效档案及已占用计件行；按同一口径验证真实来源范围。 */
    private Map<String,Object> project(SampleKind k, Long id, boolean strict,boolean transfer) {
        var doc=read(k,id,false,!strict && !transfer);
        if (transfer) check(APPROVED.equals(doc.status),"请重新选择已审核的来源");
        var result=headers(k,List.of(doc),strict).getFirst();
        if (transfer) require(result.containsKey(k==quote ? "styleId" : "sourceId"));
        // 不可见规格不能当成空规格进行跨单定价。仍允许只取其有权查看的单头费用。
        if (transfer && k==quote && !authorized(quote,"spec")) return result;
        if (authorized(k,"lines")) {
            var rows=children(id);
            if (transfer && k!=quote && !rows.isEmpty()) {
                var occupied=lines.occupied(rows.stream().map(SampleLine::getId).collect(Collectors.toSet()),0L);
                rows=rows.stream().filter(r -> !occupied.contains(r.id)).toList();
            }
            var keys=new ArrayList<>(k.columns);
            if (k==wage || k==quote) keys.add("lineAmount");
            var names=labels(k,rows,keys,transfer);
            design.fillRows(k.resource,id,"lines",rows,SampleLine::getId);
            // 已失去来源记录范围时不允许穿透单头单独读取款色与尺码。
            if (k==order && !result.containsKey("styleId") || k==loan && (!result.containsKey("sourceId")
                    || !sourceStyleVisible(read(order,doc.sourceId,false)))) {
                if (strict) require(false);
                keys.removeAll(List.of("color","size"));
            }
            boolean loanBalance=k==loan && !strict && keys.contains("color") && authorized(loan,"status")
                    && authorized(loan,"quantity") && fields.canView(order.resource,"quantity")
                    && authorized(loan,"color") && authorized(loan,"size")
                    && (APPROVED.equals(doc.status) || RETURNED.equals(doc.status));
            boolean showReturned=loanBalance && authorized(loan,"returnedQuantity");
            boolean showRemaining=loanBalance && authorized(loan,"remainingQuantity");
            var totals=(showReturned || showRemaining) && APPROVED.equals(doc.status)
                    ? returnedQuantities(id) : Map.<Long,BigDecimal>of();
            var data=new ArrayList<Map<String,Object>>();
            for (var row:rows) {
                var dataRow=visible(k,row,keys,names,strict);
                // 来源不可见时不能通过工资快照反查节点、样品和产量，手工工资不受影响。
                if (k==wage && row.workLineId!=null && !dataRow.containsKey("workLineId")) {
                    if (strict) require(false);
                    dataRow.keySet().removeAll(List.of("sourceId","sourceName","workName","quantity","lineAmount"));
                }
                if (transfer && (k==quote ? !dataRow.containsKey("materialId")
                        : !dataRow.containsKey("employeeId") || k==progress && !dataRow.containsKey("nodeId"))) continue;
                if (showReturned || showRemaining) {
                    // 上线前已整单归还的历史单没有流水，按原归还状态展示，不补造批次。
                    var returned=RETURNED.equals(doc.status) ? row.quantity : totals.getOrDefault(row.id,ZERO);
                    if (showReturned) dataRow.put("returnedQuantity",returned.stripTrailingZeros().toPlainString());
                    if (showRemaining) dataRow.put("remainingQuantity",row.quantity.subtract(returned).stripTrailingZeros().toPlainString());
                }
                dataRow.put("rowExtensions",row.rowExtensions==null ? Map.of() : row.rowExtensions);
                data.add(dataRow);
            }
            result.put("lines",data);
        }
        return result;
    }

    /** 按字段声明的实际 Java 类型转换，拒绝超精度、越界日期和未知属性。 */
    static Object parse(Class<?> type, String value, String key) {
        if (value==null || value.isBlank()) return null;
        String raw=value.strip();
        try {
            if (type==Long.class) {
                long id=Long.parseLong(raw);
                check(id>0,"关联标识无效");
                return id;
            }
            if (type==LocalDate.class) {
                var day=LocalDate.parse(raw);
                check(day.getYear()>=1000 && day.getYear()<=9999,"日期不在支持的年份内");
                return day;
            }
            if (type==BigDecimal.class) {
                check(raw.matches("[0-9]{1,18}(\\.[0-9]{1,8})?"),"数值须为非负数，最多 18 位整数和 8 位小数");
                return new BigDecimal(raw);
            }
            int max=Set.of("remark","lineRemark","issue","suggestion").contains(key)?500:120;
            check(raw.length()<=max,"文本过长，请缩短至 "+max+" 字符以内");
            return raw;
        } catch (NumberFormatException | java.time.DateTimeException e) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR,"请核对日期及关联资料");
        }
    }

    /** 仅可提交该入口的授权业务字段，计算、审计、单号和状态不接受表单覆盖。 */
    private void patch(SampleKind k,Object target,Map<String,String> fieldsToSet,boolean add) {
        var keys=target instanceof SampleDocument ? k.headers : k.columns;
        var bean=new BeanWrapperImpl(target);
        for (var entry:fieldsToSet.entrySet()) {
            var key=entry.getKey();
            require(keys.contains(key) && authorized(k,key) && fields.canEdit(k.resource+(add?"Create":""),key));
            bean.setPropertyValue(key,parse(bean.getPropertyType(key),entry.getValue(),key));
        }
    }

    /** 锁定后核验行归属。删除受整组和明细列权限共同约束，未提交行组时保持原值。 */
    private List<SampleLine> merge(SampleKind k, SampleUpdateDTO input, List<SampleLine> stored, boolean add) {
        if (input.getLines()==null) {
            check(!add,"请填写单据明细");
            return stored;
        }
        require(authorized(k,"lines") && fields.canEdit(k.resource+(add?"Create":""),"lines"));
        var existing=stored.stream().collect(Collectors.toMap(SampleLine::getId,v -> v));
        List<SampleLine> result=new ArrayList<>();
        for (var item:input.getLines()) {
            var row=item.getId()==null ? new SampleLine() : existing.remove(item.getId());
            check(row!=null,"明细行重复或不属于当前单据");
            var previousWork=row.workLineId;
            patch(k,row,item.getValues(),add);
            if (!Objects.equals(previousWork,row.workLineId)) {
                require(k==wage && granted(wage.permission+"transfer"));
                check(previousWork==null,"变更计件来源请先移除原行，再重新带入");
            }
            row.seq=result.size()+1;
            row.rowExtensions=item.getRowExtensions();
            result.add(row);
        }
        if (!existing.isEmpty()) {
            var removedWork=existing.values().stream().map(SampleLine::getWorkLineId).filter(Objects::nonNull).collect(Collectors.toSet());
            boolean linked=!removedWork.isEmpty();
            require(!linked || granted(wage.permission+"transfer") && workSources(removedWork).size()==removedWork.size());
            require(k.columns.stream().filter(key -> linked || !key.equals("workLineId"))
                    .allMatch(key -> authorized(k,key) && fields.canEdit(k.resource,key)));
        }
        return result;
    }

    /** 非空、来源权限和来源状态在保存和审核时都要重新校验。 */
    private void validate(SampleKind k, SampleDocument doc, List<SampleLine> rows) {
        check(!rows.isEmpty(),"请至少保留一条明细");
        var head=labels(k,List.of(doc),k.headers,true);
        var items=labels(k,rows,k.columns,true);
        for (var key:k.headers) {
            var value=new BeanWrapperImpl(doc).getPropertyValue(key);
            check(value!=null || !k.required.contains(key),"请补齐单据必填项");
            if (key.endsWith("Id") && value!=null) require(head.getOrDefault(key,Map.of()).containsKey(value.toString()));
        }
        for (var row:rows) {
            var bean=new BeanWrapperImpl(row);
            for (var key:k.columns) {
                var value=bean.getPropertyValue(key);
                check(value!=null || !k.required.contains(key),"请补齐第 "+row.seq+" 行必填项");
                if (key.endsWith("Id") && value!=null) require(items.getOrDefault(key,Map.of()).containsKey(value.toString()));
            }
        }
        if (k==order) {
            var allowedColors=variants(k,"color",doc.styleId);
            var allowedSizes=variants(k,"size",doc.styleId);
            for (var row:rows) check(allowedColors.contains(row.color) && allowedSizes.contains(row.size),"款色或尺码与款号不匹配");
        }
        if (k==loan) {
            require(authorized(k,"color") && authorized(k,"size") && fields.canView(order.resource,"quantity"));
            require(sourceStyleVisible(read(order,doc.sourceId,false)));
            checkLoan(children(doc.sourceId),lines.outstanding(doc.sourceId,doc.id==null?0:doc.id),rows);
        }
        if (k==wage) validateWork(doc,rows);
        calculate(k,doc,rows);
    }

    /** 合并重复款色尺码后统一扣减，来源锁覆盖查占用和写入之间的窗口。 */
    static void checkLoan(List<SampleLine> source,List<SampleLine> outstanding,List<SampleLine> request) {
        Map<List<String>,BigDecimal> left=new HashMap<>();
        for (var row:source) left.merge(List.of(row.color,row.size),row.quantity,BigDecimal::add);
        for (var row:outstanding) left.merge(List.of(row.color,row.size),row.quantity.negate(),BigDecimal::add);
        for (var row:request) {
            var available=left.merge(List.of(row.color,row.size),row.quantity.negate(),BigDecimal::add);
            check(available.signum()>=0,"借样款色尺码不存在或已超可借数量");
        }
    }

    /** 统一八位小数计费，禁止不合法的件数、日期和百分比。 */
    static void calculate(SampleKind k,SampleDocument doc,List<SampleLine> rows) {
        if (doc.dueDate!=null) check(!doc.dueDate.isBefore(doc.date),"到期日不能早于单据日期");
        if (k==review) check(Set.of("通过","返修","不通过").contains(doc.result),"请选择有效评审结论");
        BigDecimal sum=ZERO;
        for (var row:rows) {
            if (row.quantity!=null) {
                check(row.quantity.signum()>0,"数量必须大于零");
                if (k!=quote) check(row.quantity.stripTrailingZeros().scale()<=0,"件数须为整数");
            }
            if (k==schedule) check(!row.endDate.isBefore(row.startDate),"结束日期不能早于开始日期");
            if (k==progress) check(row.progress.compareTo(BigDecimal.valueOf(100))<=0,"进度不能超过 100%");
            if (k==capacity) check(row.hours.signum()>0 && row.hours.compareTo(BigDecimal.valueOf(24))<=0,"工时应大于零且不超过 24 小时");
            if (k==quote || k==wage) {
                row.lineAmount=amount(row.quantity.multiply(row.price));
                sum=sum.add(row.lineAmount);
            }
        }
        if (k==wage) doc.amount=amount(sum);
        if (k==quote) {
            var cost=sum.add(Objects.requireNonNullElse(doc.laborCost,ZERO)).add(Objects.requireNonNullElse(doc.otherCost,ZERO));
            doc.amount=amount(cost.multiply(BigDecimal.ONE.add(Objects.requireNonNullElse(doc.profitRate,ZERO).movePointLeft(2))));
        }
    }

    /** 计算值入库前检查整数边界，防止数据库隐式截断。 */
    private static BigDecimal amount(BigDecimal raw) {
        var result=raw.setScale(8,RoundingMode.HALF_UP);
        check(result.precision()<=26,"计算金额超过支持范围");
        return result;
    }

    /** 来源锁严格按主键顺序取得，防止多来源工资单与撤销相互穿插。 */
    private void lockSources(SampleDocument doc,List<SampleLine> rows) {
        // 先锁进度/产能，再锁样品订单，与来源审核时的加锁顺序一致。
        var workIds=rows.stream().map(SampleLine::getWorkLineId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (!workIds.isEmpty()) {
            var sources=workSources(workIds);
            require(sources.size()==workIds.size());
            sources.values().stream().map(source -> source.document().id).distinct().sorted()
                    .forEach(id -> require(documents.lockWork(id)!=null));
        }
        var ids=new TreeSet<Long>();
        if (doc.sourceId!=null) ids.add(doc.sourceId);
        for (var row:rows) if (row.sourceId!=null) ids.add(row.sourceId);
        for (var id:ids) require(documents.lock(id)!=null);
        // 与删除入口的排他锁互斥，避免来源校验后到写入前档案被移除。
        if (doc.styleId!=null) require(documents.lockStyle(doc.styleId)!=null);
        var employees=new TreeSet<Long>();
        var supplies=new TreeSet<Long>();
        if (doc.employeeId!=null) employees.add(doc.employeeId);
        for (var row:rows) {
            if (row.employeeId!=null) employees.add(row.employeeId);
            if (row.materialId!=null) supplies.add(row.materialId);
        }
        if (!employees.isEmpty()) require(documents.lockEmployees(employees).size()==employees.size());
        if (!supplies.isEmpty()) require(documents.lockMaterials(supplies).size()==supplies.size());
    }

    /** 工资来源行只在投影、锁定和核对期间使用，不直接作为响应返回。 */
    record WorkSource(SampleDocument document,SampleLine line,String workName) {
        String label() { return document.number+" · 第"+line.seq+"行"; }
    }

    /** 来源工序、员工、数量及所属样品订单都必须可见。 */
    private boolean canReadWork(SampleKind k) {
        return (k==progress || k==capacity) && granted(k.permission+"query")
                && List.of("number","status","sourceId","employeeId","quantity").stream().allMatch(key -> authorized(k,key))
                && (k!=progress || authorized(k,"nodeId"));
    }

    /** 同时按来源单、样品订单和员工的常规记录范围批量裁剪。 */
    private Map<Long,WorkSource> workSources(Set<Long> ids) {
        if (ids.isEmpty() || !authorized(wage,"workLineId")) return Map.of();
        var candidates=lines.selectList(Wrappers.lambdaQuery(SampleLine.class).in(SampleLine::getId,ids));
        if (candidates.isEmpty()) return Map.of();
        var documentIds=candidates.stream().map(SampleLine::getDocumentId).collect(Collectors.toSet());
        var docs=new HashMap<Long,SampleDocument>();
        for (var k:List.of(progress,capacity)) {
            if (!canReadWork(k)) continue;
            var q=Wrappers.lambdaQuery(SampleDocument.class).eq(SampleDocument::getKind,k.name())
                    .eq(SampleDocument::getStatus,APPROVED).in(SampleDocument::getId,documentIds);
            var visible=documents.selectList(scopes.query(q,k.scope,SampleDocument::getDepartmentId));
            var orders=labels(k,visible,List.of("sourceId"),false).getOrDefault("sourceId",Map.of());
            for (var source:visible) if (orders.containsKey(String.valueOf(source.sourceId))) docs.put(source.id,source);
        }
        candidates=candidates.stream().filter(row -> docs.containsKey(row.documentId)).toList();
        var people=lookup("employeeId",candidates.stream().map(SampleLine::getEmployeeId).filter(Objects::nonNull).collect(Collectors.toSet()),null,false)
                .stream().map(Option::id).collect(Collectors.toSet());
        var nodes=lookup("nodeId",candidates.stream().map(SampleLine::getNodeId).filter(Objects::nonNull).collect(Collectors.toSet()),null,false)
                .stream().collect(Collectors.toMap(Option::id,Option::label));
        var result=new HashMap<Long,WorkSource>();
        for (var row:candidates) {
            if (!people.contains(String.valueOf(row.employeeId))) continue;
            var source=docs.get(row.documentId);
            String work=progress.name().equals(source.kind) ? nodes.get(String.valueOf(row.nodeId)) : "产能登记";
            if (work!=null) result.put(row.id,new WorkSource(source,row,work));
        }
        return result;
    }

    /** 计件单价由用户独立核准，锁定来源后逐行校验已审数据和跨单占用。 */
    private void validateWork(SampleDocument doc,List<SampleLine> rows) {
        var ids=rows.stream().map(SampleLine::getWorkLineId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) return;
        require(List.of("workLineId","sourceId","employeeId","quantity","workName").stream().allMatch(key -> authorized(wage,key)));
        checkWork(doc,rows,workSources(ids),lines.occupied(ids,doc.id==null?0L:doc.id));
    }

    /** 不允许将同一进度行或产能行记给其他人、跨订单拆分或重复记账。 */
    static void checkWork(SampleDocument doc,List<SampleLine> rows,Map<Long,WorkSource> sources,Set<Long> occupied) {
        var used=new HashSet<>(occupied);
        for (var row:rows) {
            if (row.workLineId==null) continue;
            var source=sources.get(row.workLineId);
            require(source!=null);
            check(used.add(row.workLineId),"计件来源已被占用或在本单重复，请重新选择");
            check(Objects.equals(doc.employeeId,source.line.employeeId) && Objects.equals(row.sourceId,source.document.sourceId)
                    && source.line.quantity.compareTo(row.quantity)==0 && Objects.equals(row.workName,source.workName),
                    "计件员工、样品订单、工作内容和数量须与来源一致");
            row.activeWorkLineId=row.workLineId;
        }
    }

    /** 同一单头使用原状态与版本条件，二次核验操作范围。 */
    private void persist(SampleKind k,SampleDocument doc,String previous) {
        RequestUtil.verifyCurrentSession();
        if (previous==null) {
            check(documents.insert(doc)==1,"创建失败，请刷新重试");
            return;
        }
        var q=Wrappers.lambdaUpdate(SampleDocument.class).eq(SampleDocument::getId,doc.id)
                .eq(SampleDocument::getKind,k.name()).eq(SampleDocument::getStatus,previous);
        check(documents.update(doc,scopes.update(q,k.scope,SampleDocument::getDepartmentId,SampleDocument::getCreateBy))==1,
                "单据状态、版本或授权已变更，请刷新重试");
    }

    /** 合并后保存原行，新增行先由数据库主键生成器分配键，再把动态值按实际键写入。 */
    private void persistLines(SampleKind k,SampleDocument doc,List<SampleLine> stored,List<SampleLine> rows,boolean add) {
        var oldKeys=rows.stream().map(SampleLine::getId).toList();
        var removed=stored.stream().map(SampleLine::getId).filter(id -> !oldKeys.contains(id)).toList();
        if (k==wage && !removed.isEmpty()) lines.releaseWork(doc.id);
        if (!removed.isEmpty()) check(lines.deleteByIds(removed)==removed.size(),"删除明细时版本已变化");
        for (var row:rows) {
            row.documentId=doc.id;
            if (row.id==null) {
                row.version=0;
                row.deleted=false;
                check(lines.insert(row)==1,"新建明细失败");
            } else check(lines.updateById(row)==1,"明细已变化，请刷新");
        }
        design.saveRows(k.resource,doc.id,"lines",rows,oldKeys,rows.stream().map(SampleLine::getId).toList(),add);
    }

    /** 新建时按本人所在部门确定初始范围，禁止在不可见部门下建单。 */
    private SampleDocument init(SampleKind k) {
        var doc=new SampleDocument();
        doc.departmentId=RequestUtil.getRequestUser().getDepartmentId();
        check(doc.departmentId!=null,"请先配置建档部门");
        var scope=resolver.resolve(k.scope);
        require(!"NONE".equals(scope.kind().name()) &&
                (!"DEPARTMENTS".equals(scope.kind().name()) || scope.departmentIds().contains(doc.departmentId)));
        doc.kind=k.name();
        doc.status=DRAFT;
        doc.version=0;
        doc.deleted=false;
        return doc;
    }

    /** 草稿保存。单据头、明细、扩展列与来源占用在同一事务内更新。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public String save(SampleKind k,SampleUpdateDTO input,boolean add) {
        require(granted(k.permission+"query") && granted(k.permission+(add?"add":"update")) && authorized(k,"status"));
        check(add ? input.getId()==null && input.getVersion()==null : input.getId()!=null && input.getVersion()!=null,
                "请核对单据标识和版本");
        var previous=add ? null : read(k,input.getId(),true);
        var doc=add ? init(k) : new SampleDocument();
        if (!add) {
            check(DRAFT.equals(previous.status) && Objects.equals(previous.version,input.getVersion()),"只允许修改当前版本的草稿");
            BeanUtils.copyProperties(previous,doc);
        }
        patch(k,doc,input.getValues(),add);
        var stored=add ? List.<SampleLine>of() : children(doc.id);
        var rows=merge(k,input,stored,add);
        lockSources(doc,rows);
        validate(k,doc,rows);
        design.validateRequired(k.resource,doc,previous);
        if (add) doc.number=numbers.generateOrderNo(k.number);
        persist(k,doc,add?null:DRAFT);
        if (input.getLines()!=null) persistLines(k,doc,stored,rows,add);
        design.save(k.resource,doc.id,input.getExtensions(),add);
        log.info("{} - 保存草稿, id: {}",k.title,doc.id);
        return doc.id.toString();
    }

    /** 查询已授权借单各原行已还数量。 */
    private Map<Long,BigDecimal> returnedQuantities(Long id) {
        return lines.returned(id).stream().collect(Collectors.toMap(SampleLine::getId,SampleLine::getQuantity));
    }

    /** 两种归还动作与历史查询均核对借单、样品订单和款号字段，整单归还无需分次登记的新增权。 */
    private void requireReturnSourceFields() {
        require(authorized(loan,"status") && authorized(loan,"quantity") && fields.canView(order.resource,"quantity")
                && authorized(loan,"color") && authorized(loan,"size"));
    }

    /** 按借单读取历史，人员关联的只读范围不用于归还写入。 */
    @Transactional(readOnly=true)
    public SampleReturnVO.History returnHistory(Long id,int pageNum,int pageSize) {
        require(granted(loan.permission+"returnHistory") && authorized(loan,"returnDate") && authorized(loan,"returnQuantity"));
        requireReturnSourceFields();
        check(pageNum>=1 && pageNum<=1000000 && pageSize>=1 && pageSize<=500,"请核对归还记录页码和每页条数");
        var doc=read(loan,id,false,true);
        require(sourceStyleVisible(read(order,doc.sourceId,false)));
        var page=lines.returnHistory(new Page<>(pageNum,pageSize),id);
        return new SampleReturnVO.History(page.getTotal(),page.getRecords());
    }

    /** 分次登记仅新增流水，已归还明细不可直接修改；整批通过后按原范围更新借单版本。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public String recordReturn(Long id,SampleReturnDTO input) {
        require(granted(loan.permission+"partialReturn") && fields.canEdit(loan.resource+"Create","returnQuantity")
                && authorized(loan,"remainingQuantity") && authorized(loan,"returnQuantity"));
        var doc=read(loan,id,true);
        check(input.lines()!=null && !input.lines().isEmpty(),"请填写本次归还件数");
        check(Objects.equals(doc.version,input.version()),"单据版本已更新，请刷新");
        check(APPROVED.equals(doc.status),"仅已审核借单允许归还");
        applyReturn(doc,input.lines());
        persist(loan,doc,APPROVED);
        log.info("样衣借还 - 分次归还, id: {}, 行数: {}",doc.id,input.lines().size());
        return doc.id.toString();
    }

    /** 归还与借出使用同一来源锁，原整单操作只归还剩余量。 */
    private void applyReturn(SampleDocument doc,List<SampleReturnDTO.Item> request) {
        requireReturnSourceFields();
        var source=read(order,doc.sourceId,true);
        require(sourceStyleVisible(source));
        check(APPROVED.equals(source.status),"来源样品订单须已审核");
        var batch=SampleReturns.allocate(children(doc.id),returnedQuantities(doc.id),request);
        var entries=batch.quantities().entrySet().stream()
                .map(e->new SampleReturnEntry(IdWorker.getId(),e.getKey(),e.getValue())).toList();
        var time=DateUtil.now().withNano(0);
        check(lines.recordReturns(doc.id,doc.version,entries,RequestUtil.getRequestUserId(),time)==entries.size(),
                "归还登记失败，请刷新重试");
        if (batch.complete()) {
            doc.status=RETURNED;
            doc.returnDate=time.toLocalDate();
        }
    }

    /** 审核与归还不接受夹带表单。审核时复核来源资格和借出额度，撤销来源须先处理引用单据。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public String transition(SampleKind k,String action,SampleUpdateDTO.Transition input) {
        require(k.transitions().contains(action) && granted(k.permission+action) && authorized(k,"status"));
        var doc=read(k,input.id(),true);
        check(Objects.equals(doc.version,input.version()),"单据版本已更新，请刷新");
        String previous=doc.status;
        switch (action) {
            case "approve" -> {
                check(DRAFT.equals(previous),"仅草稿可审核");
                if (k==wage) require(authorized(k,"amount"));
                var rows=children(doc.id);
                lockSources(doc,rows);
                validate(k,doc,rows);
                doc.status=APPROVED;
            }
            case "void" -> {
                check(DRAFT.equals(previous) || APPROVED.equals(previous) && k!=loan,"单据无法作废，已借出须办理归还");
                if (k==order) check(!documents.referenced(doc.id),"样品订单已被其他单据使用");
                if (k==progress || k==capacity) check(!lines.usedInWage(doc.id),"该来源仍有计件工资占用，请先移除或作废相关工资");
                if (k==wage) {
                    var work=children(doc.id).stream().map(SampleLine::getWorkLineId).filter(Objects::nonNull).collect(Collectors.toSet());
                    if (!work.isEmpty()) {
                        require(workSources(work).size()==work.size());
                        lines.releaseWork(doc.id);
                    }
                }
                doc.status=VOID;
            }
            case "return" -> {
                check(k==loan && APPROVED.equals(previous),"仅已审核借单允许归还");
                applyReturn(doc,null);
            }
            default -> check(false,"未知单据操作");
        }
        persist(k,doc,previous);
        log.info("{} - {}, id: {}",k.title,action,doc.id);
        return doc.id.toString();
    }
}
