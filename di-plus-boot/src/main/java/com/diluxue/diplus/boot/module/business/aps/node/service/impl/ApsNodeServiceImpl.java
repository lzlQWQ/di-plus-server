package com.diluxue.diplus.boot.module.business.aps.node.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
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
import com.diluxue.diplus.base.common.util.DateFormatterEnum;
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
import com.diluxue.diplus.boot.module.business.aps.node.domain.dto.ApsNodeActionDTO;
import com.diluxue.diplus.boot.module.business.aps.node.domain.dto.ApsNodeAddDTO;
import com.diluxue.diplus.boot.module.business.aps.node.domain.dto.ApsNodeUpdateDTO;
import com.diluxue.diplus.boot.module.business.aps.node.domain.dto.query.ApsNodeQueryDTO;
import com.diluxue.diplus.boot.module.business.aps.node.domain.entity.ApsNodeEntity;
import com.diluxue.diplus.boot.module.business.aps.node.domain.vo.ApsNodeExcelVO;
import com.diluxue.diplus.boot.module.business.aps.node.domain.vo.ApsNodeVO;
import com.diluxue.diplus.boot.module.business.aps.node.service.ApsNodeService;
import com.diluxue.diplus.boot.module.business.material.category.dao.MaterialCategoryDao;
import com.diluxue.diplus.boot.module.business.material.category.domain.entity.MaterialCategoryEntity;
import com.diluxue.diplus.boot.module.business.material.category.service.MaterialCategoryService;
import com.diluxue.diplus.boot.module.business.order.dao.ProductionMilestoneDao;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.dao.PartnerArchiveDao;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import com.diluxue.diplus.boot.module.business.process.group.dao.ProcessGroupDao;
import com.diluxue.diplus.boot.module.business.process.group.domain.entity.ProcessGroupEntity;
import com.diluxue.diplus.boot.module.business.process.operation.dao.ProcessOperationDao;
import com.diluxue.diplus.boot.module.business.process.operation.domain.entity.ProcessOperationEntity;
import com.diluxue.diplus.boot.module.business.process.outsource.dao.ProcessOutsourceDao;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.entity.ProcessOutsourceEntity;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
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
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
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
 * 排产档案生产节点业务服务实现。
 *
 * <p>负责生产节点的数据范围隔离、53 种数据来源取数规则与来源切换清除权核验、按固定表序加锁校验来源、
 * 多选关联表 {@code aps_node_ref} 差异维护、相邻调序撞号最小连续段重排、跨表与订单删前及改型拦截、
 * 动态字段联动及全量受控导出。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ApsNodeServiceImpl extends ServiceImpl<ApsNodeDao, ApsNodeEntity> implements ApsNodeService {

    /** 统一日志归属业务名称。 */
    private static final String BIZ_NAME = "排产档案-生产节点";

    /** 加工厂资源标识与查询权限码。 */
    private static final String RESOURCE_PARTNER_FACTORY = "partnerFactory";
    private static final String PERM_PARTNER_FACTORY_QUERY = "partner:factory:query";

    /** 物料分类资源标识与查询权限码。 */
    private static final String RESOURCE_MATERIAL_CATEGORY = "materialCategory";
    private static final String PERM_MATERIAL_CATEGORY_QUERY = "material:category:query";

    /** 归属面料类别的物料类型字典值集合（面料与纱线归面料，其余归辅料）。 */
    private static final Set<String> FABRIC_KIND_DICT_VALUES = Set.of("面料", "纱线");

    /** 停用态历史关联展示后缀。 */
    private static final String DISABLED_SUFFIX = "（已停用）";

    /** 导出多值中文分隔符。 */
    private static final String JOIN_SEPARATOR = "、";

    /** 导出布尔值文字：是。 */
    private static final String TEXT_YES = "是";

    /** 导出布尔值文字：否。 */
    private static final String TEXT_NO = "否";

    /** 表头筛选无合法命中项时的必然无命中哨兵值。 */
    private static final String HEADER_NO_MATCH = "__NO_MATCH__";

    /** 表头订单类型匹配通用（NULL）时的哨兵值。 */
    private static final String HEADER_NULL_TOKEN = "__NULL__";

    /** 通用字段标识常量。 */
    private static final String FIELD_NAME = "name";
    private static final String FIELD_CODE = "code";
    private static final String FIELD_SORT_ORDER = "sortOrder";
    private static final String FIELD_DATE_TYPE = "dateType";
    private static final String FIELD_DATE_SOURCE = "dateSource";
    private static final String FIELD_MAIN_MATERIAL_FLAG = "mainMaterialFlag";
    private static final String FIELD_CLOSE_NEED_QTY_FLAG = "closeNeedQtyFlag";
    private static final String FIELD_PROCESS_GROUP_TYPE = "processGroupType";
    private static final String FIELD_PROCESS_GROUP_ID = "processGroupId";
    private static final String FIELD_SEND_TYPE = "sendType";
    private static final String FIELD_EXTERNAL_PROCESS_ID = "externalProcessId";
    private static final String FIELD_EXTERNAL_PROCESS_IDS = "externalProcessIds";
    private static final String FIELD_PROCESS_ID = "processId";
    private static final String FIELD_PROCESS_MATCH_TYPE = "processMatchType";
    private static final String FIELD_ONLINE_FLAG = "onlineFlag";
    private static final String FIELD_SEND_FACTORY_IDS = "sendFactoryIds";
    private static final String FIELD_RECEIVE_FACTORY_IDS = "receiveFactoryIds";
    private static final String FIELD_BELONG_FACTORY_IDS = "belongFactoryIds";
    private static final String FIELD_MATERIAL_CATEGORY_IDS = "materialCategoryIds";
    private static final String FIELD_REPORT_NODE_CODE = "reportNodeCode";
    private static final String FIELD_QTY_SOURCE = "qtySource";
    private static final String FIELD_ACTUAL_RATE_TYPE = "actualRateType";
    private static final String FIELD_HANDOVER_QTY_TYPE = "handoverQtyType";

    private final FieldAccess fieldAccess;
    private final DataScopeOperations dataScopeOperations;
    private final DataScopeResolver dataScopeResolver;
    private final PageDesignService pageDesignService;
    private final SnowflakeIdGenerator snowflakeIdGenerator;
    private final UserService userService;
    private final AuditEventPublisher auditEventPublisher;
    private final ProductionMilestoneDao productionMilestoneDao;
    private final ProcessGroupDao processGroupDao;
    private final ProcessOperationDao processOperationDao;
    private final ProcessOutsourceDao processOutsourceDao;
    private final PartnerArchiveDao partnerArchiveDao;
    private final MaterialCategoryDao materialCategoryDao;
    private final MaterialCategoryService materialCategoryService;
    private final DictDao dictDao;
    private final DictDataDao dictDataDao;

    /**
     * 分页查询生产节点列表（同源过滤排序、数据范围隔离、动态字段与授权关联名称批量回显）。
     *
     * <p>执行流程：步骤一 -> 规整查询参数并校验页码与表头白名单 ->
     * 步骤二 -> 解析数据范围与动态筛选条件并执行分页 SQL ->
     * 步骤三 -> 批量补齐多选关联、授权来源名称、动态字段与审计人姓名后返回。</p>
     *
     * @param query 分页与筛选参数
     * @return 生产节点分页视图结果
     */
    @Override
    public PageResult<ApsNodeVO> queryPage(ApsNodeQueryDTO query) {
        // 规整输入并防御非法分页边界
        ApsNodeQueryDTO raw = query == null ? new ApsNodeQueryDTO() : query;
        if (raw.getPageNum() == null || raw.getPageNum() < 1 || raw.getPageSize() == null || raw.getPageSize() < 1) {
            throw businessError(UserErrorCode.PARAM_ERROR, "页码和每页条数必须为正整数", "分页查询", "page");
        }
        log.info("{} - 分页查询开始, pageNum: {}", BIZ_NAME, raw.getPageNum());
        // 校验表头过滤与排序白名单并转换可读筛选值
        ApsNodeQueryDTO safeQuery = prepareSafeQuery(raw);
        Page<ApsNodeVO> page = PageUtil.convert2PageQuery(safeQuery);
        // 解析已授权的动态字段筛选条件与当前用户读范围
        safeQuery.prepareFilters(pageDesignService, ApsNodeEntity.RESOURCE, raw.getExtensionFilter());
        ResolvedDataScope scope = dataScopeResolver.read(DataScopeTypeEnum.APS_NODE);
        // 执行同源分页查询（计数与当前页共享相同范围及动态条件）
        List<ApsNodeVO> rows = super.baseMapper.queryPage(page, safeQuery, scope);
        if (!rows.isEmpty()) {
            // 批量装配多选关联与跨资源来源名称，避免 N+1 查询
            enrichVos(rows);
            // 批量回填已授权动态字段值
            pageDesignService.fill(ApsNodeEntity.RESOURCE, rows);
            // 批量装配创建人/更新人姓名（列表隐藏人员 ID）
            userService.fillAuditNames(rows, ApsNodeEntity.RESOURCE, false);
        }
        return PageUtil.convert2PageResult(page, rows);
    }

    /**
     * 查询单条生产节点详情。
     *
     * <p>执行流程：步骤一 -> 校验主键正数并复核当前会话 ->
     * 步骤二 -> 按数据范围读取有效生产节点，越界与不存在统一返回 DATA_NOT_EXIST ->
     * 步骤三 -> 映射为视图并批量补齐多选关联、来源回显名称、动态字段与详情审计人姓名返回。</p>
     *
     * @param id 生产节点主键 ID
     * @return 生产节点详情视图对象
     */
    @Override
    public ApsNodeVO queryDetail(Long id) {
        if (id == null || id <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "生产节点 ID 不合法", "查询详情", String.valueOf(id));
        }
        log.info("{} - 查询详情, nodeId: {}", BIZ_NAME, id);
        // 读取详情前复核当前登录会话有效性
        RequestUtil.verifyCurrentSession();
        // 按数据范围查询未删除生产节点，越界记录与不存在返回同一错误
        ApsNodeEntity entity = dataScopeOperations.read(
                super.lambdaQuery().eq(ApsNodeEntity::getId, id),
                DataScopeTypeEnum.APS_NODE,
                ApsNodeEntity::getDepartmentId
        ).one();
        if (entity == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "生产节点不存在或无权访问", "查询详情", String.valueOf(id));
        }
        // 复制基础属性并按权限补齐多选关联、来源回显、动态字段及审计信息
        ApsNodeVO vo = BeanUtil.copy(entity, ApsNodeVO.class);
        enrichVos(List.of(vo));
        pageDesignService.fill(ApsNodeEntity.RESOURCE, List.of(vo));
        userService.fillAuditNames(List.of(vo), ApsNodeEntity.RESOURCE, true);
        return vo;
    }

    /**
     * 查询生产节点下拉候选选项（按数据范围、适用订单类型、排除类型 7 及名称查看权裁剪）。
     *
     * <p>执行流程：步骤一 -> 复用 toWrapper 组装候选条件与默认排序 ->
     * 步骤二 -> 附加 APS_NODE 数据范围并仅投影 id、name 字段 ->
     * 步骤三 -> 按 apsNode.name 查看权生成防泄露 SelectOptionVO 列表返回。</p>
     *
     * @param query 候选查询条件
     * @return 下拉选项列表
     */
    @Override
    public List<SelectOptionVO> queryOptions(ApsNodeQueryDTO query) {
        ApsNodeQueryDTO safe = new ApsNodeQueryDTO();
        boolean canViewName = fieldAccess.canView(ApsNodeEntity.RESOURCE, FIELD_NAME);
        if (query != null) {
            safe.setName(canViewName ? query.getName() : null);
            safe.setOrderType(fieldAccess.canView(ApsNodeEntity.RESOURCE, "orderType") ? query.getOrderType() : null);
            safe.setApplicableOrderType(query.getApplicableOrderType());
            safe.setExcludeSubProcess(query.getExcludeSubProcess());
        }
        log.info("{} - 查询候选选项, applicableOrderType: {}", BIZ_NAME, safe.getApplicableOrderType());
        // 复用 DTO 的单表查询条件与默认展示序，并收敛投影列
        LambdaQueryWrapper<ApsNodeEntity> wrapper = safe.toWrapper()
                .select(ApsNodeEntity::getId, ApsNodeEntity::getName);
        // 显式注入生产节点数据范围
        List<ApsNodeEntity> rows = super.list(dataScopeOperations.query(
                wrapper, DataScopeTypeEnum.APS_NODE, ApsNodeEntity::getDepartmentId));
        // 仅在具备名称查看权时返回节点名称，无权时留空不泄露受限文本
        List<SelectOptionVO> options = new ArrayList<>(rows.size());
        for (ApsNodeEntity row : rows) {
            options.add(new SelectOptionVO(row.getId(), canViewName ? StringUtils.defaultString(row.getName()) : ""));
        }
        return options;
    }

    /**
     * 供加工厂、生产流程及生产订单按主键集合与适用订单类型查询当前范围内的有效节点引用。
     *
     * <p>执行流程：步骤一 -> 空集合直接返回空列表，去重保留正数主键 ->
     * 步骤二 -> 按 APS_NODE 数据范围及可选适用订单类型查询未删除节点 ->
     * 步骤三 -> 按原始传入主键顺序组装受控视图列表返回。</p>
     *
     * @param ids       生产节点主键集合
     * @param orderType 可选适用订单类型（非空时匹配通用或同类型）
     * @return 当前范围内匹配的生产节点视图列表
     */
    @Override
    public List<ApsNodeVO> queryReferences(List<Long> ids, Integer orderType) {
        List<Long> uniqueIds = deduplicateIds(ids);
        if (uniqueIds.isEmpty()) {
            return List.of();
        }
        log.info("{} - 查询节点引用, count: {}", BIZ_NAME, uniqueIds.size());
        LambdaQueryWrapper<ApsNodeEntity> wrapper = Wrappers.lambdaQuery(ApsNodeEntity.class)
                .in(ApsNodeEntity::getId, uniqueIds);
        if (orderType != null) {
            wrapper.and(group -> group.isNull(ApsNodeEntity::getOrderType)
                    .or()
                    .eq(ApsNodeEntity::getOrderType, orderType));
        }
        // 严格限定在当前用户可见的数据范围内，不透出越界节点
        List<ApsNodeEntity> rows = super.list(dataScopeOperations.query(
                wrapper, DataScopeTypeEnum.APS_NODE, ApsNodeEntity::getDepartmentId));
        Map<Long, ApsNodeVO> byId = new HashMap<>(rows.size());
        for (ApsNodeEntity row : rows) {
            byId.put(row.getId(), BeanUtil.copy(row, ApsNodeVO.class));
        }
        List<ApsNodeVO> ordered = new ArrayList<>(rows.size());
        for (Long id : uniqueIds) {
            ApsNodeVO vo = byId.get(id);
            if (vo != null) {
                ordered.add(vo);
            }
        }
        return ordered;
    }

    /**
     * 新建生产节点（事务内按固定表序锁检来源、校验 53 种来源规则、保存主表与多选关联及动态字段）。
     *
     * <p>执行流程：步骤一 -> 校验页面设计版本、建档部门范围、名称非空及数值边界 ->
     * 步骤二 -> 构造默认取值并执行 53 种来源适用性与互斥规则校验 ->
     * 步骤三 -> 按固定表序加锁校验所涉全部来源档案（新增仅允许启用态）与名称唯一性 ->
     * 步骤四 -> 校验公司附加必填规则、复核会话、落库主表与 aps_node_ref 及动态字段并返回主键。</p>
     *
     * @param input 经过字段权限过滤的新增请求参数
     * @return 新建生产节点雪花主键 ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(
            businessType = DataChangeLogBusinessTypeEnum.APS_NODE_VALUE,
            action = DataChangeLogActionEnum.INSERT,
            targetDataId = "#result",
            operation = "新建生产节点"
    )
    public Long create(ApsNodeAddDTO input) {
        // 核验客户端草稿页面设计发布版本，防止按过期布局提交动态字段
        if (input.getDesignRevision() != null) {
            pageDesignService.verifyRevision(ApsNodeEntity.RESOURCE, input.getDesignRevision());
        }
        // 解析写数据范围并确定不可伪造的建档部门归属
        ResolvedDataScope scope = dataScopeResolver.resolve(DataScopeTypeEnum.APS_NODE);
        Long departmentId = creationDepartment(scope);

        // 规范化文本字段（名称去首尾空白后不能为空）
        String name = StringUtils.stripToNull(input.getName());
        if (name == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "节点名称不能为空", "新建生产节点", "blank");
        }
        log.info("{} - 新建生产节点开始, name: {}", BIZ_NAME, name);

        ApsNodeEntity.SourceType source = resolveSourceType(input.getSourceType(), "新建生产节点");
        ApsNodeEntity entity = buildNewEntity(input, name, source, departmentId);

        // 归一化多选关联集合（去重保序）
        List<Long> sendFactoryIds = deduplicateIds(input.getSendFactoryIds());
        List<Long> receiveFactoryIds = deduplicateIds(input.getReceiveFactoryIds());
        List<Long> belongFactoryIds = deduplicateIds(input.getBelongFactoryIds());
        List<Long> materialCategoryIds = deduplicateIds(input.getMaterialCategoryIds());
        List<Long> externalProcessIds = deduplicateIds(input.getExternalProcessIds());

        // 校验数值精度与 53 种来源下所有字段的合法组合及互斥关系
        validateRatesAndSourceRules(entity, source, sendFactoryIds, receiveFactoryIds,
                materialCategoryIds, externalProcessIds, "新建生产节点");

        // 按固定表序加锁校验全部引用的来源档案（新建引用一律要求存在且启用）
        lockAndValidateAllSources(
                source, entity,
                sendFactoryIds, receiveFactoryIds, belongFactoryIds, materialCategoryIds, externalProcessIds,
                null, null, null, null,
                Set.of(), Set.of(), Set.of(), Set.of(), Set.of(),
                "新建生产节点"
        );

        // 校验公司内未删除节点名称全局唯一（并发冲突另由数据库唯一索引 uk_name 兜底）
        assertUniqueName(name, null, "新建生产节点");

        // 序号留空时排到当前档案末尾
        if (entity.getSortOrder() == null) {
            Integer maxSort = super.baseMapper.selectMaxSortOrder();
            entity.setSortOrder((maxSort == null ? 0 : maxSort) + 1);
        }

        // 校验公司对主字段追加的必填与值范围规则
        pageDesignService.validateRequired(ApsNodeEntity.RESOURCE, entity, null);

        // 落库前最后一次复核会话有效性
        RequestUtil.verifyCurrentSession();
        try {
            boolean saved = super.save(entity);
            if (!saved) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "保存生产节点失败，请重试", "新建生产节点", name);
            }
        } catch (DuplicateKeyException duplicate) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "节点名称已存在", "新建生产节点", name);
        }

        // 批量写入本次新建的全部多选取数关联行
        Long nodeId = entity.getId();
        replaceRefs(nodeId, ApsNodeEntity.RefType.SEND_FACTORY.getValue(), List.of(), sendFactoryIds);
        replaceRefs(nodeId, ApsNodeEntity.RefType.RECEIVE_FACTORY.getValue(), List.of(), receiveFactoryIds);
        replaceRefs(nodeId, ApsNodeEntity.RefType.BELONG_FACTORY.getValue(), List.of(), belongFactoryIds);
        if (source != null && source.materialCategoryMode() == ApsNodeEntity.MaterialCategoryMode.FABRIC) {
            replaceRefs(nodeId, ApsNodeEntity.RefType.FABRIC_CATEGORY.getValue(), List.of(), materialCategoryIds);
        } else if (source != null && source.materialCategoryMode() == ApsNodeEntity.MaterialCategoryMode.ACCESSORY) {
            replaceRefs(nodeId, ApsNodeEntity.RefType.ACCESSORY_CATEGORY.getValue(), List.of(), materialCategoryIds);
        }
        replaceRefs(nodeId, ApsNodeEntity.RefType.ROUTE_EXTERNAL_PROCESS.getValue(), List.of(), externalProcessIds);

        // 同事务校验并保存动态字段（新建即便未传 extensions 也校验有填写权的必填动态项）
        pageDesignService.save(ApsNodeEntity.RESOURCE, nodeId, input.getExtensions(), true);
        log.info("{} - 新建生产节点成功, nodeId: {}", BIZ_NAME, nodeId);
        return nodeId;
    }

    /**
     * 编辑生产节点（固定表序加锁、权限差异合并、来源切换清除权校验、改型改适用范围引用兼容及乐观锁更新）。
     *
     * <p>执行流程：步骤一 -> 校验页面设计版本、解析写数据范围并按固定表序预锁提交的新来源 ->
     * 步骤二 -> 锁定目标节点并核验数据范围与版本号，读取原多选关联并经 fieldAccess.merge 合并 ->
     * 步骤三 -> 来源变更时计算待清除项并逐项校验修改权，清除不再适用旧值后执行全量来源与数值规则校验 ->
     * 步骤四 -> 核验节点类型/适用订单类型变更不破坏流程、周期与生产订单引用，校验变更来源与名称唯一性 ->
     * 步骤五 -> 仅更新变化列、同步 aps_node_ref 差集并保存动态字段（无变化不推版本）。</p>
     *
     * @param input 经过字段权限过滤的编辑请求参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(
            businessType = DataChangeLogBusinessTypeEnum.APS_NODE_VALUE,
            action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#args[0].id",
            operation = "编辑生产节点"
    )
    public void update(ApsNodeUpdateDTO input) {
        Long nodeId = input.getId();
        log.info("{} - 编辑生产节点开始, nodeId: {}", BIZ_NAME, nodeId);
        if (input.getDesignRevision() != null) {
            pageDesignService.verifyRevision(ApsNodeEntity.RESOURCE, input.getDesignRevision());
        }
        // 解析写操作数据范围（严禁复用只读 read 范围）
        ResolvedDataScope scope = dataScopeResolver.resolve(DataScopeTypeEnum.APS_NODE);

        // 遵循“先来源表、后 aps_node 主表”全局单向锁序，先预锁本次请求中有权提交的新来源行
        prelockSubmittedSources(input);

        // 锁定目标节点并校验存在性、数据范围与乐观锁版本号
        List<ApsNodeEntity> locked = super.baseMapper.lockNodes(List.of(nodeId));
        if (locked == null || locked.isEmpty()) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "生产节点不存在或无权访问", "编辑生产节点", String.valueOf(nodeId));
        }
        ApsNodeEntity current = locked.get(0);
        if (!isWithinScope(current, scope)) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "生产节点不存在或无权访问", "编辑生产节点", String.valueOf(nodeId));
        }
        if (!Objects.equals(current.getVersion(), input.getVersion())) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "生产节点数据已变更，请刷新后重试",
                    "编辑生产节点", String.valueOf(nodeId));
        }

        // 读取当前节点有效多选关联，构建未脱敏原值更新 DTO 并与绑定输入合并
        Map<Integer, List<Long>> currentRefMap = loadRefMap(List.of(nodeId)).getOrDefault(nodeId, Map.of());
        List<Long> oldSendFactories = currentRefMap.getOrDefault(ApsNodeEntity.RefType.SEND_FACTORY.getValue(), List.of());
        List<Long> oldReceiveFactories = currentRefMap.getOrDefault(ApsNodeEntity.RefType.RECEIVE_FACTORY.getValue(), List.of());
        List<Long> oldBelongFactories = currentRefMap.getOrDefault(ApsNodeEntity.RefType.BELONG_FACTORY.getValue(), List.of());
        List<Long> oldFabricCategories = currentRefMap.getOrDefault(ApsNodeEntity.RefType.FABRIC_CATEGORY.getValue(), List.of());
        List<Long> oldAccessoryCategories = currentRefMap.getOrDefault(ApsNodeEntity.RefType.ACCESSORY_CATEGORY.getValue(), List.of());
        List<Long> oldMaterialCategories = !oldFabricCategories.isEmpty() ? oldFabricCategories : oldAccessoryCategories;
        List<Long> oldExternalProcesses = currentRefMap.getOrDefault(ApsNodeEntity.RefType.ROUTE_EXTERNAL_PROCESS.getValue(), List.of());

        ApsNodeUpdateDTO original = buildOriginalUpdateDto(current, oldSendFactories, oldReceiveFactories,
                oldBelongFactories, oldMaterialCategories, oldExternalProcesses);
        ApsNodeUpdateDTO merged = fieldAccess.merge(original, input);

        // 规范化文本与来源变更时的自动清除处理（缺清除权直接拒绝 30005）
        ApsNodeEntity.SourceType oldSource = resolveSourceType(current.getSourceType(), "编辑生产节点");
        ApsNodeEntity.SourceType nextSource = resolveSourceType(merged.getSourceType(), "编辑生产节点");
        applySourceSwitchClearance(oldSource, nextSource, original, input, merged);

        String nextName = StringUtils.stripToNull(merged.getName());
        if (nextName == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "节点名称不能为空", "编辑生产节点", String.valueOf(nodeId));
        }

        // 构造合并后的目标节点实体与目标关联集合
        ApsNodeEntity nextEntity = buildMergedEntity(current, merged, nextName);
        List<Long> nextSendFactories = deduplicateIds(merged.getSendFactoryIds());
        List<Long> nextReceiveFactories = deduplicateIds(merged.getReceiveFactoryIds());
        List<Long> nextBelongFactories = deduplicateIds(merged.getBelongFactoryIds());
        List<Long> nextMaterialCategories = deduplicateIds(merged.getMaterialCategoryIds());
        List<Long> nextExternalProcesses = deduplicateIds(merged.getExternalProcessIds());

        // 执行全量数值与 53 种来源规则及互斥校验
        validateRatesAndSourceRules(nextEntity, nextSource, nextSendFactories, nextReceiveFactories,
                nextMaterialCategories, nextExternalProcesses, "编辑生产节点");

        // 节点类型或适用订单类型变更时，核实流程、子流程、周期与生产订单的兼容性
        assertNodeTypeAndOrderTypeChangeCompatible(current, nextEntity);

        // 校验全部来源引用有效性（仅在旧来源与新来源保持同口径适用时才视作历史保留项，跨模式切来源回传原 ID 强制重检启用态与兼容性）
        boolean sameProduceRecord = oldSource != null && nextSource != null
                && oldSource.supportsProduceRecordExtra() && nextSource.supportsProduceRecordExtra();
        boolean sameProcessSupport = oldSource != null && nextSource != null
                && oldSource.supportsProcess() && nextSource.supportsProcess();
        boolean sameSingleExternalMode = oldSource != null && nextSource != null
                && oldSource.externalProcessMode() == nextSource.externalProcessMode()
                && nextSource.supportsSingleExternalProcess();
        boolean sameMultiExternalMode = oldSource != null && nextSource != null
                && oldSource.supportsMultiExternalProcess() && nextSource.supportsMultiExternalProcess();
        boolean sameHandoverSupport = oldSource != null && nextSource != null
                && oldSource.supportsHandoverExtra() && nextSource.supportsHandoverExtra();
        boolean sameMaterialCategoryMode = oldSource != null && nextSource != null
                && oldSource.materialCategoryMode() == nextSource.materialCategoryMode()
                && nextSource.materialCategoryMode() != ApsNodeEntity.MaterialCategoryMode.NONE;
        boolean sameReportMode = oldSource != null && oldSource == nextSource
                && nextSource.reportNodeMode() != ApsNodeEntity.ReportNodeMode.NONE;

        lockAndValidateAllSources(
                nextSource, nextEntity,
                nextSendFactories, nextReceiveFactories, nextBelongFactories, nextMaterialCategories, nextExternalProcesses,
                sameProduceRecord ? current.getProcessGroupId() : null,
                sameProcessSupport ? current.getProcessId() : null,
                sameSingleExternalMode ? current.getExternalProcessId() : null,
                sameReportMode ? current.getReportNodeCode() : null,
                sameHandoverSupport ? new HashSet<>(oldSendFactories) : Set.of(),
                sameHandoverSupport ? new HashSet<>(oldReceiveFactories) : Set.of(),
                new HashSet<>(oldBelongFactories),
                sameMaterialCategoryMode ? new HashSet<>(oldMaterialCategories) : Set.of(),
                sameMultiExternalMode ? new HashSet<>(oldExternalProcesses) : Set.of(),
                "编辑生产节点"
        );

        // 名称变更时查重
        if (!Objects.equals(current.getName(), nextName)) {
            assertUniqueName(nextName, nodeId, "编辑生产节点");
        }

        // 校验公司附加主字段必填与数值规则
        pageDesignService.validateRequired(ApsNodeEntity.RESOURCE, nextEntity, current);

        // 构造主表差异更新条件（支持可空列显式置 NULL）
        LambdaUpdateWrapper<ApsNodeEntity> wrapper = buildDiffUpdateWrapper(current, nextEntity);
        boolean mainChanged = StringUtils.isNotBlank(wrapper.getSqlSet());

        // 计算 5 类多选关联差集是否变化（面料与辅料分类按 ref_type 4/5 分别比较）
        List<Long> nextFabricCategories = nextSource != null
                && nextSource.materialCategoryMode() == ApsNodeEntity.MaterialCategoryMode.FABRIC
                ? nextMaterialCategories : List.of();
        List<Long> nextAccessoryCategories = nextSource != null
                && nextSource.materialCategoryMode() == ApsNodeEntity.MaterialCategoryMode.ACCESSORY
                ? nextMaterialCategories : List.of();
        boolean refsChanged = !Objects.equals(oldSendFactories, nextSendFactories)
                || !Objects.equals(oldReceiveFactories, nextReceiveFactories)
                || !Objects.equals(oldBelongFactories, nextBelongFactories)
                || !Objects.equals(oldFabricCategories, nextFabricCategories)
                || !Objects.equals(oldAccessoryCategories, nextAccessoryCategories)
                || !Objects.equals(oldExternalProcesses, nextExternalProcesses);

        // 共享本次锁定的主记录与版本，动态字段变化也须推进主版本号
        boolean extensionsChanged = input.getExtensions() != null
                && pageDesignService.save(ApsNodeEntity.RESOURCE, nodeId, input.getExtensions(), false);
        if (!mainChanged && !refsChanged && !extensionsChanged) {
            return;
        }

        // 仅关联或动态值变化时显式设置一列原值确保触发主表 @Version 递增与更新时间刷新
        if (!mainChanged) {
            wrapper.set(ApsNodeEntity::getRemark, current.getRemark());
        }
        ApsNodeEntity patch = new ApsNodeEntity();
        patch.setVersion(current.getVersion());

        RequestUtil.verifyCurrentSession();
        try {
            boolean updated = super.update(patch, dataScopeOperations.update(
                    wrapper, DataScopeTypeEnum.APS_NODE, ApsNodeEntity::getDepartmentId));
            if (!updated) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "生产节点数据已变更，请刷新后重试",
                        "编辑生产节点", String.valueOf(nodeId));
            }
        } catch (DuplicateKeyException duplicate) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "节点名称已存在", "编辑生产节点", nextName);
        }

        // 按用途与来源 ID 差集同步多选关联表 aps_node_ref
        if (refsChanged) {
            replaceRefs(nodeId, ApsNodeEntity.RefType.SEND_FACTORY.getValue(), oldSendFactories, nextSendFactories);
            replaceRefs(nodeId, ApsNodeEntity.RefType.RECEIVE_FACTORY.getValue(), oldReceiveFactories, nextReceiveFactories);
            replaceRefs(nodeId, ApsNodeEntity.RefType.BELONG_FACTORY.getValue(), oldBelongFactories, nextBelongFactories);
            replaceRefs(nodeId, ApsNodeEntity.RefType.FABRIC_CATEGORY.getValue(), oldFabricCategories, nextFabricCategories);
            replaceRefs(nodeId, ApsNodeEntity.RefType.ACCESSORY_CATEGORY.getValue(), oldAccessoryCategories, nextAccessoryCategories);
            replaceRefs(nodeId, ApsNodeEntity.RefType.ROUTE_EXTERNAL_PROCESS.getValue(), oldExternalProcesses, nextExternalProcesses);
        }
        log.info("{} - 编辑生产节点成功, nodeId: {}", BIZ_NAME, nodeId);
    }

    /**
     * 批量逻辑删除生产节点（锁内全量校验范围、版本与跨表/订单引用，任一冲突整批拒绝）。
     *
     * <p>执行流程：步骤一 -> 校验批内主键无重复并按升序排列，解析写数据范围 ->
     * 步骤二 -> 按主键升序锁定全部目标节点，逐条校验存在、在范围内与版本号一致 ->
     * 步骤三 -> 不受数据范围限制地检查加工厂、流程、子流程及生产订单引用，命中仅提示存在关联 ->
     * 步骤四 -> 复核会话，同步软删 aps_node_ref 并带版本与范围条件软删主表，提交后发布删除审计。</p>
     *
     * @param input 批量删除定位与版本号配对列表
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(ApsNodeActionDTO input) {
        Map<Long, Integer> versionById = new LinkedHashMap<>();
        for (ApsNodeActionDTO.Item item : input.getItems()) {
            if (versionById.putIfAbsent(item.getId(), item.getVersion()) != null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "删除列表中存在重复生产节点",
                        "删除生产节点", String.valueOf(item.getId()));
            }
        }
        List<Long> sortedIds = versionById.keySet().stream().sorted().toList();
        log.info("{} - 批量删除生产节点开始, count: {}", BIZ_NAME, sortedIds.size());
        ResolvedDataScope scope = dataScopeResolver.resolve(DataScopeTypeEnum.APS_NODE);

        // 按主键升序加排他锁，消除多条并发删除死锁风险
        List<ApsNodeEntity> locked = super.baseMapper.lockNodes(sortedIds);
        if (locked == null || locked.size() != sortedIds.size()) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "存在已删除或无权访问的生产节点，请刷新后重试",
                    "删除生产节点", String.valueOf(sortedIds.size()));
        }
        Map<Long, ApsNodeEntity> byId = locked.stream()
                .collect(Collectors.toMap(ApsNodeEntity::getId, Function.identity()));

        // 全批前置校验数据范围、乐观锁版本号及全库跨表/订单引用
        for (Long id : sortedIds) {
            ApsNodeEntity row = byId.get(id);
            if (!isWithinScope(row, scope)) {
                throw businessError(UserErrorCode.DATA_NOT_EXIST, "存在已删除或无权访问的生产节点，请刷新后重试",
                        "删除生产节点", String.valueOf(id));
            }
            if (!Objects.equals(row.getVersion(), versionById.get(id))) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "生产节点数据已变更，请刷新后重试",
                        "删除生产节点", String.valueOf(id));
            }
            // 引用检查不受当前可见范围限制，统一返回脱敏关联提示避免泄露越界记录
            if (super.baseMapper.referenced(id) || productionMilestoneDao.referencesNode(id)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "生产节点存在关联，请先处理关联后再删除",
                        "删除生产节点", String.valueOf(id));
            }
        }

        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        // 同步软删被删节点的多选条件关联行
        super.baseMapper.softDeleteAllRefsByNodeIds(sortedIds, operatorId, now);
        for (Long id : sortedIds) {
            ApsNodeEntity row = byId.get(id);
            int affected = super.baseMapper.softDeleteByIdAndVersion(id, row.getVersion(), operatorId, now, scope);
            if (affected != 1) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "生产节点数据已变更，请刷新后重试",
                        "删除生产节点", String.valueOf(id));
            }
            publishAuditEventAfterCommit(id, DataChangeLogActionEnum.DELETE, "删除生产节点", List.of());
        }
        log.info("{} - 批量删除生产节点成功, count: {}", BIZ_NAME, sortedIds.size());
    }

    /**
     * 按完整筛选与排序条件跨页全量查询导出数据（上限 10,000 行）。
     *
     * <p>执行流程：步骤一 -> 规整参数并校验表头筛选与排序查看权 ->
     * 步骤二 -> 多查 1 行（10,001）判界，空集或超限抛出业务异常 ->
     * 步骤三 -> 批量补齐关联名称与审计人姓名，转换为可读中文导出行返回。</p>
     *
     * @param query 筛选与排序参数
     * @return 受控导出行列表
     */
    @Override
    public List<ApsNodeExcelVO> queryExport(ApsNodeQueryDTO query) {
        ApsNodeQueryDTO raw = query == null ? new ApsNodeQueryDTO() : query;
        log.info("{} - 导出生产节点开始, name: {}", BIZ_NAME, StringUtils.defaultString(raw.getName()));
        ApsNodeQueryDTO safeQuery = prepareSafeQuery(raw);
        PageUtil.validateHeaders(safeQuery);
        safeQuery.prepareFilters(pageDesignService, ApsNodeEntity.RESOURCE, raw.getExtensionFilter());
        ResolvedDataScope scope = dataScopeResolver.read(DataScopeTypeEnum.APS_NODE);

        List<ApsNodeVO> rows = super.baseMapper.queryExportList(safeQuery, scope, ApsNodeEntity.MAX_EXPORT_ROWS + 1);
        if (rows == null || rows.isEmpty()) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "当前筛选条件下没有可导出的生产节点数据", "导出生产节点", "0");
        }
        if (rows.size() > ApsNodeEntity.MAX_EXPORT_ROWS) {
            throw businessError(UserErrorCode.PARAM_ERROR,
                    "导出数据超过上限 " + ApsNodeEntity.MAX_EXPORT_ROWS + " 行，请缩小筛选范围后重试",
                    "导出生产节点", String.valueOf(rows.size()));
        }
        // 批量装配关联来源名称与审计人姓名（导出不输出人员主键）
        enrichVos(rows);
        userService.fillAuditNames(rows, ApsNodeEntity.RESOURCE, false);
        List<ApsNodeExcelVO> result = new ArrayList<>(rows.size());
        for (ApsNodeVO row : rows) {
            result.add(toExcelVo(row));
        }
        return result;
    }

    /**
     * 相邻上下移调整生产节点序号（锁全序核对真实相邻行、版本及全段写权，撞号按最短受影响段顺延）。
     *
     * <p>执行流程：步骤一 -> 校验 sortOrder 修改权、方向及默认未筛选视图前提 ->
     * 步骤二 -> 全序悲观锁读全公司有效节点，核对目标与真实相邻行 ID、版本与数据范围（禁止跳过隐藏行） ->
     * 步骤三 -> 逻辑换位并沿最小连续撞号段计算新序号，逐行核对受影响行全部落入当前用户数据范围 ->
     * 步骤四 -> 复核会话，按版本与数据范围原子更新变动行并注册提交后审计事件。</p>
     *
     * @param input 相邻调序参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void moveOrder(ApsNodeActionDTO input) {
        // 专用调序入口必须校验 sortOrder 字段修改权
        fieldAccess.requireEdit(ApsNodeEntity.RESOURCE, FIELD_SORT_ORDER);
        String direction = StringUtils.trimToEmpty(input.getDirection());
        boolean moveUp = ApsNodeEntity.DIRECTION_UP.equals(direction);
        boolean moveDown = ApsNodeEntity.DIRECTION_DOWN.equals(direction);
        if (!moveUp && !moveDown) {
            throw businessError(UserErrorCode.PARAM_ERROR, "移动方向仅支持 UP 或 DOWN", "调整节点排序", direction);
        }
        if (input.getQuery() != null && hasCustomSortOrFilter(input.getQuery())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "仅在默认排序且未筛选状态下支持上下移", "调整节点排序", direction);
        }

        log.info("{} - 调整生产节点排序开始, nodeId: {}", BIZ_NAME, input.getId());
        ResolvedDataScope scope = dataScopeResolver.resolve(DataScopeTypeEnum.APS_NODE);
        // 锁定全公司全序，防止因部分记录不可见而越过隐藏行换位
        List<ApsNodeEntity> ordered = super.baseMapper.selectAllForOrderMove();
        int currentIndex = -1;
        for (int i = 0; i < ordered.size(); i++) {
            if (Objects.equals(ordered.get(i).getId(), input.getId())) {
                currentIndex = i;
                break;
            }
        }
        if (currentIndex < 0 || !isWithinScope(ordered.get(currentIndex), scope)) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "生产节点不存在或无权操作",
                    "调整节点排序", String.valueOf(input.getId()));
        }
        ApsNodeEntity current = ordered.get(currentIndex);
        if (!Objects.equals(current.getVersion(), input.getVersion())) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "生产节点数据已变更，请刷新后重试",
                    "调整节点排序", String.valueOf(input.getId()));
        }

        // 计算真实相邻位置并核对边界、真实相邻 ID（禁跳隐藏行）、相邻版本及操作范围
        int first = moveUp ? currentIndex - 1 : currentIndex;
        if (first < 0 || first + 1 >= ordered.size()) {
            throw businessError(UserErrorCode.PARAM_ERROR, moveUp ? "已位于首位，无法上移" : "已位于末位，无法下移",
                    "调整节点排序", String.valueOf(input.getId()));
        }
        ApsNodeEntity adjacent = moveUp ? ordered.get(first) : ordered.get(first + 1);
        if (!Objects.equals(adjacent.getId(), input.getAdjacentId()) || !isWithinScope(adjacent, scope)) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "相邻顺序已变化或存在无权操作的相邻记录，请刷新后重试",
                    "调整节点排序", String.valueOf(input.getId()));
        }
        if (!Objects.equals(adjacent.getVersion(), input.getAdjacentVersion())) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "相邻生产节点数据已变更，请刷新后重试",
                    "调整节点排序", String.valueOf(adjacent.getId()));
        }

        // 逻辑交换双方位置并计算消除同号冲突所需的最小连续受影响段
        int low = ordered.get(first).getSortOrder() == null ? 0 : ordered.get(first).getSortOrder();
        int high = ordered.get(first + 1).getSortOrder() == null ? 0 : ordered.get(first + 1).getSortOrder();
        Collections.swap(ordered, first, first + 1);
        long previous = first == 0 ? -1L
                : (ordered.get(first - 1).getSortOrder() == null ? 0 : ordered.get(first - 1).getSortOrder());

        List<ApsNodeEntity> toUpdate = new ArrayList<>();
        Map<Long, Integer> nextSortMap = new LinkedHashMap<>();
        for (int i = first; i < ordered.size(); i++) {
            ApsNodeEntity item = ordered.get(i);
            int itemSort = item.getSortOrder() == null ? 0 : item.getSortOrder();
            if (i > first + 1 && itemSort > previous) {
                break;
            }
            long nextSort = Math.max(previous + 1, i == first ? low : high);
            if (nextSort > Integer.MAX_VALUE) {
                throw businessError(UserErrorCode.PARAM_ERROR, "序号已达上限，请先调小序号",
                        "调整节点排序", String.valueOf(item.getId()));
            }
            if (itemSort != (int) nextSort) {
                // 连带调整的任一行超出当前用户写范围时整笔拒绝，不发生部分调整
                if (!isWithinScope(item, scope)) {
                    throw businessError(UserErrorCode.NO_PERMISSION, "排序调整涉及无权操作的记录，本次调序已中止",
                            "调整节点排序", String.valueOf(input.getId()));
                }
                toUpdate.add(item);
                nextSortMap.put(item.getId(), (int) nextSort);
            }
            previous = nextSort;
        }

        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        String operation = moveUp ? "上移生产节点排序" : "下移生产节点排序";
        for (ApsNodeEntity item : toUpdate) {
            Integer nextSort = nextSortMap.get(item.getId());
            int affected = super.baseMapper.updateSortOrder(
                    item.getId(), nextSort, item.getVersion(), operatorId, now, scope);
            if (affected != 1) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "生产节点排序已变更，请刷新后重试",
                        "调整节点排序", String.valueOf(item.getId()));
            }
            List<AuditFieldChange> changes = List.of(AuditFieldChange.builder()
                    .field(FIELD_SORT_ORDER)
                    .label("序号")
                    .before(String.valueOf(item.getSortOrder()))
                    .after(String.valueOf(nextSort))
                    .build());
            publishAuditEventAfterCommit(item.getId(), DataChangeLogActionEnum.UPDATE, operation, changes);
        }
        log.info("{} - 调整生产节点排序成功, nodeId: {}", BIZ_NAME, input.getId());
    }

    /**
     * 构造新建生产节点持久化实体并填充通用与来源相关默认值。
     *
     * <p>执行流程：步骤一 -> 复制基本属性并规范化文本 ->
     * 步骤二 -> 为 dateType、finishPercentType、布尔标志及来源内默认值补齐缺省值 ->
     * 步骤三 -> 写入建档部门、初始版本号与逻辑删除状态返回。</p>
     *
     * @param input        新增请求参数
     * @param name         已去首尾空白的必填名称
     * @param source       解析后的数据来源枚举（可空）
     * @param departmentId 已校验的建档部门 ID
     * @return 待校验与持久化的节点实体
     */
    private ApsNodeEntity buildNewEntity(ApsNodeAddDTO input,
                                         String name,
                                         ApsNodeEntity.SourceType source,
                                         Long departmentId) {
        ApsNodeEntity entity = new ApsNodeEntity();
        entity.setName(name);
        entity.setShortName(StringUtils.stripToNull(input.getShortName()));
        entity.setExternalId(input.getExternalId());
        entity.setNodeType(input.getNodeType());
        entity.setOrderType(input.getOrderType());
        entity.setSortOrder(input.getSortOrder());
        entity.setRemark(StringUtils.stripToNull(input.getRemark()));
        entity.setSourceType(input.getSourceType());
        entity.setDateType(input.getDateType() == null ? ApsNodeEntity.DateType.LATEST.getValue() : input.getDateType());
        entity.setDateSource(input.getDateSource());
        entity.setTermType(input.getTermType());
        entity.setMaterialSource(input.getMaterialSource());
        // 主料范围在 11/12/13/14 来源下缺省为 0（全部），其他来源保持 null
        Integer mainMaterialFlag = input.getMainMaterialFlag();
        if (mainMaterialFlag == null && source != null && source.supportsMainMaterial()) {
            mainMaterialFlag = ApsNodeEntity.MainMaterialFlag.ALL.getValue();
        }
        entity.setMainMaterialFlag(mainMaterialFlag);
        // 结案取需求数在 11/12 来源下缺省为 0（否），其他来源保持 null
        Integer closeNeedQtyFlag = input.getCloseNeedQtyFlag();
        if (closeNeedQtyFlag == null && source != null && source.supportsCloseNeedQty()) {
            closeNeedQtyFlag = ApsNodeEntity.FLAG_NO;
        }
        entity.setCloseNeedQtyFlag(closeNeedQtyFlag);
        entity.setProcessGroupType(input.getProcessGroupType());
        entity.setProcessGroupId(input.getProcessGroupId());
        entity.setSendType(input.getSendType());
        entity.setExternalProcessId(input.getExternalProcessId());
        entity.setProcessId(input.getProcessId());
        // 生产工序匹配方式在 3/32 来源且未指定时缺省按编号（0）
        Integer processMatchType = input.getProcessMatchType();
        if (processMatchType == null && source != null && source.supportsProcess() && input.getProcessId() != null) {
            processMatchType = ApsNodeEntity.ProcessMatchType.BY_CODE.getValue();
        }
        entity.setProcessMatchType(processMatchType);
        entity.setOnlineFlag(defaultFlag(input.getOnlineFlag()));
        entity.setReportNodeCode(StringUtils.stripToNull(input.getReportNodeCode()));
        entity.setReachRate(input.getReachRate());
        entity.setFullCapacityRate(input.getFullCapacityRate());
        entity.setPreviousDayRate(input.getPreviousDayRate());
        entity.setFinishPercentType(input.getFinishPercentType() == null
                ? ApsNodeEntity.FinishPercentType.ORDER_QTY.getValue() : input.getFinishPercentType());
        // 数量来源在工艺路线（40）下缺省为 0（工艺正品数）
        Integer qtySource = input.getQtySource();
        if (qtySource == null && source != null && source.supportsQtySource()) {
            qtySource = ApsNodeEntity.QtySource.GOOD_QTY.getValue();
        }
        entity.setQtySource(qtySource);
        entity.setActualRateType(input.getActualRateType());
        entity.setHandoverQtyType(input.getHandoverQtyType());
        entity.setManualFinishFlag(defaultFlag(input.getManualFinishFlag()));
        entity.setOrderClosedFlag(defaultFlag(input.getOrderClosedFlag()));
        entity.setMergeFlag(defaultFlag(input.getMergeFlag()));
        entity.setByFinishQtyFlag(defaultFlag(input.getByFinishQtyFlag()));
        entity.setPreciseTimeFlag(defaultFlag(input.getPreciseTimeFlag()));
        entity.setReleaseStockType(input.getReleaseStockType());
        entity.setDepartmentId(departmentId);
        entity.setVersion(0);
        entity.setDeleted(DeletedEnum.NOT_DELETED.getValue());
        return entity;
    }

    /**
     * 来源变更时计算不再适用于新来源的旧条件字段，逐项核验修改权后清理未重新提交的失效值。
     *
     * <p>执行流程：步骤一 -> 来源未变化直接返回 ->
     * 步骤二 -> 逐项检查 19 个来源依赖字段在旧记录是否存在非空/非默认旧值且在新来源下不再适用（含 19↔20、面料↔辅料、外发分组切换） ->
     * 步骤三 -> 任一待清除字段缺少修改权时抛 NO_PERMISSION（30005）阻止越权清除 ->
     * 步骤四 -> 对客户端未在本次显式重新提交的待清除项自动置空或恢复默认值。</p>
     *
     * @param oldSource 旧数据来源枚举
     * @param nextSource 新数据来源枚举
     * @param original   锁后构造的数据库原值 DTO
     * @param input      原始编辑请求体（用于判定哪些字段被显式提交）
     * @param merged     权限合并后的编辑 DTO（原地清理失效值）
     */
    private void applySourceSwitchClearance(ApsNodeEntity.SourceType oldSource,
                                            ApsNodeEntity.SourceType nextSource,
                                            ApsNodeUpdateDTO original,
                                            ApsNodeUpdateDTO input,
                                            ApsNodeUpdateDTO merged) {
        if (oldSource == nextSource) {
            return;
        }
        // 1. dateType=6 仅限生产订单 23，切出 23 时若原值为 6 需重置为 2
        if (Objects.equals(original.getDateType(), ApsNodeEntity.DateType.DETAIL.getValue())
                && (nextSource == null || !nextSource.supportsDetailDateType())) {
            requireClearPermission(FIELD_DATE_TYPE);
            if (!isPropertySubmitted(input, FIELD_DATE_TYPE)) {
                merged.setDateType(ApsNodeEntity.DateType.LATEST.getValue());
            }
        }
        // 2. dateSource：原值不在新来源允许集合内时需清除
        if (original.getDateSource() != null
                && (nextSource == null || !nextSource.allowedDateSources().contains(original.getDateSource()))) {
            requireClearPermission(FIELD_DATE_SOURCE);
            if (!isPropertySubmitted(input, FIELD_DATE_SOURCE)) {
                merged.setDateSource(null);
            }
        }
        // 3. mainMaterialFlag：仅来源 11/12/13/14 适用
        if (original.getMainMaterialFlag() != null && (nextSource == null || !nextSource.supportsMainMaterial())) {
            requireClearPermission(FIELD_MAIN_MATERIAL_FLAG);
            if (!isPropertySubmitted(input, FIELD_MAIN_MATERIAL_FLAG)) {
                merged.setMainMaterialFlag(null);
            }
        }
        // 4. closeNeedQtyFlag：仅来源 11/12 适用
        if (original.getCloseNeedQtyFlag() != null && (nextSource == null || !nextSource.supportsCloseNeedQty())) {
            requireClearPermission(FIELD_CLOSE_NEED_QTY_FLAG);
            if (!isPropertySubmitted(input, FIELD_CLOSE_NEED_QTY_FLAG)) {
                merged.setCloseNeedQtyFlag(null);
            }
        }
        // 5. processGroupType / processGroupId / onlineFlag：仅来源 3 适用
        if (original.getProcessGroupType() != null && (nextSource == null || !nextSource.supportsProduceRecordExtra())) {
            requireClearPermission(FIELD_PROCESS_GROUP_TYPE);
            if (!isPropertySubmitted(input, FIELD_PROCESS_GROUP_TYPE)) {
                merged.setProcessGroupType(null);
            }
        }
        if (original.getProcessGroupId() != null && (nextSource == null || !nextSource.supportsProduceRecordExtra())) {
            requireClearPermission(FIELD_PROCESS_GROUP_ID);
            if (!isPropertySubmitted(input, FIELD_PROCESS_GROUP_ID)) {
                merged.setProcessGroupId(null);
            }
        }
        if (Objects.equals(original.getOnlineFlag(), ApsNodeEntity.FLAG_YES)
                && (nextSource == null || !nextSource.supportsProduceRecordExtra())) {
            requireClearPermission(FIELD_ONLINE_FLAG);
            if (!isPropertySubmitted(input, FIELD_ONLINE_FLAG)) {
                merged.setOnlineFlag(ApsNodeEntity.FLAG_NO);
            }
        }
        // 6. sendType / sendFactoryIds / receiveFactoryIds / handoverQtyType：仅来源 4 适用
        if (original.getSendType() != null && (nextSource == null || !nextSource.supportsHandoverExtra())) {
            requireClearPermission(FIELD_SEND_TYPE);
            if (!isPropertySubmitted(input, FIELD_SEND_TYPE)) {
                merged.setSendType(null);
            }
        }
        if (!deduplicateIds(original.getSendFactoryIds()).isEmpty()
                && (nextSource == null || !nextSource.supportsHandoverExtra())) {
            requireClearPermission(FIELD_SEND_FACTORY_IDS);
            if (!isPropertySubmitted(input, FIELD_SEND_FACTORY_IDS)) {
                merged.setSendFactoryIds(List.of());
            }
        }
        if (!deduplicateIds(original.getReceiveFactoryIds()).isEmpty()
                && (nextSource == null || !nextSource.supportsHandoverExtra())) {
            requireClearPermission(FIELD_RECEIVE_FACTORY_IDS);
            if (!isPropertySubmitted(input, FIELD_RECEIVE_FACTORY_IDS)) {
                merged.setReceiveFactoryIds(List.of());
            }
        }
        if (original.getHandoverQtyType() != null && (nextSource == null || !nextSource.supportsHandoverExtra())) {
            requireClearPermission(FIELD_HANDOVER_QTY_TYPE);
            if (!isPropertySubmitted(input, FIELD_HANDOVER_QTY_TYPE)) {
                merged.setHandoverQtyType(null);
            }
        }
        // 7. externalProcessId：新来源不支持单选外发工序，或新旧筛选口径分组不同时须清除
        if (original.getExternalProcessId() != null) {
            boolean needClearSingleExt = nextSource == null || !nextSource.supportsSingleExternalProcess()
                    || (oldSource != null && oldSource.externalProcessMode() != nextSource.externalProcessMode());
            if (needClearSingleExt) {
                requireClearPermission(FIELD_EXTERNAL_PROCESS_ID);
                if (!isPropertySubmitted(input, FIELD_EXTERNAL_PROCESS_ID)) {
                    merged.setExternalProcessId(null);
                }
            }
        }
        // 8. externalProcessIds / qtySource：仅来源 40 适用
        if (!deduplicateIds(original.getExternalProcessIds()).isEmpty()
                && (nextSource == null || !nextSource.supportsMultiExternalProcess())) {
            requireClearPermission(FIELD_EXTERNAL_PROCESS_IDS);
            if (!isPropertySubmitted(input, FIELD_EXTERNAL_PROCESS_IDS)) {
                merged.setExternalProcessIds(List.of());
            }
        }
        if (original.getQtySource() != null && (nextSource == null || !nextSource.supportsQtySource())) {
            requireClearPermission(FIELD_QTY_SOURCE);
            if (!isPropertySubmitted(input, FIELD_QTY_SOURCE)) {
                merged.setQtySource(null);
            }
        }
        // 9. processId / processMatchType：仅来源 3/32 适用
        if (original.getProcessId() != null && (nextSource == null || !nextSource.supportsProcess())) {
            requireClearPermission(FIELD_PROCESS_ID);
            if (!isPropertySubmitted(input, FIELD_PROCESS_ID)) {
                merged.setProcessId(null);
            }
        }
        if (original.getProcessMatchType() != null && (nextSource == null || !nextSource.supportsProcess())) {
            requireClearPermission(FIELD_PROCESS_MATCH_TYPE);
            if (!isPropertySubmitted(input, FIELD_PROCESS_MATCH_TYPE)) {
                merged.setProcessMatchType(null);
            }
        }
        // 10. materialCategoryIds：非 13/36/14/37 或面料↔辅料跨类切换时严禁串用，必须清除
        if (!deduplicateIds(original.getMaterialCategoryIds()).isEmpty()) {
            ApsNodeEntity.MaterialCategoryMode oldMode = oldSource == null
                    ? ApsNodeEntity.MaterialCategoryMode.NONE : oldSource.materialCategoryMode();
            ApsNodeEntity.MaterialCategoryMode nextMode = nextSource == null
                    ? ApsNodeEntity.MaterialCategoryMode.NONE : nextSource.materialCategoryMode();
            if (nextMode == ApsNodeEntity.MaterialCategoryMode.NONE || oldMode != nextMode) {
                requireClearPermission(FIELD_MATERIAL_CATEGORY_IDS);
                if (!isPropertySubmitted(input, FIELD_MATERIAL_CATEGORY_IDS)) {
                    merged.setMaterialCategoryIds(List.of());
                }
            }
        }
        // 11. reportNodeCode：切出 19/20 或 19↔20 互切时即使编码字面相同也必须清除原值
        if (StringUtils.isNotBlank(original.getReportNodeCode())) {
            ApsNodeEntity.ReportNodeMode oldMode = oldSource == null
                    ? ApsNodeEntity.ReportNodeMode.NONE : oldSource.reportNodeMode();
            ApsNodeEntity.ReportNodeMode nextMode = nextSource == null
                    ? ApsNodeEntity.ReportNodeMode.NONE : nextSource.reportNodeMode();
            if (nextMode == ApsNodeEntity.ReportNodeMode.NONE || oldMode != nextMode) {
                requireClearPermission(FIELD_REPORT_NODE_CODE);
                if (!isPropertySubmitted(input, FIELD_REPORT_NODE_CODE)) {
                    merged.setReportNodeCode(null);
                }
            }
        }
        // 12. actualRateType：仅来源 5/17 适用
        if (original.getActualRateType() != null && (nextSource == null || !nextSource.supportsActualRateType())) {
            requireClearPermission(FIELD_ACTUAL_RATE_TYPE);
            if (!isPropertySubmitted(input, FIELD_ACTUAL_RATE_TYPE)) {
                merged.setActualRateType(null);
            }
        }
    }

    /**
     * 校验数值边界及全部 53 种数据来源下的字段适用性与互斥约束。
     *
     * <p>执行流程：步骤一 -> 校验达成率 0～100 最多 2 位小数、两项产能占比非负最多 4 位小数 ->
     * 步骤二 -> 未选来源时拒绝所有来源专属条件（仅允许通用设置） ->
     * 步骤三 -> 已选来源时按 SourceType 元数据逐项核验日期类型/来源、主料、结案、工序组、交接点、
     * 外发工序、生产工序与上线互斥、发收部门、物料分类、上报编码、数量来源及实际达成率。</p>
     *
     * @param entity              合并后的节点实体
     * @param source              数据来源枚举（未选来源为 null）
     * @param sendFactoryIds      发出部门 ID 列表
     * @param receiveFactoryIds   接收部门 ID 列表
     * @param materialCategoryIds 物料分类 ID 列表
     * @param externalProcessIds  多选加工工序 ID 列表
     * @param action              业务操作名称
     */
    private void validateRatesAndSourceRules(ApsNodeEntity entity,
                                             ApsNodeEntity.SourceType source,
                                             List<Long> sendFactoryIds,
                                             List<Long> receiveFactoryIds,
                                             List<Long> materialCategoryIds,
                                             List<Long> externalProcessIds,
                                             String action) {
        // 达成率允许 0～100 含两端，最多两位小数
        if (entity.getReachRate() != null) {
            if (entity.getReachRate().compareTo(ApsNodeEntity.MIN_REACH_RATE) < 0
                    || entity.getReachRate().compareTo(ApsNodeEntity.MAX_REACH_RATE) > 0) {
                throw businessError(UserErrorCode.PARAM_ERROR, "达成率必须在 0 至 100 之间", action, "reachRate");
            }
            if (entity.getReachRate().stripTrailingZeros().scale() > 2) {
                throw businessError(UserErrorCode.PARAM_ERROR, "达成率最多保留 2 位小数", action, "reachRate");
            }
        }
        // 两项产能占比非负且最多 4 位小数
        validateNonNegativeRate(entity.getFullCapacityRate(), "产能全算占比", action);
        validateNonNegativeRate(entity.getPreviousDayRate(), "产能算前一天占比", action);

        // 日期类型 6（明细日期）仅限生产订单（23）
        if (Objects.equals(entity.getDateType(), ApsNodeEntity.DateType.DETAIL.getValue())
                && (source == null || !source.supportsDetailDateType())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "明细日期仅适用于生产订单数据来源", action, FIELD_DATE_TYPE);
        }
        // 日期来源必须落入当前来源允许集合
        if (entity.getDateSource() != null) {
            if (source == null || !source.allowedDateSources().contains(entity.getDateSource())) {
                throw businessError(UserErrorCode.PARAM_ERROR, "当前数据来源不支持所选日期来源", action, FIELD_DATE_SOURCE);
            }
        }
        // 主料范围仅限 11/12/13/14
        if (entity.getMainMaterialFlag() != null && (source == null || !source.supportsMainMaterial())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "当前数据来源不支持主料范围设置", action, FIELD_MAIN_MATERIAL_FLAG);
        }
        // 结案取需求数仅限 11/12
        if (entity.getCloseNeedQtyFlag() != null && (source == null || !source.supportsCloseNeedQty())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "当前数据来源不支持待办结案取需求数量", action, FIELD_CLOSE_NEED_QTY_FLAG);
        }
        // 工序组类型、工序组与上线工序仅限产量录入单（3）
        if (entity.getProcessGroupType() != null && (source == null || !source.supportsProduceRecordExtra())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "工序组类型仅适用于产量录入单", action, FIELD_PROCESS_GROUP_TYPE);
        }
        if (entity.getProcessGroupId() != null && (source == null || !source.supportsProduceRecordExtra())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "工序组仅适用于产量录入单", action, FIELD_PROCESS_GROUP_ID);
        }
        if (Objects.equals(entity.getOnlineFlag(), ApsNodeEntity.FLAG_YES)) {
            if (source == null || !source.supportsProduceRecordExtra()) {
                throw businessError(UserErrorCode.PARAM_ERROR, "上线工序仅适用于产量录入单", action, FIELD_ONLINE_FLAG);
            }
            if (entity.getProcessId() != null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "指定生产工序与上线工序不能同时选择", action, FIELD_ONLINE_FLAG);
            }
        }
        // 车间交接专属字段仅限车间交接单（4）
        if (entity.getSendType() != null && (source == null || !source.supportsHandoverExtra())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "交接点仅适用于车间交接单", action, FIELD_SEND_TYPE);
        }
        if (!sendFactoryIds.isEmpty() && (source == null || !source.supportsHandoverExtra())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "发出部门仅适用于车间交接单", action, FIELD_SEND_FACTORY_IDS);
        }
        if (!receiveFactoryIds.isEmpty() && (source == null || !source.supportsHandoverExtra())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "接收部门仅适用于车间交接单", action, FIELD_RECEIVE_FACTORY_IDS);
        }
        if (entity.getHandoverQtyType() != null && (source == null || !source.supportsHandoverExtra())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "交接数量口径仅适用于车间交接单", action, FIELD_HANDOVER_QTY_TYPE);
        }
        // 单选与多选加工工序分别按来源适用性检查
        if (entity.getExternalProcessId() != null && (source == null || !source.supportsSingleExternalProcess())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "当前数据来源不支持单选加工工序", action, FIELD_EXTERNAL_PROCESS_ID);
        }
        if (!externalProcessIds.isEmpty() && (source == null || !source.supportsMultiExternalProcess())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "多选加工工序仅适用于工艺路线", action, FIELD_EXTERNAL_PROCESS_IDS);
        }
        // 生产工序与匹配方式仅限 3、32
        if (entity.getProcessId() != null && (source == null || !source.supportsProcess())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "生产工序仅适用于产量录入单或成品质检", action, FIELD_PROCESS_ID);
        }
        if (entity.getProcessMatchType() != null && (source == null || !source.supportsProcess())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "生产工序匹配方式仅适用于产量录入单或成品质检", action, FIELD_PROCESS_MATCH_TYPE);
        }
        // 物料分类仅限 13/36 面料、14/37 辅料
        if (!materialCategoryIds.isEmpty()
                && (source == null || source.materialCategoryMode() == ApsNodeEntity.MaterialCategoryMode.NONE)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "当前数据来源不支持物料分类条件", action, FIELD_MATERIAL_CATEGORY_IDS);
        }
        // 上报节点编码仅限 19/20，且订单进度上报排除 009
        if (StringUtils.isNotBlank(entity.getReportNodeCode())) {
            if (source == null || source.reportNodeMode() == ApsNodeEntity.ReportNodeMode.NONE) {
                throw businessError(UserErrorCode.PARAM_ERROR, "当前数据来源不支持上报节点编码", action, FIELD_REPORT_NODE_CODE);
            }
            if (source.reportNodeMode() == ApsNodeEntity.ReportNodeMode.ORDER_REPORT
                    && ApsNodeEntity.EXCLUDED_ORDER_REPORT_CODE.equals(entity.getReportNodeCode())) {
                throw businessError(UserErrorCode.PARAM_ERROR, "订单进度上报不允许选择编码 009", action, FIELD_REPORT_NODE_CODE);
            }
        }
        // 数量来源仅限工艺路线（40）
        if (entity.getQtySource() != null && (source == null || !source.supportsQtySource())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "数量来源仅适用于工艺路线", action, FIELD_QTY_SOURCE);
        }
        // 实际达成率类型仅限成品入库（5）、成品出库（17）
        if (entity.getActualRateType() != null && (source == null || !source.supportsActualRateType())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "实际达成率类型仅适用于成品入库或成品出库", action, FIELD_ACTUAL_RATE_TYPE);
        }
    }

    /**
     * 按全局固定表序（工序组 -> 生产工序 -> 外发工序 -> 加工厂 -> 物料分类 -> 字典）预锁更新请求中提交的新来源行，
     * 保证与上游档案删除/修改操作严格保持单向加锁顺序。
     *
     * <p>执行流程：步骤一 -> 仅提取本次具备修改权且非空提交的各来源主键并升序去重 ->
     * 步骤二 -> 按约定表序加排他行锁，不在此阶段做业务状态判断。</p>
     *
     * @param input 原始编辑请求体
     */
    private void prelockSubmittedSources(ApsNodeUpdateDTO input) {
        if (input.getProcessGroupId() != null && canEditField(FIELD_PROCESS_GROUP_ID)) {
            processGroupDao.selectForUpdate(input.getProcessGroupId());
        }
        if (input.getProcessId() != null && canEditField(FIELD_PROCESS_ID)) {
            processOperationDao.selectForUpdate(input.getProcessId());
        }
        Set<Long> outsourceIds = new LinkedHashSet<>();
        if (input.getExternalProcessId() != null && canEditField(FIELD_EXTERNAL_PROCESS_ID)) {
            outsourceIds.add(input.getExternalProcessId());
        }
        if (input.getExternalProcessIds() != null && canEditField(FIELD_EXTERNAL_PROCESS_IDS)) {
            outsourceIds.addAll(deduplicateIds(input.getExternalProcessIds()));
        }
        if (!outsourceIds.isEmpty()) {
            List<Long> sorted = outsourceIds.stream().sorted().toList();
            processOutsourceDao.selectByIdsForUpdate(sorted);
        }
        Set<Long> factoryIds = new LinkedHashSet<>();
        if (input.getSendFactoryIds() != null && canEditField(FIELD_SEND_FACTORY_IDS)) {
            factoryIds.addAll(deduplicateIds(input.getSendFactoryIds()));
        }
        if (input.getReceiveFactoryIds() != null && canEditField(FIELD_RECEIVE_FACTORY_IDS)) {
            factoryIds.addAll(deduplicateIds(input.getReceiveFactoryIds()));
        }
        if (input.getBelongFactoryIds() != null && canEditField(FIELD_BELONG_FACTORY_IDS)) {
            factoryIds.addAll(deduplicateIds(input.getBelongFactoryIds()));
        }
        if (!factoryIds.isEmpty()) {
            for (Long factoryId : factoryIds.stream().sorted().toList()) {
                partnerArchiveDao.selectForUpdate(PartnerArchiveEnum.FACTORY.getValue(), factoryId);
            }
        }
        if (input.getMaterialCategoryIds() != null && canEditField(FIELD_MATERIAL_CATEGORY_IDS)) {
            for (Long categoryId : deduplicateIds(input.getMaterialCategoryIds()).stream().sorted().toList()) {
                materialCategoryDao.lockVersion(categoryId);
            }
        }
    }

    /**
     * 按固定表序加锁并校验节点引用的全部上游来源档案存在性、来源查询权、启用态及品类/交接点限制。
     *
     * <p>执行流程：步骤一 -> 校验工序组存在性 ->
     * 步骤二 -> 校验生产工序存在性与新选启用态 ->
     * 步骤三 -> 校验单选与多选外发工序存在性、新选启用态及来源 3/4（交接点 2/4）、6/18（面料加工 6）限制 ->
     * 步骤四 -> 校验发出/接收/归属加工厂存在性与新选启用态 ->
     * 步骤五 -> 校验物料分类存在性、新选启用态及面料/辅料品类隔离 ->
     * 步骤六 -> 校验订单/样板上报字典有效编码与新选启用态。</p>
     */
    private void lockAndValidateAllSources(ApsNodeEntity.SourceType source,
                                           ApsNodeEntity entity,
                                           List<Long> sendFactoryIds,
                                           List<Long> receiveFactoryIds,
                                           List<Long> belongFactoryIds,
                                           List<Long> materialCategoryIds,
                                           List<Long> externalProcessIds,
                                           Long retainedProcessGroupId,
                                           Long retainedProcessId,
                                           Long retainedExternalProcessId,
                                           String retainedReportNodeCode,
                                           Set<Long> retainedSendFactories,
                                           Set<Long> retainedReceiveFactories,
                                           Set<Long> retainedBelongFactories,
                                           Set<Long> retainedMaterialCategories,
                                           Set<Long> retainedExternalProcesses,
                                           String action) {
        // 1. 工序组（process_group，无启停状态；仅新增变更时锁检，保留项不回锁避免跨表锁序反转）
        if (entity.getProcessGroupId() != null && !Objects.equals(entity.getProcessGroupId(), retainedProcessGroupId)) {
            requireOperationPermission(ProcessEnums.PERM_GROUP_QUERY, "缺少工序组查询权限，无法选择工序组", action, FIELD_PROCESS_GROUP_ID);
            ProcessGroupEntity group = processGroupDao.selectForUpdate(entity.getProcessGroupId());
            if (group == null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "所选工序组不存在或已删除", action, String.valueOf(entity.getProcessGroupId()));
            }
        }

        // 2. 生产工序（process_operation，仅新增变更时锁检且要求启用态）
        if (entity.getProcessId() != null && !Objects.equals(entity.getProcessId(), retainedProcessId)) {
            requireOperationPermission(ProcessEnums.PERM_OPERATION_QUERY, "缺少生产工序查询权限，无法选择生产工序", action, FIELD_PROCESS_ID);
            ProcessOperationEntity op = processOperationDao.selectForUpdate(entity.getProcessId());
            if (op == null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "所选生产工序不存在或已删除", action, String.valueOf(entity.getProcessId()));
            }
            if (!Objects.equals(op.getStatus(), ProcessEnums.EnableStatus.ENABLED.getValue())) {
                throw businessError(UserErrorCode.PARAM_ERROR, "所选生产工序已停用，不可新选", action, String.valueOf(entity.getProcessId()));
            }
        }

        // 3. 外发工序（仅对新增或变更的 ID 锁检并校验启用态与来源 3/4 交接点 2/4、6/18 面料加工 6）
        boolean hasNewSingle = entity.getExternalProcessId() != null
                && !Objects.equals(entity.getExternalProcessId(), retainedExternalProcessId);
        List<Long> newMultiOutsourceIds = externalProcessIds.stream()
                .filter(id -> !retainedExternalProcesses.contains(id))
                .toList();
        Set<Long> newOutsourceIds = new LinkedHashSet<>();
        if (hasNewSingle) {
            newOutsourceIds.add(entity.getExternalProcessId());
        }
        newOutsourceIds.addAll(newMultiOutsourceIds);
        if (!newOutsourceIds.isEmpty()) {
            requireOperationPermission(ProcessEnums.PERM_OUTSOURCE_QUERY, "缺少外发工序查询权限，无法选择加工工序", action, FIELD_EXTERNAL_PROCESS_ID);
            List<Long> sortedIds = newOutsourceIds.stream().sorted().toList();
            List<ProcessOutsourceEntity> lockedOutsources = processOutsourceDao.selectByIdsForUpdate(sortedIds);
            Map<Long, ProcessOutsourceEntity> byId = lockedOutsources == null ? Map.of()
                    : lockedOutsources.stream().collect(Collectors.toMap(ProcessOutsourceEntity::getId, Function.identity()));
            if (hasNewSingle) {
                ProcessOutsourceEntity row = byId.get(entity.getExternalProcessId());
                if (row == null) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "所选加工工序不存在或已删除", action, String.valueOf(entity.getExternalProcessId()));
                }
                if (!Objects.equals(row.getStatus(), ProcessEnums.EnableStatus.ENABLED.getValue())) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "所选加工工序已停用，不可新选", action, String.valueOf(row.getId()));
                }
                validateOutsourceCompatibility(source, row, action);
            }
            for (Long extId : newMultiOutsourceIds) {
                ProcessOutsourceEntity row = byId.get(extId);
                if (row == null) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "所选加工工序不存在或已删除", action, String.valueOf(extId));
                }
                if (!Objects.equals(row.getStatus(), ProcessEnums.EnableStatus.ENABLED.getValue())) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "所选加工工序已停用，不可新选", action, String.valueOf(extId));
                }
            }
        }

        // 4. 加工厂（仅对发出/接收/归属中新增的加工厂按升序锁检并核验启用态，历史保留项允许停用且不回锁）
        List<Long> newSendFactories = sendFactoryIds.stream().filter(id -> !retainedSendFactories.contains(id)).toList();
        List<Long> newReceiveFactories = receiveFactoryIds.stream().filter(id -> !retainedReceiveFactories.contains(id)).toList();
        List<Long> newBelongFactories = belongFactoryIds.stream().filter(id -> !retainedBelongFactories.contains(id)).toList();
        Set<Long> allNewFactoryIds = new LinkedHashSet<>();
        allNewFactoryIds.addAll(newSendFactories);
        allNewFactoryIds.addAll(newReceiveFactories);
        allNewFactoryIds.addAll(newBelongFactories);
        if (!allNewFactoryIds.isEmpty()) {
            requireOperationPermission(PERM_PARTNER_FACTORY_QUERY, "缺少加工厂查询权限，无法选择取数部门", action, FIELD_BELONG_FACTORY_IDS);
            Map<Long, PartnerArchiveEntity> factoryMap = new HashMap<>(allNewFactoryIds.size());
            for (Long factoryId : allNewFactoryIds.stream().sorted().toList()) {
                PartnerArchiveEntity factory = partnerArchiveDao.selectForUpdate(PartnerArchiveEnum.FACTORY.getValue(), factoryId);
                if (factory == null) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "所选加工厂不存在或已删除", action, String.valueOf(factoryId));
                }
                factoryMap.put(factoryId, factory);
            }
            assertFactoriesEnabledForNew(newSendFactories, Set.of(), factoryMap, "发出部门", action);
            assertFactoriesEnabledForNew(newReceiveFactories, Set.of(), factoryMap, "接收部门", action);
            assertFactoriesEnabledForNew(newBelongFactories, Set.of(), factoryMap, "归属部门", action);
        }

        // 5. 物料分类（仅对新增的分类锁检启用态并核验面料/辅料品类隔离，历史保留项允许停用且不回锁）
        List<Long> newCategoryIds = materialCategoryIds.stream()
                .filter(id -> !retainedMaterialCategories.contains(id))
                .toList();
        if (!newCategoryIds.isEmpty()) {
            requireOperationPermission(PERM_MATERIAL_CATEGORY_QUERY, "缺少物料分类查询权限，无法选择物料分类", action, FIELD_MATERIAL_CATEGORY_IDS);
            List<MaterialCategoryEntity> categories = new ArrayList<>(newCategoryIds.size());
            for (Long categoryId : newCategoryIds.stream().sorted().toList()) {
                // 复用 MaterialCategoryService.active(id) 执行 FOR UPDATE 与启用态核验
                categories.add(materialCategoryService.active(categoryId));
            }
            validateMaterialCategoryIsolation(source.materialCategoryMode(), categories, action);
        }

        // 6. 上报节点字典（仅新选或跨来源切换后校验启用态并加项锁，同来源未变更保留项允许历史停用）
        if (StringUtils.isNotBlank(entity.getReportNodeCode())
                && !Objects.equals(entity.getReportNodeCode(), retainedReportNodeCode)) {
            String dictCode = source.reportNodeMode() == ApsNodeEntity.ReportNodeMode.ORDER_REPORT
                    ? ApsNodeEntity.DICT_ORDER_REPORT_NODE
                    : ApsNodeEntity.DICT_SAMPLE_NODE;
            DictEntity dict = dictDao.selectByCode(dictCode);
            if (dict == null || Boolean.TRUE.equals(dict.getDisabledFlag())) {
                throw businessError(UserErrorCode.PARAM_ERROR, "上报节点字典不可用", action, dictCode);
            }
            DictDataEntity data = dictDataDao.selectByDictIdAndValue(dict.getId(), entity.getReportNodeCode());
            if (data == null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "所选上报节点编码无效", action, entity.getReportNodeCode());
            }
            DictDataEntity lockedItem = dictDataDao.lockItem(dict.getId(), data.getId());
            if (lockedItem == null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "所选上报节点编码已失效", action, entity.getReportNodeCode());
            }
            if (Boolean.TRUE.equals(lockedItem.getDisabledFlag())) {
                throw businessError(UserErrorCode.PARAM_ERROR, "所选上报节点已停用，不可新选", action, entity.getReportNodeCode());
            }
        }
    }

    /**
     * 校验外发工序与当前数据来源筛选口径的一致性（3/4 限交接点 2 或 4；6/18 限面料加工 6）。
     *
     * <p>执行流程：步骤一 -> 依据来源外发工序模式判定交接点或加工类型条件 -> 步骤二 -> 不满足抛出 PARAM_ERROR。</p>
     *
     * @param source 数据来源枚举
     * @param row    已锁定的外发工序实体
     * @param action 操作名称
     */
    private void validateOutsourceCompatibility(ApsNodeEntity.SourceType source,
                                                ProcessOutsourceEntity row,
                                                String action) {
        if (source.externalProcessMode() == ApsNodeEntity.ExternalProcessMode.SINGLE_HANDOVER_2_4) {
            if (row.getSendType() == null
                    || !ApsNodeEntity.HANDOVER_ALLOWED_OUTSOURCE_SEND_TYPES.contains(row.getSendType())) {
                throw businessError(UserErrorCode.PARAM_ERROR, "当前数据来源仅允许选择交接点为裁片加工或外发加工的加工工序",
                        action, String.valueOf(row.getId()));
            }
        } else if (source.externalProcessMode() == ApsNodeEntity.ExternalProcessMode.SINGLE_FABRIC_6) {
            if (!Objects.equals(row.getOutsourceType(), ProcessEnums.OutsourceType.FABRIC.getValue())) {
                throw businessError(UserErrorCode.PARAM_ERROR, "当前数据来源仅允许选择面料加工类型的加工工序",
                        action, String.valueOf(row.getId()));
            }
        }
    }

    /**
     * 校验物料分类的面料/辅料品类隔离（13/36 限面料/纱线；14/37 限辅料，严禁串用）。
     *
     * <p>执行流程：步骤一 -> 批量查询各分类 kindId 对应的 material_kind 字典值 ->
     * 步骤二 -> 逐项判断归属面料还是辅料，与当前模式不符立即拒绝。</p>
     *
     * @param mode       物料分类引用模式（面料或辅料）
     * @param categories 已锁定的物料分类实体列表
     * @param action     操作名称
     */
    private void validateMaterialCategoryIsolation(ApsNodeEntity.MaterialCategoryMode mode,
                                                   List<MaterialCategoryEntity> categories,
                                                   String action) {
        Set<Long> kindIds = categories.stream()
                .map(MaterialCategoryEntity::getKindId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (kindIds.isEmpty()) {
            throw businessError(UserErrorCode.PARAM_ERROR, "所选物料分类缺少有效的物料类型", action, FIELD_MATERIAL_CATEGORY_IDS);
        }
        List<DictDataEntity> dictList = dictDataDao.selectList(Wrappers.lambdaQuery(DictDataEntity.class)
                .select(DictDataEntity::getId, DictDataEntity::getDataValue)
                .in(DictDataEntity::getId, kindIds));
        Map<Long, String> kindValueById = dictList == null ? Map.of()
                : dictList.stream().collect(Collectors.toMap(DictDataEntity::getId, DictDataEntity::getDataValue, (a, b) -> a));
        boolean expectFabric = mode == ApsNodeEntity.MaterialCategoryMode.FABRIC;
        for (MaterialCategoryEntity category : categories) {
            String kindValue = kindValueById.get(category.getKindId());
            if (kindValue == null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "所选物料分类的物料类型无效", action, String.valueOf(category.getId()));
            }
            boolean isFabric = FABRIC_KIND_DICT_VALUES.contains(kindValue);
            if (expectFabric != isFabric) {
                throw businessError(UserErrorCode.PARAM_ERROR,
                        expectFabric ? "当前数据来源仅允许选择面料分类，不能混选辅料分类" : "当前数据来源仅允许选择辅料分类，不能混选面料分类",
                        action, String.valueOf(category.getId()));
            }
        }
    }

    /**
     * 校验生产节点编辑时节点类型或适用订单类型变更是否破坏已有流程、子流程、周期及生产订单引用。
     *
     * <p>执行流程：步骤一 -> 检查 nodeType 在 7（子流程）与非 7 间切换时是否存在子流程嵌套、已有子节点或周期参数冲突 ->
     * 步骤二 -> 检查 orderType 变更时是否存在不兼容适用类型的流程行/子行；改为板单（非大货适用）时额外校验生产订单手选/自动引用。</p>
     *
     * @param current 数据库原节点实体
     * @param next    合并后的目标节点实体
     */
    private void assertNodeTypeAndOrderTypeChangeCompatible(ApsNodeEntity current, ApsNodeEntity next) {
        Long nodeId = current.getId();
        boolean wasSubProcess = ApsNodeEntity.NodeType.SUB_PROCESS.equalsValue(current.getNodeType());
        boolean isSubProcess = ApsNodeEntity.NodeType.SUB_PROCESS.equalsValue(next.getNodeType());
        if (wasSubProcess && !isSubProcess) {
            if (super.baseMapper.existsWorkflowChildrenUnderNode(nodeId)
                    || super.baseMapper.existsPeriodRowUsingNode(nodeId)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "节点已在流程或周期中作为子流程使用，不能修改节点类型",
                        "编辑生产节点", String.valueOf(nodeId));
            }
        } else if (!wasSubProcess && isSubProcess) {
            if (super.baseMapper.existsAsWorkflowChild(nodeId)
                    || super.baseMapper.existsPeriodRowUsingNode(nodeId)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "节点已作为子节点或普通周期节点使用，不能改为子流程类型",
                        "编辑生产节点", String.valueOf(nodeId));
            }
        }

        // 适用订单类型变更时核验全部引用流程（含主行与子行）及生产订单（大货）
        if (!Objects.equals(current.getOrderType(), next.getOrderType())) {
            if (next.getOrderType() != null
                    && super.baseMapper.existsIncompatibleWorkflowOrderType(nodeId, next.getOrderType())) {
                throw businessError(UserErrorCode.PARAM_ERROR, "生产节点存在不兼容适用类型的流程关联，不能修改适用订单类型",
                        "编辑生产节点", String.valueOf(nodeId));
            }
            // 改为板单（1）即退出大货适用范围，必须反查生产订单（大货）里程碑真实绑定
            if (ApsNodeEntity.OrderType.SAMPLE.equalsValue(next.getOrderType())
                    && productionMilestoneDao.referencesNode(nodeId)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "生产节点已被生产订单引用，不能改为仅适用于板单",
                        "编辑生产节点", String.valueOf(nodeId));
            }
        }
    }

    /**
     * 按用途与来源 ID 差集更新 {@code aps_node_ref}，仅软删移除项并用雪花发号器批量插入新增项。
     *
     * <p>执行流程：步骤一 -> 计算需移除集合与需新增集合，两者皆空直接返回 ->
     * 步骤二 -> 移除项执行条件软删 -> 步骤三 -> 新增项通过 SnowflakeIdGenerator 分配主键批量插入。</p>
     *
     * @param nodeId     生产节点主键 ID
     * @param refType    关联用途编码（1～6）
     * @param currentIds 当前有效关联来源 ID 列表
     * @param targetIds  目标关联来源 ID 列表
     */
    private void replaceRefs(Long nodeId, Integer refType, List<Long> currentIds, List<Long> targetIds) {
        Set<Long> currentSet = new LinkedHashSet<>(currentIds);
        Set<Long> targetSet = new LinkedHashSet<>(targetIds);
        List<Long> toRemove = new ArrayList<>();
        for (Long id : currentSet) {
            if (!targetSet.contains(id)) {
                toRemove.add(id);
            }
        }
        List<Long> toAdd = new ArrayList<>();
        for (Long id : targetSet) {
            if (!currentSet.contains(id)) {
                toAdd.add(id);
            }
        }
        if (toRemove.isEmpty() && toAdd.isEmpty()) {
            return;
        }
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        if (!toRemove.isEmpty()) {
            super.baseMapper.softDeleteRefs(nodeId, refType, toRemove, operatorId, now);
        }
        if (!toAdd.isEmpty()) {
            List<ApsNodeDao.RefRow> rows = new ArrayList<>(toAdd.size());
            for (Long refId : toAdd) {
                ApsNodeDao.RefRow row = new ApsNodeDao.RefRow();
                row.setId(snowflakeIdGenerator.nextLongId());
                row.setNodeId(nodeId);
                row.setRefType(refType);
                row.setRefId(refId);
                rows.add(row);
            }
            super.baseMapper.insertRefs(rows, operatorId, now);
        }
    }

    /**
     * 批量装配生产节点的多选关联 ID 集合与所有跨资源只读回显名称，严格遵守双端字段权限与来源查询权。
     *
     * <p>执行流程：步骤一 -> 批量查询 aps_node_ref 并按用途回填多选 ID 列表 ->
     * 步骤二 -> 核对各来源查询权与字段查看权，仅在有权限时收集所需主键执行单次批量只读查询 ->
     * 步骤三 -> 逐条回填工序组、外发工序、生产工序、加工厂、物料分类与上报字典名称，无权字段置 null。</p>
     *
     * @param rows 待装配的生产节点视图列表
     */
    private void enrichVos(List<ApsNodeVO> rows) {
        List<Long> nodeIds = rows.stream().map(ApsNodeVO::getId).filter(Objects::nonNull).toList();
        Map<Long, Map<Integer, List<Long>>> refMap = loadRefMap(nodeIds);

        // 先按本资源字段查看权回填 5 类多选关联 ID
        boolean canViewGroup = fieldAccess.canView(ApsNodeEntity.RESOURCE, FIELD_PROCESS_GROUP_ID);
        boolean canViewExtSingle = fieldAccess.canView(ApsNodeEntity.RESOURCE, FIELD_EXTERNAL_PROCESS_ID);
        boolean canViewExtMulti = fieldAccess.canView(ApsNodeEntity.RESOURCE, FIELD_EXTERNAL_PROCESS_IDS);
        boolean canViewProc = fieldAccess.canView(ApsNodeEntity.RESOURCE, FIELD_PROCESS_ID);
        boolean canViewSendFac = fieldAccess.canView(ApsNodeEntity.RESOURCE, FIELD_SEND_FACTORY_IDS);
        boolean canViewRecvFac = fieldAccess.canView(ApsNodeEntity.RESOURCE, FIELD_RECEIVE_FACTORY_IDS);
        boolean canViewBelongFac = fieldAccess.canView(ApsNodeEntity.RESOURCE, FIELD_BELONG_FACTORY_IDS);
        boolean canViewCat = fieldAccess.canView(ApsNodeEntity.RESOURCE, FIELD_MATERIAL_CATEGORY_IDS);
        boolean canViewReport = fieldAccess.canView(ApsNodeEntity.RESOURCE, FIELD_REPORT_NODE_CODE);

        boolean canReadGroupName = canViewGroup && hasOperationPermission(ProcessEnums.PERM_GROUP_QUERY)
                && fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_GROUP, FIELD_NAME);
        boolean canReadExtName = hasOperationPermission(ProcessEnums.PERM_OUTSOURCE_QUERY)
                && fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, FIELD_NAME);
        boolean canReadProcCode = canViewProc && hasOperationPermission(ProcessEnums.PERM_OPERATION_QUERY)
                && fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_OPERATION, FIELD_CODE);
        boolean canReadProcName = canViewProc && hasOperationPermission(ProcessEnums.PERM_OPERATION_QUERY)
                && fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_OPERATION, FIELD_NAME);
        boolean canReadFactoryName = hasOperationPermission(PERM_PARTNER_FACTORY_QUERY)
                && fieldAccess.canView(RESOURCE_PARTNER_FACTORY, FIELD_NAME);
        boolean canReadCatName = canViewCat && hasOperationPermission(PERM_MATERIAL_CATEGORY_QUERY)
                && fieldAccess.canView(RESOURCE_MATERIAL_CATEGORY, FIELD_NAME);

        Set<Long> groupIds = new LinkedHashSet<>();
        Set<Long> extIds = new LinkedHashSet<>();
        Set<Long> procIds = new LinkedHashSet<>();
        Set<Long> factoryIds = new LinkedHashSet<>();
        Set<Long> categoryIds = new LinkedHashSet<>();
        boolean needOrderReportDict = false;
        boolean needSampleReportDict = false;

        for (ApsNodeVO vo : rows) {
            Map<Integer, List<Long>> byType = refMap.getOrDefault(vo.getId(), Map.of());
            List<Long> sendIds = byType.getOrDefault(ApsNodeEntity.RefType.SEND_FACTORY.getValue(), List.of());
            List<Long> recvIds = byType.getOrDefault(ApsNodeEntity.RefType.RECEIVE_FACTORY.getValue(), List.of());
            List<Long> belongIds = byType.getOrDefault(ApsNodeEntity.RefType.BELONG_FACTORY.getValue(), List.of());
            List<Long> fabCats = byType.getOrDefault(ApsNodeEntity.RefType.FABRIC_CATEGORY.getValue(), List.of());
            List<Long> accCats = byType.getOrDefault(ApsNodeEntity.RefType.ACCESSORY_CATEGORY.getValue(), List.of());
            List<Long> matCats = !fabCats.isEmpty() ? fabCats : accCats;
            List<Long> routeExts = byType.getOrDefault(ApsNodeEntity.RefType.ROUTE_EXTERNAL_PROCESS.getValue(), List.of());

            vo.setSendFactoryIds(canViewSendFac ? sendIds : null);
            vo.setReceiveFactoryIds(canViewRecvFac ? recvIds : null);
            vo.setBelongFactoryIds(canViewBelongFac ? belongIds : null);
            vo.setMaterialCategoryIds(canViewCat ? matCats : null);
            vo.setExternalProcessIds(canViewExtMulti ? routeExts : null);

            if (canReadGroupName && vo.getProcessGroupId() != null) {
                groupIds.add(vo.getProcessGroupId());
            }
            if (canReadExtName) {
                if (canViewExtSingle && vo.getExternalProcessId() != null) {
                    extIds.add(vo.getExternalProcessId());
                }
                if (canViewExtMulti) {
                    extIds.addAll(routeExts);
                }
            }
            if ((canReadProcCode || canReadProcName) && vo.getProcessId() != null) {
                procIds.add(vo.getProcessId());
            }
            if (canReadFactoryName) {
                if (canViewSendFac) {
                    factoryIds.addAll(sendIds);
                }
                if (canViewRecvFac) {
                    factoryIds.addAll(recvIds);
                }
                if (canViewBelongFac) {
                    factoryIds.addAll(belongIds);
                }
            }
            if (canReadCatName) {
                categoryIds.addAll(matCats);
            }
            if (canViewReport && StringUtils.isNotBlank(vo.getReportNodeCode())) {
                ApsNodeEntity.SourceType src = ApsNodeEntity.SourceType.fromValue(vo.getSourceType());
                if (src != null && src.reportNodeMode() == ApsNodeEntity.ReportNodeMode.ORDER_REPORT) {
                    needOrderReportDict = true;
                } else if (src != null && src.reportNodeMode() == ApsNodeEntity.ReportNodeMode.SAMPLE_REPORT) {
                    needSampleReportDict = true;
                }
            }
        }

        // 单次批量只读加载各类来源档案名称
        Map<Long, String> groupNames = loadGroupNames(groupIds);
        Map<Long, String> extNames = loadOutsourceNames(extIds);
        Map<Long, ProcessOperationEntity> procMap = loadOperationMap(procIds);
        Map<Long, String> factoryNames = loadFactoryNames(factoryIds);
        Map<Long, String> categoryNames = loadCategoryNames(categoryIds);
        Map<String, String> orderReportLabels = needOrderReportDict ? loadDictLabels(ApsNodeEntity.DICT_ORDER_REPORT_NODE) : Map.of();
        Map<String, String> sampleReportLabels = needSampleReportDict ? loadDictLabels(ApsNodeEntity.DICT_SAMPLE_NODE) : Map.of();

        for (ApsNodeVO vo : rows) {
            vo.setProcessGroupName(canReadGroupName && vo.getProcessGroupId() != null ? groupNames.get(vo.getProcessGroupId()) : null);
            vo.setExternalProcessName(canReadExtName && canViewExtSingle && vo.getExternalProcessId() != null
                    ? extNames.get(vo.getExternalProcessId()) : null);
            vo.setExternalProcessNames(canReadExtName && canViewExtMulti ? mapNames(vo.getExternalProcessIds(), extNames) : null);
            ProcessOperationEntity proc = vo.getProcessId() == null ? null : procMap.get(vo.getProcessId());
            vo.setProcessCode(canReadProcCode && proc != null ? proc.getCode() : null);
            vo.setProcessName(canReadProcName && proc != null ? formatOperationName(proc) : null);
            vo.setSendFactoryNames(canReadFactoryName && canViewSendFac ? mapNames(vo.getSendFactoryIds(), factoryNames) : null);
            vo.setReceiveFactoryNames(canReadFactoryName && canViewRecvFac ? mapNames(vo.getReceiveFactoryIds(), factoryNames) : null);
            vo.setBelongFactoryNames(canReadFactoryName && canViewBelongFac ? mapNames(vo.getBelongFactoryIds(), factoryNames) : null);
            vo.setMaterialCategoryNames(canReadCatName ? mapNames(vo.getMaterialCategoryIds(), categoryNames) : null);
            if (canViewReport && StringUtils.isNotBlank(vo.getReportNodeCode())) {
                ApsNodeEntity.SourceType src = ApsNodeEntity.SourceType.fromValue(vo.getSourceType());
                if (src != null && src.reportNodeMode() == ApsNodeEntity.ReportNodeMode.ORDER_REPORT) {
                    vo.setReportNodeName(orderReportLabels.getOrDefault(vo.getReportNodeCode(), vo.getReportNodeCode()));
                } else if (src != null && src.reportNodeMode() == ApsNodeEntity.ReportNodeMode.SAMPLE_REPORT) {
                    vo.setReportNodeName(sampleReportLabels.getOrDefault(vo.getReportNodeCode(), vo.getReportNodeCode()));
                }
            }
        }
    }

    /** 批量读取多选关联并按节点 ID -> 用途编码 -> 有序来源 ID 列表组织。 */
    private Map<Long, Map<Integer, List<Long>>> loadRefMap(List<Long> nodeIds) {
        if (nodeIds.isEmpty()) {
            return Map.of();
        }
        List<ApsNodeDao.RefRow> refs = super.baseMapper.queryRefs(nodeIds);
        if (refs == null || refs.isEmpty()) {
            return Map.of();
        }
        Map<Long, Map<Integer, List<Long>>> result = new HashMap<>();
        for (ApsNodeDao.RefRow ref : refs) {
            if (ref.getNodeId() == null || ref.getRefType() == null || ref.getRefId() == null) {
                continue;
            }
            result.computeIfAbsent(ref.getNodeId(), k -> new HashMap<>())
                    .computeIfAbsent(ref.getRefType(), k -> new ArrayList<>())
                    .add(ref.getRefId());
        }
        return result;
    }

    /** 批量只读查询工序组名称映射。 */
    private Map<Long, String> loadGroupNames(Set<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        List<ProcessGroupEntity> list = processGroupDao.selectList(Wrappers.lambdaQuery(ProcessGroupEntity.class)
                .select(ProcessGroupEntity::getId, ProcessGroupEntity::getName)
                .in(ProcessGroupEntity::getId, ids));
        return list == null ? Map.of()
                : list.stream().collect(Collectors.toMap(ProcessGroupEntity::getId, ProcessGroupEntity::getName, (a, b) -> a));
    }

    /** 批量只读查询外发工序名称映射（停用历史项附带停用标注）。 */
    private Map<Long, String> loadOutsourceNames(Set<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        List<ProcessOutsourceEntity> list = processOutsourceDao.selectList(Wrappers.lambdaQuery(ProcessOutsourceEntity.class)
                .select(ProcessOutsourceEntity::getId, ProcessOutsourceEntity::getName, ProcessOutsourceEntity::getStatus)
                .in(ProcessOutsourceEntity::getId, ids));
        if (list == null) {
            return Map.of();
        }
        Map<Long, String> map = new HashMap<>(list.size());
        for (ProcessOutsourceEntity row : list) {
            String label = Objects.equals(row.getStatus(), ProcessEnums.EnableStatus.DISABLED.getValue())
                    ? row.getName() + DISABLED_SUFFIX : row.getName();
            map.put(row.getId(), label);
        }
        return map;
    }

    /** 批量只读查询生产工序基础映射。 */
    private Map<Long, ProcessOperationEntity> loadOperationMap(Set<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        List<ProcessOperationEntity> list = processOperationDao.selectList(Wrappers.lambdaQuery(ProcessOperationEntity.class)
                .select(ProcessOperationEntity::getId, ProcessOperationEntity::getCode,
                        ProcessOperationEntity::getName, ProcessOperationEntity::getStatus)
                .in(ProcessOperationEntity::getId, ids));
        return list == null ? Map.of()
                : list.stream().collect(Collectors.toMap(ProcessOperationEntity::getId, Function.identity(), (a, b) -> a));
    }

    /** 批量只读查询加工厂名称映射（停用历史项附带停用标注）。 */
    private Map<Long, String> loadFactoryNames(Set<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        List<PartnerArchiveEntity> list = partnerArchiveDao.selectList(Wrappers.lambdaQuery(PartnerArchiveEntity.class)
                .select(PartnerArchiveEntity::getId, PartnerArchiveEntity::getName, PartnerArchiveEntity::getStatus)
                .eq(PartnerArchiveEntity::getArchiveType, PartnerArchiveEnum.FACTORY.getValue())
                .in(PartnerArchiveEntity::getId, ids));
        if (list == null) {
            return Map.of();
        }
        Map<Long, String> map = new HashMap<>(list.size());
        for (PartnerArchiveEntity row : list) {
            String label = Objects.equals(row.getStatus(), PartnerArchiveEnum.STATUS_DISABLED)
                    ? row.getName() + DISABLED_SUFFIX : row.getName();
            map.put(row.getId(), label);
        }
        return map;
    }

    /** 批量只读查询物料分类名称映射（停用历史项附带停用标注）。 */
    private Map<Long, String> loadCategoryNames(Set<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        List<MaterialCategoryEntity> list = materialCategoryDao.selectList(Wrappers.lambdaQuery(MaterialCategoryEntity.class)
                .select(MaterialCategoryEntity::getId, MaterialCategoryEntity::getName, MaterialCategoryEntity::getDisabledFlag)
                .in(MaterialCategoryEntity::getId, ids));
        if (list == null) {
            return Map.of();
        }
        Map<Long, String> map = new HashMap<>(list.size());
        for (MaterialCategoryEntity row : list) {
            String label = Boolean.TRUE.equals(row.getDisabledFlag()) ? row.getName() + DISABLED_SUFFIX : row.getName();
            map.put(row.getId(), label);
        }
        return map;
    }

    /** 按字典编码只读加载全部未删除字典项（含历史停用项）的编码到名称映射。 */
    private Map<String, String> loadDictLabels(String dictCode) {
        DictEntity dict = dictDao.selectByCode(dictCode);
        if (dict == null) {
            return Map.of();
        }
        List<DictDataEntity> items = dictDataDao.selectList(Wrappers.lambdaQuery(DictDataEntity.class)
                .select(DictDataEntity::getDataValue, DictDataEntity::getDataLabel, DictDataEntity::getDisabledFlag)
                .eq(DictDataEntity::getDictId, dict.getId()));
        if (items == null) {
            return Map.of();
        }
        Map<String, String> map = new HashMap<>(items.size());
        for (DictDataEntity item : items) {
            String label = Boolean.TRUE.equals(item.getDisabledFlag())
                    ? item.getDataLabel() + DISABLED_SUFFIX : item.getDataLabel();
            map.put(item.getDataValue(), label);
        }
        return map;
    }

    /** 构造数据库原值编辑 DTO，供 FieldAccess.merge 对比权限与显式提交差异。 */
    private ApsNodeUpdateDTO buildOriginalUpdateDto(ApsNodeEntity entity,
                                                    List<Long> sendFactoryIds,
                                                    List<Long> receiveFactoryIds,
                                                    List<Long> belongFactoryIds,
                                                    List<Long> materialCategoryIds,
                                                    List<Long> externalProcessIds) {
        ApsNodeUpdateDTO dto = BeanUtil.copy(entity, ApsNodeUpdateDTO.class);
        dto.setSendFactoryIds(new ArrayList<>(sendFactoryIds));
        dto.setReceiveFactoryIds(new ArrayList<>(receiveFactoryIds));
        dto.setBelongFactoryIds(new ArrayList<>(belongFactoryIds));
        dto.setMaterialCategoryIds(new ArrayList<>(materialCategoryIds));
        dto.setExternalProcessIds(new ArrayList<>(externalProcessIds));
        return dto;
    }

    /** 将合并后的更新 DTO 规整为待验证目标实体（建档部门、创建人与版本继承原记录不变）。 */
    private ApsNodeEntity buildMergedEntity(ApsNodeEntity current, ApsNodeUpdateDTO merged, String nextName) {
        ApsNodeEntity entity = new ApsNodeEntity();
        entity.setId(current.getId());
        entity.setName(nextName);
        entity.setShortName(StringUtils.stripToNull(merged.getShortName()));
        entity.setExternalId(merged.getExternalId());
        entity.setNodeType(merged.getNodeType());
        entity.setOrderType(merged.getOrderType());
        entity.setSortOrder(merged.getSortOrder() == null ? current.getSortOrder() : merged.getSortOrder());
        entity.setRemark(StringUtils.stripToNull(merged.getRemark()));
        entity.setSourceType(merged.getSourceType());
        entity.setDateType(merged.getDateType());
        entity.setDateSource(merged.getDateSource());
        entity.setTermType(merged.getTermType());
        entity.setMaterialSource(merged.getMaterialSource());
        entity.setMainMaterialFlag(merged.getMainMaterialFlag());
        entity.setCloseNeedQtyFlag(merged.getCloseNeedQtyFlag());
        entity.setProcessGroupType(merged.getProcessGroupType());
        entity.setProcessGroupId(merged.getProcessGroupId());
        entity.setSendType(merged.getSendType());
        entity.setExternalProcessId(merged.getExternalProcessId());
        entity.setProcessId(merged.getProcessId());
        entity.setProcessMatchType(merged.getProcessMatchType());
        entity.setOnlineFlag(merged.getOnlineFlag() == null ? current.getOnlineFlag() : merged.getOnlineFlag());
        entity.setReportNodeCode(StringUtils.stripToNull(merged.getReportNodeCode()));
        entity.setReachRate(merged.getReachRate());
        entity.setFullCapacityRate(merged.getFullCapacityRate());
        entity.setPreviousDayRate(merged.getPreviousDayRate());
        entity.setFinishPercentType(merged.getFinishPercentType());
        entity.setQtySource(merged.getQtySource());
        entity.setActualRateType(merged.getActualRateType());
        entity.setHandoverQtyType(merged.getHandoverQtyType());
        entity.setManualFinishFlag(merged.getManualFinishFlag() == null ? current.getManualFinishFlag() : merged.getManualFinishFlag());
        entity.setOrderClosedFlag(merged.getOrderClosedFlag() == null ? current.getOrderClosedFlag() : merged.getOrderClosedFlag());
        entity.setMergeFlag(merged.getMergeFlag() == null ? current.getMergeFlag() : merged.getMergeFlag());
        entity.setByFinishQtyFlag(merged.getByFinishQtyFlag() == null ? current.getByFinishQtyFlag() : merged.getByFinishQtyFlag());
        entity.setPreciseTimeFlag(merged.getPreciseTimeFlag() == null ? current.getPreciseTimeFlag() : merged.getPreciseTimeFlag());
        entity.setReleaseStockType(merged.getReleaseStockType());
        entity.setDepartmentId(current.getDepartmentId());
        entity.setVersion(current.getVersion());
        return entity;
    }

    /** 逐列比较原实体与目标实体，仅将实际发生变化的列写入更新 Wrapper（支持可空列显式置 NULL）。 */
    private LambdaUpdateWrapper<ApsNodeEntity> buildDiffUpdateWrapper(ApsNodeEntity old, ApsNodeEntity next) {
        LambdaUpdateWrapper<ApsNodeEntity> wrapper = Wrappers.lambdaUpdate(ApsNodeEntity.class)
                .eq(ApsNodeEntity::getId, old.getId());
        setDiff(wrapper, old.getName(), next.getName(), ApsNodeEntity::getName);
        setDiff(wrapper, old.getShortName(), next.getShortName(), ApsNodeEntity::getShortName);
        setDiff(wrapper, old.getExternalId(), next.getExternalId(), ApsNodeEntity::getExternalId);
        setDiff(wrapper, old.getNodeType(), next.getNodeType(), ApsNodeEntity::getNodeType);
        setDiff(wrapper, old.getOrderType(), next.getOrderType(), ApsNodeEntity::getOrderType);
        setDiff(wrapper, old.getSortOrder(), next.getSortOrder(), ApsNodeEntity::getSortOrder);
        setDiff(wrapper, old.getRemark(), next.getRemark(), ApsNodeEntity::getRemark);
        setDiff(wrapper, old.getSourceType(), next.getSourceType(), ApsNodeEntity::getSourceType);
        setDiff(wrapper, old.getDateType(), next.getDateType(), ApsNodeEntity::getDateType);
        setDiff(wrapper, old.getDateSource(), next.getDateSource(), ApsNodeEntity::getDateSource);
        setDiff(wrapper, old.getTermType(), next.getTermType(), ApsNodeEntity::getTermType);
        setDiff(wrapper, old.getMaterialSource(), next.getMaterialSource(), ApsNodeEntity::getMaterialSource);
        setDiff(wrapper, old.getMainMaterialFlag(), next.getMainMaterialFlag(), ApsNodeEntity::getMainMaterialFlag);
        setDiff(wrapper, old.getCloseNeedQtyFlag(), next.getCloseNeedQtyFlag(), ApsNodeEntity::getCloseNeedQtyFlag);
        setDiff(wrapper, old.getProcessGroupType(), next.getProcessGroupType(), ApsNodeEntity::getProcessGroupType);
        setDiff(wrapper, old.getProcessGroupId(), next.getProcessGroupId(), ApsNodeEntity::getProcessGroupId);
        setDiff(wrapper, old.getSendType(), next.getSendType(), ApsNodeEntity::getSendType);
        setDiff(wrapper, old.getExternalProcessId(), next.getExternalProcessId(), ApsNodeEntity::getExternalProcessId);
        setDiff(wrapper, old.getProcessId(), next.getProcessId(), ApsNodeEntity::getProcessId);
        setDiff(wrapper, old.getProcessMatchType(), next.getProcessMatchType(), ApsNodeEntity::getProcessMatchType);
        setDiff(wrapper, old.getOnlineFlag(), next.getOnlineFlag(), ApsNodeEntity::getOnlineFlag);
        setDiff(wrapper, old.getReportNodeCode(), next.getReportNodeCode(), ApsNodeEntity::getReportNodeCode);
        wrapper.set(!decimalEquals(old.getReachRate(), next.getReachRate()), ApsNodeEntity::getReachRate, next.getReachRate());
        wrapper.set(!decimalEquals(old.getFullCapacityRate(), next.getFullCapacityRate()),
                ApsNodeEntity::getFullCapacityRate, next.getFullCapacityRate());
        wrapper.set(!decimalEquals(old.getPreviousDayRate(), next.getPreviousDayRate()),
                ApsNodeEntity::getPreviousDayRate, next.getPreviousDayRate());
        setDiff(wrapper, old.getFinishPercentType(), next.getFinishPercentType(), ApsNodeEntity::getFinishPercentType);
        setDiff(wrapper, old.getQtySource(), next.getQtySource(), ApsNodeEntity::getQtySource);
        setDiff(wrapper, old.getActualRateType(), next.getActualRateType(), ApsNodeEntity::getActualRateType);
        setDiff(wrapper, old.getHandoverQtyType(), next.getHandoverQtyType(), ApsNodeEntity::getHandoverQtyType);
        setDiff(wrapper, old.getManualFinishFlag(), next.getManualFinishFlag(), ApsNodeEntity::getManualFinishFlag);
        setDiff(wrapper, old.getOrderClosedFlag(), next.getOrderClosedFlag(), ApsNodeEntity::getOrderClosedFlag);
        setDiff(wrapper, old.getMergeFlag(), next.getMergeFlag(), ApsNodeEntity::getMergeFlag);
        setDiff(wrapper, old.getByFinishQtyFlag(), next.getByFinishQtyFlag(), ApsNodeEntity::getByFinishQtyFlag);
        setDiff(wrapper, old.getPreciseTimeFlag(), next.getPreciseTimeFlag(), ApsNodeEntity::getPreciseTimeFlag);
        setDiff(wrapper, old.getReleaseStockType(), next.getReleaseStockType(), ApsNodeEntity::getReleaseStockType);
        return wrapper;
    }

    /** 将生产节点展示视图转换为可读中文导出行模型。 */
    private ApsNodeExcelVO toExcelVo(ApsNodeVO row) {
        ApsNodeExcelVO excel = new ApsNodeExcelVO();
        excel.setName(row.getName());
        excel.setShortName(row.getShortName());
        excel.setExternalId(row.getExternalId() == null ? "" : String.valueOf(row.getExternalId()));
        excel.setNodeType(ApsNodeEntity.NodeType.describe(row.getNodeType()));
        excel.setOrderType(ApsNodeEntity.OrderType.describe(row.getOrderType()));
        excel.setSortOrder(row.getSortOrder() == null ? "" : String.valueOf(row.getSortOrder()));
        excel.setSourceType(ApsNodeEntity.SourceType.describe(row.getSourceType()));
        excel.setDateType(ApsNodeEntity.DateType.describe(row.getDateType()));
        excel.setDateSource(ApsNodeEntity.DateSource.describe(row.getDateSource()));
        excel.setTermType(ApsNodeEntity.TermType.describe(row.getTermType()));
        excel.setMaterialSource(ApsNodeEntity.MaterialSource.describe(row.getMaterialSource()));
        excel.setMainMaterialFlag(ApsNodeEntity.MainMaterialFlag.describe(row.getMainMaterialFlag()));
        excel.setCloseNeedQtyFlag(formatYesNo(row.getCloseNeedQtyFlag()));
        excel.setProcessGroupType(ApsNodeEntity.ProcessGroupType.describe(row.getProcessGroupType()));
        excel.setProcessGroupName(row.getProcessGroupName());
        excel.setSendType(ApsNodeEntity.SendType.describe(row.getSendType()));
        excel.setExternalProcessName(row.getExternalProcessName());
        excel.setExternalProcessNames(joinTexts(row.getExternalProcessNames()));
        excel.setProcessName(row.getProcessName());
        excel.setProcessMatchType(ApsNodeEntity.ProcessMatchType.describe(row.getProcessMatchType()));
        excel.setOnlineFlag(formatYesNo(row.getOnlineFlag()));
        excel.setSendFactoryNames(joinTexts(row.getSendFactoryNames()));
        excel.setReceiveFactoryNames(joinTexts(row.getReceiveFactoryNames()));
        excel.setBelongFactoryNames(joinTexts(row.getBelongFactoryNames()));
        excel.setMaterialCategoryNames(joinTexts(row.getMaterialCategoryNames()));
        excel.setReportNodeName(row.getReportNodeName());
        excel.setReachRate(formatDecimal(row.getReachRate()));
        excel.setFullCapacityRate(formatDecimal(row.getFullCapacityRate()));
        excel.setPreviousDayRate(formatDecimal(row.getPreviousDayRate()));
        excel.setFinishPercentType(ApsNodeEntity.FinishPercentType.describe(row.getFinishPercentType()));
        excel.setQtySource(ApsNodeEntity.QtySource.describe(row.getQtySource()));
        excel.setActualRateType(ApsNodeEntity.ActualRateType.describe(row.getActualRateType()));
        excel.setHandoverQtyType(ApsNodeEntity.HandoverQtyType.describe(row.getHandoverQtyType()));
        excel.setManualFinishFlag(formatYesNo(row.getManualFinishFlag()));
        excel.setOrderClosedFlag(formatYesNo(row.getOrderClosedFlag()));
        excel.setMergeFlag(formatYesNo(row.getMergeFlag()));
        excel.setByFinishQtyFlag(formatYesNo(row.getByFinishQtyFlag()));
        excel.setPreciseTimeFlag(formatYesNo(row.getPreciseTimeFlag()));
        excel.setReleaseStockType(ApsNodeEntity.ReleaseStockType.describe(row.getReleaseStockType()));
        excel.setRemark(row.getRemark());
        excel.setCreateByName(row.getCreateByName());
        excel.setCreateTime(formatDateTime(row.getCreateTime()));
        excel.setUpdateByName(row.getUpdateByName());
        excel.setUpdateTime(formatDateTime(row.getUpdateTime()));
        return excel;
    }

    /** 构造转义 LIKE 通配符与归一化表头过滤值后的安全查询副本。 */
    private ApsNodeQueryDTO prepareSafeQuery(ApsNodeQueryDTO source) {
        ApsNodeQueryDTO copy = new ApsNodeQueryDTO();
        copy.setPageNum(source.getPageNum());
        copy.setPageSize(source.getPageSize());
        copy.setSearchCount(source.getSearchCount());
        copy.setSortItemList(null);
        copy.setHeaderSort(source.getHeaderSort());
        copy.setName(fieldAccess.canView(ApsNodeEntity.RESOURCE, FIELD_NAME) ? escapeLikeTerm(source.getName()) : null);
        copy.setOrderType(fieldAccess.canView(ApsNodeEntity.RESOURCE, "orderType") ? source.getOrderType() : null);
        copy.setApplicableOrderType(source.getApplicableOrderType());
        copy.setExcludeSubProcess(source.getExcludeSubProcess());
        copy.setExtensionFilter(source.getExtensionFilter());
        if (source.getHeaderFilters() != null && !source.getHeaderFilters().isEmpty()) {
            List<PageParam.HeaderFilter> normalized = new ArrayList<>(source.getHeaderFilters().size());
            for (PageParam.HeaderFilter filter : source.getHeaderFilters()) {
                if (filter == null) {
                    normalized.add(null);
                    continue;
                }
                PageParam.HeaderFilter cloned = new PageParam.HeaderFilter();
                cloned.setField(filter.getField());
                cloned.setValue(normalizeHeaderFilterValue(filter.getField(), filter.getValue()));
                normalized.add(cloned);
            }
            copy.setHeaderFilters(normalized);
        }
        return copy;
    }

    /** 将表头筛选输入值按列类型映射为数据库可比较值（非法枚举/数字映射为必然不命中哨兵）。 */
    private String normalizeHeaderFilterValue(String field, String raw) {
        String trimmed = StringUtils.trimToEmpty(raw);
        if (field == null) {
            return escapeLikeRaw(trimmed);
        }
        return switch (field) {
            case "nodeType" -> resolveEnumFilterValue(ApsNodeEntity.NodeType.values(), trimmed);
            case "orderType" -> "通用".equals(trimmed) ? HEADER_NULL_TOKEN
                    : resolveEnumFilterValue(ApsNodeEntity.OrderType.values(), trimmed);
            case "sourceType" -> resolveEnumFilterValue(ApsNodeEntity.SourceType.values(), trimmed);
            case "dateType" -> resolveEnumFilterValue(ApsNodeEntity.DateType.values(), trimmed);
            case "dateSource" -> resolveEnumFilterValue(ApsNodeEntity.DateSource.values(), trimmed);
            case "termType" -> resolveEnumFilterValue(ApsNodeEntity.TermType.values(), trimmed);
            case "materialSource" -> resolveEnumFilterValue(ApsNodeEntity.MaterialSource.values(), trimmed);
            case "mainMaterialFlag" -> resolveEnumFilterValue(ApsNodeEntity.MainMaterialFlag.values(), trimmed);
            case "processGroupType" -> resolveEnumFilterValue(ApsNodeEntity.ProcessGroupType.values(), trimmed);
            case "sendType" -> resolveEnumFilterValue(ApsNodeEntity.SendType.values(), trimmed);
            case "processMatchType" -> resolveEnumFilterValue(ApsNodeEntity.ProcessMatchType.values(), trimmed);
            case "finishPercentType" -> resolveEnumFilterValue(ApsNodeEntity.FinishPercentType.values(), trimmed);
            case "qtySource" -> resolveEnumFilterValue(ApsNodeEntity.QtySource.values(), trimmed);
            case "actualRateType" -> resolveEnumFilterValue(ApsNodeEntity.ActualRateType.values(), trimmed);
            case "handoverQtyType" -> resolveEnumFilterValue(ApsNodeEntity.HandoverQtyType.values(), trimmed);
            case "releaseStockType" -> resolveEnumFilterValue(ApsNodeEntity.ReleaseStockType.values(), trimmed);
            case "closeNeedQtyFlag", "onlineFlag", "manualFinishFlag",
                 "orderClosedFlag", "mergeFlag", "byFinishQtyFlag", "preciseTimeFlag" -> resolveFlagFilterValue(trimmed);
            case "externalId", "sortOrder" -> trimmed.matches("-?\\d{1,10}") ? trimmed : HEADER_NO_MATCH;
            case "reachRate", "fullCapacityRate", "previousDayRate" ->
                    trimmed.matches("\\d{1,8}(\\.\\d{1,4})?") ? trimmed : HEADER_NO_MATCH;
            default -> escapeLikeRaw(trimmed);
        };
    }

    /** 校验非负占比数值（最多 4 位小数，最大 9999.9999）。 */
    private void validateNonNegativeRate(BigDecimal value, String label, String action) {
        if (value == null) {
            return;
        }
        if (value.compareTo(BigDecimal.ZERO) < 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, label + "不能小于 0", action, label);
        }
        if (value.stripTrailingZeros().scale() > 4) {
            throw businessError(UserErrorCode.PARAM_ERROR, label + "最多保留 4 位小数", action, label);
        }
    }

    /** 校验新选加工厂处于启用态（已存在的历史关联保留允许停用态）。 */
    private void assertFactoriesEnabledForNew(List<Long> ids,
                                              Set<Long> retainedIds,
                                              Map<Long, PartnerArchiveEntity> factoryMap,
                                              String label,
                                              String action) {
        for (Long id : ids) {
            PartnerArchiveEntity factory = factoryMap.get(id);
            if (!retainedIds.contains(id)
                    && !Objects.equals(factory.getStatus(), PartnerArchiveEnum.STATUS_ENABLED)) {
                throw businessError(UserErrorCode.PARAM_ERROR, label + "包含已停用加工厂，不可新选", action, String.valueOf(id));
            }
        }
    }

    /** 校验全公司未删除生产节点名称唯一性（不受个人数据范围限制）。 */
    private void assertUniqueName(String name, Long excludeId, String action) {
        Long count = super.lambdaQuery()
                .eq(ApsNodeEntity::getName, name)
                .ne(excludeId != null, ApsNodeEntity::getId, excludeId)
                .count();
        if (count != null && count > 0) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "节点名称已存在", action, name);
        }
    }

    /** 由当前登录会话确定建档部门并校验其处于可写数据范围内。 */
    private Long creationDepartment(ResolvedDataScope scope) {
        RequestUser user = RequestUtil.getRequestUser();
        Long department = user == null ? null : user.getDepartmentId();
        if (department == null || department <= 0 || scope.kind() == ResolvedDataScope.Kind.NONE
                || (scope.kind() == ResolvedDataScope.Kind.DEPARTMENTS && !scope.departmentIds().contains(department))) {
            throw businessError(UserErrorCode.NO_PERMISSION, "当前部门不在可建档范围", "新建生产节点", String.valueOf(department));
        }
        return department;
    }

    /** 判断指定节点实体是否落入解析后的不可变数据范围。 */
    private boolean isWithinScope(ApsNodeEntity row, ResolvedDataScope scope) {
        if (row == null || scope == null || scope.kind() == null) {
            return false;
        }
        return switch (scope.kind()) {
            case ALL -> true;
            case SELF -> scope.userId() != null && Objects.equals(row.getCreateBy(), scope.userId());
            case DEPARTMENTS -> scope.departmentIds() != null && scope.departmentIds().contains(row.getDepartmentId());
            case SELF_OR_DEPARTMENTS -> (scope.userId() != null && Objects.equals(row.getCreateBy(), scope.userId()))
                    || (scope.departmentIds() != null && scope.departmentIds().contains(row.getDepartmentId()));
            default -> false;
        };
    }

    /** 判断调序附带视图参数是否存在自定义表头排序或过滤条件。 */
    private boolean hasCustomSortOrFilter(ApsNodeQueryDTO query) {
        if (StringUtils.isNotBlank(query.getName())
                || query.getOrderType() != null
                || query.getApplicableOrderType() != null
                || Boolean.TRUE.equals(query.getExcludeSubProcess())
                || StringUtils.isNotBlank(query.getExtensionFilter())) {
            return true;
        }
        if (query.getHeaderSort() != null && StringUtils.isNotBlank(query.getHeaderSort().getField())) {
            return true;
        }
        return query.getHeaderFilters() != null && !query.getHeaderFilters().isEmpty();
    }

    /** 解析数据来源编码，非空但不在 53 种枚举内时抛出参数错误。 */
    private ApsNodeEntity.SourceType resolveSourceType(Integer raw, String action) {
        if (raw == null) {
            return null;
        }
        ApsNodeEntity.SourceType found = ApsNodeEntity.SourceType.fromValue(raw);
        if (found == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "数据来源取值不合法", action, String.valueOf(raw));
        }
        return found;
    }

    /** 校验来源切换时待清除字段的修改权，缺权返回 30005。 */
    private void requireClearPermission(String fieldCode) {
        fieldAccess.requireEdit(ApsNodeEntity.RESOURCE, fieldCode);
    }

    /** 判断当前用户是否具备本资源指定字段修改权。 */
    private boolean canEditField(String fieldCode) {
        return fieldAccess.canEdit(ApsNodeEntity.RESOURCE, fieldCode);
    }

    /** 判断指定属性是否在本次编辑请求体中被客户端显式提交。 */
    private boolean isPropertySubmitted(ApsNodeUpdateDTO input, String propertyName) {
        return fieldAccess.submitted(input, propertyName);
    }

    /** 校验当前执行身份具备指定跨模块操作权限（超管默认拥有）。 */
    private void requireOperationPermission(String permissionCode, String message, String action, String key) {
        if (!hasOperationPermission(permissionCode)) {
            throw businessError(UserErrorCode.NO_PERMISSION, message, action, key);
        }
    }

    /** 判断当前执行身份是否具备指定操作权限码。 */
    private boolean hasOperationPermission(String permissionCode) {
        RequestUser user = RequestUtil.getRequestUser();
        if (user != null && Boolean.TRUE.equals(user.getAdministratorFlag())) {
            return true;
        }
        UserPermission perm = RequestUtil.getUserPermission();
        return perm != null && perm.getPermissionList() != null && perm.getPermissionList().contains(permissionCode);
    }

    /** 在事务提交后发布数据变更审计事件（无事务时立即发布）。 */
    private void publishAuditEventAfterCommit(Long targetId,
                                              DataChangeLogActionEnum action,
                                              String operation,
                                              List<AuditFieldChange> changes) {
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
                DataChangeLogBusinessTypeEnum.APS_NODE_VALUE,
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

    /** 按顺序将主键集合映射为已加载名称列表。 */
    private List<String> mapNames(List<Long> ids, Map<Long, String> nameMap) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        List<String> names = new ArrayList<>(ids.size());
        for (Long id : ids) {
            String name = nameMap.get(id);
            if (name != null) {
                names.add(name);
            }
        }
        return names;
    }

    /** 格式化生产工序名称（停用态附带停用标注）。 */
    private String formatOperationName(ProcessOperationEntity proc) {
        if (proc.getName() == null) {
            return null;
        }
        return Objects.equals(proc.getStatus(), ProcessEnums.EnableStatus.DISABLED.getValue())
                ? proc.getName() + DISABLED_SUFFIX : proc.getName();
    }

    /** 仅当字段值实际变化时写入更新 Wrapper。 */
    private <V> void setDiff(LambdaUpdateWrapper<ApsNodeEntity> wrapper,
                             V before,
                             V after,
                             SFunction<ApsNodeEntity, V> column) {
        if (!Objects.equals(before, after)) {
            wrapper.set(column, after);
        }
    }

    /** 十进制数值等值比较（忽略尾随零差异）。 */
    private boolean decimalEquals(BigDecimal left, BigDecimal right) {
        if (left == null && right == null) {
            return true;
        }
        if (left == null || right == null) {
            return false;
        }
        return left.compareTo(right) == 0;
    }

    /** 将可空 0/1 标志规整为 0 或 1。 */
    private int defaultFlag(Integer value) {
        return value == null ? ApsNodeEntity.FLAG_NO : value;
    }

    /** 保留首次出现顺序去重并剔除空值。 */
    private List<Long> deduplicateIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LinkedHashSet<Long> set = new LinkedHashSet<>(ids.size());
        for (Long id : ids) {
            if (id != null && id > 0) {
                set.add(id);
            }
        }
        return new ArrayList<>(set);
    }

    /** 将枚举编码或中文描述解析为编码字符串，不命中返回哨兵值。 */
    private String resolveEnumFilterValue(BaseEnum[] values, String trimmed) {
        for (BaseEnum item : values) {
            String code = String.valueOf(item.getValue());
            if (code.equals(trimmed) || trimmed.equals(item.getDesc())) {
                return code;
            }
        }
        return HEADER_NO_MATCH;
    }

    /** 将布尔开关文字或 0/1 解析为标准值字符串。 */
    private String resolveFlagFilterValue(String trimmed) {
        if ("1".equals(trimmed) || TEXT_YES.equals(trimmed)) {
            return "1";
        }
        if ("0".equals(trimmed) || TEXT_NO.equals(trimmed)) {
            return "0";
        }
        return HEADER_NO_MATCH;
    }

    /** 转义 LIKE 模糊查询通配符并归一化空白。 */
    private String escapeLikeTerm(String raw) {
        String trimmed = StringUtils.stripToNull(raw);
        return trimmed == null ? null : escapeLikeRaw(trimmed);
    }

    /** 转义反斜杠、百分号与下划线通配符。 */
    private String escapeLikeRaw(String raw) {
        if (raw == null) {
            return null;
        }
        return raw.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    /** 格式化布尔标志为导出可读文本。 */
    private String formatYesNo(Integer flag) {
        if (flag == null) {
            return "";
        }
        return flag == ApsNodeEntity.FLAG_YES ? TEXT_YES : TEXT_NO;
    }

    /** 格式化高精度小数为去除尾随无效零的纯数字文本。 */
    private String formatDecimal(BigDecimal value) {
        return value == null ? "" : value.stripTrailingZeros().toPlainString();
    }

    /** 格式化集合文本为顿号分隔串。 */
    private String joinTexts(List<String> list) {
        return list == null || list.isEmpty() ? "" : String.join(JOIN_SEPARATOR, list);
    }

    /** 按平台标准格式输出时间文本。 */
    private String formatDateTime(LocalDateTime time) {
        return time == null ? "" : DateUtil.format(time, DateFormatterEnum.YMD_HMS);
    }

    /** 构造业务异常并按项目统一日志格式输出错误日志。 */
    private BusinessException businessError(UserErrorCode code, String msg, String action, String keyValue) {
        BusinessException ex = new BusinessException(code, msg);
        log.error("{} - {}, target: {}", BIZ_NAME, action, keyValue, ex);
        return ex;
    }
}
