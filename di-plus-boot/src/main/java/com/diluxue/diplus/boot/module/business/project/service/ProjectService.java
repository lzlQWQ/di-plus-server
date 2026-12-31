package com.diluxue.diplus.boot.module.business.project.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.util.*;
import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.context.*;
import com.diluxue.diplus.base.module.support.audit.event.*;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.domain.entity.DataChangeLogEntity;
import com.diluxue.diplus.base.module.support.datachangelog.service.DataChangeLogService;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import com.diluxue.diplus.boot.module.business.customer.service.CustomerArchiveService;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemService;
import com.diluxue.diplus.boot.module.business.project.dao.*;
import com.diluxue.diplus.boot.module.business.project.domain.dto.*;
import com.diluxue.diplus.boot.module.business.project.domain.entity.*;
import com.diluxue.diplus.boot.module.business.project.domain.entity.ProjectEntity.DepositReturn;
import com.diluxue.diplus.boot.module.business.project.domain.vo.*;
import com.diluxue.diplus.boot.module.business.project.service.ProjectKind.Stage;
import com.diluxue.diplus.boot.module.business.quality.workshop.dao.WorkshopDao;
import com.diluxue.diplus.boot.module.business.sample.dao.SampleDocumentDao;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleUpdateDTO;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleDocument;
import com.diluxue.diplus.boot.module.business.sample.service.SampleService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.*;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
import static com.diluxue.diplus.boot.module.business.project.service.ProjectKind.Stage.*;

