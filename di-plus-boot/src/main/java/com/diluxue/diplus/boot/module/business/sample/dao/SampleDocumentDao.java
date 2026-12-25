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

    /** 读取仍在生效的样板节点，限定专用字典。 */
    @Select("SELECT CAST(v.id AS CHAR) AS id, v.data_label AS label FROM dict_data v JOIN dict d ON d.id=v.dict_id "
            + "WHERE d.dict_code='sample_node' AND d.disabled_flag=0 AND d.deleted=0 AND v.deleted=0 AND v.disabled_flag=0 "
            + "ORDER BY v.sort_order,v.id")
    List<Option> nodes();

    /** 仅判断占用是否存在，不返回其他部门的业务号。 */
    @Select("SELECT EXISTS (SELECT 1 FROM sample_document h LEFT JOIN sample_line l ON l.document_id=h.id AND l.deleted=0 "
            + "WHERE h.deleted=0 AND h.status IN ('DRAFT','APPROVED') AND (h.source_id=#{id} OR l.source_id=#{id}))")
    boolean referenced(Long id);
}
