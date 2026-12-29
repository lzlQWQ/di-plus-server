package com.diluxue.diplus.boot.module.business.product.imagesearch.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.file.domain.entity.FileEntity;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileDownloadVO;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.boot.module.business.customer.service.CustomerArchiveService;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.product.imagesearch.domain.dto.ImageSearchQueryDTO;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemColorDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemImageDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemTechLineDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemColorEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemImageEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemTechLineEntity;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 只用内存对象和 DAO 替身，覆盖原单授权、关联变化与文件隔离。 */
class ImageSearchServiceTest {
    private final FieldAccess fields = mock(FieldAccess.class);
    private final DataScopeOperations scopes = mock(DataScopeOperations.class);
    private final ProductItemDao styles = mock(ProductItemDao.class);
    private final ProductItemImageDao images = mock(ProductItemImageDao.class);
    private final ProductItemColorDao colors = mock(ProductItemColorDao.class);
    private final ProductItemTechLineDao technical = mock(ProductItemTechLineDao.class);
    private final MaterialItemDao materials = mock(MaterialItemDao.class);
    private final FileService files = mock(FileService.class);
    private final PartnerArchiveService partners = mock(PartnerArchiveService.class);
    private final CustomerArchiveService customers = mock(CustomerArchiveService.class);
    private final ProductItemService products = mock(ProductItemService.class);
    private final ImageSearchService service = new ImageSearchService(fields, scopes, styles, images, colors,
            technical, materials, files, partners, customers, products);
    private final ImageSearchQueryDTO query = new ImageSearchQueryDTO();
    private MockedStatic<StpAdminUtil> auth;

    @BeforeAll
    static void metadata() {
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        for (Class<?> type : List.of(ProductItemEntity.class, ProductItemImageEntity.class, ProductItemTechLineEntity.class,
                ProductItemColorEntity.class, MaterialItemEntity.class)) TableInfoHelper.initTableInfo(assistant, type);
    }

    @BeforeEach
    void setup() {
        auth = mockStatic(StpAdminUtil.class);
        auth.when(() -> StpAdminUtil.hasPermission(anyString())).thenReturn(true);
        query.setSource("style");
        when(fields.canView("productItem", "images")).thenReturn(true);
        var style = new ProductItemEntity();
        style.setId(21L);
        style.setCode("隐藏款号");
        when(styles.selectList(any(com.baomidou.mybatisplus.core.metadata.IPage.class), any())).thenReturn(List.of(style));
        var image = new ProductItemImageEntity();
        image.setItemId(21L);
        image.setFileId(33L);
        image.setImageType(1);
        when(images.selectList(any())).thenReturn(List.of(image));
    }

    @AfterEach
    void close() {
        auth.close();
    }

    @Test
    void sourceFieldsAndIds() throws Exception {
        var row = service.queryCandidates(query).getRows().getFirst();
        assertNull(row.code());
        assertEquals("正面", row.kind());
        var json = new ObjectMapper().valueToTree(row);
        assertTrue(json.get("id").isTextual());
        assertTrue(json.get("fileId").isTextual());
        assertFalse(json.has("fileKey"));
        verify(scopes).read(any(com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper.class),
                eq(DataScopeTypeEnum.PRODUCT_ITEM), any());
        verifyNoInteractions(files);
    }

    @Test
    void hiddenTechnicalOrColorGroupCannotQuery() {
        for (String source : List.of("paper", "pattern", "color", "accessory", "fabric")) {
            query.setSource(source);
            assertThrows(BusinessException.class, () -> service.queryCandidates(query));
        }
        verifyNoInteractions(styles, colors, materials, technical, files);
    }

    @Test
    void missingOperationFailsEvenWithField() {
        auth.when(() -> StpAdminUtil.hasPermission("support:file:query")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.queryContent("style", 21L, 33L));
        verifyNoInteractions(styles, files);
    }

    @Test
    void onlyPermittedTechnicalPictureIsSelected() {
        query.setSource("paper");
        when(fields.canView("productItemTechPaper", "picture")).thenReturn(true);
        var row = new ProductItemTechLineEntity();
        row.setItemId(21L);
        row.setPicture("33");
        row.setPaperFile("44");
        when(technical.selectList(any())).thenReturn(List.of(row));
        assertEquals(33L, service.queryCandidates(query).getRows().getFirst().fileId());
        assertThrows(BusinessException.class, () -> service.queryContent("paper", 21L, 44L));
        verifyNoInteractions(files);
    }

    @Test
    void accessoryIsNotFabric() {
        query.setSource("accessory");
        when(fields.canView("materialAccessory", "imageIds")).thenReturn(true);
        var row = new MaterialItemEntity();
        row.setId(21L);
        row.setCode("隐藏辅料");
        row.setImageIds(List.of("33", "https://invalid", "9999999999999999999", "34"));
        when(materials.selectList(any(com.baomidou.mybatisplus.core.metadata.IPage.class), any())).thenReturn(List.of(row));
        var result = service.queryCandidates(query);
        assertEquals(2, result.getRows().size());
        assertNull(result.getRows().getFirst().code());
        verify(scopes).read(any(com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper.class),
                eq(DataScopeTypeEnum.MATERIAL_ACCESSORY), any());
        assertThrows(BusinessException.class, () -> service.queryContent("fabric", 21L, 33L));
    }

    @Test
    void substitutedOrRemovedFileFailsBeforeStorage() {
        assertThrows(BusinessException.class, () -> service.queryContent("style", 21L, 34L));
        when(images.selectList(any())).thenReturn(List.of());
        assertThrows(BusinessException.class, () -> service.queryContent("style", 21L, 33L));
        verifyNoInteractions(files);
    }

    @Test
    void refusesProtectedAndNonCanonicalKeysBeforeAccess() {
        for (String key : List.of("private/customer/archive/1.png", "private/common/../1.png", "private/common/%2e/a",
                "private/common/./1.png", "private/common/1,2.png", "https://invalid")) {
            file(key);
            assertThrows(BusinessException.class, () -> service.queryContent("style", 21L, 33L));
        }
        verifyNoInteractions(products, partners, customers);
        verify(files, never()).download(any(), any());
    }

    @Test
    void imageRequiresEveryFileGuard() {
        String key = "private/common/sample.png";
        file(key);
        var content = new FileDownloadVO();
        content.setData(new byte[]{3, 2, 1});
        when(files.download(key, null)).thenReturn(ResponseDTO.ok(content));
        assertArrayEquals(content.getData(), service.queryContent("style", 21L, 33L));
        var order = inOrder(partners, customers, products, files);
        order.verify(partners).checkFileAccess(key);
        order.verify(customers).checkFileAccess(key);
        order.verify(products).checkImageAccess(key);
        order.verify(files).download(key, null);
    }

    private void file(String key) {
        var file = new FileEntity();
        file.setFileKey(key);
        file.setDeleted(0);
        file.setFileType("png");
        file.setFolderType(1);
        file.setFileSize(3L);
        when(files.getById(33L)).thenReturn(file);
    }
}
