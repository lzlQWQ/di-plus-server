package com.diluxue.diplus.boot.module.business.cutting.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.cutting.dao.CuttingDao;
import com.diluxue.diplus.boot.module.business.cutting.dao.CuttingTicketDao;
import com.diluxue.diplus.boot.module.business.cutting.domain.dto.CuttingDTO;
import com.diluxue.diplus.boot.module.business.cutting.domain.dto.CuttingQueryDTO;
import com.diluxue.diplus.boot.module.business.cutting.domain.entity.CuttingEntity;
import com.diluxue.diplus.boot.module.business.cutting.domain.entity.CuttingTicketEntity;
import com.diluxue.diplus.boot.module.business.cutting.domain.vo.CuttingVO;
import com.diluxue.diplus.boot.module.business.dispatch.service.DispatchService;
import com.diluxue.diplus.boot.module.business.workpay.service.WorkpayService;
import com.diluxue.diplus.boot.module.business.pieces.service.PieceService;
import com.diluxue.diplus.boot.module.business.mps.dao.MpsLineDao;
import com.diluxue.diplus.boot.module.business.mps.dao.MpsOrderDao;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsLine;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsOrder;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.order.service.impl.PurchaseAutomation;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import static com.diluxue.diplus.boot.module.business.cutting.constant.CuttingState.*;

