package com.diluxue.diplus.boot.module.business.mps.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.context.AuditContextHolder;
import com.diluxue.diplus.base.module.support.audit.event.AuditChangeSourceTypeEnum;
import com.diluxue.diplus.base.module.support.audit.event.AuditFieldChange;
import com.diluxue.diplus.base.module.support.audit.event.DataChangeAuditEventCommand;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.mps.dao.MpsSampleDao;
import com.diluxue.diplus.boot.module.business.mps.domain.dto.MpsSampleAddDTO;
import com.diluxue.diplus.boot.module.business.mps.domain.dto.MpsSampleQueryDTO;
import com.diluxue.diplus.boot.module.business.mps.domain.dto.MpsSampleUpdateDTO;
import com.diluxue.diplus.boot.module.business.mps.domain.dto.MpsSampleUpdateDTO.Action;
import com.diluxue.diplus.boot.module.business.mps.domain.dto.MpsSampleUpdateDTO.Batch;
import com.diluxue.diplus.boot.module.business.mps.domain.dto.MpsSampleUpdateDTO.Returns;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsSampleEntity;
import com.diluxue.diplus.boot.module.business.mps.domain.vo.MpsSampleVO;
import com.diluxue.diplus.boot.module.business.mps.domain.vo.MpsSampleVO.Lot;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockReferences;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsSampleEntity.*;
import static java.math.BigDecimal.ONE;
import static java.math.BigDecimal.ZERO;

