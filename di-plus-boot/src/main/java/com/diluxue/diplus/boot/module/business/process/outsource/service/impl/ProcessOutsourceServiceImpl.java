package com.diluxue.diplus.boot.module.business.process.outsource.service.impl;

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
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.DateFormatterEnum;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.context.AuditContext;
import com.diluxue.diplus.base.module.support.audit.context.AuditContextHolder;
import com.diluxue.diplus.base.module.support.audit.event.AuditChangeSourceTypeEnum;
import com.diluxue.diplus.base.module.support.audit.event.DataChangeAuditEventCommand;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.datachangelog.domain.vo.DataChangeLogVO;
import com.diluxue.diplus.base.module.support.dict.dao.DictDao;
import com.diluxue.diplus.base.module.support.dict.dao.DictDataDao;
import com.diluxue.diplus.base.module.support.dict.domain.entity.DictDataEntity;
import com.diluxue.diplus.base.module.support.dict.domain.entity.DictEntity;
import com.diluxue.diplus.boot.module.business.aps.node.dao.ApsNodeDao;
import com.diluxue.diplus.boot.module.business.aps.node.domain.entity.ApsNodeEntity;
import com.diluxue.diplus.boot.module.business.partner.factory.dao.PartnerFactoryDao;
import com.diluxue.diplus.boot.module.business.partner.factory.service.PartnerFactoryTypeService;
import com.diluxue.diplus.boot.module.business.product.route.dao.ProductItemRouteDao;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import com.diluxue.diplus.boot.module.business.process.outsource.dao.ProcessOutsourceDao;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.dto.ProcessOutsourceActionDTO;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.dto.ProcessOutsourceAddDTO;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.dto.ProcessOutsourceSwitchDTO;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.dto.ProcessOutsourceUpdateDTO;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.dto.query.ProcessOutsourceQueryDTO;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.entity.ProcessOutsourceEntity;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.vo.ProcessOutsourceExcelVO;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.vo.ProcessOutsourceLogVO;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.vo.ProcessOutsourceVO;
import com.diluxue.diplus.boot.module.business.process.outsource.service.ProcessOutsourceService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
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
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * 外发工序档案业务服务实现。
 *
 * <p>完整实现外发工序 3 类固定加工类型的增删改查、自动发 OW 码与旧码兼容、交接点与特殊工艺联动、
 * 专管加工厂分类字典复用、行内白名单 4 项开关、删前加工厂引用拦截、全量受控导出与变更摘要日志。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProcessOutsourceServiceImpl extends ServiceImpl<ProcessOutsourceDao, ProcessOutsourceEntity>
        implements ProcessOutsourceService {
    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.system.design.PageDesignService pageFields;

    @jakarta.annotation.Resource
    private ApsNodeDao apsNodeDao;


    /** 统一日志所属业务名称。 */
    private static final String BIZ_NAME = "外发工序档案";

    /** 新建记录初始乐观锁版本号。 */
    private static final int INITIAL_VERSION = 0;

    /** 单条条件更新或逻辑删除语句期望受影响行数。 */
    private static final int EXPECTED_AFFECTED_ROWS = 1;

    /** 删前冲突提示最多附带的关联加工厂名称数量。 */
    private static final int MAX_CONFLICT_FACTORY_NAMES = 5;

    /** 导出中文集合拼接分隔符。 */
    private static final String EXPORT_JOIN_SEPARATOR = "、";

    /** 停用态历史关联工序的展示后缀。 */
    private static final String DISABLED_SUFFIX = "（已停用）";

    /** 字段权限标识：编码。 */
    private static final String FIELD_CODE = "code";

    /** 字段权限标识：名称。 */
    private static final String FIELD_NAME = "name";

    /** 字段权限标识：加工类型。 */
    private static final String FIELD_OUTSOURCE_TYPE = "outsourceType";

    /** 字段权限标识：加工厂分类。 */
    private static final String FIELD_FACTORY_TYPE_ID = "factoryTypeId";

    /** 字段权限标识：交接点。 */
    private static final String FIELD_SEND_TYPE = "sendType";

    /** 字段权限标识：特殊工艺类型。 */
    private static final String FIELD_SPECIAL_PROCESS_TYPE = "specialProcessType";

    /** 字段权限标识：关联工序组。 */
    private static final String FIELD_GROUP_IDS = "groupIds";

    /** 字段权限标识：关联工序。 */
    private static final String FIELD_OPERATION_IDS = "operationIds";

    /** 字段权限标识：启停状态。 */
    private static final String FIELD_STATUS = "status";

    /** 系统员工姓名字段标识。 */
    private static final String FIELD_SYSTEM_USER_REAL_NAME = "realName";

    private final BizNoUtil bizNoUtil;
    private final FieldAccess fieldAccess;
    private final DictDao dictDao;
    private final DictDataDao dictDataDao;
    private final PartnerFactoryTypeService partnerFactoryTypeService;
    private final PartnerFactoryDao partnerFactoryDao;
    private final DataChangeLogDao dataChangeLogDao;
    private final AuditEventPublisher auditEventPublisher;
    private final UserService auditUsers;
    private final ProductItemRouteDao productItemRouteDao;
    private final DataScopeResolver dataScopeResolver;

    /**
     * 按加工类型、查询区与表头条件分页查询外发工序列表，并批量补齐关联名称、明细与审计人姓名。
     *
     * <p>执行流程：步骤一 -> 校验可选加工类型及交接点/业务类型筛选编码并构造安全查询副本 ->
     * 步骤二 -> 调用 PageUtil 校验表头白名单与实时字段查看权 ->
     * 步骤三 -> 执行同源分页 SQL 读取基础列 ->
     * 步骤四 -> 批量回填加工厂分类名、有序关联工序组/工序及审计人姓名后返回分页结果。</p>
     *
     * @param query 分页与筛选参数
     * @return 外发工序分页结果
     */
    @Override
    public PageResult<ProcessOutsourceVO> queryPage(ProcessOutsourceQueryDTO query) {
        // 统一记录分页查询入口日志，便于追踪翻页与过滤行为
        log.info("{} - 分页查询, pageNum: {}", BIZ_NAME, query.getPageNum());
        // 构造转义后的安全查询副本并核验静态枚举筛选值
        ProcessOutsourceQueryDTO safeQuery = prepareSafeQuery(query);
        // 统一执行表头过滤、表头排序白名单及实时字段查看权校验
        Page<ProcessOutsourceVO> page = PageUtil.convert2PageQuery(safeQuery);
        // 执行同源分页 SQL 查询未删除外发工序
        safeQuery.prepareFilters(pageFields, "processOutsource", query==null ? null : query.getExtensionFilter());
        List<ProcessOutsourceVO> records = super.baseMapper.queryPage(page, safeQuery);
        if (!records.isEmpty()) {
            // 批量组装加工厂分类、有序工序组与工序名称/明细，避免 N+1 查询
            enrichVos(records);
            // 按字段查看权批量装配列表审计人姓名（普通用户清空审计人主键）
            auditUsers.fillAuditNames(records, ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, false);
        }
        return PageUtil.convert2PageResult(page, records);
    }

    /**
     * 按主键查询单个未删除外发工序详情。
     *
     * <p>执行流程：步骤一 -> 校验主键正数并复核当前登录会话 ->
     * 步骤二 -> 按主键查询有效外发工序实体，不存在时抛出 DATA_NOT_EXIST ->
     * 步骤三 -> 映射为展示视图并补齐加工厂分类、有序工序组与工序明细及详情审计人姓名后返回。</p>
     *
     * @param id 外发工序主键 ID
     * @return 外发工序详情视图对象
     */
    @Override
    public ProcessOutsourceVO queryDetail(Long id) {
        if (id == null || id <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "外发工序主键 ID 不合法", "查询详情", String.valueOf(id));
        }
        // 记录详情读取关键定位参数
        log.info("{} - 查询详情, outsourceId: {}", BIZ_NAME, id);
        // 详情读取前复核当前登录会话有效性
        RequestUtil.verifyCurrentSession();
        // 按主键读取未删除外发工序实体
        ProcessOutsourceEntity entity = super.getById(id);
        if (entity == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "外发工序不存在或已删除", "查询详情", String.valueOf(id));
        }
        // 将持久化实体转换为受控视图对象并批量补齐关联信息与审计人姓名
        ProcessOutsourceVO vo = toVo(entity);
        enrichVos(List.of(vo));
        auditUsers.fillAuditNames(List.of(vo), ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, true);
        return vo;
    }

    /**
     * 新建外发工序档案（事务内完成发号、专管字典锁校验、同类型编码查重与落库）。
     *
     * <p>执行流程：步骤一 -> 校验加工类型、交接点联动（外发加工另验 sendType 修改权）、业务与特殊工艺联动及外厂裁剪边界 ->
     * 步骤二 -> 规范化名称与编码（留空发 OW 码并标记自动编码，手填保留原码） ->
     * 步骤三 -> 校验加工厂分类归属专管字典，并按源查询权校验关联工序组与启用态关联工序 ->
     * 步骤四 -> 查重 (outsourceType, code)、复核会话、落库并返回主键 ID。</p>
     *
     * @param input 经过字段权限过滤的新增请求参数
     * @return 新建外发工序雪花主键 ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(
            businessType = DataChangeLogBusinessTypeEnum.PROCESS_OUTSOURCE_VALUE,
            action = DataChangeLogActionEnum.INSERT,
            targetDataId = "#result",
            operation = "新建外发工序"
    )
    public Long create(ProcessOutsourceAddDTO input) {
        // 核验加工类型属于 2/4/6 固定枚举
        ProcessEnums.OutsourceType outsourceType = requireOutsourceType(input.getOutsourceType(), "新建外发工序");
        // 记录新建入口日志，标记加工类型便于排障
        log.info("{} - 新建外发工序, outsourceType: {}", BIZ_NAME, outsourceType.getValue());

        // 规范化必填名称与可选手工编码
        String name = normalizeRequiredName(input.getName(), "新建外发工序");
        String manualCode = StringUtils.trimToNull(input.getCode());
        // 根据加工类型解析并校验交接点（面料固定 6、裁片默认 2、外发必填且另验修改权）
        Integer sendType = resolveCreateSendType(outsourceType, input.getSendType());
        // 校验业务类型与特殊工艺类型联动（非特殊工艺拒绝提交非空特殊工艺类型）
        Integer businessType = validateOptionalBusinessType(input.getBusinessType(), "新建外发工序");
        Integer specialProcessType = resolveCreateSpecialProcessType(businessType, input.getSpecialProcessType());
        // 校验是否外厂裁剪仅允许在外发加工类型下开启
        int isOutsourceCut = resolveOutsourceCutFlag(outsourceType, input.getIsOutsourceCut(), "新建外发工序");

        // 非空加工厂分类须加锁核验归属专管字典 partner_factory_type，防止与字典删除并发冲突
        Long factoryTypeId = input.getFactoryTypeId();
        if (factoryTypeId != null) {
            partnerFactoryTypeService.lockAndValidateTypeIds(List.of(factoryTypeId));
        }

        // 校验有序关联工序组（存在未删除）与关联工序（存在未删除且启用态）
        List<Long> groupIds = validateCreateGroupIds(input.getGroupIds());
        List<Long> operationIds = validateCreateOperationIds(input.getOperationIds());

        // 留空由平台统一发放 OW 18 位编码；手填保留历史原文编码
        boolean isAutoCode = manualCode == null;
        String finalCode = isAutoCode
                ? bizNoUtil.generateOrderNo(BizOrderTypeEnum.PROCESS_OUTSOURCE)
                : manualCode;

        // 预检同加工类型下未删除编码唯一性（数据库 uk_active_type_code 同步兜底）
        rejectIfDuplicateCode(outsourceType.getValue(), finalCode, null, "新建外发工序");

        // 组装新建持久化实体并初始化各项业务默认值（其中是否外协入库默认 1）
        ProcessOutsourceEntity entity = new ProcessOutsourceEntity();
        entity.setOutsourceType(outsourceType.getValue());
        entity.setCode(finalCode);
        entity.setAutoCode(isAutoCode ? ProcessEnums.FLAG_YES : ProcessEnums.FLAG_NO);
        entity.setName(name);
        entity.setFactoryTypeId(factoryTypeId);
        entity.setSendType(sendType);
        entity.setPrice(input.getPrice());
        entity.setBusinessType(businessType);
        entity.setSpecialProcessType(specialProcessType);
        entity.setGroupIds(groupIds);
        entity.setOperationIds(operationIds);
        entity.setStatus(defaultFlag(input.getStatus(), ProcessEnums.EnableStatus.ENABLED.getValue()));
        entity.setIsOutsourceCut(isOutsourceCut);
        entity.setIsWholeSew(defaultFlag(input.getIsWholeSew(), ProcessEnums.FLAG_NO));
        entity.setIsWholeOutsource(defaultFlag(input.getIsWholeOutsource(), ProcessEnums.FLAG_NO));
        entity.setBackBySecondCard(defaultFlag(input.getBackBySecondCard(), ProcessEnums.FLAG_NO));
        entity.setIsOutsourcingIn(defaultFlag(input.getIsOutsourcingIn(), ProcessEnums.FLAG_YES));
        entity.setIsScanInFilter(defaultFlag(input.getIsScanInFilter(), ProcessEnums.FLAG_NO));
        entity.setDefaultQuote(defaultFlag(input.getDefaultQuote(), ProcessEnums.FLAG_NO));
        entity.setDefaultItemQuote(defaultFlag(input.getDefaultItemQuote(), ProcessEnums.FLAG_NO));
        entity.setDefaultOrderQuote(defaultFlag(input.getDefaultOrderQuote(), ProcessEnums.FLAG_NO));
        entity.setRemark(StringUtils.trimToNull(input.getRemark()));
        entity.setVersion(INITIAL_VERSION);
        entity.setDeleted(DeletedEnum.NOT_DELETED.getValue());

        // 落库前复核当前会话有效性，并捕获并发唯一索引冲突转为业务错误
        RequestUtil.verifyCurrentSession();
        try {
            boolean saved = super.save(entity);
            if (!saved) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "保存外发工序失败，请重试",
                        "新建外发工序", finalCode);
            }
        } catch (DuplicateKeyException duplicateKeyException) {
            log.error("{} - 新建外发工序触发同类型编码唯一冲突, code: {}", BIZ_NAME, finalCode, duplicateKeyException);
            throw new BusinessException(UserErrorCode.ALREADY_EXIST, "同加工类型下外发工序编码已存在");
        }
        // 记录新建成功主键
        log.info("{} - 新建外发工序成功, outsourceId: {}", BIZ_NAME, entity.getId());
        var createdId = entity.getId();
        pageFields.save("processOutsource",Long.valueOf(createdId),input.getExtensions(),true);
        return createdId;
    }

    /**
     * 编辑外发工序档案（事务锁行、按字段权限合并差异并写回变化列）。
     *
     * <p>执行流程：步骤一 -> 锁定目标外发工序并核对乐观锁版本号 ->
     * 步骤二 -> 用未脱敏原值构造同类型 UpdateDTO 并调用 fieldAccess.merge 合并且校验已提交可写字段 ->
     * 步骤三 -> 拦截加工类型变更、面料加工改交接点、非外发加工开外厂裁剪及非法特殊工艺联动 ->
     * 步骤四 -> 校验变更的加工厂分类、有序工序组与新增关联工序（保留历史停用项），无变化直接返回 ->
     * 步骤五 -> 复核会话、执行带 @Version 的差异更新并处理并发冲突。</p>
     *
     * @param input 含主键、乐观锁版本号与变更字段的编辑请求参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(
            businessType = DataChangeLogBusinessTypeEnum.PROCESS_OUTSOURCE_VALUE,
            action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#args[0].id",
            operation = "修改外发工序"
    )
    public void update(ProcessOutsourceUpdateDTO input) {
        Long outsourceId = input.getId();
        // 记录编辑入口主键
        log.info("{} - 修改外发工序, outsourceId: {}", BIZ_NAME, outsourceId);
        // 锁定当前未删除外发工序并校验乐观锁版本号
        ProcessOutsourceEntity before = lockAndCheckVersion(outsourceId, input.getVersion(), "修改外发工序");
        ProcessEnums.OutsourceType outsourceType = requireOutsourceType(before.getOutsourceType(), "修改外发工序");

        // 以最新锁定行原值构造同类型 UpdateDTO，通过 FieldAccess.merge 合并且按 Update 组校验已提交合法字段
        ProcessOutsourceUpdateDTO original = buildOriginalUpdateDto(before);
        ProcessOutsourceUpdateDTO merged = fieldAccess.merge(original, input);

        // 编辑禁止变更加工类型（仅允许省略或传原值）
        if (!Objects.equals(before.getOutsourceType(), merged.getOutsourceType())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "编辑不允许修改加工类型",
                    "修改外发工序", String.valueOf(outsourceId));
        }

        // 校验编码：编码不可为空且同类型唯一
        String nextCode = normalizeRequiredText(merged.getCode(), "外发工序编码", "修改外发工序");
        boolean codeChanged = !Objects.equals(before.getCode(), nextCode);
        String nextName = normalizeRequiredName(merged.getName(), "修改外发工序");

        // 校验交接点：面料加工固定为 6 不可改，其余类型须为 1–6 有效交接点；已被来源 3/4 生产节点引用时禁止改出 {2,4}
        Integer nextSendType = resolveUpdateSendType(outsourceType, merged.getSendType(), outsourceId);
        if (!Objects.equals(before.getSendType(), nextSendType)
                && !ApsNodeEntity.HANDOVER_ALLOWED_OUTSOURCE_SEND_TYPES.contains(nextSendType)
                && apsNodeDao != null
                && apsNodeDao.existsByExternalProcessInSources(
                        before.getId(),
                        List.of(
                                ApsNodeEntity.SourceType.PRODUCE_RECORD.getValue(),
                                ApsNodeEntity.SourceType.WORKSHOP_HANDOVER.getValue()
                        ))) {
            throw businessError(UserErrorCode.PARAM_ERROR,
                    "外发工序已被产量录入或车间交接生产节点引用，交接点仅允许保持在裁片加工或外发加工",
                    "修改外发工序", String.valueOf(outsourceId));
        }

        // 校验业务类型与特殊工艺类型联动：切为非 4 时拒绝提交非空特殊工艺并自动清空原值
        Integer nextBusinessType = validateOptionalBusinessType(merged.getBusinessType(), "修改外发工序");
        boolean specialSubmitted = isPropertySubmitted(input, FIELD_SPECIAL_PROCESS_TYPE);
        Integer nextSpecialProcessType = resolveUpdateSpecialProcessType(
                nextBusinessType, merged.getSpecialProcessType(), specialSubmitted, outsourceId);

        // 校验是否外厂裁剪仅外发加工允许开启
        int nextOutsourceCut = resolveOutsourceCutFlag(outsourceType, merged.getIsOutsourceCut(), "修改外发工序");

        // 加工厂分类发生变化且非空时加锁核验归属专管字典 partner_factory_type
        Long nextFactoryTypeId = merged.getFactoryTypeId();
        if (nextFactoryTypeId != null && !Objects.equals(before.getFactoryTypeId(), nextFactoryTypeId)) {
            partnerFactoryTypeService.lockAndValidateTypeIds(List.of(nextFactoryTypeId));
        }

        // 关联工序组与关联工序区分省略（保留原值含历史停用项）与显式提交（校验新增项有效性）
        List<Long> beforeGroupIds = normalizeIdList(before.getGroupIds());
        List<Long> nextGroupIds = resolveUpdateGroupIds(input, beforeGroupIds, merged.getGroupIds());
        List<Long> beforeOperationIds = normalizeIdList(before.getOperationIds());
        List<Long> nextOperationIds = resolveUpdateOperationIds(input, beforeOperationIds, merged.getOperationIds());

        // 组装差异补丁与显式置空条件，仅对实际发生变化的列执行更新
        ProcessOutsourceEntity patch = new ProcessOutsourceEntity();
        LambdaUpdateWrapper<ProcessOutsourceEntity> wrapper = Wrappers.lambdaUpdate(ProcessOutsourceEntity.class)
                .eq(ProcessOutsourceEntity::getId, before.getId());
        boolean changed = false;
        changed |= applyDiff(before.getCode(), nextCode, ProcessOutsourceEntity::getCode, patch::setCode, wrapper);
        changed |= applyDiff(before.getName(), nextName, ProcessOutsourceEntity::getName, patch::setName, wrapper);
        changed |= applyDiff(before.getFactoryTypeId(), nextFactoryTypeId,
                ProcessOutsourceEntity::getFactoryTypeId, patch::setFactoryTypeId, wrapper);
        changed |= applyDiff(before.getSendType(), nextSendType,
                ProcessOutsourceEntity::getSendType, patch::setSendType, wrapper);
        changed |= applyDecimalDiff(before.getPrice(), merged.getPrice(),
                ProcessOutsourceEntity::getPrice, patch::setPrice, wrapper);
        changed |= applyDiff(before.getBusinessType(), nextBusinessType,
                ProcessOutsourceEntity::getBusinessType, patch::setBusinessType, wrapper);
        changed |= applyDiff(before.getSpecialProcessType(), nextSpecialProcessType,
                ProcessOutsourceEntity::getSpecialProcessType, patch::setSpecialProcessType, wrapper);
        if (!Objects.equals(beforeGroupIds, nextGroupIds)) {
            // group_ids 为非空 JSON 列，变更时一律通过实体字段交由 LongJsonListTypeHandler 写回
            patch.setGroupIds(nextGroupIds);
            changed = true;
        }
        if (!Objects.equals(beforeOperationIds, nextOperationIds)) {
            // operation_ids 为非空 JSON 列，变更时一律通过实体字段交由 LongJsonListTypeHandler 写回
            patch.setOperationIds(nextOperationIds);
            changed = true;
        }
        changed |= applyDiff(before.getStatus(), merged.getStatus(),
                ProcessOutsourceEntity::getStatus, patch::setStatus, wrapper);
        changed |= applyDiff(before.getIsOutsourceCut(), nextOutsourceCut,
                ProcessOutsourceEntity::getIsOutsourceCut, patch::setIsOutsourceCut, wrapper);
        changed |= applyDiff(before.getIsWholeSew(), merged.getIsWholeSew(),
                ProcessOutsourceEntity::getIsWholeSew, patch::setIsWholeSew, wrapper);
        changed |= applyDiff(before.getIsWholeOutsource(), merged.getIsWholeOutsource(),
                ProcessOutsourceEntity::getIsWholeOutsource, patch::setIsWholeOutsource, wrapper);
        changed |= applyDiff(before.getBackBySecondCard(), merged.getBackBySecondCard(),
                ProcessOutsourceEntity::getBackBySecondCard, patch::setBackBySecondCard, wrapper);
        changed |= applyDiff(before.getIsOutsourcingIn(), merged.getIsOutsourcingIn(),
                ProcessOutsourceEntity::getIsOutsourcingIn, patch::setIsOutsourcingIn, wrapper);
        changed |= applyDiff(before.getIsScanInFilter(), merged.getIsScanInFilter(),
                ProcessOutsourceEntity::getIsScanInFilter, patch::setIsScanInFilter, wrapper);
        changed |= applyDiff(before.getDefaultQuote(), merged.getDefaultQuote(),
                ProcessOutsourceEntity::getDefaultQuote, patch::setDefaultQuote, wrapper);
        changed |= applyDiff(before.getDefaultItemQuote(), merged.getDefaultItemQuote(),
                ProcessOutsourceEntity::getDefaultItemQuote, patch::setDefaultItemQuote, wrapper);
        changed |= applyDiff(before.getDefaultOrderQuote(), merged.getDefaultOrderQuote(),
                ProcessOutsourceEntity::getDefaultOrderQuote, patch::setDefaultOrderQuote, wrapper);
        String nextRemark = normalizeChangedText(before.getRemark(), merged.getRemark());
        changed |= applyDiff(before.getRemark(), nextRemark,
                ProcessOutsourceEntity::getRemark, patch::setRemark, wrapper);

        // 无任何字段变化时不写库、不推进版本号
        // 共享本次锁定的主记录与版本，扩展值变化也须推进主版本。
        boolean extensionsChanged = input.getExtensions() != null
                && pageFields.save("processOutsource", input.getId(), input.getExtensions(), false);
        if (!changed && !extensionsChanged) {
            return;
        }
        if (codeChanged) {
            rejectIfDuplicateCode(before.getOutsourceType(), nextCode, before.getId(), "修改外发工序");
            patch.setAutoCode(ProcessEnums.FLAG_NO);
        }

        // 置空补丁主键并填入期望旧版本号，交由 @Version 乐观锁插件原子校验并自增版本
        patch.setId(null);
        patch.setVersion(before.getVersion());
        RequestUtil.verifyCurrentSession();
        try {
            boolean updated = super.update(patch, wrapper);
            if (!updated) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "外发工序已变更，请刷新后重试",
                        "修改外发工序", String.valueOf(outsourceId));
            }
        } catch (DuplicateKeyException duplicateKeyException) {
            log.error("{} - 修改外发工序触发同类型编码唯一冲突, outsourceId: {}", BIZ_NAME, outsourceId, duplicateKeyException);
            throw new BusinessException(UserErrorCode.ALREADY_EXIST, "同加工类型下外发工序编码已存在");
        }
        log.info("{} - 修改外发工序成功, outsourceId: {}", BIZ_NAME, outsourceId);
    }

    /**
     * 切换外发工序列表行内白名单 4 项开关之一，并返回最新乐观锁版本号。
     *
     * <p>执行流程：步骤一 -> 校验目标字段在白名单 4 项内并精确校验单字段修改权 ->
     * 步骤二 -> 锁定目标行核验版本号与加工类型边界（isOutsourceCut 仅限外发加工） ->
     * 步骤三 -> 目标值与当前值一致时直接返回原版本号；否则复核会话并执行 @Version 原子更新，返回递增后的新版本号。</p>
     *
     * @param input 行内开关更新请求参数
     * @return 最新乐观锁版本号
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(
            businessType = DataChangeLogBusinessTypeEnum.PROCESS_OUTSOURCE_VALUE,
            action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#args[0].id",
            operation = "切换外发工序开关"
    )
    public Integer switchField(ProcessOutsourceSwitchDTO input) {
        // 仅允许白名单 4 个开关字段通过本接口修改，拦截任意越界字段
        ProcessEnums.OutsourceSwitchField switchField = ProcessEnums.OutsourceSwitchField.fromValue(input.getField());
        if (switchField == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "不支持的行内开关字段：" + input.getField(),
                    "切换行内开关", String.valueOf(input.getId()));
        }
        // 精确校验当前操作者对目标单个开关字段的修改权，缺权直接抛 30005
        fieldAccess.requireEdit(ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, switchField.getValue());
        log.info("{} - 切换行内开关, outsourceId: {}", BIZ_NAME, input.getId());

        // 锁定目标外发工序行并核对乐观锁版本号
        ProcessOutsourceEntity before = lockAndCheckVersion(input.getId(), input.getVersion(), "切换行内开关");
        // isOutsourceCut 仅外发加工（outsourceType = 4）允许操作，防止其他类型越界修改
        if (switchField.isOutsourceOnly()
                && !Objects.equals(before.getOutsourceType(), ProcessEnums.OutsourceType.OUTSOURCE.getValue())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "仅外发加工允许切换是否外厂裁剪",
                    "切换行内开关", String.valueOf(before.getId()));
        }

        // 比对当前字段值与目标值，若无实际变化直接返回原版本号不触发写库
        Integer targetValue = input.getValue();
        Integer currentValue = readSwitchValue(before, switchField);
        if (Objects.equals(currentValue, targetValue)) {
            return before.getVersion();
        }

        // 仅写入单个开关字段并带上旧版本号触发 @Version 乐观锁校验与递增
        ProcessOutsourceEntity patch = new ProcessOutsourceEntity();
        applySwitchValue(patch, switchField, targetValue);
        patch.setVersion(before.getVersion());
        LambdaUpdateWrapper<ProcessOutsourceEntity> wrapper = Wrappers.lambdaUpdate(ProcessOutsourceEntity.class)
                .eq(ProcessOutsourceEntity::getId, before.getId());

        // 写库前复核会话并校验单行更新生效
        RequestUtil.verifyCurrentSession();
        boolean updated = super.update(patch, wrapper);
        if (!updated) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "外发工序已变更，请刷新后重试",
                    "切换行内开关", String.valueOf(before.getId()));
        }
        Integer nextVersion = before.getVersion() + 1;
        log.info("{} - 切换行内开关成功, outsourceId: {}", BIZ_NAME, before.getId());
        return nextVersion;
    }

    /**
     * 批量逻辑删除外发工序，事务锁内全量校验版本与加工厂引用，任一冲突整批拒绝。
     *
     * <p>执行流程：步骤一 -> 校验定位列表无重复 ID 并按主键升序排列 ->
     * 步骤二 -> 事务内按主键升序批量锁行，核验全部存在且版本号一致 ->
     * 步骤三 -> 逐条检查未删除加工厂 process_ids 引用，命中任一引用即整批拒绝并提示关联加工厂 ->
     * 步骤四 -> 复核会话，逐条按主键与旧版本执行条件逻辑删除，并注册事务提交后删除审计事件。</p>
     *
     * @param input 批量删除定位参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteBatch(ProcessOutsourceActionDTO input) {
        List<ProcessOutsourceActionDTO.Target> items = input.getItems();
        // 按提交顺序校验主键无重复并建立期望版本号索引
        Map<Long, Integer> expectedVersionById = new LinkedHashMap<>(items.size());
        for (ProcessOutsourceActionDTO.Target item : items) {
            if (expectedVersionById.putIfAbsent(item.getId(), item.getVersion()) != null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "批量删除列表中存在重复的外发工序 ID",
                        "批量删除", String.valueOf(item.getId()));
            }
        }
        log.info("{} - 批量删除外发工序, count: {}", BIZ_NAME, expectedVersionById.size());

        // 按主键升序加排他锁，消除多条并发删除死锁风险
        List<Long> sortedIds = new ArrayList<>(expectedVersionById.keySet());
        sortedIds.sort(Comparator.naturalOrder());
        List<ProcessOutsourceEntity> lockedRows = super.baseMapper.selectByIdsForUpdate(sortedIds);
        if (lockedRows.size() != sortedIds.size()) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "部分外发工序不存在或已删除，请刷新后重试",
                    "批量删除", String.valueOf(sortedIds.size()));
        }

        // 全量核验乐观锁版本号及加工厂引用，任一条不满足整批拒绝
        for (ProcessOutsourceEntity row : lockedRows) {
            Integer expectedVersion = expectedVersionById.get(row.getId());
            if (!Objects.equals(expectedVersion, row.getVersion())) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT,
                        "外发工序【" + row.getName() + "】已被修改，请刷新后重试",
                        "批量删除", String.valueOf(row.getId()));
            }
            if (super.baseMapper.referencedBySupply(row.getId())) {
                throw businessError(UserErrorCode.PARAM_ERROR,"已有生产执行记录引用该工序，请改用停用","批量删除",String.valueOf(row.getId()));
            }
            // 检查未删除加工厂（partner_factory.process_ids）是否引用当前外发工序
            List<String> refFactories = partnerFactoryDao.selectReferencingFactoryNamesByProcessId(
                    row.getId(), MAX_CONFLICT_FACTORY_NAMES);
            if (refFactories != null && !refFactories.isEmpty()) {
                String factorySummary = String.join(EXPORT_JOIN_SEPARATOR, refFactories);
                throw businessError(UserErrorCode.PARAM_ERROR,
                        "外发工序【" + row.getName() + "】已被加工厂【" + factorySummary + "】引用，无法删除",
                        "批量删除", String.valueOf(row.getId()));
            }
        }
        // 始终核验全量反向引用，仅有实际款号查询和编码查看权时向联表传递当前范围。
        var itemScope = hasOperationPermission("product:item:query") && fieldAccess.canView("productItem", FIELD_CODE)
                ? dataScopeResolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM) : null;
        // 款号不在可见范围内时仍命中锁定的工艺路线，不能因此放行删除。
        List<String> refRouteItemCodes = productItemRouteDao.selectReferencingItemCodesByOutsourceIds(
                sortedIds, MAX_CONFLICT_FACTORY_NAMES, itemScope);
        if (refRouteItemCodes != null && !refRouteItemCodes.isEmpty()) {
            // 只要有一个受限来源就统一提示，错误日志也不写入隐藏款号。
            if (refRouteItemCodes.stream().anyMatch(StringUtils::isBlank)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "外发工序已被工艺路线引用，无法删除",
                        "批量删除", String.valueOf(sortedIds.size()));
            }
            // 仅展示权限范围内的原始业务编码。
            String itemSummary = String.join(EXPORT_JOIN_SEPARATOR, refRouteItemCodes);
            throw businessError(UserErrorCode.PARAM_ERROR,
                    "外发工序已被款号【" + itemSummary + "】的工艺路线引用，无法删除",
                    "批量删除", itemSummary);
        }
        // 反向引用锁检：存在未删除生产节点（单选或多选工艺路线）引用待删外发工序时整批拒绝
        if (apsNodeDao != null && apsNodeDao.existsByExternalProcessIds(sortedIds)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "外发工序已被生产节点引用，无法删除",
                    "批量删除", String.valueOf(sortedIds.size()));
        }

        // 写库前复核当前会话并逐条按旧版本号执行原子逻辑删除
        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        for (ProcessOutsourceEntity row : lockedRows) {
            int affected = super.baseMapper.logicDeleteByIdAndVersion(
                    row.getId(), row.getVersion(), operatorId, now);
            if (affected != EXPECTED_AFFECTED_ROWS) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT,
                        "外发工序【" + row.getName() + "】状态已变更，请刷新后重试",
                        "批量删除", String.valueOf(row.getId()));
            }
            // 注册事务提交后投递删除审计事件，确保事务回滚不产生脏日志
            publishDeleteAuditAfterCommit(row.getId(), row.getName());
        }
        log.info("{} - 批量删除外发工序成功, count: {}", BIZ_NAME, lockedRows.size());
    }

    /**
     * 按当前完整筛选条件与排序跨页全量查询待导出外发工序列表（上限 10,000 行）。
     *
     * <p>执行流程：步骤一 -> 构造安全查询副本并校验表头筛选与排序权限 ->
     * 步骤二 -> 执行同源导出 SQL 多查 1 条判界，空集报 DATA_NOT_EXIST、超 10,000 行报 PARAM_ERROR ->
     * 步骤三 -> 批量补齐关联名称与审计人姓名并转换为可读文字导出行返回。</p>
     *
     * @param query 外发工序筛选与表头排序参数
     * @return 受控导出视图列表
     */
    @Override
    public List<ProcessOutsourceExcelVO> queryExport(ProcessOutsourceQueryDTO query) {
        log.info("{} - 全量导出查询, outsourceType: {}", BIZ_NAME, query == null ? null : query.getOutsourceType());
        ProcessOutsourceQueryDTO safeQuery = prepareSafeQuery(query == null ? new ProcessOutsourceQueryDTO() : query);
        // 校验表头筛选与排序白名单及实时字段查看权
        PageUtil.validateHeaders(safeQuery);
        // 多查 1 条做 10,000 行上限判界，避免全表扫描内存溢出
        List<ProcessOutsourceVO> rows = super.baseMapper.queryExportList(safeQuery, ProcessEnums.MAX_EXPORT_ROWS + 1);
        if (rows == null || rows.isEmpty()) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "暂无符合条件的外发工序数据可导出", "全量导出", "0");
        }
        if (rows.size() > ProcessEnums.MAX_EXPORT_ROWS) {
            throw businessError(UserErrorCode.PARAM_ERROR, "导出数据超过 10,000 行上限，请缩小筛选范围后重试",
                    "全量导出", String.valueOf(rows.size()));
        }
        // 批量补齐加工厂分类、有序工序组与工序名称及审计人姓名
        enrichVos(rows);
        auditUsers.fillAuditNames(rows, ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, false);
        List<ProcessOutsourceExcelVO> result = new ArrayList<>(rows.size());
        for (ProcessOutsourceVO row : rows) {
            result.add(toExcelVo(row));
        }
        return result;
    }

    /**
     * 查询外发工序下拉选项列表（保留双参入口委托三参重载，兼容既有调用方）。
     *
     * <p>执行流程：步骤一 -> 直接委托三参重载并将交接点过滤置空。</p>
     *
     * @param outsourceType 可选加工类型（2/4/6）
     * @param onlyEnabled   是否仅返回启用态外发工序（为空时默认 true）
     * @return 受控下拉选项列表
     */
    @Override
    public List<SelectOptionVO> queryOptions(Integer outsourceType, Boolean onlyEnabled) {
        return queryOptions(outsourceType, onlyEnabled, null);
    }

    /**
     * 按加工类型、启用态与可选交接点集合查询外发工序下拉选项列表（按实时字段查看权裁剪文案，均无权时回退主键 ID）。
     *
     * <p>执行流程：步骤一 -> 校验可选加工类型与可选交接点集合（传交接点时核验 sendType 查看权并校验枚举 1–6） ->
     * 步骤二 -> 按独立加工类型、启用态与交接点集合执行最小投影查询（互不混用） ->
     * 步骤三 -> 分别判断编码、名称与加工类型查看权，逐项组装防泄露下拉标签并返回。</p>
     *
     * @param outsourceType  可选加工类型（2/4/6）
     * @param onlyEnabled    是否仅返回启用态外发工序（为空时默认 true）
     * @param handoverPoints 可选交接点编码列表（1–6）
     * @return 受控下拉选项列表
     */
    @Override
    public List<SelectOptionVO> queryOptions(Integer outsourceType, Boolean onlyEnabled, List<Integer> handoverPoints) {
        if (outsourceType != null) {
            requireOutsourceType(outsourceType, "查询下拉选项");
        }
        // 解析并校验可选交接点集合，传入非空交接点过滤前必须核验 sendType 字段查看权防越权反推
        List<Integer> normalizedHandoverPoints = null;
        if (handoverPoints != null && !handoverPoints.isEmpty()) {
            if (!fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, FIELD_SEND_TYPE)) {
                throw businessError(UserErrorCode.NO_PERMISSION, "无权按交接点筛选外发工序",
                        "查询下拉选项", FIELD_SEND_TYPE);
            }
            Set<Integer> validSet = new LinkedHashSet<>(handoverPoints.size());
            for (Integer point : handoverPoints) {
                if (point == null || ProcessEnums.OutsourceSendType.fromValue(point) == null) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "交接点筛选取值不合法",
                            "查询下拉选项", String.valueOf(point));
                }
                validSet.add(point);
            }
            normalizedHandoverPoints = new ArrayList<>(validSet);
        }
        boolean enabledOnly = !Boolean.FALSE.equals(onlyEnabled);
        log.info("{} - 查询下拉选项, outsourceType: {}", BIZ_NAME, outsourceType);
        // 仅投影构造下拉选项所需的最小字段集合，加工类型与交接点分别过滤不混用
        LambdaQueryWrapper<ProcessOutsourceEntity> wrapper = Wrappers.lambdaQuery(ProcessOutsourceEntity.class)
                .select(
                        ProcessOutsourceEntity::getId,
                        ProcessOutsourceEntity::getOutsourceType,
                        ProcessOutsourceEntity::getCode,
                        ProcessOutsourceEntity::getName,
                        ProcessOutsourceEntity::getStatus
                )
                .eq(outsourceType != null, ProcessOutsourceEntity::getOutsourceType, outsourceType)
                .in(normalizedHandoverPoints != null, ProcessOutsourceEntity::getSendType, normalizedHandoverPoints)
                .eq(enabledOnly, ProcessOutsourceEntity::getStatus, ProcessEnums.EnableStatus.ENABLED.getValue())
                .orderByDesc(ProcessOutsourceEntity::getCreateTime, ProcessOutsourceEntity::getId);

        List<ProcessOutsourceEntity> rows = super.list(wrapper);
        // 分别核对编码、名称与加工类型实时查看权，绝不拼接无权字段
        boolean canViewCode = fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, FIELD_CODE);
        boolean canViewName = fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, FIELD_NAME);
        boolean canViewType = outsourceType == null
                && fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, FIELD_OUTSOURCE_TYPE);
        boolean canViewStatus = !enabledOnly
                && fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, FIELD_STATUS);

        List<SelectOptionVO> options = new ArrayList<>(rows.size());
        for (ProcessOutsourceEntity row : rows) {
            String label = buildOptionLabel(row, canViewCode, canViewName, canViewType, canViewStatus);
            options.add(new SelectOptionVO(row.getId(), label));
        }
        return options;
    }

    /**
     * 只读查询专管字典 {@code partner_factory_type} 启用项，供外发工序筛选与表单选择加工厂分类。
     *
     * <p>执行流程：步骤一 -> 校验当前账号对 processOutsource.factoryTypeId 的查看权，缺权抛 NO_PERMISSION ->
     * 步骤二 -> 查询专管字典目录 partner_factory_type，不存在或停用时返回空列表 ->
     * 步骤三 -> 按排序号升序、创建时间与主键降序查询启用项并转换为 SelectOptionVO 列表返回。</p>
     *
     * @return 加工厂分类下拉选项列表
     */
    @Override
    public List<SelectOptionVO> queryFactoryTypeOptions() {
        // 必须具备外发工序加工厂分类字段查看权才允许读取专管字典选项
        if (!fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, FIELD_FACTORY_TYPE_ID)) {
            throw businessError(UserErrorCode.NO_PERMISSION, "无权查看加工厂分类选项",
                    "查询加工厂分类选项", FIELD_FACTORY_TYPE_ID);
        }
        log.info("{} - 查询加工厂分类选项, dictCode: {}", BIZ_NAME, ProcessEnums.DICT_PARTNER_FACTORY_TYPE);
        DictEntity dict = dictDao.selectByCode(ProcessEnums.DICT_PARTNER_FACTORY_TYPE);
        if (dict == null || Boolean.TRUE.equals(dict.getDisabledFlag())) {
            return List.of();
        }
        // 只读查询专管目录下全部启用中的字典项
        List<DictDataEntity> items = dictDataDao.selectList(Wrappers.lambdaQuery(DictDataEntity.class)
                .select(DictDataEntity::getId, DictDataEntity::getDataLabel)
                .eq(DictDataEntity::getDictId, dict.getId())
                .eq(DictDataEntity::getDisabledFlag, false)
                .orderByAsc(DictDataEntity::getSortOrder)
                .orderByDesc(DictDataEntity::getCreateTime, DictDataEntity::getId));
        List<SelectOptionVO> options = new ArrayList<>(items.size());
        for (DictDataEntity item : items) {
            options.add(new SelectOptionVO(item.getId(), item.getDataLabel()));
        }
        return options;
    }

    /**
     * 分页查询指定外发工序的受控变更摘要日志。
     *
     * <p>执行流程：步骤一 -> 校验主键合法性、复核会话并核验目标外发工序存在 ->
     * 步骤二 -> 构造强制绑定业务类型 405 与目标主键的安全查询对象 ->
     * 步骤三 -> 调用 DataChangeLogDao.queryByTarget 读取摘要日志，按员工姓名查看权裁剪操作人信息后返回。</p>
     *
     * @param id    外发工序主键 ID
     * @param query 分页与日志筛选条件
     * @return 受控变更摘要日志分页结果
     */
    @Override
    public PageResult<ProcessOutsourceLogVO> queryLogs(Long id, DataChangeLogQueryDTO query) {
        if (id == null || id <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "外发工序主键 ID 不合法", "查询变更日志", String.valueOf(id));
        }
        RequestUtil.verifyCurrentSession();
        // 核验目标外发工序存在，防止探测不存在或已删除主键的审计记录
        boolean exists = super.lambdaQuery()
                .select(ProcessOutsourceEntity::getId)
                .eq(ProcessOutsourceEntity::getId, id)
                .exists();
        if (!exists) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "外发工序不存在或已删除", "查询变更日志", String.valueOf(id));
        }

        // 强制绑定业务类型 405 与路径目标 ID，杜绝客户端越权篡改查询目标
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
        safeQuery.setBusinessType(DataChangeLogBusinessTypeEnum.PROCESS_OUTSOURCE_VALUE);
        safeQuery.setTargetDataId(id);

        Page<?> page = PageUtil.convert2PageQuery(safeQuery);
        List<DataChangeLogVO> rawList = dataChangeLogDao.queryByTarget(page, safeQuery);
        boolean canViewOperatorName = fieldAccess.canView(
                ProcessOutsourceLogVO.RESOURCE_SYSTEM_USER, FIELD_SYSTEM_USER_REAL_NAME);
        RequestUser currentUser = RequestUtil.getRequestUser();
        boolean includeOperatorId = canViewOperatorName
                && currentUser != null
                && Boolean.TRUE.equals(currentUser.getAdministratorFlag());

        List<ProcessOutsourceLogVO> safeList = new ArrayList<>(rawList.size());
        for (DataChangeLogVO item : rawList) {
            ProcessOutsourceLogVO vo = new ProcessOutsourceLogVO();
            vo.setId(item.getId());
            vo.setTargetDataId(item.getTargetDataId());
            vo.setBusinessType(item.getBusinessType());
            vo.setChangeAction(item.getChangeAction());
            vo.setSourceType(item.getSourceType());
            vo.setOccurTime(item.getOccurTime() != null ? item.getOccurTime() : item.getCreateTime());
            vo.setCreateTime(item.getCreateTime());
            vo.setOperation(item.getOperation());
            vo.setChangeSummary(StringUtils.isNotBlank(item.getChangeSummary())
                    ? item.getChangeSummary() : item.getOperation());
            vo.setOperatorUserId(includeOperatorId ? item.getOperatorUserId() : null);
            vo.setOperatorUserName(canViewOperatorName ? item.getOperatorUserName() : null);
            safeList.add(vo);
        }
        return PageUtil.convert2PageResult(page, safeList);
    }

    /**
     * 构造转义 LIKE 通配符后的安全查询副本并校验可选枚举筛选项。
     *
     * <p>执行流程：步骤一 -> 校验可选 outsourceType、sendType、businessType 枚举合法性 ->
     * 步骤二 -> 复制分页、排序与已转义模糊筛选条件 ->
     * 步骤三 -> 复制并转义表头过滤值后返回。</p>
     *
     * @param source 原始请求查询参数
     * @return 安全查询副本
     */
    private ProcessOutsourceQueryDTO prepareSafeQuery(ProcessOutsourceQueryDTO source) {
        if (source.getOutsourceType() != null) {
            requireOutsourceType(source.getOutsourceType(), "查询外发工序");
        }
        if (source.getSendType() != null && ProcessEnums.OutsourceSendType.fromValue(source.getSendType()) == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "交接点筛选取值不合法",
                    "查询外发工序", String.valueOf(source.getSendType()));
        }
        if (source.getBusinessType() != null
                && ProcessEnums.OutsourceBusinessType.fromValue(source.getBusinessType()) == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "业务类型筛选取值不合法",
                    "查询外发工序", String.valueOf(source.getBusinessType()));
        }
        ProcessOutsourceQueryDTO copy = new ProcessOutsourceQueryDTO();
        copy.setPageNum(source.getPageNum());
        copy.setPageSize(source.getPageSize());
        copy.setSearchCount(source.getSearchCount());
        copy.setSortItemList(source.getSortItemList());
        copy.setHeaderSort(source.getHeaderSort());
        copy.setOutsourceType(source.getOutsourceType());
        copy.setKeyword(escapeLikeTerm(source.getKeyword()));
        copy.setCode(escapeLikeTerm(source.getCode()));
        copy.setName(escapeLikeTerm(source.getName()));
        copy.setFactoryTypeId(source.getFactoryTypeId());
        copy.setSendType(source.getSendType());
        copy.setBusinessType(source.getBusinessType());
        copy.setStatus(source.getStatus());
        if (source.getHeaderFilters() != null && !source.getHeaderFilters().isEmpty()) {
            List<PageParam.HeaderFilter> escaped = new ArrayList<>(source.getHeaderFilters().size());
            for (PageParam.HeaderFilter filter : source.getHeaderFilters()) {
                if (filter == null) {
                    escaped.add(null);
                    continue;
                }
                PageParam.HeaderFilter cloned = new PageParam.HeaderFilter();
                cloned.setField(filter.getField());
                cloned.setValue(escapeLikeRaw(filter.getValue()));
                escaped.add(cloned);
            }
            copy.setHeaderFilters(escaped);
        }
        return copy;
    }

    /**
     * 按实时字段查看权与来源查询权批量补齐加工厂分类名称、有序工序组与关联工序展示信息。
     *
     * <p>执行流程：步骤一 -> 判定各关联字段本资源查看权及来源查询/码名查看权 ->
     * 步骤二 -> 收集所需主键并执行单次批量只读查询（无权限时不发无用 SQL） ->
     * 步骤三 -> 按原选择顺序逐条回填 factoryTypeName、groupNames/groupItems 与 operationNames/operationItems。</p>
     *
     * @param records 待补齐的外发工序视图列表
     */
    private void enrichVos(List<ProcessOutsourceVO> records) {
        boolean canViewFactoryType = fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, FIELD_FACTORY_TYPE_ID);
        boolean canViewGroupIds = fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, FIELD_GROUP_IDS);
        boolean hasGroupQuery = hasOperationPermission(ProcessEnums.PERM_GROUP_QUERY);
        boolean canViewGroupCode = hasGroupQuery
                && fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_GROUP, FIELD_CODE);
        boolean canViewGroupName = hasGroupQuery
                && fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_GROUP, FIELD_NAME);
        boolean canLoadGroups = canViewGroupIds && hasGroupQuery && (canViewGroupCode || canViewGroupName);

        boolean canViewOperationIds = fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, FIELD_OPERATION_IDS);
        boolean hasOperationQuery = hasOperationPermission(ProcessEnums.PERM_OPERATION_QUERY);
        boolean canViewOperationCode = hasOperationQuery
                && fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_OPERATION, FIELD_CODE);
        boolean canViewOperationName = hasOperationQuery
                && fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_OPERATION, FIELD_NAME);
        boolean canViewOperationStatus = hasOperationQuery
                && fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_OPERATION, FIELD_STATUS);
        boolean canLoadOperations = canViewOperationIds && hasOperationQuery
                && (canViewOperationCode || canViewOperationName);

        // 收集需要批量解析的加工厂分类、工序组与工序主键集合
        Set<Long> factoryTypeIds = new LinkedHashSet<>();
        Set<Long> groupIds = new LinkedHashSet<>();
        Set<Long> operationIds = new LinkedHashSet<>();
        for (ProcessOutsourceVO vo : records) {
            if (canViewFactoryType && vo.getFactoryTypeId() != null) {
                factoryTypeIds.add(vo.getFactoryTypeId());
            }
            if (canLoadGroups && vo.getGroupIds() != null) {
                groupIds.addAll(vo.getGroupIds());
            }
            if (canLoadOperations && vo.getOperationIds() != null) {
                operationIds.addAll(vo.getOperationIds());
            }
        }

        // 单次批量查询加工厂分类名称、有效工序组与有效工序基础投影
        Map<Long, String> factoryTypeMap = queryDictLabelMapByIds(factoryTypeIds);
        Map<Long, ProcessOutsourceDao.RefBasicRow> groupMap = queryGroupMapByIds(groupIds);
        Map<Long, ProcessOutsourceDao.RefBasicRow> operationMap = queryOperationMapByIds(operationIds);

        // 逐条按原始选择顺序回填关联展示项，无来源查询权时置空关联展示列防止越权泄露
        for (ProcessOutsourceVO vo : records) {
            if (canViewFactoryType && vo.getFactoryTypeId() != null) {
                vo.setFactoryTypeName(factoryTypeMap.get(vo.getFactoryTypeId()));
            }
            if (!canViewGroupIds || !hasGroupQuery) {
                vo.setGroupIds(null);
                vo.setGroupNames(null);
                vo.setGroupItems(null);
            } else {
                List<Long> orderedGroupIds = normalizeIdList(vo.getGroupIds());
                vo.setGroupIds(orderedGroupIds);
                fillGroupDisplays(vo, orderedGroupIds, groupMap, canViewGroupCode, canViewGroupName);
            }
            if (!canViewOperationIds || !hasOperationQuery) {
                vo.setOperationIds(null);
                vo.setOperationNames(null);
                vo.setOperationItems(null);
            } else {
                List<Long> orderedOpIds = normalizeIdList(vo.getOperationIds());
                vo.setOperationIds(orderedOpIds);
                fillOperationDisplays(vo, orderedOpIds, operationMap,
                        canViewOperationCode, canViewOperationName, canViewOperationStatus);
            }
        }
    }

    /**
     * 按原选择顺序组装单条外发工序的关联工序组名称与轻量明细列表。
     *
     * <p>执行流程：步骤一 -> 逐个从只读投影映射读取工序组 ->
     * 步骤二 -> 按编码/名称各自查看权写入 RelatedItemVO 与 groupNames 并回填。</p>
     *
     * @param vo           目标外发工序视图
     * @param orderedIds   有序关联工序组 ID 列表
     * @param groupMap     工序组基础投影映射
     * @param canViewCode  是否可查看工序组编码
     * @param canViewName  是否可查看工序组名称
     */
    private void fillGroupDisplays(ProcessOutsourceVO vo,
                                   List<Long> orderedIds,
                                   Map<Long, ProcessOutsourceDao.RefBasicRow> groupMap,
                                   boolean canViewCode,
                                   boolean canViewName) {
        List<String> names = canViewName ? new ArrayList<>(orderedIds.size()) : null;
        List<ProcessOutsourceVO.RelatedItemVO> items = new ArrayList<>(orderedIds.size());
        for (Long groupId : orderedIds) {
            ProcessOutsourceDao.RefBasicRow row = groupMap.get(groupId);
            if (row == null) {
                continue;
            }
            if (names != null && row.getName() != null) {
                names.add(row.getName());
            }
            ProcessOutsourceVO.RelatedItemVO item = new ProcessOutsourceVO.RelatedItemVO();
            item.setId(row.getId());
            item.setCode(canViewCode ? row.getCode() : null);
            item.setName(canViewName ? row.getName() : null);
            items.add(item);
        }
        vo.setGroupNames(names);
        vo.setGroupItems(items);
    }

    /**
     * 按原选择顺序组装单条外发工序的关联工序名称与轻量明细列表（停用项标注已停用）。
     *
     * <p>执行流程：步骤一 -> 逐个从只读投影映射读取工序 ->
     * 步骤二 -> 按码/名/状态查看权写入 RelatedItemVO，并在名称列表中为历史停用工序追加停用后缀。</p>
     *
     * @param vo            目标外发工序视图
     * @param orderedIds    有序关联工序 ID 列表
     * @param operationMap  工序基础投影映射
     * @param canViewCode   是否可查看工序编码
     * @param canViewName   是否可查看工序名称
     * @param canViewStatus 是否可查看工序启停状态
     */
    private void fillOperationDisplays(ProcessOutsourceVO vo,
                                       List<Long> orderedIds,
                                       Map<Long, ProcessOutsourceDao.RefBasicRow> operationMap,
                                       boolean canViewCode,
                                       boolean canViewName,
                                       boolean canViewStatus) {
        List<String> names = canViewName ? new ArrayList<>(orderedIds.size()) : null;
        List<ProcessOutsourceVO.RelatedItemVO> items = new ArrayList<>(orderedIds.size());
        for (Long operationId : orderedIds) {
            ProcessOutsourceDao.RefBasicRow row = operationMap.get(operationId);
            if (row == null) {
                continue;
            }
            boolean disabled = Objects.equals(row.getStatus(), ProcessEnums.EnableStatus.DISABLED.getValue());
            if (names != null && row.getName() != null) {
                names.add(disabled ? row.getName() + DISABLED_SUFFIX : row.getName());
            }
            ProcessOutsourceVO.RelatedItemVO item = new ProcessOutsourceVO.RelatedItemVO();
            item.setId(row.getId());
            item.setCode(canViewCode ? row.getCode() : null);
            item.setName(canViewName ? row.getName() : null);
            item.setStatus(canViewStatus ? row.getStatus() : null);
            items.add(item);
        }
        vo.setOperationNames(names);
        vo.setOperationItems(items);
    }

    /**
     * 将持久化实体映射为基础展示视图对象。
     *
     * <p>执行流程：步骤一 -> 逐字段复制基础属性与审计元数据至新的 ProcessOutsourceVO 并返回。</p>
     *
     * @param entity 外发工序实体
     * @return 基础视图对象
     */
    private ProcessOutsourceVO toVo(ProcessOutsourceEntity entity) {
        ProcessOutsourceVO vo = new ProcessOutsourceVO();
        vo.setId(entity.getId());
        vo.setVersion(entity.getVersion());
        vo.setOutsourceType(entity.getOutsourceType());
        vo.setCode(entity.getCode());
        vo.setAutoCode(entity.getAutoCode());
        vo.setName(entity.getName());
        vo.setFactoryTypeId(entity.getFactoryTypeId());
        vo.setSendType(entity.getSendType());
        vo.setPrice(entity.getPrice());
        vo.setBusinessType(entity.getBusinessType());
        vo.setSpecialProcessType(entity.getSpecialProcessType());
        vo.setGroupIds(normalizeIdList(entity.getGroupIds()));
        vo.setOperationIds(normalizeIdList(entity.getOperationIds()));
        vo.setStatus(entity.getStatus());
        vo.setIsOutsourceCut(entity.getIsOutsourceCut());
        vo.setIsWholeSew(entity.getIsWholeSew());
        vo.setIsWholeOutsource(entity.getIsWholeOutsource());
        vo.setBackBySecondCard(entity.getBackBySecondCard());
        vo.setIsOutsourcingIn(entity.getIsOutsourcingIn());
        vo.setIsScanInFilter(entity.getIsScanInFilter());
        vo.setDefaultQuote(entity.getDefaultQuote());
        vo.setDefaultItemQuote(entity.getDefaultItemQuote());
        vo.setDefaultOrderQuote(entity.getDefaultOrderQuote());
        vo.setRemark(entity.getRemark());
        vo.setCreateBy(entity.getCreateBy());
        vo.setCreateTime(entity.getCreateTime());
        vo.setUpdateBy(entity.getUpdateBy());
        vo.setUpdateTime(entity.getUpdateTime());
        return vo;
    }

    /**
     * 将外发工序展示视图转换为服务端文字化后的受控导出行模型。
     *
     * <p>执行流程：步骤一 -> 将枚举、布尔开关、数值、关联名称集合与日期转换为可读中文文本写入 ProcessOutsourceExcelVO 返回。</p>
     *
     * @param vo 外发工序视图对象
     * @return 导出视图行对象
     */
    private ProcessOutsourceExcelVO toExcelVo(ProcessOutsourceVO vo) {
        ProcessOutsourceExcelVO excel = new ProcessOutsourceExcelVO();
        excel.setOutsourceType(ProcessEnums.OutsourceType.describe(vo.getOutsourceType()));
        excel.setCode(vo.getCode());
        excel.setName(vo.getName());
        excel.setFactoryTypeName(vo.getFactoryTypeName());
        excel.setSendType(ProcessEnums.OutsourceSendType.describe(vo.getSendType()));
        excel.setPrice(formatDecimal(vo.getPrice()));
        excel.setBusinessType(ProcessEnums.OutsourceBusinessType.describe(vo.getBusinessType()));
        excel.setSpecialProcessType(ProcessEnums.SpecialProcessType.describe(vo.getSpecialProcessType()));
        excel.setGroupNames(joinTexts(vo.getGroupNames()));
        excel.setOperationNames(joinTexts(vo.getOperationNames()));
        excel.setStatus(ProcessEnums.EnableStatus.describe(vo.getStatus()));
        excel.setIsOutsourceCut(formatYesNo(vo.getIsOutsourceCut()));
        excel.setIsWholeSew(formatYesNo(vo.getIsWholeSew()));
        excel.setIsWholeOutsource(formatYesNo(vo.getIsWholeOutsource()));
        excel.setBackBySecondCard(formatYesNo(vo.getBackBySecondCard()));
        excel.setIsOutsourcingIn(formatYesNo(vo.getIsOutsourcingIn()));
        excel.setIsScanInFilter(formatYesNo(vo.getIsScanInFilter()));
        excel.setDefaultQuote(formatYesNo(vo.getDefaultQuote()));
        excel.setDefaultItemQuote(formatYesNo(vo.getDefaultItemQuote()));
        excel.setDefaultOrderQuote(formatYesNo(vo.getDefaultOrderQuote()));
        excel.setRemark(vo.getRemark());
        excel.setCreateByName(vo.getCreateByName());
        excel.setCreateTime(formatDateTime(vo.getCreateTime()));
        excel.setUpdateByName(vo.getUpdateByName());
        excel.setUpdateTime(formatDateTime(vo.getUpdateTime()));
        return excel;
    }

    /**
     * 校验并解析外发工序加工类型枚举（仅允许 2/4/6）。
     *
     * <p>执行流程：步骤一 -> 调用 OutsourceType.fromValue 解析 -> 步骤二 -> 未命中抛出 PARAM_ERROR。</p>
     *
     * @param value  加工类型编码
     * @param action 操作名称
     * @return 合法加工类型枚举
     */
    private ProcessEnums.OutsourceType requireOutsourceType(Integer value, String action) {
        ProcessEnums.OutsourceType type = ProcessEnums.OutsourceType.fromValue(value);
        if (type == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "加工类型不合法，仅支持裁片加工、外发加工、面料加工",
                    action, String.valueOf(value));
        }
        return type;
    }

    /**
     * 按加工类型解析并校验新建时的交接点取值。
     *
     * <p>执行流程：步骤一 -> 面料加工固定为 6，若显式提交非 6 值则拒绝 ->
     * 步骤二 -> 裁片加工留空默认 2，非空时校验属于 1–6 ->
     * 步骤三 -> 外发加工先校验 sendType 修改权，再校验非空且属于 1–6。</p>
     *
     * @param outsourceType 加工类型枚举
     * @param rawSendType   客户端提交的交接点编码
     * @return 最终持久化交接点编码
     */
    private Integer resolveCreateSendType(ProcessEnums.OutsourceType outsourceType, Integer rawSendType) {
        if (outsourceType == ProcessEnums.OutsourceType.FABRIC) {
            if (rawSendType != null
                    && !Objects.equals(rawSendType, ProcessEnums.OutsourceSendType.FABRIC.getValue())) {
                throw businessError(UserErrorCode.PARAM_ERROR, "面料加工的交接点固定为面料加工，不可设置为其他值",
                        "新建外发工序", String.valueOf(rawSendType));
            }
            return ProcessEnums.OutsourceSendType.FABRIC.getValue();
        }
        if (outsourceType == ProcessEnums.OutsourceType.CUT_PIECE) {
            if (rawSendType == null) {
                return ProcessEnums.OutsourceSendType.CUT_PIECE.getValue();
            }
            if (ProcessEnums.OutsourceSendType.fromValue(rawSendType) == null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "交接点取值不合法",
                        "新建外发工序", String.valueOf(rawSendType));
            }
            return rawSendType;
        }
        // 新建外发加工时交接点必填，必须同时具备 sendType 字段修改权（缺权直接返回 30005）
        fieldAccess.requireEdit(ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, FIELD_SEND_TYPE);
        if (rawSendType == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "外发加工的交接点不能为空", "新建外发工序", "null");
        }
        if (ProcessEnums.OutsourceSendType.fromValue(rawSendType) == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "交接点取值不合法",
                    "新建外发工序", String.valueOf(rawSendType));
        }
        return rawSendType;
    }

    /**
     * 按加工类型校验编辑时的交接点取值。
     *
     * <p>执行流程：步骤一 -> 校验非空且属于 1–6 ->
     * 步骤二 -> 面料加工固定必须为 6，否则拒绝。</p>
     *
     * @param outsourceType 加工类型枚举
     * @param nextSendType  合并后的交接点编码
     * @param outsourceId   外发工序主键 ID
     * @return 校验通过的交接点编码
     */
    private Integer resolveUpdateSendType(ProcessEnums.OutsourceType outsourceType,
                                          Integer nextSendType,
                                          Long outsourceId) {
        if (nextSendType == null || ProcessEnums.OutsourceSendType.fromValue(nextSendType) == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "交接点不能为空且必须为有效枚举值",
                    "修改外发工序", String.valueOf(outsourceId));
        }
        if (outsourceType == ProcessEnums.OutsourceType.FABRIC
                && !Objects.equals(nextSendType, ProcessEnums.OutsourceSendType.FABRIC.getValue())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "面料加工的交接点固定为面料加工，不可修改",
                    "修改外发工序", String.valueOf(outsourceId));
        }
        return nextSendType;
    }

    /**
     * 校验可选业务类型取值合法性（1–6）。
     *
     * <p>执行流程：步骤一 -> 为空直接返回 null -> 步骤二 -> 核验属于 OutsourceBusinessType 枚举。</p>
     *
     * @param value  业务类型编码
     * @param action 操作名称
     * @return 合法业务类型编码或 {@code null}
     */
    private Integer validateOptionalBusinessType(Integer value, String action) {
        if (value == null) {
            return null;
        }
        if (ProcessEnums.OutsourceBusinessType.fromValue(value) == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "业务类型取值不合法", action, String.valueOf(value));
        }
        return value;
    }

    /**
     * 校验新建时的特殊工艺类型联动（仅业务类型为 4 时允许非空）。
     *
     * <p>执行流程：步骤一 -> 为空直接返回 null ->
     * 步骤二 -> 业务类型非 4 时拒绝提交非空值；业务类型为 4 时校验属于 SpecialProcessType（1–4）。</p>
     *
     * @param businessType       规范化后的业务类型编码
     * @param specialProcessType 客户端提交的特殊工艺类型编码
     * @return 合法特殊工艺类型编码或 {@code null}
     */
    private Integer resolveCreateSpecialProcessType(Integer businessType, Integer specialProcessType) {
        if (specialProcessType == null) {
            return null;
        }
        if (!Objects.equals(businessType, ProcessEnums.OutsourceBusinessType.SPECIAL_PROCESS.getValue())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "仅业务类型为特殊工艺时允许设置特殊工艺类型",
                    "新建外发工序", String.valueOf(specialProcessType));
        }
        if (ProcessEnums.SpecialProcessType.fromValue(specialProcessType) == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "特殊工艺类型取值不合法",
                    "新建外发工序", String.valueOf(specialProcessType));
        }
        return specialProcessType;
    }

    /**
     * 校验编辑时的特殊工艺类型联动（非 4 时拒绝显式提交非空值，并自动清空历史原值）。
     *
     * <p>执行流程：步骤一 -> 业务类型非 4 时：若本次显式提交了非空特殊工艺则拒绝，否则自动返回 null 清空 ->
     * 步骤二 -> 业务类型为 4 且非空时校验属于 1–4 枚举。</p>
     *
     * @param nextBusinessType    目标业务类型编码
     * @param mergedSpecialType   合并后的特殊工艺类型编码
     * @param specialSubmitted    客户端本次是否显式提交了 specialProcessType
     * @param outsourceId         外发工序主键 ID
     * @return 最终持久化特殊工艺类型编码或 {@code null}
     */
    private Integer resolveUpdateSpecialProcessType(Integer nextBusinessType,
                                                    Integer mergedSpecialType,
                                                    boolean specialSubmitted,
                                                    Long outsourceId) {
        if (!Objects.equals(nextBusinessType, ProcessEnums.OutsourceBusinessType.SPECIAL_PROCESS.getValue())) {
            if (specialSubmitted && mergedSpecialType != null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "仅业务类型为特殊工艺时允许设置特殊工艺类型",
                        "修改外发工序", String.valueOf(outsourceId));
            }
            return null;
        }
        if (mergedSpecialType != null && ProcessEnums.SpecialProcessType.fromValue(mergedSpecialType) == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "特殊工艺类型取值不合法",
                    "修改外发工序", String.valueOf(outsourceId));
        }
        return mergedSpecialType;
    }

    /**
     * 校验是否外厂裁剪取值边界（仅外发加工类型允许置 1）。
     *
     * <p>执行流程：步骤一 -> 缺省归一为 0 ->
     * 步骤二 -> 取值为 1 但加工类型非外发加工时拒绝，否则返回归一值。</p>
     *
     * @param outsourceType  加工类型枚举
     * @param rawFlag        输入开关取值
     * @param action         操作名称
     * @return 合法的 0/1 开关取值
     */
    private int resolveOutsourceCutFlag(ProcessEnums.OutsourceType outsourceType, Integer rawFlag, String action) {
        int flag = defaultFlag(rawFlag, ProcessEnums.FLAG_NO);
        if (flag == ProcessEnums.FLAG_YES && outsourceType != ProcessEnums.OutsourceType.OUTSOURCE) {
            throw businessError(UserErrorCode.PARAM_ERROR, "仅外发加工允许开启是否外厂裁剪",
                    action, String.valueOf(outsourceType.getValue()));
        }
        return flag;
    }

    /**
     * 校验新建外发工序提交的关联工序组 ID 列表（按选择顺序去重并校验均存在未删除）。
     *
     * <p>执行流程：步骤一 -> 空列表直接返回空集合 ->
     * 步骤二 -> 核验具备 process:group:query 权限，去重保序后查库确认全部有效。</p>
     *
     * @param rawGroupIds 客户端提交的工序组 ID 列表
     * @return 去重保序的有效工序组 ID 列表
     */
    private List<Long> validateCreateGroupIds(List<Long> rawGroupIds) {
        List<Long> ordered = deduplicateIds(rawGroupIds);
        if (ordered.isEmpty()) {
            return List.of();
        }
        requireOperationPermission(ProcessEnums.PERM_GROUP_QUERY, "缺少工序组查询权限，无法关联工序组",
                "新建外发工序", FIELD_GROUP_IDS);
        assertAllGroupsExist(ordered, "新建外发工序");
        return ordered;
    }

    /**
     * 校验新建外发工序提交的关联工序 ID 列表（按选择顺序去重并校验均存在未删除且为启用态）。
     *
     * <p>执行流程：步骤一 -> 空列表直接返回空集合 ->
     * 步骤二 -> 核验具备 process:operation:query 权限，去重保序后查库确认全部有效且启用。</p>
     *
     * @param rawOperationIds 客户端提交的工序 ID 列表
     * @return 去重保序的有效启用工序 ID 列表
     */
    private List<Long> validateCreateOperationIds(List<Long> rawOperationIds) {
        List<Long> ordered = deduplicateIds(rawOperationIds);
        if (ordered.isEmpty()) {
            return List.of();
        }
        requireOperationPermission(ProcessEnums.PERM_OPERATION_QUERY, "缺少工序档案查询权限，无法关联工序",
                "新建外发工序", FIELD_OPERATION_IDS);
        assertOperationsValid(ordered, Collections.emptySet(), "新建外发工序");
        return ordered;
    }

    /**
     * 解析并校验编辑态关联工序组 ID 列表（省略保留原值，显式提交校验查询权及新增项存在性）。
     *
     * <p>执行流程：步骤一 -> 未提交时直接返回数据库原值 ->
     * 步骤二 -> 显式提交时校验 process:group:query 权限并按选择顺序去重 ->
     * 步骤三 -> 对新增的工序组 ID 查库确认存在未删除，返回目标列表。</p>
     *
     * @param input          原始更新请求体
     * @param beforeGroupIds 数据库原有序工序组 ID 列表
     * @param mergedGroupIds 合并后的工序组 ID 列表
     * @return 最终持久化有序工序组 ID 列表
     */
    private List<Long> resolveUpdateGroupIds(ProcessOutsourceUpdateDTO input,
                                             List<Long> beforeGroupIds,
                                             List<Long> mergedGroupIds) {
        if (!isPropertySubmitted(input, FIELD_GROUP_IDS)) {
            return beforeGroupIds;
        }
        requireOperationPermission(ProcessEnums.PERM_GROUP_QUERY, "缺少工序组查询权限，无法修改关联工序组",
                "修改外发工序", String.valueOf(input.getId()));
        List<Long> ordered = deduplicateIds(mergedGroupIds);
        if (ordered.isEmpty()) {
            return List.of();
        }
        Set<Long> existingSet = new HashSet<>(beforeGroupIds);
        List<Long> addedIds = new ArrayList<>();
        for (Long groupId : ordered) {
            if (!existingSet.contains(groupId)) {
                addedIds.add(groupId);
            }
        }
        if (!addedIds.isEmpty()) {
            assertAllGroupsExist(addedIds, "修改外发工序");
        }
        return ordered;
    }

    /**
     * 解析并校验编辑态关联工序 ID 列表（省略保留原值含历史停用项，显式提交仅对新增项要求启用态）。
     *
     * <p>执行流程：步骤一 -> 未提交时直接返回数据库原值（保留全部历史已停用关联） ->
     * 步骤二 -> 显式提交时校验 process:operation:query 权限并按选择顺序去重 ->
     * 步骤三 -> 校验新增工序均存在且为启用态，保留的旧工序允许停用态。</p>
     *
     * @param input              原始更新请求体
     * @param beforeOperationIds 数据库原有序工序 ID 列表
     * @param mergedOperationIds 合并后的工序 ID 列表
     * @return 最终持久化有序工序 ID 列表
     */
    private List<Long> resolveUpdateOperationIds(ProcessOutsourceUpdateDTO input,
                                                 List<Long> beforeOperationIds,
                                                 List<Long> mergedOperationIds) {
        if (!isPropertySubmitted(input, FIELD_OPERATION_IDS)) {
            return beforeOperationIds;
        }
        requireOperationPermission(ProcessEnums.PERM_OPERATION_QUERY, "缺少工序档案查询权限，无法修改关联工序",
                "修改外发工序", String.valueOf(input.getId()));
        List<Long> ordered = deduplicateIds(mergedOperationIds);
        if (ordered.isEmpty()) {
            return List.of();
        }
        Set<Long> retainedLegacySet = new HashSet<>(beforeOperationIds);
        assertOperationsValid(ordered, retainedLegacySet, "修改外发工序");
        return ordered;
    }

    /**
     * 核验指定工序组 ID 集合全部为未删除的有效工序组。
     *
     * <p>执行流程：步骤一 -> 批量查询 process_group 基础投影 ->
     * 步骤二 -> 数量不一致时抛出 PARAM_ERROR 明确告知存在无效工序组。</p>
     *
     * @param groupIds 待核验去重工序组 ID 列表
     * @param action   操作名称
     */
    private void assertAllGroupsExist(List<Long> groupIds, String action) {
        List<ProcessOutsourceDao.RefBasicRow> found = super.baseMapper.selectGroupsByIds(groupIds);
        Set<Long> foundIds = new HashSet<>();
        if (found != null) {
            for (ProcessOutsourceDao.RefBasicRow row : found) {
                foundIds.add(row.getId());
            }
        }
        for (Long groupId : groupIds) {
            if (!foundIds.contains(groupId)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "所选关联工序组不存在或已删除",
                        action, String.valueOf(groupId));
            }
        }
    }

    /**
     * 核验关联工序有效性：新增项必须存在且为启用态，原已关联的保留项允许处于停用态。
     *
     * <p>执行流程：步骤一 -> 批量查询 process_operation 基础投影建立主键映射 ->
     * 步骤二 -> 逐项检查存在性；对不在历史保留集合中的新增项额外检查 status == 1。</p>
     *
     * @param operationIds      待核验有序去重工序 ID 列表
     * @param retainedLegacyIds 原记录已关联的历史工序 ID 集合（允许保留停用态）
     * @param action            操作名称
     */
    private void assertOperationsValid(List<Long> operationIds, Set<Long> retainedLegacyIds, String action) {
        Map<Long, ProcessOutsourceDao.RefBasicRow> foundMap = queryOperationMapByIds(operationIds);
        for (Long opId : operationIds) {
            ProcessOutsourceDao.RefBasicRow row = foundMap.get(opId);
            if (row == null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "所选关联工序不存在或已删除",
                        action, String.valueOf(opId));
            }
            boolean isAdded = !retainedLegacyIds.contains(opId);
            if (isAdded && !Objects.equals(row.getStatus(), ProcessEnums.EnableStatus.ENABLED.getValue())) {
                throw businessError(UserErrorCode.PARAM_ERROR,
                        "关联工序【" + row.getName() + "】已停用，不可新选关联",
                        action, String.valueOf(opId));
            }
        }
    }

    /**
     * 锁定单条未删除外发工序并校验期望乐观锁版本号。
     *
     * <p>执行流程：步骤一 -> 调用 selectForUpdate 加排他行锁 ->
     * 步骤二 -> 不存在抛 DATA_NOT_EXIST，版本号不匹配抛 AUTHORIZATION_CONFLICT。</p>
     *
     * @param id              外发工序主键 ID
     * @param expectedVersion 期望旧版本号
     * @param action          操作名称
     * @return 已锁定且版本一致的外发工序实体
     */
    private ProcessOutsourceEntity lockAndCheckVersion(Long id, Integer expectedVersion, String action) {
        ProcessOutsourceEntity locked = super.baseMapper.selectForUpdate(id);
        if (locked == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "外发工序不存在或已删除", action, String.valueOf(id));
        }
        if (!Objects.equals(expectedVersion, locked.getVersion())) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "外发工序已变更，请刷新后重试",
                    action, String.valueOf(id));
        }
        return locked;
    }

    /**
     * 校验同一加工类型下未删除记录中编码唯一（兼容不同加工类型共存 001 及非数字编码）。
     *
     * <p>执行流程：步骤一 -> 查询同 outsourceType、同 code 且排除自身的未删除记录计数 ->
     * 步骤二 -> 计数大于 0 时抛出 ALREADY_EXIST。</p>
     *
     * @param outsourceType 加工类型编码
     * @param code          规范化编码
     * @param excludeId     编辑时排除自身主键，新增传 {@code null}
     * @param action        操作名称
     */
    private void rejectIfDuplicateCode(Integer outsourceType, String code, Long excludeId, String action) {
        Long count = super.lambdaQuery()
                .eq(ProcessOutsourceEntity::getOutsourceType, outsourceType)
                .eq(ProcessOutsourceEntity::getCode, code)
                .ne(excludeId != null, ProcessOutsourceEntity::getId, excludeId)
                .count();
        if (count != null && count > 0) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "同加工类型下外发工序编码已存在", action, code);
        }
    }

    /**
     * 由已锁定实体构造数据库原值更新 DTO，供 {@link FieldAccess#merge} 使用。
     *
     * <p>执行流程：步骤一 -> 将全部受控字段原值复制到新的 ProcessOutsourceUpdateDTO 返回。</p>
     *
     * @param entity 已锁定的最新外发工序实体
     * @return 原值更新 DTO
     */
    private ProcessOutsourceUpdateDTO buildOriginalUpdateDto(ProcessOutsourceEntity entity) {
        ProcessOutsourceUpdateDTO dto = new ProcessOutsourceUpdateDTO();
        dto.setId(entity.getId());
        dto.setVersion(entity.getVersion());
        dto.setOutsourceType(entity.getOutsourceType());
        dto.setCode(entity.getCode());
        dto.setName(entity.getName());
        dto.setFactoryTypeId(entity.getFactoryTypeId());
        dto.setSendType(entity.getSendType());
        dto.setPrice(entity.getPrice());
        dto.setBusinessType(entity.getBusinessType());
        dto.setSpecialProcessType(entity.getSpecialProcessType());
        dto.setGroupIds(new ArrayList<>(normalizeIdList(entity.getGroupIds())));
        dto.setOperationIds(new ArrayList<>(normalizeIdList(entity.getOperationIds())));
        dto.setStatus(entity.getStatus());
        dto.setIsOutsourceCut(entity.getIsOutsourceCut());
        dto.setIsWholeSew(entity.getIsWholeSew());
        dto.setIsWholeOutsource(entity.getIsWholeOutsource());
        dto.setBackBySecondCard(entity.getBackBySecondCard());
        dto.setIsOutsourcingIn(entity.getIsOutsourcingIn());
        dto.setIsScanInFilter(entity.getIsScanInFilter());
        dto.setDefaultQuote(entity.getDefaultQuote());
        dto.setDefaultItemQuote(entity.getDefaultItemQuote());
        dto.setDefaultOrderQuote(entity.getDefaultOrderQuote());
        dto.setRemark(entity.getRemark());
        return dto;
    }

    /**
     * 读取实体上对应白名单开关字段的当前取值。
     *
     * <p>执行流程：步骤一 -> 按开关字段枚举分支返回实体当前对应 0/1 属性值。</p>
     *
     * @param entity      已锁定的外发工序实体
     * @param switchField 白名单开关字段枚举
     * @return 当前 0/1 取值
     */
    private Integer readSwitchValue(ProcessOutsourceEntity entity, ProcessEnums.OutsourceSwitchField switchField) {
        return switch (switchField) {
            case STATUS -> entity.getStatus();
            case IS_WHOLE_SEW -> entity.getIsWholeSew();
            case IS_SCAN_IN_FILTER -> entity.getIsScanInFilter();
            case IS_OUTSOURCE_CUT -> entity.getIsOutsourceCut();
        };
    }

    /**
     * 向补丁实体写入白名单开关字段的新取值。
     *
     * <p>执行流程：步骤一 -> 按开关字段枚举分支设置补丁实体对应的单个属性。</p>
     *
     * @param patch       待更新补丁实体
     * @param switchField 白名单开关字段枚举
     * @param value       目标 0/1 取值
     */
    private void applySwitchValue(ProcessOutsourceEntity patch,
                                  ProcessEnums.OutsourceSwitchField switchField,
                                  Integer value) {
        switch (switchField) {
            case STATUS -> patch.setStatus(value);
            case IS_WHOLE_SEW -> patch.setIsWholeSew(value);
            case IS_SCAN_IN_FILTER -> patch.setIsScanInFilter(value);
            case IS_OUTSOURCE_CUT -> patch.setIsOutsourceCut(value);
        }
    }

    /**
     * 按实时字段查看权构造下拉选项防泄露展示文案。
     *
     * <p>执行流程：步骤一 -> 分别按 code 与 name 查看权拼装主文案；均无查看权时直接回退主键 ID ->
     * 步骤二 -> 跨类型查询且有加工类型查看权时前置类型标签，含停用项且有状态权时追加停用标注。</p>
     *
     * @param row           外发工序精简实体
     * @param canViewCode   是否可查看编码
     * @param canViewName   是否可查看名称
     * @param canViewType   是否拼接加工类型标签
     * @param canViewStatus 是否拼接停用标注
     * @return 防泄露展示文案
     */
    private String buildOptionLabel(ProcessOutsourceEntity row,
                                    boolean canViewCode,
                                    boolean canViewName,
                                    boolean canViewType,
                                    boolean canViewStatus) {
        String codePart = canViewCode ? StringUtils.trimToNull(row.getCode()) : null;
        String namePart = canViewName ? StringUtils.trimToNull(row.getName()) : null;
        if (codePart == null && namePart == null) {
            // 编码与名称均无查看权时按平台契约回退主键 ID，绝不泄露受限文本
            return String.valueOf(row.getId());
        }
        String baseLabel;
        if (codePart != null && namePart != null) {
            baseLabel = codePart + " - " + namePart;
        } else {
            baseLabel = codePart != null ? codePart : namePart;
        }
        if (canViewType) {
            String typeDesc = ProcessEnums.OutsourceType.describe(row.getOutsourceType());
            if (StringUtils.isNotBlank(typeDesc)) {
                baseLabel = "[" + typeDesc + "] " + baseLabel;
            }
        }
        if (canViewStatus && Objects.equals(row.getStatus(), ProcessEnums.EnableStatus.DISABLED.getValue())) {
            baseLabel = baseLabel + DISABLED_SUFFIX;
        }
        return baseLabel;
    }

    /**
     * 批量按字典项主键集合查询显示名称映射。
     *
     * <p>执行流程：步骤一 -> 空集合直接返回空映射 -> 步骤二 -> 单次 IN 查询 dict_data 并构建主键到名称映射。</p>
     *
     * @param dictDataIds 字典项主键集合
     * @return 主键到显示名称映射
     */
    private Map<Long, String> queryDictLabelMapByIds(Collection<Long> dictDataIds) {
        if (dictDataIds == null || dictDataIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<DictDataEntity> rows = dictDataDao.selectList(Wrappers.lambdaQuery(DictDataEntity.class)
                .select(DictDataEntity::getId, DictDataEntity::getDataLabel)
                .in(DictDataEntity::getId, dictDataIds));
        Map<Long, String> map = new HashMap<>(rows.size());
        for (DictDataEntity row : rows) {
            map.put(row.getId(), row.getDataLabel());
        }
        return map;
    }

    /**
     * 批量按主键查询未删除工序组只读基础投影映射。
     *
     * <p>执行流程：步骤一 -> 空集合直接返回空映射 -> 步骤二 -> 调用 DAO 投影查询并构建主键映射。</p>
     *
     * @param groupIds 工序组主键集合
     * @return 主键到工序组基础投影映射
     */
    private Map<Long, ProcessOutsourceDao.RefBasicRow> queryGroupMapByIds(Collection<Long> groupIds) {
        if (groupIds == null || groupIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<ProcessOutsourceDao.RefBasicRow> rows = super.baseMapper.selectGroupsByIds(groupIds);
        if (rows == null || rows.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, ProcessOutsourceDao.RefBasicRow> map = new HashMap<>(rows.size());
        for (ProcessOutsourceDao.RefBasicRow row : rows) {
            map.put(row.getId(), row);
        }
        return map;
    }

    /**
     * 批量按主键查询未删除工序只读基础投影映射。
     *
     * <p>执行流程：步骤一 -> 空集合直接返回空映射 -> 步骤二 -> 调用 DAO 投影查询并构建主键映射。</p>
     *
     * @param operationIds 工序主键集合
     * @return 主键到工序基础投影映射
     */
    private Map<Long, ProcessOutsourceDao.RefBasicRow> queryOperationMapByIds(Collection<Long> operationIds) {
        if (operationIds == null || operationIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<ProcessOutsourceDao.RefBasicRow> rows = super.baseMapper.selectOperationsByIds(operationIds);
        if (rows == null || rows.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, ProcessOutsourceDao.RefBasicRow> map = new HashMap<>(rows.size());
        for (ProcessOutsourceDao.RefBasicRow row : rows) {
            map.put(row.getId(), row);
        }
        return map;
    }

    /**
     * 注册事务提交后投递外发工序逻辑删除数据变更审计事件（业务类型 405）。
     *
     * <p>执行流程：步骤一 -> 获取当前请求审计上下文，缺失时由当前登录用户兜底构造 ->
     * 步骤二 -> 构造 DELETE 审计事件命令 ->
     * 步骤三 -> 活跃事务内注册 afterCommit 回调，无活跃事务时立即发布。</p>
     *
     * @param outsourceId 已删除外发工序主键 ID
     * @param name        已删除外发工序名称（仅用于安全操作摘要，不泄露受限明细）
     */
    private void publishDeleteAuditAfterCommit(Long outsourceId, String name) {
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
        String operation = "删除外发工序";
        String summary = StringUtils.isNotBlank(name) ? operation + "：" + name : operation;
        DataChangeAuditEventCommand event = new DataChangeAuditEventCommand(
                context,
                outsourceId,
                DataChangeLogBusinessTypeEnum.PROCESS_OUTSOURCE_VALUE,
                DataChangeLogActionEnum.DELETE.getValue(),
                AuditChangeSourceTypeEnum.HUMAN.getValue(),
                null,
                operation,
                null,
                null,
                null,
                null,
                summary,
                List.of()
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

    /**
     * 比较单个普通字段是否变化，变化时写入补丁实体或显式置空条件。
     *
     * <p>执行流程：步骤一 -> 新旧值相等直接返回 false ->
     * 步骤二 -> 新值非空调用 setter 写入补丁实体，新值为空在 wrapper 上显式 set NULL，返回 true。</p>
     *
     * @param before  原值
     * @param after   目标值
     * @param getter  字段 Lambda 引用
     * @param setter  补丁实体写入器
     * @param wrapper 显式置空更新条件器
     * @param <T>     字段类型
     * @return 字段实际变化返回 {@code true}
     */
    private <T> boolean applyDiff(T before,
                                  T after,
                                  SFunction<ProcessOutsourceEntity, T> getter,
                                  Consumer<T> setter,
                                  LambdaUpdateWrapper<ProcessOutsourceEntity> wrapper) {
        if (Objects.equals(before, after)) {
            return false;
        }
        if (after == null) {
            wrapper.set(getter, null);
        } else {
            setter.accept(after);
        }
        return true;
    }

    /**
     * 按数值语义比较 BigDecimal 字段是否变化，变化时写入补丁实体或显式置空。
     *
     * <p>执行流程：步骤一 -> 按数值语义相等直接返回 false ->
     * 步骤二 -> 新值非空调用 setter，新值为空显式 set NULL，返回 true。</p>
     *
     * @param before  原数值
     * @param after   目标数值
     * @param getter  字段 Lambda 引用
     * @param setter  补丁实体写入器
     * @param wrapper 显式置空更新条件器
     * @return 数值实际变化返回 {@code true}
     */
    private boolean applyDecimalDiff(BigDecimal before,
                                     BigDecimal after,
                                     SFunction<ProcessOutsourceEntity, BigDecimal> getter,
                                     Consumer<BigDecimal> setter,
                                     LambdaUpdateWrapper<ProcessOutsourceEntity> wrapper) {
        if (equalsDecimal(before, after)) {
            return false;
        }
        if (after == null) {
            wrapper.set(getter, null);
        } else {
            setter.accept(after);
        }
        return true;
    }

    /**
     * 判断当前登录账号是否具备指定操作权限码（超级管理员默认放行）。
     *
     * <p>执行流程：步骤一 -> 读取当前登录用户，管理员返回 true ->
     * 步骤二 -> 读取实时权限集判断是否包含目标权限码。</p>
     *
     * @param permissionCode 目标操作权限码
     * @return 具备权限返回 {@code true}
     */
    private boolean hasOperationPermission(String permissionCode) {
        RequestUser currentUser = RequestUtil.getRequestUser();
        if (currentUser != null && Boolean.TRUE.equals(currentUser.getAdministratorFlag())) {
            return true;
        }
        UserPermission permission = RequestUtil.getUserPermission();
        return permission != null
                && permission.getPermissionList() != null
                && permission.getPermissionList().contains(permissionCode);
    }

    /**
     * 强制校验当前账号具备指定操作权限码，缺权直接抛出 NO_PERMISSION（30005）。
     *
     * <p>执行流程：步骤一 -> 调用 hasOperationPermission 核验 -> 步骤二 -> 无权时记录错误并抛出异常。</p>
     *
     * @param permissionCode 必需操作权限码
     * @param message        缺权提示文案
     * @param action         操作名称
     * @param target         安全定位标识
     */
    private void requireOperationPermission(String permissionCode, String message, String action, String target) {
        if (!hasOperationPermission(permissionCode)) {
            throw businessError(UserErrorCode.NO_PERMISSION, message, action, target);
        }
    }

    /**
     * 判断更新 DTO 中指定属性在本次请求中是否被显式提交（兼容 HTTP 绑定与单测直接构造）。
     *
     * <p>执行流程：步骤一 -> 存在 RequestUtil 记录的已提交属性集时以提交集为准 ->
     * 步骤二 -> 否则仅判断相应属性值是否非空。</p>
     *
     * @param input        更新请求对象
     * @param propertyName 目标属性名
     * @return 本次请求显式提交了该属性返回 {@code true}
     */
    private boolean isPropertySubmitted(ProcessOutsourceUpdateDTO input, String propertyName) {
        Set<String> submitted = RequestUtil.getSubmittedProperties(input);
        if (submitted != null) {
            return submitted.contains(propertyName);
        }
        return switch (propertyName) {
            case FIELD_GROUP_IDS -> input.getGroupIds() != null;
            case FIELD_OPERATION_IDS -> input.getOperationIds() != null;
            case FIELD_SPECIAL_PROCESS_TYPE -> input.getSpecialProcessType() != null;
            default -> false;
        };
    }

    /**
     * 规范化必填外发工序名称。
     *
     * <p>执行流程：步骤一 -> 调用 normalizeRequiredText 去除首尾空白并确保非空。</p>
     *
     * @param raw    原始名称文本
     * @param action 操作名称
     * @return 非空去空白名称
     */
    private String normalizeRequiredName(String raw, String action) {
        return normalizeRequiredText(raw, "外发工序名称", action);
    }

    /**
     * 规范化必填文本并拦截纯空白字符串。
     *
     * <p>执行流程：步骤一 -> 去除首尾空白 -> 步骤二 -> 为空时抛 PARAM_ERROR，否则返回。</p>
     *
     * @param raw    原始文本
     * @param label  字段中文名
     * @param action 操作名称
     * @return 非空规范化文本
     */
    private String normalizeRequiredText(String raw, String label, String action) {
        String trimmed = StringUtils.trimToNull(raw);
        if (trimmed == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, label + "不能为空", action, label);
        }
        return trimmed;
    }

    /**
     * 仅对发生变化的文本执行去空白与空串转 null 规范化。
     *
     * <p>执行流程：步骤一 -> 与原值相等原样返回 -> 步骤二 -> 否则返回 trimToNull 结果。</p>
     *
     * @param original  原值
     * @param candidate 合并后候选值
     * @return 规范化文本
     */
    private String normalizeChangedText(String original, String candidate) {
        if (Objects.equals(original, candidate)) {
            return original;
        }
        return StringUtils.trimToNull(candidate);
    }

    /**
     * 将可选 0/1 标志空值归一为指定默认值。
     *
     * <p>执行流程：步骤一 -> 输入为空返回默认值，否则原样返回。</p>
     *
     * @param value        输入取值
     * @param defaultValue 默认取值（0 或 1）
     * @return 最终 0/1 取值
     */
    private int defaultFlag(Integer value, int defaultValue) {
        return value == null ? defaultValue : value;
    }

    /**
     * 将可空主键列表归一为非空只读列表（保留顺序）。
     *
     * <p>执行流程：步骤一 -> 为空或空集合返回空列表 -> 步骤二 -> 原样返回非空列表。</p>
     *
     * @param ids 原始主键列表
     * @return 非空主键列表
     */
    private List<Long> normalizeIdList(List<Long> ids) {
        return ids == null || ids.isEmpty() ? List.of() : ids;
    }

    /**
     * 按首次出现顺序去重并校验正数主键列表。
     *
     * <p>执行流程：步骤一 -> 空集合返回空列表 ->
     * 步骤二 -> 遍历检查每项为正数并经 LinkedHashSet 保序去重返回。</p>
     *
     * @param ids 原始主键集合
     * @return 保序去重后的正数主键列表
     */
    private List<Long> deduplicateIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        Set<Long> unique = new LinkedHashSet<>(ids.size());
        for (Long id : ids) {
            if (id == null || id <= 0) {
                throw businessError(UserErrorCode.PARAM_ERROR, "关联主键 ID 必须为正数",
                        "校验关联ID", String.valueOf(id));
            }
            unique.add(id);
        }
        return new ArrayList<>(unique);
    }

    /**
     * 按数值语义比较两个 BigDecimal 是否相等。
     *
     * <p>执行流程：步骤一 -> 同时为空返回 true -> 步骤二 -> 同时非空且 compareTo 为 0 返回 true。</p>
     *
     * @param left  左值
     * @param right 右值
     * @return 数值相等返回 {@code true}
     */
    private boolean equalsDecimal(BigDecimal left, BigDecimal right) {
        if (left == null && right == null) {
            return true;
        }
        return left != null && right != null && left.compareTo(right) == 0;
    }

    /**
     * 清理首尾空白并转义 SQL LIKE 通配符，空白返回 null。
     *
     * <p>执行流程：步骤一 -> 去首尾空白 -> 步骤二 -> 非空时调用 escapeLikeRaw 转义。</p>
     *
     * @param raw 原始模糊搜索词
     * @return 转义后的安全搜索词或 {@code null}
     */
    private String escapeLikeTerm(String raw) {
        String trimmed = StringUtils.trimToNull(raw);
        return trimmed == null ? null : escapeLikeRaw(trimmed);
    }

    /**
     * 转义字符串中的 SQL LIKE 特殊字符（反斜杠、百分号、下划线）。
     *
     * <p>执行流程：步骤一 -> 为空返回 null -> 步骤二 -> 依次替换反斜杠、百分号和下划线。</p>
     *
     * @param raw 原始字符串
     * @return 转义后字符串
     */
    private String escapeLikeRaw(String raw) {
        if (raw == null) {
            return null;
        }
        return raw.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    /**
     * 拼接导出文本集合为中文顿号分隔字符串。
     *
     * <p>执行流程：步骤一 -> 空集合返回 null，否则以中文顿号连接返回。</p>
     *
     * @param items 文本列表
     * @return 拼接结果或 {@code null}
     */
    private String joinTexts(List<String> items) {
        return items == null || items.isEmpty() ? null : String.join(EXPORT_JOIN_SEPARATOR, items);
    }

    /**
     * 格式化 0/1 标志为导出中文文本。
     *
     * <p>执行流程：步骤一 -> 为空返回 null；为 1 返回「是」，否则返回「否」。</p>
     *
     * @param flag 标志值
     * @return 中文是/否文本
     */
    private String formatYesNo(Integer flag) {
        if (flag == null) {
            return null;
        }
        return flag == ProcessEnums.FLAG_YES ? "是" : "否";
    }

    /**
     * 格式化 BigDecimal 为非科学计数法导出文本。
     *
     * <p>执行流程：步骤一 -> 为空返回 null，否则返回去尾零纯十进制文本。</p>
     *
     * @param value 小数值
     * @return 十进制文本
     */
    private String formatDecimal(BigDecimal value) {
        return value == null ? null : value.stripTrailingZeros().toPlainString();
    }

    /**
     * 格式化日期时间为标准年月日时分秒导出文本。
     *
     * <p>执行流程：步骤一 -> 为空返回 null，否则按 YMD_HMS 格式化返回。</p>
     *
     * @param time 日期时间
     * @return 格式化文本
     */
    private String formatDateTime(LocalDateTime time) {
        return time == null ? null : DateUtil.format(time, DateFormatterEnum.YMD_HMS);
    }

    /**
     * 统一按日志规范记录 error 日志并构造业务异常。
     *
     * <p>执行流程：步骤一 -> 构造 BusinessException -> 步骤二 -> 打印 error 日志并返回异常。</p>
     *
     * @param errorCode 错误码
     * @param message   可公开业务提示文案
     * @param action    业务操作名
     * @param keyValue  单个安全定位键值
     * @return 待抛出的业务异常
     */
    private BusinessException businessError(UserErrorCode errorCode, String message, String action, String keyValue) {
        BusinessException exception = new BusinessException(errorCode, message);
        log.error("{} - {}, target: {}", BIZ_NAME, action, keyValue, exception);
        return exception;
    }
}
