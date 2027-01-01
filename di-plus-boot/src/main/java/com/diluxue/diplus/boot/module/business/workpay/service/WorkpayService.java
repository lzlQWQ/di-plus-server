package com.diluxue.diplus.boot.module.business.workpay.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.*;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.context.AuditContextHolder;
import com.diluxue.diplus.base.module.support.audit.event.*;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.cost.share.service.CostShareService;
import com.diluxue.diplus.boot.module.business.cutting.service.CuttingService;
import com.diluxue.diplus.boot.module.business.dispatch.service.DispatchService;
import com.diluxue.diplus.boot.module.business.performance.service.PerformanceService;
import com.diluxue.diplus.boot.module.business.personnel.service.PersonnelService;
import com.diluxue.diplus.boot.module.business.quality.workshop.service.WorkshopService;
import com.diluxue.diplus.boot.module.business.workpay.dao.*;
import com.diluxue.diplus.boot.module.business.workpay.hours.domain.entity.WorkHoursEntity;
import com.diluxue.diplus.boot.module.business.workpay.hours.service.WorkHoursService;
import com.diluxue.diplus.boot.module.business.workpay.domain.dto.WorkpayQueryDTO;
import com.diluxue.diplus.boot.module.business.workpay.domain.dto.WorkpayUpdateDTO;
import com.diluxue.diplus.boot.module.business.workpay.domain.entity.*;
import com.diluxue.diplus.boot.module.business.workpay.domain.vo.*;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import java.time.YearMonth;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.function.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** 生产工资。工票独占、单头版本、绩效锁与业务流水在同一事务中校验和持久化。 */
@Service
@Slf4j
@RequiredArgsConstructor
public class WorkpayService {
    private final WorkpayDao sheets;
    private final WorkpayItemDao items;
    private final WorkpayEventDao events;
    private final ObjectProvider<DispatchService> dispatch;
    private final ObjectProvider<CuttingService> cutting;
    private final ObjectProvider<WorkshopService> workshop;
    private final ObjectProvider<CostShareService> costs;
    private final ObjectProvider<PerformanceService> performance;
    private final PersonnelService personnel;
    private final FieldAccess fields;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final BizNoUtil numbers;
    private final PageDesignService design;
    private final AuditEventPublisher publisher;
    private final ObjectProvider<WorkHoursService> timing;
    /** 每单最多 200 张工票，每批至多 20,000 个来源键，预留员工及接收人的双份查询参数。 */
    private static final int WAGE_BATCH = 100;
    /** 扫码裁床工票的固定计件工序，与原始入账快照一致。 */
    private static final String CUT_PROCESS = "裁床计件";
    /** 页面设计与字段授权共用的工资单资源码。 */
    private static final String RESOURCE="workpaySheet";
    /** 明细独立授权与扩展分组。 */
    private static final String ITEMS="items";
    /** 部门及本人适用同一范围。 */
    private static final DataScopeTypeEnum SCOPE=DataScopeTypeEnum.WORKPAY_SHEET;

    /** 检验业务不变量 -> 失败即中止整笔事务，不写人员和金额。 */
    static void check(boolean valid,String reason) {
        if (!valid) {
            // 原因只使用固定文案。
            log.error("工票工资 - 拒绝操作, 原因: {}",reason);
            throw new BusinessException(UserErrorCode.PARAM_ERROR,reason);
        }
    }

    /** 校验记录和字段访问 -> 不允许时隐藏记录是否存在。 */
    private static void require(boolean granted) {
        if (!granted) {
            // 只记录调用者身份。
            log.error("工票工资 - 权限不足, 操作人: {}",RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.NO_PERMISSION,"请核对工资、来源、人员范围和字段授权");
        }
    }

    /** 复核跨模块内部调用及当前代办的操作授权。 */
    private static boolean granted(String key) {
        // 使用会话内角色与直接授权并集。
        var actor=RequestUtil.getRequestUser();
        var permissions=RequestUtil.getUserPermission();
        return actor!=null && (Boolean.TRUE.equals(actor.getAdministratorFlag()) || permissions!=null
                && permissions.getPermissionList()!=null && permissions.getPermissionList().contains(key));
    }

    /** 动态列、明细和单头在写操作中均须先可读。 */
    private boolean view(String code) {
        return fields.canView(RESOURCE,code);
    }

    /** 写操作按新增或编辑权限区分 -> 逐项核实，不利用组授权代替列。 */
    private void write(boolean create,String... keys) {
        for (String key:keys) {
            // 本次业务实际录入列必须同时可见、可写。
            require(view(key) && fields.canEdit(RESOURCE+(create?"Create":""),key));
        }
    }

    /** 先按范围取单 -> 写场景等待行锁后重新加载 -> 防止采用等待前版本。 */
    private WorkpayEntity find(Long id,boolean lock) {
        require(granted("workpay:sheet:query"));
        // 只查询当前操作范围的记录。
        var q=Wrappers.lambdaQuery(WorkpayEntity.class).eq(WorkpayEntity::getId,id);
        var doc=sheets.selectOne(scopes.query(q,SCOPE,WorkpayEntity::getDepartmentId));
        require(doc!=null);
        // 工资属于敏感人员资料，人员档案范围也必须覆盖当前单据。
        require(view("employeeId") && personnel.employeeNames(List.of(doc.employeeId),false).containsKey(doc.employeeId));
        require(hiddenTimed(List.of(id)).isEmpty());
        if (!lock) return doc;
        // 锁与条件更新配合，串行反向冲销及跨模块占用。
        require(sheets.lock(id)!=null);
        var latest=Wrappers.lambdaQuery(WorkpayEntity.class).eq(WorkpayEntity::getId,id);
        doc=sheets.selectOne(scopes.query(latest,SCOPE,WorkpayEntity::getDepartmentId));
        require(doc!=null && hiddenTimed(List.of(id)).isEmpty());
        return doc;
    }

    /** 仅按经过授权的工资单头取所属工票。 */
    private List<WorkpayItemEntity> rows(Long id) {
        return items.selectList(Wrappers.lambdaQuery(WorkpayItemEntity.class)
                .eq(WorkpayItemEntity::getSheetId,id).orderByAsc(WorkpayItemEntity::getId));
    }

    /** 筛选和表头排序先校验授权 -> 动态查询和数据范围进入数据库分页。 */
    private LambdaQueryWrapper<WorkpayEntity> query(WorkpayQueryDTO input) {
        require(granted("workpay:sheet:query"));
        // 禁止以隐藏字段参与计数或排序。
        PageUtil.validateHeaders(input);
        if (input.getHeaderFilters()!=null) input.getHeaderFilters().forEach(f -> require(view(f.getField())));
        if (input.getHeaderSort()!=null) require(view(input.getHeaderSort().getField()));
        // 只接受固定白名单中的查询条件。
        var q=Wrappers.lambdaQuery(WorkpayEntity.class);
        // 员工权限撤销立即影响总条数与导出，不允许仅隐藏姓名后继续看到金额。
        var people=view("employeeId")?personnel.visibleEmployeeIds():List.<Long>of();
        if (people.isEmpty()) q.eq(WorkpayEntity::getId,-1L);
        else q.in(WorkpayEntity::getEmployeeId,people);
        if (input.getNumber()!=null && !input.getNumber().isBlank()) {
            require(view("number"));
            q.like(WorkpayEntity::getNumber,input.getNumber().strip());
        }
        if (input.getMonth()!=null && !input.getMonth().isBlank()) {
            require(view("month"));
            q.eq(WorkpayEntity::getMonth,input.getMonth());
        }
        if (input.getStatus()!=null && !input.getStatus().isBlank()) {
            require(view("status"));
            q.eq(WorkpayEntity::getStatus,input.getStatus());
        }
        // 扩展条件与主表取交集，禁止先分页后过滤。
        if (input.getExtensionFilter()!=null && !input.getExtensionFilter().isBlank())
            design.restrict(q,RESOURCE,input.getExtensionFilter());
        PageUtil.applyHeaders(input,q,Map.<String,SFunction<WorkpayEntity,?>>of("number",WorkpayEntity::getNumber,
                "month",WorkpayEntity::getMonth,"createTime",WorkpayEntity::getCreateTime,"updateTime",WorkpayEntity::getUpdateTime),
                Map.of("status","(CASE status WHEN 'DRAFT' THEN '草稿' WHEN 'APPROVED' THEN '已审核' WHEN 'POSTED' THEN '已月结' WHEN 'VOID' THEN '已作废' END)"));
        // 同值按建档顺序稳定分页。
        q.orderByDesc(WorkpayEntity::getCreateTime,WorkpayEntity::getId);
        return scopes.query(q,SCOPE,WorkpayEntity::getDepartmentId);
    }

