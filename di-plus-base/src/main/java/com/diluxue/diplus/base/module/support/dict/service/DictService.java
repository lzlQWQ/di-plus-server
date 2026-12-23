package com.diluxue.diplus.base.module.support.dict.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.StringUtil;
import com.diluxue.diplus.base.constant.CacheKeyConst;
import com.diluxue.diplus.base.module.support.dict.dao.DictDao;
import com.diluxue.diplus.base.module.support.dict.dao.DictDataDao;
import com.diluxue.diplus.base.module.support.dict.domain.entity.DictDataEntity;
import com.diluxue.diplus.base.module.support.dict.domain.entity.DictEntity;
import com.diluxue.diplus.base.module.support.dict.domain.dto.*;
import com.diluxue.diplus.base.module.support.dict.domain.dto.query.*;
import com.diluxue.diplus.base.module.support.dict.domain.vo.DictDataVO;
import com.diluxue.diplus.base.module.support.dict.domain.vo.DictVO;
import com.diluxue.diplus.base.module.support.dict.manager.DictManager;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CacheEvict;

/**
 * 数据字典 Service
 *
 * @author lzl
 * @date 2026-08-19
 */
public interface DictService extends IService<DictEntity> {

    /** 业务域在字典写事务内检查引用，支撑层不依赖具体业务表。 */
    interface ReferenceGuard {
        /** 校验指定字典项或整个分类能否退出使用，被引用时抛出业务异常。
         * @param code 字典编码
         * @param optionId 选项主键，为空表示整个分类
         */
        void checkRemoval(String code, Long optionId);
    }

    List<DictDataVO> getAll();

    List<DictVO> getAllDict();

    PageResult<DictVO> queryPage(DictQueryDTO queryDTO);

    String add(DictAddDTO addDTO);

    String updateDisabled(Long dictId);

    String update(DictUpdateDTO updateDTO);

    String batchDelete(List<Long> idList);

    String delete(Long dictId);

    List<DictDataVO> queryDictData(Long dictId);

    DictDataVO getDictData(String dictCode, String dataValue);

    String getDictDataLabel(String dictCode, String dataValue);

    String addDictData(DictDataAddDTO addDTO);

    String updateDictData(DictDataUpdateDTO updateDTO);

    String batchDeleteDictData(List<Long> idList);

    String deleteDictData(Long dictDataId);

    String updateDictDataDisabled(Long dictDataId);
}
