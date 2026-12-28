package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductBarcodeAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemActionDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductSetSkuUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductSkuEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductSetPartVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductSetSkuVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductSkuVO;
import com.diluxue.diplus.boot.module.business.product.item.service.impl.ProductItemServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import static com.diluxue.diplus.boot.module.system.design.PageDesignService.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 货品规格、组成和套装规格对照的逐列权限、增量写入与工作簿回填。 */
class ProductSkuColumnsTest {
    private static final String ITEM = "productItem";
    private static final String CODE = "ext_223";
    private final FieldAccess access = mock(FieldAccess.class);
    private final PageDesignDao dao = mock(PageDesignDao.class);
    private final PageDesignService design = new PageDesignService(dao,access,
            mock(SnowflakeIdGenerator.class),mock(PageNotifications.class));

    private void columns(String group) {
        var page = new PageDesignDao.Page(ITEM,3,"""
                {"fields":[{"code":"ext_223","name":"批次","kind":"TEXT","anchor":"rows.%s",
                "searchable":true,"active":true,"required":true}],"actions":[]}
                """.formatted(group));
        when(dao.current(ITEM)).thenReturn(page);
        when(dao.pages()).thenReturn(List.of(page));
        when(access.canView(ITEM,group)).thenReturn(true);
        when(access.canEdit(ITEM,group)).thenReturn(true);
        when(access.canView(ITEM,CODE)).thenReturn(true);
    }

    @Test void batchAndSingleIssueCheckRequiredFieldsOnlyForGrantedColumns() {
        columns("skus");
        List<Long> old = Collections.singletonList(null);
        var ids = List.of(21L);
        for (DetailColumn form : List.of(new ProductBarcodeAddDTO(),new ProductItemActionDTO())) {
            when(access.canEdit(ITEM,CODE+"_new")).thenReturn(false);
            var inputs = List.of(form);
            assertFalse(design.saveRowChanges(ITEM,1L,"skus",inputs,old,ids,Set.of()));
            when(access.canEdit(ITEM,CODE+"_new")).thenReturn(true);
            assertThrows(BusinessException.class,()->design.saveRowChanges(ITEM,1L,"skus",inputs,old,ids,Set.of()));
            form.setRowExtensions(Map.of(CODE,List.of("新")));
            assertTrue(design.saveRowChanges(ITEM,1L,"skus",inputs,old,ids,Set.of()));
            assertThrows(BusinessException.class,()->design.saveRowChanges(ITEM,1L,"skus",inputs,ids,ids,Set.of()));
        }
    }

    @Test void patchKeepsSiblingAndCannotDeleteHiddenRowsOrReuseKeys() {
        columns("mappings");
        var form = new ProductSetSkuUpdateDTO();
        form.setRowExtensions(Map.of(CODE,List.of("新")));
        var inputs = List.of(form);
        var ids = List.of(21L);
        when(dao.detailCells(eq(ITEM),eq(1L),any())).thenReturn(List.of(
                new PageDesignDao.DetailCell(21L,CODE,0,"旧"),new PageDesignDao.DetailCell(22L,CODE,0,"保留")));
        when(access.canEdit(ITEM,CODE)).thenReturn(true);
        when(access.canView(ITEM,"skus")).thenReturn(true);
        assertThrows(BusinessException.class,()->design.saveRowChanges(ITEM,1L,"mappings",inputs,ids,ids,Set.of()));
        when(access.canView(ITEM,"parts")).thenReturn(true);
        assertTrue(design.saveRowChanges(ITEM,1L,"mappings",inputs,ids,ids,Set.of()));
        verify(dao).insertDetails(eq(ITEM),eq(1L),argThat(batch -> batch.size()==2
                && batch.stream().anyMatch(v -> v.rowId()==22L && "保留".equals(v.storedValue()))
                && batch.stream().anyMatch(v -> v.rowId()==21L && "新".equals(v.storedValue()))),any());
        assertThrows(BusinessException.class,()->design.saveRowChanges(ITEM,1L,"mappings",inputs,ids,List.of(22L),Set.of()));
        assertThrows(BusinessException.class,()->design.saveRowChanges(ITEM,1L,"mappings",inputs,ids,ids,Set.of(21L)));
        when(access.canEdit(ITEM,CODE)).thenReturn(false);
        assertThrows(BusinessException.class,()->design.saveRowChanges(ITEM,1L,"mappings",List.of(),List.of(),List.of(),Set.of(21L)));
        assertFalse(design.saveRowChanges(ITEM,1L,"mappings",List.of(),List.of(),List.of(),Set.of()));
    }

    @Test void skuPatchChecksCurrentOwnerVersionAndDuplicateKeys() {
        var service = mock(ProductItemServiceImpl.class,CALLS_REAL_METHODS);
        ReflectionTestUtils.setField(service,"fields",access);
        ReflectionTestUtils.setField(service,"pageDesign",design);
        columns("skus");
        var row = new ProductItemUpdateDTO.SkuRow();
        row.setId(100L);
        row.setVersion(7);
        row.setRowExtensions(Map.of());
        var sku = new ProductSkuEntity();
        sku.setId(100L);
        sku.setItemId(1L);
        sku.setVersion(7);
        var current = List.of(sku);
        assertEquals(Boolean.FALSE,ReflectionTestUtils.invokeMethod(service,"syncSkuFields",1L,current,List.of(row)));
        assertThrows(BusinessException.class,()->ReflectionTestUtils.invokeMethod(service,"syncSkuFields",2L,current,List.of(row)));
        assertThrows(BusinessException.class,()->ReflectionTestUtils.invokeMethod(service,"syncSkuFields",1L,current,List.of(row,row)));
        row.setVersion(6);
        assertThrows(BusinessException.class,()->ReflectionTestUtils.invokeMethod(service,"syncSkuFields",1L,current,List.of(row)));
    }

