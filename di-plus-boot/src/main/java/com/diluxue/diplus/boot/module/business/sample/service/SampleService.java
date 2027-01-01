package com.diluxue.diplus.boot.module.business.sample.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.*;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.context.AuditContext;
import com.diluxue.diplus.base.module.support.audit.context.AuditContextHolder;
import com.diluxue.diplus.base.module.support.audit.event.AuditChangeSourceTypeEnum;
import com.diluxue.diplus.base.module.support.audit.event.AuditFieldChange;
import com.diluxue.diplus.base.module.support.audit.event.DataChangeAuditEventCommand;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.domain.entity.DataChangeLogEntity;
import com.diluxue.diplus.base.module.support.datachangelog.service.DataChangeLogService;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SamplePlanDTO;
import jakarta.annotation.Resource;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.order.dao.OrderLineDao;
import com.diluxue.diplus.boot.module.business.order.domain.dto.TradeOrderAddDTO;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import com.diluxue.diplus.boot.module.business.customer.service.CustomerArchiveService;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.dao.*;
import com.diluxue.diplus.boot.module.business.product.application.dao.ProductApplicationDao;
import com.diluxue.diplus.boot.module.business.product.application.domain.entity.ProductApplicationEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.*;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemPolicyService;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleQueryDTO;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleWageBatchDTO;
import com.diluxue.diplus.boot.module.business.product.pattern.service.ProductPatternService;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.boot.module.business.sample.dao.*;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleUpdateDTO;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleQuoteDTO;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleReturnDTO;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleStockAddDTO;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleStockQueryDTO;
import com.diluxue.diplus.boot.module.business.sample.domain.vo.SampleProcessingVO;
import com.diluxue.diplus.boot.module.business.sample.domain.vo.SampleStockVO;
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
import org.springframework.context.annotation.Lazy;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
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
    @Resource
    private SampleStockService stock;
    @Resource
    @Lazy
    private ProductPatternService patternPricing;
    @Resource
    private SampleDetailDao detailRows;
    private final FieldAccess fields;
    private final PageDesignService design;
    private final DataScopeOperations scopes;
    @Resource
    private TradeOrderDao productionOrders;
    @Resource
    private SupplyDao productionLocks;
    @Resource
    private OrderLineDao productionLines;
    private final DataScopeResolver resolver;
    private final ProductItemDao styles;
    @Resource
    private ProductItemPolicyService itemPolicy;
    private final ProductItemColorDao colors;
    private final ProductItemSizeDao sizes;
    private final ProductItemMaterialDao styleMaterials;
    /** 仅检查报价的反向锁定，不从报价查询返回申请信息。 */
    @Resource
    private ProductApplicationDao productApplications;
    private final MaterialItemDao materials;
    private final CustomerArchiveService customers;
    @Resource
    private PartnerArchiveService partners;
    private final UserDao users;
    private final BizNoUtil numbers;
    @Resource
    private FileService files;
    @Resource
    private AuditEventPublisher publisher;
    @Resource
    private DataChangeLogService logs;
    /** 已关联项目的报价或样品不得脱离原款、客户及项目状态。 */
    @Resource
    private com.diluxue.diplus.boot.module.business.project.dao.ProjectDao projects;
    /** 工作日试排主动选用，历史试排仍按自然日。 */
    @Resource
    private com.diluxue.diplus.boot.module.business.workday.service.WorkdayService workdays;
    /** 审核前可编辑，已借记录必须归还，不能作废逃避占用。 */
    private static final String DRAFT="DRAFT", APPROVED="APPROVED", RETURNED="RETURNED", VOID="VOID";
    /** 工资金额与单价即使有字段权限也单独控制。 */
    private static final Set<String> MONEY=Set.of("amount","price","lineAmount");
    /** 单个样板订单的节点对照一次最多核算五千条计划和报工明细，超出时禁止截断计算。 */
    private static final int MAX_TRACK_ROWS = 5000;
    private static final List<String> REVIEW_PICTURES=List.of("reviewImageId","reviewImage2Id","reviewImage3Id","reviewImage4Id");
    /** 双表在内存中生成，同时限制汇总的意见行数及样衣逐件码数量。 */
    private static final int MAX_EVIDENCE_ROWS=5000;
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
            case "factoryId" -> granted("partner:factory:query") && fields.canView("partnerFactory","name")
                    && fields.canView("partnerFactory","code");
            case "styleId" -> granted("product:item:query") && fields.canView("productItem","code") && fields.canView("productItem","name");
            case "materialId" -> Arrays.stream(MaterialArchive.values()).anyMatch(this::materialAllowed);
            case "nodeId" -> granted("support:dict:query");
            case "orderLineId" -> orderLineAccess(k);
            case "scheduleLineId" -> scheduleLineAccess(k);
            case "repairReviewId" -> granted(review.permission+"query") && authorized(schedule,"sourceId")
                    && List.of("number","status","result","sourceId").stream().allMatch(field -> authorized(review,field));
            case "repairLineId" -> authorized(schedule,"repairReviewId") && authorized(review,"part") && authorized(review,"issue");
            case "pointX","pointY","annotation" -> authorized(review,"reviewImageId");
            case "taskCode" -> k==schedule && authorized(schedule,"number") && authorized(schedule,"lines");
            case "measureSize" -> k==order && authorized(order,"size");
            case "testColor" -> k==review && authorized(review,"sourceId") && authorized(order,"color");
            case "pieceCode" -> k==review ? authorized(review,"sourceId") && authorized(order,"pieceCode")
                    : k==order ? authorized(order,"quantity") && authorized(order,"color") && authorized(order,"size")
                    : k==loan && authorized(loan,"quantity") && authorized(loan,"color")
                    && authorized(loan,"size") && authorized(order,"pieceCode");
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

    /** 执行流程：申请传入已授权的关联键 -> 核实报价操作与字段 -> 仅返回本次可见单号。 */
    public Map<Long,String> applicationQuoteNumbers(Set<Long> ids) {
        // 关联投影不向缺少报价权限的账号透露报价是否存在。
        if (ids.isEmpty() || !granted(quote.permission+"query") || !authorized(quote,"number")
                || !authorized(quote,"styleId")) return Map.of();
        // 开放入口读取关联报价时同样检查应用授权。
        RequestUtil.requireOpenRoute("GET /openapi/sample/quote/{id}");
        // 无需取回价格、客户或明细，不把申请范围当作报价范围。
        var filter=Wrappers.lambdaQuery(SampleDocument.class).select(SampleDocument::getId,SampleDocument::getNumber)
                .eq(SampleDocument::getKind,quote.name()).in(SampleDocument::getId,ids);
        // 键只用于内部回填，外部仅收到授权的报价单号。
        return documents.selectList(scopes.read(filter,quote.scope,SampleDocument::getDepartmentId,SampleDocument::getCreateBy))
                .stream().collect(Collectors.toMap(SampleDocument::getId,SampleDocument::getNumber));
    }

    /** 执行流程：撤回前锁定当前报价 -> 复核状态、款号与客户 -> 任一不符拒绝解除关联。 */
    public void requireVoidedApplicationQuote(Long id, Long styleId, Long customerId) {
        // 状态与双方来源均须有权复核。
        require(authorized(quote,"status") && authorized(quote,"styleId") && authorized(quote,"customerId"));
        // 使用标准报价范围而非本人关联查看权限。
        var source=read(quote,id,true);
        // 作废由报价页面独立授权，送审撤回不修改任何历史报价。
        check(VOID.equals(source.status) && styleId.equals(source.styleId) && customerId.equals(source.customerId),
                "请先在报价单中作废本次送审生成的报价，再撤回送审");
    }

    /** 子行只由已校验的单头主键读取，借还占用附加条件在专用 DAO 汇总。 */
    private List<SampleLine> children(long id) {
        return lines.selectList(Wrappers.lambdaQuery(SampleLine.class).eq(SampleLine::getDocumentId,id).orderByAsc(SampleLine::getSeq));
    }

    /** 按单头和组名加载稳定行，附属行永不参与样品件数查询。 */
    private List<SampleDetail> details(Long id,String section) {
        return detailRows.selectList(Wrappers.lambdaQuery(SampleDetail.class).eq(SampleDetail::getDocumentId,id)
                .eq(SampleDetail::getDetailGroup,section).orderByAsc(SampleDetail::getSeq,SampleDetail::getId));
    }

    /**
     * 按样单、目标款号、物料的顺序加锁，避免与样单编辑或转产反向等待。
     *
     * 执行流程：核对来源授权 -> 锁定已审样单 -> 校验版本与目标款号。
     *
     * @param orderId 来源样品订单
     * @param version 预览时的样单版本
     * @param styleId 同一款号主键
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void lockMaterialSource(Long orderId, Integer version, Long styleId) {
        require(styleId != null && List.of("styleId", "materials", "status").stream().allMatch(key -> authorized(order, key))
                && order.sections().get("materials").stream().allMatch(key -> authorized(order, key)));
        RequestUtil.requireOpenRoute("GET /openapi/sample/order/{id}");
        var doc = read(order, orderId, true);
        check(APPROVED.equals(doc.status) && Objects.equals(version, doc.version) && styleId.equals(doc.styleId),
                "样单已变更或款号不匹配");
        require(sourceStyleVisible(doc));
    }

    /**
     * 款号回拷须在同一事务锁定样单，禁止替换款号、套用已撤审来源或读取不可见物料。
     * @param orderId 来源样品订单
     * @param version 当前版本
     * @param styleId 目标款号
     * @param lineIds 用户选择的用料原行
     * @return 已复核的全部选中样单用料
     */
    @Transactional(propagation=Propagation.MANDATORY)
    public List<SampleDetail> approvedMaterials(Long orderId,Integer version,Long styleId,Set<Long> lineIds) {
        require(lineIds!=null && !lineIds.isEmpty() && lineIds.size()<=500);
        // 单独调用也必须在同一事务核实授权与来源，不能仅信任上层已经预锁。
        lockMaterialSource(orderId, version, styleId);
        var rows=details(orderId,"materials").stream().filter(row -> lineIds.contains(row.id)).toList();
        check(rows.size()==lineIds.size(),"请选择当前样品订单的用料");
        var ids=rows.stream().map(SampleDetail::getMaterialId).collect(Collectors.toSet());
        require(!ids.contains(null) && documents.lockMaterials(ids).size()==ids.size()
                && lookup("materialId",ids,null,true).size()==ids.size());
        return rows;
    }

    /** 查询可用关联项。颜色尺码始终取指定款号或已审样品的记录。 */
    public List<Option> options(SampleKind k, String field, String keyword, Long parent) {
        require(granted(k.permission+"query") && (k.headers.contains(field) || k.columns.contains(field)
                || k==order && (field.equals("materialId") && authorized(order,"materials")
                || field.equals("employeeId") && authorized(order,"crafts")))
                && authorized(k,field));
        if (field.equals("color") || field.equals("size")) {
            if (parent==null) return List.of();
            return variants(k,field,parent).stream().map(name -> new Option(name,name)).toList();
        }
        if (parent!=null && Set.of("styleId","customerId").contains(field)) return lookup(field,Set.of(parent),keyword,true);
        check(!field.equals("workLineId"),"请从已审进度或产能中选择计件行");
        if (field.equals("orderLineId") && k == schedule) return orderLineChoices(parent, keyword);
        check(!SampleAssignments.LINKS.contains(field), "报工配码和任务请从已审样板排期带入");
        if (k==schedule && (field.equals("repairReviewId") || field.equals("repairLineId"))) {
            require(canAssign(field,true) || canAssign(field,false));
            return repairChoices(field,parent,keyword);
        }
        check(!REVIEW_PICTURES.contains(field) && !field.equals("photoId"),"请通过文件管理上传图片");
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
            case "reviewImageId","reviewImage2Id","reviewImage3Id","reviewImage4Id","photoId" ->
                    reviewImages(ids,false).forEach((id,file) -> values.add(new Option(id.toString(),file.getFileName())));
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
            case "factoryId" -> partners.lambdaQuery().select(PartnerArchiveEntity::getId,PartnerArchiveEntity::getName,PartnerArchiveEntity::getCode)
                    .eq(PartnerArchiveEntity::getArchiveType,PartnerArchiveEnum.FACTORY.getValue())
                    .eq(active,PartnerArchiveEntity::getStatus,PartnerArchiveEnum.STATUS_ENABLED)
                    .in(exact,PartnerArchiveEntity::getId,ids)
                    .exists("SELECT 1 FROM partner_factory f WHERE f.id=partner_archive.id AND f.deleted=0")
                    .notExists("SELECT 1 FROM partner_supplier s WHERE s.id=partner_archive.id AND s.deleted=0")
                    .and(filter,q -> q.like(PartnerArchiveEntity::getCode,keyword).or().like(PartnerArchiveEntity::getName,keyword))
                    .orderByDesc(PartnerArchiveEntity::getId).page(new Page<>(1,limit,false)).getRecords()
                    .forEach(row -> values.add(new Option(row.getId().toString(),row.getCode()+" · "+row.getName())));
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

    /** 评审图片预览和工作簿共用文件白名单。 */
    private static boolean reviewFile(FileVO file) {
        return FileFolderTypeEnum.COMMON.equalsValue(file.getFolderType()) && file.getFileType()!=null
                && Set.of("jpg","jpeg","png","webp").contains(file.getFileType().toLowerCase(Locale.ROOT));
    }

    /** 老单按原关联回显，新增绑定复核文件目录、上传权和上传人。 */
    private Map<Long,FileVO> reviewImages(Set<Long> ids,boolean added) {
        if (ids.isEmpty()) return Map.of();
        var result=new HashMap<Long,FileVO>();
        if (added) require(granted("support:file:upload"));
        for (var file:files.getFileListByIds(List.copyOf(ids))) {
            if (!reviewFile(file)) continue;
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

    /** 预览和导出只批查已授权的照片位，同一个文件只查一次。 */
    static Set<Long> pictureIds(List<SampleLine> rows,Collection<String> keys) {
        var ids=new HashSet<Long>();
        var slots=REVIEW_PICTURES.stream().filter(keys::contains).toList();
        for (var row:rows) {
            var bean=new BeanWrapperImpl(row);
            for (var slot:slots) {
                var id=(Long)bean.getPropertyValue(slot);
                if (id!=null) ids.add(id);
            }
        }
        return ids;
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
        var issues = children(id);
        var pieces = new LinkedHashMap<String, SampleLine>();
        if (issues.stream().anyMatch(row -> row.pieceCode != null) && authorized(review, "pieceCode")
                && authorized(schedule, "orderLineId") && fields.canEdit(schedule.resource + "Create", "orderLineId")) {
            var ordered = orderLines(schedule, src.sourceId, true);
            pieces.putAll(pieceRows(sample.number, List.copyOf(ordered.values())));
        }
        return Map.of("id",id.toString(),"number",src.number,"status",src.status,"result",src.result,"version",src.version,
                "sourceId",src.sourceId.toString(),"sourceName",sample.number,
                "lines",issues.stream().map(v -> {
                    var issue = new LinkedHashMap<String, String>();
                    issue.put("id", v.id.toString());
                    issue.put("part", v.part);
                    issue.put("issue", v.issue);
                    var matched = v.pieceCode == null ? null : findPiece(pieces, v.pieceCode);
                    if (matched != null) {
                        issue.put("orderLineId", matched.id.toString());
                        issue.put("orderLineName", SampleAssignments.label(matched));
                    }
                    return issue;
                }).toList());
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

    /** 执行流程：校验报价来源 -> 按款类和记录范围当前读并核实版本 -> 复用可见的款号用料集合。 */
    Set<Long> quoteMaterials(Long styleId, Integer version) {
        require(authorized(quote,"styleId") && authorized(quote,"materialId")
                && fields.canView("productItem","materials"));
        var where=Wrappers.lambdaQuery(ProductItemEntity.class)
                .select(ProductItemEntity::getId, ProductItemEntity::getVersion)
                .eq(ProductItemEntity::getId,styleId).eq(ProductItemEntity::getDisabledFlag,false)
                .isNull(ProductItemEntity::getOwnerSetId);
        // 版本和启用状态必须来自同一条带操作范围的锁定读，不能在另一条快照查询中重取旧版本。
        var item = styles.selectOne(scopes.query(where, DataScopeTypeEnum.PRODUCT_ITEM, ProductItemEntity::getDepartmentId)
                .last("FOR SHARE"));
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

    /** 只有能查原样单、款号、色码和件数的人员能读取配码关联。 */
    private boolean orderLineAccess(SampleKind kind) {
        return (kind == schedule || kind == progress || kind == capacity) && authorized(kind, "sourceId")
                && List.of("lines", "styleId", "color", "size", "quantity").stream().allMatch(key -> authorized(order, key));
    }

    /** 报工只能引用它有权查看的任务。产能没有单独的节点输入，不借此输出隐藏节点。 */
    private boolean scheduleLineAccess(SampleKind kind) {
        return (kind == progress || kind == capacity) && authorized(kind, "orderLineId")
                && granted(schedule.permission + "query") && authorized(kind, "employeeId")
                && List.of("number", "status", "sourceId", "lines", "employeeId", "quantity", "orderLineId").stream()
                .allMatch(key -> authorized(schedule, key))
                && (kind != progress || authorized(schedule, "nodeId") && authorized(progress, "nodeId"));
    }

    /** 原样单详情与排期详情作为开放应用的独立授权对象。 */
    private static void assignmentRoutes(SampleKind kind) {
        RequestUtil.requireOpenRoute("GET /openapi/sample/order/{id}");
        if (kind == progress || kind == capacity) RequestUtil.requireOpenRoute("GET /openapi/sample/schedule/{id}");
    }

    /** 已审样单的原行键由原单读取。严格模式用于新增、核量和转报工，历史投影允许来源已撤审。 */
    private Map<Long, SampleLine> orderLines(SampleKind kind, Long orderId, boolean active) {
        assignmentRoutes(kind);
        require(authorized(kind, "orderLineId"));
        var sample = read(order, orderId, false);
        require(sourceStyleVisible(sample));
        check(!active || APPROVED.equals(sample.status), "请先选择已审核的样品订单");
        return SampleAssignments.ordered(sample.id, children(sample.id));
    }

    /** 来源样单最多五百条，与样单明细同上限，避免只返回前一百条后误选。 */
    private List<Option> orderLineChoices(Long parent, String keyword) {
        if (parent == null) return List.of();
        require(granted(schedule.permission + "add") && fields.canEdit(schedule.resource + "Create", "orderLineId")
                && fields.canEdit(schedule.resource + "Create", "lines")
                || granted(schedule.permission + "update") && fields.canEdit(schedule.resource, "orderLineId")
                && fields.canEdit(schedule.resource, "lines"));
        var word = keyword == null ? "" : keyword.strip().toLowerCase(Locale.ROOT);
        return orderLines(schedule, parent, true).values().stream()
                .map(row -> new Option(row.id.toString(), SampleAssignments.label(row)))
                .filter(option -> word.isEmpty() || option.label().toLowerCase(Locale.ROOT).contains(word)).toList();
    }

    /** 返回该次请求显式选择的已绑定任务，工作号、颜色文字和员工名称都不能替代任务主键。 */
    private static Set<Long> taskKeys(List<SampleLine> rows) {
        return rows.stream().map(row -> row.scheduleLineId).filter(Objects::nonNull).collect(Collectors.toSet());
    }

    /** 按主键顺序锁排期，先于锁原样单，与排期修改、撤审和作废保持同一方向。 */
    private void lockTasks(SampleKind kind, SampleDocument doc, List<SampleLine> rows) {
        var ids = taskKeys(rows);
        if (ids.isEmpty()) return;
        assignmentRoutes(kind);
        require(authorized(kind, "scheduleLineId"));
        var parents = lines.selectList(Wrappers.lambdaQuery(SampleLine.class)
                .select(SampleLine::getId, SampleLine::getDocumentId).in(SampleLine::getId, ids));
        require(parents.size() == ids.size());
        for (var parent : parents.stream().map(SampleLine::getDocumentId).distinct().sorted().toList()) {
            var plan = read(schedule, parent, true);
            require(APPROVED.equals(plan.status) && Objects.equals(plan.sourceId, doc.sourceId));
        }
    }

    /** 计划任务与已授权显示名称。 */
    private record Tasks(Map<Long, SampleLine> rows, Map<String, String> names) {}

    /** 在已审排期和员工可见范围内按真实行主键取任务，写入时已在外层按序锁定单头。 */
    private Tasks tasks(SampleKind kind, Long orderId, Set<Long> ids) {
        require(!ids.isEmpty() && authorized(kind, "scheduleLineId"));
        var rows = lines.selectList(Wrappers.lambdaQuery(SampleLine.class)
                .select(SampleLine::getId, SampleLine::getDocumentId, SampleLine::getSeq, SampleLine::getOrderLineId,
                        SampleLine::getQuantity, SampleLine::getNodeId, SampleLine::getEmployeeId)
                .in(SampleLine::getId, ids));
        var heads = rows.stream().map(SampleLine::getDocumentId).collect(Collectors.toSet());
        if (heads.isEmpty()) return new Tasks(Map.of(), Map.of());
        var q = Wrappers.lambdaQuery(SampleDocument.class).select(SampleDocument::getId, SampleDocument::getNumber)
                .eq(SampleDocument::getKind, schedule.name()).eq(SampleDocument::getStatus, APPROVED)
                .eq(SampleDocument::getSourceId, orderId).in(SampleDocument::getId, heads);
        var authorized = documents.selectList(scopes.query(q, schedule.scope,
                SampleDocument::getDepartmentId, SampleDocument::getCreateBy)).stream()
                .collect(Collectors.toMap(SampleDocument::getId, row -> row));
        var employees = labels(schedule, rows, List.of("employeeId"), false).getOrDefault("employeeId", Map.of());
        var matched = new HashMap<Long, SampleLine>();
        var names = new HashMap<String, String>();
        for (var row : rows) {
            var head = authorized.get(row.documentId);
            if (head == null || row.orderLineId == null || row.employeeId == null
                    || !employees.containsKey(row.employeeId.toString())) continue;
            matched.put(row.id, row);
            names.put(row.id.toString(), SampleAssignments.taskLabel(head, row));
        }
        return new Tasks(matched, names);
    }

    /** 详情仅回显有权读取且实际属于原样单的配码和任务。严格引用不允许把失权绑定降为无键。 */
    private void assignmentNames(SampleKind kind, SampleDocument doc, List<SampleLine> rows,
                                 Map<String, Map<String, String>> names, boolean strict) {
        if (rows.stream().noneMatch(row -> row.orderLineId != null || row.scheduleLineId != null)) return;
        if (!authorized(kind, "orderLineId")) {
            if (strict) require(false);
            return;
        }
        try {
            var ordered = orderLines(kind, doc.sourceId, false);
            var orderNames = new HashMap<String, String>();
            for (var row : rows) {
                if (row.orderLineId == null) continue;
                var source = ordered.get(row.orderLineId);
                if (source == null) {
                    if (strict) require(false);
                    continue;
                }
                orderNames.put(source.id.toString(), SampleAssignments.label(source));
            }
            names.put("orderLineId", orderNames);
            var ids = taskKeys(rows);
            if (ids.isEmpty()) return;
            var matched = tasks(kind, doc.sourceId, ids);
            var taskNames = new HashMap<String, String>();
            for (var row : rows) {
                if (row.scheduleLineId == null) continue;
                var task = matched.rows().get(row.scheduleLineId);
                if (task == null || !Objects.equals(task.orderLineId, row.orderLineId)
                        || !Objects.equals(task.employeeId, row.employeeId) || !ordered.containsKey(task.orderLineId)
                        || kind == progress && !Objects.equals(task.nodeId, row.nodeId)) {
                    if (strict) require(false);
                    continue;
                }
                taskNames.put(task.id.toString(), matched.names().get(task.id.toString()));
            }
            names.put("scheduleLineId", taskNames);
        } catch (BusinessException ex) {
            if (strict || ex.getErrorCode() != UserErrorCode.NO_PERMISSION) throw ex;
            RequestUtil.verifyCurrentSession();
            names.remove("orderLineId");
            names.remove("scheduleLineId");
        }
    }

    /** 逐件码只能匹配该样单的真实行与件序，未扫码的问题不尝试从描述猜测颜色尺码。 */
    private void verifyRepairPieces(SampleDocument doc, List<SampleLine> rows, Map<Long, SampleLine> ordered) {
        if (doc.repairReviewId == null || rows.stream().noneMatch(row -> row.repairLineId != null && row.orderLineId != null)) return;
        var issues = children(doc.repairReviewId).stream().collect(Collectors.toMap(SampleLine::getId, row -> row));
        var pieces = pieceRows(read(order, doc.sourceId, false).number, List.copyOf(ordered.values()));
        for (var row : rows) {
            if (row.repairLineId == null || row.orderLineId == null) continue;
            var issue = issues.get(row.repairLineId);
            check(issue != null, "请选择当前评审的问题");
            if (issue.pieceCode == null) continue;
            RequestUtil.requireOpenRoute("GET /openapi/sample/review/{id}");
            require(authorized(review, "pieceCode"));
            var source = findPiece(pieces, issue.pieceCode);
            check(source != null && source.id.equals(row.orderLineId), "返修问题的逐件码与所选配码行不符");
        }
    }

    /** 双端真实授权与原始样单、任务、有效单据累计同时校验，单纯撤审不要求重新发放任务。 */
    private void verifyAssignments(SampleKind kind, SampleDocument doc, List<SampleLine> rows) {
        if (APPROVED.equals(doc.status) || rows.stream().noneMatch(row -> row.orderLineId != null || row.scheduleLineId != null)) return;
        var ordered = orderLines(kind, doc.sourceId, true);
        require(authorized(kind, "quantity"));
        if (kind == schedule) {
            require(authorized(schedule, "nodeId") && authorized(schedule, "employeeId"));
            verifyRepairPieces(doc, rows, ordered);
            SampleAssignments.assigned(ordered, lines.assigned(doc.sourceId, doc.id, doc.repairReviewId), rows);
        } else {
            var ids = taskKeys(rows);
            var linked = tasks(kind, doc.sourceId, ids);
            require(linked.rows().size() == ids.size()
                    && linked.rows().values().stream().allMatch(task -> ordered.containsKey(task.orderLineId)));
            SampleAssignments.reported(kind, linked.rows(), lines.reported(doc.sourceId, doc.id, kind.name()), rows);
        }
    }

    /** 按记录批量取关联标签，避免列表逐行跨模块查询。 */
    private Map<String,Map<String,String>> labels(SampleKind k, List<?> records, List<String> keys, boolean active) {
        Map<String,Map<String,String>> out=new HashMap<>();
        for (var key:keys) {
            if (!key.endsWith("Id") || SampleAssignments.LINKS.contains(key)) continue;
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

    /** 单价调整和工序复制均走原草稿保存的行归属、动态列、乐观锁和审计流程。 */
    private SampleUpdateDTO quoteChange(SampleDocument doc,Integer version,String action) {
        require(granted(quote.permission+action) && granted(quote.permission+"update")
                && authorized(quote,"status") && authorized(quote,"styleId") && sourceStyleVisible(doc));
        check(DRAFT.equals(doc.status) && Objects.equals(doc.version,version),"请选择当前版本的报价草稿");
        var input=new SampleUpdateDTO();
        input.setId(doc.id);
        input.setVersion(version);
        return input;
    }

    /** 由当前可见、同工艺和采购单位的面辅料含税采购价替换全部行单价。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public String reprice(SampleUpdateDTO.Transition request) {
        var doc=read(quote,request.id(),true);
        var input=quoteChange(doc,request.version(),"reprice");
        require(List.of("materialId","lines","price","quantity","amount").stream().allMatch(key -> authorized(quote,key))
                && fields.canEdit(quote.resource,"price") && fields.canEdit(quote.resource,"lines"));
        var rows=children(doc.id);
        check(!rows.isEmpty(),"请先维护报价用料");
        lockSources(doc,rows);
        var ids=rows.stream().map(SampleLine::getMaterialId).collect(Collectors.toSet());
        var prices=new HashMap<Long,BigDecimal>();
        for (var type:MaterialArchive.values()) {
            if (!materialAllowed(type) || !List.of("processUnitId","purchaseUnitId","purchasePrice").stream()
                    .allMatch(key -> fields.canView(type.resource,key))) continue;
            var where=Wrappers.lambdaQuery(MaterialItemEntity.class)
                    .select(MaterialItemEntity::getId,MaterialItemEntity::getPurchasePrice,
                            MaterialItemEntity::getProcessUnitId,MaterialItemEntity::getPurchaseUnitId)
                    .eq(MaterialItemEntity::getAccessoryFlag,type.accessory()).eq(MaterialItemEntity::getDisabledFlag,false)
                    .in(MaterialItemEntity::getId,ids).orderByDesc(MaterialItemEntity::getId);
            var sources=materials.selectList(scopes.query(where,type.scope,MaterialItemEntity::getDepartmentId));
            if (!sources.isEmpty()) RequestUtil.requireOpenRoute(type.accessory()
                    ? "GET /openapi/material/accessory/{id}" : "GET /openapi/material/item/{id}");
            for (var source:sources) {
                check(source.getPurchaseUnitId()!=null && source.getPurchaseUnitId().equals(source.getProcessUnitId())
                        && source.getPurchasePrice()!=null,"请核对物料采购价，采购与工艺单位必须一致");
                prices.put(source.getId(),source.getPurchasePrice());
            }
        }
        require(prices.keySet().equals(ids));
        input.setLines(rows.stream().map(row -> {
            var line=new SampleUpdateDTO.Item();
            line.setId(row.id);
            line.put("price",prices.get(row.materialId).toPlainString());
            return line;
        }).toList());
        return save(quote,input,false);
    }

    /**
     * 锁定报价草稿 -> 检查工序计价字段及单头工费修改权 -> 整组重算并替换工费 -> 沿用保存流程复核来源和方案。
     * @param request 报价标识与确认时的版本
     * @return 保存后的报价主键，缺权、工序不全或金额越界时回滚
     */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public String applyLabor(SampleUpdateDTO.Transition request) {
        // 先在单据可写范围内锁定当前版本，防止重算时被其他人的工序变更覆盖。
        var doc=read(quote,request.id(),true);
        // 校验独立操作权、草稿状态和款号来源，构造仅包含标识和版本的更新。
        var input=quoteChange(doc,request.version(),"applyLabor");
        // 工价与用量沿用报价明细权限，仅允许在可核对工序和金额时覆盖单头工费。
        require(List.of("crafts","operationName","quantity","price","lineAmount","laborCost","amount").stream()
                .allMatch(key -> authorized(quote,key)) && fields.canEdit(quote.resource,"laborCost"));
        // 仅从已保存的行核算，不接受客户端传入的汇总，也不再次叠加原工费。
        input.put("laborCost",craftCost(details(doc.id,"crafts")).toPlainString());
        // 按单据主键记录操作，不在日志中复制工价与成本。
        log.info("报价单 - 按工序重算工费, 单据标识: {}",doc.id);
        // 原保存流程复核全部用料，重算利润并校验方案金额和扩展列。
        return save(quote,input,false);
    }

    /** 已审样单提供工序快照。仅接受空目标组，禁止覆盖报价已有行或夹带源单自定义内容。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public String copyCrafts(SampleQuoteDTO.CraftCopy request) {
        RequestUtil.requireOpenRoute("GET /openapi/sample/order/{id}");
        var doc=read(quote,request.id(),true);
        var input=quoteChange(doc,request.version(),"copyCrafts");
        var source=read(order,request.sourceId(),true);
        require(List.of("styleId","status","crafts","number").stream().allMatch(key -> authorized(order,key))
                && authorized(quote,"crafts") && fields.canEdit(quote.resource,"crafts") && sourceStyleVisible(source));
        check(APPROVED.equals(source.status) && source.version.equals(request.sourceVersion())
                && doc.styleId.equals(source.styleId),"请重新选择同款已审样品订单");
        check(details(doc.id,"crafts").isEmpty(),"请先清空报价草稿中的工序后再复制");
        var rows=details(source.id,"crafts");
        check(!rows.isEmpty() && rows.size()<=500,"来源需包含 1 至 500 道工序");
        input.setCrafts(rows.stream().map(row -> {
            var item=new SampleUpdateDTO.Item();
            var bean=new BeanWrapperImpl(row);
            for (var key:quote.sections().get("crafts")) {
                // 样单件数不等于每件工序用量，只复制两类工序实际共有的字段。
                if (!order.sections().get("crafts").contains(key)) continue;
                if (!authorized(order,key) || !authorized(quote,key) || !fields.canEdit(quote.resource,key)) continue;
                var value=bean.getPropertyValue(key);
                if (value!=null) item.put(key,value instanceof BigDecimal n ? n.toPlainString() : value.toString());
            }
            return item;
        }).toList());
        return save(quote,input,false);
    }

    /** 已审报价先财审后签名，逆向依次撤回。只能用实际操作人签名。 */
    private void quoteApproval(SampleDocument doc,String action) {
        require(authorized(quote,"amount") && authorized(quote,"financeTime"));
        check(APPROVED.equals(doc.status),"请先审核报价");
        var rows=children(doc.id);
        lockSources(doc,rows);
        validate(quote,doc,rows,null);
        for (var group:quote.sections().keySet()) validateSection(quote,doc,group,details(doc.id,group));
        boolean signing="sign".equals(action) || "unsign".equals(action);
        if (signing) require(authorized(quote,"signedName") && authorized(quote,"signedAt"));
        applyQuoteApproval(doc,action,signing ? RequestUtil.getRequestUser().getUserName() : null);
    }

    /** 先核对签名和财审前置状态，再写入操作人和时间，拒绝重复动作。 */
    static void applyQuoteApproval(SampleDocument doc,String action,String name) {
        check(APPROVED.equals(doc.status),"请先审核报价");
        if ("finance".equals(action) || "unfinance".equals(action)) {
            check("finance".equals(action)==(doc.financeTime==null),"财审状态已变化，请刷新");
            check(doc.signedAt==null,"请先撤销报价签名");
            doc.financeTime="finance".equals(action) ? DateUtil.now().withNano(0) : null;
            return;
        }
        check("sign".equals(action) || "unsign".equals(action),"请选择有效的报价操作");
        boolean signing="sign".equals(action);
        check(doc.financeTime!=null && signing==(doc.signedAt==null),"请核对财审和签名状态");
        check(!signing || name!=null && !name.isBlank() && name.length()<=120,"请先核对签名人姓名");
        doc.signedName=signing ? name : null;
        doc.signedAt=signing ? DateUtil.now().withNano(0) : null;
    }

    /** 单头展示与明细权限分离，不通过列表泄露额外行值。 */
    private List<Map<String,Object>> headers(SampleKind k, List<SampleDocument> records, boolean strict) {
        var keys=new ArrayList<>(k.headers);
        keys.addAll(List.of("number","status","createTime","updateTime"));
        if (k==quote || k==wage) keys.add("amount");
        if (k==loan) keys.add("returnDate");
        if (k==order || k==quote) keys.add("financeTime");
        if (k==quote) keys.addAll(List.of("signedName","signedAt","profitAmount"));
        if (k==order) keys.add("sentTime");
        if (k==review) keys.add("revisionCount");
        if (k==progress) keys.add("closedTime");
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
        require(("lines".equals(section) || kind.sections().containsKey(section))
                && granted(kind.permission+(writing ? "import" : "export")) && authorized(kind,section));
        // 本人关联的展示范围不得用于批量导出或修改预览。
        var document=read(kind,id,false);
        if (writing) {
            require(granted(kind.permission+"update") && authorized(kind,"status") && fields.canEdit(kind.resource,section));
            check(DRAFT.equals(document.status),"请先选择可修改的草稿");
        }
        // 不导出业务正文，工作簿只读取原行主键与获授权动态值。
        if (!"lines".equals(section)) {
            var rows=details(id,section);
            design.fillRows(kind.resource,id,section,rows,SampleDetail::getId);
            new BeanWrapperImpl(document).setPropertyValue(section,rows);
            return document;
        }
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
        if (input.getTaskCode()!=null && !input.getTaskCode().isBlank()) {
            require(k==schedule && authorized(k,"taskCode"));
            var code=input.getTaskCode().strip();
            int split=code.lastIndexOf('-');
            check(split>0 && code.substring(split+1).matches("[1-9][0-9]{0,18}"),"请扫描完整任务条码");
            var lineId=(Long)parse(Long.class,code.substring(split+1),"taskCode");
            q.eq(SampleDocument::getNumber,code.substring(0,split))
                    .exists("SELECT 1 FROM sample_line l WHERE l.document_id=sample_document.id AND l.deleted=0 AND l.id={0}",lineId);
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

    /**
     * 执行流程：接收原汇总请求 -> 关闭逐笔返回开关 -> 按原权限返回可见计划与报工总量。
     * @param orderId 已审核样品订单主键
     * @return 不含报工明细的节点统计
     * @throws BusinessException 来源、状态或汇总权限不足
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<SampleVO.ProgressRow> trackProgress(Long orderId) {
        // 旧调用不要求进度单号权限，也不能附加逐笔数据。
        return trackProgress(orderId, false);
    }

    /**
     * 执行流程：按需核对进度单号及三端权限 -> 筛选各自可见的已审单头 -> 批量读取行和名称 -> 在同一快照中汇总，按需返回逐行报工。
     * 人员或节点不可见时排除该组。配码或排期任务不可见时按原人员和节点归组。只有一侧单据时保留可见的实际件数。
     * @param orderId 已审核样品订单主键
     * @param details 是否把本次查询中的进度单号、行序、日期和件数一并返回
     * @return 可见范围内的节点跟踪表
     * @throws BusinessException 缺权、订单未审核或明细超过限制
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<SampleVO.ProgressRow> trackProgress(Long orderId, boolean details) {
        // 先查进度单号授权，不允许借明细开关试探单号或对应记录是否存在。
        if (details) require(authorized(progress, "number"));
        // 读取双方的明细、人员、件数和业务日期前先核验操作与字段的交集。
        require(granted(progress.permission + "track") && authorized(schedule, "startDate")
                && authorized(schedule, "endDate") && authorized(progress, "date"));
        // 各自的来源、员工、节点同时受样单查询、员工姓名与字典查询限制。
        for (var kind : List.of(schedule, progress)) {
            // 按单据类型分别校验操作及来源字段，不借用某一侧的授权。
            require(granted(kind.permission + "query") && List.of("sourceId", "status", "lines", "nodeId", "employeeId", "quantity")
                    .stream().allMatch(key -> authorized(kind, key)));
        }
        // 开放应用必须同时取得三种来源的详情授权。
        RequestUtil.requireOpenRoute("GET /openapi/sample/order/{id}");
        RequestUtil.requireOpenRoute("GET /openapi/sample/schedule/{id}");
        RequestUtil.requireOpenRoute("GET /openapi/sample/progress/{id}");
        // 已作废或撤审的样单不可再作为进度核对依据。
        var sample = read(order, orderId, false);
        check(APPROVED.equals(sample.status), "请选择已审核的样品订单");
        // 生产订单转入的样品继承原生产订单、款号和调整状态检查，手工样品不受影响。
        verifyProduction(sample, null, false);
        // 单头主键决定明细归属，保留业务日期供查最近上报，不依赖创建时间。
        var sources = new HashMap<Long, SampleDocument>();
        // 排期和上报的部门、本人及关联读取范围独立应用。
        for (var kind : List.of(schedule, progress)) {
            // 仅已审单有效，已关闭的进度仍计入，撤审和作废后自动退出。
            var query = Wrappers.lambdaQuery(SampleDocument.class)
                    .eq(SampleDocument::getSourceId, orderId).eq(SampleDocument::getKind, kind.name())
                    .eq(SampleDocument::getStatus, APPROVED).orderByDesc(SampleDocument::getCreateTime, SampleDocument::getId);
            // 部分用户只能读进度汇总。只在需要且有权展示时选择单号，不读取排期的单头业务日。
            if (kind == schedule) {
                if (authorized(schedule, "number")) {
                    // 任务来源名称需要可见的排期单号。
                    query.select(SampleDocument::getId, SampleDocument::getKind, SampleDocument::getNumber);
                } else {
                    // 没有排期单号权限时仍允许核对可见计划件数。
                    query.select(SampleDocument::getId, SampleDocument::getKind);
                }
            } else if (details) {
                // 已验进度单号权限，报工行取自该单头的业务日期和编号。
                query.select(SampleDocument::getId, SampleDocument::getKind, SampleDocument::getDate, SampleDocument::getNumber);
            } else {
                // 只查汇总时取最近报工日期，数据库投影排除进度单号。
                query.select(SampleDocument::getId, SampleDocument::getKind, SampleDocument::getDate);
            }
            // 明细仅按已获授权的单据读取，严禁来源键为空时放开全表。
            documents.selectList(scopes.read(query, kind.scope, SampleDocument::getDepartmentId, SampleDocument::getCreateBy))
                    .forEach(doc -> sources.put(doc.id, doc));
        }
        // 仅记录订单标识，不记录员工、节点和工作量。
        log.info("样板生产进度 - 核对节点计划与上报, orderId: {}", orderId);
        // 没有已审来源时不执行 IN 查询。
        if (sources.isEmpty()) return List.of();
        // 每张业务单至少一行，先限制单据数，避免大范围 IN 条件。
        check(sources.size() <= MAX_TRACK_ROWS, "单张样品订单的排期与进度记录超过跟踪上限");
        // 在同一事务内先核对总行数，不允许只取前几页作为完整产量。
        check(lines.selectCount(Wrappers.lambdaQuery(SampleLine.class).in(SampleLine::getDocumentId, sources.keySet()))
                <= MAX_TRACK_ROWS, "单张样品订单的排期与进度明细超过跟踪上限");
        // 只读计划日期与整数件数，排除工资、金额、进度百分比及其他无关列。
        var rows = lines.selectList(Wrappers.lambdaQuery(SampleLine.class)
                .select(SampleLine::getId, SampleLine::getDocumentId, SampleLine::getEmployeeId, SampleLine::getNodeId,
                        SampleLine::getStartDate, SampleLine::getEndDate, SampleLine::getQuantity,
                        SampleLine::getSeq, SampleLine::getOrderLineId, SampleLine::getScheduleLineId)
                .in(SampleLine::getDocumentId, sources.keySet()).orderByAsc(SampleLine::getSeq, SampleLine::getId));
        // 两端共享同一节点字典及员工范围，复用批量来源裁剪，不按同名合并。
        var names = labels(progress, rows, List.of("nodeId", "employeeId"), false);
        if (rows.stream().anyMatch(row -> row.orderLineId != null)
                && authorized(progress, "scheduleLineId") && sourceStyleVisible(sample)) {
            SampleAssignments.track(names, rows, sources, SampleAssignments.ordered(sample.id, children(sample.id)));
        }
        // 总量和逐次报工取同一可重复读快照，避免二次取数混入新撤审或其他部门的进度行。
        return progressRows(rows, sources, names, DateUtil.today(), details);
    }

    /**
     * 按节点与员工主键分组 -> 跳过不可见来源 -> 归集排期区间和已报件数 -> 计算可见范围内的达成率。
     * @param rows 已授权的排期和进度行
     * @param sources 主键对应的已审单头
     * @param names 可见的字典和员工名称
     * @param today 上海业务日期
     * @return 只读节点统计，未排期时不计算达成率
     */
    static List<SampleVO.ProgressRow> progressRows(List<SampleLine> rows, Map<Long, SampleDocument> sources,
                                                   Map<String, Map<String, String>> names, LocalDate today) {
        // 原有汇总不携带进度单号、行序或单次报工信息。
        return progressRows(rows, sources, names, today, false);
    }

    /**
     * 执行流程：排除越权或无来源的记录 -> 按真实任务与人员归组 -> 计算计划和进度 -> 明细模式附上按业务日排序的报工行，汇总模式省略该属性。
     * @param rows 原排期和进度记录的明细
     * @param sources 已审且符合本人及部门范围的单头
     * @param names 经员工、节点、配码和任务可见性裁剪的标题
     * @param today 上海业务日期
     * @param details 已核对单号字段后是否同时返回每次上报
     * @return 带可选逐行报工的节点统计
     * @throws BusinessException 可见行件数缺失，不能以零件代替
     */
    static List<SampleVO.ProgressRow> progressRows(List<SampleLine> rows, Map<Long, SampleDocument> sources,
                                                   Map<String, Map<String, String>> names, LocalDate today, boolean details) {
        // 没有可见来源或缺少节点、人员的旧行不参与分组，也不暴露是否存在报工。
        var groups = rows.stream().filter(row -> row.documentId != null && sources.containsKey(row.documentId)
                && row.nodeId != null && row.employeeId != null).collect(Collectors.groupingBy(
                row -> SampleAssignments.group(row, sources.get(row.documentId), names), LinkedHashMap::new, Collectors.toList()));
        // 汇总表只保留双方字段都可见的组，不把人员主键作为展示值。
        var result = new ArrayList<SampleVO.ProgressRow>();
        // 每个组可能只有计划、只有上报或同时存在两方记录。
        for (var entry : groups.entrySet()) {
            // 组内记录只来自同一节点、员工和可见任务。
            var group = entry.getValue();
            // 原始分组键用于读取获准展示的配码与排期任务。
            var key = entry.getKey();
            // 从本组任意一行取得共同的节点和员工主键。
            var first = group.getFirst();
            // 字典项停用或人员不在查看范围时不计入对应工作量。
            var node = names.getOrDefault("nodeId", Map.of()).get(first.nodeId.toString());
            // 授权人员映射不存在时不得以人员主键替代姓名。
            var employee = names.getOrDefault("employeeId", Map.of()).get(first.employeeId.toString());
            if (node == null || employee == null) continue;
            // 取组内最小明细键作为只读表格的唯一行标识。
            var id = first.id;
            // 只有显式逐笔查看才构造明细。汇总请求不分配列表或填充单号。
            List<SampleVO.ProgressReport> reports = details ? new ArrayList<>() : null;
            // 同一员工在同一节点的计划件数与上报件数分别累加。
            var planned = ZERO;
            // 实际产量只统计当前组的逐次报工件数。
            var reported = ZERO;
            // 分段排期只标明起止边界，最近上报取业务日期，不依赖输入顺序。
            LocalDate start = null;
            // 跨段排期取最迟的截止日作为逾期判断边界。
            LocalDate end = null;
            // 最近报工日只按有日期的可见进度单更新。
            LocalDate last = null;
            // 每条已审明细只归集一次，返修不按同名或同日去重。
            for (var row : group) {
                // 根据已授权单头的类型判断计划或完成量。
                var source = sources.get(row.documentId);
                if (row.id < id) id = row.id;
                // 缺失件数不能默认为零。只对已经通过可见性检查的记录报错。
                check(row.quantity != null, "节点件数缺失，请核对可见的已审排期与进度");
                // 计划取最早起日和最迟止日，进度取最后一次报工业务日期。
                if (schedule.name().equals(source.kind)) {
                    // 每个计划分段都有独立工作量。
                    planned = planned.add(row.quantity);
                    if (row.startDate != null && (start == null || row.startDate.isBefore(start))) start = row.startDate;
                    if (row.endDate != null && (end == null || row.endDate.isAfter(end))) end = row.endDate;
                } else {
                    // 进度单件数指本次已完成数量，不累计人工百分数。
                    reported = reported.add(row.quantity);
                    // 历史日期缺失的行保留件数，不以创建时间替代或清空已有的最近日期。
                    if (source.date != null && (last == null || source.date.isAfter(last))) last = source.date;
                    // 不按单号、同人或同日去重。行主键用于前端定位，不能作为缺失单号的展示值。
                    if (reports != null) {
                        // 保留每次报工的真实明细键和原行序，件数以无损十进制文本输出。
                        reports.add(new SampleVO.ProgressReport(row.id.toString(), source.date, source.number, row.seq,
                                row.quantity.stripTrailingZeros().toPlainString()));
                    }
                }
            }
            // 向下保留两位，接近完成不能提前显示为已完成，超量如实显示。
            var rate = planned.signum() == 0 ? null : reported.movePointRight(2)
                    .divide(planned, 2, RoundingMode.DOWN).stripTrailingZeros().toPlainString();
            // 仅未达计划且已过最后截止日的组合标记逾期。
            boolean overdue = end != null && today.isAfter(end) && reported.compareTo(planned) < 0;
            // 单组先按业务日期倒序，再按原单号和行序稳定排列。空日期与空单号置后。
            if (reports != null) {
                reports.sort(Comparator.comparing(SampleVO.ProgressReport::date, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(SampleVO.ProgressReport::number, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(SampleVO.ProgressReport::seq, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(SampleVO.ProgressReport::id));
            }
            // 以十进制字符串跨端传递，避免大件数丢失精度。
            result.add(new SampleVO.ProgressRow(id.toString(), node, employee, start, end, planned.stripTrailingZeros().toPlainString(),
                    reported.stripTrailingZeros().toPlainString(), last, rate, overdue,
                    key.orderLineId() == null ? null : names.get("orderLineId").get(key.orderLineId().toString()),
                    key.taskId() == null ? null : names.get("scheduleLineId").get(key.taskId().toString()), reports));
        }
        return result;
    }

    /** 单据与状态授权核对后，只读当前业务和主键的最近一百条摘要。 */
    @Transactional(readOnly=true)
    public List<SampleVO.History> history(SampleKind kind,Long id) {
        require(granted("support:dataChangeLog:query") && authorized(kind,"status"));
        var doc=read(kind,id,false,true);
        var query=Wrappers.lambdaQuery(DataChangeLogEntity.class)
                .select(DataChangeLogEntity::getOccurTime,DataChangeLogEntity::getOperation)
                .eq(DataChangeLogEntity::getBusinessType,DataChangeLogBusinessTypeEnum.SAMPLE_VALUE)
                .eq(DataChangeLogEntity::getTargetDataId,doc.id)
                .eq(DataChangeLogEntity::getDeleted,0)
                .orderByDesc(DataChangeLogEntity::getOccurTime,DataChangeLogEntity::getId).last("LIMIT 100");
        return logs.list(query).stream().map(row -> new SampleVO.History(row.getOccurTime(),row.getOperation())).toList();
    }

    /** 只允许从常规记录范围中主动带入，不借用本人关联的只读范围。 */
    @Transactional(readOnly=true)
    public Map<String,Object> transferSource(SampleKind k, Long id) {
        if (k==review) return repairPreview(id);
        if (k==order || k==schedule) return referencePreview(k,id);
        require(k==quote ? authorized(quote,"styleId") && authorized(quote,"status")
                && (granted(quote.permission+"add") || granted(quote.permission+"update"))
                : canReadWork(k) && granted(wage.permission+"transfer") && granted(wage.permission+"query")
                && (granted(wage.permission+"add") || granted(wage.permission+"update"))
                && List.of("workLineId","sourceId","employeeId","quantity","workName").stream().allMatch(key -> authorized(wage,key)));
        return project(k,id,false,true);
    }

    /**
     * 样单转外协与后续加工单写入共用的来源校验。首次提交持有样单锁，已有加工单由有效占用保护。
     * @param id 授权的样品订单主键
     * @param creating 预览或首次生成草稿时校验转单权和全公司有效占用
     * @param lock 仅首次生成锁定原单，已有目标锁的编辑不得逆向加锁
     * @return 已审核单头与全部原配码，不带客户、借样标签、价格或动态字段
     */
    public SampleProcessingVO processingSource(Long id, boolean creating, boolean lock) {
        RequestUtil.requireOpenRoute("GET /openapi/sample/order/{id}");
        require((!lock || creating) && (!creating || granted(order.permission+"transferProcess"))
                && List.of("number","status","styleId","factoryId","dueDate","lines","color","size","quantity")
                .stream().allMatch(key -> authorized(order,key)));
        // 不能把经办人可读范围作为样单操作范围，避免通过预览取得越权单据。
        var doc=read(order,id,lock);
        check(APPROVED.equals(doc.status) && doc.version!=null && doc.styleId!=null && doc.dueDate!=null,
                "请选择配码完整的已审核样品订单");
        if (creating) check(!documents.processingTaken(id),"已有有效外协加工单，请先核对原加工单");
        var styles=lookup("styleId",Set.of(doc.styleId),null,true);
        require(styles.size()==1);
        String factoryName=null;
        if (doc.factoryId!=null) {
            // 停用、身份不符和无权工厂不能自动带入，也不能转为未指定。
            var factories=lookup("factoryId",Set.of(doc.factoryId),null,true);
            require(factories.size()==1);
            factoryName=factories.getFirst().label();
        }
        var items=children(id);
        check(!items.isEmpty() && items.size()<=500,"样品订单须有 1 至 500 条配码行");
        var colors=variants(order,"color",doc.styleId);
        var sizes=variants(order,"size",doc.styleId);
        var lines=new ArrayList<SampleProcessingVO.Line>();
        for (var line:items) {
            // 逐行复核归属及启用状态，禁止用相同显示名称合并不同主键。
            check(id.equals(line.documentId) && line.id!=null && line.version!=null && line.quantity!=null
                    && line.quantity.signum()>0 && colors.contains(line.color) && sizes.contains(line.size),
                    "配码行已变化或款色尺码已停用，请核对原单");
            lines.add(new SampleProcessingVO.Line(line.id,line.version,line.color,line.size,line.quantity.toPlainString()));
        }
        return new SampleProcessingVO(doc.id,doc.version,doc.number,doc.dueDate.toString(),
                doc.styleId,styles.getFirst().label(),doc.factoryId,factoryName,List.copyOf(lines));
    }

    /**
     * 外协详情仅在双方授权交集内显示原单号。逆向释放也要复核原样单操作范围，但不要求已停用档案再次启用。
     * @param id 由已授权加工单读取的原样单主键
     * @param reversing 逆向操作使用操作范围，缺权拒绝。详情缺权时省略来源
     * @return 已授权的原单号或空值
     */
    public String processingNumber(Long id, boolean reversing) {
        if (!granted(order.permission+"query") || !authorized(order,"number") || !authorized(order,"status")) {
            require(!reversing);
            return null;
        }
        RequestUtil.requireOpenRoute("GET /openapi/sample/order/{id}");
        if (reversing) return read(order,id,false).number;
        // 无权原单不返回主键及单号，不在错误信息中泄露记录是否存在。
        var options=lookup("sourceId",Set.of(id),null,false);
        return options.isEmpty()?null:options.getFirst().label();
    }

    /**
     * 执行流程：检查查询和来源字段 -> 按操作范围读取单头 -> 核实状态及来源档案。
     * 已转产后的写入也要重新判断样单权限，不能用额外的本人只读范围代替。
     * @param id 样品订单主键
     * @param creating 首次转产需与其他转单、撤审和作废共用原样单锁
     * @return 当前已审样单，仅供转产领域校验
     */
    private SampleDocument productionSource(Long id, boolean creating) {
        // 开放应用必须能读取样品订单，用户还需查看客户、款号及所有配码维度。
        RequestUtil.requireOpenRoute("GET /openapi/sample/order/{id}");
        require(List.of("status","styleId","customerId","lines","color","size","quantity").stream()
                .allMatch(key -> authorized(order,key)));
        // 既有订单有唯一占用保护，原样单不能撤审。编辑和作废不再反向加锁，以免与目标单行锁互相等待。
        var source = read(order,id,creating);
        check(APPROVED.equals(source.status) && source.productionOrderId == null, "仅支持已审且非生产转入的样品订单");
        // 复核款号档案范围和客户可见性，不依赖预览时的权限。
        require(sourceStyleVisible(source) && source.customerId != null
                && !lookup("customerId",Set.of(source.customerId),null,false).isEmpty());
        return source;
    }

    /**
     * 执行流程：校验转产及目标字段 -> 锁定已审样单 -> 对照版本、客户、款号和配码。
     * @param id 样单主键
     * @param version 预览版本
     * @param input 生产订单新增正文
     */
    public void lockForProduction(Long id, Integer version, TradeOrderAddDTO input) {
        lockForProduction(id, version, input, null);
    }

    /**
     * 先按普通转产复核来源和全部配码，再按选择重建生产技术资料并校验固定列。
     * @param id 样品订单主键
     * @param version 样单预览版本
     * @param input 生产订单新增正文
     * @param sampleSections 用户明确选择的样单技术组
     * @return 是否带入样单用料，供生产端按最终生效的阶梯损耗核对整单用量
     */
    public boolean lockForProduction(Long id, Integer version, TradeOrderAddDTO input, String sampleSections) {
        var selected = SampleProductionSections.selected(sampleSections);
        require(selected.stream().allMatch(this::canTransferGroup));
        // 新增所用字段必须在两端均可见且目标可填，禁止绕过预览直接改挂。
        require(canTransferProduction());
        // 同一样单最多一张有效生产订单，已作废或删除的历史关系不计入。
        var source = productionSource(id,true);
        check(Objects.equals(source.version,version), "样品订单版本已变化，请刷新后再转产");
        check(!documents.productionTaken(id), "样品订单已转产，请先核对已有生产订单");
        // 生产数量可以放大，款色、尺码及每个配码的重复行数必须保持一致。
        checkProductionLines(source,children(id),input);
        if (!selected.isEmpty()) {
            var preview = productionSections(source, selected, true);
            require(canTransferProduction());
            SampleProductionSections.verify(selected, preview, input);
        }
        return selected.contains(SampleProductionSections.BOM);
    }

    /**
     * 转产时按样单、主款、物料的顺序复核；预览时不占用任何记录。
     * 所选组必须全部可查看且可新增。未授权、无数据或无法无损转换的组不出现在预览中。
     * @param doc 已审核且在当前范围内的样单
     * @param selected 允许尝试读取的技术组
     * @param lock 提交时复核范围并锁定来源档案
     * @return 仅包含固定映射及已授权物料显示名的技术资料
     */
    private Map<String, List<Map<String, String>>> productionSections(SampleDocument doc, Set<String> selected, boolean lock) {
        var result = new LinkedHashMap<String, List<Map<String, String>>>();
        // 开放应用取得样单详情权限后，还需能建生产单并实际执行转产。
        if (!productionRoute("POST /openapi/order/production-order/sample-transfers")
                || !productionRoute("POST /openapi/order/production-order")) return result;
        if (lock) require(documents.lockStyle(doc.styleId, resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM)) != null);
        var bom = SampleProductionSections.BOM;
        var measurements = SampleProductionSections.MEASUREMENTS;
        boolean carrySizes = selected.contains(measurements) && canTransferGroup(measurements)
                && productionRoute("GET /openapi/product/item/{id}");
        if (selected.contains(bom) && canTransferGroup(bom)) {
            var rows = details(doc.id, "materials");
            if (!rows.isEmpty()) {
                var labels = productionMaterialLabels(rows, lock);
                var materials = SampleProductionSections.materials(doc.styleId, rows, labels);
                if (!materials.isEmpty()) result.put(bom, materials);
            }
        }
        if (carrySizes && canTransferGroup(measurements)) {
            var rows = details(doc.id, "measurements");
            if (!rows.isEmpty()) {
                var enabled = sizes.selectList(Wrappers.lambdaQuery(ProductItemSizeEntity.class)
                        .eq(ProductItemSizeEntity::getItemId, doc.styleId).eq(ProductItemSizeEntity::getDisabledFlag, false));
                var mapped = SampleProductionSections.measurements(doc.styleId, rows, enabled);
                if (!mapped.isEmpty()) result.put(measurements, mapped);
            }
        }
        // 下游开放接口可以进一步收窄字段权，最终响应及提交均以交集为准。
        result.keySet().removeIf(key -> !canTransferGroup(key));
        return result;
    }

    /** 来源预览及保存共用两端字段检查，下游应用授权收窄后再次复核。 */
    private boolean canTransferProduction() {
        return authorized(order,"status") && granted(order.permission+"transferProduction")
                && granted("order:productionorder:query") && granted("order:productionorder:add")
                && fields.canView("productionOrder","lines") && fields.canEdit("productionOrderCreate","lines")
                && fields.canView("productionOrder","partyId") && fields.canEdit("productionOrderCreate","partyId")
                && List.of("styleId","customerId","lines","color","size","quantity").stream().allMatch(key -> authorized(order,key))
                && List.of("itemId","color","sizeName","quantity").stream().allMatch(key ->
                fields.canView("productionOrderLine",key) && fields.canEdit("productionOrderLineCreate",key));
    }

    /** 检查本次请求已生效的样单关联字段及目标新增权限。 */
    private boolean canTransferGroup(String key) {
        return SampleProductionSections.canCarry(key, fields, column -> authorized(order, column));
    }

    /** 分面料和辅料查询，复核档案范围、状态、规格字段及授权，禁止用一种类型的查询权读取另一种。 */
    private Map<Long, String> productionMaterialLabels(List<SampleDetail> rows, boolean lock) {
        var ids = rows.stream().map(SampleDetail::getMaterialId).collect(Collectors.toSet());
        if (ids.contains(null) || rows.size() > 1000) return Map.of();
        if (lock) require(documents.lockMaterials(ids).size() == ids.size());
        var withSpec = rows.stream().filter(row -> row.spec != null && !row.spec.isBlank())
                .map(SampleDetail::getMaterialId).collect(Collectors.toSet());
        var byType = new EnumMap<MaterialArchive, List<MaterialItemEntity>>(MaterialArchive.class);
        for (var type : MaterialArchive.values()) {
            if (!materialAllowed(type)) continue;
            var query = Wrappers.lambdaQuery(MaterialItemEntity.class)
                    .select(MaterialItemEntity::getId, MaterialItemEntity::getCode, MaterialItemEntity::getName)
                    .eq(MaterialItemEntity::getAccessoryFlag, type.accessory()).eq(MaterialItemEntity::getDisabledFlag, false)
                    .in(MaterialItemEntity::getId, ids);
            var visible = materials.selectList(scopes.query(query, type.scope, MaterialItemEntity::getDepartmentId));
            if (visible.isEmpty()) continue;
            if (!productionRoute(type.accessory() ? "GET /openapi/material/accessory/{id}" : "GET /openapi/material/item/{id}")
                    || !materialAllowed(type)) return Map.of();
            byType.put(type, visible);
        }
        var labels = new HashMap<Long, String>();
        for (var type : byType.keySet()) {
            if (!materialAllowed(type)) return Map.of();
            for (var material : byType.get(type)) {
                if (withSpec.contains(material.getId()) && !fields.canView(type.resource, "specifications")) return Map.of();
                labels.put(material.getId(), material.getCode() + " · " + material.getName());
            }
        }
        return labels;
    }

    /** 可选资料缺开放授权时跳过，已失效的会话仍须中断；提交时由整组比对拒绝缺项。 */
    private static boolean productionRoute(String key) {
        try {
            RequestUtil.requireOpenRoute(key);
            return true;
        } catch (BusinessException ex) {
            if (RequestUtil.getOpenAccount() == null || ex.getErrorCode() != UserErrorCode.NO_PERMISSION) throw ex;
            RequestUtil.verifyCurrentSession();
            return false;
        }
    }

    /**
     * 执行流程：检查客户款号 -> 对比色码行多重集合；允许换序和调整生产批量。
     * @param source 已锁定样单
     * @param rows 原始样单配码
     * @param input 生产草稿
     */
    static void checkProductionLines(SampleDocument source, List<SampleLine> rows, TradeOrderAddDTO input) {
        // 不以分隔符拼接业务文本，避免含分隔符的颜色和尺码错误合并。
        check(source.customerId.equals(input.getPartyId()) && !rows.isEmpty() && input.getLines()!=null
                && rows.size()==input.getLines().size(), "样单转产须保留原客户和全部配码");
        // 每行仅可被匹配一次，允许不同数量的同色同码重复行。
        var pairs = new HashMap<List<String>,Integer>();
        for (var row:rows) pairs.merge(Arrays.asList(row.color,row.size),1,Integer::sum);
        for (var line:input.getLines()) {
            // 在同一款号内逐项核对，负值表示提交了额外的配码。
            check(source.styleId.equals(line.getItemId()) && line.getColor()!=null && line.getSizeName()!=null
                    && pairs.merge(List.of(line.getColor(),line.getSizeName()),-1,Integer::sum)>=0,
                    "样单转产不可更换款号、颜色或尺码");
        }
    }

    /**
     * 执行流程：目标已获写权 -> 反查样单操作范围 -> 验证样单状态，撤权时中止写入。
     * @param id 从生产订单关联表取得的样单主键
     */
    public void requireProductionSource(Long id) {
        // 无需重新授予转单动作，但必须保留原样单及来源档案的查询权。
        productionSource(id,false);
    }

    /** 手工参照仅返回目标可新增的可见字段。来源使用操作范围，不能通过个人关联的只读记录派工。 */
    private Map<String,Object> referencePreview(SampleKind k,Long id) {
        var targets=k==order ? List.of(review,schedule,loan,quote) : List.of(progress,capacity);
        var possible=targets.stream().filter(target -> granted(target.permission+"query") && granted(target.permission+"add")
                && authorized(target,"status") && authorized(target,"lines") && fields.canEdit(target.resource+"Create","lines")
                && target.required.stream().allMatch(key -> authorized(target,key) && fields.canEdit(target.resource+"Create",key))).toList();
        boolean production=k==order && canTransferProduction();
        require((production || !possible.isEmpty()) && authorized(k,"status"));
        var doc=read(k,id,false);
        check(APPROVED.equals(doc.status),"请重新选择已审核的来源");
        var head=headers(k,List.of(doc),false).getFirst();
        var permitted=new HashSet<>(List.of("id","version","status"));
        if (k==order) {
            if (possible.stream().anyMatch(target -> target!=quote)) permitted.add("number");
            if (production && head.containsKey("styleId") && head.containsKey("customerId")
                    && (doc.productionOrderId!=null || documents.productionTaken(id))) {
                // 禁止通过样单把生产单转回自身，不泄露原生产单编号。
                permitted.add("productionBlocked");
                head.put("productionBlocked",true);
            } else if (production && head.containsKey("styleId") && head.containsKey("customerId")) {
                var query=Wrappers.lambdaQuery(ProductItemEntity.class).select(ProductItemEntity::getId,
                                ProductItemEntity::getCode,ProductItemEntity::getName)
                        .eq(ProductItemEntity::getId,doc.styleId).eq(ProductItemEntity::getDisabledFlag,false)
                        .isNull(ProductItemEntity::getOwnerSetId);
                var style=styles.selectOne(scopes.query(query,DataScopeTypeEnum.PRODUCT_ITEM,ProductItemEntity::getDepartmentId));
                if (style!=null) {
                    var technical = productionSections(doc, SampleProductionSections.GROUPS, false);
                    if (RequestUtil.getOpenAccount() != null) {
                        // 开放路径的字段交集可能比首次取样单时更窄，先重新裁剪单头再装配配码和预览。
                        require(canTransferProduction());
                        head = headers(k, List.of(doc), false).getFirst();
                        require(head.containsKey("styleId") && head.containsKey("customerId"));
                    }
                    if (!technical.isEmpty()) {
                        permitted.add("sampleTechnical");
                        head.put("sampleTechnical", technical);
                    }
                    permitted.addAll(List.of("styleId","lines"));
                    if (fields.canView("productionOrder","partyId") && fields.canEdit("productionOrderCreate","partyId"))
                        permitted.addAll(List.of("customerId","customerName"));
                    if (fields.canView("productionOrder","deliveryDate") && fields.canEdit("productionOrderCreate","deliveryDate"))
                        permitted.add("dueDate");
                    head.put("lines",children(id).stream().map(line -> {
                        var source=new LinkedHashMap<String,String>();
                        if (fields.canView("productionOrderLine","itemCode")) source.put("itemCode",style.getCode());
                        if (fields.canView("productionOrderLine","itemName")) source.put("itemName",style.getName());
                        source.put("color",line.color);
                        source.put("size",line.size);
                        source.put("quantity",line.quantity.stripTrailingZeros().toPlainString());
                        return source;
                    }).toList());
                }
            }
            if (possible.contains(quote)) {
                permitted.addAll(List.of("styleId","styleName"));
                if (authorized(quote,"customerId") && fields.canEdit(quote.resource+"Create","customerId"))
                    permitted.addAll(List.of("customerId","customerName"));
            }
        } else {
            require(head.containsKey("sourceId") && authorized(schedule,"lines"));
            check(APPROVED.equals(read(order,doc.sourceId,false).status),"请重新选择已审核的样品订单");
            permitted.addAll(List.of("sourceId","sourceName","lines"));
            var rows=children(doc.id);
            var keys = new ArrayList<>(possible.contains(progress)
                    ? List.of("employeeId", "quantity", "nodeId") : List.of("employeeId", "quantity"));
            boolean bound = rows.stream().anyMatch(row -> row.orderLineId != null);
            if (bound) keys.add("orderLineId");
            var names=labels(k,rows,keys,true);
            if (bound) {
                assignmentNames(schedule, doc, rows, names, true);
                require(possible.stream().anyMatch(target -> authorized(target, "scheduleLineId")
                        && fields.canEdit(target.resource + "Create", "scheduleLineId")
                        && fields.canEdit(target.resource + "Create", "orderLineId")));
            }
            // 只有能查看任务条码并能在生产记录中登记工作号时才提供预填值。
            boolean carryCode=authorized(schedule,"taskCode") && possible.stream().anyMatch(target ->
                    authorized(target,"workCode") && fields.canEdit(target.resource+"Create","workCode"));
            head.put("lines",rows.stream().map(row -> {
                var output=visible(k,row,keys,names,false);
                output.remove("id");
                if (row.orderLineId != null) {
                    // 已绑定任务不可因字段或来源失权退化为无来源的手工报工。
                    require(output.containsKey("orderLineId") && output.containsKey("employeeId") && output.containsKey("quantity"));
                    output.put("scheduleLineId", row.id.toString());
                    output.put("scheduleLineName", SampleAssignments.taskLabel(doc, row));
                }
                if (carryCode) output.put("taskCode",doc.number+"-"+row.id);
                return output;
            }).toList());
        }
        head.keySet().retainAll(permitted);
        return head;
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
                // 进度和产能可能登记同一份工作，预览排除另一入口已占用的工作号。
                var claimed=claimedWork(rows.stream().map(row -> workKey(doc.sourceId,row.employeeId,row.workCode))
                        .filter(Objects::nonNull).collect(Collectors.toSet()),0L);
                rows=rows.stream().filter(r -> !occupied.contains(r.id)
                        && (r.workCode==null || !claimed.contains(workKey(doc.sourceId,r.employeeId,r.workCode)))).toList();
            }
            var keys=new ArrayList<>(k.columns);
            if (k==wage || k==quote) keys.add("lineAmount");
            // 展示时共用一次文件批查，不泄露上传者、存储键等内部字段。
            if (strict && k==review) keys.removeAll(REVIEW_PICTURES);
            var slots=k==review && !strict ? REVIEW_PICTURES.stream().filter(key -> authorized(review,key)).toList() : List.<String>of();
            var images=slots.isEmpty() ? Map.<Long,FileVO>of() : reviewImages(pictureIds(rows,slots),false);
            var names=labels(k,rows,keys.stream().filter(key -> !REVIEW_PICTURES.contains(key)).toList(),transfer);
            if (!transfer) assignmentNames(k, doc, rows, names, strict);
            var fileNames=images.values().stream().collect(Collectors.toMap(v -> v.getId().toString(),FileVO::getFileName));
            for (var slot:slots) names.put(slot,fileNames);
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
                // 未获授权的损耗率不可作为零损耗复制，避免净用量被当作已含损耗用量。
                if (transfer && k==quote && row.lossRate!=null && row.lossRate.signum()>0 && !authorized(k,"lossRate"))
                    dataRow.remove("quantity");
                if (k==schedule && authorized(schedule,"taskCode")) dataRow.put("taskCode",doc.number+"-"+row.id);
                if (k==review) {
                    if (!result.containsKey("sourceId")) dataRow.remove("pieceCode");
                    if (!dataRow.containsKey("reviewImageId")) dataRow.keySet().removeAll(List.of("pointX","pointY","annotation"));
                    for (var slot:slots) {
                        if (dataRow.containsKey(slot)) {
                            dataRow.put(slot.substring(0,slot.length()-2),images.get(Long.valueOf(dataRow.get(slot).toString())));
                        }
                    }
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
        if (!transfer) for (var entry:k.sections().entrySet()) {
            var group=entry.getKey();
            if (!authorized(k,group)) continue;
            var rows=details(id,group);
            var projected=new ArrayList<>(entry.getValue());
            if (strict) projected.remove("photoId");
            if (k==order && !result.containsKey("styleId")) projected.remove("measureSize");
            if (k==review && (!result.containsKey("sourceId") || !authorized(review,"testColor")
                    || !sourceStyleVisible(read(order,doc.sourceId,false)))) projected.remove("testColor");
            var names=labels(k,rows,projected,false);
            design.fillRows(k.resource,id,group,rows,SampleDetail::getId);
            var images=!strict && "pictures".equals(group) && authorized(k,"photoId")
                    ? reviewImages(rows.stream().map(SampleDetail::getPhotoId).filter(Objects::nonNull).collect(Collectors.toSet()),false)
                    : Map.<Long,FileVO>of();
            result.put(group,rows.stream().map(row -> {
                var data=visible(k,row,projected,names,strict);
                // 只有工序组及两个输入和行金额均可见时才返回工费，历史参考行保持空白。
                if (k==quote && "crafts".equals(group) && data.containsKey("quantity") && data.containsKey("price")
                        && authorized(quote,"lineAmount")) {
                    data.put("lineAmount",craftAmount(row).stripTrailingZeros().toPlainString());
                }
                if ("schemes".equals(group) && authorized(quote,"amount")
                        && data.containsKey("currency") && data.containsKey("exchangeRate")) {
                    var price=schemePrice(doc.amount,row);
                    if (authorized(quote,"schemePrice")) data.put("schemePrice",price.stripTrailingZeros().toPlainString());
                    if (authorized(quote,"schemeTotal") && data.containsKey("projectQty"))
                        data.put("schemeTotal",amount(price.multiply(row.projectQty)).stripTrailingZeros().toPlainString());
                }
                if (data.containsKey("photoId") && !strict) data.put("photo",images.get(row.photoId));
                data.put("rowExtensions",row.rowExtensions==null ? Map.of() : row.rowExtensions);
                return data;
            }).toList());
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
            var previousCodeOwner=row.sourceId;
            var previousImage=row.reviewImageId;
            var previousExtras=new Long[]{row.reviewImage2Id,row.reviewImage3Id,row.reviewImage4Id};
            var previousRepair=row.repairLineId;
            // 未扫码的历史借样行继续按件数填写，变更已绑定标签另验扫码操作权。
            var previousCode=row.pieceCode;
            var assignment = new SampleLine();
            if (k == schedule || k == progress || k == capacity) BeanUtils.copyProperties(row, assignment);
            patch(k,row,item.getValues(),add);
            SampleAssignments.changed(k, assignment, row);
            // 手工工资移到其他样品时会改变占用范围，不能通过只改样品绕过工作号授权。
            if (k==wage && row.workCode!=null && !Objects.equals(previousCodeOwner,row.sourceId))
                require(authorized(k,"workCode") && fields.canEdit(k.resource+(add?"Create":""),"workCode"));
            if (!Objects.equals(previousRepair,row.repairLineId)) require(granted(review.permission+"dispatch"));
            if (k==review) {
                var extras=new Long[]{row.reviewImage2Id,row.reviewImage3Id,row.reviewImage4Id};
                for (int i=0;i<extras.length;i++) {
                    if (extras[i]!=null && !extras[i].equals(previousExtras[i])) newImages.add(extras[i]);
                }
            }
            if (!Objects.equals(previousImage,row.reviewImageId)) {
                if (row.reviewImageId!=null) newImages.add(row.reviewImageId);
                // 换图后不能关联未经授权的旧批注。
                if (row.annotation!=null) require(authorized(review,"annotation") && fields.canEdit(k.resource+(add?"Create":""),"annotation"));
                if (row.pointX!=null || row.pointY!=null) require(List.of("pointX","pointY").stream().allMatch(key ->
                        authorized(review,key) && fields.canEdit(k.resource+(add?"Create":""),key)));
            }
            if (k==loan && !Objects.equals(previousCode,row.pieceCode)) require(granted(loan.permission+"scan"));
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
            if (coded && k==loan) require(granted(loan.permission+"scan"));
            require(k.columns.stream().filter(key -> linked || !key.equals("workLineId"))
                    .filter(key -> !key.equals("workCode") || existing.values().stream().anyMatch(row -> row.workCode!=null))
                    .filter(key -> coded || !key.equals("pieceCode"))
                    .filter(key -> !key.equals("orderLineId") || existing.values().stream().anyMatch(row -> row.orderLineId != null))
                    .filter(key -> !key.equals("scheduleLineId") || existing.values().stream().anyMatch(row -> row.scheduleLineId != null))
                    .filter(key -> !key.equals("lossRate") || existing.values().stream().anyMatch(row -> row.lossRate!=null))
                    .filter(key -> !key.equals("teamName") || existing.values().stream().anyMatch(row -> row.teamName!=null))
                    .filter(key -> !key.equals("repairLineId") || existing.values().stream().anyMatch(row -> row.repairLineId!=null))
                    .filter(key -> !REVIEW_PICTURES.contains(key) && !Set.of("annotation","pointX","pointY").contains(key)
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
                if (key.endsWith("Id") && value!=null && !SampleAssignments.LINKS.contains(key))
                    require(items.getOrDefault(key,Map.of()).containsKey(value.toString()));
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
            if (doc.factoryId!=null) partners.referenceName(PartnerArchiveEnum.FACTORY,doc.factoryId);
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
        if (k==wage) {
            // 工资单头可单独提交。已有手工占用时须先移除原行，避免只换员工留下旧占用。
            if (previous!=null && !Objects.equals(previous.employeeId,doc.employeeId))
                check(rows.stream().noneMatch(row -> row.id!=null && row.workCode!=null),
                        "变更计件员工前请移除已占用的工作行");
            validateWork(doc,rows);
        }
        if (k==review && rows.stream().anyMatch(row -> row.pieceCode!=null)) {
            require(authorized(review,"pieceCode"));
            var source=read(order,doc.sourceId,false);
            require(sourceStyleVisible(source));
            var codes=pieceRows(source.number,children(source.id));
            check(rows.stream().allMatch(row -> row.pieceCode==null || findPiece(codes,row.pieceCode)!=null),
                    "逐件码不属于当前样品订单，请重新扫码");
        }
        if (k==schedule) {
            // 审核只认当前草稿原占用，不能用审核动作重新抢占已丢失的来源。
            boolean alreadyLinked=doc.id!=null && (previous==null || Objects.equals(previous.repairReviewId,doc.repairReviewId));
            checkDispatch(doc.id,doc.sourceId,doc.repairReviewId,
                    rows.stream().map(SampleLine::getRepairLineId).filter(Objects::nonNull).collect(Collectors.toSet()),alreadyLinked);
        }
        if (k == schedule || k == progress || k == capacity) verifyAssignments(k, doc, rows);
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
            // 评审不接受手填件数。扫码意见对应一件样衣，移除条码后清空派生值，保持与逐件码数据库约束一致。
            if (k==review) row.quantity=row.pieceCode==null?null:BigDecimal.ONE;
            if (row.quantity!=null) {
                check(row.quantity.signum()>0,"数量必须大于零");
                if (k!=quote) check(row.quantity.stripTrailingZeros().scale()<=0,"件数须为整数");
            }
            if (k==schedule) check(!row.endDate.isBefore(row.startDate),"结束日期不能早于开始日期");
            if (k==review) validateAnnotation(row);
            if (k==progress) check(row.progress.compareTo(BigDecimal.valueOf(100))<=0,"进度不能超过 100%");
            if (k==capacity) check(row.hours.signum()>0 && row.hours.compareTo(BigDecimal.valueOf(24))<=0,"工时应大于零且不超过 24 小时");
            if (k==quote || k==wage) {
                var usage=row.quantity;
                if (k==quote && row.lossRate!=null) {
                    check(row.lossRate.signum()>=0 && row.lossRate.compareTo(BigDecimal.valueOf(100))<=0,"损耗率须在 0 到 100 之间");
                    usage=usage.multiply(BigDecimal.ONE.add(row.lossRate.movePointLeft(2)));
                }
                row.lineAmount=amount(usage.multiply(row.price));
                sum=sum.add(row.lineAmount);
            }
        }
        if (k==wage) doc.amount=amount(sum);
        if (k==quote) {
            var cost=sum.add(Objects.requireNonNullElse(doc.laborCost,ZERO)).add(Objects.requireNonNullElse(doc.otherCost,ZERO));
            doc.amount=amount(cost.multiply(BigDecimal.ONE.add(Objects.requireNonNullElse(doc.profitRate,ZERO).movePointLeft(2))));
            doc.profitAmount=amount(doc.amount.subtract(cost));
        }
    }

    /**
     * 核实每件用量及人民币工价 -> 乘积按报价精度四舍五入，参考工时不参与金额。
     * @param row 本报价的一道工序
     * @return 单件工费，缺值、非正用量或金额越界时拒绝
     */
    private static BigDecimal craftAmount(SampleDetail row) {
        // 允许明确的零工价，缺价不能按免费处理。
        check(row.quantity!=null && row.quantity.signum()>0 && row.price!=null && row.price.signum()>=0,
                "请为每道报价工序填写正数用量和非负工价");
        // 保存、展示及汇总使用相同的行级精度。
        return amount(row.quantity.multiply(row.price));
    }

    /**
     * 排除空组 -> 逐道核算单件工费 -> 汇总并复核单头存储范围。
     * @param rows 当前版本全部报价工序
     * @return 人民币工费合计，任一行无法计价时拒绝覆盖原工费
     */
    static BigDecimal craftCost(List<SampleDetail> rows) {
        // 尚未维护工序的旧草稿不得被误清零。
        check(!rows.isEmpty(),"请先保存报价工序");
        // 先逐行舍入再合计，使结果与明细表可见金额一致。
        return amount(rows.stream().map(SampleService::craftAmount).reduce(ZERO,BigDecimal::add));
    }

    /** 以人民币为基准，先取八位小数方案单价，再乘报价件数检查总额上限。 */
    static BigDecimal schemePrice(BigDecimal base,SampleDetail scheme) {
        check(CURRENCIES.contains(scheme.currency),"请填写有效的三位大写币种代码");
        check(scheme.exchangeRate.signum()>0 && (!"CNY".equals(scheme.currency)
                || scheme.exchangeRate.compareTo(BigDecimal.ONE)==0),"汇率须大于零，人民币汇率必须为 1");
        check(scheme.projectQty.signum()>0 && scheme.projectQty.stripTrailingZeros().scale()<=0,"报价件数须为正整数");
        var price=amount(base.divide(scheme.exchangeRate,8,RoundingMode.HALF_UP));
        amount(price.multiply(scheme.projectQty));
        return price;
    }

    /** 排除无实际币种的占位代码和测试代码。 */
    private static final Set<String> CURRENCIES=java.util.Currency.getAvailableCurrencies().stream()
            .map(java.util.Currency::getCurrencyCode).filter(code -> !"XXX".equals(code) && !"XTS".equals(code))
            .collect(Collectors.toUnmodifiableSet());

    /** 计算值入库前检查整数边界，防止数据库隐式截断。 */
    private static BigDecimal amount(BigDecimal raw) {
        var result=raw.setScale(8,RoundingMode.HALF_UP);
        check(result.precision()<=26,"计算金额超过支持范围");
        return result;
    }

    /** 执行流程：锁定业务来源 -> 复核当前款号范围和阶段 -> 按原稳定顺序锁定员工与物料。 */
    private void lockSources(SampleDocument doc,List<SampleLine> rows) {
        if (!APPROVED.equals(doc.status) && (progress.name().equals(doc.kind) || capacity.name().equals(doc.kind))) {
            lockTasks(SampleKind.valueOf(doc.kind), doc, rows);
        }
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
        // 与转款、删除入口互斥，锁内检查原始范围和真实阶段，不使用只读关联权限。
        if (doc.styleId != null) require(documents.lockStyle(doc.styleId, resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM)) != null);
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

    /**
     * 按工作单顺序加锁 -> 逐单核准来源及完整性 -> 按员工归集 -> 使用原计薪事务保存，任一来源重复整批回滚。
     * @param batch 已审样板生产记录、工价和核算日期
     * @return 新建的工资草稿，绝不覆盖已计薪历史
     */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public List<String> wageBatch(SampleWageBatchDTO batch) {
        // 复核入口权限和金额可见性，避免绕过常规转单权限。
        require(List.of("batch","query","add","amount","transfer").stream().allMatch(a -> granted(wage.permission+a))
                && authorized(wage,"price") && authorized(wage,"amount"));
        // 同一员工在一次批量引入中只生成一张工资单。
        var drafts=new TreeMap<Long,SampleUpdateDTO>();
        // 合并前剔除重复单头，避免按同一来源行重复计价。
        var seen=new HashSet<Long>();
        // 限制整批行数，避免一次请求长时间占用来源锁。
        int count=0;
        for (var src:batch.sources().stream().sorted(Comparator.comparing(SampleWageBatchDTO.Source::id)).toList()) {
            // 先验证来源路由及查看权，再获取真实工序和产量。
            require(canReadWork(src.kind()) && authorized(src.kind(),"lines"));
            RequestUtil.requireOpenRoute("GET /openapi/sample/"+src.kind().name()+"/{id}");
            check(seen.add(src.id()),"同一生产记录不能重复引入");
            // 只接受当前版本的已审来源。
            var source=read(src.kind(),src.id(),true);
            check(APPROVED.equals(source.status) && Objects.equals(source.version,src.version()),"生产记录状态或版本已变化");
            // 来源有任何一行不可读时整单拒绝，禁止悄悄少计。
            var rows=children(source.id);
            count+=rows.size();
            check(!rows.isEmpty() && count<=500,"请选择有明细的生产记录，每批最多 500 行");
            var work=workSources(rows.stream().map(SampleLine::getId).collect(Collectors.toSet()));
            require(work.size()==rows.size());
            // 版单仅提供本批工资草稿的单价，产量和人员仍逐行复核实际进度。
            var prices = batchPrices(src, source);
            for (var row:rows) {
                // 员工来自实际生产行，不接受客户端改挂。
                var draft=drafts.computeIfAbsent(row.employeeId,employee -> {
                    // 沿用工资草稿表单契约，后续 save 逐字段校验。
                    var created=new SampleUpdateDTO();
                    created.put("date",batch.date().toString());
                    created.put("employeeId",employee.toString());
                    created.setLines(new ArrayList<>());
                    return created;
                });
                // 冻结来源的工序、员工、样品单和数量，核准价格按来源单填写。
                var item=new SampleUpdateDTO.Item();
                item.put("workLineId",row.id.toString());
                item.put("sourceId",source.sourceId.toString());
                item.put("workName",work.get(row.id).workName());
                item.put("quantity",row.quantity.toPlainString());
                // 未命中或歧义节点禁止自动代入其他价格。
                item.put("price", batchPrice(src, work.get(row.id).workName(), prices).toPlainString());
                draft.getLines().add(item);
            }
        }
        // 保存路径会重验计件行占用，事务提交后才投递各工资单审计。
        return drafts.values().stream().map(draft -> save(wage,draft,true)).toList();
    }

    /** 区分手填和版单计价 -> 按原订单核对款号 -> 仅保留样板节点字典中唯一对应的已审核单价。 */
    private Map<String, BigDecimal> batchPrices(SampleWageBatchDTO.Source src, SampleDocument source) {
        // 手填与版单模式不能混用，防止版单失效后意外采用客户端报价。
        if (!usesPattern(src)) return Map.of();
        // 复核关联样品单、款号权限及记录范围，应用必须拥有样品订单详情。
        require(granted("sample:wage:pattern") && authorized(order, "styleId") && authorized(order, "status"));
        RequestUtil.requireOpenRoute("GET /openapi/sample/order/{id}");
        var sample = read(order, source.sourceId, true);
        check(APPROVED.equals(sample.status) && sample.styleId != null, "需要已审核且有款号的样品订单");
        // 版单保存工艺节点名，生产行使用字典主键，重名时禁止推定对应关系。
        var counts = documents.nodes().stream().collect(Collectors.groupingBy(Option::label, Collectors.counting()));
        // 版单服务在同一事务内检查策略、授权、版次、工时和来源锁。
        return patternPricing.wagePrices(src.patternId(), src.patternVersion(), sample.styleId).entrySet().stream()
                .filter(entry -> counts.getOrDefault(entry.getKey(), 0L) == 1L)
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    /** 按是否实际提交版次判定模式 -> 排除不完整版本和没有工艺节点的产能来源。 */
    static boolean usesPattern(SampleWageBatchDTO.Source src) {
        // 同一生产单只允许一个计价来源。
        if (src.price() != null) {
            check(src.patternId() == null && src.patternVersion() == null, "手填工价与版单取价只能选择一种");
            return false;
        }
        // 手填单价为空时，必须显式选择完整的版单版本。
        check(src.kind() == progress && src.patternId() != null && src.patternVersion() != null, "请核准工价或为样板进度选择已审版单");
        return true;
    }

    /** 按生产节点原名取工价 -> 校验工资单价精度和上限，禁止零价、漏行或改按整件合计计费。 */
    static BigDecimal batchPrice(SampleWageBatchDTO.Source src, String node, Map<String, BigDecimal> prices) {
        // 版单的同节点多动作只计一次合价，手填仍按生产单统一取价。
        var price = src.price() == null ? prices.get(node) : src.price();
        check(price != null && price.signum() > 0 && price.precision() - price.scale() <= 10 && price.scale() <= 8,
                "请核对版单节点名称、字典重名及工价，每个进度节点须有唯一有效正工价");
        return price;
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

    /** 仅在确有共同工作号时跨单识别，不按人员、日期或产量猜测历史归属。 */
    private static String workKey(Long orderId,Long employeeId,String code) {
        if (code==null) return null;
        check(orderId!=null && employeeId!=null,"填写计件工作号时必须指定样品订单与员工");
        return orderId+":"+employeeId+":"+code;
    }

    /** 持有订单锁时批量取回占用交集，不返回其他工资单的记录或人员信息。 */
    private Set<String> claimedWork(Set<String> keys,long exclude) {
        return keys.isEmpty() ? Set.of() : lines.claimedWork(keys,exclude);
    }

    /** 计件单价由用户独立核准，锁定来源后逐行校验已审数据和跨单占用。 */
    private void validateWork(SampleDocument doc,List<SampleLine> rows) {
        var ids=rows.stream().map(SampleLine::getWorkLineId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (!ids.isEmpty())
            require(List.of("workLineId","sourceId","employeeId","quantity","workName").stream().allMatch(key -> authorized(wage,key)));
        long exclude=doc.id==null?0L:doc.id;
        checkWork(doc,rows,workSources(ids),ids.isEmpty() ? Set.of() : lines.occupied(ids,exclude));
        var keys=rows.stream().map(SampleLine::getActiveWorkKey).filter(Objects::nonNull).collect(Collectors.toSet());
        check(claimedWork(keys,exclude).isEmpty(),"同一样品和员工的计件工作号已占用，请核对进度、产能及手工工资");
    }

    /** 不允许将同一进度行或产能行记给其他人、跨订单拆分或重复记账。 */
    static void checkWork(SampleDocument doc,List<SampleLine> rows,Map<Long,WorkSource> sources,Set<Long> occupied) {
        var used=new HashSet<>(occupied);
        var claimed=new HashSet<String>();
        for (var row:rows) {
            // 带入记录始终读取原生产行，不能用客户端工作号替换已审核的工作。
            if (row.workLineId==null) {
                row.activeWorkKey=workKey(row.sourceId,doc.employeeId,row.workCode);
                check(row.activeWorkKey==null || claimed.add(row.activeWorkKey),"同一样品和员工的计件工作号在本单重复");
                continue;
            }
            check(row.workCode==null,"带入行使用原生产记录的工作号，请勿另填手工工作号");
            var source=sources.get(row.workLineId);
            require(source!=null);
            check(used.add(row.workLineId),"计件来源已被占用或在本单重复，请重新选择");
            check(Objects.equals(doc.employeeId,source.line.employeeId) && Objects.equals(row.sourceId,source.document.sourceId)
                    && source.line.quantity.compareTo(row.quantity)==0 && Objects.equals(row.workName,source.workName),
                    "计件员工、样品订单、工作内容和数量须与来源一致");
            row.activeWorkLineId=row.workLineId;
            row.activeWorkKey=workKey(row.sourceId,doc.employeeId,source.line.workCode);
            check(row.activeWorkKey==null || claimed.add(row.activeWorkKey),"同一样品和员工的计件工作号在本单重复");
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
    private void persistLines(SampleKind k,SampleDocument doc,List<SampleLine> stored,List<SampleLine> rows,boolean add,
                              Set<Long> refreshRows) {
        var oldKeys=rows.stream().map(SampleLine::getId).toList();
        var removed=stored.stream().map(SampleLine::getId).filter(id -> !oldKeys.contains(id)).toList();
        if (refreshRows != null) {
            // 仅刷新已确认报价行，禁止删除、重排或借此触碰其余原行版本。
            check(k == quote && !add && removed.isEmpty() && rows.size() >= stored.size()
                    && oldKeys.subList(0, stored.size()).equals(stored.stream().map(SampleLine::getId).toList()),
                    "刷新生产用料时原报价行顺序已变化");
        }
        if (k==wage && !removed.isEmpty()) lines.releaseWork(doc.id);
        if (!removed.isEmpty()) check(lines.deleteByIds(removed)==removed.size(),"删除明细时版本已变化");
        for (var row:rows) {
            row.documentId=doc.id;
            if (row.id==null) {
                row.version=0;
                row.deleted=false;
                check(lines.insert(row)==1,"新建明细失败");
            } else if (refreshRows == null || refreshRows.contains(row.id)) {
                check(lines.updateById(row)==1,"明细已变化，请刷新");
            }
        }
        if (k==wage) {
            // 只有提交完整工资明细才重建本单占用，允许两行交换工作号，行主键或工作号冲突整单回滚。
            if (!add) lines.releaseClaims(doc.id);
            var claimed=rows.stream().filter(row -> row.activeWorkKey!=null).toList();
            if (!claimed.isEmpty()) check(lines.claimWork(doc.id,claimed,RequestUtil.getRequestUserId(),DateUtil.now())==claimed.size(),
                    "工作号占用发生变化，请重新核对计件记录");
        }
        design.saveRows(k.resource,doc.id,"lines",rows,oldKeys,rows.stream().map(SampleLine::getId).toList(),add);
    }

    /**
     * 冻结本次实际动作及版本，沿用异步审计入口。批量新增共用外层事务，任意失败均不投递成功日志。
     * @param doc 持久化后的单头
     * @param action 经当前单据白名单校验的动作
     * @param previous 原状态，新建时为空
     */
    void audit(SampleDocument doc,String action,String previous) {
        String operation=switch (action) {
            case "add" -> "新建";
            case "update" -> "修改";
            case "refreshProduction" -> "按生产单刷新用料·";
            case "approve" -> "审核";
            case "revoke" -> "撤审";
            case "sign" -> "报价签名";
            case "unsign" -> "撤销签名";
            case "finance" -> "财审";
            case "unfinance" -> "撤销财审";
            case "reconsider" -> "复议";
            case "close" -> "关闭";
            case "reopen" -> "重开";
            case "sendFactory" -> "登记送厂";
            case "cancelFactory" -> "撤销送厂";
            case "void" -> "作废";
            case "return" -> "整单归还";
            case "partial" -> "分次归还";
            case "stock" -> "样衣仓收发过账";
            case "reverseStock" -> "样衣仓收发冲销";
            case "borrowStock" -> "借出过账";
            case "revokeStock" -> "借出冲销";
            case "returnStock" -> "归还入库";
            default -> throw new IllegalArgumentException("未知样衣操作");
        } + SampleKind.valueOf(doc.kind).title;
        var changes=new ArrayList<AuditFieldChange>();
        if (!Objects.equals(previous,doc.status))
            changes.add(AuditFieldChange.builder().field("status").label("状态").before(previous).after(doc.status).build());
        changes.add(AuditFieldChange.builder().field("version").label("版本")
                .before(previous==null ? null : Integer.toString(doc.version-1)).after(doc.version.toString()).build());
        var context=AuditContextHolder.get();
        if (context==null) {
            var user=RequestUtil.getRequestUser();
            context=AuditContext.builder().requestId(UUID.randomUUID().toString()).occurTime(DateUtil.now())
                    .userId(user.getUserId()).userName(user.getUserName())
                    .userType(user.getUserType()==null ? null : user.getUserType().getValue()).build();
        }
        var source=RequestUtil.getOpenAccount()==null ? AuditChangeSourceTypeEnum.HUMAN : AuditChangeSourceTypeEnum.THIRD_PARTY;
        var change=previous==null ? DataChangeLogActionEnum.INSERT : DataChangeLogActionEnum.UPDATE;
        var event=new DataChangeAuditEventCommand(context,doc.id,DataChangeLogBusinessTypeEnum.SAMPLE_VALUE,
                change.getValue(),source.getValue(),null,operation,null,null,null,null,operation,changes);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            /** 当前单据与所有关联单据提交后统一投递。 */
            @Override public void afterCommit() {
                publisher.publish(event);
            }
        });
    }

    /**
     * 逐组核对原行和授权。省略保留，提交完整组时只删除已授权的缺失行。
     * @param k 入口
     * @param doc 当前事务内已写入的单头
     * @param input 表单中显式提交的各组
     * @param add 新增和修改使用不同的字段资源
     */
    private void saveSections(SampleKind k,SampleDocument doc,SampleUpdateDTO input,boolean add) {
        var sections=new LinkedHashMap<String,List<SampleUpdateDTO.Item>>();
        sections.put("materials",input.getMaterials());
        sections.put("schemes",input.getSchemes());
        sections.put("crafts",input.getCrafts());
        sections.put("measurements",input.getMeasurements());
        sections.put("packaging",input.getPackaging());
        sections.put("pictures",input.getPictures());
        sections.put("experiments",input.getExperiments());
        var resource=k.resource+(add?"Create":"");
        for (var entry:sections.entrySet()) {
            var group=entry.getKey();
            var items=entry.getValue();
            if (items==null) continue;
            var keys=k.sections().get(group);
            require(keys!=null && authorized(k,group) && fields.canEdit(resource,group));
            var stored=add ? List.<SampleDetail>of() : details(doc.id,group);
            var existing=stored.stream().collect(Collectors.toMap(SampleDetail::getId,row -> row));
            var result=new ArrayList<SampleDetail>();
            var newPhotos=new HashSet<Long>();
            for (var item:items) {
                var row=item.getId()==null ? new SampleDetail() : existing.remove(item.getId());
                check(row!=null,"附属明细重复或不属于当前组");
                var bean=new BeanWrapperImpl(row);
                var previous=row.photoId;
                for (var field:item.getValues().entrySet()) {
                    var key=field.getKey();
                    require(keys.contains(key) && authorized(k,key) && fields.canEdit(resource,key));
                    bean.setPropertyValue(key,parse(bean.getPropertyType(key),field.getValue(),key));
                }
                if (row.photoId!=null && !row.photoId.equals(previous)) newPhotos.add(row.photoId);
                row.seq=result.size()+1;
                row.documentId=doc.id;
                row.detailGroup=group;
                row.rowExtensions=item.getRowExtensions();
                result.add(row);
            }
            if (!newPhotos.isEmpty()) reviewImages(newPhotos,true);
            for (var removed:existing.values()) {
                var bean=new BeanWrapperImpl(removed);
                require(keys.stream().filter(key -> bean.getPropertyValue(key)!=null)
                        .allMatch(key -> authorized(k,key) && fields.canEdit(resource,key)));
            }
            validateSection(k,doc,group,result);
            var old=result.stream().map(SampleDetail::getId).toList();
            if (!existing.isEmpty()) check(detailRows.deleteByIds(existing.keySet())==existing.size(),"附属明细已变更");
            for (var row:result) {
                if (row.id==null) {
                    row.version=0;
                    row.deleted=false;
                    check(detailRows.insert(row)==1,"附属明细保存失败");
                } else check(detailRows.updateById(row)==1,"附属明细版本已变更");
            }
            design.saveRows(k.resource,doc.id,group,result,old,result.stream().map(SampleDetail::getId).toList(),add);
        }
    }

    /** 附属明细复核启用状态、关联范围与组内必填约束。 */
    private void validateSection(SampleKind k,SampleDocument doc,String group,List<SampleDetail> rows) {
        if (rows.isEmpty()) return;
        require(authorized(k,group));
        var materials=rows.stream().map(SampleDetail::getMaterialId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (!materials.isEmpty()) require(documents.lockMaterials(materials).size()==materials.size());
        var employees=rows.stream().map(SampleDetail::getEmployeeId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (!employees.isEmpty()) require(documents.lockEmployees(employees).size()==employees.size());
        if ("schemes".equals(group)) {
            check(rows.stream().map(row -> row.schemeName).distinct().count()==rows.size(),"同一报价单的方案名称不可重复");
        }
        var keys=k.sections().get(group);
        var names=labels(k,rows,keys,true);
        Set<String> sizes="measurements".equals(group) ? variants(order,"size",doc.styleId) : Set.of();
        Set<String> colors=Set.of();
        if ("experiments".equals(group) && rows.stream().anyMatch(row -> row.testColor!=null)) {
            require(authorized(k,"sourceId") && authorized(order,"color") && sourceStyleVisible(read(order,doc.sourceId,false)));
            colors=children(doc.sourceId).stream().map(SampleLine::getColor).collect(Collectors.toSet());
        }
        for (var row:rows) {
            var bean=new BeanWrapperImpl(row);
            for (var key:keys) {
                var value=bean.getPropertyValue(key);
                check(value!=null || !k.requiredIn(group).contains(key),"请补齐附属明细第 "+row.seq+" 行必填项");
                if (value!=null && key.endsWith("Id")) require(names.getOrDefault(key,Map.of()).containsKey(value.toString()));
            }
            if ("schemes".equals(group)) schemePrice(doc.amount,row);
            checkDetail(row);
            if (row.measureSize!=null) check(sizes.contains(row.measureSize),"客户尺寸尺码不属于当前款号");
            if (row.testColor!=null) check(colors.contains(row.testColor),"实验颜色不属于当前样品订单");
        }
    }

    /** 单耗与工时必须为正数，包装数量和实验次数按正整数存储。 */
    static void checkDetail(SampleDetail row) {
        // 样单材料和报价工序分别使用单耗列，均允许小数用量。
        if (row.quantity!=null) check(row.quantity.signum()>0,"用料或工序用量必须为正数");
        // 未核价的参考工序可暂存，完整计价行在保存时即校验行金额上限。
        if ("crafts".equals(row.detailGroup) && row.quantity!=null && row.price!=null) craftAmount(row);
        if (row.hours!=null) check(row.hours.signum()>0,"工时必须为正数");
        if (row.lossRate!=null) check(row.lossRate.compareTo(BigDecimal.valueOf(100))<=0,"损耗率不能超过 100%");
        for (var n:Arrays.asList(row.packQuantity,row.verifyFrequency)) {
            if (n!=null) check(n.signum()>0 && n.stripTrailingZeros().scale()<=0,"包装数量和实验次数须为正整数");
        }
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

    /** 新增报价、样品订单时验证生产来源 -> 核对转单权限、当前版本及款号，既有来源不可改挂。 */
    private void bindProduction(SampleKind kind, SampleUpdateDTO input, SampleDocument doc, boolean add) {
        var id = input.getProductionOrderId();
        if (id == null && input.getProductionOrderVersion() == null) {
            verifyProduction(doc, null, false);
            return;
        }
        require(add && (kind == quote || kind == order) && id != null && input.getProductionOrderVersion() != null
                && granted("order:productionorder:transfer"));
        doc.productionOrderId = id;
        verifyProduction(doc, input.getProductionOrderVersion(), false);
        // 已由样品转入的生产订单不能再次回转样单。
        check(kind != order || productionOrders.sampleOrigin(id)==null, "样单转入的生产订单不能再次转回样品订单");
    }

    /** 编辑或审批既有关联时按当前操作人重新核对生产单范围及款号，不能沿用转入时的授权。 */
    private void verifyProduction(SampleDocument doc, Integer version, boolean voiding) {
        // 原转单入口沿用转单预览权限，已绑定单据仍按详情复核。
        productionSource(doc, version, voiding, version != null);
    }

    /** 审批、原转单和报价刷新共用来源身份、部门范围、已审状态及生产单锁。 */
    private TradeOrderEntity productionSource(SampleDocument doc, Integer version, boolean voiding, boolean transfer) {
        var id = doc.productionOrderId;
        if (id == null) return null;
        require(granted("order:productionorder:query") && authorized(SampleKind.valueOf(doc.kind), "styleId")
                && fields.canView("productionOrderLine", "itemId")
                && List.of("orderNo","status","adjustmentStatus","lines")
                .stream().allMatch(key -> fields.canView("productionOrder", key)));
        RequestUtil.requireOpenRoute(!transfer ? "GET /openapi/order/production-order/{id}"
                : "GET /openapi/order/production-order/{id}/transfer-preview");
        var filter = Wrappers.lambdaQuery(TradeOrderEntity.class)
                .eq(TradeOrderEntity::getKind, OrderKind.PRODUCTION_ORDER.name()).eq(TradeOrderEntity::getId, id)
                .eq(version != null, TradeOrderEntity::getVersion, version)
                .in(!voiding, TradeOrderEntity::getStatus, APPROVED, "FINANCED");
        // 沿用生产单反向检查的同一把锁。先复核范围再锁定，等锁后清缓存重查，禁止把原始 SQL 片段带入权限包装。
        if (!TransactionSynchronizationManager.isCurrentTransactionReadOnly()) {
            require(productionOrders.exists(scopes.query(filter.clone(),OrderKind.PRODUCTION_ORDER.scope,
                    TradeOrderEntity::getDepartmentId)));
            require(productionLocks.lockOrder(id)!=null);
        }
        // 库存查询只读同一事务快照，变更单据读取锁后的来源版本。
        var source = productionOrders.selectOne(scopes.query(filter, OrderKind.PRODUCTION_ORDER.scope,
                TradeOrderEntity::getDepartmentId));
        check(source != null && (voiding || !"PENDING".equals(source.getAdjustmentStatus())) && doc.styleId != null
                && productionLines.exists(Wrappers.lambdaQuery(OrderLineEntity.class).eq(OrderLineEntity::getOrderId, id)
                .eq(OrderLineEntity::getItemId, doc.styleId)), "生产订单、款号或审核版本已变更，请重新转入");
        return source;
    }

    /** 先在可编辑范围内取得草稿并核版本，防止把关联人员只读范围当作刷新权限。 */
    SampleDocument productionQuote(Long id, Integer version, boolean lock) {
        RequestUtil.requireOpenRoute("GET /openapi/sample/quote/{id}");
        RequestUtil.requireOpenRoute("GET /openapi/product/item/{id}");
        var doc = read(quote, id, lock);
        quoteChange(doc, version, "refreshProduction");
        require(authorized(quote, "customerId") && authorized(quote, "color") && authorized(quote, "size"));
        require(!lookup("styleId", Set.of(doc.styleId), null, true).isEmpty());
        if (doc.customerId != null) require(!lookup("customerId", Set.of(doc.customerId), null, true).isEmpty());
        return doc;
    }

    /** 有原生产来源时不可换单。未绑定的报价只借用选定单据的计价快照，禁止改写长期来源。 */
    TradeOrderEntity quoteProductionOrder(SampleDocument doc, Long id, Integer version) {
        require(id != null && granted("order:productionorder:transfer") && fields.canView("productionOrder", "partyId"));
        check(doc.productionOrderId == null || doc.productionOrderId.equals(id), "请使用原报价绑定的生产单");
        var reference = new SampleDocument();
        reference.kind = quote.name();
        reference.styleId = doc.styleId;
        reference.productionOrderId = id;
        var order = productionSource(reference, version, false, false);
        check(Objects.equals(doc.customerId, order.getPartyId()), "生产单和报价的客户不一致");
        return order;
    }

    /** 使用授权后的单头加载原行，已有行失去档案范围时不得将其误认作缺项。 */
    List<SampleLine> productionQuoteLines(SampleDocument doc) {
        var rows = children(doc.id);
        var ids = rows.stream().map(SampleLine::getMaterialId).collect(Collectors.toSet());
        if (!ids.isEmpty()) require(!ids.contains(null) && lookup("materialId", ids, null, true).size() == ids.size());
        return rows;
    }

    /** 与普通保存保持同一顺序，先锁款号，再统一按主键锁原有及选中的面辅料。 */
    void lockQuoteMaterials(SampleDocument doc, List<SampleLine> original, Set<Long> selected) {
        var locks = new ArrayList<>(original);
        for (var id : selected) {
            var line = new SampleLine();
            line.materialId = id;
            locks.add(line);
        }
        lockSources(doc, locks);
    }

    /**
     * 执行流程：过滤非样品订单 -> 新建或换单头款号时检查许可，同款改数量或增删色码保持原规则。
     * 仅限草稿保存。审核也会传空的原单，不能在共用的单据校验里据此认定是新单。
     * @param kind 当前入口
     * @param previous 锁定的历史单头，新建为空
     * @param doc 已完成来源授权、款号锁定和必填校验的单头
     * @throws BusinessException 新引用款号未通过下单许可校验
     */
    void checkOrderStyle(SampleKind kind, SampleDocument previous, SampleDocument doc) {
        // 样品订单的款号只在表头，与配色行数无关。报价和借样等其他入口不参与。
        if (kind == order && (previous == null || !Objects.equals(previous.styleId, doc.styleId))) {
            // 项目转样单和直接新建使用同一目标类型，包括样单专属例外。
            itemPolicy.requireOrderable(order.number, Set.of(doc.styleId));
        }
    }

    /**
     * 执行流程：校验角色和单头 -> 合并草稿并锁定来源 -> 核验字段及新增样品款号 ->
     * 涉及借样或返修时处理相应占用 -> 在同一事务保存单头、明细和扩展列。
     * @param k 当前业务入口
     * @param input 本次提交的草稿
     * @param add 是否为新单
     * @return 保存的单据主键
     * @throws BusinessException 授权、版本、来源或下单许可校验失败，整次保存回滚
     */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public String save(SampleKind k,SampleUpdateDTO input,boolean add) {
        return saveDraft(k, input, add, add ? "add" : "update");
    }

    /** 仅供生产用料刷新事务使用，同原草稿一样合并行、检查扩展字段并重算利润和方案。 */
    String saveProductionQuote(SampleUpdateDTO input) {
        require(granted(quote.permission + "refreshProduction"));
        return saveDraft(quote, input, false, "refreshProduction");
    }

    /** 草稿保存与审核历史共用同一事务，操作名称只由业务入口决定。 */
    private String saveDraft(SampleKind k, SampleUpdateDTO input, boolean add, String action) {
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
        // 只在修改报价来源时查唯一反向引用，不允许将申请的草稿转挂给其他客户或款号。
        if (!add && k==quote && (!Objects.equals(previous.styleId,doc.styleId)
                || !Objects.equals(previous.customerId,doc.customerId))) {
            // 已持有报价单锁，申请解除关系前须同样锁定并验证作废状态。
            check(!productApplications.exists(Wrappers.lambdaQuery(ProductApplicationEntity.class)
                    .eq(ProductApplicationEntity::getQuoteId,doc.id)),"申请送审生成的报价不能改换款号或客户");
        }
        if (!add && (k==quote || k==order)) projects.checkTarget(doc.id,doc.styleId,doc.customerId,"update");
        check(add || previous.productionOrderId == null || Objects.equals(previous.styleId,doc.styleId),
                "生产订单转入的报价或样品订单不能修改款号");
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
        if (k == schedule) SampleAssignments.switched(previous, doc, rows);
        lockSources(doc,rows);
        validate(k,doc,rows,previous);
        // 来源合法且已锁定，在占用库存、发号和保存前检查本次新增的样品订单款号。
        checkOrderStyle(k, previous, doc);
        // 原单与标签已锁定。专仓实物按草稿占用，审核时才产生实际扣减。
        if (k==loan && stock.active(doc.sourceId)) {
            require(authorized(loan,"pieceCode"));
            stock.loanMovement(stockSource(doc.sourceId,true),doc,rows,null);
        }
        design.validateRequired(k.resource,doc,previous);
        if (add) doc.number=numbers.generateOrderNo(k.number);
        persist(k,doc,add?null:DRAFT);
        if (changeReview) {
            if (oldReview!=null) releaseRepair(oldReview,doc.id);
            if (doc.repairReviewId!=null) check(documents.linkRepair(doc.repairReviewId,doc.id,RequestUtil.getRequestUserId(),DateUtil.now())==1,
                    "返修排期已变化，请刷新重试");
        }
        if (input.getLines()!=null) {
            // 原入口仍按完整明细保存。生产用料核对的未选行只用于汇总和扩展字段完整性校验。
            var changed = "refreshProduction".equals(action) ? input.getLines().stream()
                    .filter(row -> row.getId() != null && !row.getValues().isEmpty())
                    .map(SampleUpdateDTO.Item::getId).collect(Collectors.toSet()) : null;
            persistLines(k, doc, stored, rows, add, changed);
        }
        if (k==quote && !add && input.getSchemes()==null && !Objects.equals(doc.amount,previous.amount))
            details(doc.id,"schemes").forEach(scheme -> schemePrice(doc.amount,scheme));
        saveSections(k,doc,input,add);
        // 修改主表来源时，未显式提交的附属组仍须符合新来源，避免绕过局部保存的校验。
        if (!add && k==order && input.getMeasurements()==null && !Objects.equals(previous.styleId,doc.styleId))
            validateSection(k,doc,"measurements",details(doc.id,"measurements"));
        if (!add && k==review && input.getExperiments()==null && !Objects.equals(previous.sourceId,doc.sourceId))
            validateSection(k,doc,"experiments",details(doc.id,"experiments"));
        design.save(k.resource,doc.id,input.getExtensions(),add);
        audit(doc,action,add?null:DRAFT);
        log.info("{} - 保存草稿, id: {}",k.title,doc.id);
        return doc.id.toString();
    }

    /**
     * 根据选中的评审反查同一样单的有效评审。单次导出不要求额外查看单号和状态。
     * 汇总沿用导出范围，按创建时间及主键稳定排序，超限时整批拒绝。
     */
    private List<SampleDocument> evidenceDocuments(SampleDocument selected,boolean allReviews) {
        // 旧入口保持原单范围，包括查看历史作废单的能力。
        if (!allReviews) return List.of(selected);
        // 汇总要求可区分各次评审，且不可通过已作废的入口追查其他记录。
        require(authorized(review,"number") && authorized(review,"status"));
        check(!VOID.equals(selected.status),"请选择未作废的评审单汇总");
        // 不接受客户端传入的样单主键。多查一条用于检测超限，禁止静默截断。
        var where=Wrappers.lambdaQuery(SampleDocument.class)
                .select(SampleDocument::getId,SampleDocument::getNumber,SampleDocument::getDate,
                        SampleDocument::getStatus,SampleDocument::getRevisionCount,SampleDocument::getEmployeeId,SampleDocument::getResult)
                .eq(SampleDocument::getKind,review.name()).eq(SampleDocument::getSourceId,selected.sourceId)
                .in(SampleDocument::getStatus,DRAFT,APPROVED)
                .orderByDesc(SampleDocument::getCreateTime,SampleDocument::getId).last("LIMIT "+(MAX_EVIDENCE_ROWS+1));
        // 各次评审的部门和创建人可能不同，不能从同一样单推断所有评审可见。
        var reviews=documents.selectList(scopes.query(where,review.scope,SampleDocument::getDepartmentId,SampleDocument::getCreateBy));
        // 每张有效单至少一条意见，先限制表头数，再按实际明细合计复核。
        check(reviews.size()<=MAX_EVIDENCE_ROWS,"单次最多汇总 5000 条评审意见");
        require(reviews.stream().anyMatch(item -> selected.id.equals(item.id)));
        return reviews;
    }

    /** 按评审单批量取人名和可见表头列。姓名超出范围时留空，避免后续意见和图片错列。 */
    private Map<Long,Map<String,String>> evidenceHeaders(List<SampleDocument> reviews,String sourceNumber,boolean allReviews) {
        // 关联标签由用户目录权限裁剪，禁止用人员主键补位。
        var names=labels(review,reviews,List.of("employeeId"),false).getOrDefault("employeeId",Map.of());
        // 表头字段权限只需核验一次，各评审保持相同列序。
        var visible=List.of("number","date","employeeId","result","revisionCount").stream()
                .filter(key -> authorized(review,key)).collect(Collectors.toSet());
        // 用评审单主键关联意见，人员、日期或样衣码均可能重复。
        var heads=new LinkedHashMap<Long,Map<String,String>>();
        for (var doc:reviews) {
            // 先写入已通过来源校验的样品单号，再按可见字段组装各次评审的独立信息。
            var head=new LinkedHashMap<String,String>();
            head.put("样品订单",sourceNumber);
            if (visible.contains("number")) head.put("评审单号",doc.number);
            if (allReviews) {
                // 仅汇总草稿和已审核单，复议次数表示当前记录的累计复议，不展开历史快照。
                head.put("评审状态",APPROVED.equals(doc.status)?"已审核":"草稿");
                if (visible.contains("revisionCount")) head.put("复议次数",Objects.toString(doc.revisionCount,"0"));
            }
            if (visible.contains("date")) head.put("评审日期",Objects.toString(doc.date,""));
            if (visible.contains("employeeId")) head.put("评审人",names.getOrDefault(Objects.toString(doc.employeeId,""),""));
            if (visible.contains("result")) head.put("评审结果",doc.result);
            heads.put(doc.id,head);
        }
        return heads;
    }

    /**
     * 在同一读快照核对评审版本、来源订单和款号范围。只读取裁剪后可见的意见及关联图片。
     * @param kind 固定为样衣评审
     * @param id 评审主键
     * @param version 页面当前版本
     * @param allReviews 是否按来源样单汇总多张评审单
     * @return 条码与评审意见两张工作表
     */
    @Transactional(readOnly=true, isolation=Isolation.REPEATABLE_READ)
    public byte[] exportEvidence(SampleKind kind,Long id,Integer version,boolean allReviews) throws IOException {
        // 单张与汇总共用同一套操作、字段及来源限制。
        require(kind==review && granted(review.permission+"exportEvidence") && authorized(review,"sourceId")
                && authorized(review,"lines") && authorized(review,"issue")
                && List.of("styleId","lines","pieceCode","color","size","quantity").stream().allMatch(key -> authorized(order,key)));
        // 选中单必须仍在授权范围内，禁止旧版本继续导出。
        var doc=read(review,id,false);
        check(Objects.equals(doc.version,version),"评审版本已更新，请刷新后导出");
        // 核对样单与款号的授权交集，条码每件只生成一次。
        var source=read(order,doc.sourceId,false);
        require(sourceStyleVisible(source));
        check(APPROVED.equals(source.status),"请选择已审核的样品订单");
        // 生产单转入的样品仍须处于可核验状态，不能绕过生产订单的记录范围。
        verifyProduction(source,null,false);
        // 读取逐件码前先确认评审分组权限及单据状态。
        var reviews=evidenceDocuments(doc,allReviews);
        // 件数按原配码数量计算，与评审次数无关。
        var codes=pieceRows(source.number,children(source.id));
        check(codes.values().stream().map(SampleLine::getQuantity).reduce(ZERO,BigDecimal::add)
                .compareTo(BigDecimal.valueOf(MAX_EVIDENCE_ROWS))<=0,"单次带图导出最多支持 5000 件样衣");
        // 表头有序，单内依照原行序排列；一次查询全部意见并对总行数设限。
        var heads=evidenceHeaders(reviews,source.number,allReviews);
        var opinions=lines.selectList(Wrappers.lambdaQuery(SampleLine.class).in(SampleLine::getDocumentId,heads.keySet())
                .orderByAsc(SampleLine::getDocumentId,SampleLine::getSeq,SampleLine::getId).last("LIMIT "+(MAX_EVIDENCE_ROWS+1)));
        // 拒绝空表和部分导出，按表头顺序恢复跨单排序。
        check(!opinions.isEmpty(),"没有可导出的评审意见");
        check(opinions.size()<=MAX_EVIDENCE_ROWS,"单次最多汇总 5000 条评审意见");
        // 先按单据归组，避免对每次评审单独查询图片和明细。
        var byDocument=opinions.stream().collect(Collectors.groupingBy(SampleLine::getDocumentId));
        check(byDocument.keySet().equals(heads.keySet()),"评审意见与单据不一致，请核对后重新导出");
        var rows=heads.keySet().stream().flatMap(key -> byDocument.get(key).stream()).toList();
        // 图片和批注按当前字段权限裁剪。
        var keys=new LinkedHashMap<String,String>();
        keys.put("pieceCode","样衣逐件码");
        keys.put("part","部位");
        keys.put("issue","评审问题");
        keys.put("suggestion","改进建议");
        keys.put("reviewImageId","评审图片");
        keys.put("reviewImage2Id","评审图片2");
        keys.put("reviewImage3Id","评审图片3");
        keys.put("reviewImage4Id","评审图片4");
        keys.put("pointX","横向位置（%）");
        keys.put("pointY","纵向位置（%）");
        keys.put("annotation","图片批注");
        keys.put("lineRemark","明细备注");
        keys.keySet().removeIf(key -> !authorized(review,key));
        // 同一图片跨评审共用文件字节，全工作簿合并计算下载总量。
        var pictures=new HashMap<Long,byte[]>();
        if (keys.keySet().stream().anyMatch(REVIEW_PICTURES::contains)) {
            var ids=pictureIds(rows,keys.keySet());
            // 禁止从客户端 URL 拉取，也不把下载凭据、文件主键或存储地址写入工作簿。
            if (!ids.isEmpty()) {
                long total=0;
                for (var file:files.getFileListByIds(List.copyOf(ids))) {
                    require(ids.contains(file.getId()) && reviewFile(file) && file.getFileKey()!=null && !file.getFileKey().isBlank());
                    int limit=16*1024*1024;
                    check(file.getFileSize()!=null && file.getFileSize()>=0 && total+file.getFileSize()<=limit,"评审图片合计不能超过 16 MB");
                    var response=files.download(file.getFileKey(),"DI Plus");
                    check(Boolean.TRUE.equals(response.getOk()) && response.getData()!=null && response.getData().getData()!=null,
                            "评审图片读取失败，请核对附件后重试");
                    var bytes=response.getData().getData();
                    total+=bytes.length;
                    check(total<=limit,"评审图片合计不能超过 16 MB");
                    pictures.put(file.getId(),bytes);
                }
                require(pictures.size()==ids.size());
            }
        }
        // 工作簿生成后、输出前再次确认当前会话。
        var bytes=evidenceBook(codes,rows,keys,pictures,heads);
        RequestUtil.verifyCurrentSession();
        log.info("样衣评审 - 导出带图双表, id: {}",id);
        return bytes;
    }

    /** 仅使用服务端逐件算法和已授权列。文本按字符串写入，重复关联同一图片时复用工作簿内的图片对象。 */
    static byte[] evidenceBook(Map<String,SampleLine> codes,List<SampleLine> rows,Map<String,String> keys,
                               Map<Long,byte[]> pictures, Map<Long,Map<String,String>> heads) throws IOException {
        try (var book=new XSSFWorkbook(); var out=new ByteArrayOutputStream()) {
            var labels=book.createSheet("样品条码");
            sheetHeader(labels,List.of("逐件码","颜色","尺码"));
            labels.setColumnWidth(0,42*256);
            for (var item:codes.entrySet()) {
                var line=item.getValue();
                for (int i=1;i<=line.quantity.intValueExact();i++) {
                    var output=labels.createRow(labels.getLastRowNum()+1);
                    output.createCell(0).setCellValue(item.getKey()+"-"+i);
                    output.createCell(1).setCellValue(line.color);
                    output.createCell(2).setCellValue(line.size);
                }
            }
            var reviews=book.createSheet("评审意见");
            // 每次评审的列序相同，按首单生成表头。
            var titles=new ArrayList<>(heads.values().iterator().next().keySet());
            titles.addAll(keys.values());
            sheetHeader(reviews,titles);
            var indexes=new HashMap<Long,Integer>();
            for (var line:rows) {
                var values=new BeanWrapperImpl(line);
                var row=reviews.createRow(reviews.getLastRowNum()+1);
                row.setHeightInPoints(92);
                int col=0;
                // 按原单主键匹配表头，不能把后一次意见写到前一次评审人名下。
                for (var value:heads.get(line.documentId).values()) row.createCell(col++).setCellValue(value);
                for (var key:keys.keySet()) {
                    var value=values.getPropertyValue(key);
                    if (REVIEW_PICTURES.contains(key)) {
                        if (value!=null) {
                            var index=indexes.computeIfAbsent((Long)value, image -> {
                                var data=pictures.get(image);
                                boolean png=data!=null && data.length>8 && data[0]==(byte)137 && data[1]=='P' && data[2]=='N' && data[3]=='G';
                                boolean jpeg=data!=null && data.length>3 && data[0]==(byte)255 && data[1]==(byte)216 && data[2]==(byte)255;
                                check(png || jpeg,"带图工作簿只支持 PNG、JPG 图片，请检查评审附件格式");
                                return book.addPicture(data,png?Workbook.PICTURE_TYPE_PNG:Workbook.PICTURE_TYPE_JPEG);
                            });
                            var anchor=book.getCreationHelper().createClientAnchor();
                            anchor.setCol1(col);
                            anchor.setCol2(col+1);
                            anchor.setRow1(row.getRowNum());
                            anchor.setRow2(row.getRowNum()+1);
                            reviews.createDrawingPatriarch().createPicture(anchor,index);
                        }
                    } else row.createCell(col).setCellValue(Objects.toString(value,""));
                    col++;
                }
            }
            book.write(out);
            return out.toByteArray();
        }
    }

    /** 两张工作表均保留中文列名和冻结标题行。 */
    private static void sheetHeader(Sheet sheet,Collection<String> titles) {
        sheet.createFreezePane(0,1);
        var row=sheet.createRow(0);
        int col=0;
        for (var title:titles) {
            sheet.setColumnWidth(col,26*256);
            row.createCell(col++).setCellValue(title);
        }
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
        // 仅恢复本批经核准的原借出行。
        postLoanStock(doc,SampleStockActionEnum.RETURN,input.lines().stream()
                .map(SampleReturnDTO.Item::lineId).collect(Collectors.toSet()));
        audit(doc,"partial",APPROVED);
        log.info("样衣借还 - 分次归还, id: {}, 行数: {}",doc.id,input.lines().size());
        return doc.id.toString();
    }

    /** 按原单范围核验 -> 核对逐件权限、款号及生产来源 -> 仅已审样品可过账。 */
    private SampleDocument stockSource(Long id, boolean lock) {
        // 所有入口核对标签所含字段，写请求持有原单和款号锁。
        require(authorized(order,"number") && authorized(order,"status") && authorized(order,"pieceCode"));
        var source=read(order,id,lock);
        // 实际办理过账时按真实款号和本次操作范围重新锁定；预览仍只读。
        if (lock) require(documents.lockStyle(source.styleId, resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM)) != null);
        require(sourceStyleVisible(source));
        check(APPROVED.equals(source.status),"仅已审核样品订单可办理样衣仓业务");
        // 不能通过样单绕过生产订单的来源权限。
        verifyProduction(source,null,false);
        return source;
    }

    /** 核对原单范围 -> 在同一快照读取授权流水、仓库和源单版本。 */
    @Transactional(readOnly=true)
    public SampleStockVO.History stockHistory(SampleStockQueryDTO query) {
        // 按已授权订单限定子流水。
        return stock.history(stockSource(query.getSourceId(),false),query);
    }

    /** 校验订单与标签 -> 条件更新版本 -> 同事务追加库存及变更审计。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public String postStock(SampleStockAddDTO input, SampleStockActionEnum action) {
        // 冲销同样要求最初已审样单的真实逐件码。
        var source=stockSource(input.sourceId(),true);
        check(Objects.equals(source.version,input.version()),"样品订单或库存已变化，请刷新核对");
        var line=findPiece(pieceRows(source.number,children(source.id)),input.pieceCode());
        check(line!=null,"逐件码与当前样品订单不匹配");
        // 源单条件更新和实物流水缺一不可。
        persist(order,source,APPROVED);
        stock.post(source,line,input,action);
        audit(source,action==SampleStockActionEnum.REVERSE_IN ? "reverseStock" : "stock",APPROVED);
        return source.id.toString();
    }

    /** 借还已条件更新 -> 定位本批标签 -> 更新已锁样单并同事务登记实物。 */
    private void postLoanStock(SampleDocument doc,SampleStockActionEnum action,Set<Long> returned) {
        // 历史未入专仓的样单保留原按件或按量借还。
        if (!stock.active(doc.sourceId)) return;
        require(authorized(loan,"pieceCode"));
        var source=stockSource(doc.sourceId,true);
        // 分次归还只取核验通过的本批原行，其余操作走全部标签。
        var rows=children(doc.id).stream().filter(row -> returned==null || returned.contains(row.id)).toList();
        persist(order,source,APPROVED);
        stock.loanMovement(source,doc,rows,action);
        // 仓库操作附在样品订单历史，借样单仍由原入口审计。
        audit(source,action==SampleStockActionEnum.BORROW ? "borrowStock"
                : action==SampleStockActionEnum.REVOKE ? "revokeStock" : "returnStock",APPROVED);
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
        if (k==quote || k==order) projects.checkTarget(doc.id,doc.styleId,doc.customerId,action);
        if (k == quote || k == order) verifyProduction(doc, null, "void".equals(action));
        String previous=doc.status;
        if (k==order && !"cancelFactory".equals(action)) check(doc.sentTime==null,"请先撤销送厂登记");
        if ("revoke".equals(action) || "void".equals(action)) {
            check(doc.financeTime==null,"请先撤销财审");
            check(doc.closedTime==null,"请先重开进度");
            if (k == schedule) check(!lines.hasReports(doc.sourceId, doc.id),
                    "排期任务仍有进度或产能单占用，请先解除关联报工");
        }
        switch (action) {
            case "sign","unsign" -> quoteApproval(doc,action);
            case "sendFactory","cancelFactory" -> {
                require(k==order && authorized(order,"factoryId") && authorized(order,"sentTime"));
                check(APPROVED.equals(previous) && doc.factoryId!=null,"请选择已有加工厂的已审样品订单");
                boolean send="sendFactory".equals(action);
                check(send==(doc.sentTime==null),"送厂状态已变化，请刷新");
                require(!lookup("factoryId",Set.of(doc.factoryId),null,send).isEmpty());
                if (send) {
                    var rows=children(doc.id);
                    lockSources(doc,rows);
                    validate(k,doc,rows,null);
                    for (var group:k.sections().keySet()) validateSection(k,doc,group,details(doc.id,group));
                }
                // 仅做本地交接登记，不向加工厂推送任何内容。
                doc.sentTime=send ? DateUtil.now().withNano(0) : null;
            }
            case "finance","unfinance" -> {
                require(authorized(k,"financeTime"));
                check(APPROVED.equals(previous),"仅已审核单据可办理财审");
                boolean finance="finance".equals(action);
                check(finance == (doc.financeTime==null),"财审状态已变化，请刷新");
                if (k==quote) quoteApproval(doc,action);
                else {
                    var rows=children(doc.id);
                    lockSources(doc,rows);
                    validate(k,doc,rows,null);
                    for (var group:k.sections().keySet()) validateSection(k,doc,group,details(doc.id,group));
                    doc.financeTime=finance ? DateUtil.now().withNano(0) : null;
                }
            }
            case "close","reopen" -> {
                require(k==progress && authorized(k,"closedTime") && authorized(k,"progress"));
                check(APPROVED.equals(previous),"仅已审核进度可关闭或重开");
                boolean closing="close".equals(action);
                check(closing == (doc.closedTime==null),"关闭状态已变化，请刷新");
                var rows=children(doc.id);
                lockSources(doc,rows);
                validate(k,doc,rows,null);
                check(!closing || rows.stream().allMatch(row -> row.progress.compareTo(BigDecimal.valueOf(100))==0),
                        "全部节点进度达到 100% 后方可关闭");
                doc.closedTime=closing ? DateUtil.now().withNano(0) : null;
            }
            case "reconsider" -> {
                require(k==review && authorized(review,"revisionCount") && authorized(review,"result") && granted(review.permission+"update"));
                check(APPROVED.equals(previous),"仅已审核评审可复议");
                check(documents.repairOwner(doc.id)==null,"已有有效返修排期，不能发起复议");
                var rows=children(doc.id);
                lockSources(doc,rows);
                validate(k,doc,rows,null);
                doc.revisionCount=Math.addExact(Objects.requireNonNullElse(doc.revisionCount,0),1);
                doc.status=DRAFT;
            }
            case "approve", "revoke" -> {
                boolean revoke="revoke".equals(action);
                if (revoke) {
                    check(APPROVED.equals(previous),"仅已审核单据可撤审");
                    // 头锁与引用写入互斥。草稿也占用标签、返修来源和计件行，撤审不释放。
                    if (k==order) check(!documents.referenced(doc.id),"样品订单已被其他单据使用");
                    if (k==order) check(!stock.active(doc.id),"样衣仓存在有效收发，请先冲销原单库存");
                    if (k==review) check(documents.repairOwner(doc.id)==null,"该评审仍有有效返修排期");
                    if (k==progress || k==capacity) check(!lines.usedInWage(doc.id),"已关联计件工资，请先解除占用");
                    if (k==loan) check(lines.returned(doc.id).isEmpty(),"已发生归还的借单不能撤审");
                } else check(DRAFT.equals(previous),"仅草稿可审核");
                if (k==wage) require(authorized(k,"amount"));
                var rows=children(doc.id);
                lockSources(doc,rows);
                validate(k,doc,rows,null);
                for (var group:k.sections().keySet()) validateSection(k,doc,group,details(doc.id,group));
                doc.status=revoke ? DRAFT : APPROVED;
            }
            case "void" -> {
                check(DRAFT.equals(previous) || APPROVED.equals(previous) && k!=loan,"单据无法作废，已借出须办理归还");
                if (k==order) check(!documents.referenced(doc.id),"样品订单已被其他单据使用");
                if (k==order && APPROVED.equals(previous)) check(!stock.active(doc.id),"样衣仓存在有效收发，请先冲销原单库存");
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
                    // 纯手工工资也可能占用共同工作号。
                    lines.releaseClaims(doc.id);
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
        // 借单及样单分别复核版本，任一失败共同回滚。
        if (k==loan && ("approve".equals(action) || "revoke".equals(action))) {
            postLoanStock(doc,"approve".equals(action) ? SampleStockActionEnum.BORROW : SampleStockActionEnum.REVOKE,null);
        }
        audit(doc,action,previous);
        log.info("{} - {}, id: {}",k.title,action,doc.id);
        return doc.id.toString();
    }
}
