package com.diluxue.diplus.boot.module.business.product.sizetranslate.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.product.sizetranslate.domain.entity.ProductSizeTranslateEntity;
import com.diluxue.diplus.boot.module.business.product.sizetranslate.domain.dto.ProductSizeTranslateAddDTO;
import com.diluxue.diplus.boot.module.business.product.sizetranslate.domain.dto.ProductSizeTranslateUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.sizetranslate.domain.vo.ProductSizeTranslateVO;
import com.diluxue.diplus.boot.module.business.product.sizetranslate.domain.vo.ProductSizeTranslateExcelVO;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 码制翻译字段与专用业务规则测试。
 * @author Codex
 * @since 2026/12/29
 */
class ProductSizeTranslateServiceTest {

    /** 新增填写、编辑和导出模型均必须能由同一字段目录解析。 */
    @Test
    void fieldModelsAreConsistent() {
        var registry = new FieldAccess(ProductSizeTranslateVO.class, ProductSizeTranslateVO.Create.class, ProductSizeTranslateExcelVO.class,
                ProductSizeTranslateAddDTO.class, ProductSizeTranslateUpdateDTO.class);
        assertNotNull(registry.definition("productSizeTranslateCreate", "sizeCode"));
        assertNotNull(registry.definition("productSizeTranslate", "translation"));
    }

    /** 只去除数字，禁止漏填配置要求的服饰备注。 */
    @Test
    void notesAndDigitsAreIndependent() {
        var rule = new ProductSizeTranslateEntity();
        rule.setSizeCode("XL20");
        rule.setTranslation("加大");
        rule.setAddClothingNotes(false);
        rule.setAddNumber(false);
        assertEquals("XL 加大", ProductSizeTranslateService.translate(rule, "外套"));
        rule.setAddNumber(true);
        assertEquals("XL20 加大", ProductSizeTranslateService.translate(rule, null));
        rule.setAddClothingNotes(true);
        assertThrows(BusinessException.class, () -> ProductSizeTranslateService.translate(rule, " "));
        assertEquals("XL20 外套加大", ProductSizeTranslateService.translate(rule, " 外套 "));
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
        var row = new ProductSizeTranslateVO();
        row.setExtensions(Map.of("ext_note", List.of("零"), "ext_other", List.of("不导出")));
        var columns = ProductSizeTranslateService.dynamicColumns(schema, List.of(new ProductSizeTranslateVO(), row));
        assertEquals(1, columns.size());
        assertEquals("说明", columns.getFirst().title());
        assertEquals(List.of("", "零"), columns.getFirst().values());
    }
}