    @Test void embeddedPriceRequiresPagePermissionAndEachSourceField() {
        var service = mock(ProductItemServiceImpl.class,CALLS_REAL_METHODS);
        ReflectionTestUtils.setField(service,"fields",access);
        var row = new ProductSkuVO();
        when(access.canView("productPrice","tagPrice")).thenReturn(true);
        when(access.canView("productPrice","effectiveTo")).thenReturn(true);
        row.setTagPrice(BigDecimal.ONE);
        row.setPriceApprovedFlag(true);
        row.setEffectiveTo(LocalDate.of(2027,1,1));
        ReflectionTestUtils.invokeMethod(service,"maskEmbeddedPrices",List.of(row),true);
        assertNull(row.getPriceApprovedFlag());
        assertNotNull(row.getTagPrice());
        assertNotNull(row.getEffectiveTo());
        ReflectionTestUtils.invokeMethod(service,"maskEmbeddedPrices",List.of(row),false);
        assertNull(row.getTagPrice());
        assertNull(row.getEffectiveTo());
    }

    @Test void workbookRoundTripsAllThreeGroupsAndRejectsAnotherSkuOrVersion() throws Exception {
        var records = mock(PageRecords.class);
        var workbook = new PageWorkbook(records,access);
        var item = new ProductItemVO();
        item.setId(19L);
        var sku = new ProductSkuVO();
        sku.setId(9007199254740993L);
        sku.setDisabledFlag(true);
        item.setSkus(List.of(sku));
        var part = new ProductSetPartVO();
        part.setId(32L);
        item.setParts(List.of(part));
        var mapping = new ProductSetSkuVO();
        mapping.setId(43L);
        mapping.setPartId(part.getId());
        mapping.setSetSkuId(sku.getId());
        var other = new ProductSetSkuVO();
        other.setId(44L);
        other.setSetSkuId(500L);
        item.setMappings(List.of(mapping,other));
        var rights = new UserPermission();
        rights.setPermissionList(List.of("product:item:mapping"));
        RequestUtil.setPermissionSource(()->rights);
        try {
            assertThrows(BusinessException.class,()->workbook.scopeProductRows(item,"mappings",500L,false));
            assertThrows(BusinessException.class,()->workbook.scopeProductRows(item,"mappings",sku.getId(),true));
            when(access.canView("productSku","disabledFlag")).thenReturn(true);
            for (String group : List.of("parts","skus","mappings")) {
                var field = new Field(CODE,"标签",Kind.TEXT,null,"rows."+group,true,false,true,false,true);
                var schema = new Schema(2,List.of(new Visible(field,true,true,List.of())),List.of(),null);
                when(records.excel(eq(PageModule.productItem),anyBoolean())).thenReturn(schema);
                sku.setRowExtensions(Map.of(CODE,List.of("规格")));
                part.setRowExtensions(Map.of(CODE,List.of("组成")));
                mapping.setRowExtensions(Map.of(CODE,List.of("对照")));
                var response = new MockHttpServletResponse();
                workbook.scopeProductRows(item,group,sku.getId(),false);
                workbook.exportRows(PageModule.productItem,group,item,9,response);
                // 模拟编辑已导出单元格，确认回填使用 Excel 修改值。
                var edited = new ByteArrayOutputStream();
                try (var book = new XSSFWorkbook(new ByteArrayInputStream(response.getContentAsByteArray()))) {
                    var line = book.getSheetAt(0).getRow(1);
                    assertEquals(switch (group) {
                        case "parts" -> "组成";
                        case "skus" -> "规格";
                        default -> "对照";
                    }, line.getCell(7).getStringCellValue());
                    line.removeCell(line.getCell(7));
                    line.createCell(7).setCellValue("更新");
                    book.write(edited);
                }
                var file = new MockMultipartFile("file",edited.toByteArray());
                workbook.scopeProductRows(item,group,sku.getId(),true);
                var actual = workbook.previewRows(PageModule.productItem,group,item,9,file);
                String key = switch (group) {
                    case "parts" -> "32";
                    case "skus" -> sku.getId().toString();
                    default -> "43";
                };
                assertEquals(Map.of(key,Map.of(CODE,List.of("更新"))),actual);
                assertThrows(BusinessException.class,()->workbook.previewRows(PageModule.productItem,group,item,10,file));
                if ("mappings".equals(group)) {
                    item.setMappings(List.of(other));
                    assertThrows(BusinessException.class,()->workbook.previewRows(PageModule.productItem,group,item,9,file));
                }
            }
            sku.setDisabledFlag(false);
            assertThrows(BusinessException.class,()->workbook.scopeProductRows(item,"mappings",sku.getId(),true));
        } finally {
            RequestUtil.setPermissionSource(null);
        }
    }
}
