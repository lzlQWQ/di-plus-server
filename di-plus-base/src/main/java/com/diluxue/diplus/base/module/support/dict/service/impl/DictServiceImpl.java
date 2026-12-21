package com.diluxue.diplus.base.module.support.dict.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.annotation.Resource;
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
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.module.support.dict.service.DictService;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 数据字典 Service
 *
 * @author lzl
 * @date 2026-08-19
 */

@Service
public class DictServiceImpl extends ServiceImpl<DictDao, DictEntity> implements DictService {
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
     * 获取全部数据
     */
    public List<DictDataVO> getAll() {
        return dictDataDao.getAll();
    }

    /**
     * 获取所有字典
     */
    public List<DictVO> getAllDict() {
        List<DictEntity> dictEntityList = super.baseMapper.selectList(null).stream().filter(e -> !e.getDisabledFlag()).collect(Collectors.toList());
        return BeanUtil.copyList(dictEntityList, DictVO.class);
    }

    /**
     * 分页查询
     */
    public PageResult<DictVO> queryPage(DictQueryDTO queryDTO) {
        Page<?> page = PageUtil.convert2PageQuery(queryDTO);
        List<DictVO> list = super.baseMapper.queryPage(page, queryDTO);
        return PageUtil.convert2PageResult(page, list);
    }

    /**
     * 新增数据字典，并在编码唯一键已逻辑删除时恢复原记录。
     *
     * 执行流程：校验有效字典编码是否重复 -> 转换新增参数为实体 -> 按编码插入或恢复逻辑删除记录 -> 返回最终字典标识。
     *
     * @param addDTO 待新增的数据字典参数
     * @return 新增或恢复后的数据字典标识
     */
    public synchronized String add(DictAddDTO addDTO) {
        DictEntity existDictCode = super.baseMapper.selectByCode(addDTO.getDictCode());
        if (null != existDictCode) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "数据字典编码已经存在！");
        }

        DictEntity dictEntity = BeanUtil.copy(addDTO, DictEntity.class);
        // 为手写插入 SQL 显式生成主键，避免绕过 MyBatis-Plus 标准 insert 后主键为空。
        dictEntity.setId(snowflakeIdGenerator.nextLongId());
        // 按字典编码写入记录，并在历史逻辑删除记录存在时恢复该记录。
        super.baseMapper.insertOrRestore(dictEntity);
        // 重新读取有效记录，确保恢复旧行时返回数据库中真实存在的主键。
        DictEntity savedDict = super.baseMapper.selectByCode(addDTO.getDictCode());
        return String.valueOf(savedDict.getId());
    }

    /**
     * 禁用  启用
     */
    public String updateDisabled(Long dictId) {
        DictEntity dictEntity = super.baseMapper.selectById(dictId);
        if (dictEntity == null) {
            throw new BusinessException(UserErrorCode.DATA_NOT_EXIST, "数据不存在");
        }

        dictEntity.setDisabledFlag(!dictEntity.getDisabledFlag());
        super.baseMapper.updateById(dictEntity);
        return null;
    }

    /**
     * 更新
     */
    @CacheEvict(CacheKeyConst.Dict.DICT_DATA)
    public synchronized String update(DictUpdateDTO updateDTO) {
        DictEntity existDictCode = super.baseMapper.selectByCode(updateDTO.getDictCode());
        if (null != existDictCode && !existDictCode.getId().equals(updateDTO.getId())) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "数据字典编码已经存在！");
        }

        DictEntity dictEntity = BeanUtil.copy(updateDTO, DictEntity.class);
        super.baseMapper.updateById(dictEntity);
        return null;
    }

    /**
     * 批量删除
     */
    @CacheEvict(CacheKeyConst.Dict.DICT_DATA)
    public synchronized String batchDelete(List<Long> idList) {
        if (CollectionUtils.isEmpty(idList)) {
            return null;
        }

        super.baseMapper.deleteBatchIds(idList);
        return null;
    }

    /**
     * 单个删除
     */
    @CacheEvict(CacheKeyConst.Dict.DICT_DATA)
    public synchronized String delete(Long dictId) {
        if (null == dictId) {
            return null;
        }

        super.baseMapper.deleteById(dictId);
        return null;
    }


    // -------------- 字典数据 --------------------

    /**
     * 分页查询
     */
    public List<DictDataVO> queryDictData(Long dictId) {
        return dictDataDao.queryByDictId(dictId);
    }

    /**
     * 获取字典
     */

    public DictDataVO getDictData(String dictCode, String dataValue) {
        return dictManager.getDictData(dictCode, dataValue);
    }

    /**
     * 获取字典Label
     */
    public String getDictDataLabel(String dictCode, String dataValue) {
        DictDataVO dictData = getDictData(dictCode, dataValue);
        return dictData == null ? "" : dictData.getDataLabel();
    }

    /**
     * 添加
     */
    public synchronized String addDictData(DictDataAddDTO addDTO) {

        addDTO.setDataValue(StringUtil.trim(addDTO.getDataValue()));

        DictEntity dictEntity = super.baseMapper.selectById(addDTO.getDictId());
        if (null == dictEntity) {
            throw new BusinessException(UserErrorCode.DATA_NOT_EXIST, "数据字典不存在");
        }

        DictDataEntity existData = dictDataDao.selectByDictIdAndValue(addDTO.getDictId(), addDTO.getDataValue());
        if (null != existData) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "已存在相同value的数据");
        }

        DictDataEntity dictDataEntity = BeanUtil.copy(addDTO, DictDataEntity.class);
        dictDataDao.insert(dictDataEntity);
        return String.valueOf(dictDataEntity.getId());
    }

    /**
     * 更新
     */
    @CacheEvict(value = CacheKeyConst.Dict.DICT_DATA, key = "#updateDTO.dictCode + ':' + #updateDTO.dataValue")
    public synchronized String updateDictData(DictDataUpdateDTO updateDTO) {

        updateDTO.setDataValue(StringUtil.trim(updateDTO.getDataValue()));

        DictEntity dictEntity = super.baseMapper.selectById(updateDTO.getDictId());
        if (null == dictEntity) {
            throw new BusinessException(UserErrorCode.DATA_NOT_EXIST, "数据字典不存在");
        }

        DictDataEntity existData = dictDataDao.selectByDictIdAndValue(updateDTO.getDictId(), updateDTO.getDataValue());
        if (null != existData && !existData.getId().equals(updateDTO.getId())) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "已存在相同value的数据");
        }

        DictDataEntity dictDataEntity = BeanUtil.copy(updateDTO, DictDataEntity.class);
        dictDataDao.updateById(dictDataEntity);
        return null;
    }

    /**
     * 批量删除
     */
    public synchronized String batchDeleteDictData(List<Long> idList) {
        if (CollectionUtils.isEmpty(idList)) {
            return null;
        }
        // 清除缓存
        clearDictDataCache(idList);
        // 删除
        dictDataDao.deleteBatchIds(idList);
        return null;
    }

    /**
     * 单个删除
     */
    public synchronized String deleteDictData(Long dictDataId) {
        if (null == dictDataId) {
            return null;
        }
        // 清除缓存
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
     * 更新启用/禁用
     */
    public synchronized String updateDictDataDisabled(Long dictDataId) {
        DictDataEntity dictDataEntity = dictDataDao.selectById(dictDataId);
        if (dictDataEntity == null) {
            throw new BusinessException(UserErrorCode.DATA_NOT_EXIST, "数据不存在");
        }

        dictDataEntity.setDisabledFlag(!dictDataEntity.getDisabledFlag());
        dictDataDao.updateById(dictDataEntity);
        return null;
    }

}
