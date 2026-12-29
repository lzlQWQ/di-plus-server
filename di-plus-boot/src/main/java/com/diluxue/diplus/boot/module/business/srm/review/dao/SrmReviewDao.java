package com.diluxue.diplus.boot.module.business.srm.review.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.srm.review.domain.entity.SrmReviewEntity;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 评估组合状态与中心进度联查，内部接口只接收已授权的任务键或系统事件。
 * @author Codex
 * @since 2026/12/29
 */
@Mapper
public interface SrmReviewDao extends BaseMapper<SrmReviewEntity> {

    /** 按组合串行化任务和评分流转，缺失返回空，锁失败抛出异常。 @param relationId 组合键 @return 组合键 */
    Long lockRelation(@Param("relationId") Long relationId);

    /** 锁定后取本期业务依据。 @param relationId 组合键 @return 组合与有效接收人，缺失返回空 */
    SrmReviewEntity source(@Param("relationId") Long relationId);

    /** 分批补扫正式组合。 @param cursor 已扫描上界 @return 后续组合键，数据库错误抛出 */
    List<Long> candidates(@Param("cursor") long cursor);

    /** 仅返回本页任务在审状态与双中心进度。 @param ids 有权任务键 @return 逐行状态，数据库错误抛出 */
    List<SrmReviewEntity> progress(@Param("ids") List<Long> ids);

    /** 在独立通知事务中原子认领，按接收人和任务版本推进。 @param row 当前提醒 @param stage 提醒阶段 @param failed 是否失败 @return 影响行数，0 表示已变更或已发送 */
    int markNotice(@Param("row") SrmReviewEntity row, @Param("stage") int stage, @Param("failed") boolean failed);
}
