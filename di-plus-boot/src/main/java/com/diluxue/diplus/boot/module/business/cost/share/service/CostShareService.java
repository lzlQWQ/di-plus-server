package com.diluxue.diplus.boot.module.business.cost.share.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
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
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.boot.module.business.cost.domain.bo.CostClosureBO;
import com.diluxue.diplus.boot.module.business.cost.service.MpsCostService;
import com.diluxue.diplus.boot.module.business.cost.share.dao.CostShareDao;
import com.diluxue.diplus.boot.module.business.cost.share.dao.CostShareProjectDao;
import com.diluxue.diplus.boot.module.business.cost.share.domain.dto.CostShareQueryDTO;
import com.diluxue.diplus.boot.module.business.cost.share.domain.dto.CostShareUpdateDTO;
import com.diluxue.diplus.boot.module.business.cost.share.domain.entity.CostShareEntity;
import com.diluxue.diplus.boot.module.business.cost.share.domain.entity.CostShareEntity.Status;
import com.diluxue.diplus.boot.module.business.cost.share.domain.entity.CostShareProjectEntity;
import com.diluxue.diplus.boot.module.business.cost.share.domain.vo.CostShareVO;
import com.diluxue.diplus.boot.module.business.finance.voucher.service.VoucherService;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.workpay.service.WorkpayService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static com.diluxue.diplus.boot.module.business.cost.share.domain.entity.CostShareEntity.Status.*;
import static java.math.BigDecimal.ZERO;

