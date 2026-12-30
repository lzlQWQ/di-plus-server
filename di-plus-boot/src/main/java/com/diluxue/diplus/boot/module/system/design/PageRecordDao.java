package com.diluxue.diplus.boot.module.system.design;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

@Mapper
public interface PageRecordDao {
    long count(PageRecords.Query query);
    List<PageRecords.Entry> rows(PageRecords.Query query);
    /**
     * 只取指定来源中与原档、共表类别、仓库和数据范围同时匹配的当前主键。
     * @param query 由原档工作簿服务生成的受控范围，必须包含有界主键集合
     * @return 原单可读主键，空集合不读取业务行，不输出版本或编辑状态
     */
    List<PageRecords.Entry> referenceIds(PageRecords.Query query);
    /**
     * 仅动态值发生变化时推进原单版本，复用锁定记录所使用的业务条件。
     * @param query 已校验的原单及可操作范围
     * @param version 锁定后核对的原版本
     * @param user 当前更新人
     * @return 仅影响一条时成功，否则由调用方回滚动态值
     */
    int touch(@Param("q") PageRecords.Query query, @Param("version") Integer version, @Param("user") Long user);
}
