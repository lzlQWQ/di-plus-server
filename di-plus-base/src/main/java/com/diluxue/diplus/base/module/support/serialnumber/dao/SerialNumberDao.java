package com.diluxue.diplus.base.module.support.serialnumber.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.module.support.serialnumber.domain.SerialNumberEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 单据序列号
 *
 * @author lzl
 * @date 2026-08-19
 */
@Mapper
public interface SerialNumberDao extends BaseMapper<SerialNumberEntity> {

    /**
     * 排他锁查询
     *
     * @param id
     * @return
     */
    SerialNumberEntity selectForUpdate(@Param("id") Integer id);

    /**
     * 更新上一次的 数值和时间
     *
     * @param id
     * @param lastNumber
     * @param lastTime
     */
    void updateLastNumberAndTime(@Param("id") Integer id, @Param("lastNumber") Long lastNumber, @Param("lastTime") LocalDateTime lastTime);

}
