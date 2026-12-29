package com.diluxue.diplus.boot.module.business.basic.contract.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.entity.BasicAgreementEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 往来框架协议锁定与持久化。 */
@Mapper
public interface BasicAgreementDao extends BaseMapper<BasicAgreementEntity> {
    /** 按主键和当前账号记录范围锁定版本，越界返回空。 */
    Integer lockVersion(@Param("id") Long id, @Param("scope") ResolvedDataScope scope);
    /** 协议锁内检查活动引用，存在时不允许撤审。 */
    boolean inUse(@Param("id") Long id);

    /** 依原单主键查找审核时的协议，无记录返回空。 */
    Long linked(@Param("source") String source, @Param("documentId") Long documentId);

    /** 复用已锁定单据主键，返回新增的活动引用数。 */
    int bind(@Param("source") String source, @Param("documentId") Long documentId, @Param("agreementId") Long agreementId,
             @Param("userId") Long userId);

    /** 撤审时按完整原键解除唯一引用，返回删除数。 */
    int release(@Param("source") String source, @Param("documentId") Long documentId, @Param("agreementId") Long agreementId);
}
