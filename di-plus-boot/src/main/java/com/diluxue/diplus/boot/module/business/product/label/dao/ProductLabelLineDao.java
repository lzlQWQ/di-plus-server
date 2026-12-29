package com.diluxue.diplus.boot.module.business.product.label.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.product.label.domain.entity.ProductLabelLineEntity;
import org.apache.ibatis.annotations.Mapper;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductBarcodeVO;
import java.util.List;
import org.apache.ibatis.annotations.Param;

/**
 * 按来源范围批量读取打印规格。
 *
 * @author Codex
 * @since 2026/12/29
 */
@Mapper
public interface ProductLabelLineDao extends BaseMapper<ProductLabelLineEntity> {
    /** 批量核对规格归属、有效状态及条码，写操作持有共享锁。 */
    List<ProductBarcodeVO> sources(@Param("ids") List<Long> ids, @Param("scope") ResolvedDataScope scope,
                                   @Param("brandScope") ResolvedDataScope brandScope,
                                   @Param("active") boolean active, @Param("lock") boolean lock);
}