    /** 读取页内授权记录 -> 批量解析人员姓名与扩展值。 */
    public PageResult<WorkpayVO> page(WorkpayQueryDTO query) {
        var result=sheets.selectPage(new Page<>(query.getPageNum(),query.getPageSize()),query(query));
        return PageUtil.convert2PageResult(result,headers(result.getRecords()));
    }

    /**
     * 主档扩展按工资单头的可读范围核验，不查询工票明细、金额或绩效值。
     * @param ids 工资单候选主键
     * @return 原工资单与员工档案均可见的主键
     */
    public List<Long> referenceIds(List<Long> ids) {
        require(granted("workpay:sheet:query") && view("employeeId"));
        personnel.requireEmployeeReference();
        if (ids.isEmpty()) return List.of();
        var query = Wrappers.lambdaQuery(WorkpayEntity.class)
                .select(WorkpayEntity::getId, WorkpayEntity::getEmployeeId, WorkpayEntity::getIncludeReward)
                .in(WorkpayEntity::getId, ids);
        var rows = sheets.selectList(scopes.query(query, SCOPE, WorkpayEntity::getDepartmentId));
        var employees = new HashSet<>(personnel.referenceEmployeeIds(rows.stream().map(WorkpayEntity::getEmployeeId)
                .filter(Objects::nonNull).distinct().toList()));
        var visible = rows.stream().filter(row -> employees.contains(row.getEmployeeId())).toList();
        // 只有可见单头本身要求读取合并奖励时才复核应用入口，避免隐藏行影响其他引用。
        if ((view("reward") || view("amount")) && visible.stream().anyMatch(row -> Boolean.TRUE.equals(row.getIncludeReward()))) {
            RequestUtil.requireOpenRoute("GET /openapi/performance/account/page");
            // 上游应用的字段白名单可能进一步收窄员工查看权。
            require(view("employeeId"));
            personnel.requireEmployeeReference();
        }
        var accepted=visible.stream().map(WorkpayEntity::getId).toList();
        var hidden=hiddenTimed(accepted);
        return accepted.stream().filter(id -> !hidden.contains(id)).toList();
    }

    /** 批量读取被授权人员名称 -> 输出工资独立字段，不回退到员工编号。 */
    private List<WorkpayVO> headers(List<WorkpayEntity> docs) {
        // 工资列表自身的权限保留，但来源已失权时不能从小计或应结金额推算原计时工价。
        var hiddenHours=hiddenTimed(docs.stream().map(WorkpayEntity::getId).toList());
        // 二次复核人员显示名，授权变化时不得通过导出恢复字段。
        boolean employee=view("employeeId") && granted("personnel:employee:query") && fields.canView("personnelEmployee","name");
        var names=employee && !docs.isEmpty()
                ? personnel.employeeNames(docs.stream().map(WorkpayEntity::getEmployeeId).distinct().toList(),false)
                : Map.<Long,String>of();
        // 页面设计服务批量过滤主表动态列。
        design.fill(RESOURCE,docs);
        // 先按月批量核对本页实际需要合并绩效的员工，缺权时同时隐藏奖励和应结金额。
        var selected=new HashMap<String,Set<Long>>();
        for (var row:docs) if (row.includeReward && names.containsKey(row.employeeId))
            selected.computeIfAbsent(row.month,key -> new HashSet<>()).add(row.employeeId);
        if (!selected.isEmpty() && (view("reward") || view("amount"))) {
            RequestUtil.requireOpenRoute("GET /openapi/performance/account/page");
            selected.replaceAll((month,ids) -> performance.getObject().rewardVisible(ids,month));
        }
        return docs.stream().map(doc -> {
            // 对固定字段显式裁剪，导出和返回响应走同一投影。
            var vo=new WorkpayVO();
            vo.id=doc.id;
            vo.version=doc.version;
            vo.extensions=doc.extensions;
            if (names.containsKey(doc.employeeId)) {
                vo.employeeName=names.get(doc.employeeId);
                vo.employeeId=doc.employeeId;
            }
            if (view("number")) vo.number=doc.number;
            if (view("month")) vo.month=doc.month;
            if (view("status")) vo.status=doc.status;
            if (view("remark")) vo.remark=doc.remark;
            if (view("includeReward")) vo.includeReward=doc.includeReward;
            if (names.containsKey(doc.employeeId) && !hiddenHours.contains(doc.id)) {
                if (view("baseAmount")) vo.baseAmount=doc.baseAmount;
                boolean readable=!doc.includeReward || view("reward") && selected.getOrDefault(doc.month,Set.of()).contains(doc.employeeId);
                if (readable && view("reward")) vo.reward=doc.reward;
                if (readable && view("amount")) vo.amount=doc.amount;
            }
            if (view("createTime")) vo.createTime=doc.getCreateTime();
            if (view("updateTime")) vo.updateTime=doc.getUpdateTime();
            return vo;
        }).toList();
    }

    /** 一次只核本批已授权工资引用。任何工单缺少字段或撤权，整单合计均不可通过旁路还原。 */
    private Set<Long> hiddenTimed(List<Long> ids) {
        var hidden=new HashSet<Long>();
        for (int i=0;i<ids.size();i+=WAGE_BATCH) {
            var links=sheets.timedLinks(ids.subList(i,Math.min(i+WAGE_BATCH,ids.size())));
            if (links.isEmpty()) continue;
            var refs=links.stream().map(WorkpayItemEntity::getSourceId).filter(Objects::nonNull).distinct().toList();
            var visible=timing.getObject().paySources(refs,false);
            for (var link:links) if (link.sourceId==null || !visible.containsKey(link.sourceId)) hidden.add(link.sheetId);
        }
        return hidden;
    }

