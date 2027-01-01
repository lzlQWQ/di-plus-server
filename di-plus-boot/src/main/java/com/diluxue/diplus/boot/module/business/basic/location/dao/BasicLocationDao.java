package com.diluxue.diplus.boot.module.business.basic.location.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.boot.module.business.basic.location.domain.dto.query.BasicLocationQueryDTO;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.basic.location.domain.entity.BasicLocationEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 库位授权读取、当前读与跨档案引用检查。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Mapper
public interface BasicLocationDao extends BaseMapper<BasicLocationEntity> {

    /** 调入库位历史值按当前或删除前最后所属仓库校验，不读取当前名称。 */
    Long auditWarehouseId(@Param("id") Long id);

    /** 库位变更时一次取回客户和辅料的历史名称与编码，不按写入者范围缩减。 */
    List<String> auditLabels(@Param("id") Long id);

    /** 来源标签只读权限，由业务层在每次列表和导出请求中重新核定。 */
    record LabelAccess(boolean customerName, boolean customerCode, boolean accessoryName, boolean accessoryCode,
                       ResolvedDataScope accessories) {}

    /** 按仓库范围和授权后的表头排序分页，导出复用同一顺序。 */
    List<BasicLocationEntity> selectRows(Page<?> page, @Param("query") BasicLocationQueryDTO query,
                                         @Param("scope") ResolvedDataScope scope, @Param("labels") LabelAccess labels);

    /** 根锁内按主键升序锁定全部未删除目标，由调用方比对版本与权限。 */
    List<BasicLocationEntity> lockByIds(@Param("ids") List<Long> ids);

    /**
     * 业务单据引用档案时共享锁定有效记录，允许并发引用，阻止变更或删除。
     * @param ids 待检查的档案主键集合，空集合不获取任何记录
     * @return 未删除的记录，调用方仍须检查范围、数量及启用状态，查询失败则回滚
     */
    List<BasicLocationEntity> shareByIds(@Param("ids") List<Long> ids);

    /** 在库位锁内核验本轮派工交接占用，包含其他部门的有效记录。 */
    boolean usedByHandover(@Param("ids") List<Long> ids);

    /** 移仓和删除前按已锁定的库位集合核对所有未删除供货单据，不按操作者范围裁剪。 */
    boolean usedBySupply(@Param("ids") List<Long> ids);

    /** 移仓和删除前按锁定的原仓与库位，检查库存单据出入两端。 */
    boolean usedByStock(@Param("warehouseId") Long warehouseId, @Param("ids") List<Long> ids);

    /** 以当前读检查调入库位及面辅料货位，不按当前账号裁剪。 */
    boolean referenced(@Param("id") Long id);
}
