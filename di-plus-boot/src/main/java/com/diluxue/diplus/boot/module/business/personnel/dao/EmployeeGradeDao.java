package com.diluxue.diplus.boot.module.business.personnel.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.boot.module.business.personnel.domain.entity.EmployeeGradeEntity;
import org.apache.ibatis.annotations.Mapper;

/** 保存员工等级变更原始记录，仅在核准所属员工范围后查询历史。 */
@Mapper
public interface EmployeeGradeDao extends BaseMapper<EmployeeGradeEntity> {
    /**
     * 等级原档加排它锁后，只核对是否存在引用，不泄露员工或变更资料。
     * @param id 来源职务等级
     * @return 已关联过的档案禁止删除，解除后的历史同样受保护
     */
    default boolean hasGrade(Long id) {
        return exists(Wrappers.lambdaQuery(EmployeeGradeEntity.class).eq(EmployeeGradeEntity::getGradeId, id));
    }
}
