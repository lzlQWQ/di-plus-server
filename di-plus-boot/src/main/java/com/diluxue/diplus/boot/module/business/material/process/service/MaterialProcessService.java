package com.diluxue.diplus.boot.module.business.material.process.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.material.process.constant.MaterialProcessOwner;
import com.diluxue.diplus.boot.module.business.material.process.constant.MaterialProcessStatus;
import com.diluxue.diplus.boot.module.business.material.process.dao.MaterialProcessDao;
import com.diluxue.diplus.boot.module.business.material.process.domain.dto.MaterialProcessActionDTO;
import com.diluxue.diplus.boot.module.business.material.process.domain.dto.MaterialProcessAddDTO;
import com.diluxue.diplus.boot.module.business.material.process.domain.dto.MaterialProcessUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.process.domain.dto.query.MaterialProcessQueryDTO;
import com.diluxue.diplus.boot.module.business.material.process.domain.entity.MaterialProcessEntity;
import com.diluxue.diplus.boot.module.business.material.process.domain.vo.MaterialProcessExcelVO;
import com.diluxue.diplus.boot.module.business.material.process.domain.vo.MaterialProcessVO.Option;
import com.diluxue.diplus.boot.module.business.material.process.domain.vo.MaterialProcessVO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.diluxue.diplus.boot.module.business.material.process.service.MaterialProcessSources.require;
import static com.diluxue.diplus.boot.module.business.material.process.service.MaterialProcessSources.check;
import static com.diluxue.diplus.boot.module.business.material.process.service.MaterialProcessSources.owner;
import static com.diluxue.diplus.boot.module.business.material.process.service.MaterialProcessSources.allowed;
import static com.diluxue.diplus.boot.module.business.material.process.service.MaterialProcessSources.RESOURCE;

