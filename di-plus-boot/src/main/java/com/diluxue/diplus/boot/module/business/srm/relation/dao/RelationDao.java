package com.diluxue.diplus.boot.module.business.srm.relation.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.entity.RelationEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.vo.RelationVO;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.entity.ProfileEntity;
import com.diluxue.diplus.boot.module.business.srm.directory.domain.entity.SrmDirectoryEntity;
import java.util.List;

/**
 * 供货组合持久化，权限主体由领域服务限定。
 * @author Codex
 * @since 2026/12/29
 */
@Mapper
public interface RelationDao extends BaseMapper<RelationEntity> {

    /** 按已授权的组合主键批量投影档案、供货路径和评分，未命中时不返回。 */
    List<RelationVO> references(@Param("ids") List<Long> ids);

    /** 锁定档案对应的有效准入范围，无准入、清退或外部来源返回空。 */
    ProfileEntity lockProfile(@Param("archiveId") Long archiveId);

    /** 按分类主键顺序锁定路径，供提交与复核使用。 */
    List<SrmDirectoryEntity> categories(@Param("ids") List<Long> ids);

    /** 查询组合对应主供物料、未结采购及审核中的评分，供解除前强制核对。 */
    String impact(@Param("relationId") Long relationId);
}
