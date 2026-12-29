package com.diluxue.diplus.boot.module.business.product.priceratio.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.product.priceratio.domain.entity.ProductPriceRatioEntity;
import com.diluxue.diplus.boot.module.business.product.priceratio.domain.dto.ProductPriceRatioAddDTO;
import com.diluxue.diplus.boot.module.business.product.priceratio.domain.dto.ProductPriceRatioUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.priceratio.domain.vo.ProductPriceRatioVO;
import com.diluxue.diplus.boot.module.business.product.priceratio.domain.vo.ProductPriceRatioExcelVO;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.util.List;
import java.util.Map;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 价格系数字段与专用业务规则测试。
 * @author Codex
 * @since 2026/12/29
 */
class ProductPriceRatioServiceTest {

    /** 新增填写、编辑和导出模型均必须能由同一字段目录解析。 */
    @Test
    void fieldModelsAreConsistent() {
        var registry = new FieldAccess(ProductPriceRatioVO.class, ProductPriceRatioVO.Create.class, ProductPriceRatioExcelVO.class,
                ProductPriceRatioAddDTO.class, ProductPriceRatioUpdateDTO.class);
        assertNotNull(registry.definition("productPriceRatioCreate", "warehouseId"));
        assertNotNull(registry.definition("productPriceRatio", "multiple"));
    }

    /** 调整价包含原价，零系数不能把整张派工单金额清零。 */
    @Test
    void surchargeKeepsOriginalPriceAndScale() {
        var base = new BigDecimal("12.3456");
        assertEquals(base, ProductPriceRatioService.adjusted(base, BigDecimal.ZERO));
        assertEquals(new BigDecimal("14.19744000"), ProductPriceRatioService.adjusted(base, new BigDecimal("0.1500")));
        assertEquals(new BigDecimal("24.6912"), ProductPriceRatioService.adjusted(base, BigDecimal.ONE));
    }

    /** 未上表字段和未授权值不进入工作簿，动态列继承固定行顺序。 */
    @Test
    void exportOnlyPublishedColumnsInRowOrder() {
        var visible = new PageDesignService.Field("ext_note", "说明", PageDesignService.Kind.TEXT, null, null,
                true, true, true, false, true);
        var excluded = new PageDesignService.Field("ext_other", "内部", PageDesignService.Kind.TEXT, null, null,
                true, false, true, false, true);
        var schema = new PageDesignService.Schema(1, List.of(new PageDesignService.Visible(visible, false, false, List.of()),
                new PageDesignService.Visible(excluded, false, false, List.of())), List.of(), null);
        var row = new ProductPriceRatioVO();
        row.setExtensions(Map.of("ext_note", List.of("零"), "ext_other", List.of("不导出")));
        var columns = ProductPriceRatioService.dynamicColumns(schema, List.of(new ProductPriceRatioVO(), row));
        assertEquals(1, columns.size());
        assertEquals("说明", columns.getFirst().title());
        assertEquals(List.of("", "零"), columns.getFirst().values());
    }
}
