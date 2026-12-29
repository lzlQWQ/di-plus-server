package com.diluxue.diplus.boot.module.business.aps.period.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.context.AuditContext;
import com.diluxue.diplus.base.module.support.audit.context.AuditContextHolder;
import com.diluxue.diplus.base.module.support.audit.event.AuditChangeSourceTypeEnum;
import com.diluxue.diplus.base.module.support.audit.event.AuditFieldChange;
import com.diluxue.diplus.base.module.support.audit.event.DataChangeAuditEventCommand;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.aps.node.dao.ApsNodeDao;
import com.diluxue.diplus.boot.module.business.aps.node.domain.entity.ApsNodeEntity;
import com.diluxue.diplus.boot.module.business.aps.node.domain.vo.ApsNodeVO;
import com.diluxue.diplus.boot.module.business.aps.node.service.ApsNodeService;
import com.diluxue.diplus.boot.module.business.aps.period.dao.ApsPeriodDao;
import com.diluxue.diplus.boot.module.business.aps.period.domain.dto.ApsPeriodActionDTO;
import com.diluxue.diplus.boot.module.business.aps.period.domain.dto.ApsPeriodAddDTO;
import com.diluxue.diplus.boot.module.business.aps.period.domain.dto.ApsPeriodRowDTO;
import com.diluxue.diplus.boot.module.business.aps.period.domain.dto.ApsPeriodUpdateDTO;
import com.diluxue.diplus.boot.module.business.aps.period.domain.dto.query.ApsPeriodQueryDTO;
import com.diluxue.diplus.boot.module.business.aps.period.domain.entity.ApsPeriodEntity;
import com.diluxue.diplus.boot.module.business.aps.period.domain.vo.ApsPeriodExcelVO;
import com.diluxue.diplus.boot.module.business.aps.period.domain.vo.ApsPeriodRowVO;
import com.diluxue.diplus.boot.module.business.aps.period.domain.vo.ApsPeriodVO;
import com.diluxue.diplus.boot.module.business.aps.period.service.ApsPeriodService;
import com.diluxue.diplus.boot.module.business.aps.workflow.dao.ApsWorkflowDao;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.entity.ApsWorkflowEntity;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.vo.ApsWorkflowVO;
import com.diluxue.diplus.boot.module.business.aps.workflow.service.ApsWorkflowService;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.product.category.dao.ProductCategoryDao;
import com.diluxue.diplus.boot.module.business.product.category.domain.entity.ProductCategoryEntity;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 排产档案生产周期核心业务服务实现。
 *
 * <p>集中维护生产周期主档、款号分类多选关系、周期节点参数与类型 7 子流程子节点参数：
 * 实现普通节点默认 0/1/0 与显式 0 保留、类型 7 子流程串并行汇总与主节点相差天数完整结构先算后裁、
 * 禁用态写保护与条件启禁用流转、生产订单绑定删改拦截、明细动态列同步，
 * 以及供生产订单复用的 {@link #queryForOrder(Long, boolean)} 与 {@link #matchNames(Collection)}。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ApsPeriodServiceImpl extends ServiceImpl<ApsPeriodDao, ApsPeriodEntity> implements ApsPeriodService {

    /** 统一日志业务名称。 */
    private static final String BIZ_NAME = "排产档案-生产周期";

    /** 子流程节点类型编码（7）。 */
    private static final int SUB_PROCESS_NODE_TYPE = 7;

    /** 表头枚举筛选无命中哨兵值。 */
    private static final String HEADER_NO_MATCH = "__NO_MATCH__";

    /** 导出待填行占位说明文字。 */
    private static final String TEXT_PENDING = "待填写";

    /** 明细分组标识常量。 */
    private static final String GROUP_ROWS = "rows";
    private static final String GROUP_CHILDREN = "children";

    /** 字段权限标识常量。 */
    private static final String FIELD_NAME = "name";
    private static final String FIELD_WORKFLOW_ID = "workflowId";
    private static final String FIELD_ORDER_TYPE = "orderType";
    private static final String FIELD_CATEGORY_IDS = "categoryIds";
    private static final String FIELD_DISABLED_FLAG = "disabledFlag";
    private static final String FIELD_NODE_ID = "nodeId";
    private static final String FIELD_NODE_TYPE = "nodeType";
    private static final String FIELD_SCHEDULE_TYPE = "scheduleType";
    private static final String FIELD_SORT_ORDER = "sortOrder";
    private static final String FIELD_PREVIOUS_ROW_ID = "previousRowId";
    private static final String FIELD_NEXT_ROW_ID = "nextRowId";
    private static final String FIELD_CONTROL_ROW_ID = "controlRowId";
    private static final String FIELD_END_FLAG = "endFlag";
    private static final String FIELD_READY_DAYS = "readyDays";
    private static final String FIELD_PRODUCTION_DAYS = "productionDays";
    private static final String FIELD_WARNING_DAYS = "warningDays";
    private static final String FIELD_TARGET_CAPACITY = "targetCapacity";
    private static final String FIELD_PARALLEL_FLAG = "parallelFlag";
    private static final String FIELD_SELECTED_FLAG = "selectedFlag";

    private final FieldAccess fieldAccess;
    private final DataScopeOperations dataScopeOperations;
    private final DataScopeResolver dataScopeResolver;
    private final PageDesignService pageDesignService;
    private final SnowflakeIdGenerator snowflakeIdGenerator;
    private final UserService userService;
    private final AuditEventPublisher auditEventPublisher;
    private final ApsWorkflowService apsWorkflowService;
    private final ApsWorkflowDao apsWorkflowDao;
    private final ApsNodeService apsNodeService;
    private final ApsNodeDao apsNodeDao;
    private final ProductCategoryDao productCategoryDao;
    private final TradeOrderDao tradeOrderDao;

    /**
     * 分页查询生产周期主档列表。
     *
     * <p>执行流程：步骤一 -> 校验分页参数并构造受字段权限约束的安全查询条件 ->
     * 步骤二 -> 解析周期与来源流程数据范围并执行联表分页查询 ->
     * 步骤三 -> 批量回填授权来源流程摘要、可见款号分类、动态字段与审计人姓名后返回。</p>
     *
     * @param query 分页与筛选参数
     * @return 生产周期分页视图结果
     */
    @Override
    public PageResult<ApsPeriodVO> queryPage(ApsPeriodQueryDTO query) {
        // 归一查询参数并校验正整数分页边界
        ApsPeriodQueryDTO raw = query == null ? new ApsPeriodQueryDTO() : query;
        if (raw.getPageNum() == null || raw.getPageNum() < 1 || raw.getPageSize() == null || raw.getPageSize() < 1) {
            throw businessError(UserErrorCode.PARAM_ERROR, "页码和每页条数必须为正整数", "分页查询", "page");
        }
        log.info("{} - 分页查询开始, pageNum: {}", BIZ_NAME, raw.getPageNum());
        // 校验表头筛选与排序白名单并裁剪无查看权条件
        ApsPeriodQueryDTO safeQuery = prepareSafeQuery(raw);
        // 转换 MyBatis-Plus 分页对象
        Page<ApsPeriodVO> page = PageUtil.convert2PageQuery(safeQuery);
        // 解析并绑定已授权的主档动态字段查询条件
        safeQuery.prepareFilters(pageDesignService, ApsPeriodEntity.RESOURCE, raw.getExtensionFilter());
        // 解析生产周期与来源流程读数据范围
        ResolvedDataScope periodScope = dataScopeResolver.read(DataScopeTypeEnum.APS_PERIOD);
        boolean canViewWorkflow = hasPermission(ApsWorkflowEntity.PERM_QUERY);
        ResolvedDataScope workflowScope = canViewWorkflow
                ? dataScopeResolver.read(DataScopeTypeEnum.APS_WORKFLOW) : null;
        // 执行分页查询（范围与动态条件在数据库分页前生效）
        List<ApsPeriodVO> rows = super.baseMapper.queryPage(page, safeQuery, periodScope, workflowScope, canViewWorkflow);
        if (!rows.isEmpty()) {
            // 批量回填来源流程名称与适用订单类型
            fillWorkflowSummaries(rows);
            // 批量回填当前用户可见范围内的款号分类 ID 与名称
            fillCategories(rows);
            // 批量回填主档动态字段值
            pageDesignService.fill(ApsPeriodEntity.RESOURCE, rows);
            // 批量回填审计创建人/更新人姓名（列表清除审计人主键）
            userService.fillAuditNames(rows, ApsPeriodEntity.RESOURCE, false);
        }
        return PageUtil.convert2PageResult(page, rows);
    }

    /**
     * 查询单条生产周期主档详情。
     *
     * <p>执行流程：步骤一 -> 校验主键并核验当前会话，按读范围读取周期主档 ->
     * 步骤二 -> 回填来源流程摘要、可见款号分类、主档动态字段与审计姓名 ->
     * 步骤三 -> 具备周期明细查看权且来源流程可读时装配完整计算后的节点明细。</p>
     *
     * @param id 生产周期主键 ID
     * @return 生产周期详情视图对象
     */
    @Override
    public ApsPeriodVO queryDetail(Long id) {
        if (id == null || id <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "生产周期 ID 不合法", "查询详情", String.valueOf(id));
        }
        log.info("{} - 查询详情, periodId: {}", BIZ_NAME, id);
        // 核验当前登录会话有效，避免撤权后旧请求读到详情
        RequestUtil.verifyCurrentSession();
        // 按周期读范围加载主档实体
        ApsPeriodEntity entity = readPeriodInScope(id, "查询详情");
        // 复制固定主档属性到输出视图
        ApsPeriodVO vo = BeanUtil.copy(entity, ApsPeriodVO.class);
        // 回填来源流程摘要与款号分类
        fillWorkflowSummaries(List.of(vo));
        fillCategories(List.of(vo));
        // 回填主档动态字段值与详情态审计人信息
        pageDesignService.fill(ApsPeriodEntity.RESOURCE, List.of(vo));
        userService.fillAuditNames(List.of(vo), ApsPeriodEntity.RESOURCE, true);
        // 仅当同时具备明细查看权与来源流程访问权时装配计算明细，防止借周期越权看流程
        if (fieldAccess.canView(ApsPeriodEntity.RESOURCE, GROUP_ROWS) && canReadWorkflowEntity(entity.getWorkflowId())) {
            RowAssembly assembly = assembleRows(entity, null, null, true, false);
            vo.setWorkflowVersion(assembly.workflowVersion());
            vo.setRows(assembly.rows());
            if (fieldAccess.canView(ApsPeriodEntity.RESOURCE, GROUP_CHILDREN)) {
                vo.setChildren(assembly.flatChildren());
            }
        }
        return vo;
    }

    /**
     * 查询生产周期下拉候选选项。
     *
     * <p>执行流程：步骤一 -> 检查来源流程查询权与周期名称查看权，缺失来源查询权直接返回空 ->
     * 步骤二 -> 按周期与流程双读范围及订单类型、启用态筛选 -> 步骤三 -> 构造防泄露选项列表返回。</p>
     *
     * @param query 候选查询条件
     * @return 防泄露下拉选项列表
     */
    @Override
    public List<SelectOptionVO> queryOptions(ApsPeriodQueryDTO query) {
        // 周期候选须依赖来源流程范围与类型，缺少流程查询权时不返回候选
        if (!hasPermission(ApsWorkflowEntity.PERM_QUERY)) {
            return List.of();
        }
        boolean canViewName = fieldAccess.canView(ApsPeriodEntity.RESOURCE, FIELD_NAME);
        // 仅抽取允许的候选筛选条件，避免无名称查看权时靠关键词反推名称
        ApsPeriodQueryDTO safe = new ApsPeriodQueryDTO();
        if (query != null) {
            safe.setName(canViewName ? escapeLike(StringUtils.stripToNull(query.getName())) : null);
            safe.setOrderType(query.getOrderType());
            safe.setDisabledFlag(query.getDisabledFlag());
            safe.setOnlyEnabled(query.getOnlyEnabled());
        }
        log.info("{} - 查询下拉候选, orderType: {}", BIZ_NAME, safe.getOrderType());
        ResolvedDataScope periodScope = dataScopeResolver.read(DataScopeTypeEnum.APS_PERIOD);
        ResolvedDataScope workflowScope = dataScopeResolver.read(DataScopeTypeEnum.APS_WORKFLOW);
        // 按周期和流程双范围查询轻量候选实体
        List<ApsPeriodEntity> rows = super.baseMapper.queryOptions(safe, periodScope, workflowScope);
        List<SelectOptionVO> options = new ArrayList<>(rows.size());
        for (ApsPeriodEntity row : rows) {
            options.add(new SelectOptionVO(row.getId(), canViewName ? StringUtils.defaultString(row.getName()) : ""));
        }
        return options;
    }

    /**
     * 新建生产周期并按流程全序初始化周期节点及子节点参数。
     *
     * <p>执行流程：步骤一 -> 核验设计版本、建档部门范围、名称唯一性与非负天数 ->
     * 步骤二 -> 按固定表序锁款号分类与来源生产流程，校验流程版本与含有效主排产行 ->
     * 步骤三 -> 预检初始覆盖行（禁填只读计算列与类型 7 父行准备/生产期） ->
     * 步骤四 -> 落主表、分类关联、全量初始化周期行与子节点、主档与明细动态值后返回主键。</p>
     *
     * @param input 经过字段权限过滤的新增请求参数
     * @return 新建生产周期雪花主键 ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(
            businessType = DataChangeLogBusinessTypeEnum.APS_PERIOD_VALUE,
            action = DataChangeLogActionEnum.INSERT,
            targetDataId = "#result",
            operation = "新建生产周期"
    )
    public Long create(ApsPeriodAddDTO input) {
        if (input.getDesignRevision() != null) {
            // 共享锁核验页面设计发布版本，防止基于旧布局提交
            pageDesignService.verifyRevision(ApsPeriodEntity.RESOURCE, input.getDesignRevision());
        }
        ResolvedDataScope periodScope = dataScopeResolver.resolve(DataScopeTypeEnum.APS_PERIOD);
        // 从当前会话确定建档部门并核验写范围准入
        Long departmentId = creationDepartment(periodScope);
        // 规范化周期名称并校验非空与同公司有效唯一（包含已禁用周期）
        String name = StringUtils.stripToNull(input.getName());
        if (name == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "周期名称不能为空", "新建生产周期", "blank");
        }
        log.info("{} - 新建生产周期开始, name: {}", BIZ_NAME, name);
        assertUniqueName(name, null, "新建生产周期");

        // 校验非负整数天数配置
        int flexibleDays = input.getFlexibleDays() == null ? 0 : input.getFlexibleDays();
        assertNonNegativeDays(flexibleDays, "机动期", "新建生产周期");
        assertNonNegativeDays(input.getFabricWarningDays(), "面料入库预警周期", "新建生产周期");
        assertNonNegativeDays(input.getAccessoryWarningDays(), "辅料入库预警周期", "新建生产周期");
        assertNonNegativeDays(input.getExpiryLeadDays(), "临期天数", "新建生产周期");

        // 步骤一（表序 1）：校验并按主键升序锁定待绑定款号分类
        List<Long> uniqueCategoryIds = validateAndLockCategories(input.getCategoryIds(), "新建生产周期");

        // 步骤二（表序 2）：校验来源流程查询权并加排他锁读取完整流程结构
        requirePermission(ApsWorkflowEntity.PERM_QUERY, "缺少查询生产流程权限");
        ApsWorkflowVO workflow = apsWorkflowService.queryStructure(input.getWorkflowId(), true);
        if (input.getWorkflowVersion() != null && !Objects.equals(workflow.getVersion(), input.getWorkflowVersion())) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "来源生产流程已变更，请刷新后重试",
                    "新建生产周期", String.valueOf(input.getWorkflowId()));
        }
        // 读取当前流程全部有效流程行与子节点，确认存在有效主排产行
        List<ApsWorkflowDao.RowRecord> wfRows = apsWorkflowDao.queryRows(input.getWorkflowId());
        if (wfRows == null || wfRows.isEmpty() || !hasMainScheduleRow(wfRows) || !apsWorkflowDao.hasMainRow(input.getWorkflowId())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "所选生产流程未配置主排产节点，不能建立生产周期",
                    "新建生产周期", String.valueOf(input.getWorkflowId()));
        }
        List<Long> wfRowIds = wfRows.stream().map(ApsWorkflowDao.RowRecord::getId).toList();
        List<ApsWorkflowDao.ChildRecord> wfChildren = apsWorkflowDao.queryChildren(wfRowIds);
        // 批量读取持久化节点类型以精确识别类型 7 子流程父行
        Map<Long, Integer> nodeTypesByNodeId = loadPersistedNodeTypes(wfRows);
        // 按父行主键分组整理流程子节点
        Map<Long, List<ApsWorkflowDao.ChildRecord>> wfChildrenByRow = groupWorkflowChildren(wfChildren);
        // 预检并索引新建携带的初始行覆盖参数
        Map<Long, ApsPeriodRowDTO> overrideByWfRowId = validateInitialRowOverrides(
                input.getRows(), wfRows, wfChildrenByRow, nodeTypesByNodeId);

        // 组装周期主表持久化实体（新建固定启用 0，版本 0）
        ApsPeriodEntity entity = new ApsPeriodEntity();
        entity.setName(name);
        entity.setWorkflowId(input.getWorkflowId());
        entity.setFlexibleDays(flexibleDays);
        entity.setFabricWarningDays(input.getFabricWarningDays());
        entity.setAccessoryWarningDays(input.getAccessoryWarningDays());
        entity.setExpiryLeadDays(input.getExpiryLeadDays());
        entity.setDisabledFlag(ApsPeriodEntity.DisabledFlag.ENABLED.getValue());
        entity.setDepartmentId(departmentId);
        entity.setVersion(0);
        entity.setDeleted(DeletedEnum.NOT_DELETED.getValue());

        // 核验公司页面设计配置的主字段必填与附加规则
        pageDesignService.validateRequired(ApsPeriodEntity.RESOURCE, entity, null);
        // 写入前最后一次核验当前会话有效
        RequestUtil.verifyCurrentSession();
        try {
            if (!super.save(entity)) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "保存生产周期失败，请重试", "新建生产周期", name);
            }
        } catch (DuplicateKeyException duplicate) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "周期名称已存在", "新建生产周期", name);
        }

        Long periodId = entity.getId();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();

        // 批量落库适用款号分类关联
        if (!uniqueCategoryIds.isEmpty()) {
            List<ApsPeriodDao.CategoryRecord> catRecords = new ArrayList<>(uniqueCategoryIds.size());
            for (Long catId : uniqueCategoryIds) {
                ApsPeriodDao.CategoryRecord rec = new ApsPeriodDao.CategoryRecord();
                rec.setId(snowflakeIdGenerator.nextLongId());
                rec.setPeriodId(periodId);
                rec.setCategoryId(catId);
                catRecords.add(rec);
            }
            super.baseMapper.insertCategories(catRecords, operatorId, now);
        }

        // 按流程全量行与子节点初始化 aps_period_row 与 aps_period_child，并合入合法覆盖值
        List<ApsPeriodDao.RowRecord> rowsToInsert = new ArrayList<>(wfRows.size());
        List<ApsPeriodDao.ChildRecord> childrenToInsert = new ArrayList<>();
        List<DetailColumn> rowExtCarriers = new ArrayList<>(wfRows.size());
        List<Long> rowOldKeys = new ArrayList<>(wfRows.size());
        List<Long> rowNewKeys = new ArrayList<>(wfRows.size());
        List<DetailColumn> childExtCarriers = new ArrayList<>();
        List<Long> childOldKeys = new ArrayList<>();
        List<Long> childNewKeys = new ArrayList<>();

        for (ApsWorkflowDao.RowRecord wfRow : wfRows) {
            boolean isSubProcess = isSubProcessNode(nodeTypesByNodeId.get(wfRow.getNodeId()));
            ApsPeriodRowDTO override = overrideByWfRowId.get(wfRow.getId());
            ApsPeriodDao.RowRecord rowRecord = buildInitialPeriodRow(periodId, wfRow.getId(), isSubProcess, override);
            rowsToInsert.add(rowRecord);

            ApsPeriodRowDTO rowCarrier = new ApsPeriodRowDTO();
            rowCarrier.setRowExtensions(override == null ? null : override.getRowExtensions());
            rowExtCarriers.add(rowCarrier);
            rowOldKeys.add(null);
            rowNewKeys.add(rowRecord.getId());

            if (isSubProcess) {
                List<ApsWorkflowDao.ChildRecord> subList = wfChildrenByRow.getOrDefault(wfRow.getId(), List.of());
                Map<Long, ApsPeriodRowDTO.Child> childOverrideMap = indexChildOverrides(override);
                for (ApsWorkflowDao.ChildRecord wfChild : subList) {
                    ApsPeriodRowDTO.Child cOverride = childOverrideMap.get(wfChild.getId());
                    ApsPeriodDao.ChildRecord childRecord = buildInitialPeriodChild(rowRecord.getId(), wfChild.getId(), cOverride);
                    childrenToInsert.add(childRecord);

                    ApsPeriodRowDTO.Child childCarrier = new ApsPeriodRowDTO.Child();
                    childCarrier.setRowExtensions(cOverride == null ? null : cOverride.getRowExtensions());
                    childExtCarriers.add(childCarrier);
                    childOldKeys.add(null);
                    childNewKeys.add(childRecord.getId());
                }
            }
        }

        // 批量落库周期行与周期子节点参数
        super.baseMapper.insertRows(rowsToInsert, operatorId, now);
        if (!childrenToInsert.isEmpty()) {
            super.baseMapper.insertChildren(childrenToInsert, operatorId, now);
        }

        // 保存主档与两类明细动态字段值（新建时无 extensions 亦会校验必填动态项）
        pageDesignService.save(ApsPeriodEntity.RESOURCE, periodId, input.getExtensions(), true);
        pageDesignService.saveRows(ApsPeriodEntity.RESOURCE, periodId, GROUP_ROWS, rowExtCarriers, rowOldKeys, rowNewKeys, true);
        if (!childExtCarriers.isEmpty()) {
            pageDesignService.saveRows(ApsPeriodEntity.RESOURCE, periodId, GROUP_CHILDREN,
                    childExtCarriers, childOldKeys, childNewKeys, true);
        }

        log.info("{} - 新建生产周期成功, periodId: {}", BIZ_NAME, periodId);
        return periodId;
    }

    /**
     * 编辑生产周期主档（差异更新标量字段、款号分类增删项与主档动态字段）。
     *
     * <p>执行流程：步骤一 -> 校验设计版本及款号分类增删互斥无重复 ->
     * 步骤二 -> 按固定表序锁所涉款号分类、潜在新流程与目标生产周期，核验版本、范围与启用态 ->
     * 步骤三 -> 合并有权标量差异，拦截破坏配置或订单引用的更换流程 ->
     * 步骤四 -> 仅实际变化时落库标量、分类关联与动态字段并推进版本号。</p>
     *
     * @param input 经过字段权限过滤的编辑请求参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(
            businessType = DataChangeLogBusinessTypeEnum.APS_PERIOD_VALUE,
            action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#args[0].id",
            operation = "编辑生产周期"
    )
    public void update(ApsPeriodUpdateDTO input) {
        Long periodId = input.getId();
        if (input.getDesignRevision() != null) {
            pageDesignService.verifyRevision(ApsPeriodEntity.RESOURCE, input.getDesignRevision());
        }
        log.info("{} - 编辑生产周期开始, periodId: {}", BIZ_NAME, periodId);

        // 先校验款号分类增删列表无重复且无同键同时增删
        List<Long> addedCatIds = extractDistinctCheckedIds(input.getAddedCategoryIds(), "新增款号分类", "编辑生产周期");
        List<Long> removedCatIds = extractDistinctCheckedIds(input.getRemovedCategoryIds(), "移除款号分类", "编辑生产周期");
        assertNoOverlap(addedCatIds, removedCatIds, "同一款号分类不能同时新增和移除", "编辑生产周期");

        // 表序 1：锁定所有涉及新增或移除的款号分类，校验查询权与可见范围
        if (!addedCatIds.isEmpty() || !removedCatIds.isEmpty()) {
            List<Long> allCatIds = new ArrayList<>(addedCatIds.size() + removedCatIds.size());
            allCatIds.addAll(addedCatIds);
            allCatIds.addAll(removedCatIds);
            validateAndLockCategories(allCatIds, "编辑生产周期");
        }

        // 表序 2：若本次可能更换流程，先轻读旧 workflowId 判断是否需要按表序提前锁新流程
        ApsWorkflowVO lockedNextWorkflow = null;
        if (fieldAccess.submitted(input, FIELD_WORKFLOW_ID) && input.getWorkflowId() != null) {
            ApsPeriodEntity peek = super.getById(periodId);
            if (peek != null && !Objects.equals(peek.getWorkflowId(), input.getWorkflowId())) {
                requirePermission(ApsWorkflowEntity.PERM_QUERY, "缺少查询生产流程权限");
                lockedNextWorkflow = apsWorkflowService.queryStructure(input.getWorkflowId(), true);
            }
        }

        // 表序 3：锁定目标生产周期并核验写范围与乐观锁版本
        ResolvedDataScope periodScope = dataScopeResolver.resolve(DataScopeTypeEnum.APS_PERIOD);
        ApsPeriodEntity current = lockAndCheckPeriod(periodId, input.getVersion(), periodScope, "编辑生产周期");
        // 禁用态周期仅可查看或恢复启用，拒绝编辑主档
        if (current.isDisabled()) {
            throw businessError(UserErrorCode.PARAM_ERROR, "已禁用的生产周期不允许编辑，请先恢复启用",
                    "编辑生产周期", String.valueOf(periodId));
        }

        // 合并锁后原值与本次有权提交的标量字段
        ApsPeriodUpdateDTO original = BeanUtil.copy(current, ApsPeriodUpdateDTO.class);
        ApsPeriodUpdateDTO merged = fieldAccess.merge(original, input);

        String nextName = StringUtils.stripToNull(merged.getName());
        if (nextName == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "周期名称不能为空", "编辑生产周期", String.valueOf(periodId));
        }
        if (!Objects.equals(nextName, current.getName())) {
            assertUniqueName(nextName, periodId, "编辑生产周期");
        }

        Long nextWorkflowId = merged.getWorkflowId() == null ? current.getWorkflowId() : merged.getWorkflowId();
        Integer nextFlexible = merged.getFlexibleDays() == null ? current.getFlexibleDays() : merged.getFlexibleDays();
        Integer nextFabricWarn = fieldAccess.submitted(input, "fabricWarningDays")
                ? merged.getFabricWarningDays() : current.getFabricWarningDays();
        Integer nextAccessoryWarn = fieldAccess.submitted(input, "accessoryWarningDays")
                ? merged.getAccessoryWarningDays() : current.getAccessoryWarningDays();
        Integer nextExpiryLead = fieldAccess.submitted(input, "expiryLeadDays")
                ? merged.getExpiryLeadDays() : current.getExpiryLeadDays();

        assertNonNegativeDays(nextFlexible, "机动期", "编辑生产周期");
        assertNonNegativeDays(nextFabricWarn, "面料入库预警周期", "编辑生产周期");
        assertNonNegativeDays(nextAccessoryWarn, "辅料入库预警周期", "编辑生产周期");
        assertNonNegativeDays(nextExpiryLead, "临期天数", "编辑生产周期");

        // 更换流程严格保护：不得按位置搬用旧参数，存在订单引用或已有参数配置一律拒绝
        boolean workflowChanged = !Objects.equals(nextWorkflowId, current.getWorkflowId());
        if (workflowChanged) {
            if (tradeOrderDao.referencesPeriod(periodId)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "该生产周期已被生产订单绑定，不能更换生产流程",
                        "编辑生产周期", String.valueOf(periodId));
            }
            if (super.baseMapper.existsAnyRowOrChild(periodId)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "当前生产周期已存在节点参数配置，不能直接更换生产流程",
                        "编辑生产周期", String.valueOf(periodId));
            }
            if (lockedNextWorkflow == null || !Objects.equals(lockedNextWorkflow.getId(), nextWorkflowId)) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "来源生产流程状态已变化，请刷新后重试",
                        "编辑生产周期", String.valueOf(periodId));
            }
            if (input.getWorkflowVersion() != null
                    && !Objects.equals(lockedNextWorkflow.getVersion(), input.getWorkflowVersion())) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "来源生产流程已变更，请刷新后重试",
                        "编辑生产周期", String.valueOf(nextWorkflowId));
            }
            if (!apsWorkflowDao.hasMainRow(nextWorkflowId)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "所选生产流程未配置主排产节点",
                        "编辑生产周期", String.valueOf(nextWorkflowId));
            }
        }

        // 计算款号分类增删真实差异，保留未提交与受限的既有分类关联
        List<ApsPeriodDao.CategoryRecord> existingCats = super.baseMapper.queryCategories(List.of(periodId));
        Set<Long> existingCatSet = existingCats == null ? Set.of()
                : existingCats.stream().map(ApsPeriodDao.CategoryRecord::getCategoryId).collect(Collectors.toSet());
        List<Long> catsToInsert = addedCatIds.stream().filter(id -> !existingCatSet.contains(id)).toList();
        List<Long> catsToDelete = removedCatIds.stream().filter(existingCatSet::contains).toList();
        boolean categoriesChanged = !catsToInsert.isEmpty() || !catsToDelete.isEmpty();

        // 组装实际变化的标量更新列（可空列显式置 NULL）
        LambdaUpdateWrapper<ApsPeriodEntity> updateWrapper = Wrappers.lambdaUpdate(ApsPeriodEntity.class)
                .eq(ApsPeriodEntity::getId, periodId);
        boolean scalarChanged = false;
        if (!Objects.equals(nextName, current.getName())) {
            updateWrapper.set(ApsPeriodEntity::getName, nextName);
            scalarChanged = true;
        }
        if (workflowChanged) {
            updateWrapper.set(ApsPeriodEntity::getWorkflowId, nextWorkflowId);
            scalarChanged = true;
        }
        if (!Objects.equals(nextFlexible, current.getFlexibleDays())) {
            updateWrapper.set(ApsPeriodEntity::getFlexibleDays, nextFlexible);
            scalarChanged = true;
        }
        if (!Objects.equals(nextFabricWarn, current.getFabricWarningDays())) {
            updateWrapper.set(ApsPeriodEntity::getFabricWarningDays, nextFabricWarn);
            scalarChanged = true;
        }
        if (!Objects.equals(nextAccessoryWarn, current.getAccessoryWarningDays())) {
            updateWrapper.set(ApsPeriodEntity::getAccessoryWarningDays, nextAccessoryWarn);
            scalarChanged = true;
        }
        if (!Objects.equals(nextExpiryLead, current.getExpiryLeadDays())) {
            updateWrapper.set(ApsPeriodEntity::getExpiryLeadDays, nextExpiryLead);
            scalarChanged = true;
        }

        if (scalarChanged) {
            ApsPeriodEntity nextEntity = BeanUtil.copy(current, ApsPeriodEntity.class);
            nextEntity.setName(nextName);
            nextEntity.setWorkflowId(nextWorkflowId);
            nextEntity.setFlexibleDays(nextFlexible);
            nextEntity.setFabricWarningDays(nextFabricWarn);
            nextEntity.setAccessoryWarningDays(nextAccessoryWarn);
            nextEntity.setExpiryLeadDays(nextExpiryLead);
            pageDesignService.validateRequired(ApsPeriodEntity.RESOURCE, nextEntity, current);
        }

        // 保存主档动态字段增量变化
        boolean extensionsChanged = input.getExtensions() != null
                && pageDesignService.save(ApsPeriodEntity.RESOURCE, periodId, input.getExtensions(), false);

        if (!scalarChanged && !categoriesChanged && !extensionsChanged) {
            log.info("{} - 编辑生产周期无实际变更，直接返回, periodId: {}", BIZ_NAME, periodId);
            return;
        }

        // 写库前复核当前会话
        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();

        if (scalarChanged) {
            ApsPeriodEntity patch = new ApsPeriodEntity();
            patch.setVersion(current.getVersion());
            try {
                boolean updated = super.update(patch,
                        dataScopeOperations.update(updateWrapper, DataScopeTypeEnum.APS_PERIOD, ApsPeriodEntity::getDepartmentId));
                if (!updated) {
                    throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "生产周期数据已变更，请刷新后重试",
                            "编辑生产周期", String.valueOf(periodId));
                }
            } catch (DuplicateKeyException duplicate) {
                throw businessError(UserErrorCode.ALREADY_EXIST, "周期名称已存在", "编辑生产周期", nextName);
            }
        } else {
            // 仅款号分类或动态字段变化时同样推进主档乐观锁版本
            touchPeriodVersion(periodId, current.getVersion(), periodScope, "编辑生产周期");
        }

        if (!catsToDelete.isEmpty()) {
            super.baseMapper.softDeleteCategories(periodId, catsToDelete, operatorId, now);
        }
        if (!catsToInsert.isEmpty()) {
            List<ApsPeriodDao.CategoryRecord> catRecords = new ArrayList<>(catsToInsert.size());
            for (Long catId : catsToInsert) {
                ApsPeriodDao.CategoryRecord rec = new ApsPeriodDao.CategoryRecord();
                rec.setId(snowflakeIdGenerator.nextLongId());
                rec.setPeriodId(periodId);
                rec.setCategoryId(catId);
                catRecords.add(rec);
            }
            super.baseMapper.insertCategories(catRecords, operatorId, now);
        }

        // 若更换了空参数流程，同步按新流程初始化全部参数行
        if (workflowChanged) {
            initializeDefaultRowsForWorkflow(periodId, nextWorkflowId, operatorId, now);
        }
        log.info("{} - 编辑生产周期成功, periodId: {}", BIZ_NAME, periodId);
    }

    /**
     * 批量逻辑删除生产周期主档及关联分类、行与子节点参数。
     *
     * <p>执行流程：步骤一 -> 去重校验目标配对列表并按主键升序锁行 ->
     * 步骤二 -> 逐条核对存在性、写范围、版本号及生产订单绑定引用（跨范围覆盖完工单） ->
     * 步骤三 -> 条件逻辑删除主档与三张关联明细表并发布删除审计事件。</p>
     *
     * @param input 待删除周期主键与版本配对列表
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(ApsPeriodActionDTO input) {
        List<ApsPeriodActionDTO.Item> items = input.getItems();
        Map<Long, Integer> versionById = new LinkedHashMap<>(items.size());
        for (ApsPeriodActionDTO.Item item : items) {
            if (versionById.put(item.getId(), item.getVersion()) != null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "删除列表中存在重复的生产周期 ID",
                        "删除生产周期", String.valueOf(item.getId()));
            }
        }
        log.info("{} - 批量删除生产周期开始, count: {}", BIZ_NAME, versionById.size());

        List<Long> sortedIds = versionById.keySet().stream().sorted().toList();
        ResolvedDataScope periodScope = dataScopeResolver.resolve(DataScopeTypeEnum.APS_PERIOD);
        // 按主键升序锁定全部待删周期，避免并发删除死锁
        List<ApsPeriodEntity> locked = super.baseMapper.lockPeriods(sortedIds);
        Map<Long, ApsPeriodEntity> lockedMap = locked == null ? Map.of()
                : locked.stream().collect(Collectors.toMap(ApsPeriodEntity::getId, Function.identity()));

        for (Long id : sortedIds) {
            ApsPeriodEntity entity = lockedMap.get(id);
            if (entity == null || !isWithinScope(entity, periodScope)) {
                throw businessError(UserErrorCode.DATA_NOT_EXIST, "生产周期不存在或无权删除",
                        "删除生产周期", String.valueOf(id));
            }
            if (!Objects.equals(entity.getVersion(), versionById.get(id))) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "生产周期数据已变更，请刷新后重试",
                        "删除生产周期", String.valueOf(id));
            }
            // 在周期行锁内检查生产订单绑定引用（不受数据范围限制且覆盖历史完工单）
            if (tradeOrderDao.referencesPeriod(id)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "该生产周期已被生产订单引用，请先处理关联数据",
                        "删除生产周期", String.valueOf(id));
            }
        }

        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        for (Long id : sortedIds) {
            int affected = super.baseMapper.softDeleteByIdAndVersion(id, versionById.get(id), operatorId, now, periodScope);
            if (affected != 1) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "生产周期数据已变更，请刷新后重试",
                        "删除生产周期", String.valueOf(id));
            }
            ApsPeriodEntity deleted = lockedMap.get(id);
            publishAuditEventAfterCommit(id, DataChangeLogActionEnum.DELETE, "删除生产周期",
                    List.of(AuditFieldChange.builder()
                            .field("name")
                            .label("周期名称")
                            .before(deleted.getName())
                            .after(null)
                            .masked(false)
                            .build()));
        }
        // 同步清理两组明细动态列值（在软删周期明细前执行，校验删除动态列权限并随事务原子回滚）
        for (Long id : sortedIds) {
            pageDesignService.saveRows(ApsPeriodEntity.RESOURCE, id, GROUP_CHILDREN,
                    List.of(), List.of(), List.of(), false);
            pageDesignService.saveRows(ApsPeriodEntity.RESOURCE, id, GROUP_ROWS,
                    List.of(), List.of(), List.of(), false);
        }
        // 同步逻辑删除关联子节点参数、行参数与适用款号分类
        super.baseMapper.softDeleteChildrenByPeriodIds(sortedIds, operatorId, now);
        super.baseMapper.softDeleteRowsByPeriodIds(sortedIds, operatorId, now);
        super.baseMapper.softDeleteCategoriesByPeriodIds(sortedIds, operatorId, now);
        log.info("{} - 批量删除生产周期成功, count: {}", BIZ_NAME, sortedIds.size());
    }

    /**
     * 导出指定生产周期当前筛选条件下的节点列表。
     *
     * <p>执行流程：步骤一 -> 校验 periodId、周期明细父组查看权与来源流程查看权 ->
     * 步骤二 -> 先基于完整未筛选结构计算全部子流程汇总周期与主节点相差天数，再按 nodeId/nodeName 筛选 ->
     * 步骤三 -> 校验非空与 10,000 行上限，服务端转换为可读中文文本后返回。</p>
     *
     * @param query 必须携带 {@code periodId}，可选 {@code nodeId} / {@code nodeName}
     * @return 导出模型列表
     */
    @Override
    public List<ApsPeriodExcelVO> queryExport(ApsPeriodQueryDTO query) {
        if (query == null || query.getPeriodId() == null || query.getPeriodId() <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "请先选择需要导出的生产周期", "导出周期节点", "periodId");
        }
        if (!fieldAccess.canView(ApsPeriodEntity.RESOURCE, GROUP_ROWS)) {
            throw businessError(UserErrorCode.NO_PERMISSION, "没有可导出的周期明细查看权限",
                    "导出周期节点", String.valueOf(query.getPeriodId()));
        }
        log.info("{} - 导出周期节点开始, periodId: {}", BIZ_NAME, query.getPeriodId());
        RequestUtil.verifyCurrentSession();
        ApsPeriodEntity entity = readPeriodInScope(query.getPeriodId(), "导出周期节点");
        requireReadableWorkflow(entity.getWorkflowId(), "导出周期节点");

        // 必须先按完整流程结构计算 summaryDays 与 diffDays，再做节点筛选
        RowAssembly assembly = assembleRows(entity, query.getNodeId(), query.getNodeName(), false, false);
        List<ApsPeriodRowVO> rows = assembly.rows();
        if (rows.isEmpty()) {
            throw businessError(UserErrorCode.PARAM_ERROR, "当前筛选条件下没有可导出的周期节点数据",
                    "导出周期节点", String.valueOf(query.getPeriodId()));
        }
        if (rows.size() > ApsPeriodEntity.MAX_EXPORT_ROWS) {
            throw businessError(UserErrorCode.PARAM_ERROR, "导出数据超过 10,000 行上限，请缩小筛选范围",
                    "导出周期节点", String.valueOf(rows.size()));
        }

        List<ApsPeriodExcelVO> exportRows = new ArrayList<>(rows.size());
        for (ApsPeriodRowVO row : rows) {
            exportRows.add(toExcelRow(row));
        }
        return exportRows;
    }

    /**
     * 查询指定生产周期的节点明细与子流程参数（含父版本与来源流程版本）。
     *
     * <p>执行流程：步骤一 -> 若 {@code forOrder=true} 则直接委托 {@link #queryForOrder(Long, boolean)}
     * 统一校验订单选方案或按交期排节点权限及三档完整范围 ->
     * 步骤二 -> 普通查询核验范围与来源流程访问权 ->
     * 步骤三 -> 基于完整流程计算汇总周期与主节点相差天数，再按节点条件过滤与字段裁剪后返回。</p>
     *
     * @param query 必须携带 {@code periodId}
     * @return 包含周期版本、流程版本与计算明细的视图对象
     */
    @Override
    public ApsPeriodVO queryRows(ApsPeriodQueryDTO query) {
        if (query == null || query.getPeriodId() == null || query.getPeriodId() <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "生产周期 ID 不能为空", "查询周期节点", "periodId");
        }
        // 生产订单选方案与按交期排节点共用展开入口：跳过分页与名称筛选，交由 queryForOrder 统一强校验权限与全节点可见性
        if (Boolean.TRUE.equals(query.getForOrder())) {
            return queryForOrder(query.getPeriodId(), false);
        }
        log.info("{} - 查询周期节点列表, periodId: {}", BIZ_NAME, query.getPeriodId());
        RequestUtil.verifyCurrentSession();
        ApsPeriodEntity entity = readPeriodInScope(query.getPeriodId(), "查询周期节点");
        requireReadableWorkflow(entity.getWorkflowId(), "查询周期节点");

        ApsPeriodVO vo = BeanUtil.copy(entity, ApsPeriodVO.class);
        fillWorkflowSummaries(List.of(vo));
        if (fieldAccess.canView(ApsPeriodEntity.RESOURCE, GROUP_ROWS)) {
            RowAssembly assembly = assembleRows(entity, query.getNodeId(), query.getNodeName(), true, false);
            vo.setWorkflowVersion(assembly.workflowVersion());
            vo.setRows(assembly.rows());
            if (fieldAccess.canView(ApsPeriodEntity.RESOURCE, GROUP_CHILDREN)) {
                vo.setChildren(assembly.flatChildren());
            }
        }
        return vo;
    }

    /**
     * 保存周期节点参数与类型 7 子流程子节点参数。
     *
     * <p>执行流程：步骤一 -> 核验设计版本、预检禁止提交只读计算列与重复行键 ->
     * 步骤二 -> 按固定表序先锁来源流程再锁周期，校验启用态、周期版本与流程版本 ->
     * 步骤三 -> 逐行按普通节点与类型 7 子流程分别核验权限与字段合法性，落库新增与更新 ->
     * 步骤四 -> 同步完整明细动态列并在有实际变化时推进周期版本与发布审计。</p>
     *
     * @param input 周期行与子节点参数保存入参
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveRows(ApsPeriodActionDTO input) {
        Long periodId = input.getId();
        if (input.getDesignRevision() != null) {
            pageDesignService.verifyRevision(ApsPeriodEntity.RESOURCE, input.getDesignRevision());
        }
        // 预检：禁止提交只读计算列（summaryDays / diffDays）以及重复流程行/子行键
        precheckSubmittedRows(input.getRows(), "保存周期参数");
        log.info("{} - 保存周期节点参数开始, periodId: {}", BIZ_NAME, periodId);

        // 先轻读目标周期以确定需按固定表序提前锁定的来源流程 ID
        ApsPeriodEntity peek = super.getById(periodId);
        if (peek == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "生产周期不存在或无权操作",
                    "保存周期参数", String.valueOf(periodId));
        }
        Long preWorkflowId = peek.getWorkflowId();

        // 表序 1：锁定来源流程并核验来源流程版本号，防止流程结构并发变更
        requirePermission(ApsWorkflowEntity.PERM_QUERY, "缺少查询生产流程权限");
        ApsWorkflowVO lockedWorkflow = apsWorkflowService.queryStructure(preWorkflowId, true);
        if (!Objects.equals(lockedWorkflow.getVersion(), input.getWorkflowVersion())) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "来源生产流程已变更，请刷新后重试",
                    "保存周期参数", String.valueOf(periodId));
        }

        // 表序 2：锁定目标周期并核验写范围、流程绑定一致、周期版本一致与启用状态
        ResolvedDataScope periodScope = dataScopeResolver.resolve(DataScopeTypeEnum.APS_PERIOD);
        ApsPeriodEntity current = lockAndCheckPeriod(periodId, input.getVersion(), periodScope, "保存周期参数");
        if (!Objects.equals(current.getWorkflowId(), preWorkflowId)) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "生产周期关联流程已变更，请刷新后重试",
                    "保存周期参数", String.valueOf(periodId));
        }
        if (current.isDisabled()) {
            throw businessError(UserErrorCode.PARAM_ERROR, "已禁用的生产周期不允许修改节点参数",
                    "保存周期参数", String.valueOf(periodId));
        }

        // 加载锁定后的完整流程行、子流程行、持久化节点类型及当前周期既有参数行与子项
        List<ApsWorkflowDao.RowRecord> wfRows = apsWorkflowDao.queryRows(current.getWorkflowId());
        Map<Long, ApsWorkflowDao.RowRecord> wfRowMap = wfRows.stream()
                .collect(Collectors.toMap(ApsWorkflowDao.RowRecord::getId, Function.identity(), (a, b) -> a, LinkedHashMap::new));
        List<Long> wfRowIds = wfRows.stream().map(ApsWorkflowDao.RowRecord::getId).toList();
        List<ApsWorkflowDao.ChildRecord> wfChildren = wfRowIds.isEmpty() ? List.of() : apsWorkflowDao.queryChildren(wfRowIds);
        Map<Long, List<ApsWorkflowDao.ChildRecord>> wfChildrenByRow = groupWorkflowChildren(wfChildren);
        Map<Long, Integer> nodeTypesByNodeId = loadPersistedNodeTypes(wfRows);

        List<ApsPeriodDao.RowRecord> existingRows = super.baseMapper.queryRows(periodId);
        Map<Long, ApsPeriodDao.RowRecord> existingRowByWfRowId = existingRows == null ? new LinkedHashMap<>()
                : existingRows.stream().collect(Collectors.toMap(ApsPeriodDao.RowRecord::getWorkflowRowId,
                        Function.identity(), (a, b) -> a, LinkedHashMap::new));
        List<Long> existingPeriodRowIds = existingRowByWfRowId.values().stream()
                .map(ApsPeriodDao.RowRecord::getId).toList();
        List<ApsPeriodDao.ChildRecord> existingChildren = existingPeriodRowIds.isEmpty() ? List.of()
                : super.baseMapper.queryChildrenByPeriodRowIds(existingPeriodRowIds);
        Map<Long, Map<Long, ApsPeriodDao.ChildRecord>> existingChildByRowAndWfChild = new LinkedHashMap<>();
        for (ApsPeriodDao.ChildRecord c : existingChildren) {
            existingChildByRowAndWfChild.computeIfAbsent(c.getPeriodRowId(), k -> new LinkedHashMap<>())
                    .put(c.getWorkflowChildId(), c);
        }

        // 收集待写入的新增/修改行与子节点，以及明细动态列增量补丁
        List<ApsPeriodDao.RowRecord> rowsToInsert = new ArrayList<>();
        List<ApsPeriodDao.RowRecord> rowsToUpdate = new ArrayList<>();
        List<ApsPeriodDao.ChildRecord> childrenToInsert = new ArrayList<>();
        List<ApsPeriodDao.ChildRecord> childrenToUpdate = new ArrayList<>();
        Map<Long, Map<String, List<String>>> submittedRowExtById = new LinkedHashMap<>();
        Map<Long, Map<String, List<String>>> submittedChildExtById = new LinkedHashMap<>();
        Set<Long> newlyInsertedRowIds = new HashSet<>();
        Set<Long> newlyInsertedChildIds = new HashSet<>();

        for (ApsPeriodRowDTO dto : input.getRows()) {
            ApsWorkflowDao.RowRecord wfRow = wfRowMap.get(dto.getWorkflowRowId());
            if (wfRow == null) {
                throw businessError(UserErrorCode.DATA_NOT_EXIST, "流程节点不存在或不属于当前生产流程",
                        "保存周期参数", String.valueOf(dto.getWorkflowRowId()));
            }
            boolean isSubProcess = isSubProcessNode(nodeTypesByNodeId.get(wfRow.getNodeId()));
            ApsPeriodDao.RowRecord before = existingRowByWfRowId.get(wfRow.getId());
            if (dto.getId() != null && (before == null || !Objects.equals(before.getId(), dto.getId()))) {
                throw businessError(UserErrorCode.DATA_NOT_EXIST, "周期参数行主键与流程行不匹配",
                        "保存周期参数", String.valueOf(dto.getId()));
            }
            if (!isSubProcess) {
                if (dto.getChildren() != null && !dto.getChildren().isEmpty()) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "非子流程节点不支持维护子节点参数",
                            "保存周期参数", String.valueOf(dto.getWorkflowRowId()));
                }
                if (dto.getParallelFlag() != null) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "非子流程节点不支持设置串并行方式",
                            "保存周期参数", String.valueOf(dto.getWorkflowRowId()));
                }
            } else if (dto.getReadyDays() != null || dto.getProductionDays() != null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "子流程节点的准备周期与生产周期由子节点汇总计算，不允许手改",
                        "保存周期参数", String.valueOf(dto.getWorkflowRowId()));
            }

            // 合并或创建周期行参数，并校验具体字段修改权
            ApsPeriodDao.RowRecord workingRow;
            if (before == null) {
                // 填补流程后续新增的待填行
                validateNewRowFieldPermissions(dto, isSubProcess);
                workingRow = buildInitialPeriodRow(periodId, wfRow.getId(), isSubProcess, dto);
                rowsToInsert.add(workingRow);
                existingRowByWfRowId.put(wfRow.getId(), workingRow);
                newlyInsertedRowIds.add(workingRow.getId());
            } else {
                workingRow = copyRowRecord(before);
                if (applyRowUpdates(before, workingRow, dto, isSubProcess)) {
                    rowsToUpdate.add(workingRow);
                    existingRowByWfRowId.put(wfRow.getId(), workingRow);
                }
            }

            if (dto.getRowExtensions() != null && !dto.getRowExtensions().isEmpty()) {
                requirePermission(ApsPeriodEntity.PERM_ROW_UPDATE, "缺少编辑周期节点参数权限");
                fieldAccess.requireEdit(ApsPeriodEntity.RESOURCE, GROUP_ROWS);
                submittedRowExtById.put(workingRow.getId(), dto.getRowExtensions());
            }

            // 处理类型 7 父行下的子节点参数差异
            if (isSubProcess && dto.getChildren() != null && !dto.getChildren().isEmpty()) {
                requirePermission(ApsPeriodEntity.PERM_CHILD_UPDATE, "缺少保存子流程节点参数权限");
                fieldAccess.requireEdit(ApsPeriodEntity.RESOURCE, GROUP_CHILDREN);
                Map<Long, ApsWorkflowDao.ChildRecord> wfChildMap = wfChildrenByRow
                        .getOrDefault(wfRow.getId(), List.of()).stream()
                        .collect(Collectors.toMap(ApsWorkflowDao.ChildRecord::getId, Function.identity()));
                Map<Long, ApsPeriodDao.ChildRecord> existingChildMap = existingChildByRowAndWfChild
                        .computeIfAbsent(workingRow.getId(), k -> new LinkedHashMap<>());

                for (ApsPeriodRowDTO.Child childDto : dto.getChildren()) {
                    if (!wfChildMap.containsKey(childDto.getWorkflowChildId())) {
                        throw businessError(UserErrorCode.DATA_NOT_EXIST, "子流程节点不存在或不属于当前父节点",
                                "保存周期参数", String.valueOf(childDto.getWorkflowChildId()));
                    }
                    ApsPeriodDao.ChildRecord beforeChild = existingChildMap.get(childDto.getWorkflowChildId());
                    if (childDto.getId() != null
                            && (beforeChild == null || !Objects.equals(beforeChild.getId(), childDto.getId()))) {
                        throw businessError(UserErrorCode.DATA_NOT_EXIST, "周期子节点主键与流程子节点不匹配",
                                "保存周期参数", String.valueOf(childDto.getId()));
                    }
                    ApsPeriodDao.ChildRecord workingChild;
                    if (beforeChild == null) {
                        validateChildFieldPermissions(childDto, true);
                        workingChild = buildInitialPeriodChild(workingRow.getId(), childDto.getWorkflowChildId(), childDto);
                        childrenToInsert.add(workingChild);
                        existingChildMap.put(childDto.getWorkflowChildId(), workingChild);
                        newlyInsertedChildIds.add(workingChild.getId());
                    } else {
                        workingChild = copyChildRecord(beforeChild);
                        if (applyChildUpdates(beforeChild, workingChild, childDto)) {
                            childrenToUpdate.add(workingChild);
                            existingChildMap.put(childDto.getWorkflowChildId(), workingChild);
                        }
                    }
                    if (childDto.getRowExtensions() != null && !childDto.getRowExtensions().isEmpty()) {
                        submittedChildExtById.put(workingChild.getId(), childDto.getRowExtensions());
                    }
                }
            }
        }

        // 执行数据库持久化写入
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        RequestUtil.verifyCurrentSession();

        if (!rowsToInsert.isEmpty()) {
            super.baseMapper.insertRows(rowsToInsert, operatorId, now);
        }
        for (ApsPeriodDao.RowRecord row : rowsToUpdate) {
            super.baseMapper.updateRow(row, operatorId, now);
        }
        if (!childrenToInsert.isEmpty()) {
            super.baseMapper.insertChildren(childrenToInsert, operatorId, now);
        }
        for (ApsPeriodDao.ChildRecord child : childrenToUpdate) {
            super.baseMapper.updateChild(child, operatorId, now);
        }

        // 同步两类明细动态列（使用当前周期全部已落库行键对齐，保留隐藏列与停用列）
        boolean rowExtChanged = false;
        if (!newlyInsertedRowIds.isEmpty() || !submittedRowExtById.isEmpty()) {
            rowExtChanged = syncRowExtensions(periodId, existingRowByWfRowId.values(),
                    newlyInsertedRowIds, submittedRowExtById);
        }
        boolean childExtChanged = false;
        if (!newlyInsertedChildIds.isEmpty() || !submittedChildExtById.isEmpty()) {
            List<ApsPeriodDao.ChildRecord> allPersistedChildren = existingChildByRowAndWfChild.values().stream()
                    .flatMap(map -> map.values().stream()).toList();
            childExtChanged = syncChildExtensions(periodId, allPersistedChildren,
                    newlyInsertedChildIds, submittedChildExtById);
        }

        boolean anyChanged = !rowsToInsert.isEmpty() || !rowsToUpdate.isEmpty()
                || !childrenToInsert.isEmpty() || !childrenToUpdate.isEmpty()
                || rowExtChanged || childExtChanged;
        if (!anyChanged) {
            log.info("{} - 保存周期节点参数无实际变更，直接返回, periodId: {}", BIZ_NAME, periodId);
            return;
        }

        // 推进周期主档乐观锁版本并发布提交后审计事件
        touchPeriodVersion(periodId, current.getVersion(), periodScope, "保存周期参数");
        publishAuditEventAfterCommit(periodId, DataChangeLogActionEnum.UPDATE, "保存周期节点参数",
                List.of(AuditFieldChange.builder()
                        .field("rows")
                        .label("周期节点参数")
                        .before(null)
                        .after("更新行 " + (rowsToInsert.size() + rowsToUpdate.size())
                                + " 条，子节点 " + (childrenToInsert.size() + childrenToUpdate.size()) + " 条")
                        .masked(false)
                        .build()));
        log.info("{} - 保存周期节点参数成功, periodId: {}", BIZ_NAME, periodId);
    }

    /**
     * 切换生产周期启用/禁用状态。
     *
     * <p>执行流程：步骤一 -> 校验原状态与目标状态互斥，按目标状态校验启用或停用操作权与 {@code disabledFlag} 修改权 ->
     * 步骤二 -> 锁定周期核验写范围、版本号与前置状态 ->
     * 步骤三 -> 执行带前置状态与版本号的条件更新并核对影响行数为 1。</p>
     *
     * @param input 启禁用状态流转入参
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(
            businessType = DataChangeLogBusinessTypeEnum.APS_PERIOD_VALUE,
            action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#args[0].id",
            operation = "切换生产周期启禁用状态"
    )
    public void changeStatus(ApsPeriodActionDTO input) {
        Long periodId = input.getId();
        Integer currentFlag = input.getCurrentDisabledFlag();
        Integer targetFlag = input.getTargetDisabledFlag();
        if (Objects.equals(currentFlag, targetFlag)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "目标状态与当前状态相同，无需切换",
                    "切换启禁用状态", String.valueOf(periodId));
        }
        // 按目标状态精确校验启用或停用操作权，以及 disabledFlag 字段修改权
        boolean enabling = ApsPeriodEntity.DisabledFlag.ENABLED.equalsValue(targetFlag);
        requirePermission(enabling ? ApsPeriodEntity.PERM_ENABLE : ApsPeriodEntity.PERM_DISABLE,
                enabling ? "缺少启用生产周期权限" : "缺少停用生产周期权限");
        fieldAccess.requireEdit(ApsPeriodEntity.RESOURCE, FIELD_DISABLED_FLAG);
        log.info("{} - 切换启禁用状态开始, periodId: {}", BIZ_NAME, periodId);

        ResolvedDataScope periodScope = dataScopeResolver.resolve(DataScopeTypeEnum.APS_PERIOD);
        ApsPeriodEntity locked = lockAndCheckPeriod(periodId, input.getVersion(), periodScope, "切换启禁用状态");
        if (!Objects.equals(locked.getDisabledFlag(), currentFlag)) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "生产周期状态已变更，请刷新后重试",
                    "切换启禁用状态", String.valueOf(periodId));
        }

        RequestUtil.verifyCurrentSession();
        // 条件更新同时校验 id、deleted=0、version、disabled_flag 与数据范围，防并发状态覆盖
        int affected = super.baseMapper.updateStatusByIdAndVersion(
                periodId,
                input.getVersion(),
                currentFlag,
                targetFlag,
                RequestUtil.getRequestUserId(),
                DateUtil.now(),
                periodScope
        );
        if (affected != 1) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "生产周期状态或版本已变更，请刷新后重试",
                    "切换启禁用状态", String.valueOf(periodId));
        }
        log.info("{} - 切换启禁用状态成功, periodId: {}", BIZ_NAME, periodId);
    }

    /**
     * 查询已落库周期明细与子节点工作簿详情（供平台 {@code PageWorkbook} 导出与导入预览复用）。
     *
     * <p>执行流程：委托重载方法默认以只读模式读取已落库行与动态列。</p>
     *
     * @param id 生产周期主键 ID
     * @return 填充已落库 {@code rows} 与 {@code children} 及其动态值的视图对象
     */
    @Override
    public ApsPeriodVO queryWorkbookDetail(Long id) {
        return queryWorkbookDetail(id, false);
    }

    /**
     * 查询已落库周期明细与子节点工作簿详情，支持区分导出与导入写前检查。
     *
     * <p>执行流程：步骤一 -> 校验主键与会话并读取周期主档 ->
     * 步骤二 -> 若为导入模式且周期已禁用则拒绝 ->
     * 步骤三 -> 仅装配已落库且具备稳定主键的周期行与子节点及其动态列值。</p>
     *
     * @param id        生产周期主键 ID
     * @param forImport 是否用于明细工作簿导入预览（禁用周期不允许导入）
     * @return 填充已落库明细分组与动态值的周期视图
     */
    @Override
    public ApsPeriodVO queryWorkbookDetail(Long id, boolean forImport) {
        if (id == null || id <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "生产周期 ID 不合法", "明细工作簿查询", String.valueOf(id));
        }
        RequestUtil.verifyCurrentSession();
        ApsPeriodEntity entity = readPeriodInScope(id, "明细工作簿查询");
        if (forImport && entity.isDisabled()) {
            throw businessError(UserErrorCode.PARAM_ERROR, "已禁用的生产周期不允许导入明细动态列",
                    "明细工作簿导入", String.valueOf(id));
        }
        requireReadableWorkflow(entity.getWorkflowId(), "明细工作簿查询");

        ApsPeriodVO vo = BeanUtil.copy(entity, ApsPeriodVO.class);
        RowAssembly assembly = assembleRows(entity, null, null, true, true);
        if (fieldAccess.canView(ApsPeriodEntity.RESOURCE, GROUP_ROWS)) {
            vo.setRows(assembly.rows());
        }
        if (fieldAccess.canView(ApsPeriodEntity.RESOURCE, GROUP_CHILDREN)) {
            vo.setChildren(assembly.flatChildren());
        }
        return vo;
    }

    /**
     * 供生产订单选方案、按交期排节点预览与整单保存复用的完整大货周期读取与可选加锁方法。
     *
     * <p>执行流程：步骤一 -> 强校验订单排产权限、三档来源查询权及全部必需字段查看权 ->
     * 步骤二 -> 按 {@code lock} 选择读或按固定表序（节点 -> 流程 -> 周期）加排他锁读取 ->
     * 步骤三 -> 严格核验周期启用、流程大货（0）且含有效主排产行、所有流程行节点均在当前用户数据范围内（缺任一即拒绝） ->
     * 步骤四 -> 组装仅含订单选方案所需投影字段的视图对象返回。</p>
     *
     * @param id   生产周期主键 ID
     * @param lock 是否在事务内加排他锁
     * @return 完整授权大货周期及有序节点行投影
     */
    @Override
    public ApsPeriodVO queryForOrder(Long id, boolean lock) {
        if (id == null || id <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "生产周期 ID 不合法", "订单查询周期方案", String.valueOf(id));
        }
        // 步骤一：校验订单排产操作权、三档来源查询权与必需字段查看权，缺一项整次拒绝
        if (!hasPermission(ApsPeriodEntity.PERM_ORDER_APS_SELECT)
                && !hasPermission(ApsPeriodEntity.PERM_ORDER_MILESTONE_PREVIEW)) {
            throw businessError(UserErrorCode.NO_PERMISSION, "缺少生产订单选择排产方案或按交期排节点权限",
                    "订单查询周期方案", String.valueOf(id));
        }
        requirePermission(ApsPeriodEntity.PERM_QUERY, "缺少查询生产周期权限");
        requirePermission(ApsWorkflowEntity.PERM_QUERY, "缺少查询生产流程权限");
        requirePermission(ApsNodeEntity.PERM_QUERY, "缺少查询生产节点权限");
        requireOrderFieldViewPermissions(id);

        ResolvedDataScope periodScope = dataScopeResolver.read(DataScopeTypeEnum.APS_PERIOD);
        ResolvedDataScope workflowScope = dataScopeResolver.read(DataScopeTypeEnum.APS_WORKFLOW);
        ResolvedDataScope nodeScope = dataScopeResolver.read(DataScopeTypeEnum.APS_NODE);

        ApsPeriodEntity period;
        ApsWorkflowEntity workflow;
        List<ApsWorkflowDao.RowRecord> wfRows;
        Map<Long, ApsNodeEntity> nodeEntityById;

        if (lock) {
            // 事务内按固定表序加锁：aps_node(按ID升序) -> aps_workflow -> aps_period，防并发禁用、改序或删除
            ApsPeriodEntity peekPeriod = super.getById(id);
            if (peekPeriod == null) {
                throw businessError(UserErrorCode.DATA_NOT_EXIST, "生产周期不存在或无权访问",
                        "订单锁定周期方案", String.valueOf(id));
            }
            List<ApsWorkflowDao.RowRecord> peekRows = apsWorkflowDao.queryRows(peekPeriod.getWorkflowId());
            List<Long> sortedNodeIds = peekRows == null ? List.of()
                    : peekRows.stream().map(ApsWorkflowDao.RowRecord::getNodeId).distinct().sorted().toList();
            Map<Long, ApsNodeEntity> lockedNodes = lockNodesByIds(sortedNodeIds);
            workflow = apsWorkflowDao.lockWorkflow(peekPeriod.getWorkflowId());
            period = super.baseMapper.lockPeriod(id);
            if (period == null || !isWithinScope(period, periodScope)) {
                throw businessError(UserErrorCode.NO_PERMISSION, "生产周期不存在或超出可见范围",
                        "订单锁定周期方案", String.valueOf(id));
            }
            if (!Objects.equals(period.getWorkflowId(), peekPeriod.getWorkflowId())
                    || workflow == null || !isWorkflowWithinScope(workflow, workflowScope)) {
                throw businessError(UserErrorCode.NO_PERMISSION, "来源生产流程不存在或超出可见范围",
                        "订单锁定周期方案", String.valueOf(id));
            }
            wfRows = apsWorkflowDao.queryRows(workflow.getId());
            // 若锁流程前并发新增了节点行，补锁全部节点确保一致
            Set<Long> missingLockIds = new LinkedHashSet<>();
            if (wfRows != null) {
                for (ApsWorkflowDao.RowRecord r : wfRows) {
                    if (!lockedNodes.containsKey(r.getNodeId())) {
                        missingLockIds.add(r.getNodeId());
                    }
                }
            }
            if (!missingLockIds.isEmpty()) {
                lockedNodes = new HashMap<>(lockedNodes);
                lockedNodes.putAll(lockNodesByIds(missingLockIds.stream().sorted().toList()));
            }
            nodeEntityById = lockedNodes;
        } else {
            period = super.baseMapper.selectOne(dataScopeOperations.read(
                    Wrappers.lambdaQuery(ApsPeriodEntity.class).eq(ApsPeriodEntity::getId, id),
                    DataScopeTypeEnum.APS_PERIOD,
                    ApsPeriodEntity::getDepartmentId
            ));
            if (period == null) {
                throw businessError(UserErrorCode.NO_PERMISSION, "生产周期不存在或超出可见范围",
                        "订单查询周期方案", String.valueOf(id));
            }
            workflow = apsWorkflowDao.selectOne(dataScopeOperations.read(
                    Wrappers.lambdaQuery(ApsWorkflowEntity.class).eq(ApsWorkflowEntity::getId, period.getWorkflowId()),
                    DataScopeTypeEnum.APS_WORKFLOW,
                    ApsWorkflowEntity::getDepartmentId
            ));
            if (workflow == null) {
                throw businessError(UserErrorCode.NO_PERMISSION, "来源生产流程不存在或超出可见范围",
                        "订单查询周期方案", String.valueOf(id));
            }
            wfRows = apsWorkflowDao.queryRows(workflow.getId());
            List<Long> nodeIds = wfRows == null ? List.of()
                    : wfRows.stream().map(ApsWorkflowDao.RowRecord::getNodeId).distinct().toList();
            nodeEntityById = loadActiveNodeEntitiesByIds(nodeIds);
        }

        // 核验周期启用态与来源大货有效流程条件
        if (period.isDisabled()) {
            throw businessError(UserErrorCode.PARAM_ERROR, "该生产周期已禁用，不能用于生产订单",
                    "订单查询周期方案", String.valueOf(id));
        }
        if (!ApsWorkflowEntity.OrderType.BULK.equalsValue(workflow.getOrderType())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "仅大货生产周期可用于生产订单",
                    "订单查询周期方案", String.valueOf(id));
        }
        if (wfRows == null || wfRows.isEmpty() || !hasMainScheduleRow(wfRows)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "来源生产流程缺少有效主排产节点，无法展开方案",
                    "订单查询周期方案", String.valueOf(id));
        }

        // 严格逐行核对所有流程行对应的生产节点均存在且在当前用户 APS_NODE 范围内，缺任一即整次拒绝
        List<ApsPeriodRowVO> projectedRows = new ArrayList<>(wfRows.size());
        for (ApsWorkflowDao.RowRecord wfRow : wfRows) {
            ApsNodeEntity node = nodeEntityById.get(wfRow.getNodeId());
            if (node == null || !DeletedEnum.NOT_DELETED.equalsValue(node.getDeleted())
                    || !isNodeWithinScope(node, nodeScope)) {
                throw businessError(UserErrorCode.NO_PERMISSION, "当前账号缺少完整生产节点查看权限，无法展开或排入该方案",
                        "订单查询周期方案", String.valueOf(id));
            }
            ApsPeriodRowVO rowVo = new ApsPeriodRowVO();
            rowVo.setWorkflowRowId(wfRow.getId());
            rowVo.setNodeId(wfRow.getNodeId());
            rowVo.setNodeName(node.getName());
            rowVo.setNodeVersion(node.getVersion());
            rowVo.setNodeType(node.getNodeType());
            rowVo.setScheduleType(wfRow.getScheduleType());
            rowVo.setSortOrder(wfRow.getSortOrder());
            projectedRows.add(rowVo);
        }

        // 构造订单专用纯净投影视图
        ApsPeriodVO result = new ApsPeriodVO();
        result.setId(period.getId());
        result.setName(period.getName());
        result.setVersion(period.getVersion());
        result.setDisabledFlag(period.getDisabledFlag());
        result.setWorkflowId(workflow.getId());
        result.setWorkflowVersion(workflow.getVersion());
        result.setOrderType(workflow.getOrderType());
        result.setRows(projectedRows);
        return result;
    }

    /**
     * 按去首尾空白的名称批量匹配当前用户有权使用、在数据范围内且已启用的大货生产周期。
     *
     * <p>执行流程：步骤一 -> 过滤空白名称并去重；核对三类基础查看权，缺权直接返回空映射 ->
     * 步骤二 -> 解析周期与流程双读范围，批量查询启用的大货周期 ->
     * 步骤三 -> 返回去首尾空白名称到周期主键 ID 的一对一映射。</p>
     *
     * @param names 待匹配周期名称集合
     * @return 名称到生产周期主键 ID 的映射
     */
    @Override
    public Map<String, Long> matchNames(Collection<String> names) {
        if (names == null || names.isEmpty()) {
            return Map.of();
        }
        // 统一去首尾空白并去重收集有效名称
        List<String> trimmedNames = names.stream()
                .map(StringUtils::stripToNull)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (trimmedNames.isEmpty()) {
            return Map.of();
        }
        // 缺少必要来源查询权或关键字段查看权时，无法匹配任何可用方案
        if (!hasPermission(ApsPeriodEntity.PERM_QUERY)
                || !hasPermission(ApsWorkflowEntity.PERM_QUERY)
                || !fieldAccess.canView(ApsPeriodEntity.RESOURCE, FIELD_NAME)
                || !fieldAccess.canView(ApsPeriodEntity.RESOURCE, FIELD_DISABLED_FLAG)
                || !fieldAccess.canView(ApsWorkflowEntity.RESOURCE, FIELD_ORDER_TYPE)) {
            return Map.of();
        }
        ResolvedDataScope periodScope = dataScopeResolver.read(DataScopeTypeEnum.APS_PERIOD);
        ResolvedDataScope workflowScope = dataScopeResolver.read(DataScopeTypeEnum.APS_WORKFLOW);
        // 批量查库匹配启用态、含主排产行的大货周期
        List<ApsPeriodEntity> matched = super.baseMapper.queryEnabledBulkByNames(trimmedNames, periodScope, workflowScope);
        if (matched == null || matched.isEmpty()) {
            return Map.of();
        }
        Map<String, Long> result = new LinkedHashMap<>(matched.size());
        for (ApsPeriodEntity entity : matched) {
            if (entity != null && entity.getId() != null && StringUtils.isNotBlank(entity.getName())) {
                result.put(entity.getName().strip(), entity.getId());
            }
        }
        return result;
    }

    // ==================== 核心计算引擎：子流程汇总与主节点相差天数 ====================

    /**
     * 基于完整流程结构装配周期行与子节点视图，先完成全部汇总与主节点相差天数计算，再执行筛选与动态列填充。
     *
     * <p>执行流程：步骤一 -> 读取完整流程行、子流程行、周期参数行、周期子项与授权节点信息 ->
     * 步骤二 -> 计算全部类型 7 父行汇总周期 {@code summaryDays} ->
     * 步骤三 -> 按完整父链从主节点向前后双向计算 {@code diffDays}（待填行及受影响路径置 null） ->
     * 步骤四 -> 按权限与可选筛选条件组装输出视图并批量填充动态列。</p>
     *
     * @param period            目标生产周期主档实体
     * @param filterNodeId      可选节点主键筛选
     * @param filterNodeName    可选节点名称模糊筛选
     * @param fillDynamic       是否回填明细动态列值
     * @param onlyPersistedRows 是否仅返回已落库具备稳定主键的行（供工作簿使用）
     * @return 装配结果封装
     */
    private RowAssembly assembleRows(ApsPeriodEntity period,
                                     Long filterNodeId,
                                     String filterNodeName,
                                     boolean fillDynamic,
                                     boolean onlyPersistedRows) {
        // 读取来源流程当前版本及全序完整行与子流程节点
        ApsWorkflowEntity wfEntity = apsWorkflowDao.selectById(period.getWorkflowId());
        Integer workflowVersion = wfEntity == null ? null : wfEntity.getVersion();
        List<ApsWorkflowDao.RowRecord> wfRows = apsWorkflowDao.queryRows(period.getWorkflowId());
        if (wfRows == null || wfRows.isEmpty()) {
            return new RowAssembly(workflowVersion, List.of(), List.of());
        }
        List<Long> wfRowIds = wfRows.stream().map(ApsWorkflowDao.RowRecord::getId).toList();
        List<ApsWorkflowDao.ChildRecord> wfChildren = apsWorkflowDao.queryChildren(wfRowIds);
        Map<Long, List<ApsWorkflowDao.ChildRecord>> wfChildrenByRow = groupWorkflowChildren(wfChildren);

        // 读取本周期全部已落库的周期行参数与子节点参数
        List<ApsPeriodDao.RowRecord> periodRows = super.baseMapper.queryRows(period.getId());
        Map<Long, ApsPeriodDao.RowRecord> periodRowByWfRowId = periodRows == null ? Map.of()
                : periodRows.stream().collect(Collectors.toMap(ApsPeriodDao.RowRecord::getWorkflowRowId,
                        Function.identity(), (a, b) -> a));
        List<Long> periodRowIds = periodRowByWfRowId.values().stream().map(ApsPeriodDao.RowRecord::getId).toList();
        List<ApsPeriodDao.ChildRecord> periodChildren = periodRowIds.isEmpty() ? List.of()
                : super.baseMapper.queryChildrenByPeriodRowIds(periodRowIds);
        Map<Long, Map<Long, ApsPeriodDao.ChildRecord>> periodChildMap = new HashMap<>();
        for (ApsPeriodDao.ChildRecord c : periodChildren) {
            periodChildMap.computeIfAbsent(c.getPeriodRowId(), k -> new HashMap<>()).put(c.getWorkflowChildId(), c);
        }

        // 读取持久化节点类型（供完整结构计算使用，不因字段裁剪失真）与授权节点回显信息
        Map<Long, Integer> persistedNodeTypes = loadPersistedNodeTypes(wfRows);
        Set<Long> allNodeIds = new LinkedHashSet<>();
        wfRows.forEach(r -> allNodeIds.add(r.getNodeId()));
        if (wfChildren != null) {
            wfChildren.forEach(c -> allNodeIds.add(c.getNodeId()));
        }
        Map<Long, ApsNodeVO> authorizedNodes = loadAuthorizedNodes(allNodeIds);

        // 步骤一：先在完整流程结构上计算每个类型 7 父行的汇总周期 summaryDays 与待填状态
        Map<Long, Integer> summaryDaysByWfRowId = new HashMap<>(wfRows.size());
        Map<Long, Boolean> pendingByWfRowId = new HashMap<>(wfRows.size());
        for (ApsWorkflowDao.RowRecord wfRow : wfRows) {
            ApsPeriodDao.RowRecord pRow = periodRowByWfRowId.get(wfRow.getId());
            boolean isSubProcess = isSubProcessNode(persistedNodeTypes.get(wfRow.getNodeId()));
            if (pRow == null) {
                pendingByWfRowId.put(wfRow.getId(), Boolean.TRUE);
                continue;
            }
            if (isSubProcess) {
                List<ApsWorkflowDao.ChildRecord> subList = wfChildrenByRow.getOrDefault(wfRow.getId(), List.of());
                Map<Long, ApsPeriodDao.ChildRecord> savedSubMap = periodChildMap.getOrDefault(pRow.getId(), Map.of());
                Integer summary = computeSubProcessSummaryDays(pRow.getParallelFlag(), subList, savedSubMap);
                if (summary == null) {
                    // 存在流程新增的待填子节点，父行汇总结果不可伪造
                    pendingByWfRowId.put(wfRow.getId(), Boolean.TRUE);
                } else {
                    pendingByWfRowId.put(wfRow.getId(), Boolean.FALSE);
                    summaryDaysByWfRowId.put(wfRow.getId(), summary);
                }
            } else {
                boolean missing = pRow.getReadyDays() == null || pRow.getProductionDays() == null;
                pendingByWfRowId.put(wfRow.getId(), missing);
            }
        }

        // 步骤二：基于完整流程结构计算与主排产节点相差天数 diffDays（提前期固定为 0）
        Map<Long, Integer> diffDaysByWfRowId = computeDiffDays(
                wfRows, periodRowByWfRowId, persistedNodeTypes, summaryDaysByWfRowId, pendingByWfRowId);

        // 步骤三：构造授权名称映射，用于前置/后续/控制节点名称回显与筛选匹配
        boolean canViewRowNodeId = fieldAccess.canView(ApsWorkflowEntity.RESOURCE_ROW, FIELD_NODE_ID);
        boolean canViewChildNodeId = fieldAccess.canView(ApsWorkflowEntity.RESOURCE_CHILD, FIELD_NODE_ID);
        boolean canViewNodeName = fieldAccess.canView(ApsNodeEntity.RESOURCE, FIELD_NAME);
        boolean canViewNodeType = fieldAccess.canView(ApsNodeEntity.RESOURCE, FIELD_NODE_TYPE);
        boolean canViewPrev = fieldAccess.canView(ApsWorkflowEntity.RESOURCE_ROW, FIELD_PREVIOUS_ROW_ID);
        boolean canViewNext = fieldAccess.canView(ApsWorkflowEntity.RESOURCE_ROW, FIELD_NEXT_ROW_ID);
        boolean canViewCtrl = fieldAccess.canView(ApsWorkflowEntity.RESOURCE_ROW, FIELD_CONTROL_ROW_ID);
        boolean canViewChildrenGroup = fieldAccess.canView(ApsPeriodEntity.RESOURCE, GROUP_CHILDREN);

        Map<Long, String> authorizedNodeNameByWfRowId = new HashMap<>(wfRows.size());
        if (canViewRowNodeId && canViewNodeName) {
            for (ApsWorkflowDao.RowRecord r : wfRows) {
                ApsNodeVO node = authorizedNodes.get(r.getNodeId());
                if (node != null && node.getName() != null) {
                    authorizedNodeNameByWfRowId.put(r.getId(), node.getName());
                }
            }
        }

        // 步骤四：构造周期行与周期子节点输出视图并应用筛选条件（筛选绝不影响已算出的 summaryDays / diffDays）
        String trimmedNodeName = StringUtils.stripToNull(filterNodeName);
        List<ApsPeriodRowVO> resultRows = new ArrayList<>(wfRows.size());
        List<ApsPeriodRowVO.Child> flatChildren = new ArrayList<>();

        for (ApsWorkflowDao.RowRecord wfRow : wfRows) {
            ApsPeriodDao.RowRecord pRow = periodRowByWfRowId.get(wfRow.getId());
            if (onlyPersistedRows && pRow == null) {
                continue;
            }
            if (filterNodeId != null && (!canViewRowNodeId || !Objects.equals(wfRow.getNodeId(), filterNodeId))) {
                continue;
            }
            String rowNodeName = authorizedNodeNameByWfRowId.get(wfRow.getId());
            if (trimmedNodeName != null && (rowNodeName == null || !rowNodeName.contains(trimmedNodeName))) {
                continue;
            }

            boolean isSubProcess = isSubProcessNode(persistedNodeTypes.get(wfRow.getNodeId()));
            boolean isPending = Boolean.TRUE.equals(pendingByWfRowId.get(wfRow.getId()));
            Integer summaryDays = summaryDaysByWfRowId.get(wfRow.getId());
            Integer diffDays = diffDaysByWfRowId.get(wfRow.getId());

            ApsPeriodRowVO vo = new ApsPeriodRowVO();
            vo.setId(pRow == null ? null : pRow.getId());
            vo.setPeriodId(period.getId());
            vo.setWorkflowRowId(wfRow.getId());
            vo.setPendingFlag(isPending);
            vo.setNodeId(wfRow.getNodeId());
            vo.setScheduleType(wfRow.getScheduleType());
            vo.setSortOrder(wfRow.getSortOrder());
            vo.setPreviousRowId(wfRow.getPreviousRowId());
            vo.setNextRowId(wfRow.getNextRowId());
            vo.setControlRowId(wfRow.getControlRowId());
            vo.setEndFlag(wfRow.getEndFlag());

            ApsNodeVO nodeVo = authorizedNodes.get(wfRow.getNodeId());
            if (canViewRowNodeId && nodeVo != null) {
                if (canViewNodeName) {
                    vo.setNodeName(nodeVo.getName());
                }
                if (canViewNodeType) {
                    vo.setNodeType(nodeVo.getNodeType());
                }
            }
            if (canViewPrev && wfRow.getPreviousRowId() != null) {
                vo.setPreviousNodeName(authorizedNodeNameByWfRowId.get(wfRow.getPreviousRowId()));
            }
            if (canViewNext && wfRow.getNextRowId() != null) {
                vo.setNextNodeName(authorizedNodeNameByWfRowId.get(wfRow.getNextRowId()));
            }
            if (canViewCtrl && wfRow.getControlRowId() != null) {
                vo.setControlNodeName(authorizedNodeNameByWfRowId.get(wfRow.getControlRowId()));
            }

            if (pRow != null) {
                vo.setWarningDays(pRow.getWarningDays());
                vo.setTargetCapacity(pRow.getTargetCapacity());
                if (isSubProcess) {
                    // 子流程父行准备期归零、生产期展示汇总周期，数据库不落这两个值
                    vo.setParallelFlag(pRow.getParallelFlag() == null
                            ? ApsPeriodEntity.ParallelFlag.PARALLEL.getValue() : pRow.getParallelFlag());
                    vo.setSummaryDays(summaryDays);
                    vo.setReadyDays(summaryDays == null ? null : 0);
                    vo.setProductionDays(summaryDays);
                } else {
                    vo.setReadyDays(pRow.getReadyDays());
                    vo.setProductionDays(pRow.getProductionDays());
                }
            }
            vo.setDiffDays(diffDays);

            // 装配类型 7 父行下的子节点周期参数视图
            if (isSubProcess && canViewChildrenGroup) {
                List<ApsWorkflowDao.ChildRecord> subList = wfChildrenByRow.getOrDefault(wfRow.getId(), List.of());
                Map<Long, ApsPeriodDao.ChildRecord> savedSubMap = pRow == null
                        ? Map.of() : periodChildMap.getOrDefault(pRow.getId(), Map.of());
                List<ApsPeriodRowVO.Child> childVos = new ArrayList<>(subList.size());
                for (ApsWorkflowDao.ChildRecord wfChild : subList) {
                    ApsPeriodDao.ChildRecord pChild = savedSubMap.get(wfChild.getId());
                    if (onlyPersistedRows && pChild == null) {
                        continue;
                    }
                    ApsPeriodRowVO.Child childVo = new ApsPeriodRowVO.Child();
                    childVo.setId(pChild == null ? null : pChild.getId());
                    childVo.setPeriodRowId(pRow == null ? null : pRow.getId());
                    childVo.setWorkflowRowId(wfRow.getId());
                    childVo.setWorkflowChildId(wfChild.getId());
                    childVo.setPendingFlag(pChild == null);
                    childVo.setNodeId(wfChild.getNodeId());
                    childVo.setScheduleType(wfChild.getScheduleType());
                    childVo.setSortOrder(wfChild.getSortOrder());
                    ApsNodeVO cNode = authorizedNodes.get(wfChild.getNodeId());
                    if (canViewChildNodeId && cNode != null) {
                        if (canViewNodeName) {
                            childVo.setNodeName(cNode.getName());
                        }
                        if (canViewNodeType) {
                            childVo.setNodeType(cNode.getNodeType());
                        }
                    }
                    if (pChild != null) {
                        childVo.setSelectedFlag(pChild.getSelectedFlag());
                        childVo.setReadyDays(pChild.getReadyDays());
                        childVo.setProductionDays(pChild.getProductionDays());
                        childVo.setWarningDays(pChild.getWarningDays());
                    }
                    childVos.add(childVo);
                    flatChildren.add(childVo);
                }
                vo.setChildren(childVos);
            }
            resultRows.add(vo);
        }

        // 仅对已落库（id 非空）的周期行与子节点批量填充动态明细列值
        if (fillDynamic) {
            List<ApsPeriodRowVO> persistedRows = resultRows.stream().filter(r -> r.getId() != null).toList();
            if (!persistedRows.isEmpty()) {
                pageDesignService.fillRows(ApsPeriodEntity.RESOURCE, period.getId(), GROUP_ROWS,
                        persistedRows, ApsPeriodRowVO::getId);
            }
            List<ApsPeriodRowVO.Child> persistedChildren = flatChildren.stream().filter(c -> c.getId() != null).toList();
            if (!persistedChildren.isEmpty()) {
                pageDesignService.fillRows(ApsPeriodEntity.RESOURCE, period.getId(), GROUP_CHILDREN,
                        persistedChildren, ApsPeriodRowVO.Child::getId);
            }
        }
        return new RowAssembly(workflowVersion, resultRows, flatChildren);
    }

    /**
     * 计算类型 7 子流程父行的汇总周期天数。
     *
     * <p>执行流程：步骤一 -> 检查流程子节点是否全部已落参数行，若存在待填子节点返回 {@code null} ->
     * 步骤二 -> 遍历勾选参与（{@code selectedFlag = 1}）的子节点计算准备期与生产期之和 ->
     * 步骤三 -> 无勾选返回 0，串行求和，并行取最大值（未勾选与预警期均不参与计算）。</p>
     *
     * @param parallelFlag 串并行标志（0 串行、1 并行默认）
     * @param wfChildren   流程该父行下全部有效子节点
     * @param savedSubMap  当前周期已落库的子节点参数映射
     * @return 汇总周期天数；存在待填子节点时返回 {@code null}
     */
    private Integer computeSubProcessSummaryDays(Integer parallelFlag,
                                                 List<ApsWorkflowDao.ChildRecord> wfChildren,
                                                 Map<Long, ApsPeriodDao.ChildRecord> savedSubMap) {
        if (wfChildren == null || wfChildren.isEmpty()) {
            return 0;
        }
        boolean serial = ApsPeriodEntity.ParallelFlag.SERIAL.equalsValue(parallelFlag);
        int sum = 0;
        int max = 0;
        boolean anySelected = false;
        for (ApsWorkflowDao.ChildRecord wfChild : wfChildren) {
            ApsPeriodDao.ChildRecord pChild = savedSubMap.get(wfChild.getId());
            if (pChild == null) {
                return null;
            }
            if (!ApsPeriodEntity.SelectedFlag.SELECTED.equalsValue(pChild.getSelectedFlag())) {
                continue;
            }
            int childReady = pChild.getReadyDays() == null ? 0 : pChild.getReadyDays();
            int childProd = pChild.getProductionDays() == null ? 0 : pChild.getProductionDays();
            int span = childReady + childProd;
            anySelected = true;
            if (serial) {
                sum += span;
            } else if (span > max) {
                max = span;
            }
        }
        if (!anySelected) {
            return 0;
        }
        return serial ? sum : max;
    }

    /**
     * 基于完整流程结构计算每条流程行与主排产节点的相差天数（提前期固定按 0）。
     *
     * <p>执行流程：步骤一 -> 定位主排产行并构建顺推/倒推两张邻接表 ->
     * 步骤二 -> 主排产行非待填时置 0，分别从主排产行出发沿顺推队列（加本节点生产期）与倒推队列
     * （紧邻主节点为 0，再往前扣除后续节点准备与生产之和）广度展开 ->
     * 步骤三 -> 待填行或路径上存在缺参节点不入队，受影响路径自然保留 {@code null}。</p>
     *
     * @param wfRows               完整流程行列表
     * @param periodRowByWfRowId   已落库周期行参数映射
     * @param persistedNodeTypes   节点类型映射
     * @param summaryDaysByWfRowId 类型 7 父行汇总周期映射
     * @param pendingByWfRowId     待填标志映射
     * @return 按流程行主键索引的相差天数映射（不可计算时不包含对应键）
     */
    private Map<Long, Integer> computeDiffDays(List<ApsWorkflowDao.RowRecord> wfRows,
                                               Map<Long, ApsPeriodDao.RowRecord> periodRowByWfRowId,
                                               Map<Long, Integer> persistedNodeTypes,
                                               Map<Long, Integer> summaryDaysByWfRowId,
                                               Map<Long, Boolean> pendingByWfRowId) {
        // 定位唯一主排产行并按主键索引流程行
        ApsWorkflowDao.RowRecord mainRow = null;
        Map<Long, ApsWorkflowDao.RowRecord> byId = new LinkedHashMap<>(wfRows.size());
        for (ApsWorkflowDao.RowRecord r : wfRows) {
            byId.put(r.getId(), r);
            if (ApsWorkflowEntity.ScheduleType.MAIN.equalsValue(r.getScheduleType())) {
                mainRow = r;
            }
        }
        Map<Long, Integer> diffMap = new HashMap<>(wfRows.size());
        if (mainRow == null || Boolean.TRUE.equals(pendingByWfRowId.get(mainRow.getId()))) {
            return diffMap;
        }
        Long mainRowId = mainRow.getId();
        // 构建顺推（previousRowId -> row）与倒推（successorId -> row）邻接表
        Map<Long, List<ApsWorkflowDao.RowRecord>> afterMain = new HashMap<>(wfRows.size());
        Map<Long, List<ApsWorkflowDao.RowRecord>> beforeMain = new HashMap<>(wfRows.size());
        for (ApsWorkflowDao.RowRecord r : wfRows) {
            if (Objects.equals(r.getId(), mainRowId)) {
                continue;
            }
            if (r.getPreviousRowId() != null) {
                afterMain.computeIfAbsent(r.getPreviousRowId(), k -> new ArrayList<>()).add(r);
            } else {
                Long successorId = r.getNextRowId() != null ? r.getNextRowId() : mainRowId;
                beforeMain.computeIfAbsent(successorId, k -> new ArrayList<>()).add(r);
            }
        }

        // 主排产节点基准相差天数为 0，合并为单队列 BFS 同时向顺推与倒推分支扩散以覆盖合法混合树形流程
        diffMap.put(mainRowId, 0);
        Deque<Long> queue = new ArrayDeque<>();
        Set<Long> visited = new HashSet<>();
        queue.add(mainRowId);
        visited.add(mainRowId);
        while (!queue.isEmpty()) {
            Long currId = queue.poll();
            Integer currDiff = diffMap.get(currId);
            // 顺推分支：每步在前置节点相差天数上加本节点有效生产期（类型 7 取汇总周期）
            for (ApsWorkflowDao.RowRecord next : afterMain.getOrDefault(currId, List.of())) {
                if (Boolean.TRUE.equals(pendingByWfRowId.get(next.getId()))) {
                    continue;
                }
                Integer selfProd = effectiveProductionDays(next, periodRowByWfRowId, persistedNodeTypes, summaryDaysByWfRowId);
                if (selfProd != null && visited.add(next.getId())) {
                    diffMap.put(next.getId(), currDiff + selfProd);
                    queue.add(next.getId());
                }
            }
            // 倒推分支：紧邻主节点的上一节点为 0，再往前从后续节点相差天数减去后续节点准备与生产之和
            ApsWorkflowDao.RowRecord currRow = byId.get(currId);
            Integer currSpan = Objects.equals(currId, mainRowId) ? 0
                    : (currRow == null ? null
                            : effectiveTotalDays(currRow, periodRowByWfRowId, persistedNodeTypes, summaryDaysByWfRowId));
            if (currSpan == null) {
                continue;
            }
            for (ApsWorkflowDao.RowRecord prev : beforeMain.getOrDefault(currId, List.of())) {
                if (Boolean.TRUE.equals(pendingByWfRowId.get(prev.getId())) || !visited.add(prev.getId())) {
                    continue;
                }
                int prevDiff = Objects.equals(currId, mainRowId) ? 0 : (currDiff - currSpan);
                diffMap.put(prev.getId(), prevDiff);
                queue.add(prev.getId());
            }
        }
        return diffMap;
    }

    /** 取节点有效生产期（类型 7 父行取汇总周期，普通节点取 productionDays）。 */
    private Integer effectiveProductionDays(ApsWorkflowDao.RowRecord row,
                                            Map<Long, ApsPeriodDao.RowRecord> periodRowByWfRowId,
                                            Map<Long, Integer> persistedNodeTypes,
                                            Map<Long, Integer> summaryDaysByWfRowId) {
        if (isSubProcessNode(persistedNodeTypes.get(row.getNodeId()))) {
            return summaryDaysByWfRowId.get(row.getId());
        }
        ApsPeriodDao.RowRecord pRow = periodRowByWfRowId.get(row.getId());
        return pRow == null ? null : pRow.getProductionDays();
    }

    /** 取节点有效总时长（准备期 + 生产期；类型 7 父行取汇总周期）。 */
    private Integer effectiveTotalDays(ApsWorkflowDao.RowRecord row,
                                       Map<Long, ApsPeriodDao.RowRecord> periodRowByWfRowId,
                                       Map<Long, Integer> persistedNodeTypes,
                                       Map<Long, Integer> summaryDaysByWfRowId) {
        if (isSubProcessNode(persistedNodeTypes.get(row.getNodeId()))) {
            return summaryDaysByWfRowId.get(row.getId());
        }
        ApsPeriodDao.RowRecord pRow = periodRowByWfRowId.get(row.getId());
        if (pRow == null || pRow.getReadyDays() == null || pRow.getProductionDays() == null) {
            return null;
        }
        return pRow.getReadyDays() + pRow.getProductionDays();
    }

    // ==================== 内部初始化、差异应用、权限与锁辅助方法 ====================

    /** 预检提交周期行列表：拒绝只读计算列与重复流程行/子行主键。 */
    private void precheckSubmittedRows(List<ApsPeriodRowDTO> rows, String action) {
        if (rows == null || rows.isEmpty()) {
            return;
        }
        Set<Long> seenWfRows = new HashSet<>(rows.size());
        for (ApsPeriodRowDTO row : rows) {
            if (row.getSummaryDays() != null || row.getDiffDays() != null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "汇总周期与与主节点相差天数为系统只读计算结果，不允许提交",
                        action, String.valueOf(row.getWorkflowRowId()));
            }
            if (!seenWfRows.add(row.getWorkflowRowId())) {
                throw businessError(UserErrorCode.PARAM_ERROR, "提交列表中存在重复的流程行 ID",
                        action, String.valueOf(row.getWorkflowRowId()));
            }
            if (row.getChildren() != null && !row.getChildren().isEmpty()) {
                Set<Long> seenChildren = new HashSet<>(row.getChildren().size());
                for (ApsPeriodRowDTO.Child child : row.getChildren()) {
                    if (!seenChildren.add(child.getWorkflowChildId())) {
                        throw businessError(UserErrorCode.PARAM_ERROR, "提交列表中存在重复的流程子节点 ID",
                                action, String.valueOf(child.getWorkflowChildId()));
                    }
                }
            }
        }
    }

    /** 预检新建周期携带的初始覆盖行列表并按 workflowRowId 建索引。 */
    private Map<Long, ApsPeriodRowDTO> validateInitialRowOverrides(
            List<ApsPeriodRowDTO> overrides,
            List<ApsWorkflowDao.RowRecord> wfRows,
            Map<Long, List<ApsWorkflowDao.ChildRecord>> wfChildrenByRow,
            Map<Long, Integer> nodeTypesByNodeId) {
        if (overrides == null || overrides.isEmpty()) {
            return Map.of();
        }
        precheckSubmittedRows(overrides, "新建生产周期");
        Map<Long, ApsWorkflowDao.RowRecord> wfRowMap = wfRows.stream()
                .collect(Collectors.toMap(ApsWorkflowDao.RowRecord::getId, Function.identity()));
        Map<Long, ApsPeriodRowDTO> indexed = new LinkedHashMap<>(overrides.size());
        for (ApsPeriodRowDTO dto : overrides) {
            ApsWorkflowDao.RowRecord wfRow = wfRowMap.get(dto.getWorkflowRowId());
            if (wfRow == null) {
                throw businessError(UserErrorCode.DATA_NOT_EXIST, "初始节点参数对应的流程行不存在",
                        "新建生产周期", String.valueOf(dto.getWorkflowRowId()));
            }
            boolean isSubProcess = isSubProcessNode(nodeTypesByNodeId.get(wfRow.getNodeId()));
            if (isSubProcess && (dto.getReadyDays() != null || dto.getProductionDays() != null)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "子流程父行不允许设置准备周期与生产周期",
                        "新建生产周期", String.valueOf(dto.getWorkflowRowId()));
            }
            if (!isSubProcess && ((dto.getChildren() != null && !dto.getChildren().isEmpty()) || dto.getParallelFlag() != null)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "非子流程节点不支持串并行或子节点参数",
                        "新建生产周期", String.valueOf(dto.getWorkflowRowId()));
            }
            validateNewRowFieldPermissions(dto, isSubProcess);
            if (isSubProcess && dto.getChildren() != null && !dto.getChildren().isEmpty()) {
                fieldAccess.requireEdit(ApsPeriodEntity.RESOURCE, GROUP_CHILDREN);
                Set<Long> validChildIds = wfChildrenByRow.getOrDefault(wfRow.getId(), List.of()).stream()
                        .map(ApsWorkflowDao.ChildRecord::getId).collect(Collectors.toSet());
                for (ApsPeriodRowDTO.Child childDto : dto.getChildren()) {
                    if (!validChildIds.contains(childDto.getWorkflowChildId())) {
                        throw businessError(UserErrorCode.DATA_NOT_EXIST, "初始子节点参数不属于当前子流程父行",
                                "新建生产周期", String.valueOf(childDto.getWorkflowChildId()));
                    }
                    validateChildFieldPermissions(childDto, false);
                }
            }
            indexed.put(dto.getWorkflowRowId(), dto);
        }
        return indexed;
    }

    /** 构造初始化或首次填补待填行的周期参数行实体（保留显式 0，类型 7 父行准备/生产存 NULL）。 */
    private ApsPeriodDao.RowRecord buildInitialPeriodRow(Long periodId,
                                                         Long workflowRowId,
                                                         boolean isSubProcess,
                                                         ApsPeriodRowDTO override) {
        ApsPeriodDao.RowRecord row = new ApsPeriodDao.RowRecord();
        row.setId(snowflakeIdGenerator.nextLongId());
        row.setPeriodId(periodId);
        row.setWorkflowRowId(workflowRowId);
        if (isSubProcess) {
            row.setReadyDays(null);
            row.setProductionDays(null);
            row.setParallelFlag(override != null && override.getParallelFlag() != null
                    ? override.getParallelFlag() : ApsPeriodEntity.ParallelFlag.PARALLEL.getValue());
        } else {
            row.setReadyDays(override != null && override.getReadyDays() != null
                    ? override.getReadyDays() : ApsPeriodEntity.DEFAULT_NORMAL_READY_DAYS);
            row.setProductionDays(override != null && override.getProductionDays() != null
                    ? override.getProductionDays() : ApsPeriodEntity.DEFAULT_NORMAL_PRODUCTION_DAYS);
            row.setParallelFlag(null);
        }
        if (override != null && Boolean.TRUE.equals(override.getClearWarningDays())) {
            row.setWarningDays(null);
        } else {
            row.setWarningDays(override != null && override.getWarningDays() != null
                    ? override.getWarningDays() : ApsPeriodEntity.DEFAULT_NORMAL_WARNING_DAYS);
        }
        if (override != null && !Boolean.TRUE.equals(override.getClearTargetCapacity())) {
            row.setTargetCapacity(override.getTargetCapacity());
        }
        return row;
    }

    /** 构造初始化或首次填补待填子项的周期子节点实体（默认勾选 1，三项天数默认 0）。 */
    private ApsPeriodDao.ChildRecord buildInitialPeriodChild(Long periodRowId,
                                                             Long workflowChildId,
                                                             ApsPeriodRowDTO.Child override) {
        ApsPeriodDao.ChildRecord child = new ApsPeriodDao.ChildRecord();
        child.setId(snowflakeIdGenerator.nextLongId());
        child.setPeriodRowId(periodRowId);
        child.setWorkflowChildId(workflowChildId);
        child.setSelectedFlag(override != null && override.getSelectedFlag() != null
                ? override.getSelectedFlag() : ApsPeriodEntity.SelectedFlag.SELECTED.getValue());
        child.setReadyDays(override != null && override.getReadyDays() != null
                ? override.getReadyDays() : ApsPeriodEntity.DEFAULT_CHILD_DAYS);
        child.setProductionDays(override != null && override.getProductionDays() != null
                ? override.getProductionDays() : ApsPeriodEntity.DEFAULT_CHILD_DAYS);
        child.setWarningDays(override != null && override.getWarningDays() != null
                ? override.getWarningDays() : ApsPeriodEntity.DEFAULT_CHILD_DAYS);
        return child;
    }

    /** 更换空参数流程后按新流程全量行与子项初始化默认参数行。 */
    private void initializeDefaultRowsForWorkflow(Long periodId, Long workflowId, Long operatorId, LocalDateTime now) {
        List<ApsWorkflowDao.RowRecord> wfRows = apsWorkflowDao.queryRows(workflowId);
        if (wfRows == null || wfRows.isEmpty()) {
            return;
        }
        List<Long> wfRowIds = wfRows.stream().map(ApsWorkflowDao.RowRecord::getId).toList();
        List<ApsWorkflowDao.ChildRecord> wfChildren = apsWorkflowDao.queryChildren(wfRowIds);
        Map<Long, List<ApsWorkflowDao.ChildRecord>> wfChildrenByRow = groupWorkflowChildren(wfChildren);
        Map<Long, Integer> nodeTypes = loadPersistedNodeTypes(wfRows);

        List<ApsPeriodDao.RowRecord> rowsToInsert = new ArrayList<>(wfRows.size());
        List<ApsPeriodDao.ChildRecord> childrenToInsert = new ArrayList<>();
        for (ApsWorkflowDao.RowRecord wfRow : wfRows) {
            boolean isSubProcess = isSubProcessNode(nodeTypes.get(wfRow.getNodeId()));
            ApsPeriodDao.RowRecord row = buildInitialPeriodRow(periodId, wfRow.getId(), isSubProcess, null);
            rowsToInsert.add(row);
            if (isSubProcess) {
                for (ApsWorkflowDao.ChildRecord wfChild : wfChildrenByRow.getOrDefault(wfRow.getId(), List.of())) {
                    childrenToInsert.add(buildInitialPeriodChild(row.getId(), wfChild.getId(), null));
                }
            }
        }
        super.baseMapper.insertRows(rowsToInsert, operatorId, now);
        if (!childrenToInsert.isEmpty()) {
            super.baseMapper.insertChildren(childrenToInsert, operatorId, now);
        }
    }

    /** 核验新建或首次填补周期行时的字段修改权限。 */
    private void validateNewRowFieldPermissions(ApsPeriodRowDTO dto, boolean isSubProcess) {
        boolean hasMainRowEdit = dto.getReadyDays() != null || dto.getProductionDays() != null
                || dto.getWarningDays() != null || Boolean.TRUE.equals(dto.getClearWarningDays())
                || dto.getTargetCapacity() != null || Boolean.TRUE.equals(dto.getClearTargetCapacity());
        if (hasMainRowEdit) {
            fieldAccess.requireEdit(ApsPeriodEntity.RESOURCE, GROUP_ROWS);
        }
        if (!isSubProcess) {
            if (dto.getReadyDays() != null) {
                fieldAccess.requireEdit(ApsPeriodEntity.RESOURCE_ROW, FIELD_READY_DAYS);
            }
            if (dto.getProductionDays() != null) {
                fieldAccess.requireEdit(ApsPeriodEntity.RESOURCE_ROW, FIELD_PRODUCTION_DAYS);
            }
        } else if (dto.getParallelFlag() != null) {
            fieldAccess.requireEdit(ApsPeriodEntity.RESOURCE_ROW, FIELD_PARALLEL_FLAG);
        }
        if (dto.getWarningDays() != null || Boolean.TRUE.equals(dto.getClearWarningDays())) {
            fieldAccess.requireEdit(ApsPeriodEntity.RESOURCE_ROW, FIELD_WARNING_DAYS);
        }
        if (dto.getTargetCapacity() != null || Boolean.TRUE.equals(dto.getClearTargetCapacity())) {
            fieldAccess.requireEdit(ApsPeriodEntity.RESOURCE_ROW, FIELD_TARGET_CAPACITY);
        }
    }

    /** 将请求行差异应用到既有周期参数行并逐字段核验操作权与修改权。 */
    private boolean applyRowUpdates(ApsPeriodDao.RowRecord before,
                                    ApsPeriodDao.RowRecord target,
                                    ApsPeriodRowDTO dto,
                                    boolean isSubProcess) {
        boolean changed = false;
        if (!isSubProcess) {
            if (dto.getReadyDays() != null && !Objects.equals(before.getReadyDays(), dto.getReadyDays())) {
                requireRowFieldWrite(FIELD_READY_DAYS);
                target.setReadyDays(dto.getReadyDays());
                changed = true;
            }
            if (dto.getProductionDays() != null && !Objects.equals(before.getProductionDays(), dto.getProductionDays())) {
                requireRowFieldWrite(FIELD_PRODUCTION_DAYS);
                target.setProductionDays(dto.getProductionDays());
                changed = true;
            }
        } else if (dto.getParallelFlag() != null && !Objects.equals(before.getParallelFlag(), dto.getParallelFlag())) {
            // 子流程串并行允许在明细表或子流程页签保存，需具备 rowUpdate 或 childUpdate 及 parallelFlag 修改权
            if (!hasPermission(ApsPeriodEntity.PERM_ROW_UPDATE) && !hasPermission(ApsPeriodEntity.PERM_CHILD_UPDATE)) {
                throw businessError(UserErrorCode.NO_PERMISSION, "缺少编辑周期节点或子流程节点参数权限",
                        "保存周期参数", FIELD_PARALLEL_FLAG);
            }
            if (!fieldAccess.canEdit(ApsPeriodEntity.RESOURCE, GROUP_ROWS)
                    && !fieldAccess.canEdit(ApsPeriodEntity.RESOURCE, GROUP_CHILDREN)) {
                throw businessError(UserErrorCode.NO_PERMISSION, "缺少周期明细或子节点父组修改权限",
                        "保存周期参数", FIELD_PARALLEL_FLAG);
            }
            fieldAccess.requireEdit(ApsPeriodEntity.RESOURCE_ROW, FIELD_PARALLEL_FLAG);
            target.setParallelFlag(dto.getParallelFlag());
            changed = true;
        }
        if (Boolean.TRUE.equals(dto.getClearWarningDays())) {
            if (before.getWarningDays() != null) {
                requireRowFieldWrite(FIELD_WARNING_DAYS);
                target.setWarningDays(null);
                changed = true;
            }
        } else if (dto.getWarningDays() != null && !Objects.equals(before.getWarningDays(), dto.getWarningDays())) {
            requireRowFieldWrite(FIELD_WARNING_DAYS);
            target.setWarningDays(dto.getWarningDays());
            changed = true;
        }
        if (Boolean.TRUE.equals(dto.getClearTargetCapacity())) {
            if (before.getTargetCapacity() != null) {
                requireRowFieldWrite(FIELD_TARGET_CAPACITY);
                target.setTargetCapacity(null);
                changed = true;
            }
        } else if (dto.getTargetCapacity() != null && !sameBigDecimal(before.getTargetCapacity(), dto.getTargetCapacity())) {
            requireRowFieldWrite(FIELD_TARGET_CAPACITY);
            target.setTargetCapacity(dto.getTargetCapacity());
            changed = true;
        }
        return changed;
    }

    /** 校验子流程子节点字段写权。 */
    private void validateChildFieldPermissions(ApsPeriodRowDTO.Child dto, boolean checkOp) {
        if (checkOp) {
            requirePermission(ApsPeriodEntity.PERM_CHILD_UPDATE, "缺少保存子流程节点参数权限");
        }
        if (dto.getSelectedFlag() != null) {
            fieldAccess.requireEdit(ApsPeriodEntity.RESOURCE_CHILD, FIELD_SELECTED_FLAG);
        }
        if (dto.getReadyDays() != null) {
            fieldAccess.requireEdit(ApsPeriodEntity.RESOURCE_CHILD, FIELD_READY_DAYS);
        }
        if (dto.getProductionDays() != null) {
            fieldAccess.requireEdit(ApsPeriodEntity.RESOURCE_CHILD, FIELD_PRODUCTION_DAYS);
        }
        if (dto.getWarningDays() != null) {
            fieldAccess.requireEdit(ApsPeriodEntity.RESOURCE_CHILD, FIELD_WARNING_DAYS);
        }
    }

    /** 将子节点差异应用到既有周期子节点参数行并逐字段校验写权。 */
    private boolean applyChildUpdates(ApsPeriodDao.ChildRecord before,
                                      ApsPeriodDao.ChildRecord target,
                                      ApsPeriodRowDTO.Child dto) {
        boolean changed = false;
        if (dto.getSelectedFlag() != null && !Objects.equals(before.getSelectedFlag(), dto.getSelectedFlag())) {
            fieldAccess.requireEdit(ApsPeriodEntity.RESOURCE_CHILD, FIELD_SELECTED_FLAG);
            target.setSelectedFlag(dto.getSelectedFlag());
            changed = true;
        }
        if (dto.getReadyDays() != null && !Objects.equals(before.getReadyDays(), dto.getReadyDays())) {
            fieldAccess.requireEdit(ApsPeriodEntity.RESOURCE_CHILD, FIELD_READY_DAYS);
            target.setReadyDays(dto.getReadyDays());
            changed = true;
        }
        if (dto.getProductionDays() != null && !Objects.equals(before.getProductionDays(), dto.getProductionDays())) {
            fieldAccess.requireEdit(ApsPeriodEntity.RESOURCE_CHILD, FIELD_PRODUCTION_DAYS);
            target.setProductionDays(dto.getProductionDays());
            changed = true;
        }
        if (dto.getWarningDays() != null && !Objects.equals(before.getWarningDays(), dto.getWarningDays())) {
            fieldAccess.requireEdit(ApsPeriodEntity.RESOURCE_CHILD, FIELD_WARNING_DAYS);
            target.setWarningDays(dto.getWarningDays());
            changed = true;
        }
        return changed;
    }

    /** 同步周期明细 rows 动态列值（整组对齐，保留隐藏列）。 */
    private boolean syncRowExtensions(Long periodId,
                                      Collection<ApsPeriodDao.RowRecord> allRows,
                                      Set<Long> newlyInsertedIds,
                                      Map<Long, Map<String, List<String>>> submittedById) {
        List<DetailColumn> carriers = new ArrayList<>(allRows.size());
        List<Long> oldKeys = new ArrayList<>(allRows.size());
        List<Long> newKeys = new ArrayList<>(allRows.size());
        for (ApsPeriodDao.RowRecord row : allRows) {
            ApsPeriodRowDTO carrier = new ApsPeriodRowDTO();
            carrier.setRowExtensions(submittedById.get(row.getId()));
            carriers.add(carrier);
            oldKeys.add(newlyInsertedIds.contains(row.getId()) ? null : row.getId());
            newKeys.add(row.getId());
        }
        return pageDesignService.saveRows(ApsPeriodEntity.RESOURCE, periodId, GROUP_ROWS,
                carriers, oldKeys, newKeys, false);
    }

    /** 同步周期子节点 children 动态列值（整组对齐，保留隐藏列）。 */
    private boolean syncChildExtensions(Long periodId,
                                        Collection<ApsPeriodDao.ChildRecord> allChildren,
                                        Set<Long> newlyInsertedIds,
                                        Map<Long, Map<String, List<String>>> submittedById) {
        List<DetailColumn> carriers = new ArrayList<>(allChildren.size());
        List<Long> oldKeys = new ArrayList<>(allChildren.size());
        List<Long> newKeys = new ArrayList<>(allChildren.size());
        for (ApsPeriodDao.ChildRecord child : allChildren) {
            ApsPeriodRowDTO.Child carrier = new ApsPeriodRowDTO.Child();
            carrier.setRowExtensions(submittedById.get(child.getId()));
            carriers.add(carrier);
            oldKeys.add(newlyInsertedIds.contains(child.getId()) ? null : child.getId());
            newKeys.add(child.getId());
        }
        return pageDesignService.saveRows(ApsPeriodEntity.RESOURCE, periodId, GROUP_CHILDREN,
                carriers, oldKeys, newKeys, false);
    }

    /** 校验并按主键升序锁定全部涉及的款号分类（核验款号分类查询权与数据范围）。 */
    private List<Long> validateAndLockCategories(List<Long> rawCategoryIds, String action) {
        if (rawCategoryIds == null || rawCategoryIds.isEmpty()) {
            return List.of();
        }
        requirePermission(ApsPeriodEntity.PERM_PRODUCT_CATEGORY_QUERY, "缺少查询款号分类权限");
        List<Long> uniqueIds = extractDistinctCheckedIds(rawCategoryIds, "款号分类", action);
        List<Long> sorted = uniqueIds.stream().sorted().toList();
        ResolvedDataScope catScope = dataScopeResolver.read(DataScopeTypeEnum.PRODUCT_CATEGORY);
        for (Long catId : sorted) {
            ProductCategoryEntity locked = productCategoryDao.lockTarget(catId, catScope);
            if (locked == null) {
                throw businessError(UserErrorCode.DATA_NOT_EXIST, "款号分类不存在或无权访问",
                        action, String.valueOf(catId));
            }
        }
        return uniqueIds;
    }

    /** 批量回填来源生产流程名称、适用订单类型与版本号（严守来源范围与查看权）。 */
    private void fillWorkflowSummaries(List<ApsPeriodVO> vos) {
        if (vos.isEmpty() || !hasPermission(ApsWorkflowEntity.PERM_QUERY)) {
            return;
        }
        boolean canViewWfName = fieldAccess.canView(ApsWorkflowEntity.RESOURCE, FIELD_NAME);
        boolean canViewOrderType = fieldAccess.canView(ApsWorkflowEntity.RESOURCE, FIELD_ORDER_TYPE);
        Set<Long> wfIds = vos.stream().map(ApsPeriodVO::getWorkflowId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        if (wfIds.isEmpty()) {
            return;
        }
        List<ApsWorkflowEntity> visibleWfs = apsWorkflowDao.selectList(dataScopeOperations.read(
                Wrappers.lambdaQuery(ApsWorkflowEntity.class)
                        .select(ApsWorkflowEntity::getId, ApsWorkflowEntity::getName,
                                ApsWorkflowEntity::getOrderType, ApsWorkflowEntity::getVersion)
                        .in(ApsWorkflowEntity::getId, wfIds),
                DataScopeTypeEnum.APS_WORKFLOW,
                ApsWorkflowEntity::getDepartmentId
        ));
        if (visibleWfs == null || visibleWfs.isEmpty()) {
            return;
        }
        Map<Long, ApsWorkflowEntity> wfMap = visibleWfs.stream()
                .collect(Collectors.toMap(ApsWorkflowEntity::getId, Function.identity(), (a, b) -> a));
        for (ApsPeriodVO vo : vos) {
            ApsWorkflowEntity wf = wfMap.get(vo.getWorkflowId());
            if (wf != null) {
                vo.setWorkflowVersion(wf.getVersion());
                if (canViewWfName) {
                    vo.setWorkflowName(wf.getName());
                }
                if (canViewOrderType) {
                    vo.setOrderType(wf.getOrderType());
                }
            }
        }
    }

    /** 批量回填当前用户可见范围内的适用款号分类 ID 与名称。 */
    private void fillCategories(List<ApsPeriodVO> vos) {
        if (vos.isEmpty() || !fieldAccess.canView(ApsPeriodEntity.RESOURCE, FIELD_CATEGORY_IDS)) {
            return;
        }
        List<Long> periodIds = vos.stream().map(ApsPeriodVO::getId).filter(Objects::nonNull).toList();
        if (periodIds.isEmpty()) {
            return;
        }
        List<ApsPeriodDao.CategoryRecord> records = super.baseMapper.queryCategories(periodIds);
        if (records == null || records.isEmpty()) {
            vos.forEach(vo -> {
                vo.setCategoryIds(List.of());
                vo.setCategoryNames(List.of());
            });
            return;
        }
        if (!hasPermission(ApsPeriodEntity.PERM_PRODUCT_CATEGORY_QUERY)) {
            vos.forEach(vo -> {
                vo.setCategoryIds(List.of());
                vo.setCategoryNames(List.of());
            });
            return;
        }
        Set<Long> allCatIds = records.stream().map(ApsPeriodDao.CategoryRecord::getCategoryId)
                .collect(Collectors.toSet());
        List<ProductCategoryEntity> visibleCats = productCategoryDao.selectList(dataScopeOperations.read(
                Wrappers.lambdaQuery(ProductCategoryEntity.class)
                        .select(ProductCategoryEntity::getId, ProductCategoryEntity::getName)
                        .in(ProductCategoryEntity::getId, allCatIds),
                DataScopeTypeEnum.PRODUCT_CATEGORY,
                ProductCategoryEntity::getDepartmentId
        ));
        Map<Long, String> visibleNameById = new HashMap<>();
        if (visibleCats != null) {
            for (ProductCategoryEntity c : visibleCats) {
                if (c != null && c.getId() != null) {
                    visibleNameById.put(c.getId(), c.getName());
                }
            }
        }
        boolean canViewCatName = fieldAccess.canView(ApsPeriodEntity.RESOURCE_PRODUCT_CATEGORY, FIELD_NAME);
        Map<Long, List<Long>> idsByPeriod = new HashMap<>();
        Map<Long, List<String>> namesByPeriod = new HashMap<>();
        for (ApsPeriodDao.CategoryRecord rec : records) {
            if (!visibleNameById.containsKey(rec.getCategoryId())) {
                // 受限分类不可暴露给当前用户
                continue;
            }
            idsByPeriod.computeIfAbsent(rec.getPeriodId(), k -> new ArrayList<>()).add(rec.getCategoryId());
            if (canViewCatName) {
                String catName = visibleNameById.get(rec.getCategoryId());
                if (catName != null) {
                    namesByPeriod.computeIfAbsent(rec.getPeriodId(), k -> new ArrayList<>()).add(catName);
                }
            }
        }
        for (ApsPeriodVO vo : vos) {
            vo.setCategoryIds(idsByPeriod.getOrDefault(vo.getId(), List.of()));
            if (canViewCatName) {
                vo.setCategoryNames(namesByPeriod.getOrDefault(vo.getId(), List.of()));
            }
        }
    }

    /** 将周期行视图转换为服务端可读导出行模型。 */
    private ApsPeriodExcelVO toExcelRow(ApsPeriodRowVO row) {
        ApsPeriodExcelVO excel = new ApsPeriodExcelVO();
        excel.setSortOrder(row.getSortOrder() == null ? "" : String.valueOf(row.getSortOrder()));
        excel.setNodeName(StringUtils.defaultString(row.getNodeName()));
        excel.setNodeType(describeNodeType(row.getNodeType()));
        excel.setScheduleType(ApsWorkflowEntity.ScheduleType.describe(row.getScheduleType()));
        excel.setPreviousNodeName(StringUtils.defaultString(row.getPreviousNodeName()));
        excel.setNextNodeName(StringUtils.defaultString(row.getNextNodeName()));
        boolean pending = Boolean.TRUE.equals(row.getPendingFlag());
        if (pending && row.getId() == null) {
            excel.setReadyDays(TEXT_PENDING);
            excel.setProductionDays(TEXT_PENDING);
            excel.setSummaryDays("");
            excel.setWarningDays("");
            excel.setTargetCapacity("");
            excel.setParallelFlag("");
        } else {
            excel.setReadyDays(row.getReadyDays() == null ? "" : String.valueOf(row.getReadyDays()));
            excel.setProductionDays(row.getProductionDays() == null ? "" : String.valueOf(row.getProductionDays()));
            excel.setSummaryDays(row.getSummaryDays() == null ? "" : String.valueOf(row.getSummaryDays()));
            excel.setWarningDays(row.getWarningDays() == null ? "" : String.valueOf(row.getWarningDays()));
            excel.setTargetCapacity(formatDecimal(row.getTargetCapacity()));
            excel.setParallelFlag(isSubProcessNode(row.getNodeType())
                    ? ApsPeriodEntity.ParallelFlag.describe(row.getParallelFlag()) : "");
        }
        if (row.getDiffDays() == null) {
            excel.setDiffDays("");
        } else {
            excel.setDiffDays(row.getDiffDays() > 0 ? "+" + row.getDiffDays() : String.valueOf(row.getDiffDays()));
        }
        return excel;
    }

    /** 校验订单展开与重排必需的全部三档字段查看权。 */
    private void requireOrderFieldViewPermissions(Long periodId) {
        boolean ok = fieldAccess.canView(ApsPeriodEntity.RESOURCE, FIELD_NAME)
                && fieldAccess.canView(ApsPeriodEntity.RESOURCE, FIELD_WORKFLOW_ID)
                && fieldAccess.canView(ApsPeriodEntity.RESOURCE, FIELD_DISABLED_FLAG)
                && fieldAccess.canView(ApsPeriodEntity.RESOURCE, GROUP_ROWS)
                && fieldAccess.canView(ApsWorkflowEntity.RESOURCE, FIELD_NAME)
                && fieldAccess.canView(ApsWorkflowEntity.RESOURCE, FIELD_ORDER_TYPE)
                && fieldAccess.canView(ApsWorkflowEntity.RESOURCE, GROUP_ROWS)
                && fieldAccess.canView(ApsWorkflowEntity.RESOURCE_ROW, FIELD_NODE_ID)
                && fieldAccess.canView(ApsWorkflowEntity.RESOURCE_ROW, FIELD_SCHEDULE_TYPE)
                && fieldAccess.canView(ApsWorkflowEntity.RESOURCE_ROW, FIELD_SORT_ORDER)
                && fieldAccess.canView(ApsNodeEntity.RESOURCE, FIELD_NAME)
                && fieldAccess.canView(ApsNodeEntity.RESOURCE, FIELD_NODE_TYPE);
        if (!ok) {
            throw businessError(UserErrorCode.NO_PERMISSION, "缺少完整排产方案、流程或生产节点字段查看权限，无法展开方案",
                    "订单查询周期方案", String.valueOf(periodId));
        }
    }

    private void requireRowFieldWrite(String fieldCode) {
        requirePermission(ApsPeriodEntity.PERM_ROW_UPDATE, "缺少编辑周期节点参数权限");
        fieldAccess.requireEdit(ApsPeriodEntity.RESOURCE, GROUP_ROWS);
        fieldAccess.requireEdit(ApsPeriodEntity.RESOURCE_ROW, fieldCode);
    }

    private boolean canReadWorkflowEntity(Long workflowId) {
        if (workflowId == null || !hasPermission(ApsWorkflowEntity.PERM_QUERY)) {
            return false;
        }
        return apsWorkflowDao.selectCount(dataScopeOperations.read(
                Wrappers.lambdaQuery(ApsWorkflowEntity.class).eq(ApsWorkflowEntity::getId, workflowId),
                DataScopeTypeEnum.APS_WORKFLOW,
                ApsWorkflowEntity::getDepartmentId
        )) > 0;
    }

    private void requireReadableWorkflow(Long workflowId, String action) {
        if (!canReadWorkflowEntity(workflowId)) {
            throw businessError(UserErrorCode.NO_PERMISSION, "无权访问该生产周期关联的生产流程",
                    action, String.valueOf(workflowId));
        }
    }

    private ApsPeriodEntity readPeriodInScope(Long id, String action) {
        ApsPeriodEntity entity = super.baseMapper.selectOne(dataScopeOperations.read(
                Wrappers.lambdaQuery(ApsPeriodEntity.class).eq(ApsPeriodEntity::getId, id),
                DataScopeTypeEnum.APS_PERIOD,
                ApsPeriodEntity::getDepartmentId
        ));
        if (entity == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "生产周期不存在或无权访问", action, String.valueOf(id));
        }
        return entity;
    }

    private ApsPeriodEntity lockAndCheckPeriod(Long id, Integer expectedVersion,
                                               ResolvedDataScope scope, String action) {
        ApsPeriodEntity current = super.baseMapper.lockPeriod(id);
        if (current == null || !isWithinScope(current, scope)) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "生产周期不存在或无权操作", action, String.valueOf(id));
        }
        if (!Objects.equals(current.getVersion(), expectedVersion)) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "生产周期数据已变更，请刷新后重试",
                    action, String.valueOf(id));
        }
        return current;
    }

    private void touchPeriodVersion(Long periodId, Integer expectedVersion,
                                    ResolvedDataScope scope, String action) {
        int affected = super.baseMapper.touchVersion(periodId, expectedVersion,
                RequestUtil.getRequestUserId(), DateUtil.now(), scope);
        if (affected != 1) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "生产周期数据已变更，请刷新后重试",
                    action, String.valueOf(periodId));
        }
    }

    private void assertUniqueName(String name, Long excludeId, String action) {
        var wrapper = Wrappers.lambdaQuery(ApsPeriodEntity.class)
                .apply("TRIM(name) = {0}", name);
        if (excludeId != null) {
            wrapper.ne(ApsPeriodEntity::getId, excludeId);
        }
        if (super.count(wrapper) > 0) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "周期名称已存在", action, name);
        }
    }

    private void assertNonNegativeDays(Integer days, String label, String action) {
        if (days != null && days < 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, label + "不能小于 0", action, String.valueOf(days));
        }
    }

    private Map<Long, Integer> loadPersistedNodeTypes(List<ApsWorkflowDao.RowRecord> wfRows) {
        if (wfRows == null || wfRows.isEmpty()) {
            return Map.of();
        }
        Set<Long> nodeIds = wfRows.stream().map(ApsWorkflowDao.RowRecord::getNodeId).collect(Collectors.toSet());
        List<ApsNodeEntity> nodes = apsNodeDao.selectBatchIds(nodeIds);
        if (nodes == null || nodes.isEmpty()) {
            return Map.of();
        }
        Map<Long, Integer> map = new HashMap<>(nodes.size());
        for (ApsNodeEntity node : nodes) {
            if (node != null && node.getId() != null) {
                map.put(node.getId(), node.getNodeType());
            }
        }
        return map;
    }

    private Map<Long, ApsNodeEntity> loadActiveNodeEntitiesByIds(List<Long> nodeIds) {
        if (nodeIds == null || nodeIds.isEmpty()) {
            return Map.of();
        }
        List<ApsNodeEntity> nodes = apsNodeDao.selectBatchIds(nodeIds);
        if (nodes == null || nodes.isEmpty()) {
            return Map.of();
        }
        return nodes.stream()
                .filter(n -> n != null && n.getId() != null)
                .collect(Collectors.toMap(ApsNodeEntity::getId, Function.identity(), (a, b) -> a));
    }

    private Map<Long, ApsNodeEntity> lockNodesByIds(List<Long> sortedNodeIds) {
        if (sortedNodeIds == null || sortedNodeIds.isEmpty()) {
            return Map.of();
        }
        List<ApsNodeEntity> locked = apsNodeDao.lockNodes(sortedNodeIds);
        if (locked == null || locked.isEmpty()) {
            return Map.of();
        }
        return locked.stream().collect(Collectors.toMap(ApsNodeEntity::getId, Function.identity(), (a, b) -> a));
    }

    private Map<Long, ApsNodeVO> loadAuthorizedNodes(Collection<Long> ids) {
        if (ids.isEmpty() || !hasPermission(ApsNodeEntity.PERM_QUERY)) {
            return Map.of();
        }
        List<ApsNodeVO> list = apsNodeService.queryReferences(List.copyOf(ids), null);
        if (list == null || list.isEmpty()) {
            return Map.of();
        }
        return list.stream().collect(Collectors.toMap(ApsNodeVO::getId, Function.identity(), (a, b) -> a));
    }

    private ApsPeriodQueryDTO prepareSafeQuery(ApsPeriodQueryDTO raw) {
        ApsPeriodQueryDTO safe = new ApsPeriodQueryDTO();
        safe.setPageNum(raw.getPageNum());
        safe.setPageSize(raw.getPageSize());
        safe.setName(fieldAccess.canView(ApsPeriodEntity.RESOURCE, FIELD_NAME)
                ? escapeLike(StringUtils.stripToNull(raw.getName())) : null);
        safe.setOrderType(fieldAccess.canView(ApsWorkflowEntity.RESOURCE, FIELD_ORDER_TYPE) ? raw.getOrderType() : null);
        if (fieldAccess.canView(ApsPeriodEntity.RESOURCE, FIELD_DISABLED_FLAG)) {
            safe.setDisabledFlag(raw.getDisabledFlag());
            safe.setOnlyEnabled(raw.getOnlyEnabled());
        }
        safe.setHeaderSort(raw.getHeaderSort());
        if (raw.getHeaderFilters() != null && !raw.getHeaderFilters().isEmpty()) {
            List<PageParam.HeaderFilter> translated = new ArrayList<>(raw.getHeaderFilters().size());
            for (PageParam.HeaderFilter hf : raw.getHeaderFilters()) {
                PageParam.HeaderFilter copy = new PageParam.HeaderFilter();
                copy.setField(hf.getField());
                copy.setValue(translateHeaderFilter(hf.getField(), hf.getValue()));
                translated.add(copy);
            }
            safe.setHeaderFilters(translated);
        }
        PageUtil.validateHeaders(safe);
        return safe;
    }

    private String translateHeaderFilter(String field, String rawValue) {
        String trimmed = StringUtils.stripToNull(rawValue);
        if (trimmed == null) {
            return HEADER_NO_MATCH;
        }
        if ("disabledFlag".equals(field)) {
            return matchEnumValue(ApsPeriodEntity.DisabledFlag.values(), trimmed);
        }
        return escapeLike(trimmed);
    }

    private String matchEnumValue(BaseEnum[] enums, String keyword) {
        for (BaseEnum item : enums) {
            if (String.valueOf(item.getValue()).equals(keyword) || item.getDesc().equals(keyword)) {
                return String.valueOf(item.getValue());
            }
        }
        return HEADER_NO_MATCH;
    }

    private Long creationDepartment(ResolvedDataScope scope) {
        RequestUser user = RequestUtil.getRequestUser();
        Long deptId = user == null ? null : user.getDepartmentId();
        if (deptId == null || deptId <= 0) {
            throw businessError(UserErrorCode.NO_PERMISSION, "当前账号未归属有效部门，无法建档", "新建生产周期", "dept");
        }
        if (scope == null || scope.kind() == null) {
            throw businessError(UserErrorCode.NO_PERMISSION, "缺少生产周期写数据范围权限", "新建生产周期", "scope");
        }
        boolean allowed = switch (scope.kind()) {
            case ALL -> true;
            case SELF -> scope.departmentId() == null || Objects.equals(scope.departmentId(), deptId);
            case DEPARTMENTS, SELF_OR_DEPARTMENTS -> scope.departmentIds() != null
                    && scope.departmentIds().contains(deptId);
            default -> false;
        };
        if (!allowed) {
            throw businessError(UserErrorCode.NO_PERMISSION, "当前数据范围不支持在本部门建档",
                    "新建生产周期", String.valueOf(deptId));
        }
        return deptId;
    }

    private boolean isWithinScope(ApsPeriodEntity entity, ResolvedDataScope scope) {
        return matchesScope(entity.getCreateBy(), entity.getDepartmentId(), scope);
    }

    private boolean isWorkflowWithinScope(ApsWorkflowEntity entity, ResolvedDataScope scope) {
        return matchesScope(entity.getCreateBy(), entity.getDepartmentId(), scope);
    }

    private boolean isNodeWithinScope(ApsNodeEntity entity, ResolvedDataScope scope) {
        return matchesScope(entity.getCreateBy(), entity.getDepartmentId(), scope);
    }

    private boolean matchesScope(Long createBy, Long departmentId, ResolvedDataScope scope) {
        if (scope == null || scope.kind() == null) {
            return false;
        }
        return switch (scope.kind()) {
            case ALL -> true;
            case SELF -> scope.userId() != null && Objects.equals(createBy, scope.userId())
                    && (scope.departmentId() == null || Objects.equals(departmentId, scope.departmentId()));
            case DEPARTMENTS -> scope.departmentIds() != null && scope.departmentIds().contains(departmentId);
            case SELF_OR_DEPARTMENTS -> (scope.userId() != null && Objects.equals(createBy, scope.userId()))
                    || (scope.departmentIds() != null && scope.departmentIds().contains(departmentId));
            default -> false;
        };
    }

    private List<Long> extractDistinctCheckedIds(List<Long> rawIds, String label, String action) {
        if (rawIds == null || rawIds.isEmpty()) {
            return List.of();
        }
        Set<Long> seen = new LinkedHashSet<>(rawIds.size());
        for (Long id : rawIds) {
            if (id == null || id <= 0) {
                throw businessError(UserErrorCode.PARAM_ERROR, label + "主键不合法", action, String.valueOf(id));
            }
            if (!seen.add(id)) {
                throw businessError(UserErrorCode.PARAM_ERROR, label + "存在重复项", action, String.valueOf(id));
            }
        }
        return List.copyOf(seen);
    }

    private void assertNoOverlap(List<Long> added, List<Long> removed, String message, String action) {
        if (added.isEmpty() || removed.isEmpty()) {
            return;
        }
        Set<Long> removedSet = new HashSet<>(removed);
        for (Long id : added) {
            if (removedSet.contains(id)) {
                throw businessError(UserErrorCode.PARAM_ERROR, message, action, String.valueOf(id));
            }
        }
    }

    private void requirePermission(String perm, String message) {
        if (!hasPermission(perm)) {
            throw businessError(UserErrorCode.NO_PERMISSION, message, "权限校验", perm);
        }
    }

    private boolean hasPermission(String permission) {
        RequestUser user = RequestUtil.getRequestUser();
        if (user != null && Boolean.TRUE.equals(user.getAdministratorFlag())) {
            return true;
        }
        UserPermission grants = RequestUtil.getUserPermission();
        return grants != null && grants.getPermissionList() != null
                && grants.getPermissionList().contains(permission);
    }

    private void publishAuditEventAfterCommit(Long targetId,
                                              DataChangeLogActionEnum action,
                                              String operation,
                                              List<AuditFieldChange> changes) {
        if (auditEventPublisher == null) {
            return;
        }
        AuditContext context = AuditContextHolder.get();
        if (context == null) {
            RequestUser user = RequestUtil.getRequestUser();
            context = AuditContext.builder()
                    .requestId(UUID.randomUUID().toString())
                    .userId(user == null ? null : user.getUserId())
                    .userType(user == null || user.getUserType() == null ? null : user.getUserType().getValue())
                    .userName(user == null ? null : user.getUserName())
                    .occurTime(DateUtil.now())
                    .clientIp(user == null ? null : user.getIp())
                    .userAgent(user == null ? null : user.getUserAgent())
                    .build();
        }
        List<AuditFieldChange> safeChanges = changes == null ? List.of() : List.copyOf(changes);
        String summary = safeChanges.isEmpty() ? operation : operation + "，变更字段 " + safeChanges.size() + " 个";
        DataChangeAuditEventCommand command = new DataChangeAuditEventCommand(
                context,
                targetId,
                DataChangeLogBusinessTypeEnum.APS_PERIOD_VALUE,
                action.getValue(),
                AuditChangeSourceTypeEnum.HUMAN.getValue(),
                null,
                operation,
                null,
                null,
                null,
                null,
                summary,
                safeChanges
        );
        if (TransactionSynchronizationManager.isSynchronizationActive()
                && TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    auditEventPublisher.publish(command);
                }
            });
            return;
        }
        auditEventPublisher.publish(command);
    }

    private BusinessException businessError(UserErrorCode code, String msg, String action, String keyValue) {
        BusinessException exception = new BusinessException(code, msg);
        log.error("{} - {}, key: {}", BIZ_NAME, action, keyValue, exception);
        return exception;
    }

    private static boolean isSubProcessNode(Integer nodeType) {
        return nodeType != null && nodeType == SUB_PROCESS_NODE_TYPE;
    }

    private static boolean hasMainScheduleRow(List<ApsWorkflowDao.RowRecord> rows) {
        for (ApsWorkflowDao.RowRecord r : rows) {
            if (ApsWorkflowEntity.ScheduleType.MAIN.equalsValue(r.getScheduleType())) {
                return true;
            }
        }
        return false;
    }

    private static Map<Long, List<ApsWorkflowDao.ChildRecord>> groupWorkflowChildren(
            List<ApsWorkflowDao.ChildRecord> wfChildren) {
        if (wfChildren == null || wfChildren.isEmpty()) {
            return Map.of();
        }
        Map<Long, List<ApsWorkflowDao.ChildRecord>> map = new LinkedHashMap<>();
        for (ApsWorkflowDao.ChildRecord child : wfChildren) {
            map.computeIfAbsent(child.getWorkflowRowId(), k -> new ArrayList<>()).add(child);
        }
        return map;
    }

    private static Map<Long, ApsPeriodRowDTO.Child> indexChildOverrides(ApsPeriodRowDTO rowOverride) {
        if (rowOverride == null || rowOverride.getChildren() == null || rowOverride.getChildren().isEmpty()) {
            return Map.of();
        }
        return rowOverride.getChildren().stream()
                .collect(Collectors.toMap(ApsPeriodRowDTO.Child::getWorkflowChildId, Function.identity(), (a, b) -> a));
    }

    private static ApsPeriodDao.RowRecord copyRowRecord(ApsPeriodDao.RowRecord src) {
        ApsPeriodDao.RowRecord copy = new ApsPeriodDao.RowRecord();
        copy.setId(src.getId());
        copy.setPeriodId(src.getPeriodId());
        copy.setWorkflowRowId(src.getWorkflowRowId());
        copy.setReadyDays(src.getReadyDays());
        copy.setProductionDays(src.getProductionDays());
        copy.setWarningDays(src.getWarningDays());
        copy.setTargetCapacity(src.getTargetCapacity());
        copy.setParallelFlag(src.getParallelFlag());
        return copy;
    }

    private static ApsPeriodDao.ChildRecord copyChildRecord(ApsPeriodDao.ChildRecord src) {
        ApsPeriodDao.ChildRecord copy = new ApsPeriodDao.ChildRecord();
        copy.setId(src.getId());
        copy.setPeriodRowId(src.getPeriodRowId());
        copy.setWorkflowChildId(src.getWorkflowChildId());
        copy.setSelectedFlag(src.getSelectedFlag());
        copy.setReadyDays(src.getReadyDays());
        copy.setProductionDays(src.getProductionDays());
        copy.setWarningDays(src.getWarningDays());
        return copy;
    }

    private static boolean sameBigDecimal(BigDecimal a, BigDecimal b) {
        if (a == null && b == null) {
            return true;
        }
        if (a == null || b == null) {
            return false;
        }
        return a.compareTo(b) == 0;
    }

    private static String formatDecimal(BigDecimal value) {
        if (value == null) {
            return "";
        }
        return value.stripTrailingZeros().toPlainString();
    }

    private static String describeNodeType(Integer nodeType) {
        if (nodeType == null) {
            return "";
        }
        for (ApsNodeEntity.NodeType item : ApsNodeEntity.NodeType.values()) {
            if (item.getValue().equals(nodeType)) {
                return item.getDesc();
            }
        }
        return String.valueOf(nodeType);
    }

    private static String escapeLike(String value) {
        if (value == null) {
            return null;
        }
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    /** 内部装配返回值封装（供详情、明细查询、导出与工作簿复用）。 */
    private record RowAssembly(Integer workflowVersion,
                               List<ApsPeriodRowVO> rows,
                               List<ApsPeriodRowVO.Child> flatChildren) {
    }
}