/**
 * 制单成品的样衣借还。草稿不占用库存或归还额度，审核和反审核与库存过账、冲销同事务。
 * @author Codex
 * @since 2026/12/31
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MpsSampleService extends ServiceImpl<MpsSampleDao, MpsSampleEntity> implements PageRecords.ReferenceSource {
    /** 原始单据按独立建档范围授权，成品来源另行核实。 */
    private static final DataScopeTypeEnum SCOPE = DataScopeTypeEnum.MPS_SAMPLE;
    /** 台账资源名。 */
    private static final String MAIN = "mpsSample";
    /** 候选项上限。 */
    private static final int LIMIT = 100;
    /** 批量复核来源，避免生成过长的来源查询。 */
    private static final int CHUNK = 400;
    private final FieldAccess fields;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final PageDesignService design;
    private final StockService stock;
    private final StockReferences references;
    private final UserDao users;
    private final BizNoUtil numbers;
    private final AuditEventPublisher publisher;

    /** 参数或业务状态不满足要求时，整笔事务撤回。 */
    private static void check(boolean ok, String message) {
        if (!ok) throw new BusinessException(UserErrorCode.PARAM_ERROR, message);
    }

    /** 不区分缺少权限、来源被移出范围和不存在。 */
    private static void permit(boolean ok) {
        if (!ok) throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对制单样衣账、来源范围及字段权限");
    }

    /** 使用当前账号和开放应用的实际交集。 */
    private static boolean granted(String key) {
        var user = RequestUtil.getRequestUser();
        var grants = RequestUtil.getUserPermission();
        return user != null && (Boolean.TRUE.equals(user.getAdministratorFlag())
                || grants != null && grants.getPermissionList() != null && grants.getPermissionList().contains(key));
    }

    /** 原始业务接口、动态引用和库存回调执行同一授权检查。 */
    private void require(String action) {
        permit(granted("mps:sample:query") && granted("mps:sample:" + action));
        if (!"query".equals(action)) permit(view("kind", "status"));
    }

    /** 归还量只在借出单有意义，剩余数不得间接泄漏已还数或借出量。 */
    private boolean authorized(String key) {
        if (!fields.canView(MAIN, key)) return false;
        return switch (key) {
            case "inspection" -> fields.canView(MAIN, "purpose");
            case "returnedQuantity" -> fields.canView(MAIN, "kind");
            case "remainingQuantity" -> view("returnedQuantity", "quantity");
            default -> true;
        };
    }

    /** 同时检查一组关联字段。 */
    private boolean view(String... keys) {
        return Arrays.stream(keys).allMatch(this::authorized);
    }

    /** 归还单的来源和新增字段使用新增授权。 */
    private void writable(String... keys) {
        permit(view(keys));
        for (var key : keys) fields.requireEdit(MAIN + "Create", key);
    }

    /** 只读人员、仓库及成品必须通过各自的业务授权。 */
    private void sources() {
        RequestUtil.requireOpenRoute("GET /openapi/stock/otherout/options/{field}");
        RequestUtil.requireOpenRoute("GET /openapi/mps/order/{id}");
        require("query");
        permit(granted("stock:otherout:query") && granted("stock:finished:query")
                && granted("basic:warehouse:query") && granted("mps:order:query"));
    }

    /** 仅主表扩展，通用入口不允许改动样衣单。 */
    @Override
    public Set<PageModule> referenceModules() {
        return Set.of(PageModule.mpsSample);
    }

    /** 已授权的原单和成品范围共同决定动态引用可见性。 */
    @Override
    public Collection<Long> referenceIds(PageModule module, List<Long> ids) {
        permit(module == PageModule.mpsSample);
        RequestUtil.requireOpenRoute("GET /openapi/mps/sample/{id}");
        sources();
        if (ids.isEmpty()) return List.of();
        var rows = super.list(criteria(false).in(MpsSampleEntity::getId, ids));
        return visible(rows).keySet();
    }

    /**
     * 开放来源回查和重放只确认本次身份仍有权使用原单。沿用建单所需的库存、制单及字段权限。
     * @param id 网关按当前应用、执行人和来源标识取得的样衣单主键
     * @return 样衣单及原成品批次仍在当前业务范围内
     */
    @Transactional(readOnly = true, isolation = Isolation.READ_COMMITTED)
    public boolean visibleSource(Long id) {
        if (id == null || id <= 0) return false;
        try {
            sources();
            var rows = super.list(criteria(false).eq(MpsSampleEntity::getId, id));
            return visible(rows).containsKey(id);
        } catch (BusinessException ex) {
            if (ex.getErrorCode() != UserErrorCode.NO_PERMISSION) throw ex;
            RequestUtil.verifyCurrentSession();
            return false;
        }
    }

    /** 写入和跨单引用不使用人员额外查看范围。 */
    private LambdaQueryWrapper<MpsSampleEntity> criteria(boolean display) {
        var q = Wrappers.lambdaQuery(MpsSampleEntity.class);
        return display ? scopes.read(q, SCOPE, MpsSampleEntity::getDepartmentId)
                : scopes.query(q, SCOPE, MpsSampleEntity::getDepartmentId);
    }

    /** 以批次的真实制单、款号、规格、库位与色码复核存档归属。 */
    static boolean sameLot(MpsSampleEntity row, Lot lot) {
        return lot != null && Objects.equals(row.getLotId(), lot.value())
                && Objects.equals(row.getWarehouseId(), lot.warehouseId())
                && Objects.equals(row.getMpsLineId(), lot.mpsLineId())
                && Objects.equals(row.getStyleId(), lot.styleId())
                && Objects.equals(row.getSkuId(), lot.skuId())
                && Objects.equals(row.getBinId(), lot.binId()) && Objects.equals(row.getPo(), lot.po())
                && Objects.equals(row.getColor(), lot.color()) && Objects.equals(row.getSize(), lot.size());
    }

    /** 从总数中一并移除当前无权查看的制单、款号、批次和仓库。 */
    private Map<Long, Lot> visible(List<MpsSampleEntity> rows) {
        var result = new LinkedHashMap<Long, Lot>();
        for (int start = 0; start < rows.size(); start += CHUNK) {
            var part = rows.subList(start, Math.min(start + CHUNK, rows.size()));
            var ids = part.stream().map(MpsSampleEntity::getLotId).collect(Collectors.toSet());
            var lots = references.sampleLots(null, ids, false);
            for (var row : part) {
                var lot = lots.get(row.getLotId());
                if (sameLot(row, lot)) result.put(row.getId(), lot);
            }
        }
        return result;
    }

    /**
     * 分页按表头及动态条件查出候选，先核实实际来源，再计算总数和本页。
     * @param query 样衣账查询条件
     * @return 仅包含当前仍可查看的单据
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PageResult<MpsSampleVO> queryPage(MpsSampleQueryDTO query) {
        sources();
        var q = criteria(true);
        check(query.getSortItemList() == null || query.getSortItemList().isEmpty(), "请使用表头排序");
        if (query.getKeyword() != null && !query.getKeyword().isBlank()) {
            permit(view("number"));
            q.like(MpsSampleEntity::getNumber, query.getKeyword().strip());
        }
        if (query.getKind() != null) {
            permit(view("kind"));
            q.eq(MpsSampleEntity::getKind, query.getKind());
        }
        if (query.getStatus() != null) {
            permit(view("status"));
            q.eq(MpsSampleEntity::getStatus, query.getStatus());
        }
        var start = query.getStartDate();
        var end = query.getEndDate();
        if (start != null || end != null) {
            permit(view("date"));
            check(start == null || end == null || !start.isAfter(end), "请核对业务日期区间");
            q.ge(start != null, MpsSampleEntity::getDate, start).le(end != null, MpsSampleEntity::getDate, end);
        }
        query.applyHeaders(q, this::authorized);
        design.restrict(q, MAIN, query.getExtensionFilter());
        // 分段读取稳定排序下的归属键，无权读取的单据不占页、不入总数。
        var page = PageUtil.<MpsSampleEntity>convert2PageQuery(query);
        long first = page.offset();
        long total = 0;
        var selected = new LinkedHashMap<Long, Lot>();
        q.select(MpsSampleEntity::getId, MpsSampleEntity::getLotId, MpsSampleEntity::getWarehouseId,
                MpsSampleEntity::getMpsLineId, MpsSampleEntity::getStyleId, MpsSampleEntity::getSkuId,
                MpsSampleEntity::getBinId, MpsSampleEntity::getPo, MpsSampleEntity::getColor, MpsSampleEntity::getSize);
        for (long offset = 0; ; offset += CHUNK) {
            var part = super.list(q.clone().last("LIMIT " + CHUNK + " OFFSET " + offset));
            for (var row : visible(part).entrySet()) {
                if (total++ >= first && selected.size() < page.getSize()) selected.put(row.getKey(), row.getValue());
            }
            if (part.size() < CHUNK || !page.searchCount() && selected.size() == page.getSize()) break;
        }
        page.setTotal(page.searchCount() ? total : 0);
        if (selected.isEmpty()) return PageUtil.convert2PageResult(page, List.of());
        var byId = super.list(criteria(true).in(MpsSampleEntity::getId, selected.keySet())).stream()
                .collect(Collectors.toMap(MpsSampleEntity::getId, Function.identity()));
        var rows = selected.keySet().stream().map(byId::get).filter(Objects::nonNull).toList();
        return PageUtil.convert2PageResult(page, project(rows, selected));
    }

    /** 详情同样复核当前可见范围和真实来源。 */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public MpsSampleVO queryDetail(Long id) {
        sources();
        var rows = super.list(criteria(true).eq(MpsSampleEntity::getId, id));
        var lots = visible(rows);
        permit(lots.containsKey(id));
        return project(rows, lots).getFirst();
    }

    /** 已存借出单号仅在本单和原借出单均可见时展示。 */
    private Map<Long, String> sourceNames(List<MpsSampleEntity> rows) {
        if (!view("sourceId")) return Map.of();
        var ids = rows.stream().map(MpsSampleEntity::getSourceId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) return Map.of();
        var sources = super.list(criteria(true).in(MpsSampleEntity::getId, ids).eq(MpsSampleEntity::getKind, LOAN));
        var allowed = visible(sources);
        return sources.stream().filter(row -> allowed.containsKey(row.getId()))
                .collect(Collectors.toMap(MpsSampleEntity::getId, MpsSampleEntity::getNumber));
    }

    /** 成品库存单不经过样衣账转授，只有目标单可读时显示单号和主键。 */
    private Map<Long, String> stockNames(List<MpsSampleEntity> rows) {
        if (!view("stockId")) return Map.of();
        var result = new HashMap<Long, String>();
        for (var kind : List.of(LOAN, RETURN)) {
            var ids = rows.stream().filter(row -> kind.equals(row.getKind())).map(MpsSampleEntity::getStockId)
                    .filter(Objects::nonNull).collect(Collectors.toSet());
            if (!ids.isEmpty()) result.putAll(stock.sampleNumbers(LOAN.equals(kind) ? StockKind.otherout : StockKind.otherin, ids));
        }
        return result;
    }

    /** 只投影当前允许引用的人员，历史人员可停用，不允许根据编造的主键回显姓名。 */
    private Map<Long, String> employeeNames(List<MpsSampleEntity> rows) {
        if (rows.isEmpty() || !employeeAllowed()) return Map.of();
        var ids = rows.stream().map(MpsSampleEntity::getEmployeeId).collect(Collectors.toSet());
        return users.selectList(employeeQuery(false).in(UserEntity::getId, ids)).stream()
                .collect(Collectors.toMap(UserEntity::getId, UserEntity::getRealName));
    }

    /** 字段序列化继续由全局字段权限执行，跨单据标签和件数派生值先复核关联权限。 */
    private List<MpsSampleVO> project(List<MpsSampleEntity> rows, Map<Long, Lot> lots) {
        var stocks = stockNames(rows);
        var sources = sourceNames(rows);
        var employees = employeeNames(rows);
        var result = new ArrayList<MpsSampleVO>();
        for (var doc : rows) {
            var lot = lots.get(doc.getId());
            permit(sameLot(doc, lot));
            var out = BeanUtil.copy(doc, MpsSampleVO.class);
            if (!view("inspection")) out.setInspection(null);
            out.setLotName(lot.lotName());
            out.setMpsLineName(lot.mpsLineName());
            out.setStyleName(lot.styleName());
            out.setSkuName(lot.skuName());
            out.setWarehouseName(lot.warehouseName());
            out.setBinName(lot.binName());
            out.setEmployeeName(employees.get(doc.getEmployeeId()));
            if (out.getEmployeeName() == null) out.setEmployeeId(null);
            if (doc.getSourceId() != null && sources.containsKey(doc.getSourceId())) {
                if (view("number")) out.setSourceName(sources.get(doc.getSourceId()));
            } else out.setSourceId(null);
            if (doc.getStockId() != null) out.setStockName(stocks.get(doc.getStockId()));
            if (out.getStockName() == null) out.setStockId(null);
            if (!LOAN.equals(doc.getKind()) || !view("returnedQuantity")) out.setReturnedQuantity(null);
            if (LOAN.equals(doc.getKind()) && view("remainingQuantity")) out.setRemainingQuantity(remaining(doc));
            result.add(out);
        }
        design.fill(MAIN, result);
        return result;
    }

    /** 人员仅按系统用户真实姓名和可见人员范围选择。 */
    private boolean employeeAllowed() {
        return view("employeeId") && granted("system:user:query") && fields.canView("systemUser", "realName");
    }

    /** 读取人员仅取主键和真实姓名，禁止向样衣账加载账号资料。 */
    private LambdaQueryWrapper<UserEntity> employeeQuery(boolean active) {
        permit(employeeAllowed());
        var q = Wrappers.lambdaQuery(UserEntity.class).select(UserEntity::getId, UserEntity::getRealName)
                .eq(UserEntity::getDeleted, 0).eq(active, UserEntity::getDisabledFlag, false)
                .isNotNull(UserEntity::getRealName).ne(UserEntity::getRealName, "");
        return scopes.query(q, DataScopeTypeEnum.USER, UserEntity::getDepartmentId, UserEntity::getId);
    }

    /** 仓库、人员按原权限和选中值回查，最多返回一百条。 */
    @Transactional(readOnly = true)
    public List<SelectOptionVO> queryOptions(String field, String keyword, Long selectedId) {
        require("query");
        if ("warehouseId".equals(field)) {
            RequestUtil.requireOpenRoute("GET /openapi/stock/otherout/options/{field}");
            permit(view(field) && granted("stock:otherout:query") && granted("basic:warehouse:query"));
            return references.sampleWarehouses(keyword, selectedId).entrySet().stream().limit(LIMIT)
                    .map(entry -> new SelectOptionVO(entry.getKey(), entry.getValue())).toList();
        }
        check("employeeId".equals(field), "请选择借还人员或仓库");
        var q = employeeQuery(true).eq(selectedId != null, UserEntity::getId, selectedId);
        if (keyword != null && !keyword.isBlank()) q.like(UserEntity::getRealName, keyword.strip());
        q.orderByAsc(UserEntity::getRealName, UserEntity::getId).last("LIMIT " + LIMIT);
        return users.selectList(q).stream().map(user -> new SelectOptionVO(user.getId(), user.getRealName())).toList();
    }

    /** 浏览成品只展示可借整件，查询只能匹配允许展示的文字。 */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<Lot> queryLots(Long warehouseId, String keyword, Long selectedId) {
        sources();
        permit(view("warehouseId", "lotId", "mpsLineId", "styleId", "skuId", "color", "size", "quantity"));
        var candidates = references.sampleLots(warehouseId, selectedId == null ? null : Set.of(selectedId), true);
        var text = keyword == null ? "" : keyword.strip().toLowerCase(Locale.ROOT);
        return candidates.values().stream().filter(lot -> lot.available() != null && lot.available().compareTo(ONE) >= 0)
                .filter(this::lotAllowed)
                .filter(lot -> text.isEmpty() || Stream.of(lot.label(), lot.lotName(), lot.mpsLineName(), lot.styleName(),
                        lot.skuName(), lot.color(), lot.size(), lot.po(), lot.binName()).filter(Objects::nonNull)
                        .anyMatch(value -> value.toLowerCase(Locale.ROOT).contains(text))).limit(LIMIT).toList();
    }

    /** 有实际库位、PO 的批次不得泄漏隐藏维度。 */
    private boolean lotAllowed(Lot lot) {
        return (lot.binId() == null || view("binId")) && (lot.po() == null || view("po"));
    }

    /** 草稿及已审单的库存关联必须完整，不按任一孤立字段推断状态。 */
    static void state(MpsSampleEntity row, boolean approved) {
        check(approved ? APPROVED.equals(row.getStatus()) && row.getStockId() != null && row.getStockVersion() != null
                : DRAFT.equals(row.getStatus()) && row.getStockId() == null && row.getStockVersion() == null,
                "样衣单状态或库存关联已变化，请刷新核对");
        check(LOAN.equals(row.getKind()) && row.getSourceId() == null
                || RETURN.equals(row.getKind()) && row.getSourceId() != null, "借还关系异常");
    }

    /** 校验借出和归还单的整件数，库存可用量可以包含不足一件的零头。 */
    static void whole(BigDecimal quantity) {
        check(quantity != null && quantity.signum() > 0 && quantity.stripTrailingZeros().scale() <= 0
                && quantity.compareTo(BigDecimal.TEN.pow(12)) < 0, "样衣件数须为不超过十二位的正整数");
    }

    /** 原借出单是归还额度的唯一来源，草稿不计入已还。 */
    static BigDecimal remaining(MpsSampleEntity loan) {
        whole(loan.getQuantity());
        var returned = loan.getReturnedQuantity();
        check(LOAN.equals(loan.getKind()) && returned != null && returned.signum() >= 0
                && returned.compareTo(loan.getQuantity()) <= 0, "借出和已归还件数异常");
        return loan.getQuantity().subtract(returned);
    }

    /** 锁定原借出单后计算本次归还量，未指定时仅取当前剩余。 */
    static BigDecimal returnQuantity(MpsSampleEntity loan, BigDecimal requested) {
        state(loan, true);
        var available = remaining(loan);
        var quantity = requested == null ? available : requested;
        check(available.signum() > 0 && quantity.compareTo(available) <= 0, "本次归还件数超过未归还件数，请刷新借出单");
        whole(quantity);
        return quantity;
    }

    /** 归还单不得借修改、审核、冲销换批次或绕开同一借出单的额度。 */
    static void verifyReturn(MpsSampleEntity doc, MpsSampleEntity loan, boolean reversing) {
        check(loan != null && RETURN.equals(doc.getKind()) && Objects.equals(loan.getId(), doc.getSourceId())
                && Objects.equals(doc.getWarehouseId(), loan.getWarehouseId()) && Objects.equals(doc.getLotId(), loan.getLotId())
                && Objects.equals(doc.getMpsLineId(), loan.getMpsLineId()) && Objects.equals(doc.getStyleId(), loan.getStyleId())
                && Objects.equals(doc.getSkuId(), loan.getSkuId()) && Objects.equals(doc.getColor(), loan.getColor())
                && Objects.equals(doc.getSize(), loan.getSize()) && Objects.equals(doc.getBinId(), loan.getBinId())
                && Objects.equals(doc.getPo(), loan.getPo()) && Objects.equals(doc.getPurpose(), loan.getPurpose())
                && Objects.equals(doc.getInspection(), loan.getInspection()), "归还单与原借出单不匹配，请刷新核对");
        state(loan, true);
        whole(doc.getQuantity());
        if (reversing) {
            remaining(loan);
            check(loan.getReturnedQuantity().compareTo(doc.getQuantity()) >= 0, "冲销件数超过已归还件数");
        } else returnQuantity(loan, doc.getQuantity());
    }

    /** 拍照不允许携带送检类型，送检类型允许为空。 */
    static void purpose(String purpose, String inspection) {
        check("PHOTO".equals(purpose) && inspection == null || "INSPECTION".equals(purpose)
                && (inspection == null || Set.of("INTERNAL", "EXTERNAL", "HQ").contains(inspection)),
                "请选择拍照或送检，拍照须清空送检类型");
    }

    /** 批量先去重，避免同一张原单或同一条库存重复记账。 */
    static Set<Long> unique(List<Action> actions) {
        check(!actions.isEmpty() && actions.size() <= MpsSampleUpdateDTO.BATCH_LIMIT, "请一次选择一至五张样衣单");
        var ids = new TreeSet<Long>();
        for (var action : actions) {
            check(action.id() != null && action.version() != null && ids.add(action.id()), "样衣单标识或版本缺失，或重复选择同一单据");
        }
        return ids;
    }

    /** 所有目标单和原借出单统一按主键顺序加锁，再复核版本、归属和来源。 */
    private Map<Long, MpsSampleEntity> lock(List<Action> actions) {
        RequestUtil.verifyCurrentSession();
        sources();
        var ids = unique(actions);
        var requested = super.list(criteria(false).select(MpsSampleEntity::getId, MpsSampleEntity::getSourceId)
                .in(MpsSampleEntity::getId, ids));
        permit(requested.size() == ids.size());
        var keys = new TreeSet<>(ids);
        for (var doc : requested) {
            if (doc.getSourceId() == null) continue;
            check(!ids.contains(doc.getSourceId()), "请将原借出单和归还单分开办理");
            keys.add(doc.getSourceId());
        }
        var rows = super.list(criteria(false).in(MpsSampleEntity::getId, keys)
                .orderByAsc(MpsSampleEntity::getId).last("FOR UPDATE"));
        permit(rows.size() == keys.size() && visible(rows).size() == keys.size());
        var byId = rows.stream().collect(Collectors.toMap(MpsSampleEntity::getId, Function.identity()));
        for (var action : actions) {
            var row = byId.get(action.id());
            check(Objects.equals(row.getVersion(), action.version()), "样衣单版本已变化，请刷新重试");
            if (row.getSourceId() != null) permit(byId.containsKey(row.getSourceId()));
        }
        return byId;
    }

    /** 加锁校验在职借还人员，停用不得办理新的借还。反审核不依赖人员仍在职。 */
    private void employee(Long employeeId) {
        permit(employeeId != null && users.selectOne(employeeQuery(true)
                .eq(UserEntity::getId, employeeId).last("FOR SHARE")) != null);
    }

    /** 从产品、制单和库存模块选出同一来源，不能按名称推断批次。 */
    private Lot borrowing(MpsSampleEntity doc) {
        whole(doc.getQuantity());
        permit(view("warehouseId", "lotId", "mpsLineId", "styleId", "skuId", "color", "size", "quantity"));
        var lot = references.sampleLots(doc.getWarehouseId(), Set.of(doc.getLotId()), true).get(doc.getLotId());
        permit(lot != null && lotAllowed(lot));
        check(lot.available() != null && doc.getQuantity().compareTo(lot.available()) <= 0, "成品批次可用量不足，请重新选择批次或核对件数");
        return lot;
    }

    /** 关联资料只能由实际批次确定。 */
    private static void bind(MpsSampleEntity doc, Lot lot) {
        doc.setMpsLineId(lot.mpsLineId());
        doc.setStyleId(lot.styleId());
        doc.setSkuId(lot.skuId());
        doc.setBinId(lot.binId());
        doc.setPo(lot.po());
        doc.setColor(lot.color());
        doc.setSize(lot.size());
    }

    /** 建单部门、单号、状态和额度均由服务端设定。 */
    private void insert(MpsSampleEntity doc, Map<String, List<String>> extensions) {
        doc.setDepartmentId(RequestUtil.getRequestUser().getDepartmentId());
        check(doc.getDepartmentId() != null, "请先配置建单部门");
        var scope = resolver.resolve(SCOPE);
        permit(switch (scope.kind()) {
            case ALL, SELF, SELF_OR_DEPARTMENTS -> true;
            case DEPARTMENTS -> scope.departmentIds().contains(doc.getDepartmentId());
            default -> false;
        });
        doc.setVersion(0);
        doc.setDeleted(false);
        doc.setStatus(DRAFT);
        doc.setReturnedQuantity(ZERO);
        design.validateRequired(MAIN, doc, null);
        doc.setNumber(numbers.generateOrderNo(BizOrderTypeEnum.MPS_SAMPLE));
        check(super.save(doc), "新建样衣单失败");
        design.save(MAIN, doc.getId(), extensions, true);
        audit(doc, LOAN.equals(doc.getKind()) ? "登记借出" : "登记归还", null);
    }

    /** 带实体更新统一交由版本插件递增，状态与授权范围也必须匹配。 */
    private void change(MpsSampleEntity row, String before, String verb) {
        var id = row.getId();
        var q = Wrappers.lambdaUpdate(MpsSampleEntity.class).eq(MpsSampleEntity::getId, id)
                .eq(MpsSampleEntity::getStatus, before);
        row.setId(null);
        check(super.update(row, scopes.update(q, SCOPE, MpsSampleEntity::getDepartmentId)),
                "权限、状态或版本已变化，请刷新重试");
        row.setId(id);
        audit(row, verb, before);
    }

    /** 新建样衣借出草稿，保存档案与当前成品批次，不在草稿阶段扣库存。 */
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public String create(MpsSampleAddDTO input) {
        RequestUtil.verifyCurrentSession();
        sources();
        require("add");
        writable("date", "purpose", "employeeId", "warehouseId", "lotId", "quantity");
        if (input.getInspection() != null) writable("inspection");
        if (input.getRemark() != null) writable("remark");
        purpose(input.getPurpose(), input.getInspection());
        var doc = BeanUtil.copy(input, MpsSampleEntity.class);
        doc.setKind(LOAN);
        stock.lockSampleWarehouses(List.of(doc.getWarehouseId()));
        employee(doc.getEmployeeId());
        bind(doc, borrowing(doc));
        insert(doc, input.getExtensions());
        RequestUtil.verifyCurrentSession();
        return doc.getId().toString();
    }

    /** 草稿按实际提交字段合并。归还单的来源及批次、用途永久由原借出单确定。 */
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public String update(MpsSampleUpdateDTO input) {
        var locked = lock(List.of(new Action(input.getId(), input.getVersion())));
        require("update");
        var doc = locked.get(input.getId());
        state(doc, false);
        var before = BeanUtil.copy(doc, MpsSampleEntity.class);
        var edited = fields.merge(BeanUtil.copy(doc, MpsSampleUpdateDTO.class), input);
        var submitted = RequestUtil.getSubmittedProperties(input);
        if (RETURN.equals(doc.getKind())) {
            permit(view("sourceId"));
            check(submitted == null || Collections.disjoint(submitted, List.of("warehouseId", "lotId", "purpose", "inspection")),
                    "归还单不可更换原借出批次、仓库或用途");
        }
        if (submitted != null && submitted.contains("inspection")) permit(view("purpose", "inspection"));
        if ("PHOTO".equals(edited.getPurpose()) && doc.getInspection() != null) {
            permit(view("inspection"));
            fields.requireEdit(MAIN, "inspection");
        }
        purpose(edited.getPurpose(), edited.getInspection());
        doc.setDate(edited.getDate());
        doc.setRemark(edited.getRemark());
        doc.setEmployeeId(edited.getEmployeeId());
        doc.setQuantity(edited.getQuantity());
        doc.setWarehouseId(edited.getWarehouseId());
        doc.setLotId(edited.getLotId());
        doc.setPurpose(edited.getPurpose());
        doc.setInspection(edited.getInspection());
        boolean changedLot = !Objects.equals(before.getLotId(), doc.getLotId())
                || !Objects.equals(before.getWarehouseId(), doc.getWarehouseId());
        boolean changedQuantity = before.getQuantity().compareTo(doc.getQuantity()) != 0;
        boolean changedEmployee = !Objects.equals(before.getEmployeeId(), doc.getEmployeeId());
        if (changedLot) fields.requireEdit(MAIN, "lotId");
        if (changedLot || changedQuantity) {
            stock.lockSampleWarehouses(List.of(before.getWarehouseId(), doc.getWarehouseId()));
            if (RETURN.equals(doc.getKind())) {
                permit(view("quantity", "remainingQuantity"));
                verifyReturn(doc, locked.get(doc.getSourceId()), false);
            } else bind(doc, borrowing(doc));
        }
        if (changedEmployee) employee(doc.getEmployeeId());
        design.validateRequired(MAIN, doc, before);
        boolean changed = design.save(MAIN, doc.getId(), input.getExtensions(), false);
        if (changed || changedEmployee || changedLot || changedQuantity || !Objects.equals(doc.getDate(), before.getDate())
                || !Objects.equals(doc.getPurpose(), before.getPurpose()) || !Objects.equals(doc.getInspection(), before.getInspection())
                || !Objects.equals(doc.getRemark(), before.getRemark())) change(doc, DRAFT, "修改样衣单");
        RequestUtil.verifyCurrentSession();
        return doc.getId().toString();
    }

    /** 归还草稿仅继承来源的批次及用途，不沿用单号、库存状态、人员或动态值。 */
    static MpsSampleEntity returning(MpsSampleEntity loan, Returns input, BigDecimal requested) {
        var doc = new MpsSampleEntity();
        doc.setQuantity(returnQuantity(loan, requested));
        doc.setKind(RETURN);
        doc.setSourceId(loan.getId());
        doc.setDate(input.date());
        doc.setEmployeeId(input.employeeId());
        doc.setRemark(input.remark());
        doc.setPurpose(loan.getPurpose());
        doc.setInspection(loan.getInspection());
        doc.setWarehouseId(loan.getWarehouseId());
        doc.setLotId(loan.getLotId());
        doc.setMpsLineId(loan.getMpsLineId());
        doc.setStyleId(loan.getStyleId());
        doc.setSkuId(loan.getSkuId());
        doc.setPo(loan.getPo());
        doc.setBinId(loan.getBinId());
        doc.setColor(loan.getColor());
        doc.setSize(loan.getSize());
        return doc;
    }

    /**
     * 办理整单或部分归还，空件数按锁内剩余计算。自动审核也必须取得审核与下游过账权限。
     * @param input 借出单版本、归还人员、日期及选填件数
     * @return 与原单提交顺序一致的归还单主键
     */
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public List<String> createReturns(Returns input) {
        var actions = input.records().stream().map(row -> new Action(row.id(), row.version())).toList();
        var loans = lock(actions);
        boolean approve = Boolean.TRUE.equals(input.autoApprove());
        if (approve) {
            RequestUtil.requireOpenRoute("PUT /openapi/mps/sample/approvals");
            require("approve");
        }
        require("add");
        require("return");
        writable("date", "employeeId", "quantity", "sourceId");
        if (input.remark() != null) writable("remark");
        permit(view("remainingQuantity"));
        stock.lockSampleWarehouses(loans.values().stream().map(MpsSampleEntity::getWarehouseId).toList());
        employee(input.employeeId());
        var result = new ArrayList<String>();
        for (var row : input.records()) {
            var loan = loans.get(row.id());
            var doc = returning(loan, input, row.quantity());
            insert(doc, input.extensions());
            if (approve) move(doc, loan, false);
            result.add(doc.getId().toString());
        }
        RequestUtil.verifyCurrentSession();
        return result;
    }

    /** 任何未删归还单都阻止借出撤回，包括其他部门的草稿，不暴露关联单据标识或数量。 */
    private void noReturns(MpsSampleEntity doc) {
        check(doc.getReturnedQuantity().signum() == 0 && super.count(Wrappers.lambdaQuery(MpsSampleEntity.class)
                .eq(MpsSampleEntity::getSourceId, doc.getId())) == 0, "请先反审核关联归还单并删除其草稿");
    }

    /**
     * 库存服务只在借还原事务内回取锁定的真实样衣单。用户输入不能自行绑定制单行。
     * @param id 本次借还单
     * @param version 本次借还单的当前版本
     * @param reversing 是否冲销
     * @return 经过当前操作者、状态、范围及件数复核的原始记录
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public MpsSampleEntity inventorySource(Long id, Integer version, boolean reversing) {
        var locked = lock(List.of(new Action(id, version)));
        var doc = locked.get(id);
        require(reversing ? "revoke" : "approve");
        state(doc, reversing);
        permit(view("stockId", "warehouseId", "lotId", "mpsLineId", "styleId", "skuId", "color", "size", "quantity"));
        permit((doc.getBinId() == null || view("binId")) && (doc.getPo() == null || view("po")));
        if (reversing) {
            permit(users.selectOne(employeeQuery(false).eq(UserEntity::getId, doc.getEmployeeId()).last("FOR SHARE")) != null);
        } else employee(doc.getEmployeeId());
        if (RETURN.equals(doc.getKind())) {
            permit(view("sourceId"));
            verifyReturn(doc, locked.get(doc.getSourceId()), reversing);
        } else {
            if (reversing) noReturns(doc);
            else permit(sameLot(doc, borrowing(doc)));
        }
        return doc;
    }

    /** 先完成库存动作，随后更新借还单和来源额度。任一步失败均由外层事务整体回滚。 */
    void move(MpsSampleEntity doc, MpsSampleEntity loan, boolean reversing) {
        state(doc, reversing);
        boolean returning = RETURN.equals(doc.getKind());
        if (returning) verifyReturn(doc, loan, reversing);
        var movement = stock.sampleMovement(doc.getId(), doc.getVersion(), reversing);
        check(movement != null && movement.id() != null && movement.version() != null
                && (!reversing || Objects.equals(doc.getStockId(), movement.id())), "未能核实实际库存单，请重新核对");
        var before = doc.getStatus();
        doc.setStatus(reversing ? DRAFT : APPROVED);
        doc.setStockId(reversing ? null : movement.id());
        doc.setStockVersion(reversing ? null : movement.version());
        change(doc, before, reversing ? "反审核并冲销库存" : "审核并过账库存");
        if (returning) {
            loan.setReturnedQuantity(loan.getReturnedQuantity().add(reversing ? doc.getQuantity().negate() : doc.getQuantity()));
            remaining(loan);
            change(loan, APPROVED, reversing ? "恢复未还件数" : "登记已还件数");
        }
    }

    /** 先统一锁定单头与仓库，再按输入顺序办理。重复归还同一来源时逐单复核最新余量。 */
    private List<String> transition(Batch input, boolean reversing) {
        var locked = lock(input.records());
        require(reversing ? "revoke" : "approve");
        stock.lockSampleWarehouses(locked.values().stream().map(MpsSampleEntity::getWarehouseId).toList());
        var result = new ArrayList<String>();
        for (var action : input.records()) {
            var doc = locked.get(action.id());
            move(doc, doc.getSourceId() == null ? null : locked.get(doc.getSourceId()), reversing);
            result.add(action.id().toString());
        }
        RequestUtil.verifyCurrentSession();
        return result;
    }

    /** 审核借出过账其他出库，审核归还过账其他入库。 */
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public List<String> batchApprove(Batch input) {
        return transition(input, false);
    }

    /** 反审核保留已作废库存单，已被后续单据占用的库存不能冲销。 */
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public List<String> batchRevoke(Batch input) {
        return transition(input, true);
    }

    /** 仅删除当前版本草稿，已作废的历史库存单仍保留来源键。 */
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public List<String> delete(Batch input) {
        var locked = lock(input.records());
        require("delete");
        var result = new ArrayList<String>();
        for (var action : input.records()) {
            var doc = locked.get(action.id());
            state(doc, false);
            if (LOAN.equals(doc.getKind())) noReturns(doc);
            else permit(view("sourceId"));
            var q = criteria(false).eq(MpsSampleEntity::getId, doc.getId()).eq(MpsSampleEntity::getVersion, action.version())
                    .eq(MpsSampleEntity::getStatus, DRAFT).isNull(MpsSampleEntity::getStockId);
            check(super.remove(q), "单据状态已变化，请刷新重试");
            doc.setDeleted(true);
            audit(doc, "删除样衣草稿", DRAFT);
            result.add(action.id().toString());
        }
        RequestUtil.verifyCurrentSession();
        return result;
    }

    /** 仅在提交后发布动作和并发版本，避免经通用日志泄露人员、单号、件数或批次资料。 */
    private void audit(MpsSampleEntity doc, String verb, String before) {
        boolean deleted = Boolean.TRUE.equals(doc.getDeleted());
        var change = AuditFieldChange.builder().field("version").label("版本")
                .before(before == null ? null : Integer.toString(doc.getVersion() - (deleted ? 0 : 1)))
                .after(deleted ? null : doc.getVersion().toString()).build();
        var action = deleted ? DataChangeLogActionEnum.DELETE
                : before == null ? DataChangeLogActionEnum.INSERT : DataChangeLogActionEnum.UPDATE;
        var source = RequestUtil.getOpenAccount() == null ? AuditChangeSourceTypeEnum.HUMAN : AuditChangeSourceTypeEnum.THIRD_PARTY;
        var event = new DataChangeAuditEventCommand(AuditContextHolder.get(), doc.getId(),
                DataChangeLogBusinessTypeEnum.MPS_SAMPLE.getValue(), action.getValue(), source.getValue(),
                null, verb, null, null, null, null, verb, List.of(change));
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                publisher.publish(event);
                log.info("制单样衣账 - {}, 单据: {}", verb, event.targetDataId());
            }
        });
    }
}
