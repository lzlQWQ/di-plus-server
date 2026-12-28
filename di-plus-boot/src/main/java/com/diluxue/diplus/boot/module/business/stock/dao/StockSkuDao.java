package com.diluxue.diplus.boot.module.business.stock.dao;

import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductCustomerPriceDao.Visibility;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.stock.service.StockSkuCatalog.Entry;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 成品库存的授权规格查询，复用条码档案的款号和品牌范围。
 * @author DiPlus
 * @since 2026/12/28
 */
@Mapper
public interface StockSkuDao {
    /** 按批次关联键或款号读取规格，正向入库在所属款号锁之后复核。 */
    List<Entry> list(@Param("ids") Collection<Long> ids, @Param("style") Long style,
                     @Param("scope") ResolvedDataScope scope, @Param("visibility") Visibility visibility,
                     @Param("name") boolean name, @Param("active") boolean active,
                     @Param("lock") boolean lock, @Param("barcode") String barcode,
                     @Param("embedded") boolean embedded, @Param("owners") Map<Long, Long> owners);

    /** 精确引用取内建款标签 -> 限定制单来源及所属套装可见范围。 */
    List<ProductItemEntity> embeddedStyles(@Param("ids") Collection<Long> ids, @Param("scope") ResolvedDataScope scope,
                                           @Param("active") boolean active);
}