    /** 锁定来源单时校验有效工票 -> 逐次复核归属与加工内容 -> 使用原单实际产量，禁止手填替换。 */
    private Integer source(WorkpayEntity doc,WorkpayItemEntity row,boolean lock) {
        Integer sourceVersion=null;
        // 来源种类固定，按真实业务服务校验状态、权限、范围和员工。
        switch (WorkpayKind.valueOf(row.kind)) {
            case CUT -> {
                RequestUtil.requireOpenRoute("GET /openapi/cutting/plan/tickets");
                var ticket=cutting.getObject().ticket(row.sourceId,lock);
                row.sourceNumber=ticket.number();
                row.processName=CUT_PROCESS;
                row.quantity=ticket.quantity();
            }
            case DISPATCH -> {
                RequestUtil.requireOpenRoute("GET /openapi/dispatch/jobs/{id}");
                var job=dispatch.getObject().paySource(row.sourceId,lock);
                require(doc.employeeId.equals(job.getEmployeeId()));
                // 已进入质检的派工只能按合格或已返修数量计薪。
                workshop.getObject().requireFree(row.sourceId);
                row.sourceNumber=job.getNumber();
                row.processName=job.getProcessName();
                row.quantity=job.getQuantity();
            }
            case QUALITY -> {
                RequestUtil.requireOpenRoute("GET /openapi/quality/workshop/{id}");
                var piece=workshop.getObject().piece(row.sourceId,lock);
                require(doc.employeeId.equals(piece.employeeId()));
                row.sourceNumber=piece.number();
                row.processName=piece.processName();
                row.quantity=piece.quantity();
            }
            case TIMED -> {
                // 按已财核状态核实真实业务员工、自然月和计时快照。原单核准价是唯一来源。
                var timed=timing.getObject().paySource(row.sourceId,doc.employeeId,doc.month,lock);
                sourceVersion=timed.getVersion();
                row.sourceNumber=timed.getNumber();
                row.processName=timed.getTaskName();
                row.quantity=timed.getHours();
                row.price=timed.getPrice();
            }
            default -> {
                // 临时工序和手填工时只接受本单录入。
                check(row.sourceId==null,"临时工序或工时不能关联其他工票");
                return null;
            }
        }
        // 任何来源字段缺失均拒绝生成或覆盖快照。
        require(row.sourceNumber!=null && row.processName!=null && row.quantity!=null);
        row.activeSourceId=row.sourceId;
        return sourceVersion;
    }

    /** 逐工票复核原值 -> 若过往工票已转其他单或不可访问，不从历史快照泄露来源。 */
    private void verify(WorkpayEntity doc,List<WorkpayItemEntity> lines,boolean lock) {
        for (var row:lines) {
            if (row.sourceId==null) continue;
            // 将最新授权数据放入新对象比较，永不覆盖本单快照。
            var current=new WorkpayItemEntity();
            current.kind=row.kind;
            current.sourceId=row.sourceId;
            source(doc,current,lock);
            // 逐单与批查都以原单号、工序和实际数量核对，不用当前值改写快照。
            check(sameTicket(row,current.sourceNumber,current.processName,current.quantity)
                    && (!WorkpayKind.TIMED.name().equals(row.kind) || row.price!=null && current.price.compareTo(row.price)==0
                    && row.sourceId.equals(row.activeSourceId) && row.itemAmount!=null
                    && subtotal(current.quantity,current.price).compareTo(row.itemAmount)==0),"来源资料已变更，请核实工资工票");
        }
    }

    /**
     * 读取工资详情。执行流程：核实单据与人员范围 -> 明细可见时复核来源和行扩展 -> 按授权投影。
     * 已作废单据仅展示独立工资历史，不能恢复工票编号或来源。
     * @param id 工资单主键
     * @return 当前操作者可读的单头和工票
     */
    public WorkpayVO detail(Long id) {
        // 主表范围和工资归属必须同时命中。
        var doc = find(id, false);
        // 单头沿用列表的固定字段、员工与绩效裁剪。
        var vo = headers(List.of(doc)).getFirst();
        if (!view(ITEMS)) return vo;
        // 只能从有权单据读取其全部行，不按用户提供的明细主键查询。
        var lines = rows(id);
        // 作废后原工票允许重新占用，禁止按当前来源回填旧工资。
        boolean live = !WorkpayStatus.VOID.name().equals(doc.status);
        // 复用同批核验的工票，候选和详情均以真实计划主键读取只读资料。
        Map<Long, CuttingService.Ticket> cards = live ? detailTickets(doc, lines) : Map.of();
        design.fillRows(RESOURCE, id, ITEMS, lines, WorkpayItemEntity::getId);
        vo.items = lines.stream().map(row -> new WorkpayVO.Item(row.id, view("kind") ? row.kind : null,
                live && view("sourceId") ? row.sourceId : null, live && view("sourceId") ? row.sourceNumber : null,
                (live || row.sourceId == null) && view("processName") ? row.processName : null,
                (live || row.sourceId == null) && view("quantity") ? row.quantity : null, view("price") ? row.price : null,
                view("itemAmount") ? row.itemAmount : null, row.rowExtensions, cuttingPlanId(row, cards))).toList();
        return vo;
    }

    /**
     * 复核工资来源。执行流程：开放及内部调用沿用逐笔路由校验 -> 管理端按全部行批读 -> 整单有效才返回裁床工票。
     * @param doc 已核工资归属的单头
     * @param lines 当前工资的全部行
     * @return 管理端已授权的裁床计件来源，其他入口不附带计划主键
     */
    private Map<Long, CuttingService.Ticket> detailTickets(WorkpayEntity doc, List<WorkpayItemEntity> lines) {
        if (RequestUtil.getInterfaceEntry() != ApiEntryEnum.ADMIN || RequestUtil.getOpenAccount() != null) {
            verify(doc, lines, false);
            return Map.of();
        }
        require(lines.stream().allMatch(row -> doc.id.equals(row.sheetId)));
        // 工资详情与分摊引用共用整单核验，任一行失效都不能继续读取该单资料。
        var visible = new HashMap<>(Map.of(doc.id, doc));
        // 仅复用当前明细的批读结果，不能从扎号或其他行猜测计划。
        var cards = retainVerifiedTickets(visible, lines);
        require(visible.containsKey(doc.id));
        return cards;
    }

    /**
     * 读取裁床工票的计划键。执行流程：校验工资来源类型与列权 -> 核对真实工票 -> 返回来源服务已裁剪的主键。
     * @param row 工资明细
     * @param cards 本单复核通过的裁床工票
     * @return 无权、作废或其他来源返回空值
     */
    private Long cuttingPlanId(WorkpayItemEntity row, Map<Long, CuttingService.Ticket> cards) {
        if (!WorkpayKind.CUT.name().equals(row.kind) || row.sourceId == null || cards.isEmpty()
                || !view("kind") || !view("sourceId") || !fields.canView("cuttingPlan", "number")) return null;
        // 不同种类的明细可使用相同数值主键，只有裁床工票有权引用父计划。
        var card = cards.get(row.sourceId);
        return card != null && row.sourceId.equals(card.id()) ? card.planId() : null;
    }

    /** 动态列工作簿复核 -> 保留原始稳定键和版本，业务实体不直接回给请求方。 */
    public WorkpayEntity workbook(Long id,boolean writing) {
        var doc=find(id,false);
        require(view(ITEMS) && view("status"));
        if (writing) {
            write(false,ITEMS);
            check(WorkpayStatus.DRAFT.name().equals(doc.status),"只有工资草稿允许导入");
        }
        // 复核授权工票来源，动态值使用统一工作簿的列权限。
        doc.items=rows(id);
        verify(doc,doc.items,false);
        design.fillRows(RESOURCE,id,ITEMS,doc.items,WorkpayItemEntity::getId);
        return doc;
    }

