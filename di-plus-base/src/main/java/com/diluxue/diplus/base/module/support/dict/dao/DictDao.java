package com.diluxue.diplus.base.module.support.dict.dao;

import java.util.List;

import com.diluxue.diplus.base.module.support.dict.domain.entity.DictEntity;
import com.diluxue.diplus.base.module.support.dict.domain.dto.query.DictQueryDTO;
import com.diluxue.diplus.base.module.support.dict.domain.vo.DictVO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Component;

/**
 * 数据字典 Dao
 *
 * @author lzl
 * @date 2026-08-19
 */

@Mapper
@Component
public interface DictDao extends BaseMapper<DictEntity> {

    /**
     * 分页 查询
     */
    List<DictVO> queryPage(Page page, @Param("queryDTO") DictQueryDTO queryDTO);

    /**
     * 根据 dictCode 去查询
     */
    DictEntity selectByCode(@Param("code") String code);

    /**
     * 按字典编码写入字典；已逻辑删除的同编码记录恢复为有效状态并覆盖当前配置。
     *
     * 执行流程：尝试插入字典 -> 编码唯一键冲突时更新既有记录的可编辑字段与删除标记 -> 返回数据库影响结果。
     *
     * @param dictEntity 待新增或恢复的字典实体
     */
    void insertOrRestore(DictEntity dictEntity);

}
