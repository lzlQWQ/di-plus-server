package com.diluxue.diplus.boot.module.business.project.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.project.domain.entity.ProjectEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;
import java.util.Set;
import org.slf4j.LoggerFactory;

/** 项目写锁及反向占用。跨域保护只暴露冲突，不返回项目资料。
 * @author DiPlus
 * @since 2026/12/29
 */
@Mapper
public interface ProjectDao extends BaseMapper<ProjectEntity> {
    /** 范围内查得单据后串行化原单写入。 */
    Long lock(@Param("id") Long id);

    /** 复核来源款号归属和阶段 -> 按主键依次锁定，避免与档案转款或移除交错。 */
    List<Long> lockStyles(@Param("ids") Set<Long> ids, @Param("scope") ResolvedDataScope scope);

    /** 样品或报价已持有目标单锁，按唯一键检查是否改挂、越级撤审或私自作废。 */
    int conflicts(@Param("id") Long id,@Param("style") Long style,@Param("customer") Long customer,@Param("action") String action);

    /** 查占用 -> 拦截有冲突的目标写入。撤转先在同一事务释放绑定，再由原单调用样衣作废。 */
    default void checkTarget(Long id,Long style,Long customer,String action) {
        if (conflicts(id,style,customer,action)>0) {
            LoggerFactory.getLogger(ProjectDao.class).error("研发项目 - 目标单据仍被占用, id: {}",id);
            throw new BusinessException(UserErrorCode.PARAM_ERROR,"项目已占用该单据，请核对款号、客户或先撤销项目后续操作");
        }
    }
}
