package com.diluxue.diplus.boot.module.business.personnel.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.personnel.domain.entity.CapacityEntity;
import java.util.Collection;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 班组日人力范围内锁定。 */
@Mapper
public interface CapacityDao extends BaseMapper<CapacityEntity> {
    /**
     * 按主键递增加锁，范围外记录不返回。
     * @param ids 受业务层限制的主键
     * @param dataScope 服务端解析的部门和本人范围
     * @return 范围内的最新记录，调用方检查是否完整
     */
    List<CapacityEntity> lock(@Param("ids") Collection<Long> ids, @Param("dataScope") ResolvedDataScope dataScope);
}
