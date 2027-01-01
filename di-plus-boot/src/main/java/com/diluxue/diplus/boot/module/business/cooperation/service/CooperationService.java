package com.diluxue.diplus.boot.module.business.cooperation.service;

import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleProcessingDTO;
import com.diluxue.diplus.boot.module.business.sample.domain.vo.SampleProcessingVO;
import com.diluxue.diplus.boot.module.business.sample.service.SampleService;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import com.diluxue.diplus.boot.module.business.stock.service.ReceiptService;
import com.diluxue.diplus.boot.module.business.supply.service.DeliverySignatureGuard;
import com.diluxue.diplus.boot.module.business.supply.domain.bo.MaterialMovementBO;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO;

import com.diluxue.diplus.boot.module.business.basic.contract.service.BasicAgreementService;
import com.diluxue.diplus.boot.module.business.order.service.impl.ProductionCloseService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.*;
import com.diluxue.diplus.boot.module.business.cooperation.controller.admin.CooperationController.Query;
import com.diluxue.diplus.boot.module.business.cooperation.dao.*;
import com.diluxue.diplus.boot.module.business.cooperation.domain.dto.CooperationUpdateDTO;
import com.diluxue.diplus.boot.module.business.order.custom.service.CustomOrderService;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.*;
import com.diluxue.diplus.boot.module.business.cooperation.domain.vo.CooperationVO;
import com.diluxue.diplus.boot.module.business.finance.dao.FinanceDocumentDao;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceDocument;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceKind;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsLine;
import com.diluxue.diplus.boot.module.business.notice.dao.NoticeClaimDao;
import jakarta.annotation.Resource;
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
import java.time.LocalDateTime;
import java.time.DateTimeException;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;
import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind.*;
import static java.math.BigDecimal.ZERO;

