package com.diluxue.diplus.boot.module.business.aps.workflow.service.impl;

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
import com.diluxue.diplus.base.module.support.dict.dao.DictDao;
import com.diluxue.diplus.base.module.support.dict.dao.DictDataDao;
import com.diluxue.diplus.base.module.support.dict.domain.entity.DictDataEntity;
import com.diluxue.diplus.base.module.support.dict.domain.entity.DictEntity;
import com.diluxue.diplus.boot.module.business.aps.node.dao.ApsNodeDao;
import com.diluxue.diplus.boot.module.business.aps.node.domain.entity.ApsNodeEntity;
import com.diluxue.diplus.boot.module.business.aps.node.domain.vo.ApsNodeVO;
import com.diluxue.diplus.boot.module.business.aps.node.service.ApsNodeService;
import com.diluxue.diplus.boot.module.business.aps.workflow.dao.ApsWorkflowDao;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.dto.ApsWorkflowActionDTO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.dto.ApsWorkflowAddDTO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.dto.ApsWorkflowCalculationDTO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.dto.ApsWorkflowRowDTO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.dto.ApsWorkflowUpdateDTO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.dto.query.ApsWorkflowQueryDTO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.entity.ApsWorkflowEntity;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.vo.ApsWorkflowCalculationVO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.vo.ApsWorkflowExcelVO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.vo.ApsWorkflowRowVO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.vo.ApsWorkflowVO;
import com.diluxue.diplus.boot.module.business.aps.workflow.service.ApsWorkflowService;
import com.diluxue.diplus.boot.module.business.order.dao.ProductionMilestoneDao;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import com.diluxue.diplus.boot.module.business.process.group.dao.ProcessGroupDao;
import com.diluxue.diplus.boot.module.business.process.group.domain.entity.ProcessGroupEntity;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.department.dao.DepartmentDao;
import com.diluxue.diplus.boot.module.system.department.domain.entity.DepartmentEntity;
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