    /** 按完整筛选读取 -> 生成可读中文列 -> 交公共工作簿导出。 */
    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public WorkpayExcelVO export(WorkpayQueryDTO input) {
        // 服务端与控制器分别检查导出权限，原单查询另验查询权、员工及部门范围。
        require(granted("workpay:sheet:export"));
        var data=headers(sheets.selectList(query(input)));
        // 公司隐藏和字段撤权均作用于导出，动态列使用同一次请求的可见目录。
        var schema=design.schema(RESOURCE);
        var hidden=schema.appearance()==null?null:schema.appearance().hidden();
        Predicate<String> allowed=key -> view(key) && (hidden==null || !hidden.contains(key));
        // 只输出具有实际查看权的列，金额保持十进制精度。
        var columns=new ArrayList<ExcelUtil.DynamicColumn>();
        if (allowed.test("number")) columns.add(new ExcelUtil.DynamicColumn("工资单号",data.stream().<Object>map(d -> d.number).toList()));
        if (allowed.test("status")) columns.add(new ExcelUtil.DynamicColumn("单据状态",data.stream().<Object>map(d -> WorkpayStatus.valueOf(d.status).getTitle()).toList()));
        if (allowed.test("month")) columns.add(new ExcelUtil.DynamicColumn("工资月份",data.stream().<Object>map(d -> d.month).toList()));
        if (allowed.test("employeeId") && granted("personnel:employee:query") && fields.canView("personnelEmployee","name"))
            columns.add(new ExcelUtil.DynamicColumn("工资归属",data.stream().<Object>map(d -> d.employeeName).toList()));
        if (allowed.test("baseAmount")) columns.add(new ExcelUtil.DynamicColumn("工票小计",data.stream().<Object>map(d -> d.baseAmount==null?null:d.baseAmount.toPlainString()).toList()));
        if (allowed.test("includeReward")) columns.add(new ExcelUtil.DynamicColumn("计入绩效",data.stream().<Object>map(d -> Boolean.TRUE.equals(d.includeReward)?"是":"否").toList()));
        if (allowed.test("reward")) columns.add(new ExcelUtil.DynamicColumn("绩效金额",data.stream().<Object>map(d -> d.reward==null?null:d.reward.toPlainString()).toList()));
        if (allowed.test("amount")) columns.add(new ExcelUtil.DynamicColumn("应结金额",data.stream().<Object>map(d -> d.amount==null?null:d.amount.toPlainString()).toList()));
        if (allowed.test("remark")) columns.add(new ExcelUtil.DynamicColumn("备注",data.stream().<Object>map(d -> d.remark).toList()));
        if (allowed.test("createTime")) columns.add(new ExcelUtil.DynamicColumn("创建时间",data.stream().<Object>map(d -> d.createTime==null?"":DateUtil.format(d.createTime,DateFormatterEnum.YMD_HMS)).toList()));
        if (allowed.test("updateTime")) columns.add(new ExcelUtil.DynamicColumn("修改时间",data.stream().<Object>map(d -> d.updateTime==null?"":DateUtil.format(d.updateTime,DateFormatterEnum.YMD_HMS)).toList()));
        for (var column:PageWorkbook.reportColumns(schema)) {
            // 人员与字典只写授权标签，未填写的行保留空单元格，防止跨记录错位。
            var field=column.field();
            var values=data.stream().<Object>map(row -> row.extensions==null?""
                    :PageWorkbook.reportText(column,row.extensions.getOrDefault(field.code(),List.of()))).toList();
            columns.add(new ExcelUtil.DynamicColumn(field.name()+" ["+field.code()+"]",values));
        }
        require(!columns.isEmpty());
        return new WorkpayExcelVO(data,columns);
    }

    /** 按来源排他锁互斥 -> 仅当前无占用时允许撤销或建立其他来源。 */
    public void requireFree(String kind,Long id) {
        check(items.occupied(WorkpayKind.valueOf(kind).name(),id)==null,"工票已有工资占用，请先处理关联工资单");
    }

    /** 上游已锁定真实计划或派工，不能撤销仍有活动计时工单的来源。 */
    public void requireTimingPlanFree(Long id) {
        timing.getObject().requireProductionFree(id,true);
    }

    /** 派工签收逆向必须释放工单，不影响单纯质检登记。 */
    public void requireTimingDispatchFree(Long id) {
        timing.getObject().requireProductionFree(id,false);
    }

    /** 绩效审核与工资月结都先锁在职人员，避免同月变动静默漏计。 */
    public void requireOpen(Long employeeId,String month) {
        require(personnel.lockHistoricalEmployeeNames(List.of(employeeId)).containsKey(employeeId));
        check(sheets.closed(employeeId,month)==null,"绩效已计入月结，请先冲销工资月结");
    }

    /** 成本分摊只读取已过账的工资快照，金额为元。 */
    public record Wage(Long id,String number,Long employeeId,String employeeName,String month,BigDecimal amount,Integer version) {
        /**
         * 分摊批查只传入已持久化的快照。执行流程：保留工资身份与版本 -> 省略展示名和员工资料。
         * @param id 工资主键
         * @param month 分摊归属月份
         * @param amount 分摊记录保存的工资金额
         * @param version 分摊时的工资版本
         */
        public Wage(Long id, String month, BigDecimal amount, Integer version) {
            // 单号及人员不作为查找条件，绝不从分摊页面猜测。
            this(id, null, null, null, month, amount, version);
        }

        /**
         * 校验关联。执行流程：匹配同一已过账工资 -> 复核期间及版本 -> 按分核对金额。
         * @param doc 当前工资范围内的记录，失权或不存在时为空
         * @return 完整快照与工资一致才可继续复核计件来源
         */
        private boolean matches(WorkpayEntity doc) {
            // 数据库小数尾零不改变金额，超出分的有效精度不能进入成本分摊。
            return doc != null && id.equals(doc.id) && WorkpayStatus.POSTED.name().equals(doc.status)
                    && month != null && month.equals(doc.month) && version != null && version.equals(doc.version)
                    && amount != null && doc.amount != null && amount.compareTo(doc.amount) == 0
                    && doc.amount.signum() > 0 && doc.amount.stripTrailingZeros().scale() <= 2;
        }
    }

    /** 逐单与批量成本复核共用字段授权。执行流程：核对工资身份、归属及金额 -> 任一缺权即隐藏关联。 */
    private boolean wageFields() {
        // 摊销涉及实际金额，隐藏金额时也不暴露分摊是否匹配。
        return List.of("number","status","employeeId","amount","month").stream().allMatch(this::view);
    }

