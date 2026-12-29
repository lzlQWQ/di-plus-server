package com.diluxue.diplus.boot.module.business.partner.supplieraddress.dao;

import java.util.List;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.entity.PartnerSupplierAddressEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 供应商地址档案锁定与引用检查。
 * @author Codex
 * @since 2026/12/24
 */
@Mapper
public interface PartnerSupplierAddressDao extends BaseMapper<PartnerSupplierAddressEntity>, DataChangeLogSnapshotProvider {

    @Override
    default boolean supports(int businessType) {
        return businessType == DataChangeLogBusinessTypeEnum.PARTNER_SUPPLIER_ADDRESS_VALUE;
    }

    @Override
    default PartnerSupplierAddressEntity snapshot(Long targetDataId) {
        // 通过实体读取，避免输出 VO 的当前查看权影响实际审计差异。
        return selectById(targetDataId);
    }

    /** 锁定当前可访问行并读取其版本。
     * @param id 当前记录主键
     * @return 命中值，未命中时为空
     */
    Integer lockVersion(@Param("id") Long id);

    /** 复用供应商主表及身份扩展范围，只读取选项需要的字段。 */
    java.util.List<com.diluxue.diplus.base.common.domain.SelectOptionVO> suppliers(
            @Param("code") boolean code, @Param("active") boolean active, @Param("ids") java.util.Set<Long> ids);

    /** 地址维护也可选择仅获物料授权的外部供方。 */
    List<SelectOptionVO> addressSuppliers(@Param("code") boolean code);

    /** 在档案行锁内核对未删除单据引用，含草稿和已结束单据。 */
    boolean usedByOrder(@Param("id") Long id);
}