/**
 * 面料加工工序在面料开发单及正式面料下分别建档、审核和持有版本，互不借用单据状态。
 * @author Codex
 * @since 2026/12/31
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class MaterialProcessService implements PageRecords.ReferenceSource {
    /** 业务按钮前缀。 */
    private static final String PREFIX = "material:process:";
    /** 工序档案独立范围，与具体原档的范围取交集。 */
    private static final DataScopeTypeEnum SCOPE = DataScopeTypeEnum.MATERIAL_PROCESS;
    /** 不存在、已变更、不可见均按同一提示处理。 */
    private static final String CHANGED = "工序档案已变化或不在可用范围内，请重新查询";
    private final MaterialProcessDao dao;
    private final MaterialProcessSources sources;
    private final MaterialProcessRows rows;
    private final MaterialProcessReferences references;
    private final PageDesignService design;
    private final UserService users;
    private final FieldAccess fields;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final BizNoUtil numbers;

    /** 所有访问均要求可见的原档关系和工序查询权限。 */
    private void readable() {
        require(allowed(PREFIX + "query") && fields.canView(RESOURCE, "ownerKind") && fields.canView(RESOURCE, "ownerId"));
    }

    /** 按钮、状态和实时身份共同约束写入，禁止以新增权限读取未授权的原档。 */
    private void writable(String action) {
        readable();
        require(allowed(PREFIX + action) && fields.canView(RESOURCE, "status"));
        RequestUtil.verifyCurrentSession();
    }

    /** 校验查看和新增填写的交集 -> 未给值的非必填字段不要求授权。 */
    private void creating(String key, Object value) {
        // 可选备注可不提供，提供了受控值才核验。
        if (value != null) require(fields.canView(RESOURCE, key) && fields.canEdit(RESOURCE + "Create", key));
    }

    /** 绑定当前部门和本人范围 -> 保持分页、详情、导出与引用在同一边界。 */
    private LambdaQueryWrapper<MaterialProcessEntity> scoped(LambdaQueryWrapper<MaterialProcessEntity> query) {
        // 工序自身范围不能由原档的可见范围替代。
        return scopes.query(query, SCOPE, MaterialProcessEntity::getDepartmentId, MaterialProcessEntity::getCreateBy);
    }


    /** 按档案主键取回原归属，避免接受客户端提供的可变关系。 */
    private MaterialProcessEntity record(Long id, boolean lock) {
        readable();
        var q = scoped(Wrappers.lambdaQuery(MaterialProcessEntity.class).eq(MaterialProcessEntity::getId, id));
        if (lock) q.last("FOR UPDATE");
        var row = dao.selectOne(q);
        check(row != null, CHANGED);
        return row;
    }

    /** 只为当前范围内工序实际关联的原档批量获取名称，明确指定原档时也要复核。 */
    private Map<Long, Option> owners(MaterialProcessQueryDTO input) {
        readable();
        var type = owner(input.getOwnerKind());
        if (input.getOwnerId() != null) {
            return sources.lookup(type, Set.of(input.getOwnerId()), null, false);
        }
        var q = scoped(Wrappers.lambdaQuery(MaterialProcessEntity.class)
                .select(MaterialProcessEntity::getOwnerId)
                .eq(MaterialProcessEntity::getOwnerKind, input.getOwnerKind()));
        var ids = dao.selectList(q).stream().map(MaterialProcessEntity::getOwnerId).collect(Collectors.toSet());
        return sources.lookup(type, ids, null, false);
    }

    /** 在分页和计数前叠加工序范围、原档范围及公司动态筛选。 */
    private LambdaQueryWrapper<MaterialProcessEntity> conditions(MaterialProcessQueryDTO input, Set<Long> permitted) {
        var q = input.toWrapper();
        if (permitted.isEmpty()) q.isNull(MaterialProcessEntity::getOwnerId);
        else q.in(MaterialProcessEntity::getOwnerId, permitted);
        return scoped(design.restrict(q, RESOURCE, input.getExtensionFilter()));
    }

    /** 可选原档按真实键回读版本和名称，不能误取同名原档。 */
    @Transactional(readOnly = true)
    public Option ownerOption(String kind, Long id) {
        readable();
        var result = sources.lookup(owner(kind), Set.of(id), null, false).get(id);
        require(result != null);
        return result;
    }

    /** 单据列表不查询任何明细，也不返回来源的内部业务字段。 */
    @Transactional(readOnly = true)
    public PageResult<MaterialProcessVO> queryPage(MaterialProcessQueryDTO input) {
        var permitted = owners(input);
        var filter = conditions(input, permitted.keySet());
        Page<MaterialProcessEntity> page = dao.selectPage(PageUtil.convert2PageQuery(input), filter);
        return PageUtil.convert2PageResult(page, views(page.getRecords(), permitted, false));
    }

    /** 将来源与姓名按实际权限即时补齐，然后读取本公司生效的扩展。 */
    private List<MaterialProcessVO> views(List<MaterialProcessEntity> records, Map<Long, Option> permitted, boolean detail) {
        var result = BeanUtil.copyList(records, MaterialProcessVO.class);
        for (var row : result) {
            var original = permitted.get(row.getOwnerId());
            require(original != null);
            row.setOwnerLabel(original.getLabel());
            row.setOwnerVersion(original.getVersion());
        }
        users.fillAuditNames(result, RESOURCE, detail);
        design.fill(RESOURCE, result);
        return result;
    }

    /** 读取原档和三个分组的受控明细。 */
    @Transactional(readOnly = true)
    public MaterialProcessVO queryDetail(Long id) {
        var row = record(id, false);
        var permitted = sources.lookup(owner(row.getOwnerKind()), Set.of(row.getOwnerId()), null, false);
        var result = views(List.of(row), permitted, true).getFirst();
        references.present(result, rows.read(id, false));
        return result;
    }

    /** 工作簿只处理当前可见的已保存行，导入预览不持久化。 */
    @Transactional(readOnly = true)
    public MaterialProcessVO lineDocument(Long id, String section, boolean writing) {
        require(DetailColumn.sections(RESOURCE).containsKey(section) && fields.canView(RESOURCE, section)
                && allowed(PREFIX + (writing ? "import" : "export")));
        var result = queryDetail(id);
        check(switch (section) {
            case "steps" -> result.getSteps() != null && !result.getSteps().isEmpty();
            case "materials" -> result.getMaterials() != null && !result.getMaterials().isEmpty();
            case "crafts" -> result.getCrafts() != null && !result.getCrafts().isEmpty();
            default -> false;
        }, "所选分组没有已保存明细");
        if (writing) {
            require(allowed(PREFIX + "update") && fields.canView(RESOURCE, "status") && fields.canEdit(RESOURCE, section));
            check(MaterialProcessStatus.DRAFT.equalsValue(result.getStatus()), "只能导入草稿的明细扩展");
        }
        return result;
    }

    /** 列表导出按完整查询与同序动态列生成，原档只输出授权名称。 */
    @Transactional(readOnly = true)
    public MaterialProcessExcelVO.Sheet exportRows(MaterialProcessQueryDTO input) {
        require(allowed(PREFIX + "export"));
        var permitted = owners(input);
        var source = dao.selectList(new Page<>(1, 10001, false), conditions(input, permitted.keySet()));
        check(!source.isEmpty() && source.size() <= 10000, "没有可导出数据或超过一万条，请调整条件");
        var values = views(source, permitted, false);
        var rows = values.stream().map(value -> {
            var row = BeanUtil.copy(value, MaterialProcessExcelVO.class);
            row.setOwnerKind(MaterialProcessOwner.valueOf(value.getOwnerKind()).getDesc());
            row.setStatus(MaterialProcessStatus.valueOf(value.getStatus()).getDesc());
            row.setApprovedTime(Objects.toString(value.getApprovedTime(), null));
            row.setCreateTime(Objects.toString(value.getCreateTime(), null));
            row.setUpdateTime(Objects.toString(value.getUpdateTime(), null));
            return row;
        }).toList();
        // 与列表完全一致的列顺序，统一解析人员与字典文字。
        var columns = PageWorkbook.reportColumns(design.schema(RESOURCE)).stream().map(column ->
                new ExcelUtil.DynamicColumn(column.field().name(), values.stream().<Object>map(row ->
                        PageWorkbook.reportText(column, row.getExtensions() == null ? null
                                : row.getExtensions().get(column.field().code()))).toList())).toList();
        return new MaterialProcessExcelVO.Sheet(rows, columns);
    }

    /** 读取执行人的实际部门 -> 校验新增记录能在本人或部门范围内回读。 */
    private Long department() {
        // 新建归属只从当前可信身份取得。
        var id = RequestUtil.getRequestUser().getDepartmentId();
        var scope = resolver.resolve(SCOPE);
        require(id != null && id > 0 && (scope.kind() == ResolvedDataScope.Kind.ALL
                || scope.kind() == ResolvedDataScope.Kind.SELF || scope.kind() == ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS
                || scope.kind() == ResolvedDataScope.Kind.DEPARTMENTS && scope.departmentIds().contains(id)));
        return id;
    }


    /** 按当前登录部门新增原档，本次只建档，明细必须使用保存后分配的真实行键。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.MATERIAL_PROCESS_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新增面料加工工序")
    public String create(MaterialProcessAddDTO input) {
        writable("add");
        sources.target(input.getOwnerKind(), input.getOwnerId(), input.getOwnerVersion());
        return insert(input).getId().toString();
    }

    /** 原档锁内检查填写权限、初始状态、必填与动态字段。 */
    private MaterialProcessEntity insert(MaterialProcessAddDTO input) {
        creating("ownerKind", input.getOwnerKind());
        creating("ownerId", input.getOwnerId());
        creating("remark", input.getRemark());
        var row = BeanUtil.copy(input, MaterialProcessEntity.class);
        row.setNumber(numbers.generateOrderNo(BizOrderTypeEnum.MATERIAL_PROCESS));
        row.setStatus(MaterialProcessStatus.DRAFT.name());
        row.setDepartmentId(department());
        row.setVersion(0);
        row.setDeleted(false);
        design.validateRequired(RESOURCE, row, null);
        RequestUtil.verifyCurrentSession();
        try {
            check(dao.insert(row) == 1, CHANGED);
        } catch (DuplicateKeyException duplicate) {
            log.error("面料工序原档已建档或单号冲突，请核实");
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "无法为该原档重复建档，请重新查询");
        }
        design.save(RESOURCE, row.getId(), input.getExtensions(), true);
        return row;
    }

    /** 先锁实际原档，再锁工序。两者均验证真实版本和不可变归属。 */
    private MaterialProcessEntity locked(Long id, Integer version, Integer ownerVersion, MaterialProcessStatus status) {
        var first = record(id, false);
        sources.target(first.getOwnerKind(), first.getOwnerId(), ownerVersion);
        var row = record(id, true);
        check(row.getVersion().equals(version) && status.equalsValue(row.getStatus())
                && first.getOwnerKind().equals(row.getOwnerKind()) && first.getOwnerId().equals(row.getOwnerId()), CHANGED);
        return row;
    }

    /** 无论仅改变动态列或明细，都由头表版本防止并发覆盖。 */
    private LambdaUpdateWrapper<MaterialProcessEntity> patch(MaterialProcessEntity original) {
        return Wrappers.lambdaUpdate(MaterialProcessEntity.class)
                .eq(MaterialProcessEntity::getId, original.getId())
                .eq(MaterialProcessEntity::getVersion, original.getVersion())
                .eq(MaterialProcessEntity::getStatus, original.getStatus())
                .set(MaterialProcessEntity::getVersion, original.getVersion() + 1);
    }

    /** 提交前重看身份、范围、版本及状态，最后写入失败使所有明细和扩展回滚。 */
    private void persist(LambdaUpdateWrapper<MaterialProcessEntity> update) {
        RequestUtil.verifyCurrentSession();
        check(dao.update(new MaterialProcessEntity(), scopes.update(update, SCOPE,
                MaterialProcessEntity::getDepartmentId, MaterialProcessEntity::getCreateBy)) == 1, CHANGED);
    }

    /** 只合并本次可写字段和明细，保留所有未提交的原行与原有动态值。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.MATERIAL_PROCESS_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "修改面料加工工序")
    public void update(MaterialProcessUpdateDTO input) {
        writable("update");
        var old = locked(input.getId(), input.getVersion(), input.getOwnerVersion(), MaterialProcessStatus.DRAFT);
        var merged = fields.merge(BeanUtil.copy(old, MaterialProcessUpdateDTO.class), input);
        var next = BeanUtil.copy(old, MaterialProcessEntity.class);
        next.setRemark(merged.getRemark());
        design.validateRequired(RESOURCE, next, old);
        if (input.getExtensions() != null) design.save(RESOURCE, old.getId(), input.getExtensions(), false);
        rows.save(old.getId(), rows.read(old.getId(), true), input);
        persist(patch(old).set(fields.submitted(input, "remark"), MaterialProcessEntity::getRemark, next.getRemark()));
    }

    /** 审核必须存在实际工序，全部关联与原料比例在锁内重新核验。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.MATERIAL_PROCESS_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "审核面料加工工序")
    public void approve(MaterialProcessActionDTO input) {
        writable("approve");
        var old = locked(input.getId(), input.getVersion(), input.getOwnerVersion(), MaterialProcessStatus.DRAFT);
        require(fields.canView(RESOURCE, "steps"));
        check(!rows.verify(old.getId()).steps().isEmpty(), "请先维护加工工序");
        persist(patch(old).set(MaterialProcessEntity::getStatus, MaterialProcessStatus.APPROVED.name())
                .set(MaterialProcessEntity::getApprovedBy, RequestUtil.getRequestUserId())
                .set(MaterialProcessEntity::getApprovedTime, LocalDateTime.now()));
    }

    /** 撤审只恢复本档案的编辑权，不改变或撤销另一份工序档案。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.MATERIAL_PROCESS_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "撤销面料加工工序审核")
    public void unapprove(MaterialProcessActionDTO input) {
        writable("unapprove");
        var old = locked(input.getId(), input.getVersion(), input.getOwnerVersion(), MaterialProcessStatus.APPROVED);
        references.verify(rows.read(old.getId(), true), false);
        persist(patch(old).set(MaterialProcessEntity::getStatus, MaterialProcessStatus.DRAFT.name())
                .set(MaterialProcessEntity::getApprovedBy, null).set(MaterialProcessEntity::getApprovedTime, null));
    }

    /** 只允许删除草稿。在一个事务内检查并清除明细及其动态值，再逻辑删除头表。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.MATERIAL_PROCESS_VALUE,
            action = DataChangeLogActionEnum.DELETE, targetDataId = "#input.id", operation = "删除面料加工工序")
    public void delete(MaterialProcessActionDTO input) {
        writable("delete");
        var old = locked(input.getId(), input.getVersion(), input.getOwnerVersion(), MaterialProcessStatus.DRAFT);
        rows.clear(old.getId(), rows.read(old.getId(), true));
        persist(patch(old).set(MaterialProcessEntity::getDeleted, true));
    }

    /** 逐列检查待同步的来源数据；缺少某个已保存值的权限时，整体拒绝以免静默漏值。 */
    private void transferAccess(MaterialProcessRows.Contents data) {
        require(fields.canView(RESOURCE, "steps") && fields.canEdit(RESOURCE, "steps")
                && fields.canEdit(RESOURCE + "Create", "steps"));
        for (var row : data.steps()) {
            if (row.getOperationId() != null) creating("operationId", row.getOperationId());
            if (row.getInputType() != null) creating("inputType", row.getInputType());
            if (row.getProcessingMaterialId() != null) creating("processingMaterialId", row.getProcessingMaterialId());
            if (row.getRecipientKind() != null) creating("recipientKind", row.getRecipientKind());
            if (row.getRecipientId() != null) creating("recipientId", row.getRecipientId());
            if (row.getPrice() != null) creating("price", row.getPrice());
            if (row.getWasteRate() != null) creating("wasteRate", row.getWasteRate());
            if (row.getRatioNote() != null) creating("ratioNote", row.getRatioNote());
            if (row.getRequirement() != null) creating("requirement", row.getRequirement());
            if (row.getStepRemark() != null) creating("stepRemark", row.getStepRemark());
        }
        require(fields.canView(RESOURCE, "materials") && fields.canEdit(RESOURCE, "materials")
                && fields.canEdit(RESOURCE + "Create", "materials"));
        for (var row : data.materials()) {
            if (row.getMaterialKind() != null) creating("materialKind", row.getMaterialKind());
            if (row.getMaterialId() != null) creating("materialId", row.getMaterialId());
            if (row.getStyleId() != null) creating("styleId", row.getStyleId());
            if (row.getSupplierId() != null) creating("supplierId", row.getSupplierId());
            if (row.getColorCode() != null) creating("colorCode", row.getColorCode());
            if (row.getColorName() != null) creating("colorName", row.getColorName());
            if (row.getRatio() != null) creating("ratio", row.getRatio());
            if (row.getQuantity() != null) creating("quantity", row.getQuantity());
            if (row.getUnit() != null) creating("unit", row.getUnit());
            if (row.getFabricColorMatch() != null) creating("fabricColorMatch", row.getFabricColorMatch());
            if (row.getBuckleSpec() != null) creating("buckleSpec", row.getBuckleSpec());
            if (row.getOrientation() != null) creating("orientation", row.getOrientation());
            if (row.getLengthNote() != null) creating("lengthNote", row.getLengthNote());
            if (row.getCompositeSpec() != null) creating("compositeSpec", row.getCompositeSpec());
            if (row.getGenerateOrder() != null) creating("generateOrder", row.getGenerateOrder());
            if (row.getModel() != null) creating("model", row.getModel());
            if (row.getWeight() != null) creating("weight", row.getWeight());
            if (row.getLineRemark() != null) creating("lineRemark", row.getLineRemark());
        }
        require(fields.canView(RESOURCE, "crafts") && fields.canEdit(RESOURCE, "crafts")
                && fields.canEdit(RESOURCE + "Create", "crafts"));
        for (var row : data.crafts()) {
            if (row.getCraft() != null) creating("craft", row.getCraft());
            if (row.getCraftRemark() != null) creating("craftRemark", row.getCraftRemark());
        }
    }

    /** 读取已审核的开发工序，使用正式面料原版本新建目标或显式替换指定版本的草稿。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.MATERIAL_PROCESS_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#result", operation = "同步开发工序到正式面料")
    public String transfer(MaterialProcessActionDTO.Transfer input) {
        writable("transfer");
        require(allowed("material:item:update"));
        RequestUtil.requireOpenRoute("GET /openapi/material/process/{id}");
        // 源工序保持原状态、原主键和原版本，不复制任何审核人或审核时间。
        var old = locked(input.getId(), input.getVersion(), input.getOwnerVersion(), MaterialProcessStatus.APPROVED);
        check(MaterialProcessOwner.DEVELOPMENT.equalsValue(old.getOwnerKind()), "请选择已审核的开发工序");
        var source = rows.verify(old.getId());
        check(!source.steps().isEmpty(), "原单没有可同步的工序");
        transferAccess(source);
        design.checkProcessTransfer(old.getId());
        var view = new MaterialProcessVO();
        view.setId(old.getId());
        references.present(view, source);
        // 正式面料与已有草稿的版本需分别提供，不可用任意其他草稿代替。
        var target = destination(input);
        rows.copy(target.getId(), rows.read(target.getId(), true), view);
        persist(patch(target));
        return target.getId().toString();
    }

    /** 不自动猜测已有工序是否可见。未明确指定覆盖时，由有效原档唯一键拒绝重复创建。 */
    private MaterialProcessEntity destination(MaterialProcessActionDTO.Transfer input) {
        var fabric = MaterialProcessOwner.FABRIC.name();
        if (!Boolean.TRUE.equals(input.getReplace())) {
            writable("add");
            check(input.getTargetId() == null && input.getTargetVersion() == null, "新增目标时不能指定待覆盖档案");
            sources.target(fabric, input.getFabricId(), input.getFabricVersion());
            var target = new MaterialProcessAddDTO();
            target.setOwnerKind(fabric);
            target.setOwnerId(input.getFabricId());
            target.setOwnerVersion(input.getFabricVersion());
            return insert(target);
        }
        writable("update");
        check(input.getTargetId() != null && input.getTargetVersion() != null, "请选择要替换的目标草稿");
        var target = locked(input.getTargetId(), input.getTargetVersion(), input.getFabricVersion(), MaterialProcessStatus.DRAFT);
        check(fabric.equals(target.getOwnerKind()) && input.getFabricId().equals(target.getOwnerId()), CHANGED);
        return target;
    }

    /** 工序扩展引用只能关联工序自身，不代理其他业务原档。 */
    @Override
    public Set<PageModule> referenceModules() {
        return Set.of(PageModule.materialProcess);
    }

    /** 批量核验工序自身和原档分别可见，避免通过动态字段反查无权原档。 */
    @Override
    @Transactional(readOnly = true)
    public List<Long> referenceIds(PageModule module, List<Long> ids) {
        readable();
        require(module == PageModule.materialProcess);
        if (ids.isEmpty()) return List.of();
        var records = dao.selectList(scoped(Wrappers.lambdaQuery(MaterialProcessEntity.class)
                .select(MaterialProcessEntity::getId, MaterialProcessEntity::getOwnerKind, MaterialProcessEntity::getOwnerId)
                .in(MaterialProcessEntity::getId, ids)));
        var result = new ArrayList<Long>();
        for (var kind : MaterialProcessOwner.values()) {
            var group = records.stream().filter(row -> kind.equalsValue(row.getOwnerKind())).toList();
            if (group.isEmpty()) continue;
            var keys = group.stream().map(MaterialProcessEntity::getOwnerId).collect(Collectors.toSet());
            var allowedKeys = sources.lookup(owner(kind.name()), keys, null, false).keySet();
            group.stream().filter(row -> allowedKeys.contains(row.getOwnerId())).map(MaterialProcessEntity::getId).forEach(result::add);
        }
        return result;
    }
}