    /**
     * 管理端分摊列表读取工资单号。执行流程：核对入口、工资及员工权限 -> 按真实工资键去重分批 ->
     * 筛选工资与员工范围、绩效和工票来源 -> 按每张分摊的独立快照返回授权单号。
     * @param snapshots 分摊主键到对应工资快照，仅允许从本页持久化分摊单取得
     * @return 分摊主键到可读工资单号，不返回人员、工资金额或工票明细
     */
    @Transactional(readOnly = true)
    public Map<Long, String> wageNumbers(Map<Long, Wage> snapshots) {
        // 即使代办用户有权，也不改变开放接口的字段集合。
        if (snapshots.isEmpty() || RequestUtil.getInterfaceEntry() != ApiEntryEnum.ADMIN || RequestUtil.getOpenAccount() != null
                || !granted("workpay:sheet:query") || !wageFields() || !granted("personnel:employee:query")
                || !fields.canView("personnelEmployee", "name")) return Map.of();
        // 每个工资主键只在一个批次内核验，保留指向同一工资的不同分摊及版本。
        var owners = new LinkedHashMap<Long, List<Long>>();
        snapshots.forEach((share, wage) -> {
            // 残缺的工资键不能用于查询。
            if (wage.id() != null && wage.id() > 0) owners.computeIfAbsent(wage.id(), key -> new ArrayList<>()).add(share);
        });
        // 账务数据和员工资料仅在分批方法内部使用，调用方只得到原单号。
        var result = new HashMap<Long, String>();
        var ids = new ArrayList<>(owners.keySet());
        for (int start = 0; start < ids.size(); start += WAGE_BATCH) {
            // 只按本批工资标识查库，避免按明细或按员工调用单笔读取。
            var batch = ids.subList(start, Math.min(start + WAGE_BATCH, ids.size()));
            var docs = visibleWages(batch);
            // 先排除全部快照失效的工资，再复核其他业务来源。
            docs.values().removeIf(doc -> owners.get(doc.id).stream().noneMatch(share -> snapshots.get(share).matches(doc)));
            if (docs.isEmpty()) continue;
            // 复核绩效和原工票，不以列表的工资裸主键或已缓存结果代替。
            retainVisibleRewards(docs);
            if (docs.isEmpty()) continue;
            retainVerifiedTickets(docs);
            // 精确到每张分摊，多版本共存时禁止把最新单号附给历史版本。
            docs.forEach((id, doc) -> owners.get(id).forEach(share -> {
                if (snapshots.get(share).matches(doc)) result.put(share, doc.number);
            }));
        }
        return result;
    }

    /**
     * 读取过账工资。执行流程：按正式工资范围查询 -> 仅保留有显示名且归属员工可见的记录。
     * @param ids 本批去重的工资键
     * @return 本批已过滤的工资，后续还须核实快照、绩效及工票
     */
    private Map<Long, WorkpayEntity> visibleWages(List<Long> ids) {
        // 只选择校验列，不取得说明、审计资料或具体工价。
        var query = Wrappers.lambdaQuery(WorkpayEntity.class)
                .select(WorkpayEntity::getId, WorkpayEntity::getNumber, WorkpayEntity::getEmployeeId, WorkpayEntity::getStatus,
                        WorkpayEntity::getMonth, WorkpayEntity::getIncludeReward, WorkpayEntity::getAmount, WorkpayEntity::getVersion)
                .in(WorkpayEntity::getId, ids).eq(WorkpayEntity::getStatus, WorkpayStatus.POSTED.name());
        // 与 find 一致，仅正式范围内的工资可作为成本来源。
        var docs = new HashMap<Long, WorkpayEntity>();
        for (var doc : sheets.selectList(scopes.query(query, SCOPE, WorkpayEntity::getDepartmentId))) {
            // 姓名、单号和归属字段必须可核验。
            if (doc.employeeId != null && doc.number != null && !doc.number.isBlank() && doc.includeReward != null)
                docs.put(doc.id, doc);
        }
        if (docs.isEmpty()) return docs;
        // 与原单使用同一员工范围，离职员工的历史工资仍可追溯。
        var names = personnel.employeeNames(docs.values().stream().map(WorkpayEntity::getEmployeeId).distinct().toList(), false);
        docs.values().removeIf(doc -> names.get(doc.employeeId) == null || names.get(doc.employeeId).isBlank());
        return docs;
    }

    /**
     * 复核合并绩效。执行流程：按工资月份及实际员工分组 -> 批查可见范围 -> 移除无权的员工当月工资。
     * @param docs 已通过员工及原单金额校验的当前批次
     */
    private void retainVisibleRewards(Map<Long, WorkpayEntity> docs) {
        // 只复核计入绩效的工资，互不影响同月其他员工或同员工其他月份。
        var periods = new HashMap<String, Set<Long>>();
        for (var doc : docs.values()) if (doc.includeReward)
            periods.computeIfAbsent(doc.month, key -> new HashSet<>()).add(doc.employeeId);
        if (periods.isEmpty()) return;
        // 绩效金额缺权时不触及绩效来源，也不提供可反推金额是否匹配的单号。
        Map<String, Set<Long>> visible = view("reward") ? performance.getObject().visibleRewardPeriods(periods) : Map.of();
        docs.values().removeIf(doc -> doc.includeReward && !visible.getOrDefault(doc.month, Set.of()).contains(doc.employeeId));
    }

    /**
     * 批查计件依据。执行流程：按授权工资键查明细 -> 逐类型批读来源 -> 一条失权或快照不符即移除整单。
     * @param docs 已通过员工和绩效校验的本批工资
     */
    private void retainVerifiedTickets(Map<Long, WorkpayEntity> docs) {
        // 不读取具体工价或行金额。计时工单另在数据库比对已占用原价与金额，避免普通工资明细暴露。
        var lines = items.selectList(Wrappers.lambdaQuery(WorkpayItemEntity.class)
                .select(WorkpayItemEntity::getSheetId, WorkpayItemEntity::getKind, WorkpayItemEntity::getSourceId,
                        WorkpayItemEntity::getActiveSourceId, WorkpayItemEntity::getSourceNumber,
                        WorkpayItemEntity::getProcessName, WorkpayItemEntity::getQuantity)
                .in(WorkpayItemEntity::getSheetId, docs.keySet()));
        retainVerifiedTickets(docs, lines);
    }

    /**
     * 复核已装载的工资行。执行流程：按种类批查计件依据 -> 核对占用、人员及快照 -> 移除失效单据。
     * @param docs 待复核工资，失效的工资会从集合中移除
     * @param lines 对应单据的完整明细
     * @return 本批查得的裁床工票，只可供通过整单复核的记录使用
     */
    private Map<Long, CuttingService.Ticket> retainVerifiedTickets(Map<Long, WorkpayEntity> docs, List<WorkpayItemEntity> lines) {
        if (lines.isEmpty()) return Map.of();
        // 票号可能跨类型重复，按类型与实际来源主键共同定位。
        var cuts = sourceIds(lines, WorkpayKind.CUT);
        var jobs = sourceIds(lines, WorkpayKind.DISPATCH);
        var checks = sourceIds(lines, WorkpayKind.QUALITY);
        var timed = sourceIds(lines, WorkpayKind.TIMED);
        Map<Long, WorkHoursEntity> hours = timed.isEmpty() ? Map.of() : timing.getObject().paySources(timed, true);
        // 每种来源在本批最多一次读取，分别执行扫码、派工签收、质检和返修校验。
        Map<Long, CuttingService.Ticket> cards = cuts.isEmpty() ? Map.of() : cutting.getObject().payTickets(cuts);
        Map<Long, WorkshopService.Piece> direct = jobs.isEmpty() ? Map.of() : workshop.getObject().directPayPieces(jobs);
        Map<Long, WorkshopService.Piece> quality = checks.isEmpty() ? Map.of() : workshop.getObject().qualityPayPieces(checks);
        for (var line : lines) {
            // 已被同单其他工票排除的工资不再处理。
            var doc = docs.get(line.sheetId);
            if (doc == null) continue;
            // 手填行不绑定外部来源，计件行必须仍独占真实来源。
            boolean valid;
            if (WorkpayKind.TEMP.name().equals(line.kind) || WorkpayKind.HOURS.name().equals(line.kind)) {
                valid = line.sourceId == null && line.activeSourceId == null;
            } else if (line.sourceId == null || !line.sourceId.equals(line.activeSourceId)) {
                valid = false;
            } else if (WorkpayKind.TIMED.name().equals(line.kind)) {
                // 来源必须仍是该员工当月已财核的工单，工时、工价、金额均为原始十进制值。
                var paid = hours.get(line.sourceId);
                valid = paid != null && doc.employeeId.equals(paid.getEmployeeId()) && paid.getWorkDate() != null
                        && YearMonth.from(paid.getWorkDate()).toString().equals(doc.month)
                        && sameTicket(line, paid.getNumber(), paid.getTaskName(), paid.getHours());
            } else if (WorkpayKind.CUT.name().equals(line.kind)) {
                // 裁床使用真实扫码票号及当前有效件数。
                var ticket = cards.get(line.sourceId);
                valid = ticket != null && sameTicket(line, ticket.number(), CUT_PROCESS, ticket.quantity());
            } else {
                // 派工、质检以实际生产员计件，不能用接收人或检验员替代。
                var piece = WorkpayKind.DISPATCH.name().equals(line.kind) ? direct.get(line.sourceId)
                        : WorkpayKind.QUALITY.name().equals(line.kind) ? quality.get(line.sourceId) : null;
                valid = piece != null && doc.employeeId.equals(piece.employeeId())
                        && sameTicket(line, piece.number(), piece.processName(), piece.quantity());
            }
            // 任一来源失效，整张工资不再参与关联。
            if (!valid) docs.remove(line.sheetId);
        }
        return cards;
    }

