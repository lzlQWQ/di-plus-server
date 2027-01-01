package com.diluxue.diplus.boot.module.business.workstation.plan.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import com.diluxue.diplus.boot.module.business.workstation.plan.constant.WorkstationMode;
import com.diluxue.diplus.boot.module.business.workstation.plan.constant.WorkstationStatus;
import com.diluxue.diplus.boot.module.business.workstation.plan.dao.WorkstationLineDao;
import com.diluxue.diplus.boot.module.business.workstation.plan.dao.WorkstationPlanDao;
import com.diluxue.diplus.boot.module.business.workstation.plan.domain.dto.query.WorkstationPlanQueryDTO;
import com.diluxue.diplus.boot.module.business.workstation.plan.domain.entity.WorkstationLineEntity;
import com.diluxue.diplus.boot.module.business.workstation.plan.domain.entity.WorkstationPlanEntity;
import com.diluxue.diplus.boot.module.business.workstation.plan.domain.vo.WorkstationPlanExcelVO;
import com.diluxue.diplus.boot.module.business.workstation.plan.domain.vo.WorkstationPlanVO;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum.WORKSTATION_PLAN;
import static com.diluxue.diplus.boot.module.business.workstation.plan.service.WorkstationSources.*;

/**
 * 工位方案查询、引用与导出。关联来源先取权限交集，再执行分页和统计。
 * @author DiPlus
 * @since 2026/12/31
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class WorkstationPlanReader implements PageRecords.ReferenceSource {
    /** 版本、可用性和范围统一提示。 */
    static final String CONFLICT = "方案已变化或不可用，请刷新后核对";
    private final WorkstationPlanDao plans;
    private final WorkstationLineDao lines;
    private final WorkstationSources sources;
    private final FieldAccess fields;
    private final DataScopeOperations scopes;
    private final PageDesignService design;

    /** 当前方案属于建档人或建档部门的记录范围。 */
    private LambdaQueryWrapper<WorkstationPlanEntity> scoped() {
        action("query");
        sources.view("mode", "mpsId");
        return scopes.query(Wrappers.lambdaQuery(WorkstationPlanEntity.class), WORKSTATION_PLAN,
                WorkstationPlanEntity::getDepartmentId, WorkstationPlanEntity::getCreateBy);
    }

    /** 工票选来源时先在方案本级及制单、班组、设备组的交集内筛选已审单。 */
    List<WorkstationPlanEntity> approved(Long orderId, WorkstationMode mode) {
        var q = scoped().eq(WorkstationPlanEntity::getMpsId, orderId)
                .eq(WorkstationPlanEntity::getMode, mode.name())
                .eq(WorkstationPlanEntity::getStatus, WorkstationStatus.APPROVED.name());
        sources.restrict(q, mode.name());
        return plans.selectList(q.orderByDesc(WorkstationPlanEntity::getId));
    }

    /** 目标只能是已选制单同类型、同归属的唯一草稿。调用处先锁制单，再核对目标全部分配。 */
    WorkstationPlanEntity copyTarget(WorkstationPlanEntity source, Long orderId, boolean lock) {
        var q = scoped().eq(WorkstationPlanEntity::getMpsId, orderId)
                .eq(WorkstationPlanEntity::getMode, source.getMode())
                .eq(WorkstationPlanEntity::getStatus, WorkstationStatus.DRAFT.name())
                .eq(source.getTeamId() != null, WorkstationPlanEntity::getTeamId, source.getTeamId())
                .eq(source.getGroupId() != null, WorkstationPlanEntity::getGroupId, source.getGroupId());
        sources.restrict(q, source.getMode());
        if (lock) q.last("FOR UPDATE");
        var row = plans.selectOne(q);
        check(row != null, "未找到相同归属下可追加的目标草稿");
        return row;
    }

    /** 先做归属和状态核对。锁定时必须已在上层事务取得制单锁。 */
    WorkstationPlanEntity get(Long id, boolean lock) {
        check(id != null && id > 0, CONFLICT);
        var q = scoped().eq(WorkstationPlanEntity::getId, id);
        if (lock) q.last("FOR UPDATE");
        var row = plans.selectOne(q);
        permit(row != null);
        return row;
    }

    /** 读取全部实际行，不能用当前操作者的可见子集覆盖旧明细。 */
    List<WorkstationLineEntity> lines(Long id, boolean lock) {
        var q = Wrappers.lambdaQuery(WorkstationLineEntity.class).eq(WorkstationLineEntity::getPlanId, id)
                .orderByAsc(WorkstationLineEntity::getSeq, WorkstationLineEntity::getId);
        if (lock) q.last("FOR UPDATE");
        return lines.selectList(q);
    }

    /** 批量组合下拉范围，制单选项只返回已核实关联归属的记录。 */
    public List<SelectOptionVO> queryOptions(String source, Long ownerId, boolean borrowed, String keyword) {
        return sources.options(source, ownerId, borrowed, keyword);
    }

    /** 按单据实际版本和原工序顺序返回工序选择器。 */
    public WorkstationPlanVO.Operations operations(Long mpsId) {
        return sources.steps(mpsId);
    }

    /** 表头排序和筛选只登记当前资源的直属列。 */
    private LambdaQueryWrapper<WorkstationPlanEntity> filter(WorkstationPlanQueryDTO input) {
        var q = scoped();
        sources.restrict(q, input.getMode());
        if (input.getStatus() != null) sources.view("status");
        q.eq(input.getStatus() != null, WorkstationPlanEntity::getStatus, input.getStatus())
                .eq(input.getMode() != null, WorkstationPlanEntity::getMode, input.getMode())
                .eq(input.getMpsId() != null, WorkstationPlanEntity::getMpsId, input.getMpsId());
        var keyword = StringUtils.stripToNull(input.getKeyword());
        if (keyword != null) {
            boolean number = fields.canView(RESOURCE, "number"), remark = fields.canView(RESOURCE, "remark");
            permit(number || remark);
            q.and(g -> g.like(number, WorkstationPlanEntity::getNumber, keyword)
                    .or(number && remark).like(remark, WorkstationPlanEntity::getRemark, keyword));
        }
        input.setSortItemList(null);
        var columns = Map.<String, SFunction<WorkstationPlanEntity, ?>>of(
                "number", WorkstationPlanEntity::getNumber, "mode", WorkstationPlanEntity::getMode,
                "status", WorkstationPlanEntity::getStatus, "remark", WorkstationPlanEntity::getRemark,
                "approvedTime", WorkstationPlanEntity::getApprovedTime, "createTime", WorkstationPlanEntity::getCreateTime,
                "updateTime", WorkstationPlanEntity::getUpdateTime);
        design.restrict(q, RESOURCE, input.getExtensionFilter());
        return PageUtil.applyHeaders(input, q, columns).orderByDesc(WorkstationPlanEntity::getCreateTime, WorkstationPlanEntity::getId);
    }

    /** 总数和行主键同时受制单、班组或设备组范围约束。 */
    public PageResult<WorkstationPlanVO> queryPage(WorkstationPlanQueryDTO input) {
        var q = filter(input);
        Page<WorkstationPlanEntity> page = plans.selectPage(PageUtil.convert2PageQuery(input), q);
        return PageUtil.convert2PageResult(page, project(page.getRecords()));
    }

    /** 统一的非空和可读条件，隐藏姓名、外键与动态值不得相互兜底。 */
    private void put(Map<String, Object> row, String key, Object value) {
        if (value != null && fields.canView(RESOURCE, key)) row.put(key, value instanceof Long ? value.toString() : value);
    }

    /** 关联值同时输出真实标识和已授权标签。 */
    private void link(Map<String, Object> row, String key, Long id, String name) {
        if (id != null && name != null && fields.canView(RESOURCE, key)) {
            row.put(key, id.toString());
            row.put(key + "Label", name);
        }
    }

    /** 只补当前读取范围内单号、名称和动态字段。 */
    private List<WorkstationPlanVO> project(List<WorkstationPlanEntity> rows) {
        var names = sources.names(rows);
        design.fill(RESOURCE, rows);
        return rows.stream().map(doc -> {
            var out = new LinkedHashMap<String, Object>();
            out.put("id", doc.getId().toString());
            out.put("version", doc.getVersion());
            put(out, "number", doc.getNumber());
            put(out, "mode", doc.getMode());
            put(out, "status", doc.getStatus());
            put(out, "remark", doc.getRemark());
            put(out, "approvedTime", doc.getApprovedTime());
            put(out, "createTime", doc.getCreateTime());
            put(out, "updateTime", doc.getUpdateTime());
            link(out, "mpsId", doc.getMpsId(), names.documents().get(doc.getMpsId()));
            if (doc.getTeamId() != null) link(out, "teamId", doc.getTeamId(), names.teams().get(doc.getTeamId()).getName());
            if (doc.getGroupId() != null) link(out, "groupId", doc.getGroupId(), names.groups().get(doc.getGroupId()).getName());
            out.put("extensions", doc.getExtensions());
            return new WorkstationPlanVO(out);
        }).toList();
    }

    /** 明细在原组权限内加载。工序与员工撤权时不能从行标识或动态值反推出原分派。 */
    public WorkstationPlanVO queryDetail(Long id) {
        var doc = get(id, false);
        var order = sources.order(doc.getMpsId(), false, false);
        var result = project(List.of(doc)).getFirst();
        result.fields().put("mpsVersion", order.version);
        if (!fields.canView(RESOURCE, "lines")) return result;
        var selected = lines(id, false);
        var refs = sources.resources(doc, selected, false, false);
        design.fillRows(RESOURCE, id, "lines", selected, WorkstationLineEntity::getId);
        result.fields().put("lines", selected.stream().map(row -> {
            var v = new LinkedHashMap<String, Object>();
            var step = refs.steps().get(row.getStepId());
            v.put("id", row.getId().toString());
            link(v, "stepId", row.getStepId(), step.seq + " · " + step.operationName);
            // 工序行与工序档案的实际主键不同。仅在工序与其来源字段都获准后给出关联定位。
            if (v.containsKey("stepId")) v.put("operationId", step.operationId.toString());
            if (row.getEmployeeId() != null) link(v, "employeeId", row.getEmployeeId(), refs.employees().get(row.getEmployeeId()).getName());
            if (row.getEquipmentId() != null) link(v, "equipmentId", row.getEquipmentId(), refs.machines().get(row.getEquipmentId()).getName());
            put(v, "borrowed", row.getBorrowed());
            put(v, "stationNo", row.getStationNo());
            put(v, "lineRemark", row.getLineRemark());
            v.put("rowExtensions", row.getRowExtensions());
            return v;
        }).toList());
        return result;
    }

    /** 导出同一批过滤后的全量主档，动态值按工作区可读投影展示。 */
    public WorkstationPlanExcelVO.Sheet exportRows(WorkstationPlanQueryDTO input) {
        action("export");
        var docs = plans.selectList(new Page<>(1, 10001, false), filter(input));
        check(!docs.isEmpty() && docs.size() <= 10000, "无可导出记录或超过一万条，请调整筛选条件");
        var rows = project(docs).stream().map(v -> {
            var out = new WorkstationPlanExcelVO();
            var r = v.fields();
            out.setNumber((String) r.get("number"));
            out.setMode(WorkstationMode.valueOf((String) r.get("mode")).getDesc());
            if (r.containsKey("status")) out.setStatus(WorkstationStatus.valueOf((String) r.get("status")).getDesc());
            out.setMpsNumber((String) r.get("mpsIdLabel"));
            out.setTeamName((String) r.get("teamIdLabel"));
            out.setGroupName((String) r.get("groupIdLabel"));
            out.setRemark((String) r.get("remark"));
            out.setCreateTime(Objects.toString(r.get("createTime"), null));
            out.setUpdateTime(Objects.toString(r.get("updateTime"), null));
            out.setApprovedTime(Objects.toString(r.get("approvedTime"), null));
            return out;
        }).toList();
        var columns = PageWorkbook.reportColumns(design.schema(RESOURCE)).stream().map(column ->
                new ExcelUtil.DynamicColumn(column.field().name(), docs.stream().<Object>map(row ->
                        PageWorkbook.reportText(column, row.getExtensions() == null ? null
                                : row.getExtensions().get(column.field().code()))).toList())).toList();
        return new WorkstationPlanExcelVO.Sheet(rows, columns);
    }

    /**
     * 只加载工位方案的实际明细。导入预览不占用写锁，保存仍由原提交入口加锁重验。
     * @param id 主档主键
     * @param section 当前行组
     * @param writing 是否预览导入
     * @return 携带当前主档版本、原行键及已授权动态值的记录
     */
    public WorkstationPlanEntity lineDocument(Long id, String section, boolean writing) {
        check("lines".equals(section), "未知明细分组");
        action(writing ? "import" : "export");
        sources.view("lines", "stepId");
        if (writing) {
            action("update");
            sources.view("status");
            sources.write(false, "lines");
        }
        var doc = get(id, false);
        check(!writing || WorkstationStatus.DRAFT.equalsValue(doc.getStatus()), CONFLICT);
        sources.order(doc.getMpsId(), false, writing);
        var selected = lines(id, false);
        check(!selected.isEmpty() && selected.size() <= 500
                && selected.stream().allMatch(line -> id.equals(line.getPlanId())), CONFLICT);
        // 人员、班组、设备组、机台和制单工序权限与原详情保持一致。
        sources.resources(doc, selected, false, writing);
        design.fillRows(RESOURCE, id, "lines", selected, WorkstationLineEntity::getId);
        doc.setLines(selected);
        return doc;
    }

    /** 按真实方案和完整明细范围导出，每项扩展值仍由权限及人员可见范围处理。 */
    public WorkstationPlanExcelVO.Details exportLines(Long id) {
        action("export");
        sources.view("lines", "stepId");
        var doc = get(id, false);
        var order = sources.order(doc.getMpsId(), false, false);
        var selected = lines(id, false);
        check(!selected.isEmpty() && selected.size() <= 500, "请核对明细行数");
        var refs = sources.resources(doc, selected, false, false);
        design.fillRows(RESOURCE, id, "lines", selected, WorkstationLineEntity::getId);
        var rows = selected.stream().map(row -> {
            var out = new WorkstationPlanExcelVO.Line();
            if (fields.canView(RESOURCE, "number")) out.setNumber(doc.getNumber());
            out.setMpsNumber(order.number);
            var step = refs.steps().get(row.getStepId());
            out.setOperation(step.seq + " · " + step.operationName);
            if (row.getEmployeeId() != null) {
                out.setEmployee(refs.employees().get(row.getEmployeeId()).getName());
                out.setBorrowed(Boolean.TRUE.equals(row.getBorrowed()) ? "是" : "否");
            }
            if (row.getEquipmentId() != null) out.setMachine(refs.machines().get(row.getEquipmentId()).getName());
            if (fields.canView(RESOURCE, "stationNo")) out.setStationNo(row.getStationNo());
            if (fields.canView(RESOURCE, "lineRemark")) out.setLineRemark(row.getLineRemark());
            return out;
        }).toList();
        var schema = design.schema(RESOURCE);
        var hidden = schema.appearance() == null ? null : schema.appearance().hidden();
        var columns = schema.fields().stream().filter(c -> c.field().active() && "rows.lines".equals(c.field().anchor())
                && (hidden == null || !hidden.contains(c.field().code())))
                .map(column -> new ExcelUtil.DynamicColumn(column.field().name(), selected.stream().<Object>map(row ->
                        PageWorkbook.reportText(column, row.getRowExtensions() == null ? null
                                : row.getRowExtensions().get(column.field().code()))).toList())).toList();
        return new WorkstationPlanExcelVO.Details(rows, columns);
    }

    /** 动态引用只注册当前类型。 */
    @Override
    public Set<PageModule> referenceModules() {
        return Set.of(PageModule.workstationPlan);
    }

    /** 由公共组件按本服务的可读范围取得动态引用，不回传原始来源资料。 */
    @Override
    public List<Long> referenceIds(PageModule module, List<Long> ids) {
        permit(module == PageModule.workstationPlan);
        sources.requireReferenceAccess();
        if (ids.isEmpty()) return List.of();
        var q = scoped();
        sources.restrict(q, null);
        return plans.selectList(q.select(WorkstationPlanEntity::getId).in(WorkstationPlanEntity::getId, ids))
                .stream().map(WorkstationPlanEntity::getId).toList();
    }
}
