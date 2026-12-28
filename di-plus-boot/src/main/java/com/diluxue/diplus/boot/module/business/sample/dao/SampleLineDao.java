package com.diluxue.diplus.boot.module.business.sample.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleLine;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleReturnEntry;
import com.diluxue.diplus.boot.module.business.sample.domain.vo.SampleReturnVO;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.*;

/** 明细随单头授权；借用额度合计仅在已锁定的订单上使用。 */
@Mapper
public interface SampleLineDao extends BaseMapper<SampleLine> {
    /** 来源订单持锁期间检查跨单占用，调用端仅反馈冲突，不查询其他部门单号。 */
    boolean hasBorrowedPiece(@Param("source") Long source, @Param("exclude") long exclude,
                             @Param("codes") java.util.Set<String> codes);

    /** 进度及产能来源作废前检查；不返回工资单信息。 */
    @Select("SELECT EXISTS (SELECT 1 FROM sample_line s JOIN sample_line w ON w.active_work_line_id=s.id "
            + "WHERE s.document_id=#{id} AND w.deleted=0)")
    boolean usedInWage(Long id);

    /** 同一来源行在不同工资草稿或已审单间互斥。 */
    @Select("<script>SELECT active_work_line_id FROM sample_line WHERE deleted=0 AND document_id!=#{exclude} "
            + "AND active_work_line_id IN <foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach></script>")
    java.util.Set<Long> occupied(@Param("ids") java.util.Set<Long> ids, @Param("exclude") long exclude);

    /** 工资单头持锁期间释放占用，保留原来源用于追溯。 */
    @Update("UPDATE sample_line SET active_work_line_id=NULL WHERE document_id=#{id} AND active_work_line_id IS NOT NULL")
    int releaseWork(Long id);

    /** 只追加归还记录，借单和来源样品订单已在同一事务内加锁。 */
    @Insert("<script>INSERT INTO sample_return(id,document_id,document_version,line_id,quantity,create_by,create_time) VALUES "
            + "<foreach collection='rows' item='r' separator=','>"
            + "(#{r.id},#{doc},#{version},#{r.lineId},#{r.quantity},#{user},#{time})</foreach></script>")
    int recordReturns(@Param("doc") Long documentId,@Param("version") Integer version,
                      @Param("rows") List<SampleReturnEntry> rows,@Param("user") Long user,@Param("time") LocalDateTime time);

    /** 按已授权借样单一次性取各行的累计归还数。 */
    @Select("SELECT line_id AS id,SUM(quantity) AS quantity FROM sample_return WHERE document_id=#{doc} GROUP BY line_id")
    List<SampleLine> returned(@Param("doc") Long documentId);

    /** 按借单版本分批倒序，单个批次按原借样行排序。 */
    @Select("SELECT CAST(id AS CHAR) AS id, CAST(line_id AS CHAR) AS lineId, CAST(quantity AS CHAR) AS returnQuantity, "
            + "create_time AS returnDate FROM sample_return WHERE document_id=#{doc} ORDER BY document_version DESC,line_id")
    Page<SampleReturnVO> returnHistory(Page<SampleReturnVO> page,@Param("doc") Long documentId);

    /** 每次归还只释放本行件数。先按借单明细扣减，再按款色尺码汇总，避免多批归还重复统计原数量。 */
    @Select("SELECT l.color,l.biz_size AS size,SUM(l.quantity - COALESCE((SELECT SUM(r.quantity) FROM sample_return r "
            + "WHERE r.line_id=l.id AND r.document_id=l.document_id),0)) AS quantity FROM sample_line l "
            + "JOIN sample_document h ON h.id=l.document_id WHERE h.source_id=#{source} AND h.kind='loan' "
            + "AND h.deleted=0 AND h.status IN ('DRAFT','APPROVED') AND h.id!=#{exclude} AND l.deleted=0 "
            + "GROUP BY l.color,l.biz_size")
    List<SampleLine> outstanding(@Param("source") Long source, @Param("exclude") long exclude);
}
