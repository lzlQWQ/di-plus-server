package com.diluxue.diplus.boot.module.business.archivesync.dao;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

/**
 * 仅在 DiPlus 本地库读写来源对照与接收回执。
 * @author lzl
 */
@Mapper
public interface ArchiveSyncDao {
    /** 核对当前数据库。 */
    String currentDatabase();

    /** 争用回执主键；重送等待上笔事务提交或回滚。 */
    void insertReceipt(@Param("eventKey") String eventKey);

    /** 读取当前配对内的接收时间。 */
    LocalDateTime findReceipt(@Param("eventKey") String eventKey);

    /** 通过来源稳定键定位，禁止按名称或编码猜测。 */
    String findLocalKey(@Param("kind") String kind, @Param("sourceKey") String sourceKey);

    /** 按本地关系键确认建档来源，防止漏报原关系被当作本地自有资料。 */
    String findSourceKey(@Param("kind") String kind, @Param("localKey") String localKey);

    /** 登记本地新建的主档或明细。 */
    void insertLink(@Param("id") Long id, @Param("kind") String kind,
                    @Param("sourceKey") String sourceKey, @Param("localKey") String localKey);
}
