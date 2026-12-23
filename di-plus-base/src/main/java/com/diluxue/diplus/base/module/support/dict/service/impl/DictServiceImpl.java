package com.diluxue.diplus.base.module.support.dict.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.StringUtil;
import com.diluxue.diplus.base.constant.CacheKeyConst;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.base.module.support.dict.dao.DictDao;
import com.diluxue.diplus.base.module.support.dict.dao.DictDataDao;
import com.diluxue.diplus.base.module.support.dict.domain.entity.DictDataEntity;
import com.diluxue.diplus.base.module.support.dict.domain.entity.DictEntity;
import com.diluxue.diplus.base.module.support.dict.domain.dto.*;
import com.diluxue.diplus.base.module.support.dict.domain.dto.query.*;
import com.diluxue.diplus.base.module.support.dict.domain.vo.DictDataVO;
import com.diluxue.diplus.base.module.support.dict.domain.vo.DictVO;
import com.diluxue.diplus.base.module.support.dict.manager.DictManager;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.beans.factory.ObjectProvider;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.module.support.dict.service.DictService;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 数据字典 Service
 *
 * @author lzl
 * @date 2026-08-19
 */
@Slf4j
@Service
public class DictServiceImpl extends ServiceImpl<DictDao, DictEntity> implements DictService {

    /** 字典分页表头筛选与排序白名单映射，与 DictQueryDTO.@PageParam.Headers 声明保持一致。 */
    private static final Map<String, SFunction<DictEntity, ?>> DICT_HEADER_COLUMNS = Map.of(
            "id", DictEntity::getId,
            "dictCode", DictEntity::getDictCode,
            "dictName", DictEntity::getDictName,
            "remark", DictEntity::getRemark,
            "disabledFlag", DictEntity::getDisabledFlag,
            "updateTime", DictEntity::getUpdateTime
    );

    @Resource
    private ObjectProvider<ReferenceGuard> referenceGuards;

    @Resource
    private DictDataDao dictDataDao;

    @Resource
    private CacheManager cacheManager;

    @Resource
    private DictManager dictManager;

    /** 为手写字典插入 SQL 生成符合工程配置的 Snowflake 主键。 */
    @Resource
    private SnowflakeIdGenerator snowflakeIdGenerator;

    /**
     * 获取全部普通字典项数据，自动隔离加工类型专管目录。
     *
     * <p>执行流程：步骤一 -> 查询全部有效字典项并读取专管目录标识 ->
     * 步骤二 -> 过滤专管字典编码及目录归属项后返回普通字典全量数据。</p>
     *
     * @return 不含专管隔离目录的全部普通字典项列表
     */
    public List<DictDataVO> getAll() {
        // 查询基础全量字典数据并解析专管目录主键，双重兜底过滤专管项
        List<DictDataVO> allItems = dictDataDao.getAll();
        Long isolatedDictId = resolveIsolatedDictId();
        return allItems.stream()
                .filter(item -> item != null
                        && !DictManager.isIsolatedDictCode(item.getDictCode())
                        && (isolatedDictId == null || !Objects.equals(isolatedDictId, item.getDictId())))
                .collect(Collectors.toList());
    }

    /**
     * 获取所有启用中的普通字典目录，自动排除专管隔离目录。
     *
     * <p>执行流程：步骤一 -> 读取全部有效字典目录 ->
     * 步骤二 -> 过滤已禁用目录与专管隔离目录后转换为视图列表返回。</p>
     *
     * @return 启用中的普通字典目录列表
     */
    public List<DictVO> getAllDict() {
        // 仅返回未禁用且不属于专管隔离目录的普通字典列表
        List<DictEntity> dictEntityList = super.baseMapper.selectList(null).stream()
                .filter(e -> !Boolean.TRUE.equals(e.getDisabledFlag())
                        && !DictManager.isIsolatedDictCode(e.getDictCode()))
                .collect(Collectors.toList());
        return BeanUtil.copyList(dictEntityList, DictVO.class);
    }

