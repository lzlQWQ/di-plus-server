package com.diluxue.diplus.boot.module.business.sample.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleLine;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleReturnDTO;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleReturnEntry;
import com.diluxue.diplus.boot.module.business.sample.domain.vo.SampleReturnVO;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.*;

/** 明细随单头授权；借用额度合计仅在已锁定的订单上使用。 */
@Mapper
public interface SampleLineDao extends BaseMapper<SampleLine> {
    /** 原样单加锁后，按节点和原配码合计全部有效派工，返修按评审单独核量。 */
    List<SampleLine> assigned(@Param("source") Long source, @Param("exclude") Long exclude,
                              @Param("review") Long review);

    /** 同一排期任务在进度或产能入口各自占用，不向操作者返回其他部门的单据和数量。 */
    List<SampleLine> reported(@Param("source") Long source, @Param("exclude") Long exclude,
                              @Param("kind") String kind);

    /** 已锁排期撤审或作废前，先检查所有部门的有效关联，包括草稿。 */
    boolean hasReports(@Param("source") Long source, @Param("schedule") Long schedule);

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

    /** 批量返回给定工作号中的已占用项，不返回其他工资单内容。 */
    @Select("<script>SELECT work_key FROM sample_work_claim WHERE wage_id!=#{exclude} "
            + "AND work_key IN <foreach collection='keys' item='key' open='(' separator=',' close=')'>#{key}</foreach></script>")
    java.util.Set<String> claimedWork(@Param("keys") java.util.Set<String> keys, @Param("exclude") long exclude);

    /** 当前工资单持锁并写入明细后才登记，工资行主键复用原明细主键。 */
    @Insert("<script>INSERT INTO sample_work_claim(wage_line_id,wage_id,work_key,create_by,create_time) VALUES "
            + "<foreach collection='rows' item='row' separator=','>"
            + "(#{row.id},#{wageId},#{row.activeWorkKey},#{operator},#{time})</foreach></script>")
    int claimWork(@Param("wageId") Long wageId,@Param("rows") List<SampleLine> rows,
                  @Param("operator") Long operator,@Param("time") LocalDateTime time);

    /** 仅删除当前工资单临时占用，历史来源、工作号及工资金额仍留在原记录。 */
    @Delete("DELETE FROM sample_work_claim WHERE wage_id=#{wageId}")
    int releaseClaims(@Param("wageId") Long wageId);

    /** 只追加归还记录，借单和来源样品订单已在同一事务内加锁。 */
    @Insert("<script>INSERT INTO sample_return(id,document_id,document_version,line_id,quantity,create_by,create_time) VALUES "
            + "<foreach collection='rows' item='r' separator=','>"
            + "(#{r.id},#{doc},#{version},#{r.lineId},#{r.quantity},#{user},#{time})</foreach></script>")
    int recordReturns(@Param("doc") Long documentId,@Param("version") Integer version,
                      @Param("rows") List<SampleReturnEntry> rows,@Param("user") Long user,@Param("time") LocalDateTime time);

    /** 按已授权借样单一次性取各行的累计归还数。 */
    @Select("SELECT line_id AS id,SUM(quantity) AS quantity FROM sample_return WHERE document_id=#{doc} GROUP BY line_id")
    List<SampleLine> returned(@Param("doc") Long documentId);

    /** 校验所属原行后按授权表头筛选、排序，借单版本与行主键作为稳定次序。 */
    Page<SampleReturnVO> returnHistory(Page<SampleReturnVO> page,@Param("doc") Long documentId,
                                       @Param("query") SampleReturnDTO.HistoryQuery query);

    /** 每次归还只释放本行件数。先按借单明细扣减，再按款色尺码汇总，避免多批归还重复统计原数量。 */
    @Select("SELECT l.color,l.biz_size AS size,SUM(l.quantity - COALESCE((SELECT SUM(r.quantity) FROM sample_return r "
            + "WHERE r.line_id=l.id AND r.document_id=l.document_id),0)) AS quantity FROM sample_line l "
            + "JOIN sample_document h ON h.id=l.document_id WHERE h.source_id=#{source} AND h.kind='loan' "
            + "AND h.deleted=0 AND h.status IN ('DRAFT','APPROVED') AND h.id!=#{exclude} AND l.deleted=0 "
            + "GROUP BY l.color,l.biz_size")
    List<SampleLine> outstanding(@Param("source") Long source, @Param("exclude") long exclude);
}
