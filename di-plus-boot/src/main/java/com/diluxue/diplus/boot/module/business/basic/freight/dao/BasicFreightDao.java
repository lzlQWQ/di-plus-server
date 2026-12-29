package com.diluxue.diplus.boot.module.business.basic.freight.dao;

import java.util.List;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.basic.freight.domain.entity.BasicFreightEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 分段运价锁定与引用检查。
 * @author Codex
 * @since 2026/12/29
 */
@Mapper
public interface BasicFreightDao extends BaseMapper<BasicFreightEntity>, DataChangeLogSnapshotProvider {

    @Override
    default boolean supports(int businessType) {
        return businessType == DataChangeLogBusinessTypeEnum.BASIC_FREIGHT_VALUE;
    }

    @Override
    default BasicFreightEntity snapshot(Long targetDataId) {
        // 通过实体读取，避免输出 VO 的当前查看权影响实际审计差异。
        return selectById(targetDataId);
    }

    /** 锁定当前可访问行并读取其版本。
     * @param id 当前记录主键
     * @return 命中值，未命中时为空
     */
    Integer lockVersion(@Param("id") Long id);


    /** 以相同供应商和运输方式串行审核，闭区间交集按当前读判定。 */
    boolean overlaps(@Param("row") BasicFreightEntity row);

    /** 只追加已审版本，重号触发事务回滚。 */
    int freeze(@Param("id") Long id);

    /** 历史快照使用与当前档案相同的字段裁剪。 */
    List<BasicFreightEntity> history(@Param("id") Long id);

    /** 仅返回合法供应商身份，选项和导入限定启用，历史按键批量回显。 */
    List<SelectOptionVO> suppliers(@Param("ids") List<Long> ids, @Param("active") boolean active,
                                   @Param("code") boolean code);
}
