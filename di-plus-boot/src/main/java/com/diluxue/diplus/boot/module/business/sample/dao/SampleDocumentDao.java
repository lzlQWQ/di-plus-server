package com.diluxue.diplus.boot.module.business.sample.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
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

    /**
     * 样品订单的有效转产占用。不得用占用判断泄露生产订单编号。
     * @param sampleId 已授权的样单主键
     * @return 草稿至结案始终占用，作废或删除后不再占用
     */
    boolean productionTaken(@Param("sampleId") Long sampleId);

    /**
     * 按原样单主键检查全公司有效加工占用，不返回其他部门单号。
     * @param sampleId 已核实操作范围的原样单主键
     * @return 草稿及已审加工单占用，作废和删除后释放
     */
    boolean processingTaken(@Param("sampleId") Long sampleId);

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

    /**
     * 共享锁定本次引用的款号，以锁内真实款类与原有部门范围判定。
     * @param id 来自已授权业务单据或档案的实际款号主键
     * @param scope 服务端解析的款号操作范围，不支持只读关联
     * @return 当前可用的主键，无权或失效时返回空，由调用方拒绝
     */
    Long lockStyle(@Param("id") Long id, @Param("scope") ResolvedDataScope scope);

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
    boolean referenced(@Param("id") Long id);
}
