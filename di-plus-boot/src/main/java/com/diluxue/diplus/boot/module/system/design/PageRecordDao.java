package com.diluxue.diplus.boot.module.system.design;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

@Mapper
public interface PageRecordDao {
    long count(PageRecords.Query query);
    List<PageRecords.Entry> rows(PageRecords.Query query);
    int touch(@Param("table") String table, @Param("route") boolean route, @Param("id") Long id,
              @Param("version") Integer version, @Param("user") Long user);
}