    /**
     * 分页查询普通字典目录，自动隔离加工类型专管目录以保证分页条数与总数准确。
     *
     * <p>执行流程：步骤一 -> 构造排除专管字典编码的 Lambda 查询并附加关键字与状态条件 ->
     * 步骤二 -> 应用表头筛选与排序白名单并追加默认创建时间、主键降序 ->
     * 步骤三 -> 执行分页查询并转换为 DictVO 分页结果返回。</p>
     *
     * @param queryDTO 字典分页与筛选参数
     * @return 不含专管隔离目录的字典分页结果
     */
    public PageResult<DictVO> queryPage(DictQueryDTO queryDTO) {
        // 构造排除专管目录编码的条件查询，确保 SQL 级计数与分页条数准确
        LambdaQueryWrapper<DictEntity> wrapper = Wrappers.lambdaQuery(DictEntity.class)
                .eq(DictEntity::getDeleted, 0)
                .ne(DictEntity::getDictCode, DictManager.PARTNER_FACTORY_TYPE_DICT_CODE);
        // 关键字同时匹配字典名称、编码和备注
        if (StringUtil.isNotBlank(queryDTO.getKeywords())) {
            String keyword = queryDTO.getKeywords().trim();
            wrapper.and(nested -> nested
                    .like(DictEntity::getDictName, keyword)
                    .or()
                    .like(DictEntity::getDictCode, keyword)
                    .or()
                    .like(DictEntity::getRemark, keyword));
        }
        // 按禁用状态精确过滤
        if (queryDTO.getDisabledFlag() != null) {
            wrapper.eq(DictEntity::getDisabledFlag, queryDTO.getDisabledFlag());
        }
        // 复用统一分页工具校验并应用表头筛选与排序，随后追加默认稳定排序
        PageUtil.applyHeaders(queryDTO, wrapper, DICT_HEADER_COLUMNS);
        wrapper.orderByDesc(DictEntity::getCreateTime, DictEntity::getId);

        // 执行分页查询并转换为标准分页结果对象
        Page<DictEntity> page = super.page(PageUtil.convert2PageQuery(queryDTO), wrapper);
        return PageUtil.convert2PageResult(page, page.getRecords(), DictVO.class);
    }

