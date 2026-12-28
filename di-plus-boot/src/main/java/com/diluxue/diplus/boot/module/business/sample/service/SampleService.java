package com.diluxue.diplus.boot.module.business.sample.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.*;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SamplePlanDTO;
import jakarta.annotation.Resource;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.dao.OrderLineDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import com.diluxue.diplus.boot.module.business.customer.service.CustomerArchiveService;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.dao.*;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.*;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleQueryDTO;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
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
    @Resource
    private TradeOrderDao productionOrders;
    @Resource
    private OrderLineDao productionLines;
    private final DataScopeResolver resolver;
    private final ProductItemDao styles;
    private final ProductItemColorDao colors;
    private final ProductItemSizeDao sizes;
    private final ProductItemMaterialDao styleMaterials;
    private final MaterialItemDao materials;
    private final CustomerArchiveService customers;
    private final UserDao users;
    private final BizNoUtil numbers;
    @Resource
    private FileService files;
    /** 工作日试排主动选用，历史试排仍按自然日。 */
    @Resource
    private com.diluxue.diplus.boot.module.business.workday.service.WorkdayService workdays;
    /** 审核前可编辑，已借记录必须归还，不能作废逃避占用。 */
    private static final String DRAFT="DRAFT", APPROVED="APPROVED", RETURNED="RETURNED", VOID="VOID";
    /** 工资金额与单价即使有字段权限也单独控制。 */
    private static final Set<String> MONEY=Set.of("amount","price","lineAmount");
    /** 关联选项的值一律为字符串，员工只展示可见名称。 */
    public record Option(String id, String label) {}

    /** 失败信息不包含受限单号、人员或金额。 */
    static void check(boolean ok, String reason) {
        if (!ok) {
            log.error("样衣管理 - 校验未通过, 原因: {}",reason);
            throw new BusinessException(UserErrorCode.PARAM_ERROR,reason);
        }
    }

    /** 有效权限交集不允许用数据存在性提示绕过。 */
    static void require(boolean ok) {
        if (!ok) {
            log.error("样衣管理 - 权限被拒绝, 操作人: {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.NO_PERMISSION,"请核对操作、来源、记录范围和字段权限");
        }
    }

    /** 原生账号和开放平台使用相同的权限上下文。 */
    static boolean granted(String permission) {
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
            case "repairReviewId" -> granted(review.permission+"query") && authorized(schedule,"sourceId")
                    && List.of("number","status","result","sourceId").stream().allMatch(field -> authorized(review,field));
            case "repairLineId" -> authorized(schedule,"repairReviewId") && authorized(review,"part") && authorized(review,"issue");
            case "pointX","pointY","annotation" -> authorized(review,"reviewImageId");
            case "pieceCode" -> k==loan && authorized(loan,"quantity") && authorized(loan,"color")
                    && authorized(loan,"size") && fields.canView(order.resource,"quantity")
                    && fields.canView(order.resource,"pieceCode") && authorized(order,"styleId");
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
        if (k==schedule && (field.equals("repairReviewId") || field.equals("repairLineId"))) {
            require(canAssign(field,true) || canAssign(field,false));
            return repairChoices(field,parent,keyword);
        }
        check(!field.equals("reviewImageId"),"请通过文件管理上传评审图片");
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
            case "repairReviewId","repairLineId" -> values.addAll(repairLabels(key,ids,active));
            case "reviewImageId" -> reviewImages(ids,false).forEach((id,file) -> values.add(new Option(id.toString(),file.getFileName())));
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

    /** 老单按原关联回显，新增绑定复核文件目录、上传权和上传人。 */
    private Map<Long,FileVO> reviewImages(Set<Long> ids,boolean added) {
        if (ids.isEmpty()) return Map.of();
        var result=new HashMap<Long,FileVO>();
        if (added) require(granted("support:file:upload"));
        for (var file:files.getFileListByIds(List.copyOf(ids))) {
            if (!FileFolderTypeEnum.COMMON.equalsValue(file.getFolderType()) || file.getFileType()==null
                    || !Set.of("jpg","jpeg","png","webp").contains(file.getFileType().toLowerCase(Locale.ROOT))) continue;
            if (added && !granted("support:file:query") &&
                    (file.getCreateBy()==null || !file.getCreateBy().equals(RequestUtil.getRequestUserId()))) continue;
            var preview=new FileVO();
            preview.setId(file.getId());
            preview.setFileName(Objects.requireNonNullElse(file.getFileName(),"评审图片"));
            preview.setFileUrl(file.getFileUrl());
            preview.setFileType(file.getFileType());
            result.put(file.getId(),preview);
        }
        if (added) check(result.size()==ids.size(),"请选择有权使用的 JPG、PNG 或 WebP 图片");
        return result;
    }

    /** 图片左上角为原点。支持无定位文字，不允许孤立坐标或脱离原图的批注。 */
    static void validateAnnotation(SampleLine row) {
        if (row.annotation!=null) check(row.reviewImageId!=null && !row.annotation.isBlank()
                && row.annotation.length()<=300,"请为图片填写 1 至 300 字批注");
        if (row.pointX==null && row.pointY==null) return;
        check(row.pointX!=null && row.pointY!=null && row.annotation!=null,"图片定位需要横、纵坐标及批注文字");
        for (var point:List.of(row.pointX,row.pointY)) {
            check(point.signum()>=0 && point.compareTo(BigDecimal.valueOf(100))<=0 && point.stripTrailingZeros().scale()<=2,
                    "图片坐标应在 0 到 100 之间，最多两位小数");
        }
    }

    /** 候选和试排必须满足同一次操作的写权，不得拼接新增明细与修改列的权限。 */
    private boolean canAssign(String key,boolean add) {
        var resource=schedule.resource+(add?"Create":"");
        return granted(review.permission+"dispatch") && granted(schedule.permission+(add?"add":"update"))
                && authorized(schedule,key) && fields.canEdit(resource,key)
                && (!key.equals("repairLineId") || fields.canEdit(resource,"lines"));
    }

    /** 按授权样品订单选择未被占用的评审。已选评审允许加载其问题明细。 */
    private List<Option> repairChoices(String key,Long parent,String keyword) {
        if (parent==null) return List.of();
        boolean filter=keyword!=null && !keyword.isBlank();
        if ("repairLineId".equals(key)) {
            var source=read(review,parent,false);
            checkReview(source,source.sourceId);
            check(APPROVED.equals(read(order,source.sourceId,false).status),"请选择已审核样品订单");
            return children(parent).stream().map(SampleService::issueLabel)
                    .filter(v -> !filter || v.label().contains(keyword)).toList();
        }
        check(APPROVED.equals(read(order,parent,false).status),"请选择已审核样品订单");
        var q=Wrappers.lambdaQuery(SampleDocument.class).eq(SampleDocument::getKind,review.name())
                .eq(SampleDocument::getSourceId,parent).eq(SampleDocument::getStatus,APPROVED)
                .eq(SampleDocument::getResult,"返修").like(filter,SampleDocument::getNumber,keyword)
                .notExists("SELECT 1 FROM sample_repair_link r WHERE r.review_id=sample_document.id")
                .orderByDesc(SampleDocument::getId);
        return documents.selectPage(new Page<>(1,100,false),scopes.query(q,review.scope,SampleDocument::getDepartmentId,
                SampleDocument::getCreateBy)).getRecords().stream().map(v -> new Option(v.id.toString(),v.number)).toList();
    }

    /** 部位和问题需同时可见。 */
    private static Option issueLabel(SampleLine row) {
        return new Option(row.id.toString(),row.part+" · "+row.issue);
    }

    /** 批量投影同时裁剪评审、问题、样品订单三层范围。 */
    private List<Option> repairLabels(String key,Set<Long> ids,boolean active) {
        if (ids==null || ids.isEmpty()) return List.of();
        boolean detail=key.equals("repairLineId");
        var issues=detail ? lines.selectList(Wrappers.lambdaQuery(SampleLine.class)
                .in(SampleLine::getId,ids)) : List.<SampleLine>of();
        var sources=detail ? issues.stream().map(SampleLine::getDocumentId).collect(Collectors.toSet()) : ids;
        if (sources.isEmpty()) return List.of();
        var q=Wrappers.lambdaQuery(SampleDocument.class).eq(SampleDocument::getKind,review.name())
                .eq(SampleDocument::getResult,"返修").eq(active,SampleDocument::getStatus,APPROVED)
                .in(SampleDocument::getId,sources);
        var docs=documents.selectList(scopes.query(q,review.scope,SampleDocument::getDepartmentId,SampleDocument::getCreateBy));
        var parents=labels(review,docs,List.of("sourceId"),active).getOrDefault("sourceId",Map.of());
        var visible=docs.stream().filter(doc -> parents.containsKey(String.valueOf(doc.sourceId)))
                .collect(Collectors.toMap(SampleDocument::getId,SampleDocument::getNumber));
        if (detail) return issues.stream().filter(row -> visible.containsKey(row.documentId)).map(SampleService::issueLabel).toList();
        return visible.entrySet().stream().map(v -> new Option(v.getKey().toString(),v.getValue())).toList();
    }

    /** 评审派工仅读取实际带入的字段，预览不占用来源。 */
    private Map<String,Object> repairPreview(Long id) {
        require(granted(review.permission+"dispatch") && granted(schedule.permission+"query") && granted(schedule.permission+"add")
                && List.of("sourceId","lines","repairReviewId","repairLineId").stream()
                .allMatch(key -> authorized(schedule,key) && fields.canEdit(schedule.resource+"Create",key)));
        var src=read(review,id,false);
        checkReview(src,src.sourceId);
        var sample=read(order,src.sourceId,false);
        check(APPROVED.equals(sample.status),"请选择已审核样品订单");
        check(documents.repairOwner(id)==null,"该评审已有有效返修排期");
        return Map.of("id",id.toString(),"number",src.number,"status",src.status,"result",src.result,"version",src.version,
                "sourceId",src.sourceId.toString(),"sourceName",sample.number,
                "lines",children(id).stream().map(v -> Map.of("id",v.id.toString(),"part",v.part,"issue",v.issue)).toList());
    }

    /** 评审必须已批准且属于同一张样品订单。 */
    static void checkReview(SampleDocument src,Long sourceId) {
        check(APPROVED.equals(src.status) && "返修".equals(src.result) && sourceId!=null && sourceId.equals(src.sourceId),
                "请选择当前样品订单已审核的返修评审");
    }

    /** 试排、保存、审核共用关联校验。排期可以不指定具体问题，但不能引用其他评审的问题。 */
    private void checkDispatch(Long scheduleId,Long sourceId,Long reviewId,Set<Long> issues,boolean alreadyLinked) {
        if (reviewId==null) {
            check(issues.isEmpty(),"填写返修问题前请先选择来源评审");
            return;
        }
        require(authorized(schedule,"repairReviewId") && (issues.isEmpty() || authorized(schedule,"repairLineId")));
        checkReview(read(review,reviewId,false),sourceId);
        var owner=documents.repairOwner(reviewId);
        check(owner==null ? !alreadyLinked : owner.equals(scheduleId),"该评审已有有效返修排期或原占用已变化");
        if (!issues.isEmpty()) check(children(reviewId).stream().map(SampleLine::getId).collect(Collectors.toSet()).containsAll(issues),
                "返修问题不属于当前评审");
    }

    /** 仅释放当前单据的有效占用，避免误删其他派工记录。 */
    private void releaseRepair(Long reviewId,Long scheduleId) {
        check(documents.unlinkRepair(reviewId,scheduleId)==1,"返修来源占用已变化，请刷新重试");
    }

    /** 按任务输入顺序返回建议日期，首尾日期均包含在工期内。 */
    public record PlannedDates(LocalDate startDate,LocalDate endDate) {}

    /** 校验操作和字段，复核来源、人员、节点，再返回试算结果。真实保存时仍按原单独立复核。 */
    @Transactional(readOnly=true)
    public List<PlannedDates> plan(SamplePlanDTO input) {
        boolean add=input.scheduleId()==null;
        require(granted(schedule.permission+"query") && granted(schedule.permission+"plan")
                && granted(schedule.permission+(add?"add":"update")) && authorized(schedule,"status")
                && List.of("sourceId","nodeId","employeeId","startDate","endDate").stream().allMatch(key -> authorized(schedule,key))
                && List.of("lines","startDate","endDate").stream().allMatch(key -> fields.canEdit(schedule.resource+(add?"Create":""),key)));
        var current=add ? init(schedule) : read(schedule,input.scheduleId(),false);
        check(DRAFT.equals(current.status),"只允许试排草稿");
        if (!Objects.equals(current.sourceId,input.sourceId())) require(fields.canEdit(schedule.resource+(add?"Create":""),"sourceId"));
        check(APPROVED.equals(read(order,input.sourceId(),false).status),"请选择已审核样品订单");
        if (!Objects.equals(current.repairReviewId,input.repairReviewId())) {
            require(canAssign("repairReviewId",add));
        }
        var requested=input.tasks().stream().map(SamplePlanDTO.Task::repairLineId).toList();
        // 仅调整日期时可保留原派工。变更问题行、换序、增减次数须另验明细写权。
        if (!canAssign("repairLineId",add)) {
            List<Long> existing=add || current.repairReviewId==null ? List.of()
                    : children(current.id).stream().map(SampleLine::getRepairLineId).toList();
            require(existing.equals(requested) || existing.stream().allMatch(Objects::isNull)
                    && requested.stream().allMatch(Objects::isNull));
        }
        var issues=requested.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        checkDispatch(input.scheduleId(),input.sourceId(),input.repairReviewId(),issues,
                !add && Objects.equals(current.repairReviewId,input.repairReviewId()));
        var employees=input.tasks().stream().map(SamplePlanDTO.Task::employeeId).collect(Collectors.toSet());
        var nodes=input.tasks().stream().map(SamplePlanDTO.Task::nodeId).collect(Collectors.toSet());
        require(lookup("employeeId",employees,null,true).size()==employees.size()
                && lookup("nodeId",nodes,null,true).size()==nodes.size());
        if (Boolean.TRUE.equals(input.useWorkday())) {
            // 复核日历查询和日期性质权限，保留任务先后顺序和原先的每道工序天数。
            return workdays.plan(input.startDate(), input.tasks().stream().map(SamplePlanDTO.Task::days).toList())
                    .stream().map(period -> new PlannedDates(period.startDate(), period.endDate())).toList();
        }
        return plannedDates(input.startDate(),input.tasks());
    }

    /** 服装工序按自然日串行排布，可以手工覆盖，不自动改动已排单据。 */
    static List<PlannedDates> plannedDates(LocalDate start,List<SamplePlanDTO.Task> tasks) {
        check(start!=null && start.getYear()>=1000 && start.getYear()<=9999,"请核对试排开始日期");
        var result=new ArrayList<PlannedDates>();
        for (var task:tasks) {
            check(task.days()!=null && task.days()>=1 && task.days()<=365,"每道工序的天数应在 1 至 365 之间");
            var end=start.plusDays(task.days()-1);
            check(end.getYear()<=9999,"试排日期超出有效范围");
            result.add(new PlannedDates(start,end));
            start=end.plusDays(1);
        }
        return result;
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
        require((k==order || k==quote) && !lookup("styleId",Set.of(parent),null,true).isEmpty());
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

    /** 在批量制单事务内锁定授权款号。版本与款号用料快照一致时才允许继续。 */
    Set<Long> quoteMaterials(Long styleId, Integer version) {
        require(authorized(quote,"styleId") && authorized(quote,"materialId")
                && fields.canView("productItem","materials"));
        var where=Wrappers.lambdaQuery(ProductItemEntity.class)
                .select(ProductItemEntity::getId, ProductItemEntity::getVersion)
                .eq(ProductItemEntity::getId,styleId).eq(ProductItemEntity::getDisabledFlag,false)
                .isNull(ProductItemEntity::getOwnerSetId);
        require(documents.lockStyle(styleId)!=null);
        var item=styles.selectOne(scopes.query(where,DataScopeTypeEnum.PRODUCT_ITEM,ProductItemEntity::getDepartmentId));
        require(item!=null);
        check(Objects.equals(item.getVersion(),version),"所选款号已变化，请重新选择后制单");
        // 与页面选择器使用完全相同的可见用料集合，错误提示不能暴露受限用料的存在性。
        return options(quote,"materialId",null,styleId).stream()
                .map(row -> Long.valueOf(row.id())).collect(Collectors.toSet());
    }

    /** 按原单授权范围锁定已审报价。人员关联的额外只读范围不自动成为转单范围。 */
    SampleDocument pricingSource(Long id) {
        return pricingSource(id,true);
    }

    /** 选规格前先复核已填的客户和色码，避免把被裁剪的字段误认为未指定。 */
    @Transactional(readOnly=true)
    public Map<String,Object> pricingPreview(SampleKind kind, Long id, boolean forTransfer) {
        check(kind==quote && !forTransfer,"报价回写预览只能用于报价单，不能与其他转单操作合并");
        require(granted("sample:quote:transferPrice") && granted("product:price:query"));
        var source=pricingSource(id,false);
        return headers(quote,List.of(source),true).getFirst();
    }

    /**
     * 款号新增用料取最近一张已审核报价的同物料合计单耗。
     * 先限定来源字段和范围，再锁定原单复核状态。不可见时禁止以更旧的报价替代。
     *
     * @param styleId 已锁定款号
     * @param materialIds 仅包含本次新增且未填单耗的物料
     * @return 本次获准带入的物料单耗
     */
    public Map<Long, BigDecimal> defaultMaterialUsage(Long styleId, Set<Long> materialIds) {
        if (materialIds.isEmpty()) return Map.of();
        RequestUtil.requireOpenRoute("GET /openapi/sample/quote/{id}");
        require(granted(quote.permission + "query") && List.of("styleId", "status", "materialId", "quantity").stream()
                .allMatch(key -> authorized(quote, key)));
        require(lookup("materialId", materialIds, null, true).size() == materialIds.size());
        var latest = documents.selectPage(new Page<>(1, 1, false), Wrappers.lambdaQuery(SampleDocument.class)
                .select(SampleDocument::getId).eq(SampleDocument::getKind, quote.name())
                .eq(SampleDocument::getStatus, APPROVED).eq(SampleDocument::getStyleId, styleId)
                .orderByDesc(SampleDocument::getCreateTime, SampleDocument::getId)).getRecords();
        if (latest.isEmpty()) return Map.of();
        var source = read(quote, latest.getFirst().id, true);
        require(APPROVED.equals(source.status) && styleId.equals(source.styleId) && sourceStyleVisible(source));
        if (source.customerId != null) {
            require(authorized(quote, "customerId") && !lookup("customerId", Set.of(source.customerId), null, true).isEmpty());
        }
        var quantities = new HashMap<Long, BigDecimal>();
        for (var row : children(source.id)) {
            if (row.materialId != null && materialIds.contains(row.materialId) && row.quantity != null) {
                quantities.merge(row.materialId, row.quantity, BigDecimal::add);
            }
        }
        return quantities;
    }

    /** 预览不持锁，提交重新加锁并校验最新数据。 */
    private SampleDocument pricingSource(Long id, boolean lock) {
        require(authorized(quote,"amount") && authorized(quote,"status") && authorized(quote,"styleId"));
        var source=read(quote,id,lock);
        check(APPROVED.equals(source.status),"仅可使用已审核报价");
        require(source.amount!=null && sourceStyleVisible(source));
        if (source.customerId!=null) {
            require(authorized(quote,"customerId") && !lookup("customerId",Set.of(source.customerId),null,true).isEmpty());
        }
        if (source.color!=null) require(authorized(quote,"color"));
        if (source.size!=null) require(authorized(quote,"size"));
        return source;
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
            // 款号已超出来源范围时，不能单独传出该款的颜色和尺码。
            if (k==quote && !out.containsKey("styleId")) {
                out.remove("color");
                out.remove("size");
            }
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

    /**
     * 复核普通单据范围、操作和明细字段权限 -> 限制为原单已保存行 -> 批量装入可见动态列。
     * @param kind 样衣入口
     * @param id 原单主键
     * @param section 已登记的明细组
     * @param writing 是否导入草稿预览
     * @return 只供工作簿服务使用的原单，不作为接口响应
     */
    @Transactional(readOnly=true)
    public SampleDocument workbook(SampleKind kind, Long id, String section, boolean writing) {
        require("lines".equals(section) && granted(kind.permission+(writing ? "import" : "export")) && authorized(kind,"lines"));
        // 本人关联的展示范围不得用于批量导出或修改预览。
        var document=read(kind,id,false);
        if (writing) {
            require(granted(kind.permission+"update") && authorized(kind,"status") && fields.canEdit(kind.resource,"lines"));
            check(DRAFT.equals(document.status),"请先选择可修改的草稿");
        }
        // 不导出业务正文，工作簿只读取原行主键与获授权动态值。
        document.setLines(children(id));
        design.fillRows(kind.resource,id,"lines",document.getLines(),SampleLine::getId);
        return document;
    }

    /** 只支持授权列检索，范围及动态筛选都在分页前执行。 */
    @Transactional(readOnly=true)
    public PageResult<SampleVO> page(SampleKind k, SampleQueryDTO input) {
        require(granted(k.permission+"query"));
        // 先取本入口实际投影列，禁止用同表其他单据的列或行字段推断数量。
        var requested=input.requestedHeaders();
        for (String key:requested) {
            require((k.headers.contains(key) || Set.of("number","status","createTime","updateTime").contains(key)
                    || (k==wage || k==quote) && "amount".equals(key) || k==loan && "returnDate".equals(key)) && authorized(k,key));
        }
        var q=Wrappers.lambdaQuery(SampleDocument.class).eq(SampleDocument::getKind,k.name());
        // 先校验来源范围再计数。明细过滤采用存在性判定，避免重复行导致分页失真。
        if (input.getStyleId()!=null) {
            requireReference(k,"styleId",input.getStyleId());
            q.eq(SampleDocument::getStyleId,input.getStyleId());
        }
        if (input.getSourceId()!=null) {
            requireReference(k,"sourceId",input.getSourceId());
            if (k==wage) {
                var docs=wagesWithVisibleWork(input.getSourceId());
                q.and(where -> {
                    where.exists("SELECT 1 FROM sample_line l WHERE l.document_id=sample_document.id AND l.deleted=0 "
                            + "AND l.work_line_id IS NULL AND l.source_id={0}",input.getSourceId());
                    if (!docs.isEmpty()) where.or().in(SampleDocument::getId,docs);
                });
            } else q.eq(SampleDocument::getSourceId,input.getSourceId());
        }
        if (input.getEmployeeId()!=null) {
            requireReference(k,"employeeId",input.getEmployeeId());
            if (k.columns.contains("employeeId")) q.exists("SELECT 1 FROM sample_line l WHERE l.document_id=sample_document.id AND l.deleted=0 AND l.employee_id={0}",input.getEmployeeId());
            else q.eq(SampleDocument::getEmployeeId,input.getEmployeeId());
        }
        if (input.getKeyword()!=null && !input.getKeyword().isBlank()) {
            require(authorized(k,"number"));
            q.like(SampleDocument::getNumber,input.getKeyword().strip());
        }
        if (input.getStatus()!=null && !input.getStatus().isBlank()) {
            require(authorized(k,"status"));
            q.eq(SampleDocument::getStatus,input.getStatus());
        }
        if (input.getExtensionFilter()!=null && !input.getExtensionFilter().isBlank()) design.restrict(q,k.resource,input.getExtensionFilter());
        // 使用统一表头绑定，并在同值时按创建时间和主键稳定分页。
        input.applyHeaders(q,requested,resolver::resolve);
        q.orderByDesc(SampleDocument::getCreateTime,SampleDocument::getId);
        var page=documents.selectPage(new Page<>(input.getPageNum(),input.getPageSize()),
                scopes.read(q,k.scope,SampleDocument::getDepartmentId,SampleDocument::getCreateBy));
        return PageUtil.convert2PageResult(page,headers(k,page.getRecords(),false).stream().map(SampleVO::new).toList());
    }

    /** 只返回调用人当前可以查看的字段。 */
    @Transactional(readOnly=true)
    public Map<String,Object> detail(SampleKind k, Long id) {
        return project(k,id,false);
    }

    /** 只允许从常规记录范围中主动带入，不借用本人关联的只读范围。 */
    @Transactional(readOnly=true)
    public Map<String,Object> transferSource(SampleKind k, Long id) {
        if (k==review) return repairPreview(id);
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

    /**
     * 严格复核借出来源 -> 复用归还历史授权和动态列投影 -> 仅对显式选择归还组的通知加载流水。
     * @param id 借单主键
     * @return 含当前借单归还记录的授权快照
     */
    @Transactional(readOnly=true)
    public Map<String,Object> returnSnapshot(Long id) {
        // 主单必须在普通数据范围内，人员关联只读权不能用于通知。
        var result=project(loan,id,true);
        // 不允许因分页上限悄悄遗漏历史归还事件。
        var query=new SampleReturnDTO.HistoryQuery();
        query.setPageSize(500L);
        var history=returnHistory(id,query);
        check(history.total()==history.list().size(),"单据归还流水超过 500 条，请在归还记录中核对");
        result.put("returns",history.list());
        return result;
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
            // 展示时共用一次文件批查，不泄露上传者、存储键等内部字段。
            Map<Long,FileVO> images=Map.of();
            if (k==review && authorized(review,"reviewImageId")) {
                images=reviewImages(rows.stream().map(SampleLine::getReviewImageId).filter(Objects::nonNull).collect(Collectors.toSet()),false);
            }
            var names=labels(k,rows,keys.stream().filter(key -> !key.equals("reviewImageId")).toList(),transfer);
            if (k==review) names.put("reviewImageId",images.values().stream().collect(Collectors.toMap(v -> v.getId().toString(),FileVO::getFileName)));
            design.fillRows(k.resource,id,"lines",rows,SampleLine::getId);
            // 已失去来源记录范围时不允许穿透单头单独读取款色与尺码。
            if (k==order && !result.containsKey("styleId") || k==loan && (!result.containsKey("sourceId")
                    || !sourceStyleVisible(read(order,doc.sourceId,false)))) {
                if (strict) require(false);
                keys.removeAll(List.of("color","size","pieceCode"));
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
                if (k==review) {
                    if (!dataRow.containsKey("reviewImageId")) dataRow.keySet().removeAll(List.of("pointX","pointY","annotation"));
                    else if (!strict) dataRow.put("reviewImage",images.get(row.reviewImageId));
                }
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
            int max=Set.of("remark","lineRemark","issue","suggestion").contains(key)?500:
                    key.equals("annotation")?300:key.equals("pieceCode")?64:120;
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
        var newImages=new HashSet<Long>();
        for (var item:input.getLines()) {
            var row=item.getId()==null ? new SampleLine() : existing.remove(item.getId());
            check(row!=null,"明细行重复或不属于当前单据");
            var previousWork=row.workLineId;
            var previousImage=row.reviewImageId;
            var previousRepair=row.repairLineId;
            // 未扫码的历史借样行继续按件数填写，变更已绑定标签另验扫码操作权。
            var previousCode=row.pieceCode;
            patch(k,row,item.getValues(),add);
            if (!Objects.equals(previousRepair,row.repairLineId)) require(granted(review.permission+"dispatch"));
            if (!Objects.equals(previousImage,row.reviewImageId)) {
                if (row.reviewImageId!=null) newImages.add(row.reviewImageId);
                // 换图后不能关联未经授权的旧批注。
                if (row.annotation!=null) require(authorized(review,"annotation") && fields.canEdit(k.resource+(add?"Create":""),"annotation"));
                if (row.pointX!=null || row.pointY!=null) require(List.of("pointX","pointY").stream().allMatch(key ->
                        authorized(review,key) && fields.canEdit(k.resource+(add?"Create":""),key)));
            }
            if (!Objects.equals(previousCode,row.pieceCode)) require(granted(loan.permission+"scan"));
            if (!Objects.equals(previousWork,row.workLineId)) {
                require(k==wage && granted(wage.permission+"transfer"));
                check(previousWork==null,"变更计件来源请先移除原行，再重新带入");
            }
            row.seq=result.size()+1;
            row.rowExtensions=item.getRowExtensions();
            result.add(row);
        }
        if (!existing.isEmpty()) {
            if (existing.values().stream().anyMatch(row -> row.repairLineId!=null)) require(granted(review.permission+"dispatch"));
            var removedWork=existing.values().stream().map(SampleLine::getWorkLineId).filter(Objects::nonNull).collect(Collectors.toSet());
            boolean linked=!removedWork.isEmpty();
            require(!linked || granted(wage.permission+"transfer") && workSources(removedWork).size()==removedWork.size());
            // 移除逐件行会释放实物占用，不可借删除绕过逐件码权限。
            boolean coded=existing.values().stream().anyMatch(row -> row.pieceCode!=null);
            if (coded) require(granted(loan.permission+"scan"));
            require(k.columns.stream().filter(key -> linked || !key.equals("workLineId"))
                    .filter(key -> coded || !key.equals("pieceCode"))
                    .filter(key -> !key.equals("repairLineId") || existing.values().stream().anyMatch(row -> row.repairLineId!=null))
                    .filter(key -> !Set.of("reviewImageId","annotation","pointX","pointY").contains(key)
                            || existing.values().stream().anyMatch(row -> new BeanWrapperImpl(row).getPropertyValue(key)!=null))
                    .allMatch(key -> authorized(k,key) && fields.canEdit(k.resource,key)));
        }
        if (!newImages.isEmpty()) reviewImages(newImages,true);
        return result;
    }

    /** 非空、来源权限和来源状态在保存和审核时都要重新校验。 */
    private void validate(SampleKind k, SampleDocument doc, List<SampleLine> rows, SampleDocument previous) {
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
        if (k==quote) {
            // 无权修改或历史已停用的快照保持原文。换款、变更色码或审核时须重新匹配。
            boolean changed=previous==null || !Objects.equals(previous.styleId,doc.styleId);
            if (doc.color!=null && (changed || !Objects.equals(previous.color,doc.color))) {
                check(variants(k,"color",doc.styleId).contains(doc.color),"报价款色与所选款号不匹配");
            }
            if (doc.size!=null && (changed || !Objects.equals(previous.size,doc.size))) {
                check(variants(k,"size",doc.styleId).contains(doc.size),"报价尺码与所选款号不匹配");
            }
        }
        if (k==order) {
            var allowedColors=variants(k,"color",doc.styleId);
            var allowedSizes=variants(k,"size",doc.styleId);
            for (var row:rows) check(allowedColors.contains(row.color) && allowedSizes.contains(row.size),"款色或尺码与款号不匹配");
        }
        if (k==loan) {
            require(authorized(k,"color") && authorized(k,"size") && fields.canView(order.resource,"quantity"));
            // 保存、审核时均持有来源订单锁，先核对实际明细，再复核同码是否被其他借单占用。
            var source=read(order,doc.sourceId,false);
            require(sourceStyleVisible(source));
            var ordered=children(source.id);
            checkLoan(ordered,lines.outstanding(doc.sourceId,doc.id==null?0:doc.id),rows);
            if (rows.stream().anyMatch(row -> row.pieceCode!=null)) {
                require(authorized(loan,"pieceCode"));
                var codes=checkPieceCodes(source.number,ordered,rows);
                check(!lines.hasBorrowedPiece(source.id,doc.id==null?0:doc.id,codes),"逐件码已被占用，请核对借出与归还状态");
            }
        }
        if (k==wage) validateWork(doc,rows);
        if (k==schedule) {
            // 审核只认当前草稿原占用，不能用审核动作重新抢占已丢失的来源。
            boolean alreadyLinked=doc.id!=null && (previous==null || Objects.equals(previous.repairReviewId,doc.repairReviewId));
            checkDispatch(doc.id,doc.sourceId,doc.repairReviewId,
                    rows.stream().map(SampleLine::getRepairLineId).filter(Objects::nonNull).collect(Collectors.toSet()),alreadyLinked);
        }
        calculate(k,doc,rows);
    }

    /**
     * 仅限借样入口，查询实物标签不返回其他借单信息。
     * 核对操作与字段 -> 核对已审来源及款号范围 -> 准确匹配或按页生成。
     */
    @Transactional(readOnly=true)
    public SampleReturnVO.Pieces pieces(Long sourceId,String code,SampleReturnDTO.PieceQuery query) {
        require(granted(loan.permission+"query") && granted(loan.permission+"scan") && authorized(loan,"pieceCode"));
        // 授权覆盖本入口三列和样品订单来源，禁止在申请的表头条件里混入其他列。
        PageUtil.validateHeaders(query);
        check(query.getPageNum()>=1 && query.getPageNum()<=1000000 && query.getPageSize()>=1 && query.getPageSize()<=500,
                "请核对逐件码分页参数");
        check(code==null || code.length()<=64,"逐件码最多 64 个字符");
        // 不允许用已作废订单、隐藏样品订单或越权款号生成借样标签。
        var source=read(order,sourceId,false);
        require(sourceStyleVisible(source));
        check(APPROVED.equals(source.status),"请选择已审核样品订单");
        return piecePage(source.number,children(sourceId),code==null?"":code.strip(),query);
    }

    /**
     * 已审行从 1 起编号，固定身份为订单号、原行号、行内件序。
     * 校验行序唯一 -> 取稳定前缀 -> 返回可用于扫码及分页的有序索引。
     */
    private static Map<String,SampleLine> pieceRows(String number,List<SampleLine> rows) {
        var result=new LinkedHashMap<String,SampleLine>();
        for (var row:rows) {
            check(row.seq!=null && row.seq>0 && row.quantity!=null && row.quantity.signum()>0
                    && row.quantity.stripTrailingZeros().scale()<=0,"来源样品行不支持逐件借样");
            check(result.put(number+"-"+row.seq,row)==null,"来源样品行序重复，请先核对");
        }
        return result;
    }

    /** 从最后一个分隔符读取件序，原单号可含连字符。拒绝前导零、伪造行号及超原单件数的编码。 */
    private static SampleLine findPiece(Map<String,SampleLine> source,String code) {
        int last=code.lastIndexOf('-');
        if (last<=0) return null;
        // 原件数字段最多 18 位整数，先限长再转换。
        String suffix=code.substring(last+1);
        var row=source.get(code.substring(0,last));
        return row!=null && suffix.matches("[1-9][0-9]{0,17}") && new BigDecimal(suffix).compareTo(row.quantity)<=0
                ? row : null;
    }

    /**
     * 校验标签来源和表头 -> 在全部原行筛选颜色尺码与件码 -> 跳过整行区间并定位本页件序。
     * @param number 单号
     * @param rows 服务端已授权的原样品行
     * @param code 精确扫码值，空串表示列表
     * @param query 列表表头和分页
     * @return 全部匹配标签的总数及当前页，精确扫码不展开其余件序
     */
    static SampleReturnVO.Pieces piecePage(String number,List<SampleLine> rows,String code,SampleReturnDTO.PieceQuery query) {
        var source=pieceRows(number,rows);
        // 数量可达十八位，禁止为排序或筛选展开整单。
        var filters=new HashMap<String,String>();
        if (query.getHeaderFilters()!=null) {
            for (PageParam.HeaderFilter filter:query.getHeaderFilters()) filters.put(filter.getField(),filter.getValue().strip());
        }
        String text=filters.getOrDefault("pieceCode","");
        String color=filters.getOrDefault("color","");
        String size=filters.getOrDefault("size","");
        source.values().removeIf(row -> !color.isEmpty() && (row.color==null || !row.color.contains(color))
                || !size.isEmpty() && (row.size==null || !row.size.contains(size)));
        long page=query.getPageNum();
        if (!code.isEmpty()) {
            // 扫码走精确匹配，不受总行数上限影响，也不能跳过客户端明确指定的筛选。
            var match=code.contains(text) ? findPiece(source,code) : null;
            return match==null ? new SampleReturnVO.Pieces(0,List.of())
                    : new SampleReturnVO.Pieces(1,page==1?List.of(new SampleReturnVO.Piece(code,match.color,match.size)):List.of());
        }
        // 逐件码按原行号和行内件序自然排序，其他列同值时始终以原行号升序稳定分页。
        var sort=query.getHeaderSort();
        boolean reverseNumbers=sort!=null && "pieceCode".equals(sort.getField()) && !sort.getAsc();
        Comparator<SampleLine> orderBy=Comparator.comparing(row -> row.seq);
        if (sort!=null && !"pieceCode".equals(sort.getField())) {
            Comparator<SampleLine> labels=Comparator.comparing(row -> "color".equals(sort.getField()) ? row.color : row.size,
                    Comparator.nullsLast(java.text.Collator.getInstance(Locale.CHINA)));
            orderBy=(sort.getAsc() ? labels : labels.reversed()).thenComparing(orderBy);
        } else if (reverseNumbers) orderBy=orderBy.reversed();
        // 片段可能完全位于单号或行号内，也可能跨过最后一个分隔符，后一种要求件序以前缀开头。
        int split=text.lastIndexOf('-')+1;
        String anchor=text.substring(0,split);
        String digits=text.substring(split);
        var matcher=digits.matches("[0-9]{1,18}") ? new SamplePieceNumbers(digits,split>0) : null;
        var result=new ArrayList<SampleReturnVO.Piece>();
        long offset=(page-1)*query.getPageSize();
        long total=0;
        for (var entry:source.entrySet().stream().sorted(Map.Entry.comparingByValue(orderBy)).toList()) {
            var row=entry.getValue();
            String prefix=entry.getKey()+"-";
            boolean whole=prefix.contains(text);
            if (!whole && (matcher==null || !prefix.endsWith(anchor))) continue;
            long limit=row.quantity.longValueExact();
            long count=whole ? limit : matcher.count(limit);
            check(count<=9_007_199_254_740_991L-total,"来源数量过大，请按完整逐件码查询");
            // 跳过之前的匹配区间，只对本页返回的最多 500 个标签反求件序。
            for (long index=Math.max(1,offset-total+1);index<=count && result.size()<query.getPageSize();index++) {
                long rank=reverseNumbers ? count-index+1 : index;
                long serial=whole ? rank : matcher.serial(rank,limit);
                result.add(new SampleReturnVO.Piece(prefix+serial,row.color,row.size));
            }
            total+=count;
        }
        return new SampleReturnVO.Pieces(total,result);
    }

    /** 扫码与手工录入沿用同一校验。先核原单原行的颜色尺码，再拒绝重复和非单件数量。 */
    static Set<String> checkPieceCodes(String number,List<SampleLine> ordered,List<SampleLine> rows) {
        var source=pieceRows(number,ordered);
        var selected=new HashSet<String>();
        for (var row:rows) {
            if (row.pieceCode==null) continue;
            var match=findPiece(source,row.pieceCode);
            check(match!=null && Objects.equals(match.color,row.color) && Objects.equals(match.size,row.size),
                    "逐件码与样品、颜色或尺码不匹配");
            check(BigDecimal.ONE.compareTo(row.quantity)==0,"逐件借样每行限一件");
            check(selected.add(row.pieceCode),"当前借单逐件码重复");
        }
        return selected;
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
            if (k==review) validateAnnotation(row);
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
        if (doc.repairReviewId!=null) read(review,doc.repairReviewId,true);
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

    /** 新增报价时核验生产来源的转单授权、范围、审核版本和款号，已关联的报价不可改款或改挂。 */
    private void bindProduction(SampleKind kind, SampleUpdateDTO input, SampleDocument doc, boolean add) {
        var id = input.getProductionOrderId();
        if (id == null && input.getProductionOrderVersion() == null) {
            verifyProduction(doc, null, false);
            return;
        }
        require(add && kind == quote && id != null && input.getProductionOrderVersion() != null
                && granted("order:productionorder:transfer"));
        doc.productionOrderId = id;
        verifyProduction(doc, input.getProductionOrderVersion(), false);
    }

    /** 编辑或审批既有关联时按当前操作人重新核对生产单范围及款号，不能沿用转入时的授权。 */
    private void verifyProduction(SampleDocument doc, Integer version, boolean voiding) {
        var id = doc.productionOrderId;
        if (id == null) return;
        require(granted("order:productionorder:query") && authorized(quote, "styleId")
                && fields.canView("productionOrderLine", "itemId")
                && List.of("orderNo","status","adjustmentStatus","lines")
                .stream().allMatch(key -> fields.canView("productionOrder", key)));
        RequestUtil.requireOpenRoute(version == null ? "GET /openapi/order/production-order/{id}"
                : "GET /openapi/order/production-order/{id}/transfer-preview");
        var filter = Wrappers.lambdaQuery(TradeOrderEntity.class)
                .eq(TradeOrderEntity::getKind, OrderKind.PRODUCTION_ORDER.name()).eq(TradeOrderEntity::getId, id)
                .eq(version != null, TradeOrderEntity::getVersion, version)
                .in(!voiding, TradeOrderEntity::getStatus, APPROVED, "FINANCED");
        var source = productionOrders.selectOne(scopes.query(filter, OrderKind.PRODUCTION_ORDER.scope,
                TradeOrderEntity::getDepartmentId).last("FOR SHARE"));
        check(source != null && (voiding || !"PENDING".equals(source.getAdjustmentStatus())) && doc.styleId != null
                && productionLines.exists(Wrappers.lambdaQuery(OrderLineEntity.class).eq(OrderLineEntity::getOrderId, id)
                .eq(OrderLineEntity::getItemId, doc.styleId)), "生产订单、款号或审核版本已变更，请重新转入");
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
        bindProduction(k, input, doc, add);
        check(add || previous.productionOrderId == null || Objects.equals(previous.styleId,doc.styleId),
                "生产订单转入的报价不能修改款号");
        Long oldReview=add ? null : previous.repairReviewId;
        boolean changeReview=k==schedule && !Objects.equals(oldReview,doc.repairReviewId);
        if (changeReview) {
            require(granted(review.permission+"dispatch"));
            // 换来源时始终按主键顺序锁定两端，避免两单互换来源时交叉持锁。
            java.util.stream.Stream.of(oldReview,doc.repairReviewId).filter(Objects::nonNull).sorted()
                    .forEach(id -> read(review,id,true));
            if (oldReview!=null) read(order,previous.sourceId,false);
        }
        var stored=add ? List.<SampleLine>of() : children(doc.id);
        // 换来源会释放原标签，不能只检查新订单的授权。
        if (k==loan && !add && !Objects.equals(previous.sourceId,doc.sourceId)
                && stored.stream().anyMatch(row -> row.pieceCode!=null)) {
            require(authorized(loan,"pieceCode") && sourceStyleVisible(read(order,previous.sourceId,false)));
        }
        var rows=merge(k,input,stored,add);
        lockSources(doc,rows);
        validate(k,doc,rows,previous);
        design.validateRequired(k.resource,doc,previous);
        if (add) doc.number=numbers.generateOrderNo(k.number);
        persist(k,doc,add?null:DRAFT);
        if (changeReview) {
            if (oldReview!=null) releaseRepair(oldReview,doc.id);
            if (doc.repairReviewId!=null) check(documents.linkRepair(doc.repairReviewId,doc.id,RequestUtil.getRequestUserId(),DateUtil.now())==1,
                    "返修排期已变化，请刷新重试");
        }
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
    public SampleReturnVO.History returnHistory(Long id,SampleReturnDTO.HistoryQuery query) {
        require(granted(loan.permission+"returnHistory") && authorized(loan,"returnDate") && authorized(loan,"returnQuantity"));
        requireReturnSourceFields();
        // 即使借样记录可看，逐件码仍需同时核对来源单和借出行权限，排序也不能绕过。
        PageUtil.validateHeaders(query);
        if (query.getHeaderFilters()!=null && query.getHeaderFilters().stream().anyMatch(f -> "pieceCode".equals(f.getField()))
                || query.getHeaderSort()!=null && "pieceCode".equals(query.getHeaderSort().getField())) {
            require(authorized(loan,"pieceCode"));
        }
        check(query.getPageNum()>=1 && query.getPageNum()<=1000000 && query.getPageSize()>=1 && query.getPageSize()<=500,
                "请核对归还记录页码和每页条数");
        var doc=read(loan,id,false,true);
        require(sourceStyleVisible(read(order,doc.sourceId,false)));
        var page=lines.returnHistory(new Page<>(query.getPageNum(),query.getPageSize()),id,query);
        // 按归还事件主键回填，分两次归还同一借出行时保留两套独立值。
        design.fillRows(loan.resource,id,"returns",page.getRecords(),row -> Long.valueOf(row.getId()));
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
        // 逐件归还只能核对原码，不改写借出行。原借单没有码时沿用按件数归还。
        var rows=children(doc.id);
        var returned=returnedQuantities(doc.id);
        if (request!=null && request.stream().anyMatch(item -> item.pieceCode()!=null)) {
            require(granted(loan.permission+"scan") && authorized(loan,"pieceCode"));
        }
        var batch=SampleReturns.allocate(rows,returned,request);
        var entries=batch.quantities().entrySet().stream()
                .map(e->new SampleReturnEntry(IdWorker.getId(),e.getKey(),e.getValue())).toList();
        var time=DateUtil.now().withNano(0);
        check(lines.recordReturns(doc.id,doc.version,entries,RequestUtil.getRequestUserId(),time)==entries.size(),
                "归还登记失败，请刷新重试");
        // 分次归还和整单还清走同一必填与权限校验，任何一项失败都回滚原流水。
        saveReturnFields(doc.id,entries,request);
        if (batch.complete()) {
            doc.status=RETURNED;
            doc.returnDate=time.toLocalDate();
        }
    }

    /**
     * 按校验后的借出行主键匹配请求 -> 按真实归还流水主键增量追加 -> 保留历史批次。
     * @param id 已锁定的借单主键
     * @param entries 当前批次服务端分配的归还记录
     * @param request 按借出行提交的归还申请，整单还清时为空
     */
    void saveReturnFields(Long id,List<SampleReturnEntry> entries,List<SampleReturnDTO.Item> request) {
        // 归还行按业务校验后生成，不能使用客户端传入的流水主键或表格行号。
        Map<Long,SampleReturnDTO.Item> byLine=request==null ? Map.of()
                : request.stream().collect(Collectors.toMap(SampleReturnDTO.Item::lineId,item -> item));
        // 归还记录只允许新增，未出现的历史行不删除或迁移。
        var changes=entries.stream().map(entry -> {
            var value=new SampleReturnVO();
            var input=byLine.get(entry.lineId());
            if (input!=null) value.setRowExtensions(input.rowExtensions());
            return value;
        }).toList();
        design.saveRowChanges(loan.resource,id,"returns",changes,Collections.nCopies(entries.size(),null),
                entries.stream().map(SampleReturnEntry::id).toList(),Set.of());
    }

    /** 审核与归还不接受夹带表单。审核时复核来源资格和借出额度，撤销来源须先处理引用单据。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public String transition(SampleKind k,String action,SampleUpdateDTO.Transition input) {
        require(k.transitions().contains(action) && granted(k.permission+action) && authorized(k,"status"));
        var doc=read(k,input.id(),true);
        check(Objects.equals(doc.version,input.version()),"单据版本已更新，请刷新");
        if (k == quote) verifyProduction(doc, null, "void".equals(action));
        String previous=doc.status;
        switch (action) {
            case "approve" -> {
                check(DRAFT.equals(previous),"仅草稿可审核");
                if (k==wage) require(authorized(k,"amount"));
                var rows=children(doc.id);
                lockSources(doc,rows);
                validate(k,doc,rows,null);
                doc.status=APPROVED;
            }
            case "void" -> {
                check(DRAFT.equals(previous) || APPROVED.equals(previous) && k!=loan,"单据无法作废，已借出须办理归还");
                if (k==order) check(!documents.referenced(doc.id),"样品订单已被其他单据使用");
                // 作废逐件草稿同样会释放标签。作废操作独立授权，同时复查标签和来源记录。
                if (k==loan && children(doc.id).stream().anyMatch(row -> row.pieceCode!=null)) {
                    require(authorized(loan,"pieceCode") && sourceStyleVisible(read(order,doc.sourceId,true)));
                }
                if (k==review) check(documents.repairOwner(doc.id)==null,"该评审仍有有效返修排期");
                if (k==schedule && doc.repairReviewId!=null) {
                    require(authorized(schedule,"repairReviewId"));
                    read(review,doc.repairReviewId,true);
                    read(order,doc.sourceId,false);
                    releaseRepair(doc.repairReviewId,doc.id);
                }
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
