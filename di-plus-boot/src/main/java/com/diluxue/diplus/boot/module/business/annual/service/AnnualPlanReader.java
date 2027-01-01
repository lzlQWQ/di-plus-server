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
import com.diluxue.diplus.boot.module.business.annual.domain.dto.query.AnnualPlanQueryDTO;
import com.diluxue.diplus.boot.module.business.annual.domain.entity.*;
import com.diluxue.diplus.boot.module.business.annual.domain.vo.AnnualPlanExcelVO;
import com.diluxue.diplus.boot.module.business.annual.domain.vo.AnnualPlanVO;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static com.diluxue.diplus.boot.module.business.annual.service.AnnualAccess.*;

/**
 * 年度企划的分页、明细、引用及导出共用同一投影规则。不以动态列绕过原字段及关联档案的权限。
 * @author DiPlus
 * @since 2026/12/31
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AnnualPlanReader implements PageRecords.ReferenceSource {
    private static final String RESOURCE = "annualPlan";
    private final AnnualPlanDao docs;
    private final AnnualSources sources;
    private final AnnualAccess access;
    private final FieldAccess fields;
    private final PageDesignService design;

    /** 下拉项只返回授权主键和名称。 */
    public List<SelectOptionVO> queryOptions(String source, Long parentId, String keyword) {
        return sources.planOptions(source, parentId, keyword);
    }

    /** 先限定范围，再处理精确条件及表头。 */
    private LambdaQueryWrapper<AnnualPlanEntity> filter(AnnualPlanQueryDTO input) {
        var q = access.planScope();
        if (input.getStatus() != null) access.view(RESOURCE, "status");
        q.eq(input.getStatus() != null, AnnualPlanEntity::getStatus, input.getStatus());
        if (input.getProductYear() != null) {
            access.view(RESOURCE, "productYear");
            q.eq(AnnualPlanEntity::getProductYear, input.getProductYear());
        }
        var keyword = StringUtils.stripToNull(input.getKeyword());
        if (keyword != null) {
            boolean number = fields.canView(RESOURCE, "number"), remark = fields.canView(RESOURCE, "remark");
            boolean name = fields.canView(RESOURCE, "name");
            permit(number || remark || name);
            q.and(g -> g.like(number, AnnualPlanEntity::getNumber, keyword)
                    .or(number && name).like(name, AnnualPlanEntity::getName, keyword)
                    .or((number || name) && remark).like(remark, AnnualPlanEntity::getRemark, keyword));
        }
        input.setSortItemList(null);
        var columns = Map.<String, SFunction<AnnualPlanEntity, ?>>of(
                "number", AnnualPlanEntity::getNumber,
                "status", AnnualPlanEntity::getStatus,
                "remark", AnnualPlanEntity::getRemark,
                "approvedTime", AnnualPlanEntity::getApprovedTime,
                "createTime", AnnualPlanEntity::getCreateTime,
                "updateTime", AnnualPlanEntity::getUpdateTime,
                "name", AnnualPlanEntity::getName,
                "productYear", AnnualPlanEntity::getProductYear,
                "brand", AnnualPlanEntity::getBrand);
        design.restrict(q, RESOURCE, input.getExtensionFilter());
        return PageUtil.applyHeaders(input, q, columns).orderByDesc(AnnualPlanEntity::getCreateTime, AnnualPlanEntity::getId);
    }

    /** 总数、数据和导出始终使用一致条件。 */
    public PageResult<AnnualPlanVO> queryPage(AnnualPlanQueryDTO input) {
        var q = filter(input);
        Page<AnnualPlanEntity> page = docs.selectPage(PageUtil.convert2PageQuery(input), q);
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
    private List<AnnualPlanVO> project(List<AnnualPlanEntity> rows) {
        if (rows.isEmpty()) return List.of();
        var options = sources.dictionaries(false);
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
            put(out, "name", doc.getName());
            put(out, "productYear", doc.getProductYear());
            put(out, "brand", doc.getBrand());
            link(out, "seasonId", doc.getSeasonId(), AnnualSources.label(options, "seasonId", doc.getSeasonId()));
            out.put("extensions", doc.getExtensions());
            return new AnnualPlanVO(out);
        }).toList();
    }

    /** 来源额度按顺序和有效标签展示，绝不把内部分类主键拼成显示文本。 */
    Map<Long, String> quotaLabels(Long planId) {
        if (!access.can(PLAN, "lines") || !access.can(PLAN, "seriesId")
                || !access.can(PLAN, "middleId") || !access.can(PLAN, "categoryId")) return Map.of();
        var rows = access.quotas(planId, false);
        var options = sources.dictionaries(false);
        var cats = sources.categories(rows, false);
        var labels = new HashMap<Long, String>();
        for (var row : rows) {
            var series = AnnualSources.label(options, "seriesId", row.getSeriesId());
            var middle = cats.get(row.getMiddleId());
            var category = cats.get(row.getCategoryId());
            if (series != null && category != null && middle != null) {
                labels.put(row.getId(), row.getSeq() + " · " + series + " / " + middle.getName() + " / " + category.getName());
            }
        }
        return labels;
    }

    /** 读取明细的业务列与扩展值，忽略所有无权访问的原始标签、姓名和价格。 */
    private List<Map<String, Object>> lineMaps(AnnualPlanEntity doc, List<AnnualQuotaEntity> selected) {
        design.fillRows(RESOURCE, doc.getId(), "lines", selected, AnnualQuotaEntity::getId);
        var options = sources.dictionaries(false);
        var cats = sources.categories(selected, false);
        var counts = access.consumed(doc.getId(), null, true);
        return selected.stream().map(row -> {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("id", row.getId().toString());
            for (String key : List.of("seriesId", "genderId", "waveId")) {
                Long id = "seriesId".equals(key) ? row.getSeriesId() : "genderId".equals(key) ? row.getGenderId() : row.getWaveId();
                link(out, key, id, AnnualSources.label(options, key, id));
            }
            var middle = cats.get(row.getMiddleId());
            var category = cats.get(row.getCategoryId());
            if (middle != null) link(out, "middleId", middle.getId(), middle.getName());
            if (category != null) link(out, "categoryId", category.getId(), category.getName());
            if (counts != null && access.can(RESOURCE, "allocated") && access.can(RESOURCE, "remaining")) {
                int used = Math.toIntExact(counts.getOrDefault(row.getId(), 0L));
                put(out, "allocated", used);
                put(out, "remaining", row.getQuantity() - used);
            }
            put(out, "quantity", row.getQuantity());
            put(out, "listingMonth", row.getListingMonth());
            put(out, "theme", row.getTheme());
            put(out, "tagPrice", row.getTagPrice());
            put(out, "targetCost", row.getTargetCost());
            put(out, "lineRemark", row.getLineRemark());
            out.put("rowExtensions", row.getRowExtensions());
            return out;
        }).toList();
    }

    /** 历史单据使用当前可见投影，失效引用不回退到历史姓名。 */
    public AnnualPlanVO queryDetail(Long id) {
        var doc = access.plan(id, false);
        var result = project(List.of(doc)).getFirst();
        if (fields.canView(RESOURCE, "lines")) result.fields().put("lines", lineMaps(doc, access.quotas(id, false)));
        return result;
    }

    /** 导出限制一万条并使用同一投影。 */
    public AnnualPlanExcelVO.Sheet exportRows(AnnualPlanQueryDTO input) {
        action(RESOURCE, "export");
        var docs = this.docs.selectList(new Page<>(1, 10001, false), filter(input));
        check(!docs.isEmpty() && docs.size() <= 10000, "无可导出记录或超过一万条，请调整筛选条件");
        var rows = project(docs).stream().map(v -> {
            var out = new AnnualPlanExcelVO();
            var r = v.fields();
            out.setNumber(Objects.toString(r.get("number"), null));
            if (r.get("status") != null) out.setStatus(AnnualStatus.valueOf(r.get("status").toString()).getDesc());
            out.setName(Objects.toString(r.get("name"), null));
            out.setProductYear(Objects.toString(r.get("productYear"), null));
            out.setSeasonId(Objects.toString(r.get("seasonIdLabel"), null));
            out.setBrand(Objects.toString(r.get("brand"), null));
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
        return new AnnualPlanExcelVO.Sheet(rows, columns);
    }


    /**
     * 只加载年度企划的实际明细。导入预览不占用写锁，保存仍由原提交入口加锁重验。
     * @param id 主档主键
     * @param section 当前行组
     * @param writing 是否预览导入
     * @return 携带当前主档版本、原行键及已授权动态值的记录
     */
    public AnnualPlanEntity lineDocument(Long id, String section, boolean writing) {
        check("lines".equals(section), "未知明细分组");
        action(RESOURCE, writing ? "import" : "export");
        access.view(RESOURCE, "lines");
        if (writing) {
            action(RESOURCE, "update");
            access.view(RESOURCE, "status");
            access.write(RESOURCE, false, "lines");
        }
        var doc = access.plan(id, false);
        check(!writing || AnnualStatus.DRAFT.equalsValue(doc.getStatus()), CONFLICT);
        var selected = access.quotas(id, false);
        check(!selected.isEmpty() && selected.size() <= 500
                && selected.stream().allMatch(line -> id.equals(line.getPlanId())), CONFLICT);
        if (writing) sources.validatePlan(doc, selected, false);
        design.fillRows(RESOURCE, id, "lines", selected, AnnualQuotaEntity::getId);
        doc.setLines(selected);
        return doc;
    }

    /** 选择一张记录导出所有授权明细，动态值与明细主键顺序严格对应。 */
    public AnnualPlanExcelVO.Details exportLines(Long id) {
        action(RESOURCE, "export");
        access.view(RESOURCE, "lines");
        var doc = access.plan(id, false);
        var selected = access.quotas(id, false);
        check(!selected.isEmpty() && selected.size() <= 500, "请核对明细行数");
        var rows = lineMaps(doc, selected).stream().map(r -> {
            var out = new AnnualPlanExcelVO.Line();
            if (fields.canView(RESOURCE, "number")) out.setNumber(doc.getNumber());
            out.setSeriesId(Objects.toString(r.get("seriesIdLabel"), null));
            out.setMiddleId(Objects.toString(r.get("middleIdLabel"), null));
            out.setCategoryId(Objects.toString(r.get("categoryIdLabel"), null));
            out.setQuantity(Objects.toString(r.get("quantity"), null));
            out.setGenderId(Objects.toString(r.get("genderIdLabel"), null));
            out.setWaveId(Objects.toString(r.get("waveIdLabel"), null));
            out.setListingMonth(Objects.toString(r.get("listingMonth"), null));
            out.setTheme(Objects.toString(r.get("theme"), null));
            out.setTagPrice(Objects.toString(r.get("tagPrice"), null));
            out.setTargetCost(Objects.toString(r.get("targetCost"), null));
            out.setLineRemark(Objects.toString(r.get("lineRemark"), null));
            out.setAllocated(Objects.toString(r.get("allocated"), null));
            out.setRemaining(Objects.toString(r.get("remaining"), null));
            return out;
        }).toList();
        var schema = design.schema(RESOURCE);
        var hidden = schema.appearance() == null ? null : schema.appearance().hidden();
        var columns = schema.fields().stream().filter(c -> c.field().active() && "rows.lines".equals(c.field().anchor())
                && (hidden == null || !hidden.contains(c.field().code())))
                .map(column -> new ExcelUtil.DynamicColumn(column.field().name(), selected.stream().<Object>map(row ->
                        PageWorkbook.reportText(column, row.getRowExtensions() == null ? null
                                : row.getRowExtensions().get(column.field().code()))).toList())).toList();
        return new AnnualPlanExcelVO.Details(rows, columns);
    }

    /** 动态引用只注册当前类型。 */
    @Override
    public Set<PageModule> referenceModules() {
        return Set.of(PageModule.annualPlan);
    }

    /** 由公共组件按本服务的可读范围取得动态引用，不回传原始来源资料。 */
    @Override
    public List<Long> referenceIds(PageModule module, List<Long> ids) {
        permit(module == PageModule.annualPlan);
        var q = access.planScope();
        if (ids.isEmpty()) return List.of();
        return docs.selectList(q.select(AnnualPlanEntity::getId).in(AnnualPlanEntity::getId, ids))
                .stream().map(AnnualPlanEntity::getId).toList();
    }
}