    /**
     * 工票键分组。执行流程：限制来源种类与有效占用 -> 按真实主键去重。
     * @param lines 一批已授权工资的工票
     * @param kind 工资来源类型
     * @return 可批量复核的来源主键
     */
    private static List<Long> sourceIds(List<WorkpayItemEntity> lines, WorkpayKind kind) {
        // 无效占用仍会在整单比较时被拒绝，不会触发额外的来源查询。
        return lines.stream().filter(row -> kind.name().equals(row.kind) && row.sourceId != null && row.sourceId > 0
                        && row.sourceId.equals(row.activeSourceId))
                .map(WorkpayItemEntity::getSourceId).distinct().toList();
    }

    /**
     * 统一校验计件快照。执行流程：核对件数 -> 核对单号和工序名称，缺失或失配时返回否。
     * @param row 持久化工票
     * @param number 当前可见来源单号
     * @param process 当前可见工序
     * @param quantity 当前可计件数量
     * @return 原单数据是否一致
     */
    private static boolean sameTicket(WorkpayItemEntity row, String number, String process, BigDecimal quantity) {
        // 金额精度不参与工票数量比较，已保存值不得被实际来源重写。
        return quantity != null && row.quantity != null && row.quantity.compareTo(quantity) == 0
                && number != null && number.equals(row.sourceNumber) && process != null && process.equals(row.processName);
    }

    /** 成本来源复核 -> 按实际工资单锁及员工范围提供可归集值。 */
    public Wage wage(Long id,boolean lock) {
        require(wageFields());
        RequestUtil.requireOpenRoute("GET /openapi/workpay/sheet/{id}");
        var doc=find(id,lock);
        require(canReadSettlement(doc));
        check(WorkpayStatus.POSTED.name().equals(doc.status),"工资尚未过账或已冲销");
        // 分摊只接受仍可核对的工资归属。
        var name=personnel.employeeNames(List.of(doc.employeeId),false).get(doc.employeeId);
        require(name!=null);
        verify(doc,rows(id),false);
        return new Wage(id,doc.number,doc.employeeId,name,doc.month,doc.amount,doc.version);
    }

    /** 已冲销的分摊只核来源可见性，不用当前工资代替原月结金额。 */
    public void verifyWageHistory(Long id) {
        RequestUtil.requireOpenRoute("GET /openapi/workpay/sheet/{id}");
        var doc=find(id,false);
        require(List.of("number","status","employeeId","amount","month").stream().allMatch(this::view)
                && canReadSettlement(doc));
        if (!WorkpayStatus.VOID.name().equals(doc.status)) verify(doc,rows(id),false);
    }

    /** 绩效参与结算时应结金额也受绩效范围和金额授权保护。 */
    private boolean canReadSettlement(WorkpayEntity doc) {
        if (!doc.includeReward) return true;
        RequestUtil.requireOpenRoute("GET /openapi/performance/account/page");
        return view("reward") &&
                performance.getObject().rewardVisible(List.of(doc.employeeId),doc.month).contains(doc.employeeId);
    }

    /** 工票逐行四舍五入到分 -> 检查数据库可表示的金额，不接受零工价。 */
    static BigDecimal subtotal(BigDecimal quantity,BigDecimal price) {
        check(quantity!=null && price!=null && quantity.signum()>0 && price.signum()>0,"工时、数量与工价须大于零");
        var amount=quantity.multiply(price).setScale(2,RoundingMode.HALF_UP);
        check(amount.signum()>0 && amount.precision()<=28,"工票金额不足一分或过大");
        return amount;
    }

    /** 锁定已选人员 -> 限定首次建档部门及状态 -> 建立工资草稿，禁止跨部门代建。 */
    private WorkpayEntity create(WorkpayUpdateDTO input) {
        write(true,"employeeId","month");
        check(input.id()==null && input.version()==null && input.employeeId()!=null && input.month()!=null && input.items()!=null,
                "请先选择工资归属、月份并填写工票");
        var doc=new WorkpayEntity();
        doc.departmentId=RequestUtil.getRequestUser().getDepartmentId();
        // 本人建档也需检查是否被限定在其他部门。
        var scope=resolver.resolve(SCOPE);
        require(doc.departmentId!=null && scope.kind()!=ResolvedDataScope.Kind.NONE &&
                (scope.kind()!=ResolvedDataScope.Kind.DEPARTMENTS || scope.departmentIds().contains(doc.departmentId)));
        doc.employeeId=input.employeeId();
        doc.month=input.month();
        doc.version=0;
        doc.deleted=false;
        doc.status=WorkpayStatus.DRAFT.name();
        doc.reward=BigDecimal.ZERO;
        doc.includeReward=false;
        doc.number=numbers.generateOrderNo(BizOrderTypeEnum.WORKPAY_SHEET);
        return doc;
    }

    /** 原始行不能改价、换源或借保存删除。新行必须复核来源、工序、数量和工价。 */
    private WorkpayItemEntity append(WorkpayEntity doc,WorkpayUpdateDTO.Item input,boolean add) {
        write(add,"kind","quantity","price","processName");
        boolean timed=input.kind()==WorkpayKind.TIMED;
        check(input.kind()!=null && (timed ? input.price()==null && input.sourceVersion()!=null
                : input.price()!=null && input.sourceVersion()==null),"请核对工资来源、单价和计时工单版本");
        if (timed) timing.getObject().requireTransfer();
        if (input.kind()==WorkpayKind.HOURS) timing.getObject().requireManualFree(doc.employeeId,doc.month);
        var row=new WorkpayItemEntity();
        row.kind=input.kind().name();
        row.price=input.price();
        row.sourceId=input.sourceId();
        row.version=0;
        row.deleted=false;
        if (input.kind()==WorkpayKind.TEMP || input.kind()==WorkpayKind.HOURS) {
            // 手工记录不得伪造来源，工时按月累计范围核实。
            check(input.sourceId()==null && input.processName()!=null && !input.processName().isBlank()
                    && input.quantity()!=null,"请填写临时工序名称与件数或工时");
            row.processName=input.processName().strip();
            row.quantity=input.quantity();
        } else {
            write(add,"sourceId");
            check(row.sourceId!=null && input.processName()==null && input.quantity()==null,"请选择原单，关联数量和工序由原单带入");
            var version=source(doc,row,true);
            if (timed) {
                timing.getObject().requireTransfer();
                check(input.sourceVersion().equals(version),"计时工单已变化，请重新选择");
            } else if (input.kind()==WorkpayKind.DISPATCH || input.kind()==WorkpayKind.QUALITY) {
                timing.getObject().requirePieceFree(row.sourceId,input.kind()==WorkpayKind.QUALITY);
            }
            requireFree(row.kind,row.sourceId);
        }
        // 服务端重新计算金额和动态值归属。
        row.itemAmount=subtotal(row.quantity,row.price);
        row.rowExtensions=input.rowExtensions();
        return row;
    }

