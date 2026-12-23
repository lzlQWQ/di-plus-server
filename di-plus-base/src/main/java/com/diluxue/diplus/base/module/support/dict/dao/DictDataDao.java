package com.diluxue.diplus.base.module.support.dict.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.module.support.dict.domain.entity.DictDataEntity;
import com.diluxue.diplus.base.module.support.dict.domain.vo.DictDataVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;

/**
 * 字典数据表 Dao
 *
 * @author lzl
 * @date 2026-08-19
 */

@Mapper
@Component
public interface DictDataDao extends BaseMapper<DictDataEntity> {

    List<DictDataVO> queryByDictId(@Param("dictId") Long dictId);

    List<DictDataVO> selectByDictDataIds(@Param("idList") Collection<Long> idList);

    DictDataEntity selectByDictIdAndValue(@Param("dictId") Long dictId, @Param("dataValue") String dataValue);

    List<DictDataVO> getAll();

    /**
     * 按字典目录主键与字典项主键锁定单条未删除字典项，供专管字典并发读写串行化使用。
     *
     * @param dictId 字典目录主键标识
     * @param id     字典项主键标识
     * @return 已加行锁的有效字典项实体；不存在或不属于该目录时返回 {@code null}
     */
    DictDataEntity lockItem(@Param("dictId") Long dictId, @Param("id") Long id);
    /** 在业务事务内锁定有效字典及选项，返回显示名称，失效时返回空。
     * @param code 所需字典编码
     * @param id 字典项主键
     * @return 选项名称或空
     */
    String lockActiveLabel(@Param("code") String code, @Param("id") Long id);
}
