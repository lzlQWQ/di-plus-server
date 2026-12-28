package com.diluxue.diplus.boot.module.business.material.control.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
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
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.datachangelog.domain.vo.DataChangeLogVO;
import com.diluxue.diplus.base.module.support.dict.dao.DictDataDao;
import com.diluxue.diplus.base.module.support.dict.domain.entity.DictDataEntity;
import com.diluxue.diplus.boot.module.business.material.category.dao.MaterialCategoryDao;
import com.diluxue.diplus.boot.module.business.material.category.domain.entity.MaterialCategoryEntity;
import com.diluxue.diplus.boot.module.business.material.control.constant.MaterialOverageControlEnums;
import com.diluxue.diplus.boot.module.business.material.control.dao.MaterialOverageControlDao;
import com.diluxue.diplus.boot.module.business.material.control.domain.bo.MaterialOverageControlPreparedBO;
import com.diluxue.diplus.boot.module.business.material.control.domain.dto.MaterialOverageControlActionDTO;
import com.diluxue.diplus.boot.module.business.material.control.domain.dto.MaterialOverageControlBatchSaveDTO;
import com.diluxue.diplus.boot.module.business.material.control.domain.dto.MaterialOverageControlRowDTO;
import com.diluxue.diplus.boot.module.business.material.control.domain.dto.query.MaterialOverageControlQueryDTO;
import com.diluxue.diplus.boot.module.business.material.control.domain.dto.query.MaterialOverageSupplierQueryDTO;
import com.diluxue.diplus.boot.module.business.material.control.domain.entity.MaterialOverageControlEntity;
import com.diluxue.diplus.boot.module.business.material.control.domain.vo.MaterialOverageControlExcelVO;
import com.diluxue.diplus.boot.module.business.material.control.domain.vo.MaterialOverageControlLogVO;
import com.diluxue.diplus.boot.module.business.material.control.domain.vo.MaterialOverageControlSupplierVO;
import com.diluxue.diplus.boot.module.business.material.control.domain.vo.MaterialOverageControlVO;
import com.diluxue.diplus.boot.module.business.material.control.service.MaterialOverageControlService;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.dao.PartnerArchiveDao;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DeadlockLoserDataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 物料超数控制核心业务服务实现。
 *
 * <p>完整实现双维度（供应商/物料 × 按物料/按物料分类）超数规则管理：12 种单据类别与供应商限制、
 * 面辅料品类一致校验、控制方式互斥与 D01 切换清空权限校验、{@code overLimit > 0} 约束、
 * {@code REPEATABLE_READ} 隔离级别下按字典序锁定全部新旧维度重查 {@code (minQty, maxQty]} 不重叠并转译死锁/唯一冲突、
 * 独立带版本删除与单级条件审核/撤审、15 列同步导入事务保存、跨页导出及受限面辅料 201/202 范围保护。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MaterialOverageControlServiceImpl
        extends ServiceImpl<MaterialOverageControlDao, MaterialOverageControlEntity>
        implements MaterialOverageControlService {
    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.system.design.PageDesignService pageFields;


    /** 日志所属业务名称。 */
    private static final String BIZ_NAME = "物料超数控制";

    /** 物料超数控制字段权限资源标识。 */
    private static final String RESOURCE_CONTROL = MaterialOverageControlEnums.RESOURCE_MATERIAL_CONTROL;

    /** 供应商字段权限资源标识。 */
    private static final String RESOURCE_SUPPLIER = PartnerArchiveEnum.SUPPLIER.getFieldResourceCode();

    /** 物料分类字段权限资源标识。 */
    private static final String RESOURCE_MATERIAL_CATEGORY = "materialCategory";

    /** 面料档案字段权限资源标识。 */
    private static final String RESOURCE_MATERIAL_FABRIC = MaterialArchive.FABRIC.resource;

    /** 辅料档案字段权限资源标识。 */
    private static final String RESOURCE_MATERIAL_ACCESSORY = MaterialArchive.ACCESSORY.resource;

    /** 系统员工字段权限资源标识。 */
    private static final String RESOURCE_SYSTEM_USER = "systemUser";

    /** 面料档案查询操作权限码。 */
    private static final String PERM_MATERIAL_FABRIC_QUERY = MaterialArchive.FABRIC.permission + "query";

    /** 辅料档案查询操作权限码。 */
    private static final String PERM_MATERIAL_ACCESSORY_QUERY = MaterialArchive.ACCESSORY.permission + "query";

    /** 面料类别对应的物料类型字典值集合（与 MaterialItemDao.categoryAccessory 保持一致）。 */
    private static final Set<String> FABRIC_KIND_DICT_VALUES = Set.of("面料", "纱线");

    /** 区间下界为空时的哨兵值（严格小于任意非负数量）。 */
    private static final BigDecimal NEGATIVE_INF_SENTINEL = BigDecimal.valueOf(-1);

    /** 表头无法匹配任何合法枚举或数字时的哨兵筛选值。 */
    private static final String HEADER_NO_MATCH = "__NO_MATCH__";

    /** 条件更新期望受影响行数。 */
    private static final int EXPECTED_AFFECTED_ROWS = 1;

    /** 默认排序序号。 */
    private static final int DEFAULT_SORT_ORDER = 0;

    /** 乐观锁初始版本号。 */
    private static final int INITIAL_VERSION = 0;

    /** MySQL 死锁错误号（ER_LOCK_DEADLOCK）。 */
    private static final int MYSQL_ERR_DEADLOCK = 1213;

    /** MySQL 锁等待超时错误号（ER_LOCK_WAIT_TIMEOUT）。 */
    private static final int MYSQL_ERR_LOCK_WAIT_TIMEOUT = 1205;

    /** MySQL 唯一索引重复键错误号（ER_DUP_ENTRY）。 */
    private static final int MYSQL_ERR_DUP_ENTRY = 1062;

    /** 字段标识常量集合，消除散落魔法值。 */
    private static final String FIELD_BILL_TYPE = "billType";
    private static final String FIELD_PROVIDER_ID = "providerId";
    private static final String FIELD_MATE_TYPE = "mateType";
    private static final String FIELD_MATERIAL_ID = "materialId";
    private static final String FIELD_CATEGORY_ID = "categoryId";
    private static final String FIELD_DATA_TYPE = "dataType";
    private static final String FIELD_SUPER_NUMBER_TYPE = "superNumberType";
    private static final String FIELD_SORT_ORDER = "sortOrder";
    private static final String FIELD_MIN_QTY = "minQty";
    private static final String FIELD_MAX_QTY = "maxQty";
    private static final String FIELD_CONTROL_TYPE = "controlType";
    private static final String FIELD_OVER_RATE = "overRate";
    private static final String FIELD_OVER_QTY = "overQty";
    private static final String FIELD_OVER_LIMIT = "overLimit";
    private static final String FIELD_REMARK = "remark";
    private static final String FIELD_CHECK_STATE = "checkState";
    private static final String FIELD_CHECK_BY = "checkBy";
    private static final String FIELD_CODE = "code";
    private static final String FIELD_NAME = "name";
    private static final String FIELD_REAL_NAME = "realName";

    private final FieldAccess fieldAccess;
    private final DataScopeResolver dataScopeResolver;
    private final PartnerArchiveDao partnerArchiveDao;
    private final MaterialItemDao materialItemDao;
    private final MaterialCategoryDao materialCategoryDao;
    private final DictDataDao dictDataDao;
    private final UserService userService;
    private final DataChangeLogDao dataChangeLogDao;
    private final AuditEventPublisher auditEventPublisher;

    /**
     * 分页查询「供应商」模式下的左侧供应商摘要列表。
     *
     * <p>执行流程：步骤一 -> 校验分页参数合法性并忽略自由排序 ->
     * 步骤二 -> 通过 PartnerArchiveDao 单表分页查询未删除供应商（archive_type=1） ->
     * 步骤三 -> 映射为受 partnerSupplier 字段权保护的摘要视图返回。</p>
     *
     * @param query 供应商编码/名称分页查询条件
     * @return 供应商摘要分页视图
     */
    @Override
    public PageResult<MaterialOverageControlSupplierVO> querySupplierPage(MaterialOverageSupplierQueryDTO query) {
        log.info("{} - 分页查询左侧供应商列表, pageNum: {}", BIZ_NAME, query.getPageNum());
        validatePositivePaging(query, "查询供应商列表");
        // 仅接受登记的供应商表头排序，创建时间与主键作为稳定次序。
        query.setSortItemList(null);

        Page<PartnerArchiveEntity> page = PageUtil.convert2PageQuery(query);
        LambdaQueryWrapper<PartnerArchiveEntity> wrapper = Wrappers.lambdaQuery(PartnerArchiveEntity.class)
                .select(
                        PartnerArchiveEntity::getId,
                        PartnerArchiveEntity::getCode,
                        PartnerArchiveEntity::getName,
                        PartnerArchiveEntity::getStatus,
                        PartnerArchiveEntity::getCreateTime
                )
                .eq(PartnerArchiveEntity::getArchiveType, PartnerArchiveEnum.SUPPLIER_VALUE);
        // 仅对具备查看权的供应商编码或名称列执行关键词匹配，阻断无权列侧信道探测
        String keyword = StringUtils.stripToNull(query.getKeyword());
        if (keyword != null) {
            boolean canViewCode = fieldAccess.canView(RESOURCE_SUPPLIER, FIELD_CODE);
            boolean canViewName = fieldAccess.canView(RESOURCE_SUPPLIER, FIELD_NAME);
            if (!canViewCode && !canViewName) {
                return PageUtil.convert2PageResult(page, List.of());
            }
            if (canViewCode && canViewName) {
                wrapper.and(w -> w.like(PartnerArchiveEntity::getCode, keyword)
                        .or()
                        .like(PartnerArchiveEntity::getName, keyword));
            } else if (canViewCode) {
                wrapper.like(PartnerArchiveEntity::getCode, keyword);
            } else {
                wrapper.like(PartnerArchiveEntity::getName, keyword);
            }
        }
        PageUtil.applyHeaders(query, wrapper, Map.of(
                FIELD_CODE, PartnerArchiveEntity::getCode,
                FIELD_NAME, PartnerArchiveEntity::getName))
                .orderByDesc(PartnerArchiveEntity::getCreateTime)
                .orderByDesc(PartnerArchiveEntity::getId);

        Page<PartnerArchiveEntity> resultPage = partnerArchiveDao.selectPage(page, wrapper);
        List<MaterialOverageControlSupplierVO> records = new ArrayList<>(resultPage.getRecords().size());
        for (PartnerArchiveEntity entity : resultPage.getRecords()) {
            MaterialOverageControlSupplierVO vo = new MaterialOverageControlSupplierVO();
            vo.setId(entity.getId());
            vo.setCode(entity.getCode());
            vo.setName(entity.getName());
            vo.setStatus(entity.getStatus());
            records.add(vo);
        }
        return PageUtil.convert2PageResult(resultPage, records);
    }

    /**
     * 分页查询物料超数控制规则列表（含表头筛选排序、审计/审核姓名填充与 201/202 物料权限保护）。
     *
     * <p>执行流程：步骤一 -> 校验分页与维度上下文、规范化表头筛选并核验跨资源查看权 ->
     * 步骤二 -> 执行主表联表分页查询 ->
     * 步骤三 -> 批量填充审计与审核人姓名（清除列表人员主键）并按 201/202 范围保护受限面辅料行。</p>
     *
     * @param query 规则筛选与表头排序参数
     * @return 规则分页视图结果
     */
    @Override
    public PageResult<MaterialOverageControlVO> queryPage(MaterialOverageControlQueryDTO query) {
        log.info("{} - 分页查询规则列表, billType: {}", BIZ_NAME, query.getBillType());
        validatePositivePaging(query, "分页查询规则");
        MaterialAccessContext materialAccess = resolveMaterialAccessContext();
        MaterialOverageControlDao.QueryFilterScope filterScope = buildQueryFilterScope(materialAccess);
        MaterialOverageControlQueryDTO safeQuery = prepareSafeQuery(query, true, filterScope);
        Page<?> page = PageUtil.convert2PageQuery(safeQuery);
        safeQuery.prepareFilters(pageFields, "materialControl", query==null ? null : query.getExtensionFilter());
        List<MaterialOverageControlVO> rows = super.baseMapper.queryPage(page, safeQuery, filterScope);
        enrichAndProtectViews(rows, materialAccess);
        return PageUtil.convert2PageResult(page, rows);
    }

    /**
     * 在 REPEATABLE_READ 事务内批量保存物料超数控制规则（仅新增与修改，不含删除）。
     *
     * <p>执行流程：步骤一 -> 校验上下文与新增/修改操作权 ->
     * 步骤二 -> 按主键升序锁定待改行，校验存在、待审核状态与乐观锁版本 ->
     * 步骤三 -> 逐行按 submittedFields 与字段改权合并（含 materialReadonly 保护与 D01 切换 controlType 清空权限校验） ->
     * 步骤四 -> 校验外部主数据存在/启用/201或202范围/品类一致与数值区间合法性 ->
     * 步骤五 -> 收集全部旧维度与新维度按字典序通过 idx_dimension 加锁，锁内重查全维度 (minQty, maxQty] 不重叠 ->
     * 步骤六 -> 复核会话、执行新增与有变更行的带版本更新（死锁/唯一冲突转明确并发冲突 30038）并投递 202 变更日志。</p>
     *
     * @param input 维度上下文及待新增/修改的规则行列表
     */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.REPEATABLE_READ)
    public void saveBatch(MaterialOverageControlBatchSaveDTO input) {
        log.info("{} - 批量保存规则开始, rowCount: {}", BIZ_NAME, input.getRows().size());
        Integer ctxBillType = input.getBillType();
        Integer ctxMateType = input.getMateType();
        Long ctxProviderId = normalizeContextProviderId(ctxBillType, input.getProviderId(), "批量保存");

        // 1. 按批内是否含新增行与修改行分别校验操作权限
        boolean hasCreate = false;
        boolean hasUpdate = false;
        Map<Long, Integer> updateVersionById = new LinkedHashMap<>();
        for (int i = 0; i < input.getRows().size(); i++) {
            MaterialOverageControlRowDTO row = input.getRows().get(i);
            int rowNo = i + 1;
            if (row.getId() == null) {
                hasCreate = true;
            } else {
                hasUpdate = true;
                if (row.getVersion() == null) {
                    throw businessError(UserErrorCode.PARAM_ERROR,
                            "第 " + rowNo + " 行编辑规则必须提供乐观锁版本号", "批量保存", String.valueOf(row.getId()));
                }
                if (updateVersionById.put(row.getId(), row.getVersion()) != null) {
                    throw businessError(UserErrorCode.PARAM_ERROR,
                            "批量保存中存在重复的规则 ID，请核对后重试", "批量保存", String.valueOf(row.getId()));
                }
            }
        }
        if (hasCreate && !hasPermission(MaterialOverageControlEnums.PERM_CREATE)) {
            throw businessError(UserErrorCode.NO_PERMISSION, "缺少物料超数控制新建权限", "批量保存", "create");
        }
        if (hasUpdate && !hasPermission(MaterialOverageControlEnums.PERM_UPDATE)) {
            throw businessError(UserErrorCode.NO_PERMISSION, "缺少物料超数控制编辑权限", "批量保存", "update");
        }

        // 2. 按主键升序锁定全部待改旧行，校验存在性、未审核状态与版本号
        Map<Long, MaterialOverageControlEntity> oldById = new HashMap<>();
        if (!updateVersionById.isEmpty()) {
            List<Long> sortedIds = updateVersionById.keySet().stream().sorted().toList();
            List<MaterialOverageControlEntity> locked = super.baseMapper.selectByIdsForUpdate(sortedIds);
            if (locked.size() != sortedIds.size()) {
                throw businessError(UserErrorCode.DATA_NOT_EXIST,
                        "存在已删除或不存在的物料超数控制规则，请刷新后重试", "批量保存", String.valueOf(sortedIds.size()));
            }
            for (MaterialOverageControlEntity entity : locked) {
                if (!MaterialOverageControlEnums.CheckState.PENDING.equalsValue(entity.getCheckState())) {
                    throw businessError(UserErrorCode.PARAM_ERROR,
                            "存在已审核规则，已审核规则锁定禁止编辑", "批量保存", String.valueOf(entity.getId()));
                }
                if (!Objects.equals(entity.getVersion(), updateVersionById.get(entity.getId()))) {
                    throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT,
                            "物料超数控制规则已被他人修改，请刷新后重试", "批量保存", String.valueOf(entity.getId()));
                }
                oldById.put(entity.getId(), entity);
            }
        }

        // 3. 预加载当前用户面辅料 201/202 数据范围与原行关联物料，用于服务端独立判定 materialReadonly
        MaterialAccessContext materialAccess = resolveMaterialAccessContext();
        Set<Long> oldMaterialIds = oldById.values().stream()
                .map(MaterialOverageControlEntity::getMaterialId)
                .filter(id -> id != null && id > MaterialOverageControlEnums.NONE_ID)
                .collect(Collectors.toSet());
        Map<Long, MaterialItemEntity> oldMaterialMap = loadMaterialMap(oldMaterialIds);

        // 4. 逐行按 submittedFields 与字段修改权合并，构建目标实体列表
        List<PendingSaveRow> pendingRows = new ArrayList<>(input.getRows().size());
        Set<Long> providerIdsToLoad = new LinkedHashSet<>();
        Set<Long> materialIdsToLoad = new LinkedHashSet<>(oldMaterialIds);
        Set<Long> categoryIdsToLoad = new LinkedHashSet<>();

        for (int i = 0; i < input.getRows().size(); i++) {
            MaterialOverageControlRowDTO row = input.getRows().get(i);
            int rowNo = i + 1;
            MaterialOverageControlEntity old = row.getId() == null ? null : oldById.get(row.getId());
            MaterialOverageControlEntity target = (old == null)
                    ? buildNewEntityFromRow(row, rowNo, ctxBillType, ctxMateType, ctxProviderId)
                    : mergeExistingEntityFromRow(row, rowNo, old, oldMaterialMap, materialAccess);

            if (target.getProviderId() != null && target.getProviderId() > MaterialOverageControlEnums.NONE_ID) {
                providerIdsToLoad.add(target.getProviderId());
            }
            if (target.getMaterialId() != null && target.getMaterialId() > MaterialOverageControlEnums.NONE_ID) {
                materialIdsToLoad.add(target.getMaterialId());
            }
            if (target.getCategoryId() != null && target.getCategoryId() > MaterialOverageControlEnums.NONE_ID) {
                categoryIdsToLoad.add(target.getCategoryId());
            }
            pendingRows.add(new PendingSaveRow(rowNo, old, target));
        }

        // 5. 批量加载关联供应商、面辅料与物料分类及品类，逐行校验全部业务规则
        Map<Long, PartnerArchiveEntity> supplierMap = loadSupplierMap(providerIdsToLoad);
        Map<Long, MaterialItemEntity> materialMap = loadMaterialMap(materialIdsToLoad);
        Map<Long, MaterialCategoryEntity> categoryMap = loadCategoryMap(categoryIdsToLoad);
        Map<Long, Integer> categoryAccessoryMap = loadCategoryAccessoryFlagMap(categoryMap.values());

        for (PendingSaveRow pending : pendingRows) {
            validateTargetEntity(pending.rowNo(), pending.oldEntity(), pending.targetEntity(),
                    supplierMap, materialMap, categoryMap, categoryAccessoryMap, materialAccess);
        }

        // 6. 收集全部涉及的旧维度与新维度，按字典序依次通过 idx_dimension 加排他锁并在锁内重查不重叠
        TreeSet<DimensionKey> lockedDimensions = new TreeSet<>();
        Set<DimensionKey> targetDimensions = new LinkedHashSet<>();
        Set<Long> modifiedIds = new HashSet<>(oldById.keySet());
        for (PendingSaveRow pending : pendingRows) {
            if (pending.oldEntity() != null) {
                lockedDimensions.add(DimensionKey.of(pending.oldEntity()));
            }
            DimensionKey newDim = DimensionKey.of(pending.targetEntity());
            lockedDimensions.add(newDim);
            targetDimensions.add(newDim);
        }

        try {
            // 按字典序锁定全部旧维度与新维度，避免交叉维度加锁死锁，同时在 REPEATABLE_READ 下封堵空维度并发盲区
            Map<DimensionKey, List<MaterialOverageControlEntity>> dbRowsByDim = new HashMap<>();
            for (DimensionKey dim : lockedDimensions) {
                List<MaterialOverageControlEntity> existing = super.baseMapper.selectByDimensionForUpdate(
                        dim.billType(), dim.providerId(), dim.mateType(),
                        dim.materialId(), dim.categoryId(), dim.dataType());
                dbRowsByDim.put(dim, existing);
            }

            // 按目标维度汇总「库内保留行 + 本次目标行」重查区间 (minQty, maxQty] 不重叠
            Map<DimensionKey, List<IntervalEntry>> entriesByDim = new LinkedHashMap<>();
            for (DimensionKey dim : targetDimensions) {
                List<IntervalEntry> entries = new ArrayList<>();
                for (MaterialOverageControlEntity dbRow : dbRowsByDim.getOrDefault(dim, List.of())) {
                    if (!modifiedIds.contains(dbRow.getId())) {
                        entries.add(IntervalEntry.fromDb(dbRow));
                    }
                }
                entriesByDim.put(dim, entries);
            }
            for (PendingSaveRow pending : pendingRows) {
                DimensionKey newDim = DimensionKey.of(pending.targetEntity());
                entriesByDim.get(newDim).add(IntervalEntry.fromPending(pending.rowNo(), pending.targetEntity()));
            }
            for (Map.Entry<DimensionKey, List<IntervalEntry>> entry : entriesByDim.entrySet()) {
                assertNonOverlappingIntervals(entry.getValue(), "批量保存");
            }

            // 7. 复核当前会话并落盘（仅写新增行与实际有字段变化的修改行），并登记提交后变更日志
            RequestUtil.verifyCurrentSession();
            for (PendingSaveRow pending : pendingRows) {
                MaterialOverageControlEntity old = pending.oldEntity();
                MaterialOverageControlEntity target = pending.targetEntity();
                if (old == null) {
                    target.setCheckState(MaterialOverageControlEnums.CheckState.PENDING.getValue());
                    target.setCheckBy(null);
                    target.setCheckTime(null);
                    target.setVersion(INITIAL_VERSION);
                    if (!super.save(target)) {
                        throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT,
                                "保存物料超数控制规则失败，请刷新后重试", "批量保存", String.valueOf(pending.rowNo()));
                    }
                    var dynamicValues=input.getRows().get(pending.rowNo()-1).getExtensions();
                    pageFields.save("materialControl",target.getId(),dynamicValues,true);
                    publishAuditEventAfterCommit(target.getId(), DataChangeLogActionEnum.INSERT,
                            "新增物料超数控制规则", buildCreateAuditChanges(target));
                } else {
                    List<AuditFieldChange> diffChanges = collectDiffChanges(old, target);
                    // 以原行号定位本次提交，不能用排序后的下标串行写入其他规则。
                    var extensions = input.getRows().get(pending.rowNo() - 1).getExtensions();
                    boolean extensionsChanged = extensions != null
                            && pageFields.save("materialControl", old.getId(), extensions, false);
                    if (diffChanges.isEmpty() && !extensionsChanged) {
                        continue;
                    }
                    persistModifiedRow(old, target);
                    publishAuditEventAfterCommit(old.getId(), DataChangeLogActionEnum.UPDATE,
                            "修改物料超数控制规则", diffChanges);
                }
            }
        } catch (DataAccessException ex) {
            throw translateConcurrencyException(ex, "批量保存");
        }
        log.info("{} - 批量保存规则完成, rowCount: {}", BIZ_NAME, pendingRows.size());
    }

    /**
     * 独立批量逻辑删除待审核规则（任一已审核或版本冲突整批拒绝）。
     *
     * <p>执行流程：步骤一 -> 校验并去重定位项 ->
     * 步骤二 -> 按主键升序锁行校验全部存在、全部待审核且版本匹配 ->
     * 步骤三 -> 复核会话，逐条执行带状态与版本的条件逻辑删除并校验影响行数为 1，提交后投递 202 日志。</p>
     *
     * @param input 带版本号的目标规则定位列表
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(MaterialOverageControlActionDTO input) {
        Map<Long, Integer> versionById = deduplicateActionItems(input.getItems(), "删除规则");
        List<Long> sortedIds = versionById.keySet().stream().sorted().toList();
        log.info("{} - 批量逻辑删除规则开始, count: {}", BIZ_NAME, sortedIds.size());

        List<MaterialOverageControlEntity> locked = lockAndVerifyActionTargets(
                sortedIds, versionById, MaterialOverageControlEnums.CheckState.PENDING.getValue(),
                "已审核规则锁定禁止删除，请先撤消审核后再删除", "删除规则");

        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        for (MaterialOverageControlEntity row : locked) {
            int affected = super.baseMapper.softDeleteByIdAndVersion(
                    row.getId(), row.getVersion(), operatorId, now);
            if (affected != EXPECTED_AFFECTED_ROWS) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT,
                        "规则状态或版本已变更，请刷新后重试", "删除规则", String.valueOf(row.getId()));
            }
            publishAuditEventAfterCommit(row.getId(), DataChangeLogActionEnum.DELETE,
                    "删除物料超数控制规则", List.of(fieldChange("deleted", "删除状态", "有效", "已删除")));
        }
        log.info("{} - 批量逻辑删除规则完成, count: {}", BIZ_NAME, locked.size());
    }

    /**
     * 单条或批量审核物料超数控制规则（待审核 → 已审核）。
     *
     * <p>执行流程：步骤一 -> 校验并委托统一条件审核状态流转方法执行 0 -> 1 流转。</p>
     *
     * @param input 带版本号的目标规则定位列表
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void audit(MaterialOverageControlActionDTO input) {
        executeAuditTransition(input,
                MaterialOverageControlEnums.CheckState.PENDING.getValue(),
                MaterialOverageControlEnums.CheckState.APPROVED.getValue(),
                "存在已审核规则，无法重复审核",
                "审核物料超数控制规则");
    }

    /**
     * 单条或批量撤消审核物料超数控制规则（已审核 → 待审核）。
     *
     * <p>执行流程：步骤一 -> 校验并委托统一条件审核状态流转方法执行 1 -> 0 流转并清空审核人与审核时间。</p>
     *
     * @param input 带版本号的目标规则定位列表
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void unaudit(MaterialOverageControlActionDTO input) {
        executeAuditTransition(input,
                MaterialOverageControlEnums.CheckState.APPROVED.getValue(),
                MaterialOverageControlEnums.CheckState.PENDING.getValue(),
                "存在待审核规则，无法执行撤消审核",
                "撤消审核物料超数控制规则");
    }

    /**
     * 在 REPEATABLE_READ 事务内整批保存经导入器校验通过的规则（仅新增、默认待审核）。
     *
     * <p>执行流程：步骤一 -> 收集全部导入准备对象涉及的控制维度并按字典序加排他锁 ->
     * 步骤二 -> 在锁内结合数据库最新现状重新校验批内与库内区间 (minQty, maxQty] 不重叠 ->
     * 步骤三 -> 复核会话、逐条新增待审核规则（捕获死锁/唯一键冲突转 30038）并投递 202 变更日志。</p>
     *
     * @param prepared 导入器校验通过的准备对象列表
     */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.REPEATABLE_READ)
    public void saveImported(List<MaterialOverageControlPreparedBO> prepared) {
        log.info("{} - 整批事务保存导入规则开始, count: {}", BIZ_NAME, prepared.size());
        TreeSet<DimensionKey> lockedDimensions = new TreeSet<>();
        for (MaterialOverageControlPreparedBO bo : prepared) {
            lockedDimensions.add(DimensionKey.of(bo));
        }

        try {
            Map<DimensionKey, List<IntervalEntry>> entriesByDim = new LinkedHashMap<>();
            for (DimensionKey dim : lockedDimensions) {
                List<MaterialOverageControlEntity> dbRows = super.baseMapper.selectByDimensionForUpdate(
                        dim.billType(), dim.providerId(), dim.mateType(),
                        dim.materialId(), dim.categoryId(), dim.dataType());
                List<IntervalEntry> entries = new ArrayList<>(dbRows.size());
                for (MaterialOverageControlEntity dbRow : dbRows) {
                    entries.add(IntervalEntry.fromDb(dbRow));
                }
                entriesByDim.put(dim, entries);
            }
            for (MaterialOverageControlPreparedBO bo : prepared) {
                entriesByDim.get(DimensionKey.of(bo)).add(IntervalEntry.fromPrepared(bo));
            }
            for (List<IntervalEntry> entries : entriesByDim.values()) {
                assertNonOverlappingIntervals(entries, "导入保存");
            }

            RequestUtil.verifyCurrentSession();
            for (MaterialOverageControlPreparedBO bo : prepared) {
                MaterialOverageControlEntity entity = toEntityFromPrepared(bo);
                if (!super.save(entity)) {
                    throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT,
                            "导入第 " + bo.getRowNumber() + " 行写入失败，请重试", "导入保存", String.valueOf(bo.getRowNumber()));
                }
                pageFields.save("materialControl", entity.getId(), null, true);
                publishAuditEventAfterCommit(entity.getId(), DataChangeLogActionEnum.INSERT,
                        "导入物料超数控制规则", buildCreateAuditChanges(entity));
            }
        } catch (DataAccessException ex) {
            throw translateConcurrencyException(ex, "导入保存");
        }
        log.info("{} - 整批事务保存导入规则完成, count: {}", BIZ_NAME, prepared.size());
    }

    /**
     * 按当前筛选排序查询跨页全量导出数据（上限 10,000 行，服务端枚举转中文并裁剪受限面辅料）。
     *
     * <p>执行流程：步骤一 -> 规范化查询条件与表头权限 ->
     * 步骤二 -> 最多拉取 10,001 条记录，空数据或超上限直接抛业务异常拒绝生成文件 ->
     * 步骤三 -> 填充审核/审计姓名并按 201/202 范围裁剪面辅料，转换为中文可读 Excel 导出视图返回。</p>
     *
     * @param query 规则筛选与表头排序参数
     * @return 受控 Excel 导出视图列表
     */
    @Override
    public List<MaterialOverageControlExcelVO> queryExportData(MaterialOverageControlQueryDTO query) {
        log.info("{} - 查询跨页全量导出数据, billType: {}", BIZ_NAME, query.getBillType());
        MaterialAccessContext materialAccess = resolveMaterialAccessContext();
        MaterialOverageControlDao.QueryFilterScope filterScope = buildQueryFilterScope(materialAccess);
        MaterialOverageControlQueryDTO safeQuery = prepareSafeQuery(query, false, filterScope);
        List<MaterialOverageControlVO> rows = super.baseMapper.queryExportList(
                safeQuery, filterScope, MaterialOverageControlEnums.MAX_EXPORT_ROWS + 1);
        if (rows.isEmpty()) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "暂无可导出的物料超数控制数据", "导出规则", "0");
        }
        if (rows.size() > MaterialOverageControlEnums.MAX_EXPORT_ROWS) {
            throw businessError(UserErrorCode.PARAM_ERROR,
                    "导出数据超过 " + MaterialOverageControlEnums.MAX_EXPORT_ROWS + " 行上限，请缩小筛选条件后重试",
                    "导出规则", String.valueOf(rows.size()));
        }
        enrichAndProtectViews(rows, materialAccess);

        List<MaterialOverageControlExcelVO> exportRows = new ArrayList<>(rows.size());
        for (MaterialOverageControlVO row : rows) {
            MaterialOverageControlExcelVO excel = new MaterialOverageControlExcelVO();
            excel.setBillType(MaterialOverageControlEnums.BillType.describe(row.getBillType()));
            excel.setProviderCode(nullToEmpty(row.getProviderCode()));
            excel.setProviderName(nullToEmpty(row.getProviderName()));
            excel.setMateType(MaterialOverageControlEnums.MateType.describe(row.getMateType()));
            excel.setMaterialCode(nullToEmpty(row.getMaterialCode()));
            excel.setMaterialName(nullToEmpty(row.getMaterialName()));
            excel.setCategoryCode(nullToEmpty(row.getCategoryCode()));
            excel.setCategoryName(nullToEmpty(row.getCategoryName()));
            excel.setDataType(MaterialOverageControlEnums.DataType.describe(row.getDataType()));
            excel.setSuperNumberType(MaterialOverageControlEnums.SuperNumberType.describe(row.getSuperNumberType()));
            excel.setSortOrder(row.getSortOrder() == null ? "" : String.valueOf(row.getSortOrder()));
            excel.setMinQty(formatDecimal(row.getMinQty()));
            excel.setMaxQty(formatDecimal(row.getMaxQty()));
            excel.setControlType(MaterialOverageControlEnums.ControlType.describe(row.getControlType()));
            excel.setOverRate(formatDecimal(row.getOverRate()));
            excel.setOverQty(formatDecimal(row.getOverQty()));
            excel.setOverLimit(formatDecimal(row.getOverLimit()));
            excel.setRemark(nullToEmpty(row.getRemark()));
            excel.setCheckState(MaterialOverageControlEnums.CheckState.describe(row.getCheckState()));
            excel.setCheckByName(nullToEmpty(row.getCheckByName()));
            excel.setCheckTime(formatDateTime(row.getCheckTime()));
            excel.setCreateByName(nullToEmpty(row.getCreateByName()));
            excel.setCreateTime(formatDateTime(row.getCreateTime()));
            excel.setUpdateByName(nullToEmpty(row.getUpdateByName()));
            excel.setUpdateTime(formatDateTime(row.getUpdateTime()));
            exportRows.add(excel);
        }
        return exportRows;
    }

    /**
     * 分页查询指定规则的受控变更摘要日志（强制绑定业务类型 202）。
     *
     * <p>执行流程：步骤一 -> 校验规则主键与存在性 ->
     * 步骤二 -> 强制绑定业务类型 202 与 targetDataId 执行日志分页查询 ->
     * 步骤三 -> 按 systemUser.realName 查看权与管理员标识裁剪操作人字段返回。</p>
     *
     * @param id    规则主键 ID
     * @param query 日志分页与筛选参数
     * @return 受控变更摘要日志分页结果
     */
    @Override
    public PageResult<MaterialOverageControlLogVO> queryLogs(Long id, DataChangeLogQueryDTO query) {
        if (id == null || id <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "规则主键 ID 不合法", "查询变更日志", String.valueOf(id));
        }
        RequestUtil.verifyCurrentSession();
        boolean exists = super.baseMapper.exists(Wrappers.lambdaQuery(MaterialOverageControlEntity.class)
                .eq(MaterialOverageControlEntity::getId, id));
        if (!exists) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "物料超数控制规则不存在", "查询变更日志", String.valueOf(id));
        }
        DataChangeLogQueryDTO safeQuery = copySafeLogQuery(query, id);
        Page<?> page = PageUtil.convert2PageQuery(safeQuery);
        List<DataChangeLogVO> rawList = dataChangeLogDao.queryByTarget(page, safeQuery);

        boolean canViewOperatorName = fieldAccess.canView(RESOURCE_SYSTEM_USER, FIELD_REAL_NAME);
        RequestUser currentUser = RequestUtil.getRequestUser();
        boolean includeOperatorId = canViewOperatorName
                && currentUser != null
                && Boolean.TRUE.equals(currentUser.getAdministratorFlag());

        List<MaterialOverageControlLogVO> safeList = new ArrayList<>(rawList.size());
        for (DataChangeLogVO item : rawList) {
            MaterialOverageControlLogVO vo = new MaterialOverageControlLogVO();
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

    /** 执行单条/批量审核或撤审的条件状态流转。 */
    private void executeAuditTransition(MaterialOverageControlActionDTO input,
                                        Integer expectedState,
                                        Integer targetState,
                                        String wrongStateMessage,
                                        String operation) {
        Map<Long, Integer> versionById = deduplicateActionItems(input.getItems(), operation);
        List<Long> sortedIds = versionById.keySet().stream().sorted().toList();
        log.info("{} - {}开始, count: {}", BIZ_NAME, operation, sortedIds.size());

        List<MaterialOverageControlEntity> locked = lockAndVerifyActionTargets(
                sortedIds, versionById, expectedState, wrongStateMessage, operation);

        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        boolean approving = MaterialOverageControlEnums.CheckState.APPROVED.equalsValue(targetState);
        Long targetCheckBy = approving ? operatorId : null;
        LocalDateTime targetCheckTime = approving ? now : null;
        String beforeDesc = MaterialOverageControlEnums.CheckState.describe(expectedState);
        String afterDesc = MaterialOverageControlEnums.CheckState.describe(targetState);

        for (MaterialOverageControlEntity row : locked) {
            int affected = super.baseMapper.conditionalUpdateAudit(
                    row.getId(), expectedState, targetState, targetCheckBy, targetCheckTime,
                    row.getVersion(), operatorId, now);
            if (affected != EXPECTED_AFFECTED_ROWS) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT,
                        "规则审核状态或版本已变更，请刷新后重试", operation, String.valueOf(row.getId()));
            }
            publishAuditEventAfterCommit(row.getId(), DataChangeLogActionEnum.UPDATE, operation,
                    List.of(fieldChange(FIELD_CHECK_STATE, "审核状态", beforeDesc, afterDesc)));
        }
        log.info("{} - {}完成, count: {}", BIZ_NAME, operation, locked.size());
    }

    /** 按主键升序锁行并核验全部记录存在、前置审核状态匹配且版本号一致。 */
    private List<MaterialOverageControlEntity> lockAndVerifyActionTargets(List<Long> sortedIds,
                                                                          Map<Long, Integer> versionById,
                                                                          Integer expectedCheckState,
                                                                          String wrongStateMessage,
                                                                          String operation) {
        List<MaterialOverageControlEntity> locked = super.baseMapper.selectByIdsForUpdate(sortedIds);
        if (locked.size() != sortedIds.size()) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST,
                    "存在已删除或不存在的物料超数控制规则，请刷新后重试", operation, String.valueOf(sortedIds.size()));
        }
        Map<Long, MaterialOverageControlEntity> byId = locked.stream()
                .collect(Collectors.toMap(MaterialOverageControlEntity::getId, Function.identity()));
        List<MaterialOverageControlEntity> ordered = new ArrayList<>(sortedIds.size());
        for (Long id : sortedIds) {
            MaterialOverageControlEntity row = byId.get(id);
            if (!Objects.equals(row.getCheckState(), expectedCheckState)) {
                throw businessError(UserErrorCode.PARAM_ERROR, wrongStateMessage, operation, String.valueOf(id));
            }
            if (!Objects.equals(row.getVersion(), versionById.get(id))) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT,
                        "物料超数控制规则版本已变更，请刷新后重试", operation, String.valueOf(id));
            }
            ordered.add(row);
        }
        return ordered;
    }

    /** 构造新增规则实体并校验必填受控字段修改权。 */
    private MaterialOverageControlEntity buildNewEntityFromRow(MaterialOverageControlRowDTO row,
                                                               int rowNo,
                                                               Integer ctxBillType,
                                                               Integer ctxMateType,
                                                               Long ctxProviderId) {
        // 新建时允许行级字段省略并回退到当前维度上下文，但受控必填维度字段必须具备修改权
        requireFieldEditForCreate(FIELD_BILL_TYPE, "控制主体", rowNo);
        requireFieldEditForCreate(FIELD_MATE_TYPE, "物料维度", rowNo);
        requireFieldEditForCreate(FIELD_DATA_TYPE, "单据类别", rowNo);
        requireFieldEditForCreate(FIELD_CONTROL_TYPE, "控制方式", rowNo);

        Integer billType = row.isSubmitted(FIELD_BILL_TYPE) && row.getBillType() != null
                ? row.getBillType() : ctxBillType;
        Integer mateType = row.isSubmitted(FIELD_MATE_TYPE) && row.getMateType() != null
                ? row.getMateType() : ctxMateType;

        Long providerId;
        if (MaterialOverageControlEnums.BillType.SUPPLIER.equalsValue(billType)) {
            requireFieldEditForCreate(FIELD_PROVIDER_ID, "供应商", rowNo);
            providerId = row.isSubmitted(FIELD_PROVIDER_ID) && row.getProviderId() != null
                    ? row.getProviderId() : ctxProviderId;
        } else {
            providerId = MaterialOverageControlEnums.NONE_ID;
        }

        Long materialId = MaterialOverageControlEnums.NONE_ID;
        Long categoryId = MaterialOverageControlEnums.NONE_ID;
        if (MaterialOverageControlEnums.MateType.BY_MATERIAL.equalsValue(mateType)) {
            if (row.isSubmitted(FIELD_MATERIAL_ID) && row.getMaterialId() != null
                    && row.getMaterialId() > MaterialOverageControlEnums.NONE_ID) {
                requireFieldEditForCreate(FIELD_MATERIAL_ID, "物料", rowNo);
                materialId = row.getMaterialId();
            }
        } else if (MaterialOverageControlEnums.MateType.BY_CATEGORY.equalsValue(mateType)) {
            requireFieldEditForCreate(FIELD_CATEGORY_ID, "物料分类", rowNo);
            categoryId = row.isSubmitted(FIELD_CATEGORY_ID) && row.getCategoryId() != null
                    ? row.getCategoryId() : MaterialOverageControlEnums.NONE_ID;
        }

        Integer dataType = row.getDataType();
        Integer controlType = row.getControlType();
        if (controlType == null) {
            throw businessError(UserErrorCode.PARAM_ERROR,
                    "第 " + rowNo + " 行：请选择控制方式", "批量保存", String.valueOf(rowNo));
        }

        // 控制方式对应的必填控制量须具备修改权
        MaterialOverageControlEnums.ControlType ctrlEnum = MaterialOverageControlEnums.ControlType.fromValue(controlType);
        if (ctrlEnum != null && ctrlEnum.usesOverQty()) {
            requireFieldEditForCreate(FIELD_OVER_QTY, "超数值", rowNo);
        } else if (ctrlEnum != null && ctrlEnum.usesOverRate()) {
            requireFieldEditForCreate(FIELD_OVER_RATE, "超数率(%)", rowNo);
        }

        MaterialOverageControlEntity entity = new MaterialOverageControlEntity();
        entity.setBillType(billType);
        entity.setProviderId(providerId);
        entity.setMateType(mateType);
        entity.setMaterialId(materialId);
        entity.setCategoryId(categoryId);
        entity.setDataType(dataType);

        // 按物料维度固定超数类型为 1（按明细数量），按分类维度仅在具备修改权时采纳提交值
        if (MaterialOverageControlEnums.MateType.BY_CATEGORY.equalsValue(mateType)) {
            if (row.isSubmitted(FIELD_SUPER_NUMBER_TYPE) && row.getSuperNumberType() != null
                    && fieldAccess.canEdit(RESOURCE_CONTROL, FIELD_SUPER_NUMBER_TYPE)) {
                entity.setSuperNumberType(row.getSuperNumberType());
            } else {
                entity.setSuperNumberType(MaterialOverageControlEnums.SuperNumberType.BY_DETAIL_QTY.getValue());
            }
        } else {
            entity.setSuperNumberType(MaterialOverageControlEnums.SuperNumberType.BY_DETAIL_QTY.getValue());
        }

        entity.setSortOrder(row.isSubmitted(FIELD_SORT_ORDER) && row.getSortOrder() != null
                && fieldAccess.canEdit(RESOURCE_CONTROL, FIELD_SORT_ORDER)
                ? row.getSortOrder() : DEFAULT_SORT_ORDER);
        entity.setMinQty(row.isSubmitted(FIELD_MIN_QTY) && fieldAccess.canEdit(RESOURCE_CONTROL, FIELD_MIN_QTY)
                ? row.getMinQty() : null);
        entity.setMaxQty(row.isSubmitted(FIELD_MAX_QTY) && fieldAccess.canEdit(RESOURCE_CONTROL, FIELD_MAX_QTY)
                ? row.getMaxQty() : null);
        entity.setControlType(controlType);
        entity.setOverRate(ctrlEnum != null && ctrlEnum.usesOverRate()
                && row.isSubmitted(FIELD_OVER_RATE) && fieldAccess.canEdit(RESOURCE_CONTROL, FIELD_OVER_RATE)
                ? row.getOverRate() : null);
        entity.setOverQty(ctrlEnum != null && ctrlEnum.usesOverQty()
                && row.isSubmitted(FIELD_OVER_QTY) && fieldAccess.canEdit(RESOURCE_CONTROL, FIELD_OVER_QTY)
                ? row.getOverQty() : null);
        entity.setOverLimit(row.isSubmitted(FIELD_OVER_LIMIT) && fieldAccess.canEdit(RESOURCE_CONTROL, FIELD_OVER_LIMIT)
                ? row.getOverLimit() : null);
        entity.setRemark(row.isSubmitted(FIELD_REMARK) && fieldAccess.canEdit(RESOURCE_CONTROL, FIELD_REMARK)
                ? normalizeRemark(row.getRemark()) : "");
        return entity;
    }

    /** 基于锁定原行逐字段按 submittedFields 与字段修改权合并修改行，同时实施 materialReadonly 与 D01 权限防护。 */
    private MaterialOverageControlEntity mergeExistingEntityFromRow(MaterialOverageControlRowDTO row,
                                                                    int rowNo,
                                                                    MaterialOverageControlEntity old,
                                                                    Map<Long, MaterialItemEntity> oldMaterialMap,
                                                                    MaterialAccessContext materialAccess) {
        MaterialOverageControlEntity target = copyEntity(old);
        boolean oldMaterialReadonly = isMaterialReadonly(old.getMaterialId(), oldMaterialMap, materialAccess);

        // 若原行关联受限物料（超 201/202 范围或无查看权），禁止修改其物料关联或切换维度解绑
        if (oldMaterialReadonly) {
            if (row.isSubmitted(FIELD_MATERIAL_ID)) {
                Long submittedMat = row.getMaterialId() == null ? MaterialOverageControlEnums.NONE_ID : row.getMaterialId();
                if (!Objects.equals(submittedMat, old.getMaterialId())) {
                    throw businessError(UserErrorCode.NO_PERMISSION,
                            "第 " + rowNo + " 行关联的物料受数据范围或权限保护，禁止修改物料关联",
                            "批量保存", String.valueOf(old.getId()));
                }
            }
            if (row.isSubmitted(FIELD_MATE_TYPE) && row.getMateType() != null
                    && !Objects.equals(row.getMateType(), old.getMateType())) {
                throw businessError(UserErrorCode.NO_PERMISSION,
                        "第 " + rowNo + " 行关联的物料受数据范围或权限保护，禁止切换物料维度",
                        "批量保存", String.valueOf(old.getId()));
            }
        }

        if (row.isSubmitted(FIELD_BILL_TYPE) && fieldAccess.canEdit(RESOURCE_CONTROL, FIELD_BILL_TYPE)
                && row.getBillType() != null) {
            target.setBillType(row.getBillType());
        }
        if (row.isSubmitted(FIELD_PROVIDER_ID) && fieldAccess.canEdit(RESOURCE_CONTROL, FIELD_PROVIDER_ID)) {
            target.setProviderId(row.getProviderId() == null ? MaterialOverageControlEnums.NONE_ID : row.getProviderId());
        }
        if (row.isSubmitted(FIELD_MATE_TYPE) && fieldAccess.canEdit(RESOURCE_CONTROL, FIELD_MATE_TYPE)
                && row.getMateType() != null) {
            target.setMateType(row.getMateType());
        }
        if (!oldMaterialReadonly && row.isSubmitted(FIELD_MATERIAL_ID)
                && fieldAccess.canEdit(RESOURCE_CONTROL, FIELD_MATERIAL_ID)) {
            target.setMaterialId(row.getMaterialId() == null ? MaterialOverageControlEnums.NONE_ID : row.getMaterialId());
        }
        if (row.isSubmitted(FIELD_CATEGORY_ID) && fieldAccess.canEdit(RESOURCE_CONTROL, FIELD_CATEGORY_ID)) {
            target.setCategoryId(row.getCategoryId() == null ? MaterialOverageControlEnums.NONE_ID : row.getCategoryId());
        }
        if (row.isSubmitted(FIELD_DATA_TYPE) && fieldAccess.canEdit(RESOURCE_CONTROL, FIELD_DATA_TYPE)) {
            target.setDataType(row.getDataType());
        }
        if (row.isSubmitted(FIELD_SUPER_NUMBER_TYPE) && fieldAccess.canEdit(RESOURCE_CONTROL, FIELD_SUPER_NUMBER_TYPE)
                && row.getSuperNumberType() != null) {
            target.setSuperNumberType(row.getSuperNumberType());
        }
        if (row.isSubmitted(FIELD_SORT_ORDER) && fieldAccess.canEdit(RESOURCE_CONTROL, FIELD_SORT_ORDER)) {
            target.setSortOrder(row.getSortOrder() == null ? DEFAULT_SORT_ORDER : row.getSortOrder());
        }
        if (row.isSubmitted(FIELD_MIN_QTY) && fieldAccess.canEdit(RESOURCE_CONTROL, FIELD_MIN_QTY)) {
            target.setMinQty(row.getMinQty());
        }
        if (row.isSubmitted(FIELD_MAX_QTY) && fieldAccess.canEdit(RESOURCE_CONTROL, FIELD_MAX_QTY)) {
            target.setMaxQty(row.getMaxQty());
        }
        if (row.isSubmitted(FIELD_CONTROL_TYPE) && fieldAccess.canEdit(RESOURCE_CONTROL, FIELD_CONTROL_TYPE)) {
            target.setControlType(row.getControlType());
        }
        if (row.isSubmitted(FIELD_OVER_RATE) && fieldAccess.canEdit(RESOURCE_CONTROL, FIELD_OVER_RATE)) {
            target.setOverRate(row.getOverRate());
        }
        if (row.isSubmitted(FIELD_OVER_QTY) && fieldAccess.canEdit(RESOURCE_CONTROL, FIELD_OVER_QTY)) {
            target.setOverQty(row.getOverQty());
        }
        if (row.isSubmitted(FIELD_OVER_LIMIT) && fieldAccess.canEdit(RESOURCE_CONTROL, FIELD_OVER_LIMIT)) {
            target.setOverLimit(row.getOverLimit());
        }
        if (row.isSubmitted(FIELD_REMARK) && fieldAccess.canEdit(RESOURCE_CONTROL, FIELD_REMARK)) {
            target.setRemark(normalizeRemark(row.getRemark()));
        }

        // 维度归一化：主体为物料时归零供应商，按物料时归零分类并固定超数类型=1，按分类时归零物料
        if (MaterialOverageControlEnums.BillType.MATERIAL.equalsValue(target.getBillType())) {
            target.setProviderId(MaterialOverageControlEnums.NONE_ID);
        }
        if (MaterialOverageControlEnums.MateType.BY_MATERIAL.equalsValue(target.getMateType())) {
            target.setCategoryId(MaterialOverageControlEnums.NONE_ID);
            target.setSuperNumberType(MaterialOverageControlEnums.SuperNumberType.BY_DETAIL_QTY.getValue());
            if (target.getMaterialId() == null) {
                target.setMaterialId(MaterialOverageControlEnums.NONE_ID);
            }
        } else if (MaterialOverageControlEnums.MateType.BY_CATEGORY.equalsValue(target.getMateType())) {
            target.setMaterialId(MaterialOverageControlEnums.NONE_ID);
        }

        // D01 特殊清空权限核验：切换 controlType 若会清空库内原有非空 overRate/overQty（含 0），必须具备被清空字段修改权
        if (!Objects.equals(old.getControlType(), target.getControlType())) {
            MaterialOverageControlEnums.ControlType nextControl =
                    MaterialOverageControlEnums.ControlType.fromValue(target.getControlType());
            if (nextControl != null && nextControl.usesOverQty()) {
                if (old.getOverRate() != null && !fieldAccess.canEdit(RESOURCE_CONTROL, FIELD_OVER_RATE)) {
                    throw businessError(UserErrorCode.NO_PERMISSION,
                            "第 " + rowNo + " 行切换为物料数量控制将清空原有超数率，但当前账号缺少「超数率」修改权限",
                            "批量保存", String.valueOf(old.getId()));
                }
                target.setOverRate(null);
            } else if (nextControl != null && nextControl.usesOverRate()) {
                if (old.getOverQty() != null && !fieldAccess.canEdit(RESOURCE_CONTROL, FIELD_OVER_QTY)) {
                    throw businessError(UserErrorCode.NO_PERMISSION,
                            "第 " + rowNo + " 行切换为比例/订单数量控制将清空原有超数值，但当前账号缺少「超数值」修改权限",
                            "批量保存", String.valueOf(old.getId()));
                }
                target.setOverQty(null);
            }
        }
        return target;
    }

    /** 校验合并后的单行实体合法性（主体限制、外部档案启用/范围、品类一致、控制方式互斥与区间合法性）。 */
    private void validateTargetEntity(int rowNo,
                                      MaterialOverageControlEntity old,
                                      MaterialOverageControlEntity target,
                                      Map<Long, PartnerArchiveEntity> supplierMap,
                                      Map<Long, MaterialItemEntity> materialMap,
                                      Map<Long, MaterialCategoryEntity> categoryMap,
                                      Map<Long, Integer> categoryAccessoryMap,
                                      MaterialAccessContext materialAccess) {
        String prefix = "第 " + rowNo + " 行：";
        MaterialOverageControlEnums.BillType billType = MaterialOverageControlEnums.BillType.fromValue(target.getBillType());
        if (billType == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, prefix + "控制主体取值不合法", "批量保存", String.valueOf(rowNo));
        }
        MaterialOverageControlEnums.MateType mateType = MaterialOverageControlEnums.MateType.fromValue(target.getMateType());
        if (mateType == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, prefix + "物料维度取值不合法", "批量保存", String.valueOf(rowNo));
        }
        MaterialOverageControlEnums.DataType dataType = MaterialOverageControlEnums.DataType.fromValue(target.getDataType());
        if (dataType == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, prefix + "请选择合法的单据类别", "批量保存", String.valueOf(rowNo));
        }
        if (!dataType.supportsBillType(billType.getValue())) {
            throw businessError(UserErrorCode.PARAM_ERROR,
                    prefix + "按供应商控制仅允许采购与入库类单据，禁止出库与领料类单据", "批量保存", String.valueOf(rowNo));
        }
        if (MaterialOverageControlEnums.SuperNumberType.fromValue(target.getSuperNumberType()) == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, prefix + "超数类型取值不合法", "批量保存", String.valueOf(rowNo));
        }

        // 1. 供应商校验：新增或变更 providerId 须为有效且启用态供应商（archive_type=1, status=1）
        if (billType == MaterialOverageControlEnums.BillType.SUPPLIER) {
            if (target.getProviderId() == null || target.getProviderId() <= MaterialOverageControlEnums.NONE_ID) {
                throw businessError(UserErrorCode.PARAM_ERROR, prefix + "按供应商控制时必须指定供应商", "批量保存", String.valueOf(rowNo));
            }
            boolean providerChanged = old == null || !Objects.equals(old.getProviderId(), target.getProviderId());
            if (providerChanged) {
                PartnerArchiveEntity supplier = supplierMap.get(target.getProviderId());
                if (supplier == null || !Objects.equals(supplier.getArchiveType(), PartnerArchiveEnum.SUPPLIER_VALUE)
                        || !Objects.equals(supplier.getStatus(), PartnerArchiveEnum.STATUS_ENABLED)) {
                    throw businessError(UserErrorCode.PARAM_ERROR, prefix + "所选供应商不存在或已停用", "批量保存", String.valueOf(rowNo));
                }
            }
        } else {
            target.setProviderId(MaterialOverageControlEnums.NONE_ID);
        }

        // 2. 物料或物料分类存在性、启用状态、201/202 范围与品类一致校验
        if (mateType == MaterialOverageControlEnums.MateType.BY_MATERIAL) {
            target.setCategoryId(MaterialOverageControlEnums.NONE_ID);
            target.setSuperNumberType(MaterialOverageControlEnums.SuperNumberType.BY_DETAIL_QTY.getValue());
            Long materialId = target.getMaterialId() == null ? MaterialOverageControlEnums.NONE_ID : target.getMaterialId();
            target.setMaterialId(materialId);
            if (materialId > MaterialOverageControlEnums.NONE_ID) {
                MaterialItemEntity material = materialMap.get(materialId);
                boolean materialChanged = old == null || !Objects.equals(old.getMaterialId(), materialId);
                if (material == null) {
                    throw businessError(UserErrorCode.PARAM_ERROR, prefix + "所选物料不存在或已删除", "批量保存", String.valueOf(rowNo));
                }
                if (materialChanged) {
                    if (Boolean.TRUE.equals(material.getDisabledFlag())) {
                        throw businessError(UserErrorCode.PARAM_ERROR, prefix + "所选物料已停用，无法新绑定", "批量保存", String.valueOf(rowNo));
                    }
                    if (!canReferenceMaterial(material, materialAccess)) {
                        throw businessError(UserErrorCode.NO_PERMISSION,
                                prefix + "当前账号对所选面辅料无查询权限或超出数据范围", "批量保存", String.valueOf(materialId));
                    }
                }
                int accessoryFlag = Boolean.TRUE.equals(material.getAccessoryFlag())
                        ? MaterialOverageControlEnums.ACCESSORY_FLAG_ACCESSORY
                        : MaterialOverageControlEnums.ACCESSORY_FLAG_FABRIC;
                if (!dataType.matchesAccessoryFlag(accessoryFlag)) {
                    throw businessError(UserErrorCode.PARAM_ERROR,
                            prefix + "单据类别与所选物料的面料/辅料品类不匹配", "批量保存", String.valueOf(rowNo));
                }
            }
        } else {
            target.setMaterialId(MaterialOverageControlEnums.NONE_ID);
            if (target.getCategoryId() == null || target.getCategoryId() <= MaterialOverageControlEnums.NONE_ID) {
                throw businessError(UserErrorCode.PARAM_ERROR, prefix + "按物料分类维度必须指定具体物料分类", "批量保存", String.valueOf(rowNo));
            }
            MaterialCategoryEntity category = categoryMap.get(target.getCategoryId());
            if (category == null) {
                throw businessError(UserErrorCode.PARAM_ERROR, prefix + "所选物料分类不存在或已删除", "批量保存", String.valueOf(rowNo));
            }
            boolean categoryChanged = old == null || !Objects.equals(old.getCategoryId(), target.getCategoryId());
            if (categoryChanged && Boolean.TRUE.equals(category.getDisabledFlag())) {
                throw businessError(UserErrorCode.PARAM_ERROR, prefix + "所选物料分类已停用，无法新绑定", "批量保存", String.valueOf(rowNo));
            }
            Integer catAccessoryFlag = categoryAccessoryMap.get(category.getId());
            if (catAccessoryFlag == null || !dataType.matchesAccessoryFlag(catAccessoryFlag)) {
                throw businessError(UserErrorCode.PARAM_ERROR,
                        prefix + "单据类别与所选物料分类的面料/辅料品类不匹配", "批量保存", String.valueOf(rowNo));
            }
        }

        // 3. 排序号、数量区间、控制方式互斥与超数上限校验
        if (target.getSortOrder() == null) {
            target.setSortOrder(DEFAULT_SORT_ORDER);
        }
        if (target.getSortOrder() < 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, prefix + "序号不能为负数", "批量保存", String.valueOf(rowNo));
        }
        validateNonNegativeScale(target.getMinQty(), MaterialOverageControlEnums.SCALE_QTY, prefix + "最小数量", rowNo);
        if (target.getMaxQty() != null) {
            validateNonNegativeScale(target.getMaxQty(), MaterialOverageControlEnums.SCALE_QTY, prefix + "最大数量", rowNo);
            if (target.getMaxQty().compareTo(BigDecimal.ZERO) <= 0) {
                throw businessError(UserErrorCode.PARAM_ERROR, prefix + "最大数量（包含）必须大于 0", "批量保存", String.valueOf(rowNo));
            }
        }
        if (target.getMinQty() != null && target.getMaxQty() != null
                && target.getMinQty().compareTo(target.getMaxQty()) >= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR,
                    prefix + "最小数量（不包含）必须严格小于最大数量（包含）", "批量保存", String.valueOf(rowNo));
        }

        MaterialOverageControlEnums.ControlType controlType =
                MaterialOverageControlEnums.ControlType.fromValue(target.getControlType());
        if (controlType == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, prefix + "控制方式取值不合法", "批量保存", String.valueOf(rowNo));
        }
        if (controlType.usesOverQty()) {
            if (target.getOverQty() == null) {
                throw businessError(UserErrorCode.PARAM_ERROR,
                        prefix + "控制方式为“物料数量”时必须填写超数值", "批量保存", String.valueOf(rowNo));
            }
            validateNonNegativeScale(target.getOverQty(), MaterialOverageControlEnums.SCALE_QTY, prefix + "超数值", rowNo);
            if (target.getOverRate() != null) {
                throw businessError(UserErrorCode.PARAM_ERROR,
                        prefix + "控制方式为“物料数量”时不能填写超数率", "批量保存", String.valueOf(rowNo));
            }
        } else {
            if (target.getOverRate() == null) {
                throw businessError(UserErrorCode.PARAM_ERROR,
                        prefix + "控制方式为比例/订单数量时必须填写超数率(%)", "批量保存", String.valueOf(rowNo));
            }
            validateNonNegativeScale(target.getOverRate(), MaterialOverageControlEnums.SCALE_RATE, prefix + "超数率(%)", rowNo);
            if (target.getOverQty() != null) {
                throw businessError(UserErrorCode.PARAM_ERROR,
                        prefix + "控制方式为比例/订单数量时不能填写超数值", "批量保存", String.valueOf(rowNo));
            }
        }
        if (target.getOverLimit() != null) {
            validateNonNegativeScale(target.getOverLimit(), MaterialOverageControlEnums.SCALE_QTY, prefix + "超数上限", rowNo);
            if (target.getOverLimit().compareTo(BigDecimal.ZERO) <= 0) {
                throw businessError(UserErrorCode.PARAM_ERROR,
                        prefix + "超数上限留空表示不封顶，填写时必须严格大于 0", "批量保存", String.valueOf(rowNo));
            }
        }
    }

    /** 带乐观锁与可空列显式置空持久化单条修改行。 */
    private void persistModifiedRow(MaterialOverageControlEntity old, MaterialOverageControlEntity target) {
        MaterialOverageControlEntity patch = new MaterialOverageControlEntity();
        // 必须置空主键，仅靠 WHERE id=? 匹配，交由 OptimisticLockerInnerInterceptor 校验并递增 version
        patch.setId(null);
        patch.setVersion(old.getVersion());
        patch.setBillType(target.getBillType());
        patch.setProviderId(target.getProviderId());
        patch.setMateType(target.getMateType());
        patch.setMaterialId(target.getMaterialId());
        patch.setCategoryId(target.getCategoryId());
        patch.setDataType(target.getDataType());
        patch.setSuperNumberType(target.getSuperNumberType());
        patch.setSortOrder(target.getSortOrder());
        patch.setControlType(target.getControlType());
        patch.setRemark(target.getRemark());
        if (target.getMinQty() != null) {
            patch.setMinQty(target.getMinQty());
        }
        if (target.getMaxQty() != null) {
            patch.setMaxQty(target.getMaxQty());
        }
        if (target.getOverRate() != null) {
            patch.setOverRate(target.getOverRate());
        }
        if (target.getOverQty() != null) {
            patch.setOverQty(target.getOverQty());
        }
        if (target.getOverLimit() != null) {
            patch.setOverLimit(target.getOverLimit());
        }

        // 可空数值列变为 null 时必须在 Wrapper 中显式 .set(..., null)
        LambdaUpdateWrapper<MaterialOverageControlEntity> wrapper = Wrappers.lambdaUpdate(MaterialOverageControlEntity.class)
                .eq(MaterialOverageControlEntity::getId, old.getId())
                .eq(MaterialOverageControlEntity::getCheckState, MaterialOverageControlEnums.CheckState.PENDING.getValue())
                .set(target.getMinQty() == null, MaterialOverageControlEntity::getMinQty, null)
                .set(target.getMaxQty() == null, MaterialOverageControlEntity::getMaxQty, null)
                .set(target.getOverRate() == null, MaterialOverageControlEntity::getOverRate, null)
                .set(target.getOverQty() == null, MaterialOverageControlEntity::getOverQty, null)
                .set(target.getOverLimit() == null, MaterialOverageControlEntity::getOverLimit, null);

        if (!super.update(patch, wrapper)) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT,
                    "物料超数控制规则已被他人修改或审核，请刷新后重试", "批量保存", String.valueOf(old.getId()));
        }
    }

    /** 校验同一控制维度下全部区间 (minQty, maxQty] 互不重叠。 */
    private void assertNonOverlappingIntervals(List<IntervalEntry> entries, String operation) {
        if (entries.size() < 2) {
            return;
        }
        entries.sort(IntervalEntry.COMPARATOR);
        for (int i = 0; i < entries.size() - 1; i++) {
            IntervalEntry cur = entries.get(i);
            IntervalEntry next = entries.get(i + 1);
            // 左开右闭区间不重叠充要条件：cur.high != +∞ 且 cur.high <= next.low
            if (cur.high() == null || cur.high().compareTo(next.low()) > 0) {
                throw businessError(UserErrorCode.PARAM_ERROR,
                        "同一控制维度下存在重叠的数量区间：" + cur.label() + " 与 " + next.label(),
                        operation, cur.label() + "/" + next.label());
            }
        }
    }

    /** 为列表/导出视图批量填充审计人/审核人姓名，并按 201/202 数据范围保护受限面辅料。 */
    private void enrichAndProtectViews(List<MaterialOverageControlVO> rows, MaterialAccessContext access) {
        if (rows.isEmpty()) {
            return;
        }
        // 1. 填充创建人、更新人姓名并按列表规则清除人员主键
        userService.fillAuditNames(rows, RESOURCE_CONTROL, false);

        // 2. 填充审核人姓名并清除列表中的 checkBy 主键
        boolean canViewCheckBy = fieldAccess.canView(RESOURCE_CONTROL, FIELD_CHECK_BY);
        Set<Long> checkByIds = new LinkedHashSet<>();
        if (canViewCheckBy) {
            for (MaterialOverageControlVO row : rows) {
                if (row.getCheckBy() != null && row.getCheckBy() > 0) {
                    checkByIds.add(row.getCheckBy());
                }
            }
        }
        Map<Long, String> checkByNameMap = new HashMap<>();
        if (!checkByIds.isEmpty()) {
            for (UserEntity user : userService.listByIds(checkByIds)) {
                if (user != null && user.getId() != null) {
                    checkByNameMap.put(user.getId(), user.getRealName());
                }
            }
        }
        for (MaterialOverageControlVO row : rows) {
            row.setCheckByName(canViewCheckBy && row.getCheckBy() != null
                    ? checkByNameMap.get(row.getCheckBy()) : null);
            row.setCheckBy(null);
        }

        // 3. 按面料 201 / 辅料 202 数据范围、来源查询权及字段查看权保护具体物料行
        Set<Long> materialIds = rows.stream()
                .map(MaterialOverageControlVO::getMaterialId)
                .filter(id -> id != null && id > MaterialOverageControlEnums.NONE_ID)
                .collect(Collectors.toSet());
        if (materialIds.isEmpty()) {
            for (MaterialOverageControlVO row : rows) {
                row.setMaterialReadonly(false);
            }
            return;
        }
        Map<Long, MaterialItemEntity> materialMap = loadMaterialMap(materialIds);
        for (MaterialOverageControlVO row : rows) {
            Long materialId = row.getMaterialId();
            if (materialId == null || materialId <= MaterialOverageControlEnums.NONE_ID) {
                row.setMaterialReadonly(false);
                continue;
            }
            MaterialItemEntity material = materialMap.get(materialId);
            if (material == null || !canReferenceMaterial(material, access)) {
                row.setMaterialCode(null);
                row.setMaterialName(null);
                row.setAccessoryFlag(null);
                row.setMaterialReadonly(true);
                continue;
            }
            boolean isAccessory = Boolean.TRUE.equals(material.getAccessoryFlag());
            boolean canViewCode = isAccessory ? access.canViewAccessoryCode() : access.canViewFabricCode();
            boolean canViewName = isAccessory ? access.canViewAccessoryName() : access.canViewFabricName();
            if (!canViewCode) {
                row.setMaterialCode(null);
            }
            if (!canViewName) {
                row.setMaterialName(null);
            }
            row.setMaterialReadonly(!canViewCode && !canViewName);
        }
    }

    /** 基于当前账号字段查看权与 201/202 数据范围构建 DAO 文本搜索侧信道防护范围。 */
    private MaterialOverageControlDao.QueryFilterScope buildQueryFilterScope(MaterialAccessContext access) {
        boolean canViewProviderId = fieldAccess.canView(RESOURCE_CONTROL, FIELD_PROVIDER_ID);
        boolean canViewMaterialId = fieldAccess.canView(RESOURCE_CONTROL, FIELD_MATERIAL_ID);
        boolean canViewCategoryId = fieldAccess.canView(RESOURCE_CONTROL, FIELD_CATEGORY_ID);
        return new MaterialOverageControlDao.QueryFilterScope(
                canViewProviderId && fieldAccess.canView(RESOURCE_SUPPLIER, FIELD_CODE),
                canViewProviderId && fieldAccess.canView(RESOURCE_SUPPLIER, FIELD_NAME),
                canViewMaterialId && access.hasFabricQuery() && access.canViewFabricCode(),
                canViewMaterialId && access.hasFabricQuery() && access.canViewFabricName(),
                access.fabricScope(),
                canViewMaterialId && access.hasAccessoryQuery() && access.canViewAccessoryCode(),
                canViewMaterialId && access.hasAccessoryQuery() && access.canViewAccessoryName(),
                access.accessoryScope(),
                canViewCategoryId && fieldAccess.canView(RESOURCE_MATERIAL_CATEGORY, FIELD_CODE),
                canViewCategoryId && fieldAccess.canView(RESOURCE_MATERIAL_CATEGORY, FIELD_NAME),
                fieldAccess.canView(RESOURCE_CONTROL, FIELD_REMARK)
        );
    }

    /** 构造并校验规范化后的查询对象（含表头白名单与跨资源字段查看权核验）。 */
    private MaterialOverageControlQueryDTO prepareSafeQuery(MaterialOverageControlQueryDTO source,
                                                            boolean forPage,
                                                            MaterialOverageControlDao.QueryFilterScope filterScope) {
        MaterialOverageControlQueryDTO safe = new MaterialOverageControlQueryDTO();
        if (forPage) {
            safe.setPageNum(source.getPageNum());
            safe.setPageSize(source.getPageSize());
        }
        safe.setBillType(source.getBillType());
        safe.setMateType(source.getMateType() == null
                ? MaterialOverageControlEnums.MateType.BY_MATERIAL.getValue()
                : source.getMateType());
        if (MaterialOverageControlEnums.BillType.SUPPLIER.equalsValue(safe.getBillType())) {
            if (source.getProviderId() == null || source.getProviderId() <= MaterialOverageControlEnums.NONE_ID) {
                throw businessError(UserErrorCode.PARAM_ERROR,
                        "按供应商维度查询时必须先指定供应商", "查询规则", String.valueOf(source.getProviderId()));
            }
            safe.setProviderId(source.getProviderId());
        } else {
            safe.setProviderId(MaterialOverageControlEnums.NONE_ID);
        }
        safe.setCheckState(source.getCheckState());
        safe.setHeaderSort(source.getHeaderSort());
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

        // 先执行框架表头白名单与 materialControl 字段查看权校验，再补齐跨资源字段查看权核验
        PageUtil.validateHeaders(safe);
        verifyCrossResourceHeaders(safe, filterScope);

        safe.setKeyword(escapeLikeTerm(source.getKeyword()));
        if (safe.getHeaderFilters() != null) {
            for (PageParam.HeaderFilter filter : safe.getHeaderFilters()) {
                if (filter != null) {
                    filter.setValue(normalizeHeaderFilterValue(filter.getField(), filter.getValue()));
                }
            }
        }
        return safe;
    }

    /** 校验表头筛选与排序涉及的跨资源字段（供应商、物料、物料分类）查看权限。 */
    private void verifyCrossResourceHeaders(MaterialOverageControlQueryDTO safe,
                                            MaterialOverageControlDao.QueryFilterScope filterScope) {
        Set<String> usedFields = new HashSet<>();
        if (safe.getHeaderSort() != null && safe.getHeaderSort().getField() != null) {
            usedFields.add(safe.getHeaderSort().getField());
        }
        if (safe.getHeaderFilters() != null) {
            for (PageParam.HeaderFilter filter : safe.getHeaderFilters()) {
                if (filter != null && filter.getField() != null) {
                    usedFields.add(filter.getField());
                }
            }
        }
        if (usedFields.contains("providerCode") && !filterScope.canSearchSupplierCode()) {
            throw businessError(UserErrorCode.NO_PERMISSION, "缺少供应商编码查看权，无法按供应商编码筛选或排序", "表头校验", "providerCode");
        }
        if (usedFields.contains("providerName") && !filterScope.canSearchSupplierName()) {
            throw businessError(UserErrorCode.NO_PERMISSION, "缺少供应商名称查看权，无法按供应商名称筛选或排序", "表头校验", "providerName");
        }
        if (usedFields.contains("categoryCode") && !filterScope.canSearchCategoryCode()) {
            throw businessError(UserErrorCode.NO_PERMISSION, "缺少物料分类编码查看权，无法按分类编码筛选或排序", "表头校验", "categoryCode");
        }
        if (usedFields.contains("categoryName") && !filterScope.canSearchCategoryName()) {
            throw businessError(UserErrorCode.NO_PERMISSION, "缺少物料分类名称查看权，无法按分类名称筛选或排序", "表头校验", "categoryName");
        }
        if (usedFields.contains("materialCode")
                && !filterScope.canSearchFabricCode()
                && !filterScope.canSearchAccessoryCode()) {
            throw businessError(UserErrorCode.NO_PERMISSION, "缺少面辅料编码查看权或来源查询权，无法按物料编码筛选或排序", "表头校验", "materialCode");
        }
        if (usedFields.contains("materialName")
                && !filterScope.canSearchFabricName()
                && !filterScope.canSearchAccessoryName()) {
            throw businessError(UserErrorCode.NO_PERMISSION, "缺少面辅料名称查看权或来源查询权，无法按物料名称筛选或排序", "表头校验", "materialName");
        }
    }

    /** 将表头筛选值按字段类型预解析为枚举编码、整数或转义后的 LIKE 文本。 */
    private String normalizeHeaderFilterValue(String field, String rawValue) {
        String trimmed = StringUtils.stripToNull(rawValue);
        if (trimmed == null) {
            return HEADER_NO_MATCH;
        }
        if (FIELD_DATA_TYPE.equals(field)) {
            for (MaterialOverageControlEnums.DataType item : MaterialOverageControlEnums.DataType.values()) {
                if (String.valueOf(item.getValue()).equals(trimmed) || item.getDesc().equals(trimmed)) {
                    return String.valueOf(item.getValue());
                }
            }
            return HEADER_NO_MATCH;
        }
        if (FIELD_SUPER_NUMBER_TYPE.equals(field)) {
            for (MaterialOverageControlEnums.SuperNumberType item : MaterialOverageControlEnums.SuperNumberType.values()) {
                if (String.valueOf(item.getValue()).equals(trimmed) || item.getDesc().equals(trimmed)) {
                    return String.valueOf(item.getValue());
                }
            }
            return HEADER_NO_MATCH;
        }
        if (FIELD_CONTROL_TYPE.equals(field)) {
            for (MaterialOverageControlEnums.ControlType item : MaterialOverageControlEnums.ControlType.values()) {
                if (String.valueOf(item.getValue()).equals(trimmed) || item.getDesc().equals(trimmed)) {
                    return String.valueOf(item.getValue());
                }
            }
            return HEADER_NO_MATCH;
        }
        if (FIELD_CHECK_STATE.equals(field)) {
            for (MaterialOverageControlEnums.CheckState item : MaterialOverageControlEnums.CheckState.values()) {
                if (String.valueOf(item.getValue()).equals(trimmed) || item.getDesc().equals(trimmed)) {
                    return String.valueOf(item.getValue());
                }
            }
            return HEADER_NO_MATCH;
        }
        if (FIELD_SORT_ORDER.equals(field)) {
            try {
                return String.valueOf(Integer.parseInt(trimmed));
            } catch (NumberFormatException ignored) {
                return HEADER_NO_MATCH;
            }
        }
        return escapeLikeRaw(trimmed);
    }

    /** 校验分页页码与页大小为正整数。 */
    private void validatePositivePaging(PageParam query, String operation) {
        if (query.getPageNum() == null || query.getPageNum() < 1
                || query.getPageSize() == null || query.getPageSize() < 1) {
            throw businessError(UserErrorCode.PARAM_ERROR, "页码和每页条数必须为正整数", operation, "page");
        }
    }

    /** 规范化批量保存上下文供应商 ID。 */
    private Long normalizeContextProviderId(Integer billType, Long providerId, String operation) {
        if (MaterialOverageControlEnums.BillType.SUPPLIER.equalsValue(billType)) {
            if (providerId == null || providerId <= MaterialOverageControlEnums.NONE_ID) {
                throw businessError(UserErrorCode.PARAM_ERROR, "按供应商保存时必须指定有效供应商", operation, String.valueOf(providerId));
            }
            return providerId;
        }
        return MaterialOverageControlEnums.NONE_ID;
    }

    /** 校验新增必填字段的修改权，缺权直接抛出 NO_PERMISSION。 */
    private void requireFieldEditForCreate(String fieldCode, String label, int rowNo) {
        if (!fieldAccess.canEdit(RESOURCE_CONTROL, fieldCode)) {
            throw businessError(UserErrorCode.NO_PERMISSION,
                    "第 " + rowNo + " 行缺少「" + label + "」字段修改权限，无法新增规则", "批量保存", fieldCode);
        }
    }

    /** 校验非负高精度数值的小数位数不超过指定上限。 */
    private void validateNonNegativeScale(BigDecimal value, int maxScale, String label, int rowNo) {
        if (value == null) {
            return;
        }
        if (value.compareTo(BigDecimal.ZERO) < 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, label + "不能为负数", "批量保存", String.valueOf(rowNo));
        }
        int effectiveScale = Math.max(0, value.stripTrailingZeros().scale());
        if (effectiveScale > maxScale) {
            throw businessError(UserErrorCode.PARAM_ERROR, label + "最多保留 " + maxScale + " 位小数", "批量保存", String.valueOf(rowNo));
        }
    }

    /** 批量加载供应商主档最小字段映射。 */
    private Map<Long, PartnerArchiveEntity> loadSupplierMap(Set<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        List<PartnerArchiveEntity> list = partnerArchiveDao.selectList(
                Wrappers.lambdaQuery(PartnerArchiveEntity.class)
                        .select(PartnerArchiveEntity::getId, PartnerArchiveEntity::getArchiveType, PartnerArchiveEntity::getStatus)
                        .in(PartnerArchiveEntity::getId, ids));
        return list.stream().collect(Collectors.toMap(PartnerArchiveEntity::getId, Function.identity(), (a, b) -> a));
    }

    /** 批量加载面辅料最小字段映射（含品类标记、启停状态、创建人与建档部门）。 */
    private Map<Long, MaterialItemEntity> loadMaterialMap(Set<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        List<MaterialItemEntity> list = materialItemDao.selectList(
                Wrappers.lambdaQuery(MaterialItemEntity.class)
                        .select(
                                MaterialItemEntity::getId,
                                MaterialItemEntity::getAccessoryFlag,
                                MaterialItemEntity::getDisabledFlag,
                                MaterialItemEntity::getDepartmentId,
                                MaterialItemEntity::getCreateBy
                        )
                        .in(MaterialItemEntity::getId, ids));
        return list.stream().collect(Collectors.toMap(MaterialItemEntity::getId, Function.identity(), (a, b) -> a));
    }

    /** 批量加载物料分类最小字段映射。 */
    private Map<Long, MaterialCategoryEntity> loadCategoryMap(Set<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        List<MaterialCategoryEntity> list = materialCategoryDao.selectList(
                Wrappers.lambdaQuery(MaterialCategoryEntity.class)
                        .select(
                                MaterialCategoryEntity::getId,
                                MaterialCategoryEntity::getKindId,
                                MaterialCategoryEntity::getDisabledFlag
                        )
                        .in(MaterialCategoryEntity::getId, ids));
        return list.stream().collect(Collectors.toMap(MaterialCategoryEntity::getId, Function.identity(), (a, b) -> a));
    }

    /** 批量按 dict_data.data_value 解析物料分类的面料(0)/辅料(1)品类标记。 */
    private Map<Long, Integer> loadCategoryAccessoryFlagMap(Collection<MaterialCategoryEntity> categories) {
        Set<Long> kindIds = categories.stream()
                .map(MaterialCategoryEntity::getKindId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (kindIds.isEmpty()) {
            return Map.of();
        }
        List<DictDataEntity> dictList = dictDataDao.selectList(
                Wrappers.lambdaQuery(DictDataEntity.class)
                        .select(DictDataEntity::getId, DictDataEntity::getDataValue)
                        .in(DictDataEntity::getId, kindIds));
        Map<Long, String> valueByKindId = dictList.stream()
                .collect(Collectors.toMap(DictDataEntity::getId, DictDataEntity::getDataValue, (a, b) -> a));
        Map<Long, Integer> result = new HashMap<>(categories.size());
        for (MaterialCategoryEntity category : categories) {
            String dataValue = valueByKindId.get(category.getKindId());
            if (dataValue != null) {
                int flag = FABRIC_KIND_DICT_VALUES.contains(dataValue)
                        ? MaterialOverageControlEnums.ACCESSORY_FLAG_FABRIC
                        : MaterialOverageControlEnums.ACCESSORY_FLAG_ACCESSORY;
                result.put(category.getId(), flag);
            }
        }
        return result;
    }

    /** 解析当前用户对面料（201）与辅料（202）的操作权、数据范围与字段查看权上下文。 */
    private MaterialAccessContext resolveMaterialAccessContext() {
        return new MaterialAccessContext(
                hasPermission(PERM_MATERIAL_FABRIC_QUERY),
                hasPermission(PERM_MATERIAL_ACCESSORY_QUERY),
                dataScopeResolver.resolve(DataScopeTypeEnum.MATERIAL_ITEM),
                dataScopeResolver.resolve(DataScopeTypeEnum.MATERIAL_ACCESSORY),
                fieldAccess.canView(RESOURCE_MATERIAL_FABRIC, FIELD_CODE),
                fieldAccess.canView(RESOURCE_MATERIAL_FABRIC, FIELD_NAME),
                fieldAccess.canView(RESOURCE_MATERIAL_ACCESSORY, FIELD_CODE),
                fieldAccess.canView(RESOURCE_MATERIAL_ACCESSORY, FIELD_NAME)
        );
    }

    /** 判定当前用户对目标具体物料是否处于只读受保护状态（越界、无操作权或无码名查看权）。 */
    private boolean isMaterialReadonly(Long materialId,
                                       Map<Long, MaterialItemEntity> materialMap,
                                       MaterialAccessContext access) {
        if (materialId == null || materialId <= MaterialOverageControlEnums.NONE_ID) {
            return false;
        }
        MaterialItemEntity material = materialMap.get(materialId);
        if (material == null || !canReferenceMaterial(material, access)) {
            return true;
        }
        boolean isAccessory = Boolean.TRUE.equals(material.getAccessoryFlag());
        boolean canViewCode = isAccessory ? access.canViewAccessoryCode() : access.canViewFabricCode();
        boolean canViewName = isAccessory ? access.canViewAccessoryName() : access.canViewFabricName();
        return !canViewCode && !canViewName;
    }

    /** 校验具体物料是否在当前用户对应的面料 201 或辅料 202 操作权及数据范围内。 */
    private boolean canReferenceMaterial(MaterialItemEntity material, MaterialAccessContext access) {
        boolean isAccessory = Boolean.TRUE.equals(material.getAccessoryFlag());
        if (isAccessory && !access.hasAccessoryQuery()) {
            return false;
        }
        if (!isAccessory && !access.hasFabricQuery()) {
            return false;
        }
        ResolvedDataScope scope = isAccessory ? access.accessoryScope() : access.fabricScope();
        return matchesDataScope(scope, material.getCreateBy(), material.getDepartmentId());
    }

    /** 按平台五类 ResolvedDataScope 规则判定单条记录是否落在数据范围内。 */
    private boolean matchesDataScope(ResolvedDataScope scope, Long createBy, Long departmentId) {
        if (scope == null || scope.kind() == null) {
            return false;
        }
        return switch (scope.kind()) {
            case ALL -> true;
            case SELF -> scope.userId() != null && Objects.equals(scope.userId(), createBy);
            case DEPARTMENTS -> scope.departmentIds() != null && departmentId != null
                    && scope.departmentIds().contains(departmentId);
            case SELF_OR_DEPARTMENTS -> (scope.userId() != null && Objects.equals(scope.userId(), createBy))
                    || (scope.departmentIds() != null && departmentId != null
                    && scope.departmentIds().contains(departmentId));
            case NONE, WAREHOUSES -> false;
        };
    }

    /** 将 InnoDB 死锁、锁等待超时或精确区间唯一索引冲突转译为明确并发冲突提示（30038）。 */
    private RuntimeException translateConcurrencyException(DataAccessException ex, String operation) {
        if (isConcurrencyConflict(ex)) {
            return businessError(UserErrorCode.AUTHORIZATION_CONFLICT,
                    "当前控制维度存在并发提交冲突，请刷新核对后重试", operation, ex.getClass().getSimpleName());
        }
        return ex;
    }

    /** 判断数据访问异常是否属于唯一约束冲突、InnoDB 死锁或悲观锁竞争。 */
    private boolean isConcurrencyConflict(Throwable throwable) {
        if (throwable instanceof DuplicateKeyException
                || throwable instanceof DeadlockLoserDataAccessException
                || throwable instanceof CannotAcquireLockException
                || throwable instanceof PessimisticLockingFailureException) {
            return true;
        }
        Throwable cursor = throwable;
        while (cursor != null) {
            if (cursor instanceof SQLException sqlEx) {
                int code = sqlEx.getErrorCode();
                if (code == MYSQL_ERR_DEADLOCK || code == MYSQL_ERR_LOCK_WAIT_TIMEOUT || code == MYSQL_ERR_DUP_ENTRY) {
                    return true;
                }
            }
            cursor = cursor.getCause();
        }
        return false;
    }

    /** 校验并去重批量定位项（重复 ID 直接拒绝）。 */
    private Map<Long, Integer> deduplicateActionItems(List<MaterialOverageControlActionDTO.Item> items, String operation) {
        Map<Long, Integer> versionById = new LinkedHashMap<>(items.size());
        for (MaterialOverageControlActionDTO.Item item : items) {
            if (versionById.put(item.getId(), item.getVersion()) != null) {
                throw businessError(UserErrorCode.PARAM_ERROR,
                        "操作列表中存在重复的规则 ID，请核对后重试", operation, String.valueOf(item.getId()));
            }
        }
        return versionById;
    }

    /** 将导入准备对象转为待落库待审核规则实体。 */
    private MaterialOverageControlEntity toEntityFromPrepared(MaterialOverageControlPreparedBO bo) {
        MaterialOverageControlEntity entity = new MaterialOverageControlEntity();
        entity.setBillType(bo.getBillType());
        entity.setProviderId(bo.getProviderId());
        entity.setMateType(bo.getMateType());
        entity.setMaterialId(bo.getMaterialId());
        entity.setCategoryId(bo.getCategoryId());
        entity.setDataType(bo.getDataType());
        entity.setSuperNumberType(bo.getSuperNumberType());
        entity.setSortOrder(bo.getSortOrder());
        entity.setMinQty(bo.getMinQty());
        entity.setMaxQty(bo.getMaxQty());
        entity.setControlType(bo.getControlType());
        entity.setOverRate(bo.getOverRate());
        entity.setOverQty(bo.getOverQty());
        entity.setOverLimit(bo.getOverLimit());
        entity.setRemark(bo.getRemark() == null ? "" : bo.getRemark());
        entity.setCheckState(MaterialOverageControlEnums.CheckState.PENDING.getValue());
        entity.setCheckBy(null);
        entity.setCheckTime(null);
        entity.setVersion(INITIAL_VERSION);
        return entity;
    }

    /** 构造新增规则的审计字段变更摘要。 */
    private List<AuditFieldChange> buildCreateAuditChanges(MaterialOverageControlEntity entity) {
        List<AuditFieldChange> changes = new ArrayList<>();
        changes.add(fieldChange(FIELD_BILL_TYPE, "控制主体", null,
                MaterialOverageControlEnums.BillType.describe(entity.getBillType())));
        changes.add(fieldChange(FIELD_MATE_TYPE, "物料维度", null,
                MaterialOverageControlEnums.MateType.describe(entity.getMateType())));
        changes.add(fieldChange(FIELD_DATA_TYPE, "单据类别", null,
                MaterialOverageControlEnums.DataType.describe(entity.getDataType())));
        changes.add(fieldChange(FIELD_CONTROL_TYPE, "控制方式", null,
                MaterialOverageControlEnums.ControlType.describe(entity.getControlType())));
        if (entity.getMinQty() != null) {
            changes.add(fieldChange(FIELD_MIN_QTY, "最小数量", null, formatDecimal(entity.getMinQty())));
        }
        if (entity.getMaxQty() != null) {
            changes.add(fieldChange(FIELD_MAX_QTY, "最大数量", null, formatDecimal(entity.getMaxQty())));
        }
        if (entity.getOverQty() != null) {
            changes.add(fieldChange(FIELD_OVER_QTY, "超数值", null, formatDecimal(entity.getOverQty())));
        }
        if (entity.getOverRate() != null) {
            changes.add(fieldChange(FIELD_OVER_RATE, "超数率(%)", null, formatDecimal(entity.getOverRate())));
        }
        if (entity.getOverLimit() != null) {
            changes.add(fieldChange(FIELD_OVER_LIMIT, "超数上限", null, formatDecimal(entity.getOverLimit())));
        }
        return changes;
    }

    /** 收集修改前后的全部字段级差异。 */
    private List<AuditFieldChange> collectDiffChanges(MaterialOverageControlEntity old,
                                                      MaterialOverageControlEntity target) {
        List<AuditFieldChange> changes = new ArrayList<>();
        if (!Objects.equals(old.getBillType(), target.getBillType())) {
            changes.add(fieldChange(FIELD_BILL_TYPE, "控制主体",
                    MaterialOverageControlEnums.BillType.describe(old.getBillType()),
                    MaterialOverageControlEnums.BillType.describe(target.getBillType())));
        }
        if (!Objects.equals(old.getProviderId(), target.getProviderId())) {
            changes.add(fieldChange(FIELD_PROVIDER_ID, "供应商",
                    String.valueOf(old.getProviderId()), String.valueOf(target.getProviderId())));
        }
        if (!Objects.equals(old.getMateType(), target.getMateType())) {
            changes.add(fieldChange(FIELD_MATE_TYPE, "物料维度",
                    MaterialOverageControlEnums.MateType.describe(old.getMateType()),
                    MaterialOverageControlEnums.MateType.describe(target.getMateType())));
        }
        if (!Objects.equals(old.getMaterialId(), target.getMaterialId())) {
            changes.add(fieldChange(FIELD_MATERIAL_ID, "物料",
                    String.valueOf(old.getMaterialId()), String.valueOf(target.getMaterialId())));
        }
        if (!Objects.equals(old.getCategoryId(), target.getCategoryId())) {
            changes.add(fieldChange(FIELD_CATEGORY_ID, "物料分类",
                    String.valueOf(old.getCategoryId()), String.valueOf(target.getCategoryId())));
        }
        if (!Objects.equals(old.getDataType(), target.getDataType())) {
            changes.add(fieldChange(FIELD_DATA_TYPE, "单据类别",
                    MaterialOverageControlEnums.DataType.describe(old.getDataType()),
                    MaterialOverageControlEnums.DataType.describe(target.getDataType())));
        }
        if (!Objects.equals(old.getSuperNumberType(), target.getSuperNumberType())) {
            changes.add(fieldChange(FIELD_SUPER_NUMBER_TYPE, "超数类型",
                    MaterialOverageControlEnums.SuperNumberType.describe(old.getSuperNumberType()),
                    MaterialOverageControlEnums.SuperNumberType.describe(target.getSuperNumberType())));
        }
        if (!Objects.equals(old.getSortOrder(), target.getSortOrder())) {
            changes.add(fieldChange(FIELD_SORT_ORDER, "序号",
                    String.valueOf(old.getSortOrder()), String.valueOf(target.getSortOrder())));
        }
        if (!sameDecimal(old.getMinQty(), target.getMinQty())) {
            changes.add(fieldChange(FIELD_MIN_QTY, "最小数量",
                    formatDecimal(old.getMinQty()), formatDecimal(target.getMinQty())));
        }
        if (!sameDecimal(old.getMaxQty(), target.getMaxQty())) {
            changes.add(fieldChange(FIELD_MAX_QTY, "最大数量",
                    formatDecimal(old.getMaxQty()), formatDecimal(target.getMaxQty())));
        }
        if (!Objects.equals(old.getControlType(), target.getControlType())) {
            changes.add(fieldChange(FIELD_CONTROL_TYPE, "控制方式",
                    MaterialOverageControlEnums.ControlType.describe(old.getControlType()),
                    MaterialOverageControlEnums.ControlType.describe(target.getControlType())));
        }
        if (!sameDecimal(old.getOverRate(), target.getOverRate())) {
            changes.add(fieldChange(FIELD_OVER_RATE, "超数率(%)",
                    formatDecimal(old.getOverRate()), formatDecimal(target.getOverRate())));
        }
        if (!sameDecimal(old.getOverQty(), target.getOverQty())) {
            changes.add(fieldChange(FIELD_OVER_QTY, "超数值",
                    formatDecimal(old.getOverQty()), formatDecimal(target.getOverQty())));
        }
        if (!sameDecimal(old.getOverLimit(), target.getOverLimit())) {
            changes.add(fieldChange(FIELD_OVER_LIMIT, "超数上限",
                    formatDecimal(old.getOverLimit()), formatDecimal(target.getOverLimit())));
        }
        if (!Objects.equals(nullToEmpty(old.getRemark()), nullToEmpty(target.getRemark()))) {
            changes.add(fieldChange(FIELD_REMARK, "备注",
                    nullToEmpty(old.getRemark()), nullToEmpty(target.getRemark())));
        }
        return changes;
    }

    /** 构造未脱敏的结构化字段变更记录项。 */
    private AuditFieldChange fieldChange(String field, String label, String before, String after) {
        return AuditFieldChange.builder()
                .field(field)
                .label(label)
                .before(before)
                .after(after)
                .masked(false)
                .build();
    }

    /** 在事务提交后发布物料超数控制数据变更审计事件（业务类型 202）。 */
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
        String summary = safeFields.isEmpty() ? operation : operation + "，变更项 " + safeFields.size() + " 条";
        DataChangeAuditEventCommand event = new DataChangeAuditEventCommand(
                context,
                targetId,
                DataChangeLogBusinessTypeEnum.MATERIAL_OVERAGE_CONTROL_VALUE,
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

    /** 复制并强制绑定日志查询参数为业务类型 202 与指定目标主键。 */
    private DataChangeLogQueryDTO copySafeLogQuery(DataChangeLogQueryDTO source, Long targetId) {
        DataChangeLogQueryDTO safe = new DataChangeLogQueryDTO();
        if (source != null) {
            safe.setPageNum(source.getPageNum());
            safe.setPageSize(source.getPageSize());
            safe.setKeywords(source.getKeywords());
            safe.setChangeAction(source.getChangeAction());
            safe.setStartDate(source.getStartDate());
            safe.setEndDate(source.getEndDate());
        }
        safe.setBusinessType(DataChangeLogBusinessTypeEnum.MATERIAL_OVERAGE_CONTROL_VALUE);
        safe.setTargetDataId(targetId);
        return safe;
    }

    /** 复制原实体字段用于构造合并后目标对象。 */
    private MaterialOverageControlEntity copyEntity(MaterialOverageControlEntity src) {
        MaterialOverageControlEntity copy = new MaterialOverageControlEntity();
        copy.setId(src.getId());
        copy.setBillType(src.getBillType());
        copy.setProviderId(src.getProviderId());
        copy.setMateType(src.getMateType());
        copy.setMaterialId(src.getMaterialId());
        copy.setCategoryId(src.getCategoryId());
        copy.setDataType(src.getDataType());
        copy.setSuperNumberType(src.getSuperNumberType());
        copy.setSortOrder(src.getSortOrder());
        copy.setMinQty(src.getMinQty());
        copy.setMaxQty(src.getMaxQty());
        copy.setControlType(src.getControlType());
        copy.setOverRate(src.getOverRate());
        copy.setOverQty(src.getOverQty());
        copy.setOverLimit(src.getOverLimit());
        copy.setRemark(src.getRemark());
        copy.setCheckState(src.getCheckState());
        copy.setCheckBy(src.getCheckBy());
        copy.setCheckTime(src.getCheckTime());
        copy.setVersion(src.getVersion());
        return copy;
    }

    /** 判断当前登录用户是否具备指定操作权限。 */
    private boolean hasPermission(String permission) {
        RequestUser currentUser = RequestUtil.getRequestUser();
        if (currentUser != null && Boolean.TRUE.equals(currentUser.getAdministratorFlag())) {
            return true;
        }
        UserPermission userPermission = RequestUtil.getUserPermission();
        return userPermission != null
                && userPermission.getPermissionList() != null
                && userPermission.getPermissionList().contains(permission);
    }

    /** 比较两个高精度数值是否数值等价（兼容尾零差异，区分 null 与 0）。 */
    private boolean sameDecimal(BigDecimal a, BigDecimal b) {
        if (a == null && b == null) {
            return true;
        }
        if (a == null || b == null) {
            return false;
        }
        return a.compareTo(b) == 0;
    }

    /** 规范化备注文本（去首尾空白，null 归为空串）。 */
    private String normalizeRemark(String raw) {
        return raw == null ? "" : raw.strip();
    }

    /** 将 null 字符串转为空串。 */
    private String nullToEmpty(String raw) {
        return raw == null ? "" : raw;
    }

    /** 格式化高精度数值为普通十进制字符串。 */
    private String formatDecimal(BigDecimal value) {
        return value == null ? "" : value.stripTrailingZeros().toPlainString();
    }

    /** 格式化日期时间为统一展示文本。 */
    private String formatDateTime(LocalDateTime time) {
        return time == null ? "" : DateUtil.format(time, DateFormatterEnum.YMD_HMS);
    }

    /** 清理首尾空白并转义 SQL LIKE 通配符。 */
    private String escapeLikeTerm(String raw) {
        String trimmed = StringUtils.stripToNull(raw);
        return trimmed == null ? null : escapeLikeRaw(trimmed);
    }

    /** 转义 SQL LIKE 特殊字符。 */
    private String escapeLikeRaw(String raw) {
        return raw.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    /** 统一打印 error 日志并构造可抛出业务异常。 */
    private BusinessException businessError(UserErrorCode code, String message, String operation, String keyValue) {
        BusinessException exception = new BusinessException(code, message);
        log.error("{} - {}, target: {}", BIZ_NAME, operation, keyValue, exception);
        return exception;
    }

    /** 待保存单行封装（携带行号、原实体与目标实体）。 */
    private record PendingSaveRow(int rowNo,
                                  MaterialOverageControlEntity oldEntity,
                                  MaterialOverageControlEntity targetEntity) {
    }

    /** 当前用户对面料（201）与辅料（202）的联合权限上下文。 */
    private record MaterialAccessContext(boolean hasFabricQuery,
                                         boolean hasAccessoryQuery,
                                         ResolvedDataScope fabricScope,
                                         ResolvedDataScope accessoryScope,
                                         boolean canViewFabricCode,
                                         boolean canViewFabricName,
                                         boolean canViewAccessoryCode,
                                         boolean canViewAccessoryName) {
    }

    /** 6 元控制维度键，实现自然字典序以统一多维度悲观锁加锁顺序。 */
    private record DimensionKey(int billType,
                                long providerId,
                                int mateType,
                                long materialId,
                                long categoryId,
                                int dataType) implements Comparable<DimensionKey> {

        private static final Comparator<DimensionKey> ORDER = Comparator
                .comparingInt(DimensionKey::billType)
                .thenComparingLong(DimensionKey::providerId)
                .thenComparingInt(DimensionKey::mateType)
                .thenComparingLong(DimensionKey::materialId)
                .thenComparingLong(DimensionKey::categoryId)
                .thenComparingInt(DimensionKey::dataType);

        static DimensionKey of(MaterialOverageControlEntity entity) {
            return new DimensionKey(
                    entity.getBillType(),
                    entity.getProviderId() == null ? MaterialOverageControlEnums.NONE_ID : entity.getProviderId(),
                    entity.getMateType(),
                    entity.getMaterialId() == null ? MaterialOverageControlEnums.NONE_ID : entity.getMaterialId(),
                    entity.getCategoryId() == null ? MaterialOverageControlEnums.NONE_ID : entity.getCategoryId(),
                    entity.getDataType()
            );
        }

        static DimensionKey of(MaterialOverageControlPreparedBO bo) {
            return new DimensionKey(
                    bo.getBillType(),
                    bo.getProviderId() == null ? MaterialOverageControlEnums.NONE_ID : bo.getProviderId(),
                    bo.getMateType(),
                    bo.getMaterialId() == null ? MaterialOverageControlEnums.NONE_ID : bo.getMaterialId(),
                    bo.getCategoryId() == null ? MaterialOverageControlEnums.NONE_ID : bo.getCategoryId(),
                    bo.getDataType()
            );
        }

        @Override
        public int compareTo(DimensionKey other) {
            return ORDER.compare(this, other);
        }
    }

    /** 左开右闭区间归一化条目，用于同维度不重叠排序判定。 */
    private record IntervalEntry(String label, BigDecimal low, BigDecimal high) {

        private static final Comparator<IntervalEntry> COMPARATOR = (a, b) -> {
            int cmp = a.low.compareTo(b.low);
            if (cmp != 0) {
                return cmp;
            }
            if (a.high == null && b.high == null) {
                return 0;
            }
            if (a.high == null) {
                return 1;
            }
            if (b.high == null) {
                return -1;
            }
            return a.high.compareTo(b.high);
        };

        static IntervalEntry fromDb(MaterialOverageControlEntity entity) {
            return new IntervalEntry("库内已有规则",
                    entity.getMinQty() == null ? NEGATIVE_INF_SENTINEL : entity.getMinQty(),
                    entity.getMaxQty());
        }

        static IntervalEntry fromPending(int rowNo, MaterialOverageControlEntity entity) {
            return new IntervalEntry("第 " + rowNo + " 行",
                    entity.getMinQty() == null ? NEGATIVE_INF_SENTINEL : entity.getMinQty(),
                    entity.getMaxQty());
        }

        static IntervalEntry fromPrepared(MaterialOverageControlPreparedBO bo) {
            return new IntervalEntry("第 " + bo.getRowNumber() + " 行",
                    bo.getMinQty() == null ? NEGATIVE_INF_SENTINEL : bo.getMinQty(),
                    bo.getMaxQty());
        }
    }

    /** 使用原查询列 -> 核对记录存在性 -> 套用物料超数控制原详情保护。 */
    @Override
    public MaterialOverageControlVO queryDetail(Long id) {
        // 该档案全公司共享，关联字段按下方原服务规则复核。
        MaterialOverageControlVO row = super.baseMapper.queryDetail(id);
        if (row == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "物料超数控制记录不可用", "查询物料超数控制", String.valueOf(id));
        }
        // 与列表共用关联物料范围和审计姓名裁剪，越界关联禁止整条投递。
        enrichAndProtectViews(List.of(row), resolveMaterialAccessContext());
        if (Boolean.TRUE.equals(row.getMaterialReadonly())) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "关联物料不可用", "查询规则详情", String.valueOf(id));
        }
        return row;
    }
}
