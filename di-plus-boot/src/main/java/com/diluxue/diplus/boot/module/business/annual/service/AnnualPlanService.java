package com.diluxue.diplus.boot.module.business.annual.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.annual.constant.AnnualStatus;
import com.diluxue.diplus.boot.module.business.annual.dao.AnnualPlanDao;
import com.diluxue.diplus.boot.module.business.annual.dao.AnnualQuotaDao;
import com.diluxue.diplus.boot.module.business.annual.domain.dto.AnnualPlanUpdateDTO;
import com.diluxue.diplus.boot.module.business.annual.domain.entity.*;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import static com.diluxue.diplus.boot.module.business.annual.service.AnnualAccess.*;
import static com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum.ANNUAL_PLAN;

/**
 * 年度企划保存、审批和占用保护。主单及行扩展与实际档案在同一事务内变更。
 * @author DiPlus
 * @since 2026/12/31
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
public class AnnualPlanService {
    private static final String RESOURCE = "annualPlan";
    /** 开放应用保存已确认的企划工作簿时须再次核准本单预览路径及其字段范围。 */
    private static final String ROW_IMPORT_ROUTE = "POST /openapi/annual/plan/{id}/row-fields/import";
    private final AnnualAccess access;
    private final AnnualSources sources;
    private final AnnualPlanDao docs;
    private final AnnualQuotaDao lines;
    private final DataScopeOperations scopes;
    private final BizNoUtil numbers;
    private final PageDesignService design;

    /** 保存草稿。主键只由本次服务生成。 */
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.ANNUAL_PLAN_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新增年度企划")
    public String create(AnnualPlanUpdateDTO input) {
        return save(input, true);
    }

    /** 原归属不可修改，用户只提交本次明确修改的列。 */
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.ANNUAL_PLAN_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "修改年度企划")
    public String update(AnnualPlanUpdateDTO input) {
        return save(input, false);
    }

    /** 版本和状态必须精确匹配，不能依赖前端按钮控制。 */
    private static void current(AnnualPlanEntity doc, Integer version, AnnualStatus state) {
        check(version != null && version.equals(doc.getVersion()) && state.equalsValue(doc.getStatus()), CONFLICT);
    }

    /** 只接受可编辑列。原行缺席必须由删除清单解释，不能以全量覆盖清空受限字段。 */
    private AnnualQuotaEntity merge(AnnualPlanUpdateDTO.Line input, AnnualQuotaEntity old, boolean create, int seq) {
        var row = old == null ? new AnnualQuotaEntity() : BeanUtil.copy(old, AnnualQuotaEntity.class);
        if (old == null) row.setVersion(0);
        row.setSeq(seq);

        var clear = input.getClearKeys() == null ? Set.<String>of() : new HashSet<>(input.getClearKeys());
        check(input.getClearKeys() == null || clear.size() == input.getClearKeys().size(), CONFLICT);
        if (input.getSeriesId() != null) {
            access.write(RESOURCE, create, "seriesId");
            row.setSeriesId(input.getSeriesId());
            row.setSeriesValue(null);
            row.setSeriesLabel(null);
        }
        if (input.getMiddleId() != null) {
            access.write(RESOURCE, create, "middleId");
            row.setMiddleId(input.getMiddleId());
            row.setMiddleVersion(null);
        }
        if (input.getCategoryId() != null) {
            access.write(RESOURCE, create, "categoryId");
            row.setCategoryId(input.getCategoryId());
            row.setCategoryVersion(null);
        }
        if (input.getQuantity() != null) {
            access.write(RESOURCE, create, "quantity");
            row.setQuantity(input.getQuantity());
        }
        if (clear.contains("genderId")) {
            access.write(RESOURCE, create, "genderId");
            check(input.getGenderId() == null && old != null, "清空和填写不能同时提交");
            row.setGenderId(null);
        }
        if (input.getGenderId() != null) {
            access.write(RESOURCE, create, "genderId");
            row.setGenderId(input.getGenderId());
        }
        if (clear.contains("waveId")) {
            access.write(RESOURCE, create, "waveId");
            check(input.getWaveId() == null && old != null, "清空和填写不能同时提交");
            row.setWaveId(null);
        }
        if (input.getWaveId() != null) {
            access.write(RESOURCE, create, "waveId");
            row.setWaveId(input.getWaveId());
        }
        if (clear.contains("listingMonth")) {
            access.write(RESOURCE, create, "listingMonth");
            check(input.getListingMonth() == null && old != null, "清空和填写不能同时提交");
            row.setListingMonth(null);
        }
        if (input.getListingMonth() != null) {
            access.write(RESOURCE, create, "listingMonth");
            row.setListingMonth(input.getListingMonth());
        }
        if (input.getTheme() != null) {
            access.write(RESOURCE, create, "theme");
            row.setTheme(StringUtils.stripToNull(input.getTheme()));
        }
        if (clear.contains("tagPrice")) {
            access.write(RESOURCE, create, "tagPrice");
            check(input.getTagPrice() == null && old != null, "清空和填写不能同时提交");
            row.setTagPrice(null);
        }
        if (input.getTagPrice() != null) {
            access.write(RESOURCE, create, "tagPrice");
            row.setTagPrice(input.getTagPrice());
        }
        if (clear.contains("targetCost")) {
            access.write(RESOURCE, create, "targetCost");
            check(input.getTargetCost() == null && old != null, "清空和填写不能同时提交");
            row.setTargetCost(null);
        }
        if (input.getTargetCost() != null) {
            access.write(RESOURCE, create, "targetCost");
            row.setTargetCost(input.getTargetCost());
        }
        if (input.getLineRemark() != null) {
            access.write(RESOURCE, create, "lineRemark");
            row.setLineRemark(StringUtils.stripToNull(input.getLineRemark()));
        }
        row.setRowExtensions(input.getRowExtensions());
        return row;
    }

    /** 删除会同时清除对应行所有业务内容，须逐列验证已填写字段的修改权。 */
    private void removable(AnnualQuotaEntity row) {
        if (row.getSeriesId() != null) access.write(RESOURCE, false, "seriesId");
        if (row.getMiddleId() != null) access.write(RESOURCE, false, "middleId");
        if (row.getCategoryId() != null) access.write(RESOURCE, false, "categoryId");
        if (row.getQuantity() != null) access.write(RESOURCE, false, "quantity");
        if (row.getGenderId() != null) access.write(RESOURCE, false, "genderId");
        if (row.getWaveId() != null) access.write(RESOURCE, false, "waveId");
        if (row.getListingMonth() != null) access.write(RESOURCE, false, "listingMonth");
        if (row.getTheme() != null) access.write(RESOURCE, false, "theme");
        if (row.getTagPrice() != null) access.write(RESOURCE, false, "tagPrice");
        if (row.getTargetCost() != null) access.write(RESOURCE, false, "targetCost");
        if (row.getLineRemark() != null) access.write(RESOURCE, false, "lineRemark");
    }

    /** 检查建档归属并锁定原单，主档及子行使用同一个版本边界。 */
    private String save(AnnualPlanUpdateDTO input, boolean create) {
        action(RESOURCE, create ? "add" : "update");
        access.view(RESOURCE, "status");
        check(!create || input.getId() == null && input.getVersion() == null, CONFLICT);
        var doc = create ? new AnnualPlanEntity() : access.plan(input.getId(), true);
        if (!create) check(!access.used(doc.getId()), "已有分配，请先核对分配状态");
        if (create) {
            doc.setDepartmentId(access.department(ANNUAL_PLAN));
            doc.setStatus(AnnualStatus.DRAFT.name());
            doc.setVersion(0);
        } else current(doc, input.getVersion(), AnnualStatus.DRAFT);
        // 工作簿只预览已保存的明细。新建、纯手工编辑和原单的业务版本校验沿用原规则。
        if (input.getRowImportRevision() != null) {
            // 至少有一个明确的旧行补丁才允许提交导入标记，清空也属于明细变化。
            check(!create && input.getLines() != null && input.getLines().stream().anyMatch(line ->
                    line != null && line.getId() != null && line.getRowExtensions() != null
                            && !line.getRowExtensions().isEmpty()), "请核对工作簿导入的明细");
            // 填稿后可能已撤销导入权限。再核本人的操作权，行归属与逐列权限仍由原单校验。
            action(RESOURCE, "import");
            // 应用在预览后可能被单独撤销此路径，不能仅凭账号操作权继续保存。
            RequestUtil.requireOpenRoute(ROW_IMPORT_ROUTE);
            // 与原单同事务持有已发布页面的共享锁，防止最后一次预览到保存之间换版。
            design.verifyRevision(RESOURCE, input.getRowImportRevision());
        }
        var old = create ? List.<AnnualQuotaEntity>of() : access.quotas(doc.getId(), true);
        sources.priorCategories(old);
        var original = create ? null : BeanUtil.copy(doc, AnnualPlanEntity.class);
        if (original != null) original.setLines(old);
        if (input.getName() != null) {
            access.write(RESOURCE, create, "name");
            doc.setName(StringUtils.stripToNull(input.getName()));
        }
        if (input.getProductYear() != null) {
            access.write(RESOURCE, create, "productYear");
            doc.setProductYear(input.getProductYear());
        }
        if (input.getSeasonId() != null) {
            access.write(RESOURCE, create, "seasonId");
            doc.setSeasonId(input.getSeasonId());
            doc.setSeasonLabel(null);
            doc.setSeasonValue(null);
        }
        if (input.getBrand() != null) {
            access.write(RESOURCE, create, "brand");
            doc.setBrand(StringUtils.stripToNull(input.getBrand()));
        }
        if (input.getRemark() != null) {
            access.write(RESOURCE, create, "remark");
            doc.setRemark(StringUtils.stripToNull(input.getRemark()));
        }
        Set<Long> removed = Set.of();
        if (input.getLines() != null) {
            access.write(RESOURCE, create, "lines");
            var known = old.stream().collect(Collectors.toMap(AnnualQuotaEntity::getId, row -> row));
            removed = AnnualAccess.removed(known.keySet(), input.getLines().stream().map(AnnualPlanUpdateDTO.Line::getId).toList(),
                    input.getRemovedIds());
            for (Long id : removed) removable(known.get(id));
            var rows = new ArrayList<AnnualQuotaEntity>();
            for (var row : input.getLines()) rows.add(merge(row, known.get(row.getId()), create, rows.size() + 1));
            doc.setLines(rows);
        } else {
            check(!create && input.getRemovedIds() == null, "请填写完整的明细");
            doc.setLines(old);
        }
        check(!doc.getLines().isEmpty() && doc.getLines().size() <= 500, "每张单据需有一至五百行明细");
        sources.validatePlan(doc, doc.getLines());
        design.validateRequired(RESOURCE, doc, original);
        RequestUtil.verifyCurrentSession();
        if (create) {
            doc.setNumber(numbers.generateOrderNo(BizOrderTypeEnum.ANNUAL_PLAN));
            check(docs.insert(doc) == 1, CONFLICT);
        } else persist(doc, AnnualStatus.DRAFT);
        if (input.getLines() != null) saveLines(doc, removed, create);
        design.save(RESOURCE, doc.getId(), input.getExtensions(), create);
        log.info("年度企划保存完成，主键 {}", doc.getId());
        return doc.getId().toString();
    }

    /** 明细行与扩展主键按顺序一一对应。只有已锁原单、原行及版本均匹配时才允许修改。 */
    private void saveLines(AnnualPlanEntity doc, Set<Long> removed, boolean create) {
        var rows = doc.getLines();
        var oldKeys = rows.stream().map(AnnualQuotaEntity::getId).toList();
        if (!removed.isEmpty()) {
            check(lines.delete(Wrappers.lambdaQuery(AnnualQuotaEntity.class)
                    .eq(AnnualQuotaEntity::getPlanId, doc.getId()).in(AnnualQuotaEntity::getId, removed)) == removed.size(), CONFLICT);
        }
        for (var row : rows) {
            row.setPlanId(doc.getId());
            if (row.getId() == null) check(lines.insert(row) == 1, CONFLICT);
            else check(lines.updateById(row) == 1, CONFLICT);
        }
        design.saveRows(RESOURCE, doc.getId(), "lines", rows, oldKeys, rows.stream().map(AnnualQuotaEntity::getId).toList(), create);
    }

    /** 更新范围、版本及前置状态一起核实，包括可清空字段。 */
    private void persist(AnnualPlanEntity doc, AnnualStatus old) {
        var where = Wrappers.lambdaUpdate(AnnualPlanEntity.class)
                .eq(AnnualPlanEntity::getId, doc.getId())
                .eq(AnnualPlanEntity::getVersion, doc.getVersion())
                .eq(AnnualPlanEntity::getStatus, old.name())
                .set(AnnualPlanEntity::getStatus, doc.getStatus())
                .set(AnnualPlanEntity::getApprovedTime, doc.getApprovedTime())
                .set(AnnualPlanEntity::getName, doc.getName())
                .set(AnnualPlanEntity::getProductYear, doc.getProductYear())
                .set(AnnualPlanEntity::getSeasonId, doc.getSeasonId())
                .set(AnnualPlanEntity::getBrand, doc.getBrand())
                .set(AnnualPlanEntity::getRemark, doc.getRemark())
                .set(AnnualPlanEntity::getSeasonLabel, doc.getSeasonLabel())
                .set(AnnualPlanEntity::getSeasonValue, doc.getSeasonValue())
                .set(AnnualPlanEntity::getVersion, doc.getVersion() + 1);
        RequestUtil.verifyCurrentSession();
        check(docs.update(new AnnualPlanEntity(), scopes.update(where, ANNUAL_PLAN,
                AnnualPlanEntity::getDepartmentId, AnnualPlanEntity::getCreateBy)) == 1, CONFLICT);
    }

    /** 审核必须再验上游及人员。退出只释放未生成、未占用的原单，保留历史。 */
    private void transition(AnnualPlanUpdateDTO.Action input, AnnualStatus old, AnnualStatus next) {
        access.view(RESOURCE, "status");
        boolean approving = next == AnnualStatus.APPROVED;
        var doc = access.plan(input.id(), true);
        current(doc, input.version(), old);
        check(!access.used(doc.getId()), "已有分配批次，请先核对分配状态");
        if (approving) sources.validatePlan(doc, access.quotas(doc.getId(), true));
        doc.setApprovedTime(approving ? DateUtil.now() : null);
        doc.setStatus(next.name());
        persist(doc, old);
        log.info("年度企划状态变更，主键 {}，目标状态 {}", doc.getId(), next.name());
    }

    /** 仅草稿可审核，审批权不能替代来源资料查看权。 */
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.ANNUAL_PLAN_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "审核年度企划")
    public void approve(AnnualPlanUpdateDTO.Action input) {
        action(RESOURCE, "approve");
        transition(input, AnnualStatus.DRAFT, AnnualStatus.APPROVED);
    }

    /** 撤审恢复草稿，保留原记录和版本轨迹。 */
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.ANNUAL_PLAN_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "撤审年度企划")
    public void unapprove(AnnualPlanUpdateDTO.Action input) {
        action(RESOURCE, "unapprove");
        transition(input, AnnualStatus.APPROVED, AnnualStatus.DRAFT);
    }

    /** 仅草稿可作废。保留历史来源关系。 */
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.ANNUAL_PLAN_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "作废年度企划")
    public void cancel(AnnualPlanUpdateDTO.Action input) {
        action(RESOURCE, "void");
        transition(input, AnnualStatus.DRAFT, AnnualStatus.VOID);
    }
}
