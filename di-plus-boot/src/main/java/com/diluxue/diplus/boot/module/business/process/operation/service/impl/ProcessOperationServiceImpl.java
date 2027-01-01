package com.diluxue.diplus.boot.module.business.process.operation.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.DateFormatterEnum;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.context.AuditContext;
import com.diluxue.diplus.base.module.support.audit.context.AuditContextHolder;
import com.diluxue.diplus.base.module.support.audit.event.AuditChangeSourceTypeEnum;
import com.diluxue.diplus.base.module.support.audit.event.AuditFieldChange;
import com.diluxue.diplus.base.module.support.audit.event.DataChangeAuditEventCommand;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.datachangelog.domain.vo.DataChangeLogVO;
import com.diluxue.diplus.boot.module.business.aps.node.dao.ApsNodeDao;
import com.diluxue.diplus.boot.module.business.process.category.dao.ProcessCategoryDao;
import com.diluxue.diplus.boot.module.business.process.category.domain.entity.ProcessCategoryEntity;
import com.diluxue.diplus.boot.module.business.process.category.service.ProcessCategoryService;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import com.diluxue.diplus.boot.module.business.process.group.dao.ProcessGroupDao;
import com.diluxue.diplus.boot.module.business.process.group.domain.entity.ProcessGroupEntity;
import com.diluxue.diplus.boot.module.business.process.operation.dao.ProcessOperationDao;
import com.diluxue.diplus.boot.module.business.process.operation.dao.ProcessOperationPartDao;
import com.diluxue.diplus.boot.module.business.process.operation.domain.bo.ProcessOperationPreparedBO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.dto.ProcessOperationAddDTO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.dto.ProcessOperationBatchDTO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.dto.ProcessOperationOrderMoveDTO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.dto.ProcessOperationUpdateDTO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.dto.query.ProcessOperationQueryDTO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.entity.ProcessOperationEntity;
import com.diluxue.diplus.boot.module.business.process.operation.domain.entity.ProcessOperationPartEntity;
import com.diluxue.diplus.boot.module.business.process.operation.domain.vo.ProcessOperationExcelVO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.vo.ProcessOperationLogVO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.vo.ProcessOperationPartItemVO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.vo.ProcessOperationVO;
import com.diluxue.diplus.boot.module.business.process.operation.service.ProcessOperationService;
import com.diluxue.diplus.boot.module.business.process.part.dao.ProcessPartDao;
import com.diluxue.diplus.boot.module.business.process.part.domain.entity.ProcessPartEntity;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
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
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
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
 * 工序档案核心业务服务实现。
 *
 * <p>集中实现工序主档全量无数据权限同源分页（复用于部位右侧反查）、详情、自动发 PO 码、
 * 服务端只读工序单价计算、四标志互斥、同分类同组组末唯一、{@code process_operation_part} 唯一事实源有序维护、
 * 单级审核锁定、批量启停/移类/调序/前置工序生成、删前四重核验、19 列同步导入单事务保存及 CURRENT/ALL 导出。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProcessOperationServiceImpl extends ServiceImpl<ProcessOperationDao, ProcessOperationEntity>
        implements ProcessOperationService {
    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.system.design.PageDesignService pageFields;

    @jakarta.annotation.Resource
    private ApsNodeDao apsNodeDao;


    /** 日志归属业务名称常量。 */
    private static final String BIZ_NAME = "工序档案";

    /** 系统用户资源标识与姓名字段标识。 */
    private static final String RESOURCE_SYSTEM_USER = "systemUser";
    private static final String FIELD_REAL_NAME = "realName";

    /** 字段权限标识常量。 */
    private static final String FIELD_CATEGORY_ID = "categoryId";
    private static final String FIELD_GROUP_ID = "groupId";
    private static final String FIELD_CODE = "code";
    private static final String FIELD_NAME = "name";
    private static final String FIELD_PART_IDS = "partIds";
    private static final String FIELD_PRE_OPERATION_ID = "preOperationId";
    private static final String FIELD_SORT_ORDER = "sortOrder";
    private static final String FIELD_STATUS = "status";
    private static final String FIELD_CHECK_BY = "checkBy";

    /** 表头枚举或数值筛选无法匹配合法取值时的必然无命中哨兵值。 */
    static final String HEADER_NO_MATCH = "__NO_MATCH__";

    /** 导出布尔值文字。 */
    private static final String TEXT_YES = "是";
    private static final String TEXT_NO = "否";

    private final FieldAccess fieldAccess;
    /** 删除工序档案时保护制单工序历史，独立于当前用户的制单查询范围。 */
    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.business.mps.dao.MpsStepDao mpsSteps;
    private final BizNoUtil bizNoUtil;
    private final UserService userService;
    private final UserDao userDao;
    private final ProcessCategoryService processCategoryService;
    private final ProcessCategoryDao processCategoryDao;
    private final ProcessGroupDao processGroupDao;
    private final ProcessPartDao processPartDao;
    private final ProcessOperationPartDao processOperationPartDao;
    private final DataChangeLogDao dataChangeLogDao;
    private final AuditEventPublisher auditEventPublisher;

    /**
     * 同源分页查询工序档案（复用于部位档案右侧按 partId 只读反查）。
     *
     * <p>执行流程：步骤一 -> 规整查询条件并校验静态表头白名单与字段查看权 ->
     * 步骤二 -> 若选中分类且 includeChildren=true 则展开子孙分类 ID 集合 ->
     * 步骤三 -> 执行分页 SQL，批量组装分类/工序组/部位/前置工序码名与审计/审核人姓名后返回。</p>
     *
     * @param query 分页、筛选及排序参数
     * @return 工序分页视图结果
     */
    @Override
    public PageResult<ProcessOperationVO> queryPage(ProcessOperationQueryDTO query) {
        ProcessOperationQueryDTO safeQuery = prepareSafeQuery(query);
        log.info("{} - 分页查询工序档案, pageNum: {}", BIZ_NAME, safeQuery.getPageNum());
        List<Long> categoryIds = resolveCategoryFilterIds(safeQuery.getCategoryId(), safeQuery.getIncludeChildren());
        Page<?> page = PageUtil.convert2PageQuery(safeQuery);
        safeQuery.prepareFilters(pageFields, "processOperation", query==null ? null : query.getExtensionFilter());
        List<ProcessOperationVO> rows = super.baseMapper.queryPage(page, safeQuery, categoryIds);
        enrichViews(rows, false);
        return PageUtil.convert2PageResult(page, rows);
    }

    /**
     * 查询单条工序档案详情。
     *
     * <p>执行流程：步骤一 -> 校验主键并查询未删除实体 ->
     * 步骤二 -> 转换为视图并批量填充关联分类/工序组/部位有序明细/前置工序及审计审核人姓名（管理员详情保留 ID）。</p>
     *
     * @param id 工序主键 ID
     * @return 工序详情视图
     */
    @Override
    public ProcessOperationVO queryDetail(Long id) {
        if (id == null || id <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "工序 ID 不合法", "查询详情", String.valueOf(id));
        }
        log.info("{} - 查询工序详情, operationId: {}", BIZ_NAME, id);
        ProcessOperationEntity entity = super.getById(id);
        if (entity == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "工序档案不存在", "查询详情", String.valueOf(id));
        }
        ProcessOperationVO vo = BeanUtil.copy(entity, ProcessOperationVO.class);
        enrichViews(List.of(vo), true);
        return vo;
    }

    /**
     * 新建工序档案（留空发 PO 码，服务端计算只读工序单价，写入唯一部位关联表）。
     *
     * <p>执行流程：步骤一 -> 规范化名称与编码（留空发 PO 码） ->
     * 步骤二 -> 校验分类、工序组、前置工序、四标志互斥、同分类同组组末唯一、编码唯一及启用部位集合 ->
     * 步骤三 -> 服务端精确计算 operationPrice，赋予默认启停/未审及 18 项标志默认值 ->
     * 步骤四 -> 写入主档并同步有序写入 process_operation_part，返回雪花主键 ID。</p>
     *
     * @param input 经过字段权限过滤的新增请求参数
     * @return 新建工序主键 ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(
            businessType = DataChangeLogBusinessTypeEnum.PROCESS_OPERATION_VALUE,
            action = DataChangeLogActionEnum.INSERT,
            targetDataId = "#result",
            operation = "新建工序档案"
    )
    public Long create(ProcessOperationAddDTO input) {
        String name = StringUtils.stripToNull(input.getName());
        if (name == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "工序名称不能为空", "新建工序", "blank");
        }
        String rawCode = StringUtils.stripToNull(input.getCode());
        boolean autoGenerated = rawCode == null;
        String finalCode = autoGenerated ? bizNoUtil.generateOrderNo(BizOrderTypeEnum.PROCESS_OPERATION) : rawCode;

        log.info("{} - 新建工序开始, code: {}", BIZ_NAME, finalCode);
        // 锁检所属分类与工序组有效存在
        assertCategoryAndGroupExist(input.getCategoryId(), input.getGroupId(), "新建工序");
        assertUniqueCode(finalCode, null, "新建工序");
        assertValidPreOperation(null, input.getPreOperationId(), "新建工序");

        // 校验四标志互斥与同分类同组组末唯一
        int isWholeBed = flagOrDefault(input.getIsWholeBedComplete(), ProcessEnums.FLAG_NO);
        int isWholeOrder = flagOrDefault(input.getIsWholeOrderComplete(), ProcessEnums.FLAG_NO);
        int isBigPkg = flagOrDefault(input.getIsBigPackage(), ProcessEnums.FLAG_NO);
        int isCut = flagOrDefault(input.getIsCut(), ProcessEnums.FLAG_NO);
        assertFourFlagsMutex(isWholeBed, isWholeOrder, isBigPkg, isCut, "新建工序");

        int isGroupLast = flagOrDefault(input.getIsGroupLast(), ProcessEnums.FLAG_NO);
        if (isGroupLast == ProcessEnums.FLAG_YES) {
            assertUniqueGroupLast(input.getCategoryId(), input.getGroupId(), null, "新建工序");
        }

        // 新增仅允许未删除且启用态的部位档案
        List<Long> partIds = deduplicateIds(input.getPartIds());
        assertPartsExistAndEnabled(partIds, Set.of(), "新建工序");

        Integer sortOrder = input.getSortOrder();
        if (sortOrder == null) {
            Integer maxSort = super.baseMapper.selectMaxSortOrder(input.getCategoryId());
            sortOrder = (maxSort == null ? 0 : maxSort) + 1;
        }

        ProcessOperationEntity entity = new ProcessOperationEntity();
        entity.setCategoryId(input.getCategoryId());
        entity.setGroupId(input.getGroupId());
        entity.setCode(finalCode);
        entity.setAutoCode(autoGenerated ? ProcessEnums.FLAG_YES : ProcessEnums.FLAG_NO);
        entity.setName(name);
        entity.setNameEn(StringUtils.stripToNull(input.getNameEn()));
        entity.setNameTw(StringUtils.stripToNull(input.getNameTw()));
        entity.setNameVi(StringUtils.stripToNull(input.getNameVi()));
        entity.setNameJa(StringUtils.stripToNull(input.getNameJa()));
        entity.setOperationMark(StringUtils.stripToNull(input.getOperationMark()));
        entity.setBenchmarkPrice(input.getBenchmarkPrice());
        entity.setWorkHours(input.getWorkHours());
        // 服务端精确计算只读工序单价（基准单价 × 工时，HALF_UP 保留 4 位，任一空则 NULL）
        entity.setOperationPrice(calculateOperationPrice(input.getBenchmarkPrice(), input.getWorkHours()));
        entity.setPrice(input.getPrice());
        entity.setDozenPrice(input.getDozenPrice());
        entity.setInputPriceType(input.getInputPriceType() == null
                ? ProcessEnums.InputPriceType.INPUT_UNIT_PRICE.getValue() : input.getInputPriceType());
        entity.setCraft(StringUtils.stripToNull(input.getCraft()));
        entity.setCraftEn(StringUtils.stripToNull(input.getCraftEn()));
        entity.setProcessDesc(StringUtils.stripToNull(input.getProcessDesc()));
        entity.setPreOperationId(input.getPreOperationId());
        entity.setSendType(input.getSendType());
        entity.setGroupCompletion(StringUtils.stripToNull(input.getGroupCompletion()));
        entity.setQtySource(input.getQtySource());
        entity.setSeamAllowance(input.getSeamAllowance());
        entity.setUsingNeedle(input.getUsingNeedle());
        entity.setNeedleCount(StringUtils.stripToNull(input.getNeedleCount()));
        entity.setUpperBottomThread(StringUtils.stripToNull(input.getUpperBottomThread()));
        entity.setIsGroupLast(isGroupLast);
        entity.setIsInspect(flagOrDefault(input.getIsInspect(), ProcessEnums.FLAG_NO));
        entity.setIsWholeBedComplete(isWholeBed);
        entity.setIsWholeOrderComplete(isWholeOrder);
        entity.setIsCut(isCut);
        entity.setIsKeyOperation(flagOrDefault(input.getIsKeyOperation(), ProcessEnums.FLAG_NO));
        entity.setIsFinalOperation(flagOrDefault(input.getIsFinalOperation(), ProcessEnums.FLAG_NO));
        entity.setIsOffline(flagOrDefault(input.getIsOffline(), ProcessEnums.FLAG_NO));
        entity.setIsMatchingCut(flagOrDefault(input.getIsMatchingCut(), ProcessEnums.FLAG_NO));
        entity.setIsDefaultOperation(flagOrDefault(input.getIsDefaultOperation(), ProcessEnums.FLAG_YES));
        entity.setIsKnitting(flagOrDefault(input.getIsKnitting(), ProcessEnums.FLAG_NO));
        entity.setIsBigPackage(isBigPkg);
        entity.setIsOnline(flagOrDefault(input.getIsOnline(), ProcessEnums.FLAG_NO));
        entity.setIsEditPrice(flagOrDefault(input.getIsEditPrice(), ProcessEnums.FLAG_YES));
        entity.setIsGstIssued(flagOrDefault(input.getIsGstIssued(), ProcessEnums.FLAG_NO));
        entity.setHasVideo(flagOrDefault(input.getHasVideo(), ProcessEnums.FLAG_NO));
        entity.setIsSpecial(flagOrDefault(input.getIsSpecial(), ProcessEnums.FLAG_NO));
        entity.setIsGenerateFabricOut(flagOrDefault(input.getIsGenerateFabricOut(), ProcessEnums.FLAG_NO));
        entity.setSortOrder(sortOrder);
        entity.setStatus(ProcessEnums.EnableStatus.ENABLED.getValue());
        entity.setCheckState(ProcessEnums.CheckState.UNCHECKED.getValue());
        entity.setRemark(StringUtils.stripToNull(input.getRemark()));
        entity.setVersion(0);
        entity.setDeleted(DeletedEnum.NOT_DELETED.getValue());

        RequestUtil.verifyCurrentSession();
        try {
            super.save(entity);
        } catch (DuplicateKeyException duplicate) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "工序编码重复或同分类同工序组已存在组末工序", "新建工序", finalCode);
        }
        // 按选择顺序写入唯一事实源关系表 process_operation_part
        if (!partIds.isEmpty()) {
            syncOperationParts(entity.getId(), partIds);
        }
        log.info("{} - 新建工序成功, operationId: {}", BIZ_NAME, entity.getId());
        var createdId = entity.getId();
        pageFields.save("processOperation",Long.valueOf(createdId),input.getExtensions(),true);
        return createdId;
    }

    /**
     * 编辑工序档案（已审核锁定、差异合并、编码唯一性、服务端重算工序单价与同步部位关联）。
     *
     * <p>执行流程：步骤一 -> 悲观锁行校验版本与未审核状态 ->
     * 步骤二 -> 读取现有关联部位并与锁后原值构造同型更新 DTO，执行 fieldAccess.merge ->
     * 步骤三 -> 校验编码唯一性、分类/工序组/前置工序、四标志互斥、组末唯一与新增部位启用态 ->
     * 步骤四 -> 服务端重算 operationPrice，仅提交差异列及变更的部位关联（无变化直接返回）。</p>
     *
     * @param input 经过字段权限过滤的编辑请求参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(
            businessType = DataChangeLogBusinessTypeEnum.PROCESS_OPERATION_VALUE,
            action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#args[0].id",
            operation = "编辑工序档案"
    )
    public void update(ProcessOperationUpdateDTO input) {
        log.info("{} - 编辑工序开始, operationId: {}", BIZ_NAME, input.getId());
        ProcessOperationEntity current = lockAndCheckVersion(input.getId(), input.getVersion(), "编辑工序");
        assertUnchecked(current, "编辑工序");

        // 读取当前有序部位关联用于差异比较与历史停用部位保护
        List<Long> currentPartIds = listActivePartIdsByOperationId(current.getId());
        ProcessOperationUpdateDTO original = BeanUtil.copy(current, ProcessOperationUpdateDTO.class);
        original.setPartIds(currentPartIds);
        ProcessOperationUpdateDTO merged = fieldAccess.merge(original, input);

        String nextCode = StringUtils.stripToNull(merged.getCode());
        String nextName = StringUtils.stripToNull(merged.getName());
        if (nextCode == null || nextName == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "工序编码和名称不能为空", "编辑工序", String.valueOf(current.getId()));
        }
        if (merged.getCategoryId() == null || merged.getGroupId() == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "所属分类和所属工序组不能为空", "编辑工序", String.valueOf(current.getId()));
        }
        if (!Objects.equals(current.getCategoryId(), merged.getCategoryId())
                || !Objects.equals(current.getGroupId(), merged.getGroupId())) {
            assertCategoryAndGroupExist(merged.getCategoryId(), merged.getGroupId(), "编辑工序");
        }
        if (!Objects.equals(current.getCode(), nextCode)) {
            assertUniqueCode(nextCode, current.getId(), "编辑工序");
        }
        if (!Objects.equals(current.getPreOperationId(), merged.getPreOperationId())) {
            assertValidPreOperation(current.getId(), merged.getPreOperationId(), "编辑工序");
        }

        int nextWholeBed = flagOrDefault(merged.getIsWholeBedComplete(), current.getIsWholeBedComplete());
        int nextWholeOrder = flagOrDefault(merged.getIsWholeOrderComplete(), current.getIsWholeOrderComplete());
        int nextBigPkg = flagOrDefault(merged.getIsBigPackage(), current.getIsBigPackage());
        int nextCut = flagOrDefault(merged.getIsCut(), current.getIsCut());
        assertFourFlagsMutex(nextWholeBed, nextWholeOrder, nextBigPkg, nextCut, "编辑工序");

        int nextGroupLast = flagOrDefault(merged.getIsGroupLast(), current.getIsGroupLast());
        if (nextGroupLast == ProcessEnums.FLAG_YES) {
            assertUniqueGroupLast(merged.getCategoryId(), merged.getGroupId(), current.getId(), "编辑工序");
        }

        // 编辑未显式提交 partIds 时保留原部位关联；显式提交时保护已有停用旧部位可保留、新增项须启用
        boolean partsSubmitted = fieldAccess.submitted(input, FIELD_PART_IDS);
        List<Long> nextPartIds = partsSubmitted ? deduplicateIds(merged.getPartIds()) : currentPartIds;
        boolean partsChanged = partsSubmitted && !Objects.equals(currentPartIds, nextPartIds);
        if (partsChanged) {
            assertPartsExistAndEnabled(nextPartIds, new HashSet<>(currentPartIds), "编辑工序");
        }

        // 重算只读工序单价
        BigDecimal nextOperationPrice = calculateOperationPrice(merged.getBenchmarkPrice(), merged.getWorkHours());

        LambdaUpdateWrapper<ProcessOperationEntity> wrapper = Wrappers.lambdaUpdate(ProcessOperationEntity.class)
                .eq(ProcessOperationEntity::getId, current.getId())
                .eq(ProcessOperationEntity::getCheckState, ProcessEnums.CheckState.UNCHECKED.getValue());
        wrapper.set(!Objects.equals(current.getCategoryId(), merged.getCategoryId()), ProcessOperationEntity::getCategoryId, merged.getCategoryId());
        wrapper.set(!Objects.equals(current.getGroupId(), merged.getGroupId()), ProcessOperationEntity::getGroupId, merged.getGroupId());
        if (!Objects.equals(current.getCode(), nextCode)) {
            wrapper.set(ProcessOperationEntity::getCode, nextCode).set(ProcessOperationEntity::getAutoCode, ProcessEnums.FLAG_NO);
        }
        wrapper.set(!Objects.equals(current.getName(), nextName), ProcessOperationEntity::getName, nextName);
        setTextDiff(wrapper, current.getNameEn(), merged.getNameEn(), ProcessOperationEntity::getNameEn);
        setTextDiff(wrapper, current.getNameTw(), merged.getNameTw(), ProcessOperationEntity::getNameTw);
        setTextDiff(wrapper, current.getNameVi(), merged.getNameVi(), ProcessOperationEntity::getNameVi);
        setTextDiff(wrapper, current.getNameJa(), merged.getNameJa(), ProcessOperationEntity::getNameJa);
        setTextDiff(wrapper, current.getOperationMark(), merged.getOperationMark(), ProcessOperationEntity::getOperationMark);
        wrapper.set(!decimalEquals(current.getBenchmarkPrice(), merged.getBenchmarkPrice()),
                ProcessOperationEntity::getBenchmarkPrice, merged.getBenchmarkPrice());
        wrapper.set(!decimalEquals(current.getOperationPrice(), nextOperationPrice),
                ProcessOperationEntity::getOperationPrice, nextOperationPrice);
        wrapper.set(!decimalEquals(current.getPrice(), merged.getPrice()), ProcessOperationEntity::getPrice, merged.getPrice());
        wrapper.set(!decimalEquals(current.getDozenPrice(), merged.getDozenPrice()),
                ProcessOperationEntity::getDozenPrice, merged.getDozenPrice());
        wrapper.set(!decimalEquals(current.getWorkHours(), merged.getWorkHours()),
                ProcessOperationEntity::getWorkHours, merged.getWorkHours());
        Integer nextInputPriceType = merged.getInputPriceType() == null ? current.getInputPriceType() : merged.getInputPriceType();
        wrapper.set(!Objects.equals(current.getInputPriceType(), nextInputPriceType),
                ProcessOperationEntity::getInputPriceType, nextInputPriceType);
        setTextDiff(wrapper, current.getCraft(), merged.getCraft(), ProcessOperationEntity::getCraft);
        setTextDiff(wrapper, current.getCraftEn(), merged.getCraftEn(), ProcessOperationEntity::getCraftEn);
        setTextDiff(wrapper, current.getProcessDesc(), merged.getProcessDesc(), ProcessOperationEntity::getProcessDesc);
        wrapper.set(!Objects.equals(current.getPreOperationId(), merged.getPreOperationId()),
                ProcessOperationEntity::getPreOperationId, merged.getPreOperationId());
        wrapper.set(!Objects.equals(current.getSendType(), merged.getSendType()),
                ProcessOperationEntity::getSendType, merged.getSendType());
        setTextDiff(wrapper, current.getGroupCompletion(), merged.getGroupCompletion(), ProcessOperationEntity::getGroupCompletion);
        wrapper.set(!Objects.equals(current.getQtySource(), merged.getQtySource()),
                ProcessOperationEntity::getQtySource, merged.getQtySource());
        wrapper.set(!decimalEquals(current.getSeamAllowance(), merged.getSeamAllowance()),
                ProcessOperationEntity::getSeamAllowance, merged.getSeamAllowance());
        wrapper.set(!Objects.equals(current.getUsingNeedle(), merged.getUsingNeedle()),
                ProcessOperationEntity::getUsingNeedle, merged.getUsingNeedle());
        setTextDiff(wrapper, current.getNeedleCount(), merged.getNeedleCount(), ProcessOperationEntity::getNeedleCount);
        setTextDiff(wrapper, current.getUpperBottomThread(), merged.getUpperBottomThread(), ProcessOperationEntity::getUpperBottomThread);
        wrapper.set(!Objects.equals(current.getIsGroupLast(), nextGroupLast), ProcessOperationEntity::getIsGroupLast, nextGroupLast);
        setFlagDiff(wrapper, current.getIsInspect(), merged.getIsInspect(), ProcessOperationEntity::getIsInspect);
        wrapper.set(!Objects.equals(current.getIsWholeBedComplete(), nextWholeBed), ProcessOperationEntity::getIsWholeBedComplete, nextWholeBed);
        wrapper.set(!Objects.equals(current.getIsWholeOrderComplete(), nextWholeOrder), ProcessOperationEntity::getIsWholeOrderComplete, nextWholeOrder);
        wrapper.set(!Objects.equals(current.getIsCut(), nextCut), ProcessOperationEntity::getIsCut, nextCut);
        setFlagDiff(wrapper, current.getIsKeyOperation(), merged.getIsKeyOperation(), ProcessOperationEntity::getIsKeyOperation);
        setFlagDiff(wrapper, current.getIsFinalOperation(), merged.getIsFinalOperation(), ProcessOperationEntity::getIsFinalOperation);
        setFlagDiff(wrapper, current.getIsOffline(), merged.getIsOffline(), ProcessOperationEntity::getIsOffline);
        setFlagDiff(wrapper, current.getIsMatchingCut(), merged.getIsMatchingCut(), ProcessOperationEntity::getIsMatchingCut);
        setFlagDiff(wrapper, current.getIsDefaultOperation(), merged.getIsDefaultOperation(), ProcessOperationEntity::getIsDefaultOperation);
        setFlagDiff(wrapper, current.getIsKnitting(), merged.getIsKnitting(), ProcessOperationEntity::getIsKnitting);
        wrapper.set(!Objects.equals(current.getIsBigPackage(), nextBigPkg), ProcessOperationEntity::getIsBigPackage, nextBigPkg);
        setFlagDiff(wrapper, current.getIsOnline(), merged.getIsOnline(), ProcessOperationEntity::getIsOnline);
        setFlagDiff(wrapper, current.getIsEditPrice(), merged.getIsEditPrice(), ProcessOperationEntity::getIsEditPrice);
        setFlagDiff(wrapper, current.getIsGstIssued(), merged.getIsGstIssued(), ProcessOperationEntity::getIsGstIssued);
        setFlagDiff(wrapper, current.getHasVideo(), merged.getHasVideo(), ProcessOperationEntity::getHasVideo);
        setFlagDiff(wrapper, current.getIsSpecial(), merged.getIsSpecial(), ProcessOperationEntity::getIsSpecial);
        setFlagDiff(wrapper, current.getIsGenerateFabricOut(), merged.getIsGenerateFabricOut(), ProcessOperationEntity::getIsGenerateFabricOut);
        Integer nextSortOrder = merged.getSortOrder() == null ? current.getSortOrder() : merged.getSortOrder();
        wrapper.set(!Objects.equals(current.getSortOrder(), nextSortOrder), ProcessOperationEntity::getSortOrder, nextSortOrder);
        setTextDiff(wrapper, current.getRemark(), merged.getRemark(), ProcessOperationEntity::getRemark);

        boolean mainChanged = StringUtils.isNotBlank(wrapper.getSqlSet());
        // 共享本次锁定的主记录与版本，扩展值变化也须推进主版本。
        boolean extensionsChanged = input.getExtensions() != null
                && pageFields.save("processOperation", input.getId(), input.getExtensions(), false);
        if (!mainChanged && !partsChanged && !extensionsChanged) {
            return;
        }

        RequestUtil.verifyCurrentSession();
        // 即使仅关联部位变化，也通过更新主表版本号推进乐观锁与更新时间，确保并发编辑感知
        if (!mainChanged) {
            wrapper.set(ProcessOperationEntity::getRemark, current.getRemark());
        }
        ProcessOperationEntity patch = new ProcessOperationEntity();
        patch.setVersion(current.getVersion());
        try {
            if (!super.update(patch, wrapper)) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "工序数据已变更或已被审核，请刷新后重试",
                        "编辑工序", String.valueOf(current.getId()));
            }
        } catch (DuplicateKeyException duplicate) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "工序编码重复或同分类同工序组已存在组末工序",
                    "编辑工序", String.valueOf(current.getId()));
        }
        if (partsChanged) {
            syncOperationParts(current.getId(), nextPartIds);
        }
        log.info("{} - 编辑工序成功, operationId: {}", BIZ_NAME, current.getId());
    }

    /**
     * 批量启用或停用工序档案（停用态才可启用、启用态才可停用，任一不符整批拒绝，不改变审核状态）。
     *
     * <p>执行流程：步骤一 -> 校验 status 字段修改权与批量定位项 ->
     * 步骤二 -> 按主键升序悲观锁定全部目标并核验版本与前置状态 ->
     * 步骤三 -> 带前置状态与版本号条件更新并投递提交后审计事件。</p>
     *
     * @param input        批量定位参数
     * @param targetStatus 目标启停状态（0 停用、1 启用）
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(ProcessOperationBatchDTO input, int targetStatus) {
        fieldAccess.requireEdit(ProcessEnums.RESOURCE_PROCESS_OPERATION, FIELD_STATUS);
        boolean enable = targetStatus == ProcessEnums.EnableStatus.ENABLED.getValue();
        int expectedStatus = enable ? ProcessEnums.EnableStatus.DISABLED.getValue() : ProcessEnums.EnableStatus.ENABLED.getValue();
        String action = enable ? "启用工序档案" : "停用工序档案";

        Map<Long, Integer> versionById = extractUniqueItems(input, action);
        List<Long> sortedIds = versionById.keySet().stream().sorted().toList();
        log.info("{} - {}开始, count: {}", BIZ_NAME, action, sortedIds.size());

        List<ProcessOperationEntity> locked = super.baseMapper.selectByIdsForUpdate(sortedIds);
        if (locked.size() != sortedIds.size()) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "存在已删除或不存在的工序，请刷新后重试", action, String.valueOf(sortedIds.size()));
        }
        Map<Long, ProcessOperationEntity> byId = locked.stream()
                .collect(Collectors.toMap(ProcessOperationEntity::getId, Function.identity()));

        for (Long id : sortedIds) {
            ProcessOperationEntity row = byId.get(id);
            if (!Objects.equals(row.getVersion(), versionById.get(id))) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "工序数据已变更，请刷新后重试", action, String.valueOf(id));
            }
            if (!Objects.equals(row.getStatus(), expectedStatus)) {
                throw businessError(UserErrorCode.PARAM_ERROR,
                        enable ? "仅停用态工序允许启用，批内存在非停用记录" : "仅启用态工序允许停用，批内存在非启用记录",
                        action, String.valueOf(id));
            }
        }

        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        for (Long id : sortedIds) {
            ProcessOperationEntity row = byId.get(id);
            int affected = super.baseMapper.updateStatusByIdAndVersion(
                    id, expectedStatus, targetStatus, row.getVersion(), operatorId, now);
            if (affected != 1) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "工序状态已变更，请刷新后重试", action, String.valueOf(id));
            }
            List<AuditFieldChange> changes = List.of(AuditFieldChange.builder()
                    .field(FIELD_STATUS)
                    .label("启停状态")
                    .before(ProcessEnums.EnableStatus.describe(expectedStatus))
                    .after(ProcessEnums.EnableStatus.describe(targetStatus))
                    .build());
            publishAuditEventAfterCommit(id, DataChangeLogActionEnum.UPDATE, action, changes);
        }
        log.info("{} - {}成功, count: {}", BIZ_NAME, action, sortedIds.size());
    }

    /**
     * 批量单级审核或撤销审核（0 ↔ 1，任一前置状态或版本不符整批拒绝）。
     *
     * <p>执行流程：步骤一 -> 校验批量定位项 ->
     * 步骤二 -> 按主键升序锁行并核验版本号与前置审核状态 ->
     * 步骤三 -> 带前置审核状态与版本条件写入或清空 checkBy/checkTime，发布提交后审计事件。</p>
     *
     * @param input   批量定位参数
     * @param approve {@code true} 审核，{@code false} 撤销审核
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeAudit(ProcessOperationBatchDTO input, boolean approve) {
        int expectedState = approve ? ProcessEnums.CheckState.UNCHECKED.getValue() : ProcessEnums.CheckState.CHECKED.getValue();
        int targetState = approve ? ProcessEnums.CheckState.CHECKED.getValue() : ProcessEnums.CheckState.UNCHECKED.getValue();
        String action = approve ? "审核工序档案" : "撤销审核工序档案";

        Map<Long, Integer> versionById = extractUniqueItems(input, action);
        List<Long> sortedIds = versionById.keySet().stream().sorted().toList();
        log.info("{} - {}开始, count: {}", BIZ_NAME, action, sortedIds.size());

        List<ProcessOperationEntity> locked = super.baseMapper.selectByIdsForUpdate(sortedIds);
        if (locked.size() != sortedIds.size()) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "存在已删除或不存在的工序，请刷新后重试", action, String.valueOf(sortedIds.size()));
        }
        Map<Long, ProcessOperationEntity> byId = locked.stream()
                .collect(Collectors.toMap(ProcessOperationEntity::getId, Function.identity()));

        for (Long id : sortedIds) {
            ProcessOperationEntity row = byId.get(id);
            if (!Objects.equals(row.getVersion(), versionById.get(id))) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "工序数据已变更，请刷新后重试", action, String.valueOf(id));
            }
            if (!Objects.equals(row.getCheckState(), expectedState)) {
                throw businessError(UserErrorCode.PARAM_ERROR,
                        approve ? "仅未审核工序允许审核，批内存在已审核记录" : "仅已审核工序允许撤销审核，批内存在未审核记录",
                        action, String.valueOf(id));
            }
        }

        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        Long checkBy = approve ? operatorId : null;
        LocalDateTime checkTime = approve ? now : null;
        for (Long id : sortedIds) {
            ProcessOperationEntity row = byId.get(id);
            int affected = super.baseMapper.updateCheckStateByIdAndVersion(
                    id, expectedState, targetState, checkBy, checkTime, row.getVersion(), operatorId, now);
            if (affected != 1) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "工序审核状态已变更，请刷新后重试", action, String.valueOf(id));
            }
            List<AuditFieldChange> changes = List.of(AuditFieldChange.builder()
                    .field("checkState")
                    .label("审核状态")
                    .before(ProcessEnums.CheckState.describe(expectedState))
                    .after(ProcessEnums.CheckState.describe(targetState))
                    .build());
            publishAuditEventAfterCommit(id, DataChangeLogActionEnum.UPDATE, action, changes);
        }
        log.info("{} - {}成功, count: {}", BIZ_NAME, action, sortedIds.size());
    }

    /**
     * 同分类上下移调整工序排序号（仅选中明确分类且默认序开放，遇已审核记录拒绝）。
     *
     * <p>执行流程：步骤一 -> 校验 sortOrder 修改权、方向及默认排序未筛选前提 ->
     * 步骤二 -> 按默认展示序锁定同分类工序并核验目标与相邻项版本、未审核状态与边界 ->
     * 步骤三 -> 互换位置并在撞号时校验受影响最小连续行段均未审核后重排落库。</p>
     *
     * @param input 调序请求参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void moveOrder(ProcessOperationOrderMoveDTO input) {
        fieldAccess.requireEdit(ProcessEnums.RESOURCE_PROCESS_OPERATION, FIELD_SORT_ORDER);
        String direction = StringUtils.trimToEmpty(input.getDirection());
        boolean moveUp = ProcessEnums.DIRECTION_UP.equals(direction);
        boolean moveDown = ProcessEnums.DIRECTION_DOWN.equals(direction);
        if (!moveUp && !moveDown) {
            throw businessError(UserErrorCode.PARAM_ERROR, "移动方向仅支持 UP 或 DOWN", "调整工序排序", direction);
        }
        if (input.getQuery() != null && hasCustomSortOrFilterForOrderMove(input.getQuery())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "仅在默认排序且未启用表头排序/过滤状态下支持上下移", "调整工序排序", direction);
        }

        log.info("{} - 同分类调整工序排序开始, operationId: {}", BIZ_NAME, input.getId());
        List<ProcessOperationEntity> ordered = super.baseMapper.selectByCategoryForOrderMove(input.getCategoryId());
        int currentIndex = -1;
        for (int i = 0; i < ordered.size(); i++) {
            if (Objects.equals(ordered.get(i).getId(), input.getId())) {
                currentIndex = i;
                break;
            }
        }
        if (currentIndex < 0) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "目标工序不存在或不属于所选分类", "调整工序排序", String.valueOf(input.getId()));
        }
        ProcessOperationEntity current = ordered.get(currentIndex);
        if (!Objects.equals(current.getVersion(), input.getVersion())) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "工序数据已变更，请刷新后重试", "调整工序排序", String.valueOf(input.getId()));
        }
        assertUnchecked(current, "调整工序排序");

        int first = moveUp ? currentIndex - 1 : currentIndex;
        if (first < 0 || first + 1 >= ordered.size()) {
            throw businessError(UserErrorCode.PARAM_ERROR, moveUp ? "已位于首位，无法上移" : "已位于末位，无法下移",
                    "调整工序排序", String.valueOf(input.getId()));
        }
        ProcessOperationEntity adjacent = moveUp ? ordered.get(first) : ordered.get(first + 1);
        assertUnchecked(adjacent, "调整工序排序");
        if (input.getAdjacentId() != null) {
            if (!Objects.equals(adjacent.getId(), input.getAdjacentId())) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "列表顺序已变化，请刷新后重试",
                        "调整工序排序", String.valueOf(input.getId()));
            }
            if (input.getAdjacentVersion() != null && !Objects.equals(adjacent.getVersion(), input.getAdjacentVersion())) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "相邻工序数据已变更，请刷新后重试",
                        "调整工序排序", String.valueOf(adjacent.getId()));
            }
        }

        int low = ordered.get(first).getSortOrder() == null ? 0 : ordered.get(first).getSortOrder();
        int high = ordered.get(first + 1).getSortOrder() == null ? 0 : ordered.get(first + 1).getSortOrder();
        Collections.swap(ordered, first, first + 1);
        long previous = first == 0 ? -1L : (ordered.get(first - 1).getSortOrder() == null ? 0 : ordered.get(first - 1).getSortOrder());

        // 先计算受影响行段并核验段内无已审核记录，防止部分写入后失败
        List<ProcessOperationEntity> toUpdate = new ArrayList<>();
        Map<Long, Integer> nextSortMap = new LinkedHashMap<>();
        for (int i = first; i < ordered.size(); i++) {
            ProcessOperationEntity item = ordered.get(i);
            int itemSort = item.getSortOrder() == null ? 0 : item.getSortOrder();
            if (i > first + 1 && itemSort > previous) {
                break;
            }
            long nextSort = Math.max(previous + 1, i == first ? low : high);
            if (nextSort > Integer.MAX_VALUE) {
                throw businessError(UserErrorCode.PARAM_ERROR, "排序号已达上限，请先调小排序号",
                        "调整工序排序", String.valueOf(item.getId()));
            }
            if (itemSort != (int) nextSort) {
                assertUnchecked(item, "调整工序排序");
                toUpdate.add(item);
                nextSortMap.put(item.getId(), (int) nextSort);
            }
            previous = nextSort;
        }

        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        String operation = moveUp ? "上移工序排序" : "下移工序排序";
        for (ProcessOperationEntity item : toUpdate) {
            Integer nextSort = nextSortMap.get(item.getId());
            int affected = super.baseMapper.updateSortOrder(item.getId(), nextSort, item.getVersion(), operatorId, now);
            if (affected != 1) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "工序数据已变更或已被审核，请刷新后重试",
                        "调整工序排序", String.valueOf(item.getId()));
            }
            List<AuditFieldChange> changes = List.of(AuditFieldChange.builder()
                    .field(FIELD_SORT_ORDER)
                    .label("排序号")
                    .before(String.valueOf(item.getSortOrder()))
                    .after(String.valueOf(nextSort))
                    .build());
            publishAuditEventAfterCommit(item.getId(), DataChangeLogActionEnum.UPDATE, operation, changes);
        }
        log.info("{} - 同分类调整工序排序成功, operationId: {}", BIZ_NAME, input.getId());
    }

    /**
     * 批量移动工序至目标未删除分类（校验全部目标未审核且不破坏目标分类同工序组组末唯一约束）。
     *
     * <p>执行流程：步骤一 -> 校验 categoryId 修改权、目标分类非空且锁定有效 ->
     * 步骤二 -> 按主键升序锁定全部待移动工序，核验版本与未审核 ->
     * 步骤三 -> 校验移入目标分类后同工序组不存在多个 isGroupLast=1 冲突 ->
     * 步骤四 -> 依次置于目标分类末尾并发布提交后审计事件。</p>
     *
     * @param input 移动分类参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void moveCategory(ProcessOperationBatchDTO input) {
        fieldAccess.requireEdit(ProcessEnums.RESOURCE_PROCESS_OPERATION, FIELD_CATEGORY_ID);
        Long targetCategoryId = input.getTargetCategoryId();
        if (targetCategoryId == null || targetCategoryId <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "目标工序分类不能为空", "移动工序分类", "null");
        }
        Map<Long, Integer> versionById = extractUniqueItems(input, "移动工序分类");
        List<Long> sortedIds = versionById.keySet().stream().sorted().toList();
        log.info("{} - 批量移动工序分类开始, targetCategoryId: {}", BIZ_NAME, targetCategoryId);

        ProcessCategoryEntity targetCategory = processCategoryDao.selectForUpdate(targetCategoryId);
        if (targetCategory == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "目标工序分类不存在", "移动工序分类", String.valueOf(targetCategoryId));
        }

        List<ProcessOperationEntity> locked = super.baseMapper.selectByIdsForUpdate(sortedIds);
        if (locked.size() != sortedIds.size()) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "存在已删除或不存在的工序，请刷新后重试", "移动工序分类", String.valueOf(sortedIds.size()));
        }
        Map<Long, ProcessOperationEntity> byId = locked.stream()
                .collect(Collectors.toMap(ProcessOperationEntity::getId, Function.identity()));

        // 检查全部目标版本号、未审核状态与目标分类同工序组组末唯一性
        Set<Long> movingGroupLastGroups = new HashSet<>();
        for (Long id : sortedIds) {
            ProcessOperationEntity row = byId.get(id);
            if (!Objects.equals(row.getVersion(), versionById.get(id))) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "工序数据已变更，请刷新后重试", "移动工序分类", String.valueOf(id));
            }
            assertUnchecked(row, "移动工序分类");
            if (!Objects.equals(row.getCategoryId(), targetCategoryId)
                    && Objects.equals(row.getIsGroupLast(), ProcessEnums.FLAG_YES)) {
                if (!movingGroupLastGroups.add(row.getGroupId())) {
                    throw businessError(UserErrorCode.ALREADY_EXIST, "待移动工序中同一工序组存在多条组末工序，无法移入同一分类",
                            "移动工序分类", String.valueOf(row.getGroupId()));
                }
                assertUniqueGroupLast(targetCategoryId, row.getGroupId(), row.getId(), "移动工序分类");
            }
        }

        Integer maxSort = super.baseMapper.selectMaxSortOrder(targetCategoryId);
        int nextSort = maxSort == null ? 0 : maxSort;
        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        for (Long id : sortedIds) {
            ProcessOperationEntity row = byId.get(id);
            if (Objects.equals(row.getCategoryId(), targetCategoryId)) {
                continue;
            }
            nextSort++;
            try {
                int affected = super.baseMapper.updateCategoryByIdAndVersion(
                        id, targetCategoryId, nextSort, row.getVersion(), operatorId, now);
                if (affected != 1) {
                    throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "工序数据已变更或已被审核，请刷新后重试",
                            "移动工序分类", String.valueOf(id));
                }
            } catch (DuplicateKeyException duplicate) {
                throw businessError(UserErrorCode.ALREADY_EXIST, "目标分类下同工序组已存在组末工序，移动失败",
                        "移动工序分类", String.valueOf(id));
            }
            List<AuditFieldChange> changes = List.of(AuditFieldChange.builder()
                    .field(FIELD_CATEGORY_ID)
                    .label("所属分类")
                    .before(String.valueOf(row.getCategoryId()))
                    .after(String.valueOf(targetCategoryId))
                    .build());
            publishAuditEventAfterCommit(id, DataChangeLogActionEnum.UPDATE, "移动工序分类", changes);
        }
        log.info("{} - 批量移动工序分类成功, targetCategoryId: {}", BIZ_NAME, targetCategoryId);
    }

    /**
     * 按默认展示序生成前置工序（支持勾选子集或整分类全部工序，遇已审核整批拒绝）。
     *
     * <p>执行流程：步骤一 -> 校验 preOperationId 修改权与所属分类非空 ->
     * 步骤二 -> 按默认展示序锁定目标分类下全部未删除工序 ->
     * 步骤三 -> 若勾选 items 则核验归属与版本号并按默认展示序筛选，否则取全分类工序 ->
     * 步骤四 -> 核验全部参与生成工序均未审核，依次将上一条设为下一条的前置工序（首条置空）并发布审计事件。</p>
     *
     * @param input 前置工序生成参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void generatePre(ProcessOperationBatchDTO input) {
        fieldAccess.requireEdit(ProcessEnums.RESOURCE_PROCESS_OPERATION, FIELD_PRE_OPERATION_ID);
        Long categoryId = input.getCategoryId();
        if (categoryId == null || categoryId <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "请先选择具体工序分类后再生成前置工序", "前置工序生成", "null");
        }
        log.info("{} - 前置工序生成开始, categoryId: {}", BIZ_NAME, categoryId);

        List<ProcessOperationEntity> categoryOps = super.baseMapper.selectByCategoryForOrderMove(categoryId);
        List<ProcessOperationEntity> targetOps;
        if (input.getItems() != null && !input.getItems().isEmpty()) {
            Map<Long, Integer> versionById = extractUniqueItems(input, "前置工序生成");
            if (versionById.size() < 2) {
                throw businessError(UserErrorCode.PARAM_ERROR, "勾选生成前置工序时至少需要选择 2 条工序",
                        "前置工序生成", String.valueOf(versionById.size()));
            }
            targetOps = new ArrayList<>(versionById.size());
            for (ProcessOperationEntity op : categoryOps) {
                if (versionById.containsKey(op.getId())) {
                    if (!Objects.equals(op.getVersion(), versionById.get(op.getId()))) {
                        throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "工序数据已变更，请刷新后重试",
                                "前置工序生成", String.valueOf(op.getId()));
                    }
                    targetOps.add(op);
                }
            }
            if (targetOps.size() != versionById.size()) {
                throw businessError(UserErrorCode.PARAM_ERROR, "所选工序包含不属于当前分类或已删除的记录",
                        "前置工序生成", String.valueOf(categoryId));
            }
        } else {
            if (categoryOps.isEmpty()) {
                throw businessError(UserErrorCode.PARAM_ERROR, "当前分类下没有可生成前置工序的记录", "前置工序生成", String.valueOf(categoryId));
            }
            targetOps = categoryOps;
        }

        // 遇已审核记录整批拒绝
        for (ProcessOperationEntity op : targetOps) {
            assertUnchecked(op, "前置工序生成");
        }

        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        Long previousOpId = null;
        for (ProcessOperationEntity op : targetOps) {
            Long expectedPreId = previousOpId;
            previousOpId = op.getId();
            if (Objects.equals(op.getPreOperationId(), expectedPreId)) {
                continue;
            }
            int affected = super.baseMapper.updatePreOperationByIdAndVersion(
                    op.getId(), expectedPreId, op.getVersion(), operatorId, now);
            if (affected != 1) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "工序数据已变更或已被审核，请刷新后重试",
                        "前置工序生成", String.valueOf(op.getId()));
            }
            List<AuditFieldChange> changes = List.of(AuditFieldChange.builder()
                    .field(FIELD_PRE_OPERATION_ID)
                    .label("前置工序")
                    .before(op.getPreOperationId() == null ? "" : String.valueOf(op.getPreOperationId()))
                    .after(expectedPreId == null ? "" : String.valueOf(expectedPreId))
                    .build());
            publishAuditEventAfterCommit(op.getId(), DataChangeLogActionEnum.UPDATE, "生成前置工序", changes);
        }
        log.info("{} - 前置工序生成成功, count: {}", BIZ_NAME, targetOps.size());
    }

    /**
     * 批量逻辑删除工序档案（锁内核验未审核及无前置工序/部位默认工序/外发工序引用，并同步软删部位关联）。
     *
     * <p>执行流程：步骤一 -> 校验批量定位项并按主键升序锁定全部目标行 ->
     * 步骤二 -> 逐条校验版本、未审核、无批外前置工序引用、无部位默认工序引用、无外发工序引用 ->
     * 步骤三 -> 同步逻辑删除 process_operation_part 有效关联并软删工序主档，投递提交后审计事件。</p>
     *
     * @param input 批量删除定位参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(ProcessOperationBatchDTO input) {
        Map<Long, Integer> versionById = extractUniqueItems(input, "删除工序档案");
        List<Long> sortedIds = versionById.keySet().stream().sorted().toList();
        log.info("{} - 批量删除工序开始, count: {}", BIZ_NAME, sortedIds.size());

        List<ProcessOperationEntity> locked = super.baseMapper.selectByIdsForUpdate(sortedIds);
        if (locked.size() != sortedIds.size()) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "存在已删除或不存在的工序，请刷新后重试",
                    "删除工序档案", String.valueOf(sortedIds.size()));
        }
        Map<Long, ProcessOperationEntity> byId = locked.stream()
                .collect(Collectors.toMap(ProcessOperationEntity::getId, Function.identity()));

        for (Long id : sortedIds) {
            ProcessOperationEntity row = byId.get(id);
            if (!Objects.equals(row.getVersion(), versionById.get(id))) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "工序数据已变更，请刷新后重试",
                        "删除工序档案", String.valueOf(id));
            }
            assertUnchecked(row, "删除工序档案");
            if (super.baseMapper.existsPreOperationRef(id, sortedIds)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "工序已被其他工序设为前置工序，无法删除",
                        "删除工序档案", String.valueOf(id));
            }
            if (super.baseMapper.existsPartDefaultRef(id)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "工序已被部位档案设为默认工序，无法删除",
                        "删除工序档案", String.valueOf(id));
            }
            if (super.baseMapper.existsOutsourceRef(id)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "工序已被外发工序关联，无法删除",
                        "删除工序档案", String.valueOf(id));
            }
            // 锁内反向引用检查：存在未删除排产生产节点引用目标工序时禁止删除
            if (apsNodeDao != null && apsNodeDao.existsByProcessId(id)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "工序已被生产节点引用，无法删除",
                        "删除工序档案", String.valueOf(id));
            }
        }

        // 已锁定本批工序，未移除的技能评定必须保留来源，但不向删除人披露员工资料。
        if (Boolean.TRUE.equals(super.baseMapper.hasEmployeeSkills(sortedIds))) {
            throw businessError(UserErrorCode.PARAM_ERROR, "工序仍有业务引用，请保留档案或停用",
                    "删除工序档案", String.valueOf(sortedIds.size()));
        }
        if (mpsSteps.referenced(sortedIds)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "工序已被生产制单引用，请保留档案或停用",
                    "删除工序档案", String.valueOf(sortedIds.size()));
        }

        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        // 同步逻辑删除工序-部位关联，保持唯一事实源一致
        super.baseMapper.softDeletePartsByOperationIds(sortedIds, operatorId, now);
        for (Long id : sortedIds) {
            ProcessOperationEntity row = byId.get(id);
            int affected = super.baseMapper.softDeleteByIdAndVersion(id, row.getVersion(), operatorId, now);
            if (affected != 1) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "工序数据已变更或已被审核，请刷新后重试",
                        "删除工序档案", String.valueOf(id));
            }
            publishAuditEventAfterCommit(id, DataChangeLogActionEnum.DELETE, "删除工序档案", List.of());
        }
        log.info("{} - 批量删除工序成功, count: {}", BIZ_NAME, sortedIds.size());
    }

    /**
     * 按 CURRENT 或 ALL 范围全量导出工序档案（上限 10,000 行，空数据或超限抛业务异常）。
     *
     * <p>执行流程：步骤一 -> 校验表头筛选与 scope 参数（ALL 忽略左侧分类筛选） ->
     * 步骤二 -> 多查 1 行（10,001）判界，空结果或超限立即拒绝 ->
     * 步骤三 -> 批量补齐关联名称与审计审核人姓名，转换枚举/布尔/数值/时间为可读文本返回。</p>
     *
     * @param query 导出筛选与范围参数
     * @return 受控导出行列表
     */
    @Override
    public List<ProcessOperationExcelVO> queryExport(ProcessOperationQueryDTO query) {
        ProcessOperationQueryDTO safeQuery = prepareSafeQuery(query);
        String scope = StringUtils.defaultIfBlank(StringUtils.stripToNull(safeQuery.getScope()), ProcessEnums.EXPORT_SCOPE_CURRENT);
        boolean exportAll = ProcessEnums.EXPORT_SCOPE_ALL.equalsIgnoreCase(scope);
        if (!exportAll && !ProcessEnums.EXPORT_SCOPE_CURRENT.equalsIgnoreCase(scope)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "导出范围仅支持 CURRENT 或 ALL", "导出工序档案", scope);
        }
        log.info("{} - 导出工序档案开始, scope: {}", BIZ_NAME, scope);
        List<Long> categoryIds = exportAll ? null : resolveCategoryFilterIds(safeQuery.getCategoryId(), safeQuery.getIncludeChildren());
        List<ProcessOperationVO> rows = super.baseMapper.queryExportList(safeQuery, categoryIds, ProcessEnums.MAX_EXPORT_ROWS + 1);
        if (rows.isEmpty()) {
            throw businessError(UserErrorCode.PARAM_ERROR, "当前筛选条件下没有可导出的工序数据", "导出工序档案", "0");
        }
        if (rows.size() > ProcessEnums.MAX_EXPORT_ROWS) {
            throw businessError(UserErrorCode.PARAM_ERROR,
                    "导出数据超过上限 " + ProcessEnums.MAX_EXPORT_ROWS + " 行，请缩小筛选范围后重试",
                    "导出工序档案", String.valueOf(rows.size()));
        }
        enrichViews(rows, false);

        List<ProcessOperationExcelVO> result = new ArrayList<>(rows.size());
        for (ProcessOperationVO row : rows) {
            ProcessOperationExcelVO excel = new ProcessOperationExcelVO();
            excel.setCategoryName(row.getCategoryName());
            excel.setGroupName(row.getGroupName());
            excel.setCode(row.getCode());
            excel.setName(row.getName());
            excel.setNameEn(row.getNameEn());
            excel.setNameTw(row.getNameTw());
            excel.setNameVi(row.getNameVi());
            excel.setNameJa(row.getNameJa());
            excel.setOperationMark(row.getOperationMark());
            excel.setPartNames(row.getPartNames() == null ? null : String.join("、", row.getPartNames()));
            excel.setBenchmarkPrice(formatDecimal(row.getBenchmarkPrice()));
            excel.setOperationPrice(formatDecimal(row.getOperationPrice()));
            excel.setPrice(formatDecimal(row.getPrice()));
            excel.setDozenPrice(formatDecimal(row.getDozenPrice()));
            excel.setWorkHours(formatDecimal(row.getWorkHours()));
            excel.setInputPriceType(ProcessEnums.InputPriceType.describe(row.getInputPriceType()));
            excel.setPreOperationName(row.getPreOperationName());
            excel.setSendType(ProcessEnums.OperationSendType.describe(row.getSendType()));
            excel.setGroupCompletion(ProcessEnums.GroupCompletion.describe(row.getGroupCompletion()));
            excel.setQtySource(ProcessEnums.QtySource.describe(row.getQtySource()));
            excel.setSeamAllowance(formatDecimal(row.getSeamAllowance()));
            excel.setUsingNeedle(row.getUsingNeedle() == null ? "" : String.valueOf(row.getUsingNeedle()));
            excel.setNeedleCount(row.getNeedleCount());
            excel.setUpperBottomThread(row.getUpperBottomThread());
            excel.setCraft(row.getCraft());
            excel.setCraftEn(row.getCraftEn());
            excel.setProcessDesc(row.getProcessDesc());
            excel.setIsGroupLast(formatFlag(row.getIsGroupLast()));
            excel.setIsInspect(formatFlag(row.getIsInspect()));
            excel.setIsWholeBedComplete(formatFlag(row.getIsWholeBedComplete()));
            excel.setIsWholeOrderComplete(formatFlag(row.getIsWholeOrderComplete()));
            excel.setIsCut(formatFlag(row.getIsCut()));
            excel.setIsKeyOperation(formatFlag(row.getIsKeyOperation()));
            excel.setIsFinalOperation(formatFlag(row.getIsFinalOperation()));
            excel.setIsOffline(formatFlag(row.getIsOffline()));
            excel.setIsMatchingCut(formatFlag(row.getIsMatchingCut()));
            excel.setIsDefaultOperation(formatFlag(row.getIsDefaultOperation()));
            excel.setIsKnitting(formatFlag(row.getIsKnitting()));
            excel.setIsBigPackage(formatFlag(row.getIsBigPackage()));
            excel.setIsOnline(formatFlag(row.getIsOnline()));
            excel.setIsEditPrice(formatFlag(row.getIsEditPrice()));
            excel.setIsGstIssued(formatFlag(row.getIsGstIssued()));
            excel.setHasVideo(formatFlag(row.getHasVideo()));
            excel.setIsSpecial(formatFlag(row.getIsSpecial()));
            excel.setIsGenerateFabricOut(formatFlag(row.getIsGenerateFabricOut()));
            excel.setSortOrder(row.getSortOrder() == null ? "" : String.valueOf(row.getSortOrder()));
            excel.setStatus(ProcessEnums.EnableStatus.describe(row.getStatus()));
            excel.setCheckState(ProcessEnums.CheckState.describe(row.getCheckState()));
            excel.setCheckByName(row.getCheckByName());
            excel.setCheckTime(formatDateTime(row.getCheckTime()));
            excel.setRemark(row.getRemark());
            excel.setCreateByName(row.getCreateByName());
            excel.setCreateTime(formatDateTime(row.getCreateTime()));
            excel.setUpdateByName(row.getUpdateByName());
            excel.setUpdateTime(formatDateTime(row.getUpdateTime()));
            result.add(excel);
        }
        return result;
    }

    /**
     * 查询工序下拉选项列表（仅拼接有查看权的编码与名称，均无权时回退主键 ID）。
     *
     * <p>执行流程：步骤一 -> 校验 code/name 字段查看权 ->
     * 步骤二 -> 按 onlyEnabled/groupId/excludeId 最小字段查询未删除工序 ->
     * 步骤三 -> 组装防泄露 SelectOptionVO 列表返回。</p>
     *
     * @param onlyEnabled 是否仅返回启用态工序
     * @param groupId     可选工序组 ID 过滤
     * @param excludeId   可选排除工序 ID
     * @return 下拉选项列表
     */
    @Override
    public List<SelectOptionVO> queryOptions(Boolean onlyEnabled, Long groupId, Long excludeId) {
        boolean canViewCode = fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_OPERATION, FIELD_CODE);
        boolean canViewName = fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_OPERATION, FIELD_NAME);
        List<ProcessOperationEntity> rows = super.lambdaQuery()
                .select(ProcessOperationEntity::getId, ProcessOperationEntity::getCode, ProcessOperationEntity::getName)
                .eq(Boolean.TRUE.equals(onlyEnabled), ProcessOperationEntity::getStatus, ProcessEnums.EnableStatus.ENABLED.getValue())
                .eq(groupId != null && groupId > 0, ProcessOperationEntity::getGroupId, groupId)
                .ne(excludeId != null && excludeId > 0, ProcessOperationEntity::getId, excludeId)
                .orderByAsc(ProcessOperationEntity::getSortOrder)
                .orderByDesc(ProcessOperationEntity::getCreateTime, ProcessOperationEntity::getId)
                .list();
        List<SelectOptionVO> options = new ArrayList<>(rows.size());
        for (ProcessOperationEntity row : rows) {
            String label = buildSafeOptionLabel(row.getId(),
                    canViewCode ? row.getCode() : null,
                    canViewName ? row.getName() : null);
            options.add(new SelectOptionVO(row.getId(), label));
        }
        return options;
    }

    /**
     * 分页查询指定工序的受控变更摘要日志（强制绑定业务类型 403）。
     *
     * <p>执行流程：步骤一 -> 校验主键与工序存在 ->
     * 步骤二 -> 绑定业务类型 403 查询日志 -> 步骤三 -> 裁剪操作人姓名/主键返回。</p>
     *
     * @param id    工序主键 ID
     * @param query 日志分页筛选参数
     * @return 受控变更摘要日志分页结果
     */
    @Override
    public PageResult<ProcessOperationLogVO> queryLogs(Long id, DataChangeLogQueryDTO query) {
        if (id == null || id <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "工序 ID 不合法", "查询变更日志", String.valueOf(id));
        }
        RequestUtil.verifyCurrentSession();
        boolean exists = super.lambdaQuery()
                .select(ProcessOperationEntity::getId)
                .eq(ProcessOperationEntity::getId, id)
                .exists();
        if (!exists) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "工序档案不存在", "查询变更日志", String.valueOf(id));
        }
        DataChangeLogQueryDTO safeQuery = new DataChangeLogQueryDTO();
        if (query != null) {
            safeQuery.setPageNum(query.getPageNum());
            safeQuery.setPageSize(query.getPageSize());
            safeQuery.setSearchCount(query.getSearchCount());
            safeQuery.setKeywords(query.getKeywords());
            safeQuery.setOperatorUserId(query.getOperatorUserId());
            safeQuery.setOperatorUserName(query.getOperatorUserName());
            safeQuery.setChangeAction(query.getChangeAction());
            safeQuery.setSourceType(query.getSourceType());
            safeQuery.setStartDate(query.getStartDate());
            safeQuery.setEndDate(query.getEndDate());
        }
        safeQuery.setBusinessType(DataChangeLogBusinessTypeEnum.PROCESS_OPERATION_VALUE);
        safeQuery.setTargetDataId(id);

        Page<?> page = PageUtil.convert2PageQuery(safeQuery);
        List<DataChangeLogVO> rawList = dataChangeLogDao.queryByTarget(page, safeQuery);
        boolean canViewOperatorName = fieldAccess.canView(RESOURCE_SYSTEM_USER, FIELD_REAL_NAME);
        RequestUser currentUser = RequestUtil.getRequestUser();
        boolean includeOperatorId = canViewOperatorName
                && currentUser != null
                && Boolean.TRUE.equals(currentUser.getAdministratorFlag());

        List<ProcessOperationLogVO> safeList = new ArrayList<>(rawList.size());
        for (DataChangeLogVO item : rawList) {
            ProcessOperationLogVO vo = new ProcessOperationLogVO();
            vo.setId(item.getId());
            vo.setTargetDataId(item.getTargetDataId());
            vo.setBusinessType(item.getBusinessType());
            vo.setChangeAction(item.getChangeAction());
            vo.setSourceType(item.getSourceType());
            vo.setOccurTime(item.getOccurTime() != null ? item.getOccurTime() : item.getCreateTime());
            vo.setCreateTime(item.getCreateTime());
            vo.setOperation(item.getOperation());
            vo.setChangeSummary(StringUtils.isNotBlank(item.getChangeSummary()) ? item.getChangeSummary() : item.getOperation());
            vo.setOperatorUserId(includeOperatorId ? item.getOperatorUserId() : null);
            vo.setOperatorUserName(canViewOperatorName ? item.getOperatorUserName() : null);
            safeList.add(vo);
        }
        return PageUtil.convert2PageResult(page, safeList);
    }

    /**
     * 在单个本地事务中整批保存 19 列导入预检结果（锁行核验防并发冲突，任一失败整批回滚）。
     *
     * <p>执行流程：步骤一 -> 复核会话、操作权与每行提交字段修改权 ->
     * 步骤二 -> 按主键升序悲观锁定全部更新目标行并核验版本与未审核状态；核验新增非空码未被并发占用 ->
     * 步骤三 -> 一次性批量生成留空新增行的 PO 编码 ->
     * 步骤四 -> 逐行落库主表与部位关联（空白不覆盖原值，重算 operationPrice），再回填引用同批新增编码的前置工序 ID ->
     * 步骤五 -> 逐档投递提交后审计事件。</p>
     *
     * @param prepared 预检全部通过的准备对象列表
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveImported(List<ProcessOperationPreparedBO> prepared) {
        if (prepared == null || prepared.isEmpty()) {
            return;
        }
        RequestUtil.verifyCurrentSession();
        log.info("{} - 事务保存导入工序开始, count: {}", BIZ_NAME, prepared.size());

        // 1. 复核权限并归集更新主键、新增非空码与自动发号数量
        List<Long> updateIds = new ArrayList<>();
        List<String> newExplicitCodes = new ArrayList<>();
        int autoCodeCount = 0;
        for (ProcessOperationPreparedBO bo : prepared) {
            if (bo.isUpdateAction()) {
                requireOperationPermission(ProcessEnums.PERM_OPERATION_UPDATE, "缺少工序档案编辑权限");
                updateIds.add(bo.getExistingId());
            } else {
                requireOperationPermission(ProcessEnums.PERM_OPERATION_CREATE, "缺少工序档案新建权限");
                if (bo.isAutoCode()) {
                    autoCodeCount++;
                } else {
                    newExplicitCodes.add(bo.getCode());
                }
            }
            if (bo.getSubmittedFields() != null) {
                for (String field : bo.getSubmittedFields()) {
                    fieldAccess.requireEdit(ProcessEnums.RESOURCE_PROCESS_OPERATION, field);
                }
            }
        }

        // 2. 锁行重查并发一致性（防止预检后被审核、修改或新增撞码）
        Map<Long, ProcessOperationEntity> lockedUpdateMap = new HashMap<>();
        if (!updateIds.isEmpty()) {
            List<Long> sortedUpdateIds = updateIds.stream().distinct().sorted().toList();
            List<ProcessOperationEntity> locked = super.baseMapper.selectByIdsForUpdate(sortedUpdateIds);
            if (locked.size() != sortedUpdateIds.size()) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "部分导入更新目标工序已被删除，请重新导入",
                        "导入保存", String.valueOf(sortedUpdateIds.size()));
            }
            for (ProcessOperationEntity entity : locked) {
                lockedUpdateMap.put(entity.getId(), entity);
            }
        }
        if (!newExplicitCodes.isEmpty()) {
            List<ProcessOperationEntity> conflicted = super.baseMapper.selectByCodesForUpdate(newExplicitCodes);
            if (!conflicted.isEmpty()) {
                throw businessError(UserErrorCode.ALREADY_EXIST,
                        "工序编码已被并发占用：" + conflicted.get(0).getCode() + "，请重新导入",
                        "导入保存", conflicted.get(0).getCode());
            }
        }

        // 3. 批量申请 PO 自动编码
        Iterator<String> autoCodeIter = autoCodeCount > 0
                ? bizNoUtil.generateOrderNos(BizOrderTypeEnum.PROCESS_OPERATION, autoCodeCount).iterator()
                : Collections.emptyIterator();

        // 4. 逐行持久化主档与部位关联，记录新增编码 -> ID 映射与待二次回填的前置工序引用
        Map<String, Long> newCodeToId = new HashMap<>();
        Map<Long, Integer> maxSortByCategory = new HashMap<>();
        List<Long> deferredPreOpIds = new ArrayList<>();
        Map<Long, String> deferredPreCodeByOpId = new LinkedHashMap<>();

        for (ProcessOperationPreparedBO bo : prepared) {
            if (bo.isUpdateAction()) {
                ProcessOperationEntity current = lockedUpdateMap.get(bo.getExistingId());
                if (current == null || !Objects.equals(current.getVersion(), bo.getExistingVersion())) {
                    throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT,
                            "第 " + bo.getRowNumber() + " 行工序数据已发生并发变更，请重新导入",
                            "导入保存", String.valueOf(bo.getExistingId()));
                }
                assertUnchecked(current, "导入保存");

                Long nextCategoryId = bo.getCategoryId() != null ? bo.getCategoryId() : current.getCategoryId();
                Long nextGroupId = bo.getGroupId() != null ? bo.getGroupId() : current.getGroupId();
                if (!Objects.equals(current.getCategoryId(), nextCategoryId)
                        || !Objects.equals(current.getGroupId(), nextGroupId)) {
                    assertCategoryAndGroupExist(nextCategoryId, nextGroupId, "导入保存");
                    if (Objects.equals(current.getIsGroupLast(), ProcessEnums.FLAG_YES)) {
                        assertUniqueGroupLast(nextCategoryId, nextGroupId, current.getId(), "导入保存");
                    }
                }
                BigDecimal nextBenchmark = bo.getBenchmarkPrice() != null ? bo.getBenchmarkPrice() : current.getBenchmarkPrice();
                BigDecimal nextWorkHours = bo.getWorkHours() != null ? bo.getWorkHours() : current.getWorkHours();
                BigDecimal nextOpPrice = calculateOperationPrice(nextBenchmark, nextWorkHours);

                LambdaUpdateWrapper<ProcessOperationEntity> wrapper = Wrappers.lambdaUpdate(ProcessOperationEntity.class)
                        .eq(ProcessOperationEntity::getId, current.getId())
                        .eq(ProcessOperationEntity::getCheckState, ProcessEnums.CheckState.UNCHECKED.getValue());
                wrapper.set(bo.getCategoryId() != null && !Objects.equals(current.getCategoryId(), bo.getCategoryId()),
                        ProcessOperationEntity::getCategoryId, bo.getCategoryId());
                wrapper.set(bo.getGroupId() != null && !Objects.equals(current.getGroupId(), bo.getGroupId()),
                        ProcessOperationEntity::getGroupId, bo.getGroupId());
                wrapper.set(bo.getName() != null && !Objects.equals(current.getName(), bo.getName()),
                        ProcessOperationEntity::getName, bo.getName());
                wrapper.set(bo.getNameEn() != null && !Objects.equals(current.getNameEn(), bo.getNameEn()),
                        ProcessOperationEntity::getNameEn, bo.getNameEn());
                wrapper.set(bo.getNameTw() != null && !Objects.equals(current.getNameTw(), bo.getNameTw()),
                        ProcessOperationEntity::getNameTw, bo.getNameTw());
                wrapper.set(bo.getNameVi() != null && !Objects.equals(current.getNameVi(), bo.getNameVi()),
                        ProcessOperationEntity::getNameVi, bo.getNameVi());
                wrapper.set(bo.getNameJa() != null && !Objects.equals(current.getNameJa(), bo.getNameJa()),
                        ProcessOperationEntity::getNameJa, bo.getNameJa());
                wrapper.set(bo.getOperationMark() != null && !Objects.equals(current.getOperationMark(), bo.getOperationMark()),
                        ProcessOperationEntity::getOperationMark, bo.getOperationMark());
                wrapper.set(bo.getBenchmarkPrice() != null && !decimalEquals(current.getBenchmarkPrice(), bo.getBenchmarkPrice()),
                        ProcessOperationEntity::getBenchmarkPrice, bo.getBenchmarkPrice());
                wrapper.set(!decimalEquals(current.getOperationPrice(), nextOpPrice),
                        ProcessOperationEntity::getOperationPrice, nextOpPrice);
                wrapper.set(bo.getPrice() != null && !decimalEquals(current.getPrice(), bo.getPrice()),
                        ProcessOperationEntity::getPrice, bo.getPrice());
                wrapper.set(bo.getDozenPrice() != null && !decimalEquals(current.getDozenPrice(), bo.getDozenPrice()),
                        ProcessOperationEntity::getDozenPrice, bo.getDozenPrice());
                wrapper.set(bo.getWorkHours() != null && !decimalEquals(current.getWorkHours(), bo.getWorkHours()),
                        ProcessOperationEntity::getWorkHours, bo.getWorkHours());
                wrapper.set(bo.getCraft() != null && !Objects.equals(current.getCraft(), bo.getCraft()),
                        ProcessOperationEntity::getCraft, bo.getCraft());
                wrapper.set(bo.getCraftEn() != null && !Objects.equals(current.getCraftEn(), bo.getCraftEn()),
                        ProcessOperationEntity::getCraftEn, bo.getCraftEn());
                wrapper.set(bo.getProcessDesc() != null && !Objects.equals(current.getProcessDesc(), bo.getProcessDesc()),
                        ProcessOperationEntity::getProcessDesc, bo.getProcessDesc());
                wrapper.set(bo.getRemark() != null && !Objects.equals(current.getRemark(), bo.getRemark()),
                        ProcessOperationEntity::getRemark, bo.getRemark());
                if (bo.getPreOperationId() != null) {
                    if (Objects.equals(bo.getPreOperationId(), current.getId())) {
                        throw businessError(UserErrorCode.PARAM_ERROR, "前置工序不能指向当前工序自身", "导入保存", current.getCode());
                    }
                    wrapper.set(!Objects.equals(current.getPreOperationId(), bo.getPreOperationId()),
                            ProcessOperationEntity::getPreOperationId, bo.getPreOperationId());
                } else if (bo.getPreOperationCode() != null) {
                    deferredPreOpIds.add(current.getId());
                    deferredPreCodeByOpId.put(current.getId(), bo.getPreOperationCode());
                }

                boolean hasMainDiff = StringUtils.isNotBlank(wrapper.getSqlSet());
                boolean hasPartsInput = bo.getPartIds() != null;
                if (hasMainDiff || hasPartsInput) {
                    if (!hasMainDiff) {
                        wrapper.set(ProcessOperationEntity::getRemark, current.getRemark());
                    }
                    ProcessOperationEntity patch = new ProcessOperationEntity();
                    patch.setVersion(current.getVersion());
                    if (!super.update(patch, wrapper)) {
                        throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT,
                                "第 " + bo.getRowNumber() + " 行工序数据已发生并发变更，请重新导入",
                                "导入保存", String.valueOf(current.getId()));
                    }
                    if (hasPartsInput) {
                        syncOperationParts(current.getId(), bo.getPartIds());
                    }
                    publishAuditEventAfterCommit(current.getId(), DataChangeLogActionEnum.UPDATE, "导入更新工序档案", List.of());
                }
            } else {
                String finalCode = bo.isAutoCode() ? autoCodeIter.next() : bo.getCode();
                int nextSort = maxSortByCategory.computeIfAbsent(bo.getCategoryId(), catId -> {
                    Integer max = super.baseMapper.selectMaxSortOrder(catId);
                    return max == null ? 0 : max;
                }) + 1;
                maxSortByCategory.put(bo.getCategoryId(), nextSort);

                ProcessOperationEntity entity = new ProcessOperationEntity();
                entity.setCategoryId(bo.getCategoryId());
                entity.setGroupId(bo.getGroupId());
                entity.setCode(finalCode);
                entity.setAutoCode(bo.isAutoCode() ? ProcessEnums.FLAG_YES : ProcessEnums.FLAG_NO);
                entity.setName(bo.getName());
                entity.setNameEn(bo.getNameEn());
                entity.setNameTw(bo.getNameTw());
                entity.setNameVi(bo.getNameVi());
                entity.setNameJa(bo.getNameJa());
                entity.setOperationMark(bo.getOperationMark());
                entity.setBenchmarkPrice(bo.getBenchmarkPrice());
                entity.setWorkHours(bo.getWorkHours());
                entity.setOperationPrice(calculateOperationPrice(bo.getBenchmarkPrice(), bo.getWorkHours()));
                entity.setPrice(bo.getPrice());
                entity.setDozenPrice(bo.getDozenPrice());
                entity.setInputPriceType(ProcessEnums.InputPriceType.INPUT_UNIT_PRICE.getValue());
                entity.setCraft(bo.getCraft());
                entity.setCraftEn(bo.getCraftEn());
                entity.setProcessDesc(bo.getProcessDesc());
                entity.setPreOperationId(bo.getPreOperationId());
                entity.setIsGroupLast(ProcessEnums.FLAG_NO);
                entity.setIsInspect(ProcessEnums.FLAG_NO);
                entity.setIsWholeBedComplete(ProcessEnums.FLAG_NO);
                entity.setIsWholeOrderComplete(ProcessEnums.FLAG_NO);
                entity.setIsCut(ProcessEnums.FLAG_NO);
                entity.setIsKeyOperation(ProcessEnums.FLAG_NO);
                entity.setIsFinalOperation(ProcessEnums.FLAG_NO);
                entity.setIsOffline(ProcessEnums.FLAG_NO);
                entity.setIsMatchingCut(ProcessEnums.FLAG_NO);
                entity.setIsDefaultOperation(ProcessEnums.FLAG_YES);
                entity.setIsKnitting(ProcessEnums.FLAG_NO);
                entity.setIsBigPackage(ProcessEnums.FLAG_NO);
                entity.setIsOnline(ProcessEnums.FLAG_NO);
                entity.setIsEditPrice(ProcessEnums.FLAG_YES);
                entity.setIsGstIssued(ProcessEnums.FLAG_NO);
                entity.setHasVideo(ProcessEnums.FLAG_NO);
                entity.setIsSpecial(ProcessEnums.FLAG_NO);
                entity.setIsGenerateFabricOut(ProcessEnums.FLAG_NO);
                entity.setSortOrder(nextSort);
                entity.setStatus(ProcessEnums.EnableStatus.ENABLED.getValue());
                entity.setCheckState(ProcessEnums.CheckState.UNCHECKED.getValue());
                entity.setRemark(bo.getRemark());
                entity.setVersion(0);
                entity.setDeleted(DeletedEnum.NOT_DELETED.getValue());
                try {
                    super.save(entity);
                    pageFields.save("processOperation", entity.getId(), null, true);
                } catch (DuplicateKeyException duplicate) {
                    throw businessError(UserErrorCode.ALREADY_EXIST,
                            "第 " + bo.getRowNumber() + " 行工序编码已被并发占用：" + finalCode,
                            "导入保存", finalCode);
                }
                newCodeToId.put(finalCode, entity.getId());
                if (bo.getPartIds() != null && !bo.getPartIds().isEmpty()) {
                    syncOperationParts(entity.getId(), bo.getPartIds());
                }
                if (bo.getPreOperationId() == null && bo.getPreOperationCode() != null) {
                    deferredPreOpIds.add(entity.getId());
                    deferredPreCodeByOpId.put(entity.getId(), bo.getPreOperationCode());
                }
                publishAuditEventAfterCommit(entity.getId(), DataChangeLogActionEnum.INSERT, "导入新建工序档案", List.of());
            }
        }

        // 5. 回填引用同批新增编码的前置工序 ID
        if (!deferredPreOpIds.isEmpty()) {
            Long operatorId = RequestUtil.getRequestUserId();
            LocalDateTime now = DateUtil.now();
            for (Long opId : deferredPreOpIds) {
                String preCode = deferredPreCodeByOpId.get(opId);
                Long resolvedPreId = newCodeToId.get(preCode);
                if (resolvedPreId == null || Objects.equals(resolvedPreId, opId)) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "前置工序编码解析失败：" + preCode, "导入保存", preCode);
                }
                ProcessOperationEntity latest = super.baseMapper.selectForUpdate(opId);
                Long previousPreId = latest.getPreOperationId();
                int affected = super.baseMapper.updatePreOperationByIdAndVersion(
                        opId, resolvedPreId, latest.getVersion(), operatorId, now);
                if (affected != 1) {
                    throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "回填前置工序时发生并发冲突，请重新导入",
                            "导入保存", String.valueOf(opId));
                }
                List<AuditFieldChange> changes = List.of(AuditFieldChange.builder()
                        .field(FIELD_PRE_OPERATION_ID)
                        .label("前置工序")
                        .before(previousPreId == null ? "" : String.valueOf(previousPreId))
                        .after(String.valueOf(resolvedPreId))
                        .build());
                publishAuditEventAfterCommit(opId, DataChangeLogActionEnum.UPDATE, "导入回填前置工序", changes);
            }
        }
        log.info("{} - 事务保存导入工序成功, count: {}", BIZ_NAME, prepared.size());
    }

    /** 服务端精确计算只读工序单价：基准单价 × 工时（HALF_UP 保留 4 位，任一空则返回 null）。 */
    static BigDecimal calculateOperationPrice(BigDecimal benchmarkPrice, BigDecimal workHours) {
        if (benchmarkPrice == null || workHours == null) {
            return null;
        }
        return benchmarkPrice.multiply(workHours).setScale(ProcessEnums.SCALE_PRICE, RoundingMode.HALF_UP);
    }

    /** 批量按本资源关联字段与跨资源查看权补齐分类/工序组/部位有序明细/前置工序码名及审计/审核人姓名。 */
    private void enrichViews(List<ProcessOperationVO> rows, boolean detail) {
        if (rows.isEmpty()) {
            return;
        }
        userService.fillAuditNames(rows, ProcessEnums.RESOURCE_PROCESS_OPERATION, detail);
        fillCheckAuditNames(rows, detail);

        boolean canViewCategoryId = fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_OPERATION, FIELD_CATEGORY_ID);
        boolean canViewCategoryCode = canViewCategoryId
                && fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_CATEGORY, FIELD_CODE);
        boolean canViewCategoryName = canViewCategoryId
                && fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_CATEGORY, FIELD_NAME);

        boolean canViewGroupId = fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_OPERATION, FIELD_GROUP_ID);
        boolean canViewGroupCode = canViewGroupId
                && fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_GROUP, FIELD_CODE);
        boolean canViewGroupName = canViewGroupId
                && fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_GROUP, FIELD_NAME);

        boolean canViewPre = fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_OPERATION, FIELD_PRE_OPERATION_ID);
        boolean canViewPreCode = canViewPre
                && fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_OPERATION, FIELD_CODE);
        boolean canViewPreName = canViewPre
                && fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_OPERATION, FIELD_NAME);

        boolean canViewPartIds = fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_OPERATION, FIELD_PART_IDS);
        boolean canViewPartCode = canViewPartIds
                && fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_PART, FIELD_CODE);
        boolean canViewPartName = canViewPartIds
                && fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_PART, FIELD_NAME);
        boolean canViewPartStatus = canViewPartIds
                && fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_PART, FIELD_STATUS);

        Set<Long> categoryIds = new LinkedHashSet<>();
        Set<Long> groupIds = new LinkedHashSet<>();
        Set<Long> preOpIds = new LinkedHashSet<>();
        List<Long> opIds = new ArrayList<>(rows.size());
        for (ProcessOperationVO vo : rows) {
            opIds.add(vo.getId());
            if ((canViewCategoryCode || canViewCategoryName) && vo.getCategoryId() != null) {
                categoryIds.add(vo.getCategoryId());
            }
            if ((canViewGroupCode || canViewGroupName) && vo.getGroupId() != null) {
                groupIds.add(vo.getGroupId());
            }
            if ((canViewPreCode || canViewPreName) && vo.getPreOperationId() != null) {
                preOpIds.add(vo.getPreOperationId());
            }
        }

        // 批量加载所属分类、工序组与前置工序码名（无本资源关联查看权时不发无用查询）
        Map<Long, ProcessCategoryEntity> catMap = categoryIds.isEmpty() ? Map.of()
                : processCategoryDao.selectList(Wrappers.lambdaQuery(ProcessCategoryEntity.class)
                        .select(ProcessCategoryEntity::getId, ProcessCategoryEntity::getCode, ProcessCategoryEntity::getName)
                        .in(ProcessCategoryEntity::getId, categoryIds))
                .stream().collect(Collectors.toMap(ProcessCategoryEntity::getId, Function.identity()));

        Map<Long, ProcessGroupEntity> grpMap = groupIds.isEmpty() ? Map.of()
                : processGroupDao.selectList(Wrappers.lambdaQuery(ProcessGroupEntity.class)
                        .select(ProcessGroupEntity::getId, ProcessGroupEntity::getCode, ProcessGroupEntity::getName)
                        .in(ProcessGroupEntity::getId, groupIds))
                .stream().collect(Collectors.toMap(ProcessGroupEntity::getId, Function.identity()));

        Map<Long, ProcessOperationEntity> preMap = preOpIds.isEmpty() ? Map.of()
                : super.lambdaQuery()
                        .select(ProcessOperationEntity::getId, ProcessOperationEntity::getCode, ProcessOperationEntity::getName)
                        .in(ProcessOperationEntity::getId, preOpIds)
                        .list()
                        .stream().collect(Collectors.toMap(ProcessOperationEntity::getId, Function.identity()));

        // 仅具备 partIds 查看权时加载工序-部位唯一关系表与部位码名
        Map<Long, List<Long>> partIdsByOpId = new HashMap<>();
        Map<Long, ProcessPartEntity> partMap = Map.of();
        if (canViewPartIds) {
            List<ProcessOperationPartEntity> rels = processOperationPartDao.selectList(
                    Wrappers.lambdaQuery(ProcessOperationPartEntity.class)
                            .select(ProcessOperationPartEntity::getOperationId, ProcessOperationPartEntity::getPartId,
                                    ProcessOperationPartEntity::getSortOrder)
                            .in(ProcessOperationPartEntity::getOperationId, opIds)
                            .orderByAsc(ProcessOperationPartEntity::getSortOrder, ProcessOperationPartEntity::getId));
            Set<Long> allPartIds = new LinkedHashSet<>();
            for (ProcessOperationPartEntity rel : rels) {
                partIdsByOpId.computeIfAbsent(rel.getOperationId(), k -> new ArrayList<>()).add(rel.getPartId());
                allPartIds.add(rel.getPartId());
            }
            if (!allPartIds.isEmpty()) {
                partMap = processPartDao.selectList(Wrappers.lambdaQuery(ProcessPartEntity.class)
                                .select(ProcessPartEntity::getId, ProcessPartEntity::getCode,
                                        ProcessPartEntity::getName, ProcessPartEntity::getStatus)
                                .in(ProcessPartEntity::getId, allPartIds))
                        .stream().collect(Collectors.toMap(ProcessPartEntity::getId, Function.identity()));
            }
        }

        for (ProcessOperationVO vo : rows) {
            ProcessCategoryEntity cat = (canViewCategoryCode || canViewCategoryName) ? catMap.get(vo.getCategoryId()) : null;
            vo.setCategoryCode(cat != null && canViewCategoryCode ? cat.getCode() : null);
            vo.setCategoryName(cat != null && canViewCategoryName ? cat.getName() : null);

            ProcessGroupEntity grp = (canViewGroupCode || canViewGroupName) ? grpMap.get(vo.getGroupId()) : null;
            vo.setGroupCode(grp != null && canViewGroupCode ? grp.getCode() : null);
            vo.setGroupName(grp != null && canViewGroupName ? grp.getName() : null);

            ProcessOperationEntity pre = (canViewPreCode || canViewPreName) && vo.getPreOperationId() != null
                    ? preMap.get(vo.getPreOperationId()) : null;
            vo.setPreOperationCode(pre != null && canViewPreCode ? pre.getCode() : null);
            vo.setPreOperationName(pre != null && canViewPreName ? pre.getName() : null);

            if (!canViewPartIds) {
                vo.setPartIds(null);
                vo.setPartItems(null);
                vo.setPartNames(null);
                continue;
            }
            List<Long> orderedPartIds = partIdsByOpId.getOrDefault(vo.getId(), List.of());
            vo.setPartIds(orderedPartIds);
            List<ProcessOperationPartItemVO> items = new ArrayList<>(orderedPartIds.size());
            List<String> names = new ArrayList<>(orderedPartIds.size());
            for (Long pId : orderedPartIds) {
                ProcessPartEntity part = partMap.get(pId);
                if (part != null) {
                    ProcessOperationPartItemVO itemVO = new ProcessOperationPartItemVO();
                    itemVO.setId(part.getId());
                    itemVO.setCode(canViewPartCode ? part.getCode() : null);
                    itemVO.setName(canViewPartName ? part.getName() : null);
                    itemVO.setStatus(canViewPartStatus ? part.getStatus() : null);
                    items.add(itemVO);
                    if (canViewPartName && StringUtils.isNotBlank(part.getName())) {
                        names.add(part.getName());
                    }
                }
            }
            vo.setPartItems(items);
            vo.setPartNames(canViewPartName ? names : null);
        }
    }

    /** 按审计人员输出规范批量解析审核人姓名并清除非管理员/列表审核人主键。 */
    private void fillCheckAuditNames(List<ProcessOperationVO> rows, boolean detail) {
        boolean canViewCheckBy = fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_OPERATION, FIELD_CHECK_BY);
        RequestUser currentUser = RequestUtil.getRequestUser();
        boolean keepId = detail && canViewCheckBy && currentUser != null && Boolean.TRUE.equals(currentUser.getAdministratorFlag());

        Set<Long> checkUserIds = new LinkedHashSet<>();
        if (canViewCheckBy) {
            for (ProcessOperationVO vo : rows) {
                if (vo.getCheckBy() != null && vo.getCheckBy() > 0) {
                    checkUserIds.add(vo.getCheckBy());
                }
            }
        }
        Map<Long, String> nameMap = checkUserIds.isEmpty() ? Map.of()
                : userDao.selectList(Wrappers.lambdaQuery(UserEntity.class)
                        .select(UserEntity::getId, UserEntity::getRealName)
                        .in(UserEntity::getId, checkUserIds))
                .stream().collect(Collectors.toMap(UserEntity::getId, u -> StringUtils.defaultString(u.getRealName())));

        for (ProcessOperationVO vo : rows) {
            Long checkBy = vo.getCheckBy();
            vo.setCheckByName(canViewCheckBy && checkBy != null ? nameMap.get(checkBy) : null);
            if (!keepId) {
                vo.setCheckBy(null);
            }
        }
    }

    /** 有序同步写入唯一事实源 process_operation_part（支持软删行恢复复用，避免唯一索引冲突与垃圾行膨胀）。 */
    private void syncOperationParts(Long operationId, List<Long> targetPartIds) {
        List<ProcessOperationPartEntity> allExisting = new ArrayList<>(super.baseMapper.selectAllPartsForUpdate(operationId));
        // 统一按未删除优先、主键升序排列，避免同部位既有有效行又有历史软删行时误命中软删行
        allExisting.sort(Comparator
                .comparingInt((ProcessOperationPartEntity rel) -> Objects.equals(rel.getDeleted(), DeletedEnum.NOT_DELETED.getValue()) ? 0 : 1)
                .thenComparing(ProcessOperationPartEntity::getId, Comparator.nullsLast(Long::compareTo)));
        Map<Long, ProcessOperationPartEntity> existingByPartId = new HashMap<>(allExisting.size());
        for (ProcessOperationPartEntity rel : allExisting) {
            existingByPartId.putIfAbsent(rel.getPartId(), rel);
        }

        Set<Long> targetSet = new HashSet<>(targetPartIds);
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();

        // 软删不再关联的有效行
        for (ProcessOperationPartEntity rel : allExisting) {
            if (Objects.equals(rel.getDeleted(), DeletedEnum.NOT_DELETED.getValue())
                    && !targetSet.contains(rel.getPartId())) {
                processOperationPartDao.deleteById(rel.getId());
            }
        }

        // 按选择顺序恢复、更新顺序或插入新行
        for (int index = 0; index < targetPartIds.size(); index++) {
            Long partId = targetPartIds.get(index);
            ProcessOperationPartEntity rel = existingByPartId.get(partId);
            if (rel == null) {
                ProcessOperationPartEntity created = new ProcessOperationPartEntity();
                created.setOperationId(operationId);
                created.setPartId(partId);
                created.setSortOrder(index);
                created.setDeleted(DeletedEnum.NOT_DELETED.getValue());
                processOperationPartDao.insert(created);
            } else if (!Objects.equals(rel.getDeleted(), DeletedEnum.NOT_DELETED.getValue())) {
                super.baseMapper.restorePartRel(rel.getId(), index, operatorId, now);
            } else if (!Objects.equals(rel.getSortOrder(), index)) {
                ProcessOperationPartEntity patch = new ProcessOperationPartEntity();
                patch.setId(rel.getId());
                patch.setSortOrder(index);
                processOperationPartDao.updateById(patch);
            }
        }
    }

    /** 读取指定工序当前有效的有序部位 ID 列表。 */
    private List<Long> listActivePartIdsByOperationId(Long operationId) {
        return processOperationPartDao.selectList(Wrappers.lambdaQuery(ProcessOperationPartEntity.class)
                        .select(ProcessOperationPartEntity::getPartId)
                        .eq(ProcessOperationPartEntity::getOperationId, operationId)
                        .orderByAsc(ProcessOperationPartEntity::getSortOrder, ProcessOperationPartEntity::getId))
                .stream()
                .map(ProcessOperationPartEntity::getPartId)
                .toList();
    }

    /** 校验所属分类与工序组均存在且未删除。 */
    private void assertCategoryAndGroupExist(Long categoryId, Long groupId, String action) {
        if (processCategoryDao.selectForUpdate(categoryId) == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "所属工序分类不存在或已删除", action, String.valueOf(categoryId));
        }
        if (processGroupDao.selectForUpdate(groupId) == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "所属工序组不存在或已删除", action, String.valueOf(groupId));
        }
    }

    /** 校验未删除工序编码全局唯一。 */
    private void assertUniqueCode(String code, Long excludeId, String action) {
        boolean exists = super.lambdaQuery()
                .select(ProcessOperationEntity::getId)
                .eq(ProcessOperationEntity::getCode, code)
                .ne(excludeId != null, ProcessOperationEntity::getId, excludeId)
                .exists();
        if (exists) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "工序编码已存在", action, code);
        }
    }

    /** 校验前置工序非自身且存在未删除。 */
    private void assertValidPreOperation(Long selfId, Long preOperationId, String action) {
        if (preOperationId == null) {
            return;
        }
        if (selfId != null && Objects.equals(selfId, preOperationId)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "前置工序不能指向当前工序自身", action, String.valueOf(selfId));
        }
        boolean exists = super.lambdaQuery()
                .select(ProcessOperationEntity::getId)
                .eq(ProcessOperationEntity::getId, preOperationId)
                .exists();
        if (!exists) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "所选前置工序不存在或已删除", action, String.valueOf(preOperationId));
        }
    }

    /** 校验四标志互斥：整床完工、整单完工、大包工序、裁剪工序最多勾选 1 项。 */
    private void assertFourFlagsMutex(int wholeBed, int wholeOrder, int bigPackage, int cut, String action) {
        int count = (wholeBed == ProcessEnums.FLAG_YES ? 1 : 0)
                + (wholeOrder == ProcessEnums.FLAG_YES ? 1 : 0)
                + (bigPackage == ProcessEnums.FLAG_YES ? 1 : 0)
                + (cut == ProcessEnums.FLAG_YES ? 1 : 0);
        if (count > 1) {
            throw businessError(UserErrorCode.PARAM_ERROR,
                    "整床完工、整单完工、大包工序、裁剪工序四项标志互斥，最多勾选一项", action, String.valueOf(count));
        }
    }

    /** 校验同分类同工序组下未删除工序中组末工序唯一。 */
    private void assertUniqueGroupLast(Long categoryId, Long groupId, Long excludeId, String action) {
        boolean exists = super.lambdaQuery()
                .select(ProcessOperationEntity::getId)
                .eq(ProcessOperationEntity::getCategoryId, categoryId)
                .eq(ProcessOperationEntity::getGroupId, groupId)
                .eq(ProcessOperationEntity::getIsGroupLast, ProcessEnums.FLAG_YES)
                .ne(excludeId != null, ProcessOperationEntity::getId, excludeId)
                .exists();
        if (exists) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "同一分类与工序组下仅允许存在一条组末工序",
                    action, categoryId + ":" + groupId);
        }
    }

    /** 校验目标部位存在未删除，且本次新关联的部位处于启用状态（原已关联停用部位允许保留）。 */
    private void assertPartsExistAndEnabled(List<Long> targetPartIds, Set<Long> allowedDisabledOldIds, String action) {
        if (targetPartIds.isEmpty()) {
            return;
        }
        List<ProcessPartEntity> parts = processPartDao.selectList(Wrappers.lambdaQuery(ProcessPartEntity.class)
                .select(ProcessPartEntity::getId, ProcessPartEntity::getStatus)
                .in(ProcessPartEntity::getId, targetPartIds));
        if (parts.size() != targetPartIds.size()) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "所选关联部位不存在或已删除", action, String.valueOf(targetPartIds.size()));
        }
        for (ProcessPartEntity part : parts) {
            if (!Objects.equals(part.getStatus(), ProcessEnums.EnableStatus.ENABLED.getValue())
                    && !allowedDisabledOldIds.contains(part.getId())) {
                throw businessError(UserErrorCode.PARAM_ERROR, "禁止新关联已停用的部位档案", action, String.valueOf(part.getId()));
            }
        }
    }

    /** 强制校验工序处于未审核状态（已审核记录锁定禁止编辑/删/调序/移类/前置生成/导入覆盖）。 */
    private void assertUnchecked(ProcessOperationEntity row, String action) {
        if (Objects.equals(row.getCheckState(), ProcessEnums.CheckState.CHECKED.getValue())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "已审核工序已锁定，请先撤销审核后再执行该操作",
                    action, String.valueOf(row.getId()));
        }
    }

    /** 悲观锁定单条未删除工序并核对版本号。 */
    private ProcessOperationEntity lockAndCheckVersion(Long id, Integer expectedVersion, String action) {
        ProcessOperationEntity current = super.baseMapper.selectForUpdate(id);
        if (current == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "工序档案不存在", action, String.valueOf(id));
        }
        if (!Objects.equals(current.getVersion(), expectedVersion)) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "工序数据已变更，请刷新后重试", action, String.valueOf(id));
        }
        return current;
    }

    /** 校验批量定位列表非空且无重复主键。 */
    private Map<Long, Integer> extractUniqueItems(ProcessOperationBatchDTO input, String action) {
        if (input == null || input.getItems() == null || input.getItems().isEmpty()) {
            throw businessError(UserErrorCode.PARAM_ERROR, "请选择要操作的工序记录", action, "empty");
        }
        Map<Long, Integer> versionById = new LinkedHashMap<>();
        for (ProcessOperationBatchDTO.Item item : input.getItems()) {
            if (versionById.putIfAbsent(item.getId(), item.getVersion()) != null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "操作列表中存在重复的工序记录", action, String.valueOf(item.getId()));
            }
        }
        return versionById;
    }

    /** 无副作用复制并规整分页/导出查询条件、触发静态表头白名单校验，并对枚举/数值与 LIKE 文本做安全预解析。 */
    ProcessOperationQueryDTO prepareSafeQuery(ProcessOperationQueryDTO query) {
        ProcessOperationQueryDTO source = query == null ? new ProcessOperationQueryDTO() : query;
        ProcessOperationQueryDTO safe = new ProcessOperationQueryDTO();
        safe.setPageNum(source.getPageNum());
        safe.setPageSize(source.getPageSize());
        safe.setSearchCount(source.getSearchCount());
        safe.setSortItemList(source.getSortItemList());
        safe.setHeaderSort(source.getHeaderSort());
        safe.setCategoryId(source.getCategoryId());
        safe.setIncludeChildren(source.getIncludeChildren());
        safe.setGroupIds(source.getGroupIds());
        safe.setPartId(source.getPartId());
        safe.setStatus(source.getStatus());
        safe.setCheckState(source.getCheckState());
        safe.setScope(source.getScope());
        if (source.getHeaderFilters() != null) {
            List<PageParam.HeaderFilter> copied = new ArrayList<>(source.getHeaderFilters().size());
            for (PageParam.HeaderFilter filter : source.getHeaderFilters()) {
                if (filter == null) {
                    copied.add(null);
                    continue;
                }
                PageParam.HeaderFilter cloned = new PageParam.HeaderFilter();
                cloned.setField(filter.getField());
                cloned.setValue(filter.getValue());
                copied.add(cloned);
            }
            safe.setHeaderFilters(copied);
        }
        PageUtil.validateHeaders(safe);
        if (safe.getPartId() != null) {
            requireOperationPermission(ProcessEnums.PERM_PART_QUERY, "缺少部位查询权限");
            if (!fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_OPERATION, FIELD_PART_IDS)) {
                throw businessError(UserErrorCode.NO_PERMISSION, "缺少工序关联部位查看权", "按部位查询工序", FIELD_PART_IDS);
            }
        }
        boolean usesGroupName = (safe.getHeaderSort() != null && "groupName".equals(safe.getHeaderSort().getField()))
                || (safe.getHeaderFilters() != null && safe.getHeaderFilters().stream()
                .anyMatch(filter -> "groupName".equals(filter.getField())));
        if (usesGroupName && !fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_GROUP, FIELD_NAME)) {
            throw businessError(UserErrorCode.NO_PERMISSION, "缺少工序组名称查看权", "工序表头校验", "groupName");
        }
        safe.setKeyword(escapeLikeTerm(source.getKeyword()));
        safe.setCode(escapeLikeTerm(source.getCode()));
        safe.setName(escapeLikeTerm(source.getName()));
        if (safe.getHeaderFilters() != null && !safe.getHeaderFilters().isEmpty()) {
            for (PageParam.HeaderFilter filter : safe.getHeaderFilters()) {
                if (filter != null) {
                    filter.setValue(normalizeHeaderFilterValue(filter.getField(), filter.getValue()));
                }
            }
        }
        return safe;
    }

    /** 按工序档案表头字段类型预解析枚举/数值或转义文本 LIKE 通配符。 */
    private String normalizeHeaderFilterValue(String field, String rawValue) {
        String trimmed = StringUtils.stripToNull(rawValue);
        if (trimmed == null) {
            return HEADER_NO_MATCH;
        }
        return switch (field) {
            case "inputPriceType" -> resolveInputPriceTypeFilter(trimmed);
            case "sendType" -> resolveOperationSendTypeFilter(trimmed);
            case "groupCompletion" -> resolveGroupCompletionFilter(trimmed);
            case "qtySource" -> resolveQtySourceFilter(trimmed);
            case "status" -> resolveEnableStatusFilter(trimmed);
            case "checkState" -> resolveCheckStateFilter(trimmed);
            case "sortOrder" -> resolveIntegerFilter(trimmed);
            case "benchmarkPrice", "operationPrice", "price", "dozenPrice", "workHours" -> resolveDecimalFilter(trimmed);
            default -> escapeLikeRaw(trimmed);
        };
    }

    /** 预解析工价录入方式表头筛选值（支持数值编码或中文描述）。 */
    private String resolveInputPriceTypeFilter(String trimmed) {
        for (ProcessEnums.InputPriceType item : ProcessEnums.InputPriceType.values()) {
            if (String.valueOf(item.getValue()).equals(trimmed) || item.getDesc().equals(trimmed)) {
                return String.valueOf(item.getValue());
            }
        }
        return HEADER_NO_MATCH;
    }

    /** 预解析交接点表头筛选值（支持数值编码或中文描述）。 */
    private String resolveOperationSendTypeFilter(String trimmed) {
        for (ProcessEnums.OperationSendType item : ProcessEnums.OperationSendType.values()) {
            if (String.valueOf(item.getValue()).equals(trimmed) || item.getDesc().equals(trimmed)) {
                return String.valueOf(item.getValue());
            }
        }
        return HEADER_NO_MATCH;
    }

    /** 预解析分组完工表头筛选值（支持字母编码或中文描述）。 */
    private String resolveGroupCompletionFilter(String trimmed) {
        for (ProcessEnums.GroupCompletion item : ProcessEnums.GroupCompletion.values()) {
            if (item.getValue().equalsIgnoreCase(trimmed) || item.getDesc().equals(trimmed)) {
                return item.getValue();
            }
        }
        return HEADER_NO_MATCH;
    }

    /** 预解析数量来源表头筛选值（支持数值编码或中文描述）。 */
    private String resolveQtySourceFilter(String trimmed) {
        for (ProcessEnums.QtySource item : ProcessEnums.QtySource.values()) {
            if (String.valueOf(item.getValue()).equals(trimmed) || item.getDesc().equals(trimmed)) {
                return String.valueOf(item.getValue());
            }
        }
        return HEADER_NO_MATCH;
    }

    /** 预解析启停状态表头筛选值（支持数值编码或中文描述）。 */
    private String resolveEnableStatusFilter(String trimmed) {
        for (ProcessEnums.EnableStatus item : ProcessEnums.EnableStatus.values()) {
            if (String.valueOf(item.getValue()).equals(trimmed) || item.getDesc().equals(trimmed)) {
                return String.valueOf(item.getValue());
            }
        }
        return HEADER_NO_MATCH;
    }

    /** 预解析审核状态表头筛选值（支持数值编码或中文描述）。 */
    private String resolveCheckStateFilter(String trimmed) {
        for (ProcessEnums.CheckState item : ProcessEnums.CheckState.values()) {
            if (String.valueOf(item.getValue()).equals(trimmed) || item.getDesc().equals(trimmed)) {
                return String.valueOf(item.getValue());
            }
        }
        return HEADER_NO_MATCH;
    }

    /** 预解析整数表头筛选值（非法值返回无命中哨兵）。 */
    private String resolveIntegerFilter(String trimmed) {
        try {
            return String.valueOf(Integer.parseInt(trimmed));
        } catch (NumberFormatException ignored) {
            return HEADER_NO_MATCH;
        }
    }

    /** 预解析小数表头筛选值（非合法数值返回无命中哨兵，防止 DECIMAL 转换错误）。 */
    private String resolveDecimalFilter(String trimmed) {
        try {
            return new BigDecimal(trimmed).toPlainString();
        } catch (NumberFormatException ignored) {
            return HEADER_NO_MATCH;
        }
    }

    /** 清理首尾空白并转义 SQL LIKE 通配符，空白返回 null。 */
    private String escapeLikeTerm(String raw) {
        String trimmed = StringUtils.stripToNull(raw);
        return trimmed == null ? null : escapeLikeRaw(trimmed);
    }

    /** 转义字符串中的 SQL LIKE 特殊字符（反斜杠、百分号、下划线）。 */
    private String escapeLikeRaw(String raw) {
        return raw == null ? null : raw.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    /** 判断同分类调序时前端视图是否存在自定义表头排序或会破坏连续性的筛选条件。 */
    private boolean hasCustomSortOrFilterForOrderMove(ProcessOperationQueryDTO query) {
        return query.getHeaderSort() != null
                || (query.getHeaderFilters() != null && !query.getHeaderFilters().isEmpty())
                || Boolean.TRUE.equals(query.getIncludeChildren())
                || (query.getGroupIds() != null && !query.getGroupIds().isEmpty())
                || query.getPartId() != null
                || StringUtils.isNotBlank(query.getKeyword())
                || StringUtils.isNotBlank(query.getCode())
                || StringUtils.isNotBlank(query.getName())
                || query.getStatus() != null
                || query.getCheckState() != null;
    }

    /** 按 categoryId 与 includeChildren 展开查询分类主键集合。 */
    private List<Long> resolveCategoryFilterIds(Long categoryId, Boolean includeChildren) {
        if (categoryId == null) {
            return null;
        }
        if (Boolean.TRUE.equals(includeChildren)) {
            return processCategoryService.listSelfAndDescendantIds(categoryId);
        }
        return List.of(categoryId);
    }

    /** 可空文本列差异写入辅助（去除首尾空白并支持显式置 NULL）。 */
    private void setTextDiff(LambdaUpdateWrapper<ProcessOperationEntity> wrapper,
                             String oldValue,
                             String rawNewValue,
                             SFunction<ProcessOperationEntity, String> getter) {
        String nextValue = StringUtils.stripToNull(rawNewValue);
        wrapper.set(!Objects.equals(oldValue, nextValue), getter, nextValue);
    }

    /** 布尔整型标志差异写入辅助。 */
    private void setFlagDiff(LambdaUpdateWrapper<ProcessOperationEntity> wrapper,
                             Integer oldValue,
                             Integer newValue,
                             SFunction<ProcessOperationEntity, Integer> getter) {
        Integer next = newValue == null ? oldValue : newValue;
        wrapper.set(!Objects.equals(oldValue, next), getter, next);
    }

    /** 精确数值相等比较（忽略尾部标度 0 差异）。 */
    private boolean decimalEquals(BigDecimal a, BigDecimal b) {
        if (a == null && b == null) {
            return true;
        }
        if (a == null || b == null) {
            return false;
        }
        return a.compareTo(b) == 0;
    }

    /** 返回非空标志位或指定默认值。 */
    private int flagOrDefault(Integer value, int defaultValue) {
        return value == null ? defaultValue : value;
    }

    /** 有序去重 ID 列表。 */
    private List<Long> deduplicateIds(List<Long> raw) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        return new ArrayList<>(new LinkedHashSet<>(raw));
    }

    /** 安全拼接防泄露下拉展示标签。 */
    private String buildSafeOptionLabel(Long id, String code, String name) {
        boolean hasCode = StringUtils.isNotBlank(code);
        boolean hasName = StringUtils.isNotBlank(name);
        if (hasCode && hasName) {
            return code + " - " + name;
        }
        if (hasName) {
            return name;
        }
        if (hasCode) {
            return code;
        }
        return String.valueOf(id);
    }

    /** 校验当前登录用户具备指定操作权。 */
    private void requireOperationPermission(String permissionCode, String message) {
        RequestUser user = RequestUtil.getRequestUser();
        if (user != null && Boolean.TRUE.equals(user.getAdministratorFlag())) {
            return;
        }
        UserPermission permission = RequestUtil.getUserPermission();
        if (permission == null || permission.getPermissionList() == null
                || !permission.getPermissionList().contains(permissionCode)) {
            throw businessError(UserErrorCode.NO_PERMISSION, message, "权限校验", permissionCode);
        }
    }

    /** 事务提交后发布工序档案（403）数据变更审计事件。 */
    private void publishAuditEventAfterCommit(Long targetId,
                                              DataChangeLogActionEnum action,
                                              String operation,
                                              List<AuditFieldChange> fields) {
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
        List<AuditFieldChange> safeFields = fields == null ? List.of() : List.copyOf(fields);
        String summary = safeFields.isEmpty() ? operation : operation + "，变更字段 " + safeFields.size() + " 个";
        DataChangeAuditEventCommand event = new DataChangeAuditEventCommand(
                context,
                targetId,
                DataChangeLogBusinessTypeEnum.PROCESS_OPERATION_VALUE,
                action.getValue(),
                AuditChangeSourceTypeEnum.HUMAN.getValue(),
                null,
                operation,
                null,
                null,
                null,
                null,
                summary,
                safeFields
        );
        if (TransactionSynchronizationManager.isSynchronizationActive()
                && TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    auditEventPublisher.publish(event);
                }
            });
            return;
        }
        auditEventPublisher.publish(event);
    }

    /** 格式化导出布尔标志文本。 */
    private String formatFlag(Integer flag) {
        return Objects.equals(flag, ProcessEnums.FLAG_YES) ? TEXT_YES : TEXT_NO;
    }

    /** 格式化导出高精度十进制文本。 */
    private String formatDecimal(BigDecimal value) {
        return value == null ? "" : value.stripTrailingZeros().toPlainString();
    }

    /** 格式化导出时间文本。 */
    private String formatDateTime(LocalDateTime time) {
        return time == null ? "" : DateUtil.format(time, DateFormatterEnum.YMD_HMS);
    }

    /** 统一记录错误日志并构造业务异常。 */
    private BusinessException businessError(UserErrorCode code, String message, String operation, String keyValue) {
        BusinessException exception = new BusinessException(code, message);
        log.error("{} - {}, target: {}", BIZ_NAME, operation, keyValue, exception);
        return exception;
    }
}
