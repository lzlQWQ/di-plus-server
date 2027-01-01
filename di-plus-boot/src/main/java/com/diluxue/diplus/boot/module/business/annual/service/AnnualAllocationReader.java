package com.diluxue.diplus.boot.module.business.annual.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import com.diluxue.diplus.boot.module.business.annual.constant.AnnualStatus;
import com.diluxue.diplus.boot.module.business.annual.dao.AnnualPlanDao;
import com.diluxue.diplus.boot.module.business.annual.dao.AnnualAllocationDao;
import com.diluxue.diplus.boot.module.business.annual.domain.dto.query.AnnualAllocationQueryDTO;
import com.diluxue.diplus.boot.module.business.annual.domain.entity.*;
import com.diluxue.diplus.boot.module.business.annual.domain.vo.AnnualAllocationExcelVO;
import com.diluxue.diplus.boot.module.business.annual.domain.vo.AnnualAllocationVO;
import java.util.stream.Collectors;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static com.diluxue.diplus.boot.module.business.annual.service.AnnualAccess.*;

/**
 * 企划分配的分页、明细、引用及导出共用同一投影规则。不以动态列绕过原字段及关联档案的权限。
 * @author DiPlus
 * @since 2026/12/31
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AnnualAllocationReader implements PageRecords.ReferenceSource {
    private static final String RESOURCE = "annualAllocation";
    private final AnnualAllocationDao docs;
    private final AnnualSources sources;
    private final AnnualAccess access;
    private final FieldAccess fields;
    private final PageDesignService design;
    private final AnnualPlanDao plans;
    private final AnnualPlanReader reader;

    /** 下拉项只返回授权主键和名称。 */
    public List<SelectOptionVO> queryOptions(String source, Long parentId, String keyword) {
        permit(parentId == null);
        return sources.batchOptions(source, keyword);
    }

    /** 先限定范围，再处理精确条件及表头。 */
    private LambdaQueryWrapper<AnnualAllocationEntity> filter(AnnualAllocationQueryDTO input) {
        var q = access.batchScope();
        if (input.getStatus() != null) access.view(RESOURCE, "status");
        q.eq(input.getStatus() != null, AnnualAllocationEntity::getStatus, input.getStatus());
        if (input.getPlanId() != null) {
            access.plan(input.getPlanId(), false);
            q.eq(AnnualAllocationEntity::getPlanId, input.getPlanId());
        }
        var keyword = StringUtils.stripToNull(input.getKeyword());
        if (keyword != null) {
            boolean number = fields.canView(RESOURCE, "number"), remark = fields.canView(RESOURCE, "remark");
            permit(number || remark);
            q.and(g -> g.like(number, AnnualAllocationEntity::getNumber, keyword)
                    .or(number && remark).like(remark, AnnualAllocationEntity::getRemark, keyword));
        }
        input.setSortItemList(null);
        var columns = Map.<String, SFunction<AnnualAllocationEntity, ?>>of(
                "number", AnnualAllocationEntity::getNumber,
                "status", AnnualAllocationEntity::getStatus,
                "remark", AnnualAllocationEntity::getRemark,
                "approvedTime", AnnualAllocationEntity::getApprovedTime,
                "createTime", AnnualAllocationEntity::getCreateTime,
                "updateTime", AnnualAllocationEntity::getUpdateTime);
        design.restrict(q, RESOURCE, input.getExtensionFilter());
        return PageUtil.applyHeaders(input, q, columns).orderByDesc(AnnualAllocationEntity::getCreateTime, AnnualAllocationEntity::getId);
    }

    /** 总数、数据和导出始终使用一致条件。 */
    public PageResult<AnnualAllocationVO> queryPage(AnnualAllocationQueryDTO input) {
        var q = filter(input);
        Page<AnnualAllocationEntity> page = docs.selectPage(PageUtil.convert2PageQuery(input), q);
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

    /** 批量填充真实名称，隐藏标识不能单独通过标签返回。 */
    private List<AnnualAllocationVO> project(List<AnnualAllocationEntity> rows) {
        if (rows.isEmpty()) return List.of();
        var ids = rows.stream().map(AnnualAllocationEntity::getPlanId).distinct().toList();
        var numbers = plans.selectList(access.planScope().select(AnnualPlanEntity::getId, AnnualPlanEntity::getNumber)
                .in(AnnualPlanEntity::getId, ids)).stream().collect(Collectors.toMap(AnnualPlanEntity::getId, AnnualPlanEntity::getNumber));
        design.fill(RESOURCE, rows);
        return rows.stream().map(doc -> {
            var out = new LinkedHashMap<String, Object>();
            out.put("id", doc.getId().toString());
            out.put("version", doc.getVersion());
            put(out, "number", doc.getNumber());
            put(out, "status", doc.getStatus());
            put(out, "remark", doc.getRemark());
            put(out, "approvedTime", doc.getApprovedTime());
            put(out, "createTime", doc.getCreateTime());
            put(out, "updateTime", doc.getUpdateTime());
            link(out, "planId", doc.getPlanId(), numbers.get(doc.getPlanId()));
            out.put("extensions", doc.getExtensions());
            return new AnnualAllocationVO(out);
        }).toList();
    }

    /** 读取明细的业务列与扩展值，忽略所有无权访问的原始标签、姓名和价格。 */
    private List<Map<String, Object>> lineMaps(AnnualAllocationEntity doc, List<AnnualAssignmentEntity> selected) {
        design.fillRows(RESOURCE, doc.getId(), "lines", selected, AnnualAssignmentEntity::getId);
        var labels = reader.quotaLabels(doc.getPlanId());
        var staff = sources.staff(selected, false);
        var styles = sources.styles(selected);
        return selected.stream().map(row -> {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("id", row.getId().toString());
            link(out, "quotaId", row.getQuotaId(), labels.get(row.getQuotaId()));
            var user = staff.get(row.getDesignerId());
            if (AnnualSources.sameDesigner(row, user)) link(out, "designerId", user.getId(), user.getRealName());
            if (row.getStyleId() != null) link(out, "styleId", row.getStyleId(), styles.get(row.getStyleId()));
            put(out, "itemName", row.getItemName());
            put(out, "projectName", row.getProjectName());
            put(out, "lineRemark", row.getLineRemark());
            out.put("rowExtensions", row.getRowExtensions());
            return out;
        }).toList();
    }

    /** 历史单据使用当前可见投影，失效引用不回退到历史姓名。 */
    public AnnualAllocationVO queryDetail(Long id) {
        var doc = access.batch(id, access.parent(id, false), false);
        var result = project(List.of(doc)).getFirst();
        if (fields.canView(RESOURCE, "lines")) result.fields().put("lines", lineMaps(doc, access.lines(id, false)));
        return result;
    }

    /** 导出限制一万条并使用同一投影。 */
    public AnnualAllocationExcelVO.Sheet exportRows(AnnualAllocationQueryDTO input) {
        action(RESOURCE, "export");
        var docs = this.docs.selectList(new Page<>(1, 10001, false), filter(input));
        check(!docs.isEmpty() && docs.size() <= 10000, "无可导出记录或超过一万条，请调整筛选条件");
        var rows = project(docs).stream().map(v -> {
            var out = new AnnualAllocationExcelVO();
            var r = v.fields();
            out.setNumber(Objects.toString(r.get("number"), null));
            if (r.get("status") != null) out.setStatus(AnnualStatus.valueOf(r.get("status").toString()).getDesc());
            out.setPlanId(Objects.toString(r.get("planIdLabel"), null));
            out.setRemark(Objects.toString(r.get("remark"), null));
            out.setApprovedTime(Objects.toString(r.get("approvedTime"), null));
            out.setCreateTime(Objects.toString(r.get("createTime"), null));
            out.setUpdateTime(Objects.toString(r.get("updateTime"), null));
            return out;
        }).toList();
        var columns = PageWorkbook.reportColumns(design.schema(RESOURCE)).stream().map(column ->
                new ExcelUtil.DynamicColumn(column.field().name(), docs.stream().<Object>map(row ->
                        PageWorkbook.reportText(column, row.getExtensions() == null ? null
                                : row.getExtensions().get(column.field().code()))).toList())).toList();
        return new AnnualAllocationExcelVO.Sheet(rows, columns);
    }


    /**
     * 只加载企划分配的实际明细。导入预览不占用写锁，保存仍由原提交入口加锁重验。
     * @param id 主档主键
     * @param section 当前行组
     * @param writing 是否预览导入
     * @return 携带当前主档版本、原行键及已授权动态值的记录
     */
    public AnnualAllocationEntity lineDocument(Long id, String section, boolean writing) {
        check("lines".equals(section), "未知明细分组");
        action(RESOURCE, writing ? "import" : "export");
        access.view(RESOURCE, "lines");
        if (writing) {
            action(RESOURCE, "update");
            access.view(RESOURCE, "status");
            access.write(RESOURCE, false, "lines");
        }
        var parent = access.parent(id, false);
        var doc = access.batch(id, parent, false);
        var selected = access.lines(id, false);
        check(!selected.isEmpty() && selected.size() <= 50
                && selected.stream().allMatch(line -> id.equals(line.getAllocationId())), CONFLICT);
        if (writing) {
            access.view(PLAN, "status");
            check(AnnualStatus.DRAFT.equalsValue(doc.getStatus()) && AnnualStatus.APPROVED.equalsValue(parent.getStatus())
                    && parent.getVersion().equals(doc.getPlanVersion())
                    && selected.stream().noneMatch(line -> line.getStyleId() != null), CONFLICT);
            var quotas = access.quotas(parent.getId(), false);
            AnnualAllocationService.capacity(quotas, access.consumed(parent.getId(), id, false), selected);
            var keys = selected.stream().map(AnnualAssignmentEntity::getQuotaId).toList();
            sources.validatePlan(parent, quotas.stream().filter(q -> keys.contains(q.getId())).toList(), false);
            sources.validateStaff(selected, false);
        }
        design.fillRows(RESOURCE, id, "lines", selected, AnnualAssignmentEntity::getId);
        doc.setLines(selected);
        return doc;
    }

    /** 选择一张记录导出所有授权明细，动态值与明细主键顺序严格对应。 */
    public AnnualAllocationExcelVO.Details exportLines(Long id) {
        action(RESOURCE, "export");
        access.view(RESOURCE, "lines");
        var doc = access.batch(id, access.parent(id, false), false);
        var selected = access.lines(id, false);
        check(!selected.isEmpty() && selected.size() <= 500, "请核对明细行数");
        var rows = lineMaps(doc, selected).stream().map(r -> {
            var out = new AnnualAllocationExcelVO.Line();
            if (fields.canView(RESOURCE, "number")) out.setNumber(doc.getNumber());
            out.setQuotaId(Objects.toString(r.get("quotaIdLabel"), null));
            out.setDesignerId(Objects.toString(r.get("designerIdLabel"), null));
            out.setItemName(Objects.toString(r.get("itemName"), null));
            out.setProjectName(Objects.toString(r.get("projectName"), null));
            out.setLineRemark(Objects.toString(r.get("lineRemark"), null));
            out.setStyleId(Objects.toString(r.get("styleIdLabel"), null));
            return out;
        }).toList();
        var schema = design.schema(RESOURCE);
        var hidden = schema.appearance() == null ? null : schema.appearance().hidden();
        var columns = schema.fields().stream().filter(c -> c.field().active() && "rows.lines".equals(c.field().anchor())
                && (hidden == null || !hidden.contains(c.field().code())))
                .map(column -> new ExcelUtil.DynamicColumn(column.field().name(), selected.stream().<Object>map(row ->
                        PageWorkbook.reportText(column, row.getRowExtensions() == null ? null
                                : row.getRowExtensions().get(column.field().code()))).toList())).toList();
        return new AnnualAllocationExcelVO.Details(rows, columns);
    }

    /** 动态引用只注册当前类型。 */
    @Override
    public Set<PageModule> referenceModules() {
        return Set.of(PageModule.annualAllocation);
    }

    /** 由公共组件按本服务的可读范围取得动态引用，不回传原始来源资料。 */
    @Override
    public List<Long> referenceIds(PageModule module, List<Long> ids) {
        permit(module == PageModule.annualAllocation);
        var q = access.batchScope();
        if (ids.isEmpty()) return List.of();
        return docs.selectList(q.select(AnnualAllocationEntity::getId).in(AnnualAllocationEntity::getId, ids))
                .stream().map(AnnualAllocationEntity::getId).toList();
    }
}