/** 分摊只在本单归集，凭证模块按已结转的原单取数，不修改工资或原制单金额。 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CostShareService extends ServiceImpl<CostShareDao, CostShareEntity> implements PageRecords.ReferenceSource {
    /** 分摊主表字段。 */
    private static final String MAIN = "costShare";
    /** 项目逐列授权。 */
    private static final String LINE = "costShareProject";
    /** 与单轮摊后单价保持一致，累计到件时才舍入。 */
    private static final int UNIT_SCALE = 8;
    /** 普通操作范围，仅浏览时可使用人员附加查看。 */
    private static final DataScopeTypeEnum SCOPE = DataScopeTypeEnum.COST_SHARE;
    /** 与列表投影同步。含工资的总额只在详情实时复核，筛选和排序均把它当作空值。 */
    private static final Map<String, String> VISIBLE_AMOUNTS = Map.of("amount",
            "(CASE WHEN mps_cost_share.wage_id IS NULL THEN mps_cost_share.amount END)");
    private final CostShareProjectDao projects;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final FieldAccess fields;
    private final PageDesignService design;
    private final BizNoUtil numbers;
    private final WorkpayService payroll;
    private final MpsCostService costs;
    private final MpsService mps;
    private final ObjectProvider<VoucherService> vouchers;
    private final AuditEventPublisher publisher;
    private final DataChangeLogDao logs;

    /**
     * 声明分摊单头的动态字段来源。执行流程：限定分摊主表 -> 返回独占的来源集合。
     * @return 分摊单来源，不包含项目行或工资来源
     */
    @Override
    public Set<PageModule> referenceModules() {
        // 分摊项目由父记录和行键共同定位，不能按项目键读取单头。
        return Set.of(PageModule.costShare);
    }

    /**
     * 批量核实分摊单的普通访问范围。执行流程：检查入口和原单查询授权 -> 空集合直接返回 ->
     * 其余按实际主键和分摊范围求交 -> 只返回有权的本地分摊单键。
     * @param module 固定分摊单资源
     * @param ids 经统一入口校验的分摊单主键
     * @return 允许读取主档扩展的主键，不包含工资及分摊金额
     * @throws BusinessException 来源不匹配、无菜单权限或应用未获原单授权
     */
    @Override
    public Collection<Long> referenceIds(PageModule module, List<Long> ids) {
        // 仅记录请求规模，避免输出分摊单号或工资关联。
        log.info("成本分摊 - 复核引用范围, size: {}", ids.size());
        // 同时复核用户和开放应用的原单查询权，空列表展示字段也需授权。
        permit(module == PageModule.costShare);
        require("query");
        RequestUtil.requireOpenRoute("GET /openapi/cost/share/{id}");
        if (ids.isEmpty()) return List.of();
        // 跨模块引用只使用普通部门和本人范围，不提升为仅限本页的人员附加查看。
        var query = Wrappers.lambdaQuery(CostShareEntity.class)
                .select(CostShareEntity::getId).in(CostShareEntity::getId, ids);
        // 和分摊列表的主档扩展一样，不展开项目、制单或工资来源。
        return super.list(scopes.query(query, SCOPE, CostShareEntity::getDepartmentId))
                .stream().map(CostShareEntity::getId).toList();
    }

    /** 凭证模块仅可取得已结转且有来源权限的金额。 */
    public record Source(Long id, String number, LocalDate date, BigDecimal amount, Integer version) {}

    /** 各操作显式限定源和目标状态，冲销后仅保留历史。 */
    @RequiredArgsConstructor
    public enum Action {
        /** 修改备注及扩展。 */
        UPDATE("修改备注及扩展", DRAFT, DRAFT),
        /** 追加项目。 */
        APPEND("追加项目", DRAFT, DRAFT),
        /** 重算。 */
        RECALCULATE("重算", DRAFT, DRAFT),
        /** 费用调账。 */
        ADJUST("费用调账", DRAFT, DRAFT),
        /** 审核。 */
        APPROVE("审核", DRAFT, APPROVED),
        /** 撤审。 */
        REVOKE("撤审", APPROVED, DRAFT),
        /** 结转。 */
        POST("结转", APPROVED, POSTED),
        /** 冲销。 */
        REVERSE("冲销", POSTED, REVERSED),
        /** 作废。 */
        CANCEL("作废", DRAFT, CANCELLED);
        /** 审计动作。 */
        final String label;
        /** 操作前置状态。 */
        final Status from;
        /** 成功后的状态。 */
        final Status to;
    }

    /** 提交内容及业务状态校验失败，明确告知调用方修正后再提交。 */
    private static void check(boolean ok, String message) {
        if (!ok) throw new BusinessException(UserErrorCode.PARAM_ERROR, message);
    }

    /** 检查权限 -> 拒绝时不输出原单信息。 */
    private static void permit(boolean ok) {
        if (!ok) throw new BusinessException(UserErrorCode.NO_PERMISSION, "请检查分摊、来源及字段权限");
    }

    /** 交集校验 -> 一个必要字段不可见即拒绝本动作。 */
    private boolean view(String resource, String... keys) {
        return Arrays.stream(keys).allMatch(key -> fields.canView(resource, key));
    }

    /** 新增和编辑权分离 -> 对逐列授权再核实可见性。 */
    private void writable(String resource, boolean add, String... keys) {
        permit(view(resource, keys));
        for (var key : keys) fields.requireEdit(add ? resource + "Create" : resource, key);
    }

    /** 原单或关联调用 -> 复核操作者当前授权。 */
    private static void require(String action) {
        permit(granted("cost:share:" + action));
    }

    /** 判断请求的有效动作授权 -> 可选的历史投影缺权时不回填。 */
    private static boolean granted(String key) {
        // 开放账号采用经过交集裁剪的身份。
        var user = RequestUtil.getRequestUser();
        var grants = RequestUtil.getUserPermission();
        return user != null && (Boolean.TRUE.equals(user.getAdministratorFlag())
                || grants != null && grants.getPermissionList() != null
                && grants.getPermissionList().contains(key));
    }

    /**
     * 查询成本分摊。执行流程：合并已授权的表头、快速和动态条件 -> 在原单范围内分页 ->
     * 管理端补充通过复核的工资标识和单号，其他入口保留原投影 -> 返回本页与计数。
     * @param query 分摊列表及制证原单选择条件
     * @return 同一组条件的总数与已裁剪金额的当前页
     * @throws BusinessException 未授权或表头不合法
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PageResult<CostShareVO> queryPage(CostShareQueryDTO query) {
        // 来源选择和独立列表都需分摊查询权。
        require("query");
        // 只使用授权字段与服务端固定表达式，避免旧排序协议绕过工资屏蔽。
        var q = Wrappers.lambdaQuery(CostShareEntity.class);
        query.setSortItemList(null);
        PageUtil.applyHeaders(query, q, Map.of("number", CostShareEntity::getNumber, "date", CostShareEntity::getDate,
                "subject", CostShareEntity::getSubject, "remark", CostShareEntity::getRemark), VISIBLE_AMOUNTS);
        // 欠缺金额任一组成项的查看权，不能通过命中数或相对次序反推调整后的总额。
        if (query.getHeaderSort() != null && VISIBLE_AMOUNTS.containsKey(query.getHeaderSort().getField())
                || query.getHeaderFilters() != null && query.getHeaderFilters().stream().anyMatch(f -> VISIBLE_AMOUNTS.containsKey(f.getField()))) {
            permit(view(MAIN, "amount", "expense", "adjustment"));
        }
        // 快速编号及固定状态条件继续分别授权，保留多条件交集。
        if (query.getNumber() != null && !query.getNumber().isBlank()) {
            permit(view(MAIN, "number"));
            q.like(CostShareEntity::getNumber, query.getNumber().strip().replace("\\","\\\\").replace("%","\\%").replace("_","\\_"));
        }
        if (query.getStatus() != null) {
            permit(view(MAIN, "status"));
            q.eq(CostShareEntity::getStatus, query.getStatus().name());
        }
        // 同值以创建时间和主键保持翻页稳定，扩展字段参与总数和明细。
        design.restrict(q, MAIN, query.getExtensionFilter());
        q.orderByDesc(CostShareEntity::getCreateTime, CostShareEntity::getId);
        // 原始分页条件应用在受控查询中。
        var page = super.page(PageUtil.<CostShareEntity>convert2PageQuery(query), scopes.read(q, SCOPE, CostShareEntity::getDepartmentId));
        // 仅为当前页补充已授权字段，并按与表头一致的规则裁剪金额。
        var rows = page.getRecords().stream().map(this::header).toList();
        design.fill(MAIN, rows);
        // 工资关联需要同一事务内的原单、工资和计件来源，不能由页面传入候选键。
        attachWageNumbers(page.getRecords(), rows);
        return PageUtil.convert2PageResult(page, rows);
    }

    /**
     * 补充分摊列表的工资关联。执行流程：检查本地入口与目标列权限 -> 排除终态及不完整的快照 ->
     * 有待查记录时批量复核工资 -> 依分摊键回填单号与工资键，不改变已屏蔽的工资金额和总额。
     * @param docs 已按数据范围分页的原单
     * @param rows 本次新建、已脱敏的输出行
     * @throws BusinessException 查询期间会话或权限代次失效
     */
    private void attachWageNumbers(List<CostShareEntity> docs, List<CostShareVO> rows) {
        // 开放平台代办、无入口身份或少一项授权时，保持原列表形状。
        if (docs.isEmpty() || RequestUtil.getInterfaceEntry() != ApiEntryEnum.ADMIN || RequestUtil.getOpenAccount() != null
                || !view(MAIN, "wageId", "wageNumber", "wageAmount", "date")) return;
        // 一张工资可能存在不同版本的历史分摊，按分摊原单键独立核验。
        var snapshots = new HashMap<Long, WorkpayService.Wage>();
        // 与详情的有效状态一致。未知状态不能凭历史工资编号反查。
        var active = Set.of(DRAFT.name(), APPROVED.name(), POSTED.name());
        for (var doc : docs) {
            // 禁止以本月或当前工资金额补全残缺快照。
            if (doc.getWageId() == null || doc.getWageId() <= 0 || doc.getDate() == null
                    || doc.getWageAmount() == null || doc.getWageVersion() == null
                    || doc.getStatus() == null || !active.contains(doc.getStatus())) continue;
            // 仅传递原单持有的工资键、月份、金额和版本，不携带人员或项目资料。
            snapshots.put(doc.getId(), new WorkpayService.Wage(doc.getWageId(), YearMonth.from(doc.getDate()).toString(),
                    doc.getWageAmount(), doc.getWageVersion()));
        }
        if (snapshots.isEmpty()) return;
        // 所有被允许的分摊单号均由工资域复核，拒绝项不影响同页其他行。
        var verified = payroll.wageNumbers(snapshots);
        // 批量核验后重新验证当前会话，避免撤权期间返回旧投影。
        RequestUtil.verifyCurrentSession();
        for (var row : rows) {
            // 同一工资的另一条分摊单不能复用本条的结论。
            var number = verified.get(row.getId());
            if (number == null || number.isBlank()) continue;
            // 仅提供只读查询所需的关联标识及显示名。
            row.setWageId(snapshots.get(row.getId()).id());
            row.setWageNumber(number);
        }
    }

    /** 复制本单可展示字段 -> 先屏蔽所有需要复核工资来源的字段。 */
    private CostShareVO header(CostShareEntity doc) {
        // 明细和实时引用在详情单独读入。
        var row = new CostShareVO();
        BeanUtils.copyProperties(doc, row);
        if (doc.getWageId() != null || !view(MAIN, "expense", "adjustment")) row.setAmount(null);
        row.setWageId(null);
        row.setWageAmount(null);
        return row;
    }

    /** 动作先锁单头 -> 展示可用附加查看，写入与跨域取数限普通范围。 */
    private CostShareEntity read(Long id, boolean lock, boolean display) {
        require("query");
        if (lock) permit(baseMapper.lock(id, resolver.resolve(SCOPE)) != null);
        // 有效期与状态在锁后复查。
        var q = Wrappers.lambdaQuery(CostShareEntity.class).eq(CostShareEntity::getId, id);
        var doc = super.getOne(display ? scopes.read(q, SCOPE, CostShareEntity::getDepartmentId)
                : scopes.query(q, SCOPE, CostShareEntity::getDepartmentId));
        permit(doc != null);
        return doc;
    }

    /** 原单已验证 -> 使用项目主键作为确定的尾差顺序。 */
    private List<CostShareProjectEntity> items(Long id) {
        return projects.selectList(Wrappers.lambdaQuery(CostShareProjectEntity.class)
                .eq(CostShareProjectEntity::getShareId, id).orderByAsc(CostShareProjectEntity::getId));
    }

    /** 复核工资记录、月份和金额 -> 首次固化快照，后续操作必须匹配。 */
    private String wage(CostShareEntity doc, boolean lock) {
        if (doc.getWageId() == null) return null;
        permit(view(MAIN, "wageId", "wageNumber", "wageAmount", "date"));
        // 只接收已结转的同月工资。
        var wage = payroll.wage(doc.getWageId(), lock);
        check(YearMonth.from(doc.getDate()).toString().equals(wage.month()), "工资归属月份不符");
        check(wage.amount().signum() > 0 && wage.amount().stripTrailingZeros().scale() <= 2, "工资金额须为正且精确到分");
        if (doc.getWageVersion() == null) {
            doc.setWageVersion(wage.version());
            doc.setWageAmount(wage.amount());
        } else {
            check(doc.getWageVersion().equals(wage.version()) && doc.getWageAmount().compareTo(wage.amount()) == 0,
                    "工资已变化，请复核原单");
        }
        return wage.number();
    }

    /** 制单来源复核 -> 已确认核算快照写入项目，后续不得以新试算覆盖。 */
    private String verify(CostShareProjectEntity row, boolean lock, boolean fresh) {
        if (row.getMpsId() == null) return null;
        permit(view(LINE, "mpsId", "number", "cost", "quantity"));
        RequestUtil.requireOpenRoute("GET /openapi/mps/cost/{id}");
        if (lock) mps.get(row.getMpsId(), true);
        // queryDetail 统一复核用料、仓库、加工和制单权限。
        var source = costs.queryDetail(row.getMpsId());
        permit(source.getNumber() != null && Boolean.TRUE.equals(source.getCanOperate()));
        if (fresh) {
            check(Boolean.TRUE.equals(source.getConfirmed()) && Boolean.FALSE.equals(source.getChanged())
                    && source.getTotalAmount() != null && source.getTotalQuantity() != null,
                    "仅可引用已确认且无变化的制单核算");
            if (row.getRevision() == null) {
                row.setRevision(source.getRevision());
                row.setCost(new BigDecimal(source.getTotalAmount()));
                row.setQuantity(new BigDecimal(source.getTotalQuantity()));
            }
            check(row.getRevision().equals(source.getRevision()) && row.getCost().signum() >= 0
                    && row.getQuantity().signum() > 0, "制单版本、数量或成本异常");
        }
        return source.getNumber();
    }

    /** 复核来源 -> 仅返回可见成本，历史释放后不再借原单读取敏感引用。 */
    @Transactional(readOnly = true)
    public CostShareVO queryDetail(Long id) {
        // 原单和来源复核通过才查询状态变更摘要。
        var result = detail(read(id, false, true));
        if (view(MAIN, "status", "history") && granted("support:dataChangeLog:query")) {
            // 只投影本单的操作及发生时间，不输出审计详情。
            var query = new DataChangeLogQueryDTO();
            query.setBusinessType(DataChangeLogBusinessTypeEnum.COST_SHARE_VALUE);
            query.setTargetDataId(id);
            result.setHistory(logs.queryByTarget(new Page<>(1, 100, false), query).stream()
                    .map(event -> new CostShareVO.History(event.getOccurTime(), event.getOperation())).toList());
        }
        RequestUtil.verifyCurrentSession();
        return result;
    }

    /**
     * 查询制单在本次分摊归属月末的有效累计成本，不修改原始核算。
     * 校验原单及金额权 -> 仅取可见已结转单 -> 验证全部工资和制单来源 -> 按同版制单汇总并裁剪。
     * 独立项目没有跨单标识，不以名称关联。任一相关来源失权则整次拒绝。
     * @param id 作为归属月和制单范围依据的已结转分摊单
     * @return 当前普通授权范围内的归集结果
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<CostShareVO.Project> queryAllocations(Long id) {
        // 汇总只能从获准读取原始详情的会话发起，附加查看不参与跨单汇总。
        RequestUtil.verifyCurrentSession();
        RequestUtil.requireOpenRoute("GET /openapi/cost/share/{id}");
        permit(view(MAIN, "date", "status", "projects", "expense", "adjustment", "amount", "byQuantity")
                && view(LINE, "mpsId", "number", "quantity", "cost", "allocated")
                && (view(LINE, "monthAllocated") || view(LINE, "cumulativeAllocated")));
        // 以数据库日期为准，不能由调用方修改截止日。
        var doc = read(id, false, false);
        check(POSTED.name().equals(doc.getStatus()), "请从已结转分摊单查看月末归集");
        // 表头范围与明细读取在同一快照内，避免并发冲销产生半轮数据。
        var month = YearMonth.from(doc.getDate());
        var rounds = baseMapper.postedRounds(id, month.atEndOfMonth(), resolver.resolve(SCOPE));
        if (rounds.isEmpty()) {
            // 只有独立项目的单据也需复核工资授权。
            wage(doc, false);
            RequestUtil.verifyCurrentSession();
            return List.of();
        }
        // 仅已验证的主单可参加归集，每轮工资必须仍符合原月份和金额。
        var dates = new HashMap<Long, LocalDate>();
        for (var round : rounds) {
            wage(round, false);
            dates.put(round.getId(), round.getDate());
        }
        // 原单必须同样在普通授权范围内。
        permit(dates.containsKey(id));
        // 分摊权重受同单其他项目影响，须复核这些制单的来源，不能仅核对命中的行。
        var rows = projects.selectList(Wrappers.lambdaQuery(CostShareProjectEntity.class)
                .select(CostShareProjectEntity::getId, CostShareProjectEntity::getShareId, CostShareProjectEntity::getMpsId,
                        CostShareProjectEntity::getRevision, CostShareProjectEntity::getCost, CostShareProjectEntity::getQuantity,
                        CostShareProjectEntity::getAllocated)
                .in(CostShareProjectEntity::getShareId, dates.keySet()).isNotNull(CostShareProjectEntity::getMpsId)
                .orderByAsc(CostShareProjectEntity::getId));
        // 同一制单可能跨多个科目和期间，在本次快照内只复核一次。
        var numbersByMps = new HashMap<Long, String>();
        for (var row : rows) {
            numbersByMps.computeIfAbsent(row.getMpsId(), key -> verify(row, false, false));
        }
        // 归集单价依赖累计额及原单价授权，不允许通过派生值还原隐藏金额。
        var result = summarize(id, month, dates, rows);
        for (var project : result) {
            project.setNumber(numbersByMps.get(project.getMpsId()));
            if (!view(LINE, "monthAllocated")) project.setMonthAllocated(null);
            if (!view(LINE, "cumulativeAllocated")) project.setCumulativeAllocated(null);
            if (!view(LINE, "cumulativeAllocated", "unitCost", "cumulativeUnitCost")) project.setCumulativeUnitCost(null);
        }
        // 避免长查询结束后仍用已撤销的会话返回结果。
        RequestUtil.verifyCurrentSession();
        return result;
    }

    /**
     * 同版核算只加一次基础成本，按已结转的每轮分摊额累计，避免重复计算制造数量。
     * 定位当前单项目 -> 筛选同制单同修订 -> 累加当月与截至当月的金额 -> 一次舍入到件。
     * @param id 当前分摊单
     * @param month 归属月
     * @param dates 已授权且已结转的单据及其归属日
     * @param rows 已复核的项目，按主键排序
     * @return 以当前单项目为行键的汇总，跨轮快照不一致时拒绝
     */
    static List<CostShareVO.Project> summarize(Long id, YearMonth month, Map<Long, LocalDate> dates,
                                                List<CostShareProjectEntity> rows) {
        // 同一单据的制单唯一，以本单项目顺序作为显示顺序。
        var selected = new LinkedHashMap<Long, CostShareProjectEntity>();
        // 每张制单只遍历其自身的轮次，避免多项目分摊重复扫描全部历史。
        var grouped = new HashMap<Long, List<CostShareProjectEntity>>();
        for (var row : rows) {
            if (row.getMpsId() == null) continue;
            grouped.computeIfAbsent(row.getMpsId(), key -> new ArrayList<>()).add(row);
            if (id.equals(row.getShareId())) selected.put(row.getMpsId(), row);
        }
        // 非当前单制单即使参与过同轮权重，也不能回传其信息。
        var result = new ArrayList<CostShareVO.Project>();
        for (var source : selected.values()) {
            // 当前行仅投影制单标识、核算基础和单轮金额，不带报价或扩展。
            var project = new CostShareVO.Project();
            project.setId(source.getId());
            project.setMpsId(source.getMpsId());
            project.setQuantity(source.getQuantity());
            project.setCost(source.getCost());
            project.setAllocated(source.getAllocated());
            // 分摊额均为本币到分，累计时无需再次舍入。
            var monthly = ZERO;
            var cumulative = ZERO;
            for (var row : grouped.get(source.getMpsId())) {
                // 不跨核算修订合并，其他部门或未结转单也不得计入。
                var date = dates.get(row.getShareId());
                if (date == null || !source.getRevision().equals(row.getRevision())) continue;
                // 当前有效的分摊快照可能在不同月份形成。
                var period = YearMonth.from(date);
                if (period.isAfter(month)) continue;
                check(source.getQuantity().compareTo(row.getQuantity()) == 0 && source.getCost().compareTo(row.getCost()) == 0,
                        "同一制单核算修订的数量或成本不一致，请复核来源");
                cumulative = cumulative.add(row.getAllocated());
                if (period.equals(month)) monthly = monthly.add(row.getAllocated());
            }
            // 只在最后一步除以已确认制造数量。
            project.setMonthAllocated(monthly);
            project.setCumulativeAllocated(cumulative);
            project.setCumulativeUnitCost(source.getCost().add(cumulative).divide(source.getQuantity(), UNIT_SCALE, RoundingMode.HALF_UP));
            result.add(project);
        }
        return result;
    }

    /** 普通单据范围内读取 -> 导入仅限可改草稿 -> 复核来源及持久化行键。 */
    @Transactional(readOnly = true)
    public CostShareVO workbook(Long id, boolean writing) {
        require(writing ? "import" : "export");
        permit(view(MAIN, "projects", "status"));
        // 排除只能通过关联本人额外查看的记录。
        var doc = read(id, false, false);
        if (writing) {
            require("update");
            writable(MAIN, false, "projects");
            check(DRAFT.name().equals(doc.getStatus()), "仅待摊单可导入项目动态列");
        }
        if (doc.getWageId() != null) permit(view(MAIN, "wageId", "wageNumber", "wageAmount", "date"));
        var row = detail(doc);
        check(!row.getProjects().isEmpty(), "没有可处理的项目明细");
        RequestUtil.verifyCurrentSession();
        return row;
    }

    /** 已验证单头 -> 当前来源投影 -> 填充主表和项目授权动态值。 */
    private CostShareVO detail(CostShareEntity doc) {
        // 终态引用可能已撤销，禁止依据旧授权继续读取。
        var id = doc.getId();
        var row = header(doc);
        design.fill(MAIN, List.of(row));
        boolean active = !Set.of(REVERSED.name(), CANCELLED.name()).contains(doc.getStatus());
        if (active && doc.getWageId() != null && view(MAIN, "wageId", "wageNumber", "wageAmount", "date")) {
            row.setWageNumber(wage(doc, false));
            row.setWageId(doc.getWageId());
            row.setWageAmount(doc.getWageAmount());
            if (view(MAIN, "expense", "adjustment")) row.setAmount(doc.getAmount());
        }
        if (!view(MAIN, "projects")) return row;
        // 禁止通过分摊结果反推无权来源。
        var result = new ArrayList<CostShareVO.Project>();
        for (var item : items(id)) {
            if (!active && item.getMpsId() != null) continue;
            var project = new CostShareVO.Project();
            BeanUtils.copyProperties(item, project);
            project.setNumber(verify(item, false, false));
            if (row.getAmount() == null || !view(MAIN, "amount", "byQuantity")
                    || !view(LINE, "allocated", "quantity", "cost")) {
                project.setAllocated(null);
            } else {
                project.setUnitCost(item.getCost().add(item.getAllocated()).divide(item.getQuantity(), UNIT_SCALE, RoundingMode.HALF_UP));
                if (view(LINE, "unitCost", "quote") && item.getQuote() != null) {
                    project.setVariance(project.getUnitCost().subtract(item.getQuote()));
                }
            }
            result.add(project);
        }
        design.fillRows(MAIN, id, "projects", result, CostShareVO.Project::getId);
        row.setProjects(result);
        return row;
    }

    /** 校验待摊原值 -> 持工资锁占用 -> 追加单头、扩展及审计。 */
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public Long create(CostShareUpdateDTO.Add input) {
        RequestUtil.verifyCurrentSession();
        require("query");
        require("add");
        writable(MAIN, true, "date", "subject", "expense");
        if (input.getRemark() != null) writable(MAIN, true, "remark");
        if (input.getWageId() != null) writable(MAIN, true, "wageId");
        // 创建人和建单部门均由登录态决定。
        var doc = new CostShareEntity();
        doc.setDepartmentId(RequestUtil.getRequestUser().getDepartmentId());
        check(doc.getDepartmentId() != null, "请先配置建单部门");
        // 仅部门授权时不得在未获授权的当前部门建单或占用工资。
        var scope = resolver.resolve(SCOPE);
        permit(switch (scope.kind()) {
            case ALL, SELF, SELF_OR_DEPARTMENTS -> true;
            case DEPARTMENTS -> scope.departmentIds().contains(doc.getDepartmentId());
            default -> false;
        });
        doc.setDate(input.getDate());
        doc.setSubject(input.getSubject().strip());
        doc.setExpense(input.getExpense());
        doc.setRemark(input.getRemark());
        doc.setStatus(DRAFT.name());
        doc.setVersion(0);
        doc.setByQuantity(true);
        doc.setWageId(input.getWageId());
        doc.setWageAmount(ZERO);
        doc.setAdjustment(ZERO);
        wage(doc, true);
        if (doc.getWageId() != null) assertWageFree(doc.getWageId());
        total(doc);
        design.validateRequired(MAIN, doc, null);
        doc.setNumber(numbers.generateOrderNo(BizOrderTypeEnum.COST_SHARE));
        try {
            if (!super.save(doc)) throw new BusinessException("生成待摊单失败");
        } catch (DuplicateKeyException ex) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "该工资已占用或单号重复，请刷新列表");
        }
        design.save(MAIN, doc.getId(), input.getExtensions(), true);
        RequestUtil.verifyCurrentSession();
        record(doc, "生成待摊", null);
        return doc.getId();
    }

    /** 原费用加工资及有符号调账额 -> 校验本币金额范围。 */
    static void total(CostShareEntity doc) {
        doc.setAmount(doc.getExpense().add(doc.getWageAmount()).add(doc.getAdjustment()));
        check(doc.getAmount().signum() > 0 && doc.getAmount().compareTo(BigDecimal.TEN.pow(16)) < 0,
                "待摊金额须为正且整数部分不超过16位");
    }

    /** 已锁定工资单 -> 检查所有部门的有效分摊，禁止反向释放。 */
    public void assertWageFree(Long wageId) {
        check(!baseMapper.wageUsed(wageId), "工资仍被成本分摊占用，请先作废或冲销分摊单");
    }

    /** 已锁定制单 -> 阻止撤销在用核算修订。 */
    public void assertMpsFree(Long mpsId) {
        check(!baseMapper.mpsUsed(mpsId), "核算结果仍用于成本分摊，请先作废或冲销分摊单");
    }

    /** 仅审核、撤审和冲销会改变可归集金额，待摊编辑、作废及已审转结转不改变该集合。 */
    static boolean changesClosure(Action action) {
        return action == Action.APPROVE || action == Action.REVOKE || action == Action.REVERSE;
    }

    /** 核算采集不借用月末查询、单头总额或附加查看授权。 */
    public void requireCollection() {
        require("query");
        RequestUtil.requireOpenRoute("GET /openapi/cost/share/{id}");
        permit(view(MAIN, "number", "date", "status", "amount", "expense", "adjustment", "projects", "byQuantity")
                && view(LINE, "mpsId", "number", "cost", "quantity", "allocated"));
    }

    /**
     * 读取所有已审及已结转分摊中属于目标制单和修订的金额，任何原单失权均整次拒绝。
     * @param mpsId 已授权制单
     * @param revision 已确认核算修订
     * @param quantity 原确认件数
     * @param baseAmount 原确认成本
     * @return 按分摊单主键排序的各轮分摊依据
     */
    public List<CostClosureBO.Source> collectForCost(Long mpsId, Integer revision, String quantity, String baseAmount) {
        requireCollection();
        var result = new ArrayList<CostClosureBO.Source>();
        // 归集写入已持有制单锁，分摊动作按单头、工资、制单的顺序持锁，此处不得倒序锁单头或工资。
        for (var id : baseMapper.allocationIds(mpsId, revision)) {
            var doc = read(id, false, false);
            check(APPROVED.name().equals(doc.getStatus()) || POSTED.name().equals(doc.getStatus()), "分摊已变化，请刷新");
            if (doc.getWageId() != null) {
                check(doc.getWageVersion() != null && doc.getWageAmount() != null, "请核对原分摊工资依据");
                wage(doc, false);
            }
            var rows = items(id);
            validateAllocation(doc, rows);
            // 不按行号或款号关联。不得合入同一分摊单上的其他制单和独立项目。
            var project = collectionProject(rows, mpsId, revision, quantity, baseAmount);
            result.add(new CostClosureBO.Source(id, project.getId(), doc.getVersion(), doc.getNumber(),
                    doc.getDate().toString(), doc.getStatus(), project.getAllocated().toPlainString(),
                    doc.getWageId(), doc.getWageVersion()));
        }
        return List.copyOf(result);
    }

    /** 只取与原确认修订、数量和总成本都相符的唯一制造项目。 */
    static CostShareProjectEntity collectionProject(List<CostShareProjectEntity> rows, Long mpsId, Integer revision,
                                                     String quantity, String baseAmount) {
        var matched = rows.stream().filter(row -> mpsId.equals(row.getMpsId()) && revision.equals(row.getRevision())).toList();
        check(matched.size() == 1, "分摊项目缺失或重复，请核对确认修订");
        var project = matched.getFirst();
        check(project.getCost().compareTo(new BigDecimal(baseAmount)) == 0
                && project.getQuantity().compareTo(new BigDecimal(quantity)) == 0 && project.getAllocated().signum() >= 0,
                "分摊依据与原确认核算不一致");
        return project;
    }

    /**
     * 结案、解结和历史回读重新验证原单及人员范围。已撤审、冲销的分摊仍按原身份验权。
     * @param id 原制单
     * @param revision 原核算版本
     * @param result 当时的归集依据，禁止用当前金额替换
     */
    public void verifyCostCollection(Long id, Integer revision, CostClosureBO result) {
        requireCollection();
        for (var source : result.sources()) {
            var doc = read(source.shareId(), false, false);
            var row = projects.selectById(source.projectId());
            permit(row != null && doc.getId().equals(row.getShareId()) && id.equals(row.getMpsId())
                    && revision.equals(row.getRevision()) && Objects.equals(doc.getWageId(), source.wageId()));
            if (source.wageId() != null) {
                permit(view(MAIN, "wageId", "wageNumber", "wageAmount"));
                payroll.verifyWageHistory(source.wageId());
            }
        }
    }

    /** 复核来源状态 -> 仅允许作废凭证只读反查已冲销单据。 */
    static boolean voucherEligible(String status, boolean lock) {
        return POSTED.name().equals(status) || !lock && REVERSED.name().equals(status);
    }

    /** 凭证模板引用 -> 核实动作权、来源和本币总额，写入时只允许已结转单据。 */
    public Source voucher(Long id, boolean lock) {
        require("voucher");
        RequestUtil.requireOpenRoute("GET /openapi/cost/share/{id}");
        permit(view(MAIN, "number", "date", "status", "amount", "expense", "adjustment", "projects", "byQuantity"));
        // 来源版本由凭证服务与请求一并校验。
        var doc = read(id, lock, false);
        check(voucherEligible(doc.getStatus(), lock), "仅已结转分摊单可以制证");
        if (REVERSED.name().equals(doc.getStatus())) {
            // 已释放的来源可能被重新审核；只读反查必须复核原工资及原制单修订，禁止用新值替代旧值。
            if (doc.getWageId() != null) {
                permit(view(MAIN, "wageId", "wageNumber", "wageAmount"));
                payroll.verifyWageHistory(doc.getWageId());
            }
            for (var item : items(id)) {
                if (item.getMpsId() == null) continue;
                permit(view(LINE, "mpsId", "number", "cost", "quantity"));
                RequestUtil.requireOpenRoute("GET /openapi/mps/cost/{id}/history");
                permit(costs.queryHistory(item.getMpsId()).stream().anyMatch(event ->
                        item.getRevision().equals(event.getRevision()) && Boolean.TRUE.equals(event.getConfirmed())
                        && event.getNumber() != null && event.getTotalAmount() != null && event.getTotalQuantity() != null));
            }
        } else {
            wage(doc, lock);
            // 作废凭证等释放操作需保留原单授权检查，不能因实时试算变化阻断撤回。
            for (var row : items(id)) verify(row, lock, lock);
        }
        RequestUtil.verifyCurrentSession();
        return new Source(id, doc.getNumber(), doc.getDate(), doc.getAmount(), doc.getVersion());
    }

    /** 按累计权重计算到分 -> 当前行取相邻累计值差，避免负尾差，合计严格等于待摊金额。 */
    static void allocate(List<CostShareProjectEntity> rows, BigDecimal amount, boolean quantity) {
        // 排序已由调用方按项目主键保证。
        var base = rows.stream().map(row -> quantity ? row.getQuantity() : row.getCost()).reduce(ZERO, BigDecimal::add);
        check(base.signum() > 0, "分摊基数必须大于零");
        // 仅累计值舍入，零权重行不会承担尾差。
        var weight = ZERO;
        // 前一行累计应摊值，计算相邻行差额后再推进。
        var previous = ZERO;
        for (var row : rows) {
            weight = weight.add(quantity ? row.getQuantity() : row.getCost());
            // 当前累计金额按分四舍五入，不能对单行权重提前舍入。
            var current = amount.multiply(weight).divide(base, 2, RoundingMode.HALF_UP);
            row.setAllocated(current.subtract(previous));
            previous = current;
        }
    }

    /** 固化新项目 -> 已有制单直接取核算，独立项目校验自录基础成本。 */
    private CostShareProjectEntity project(Long id, CostShareUpdateDTO.Project input) {
        // 两类来源只能选一种。
        var row = new CostShareProjectEntity();
        row.setShareId(id);
        row.setVersion(0);
        row.setAllocated(ZERO);
        if (input.getQuote() != null) {
            writable(LINE, true, "quote");
            row.setQuote(input.getQuote());
        }
        if (input.getMpsId() == null) {
            writable(LINE, true, "project", "quantity", "cost");
            check(input.getProject() != null && !input.getProject().isBlank() && input.getQuantity() != null
                    && input.getCost() != null, "请填写独立项目、制造数量和成本");
            row.setProject(input.getProject().strip());
            row.setQuantity(input.getQuantity());
            row.setCost(input.getCost());
        } else {
            writable(LINE, true, "mpsId");
            check(input.getProject() == null && input.getQuantity() == null && input.getCost() == null,
                    "制单成本和数量由核算结果提供");
            row.setMpsId(input.getMpsId());
            verify(row, true, true);
        }
        try {
            if (projects.insert(row) != 1) throw new BusinessException("保存项目失败");
        } catch (DuplicateKeyException ex) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "同一制单或项目不能重复分摊");
        }
        return row;
    }

    /** 主表动态值和备注按差异更新 -> 仅保存本单所属行扩展。 */
    private void edit(CostShareEntity doc, List<CostShareProjectEntity> rows, CostShareUpdateDTO.Edit input) {
        // 原件用于校验历史空值。
        var old = new CostShareEntity();
        BeanUtils.copyProperties(doc, old);
        if (input.getRemark() != null) {
            writable(MAIN, false, "remark");
            doc.setRemark(input.getRemark());
        }
        design.validateRequired(MAIN, doc, old);
        // 区分纯扩展变化和无差异提交。
        boolean changed = design.save(MAIN, doc.getId(), input.getExtensions(), false);
        if (input.getProjects() != null && !input.getProjects().isEmpty()) {
            writable(MAIN, false, "projects");
            // 只有当前单据的项目可以修改扩展列。
            var keys = input.getProjects().stream().map(CostShareUpdateDTO.Patch::getId).toList();
            permit(keys.stream().distinct().count() == keys.size()
                    && rows.stream().map(CostShareProjectEntity::getId).toList().containsAll(keys));
            changed |= design.saveRowChanges(MAIN, doc.getId(), "projects", input.getProjects(), keys, keys, Set.of());
        }
        check(changed || !Objects.equals(old.getRemark(), doc.getRemark()), "没有需要保存的变更");
    }

    /** 追加、调账或切换基数 -> 依次重算全部项目，并核对各行版本。 */
    private void calculate(CostShareEntity doc, List<CostShareProjectEntity> rows, CostShareUpdateDTO input) {
        if (input instanceof CostShareUpdateDTO.Append append) {
            writable(MAIN, false, "projects");
            check(append.getProjects().size() + rows.size() <= 100, "每单最多100个项目");
            // 新分配主键按提交顺序配对，动态列不以显示序号定位。
            var added = append.getProjects().stream().map(item -> project(doc.getId(), item)).toList();
            // 主键生成后才提交新增动态字段。
            var ids = added.stream().map(CostShareProjectEntity::getId).toList();
            design.saveRowChanges(MAIN, doc.getId(), "projects", append.getProjects(),
                    Collections.nCopies(added.size(), null), ids, Set.of());
            rows = items(doc.getId());
        } else if (input instanceof CostShareUpdateDTO.Adjustment adj) {
            writable(MAIN, false, "adjustment", "reason");
            doc.setAdjustment(adj.getAdjustment());
            doc.setReason(adj.getReason().strip());
            total(doc);
            if (rows.isEmpty()) return;
        } else if (input instanceof CostShareUpdateDTO.Calculation calc) {
            writable(MAIN, false, "byQuantity");
            doc.setByQuantity(calc.getByQuantity());
        }
        allocate(rows, doc.getAmount(), doc.getByQuantity());
        for (var row : rows) {
            // 主单已锁定，明细继承范围并显式限制归属。
            var patch = new CostShareProjectEntity();
            patch.setAllocated(row.getAllocated());
            patch.setVersion(row.getVersion());
            check(projects.update(patch, Wrappers.lambdaUpdate(CostShareProjectEntity.class)
                    .eq(CostShareProjectEntity::getId, row.getId())
                    .eq(CostShareProjectEntity::getShareId, doc.getId())) == 1, "项目已变化，请刷新重试");
        }
    }

    /** 审核与结转前，项目必须齐全，已分摊金额合计须与单头相等。 */
    static void validateAllocation(CostShareEntity doc, List<CostShareProjectEntity> rows) {
        check(!rows.isEmpty() && rows.stream().map(CostShareProjectEntity::getAllocated)
                .reduce(ZERO, BigDecimal::add).compareTo(doc.getAmount()) == 0, "请先补齐分摊项目并核实金额");
    }

    /** 锁定主单 -> 校验动作、来源和版本 -> 执行业务与条件更新 -> 成功后留痕。 */
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public void change(CostShareUpdateDTO input, Action action) {
        RequestUtil.verifyCurrentSession();
        require(action.name().toLowerCase(Locale.ROOT));
        permit(view(MAIN, "status", "projects", "expense", "adjustment", "amount", "byQuantity")
                && view(LINE, "cost", "quantity", "allocated"));
        // 初始状态与版本来自持锁后的原单。
        var doc = read(input.getId(), true, false);
        check(doc.getVersion().equals(input.getVersion()) && action.from.name().equals(doc.getStatus()),
                "分摊单已变化或状态不允许，请刷新重试");
        wage(doc, true);
        var rows = items(doc.getId());
        // 撤审、冲销和作废允许释放已发生业务变化的来源，仍须通过来源权限。
        boolean fresh = action != Action.REVERSE && action != Action.REVOKE && action != Action.CANCEL;
        for (var row : rows) {
            verify(row, true, fresh);
            // 同一分摊可关联多张制单，逐行取得原锁后才能改变归集集合。结转不改变已审金额。
            if (row.getMpsId() != null && changesClosure(action)) {
                costs.requireOpenCost(row.getMpsId(), row.getRevision());
            }
        }
        switch (action) {
            case UPDATE -> edit(doc, rows, (CostShareUpdateDTO.Edit) input);
            case APPEND, ADJUST, RECALCULATE -> calculate(doc, rows, input);
            case APPROVE, POST -> validateAllocation(doc, rows);
            case REVERSE -> vouchers.getObject().requireReleased(doc.getId());
            case REVOKE, CANCEL -> { /* 仅推进状态并释放对应占用。 */ }
        }
        // 带实体更新交给乐观锁插件核验并递增版本，受影响行数必须为一。
        var q = Wrappers.lambdaUpdate(CostShareEntity.class).eq(CostShareEntity::getId, doc.getId())
                .eq(CostShareEntity::getStatus, action.from.name());
        doc.setStatus(action.to.name());
        doc.setId(null);
        check(super.update(doc, scopes.update(q, SCOPE, CostShareEntity::getDepartmentId)), "分摊状态已变化，请刷新重试");
        doc.setId(input.getId());
        RequestUtil.verifyCurrentSession();
        record(doc, action.label, action.from.name());
    }

    /** 仅保留状态及版本差异 -> 事务提交后发布，回滚不产生成功事件。 */
    private void record(CostShareEntity doc, String verb, String before) {
        // 审计摘要不包含金额、工资、人员、报价或动态字段原文。
        var changes = new ArrayList<AuditFieldChange>();
        if (!Objects.equals(before, doc.getStatus())) {
            changes.add(AuditFieldChange.builder().field("status").label("分摊状态")
                    .before(before).after(doc.getStatus()).build());
        }
        changes.add(AuditFieldChange.builder().field("version").label("版本")
                .before(before == null ? null : Integer.toString(doc.getVersion() - 1))
                .after(doc.getVersion().toString()).build());
        // 只有新建操作没有上一个业务状态。
        var action = before == null ? DataChangeLogActionEnum.INSERT : DataChangeLogActionEnum.UPDATE;
        // 外部应用请求不得冒充管理端人员操作。
        var source = RequestUtil.getOpenAccount() == null ? AuditChangeSourceTypeEnum.HUMAN : AuditChangeSourceTypeEnum.THIRD_PARTY;
        // 在事务提交前冻结操作身份和差异。
        var event = new DataChangeAuditEventCommand(AuditContextHolder.get(), doc.getId(),
                DataChangeLogBusinessTypeEnum.COST_SHARE.getValue(), action.getValue(), source.getValue(),
                null, verb, null, null, null, null, verb, changes);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            /** 提交成功 -> 发送冻结的动作摘要。 */
            @Override
            public void afterCommit() {
                publisher.publish(event);
                log.info("成本分摊 - {}, 单据: {}", verb, event.targetDataId());
            }
        });
    }
}
