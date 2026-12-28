package com.diluxue.diplus.boot.module.business.basic.warehouse.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 仓库授权读取、当前读与跨档案引用检查。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Mapper
public interface BasicWarehouseDao extends BaseMapper<BasicWarehouseEntity>, DataChangeLogSnapshotProvider {

    /** 锁内核验有效单据和未移除的默认仓引用，禁止遗留无法操作的批次。 */
    boolean usageLocked(@Param("id") Long id);

    /** 按唯一空上级锁定根，所有会改变引用资格的写操作先调用此方法。 */
    Long lockRoot();

    /** 在根锁内检查客户已有的全部有效仓库，不因停用或授权范围漏建。 */
    List<BasicWarehouseEntity> findByCustomerForUpdate(@Param("customerId") Long customerId);

    /** 在查询范围内按编码或名称与生产单位共同过滤，分支展开由服务负责。 */
    List<BasicWarehouseEntity> selectTree(@Param("scope") ResolvedDataScope scope,
                                          @Param("warehouse") String warehouse, @Param("produceUnit") String produceUnit);

    /** 执行流程：匹配仓库日志编码 -> 库位交给独立的关联快照提供器。 */
    @Override
    default boolean supports(int businessType) {
        return businessType == DataChangeLogBusinessTypeEnum.BASIC_WAREHOUSE_VALUE;
    }

    /** 保存变更当时的仓库字段与关联标签；已删除或不存在的记录返回空。 */
    @Override
    BasicWarehouseEntity snapshot(@Param("id") Long targetDataId);

    /** 根锁内按主键升序锁定全部未删除目标，由调用方比对版本与权限。 */
    List<BasicWarehouseEntity> lockByIds(@Param("ids") List<Long> ids);

    /**
     * 业务单据引用档案时共享锁定有效记录，允许并发引用，阻止变更或删除。
     * @param ids 待检查的档案主键集合，空集合不获取任何记录
     * @return 未删除的记录，调用方仍须检查范围、数量及启用状态，查询失败则回滚
     */
    List<BasicWarehouseEntity> shareByIds(@Param("ids") List<Long> ids);

    /** 以当前读检查下级、直属库位、客户默认仓、调入仓、供货单据、外协单据与库存单据出入两仓，不按当前账号裁剪。 */
    boolean referenced(@Param("id") Long id);
}
