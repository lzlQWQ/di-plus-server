package com.diluxue.diplus.boot.module.business.stock.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.notice.service.NoticeService;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockController.Lookup;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockController.Query;
import com.diluxue.diplus.boot.module.business.stock.dao.StockDocumentDao;
import com.diluxue.diplus.boot.module.business.stock.dao.StockLineDao;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockLine;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockVO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.DateTimeException;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import static com.diluxue.diplus.boot.module.business.stock.service.StockKind.*;
import static java.math.BigDecimal.ZERO;

/**
 * 库存单据的分页、草稿和状态流转。部门及创建人范围与授权仓库取交集，行数据继承单头。
 * 修改先锁单头再复核版本，来源、库存、单据、明细和动态字段共用同一事务。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class StockService {
    /** 手动审核、过账时按需回查领料通知，避免两个业务服务在启动时互相构造。 */
    @org.springframework.beans.factory.annotation.Autowired
    private org.springframework.beans.factory.ObjectProvider<NoticeService> notices;
    @org.springframework.beans.factory.annotation.Autowired
    private com.diluxue.diplus.boot.module.business.finance.service.StatementSources statements;
    @org.springframework.beans.factory.annotation.Autowired
    private com.diluxue.diplus.boot.module.business.sales.service.SalesBridge sales;
    private final StockDocumentDao documents;
    private final StockLineDao lines;
    private final FieldAccess fields;
    private final PageDesignService design;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final SnowflakeIdGenerator ids;
    private final StockReferences references;
    private final StockEngine engine;
    private final StockAudit audit;
    private final UserDao users;
    private final BizNoUtil numbers;
    /** 统一按业务时区已经转换好的审计时间输出到秒。 */
    private static final DateTimeFormatter AUDIT_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    /** 单据生命周期，作废为终止状态。 */
    private static final String DRAFT = "DRAFT";
    /** 审核完成，待过账或安全库存已生效。 */
    private static final String APPROVED = "APPROVED";
    /** 已登记实存流水，必须冲销后才能反审核。 */
    private static final String POSTED = "POSTED";
    /** 仅配货单可释放未发余量，原已发记录继续保留。 */
    private static final String CLOSED = "CLOSED";
    /** 不再计入预占的作废单据。 */
    private static final String VOID = "VOID";
    /** 不从写入参数接收的单头字段。 */
    private static final List<String> READ_ONLY = List.of("number", "status", "totalQuantity", "createTime", "updateTime");

    /** 检查业务前提 -> 失败时只记录固定提示并中止事务。 */
    static void check(boolean ok, String reason) {
        if (!ok) {
            log.error("库存管理 - 校验未通过, 原因: {}", reason);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, reason);
        }
    }

    /** 检查权限交集 -> 失败时不暴露具体来源或记录的存在性。 */
    static void require(boolean ok) {
        if (!ok) {
            log.error("库存管理 - 权限被拒绝, 操作人: {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对操作、来源、记录范围和字段权限");
        }
    }

    /** 取得执行身份 -> 管理员直接通过，普通用户校验当前会话的有效授权。 */
    static boolean granted(String permission) {
        // 当前实际执行账号，外部应用也走统一身份。
        var user = RequestUtil.getRequestUser();
        // 权限已由登录和代理授权层裁剪。
        var grants = RequestUtil.getUserPermission();
        return user != null && Boolean.TRUE.equals(user.getAdministratorFlag()) ||
                grants != null && grants.getPermissionList() != null && grants.getPermissionList().contains(permission);
    }

    /** 检查查询权限 -> 叠加当前单据动作，供前台、Excel 和开放接口复用。 */
    public void require(StockKind k, String action) {
        require(granted(k.permission + "query") && granted(k.permission + action));
    }

    /** 检查单列及明细组 -> 复核来源 -> 对计算列再检查参与运算的字段。 */
    public boolean authorized(StockKind k, String key) {
        if (!fields.canView(k.resource, key)) return false;
        if (k.columns.contains(key) || k.derived.contains(key)) {
            if (!fields.canView(k.resource, "lines")) return false;
            if (k.lot() && !"lotId".equals(key) && k.derived.contains(key) && !authorized(k, "lotId")) return false;
            // 退货单继承原销售价格，禁止通过金额或合计推算无权价格。
            if (k == salereturn && k.derived.contains(key) && !authorized(k, "sourceLineId")) return false;
            if (k == salereturn && "price".equals(key) && !fields.canView(sale.resource, "price")) return false;
            // 报工选择权限失效时，单独请求派生字段也不得返回来源信息。
            if (k == selfin && k.derived.contains(key) && !authorized(k, "progressId")) return false;
        }
        return switch (key) {
            case "po", "size" -> authorized(k, "styleId");
            case "spec" -> authorized(k, "materialId");
            case "mpsLineId", "styleId", "skuId", "salesLineId", "materialId", "warehouseId", "targetWarehouseId", "customerId", "factoryId", "sourceLineId", "lotId", "progressId",
                    "binId", "targetBinId" -> references.visible(k, key);
            case "totalQuantity", "balance", "available", "bookQuantity" -> authorized(k, "quantity");
            case "difference" -> authorized(k, "quantity") && authorized(k, "bookQuantity");
            case "amount" -> k.priced() && authorized(k, "quantity") && authorized(k, "price");
            case "totalAmount" -> k.priced() && authorized(k, "amount");
            default -> true;
        };
    }

    /** 复核业务入口 -> 对动态工作区、明细和列表统一检查仓库来源字段。 */
    public void requirePageQuery(StockKind k) {
        require(k, "query");
        // 字段关闭仅隐藏本单列，仓库档案查询或来源标识失权则不得查看任何库存单据。
        require(granted("basic:warehouse:query") && fields.canView("basicWarehouse", "code")
                && fields.canView("basicWarehouse", "name"));
    }

    /** 限定单据类别 -> 解析仓库范围 -> 调拨取两个仓库的访问交集。 */
    private LambdaQueryWrapper<StockDocument> criteria(StockKind k) {
        requirePageQuery(k);
        // 禁止通过同表其他单据的主键切换业务入口。
        var q = Wrappers.lambdaQuery(StockDocument.class).eq(StockDocument::getKind, k.name());
        // 仓库为空时返回不可命中的条件，不能退化为不加限制。
        var scope = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY);
        if (scope.kind() == ResolvedDataScope.Kind.ALL) return q;
        if (scope.kind() != ResolvedDataScope.Kind.WAREHOUSES || scope.warehouseIds().isEmpty()) {
            return q.isNull(StockDocument::getId);
        }
        q.in(StockDocument::getWarehouseId, scope.warehouseIds());
        if (k == transfer) q.in(StockDocument::getTargetWarehouseId, scope.warehouseIds());
        return q;
    }

    /** 区分查看和操作 -> 只对查看追加本人关联，再与原仓库条件取交集。 */
    private LambdaQueryWrapper<StockDocument> scoped(StockKind k, LambdaQueryWrapper<StockDocument> q, boolean display) {
        return display ? scopes.read(q, k.scope, StockDocument::getDepartmentId, StockDocument::getCreateBy)
                : scopes.query(q, k.scope, StockDocument::getDepartmentId, StockDocument::getCreateBy);
    }

    /** 核对主键和仓库 -> 按查看或操作范围查询单据，失权与不存在的提示一致。 */
    private StockDocument read(StockKind k, Long id, boolean display) {
        require(id != null && id > 0);
        // 操作前后均使用原操作范围，不接受仅因人员关联获授的单据。
        var doc = documents.selectOne(scoped(k, criteria(k).eq(StockDocument::getId, id), display));
        require(doc != null);
        return doc;
    }

    /** 只提取请求里明确指定的仓库 -> 检查本操作的仓库字段写权 -> 收集待锁定的目标。 */
    private void requestedWarehouses(StockKind k, StockUpdateDTO input, boolean add, List<Long> keys) {
        for (var key : List.of("warehouseId", "targetWarehouseId")) {
            if (!input.getValues().containsKey(key)) continue;
            // 防止通过未授权的字段占用其他仓库的行锁。
            require(k.headers.contains(key) && authorized(k, key) && fields.canEdit(k.resource + (add ? "Create" : ""), key));
            keys.add((Long) parse(Long.class, input.getValues().get(key), key));
        }
    }

    /** 预读授权范围内的仓库 -> 锁全部新旧仓 -> 按主键锁单并核对等待期间是否发生变化。 */
    private List<StockDocument> lockDocuments(StockKind k, Collection<Long> keys, StockUpdateDTO changes) {
        require(!keys.isEmpty() && keys.stream().allMatch(key -> key != null && key > 0));
        // 预读只确定锁集合，后续业务不使用这个时间点的记录。
        var before = documents.selectList(scoped(k, criteria(k).in(StockDocument::getId, keys)
                .orderByAsc(StockDocument::getId), false));
        require(before.size() == keys.size());
        // 跨仓调拨要同时锁定调出、调入及修改后的目标仓。
        var warehouseKeys = new ArrayList<Long>();
        for (var doc : before) {
            warehouseKeys.add(doc.warehouseId);
            warehouseKeys.add(doc.targetWarehouseId);
        }
        if (changes != null) requestedWarehouses(k, changes, false, warehouseKeys);
        // 所有库存写入先按仓库主键升序加锁，避免与销售锁来源入库单形成反序互等。
        // 多单核量会持有前一单的来源与批次，在第一把单据锁之前锁齐整批成品仓库。
        lockWriteWarehouses(k, warehouseKeys, before.size());
        // SQL 按主键升序返回，先拿完仓库锁再取单头锁。
        var locked = new ArrayList<StockDocument>();
        for (var doc : before) {
            require(documents.lock(doc.id) != null);
            // 锁定查询刷新 MyBatis 缓存，等待期间仓库或版本已变化则整批退出。
            var current = read(k, doc.id, false);
            check(Objects.equals(doc.version, current.version) && Objects.equals(doc.warehouseId, current.warehouseId)
                    && Objects.equals(doc.targetWarehouseId, current.targetWarehouseId), "单据已变化，请刷新重试");
            locked.add(current);
        }
        return locked;
    }

    /** Excel 事务内收集所有单据的仓库 -> 一次性升序锁定，逐单保存仍复核范围。 */
    @Transactional(propagation = Propagation.MANDATORY)
    public void lockImportWarehouses(StockKind k, List<StockUpdateDTO> inputs) {
        require(k, "import");
        require(k, "add");
        // 整批锁定可避免两个工作簿以相反顺序依次建单。
        var keys = new ArrayList<Long>();
        for (var input : inputs) requestedWarehouses(k, input, true, keys);
        if (!inputs.isEmpty()) lockWriteWarehouses(k, keys, inputs.size());
    }

    /** 执行流程：识别多单成品写入 -> 批量按仓串行，单笔保留原有共享锁与独立批次并发。 */
    private void lockWriteWarehouses(StockKind k, List<Long> keys, int count) {
        // 多张销售或退货单可能反向引用同两张上游，必须在逐单核量之前建立统一顺序。
        if (k.finishedOnly() && count > 1) references.lockDistributionWarehouses(keys);
        else references.lockWarehouses(k, keys);
    }

    /** 自动创建的调拨只接受状态流转。主表、工作簿和动态字段入口都以锁后的真实来源判定。 */
    private static void checkManualEdit(StockDocument doc) {
        check(doc.noticeAllotId == null, "智能调拨单不能改写，请作废后重新调拨");
    }

    /** 动态批改先校验编辑权限 -> 按仓、单、批次顺序锁定整批 -> 复核草稿及来源权限。 */
    @Transactional(propagation = Propagation.MANDATORY)
    public void lockExtensionUpdates(StockKind k, Collection<Long> keys) {
        require(k, "update");
        require(authorized(k, "status"));
        for (var doc : lockDocuments(k, keys, null)) {
            check(DRAFT.equals(doc.status), "只有草稿可以修改动态字段");
            checkManualEdit(doc);
            // 扩展值写入不触发真实过账，但不可跳过原单仓库与批次授权。
            var existing = children(doc.id);
            verifyStored(k, doc, existing);
            verify(k, doc, existing, "save");
        }
    }

    /** 动态批量保存成功后复核已更新的版本 -> 与普通草稿编辑共用脱敏审计。 */
    @Transactional(propagation = Propagation.MANDATORY)
    public void recordExtensionChange(StockKind k, Long id, Integer version) {
        require(k, "update");
        // 只在调用方已取得原单锁并更新完成后登记。
        var current = read(k, id, false);
        check(DRAFT.equals(current.status) && Objects.equals(current.version, version), "单据已变化，请刷新重试");
        checkManualEdit(current);
        audit.record(current, "update", DRAFT);
    }

    /** 按已授权单头取行 -> 按保存时的顺序返回。 */
    private List<StockLine> children(long id) {
        return lines.selectList(Wrappers.lambdaQuery(StockLine.class)
                .eq(StockLine::getDocumentId, id).orderByAsc(StockLine::getSequence));
    }

    /** 核对字段和父级选项 -> 到来源模块查授权范围内的候选。 */
    public List<Map<String, Object>> options(StockKind k, String field, String keyword, Long parent, Long warehouseId) {
        // 导入只创建新草稿，不排除任何已存单据。
        return options(k, field, new Lookup(keyword, parent, warehouseId, null, null, null));
    }

    /** 执行流程：核对入口和目标字段 -> 来源转单另查授权草稿 -> 只排除本人可操作的当前单据。 */
    public List<Map<String, Object>> options(StockKind k, String field, Lookup lookup) {
        // 目标入口的查询权不能由外部来源查询权替代。
        require(k, "query");
        // 原有选项仍使用父记录、关键词和仓库三项条件。
        var parent = lookup.parent();
        var keyword = lookup.keyword();
        var warehouseId = lookup.warehouseId();
        // 仅来源行支持排除本单。
        require(lookup.documentId() == null || "sourceLineId".equals(field));
        // 禁止传错字段后退化为不受条件限制的普通选项。
        require(lookup.sourceDocumentIds() == null || "sourceLineId".equals(field));
        require(lookup.barcode() == null || "lotId".equals(field));
        require(lookup.skuId() == null || "salesLineId".equals(field));
        if ("warehouseFilter".equals(field)) {
            require(authorized(k, "warehouseId"));
            return references.options(k, field, keyword, null, null);
        }
        require((k.headers.contains(field) || k.columns.contains(field)) && authorized(k, field));
        switch (field) {
            case "salesLineId" -> {
                return references.salesOptions(k, parent, lookup.skuId(), keyword);
            }
            case "sourceLineId" -> {
                // 只有原操作范围内且可编辑的草稿能要求排除已有占用。
                require(k, "transfer");
                if (lookup.sourceDocumentIds() != null) {
                    // 列表批转只建立新单，必须先拥有整套目标必填项及来源列的新增填写权限。
                    require(k, "add");
                    require(fields.canEdit(k.resource + "Create", "lines") && fields.canEdit(k.resource + "Create", field)
                            && k.required.stream().allMatch(key -> authorized(k, key) && fields.canEdit(k.resource + "Create", key)));
                }
                if (lookup.documentId() != null) {
                    require(k, "update");
                    // 明细和原仓库均须可用，不能用已作废、他部门或单纯参与查看的单据扩大余量。
                    var draft = read(k, lookup.documentId(), false);
                    require(DRAFT.equals(draft.status) && authorized(k, "status") && authorized(k, "quantity"));
                    warehouses(draft);
                    verifyStored(k, draft, children(draft.id));
                }
                // 来源与配货、销售明细一一对应，原批次同时带出。
                return references.sourceOptions(k, lookup);
            }
            case "progressId" -> {
                // 查看报工可入库余量即为从报工转单，必须单独授权。
                require(k, "transfer");
                if (parent != null) {
                    // 仅同一张可编辑草稿可回加现有占用，不能通过其他草稿主键探测其数量。
                    require(k, "update");
                    // 不使用人员关联扩大操作范围，仅读取同一类型且有编辑范围的本单。
                    var draft = read(k, parent, false);
                    require(DRAFT.equals(draft.status) && authorized(k, "status") && authorized(k, "quantity"));
                    // 撤销原仓或原报工权限后不得通过排除本单推算隐含数量。
                    warehouses(draft);
                    verifyStored(k, draft, children(draft.id));
                }
            }
            case "lotId", "binId" -> {
                require(authorized(k, "warehouseId"));
                if (lookup.barcode() != null) return references.barcodeLots(k, lookup);
            }
            case "targetBinId" -> require(authorized(k, "targetWarehouseId"));
            case "color", "size" -> require(authorized(k, "styleId"));
            case "spec" -> require(authorized(k, "materialId"));
            default -> { }
        }
        return references.options(k, field, keyword, parent, warehouseId);
    }

    /** 按入口白名单读取 -> 裁剪来源和标签 -> 转换时间、长整型和十进制。 */
    private Map<String, Object> visible(StockKind k, Object value, List<String> keys, boolean strict) {
        // 有序输出，未通过授权的属性不生成键。
        var out = new LinkedHashMap<String, Object>();
        // 仅读取后端白名单，客户端不可指定属性路径。
        var bean = new BeanWrapperImpl(value);
        out.put("id", bean.getPropertyValue("id").toString());
        for (var key : keys) {
            if (!authorized(k, key)) continue;
            if (value instanceof StockLine row && !references.canSeeDimension(k, row, key)) continue;
            // 空字段不作关联查询。
            var v = bean.getPropertyValue(key);
            if (v == null) continue;
            if (key.endsWith("Id")) {
                // 关联失权时标识和标签一起裁剪，严格外发时拒绝整批。
                var name = references.label(k, key, (Long)v);
                if (strict) require(name != null);
                if (name == null) continue;
                out.put(key.substring(0, key.length()-2) + "Name", name);
            }
            if (v instanceof LocalDateTime time) {
                out.put(key, time.format(AUDIT_TIME));
            } else out.put(key, v instanceof BigDecimal n ? n.stripTrailingZeros().toPlainString() : v.toString());
        }
        return out;
    }

    /** 收集有权的创建和更新人员 -> 按主键批量读取姓名，不返回人员主键。 */
    private Map<Long, String> names(StockKind k, List<StockDocument> docs) {
        // 按授权收集并去重，未授权姓名不查库。
        var ids = new HashSet<Long>();
        for (var doc : docs) {
            if (authorized(k, "createByName")) ids.add(doc.getCreateBy());
            if (authorized(k, "updateByName")) ids.add(doc.getUpdateBy());
        }
        ids.removeIf(id -> id == null || id <= 0);
        if (ids.isEmpty()) return Map.of();
        // 只在本次投影内部按人员主键匹配姓名。
        var result = new HashMap<Long, String>();
        users.selectList(Wrappers.lambdaQuery(UserEntity.class).select(UserEntity::getId, UserEntity::getRealName)
                .in(UserEntity::getId, ids)).forEach(user -> result.put(user.getId(), user.getRealName()));
        return result;
    }

    /** 批量预取行和来源 -> 按单头及明细逐层裁剪 -> 附上授权的动态字段。 */
    private List<StockVO> project(StockKind k, List<StockDocument> docs, boolean detail, boolean strict) {
        return project(k, docs, detail, strict, Set.of());
    }

    /** 预取来源 -> 按映射路径复核每个业务行 -> 仅构造可对外使用的快照。 */
    private List<StockVO> project(StockKind k, List<StockDocument> docs, boolean detail, boolean strict,
                                  Set<String> paths) {
        if (docs.isEmpty()) return List.of();
        // 普通分页不返回明细，详情和导出仅在有明细组查看权时返回。
        boolean showLines = detail && authorized(k, "lines");
        // 即使不展示明细，也要检查合计的每一条来源。
        boolean totals = authorized(k, "totalQuantity") || authorized(k, "totalAmount");
        // 一次加载所有已授权单头的行，按保存顺序分组。
        var lineQuery = Wrappers.lambdaQuery(StockLine.class)
                .in(StockLine::getDocumentId, docs.stream().map(StockDocument::getId).toList())
                .orderByAsc(StockLine::getDocumentId, StockLine::getSequence);
        // 列表只读取验证合计所需的来源键，避免通过减法推算无权批次的数量或价格。
        if (!showLines) lineQuery.select(StockLine::getDocumentId, StockLine::getLotId, StockLine::getProgressId, StockLine::getMpsLineId, StockLine::getSourceLineId,
                StockLine::getMaterialId, StockLine::getStyleId, StockLine::getSalesLineId, StockLine::getSkuId, StockLine::getUnit);
        // 不展示行和合计时避免读取额外来源信息。
        List<StockLine> rows = showLines || totals ? lines.selectList(lineQuery) : List.of();
        // 分组键只来自数据库，防止把相邻单据的动态列混入当前单据。
        var grouped = rows.stream().collect(Collectors.groupingBy(StockLine::getDocumentId));
        if (strict) requireSalesSources(rows);
        references.preload(k, docs, rows);
        // 只查有查看权限的审计姓名。
        var names = names(k, docs);
        // 在单据自己的单头字段集合上补充通用只读列。
        var headers = new ArrayList<>(k.headers);
        headers.addAll(READ_ONLY);
        // 明细字段与其他单据隔离，后续只加该业务的派生字段。
        var columns = new ArrayList<>(k.columns);
        if (k.priced()) headers.add("totalAmount");
        for (var key : k.derived) {
            // 实时可用量只在批次选择时呈现，历史单据不混入当前余额。
            if (!"balance".equals(key) && !"available".equals(key)) columns.add(key);
        }
        design.fill(k.resource, docs);
        // 维持分页顺序及一单一个投影。
        var result = new ArrayList<StockVO>();
        for (var doc : docs) {
            // 按当前身份裁剪单头和关联标签。
            var out = visible(k, doc, headers, strict);
            out.put("version", doc.version);
            // 操作限制随状态权限返回，不暴露通知主键、来源单号或审批人。
            if (k == transfer && doc.noticeAllotId != null && out.containsKey("status")) {
                out.put("manualEditLocked", true);
            }
            out.put("extensions", doc.extensions == null ? Map.of() : doc.extensions);
            if (authorized(k, "createByName") && doc.getCreateBy() != null) out.put("createByName", names.get(doc.getCreateBy()));
            if (authorized(k, "updateByName") && doc.getUpdateBy() != null) out.put("updateByName", names.get(doc.getUpdateBy()));
            // 空单使用空集合，不构造占位行。
            var items = grouped.getOrDefault(doc.id, List.of());
            // 少一条来源权限就不能公开合计，严格模式拒绝操作。
            var allowed = items.stream().filter(row -> sourceVisible(k, row)).toList();
            // 历史合计也按单位和来源权限复核，不显示“米 + 件”之类的混合数量。
            if (out.containsKey("totalQuantity") && (!authorized(k, "unit") || !singleUnit(items)
                    || allowed.stream().anyMatch(row -> !references.canSeeDimension(k, row, "unit")))) {
                out.remove("totalQuantity");
            }
            if (allowed.size() != items.size()) {
                if (strict) require(false);
                out.remove("totalQuantity");
                out.remove("totalAmount");
            }
            if (showLines) {
                design.fillRows(k.resource, doc.id, "lines", allowed, StockLine::getId);
                // 只包含本单实际可见的业务行。
                var data = new ArrayList<Map<String, Object>>();
                for (var row : allowed) {
                    // 明细映射逐行核验。任一来源撤权都必须拒绝整批外发，不能偷换成空值。
                    if (!paths.isEmpty()) verifyMappings(k, row, paths);
                    // 关联标识与标签必须成对出现。
                    var item = visible(k, row, columns, strict);
                    // 子款规格随报工固定。只有同屏可见制单与规格时才能提示，禁止作为输入属性提交。
                    if (k == selfin && item.containsKey("skuId") && item.containsKey("mpsLineId")
                            && references.pinnedSku(row.progressId)) item.put("skuPinned", true);
                    // 只为已授权的物料返回分类，前端据此区分面料、辅料的颜色和规格授权。
                    if (item.containsKey("materialId")) {
                        // 通过真实物料归属判定面料或辅料，不能信任表单声明。
                        var type = references.materialType(k, row.materialId);
                        if (type != null) item.put("materialType", type);
                    }
                    if (row.styleId != null && !item.containsKey("styleId") ||
                            row.materialId != null && !item.containsKey("materialId")) {
                        item.keySet().removeAll(List.of("po", "color", "size", "spec", "unit"));
                    }
                    item.put("rowExtensions", row.rowExtensions == null ? Map.of() : row.rowExtensions);
                    data.add(item);
                }
                out.put("lines", data);
            }
            result.add(new StockVO(out));
        }
        return result;
    }

    /** 根据单据类型选择批次或商品 -> 按已预载的来源范围判定行可见性。 */
    private boolean sourceVisible(StockKind k, StockLine row) {
        // 自制成品须同时拥有报工、排产、生产单及款号的来源权限。
        if (row.salesLineId != null && references.label(k, "salesLineId", row.salesLineId) == null) return false;
        if (row.skuId != null && references.label(k, "skuId", row.skuId) == null) return false;
        if (k == selfin && references.label(k, "progressId", row.progressId) == null) return false;
        // 已关联制单的配码行按当前制单及上游范围重验，历史空值沿用原规则。
        if (row.mpsLineId != null && (!references.canSeeDimension(k, row, "mpsLineId")
                || references.label(k, "mpsLineId", row.mpsLineId) == null)) return false;
        // 退货及配货承接按原单范围逐行复查。工厂来源还需外协入库与加工单范围。
        if (row.sourceLineId != null && references.label(k, "sourceLineId", row.sourceLineId) == null) return false;
        if (k == factoryreject && references.label(k, "lotId", row.lotId) == null) return false;
        return k.lot() ? row.lotId != null && references.canSeeLot(row.lotId)
                : row.styleId != null ? references.label(k, "styleId", row.styleId) != null
                : row.materialId != null && references.label(k, "materialId", row.materialId) != null;
    }

    /** 严格外发、变更及解绑须按销售单实际操作范围复核整组来源。 */
    private void requireSalesSources(List<StockLine> rows) {
        var ids = rows.stream().map(StockLine::getSalesLineId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (!ids.isEmpty()) require(sales.operationLabels(ids).keySet().containsAll(ids));
    }

    /** 预取历史行的全部来源 -> 任一失权则拒绝整单改写，禁止误删隐藏行。 */
    private void verifyStored(StockKind k, StockDocument doc, List<StockLine> rows) {
        requireSalesSources(rows);
        references.preload(k, List.of(doc), rows);
        require(rows.stream().allMatch(row -> sourceVisible(k, row)));
    }

    /** 检查动态筛选类型 -> 有行筛选才查询命中单据 -> 按来源授权复核，任一不可见则排除该单。 */
    public List<Long> filterDocuments(StockKind k, String raw) {
        requirePageQuery(k);
        if (raw == null || raw.isBlank()) return null;
        // 已授权的明细字段才会出现在动态设计返回的可查询字段中。
        var columns = design.schema(k.resource).fields().stream().filter(v -> v.field().detail())
                .map(v -> v.field().code()).collect(Collectors.toSet());
        if (design.filters(k.resource, raw).stream().noneMatch(f -> columns.contains(f.code()))) return null;
        require(authorized(k, "lines"));
        // 使用动态模块现有的同一行匹配逻辑，在检查行权限之前先用仓库和单据范围缩小候选。
        var q = design.restrict(criteria(k).select(StockDocument::getId), k.resource, raw);
        return visibleDocuments(k, q);
    }

    /** 明细筛选和款号反查共用上游来源授权，严禁将隐藏行计入总数。 */
    private List<Long> visibleDocuments(StockKind k, LambdaQueryWrapper<StockDocument> q) {
        return visibleDocuments(k, q, null);
    }

    /** 仅匹配已授权制单的编号；数据库预筛命中的隐藏关联不得进入总数。 */
    private List<Long> visibleDocuments(StockKind k, LambdaQueryWrapper<StockDocument> q, String mpsNo) {
        var matching = documents.selectList(scoped(k, q, true));
        // 分段预取来源，避免一次性查询超过批次参数容量。
        var accepted = new ArrayList<Long>();
        for (int i = 0; i < matching.size(); i += 100) {
            var group = matching.subList(i, Math.min(i + 100, matching.size()));
            var candidates = lines.selectList(Wrappers.lambdaQuery(StockLine.class)
                    .select(StockLine::getDocumentId, StockLine::getLotId, StockLine::getProgressId, StockLine::getMpsLineId, StockLine::getSourceLineId, StockLine::getStyleId, StockLine::getMaterialId,
                            StockLine::getSalesLineId, StockLine::getSkuId)
                    .in(StockLine::getDocumentId, group.stream().map(StockDocument::getId).toList()));
            references.preload(k, group, candidates);
            // 混合授权单据不参与明细动态筛选，避免用筛选结果探测隐藏行的值。
            var grouped = candidates.stream().collect(Collectors.groupingBy(StockLine::getDocumentId));
            grouped.forEach((id, items) -> {
                if (items.stream().allMatch(row -> sourceVisible(k, row))
                        && (mpsNo == null || items.stream().anyMatch(row -> row.mpsLineId != null
                        && references.label(k, "mpsLineId", row.mpsLineId).contains(mpsNo)))) accepted.add(id);
            });
        }
        return accepted;
    }

    /** 只查询配货、销售、客户退货中可见的款号来源，复用列表的批次和来源授权。 */
    public StockVO.Listing styleUsage(StockKind k, Long styleId, PageParam input) {
        require(styleId != null && Set.of(StockKind.allocate, StockKind.sale, StockKind.salereturn).contains(k)
                && authorized(k, "styleId"));
        return list(k, new Query(input.getPageNum().intValue(), input.getPageSize().intValue(),
                null, null, null, null, null, null, input.getHeaderFilters(), input.getHeaderSort()), false, styleId, new ArrayList<>());
    }

    /** 款号查询先排除不可见的来源，再按单据分页，重复款色尺码不重复计单。 */
    private StockVO.Listing list(StockKind k, Query input, boolean export, Long styleId, List<Long> orderedIds) {
        require(k, export ? "export" : "query");
        // 仓库和类别条件先于用户筛选生效。
        var q = criteria(k);
        // 无数据也要拒绝未知列或撤权条件，不能由查询结果推断访问范围。
        var headers = StockHeaders.apply(k, input, q, key -> authorized(k, key));
        if (styleId != null) {
            var candidates = criteria(k).select(StockDocument::getId).exists(
                    "SELECT 1 FROM stock_line l WHERE l.document_id=stock_document.id AND l.deleted=0 AND l.style_id={0}", styleId);
            var ids = visibleDocuments(k, candidates);
            if (ids.isEmpty()) return new StockVO.Listing(0, List.of());
            q.in(StockDocument::getId, ids);
        }
        if (input.warehouseId() != null) {
            require(authorized(k, "warehouseId") && references.label(k, "warehouseId", input.warehouseId()) != null);
            q.eq(StockDocument::getWarehouseId, input.warehouseId());
        }
        if (input.dateStart() != null || input.dateEnd() != null) {
            require(authorized(k, "date"));
            check(input.dateStart() == null || input.dateEnd() == null || !input.dateStart().isAfter(input.dateEnd()), "开始日期不能晚于结束日期");
            q.ge(input.dateStart() != null, StockDocument::getDate, input.dateStart())
                    .le(input.dateEnd() != null, StockDocument::getDate, input.dateEnd());
        }
        if (input.keyword() != null && !input.keyword().isBlank()) {
            require(authorized(k, "number"));
            var keyword = input.keyword().strip();
            if (k.derived.contains("mpsLineId") && authorized(k, "mpsLineId")) {
                // 按单头范围先缩小候选，再逐行核对制单可见性，列表与导出走同一条件。
                var matches = visibleDocuments(k, criteria(k).select(StockDocument::getId).exists(
                        "SELECT 1 FROM stock_line l JOIN mps_line ml ON ml.id=l.mps_line_id AND ml.deleted=0 "
                                + "JOIN mps_order mo ON mo.id=ml.order_id AND mo.deleted=0 "
                                + "WHERE l.document_id=stock_document.id AND l.deleted=0 AND LOCATE({0},mo.number)>0", keyword), keyword);
                q.and(w -> w.like(StockDocument::getNumber, keyword)
                        .or(!matches.isEmpty()).in(!matches.isEmpty(), StockDocument::getId, matches));
            } else q.like(StockDocument::getNumber, keyword);
        }
        if (input.status() != null && !input.status().isBlank()) {
            require(authorized(k, "status"));
            q.eq(StockDocument::getStatus, input.status());
        }
        if (input.extensionFilter() != null && !input.extensionFilter().isBlank()) {
            // 仅筛单头时使用原始 SQL 条件，涉及明细则限制为来源已通过的单据。
            var permitted = filterDocuments(k, input.extensionFilter());
            if (permitted == null) design.restrict(q, k.resource, input.extensionFilter());
            else if (permitted.isEmpty()) return new StockVO.Listing(0, List.of());
            else q.in(StockDocument::getId, permitted);
        }
        q.orderByDesc(StockDocument::getCreateTime, StockDocument::getId);
        // 查询和计数复用相同范围，关联本人仅增加查看。
        var allowed = scoped(k, q, true);
        if (headers != null) return displayedPage(k, input, export, allowed, headers, orderedIds);
        var page = documents.selectPage(new Page<>(input.pageNum(), input.pageSize()), allowed);
        return new StockVO.Listing(page.getTotal(), project(k, page.getRecords(), export, false));
    }

    /**
     * 在同一只读事务内分批裁剪全量候选 -> 只保留授权命中的有序主键 -> 按页重查并输出。
     * 导出各页共用本次导出的顺序，避免反复扫描。任何一页仍须通过当前记录、仓库和字段权限。
     */
    private StockVO.Listing displayedPage(StockKind k, Query input, boolean export, LambdaQueryWrapper<StockDocument> allowed,
                                           StockHeaders headers, List<Long> orderedIds) {
        if (orderedIds.isEmpty()) {
            // 不截断超出单页容量的候选，按稳定次序分组取授权展示值。
            final int batchSize = 200;
            for (int n = 1; ; n++) {
                var candidates = documents.selectPage(new Page<>(n, batchSize, false), allowed).getRecords();
                headers.collect(project(k, candidates, false, false));
                if (candidates.size() < batchSize) break;
            }
            orderedIds.addAll(headers.orderedIds());
        }
        // 同一排序窗口内仅对实际页重新展开明细和动态列，保留裁剪前后的对应顺序。
        var ids = orderedIds.stream().skip((long) (input.pageNum() - 1) * input.pageSize()).limit(input.pageSize()).toList();
        if (ids.isEmpty()) return new StockVO.Listing(orderedIds.size(), List.of());
        var docs = documents.selectList(allowed.in(StockDocument::getId, ids)).stream()
                .collect(Collectors.toMap(StockDocument::getId, row -> row));
        check(docs.size() == ids.size(), "筛选结果已变化，请刷新后重新查询");
        return new StockVO.Listing(orderedIds.size(), project(k, ids.stream().map(docs::get).toList(), export, false));
    }

    /** 按查看权限查询 -> 返回裁剪后的单头。 */
    @Transactional(readOnly = true)
    public StockVO.Listing page(StockKind k, Query input) {
        return list(k, input, false, null, new ArrayList<>());
    }

    /** 叠加导出权限 -> 复用本次工作簿独有的表头排序 -> 分页返回可见单据和明细。 */
    StockVO.Listing exportPage(StockKind k, Query input, List<Long> orderedIds) {
        return list(k, input, true, null, orderedIds);
    }

    /** 按查看范围取当前单据 -> 只返回授权投影。 */
    @Transactional(readOnly = true)
    public Map<String, Object> detail(StockKind k, Long id) {
        return project(k, List.of(read(k, id, true)), true, false).getFirst().fields();
    }

    /** 检查卷匹和导出权限 -> 限定已过账 -> 严格校验全部批次。 */
    @Transactional(readOnly = true)
    public Map<String, Object> labels(StockKind k, Long id) {
        require(k, "export");
        require(k == roll && authorized(k, "status") && authorized(k, "lines") && authorized(k, "barcode"));
        // 只对当前范围内的卷匹登记打印。
        var doc = read(k, id, true);
        check(POSTED.equals(doc.status), "仅已过账的卷匹登记可打印卷标");
        return project(k, List.of(doc), true, true).getFirst().fields();
    }

    /** 核验导入或导出身份 -> 写入锁定草稿并复核双仓 -> 按原始行键定位授权动态值。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public StockDocument workbook(StockKind k, Long id, boolean writing) {
        require(k, writing ? "import" : "export");
        // 明细动态列导入预览与最终保存一致，缺报工转入权时不读取草稿。
        if (k == selfin && writing) require(k, "transfer");
        require(authorized(k, "lines"));
        // 导入预览不得使用人员关联附带的只读范围。
        var doc = writing ? lockDocuments(k, List.of(id), null).getFirst() : read(k, id, true);
        if (writing) {
            require(k, "update");
            require(authorized(k, "status") && fields.canEdit(k.resource, "lines"));
            check(DRAFT.equals(doc.status), "只有草稿可以导入明细动态列");
            checkManualEdit(doc);
            warehouses(doc);
        }
        doc.lines = children(id);
        if (writing && requiresTransfer(k, doc.lines)) require(k, "transfer");
        verifyStored(k, doc, doc.lines);
        design.fillRows(k.resource, id, "lines", doc.lines, StockLine::getId);
        return doc;
    }

    /** 按原操作范围取单 -> 在外发前严格校验关联来源。 */
    @Transactional(readOnly = true)
    public Map<String, Object> webhook(StockKind k, Long id) {
        return webhook(k, id, Set.of());
    }

    /** 检查行组与合计映射 -> 复核原操作范围 -> 逐行校验已配置的静态来源。 */
    @Transactional(readOnly = true)
    public Map<String, Object> webhook(StockKind k, Long id, Set<String> paths) {
        if (paths.stream().anyMatch(path -> path.equals("lines") || path.startsWith("lines."))) {
            require(authorized(k, "lines"));
        }
        if (paths.contains("totalQuantity")) require(authorized(k, "totalQuantity") && authorized(k, "unit"));
        return project(k, List.of(read(k, id, false)), true, true, paths).getFirst().fields();
    }

    /** 从当前单据的已登记字段查找路径 -> 忽略不适用的商品维度 -> 逐行验证关联权限。 */
    void verifyMappings(StockKind k, StockLine row, Set<String> paths) {
        for (var path : paths) {
            // 动态字段由设计服务校验；明细主键仅依赖明细组和本行可见性。
            if ("totalQuantity".equals(path)) require(references.canSeeDimension(k, row, "unit"));
            if (!path.startsWith("lines.") || path.equals("lines.id") || path.startsWith("lines.rowExtensions.")) continue;
            // 关联名称和关联键共用授权，不从外部路径读实体属性。
            String key = path.substring("lines.".length());
            if (key.endsWith("Name")) key = key.substring(0, key.length() - 4) + "Id";
            require((k.columns.contains(key) || k.derived.contains(key)) && authorized(k, key));
            // 成品行的物料规格、物料行的成品尺码及 PO 天然为空，不能将其当作越权。
            if (row.materialId == null && "spec".equals(key) ||
                    row.styleId == null && ("size".equals(key) || "po".equals(key))) continue;
            require(references.canSeeDimension(k, row, key));
        }
    }

    /** 检查状态和单据范围 -> 按单头查询变更摘要。 */
    public List<StockVO.History> history(StockKind k, Long id) {
        require(authorized(k, "status"));
        return audit.history(read(k, id, true).id);
    }

    /** 领料通知详情只读追溯，按调入仓定位有效调拨，再叠加调出仓、部门、创建人及单号授权。 */
    public List<String> noticeTransfers(Long noticeId, Long targetWarehouseId) {
        if (!granted("stock:transfer:query") || !authorized(transfer, "number") || !authorized(transfer, "status")
                || !authorized(transfer, "warehouseId") || !authorized(transfer, "targetWarehouseId")) return List.of();
        var query = criteria(transfer).select(StockDocument::getNumber)
                .eq(StockDocument::getTargetWarehouseId, targetWarehouseId).eq(StockDocument::getNoticeAllotId, noticeId)
                .ne(StockDocument::getStatus, VOID).orderByAsc(StockDocument::getId);
        return documents.selectList(scoped(transfer, query, true)).stream().map(row -> row.number).toList();
    }

    /** 去除首尾空白 -> 按白名单字段的目标类型校验范围 -> 转换或拒绝。 */
    static Object parse(Class<?> type, String value, String key) {
        if (value == null || value.isBlank()) return null;
        // 空值与空白在入口统一解释为显式清空。
        String raw = value.strip();
        try {
            if (type == Long.class) {
                // 关联主键不得使用零值占位。
                long id = Long.parseLong(raw);
                check(id > 0, "关联标识无效");
                return id;
            }
            if (type == LocalDate.class) {
                // 业务日期限制在数据库可表示的年份。
                var day = LocalDate.parse(raw);
                check(day.getYear() >= 1000 && day.getYear() <= 9999, "日期不在支持的年份内");
                return day;
            }
            if (type == BigDecimal.class) {
                check(raw.matches("-?[0-9]{1,26}(\\.[0-9]{1,10})?"), "数值最多 26 位整数和 10 位小数");
                // 直接解析十进制原文，拒绝浮点精度损失。
                var number = new BigDecimal(raw);
                check("quantity".equals(key) || number.signum() >= 0, "价格和库存上限不可为负数");
                return number;
            }
            // 长度与各列物理容量保持一致。
            int max = switch (key) {
                case "remark", "reason", "lineRemark" -> 500;
                case "batch", "barcode" -> 200;
                default -> 255;
            };
            check(raw.length() <= max, "文本过长，请缩短至 " + max + " 字符以内");
            return raw;
        } catch (NumberFormatException | DateTimeException e) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "请核对日期及关联资料");
        }
    }

    /** 区分单头和明细 -> 逐键核对操作和字段权限 -> 按实际类型赋值。 */
    private void patch(StockKind k, Object target, Map<String, String> fieldsToSet, boolean add) {
        // 单头和明细不能互相借用列权限。
        var keys = target instanceof StockDocument ? k.headers : k.columns;
        // 目标类型由实体定义，提交内容不能指定。
        var bean = new BeanWrapperImpl(target);
        for (var entry : fieldsToSet.entrySet()) {
            // 先验证白名单再读取属性，避免接受嵌套路径或受控字段。
            var key = entry.getKey();
            require(keys.contains(key) && authorized(k, key) && fields.canEdit(k.resource + (add ? "Create" : ""), key));
            bean.setPropertyValue(key, parse(bean.getPropertyType(key), entry.getValue(), key));
        }
    }

    /** 按行主键匹配旧值 -> 核对变更和删除权限 -> 按当前顺序合并，缺省保留整组。 */
    private List<StockLine> merge(StockKind k, StockUpdateDTO input, List<StockLine> stored, boolean add) {
        if (input.getLines() == null) {
            check(!add, "请填写单据明细");
            return stored;
        }
        require(authorized(k, "lines") && fields.canEdit(k.resource + (add ? "Create" : ""), "lines"));
        // 逐行消耗旧键，剩余部分视为用户请求删除。
        var existing = stored.stream().collect(Collectors.toMap(StockLine::getId, v -> v));
        // 按本次请求中的行序存储，禁止客户端覆盖只读序号。
        List<StockLine> result = new ArrayList<>();
        for (var item : input.getLines()) {
            // 新行没有旧键，已有行必须在本单内唯一命中。
            var previous = item.getId() == null ? null : existing.remove(item.getId());
            check(item.getId() == null || previous != null, "明细行重复或不属于当前单据");
            // 合并到副本，来源与历史校验仍能读取修改前的实体。
            var row = new StockLine();
            if (previous != null) {
                BeanUtils.copyProperties(previous, row);
                checkReplacement(previous, item.getValues());
            }
            // 盘点标记独立消费，不进入可写业务字段集合。
            var changes = new LinkedHashMap<>(item.getValues());
            if (k == count) snapshot(row, changes);
            patch(k, row, changes, add);
            if (k.receipt() && (k == selfin || row.styleId != null) && row.skuId == null) {
                check(previous != null && previous.skuId == null && Objects.equals(previous.styleId, row.styleId)
                        && Objects.equals(previous.progressId, row.progressId) && Objects.equals(previous.color, row.color)
                        && Objects.equals(previous.size, row.size), "新成品入库请先选择货品规格");
            }
            // 不允许仅靠修改来源字段把旧行受限数量转给另一个来源。
            if (previous != null && k.finishedOnly() && (!Objects.equals(previous.sourceLineId, row.sourceLineId)
                    || !Objects.equals(previous.salesLineId, row.salesLineId)
                    || !Objects.equals(previous.lotId, row.lotId))) {
                require(authorized(k, "quantity") && fields.canEdit(k.resource, "quantity"));
                if (k == sale && previous.price != null) require(authorized(k, "price") && fields.canEdit(k.resource, "price"));
            }
            // 手填维度与选择器遵守同一来源授权，禁止通过置空隐藏值绕过原商品的字段权限。
            if (!k.lot() && k != selfin) {
                // 只对非空的目标维度验权，允许选填字段留空。
                var current = new BeanWrapperImpl(row);
                // 清空旧维度时仍须复核原商品字段来源。
                var old = previous == null ? null : new BeanWrapperImpl(previous);
                for (var key : changes.keySet()) {
                    if (old != null && old.getPropertyValue(key) != null) require(references.canSeeDimension(k, previous, key));
                    if (current.getPropertyValue(key) != null) require(references.canSeeDimension(k, row, key));
                }
            }
            row.sequence = result.size() + 1;
            row.rowExtensions = item.getRowExtensions();
            result.add(row);
        }
        // 删除整行须有原行已填列的修改权限，不能用删除行绕过字段权限。
        for (var deleted : existing.values()) {
            // 仅核对原记录中非空的可写列。
            var bean = new BeanWrapperImpl(deleted);
            require(k.columns.stream().filter(key -> bean.getPropertyValue(key) != null)
                    .allMatch(key -> authorized(k, key) && fields.canEdit(k.resource, key)
                            && references.canSeeDimension(k, deleted, key)));
        }
        return result;
    }

    /** 提取批次事件标记 -> 同一批次保留原值，新批次清除旧账面 -> 交库存引擎校验。 */
    static void snapshot(StockLine row, Map<String, String> changes) {
        // 盘点标记只作为并发条件，禁止按业务字段赋值。
        var mark = changes.remove("eventMark");
        // 禁止通过仅改事件版本绕过期间库存变动检查。
        boolean changed = row.id == null || changes.containsKey("lotId") &&
                !Objects.equals(row.lotId, parse(Long.class, changes.get("lotId"), "lotId"));
        if (!changed && mark == null) return;
        check(mark != null && mark.matches("[0-9]{1,19}"), "请重新选择盘点批次以核对账面数量");
        try {
            // 允许零表示尚无流水，超出长整型范围按无效标记处理。
            long value = Long.parseLong(mark);
            if (changed) {
                row.eventMark = value;
                row.bookQuantity = null;
                row.difference = null;
            } else check(Objects.equals(row.eventMark, value), "盘点期间库存已变动，请重新盘点");
        } catch (NumberFormatException e) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "请重新选择盘点批次");
        }
    }

    /** 比较原商品 -> 换款或换料时要求已填维度显式重新提交。 */
    static void checkReplacement(StockLine old, Map<String, String> changes) {
        // 从旧款号切换为物料同样视为换款。
        boolean style = changes.containsKey("styleId") &&
                !Objects.equals(old.styleId, parse(Long.class, changes.get("styleId"), "styleId"));
        // 从旧物料切换为款号同样视为换料。
        boolean material = changes.containsKey("materialId") &&
                !Objects.equals(old.materialId, parse(Long.class, changes.get("materialId"), "materialId"));
        if (style || material) {
            check((old.color == null || changes.containsKey("color")) && (old.size == null || changes.containsKey("size"))
                    && (old.spec == null || changes.containsKey("spec")) && (old.po == null || changes.containsKey("po")),
                    "更换商品时须同时更新已填写的 PO、颜色、尺码和规格，请核对字段权限");
        }
    }

    /** 核对必填和商品归属 -> 逐行舍入金额 -> 全部定价时汇总并校验精度。 */
    static void calculate(StockKind k, StockDocument doc, List<StockLine> rows) {
        check(!rows.isEmpty() && rows.size() <= 500, "请填写 1 至 500 条明细");
        // 必填项仅取当前单据枚举配置。
        var header = new BeanWrapperImpl(doc);
        for (var key : k.required) {
            if (k.headers.contains(key)) check(header.getPropertyValue(key) != null, "请补齐单头必填项");
        }
        // 实盘汇总用实点量，调整汇总按带符号的发生量。
        var quantity = ZERO;
        // 先按行舍入再相加，和导出行金额一致。
        var total = ZERO;
        // 没有价格列或任何一行价格未知时不输出合计金额。
        boolean priced = k.priced();
        for (var line : rows) {
            // 明细必填校验在原值和授权变更合并后进行。
            var item = new BeanWrapperImpl(line);
            for (var key : k.required) {
                if (k.columns.contains(key)) check(item.getPropertyValue(key) != null, "请补齐明细必填项");
            }
            if (!k.lot() && k != selfin) {
                check((line.materialId == null) != (line.styleId == null), "每行只能选择一种物料或一个成品款号");
                check(line.styleId == null || line.spec == null, "成品请填写尺码而非物料规格");
                if (line.materialId != null) {
                    check(line.size == null && line.po == null, "物料不能填写成品 PO 或尺码");
                    // 物料批次需同步到共用台账，按台账支持的长度前置校验。
                    check((line.spec == null || line.spec.length() <= 200) && (line.color == null || line.color.length() <= 200),
                            "物料颜色和规格不能超过 200 个字符");
                }
            }
            quantity = quantity.add(line.quantity);
            check(line.price == null || k.priced() && line.price.signum() >= 0, "单价无效");
            line.amount = line.price == null ? null : line.quantity.multiply(line.price).setScale(10, RoundingMode.HALF_UP);
            if (line.amount == null) {
                priced = false;
            } else {
                check(line.amount.precision() <= 36, "行金额超出范围");
                total = total.add(line.amount);
            }
        }
        check(quantity.setScale(10).precision() <= 36 && total.setScale(10).precision() <= 36, "合计超出范围");
        doc.totalQuantity = quantity;
        doc.totalAmount = priced ? total : null;
    }

    /** 跳过不存在的目标仓 -> 对实际仓库同时核对查询和操作范围。 */
    private void warehouse(Long id) {
        if (id == null) return;
        // 仅有仓库查看权时不能建单、释放或冲销。
        var scope = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE);
        require(references.canSeeWarehouse(id) && (scope.kind() == ResolvedDataScope.Kind.ALL
                || scope.kind() == ResolvedDataScope.Kind.WAREHOUSES && scope.warehouseIds().contains(id)));
    }

    /** 核对原仓 -> 调拨时再核对目标仓。 */
    private void warehouses(StockDocument doc) {
        warehouse(doc.warehouseId);
        warehouse(doc.targetWarehouseId);
    }

    /** 先核对单位缺失 -> 仅相同单位的行允许合计。 */
    static boolean singleUnit(List<StockLine> rows) {
        if (rows.isEmpty()) return false;
        var unit = rows.getFirst().unit;
        return unit != null && !unit.isBlank() && rows.stream().allMatch(row -> unit.equals(row.unit));
    }

    /** 执行流程：按单据类别和行来源判定 -> 直接销售无配货来源时保留原权限入口。 */
    private boolean requiresTransfer(StockKind k, List<StockLine> rows) {
        // 草稿带任一配货行均按转单校验。
        return k == selfin || k == factoryreject || k == salereturn
                || k == sale && rows.stream().anyMatch(row -> row.sourceLineId != null)
                || rows.stream().anyMatch(row -> row.salesLineId != null);
    }

    /** 验证仓库和必填 -> 锁定来源 -> 再锁批次并写流水，失败整笔回滚。 */
    private void verify(StockKind k, StockDocument doc, List<StockLine> rows, String action) {
        warehouses(doc);
        // 普通保存、导入及扩展列批改共用转单授权，审核与过账按独立操作授权。
        if ("save".equals(action) && requiresTransfer(k, rows)) require(k, "transfer");
        if (Set.of("save", "approve", "post").contains(action)) calculate(k, doc, rows);
        // 复核仓库、客户、商品和批次，先按固定顺序锁档案。
        references.verify(k, doc, rows, action);
        // 客户退货必须按当前已过账销售行的价格重算，客户端不能提交或覆盖派生值。
        if (k == salereturn && Set.of("save", "approve", "post").contains(action)) calculate(k, doc, rows);
        // 再由库存引擎锁定实际批次并核对预占和账面。
        engine.verify(k, doc, rows, action);
        if (rows.stream().anyMatch(row -> row.salesLineId != null)) {
            require(authorized(k, "salesLineId"));
            sales.verify(k, doc, rows, action);
        }
        // 计量基准由库存引擎按来源回填，只有在核对完这些基准后才能决定是否使用合计。
        if (Set.of("save", "approve", "post").contains(action) && !singleUnit(rows)) doc.totalQuantity = null;
    }

    /** 复核会话 -> 新单插入，已有单按版本、原状态和范围更新。 */
    private void persist(StockKind k, StockDocument doc, String previous) {
        RequestUtil.verifyCurrentSession();
        if (previous == null) {
            check(documents.insert(doc) == 1, "创建失败，请刷新重试");
            return;
        }
        // 与实体版本的乐观锁条件共同限制并发写入。
        var q = Wrappers.lambdaUpdate(StockDocument.class).eq(StockDocument::getId, doc.id)
                .eq(StockDocument::getKind, k.name()).eq(StockDocument::getStatus, previous);
        check(documents.update(doc, scopes.update(q, k.scope, StockDocument::getDepartmentId, StockDocument::getCreateBy)) == 1,
                "单据状态、版本或授权已变更，请刷新重试");
    }

    /** 计算删除键 -> 分别插入新行、更新原行 -> 以稳定主键同步动态列。 */
    private void persistLines(StockKind k, StockDocument doc, List<StockLine> stored,
                              List<StockLine> rows, List<Long> oldKeys, boolean add) {
        // 空旧键代表新增行，生成新主键后不应误判成已有行。
        var retained = new HashSet<>(oldKeys);
        // 差集只包含当前单头下已核验过权限的删除行。
        var removed = stored.stream().map(StockLine::getId).filter(id -> !retained.contains(id)).toList();
        if (!removed.isEmpty() && (k == sale || k == salereturn)) statements.guardRemoved(k, removed);
        if (!removed.isEmpty()) check(lines.deleteByIds(removed) == removed.size(), "删除明细时版本已变化");
        for (var row : rows) {
            row.documentId = doc.id;
            if (!retained.contains(row.id)) {
                row.version = 0;
                row.deleted = false;
                check(lines.insert(row) == 1, "新建明细失败");
            } else check(lines.updateById(row) == 1, "明细已变化，请刷新");
        }
        design.saveRows(k.resource, doc.id, "lines", rows, oldKeys, rows.stream().map(StockLine::getId).toList(), add);
    }

    /** 取得建档部门 -> 检查单据的组织范围 -> 初始化草稿和版本。 */
    private StockDocument init(StockKind k) {
        // 建档部门来自当前账号，不能从请求中传入。
        var doc = new StockDocument();
        doc.departmentId = RequestUtil.getRequestUser().getDepartmentId();
        check(doc.departmentId != null, "请先配置建档部门");
        // 拒绝无范围账号和不含本人部门的部门范围。
        var scope = resolver.resolve(k.scope);
        require(switch (scope.kind()) {
            case ALL, SELF_OR_DEPARTMENTS -> true;
            case SELF -> scope.departmentId() == null || Objects.equals(doc.departmentId, scope.departmentId());
            case DEPARTMENTS -> scope.departmentIds().contains(doc.departmentId);
            default -> false;
        });
        doc.kind = k.name();
        doc.status = DRAFT;
        doc.version = 0;
        doc.deleted = false;
        return doc;
    }

    /** 锁定已有草稿或分配新键 -> 合并授权字段并核量 -> 保存头行和扩展 -> 提交后审计。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String save(StockKind k, StockUpdateDTO input, boolean add) {
        return save(k, input, add, null);
    }

    /** 只允许由已锁定通知生成调拨，普通新增与修改请求均不能传入通知键。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String createNoticeTransfer(StockUpdateDTO input, Long noticeId) {
        check(noticeId != null && noticeId > 0, "领料通知无效");
        return save(transfer, input, true, noticeId);
    }

    /** 校验字段权限和版本、锁定批次并保存，智能调拨也必须通过全部原库存约束。 */
    private String save(StockKind k, StockUpdateDTO input, boolean add, Long noticeId) {
        require(k, add ? "add" : "update");
        require(authorized(k, "status"));
        check(add ? input.getId() == null && input.getVersion() == null : input.getId() != null && input.getVersion() != null,
                "请核对单据标识和版本");
        // 仅修改时读取原单，组织和仓库权限均按操作范围复核。
        var previous = add ? null : lockDocuments(k, List.of(input.getId()), input).getFirst();
        // 新单使用当前部门，原单复制到独立实体供设计校验比较前后值。
        var doc = add ? init(k) : new StockDocument();
        if (add) {
            doc.noticeAllotId = noticeId;
            doc.id = ids.nextLongId();
        } else {
            checkManualEdit(previous);
            check(DRAFT.equals(previous.status) && Objects.equals(previous.version, input.getVersion()), "只允许修改当前版本的草稿");
            warehouses(previous);
            BeanUtils.copyProperties(previous, doc);
        }
        patch(k, doc, input.getValues(), add);
        // 以锁定的单头为边界获取原始行，防止跨单写入。
        var stored = add ? List.<StockLine>of() : children(doc.id);
        if (!add) {
            // 解除配货或删除全部承接行也需要转单权。
            if ((k == sale || k == allocate) && requiresTransfer(k, stored)) require(k, "transfer");
            verifyStored(k, previous, stored);
        }
        // 按提交的行主键合并，无写权字段保持原值。
        var rows = merge(k, input, stored, add);
        // 在生成行主键之前保留与动态列一一对应的旧行标识。
        var oldKeys = rows.stream().map(StockLine::getId).toList();
        for (var row : rows) {
            if (row.id == null) row.id = ids.nextLongId();
            row.documentId = doc.id;
        }
        // 新建没有原单可预读，需要在来源校验和分配单号之前锁定本单的仓库。
        if (add) {
            check(doc.warehouseId != null && (k != transfer || doc.targetWarehouseId != null), "请先选择仓库");
            references.lockWarehouses(k, k == transfer ? List.of(doc.warehouseId, doc.targetWarehouseId) : List.of(doc.warehouseId));
        }
        // 设计必填和自定义校验不替代固有的业务约束。
        design.validateRequired(k.resource, doc, previous);
        // 业务编号仅由服务端首次创建时分配，修改不得变更。
        if (add) doc.number = numbers.generateOrderNo(k.number);
        // 新批号和盘点快照依赖真实单号与行主键，必须先核量再持久化。
        verify(k, doc, rows, "save");
        // 头、行、扩展字段按父子关系落库，任一步失败均回滚。
        persist(k, doc, add ? null : DRAFT);
        if (input.getLines() != null) persistLines(k, doc, stored, rows, oldKeys, add);
        design.save(k.resource, doc.id, input.getExtensions(), add);
        // 提交后再发布摘要，不向通用日志交付表单原文。
        audit.record(doc, add ? "add" : "update", add ? null : DRAFT);
        log.info("{} - 保存草稿, id: {}", k.title, doc.id);
        return doc.id.toString();
    }

    /** 核对操作目录 -> 检查原状态 -> 返回唯一允许的目标状态。 */
    static String next(StockKind k, String status, String action) {
        check(k.transitions().contains(action), "当前单据不支持此操作");
        // 关闭、恢复仅在配货动作目录内，作废后只能删除。
        String next = switch (action) {
            case "approve" -> DRAFT.equals(status) ? APPROVED : null;
            case "unapprove" -> APPROVED.equals(status) ? DRAFT : null;
            case "post" -> APPROVED.equals(status) ? POSTED : null;
            case "reverse" -> POSTED.equals(status) ? APPROVED : null;
            case "close" -> POSTED.equals(status) ? CLOSED : null;
            case "reopen" -> CLOSED.equals(status) ? POSTED : null;
            case "void" -> DRAFT.equals(status) || APPROVED.equals(status) ? VOID : null;
            case "delete" -> DRAFT.equals(status) || VOID.equals(status) ? status : null;
            default -> null;
        };
        check(next != null, "单据当前状态不允许此操作");
        return next;
    }

    /** 核对独立操作权限 -> 锁单验版本 -> 处理库存并保存状态或删除 -> 登记审计。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String transition(StockKind k, String action, StockUpdateDTO.Transition input) {
        check(k.transitions().contains(action), "当前单据不支持此操作");
        require(k, action);
        require(authorized(k, "status"));
        // 状态变更只走原操作范围，不使用人员关联。
        var doc = lockDocuments(k, List.of(input.id()), null).getFirst();
        check(Objects.equals(doc.version, input.version()), "单据版本已更新，请刷新");
        // 持久化及审计均须使用加锁后核对的原状态。
        String previous = doc.status;
        // 状态由服务端推导，禁止直接提交目标状态。
        String target = next(k, previous, action);
        // 所有智能调拨动作均复核通知。撤销只按历史来源检查授权，不以仓库开关阻断释放。
        if (k == transfer && doc.noticeAllotId != null) {
            boolean releasing = Set.of("unapprove", "reverse", "void", "delete").contains(action);
            notices.getObject().guardAllot(doc.noticeAllotId, doc.warehouseId, doc.targetWarehouseId, releasing);
            check(!"unapprove".equals(action), "智能调拨单不能反审核，已过账时请先冲销，再作废调拨单");
        }
        // 库存引擎按持久化明细过账，不能在审批请求中附带行值。
        var rows = children(doc.id);
        // 冲销与过账共用同一锁顺序，删除还须排除已有流水的单据。
        if ((k == sale || k == salereturn) && Set.of("reverse", "unapprove", "delete", "void").contains(action)) {
            statements.guardStock(doc, "delete".equals(action));
        }
        verify(k, doc, rows, action);
        if ("delete".equals(action)) {
            RequestUtil.verifyCurrentSession();
            // 删除时将原状态和版本与授权范围同时纳入条件。
            var q = Wrappers.lambdaQuery(StockDocument.class).eq(StockDocument::getId, doc.id)
                    .eq(StockDocument::getVersion, doc.version).eq(StockDocument::getKind, k.name())
                    .eq(StockDocument::getStatus, previous);
            check(documents.delete(scopes.query(q, k.scope, StockDocument::getDepartmentId, StockDocument::getCreateBy)) == 1,
                    "当前版本无法删除，请刷新重试");
        } else {
            doc.status = target;
            persist(k, doc, previous);
        }
        // 事务提交时记录已锁定的前值和实际执行的操作。
        audit.record(doc, action, previous);
        log.info("{} - {}, id: {}", k.title, action, doc.id);
        return doc.id.toString();
    }
}
