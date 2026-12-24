package com.diluxue.diplus.boot.module.business.partner.factory.service.impl;

import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.constant.CacheKeyConst;
import com.diluxue.diplus.base.module.support.dict.dao.DictDao;
import com.diluxue.diplus.base.module.support.dict.dao.DictDataDao;
import com.diluxue.diplus.base.module.support.dict.domain.entity.DictDataEntity;
import com.diluxue.diplus.base.module.support.dict.domain.entity.DictEntity;
import com.diluxue.diplus.base.module.support.dict.manager.DictManager;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.dao.PartnerArchiveDao;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.partner.factory.dao.PartnerFactoryTypeDao;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryTypeAddDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryTypeUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.entity.PartnerFactoryTypeEntity;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.vo.PartnerFactoryTypeVO;
import com.diluxue.diplus.boot.module.business.partner.factory.service.PartnerFactoryTypeService;
import com.diluxue.diplus.boot.module.business.process.outsource.dao.ProcessOutsourceDao;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 加工厂专管加工类型服务实现。
 *
 * <p>操作范围严格限定在专管字典目录 {@code partner_factory_type} 内，与通用字典彻底隔离；
 * 编辑与删除通过行锁配合可见原值比对实现并发冲突防护，删除前核对所有有效加工厂（含停用与多选非首位）的引用。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PartnerFactoryTypeServiceImpl implements PartnerFactoryTypeService {

    /** 字段权限标识：加工类型名称。 */
    private static final String FIELD_NAME = "name";

    /** 字段权限标识：排序号。 */
    private static final String FIELD_SORT_ORDER = "sortOrder";

    /** 字段权限标识：备注。 */
    private static final String FIELD_REMARK = "remark";

    /** 并发原值属性名：原名称。 */
    private static final String PROP_ORIGINAL_NAME = "originalName";

    /** 并发原值属性名：原排序号。 */
    private static final String PROP_ORIGINAL_SORT_ORDER = "originalSortOrder";

    /** 并发原值属性名：原备注。 */
    private static final String PROP_ORIGINAL_REMARK = "originalRemark";

    /** 删除端点允许提交的属性名白名单。 */
    private static final Set<String> DELETE_ALLOWED_FIELDS = Set.of(
            "id", PROP_ORIGINAL_NAME, PROP_ORIGINAL_SORT_ORDER, PROP_ORIGINAL_REMARK
    );

    private final DictDao dictDao;
    private final DictDataDao dictDataDao;
    private final PartnerFactoryTypeDao partnerFactoryTypeDao;
    private final PartnerArchiveDao partnerArchiveDao;
    private final ProcessOutsourceDao processOutsourceDao;
    private final FieldAccess fieldAccess;
    private final CacheManager cacheManager;

    /**
     * 查询专管字典目录 {@code partner_factory_type} 下全部有效加工类型列表。
     *
     * <p>执行流程：步骤一 -> 解析并校验专管字典目录存在且启用 ->
     * 步骤二 -> 按排序号升序、创建时间与主键降序查询启用中的字典项 ->
     * 步骤三 -> 映射为受控 PartnerFactoryTypeVO 列表返回。</p>
     *
     * @return 有序加工类型展示列表
     */
    @Override
    public List<PartnerFactoryTypeVO> queryList() {
        log.info("往来单位加工类型 - 查询列表, dictCode: {}", DictManager.PARTNER_FACTORY_TYPE_DICT_CODE);
        DictEntity dict = requireManagedDict("queryList");
        // 按排序号升序、创建时间与主键降序查询专管目录下的全部有效加工类型
        List<DictDataEntity> rows = dictDataDao.selectList(Wrappers.lambdaQuery(DictDataEntity.class)
                .eq(DictDataEntity::getDictId, dict.getId())
                .eq(DictDataEntity::getDisabledFlag, false)
                .orderByAsc(DictDataEntity::getSortOrder)
                .orderByDesc(DictDataEntity::getCreateTime, DictDataEntity::getId));

        List<PartnerFactoryTypeVO> result = new ArrayList<>(rows.size());
        for (DictDataEntity row : rows) {
            PartnerFactoryTypeVO vo = new PartnerFactoryTypeVO();
            vo.setId(row.getId());
            vo.setName(row.getDataLabel());
            vo.setSortOrder(row.getSortOrder());
            vo.setRemark(row.getRemark());
            vo.setCreateBy(row.getCreateBy());
            vo.setCreateTime(row.getCreateTime());
            vo.setUpdateBy(row.getUpdateBy());
            vo.setUpdateTime(row.getUpdateTime());
            result.add(vo);
        }
        auditUsers.fillAuditNames(result, "partnerFactoryType", false);
        return result;
    }

    /**
     * 在专管字典目录 {@code partner_factory_type} 下新增加工类型。
     *
     * <p>执行流程：步骤一 -> 校验入参并解析专管目录 ->
     * 步骤二 -> 规范化名称、排序默认值与备注，校验同目录无重名 ->
     * 步骤三 -> 复核会话、写入 dict_data、清理潜在旧缓存并返回主键。</p>
     *
     * @param input 经过字段权限过滤的新增请求参数
     * @return 新建加工类型主键 ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerFactoryTypeAddDTO input) {
        if (input == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "加工类型新增参数不能为空", "create", "null");
        }
        log.info("往来单位加工类型 - 新增加工类型, dictCode: {}", DictManager.PARTNER_FACTORY_TYPE_DICT_CODE);
        DictEntity dict = requireManagedDict("create");

        // 规范化加工类型名称、排序号默认值与可选备注
        String name = StringUtils.stripToNull(input.getName());
        if (name == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "加工类型名称不能为空", "create", "blank");
        }
        Integer sortOrder = input.getSortOrder() == null ? 0 : input.getSortOrder();
        String remark = StringUtils.stripToNull(input.getRemark());

        // 校验专管目录内加工类型名称与项值唯一
        rejectIfDuplicateName(dict.getId(), name, null, "create");

        // 构造固定归属专管目录的字典项实体，未开放单条停用，默认启用
        DictDataEntity entity = new DictDataEntity();
        entity.setDictId(dict.getId());
        entity.setDataValue(name);
        entity.setDataLabel(name);
        entity.setSortOrder(sortOrder);
        entity.setRemark(remark);
        entity.setDisabledFlag(false);

        // 写库前复核当前会话有效性
        RequestUtil.verifyCurrentSession();
        dictDataDao.insert(entity);
        evictDictCache(name);
        log.info("往来单位加工类型 - 新增加工类型成功, typeId: {}", entity.getId());
        return entity.getId();
    }

    /**
     * 锁定专管加工类型行、核对提交的可见原值并按字段权限更新变化字段。
     *
     * <p>执行流程：步骤一 -> 校验定位与专管目录 ->
     * 步骤二 -> 通过 lockItem 锁定目标行并校验存在与启用状态 ->
     * 步骤三 -> 校验当前账号可见原值匹配且未越权探测隐藏字段原值 ->
     * 步骤四 -> 调用 FieldAccess.merge 合并并校验本次变更，无变化直接返回 ->
     * 步骤五 -> 名称变更时查重，复核会话并更新目标列与缓存。</p>
     *
     * @param input 含主键、可见原值与待修改字段的更新参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerFactoryTypeUpdateDTO input) {
        if (input == null || input.getId() == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "加工类型定位不能为空", "update", "null");
        }
        log.info("往来单位加工类型 - 编辑加工类型, typeId: {}", input.getId());
        DictEntity dict = requireManagedDict("update");

        // 锁定专管目录下的目标有效字典项，防止并发编辑或与删除交错
        DictDataEntity current = lockManagedItem(dict.getId(), input.getId(), "update");
        // 字典项无版本号列：比对客户端提交的全部可见原值防止并发覆写
        verifyVisibleOriginalValues(current, input, "update");

        // 以最新锁定原值构造同类型更新 DTO，委托 FieldAccess.merge 执行受控合并与 Update 组校验
        PartnerFactoryTypeUpdateDTO original = buildOriginalUpdateDto(current);
        PartnerFactoryTypeUpdateDTO merged = fieldAccess.merge(original, input);

        // 规范化实际变化字段
        String nextName = normalizeChanged(current.getDataLabel(), merged.getName());
        Integer nextSortOrder = merged.getSortOrder();
        String nextRemark = normalizeChanged(current.getRemark(), merged.getRemark());

        if (nextName == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "加工类型名称不能为空", "update", String.valueOf(current.getId()));
        }
        if (nextSortOrder == null || nextSortOrder < 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "排序号不能为空且不能小于 0", "update", String.valueOf(current.getId()));
        }

        // 仅收集发生真实变化的列，无变化时不写库
        boolean nameChanged = !Objects.equals(current.getDataLabel(), nextName);
        boolean sortChanged = !Objects.equals(current.getSortOrder(), nextSortOrder);
        boolean remarkChanged = !Objects.equals(current.getRemark(), nextRemark);
        if (!nameChanged && !sortChanged && !remarkChanged) {
            return;
        }
        if (nameChanged) {
            rejectIfDuplicateName(dict.getId(), nextName, current.getId(), "update");
        }

        // 构造带实体更新以触发审计时间/操作人填充，可空 remark 通过 wrapper 显式置 NULL
        DictDataEntity patch = new DictDataEntity();
        LambdaUpdateWrapper<DictDataEntity> wrapper = Wrappers.lambdaUpdate(DictDataEntity.class)
                .eq(DictDataEntity::getId, current.getId())
                .eq(DictDataEntity::getDictId, dict.getId());
        if (nameChanged) {
            wrapper.set(DictDataEntity::getDataLabel, nextName);
            wrapper.set(DictDataEntity::getDataValue, nextName);
        }
        if (sortChanged) {
            wrapper.set(DictDataEntity::getSortOrder, nextSortOrder);
        }
        if (remarkChanged) {
            wrapper.set(DictDataEntity::getRemark, nextRemark);
        }
        patch.setUpdateBy(RequestUtil.getRequestUserId());
        patch.setUpdateTime(DateUtil.now());

        // 写库前复核当前会话并校验实际更新行数
        RequestUtil.verifyCurrentSession();
        int affected = dictDataDao.update(patch, wrapper);
        if (affected != 1) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "加工类型已变更，请刷新后重试",
                    "update", String.valueOf(current.getId()));
        }
        evictDictCache(current.getDataValue());
        if (nameChanged) {
            evictDictCache(nextName);
        }
        log.info("往来单位加工类型 - 编辑加工类型成功, typeId: {}", current.getId());
    }

    /**
     * 锁定专管加工类型行、校验可见原值并在无任何有效加工厂引用时执行逻辑删除。
     *
     * <p>执行流程：步骤一 -> 校验删除请求仅包含定位与可见原值，拒绝夹带变更字段 ->
     * 步骤二 -> 解析专管目录并锁行，核对提交的可见原值 ->
     * 步骤三 -> 核查 partner_factory_type 中所有有效加工厂引用（含停用与多选非首位），命中则拒删 ->
     * 步骤四 -> 复核会话、条件逻辑删除并清理潜在缓存。</p>
     *
     * @param input 仅含主键与可见原值的删除参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(PartnerFactoryTypeUpdateDTO input) {
        if (input == null || input.getId() == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "加工类型定位不能为空", "delete", "null");
        }
        // 删除端点拒绝夹带任何变更业务字段
        Set<String> submitted = RequestUtil.getSubmittedProperties(input);
        if (submitted != null) {
            for (String property : submitted) {
                if (!DELETE_ALLOWED_FIELDS.contains(property)) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "删除加工类型不支持提交字段：" + property,
                            "delete", String.valueOf(input.getId()));
                }
            }
        }
        if (input.getName() != null || input.getSortOrder() != null || input.getRemark() != null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "删除加工类型仅允许传入主键与原值参数",
                    "delete", String.valueOf(input.getId()));
        }
        log.info("往来单位加工类型 - 删除加工类型, typeId: {}", input.getId());

        DictEntity dict = requireManagedDict("delete");
        DictDataEntity current = lockManagedItem(dict.getId(), input.getId(), "delete");
        // 核对客户端提交的可见原值，防止删除已被他人改名的类型项
        verifyVisibleOriginalValues(current, input, "delete");

        // 检查 partner_factory_type 全部有效关联对应的未删除加工厂（含停用与多选非首位）
        if (hasActiveFactoryReferences(current.getId())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "该加工类型已被加工厂引用，无法删除",
                    "delete", String.valueOf(current.getId()));
        }
        // 核对未删除外发工序是否引用该加工类型字典项，防止外发工序引用悬空
        if (processOutsourceDao.existsByFactoryTypeId(current.getId())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "该加工类型已被外发工序引用，无法删除",
                    "delete", String.valueOf(current.getId()));
        }

        // 写库前复核当前会话并按目录与主键执行条件逻辑删除
        RequestUtil.verifyCurrentSession();
        int affected = dictDataDao.delete(Wrappers.<DictDataEntity>lambdaQuery()
                .eq(DictDataEntity::getId, current.getId())
                .eq(DictDataEntity::getDictId, dict.getId()));
        if (affected != 1) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "加工类型状态已变更，请刷新后重试",
                    "delete", String.valueOf(current.getId()));
        }
        evictDictCache(current.getDataValue());
        log.info("往来单位加工类型 - 删除加工类型成功, typeId: {}", current.getId());
    }

    /**
     * 按主键升序锁定并校验一组加工类型均属于专管目录的有效启用字典项，供加工厂档案写入与移动类型复用。
     *
     * <p>执行流程：步骤一 -> 空集合直接返回空列表 ->
     * 步骤二 -> 去重保序并按主键升序逐个调用 lockItem 加锁核对存在且未禁用 ->
     * 步骤三 -> 任一项不存在或不属于专管目录时抛出 DATA_NOT_EXIST，否则返回保序主键列表。</p>
     *
     * @param typeIds 待校验的加工类型主键集合
     * @return 按首次选择顺序去重后的有效加工类型主键列表
     */
    @Override
    public List<Long> lockAndValidateTypeIds(Collection<Long> typeIds) {
        if (typeIds == null || typeIds.isEmpty()) {
            return List.of();
        }
        // 按首次选择顺序去重，同时拦截空元素
        Set<Long> orderedUnique = new LinkedHashSet<>();
        for (Long typeId : typeIds) {
            if (typeId == null || typeId <= 0) {
                throw businessError(UserErrorCode.PARAM_ERROR, "加工类型 ID 必须为正数",
                        "lockAndValidateTypeIds", String.valueOf(typeId));
            }
            orderedUnique.add(typeId);
        }
        DictEntity dict = requireManagedDict("lockAndValidateTypeIds");
        // 按主键升序加锁，与删除加工类型共用行锁并防止多类型并发死锁
        List<Long> sortedForLock = new ArrayList<>(orderedUnique);
        sortedForLock.sort(Comparator.naturalOrder());
        for (Long typeId : sortedForLock) {
            lockManagedItem(dict.getId(), typeId, "lockAndValidateTypeIds");
        }
        return new ArrayList<>(orderedUnique);
    }

    /**
     * 读取并校验专管加工类型字典目录存在且处于启用状态。
     *
     * <p>执行流程：步骤一 -> 按固定专管编码查询目录 ->
     * 步骤二 -> 目录不存在或已停用时抛出 DATA_NOT_EXIST 异常。</p>
     *
     * @param action 当前业务操作标识
     * @return 有效的专管字典目录实体
     */
    private DictEntity requireManagedDict(String action) {
        DictEntity dict = dictDao.selectByCode(DictManager.PARTNER_FACTORY_TYPE_DICT_CODE);
        if (dict == null || Boolean.TRUE.equals(dict.getDisabledFlag())) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "加工类型字典目录未初始化或已停用",
                    action, DictManager.PARTNER_FACTORY_TYPE_DICT_CODE);
        }
        return dict;
    }

    /**
     * 锁定专管目录下的目标有效加工类型行并确认未禁用。
     *
     * <p>执行流程：步骤一 -> 调用 dictDataDao.lockItem 按目录与主键锁行 ->
     * 步骤二 -> 未命中或已禁用时抛出 DATA_NOT_EXIST。</p>
     *
     * @param dictId 专管字典目录主键
     * @param id     目标字典项主键
     * @param action 操作标识
     * @return 已锁定的有效字典项实体
     */
    private DictDataEntity lockManagedItem(Long dictId, Long id, String action) {
        DictDataEntity item = dictDataDao.lockItem(dictId, id);
        if (item == null || Boolean.TRUE.equals(item.getDisabledFlag())) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "加工类型不存在或已删除", action, String.valueOf(id));
        }
        return item;
    }

    /**
     * 核对客户端提交的可见字段原值与数据库最新锁定行一致，同时禁止提交无查看权字段原值探测隐藏值。
     *
     * <p>执行流程：步骤一 -> 逐项判断 name、sortOrder、remark 的实时查看权 ->
     * 步骤二 -> 无查看权却提交对应 originalXxx 时拒绝（NO_PERMISSION） ->
     * 步骤三 -> 有查看权时与锁定行当前值严格比对，任一项不匹配抛出 AUTHORIZATION_CONFLICT。</p>
     *
     * @param current 已锁定的数据库最新字典项
     * @param input   客户端请求参数
     * @param action  操作标识
     */
    private void verifyVisibleOriginalValues(DictDataEntity current, PartnerFactoryTypeUpdateDTO input, String action) {
        Set<String> submitted = RequestUtil.getSubmittedProperties(input);
        boolean canViewName = fieldAccess.canView(RESOURCE_FACTORY_TYPE, FIELD_NAME);
        boolean canViewSortOrder = fieldAccess.canView(RESOURCE_FACTORY_TYPE, FIELD_SORT_ORDER);
        boolean canViewRemark = fieldAccess.canView(RESOURCE_FACTORY_TYPE, FIELD_REMARK);

        // 拦截无查看权字段提交原值进行旁路探测
        if (!canViewName && hasOriginalProperty(submitted, PROP_ORIGINAL_NAME, input.getOriginalName())) {
            throw businessError(UserErrorCode.NO_PERMISSION, "无权提交未授权字段的原值", action, String.valueOf(current.getId()));
        }
        if (!canViewSortOrder && hasOriginalProperty(submitted, PROP_ORIGINAL_SORT_ORDER, input.getOriginalSortOrder())) {
            throw businessError(UserErrorCode.NO_PERMISSION, "无权提交未授权字段的原值", action, String.valueOf(current.getId()));
        }
        if (!canViewRemark && hasOriginalProperty(submitted, PROP_ORIGINAL_REMARK, input.getOriginalRemark())) {
            throw businessError(UserErrorCode.NO_PERMISSION, "无权提交未授权字段的原值", action, String.valueOf(current.getId()));
        }

        // 有查看权的字段逐项比对原值，任一项变化即判定并发冲突（30038）
        if (canViewName) {
            String expectedName = StringUtils.stripToNull(input.getOriginalName());
            String actualName = StringUtils.stripToNull(current.getDataLabel());
            if (!Objects.equals(actualName, expectedName)) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "加工类型已变更，请刷新后重试",
                        action, String.valueOf(current.getId()));
            }
        }
        if (canViewSortOrder) {
            if (!Objects.equals(current.getSortOrder(), input.getOriginalSortOrder())) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "加工类型已变更，请刷新后重试",
                        action, String.valueOf(current.getId()));
            }
        }
        if (canViewRemark) {
            String expectedRemark = StringUtils.stripToNull(input.getOriginalRemark());
            String actualRemark = StringUtils.stripToNull(current.getRemark());
            if (!Objects.equals(actualRemark, expectedRemark)) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "加工类型已变更，请刷新后重试",
                        action, String.valueOf(current.getId()));
            }
        }
    }

    /**
     * 判断请求是否提交了指定原值核对属性（兼顾 HTTP 提交集与直接 Java 构造调用）。
     *
     * <p>执行流程：步骤一 -> 存在提交属性集时检查是否包含属性名；否则检查属性值是否非空。</p>
     *
     * @param submitted    绑定阶段记录的已提交属性集合，可为空
     * @param propertyName 目标原值属性名
     * @param value        当前属性绑定值
     * @return 已提交返回 {@code true}
     */
    private boolean hasOriginalProperty(Set<String> submitted, String propertyName, Object value) {
        if (submitted != null) {
            return submitted.contains(propertyName);
        }
        return value != null;
    }

    /**
     * 校验专管目录内不存在同名称或同项值的其他有效加工类型。
     *
     * <p>执行流程：步骤一 -> 查询同目录下命中 dataLabel 或 dataValue 的有效记录（排除自身） ->
     * 步骤二 -> 计数大于 0 时抛出 ALREADY_EXIST 异常。</p>
     *
     * @param dictId    专管字典目录主键
     * @param name      规范化后的加工类型名称
     * @param excludeId 编辑时排除的自身主键；新增传 {@code null}
     * @param action    操作标识
     */
    private void rejectIfDuplicateName(Long dictId, String name, Long excludeId, String action) {
        Long count = dictDataDao.selectCount(Wrappers.lambdaQuery(DictDataEntity.class)
                .eq(DictDataEntity::getDictId, dictId)
                .ne(excludeId != null, DictDataEntity::getId, excludeId)
                .and(nested -> nested
                        .eq(DictDataEntity::getDataLabel, name)
                        .or()
                        .eq(DictDataEntity::getDataValue, name)));
        if (count != null && count > 0) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "加工类型名称已存在", action, String.valueOf(excludeId));
        }
    }

    /**
     * 检查目标加工类型是否被任一有效加工厂档案引用（覆盖停用工厂与多选非首位）。
     *
     * <p>执行流程：步骤一 -> 查询 partner_factory_type 中绑定该 typeId 的全部有效关联行（不限 sortOrder） ->
     * 步骤二 -> 无关联直接返回 false；有关联则查询 partner_archive 中归属加工厂身份且未删除的档案计数（不限 status） ->
     * 步骤三 -> 计数大于 0 返回 true。</p>
     *
     * @param typeId 加工类型主键 ID
     * @return 存在有效加工厂引用返回 {@code true}
     */
    private boolean hasActiveFactoryReferences(Long typeId) {
        // 查询所有有效加工厂类型关联记录（不限制 sort_order，覆盖多选第二项及之后）
        List<PartnerFactoryTypeEntity> relations = partnerFactoryTypeDao.selectList(
                Wrappers.<PartnerFactoryTypeEntity>lambdaQuery()
                        .select(PartnerFactoryTypeEntity::getFactoryId)
                        .eq(PartnerFactoryTypeEntity::getTypeId, typeId));
        if (relations == null || relations.isEmpty()) {
            return false;
        }
        Set<Long> factoryIds = new LinkedHashSet<>();
        for (PartnerFactoryTypeEntity relation : relations) {
            if (relation.getFactoryId() != null) {
                factoryIds.add(relation.getFactoryId());
            }
        }
        if (factoryIds.isEmpty()) {
            return false;
        }
        // 核对关联档案是否仍为未删除的有效加工厂档案（不限 status，停用工厂同样阻断删除）
        Long activeFactoryCount = partnerArchiveDao.selectCount(
                Wrappers.<PartnerArchiveEntity>lambdaQuery()
                        .eq(PartnerArchiveEntity::getArchiveType, PartnerArchiveEnum.FACTORY.getValue())
                        .in(PartnerArchiveEntity::getId, factoryIds));
        return activeFactoryCount != null && activeFactoryCount > 0;
    }

    /**
     * 由已锁定字典项构造同类型原值更新 DTO，供 {@link FieldAccess#merge} 使用。
     *
     * <p>执行流程：步骤一 -> 创建 PartnerFactoryTypeUpdateDTO 并复制主键、名称、排序号与备注后返回。</p>
     *
     * @param current 已锁定的最新字典项实体
     * @return 填充数据库原值的更新 DTO
     */
    private PartnerFactoryTypeUpdateDTO buildOriginalUpdateDto(DictDataEntity current) {
        PartnerFactoryTypeUpdateDTO original = new PartnerFactoryTypeUpdateDTO();
        original.setId(current.getId());
        original.setName(current.getDataLabel());
        original.setSortOrder(current.getSortOrder());
        original.setRemark(current.getRemark());
        return original;
    }

    /**
     * 仅对相对原值发生变化的文本执行去首尾空白与空串转 null 规范化。
     *
     * <p>执行流程：步骤一 -> 与原值相等原样返回，否则返回 stripToNull 结果。</p>
     *
     * @param original  数据库原值
     * @param candidate 合并后候选值
     * @return 归一化后的目标值
     */
    private String normalizeChanged(String original, String candidate) {
        if (Objects.equals(original, candidate)) {
            return original;
        }
        return StringUtils.stripToNull(candidate);
    }

    /**
     * 清理通用字典缓存区中可能残留的专管字典项键，保证缓存状态彻底一致。
     *
     * <p>执行流程：步骤一 -> 缓存管理器或字典项值为空时返回 ->
     * 步骤二 -> 获取 DICT_DATA 缓存并移除对应专管字典键。</p>
     *
     * @param dataValue 字典项值
     */
    private void evictDictCache(String dataValue) {
        if (cacheManager == null || StringUtils.isBlank(dataValue)) {
            return;
        }
        Cache cache = cacheManager.getCache(CacheKeyConst.Dict.DICT_DATA);
        if (cache != null) {
            cache.evict(DictManager.PARTNER_FACTORY_TYPE_DICT_CODE + ":" + dataValue);
        }
    }

    /**
     * 统一按日志规范打印错误日志并构造业务异常，确保不输出受控字段值。
     *
     * <p>执行流程：步骤一 -> 构造 BusinessException ->
     * 步骤二 -> 记录 error 日志并返回异常。</p>
     *
     * @param errorCode 错误码
     * @param message   可公开提示文案
     * @param action    操作标识
     * @param keyValue  单个定位参数值
     * @return 待抛出的业务异常
     */
    private BusinessException businessError(UserErrorCode errorCode, String message, String action, String keyValue) {
        BusinessException exception = new BusinessException(errorCode, message);
        log.error("往来单位加工类型 - {}, target: {}", action, keyValue, exception);
        return exception;
    }
    /** 按业务字段授权批量装配审计姓名。 */
    private final UserService auditUsers;
}
