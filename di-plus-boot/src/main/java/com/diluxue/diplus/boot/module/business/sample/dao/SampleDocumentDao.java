package com.diluxue.diplus.boot.module.business.sample.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleDocument;
import com.diluxue.diplus.boot.module.business.sample.service.SampleService.Option;
import org.apache.ibatis.annotations.*;

import java.util.List;

/** 主单行锁供来源占用、撤销和归还共用。 */
@Mapper
public interface SampleDocumentDao extends BaseMapper<SampleDocument> {
    /** 同一来源的所有占用变更按订单串行。 */
    @Select("SELECT id FROM sample_document WHERE id=#{id} AND deleted=0 FOR UPDATE")
    Long lock(Long id);

    /** 持有评审行锁后检查占用。仅用于互斥校验，不能将结果返回给调用者。 */
    @Select("SELECT schedule_id FROM sample_repair_link WHERE review_id=#{reviewId}")
    Long repairOwner(Long reviewId);

    /** 授权并写入排期后，原子占用已审核的返修来源。 */
    @Insert("INSERT INTO sample_repair_link(review_id,schedule_id,create_by,create_time) VALUES (#{reviewId},#{scheduleId},#{operator},#{time})")
    int linkRepair(@Param("reviewId") Long reviewId,@Param("scheduleId") Long scheduleId,
                   @Param("operator") Long operator,@Param("time") java.time.LocalDateTime time);

    /** 删除临时占用须匹配两端主键，历史业务单据不变。 */
    @Delete("DELETE FROM sample_repair_link WHERE review_id=#{reviewId} AND schedule_id=#{scheduleId}")
    int unlinkRepair(@Param("reviewId") Long reviewId,@Param("scheduleId") Long scheduleId);

    /** 与工资占用串行，等待来源作废后必须读到当前状态。 */
    @Select("SELECT id FROM sample_document WHERE id=#{id} AND kind IN ('progress','capacity') AND deleted=0 AND status='APPROVED' FOR UPDATE")
    Long lockWork(Long id);

    /** 共享锁保护档案在提交前仍存在，范围由业务查询校验。 */
    @Select("SELECT id FROM product_item WHERE id=#{id} AND deleted=0 FOR SHARE")
    Long lockStyle(Long id);

    /** 按稳定的人员主键顺序锁定全部员工。 */
    @Select("<script>SELECT id FROM `user` WHERE deleted=0 AND id IN "
            + "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach> ORDER BY id FOR SHARE</script>")
    List<Long> lockEmployees(@Param("ids") java.util.Set<Long> ids);

    /** 锁定全部报价物料，防止保存后丢失来源。 */
    @Select("<script>SELECT id FROM material_item WHERE deleted=0 AND id IN "
            + "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach> ORDER BY id FOR SHARE</script>")
    List<Long> lockMaterials(@Param("ids") java.util.Set<Long> ids);

    /** 读取仍在生效的样板节点，限定专用字典。 */
    @Select("SELECT CAST(v.id AS CHAR) AS id, v.data_label AS label FROM dict_data v JOIN dict d ON d.id=v.dict_id "
            + "WHERE d.dict_code='sample_node' AND d.disabled_flag=0 AND d.deleted=0 AND v.deleted=0 AND v.disabled_flag=0 "
            + "ORDER BY v.sort_order,v.id")
    List<Option> nodes();

    /** 仅判断占用是否存在，不返回其他部门的业务号。 */
    @Select("SELECT EXISTS (SELECT 1 FROM sample_document h LEFT JOIN sample_line l ON l.document_id=h.id AND l.deleted=0 "
            + "WHERE h.deleted=0 AND h.status IN ('DRAFT','APPROVED','RETURNED') AND (h.source_id=#{id} OR l.source_id=#{id})) "
            + "OR EXISTS (SELECT 1 FROM finished_inspection WHERE mps_id IS NULL AND sample_id=#{id} AND deleted=0 AND status IN ('DRAFT','APPROVED'))")
    boolean referenced(Long id);
}