    /** 全量行键复核 -> 现有行仅接受扩展列 -> 追加新工票，原工票不允许隐藏删除。 */
    private List<WorkpayItemEntity> merge(WorkpayEntity doc,WorkpayUpdateDTO input,boolean add) {
        var old=add ? List.<WorkpayItemEntity>of() : rows(doc.id);
        verify(doc,old,true);
        if (input.items()==null) return old;
        write(add,ITEMS);
        var remaining=new HashMap<Long,WorkpayItemEntity>();
        old.forEach(row -> remaining.put(row.id,row));
        var lines=new ArrayList<WorkpayItemEntity>();
        var sources=new HashSet<String>();
        for (var item:input.items()) {
            if (item.id()==null) {
                // 同批重复在插入前报错，跨单由来源锁及唯一键保护。
                check(item.sourceId()==null || sources.add(item.kind()+"#"+item.sourceId()),"同一来源工票不能重复计件");
                lines.add(append(doc,item,add));
            } else {
                var row=remaining.remove(item.id());
                check(row!=null && item.kind()==null && item.processName()==null && item.quantity()==null
                        && item.price()==null && item.sourceId()==null && item.sourceVersion()==null,"已存工票不能换源或改价，请使用调价操作");
                row.rowExtensions=item.rowExtensions();
                lines.add(row);
            }
        }
        check(remaining.isEmpty(),"已保存工票不得移除，录入错误请作废后重建");
        return lines;
    }

    /** 工票按分相加 -> 绩效快照仅在月结后计入，不按来源档案重刷。 */
    static void total(WorkpayEntity doc,List<WorkpayItemEntity> lines) {
        // 同一人员同月工时不允许超过自然月总时长。
        boolean sourced=lines.stream().anyMatch(row -> WorkpayKind.TIMED.name().equals(row.kind));
        check(!sourced || lines.stream().noneMatch(row -> WorkpayKind.HOURS.name().equals(row.kind)),
                "同一工资月不能混用手填工时与计时工单");
        var hours=lines.stream().filter(row -> WorkpayKind.HOURS.name().equals(row.kind) || WorkpayKind.TIMED.name().equals(row.kind))
                .map(WorkpayItemEntity::getQuantity).reduce(BigDecimal.ZERO,BigDecimal::add);
        check(hours.compareTo(BigDecimal.valueOf(YearMonth.parse(doc.month).lengthOfMonth()*24L))<=0,
                "计薪工时不得超过当月总时长");
        doc.baseAmount=lines.stream().map(WorkpayItemEntity::getItemAmount).reduce(BigDecimal.ZERO,BigDecimal::add);
        doc.amount=doc.baseAmount.add(doc.reward);
        check(doc.amount.signum()>=0 && doc.amount.precision()<=28 && doc.baseAmount.precision()<=28,"应结金额为负或超出范围");
    }

    /** 在已锁定的工资范围执行状态和版本双重条件更新 -> 任一冲突整单回滚。 */
    private void persist(WorkpayEntity doc,String before) {
        RequestUtil.verifyCurrentSession();
        if (before==null) {
            check(sheets.insert(doc)==1,"工资建单失败");
            return;
        }
        // 使用实体乐观锁插件，禁止手工递增版本。
        var q=Wrappers.lambdaUpdate(WorkpayEntity.class).eq(WorkpayEntity::getId,doc.id).eq(WorkpayEntity::getStatus,before);
        check(sheets.update(doc,scopes.update(q,SCOPE,WorkpayEntity::getDepartmentId))==1,"工资单已变化，请刷新后操作");
    }

    /** 写草稿 -> 按实际主键写动态列及占用 -> 同事务新增流水。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public String save(WorkpayUpdateDTO input,boolean add) {
        require(granted("workpay:sheet:query") && granted(add?"workpay:sheet:add":"workpay:sheet:update") && view("status"));
        check(add || input.id()!=null && input.version()!=null && input.month()==null && input.employeeId()==null,
                "请核对工资版本，已保存的人员与月份不能更改");
        var old=add?null:find(input.id(),true);
        var doc=add?create(input):new WorkpayEntity();
        if (!add) {
            check(WorkpayStatus.DRAFT.name().equals(old.status) && Objects.equals(input.version(),old.version),"仅当前版本的草稿可修改");
            BeanUtils.copyProperties(old,doc);
        }
        // 归属须在可见且在职的员工记录内。
        require(view("employeeId") && personnel.employeeNames(List.of(doc.employeeId),true).containsKey(doc.employeeId));
        if (add) {
            // 同一员工共用人员行锁。只检查重复关系，不回送他部门的原工资单信息。
            check(!sheets.exists(Wrappers.lambdaQuery(WorkpayEntity.class)
                    .eq(WorkpayEntity::getEmployeeId,doc.employeeId).eq(WorkpayEntity::getMonth,doc.month)
                    .ne(WorkpayEntity::getStatus,WorkpayStatus.VOID.name())),"该员工本月已有工资单，请核对原单或联系负责人");
        }
        if (input.remark()!=null) {
            write(add,"remark");
            doc.remark=input.remark().strip();
        }
        if (input.includeReward()!=null) {
            write(add,"includeReward");
            doc.includeReward=input.includeReward();
        }
        // 原有工票不可替换，扩展列按原主键回填。
        var lines=merge(doc,input,add);
        total(doc,lines);
        design.validateRequired(RESOURCE,doc,old);
        if (add) persist(doc,null);
        var oldIds=lines.stream().map(WorkpayItemEntity::getId).toList();
        for (var row:lines) {
            if (row.id!=null) continue;
            row.sheetId=doc.id;
            check(items.insert(row)==1,"新增工票失败");
        }
        boolean extra=design.save(RESOURCE,doc.id,input.extensions(),add);
        boolean details=input.items()!=null && design.saveRows(RESOURCE,doc.id,ITEMS,lines,oldIds,
                lines.stream().map(WorkpayItemEntity::getId).toList(),add);
        if (!add) {
            // 没有提交差异时不增加版本和审计流水。
            if (!extra && !details && !oldIds.contains(null) && Objects.equals(doc.includeReward,old.includeReward)
                    && Objects.equals(doc.remark,old.remark)) return doc.id.toString();
            persist(doc,old.status);
        }
        record(doc,add?WorkpayAction.ADD:WorkpayAction.UPDATE,new WorkpayEventEntity());
        return doc.id.toString();
    }

    /** 核对当前状态和操作 -> 仅返回合法后继状态，已月结必须先冲销。 */
    static WorkpayStatus target(WorkpayStatus current,WorkpayAction action) {
        return switch (action) {
            case APPROVE -> {
                check(current==WorkpayStatus.DRAFT,"仅草稿可以审核");
                yield WorkpayStatus.APPROVED;
            }
            case REVOKE -> {
                check(current==WorkpayStatus.APPROVED,"仅已审核工资允许撤审");
                yield WorkpayStatus.DRAFT;
            }
            case POST -> {
                check(current==WorkpayStatus.APPROVED,"请先审核工资");
                yield WorkpayStatus.POSTED;
            }
            case REVERSE -> {
                check(current==WorkpayStatus.POSTED,"仅已月结工资允许冲销");
                yield WorkpayStatus.APPROVED;
            }
            case VOID -> {
                check(current==WorkpayStatus.DRAFT,"仅草稿允许作废");
                yield WorkpayStatus.VOID;
            }
            default -> throw new IllegalArgumentException("不支持的工资动作");
        };
    }

