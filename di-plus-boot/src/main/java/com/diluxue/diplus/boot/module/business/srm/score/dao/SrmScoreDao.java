package com.diluxue.diplus.boot.module.business.srm.score.dao;

import com.diluxue.diplus.boot.module.business.srm.score.domain.entity.SrmScoreEntity;
import java.util.List;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 分类评分结果读写。
 * @author Codex
 * @since 2026/12/29
 */
@Mapper
public interface SrmScoreDao extends BaseMapper<SrmScoreEntity> {
    /** 按固定顺序查询组合及身份信息，lock 仅供事务写入，来源异常返回 invalidReason。 */
    List<SrmScoreEntity> relations(@Param("ids") List<Long> ids, @Param("archive") Long archive, @Param("lock") boolean lock);

    /** 批量读取申请部门，拒绝使用客户端部门名称。 */
    String departmentName(@Param("id") Long id);

}
