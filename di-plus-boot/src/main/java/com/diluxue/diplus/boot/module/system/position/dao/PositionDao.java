package com.diluxue.diplus.boot.module.system.position.dao;

import java.util.List;
import com.diluxue.diplus.boot.module.system.position.domain.entity.PositionEntity;
import com.diluxue.diplus.boot.module.system.position.domain.dto.query.PositionQueryDTO;
import com.diluxue.diplus.boot.module.system.position.domain.vo.PositionVO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Component;

/**
 * 职务表 Dao
 *
 * @author lzl
 * @date 2026-08-19
 */

@Mapper
public interface PositionDao extends BaseMapper<PositionEntity> {

    /**
     * 分页 查询
     *
     * @param page
     * @param queryDTO
     * @return
     */
    List<PositionVO> queryPage(Page page, @Param("queryDTO") PositionQueryDTO queryDTO);


    /**
     * 查询
     * @param deleted
     * @return
     */
    List<PositionVO> queryList(@Param("deleted") Integer deleted);
}
