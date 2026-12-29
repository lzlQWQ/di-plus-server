package com.diluxue.diplus.boot.module.business.project.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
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
public class ProjectService {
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

    /** 先校验来源的查询和名称授权，再按来源常规范围加载名称。读历史可回显停用名称，写入须有效。 */
    private Map<Long,String> labels(String key,Set<Long> ids,boolean active) {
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
                for (var type:MaterialArchive.values()) {
                    if (!granted(type.permission+"query") || !fields.canView(type.resource,"code") || !fields.canView(type.resource,"name")) continue;
                    var q=Wrappers.lambdaQuery(MaterialItemEntity.class)
                            .select(MaterialItemEntity::getId,MaterialItemEntity::getCode,MaterialItemEntity::getName)
                            .in(MaterialItemEntity::getId,ids).eq(MaterialItemEntity::getAccessoryFlag,type.accessory())
                            .eq(active,MaterialItemEntity::getDisabledFlag,false);
                    var selected=materials.selectList(scopes.query(q,type.scope,MaterialItemEntity::getDepartmentId));
                    if (!selected.isEmpty()) RequestUtil.requireOpenRoute(type.accessory()
                            ? "GET /openapi/material/accessory/{id}" : "GET /openapi/material/item/{id}");
                    selected.forEach(m -> result.put(m.getId(),m.getCode()+" · "+m.getName()));
                }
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
        for (var f:files.getFileListByIds(List.of(id))) {
            if (!FileFolderTypeEnum.COMMON.equalsValue(f.getFolderType()) || !id.equals(f.getId())) continue;
            if (!granted("support:file:query") && !Objects.equals(f.getCreateBy(),RequestUtil.getRequestUserId())) continue;
            var dto=new LinkedHashMap<String,Object>();
            dto.put("id",id.toString());
            dto.put("fileName",f.getFileName());
            dto.put("fileUrl",f.getFileUrl());
            dto.put("fileType",f.getFileType());
            return dto;
        }
        return Map.of();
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
        return PageUtil.convert2PageResult(page,page.getRecords().stream().map(row -> header(k,row)).toList());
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
        var style=view(k,"styleId") ? labels("styleId",doc.lines.stream().map(ProjectLineEntity::getStyleId)
                .filter(Objects::nonNull).collect(Collectors.toSet()),false) : Map.<Long,String>of();
        var material=k==ProjectKind.bid && view(k,"materialId") ? labels("materialId",doc.lines.stream()
                .map(ProjectLineEntity::getMaterialId).filter(Objects::nonNull).collect(Collectors.toSet()),false) : Map.<Long,String>of();
        var downstream=targets(k,doc,false);
        var rows=new ArrayList<Map<String,Object>>();
        for (var line:doc.lines) {
            var row=new LinkedHashMap<String,Object>();
            row.put("id",line.id.toString());
            row.put("rowExtensions",line.rowExtensions);
            var bean=new BeanWrapperImpl(line);
            for (String key:k.columns) {
                if (!key.endsWith("Id") && view(k,key)) row.put(key,bean.getPropertyValue(key));
            }
            if (k==ProjectKind.bid && view(k,"amount")) row.put("amount",line.amount);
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

    /** 验收只按已授权的已归档中标单过滤，不暴露未中标项目。 */
    public List<Long> visibleInspectionLineIds() {
        var kind=ProjectKind.bid;
        if (!granted(kind.permission+"query") || !List.of("number","status","lines","passed","materialId","quantity")
                .stream().allMatch(key -> view(kind,key))) return List.of();
        RequestUtil.requireOpenRoute("GET /openapi/project/bid/{id}");
        var q=Wrappers.lambdaQuery(ProjectEntity.class).select(ProjectEntity::getId)
                .eq(ProjectEntity::getKind,kind.name()).eq(ProjectEntity::getStatus,ARCHIVED.name())
                .eq(ProjectEntity::getPassed,true);
        var ids=projects.selectList(scopes.query(q,kind.scope,ProjectEntity::getDepartmentId))
                .stream().map(ProjectEntity::getId).toList();
        if (ids.isEmpty()) return List.of();
        // 检验任务的可见性取原单可见行与物料档案范围的交集。
        var candidates=lines.selectList(Wrappers.lambdaQuery(ProjectLineEntity.class)
                .select(ProjectLineEntity::getId,ProjectLineEntity::getMaterialId)
                .in(ProjectLineEntity::getDocumentId,ids).isNotNull(ProjectLineEntity::getMaterialId));
        var visible=labels("materialId",candidates.stream().map(ProjectLineEntity::getMaterialId)
                .collect(Collectors.toSet()),false);
        return candidates.stream().filter(line -> visible.containsKey(line.materialId)).map(ProjectLineEntity::getId).toList();
    }

    /** 送检读取原行。新引入锁定请求版本，后续变更传 -1 锁定当前版本，详情只读传 null。 */
    @Transactional(propagation=Propagation.MANDATORY,rollbackFor=Exception.class)
    public ProjectLineEntity inspectionSource(Long id,Integer version,Long lineId) {
        var k=ProjectKind.bid;
        RequestUtil.requireOpenRoute("GET /openapi/project/bid/{id}");
        require(List.of("number","status","lines","passed","materialId","quantity").stream().allMatch(key -> view(k,key)));
        var doc=read(k,id);
        if (version!=null) doc=locked(k,id,version==-1?doc.version:version);
        else doc.lines=children(id);
        check(ARCHIVED.name().equals(doc.status) && Boolean.TRUE.equals(doc.passed),"仅已归档的中标项目可送检");
        var selected=doc.lines.stream().filter(l -> l.id.equals(lineId)).findFirst().orElse(null);
        require(selected!=null && selected.materialId!=null);
        var allowed=labels("materialId",Set.of(selected.materialId),version!=null);
        require(allowed.containsKey(selected.materialId));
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
            require(allowed.contains(key) && editable(k,adding,key));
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
        if (!existing.isEmpty()) require(k.columns.stream().allMatch(key -> editable(k,false,key)));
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
            require(projects.lockStyles(styleIds).size()==styleIds.size());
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

    /** 版本状态条件更新成功后才执行跨域操作，所有本地写入共用一个事务。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public String transition(ProjectKind k,String action,ProjectUpdateDTO.Action input) {
        authorize(k,action);
        require(view(k,"lines"));
        var doc=locked(k,input.id(),input.version());
        var previous=doc.status;
        var stage=next(k,Stage.valueOf(previous),action);
        if ("unarchive".equals(action)) check(!workshop.occupiedProject(doc.id),"项目已有车间检验任务，请先解除占用");
        var decision=action.equals("review") || action.equals("award");
        var comment=decision || action.equals("reject");
        check(comment ? input.opinion()!=null && !input.opinion().isBlank() : input.opinion()==null,"请核对本次操作的意见");
        check(decision==(input.passed()!=null),"请核对评审或投标结果");
        if (comment) {
            require(view(k,"opinion") && (!decision || view(k,"passed")));
            doc.opinion=input.opinion().strip();
            doc.passed=input.passed();
        } else if (action.equals("revoke") || action.equals("submit")) {
            doc.opinion=null;
            doc.passed=null;
        }
        if (action.equals("archive")) {
            require(view(k,"fileId") && view(k,"passed"));
            check(doc.fileId!=null && doc.passed!=null,"归档须登记结果并提供附件");
        }
        if (!action.equals("cancel") && !action.equals("withdraw") && !action.equals("reject")) validate(k,doc);
        doc.status=stage.name();
        persist(k,doc,previous);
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
}
