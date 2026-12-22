package com.diluxue.diplus.boot.module.system.usergroup.service.impl;

import cn.hutool.core.util.DesensitizedUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.domain.EnableStatusUpdateDTO;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.enumeration.EnableStatusEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.diluxue.diplus.boot.module.system.usergroup.dao.UserGroupDao;
import com.diluxue.diplus.boot.module.system.usergroup.dao.UserGroupMemberDao;
import com.diluxue.diplus.boot.module.system.usergroup.domain.dto.UserGroupAddDTO;
import com.diluxue.diplus.boot.module.system.usergroup.domain.dto.UserGroupMemberAddDTO;
import com.diluxue.diplus.boot.module.system.usergroup.domain.dto.UserGroupUpdateDTO;
import com.diluxue.diplus.boot.module.system.usergroup.domain.dto.query.UserGroupMemberQueryDTO;
import com.diluxue.diplus.boot.module.system.usergroup.domain.dto.query.UserGroupQueryDTO;
import com.diluxue.diplus.boot.module.system.usergroup.domain.entity.UserGroupEntity;
import com.diluxue.diplus.boot.module.system.usergroup.domain.entity.UserGroupMemberEntity;
import com.diluxue.diplus.boot.module.system.usergroup.domain.vo.UserGroupMemberVO;
import com.diluxue.diplus.boot.module.system.usergroup.domain.vo.UserGroupVO;
import com.diluxue.diplus.boot.module.system.usergroup.service.UserGroupService;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 系统管理用户分组业务服务实现类。
 *
 * @author lzl
 * @since 2026/12/09
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class UserGroupServiceImpl extends ServiceImpl<UserGroupDao, UserGroupEntity> implements UserGroupService {

    /**
     * 新建分组未指定展示顺序时使用的默认排序值，确保数值越小越靠前。
     */
    private static final int DEFAULT_SORT_ORDER = 0;

    /**
     * 备注列非空约束使用的默认空字符串。
     */
    private static final String EMPTY_REMARK = "";

    /**
     * 分批按主键查询顾客账号的单批上限，控制单次 IN 子句长度。
     */
    private static final int USER_QUERY_BATCH_SIZE = 500;

    private final UserGroupMemberDao userGroupMemberDao;

    private final UserService userService;

    private final DataScopeResolver dataScopeResolver;

    /**
     * 仅更新用户分组启用状态，保留并发修改的其他字段。
     * 执行流程：步骤一 -> 校验平台身份，非平台人员直接拒绝 -> 步骤二 -> 按主键更新分组状态 ->
     * 步骤三 -> 未命中记录时抛出异常，否则记录成功日志。
     *
     * @param dto 记录标识和目标启用状态
     * @throws BusinessException 非平台人员操作或分组不存在时抛出
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(
            businessType = DataChangeLogBusinessTypeEnum.USER_GROUP_VALUE,
            action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#args[0].id",
            operation = "修改用户分组启用状态"
    )
    public void updateStatus(EnableStatusUpdateDTO dto) {
        // 仅允许平台工作人员调整分组状态。
        dataScopeResolver.requireAdmin();
        // 只承载分组标识和目标状态，保留分组名称、顺序与备注。
        UserGroupEntity entity = UserGroupEntity.builder().id(dto.getId()).status(dto.getStatus()).build();
        // 按主键更新并检查影响行数，已删除的分组不能返回操作成功。
        if (!super.updateById(entity)) {
            // 将未命中的更新转换成明确的业务错误。
            BusinessException exception = new BusinessException(UserErrorCode.DATA_NOT_EXIST, "用户分组不存在");
            // 记录操作对象，便于定位失效的列表项。
            log.error("#用户分组管理 - #修改启用状态失败, #id: {}", dto.getId(), exception);
            throw exception;
        }
        // 按主键追踪启停操作。
        log.info("#用户分组管理 - #修改启用状态成功, #id: {}", dto.getId());
    }

    /**
     * 分页查询系统用户分组列表及各组成员人数。
     *
     * 执行流程：步骤一 -> 校验当前操作人为平台工作人员 ->
     * 步骤二 -> 清理可选分组名称筛选条件的首尾空白 ->
     * 步骤三 -> 转换分页参数并调用持久层执行分页统计查询 ->
     * 步骤四 -> 封装统一分页结果返回。
     *
     * @param queryDTO 用户分组分页查询条件
     * @return 用户分组分页结果
     */
    @Override
    public PageResult<UserGroupVO> queryPage(UserGroupQueryDTO queryDTO) {
        // 仅允许平台工作人员访问系统管理用户分组列表
        dataScopeResolver.requireAdmin();
        // 标准化可选分组名称查询条件，纯空白时置空避免无效模糊匹配
        queryDTO.setGroupName(normalizeOptionalText(queryDTO.getGroupName()));
        // 转换分页参数为 MyBatis-Plus 分页对象
        Page<UserGroupVO> page = PageUtil.convert2PageQuery(queryDTO);
        // 查询当前页用户分组及成员总数
        List<UserGroupVO> records = super.baseMapper.selectAdminPage(page, queryDTO);
        // 封装统一分页响应结构返回
        return PageUtil.convert2PageResult(page, records);
    }

    /**
     * 查询所有启用状态的系统用户分组轻量下拉选项。
     *
     * 执行流程：步骤一 -> 校验当前操作人为平台工作人员 ->
     * 步骤二 -> 构造仅选择主键与名称的启用分组单表查询并按排序号升序、创建时间降序、主键降序查询 ->
     * 步骤三 -> 映射为轻量 SelectOptionVO 列表返回。
     *
     * @return 启用状态的用户分组下拉选项列表
     */
    @Override
    public List<SelectOptionVO> queryOptions() {
        // 仅允许平台工作人员读取用户分组下拉选项
        dataScopeResolver.requireAdmin();
        // 构造单表字段最小化查询条件，仅加载启用分组的主键与名称
        LambdaQueryWrapper<UserGroupEntity> wrapper = Wrappers.lambdaQuery(UserGroupEntity.class)
                .select(UserGroupEntity::getId, UserGroupEntity::getGroupName)
                .eq(UserGroupEntity::getStatus, EnableStatusEnum.ENABLED.getValue())
                .orderByAsc(UserGroupEntity::getSortOrder)
                .orderByDesc(UserGroupEntity::getCreateTime)
                .orderByDesc(UserGroupEntity::getId);
        // 执行单表启用分组查询
        List<UserGroupEntity> enabledGroups = super.list(wrapper);
        // 收集轻量选项列表，避免暴露无关领域字段
        List<SelectOptionVO> options = new ArrayList<>(enabledGroups.size());
        for (UserGroupEntity group : enabledGroups) {
            // 组装分组主键与名称选项
            options.add(new SelectOptionVO(group.getId(), group.getGroupName()));
        }
        return options;
    }

    /**
     * 新增系统用户分组。
     *
     * 执行流程：步骤一 -> 校验当前操作人为平台工作人员 ->
     * 步骤二 -> 规范化分组名称并校验全局重名唯一性；存在重名时记录错误日志并抛出业务异常 ->
     * 步骤三 -> 组装默认排序号、启用状态与非空备注并写入数据库，并发唯一键冲突时转化为业务异常 ->
     * 步骤四 -> 记录业务信息日志并返回新建分组主键。
     *
     * @param dto 新增分组请求参数
     * @return 新建分组主键
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(
            businessType = DataChangeLogBusinessTypeEnum.USER_GROUP_VALUE,
            action = DataChangeLogActionEnum.INSERT,
            targetDataId = "#result",
            operation = "新增用户分组"
    )
    public Long create(UserGroupAddDTO dto) {
        // 仅允许平台工作人员创建用户分组
        dataScopeResolver.requireAdmin();
        // 去除分组名称首尾空白，作为唯一性校验与落库规范值
        String normalizedName = dto.getGroupName().trim();
        // 校验分组名称全局唯一性，排除重名分组
        ensureGroupNameUnique(normalizedName, null);

        // 构造待落库的用户分组实体并填充可选字段默认值
        UserGroupEntity entity = UserGroupEntity.builder()
                .groupName(normalizedName)
                .remark(normalizeRemark(dto.getRemark()))
                .sortOrder(dto.getSortOrder() == null ? DEFAULT_SORT_ORDER : dto.getSortOrder())
                .status(dto.getStatus() == null ? EnableStatusEnum.ENABLED.getValue() : dto.getStatus())
                .build();
        try {
            // 插入用户分组记录，由框架自动生成雪花主键并填充审计字段
            super.save(entity);
        } catch (DuplicateKeyException duplicateKeyException) {
            // 并发同名提交触发数据库唯一键兜底时转化为明确业务异常
            BusinessException exception = new BusinessException(UserErrorCode.USER_GROUP_NAME_DUPLICATE);
            log.error("用户分组 - 新增分组触发唯一键冲突, groupName: {}", normalizedName, exception);
            throw exception;
        }
        // 记录新增用户分组成功日志
        log.info("用户分组 - 新增分组成功, groupId: {}", entity.getId());
        return entity.getId();
    }

    /**
     * 修改系统用户分组基础信息与启停状态。
     *
     * 执行流程：步骤一 -> 校验当前操作人为平台工作人员 ->
     * 步骤二 -> 核验目标分组存在，不存在时记录错误日志并抛出数据不存在异常 ->
     * 步骤三 -> 规范化分组名称并排除自身校验重名唯一性 ->
     * 步骤四 -> 构造待更新实体执行按主键更新，捕获并发唯一键冲突并记录操作日志。
     *
     * @param dto 修改分组请求参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(
            businessType = DataChangeLogBusinessTypeEnum.USER_GROUP_VALUE,
            action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#args[0].id",
            operation = "修改用户分组"
    )
    public void update(UserGroupUpdateDTO dto) {
        // 仅允许平台工作人员修改用户分组
        dataScopeResolver.requireAdmin();
        // 核验目标用户分组存在
        UserGroupEntity existing = requireGroupExists(dto.getId());
        // 去除分组名称首尾空白并排除自身校验重名
        String normalizedName = dto.getGroupName().trim();
        ensureGroupNameUnique(normalizedName, existing.getId());

        // 构造带主键的更新实体以触发审计字段自动填充，未传可选字段沿用原值
        UserGroupEntity updateEntity = UserGroupEntity.builder()
                .id(existing.getId())
                .groupName(normalizedName)
                .remark(dto.getRemark() == null ? EMPTY_REMARK : normalizeRemark(dto.getRemark()))
                .sortOrder(dto.getSortOrder() == null ? existing.getSortOrder() : dto.getSortOrder())
                .status(dto.getStatus() == null ? existing.getStatus() : dto.getStatus())
                .build();
        try {
            // 执行按主键更新用户分组信息
            super.updateById(updateEntity);
        } catch (DuplicateKeyException duplicateKeyException) {
            // 并发改名触发唯一键约束时转化为明确业务异常
            BusinessException exception = new BusinessException(UserErrorCode.USER_GROUP_NAME_DUPLICATE);
            log.error("用户分组 - 修改分组触发唯一键冲突, groupId: {}", existing.getId(), exception);
            throw exception;
        }
        // 记录修改用户分组成功日志
        log.info("用户分组 - 修改分组成功, groupId: {}", existing.getId());
    }

    /**
     * 删除空的用户分组。
     *
     * 执行流程：步骤一 -> 校验当前操作人为平台工作人员 ->
     * 步骤二 -> 核验目标分组存在 ->
     * 步骤三 -> 统计分组当前成员数，大于 0 时拒绝删除并抛出业务异常 ->
     * 步骤四 -> 执行分组物理删除并记录业务日志。
     *
     * @param id 待删除的用户分组主键
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(
            businessType = DataChangeLogBusinessTypeEnum.USER_GROUP_VALUE,
            action = DataChangeLogActionEnum.DELETE,
            targetDataId = "#args[0]",
            operation = "删除用户分组"
    )
    public void delete(Long id) {
        // 仅允许平台工作人员删除用户分组
        dataScopeResolver.requireAdmin();
        // 核验待删除分组存在
        requireGroupExists(id);

        // 构造按分组主键统计成员数的查询条件
        LambdaQueryWrapper<UserGroupMemberEntity> countWrapper = Wrappers.lambdaQuery(UserGroupMemberEntity.class)
                .eq(UserGroupMemberEntity::getUserGroupId, id);
        // 统计目标分组下的现存成员数，非空分组禁止删除
        long memberCount = userGroupMemberDao.selectCount(countWrapper);
        if (memberCount > 0) {
            BusinessException exception = new BusinessException(UserErrorCode.USER_GROUP_NOT_EMPTY);
            log.error("用户分组 - 非空分组禁止删除, groupId: {}", id, exception);
            throw exception;
        }
        // 物理删除空的用户分组记录
        super.removeById(id);
        // 记录删除用户分组成功日志
        log.info("用户分组 - 删除分组成功, groupId: {}", id);
    }

    /**
     * 按员工数据范围分页查询指定用户分组内的成员列表并对真实姓名与手机号脱敏。
     *
     * 执行流程：步骤一 -> 解析当前操作者的员工数据范围（同时核实真实管理端身份）并核验目标分组存在 ->
     * 步骤二 -> 清理可选检索关键词的首尾空白 ->
     * 步骤三 -> 调用成员持久层在员工别名 u 上限定范围执行分页查询 ->
     * 步骤四 -> 对结果中的真实姓名与手机号逐条脱敏并封装分页结果返回。
     *
     * @param groupId  目标用户分组主键
     * @param queryDTO 成员分页筛选条件
     * @return 脱敏后的分组成员分页结果
     */
    @Override
    public PageResult<UserGroupMemberVO> queryMemberPage(Long groupId, UserGroupMemberQueryDTO queryDTO) {
        // 解析用户管理数据权限范围并校验当前操作者有效身份
        ResolvedDataScope dataScope = dataScopeResolver.resolve(DataScopeTypeEnum.USER);
        // 核验目标分组存在
        requireGroupExists(groupId);
        // 标准化可选检索关键词
        queryDTO.setKeywords(normalizeOptionalText(queryDTO.getKeywords()));
        // 转换分页参数为 MyBatis-Plus 分页对象
        Page<UserGroupMemberVO> page = PageUtil.convert2PageQuery(queryDTO);
        // 执行限定员工数据范围的分组成员联表分页查询
        List<UserGroupMemberVO> records = userGroupMemberDao.selectMemberPage(page, groupId, queryDTO, dataScope);
        // 按安全规范对成员真实姓名与手机号进行响应脱敏
        maskMemberRecords(records);
        // 封装统一分页结果返回
        return PageUtil.convert2PageResult(page, records);
    }

    /**
     * 批量向指定用户分组添加有效 {@code USER} 域顾客成员，已入组用户幂等跳过。
     *
     * 执行流程：步骤一 -> 校验当前操作人为平台工作人员并核验目标分组存在 ->
     * 步骤二 -> 对传入用户主键列表保序去重 ->
     * 步骤三 -> 分批查询目标账号并严格校验全部为未删除、启用状态的 USER 域顾客账号；任一不合法即抛业务异常 ->
     * 步骤四 -> 查询当前分组已有目标成员集合，差集过滤后仅对未入组顾客落库（并发冲突幂等跳过） ->
     * 步骤五 -> 记录日志并返回本次实际新增人数。
     *
     * @param groupId 目标用户分组主键
     * @param dto     批量添加成员请求参数
     * @return 本次实际新增入组的成员数量
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int addMembers(Long groupId, UserGroupMemberAddDTO dto) {
        // 仅允许平台工作人员维护分组成员
        dataScopeResolver.requireAdmin();
        // 核验目标分组存在
        requireGroupExists(groupId);

        // 对请求中的顾客主键列表去重保序，避免同批重复插入
        Set<Long> targetUserIds = new LinkedHashSet<>(dto.getUserIds());
        // 按主键分批加载账号核心校验字段并建立映射
        Map<Long, UserEntity> userMap = loadUserValidationMap(targetUserIds);
        // 逐个核验所有目标账号均为未删除、启用的 USER 域顾客账号
        for (Long userId : targetUserIds) {
            UserEntity user = userMap.get(userId);
            if (!isEnabledCustomerAccount(user)) {
                BusinessException exception = new BusinessException(UserErrorCode.USER_GROUP_MEMBER_INVALID);
                log.error("用户分组 - 批量添加成员存在无效顾客账号, userId: {}", userId, exception);
                throw exception;
            }
        }

        // 查询当前分组中已存在的目标成员主键集合，实现重复加人幂等跳过
        Set<Long> existingMemberUserIds = loadExistingMemberUserIds(groupId, targetUserIds);
        // 本次实际新增写入的成员计数器，用于日志记录与接口结果返回
        int insertedCount = 0;
        for (Long userId : targetUserIds) {
            if (existingMemberUserIds.contains(userId)) {
                continue;
            }
            // 构造分组成员归属关系实体
            UserGroupMemberEntity member = UserGroupMemberEntity.builder()
                    .userGroupId(groupId)
                    .userId(userId)
                    .build();
            try {
                // 插入新分组成员关系记录
                userGroupMemberDao.insert(member);
                insertedCount++;
            } catch (DuplicateKeyException duplicateKeyException) {
                // 并发重复拉入同一用户时按幂等策略跳过不报错
                log.info("用户分组 - 并发添加成员命中唯一键幂等跳过, userId: {}", userId);
            }
        }
        // 记录批量添加成员完成日志
        log.info("用户分组 - 批量添加成员完成, groupId: {}", groupId);
        return insertedCount;
    }

    /**
     * 从指定用户分组移出单个成员。
     *
     * 执行流程：步骤一 -> 校验当前操作人为平台工作人员并核验目标分组存在 ->
     * 步骤二 -> 按分组主键与用户主键物理删除成员关系记录 ->
     * 步骤三 -> 记录移出成员业务日志。
     *
     * @param groupId 目标用户分组主键
     * @param userId  待移出的顾客账号主键
     */
    @Override
    public void removeMember(Long groupId, Long userId) {
        // 仅允许平台工作人员移出分组成员
        dataScopeResolver.requireAdmin();
        // 核验目标分组存在
        requireGroupExists(groupId);

        // 构造按分组主键与顾客主键定位成员关系的删除条件
        LambdaQueryWrapper<UserGroupMemberEntity> deleteWrapper = Wrappers.lambdaQuery(UserGroupMemberEntity.class)
                .eq(UserGroupMemberEntity::getUserGroupId, groupId)
                .eq(UserGroupMemberEntity::getUserId, userId);
        // 物理删除该成员归属关系
        userGroupMemberDao.delete(deleteWrapper);
        // 记录移出成员操作日志
        log.info("用户分组 - 移出分组成员完成, groupId: {}", groupId);
    }

    /**
     * 跨模块只读解析启用分组下的有效顾客账号主键集合。
     *
     * 执行流程：步骤一 -> 空集合直接返回空列表 ->
     * 步骤二 -> 校验分组主键不含空值并去重，批量查询分组状态；存在缺失或停用分组时抛出业务异常 ->
     * 步骤三 -> 查询全部目标分组关联的候选用户主键并去重保序，无成员时直接返回空列表 ->
     * 步骤四 -> 分批加载账号状态字段，过滤掉已删除、已停用或非 USER 域账号后保序返回。
     *
     * @param groupIds 目标用户分组主键列表
     * @return 有效 {@code USER} 域顾客账号主键去重列表
     */
    @Override
    public List<Long> resolveEnabledUserIds(List<Long> groupIds) {
        if (groupIds == null || groupIds.isEmpty()) {
            return List.of();
        }
        // 对传入分组主键去重保序并拦截非法空元素
        Set<Long> uniqueGroupIds = new LinkedHashSet<>();
        for (Long groupId : groupIds) {
            if (groupId == null) {
                BusinessException exception = new BusinessException(UserErrorCode.USER_GROUP_DISABLED);
                log.error("用户分组 - 解析分组有效成员包含空分组主键, groupCount: {}", groupIds.size(), exception);
                throw exception;
            }
            uniqueGroupIds.add(groupId);
        }

        // 查询全部传入分组的主键与启用状态
        LambdaQueryWrapper<UserGroupEntity> groupWrapper = Wrappers.lambdaQuery(UserGroupEntity.class)
                .select(UserGroupEntity::getId, UserGroupEntity::getStatus)
                .in(UserGroupEntity::getId, uniqueGroupIds);
        List<UserGroupEntity> groups = super.list(groupWrapper);
        // 校验每个目标分组均存在且处于启用状态
        if (groups.size() != uniqueGroupIds.size()) {
            BusinessException exception = new BusinessException(UserErrorCode.USER_GROUP_DISABLED);
            log.error("用户分组 - 解析有效成员命中不存在分组, requestedCount: {}", uniqueGroupIds.size(), exception);
            throw exception;
        }
        for (UserGroupEntity group : groups) {
            if (!EnableStatusEnum.ENABLED.equalsValue(group.getStatus())) {
                BusinessException exception = new BusinessException(UserErrorCode.USER_GROUP_DISABLED);
                log.error("用户分组 - 解析有效成员命中停用分组, groupId: {}", group.getId(), exception);
                throw exception;
            }
        }

        // 查询目标分组下全部成员关系的用户主键，按主键升序保证结果稳定
        LambdaQueryWrapper<UserGroupMemberEntity> memberWrapper = Wrappers.lambdaQuery(UserGroupMemberEntity.class)
                .select(UserGroupMemberEntity::getUserId)
                .in(UserGroupMemberEntity::getUserGroupId, uniqueGroupIds)
                .orderByAsc(UserGroupMemberEntity::getId);
        List<UserGroupMemberEntity> members = userGroupMemberDao.selectList(memberWrapper);
        if (members.isEmpty()) {
            return List.of();
        }

        // 按首次出现顺序去重归集全部候选顾客主键
        Set<Long> candidateUserIds = new LinkedHashSet<>(members.size());
        for (UserGroupMemberEntity member : members) {
            candidateUserIds.add(member.getUserId());
        }
        // 分批加载候选账号有效状态字段，过滤已删除、停用或非 USER 域账号
        Map<Long, UserEntity> userMap = loadUserValidationMap(candidateUserIds);
        // 收集通过有效性校验的顾客主键并保持去重顺序
        List<Long> validUserIds = new ArrayList<>(candidateUserIds.size());
        for (Long userId : candidateUserIds) {
            if (isEnabledCustomerAccount(userMap.get(userId))) {
                validUserIds.add(userId);
            }
        }
        return validUserIds;
    }

    /**
     * 核验目标用户分组存在并返回实体。
     *
     * 执行流程：步骤一 -> 按主键读取用户分组记录 ->
     * 步骤二 -> 记录不存在时打印错误日志并抛出数据不存在业务异常；存在时返回分组实体。
     *
     * @param groupId 用户分组主键
     * @return 已存在的用户分组实体
     */
    private UserGroupEntity requireGroupExists(Long groupId) {
        // 按主键读取目标用户分组实体
        UserGroupEntity group = super.getById(groupId);
        if (group == null) {
            BusinessException exception = new BusinessException(UserErrorCode.DATA_NOT_EXIST, "用户分组不存在");
            log.error("用户分组 - 目标分组不存在, groupId: {}", groupId, exception);
            throw exception;
        }
        return group;
    }

    /**
     * 校验规范化后的分组名称全局唯一。
     *
     * 执行流程：步骤一 -> 构造按分组名称精确匹配的条件（修改场景追加排除自身主键条件） ->
     * 步骤二 -> 统计同名分组数，大于 0 时打印错误日志并抛出重名业务异常。
     *
     * @param normalizedName 已去除首尾空白的分组名称
     * @param excludeId      修改场景需排除的自身分组主键，新增场景传 null
     */
    private void ensureGroupNameUnique(String normalizedName, Long excludeId) {
        // 构造分组名称重名计数查询条件
        LambdaQueryWrapper<UserGroupEntity> wrapper = Wrappers.lambdaQuery(UserGroupEntity.class)
                .eq(UserGroupEntity::getGroupName, normalizedName);
        if (excludeId != null) {
            // 修改分组时排除当前分组自身
            wrapper.ne(UserGroupEntity::getId, excludeId);
        }
        // 统计冲突同名分组数量
        long duplicateCount = super.count(wrapper);
        if (duplicateCount > 0) {
            BusinessException exception = new BusinessException(UserErrorCode.USER_GROUP_NAME_DUPLICATE);
            log.error("用户分组 - 分组名称重复, groupName: {}", normalizedName, exception);
            throw exception;
        }
    }

    /**
     * 分批按主键加载账号状态校验所需的最小字段集合并转为按主键索引的映射。
     *
     * 执行流程：步骤一 -> 将目标主键集合转为列表并按固定批大小切分 ->
     * 步骤二 -> 逐批通过 UserService 仅查询 id/accountDomain/disabledFlag/deleted 字段并写入映射 ->
     * 步骤三 -> 返回主键到账号实体的映射表。
     *
     * @param userIds 非空目标用户主键集合
     * @return 主键到账号最小字段实体的映射
     */
    private Map<Long, UserEntity> loadUserValidationMap(Collection<Long> userIds) {
        // 转换为支持按区间切分的列表，控制单次 IN 查询规模
        List<Long> idList = new ArrayList<>(userIds);
        // 按用户主键索引账号校验快照的结果映射
        Map<Long, UserEntity> resultMap = new HashMap<>(idList.size());
        // 当前批次起始下标，按固定批次步长向后推进直至遍历全部主键
        for (int start = 0; start < idList.size(); start += USER_QUERY_BATCH_SIZE) {
            // 当前批次结束下标（开区间），不超过列表总长度
            int end = Math.min(start + USER_QUERY_BATCH_SIZE, idList.size());
            // 截取当前批次的用户主键子列表
            List<Long> batchIds = idList.subList(start, end);
            // 仅选择账号有效性判定所需的最小字段集合
            LambdaQueryWrapper<UserEntity> wrapper = Wrappers.lambdaQuery(UserEntity.class)
                    .select(UserEntity::getId, UserEntity::getDisabledFlag, UserEntity::getDeleted)
                    .in(UserEntity::getId, batchIds);
            // 通过用户领域服务批量查询当前批次账号信息
            List<UserEntity> users = userService.list(wrapper);
            for (UserEntity user : users) {
                resultMap.put(user.getId(), user);
            }
        }
        return resultMap;
    }

    /**
     * 查询指定分组中已存在的目标成员主键集合。
     *
     * 执行流程：步骤一 -> 将目标用户主键按批大小切分 ->
     * 步骤二 -> 逐批查询当前分组内命中的成员记录并收集已入组用户主键返回。
     *
     * @param groupId       目标用户分组主键
     * @param targetUserIds 待核对的顾客主键集合
     * @return 当前分组内已存在的目标顾客主键集合
     */
    private Set<Long> loadExistingMemberUserIds(Long groupId, Collection<Long> targetUserIds) {
        // 转为列表用于分批构造 IN 条件
        List<Long> idList = new ArrayList<>(targetUserIds);
        // 收集当前分组已存在的目标用户主键
        Set<Long> existingIds = new HashSet<>();
        // 当前批次起始下标，按固定批次步长推进
        for (int start = 0; start < idList.size(); start += USER_QUERY_BATCH_SIZE) {
            // 当前批次结束下标（开区间）
            int end = Math.min(start + USER_QUERY_BATCH_SIZE, idList.size());
            // 截取当前批次待查用户主键
            List<Long> batchIds = idList.subList(start, end);
            // 构造仅查询 userId 列的条件包装器
            LambdaQueryWrapper<UserGroupMemberEntity> wrapper = Wrappers.lambdaQuery(UserGroupMemberEntity.class)
                    .select(UserGroupMemberEntity::getUserId)
                    .eq(UserGroupMemberEntity::getUserGroupId, groupId)
                    .in(UserGroupMemberEntity::getUserId, batchIds);
            // 查询当前批次已存在的成员记录
            List<UserGroupMemberEntity> existingMembers = userGroupMemberDao.selectList(wrapper);
            for (UserGroupMemberEntity member : existingMembers) {
                existingIds.add(member.getUserId());
            }
        }
        return existingIds;
    }

    /**
     * 判断目标账号是否为未删除、启用状态的 {@code USER} 域顾客账号。
     *
     * 执行流程：步骤一 -> 依次校验账号非空、账号域为 USER、未逻辑删除且未停用，全部满足返回 true。
     *
     * @param user 待校验的账号实体，可能为 null
     * @return true 表示为有效启用的顾客账号
     */
    private boolean isEnabledCustomerAccount(UserEntity user) {
        return user != null
                && DeletedEnum.NOT_DELETED.equalsValue(user.getDeleted())
                && Boolean.FALSE.equals(user.getDisabledFlag());
    }

    /**
     * 对分组成员视图列表中的真实姓名与手机号码执行统一脱敏。
     *
     * 执行流程：步骤一 -> 遍历成员列表 ->
     * 步骤二 -> 真实姓名非空白时按中文名脱敏，手机号非空白时按手机号脱敏。
     *
     * @param records 待脱敏的成员展示视图列表
     */
    private void maskMemberRecords(List<UserGroupMemberVO> records) {
        for (UserGroupMemberVO record : records) {
            // 对非空白真实姓名执行中文名脱敏
            if (record.getActualName() != null && !record.getActualName().isBlank()) {
                record.setActualName(DesensitizedUtil.chineseName(record.getActualName()));
            }
            // 对非空白手机号执行手机号中间四位掩码脱敏
            if (record.getPhone() != null && !record.getPhone().isBlank()) {
                record.setPhone(DesensitizedUtil.mobilePhone(record.getPhone()));
            }
        }
    }

    /**
     * 规范化可选筛选文本，去除首尾空白并在纯空白时返回 null。
     *
     * 执行流程：步骤一 -> 文本为空时返回 null -> 步骤二 -> 去除首尾空白后为空串返回 null，否则返回裁剪值。
     *
     * @param text 原始可选筛选文本
     * @return 规范化后的查询文本或 null
     */
    private String normalizeOptionalText(String text) {
        if (text == null) {
            return null;
        }
        // 裁剪首尾空白字符以消除无效空白筛选
        String trimmed = text.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    /**
     * 规范化备注说明，空值转为默认空字符串以符合数据库非空约束。
     *
     * 执行流程：步骤一 -> 备注为空时返回空字符串 -> 步骤二 -> 去除首尾空白后返回。
     *
     * @param remark 原始备注文本
     * @return 非空规范化备注字符串
     */
    private String normalizeRemark(String remark) {
        if (remark == null) {
            return EMPTY_REMARK;
        }
        // 裁剪备注首尾空白后落库
        return remark.trim();
    }
}
