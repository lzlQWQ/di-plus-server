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
import com.diluxue.diplus.boot.module.business.annual.dao.AnnualAllocationDao;
import com.diluxue.diplus.boot.module.business.annual.dao.AnnualAssignmentDao;
import com.diluxue.diplus.boot.module.business.annual.domain.dto.AnnualAllocationUpdateDTO;
import com.diluxue.diplus.boot.module.business.annual.domain.entity.*;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemService;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import static com.diluxue.diplus.boot.module.business.annual.service.AnnualAccess.*;
import static com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum.ANNUAL_ALLOCATION;

/**
 * 企划分配保存、审批和占用保护。主单及行扩展与实际档案在同一事务内变更。
 * @author DiPlus
 * @since 2026/12/31
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
public class AnnualAllocationService {
    private static final String RESOURCE = "annualAllocation";
    /** 分配工作簿有自己的应用授权，不能沿用上游企划的明细导入权限。 */
    private static final String ROW_IMPORT_ROUTE = "POST /openapi/annual/allocation/{id}/row-fields/import";
    private final AnnualAccess access;
    private final AnnualSources sources;
    private final AnnualAllocationDao docs;
    private final AnnualAssignmentDao lines;
    private final DataScopeOperations scopes;
    private final BizNoUtil numbers;
    private final PageDesignService design;
    private final ProductItemService products;

    /** 保存草稿。主键只由本次服务生成。 */
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.ANNUAL_ALLOCATION_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新增企划分配")
    public String create(AnnualAllocationUpdateDTO input) {
        return save(input, true);
    }

    /** 原归属不可修改，用户只提交本次明确修改的列。 */
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.ANNUAL_ALLOCATION_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "修改企划分配")
    public String update(AnnualAllocationUpdateDTO input) {
        return save(input, false);
    }

    /** 版本和状态必须精确匹配，不能依赖前端按钮控制。 */
    private static void current(AnnualAllocationEntity doc, Integer version, AnnualStatus state) {
        check(version != null && version.equals(doc.getVersion()) && state.equalsValue(doc.getStatus()), CONFLICT);
    }

    /** 父企划的审核版本不可在分配单中被覆盖。 */
    private static void parent(AnnualPlanEntity plan, Integer version) {
        check(AnnualStatus.APPROVED.equalsValue(plan.getStatus()) && plan.getVersion().equals(version), CONFLICT);
    }

    /** 批量处理前检查所有历史名额。无权查看的人员行不能用漏传或删除清单移除。 */
    private void previous(List<AnnualAssignmentEntity> old) {
        if (old.isEmpty()) return;
        var staff = sources.staff(old, true);
        for (var row : old) {
            check(row.getStyleId() == null, "已生成设计款的分配不可重写");
            permit(staff.containsKey(row.getDesignerId()) || Boolean.TRUE.equals(RequestUtil.getRequestUser().getAdministratorFlag()));
        }
    }

    /** 每条分配只负责一个款式。可分批保存，草稿与已审批次均占名额。 */
    static void capacity(List<AnnualQuotaEntity> quotas, Map<Long, Long> previous, List<AnnualAssignmentEntity> rows) {
        var available = quotas.stream().collect(Collectors.toMap(AnnualQuotaEntity::getId, AnnualQuotaEntity::getQuantity));
        var count = new HashMap<>(previous);
        for (var row : rows) {
            var key = row.getQuotaId();
            check(key != null && available.containsKey(key) && count.merge(key, 1L, Long::sum) <= available.get(key),
                    "额度行不可用或本次分配超过剩余款数，请刷新企划");
            check(row.getDesignerId() != null && StringUtils.isNotBlank(row.getItemName()), "请填写每一行的设计师和企划款名");
        }
    }

    /** 审核和生成前均按真实批次重新计算额度，禁止信任页面汇总。 */
    private List<AnnualQuotaEntity> validate(AnnualPlanEntity plan, AnnualAllocationEntity doc, List<AnnualAssignmentEntity> rows) {
        parent(plan, doc.getPlanVersion());
        var quotas = access.quotas(plan.getId(), true);
        capacity(quotas, access.consumed(plan.getId(), doc.getId(), false), rows);
        var selected = rows.stream().map(AnnualAssignmentEntity::getQuotaId).collect(Collectors.toSet());
        sources.validatePlan(plan, quotas.stream().filter(q -> selected.contains(q.getId())).toList());
        sources.validateStaff(rows);
        return quotas;
    }

    /** 只接受可编辑列。原行缺席必须由删除清单解释，不能以全量覆盖清空受限字段。 */
    private AnnualAssignmentEntity merge(AnnualAllocationUpdateDTO.Line input, AnnualAssignmentEntity old, boolean create, int seq) {
        var row = old == null ? new AnnualAssignmentEntity() : BeanUtil.copy(old, AnnualAssignmentEntity.class);
        if (old == null) row.setVersion(0);
        row.setSeq(seq);
        if (input.getQuotaId() != null) {
            access.write(RESOURCE, create, "quotaId");
            row.setQuotaId(input.getQuotaId());
        }
        if (input.getDesignerId() != null) {
            access.write(RESOURCE, create, "designerId");
            row.setDesignerId(input.getDesignerId());
            row.setDesignerDepartmentId(null);
            row.setDesignerName(null);
        }
        if (input.getItemName() != null) {
            access.write(RESOURCE, create, "itemName");
            row.setItemName(StringUtils.stripToNull(input.getItemName()));
        }
        if (input.getProjectName() != null) {
            access.write(RESOURCE, create, "projectName");
            row.setProjectName(StringUtils.stripToNull(input.getProjectName()));
        }
        if (input.getLineRemark() != null) {
            access.write(RESOURCE, create, "lineRemark");
            row.setLineRemark(StringUtils.stripToNull(input.getLineRemark()));
        }
        row.setRowExtensions(input.getRowExtensions());
        return row;
    }

    /** 删除会同时清除对应行所有业务内容，须逐列验证已填写字段的修改权。 */
    private void removable(AnnualAssignmentEntity row) {
        if (row.getQuotaId() != null) access.write(RESOURCE, false, "quotaId");
        if (row.getDesignerId() != null) access.write(RESOURCE, false, "designerId");
        if (row.getItemName() != null) access.write(RESOURCE, false, "itemName");
        if (row.getProjectName() != null) access.write(RESOURCE, false, "projectName");
        if (row.getLineRemark() != null) access.write(RESOURCE, false, "lineRemark");
    }

    /** 检查建档归属并锁定原单，主档及子行使用同一个版本边界。 */
    private String save(AnnualAllocationUpdateDTO input, boolean create) {
        action(RESOURCE, create ? "add" : "update");
        access.view(RESOURCE, "status");
        check(!create || input.getId() == null && input.getVersion() == null, CONFLICT);
        access.view(PLAN, "status", "number");
        access.view(BATCH, "planId");
        var plan = create ? access.plan(input.getPlanId(), true) : access.parent(input.getId(), true);
        var doc = create ? new AnnualAllocationEntity() : access.batch(input.getId(), plan, true);
        if (create) {
            access.write(RESOURCE, true, "planId");
            parent(plan, input.getPlanVersion());
            doc.setPlanId(plan.getId());
            doc.setPlanVersion(plan.getVersion());
        } else check(input.getPlanId() == null && input.getPlanVersion() == null, "不能更换原企划");
        if (create) {
            doc.setDepartmentId(access.department(ANNUAL_ALLOCATION));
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
            // 继续沿用原单和来源范围，叠加分配工作簿路径及其字段限制。
            RequestUtil.requireOpenRoute(ROW_IMPORT_ROUTE);
            // 与原单同事务持有已发布页面的共享锁，防止最后一次预览到保存之间换版。
            design.verifyRevision(RESOURCE, input.getRowImportRevision());
        }
        var old = create ? List.<AnnualAssignmentEntity>of() : access.lines(doc.getId(), true);
        var original = create ? null : BeanUtil.copy(doc, AnnualAllocationEntity.class);
        if (original != null) original.setLines(old);
        previous(old);
        if (input.getRemark() != null) {
            access.write(RESOURCE, create, "remark");
            doc.setRemark(StringUtils.stripToNull(input.getRemark()));
        }
        Set<Long> removed = Set.of();
        if (input.getLines() != null) {
            access.write(RESOURCE, create, "lines");
            var known = old.stream().collect(Collectors.toMap(AnnualAssignmentEntity::getId, row -> row));
            removed = AnnualAccess.removed(known.keySet(), input.getLines().stream().map(AnnualAllocationUpdateDTO.Line::getId).toList(),
                    input.getRemovedIds());
            for (Long id : removed) removable(known.get(id));
            var rows = new ArrayList<AnnualAssignmentEntity>();
            for (var row : input.getLines()) rows.add(merge(row, known.get(row.getId()), create, rows.size() + 1));
            doc.setLines(rows);
        } else {
            check(!create && input.getRemovedIds() == null, "请填写完整的明细");
            doc.setLines(old);
        }
        check(!doc.getLines().isEmpty() && doc.getLines().size() <= 50, "每批分配一至五十个名额，更多名额请另建分配批次");
        validate(plan, doc, doc.getLines());
        design.validateRequired(RESOURCE, doc, original);
        RequestUtil.verifyCurrentSession();
        if (create) {
            doc.setNumber(numbers.generateOrderNo(BizOrderTypeEnum.ANNUAL_ALLOCATION));
            check(docs.insert(doc) == 1, CONFLICT);
        } else persist(doc, AnnualStatus.DRAFT);
        if (input.getLines() != null) saveLines(doc, removed, create);
        design.save(RESOURCE, doc.getId(), input.getExtensions(), create);
        log.info("企划分配保存完成，主键 {}", doc.getId());
        return doc.getId().toString();
    }

    /** 明细行与扩展主键按顺序一一对应。只有已锁原单、原行及版本均匹配时才允许修改。 */
    private void saveLines(AnnualAllocationEntity doc, Set<Long> removed, boolean create) {
        var rows = doc.getLines();
        var oldKeys = rows.stream().map(AnnualAssignmentEntity::getId).toList();
        if (!removed.isEmpty()) {
            check(lines.delete(Wrappers.lambdaQuery(AnnualAssignmentEntity.class)
                    .eq(AnnualAssignmentEntity::getAllocationId, doc.getId()).in(AnnualAssignmentEntity::getId, removed)) == removed.size(), CONFLICT);
        }
        for (var row : rows) {
            row.setAllocationId(doc.getId());
            if (row.getId() == null) check(lines.insert(row) == 1, CONFLICT);
            else check(lines.updateById(row) == 1, CONFLICT);
        }
        design.saveRows(RESOURCE, doc.getId(), "lines", rows, oldKeys, rows.stream().map(AnnualAssignmentEntity::getId).toList(), create);
    }

    /** 更新范围、版本及前置状态一起核实，包括可清空字段。 */
    private void persist(AnnualAllocationEntity doc, AnnualStatus old) {
        var where = Wrappers.lambdaUpdate(AnnualAllocationEntity.class)
                .eq(AnnualAllocationEntity::getId, doc.getId())
                .eq(AnnualAllocationEntity::getVersion, doc.getVersion())
                .eq(AnnualAllocationEntity::getStatus, old.name())
                .set(AnnualAllocationEntity::getStatus, doc.getStatus())
                .set(AnnualAllocationEntity::getApprovedTime, doc.getApprovedTime())
                .set(AnnualAllocationEntity::getRemark, doc.getRemark())
                .set(AnnualAllocationEntity::getVersion, doc.getVersion() + 1);
        RequestUtil.verifyCurrentSession();
        check(docs.update(new AnnualAllocationEntity(), scopes.update(where, ANNUAL_ALLOCATION,
                AnnualAllocationEntity::getDepartmentId, AnnualAllocationEntity::getCreateBy)) == 1, CONFLICT);
    }

    /** 审核必须再验上游及人员。退出只释放未生成、未占用的原单，保留历史。 */
    private void transition(AnnualAllocationUpdateDTO.Action input, AnnualStatus old, AnnualStatus next) {
        access.view(RESOURCE, "status");
        boolean approving = next == AnnualStatus.APPROVED;
        var plan = access.parent(input.id(), true);
        var doc = access.batch(input.id(), plan, true);
        current(doc, input.version(), old);
        var rows = access.lines(doc.getId(), true);
        check(!rows.isEmpty() && rows.stream().noneMatch(row -> row.getStyleId() != null),
                "已有生成款或缺少有效分配，无法变更状态");
        if (approving) {
            access.view(PLAN, "status");
            validate(plan, doc, rows);
        }
        doc.setApprovedTime(approving ? DateUtil.now() : null);
        doc.setStatus(next.name());
        persist(doc, old);
        log.info("企划分配状态变更，主键 {}，目标状态 {}", doc.getId(), next.name());
    }

    /** 仅草稿可审核，审批权不能替代来源资料查看权。 */
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.ANNUAL_ALLOCATION_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "审核企划分配")
    public void approve(AnnualAllocationUpdateDTO.Action input) {
        action(RESOURCE, "approve");
        transition(input, AnnualStatus.DRAFT, AnnualStatus.APPROVED);
    }

    /** 撤审恢复草稿，保留原记录和版本轨迹。 */
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.ANNUAL_ALLOCATION_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "撤审企划分配")
    public void unapprove(AnnualAllocationUpdateDTO.Action input) {
        action(RESOURCE, "unapprove");
        transition(input, AnnualStatus.APPROVED, AnnualStatus.DRAFT);
    }

    /** 仅草稿可作废。保留历史来源关系。 */
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.ANNUAL_ALLOCATION_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "作废企划分配")
    public void cancel(AnnualAllocationUpdateDTO.Action input) {
        action(RESOURCE, "void");
        transition(input, AnnualStatus.DRAFT, AnnualStatus.VOID);
    }

    /** 批次不可部分生成。漏传、重复、越界、旧版本或已经生成的任意名额均会阻止整批写入。 */
    static void exactly(List<Long> requested, List<AnnualAssignmentEntity> rows) {
        check(requested != null && !requested.isEmpty() && requested.size() <= 50 && requested.size() == rows.size(), CONFLICT);
        var keys = new HashSet<>(requested);
        check(keys.size() == rows.size() && rows.stream().allMatch(row -> row.getId() != null
                && keys.remove(row.getId()) && row.getStyleId() == null), "请核对本批全部名额及生成状态");
    }

    /** 勾选生成动作并不允许向下游注入不可编辑字段。 */
    private ProductItemAddDTO draft(AnnualPlanEntity plan, AnnualQuotaEntity quota, AnnualAssignmentEntity row) {
        var required = new ArrayList<>(List.of("name", "categoryId", "designer", "productYear", "seasonId", "seriesId"));
        if (quota.getGenderId() != null) required.add("genderId");
        if (quota.getWaveId() != null) required.add("waveId");
        if (quota.getTagPrice() != null) required.add("tagPrice");
        for (String key : required) {
            if (!Set.of("name", "designer").contains(key)) access.view(PLAN, key);
            access.write("productItem", false, key);
        }
        var request = new ProductItemAddDTO();
        request.setInitialDesignFlag(true);
        request.setName(row.getItemName());
        request.setCategoryId(quota.getCategoryId());
        request.setDesigner(row.getDesignerName());
        request.setProductYear(plan.getProductYear());
        request.setSeasonId(plan.getSeasonId());
        request.setSeriesId(quota.getSeriesId());
        request.setGenderId(quota.getGenderId());
        request.setWaveId(quota.getWaveId());
        request.setTagPrice(quota.getTagPrice());
        return request;
    }

    /** 全批新建真实设计款并回读阶段。原款号服务负责命名、单号、公司策略、字段、部门和款类校验。 */
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.ANNUAL_ALLOCATION_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "按企划分配生成设计款")
    public void generate(AnnualAllocationUpdateDTO.Generate input) {
        action(RESOURCE, "generate");
        permit(granted("product:item:query") && granted("product:item:add"));
        RequestUtil.requireOpenRoute("POST /openapi/product/item");
        RequestUtil.requireOpenRoute("GET /openapi/product/item/{id}");
        access.view("productItem", "code", "designFlag");
        access.view(PLAN, "status");
        access.view(BATCH, "status", "styleId");
        access.write(BATCH, false, "lines");
        var plan = access.parent(input.id(), true);
        var doc = access.batch(input.id(), plan, true);
        current(doc, input.version(), AnnualStatus.APPROVED);
        var rows = access.lines(doc.getId(), true);
        exactly(input.lineIds(), rows);
        var quotas = validate(plan, doc, rows).stream().collect(Collectors.toMap(AnnualQuotaEntity::getId, q -> q));
        var requests = rows.stream().map(row -> draft(plan, quotas.get(row.getQuotaId()), row)).toList();
        for (int i = 0; i < rows.size(); i++) {
            RequestUtil.verifyCurrentSession();
            var row = rows.get(i);
            Long id = Long.valueOf(products.create(requests.get(i)));
            var product = products.queryDetail(id, null);
            check(product != null && id.equals(product.getId()) && Boolean.TRUE.equals(product.getDesignFlag())
                    && StringUtils.isNotBlank(product.getCode()), "生成款号回读未通过，请核对建档范围与款类");
            var where = Wrappers.lambdaUpdate(AnnualAssignmentEntity.class)
                    .eq(AnnualAssignmentEntity::getId, row.getId())
                    .eq(AnnualAssignmentEntity::getAllocationId, doc.getId())
                    .eq(AnnualAssignmentEntity::getVersion, row.getVersion())
                    .isNull(AnnualAssignmentEntity::getStyleId)
                    .set(AnnualAssignmentEntity::getStyleId, id)
                    .set(AnnualAssignmentEntity::getVersion, row.getVersion() + 1);
            check(lines.update(new AnnualAssignmentEntity(), where) == 1, CONFLICT);
        }
        persist(doc, AnnualStatus.APPROVED);
        log.info("企划生成设计款完成，分配单主键 {}，生成数量 {}", doc.getId(), rows.size());
    }
}
