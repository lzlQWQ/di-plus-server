package com.diluxue.diplus.boot.module.business.sample.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleLine;
import java.util.List;
import org.apache.ibatis.annotations.*;

/** 明细随单头授权；借用额度合计仅在已锁定的订单上使用。 */
@Mapper
public interface SampleLineDao extends BaseMapper<SampleLine> {
    /** 统计其他借单尚未归还的款色尺码，排除正在编辑的单据。 */
    @Select("SELECT l.color,l.biz_size AS size,SUM(l.quantity) AS quantity FROM sample_line l "
            + "JOIN sample_document h ON h.id=l.document_id WHERE h.source_id=#{source} AND h.kind='loan' "
            + "AND h.deleted=0 AND h.status IN ('DRAFT','APPROVED') AND h.id!=#{exclude} AND l.deleted=0 "
            + "GROUP BY l.color,l.biz_size")
    List<SampleLine> outstanding(@Param("source") Long source, @Param("exclude") long exclude);
}
