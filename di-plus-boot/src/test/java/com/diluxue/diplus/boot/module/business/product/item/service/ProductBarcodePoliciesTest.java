package com.diluxue.diplus.boot.module.business.product.item.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemColorEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemSizeEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductSkuEntity;
import com.diluxue.diplus.boot.module.business.product.item.service.impl.ProductItemServiceImpl;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static com.diluxue.diplus.boot.module.business.product.item.service.ProductBarcodePolicies.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 补发条码的默认值、十一种组合、来源门禁和冲突边界。 */
class ProductBarcodePoliciesTest {
    private final ProductItemColorEntity color = new ProductItemColorEntity();
    private final ProductItemSizeEntity size = new ProductItemSizeEntity();

    ProductBarcodePoliciesTest() {
        color.setId(11L);
        color.setCode(" NV ");
        color.setName("藏青");
        color.setSortOrder(2);
        size.setId(12L);
        size.setCode(" M ");
        size.setName("中码");
    }

    @Test void companyPolicyIsOffByDefaultAndMatchesLegacyRules() {
        assertFalse(ENABLED.parse(ENABLED.defaultValue()));
        assertEquals("1",RULE.defaultValue());
        assertEquals("none",SEPARATOR.defaultValue());
        assertThrows(IllegalArgumentException.class,()->RULE.parse("12"));
        assertThrows(IllegalArgumentException.class,()->SEPARATOR.parse("自定义"));
        var expected = List.of("KNVM","K藏青M","KNVMB","CNVM","KNV中码","K-NV-中码",
                "K-NV-M","K-2-M","K-2-中码","K-藏青-中码","CM");
        for (int i = 0; i < expected.size(); i++) {
            String rule = RULE.parse(String.valueOf(i+1));
            assertEquals(expected.get(i),compose(rule,SEPARATOR.parse("-")," K "," C ",color,size," B "));
        }
        assertEquals("KNVM",compose("7","none","K",null,color,size,null));
    }

    @Test void missingSourcesAndOversizeBarcodesStopBeforePersistence() {
        assertThrows(BusinessException.class,()->compose("3","none","K",null,color,size,null));
        assertThrows(BusinessException.class,()->compose("4","none","K","  ",color,size,null));
        assertThrows(BusinessException.class,()->compose("1","none","X".repeat(62),null,color,size,null));
        assertEquals(64,compose("1","none","X".repeat(61),null,color,size,null).length());
        color.setSortOrder(null);
        assertThrows(BusinessException.class,()->compose("8","_","K",null,color,size,null));
    }

    @Test void selectedBrandsMustBelongToCurrentItemAndKeepLockOrder() {
        var active = List.of(70L,80L,90L);
        assertSame(active,ReflectionTestUtils.invokeMethod(ProductItemServiceImpl.class,"selectedSkuBrands",active,null));
        assertEquals(List.of(70L,90L),ReflectionTestUtils.invokeMethod(ProductItemServiceImpl.class,
                "selectedSkuBrands",active,List.of(90L,70L)));
        for (var invalid : List.of(List.of(),List.of(10L),List.of(70L,70L))) {
            assertThrows(BusinessException.class,()->ReflectionTestUtils.invokeMethod(ProductItemServiceImpl.class,
                    "selectedSkuBrands",active,invalid));
        }
        assertThrows(BusinessException.class,()->ReflectionTestUtils.invokeMethod(ProductItemServiceImpl.class,
                "selectedSkuBrands",java.util.Collections.singletonList(null),List.of(70L)));
    }

    @Test void generationOnlyTouchesMissingBarcodesAndRejectsIncompatibleSources() {
        var service = mock(ProductItemServiceImpl.class,CALLS_REAL_METHODS);
        var config = mock(AutomationService.class);
        ReflectionTestUtils.setField(service,"barcodeAutomation",config);
        var item = new ProductItemEntity();
        item.setCode("K");
        item.setSplitBrandFlag(false);
        var sku = new ProductSkuEntity();
        sku.setItemColorId(color.getId());
        sku.setItemSizeId(size.getId());
        var second = new ProductItemColorEntity();
        second.setId(13L);
        second.setCode("BL");
        second.setDisabledFlag(true);
        var colors = List.of(color,second);
        when(config.get(RULE)).thenReturn("11","3","10");
        when(config.get(SEPARATOR)).thenReturn("_");
        for (int i = 0; i < 2; i++) {
            assertThrows(BusinessException.class,()->ReflectionTestUtils.invokeMethod(service,
                    "assignCompositeBarcodes",item,colors,List.of(size),List.of(sku)));
            assertNull(sku.getBarcode());
        }
        ReflectionTestUtils.invokeMethod(service,"assignCompositeBarcodes",item,colors,List.of(size),List.of(sku));
        assertEquals("K_藏青_中码",sku.getBarcode());
    }
}