    /**
     * 新增数据字典，拦截专管隔离编码，并在编码唯一键已逻辑删除时恢复原记录。
     *
     * <p>执行流程：步骤一 -> 校验目标编码不属于专管隔离目录 ->
     * 步骤二 -> 校验有效字典编码是否重复 ->
     * 步骤三 -> 转换新增参数为实体并按编码插入或恢复逻辑删除记录 -> 返回最终字典标识。</p>
     *
     * @param addDTO 待新增的数据字典参数
     * @return 新增或恢复后的数据字典标识
     */
    public synchronized String add(DictAddDTO addDTO) {
        // 禁止通过通用字典入口新增或恢复专管隔离字典编码
        rejectIfIsolatedCode(addDTO.getDictCode(), "add");
        DictEntity existDictCode = super.baseMapper.selectByCode(addDTO.getDictCode());
        if (null != existDictCode) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "数据字典编码已经存在！");
        }

        DictEntity dictEntity = BeanUtil.copy(addDTO, DictEntity.class);
        // 为手写插入 SQL 显式生成主键，避免绕过 MyBatis-Plus 标准 insert 后主键为空。
        dictEntity.setId(snowflakeIdGenerator.nextLongId());
        // 自定义插入会显式写入状态，创建及恢复时按默认启用处理。
        dictEntity.setDisabledFlag(false);
        // 按字典编码写入记录，并在历史逻辑删除记录存在时恢复该记录。
        super.baseMapper.insertOrRestore(dictEntity);
        // 重新读取有效记录，确保恢复旧行时返回数据库中真实存在的主键。
        DictEntity savedDict = super.baseMapper.selectByCode(addDTO.getDictCode());
        return String.valueOf(savedDict.getId());
    }

    /**
     * 禁用或启用普通字典目录，禁止修改专管隔离目录状态。
     *
     * <p>执行流程：步骤一 -> 读取字典目录并核实存在 ->
     * 步骤二 -> 拦截专管隔离目录 -> 步骤三 -> 切换禁用标记并更新。</p>
     *
     * @param dictId 字典目录主键标识
     * @return 空结果
     */
    @Transactional(rollbackFor = Exception.class)
    public String updateDisabled(Long dictId) {
        DictEntity dictEntity = super.baseMapper.selectById(dictId);
        if (dictEntity == null) {
            throw new BusinessException(UserErrorCode.DATA_NOT_EXIST, "数据不存在");
        }
        // 禁止通过通用字典停用或启用专管隔离目录
        rejectIfIsolatedDict(dictEntity, "updateDisabled");

        // 先锁定原记录，引用校验失败时不得改变字典或清理缓存。
        if (!dictEntity.getDisabledFlag()) guardDictionary(dictId, null);
        dictEntity.setDisabledFlag(!dictEntity.getDisabledFlag());
        super.baseMapper.updateById(dictEntity);
        return null;
    }

    /**
     * 更新普通字典目录，同时校验原属目录与目标编码均非专管隔离目录。
     *
     * <p>执行流程：步骤一 -> 校验目标编码与原属目录均不属于专管隔离目录 ->
     * 步骤二 -> 校验编码唯一性 -> 步骤三 -> 执行目录更新。</p>
     *
     * @param updateDTO 字典更新参数
     * @return 空结果
     */
    @CacheEvict(CacheKeyConst.Dict.DICT_DATA)
    @Transactional(rollbackFor = Exception.class)
    public synchronized String update(DictUpdateDTO updateDTO) {
        // 同时核查目标编码与原属目录，防止改名专管目录或将普通目录改码为专管编码
        rejectIfIsolatedCode(updateDTO.getDictCode(), "update");
        // 先锁定原记录，引用校验失败时不得改变字典或清理缓存。
        guardDictionary(updateDTO.getId(), updateDTO.getDictCode());
        DictEntity existDictCode = super.baseMapper.selectByCode(updateDTO.getDictCode());
        if (null != existDictCode && !existDictCode.getId().equals(updateDTO.getId())) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "数据字典编码已经存在！");
        }

        DictEntity dictEntity = BeanUtil.copy(updateDTO, DictEntity.class);
        super.baseMapper.updateById(dictEntity);
        return null;
    }

    /**
     * 批量删除普通字典目录，批内混入专管隔离目录时整批拒绝。
     *
     * <p>执行流程：步骤一 -> 空集合直接返回 ->
     * 步骤二 -> 批量读取目标目录并核查均非专管隔离目录 -> 步骤三 -> 执行批量逻辑删除。</p>
     *
     * @param idList 待删除字典目录主键列表
     * @return 空结果
     */
    @CacheEvict(CacheKeyConst.Dict.DICT_DATA)
    @Transactional(rollbackFor = Exception.class)
    public synchronized String batchDelete(List<Long> idList) {
        if (CollectionUtils.isEmpty(idList)) {
            return null;
        }
        // 批量删除前核对全部目标，混入专管目录时整批拒绝不执行部分删除
        List<DictEntity> targets = super.baseMapper.selectBatchIds(idList);
        for (DictEntity target : targets) {
            rejectIfIsolatedDict(target, "batchDelete");
        }

        // 先锁定原记录，引用校验失败时不得改变字典或清理缓存。
        idList.stream().sorted().forEach(id -> guardDictionary(id, null));
        super.baseMapper.deleteBatchIds(idList);
        return null;
    }

    /**
     * 单个删除普通字典目录，禁止删除专管隔离目录。
     *
     * <p>执行流程：步骤一 -> 主键为空直接返回 ->
     * 步骤二 -> 查询目录并拦截专管隔离目录 -> 步骤三 -> 执行逻辑删除。</p>
     *
     * @param dictId 待删除字典目录主键标识
     * @return 空结果
     */
    @CacheEvict(CacheKeyConst.Dict.DICT_DATA)
    @Transactional(rollbackFor = Exception.class)
    public synchronized String delete(Long dictId) {
        if (null == dictId) {
            return null;
        }
        // 删除前校验目标字典非专管隔离目录
        DictEntity target = super.baseMapper.selectById(dictId);
        rejectIfIsolatedDict(target, "delete");

        // 先锁定原记录，引用校验失败时不得改变字典或清理缓存。
        guardDictionary(dictId, null);
        super.baseMapper.deleteById(dictId);
        return null;
    }


    // -------------- 字典数据 --------------------

    /**
     * 按目录主键查询普通字典项列表，禁止查询专管隔离目录数据。
     *
     * <p>执行流程：步骤一 -> 读取目标目录并拦截专管隔离目录 ->
     * 步骤二 -> 查询并返回该普通目录下的全部有效字典项。</p>
     *
     * @param dictId 字典目录主键标识
     * @return 普通字典项列表
     */
    public List<DictDataVO> queryDictData(Long dictId) {
        // 按目录主键核验，防止通过已知目录 ID 绕过通用字典列表直接读取专管数据
        if (dictId != null) {
            DictEntity dictEntity = super.baseMapper.selectById(dictId);
            rejectIfIsolatedDict(dictEntity, "queryDictData");
        }
        return dictDataDao.queryByDictId(dictId);
    }

    /**
     * 按编码与项值获取普通字典项，专管隔离字典直接返回空。
     *
     * <p>执行流程：步骤一 -> 命中专管隔离编码直接返回 null ->
     * 步骤二 -> 委托 DictManager 读取缓存或数据库。</p>
     *
     * @param dictCode  字典编码
     * @param dataValue 字典项值
     * @return 普通字典项视图；专管字典或不存在返回 {@code null}
     */
    public DictDataVO getDictData(String dictCode, String dataValue) {
        // 专管字典禁止通过通用取值接口读取，直接返回 null
        if (DictManager.isIsolatedDictCode(dictCode)) {
            return null;
        }
        return dictManager.getDictData(dictCode, dataValue);
    }

    /**
     * 获取普通字典项展示文案，专管隔离字典返回空串。
     *
     * <p>执行流程：步骤一 -> 调用受控 getDictData 读取字典项 ->
     * 步骤二 -> 不存在或被隔离时返回空串，否则返回展示标签。</p>
     *
     * @param dictCode  字典编码
     * @param dataValue 字典项值
     * @return 字典项标签或空串
     */
    public String getDictDataLabel(String dictCode, String dataValue) {
        DictDataVO dictData = getDictData(dictCode, dataValue);
        return dictData == null ? "" : dictData.getDataLabel();
    }

    /**
     * 添加普通字典项，禁止向专管隔离目录添加字典项。
     *
     * <p>执行流程：步骤一 -> 清理项值空白并核查目标目录存在且非专管隔离目录 ->
     * 步骤二 -> 校验同目录项值唯一 -> 步骤三 -> 插入字典项并返回主键。</p>
     *
     * @param addDTO 待新增字典项参数
     * @return 新增字典项主键字符串
     */
    public synchronized String addDictData(DictDataAddDTO addDTO) {

        addDTO.setDataValue(StringUtil.trim(addDTO.getDataValue()));

        DictEntity dictEntity = super.baseMapper.selectById(addDTO.getDictId());
        if (null == dictEntity) {
            throw new BusinessException(UserErrorCode.DATA_NOT_EXIST, "数据字典不存在");
        }
        // 禁止通过通用字典向专管隔离目录新增字典项
        rejectIfIsolatedDict(dictEntity, "addDictData");

        DictDataEntity existData = dictDataDao.selectByDictIdAndValue(addDTO.getDictId(), addDTO.getDataValue());
        if (null != existData) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "已存在相同value的数据");
        }

        DictDataEntity dictDataEntity = BeanUtil.copy(addDTO, DictDataEntity.class);
        dictDataDao.insert(dictDataEntity);
        return String.valueOf(dictDataEntity.getId());
    }

    /**
     * 更新普通字典项，同时校验原属目录、目标目录及请求字典编码均非专管隔离目录。
     *
     * <p>执行流程：步骤一 -> 校验请求字典编码与目标目录均非专管隔离目录 ->
     * 步骤二 -> 查原字典项并校验其原属目录非专管隔离目录 ->
     * 步骤三 -> 校验同目录项值唯一并执行更新。</p>
     *
     * @param updateDTO 字典项更新参数
     * @return 空结果
     */
    @CacheEvict(value = CacheKeyConst.Dict.DICT_DATA, key = "#updateDTO.dictCode + ':' + #updateDTO.dataValue")
    @Transactional(rollbackFor = Exception.class)
    public synchronized String updateDictData(DictDataUpdateDTO updateDTO) {

        updateDTO.setDataValue(StringUtil.trim(updateDTO.getDataValue()));
        // 校验请求体中的字典编码未指向专管目录
        rejectIfIsolatedCode(updateDTO.getDictCode(), "updateDictData");

        DictEntity dictEntity = super.baseMapper.selectById(updateDTO.getDictId());
        if (null == dictEntity) {
            throw new BusinessException(UserErrorCode.DATA_NOT_EXIST, "数据字典不存在");
        }
        // 校验目标目录非专管隔离目录
        rejectIfIsolatedDict(dictEntity, "updateDictData");

        // 核查原字典项当前所属目录，防止通过篡改 dictId 将专管字典项挪入普通目录修改
        DictDataEntity existingItem = dictDataDao.selectById(updateDTO.getId());
        if (existingItem != null && !Objects.equals(existingItem.getDictId(), dictEntity.getId())) {
            DictEntity originDict = super.baseMapper.selectById(existingItem.getDictId());
            rejectIfIsolatedDict(originDict, "updateDictData");
        }

        DictDataEntity existData = dictDataDao.selectByDictIdAndValue(updateDTO.getDictId(), updateDTO.getDataValue());
        if (null != existData && !existData.getId().equals(updateDTO.getId())) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "已存在相同value的数据");
        }

        // 先锁定原记录，引用校验失败时不得改变字典或清理缓存。
        guardOption(updateDTO.getId(), updateDTO);
        DictDataEntity dictDataEntity = BeanUtil.copy(updateDTO, DictDataEntity.class);
        dictDataDao.updateById(dictDataEntity);
        return null;
    }

    /**
     * 批量删除普通字典项，批内混入专管隔离目录项时整批拒绝。
     *
     * <p>执行流程：步骤一 -> 空集合直接返回 ->
     * 步骤二 -> 查全部目标字典项并校验其所属目录均非专管隔离目录 ->
     * 步骤三 -> 清除普通字典缓存并执行批量删除。</p>
     *
     * @param idList 待删除字典项主键列表
     * @return 空结果
     */
    @Transactional(rollbackFor = Exception.class)
    public synchronized String batchDeleteDictData(List<Long> idList) {
        if (CollectionUtils.isEmpty(idList)) {
            return null;
        }
        // 批量删除前逐项核实原属目录，任一项归属专管目录时整批拒绝
        rejectIfItemsBelongToIsolatedDict(idList, "batchDeleteDictData");
        // 清除缓存
        // 先锁定原记录，引用校验失败时不得改变字典或清理缓存。
        idList.stream().sorted().forEach(id -> guardOption(id, null));
        clearDictDataCache(idList);
        // 删除
        dictDataDao.deleteBatchIds(idList);
        return null;
    }

    /**
     * 单个删除普通字典项，禁止删除专管隔离目录项。
     *
     * <p>执行流程：步骤一 -> 主键为空直接返回 ->
     * 步骤二 -> 核实原属目录非专管隔离目录 ->
     * 步骤三 -> 清除缓存并执行删除。</p>
     *
     * @param dictDataId 待删除字典项主键标识
     * @return 空结果
     */
    @Transactional(rollbackFor = Exception.class)
    public synchronized String deleteDictData(Long dictDataId) {
        if (null == dictDataId) {
            return null;
        }
        // 删除前校验目标字典项原属目录非专管隔离目录
        rejectIfItemsBelongToIsolatedDict(Collections.singletonList(dictDataId), "deleteDictData");
        // 清除缓存
        // 先锁定原记录，引用校验失败时不得改变字典或清理缓存。
        guardOption(dictDataId, null);
        clearDictDataCache(Collections.singletonList(dictDataId));
        // 删除
        dictDataDao.deleteById(dictDataId);
        return null;
    }


    /**
     * 清空字典数据缓存
     */
    private void clearDictDataCache(List<Long> idList) {
        List<DictDataVO> dictDataList = dictDataDao.selectByDictDataIds(idList);
        Cache cache = cacheManager.getCache(CacheKeyConst.Dict.DICT_DATA);
        if (cache == null) {
            return;
        }

        for (DictDataVO dictDataVO : dictDataList) {
            // 按缓存写入时的 key 拼接规则（dictCode:dataValue）逐条清除，保证与 @Cacheable 的 SpEL 连接符一致
            cache.evict(dictDataVO.getDictCode() + ":" + dictDataVO.getDataValue());
        }
    }


    /**
     * 更新普通字典项启用或禁用状态，禁止停启用专管隔离目录项。
     *
     * <p>执行流程：步骤一 -> 读取字典项并核实存在 ->
     * 步骤二 -> 读取原属目录并拦截专管隔离目录 ->
     * 步骤三 -> 切换禁用状态并更新。</p>
     *
     * @param dictDataId 字典项主键标识
     * @return 空结果
     */
    @Transactional(rollbackFor = Exception.class)
    public synchronized String updateDictDataDisabled(Long dictDataId) {
        DictDataEntity dictDataEntity = dictDataDao.selectById(dictDataId);
        if (dictDataEntity == null) {
            throw new BusinessException(UserErrorCode.DATA_NOT_EXIST, "数据不存在");
        }
        // 校验字典项原属目录非专管隔离目录
        DictEntity originDict = super.baseMapper.selectById(dictDataEntity.getDictId());
        rejectIfIsolatedDict(originDict, "updateDictDataDisabled");

        // 先锁定原记录，引用校验失败时不得改变字典或清理缓存。
        if (!dictDataEntity.getDisabledFlag()) guardOption(dictDataId, null);
        dictDataEntity.setDisabledFlag(!dictDataEntity.getDisabledFlag());
        dictDataDao.updateById(dictDataEntity);
        return null;
    }

    /**
     * 解析当前库中加工类型专管目录主键，用于全量字典数据二次兜底过滤。
     *
     * <p>执行流程：步骤一 -> 按专管字典编码查询目录记录 ->
     * 步骤二 -> 存在则返回主键，未初始化时返回 null。</p>
     *
     * @return 专管目录主键或 {@code null}
     */
    private Long resolveIsolatedDictId() {
        DictEntity isolatedDict = super.baseMapper.selectByCode(DictManager.PARTNER_FACTORY_TYPE_DICT_CODE);
        return isolatedDict == null ? null : isolatedDict.getId();
    }

    /**
     * 校验字典编码不属于专管隔离目录，命中时记录错误日志并抛出无权异常。
     *
     * <p>执行流程：步骤一 -> 判定编码命中专管隔离常量时记录日志并抛出 NO_PERMISSION 异常。</p>
     *
     * @param dictCode 待核查字典编码
     * @param action   当前调用动作标识，用于日志定位
     */
    private void rejectIfIsolatedCode(String dictCode, String action) {
        if (DictManager.isIsolatedDictCode(dictCode)) {
            BusinessException exception = new BusinessException(
                    UserErrorCode.NO_PERMISSION, "加工类型字典为专管目录，请在加工厂档案入口维护");
            log.error("数据字典 - 拦截专管目录越权操作, action: {}", action, exception);
            throw exception;
        }
    }

    /**
     * 校验字典目录实体不属于专管隔离目录，命中时拒绝操作。
     *
     * <p>执行流程：步骤一 -> 实体非空时提取字典编码并委托 rejectIfIsolatedCode 校验。</p>
     *
     * @param dictEntity 待核查字典目录实体
     * @param action     当前调用动作标识
     */
    private void rejectIfIsolatedDict(DictEntity dictEntity, String action) {
        if (dictEntity != null) {
            rejectIfIsolatedCode(dictEntity.getDictCode(), action);
        }
    }

    /**
     * 批量校验字典项主键集合的原属目录均非专管隔离目录。
     *
     * <p>执行流程：步骤一 -> 批量查询目标字典项并收集去重后的原属目录 ID 集合 ->
     * 步骤二 -> 批量读取原属目录并逐个拦截专管隔离目录。</p>
     *
     * @param itemIds 待核查字典项主键列表
     * @param action  当前调用动作标识
     */
    private void rejectIfItemsBelongToIsolatedDict(List<Long> itemIds, String action) {
        // 先读取目标字典项实体，提取其真实所属目录主键集合
        List<DictDataEntity> items = dictDataDao.selectBatchIds(itemIds);
        if (CollectionUtils.isEmpty(items)) {
            return;
        }
        // 收集去重后的目录主键集合，单次批量读取所属目录
        Set<Long> dictIds = new HashSet<>();
        for (DictDataEntity item : items) {
            if (item != null && item.getDictId() != null) {
                dictIds.add(item.getDictId());
            }
        }
        if (dictIds.isEmpty()) {
            return;
        }
        // 核对每个原属目录，只要任一目录为专管隔离目录即整批拒绝
        List<DictEntity> dicts = super.baseMapper.selectBatchIds(dictIds);
        for (DictEntity dict : dicts) {
            rejectIfIsolatedDict(dict, action);
        }
    }

    /** 执行流程：锁定分类 -> 仅改名时放行 -> 移除或改编码时由业务域检查。 */
    private void guardDictionary(Long id, String nextCode) {
        // 当前读防止选择与删除同时提交。
        var row = super.lambdaQuery().select(DictEntity::getDictCode).eq(DictEntity::getId, id).last("FOR UPDATE").one();
        rejectIfIsolatedDict(row, nextCode == null ? "remove" : "update");
        if (row != null && !row.getDictCode().equals(nextCode)) {
            referenceGuards.orderedStream().forEach(guard -> guard.checkRemoval(row.getDictCode(), null));
        }
    }

    /** 执行流程：按主键锁定原选项 -> 跳过展示样式维护 -> 按真实分类检查依赖。 */
    private void guardOption(Long id, DictDataUpdateDTO next) {
        // 以原始分类为准，不接受请求中的字典编码作为引用依据。
        var row = dictDataDao.selectOne(Wrappers.lambdaQuery(DictDataEntity.class)
                .eq(DictDataEntity::getId, id).last("FOR UPDATE"));
        if (row == null || (next != null && row.getDictId().equals(next.getDictId())
                && row.getDataLabel().equals(next.getDataLabel()) && row.getDataValue().equals(next.getDataValue()))) return;
        // 只校验会改变既有业务含义的编辑、停用及删除。
        var dictionary = super.getById(row.getDictId());
        if (dictionary != null) referenceGuards.orderedStream().forEach(guard -> guard.checkRemoval(dictionary.getDictCode(), id));
    }
}