import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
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
 * 排产档案生产流程核心业务服务实现。
 *
 * <p>集中维护流程主档、流程节点行、多选关联（工序组/部门）、子流程节点、推算目标及参与周期节点：
 * 保证主排产唯一、最末节点至多一个、父链回主与含控制边有向图双重无环校验、推算依赖无环校验、
 * 相邻上下移最小连续撞号段重排、默认推算生成与缺必填动态字段原子回滚补填、跨表与订单删改拦截及字段级动态权限。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ApsWorkflowServiceImpl extends ServiceImpl<ApsWorkflowDao, ApsWorkflowEntity>
        implements ApsWorkflowService {

    /** 统一日志业务归属名称。 */
    private static final String BIZ_NAME = "排产档案-生产流程";

    /** 系统部门查询权限码。 */
    private static final String PERM_DEPARTMENT_QUERY = "system:department:query";

    /** 导出多值中文连接符。 */
    private static final String JOIN_SEPARATOR = "、";

    /** 导出布尔值文字。 */
    private static final String TEXT_YES = "是";
    private static final String TEXT_NO = "否";

    /** 表头筛选无命中哨兵值。 */
    private static final String HEADER_NO_MATCH = "__NO_MATCH__";

    /** 明细分组标识常量。 */
    private static final String GROUP_ROWS = "rows";
    private static final String GROUP_CHILDREN = "children";
    private static final String GROUP_CALCULATIONS = "calculations";
    private static final String GROUP_TERMS = "terms";

    /** 常用字段权限编码常量。 */
    private static final String FIELD_NAME = "name";
    private static final String FIELD_ORDER_TYPE = "orderType";
    private static final String FIELD_ORDER_CLASS = "orderClass";
    private static final String FIELD_NODE_ID = "nodeId";
    private static final String FIELD_NODE_TYPE = "nodeType";
    private static final String FIELD_SCHEDULE_TYPE = "scheduleType";
    private static final String FIELD_PREVIOUS_ROW_ID = "previousRowId";
    private static final String FIELD_NEXT_ROW_ID = "nextRowId";
    private static final String FIELD_PROCESS_GROUP_IDS = "processGroupIds";
    private static final String FIELD_DEPARTMENT_IDS = "departmentIds";
    private static final String FIELD_SORT_ORDER = "sortOrder";
    private static final String FIELD_CONTROL_ROW_ID = "controlRowId";
    private static final String FIELD_END_FLAG = "endFlag";
    private static final String FIELD_START_TYPE = "startType";
    private static final String FIELD_START_ROW_ID = "startRowId";
    private static final String FIELD_TARGET_ROW_ID = "targetRowId";
    private static final String FIELD_WORKFLOW_ROW_ID = "workflowRowId";
    private static final String FIELD_MODE = "mode";

    private final FieldAccess fieldAccess;
    private final DataScopeOperations dataScopeOperations;
    private final DataScopeResolver dataScopeResolver;
    private final PageDesignService pageDesignService;
    private final SnowflakeIdGenerator snowflakeIdGenerator;
    private final UserService userService;
    private final AuditEventPublisher auditEventPublisher;
    private final ApsNodeService apsNodeService;
    private final ApsNodeDao apsNodeDao;
    private final ProcessGroupDao processGroupDao;
    private final DepartmentDao departmentDao;
    private final TradeOrderDao tradeOrderDao;
    private final ProductionMilestoneDao productionMilestoneDao;
    private final DictDao dictDao;
    private final DictDataDao dictDataDao;

    /**
     * 分页查询生产流程主档列表（按数据范围、动态字段、名称/订单类型及表头条件同源过滤排序）。
     *
     * @param query 分页与筛选参数
     * @return 生产流程分页视图结果
     */
    @Override
    public PageResult<ApsWorkflowVO> queryPage(ApsWorkflowQueryDTO query) {
        ApsWorkflowQueryDTO raw = query == null ? new ApsWorkflowQueryDTO() : query;
        if (raw.getPageNum() == null || raw.getPageNum() < 1 || raw.getPageSize() == null || raw.getPageSize() < 1) {
            throw businessError(UserErrorCode.PARAM_ERROR, "页码和每页条数必须为正整数", "分页查询", "page");
        }
        log.info("{} - 分页查询开始, pageNum: {}", BIZ_NAME, raw.getPageNum());
        ApsWorkflowQueryDTO safeQuery = prepareSafeQuery(raw);
        Page<ApsWorkflowVO> page = PageUtil.convert2PageQuery(safeQuery);
        safeQuery.prepareFilters(pageDesignService, ApsWorkflowEntity.RESOURCE, raw.getExtensionFilter());
        ResolvedDataScope scope = dataScopeResolver.read(DataScopeTypeEnum.APS_WORKFLOW);
        List<ApsWorkflowVO> rows = super.baseMapper.queryPage(page, safeQuery, scope);
        if (!rows.isEmpty()) {
            fillOrderClassNames(rows);
            pageDesignService.fill(ApsWorkflowEntity.RESOURCE, rows);
            userService.fillAuditNames(rows, ApsWorkflowEntity.RESOURCE, false);
        }
        return PageUtil.convert2PageResult(page, rows);
    }

    /**
     * 查询单条生产流程主档详情（含版本号、主档动态字段、授权节点行与子流程及审计人姓名）。
     *
     * @param id 生产流程主键 ID
     * @return 生产流程详情视图对象
     */
    @Override
    public ApsWorkflowVO queryDetail(Long id) {
        if (id == null || id <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "生产流程 ID 不合法", "查询详情", String.valueOf(id));
        }
        log.info("{} - 查询详情, workflowId: {}", BIZ_NAME, id);
        RequestUtil.verifyCurrentSession();
        ApsWorkflowEntity entity = readWorkflowInScope(id, "查询详情");
        ApsWorkflowVO vo = BeanUtil.copy(entity, ApsWorkflowVO.class);
        fillOrderClassNames(List.of(vo));
        pageDesignService.fill(ApsWorkflowEntity.RESOURCE, List.of(vo));
        userService.fillAuditNames(List.of(vo), ApsWorkflowEntity.RESOURCE, true);
        if (fieldAccess.canView(ApsWorkflowEntity.RESOURCE, GROUP_ROWS)) {
            RowAssembly assembly = assembleRows(entity.getId(), null, null, true);
            vo.setRows(assembly.rows());
            if (fieldAccess.canView(ApsWorkflowEntity.RESOURCE, GROUP_CHILDREN)) {
                vo.setChildren(assembly.flatChildren());
            }
        }
        return vo;
    }

    /**
     * 查询生产流程下拉候选选项（按数据范围、订单类型、是否要求含主排产行与名称查看权裁剪）。
     *
     * @param query 候选查询条件
     * @return 防泄露下拉选项列表
     */
    @Override
    public List<SelectOptionVO> queryOptions(ApsWorkflowQueryDTO query) {
        boolean canViewName = fieldAccess.canView(ApsWorkflowEntity.RESOURCE, FIELD_NAME);
        ApsWorkflowQueryDTO safe = new ApsWorkflowQueryDTO();
        if (query != null) {
            safe.setName(canViewName ? StringUtils.stripToNull(query.getName()) : null);
            safe.setOrderType(query.getOrderType());
            safe.setRequireMainRow(query.getRequireMainRow());
        }
        log.info("{} - 查询下拉候选, orderType: {}, requireMainRow: {}", BIZ_NAME, safe.getOrderType(), safe.getRequireMainRow());
        ResolvedDataScope scope = dataScopeResolver.read(DataScopeTypeEnum.APS_WORKFLOW);
        List<ApsWorkflowEntity> rows = super.baseMapper.queryOptions(safe, scope);
        List<SelectOptionVO> options = new ArrayList<>(rows.size());
        for (ApsWorkflowEntity row : rows) {
            options.add(new SelectOptionVO(row.getId(), canViewName ? StringUtils.defaultString(row.getName()) : ""));
        }
        return options;
    }

    /**
     * 新建生产流程主档（支持空流程，按业务规则补齐默认口径并校验名称唯一与动态必填）。
     *
     * @param input 经过字段权限过滤的新增请求参数
     * @return 新建生产流程雪花主键 ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(
            businessType = DataChangeLogBusinessTypeEnum.APS_WORKFLOW_VALUE,
            action = DataChangeLogActionEnum.INSERT,
            targetDataId = "#result",
            operation = "新建生产流程"
    )
    public Long create(ApsWorkflowAddDTO input) {
        if (input.getDesignRevision() != null) {
            pageDesignService.verifyRevision(ApsWorkflowEntity.RESOURCE, input.getDesignRevision());
        }
        ResolvedDataScope scope = dataScopeResolver.resolve(DataScopeTypeEnum.APS_WORKFLOW);
        Long departmentId = creationDepartment(scope);

        String name = StringUtils.stripToNull(input.getName());
        if (name == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "流程名称不能为空", "新建生产流程", "blank");
        }
        String orderClass = StringUtils.stripToNull(input.getOrderClass());
        if (orderClass != null) {
            validateOrderClassValue(orderClass, "新建生产流程");
        }
        log.info("{} - 新建生产流程开始, name: {}", BIZ_NAME, name);
        assertUniqueName(name, null, "新建生产流程");

        ApsWorkflowEntity entity = new ApsWorkflowEntity();
        entity.setName(name);
        entity.setOrderType(input.getOrderType() == null
                ? ApsWorkflowEntity.OrderType.BULK.getValue() : input.getOrderType());
        entity.setReverseDateType(input.getReverseDateType() == null
                ? ApsWorkflowEntity.ReverseDateType.EX_FACTORY.getValue() : input.getReverseDateType());
        entity.setStartDateCalc(input.getStartDateCalc() == null
                ? ApsWorkflowEntity.StartDateCalc.END_MINUS_READY_AND_PROD.getValue() : input.getStartDateCalc());
        entity.setOrderClass(orderClass);
        entity.setBillTag(input.getBillTag());
        entity.setReportType(input.getReportType() == null
                ? ApsWorkflowEntity.ReportType.IN_ORDER.getValue() : input.getReportType());
        entity.setForwardDateType(input.getForwardDateType() == null
                ? ApsWorkflowEntity.ForwardDateType.ORDER_DATE.getValue() : input.getForwardDateType());
        entity.setDelayDayType(input.getDelayDayType() == null
                ? ApsWorkflowEntity.DelayDayType.LATEST_DATE.getValue() : input.getDelayDayType());
        entity.setDepartmentId(departmentId);
        entity.setVersion(0);
        entity.setDeleted(DeletedEnum.NOT_DELETED.getValue());

        pageDesignService.validateRequired(ApsWorkflowEntity.RESOURCE, entity, null);
        RequestUtil.verifyCurrentSession();
        try {
            if (!super.save(entity)) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "保存生产流程失败，请重试", "新建生产流程", name);
            }
        } catch (DuplicateKeyException duplicate) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "流程名称已存在", "新建生产流程", name);
        }
        Long workflowId = entity.getId();
        pageDesignService.save(ApsWorkflowEntity.RESOURCE, workflowId, input.getExtensions(), true);
        log.info("{} - 新建生产流程成功, workflowId: {}", BIZ_NAME, workflowId);
        return workflowId;
    }

    /**
     * 编辑生产流程主档（锁行合并有权差异；改订单类型时重验全部行与子行及大货周期订单绑定）。
     *
     * @param input 经过字段权限过滤的编辑请求参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(
            businessType = DataChangeLogBusinessTypeEnum.APS_WORKFLOW_VALUE,
            action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#args[0].id",
            operation = "编辑生产流程"
    )
    public void update(ApsWorkflowUpdateDTO input) {
        Long workflowId = input.getId();
        if (input.getDesignRevision() != null) {
            pageDesignService.verifyRevision(ApsWorkflowEntity.RESOURCE, input.getDesignRevision());
        }
        log.info("{} - 编辑生产流程开始, workflowId: {}", BIZ_NAME, workflowId);
        ResolvedDataScope scope = dataScopeResolver.resolve(DataScopeTypeEnum.APS_WORKFLOW);
        ApsWorkflowEntity current = lockAndCheckWorkflow(workflowId, input.getVersion(), scope, "编辑生产流程");

        ApsWorkflowUpdateDTO original = BeanUtil.copy(current, ApsWorkflowUpdateDTO.class);
        ApsWorkflowUpdateDTO merged = fieldAccess.merge(original, input);

        String nextName = StringUtils.stripToNull(merged.getName());
        if (nextName == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "流程名称不能为空", "编辑生产流程", String.valueOf(workflowId));
        }
        Integer nextOrderType = merged.getOrderType() == null ? current.getOrderType() : merged.getOrderType();
        if (ApsWorkflowEntity.OrderType.of(nextOrderType) == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "适用订单类型取值不合法", "编辑生产流程", String.valueOf(workflowId));
        }
        String nextOrderClass = StringUtils.stripToNull(merged.getOrderClass());
        if (nextOrderClass != null && !Objects.equals(nextOrderClass, current.getOrderClass())) {
            validateOrderClassValue(nextOrderClass, "编辑生产流程");
        }

        // 名称变化时校验同公司未删除名称唯一
        if (!Objects.equals(current.getName(), nextName)) {
            assertUniqueName(nextName, workflowId, "编辑生产流程");
        }

        // 流程适用订单类型变更时，重验全部流程行与子行节点兼容性，改出大货前检查关联周期的订单引用
        if (!Objects.equals(current.getOrderType(), nextOrderType)) {
            validateOrderTypeChange(current, nextOrderType);
        }

        ApsWorkflowEntity candidate = BeanUtil.copy(current, ApsWorkflowEntity.class);
        candidate.setName(nextName);
        candidate.setOrderType(nextOrderType);
        candidate.setReverseDateType(merged.getReverseDateType());
        candidate.setStartDateCalc(merged.getStartDateCalc());
        candidate.setOrderClass(nextOrderClass);
        candidate.setBillTag(merged.getBillTag());
        candidate.setReportType(merged.getReportType());
        candidate.setForwardDateType(merged.getForwardDateType());
        candidate.setDelayDayType(merged.getDelayDayType());
        pageDesignService.validateRequired(ApsWorkflowEntity.RESOURCE, candidate, current);

        LambdaUpdateWrapper<ApsWorkflowEntity> wrapper = Wrappers.lambdaUpdate(ApsWorkflowEntity.class)
                .eq(ApsWorkflowEntity::getId, workflowId);
        wrapper.set(!Objects.equals(current.getName(), nextName), ApsWorkflowEntity::getName, nextName);
        wrapper.set(!Objects.equals(current.getOrderType(), nextOrderType), ApsWorkflowEntity::getOrderType, nextOrderType);
        wrapper.set(!Objects.equals(current.getReverseDateType(), merged.getReverseDateType()),
                ApsWorkflowEntity::getReverseDateType, merged.getReverseDateType());
        wrapper.set(!Objects.equals(current.getStartDateCalc(), merged.getStartDateCalc()),
                ApsWorkflowEntity::getStartDateCalc, merged.getStartDateCalc());
        wrapper.set(!Objects.equals(current.getOrderClass(), nextOrderClass),
                ApsWorkflowEntity::getOrderClass, nextOrderClass);
        wrapper.set(!Objects.equals(current.getBillTag(), merged.getBillTag()),
                ApsWorkflowEntity::getBillTag, merged.getBillTag());
        wrapper.set(!Objects.equals(current.getReportType(), merged.getReportType()),
                ApsWorkflowEntity::getReportType, merged.getReportType());
        wrapper.set(!Objects.equals(current.getForwardDateType(), merged.getForwardDateType()),
                ApsWorkflowEntity::getForwardDateType, merged.getForwardDateType());
        wrapper.set(!Objects.equals(current.getDelayDayType(), merged.getDelayDayType()),
                ApsWorkflowEntity::getDelayDayType, merged.getDelayDayType());

        boolean extChanged = input.getExtensions() != null
                && pageDesignService.save(ApsWorkflowEntity.RESOURCE, workflowId, input.getExtensions(), false);
        if (!extChanged && StringUtils.isBlank(wrapper.getSqlSet())) {
            return;
        }

        RequestUtil.verifyCurrentSession();
        if (StringUtils.isBlank(wrapper.getSqlSet())) {
            touchWorkflowVersion(workflowId, current.getVersion(), scope, "编辑生产流程");
            return;
        }
        ApsWorkflowEntity patch = new ApsWorkflowEntity();
        patch.setVersion(current.getVersion());
        try {
            if (!super.update(patch, dataScopeOperations.update(wrapper, DataScopeTypeEnum.APS_WORKFLOW,
                    ApsWorkflowEntity::getDepartmentId))) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "生产流程数据已变更，请刷新后重试",
                        "编辑生产流程", String.valueOf(workflowId));
            }
        } catch (DuplicateKeyException duplicate) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "流程名称已存在", "编辑生产流程", nextName);
        }
        log.info("{} - 编辑生产流程成功, workflowId: {}", BIZ_NAME, workflowId);
    }

    /**
     * 批量逻辑删除生产流程主档（锁后全量校验周期主档/参数/子项及订单里程碑引用，任一冲突整批拒绝）。
     *
     * @param input 批量删除定位与版本配对列表
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(ApsWorkflowActionDTO input) {
        Map<Long, Integer> versionById = new LinkedHashMap<>();
        for (ApsWorkflowActionDTO.Item item : input.getItems()) {
            if (versionById.putIfAbsent(item.getId(), item.getVersion()) != null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "删除列表中存在重复生产流程", "删除生产流程", String.valueOf(item.getId()));
            }
        }
        List<Long> sortedIds = versionById.keySet().stream().sorted().toList();
        log.info("{} - 批量删除生产流程开始, count: {}", BIZ_NAME, sortedIds.size());
        ResolvedDataScope scope = dataScopeResolver.resolve(DataScopeTypeEnum.APS_WORKFLOW);

        List<ApsWorkflowEntity> locked = super.baseMapper.lockWorkflows(sortedIds);
        if (locked.size() != sortedIds.size()) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "存在已删除或不存在的生产流程，请刷新后重试",
                    "删除生产流程", String.valueOf(sortedIds.size()));
        }
        Map<Long, ApsWorkflowEntity> byId = locked.stream()
                .collect(Collectors.toMap(ApsWorkflowEntity::getId, Function.identity()));

        Map<Long, List<ApsWorkflowDao.RowRecord>> rowsByWorkflow = new LinkedHashMap<>();
        Map<Long, List<ApsWorkflowDao.CalcRecord>> calcsByWorkflow = new LinkedHashMap<>();
        for (Long workflowId : sortedIds) {
            ApsWorkflowEntity workflow = byId.get(workflowId);
            if (!isWithinScope(workflow, scope)) {
                throw businessError(UserErrorCode.DATA_NOT_EXIST, "生产流程不存在或无权操作",
                        "删除生产流程", String.valueOf(workflowId));
            }
            if (!Objects.equals(workflow.getVersion(), versionById.get(workflowId))) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "生产流程数据已变更，请刷新后重试",
                        "删除生产流程", String.valueOf(workflowId));
            }
            if (super.baseMapper.existsPeriodByWorkflowId(workflowId)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "该生产流程存在关联，无法删除，请先处理关联数据",
                        "删除生产流程", String.valueOf(workflowId));
            }
            List<ApsWorkflowDao.RowRecord> rows = super.baseMapper.queryRows(workflowId);
            for (ApsWorkflowDao.RowRecord row : rows) {
                if (super.baseMapper.existsPeriodRowByWorkflowRowId(row.getId())
                        || super.baseMapper.existsPeriodChildByWorkflowRowId(row.getId())
                        || productionMilestoneDao.referencesWorkflowRow(row.getId())) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "该生产流程存在关联，无法删除，请先处理关联数据",
                            "删除生产流程", String.valueOf(workflowId));
                }
            }
            rowsByWorkflow.put(workflowId, rows);
            calcsByWorkflow.put(workflowId, super.baseMapper.queryCalculations(workflowId, null, null));
        }

        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        for (Long workflowId : sortedIds) {
            ApsWorkflowEntity workflow = byId.get(workflowId);
            List<ApsWorkflowDao.RowRecord> rows = rowsByWorkflow.get(workflowId);
            List<ApsWorkflowDao.CalcRecord> calcs = calcsByWorkflow.get(workflowId);

            // 清理本流程下挂的四组明细动态值（由 saveRows 同步校验删除动态列的修改权）
            pageDesignService.saveRows(ApsWorkflowEntity.RESOURCE, workflowId, GROUP_TERMS, List.of(), List.of(), List.of(), false);
            pageDesignService.saveRows(ApsWorkflowEntity.RESOURCE, workflowId, GROUP_CALCULATIONS, List.of(), List.of(), List.of(), false);
            pageDesignService.saveRows(ApsWorkflowEntity.RESOURCE, workflowId, GROUP_CHILDREN, List.of(), List.of(), List.of(), false);
            pageDesignService.saveRows(ApsWorkflowEntity.RESOURCE, workflowId, GROUP_ROWS, List.of(), List.of(), List.of(), false);

            if (!calcs.isEmpty()) {
                List<Long> calcIds = calcs.stream().map(ApsWorkflowDao.CalcRecord::getId).toList();
                super.baseMapper.softDeleteTermsByCalcIds(calcIds, operatorId, now);
                super.baseMapper.softDeleteCalculations(calcIds, operatorId, now);
            }
            if (!rows.isEmpty()) {
                List<Long> rowIds = rows.stream().map(ApsWorkflowDao.RowRecord::getId).toList();
                super.baseMapper.softDeleteChildrenByRowIds(rowIds, operatorId, now);
                super.baseMapper.softDeleteAllRowRefsByRowIds(rowIds, operatorId, now);
                super.baseMapper.softDeleteRows(rowIds, operatorId, now);
            }
            int affected = super.baseMapper.softDeleteByIdAndVersion(workflowId, workflow.getVersion(), operatorId, now, scope);
            if (affected != 1) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "生产流程数据已变更，请刷新后重试",
                        "删除生产流程", String.valueOf(workflowId));
            }
            publishAuditEventAfterCommit(workflowId, DataChangeLogActionEnum.DELETE, "删除生产流程", List.of());
        }
        log.info("{} - 批量删除生产流程成功, count: {}", BIZ_NAME, sortedIds.size());
    }

    /**
     * 导出指定生产流程当前筛选条件下的节点列表（上限 10,000 行，严格复核父组与来源列查看权）。
     *
     * @param query 必须携带 {@code workflowId}，支持 {@code nodeId} / {@code nodeName} 筛选
     * @return 受控导出行列表
     */
    @Override
    public List<ApsWorkflowExcelVO> queryExport(ApsWorkflowQueryDTO query) {
        if (query == null || query.getWorkflowId() == null || query.getWorkflowId() <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "请选择要导出的生产流程", "导出流程节点", "workflowId");
        }
        if (!fieldAccess.canView(ApsWorkflowEntity.RESOURCE, GROUP_ROWS)) {
            throw businessError(UserErrorCode.NO_PERMISSION, "缺少流程节点查看权限，无法导出",
                    "导出流程节点", String.valueOf(query.getWorkflowId()));
        }
        log.info("{} - 导出流程节点开始, workflowId: {}", BIZ_NAME, query.getWorkflowId());
        RequestUtil.verifyCurrentSession();
        ApsWorkflowEntity workflow = readWorkflowInScope(query.getWorkflowId(), "导出流程节点");
        RowAssembly assembly = assembleRows(workflow.getId(), query.getNodeId(), query.getNodeName(), false);
        List<ApsWorkflowRowVO> rows = assembly.rows();
        if (rows.isEmpty()) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "当前筛选条件下没有可导出的流程节点数据",
                    "导出流程节点", String.valueOf(workflow.getId()));
        }
        if (rows.size() > ApsWorkflowEntity.MAX_EXPORT_ROWS) {
            throw businessError(UserErrorCode.PARAM_ERROR,
                    "导出数据超过上限 " + ApsWorkflowEntity.MAX_EXPORT_ROWS + " 行，请缩小筛选范围后重试",
                    "导出流程节点", String.valueOf(rows.size()));
        }
        List<ApsWorkflowExcelVO> result = new ArrayList<>(rows.size());
        for (ApsWorkflowRowVO row : rows) {
            ApsWorkflowExcelVO excel = new ApsWorkflowExcelVO();
            excel.setSortOrder(row.getSortOrder() == null ? "" : String.valueOf(row.getSortOrder()));
            excel.setNodeName(StringUtils.defaultString(row.getNodeName()));
            excel.setNodeType(ApsNodeEntity.NodeType.describe(row.getNodeType()));
            excel.setScheduleType(ApsWorkflowEntity.ScheduleType.describe(row.getScheduleType()));
            excel.setPreviousNodeName(StringUtils.defaultString(row.getPreviousNodeName()));
            excel.setNextNodeName(StringUtils.defaultString(row.getNextNodeName()));
            excel.setControlNodeName(StringUtils.defaultString(row.getControlNodeName()));
            excel.setProcessGroupNames(joinTexts(row.getProcessGroupNames()));
            excel.setDepartmentNames(joinTexts(row.getDepartmentNames()));
            excel.setEndFlag(Integer.valueOf(ApsWorkflowEntity.FLAG_YES).equals(row.getEndFlag()) ? TEXT_YES : TEXT_NO);
            result.add(excel);
        }
        return result;
    }

    /**
     * 查询指定生产流程的节点行与子流程（返回主档基本属性及最新版本号，空流程亦返回版本）。
     *
     * @param query 必须携带 {@code workflowId}，可选 {@code nodeId} / {@code nodeName}
     * @return 包含父版本号与流程行列表的视图对象
     */
    @Override
    public ApsWorkflowVO queryRows(ApsWorkflowQueryDTO query) {
        if (query == null || query.getWorkflowId() == null || query.getWorkflowId() <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "生产流程 ID 不合法", "查询流程节点", "workflowId");
        }
        log.info("{} - 查询流程节点, workflowId: {}", BIZ_NAME, query.getWorkflowId());
        RequestUtil.verifyCurrentSession();
        ApsWorkflowEntity entity = readWorkflowInScope(query.getWorkflowId(), "查询流程节点");
        ApsWorkflowVO vo = BeanUtil.copy(entity, ApsWorkflowVO.class);
        fillOrderClassNames(List.of(vo));
        if (fieldAccess.canView(ApsWorkflowEntity.RESOURCE, GROUP_ROWS)) {
            RowAssembly assembly = assembleRows(entity.getId(), query.getNodeId(), query.getNodeName(), true);
            vo.setRows(assembly.rows());
            if (fieldAccess.canView(ApsWorkflowEntity.RESOURCE, GROUP_CHILDREN)) {
                vo.setChildren(assembly.flatChildren());
            }
        }
        return vo;
    }

    /**
     * 保存流程节点行与子流程节点增改删差异（固定表序加锁、权限细粒度复核、双重图检查、安全换主/换末及动态列同步）。
     *
     * @param input 流程行保存动作入参
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveRows(ApsWorkflowActionDTO input) {
        Long workflowId = input.getWorkflowId();
        if (input.getDesignRevision() != null) {
            pageDesignService.verifyRevision(ApsWorkflowEntity.RESOURCE, input.getDesignRevision());
        }
        log.info("{} - 保存流程节点开始, workflowId: {}, rows: {}", BIZ_NAME, workflowId, input.getRows().size());
        ResolvedDataScope scope = dataScopeResolver.resolve(DataScopeTypeEnum.APS_WORKFLOW);

        // 1. 收集本次提交引用的全部外部来源主键，按固定表序（process_group -> department -> aps_node -> aps_workflow）加锁防死锁
        Set<Long> lockGroupIds = new LinkedHashSet<>();
        Set<Long> lockDeptIds = new LinkedHashSet<>();
        Set<Long> lockNodeIds = new LinkedHashSet<>();
        for (ApsWorkflowRowDTO rowDto : input.getRows()) {
            collectPositiveIds(lockGroupIds, rowDto.getProcessGroupIds());
            collectPositiveIds(lockGroupIds, rowDto.getAddedProcessGroupIds());
            collectPositiveIds(lockDeptIds, rowDto.getDepartmentIds());
            collectPositiveIds(lockDeptIds, rowDto.getAddedDepartmentIds());
            if (rowDto.getNodeId() != null) {
                lockNodeIds.add(rowDto.getNodeId());
            }
            if (rowDto.getChildren() != null) {
                for (ApsWorkflowRowDTO.Child childDto : rowDto.getChildren()) {
                    if (childDto.getNodeId() != null) {
                        lockNodeIds.add(childDto.getNodeId());
                    }
                }
            }
        }
        Map<Long, ProcessGroupEntity> lockedGroups = lockProcessGroups(lockGroupIds);
        Set<Long> lockedDeptIds = lockDepartments(lockDeptIds);
        Map<Long, ApsNodeEntity> lockedNodes = lockNodes(lockNodeIds);

        // 2. 锁定父流程主档并核验数据范围与乐观锁版本
        ApsWorkflowEntity workflow = lockAndCheckWorkflow(workflowId, input.getVersion(), scope, "保存流程节点");

        // 3. 锁后读取现有完整流程行、多选关联与子流程行
        List<ApsWorkflowDao.RowRecord> existingRows = super.baseMapper.queryRows(workflowId);
        Map<Long, ApsWorkflowDao.RowRecord> existingRowMap = new LinkedHashMap<>();
        for (ApsWorkflowDao.RowRecord r : existingRows) {
            existingRowMap.put(r.getId(), r);
        }
        List<Long> existingRowIds = existingRows.stream().map(ApsWorkflowDao.RowRecord::getId).toList();
        Map<Long, List<Long>> existingGroupsByRow = new HashMap<>();
        Map<Long, List<Long>> existingDeptsByRow = new HashMap<>();
        if (!existingRowIds.isEmpty()) {
            for (ApsWorkflowDao.RowRefRecord ref : super.baseMapper.queryRowRefs(existingRowIds)) {
                if (ApsWorkflowEntity.RowRefType.PROCESS_GROUP.equalsValue(ref.getRefType())) {
                    existingGroupsByRow.computeIfAbsent(ref.getWorkflowRowId(), k -> new ArrayList<>()).add(ref.getRefId());
                } else if (ApsWorkflowEntity.RowRefType.DEPARTMENT.equalsValue(ref.getRefType())) {
                    existingDeptsByRow.computeIfAbsent(ref.getWorkflowRowId(), k -> new ArrayList<>()).add(ref.getRefId());
                }
            }
        }
        Map<Long, List<ApsWorkflowDao.ChildRecord>> existingChildrenByRow = new LinkedHashMap<>();
        Map<Long, ApsWorkflowDao.ChildRecord> existingChildMap = new LinkedHashMap<>();
        if (!existingRowIds.isEmpty()) {
            for (ApsWorkflowDao.ChildRecord child : super.baseMapper.queryChildren(existingRowIds)) {
                existingChildrenByRow.computeIfAbsent(child.getWorkflowRowId(), k -> new ArrayList<>()).add(child);
                existingChildMap.put(child.getId(), child);
            }
        }

        // 读取所有已有流程行关联的生产节点元数据（用于确认父行真实节点类型是否为 7）
        Set<Long> allExistingNodeIds = existingRows.stream().map(ApsWorkflowDao.RowRecord::getNodeId).collect(Collectors.toSet());
        allExistingNodeIds.removeAll(lockedNodes.keySet());
        Map<Long, ApsNodeEntity> nodeMetaMap = new HashMap<>(lockedNodes);
        if (!allExistingNodeIds.isEmpty()) {
            for (ApsNodeEntity node : apsNodeDao.selectBatchIds(allExistingNodeIds)) {
                if (node != null && DeletedEnum.NOT_DELETED.equalsValue(node.getDeleted())) {
                    nodeMetaMap.put(node.getId(), node);
                }
            }
        }

        // 4. 校验请求内无重复旧行 ID、无重复 clientKey，并为全部新行预分配雪花 ID
        Set<Long> seenUpdateRowIds = new HashSet<>();
        Map<String, Long> clientKeyToRowId = new HashMap<>();
        List<Long> assignedRowIds = new ArrayList<>(input.getRows().size());
        Integer maxRowSort = super.baseMapper.selectMaxRowSortOrder(workflowId);
        int nextSortOrder = (maxRowSort == null ? 0 : maxRowSort) + 1;
        for (ApsWorkflowRowDTO dto : input.getRows()) {
            if (dto.getId() != null) {
                if (!seenUpdateRowIds.add(dto.getId())) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "提交列表中存在重复的流程行 ID", "保存流程节点", String.valueOf(dto.getId()));
                }
                if (!existingRowMap.containsKey(dto.getId())) {
                    throw businessError(UserErrorCode.DATA_NOT_EXIST, "流程节点不存在或不属于当前流程", "保存流程节点", String.valueOf(dto.getId()));
                }
                assignedRowIds.add(dto.getId());
            } else {
                Long newId = snowflakeIdGenerator.nextLongId();
                assignedRowIds.add(newId);
                String ck = StringUtils.stripToNull(dto.getClientKey());
                if (ck != null && clientKeyToRowId.putIfAbsent(ck, newId) != null) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "新增流程行临时键重复", "保存流程节点", ck);
                }
            }
        }

        // 5. 逐行权限校验与状态合并（分离未变旧行、变动旧行、新增行、关联差集与子行差集）
        Map<Long, ApsWorkflowDao.RowRecord> mergedRows = new LinkedHashMap<>();
        for (ApsWorkflowDao.RowRecord r : existingRows) {
            mergedRows.put(r.getId(), copyRowRecord(r));
        }

        List<ApsWorkflowDao.RowRecord> rowsToInsert = new ArrayList<>();
        List<ApsWorkflowDao.RowRecord> rowsToUpdate = new ArrayList<>();
        Map<Long, List<Long>> nextGroupsByRow = new LinkedHashMap<>();
        Map<Long, List<Long>> nextDeptsByRow = new LinkedHashMap<>();
        Map<Long, Map<String, List<String>>> submittedRowExtensions = new HashMap<>();

        List<ApsWorkflowDao.ChildRecord> childrenToInsert = new ArrayList<>();
        List<ApsWorkflowDao.ChildRecord> childrenToUpdate = new ArrayList<>();
        List<Long> childrenToDelete = new ArrayList<>();
        Map<Long, List<ApsWorkflowDao.ChildRecord>> mergedChildrenByRow = new LinkedHashMap<>();
        for (Map.Entry<Long, List<ApsWorkflowDao.ChildRecord>> e : existingChildrenByRow.entrySet()) {
            List<ApsWorkflowDao.ChildRecord> copies = new ArrayList<>(e.getValue().size());
            for (ApsWorkflowDao.ChildRecord c : e.getValue()) {
                copies.add(copyChildRecord(c));
            }
            mergedChildrenByRow.put(e.getKey(), copies);
        }
        Map<Long, Map<String, List<String>>> submittedChildExtensions = new HashMap<>();
        boolean childGroupTouched = false;
        boolean rowGroupTouched = false;

        // 预先查当前用户可见生产节点范围（用于新行及新子行来源权限校验）
        Set<Long> visibleNewNodeIds = resolveVisibleNodeIds(lockNodeIds);

        for (int idx = 0; idx < input.getRows().size(); idx++) {
            ApsWorkflowRowDTO dto = input.getRows().get(idx);
            Long rowId = assignedRowIds.get(idx);
            boolean isNewRow = dto.getId() == null;
            ApsWorkflowDao.RowRecord before = isNewRow ? null : existingRowMap.get(rowId);

            if (isNewRow) {
                rowGroupTouched = true;
                requirePermission(ApsWorkflowEntity.PERM_ROW_ADD, "缺少新增流程节点权限");
                fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE, GROUP_ROWS);
                fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE_ROW, FIELD_NODE_ID);
                fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE_ROW, FIELD_SCHEDULE_TYPE);
                if (dto.getNodeId() == null) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "新增流程节点必须选择生产节点", "保存流程节点", "nodeId");
                }
                if (dto.getScheduleType() == null) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "新增流程节点必须选择排产类型", "保存流程节点", "scheduleType");
                }
                ApsNodeEntity node = validateNodeCompatible(dto.getNodeId(), workflow.getOrderType(), false,
                        lockedNodes, visibleNewNodeIds, "保存流程节点");
                nodeMetaMap.put(node.getId(), node);

                Long prevId = resolveRowRefId(dto.getPreviousRowId(), dto.getPreviousClientKey(), dto.getClearPreviousRow(),
                        null, clientKeyToRowId, FIELD_PREVIOUS_ROW_ID, true);
                Long nextId = resolveRowRefId(dto.getNextRowId(), dto.getNextClientKey(), dto.getClearNextRow(),
                        null, clientKeyToRowId, FIELD_NEXT_ROW_ID, true);
                Long ctrlId = resolveRowRefId(dto.getControlRowId(), dto.getControlClientKey(), dto.getClearControlRow(),
                        null, clientKeyToRowId, FIELD_CONTROL_ROW_ID, true);
                if (dto.getSortOrder() != null) {
                    fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE_ROW, FIELD_SORT_ORDER);
                }
                if (dto.getEndFlag() != null) {
                    fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE_ROW, FIELD_END_FLAG);
                }
                Integer sortOrder = dto.getSortOrder() != null ? dto.getSortOrder() : nextSortOrder++;
                Integer endFlag = dto.getEndFlag() == null ? ApsWorkflowEntity.FLAG_NO : dto.getEndFlag();

                ApsWorkflowDao.RowRecord created = new ApsWorkflowDao.RowRecord();
                created.setId(rowId);
                created.setWorkflowId(workflowId);
                created.setNodeId(dto.getNodeId());
                created.setScheduleType(dto.getScheduleType());
                created.setSortOrder(sortOrder);
                created.setPreviousRowId(prevId);
                created.setNextRowId(nextId);
                created.setControlRowId(ctrlId);
                created.setEndFlag(endFlag);
                mergedRows.put(rowId, created);
                rowsToInsert.add(created);

                List<Long> newGroups = mergeRefIds(List.of(), dto.getProcessGroupIds(),
                        dto.getAddedProcessGroupIds(), dto.getRemovedProcessGroupIds(),
                        FIELD_PROCESS_GROUP_IDS, lockedGroups.keySet(), "工序组");
                if (newGroups != null && !newGroups.isEmpty()) {
                    nextGroupsByRow.put(rowId, newGroups);
                }
                List<Long> newDepts = mergeRefIds(List.of(), dto.getDepartmentIds(),
                        dto.getAddedDepartmentIds(), dto.getRemovedDepartmentIds(),
                        FIELD_DEPARTMENT_IDS, lockedDeptIds, "生产单位");
                if (newDepts != null && !newDepts.isEmpty()) {
                    nextDeptsByRow.put(rowId, newDepts);
                }
                if (dto.getRowExtensions() != null && !dto.getRowExtensions().isEmpty()) {
                    submittedRowExtensions.put(rowId, dto.getRowExtensions());
                }
            } else {
                // 保存后禁止更换生产节点
                if (dto.getNodeId() != null && !Objects.equals(before.getNodeId(), dto.getNodeId())) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "流程节点保存后不允许更换生产节点",
                            "保存流程节点", String.valueOf(rowId));
                }
                ApsWorkflowDao.RowRecord next = mergedRows.get(rowId);
                boolean fixedChanged = false;

                if (dto.getScheduleType() != null && !Objects.equals(before.getScheduleType(), dto.getScheduleType())) {
                    requireRowUpdateField(FIELD_SCHEDULE_TYPE);
                    next.setScheduleType(dto.getScheduleType());
                    fixedChanged = true;
                }
                if (dto.getSortOrder() != null && !Objects.equals(before.getSortOrder(), dto.getSortOrder())) {
                    requireRowUpdateField(FIELD_SORT_ORDER);
                    next.setSortOrder(dto.getSortOrder());
                    fixedChanged = true;
                }
                Long resolvedPrev = resolveRowRefId(dto.getPreviousRowId(), dto.getPreviousClientKey(), dto.getClearPreviousRow(),
                        before.getPreviousRowId(), clientKeyToRowId, FIELD_PREVIOUS_ROW_ID, false);
                if (!Objects.equals(before.getPreviousRowId(), resolvedPrev)) {
                    requireRowUpdateField(FIELD_PREVIOUS_ROW_ID);
                    next.setPreviousRowId(resolvedPrev);
                    fixedChanged = true;
                }
                Long resolvedNext = resolveRowRefId(dto.getNextRowId(), dto.getNextClientKey(), dto.getClearNextRow(),
                        before.getNextRowId(), clientKeyToRowId, FIELD_NEXT_ROW_ID, false);
                if (!Objects.equals(before.getNextRowId(), resolvedNext)) {
                    requireRowUpdateField(FIELD_NEXT_ROW_ID);
                    next.setNextRowId(resolvedNext);
                    fixedChanged = true;
                }
                Long resolvedCtrl = resolveRowRefId(dto.getControlRowId(), dto.getControlClientKey(), dto.getClearControlRow(),
                        before.getControlRowId(), clientKeyToRowId, FIELD_CONTROL_ROW_ID, false);
                if (!Objects.equals(before.getControlRowId(), resolvedCtrl)) {
                    requireRowUpdateField(FIELD_CONTROL_ROW_ID);
                    next.setControlRowId(resolvedCtrl);
                    fixedChanged = true;
                }
                if (dto.getEndFlag() != null && !Objects.equals(before.getEndFlag(), dto.getEndFlag())) {
                    requireRowUpdateField(FIELD_END_FLAG);
                    next.setEndFlag(dto.getEndFlag());
                    fixedChanged = true;
                }
                if (fixedChanged) {
                    rowGroupTouched = true;
                    rowsToUpdate.add(next);
                }

                List<Long> oldGroups = existingGroupsByRow.getOrDefault(rowId, List.of());
                List<Long> mergedGroups = mergeRefIds(oldGroups, dto.getProcessGroupIds(),
                        dto.getAddedProcessGroupIds(), dto.getRemovedProcessGroupIds(),
                        FIELD_PROCESS_GROUP_IDS, lockedGroups.keySet(), "工序组");
                if (mergedGroups != null && !new LinkedHashSet<>(oldGroups).equals(new LinkedHashSet<>(mergedGroups))) {
                    requireRowUpdateField(FIELD_PROCESS_GROUP_IDS);
                    rowGroupTouched = true;
                    nextGroupsByRow.put(rowId, mergedGroups);
                }
                List<Long> oldDepts = existingDeptsByRow.getOrDefault(rowId, List.of());
                List<Long> mergedDepts = mergeRefIds(oldDepts, dto.getDepartmentIds(),
                        dto.getAddedDepartmentIds(), dto.getRemovedDepartmentIds(),
                        FIELD_DEPARTMENT_IDS, lockedDeptIds, "生产单位");
                if (mergedDepts != null && !new LinkedHashSet<>(oldDepts).equals(new LinkedHashSet<>(mergedDepts))) {
                    requireRowUpdateField(FIELD_DEPARTMENT_IDS);
                    rowGroupTouched = true;
                    nextDeptsByRow.put(rowId, mergedDepts);
                }
                if (dto.getRowExtensions() != null && !dto.getRowExtensions().isEmpty()) {
                    requirePermission(ApsWorkflowEntity.PERM_ROW_UPDATE, "缺少编辑流程节点权限");
                    fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE, GROUP_ROWS);
                    rowGroupTouched = true;
                    submittedRowExtensions.put(rowId, dto.getRowExtensions());
                }
            }

            // 处理类型 7 父行下的子流程节点增改删
            boolean hasChildOps = (dto.getChildren() != null && !dto.getChildren().isEmpty())
                    || (dto.getRemovedChildIds() != null && !dto.getRemovedChildIds().isEmpty());
            if (hasChildOps) {
                ApsNodeEntity parentNode = nodeMetaMap.get(mergedRows.get(rowId).getNodeId());
                if (parentNode == null || !ApsNodeEntity.NodeType.SUB_PROCESS.equalsValue(parentNode.getNodeType())) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "仅“子流程”类型节点允许设置子流程节点",
                            "保存子流程节点", String.valueOf(rowId));
                }
                childGroupTouched = true;
                processChildDiffs(
                        workflow, rowId, dto,
                        existingChildrenByRow.getOrDefault(rowId, List.of()),
                        mergedChildrenByRow,
                        childrenToInsert, childrenToUpdate, childrenToDelete,
                        submittedChildExtensions,
                        lockedNodes, visibleNewNodeIds
                );
            }
        }

        // 6. 合并后整条流程结构与双重图全量校验
        validateWholeWorkflowStructure(mergedRows.values(), mergedChildrenByRow);

        // 7. 事务落库（替换主行或最末节点时先释放唯一索引，再更新与插入）
        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();

        ApsWorkflowDao.RowRecord oldMain = existingRows.stream()
                .filter(r -> ApsWorkflowEntity.ScheduleType.MAIN.equalsValue(r.getScheduleType()))
                .findFirst().orElse(null);
        ApsWorkflowDao.RowRecord newMain = mergedRows.values().stream()
                .filter(r -> ApsWorkflowEntity.ScheduleType.MAIN.equalsValue(r.getScheduleType()))
                .findFirst().orElse(null);
        if (oldMain != null && newMain != null && !Objects.equals(oldMain.getId(), newMain.getId())) {
            ApsWorkflowDao.RowRecord oldMainNext = mergedRows.get(oldMain.getId());
            int tempType = oldMainNext != null && !ApsWorkflowEntity.ScheduleType.MAIN.equalsValue(oldMainNext.getScheduleType())
                    ? oldMainNext.getScheduleType() : ApsWorkflowEntity.ScheduleType.SECONDARY.getValue();
            super.baseMapper.releaseMainRow(oldMain.getId(), tempType, operatorId, now);
        }

        ApsWorkflowDao.RowRecord oldEnd = existingRows.stream()
                .filter(r -> Integer.valueOf(ApsWorkflowEntity.FLAG_YES).equals(r.getEndFlag()))
                .findFirst().orElse(null);
        ApsWorkflowDao.RowRecord newEnd = mergedRows.values().stream()
                .filter(r -> Integer.valueOf(ApsWorkflowEntity.FLAG_YES).equals(r.getEndFlag()))
                .findFirst().orElse(null);
        if (oldEnd != null && (newEnd == null || !Objects.equals(oldEnd.getId(), newEnd.getId()))) {
            super.baseMapper.releaseEndRow(oldEnd.getId(), operatorId, now);
        }

        for (ApsWorkflowDao.RowRecord updateRow : rowsToUpdate) {
            super.baseMapper.updateRow(updateRow, operatorId, now);
        }
        if (!rowsToInsert.isEmpty()) {
            super.baseMapper.insertRows(rowsToInsert, operatorId, now);
        }
        for (Map.Entry<Long, List<Long>> entry : nextGroupsByRow.entrySet()) {
            replaceRowRefs(entry.getKey(), ApsWorkflowEntity.RowRefType.PROCESS_GROUP.getValue(),
                    existingGroupsByRow.getOrDefault(entry.getKey(), List.of()), entry.getValue(), operatorId, now);
        }
        for (Map.Entry<Long, List<Long>> entry : nextDeptsByRow.entrySet()) {
            replaceRowRefs(entry.getKey(), ApsWorkflowEntity.RowRefType.DEPARTMENT.getValue(),
                    existingDeptsByRow.getOrDefault(entry.getKey(), List.of()), entry.getValue(), operatorId, now);
        }

        if (!childrenToDelete.isEmpty()) {
            super.baseMapper.softDeleteChildren(childrenToDelete, operatorId, now);
        }
        for (ApsWorkflowDao.ChildRecord updateChild : childrenToUpdate) {
            super.baseMapper.updateChild(updateChild, operatorId, now);
        }
        if (!childrenToInsert.isEmpty()) {
            super.baseMapper.insertChildren(childrenToInsert, operatorId, now);
        }

        // 8. 同步保存 rows 与 children 明细动态列（新旧主键对齐，校验新增必填及删行权限）
        boolean rowExtChanged = false;
        if (rowGroupTouched || !rowsToInsert.isEmpty() || !submittedRowExtensions.isEmpty()) {
            rowExtChanged = saveDetailExtensions(
                    workflowId, GROUP_ROWS,
                    mergedRows.keySet(), existingRowMap.keySet(), submittedRowExtensions
            );
        }
        boolean childExtChanged = false;
        if (childGroupTouched || !childrenToInsert.isEmpty() || !childrenToDelete.isEmpty() || !submittedChildExtensions.isEmpty()) {
            List<Long> finalChildIds = new ArrayList<>();
            for (List<ApsWorkflowDao.ChildRecord> list : mergedChildrenByRow.values()) {
                for (ApsWorkflowDao.ChildRecord c : list) {
                    finalChildIds.add(c.getId());
                }
            }
            childExtChanged = saveDetailExtensions(
                    workflowId, GROUP_CHILDREN,
                    finalChildIds, existingChildMap.keySet(), submittedChildExtensions
            );
        }

        boolean anyChanged = !rowsToInsert.isEmpty() || !rowsToUpdate.isEmpty()
                || !nextGroupsByRow.isEmpty() || !nextDeptsByRow.isEmpty()
                || !childrenToInsert.isEmpty() || !childrenToUpdate.isEmpty() || !childrenToDelete.isEmpty()
                || rowExtChanged || childExtChanged;
        if (anyChanged) {
            touchWorkflowVersion(workflowId, workflow.getVersion(), scope, "保存流程节点");
            publishAuditEventAfterCommit(workflowId, DataChangeLogActionEnum.UPDATE, "保存生产流程节点", List.of());
        }
        log.info("{} - 保存流程节点完成, workflowId: {}, changed: {}", BIZ_NAME, workflowId, anyChanged);
    }

    /**
     * 明确删除流程行或子流程节点（锁后检查周期、订单、本流程前后/控制/推算引用并重验剩余结构）。
     *
     * @param input 待删除流程行或子节点入参
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteRows(ApsWorkflowActionDTO input) {
        Long workflowId = input.getWorkflowId();
        List<Long> rowIds = deduplicateIds(input.getRowIds());
        List<Long> childIds = deduplicateIds(input.getChildIds());
        if (rowIds.isEmpty() && childIds.isEmpty()) {
            throw businessError(UserErrorCode.PARAM_ERROR, "请选择要删除的流程节点或子流程节点", "删除流程节点", String.valueOf(workflowId));
        }
        if (input.getDesignRevision() != null) {
            pageDesignService.verifyRevision(ApsWorkflowEntity.RESOURCE, input.getDesignRevision());
        }
        log.info("{} - 删除流程节点开始, workflowId: {}, rowCount: {}, childCount: {}",
                BIZ_NAME, workflowId, rowIds.size(), childIds.size());
        ResolvedDataScope scope = dataScopeResolver.resolve(DataScopeTypeEnum.APS_WORKFLOW);
        ApsWorkflowEntity workflow = lockAndCheckWorkflow(workflowId, input.getVersion(), scope, "删除流程节点");

        List<ApsWorkflowDao.RowRecord> existingRows = super.baseMapper.queryRows(workflowId);
        Map<Long, ApsWorkflowDao.RowRecord> existingRowMap = existingRows.stream()
                .collect(Collectors.toMap(ApsWorkflowDao.RowRecord::getId, Function.identity(), (a, b) -> a, LinkedHashMap::new));
        List<Long> allExistingRowIds = existingRows.stream().map(ApsWorkflowDao.RowRecord::getId).toList();
        List<ApsWorkflowDao.ChildRecord> existingChildren = allExistingRowIds.isEmpty()
                ? List.of() : super.baseMapper.queryChildren(allExistingRowIds);
        Map<Long, ApsWorkflowDao.ChildRecord> existingChildMap = existingChildren.stream()
                .collect(Collectors.toMap(ApsWorkflowDao.ChildRecord::getId, Function.identity(), (a, b) -> a, LinkedHashMap::new));

        Set<Long> deleteChildSet = new LinkedHashSet<>(childIds);
        if (!deleteChildSet.isEmpty()) {
            requirePermission(ApsWorkflowEntity.PERM_CHILD_DELETE, "缺少删除子流程节点权限");
            fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE, GROUP_CHILDREN);
            for (Long childId : deleteChildSet) {
                if (!existingChildMap.containsKey(childId)) {
                    throw businessError(UserErrorCode.DATA_NOT_EXIST, "子流程节点不存在或不属于当前流程",
                            "删除流程节点", String.valueOf(childId));
                }
                if (super.baseMapper.existsPeriodChildByWorkflowChildId(childId)) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "该子流程节点已被生产周期引用，请先处理关联数据",
                            "删除流程节点", String.valueOf(childId));
                }
            }
        }

        Set<Long> deleteRowSet = new LinkedHashSet<>(rowIds);
        if (!deleteRowSet.isEmpty()) {
            requirePermission(ApsWorkflowEntity.PERM_ROW_DELETE, "缺少删除流程节点权限");
            fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE, GROUP_ROWS);
            for (Long rowId : deleteRowSet) {
                if (!existingRowMap.containsKey(rowId)) {
                    throw businessError(UserErrorCode.DATA_NOT_EXIST, "流程节点不存在或不属于当前流程",
                            "删除流程节点", String.valueOf(rowId));
                }
            }
            // 校验待删行下是否存在未一并删除的有效子流程节点
            for (ApsWorkflowDao.ChildRecord child : existingChildren) {
                if (deleteRowSet.contains(child.getWorkflowRowId()) && !deleteChildSet.contains(child.getId())) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "该流程节点下仍有子流程节点，请先删除子流程节点",
                            "删除流程节点", String.valueOf(child.getWorkflowRowId()));
                }
            }
            // 校验待删行是否被本流程其余保留行通过前置/后续/前置控制引用
            for (ApsWorkflowDao.RowRecord row : existingRows) {
                if (deleteRowSet.contains(row.getId())) {
                    continue;
                }
                if ((row.getPreviousRowId() != null && deleteRowSet.contains(row.getPreviousRowId()))
                        || (row.getNextRowId() != null && deleteRowSet.contains(row.getNextRowId()))
                        || (row.getControlRowId() != null && deleteRowSet.contains(row.getControlRowId()))) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "流程节点仍被其他节点的前后或控制关系引用，请先解除关联",
                            "删除流程节点", String.valueOf(row.getId()));
                }
            }
            // 校验待删行是否被推算目标或参与项引用（删除流程行绝不连带删除推算或周期）
            List<ApsWorkflowDao.CalcRecord> calcs = super.baseMapper.queryCalculations(workflowId, null, null);
            List<Long> calcIds = calcs.stream().map(ApsWorkflowDao.CalcRecord::getId).toList();
            List<ApsWorkflowDao.TermRecord> terms = calcIds.isEmpty() ? List.of() : super.baseMapper.queryTermsByCalcIds(calcIds);
            for (ApsWorkflowDao.CalcRecord calc : calcs) {
                if ((calc.getStartRowId() != null && deleteRowSet.contains(calc.getStartRowId()))
                        || deleteRowSet.contains(calc.getTargetRowId())) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "流程节点已被推算设置引用，请先处理推算关联",
                            "删除流程节点", String.valueOf(calc.getId()));
                }
            }
            for (ApsWorkflowDao.TermRecord term : terms) {
                if (deleteRowSet.contains(term.getWorkflowRowId())) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "流程节点已被推算周期节点引用，请先处理推算关联",
                            "删除流程节点", String.valueOf(term.getId()));
                }
            }
            // 校验待删行是否被生产周期或生产订单里程碑引用（不受数据范围限制）
            for (Long rowId : deleteRowSet) {
                if (super.baseMapper.existsPeriodRowByWorkflowRowId(rowId)
                        || super.baseMapper.existsPeriodChildByWorkflowRowId(rowId)
                        || productionMilestoneDao.referencesWorkflowRow(rowId)) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "该流程节点存在关联，无法删除，请先处理关联数据",
                            "删除流程节点", String.valueOf(rowId));
                }
            }
            // 校验删除后的剩余行结构仍合法（非空流程必须保留唯一主排产并维持完整父链与无环图）
            List<ApsWorkflowDao.RowRecord> remainingRows = existingRows.stream()
                    .filter(r -> !deleteRowSet.contains(r.getId()))
                    .toList();
            validateWholeWorkflowStructure(remainingRows, Map.of());
        }

        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();

        if (!deleteChildSet.isEmpty()) {
            List<Long> remainingChildIds = existingChildren.stream()
                    .map(ApsWorkflowDao.ChildRecord::getId)
                    .filter(id -> !deleteChildSet.contains(id))
                    .toList();
            saveDetailExtensions(workflowId, GROUP_CHILDREN, remainingChildIds, existingChildMap.keySet(), Map.of());
            super.baseMapper.softDeleteChildren(List.copyOf(deleteChildSet), operatorId, now);
        }
        if (!deleteRowSet.isEmpty()) {
            List<Long> remainingRowIds = existingRows.stream()
                    .map(ApsWorkflowDao.RowRecord::getId)
                    .filter(id -> !deleteRowSet.contains(id))
                    .toList();
            saveDetailExtensions(workflowId, GROUP_ROWS, remainingRowIds, existingRowMap.keySet(), Map.of());
            super.baseMapper.softDeleteAllRowRefsByRowIds(List.copyOf(deleteRowSet), operatorId, now);
            super.baseMapper.softDeleteRows(List.copyOf(deleteRowSet), operatorId, now);
        }
        touchWorkflowVersion(workflowId, workflow.getVersion(), scope, "删除流程节点");
        publishAuditEventAfterCommit(workflowId, DataChangeLogActionEnum.UPDATE, "删除生产流程节点", List.of());
        log.info("{} - 删除流程节点成功, workflowId: {}", BIZ_NAME, workflowId);
    }

    /**
     * 相邻上下移调整流程节点序号（锁父流程核对全序真实相邻行，撞号按最短连续段顺延并推进一次父版本）。
     *
     * @param input 相邻调序动作入参
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void moveOrder(ApsWorkflowActionDTO input) {
        fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE, GROUP_ROWS);
        fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE_ROW, FIELD_SORT_ORDER);
        String direction = StringUtils.trimToEmpty(input.getDirection());
        boolean moveUp = ApsWorkflowEntity.DIRECTION_UP.equals(direction);
        boolean moveDown = ApsWorkflowEntity.DIRECTION_DOWN.equals(direction);
        if (!moveUp && !moveDown) {
            throw businessError(UserErrorCode.PARAM_ERROR, "移动方向仅支持 UP 或 DOWN", "调整流程节点排序", direction);
        }
        if (input.getQuery() != null && hasRowFilter(input.getQuery())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "仅在未筛选状态下支持上下移", "调整流程节点排序", direction);
        }

        Long workflowId = input.getWorkflowId();
        log.info("{} - 调整流程节点排序开始, workflowId: {}, rowId: {}", BIZ_NAME, workflowId, input.getRowId());
        ResolvedDataScope scope = dataScopeResolver.resolve(DataScopeTypeEnum.APS_WORKFLOW);
        ApsWorkflowEntity workflow = lockAndCheckWorkflow(workflowId, input.getVersion(), scope, "调整流程节点排序");

        List<ApsWorkflowDao.RowRecord> ordered = new ArrayList<>(super.baseMapper.queryRows(workflowId));
        int currentIndex = -1;
        for (int i = 0; i < ordered.size(); i++) {
            if (Objects.equals(ordered.get(i).getId(), input.getRowId())) {
                currentIndex = i;
                break;
            }
        }
        if (currentIndex < 0) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "流程节点不存在", "调整流程节点排序", String.valueOf(input.getRowId()));
        }
        int first = moveUp ? currentIndex - 1 : currentIndex;
        if (first < 0 || first + 1 >= ordered.size()) {
            throw businessError(UserErrorCode.PARAM_ERROR, moveUp ? "已位于首位，无法上移" : "已位于末位，无法下移",
                    "调整流程节点排序", String.valueOf(input.getRowId()));
        }
        ApsWorkflowDao.RowRecord adjacent = moveUp ? ordered.get(first) : ordered.get(first + 1);
        if (!Objects.equals(adjacent.getId(), input.getAdjacentRowId())) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "节点顺序已变化，请刷新后重试",
                    "调整流程节点排序", String.valueOf(input.getRowId()));
        }

        int low = ordered.get(first).getSortOrder() == null ? 0 : ordered.get(first).getSortOrder();
        int high = ordered.get(first + 1).getSortOrder() == null ? 0 : ordered.get(first + 1).getSortOrder();
        Collections.swap(ordered, first, first + 1);
        long previous = first == 0 ? -1L
                : (ordered.get(first - 1).getSortOrder() == null ? 0 : ordered.get(first - 1).getSortOrder());

        List<ApsWorkflowDao.RowRecord> toUpdate = new ArrayList<>();
        Map<Long, Integer> nextSortMap = new LinkedHashMap<>();
        for (int i = first; i < ordered.size(); i++) {
            ApsWorkflowDao.RowRecord item = ordered.get(i);
            int itemSort = item.getSortOrder() == null ? 0 : item.getSortOrder();
            if (i > first + 1 && itemSort > previous) {
                break;
            }
            long nextSort = Math.max(previous + 1, i == first ? low : high);
            if (nextSort > Integer.MAX_VALUE) {
                throw businessError(UserErrorCode.PARAM_ERROR, "序号已达上限，请先调小序号",
                        "调整流程节点排序", String.valueOf(item.getId()));
            }
            if (itemSort != (int) nextSort) {
                toUpdate.add(item);
                nextSortMap.put(item.getId(), (int) nextSort);
            }
            previous = nextSort;
        }

        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        for (ApsWorkflowDao.RowRecord item : toUpdate) {
            super.baseMapper.updateRowSortOrder(item.getId(), nextSortMap.get(item.getId()), operatorId, now);
        }
        touchWorkflowVersion(workflowId, workflow.getVersion(), scope, "调整流程节点排序");
        publishAuditEventAfterCommit(workflowId, DataChangeLogActionEnum.UPDATE,
                moveUp ? "上移流程节点排序" : "下移流程节点排序", List.of());
        log.info("{} - 调整流程节点排序成功, workflowId: {}, updatedRows: {}", BIZ_NAME, workflowId, toUpdate.size());
    }

    /**
     * 查询指定生产流程的推算目标与参与周期节点（支持按起点类别与起点行筛选，同次返回父版本与完整流程行）。
     *
     * @param query 必须携带 {@code workflowId}，可选 {@code startType} 与 {@code startRowId}
     * @return 包含父版本、流程行与推算列表的视图对象
     */
    @Override
    public ApsWorkflowVO queryCalculations(ApsWorkflowQueryDTO query) {
        if (query == null || query.getWorkflowId() == null || query.getWorkflowId() <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "生产流程 ID 不合法", "查询推算设置", "workflowId");
        }
        log.info("{} - 查询推算设置, workflowId: {}, startType: {}", BIZ_NAME, query.getWorkflowId(), query.getStartType());
        RequestUtil.verifyCurrentSession();
        ApsWorkflowEntity entity = readWorkflowInScope(query.getWorkflowId(), "查询推算设置");
        ApsWorkflowVO vo = BeanUtil.copy(entity, ApsWorkflowVO.class);
        RowAssembly rowAssembly = assembleRows(entity.getId(), null, null, false);
        if (fieldAccess.canView(ApsWorkflowEntity.RESOURCE, GROUP_ROWS)) {
            vo.setRows(rowAssembly.rows());
        }
        if (fieldAccess.canView(ApsWorkflowEntity.RESOURCE, GROUP_CALCULATIONS)) {
            CalcAssembly calcAssembly = assembleCalculations(entity.getId(), query.getStartType(), query.getStartRowId(),
                    rowAssembly.authorizedNodeNameByRowId());
            vo.setCalculations(calcAssembly.calculations());
            if (fieldAccess.canView(ApsWorkflowEntity.RESOURCE, GROUP_TERMS)) {
                vo.setTerms(calcAssembly.flatTerms());
            }
        }
        return vo;
    }

    /**
     * 保存推算目标与参与周期节点的增改删差异（校验操作权、字段权、起点目标无环、同组去重及动态列）。
     *
     * @param input 推算保存动作入参
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveCalculations(ApsWorkflowActionDTO input) {
        Long workflowId = input.getWorkflowId();
        List<ApsWorkflowCalculationDTO> submittedCalcs = input.getCalculations() == null ? List.of() : input.getCalculations();
        List<Long> removedCalcIds = deduplicateIds(input.getRemovedCalcIds());
        if (submittedCalcs.isEmpty() && removedCalcIds.isEmpty()) {
            throw businessError(UserErrorCode.PARAM_ERROR, "请提交需要保存或删除的推算设置", "保存推算设置", String.valueOf(workflowId));
        }
        if (input.getDesignRevision() != null) {
            pageDesignService.verifyRevision(ApsWorkflowEntity.RESOURCE, input.getDesignRevision());
        }
        log.info("{} - 保存推算设置开始, workflowId: {}", BIZ_NAME, workflowId);
        ResolvedDataScope scope = dataScopeResolver.resolve(DataScopeTypeEnum.APS_WORKFLOW);
        ApsWorkflowEntity workflow = lockAndCheckWorkflow(workflowId, input.getVersion(), scope, "保存推算设置");

        List<ApsWorkflowDao.RowRecord> rows = super.baseMapper.queryRows(workflowId);
        Set<Long> validRowIds = rows.stream().map(ApsWorkflowDao.RowRecord::getId).collect(Collectors.toSet());

        List<ApsWorkflowDao.CalcRecord> existingCalcs = super.baseMapper.queryCalculations(workflowId, null, null);
        Map<Long, ApsWorkflowDao.CalcRecord> existingCalcMap = existingCalcs.stream()
                .collect(Collectors.toMap(ApsWorkflowDao.CalcRecord::getId, Function.identity(), (a, b) -> a, LinkedHashMap::new));
        List<Long> existingCalcIds = existingCalcs.stream().map(ApsWorkflowDao.CalcRecord::getId).toList();
        List<ApsWorkflowDao.TermRecord> existingTerms = existingCalcIds.isEmpty()
                ? List.of() : super.baseMapper.queryTermsByCalcIds(existingCalcIds);
        Map<Long, ApsWorkflowDao.TermRecord> existingTermMap = existingTerms.stream()
                .collect(Collectors.toMap(ApsWorkflowDao.TermRecord::getId, Function.identity(), (a, b) -> a, LinkedHashMap::new));
        Map<Long, List<ApsWorkflowDao.TermRecord>> existingTermsByCalc = new LinkedHashMap<>();
        for (ApsWorkflowDao.TermRecord term : existingTerms) {
            existingTermsByCalc.computeIfAbsent(term.getCalcId(), k -> new ArrayList<>()).add(term);
        }

        // 校验删除目标集合合法性与无增删冲突
        Set<Long> deleteCalcSet = new LinkedHashSet<>(removedCalcIds);
        if (!deleteCalcSet.isEmpty()) {
            requirePermission(ApsWorkflowEntity.PERM_CALC_DELETE, "缺少删除推算设置权限");
            fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE, GROUP_CALCULATIONS);
            for (Long calcId : deleteCalcSet) {
                if (!existingCalcMap.containsKey(calcId)) {
                    throw businessError(UserErrorCode.DATA_NOT_EXIST, "待删除的推算目标不存在或不属于当前流程",
                            "保存推算设置", String.valueOf(calcId));
                }
            }
        }

        Map<Long, ApsWorkflowDao.CalcRecord> mergedCalcs = new LinkedHashMap<>();
        Map<Long, List<ApsWorkflowDao.TermRecord>> mergedTermsByCalc = new LinkedHashMap<>();
        for (ApsWorkflowDao.CalcRecord c : existingCalcs) {
            if (!deleteCalcSet.contains(c.getId())) {
                mergedCalcs.put(c.getId(), copyCalcRecord(c));
                List<ApsWorkflowDao.TermRecord> copyTerms = new ArrayList<>();
                for (ApsWorkflowDao.TermRecord t : existingTermsByCalc.getOrDefault(c.getId(), List.of())) {
                    copyTerms.add(copyTermRecord(t));
                }
                mergedTermsByCalc.put(c.getId(), copyTerms);
            }
        }

        List<ApsWorkflowDao.CalcRecord> calcsToInsert = new ArrayList<>();
        List<ApsWorkflowDao.CalcRecord> calcsToUpdate = new ArrayList<>();
        List<ApsWorkflowDao.TermRecord> termsToInsert = new ArrayList<>();
        List<ApsWorkflowDao.TermRecord> termsToUpdate = new ArrayList<>();
        Set<Long> deleteTermSet = new LinkedHashSet<>();
        Map<Long, Map<String, List<String>>> submittedCalcExt = new HashMap<>();
        Map<Long, Map<String, List<String>>> submittedTermExt = new HashMap<>();

        // 被删除目标下挂的参与项一并清理（若存在则同时核验参与项父组写权）
        for (Long calcId : deleteCalcSet) {
            List<ApsWorkflowDao.TermRecord> subTerms = existingTermsByCalc.getOrDefault(calcId, List.of());
            if (!subTerms.isEmpty()) {
                fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE, GROUP_TERMS);
                for (ApsWorkflowDao.TermRecord t : subTerms) {
                    deleteTermSet.add(t.getId());
                }
            }
        }

        Set<Long> seenCalcIds = new HashSet<>();
        for (ApsWorkflowCalculationDTO dto : submittedCalcs) {
            boolean isNewCalc = dto.getId() == null;
            Long calcId;
            if (isNewCalc) {
                requirePermission(ApsWorkflowEntity.PERM_CALC_ADD, "缺少新增推算设置权限");
                fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE, GROUP_CALCULATIONS);
                fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE_CALC, FIELD_START_TYPE);
                fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE_CALC, FIELD_TARGET_ROW_ID);
                if (dto.getStartType() == null || dto.getTargetRowId() == null) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "新增推算目标必须填写起点类别与推算节点",
                            "保存推算设置", "calc");
                }
                if (ApsWorkflowEntity.CalcStartType.ROW.equalsValue(dto.getStartType())) {
                    fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE_CALC, FIELD_START_ROW_ID);
                }
                validateCalcEndpoint(dto.getStartType(), dto.getStartRowId(), dto.getTargetRowId(), validRowIds);
                calcId = snowflakeIdGenerator.nextLongId();
                ApsWorkflowDao.CalcRecord created = new ApsWorkflowDao.CalcRecord();
                created.setId(calcId);
                created.setWorkflowId(workflowId);
                created.setStartType(dto.getStartType());
                created.setStartRowId(ApsWorkflowEntity.CalcStartType.ROW.equalsValue(dto.getStartType()) ? dto.getStartRowId() : null);
                created.setTargetRowId(dto.getTargetRowId());
                mergedCalcs.put(calcId, created);
                mergedTermsByCalc.put(calcId, new ArrayList<>());
                calcsToInsert.add(created);
                if (dto.getRowExtensions() != null && !dto.getRowExtensions().isEmpty()) {
                    submittedCalcExt.put(calcId, dto.getRowExtensions());
                }
            } else {
                calcId = dto.getId();
                if (!seenCalcIds.add(calcId)) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "提交列表中存在重复的推算目标 ID", "保存推算设置", String.valueOf(calcId));
                }
                if (deleteCalcSet.contains(calcId)) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "同一推算目标不能同时修改和删除", "保存推算设置", String.valueOf(calcId));
                }
                ApsWorkflowDao.CalcRecord before = existingCalcMap.get(calcId);
                if (before == null) {
                    throw businessError(UserErrorCode.DATA_NOT_EXIST, "推算目标不存在或不属于当前流程", "保存推算设置", String.valueOf(calcId));
                }
                ApsWorkflowDao.CalcRecord next = mergedCalcs.get(calcId);
                boolean calcChanged = false;
                Integer nextStartType = dto.getStartType() == null ? before.getStartType() : dto.getStartType();
                Long nextStartRowId = ApsWorkflowEntity.CalcStartType.ROW.equalsValue(nextStartType)
                        ? (dto.getStartRowId() == null ? before.getStartRowId() : dto.getStartRowId()) : null;
                Long nextTargetRowId = dto.getTargetRowId() == null ? before.getTargetRowId() : dto.getTargetRowId();
                if (!Objects.equals(before.getStartType(), nextStartType)) {
                    requireCalcUpdateField(FIELD_START_TYPE);
                    next.setStartType(nextStartType);
                    calcChanged = true;
                }
                if (!Objects.equals(before.getStartRowId(), nextStartRowId)) {
                    requireCalcUpdateField(FIELD_START_ROW_ID);
                    next.setStartRowId(nextStartRowId);
                    calcChanged = true;
                }
                if (!Objects.equals(before.getTargetRowId(), nextTargetRowId)) {
                    requireCalcUpdateField(FIELD_TARGET_ROW_ID);
                    next.setTargetRowId(nextTargetRowId);
                    calcChanged = true;
                }
                validateCalcEndpoint(next.getStartType(), next.getStartRowId(), next.getTargetRowId(), validRowIds);
                if (calcChanged) {
                    calcsToUpdate.add(next);
                }
                if (dto.getRowExtensions() != null && !dto.getRowExtensions().isEmpty()) {
                    requirePermission(ApsWorkflowEntity.PERM_CALC_UPDATE, "缺少编辑推算设置权限");
                    fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE, GROUP_CALCULATIONS);
                    submittedCalcExt.put(calcId, dto.getRowExtensions());
                }
            }

            // 处理该目标下的参与周期节点增改删
            List<ApsWorkflowDao.TermRecord> targetTerms = mergedTermsByCalc.get(calcId);
            Map<Long, ApsWorkflowDao.TermRecord> existingTargetTermMap = existingTermsByCalc.getOrDefault(calcId, List.of())
                    .stream().collect(Collectors.toMap(ApsWorkflowDao.TermRecord::getId, Function.identity(), (a, b) -> a, LinkedHashMap::new));
            List<Long> removedTerms = deduplicateIds(dto.getRemovedTermIds());
            if (!removedTerms.isEmpty()) {
                requirePermission(ApsWorkflowEntity.PERM_CALC_DELETE, "缺少删除推算设置权限");
                fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE, GROUP_TERMS);
                for (Long termId : removedTerms) {
                    if (!existingTargetTermMap.containsKey(termId)) {
                        throw businessError(UserErrorCode.DATA_NOT_EXIST, "参与周期节点不存在或不属于该推算目标",
                                "保存推算设置", String.valueOf(termId));
                    }
                    deleteTermSet.add(termId);
                }
                targetTerms.removeIf(t -> deleteTermSet.contains(t.getId()));
            }

            if (dto.getTerms() != null) {
                Set<Long> seenTermIds = new HashSet<>();
                for (ApsWorkflowCalculationDTO.Term termDto : dto.getTerms()) {
                    if (termDto.getId() == null) {
                        requirePermission(ApsWorkflowEntity.PERM_CALC_ADD, "缺少新增推算设置权限");
                        fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE, GROUP_TERMS);
                        fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE_TERM, FIELD_WORKFLOW_ROW_ID);
                        fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE_TERM, FIELD_MODE);
                        if (termDto.getWorkflowRowId() == null || termDto.getMode() == null) {
                            throw businessError(UserErrorCode.PARAM_ERROR, "新增周期节点必须指定节点与推算方式",
                                    "保存推算设置", "term");
                        }
                        validateTermValues(termDto.getWorkflowRowId(), termDto.getMode(), validRowIds);
                        ApsWorkflowDao.TermRecord createdTerm = new ApsWorkflowDao.TermRecord();
                        createdTerm.setId(snowflakeIdGenerator.nextLongId());
                        createdTerm.setCalcId(calcId);
                        createdTerm.setWorkflowRowId(termDto.getWorkflowRowId());
                        createdTerm.setMode(termDto.getMode());
                        targetTerms.add(createdTerm);
                        termsToInsert.add(createdTerm);
                        if (termDto.getRowExtensions() != null && !termDto.getRowExtensions().isEmpty()) {
                            submittedTermExt.put(createdTerm.getId(), termDto.getRowExtensions());
                        }
                    } else {
                        Long termId = termDto.getId();
                        if (!seenTermIds.add(termId)) {
                            throw businessError(UserErrorCode.PARAM_ERROR, "提交列表中存在重复的参与节点 ID",
                                    "保存推算设置", String.valueOf(termId));
                        }
                        if (deleteTermSet.contains(termId)) {
                            throw businessError(UserErrorCode.PARAM_ERROR, "同一参与节点不能同时修改和删除",
                                    "保存推算设置", String.valueOf(termId));
                        }
                        ApsWorkflowDao.TermRecord beforeTerm = existingTargetTermMap.get(termId);
                        if (beforeTerm == null) {
                            throw businessError(UserErrorCode.DATA_NOT_EXIST, "参与周期节点不存在或不属于该推算目标",
                                    "保存推算设置", String.valueOf(termId));
                        }
                        ApsWorkflowDao.TermRecord nextTerm = targetTerms.stream()
                                .filter(t -> Objects.equals(t.getId(), termId))
                                .findFirst().orElseThrow();
                        boolean termChanged = false;
                        if (termDto.getWorkflowRowId() != null && !Objects.equals(beforeTerm.getWorkflowRowId(), termDto.getWorkflowRowId())) {
                            requireTermUpdateField(FIELD_WORKFLOW_ROW_ID);
                            nextTerm.setWorkflowRowId(termDto.getWorkflowRowId());
                            termChanged = true;
                        }
                        if (termDto.getMode() != null && !Objects.equals(beforeTerm.getMode(), termDto.getMode())) {
                            requireTermUpdateField(FIELD_MODE);
                            nextTerm.setMode(termDto.getMode());
                            termChanged = true;
                        }
                        validateTermValues(nextTerm.getWorkflowRowId(), nextTerm.getMode(), validRowIds);
                        if (termChanged) {
                            termsToUpdate.add(nextTerm);
                        }
                        if (termDto.getRowExtensions() != null && !termDto.getRowExtensions().isEmpty()) {
                            requirePermission(ApsWorkflowEntity.PERM_CALC_UPDATE, "缺少编辑推算设置权限");
                            fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE, GROUP_TERMS);
                            submittedTermExt.put(termId, termDto.getRowExtensions());
                        }
                    }
                }
            }
        }

        // 校验合并后的全量推算唯一性（每起点下目标唯一、每目标下周期节点唯一）及起点→目标无依赖环
        validateWholeCalculations(mergedCalcs.values(), mergedTermsByCalc);

        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();

        if (!deleteTermSet.isEmpty()) {
            super.baseMapper.softDeleteTerms(List.copyOf(deleteTermSet), operatorId, now);
        }
        if (!deleteCalcSet.isEmpty()) {
            super.baseMapper.softDeleteCalculations(List.copyOf(deleteCalcSet), operatorId, now);
        }
        for (ApsWorkflowDao.CalcRecord c : calcsToUpdate) {
            super.baseMapper.updateCalculation(c, operatorId, now);
        }
        if (!calcsToInsert.isEmpty()) {
            super.baseMapper.insertCalculations(calcsToInsert, operatorId, now);
        }
        for (ApsWorkflowDao.TermRecord t : termsToUpdate) {
            super.baseMapper.updateTerm(t, operatorId, now);
        }
        if (!termsToInsert.isEmpty()) {
            super.baseMapper.insertTerms(termsToInsert, operatorId, now);
        }

        boolean calcExtChanged = saveDetailExtensions(
                workflowId, GROUP_CALCULATIONS,
                mergedCalcs.keySet(), existingCalcMap.keySet(), submittedCalcExt
        );
        List<Long> finalTermIds = new ArrayList<>();
        for (List<ApsWorkflowDao.TermRecord> list : mergedTermsByCalc.values()) {
            for (ApsWorkflowDao.TermRecord t : list) {
                finalTermIds.add(t.getId());
            }
        }
        boolean termExtChanged = saveDetailExtensions(
                workflowId, GROUP_TERMS,
                finalTermIds, existingTermMap.keySet(), submittedTermExt
        );

        boolean anyChanged = !deleteTermSet.isEmpty() || !deleteCalcSet.isEmpty()
                || !calcsToInsert.isEmpty() || !calcsToUpdate.isEmpty()
                || !termsToInsert.isEmpty() || !termsToUpdate.isEmpty()
                || calcExtChanged || termExtChanged;
        if (anyChanged) {
            touchWorkflowVersion(workflowId, workflow.getVersion(), scope, "保存推算设置");
            publishAuditEventAfterCommit(workflowId, DataChangeLogActionEnum.UPDATE, "保存生产流程推算设置", List.of());
        }
        log.info("{} - 保存推算设置完成, workflowId: {}, changed: {}", BIZ_NAME, workflowId, anyChanged);
    }

    /**
     * 按当前流程节点全序生成默认推算（顺排向后累加、倒排逆序扣减；保留匹配旧行 ID 与动态值；
     * 新行缺少可填必填动态字段时整笔回滚并在响应 data 中返回授权缺项及定位业务键）。
     *
     * @param input 生成默认推算入参（可携带设计版本与新行补填动态值）
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void restoreDefaults(ApsWorkflowActionDTO input) {
        Long workflowId = input.getWorkflowId();
        boolean hasSupplements = (input.getCalculationSupplements() != null && !input.getCalculationSupplements().isEmpty())
                || (input.getTermSupplements() != null && !input.getTermSupplements().isEmpty());
        if (hasSupplements && input.getDesignRevision() == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "补填动态字段时必须携带页面设计版本号",
                    "生成默认推算", String.valueOf(workflowId));
        }
        if (input.getDesignRevision() != null) {
            pageDesignService.verifyRevision(ApsWorkflowEntity.RESOURCE, input.getDesignRevision());
        }
        // 生成默认推算会批量重建目标与参与项，须同时具备受影响父组与固定字段修改权
        fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE, GROUP_CALCULATIONS);
        fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE, GROUP_TERMS);
        fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE_CALC, FIELD_START_TYPE);
        fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE_CALC, FIELD_START_ROW_ID);
        fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE_CALC, FIELD_TARGET_ROW_ID);
        fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE_TERM, FIELD_WORKFLOW_ROW_ID);
        fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE_TERM, FIELD_MODE);

        log.info("{} - 生成默认推算开始, workflowId: {}, hasSupplements: {}", BIZ_NAME, workflowId, hasSupplements);
        ResolvedDataScope scope = dataScopeResolver.resolve(DataScopeTypeEnum.APS_WORKFLOW);
        ApsWorkflowEntity workflow = lockAndCheckWorkflow(workflowId, input.getVersion(), scope, "生成默认推算");

        // 按默认全序读取全部流程行，并获取当前已发布页面设计结构（用于判定授权必填动态字段与补填权限）
        List<ApsWorkflowDao.RowRecord> rows = super.baseMapper.queryRows(workflowId);
        PageDesignService.Schema schema = pageDesignService.schema(ApsWorkflowEntity.RESOURCE);
        if (input.getDesignRevision() != null && !Objects.equals(schema.revision(), input.getDesignRevision())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "页面设计已变更，请刷新后重试",
                    "生成默认推算", String.valueOf(workflowId));
        }

        // 读取当前数据库有效推算目标与参与项，按业务键建立索引以保留匹配行主键和历史动态值
        List<ApsWorkflowDao.CalcRecord> existingCalcs = super.baseMapper.queryCalculations(workflowId, null, null);
        Map<String, ApsWorkflowDao.CalcRecord> existingCalcByKey = new LinkedHashMap<>();
        Map<Long, ApsWorkflowDao.CalcRecord> existingCalcById = new LinkedHashMap<>();
        for (ApsWorkflowDao.CalcRecord c : existingCalcs) {
            existingCalcByKey.put(calcBusinessKey(c.getStartType(), c.getStartRowId(), c.getTargetRowId()), c);
            existingCalcById.put(c.getId(), c);
        }
        List<Long> existingCalcIds = existingCalcs.stream().map(ApsWorkflowDao.CalcRecord::getId).toList();
        List<ApsWorkflowDao.TermRecord> existingTerms = existingCalcIds.isEmpty()
                ? List.of() : super.baseMapper.queryTermsByCalcIds(existingCalcIds);
        Map<Long, ApsWorkflowDao.TermRecord> existingTermById = new LinkedHashMap<>();
        Map<String, ApsWorkflowDao.TermRecord> existingTermByKey = new LinkedHashMap<>();
        for (ApsWorkflowDao.TermRecord t : existingTerms) {
            existingTermById.put(t.getId(), t);
            ApsWorkflowDao.CalcRecord parentCalc = existingCalcById.get(t.getCalcId());
            if (parentCalc != null) {
                String tKey = termBusinessKey(parentCalc.getStartType(), parentCalc.getStartRowId(),
                        parentCalc.getTargetRowId(), t.getWorkflowRowId());
                existingTermByKey.put(tKey, t);
            }
        }

        // 按顺排（startType=1，起点向后逐目标累加 i+1..j）与倒排（startType=3，逆序生成目标并扣除目标之后各行）构造默认集合
        List<ApsWorkflowDao.CalcRecord> finalCalcs = new ArrayList<>();
        List<ApsWorkflowDao.CalcRecord> calcsToInsert = new ArrayList<>();
        Map<String, ApsWorkflowDao.CalcRecord> newCalcByKey = new LinkedHashMap<>();
        Set<Long> retainedCalcIds = new LinkedHashSet<>();

        List<ApsWorkflowDao.TermRecord> finalTerms = new ArrayList<>();
        List<ApsWorkflowDao.TermRecord> termsToInsert = new ArrayList<>();
        List<ApsWorkflowDao.TermRecord> termsToUpdate = new ArrayList<>();
        Map<String, ApsWorkflowDao.TermRecord> newTermByKey = new LinkedHashMap<>();
        Map<String, String> termKeyToCalcKey = new HashMap<>();
        Set<Long> retainedTermIds = new LinkedHashSet<>();

        int n = rows.size();
        // 1) 顺排：每行向后逐个生成目标，从起点下一行累加至目标行（mode = 1）
        for (int i = 0; i < n; i++) {
            Long startRowId = rows.get(i).getId();
            for (int j = i + 1; j < n; j++) {
                Long targetRowId = rows.get(j).getId();
                String cKey = calcBusinessKey(ApsWorkflowEntity.CalcStartType.ROW.getValue(), startRowId, targetRowId);
                ApsWorkflowDao.CalcRecord calc = resolveDefaultCalc(
                        workflowId, ApsWorkflowEntity.CalcStartType.ROW.getValue(), startRowId, targetRowId,
                        cKey, existingCalcByKey, calcsToInsert, newCalcByKey, retainedCalcIds);
                finalCalcs.add(calc);
                for (int k = i + 1; k <= j; k++) {
                    Long termRowId = rows.get(k).getId();
                    String tKey = termBusinessKey(calc.getStartType(), calc.getStartRowId(), calc.getTargetRowId(), termRowId);
                    ApsWorkflowDao.TermRecord term = resolveDefaultTerm(
                            calc.getId(), termRowId, ApsWorkflowEntity.CalcTermMode.ADD.getValue(),
                            tKey, existingTermByKey, termsToInsert, termsToUpdate, newTermByKey, retainedTermIds);
                    termKeyToCalcKey.put(tKey, cKey);
                    finalTerms.add(term);
                }
            }
        }
        // 2) 倒排基准（startType = 3）：逆序生成目标，扣除目标之后各行（mode = 2）
        for (int j = n - 1; j >= 0; j--) {
            Long targetRowId = rows.get(j).getId();
            String cKey = calcBusinessKey(ApsWorkflowEntity.CalcStartType.REVERSE_BASE.getValue(), null, targetRowId);
            ApsWorkflowDao.CalcRecord calc = resolveDefaultCalc(
                    workflowId, ApsWorkflowEntity.CalcStartType.REVERSE_BASE.getValue(), null, targetRowId,
                    cKey, existingCalcByKey, calcsToInsert, newCalcByKey, retainedCalcIds);
            finalCalcs.add(calc);
            for (int k = n - 1; k > j; k--) {
                Long termRowId = rows.get(k).getId();
                String tKey = termBusinessKey(calc.getStartType(), null, calc.getTargetRowId(), termRowId);
                ApsWorkflowDao.TermRecord term = resolveDefaultTerm(
                        calc.getId(), termRowId, ApsWorkflowEntity.CalcTermMode.SUBTRACT.getValue(),
                        tKey, existingTermByKey, termsToInsert, termsToUpdate, newTermByKey, retainedTermIds);
                termKeyToCalcKey.put(tKey, cKey);
                finalTerms.add(term);
            }
        }

        // 解析可新增填写的动态列元数据（按 calculations 与 terms 分组）
        Map<String, PageDesignService.Visible> creatableCalcCols = new LinkedHashMap<>();
        Map<String, PageDesignService.Visible> creatableTermCols = new LinkedHashMap<>();
        List<PageDesignService.Visible> requiredCalcCols = new ArrayList<>();
        List<PageDesignService.Visible> requiredTermCols = new ArrayList<>();
        for (PageDesignService.Visible v : schema.fields()) {
            PageDesignService.Field f = v.field();
            if (!f.detail() || !f.active() || !v.create()) {
                continue;
            }
            String section = f.anchor().substring(5);
            if (GROUP_CALCULATIONS.equals(section)) {
                creatableCalcCols.put(f.code(), v);
                if (f.required() && !Boolean.FALSE.equals(f.serverValidate())) {
                    requiredCalcCols.add(v);
                }
            } else if (GROUP_TERMS.equals(section)) {
                creatableTermCols.put(f.code(), v);
                if (f.required() && !Boolean.FALSE.equals(f.serverValidate())) {
                    requiredTermCols.add(v);
                }
            }
        }

        // 校验并合入客户端补填的新行动态字段（严格拒绝重复键、旧行键覆写、伪造额外键与无权列）
        Map<Long, Map<String, List<String>>> newCalcExtById = new HashMap<>();
        if (input.getCalculationSupplements() != null) {
            Set<String> seenSupCalcKeys = new HashSet<>();
            for (ApsWorkflowCalculationDTO.DefaultCalcSupplement sup : input.getCalculationSupplements()) {
                Long startId = ApsWorkflowEntity.CalcStartType.ROW.equalsValue(sup.getStartType()) ? sup.getStartRowId() : null;
                if (ApsWorkflowEntity.CalcStartType.ROW.equalsValue(sup.getStartType()) && startId == null) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "补填推算目标缺少起点流程行", "生成默认推算", "startRowId");
                }
                if (!ApsWorkflowEntity.CalcStartType.ROW.equalsValue(sup.getStartType()) && sup.getStartRowId() != null) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "非流程行起点不能指定起点流程行", "生成默认推算", "startRowId");
                }
                String key = calcBusinessKey(sup.getStartType(), startId, sup.getTargetRowId());
                if (!seenSupCalcKeys.add(key)) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "补填推算目标存在重复业务键", "生成默认推算", key);
                }
                if (existingCalcByKey.containsKey(key)) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "不允许通过默认推算补填覆盖已有推算目标", "生成默认推算", key);
                }
                ApsWorkflowDao.CalcRecord matchedNew = newCalcByKey.get(key);
                if (matchedNew == null) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "补填的推算目标不在本次新生成默认推算范围内", "生成默认推算", key);
                }
                validateSupplementExtensions(sup.getRowExtensions(), creatableCalcCols, "推算目标");
                if (sup.getRowExtensions() != null && !sup.getRowExtensions().isEmpty()) {
                    newCalcExtById.put(matchedNew.getId(), sup.getRowExtensions());
                }
            }
        }

        Map<Long, Map<String, List<String>>> newTermExtById = new HashMap<>();
        if (input.getTermSupplements() != null) {
            Set<String> seenSupTermKeys = new HashSet<>();
            for (ApsWorkflowCalculationDTO.DefaultTermSupplement sup : input.getTermSupplements()) {
                Long startId = ApsWorkflowEntity.CalcStartType.ROW.equalsValue(sup.getStartType()) ? sup.getStartRowId() : null;
                if (ApsWorkflowEntity.CalcStartType.ROW.equalsValue(sup.getStartType()) && startId == null) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "补填参与项缺少起点流程行", "生成默认推算", "startRowId");
                }
                if (!ApsWorkflowEntity.CalcStartType.ROW.equalsValue(sup.getStartType()) && sup.getStartRowId() != null) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "非流程行起点不能指定起点流程行", "生成默认推算", "startRowId");
                }
                String key = termBusinessKey(sup.getStartType(), startId, sup.getTargetRowId(), sup.getWorkflowRowId());
                if (!seenSupTermKeys.add(key)) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "补填参与项存在重复业务键", "生成默认推算", key);
                }
                if (existingTermByKey.containsKey(key)) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "不允许通过默认推算补填覆盖已有参与项", "生成默认推算", key);
                }
                ApsWorkflowDao.TermRecord matchedNew = newTermByKey.get(key);
                if (matchedNew == null) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "补填的参与项不在本次新生成默认推算范围内", "生成默认推算", key);
                }
                validateSupplementExtensions(sup.getRowExtensions(), creatableTermCols, "推算参与项");
                if (sup.getRowExtensions() != null && !sup.getRowExtensions().isEmpty()) {
                    newTermExtById.put(matchedNew.getId(), sup.getRowExtensions());
                }
            }
        }

        // 检查所有新目标与新参与项是否缺少可填必填动态字段；有缺项则整笔回滚并返回授权缺项及定位键
        if (!requiredCalcCols.isEmpty() || !requiredTermCols.isEmpty()) {
            Map<Long, String> authorizedNodeNames = resolveAuthorizedNodeNameByRowId(rows);
            List<ApsWorkflowCalculationVO.MissingCalcItem> missingCalcs = new ArrayList<>();
            for (ApsWorkflowDao.CalcRecord newCalc : calcsToInsert) {
                Map<String, List<String>> provided = newCalcExtById.getOrDefault(newCalc.getId(), Map.of());
                List<String> missingCodes = findMissingCodes(requiredCalcCols, provided);
                if (!missingCodes.isEmpty()) {
                    ApsWorkflowCalculationVO.MissingCalcItem item = new ApsWorkflowCalculationVO.MissingCalcItem();
                    item.setStartType(newCalc.getStartType());
                    item.setStartRowId(newCalc.getStartRowId());
                    item.setStartNodeName(resolveStartDisplayName(newCalc.getStartType(), newCalc.getStartRowId(), authorizedNodeNames));
                    item.setTargetRowId(newCalc.getTargetRowId());
                    item.setTargetNodeName(authorizedNodeNames.get(newCalc.getTargetRowId()));
                    item.setMissingFieldCodes(missingCodes);
                    missingCalcs.add(item);
                }
            }

            Map<Long, ApsWorkflowDao.CalcRecord> finalCalcById = finalCalcs.stream()
                    .collect(Collectors.toMap(ApsWorkflowDao.CalcRecord::getId, Function.identity()));
            List<ApsWorkflowCalculationVO.MissingTermItem> missingTerms = new ArrayList<>();
            for (ApsWorkflowDao.TermRecord newTerm : termsToInsert) {
                Map<String, List<String>> provided = newTermExtById.getOrDefault(newTerm.getId(), Map.of());
                List<String> missingCodes = findMissingCodes(requiredTermCols, provided);
                if (!missingCodes.isEmpty()) {
                    ApsWorkflowDao.CalcRecord parentCalc = finalCalcById.get(newTerm.getCalcId());
                    ApsWorkflowCalculationVO.MissingTermItem item = new ApsWorkflowCalculationVO.MissingTermItem();
                    item.setStartType(parentCalc.getStartType());
                    item.setStartRowId(parentCalc.getStartRowId());
                    item.setStartNodeName(resolveStartDisplayName(parentCalc.getStartType(), parentCalc.getStartRowId(), authorizedNodeNames));
                    item.setTargetRowId(parentCalc.getTargetRowId());
                    item.setTargetNodeName(authorizedNodeNames.get(parentCalc.getTargetRowId()));
                    item.setWorkflowRowId(newTerm.getWorkflowRowId());
                    item.setWorkflowRowNodeName(authorizedNodeNames.get(newTerm.getWorkflowRowId()));
                    item.setMode(newTerm.getMode());
                    item.setMissingFieldCodes(missingCodes);
                    missingTerms.add(item);
                }
            }
            if (!missingCalcs.isEmpty() || !missingTerms.isEmpty()) {
                ApsWorkflowCalculationVO.DefaultMissingPayload payload = new ApsWorkflowCalculationVO.DefaultMissingPayload();
                payload.setDesignRevision(schema.revision());
                payload.setMissingCalculations(missingCalcs);
                payload.setMissingTerms(missingTerms);
                throw new BusinessException(UserErrorCode.PARAM_ERROR, "生成默认推算需要补填必填动态字段", payload);
            }
        }

        // 计算待删除的冗余旧目标与冗余旧参与项
        List<Long> termsToDelete = existingTermById.keySet().stream()
                .filter(id -> !retainedTermIds.contains(id)).toList();
        List<Long> calcsToDelete = existingCalcById.keySet().stream()
                .filter(id -> !retainedCalcIds.contains(id)).toList();

        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();

        if (!termsToDelete.isEmpty()) {
            super.baseMapper.softDeleteTerms(termsToDelete, operatorId, now);
        }
        if (!calcsToDelete.isEmpty()) {
            super.baseMapper.softDeleteCalculations(calcsToDelete, operatorId, now);
        }
        if (!calcsToInsert.isEmpty()) {
            super.baseMapper.insertCalculations(calcsToInsert, operatorId, now);
        }
        for (ApsWorkflowDao.TermRecord t : termsToUpdate) {
            super.baseMapper.updateTerm(t, operatorId, now);
        }
        if (!termsToInsert.isEmpty()) {
            super.baseMapper.insertTerms(termsToInsert, operatorId, now);
        }

        // 通过 saveRows 同步两组动态列（保留旧行 ID 与历史动态值/无权列，对新行执行补填值规范化与规则校验）
        List<Long> finalCalcIds = finalCalcs.stream().map(ApsWorkflowDao.CalcRecord::getId).toList();
        List<Long> finalTermIds = finalTerms.stream().map(ApsWorkflowDao.TermRecord::getId).toList();
        boolean calcExtChanged = saveDetailExtensions(workflowId, GROUP_CALCULATIONS,
                finalCalcIds, existingCalcById.keySet(), newCalcExtById);
        boolean termExtChanged = saveDetailExtensions(workflowId, GROUP_TERMS,
                finalTermIds, existingTermById.keySet(), newTermExtById);

        boolean anyChanged = !termsToDelete.isEmpty() || !calcsToDelete.isEmpty()
                || !calcsToInsert.isEmpty() || !termsToUpdate.isEmpty() || !termsToInsert.isEmpty()
                || calcExtChanged || termExtChanged;
        if (anyChanged) {
            touchWorkflowVersion(workflowId, workflow.getVersion(), scope, "生成默认推算");
            publishAuditEventAfterCommit(workflowId, DataChangeLogActionEnum.UPDATE, "生成默认推算设置", List.of());
        }
        log.info("{} - 生成默认推算完成, workflowId: {}, changed: {}", BIZ_NAME, workflowId, anyChanged);
    }

    /**
     * 查询当前生产流程四组明细完整数据及动态值，供 {@code PageWorkbook} 导出与导入预览复用。
     *
     * @param id 生产流程主键 ID
     * @return 填充 {@code rows}、{@code children}、{@code calculations}、{@code terms} 及其动态值的视图
     */
    @Override
    public ApsWorkflowVO queryWorkbookDetail(Long id) {
        if (id == null || id <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "生产流程 ID 不合法", "明细工作簿查询", String.valueOf(id));
        }
        RequestUtil.verifyCurrentSession();
        ApsWorkflowEntity entity = readWorkflowInScope(id, "明细工作簿查询");
        ApsWorkflowVO vo = BeanUtil.copy(entity, ApsWorkflowVO.class);
        RowAssembly rowAssembly = assembleRows(entity.getId(), null, null, true);
        if (fieldAccess.canView(ApsWorkflowEntity.RESOURCE, GROUP_ROWS)) {
            vo.setRows(rowAssembly.rows());
        }
        if (fieldAccess.canView(ApsWorkflowEntity.RESOURCE, GROUP_CHILDREN)) {
            vo.setChildren(rowAssembly.flatChildren());
        }
        if (fieldAccess.canView(ApsWorkflowEntity.RESOURCE, GROUP_CALCULATIONS)
                || fieldAccess.canView(ApsWorkflowEntity.RESOURCE, GROUP_TERMS)) {
            CalcAssembly calcAssembly = assembleCalculations(entity.getId(), null, null,
                    rowAssembly.authorizedNodeNameByRowId());
            if (fieldAccess.canView(ApsWorkflowEntity.RESOURCE, GROUP_CALCULATIONS)) {
                vo.setCalculations(calcAssembly.calculations());
            }
            if (fieldAccess.canView(ApsWorkflowEntity.RESOURCE, GROUP_TERMS)) {
                vo.setTerms(calcAssembly.flatTerms());
            }
        }
        return vo;
    }

    /**
     * 供 T5 生产周期及生产订单复用的流程结构读取与可选排他锁方法。
     *
     * @param workflowId 生产流程主键 ID
     * @param lock       是否加行级排他锁
     * @return 包含版本号与全序完整行、子行及来源节点基础信息的流程视图
     */
    @Override
    public ApsWorkflowVO queryStructure(Long workflowId, boolean lock) {
        if (workflowId == null || workflowId <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "生产流程 ID 不合法", "读取流程结构", String.valueOf(workflowId));
        }
        ApsWorkflowEntity entity;
        if (lock) {
            ResolvedDataScope writeScope = dataScopeResolver.resolve(DataScopeTypeEnum.APS_WORKFLOW);
            entity = super.baseMapper.lockWorkflow(workflowId);
            if (entity == null || !isWithinScope(entity, writeScope)) {
                throw businessError(UserErrorCode.DATA_NOT_EXIST, "生产流程不存在或无权访问", "读取流程结构", String.valueOf(workflowId));
            }
        } else {
            entity = readWorkflowInScope(workflowId, "读取流程结构");
        }
        ApsWorkflowVO vo = BeanUtil.copy(entity, ApsWorkflowVO.class);
        RowAssembly assembly = assembleRows(entity.getId(), null, null, false);
        vo.setRows(assembly.rows());
        vo.setChildren(assembly.flatChildren());
        return vo;
    }

    // ==================== 内部校验、锁与装配方法 ====================

    /** 变更流程适用订单类型时重验全部行与子行节点兼容，改出大货前检查关联周期的订单绑定。 */
    private void validateOrderTypeChange(ApsWorkflowEntity current, Integer nextOrderType) {
        List<ApsWorkflowDao.RowRecord> rows = super.baseMapper.queryRows(current.getId());
        List<Long> rowIds = rows.stream().map(ApsWorkflowDao.RowRecord::getId).toList();
        List<ApsWorkflowDao.ChildRecord> children = rowIds.isEmpty() ? List.of() : super.baseMapper.queryChildren(rowIds);

        Set<Long> involvedNodeIds = new LinkedHashSet<>();
        for (ApsWorkflowDao.RowRecord r : rows) {
            involvedNodeIds.add(r.getNodeId());
        }
        for (ApsWorkflowDao.ChildRecord c : children) {
            involvedNodeIds.add(c.getNodeId());
        }
        if (!involvedNodeIds.isEmpty()) {
            List<ApsNodeEntity> nodes = apsNodeDao.selectBatchIds(involvedNodeIds);
            Map<Long, ApsNodeEntity> nodeMap = nodes.stream()
                    .filter(node -> node != null && DeletedEnum.NOT_DELETED.equalsValue(node.getDeleted()))
                    .collect(Collectors.toMap(ApsNodeEntity::getId, Function.identity()));
            for (Long nodeId : involvedNodeIds) {
                ApsNodeEntity node = nodeMap.get(nodeId);
                if (node == null || (node.getOrderType() != null && !Objects.equals(node.getOrderType(), nextOrderType))) {
                    throw businessError(UserErrorCode.PARAM_ERROR,
                            "流程中存在与目标订单类型不兼容的生产节点，无法变更订单类型",
                            "编辑生产流程", String.valueOf(current.getId()));
                }
            }
        }

        // 大货流程（0）改为非大货前，检查所有关联有效生产周期是否已被生产订单绑定
        if (ApsWorkflowEntity.OrderType.BULK.equalsValue(current.getOrderType())
                && !ApsWorkflowEntity.OrderType.BULK.equalsValue(nextOrderType)) {
            List<Long> periodIds = super.baseMapper.queryActivePeriodIdsByWorkflowId(current.getId());
            for (Long periodId : periodIds) {
                if (tradeOrderDao.referencesPeriod(periodId)) {
                    throw businessError(UserErrorCode.PARAM_ERROR,
                            "该流程关联的大货周期已被生产订单绑定，不能改为非大货流程",
                            "编辑生产流程", String.valueOf(current.getId()));
                }
            }
        }
    }

    /** 合并并校验单个类型 7 父行下的子流程节点增改删差异。 */
    private void processChildDiffs(ApsWorkflowEntity workflow,
                                   Long workflowRowId,
                                   ApsWorkflowRowDTO rowDto,
                                   List<ApsWorkflowDao.ChildRecord> existingChildren,
                                   Map<Long, List<ApsWorkflowDao.ChildRecord>> mergedChildrenByRow,
                                   List<ApsWorkflowDao.ChildRecord> childrenToInsert,
                                   List<ApsWorkflowDao.ChildRecord> childrenToUpdate,
                                   List<Long> childrenToDelete,
                                   Map<Long, Map<String, List<String>>> submittedChildExtensions,
                                   Map<Long, ApsNodeEntity> lockedNodes,
                                   Set<Long> visibleNewNodeIds) {
        Map<Long, ApsWorkflowDao.ChildRecord> existingMap = existingChildren.stream()
                .collect(Collectors.toMap(ApsWorkflowDao.ChildRecord::getId, Function.identity(), (a, b) -> a, LinkedHashMap::new));
        List<ApsWorkflowDao.ChildRecord> workingList = mergedChildrenByRow.computeIfAbsent(workflowRowId, k -> new ArrayList<>());

        Set<Long> removedIds = new LinkedHashSet<>(deduplicateIds(rowDto.getRemovedChildIds()));
        if (!removedIds.isEmpty()) {
            requirePermission(ApsWorkflowEntity.PERM_CHILD_DELETE, "缺少删除子流程节点权限");
            fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE, GROUP_CHILDREN);
            for (Long childId : removedIds) {
                if (!existingMap.containsKey(childId)) {
                    throw businessError(UserErrorCode.DATA_NOT_EXIST, "子流程节点不存在或不属于当前父节点",
                            "保存子流程节点", String.valueOf(childId));
                }
                if (super.baseMapper.existsPeriodChildByWorkflowChildId(childId)) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "该子流程节点已被生产周期引用，请先处理关联数据",
                            "保存子流程节点", String.valueOf(childId));
                }
                childrenToDelete.add(childId);
            }
            workingList.removeIf(c -> removedIds.contains(c.getId()));
        }

        if (rowDto.getChildren() == null || rowDto.getChildren().isEmpty()) {
            return;
        }
        int nextChildSort = workingList.stream()
                .map(ApsWorkflowDao.ChildRecord::getSortOrder)
                .filter(Objects::nonNull)
                .max(Integer::compareTo)
                .orElse(0) + 1;
        Set<Long> seenChildIds = new HashSet<>();
        for (ApsWorkflowRowDTO.Child childDto : rowDto.getChildren()) {
            if (childDto.getId() == null) {
                requirePermission(ApsWorkflowEntity.PERM_CHILD_ADD, "缺少新增子流程节点权限");
                fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE, GROUP_CHILDREN);
                fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE_CHILD, FIELD_NODE_ID);
                fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE_CHILD, FIELD_SCHEDULE_TYPE);
                if (childDto.getNodeId() == null || childDto.getScheduleType() == null) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "新增子流程节点必须填写子节点与排产类型",
                            "保存子流程节点", String.valueOf(workflowRowId));
                }
                validateChildScheduleType(childDto.getScheduleType());
                validateNodeCompatible(childDto.getNodeId(), workflow.getOrderType(), true,
                        lockedNodes, visibleNewNodeIds, "保存子流程节点");
                if (childDto.getSortOrder() != null) {
                    fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE_CHILD, FIELD_SORT_ORDER);
                }
                ApsWorkflowDao.ChildRecord created = new ApsWorkflowDao.ChildRecord();
                created.setId(snowflakeIdGenerator.nextLongId());
                created.setWorkflowRowId(workflowRowId);
                created.setNodeId(childDto.getNodeId());
                created.setScheduleType(childDto.getScheduleType());
                created.setSortOrder(childDto.getSortOrder() != null ? childDto.getSortOrder() : nextChildSort++);
                workingList.add(created);
                childrenToInsert.add(created);
                if (childDto.getRowExtensions() != null && !childDto.getRowExtensions().isEmpty()) {
                    submittedChildExtensions.put(created.getId(), childDto.getRowExtensions());
                }
            } else {
                Long childId = childDto.getId();
                if (!seenChildIds.add(childId)) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "提交列表中存在重复的子流程节点 ID",
                            "保存子流程节点", String.valueOf(childId));
                }
                if (removedIds.contains(childId)) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "同一子流程节点不能同时修改和删除",
                            "保存子流程节点", String.valueOf(childId));
                }
                ApsWorkflowDao.ChildRecord before = existingMap.get(childId);
                if (before == null) {
                    throw businessError(UserErrorCode.DATA_NOT_EXIST, "子流程节点不存在或不属于当前父节点",
                            "保存子流程节点", String.valueOf(childId));
                }
                if (childDto.getNodeId() != null && !Objects.equals(before.getNodeId(), childDto.getNodeId())) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "子流程节点保存后不允许更换生产节点",
                            "保存子流程节点", String.valueOf(childId));
                }
                ApsWorkflowDao.ChildRecord target = workingList.stream()
                        .filter(c -> Objects.equals(c.getId(), childId))
                        .findFirst().orElseThrow();
                boolean changed = false;
                if (childDto.getScheduleType() != null && !Objects.equals(before.getScheduleType(), childDto.getScheduleType())) {
                    validateChildScheduleType(childDto.getScheduleType());
                    requireChildUpdateField(FIELD_SCHEDULE_TYPE);
                    target.setScheduleType(childDto.getScheduleType());
                    changed = true;
                }
                if (childDto.getSortOrder() != null && !Objects.equals(before.getSortOrder(), childDto.getSortOrder())) {
                    requireChildUpdateField(FIELD_SORT_ORDER);
                    target.setSortOrder(childDto.getSortOrder());
                    changed = true;
                }
                if (changed) {
                    childrenToUpdate.add(target);
                }
                if (childDto.getRowExtensions() != null && !childDto.getRowExtensions().isEmpty()) {
                    requirePermission(ApsWorkflowEntity.PERM_CHILD_UPDATE, "缺少编辑子流程节点权限");
                    fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE, GROUP_CHILDREN);
                    submittedChildExtensions.put(childId, childDto.getRowExtensions());
                }
            }
        }
    }

    /**
     * 校验整条流程合并后的结构完整性与双重图规则：
     * 1) 节点唯一、非空流程恰有 1 条主排产、至多 1 条最末节点；
     * 2) 主行无前后节点，非主行前后互斥（均空默认后续为主行），所有引用归属本流程且不自指；
     * 3) 检查一：每个非主行沿显式或默认父链逐级回溯必达唯一主行，无断路无环；
     * 4) 检查二：有向图（previous -> self、self -> next、control -> self，以及默认 self -> main）无有向环且无重复控制冲突；
     * 5) 子流程同父行不重复添加同一节点，排产类型限 2/3。
     */
    private void validateWholeWorkflowStructure(Collection<ApsWorkflowDao.RowRecord> rows,
                                                Map<Long, List<ApsWorkflowDao.ChildRecord>> childrenByRow) {
        if (rows == null || rows.isEmpty()) {
            return;
        }
        Map<Long, ApsWorkflowDao.RowRecord> byId = new LinkedHashMap<>();
        Set<Long> seenNodes = new HashSet<>();
        ApsWorkflowDao.RowRecord mainRow = null;
        int mainCount = 0;
        int endCount = 0;
        for (ApsWorkflowDao.RowRecord row : rows) {
            if (!seenNodes.add(row.getNodeId())) {
                throw businessError(UserErrorCode.PARAM_ERROR, "同一生产流程不能重复添加相同的生产节点",
                        "校验流程结构", String.valueOf(row.getNodeId()));
            }
            if (ApsWorkflowEntity.ScheduleType.of(row.getScheduleType()) == null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "排产类型取值不合法", "校验流程结构", String.valueOf(row.getId()));
            }
            if (ApsWorkflowEntity.ScheduleType.MAIN.equalsValue(row.getScheduleType())) {
                mainRow = row;
                mainCount++;
            }
            if (Integer.valueOf(ApsWorkflowEntity.FLAG_YES).equals(row.getEndFlag())) {
                endCount++;
            }
            byId.put(row.getId(), row);
        }
        if (mainCount != 1) {
            throw businessError(UserErrorCode.PARAM_ERROR,
                    mainCount == 0 ? "非空生产流程必须设置一个主排产节点" : "同一生产流程只能有一个主排产节点",
                    "校验流程结构", String.valueOf(mainCount));
        }
        if (endCount > 1) {
            throw businessError(UserErrorCode.PARAM_ERROR, "同一生产流程至多只能有一个最末节点",
                    "校验流程结构", String.valueOf(endCount));
        }

        // 基本关系合法性（同流程、不自指、主行无前后、非主行前后互斥）
        Long mainId = mainRow.getId();
        for (ApsWorkflowDao.RowRecord row : rows) {
            Long id = row.getId();
            Long prev = row.getPreviousRowId();
            Long next = row.getNextRowId();
            Long ctrl = row.getControlRowId();
            if (prev != null) {
                if (Objects.equals(prev, id)) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "前置节点不能指向自身", "校验流程结构", String.valueOf(id));
                }
                if (!byId.containsKey(prev)) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "前置节点不属于当前流程或已删除", "校验流程结构", String.valueOf(prev));
                }
            }
            if (next != null) {
                if (Objects.equals(next, id)) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "后续节点不能指向自身", "校验流程结构", String.valueOf(id));
                }
                if (!byId.containsKey(next)) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "后续节点不属于当前流程或已删除", "校验流程结构", String.valueOf(next));
                }
            }
            if (ctrl != null) {
                if (Objects.equals(ctrl, id)) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "前置控制节点不能指向自身", "校验流程结构", String.valueOf(id));
                }
                if (!byId.containsKey(ctrl)) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "前置控制节点不属于当前流程或已删除", "校验流程结构", String.valueOf(ctrl));
                }
                if (Objects.equals(ctrl, prev) || Objects.equals(ctrl, next)) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "前置控制节点不能与前置或后续节点重复",
                            "校验流程结构", String.valueOf(id));
                }
            }
            if (Objects.equals(id, mainId)) {
                if (prev != null || next != null) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "主排产节点不能设置前置或后续节点",
                            "校验流程结构", String.valueOf(id));
                }
            } else if (prev != null && next != null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "非主排产节点只能选择前置节点或后续节点之一",
                        "校验流程结构", String.valueOf(id));
            }
        }

        // 检查一：父链回主检查（非主行沿显式前置/后续或默认后续主行逐级走必达唯一主行）
        for (ApsWorkflowDao.RowRecord row : rows) {
            if (Objects.equals(row.getId(), mainId)) {
                continue;
            }
            Set<Long> visited = new HashSet<>();
            Long currId = row.getId();
            while (!Objects.equals(currId, mainId)) {
                if (!visited.add(currId)) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "节点前后关系形成循环，无法回到主排产节点",
                            "校验流程结构", String.valueOf(row.getId()));
                }
                ApsWorkflowDao.RowRecord curr = byId.get(currId);
                if (curr == null) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "节点前后关系存在断路，无法回到主排产节点",
                            "校验流程结构", String.valueOf(row.getId()));
                }
                if (curr.getPreviousRowId() != null) {
                    currId = curr.getPreviousRowId();
                } else if (curr.getNextRowId() != null) {
                    currId = curr.getNextRowId();
                } else {
                    currId = mainId;
                }
            }
        }

        // 检查二：有向图无环检查（previous -> self、self -> next、control -> self 及默认 self -> main）
        Map<Long, List<Long>> adj = new HashMap<>(byId.size());
        Map<Long, Integer> inDegree = new HashMap<>(byId.size());
        for (Long id : byId.keySet()) {
            adj.put(id, new ArrayList<>());
            inDegree.put(id, 0);
        }
        Set<String> seenEdges = new HashSet<>();
        for (ApsWorkflowDao.RowRecord row : rows) {
            Long id = row.getId();
            if (row.getPreviousRowId() != null) {
                addDirectedEdge(row.getPreviousRowId(), id, adj, inDegree, seenEdges);
            } else if (row.getNextRowId() != null) {
                addDirectedEdge(id, row.getNextRowId(), adj, inDegree, seenEdges);
            } else if (!Objects.equals(id, mainId)) {
                // 非主行前后均空时默认后续为主行
                addDirectedEdge(id, mainId, adj, inDegree, seenEdges);
            }
            if (row.getControlRowId() != null) {
                addDirectedEdge(row.getControlRowId(), id, adj, inDegree, seenEdges);
            }
        }
        assertAcyclic(byId.keySet(), adj, inDegree, "节点前后关系或前置控制关系存在循环依赖");

        // 校验每个父行下的子流程节点无重复且排产类型合法
        if (childrenByRow != null) {
            for (Map.Entry<Long, List<ApsWorkflowDao.ChildRecord>> entry : childrenByRow.entrySet()) {
                Set<Long> childNodes = new HashSet<>();
                for (ApsWorkflowDao.ChildRecord child : entry.getValue()) {
                    validateChildScheduleType(child.getScheduleType());
                    if (!childNodes.add(child.getNodeId())) {
                        throw businessError(UserErrorCode.PARAM_ERROR, "同一子流程节点下不能重复添加相同子节点",
                                "校验流程结构", String.valueOf(child.getNodeId()));
                    }
                }
            }
        }
    }

    /** 校验合并后的全量推算目标唯一性、参与项唯一性与起点→目标无有向依赖环。 */
    private void validateWholeCalculations(Collection<ApsWorkflowDao.CalcRecord> calcs,
                                           Map<Long, List<ApsWorkflowDao.TermRecord>> termsByCalc) {
        Set<String> calcKeys = new HashSet<>();
        Set<Long> calcNodes = new LinkedHashSet<>();
        Map<Long, List<Long>> adj = new HashMap<>();
        Map<Long, Integer> inDegree = new HashMap<>();

        for (ApsWorkflowDao.CalcRecord calc : calcs) {
            String key = calcBusinessKey(calc.getStartType(), calc.getStartRowId(), calc.getTargetRowId());
            if (!calcKeys.add(key)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "同一起点下不能重复添加相同的推算目标节点",
                        "校验推算设置", key);
            }
            if (ApsWorkflowEntity.CalcStartType.ROW.equalsValue(calc.getStartType())) {
                Long u = calc.getStartRowId();
                Long v = calc.getTargetRowId();
                calcNodes.add(u);
                calcNodes.add(v);
                adj.computeIfAbsent(u, k -> new ArrayList<>()).add(v);
                adj.computeIfAbsent(v, k -> new ArrayList<>());
                inDegree.putIfAbsent(u, 0);
                inDegree.put(v, inDegree.getOrDefault(v, 0) + 1);
            }
            List<ApsWorkflowDao.TermRecord> terms = termsByCalc.getOrDefault(calc.getId(), List.of());
            Set<Long> seenTermRows = new HashSet<>();
            for (ApsWorkflowDao.TermRecord term : terms) {
                if (!seenTermRows.add(term.getWorkflowRowId())) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "同一推算目标下不能重复添加相同的周期节点",
                            "校验推算设置", String.valueOf(term.getWorkflowRowId()));
                }
            }
        }
        if (!calcNodes.isEmpty()) {
            assertAcyclic(calcNodes, adj, inDegree, "推算起点与目标节点之间存在循环依赖");
        }
    }

    private void addDirectedEdge(Long from, Long to,
                                 Map<Long, List<Long>> adj,
                                 Map<Long, Integer> inDegree,
                                 Set<String> seenEdges) {
        String edgeKey = from + "->" + to;
        if (seenEdges.add(edgeKey)) {
            adj.get(from).add(to);
            inDegree.put(to, inDegree.get(to) + 1);
        }
    }

    /** Kahn 拓扑排序检测有向环。 */
    private void assertAcyclic(Set<Long> nodes,
                               Map<Long, List<Long>> adj,
                               Map<Long, Integer> inDegree,
                               String message) {
        Deque<Long> queue = new ArrayDeque<>();
        for (Long node : nodes) {
            if (inDegree.getOrDefault(node, 0) == 0) {
                queue.add(node);
            }
        }
        int visited = 0;
        while (!queue.isEmpty()) {
            Long curr = queue.poll();
            visited++;
            for (Long next : adj.getOrDefault(curr, List.of())) {
                int deg = inDegree.get(next) - 1;
                inDegree.put(next, deg);
                if (deg == 0) {
                    queue.add(next);
                }
            }
        }
        if (visited != nodes.size()) {
            throw businessError(UserErrorCode.PARAM_ERROR, message, "图环检测", String.valueOf(nodes.size()));
        }
    }

    private void validateCalcEndpoint(Integer startType, Long startRowId, Long targetRowId, Set<Long> validRowIds) {
        if (ApsWorkflowEntity.CalcStartType.of(startType) == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "推算起点类别取值不合法", "校验推算设置", String.valueOf(startType));
        }
        if (targetRowId == null || !validRowIds.contains(targetRowId)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "推算目标节点不属于当前流程", "校验推算设置", String.valueOf(targetRowId));
        }
        if (ApsWorkflowEntity.CalcStartType.ROW.equalsValue(startType)) {
            if (startRowId == null || !validRowIds.contains(startRowId)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "起点流程节点不属于当前流程", "校验推算设置", String.valueOf(startRowId));
            }
            if (Objects.equals(startRowId, targetRowId)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "推算起点与目标节点不能相同", "校验推算设置", String.valueOf(startRowId));
            }
        } else if (startRowId != null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "日期基准起点不能指定起点流程行", "校验推算设置", String.valueOf(startRowId));
        }
    }

    private void validateTermValues(Long workflowRowId, Integer mode, Set<Long> validRowIds) {
        if (workflowRowId == null || !validRowIds.contains(workflowRowId)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "参与推算的周期节点不属于当前流程",
                    "校验推算设置", String.valueOf(workflowRowId));
        }
        if (ApsWorkflowEntity.CalcTermMode.of(mode) == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "推算方式取值不合法", "校验推算设置", String.valueOf(mode));
        }
    }

    private void validateChildScheduleType(Integer scheduleType) {
        if (!ApsWorkflowEntity.ScheduleType.SECONDARY.equalsValue(scheduleType)
                && !ApsWorkflowEntity.ScheduleType.NONE.equalsValue(scheduleType)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "子流程节点仅支持次要排产或不排产",
                    "校验子流程节点", String.valueOf(scheduleType));
        }
    }

    /** 校验生产节点存在、在当前用户可见范围内、适用订单类型兼容且子流程排除类型 7。 */
    private ApsNodeEntity validateNodeCompatible(Long nodeId,
                                                 Integer workflowOrderType,
                                                 boolean forChild,
                                                 Map<Long, ApsNodeEntity> lockedNodes,
                                                 Set<Long> visibleNewNodeIds,
                                                 String action) {
        ApsNodeEntity node = lockedNodes.get(nodeId);
        if (node == null || !DeletedEnum.NOT_DELETED.equalsValue(node.getDeleted()) || !visibleNewNodeIds.contains(nodeId)) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "所选生产节点不存在或无权访问", action, String.valueOf(nodeId));
        }
        if (node.getOrderType() != null && !Objects.equals(node.getOrderType(), workflowOrderType)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "所选生产节点与当前流程适用订单类型不兼容", action, String.valueOf(nodeId));
        }
        if (forChild && ApsNodeEntity.NodeType.SUB_PROCESS.equalsValue(node.getNodeType())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "子流程节点下不允许再嵌套子流程类型节点", action, String.valueOf(nodeId));
        }
        return node;
    }

    /** 解析单个流程行指向其他行的引用（支持 ID、clientKey 与显式清空标志，新增时带值须具备字段修改权）。 */
    private Long resolveRowRefId(Long explicitId,
                                 String clientKey,
                                 Boolean clearFlag,
                                 Long originalId,
                                 Map<String, Long> clientKeyMap,
                                 String fieldCode,
                                 boolean isNewRow) {
        String trimmedKey = StringUtils.stripToNull(clientKey);
        if (explicitId != null && trimmedKey != null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "同一关联不能同时指定行 ID 与临时键", "保存流程节点", fieldCode);
        }
        if (Boolean.TRUE.equals(clearFlag)) {
            if (explicitId != null || trimmedKey != null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "清空标志与新引用值不能同时提交", "保存流程节点", fieldCode);
            }
            return null;
        }
        if (trimmedKey != null) {
            Long mapped = clientKeyMap.get(trimmedKey);
            if (mapped == null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "引用的新增流程行临时键不存在", "保存流程节点", trimmedKey);
            }
            if (isNewRow) {
                fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE_ROW, fieldCode);
            }
            return mapped;
        }
        if (explicitId != null) {
            if (isNewRow) {
                fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE_ROW, fieldCode);
            }
            return explicitId;
        }
        return originalId;
    }

    /** 合并多选关联（支持全量替换或 added/removed 差异提交，拒绝混用或同键同时增删）。 */
    private List<Long> mergeRefIds(List<Long> original,
                                   List<Long> fullReplacement,
                                   List<Long> added,
                                   List<Long> removed,
                                   String fieldCode,
                                   Set<Long> lockedValidIds,
                                   String label) {
        boolean hasFull = fullReplacement != null;
        boolean hasDiff = added != null || removed != null;
        if (!hasFull && !hasDiff) {
            return null;
        }
        if (hasFull && hasDiff) {
            throw businessError(UserErrorCode.PARAM_ERROR, label + "不能同时提交全量列表与增删差异", "保存流程节点", fieldCode);
        }
        fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE_ROW, fieldCode);
        if (hasFull) {
            List<Long> next = deduplicateIds(fullReplacement);
            for (Long id : next) {
                if (!original.contains(id) && !lockedValidIds.contains(id)) {
                    throw businessError(UserErrorCode.DATA_NOT_EXIST, "所选" + label + "不存在或已删除",
                            "保存流程节点", String.valueOf(id));
                }
            }
            return next;
        }
        List<Long> addList = deduplicateIds(added);
        List<Long> remList = deduplicateIds(removed);
        for (Long id : addList) {
            if (remList.contains(id)) {
                throw businessError(UserErrorCode.PARAM_ERROR, label + "不能对同一项同时新增和移除",
                        "保存流程节点", String.valueOf(id));
            }
            if (!original.contains(id) && !lockedValidIds.contains(id)) {
                throw businessError(UserErrorCode.DATA_NOT_EXIST, "所选" + label + "不存在或已删除",
                        "保存流程节点", String.valueOf(id));
            }
        }
        LinkedHashSet<Long> merged = new LinkedHashSet<>(original);
        merged.removeAll(remList);
        merged.addAll(addList);
        return List.copyOf(merged);
    }

    /** 按差集维护 {@code aps_workflow_row_ref}，保留未变关联行主键。 */
    private void replaceRowRefs(Long workflowRowId,
                                Integer refType,
                                List<Long> beforeIds,
                                List<Long> afterIds,
                                Long operatorId,
                                LocalDateTime now) {
        Set<Long> beforeSet = new LinkedHashSet<>(beforeIds);
        Set<Long> afterSet = new LinkedHashSet<>(afterIds);
        List<Long> toRemove = beforeSet.stream().filter(id -> !afterSet.contains(id)).toList();
        List<Long> toAdd = afterSet.stream().filter(id -> !beforeSet.contains(id)).toList();
        if (!toRemove.isEmpty()) {
            super.baseMapper.softDeleteRowRefs(workflowRowId, refType, toRemove, operatorId, now);
        }
        if (!toAdd.isEmpty()) {
            List<ApsWorkflowDao.RowRefRecord> inserts = new ArrayList<>(toAdd.size());
            for (Long refId : toAdd) {
                ApsWorkflowDao.RowRefRecord rec = new ApsWorkflowDao.RowRefRecord();
                rec.setId(snowflakeIdGenerator.nextLongId());
                rec.setWorkflowRowId(workflowRowId);
                rec.setRefType(refType);
                rec.setRefId(refId);
                inserts.add(rec);
            }
            super.baseMapper.insertRowRefs(inserts, operatorId, now);
        }
    }

    /** 将整组明细的新旧主键与动态列补丁交给 {@code PageDesignService.saveRows} 统一校验并落库。 */
    private boolean saveDetailExtensions(Long workflowId,
                                         String group,
                                         Collection<Long> finalIds,
                                         Set<Long> existingIds,
                                         Map<Long, Map<String, List<String>>> patchById) {
        List<DetailColumn> carriers = new ArrayList<>(finalIds.size());
        List<Long> oldKeys = new ArrayList<>(finalIds.size());
        List<Long> newKeys = new ArrayList<>(finalIds.size());
        for (Long id : finalIds) {
            DetailExtensionCarrier carrier = new DetailExtensionCarrier(patchById.get(id));
            carriers.add(carrier);
            oldKeys.add(existingIds.contains(id) ? id : null);
            newKeys.add(id);
        }
        return pageDesignService.saveRows(ApsWorkflowEntity.RESOURCE, workflowId, group, carriers, oldKeys, newKeys, false);
    }

    /** 装配指定流程的行列表、子流程列表、跨资源授权回显名称与动态列值。 */
    private RowAssembly assembleRows(Long workflowId, Long filterNodeId, String filterNodeName, boolean fillDynamic) {
        List<ApsWorkflowDao.RowRecord> rawRows = super.baseMapper.queryRows(workflowId);
        if (rawRows.isEmpty()) {
            return new RowAssembly(List.of(), List.of(), Map.of());
        }
        List<Long> rowIds = rawRows.stream().map(ApsWorkflowDao.RowRecord::getId).toList();
        List<ApsWorkflowDao.RowRefRecord> refs = super.baseMapper.queryRowRefs(rowIds);
        List<ApsWorkflowDao.ChildRecord> rawChildren = super.baseMapper.queryChildren(rowIds);

        // 收集所有涉及的节点、工序组与部门主键，按来源权限批量回显，杜绝 N+1 与越权泄露
        Set<Long> allNodeIds = new LinkedHashSet<>();
        for (ApsWorkflowDao.RowRecord r : rawRows) {
            allNodeIds.add(r.getNodeId());
        }
        for (ApsWorkflowDao.ChildRecord c : rawChildren) {
            allNodeIds.add(c.getNodeId());
        }
        Map<Long, ApsNodeVO> visibleNodes = loadAuthorizedNodes(allNodeIds);

        Set<Long> allGroupIds = new LinkedHashSet<>();
        Set<Long> allDeptIds = new LinkedHashSet<>();
        Map<Long, List<Long>> groupIdsByRow = new HashMap<>();
        Map<Long, List<Long>> deptIdsByRow = new HashMap<>();
        for (ApsWorkflowDao.RowRefRecord ref : refs) {
            if (ApsWorkflowEntity.RowRefType.PROCESS_GROUP.equalsValue(ref.getRefType())) {
                groupIdsByRow.computeIfAbsent(ref.getWorkflowRowId(), k -> new ArrayList<>()).add(ref.getRefId());
                allGroupIds.add(ref.getRefId());
            } else if (ApsWorkflowEntity.RowRefType.DEPARTMENT.equalsValue(ref.getRefType())) {
                deptIdsByRow.computeIfAbsent(ref.getWorkflowRowId(), k -> new ArrayList<>()).add(ref.getRefId());
                allDeptIds.add(ref.getRefId());
            }
        }
        Map<Long, String> groupNames = loadAuthorizedGroupNames(allGroupIds);
        Map<Long, String> deptNames = loadAuthorizedDepartmentNames(allDeptIds);

        boolean canViewNodeName = hasPermission(ApsNodeEntity.PERM_QUERY)
                && fieldAccess.canView(ApsNodeEntity.RESOURCE, FIELD_NAME);
        boolean canViewNodeType = hasPermission(ApsNodeEntity.PERM_QUERY)
                && fieldAccess.canView(ApsNodeEntity.RESOURCE, FIELD_NODE_TYPE);
        boolean canViewRowNodeId = fieldAccess.canView(ApsWorkflowEntity.RESOURCE_ROW, FIELD_NODE_ID);
        boolean canViewPrev = fieldAccess.canView(ApsWorkflowEntity.RESOURCE_ROW, FIELD_PREVIOUS_ROW_ID);
        boolean canViewNext = fieldAccess.canView(ApsWorkflowEntity.RESOURCE_ROW, FIELD_NEXT_ROW_ID);
        boolean canViewCtrl = fieldAccess.canView(ApsWorkflowEntity.RESOURCE_ROW, FIELD_CONTROL_ROW_ID);
        boolean canViewChildNodeId = fieldAccess.canView(ApsWorkflowEntity.RESOURCE_CHILD, FIELD_NODE_ID);

        Map<Long, String> authorizedNodeNameByRowId = new HashMap<>(rawRows.size());
        for (ApsWorkflowDao.RowRecord r : rawRows) {
            ApsNodeVO node = visibleNodes.get(r.getNodeId());
            if (canViewNodeName && node != null && node.getName() != null) {
                authorizedNodeNameByRowId.put(r.getId(), node.getName());
            }
        }

        // 先构造子流程节点 VO 并按父行分组
        Map<Long, List<ApsWorkflowRowVO.Child>> childVosByRow = new LinkedHashMap<>();
        List<ApsWorkflowRowVO.Child> flatChildren = new ArrayList<>(rawChildren.size());
        for (ApsWorkflowDao.ChildRecord c : rawChildren) {
            ApsWorkflowRowVO.Child childVo = new ApsWorkflowRowVO.Child();
            childVo.setId(c.getId());
            childVo.setWorkflowRowId(c.getWorkflowRowId());
            childVo.setNodeId(c.getNodeId());
            childVo.setScheduleType(c.getScheduleType());
            childVo.setSortOrder(c.getSortOrder());
            ApsNodeVO node = visibleNodes.get(c.getNodeId());
            if (canViewChildNodeId && node != null) {
                if (canViewNodeName) {
                    childVo.setNodeName(node.getName());
                }
                if (canViewNodeType) {
                    childVo.setNodeType(node.getNodeType());
                }
            }
            childVosByRow.computeIfAbsent(c.getWorkflowRowId(), k -> new ArrayList<>()).add(childVo);
            flatChildren.add(childVo);
        }
        if (fillDynamic && !flatChildren.isEmpty()) {
            pageDesignService.fillRows(ApsWorkflowEntity.RESOURCE, workflowId, GROUP_CHILDREN,
                    flatChildren, ApsWorkflowRowVO.Child::getId);
        }

        // 构造流程行 VO，并按可选 nodeId / nodeName 过滤（仅在可见名称范围内匹配，不泄露隐藏名称）
        String trimmedNodeName = StringUtils.stripToNull(filterNodeName);
        List<ApsWorkflowRowVO> rowVos = new ArrayList<>(rawRows.size());
        for (ApsWorkflowDao.RowRecord r : rawRows) {
            if (filterNodeId != null && (!canViewRowNodeId || !Objects.equals(r.getNodeId(), filterNodeId))) {
                continue;
            }
            String rowNodeName = canViewRowNodeId ? authorizedNodeNameByRowId.get(r.getId()) : null;
            if (trimmedNodeName != null && (rowNodeName == null || !rowNodeName.contains(trimmedNodeName))) {
                continue;
            }
            ApsWorkflowRowVO vo = new ApsWorkflowRowVO();
            vo.setId(r.getId());
            vo.setWorkflowId(r.getWorkflowId());
            vo.setNodeId(r.getNodeId());
            vo.setScheduleType(r.getScheduleType());
            vo.setSortOrder(r.getSortOrder());
            vo.setPreviousRowId(r.getPreviousRowId());
            vo.setNextRowId(r.getNextRowId());
            vo.setControlRowId(r.getControlRowId());
            vo.setEndFlag(r.getEndFlag());

            ApsNodeVO node = visibleNodes.get(r.getNodeId());
            if (canViewRowNodeId && node != null) {
                if (canViewNodeName) {
                    vo.setNodeName(node.getName());
                }
                if (canViewNodeType) {
                    vo.setNodeType(node.getNodeType());
                }
            }
            if (canViewPrev && r.getPreviousRowId() != null) {
                vo.setPreviousNodeName(authorizedNodeNameByRowId.get(r.getPreviousRowId()));
            }
            if (canViewNext && r.getNextRowId() != null) {
                vo.setNextNodeName(authorizedNodeNameByRowId.get(r.getNextRowId()));
            }
            if (canViewCtrl && r.getControlRowId() != null) {
                vo.setControlNodeName(authorizedNodeNameByRowId.get(r.getControlRowId()));
            }
            List<Long> gIds = groupIdsByRow.getOrDefault(r.getId(), List.of());
            vo.setProcessGroupIds(gIds);
            if (!groupNames.isEmpty() && !gIds.isEmpty()) {
                vo.setProcessGroupNames(mapNames(gIds, groupNames));
            }
            List<Long> dIds = deptIdsByRow.getOrDefault(r.getId(), List.of());
            vo.setDepartmentIds(dIds);
            if (!deptNames.isEmpty() && !dIds.isEmpty()) {
                vo.setDepartmentNames(mapNames(dIds, deptNames));
            }
            if (fieldAccess.canView(ApsWorkflowEntity.RESOURCE, GROUP_CHILDREN)) {
                vo.setChildren(childVosByRow.getOrDefault(r.getId(), List.of()));
            }
            rowVos.add(vo);
        }
        if (fillDynamic && !rowVos.isEmpty()) {
            pageDesignService.fillRows(ApsWorkflowEntity.RESOURCE, workflowId, GROUP_ROWS, rowVos, ApsWorkflowRowVO::getId);
        }
        return new RowAssembly(rowVos, flatChildren, authorizedNodeNameByRowId);
    }

    /** 装配指定流程的推算目标、参与项及动态列值。 */
    private CalcAssembly assembleCalculations(Long workflowId,
                                              Integer startType,
                                              Long startRowId,
                                              Map<Long, String> authorizedNodeNameByRowId) {
        Long effectiveStartRowId = ApsWorkflowEntity.CalcStartType.ROW.equalsValue(startType) ? startRowId : null;
        List<ApsWorkflowDao.CalcRecord> rawCalcs = super.baseMapper.queryCalculations(workflowId, startType, effectiveStartRowId);
        if (rawCalcs.isEmpty()) {
            return new CalcAssembly(List.of(), List.of());
        }
        List<Long> calcIds = rawCalcs.stream().map(ApsWorkflowDao.CalcRecord::getId).toList();
        List<ApsWorkflowDao.TermRecord> rawTerms = super.baseMapper.queryTermsByCalcIds(calcIds);

        boolean canViewStartRow = fieldAccess.canView(ApsWorkflowEntity.RESOURCE_CALC, FIELD_START_ROW_ID);
        boolean canViewTargetRow = fieldAccess.canView(ApsWorkflowEntity.RESOURCE_CALC, FIELD_TARGET_ROW_ID);
        boolean canViewTermRow = fieldAccess.canView(ApsWorkflowEntity.RESOURCE_TERM, FIELD_WORKFLOW_ROW_ID);

        Map<Long, List<ApsWorkflowCalculationVO.Term>> termsByCalc = new LinkedHashMap<>();
        List<ApsWorkflowCalculationVO.Term> flatTerms = new ArrayList<>(rawTerms.size());
        for (ApsWorkflowDao.TermRecord t : rawTerms) {
            ApsWorkflowCalculationVO.Term termVo = new ApsWorkflowCalculationVO.Term();
            termVo.setId(t.getId());
            termVo.setCalcId(t.getCalcId());
            termVo.setWorkflowRowId(t.getWorkflowRowId());
            termVo.setMode(t.getMode());
            if (canViewTermRow) {
                termVo.setWorkflowRowNodeName(authorizedNodeNameByRowId.get(t.getWorkflowRowId()));
            }
            termsByCalc.computeIfAbsent(t.getCalcId(), k -> new ArrayList<>()).add(termVo);
            flatTerms.add(termVo);
        }
        if (!flatTerms.isEmpty()) {
            pageDesignService.fillRows(ApsWorkflowEntity.RESOURCE, workflowId, GROUP_TERMS,
                    flatTerms, ApsWorkflowCalculationVO.Term::getId);
        }

        List<ApsWorkflowCalculationVO> calcVos = new ArrayList<>(rawCalcs.size());
        for (ApsWorkflowDao.CalcRecord c : rawCalcs) {
            ApsWorkflowCalculationVO vo = new ApsWorkflowCalculationVO();
            vo.setId(c.getId());
            vo.setWorkflowId(c.getWorkflowId());
            vo.setStartType(c.getStartType());
            vo.setStartRowId(c.getStartRowId());
            vo.setTargetRowId(c.getTargetRowId());
            if (canViewStartRow) {
                vo.setStartNodeName(resolveStartDisplayName(c.getStartType(), c.getStartRowId(), authorizedNodeNameByRowId));
            }
            if (canViewTargetRow) {
                vo.setTargetNodeName(authorizedNodeNameByRowId.get(c.getTargetRowId()));
            }
            if (fieldAccess.canView(ApsWorkflowEntity.RESOURCE, GROUP_TERMS)) {
                vo.setTerms(termsByCalc.getOrDefault(c.getId(), List.of()));
            }
            calcVos.add(vo);
        }
        pageDesignService.fillRows(ApsWorkflowEntity.RESOURCE, workflowId, GROUP_CALCULATIONS,
                calcVos, ApsWorkflowCalculationVO::getId);
        return new CalcAssembly(calcVos, flatTerms);
    }

    private ApsWorkflowDao.CalcRecord resolveDefaultCalc(Long workflowId,
                                                         Integer startType,
                                                         Long startRowId,
                                                         Long targetRowId,
                                                         String cKey,
                                                         Map<String, ApsWorkflowDao.CalcRecord> existingCalcByKey,
                                                         List<ApsWorkflowDao.CalcRecord> calcsToInsert,
                                                         Map<String, ApsWorkflowDao.CalcRecord> newCalcByKey,
                                                         Set<Long> retainedCalcIds) {
        ApsWorkflowDao.CalcRecord existing = existingCalcByKey.get(cKey);
        if (existing != null) {
            retainedCalcIds.add(existing.getId());
            return existing;
        }
        ApsWorkflowDao.CalcRecord created = new ApsWorkflowDao.CalcRecord();
        created.setId(snowflakeIdGenerator.nextLongId());
        created.setWorkflowId(workflowId);
        created.setStartType(startType);
        created.setStartRowId(startRowId);
        created.setTargetRowId(targetRowId);
        calcsToInsert.add(created);
        newCalcByKey.put(cKey, created);
        return created;
    }

    private ApsWorkflowDao.TermRecord resolveDefaultTerm(Long calcId,
                                                         Long workflowRowId,
                                                         Integer mode,
                                                         String tKey,
                                                         Map<String, ApsWorkflowDao.TermRecord> existingTermByKey,
                                                         List<ApsWorkflowDao.TermRecord> termsToInsert,
                                                         List<ApsWorkflowDao.TermRecord> termsToUpdate,
                                                         Map<String, ApsWorkflowDao.TermRecord> newTermByKey,
                                                         Set<Long> retainedTermIds) {
        ApsWorkflowDao.TermRecord existing = existingTermByKey.get(tKey);
        if (existing != null) {
            retainedTermIds.add(existing.getId());
            if (!Objects.equals(existing.getMode(), mode)) {
                ApsWorkflowDao.TermRecord updated = copyTermRecord(existing);
                updated.setMode(mode);
                termsToUpdate.add(updated);
                return updated;
            }
            return existing;
        }
        ApsWorkflowDao.TermRecord created = new ApsWorkflowDao.TermRecord();
        created.setId(snowflakeIdGenerator.nextLongId());
        created.setCalcId(calcId);
        created.setWorkflowRowId(workflowRowId);
        created.setMode(mode);
        termsToInsert.add(created);
        newTermByKey.put(tKey, created);
        return created;
    }

    private void validateSupplementExtensions(Map<String, List<String>> extensions,
                                              Map<String, PageDesignService.Visible> creatableCols,
                                              String groupTitle) {
        if (extensions == null || extensions.isEmpty()) {
            return;
        }
        for (String code : extensions.keySet()) {
            if (!creatableCols.containsKey(code)) {
                throw businessError(UserErrorCode.NO_PERMISSION,
                        groupTitle + "动态列补填包含未授权或不可新增填写的字段", "生成默认推算", code);
            }
        }
    }

    private List<String> findMissingCodes(List<PageDesignService.Visible> requiredCols,
                                          Map<String, List<String>> provided) {
        List<String> missing = new ArrayList<>();
        for (PageDesignService.Visible col : requiredCols) {
            List<String> values = provided.get(col.field().code());
            boolean filled = values != null && values.stream().anyMatch(StringUtils::isNotBlank);
            if (!filled) {
                missing.add(col.field().code());
            }
        }
        return missing;
    }

    private Map<Long, String> resolveAuthorizedNodeNameByRowId(List<ApsWorkflowDao.RowRecord> rows) {
        if (rows.isEmpty() || !hasPermission(ApsNodeEntity.PERM_QUERY)
                || !fieldAccess.canView(ApsNodeEntity.RESOURCE, FIELD_NAME)) {
            return Map.of();
        }
        Set<Long> nodeIds = rows.stream().map(ApsWorkflowDao.RowRecord::getNodeId).collect(Collectors.toSet());
        Map<Long, ApsNodeVO> visibleNodes = loadAuthorizedNodes(nodeIds);
        Map<Long, String> map = new HashMap<>(rows.size());
        for (ApsWorkflowDao.RowRecord r : rows) {
            ApsNodeVO node = visibleNodes.get(r.getNodeId());
            if (node != null && node.getName() != null) {
                map.put(r.getId(), node.getName());
            }
        }
        return map;
    }

    private String resolveStartDisplayName(Integer startType, Long startRowId, Map<Long, String> nodeNameByRowId) {
        if (ApsWorkflowEntity.CalcStartType.ORDER_DATE.equalsValue(startType)) {
            return ApsWorkflowEntity.CalcStartType.ORDER_DATE.getDesc();
        }
        if (ApsWorkflowEntity.CalcStartType.REVERSE_BASE.equalsValue(startType)) {
            return ApsWorkflowEntity.CalcStartType.REVERSE_BASE.getDesc();
        }
        return startRowId == null ? null : nodeNameByRowId.get(startRowId);
    }

    private Map<Long, ProcessGroupEntity> lockProcessGroups(Collection<Long> ids) {
        List<Long> sorted = ids.stream().filter(id -> id != null && id > 0).distinct().sorted().toList();
        if (sorted.isEmpty()) {
            return Map.of();
        }
        List<ProcessGroupEntity> locked = processGroupDao.selectByIdsForUpdate(sorted);
        return locked == null ? Map.of()
                : locked.stream().collect(Collectors.toMap(ProcessGroupEntity::getId, Function.identity()));
    }

    private Set<Long> lockDepartments(Collection<Long> ids) {
        List<Long> sorted = ids.stream().filter(id -> id != null && id > 0).distinct().sorted().toList();
        if (sorted.isEmpty()) {
            return Set.of();
        }
        Set<Long> valid = new LinkedHashSet<>();
        for (Long deptId : sorted) {
            Long lockedId = departmentDao.lockId(deptId);
            if (lockedId != null) {
                valid.add(lockedId);
            }
        }
        return valid;
    }

    private Map<Long, ApsNodeEntity> lockNodes(Collection<Long> ids) {
        List<Long> sorted = ids.stream().filter(id -> id != null && id > 0).distinct().sorted().toList();
        if (sorted.isEmpty()) {
            return Map.of();
        }
        List<ApsNodeEntity> locked = apsNodeDao.lockNodes(sorted);
        return locked == null ? Map.of()
                : locked.stream().collect(Collectors.toMap(ApsNodeEntity::getId, Function.identity()));
    }

    private Set<Long> resolveVisibleNodeIds(Collection<Long> ids) {
        List<Long> unique = ids.stream().filter(id -> id != null && id > 0).distinct().toList();
        if (unique.isEmpty()) {
            return Set.of();
        }
        if (!hasPermission(ApsNodeEntity.PERM_QUERY)) {
            return Set.of();
        }
        List<ApsNodeVO> visible = apsNodeService.queryReferences(unique, null);
        return visible == null ? Set.of()
                : visible.stream().map(ApsNodeVO::getId).collect(Collectors.toSet());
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

    private Map<Long, String> loadAuthorizedGroupNames(Collection<Long> ids) {
        if (ids.isEmpty() || !hasPermission(ProcessEnums.PERM_GROUP_QUERY)
                || !fieldAccess.canView(ApsWorkflowEntity.RESOURCE_ROW, FIELD_PROCESS_GROUP_IDS)
                || !fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_GROUP, FIELD_NAME)) {
            return Map.of();
        }
        List<ProcessGroupEntity> groups = processGroupDao.selectBatchIds(ids);
        if (groups == null || groups.isEmpty()) {
            return Map.of();
        }
        Map<Long, String> map = new HashMap<>(groups.size());
        for (ProcessGroupEntity g : groups) {
            if (g != null && g.getId() != null && g.getName() != null) {
                map.put(g.getId(), g.getName());
            }
        }
        return map;
    }

    private Map<Long, String> loadAuthorizedDepartmentNames(Collection<Long> ids) {
        if (ids.isEmpty() || !hasPermission(PERM_DEPARTMENT_QUERY)
                || !fieldAccess.canView(ApsWorkflowEntity.RESOURCE_ROW, FIELD_DEPARTMENT_IDS)) {
            return Map.of();
        }
        List<DepartmentEntity> depts = departmentDao.selectBatchIds(ids);
        if (depts == null || depts.isEmpty()) {
            return Map.of();
        }
        Map<Long, String> map = new HashMap<>(depts.size());
        for (DepartmentEntity d : depts) {
            if (d != null && d.getId() != null && d.getDepartmentName() != null) {
                map.put(d.getId(), d.getDepartmentName());
            }
        }
        return map;
    }

    private void fillOrderClassNames(List<ApsWorkflowVO> vos) {
        if (vos.isEmpty() || !fieldAccess.canView(ApsWorkflowEntity.RESOURCE, FIELD_ORDER_CLASS)) {
            return;
        }
        Set<String> codes = vos.stream().map(ApsWorkflowVO::getOrderClass)
                .filter(StringUtils::isNotBlank).collect(Collectors.toSet());
        if (codes.isEmpty()) {
            return;
        }
        Map<String, String> labelMap = loadOrderClassDictMap(false);
        for (ApsWorkflowVO vo : vos) {
            if (StringUtils.isNotBlank(vo.getOrderClass())) {
                vo.setOrderClassName(labelMap.getOrDefault(vo.getOrderClass(), vo.getOrderClass()));
            }
        }
    }

    private void validateOrderClassValue(String orderClass, String action) {
        Map<String, String> enabledMap = loadOrderClassDictMap(true);
        if (!enabledMap.containsKey(orderClass)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "所选订单类别不存在或已停用", action, orderClass);
        }
    }

    private Map<String, String> loadOrderClassDictMap(boolean onlyEnabled) {
        DictEntity dict = dictDao.selectByCode(ApsWorkflowEntity.DICT_ORDER_CLASS);
        if (dict == null) {
            return Map.of();
        }
        var wrapper = Wrappers.lambdaQuery(DictDataEntity.class)
                .select(DictDataEntity::getDataValue, DictDataEntity::getDataLabel, DictDataEntity::getDisabledFlag)
                .eq(DictDataEntity::getDictId, dict.getId());
        if (onlyEnabled) {
            wrapper.eq(DictDataEntity::getDisabledFlag, 0);
        }
        List<DictDataEntity> items = dictDataDao.selectList(wrapper);
        if (items == null || items.isEmpty()) {
            return Map.of();
        }
        Map<String, String> map = new LinkedHashMap<>(items.size());
        for (DictDataEntity item : items) {
            if (StringUtils.isNotBlank(item.getDataValue())) {
                map.put(item.getDataValue(), StringUtils.defaultIfBlank(item.getDataLabel(), item.getDataValue()));
            }
        }
        return map;
    }

    private ApsWorkflowEntity readWorkflowInScope(Long id, String action) {
        ApsWorkflowEntity entity = dataScopeOperations.read(
                super.lambdaQuery().eq(ApsWorkflowEntity::getId, id),
                DataScopeTypeEnum.APS_WORKFLOW,
                ApsWorkflowEntity::getDepartmentId
        ).one();
        if (entity == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "生产流程不存在或无权访问", action, String.valueOf(id));
        }
        return entity;
    }

    private ApsWorkflowEntity lockAndCheckWorkflow(Long id, Integer expectedVersion,
                                                   ResolvedDataScope scope, String action) {
        ApsWorkflowEntity current = super.baseMapper.lockWorkflow(id);
        if (current == null || !isWithinScope(current, scope)) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "生产流程不存在或无权操作", action, String.valueOf(id));
        }
        if (!Objects.equals(current.getVersion(), expectedVersion)) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "生产流程数据已变更，请刷新后重试",
                    action, String.valueOf(id));
        }
        return current;
    }

    private void touchWorkflowVersion(Long workflowId, Integer expectedVersion,
                                      ResolvedDataScope scope, String action) {
        int affected = super.baseMapper.touchVersion(workflowId, expectedVersion,
                RequestUtil.getRequestUserId(), DateUtil.now(), scope);
        if (affected != 1) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "生产流程数据已变更，请刷新后重试",
                    action, String.valueOf(workflowId));
        }
    }

    private void assertUniqueName(String name, Long excludeId, String action) {
        var wrapper = Wrappers.lambdaQuery(ApsWorkflowEntity.class)
                .apply("TRIM(name) = {0}", name);
        if (excludeId != null) {
            wrapper.ne(ApsWorkflowEntity::getId, excludeId);
        }
        if (super.count(wrapper) > 0) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "流程名称已存在", action, name);
        }
    }

    private Long creationDepartment(ResolvedDataScope scope) {
        RequestUser user = RequestUtil.getRequestUser();
        Long deptId = user == null ? null : user.getDepartmentId();
        if (deptId == null || deptId <= 0) {
            throw businessError(UserErrorCode.NO_PERMISSION, "当前账号未归属有效部门，无法建档", "新建生产流程", "dept");
        }
        if (scope == null || scope.kind() == null) {
            throw businessError(UserErrorCode.NO_PERMISSION, "缺少生产流程写数据范围权限", "新建生产流程", "scope");
        }
        boolean allowed = switch (scope.kind()) {
            case ALL -> true;
            case SELF -> scope.departmentId() == null || Objects.equals(scope.departmentId(), deptId);
            case DEPARTMENTS, SELF_OR_DEPARTMENTS -> scope.departmentIds() != null
                    && scope.departmentIds().contains(deptId);
            default -> false;
        };
        if (!allowed) {
            throw businessError(UserErrorCode.NO_PERMISSION, "当前数据范围不支持在本部门建档", "新建生产流程", String.valueOf(deptId));
        }
        return deptId;
    }

    private boolean isWithinScope(ApsWorkflowEntity entity, ResolvedDataScope scope) {
        if (entity == null || scope == null || scope.kind() == null) {
            return false;
        }
        return switch (scope.kind()) {
            case ALL -> true;
            case SELF -> scope.userId() != null && Objects.equals(entity.getCreateBy(), scope.userId())
                    && (scope.departmentId() == null || Objects.equals(entity.getDepartmentId(), scope.departmentId()));
            case DEPARTMENTS -> scope.departmentIds() != null && scope.departmentIds().contains(entity.getDepartmentId());
            case SELF_OR_DEPARTMENTS -> (scope.userId() != null && Objects.equals(entity.getCreateBy(), scope.userId()))
                    || (scope.departmentIds() != null && scope.departmentIds().contains(entity.getDepartmentId()));
            default -> false;
        };
    }

    private ApsWorkflowQueryDTO prepareSafeQuery(ApsWorkflowQueryDTO raw) {
        ApsWorkflowQueryDTO safe = new ApsWorkflowQueryDTO();
        safe.setPageNum(raw.getPageNum());
        safe.setPageSize(raw.getPageSize());
        safe.setName(fieldAccess.canView(ApsWorkflowEntity.RESOURCE, FIELD_NAME)
                ? escapeLike(StringUtils.stripToNull(raw.getName())) : null);
        safe.setOrderType(fieldAccess.canView(ApsWorkflowEntity.RESOURCE, FIELD_ORDER_TYPE) ? raw.getOrderType() : null);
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
        return switch (field) {
            case "orderType" -> matchEnumValue(ApsWorkflowEntity.OrderType.values(), trimmed);
            case "reverseDateType" -> matchEnumValue(ApsWorkflowEntity.ReverseDateType.values(), trimmed);
            case "startDateCalc" -> matchEnumValue(ApsWorkflowEntity.StartDateCalc.values(), trimmed);
            case "billTag" -> matchEnumValue(ApsWorkflowEntity.BillTag.values(), trimmed);
            case "reportType" -> matchEnumValue(ApsWorkflowEntity.ReportType.values(), trimmed);
            case "forwardDateType" -> matchEnumValue(ApsWorkflowEntity.ForwardDateType.values(), trimmed);
            case "delayDayType" -> matchEnumValue(ApsWorkflowEntity.DelayDayType.values(), trimmed);
            default -> escapeLike(trimmed);
        };
    }

    private String matchEnumValue(BaseEnum[] enums, String keyword) {
        for (BaseEnum item : enums) {
            if (String.valueOf(item.getValue()).equals(keyword) || item.getDesc().equals(keyword)) {
                return String.valueOf(item.getValue());
            }
        }
        return HEADER_NO_MATCH;
    }

    private boolean hasRowFilter(ApsWorkflowQueryDTO query) {
        return query.getNodeId() != null
                || StringUtils.isNotBlank(query.getNodeName())
                || (query.getHeaderFilters() != null && !query.getHeaderFilters().isEmpty())
                || (query.getHeaderSort() != null && StringUtils.isNotBlank(query.getHeaderSort().getField()));
    }

    private void requireRowUpdateField(String fieldCode) {
        requirePermission(ApsWorkflowEntity.PERM_ROW_UPDATE, "缺少编辑流程节点权限");
        fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE, GROUP_ROWS);
        fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE_ROW, fieldCode);
    }

    private void requireChildUpdateField(String fieldCode) {
        requirePermission(ApsWorkflowEntity.PERM_CHILD_UPDATE, "缺少编辑子流程节点权限");
        fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE, GROUP_CHILDREN);
        fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE_CHILD, fieldCode);
    }

    private void requireCalcUpdateField(String fieldCode) {
        requirePermission(ApsWorkflowEntity.PERM_CALC_UPDATE, "缺少编辑推算设置权限");
        fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE, GROUP_CALCULATIONS);
        fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE_CALC, fieldCode);
    }

    private void requireTermUpdateField(String fieldCode) {
        requirePermission(ApsWorkflowEntity.PERM_CALC_UPDATE, "缺少编辑推算设置权限");
        fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE, GROUP_TERMS);
        fieldAccess.requireEdit(ApsWorkflowEntity.RESOURCE_TERM, fieldCode);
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
                DataChangeLogBusinessTypeEnum.APS_WORKFLOW_VALUE,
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

    private static String calcBusinessKey(Integer startType, Long startRowId, Long targetRowId) {
        return startType + ":" + (startRowId == null ? 0L : startRowId) + ":" + targetRowId;
    }

    private static String termBusinessKey(Integer startType, Long startRowId, Long targetRowId, Long workflowRowId) {
        return calcBusinessKey(startType, startRowId, targetRowId) + ":" + workflowRowId;
    }

    private static void collectPositiveIds(Set<Long> target, List<Long> source) {
        if (source == null) {
            return;
        }
        for (Long id : source) {
            if (id != null && id > 0) {
                target.add(id);
            }
        }
    }

    private static List<Long> deduplicateIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LinkedHashSet<Long> unique = new LinkedHashSet<>();
        for (Long id : ids) {
            if (id != null && id > 0) {
                unique.add(id);
            }
        }
        return List.copyOf(unique);
    }

    private static List<String> mapNames(List<Long> ids, Map<Long, String> nameMap) {
        List<String> names = new ArrayList<>(ids.size());
        for (Long id : ids) {
            String name = nameMap.get(id);
            if (name != null) {
                names.add(name);
            }
        }
        return names;
    }

    private static String joinTexts(List<String> values) {
        if (values == null || values.isEmpty()) {
            return "";
        }
        return String.join(JOIN_SEPARATOR, values);
    }

    private static String escapeLike(String raw) {
        if (raw == null) {
            return null;
        }
        return raw.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private static ApsWorkflowDao.RowRecord copyRowRecord(ApsWorkflowDao.RowRecord src) {
        ApsWorkflowDao.RowRecord copy = new ApsWorkflowDao.RowRecord();
        copy.setId(src.getId());
        copy.setWorkflowId(src.getWorkflowId());
        copy.setNodeId(src.getNodeId());
        copy.setScheduleType(src.getScheduleType());
        copy.setSortOrder(src.getSortOrder());
        copy.setPreviousRowId(src.getPreviousRowId());
        copy.setNextRowId(src.getNextRowId());
        copy.setControlRowId(src.getControlRowId());
        copy.setEndFlag(src.getEndFlag());
        copy.setCreateTime(src.getCreateTime());
        return copy;
    }

    private static ApsWorkflowDao.ChildRecord copyChildRecord(ApsWorkflowDao.ChildRecord src) {
        ApsWorkflowDao.ChildRecord copy = new ApsWorkflowDao.ChildRecord();
        copy.setId(src.getId());
        copy.setWorkflowRowId(src.getWorkflowRowId());
        copy.setNodeId(src.getNodeId());
        copy.setScheduleType(src.getScheduleType());
        copy.setSortOrder(src.getSortOrder());
        copy.setCreateTime(src.getCreateTime());
        return copy;
    }

    private static ApsWorkflowDao.CalcRecord copyCalcRecord(ApsWorkflowDao.CalcRecord src) {
        ApsWorkflowDao.CalcRecord copy = new ApsWorkflowDao.CalcRecord();
        copy.setId(src.getId());
        copy.setWorkflowId(src.getWorkflowId());
        copy.setStartType(src.getStartType());
        copy.setStartRowId(src.getStartRowId());
        copy.setTargetRowId(src.getTargetRowId());
        copy.setCreateTime(src.getCreateTime());
        return copy;
    }

    private static ApsWorkflowDao.TermRecord copyTermRecord(ApsWorkflowDao.TermRecord src) {
        ApsWorkflowDao.TermRecord copy = new ApsWorkflowDao.TermRecord();
        copy.setId(src.getId());
        copy.setCalcId(src.getCalcId());
        copy.setWorkflowRowId(src.getWorkflowRowId());
        copy.setMode(src.getMode());
        copy.setCreateTime(src.getCreateTime());
        return copy;
    }

    private BusinessException businessError(UserErrorCode code, String msg, String action, String ref) {
        log.warn("{} - {}失败, code: {}, ref: {}, reason: {}", BIZ_NAME, action, code.getCode(), ref, msg);
        return new BusinessException(code, msg);
    }

    private record RowAssembly(List<ApsWorkflowRowVO> rows,
                               List<ApsWorkflowRowVO.Child> flatChildren,
                               Map<Long, String> authorizedNodeNameByRowId) {
    }

    private record CalcAssembly(List<ApsWorkflowCalculationVO> calculations,
                                List<ApsWorkflowCalculationVO.Term> flatTerms) {
    }

    /** 内部动态列保存载体，仅用于在事务内把行动态补丁传递给 {@code PageDesignService.saveRows}。 */
    private static final class DetailExtensionCarrier implements DetailColumn {
        private Map<String, List<String>> rowExtensions;

        private DetailExtensionCarrier(Map<String, List<String>> rowExtensions) {
            this.rowExtensions = rowExtensions;
        }

        @Override
        public Map<String, List<String>> getRowExtensions() {
            return rowExtensions;
        }

        @Override
        public void setRowExtensions(Map<String, List<String>> values) {
            this.rowExtensions = values;
        }
    }
}
