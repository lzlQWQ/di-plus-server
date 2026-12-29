package com.diluxue.diplus.boot.module.business.process.group.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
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
import com.diluxue.diplus.boot.module.business.aps.workflow.dao.ApsWorkflowDao;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import com.diluxue.diplus.boot.module.business.process.group.dao.ProcessGroupDao;
import com.diluxue.diplus.boot.module.business.process.group.domain.dto.ProcessGroupActionDTO;
import com.diluxue.diplus.boot.module.business.process.group.domain.dto.ProcessGroupAddDTO;
import com.diluxue.diplus.boot.module.business.process.group.domain.dto.ProcessGroupOrderMoveDTO;
import com.diluxue.diplus.boot.module.business.process.group.domain.dto.ProcessGroupUpdateDTO;
import com.diluxue.diplus.boot.module.business.process.group.domain.dto.query.ProcessGroupQueryDTO;
import com.diluxue.diplus.boot.module.business.process.group.domain.entity.ProcessGroupEntity;
import com.diluxue.diplus.boot.module.business.process.group.domain.vo.ProcessGroupExcelVO;
import com.diluxue.diplus.boot.module.business.process.group.domain.vo.ProcessGroupLogVO;
import com.diluxue.diplus.boot.module.business.process.group.domain.vo.ProcessGroupVO;
import com.diluxue.diplus.boot.module.business.process.group.service.ProcessGroupService;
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
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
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
 * 工序组档案核心业务服务实现。
 *
 * <p>负责工序组无数据权限全量分页、详情、自动发 PG 码锁码新建、差异编辑、默认序同级上下移（含撞号最小连续行段重排）、
 * 批量删除前跨表引用拦截（工序与外发工序）、受控全量导出、防泄露下拉选项与受控变更日志查询。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProcessGroupServiceImpl extends ServiceImpl<ProcessGroupDao, ProcessGroupEntity>
        implements ProcessGroupService {
    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.system.design.PageDesignService pageFields;

    @jakarta.annotation.Resource
    private ApsNodeDao apsNodeDao;

    @jakarta.annotation.Resource
    private ApsWorkflowDao apsWorkflowDao;


    /** 日志归属业务名称常量。 */
    private static final String BIZ_NAME = "工序组档案";

    /** 系统用户资源标识（用于操作人姓名跨资源查看权校验）。 */
    private static final String RESOURCE_SYSTEM_USER = "systemUser";

    /** 系统用户姓名字段标识。 */
    private static final String FIELD_REAL_NAME = "realName";

    /** 工序组编码字段标识。 */
    private static final String FIELD_CODE = "code";

    /** 工序组名称字段标识。 */
    private static final String FIELD_NAME = "name";

    /** 排序号字段标识。 */
    private static final String FIELD_SORT_ORDER = "sortOrder";

    /** 导出布尔值文字：是。 */
    private static final String TEXT_YES = "是";

    /** 导出布尔值文字：否。 */
    private static final String TEXT_NO = "否";

    /** 表头枚举或数值筛选无法匹配合法取值时的必然无命中哨兵值。 */
    static final String HEADER_NO_MATCH = "__NO_MATCH__";

    private final FieldAccess fieldAccess;
    private final BizNoUtil bizNoUtil;
    private final UserService userService;
    private final DataChangeLogDao dataChangeLogDao;
    private final AuditEventPublisher auditEventPublisher;

    /**
     * 分页查询工序组档案列表（全量无数据权限，按表头白名单与默认排序查询）。
     *
     * <p>执行流程：步骤一 -> 校验表头筛选与排序白名单及字段查看权 ->
     * 步骤二 -> 执行分页查询 -> 步骤三 -> 批量补齐审计人姓名并清除普通用户审计主键后返回。</p>
     *
     * @param query 分页与筛选查询参数
     * @return 工序组分页结果
     */
    @Override
    public PageResult<ProcessGroupVO> queryPage(ProcessGroupQueryDTO query) {
        // 统一规整查询对象并触发静态表头白名单与字段查看权校验
        ProcessGroupQueryDTO safeQuery = prepareSafeQuery(query);
        log.info("{} - 分页查询工序组, pageNum: {}", BIZ_NAME, safeQuery.getPageNum());
        // 转换 MyBatis-Plus 分页参数并执行带表头过滤排序的分页 SQL
        Page<?> page = PageUtil.convert2PageQuery(safeQuery);
        safeQuery.prepareFilters(pageFields, "processGroup", query==null ? null : query.getExtensionFilter());
        List<ProcessGroupVO> rows = super.baseMapper.queryPage(page, safeQuery);
        // 批量解析创建人/更新人姓名并在列表视图清除审计人员主键
        userService.fillAuditNames(rows, ProcessEnums.RESOURCE_PROCESS_GROUP, false);
        return PageUtil.convert2PageResult(page, rows);
    }

    /**
     * 查询单条工序组档案详情。
     *
     * <p>执行流程：步骤一 -> 校验主键合法性 -> 步骤二 -> 单表查询未删除工序组，不存在抛出 DATA_NOT_EXIST ->
     * 步骤三 -> 转换为视图并填充审计人姓名（仅管理员详情保留审计主键）后返回。</p>
     *
     * @param id 工序组主键 ID
     * @return 工序组详情视图
     */
    @Override
    public ProcessGroupVO queryDetail(Long id) {
        if (id == null || id <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "工序组 ID 不合法", "查询详情", String.valueOf(id));
        }
        log.info("{} - 查询工序组详情, groupId: {}", BIZ_NAME, id);
        // 按主键读取未删除工序组实体
        ProcessGroupEntity entity = super.getById(id);
        if (entity == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "工序组不存在", "查询详情", String.valueOf(id));
        }
        // 复制视图并按详情口径填充创建人/更新人姓名
        ProcessGroupVO vo = BeanUtil.copy(entity, ProcessGroupVO.class);
        userService.fillAuditNames(List.of(vo), ProcessEnums.RESOURCE_PROCESS_GROUP, true);
        return vo;
    }

    /**
     * 新建工序组档案（编码留空发 PG 码并锁定，手填按原文去首尾空白保存）。
     *
     * <p>执行流程：步骤一 -> 规范化名称与可选编码，编码留空自动发 PG 码且标记 autoCode=1 ->
     * 步骤二 -> 核验未删除编码与名称全局唯一，留空排序号自动取当前最大序号加 1 ->
     * 步骤三 -> 复核会话、落库并返回雪花主键 ID（同步触发 @DataChangeAudit 新增快照审计）。</p>
     *
     * @param input 经过字段权限过滤的新增请求参数
     * @return 新建工序组主键 ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(
            businessType = DataChangeLogBusinessTypeEnum.PROCESS_GROUP_VALUE,
            action = DataChangeLogActionEnum.INSERT,
            targetDataId = "#result",
            operation = "新建工序组档案"
    )
    public Long create(ProcessGroupAddDTO input) {
        // 规范化必填名称与可选编码（保留大小写、分隔符与前导零）
        String name = StringUtils.stripToNull(input.getName());
        if (name == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "工序组名称不能为空", "新建工序组", "blank");
        }
        String rawCode = StringUtils.stripToNull(input.getCode());
        boolean autoGenerated = rawCode == null;
        // 留空编码时调用统一发号器分配 18 位 PG 编号，不要求编码修改权
        String finalCode = autoGenerated ? bizNoUtil.generateOrderNo(BizOrderTypeEnum.PROCESS_GROUP) : rawCode;

        log.info("{} - 新建工序组开始, code: {}", BIZ_NAME, finalCode);
        // 核验未删除工序组编码与名称全局唯一性
        assertUniqueCodeAndName(finalCode, name, null, "新建工序组");

        // 排序号留空时取当前未删除最大排序号加 1
        Integer sortOrder = input.getSortOrder();
        if (sortOrder == null) {
            Integer maxSort = super.baseMapper.selectMaxSortOrder();
            sortOrder = (maxSort == null ? 0 : maxSort) + 1;
        }

        // 构造持久化实体并赋予三项布尔标志默认值 0
        ProcessGroupEntity entity = new ProcessGroupEntity();
        entity.setCode(finalCode);
        entity.setAutoCode(autoGenerated ? ProcessEnums.FLAG_YES : ProcessEnums.FLAG_NO);
        entity.setName(name);
        entity.setNameEn(StringUtils.stripToNull(input.getNameEn()));
        entity.setNameTw(StringUtils.stripToNull(input.getNameTw()));
        entity.setNameVi(StringUtils.stripToNull(input.getNameVi()));
        entity.setNameJa(StringUtils.stripToNull(input.getNameJa()));
        entity.setType(input.getType());
        entity.setSortOrder(sortOrder);
        entity.setIsHanging(input.getIsHanging() == null ? ProcessEnums.FLAG_NO : input.getIsHanging());
        entity.setIsDefaultGroupDefaultOp(input.getIsDefaultGroupDefaultOp() == null
                ? ProcessEnums.FLAG_NO : input.getIsDefaultGroupDefaultOp());
        entity.setLogisticsPoint(input.getLogisticsPoint());
        entity.setIsSewingPrice(input.getIsSewingPrice() == null ? ProcessEnums.FLAG_NO : input.getIsSewingPrice());
        entity.setRemark(StringUtils.stripToNull(input.getRemark()));
        entity.setVersion(0);
        entity.setDeleted(DeletedEnum.NOT_DELETED.getValue());

        // 写入前复核会话并依靠数据库生成列唯一索引兜底并发唯一性
        RequestUtil.verifyCurrentSession();
        try {
            super.save(entity);
        } catch (DuplicateKeyException duplicate) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "工序组编码或名称已存在", "新建工序组", finalCode);
        }
        log.info("{} - 新建工序组成功, groupId: {}", BIZ_NAME, entity.getId());
        var createdId = entity.getId();
        pageFields.save("processGroup",Long.valueOf(createdId),input.getExtensions(),true);
        return createdId;
    }

    /**
     * 编辑工序组档案（锁行、合并受控差异字段、自动编码锁定与乐观锁更新）。
     *
     * <p>执行流程：步骤一 -> 悲观锁定目标行并校验存在性与版本号 ->
     * 步骤二 -> 通过 fieldAccess.merge 合并授权输入，自动编码拒绝改码 ->
     * 步骤三 -> 规范化文本并核验变更后的编码/名称唯一性 ->
     * 步骤四 -> 仅更新实际发生变化的列，无变化直接返回不递增版本。</p>
     *
     * @param input 经过字段权限过滤的编辑请求参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(
            businessType = DataChangeLogBusinessTypeEnum.PROCESS_GROUP_VALUE,
            action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#args[0].id",
            operation = "编辑工序组档案"
    )
    public void update(ProcessGroupUpdateDTO input) {
        log.info("{} - 编辑工序组开始, groupId: {}", BIZ_NAME, input.getId());
        // 锁定目标行并核对乐观锁版本号
        ProcessGroupEntity current = lockAndCheckVersion(input.getId(), input.getVersion(), "编辑工序组");

        // 用锁后原值构造同型更新 DTO 并与绑定输入合并，触发 FieldAccess.Update 校验组
        ProcessGroupUpdateDTO original = BeanUtil.copy(current, ProcessGroupUpdateDTO.class);
        ProcessGroupUpdateDTO merged = fieldAccess.merge(original, input);

        // 规范化必填及选填文本属性
        String nextCode = StringUtils.stripToNull(merged.getCode());
        String nextName = StringUtils.stripToNull(merged.getName());
        if (nextCode == null || nextName == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "工序组编码和名称不能为空", "编辑工序组", String.valueOf(current.getId()));
        }
        // 自动生成的编码永久锁定不可修改
        if (Objects.equals(current.getAutoCode(), ProcessEnums.FLAG_YES) && !Objects.equals(current.getCode(), nextCode)) {
            throw businessError(UserErrorCode.NO_PERMISSION, "系统自动生成的编码不可修改", "编辑工序组", String.valueOf(current.getId()));
        }
        String nextNameEn = StringUtils.stripToNull(merged.getNameEn());
        String nextNameTw = StringUtils.stripToNull(merged.getNameTw());
        String nextNameVi = StringUtils.stripToNull(merged.getNameVi());
        String nextNameJa = StringUtils.stripToNull(merged.getNameJa());
        String nextRemark = StringUtils.stripToNull(merged.getRemark());
        Integer nextSortOrder = merged.getSortOrder() == null ? current.getSortOrder() : merged.getSortOrder();
        Integer nextIsHanging = merged.getIsHanging() == null ? current.getIsHanging() : merged.getIsHanging();
        Integer nextDefaultOp = merged.getIsDefaultGroupDefaultOp() == null
                ? current.getIsDefaultGroupDefaultOp() : merged.getIsDefaultGroupDefaultOp();
        Integer nextSewingPrice = merged.getIsSewingPrice() == null ? current.getIsSewingPrice() : merged.getIsSewingPrice();

        // 仅在编码或名称实际发生变化时查重
        if (!Objects.equals(current.getCode(), nextCode) || !Objects.equals(current.getName(), nextName)) {
            assertUniqueCodeAndName(nextCode, nextName, current.getId(), "编辑工序组");
        }

        // 逐列构造差异更新，支持可空列显式置 NULL
        LambdaUpdateWrapper<ProcessGroupEntity> wrapper = Wrappers.lambdaUpdate(ProcessGroupEntity.class)
                .eq(ProcessGroupEntity::getId, current.getId());
        wrapper.set(!Objects.equals(current.getCode(), nextCode), ProcessGroupEntity::getCode, nextCode);
        wrapper.set(!Objects.equals(current.getName(), nextName), ProcessGroupEntity::getName, nextName);
        wrapper.set(!Objects.equals(current.getNameEn(), nextNameEn), ProcessGroupEntity::getNameEn, nextNameEn);
        wrapper.set(!Objects.equals(current.getNameTw(), nextNameTw), ProcessGroupEntity::getNameTw, nextNameTw);
        wrapper.set(!Objects.equals(current.getNameVi(), nextNameVi), ProcessGroupEntity::getNameVi, nextNameVi);
        wrapper.set(!Objects.equals(current.getNameJa(), nextNameJa), ProcessGroupEntity::getNameJa, nextNameJa);
        wrapper.set(!Objects.equals(current.getType(), merged.getType()), ProcessGroupEntity::getType, merged.getType());
        wrapper.set(!Objects.equals(current.getSortOrder(), nextSortOrder), ProcessGroupEntity::getSortOrder, nextSortOrder);
        wrapper.set(!Objects.equals(current.getIsHanging(), nextIsHanging), ProcessGroupEntity::getIsHanging, nextIsHanging);
        wrapper.set(!Objects.equals(current.getIsDefaultGroupDefaultOp(), nextDefaultOp),
                ProcessGroupEntity::getIsDefaultGroupDefaultOp, nextDefaultOp);
        wrapper.set(!Objects.equals(current.getLogisticsPoint(), merged.getLogisticsPoint()),
                ProcessGroupEntity::getLogisticsPoint, merged.getLogisticsPoint());
        wrapper.set(!Objects.equals(current.getIsSewingPrice(), nextSewingPrice),
                ProcessGroupEntity::getIsSewingPrice, nextSewingPrice);
        wrapper.set(!Objects.equals(current.getRemark(), nextRemark), ProcessGroupEntity::getRemark, nextRemark);

        // 无任何实际变更时直接返回，不刷新版本号和更新时间
        // 共享本次锁定的主记录与版本，扩展值变化也须推进主版本。
        boolean extensionsChanged = input.getExtensions() != null
                && pageFields.save("processGroup", input.getId(), input.getExtensions(), false);
        if (!extensionsChanged && StringUtils.isBlank(wrapper.getSqlSet())) {
            return;
        }

        // 传入仅带旧版本号的实体触发 @Version 乐观锁递增与审计字段自动填充
        ProcessGroupEntity patch = new ProcessGroupEntity();
        patch.setVersion(current.getVersion());
        RequestUtil.verifyCurrentSession();
        try {
            if (!super.update(patch, wrapper)) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "工序组数据已变更，请刷新后重试",
                        "编辑工序组", String.valueOf(current.getId()));
            }
        } catch (DuplicateKeyException duplicate) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "工序组编码或名称已存在",
                    "编辑工序组", String.valueOf(current.getId()));
        }
        log.info("{} - 编辑工序组成功, groupId: {}", BIZ_NAME, current.getId());
    }

    /**
     * 同级上移或下移调整工序组排序号（仅默认业务排序与未过滤视图开放，撞号按最小连续行段重排）。
     *
     * <p>执行流程：步骤一 -> 校验 sortOrder 字段修改权、方向合法性及默认排序未过滤前提 ->
     * 步骤二 -> 按默认稳定序锁表读取有效工序组并定位目标与相邻节点，校验版本与边界 ->
     * 步骤三 -> 互换位置并仅对撞号所需的最小连续行段重排，带版本号更新并发布提交后审计事件。</p>
     *
     * @param input 调序请求参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void moveOrder(ProcessGroupOrderMoveDTO input) {
        // 专用调序动作必须核验 sortOrder 字段修改权
        fieldAccess.requireEdit(ProcessEnums.RESOURCE_PROCESS_GROUP, FIELD_SORT_ORDER);
        String direction = StringUtils.trimToEmpty(input.getDirection());
        boolean moveUp = ProcessEnums.DIRECTION_UP.equals(direction);
        boolean moveDown = ProcessEnums.DIRECTION_DOWN.equals(direction);
        if (!moveUp && !moveDown) {
            throw businessError(UserErrorCode.PARAM_ERROR, "移动方向仅支持 UP 或 DOWN", "调整排序", direction);
        }
        // 携带查询视图时，若存在自定义表头排序或筛选条件则拒绝上下移
        if (input.getQuery() != null && hasCustomSortOrFilter(input.getQuery())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "仅在默认排序且未筛选状态下支持上下移", "调整排序", direction);
        }

        log.info("{} - 调整工序组排序开始, groupId: {}", BIZ_NAME, input.getId());
        // 按默认展示序锁定全部未删除工序组以核验真实相邻性
        List<ProcessGroupEntity> ordered = super.baseMapper.selectListForOrderMove();
        int currentIndex = -1;
        for (int i = 0; i < ordered.size(); i++) {
            if (Objects.equals(ordered.get(i).getId(), input.getId())) {
                currentIndex = i;
                break;
            }
        }
        if (currentIndex < 0) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "工序组不存在", "调整排序", String.valueOf(input.getId()));
        }
        ProcessGroupEntity current = ordered.get(currentIndex);
        if (!Objects.equals(current.getVersion(), input.getVersion())) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "工序组数据已变更，请刷新后重试",
                    "调整排序", String.valueOf(input.getId()));
        }

        // 计算目标相邻索引并核验边界（首项不可上移、末项不可下移）
        int first = moveUp ? currentIndex - 1 : currentIndex;
        if (first < 0 || first + 1 >= ordered.size()) {
            throw businessError(UserErrorCode.PARAM_ERROR, moveUp ? "已位于首位，无法上移" : "已位于末位，无法下移",
                    "调整排序", String.valueOf(input.getId()));
        }
        ProcessGroupEntity adjacent = moveUp ? ordered.get(first) : ordered.get(first + 1);
        if (input.getAdjacentId() != null) {
            if (!Objects.equals(adjacent.getId(), input.getAdjacentId())) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "列表顺序已变化，请刷新后重试",
                        "调整排序", String.valueOf(input.getId()));
            }
            if (input.getAdjacentVersion() != null && !Objects.equals(adjacent.getVersion(), input.getAdjacentVersion())) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "相邻工序组数据已变更，请刷新后重试",
                        "调整排序", String.valueOf(adjacent.getId()));
            }
        }

        // 交换相邻节点位置，并在撞号时仅重排消除撞号所需的最小连续行段
        int low = ordered.get(first).getSortOrder() == null ? 0 : ordered.get(first).getSortOrder();
        int high = ordered.get(first + 1).getSortOrder() == null ? 0 : ordered.get(first + 1).getSortOrder();
        Collections.swap(ordered, first, first + 1);
        long previous = first == 0 ? -1L : (ordered.get(first - 1).getSortOrder() == null ? 0 : ordered.get(first - 1).getSortOrder());

        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        String operation = moveUp ? "上移工序组排序" : "下移工序组排序";

        for (int i = first; i < ordered.size(); i++) {
            ProcessGroupEntity item = ordered.get(i);
            int itemSort = item.getSortOrder() == null ? 0 : item.getSortOrder();
            if (i > first + 1 && itemSort > previous) {
                break;
            }
            long nextSort = Math.max(previous + 1, i == first ? low : high);
            if (nextSort > Integer.MAX_VALUE) {
                throw businessError(UserErrorCode.PARAM_ERROR, "排序号已达上限，请先调小排序号",
                        "调整排序", String.valueOf(item.getId()));
            }
            if (itemSort != (int) nextSort) {
                int affected = super.baseMapper.updateSortOrder(item.getId(), (int) nextSort, item.getVersion(), operatorId, now);
                if (affected != 1) {
                    throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "工序组排序已变更，请刷新后重试",
                            "调整排序", String.valueOf(item.getId()));
                }
                List<AuditFieldChange> changes = List.of(AuditFieldChange.builder()
                        .field(FIELD_SORT_ORDER)
                        .label("排序号")
                        .before(String.valueOf(itemSort))
                        .after(String.valueOf((int) nextSort))
                        .build());
                publishAuditEventAfterCommit(item.getId(), DataChangeLogActionEnum.UPDATE, operation, changes);
            }
            previous = nextSort;
        }
        log.info("{} - 调整工序组排序成功, groupId: {}", BIZ_NAME, input.getId());
    }

    /**
     * 批量逻辑删除工序组（锁内逐条核验版本及无工序档案、外发工序引用，任一冲突整批拒绝）。
     *
     * <p>执行流程：步骤一 -> 校验批内主键无重复并按主键升序排列 ->
     * 步骤二 -> 按主键升序悲观锁定全部目标行，校验全部存在且版本号一致 ->
     * 步骤三 -> 逐条校验未被 process_operation 与 process_outsource 引用 ->
     * 步骤四 -> 逐条带版本逻辑删除并在提交后发布删除审计事件。</p>
     *
     * @param input 批量删除定位参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(ProcessGroupActionDTO input) {
        // 核验批内无重复主键并按升序排序防死锁
        Map<Long, Integer> versionById = new LinkedHashMap<>();
        for (ProcessGroupActionDTO.Item item : input.getItems()) {
            if (versionById.putIfAbsent(item.getId(), item.getVersion()) != null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "删除列表中存在重复工序组", "删除工序组", String.valueOf(item.getId()));
            }
        }
        List<Long> sortedIds = versionById.keySet().stream().sorted().toList();
        log.info("{} - 批量删除工序组开始, count: {}", BIZ_NAME, sortedIds.size());

        // 按主键升序悲观锁定全部目标工序组
        List<ProcessGroupEntity> locked = super.baseMapper.selectByIdsForUpdate(sortedIds);
        if (locked.size() != sortedIds.size()) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "存在已删除或不存在的工序组，请刷新后重试",
                    "删除工序组", String.valueOf(sortedIds.size()));
        }
        Map<Long, ProcessGroupEntity> byId = locked.stream()
                .collect(Collectors.toMap(ProcessGroupEntity::getId, Function.identity()));

        // 全批前置校验版本号与跨表引用，任一冲突整批回滚拒绝
        for (Long id : sortedIds) {
            ProcessGroupEntity row = byId.get(id);
            if (!Objects.equals(row.getVersion(), versionById.get(id))) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "工序组数据已变更，请刷新后重试",
                        "删除工序组", String.valueOf(id));
            }
            if (super.baseMapper.existsOperationRef(id)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "工序组已被工序档案引用，无法删除",
                        "删除工序组", String.valueOf(id));
            }
            if (super.baseMapper.existsOutsourceRef(id)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "工序组已被外发工序引用，无法删除",
                        "删除工序组", String.valueOf(id));
            }
            if ((apsNodeDao != null && apsNodeDao.existsByProcessGroupId(id))
                    || (apsWorkflowDao != null && apsWorkflowDao.existsByProcessGroupId(id))) {
                throw businessError(UserErrorCode.PARAM_ERROR, "工序组存在排产档案关联，无法删除",
                        "删除工序组", String.valueOf(id));
            }
        }

        // 复核当前会话后逐条带版本执行逻辑删除并投递提交后删除审计
        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        for (Long id : sortedIds) {
            ProcessGroupEntity row = byId.get(id);
            int affected = super.baseMapper.softDeleteByIdAndVersion(id, row.getVersion(), operatorId, now);
            if (affected != 1) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "工序组数据已变更，请刷新后重试",
                        "删除工序组", String.valueOf(id));
            }
            publishAuditEventAfterCommit(id, DataChangeLogActionEnum.DELETE, "删除工序组档案", List.of());
        }
        log.info("{} - 批量删除工序组成功, count: {}", BIZ_NAME, sortedIds.size());
    }

    /**
     * 按当前筛选条件与排序跨页全量查询导出数据（上限 10,000 行，空数据或超限抛业务异常）。
     *
     * <p>执行流程：步骤一 -> 校验表头筛选排序参数 ->
     * 步骤二 -> 多查 1 行（10,001）判界，空结果或超限立即拒绝 ->
     * 步骤三 -> 批量补齐审计人姓名并转换枚举/布尔/时间为可读文本返回。</p>
     *
     * @param query 筛选与排序参数
     * @return 导出模型列表
     */
    @Override
    public List<ProcessGroupExcelVO> queryExport(ProcessGroupQueryDTO query) {
        ProcessGroupQueryDTO safeQuery = prepareSafeQuery(query);
        log.info("{} - 导出工序组开始, keyword: {}", BIZ_NAME, StringUtils.defaultString(safeQuery.getKeyword()));
        // 查询 MAX_EXPORT_ROWS + 1 行以精准判界是否超限
        List<ProcessGroupVO> rows = super.baseMapper.queryExportList(safeQuery, ProcessEnums.MAX_EXPORT_ROWS + 1);
        if (rows.isEmpty()) {
            throw businessError(UserErrorCode.PARAM_ERROR, "当前筛选条件下没有可导出的工序组数据", "导出工序组", "0");
        }
        if (rows.size() > ProcessEnums.MAX_EXPORT_ROWS) {
            throw businessError(UserErrorCode.PARAM_ERROR,
                    "导出数据超过上限 " + ProcessEnums.MAX_EXPORT_ROWS + " 行，请缩小筛选范围后重试",
                    "导出工序组", String.valueOf(rows.size()));
        }
        // 批量解析创建人/更新人姓名（导出不展示人员 ID）
        userService.fillAuditNames(rows, ProcessEnums.RESOURCE_PROCESS_GROUP, false);
        List<ProcessGroupExcelVO> result = new ArrayList<>(rows.size());
        for (ProcessGroupVO row : rows) {
            ProcessGroupExcelVO excel = new ProcessGroupExcelVO();
            excel.setCode(row.getCode());
            excel.setName(row.getName());
            excel.setNameEn(row.getNameEn());
            excel.setNameTw(row.getNameTw());
            excel.setNameVi(row.getNameVi());
            excel.setNameJa(row.getNameJa());
            excel.setType(ProcessEnums.GroupType.describe(row.getType()));
            excel.setSortOrder(row.getSortOrder() == null ? "" : String.valueOf(row.getSortOrder()));
            excel.setIsHanging(formatFlag(row.getIsHanging()));
            excel.setIsDefaultGroupDefaultOp(formatFlag(row.getIsDefaultGroupDefaultOp()));
            excel.setLogisticsPoint(ProcessEnums.LogisticsPoint.describe(row.getLogisticsPoint()));
            excel.setIsSewingPrice(formatFlag(row.getIsSewingPrice()));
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
     * 查询工序组下拉选项列表（仅拼接有查看权的编码与名称，均无查看权时回退主键 ID）。
     *
     * <p>执行流程：步骤一 -> 校验 code 与 name 字段查看权 ->
     * 步骤二 -> 最小字段按默认序查询全部未删除工序组 ->
     * 步骤三 -> 按权限安全拼接 label，均无查看权时回退主键 ID 字符串。</p>
     *
     * @return 工序组下拉选项列表
     */
    @Override
    public List<SelectOptionVO> queryOptions() {
        // 读取当前用户对编码与名称的查看权，杜绝越权拼接受限字段
        boolean canViewCode = fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_GROUP, FIELD_CODE);
        boolean canViewName = fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_GROUP, FIELD_NAME);
        // 最小字段单表按默认展示序读取有效工序组
        List<ProcessGroupEntity> rows = super.lambdaQuery()
                .select(ProcessGroupEntity::getId, ProcessGroupEntity::getCode, ProcessGroupEntity::getName)
                .orderByAsc(ProcessGroupEntity::getSortOrder)
                .orderByDesc(ProcessGroupEntity::getCreateTime, ProcessGroupEntity::getId)
                .list();
        List<SelectOptionVO> options = new ArrayList<>(rows.size());
        for (ProcessGroupEntity row : rows) {
            String label = buildSafeOptionLabel(row.getId(),
                    canViewCode ? row.getCode() : null,
                    canViewName ? row.getName() : null);
            options.add(new SelectOptionVO(row.getId(), label));
        }
        return options;
    }

    /**
     * 分页查询指定工序组的受控变更摘要日志（强制绑定业务类型 406 与路径主键）。
     *
     * <p>执行流程：步骤一 -> 校验主键合法性与目标工序组存在 ->
     * 步骤二 -> 构造强制绑定业务类型 406 与 targetDataId 的安全查询 ->
     * 步骤三 -> 调用 dataChangeLogDao.queryByTarget 并按 systemUser.realName 裁剪操作人信息返回。</p>
     *
     * @param id    工序组主键 ID
     * @param query 日志分页筛选参数
     * @return 受控变更摘要日志分页结果
     */
    @Override
    public PageResult<ProcessGroupLogVO> queryLogs(Long id, DataChangeLogQueryDTO query) {
        if (id == null || id <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "工序组 ID 不合法", "查询变更日志", String.valueOf(id));
        }
        RequestUtil.verifyCurrentSession();
        // 核验目标工序组存在，防止探测不存在主键的日志记录
        boolean exists = super.lambdaQuery()
                .select(ProcessGroupEntity::getId)
                .eq(ProcessGroupEntity::getId, id)
                .exists();
        if (!exists) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "工序组不存在", "查询变更日志", String.valueOf(id));
        }

        // 强制锁定业务类型 406 与目标主键，防止客户端越界查询
        DataChangeLogQueryDTO safeQuery = copySafeLogQuery(query, DataChangeLogBusinessTypeEnum.PROCESS_GROUP_VALUE, id);
        Page<?> page = PageUtil.convert2PageQuery(safeQuery);
        List<DataChangeLogVO> rawList = dataChangeLogDao.queryByTarget(page, safeQuery);
        boolean canViewOperatorName = fieldAccess.canView(RESOURCE_SYSTEM_USER, FIELD_REAL_NAME);
        RequestUser currentUser = RequestUtil.getRequestUser();
        boolean includeOperatorId = canViewOperatorName
                && currentUser != null
                && Boolean.TRUE.equals(currentUser.getAdministratorFlag());

        List<ProcessGroupLogVO> safeList = new ArrayList<>(rawList.size());
        for (DataChangeLogVO item : rawList) {
            ProcessGroupLogVO vo = new ProcessGroupLogVO();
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
     * 无副作用复制并规整查询参数、触发静态表头白名单校验，并对枚举/布尔/整数与 LIKE 文本做安全预解析。
     *
     * <p>执行流程：步骤一 -> 克隆基础筛选与表头排序/筛选参数 ->
     * 步骤二 -> 调用 PageUtil.validateHeaders 校验静态白名单与字段查看权 ->
     * 步骤三 -> 转义顶层模糊词并按字段类型规范化 headerFilters（枚举/布尔中文预解析、非法值置必然无匹配、文本 LIKE 转义）。</p>
     *
     * @param query 原始查询参数
     * @return 校验与预解析后的安全查询副本
     */
    ProcessGroupQueryDTO prepareSafeQuery(ProcessGroupQueryDTO query) {
        ProcessGroupQueryDTO source = query == null ? new ProcessGroupQueryDTO() : query;
        ProcessGroupQueryDTO safe = new ProcessGroupQueryDTO();
        safe.setPageNum(source.getPageNum());
        safe.setPageSize(source.getPageSize());
        safe.setSearchCount(source.getSearchCount());
        safe.setSortItemList(source.getSortItemList());
        safe.setHeaderSort(source.getHeaderSort());
        safe.setType(source.getType());
        safe.setLogisticsPoint(source.getLogisticsPoint());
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

    /** 按工序组表头字段类型预解析枚举/布尔/整数或转义文本 LIKE 通配符。 */
    private String normalizeHeaderFilterValue(String field, String rawValue) {
        String trimmed = StringUtils.stripToNull(rawValue);
        if (trimmed == null) {
            return HEADER_NO_MATCH;
        }
        return switch (field) {
            case "type" -> resolveGroupTypeFilter(trimmed);
            case "logisticsPoint" -> resolveLogisticsPointFilter(trimmed);
            case "isHanging", "isDefaultGroupDefaultOp", "isSewingPrice" -> resolveFlagFilter(trimmed);
            case "sortOrder" -> resolveIntegerFilter(trimmed);
            default -> escapeLikeRaw(trimmed);
        };
    }

    /** 预解析工序组类型筛选值（支持持久化数值或中文标签，非法值返回无命中哨兵）。 */
    private String resolveGroupTypeFilter(String trimmed) {
        for (ProcessEnums.GroupType item : ProcessEnums.GroupType.values()) {
            if (String.valueOf(item.getValue()).equals(trimmed) || item.getDesc().equals(trimmed)) {
                return String.valueOf(item.getValue());
            }
        }
        return HEADER_NO_MATCH;
    }

    /** 预解析物流点筛选值（支持持久化数值或中文标签，非法值返回无命中哨兵）。 */
    private String resolveLogisticsPointFilter(String trimmed) {
        for (ProcessEnums.LogisticsPoint item : ProcessEnums.LogisticsPoint.values()) {
            if (String.valueOf(item.getValue()).equals(trimmed) || item.getDesc().equals(trimmed)) {
                return String.valueOf(item.getValue());
            }
        }
        return HEADER_NO_MATCH;
    }

    /** 预解析二值布尔开关筛选值（1/是/true 与 0/否/false，非法值返回无命中哨兵）。 */
    private String resolveFlagFilter(String trimmed) {
        if ("1".equals(trimmed) || TEXT_YES.equals(trimmed) || "true".equalsIgnoreCase(trimmed)) {
            return String.valueOf(ProcessEnums.FLAG_YES);
        }
        if ("0".equals(trimmed) || TEXT_NO.equals(trimmed) || "false".equalsIgnoreCase(trimmed)) {
            return String.valueOf(ProcessEnums.FLAG_NO);
        }
        return HEADER_NO_MATCH;
    }

    /** 预解析整数筛选值（非合法整数返回无命中哨兵，防止 MySQL 隐式转 0）。 */
    private String resolveIntegerFilter(String trimmed) {
        try {
            return String.valueOf(Integer.parseInt(trimmed));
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

    /**
     * 判断视图查询条件是否包含自定义表头排序或筛选条件（破坏同级默认序连续性）。
     *
     * <p>执行流程：步骤一 -> 检查 headerSort、headerFilters 及各业务筛选字段是否非空。</p>
     *
     * @param query 前端传入的当前视图查询条件
     * @return 存在自定义排序或筛选返回 {@code true}
     */
    private boolean hasCustomSortOrFilter(ProcessGroupQueryDTO query) {
        return query.getHeaderSort() != null
                || (query.getHeaderFilters() != null && !query.getHeaderFilters().isEmpty())
                || StringUtils.isNotBlank(query.getKeyword())
                || StringUtils.isNotBlank(query.getCode())
                || StringUtils.isNotBlank(query.getName())
                || query.getType() != null
                || query.getLogisticsPoint() != null;
    }

    /**
     * 校验工序组编码与名称在未删除记录中的全局唯一性。
     *
     * <p>执行流程：步骤一 -> 查询未删除同编码记录（排除自身） -> 步骤二 -> 查询未删除同名称记录（排除自身） ->
     * 任一命中立即抛出 ALREADY_EXIST。</p>
     *
     * @param code      待校验编码
     * @param name      待校验名称
     * @param excludeId 需排除的当前记录主键（新增传 null）
     * @param action    日志操作描述
     */
    private void assertUniqueCodeAndName(String code, String name, Long excludeId, String action) {
        boolean codeExists = super.lambdaQuery()
                .select(ProcessGroupEntity::getId)
                .eq(ProcessGroupEntity::getCode, code)
                .ne(excludeId != null, ProcessGroupEntity::getId, excludeId)
                .exists();
        if (codeExists) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "工序组编码已存在", action, code);
        }
        boolean nameExists = super.lambdaQuery()
                .select(ProcessGroupEntity::getId)
                .eq(ProcessGroupEntity::getName, name)
                .ne(excludeId != null, ProcessGroupEntity::getId, excludeId)
                .exists();
        if (nameExists) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "工序组名称已存在", action, name);
        }
    }

    /**
     * 悲观锁定单条未删除工序组并核对乐观锁版本号。
     *
     * <p>执行流程：步骤一 -> 调用 selectForUpdate 锁定记录 -> 步骤二 -> 不存在抛出 DATA_NOT_EXIST ->
     * 步骤三 -> 版本不一致抛出 AUTHORIZATION_CONFLICT。</p>
     *
     * @param id              工序组主键 ID
     * @param expectedVersion 期望版本号
     * @param action          操作名称
     * @return 锁定的最新实体
     */
    private ProcessGroupEntity lockAndCheckVersion(Long id, Integer expectedVersion, String action) {
        ProcessGroupEntity current = super.baseMapper.selectForUpdate(id);
        if (current == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "工序组不存在", action, String.valueOf(id));
        }
        if (!Objects.equals(current.getVersion(), expectedVersion)) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "工序组数据已变更，请刷新后重试",
                    action, String.valueOf(id));
        }
        return current;
    }

    /**
     * 安全组装防泄露下拉展示标签（编码与名称按可见性拼接，均不可见时回退主键 ID）。
     *
     * <p>执行流程：步骤一 -> 过滤空白后拼接可见的编码与名称 -> 步骤二 -> 均为空时返回主键字符串。</p>
     *
     * @param id   记录主键
     * @param code 有查看权时的编码（无权传 null）
     * @param name 有查看权时的名称（无权传 null）
     * @return 安全展示标签
     */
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

    /**
     * 复制安全的变更日志查询条件并强制绑定业务类型与目标主键。
     *
     * <p>执行流程：步骤一 -> 拷贝客户端允许的分页与过滤条件 -> 步骤二 -> 覆盖写入固定业务类型与路径主键。</p>
     *
     * @param source       客户端传入查询参数
     * @param businessType 固定审计业务类型
     * @param targetDataId 固定路径主键
     * @return 安全日志查询参数
     */
    private DataChangeLogQueryDTO copySafeLogQuery(DataChangeLogQueryDTO source, int businessType, Long targetDataId) {
        DataChangeLogQueryDTO safe = new DataChangeLogQueryDTO();
        if (source != null) {
            safe.setPageNum(source.getPageNum());
            safe.setPageSize(source.getPageSize());
            safe.setSearchCount(source.getSearchCount());
            safe.setKeywords(source.getKeywords());
            safe.setOperatorUserId(source.getOperatorUserId());
            safe.setOperatorUserName(source.getOperatorUserName());
            safe.setChangeAction(source.getChangeAction());
            safe.setSourceType(source.getSourceType());
            safe.setStartDate(source.getStartDate());
            safe.setEndDate(source.getEndDate());
        }
        safe.setBusinessType(businessType);
        safe.setTargetDataId(targetDataId);
        return safe;
    }

    /**
     * 在当前事务真正提交后异步投递工序组数据变更审计事件。
     *
     * <p>执行流程：步骤一 -> 读取或补建当前请求审计上下文 -> 步骤二 -> 构造业务类型 406 的事件命令 ->
     * 步骤三 -> 活跃事务内注册 afterCommit 回调，事务回滚不投递。</p>
     *
     * @param targetId  工序组主键 ID
     * @param action    变更动作枚举
     * @param operation 中文操作说明
     * @param fields    字段变更明细列表
     */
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
                DataChangeLogBusinessTypeEnum.PROCESS_GROUP_VALUE,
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

    /**
     * 将二值整型标志格式化为中文导出文本。
     *
     * <p>执行流程：步骤一 -> 值为 1 返回“是”，其余返回“否”。</p>
     *
     * @param flag 二值整型标志
     * @return “是”或“否”
     */
    private String formatFlag(Integer flag) {
        return Objects.equals(flag, ProcessEnums.FLAG_YES) ? TEXT_YES : TEXT_NO;
    }

    /**
     * 将日期时间按平台标准格式转换为导出字符串。
     *
     * <p>执行流程：步骤一 -> 空值返回空串 -> 步骤二 -> 调用 DateUtil 按 YMD_HMS 格式化返回。</p>
     *
     * @param time 日期时间
     * @return 格式化后的时间字符串
     */
    private String formatDateTime(LocalDateTime time) {
        return time == null ? "" : DateUtil.format(time, DateFormatterEnum.YMD_HMS);
    }

    /**
     * 统一记录错误日志并构造业务异常。
     *
     * <p>执行流程：步骤一 -> 按统一错误码构造 BusinessException -> 步骤二 -> 按规范打印 error 日志后返回异常。</p>
     *
     * @param code      错误码枚举
     * @param message   面向用户的中文错误说明
     * @param operation 当前操作名称
     * @param keyValue  定位关键参数值
     * @return 待抛出的业务异常
     */
    private BusinessException businessError(UserErrorCode code, String message, String operation, String keyValue) {
        BusinessException exception = new BusinessException(code, message);
        log.error("{} - {}, target: {}", BIZ_NAME, operation, keyValue, exception);
        return exception;
    }
}
