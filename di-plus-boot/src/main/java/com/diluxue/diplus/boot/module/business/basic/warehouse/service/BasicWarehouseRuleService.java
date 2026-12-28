package com.diluxue.diplus.boot.module.business.basic.warehouse.service;

import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.vo.BasicWarehouseRuleExcelVO;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.material.category.dao.MaterialCategoryDao;
import com.diluxue.diplus.boot.module.business.material.category.domain.entity.MaterialCategoryEntity;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.department.dao.DepartmentDao;
import com.diluxue.diplus.boot.module.system.department.domain.entity.DepartmentEntity;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import java.util.Set;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.beans.factory.ObjectProvider;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseRuleDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.dto.BasicWarehouseRuleAddDTO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.dto.BasicWarehouseRuleUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.dto.query.BasicWarehouseRuleQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseRuleEntity;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.vo.BasicWarehouseRuleVO;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 默认仓库规则服务，统一校验记录范围、字段授权和档案版本。
 *
 * @author Codex
 * @since 2026/12/28
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BasicWarehouseRuleService extends ServiceImpl<BasicWarehouseRuleDao, BasicWarehouseRuleEntity> {
    /** 默认仓库规则共享布局与字段目录。 */
    private static final String RESOURCE = "basicWarehouseRule";
    /** 数字越小越优先。 */
    private static final int DEFAULT_PRIORITY = 100;
    /** 未限制部门或分类时用明确标签，与无权查看区分。 */
    private static final String ANY = "不限";
    private final PageDesignService pageFields;
    private final UserService auditUsers;
    private final FieldAccess fields;
    private final BasicWarehouseDao warehouses;
    private final MaterialCategoryDao categories;
    private final MaterialItemDao materials;
    private final DepartmentDao departments;
    private final DataScopeResolver resolver;
    private final DataScopeOperations scopes;
    private final ObjectProvider<SupplyService> supply;
    private final ObjectProvider<BasicWarehouseRuleService> self;

    /**
     * 分页查询默认仓库规则。
     *
     * 执行流程：步骤一 -> 固定档案排序并附加行范围 -> 步骤二 -> 同条件统计并组装授权输出。
     *
     * @param query 业务筛选条件
     * @return 当前页及同范围总数
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    public PageResult<BasicWarehouseRuleVO> queryPage(BasicWarehouseRuleQueryDTO query) {
        // 表头条件与总数统计复用同一数据范围。
        log.info("默认仓库规则 - 分页查询, pageNum: {}", query.getPageNum());
        // 忽略旧版自由排序，表头排序仅接受授权列。禁止负数页大小关闭分页。
        if (query.getPageNum() < 1 || query.getPageSize() < 1) {
            throw failure(UserErrorCode.PARAM_ERROR, "页码和页大小必须为正数", null);
        }
        // 列表和导出都禁止通过传入其他仓库主键推断规则。
        verifyFilters(query);
        // 当前业务不支持自定义排序。
        query.setSortItemList(null);
        // 由统一工具构造分页，并对列表与总数应用同一范围。
        Page<BasicWarehouseRuleEntity> page = super.page(PageUtil.convert2PageQuery(query), pageFields.restrict(query.toWrapper(), "basicWarehouseRule", query.getExtensionFilter()));
        // 转为受字段权限保护的视图。
        return PageUtil.convert2PageResult(page, views(page.getRecords(), false));
    }

    /**
     * 查询默认仓库规则详情。
     *
     * 执行流程：步骤一 -> 按主键和范围查询 -> 步骤二 -> 未命中统一拒绝，否则按列表相同规则转换。
     *
     * @param id 档案标识
     * @return 档案资料
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    public BasicWarehouseRuleVO queryDetail(Long id) {
        // 详情和列表使用相同的范围来源。
        log.info("默认仓库规则 - 查询详情, id: {}", id);
        // 范围外与不存在保持相同结果。
        BasicWarehouseRuleEntity row = super.lambdaQuery().eq(BasicWarehouseRuleEntity::getId, id).one();
        if (row == null) {
            throw failure(UserErrorCode.DATA_NOT_EXIST, "档案不存在或不可访问", id);
        }
        // 同一映射确保详情和列表遵守相同的字段限制。
        return views(List.of(row), true).get(0);
    }

    /**
     * 批量转换默认仓库规则视图。
     *
     * 执行流程：步骤一 -> 从实体复制公开属性 -> 步骤二 -> 交由统一序列化做字段裁剪。
     *
     * @param rows 当前范围内的有效档案集合
     * @return 保持原顺序的展示集合
     */
    private List<BasicWarehouseRuleVO> views(List<BasicWarehouseRuleEntity> rows, boolean detail) {
        // 使用明确登记的输出类，避免实体中的内部字段透出。
        List<BasicWarehouseRuleVO> result = BeanUtil.copyList(rows, BasicWarehouseRuleVO.class);
        if (result.isEmpty()) return result;
        // 关联实时回查。隐藏权限之外的键值，不能把无权回显误读为未指定。
        var warehouseIds = rows.stream().map(BasicWarehouseRuleEntity::getWarehouseId).collect(Collectors.toSet());
        var categoryIds = rows.stream().map(BasicWarehouseRuleEntity::getCategoryId).filter(Objects::nonNull).collect(Collectors.toSet());
        var departmentIds = rows.stream().map(BasicWarehouseRuleEntity::getDepartmentId).filter(Objects::nonNull).collect(Collectors.toSet());
        // 三个来源批量收窄，历史允许停用状态但不放宽记录范围。
        var owners = canWarehouse() ? warehouses.selectList(warehouseQuery(false).in(BasicWarehouseEntity::getId, warehouseIds))
                .stream().collect(Collectors.toMap(BasicWarehouseEntity::getId, x -> x.getCode() + " · " + x.getName())) : Map.<Long, String>of();
        var byCategory = canCategory() && !categoryIds.isEmpty() ? categories.selectList(categoryQuery(false)
                .in(MaterialCategoryEntity::getId, categoryIds)).stream()
                .collect(Collectors.toMap(MaterialCategoryEntity::getId, x -> x.getCode() + " · " + x.getName())) : Map.<Long, String>of();
        var byDepartment = canDepartment() && !departmentIds.isEmpty() ? departments.selectList(departmentQuery()
                .in(DepartmentEntity::getId, departmentIds)).stream()
                .collect(Collectors.toMap(DepartmentEntity::getId, DepartmentEntity::getDepartmentName)) : Map.<Long, String>of();
        for (var row : result) {
            // 对应字段及名称随同一个字段授权显示，外部调用同样经过来源复核。
            row.setWarehouseName(owners.get(row.getWarehouseId()));
            if (row.getWarehouseName() == null) row.setWarehouseId(null);
            row.setCategoryName(row.getCategoryId() == null ? ANY : byCategory.get(row.getCategoryId()));
            if (row.getCategoryName() == null) row.setCategoryId(null);
            row.setDepartmentName(row.getDepartmentId() == null ? ANY : byDepartment.get(row.getDepartmentId()));
            if (row.getDepartmentName() == null) row.setDepartmentId(null);
        }
        // 普通用户不可见审计人员 ID，管理员仅在详情可见。
        auditUsers.fillAuditNames(result, RESOURCE, detail);
        return result;
    }

    /** 执行流程：在授权范围锁定版本 -> 检查调用端版本 -> 按实体类型处理器读取最新资料。 */
    private BasicWarehouseRuleEntity lock(Long id, Integer version) {
        // 锁定后事务中的首次一致性读取可见该行最新状态。
        var locked = super.getOne(Wrappers.lambdaQuery(BasicWarehouseRuleEntity.class)
                .eq(BasicWarehouseRuleEntity::getId, id).last("FOR UPDATE"));
        if (locked == null) throw failure(UserErrorCode.DATA_NOT_EXIST, "记录不存在或不可访问", id);
        if (!version.equals(locked.getVersion())) throw failure(UserErrorCode.AUTHORIZATION_CONFLICT, "记录已变更，请刷新", id);
        // 锁定记录后继续限定同一范围。
        return locked;
    }

    /** 执行流程：整理用户文本 -> 使用业务默认值 -> 保留显式清空。 */
    private void normalize(BasicWarehouseRuleEntity row) {
        row.setName(StringUtils.stripToNull(row.getName()));
        row.setRemark(StringUtils.stripToNull(row.getRemark()));
    }

    /** 执行流程：确定建档范围 -> 核对依赖 -> 校验会话并写入，重复键回滚。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_WAREHOUSE_RULE_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新增默认仓库规则")
    public String create(BasicWarehouseRuleAddDTO input) {
        // 仅复制入口授权通过的业务字段。
        log.info("默认仓库规则 - 新建, userId: {}", RequestUtil.getRequestUserId());
        var row = BeanUtil.copy(input, BasicWarehouseRuleEntity.class);
        normalize(row);
        // 新建时默认启用，空优先级采用业务默认值。
        if (row.getPriority() == null) row.setPriority(DEFAULT_PRIORITY);
        row.setDisabledFlag(false);
        validate(row, null);
        // 事务中校验当前会话，失败同步回滚关联更新。
        RequestUtil.verifyCurrentSession();
        try {
            check(super.save(row), "未能保存记录");
        } catch (DuplicateKeyException duplicate) {
            throw failure(UserErrorCode.PARAM_ERROR, "规则名称已存在", null);
        }
        var createdId = row.getId().toString();
        pageFields.save("basicWarehouseRule",Long.valueOf(createdId),input.getExtensions(),true);
        return createdId;
    }

    /** 执行流程：锁定原行 -> 仅合并有权修改的提交属性 -> 验证依赖 -> 仅写差异。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_WAREHOUSE_RULE_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "修改默认仓库规则")
    public void update(BasicWarehouseRuleUpdateDTO input) {
        // 不读取或覆盖未获授权的客户端值。
        log.info("默认仓库规则 - 编辑, id: {}", input.getId());
        var old = lock(input.getId(), input.getVersion());
        var original = BeanUtil.copy(old, BasicWarehouseRuleUpdateDTO.class);
        var row = BeanUtil.copy(fields.merge(original, input), BasicWarehouseRuleEntity.class);
        normalize(row);
        validate(row, old);
        // 只更新改变的列，包括显式清空。
        var update = Wrappers.lambdaUpdate(BasicWarehouseRuleEntity.class).eq(BasicWarehouseRuleEntity::getId, old.getId());
        var patch = new BasicWarehouseRuleEntity();
        update.set(!Objects.equals(old.getName(), row.getName()), BasicWarehouseRuleEntity::getName, row.getName());
        update.set(!Objects.equals(old.getBusiness(), row.getBusiness()), BasicWarehouseRuleEntity::getBusiness, row.getBusiness());
        update.set(!Objects.equals(old.getDepartmentId(), row.getDepartmentId()), BasicWarehouseRuleEntity::getDepartmentId, row.getDepartmentId());
        update.set(!Objects.equals(old.getCategoryId(), row.getCategoryId()), BasicWarehouseRuleEntity::getCategoryId, row.getCategoryId());
        update.set(!Objects.equals(old.getWarehouseId(), row.getWarehouseId()), BasicWarehouseRuleEntity::getWarehouseId, row.getWarehouseId());
        update.set(!Objects.equals(old.getPriority(), row.getPriority()), BasicWarehouseRuleEntity::getPriority, row.getPriority());
        update.set(!Objects.equals(old.getRemark(), row.getRemark()), BasicWarehouseRuleEntity::getRemark, row.getRemark());
        // 共享本次锁定的主记录与版本，扩展值变化也须推进主版本。
        boolean extensionsChanged = input.getExtensions() != null
                && pageFields.save("basicWarehouseRule", input.getId(), input.getExtensions(), false);
        if (!extensionsChanged && StringUtils.isBlank(update.getSqlSet())) return;
        persist(old, patch, update);
    }

    /** 执行流程：核实修改权 -> 校验版本和原状态 -> 按原状态更新。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_WAREHOUSE_RULE_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "启停默认仓库规则")
    public void updateStatus(BasicWarehouseRuleUpdateDTO.Status input, boolean disabled) {
        // 启停有独立操作和字段权限。
        log.info("默认仓库规则 - 启停, id: {}", input.getId());
        fields.requireEdit("basicWarehouseRule", "disabledFlag");
        var row = lock(input.getId(), input.getVersion());
        requireOwner(row.getWarehouseId());
        if (row.getDisabledFlag().equals(disabled)) return;
        // 停用允许处理已停用仓库的旧规则，重新启用时须重新核对来源和用途。
        if (!disabled) validate(row, null);
        // 在同一更新条件中核对旧状态和版本号。
        persist(row, new BasicWarehouseRuleEntity(), Wrappers.lambdaUpdate(BasicWarehouseRuleEntity.class).eq(BasicWarehouseRuleEntity::getId, row.getId())
                .eq(BasicWarehouseRuleEntity::getDisabledFlag, row.getDisabledFlag()).set(BasicWarehouseRuleEntity::getDisabledFlag, disabled));
    }

    /** 执行流程：锁定规则名称记录 -> 校验版本 -> 按版本逻辑删除。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_WAREHOUSE_RULE_VALUE,
            action = DataChangeLogActionEnum.DELETE, targetDataId = "#input.id", operation = "删除默认仓库规则")
    public void delete(BasicWarehouseRuleUpdateDTO.Status input) {
        // 删除与停用复用相同的引用校验。
        log.info("默认仓库规则 - 删除, id: {}", input.getId());
        var row = lock(input.getId(), input.getVersion());
        requireOwner(row.getWarehouseId());
        persist(row, new BasicWarehouseRuleEntity(), Wrappers.lambdaUpdate(BasicWarehouseRuleEntity.class).eq(BasicWarehouseRuleEntity::getId, row.getId())
                .set(BasicWarehouseRuleEntity::getDeleted, true));
    }

    /** 执行流程：绑定旧版本 -> 复核会话和范围 -> 检查受影响行数及唯一约束。 */
    private void persist(BasicWarehouseRuleEntity current, BasicWarehouseRuleEntity patch, LambdaUpdateWrapper<BasicWarehouseRuleEntity> update) {
        // 带实体更新触发乐观锁和审计字段填充。
        patch.setVersion(current.getVersion());
        RequestUtil.verifyCurrentSession();
        try {
            if (!super.update(patch, update)) {
                throw failure(UserErrorCode.AUTHORIZATION_CONFLICT, "记录已变更，请刷新", current.getId());
            }
        } catch (DuplicateKeyException duplicate) {
            throw failure(UserErrorCode.PARAM_ERROR, "规则名称已存在", current.getId());
        }
    }

    /** 执行流程：验证跨字段条件 -> 不满足时返回业务错误并回滚。 */
    private static void check(boolean valid, String message) {
        if (!valid) throw failure(UserErrorCode.PARAM_ERROR, message, null);
    }

    /**
     * 统一记录并构造业务拒绝。
     *
     * 执行流程：步骤一 -> 按项目错误码构造异常 -> 步骤二 -> 仅记录定位主键后返回异常。
     *
     * @param code 业务错误类别
     * @param reason 可公开的提示
     * @param id 定位标识，未分配时为空
     * @return 供抛出的业务异常
     */
    private static BusinessException failure(UserErrorCode code, String reason, Long id) {
        // 消息中不包含用户提交的档案原值或越界记录信息。
        BusinessException error = new BusinessException(code, reason);
        // 调用点抛出此异常，触发整体回滚。
        log.error("默认仓库规则 - 操作被拒绝, id: {}", id, error);
        return error;
    }

    /** 动态字段批量更新与普通编辑共用锁和原仓操作权限，未通过时不写扩展值。 */
    public void verifyExtensionUpdate(Long id, Integer version) {
        // 调用方已持有业务更新事务。
        var rule = lock(id, version);
        requireOwner(rule.getWarehouseId());
    }

    /** 执行流程：检查来源访问权 -> 检查请求中对应关联是否可显示，不转发隐藏的历史键。 */
    public BasicWarehouseRuleVO webhook(Long id, Set<String> paths) {
        // 目标名单与原字段映射权限由通知网关负责；本处复核被引用档案。
        require(StpAdminUtil.hasPermission("basic:warehouseRule:query"));
        var row = queryDetail(id);
        for (var path : paths) {
            switch (path) {
                case "warehouseId", "warehouseName" -> require(fields.canView(RESOURCE, "warehouseId")
                        && canWarehouse() && row.getWarehouseName() != null);
                case "categoryId", "categoryName" -> require(fields.canView(RESOURCE, "categoryId")
                        && canCategory() && row.getCategoryName() != null);
                case "departmentId", "departmentName" -> require(fields.canView(RESOURCE, "departmentId")
                        && canDepartment() && row.getDepartmentName() != null);
                default -> { /* 非关联属性由公共字段映射处理。 */ }
            }
        }
        return row;
    }

    /** 权限或范围不足时不泄露目标单号及来源键。 */
    private static void require(boolean valid) {
        if (!valid) throw failure(UserErrorCode.NO_PERMISSION, "请检查关联档案查询、字段和仓库范围权限", null);
    }

    /** 部门名称仅受档案查询权限制。 */
    private boolean canDepartment() {
        return StpAdminUtil.hasPermission("system:department:query");
    }

    /** 分类编码和名称一起使用，需要同时可读。 */
    private boolean canCategory() {
        return StpAdminUtil.hasPermission("material:category:query")
                && fields.canView("materialCategory", "code") && fields.canView("materialCategory", "name");
    }

    /** 所有仓库标签只允许由可读的编码和名称组成。 */
    private boolean canWarehouse() {
        return StpAdminUtil.hasPermission("basic:warehouse:query")
                && fields.canView("basicWarehouse", "code") && fields.canView("basicWarehouse", "name");
    }

    /** 查询公司内未删除部门的必要字段。 */
    private LambdaQueryWrapper<DepartmentEntity> departmentQuery() {
        return Wrappers.lambdaQuery(DepartmentEntity.class)
                .select(DepartmentEntity::getId, DepartmentEntity::getDepartmentName)
                .eq(DepartmentEntity::getDeleted, 0);
    }

    /** 新建及选项要求启用分类，历史资料可回显已停用标签。 */
    private LambdaQueryWrapper<MaterialCategoryEntity> categoryQuery(boolean active) {
        return Wrappers.lambdaQuery(MaterialCategoryEntity.class)
                .select(MaterialCategoryEntity::getId, MaterialCategoryEntity::getCode, MaterialCategoryEntity::getName)
                .eq(active, MaterialCategoryEntity::getDisabledFlag, false);
    }

    /** 仅操作范围内的启用仓可以推荐或写入，历史只需当前查看权。 */
    private LambdaQueryWrapper<BasicWarehouseEntity> warehouseQuery(boolean writing) {
        // 无可操作仓时禁止退化成查询全公司。
        var scope = resolver.resolve(writing ? DataScopeTypeEnum.WAREHOUSE_OPERATE : DataScopeTypeEnum.WAREHOUSE_QUERY);
        var query = Wrappers.lambdaQuery(BasicWarehouseEntity.class)
                .select(BasicWarehouseEntity::getId, BasicWarehouseEntity::getCode, BasicWarehouseEntity::getName)
                .isNotNull(BasicWarehouseEntity::getParentId)
                .eq(writing, BasicWarehouseEntity::getEnabled, true);
        if (scope.kind() == ResolvedDataScope.Kind.ALL) return query;
        if (scope.kind() != ResolvedDataScope.Kind.WAREHOUSES || scope.warehouseIds().isEmpty()) {
            return query.isNull(BasicWarehouseEntity::getId);
        }
        return query.in(BasicWarehouseEntity::getId, scope.warehouseIds());
    }

    /** 规则操作须复核所涉及的新旧仓范围。 */
    private void requireOwner(Long id) {
        require(canWarehouse());
        var scope = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE);
        require(scope.kind() == ResolvedDataScope.Kind.ALL
                || scope.kind() == ResolvedDataScope.Kind.WAREHOUSES && scope.warehouseIds().contains(id));
    }

    /** 关联筛选先核对来源权限，避免从总数推断其他仓库。 */
    private void verifyFilters(BasicWarehouseRuleQueryDTO input) {
        if (input.getWarehouseId() != null) {
            require(fields.canView(RESOURCE, "warehouseId") && canWarehouse()
                    && warehouses.selectOne(warehouseQuery(false).eq(BasicWarehouseEntity::getId, input.getWarehouseId())) != null);
        }
        if (input.getDepartmentId() != null) require(fields.canView(RESOURCE, "departmentId") && canDepartment());
        if (input.getCategoryId() != null) require(fields.canView(RESOURCE, "categoryId") && canCategory());
    }

    /** 建档/编辑/启用时，锁定并校验有效部门、分类和业务仓；停用仓只允许保留历史或换仓。 */
    private void validate(BasicWarehouseRuleEntity row, BasicWarehouseRuleEntity old) {
        // 规则不可清除核心条件，优先级缺省只在新增处理。
        check(row.getName() != null && row.getWarehouseId() != null && row.getPriority() != null,
                "请填写规则名称、默认仓库及优先级");
        var usage = WarehouseUsage.of(row.getBusiness(), false);
        if (old != null) requireOwner(old.getWarehouseId());
        requireOwner(row.getWarehouseId());
        if (old != null && old.getDepartmentId() != null && !old.getDepartmentId().equals(row.getDepartmentId())) {
            require(canDepartment());
        }
        if (old != null && old.getCategoryId() != null && !old.getCategoryId().equals(row.getCategoryId())) {
            require(canCategory());
        }
        // 共享锁保护所有新引用，不允许以停用仓新建规则。
        var locked = warehouses.shareByIds(List.of(row.getWarehouseId()));
        check(!locked.isEmpty() && locked.getFirst().getParentId() != null && Boolean.TRUE.equals(locked.getFirst().getEnabled()),
                "请选择启用的业务仓库");
        if (row.getDepartmentId() != null) {
            require(canDepartment());
            check(departments.selectOne(departmentQuery().eq(DepartmentEntity::getId, row.getDepartmentId())
                    .last("FOR SHARE")) != null, "请选择有效部门");
        }
        // 分类条件只用于选仓时已知物料的业务。
        String goods = null;
        if (row.getCategoryId() != null) {
            require(canCategory());
            check(usage.acceptsCategory(), "此业务不能设置物料分类");
            var accessory = super.baseMapper.activeCategoryAccessory(row.getCategoryId(), true);
            check(accessory != null, "请选择已启用的物料分类和类型");
            goods = accessory ? "accessory" : "fabric";
        }
        WarehouseUsage.check(locked.getFirst().getType(), usage.name(), goods);
    }

    /** 选项同时校验目标字段授权和来源权限，按业务类型收窄有效仓库。 */
    public List<SelectOptionVO> queryOptions(BasicWarehouseRuleQueryDTO.Options input) {
        // 新增可写但不可查看历史的账号仍可选用已获来源授权的资料。
        var field = input.getField();
        var filter = Boolean.TRUE.equals(input.getFilter());
        require(fields.canView(RESOURCE, field) || !filter && (fields.canEdit(RESOURCE, field)
                || fields.canEdit(RESOURCE + "Create", field)));
        var usage = StringUtils.isBlank(input.getBusiness()) ? null : WarehouseUsage.of(input.getBusiness(), false);
        var selected = input.getSelectedId();
        var keyword = StringUtils.stripToNull(input.getKeyword());
        return switch (field) {
            case "warehouseId" -> {
                require(canWarehouse());
                // 搜索时仍保留有效选中项，但不能通过 selectedId 绕过范围和类型条件。
                var q = warehouseQuery(!filter)
                        .and(keyword != null, or -> or.like(BasicWarehouseEntity::getCode, keyword)
                                .or().like(BasicWarehouseEntity::getName, keyword)
                                .or(selected != null).eq(selected != null, BasicWarehouseEntity::getId, selected))
                        .orderByAsc(BasicWarehouseEntity::getSortOrder)
                        .orderByDesc(BasicWarehouseEntity::getCreateTime, BasicWarehouseEntity::getId);
                if (!filter && usage != null) {
                    // 分类确定后只推荐对应仓库。来源不可用时不得放宽到全仓。
                    String goods = null;
                    if (input.getCategoryId() != null) {
                        require(canCategory() && (fields.canView(RESOURCE, "categoryId")
                                || fields.canEdit(RESOURCE + "Create", "categoryId") || fields.canEdit(RESOURCE, "categoryId")));
                        if (!usage.acceptsCategory()) yield List.of();
                        var accessory = super.baseMapper.activeCategoryAccessory(input.getCategoryId(), false);
                        if (accessory == null) yield List.of();
                        goods = accessory ? "accessory" : "fabric";
                    }
                    var types = WarehouseUsage.types(usage.name(), goods);
                    if (types.isEmpty()) yield List.of();
                    q.in(BasicWarehouseEntity::getType, types);
                }
                yield warehouses.selectList(q).stream()
                        .map(x -> new SelectOptionVO(x.getId(), x.getCode() + " · " + x.getName())).toList();
            }
            case "departmentId" -> {
                require(canDepartment());
                var q = departmentQuery()
                        .and(keyword != null, or -> or.like(DepartmentEntity::getDepartmentName, keyword)
                                .or(selected != null).eq(selected != null, DepartmentEntity::getId, selected))
                        .orderByAsc(DepartmentEntity::getSort).orderByDesc(DepartmentEntity::getCreateTime, DepartmentEntity::getId);
                yield departments.selectList(q).stream()
                        .map(x -> new SelectOptionVO(x.getId(), x.getDepartmentName())).toList();
            }
            case "categoryId" -> {
                require(canCategory());
                if (filter) {
                    // 可见的历史分类仍可作为条件，不能借此绕过保存时的启用状态复核。
                    var q = categoryQuery(false)
                            .and(keyword != null, or -> or.like(MaterialCategoryEntity::getCode, keyword)
                                    .or().like(MaterialCategoryEntity::getName, keyword)
                                    .or(selected != null).eq(selected != null, MaterialCategoryEntity::getId, selected))
                            .orderByAsc(MaterialCategoryEntity::getSortOrder)
                            .orderByDesc(MaterialCategoryEntity::getCreateTime, MaterialCategoryEntity::getId);
                    yield categories.selectList(q).stream()
                            .map(x -> new SelectOptionVO(x.getId(), x.getCode() + " · " + x.getName())).toList();
                }
                if (usage != null && !usage.acceptsCategory()) yield List.of();
                // 固定面辅料业务使用与档案一致的分类口径。
                yield super.baseMapper.categoryOptions(selected, keyword, usage == null ? null : usage.getGoods());
            }
            default -> throw failure(UserErrorCode.PARAM_ERROR, "未知规则选项", null);
        };
    }

    /** 根据固定业务映射校验使用方，不要求仓管员拥有配置规则的权限。 */
    private boolean applicable(WarehouseUsage usage) {
        // 仅限实际使用仓库的单据。调入与调出共用调拨单访问权，仓库字段分别判断。
        String kind = usage == WarehouseUsage.transferin ? "transfer" : usage.name();
        String module = switch (usage) {
            case receipt -> "supply";
            case fabricpick, accessorypick, fabricissue, accessoryissue, buyin, processin, fabricin, accessoryin -> "cooperation";
            default -> "stock";
        };
        var resource = module + StringUtils.capitalize(kind);
        var field = usage == WarehouseUsage.transferin ? "targetWarehouseId" : "warehouseId";
        return StpAdminUtil.hasPermission(module + ":" + kind + ":query") && fields.canView(resource, field);
    }

    /** 只接受业务类型匹配、本人可读的物料。来源范围用原始权限，不借关联只读授权写业务。 */
    private MaterialItemEntity sourceMaterial(Long id) {
        // 面料与辅料有独立查询权限和记录范围，主键不可作为跨模块选取凭证。
        for (var type : MaterialArchive.values()) {
            if (!StpAdminUtil.hasPermission(type.permission + "query")
                    || !fields.canView(type.resource, "name") || !fields.canView(type.resource, "code")) continue;
            var query = Wrappers.lambdaQuery(MaterialItemEntity.class)
                    .select(MaterialItemEntity::getCategoryId, MaterialItemEntity::getAccessoryFlag)
                    .eq(MaterialItemEntity::getId, id).eq(MaterialItemEntity::getDisabledFlag, false)
                    .eq(MaterialItemEntity::getAccessoryFlag, type.accessory());
            var row = materials.selectOne(scopes.query(query, type.scope, MaterialItemEntity::getDepartmentId));
            if (row == null) continue;
            // 无分类权限仅匹配不限定分类的规则，不得借推荐返回间接披露分类。
            if (!canCategory() || !fields.canView(type.resource, "categoryId")
                    || row.getCategoryId() == null
                    || super.baseMapper.activeCategoryAccessory(row.getCategoryId(), false) == null) {
                row.setCategoryId(null);
            }
            return row;
        }
        return null;
    }

    /** 执行流程：核对调用方 -> 解析真实商品 -> 仅从可操作仓中取一项。无可用规则时返回空集合。 */
    public List<SelectOptionVO> recommend(BasicWarehouseRuleQueryDTO.Recommendation input) {
        var usage = WarehouseUsage.of(input.getBusiness(), false);
        if (!canWarehouse() || !applicable(usage)) return List.of();
        // 采购行只能用于采购收货，不允许另传物料篡改分类。
        Long materialId = input.getMaterialId();
        if (input.getPurchaseId() != null) {
            if (usage != WarehouseUsage.receipt || materialId != null || !fields.canView("supplyReceipt", "purchaseId")) {
                return List.of();
            }
            materialId = supply.getObject().purchaseMaterial(input.getPurchaseId());
            if (materialId == null) return List.of();
        }
        Long category = null;
        String goods = input.getGoods();
        if (materialId != null) {
            var item = sourceMaterial(materialId);
            if (item == null) return List.of();
            goods = Boolean.TRUE.equals(item.getAccessoryFlag()) ? "accessory" : "fabric";
            if (usage.acceptsCategory()) category = item.getCategoryId();
        }
        // 当前身份决定部门与仓库权限。仅对高优先级无权访问的规则跳过，继续查找可用的后备规则。
        return super.baseMapper.recommend(usage.name(), RequestUtil.getRequestUser().getDepartmentId(), category,
                WarehouseUsage.types(usage.name(), goods), resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE));
    }

    /** 导入候选使用原编码精确匹配，同名部门不允许猜测。 */
    Map<String, Long> importReferences(String field, Set<String> keys) {
        if (keys.isEmpty()) return Map.of();
        return switch (field) {
            case "warehouseId" -> {
                require(canWarehouse());
                yield warehouses.selectList(warehouseQuery(true).in(BasicWarehouseEntity::getCode, keys)).stream()
                        .collect(Collectors.toMap(BasicWarehouseEntity::getCode, BasicWarehouseEntity::getId));
            }
            case "departmentId" -> {
                require(canDepartment());
                var matches = departments.selectList(departmentQuery().in(DepartmentEntity::getDepartmentName, keys)).stream()
                        .collect(Collectors.groupingBy(DepartmentEntity::getDepartmentName));
                yield matches.entrySet().stream().filter(entry -> entry.getValue().size() == 1)
                        .collect(Collectors.toMap(Map.Entry::getKey, entry -> entry.getValue().getFirst().getId()));
            }
            case "categoryId" -> {
                require(canCategory());
                yield categories.selectList(categoryQuery(true).in(MaterialCategoryEntity::getCode, keys)).stream()
                        .collect(Collectors.toMap(MaterialCategoryEntity::getCode, MaterialCategoryEntity::getId));
            }
            default -> throw failure(UserErrorCode.PARAM_ERROR, "未知导入列", null);
        };
    }

    /** 批内只检查本次名称是否已占用，不加载其他规则的关联资料。 */
    Set<String> occupiedNames(Set<String> names) {
        if (names.isEmpty()) return Set.of();
        return super.list(Wrappers.lambdaQuery(BasicWarehouseRuleEntity.class)
                        .select(BasicWarehouseRuleEntity::getName).in(BasicWarehouseRuleEntity::getName, names)).stream()
                .map(BasicWarehouseRuleEntity::getName).collect(Collectors.toSet());
    }


    /** 受控固定列与按同一批主键展开的可见动态字段。 */
    public record ExportData(List<BasicWarehouseRuleExcelVO> rows, List<ExcelUtil.DynamicColumn> columns) {}

    /** 复用列表筛选和来源权限，最终列在 ExcelUtil 写流前再次裁剪。 */
    public ExportData exportRows(BasicWarehouseRuleQueryDTO query) {
        verifyFilters(query);
        var rows = views(super.list(pageFields.restrict(query.toWrapper(), "basicWarehouseRule", query.getExtensionFilter())), false);
        var fixed = rows.stream().map(v -> {
            var row = new BasicWarehouseRuleExcelVO();
            row.setName(v.getName());
            row.setBusiness(WarehouseUsage.of(v.getBusiness(), false).getDesc());
            row.setDepartmentName(v.getDepartmentName());
            row.setCategoryName(v.getCategoryName());
            row.setWarehouseName(v.getWarehouseName());
            row.setPriority(v.getPriority().toString());
            row.setRemark(v.getRemark());
            row.setDisabledFlag(Boolean.TRUE.equals(v.getDisabledFlag()) ? "是" : "否");
            return row;
        }).toList();
        // 只按查询结果的主键加载扩展值；不向导出固定列追加内部主键。
        var dynamic = pageFields.schema(RESOURCE).fields().stream().filter(v -> !v.field().detail()).toList();
        if (dynamic.isEmpty()) return new ExportData(fixed, List.of());
        var entries = rows.stream().map(v -> {
            var entry = new PageRecords.Entry();
            entry.setId(v.getId());
            return entry;
        }).toList();
        pageFields.fill(RESOURCE, entries);
        var columns = dynamic.stream().map(v -> new ExcelUtil.DynamicColumn(
                v.field().name() + " [" + v.field().code() + "]", entries.stream().<Object>map(entry ->
                        PageWorkbook.display(v, entry.getExtensions().get(v.field().code()))).toList())).toList();
        return new ExportData(fixed, columns);
    }

    /** 批量导入在单一事务内通过代理逐条复核来源、权限和动态字段。 */

    @Transactional(rollbackFor = Exception.class)
    public void saveImported(List<BasicWarehouseRuleAddDTO> prepared) {
        prepared.forEach(self.getObject()::create);
    }
}