    /** 锁定单据 -> 核实操作人可查看金额、归属和月份 -> 核对原版本。 */
    private WorkpayEntity locked(Long id,Integer version,boolean reversing) {
        require(List.of("status","employeeId","month","amount","baseAmount",ITEMS).stream().allMatch(this::view));
        var doc=find(id,true);
        check(doc.version.equals(version),"工资版本已变化，请刷新后操作");
        // 新的核算要求当前在职，离职后仍允许在原范围内冲销、撤审和作废。
        var employees=reversing?personnel.lockHistoricalEmployeeNames(List.of(doc.employeeId))
                :personnel.employeeNames(List.of(doc.employeeId),true);
        require(employees.containsKey(doc.employeeId));
        return doc;
    }

    /** 独立调价权限与原行归属校验 -> 重新计算金额 -> 保留调整前后及原因。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public String adjust(WorkpayUpdateDTO.Adjustment input) {
        require(granted("workpay:sheet:adjust") && view("quantity") && view("itemAmount"));
        write(false,ITEMS,"price","reason");
        var doc=locked(input.id(),input.version(),false);
        check(WorkpayStatus.DRAFT.name().equals(doc.status),"仅草稿可以调价");
        var lines=rows(doc.id);
        verify(doc,lines,true);
        var row=lines.stream().filter(item -> item.id.equals(input.itemId())).findFirst().orElse(null);
        check(row!=null && row.price.compareTo(input.price())!=0,"请选择本单工票并修改工价");
        check(!WorkpayKind.TIMED.name().equals(row.kind),"计时工单价格随原单财核，不允许在工资单调价");
        // 业务流水冻结调价前后的价格，通用日志只记动作和版本。
        var event=new WorkpayEventEntity();
        event.itemId=row.id;
        event.previousPrice=row.price;
        event.price=input.price();
        event.reason=input.reason().strip();
        row.price=input.price();
        row.itemAmount=subtotal(row.quantity,row.price);
        total(doc,lines);
        persist(doc,doc.status);
        check(items.updateById(row)==1,"调价工票已变化");
        record(doc,WorkpayAction.ADJUST,event);
        return doc.id.toString();
    }

    /** 校验状态、来源及版本 -> 月结核实绩效，冲销检查成本占用，作废释放来源 -> 追加不可覆盖流水。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public String transition(WorkpayUpdateDTO.Transition input,WorkpayAction action) {
        // 入口与业务动作双重授权，内部调用也不能借审核权执行过账或冲销。
        require(granted("workpay:sheet:"+action.name().toLowerCase(Locale.ROOT)));
        var doc=locked(input.id(),input.version(),action==WorkpayAction.REVERSE || action==WorkpayAction.REVOKE || action==WorkpayAction.VOID);
        var before=doc.status;
        var next=target(WorkpayStatus.valueOf(before),action);
        var lines=rows(doc.id);
        verify(doc,lines,true);
        var event=new WorkpayEventEntity();
        if (doc.includeReward) require(view("includeReward") && view("reward"));
        if (action==WorkpayAction.POST) {
            // 与计时工单建档共用员工锁，明确拒绝漏结，不自动补入任何工资行。
            timing.getObject().requireSettled(doc.employeeId,doc.month,doc.id);
            // 只有显式选计的已审工资才锁取该月绩效。
            if (doc.includeReward) {
                RequestUtil.requireOpenRoute("GET /openapi/performance/account/page");
                doc.reward=performance.getObject().rewardTotal(doc.employeeId,doc.month,true);
            }
            total(doc,lines);
            event.amount=doc.amount;
        } else if (action==WorkpayAction.REVERSE) {
            require(canReadSettlement(doc));
            // 已进入成本分摊的工资须等待下游撤销，冲销记原结算的负数。
            costs.getObject().assertWageFree(doc.id);
            event.amount=doc.amount.negate();
            doc.reward=BigDecimal.ZERO;
            total(doc,lines);
        } else if (action==WorkpayAction.VOID) {
            for (var row:lines) {
                if (row.activeSourceId==null) continue;
                // 仅释放唯一占用，保留来源与历史金额。
                row.activeSourceId=null;
                check(items.updateById(row)==1,"工资工票已变化");
            }
        }
        doc.status=next.name();
        persist(doc,before);
        record(doc,action,event);
        return doc.id.toString();
    }

    /** 原单历史复核 -> 单独按价格、原因和金额授权裁剪。 */
    public List<WorkpayVO.History> history(Long id) {
        require(granted("support:dataChangeLog:query") && view("status"));
        var doc=find(id,false);
        // 明细已失权时不能通过调价历史取得来源行。
        boolean item=view(ITEMS);
        if (item && !WorkpayStatus.VOID.name().equals(doc.status)) verify(doc,rows(id),false);
        // 仅当前生效的过账有可复核的绩效来源，冲销后旧流水不再返回历史金额。
        boolean money=WorkpayStatus.POSTED.name().equals(doc.status) && view("amount") && canReadSettlement(doc);
        var list=events.selectList(Wrappers.lambdaQuery(WorkpayEventEntity.class)
                .eq(WorkpayEventEntity::getSheetId,id).orderByDesc(WorkpayEventEntity::getSheetVersion));
        return list.stream().map(e -> new WorkpayVO.History(e.getCreateTime(),WorkpayAction.valueOf(e.action).getTitle(),
                item?e.itemId:null,item && view("price")?e.previousPrice:null,item && view("price")?e.price:null,
                item && view("reason")?e.reason:null,money && doc.version.equals(e.sheetVersion)?e.amount:null)).toList();
    }

    /** 先记按版本唯一的业务流水 -> 提交后再投递通用变更事件，失败回滚不产生成功记录。 */
    private void record(WorkpayEntity doc,WorkpayAction action,WorkpayEventEntity event) {
        event.sheetId=doc.id;
        event.sheetVersion=doc.version;
        event.action=action.name();
        event.version=0;
        event.deleted=false;
        check(events.insert(event)==1,"工资流水写入失败");
        // 工资敏感值不进入操作日志或公共变更日志。
        var context=AuditContextHolder.get();
        var changes=List.of(AuditFieldChange.builder().field("version").label("版本")
                .before(doc.version==0?null:String.valueOf(doc.version-1)).after(doc.version.toString()).build());
        var source=RequestUtil.getOpenAccount()==null?AuditChangeSourceTypeEnum.HUMAN:AuditChangeSourceTypeEnum.THIRD_PARTY;
        var change=action==WorkpayAction.ADD?DataChangeLogActionEnum.INSERT:DataChangeLogActionEnum.UPDATE;
        var audit=new DataChangeAuditEventCommand(context,doc.id,DataChangeLogBusinessTypeEnum.WORKPAY_SHEET_VALUE,
                change.getValue(),source.getValue(),null,action.getTitle(),null,null,null,null,action.getTitle(),changes);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            /** 事务成功后提交已脱敏事件。 */
            @Override public void afterCommit() {
                publisher.publish(audit);
            }
        });
        log.info("工票工资 - 写入流水, sheetId: {}",doc.id);
    }
}
