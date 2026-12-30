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

    /**
     * 批量复核组合申请的应用归属，仅影响页面可操作标志，提交时须再次锁定校验。
     *
     * @param ids 已授权的本页在审档案主键，非空且已去重
     * @param openAccount 网关认证的专属账号
     * @return 原生档案和同应用的供方主键，无匹配返回空集合，查询失败向上传播
     */
    List<Long> openDecisionArchives(@Param("ids") List<Long> ids, @Param("openAccount") Long openAccount);

    /**
     * 按供方身份锁定档案。开放应用必须匹配原档来源，清理旧申请时仅放宽准入和供货状态。
     *
     * @param archiveId 服务端已核实的供方档案
     * @param openAccount 网关认证的应用专属账号，管理端传空，代办人不能替代该账号
     * @param requireActive 修改组合及批准时为真，仅清理失效申请时为假
     * @return 当前允许操作的准入资料，未命中、资格或来源不符返回空
     */
    ProfileEntity lockProfile(@Param("archiveId") Long archiveId, @Param("openAccount") Long openAccount,
                              @Param("requireActive") boolean requireActive);

    /** 按分类主键顺序锁定路径，供提交与复核使用。 */
    List<SrmDirectoryEntity> categories(@Param("ids") List<Long> ids);

    /** 查询组合对应主供物料、未结采购及审核中的评分，供解除前强制核对。 */
    String impact(@Param("relationId") Long relationId);
}
