package com.diluxue.diplus.boot.module.business.srm.profile.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.entity.ProfileEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import java.util.Collection;
import java.util.List;

/**
 * 供方准入档案、分类及影响范围联查。
 * @author DiPlus
 * @since 2026/12/29
 */
@Mapper
public interface ProfileDao extends BaseMapper<ProfileEntity> {
    /** 分类路径先按 ID 联查，再与准入类型逐项核对。 */
    record Category(Long id, String mainName, String path) {}

    /** 单页有效组合数。 */
    record Impact(Long archiveId, Integer quantity) {}

    /** 同时读取目录最新路径与启用状态，审批时重新比对申请快照。 */
    @Select("""
            <script>
            SELECT id, main_name, CONCAT_WS(' / ',main_name,first_name,name) AS path
            FROM partner_srm_category WHERE enabled=1 AND id IN
            <foreach collection="ids" item="id" open="(" close=")" separator=",">#{id}</foreach>
            ORDER BY id FOR UPDATE
            </script>
            """)
    List<Category> categories(@Param("ids") Collection<Long> ids);

    /** 仅汇总当前已获准访问的公司档案，不统计已解除组合。 */
    @Select("""
            <script>
            SELECT archive_id, COUNT(*) AS quantity FROM partner_srm_relation WHERE enabled=1 AND archive_id IN
            <foreach collection="ids" item="id" open="(" close=")" separator=",">#{id}</foreach>
            GROUP BY archive_id
            </script>
            """)
    List<Impact> impacts(@Param("ids") Collection<Long> ids);
}
