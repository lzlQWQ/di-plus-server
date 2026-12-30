package com.diluxue.diplus.boot.module.business.material.pricing.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.dto.MaterialPricingMatchDTO;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.dto.MaterialPricingImportDTO;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.entity.MaterialPricingEntity;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.vo.MaterialPricingVO;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.vo.MaterialPricingPartVO;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.material.category.domain.entity.MaterialCategoryEntity;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 采购价规则与实际成交历史。单据范围与物料范围分开校验。
 * @author Codex
 * @since 2026/12/28
 */
@Mapper
public interface MaterialPricingDao extends BaseMapper<MaterialPricingEntity>, DataChangeLogSnapshotProvider {
    /** 只接受当前模块审计类型。 */
    @Override
    default boolean supports(int businessType) {
        return businessType == DataChangeLogBusinessTypeEnum.MATERIAL_PRICING_VALUE;
    }

    /** 只记录版本和状态变动，不将价格、损耗或供应商复制到通用审计字段。 */
    @Override
    default Map<String, Object> snapshot(Long targetDataId) {
        var row = selectById(targetDataId);
        return row == null ? null : Map.of("version", row.getVersion(), "status", row.getStatus());
    }

    /** 校验实际命中的规则仍在生效，并在单据提交前阻止并发停用。 */
    List<Long> lockApproved(@Param("versions") Map<Long, Integer> versions);

    /** 串行化工作簿和规则状态变更。 */
    MaterialPricingEntity lock(@Param("id") Long id);

    /**
     * 反审时按主键顺序锁定由本单产生且未停用的报价，禁止只取可见子集后部分撤销。
     * @param supplierId 已通过来源核验的供应商
     * @param purchaseId 已完成版本条件更新的采购单
     * @return 用于全批授权、状态及版本复核的报价键
     */
    List<MaterialPricingEntity> lockPurchasePrices(@Param("supplierId") Long supplierId, @Param("purchaseId") Long purchaseId);

    /** 写入前重读来源物料、供应商和币种，并持有共享锁直至提交。 */
    MaterialItemEntity lockSources(
            @Param("row") MaterialPricingEntity row, @Param("scope") ResolvedDataScope scope,
            @Param("accessory") boolean accessory);

    /** 同一批候选物料按主键顺序锁定，试算只读。 */
    List<MaterialItemEntity> pathItems(@Param("ids") Set<Long> ids, @Param("lock") boolean lock);

    /** 每层一次查询已启用分类，禁止跨越失效节点继承。 */
    List<MaterialCategoryEntity> pathCategories(@Param("ids") Set<Long> ids, @Param("lock") boolean lock);

    /** 在原始部门与创建人范围内按单号读取并锁定原价，额外一行用于判断超限。 */
    List<MaterialPricingVO> importSources(@Param("input") MaterialPricingImportDTO input,
            @Param("scope") ResolvedDataScope scope);

    /** 非锁定核对。单据权限和选行条件与实际引价相同。 */
    List<MaterialPricingVO> previewSources(@Param("input") MaterialPricingImportDTO input,
            @Param("scope") ResolvedDataScope scope);

    /** 对面料和辅料分别按其档案权限批量过滤，预览不返回物料或现价明文。 */
    List<Long> importMaterials(@Param("ids") Set<Long> ids, @Param("accessory") boolean accessory,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 首次引价时没有报价行可锁。在锁定来源档案前按供应商串行处理采购审核与手工引价。
     * @param supplierId 已获准读取的供应商主键
     * @return 锁定的供应商主键，未启用或已移除时为空
     */
    Long lockImportSupplier(@Param("supplierId") Long supplierId);

    /** 按当前有效报价条件锁定同日已有规则，重复引入不产生第二条草稿。 */
    List<MaterialPricingEntity> importExisting(@Param("input") MaterialPricingImportDTO input,
            @Param("ids") Set<Long> ids);

    /** 仅复核有权引入的物料，预览结果不代替保存时在供应商锁内重新核对。 */
    List<MaterialPricingEntity> previewExisting(@Param("input") MaterialPricingImportDTO input,
            @Param("ids") Set<Long> ids);

    /** 报价分项的已授权工序或加工厂，保存时锁定启用记录。 */
    List<MaterialPricingPartVO> partReferences(@Param("process") boolean process, @Param("ids") Set<Long> ids,
            @Param("lock") boolean lock);

    /** 实际采购单相同口径，先限定单据范围，再取最近三十条明细。 */
    List<MaterialPricingVO> history(@Param("input") MaterialPricingMatchDTO input,
            @Param("kind") String kind, @Param("scope") ResolvedDataScope scope);
}
