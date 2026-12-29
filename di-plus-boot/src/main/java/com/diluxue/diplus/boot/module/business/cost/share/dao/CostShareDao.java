package com.diluxue.diplus.boot.module.business.cost.share.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.cost.share.domain.entity.CostShareEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 成本分摊单持久化。 */
@Mapper
public interface CostShareDao extends BaseMapper<CostShareEntity> {
    /**
     * 结转和制证前锁定可操作的单据。
     * @param id 分摊单
     * @param dataScope 当前普通写入范围
     * @return 无权或不存在返回空
     */
    Long lock(@Param("id") Long id, @Param("dataScope") ResolvedDataScope dataScope);

    /**
     * 制单已锁定，跨部门检查是否仍有分摊，不输出单据信息。
     * @param id 制单
     * @return 是否占用，查询异常回滚
     */
    boolean mpsUsed(@Param("id") Long id);

    /**
     * 工资单已锁定，跨部门检查有效结转及草稿。
     * @param id 工资单
     * @return 是否占用，查询异常回滚
     */
    boolean wageUsed(@Param("id") Long id);
}
