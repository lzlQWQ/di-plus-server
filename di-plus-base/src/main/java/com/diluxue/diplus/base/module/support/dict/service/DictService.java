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
