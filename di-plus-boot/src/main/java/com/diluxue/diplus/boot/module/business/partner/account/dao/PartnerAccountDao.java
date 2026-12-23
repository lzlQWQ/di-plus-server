package com.diluxue.diplus.boot.module.business.partner.account.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.partner.account.domain.entity.PartnerAccountEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 往来单位收款账户数据访问接口。
 *
 * @author lzl
 * @since 2026/12/23
 */
@Mapper
public interface PartnerAccountDao extends BaseMapper<PartnerAccountEntity> {

    /**
     * 按所属档案 ID 与主键集合升序锁定有效收款账户行，用于批量更新、删除与启停前校验归属、版本和锁定状态。
     *
     * @param archiveId 所属往来单位档案 ID
     * @param ids       待锁定的收款账户主键 ID 列表（非空）
     * @return 按主键升序排列的已锁定有效收款账户列表
     */
    List<PartnerAccountEntity> lockRows(@Param("archiveId") Long archiveId, @Param("ids") List<Long> ids);

    /**
     * 按归属档案、旧版本号及本地维护约束条件执行单条收款账户逻辑删除。
     *
     * @param id              收款账户主键 ID
     * @param archiveId       所属档案 ID
     * @param expectedVersion 期望的旧版本号
     * @param updateBy        操作人用户 ID
     * @param updateTime      操作时间
     * @return 受影响行数，正常为 1
     */
    int logicDelete(@Param("id") Long id,
                    @Param("archiveId") Long archiveId,
                    @Param("expectedVersion") Integer expectedVersion,
                    @Param("updateBy") Long updateBy,
                    @Param("updateTime") LocalDateTime updateTime);

    /**
     * 按归属档案、前置状态、旧版本号及本地维护约束条件执行单条收款账户启停切换。
     *
     * @param target          承载目标主键、档案 ID、新状态、操作人与操作时间的实体
     * @param expectedStatus  要求的前置状态编码（启用要求 0，停用要求 1）
     * @param expectedVersion 期望的旧版本号
     * @return 受影响行数，正常为 1
     */
    int updateStatus(@Param("target") PartnerAccountEntity target,
                     @Param("expectedStatus") Integer expectedStatus,
                     @Param("expectedVersion") Integer expectedVersion);
}