/**
 * 一个计划对应一条制单配码，可指定排产。计划审核产生扎包，工票状态和下游占用同事务检查。
 * @author DiPlus
 * @since 2026/12/29
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CuttingService implements PageRecords.ReferenceSource {
    /** 计划和工票逐字段控制，创建权限另用 Create 后缀。 */
    private static final String RESOURCE = "cuttingPlan";
    /** 版本冲突统一终止当前动作。 */
    private static final String EXPIRED = "记录已变化，请刷新后核对";
    /** 固定锁语句始终由服务端提供。 */
    private static final String LOCK = "FOR UPDATE";
    /** 单次批量发号控制在通用单号池可接受范围内。 */
    private static final int MAX_BUNDLES = 1000;
    private final CuttingDao plans;
    private final CuttingTicketDao cards;
    private final MpsService mps;
    private final MpsLineDao lines;
    private final MpsOrderDao orders;
    private final SupplyDao supplies;
    private final FieldAccess fields;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final PageDesignService design;
    private final AutomationService automation;
    private final BizNoUtil numbers;
    private final ObjectProvider<CuttingService> self;
    private final ObjectProvider<DispatchService> dispatch;
    private final ObjectProvider<WorkpayService> pay;
    private final ObjectProvider<PieceService> pieces;
    private final ObjectProvider<PurchaseAutomation> purchases;
    private final CuttingCrewService crew;

    /** 申购只允许取本批已确认的超裁件数及其原配码归属。 */
    @FieldResource(value = RESOURCE, purpose = FieldResource.Purpose.OUTPUT, plain = {"id", "version"})
    public record Excess(@SerializeAsString Long id, @FieldProperty String number,
                         @FieldProperty("mpsLineId") @SerializeAsString Long mpsId,
                         @FieldProperty @SerializeAsString Long mpsLineId,
                         @FieldProperty @SerializeAsString BigDecimal excessQty, Integer version,
                         @FieldProperty(resource = "mpsOrder") @SerializeAsString Long productionId,
                         @FieldProperty(resource = "mpsOrder") @SerializeAsString Long productionLineId) {
        /** 转申购时只取本批超裁增量。 */
        public BigDecimal quantity() {
            return excessQty;
        }
    }

    /** 累加历史已审实裁 -> 对比制单总数 -> 只确认本批增加的超裁件数。 */
    static int excessIncrement(BigDecimal issued, long prior, int actual) {
        check(issued.stripTrailingZeros().scale() <= 0, "制单件数必须是整数");
        // 上批已超过下达件数时，本批全部计入超裁。
        return BigDecimal.valueOf(prior + actual).subtract(issued).max(BigDecimal.ZERO)
                .min(BigDecimal.valueOf(actual)).intValueExact();
    }

    /** 同配码行审核顺序由来源锁串行保护 -> 固定超裁归属。 */
    private void confirmActual(CuttingEntity row, MpsLine source) {
        var prior = plans.selectList(Wrappers.lambdaQuery(CuttingEntity.class)
                .select(CuttingEntity::getActualQty, CuttingEntity::getApprovalSeq)
                .eq(CuttingEntity::getMpsLineId, source.id).eq(CuttingEntity::getStatus, APPROVED.name()).last(LOCK));
        // 跨部门的实裁也要计入，仅输出本批增量。
        row.setExcessQty(excessIncrement(source.quantity, prior.stream().mapToLong(CuttingEntity::getActualQty).sum(),
                row.getActualQty()));
        row.setApprovalSeq(prior.stream().mapToInt(CuttingEntity::getApprovalSeq).max().orElse(0) + 1);
    }

    /** 限定超裁、来源及审核可见性，未授权的申购不得反查件数。 */
    private boolean canReadExcess() {
        return allowed("cutting:plan:query") && allowed("mps:order:query") && sourceFields()
                && see(RESOURCE, "mpsLineId", "actualQty", "excessQty", "number", "status");
    }

    /** 锁定指定计划或批量筛选 -> 复核制单、生产配码身份 -> 提供申购来源投影。 */
    private List<Excess> excessRows(Set<Long> ids, String keyword, boolean lock) {
        if (!canReadExcess() || ids != null && ids.isEmpty()) return List.of();
        // 只接受已审且本次产生超裁量的计划。
        var q = visible(false).select(CuttingEntity::getId, CuttingEntity::getNumber, CuttingEntity::getMpsId,
                        CuttingEntity::getMpsLineId, CuttingEntity::getExcessQty, CuttingEntity::getVersion)
                .in(ids != null, CuttingEntity::getId, ids).eq(CuttingEntity::getStatus, APPROVED.name())
                .gt(CuttingEntity::getExcessQty, 0)
                .like(keyword != null && !keyword.isBlank(), CuttingEntity::getNumber, keyword)
                .orderByDesc(CuttingEntity::getCreateTime, CuttingEntity::getId);
        if (lock) q.last(LOCK);
        else if (ids == null) q.last("LIMIT 100");
        var rows = plans.selectList(q);
        if (rows.isEmpty()) return List.of();
        // 按批核对父单和子行键，行已失效时不返回对应来源。
        var docs = orders.selectList(Wrappers.lambdaQuery(MpsOrder.class).select(MpsOrder::getId, MpsOrder::getProductionId)
                .in(MpsOrder::getId, rows.stream().map(CuttingEntity::getMpsId).distinct().toList())).stream()
                .collect(Collectors.toMap(MpsOrder::getId, MpsOrder::getProductionId));
        var items = lines.selectList(Wrappers.lambdaQuery(MpsLine.class)
                .select(MpsLine::getId, MpsLine::getOrderId, MpsLine::getProductionLineId)
                .in(MpsLine::getId, rows.stream().map(CuttingEntity::getMpsLineId).distinct().toList())).stream()
                .collect(Collectors.toMap(MpsLine::getId, Function.identity()));
        var result = new ArrayList<Excess>();
        for (var row : rows) {
            var item = items.get(row.getMpsLineId());
            if (item != null && item.orderId.equals(row.getMpsId()) && docs.containsKey(item.orderId)) {
                result.add(new Excess(row.getId(), row.getNumber(), item.orderId, item.id,
                        BigDecimal.valueOf(row.getExcessQty()), row.getVersion(), docs.get(item.orderId), item.productionLineId));
            }
        }
        return result;
    }

    /** 批量回显申购来源 -> 失效或撤权时省略。 */
    public Map<Long, Excess> visibleExcesses(Set<Long> ids) {
        if (ids == null || ids.isEmpty()) return Map.of();
        return excessRows(ids, null, false).stream().collect(Collectors.toMap(Excess::id, Function.identity()));
    }

    /** 选择超裁来源 -> 按计划编号筛选。 */
    @Transactional(readOnly = true)
    public List<Excess> excesses(String keyword) {
        require(canReadExcess());
        return excessRows(null, keyword, false);
    }

    /** 申购写入在原事务中锁定裁剪计划 -> 复核超裁归属。 */
    public Excess excess(Long planId, boolean lock) {
        RequestUtil.requireOpenRoute("GET /openapi/cutting/plan/excesses");
        var result = excessRows(Set.of(planId), null, lock);
        check(!result.isEmpty(), "超裁来源已失效或不可见");
        return result.getFirst();
    }

    /** 下游只允许读取已扫码的可用工票。 */
    @FieldResource(value = RESOURCE, purpose = FieldResource.Purpose.OUTPUT, plain = {"id", "version"})
    public record Ticket(@SerializeAsString Long id, @FieldProperty String ticketNo,
                         @FieldProperty @SerializeAsString BigDecimal ticketQty,
                         @FieldProperty("mpsLineId") @SerializeAsString Long mpsId,
                         @FieldProperty @SerializeAsString Long mpsLineId, Integer version,
                         @JsonInclude(JsonInclude.Include.NON_NULL) @FieldProperty("number")
                         @SerializeAsString @Schema(hidden = true) Long planId) {
        /** 保留原工票调用契约 -> 未经可见计划复核的调用方不携带计划标识。 */
        public Ticket(Long id, String ticketNo, BigDecimal ticketQty, Long mpsId, Long mpsLineId, Integer version) {
            // 与旧投影一致，禁止用工票或配码键填充来源计划。
            this(id, ticketNo, ticketQty, mpsId, mpsLineId, version, null);
        }

        /** 下游票据编号取扎号，禁止使用计划号。 */
        public String number() {
            return ticketNo;
        }
        /** 下游可用件数取单扎件数。 */
        public BigDecimal quantity() {
            return ticketQty;
        }
    }

    /** 读取会话 -> 合并角色与个人动作权。 */
    static boolean allowed(String permission) {
        // 受控调用沿用当前代办身份。
        var user = RequestUtil.getRequestUser();
        var access = RequestUtil.getUserPermission();
        return user != null && (Boolean.TRUE.equals(user.getAdministratorFlag()) || access != null
                && access.getPermissionList() != null && access.getPermissionList().contains(permission));
    }

    /** 先查计划操作权 -> 再核对制单查询与配码字段。 */
    private void authorize(String action) {
        // 范围外来源和无权来源使用同一拒绝提示。
        require(allowed("cutting:plan:query") && allowed("cutting:plan:" + action) && allowed("mps:order:query")
                && see(RESOURCE, "mpsLineId") && sourceFields());
    }

    /** 原制单逐项复核上游生产单、款号与配码权限。 */
    private boolean sourceFields() {
        return List.of("number", "status", "productionId", "productionLineId", "quantity")
                .stream().allMatch(mps::authorized);
    }

    /** 逐项检查 -> 任何必要字段失权都不能拼接标签。 */
    private boolean see(String resource, String... keys) {
        return Arrays.stream(keys).allMatch(key -> fields.canView(resource, key));
    }

    /** 核查排产权 -> 撤权时连同关联计划一起隐藏。 */
    private boolean scheduleAllowed() {
        return allowed("supply:schedule:query") && see(RESOURCE, "scheduleId")
                && see(SupplyKind.Schedule.resource, "number", "mpsLineId", "productionId", "status", "quantity", "bizDate");
    }

    /** 排产来源只允许部门和本人原始范围，不使用关联本人扩展范围。 */
    private LambdaQueryWrapper<SupplyRecord> schedules() {
        // 按原始排产入口和数据范围过滤共享表。
        return scopes.query(Wrappers.lambdaQuery(SupplyRecord.class).eq(SupplyRecord::getKind, SupplyKind.Schedule.name()),
                DataScopeTypeEnum.SUPPLY_SCHEDULE, SupplyRecord::getDepartmentId, SupplyRecord::getCreateBy);
    }

    /** 先求可见制单集 -> 关联排产时再交叉核对 -> 在分页前限定主单范围。 */
    private LambdaQueryWrapper<CuttingEntity> visible(boolean read) {
        // 不把仅能关联查看的制单当作生产来源。
        var ids = mps.visibleOrderIds(false);
        var q = Wrappers.lambdaQuery(CuttingEntity.class);
        if (ids.isEmpty()) return q.eq(CuttingEntity::getId, 0L);
        // 排产只保存内部身份，不向调用方返回可见来源集合。
        var sourceIds = scheduleAllowed() ? supplies.selectList(schedules().select(SupplyRecord::getId)
                .isNotNull(SupplyRecord::getMpsLineId)).stream().map(SupplyRecord::getId).toList() : List.<Long>of();
        q.in(CuttingEntity::getMpsId, ids).and(group -> group.isNull(CuttingEntity::getScheduleId)
                .or(!sourceIds.isEmpty()).in(!sourceIds.isEmpty(), CuttingEntity::getScheduleId, sourceIds));
        // 所有写操作包括扫码都使用原始操作范围。
        return read ? scopes.read(q, DataScopeTypeEnum.CUTTING_PLAN, CuttingEntity::getDepartmentId, CuttingEntity::getCreateBy)
                : scopes.query(q, DataScopeTypeEnum.CUTTING_PLAN, CuttingEntity::getDepartmentId, CuttingEntity::getCreateBy);
    }

    /** 先核查制单来源 -> 返回动态字段可见的计划主键。 */
    public List<Long> visibleIds(List<Long> subset) {
        // 空集合不可展开为全量。
        authorize("query");
        if (subset != null && subset.isEmpty()) return List.of();
        return plans.selectList(visible(false).select(CuttingEntity::getId)
                .in(subset != null, CuttingEntity::getId, subset)).stream().map(CuttingEntity::getId).toList();
    }

    /** 复核操作和状态 -> 只允许在原草稿范围写入动态字段。 */
    public void verifyExtensionUpdate(Long id) {
        authorize("update");
        require(see(RESOURCE, "status"));
        check(DRAFT.name().equals(plan(id, true).getStatus()), "只有草稿可以编辑");
    }

    /** 核验筛选字段 -> 应用表头和动态条件 -> 批量投影主单。 */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PageResult<CuttingVO> page(CuttingQueryDTO input) {
        // 先复核开放来源，避免读取计划后再改变上游授权。
        boolean people = CuttingCrewService.projection(Boolean.TRUE.equals(input.getCrewDetails()));
        authorize("query");
        // 筛选条件在计数和分页前应用。
        var q = visible(true);
        if (input.getKeyword() != null && !input.getKeyword().isBlank()) {
            require(see(RESOURCE, "number"));
            q.like(CuttingEntity::getNumber, input.getKeyword().strip());
        }
        if (input.getStatus() != null) {
            require(see(RESOURCE, "status"));
            q.eq(CuttingEntity::getStatus, input.getStatus());
        }
        // 仅本表授权的固定列参加表头排序和过滤。
        var columns = Map.<String, SFunction<CuttingEntity, ?>>of("number", CuttingEntity::getNumber,
                "status", CuttingEntity::getStatus, "quantity", CuttingEntity::getQuantity, "marker", CuttingEntity::getMarker,
                "cutDate", CuttingEntity::getCutDate, "layers", CuttingEntity::getLayers, "ratio", CuttingEntity::getRatio,
                "bundleSize", CuttingEntity::getBundleSize);
        PageUtil.applyHeaders(input, q, columns).orderByDesc(CuttingEntity::getCreateTime, CuttingEntity::getId);
        // 复用设计查询，避免内存过滤造成总数泄露。
        Page<CuttingEntity> page = plans.selectPage(PageUtil.convert2PageQuery(input),
                design.restrict(q, RESOURCE, input.getExtensionFilter()));
        var values = page.getRecords().stream().map(this::project).toList();
        // 同一快照下，按已核准的当页计划一次装配各岗责任人。
        if (people) crew.attach(values);
        design.fill(RESOURCE, values);
        return PageUtil.convert2PageResult(page, values);
    }

    /** 复制业务字段 -> 由已注册的字段模型按原制单权限过滤款色码。 */
    private CuttingVO project(CuttingEntity row) {
        // 不复制实体状态到任何可写对象。
        var result = new CuttingVO();
        BeanUtils.copyProperties(row, result, "mpsId", "loosenEmployeeIds", "spreadEmployeeIds",
                "cutEmployeeIds", "bindEmployeeIds");
        // 原计划在查询阶段已核验制单、配码权限和来源范围，只在管理端提供制单主键。
        if (localReference() && see(RESOURCE, "mpsLineId") && mps.authorized("number")) result.setMpsId(row.getMpsId());
        // 制单自身的查看权与生产单行、款号档案权限共同决定投影。
        if (!mps.authorized("itemCode")) result.setItemCode(null);
        if (!mps.authorized("color")) result.setColor(null);
        if (!mps.authorized("sizeName")) result.setSizeName(null);
        return result;
    }

    /**
     * 复核原制单范围 -> 若有派工则解析真实工票 -> 锁已审核计划，串行分配工序计时件数。
     * @param planId 直接选择的裁剪计划或原计时记录的计划主键
     * @param ticketId 由派工服务核准的实际工票主键
     * @return 仅供其他业务服务在当前事务内核对上限和制单的最小投影
     */
    public CuttingEntity lockTimingPlan(Long planId, Long ticketId) {
        RequestUtil.requireOpenRoute("GET /openapi/cutting/plan/{id}");
        authorize("query");
        require(see(RESOURCE, "number", "status", "quantity", "actualQty"));
        if (ticketId != null) {
            // 派工来源已锁定工票，仍须比对原计划归属。
            var card = cards.selectOne(Wrappers.lambdaQuery(CuttingTicketEntity.class)
                    .select(CuttingTicketEntity::getPlanId).eq(CuttingTicketEntity::getId, ticketId));
            check(card != null && (planId == null || planId.equals(card.getPlanId())), "计时工票与计划不一致");
            planId = card.getPlanId();
        }
        // 一张计划的所有员工和工序共用此锁，撤审也须持有同一锁。
        var row = plans.selectOne(visible(false).select(CuttingEntity::getId, CuttingEntity::getNumber,
                CuttingEntity::getMpsId, CuttingEntity::getQuantity, CuttingEntity::getActualQty)
                .eq(CuttingEntity::getId, planId).eq(CuttingEntity::getStatus, APPROVED.name()).last(LOCK));
        check(row != null && row.getActualQty() != null && row.getQuantity() != null, "请先核对已审核计划和实裁件数");
        return row;
    }

    /** 复核范围 -> 详情查询，写操作锁主单串行处理。 */
    private CuttingEntity plan(Long id, boolean lock) {
        // 单据已超范围时不返回状态或存在性信息。
        var row = plans.selectOne(visible(!lock).eq(CuttingEntity::getId, id).last(lock, LOCK));
        check(row != null, "裁剪计划不可用");
        return row;
    }

    /** 读取计划 -> 批量读取动态列 -> 仅有明细查看权时展示扎包。 */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public CuttingVO detail(Long id) {
        // 原调用不为开放应用隐式增加人员字段。
        return detail(id, false);
    }

    /** 显式请求且核准员工来源后，按计划及人员原范围读取各岗资料。 */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public CuttingVO detail(Long id, boolean requested) {
        // 管理端按正常原档字段权回显，开放端需单独声明。
        boolean people = CuttingCrewService.projection(requested);
        authorize("query");
        // 主单权限先于明细查询。
        var result = project(plan(id, false));
        if (people) crew.attach(List.of(result));
        design.fill(RESOURCE, List.of(result));
        if (see(RESOURCE, "tickets")) {
            // 已作废号码保留历史追溯，但不能再次扫码。
            result.setTickets(cards.selectList(Wrappers.lambdaQuery(CuttingTicketEntity.class)
                    .eq(CuttingTicketEntity::getPlanId, id).orderByAsc(CuttingTicketEntity::getSeq)).stream().map(card -> {
                // 每个属性按工票字段授权序列化。
                var view = new CuttingVO.Bundle();
                BeanUtils.copyProperties(card, view);
                return view;
            }).toList());
        }
        return result;
    }

    /**
     * 选单与新建均使用当前配置。开关开启时先复核许可查看权，防止通过候选数量猜测隐藏状态。
     *
     * @return 本次新建是否须有制单开裁许可
     * @throws BusinessException 许可受控且当前人不能查看时拒绝
     */
    private boolean cutAllowanceRequired() {
        // 未启用时不增加历史用户的权限依赖。
        boolean required = automation.get(CuttingPolicies.CUT_REQUIRED);
        require(!required || mps.authorized("cutAllowedFlag"));
        return required;
    }

    /** 读取已审制单 -> 按制单行匹配已审排产 -> 批量扣除全部有效计划。 */
    @Transactional(readOnly = true)
    public List<CuttingVO.Source> sources(CuttingDTO.Search input) {
        authorize("query");
        // 受控应用还需有实际来源选单路由授权。
        RequestUtil.requireOpenRoute("GET /openapi/mps/order/executions");
        if (scheduleAllowed()) RequestUtil.requireOpenRoute("GET /openapi/supply/Schedule/{id}");
        require(see(RESOURCE, "quantity", "cutDate"));
        // 必须先过滤开裁许可再取前一百张，否则未许可制单可能挤掉可用来源。
        boolean required = cutAllowanceRequired();
        // 来源只接受制单范围内已审头，支持按完整制单号缩小选择范围。
        var ids = mps.visibleOrderIds(false);
        if (ids.isEmpty()) return List.of();
        var docs = orders.selectList(Wrappers.lambdaQuery(MpsOrder.class)
                .select(MpsOrder::getId, MpsOrder::getNumber, MpsOrder::getVersion)
                .in(MpsOrder::getId, ids).eq(MpsOrder::getStatus, MpsService.APPROVED)
                .eq(required, MpsOrder::getCutAllowedFlag, true)
                .eq(input.mpsId() != null, MpsOrder::getId, input.mpsId())
                .like(input.keyword() != null && !input.keyword().isBlank(), MpsOrder::getNumber, input.keyword())
                .orderByDesc(MpsOrder::getCreateTime, MpsOrder::getId).last("LIMIT 100")).stream()
                .collect(Collectors.toMap(MpsOrder::getId, Function.identity()));
        if (docs.isEmpty()) return List.of();
        // 配码、排产和已占件数均按稳定行键批量读取。
        var items = lines.selectList(Wrappers.lambdaQuery(MpsLine.class)
                .select(MpsLine::getId, MpsLine::getOrderId, MpsLine::getQuantity, MpsLine::getItemCode,
                        MpsLine::getColor, MpsLine::getSizeName)
                .in(MpsLine::getOrderId, docs.keySet()).orderByDesc(MpsLine::getCreateTime, MpsLine::getId));
        if (items.isEmpty()) return List.of();
        var keys = items.stream().map(MpsLine::getId).toList();
        var schedules = scheduleAllowed() ? supplies.selectList(schedules().select(SupplyRecord::getId, SupplyRecord::getNumber,
                        SupplyRecord::getBizDate, SupplyRecord::getQuantity, SupplyRecord::getMpsLineId, SupplyRecord::getVersion)
                .eq(SupplyRecord::getStatus, MpsService.APPROVED).in(SupplyRecord::getMpsLineId, keys)
                .orderByDesc(SupplyRecord::getCreateTime, SupplyRecord::getId)).stream()
                .collect(Collectors.groupingBy(SupplyRecord::getMpsLineId)) : Map.<Long, List<SupplyRecord>>of();
        // 草稿也占量，不能只统计当前部门可见的单据。
        var reservations = plans.selectList(claims(keys)).stream().collect(Collectors.groupingBy(CuttingEntity::getMpsLineId));
        var result = new ArrayList<CuttingVO.Source>();
        // 每列独立复核上游许可，失去尺码查看权不会使整条工票失效。
        // 候选只使用前面已查到的制单主档，开放调用不增加制单键。
        boolean local = localReference();
        // 原制单展示列继续独立裁剪。
        boolean showItem = mps.authorized("itemCode");
        boolean showColor = mps.authorized("color");
        boolean showSize = mps.authorized("sizeName");
        for (var item : items) {
            // 同一配码行可手工直转或按排产分次转，两个入口共用件数上限。
            var doc = docs.get(item.orderId);
            var used = reservations.getOrDefault(item.id, List.of());
            for (var schedule : schedules.getOrDefault(item.id, List.of())) {
                var count = available(item.quantity, schedule, used);
                if (count > 0) result.add(new CuttingVO.Source(item.id, doc.number, schedule.id, schedule.number,
                        showItem ? item.itemCode : null, showColor ? item.color : null, showSize ? item.sizeName : null,
                        schedule.bizDate, count, schedule.version, local ? doc.id : null));
            }
            var count = available(item.quantity, null, used);
            if (count > 0) result.add(new CuttingVO.Source(item.id, doc.number, null, null,
                    showItem ? item.itemCode : null, showColor ? item.color : null, showSize ? item.sizeName : null,
                    DateUtil.today(), count, doc.version, local ? doc.id : null));
        }
        return result;
    }

    /** 限定配码行 -> 排除已作废计划。 */
    private LambdaQueryWrapper<CuttingEntity> claims(Collection<Long> lineIds) {
        return Wrappers.lambdaQuery(CuttingEntity.class).select(CuttingEntity::getMpsLineId, CuttingEntity::getScheduleId,
                CuttingEntity::getQuantity).in(CuttingEntity::getMpsLineId, lineIds).ne(CuttingEntity::getStatus, VOID.name());
    }

    /** 制单余量 -> 与所选排产余量取小值 -> 仅允许完整件数。 */
    static int available(BigDecimal quantity, SupplyRecord schedule, List<CuttingEntity> claims) {
        // 不足一整件不能成扎。
        var limit = quantity.subtract(BigDecimal.valueOf(claims.stream().mapToLong(CuttingEntity::getQuantity).sum()));
        if (schedule != null) {
            // 只扣本次关联排产的已转量。
            long used = claims.stream().filter(c -> schedule.id.equals(c.getScheduleId())).mapToLong(CuttingEntity::getQuantity).sum();
            limit = limit.min(schedule.quantity.subtract(BigDecimal.valueOf(used)));
        }
        return limit.max(BigDecimal.ZERO).min(BigDecimal.valueOf(Integer.MAX_VALUE)).intValue();
    }

    /** 只允许从原始操作范围锁定生效排产 -> 校验配码归属。 */
    private SupplyRecord schedule(Long id, Long lineId) {
        if (id == null) return null;
        require(scheduleAllowed());
        RequestUtil.requireOpenRoute("GET /openapi/supply/Schedule/{id}");
        // 先锁排产再复核生产行，与排产冲销锁顺序相同。
        var row = supplies.selectOne(schedules().eq(SupplyRecord::getId, id).eq(SupplyRecord::getMpsLineId, lineId)
                .eq(SupplyRecord::getStatus, MpsService.APPROVED).last(LOCK));
        check(row != null, "原排产已失效或不在操作范围");
        return row;
    }

    /** 读取公司开关 -> 只为已绑定配码行的排产生成草稿 -> 失败回滚排产审核。 */
    public void fromSchedule(SupplyRecord row) {
        if (!automation.get(CuttingPolicies.ENABLED)) return;
        // 外部应用另需显式开通目标路由，操作身份也要有裁剪新增权。
        RequestUtil.requireOpenRoute("POST /openapi/cutting/plan");
        check(row.quantity.stripTrailingZeros().scale() <= 0 && row.quantity.signum() > 0
                && row.quantity.compareTo(BigDecimal.valueOf(100000000)) <= 0, "自动转裁剪要求排产为有效整数件");
        // 通过代理进入普通新建和审计切面，未自动审核。
        self.getObject().create(new CuttingDTO(null, null, row.mpsLineId, row.id, row.version, row.quantity.intValueExact(), null,
                row.bizDate, row.quantity.intValueExact(), null, null, null, null, null, null,
                null, null, null, null, null));
    }

    /** 复核批转及单张新增权 -> 依次锁排产和配码 -> 逐行调用原转入流程 -> 返回原输入顺序的主键。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public List<String> createBatch(CuttingDTO.Batch input) {
        // 先按各单已指定的岗位复核来源，不能借批量转入绕过实际员工权限。
        input.plans().forEach(CuttingCrewService::checkSource);
        // 显式验证应用授权。批量能力不能代替原单新增能力。
        authorize("batch");
        authorize("add");
        RequestUtil.requireOpenRoute("POST /openapi/cutting/plan");
        // 先按稳定顺序判重，并在任何配码占用之前锁完本批排产。
        var ordered = batchOrder(input.plans());
        // 锁定前校验来源填写权，避免通过批量入口探测无权来源。
        writable("mpsLineId", true);
        if (ordered.stream().anyMatch(item -> item.scheduleId() != null)) writable("scheduleId", true);
        // 后续逐张校验时复用同一事务内持有的排产锁。
        ordered.stream().filter(item -> item.scheduleId() != null).sorted(Comparator.comparing(CuttingDTO::scheduleId))
                .forEachOrdered(item -> schedule(item.scheduleId(), item.mpsLineId()));
        // 配码主键与新增计划主键一一对应。代理调用保留每张计划的审计和动态字段校验。
        Map<Long, String> created = new HashMap<>();
        for (var item : ordered) {
            // 任一行来源失效、版本或余量冲突时回滚全批。
            created.put(item.mpsLineId(), self.getObject().create(item).toString());
        }
        // 依据用户提交顺序返回，不能将内部加锁顺序当作响应顺序。
        return input.plans().stream().map(item -> created.get(item.mpsLineId())).toList();
    }

    /** 按配码主键判重 -> 排产与直接转入共享一条配码上限 -> 返回稳定加锁顺序。 */
    static List<CuttingDTO> batchOrder(List<CuttingDTO> plans) {
        // 同一配码即使来源排产不同也不能复用同一轮可裁余量。
        Map<Long, CuttingDTO> ordered = new TreeMap<>();
        for (var item : plans) {
            // 在发号前拒绝整批中缺失或重复的配码行。
            check(item.mpsLineId() != null && ordered.putIfAbsent(item.mpsLineId(), item) == null,
                    "请为每行选择不同的制单配码，同一配码不能同时直接转入和按排产转入");
        }
        // 不重排请求体，以便按原顺序返回。
        return List.copyOf(ordered.values());
    }

    /** 按排产和制单锁顺序复核身份 -> 锁有效占量 -> 保存草稿和动态值。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.CUTTING_PLAN_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "转裁剪计划")
    public Long create(CuttingDTO input) {
        // 排产转单不会推定任何员工。
        CuttingCrewService.checkSource(input);
        authorize("add");
        RequestUtil.requireOpenRoute("GET /openapi/mps/order/executions");
        // 先核实建单部门，再进入来源锁。自动生成同样不能越过目标数据范围。
        var departmentId = RequestUtil.getRequestUser().getDepartmentId();
        require(canCreate(resolver.resolve(DataScopeTypeEnum.CUTTING_PLAN), departmentId));
        check(input.id() == null && input.version() == null && input.mpsLineId() != null && input.sourceVersion() != null
                && input.remaining() != null && input.quantity() != null && input.cutDate() != null, "请重新选择制单来源并填写日期与件数");
        // 自动转单也不得替代来源写入权。
        writable("mpsLineId", true);
        if (input.scheduleId() != null) writable("scheduleId", true);
        var schedule = schedule(input.scheduleId(), input.mpsLineId());
        // 先定位生产单配码，锁后由制单领域按实际归属与订单状态重新校验。
        var ref = lines.selectOne(Wrappers.lambdaQuery(MpsLine.class).select(MpsLine::getProductionLineId)
                .eq(MpsLine::getId, input.mpsLineId()));
        check(ref != null && (schedule == null || ref.productionLineId.equals(schedule.productionId)), "制单配码与排产不匹配");
        var item = mps.executionLine(input.mpsLineId(), ref.productionLineId, true);
        var doc = mps.get(item.orderId, true);
        // 手工、批量及排产自动创建都走这里。持有制单锁复查许可，排产版本不能替代制单许可。
        if (cutAllowanceRequired()) check(Boolean.TRUE.equals(doc.cutAllowedFlag), "请先在生产制单允许开裁，再重新选单");
        check(input.sourceVersion().equals(schedule == null ? doc.version : schedule.version), "来源版本已变化，请重新选择");
        // 传入选择来源时的可裁量，成功后重放旧请求不能再占用一次。
        var used = plans.selectList(claims(List.of(item.id)).last(LOCK));
        int remaining = available(item.quantity, schedule, used);
        check(input.remaining() == remaining && input.quantity() <= remaining, "可裁件数已变化或不足，请重新选单");
        var row = new CuttingEntity();
        // 保存来源身份及显示字段，原字段查看权在输出时继续生效。
        row.setMpsId(doc.id);
        row.setMpsLineId(item.id);
        row.setMpsNumber(doc.number);
        row.setScheduleId(input.scheduleId());
        row.setScheduleNumber(schedule == null ? null : schedule.number);
        row.setItemCode(item.itemCode);
        row.setColor(item.color);
        row.setSizeName(item.sizeName);
        row.setStatus(DRAFT.name());
        row.setDepartmentId(departmentId);
        // 与普通修改共用录入规则，未授权字段不得借自动转单带入。
        patch(row, input, true);
        // 主单来源全部核准后再锁本单员工，批量创建逐单保留实际选择。
        var assignments = crew.prepare(row, null, input);
        design.validateRequired(RESOURCE, row, null);
        RequestUtil.verifyCurrentSession();
        row.setNumber(numbers.generateOrderNo(BizOrderTypeEnum.CUTTING_PLAN));
        check(plans.insert(row) == 1, "生成裁剪计划失败");
        crew.save(row.getId(), assignments);
        design.save(RESOURCE, row.getId(), input.extensions(), true);
        log.info("裁剪计划 - 新建, id: {}", row.getId());
        return row.getId();
    }

    /** 校验建单部门 -> 本人类范围按本人边界判断，其余按部门白名单。 */
    static boolean canCreate(ResolvedDataScope scope, Long departmentId) {
        return departmentId != null && switch (scope.kind()) {
            case ALL, SELF_OR_DEPARTMENTS -> true;
            case SELF -> scope.departmentId() == null || departmentId.equals(scope.departmentId());
            case DEPARTMENTS -> scope.departmentIds().contains(departmentId);
            default -> false;
        };
    }

    /** 对逐项提交的字段区分新建与编辑 -> 省略项沿用当前锁定值，空文本清空。 */
    private boolean patch(CuttingEntity row, CuttingDTO input, boolean create) {
        // 仅更新实际提交的业务键。
        boolean changed = false;
        if (input.actualQty() != null) {
            // 实裁允许高于计划，差额在审核锁内按制单行累计，不改变原计划占量。
            writable("actualQty", create);
            changed |= !Objects.equals(row.getActualQty(), input.actualQty());
            row.setActualQty(input.actualQty());
        }
        if (input.cutDate() != null) {
            // 计划裁剪日使用当前操作的字段授权。
            writable("cutDate", create);
            changed |= !Objects.equals(row.getCutDate(), input.cutDate());
            row.setCutDate(input.cutDate());
        }
        if (input.quantity() != null) {
            // 计划件数使用当前操作的字段授权。
            writable("quantity", create);
            changed |= !Objects.equals(row.getQuantity(), input.quantity());
            row.setQuantity(input.quantity());
        }
        if (input.marker() != null) {
            // 唛架号使用当前操作的字段授权。
            writable("marker", create);
            changed |= !Objects.equals(row.getMarker(), input.marker());
            row.setMarker(input.marker().strip());
        }
        if (input.markerLength() != null) {
            // 唛架长度（米）使用当前操作的字段授权。
            writable("markerLength", create);
            changed |= !Objects.equals(row.getMarkerLength(), input.markerLength());
            row.setMarkerLength(input.markerLength());
        }
        if (input.layers() != null) {
            // 拉布层数使用当前操作的字段授权。
            writable("layers", create);
            changed |= !Objects.equals(row.getLayers(), input.layers());
            row.setLayers(input.layers());
        }
        if (input.ratio() != null) {
            // 每层件数使用当前操作的字段授权。
            writable("ratio", create);
            changed |= !Objects.equals(row.getRatio(), input.ratio());
            row.setRatio(input.ratio());
        }
        if (input.bundleSize() != null) {
            // 每扎件数使用当前操作的字段授权。
            writable("bundleSize", create);
            changed |= !Objects.equals(row.getBundleSize(), input.bundleSize());
            row.setBundleSize(input.bundleSize());
        }
        if (input.remark() != null) {
            // 备注使用当前操作的字段授权。
            writable("remark", create);
            changed |= !Objects.equals(row.getRemark(), input.remark());
            row.setRemark(input.remark().strip());
        }
        check(row.getCutDate().getYear() >= 1000 && row.getCutDate().getYear() <= 9999, "计划日期超出范围");
        return changed;
    }

    /** 先核实查看权 -> 再按操作校验录入权。 */
    private void writable(String field, boolean create) {
        require(see(RESOURCE, field) && fields.canEdit(create ? RESOURCE + "Create" : RESOURCE, field));
    }

    /** 锁定草稿 -> 合并变更并再次校验有效件数 -> 更新主单和动态列。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.CUTTING_PLAN_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "修改裁剪计划")
    public Long update(CuttingDTO input) {
        // 岗位变更先核准员工来源，改期时另核全部原有登记。
        CuttingCrewService.checkSource(input);
        authorize("update");
        require(see(RESOURCE, "status"));
        check(input.id() != null && input.version() != null && input.mpsLineId() == null && input.scheduleId() == null
                && input.sourceVersion() == null && input.remaining() == null, "草稿不得重绑来源");
        // 先读不可变来源键，再锁来源和计划，以最新已占数量为准。
        var identity = plan(input.id(), false);
        var schedule = schedule(identity.getScheduleId(), identity.getMpsLineId());
        var item = lockedLine(identity);
        var row = plan(input.id(), true);
        check(DRAFT.name().equals(row.getStatus()) && input.version().equals(row.getVersion()), EXPIRED);
        // 保留修改前的值，供公司必填和差异规则核对。
        var old = new CuttingEntity();
        BeanUtils.copyProperties(row, old);
        boolean changed = patch(row, input, false);
        if (input.quantity() != null) {
            // 原单不重复扣量。
            var used = plans.selectList(claims(List.of(item.id)).ne(CuttingEntity::getId, row.getId()).last(LOCK));
            check(row.getQuantity() <= available(item.quantity, schedule, used), "件数超过可裁余量");
        }
        // 保留未提交岗位。人员变化单独触发原计划版本更新。
        var assignments = crew.prepare(row, old, input);
        authorize("update");
        design.validateRequired(RESOURCE, row, old);
        RequestUtil.verifyCurrentSession();
        boolean dynamic = design.save(RESOURCE, row.getId(), input.extensions(), false);
        check(changed || dynamic || !assignments.isEmpty(), "没有实际变更");
        persist(row, DRAFT.name());
        crew.save(row.getId(), assignments);
        return row.getId();
    }

    /** 定位配码行 -> 按制单服务原权限与生产单状态加锁。 */
    private MpsLine lockedLine(CuttingEntity row) {
        RequestUtil.requireOpenRoute("GET /openapi/mps/order/executions");
        var source = lines.selectOne(Wrappers.lambdaQuery(MpsLine.class).select(MpsLine::getProductionLineId)
                .eq(MpsLine::getId, row.getMpsLineId()).eq(MpsLine::getOrderId, row.getMpsId()));
        check(source != null, "原制单配码行不可用");
        return mps.executionLine(row.getMpsLineId(), source.productionLineId, true);
    }

    /** 条件更新 -> 校验原范围、原状态及乐观版本 -> 失败整单回滚。 */
    private void persist(CuttingEntity row, String previous) {
        RequestUtil.verifyCurrentSession();
        // 仅通过条件定位主键，不修改主键值。
        var condition = Wrappers.lambdaUpdate(CuttingEntity.class).eq(CuttingEntity::getId, row.getId())
                .eq(CuttingEntity::getStatus, previous);
        var change = new CuttingEntity();
        BeanUtils.copyProperties(row, change, "id", "createBy", "createTime", "updateBy", "updateTime");
        check(plans.update(change, scopes.update(condition, DataScopeTypeEnum.CUTTING_PLAN,
                CuttingEntity::getDepartmentId, CuttingEntity::getCreateBy)) == 1, EXPIRED);
        log.info("裁剪计划 - 推进版本, id: {}", row.getId());
    }

    /** 独立校验审核并扎包 -> 执行工票状态机，成功后记录变更。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.CUTTING_PLAN_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "审核并扎包")
    public Long approve(CuttingDTO.Action input) {
        return transition("approve", input);
    }

    /** 独立校验撤审 -> 执行工票状态机，成功后记录变更。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.CUTTING_PLAN_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "撤审")
    public Long unapprove(CuttingDTO.Action input) {
        return transition("unapprove", input);
    }

    /** 独立校验作废 -> 执行工票状态机，成功后记录变更。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.CUTTING_PLAN_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "作废")
    public Long voidPlan(CuttingDTO.Action input) {
        return transition("void", input);
    }

    /** 独立校验拆扎 -> 执行工票状态机，成功后记录变更。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.CUTTING_PLAN_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "拆扎")
    public Long split(CuttingDTO.Action input) {
        return transition("split", input);
    }

    /** 独立校验工票扫码 -> 执行工票状态机，成功后记录变更。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.CUTTING_PLAN_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "工票扫码")
    public Long scan(CuttingDTO.Action input) {
        return transition("scan", input);
    }

    /** 独立校验撤销扫码 -> 执行工票状态机，成功后记录变更。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.CUTTING_PLAN_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "撤销扫码")
    public Long unscan(CuttingDTO.Action input) {
        return transition("unscan", input);
    }

    /** 独立校验登记异常卡 -> 执行工票状态机，成功后记录变更。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.CUTTING_PLAN_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "登记异常卡")
    public Long exception(CuttingDTO.Action input) {
        return transition("exception", input);
    }

    /** 独立校验恢复异常卡 -> 执行工票状态机，成功后记录变更。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.CUTTING_PLAN_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "恢复异常卡")
    public Long restore(CuttingDTO.Action input) {
        return transition("restore", input);
    }

    /** 核对计划和原单 -> 复核版本 -> 处理扎包或工票 -> 主单推进一次版本。 */
    private Long transition(String action, CuttingDTO.Action input) {
        authorize(action);
        require(see(RESOURCE, "status"));
        // 正向流转要求原制单和生产订单仍有效，撤销操作保留历史占用释放路径。
        // 审核和撤审锁同一配码行，串行确认超裁增量。
        MpsLine source = null;
        if (Set.of("approve", "unapprove", "scan", "split").contains(action)) {
            var identity = plan(input.id(), false);
            schedule(identity.getScheduleId(), identity.getMpsLineId());
            source = lockedLine(identity);
        }
        var row = plan(input.id(), true);
        check(input.version().equals(row.getVersion()), EXPIRED);
        String previous = row.getStatus();
        boolean main = Set.of("approve", "unapprove", "void").contains(action);
        check(main == (input.ticketNo() == null) && "split".equals(action) == (input.splitQty() != null)
                && "exception".equals(action) == (input.reason() != null), "请检查本次动作所需的工票信息");
        // 先确认会话再产生任何工票副作用。
        RequestUtil.verifyCurrentSession();
        if ("void".equals(action)) {
            check(DRAFT.name().equals(previous), "请先撤审");
            row.setStatus(VOID.name());
        } else {
            require(see(RESOURCE, "tickets", "ticketNo", "ticketQty", "ticketStatus"));
            if ("approve".equals(action)) {
                require(see(RESOURCE, "marker", "markerLength", "layers", "ratio", "quantity", "actualQty", "bundleSize"));
                check(DRAFT.name().equals(previous), "仅草稿可审核");
                // 发号前查核已登记人员，按原裁剪日判断。撤审和作废不依赖今日在职。
                crew.prepare(row, row, null);
                authorize("approve");
                // 每个工票由通用发号器生成独立扫码值。
                generate(row);
                confirmActual(row, source);
                row.setStatus(APPROVED.name());
            } else {
                check(APPROVED.name().equals(previous), "请先审核裁剪计划");
                if ("unapprove".equals(action)) {
                // 直接按计划登记的计时未必有扫码工票，不可只依赖工票占用。
                pay.getObject().requireTimingPlanFree(row.getId());
                    check(plans.selectList(Wrappers.lambdaQuery(CuttingEntity.class).select(CuttingEntity::getId)
                            .eq(CuttingEntity::getMpsLineId, row.getMpsLineId()).eq(CuttingEntity::getStatus, APPROVED.name())
                            .gt(CuttingEntity::getApprovalSeq, row.getApprovalSeq()).last(LOCK)).isEmpty(),
                            "请先按审核顺序撤销同配码行的后续裁剪计划");
                    purchases.getObject().requireExcessReleased(row.getId(), row.getMpsId(), false);
                    row.setExcessQty(null);
                    row.setApprovalSeq(null);
                    // 扫码必须先逐扎撤销，历史号码永久作废。
                    var active = cards.selectList(Wrappers.lambdaQuery(CuttingTicketEntity.class)
                            .eq(CuttingTicketEntity::getPlanId, row.getId()).ne(CuttingTicketEntity::getTicketStatus, VOID.name())
                            .orderByAsc(CuttingTicketEntity::getSeq).last(LOCK));
                    check(!active.isEmpty() && active.stream().allMatch(t -> READY.name().equals(t.getTicketStatus())),
                            "请先撤销扫码并恢复异常工票");
                    for (var card : active) {
                        card.setTicketStatus(VOID.name());
                        saveCard(card, READY.name());
                    }
                    row.setStatus(DRAFT.name());
                } else {
                    // 限定单据和工票号，拒绝跨单输入。
                    var card = cards.selectOne(Wrappers.lambdaQuery(CuttingTicketEntity.class)
                            .eq(CuttingTicketEntity::getPlanId, row.getId())
                            .eq(CuttingTicketEntity::getTicketNo, input.ticketNo()).last(LOCK));
                    check(card != null, "本计划找不到此工票");
                    changeCard(card, action, input);
                }
            }
        }
        persist(row, previous);
        return row.getId();
    }

    /** 验证唛架和铺布配比 -> 计算整扎和尾扎，拆分不增减总件数。 */
    static List<Integer> bundles(CuttingEntity row) {
        check(row.getMarker() != null && !row.getMarker().isBlank() && row.getMarkerLength() != null
                && row.getMarkerLength().signum() > 0 && row.getLayers() != null && row.getLayers() > 0
                && row.getRatio() != null && row.getRatio() > 0 && row.getBundleSize() != null && row.getBundleSize() > 0,
                "请先完整填写唛架、长度、拉布层数、每层及每扎件数");
        check(row.getActualQty() != null && row.getActualQty() > 0, "请独立录入实际裁剪件数");
        check((long) row.getLayers() * row.getRatio() == row.getActualQty(), "拉布层数乘每层件数必须等于实裁件数");
        int count = Math.ceilDiv(row.getActualQty(), row.getBundleSize());
        check(count <= MAX_BUNDLES, "单次扎数超过 1000，请调整每扎件数或分单");
        var result = new ArrayList<Integer>(count);
        // 尾扎仅使用分完后余下的件数。
        for (int i = 0; i < count; i++) result.add(Math.min(row.getBundleSize(), row.getActualQty() - i * row.getBundleSize()));
        return result;
    }

    /** 核验配比 -> 批量生成票号 -> 按扎序持久化，单张失败整体回滚。 */
    private void generate(CuttingEntity row) {
        var quantities = bundles(row);
        var codes = numbers.generateOrderNos(BizOrderTypeEnum.CUTTING_TICKET, quantities.size()).iterator();
        int seq = lastSeq(row.getId());
        for (int quantity : quantities) insertCard(row.getId(), ++seq, quantity, codes.next(), null);
    }

    /** 查找最大历史扎序 -> 重新审核时继续编号。 */
    private int lastSeq(Long planId) {
        var last = cards.selectOne(Wrappers.lambdaQuery(CuttingTicketEntity.class).select(CuttingTicketEntity::getSeq)
                .eq(CuttingTicketEntity::getPlanId, planId).orderByDesc(CuttingTicketEntity::getSeq).last("LIMIT 1 FOR UPDATE"));
        return last == null ? 0 : last.getSeq();
    }

    /** 绑定主单和原扎号 -> 只允许新增待扫码工票。 */
    private void insertCard(Long planId, int seq, int quantity, String code, String parentNo) {
        var card = new CuttingTicketEntity();
        card.setPlanId(planId);
        card.setSeq(seq);
        card.setTicketNo(code);
        card.setTicketQty(quantity);
        card.setParentNo(parentNo);
        card.setTicketStatus(READY.name());
        check(cards.insert(card) == 1, "生成工票失败");
    }

    /** 校验状态 -> 计算单扎的目标状态，重复扫码和先后顺序错误都拒绝。 */
    static String nextState(String state, String action) {
        return switch (action) {
            case "unscan" -> {
                check(SCANNED.name().equals(state), "该工票尚未扫码");
                yield READY.name();
            }
            case "restore" -> {
                check(EXCEPTION.name().equals(state), "只有异常卡可恢复");
                yield READY.name();
            }
            case "scan", "split", "exception" -> {
                check(READY.name().equals(state), "工票已扫码、异常或作废，不能重复操作");
                yield "scan".equals(action) ? SCANNED.name() : "split".equals(action) ? READY.name() : EXCEPTION.name();
            }
            default -> throw new BusinessException(UserErrorCode.PARAM_ERROR, "不支持该工票操作");
        };
    }

    /** 复核状态 -> 按动作处理下游、扫码、异常或拆扎 -> 校验原状态与版本。 */
    private void changeCard(CuttingTicketEntity card, String action, CuttingDTO.Action input) {
        String old = card.getTicketStatus();
        card.setTicketStatus(nextState(old, action));
        switch (action) {
            case "scan" -> card.setScanTime(DateUtil.now());
            case "unscan" -> {
                // 必须排除所有部门的下游引用，不能只核对可见派工、工资和裁片。
                dispatch.getObject().requireTicketFree(card.getId());
                pay.getObject().requireFree("CUT", card.getId());
                pieces.getObject().requireUnused(List.of(card.getId()));
                card.setScanTime(null);
            }
            case "exception" -> {
                writable("reason", false);
                check(!input.reason().isBlank(), "请填写异常原因");
                card.setReason(input.reason().strip());
            }
            case "restore" -> {
                // 保留上次异常原因，恢复不允许修改备注。
                require(see(RESOURCE, "reason"));
            }
            case "split" -> {
                writable("ticketQty", false);
                check(input.splitQty() < card.getTicketQty(), "拆出件数必须小于原扎件数");
                // 原票保留剩余件数，子票追溯原票，不复用工票号。
                card.setTicketQty(card.getTicketQty() - input.splitQty());
                insertCard(card.getPlanId(), lastSeq(card.getPlanId()) + 1, input.splitQty(),
                        numbers.generateOrderNo(BizOrderTypeEnum.CUTTING_TICKET), card.getTicketNo());
            }
            default -> throw new BusinessException(UserErrorCode.PARAM_ERROR, "无效工票动作");
        }
        saveCard(card, old);
    }

    /** 继承主单锁和范围 -> 工票再按原版本及状态防重更新。 */
    private void saveCard(CuttingTicketEntity card, String previous) {
        var condition = Wrappers.lambdaUpdate(CuttingTicketEntity.class).eq(CuttingTicketEntity::getPlanId, card.getPlanId())
                .eq(CuttingTicketEntity::getId, card.getId()).eq(CuttingTicketEntity::getTicketStatus, previous);
        var patch = new CuttingTicketEntity();
        BeanUtils.copyProperties(card, patch, "id", "createBy", "createTime", "updateBy", "updateTime");
        check(cards.update(patch, condition) == 1, EXPIRED);
    }

    /** 下游查询 -> 核对计划与工票字段，缺权不返回任何行键。 */
    private boolean ticketVisible() {
        return allowed("cutting:plan:query") && allowed("mps:order:query")
                && sourceFields()
                && see(RESOURCE, "mpsLineId", "tickets", "ticketNo", "ticketQty", "ticketStatus", "status");
    }

    /** 历史工票复核父单范围 -> 按指定票号筛选，空白条件返回全部授权主键。 */
    public List<Long> ticketIds(String keyword) {
        return history(null, keyword).stream().map(CuttingTicketEntity::getId).toList();
    }

    /**
     * 限定本机管理入口 -> 排除开放应用和非请求内部调用。
     * @return 当前响应能否附带只读关联主键
     */
    static boolean localReference() {
        // 开放代办可能具备完整业务授权，但原开放响应仍保持原有形状。
        return RequestUtil.getInterfaceEntry() == ApiEntryEnum.ADMIN && RequestUtil.getOpenAccount() == null;
    }

    /**
     * 批量核对历史工票归属。执行流程：拒绝无权限及空请求 -> 查询真实工票和计划键 ->
     * 无工票时返回空集，否则复核正式计划、制单、排程范围 -> 按工票返回精简的只读归属。
     * @param ids 来自已授权派工单或裁片单的工票主键
     * @return 工票到裁剪计划的映射，只含可见的计划键及制单键，不含状态、用量、版本或其他资料
     */
    public Map<Long, CuttingVO> ticketOwners(Collection<Long> ids) {
        // 历史工票可追溯，但查看原工票和计划号都需原授权。禁止空条件扫描。
        if (ids == null || ids.isEmpty() || !localReference() || !ticketVisible() || !see(RESOURCE, "number")) return Map.of();
        // 先以真实的工票主键收窄，仅提取关系键，不从工票号、显示次序或派工键推断计划。
        var links = cards.selectList(Wrappers.lambdaQuery(CuttingTicketEntity.class)
                .select(CuttingTicketEntity::getId, CuttingTicketEntity::getPlanId)
                .in(CuttingTicketEntity::getId, ids).isNotNull(CuttingTicketEntity::getPlanId));
        if (links.isEmpty()) return Map.of();
        // 与 ticketNumbers 的历史可见范围保持一致，按已提交的真实工票归属批查。
        var owners = plans.selectList(visible(false).select(CuttingEntity::getId, CuttingEntity::getMpsId)
                .in(CuttingEntity::getId, links.stream().map(CuttingTicketEntity::getPlanId).distinct().toList()))
                .stream().collect(Collectors.toMap(CuttingEntity::getId, Function.identity()));
        // 只保留通过正式计划范围和制单可见性校验的归属关系。
        var result = new HashMap<Long, CuttingVO>();
        for (var card : links) {
            // 已删除或越界原单与未引用保持相同的缺省结果。
            var plan = owners.get(card.getPlanId());
            if (plan == null) continue;
            // 精简只读投影，杜绝把未授权的计划数据带给其他业务。
            var owner = new CuttingVO();
            owner.setId(plan.getId());
            owner.setMpsId(plan.getMpsId());
            result.put(card.getId(), owner);
        }
        return result;
    }

    /**
     * 读取工票的计划归属。执行流程：复用历史票据范围 -> 仅交付有权读取的计划主键。
     * @param ids 业务行引用的工票主键
     * @return 工票主键到计划主键，未授权或缺失时不包含相应键
     */
    public Map<Long, Long> ticketPlanIds(Collection<Long> ids) {
        // 裁片单只需要计划键，不为其附带制单资料。
        return ticketOwners(ids).entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, e -> e.getValue().getId()));
    }

    /** 指定主键批量核对历史来源 -> 仅返回授权工票号。 */
    public Map<Long, String> ticketNumbers(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) return Map.of();
        return history(ids, null).stream().collect(Collectors.toMap(CuttingTicketEntity::getId, CuttingTicketEntity::getTicketNo));
    }

    /** 包含已作废历史工票 -> 只读身份，不能用于新增。 */
    private List<CuttingTicketEntity> history(Collection<Long> ids, String keyword) {
        if (!ticketVisible()) return List.of();
        var parents = visibleIds(null);
        if (parents.isEmpty()) return List.of();
        return cards.selectList(Wrappers.lambdaQuery(CuttingTicketEntity.class)
                .select(CuttingTicketEntity::getId, CuttingTicketEntity::getTicketNo)
                .in(CuttingTicketEntity::getPlanId, parents).in(ids != null, CuttingTicketEntity::getId, ids)
                .like(keyword != null && !keyword.isBlank(), CuttingTicketEntity::getTicketNo, keyword)
                .orderByDesc(CuttingTicketEntity::getCreateTime, CuttingTicketEntity::getId));
    }

    /**
     * 按计划和工票排序，供一次锁定多张工票的专账使用。
     * 执行流程：复核来源权限 -> 限定可见计划和指定工票 -> 返回锁定顺序，执行时仍须逐票锁定复核。
     * @param ids 本次待锁定的工票主键
     * @return 按父计划、工票主键升序排列的授权子集，来源缺失时由调用方整批拒绝
     */
    public List<Long> orderedTicketIds(Collection<Long> ids) {
        // 未授权工票与制单字段时不提供任何可执行标识。
        require(ticketVisible());
        // 仅允许使用已授权的工票来源接口。
        RequestUtil.requireOpenRoute("GET /openapi/cutting/plan/tickets");
        // 仅从有效计划定位来源，查询不持锁，调用方按此顺序调用 ticket 加锁。
        var parents = visibleIds(null);
        // 未指定候选主键或无授权计划时不放开查询。
        if (parents.isEmpty() || ids.isEmpty()) return List.of();
        // 工票来自同一计划时必须相邻，否则拆扎后补发的票可能导致锁顺序倒置。
        return cards.selectList(Wrappers.lambdaQuery(CuttingTicketEntity.class)
                        .select(CuttingTicketEntity::getId).in(CuttingTicketEntity::getPlanId, parents)
                        .in(CuttingTicketEntity::getId, ids).eq(CuttingTicketEntity::getTicketStatus, SCANNED.name())
                        .orderByAsc(CuttingTicketEntity::getPlanId, CuttingTicketEntity::getId))
                .stream().map(CuttingTicketEntity::getId).toList();
    }

    /**
     * 打印使用实际业务操作范围。核查查询、打印及制单来源 -> 核验主单和版本 -> 只查所选票 ->
     * 任何票失效均拒绝整批，否则按授权组装打印字段。预览与最终打印前分别读取独立快照。
     * @param id 计划主键
     * @param input 计划版本及选票顺序
     * @return 只含工票标签所需的原计划投影
     * @throws BusinessException 记录不可用、版本变化或缺少必要授权
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public CuttingVO ticketLabels(Long id, CuttingDTO.Labels input) {
        // 受控应用与管理端均须同时具备查询、专用打印及原配码查看权。
        require(allowed("cutting:plan:print") && ticketVisible());
        // 使用原操作范围过滤计划、制单和关联排产，关联本人扩展查看权不能用于打印。
        var plan = plans.selectOne(visible(false).eq(CuttingEntity::getId, id));
        // 过期计划在访问工票前即终止，避免泄露范围外记录状态。
        check(plan != null && APPROVED.name().equals(plan.getStatus()) && input.version().equals(plan.getVersion())
                && plan.getMpsNumber() != null && !plan.getMpsNumber().isBlank(), EXPIRED);
        // 仅从已核验的计划读取指定票，数量和号码都以持久化记录为准。
        var selected = cards.selectList(Wrappers.lambdaQuery(CuttingTicketEntity.class)
                .select(CuttingTicketEntity::getId, CuttingTicketEntity::getPlanId, CuttingTicketEntity::getTicketNo,
                        CuttingTicketEntity::getTicketQty, CuttingTicketEntity::getTicketStatus, CuttingTicketEntity::getSeq)
                .eq(CuttingTicketEntity::getPlanId, plan.getId()).in(CuttingTicketEntity::getId, input.ticketIds()));
        // 返回原 VO 的白名单子集。备注、异常原因、扫码时间、来源主键和动态资料不进入打印请求。
        var result = new CuttingVO();
        // 主键与版本供客户端在预览和实际输出前对照同一单据。
        result.setId(plan.getId());
        result.setVersion(plan.getVersion());
        result.setStatus(plan.getStatus());
        // 计划号和制单标签分别检查各自来源，不拼接不可见值。
        if (see(RESOURCE, "number")) result.setNumber(plan.getNumber());
        // 制单号已在 ticketVisible 中核对配码关联与来源字段权限。
        result.setMpsNumber(plan.getMpsNumber());
        // 款号、颜色、尺码延用主单详情的原生产订单及款号授权。
        if (mps.authorized("itemCode")) result.setItemCode(plan.getItemCode());
        if (mps.authorized("color")) result.setColor(plan.getColor());
        if (mps.authorized("sizeName")) result.setSizeName(plan.getSizeName());
        // 先核对整批再返回，不能悄悄剔除失效票或把响应顺序当作票号。
        result.setTickets(labelRows(id, input.ticketIds(), selected, see(RESOURCE, "seq")));
        // 只记录计划标识，预览记录不代表设备已成功出纸。
        log.info("裁剪计划 - 核对工票打印标签, id: {}", id);
        return result;
    }

    /**
     * 校验同一计划内的选票。先按主键核验归属和唯一性 -> 拒绝异常、作废和损坏票 ->
     * 按请求顺序输出有效工票。扎序只在有权时保留。
     * @param planId 已核准计划
     * @param ids 请求中的有序选票主键
     * @param rows 受计划条件限定的数据库记录
     * @param withSeq 能否打印扎序
     * @return 严格匹配选票的工票行
     * @throws BusinessException 任一行不属于当前计划、无效或重复
     */
    static List<CuttingVO.Bundle> labelRows(Long planId, List<Long> ids, List<CuttingTicketEntity> rows, boolean withSeq) {
        // 数量不符说明存在缺行、范围外工票或重复选票。
        check(!ids.isEmpty() && ids.size() <= 100 && rows.size() == ids.size() && new HashSet<>(ids).size() == ids.size(), EXPIRED);
        // 以主键定位选票，另查票号唯一性，拒绝数据异常导致的重复二维码。
        var byId = new HashMap<Long, CuttingVO.Bundle>();
        var numbers = new HashSet<String>();
        for (var row : rows) {
            // 只允许待扫码标签和已扫码补打，所有其他当前或未来状态一律拒绝。
            check(planId.equals(row.getPlanId()) && (READY.name().equals(row.getTicketStatus())
                    || SCANNED.name().equals(row.getTicketStatus())), EXPIRED);
            // 工票必须有原号码和正整件数，不能使用客户端的票号或本地补造。
            check(row.getTicketNo() != null && !row.getTicketNo().isBlank() && row.getTicketNo().length() <= 18
                    && row.getTicketNo().equals(row.getTicketNo().strip()) && numbers.add(row.getTicketNo())
                    && row.getTicketQty() != null && row.getTicketQty() > 0, EXPIRED);
            // 输出只赋值已授权的工票标签字段，其余属性保持空。
            var label = new CuttingVO.Bundle();
            label.setId(row.getId());
            label.setTicketNo(row.getTicketNo());
            label.setTicketQty(row.getTicketQty());
            label.setTicketStatus(row.getTicketStatus());
            if (withSeq) label.setSeq(row.getSeq());
            // 同一主键只能产生一张标签。
            check(byId.put(row.getId(), label) == null, EXPIRED);
        }
        // 同数异票也不能通过校验。仅在每个主键均匹配后按原序返回。
        check(byId.keySet().containsAll(ids), EXPIRED);
        return ids.stream().map(byId::get).toList();
    }

    /** 扫码搜索 -> 限定有效计划与已扫码工票 -> 返回下游最小投影。 */
    @Transactional(readOnly = true)
    public List<Ticket> tickets(CuttingDTO.Search input) {
        require(ticketVisible());
        var parents = plans.selectList(visible(false).select(CuttingEntity::getId, CuttingEntity::getMpsId, CuttingEntity::getMpsLineId)
                .eq(CuttingEntity::getStatus, APPROVED.name()).eq(input.mpsId() != null, CuttingEntity::getMpsId, input.mpsId()))
                .stream().collect(Collectors.toMap(CuttingEntity::getId, Function.identity()));
        if (parents.isEmpty()) return List.of();
        return cards.selectList(Wrappers.lambdaQuery(CuttingTicketEntity.class)
                .select(CuttingTicketEntity::getId, CuttingTicketEntity::getTicketNo, CuttingTicketEntity::getTicketQty,
                        CuttingTicketEntity::getPlanId, CuttingTicketEntity::getVersion)
                .in(CuttingTicketEntity::getPlanId, parents.keySet()).eq(CuttingTicketEntity::getTicketStatus, SCANNED.name())
                .like(input.keyword() != null && !input.keyword().isBlank(), CuttingTicketEntity::getTicketNo, input.keyword())
                .orderByDesc(CuttingTicketEntity::getCreateTime, CuttingTicketEntity::getId).last("LIMIT 100")).stream()
                .map(card -> projectCard(card, parents.get(card.getPlanId()))).toList();
    }

    /** 从持久化主单取关联制单与工票数量，不信任下游客户端回传的来源。 */
    private Ticket projectCard(CuttingTicketEntity card, CuttingEntity row) {
        return new Ticket(card.getId(), card.getTicketNo(), BigDecimal.valueOf(card.getTicketQty()),
                row.getMpsId(), row.getMpsLineId(), card.getVersion(),
                localReference() && see(RESOURCE, "number") ? row.getId() : null);
    }

    /** 按工票定位计划 -> 锁计划和工票 -> 确认仍可供派工、裁片和计件。写操作在调用方事务内加锁。 */
    public Ticket ticket(Long ticketId, boolean lock) {
        require(ticketVisible());
        RequestUtil.requireOpenRoute("GET /openapi/cutting/plan/tickets");
        var ref = cards.selectOne(Wrappers.lambdaQuery(CuttingTicketEntity.class)
                .select(CuttingTicketEntity::getPlanId).eq(CuttingTicketEntity::getId, ticketId));
        check(ref != null, "工票不可用");
        var row = plans.selectOne(visible(false).eq(CuttingEntity::getId, ref.getPlanId())
                .eq(CuttingEntity::getStatus, APPROVED.name()).last(lock, LOCK));
        check(row != null, "工票不可用");
        var card = cards.selectOne(Wrappers.lambdaQuery(CuttingTicketEntity.class)
                .eq(CuttingTicketEntity::getId, ticketId).eq(CuttingTicketEntity::getPlanId, row.getId())
                .eq(CuttingTicketEntity::getTicketStatus, SCANNED.name()).last(lock, LOCK));
        check(card != null, "该工票未扫码或已失效");
        return projectCard(card, row);
    }

    /**
     * 管理端成本列表复核工票。执行流程：核验票据列与入口 -> 按工票键查已扫码记录 ->
     * 筛选有权的已审计划及所属制单、排产 -> 返回仍满足计件条件的工票。
     * @param ids 已获授权的工资工票或派工所引用的工票键
     * @return 真实工票到可用计件投影的映射，无权或来源不符时省略
     */
    public Map<Long, Ticket> payTickets(Collection<Long> ids) {
        // 管理端原单可见且仍可计件才可引用，不以历史票号作为查找条件。
        if (ids.isEmpty() || !localReference() || !ticketVisible()) return Map.of();
        // 先限定本批扫码票，后续只读取这些票的父计划。
        var scanned = cards.selectList(Wrappers.lambdaQuery(CuttingTicketEntity.class)
                .select(CuttingTicketEntity::getId, CuttingTicketEntity::getPlanId, CuttingTicketEntity::getTicketNo,
                        CuttingTicketEntity::getTicketQty, CuttingTicketEntity::getVersion)
                .in(CuttingTicketEntity::getId, ids).eq(CuttingTicketEntity::getTicketStatus, SCANNED.name())
                .isNotNull(CuttingTicketEntity::getPlanId));
        if (scanned.isEmpty()) return Map.of();
        // 沿用 ticket 的已审计划及正式部门范围，仅查询本批计划、排产和制单外键。
        var query = Wrappers.lambdaQuery(CuttingEntity.class)
                .select(CuttingEntity::getId, CuttingEntity::getMpsId, CuttingEntity::getMpsLineId, CuttingEntity::getScheduleId)
                .in(CuttingEntity::getId, scanned.stream().map(CuttingTicketEntity::getPlanId).distinct().toList())
                .eq(CuttingEntity::getStatus, APPROVED.name())
                .isNotNull(CuttingEntity::getMpsId).isNotNull(CuttingEntity::getMpsLineId);
        var rows = plans.selectList(scopes.query(query, DataScopeTypeEnum.CUTTING_PLAN, CuttingEntity::getDepartmentId));
        if (rows.isEmpty()) return Map.of();
        // 原制单服务按配码键批量复核制单、生产订单及款号范围，避免枚举无关制单。
        var ordersByLine = mps.historyLines(rows.stream().map(CuttingEntity::getMpsLineId).collect(Collectors.toSet()));
        if (ordersByLine.isEmpty()) return Map.of();
        // 绑定排产的计划另核原排产范围，未绑定者不要求排产权限。
        var schedulesById = paySchedules(rows);
        var parents = new HashMap<Long, CuttingEntity>();
        for (var row : rows) {
            // 配码键必须仍属于计划保存的制单；排产亦须指向同一配码行。
            var owner = ordersByLine.get(row.getMpsLineId());
            if (owner == null || !owner.id().equals(row.getMpsId())) continue;
            if (row.getScheduleId() != null && !row.getMpsLineId().equals(schedulesById.get(row.getScheduleId()))) continue;
            parents.put(row.getId(), row);
        }
        // 原投影仅在可见计划上使用，票号或件数缺失不能用于工资核算。
        return scanned.stream().filter(card -> parents.containsKey(card.getPlanId()) && card.getTicketQty() != null
                        && card.getTicketQty() > 0 && card.getTicketNo() != null && !card.getTicketNo().isBlank())
                .collect(Collectors.toMap(CuttingTicketEntity::getId, card -> projectCard(card, parents.get(card.getPlanId()))));
    }

    /**
     * 复核计件排产。执行流程：按计划取排产并去重 -> 验证操作范围 -> 只返回本批实际配码关系。
     * @param rows 本批已审且位于裁剪计划正式范围内的记录
     * @return 原排产键及实际配码键，无权或未绑定时为空
     */
    private Map<Long, Long> paySchedules(List<CuttingEntity> rows) {
        // 排产只对已绑定的计划生效，避免空条件查询。
        var ids = rows.stream().map(CuttingEntity::getScheduleId).filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty() || !scheduleAllowed()) return Map.of();
        // 与历史票据授权相同，排产按真实类别、正式数据范围及所属行校验。
        var query = Wrappers.lambdaQuery(SupplyRecord.class).select(SupplyRecord::getId, SupplyRecord::getMpsLineId)
                .eq(SupplyRecord::getKind, SupplyKind.Schedule.name()).in(SupplyRecord::getId, ids)
                .isNotNull(SupplyRecord::getMpsLineId);
        // 仅使用排产键及其行键，不读取排产的数量、日期等业务值。
        return supplies.selectList(scopes.query(query, DataScopeTypeEnum.SUPPLY_SCHEDULE, SupplyRecord::getDepartmentId))
                .stream().collect(Collectors.toMap(SupplyRecord::getId, SupplyRecord::getMpsLineId));
    }

    /** 审核排产反向释放 -> 已有裁剪计划时先作废计划，不自动撤销已下达工票。 */
    public void requireScheduleFree(Long scheduleId) {
        check(plans.selectList(Wrappers.lambdaQuery(CuttingEntity.class).select(CuttingEntity::getId)
                .eq(CuttingEntity::getScheduleId, scheduleId).ne(CuttingEntity::getStatus, VOID.name())
                .last("LIMIT 1 FOR UPDATE")).isEmpty(), "该排产已转裁剪计划，请先作废计划");
    }

    /** 制单反审时核对有效计划 -> 删除时连同历史计划一并保护。 */
    public void requireMpsFree(Long id, boolean deleting) {
        check(plans.selectList(Wrappers.lambdaQuery(CuttingEntity.class).select(CuttingEntity::getId)
                .eq(CuttingEntity::getMpsId, id).ne(!deleting, CuttingEntity::getStatus, VOID.name())
                .last("LIMIT 1 FOR UPDATE")).isEmpty(), "已有裁剪计划引用该制单，请先核对下游");
    }

    /** 无权限 -> 统一错误提示，不泄露订单数值或其他部门身份。 */
    static void require(boolean ok) {
        if (!ok) {
            log.error("裁剪计划 - 权限不足, userId: {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请检查裁剪、工票及来源权限");
        }
    }

    /** 业务不满足 -> 快速失败并回滚当前事务。 */
    static void check(boolean ok, String message) {
        if (!ok) {
            log.error("裁剪计划 - 校验失败, reason: {}", message);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, message);
        }
    }

    /**
     * 登记裁剪计划的只读扩展来源。
     * 执行流程：选定本服务拥有的主档 -> 返回固定来源集合。
     * @return 可复用现有范围校验的来源
     */
    @Override
    public Set<PageModule> referenceModules() {
        // 仅声明业务归属，注册阶段不读取用户、设计或业务资料。
        return Set.of(PageModule.cuttingPlan);
    }

    /**
     * 验证裁剪计划主键所属的可见记录。
     * 执行流程：核验计划、制单和来源字段权限 -> 空请求只校验授权 -> 有键时批查范围内的计划键，保留原排程约束。
     * @param module 固定的本地业务资源
     * @param ids 公共入口已去重、限量的来源主键
     * @return 授权范围内仍存在的本地记录键
     * @throws BusinessException 入口不匹配或缺少原业务读取权限时拒绝
     */
    @Override
    public Collection<Long> referenceIds(PageModule module, List<Long> ids) {
        // 限于计划主键，禁止以工票、排程单或制单配码行替代。
        require(module == PageModule.cuttingPlan);
        // 复用原计划的单据与排程来源范围，空集合只核验计划和制单的操作及字段权限。
        return visibleIds(ids);
    }
}
