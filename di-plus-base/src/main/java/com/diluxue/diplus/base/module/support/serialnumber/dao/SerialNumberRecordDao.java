package com.diluxue.diplus.base.module.support.serialnumber.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.module.support.serialnumber.domain.SerialNumberRecordEntity;
import com.diluxue.diplus.base.module.support.serialnumber.domain.dto.query.SerialNumberRecordQueryDTO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

/**
 * 单据序列号 生成的记录
 *
 * @author lzl
 * @date 2026-08-19
 */
@Mapper
public interface SerialNumberRecordDao extends BaseMapper<SerialNumberRecordEntity> {

    /**
     * 根据 id和日期 查询 记录id
     *
     * @param serialNumberId
     * @param recordDate
     * @return
     */
    Long selectRecordIdBySerialNumberIdAndDate(@Param("serialNumberId") Integer serialNumberId, @Param("recordDate") String recordDate);

    /**
     * 更新记录
     *
     * @param serialNumberId
     * @param recordDate
     * @param lastNumber
     * @param count
     * @return
     */
    Long updateRecord(@Param("serialNumberId") Integer serialNumberId, @Param("recordDate") LocalDate recordDate, @Param("lastNumber") Long lastNumber, @Param("count") int count);

    /**
     * 分页查询记录
     *
     * @param page
     * @param queryDTO
     * @return
     */
    /**
     * queryPage 方法按资源条件执行数据访问。
     *
     * 执行流程：步骤一 -> 接收并校验业务参数 -> 步骤二 -> 调用数据访问或领域组件完成资源处理 -> 步骤三 -> 返回处理结果。
     *
     * @param page 业务请求参数
     * @param queryDTO 业务请求参数
     * @return 资源处理结果
     */
    List<SerialNumberRecordEntity> queryPage(Page page, @Param("queryDTO") SerialNumberRecordQueryDTO queryDTO);
}
