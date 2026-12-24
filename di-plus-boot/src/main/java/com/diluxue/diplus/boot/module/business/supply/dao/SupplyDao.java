package com.diluxue.diplus.boot.module.business.supply.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import java.math.BigDecimal;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 行锁和只供服务内部使用的跨部门占用合计。 */
@Mapper
public interface SupplyDao extends BaseMapper<SupplyRecord> {
    Long lock(@Param("id") Long id);
    Long lockLine(@Param("id") Long id, @Param("factory") Long factory);
    Long lockOrder(@Param("id") Long id);
    Long lockStyle(@Param("id") Long id);
    BigDecimal balance(@Param("id") Long id);
    List<SupplyRecord> children(@Param("id") Long id);
    List<SupplyRecord> reservations(@Param("purchase") Long purchase);
    List<SupplyRecord> offsets(@Param("ids") java.util.Set<Long> ids, @Param("lock") boolean lock);
    List<Long> warehouses(@Param("user") Long user);
    List<SupplyRecord> references(@Param("type") String type, @Param("parent") Long parent,
                                  @Param("id") Long id, @Param("search") String search);
    boolean usedOrder(@Param("id") Long id);
    boolean usedRecord(@Param("id") Long id);
    int event(@Param("id") Long id, @Param("row") SupplyRecord row, @Param("action") String action,
              @Param("delta") BigDecimal delta, @Param("user") Long user, @Param("time") java.time.LocalDateTime time);
    List<java.util.Map<String,Object>> history(@Param("id") Long id, @Param("lot") boolean lot);
}