/** 设计师任务和投标项目。各入口独立授权，持有原单锁时才允许分发或撤回全部关联单。
 * @author DiPlus
 * @since 2026/12/29
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class ProjectService implements PageRecords.ReferenceSource {
    private final ProjectDao projects;
    private final ProjectLineDao lines;
    private final WorkshopDao workshop;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final FieldAccess fields;
    private final PageDesignService design;
    private final SampleDocumentDao documents;
    private final SampleService samples;
    private final ProductItemDao styles;
    private final ProductItemService products;
    private final MaterialItemDao materials;
    private final UserDao users;
    private final CustomerArchiveService customers;
    private final BizNoUtil numbers;
    private final AuditEventPublisher publisher;
    private final DataChangeLogService logs;
    private final FileService files;

    /** 权限不足时不透露是否存在目标。 */
    private static void require(boolean valid) {
        if (!valid) {
            log.error("研发项目 - 拒绝访问, userId: {}",RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.NO_PERMISSION,"请核对操作权限、资料范围和字段权限");
        }
    }

    /** 业务拒绝抛出异常，保证同一项目的多张草稿整体回滚。 */
    private static void check(boolean valid,String message) {
        if (!valid) {
            log.error("研发项目 - 校验未通过, 原因: {}",message);
            throw new BusinessException(UserErrorCode.PARAM_ERROR,message);
        }
    }

    /** 复用登录人和开放网关代办的当前权限。 */
    private static boolean granted(String key) {
        var user=RequestUtil.getRequestUser();
        var auth=RequestUtil.getUserPermission();
        return user!=null && Boolean.TRUE.equals(user.getAdministratorFlag()) ||
                auth!=null && auth.getPermissionList()!=null && auth.getPermissionList().contains(key);
    }

    /** 审核和编辑均须看得见单据状态。 */
    private void authorize(ProjectKind kind,String action) {
        require(granted(kind.permission+"query") && granted(kind.permission+action) && view(kind,"status"));
    }

    /** 入口本身的可见性，金额还须可见构成列。 */
    private boolean view(ProjectKind k,String key) {
        return fields.canView(k.resource,key) && (!key.equals("amount") ||
                fields.canView(k.resource,"quantity") && fields.canView(k.resource,"bidPrice"));
    }

    /** 新增填写与修改分别判定，均须可见。 */
    private boolean editable(ProjectKind kind,boolean add,String key) {
        return view(kind,key) && fields.canEdit(kind.resource+(add?"Create":""),key);
    }

    /** 按入口、主键、数据权限一次性约束。 */
    private ProjectEntity read(ProjectKind k,Long id) {
        require(granted(k.permission+"query"));
        var query=Wrappers.lambdaQuery(ProjectEntity.class).eq(ProjectEntity::getKind,k.name()).eq(ProjectEntity::getId,id);
        var doc=projects.selectOne(scopes.query(query,k.scope,ProjectEntity::getDepartmentId));
        require(doc!=null);
        return doc;
    }

    /** 先验证单头范围 -> 取锁 -> 复查原版本并载入明细。 */
    private ProjectEntity locked(ProjectKind k,Long id,Integer version) {
        read(k,id);
        require(projects.lock(id)!=null);
        var doc=read(k,id);
        check(doc.version.equals(version),"项目已更新，请刷新后操作");
        doc.lines=children(id);
        return doc;
    }

    /** 只接受已校验范围的主键，保持原物理顺序。 */
    private List<ProjectLineEntity> children(Long id) {
        return lines.selectList(Wrappers.lambdaQuery(ProjectLineEntity.class)
                .eq(ProjectLineEntity::getDocumentId,id).orderByAsc(ProjectLineEntity::getSeq,ProjectLineEntity::getId));
    }

    /** 先核验物料所属类别的查询入口，再核验编码及名称，任一失权均不返回该类名称。 */
    private boolean materialLabelsAllowed(MaterialArchive type) {
        // 面料和辅料独立授权，不能交叉代替。
        return granted(type.permission+"query") && fields.canView(type.resource,"code") && fields.canView(type.resource,"name");
    }

    /**
     * 核验来源查询及名称字段 -> 按来源常规范围批量取值 -> 应用关联路由完成后复核显示权限。
     * @param key 当前来源字段
     * @param ids 本次关联的真实主键
     * @param active 写入时要求在用，历史回显可包含停用名称
     * @return 仍获授权的名称，面辅料依各自入口独立裁剪
     * @throws BusinessException 来源类型错误或写入时任一关联不可用
     */
    private Map<Long,String> labels(String key,Set<Long> ids,boolean active) {
        // 空集合禁止无条件读取档案。
        Map<Long,String> result=new HashMap<>();
        if (ids.isEmpty()) return result;
        switch (key) {
            case "customerId" -> {
                if (!granted("customer:archive:query") || !fields.canView("customer","name")) break;
                RequestUtil.requireOpenRoute("GET /openapi/customer/{id}");
                customers.lambdaQuery().select(CustomerArchiveEntity::getId,CustomerArchiveEntity::getName)
                        .in(CustomerArchiveEntity::getId,ids).eq(active,CustomerArchiveEntity::getStatus,1)
                        .list().forEach(c -> result.put(c.getId(),c.getName()));
            }
            case "employeeId" -> {
                if (!granted("system:user:query") || !fields.canView("systemUser","realName")) break;
                var q=Wrappers.lambdaQuery(UserEntity.class).select(UserEntity::getId,UserEntity::getRealName)
                        .in(UserEntity::getId,ids).eq(active,UserEntity::getDisabledFlag,false).eq(UserEntity::getDeleted,0)
                        .notLikeRight(UserEntity::getUserUid,"open:").isNotNull(UserEntity::getRealName).ne(UserEntity::getRealName,"");
                users.selectList(scopes.query(q,DataScopeTypeEnum.USER,UserEntity::getDepartmentId,UserEntity::getId))
                        .forEach(u -> result.put(u.getId(),u.getRealName()));
            }
            case "styleId" -> {
                if (!granted("product:item:query") || !fields.canView("productItem","name") || !fields.canView("productItem","code")) break;
                RequestUtil.requireOpenRoute("GET /openapi/product/item/{id}");
                var q=Wrappers.lambdaQuery(ProductItemEntity.class).select(ProductItemEntity::getId,ProductItemEntity::getName,ProductItemEntity::getCode)
                        .in(ProductItemEntity::getId,ids).isNull(ProductItemEntity::getOwnerSetId).eq(active,ProductItemEntity::getDisabledFlag,false);
                styles.selectList(scopes.query(q,DataScopeTypeEnum.PRODUCT_ITEM,ProductItemEntity::getDepartmentId))
                        .forEach(i -> result.put(i.getId(),i.getCode()+" · "+i.getName()));
            }
            case "materialId" -> {
                // 各类别最多查询一次，保留可信类别以便在全部实际命中的路由生效后复核。
                var batches = new EnumMap<MaterialArchive, List<MaterialItemEntity>>(MaterialArchive.class);
                for (var type:MaterialArchive.values()) {
                    // 无权类别不读取，其他类别仍可独立命中。
                    if (!materialLabelsAllowed(type)) continue;
                    // 只取已选主键所属类别的编码和名称。
                    var q=Wrappers.lambdaQuery(MaterialItemEntity.class)
                            .select(MaterialItemEntity::getId,MaterialItemEntity::getCode,MaterialItemEntity::getName)
                            .in(MaterialItemEntity::getId,ids).eq(MaterialItemEntity::getAccessoryFlag,type.accessory())
                            .eq(active,MaterialItemEntity::getDisabledFlag,false);
                    // 按原物料记录范围求交，未命中的类别不额外要求开放路由。
                    var selected=materials.selectList(scopes.query(q,type.scope,MaterialItemEntity::getDepartmentId));
                    if (selected.isEmpty()) continue;
                    // 后一条物料接口也可能收回前一类别字段，不能在此处提前拼接名称。
                    RequestUtil.requireOpenRoute(type.accessory()
                            ? "GET /openapi/material/accessory/{id}" : "GET /openapi/material/item/{id}");
                    // 仅在本次调用栈中保留已授权批次。
                    batches.put(type, selected);
                }
                // 每类按最终权限复核一次，避免逐行查询或回显已失权的编码和名称。
                batches.forEach((type, batch) -> {
                    if (materialLabelsAllowed(type)) batch.forEach(m -> result.put(m.getId(),m.getCode()+" · "+m.getName()));
                });
            }
            default -> check(false,"未知来源类型");
        }
        if (active) require(result.keySet().containsAll(ids));
        return result;
    }

    /** 从文件服务读取有效附件，禁止提交外部 URL 或绑定无权使用的其他用户文件。 */
    private Map<String,Object> file(Long id,boolean binding) {
        if (id==null) return Map.of();
        if (binding) require(granted("support:file:upload"));
        return attachments(List.of(id)).getOrDefault(id,Map.of());
    }

    /** 按当前授权一次读取所有凭据文件，不向无权限者返回文件主键。 */
    private Map<Long,Map<String,Object>> attachments(List<Long> ids) {
        Map<Long,Map<String,Object>> result=new HashMap<>();
        if (ids.isEmpty()) return result;
        for (var f:files.getFileListByIds(ids)) {
            if (!FileFolderTypeEnum.COMMON.equalsValue(f.getFolderType()) || !ids.contains(f.getId())) continue;
            if (!granted("support:file:query") && !Objects.equals(f.getCreateBy(),RequestUtil.getRequestUserId())) continue;
            var dto=new LinkedHashMap<String,Object>();
            dto.put("id",f.getId().toString());
            dto.put("fileName",f.getFileName());
            dto.put("fileUrl",f.getFileUrl());
            dto.put("fileType",f.getFileType());
            result.put(f.getId(),dto);
        }
        return result;
    }

    /** 仅按可见列添加查询和排序，扩展字段也在数据库分页前生效。 */
    private LambdaQueryWrapper<ProjectEntity> query(ProjectKind k,ProjectQueryDTO input) {
        require(granted(k.permission+"query"));
        var q=Wrappers.lambdaQuery(ProjectEntity.class).eq(ProjectEntity::getKind,k.name());
        if (input.getName()!=null && !input.getName().isBlank()) {
            require(view(k,"name"));
            q.like(ProjectEntity::getName,input.getName().strip());
        }
        if (input.getStatus()!=null && !input.getStatus().isBlank()) {
            require(view(k,"status"));
            q.eq(ProjectEntity::getStatus,input.getStatus());
        }
        PageUtil.validateHeaders(input);
        if (input.getHeaderFilters()!=null) input.getHeaderFilters().forEach(f -> require(view(k,f.getField())));
        if (input.getHeaderSort()!=null) require(view(k,input.getHeaderSort().getField()));
        Map<String,SFunction<ProjectEntity,?>> columns=Map.of("number",ProjectEntity::getNumber,"name",ProjectEntity::getName,
                "remark",ProjectEntity::getRemark,"dueDate",ProjectEntity::getDueDate,"updateTime",ProjectEntity::getUpdateTime,
                "createTime",ProjectEntity::getCreateTime);
        // CASE 仅由固定枚举生成，筛选值交由 PageUtil 绑定。
        var status=Arrays.stream(Stage.values()).map(v -> " WHEN '"+v.name()+"' THEN '"+v.label+"'")
                .collect(Collectors.joining("","(CASE order_project.status"," END)"));
        PageUtil.applyHeaders(input,q,columns,Map.of("status",status));
        if (input.getExtensionFilter()!=null && !input.getExtensionFilter().isBlank()) design.restrict(q,k.resource,input.getExtensionFilter());
        return q.orderByDesc(ProjectEntity::getCreateTime,ProjectEntity::getId);
    }

    /** 投影单头，关联键仅在详情内按来源权限回显。 */
    private ProjectVO header(ProjectKind k,ProjectEntity doc) {
        Map<String,Object> result=new LinkedHashMap<>();
        result.put("id",doc.id.toString());
        result.put("version",doc.version);
        var bean=new BeanWrapperImpl(doc);
        for (var field:List.of("number","name","dueDate","status","remark","createTime","updateTime","opinion","passed")) {
            if (view(k,field)) result.put(field,bean.getPropertyValue(field));
        }
        result.put("extensions",doc.extensions);
        return new ProjectVO(result);
    }


    /** 返回分页和批量授权扩展值。 */
    @Transactional(readOnly=true)
    public PageResult<ProjectVO> page(ProjectKind k,ProjectQueryDTO input) {
        var page=projects.selectPage(new Page<>(input.getPageNum(),input.getPageSize()),
                scopes.read(query(k,input),k.scope,ProjectEntity::getDepartmentId,ProjectEntity::getCreateBy));
        design.fill(k.resource,page.getRecords());
        // 仅管理端分页复用详情的客户授权，两个业务入口分别判断，导出和外部应用保持原字段集合。
        var customers = RequestUtil.getInterfaceEntry() == ApiEntryEnum.ADMIN && RequestUtil.getOpenAccount() == null
                && view(k, "customerId") ? labels("customerId", page.getRecords().stream().map(ProjectEntity::getCustomerId)
                .filter(Objects::nonNull).collect(Collectors.toSet()), false) : Map.<Long, String>of();
        // 当前页客户去重后批查，按实际关联主键同步添加授权标签与定位键。
        return PageUtil.convert2PageResult(page, page.getRecords().stream().map(row -> {
            // 原项目单头及扩展字段仍按本人查看范围裁剪。
            var result = header(k, row);
            // 不回填不可见、已删除或未绑定的客户。
            reference(result.fields(), "customerId", row.customerId, customers);
            return result;
        }).toList());
    }

    /** 复用列表查询及授权 -> 校验导出上限 -> 同一快照按行组装固定列与单头动态列。 */
    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public ProjectExcelVO.Sheet export(ProjectKind k,ProjectQueryDTO input) {
        require(granted(k.permission+"export"));
        // 不沿用当前页码，额外读取一条判断是否超出业务上限。
        var records=projects.selectPage(new Page<>(1,10001,false),scopes.read(query(k,input),k.scope,
                ProjectEntity::getDepartmentId,ProjectEntity::getCreateBy)).getRecords();
        check(!records.isEmpty() && records.size()<=10000,"请调整筛选范围，导出支持 1 至 10000 条记录");
        // 只读取当前入口已授权的动态值，沿用列表的人员范围裁剪。
        design.fill(k.resource,records);
        var rows=records.stream().map(row -> {
            Object dto=k==ProjectKind.design ? new ProjectExcelVO.Design() : new ProjectExcelVO.Bid();
            var excel=new BeanWrapperImpl(dto);
            header(k,row).fields().forEach((key,value) -> {
                if (value!=null && excel.isWritableProperty(key))
                    excel.setPropertyValue(key,key.equals("status") ? Stage.valueOf(row.status).label : value.toString());
            });
            return dto;
        }).toList();
        return new ProjectExcelVO.Sheet(rows,reportColumns(design.schema(k.resource),records));
    }

    /** 仅取可见列表主列 -> 按原始行序渲染字典和人员标签，缺失值补空，明细仍走专用工作簿。 */
    static List<DynamicColumn> reportColumns(PageDesignService.Schema schema,List<ProjectEntity> records) {
        return PageWorkbook.reportColumns(schema).stream().map(column -> {
            // 即使两列重名，也用稳定的字段编码区分。
            var field=column.field();
            var values=records.stream().<Object>map(row -> PageWorkbook.reportText(column,
                    row.extensions==null ? null : row.extensions.get(field.code()))).toList();
            return new DynamicColumn(field.name()+" ["+field.code()+"]",values);
        }).toList();
    }

    /** 批量复核下游类别、范围与权限。转单后状态流转仅使用已锁定的目标。 */
    private Map<Long,SampleDocument> targets(ProjectKind k,ProjectEntity doc,boolean lock) {
        var ids=doc.lines.stream().map(ProjectLineEntity::getTargetId).filter(Objects::nonNull).distinct().sorted().toList();
        if (ids.isEmpty()) return Map.of();
        if (!granted(k.target.permission+"query") || !view(k,"targetId") ||
                !samples.authorized(k.target,"number") || !samples.authorized(k.target,"status")) {
            require(!lock);
            return Map.of();
        }
        RequestUtil.requireOpenRoute("GET /openapi/sample/"+k.target.name()+"/{id}");
        if (lock) ids.forEach(id -> require(documents.lock(id)!=null));
        var q=Wrappers.lambdaQuery(SampleDocument.class).eq(SampleDocument::getKind,k.target.name()).in(SampleDocument::getId,ids);
        var records=documents.selectList(scopes.query(q,k.target.scope,SampleDocument::getDepartmentId,SampleDocument::getCreateBy));
        if (lock) require(records.size()==doc.lines.size());
        return records.stream().collect(Collectors.toMap(SampleDocument::getId,d -> d));
    }

    /** 关联键和展示名同时裁剪，绝不以主键代替无权名称。 */
    private void reference(Map<String,Object> out,String key,Long id,Map<Long,String> labels) {
        if (id!=null && labels.containsKey(id)) {
            out.put(key,id.toString());
            out.put(key+"Label",labels.get(id));
        }
    }

    /** 已授权单头 -> 批量读取明细关联 -> 当前权限投影。 */
    @Transactional(readOnly=true)
    public ProjectVO detail(ProjectKind k,Long id) {
        var doc=read(k,id);
        design.fill(k.resource,List.of(doc));
        var vo=header(k,doc);
        if (k==ProjectKind.bid) closingDetail(doc,vo);
        if (view(k,"customerId")) reference(vo.fields(),"customerId",doc.customerId,labels("customerId",Set.of(doc.customerId),false));
        if (view(k,"employeeId")) reference(vo.fields(),"employeeId",doc.employeeId,labels("employeeId",Set.of(doc.employeeId),false));
        if (view(k,"fileId") && doc.fileId!=null) {
            var attachment=file(doc.fileId,false);
            if (!attachment.isEmpty()) {
                vo.fields().put("fileId",doc.fileId.toString());
                vo.fields().put("attachment",attachment);
            }
        }
        if (!view(k,"lines")) return vo;
        doc.lines=children(id);
        design.fillRows(k.resource,id,"lines",doc.lines,ProjectLineEntity::getId);
        boolean showPrice=k==ProjectKind.bid && doc.contractNo!=null && view(k,"orderPrice") && view(k,"passed");
        boolean showAmount=showPrice && view(k,"quantity") && view(k,"orderAmount");
        if (showAmount && view(k,"contractAmount")) vo.fields().put("contractAmount",contractTotal(doc));
        var style=view(k,"styleId") ? labels("styleId",doc.lines.stream().map(ProjectLineEntity::getStyleId)
                .filter(Objects::nonNull).collect(Collectors.toSet()),false) : Map.<Long,String>of();
        var material=k==ProjectKind.bid && view(k,"materialId") ? labels("materialId",doc.lines.stream()
                .map(ProjectLineEntity::getMaterialId).filter(Objects::nonNull).collect(Collectors.toSet()),false) : Map.<Long,String>of();
        var downstream=targets(k,doc,false);
        Map<Long,String> designers=k==ProjectKind.design && view(k,"designerId")
                ? labels("employeeId",doc.lines.stream().map(ProjectLineEntity::getDesignerId)
                .filter(Objects::nonNull).collect(Collectors.toSet()),false) : Map.of();
        var rows=new ArrayList<Map<String,Object>>();
        for (var line:doc.lines) {
            var row=new LinkedHashMap<String,Object>();
            row.put("id",line.id.toString());
            row.put("rowExtensions",line.rowExtensions);
            var bean=new BeanWrapperImpl(line);
            for (String key:k.columns) {
                if (!key.endsWith("Id") && view(k,key)) row.put(key,bean.getPropertyValue(key));
            }
            if (k==ProjectKind.design) {
                if (view(k,"series")) row.put("series",line.series);
                reference(row,"designerId",line.designerId,designers);
            }
            if (k==ProjectKind.bid && view(k,"amount")) row.put("amount",line.amount);
            if (k==ProjectKind.bid && doc.passed!=null) {
                if (view(k,"passed")) row.put("passed",won(doc,line));
                if (view(k,"opinion")) row.put("opinion",line.awardOpinion);
                if (showPrice && won(doc,line)) {
                    row.put("orderPrice",line.orderPrice);
                    if (showAmount) row.put("orderAmount",lineAmount(line));
                }
            }
            reference(row,"styleId",line.styleId,style);
            reference(row,"materialId",line.materialId,material);
            if (line.targetId!=null && downstream.containsKey(line.targetId)) {
                var target=downstream.get(line.targetId);
                if (Objects.equals(target.styleId,line.styleId) && Objects.equals(target.customerId,doc.customerId)) {
                    row.put("targetId",line.targetId.toString());
                    row.put("targetIdLabel",target.number);
                    row.put("targetStatus",target.status);
                }
            }
            rows.add(row);
        }
        vo.fields().put("lines",rows);
        return vo;
    }

    /** 原单范围与历史授权检查 -> 只读操作和时间，不输出人员或历史值。 */
    @Transactional(readOnly=true)
    public List<ProjectVO.History> history(ProjectKind k,Long id) {
        require(granted("support:dataChangeLog:query") && view(k,"status"));
        read(k,id);
        var query=Wrappers.lambdaQuery(DataChangeLogEntity.class)
                .select(DataChangeLogEntity::getOccurTime,DataChangeLogEntity::getOperation)
                .eq(DataChangeLogEntity::getBusinessType,k.audit).eq(DataChangeLogEntity::getTargetDataId,id)
                .eq(DataChangeLogEntity::getDeleted,0).orderByDesc(DataChangeLogEntity::getOccurTime,DataChangeLogEntity::getId);
        return logs.page(new Page<>(1,100,false),query).getRecords().stream()
                .map(row -> new ProjectVO.History(row.getOccurTime(),row.getOperation())).toList();
    }

    /** 先核验中标单查询权，再核验项目行和送检字段，任一失权时拒绝该来源。 */
    private boolean inspectionAllowed() {
        // 主单和物料路由的字段白名单均可能收窄此处权限。
        return granted(ProjectKind.bid.permission+"query") && List.of("number","status","lines","passed","materialId","quantity")
                .stream().allMatch(key -> view(ProjectKind.bid,key));
    }

    /**
     * 验收只按已授权的已归档中标单过滤，不暴露未中标项目。
     * 步骤一 -> 核对项目路由及主档字段 -> 步骤二 -> 依材料真实类别批量核验 -> 步骤三 -> 复核项目字段。
     * @return 可送检的项目行主键，字段或范围失权时返回空集合
     * @throws BusinessException 必需的关联接口未授权
     */
    public List<Long> visibleInspectionLineIds() {
        // 固定中标业务，排除设计任务。
        var kind=ProjectKind.bid;
        // 入口自身无权时无需调用项目接口。
        if (!inspectionAllowed()) return List.of();
        // 明细路由可能收窄任何项目字段，收窄后无权则不查询项目。
        RequestUtil.requireOpenRoute("GET /openapi/project/bid/{id}");
        if (!inspectionAllowed()) return List.of();
        // 有效主档必须已归档并中标。
        var q=Wrappers.lambdaQuery(ProjectEntity.class).select(ProjectEntity::getId)
                .eq(ProjectEntity::getKind,kind.name()).eq(ProjectEntity::getStatus,ARCHIVED.name())
                .eq(ProjectEntity::getPassed,true);
        // 只使用原业务有权主键作为行查询的父键。
        var ids=projects.selectList(scopes.query(q,kind.scope,ProjectEntity::getDepartmentId))
                .stream().map(ProjectEntity::getId).toList();
        if (ids.isEmpty()) return List.of();
        // 检验任务的可见性取原单可见行与物料档案范围的交集。
        var candidates=lines.selectList(Wrappers.lambdaQuery(ProjectLineEntity.class)
                .select(ProjectLineEntity::getId,ProjectLineEntity::getMaterialId)
                .in(ProjectLineEntity::getDocumentId,ids).isNotNull(ProjectLineEntity::getMaterialId)
                .and(w -> w.eq(ProjectLineEntity::getAwarded,true).or().isNull(ProjectLineEntity::getAwarded)));
        // 材料接口还可进一步收窄项目字段，最后仅保留两侧都可见的行。
        var visible=labels("materialId",candidates.stream().map(ProjectLineEntity::getMaterialId)
                .collect(Collectors.toSet()),false);
        if (!inspectionAllowed()) return List.of();
        return candidates.stream().filter(line -> visible.containsKey(line.materialId)).map(ProjectLineEntity::getId).toList();
    }

    /** 送检读取原行。新引入锁定请求版本，后续变更传 -1 锁定当前版本，详情只读传 null。 */
    @Transactional(propagation=Propagation.MANDATORY,rollbackFor=Exception.class)
    public ProjectLineEntity inspectionSource(Long id,Integer version,Long lineId) {
        var k=ProjectKind.bid;
        RequestUtil.requireOpenRoute("GET /openapi/project/bid/{id}");
        // 单行送检与批量可见范围沿用同一组必要字段。
        require(inspectionAllowed());
        var doc=read(k,id);
        if (version!=null) doc=locked(k,id,version==-1?doc.version:version);
        else doc.lines=children(id);
        check(ARCHIVED.name().equals(doc.status) && Boolean.TRUE.equals(doc.passed),"仅已归档的中标项目可送检");
        var selected=doc.lines.stream().filter(l -> l.id.equals(lineId)).findFirst().orElse(null);
        require(selected!=null && selected.materialId!=null && won(doc,selected));
        var allowed=labels("materialId",Set.of(selected.materialId),version!=null);
        // 最后一条物料路由不能撤回当前送检行所需的中标字段。
        require(inspectionAllowed() && allowed.containsKey(selected.materialId));
        var result=new ProjectLineEntity();
        result.id=selected.id;
        result.documentId=id;
        result.projectNumber=doc.number;
        result.materialId=selected.materialId;
        result.materialName=allowed.get(selected.materialId);
        result.quantity=selected.quantity;
        return result;
    }

    /** 明细预览限定草稿、原版本与已保存的行键，导出也要校验单头和行组。 */
    @Transactional(readOnly=true)
    public ProjectEntity workbook(ProjectKind k,Long id,String section,boolean writing) {
        require("lines".equals(section) && view(k,"lines") && granted(k.permission+(writing?"import":"export")));
        var doc=read(k,id);
        if (writing) {
            authorize(k,"update");
            require(editable(k,false,"lines"));
            check(DRAFT.name().equals(doc.status),"仅草稿可导入动态明细");
        }
        doc.lines=children(id);
        design.fillRows(k.resource,id,section,doc.lines,ProjectLineEntity::getId);
        return doc;
    }

    /** 只解析当前入口允许提交的业务值，数值越界应在发号之前失败。 */
    static Object parse(String key,String source) {
        if (source==null || source.isBlank()) return null;
        String text=source.strip();
        try {
            if (key.endsWith("Id")) {
                long id=Long.parseLong(text);
                check(id>0,"关联记录标识无效");
                return id;
            }
            if (key.equals("dueDate")) return LocalDate.parse(text);
            if (key.equals("closingRequired")) {
                check("true".equals(text) || "false".equals(text),"请明确是否要求结算");
                return Boolean.valueOf(text);
            }
            if (key.equals("depositAmount")) {
                check(text.matches("[0-9]{1,16}(\\.[0-9]{1,2})?"),"保证金最多保留两位小数，不得为负");
                return new BigDecimal(text);
            }
            if (key.equals("quantity")) {
                var value=Integer.parseInt(text);
                check(value>0 && value<=100000000,"件数须为 1 至 100000000 的整数");
                return value;
            }
            if (List.of("price","consumption","bidPrice").contains(key)) {
                check(text.matches("[0-9]{1,9}(\\.[0-9]{1,6})?"),"请填写非负数，整数至多九位、小数至多六位");
                var amount=new BigDecimal(text);
                check(amount.signum()>0 || key.equals("price"),"投标单价与单件用量须大于零");
                return amount;
            }
            int limit=switch (key) {
                case "name","itemName" -> 160;
                case "color","size" -> 100;
                default -> 500;
            };
            check(text.length()<=limit,"文字超出字段长度限制");
            return text;
        } catch (IllegalArgumentException | java.time.DateTimeException e) {
            log.error("研发项目 - 格式不正确, 字段: {}",key);
            throw new BusinessException(UserErrorCode.PARAM_ERROR,"请检查日期、件数和关联资料");
        }
    }

    /** 合并仅限入口字段，未提交的原值保持不变。 */
    private void merge(ProjectKind k,Object object,Map<String,String> patch,boolean adding) {
        var allowed=object instanceof ProjectEntity ? k.headers : k.columns;
        var bean=new BeanWrapperImpl(object);
        patch.forEach((key,value) -> {
            boolean closing=k==ProjectKind.bid && object instanceof ProjectEntity
                    && ("closingRequired".equals(key) || "depositAmount".equals(key));
            require((closing || allowed.contains(key)) && editable(k,adding,key));
            bean.setPropertyValue(key,parse(key,value));
        });
    }


    /** 校验行归属并保持原行未授权资料。删除必须同时具有整组、各业务列及动态列权限。 */
    private List<ProjectLineEntity> mergeLines(ProjectKind k,List<ProjectLineEntity> old,ProjectUpdateDTO input,boolean adding) {
        if (input.getLines()==null) {
            check(!adding,"请添加明细");
            return old;
        }
        require(editable(k,adding,"lines"));
        var existing=old.stream().collect(Collectors.toMap(ProjectLineEntity::getId,row -> row));
        List<ProjectLineEntity> result=new ArrayList<>();
        for (var patch:input.getLines()) {
            var row=patch.getId()==null ? new ProjectLineEntity() : existing.remove(patch.getId());
            check(row!=null,"明细重复或不属于本单");
            merge(k,row,patch.getValues(),adding);
            row.seq=result.size()+1;
            row.rowExtensions=patch.getRowExtensions();
            result.add(row);
        }
        if (!existing.isEmpty()) {
            require(k.columns.stream().allMatch(key -> editable(k,false,key)));
            check(existing.values().stream().noneMatch(row -> row.designerId!=null),"请先在企划分配中解除待移除款式行的设计师");
        }
        return result;
    }

    /** 核对主单、明细及当前来源状态。单头锁后按档案主键排序取锁，避免与款号删除交错。 */
    private void validate(ProjectKind k,ProjectEntity doc) {
        check(doc.name!=null && doc.customerId!=null && doc.employeeId!=null && doc.dueDate!=null,"请输入名称、客户、负责人和截止日期");
        check(doc.lines!=null && !doc.lines.isEmpty(),"至少需要一条明细");
        labels("customerId",Set.of(doc.customerId),true);
        labels("employeeId",Set.of(doc.employeeId),true);
        if (doc.fileId!=null) require(!file(doc.fileId,false).isEmpty());
        var styleIds=new TreeSet<Long>();
        var materialIds=new TreeSet<Long>();
        for (var row:doc.lines) {
            check(row.quantity!=null && row.itemName!=null,"每行请填写款名和件数");
            if (row.styleId!=null) styleIds.add(row.styleId);
            if (k==ProjectKind.bid) {
                check(row.materialId!=null && row.consumption!=null && row.price!=null && row.bidPrice!=null,
                        "每行请填写报价用料、单件用量、材料单价及投标单价");
                materialIds.add(row.materialId);
                row.amount=row.bidPrice.multiply(BigDecimal.valueOf(row.quantity));
            } else check(row.color!=null && row.size!=null,"每行请填写颜色和尺码");
        }
        if (!styleIds.isEmpty()) {
            // 锁内按当前归属及阶段重新核对每一款，不接受仅由关联查看获得的范围。
            require(projects.lockStyles(styleIds, resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM)).size() == styleIds.size());
            labels("styleId",styleIds,true);
        }
        if (!materialIds.isEmpty()) {
            require(documents.lockMaterials(materialIds).size()==materialIds.size());
            labels("materialId",materialIds,true);
        }
    }

    /** 创建校验默认部门 -> 按主档分配首个版本。 */
    private ProjectEntity init(ProjectKind kind) {
        var doc=new ProjectEntity();
        doc.kind=kind.name();
        doc.departmentId=RequestUtil.getRequestUser().getDepartmentId();
        var scope=resolver.resolve(kind.scope);
        require(doc.departmentId!=null && !"NONE".equals(scope.kind().name()) &&
                (!"DEPARTMENTS".equals(scope.kind().name()) || scope.departmentIds().contains(doc.departmentId)));
        doc.status=DRAFT.name();
        doc.version=0;
        doc.deleted=false;
        doc.lines=List.of();
        return doc;
    }

    /** 状态和范围条件加实体乐观锁，失败后终止所有下游操作。 */
    private void persist(ProjectKind k,ProjectEntity doc,String previous) {
        RequestUtil.verifyCurrentSession();
        if (previous==null) {
            doc.number=numbers.generateOrderNo(k.number);
            check(projects.insert(doc)==1,"项目创建失败");
            return;
        }
        var q=Wrappers.lambdaUpdate(ProjectEntity.class).eq(ProjectEntity::getId,doc.id)
                .eq(ProjectEntity::getKind,k.name()).eq(ProjectEntity::getStatus,previous);
        check(projects.update(doc,scopes.update(q,k.scope,ProjectEntity::getDepartmentId))==1,"版本、状态或授权已变化，请刷新核对");
    }

    /** 原行版本和单头双重约束，单头锁已覆盖明细增删。 */
    private void saveLine(ProjectLineEntity row) {
        if (row.id==null) {
            row.version=0;
            row.deleted=false;
            check(lines.insert(row)==1,"明细创建失败");
        } else {
            check(lines.update(row,Wrappers.lambdaUpdate(ProjectLineEntity.class).eq(ProjectLineEntity::getId,row.id)
                    .eq(ProjectLineEntity::getDocumentId,row.documentId))==1,"明细已变化");
        }
    }

    /** 合并授权草稿 -> 复核全部来源和必填 -> 同事务持久化业务及设计字段。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public String save(ProjectKind k,ProjectUpdateDTO input,boolean add) {
        authorize(k,add?"add":"update");
        check(add ? input.getId()==null && input.getVersion()==null : input.getId()!=null && input.getVersion()!=null,"请核对原单和版本");
        var original=add ? init(k) : locked(k,input.getId(),input.getVersion());
        check(original.status.equals(DRAFT.name()),"只能编辑草稿");
        var doc=new ProjectEntity();
        BeanUtils.copyProperties(original,doc);
        merge(k,doc,input.getValues(),add);
        if (doc.fileId!=null && !Objects.equals(doc.fileId,original.fileId)) require(!file(doc.fileId,true).isEmpty());
        doc.lines=mergeLines(k,original.lines,input,add);
        validate(k,doc);
        design.validateRequired(k.resource,doc,add?null:original);
        persist(k,doc,add?null:original.status);
        if (input.getLines()!=null) {
            var oldKeys=doc.lines.stream().map(ProjectLineEntity::getId).toList();
            var removed=original.lines.stream().map(ProjectLineEntity::getId).filter(id -> !oldKeys.contains(id)).toList();
            if (!removed.isEmpty()) check(lines.delete(Wrappers.lambdaQuery(ProjectLineEntity.class)
                    .eq(ProjectLineEntity::getDocumentId,doc.id).in(ProjectLineEntity::getId,removed))==removed.size(),"明细已变化");
            for (var row:doc.lines) {
                row.documentId=doc.id;
                saveLine(row);
            }
            design.saveRows(k.resource,doc.id,"lines",doc.lines,oldKeys,doc.lines.stream().map(ProjectLineEntity::getId).toList(),add);
        }
        design.save(k.resource,doc.id,input.getExtensions(),add);
        audit(k,doc,add?null:DRAFT.name(),add?"新增":"修改");
        return doc.id.toString();
    }

    /** 入口和前态共同决定下一个状态。归档撤销后重新登记，重新评审需要先撤销评审。 */
    static Stage next(ProjectKind k,Stage before,String action) {
        boolean task=k==ProjectKind.design;
        Stage after=switch (action) {
            case "submit" -> before==DRAFT ? PENDING : null;
            case "cancel" -> before==DRAFT ? CANCELLED : null;
            case "withdraw","reject" -> before==PENDING ? DRAFT : null;
            case "approve" -> before==PENDING ? APPROVED : null;
            case "special" -> !task && before==PENDING ? APPROVED : null;
            case "revoke" -> switch (before) {
                case APPROVED -> DRAFT;
                case REVIEWED -> task?FINISHED:null;
                case FINISHED -> task?TRANSFERRED:null;
                case AWARDED -> task?null:SUBMITTED;
                case SUBMITTED -> task?null:TRANSFERRED;
                default -> null;
            };
            case "item" -> before==APPROVED ? APPROVED : null;
            case "transfer" -> before==APPROVED ? TRANSFERRED : null;
            case "reverse" -> before==TRANSFERRED ? APPROVED : null;
            case "finish" -> task && before==TRANSFERRED ? FINISHED : null;
            case "review" -> task && before==FINISHED ? REVIEWED : null;
            case "confirm" -> !task && before==TRANSFERRED ? SUBMITTED : null;
            case "award" -> !task && before==SUBMITTED ? AWARDED : null;
            case "archive" -> !task && before==AWARDED ? ARCHIVED : null;
            case "unarchive" -> !task && before==ARCHIVED ? AWARDED : null;
            default -> null;
        };
        check(after!=null,"当前状态不允许此操作");
        return after;
    }

    /** 缺款行逐行建档，旧行保留原款号。必须在款号档案完善款色尺码后才可转样单。 */
    private void createItems(ProjectKind k,ProjectEntity doc) {
        require(granted("product:item:add") && granted("product:item:query") && view(k,"itemName")
                && editable(k,false,"styleId") && editable(k,false,"lines"));
        RequestUtil.requireOpenRoute("POST /openapi/product/item");
        fields.requireEdit("productItem","name");
        check(doc.lines.stream().anyMatch(row -> row.styleId==null),"已全部关联款号");
        for (var line:doc.lines) {
            if (line.styleId!=null) continue;
            var request=new ProductItemAddDTO();
            request.setName(line.itemName);
            line.styleId=Long.valueOf(products.create(request));
            saveLine(line);
        }
        labels("styleId",doc.lines.stream().map(ProjectLineEntity::getStyleId).collect(Collectors.toSet()),true);
    }

    /** 每个项目行只生成一张内部草稿。按下游原生接口重新校验字段、款色尺码、用料及自动单号。 */
    private void transfer(ProjectKind k,ProjectEntity doc) {
        require(granted(k.target.permission+"query") && granted(k.target.permission+"add") && view(k,"targetId")
                && view(k,"customerId") && view(k,"styleId") && samples.authorized(k.target,"number")
                && samples.authorized(k.target,"status"));
        RequestUtil.requireOpenRoute("POST /openapi/sample/"+k.target.name());
        if (k==ProjectKind.design) require(List.of("dueDate","color","size","quantity").stream().allMatch(key -> view(k,key)));
        else require(List.of("materialId","consumption","price").stream().allMatch(key -> view(k,key)));
        for (var line:doc.lines) {
            check(line.styleId!=null && line.targetId==null,"请先为每一行指定款号，且不能重复转单");
            var dto=new SampleUpdateDTO();
            dto.put("date",DateUtil.today().toString());
            dto.put("styleId",line.styleId.toString());
            dto.put("customerId",doc.customerId.toString());
            var item=new SampleUpdateDTO.Item();
            if (k==ProjectKind.design) {
                dto.put("dueDate",doc.dueDate.toString());
                dto.put("sampleType","设计打样");
                item.put("color",line.color);
                item.put("size",line.size);
                item.put("quantity",line.quantity.toString());
            } else {
                item.put("materialId",line.materialId.toString());
                item.put("quantity",line.consumption.toPlainString());
                item.put("price",line.price.toPlainString());
            }
            dto.setLines(List.of(item));
            line.targetId=Long.valueOf(samples.save(k.target,dto,true));
            saveLine(line);
        }
    }

    /** 先锁定全部原目标，逐行复核身份；主动撤销只允许草稿，整单失败时恢复绑定。 */
    private void verifyTargets(ProjectKind k,ProjectEntity doc,boolean reverse) {
        var targets=targets(k,doc,true);
        if (reverse) {
            require(granted(k.target.permission+"void"));
            RequestUtil.requireOpenRoute("POST /openapi/sample/"+k.target.name()+"/transitions/void");
        }
        for (var line:doc.lines) {
            check(line.targetId!=null && targets.containsKey(line.targetId),"目标单据缺失");
            var target=targets.get(line.targetId);
            check(Objects.equals(target.styleId,line.styleId) && Objects.equals(target.customerId,doc.customerId),"目标款号或客户已变化");
            if (reverse) {
                check(DRAFT.name().equals(target.status),"请先撤销所有目标单的审核");
                line.targetId=null;
                saveLine(line);
                samples.transition(k.target,"void",new SampleUpdateDTO.Transition(target.id,target.version));
            } else {
                check(APPROVED.name().equals(target.status),"须先审核所有目标单据");
            }
        }
    }

    /** 款式行必须一一对应，不能借调序或其他单据的行键替换分配。 */
    static void assignDesigners(List<ProjectLineEntity> rows,List<ProjectUpdateDTO.Assignment> input) {
        var assigned=new HashMap<Long,ProjectUpdateDTO.Assignment>();
        for (var item:input) {
            check(assigned.put(item.id(),item)==null,"同一款式行不能重复分配");
            check((item.designerId()==null)==(item.series()==null || item.series().isBlank()),
                    "请为每个已分配的款式行同时指定系列和设计师");
        }
        check(assigned.size()==rows.size() && rows.stream().allMatch(row -> assigned.containsKey(row.id)),
                "请按本任务的全部款式行分配");
        for (var row:rows) {
            var item=assigned.get(row.id);
            row.series=item.designerId()==null ? null : item.series().strip();
            row.designerId=item.designerId();
        }
    }

    /** 旧单可按原负责人办理。启用企划分配后，提交前每个款式行均须有有效设计师。 */
    static Set<Long> allocationUsers(List<ProjectLineEntity> rows,boolean complete) {
        var ids=rows.stream().map(ProjectLineEntity::getDesignerId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (complete && !ids.isEmpty()) {
            check(rows.stream().allMatch(row -> row.designerId!=null && row.series!=null && !row.series.isBlank()),
                    "请先在企划分配中补齐所有款式行的系列和设计师");
        }
        return ids;
    }

    /** 仅有分配授权的经办人可在草稿中分派和收回，不给设计师额外授予原单或档案权限。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public String allocateDesigners(ProjectUpdateDTO.Allocation input) {
        var k=ProjectKind.design;
        authorize(k,"allocate");
        require(editable(k,false,"lines") && editable(k,false,"designerId") && editable(k,false,"series") && view(k,"itemName"));
        var doc=locked(k,input.id(),input.version());
        check(DRAFT.name().equals(doc.status),"只能在草稿阶段调整企划分配");
        var before=allocationUsers(doc.lines,false);
        // 不可见的人员不会在详情暴露标识，也不得由当前操作者借空值悄悄解除分配。
        var visible=labels("employeeId",before,false);
        require(visible.keySet().containsAll(before));
        assignDesigners(doc.lines,input.lines());
        labels("employeeId",allocationUsers(doc.lines,false),true);
        validate(k,doc);
        persist(k,doc,doc.status);
        doc.lines.forEach(this::saveLine);
        audit(k,doc,doc.status,"企划分配");
        return doc.id.toString();
    }

    /** 结算专用字段只在项目详情呈现。退回凭据按文件权限单独过滤。 */
    private void closingDetail(ProjectEntity doc,ProjectVO vo) {
        var k=ProjectKind.bid;
        var out=vo.fields();
        if (view(k,"specialReason")) out.put("specialReason",doc.specialReason);
        if (view(k,"closingRequired")) out.put("closingRequired",doc.closingRequired);
        if (view(k,"depositAmount")) out.put("depositAmount",doc.depositAmount);
        if (view(k,"contractNo")) out.put("contractNo",doc.contractNo);
        if (view(k,"deliveryDate")) out.put("deliveryDate",doc.deliveryDate);
        if (!view(k,"depositReturns")) return;
        var entries=returns(doc);
        var proofs=view(k,"fileId") ? attachments(entries.stream().map(DepositReturn::fileId).distinct().toList()) : Map.of();
        List<Map<String,Object>> rows=new ArrayList<>();
        for (var entry:entries) {
            Map<String,Object> row=new LinkedHashMap<>();
            row.put("position",rows.size()+1);
            row.put("returnDate",entry.returnDate());
            row.put("amount",entry.amount());
            row.put("reversed",entry.reversed());
            if (proofs.containsKey(entry.fileId())) row.put("attachment",proofs.get(entry.fileId()));
            rows.add(row);
        }
        out.put("depositReturns",rows);
        if (view(k,"returnedAmount")) out.put("returnedAmount",returned(doc));
    }

    /** 兼容未登记保证金的原项目。 */
    private static List<DepositReturn> returns(ProjectEntity doc) {
        return doc.depositReturns==null ? List.of() : doc.depositReturns;
    }

    /** 只累计有效登记，不触发真实资金流。 */
    static BigDecimal returned(ProjectEntity doc) {
        return returns(doc).stream().filter(e -> !e.reversed()).map(DepositReturn::amount)
                .reduce(BigDecimal.ZERO,BigDecimal::add);
    }

    /** 每标段按合同单价乘原件数，先四舍五入到分再汇总。 */
    private static BigDecimal lineAmount(ProjectLineEntity row) {
        check(row.styleId!=null && row.orderPrice!=null && row.orderPrice.signum()>0,"请为每个中标标段核对款号及合同单价");
        return row.orderPrice.multiply(BigDecimal.valueOf(row.quantity)).setScale(2,RoundingMode.HALF_UP);
    }

    /** 金额由原单推导，不接收客户端合计。 */
    static BigDecimal contractTotal(ProjectEntity doc) {
        return doc.lines.stream().filter(row -> won(doc,row)).map(ProjectService::lineAmount)
                .reduce(BigDecimal.ZERO,BigDecimal::add);
    }

    /** 旧项目仍可沿用原归档条件，要求结算或有保证金时核对合同及未中标退款。 */
    static void validateClosing(ProjectEntity doc) {
        boolean deposit=doc.depositAmount!=null && doc.depositAmount.signum()>0;
        if (Boolean.TRUE.equals(doc.passed)) {
            if (Boolean.TRUE.equals(doc.closingRequired) || deposit || doc.contractNo!=null) {
                check(doc.contractNo!=null && doc.deliveryDate!=null && contractTotal(doc).signum()>0,"请先登记有效中标合同");
            }
        } else if (deposit) {
            check(returned(doc).compareTo(doc.depositAmount)==0,"未中标项目须先退清保证金");
        }
    }

    /** 仅允许已登记结果未归档的项目补充结算。 */
    private ProjectEntity closing(Long id,Integer version,String action) {
        var k=ProjectKind.bid;
        authorize(k,action);
        require(view(k,"passed") && view(k,"lines"));
        var doc=locked(k,id,version);
        check(AWARDED.name().equals(doc.status),"仅已登记结果、尚未归档的项目可办理结算");
        validate(k,doc);
        verifyTargets(k,doc,false);
        return doc;
    }

    /** 合同覆盖本单所有中标标段，不得提交未中标、其他项目或重复的行。 */
    static void setContract(ProjectEntity doc,ProjectUpdateDTO.Contract input) {
        var rows=doc.lines.stream().filter(line -> won(doc,line)).toList();
        check(!rows.isEmpty() && rows.size()==input.lines().size(),"合同必须包含全部且仅包含中标标段");
        Map<Long,BigDecimal> prices=new HashMap<>();
        for (var item:input.lines()) check(prices.put(item.id(),item.orderPrice())==null,"合同标段重复");
        for (var row:rows) {
            check(prices.containsKey(row.id),"合同标段与中标结果不符");
            row.orderPrice=prices.get(row.id);
        }
        check(contractTotal(doc).signum()>0,"合同合计必须大于零");
        doc.contractNo=input.contractNo().strip();
        doc.deliveryDate=input.deliveryDate();
    }

    /** 按原版本锁定项目并核实明细，主从同事务保存。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public String registerContract(ProjectUpdateDTO.Contract input) {
        var k=ProjectKind.bid;
        var doc=closing(input.id(),input.version(),"contract");
        require(view(k,"quantity") && view(k,"styleId") && editable(k,false,"contractNo")
                && editable(k,false,"deliveryDate") && editable(k,false,"orderPrice") && editable(k,false,"lines"));
        setContract(doc,input);
        persist(k,doc,doc.status);
        doc.lines.stream().filter(row -> won(doc,row)).forEach(this::saveLine);
        audit(k,doc,doc.status,"登记中标合同");
        return doc.id.toString();
    }

    /** 凭据去重和累计上限在同一项目锁内检查，已撤销记录不占额度。 */
    static void appendReturn(ProjectEntity doc,ProjectUpdateDTO.Deposit input) {
        check(doc.depositAmount!=null && returned(doc).add(input.amount()).compareTo(doc.depositAmount)<=0,
                "累计退回不得超过项目保证金");
        check(returns(doc).stream().noneMatch(entry -> !entry.reversed() && entry.fileId().equals(input.fileId())),
                "该凭据已在此项目登记");
        doc.depositReturns=new ArrayList<>(returns(doc));
        doc.depositReturns.add(new DepositReturn(input.amount(),input.returnDate().toString(),input.fileId(),false));
    }

    /** 退回是内部凭据登记，实际文件须由本系统文件服务提供。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public String addDepositReturn(ProjectUpdateDTO.Deposit input) {
        var k=ProjectKind.bid;
        var doc=closing(input.id(),input.version(),"deposit");
        require(view(k,"depositAmount") && editable(k,false,"depositReturns") && view(k,"fileId")
                && !file(input.fileId(),true).isEmpty());
        appendReturn(doc,input);
        persist(k,doc,doc.status);
        audit(k,doc,doc.status,"登记保证金退回");
        return doc.id.toString();
    }

    /** 撤销时保留原金额、日期和凭据，序号不会因撤销而移动。 */
    static void reverseReturn(ProjectEntity doc,int position) {
        check(position>0 && position<=returns(doc).size(),"未找到本项目的退回记录");
        var existing=doc.depositReturns.get(position-1);
        check(!existing.reversed(),"所选记录已撤销");
        doc.depositReturns=new ArrayList<>(doc.depositReturns);
        doc.depositReturns.set(position-1,new DepositReturn(existing.amount(),existing.returnDate(),existing.fileId(),true));
    }

    /** 与新增退回共用版本及项目锁，防止重复冲销。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public String reverseDepositReturn(ProjectUpdateDTO.Reversal input) {
        var k=ProjectKind.bid;
        var doc=closing(input.id(),input.version(),"reverseDeposit");
        require(view(k,"depositAmount") && editable(k,false,"depositReturns"));
        reverseReturn(doc,input.position());
        persist(k,doc,doc.status);
        audit(k,doc,doc.status,"撤销保证金退回");
        return doc.id.toString();
    }

    /** 旧版整单无标段结论时继承原结论，逐行登记后必须同时满足单头与行结果。 */
    static boolean won(ProjectEntity doc,ProjectLineEntity line) {
        return Boolean.TRUE.equals(doc.passed) && !Boolean.FALSE.equals(line.awarded);
    }

    /** 以原单行键核对全部标段，拒绝漏行、重号及其他项目的行。整单操作同样落实到每一行。 */
    static boolean assignAwards(List<ProjectLineEntity> rows,Boolean passed,List<ProjectUpdateDTO.AwardLine> awards) {
        check((awards==null)!=(passed==null),"整单和分标段结果只能选择一种");
        Map<Long,ProjectUpdateDTO.AwardLine> byId=new HashMap<>();
        if (awards!=null) {
            for (var award:awards) check(byId.put(award.id(),award)==null,"同一标段不能重复登记");
            check(rows.size()==byId.size() && rows.stream().allMatch(row -> byId.containsKey(row.id)),
                    "请按本项目的每一行登记结果");
        }
        for (var row:rows) {
            var result=byId.get(row.id);
            row.awarded=result==null ? passed : result.passed();
            row.awardOpinion=result==null || result.opinion()==null || result.opinion().isBlank() ? null : result.opinion().strip();
        }
        return rows.stream().anyMatch(row -> Boolean.TRUE.equals(row.awarded));
    }

    /**
     * 保存已通过权限与参数校验的意见，区分驳回和明确不通过。
     * 执行流程为去除意见首尾空白 -> 登记投标时按标段汇总，否则保留评审结论或驳回的空值 -> 交由原事务保存。
     * @param doc 锁定的项目和原单行
     * @param input 本次驳回、评审或投标结果
     * @param recording 仅登记投标结果时允许更新标段
     * @param awards 逐标段登记内容，整单登记与非投标动作均为空
     * @throws BusinessException 登记范围与原标段不符时拒绝保存
     */
    static void recordOpinion(ProjectEntity doc, ProjectUpdateDTO.Action input, boolean recording,
                              List<ProjectUpdateDTO.AwardLine> awards) {
        // 统一裁剪已校验的非空意见，避免把显示空白写入单头。
        doc.opinion = input.opinion().strip();
        if (recording) {
            // 按原行校验中标结果，同时写入标段和整单结论。
            doc.passed = assignAwards(doc.lines, input.passed(), awards);
        } else {
            // 驳回只填写意见，不能将可空结论与中标布尔值放入同一条件表达式触发拆箱。
            doc.passed = input.passed();
        }
    }

    /** 结果登记单独接受标段，其他端点无法提交这组载荷。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public String award(ProjectUpdateDTO.Award input) {
        var action=new ProjectUpdateDTO.Action(input.id(),input.version(),input.opinion(),input.passed());
        return process(ProjectKind.bid,"award",action,input.awards());
    }

    /** 除登记结果外的状态变更不接收标段结论。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public String transition(ProjectKind k,String action,ProjectUpdateDTO.Action input) {
        return process(k,action,input,null);
    }

    /**
     * 执行流程为锁定版本及校验动作 -> 特批保留原因，驳回、评审和投标保留意见，撤审或提交清除旧意见
     * -> 校验关联并按版本更新 -> 按动作联动目标单、记录审计并返回原单标识。
     * @param k 设计任务或投标项目
     * @param action 本次状态动作
     * @param input 含原单标识与版本的请求
     * @param awards 仅逐标段登记时提供的结果
     * @return 原单标识
     * @throws BusinessException 版本、权限、状态或关联校验失败时回滚本次动作
     */
    private String process(ProjectKind k,String action,ProjectUpdateDTO.Action input,List<ProjectUpdateDTO.AwardLine> awards) {
        authorize(k,action);
        require(view(k,"lines"));
        var doc=locked(k,input.id(),input.version());
        var previous=doc.status;
        var stage=next(k,Stage.valueOf(previous),action);
        if ("unarchive".equals(action)) check(!workshop.occupiedProject(doc.id),"项目已有车间检验任务，请先解除占用");
        boolean recording=action.equals("award");
        boolean clearing=action.equals("revoke") && AWARDED.name().equals(previous);
        var decision=action.equals("review") || recording;
        var comment=decision || action.equals("reject") || action.equals("special");
        check(comment ? input.opinion()!=null && !input.opinion().isBlank() : input.opinion()==null,"请核对本次操作的意见");
        check(decision==(input.passed()!=null || awards!=null),"请核对评审或投标结果");
        if (action.equals("special")) {
            require(view(k,"specialReason"));
            doc.specialReason=input.opinion().strip();
        } else if (comment) {
            require(view(k,"opinion") && (!decision || view(k,"passed")));
            // 完成权限校验后再记录意见，只有投标结果登记可以改变标段。
            recordOpinion(doc, input, recording, awards);
        } else if (action.equals("revoke") || action.equals("submit")) {
            doc.opinion=null;
            doc.passed=null;
            if (stage==DRAFT || stage==PENDING) doc.specialReason=null;
        }
        if (action.equals("archive")) {
            require(view(k,"fileId") && view(k,"passed"));
            check(doc.fileId!=null && doc.passed!=null,"归档须登记结果并提供附件");
            if (Boolean.TRUE.equals(doc.closingRequired)) require(view(k,"closingRequired"));
            if (doc.depositAmount!=null && doc.depositAmount.signum()>0) {
                require(view(k,"depositAmount"));
                if (!doc.passed) require(view(k,"depositReturns") && view(k,"returnedAmount"));
            }
            if (doc.contractNo!=null) require(view(k,"contractNo") && view(k,"deliveryDate")
                    && view(k,"orderPrice") && view(k,"quantity") && view(k,"styleId"));
            validateClosing(doc);
        }
        if (clearing) {
            check(returned(doc).signum()==0,"请先撤销已登记的保证金退回");
            if (doc.contractNo!=null) {
                authorize(k,"contract");
                RequestUtil.requireOpenRoute("PUT /openapi/project/bid/contract");
                require(editable(k,false,"contractNo") && editable(k,false,"deliveryDate")
                        && editable(k,false,"orderPrice") && editable(k,false,"lines"));
                doc.contractNo=null;
                doc.deliveryDate=null;
            }
        }
        if (!action.equals("cancel") && !action.equals("withdraw") && !action.equals("reject")) {
            validate(k,doc);
            if (k==ProjectKind.design && !"revoke".equals(action) && !"reverse".equals(action)) {
                labels("employeeId",allocationUsers(doc.lines,true),true);
            }
        }
        doc.status=stage.name();
        persist(k,doc,previous);
        if (recording || clearing) {
            for (var line:doc.lines) {
                if (clearing) {
                    line.awarded=null;
                    line.awardOpinion=null;
                    line.orderPrice=null;
                }
                saveLine(line);
            }
        }
        switch (action) {
            case "item" -> createItems(k,doc);
            case "transfer" -> transfer(k,doc);
            case "reverse" -> verifyTargets(k,doc,true);
            case "finish","review","confirm","award","archive","unarchive" -> verifyTargets(k,doc,false);
            default -> { /* 提交、撤回与撤审仅改变本原单，不代替下游审核。 */ }
        }
        audit(k,doc,previous,switch (action) {
            case "submit" -> "提交";
            case "withdraw" -> "撤回";
            case "approve" -> "审核";
            case "special" -> "立项特批";
            case "reject" -> "驳回";
            case "revoke" -> "撤审";
            case "item" -> "生成款号";
            case "transfer" -> k==ProjectKind.design ? "生成样品订单" : "生成报价单";
            case "reverse" -> "撤销转单";
            case "finish" -> "完成打样";
            case "review" -> "登记样衣评审";
            case "confirm" -> "确认投标";
            case "award" -> "登记投标结果";
            case "archive" -> "归档";
            case "unarchive" -> "撤销归档";
            default -> "作废";
        });
        return doc.id.toString();
    }

    /** 仅记录动作及版本，无意见、人员或单价原文；提交后才投递。 */
    private void audit(ProjectKind k,ProjectEntity doc,String previous,String action) {
        var changes=new ArrayList<AuditFieldChange>();
        if (!Objects.equals(previous,doc.status)) changes.add(AuditFieldChange.builder()
                .field("status").label("状态").before(previous).after(doc.status).build());
        changes.add(AuditFieldChange.builder().field("version").label("版本")
                .before(previous==null?null:Integer.toString(doc.version-1)).after(doc.version.toString()).build());
        var context=AuditContextHolder.get();
        if (context==null) {
            var user=RequestUtil.getRequestUser();
            context=AuditContext.builder().requestId(UUID.randomUUID().toString()).occurTime(DateUtil.now())
                    .userId(user.getUserId()).userName(user.getUserName())
                    .userType(user.getUserType()==null?null:user.getUserType().getValue()).build();
        }
        var source=RequestUtil.getOpenAccount()==null?AuditChangeSourceTypeEnum.HUMAN:AuditChangeSourceTypeEnum.THIRD_PARTY;
        var event=new DataChangeAuditEventCommand(context,doc.id,k.audit,
                (previous==null?DataChangeLogActionEnum.INSERT:DataChangeLogActionEnum.UPDATE).getValue(),
                source.getValue(),null,action,null,null,null,null,action,changes);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            /** 事务成功后异步记录动作。 */
            @Override public void afterCommit() { publisher.publish(event); }
        });
        log.info("研发项目 - {}, id: {}",action,doc.id);
    }

    /**
     * 登记招投标和设计任务的只读扩展来源。
     * 执行流程：选定本服务拥有的主档 -> 返回固定来源集合。
     * @return 可复用现有范围校验的来源
     */
    @Override
    public Set<PageModule> referenceModules() {
        // 仅声明业务归属，注册阶段不读取用户、设计或业务资料。
        return Set.of(PageModule.bidProject, PageModule.designTask);
    }

    /**
     * 验证招投标和设计任务主键所属的可见记录。
     * 执行流程：以入口唯一确定共表业务种类 -> 空请求只校验授权 -> 有键时复核独立查询权限和项目详情范围。
     * @param module 固定的本地业务资源
     * @param ids 公共入口已去重、限量的来源主键
     * @return 授权范围内仍存在的本地记录键
     * @throws BusinessException 入口不匹配或缺少原业务读取权限时拒绝
     */
    @Override
    public Collection<Long> referenceIds(PageModule module, List<Long> ids) {
        // 复用真实项目类别，不能凭共享表中存在的主键跨入口取值。
        require(module == PageModule.bidProject || module == PageModule.designTask);
        // 只接受固定登记的入口，分别核验角色、个人权限及对应的项目范围。
        var kind = module == PageModule.bidProject ? ProjectKind.bid : ProjectKind.design;
        // 不依赖状态列或审批权来授予查询权。
        require(granted(kind.permission + "query"));
        if (ids.isEmpty()) return List.of();
        // 采用原项目详情的类别、归属人与部门约束，只读取本批项目编号对应的记录键。
        var query = Wrappers.lambdaQuery(ProjectEntity.class).select(ProjectEntity::getId)
                .eq(ProjectEntity::getKind, kind.name()).in(ProjectEntity::getId, ids);
        // 按原记录范围裁剪后，交付单头，不读取投标物料、客户或员工。
        return projects.selectList(scopes.query(query, kind.scope, ProjectEntity::getDepartmentId))
                .stream().map(ProjectEntity::getId).toList();
    }
}
