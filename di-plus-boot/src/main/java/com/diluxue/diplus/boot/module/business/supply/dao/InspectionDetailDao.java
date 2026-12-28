package com.diluxue.diplus.boot.module.business.supply.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.InspectionDetailEntity;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.AqlVO;
import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 仅从已授权的检验单读取明细。规则配置不属于业务单据。 */
@Mapper
public interface InspectionDetailDao extends BaseMapper<InspectionDetailEntity> {
    /** 仅选择送检日已生效且覆盖本次批量的最新发布版本。 */
    AqlVO versionRule(@Param("qty") int qty, @Param("sampling") String sampling,
                      @Param("quality") String quality, @Param("date") LocalDate date);

    /** 最多取两档，存在重叠时上层拒绝自动判定。 */
    List<AqlVO> matchRule(@Param("qty") int qty, @Param("sampling") String sampling,
                          @Param("quality") String quality);
}
