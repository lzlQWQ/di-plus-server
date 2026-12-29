package com.diluxue.diplus.boot.module.business.notice.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.notice.domain.entity.NoticeDocument;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 领料通知记录持久层。所有操作先由服务层验证通知所属部门及仓库。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Mapper
public interface NoticeDao extends BaseMapper<NoticeDocument> {
    /** 锁定已确认可操作的通知。锁后必须按模块与当前授权重新读取。 */
    Long lock(@Param("id") Long id);

    /** 持有生产制单锁后，检查是否有通知使用该制单。 */
    boolean inUseByMps(@Param("id") Long id, @Param("deleting") boolean deleting);

    /** 持有对应生产或外协单头锁后阻止撤审、作废。删除还需要保护已作废通知的历史。 */
    boolean inUseBySource(@Param("type") String type, @Param("id") Long id, @Param("deleting") boolean deleting);

    /** 只返回占用标志，避免作废通知时披露其他部门单号。 */
    boolean activeTargets(@Param("id") Long id);

    /**
     * 在通知锁内检查余料盘点是否仍生效，不披露其他部门的盘点内容。
     * @param id 已关联的盘点记录键
     * @return 只有已删除或已作废的盘点单才可解除，丢失记录时保持阻断
     */
    boolean countReleased(@Param("id") Long id);
}
