package com.diluxue.diplus.base.module.support.heartbeat;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.module.support.heartbeat.domain.HeartBeatRecordEntity;
import com.diluxue.diplus.base.module.support.heartbeat.domain.dto.query.HeartBeatRecordQueryDTO;
import com.diluxue.diplus.base.module.support.heartbeat.domain.HeartBeatRecordVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 心跳记录
 *
 * @author lzl
 * @date 2026-08-19
 */
@Mapper
public interface HeartBeatRecordDao extends BaseMapper<HeartBeatRecordEntity> {

    /**
     * 更新心跳日志
     *
     * @param id
     * @param heartBeatTime
     */
    void updateHeartBeatTimeById(@Param("id") Long id, @Param("heartBeatTime") LocalDateTime heartBeatTime);

    /**
     * 查询心跳日志
     *
     * @param heartBeatRecordEntity
     * @return
     */
    HeartBeatRecordEntity query(HeartBeatRecordEntity heartBeatRecordEntity);

    /**
     * 分页查询
     * @param heartBeatRecordQueryDTO
     * @return
     */
    /**
     * queryPage 方法按资源条件执行数据访问。
     *
     * 执行流程：步骤一 -> 接收并校验业务参数 -> 步骤二 -> 调用数据访问或领域组件完成资源处理 -> 步骤三 -> 返回处理结果。
     *
     * @param page 业务请求参数
     * @param heartBeatRecordQueryDTO 业务请求参数
     * @return 资源处理结果
     */
    List<HeartBeatRecordVO> queryPage(Page page, @Param("query") HeartBeatRecordQueryDTO heartBeatRecordQueryDTO);
}