/** 外协单据服务。先限定入口和范围，再按权限投影；来源额度、库存和单据状态在同一事务中变更。 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CooperationService {
    @Resource
    private DeliverySignatureGuard deliverySignatures;
    @Autowired
    private ReceiptService receipts;

    /** 按主键顺序锁定整批 -> 校验仓库、上游及件价 -> 依已过账原版本独立财审或撤销。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public List<String> reviewReceipt(CooperationKind k, StockUpdateDTO.ReceiptBatch batch, boolean approve) {
        require(k == buyin || k == processin);
        // 独立操作不应用普通编辑权替代财审，来源仍需可见。
        var action = approve ? "financeApprove" : "financeReverse";
        require(k, action);
        require(List.of("status", "financeApproved", "sourceId", "sourceLineId", "warehouseId", "quantity", "price", "totalAmount")
                .stream().allMatch(key -> authorized(k, key)));
        for (var entry : ReceiptService.versions(batch).entrySet()) {
            var doc = read(k, entry.getKey(), true, false);
            warehouse(doc.warehouseId);
            ReceiptService.review(doc.version, entry.getValue(), doc.status, doc.financeApproved, approve);
            // 按来源原单核验，不再调用过账或重新计算历史价。
            var rows = children(doc.id);
            allocation.verify(k, doc, rows, action);
            check(!approve || doc.totalAmount != null && rows.stream().allMatch(row -> row.price != null),
                    "入库价格不完整，不能执行财审");
            doc.financeApproved = approve;
            persist(k, doc, doc.status);
            audit.record(doc, action, doc.status);
        }
        return batch.records().stream().map(row -> row.id().toString()).toList();
    }

    @jakarta.annotation.Resource
    private BasicAgreementService agreements;
    /** 仅样单转入的加工业务需要回查原样单，普通外协不加载跨模块依赖。 */
    @Autowired
    private ObjectProvider<SampleService> sampleOrders;
    @Autowired
    private ObjectProvider<ProductionCloseService> productionClosing;
    @Autowired
    private ObjectProvider<CustomOrderService> customOrders;
    @Resource
    private NoticeClaimDao noticeClaims;
    @Resource
    private CooperationAdjustmentDao adjustments;
    @org.springframework.beans.factory.annotation.Autowired
    private com.diluxue.diplus.boot.module.business.finance.service.StatementSources statements;
    private final CooperationDocumentDao documents;
    private final FinanceDocumentDao finance;
    private final CooperationLineDao lines;
    private final FieldAccess fields;
    private final PageDesignService design;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final SnowflakeIdGenerator ids;
    private final CooperationReferences references;
    private final CooperationAllocation allocation;
    private final CooperationStock stock;
    private final OutsideService outside;
    private final CooperationAudit audit;
    private final UserDao users;
    private final BizNoUtil numbers;
    private final ProcessingAutomation processingAutomation;
    /** 统一按业务时区已经转换好的审计时间输出到秒。 */
    private static final DateTimeFormatter AUDIT_TIME=DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    /** 单据生命周期，作废为终止状态。 */
    private static final String DRAFT="DRAFT", APPROVED="APPROVED", POSTED="POSTED", VOID="VOID";
    /** 随来源带入、不可独立变更的业务维度，在后续单据沿来源链复核。 */
    private static final Set<String> DIMENSIONS=Set.of("styleId","materialId","po","color","size","spec");
    /** 不从写入参数接收的单头字段。 */
    private static final List<String> READ_ONLY = List.of("number","status","totalQuantity","totalAmount","createTime","updateTime");

    /** 失败信息不包含受限单号、人员或金额。 */
    static void check(boolean ok, String reason) {
        if (!ok) {
            log.error("外协管理 - 校验未通过, 原因: {}",reason);
            throw new BusinessException(UserErrorCode.PARAM_ERROR,reason);
        }
    }

    /** 有效权限交集不允许用数据存在性提示绕过。 */
    static void require(boolean ok) {
        if (!ok) {
            log.error("外协管理 - 权限被拒绝, 操作人: {}", RequestUtil.getRequestUserId());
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


    /** 应用、导入和前台操作使用同一业务权限。 */
    public void require(CooperationKind k,String action) {
        require(granted(k.permission+"query") && granted(k.permission+action));
    }

    /** 行权限必须先经过明细组。金额不得作为反推隐藏单价或费用的旁路。 */
    public boolean authorized(CooperationKind k,String key) {
        if (!fields.canView(k.resource,key)) return false;
        if (k.bom() && ("lines".equals(key) || k.columns.contains(key)) && !fields.canView(k.resource,"lineType")) return false;
        if (k.columns.contains(key) || "amount".equals(key) || "available".equals(key)) {
            if (!fields.canView(k.resource,"lines")) return false;
        }
        // 多类领料单互不借权。这里决定候选列，回显、选单和保存还须按每张单的真实来源复核。
        if (k.posting && DIMENSIONS.contains(key)
                && (!authorized(k,"sourceLineId") || k.sources().stream().noneMatch(from -> authorized(from,key)))) return false;
        // 核销按实耗与损耗计算总量。缺失损耗查看权时不得由合计反推。
        if (k==consume && "totalQuantity".equals(key) && !authorized(k,"lossQuantity")) return false;
        if (k.outside() && ("amount".equals(key) || "totalAmount".equals(key))) return false;
        return switch (key) {
            case "po" -> authorized(k,"styleId");
            case "spec" -> authorized(k,"materialId");
            case "sampleOrderId" -> k==process && granted("sample:order:query")
                    && fields.canView("sampleOrder","number") && fields.canView("sampleOrder","status");
            case "sourceId","sourceLineId" -> allocation.visible(k,key);
            case "customerId" -> (k == buyin || k == processin) && receipts.customerVisible();
            case "stockId" -> stock.visible(k);
            case "styleId","skuId","materialId","warehouseId","binId","factoryId","supplierId","employeeId","processId",
                    "productionId","sourceBomId","productionLineId","mpsId","contractId","color","size" -> references.visible(k,key);
            case "totalQuantity", "available" -> authorized(k,"quantity");
            case "amount" -> authorized(k,"quantity") && authorized(k,"price");
            case "totalAmount" -> authorized(k,"amount") && (k.posting || authorized(k,"extraFee"));
            default -> true;
        };
    }

    /** 记录范围和库存可见仓库取交集，人员关联只扩大查看。 */
    LambdaQueryWrapper<CooperationDocument> criteria(CooperationKind k) {
        var q=Wrappers.lambdaQuery(CooperationDocument.class).eq(CooperationDocument::getKind,k.name());
        if (k.headers.contains("warehouseId")) {
            var scope=resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY);
            if (scope.kind()!=ResolvedDataScope.Kind.ALL) {
                if (scope.kind()==ResolvedDataScope.Kind.WAREHOUSES && !scope.warehouseIds().isEmpty()) {
                    q.in(CooperationDocument::getWarehouseId,scope.warehouseIds());
                } else q.isNull(CooperationDocument::getId);
            }
        }
        return q;
    }

    /** 范围增强后直接执行，避免 OR 条件改变权限边界。 */
    LambdaQueryWrapper<CooperationDocument> scoped(CooperationKind k,LambdaQueryWrapper<CooperationDocument> q,boolean display) {
        return display ? scopes.read(q,k.scope,CooperationDocument::getDepartmentId,CooperationDocument::getCreateBy)
                : scopes.query(q,k.scope,CooperationDocument::getDepartmentId,CooperationDocument::getCreateBy);
    }

    /** 加锁前仅检查可访问性，取得锁后再读当前版本，避免等待期间读取旧值。 */
    CooperationDocument read(CooperationKind k,Long id,boolean lock,boolean display) {
        require(k,"query");
        require(id!=null && id>0);
        if (lock) {
            require(documents.exists(scoped(k,criteria(k).eq(CooperationDocument::getId,id),false)));
            require(documents.lock(id)!=null);
        }
        var doc=documents.selectOne(scoped(k,criteria(k).eq(CooperationDocument::getId,id),display));
        require(doc!=null);
        // 详情、历史和外发也要复核真实触发单。加锁写入由 verifyTrigger 再核对原仓操作权。
        // 原订单被移出范围时，不得通过换来源继续编辑原加工草稿。
        if (lock && k == material && doc.productionId != null) require(!readableIssues(k, List.of(doc)).isEmpty());
        if (!lock) require(!readableIssues(k, List.of(doc)).isEmpty());
        return doc;
    }

    /**
     * 复用转单来源权限 -> 对照入库触发关系 -> 按原顺序返回可访问的记录。
     * @param kind 当前类别
     * @param docs 已核对单头权限的记录
     * @return 有权参与进度、列表和导出的单据
     */
    List<CooperationDocument> readableIssues(CooperationKind kind, List<CooperationDocument> docs) {
        // 只有加工领面料、领辅料可能由入库触发，其他单据的分页和详情不得进入领料权限分支。
        // 有订单来源的加工产出须在列表、历史与工作簿中同时满足来源范围。
        if (kind == material && docs.stream().anyMatch(doc -> doc.productionId != null)) {
            return allocation.readableIssues(kind, docs);
        }
        if (kind != fabricissue && kind != accessoryissue) return docs;
        return allocation.readableIssues(kind, docs);
    }

    /**
     * 对动态列工作区、模板与导出求授权交集 -> 按领料单范围分段读取 -> 批量核对真实入库来源。
     * @param kind 物料加工、加工领面料或领辅料
     * @param requested 限定主键，空列表表示无匹配
     * @param linkedRead 仅业务只读页面允许人员关联
     * @return 允许继续参与动态列筛选计数的主键
     */
    public List<Long> extensionIssueIds(CooperationKind kind, List<Long> requested, boolean linkedRead) {
        // 物料加工按原生产单范围裁剪，领料仍核实触发单及实际仓库。
        require(kind == material || kind == fabricissue || kind == accessoryissue);
        require(kind, "query");
        if (requested != null && requested.isEmpty()) return List.of();
        // 只取本次交集需要的主键。实际单号、动态列值及编辑状态仍使用工作区自己的裁剪。
        var query = criteria(kind).select(CooperationDocument::getId, CooperationDocument::getSourceId,
                        CooperationDocument::getAutoTriggerId, CooperationDocument::getProductionId)
                .in(requested != null, CooperationDocument::getId, requested)
                .orderByDesc(CooperationDocument::getCreateTime, CooperationDocument::getId);
        var scope = scoped(kind, query, linkedRead);
        var result = new ArrayList<Long>();
        for (long batch = 1; ; batch++) {
            // 必须以过滤前的行数决定是否读取下一批。
            var rows = documents.selectPage(new Page<>(batch, 500, false), scope).getRecords();
            readableIssues(kind, rows).forEach(row -> result.add(row.id));
            if (rows.size() < 500) return result;
        }
    }

    /**
     * 执行流程：核对真实外协批次 -> 裁剪来源和触发单 -> 按原行返回可见单号。
     * @param kind 记入实存的领退料或加工入库类别
     * @param lot 已按仓库、档案和批次授权的台账记录
     * @param recordIds 原明细主键，每批不超过单据关联上限
     * @return 仅保留仍有权限的原行和业务单号，不返回内部建批号
     */
    public Map<Long, String> materialMovementNumbers(CooperationKind kind, SupplyRecord lot, List<Long> recordIds) {
        // 应用代办和在外损耗不参与仓库实存反查，原业务和明细字段必须同时可见。
        if (RequestUtil.getInterfaceEntry() != ApiEntryEnum.ADMIN || RequestUtil.getOpenAccount() != null
                || RequestUtil.getRequestUser() == null || recordIds.isEmpty() || recordIds.size() > MaterialMovementBO.LOOKUP_SIZE
                || lot.id == null || !lot.id.equals(lot.lotId) || lot.materialId == null || lot.warehouseId == null
                || !kind.pick() && kind != refund && kind != fabricin && kind != accessoryin
                || !granted(kind.permission + "query") || !references.canSeeWarehouse(lot.warehouseId)
                || !List.of("number", "status", "warehouseId", "lines", "sourceId", "sourceLineId", "materialId", "quantity")
                .stream().allMatch(key -> authorized(kind, key))) return Map.of();
        // 加工入库每次重过账会重新建批，必须命中该批保存的原行。领退料则沿用原库存批次。
        var receipt = kind == fabricin || kind == accessoryin;
        if (receipt && (!SupplyRecord.PROCESSED_LOT.equals(lot.kind) || lot.sourceId == null || !recordIds.contains(lot.sourceId))
                || !receipt && !authorized(kind, "stockId")) return Map.of();
        var query = Wrappers.lambdaQuery(CooperationLine.class)
                .select(CooperationLine::getId, CooperationLine::getDocumentId, CooperationLine::getSourceLineId,
                        CooperationLine::getMaterialId, CooperationLine::getStockId)
                .in(CooperationLine::getId, recordIds).eq(CooperationLine::getMaterialId, lot.materialId)
                .isNull(CooperationLine::getStyleId).eq(receipt, CooperationLine::getId, lot.sourceId)
                .eq(!receipt, CooperationLine::getStockId, lot.id)
                .orderByAsc(CooperationLine::getSeq).orderByDesc(CooperationLine::getCreateTime, CooperationLine::getId);
        var rows = lines.selectList(query);
        if (rows.isEmpty()) return Map.of();
        // 原仓和原单按操作范围取交集，额外沿用加工领料的触发入库单权限。
        var headers = criteria(kind).select(CooperationDocument::getId, CooperationDocument::getNumber,
                        CooperationDocument::getSourceId, CooperationDocument::getWarehouseId, CooperationDocument::getAutoTriggerId)
                .in(CooperationDocument::getId, rows.stream().map(CooperationLine::getDocumentId).distinct().toList())
                .eq(CooperationDocument::getWarehouseId, lot.warehouseId)
                .orderByDesc(CooperationDocument::getCreateTime, CooperationDocument::getId);
        var heads = readableIssues(kind, documents.selectList(scoped(kind, headers, false)));
        if (heads.isEmpty()) return Map.of();
        // 单据来源和物料按已授权行批量核验，禁止退料借用其他类别领料单的权限。
        var parents = heads.stream().collect(Collectors.toMap(CooperationDocument::getId, row -> row));
        var accepted = rows.stream().filter(row -> parents.containsKey(row.documentId)).toList();
        references.preload(kind, heads, accepted);
        allocation.preload(kind, heads, accepted);
        var labels = new HashMap<Long, String>();
        for (var row : accepted) {
            // 当前批、来源单和入库触发关系须同时成立。任何一层失权都保留原流水三列。
            var doc = parents.get(row.documentId);
            if (!lot.warehouseId.equals(doc.warehouseId) || !lot.materialId.equals(row.materialId)
                    || !(receipt ? row.id.equals(lot.sourceId) : lot.id.equals(row.stockId))
                    || doc.number == null || doc.number.isBlank()
                    || references.label(kind, "materialId", row.materialId) == null
                    || allocation.label(kind, "sourceId", doc.sourceId) == null
                    || allocation.label(kind, "sourceLineId", row.sourceLineId) == null) continue;
            if (kind == refund && (!allocation.dimension(kind, doc.sourceId, "materialId")
                    || !allocation.dimension(kind, doc.sourceId, "stockId"))) continue;
            labels.put(row.id, kind.title + " · " + doc.number);
        }
        return labels;
    }

    /** 子行只由已校验的单头主键读取。 */
    List<CooperationLine> children(long id) {
        return lines.selectList(Wrappers.lambdaQuery(CooperationLine.class)
                .eq(CooperationLine::getDocumentId,id).orderByAsc(CooperationLine::getSeq));
    }

    /** 来源、批次和档案选项分别复核范围，生产行按工序返回剩余可加工数量。 */
    public List<Map<String,Object>> options(CooperationKind k,String field,String keyword,Long parent,
                                            Long warehouseId,Long materialId,Long processId) {
        return options(k,field,keyword,parent,warehouseId,materialId,processId,null);
    }

    /** 仅允许排除本人能修改的外协入库草稿，防止通过指定其他单号探测占用。 */
    public List<Map<String,Object>> options(CooperationKind k,String field,String keyword,Long parent,
                                            Long warehouseId,Long materialId,Long processId,Long editingId) {
        return options(k,field,keyword,parent,warehouseId,materialId,processId,editingId,null);
    }

    /** 制单仅限定生产订单的工序行，不能作为其他类别的来源。 */
    public List<Map<String,Object>> options(CooperationKind k,String field,String keyword,Long parent,
                                            Long warehouseId,Long materialId,Long processId,Long editingId,Long mpsId) {
        require(k,"query");
        if (mpsId!=null) require(k==process && "productionLineId".equals(field) && parent!=null && authorized(k,"mpsId"));
        // 用料经有分页和权限裁剪的物料计划选择器带入，不允许直接按行键查询。
        check(!"sourceBomId".equals(field), "请通过物料计划带入生产订单用料");
        require((k.headers.contains(field) || k.columns.contains(field)) && authorized(k,field));
        if (Set.of("sourceLineId","productionId","productionLineId","mpsId").contains(field)) require(k,"transfer");
        if (editingId!=null && k==process) {
            // 切换制单时只应从生产总量中释放原行，不应把原制单的份额叠加给另一张制单。
            require("productionLineId".equals(field) && parent!=null && authorized(k,"quantity"));
            require(k,"update");
            require(authorized(k,"status") && fields.canEdit(k.resource,"lines"));
            var old=read(k,editingId,false,false);
            require(DRAFT.equals(old.status));
            if (old.mpsId!=null) require(references.label(k,"mpsId",old.mpsId)!=null);
            if (old.productionId!=null) require(references.label(k,"productionId",old.productionId)!=null);
        } else if (editingId!=null) {
            // 当前草稿可能已切换加工来源，原始加工单和新选择的加工单都需有权访问。
            require(k==processin && "sourceLineId".equals(field) && parent!=null);
            require(k,"update");
            require(authorized(k,"status") && authorized(k,"quantity") && fields.canEdit(k.resource,"lines"));
            var existing=read(k,editingId,false,false);
            warehouse(existing.warehouseId);
            require(DRAFT.equals(existing.status));
            // 批量核对原行权限，不得用草稿中已失权的生产行反推其实际占用。
            var original=children(editingId);
            allocation.preload(k,List.of(existing),original);
            require(allocation.label(k,"sourceId",existing.sourceId)!=null);
            for (var line:original) require(allocation.label(k,"sourceLineId",line.sourceLineId)!=null);
            return allocation.options(k,field,keyword,parent,editingId);
        }
        return switch (field) {
            case "sourceId","sourceLineId" -> allocation.options(k,field,keyword,parent);
            case "customerId" -> receipts.customers(keyword);
            case "stockId" -> {
                // 选单与保存共同限制加工采购专用批次，不能借其他部门的原料键查批。
                if (parent != null) {
                    require(k, "transfer");
                    require((k == fabricissue || k == accessoryissue) && allocation.label(k, "sourceLineId", parent) != null);
                }
                // 只能从已通过来源范围校验的真实用料行取得加工单号，不信任另传的根单参数。
                var raw = parent == null ? null : lines.selectById(parent);
                // 原料是否相同本身也属于受控信息，撤销原单物料权限后不能以候选列表探测。
                require(parent == null || raw != null && authorized(material, "materialId")
                        && "BOM".equals(raw.lineType) && Objects.equals(raw.materialId, materialId));
                yield stock.options(k, keyword, warehouseId, materialId, parent, raw == null ? null : raw.documentId);
            }
            default -> {
                // 行库位只能在本次入库的主仓下选择。
                // 制单配码先按来源授权过滤，再带入实际子件；无制单时沿用普通选单。
                var selected=mpsId==null ? List.<MpsLine>of()
                        : references.execution(mpsId,parent,false);
                var options=mpsId!=null ? references.productionOptions(k,parent,keyword,selected)
                        : references.options(k,field,keyword,"binId".equals(field) && warehouseId!=null ? warehouseId : parent);
                if ("productionLineId".equals(field) && parent!=null && authorized(k,"available")) {
                    if (processId!=null) require(authorized(k,"processId"));
                    allocation.productionAvailability(parent,processId,options,editingId);
                }
                if (mpsId!=null) options=allocation.mpsOptions(parent,mpsId,processId,options,editingId,selected);
                yield options;
            }
        };
    }

    /** 来源和本单字段均可见时才返回标识及名称。 */
    private String label(CooperationKind k,String key,Long id) {
        return switch (key) {
            case "sourceId","sourceLineId" -> allocation.label(k,key,id);
            case "customerId" -> receipts.customer(id);
            case "stockId" -> stock.label(k,id);
            default -> references.label(k,key,id);
        };
    }

    /** 只从枚举白名单投影，ID 和十进制数以字符串传输。 */
    private Map<String,Object> visible(CooperationKind k,Object value,List<String> keys,boolean strict) {
        var out=new LinkedHashMap<String,Object>();
        var bean=new BeanWrapperImpl(value);
        out.put("id",bean.getPropertyValue("id").toString());
        for (var key:keys) {
            if (!authorized(k,key)) continue;
            var v=bean.getPropertyValue(key);
            if (v==null) continue;
            if (key.endsWith("Id")) {
                var name=label(k,key,(Long)v);
                if (strict) require(name!=null);
                if (name==null) continue;
                out.put(key.substring(0,key.length()-2)+"Name",name);
            }
            if (v instanceof LocalDateTime time) {
                out.put(key,time.format(AUDIT_TIME));
            } else out.put(key,v instanceof BigDecimal n ? n.stripTrailingZeros().toPlainString() : v.toString());
        }
        return out;
    }

    /** 审计姓名按本业务字段逐项授权，不返回人员主键。 */
    private Map<Long,String> names(CooperationKind k,List<CooperationDocument> docs) {
        var ids=new HashSet<Long>();
        for (var doc:docs) {
            if (authorized(k,"createByName")) ids.add(doc.getCreateBy());
            if (authorized(k,"updateByName")) ids.add(doc.getUpdateBy());
        }
        ids.removeIf(id -> id==null || id<=0);
        if (ids.isEmpty()) return Map.of();
        var result=new HashMap<Long,String>();
        users.selectList(Wrappers.lambdaQuery(UserEntity.class).select(UserEntity::getId,UserEntity::getRealName)
                .in(UserEntity::getId,ids)).forEach(user -> result.put(user.getId(),user.getRealName()));
        return result;
    }

    /** 列表、导出、详情和外发复用同一裁剪路径。按单头分组批量查明细。 */
    private List<CooperationVO> project(CooperationKind k,List<CooperationDocument> docs,boolean detail,boolean strict) {
        if (docs.isEmpty()) return List.of();
        boolean showLines=detail && authorized(k,"lines");
        List<CooperationLine> rows=showLines ? lines.selectList(Wrappers.lambdaQuery(CooperationLine.class)
                .in(CooperationLine::getDocumentId,docs.stream().map(CooperationDocument::getId).toList())
                .orderByAsc(CooperationLine::getDocumentId,CooperationLine::getSeq)) : List.of();
        var grouped=rows.stream().collect(Collectors.groupingBy(CooperationLine::getDocumentId));
        references.preload(k,docs,rows);
        allocation.preload(k,docs,rows);
        var names=names(k,docs);
        // 仅在已授权的本页加工单中标注待审申请，不读取合同、分期或数价。
        Set<Long> pending = k.bom() && authorized(k, "status") && authorized(k, "adjustmentStatus")
                ? adjustments.selectList(Wrappers.lambdaQuery(CooperationAdjustment.class)
                        .select(CooperationAdjustment::getDocumentId)
                        .in(CooperationAdjustment::getDocumentId, docs.stream().map(CooperationDocument::getId).toList())
                        .eq(CooperationAdjustment::getStatus, "PENDING"))
                        .stream().map(CooperationAdjustment::getDocumentId).collect(Collectors.toSet())
                : Set.of();
        var headers=new ArrayList<>(k.headers);
        headers.addAll(READ_ONLY);
        if (k == buyin || k == processin) headers.add("financeApproved");
        var columns=new ArrayList<>(k.columns);
        // 本次退料和核销没有单价金额，批次是从原领料继承的只读列。
        columns.add(k.outside() ? "stockId" : "amount");
        design.fill(k.resource,docs);
        var result=new ArrayList<CooperationVO>();
        for (var doc:docs) {
            var out=visible(k,doc,headers,strict);
            // 来源样单只在获授权的单张详情中回显。列表、外发、导出不带关联主键与配码行键。
            if (k==process && detail && !strict && doc.sampleOrderId!=null && authorized(k,"sampleOrderId")) {
                var label=sampleOrders.getObject().processingNumber(doc.sampleOrderId,false);
                if (label!=null && authorized(k,"sampleOrderId")) {
                    out.put("sampleOrderId",doc.sampleOrderId.toString());
                    out.put("sampleOrderName",label);
                }
            }
            if (detail && !strict && doc.receiptImage != null) receipts.preview(out, doc.receiptImage);
            if (doc.mpsId!=null && !out.containsKey("mpsId") && strict && authorized(k,"mpsId")) require(false);
            out.put("version",doc.version);
            // 仅待审原单出现操作提示，用户可直接定位审批入口。
            if (pending.contains(doc.id)) out.put("adjustmentStatus", "PENDING");
            out.put("extensions",doc.extensions==null ? Map.of() : doc.extensions);
            if (authorized(k,"createByName") && doc.getCreateBy()!=null) out.put("createByName",names.get(doc.getCreateBy()));
            if (authorized(k,"updateByName") && doc.getUpdateBy()!=null) out.put("updateByName",names.get(doc.getUpdateBy()));
            if (showLines) {
                var items=grouped.getOrDefault(doc.id,List.of());
                // 明细逐单复核真实领料类别的字段权，避免一种领料有权就返回其他类别隐藏列。
                var permitted=columns;
                if (k.outside()) {
                    permitted=new ArrayList<>(columns);
                    for (var key:List.of("materialId","spec","stockId")) {
                        if (!items.isEmpty() && authorized(k,key) && !allocation.dimension(k,doc.sourceId,key)) {
                            if (strict) require(false);
                            permitted.remove(key);
                        }
                    }
                }
                design.fillRows(k.resource,doc.id,"lines",items,CooperationLine::getId);
                var data=new ArrayList<Map<String,Object>>();
                for (var row:items) {
                    var item=visible(k,row,permitted,strict);
                    if (row.productionLineId!=null && (!item.containsKey("productionLineId") || !out.containsKey("productionId")
                            || doc.mpsId!=null && !out.containsKey("mpsId"))
                            || row.sourceLineId!=null && (!item.containsKey("sourceLineId") || !out.containsKey("sourceId"))) {
                        if (strict) require(false);
                        item.keySet().removeAll(List.of("styleId","styleName","skuId","skuName","materialId","materialName","po","color","size","spec","stockId","stockName"));
                    }
                    if (row.styleId!=null && !item.containsKey("styleId")) item.keySet().removeAll(List.of("skuId","skuName","po","color","size"));
                    if (row.materialId!=null && !item.containsKey("materialId")) {
                        item.remove("spec");
                        if (k.outside()) item.keySet().removeAll(List.of("stockId","stockName"));
                    }
                    item.put("rowExtensions",row.rowExtensions==null ? Map.of() : row.rowExtensions);
                    data.add(item);
                }
                out.put("lines",data);
            }
            result.add(new CooperationVO(out));
        }
        return result;
    }

    /** 指定关联过滤条件时先核验来源可见性。 */
    private void filter(CooperationKind k,String key,Long id) {
        require(k.headers.contains(key) && authorized(k,key) && label(k,key,id)!=null);
    }

    /** 入口、日期及所有扩展条件均在分页前限制。 */
    private CooperationVO.Listing list(CooperationKind k,Query input,boolean export) {
        return list(k,input,export,null);
    }

    /** 款号使用记录只查加工单本身，不能通过其他来源类型复用加工单授权。 */
    public CooperationVO.Listing styleUsage(Long styleId, PageParam input) {
        require(styleId != null && authorized(CooperationKind.process,"styleId")
                && references.label(CooperationKind.process,"styleId",styleId)!=null);
        return list(CooperationKind.process, new Query(input.getPageNum().intValue(), input.getPageSize().intValue(),
                null,null,null,null,null,null,null,null,null,null, input.getHeaderFilters(), input.getHeaderSort()), false, styleId);
    }

    /** 外协候选在分页和总数统计之前过滤有效工序。绣花筛选另校验工序业务类型查看权。 */
    void filterProcess(CooperationKind kind, LambdaQueryWrapper<CooperationDocument> query, String requiredProcess) {
        if (requiredProcess == null) return;
        // 工序名称的来源查询权限由 authorized 同时检查。
        require(kind == process && authorized(kind, "processId"));
        check("ANY".equals(requiredProcess) || "EMBROIDERY".equals(requiredProcess), "外协工序筛选类型无效");
        var source = "SELECT 1 FROM process_outsource o WHERE o.id = cooperation_document.process_id AND o.deleted = 0";
        if ("EMBROIDERY".equals(requiredProcess)) {
            require(fields.canView(ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, "businessType"));
            query.exists(source + " AND o.business_type = {0}", ProcessEnums.OutsourceBusinessType.EMBROIDERY.getValue());
        } else {
            query.exists(source);
        }
    }

    /** 按款号精确匹配未删除的加工行，复用原列表的单头范围和字段裁剪。 */
    private CooperationVO.Listing list(CooperationKind k,Query input,boolean export,Long styleId) {
        require(k,export ? "export" : "query");
        var q=criteria(k);
        if (styleId!=null) {
            q.exists("SELECT 1 FROM cooperation_line l WHERE l.document_id=cooperation_document.id"
                    + " AND l.deleted=0 AND l.style_id={0}",styleId);
        }
        filterProcess(k, q, input.requiredProcess());
        // 套用工价时按已授权的外发工序精确匹配，同名工序不得混入总数或候选页。
        if (input.processId() != null) {
            filter(k, "processId", input.processId());
            q.eq(CooperationDocument::getProcessId, input.processId());
        }
        if (input.mpsNo()!=null && !input.mpsNo().isBlank()) {
            require(k==process && authorized(k,"mpsId"));
            var ids=references.mpsIds(input.mpsNo());
            if (ids.isEmpty()) q.isNull(CooperationDocument::getId);
            else q.in(CooperationDocument::getMpsId,ids);
        }
        if (input.sourceId()!=null) {
            filter(k,"sourceId",input.sourceId());
            q.eq(CooperationDocument::getSourceId,input.sourceId());
        }
        if (input.employeeId()!=null) {
            filter(k,"employeeId",input.employeeId());
            q.eq(CooperationDocument::getEmployeeId,input.employeeId());
        }
        if (input.supplierId()!=null) {
            filter(k,"supplierId",input.supplierId());
            q.eq(CooperationDocument::getSupplierId,input.supplierId());
        }
        if (input.factoryId()!=null) {
            filter(k,"factoryId",input.factoryId());
            q.eq(CooperationDocument::getFactoryId,input.factoryId());
        }
        if (input.startDate()!=null || input.endDate()!=null) {
            require(authorized(k,"date"));
            check(input.startDate()==null || input.endDate()==null || !input.startDate().isAfter(input.endDate()),"开始日期不能晚于结束日期");
            q.ge(input.startDate()!=null,CooperationDocument::getDate,input.startDate())
                    .le(input.endDate()!=null,CooperationDocument::getDate,input.endDate());
        }
        if (input.keyword()!=null && !input.keyword().isBlank()) {
            require(authorized(k,"number"));
            q.like(CooperationDocument::getNumber,input.keyword().strip());
        }
        if (input.status()!=null && !input.status().isBlank()) {
            require(authorized(k,"status"));
            q.eq(CooperationDocument::getStatus,input.status());
        }
        if (input.extensionFilter()!=null && !input.extensionFilter().isBlank()) design.restrict(q,k.resource,input.extensionFilter());
        // 客户端只传页面列名。档案、人员和来源按原关联字段复核，过滤先于限定范围和分页。
        var headers=new CooperationHeaders(input.headerFilters(),input.headerSort(),key -> headerVisible(k,key)).apply(q);
        // 无展示值过滤时优先沿用数据库分页。筛选时在已有的分段投影中复核。
        boolean checkReceipts = headers == null && restrictReceipts(k, q);
        q.orderByDesc(CooperationDocument::getCreateTime,CooperationDocument::getId);
        var scoped=scoped(k,q,true);
        if (headers!=null || checkReceipts) return displayedPage(k,input,export,scoped,headers);
        var page=documents.selectPage(new Page<>(input.pageNum(),input.pageSize()),scoped);
        return new CooperationVO.Listing(page.getTotal(),project(k,page.getRecords(),export,false));
    }

    /**
     * 取本次可见的订单加工、自动领料关联键 -> 小批量排除无权键 -> 大批量按本次筛选条件分段核对。
     * @param kind 单据类别
     * @param query 尚未追加用户范围的业务查询
     * @return 关联单据达到一整批时为真，调用方须切换到分段授权分页
     */
    boolean restrictReceipts(CooperationKind kind, LambdaQueryWrapper<CooperationDocument> query) {
        // 仅需按关联来源复核的单据使用二次范围判断，手工单继续使用原分页。
        if (kind != material && kind != fabricissue && kind != accessoryissue) return false;
        var linked = criteria(kind);
        if (kind == material) {
            linked.select(CooperationDocument::getId, CooperationDocument::getProductionId)
                    .isNotNull(CooperationDocument::getProductionId);
        } else {
            linked.select(CooperationDocument::getId, CooperationDocument::getSourceId, CooperationDocument::getAutoTriggerId)
                    .isNotNull(CooperationDocument::getAutoTriggerId);
        }
        linked.orderByDesc(CooperationDocument::getCreateTime, CooperationDocument::getId);
        var batch = documents.selectPage(new Page<>(1, 500, false), scoped(kind, linked, true)).getRecords();
        // 平台分段上限也是 500。达到上限不能用不完整集合放行其他记录。
        if (batch.size() >= 500) return true;
        if (batch.isEmpty()) return false;
        // 在同一个可重复读事务中排除无权记录，避免计数或跨页读取越过授权边界。
        var hidden = batch.stream().map(CooperationDocument::getId).collect(Collectors.toSet());
        readableIssues(kind, batch).forEach(row -> hidden.remove(row.id));
        if (!hidden.isEmpty()) query.notIn(CooperationDocument::getId, hidden);
        return false;
    }

    /** 只允许当前单据实际显示的单头列，关联名称映射为原来源权限。 */
    boolean headerVisible(CooperationKind k,String key) {
        if ("financeApproved".equals(key)) return (k == buyin || k == processin) && authorized(k, key);
        String field=key.endsWith("Name") && !READ_ONLY.contains(key) ? key.substring(0,key.length()-4)+"Id" : key;
        return (READ_ONLY.contains(field) || k.headers.contains(field)) && authorized(k,field);
    }

    /** 直接取已裁剪的展示值，不借用 ID。状态与表格及导出保持相同的中文名称。 */
    static String headerValue(Map<String,Object> fields,String key) {
        var value=fields.get(key);
        if ("financeApproved".equals(key)) return CooperationExcelService.display(key, value);
        if (value==null) return null;
        if ("status".equals(key)) {
            return CooperationExcelService.display(key,value)
                    + ("PENDING".equals(fields.get("adjustmentStatus")) ? " 调整待审" : "");
        }
        return value.toString();
    }

    /**
     * 分段复用单头投影 → 过滤已授权文字 → 对完整匹配集稳定排序 → 最后截取请求页。
     * 没有二次排序时只保留当前页，导出明细同样只在最终命中页读取。
     */
    private CooperationVO.Listing displayedPage(CooperationKind k,Query input,boolean export,
            LambdaQueryWrapper<CooperationDocument> scoped,CooperationHeaders headers) {
        long offset=(long)(input.pageNum()-1)*input.pageSize();
        long total=0;
        var sort=headers==null ? null : headers.getHeaderSort();
        var values=new HashMap<Long,String>();
        List<CooperationDocument> rows=new ArrayList<>();
        // 分段大小与导出一致，不按候选总量截断，最终总数只统计已鉴权且命中的单据。
        for (long batch=1; ; batch++) {
            var candidates=documents.selectPage(new Page<>(batch,500,false),scoped).getRecords();
            // 在总数、排序、表头过滤和导出之前过滤无权触发来源；无表头筛选无需先投影整批。
            var docs=readableIssues(k,candidates);
            var view=headers==null ? List.<CooperationVO>of() : project(k,docs,false,false);
            for (int i=0;i<docs.size();i++) {
                var fields=headers==null ? Map.<String,Object>of() : view.get(i).fields();
                if (headers!=null && !headers.matches(key -> headerValue(fields,key))) continue;
                var doc=docs.get(i);
                if (sort!=null) values.put(doc.id,headerValue(fields,sort.getField()));
                if (sort!=null || total>=offset && rows.size()<input.pageSize()) rows.add(doc);
                total++;
            }
            if (candidates.size()<500) break;
        }
        if (sort!=null) {
            // 空标签最后，同名时保持单据创建时间和主键的稳定次序。
            rows.sort(Comparator.comparing(doc -> values.get(doc.id),headers.order()));
            rows=rows.stream().skip(offset).limit(input.pageSize()).toList();
        }
        return new CooperationVO.Listing(total,project(k,rows,export,false));
    }

    /** 普通列表不附带明细。 */
    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public CooperationVO.Listing page(CooperationKind k,Query input) {
        return list(k,input,false);
    }

    /** 导出二次核对操作权。 */
    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public CooperationVO.Listing exportPage(CooperationKind k,Query input) {
        return list(k,input,true);
    }

    /** 单据详情允许人员关联查看。 */
    @Transactional(readOnly=true)
    public Map<String,Object> detail(CooperationKind k,Long id) {
        return project(k,List.of(read(k,id,false,true)),true,false).getFirst().fields();
    }

    /** 动态字段单独更新 -> 锁草稿和原来源 -> 按原单据范围、仓库、批次和可用额度复核。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public void verifyExtensionUpdate(CooperationKind k, Long id) {
        // 仅本人关联的查看权不能用于批量修改。
        require(k,"update");
        require(authorized(k,"status"));
        // 动态值修改不能绕过正常转单的多级来源校验。
        var doc=read(k,id,true,false);
        check(DRAFT.equals(doc.status),"只有草稿可以修改动态字段");
        verify(k,doc,children(id),"update");
    }

    /** 明细工作簿内部使用原行键，写入锁定草稿并复核转单、行组和仓库权限。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public CooperationDocument workbook(CooperationKind k,Long id,boolean writing) {
        require(k,writing ? "import" : "export");
        require(authorized(k,"lines"));
        var doc=read(k,id,writing,!writing);
        // 导出明细工作簿也不能借加工来源绕过实际触发入库单的范围。
        if (!writing) processingAutomation.verifyTrigger(this, k, doc, "export");
        if (writing) {
            require(k,"update");
            require(authorized(k,"status") && fields.canEdit(k.resource,"lines"));
            check(DRAFT.equals(doc.status),"只有草稿可以导入明细动态列");
            warehouse(doc.warehouseId);
            if (k.posting || doc.productionId!=null) require(k,"transfer");
        }
        doc.lines=children(id);
        // 工作簿路径与普通编辑共用真实来源、仓库和额度校验。
        if (writing) verify(k,doc,doc.lines,"update");
        design.fillRows(k.resource,id,"lines",doc.lines,CooperationLine::getId);
        return doc;
    }

    /** 外发不继承人员关联的额外只读范围。 */
    @Transactional(readOnly=true)
    public Map<String,Object> webhook(CooperationKind k,Long id) {
        return project(k,List.of(read(k,id,false,false)),true,true).getFirst().fields();
    }

    /** 仅允许在能查看单据及其状态的情况下查看日志。 */
    public List<CooperationVO.History> history(CooperationKind k,Long id) {
        require(authorized(k,"status"));
        return audit.history(read(k,id,false,true).id, k == material && authorized(material, "noNeedIn"));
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
            int max=Set.of("remark","lineRemark").contains(key)?500:255;
            check(raw.length()<=max,"文本过长，请缩短至 "+max+" 字符以内");
            return raw;
        } catch (NumberFormatException | DateTimeException e) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR,"请核对日期及关联资料");
        }
    }

    /** 仅可提交该入口的授权业务字段，计算、审计、单号和状态不接受表单覆盖。 */
    private void patch(CooperationKind k,Object target,Map<String,String> fieldsToSet,boolean add) {
        var keys=target instanceof CooperationDocument ? k.headers : k.columns;
        var bean=new BeanWrapperImpl(target);
        for (var entry:fieldsToSet.entrySet()) {
            var key=entry.getKey();
            require(keys.contains(key) && authorized(k,key) && fields.canEdit(k.resource+(add?"Create":""),key));
            bean.setPropertyValue(key,parse(bean.getPropertyType(key),entry.getValue(),key));
        }
    }

    /** 锁定后核验行归属。删除受整组和明细列权限共同约束，未提交行组时保持原值。 */
    private List<CooperationLine> merge(CooperationKind k, CooperationUpdateDTO input, List<CooperationLine> stored, boolean add) {
        if (input.getLines()==null) {
            check(!add,"请填写单据明细");
            return stored;
        }
        require(authorized(k,"lines") && fields.canEdit(k.resource+(add?"Create":""),"lines"));
        var existing=stored.stream().collect(Collectors.toMap(CooperationLine::getId,v -> v));
        List<CooperationLine> result=new ArrayList<>();
        for (var item:input.getLines()) {
            var row=item.getId()==null ? new CooperationLine() : existing.remove(item.getId());
            check(row!=null,"明细行重复或不属于当前单据");
            // 换款或换料必须同步处理旧款色、尺码、规格，隐藏的值不能静默带到新对象。
            if (row.id!=null) {
                checkReplacement(row,item.getValues());
                if (k.outside() && item.getValues().containsKey("sourceLineId")
                        && !Objects.equals(row.sourceLineId,parse(Long.class,item.getValues().get("sourceLineId"),"sourceLineId"))) {
                    // 换领料行等同删除原占用再登记，原损耗、实耗等非空字段须全部具备修改权。
                    require(allocation.label(k,"sourceLineId",row.sourceLineId)!=null);
                    var bean=new BeanWrapperImpl(row);
                    require(k.columns.stream().filter(key -> bean.getPropertyValue(key)!=null)
                            .allMatch(key -> authorized(k,key) && fields.canEdit(k.resource,key)));
                }
            }
            Long oldStyle = row.styleId, oldSource = row.sourceLineId, oldSku = row.skuId;
            patch(k,row,item.getValues(),add);
            if (k.columns.contains("skuId") && row.skuId == null) {
                check(row.id != null && oldSku == null && Objects.equals(oldStyle, row.styleId)
                        && Objects.equals(oldSource, row.sourceLineId), "新成品入库请先选择货品规格");
            }
            row.seq=result.size()+1;
            row.rowExtensions=item.getRowExtensions();
            result.add(row);
        }
        // 仅校验被移除行原本有值的列，手工录单不强求生产单或其他行类型的权限。
        for (var deleted:existing.values()) {
            var bean=new BeanWrapperImpl(deleted);
            require(k.columns.stream().filter(key -> bean.getPropertyValue(key)!=null)
                    .allMatch(key -> authorized(k,key) && fields.canEdit(k.resource,key)));
        }
        return result;
    }

    /** 允许显式提交新选项或空值，提交后仍须通过逐列修改权限校验。 */
    static void checkReplacement(CooperationLine old,Map<String,String> patch) {
        if (patch.containsKey("styleId") && !Objects.equals(old.styleId,parse(Long.class,patch.get("styleId"),"styleId"))) {
            check((old.color==null || patch.containsKey("color")) && (old.size==null || patch.containsKey("size")),
                    "更换款号时须同时更新原颜色和尺码，请核对字段权限");
        }
        // 换领料行会改变损耗归属，不得把无权操作的历史损耗静默转记到另一批次。
        if (old.lossQuantity!=null && patch.containsKey("sourceLineId")
                && !Objects.equals(old.sourceLineId,parse(Long.class,patch.get("sourceLineId"),"sourceLineId"))) {
            check(patch.containsKey("lossQuantity"),"更换领料行时须同时核对损耗数量及字段权限");
        }
        if (patch.containsKey("materialId") && !Objects.equals(old.materialId,parse(Long.class,patch.get("materialId"),"materialId"))) {
            check(old.spec==null || patch.containsKey("spec"),"更换物料时须同时更新原规格，请核对字段权限");
        }
    }

    /** 交期、行类型、数量及金额精度是所有输入渠道共用的业务约束。 */
    static void calculate(CooperationKind k,CooperationDocument doc,List<CooperationLine> rows) {
        check(!rows.isEmpty() && rows.size()<=500,"请填写 1 至 500 条明细");
        var header=new BeanWrapperImpl(doc);
        for (var key:k.required) {
            if (k.headers.contains(key)) check(header.getPropertyValue(key)!=null,"请补齐单头必填项");
        }
        check(doc.dueDate==null || !doc.dueDate.isBefore(doc.date),"交期不能早于开单日期");
        var quantity=ZERO;
        var total=doc.extraFee==null ? ZERO : doc.extraFee;
        boolean priced=true;
        for (var line:rows) {
            var item=new BeanWrapperImpl(line);
            for (var key:k.required) {
                if (k.columns.contains(key)) check(item.getPropertyValue(key)!=null,"请补齐明细必填项");
            }
            boolean bom="BOM".equals(line.lineType);
            check("OUTPUT".equals(line.lineType) || bom && k.bom(),"当前单据不支持该明细类型");
            boolean raw=bom || !k.columns.contains("styleId");
            check(raw ? line.materialId!=null && line.styleId==null && line.productionLineId==null
                        && line.po==null && line.color==null && line.size==null
                    : line.styleId!=null && line.materialId==null && line.spec==null,"请核对行类型和款号、物料归属");
            // 实耗与损耗可单独登记。普通退料必须有实际退回数量。
            check(line.quantity.signum()>=0 && (line.lossQuantity==null || k==consume && line.lossQuantity.signum()>=0)
                    && line.occupiedQuantity().signum()>0,
                    k==consume ? "实耗和损耗不能为负，合计必须大于零" : "明细数量必须大于零");
            check(k!=settle || line.price!=null,"请填写结算单价");
            line.amount=line.price==null ? null : line.quantity.multiply(line.price).setScale(8,RoundingMode.HALF_UP);
            if (line.amount!=null) check(line.amount.precision()<=26,"行金额超出范围");
            if (bom) continue;
            quantity=quantity.add(line.occupiedQuantity());
            if (line.amount==null) priced=false;
            else total=total.add(line.amount);
        }
        check(quantity.signum()>0,"至少需要一条产出明细");
        check(quantity.setScale(8).precision()<=26 && total.setScale(8).precision()<=26,"合计超出范围");
        doc.totalQuantity=quantity;
        // 缺少单价时不展示误导性的部分金额或零元。
        doc.totalAmount=priced ? total : null;
    }

    /** 释放和冲销时仍需原仓权限，避免停用档案导致永远无法释放。 */
    void warehouse(Long id) {
        if (id==null) return;
        var scope=resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE);
        require(references.canSeeWarehouse(id) && (scope.kind()==ResolvedDataScope.Kind.ALL
                || scope.kind()==ResolvedDataScope.Kind.WAREHOUSES && scope.warehouseIds().contains(id)));
    }

    /** 同一事务内先锁来源再锁库存，库存事件以原版本加一记账。 */
    void verify(CooperationKind k,CooperationDocument doc,List<CooperationLine> rows,String action) {
        warehouse(doc.warehouseId);
        boolean forward=Set.of("create","update","approve","post").contains(action);
        // 出库客户是入库自行指定的销售对象，绝不从供应商或加工厂推定。
        if (doc.customerId != null) require(authorized(k, "customerId") && receipts.customer(doc.customerId) != null);
        if (doc.sampleOrderId!=null) {
            // 普通更新、动态字段、明细工作簿、加工调整试算及审批均须复查真实来源。
            require(k==process && authorized(k,"sampleOrderId"));
            if ("update".equals(action)) require(k,"transfer");
            if (!forward) {
                // 允许已停用档案的旧单退出，但不能借作废或删除越过原单权限。
                require(sampleOrders.getObject().processingNumber(doc.sampleOrderId,true)!=null);
            } else if (!"create".equals(action)) {
                // 新建已在原单锁内核对。后续以有效占用保护来源，不反向锁定样单。
                var source=sampleOrders.getObject().processingSource(doc.sampleOrderId,false,false);
                require(authorized(k,"sampleOrderId"));
                SampleProcessingGuard.verify(source,doc,rows);
            }
        }
        if (forward) calculate(k,doc,rows);
        // 入库触发领料时，加工单是额度来源，入库单是另一项必须独立复核的授权来源。
        processingAutomation.verifyTrigger(this, k, doc, action);
        var selected=allocation.verify(k,doc,rows,action);
        if (forward) references.verify(k,doc,rows,selected);
        // 仅在原仓和上游授权均通过后提示财务占用，拦截必须先于库存冲销。
        guardExpense(k,action,doc.id,finance);
        stock.verify(k,doc,rows,action);
    }

    /** 同一单头使用原状态与版本条件，二次核验操作范围。 */
    void persist(CooperationKind k,CooperationDocument doc,String previous) {
        RequestUtil.verifyCurrentSession();
        if (previous==null) {
            check(documents.insert(doc)==1,"创建失败，请刷新重试");
            return;
        }
        var q=Wrappers.lambdaUpdate(CooperationDocument.class).eq(CooperationDocument::getId,doc.id)
                .eq(CooperationDocument::getKind,k.name()).eq(CooperationDocument::getStatus,previous);
        // 原单从库中读出时已有时间，须清空以便公共填充器写入本次操作时间。
        doc.setUpdateTime(null);
        check(documents.update(doc,scopes.update(q,k.scope,CooperationDocument::getDepartmentId,CooperationDocument::getCreateBy))==1,
                "单据状态、版本或授权已变更，请刷新重试");
    }


    /** 附属结算事务持有原单锁，按相同部门、人员、版本和状态推进原单修订并记录审计。 */
    public void recordSettlement(CooperationDocument doc, String action) {
        check(CooperationKind.settle.name().equals(doc.kind) && POSTED.equals(doc.status), "仅已过账原单可办理结算");
        doc.setUpdateTime(null);
        persist(CooperationKind.settle, doc, doc.status);
        audit.record(doc, action, doc.status);
    }

    /** 先前没有行键的明细按新增处理，删除、插入和动态列写入同一个事务。 */
    private void persistLines(CooperationKind k,CooperationDocument doc,List<CooperationLine> stored,
                              List<CooperationLine> rows,List<Long> oldKeys,boolean add) {
        var retained=new HashSet<>(oldKeys);
        var removed=stored.stream().map(CooperationLine::getId).filter(id -> !retained.contains(id)).toList();
        if (!removed.isEmpty() && k == settle) statements.guardRemoved(k, removed);
        if (!removed.isEmpty()) check(lines.deleteByIds(removed)==removed.size(),"删除明细时版本已变化");
        for (var row:rows) {
            row.documentId=doc.id;
            if (!retained.contains(row.id)) {
                row.version=0;
                row.deleted=false;
                check(lines.insert(row)==1,"新建明细失败");
            } else {
                // 旧行沿用主键，更新时间由本次保存重新填充。
                row.setUpdateTime(null);
                check(lines.updateById(row)==1,"明细已变化，请刷新");
            }
        }
        design.saveRows(k.resource,doc.id,"lines",rows,oldKeys,rows.stream().map(CooperationLine::getId).toList(),add);
    }

    /** 新建时按本人所在部门确定初始范围，禁止在不可见部门下建单。 */
    private CooperationDocument init(CooperationKind k) {
        var doc=new CooperationDocument();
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


    /** 单头已加锁 -> 比对库存流水原始维度 -> 只允许追加新行或改动不改变历史归属的字段。 */
    static void protectHistory(CooperationDocument old, CooperationDocument doc, List<CooperationLine> historical,
                               List<CooperationLine> rows) {
        if (historical.isEmpty()) return;
        check(Objects.equals(old.warehouseId,doc.warehouseId) && Objects.equals(old.sourceId,doc.sourceId)
                && Objects.equals(old.customerId, doc.customerId),
                "已有库存流水，不能更换仓库或来源单据，请保留原单并另开新单");
        // 同一批次号由单号和行序组成。即使已经冲销，行序和款色码也不能被重排、替换或删除。
        var current=rows.stream().collect(Collectors.toMap(CooperationLine::getId,row -> row));
        for (var prior:historical) {
            var row=current.get(prior.id);
            check(row!=null && Objects.equals(prior.seq,row.seq) && Objects.equals(prior.lineType,row.lineType)
                    && Objects.equals(prior.rollCount, row.rollCount)
                    && (doc.kind == null || !Set.of(buyin.name(), processin.name(), buyreturn.name(), processreturn.name()).contains(doc.kind)
                        || Objects.equals(prior.price, row.price)
                        || prior.price != null && row.price != null && prior.price.compareTo(row.price) == 0)
                    && Objects.equals(prior.sourceLineId,row.sourceLineId) && Objects.equals(prior.stockId,row.stockId)
                    && Objects.equals(prior.binId,row.binId) && Objects.equals(prior.styleId,row.styleId) && Objects.equals(prior.skuId,row.skuId) && Objects.equals(prior.po,row.po)
                    && Objects.equals(prior.color,row.color) && Objects.equals(prior.size,row.size)
                    && Objects.equals(prior.materialId,row.materialId) && Objects.equals(prior.spec,row.spec),
                    "已有库存流水，不能删除、重排行或更换原批次资料，请保留原单并另开新单");
        }
    }

    /**
     * 校验通知转出的外协领料。先比仓库、来源和行数 -> 逐行核对原主键、批次、数量及物料 -> 放行其他授权变更。
     * @param previous 原领料单
     * @param current 合并后的单头
     * @param original 已锁单头下，按原行序读取的持久化明细
     * @param rows 当前提交的完整明细
     * @throws BusinessException 替换、增删或调整任一配库行时拒绝
     */
    static void protectNotice(CooperationDocument previous, CooperationDocument current,
                              List<CooperationLine> original, List<CooperationLine> rows) {
        // 按原行序保持批次映射；单价和备注仍允许依授权填写。
        check(Objects.equals(previous.warehouseId, current.warehouseId)
                && Objects.equals(previous.sourceId, current.sourceId) && original.size() == rows.size(),
                "自动转出的单据不能换仓、换来源或增删明细");
        // 按顺序一对一核验，防止以同批次新行替换既有分配。
        for (int index = 0; index < rows.size(); index++) {
            // 原行取独立的数据库查询，避免复用 merge 已经改过的对象。
            var before = original.get(index);
            // 比较编辑后的原始物料维度，不受金额计算或价格更新影响。
            var after = rows.get(index);
            // 小数尾零不同但值相同不应误判为配量变化。
            check(before.id.equals(after.id) && Objects.equals(before.lineType, after.lineType)
                    && Objects.equals(before.sourceLineId, after.sourceLineId)
                    && Objects.equals(before.stockId, after.stockId) && Objects.equals(before.materialId, after.materialId)
                    && Objects.equals(before.spec, after.spec) && after.quantity != null
                    && before.quantity.compareTo(after.quantity) == 0,
                    "自动转出的明细不能替换、重排或更改配量");
        }
    }

    /** 按订单、制单、工序及工厂规范化分组 -> 拦截同组重复及无来源草稿 -> 返回按锁定顺序排列的原下标。 */
    static Collection<Integer> allocationOrder(List<CooperationUpdateDTO> drafts) {
        // 以原始主键排序，不按可有前导零的输入文本分组。未指定制单的普通订单先占用。
        var groups = new TreeMap<List<Long>, Integer>(Comparator.<List<Long>, Long>comparing(key -> key.get(0))
                .thenComparing(key -> key.get(1)).thenComparing(key -> key.get(2)).thenComparing(key -> key.get(3)));
        for (int i = 0; i < drafts.size(); i++) {
            // 仅新建，不允许跨单更新。逐项复用单据的主键解析及正值校验。
            var draft = drafts.get(i);
            check(draft.getId() == null && draft.getVersion() == null, "批量分配仅可新建外协草稿");
            // 原顺序为生产订单、制单、外发工序、工厂。
            var group = new ArrayList<Long>();
            for (var key : List.of("productionId", "mpsId", "processId", "factoryId")) {
                // 允许未拆分的订单不选制单，其他三个维度必须明确。
                var id = (Long) parse(Long.class, draft.getValues().get(key), key);
                check(id != null || "mpsId".equals(key), "批量分配须选择生产订单、加工厂和外发工序");
                group.add(id == null ? 0L : id);
            }
            // 同组行应在同一单内分配，避免复制草稿时漏换工厂导致重复下达。
            check(groups.put(group, i) == null, "同订单、制单、工序和加工厂请合并为一张草稿");
        }
        // 下标只用于请求内顺序恢复，不参与来源行定位。
        return groups.values();
    }

    /** 通知按厂分单时，每张生产单须完整对应一张草稿；工序与数量由经办人分单填写。 */
    static void verifyNoticeDrafts(List<CooperationUpdateDTO> drafts, Long factoryId, Map<Long, Set<Long>> expected) {
        check(drafts.size() == expected.size(), "草稿数与选择的生产单数不一致");
        var pending = new HashSet<>(expected.keySet());
        for (var draft : drafts) {
            var values = draft.getValues();
            var productionId = (Long) parse(Long.class, values.get("productionId"), "productionId");
            check(pending.remove(productionId) && factoryId.equals(parse(Long.class, values.get("factoryId"), "factoryId"))
                    && parse(Long.class, values.get("mpsId"), "mpsId") == null, "请选择同一工厂的生产单逐单办理");
            check(draft.getLines() != null && !draft.getLines().isEmpty(), "通知转外协须提供全部生产行");
            var remaining = new HashSet<>(expected.get(productionId));
            for (var row : draft.getLines()) {
                var cells = row.getValues();
                if ("BOM".equals(cells.get("lineType"))) continue;
                var key = parse(Long.class, cells.get("productionLineId"), "productionLineId");
                check("OUTPUT".equals(cells.get("lineType")) && remaining.remove(key), "生产行重复或不属于本张草稿");
            }
            check(remaining.isEmpty(), "通知转外协不能遗漏生产行");
        }
    }

    /** 复核转单、新增权 -> 固定次序调用原整单保存 -> 返回草稿主键。异常由本事务回滚所有单据、占用和审计。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public List<String> allocate(CooperationKind kind, CooperationUpdateDTO.Allocations input) {
        // 固定入口，不允许用该操作代替其他业务单据的保存。
        check(kind == process, "仅外协加工单支持批量分配");
        require(process, "transfer");
        require(process, "add");
        var order = allocationOrder(input.drafts());
        var notice = input.notice();
        if (notice != null) {
            var versions = new TreeMap<Long, Integer>();
            for (var production : notice.productions()) {
                check(versions.put(production.id(), production.version()) == null, "生产单不能重复选择");
            }
            // 批量保存前统一锁定同源生产单，任一来源过期即停止，不产生前半批草稿。
            var expected = customOrders.getObject().lockFactoryBatch(notice.id(), notice.version(), notice.factoryId(), versions);
            verifyNoticeDrafts(input.drafts(), notice.factoryId(), expected);
        }
        // 每张草稿完整校验授权和动态列，前一张已保存的数量会被后一张重新计算。
        var result = new ArrayList<String>(Collections.nCopies(input.drafts().size(), null));
        for (int index : order) {
            // 按原下标返回生成的字符串主键。
            result.set(index, save(process, input.drafts().get(index), true));
        }
        return result;
    }

    /** 预览和提交须同时具备外协查询、新增、转单及实际填写的独立字段权限。 */
    private void requireSampleTransfer() {
        require(process,"add");
        require(process,"transfer");
        require(granted("sample:order:transferProcess") && authorized(process,"sampleOrderId")
                && authorized(process,"status") && List.of("date","factoryId","dueDate","processId","lines",
                "lineType","styleId","color","size","quantity").stream().allMatch(key ->
                authorized(process,key) && fields.canEdit(process.resource+"Create",key)));
    }

    /**
     * 查询原单配码，不占用单据。开放应用同时核对样单详情权限。
     * @param id 样单主键
     * @return 已裁剪的授权来源
     */
    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public SampleProcessingVO sampleSource(Long id) {
        // 预览本身不要求开放应用持有写路由。按最小权限可只单独预览。
        requireSampleTransfer();
        var source=sampleOrders.getObject().processingSource(id,true,false);
        requireSampleTransfer();
        return source;
    }

    /**
     * 在同一事务内锁定样单、核实配码与占用，再进入原加工单草稿的授权、发号、扩展及审计流程。
     * @param input 用户明确选择的样单、逐行版本和新加工单正文
     * @return 外协加工单字符串主键
     */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public String transferSample(SampleProcessingDTO input) {
        // 新路由不能替代原单或目标操作授权，单独授予普通新增也不能指定样单来源。
        RequestUtil.requireOpenRoute("GET /openapi/sample/order/{id}/processing-source");
        RequestUtil.requireOpenRoute("POST /openapi/cooperation/process");
        RequestUtil.requireOpenRoute("GET /openapi/cooperation/process/{id}");
        requireSampleTransfer();
        var source=sampleOrders.getObject().processingSource(input.id(),true,true);
        requireSampleTransfer();
        check(input.draft()!=null && input.draft().getId()==null && input.draft().getVersion()==null,
                "样单转外协只能新建加工草稿");
        return save(process,input.draft(),true,null,source,input);
    }

    /** 仅草稿允许修改，原单无权字段从数据库保留。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public String save(CooperationKind k,CooperationUpdateDTO input,boolean add) {
        return save(k, input, add, null);
    }

    /** 进入现有保存流程 -> 自动转出仅允许新建时附带服务端触发键 -> 逐列授权并写入。 */
    String save(CooperationKind k, CooperationUpdateDTO input, boolean add, Long triggerId) {
        return save(k,input,add,triggerId,null,null);
    }

    /** 专用转单的预览来自当前事务锁定的样单，任何普通保存都不接收此上下文。 */
    private String save(CooperationKind k, CooperationUpdateDTO input, boolean add, Long triggerId,
                        SampleProcessingVO source, SampleProcessingDTO transfer) {
        require(k,add?"add":"update");
        require(authorized(k,"status"));
        check(add ? input.getId()==null && input.getVersion()==null : input.getId()!=null && input.getVersion()!=null,
                "请核对单据标识和版本");
        var previous=add ? null : read(k,input.getId(),true,false);
        var doc=add ? init(k) : new CooperationDocument();
        if (add) {
            doc.id=ids.nextLongId();
            doc.autoTriggerId=triggerId;
        } else {
            check(DRAFT.equals(previous.status) && Objects.equals(previous.version,input.getVersion()),"只允许修改当前版本的草稿");
            warehouse(previous.warehouseId);
            if (previous.productionId!=null) require(k,"transfer");
            BeanUtils.copyProperties(previous,doc);
        }
        patch(k,doc,input.getValues(),add);
        if (doc.receiptImage != null) receipts.bind(add ? null : previous.receiptImage, doc.receiptImage);
        if (previous!=null && !Objects.equals(doc.mpsId,previous.mpsId)) {
            // 切换制单需整组重核生产行，禁止只改头导致原行和新制单脱节。
            require(input.getLines()!=null && fields.canEdit(k.resource,"productionLineId"));
            if (previous.mpsId!=null) require(references.label(k,"mpsId",previous.mpsId)!=null);
        }
        var stored=add ? List.<CooperationLine>of() : children(doc.id);
        var rows=merge(k,input,stored,add);
        var oldKeys=rows.stream().map(CooperationLine::getId).toList();
        for (var row:rows) {
            if (row.id==null) row.id=ids.nextLongId();
            row.documentId=doc.id;
        }
        if (source!=null) {
            // 只接受样单转单专用入口提供的受锁来源，原料、费用等继续走同一表单的字段权限。
            require(add && k==process && triggerId==null && transfer!=null && transfer.draft()==input);
            SampleProcessingGuard.bind(source,transfer,doc,rows);
        } else if (previous!=null && previous.sampleOrderId!=null) {
            SampleProcessingGuard.protect(previous,doc);
        }
        // 作废采购释放数量，保留原加工行的物料和规格，防止反审后来源被改挂。
        if (!add && k == material && input.getLines() != null) {
            ProcessingService.protectSources(documents.processingHistory(doc.id), rows);
        }
        if (!add && k.posting && k!=settle) {
            // 未过账的领料草稿尚无流水，也必须保留配库通知原始承接关系。
            if (previous.autoTriggerId != null || k.pick() && noticeClaims.transferred(k.name(), doc.id)) {
                // 按锁定单头复核通知转出的原有来源、批次和数量。
                protectNotice(previous, doc, children(doc.id), rows);
            }
            // merge 会在原明细对象上写入变更，必须从数据库独立读取原始记账维度。
            protectHistory(previous,doc,documents.inventoryHistory(doc.id),rows);
        }
        verify(k,doc,rows,add?"create":"update");
        design.validateRequired(k.resource,doc,previous);
        if (add) doc.number=numbers.generateOrderNo(k.number);
        persist(k,doc,add?null:DRAFT);
        if (input.getLines()!=null) persistLines(k,doc,stored,rows,oldKeys,add);
        design.save(k.resource,doc.id,input.getExtensions(),add);
        audit.record(doc,add?"add":"update",add?null:DRAFT);
        log.info("{} - 保存草稿, id: {}",k.title,doc.id);
        return doc.id.toString();
    }

    /** 过账单只能先冲销，退回已审后再反审核或作废。 */
    static String next(CooperationKind k,String status,String action) {
        check(k.transitions().contains(action),"当前单据不支持此操作");
        String next=switch (action) {
            case "approve" -> DRAFT.equals(status) ? APPROVED : null;
            case "unapprove" -> APPROVED.equals(status) ? DRAFT : null;
            case "post" -> APPROVED.equals(status) ? POSTED : null;
            case "reverse" -> POSTED.equals(status) ? APPROVED : null;
            case "void" -> DRAFT.equals(status) || APPROVED.equals(status) ? VOID : null;
            case "delete" -> DRAFT.equals(status) || VOID.equals(status) ? status : null;
            default -> null;
        };
        check(next!=null,"单据当前状态不允许此操作");
        return next;
    }

    /** 持有外协单头锁后核对所有部门的有效异常费，避免冲销入库或撤回加工单时留下失效来源。 */
    static void guardExpense(CooperationKind kind, String action, Long id, FinanceDocumentDao finance) {
        if (kind != process && kind != processin) return;
        if (!Set.of("unapprove", "reverse", "void", "delete").contains(action)) return;
        // 作废或冲销仅解除业务占用，历史费用仍需保留已引用的来源。
        boolean deleting = "delete".equals(action);
        // 不按本人范围过滤完整性约束，也不向无财务权限的用户透出单号和费用内容。
        check(!finance.exists(Wrappers.lambdaQuery(FinanceDocument.class)
                .eq(FinanceDocument::getKind, FinanceKind.payableexpense.name())
                .eq(kind == process, FinanceDocument::getProcessId, id)
                .eq(kind == processin, FinanceDocument::getProcessInId, id)
                .notIn(!deleting, FinanceDocument::getStatus, FinanceKind.Status.VOID.name(), FinanceKind.Status.REVERSED.name())),
                deleting ? "已有应付异常费用单引用，请保留外协单历史"
                        : "外协单仍被应付异常费用单引用，请先解除关联、作废或冲销费用单");
    }

    /** 复核审批范围 -> 仅预览当前版本草稿 -> 提交时仍须在锁内重新计算。 */
    @Transactional(readOnly = true)
    public CooperationVO.ApprovalPlan approvalPlan(CooperationKind k, Long id) {
        check(ProcessingAutomation.supports(k), "仅物料加工及其入库单提供审核配库");
        require(k, "approve");
        require(authorized(k, "status"));
        // 不开放人员关联的扩大查看范围。
        var doc = read(k, id, false, false);
        warehouse(doc.warehouseId);
        check(DRAFT.equals(doc.status), "只允许预览草稿的审核配库");
        return processingAutomation.plan(this, k, doc);
    }

    /** 逐操作校验，不允许通过指定状态绕过审批或库存处理。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public String transition(CooperationKind k,String action,CooperationUpdateDTO.Transition input) {
        require(k,action);
        require(authorized(k,"status"));
        var doc=read(k,input.id(),true,false);
        check(Objects.equals(doc.version,input.version()),"单据版本已更新，请刷新");
        String previous=doc.status;
        String target=next(k,previous,action);
        // 加工领料单已锁，作废可用于撤签，直接删除会丢失原目标。
        if ((k == fabricissue || k == accessoryissue) && "delete".equals(action)) {
            deliverySignatures.beforeIssueDelete(doc.id);
        }
        // 发单审核与撤审在同一事务约束框架协议，采购和加工按实际档案身份校验。
        if (Set.of(buy, process, material).contains(k) && Set.of("approve", "unapprove", "void").contains(action)) {
            agreements.cooperation(doc, k, "approve".equals(action));
        }
        // 自动化参数不得用于其他单据或状态。普通审批保持原先的双字段报文。
        boolean processingApproval = ProcessingAutomation.supports(k) && "approve".equals(action);
        check(processingApproval || input.rawPicks() == null && input.inWarehouseId() == null
                && input.noNeedIn() == null && input.planFingerprint() == null, "本操作不接收加工配库");
        if (k.bom() && Set.of("delete", "unapprove", "void").contains(action)) {
            // 调整待审不可撤单，生效后只允许再申请差量。即使已驳回也需为审计保留原单。
            var linked = Wrappers.lambdaQuery(CooperationAdjustment.class)
                    .eq(CooperationAdjustment::getDocumentId, doc.id)
                    .eq("void".equals(action), CooperationAdjustment::getStatus, "PENDING")
                    .in("unapprove".equals(action), CooperationAdjustment::getStatus, "PENDING", APPROVED);
            check(!adjustments.exists(linked), "存在关联调整申请，请先处理待审申请并保留已生效的调整历史");
        }
        if (k == consume && "reverse".equals(action)) statements.guardConsumption(doc.id);
        if (k==settle && Set.of("post","approve","reverse").contains(action)) require(authorized(k,"totalAmount"));
        // 同一组受锁保护的行同时用于原仓过账与在外流水。
        var rows=children(doc.id);
        if (Set.of(buy, process, material).contains(k) && Set.of("unapprove", "delete", "void").contains(action)) {
            boolean deleting = "delete".equals(action);
            if (k == material) {
                check(!documents.processingReferenced(doc.id, deleting),
                        deleting ? "已有采购记录，须保留来源单" : "请先撤销加工用料对应的有效采购单");
            }
            check(!finance.prepaymentReferences(k.name().toUpperCase(java.util.Locale.ROOT), doc.id, deleting),
                    deleting ? "已有预付款记录，须保留来源单" : "请先作废或冲销关联预付款单");
        }
        if (k == settle && Set.of("reverse", "unapprove", "delete", "void").contains(action)) {
            statements.guardCooperation(doc, "delete".equals(action));
        }
        if (Set.of("unapprove", "void", "delete").contains(action)) {
            // 处理入库触发的领料。其业务来源仍是加工单，不能只依据直接来源判断。
            processingAutomation.beforeRelease(this, k, doc, action);
        }
        if (k == buyin || k == processin) {
            if ("approve".equals(action)) receipts.proof(doc.receiptImage, authorized(k, "receiptImage"), k.permission);
            if ("reverse".equals(action)) {
                check(!Boolean.TRUE.equals(doc.financeApproved), "请先撤销入库财审");
                receipts.release(doc.id, doc.receiptSaleId, doc.receiptSaleVersion, k.permission);
                doc.receiptSaleId = null;
                doc.receiptSaleVersion = null;
            }
        }
        verify(k, doc, rows, action);
        if ("delete".equals(action)) {
            // 作废释放预占但保留原通知的下游追踪键。
            if (k.pick()) check(!noticeClaims.transferred(k.name(), doc.id), "通知转出的领料单请保留原单并作废");
            // 已冲销的单据仍是历史流水来源，允许作废释放占用，但禁止删除原单。
            if (k.posting && k!=settle) check(documents.inventoryHistory(doc.id).isEmpty(),"已有库存流水，请保留单据并作废");
            RequestUtil.verifyCurrentSession();
            var q=Wrappers.lambdaQuery(CooperationDocument.class).eq(CooperationDocument::getId,doc.id)
                    .eq(CooperationDocument::getVersion,doc.version).eq(CooperationDocument::getKind,k.name())
                    .eq(CooperationDocument::getStatus,previous);
            check(documents.delete(scopes.query(q,k.scope,CooperationDocument::getDepartmentId,CooperationDocument::getCreateBy))==1,
                    "当前版本无法删除，请刷新重试");
        } else {
            doc.status=target;
            // 先绑定目标键再持久化来源，关联销售使用本次实际库存，不传播加工价。
            boolean receiptPost = (k == buyin || k == processin) && "post".equals(action);
            if (receiptPost) receipts.prepare(k, doc,
                    List.of("date", "warehouseId", "customerId", "sourceId", "sourceLineId", "quantity")
                            .stream().allMatch(key -> authorized(k, key)));
            persist(k,doc,previous);
            if (receiptPost) receipts.generate(doc, rows);
            // 仅整件外协成品计入生产订单结案。库存、订单和同步制单共享本次过账或冲销事务。
            if (("post".equals(action) || "reverse".equals(action)) && (k == processin || k == processreturn)) {
                productionClosing.getObject().afterCooperation(k, doc.id, "reverse".equals(action));
            }
            if (k.outside() && ("post".equals(action) || "reverse".equals(action))) {
                // 单头乐观锁更新完成后以新版本追加不可变流水，失败随本次库存变化一起回滚。
                outside.record(k,doc,rows,action);
            }
        }
        // 免入库仅为本次审核选择。沿用原审批事件留痕，业务历史按字段查看权限裁剪。
        audit.record(doc, Boolean.TRUE.equals(input.noNeedIn()) ? "approveNoIn" : action, previous);
        if (processingApproval) {
            // 来源先达到已审状态，子单复用正常转单路径。任何一步失败都在本事务回滚。
            processingAutomation.generate(this, k, doc, input);
        }
        log.info("{} - {}, id: {}",k.title,action,doc.id);
        return doc.id.toString();
    }
}
