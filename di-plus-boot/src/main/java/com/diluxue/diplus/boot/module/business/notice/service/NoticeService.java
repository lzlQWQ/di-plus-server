package com.diluxue.diplus.boot.module.business.notice.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockLots;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import org.springframework.beans.factory.annotation.Autowired;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.business.basic.warehouse.service.WarehouseUsage;
import com.diluxue.diplus.boot.module.business.notice.controller.admin.NoticeController.OptionQuery;
import com.diluxue.diplus.boot.module.business.notice.controller.admin.NoticeController.Query;
import com.diluxue.diplus.boot.module.business.notice.dao.NoticeDao;
import com.diluxue.diplus.boot.module.business.notice.dao.NoticeLineDao;
import com.diluxue.diplus.boot.module.business.notice.domain.dto.NoticeUpdateDTO;
import com.diluxue.diplus.boot.module.business.notice.domain.entity.NoticeDocument;
import com.diluxue.diplus.boot.module.business.notice.domain.entity.NoticeLine;
import com.diluxue.diplus.boot.module.business.notice.domain.vo.NoticeVO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 面辅料通知共用服务。授权按档案、领料入口、仓库和单据范围取交集。
 * 需求、库存、转出分别由通知、配库行和标准领料单接管，通知不生成实存流水。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class NoticeService {
    /** 头及下游约束。 */
    private final NoticeDao documents;
    /** 需求行。 */
    private final NoticeLineDao lines;
    /** 生产及外协来源。 */
    private final NoticeSource sources;
    /** 共享库存占用。 */
    private final NoticeStock stock;
    /** 智能调拨与关联单据约束。 */
    @org.springframework.beans.factory.annotation.Autowired
    private NoticeAllot allot;
    @Autowired
    private StockService inventory;
    @Autowired
    private StockLots snapshots;
    @Autowired
    private FileService files;
    @Autowired
    private AutomationService automation;
    /** 只存在于实际配库记录上的现场标识。 */
    static final Set<String> TAGS = Set.of("dyeLot","caseCode","groupCode","rollCode","frameCode","scanCode");
    /** 记录范围。 */
    private final DataScopeOperations scopes;
    /** 仓库范围及建档部门。 */
    private final DataScopeResolver resolver;
    /** 字段访问控制。 */
    private final FieldAccess fields;
    /** 头行动态字段。 */
    private final PageDesignService design;
    /** 审计事件记录。 */
    private final NoticeAudit audit;
    /** 仓库档案。 */
    private final BasicWarehouseDao warehouses;
    /** 审计姓名。 */
    private final UserDao users;
    /** 通用业务单号。 */
    private final BizNoUtil numbers;
    /** 主键生成器。 */
    private final SnowflakeIdGenerator ids;
    /** 明细与配库需要组授权的派生字段。 */
    private static final Set<String> DETAILS=Set.of("demand","quantity","lineRemark","materialId","spec","color","unit","remaining");
    private static final Set<String> STOCK=Set.of("lotId","allocatedQuantity","targetId");
    /** 单据流程只接受声明的合法转换。 */
    private static final String DRAFT="DRAFT", APPROVED="APPROVED", ALLOCATED="ALLOCATED", TRANSFERRED="TRANSFERRED", VOID="VOID";

    /** 只返回可公开的失败原因。 */
    static void check(boolean ok,String message) {
        if (!ok) throw new BusinessException(UserErrorCode.PARAM_ERROR,message);
    }

    /** 权限不足不区分不存在、越权和已撤销。 */
    static void require(boolean ok) {
        if (!ok) throw new BusinessException(UserErrorCode.NO_PERMISSION,"请核对通知、来源单、仓库和字段权限");
    }

    /** 在当前请求身份下校验，不能用 API 权限替代账号权限。 */
    private static boolean granted(String permission) {
        var user=RequestUtil.getRequestUser();
        var grants=RequestUtil.getUserPermission();
        return user!=null && (Boolean.TRUE.equals(user.getAdministratorFlag())
                || grants!=null && grants.getPermissionList()!=null && grants.getPermissionList().contains(permission));
    }

    /** 入口、按钮同时授权。 */
    public void require(NoticeKind k,String action) {
        require(granted(k.permission+"query") && granted(k.permission+action));
    }

    /** 计算列不允许反推隐藏数量，来源单据还须在实际记录上复核。 */
    public boolean authorized(NoticeKind k,String key) {
        if (!fields.canView(k.resource,key)) return false;
        if (DETAILS.contains(key) && !fields.canView(k.resource,"lines")) return false;
        if (STOCK.contains(key) && !fields.canView(k.resource,"allocations")) return false;
        if ("frameCode".equals(key)) return k==NoticeKind.accessory && authorized(k,"lotId")
                && granted("stock:frame:query") && List.of("frameCode","status","warehouseId","lines","lotId","materialId","barcode")
                .stream().allMatch(field->fields.canView("stockFrame",field));
        if (TAGS.contains(key)) return authorized(k,"lotId");
        return switch (key) {
            case "warehouseId" -> granted("basic:warehouse:query") && fields.canView("basicWarehouse","name")
                    && fields.canView("basicWarehouse","code");
            case "sourceId" -> fields.canView(k.resource,"sourceType");
            case "mpsId" -> authorized(k,"sourceId") && granted("mps:order:query") && fields.canView("mpsOrder","number");
            case "demand" -> authorized(k,"sourceId") && fields.canView(k.resource,"materialId");
            case "materialId" -> authorized(k,"demand");
            case "lotId" -> authorized(k,"warehouseId") && authorized(k,"materialId") && granted("supply:inbound:inventory");
            case "spec","color","unit" -> authorized(k,"materialId");
            case "totalQuantity","allocatedQuantity" -> authorized(k,"quantity");
            case "remaining" -> authorized(k,"demand") && authorized(k,"quantity");
            default -> true;
        };
    }

    /** 列表、工作簿与详情复用同一仓库限定，再由统一组件附加记录范围。 */
    private LambdaQueryWrapper<NoticeDocument> criteria(NoticeKind k) {
        var q=Wrappers.lambdaQuery(NoticeDocument.class).eq(NoticeDocument::getKind,k.name());
        var scope=resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY);
        if (scope.kind()==ResolvedDataScope.Kind.WAREHOUSES && !scope.warehouseIds().isEmpty()) {
            q.in(NoticeDocument::getWarehouseId,scope.warehouseIds());
        } else if (scope.kind()!=ResolvedDataScope.Kind.ALL) q.isNull(NoticeDocument::getId);
        return q;
    }

    /** 本人关联只扩大普通查询，外发和写入走原范围。 */
    private LambdaQueryWrapper<NoticeDocument> scoped(NoticeKind k,LambdaQueryWrapper<NoticeDocument> q,boolean display) {
        return display ? scopes.read(q,k.scope,NoticeDocument::getDepartmentId,NoticeDocument::getCreateBy)
                : scopes.query(q,k.scope,NoticeDocument::getDepartmentId,NoticeDocument::getCreateBy);
    }

    /**
     * 供物料加工进度复用。查通知行 -> 筛未转出且未作废的通知 -> 核对仓库、部门及字段 -> 按原料行汇总。
     * @param kind 加工原料对应的通知类型
     * @param keys 已授权的物料加工原料行主键
     * @param display 查看允许本人关联，转单只按原始记录范围
     * @return 各原料行的通知占用，任一有效通知不可见时返回空引用，禁止按零计算
     */
    public Map<Long, BigDecimal> processingReservations(NoticeKind kind, Set<Long> keys, boolean display) {
        if (keys.isEmpty()) return Map.of();
        // 数量从原料行精确反查，先保留必要的单头键供后续范围核验。
        var selected = lines.selectList(Wrappers.lambdaQuery(NoticeLine.class)
                .select(NoticeLine::getDocumentId, NoticeLine::getSourceLineId, NoticeLine::getQuantity)
                .in(NoticeLine::getSourceLineId, keys));
        if (selected.isEmpty()) return Map.of();
        // 通知转出后由领料草稿接管占用，状态与 NoticeClaimDao.activeDemands 保持一致。
        var active = documents.selectList(Wrappers.lambdaQuery(NoticeDocument.class)
                .select(NoticeDocument::getId)
                .eq(NoticeDocument::getSourceType, NoticeKind.Source.material.name())
                .in(NoticeDocument::getStatus, NoticeKind.Status.DRAFT.name(), NoticeKind.Status.APPROVED.name(),
                        NoticeKind.Status.ALLOCATED.name())
                .in(NoticeDocument::getId, selected.stream().map(NoticeLine::getDocumentId).collect(Collectors.toSet())))
                .stream().map(NoticeDocument::getId).collect(Collectors.toSet());
        if (active.isEmpty()) return Map.of();
        // 不返回单号，仍须有来源、用量、状态和仓库查看权。
        if (!granted(kind.permission + "query") || !List.of("demand", "quantity", "status", "warehouseId")
                .stream().allMatch(key -> authorized(kind, key))) return null;
        // 任一通知超出授权范围，调用方必须隐藏整项并拒绝按部分值转采购。
        var visible = scoped(kind, criteria(kind).in(NoticeDocument::getId, active), display);
        if (documents.selectCount(visible) != active.size()) return null;
        // 仅合并直接指向本次加工明细的行。
        return selected.stream().filter(row -> active.contains(row.documentId))
                .collect(Collectors.toMap(NoticeLine::getSourceLineId, NoticeLine::getQuantity, BigDecimal::add));
    }

    /** 写操作按授权记录主键加锁，取得当前版本。 */
    private NoticeDocument read(NoticeKind k,Long id,boolean lock,boolean display) {
        require(k,"query");
        require(id!=null && id>0);
        var q=scoped(k,criteria(k).eq(NoticeDocument::getId,id),display);
        if (lock) require(documents.exists(q) && documents.lock(id)!=null);
        var doc=documents.selectOne(q);
        require(doc!=null);
        return doc;
    }

    /** 控制可见仓、可操作仓和仓库用途，旧单可读停用仓。 */
    private List<BasicWarehouseEntity> warehouseOptions(NoticeKind k, Long id,String keyword,boolean writing) {
        require(authorized(k,"warehouseId"));
        var query=Wrappers.lambdaQuery(BasicWarehouseEntity.class).isNotNull(BasicWarehouseEntity::getParentId)
                .eq(id!=null,BasicWarehouseEntity::getId,id)
                .eq(writing,BasicWarehouseEntity::getEnabled,true)
                .in(writing,BasicWarehouseEntity::getType,WarehouseUsage.types(k.name()+"pick",null))
                .and(keyword!=null && !keyword.isBlank(),w->w.like(BasicWarehouseEntity::getCode,keyword)
                        .or().like(BasicWarehouseEntity::getName,keyword))
                .orderByAsc(BasicWarehouseEntity::getCode);
        for (var key : List.of(DataScopeTypeEnum.WAREHOUSE_QUERY,DataScopeTypeEnum.WAREHOUSE_OPERATE)) {
            if (!writing && key==DataScopeTypeEnum.WAREHOUSE_OPERATE) continue;
            var scope=resolver.resolve(key);
            if (scope.kind()==ResolvedDataScope.Kind.ALL) continue;
            if (scope.kind()!=ResolvedDataScope.Kind.WAREHOUSES || scope.warehouseIds().isEmpty()) return List.of();
            query.in(BasicWarehouseEntity::getId,scope.warehouseIds());
        }
        return warehouses.selectList(query);
    }

    /** 查询与写入复用同一仓库标签和权限，释放历史占用无需启用原仓。 */
    private String warehouse(NoticeKind k,Long id,boolean writing,boolean release) {
        require(id!=null);
        var rows=warehouseOptions(k,id,null,writing && !release);
        require(!rows.isEmpty());
        var row=rows.getFirst();
        if (writing) {
            var scope=resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE);
            require(scope.kind()==ResolvedDataScope.Kind.ALL || scope.kind()==ResolvedDataScope.Kind.WAREHOUSES
                    && scope.warehouseIds().contains(id));
            var locked=warehouses.shareByIds(List.of(id));
            require(!locked.isEmpty());
            if (!release) {
                require(Boolean.TRUE.equals(locked.getFirst().getEnabled()));
                WarehouseUsage.check(locked.getFirst().getType(),k.name()+"pick",null);
            }
        }
        return row.getCode()+" · "+row.getName();
    }

    /** 选批必须来自本单已保存需求，不能传入任意物料主键枚举其他库存。 */
    public List<Map<String,Object>> options(NoticeKind k, OptionQuery q) {
        require(k,"query");
        require(Set.of("sourceId","warehouseId","mpsId","demand","lotId").contains(q.field()) && authorized(k,q.field()));
        if ("warehouseId".equals(q.field())) {
            return warehouseOptions(k,null,q.keyword(),true).stream().map(row -> Map.<String,Object>of(
                    "value",row.getId().toString(),"label",row.getCode()+" · "+row.getName())).toList();
        }
        var doc=q.id()==null ? null : read(k,q.id(),false,false);
        if ("lotId".equals(q.field())) {
            require(k,"allocate");
            require(doc!=null && APPROVED.equals(doc.status) && authorized(k,"allocatedQuantity")
                    && authorized(k,"warehouseId") && authorized(k,"demand") && authorized(k,"materialId"));
            check(q.demand()!=null && children(doc.id).stream().anyMatch(row -> q.demand().equals(demandKey(doc,row))),
                    "请先选择本单有权明细");
            var demand=sources.load(k,doc,false).rows().get(q.demand());
            check(demand!=null,"来源已失效，请刷新");
            return stock.options(k,doc,demand,q.keyword());
        }
        if ("demand".equals(q.field())) {
            require(authorized(k,"remaining"));
            if (NoticeKind.Source.independent(q.sourceType())) {
                if (doc == null) require(k, "add");
                require(authorized(k, "warehouseId") && authorized(k, "lotId") && authorized(k, "lines"));
            }
        }
        if (doc!=null && "demand".equals(q.field())) {
            require(k,"update");
            check(DRAFT.equals(doc.status),"请先选择可编辑草稿");
        }
        return sources.options(k,q);
    }

    /** 单据明细以稳定行号排序。 */
    private List<NoticeLine> children(Long id) {
        return lines.selectList(Wrappers.lambdaQuery(NoticeLine.class)
                .eq(NoticeLine::getDocumentId,id).orderByAsc(NoticeLine::getSortOrder));
    }

    /** 查询条件逐字段校验，来源筛选再校验来源可见范围。 */
    private NoticeVO.Listing list(NoticeKind k,Query input,boolean export) {
        require(k,export?"export":"query");
        var q=criteria(k);
        if (input.getKeyword()!=null && !input.getKeyword().isBlank()) {
            require(authorized(k,"number"));
            q.like(NoticeDocument::getNumber,input.getKeyword().strip());
        }
        if (input.getStatus()!=null && !input.getStatus().isBlank()) {
            require(authorized(k,"status"));
            q.eq(NoticeDocument::getStatus,input.getStatus());
        }
        if (input.getSourceType()!=null && !input.getSourceType().isBlank()) {
            require(authorized(k,"sourceType"));
            q.eq(NoticeDocument::getSourceType,input.getSourceType());
        }
        if (input.getSourceId()!=null) {
            require(authorized(k,"sourceId"));
            sources.requireSource(k,input.getSourceType(),input.getSourceId());
            q.eq(NoticeDocument::getSourceId,input.getSourceId());
        }
        if (input.getWarehouseId()!=null) {
            warehouse(k,input.getWarehouseId(),false,false);
            q.eq(NoticeDocument::getWarehouseId,input.getWarehouseId());
        }
        if (input.getStartDate()!=null || input.getEndDate()!=null) {
            require(authorized(k,"date"));
            check(input.getStartDate()==null || input.getEndDate()==null || !input.getStartDate().isAfter(input.getEndDate()),"开始日期不能晚于结束日期");
            q.ge(input.getStartDate()!=null,NoticeDocument::getDate,input.getStartDate())
                    .le(input.getEndDate()!=null,NoticeDocument::getDate,input.getEndDate());
        }
        if (input.getExtensionFilter()!=null && !input.getExtensionFilter().isBlank()) {
            design.restrict(q,k.resource,input.getExtensionFilter());
        }
        var labels = applyHeaders(k, input, q);
        q.orderByDesc(NoticeDocument::getCreateTime,NoticeDocument::getId);
        var scopedQuery = scoped(k, q, !export);
        var page = labels == null
                ? documents.selectPage(new Page<NoticeDocument>(input.getPageNum(), input.getPageSize()), scopedQuery)
                : labelPage(k, input, labels, scopedQuery);
        return new NoticeVO.Listing(page.getTotal(),project(k,page.getRecords(),export,false));
    }

    /** 前端展示字段与真实授权字段分别登记，拒绝直接按主键筛选和排序。 */
    private static final Map<String,String> LABEL_KEYS = Map.of(
            "sourceIdLabel","sourceId","mpsIdLabel","mpsId","warehouseIdLabel","warehouseId");

    /** 仅允许实体引用或服务端定义的展示文本。审计姓名由 PageUtil 关联用户表。 */
    private static final Map<String,SFunction<NoticeDocument,?>> COLUMNS = Map.of(
            "number",NoticeDocument::getNumber, "date",NoticeDocument::getDate,
            "dueDate",NoticeDocument::getDueDate, "totalQuantity",NoticeDocument::getTotalQuantity,
            "remark",NoticeDocument::getRemark, "createTime",NoticeDocument::getCreateTime,
            "updateTime",NoticeDocument::getUpdateTime);

    private static final Map<String,String> TITLES = Map.of(
            "status", "(CASE status WHEN 'DRAFT' THEN '草稿' WHEN 'APPROVED' THEN '已审核' WHEN 'ALLOCATED' THEN '已配库'"
                    + " WHEN 'TRANSFERRED' THEN '已转领料' WHEN 'VOID' THEN '已作废' ELSE status END)",
            "sourceType", "(CASE source_type WHEN 'plan' THEN '生产订单' WHEN 'process' THEN '外协加工'"
                    + " WHEN 'material' THEN '物料加工' END)");

    /** 分离单表条件和授权标签条件。查询、翻页及导出都重新验证，不修改输入的筛选快照。 */
    Query applyHeaders(NoticeKind kind, Query input, LambdaQueryWrapper<NoticeDocument> query) {
        if ((input.getHeaderFilters() == null || input.getHeaderFilters().isEmpty()) && input.getHeaderSort() == null) return null;
        PageUtil.validateHeaders(input);
        var direct = new Query();
        var labels = new Query();
        direct.setHeaderFilters(new ArrayList<>());
        labels.setHeaderFilters(new ArrayList<>());
        var requested = new HashSet<String>();
        if (input.getHeaderFilters() != null) for (var filter : input.getHeaderFilters()) {
            requested.add(filter.getField());
            (LABEL_KEYS.containsKey(filter.getField()) ? labels : direct).getHeaderFilters().add(filter);
        }
        var sort = input.getHeaderSort();
        if (sort != null) requested.add(sort.getField());
        for (var field : requested) require(authorized(kind, LABEL_KEYS.getOrDefault(field, field)));
        if (requested.contains("mpsIdLabel")) sources.requireHeaderAccess(kind, true);
        else if (requested.contains("sourceIdLabel")) sources.requireHeaderAccess(kind, false);
        // 数据库存储 DECIMAL(24,8)，仅筛选去除定长补零。排序使用原始数量，避免 10 排在 2 前面。
        var text = new HashMap<>(TITLES);
        text.put("totalQuantity", "TRIM(TRAILING '.' FROM TRIM(TRAILING '0' FROM CAST(total_quantity AS CHAR)))");
        PageUtil.applyHeaders(direct, query, COLUMNS, text);
        if (sort != null) {
            if (LABEL_KEYS.containsKey(sort.getField())) labels.setHeaderSort(sort);
            else {
                direct.setHeaderFilters(null);
                direct.setHeaderSort(sort);
                PageUtil.applyHeaders(direct, query, COLUMNS, TITLES);
            }
        }
        return labels.getHeaderFilters().isEmpty() && labels.getHeaderSort() == null ? null : labels;
    }

    /** 先按原单范围分批取得授权标签，跨全部候选取交集并排序，最终页才回读单头和明细。 */
    private Page<NoticeDocument> labelPage(NoticeKind kind, Query input, Query labels,
                                            LambdaQueryWrapper<NoticeDocument> scopedQuery) {
        var sort = labels.getHeaderSort();
        var fields = labels.getHeaderFilters().stream().map(PageParam.HeaderFilter::getField).collect(Collectors.toSet());
        if (sort != null) fields.add(sort.getField());
        boolean source = fields.contains("sourceIdLabel") || fields.contains("mpsIdLabel");
        var warehouseLabels = new HashMap<Long,String>();
        if (fields.contains("warehouseIdLabel")) {
            for (var warehouse : warehouseOptions(kind, null, null, false)) {
                warehouseLabels.put(warehouse.getId(), warehouse.getCode() + " · " + warehouse.getName());
            }
        }
        var scan = scopedQuery.clone().select(NoticeDocument::getId, NoticeDocument::getKind, NoticeDocument::getSourceType,
                NoticeDocument::getSourceId, NoticeDocument::getMpsId, NoticeDocument::getWarehouseId);
        var matched = new ArrayList<Long>();
        var order = new HashMap<Long,String>();
        for (long batch = 1; ; batch++) {
            var docs = documents.selectPage(new Page<NoticeDocument>(batch, 500, false), scan).getRecords();
            var headers = source ? sources.headers(kind, docs) : Map.<Long,NoticeSource.Source>of();
            for (var doc : docs) {
                var visible = headers.get(doc.id);
                var values = new HashMap<String,String>();
                if (visible != null) {
                    values.put("sourceIdLabel", visible.label());
                    if (doc.mpsId != null) values.put("mpsIdLabel", visible.mpsLabel());
                }
                values.put("warehouseIdLabel", warehouseLabels.get(doc.warehouseId));
                if (!labels.getHeaderFilters().stream().allMatch(f -> values.get(f.getField()) != null
                        && values.get(f.getField()).contains(f.getValue()))) continue;
                matched.add(doc.id);
                if (sort != null) order.put(doc.id, values.get(sort.getField()));
            }
            if (docs.size() < 500) break;
        }
        if (sort != null) {
            Comparator<String> compare = sort.getAsc() ? Comparator.naturalOrder() : Comparator.reverseOrder();
            matched.sort(Comparator.comparing(order::get, Comparator.nullsLast(compare)));
        }
        var result = new Page<NoticeDocument>(input.getPageNum(), input.getPageSize(), matched.size());
        var ids = matched.stream().skip(result.offset()).limit(result.getSize()).toList();
        if (ids.isEmpty()) return result;
        var documentsById = documents.selectList(scopedQuery.in(NoticeDocument::getId, ids)).stream()
                .collect(Collectors.toMap(NoticeDocument::getId, doc -> doc));
        check(documentsById.size() == ids.size(), "领料通知已变化，请刷新后重试");
        return result.setRecords(ids.stream().map(documentsById::get).toList());
    }

    /** 列表不带整单明细。 */
    @Transactional(readOnly = true)
    public NoticeVO.Listing page(NoticeKind k,Query input) {
        return list(k,input,false);
    }

    /** 导出重新查询明细，授权不继承选择器。 */
    @Transactional(readOnly = true)
    public NoticeVO.Listing exportPage(NoticeKind k,Query input) {
        return list(k,input,true);
    }

    /** 详情从授权范围裁剪真实来源。 */
    public Map<String,Object> detail(NoticeKind k,Long id) {
        var doc = read(k,id,false,true);
        var out = project(k,List.of(doc),true,false).getFirst().fields();
        // 只在原单详情提供有权的申请/盘点单号与图片预览，不向列表或 Webhook 透传文件。
        if (doc.issueImages != null && authorized(k,"issueImages")) {
            put(k,out,"issueImages",doc.issueImages);
            out.put("issueFiles",files.getFileListByIds(imageIds(doc.issueImages)).stream()
                    .filter(NoticeService::imageFile).map(NoticeService::preview).toList());
        }
        put(k,out,"forceReason",doc.forceReason);
        if (doc.applicationId != null && authorized(k,"applicationId") && authorized(k,"number")) {
            // 复核原申请的数据范围和仓库，隐藏无权原单。
            var parent=documents.selectOne(scoped(k,criteria(k).eq(NoticeDocument::getId,doc.applicationId),false));
            if (parent!=null) link(k,out,"applicationId",parent.id,parent.number);
        }
        if (doc.countId != null && authorized(k,"countId") && granted("stock:count:query")) {
            try {
                // 原盘点单号由库存服务独立裁剪。
                link(k,out,"countId",doc.countId,(String)inventory.detail(StockKind.count,doc.countId).get("number"));
            } catch (BusinessException denied) {
                log.debug("领料通知无法投影余料盘点，通知={}",doc.id);
            }
        }
        // 详情追溯同时要求通知目标单及库存调拨单号可见，不将关联键加入表单或 Webhook。
        if (out.containsKey("sourceId") && authorized(k, "targetId") && authorized(k, "warehouseId") && granted("stock:transfer:query")) {
            var numbers = allot.numbers(doc);
            if (!numbers.isEmpty()) out.put("allotNumbers", numbers);
        }
        return out;
    }

    /** Webhook 不允许降级为隐藏来源后的部分外发。 */
    public Map<String,Object> webhook(NoticeKind k,Long id) {
        return project(k,List.of(read(k,id,false,false)),true,true).getFirst().fields();
    }

    /** 按原范围限制查看历史，不输出字段原文。 */
    public List<NoticeVO.History> history(NoticeKind k,Long id) {
        require(k,"history");
        require(authorized(k,"status"));
        return audit.history(read(k,id,false,true).id);
    }

    /** 审计姓名沿用本单授权，不回传员工 ID。 */
    private Map<Long,String> names(NoticeKind k,List<NoticeDocument> docs) {
        var keys=new HashSet<Long>();
        for (var doc : docs) {
            if (authorized(k,"createByName")) keys.add(doc.getCreateBy());
            if (authorized(k,"updateByName")) keys.add(doc.getUpdateBy());
        }
        keys.removeIf(value -> value==null || value<=0);
        if (keys.isEmpty()) return Map.of();
        var result=new HashMap<Long,String>();
        users.selectList(Wrappers.lambdaQuery(UserEntity.class).select(UserEntity::getId,UserEntity::getRealName)
                .in(UserEntity::getId,keys)).forEach(user -> result.put(user.getId(),user.getRealName()));
        return result;
    }

    /** 金额数量保持精确字符串，关联主键只作组件值。 */
    private void put(NoticeKind k,Map<String,Object> out,String key,Object value) {
        if (value==null || !authorized(k,key)) return;
        if (value instanceof BigDecimal n) value=n.stripTrailingZeros().toPlainString();
        if (value instanceof LocalDateTime at) value=at.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        out.put(key,value.toString());
    }

    /** 原标识与授权标签成对写出，不能在缺少标签时降级为内部 ID。 */
    private void link(NoticeKind k,Map<String,Object> out,String key,Object id,String label) {
        if (id==null || label==null || !authorized(k,key)) return;
        out.put(key,id.toString());
        out.put(key+"Label",label);
    }

    /** 跨模块引用撤权时列表、详情仅保留本单有权字段，外发整体拒绝。 */
    private List<NoticeVO> project(NoticeKind k,List<NoticeDocument> docs,boolean full,boolean strict) {
        if (docs.isEmpty()) return List.of();
        var names=names(k,docs);
        design.fill(k.resource,docs);
        var output=new ArrayList<NoticeVO>();
        var labels=new HashMap<Long,String>();
        var headers=authorized(k,"sourceId") ? sources.headers(k,docs) : Map.<Long,NoticeSource.Source>of();
        for (var doc:docs) {
            var out=new LinkedHashMap<String,Object>();
            out.put("id",doc.id.toString());
            out.put("version",doc.version);
            out.put("extensions",doc.extensions==null ? Map.of() : doc.extensions);
            put(k,out,"number",doc.number);
            put(k,out,"status",doc.status);
            put(k,out,"date",doc.date);
            put(k,out,"dueDate",doc.dueDate);
            put(k,out,"sourceType",doc.sourceType);
            put(k,out,"remark",doc.remark);
            put(k,out,"totalQuantity",doc.totalQuantity);
            put(k,out,"createTime",doc.getCreateTime());
            put(k,out,"updateTime",doc.getUpdateTime());
            if (doc.getCreateBy()!=null) put(k,out,"createByName",names.get(doc.getCreateBy()));
            if (doc.getUpdateBy()!=null) put(k,out,"updateByName",names.get(doc.getUpdateBy()));
            if (authorized(k,"warehouseId")) {
                try {
                    link(k,out,"warehouseId",doc.warehouseId,labels.computeIfAbsent(doc.warehouseId,
                            id -> warehouse(k,id,false,false)));
                } catch (BusinessException denied) {
                    if (strict) throw denied;
                }
            }
            NoticeSource.Source visible=null;
            if (authorized(k,"sourceId")) {
                try {
                    visible=headers.get(doc.id);
                    if (visible!=null) {
                        link(k,out,"sourceId",doc.sourceId,visible.label());
                        link(k,out,"mpsId",doc.mpsId,visible.mpsLabel());
                        // 已关闭的来源仍允许释放占用，按原单权限保留表头，不复原失效的需求行。
                        if (full && authorized(k,"lines")) visible=sources.load(k,doc,false);
                    } else if (strict) require(false);
                } catch (BusinessException denied) {
                    if (strict) throw denied;
                }
            }
            if (full && authorized(k,"lines")) out.put("lines",projectLines(k,doc,visible,strict));
            if (full && authorized(k,"allocations") && authorized(k,"lines")) {
                out.put("allocations",projectStock(k,doc,strict));
            }
            output.add(new NoticeVO(out));
        }
        return output;
    }

    /** 动态列随本通知明细组授权，来源派生字段要求父单及原需求键仍有权。 */
    private List<Map<String,Object>> projectLines(NoticeKind k,NoticeDocument doc,NoticeSource.Source source,boolean strict) {
        var rows=children(doc.id);
        design.fillRows(k.resource,doc.id,"lines",rows,NoticeLine::getId);
        var output=new ArrayList<Map<String,Object>>();
        for (var row:rows) {
            var item=new LinkedHashMap<String,Object>();
            item.put("id",row.id.toString());
            item.put("rowExtensions",row.rowExtensions==null ? Map.of() : row.rowExtensions);
            put(k,item,"lineRemark",row.lineRemark);
            put(k,item,"quantity",row.quantity);
            var origin=source==null ? null : source.rows().get(demandKey(doc,row));
            if (origin!=null && Objects.equals(row.materialId,origin.materialId())) {
                link(k,item,"demand",origin.key(),origin.label());
                link(k,item,"materialId",row.materialId,origin.materialLabel());
                put(k,item,"spec",origin.spec());
                put(k,item,"color",origin.color());
                put(k,item,"unit",origin.unit());
                put(k,item,"remaining",origin.remaining());
            } else if (strict) require(false);
            output.add(item);
        }
        return output;
    }

    /** 目标单详情无权时不显示目标键，也不影响原通知及其余有权批次。 */
    private List<Map<String,Object>> projectStock(NoticeKind k,NoticeDocument doc,boolean strict) {
        var output=new ArrayList<Map<String,Object>>();
        for (var row:stock.claims(doc.id)) {
            var item=new LinkedHashMap<String,Object>();
            item.put("lineId",row.lineId.toString());
            put(k,item,"allocatedQuantity",row.quantity);
            if (authorized(k,"lotId")) {
                var label=stock.label(k,row.lotId);
                if (strict) require(label!=null);
                link(k,item,"lotId",row.lotId,label);
                if (label!=null) {
                    // 现场标记依赖对应库存批次仍可读。
                    var bean=new BeanWrapperImpl(row);
                    for (var key:TAGS) put(k,item,key,bean.getPropertyValue(key));
                }
            }
            if (row.targetId!=null && authorized(k,"targetId")) {
                try {
                    String label=stock.target(row);
                    if (strict) require(label!=null);
                    link(k,item,"targetId",row.targetId,label);
                    if (label!=null) item.put("targetKind",row.targetKind);
                } catch (BusinessException denied) {
                    if (strict) throw denied;
                }
            }
            output.add(item);
        }
        return output;
    }

    /** 只接受已登记字段类型，空值与缺键分别表示清空和保留。 */
    static Object parse(String key,String value) {
        if (value==null || value.isBlank()) return null;
        String text=value.strip();
        try {
            return switch (key) {
                case "date","dueDate" -> {
                    var day=LocalDate.parse(text);
                    check(day.getYear()>=1000 && day.getYear()<=9999,"请核对日期年份");
                    yield day;
                }
                case "sourceId","mpsId","warehouseId" -> {
                    long id=Long.parseLong(text);
                    check(id>0,"关联标识无效");
                    yield id;
                }
                case "quantity" -> {
                    check(text.matches("[0-9]{1,16}(\\.[0-9]{1,8})?"),"请填写不超过 16 位整数和 8 位小数的数量");
                    var n=new BigDecimal(text);
                    check(n.signum()>0,"领料数量必须为正数");
                    yield n;
                }
                case "sourceType" -> {
                    check(Set.of("plan","process","material","stock","style").contains(text),"不支持该来源类型");
                    yield text;
                }
                default -> {
                    check(text.length()<=500,"备注不能超过 500 字");
                    yield text;
                }
            };
        } catch (NumberFormatException | DateTimeException invalid) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR,"请核对日期或关联资料");
        }
    }

    /** 只允许使用当前来源类型的稳定键，生产行由订单、BOM、款色码共同标识。 */
    static String demandKey(NoticeDocument doc,NoticeLine row) {
        if (NoticeKind.Source.independent(doc.sourceType)) return NoticeIndependent.key(doc, row);
        return "plan".equals(doc.sourceType) ? doc.sourceId+"/"+row.bomId+"/"+row.styleLineId
                : String.valueOf(row.sourceLineId);
    }

    /** 关联字段由服务端解析，不能把顺序号作为身份。 */
    static void bind(NoticeDocument doc,NoticeLine row,String value) {
        check(value!=null && value.length()<=64,"请选择来源行");
        String[] keys=value.split("/",-1);
        if (!value.equals(demandKey(doc, row))) NoticeIndependent.reset(row);
        if (NoticeKind.Source.independent(doc.sourceType)) {
            try {
                NoticeIndependent.bind(doc, row, keys);
                return;
            } catch (NumberFormatException invalid) {
                throw new BusinessException(UserErrorCode.PARAM_ERROR, "无效的独立领用来源行");
            }
        }
        boolean plan="plan".equals(doc.sourceType);
        check(keys.length==(plan?3:1) && (!plan || keys[0].equals(doc.sourceId.toString())),"明细与来源单不匹配");
        for (String key:keys) check(key.matches("[1-9][0-9]{0,18}"),"请重新选择来源行");
        try {
            row.sourceLineId=plan?null:Long.valueOf(keys[0]);
            row.bomId=plan?Long.valueOf(keys[1]):null;
            row.styleLineId=plan?Long.valueOf(keys[2]):null;
        } catch (NumberFormatException invalid) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR,"无效来源行");
        }
    }

    /** 按所在单据动作分别核对新增填写和修改权限，禁止传隐藏键。 */
    private void writable(NoticeKind k,String key,boolean add) {
        require(authorized(k,key) && fields.canEdit(k.resource+(add?"Create":""),key));
    }

    /** 替换来源或删除明细不能转移其他人的只读用量及备注。 */
    private void allowReplacement(NoticeKind k,NoticeLine row) {
        writable(k,"demand",false);
        writable(k,"quantity",false);
        if (row.lineRemark!=null) writable(k,"lineRemark",false);
    }

    /** 合并补丁并按稳定行键回写动态列。 */
    private List<NoticeLine> merge(NoticeKind k,NoticeDocument doc,NoticeUpdateDTO input,List<NoticeLine> old,boolean add) {
        if (input.getLines()==null) {
            check(!add,"请添加通知明细");
            return old;
        }
        writable(k,"lines",add);
        var existing=old.stream().collect(Collectors.toMap(NoticeLine::getId,row -> row));
        var rows=new ArrayList<NoticeLine>();
        for (var item:input.getLines()) {
            var row=item.getId()==null?new NoticeLine():existing.remove(item.getId());
            check(row!=null,"请核对明细行归属或重复项");
            if (row.id!=null && item.getValues().containsKey("demand")
                    && !Objects.equals(demandKey(doc,row),item.getValues().get("demand"))) allowReplacement(k,row);
            var bean=new BeanWrapperImpl(row);
            for (var patch:item.getValues().entrySet()) {
                var key=patch.getKey();
                require(k.columns.contains(key));
                writable(k,key,add);
                if ("demand".equals(key)) bind(doc,row,patch.getValue());
                else bean.setPropertyValue(key,parse(key,patch.getValue()));
            }
            check(row.id!=null || item.getValues().containsKey("demand"),"请填写新行的来源明细");
            if (row.id==null) row.id=ids.nextLongId();
            row.documentId=doc.id;
            row.sortOrder=rows.size()+1;
            row.rowExtensions=item.getRowExtensions();
            rows.add(row);
        }
        existing.values().forEach(row -> allowReplacement(k,row));
        return rows;
    }

    /** 重算每个需求和制单的实际可用量，拒绝未授权、跨物料、重复、超额来源。 */
    static void validateLines(NoticeDocument doc,NoticeSource.Source source) {
        check(!doc.lines.isEmpty() && doc.lines.size()<=500,"请填写 1 至 500 行领料需求");
        var used=new HashSet<String>();
        BigDecimal total=BigDecimal.ZERO;
        for (var row:doc.lines) {
            var key=demandKey(doc,row);
            var demand=source.rows().get(key);
            check(demand!=null && used.add(key),"来源明细已失效、重复或没有权限");
            check(row.quantity!=null && row.quantity.signum()>0 && row.quantity.compareTo(demand.remaining())<=0,
                    "第 "+row.sortOrder+" 行数量必须为正且不能超过来源剩余量");
            if (NoticeKind.Source.independent(doc.sourceType)) NoticeIndependent.retain(row, demand);
            row.materialId=demand.materialId();
            total=total.add(row.quantity);
        }
        check(total.precision()-total.scale()<=16,"通知数量合计超过上限，请拆单");
        doc.totalQuantity=total;
    }

    /** 锁定来源和发料仓，只有草稿保存时可以刷新来源物料。 */
    private NoticeSource.Source verify(NoticeKind k,NoticeDocument doc,boolean saving) {
        var source=sources.load(k,doc,true);
        warehouse(k,doc.warehouseId,true,false);
        if (!saving) {
            for (var row:doc.lines) {
                var d=source.rows().get(demandKey(doc,row));
                check(d!=null && Objects.equals(row.materialId,d.materialId()),"来源物料已变化，请重新核对");
            }
        }
        validateLines(doc,source);
        return source;
    }

    /** 先校验表单与来源，最后以版本和记录范围共同保护当前状态。 */
    private void update(NoticeKind k,NoticeDocument doc,String oldStatus) {
        RequestUtil.verifyCurrentSession();
        var q=Wrappers.lambdaUpdate(NoticeDocument.class).eq(NoticeDocument::getId,doc.id)
                .eq(NoticeDocument::getKind,k.name()).eq(NoticeDocument::getStatus,oldStatus);
        check(documents.update(doc,scopes.update(q,k.scope,NoticeDocument::getDepartmentId,NoticeDocument::getCreateBy))==1,
                "版本或授权已经变化，请刷新");
    }

    /** 新建时只能使用本人建档部门。 */
    private NoticeDocument create(NoticeKind k) {
        var doc=new NoticeDocument();
        doc.departmentId=RequestUtil.getRequestUser().getDepartmentId();
        check(doc.departmentId!=null,"请先配置建档部门");
        var scope=resolver.resolve(k.scope);
        require(!"NONE".equals(scope.kind().name())
                && (!"DEPARTMENTS".equals(scope.kind().name()) || scope.departmentIds().contains(doc.departmentId)));
        doc.kind=k.name();
        doc.id=ids.nextLongId();
        doc.version=0;
        doc.deleted=false;
        doc.status=DRAFT;
        return doc;
    }

    /** 在主单锁中合并可编辑字段并写入整单。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public String save(NoticeKind k,NoticeUpdateDTO input,boolean add) {
        // 交互新增不允许用户自行指定申请来源。
        return saveDraft(k,input,add,null);
    }

    /** 复核原单 -> 保存表单和动态列 -> 内部分批才允许写入申请关联。 */
    private String saveDraft(NoticeKind k,NoticeUpdateDTO input,boolean add,NoticeLine origin) {
        require(k,add?"add":"update");
        require(authorized(k,"status"));
        check(add ? input.getId()==null && input.getVersion()==null : input.getId()!=null && input.getVersion()!=null,
                "请核对单据标识和版本");
        var before=add ? null : read(k,input.getId(),true,false);
        var doc=add ? create(k) : new NoticeDocument();
        if (origin!=null) {
            // 原行由持有主单锁的拆批流程提供。
            doc.applicationId=origin.documentId;
            doc.applicationLineId=origin.id;
        }
        if (!add) {
            check(DRAFT.equals(before.status) && Objects.equals(before.version,input.getVersion()),"仅允许编辑当前版本的草稿");
            allot.guardLinked(before, false);
            sources.header(k,before);
            warehouse(k,before.warehouseId,true,true);
            BeanUtils.copyProperties(before,doc);
        }
        var bean=new BeanWrapperImpl(doc);
        for (var item:input.getValues().entrySet()) {
            if ("issueImages".equals(item.getKey())) {
                // 新增图片与移除历史文件分别复核。
                writable(k,"issueImages",add);
                doc.issueImages=images(item.getValue(),doc.issueImages);
                continue;
            }
            require(k.headers.contains(item.getKey()));
            writable(k,item.getKey(),add);
            bean.setPropertyValue(item.getKey(),parse(item.getKey(),item.getValue()));
        }
        check(doc.date!=null && doc.sourceId!=null && doc.sourceType!=null && doc.warehouseId!=null,"请填写开单日期、来源和发料仓");
        check(doc.dueDate==null || !doc.dueDate.isBefore(doc.date),"需料日期不能早于开单日期");
        check(doc.mpsId==null || "plan".equals(doc.sourceType),"只有生产订单可选制单");
        if (NoticeKind.Source.independent(doc.sourceType)) NoticeIndependent.checkHeader(doc);
        var old=add ? List.<NoticeLine>of() : children(doc.id);
        if (!add && (!Objects.equals(before.sourceType,doc.sourceType) || !Objects.equals(before.sourceId,doc.sourceId)
                || !Objects.equals(before.mpsId,doc.mpsId) || NoticeKind.Source.independent(doc.sourceType)
                && !Objects.equals(before.warehouseId, doc.warehouseId))) {
            check(input.getLines()!=null && input.getLines().stream().allMatch(row->row.getValues().containsKey("demand")),
                    "变更来源时请重新选择每一条明细");
            old.forEach(row->allowReplacement(k,row));
        }
        var oldKeys=old.stream().map(NoticeLine::getId).toList();
        doc.lines=merge(k,doc,input,old,add);
        verify(k,doc,true);
        design.validateRequired(k.resource,doc,before);
        if (add) {
            doc.number=numbers.generateOrderNo(k.number);
            RequestUtil.verifyCurrentSession();
            check(documents.insert(doc)==1,"领料通知创建失败");
        } else update(k,doc,DRAFT);
        if (input.getLines()!=null) {
            // 删除后按原键写回，避免调序时唯一键碰撞。动态值由统一服务按原键差异校验和保留。
            if (!oldKeys.isEmpty()) check(lines.deleteByIds(oldKeys)==oldKeys.size(),"明细版本已变化");
            for (var row:doc.lines) check(lines.insert(row)==1,"领料明细保存失败");
            design.saveRows(k.resource,doc.id,"lines",doc.lines,oldKeys,doc.lines.stream().map(NoticeLine::getId).toList(),add);
        }
        design.save(k.resource,doc.id,input.getExtensions(),add);
        audit.record(doc,add?"add":"update",add?null:DRAFT);
        return doc.id.toString();
    }

    /** 工作簿与交互入口共享写入校验，任一行有误整批回滚。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public void importBatch(NoticeKind k,List<NoticeUpdateDTO> docs) {
        require(k,"import");
        for (var input:docs) save(k,input,true);
    }

    /** 解析公共图片主键 -> 保留原顺序，拒绝重复或溢出。 */
    static List<Long> imageIds(String value) {
        if (value==null || value.isBlank()) return List.of();
        // 与公共上传控件的九张上限一致。
        var parts=value.split(",",-1);
        check(parts.length<=9,"出库图片最多九张");
        var keys=new LinkedHashSet<Long>();
        for (var part:parts) {
            check(part.matches("[1-9][0-9]{0,18}") && (part.length()<19
                    || part.compareTo(Long.toString(Long.MAX_VALUE))<=0) && keys.add(Long.valueOf(part)),"图片编号无效或重复");
        }
        return List.copyOf(keys);
    }

    /** 核对公共文件分类 -> 只接受可预览的位图。 */
    private static boolean imageFile(FileVO file) {
        return FileFolderTypeEnum.COMMON.equalsValue(file.getFolderType()) && file.getFileType()!=null
                && Set.of("jpg","jpeg","png","webp").contains(file.getFileType().toLowerCase(Locale.ROOT));
    }

    /** 从文件服务提取预览所需字段 -> 不返回路径或上传人。 */
    private static FileVO preview(FileVO file) {
        var result=new FileVO();
        // 只保留文件身份、预览短链与名称类型。
        result.setId(file.getId());
        result.setFileType(file.getFileType());
        result.setFileName(file.getFileName());
        result.setFileUrl(file.getFileUrl());
        return result;
    }

    /** 按差异复核新增图片 -> 历史文件允许保留或移除。 */
    private String images(String current,String previous) {
        // 删除历史绑定无需删除公共文件。
        var added=new ArrayList<>(imageIds(current));
        added.removeAll(imageIds(previous));
        if (!added.isEmpty()) {
            require(granted("support:file:upload"));
            // 禁止猜测其他上传人的文件编号。
            var found=files.getFileListByIds(added);
            check(found.size()==added.size() && found.stream().allMatch(file->imageFile(file)
                    && (granted("support:file:query") || Objects.equals(file.getCreateBy(),RequestUtil.getRequestUserId()))),
                    "请选择有权使用的 JPG、PNG 或 WebP 图片");
        }
        return current==null || current.isBlank()?null:current;
    }

    /** 用量相减 -> 申请保留正数，最后一批按整单审核。 */
    static BigDecimal remainder(BigDecimal original, BigDecimal quantity) {
        check(quantity!=null && quantity.signum()>0 && original.compareTo(quantity)>0,
                "拆批数量须小于该行待审数量，最后一批请直接审核");
        return original.subtract(quantity);
    }

    /** 原申请锁内改量 -> 复核动态规则与来源 -> 行键及动态列原样保留。 */
    private void revise(NoticeKind k, NoticeDocument parent, NoticeLine line, BigDecimal quantity, String action) {
        require(k,"update");
        RequestUtil.requireOpenRoute("PUT /openapi/notice/"+k);
        writable(k,"lines",false);
        writable(k,"quantity",false);
        check(DRAFT.equals(parent.status) && parent.applicationId==null,"原申请须处于草稿状态");
        // 原单已有有效调拨时不允许变更数量。
        allot.guardLinked(parent,false);
        var before=new NoticeDocument();
        BeanUtils.copyProperties(parent,before);
        line.quantity=quantity;
        // 行属于锁定的申请，原单变更与子单创建或撤销在同一事务中。
        verify(k,parent,false);
        design.validateRequired(k.resource,parent,before);
        update(k,parent,DRAFT);
        check(lines.updateById(line)==1,"申请明细已变化");
        audit.record(parent,action,DRAFT);
    }

    /** 锁定申请和来源 -> 扣减本次申请量 -> 新建独立计划并审核。失败整单回滚。 */
    private String split(NoticeKind k,NoticeDocument parent,NoticeUpdateDTO.Transition input) {
        require(authorized(k,"applicationId") && authorized(k,"demand") && authorized(k,"date"));
        require(k,"approve");
        RequestUtil.requireOpenRoute("POST /openapi/notice/"+k);
        RequestUtil.requireOpenRoute("POST /openapi/notice/"+k+"/transitions/approve");
        check(input.planDate()!=null && !input.planDate().isBefore(parent.date) && input.planDate().getYear()<=9999,
                "计划出库日期不得早于开单日期");
        // 不接受外部传入的需求键、仓库或制单，均从授权原行推导。
        var original=parent.lines.stream().filter(row->row.id.equals(input.splitLineId())).findFirst().orElse(null);
        check(original!=null,"请指定原申请上的一条明细");
        revise(k,parent,original,remainder(original.quantity,input.splitQuantity()),"split");
        var child=new NoticeUpdateDTO();
        child.put("date",parent.date.toString());
        child.put("dueDate",input.planDate().toString());
        child.put("sourceType",parent.sourceType);
        child.put("sourceId",parent.sourceId.toString());
        if (parent.mpsId!=null) child.put("mpsId",parent.mpsId.toString());
        child.put("warehouseId",parent.warehouseId.toString());
        var item=new NoticeUpdateDTO.Item();
        item.put("demand",demandKey(parent,original));
        item.put("quantity",input.splitQuantity().toPlainString());
        child.setLines(List.of(item));
        // 系统发号后在本事务内以实际版本审核，未配置必填数据时拒绝整次拆批。
        var id=Long.valueOf(saveDraft(k,child,true,original));
        return transition(k,"approve",new NoticeUpdateDTO.Transition(id,read(k,id,true,false).version,null));
    }

    /** 已审核未配库子单 -> 锁定关联草稿 -> 先撤占量再还原同一需求行。 */
    private String undoSplit(NoticeKind k,NoticeDocument child) {
        require(k,"unapprove");
        require(k,"void");
        require(authorized(k,"applicationId") && authorized(k,"demand") && authorized(k,"quantity"));
        RequestUtil.requireOpenRoute("POST /openapi/notice/"+k+"/transitions/unapprove");
        RequestUtil.requireOpenRoute("POST /openapi/notice/"+k+"/transitions/void");
        check(child.applicationId!=null && child.lines.size()==1 && stock.claims(child.id).isEmpty(),"仅可撤销未配库的拆批单");
        // 先核对两单来源和稳定行键，防止改源后错误返还。
        var parent=read(k,child.applicationId,true,false);
        parent.lines=children(parent.id);
        var line=parent.lines.stream().filter(row->row.id.equals(child.applicationLineId)).findFirst().orElse(null);
        var part=child.lines.getFirst();
        check(line!=null && parent.sourceType.equals(child.sourceType) && parent.sourceId.equals(child.sourceId)
                && parent.warehouseId.equals(child.warehouseId) && Objects.equals(parent.mpsId,child.mpsId)
                && line.materialId.equals(part.materialId) && demandKey(parent,line).equals(demandKey(child,part)),
                "原申请已变更，不能直接合并");
        allot.guardLinked(child,false);
        sources.header(k,child);
        warehouse(k,child.warehouseId,true,true);
        child.status=VOID;
        update(k,child,APPROVED);
        audit.record(child,"undoSplit",APPROVED);
        revise(k,parent,line,line.quantity.add(part.quantity),"undoSplit");
        return parent.id.toString();
    }

    /** 核对已过账领料明细 -> 锁定当前批次及流水标记 -> 调用库存原有盘点草稿入口。 */
    private void countResidue(NoticeKind k,NoticeDocument doc,List<NoticeUpdateDTO.Residue> residues) {
        require(authorized(k,"countId") && authorized(k,"targetId") && authorized(k,"allocatedQuantity")
                && authorized(k,"lotId") && authorized(k,"date"));
        RequestUtil.requireOpenRoute("POST /openapi/stock/count");
        inventory.require(StockKind.count,"add");
        check(residues!=null && !residues.isEmpty() && doc.countId==null,"请填写实盘余量，已转盘点的通知不可重复生成");
        // 同批次跨需求使用时只盘一次。所有目标必须已真实过账。
        var used=new HashSet<Long>();
        for (var row:stock.claims(doc.id)) {
            check(stock.posted(row),"请核对所有领料单过账状态和查看权限");
            used.add(row.lotId);
        }
        var command=new StockUpdateDTO();
        command.put("date",com.diluxue.diplus.base.common.util.DateUtil.today().toString());
        command.put("warehouseId",doc.warehouseId.toString());
        var items=new ArrayList<StockUpdateDTO.Item>();
        for (var residue:residues.stream().sorted(Comparator.comparing(NoticeUpdateDTO.Residue::lotId)).toList()) {
            check(used.remove(residue.lotId()),"请核对余料批次归属及重复项");
            // 批号须仍在原仓且对当前操作者可见，盘点服务再次复核明细和字段权限。
            var lot=snapshots.lock(residue.lotId(),null);
            require(lot!=null && doc.warehouseId.equals(lot.warehouseId) && stock.label(k,lot.id)!=null);
            var item=new StockUpdateDTO.Item();
            item.put("lotId",lot.id.toString());
            item.put("quantity",residue.quantity().toPlainString());
            item.put("eventMark",Objects.toString(lot.eventMark,"0"));
            items.add(item);
        }
        command.setLines(items);
        doc.countId=Long.valueOf(inventory.save(StockKind.count,command,true));
    }

    /** 框码排序 -> 锁定原框 -> 以库存模块返回的本仓有权批次验证逐行归属。 */
    private void checkFrames(NoticeKind k, NoticeDocument doc, List<NoticeUpdateDTO.Allocation> details) {
        if (details==null) return;
        // 固定取锁顺序，同一框在多行明细仅加载一次。
        var selected=new TreeMap<String,Set<String>>();
        for (var item:details) {
            if (item.frameCode()==null) continue;
            require(authorized(k,"frameCode"));
            selected.computeIfAbsent(item.frameCode().strip(), ignored->new HashSet<>()).add(item.lotId().toString());
        }
        if (selected.isEmpty()) return;
        RequestUtil.requireOpenRoute("GET /openapi/stock/frame/lots");
        for (var entry:selected.entrySet()) {
            // 盘中解除或其他仓库同号框不能沿用旧选择。
            var available=inventory.frameLots(StockKind.frame,doc.warehouseId,entry.getKey());
            check(available.stream().map(row->row.get("value")).collect(Collectors.toSet()).containsAll(entry.getValue()),
                    "所选批次不属于该辅料框，请重新配库");
        }
    }

    /** 独立领用只允许本仓的常规审核、配库、转其他出库与对应的撤销动作。 */
    static void checkIndependentAction(String action) {
        check(Set.of("approve", "unapprove", "allocate", "release", "transfer", "void", "delete").contains(action),
                "独立领用请按本仓审核、配库和转其他出库办理");
    }

    /** 明确状态迁移，已转单不允许直接反审或释放批次。 */
    static String next(String old,String action) {
        var target=switch (action) {
            case "autoAllot" -> DRAFT.equals(old) ? DRAFT : null;
            case "split" -> DRAFT.equals(old) ? DRAFT : null;
            case "undoSplit" -> APPROVED.equals(old) ? VOID : null;
            case "autoIssue" -> APPROVED.equals(old) ? TRANSFERRED : null;
            case "forceOut","undoForce" -> ALLOCATED.equals(old) ? ALLOCATED : null;
            case "forceReview","countResidue" -> ("forceReview".equals(action)?ALLOCATED:TRANSFERRED).equals(old) ? TRANSFERRED : null;
            case "approve" -> DRAFT.equals(old) ? APPROVED : null;
            case "unapprove" -> APPROVED.equals(old) ? DRAFT : null;
            case "allocate" -> APPROVED.equals(old) ? ALLOCATED : null;
            case "release" -> ALLOCATED.equals(old) ? APPROVED : null;
            case "transfer" -> ALLOCATED.equals(old) ? TRANSFERRED : null;
            case "void" -> Set.of(DRAFT,APPROVED,ALLOCATED,TRANSFERRED).contains(old) ? VOID : null;
            case "delete" -> DRAFT.equals(old) || VOID.equals(old) ? old : null;
            default -> null;
        };
        check(target!=null,"当前状态不支持此操作，请刷新");
        return target;
    }

    /** 配库不写实存，转领料先在本事务内移交额度，再调用原业务服务。未提交前其他连接仍见原占用。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public String transition(NoticeKind k,String action,NoticeUpdateDTO.Transition input) {
        check(k.transitions().contains(action),"不支持此操作");
        require(k,action);
        require(authorized(k,"status"));
        check(input.allocations()==null || "allocate".equals(action),"仅配库允许指定批次");
        check("split".equals(action) || (input.splitLineId()==null && input.splitQuantity()==null && input.planDate()==null),
                "仅拆批审核允许指定计划明细");
        check("forceOut".equals(action) || input.forceReason()==null,"仅申请强制出库时填写原因");
        check("countResidue".equals(action) || input.residues()==null,"仅余料转盘点时填写余量");
        var doc=read(k,input.id(),true,false);
        check(Objects.equals(input.version(),doc.version),"通知已变化，请刷新");
        String old=doc.status;
        String target=next(old,action);
        // 独立领用没有订单、加工或申请单额度，不触发跨仓调拨及自动、强制发料。
        if (NoticeKind.Source.independent(doc.sourceType)) checkIndependentAction(action);
        doc.lines=children(doc.id);
        if ("split".equals(action)) return split(k,doc,input);
        if ("undoSplit".equals(action)) return undoSplit(k,doc);
        // 拆批子单不得变成可任意改源的草稿。有效申请和子通知保留追溯。
        if ("unapprove".equals(action)) check(doc.applicationId==null,"请使用撤销拆批将数量并回申请");
        if ("autoIssue".equals(action)) {
            check(automation.get(NoticeAllotPolicies.AUTO_ISSUE),"公司尚未启用自动配库发料");
            require(k,"allocate");
            RequestUtil.requireOpenRoute("POST /openapi/notice/"+k+"/transitions/allocate");
        }
        if (Set.of("autoIssue","forceReview").contains(action)) {
            require(k,"transfer");
            RequestUtil.requireOpenRoute("POST /openapi/notice/"+k+"/transitions/transfer");
        }
        if (ALLOCATED.equals(old)) {
            // 有强制申请时只能复核或撤回，不得经普通转单或释放绕过待审状态。
            boolean pending=doc.forceBy!=null;
            check(pending==Set.of("forceReview","undoForce").contains(action),"请核对强制出库待审状态");
            if (pending) require(authorized(k,"forceReason") && authorized(k,"quantity"));
            if ("forceOut".equals(action)) {
                writable(k,"forceReason",true);
                require(authorized(k,"lotId") && authorized(k,"allocatedQuantity"));
                check(input.forceReason()!=null && !input.forceReason().isBlank(),"请填写强制出库原因");
                doc.forceReason=input.forceReason().strip();
                doc.forceBy=RequestUtil.getRequestUserId();
            } else if ("forceReview".equals(action)) {
                check(!doc.forceBy.equals(RequestUtil.getRequestUserId()),"申请人不能复核本人强制出库申请");
            } else if ("undoForce".equals(action)) {
                writable(k,"forceReason",false);
                doc.forceReason=null;
                doc.forceBy=null;
            }
        }
        boolean releasing=Set.of("release","void","delete","unapprove","undoForce","countResidue").contains(action);
        NoticeSource.Source source;
        if ("approve".equals(action)) require(authorized(k,"demand") && authorized(k,"quantity"));
        // 配库后仍可能冲销未实际使用的调拨批次，转单前在同一通知锁内再次核对。
        if (Set.of("approve", "allocate", "transfer","autoIssue","forceReview","forceOut").contains(action)) allot.guardLinked(doc, true);
        if (Set.of("void", "delete").contains(action)) allot.guardLinked(doc, false);
        if ("delete".equals(action)) check(doc.applicationId==null && !documents.exists(Wrappers.lambdaQuery(NoticeDocument.class)
                .eq(NoticeDocument::getApplicationId,doc.id)),"已有拆批关联，请保留追溯历史");
        if (releasing) {
            source=sources.header(k,doc);
            warehouse(k,doc.warehouseId,true,true);
        } else source=verify(k,doc,false);
        if (Set.of("allocate","transfer","autoIssue","forceReview").contains(action)) {
            require(authorized(k,"lotId") && authorized(k,"allocatedQuantity") && authorized(k,"demand")
                    && authorized(k,"materialId"));
        }
        if ("delete".equals(action)) {
            check(stock.claims(doc.id).isEmpty(),"通知已有领料记录，请保留追溯历史");
            RequestUtil.verifyCurrentSession();
            check(documents.delete(scoped(k,criteria(k).eq(NoticeDocument::getId,doc.id)
                    .eq(NoticeDocument::getVersion,input.version()).eq(NoticeDocument::getStatus,old),false))==1,"删除失败，请刷新");
        } else {
            if ("countResidue".equals(action)) countResidue(k,doc,input.residues());
            else if (TRANSFERRED.equals(old)) {
                check(!documents.activeTargets(doc.id),"请先冲销或作废全部下游领料单");
                if (doc.countId!=null) {
                    // 库存盘点存在时要求先撤销对应单据，防止无来源调整。
                    inventory.require(StockKind.count,"query");
                    check(documents.countReleased(doc.countId),"请先作废余料盘点单");
                }
            }
            if (ALLOCATED.equals(old) && Set.of("release","void").contains(action)) stock.release(doc.id);
            if (Set.of("allocate","autoIssue").contains(action)) {
                checkFrames(k,doc,input.allocations());
                stock.allocate(k,doc,source,input.allocations());
            }
            if (Set.of("transfer","forceReview").contains(action)) {
                // 移交预占时重新核对框码，避免配库后改框造成错发。
                checkFrames(k,doc,stock.claims(doc.id).stream().filter(row->row.frameCode!=null)
                        .map(row->new NoticeUpdateDTO.Allocation(row.lineId,row.lotId,row.quantity,
                                null,null,null,null,row.frameCode,null)).toList());
            }
            if ("autoAllot".equals(action)) {
                requireAllot(k, doc);
                // 先校验公司开关与下游授权，失败时不读取调出仓配置。
                allot.execute(k, doc, source, () -> donors(k, doc.warehouseId));
            }
            doc.status=target;
            update(k,doc,old);
            if (Set.of("transfer","autoIssue","forceReview").contains(action)) stock.transfer(k,doc,source);
        }
        audit.record(doc,action,old);
        log.info("领料通知流转完成，入口={}，动作={}，记录={}",k,action,doc.id);
        return doc.id.toString();
    }

    /** 取可查可操作的参与仓 -> 锁仓后复核启用状态及用途，排除发料仓本身。 */
    private List<BasicWarehouseEntity> donors(NoticeKind k, Long target) {
        // 按固定主键顺序锁仓，不能从任意传入的仓库主键发起。
        var ids = warehouseOptions(k, null, null, true).stream()
                .filter(row -> Boolean.TRUE.equals(row.getIsAutoAllot()) && !target.equals(row.getId()))
                .map(BasicWarehouseEntity::getId).sorted().toList();
        check(!ids.isEmpty(), "请先在有权调出仓勾选参与自动调拨");
        return warehouses.shareByIds(ids).stream().filter(row -> Boolean.TRUE.equals(row.getEnabled())
                && row.getParentId() != null && WarehouseUsage.types(k.name() + "pick", null).contains(row.getType())).toList();
    }

    /** 按通知原入口复核生产需求及可用量所需的字段，退料与非订单来源不进入调拨。 */
    private void requireAllot(NoticeKind k, NoticeDocument doc) {
        require(fields.canView("basicWarehouse", "isAutoAllot")
                && List.of("date", "status", "sourceId", "warehouseId", "demand", "materialId", "quantity",
                        "spec", "color", "unit", "lotId", "allocatedQuantity").stream().allMatch(key -> authorized(k, key)));
        if (doc.mpsId != null) require(authorized(k, "mpsId"));
        check("plan".equals(doc.sourceType) && doc.sourceId != null && doc.sourceId > 0 && !doc.lines.isEmpty(),
                "仅有生产订单需求的未审核领料通知可智能调拨");
    }

    /**
     * 已按调拨单核到双仓操作范围 -> 限定原通知的操作范围、单头来源和历史仓库。
     * 只做调拨冲销前的读取，正式命令仍须在 guardAllot 内加锁重验。
     *
     * @param id 调拨单保存的通知主键
     * @param from 调出仓
     * @param to 调入仓
     */
    public void requireAllotPreview(Long id, Long from, Long to) {
        var origin = documents.selectById(id);
        require(origin != null && from != null && to != null);
        var k = NoticeKind.valueOf(origin.kind);
        RequestUtil.requireOpenRoute("GET /openapi/notice/" + k.name() + "/{id}");
        var doc = read(k, id, false, false);
        require(to.equals(doc.warehouseId) && "plan".equals(doc.sourceType));
        RequestUtil.requireOpenRoute("GET /openapi/order/production-order/{id}");
        if (doc.mpsId != null) RequestUtil.requireOpenRoute("GET /openapi/mps/order/{id}");
        require(authorized(k, "sourceId") && authorized(k, "warehouseId"));
        sources.header(k, doc);
        warehouse(k, from, false, true);
        warehouse(k, to, false, true);
    }

    /** 所有调拨动作均核对有权来源与双仓。仅审核过账时要求通知可执行并检查实时订单与仓库策略。 */
    public void guardAllot(Long id, Long from, Long to, boolean releasing) {
        // 只用内部关联识别入口，不将此查询结果交付页面。
        var origin = documents.selectById(id);
        require(origin != null && from != null && to != null);
        var k = NoticeKind.valueOf(origin.kind);
        var doc = read(k, id, true, false);
        require(to.equals(doc.warehouseId) && "plan".equals(doc.sourceType));
        if (releasing) {
            // 反向操作仍需通知原范围、历史生产单与制单查询权，不要求原档案处于可领料状态。
            require(authorized(k, "sourceId") && authorized(k, "warehouseId"));
            sources.header(k, doc);
            warehouse(k, from, true, true);
            warehouse(k, to, true, true);
            return;
        }
        require(DRAFT.equals(doc.status));
        doc.lines = children(id);
        requireAllot(k, doc);
        verify(k, doc, false);
        warehouse(k, from, true, false);
        var donors = warehouses.shareByIds(List.of(from));
        require(donors.size() == 1);
        allot.guardWarehouse(doc, donors.getFirst());
    }

    /** 导出或筛选动态字段时，候选键必须仍在实际通知范围及来源范围内。 */
    public List<Long> extensionIds(NoticeKind k,List<Long> subset) {
        require(k,"query");
        if (subset!=null && subset.isEmpty()) return List.of();
        var q=scoped(k,criteria(k).in(subset!=null,NoticeDocument::getId,subset),false);
        return List.copyOf(sources.headers(k,documents.selectList(q)).keySet());
    }

    /** 工作簿只允许修改草稿。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public void verifyExtensionUpdate(NoticeKind k,Long id) {
        require(k,"update");
        require(authorized(k,"status"));
        var doc=read(k,id,true,false);
        check(DRAFT.equals(doc.status),"仅支持修改草稿的动态字段");
        // 动态单头与明细工作簿共用通知锁，已过账调拨同样保留来源，不能通过导入改写。
        allot.guardLinked(doc, false);
        doc.lines=children(doc.id);
        verify(k,doc,false);
    }

    /** 明细动态列按本单范围与明细组权限二次拦截。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public NoticeDocument workbook(NoticeKind k,Long id,boolean writing) {
        require(k,writing?"import":"export");
        require(authorized(k,"lines"));
        if (writing) {
            writable(k,"lines",false);
            verifyExtensionUpdate(k,id);
        }
        var doc=read(k,id,writing,false);
        sources.load(k,doc,false);
        doc.lines=children(id);
        design.fillRows(k.resource,id,"lines",doc.lines,NoticeLine::getId);
        return doc;
    }

    /** 工作簿更新已通过主单范围、版本和写权限检查，仅附加审计摘要。 */
    public void recordExtensionChange(NoticeKind k,Long id,int version) {
        var doc=read(k,id,false,false);
        check(DRAFT.equals(doc.status) && Objects.equals(doc.version,version),"版本已更新，请刷新");
        allot.guardLinked(doc, false);
        audit.record(doc,"update",DRAFT);
    }
}
