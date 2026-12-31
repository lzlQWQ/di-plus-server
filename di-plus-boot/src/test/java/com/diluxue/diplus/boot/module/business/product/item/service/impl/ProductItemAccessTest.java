package com.diluxue.diplus.boot.module.business.product.item.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemPolicyService;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.domain.entity.FileEntity;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.file.service.FileService;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemAddDTO;
import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.boot.module.business.customer.constant.CustomerStatusEnum;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import com.diluxue.diplus.boot.module.business.customer.service.CustomerArchiveService;
import com.diluxue.diplus.boot.module.business.product.item.audit.ProductItemSnapshotProvider;
import com.diluxue.diplus.boot.module.business.product.application.dao.ProductApplicationDao;
import com.diluxue.diplus.boot.module.business.product.item.constant.ProductItemFlowEnum;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemService;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemCustomerDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemTechDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductTechDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemTechEntity;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductSkuDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductBatchDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductMaterialActionDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemActionDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemFileReviewDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemImageUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemImageEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemAttachmentVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemCustomerUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemQueryDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductVolumeDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemSizeUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemBrandEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemCustomerEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemSizeEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductSetPartEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductSkuEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductBarcodeVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemBrandVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemCustomerVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemSizeVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductSetPartVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductSkuVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductPriceVO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 独立验证款号、子款、外部品牌和规格之间的权限边界。
 *
 * @author Codex
 * @since 2026/12/22
 */
class ProductItemAccessTest {

    /** 当前用户能访问的两个款号部门，品牌范围另行指定。 */
    private final ResolvedDataScope scope = new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, 8L, List.of(6L, 9L))
            .withProductStage(ResolvedDataScope.ProductStage.BOTH);
    /** 模拟 SQL 对款号、子款及品牌范围的筛选结果。 */
    private final ProductItemDao dao = mock(ProductItemDao.class);
    /** 模拟款号客户关系写入层。 */
    private final ProductItemCustomerDao customerDao = mock(ProductItemCustomerDao.class);
    /** 模拟跨模块客户服务协同。 */
    private final CustomerArchiveService customerArchives = mock(CustomerArchiveService.class);
    /** 用于断言被拒绝的请求未执行规格写入。 */
    private final ProductSkuDao skuDao = mock(ProductSkuDao.class);
    /** 模拟独立的产品记录范围。 */
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    /** 按操作启用最小的字段查看权限。 */
    private final FieldAccess fields = mock(FieldAccess.class);
    /** 触发真实的套装归属和启用验证。 */
    private final ProductItemServiceImpl service = new ProductItemServiceImpl(null, null, null, null, null,
            skuDao, null, null, null, null, null, fields, resolver, null, null);
    /** 测试操作的目标款号。 */
    private final ProductItemEntity item = new ProductItemEntity();
    /** 模拟父子关系在当前部门范围内存在。 */
    private final ProductSetPartEntity part = new ProductSetPartEntity();
    /** 以父款当前版本发起的规格动作。 */
    private final ProductItemActionDTO action = new ProductItemActionDTO();

    /** 构造跨部门的业务主键，授权是否可见由各个测试分别控制。 */
    @BeforeEach
    void setUp() {
        // 使用受控的范围和关系查询结果。
        ReflectionTestUtils.setField(service, "pageDesign",
                org.mockito.Mockito.mock(com.diluxue.diplus.boot.module.system.design.PageDesignService.class));
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        ReflectionTestUtils.setField(service, "customerDao", customerDao);
        ReflectionTestUtils.setField(service, "itemPolicy", mock(ProductItemPolicyService.class));
        ReflectionTestUtils.setField(service, "customerArchives", customerArchives);
        when(resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM)).thenReturn(scope);
        when(fields.canView("productItem", "skus")).thenReturn(true);
        // 构造父款、有效组成关系和同版本的操作。
        item.setId(7L);
        item.setDesignFlag(true);
        item.setSetFlag(true);
        item.setVersion(0);
        part.setId(17L);
        part.setSetItemId(7L);
        part.setChildItemId(12L);
        action.setId(7L);
        action.setVersion(0);
        action.setSkuId(47L);
    }

    /** 清理当前线程的临时授权源。 */
    @AfterEach
    void clearContext() {
        RequestUtil.remove();
    }

    /** 用真实应用权限交集和主档锁验证审核，只有资料存储和范围查询使用替身。 */
    private ProductItemTechDao prepareTechnical(String... grants) {
        RequestUtil.setRequestUser(requestUser(8L, false));
        RequestUtil.setOpenAccount(8L);
        UserPermission rights = new UserPermission();
        rights.setPermissionList(List.of(grants));
        RequestUtil.setPermissionSource(() -> rights);
        item.setCode("TECH-17");
        item.setName("样衣");
        item.setDisabledFlag(false);
        item.setSplitBrandFlag(false);
        item.setApprovedFlag(false);
        item.setMeasurementsApprovedFlag(false);
        item.setCraftsApprovedFlag(false);
        action.setSkuId(null);
        when(dao.lockItems(Set.of(item.getId()), scope)).thenReturn(List.of(item));
        for (String field : List.of("approvedFlag", "measurements", "crafts", "measurementsApprovedFlag", "craftsApprovedFlag")) {
            when(fields.canView("productItem", field)).thenReturn(true);
        }
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "item-tech-review"), ProductItemEntity.class);
        var scopes = mock(DataScopeOperations.class);
        ReflectionTestUtils.setField(service, "scopes", scopes);
        when(scopes.update(ArgumentMatchers.<LambdaUpdateWrapper<ProductItemEntity>>any(),
                eq(DataScopeTypeEnum.PRODUCT_ITEM), any())).thenAnswer(call -> call.getArgument(0));
        var storage = mock(ProductItemTechDao.class);
        ReflectionTestUtils.setField(service, "techDao", storage);
        return storage;
    }

    /** 历史主档的空组可以单独撤审，仍须符合字段权、方向、套装身份和当前主档版本。 */
    @Test
    void emptyHistoricalGroupsCanBeRevokedButNeverApproved() {
        prepareTechnical("product:item:query", "product:item:imagesApprove", "product:item:imagesRevoke",
                "product:item:attachmentsApprove", "product:item:attachmentsRevoke", "product:item:partsApprove", "product:item:partsRevoke");
        item.setImagesApprovedFlag(true);
        item.setAttachmentsApprovedFlag(true);
        item.setPartsApprovedFlag(true);
        when(dao.update(any(), any())).thenAnswer(call -> {
            ProductItemEntity patch = call.getArgument(0);
            assertEquals(item.getVersion(), patch.getVersion());
            if (patch.getImagesApprovedFlag() != null) item.setImagesApprovedFlag(patch.getImagesApprovedFlag());
            if (patch.getAttachmentsApprovedFlag() != null) item.setAttachmentsApprovedFlag(patch.getAttachmentsApprovedFlag());
            if (patch.getPartsApprovedFlag() != null) item.setPartsApprovedFlag(patch.getPartsApprovedFlag());
            item.setVersion(item.getVersion() + 1);
            return 1;
        });
        for (String group : List.of("images", "attachments", "parts")) {
            when(fields.canView("productItem", group)).thenReturn(true);
            String flag = group + "ApprovedFlag";
            assertEquals(UserErrorCode.NO_PERMISSION,
                    assertThrows(BusinessException.class, () -> service.reviewGroup(action, group, false)).getErrorCode());
            when(fields.canView("productItem", flag)).thenReturn(true);
            if ("parts".equals(group)) {
                item.setSetFlag(false);
                assertThrows(BusinessException.class, () -> service.reviewGroup(action, group, false));
                item.setSetFlag(true);
            }
            service.reviewGroup(action, group, false);
            assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT,
                    assertThrows(BusinessException.class, () -> service.reviewGroup(action, group, true)).getErrorCode());
            action.setVersion(item.getVersion());
            assertThrows(BusinessException.class, () -> service.reviewGroup(action, group, true));
            verify(fields, org.mockito.Mockito.atLeastOnce()).requireEdit("productItem", group);
        }
        assertFalse(item.getImagesApprovedFlag());
        assertFalse(item.getAttachmentsApprovedFlag());
        assertFalse(item.getPartsApprovedFlag());
        verify(dao, times(3)).update(any(), any());
    }

    /** 审核及撤销套装时，小主键子款必须先于套装一起锁定，锁内阶段变化不得仅审可见部分。 */
    @Test
    void setReviewLocksVisibleChildrenWithParentInPrimaryKeyOrder() {
        prepareTechnical("product:item:query", "product:item:queryDesignItem", "product:item:partsApprove", "product:item:partsRevoke");
        when(fields.canView("productItem", "parts")).thenReturn(true);
        when(fields.canView("productItem", "partsApprovedFlag")).thenReturn(true);
        item.setPartsApprovedFlag(false);
        part.setChildItemId(2L);
        var only = scope.withProductStage(ResolvedDataScope.ProductStage.DESIGN);
        when(resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM)).thenReturn(only);
        when(dao.readParts(7L, false, only)).thenReturn(List.of(part));
        when(dao.lockItems(Set.of(2L, 7L), only)).thenReturn(List.of(item));
        assertEquals(UserErrorCode.DATA_NOT_EXIST, assertThrows(BusinessException.class,
                () -> service.reviewGroup(action, "parts", true)).getErrorCode());
        verify(dao, never()).update(any(), any());

        var child = new ProductItemEntity();
        child.setId(2L);
        child.setOwnerSetId(7L);
        child.setDesignFlag(true);
        child.setSetFlag(false);
        child.setDisabledFlag(false);
        when(dao.lockItems(Set.of(2L, 7L), only)).thenAnswer(call -> {
            Collection<Long> ids = call.getArgument(0);
            assertEquals(List.of(2L, 7L), List.copyOf(ids));
            return List.of(child, item);
        });
        when(dao.update(any(), any())).thenReturn(1);
        service.reviewGroup(action, "parts", true);
        item.setPartsApprovedFlag(true);
        service.reviewGroup(action, "parts", false);
        verify(dao, times(3)).lockItems(Set.of(2L, 7L), only);
        verify(dao, never()).lockItems(Set.of(7L), only);
        verify(dao, times(2)).update(any(), any());
    }

    /** 启用原主档版本和读取范围，仅开放指定的文件操作。 */
    private ProductItemTechDao prepareFileRows(String... grants) {
        var storage = prepareTechnical(grants);
        item.setImagesApprovedFlag(false);
        item.setAttachmentsApprovedFlag(false);
        for (String key : List.of("images", "attachments", "imagesApprovedFlag", "attachmentsApprovedFlag")) {
            when(fields.canView("productItem", key)).thenReturn(true);
        }
        for (String key : List.of("productItemImage", "productItemAttachment")) {
            when(fields.canView(key, "approvedFlag")).thenReturn(true);
        }
        // 行审核只取已绑定文件的存在性，预览列表没有任何授权返回。
        var file = new FileEntity();
        file.setId(501L);
        var files = mock(FileService.class);
        when(files.listByIds(Set.of(501L))).thenReturn(List.of(file));
        ReflectionTestUtils.setField(service, "fileService", files);
        return storage;
    }

    /** 文件编号在两个资料组内可重复，款图还需匹配关系主键。 */
    private ProductItemFileReviewDTO fileAction(Long imageId) {
        var input = new ProductItemFileReviewDTO();
        input.setId(item.getId());
        input.setVersion(item.getVersion());
        input.setRows(List.of(new ProductItemFileReviewDTO.FileReviewRow(imageId, 501L, 3)));
        return input;
    }

    private ProductItemImageEntity image(Long id, Long fileId, int order, boolean approved) {
        var row = new ProductItemImageEntity();
        row.setId(id);
        row.setItemId(item.getId());
        row.setFileId(fileId);
        row.setImageType(3);
        row.setSortOrder(order);
        row.setApprovedFlag(approved);
        row.setVersion(3);
        return row;
    }

    private static ProductItemAttachmentVO attachment(Long fileId, boolean approved) {
        var row = new ProductItemAttachmentVO();
        row.setFileId(fileId);
        row.setApprovedFlag(approved);
        row.setVersion(3);
        return row;
    }

    /** 已开启整单审核、下单及送审均不授予行权限，也不阻止有独立授权的审核人。 */
    @Test
    void fileReviewUsesOriginalBindingRowAndItemVersionsWithoutEditPermission() {
        prepareFileRows("product:item:query", "product:item:queryFormalItem",
                "product:item:imagesRowApprove", "product:item:imagesRowRevoke");
        item.setDesignFlag(false);
        item.setApprovedFlag(true);
        item.setOrderAllowedFlag(true);
        item.setQuoteCustomerId(61L);
        var photo = image(41L, 501L, 1, false);
        when(dao.readImages(7L, false, scope)).thenReturn(List.of(photo));
        var input = fileAction(41L);
        when(dao.changeFileReviews(eq(item), eq(true), eq(input.getRows()), eq(true), eq(false), eq(8L), any(), eq(scope)))
                .thenReturn(1);
        when(dao.update(any(), any())).thenAnswer(call -> {
            ProductItemEntity patch = call.getArgument(0);
            assertEquals(item.getVersion(), patch.getVersion());
            assertNull(patch.getImagesApprovedFlag());
            assertNull(patch.getAttachmentsApprovedFlag());
            assertNull(patch.getOrderAllowedFlag());
            item.setVersion(item.getVersion() + 1);
            return 1;
        });
        service.reviewFileRows(input, "images", true);
        assertEquals(1, item.getVersion());
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, assertThrows(BusinessException.class,
                () -> service.reviewFileRows(input, "images", true)).getErrorCode());
        input.setVersion(1);
        photo.setApprovedFlag(true);
        photo.setVersion(4);
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, assertThrows(BusinessException.class,
                () -> service.reviewFileRows(input, "images", false)).getErrorCode());
        input.setRows(List.of(new ProductItemFileReviewDTO.FileReviewRow(41L, 501L, 4)));
        when(dao.changeFileReviews(eq(item), eq(true), eq(input.getRows()), eq(false), eq(false), eq(8L), any(), eq(scope)))
                .thenReturn(1);
        service.reviewFileRows(input, "images", false);
        assertEquals(2, item.getVersion());
        verify(fields, never()).requireEdit("productItem", "images");
        verify(dao, never()).readAttachments(any(), any());
        verify((FileService) ReflectionTestUtils.getField(service, "fileService"), never()).getFileListByIds(any());
    }

    /** 行操作无须正式编辑权，但所属套装转到不可见阶段后必须在读取文件前失败。 */
    @Test
    void fileReviewRequiresBothChildAndOwnerToBeInCurrentStageScope() {
        prepareFileRows("product:item:query", "product:item:queryDesignItem",
                "product:item:imagesRowApprove", "product:item:attachmentsRowRevoke");
        item.setSetFlag(false);
        item.setOwnerSetId(2L);
        var only = scope.withProductStage(ResolvedDataScope.ProductStage.DESIGN);
        when(resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM)).thenReturn(only);
        when(dao.lockItems(Set.of(2L, 7L), only)).thenReturn(List.of(item));
        var image = fileAction(41L);
        image.setOwnerSetId(2L);
        var attachment = fileAction(null);
        attachment.setOwnerSetId(2L);
        assertEquals(UserErrorCode.DATA_NOT_EXIST, assertThrows(BusinessException.class,
                () -> service.reviewFileRows(image, "images", true)).getErrorCode());
        assertEquals(UserErrorCode.DATA_NOT_EXIST, assertThrows(BusinessException.class,
                () -> service.reviewFileRows(attachment, "attachments", false)).getErrorCode());
        verify(dao, never()).readImages(any(), eq(false), any());
        verify(dao, never()).readAttachments(any(), any());
        verify(dao, never()).update(any(), any());
    }

    /** 独立动作权限、撤权、组合归属、整组锁及失效文件必须在推进主档前拦截。 */
    @Test
    void fileReviewRejectsWrongGroupStaleAndDuplicateRowsBeforeWriting() {
        prepareFileRows("product:item:query", "product:item:imagesRowApprove", "product:item:force", "product:item:imagesRevoke");
        var photo = image(41L, 501L, 1, false);
        when(dao.readImages(7L, false, scope)).thenReturn(List.of(photo));
        var input = fileAction(41L);
        assertThrows(BusinessException.class, () -> service.reviewFileRows(input, "images", false));
        assertThrows(BusinessException.class, () -> service.reviewFileRows(input, "attachments", true));
        input.setOwnerSetId(10L);
        assertThrows(BusinessException.class, () -> service.reviewFileRows(input, "images", true));
        input.setOwnerSetId(null);
        when(fields.canView("productItemImage", "approvedFlag")).thenReturn(false);
        assertEquals(UserErrorCode.NO_PERMISSION, assertThrows(BusinessException.class,
                () -> service.reviewFileRows(input, "images", true)).getErrorCode());
        when(fields.canView("productItemImage", "approvedFlag")).thenReturn(true);
        item.setImagesApprovedFlag(true);
        assertThrows(BusinessException.class, () -> service.reviewFileRows(input, "images", true));
        item.setImagesApprovedFlag(false);
        item.setDisabledFlag(true);
        assertThrows(BusinessException.class, () -> service.reviewFileRows(input, "images", true));
        item.setDisabledFlag(false);
        assertThrows(BusinessException.class, () -> service.reviewFileRows(fileAction(null), "images", true));
        assertThrows(BusinessException.class, () -> service.reviewFileRows(fileAction(42L), "images", true));
        input.setRows(List.of(input.getRows().getFirst(), input.getRows().getFirst()));
        assertThrows(BusinessException.class, () -> service.reviewFileRows(input, "images", true));
        // 关系仍在，文件已被移除。
        photo.setFileId(502L);
        input.setRows(List.of(new ProductItemFileReviewDTO.FileReviewRow(41L, 502L, 3)));
        assertThrows(BusinessException.class, () -> service.reviewFileRows(input, "images", true));
        verify(dao, never()).changeFileReviews(any(), eq(true), any(), eq(true), eq(false), any(), any(), any());
        verify(dao, never()).update(any(), any());
    }

    /** 同一个文件可分别用作图片和附件。正文与归属不一致、错报图片行或批量命中不足均不得推进主档。 */
    @Test
    void attachmentReviewMatchesTheOriginalJsonAndRollsBackPartialWrites() {
        var storage = prepareFileRows("product:item:query", "product:item:queryFormalItem", "product:item:attachmentsRowApprove");
        item.setDesignFlag(false);
        var tech = new ProductItemTechEntity();
        tech.setAttachments(List.of("502", "501"));
        when(storage.selectById(7L)).thenReturn(tech);
        var link = attachment(501L, false);
        var input = fileAction(null);
        when(dao.readAttachments(7L, scope)).thenReturn(List.of(link));
        assertThrows(BusinessException.class, () -> service.reviewFileRows(input, "attachments", true));
        when(dao.readAttachments(7L, scope)).thenReturn(List.of(link, attachment(502L, false)));
        assertThrows(BusinessException.class, () -> service.reviewFileRows(fileAction(41L), "attachments", true));
        when(dao.changeFileReviews(eq(item), eq(false), eq(input.getRows()), eq(true), eq(false), eq(8L), any(), eq(scope)))
                .thenReturn(0, 1);
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, assertThrows(BusinessException.class,
                () -> service.reviewFileRows(input, "attachments", true)).getErrorCode());
        verify(dao, never()).update(any(), any());
        when(dao.update(any(), any())).thenReturn(1);
        service.reviewFileRows(input, "attachments", true);
        verify(dao).update(any(), any());
        verify(dao, never()).readImages(any(), eq(false), any());
        verify(fields, never()).requireEdit("productItem", "attachments");
    }

    /** 整组审核沿用原权限，须覆盖已单审和未审的所有有效行。撤审即使文件已失效仍可解锁。 */
    @Test
    void originalGroupGrantCoversAllRowsAndCanReleaseMissingFiles() {
        var storage = prepareFileRows("product:item:query", "product:item:attachmentsApprove", "product:item:attachmentsRevoke");
        when(fields.canView("productItemAttachment", "approvedFlag")).thenReturn(false);
        var tech = new ProductItemTechEntity();
        tech.setAttachments(List.of("501"));
        when(storage.selectById(7L)).thenReturn(tech);
        var link = attachment(501L, true);
        when(dao.readAttachments(7L, scope)).thenReturn(List.of(link));
        when(dao.changeFileReviews(eq(item), eq(false), any(), eq(true), eq(true), eq(8L), any(), eq(scope))).thenReturn(1);
        when(dao.update(any(), any())).thenReturn(1);
        service.reviewGroup(action, "attachments", true);
        item.setVersion(1);
        item.setAttachmentsApprovedFlag(true);
        action.setVersion(1);
        link.setVersion(4);
        when(dao.readAttachments(7L, scope)).thenReturn(List.of(link, attachment(502L, true)));
        tech.setAttachments(List.of("502", "501"));
        var ordered = List.of(new ProductItemFileReviewDTO.FileReviewRow(null, 502L, 3),
                new ProductItemFileReviewDTO.FileReviewRow(null, 501L, 4));
        when(dao.changeFileReviews(eq(item), eq(false), eq(ordered), eq(false), eq(true), eq(8L), any(), eq(scope))).thenReturn(2);
        service.reviewGroup(action, "attachments", false);
        verify(dao, times(2)).update(any(), any());
        verify(fields, times(2)).requireEdit("productItem", "attachments");
    }

    /** 款图保护排序键、关系和用途，也防止调整其他行的排序号越过锁定行。 */
    @Test
    void reviewedImagesCannotBeReplacedMovedOrDeletedWithTheStyle() {
        prepareFileRows("product:item:query", "product:item:update", "product:item:force");
        var old = List.of(image(40L, 500L, 1, false), image(41L, 501L, 2, true), image(42L, 502L, 3, false));
        when(dao.readImages(7L, false, scope)).thenReturn(old);
        var forms = com.diluxue.diplus.base.common.util.BeanUtil.copyList(old, ProductItemImageUpdateDTO.class);
        Runnable save = () -> ReflectionTestUtils.invokeMethod(service, "syncImages", item, forms);
        assertDoesNotThrow(save::run);
        forms.getFirst().setSortOrder(4);
        assertThrows(BusinessException.class, save::run);
        forms.getFirst().setSortOrder(1);
        forms.get(1).setImageType(1);
        assertThrows(BusinessException.class, save::run);
        forms.get(1).setImageType(3);
        forms.get(1).setFileId(800L);
        assertThrows(BusinessException.class, save::run);
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service,
                "syncImages", item, List.of(forms.getFirst(), forms.getLast())));
        verify(dao, never()).changeImagesDeleted(any(), eq(true), any());
        when(dao.hasApprovedFiles(item.getId(), scope)).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.delete(action));
        verify(dao).hasApprovedFiles(item.getId(), scope);
    }

    /** 附件按正文顺序核对，移除前面的未审文件不会解绑后面的已审文件。 */
    @Test
    void reviewedAttachmentsKeepIdentityAcrossChangesToUnreviewedRows() {
        var storage = prepareFileRows("product:item:query", "product:item:update", "product:item:force");
        var tech = new ProductItemTechEntity();
        tech.setId(7L);
        tech.setAttachments(List.of("502", "501", "503"));
        when(storage.selectById(7L)).thenReturn(tech);
        when(dao.readAttachments(7L, scope)).thenReturn(List.of(attachment(501L, true), attachment(502L, false), attachment(503L, false)));
        var patch = new ProductItemUpdateDTO();
        Runnable save = () -> ReflectionTestUtils.invokeMethod(service, "syncTech", item.getId(), patch, item);
        patch.setAttachments(List.of("502", "503"));
        assertThrows(BusinessException.class, save::run);
        patch.setAttachments(List.of("503", "501", "502"));
        assertThrows(BusinessException.class, save::run);
        verify(dao, never()).retireAttachments(any(), any(), any());
        patch.setAttachments(List.of("501", "503"));
        when(dao.retireAttachments(7L, List.of(502L), scope)).thenReturn(1);
        when(storage.updateById(any(ProductItemTechEntity.class))).thenReturn(1);
        assertDoesNotThrow(save::run);
        verify(dao).retireAttachments(7L, List.of(502L), scope);
        verify(dao, never()).bindAttachments(any(), any());
    }

    /** 两组分别审核、撤审，共用款号版本，审核人无需资料修改权。 */
    @Test
    void independentTechnicalReviewUsesVersionAndDoesNotRequireDetailEditing() {
        var storage = prepareTechnical("product:item:query", "product:item:measurementsApprove", "product:item:measurementsRevoke",
                "product:item:craftsApprove", "product:item:craftsRevoke");
        var tech = new ProductItemTechEntity();
        tech.setMeasurements(List.of(new ProductTechDTO.Measurement()));
        tech.setCrafts(List.of(new ProductTechDTO.Craft()));
        when(storage.selectById(item.getId())).thenReturn(tech);
        when(dao.update(any(), any())).thenAnswer(call -> {
            ProductItemEntity patch = call.getArgument(0);
            assertEquals(item.getVersion(), patch.getVersion());
            assertNull(patch.getApprovedFlag());
            assertNull(patch.getOrderAllowedFlag());
            assertNull(patch.getAttachmentsApprovedFlag());
            assertTrue((patch.getMeasurementsApprovedFlag() != null) != (patch.getCraftsApprovedFlag() != null));
            if (patch.getMeasurementsApprovedFlag() != null) item.setMeasurementsApprovedFlag(patch.getMeasurementsApprovedFlag());
            if (patch.getCraftsApprovedFlag() != null) item.setCraftsApprovedFlag(patch.getCraftsApprovedFlag());
            item.setVersion(item.getVersion() + 1);
            return 1;
        });
        service.reviewGroup(action, "measurements", true);
        assertTrue(item.getMeasurementsApprovedFlag());
        assertFalse(item.getCraftsApprovedFlag());
        var stale = assertThrows(BusinessException.class, () -> service.reviewGroup(action, "crafts", true));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, stale.getErrorCode());
        action.setVersion(item.getVersion());
        assertThrows(BusinessException.class, () -> service.reviewGroup(action, "measurements", true));
        service.reviewGroup(action, "crafts", true);
        action.setVersion(item.getVersion());
        // 即使旧正文缺失，具备撤审权限者仍能解除对应锁。
        when(storage.selectById(item.getId())).thenReturn(null);
        service.reviewGroup(action, "measurements", false);
        assertTrue(item.getCraftsApprovedFlag());
        assertFalse(item.getMeasurementsApprovedFlag());
        action.setVersion(item.getVersion());
        service.reviewGroup(action, "crafts", false);
        assertFalse(item.getCraftsApprovedFlag());
        verify(fields, never()).requireEdit(eq("productItem"), any());
        verify(dao, times(4)).update(any(), any());
    }

    /** 缺方向权限、状态隐藏、资料未保存、伪造所属套装或夹带字段均拒绝。 */
    @Test
    void technicalReviewRejectsHiddenStateWrongDirectionEmptyRowsAndExtraData() {
        var storage = prepareTechnical("product:item:query", "product:item:craftsApprove");
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> service.reviewGroup(action, "crafts", false)).getErrorCode());
        when(fields.canView("productItem", "craftsApprovedFlag")).thenReturn(false);
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> service.reviewGroup(action, "crafts", true)).getErrorCode());
        when(fields.canView("productItem", "craftsApprovedFlag")).thenReturn(true);
        action.setRowExtensions(Map.of("color", List.of("蓝")));
        assertThrows(BusinessException.class, () -> service.reviewGroup(action, "crafts", true));
        action.setRowExtensions(null);
        action.setOwnerSetId(99L);
        assertThrows(BusinessException.class, () -> service.reviewGroup(action, "crafts", true));
        action.setOwnerSetId(null);
        item.setDisabledFlag(true);
        assertThrows(BusinessException.class, () -> service.reviewGroup(action, "crafts", true));
        item.setDisabledFlag(false);
        verifyNoInteractions(storage);
        assertThrows(BusinessException.class, () -> service.reviewGroup(action, "crafts", true));
        verify(storage).selectById(item.getId());
        verify(dao, never()).update(any(), any());
    }

    /** 正常保存和已审强改均禁止更改已审组，动态值不能绕开正文锁。 */
    @Test
    void ordinaryAndForcedSaveRespectTechnicalBodyRowsAndDynamicValues() {
        var storage = prepareTechnical("product:item:query", "product:item:update", "product:item:force");
        var tech = new ProductItemTechEntity();
        tech.setId(item.getId());
        var craft = new ProductTechDTO.Craft();
        craft.setId(40L);
        craft.setPosition("领口");
        craft.setInstruction("包边");
        tech.setCrafts(List.of(craft));
        var measurement = new ProductTechDTO.Measurement();
        measurement.setId(41L);
        measurement.setPosition("衣长");
        measurement.setLength(new BigDecimal("101.0000"));
        tech.setMeasurements(List.of(measurement));
        when(storage.selectById(item.getId())).thenReturn(tech);
        item.setMeasurementsApprovedFlag(true);
        item.setCraftsApprovedFlag(true);
        var form = new ProductItemUpdateDTO();
        form.setId(item.getId());
        form.setVersion(item.getVersion());
        when(fields.merge(any(ProductItemUpdateDTO.class), eq(form))).thenAnswer(call -> {
            ProductItemUpdateDTO merged = call.getArgument(0);
            merged.setMeasurements(form.getMeasurements());
            merged.setCrafts(form.getCrafts());
            merged.setOperations(form.getOperations());
            return merged;
        });
        var received = new ProductTechDTO.Measurement();
        received.setId(41L);
        received.setPosition("衣长");
        received.setLength(new BigDecimal("101"));
        form.setMeasurements(List.of(received));
        // 单位未变，只省略小数尾零时允许原样回传且不推进版本。
        service.update(form);
        verify(dao, never()).update(any(), any());
        received.setLength(new BigDecimal("100"));
        assertTrue(assertThrows(BusinessException.class, () -> service.update(form)).getMessage().contains("尺寸表已审核"));
        form.setMeasurements(null);
        form.setCrafts(List.of());
        assertTrue(assertThrows(BusinessException.class, () -> service.update(form)).getMessage().contains("工艺说明已审核"));
        item.setApprovedFlag(true);
        assertTrue(assertThrows(BusinessException.class, () -> service.forceUpdate(form)).getMessage().contains("工艺说明已审核"));
        var pages = mock(PageDesignService.class);
        ReflectionTestUtils.setField(service, "pageDesign", pages);
        var posted = new ProductTechDTO.Craft();
        posted.setId(40L);
        posted.setPosition("领口");
        posted.setInstruction("包边");
        posted.setRowExtensions(Map.of("process", List.of("加固")));
        form.setCrafts(List.of(posted));
        when(pages.saveRows(eq("productItem"), eq(item.getId()), eq("crafts"), any(),
                eq(List.of(40L)), eq(List.of(40L)), eq(false))).thenReturn(true);
        assertTrue(assertThrows(BusinessException.class, () -> service.forceUpdate(form)).getMessage().contains("工艺说明已审核"));
        when(fields.canView("productItem", "craftsApprovedFlag")).thenReturn(false);
        form.setCrafts(List.of());
        assertEquals(UserErrorCode.NO_PERMISSION, assertThrows(BusinessException.class, () -> service.forceUpdate(form)).getErrorCode());
        verify(storage, never()).updateById(any(ProductItemTechEntity.class));
        verify(dao, never()).update(any(), any());
        // 二次工艺独立于两组审核，保留已审核正文。
        form.setCrafts(null);
        var operation = new ProductTechDTO.Operation();
        operation.setId(42L);
        operation.setName("绣花");
        tech.setOperations(List.of(operation));
        form.setOperations(List.of());
        when(storage.updateById(any(ProductItemTechEntity.class))).thenReturn(1);
        when(dao.update(any(), any())).thenReturn(1);
        service.forceUpdate(form);
        verify(fields).requireEdit("productItem", "operations");
        verify(storage).updateById(any(ProductItemTechEntity.class));
    }

    /** 已审组拒绝预览写入，状态撤权不影响获准导出；整款移除同样检查既有子组。 */
    @Test
    void technicalPreviewAndDeletionRespectReadonlyStatus() {
        prepareTechnical("product:item:query");
        var workbook = new PageWorkbook(null, fields);
        var detail = new ProductItemVO();
        var access = MvcConfig.fieldAccess();
        for (String group : List.of("measurements", "crafts")) {
            assertFalse(access.definition("productItem", group + "ApprovedFlag").editable());
            detail.setMeasurementsApprovedFlag(true);
            detail.setCraftsApprovedFlag(true);
            assertThrows(BusinessException.class, () -> workbook.scopeProductRows(detail, group, null, true));
            detail.setMeasurementsApprovedFlag(false);
            detail.setCraftsApprovedFlag(false);
            workbook.scopeProductRows(detail, group, null, true);
            when(fields.canView("productItem", group + "ApprovedFlag")).thenReturn(false);
            assertThrows(BusinessException.class, () -> workbook.scopeProductRows(detail, group, null, true));
            workbook.scopeProductRows(detail, group, null, false);
        }
        item.setCraftsApprovedFlag(true);
        assertThrows(BusinessException.class, () -> service.delete(action));
        item.setCraftsApprovedFlag(false);
        item.setMeasurementsApprovedFlag(true);
        assertThrows(BusinessException.class, () -> service.delete(action));
        verify(dao, never()).update(any(), any());
    }

    /** 准备一个启用、未审、未授予下单许可的独立款号，仅授予测试指定的操作权限。 */
    private ProductBatchDTO orderSelection(String... actions) {
        RequestUtil.setRequestUser(requestUser(8L, false));
        var permission = new UserPermission();
        permission.setPermissionList(List.of(actions));
        RequestUtil.setPermissionSource(() -> permission);
        item.setDisabledFlag(false);
        item.setApprovedFlag(false);
        item.setDesignFlag(true);
        item.setOrderAllowedFlag(false);
        var row = new ProductBatchDTO.Row();
        row.setId(item.getId());
        row.setVersion(item.getVersion());
        var batch = new ProductBatchDTO();
        batch.setRows(List.of(row));
        return batch;
    }

    /** 未审核设计款允许下单 -> 已审正式款取消 -> 确认旧版本及重复操作均无法再写。 */
    @Test
    void orderAllowanceUsesCurrentVersionAndClearsTimeWithoutChangingApprovalOrDesign() {
        // 仅开放下单许可的查看权，不授权审核、设计或时间字段。
        var batch = orderSelection("product:item:query", "product:item:allowOrder", "product:item:cancelOrder");
        var row = batch.getRows().get(0);
        when(fields.canView("productItem", "orderAllowedFlag")).thenReturn(true);
        when(dao.lockItems(Set.of(item.getId()), scope)).thenReturn(List.of(item));
        // 用真实的批量和逐款服务路径验证范围、列名、旧值及乐观锁版本。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "item-order"), ProductItemEntity.class);
        var scopes = mock(DataScopeOperations.class);
        ReflectionTestUtils.setField(service, "scopes", scopes);
        when(scopes.update(ArgumentMatchers.<LambdaUpdateWrapper<ProductItemEntity>>any(),
                eq(DataScopeTypeEnum.PRODUCT_ITEM), any())).thenAnswer(call -> call.getArgument(0));
        @SuppressWarnings("unchecked")
        ObjectProvider<ProductItemService> audited = mock(ObjectProvider.class);
        when(audited.getObject()).thenReturn(service);
        ReflectionTestUtils.setField(service, "auditedItems", audited);
        when(dao.update(any(), any())).thenAnswer(call -> {
            ProductItemEntity patch = call.getArgument(0);
            LambdaUpdateWrapper<ProductItemEntity> update = call.getArgument(1);
            assertEquals(item.getVersion(), patch.getVersion());
            assertNull(patch.getDesignFlag());
            assertNull(patch.getApprovedFlag());
            String where = update.getSqlSegment();
            assertTrue(where.contains("order_allowed_flag") && where.contains("disabled_flag"));
            assertTrue(where.contains("quote_customer_id IS NULL"));
            assertFalse(where.contains("approved_flag") || where.contains("design_flag"));
            assertEquals(!item.getOrderAllowedFlag(), patch.getOrderAllowedFlag());
            if (patch.getOrderAllowedFlag()) {
                assertNotNull(patch.getOrderAllowedTime());
            } else {
                // 清空时间需显式进入 SET，不能依赖空属性的默认更新策略。
                assertNull(patch.getOrderAllowedTime());
                assertTrue(update.getSqlSet().contains("order_allowed_time"));
                assertTrue(update.getParamNameValuePairs().containsValue(null));
            }
            // 模拟数据库应用补丁并自增版本。
            item.setOrderAllowedFlag(patch.getOrderAllowedFlag());
            item.setOrderAllowedTime(patch.getOrderAllowedTime());
            item.setVersion(item.getVersion() + 1);
            return 1;
        });
        service.applyFlow(batch, ProductItemFlowEnum.ALLOW_ORDER);
        assertTrue(item.getOrderAllowedFlag());
        assertNotNull(item.getOrderAllowedTime());
        var conflict = assertThrows(BusinessException.class, () -> service.applyFlow(batch, ProductItemFlowEnum.CANCEL_ORDER));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, conflict.getErrorCode());
        row.setVersion(item.getVersion());
        assertThrows(BusinessException.class, () -> service.applyFlow(batch, ProductItemFlowEnum.ALLOW_ORDER));
        // 审核及转正不能改变许可，也不构成取消前置条件。
        item.setApprovedFlag(true);
        item.setDesignFlag(false);
        service.applyFlow(batch, ProductItemFlowEnum.CANCEL_ORDER);
        assertFalse(item.getOrderAllowedFlag());
        assertNull(item.getOrderAllowedTime());
        row.setVersion(item.getVersion());
        assertThrows(BusinessException.class, () -> service.applyFlow(batch, ProductItemFlowEnum.CANCEL_ORDER));
        verify(dao, times(2)).update(any(), any());
        verify(fields, never()).requireEdit("productItem", "orderAllowedFlag");
    }

    /** 查询、允许、取消及标记查看相互独立，批量入口拒绝无关字段或重复目标。 */
    @Test
    void orderAllowanceRejectsMissingRightsAndUnrelatedBatchFieldsBeforeLocking() {
        var noQuery = orderSelection("product:item:allowOrder");
        assertThrows(BusinessException.class, () -> service.applyFlow(noQuery, ProductItemFlowEnum.ALLOW_ORDER));
        var batch = orderSelection("product:item:query", "product:item:allowOrder");
        var denied = assertThrows(BusinessException.class, () -> service.applyFlow(batch, ProductItemFlowEnum.ALLOW_ORDER));
        assertEquals(UserErrorCode.NO_PERMISSION, denied.getErrorCode());
        when(fields.canView("productItem", "orderAllowedFlag")).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.applyFlow(batch, ProductItemFlowEnum.CANCEL_ORDER));
        var row = batch.getRows().get(0);
        assertThrows(BusinessException.class, () -> service.applyFlowRow(row, batch, ProductItemFlowEnum.CANCEL_ORDER));
        batch.setCategoryId(3L);
        assertThrows(BusinessException.class, () -> service.applyFlow(batch, ProductItemFlowEnum.ALLOW_ORDER));
        batch.setCategoryId(null);
        row.setFileId(10L);
        assertThrows(BusinessException.class, () -> service.applyFlow(batch, ProductItemFlowEnum.ALLOW_ORDER));
        row.setFileId(null);
        batch.setRows(List.of(row, row));
        assertThrows(BusinessException.class, () -> service.applyFlow(batch, ProductItemFlowEnum.ALLOW_ORDER));
        verifyNoInteractions(dao);
    }

    /** 停用、已送审、内建款或混入范围外目标时，不得只处理可见部分。 */
    @Test
    void orderAllowanceRejectsDisabledSubmittedOwnedAndPartlyVisibleSelections() {
        var batch = orderSelection("product:item:query", "product:item:allowOrder");
        var row = batch.getRows().get(0);
        when(fields.canView("productItem", "orderAllowedFlag")).thenReturn(true);
        when(dao.lockItems(Set.of(item.getId()), scope)).thenReturn(List.of(item));
        item.setDisabledFlag(true);
        assertThrows(BusinessException.class, () -> service.applyFlowRow(row, batch, ProductItemFlowEnum.ALLOW_ORDER));
        item.setDisabledFlag(false);
        item.setQuoteCustomerId(19L);
        assertThrows(BusinessException.class, () -> service.applyFlowRow(row, batch, ProductItemFlowEnum.ALLOW_ORDER));
        item.setQuoteCustomerId(null);
        item.setOwnerSetId(9L);
        assertThrows(BusinessException.class, () -> service.applyFlow(batch, ProductItemFlowEnum.ALLOW_ORDER));
        item.setOwnerSetId(null);
        var missing = new ProductBatchDTO.Row();
        missing.setId(12L);
        missing.setVersion(0);
        batch.setRows(List.of(row, missing));
        when(dao.lockItems(Set.of(7L, 12L), scope)).thenReturn(List.of(item));
        assertThrows(BusinessException.class, () -> service.applyFlow(batch, ProductItemFlowEnum.ALLOW_ORDER));
        verify(dao, never()).update(any(), any());
    }

    /** 仅改扩展、同步同类及生成款色均遵守下单锁，强改仍要求已审并通过独立授权。 */
    @Test
    void allowedOrdersLockExtensionsAndPeerEditsWithoutExpandingForcedUpdates() {
        var batch = orderSelection("product:item:query", "product:item:force", "product:item:update");
        var row = batch.getRows().get(0);
        item.setOrderAllowedFlag(true);
        when(dao.lockItems(Set.of(item.getId()), scope)).thenReturn(List.of(item));
        when(fields.canView("productItem", "approvedFlag")).thenReturn(true);
        var form = new ProductItemUpdateDTO();
        form.setId(item.getId());
        form.setVersion(item.getVersion());
        form.setExtensions(Map.of("memo", List.of("修改")));
        RequestUtil.recordSubmittedProperties(form, Set.of("id", "version", "extensions"));
        var pageDesign = mock(PageDesignService.class);
        ReflectionTestUtils.setField(service, "pageDesign", pageDesign);
        // 隐藏状态时不能从拒绝提示推断许可。
        var hidden = assertThrows(BusinessException.class, () -> service.update(form));
        assertEquals("款号当前不可编辑", hidden.getMessage());
        when(fields.canView("productItem", "orderAllowedFlag")).thenReturn(true);
        assertTrue(assertThrows(BusinessException.class, () -> service.update(form)).getMessage().contains("先取消下单"));
        assertThrows(BusinessException.class, () -> service.applyFlowRow(row, batch, ProductItemFlowEnum.SYNC));
        assertThrows(BusinessException.class, () -> service.applyFlowRow(row, batch, ProductItemFlowEnum.COLORS));
        assertThrows(BusinessException.class, () -> service.forceUpdate(form));
        verifyNoInteractions(pageDesign);
        item.setApprovedFlag(true);
        service.forceUpdate(form);
        verify(pageDesign).save("productItem", item.getId(), form.getExtensions(), false);
        assertTrue(item.getOrderAllowedFlag());
    }

    /** 表头、导出、回显及历史日志不得通过授权时间反推已隐藏的许可。 */
    @Test
    void hiddenOrderAllowanceAlsoBlocksTimeFiltersAndHistory() {
        var query = new ProductItemQueryDTO();
        query.setOrderAllowedFlag(false);
        assertThrows(BusinessException.class, () -> service.queryPage(query));
        assertThrows(BusinessException.class, () -> service.exportDetails(query));
        query.setOrderAllowedFlag(null);
        var sort = new PageParam.HeaderSort();
        sort.setField("orderAllowedTime");
        sort.setAsc(true);
        query.setHeaderSort(sort);
        when(fields.canView("productItem", "orderAllowedTime")).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.exportDetails(query));
        query.setHeaderSort(null);
        var filter = new PageParam.HeaderFilter();
        filter.setField("orderAllowedTime");
        filter.setValue("2026");
        query.setHeaderFilters(List.of(filter));
        assertThrows(BusinessException.class, () -> service.queryPage(query));
        verifyNoInteractions(dao);
        // 实际字段目录必须只读，时间单独授权时也要清空服务层值。
        var access = MvcConfig.fieldAccess();
        assertFalse(access.definition("productItem", "orderAllowedFlag").editable());
        assertFalse(access.definition("productItem", "orderAllowedTime").editable());
        var view = new ProductItemVO();
        view.setOrderAllowedFlag(true);
        view.setOrderAllowedTime(LocalDateTime.of(2026, 12, 31, 10, 0));
        ReflectionTestUtils.invokeMethod(service, "maskOrderAllowance", List.of(view));
        assertNull(view.getOrderAllowedFlag());
        assertNull(view.getOrderAllowedTime());
        var provider = new ProductItemSnapshotProvider(dao, null, resolver, access, new ObjectMapper());
        RequestUtil.setRequestUser(requestUser(8L, false));
        for (boolean visible : List.of(false, true)) {
            var permission = new UserPermission();
            permission.setFieldPermissions(List.of(
                    new UserPermission.FieldGrant("productItem", "orderAllowedFlag", visible, false),
                    new UserPermission.FieldGrant("productItem", "orderAllowedTime", true, false)));
            RequestUtil.setPermissionSource(() -> permission);
            assertEquals(visible, Boolean.TRUE.equals(ReflectionTestUtils.invokeMethod(provider, "canViewChange", "orderAllowedTime")));
        }
    }

    /** 执行流程：两款共用同一品牌 -> 合并来源查询 -> 按来源可见范围投影，并维持主品牌顺序。 */
    @Test
    void pageBrandsUseSeparateScopesAndOneLookupPerPage() {
        orderSelection("product:item:query", "product:brand:query");
        RequestUtil.setOpenAccount(8L);
        var brands = new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, 8L, List.of(9L));
        when(resolver.resolve(DataScopeTypeEnum.PRODUCT_BRAND)).thenReturn(brands);
        when(fields.canView("productItem", "brands")).thenReturn(true);
        when(fields.canView("productBrand", "name")).thenReturn(true);
        var first = new ProductItemVO();
        first.setId(7L);
        var second = new ProductItemVO();
        second.setId(9L);
        var main = brandLink(7L, 31L, null);
        var shared = brandLink(7L, 21L, null);
        var same = brandLink(9L, 21L, null);
        when(dao.pageBrandLinks(List.of(7L, 9L), scope)).thenReturn(List.of(
                main, brandLink(7L, 41L, null), shared, same, brandLink(9L, 51L, null)));
        var ids = List.of(31L, 41L, 21L, 51L);
        when(dao.queryBrandNames(ids, brands)).thenReturn(List.of(
                brandLink(null, 21L, "共用"), brandLink(null, 31L, "主品牌"), brandLink(null, 51L, " ")));
        ReflectionTestUtils.invokeMethod(service, "fillPageBrands", List.of(first, second), scope);
        assertEquals(List.of(main, shared), first.getBrands());
        assertEquals(List.of(same), second.getBrands());
        assertEquals("主品牌", main.getBrandName());
        assertEquals("共用", shared.getBrandName());
        assertEquals("共用", same.getBrandName());
        verify(dao, times(1)).pageBrandLinks(List.of(7L, 9L), scope);
        verify(dao, times(1)).queryBrandNames(ids, brands);
    }

    /** 执行流程：先缺查询权，再分别收回来源名称和主档关系字段，最后核准范围内外精确筛选。 */
    @Test
    void brandFilterAndPageDisplayRequireBothFieldsQueryAndRecordScope() {
        var query = new ProductItemQueryDTO();
        query.setBrandId(21L);
        var itemRow = new ProductItemVO();
        itemRow.setId(7L);
        var brandScope = new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, 8L, List.of(9L));
        when(resolver.resolve(DataScopeTypeEnum.PRODUCT_BRAND)).thenReturn(brandScope);
        RequestUtil.setOpenAccount(8L);
        for (int mode = 0; mode < 4; mode++) {
            if (mode == 0) orderSelection("product:item:query");
            else orderSelection("product:item:query", "product:brand:query");
            when(fields.canView("productBrand", "name")).thenReturn(mode != 1);
            when(fields.canView("productItem", "brands")).thenReturn(mode != 2);
            if (mode < 3) {
                ReflectionTestUtils.invokeMethod(service, "fillPageBrands", List.of(itemRow), scope);
                assertTrue(itemRow.getBrands() == null || itemRow.getBrands().isEmpty());
            }
            assertEquals(UserErrorCode.NO_PERMISSION,
                    assertThrows(BusinessException.class, () -> service.queryPage(query)).getErrorCode());
            assertEquals(UserErrorCode.NO_PERMISSION,
                    assertThrows(BusinessException.class, () -> service.exportDetails(query)).getErrorCode());
            if (mode < 3) verifyNoInteractions(dao);
        }
        verify(dao, times(2)).queryBrandNames(List.of(21L), brandScope);
        when(dao.queryBrandNames(List.of(21L), brandScope)).thenReturn(List.of(brandLink(null, 21L, "共用")));
        assertDoesNotThrow(() -> { ReflectionTestUtils.invokeMethod(service, "checkOrderFilters", query); });
    }

    /** 构造独立的关系投影或品牌范围内的来源行。 */
    private static ProductItemBrandVO brandLink(Long itemId, Long brandId, String name) {
        var link = new ProductItemBrandVO();
        link.setItemId(itemId);
        link.setBrandId(brandId);
        link.setBrandName(name);
        return link;
    }

    /** 执行流程：隐藏阶段 -> 拒绝查、导出及指定阶段创建 -> 仅开放阶段字段仍不能代替查询权限。 */
    @Test
    void stageFilterAndExplicitCreationCannotProbeHiddenStages() {
        orderSelection("product:item:query", "product:item:add");
        var query = new ProductItemQueryDTO();
        var input = new ProductItemAddDTO();
        // 两个入口都应保护，不能用正式款 false 绕过校验。
        for (boolean stage : List.of(false, true)) {
            query.setDesignFlag(stage);
            input.setInitialDesignFlag(stage);
            assertThrows(BusinessException.class, () -> service.queryPage(query));
            assertThrows(BusinessException.class, () -> service.exportDetails(query));
            for (boolean archive : List.of(false, true)) {
                assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "createAggregate", input, archive));
            }
        }
        // 只有建档和阶段字段可见时，不能从指定阶段建档探知同码已删除历史。
        orderSelection("product:item:add");
        when(fields.canView("productItem", "designFlag")).thenReturn(true);
        for (boolean archive : List.of(false, true)) {
            assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "createAggregate", input, archive));
        }
        verifyNoInteractions(dao);
    }

    /** 单一设计权限不能用默认值建正式款，双权仍按原默认值建正式款，撤权后没有隐式授权。 */
    @Test
    void creationStageRequiresAnAuthorizedDefaultOrExplicitChoice() {
        for (var stage : ResolvedDataScope.ProductStage.values()) {
            when(resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM)).thenReturn(scope.withProductStage(stage));
            if (stage == ResolvedDataScope.ProductStage.NONE || stage == ResolvedDataScope.ProductStage.UNRESOLVED) {
                assertThrows(BusinessException.class,
                        () -> ReflectionTestUtils.invokeMethod(service, "creationStage", (Object) null));
            } else {
                Boolean selected = ReflectionTestUtils.invokeMethod(service, "creationStage", (Object) null);
                assertEquals(Boolean.valueOf(stage == ResolvedDataScope.ProductStage.DESIGN), selected);
            }
            for (Boolean requested : List.of(false, true)) {
                if (stage.allows(requested)) {
                    Boolean selected = ReflectionTestUtils.invokeMethod(service, "creationStage", requested);
                    assertEquals(requested, selected);
                } else {
                    assertThrows(BusinessException.class,
                            () -> ReflectionTestUtils.invokeMethod(service, "creationStage", requested));
                }
            }
        }
        verifyNoInteractions(dao);
    }

    /** 锁定实际正式款后，受限账号的扩展值、强改、同码恢复、同步、生成款色均应被拒绝。 */
    @Test
    void formalEditIsIndependentOfForceAndNormalUpdate() {
        String query = "product:item:query";
        String update = "product:item:update";
        String extra = "product:item:editFormalItem";
        var batch = orderSelection(query, update, "product:item:force", "product:item:queryFormalItem");
        item.setDesignFlag(false);
        when(fields.canView("productItem", "approvedFlag")).thenReturn(true);
        when(dao.lockItems(Set.of(item.getId()), scope)).thenReturn(List.of(item));
        var form = new ProductItemUpdateDTO();
        form.setId(item.getId());
        form.setVersion(item.getVersion());
        form.setExtensions(Map.of("memo", List.of("更新")));
        RequestUtil.recordSubmittedProperties(form, Set.of("id", "version", "extensions"));
        var page = mock(PageDesignService.class);
        ReflectionTestUtils.setField(service, "pageDesign", page);
        assertEquals(UserErrorCode.NO_PERMISSION, assertThrows(BusinessException.class, () -> service.update(form)).getErrorCode());
        for (var flow : List.of(ProductItemFlowEnum.SYNC, ProductItemFlowEnum.COLORS)) {
            assertEquals(UserErrorCode.NO_PERMISSION, assertThrows(BusinessException.class,
                    () -> service.applyFlowRow(batch.getRows().getFirst(), batch, flow)).getErrorCode());
        }
        assertEquals(UserErrorCode.NO_PERMISSION, assertThrows(BusinessException.class,
                () -> ReflectionTestUtils.invokeMethod(service, "restore", item)).getErrorCode());
        item.setApprovedFlag(true);
        assertEquals(UserErrorCode.NO_PERMISSION, assertThrows(BusinessException.class, () -> service.forceUpdate(form)).getErrorCode());
        verifyNoInteractions(page);
        // 恢复该权限才允许正式款维护，缺失可信阶段仍须拒绝。
        var rights = new UserPermission();
        rights.setPermissionList(List.of(query, update, extra, "product:item:force", "product:item:queryFormalItem"));
        RequestUtil.setPermissionSource(() -> rights);
        service.forceUpdate(form);
        verify(page).save("productItem", item.getId(), form.getExtensions(), false);
        assertThrows(BusinessException.class, () -> ProductItemService.requireFormalEdit(null));
        rights.setPermissionList(List.of(query, update, "product:item:queryDesignItem"));
        item.setDesignFlag(true);
        item.setApprovedFlag(false);
        service.update(form);
        verify(page, times(2)).save("productItem", item.getId(), form.getExtensions(), false);
    }

    /** 仅可查看来源款类时转款不得写入，无权的原组成也不能随可见明细整组提交而被移除。 */
    @Test
    void conversionsAndMixedSetsCannotDropHiddenTargets() {
        var batch = orderSelection("product:item:query", "product:item:queryDesignItem");
        var onlyDesign = scope.withProductStage(ResolvedDataScope.ProductStage.DESIGN);
        when(resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM)).thenReturn(onlyDesign);
        when(dao.lockItems(Set.of(item.getId()), onlyDesign)).thenReturn(List.of(item));
        when(fields.canView("productItem", "designFlag")).thenReturn(true);
        when(fields.canView("productItem", "approvedFlag")).thenReturn(true);
        var row = batch.getRows().getFirst();
        assertEquals(UserErrorCode.NO_PERMISSION, assertThrows(BusinessException.class,
                () -> service.applyFlowRow(row, batch, ProductItemFlowEnum.FORMALIZE)).getErrorCode());
        when(dao.readParts(item.getId(), false, onlyDesign)).thenReturn(List.of(part));
        when(dao.lockItems(Set.of(7L, 12L), onlyDesign)).thenReturn(List.of(item));
        var form = new ProductItemUpdateDTO();
        form.setId(item.getId());
        form.setVersion(item.getVersion());
        form.setParts(List.of());
        assertEquals(UserErrorCode.DATA_NOT_EXIST, assertThrows(BusinessException.class,
                () -> service.update(form)).getErrorCode());
        verify(dao, never()).update(any(), any());
    }

    /** 执行流程：生产和销售启用许可，样单例外 -> 限制选择集合 -> 拒绝停用、无权和未知场景。 */
    @Test
    void orderPickerAppliesCompanyPolicyBeforePagingAndRejectsContradictions() {
        orderSelection("product:item:query");
        var policy = mock(ProductItemPolicyService.class);
        ReflectionTestUtils.setField(service, "itemPolicy", policy);
        when(policy.requiresOrderAllowance(BizOrderTypeEnum.PRODUCTION_ORDER)).thenReturn(true);
        when(policy.requiresOrderAllowance(BizOrderTypeEnum.SALES_ORDER)).thenReturn(true);
        var q = new ProductItemQueryDTO();
        // 无需许可的目标仅过滤停用款，不能自动追加许可或阶段条件。
        q.setOrderScene("SAMPLE");
        ReflectionTestUtils.invokeMethod(service, "checkOrderFilters", q);
        assertEquals(false, q.getDisabledFlag());
        assertNull(q.getDesignFlag());
        assertNull(q.getOrderAllowedFlag());
        // 场景需要许可时，隐藏字段不能用选择器侧推。
        q.setOrderScene("PRODUCTION");
        assertThrows(BusinessException.class, () -> service.queryPage(q));
        assertThrows(BusinessException.class, () -> service.exportDetails(q));
        when(fields.canView("productItem", "orderAllowedFlag")).thenReturn(true);
        for (String scene : List.of("PRODUCTION", "SALES")) {
            q.setOrderScene(scene);
            q.setOrderAllowedFlag(null);
            ReflectionTestUtils.invokeMethod(service, "checkOrderFilters", q);
            assertEquals(true, q.getOrderAllowedFlag());
            assertEquals(false, q.getDisabledFlag());
            q.setOrderAllowedFlag(false);
            assertThrows(BusinessException.class, () -> service.queryPage(q));
        }
        // 显式停用与下单选择矛盾。未知场景不能退回普通查询。
        q.setOrderAllowedFlag(null);
        q.setOrderScene("SAMPLE");
        q.setDisabledFlag(true);
        assertThrows(BusinessException.class, () -> service.queryPage(q));
        q.setDisabledFlag(null);
        q.setOrderScene("UNKNOWN");
        assertThrows(BusinessException.class, () -> service.exportDetails(q));
        verifyNoInteractions(dao);
    }

    /** 复制款号的下单许可、时间和技术资料审核状态均从初始值开始。 */
    @Test
    void newItemDoesNotInheritOrderAllowance() {
        var actor = mock(RequestUser.class);
        when(actor.getDepartmentId()).thenReturn(6L);
        RequestUtil.setRequestUser(actor);
        item.setId(null);
        item.setOrderAllowedFlag(true);
        item.setOrderAllowedTime(LocalDateTime.of(2026, 12, 31, 10, 0));
        item.setMeasurementsApprovedFlag(true);
        item.setCraftsApprovedFlag(true);
        when(dao.insert(any(ProductItemEntity.class))).thenReturn(1);
        ReflectionTestUtils.invokeMethod(service, "insertItem", item);
        verify(dao).insert(item);
        assertFalse(item.getMeasurementsApprovedFlag());
        assertFalse(item.getCraftsApprovedFlag());
        assertFalse(item.getOrderAllowedFlag());
        assertNull(item.getOrderAllowedTime());
        assertEquals(0, item.getVersion());
    }

    /** 读取有规格的系统发号档案 -> 只改主档号与来源 -> 重号时普通保存和已审强改均退回业务提示。 */
    @Test
    void renameGeneratedItemKeepsExistingBarcodesAndReportsDuplicateCodes() {
        // 初始化主档列映射，验证实际传给范围更新的列和绑定值。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "item-rename"), ProductItemEntity.class);
        // 保留原查询和更新范围，测试只替换最终数据库写入。
        var scopes = mock(DataScopeOperations.class);
        ReflectionTestUtils.setField(service, "scopes", scopes);
        when(scopes.update(ArgumentMatchers.<LambdaUpdateWrapper<ProductItemEntity>>any(), eq(DataScopeTypeEnum.PRODUCT_ITEM), any()))
                .thenAnswer(call -> call.getArgument(0));
        // 模拟已生成规格且原款号由系统发放。
        item.setCode("PI2612291000000001");
        item.setName("主款");
        item.setAutoCode(true);
        item.setSplitBrandFlag(false);
        item.setDisabledFlag(false);
        when(dao.lockItems(Set.of(item.getId()), scope)).thenReturn(List.of(item));
        // 规格条码作为独立身份，主档改号不能重写。
        var sku = new ProductSkuEntity();
        sku.setItemId(item.getId());
        sku.setBarcode("SKU-001");
        when(dao.lockSkus(List.of(item.getId()), scope)).thenReturn(List.of(sku));
        // 模拟有权修改款号时，字段合并保留原有的其余资料。
        var input = new ProductItemUpdateDTO();
        input.setId(item.getId());
        input.setVersion(item.getVersion());
        input.setCode("  000/更正-A  ");
        when(fields.merge(any(ProductItemUpdateDTO.class), eq(input))).thenAnswer(call -> {
            // 模拟只提交款号的授权补丁。
            ProductItemUpdateDTO merged = call.getArgument(0);
            merged.setCode(input.getCode());
            return merged;
        });
        when(dao.update(any(), any())).thenAnswer(call -> {
            // 验证原版本及仅修改款号和来源标识两个业务字段。
            ProductItemEntity patch = call.getArgument(0);
            LambdaUpdateWrapper<ProductItemEntity> update = call.getArgument(1);
            assertEquals(item.getVersion(), patch.getVersion());
            assertEquals(2, update.getSqlSet().split(",").length);
            assertTrue(update.getSqlSet().contains("auto_code"));
            assertTrue(update.getParamNameValuePairs().containsValue("000/更正-A"));
            assertTrue(update.getParamNameValuePairs().containsValue(false));
            return 1;
        }).thenThrow(new DuplicateKeyException("uk_scope_code"));
        // 首次更正保留规格，后续重号冲突不能泄露底层 SQL。
        service.update(input);
        verify(fields).requireEdit("productItem", "code");
        assertEquals("SKU-001", sku.getBarcode());
        assertThrows(BusinessException.class, () -> service.update(input));
        // 强改已审款同样处理重号，且不能绕过完整授权。
        RequestUtil.setRequestUser(requestUser(8L, true));
        when(fields.canView("productItem", "approvedFlag")).thenReturn(true);
        item.setApprovedFlag(true);
        assertThrows(BusinessException.class, () -> service.forceUpdate(input));
        verify(dao, org.mockito.Mockito.times(3)).update(any(), any());
        verifyNoInteractions(skuDao);
    }

    /** 执行流程：指定两列 -> 核对最小补丁 -> 再次复制不改版本，历史请求只传设计说明。 */
    @Test
    void peerCopyOnlyTouchesTheSelectedTextAndNeverCopiesPrices() {
        // 授予两个可选文字列及历史默认列。
        when(fields.canView(eq("productItem"), any())).thenReturn(true);
        // 来源还带有敏感价格，不能随文字复制。
        var source = new ProductItemEntity();
        source.setDesignDescription("直筒");
        source.setWashing("手洗");
        source.setNameEn("Trousers");
        source.setCostPrice(BigDecimal.TEN);
        // 只选择英文名与洗涤说明，目标的设计说明不提交。
        var patch = new ProductItemEntity();
        var selected = List.of("nameEn", "washing");
        assertEquals(Boolean.TRUE, ReflectionTestUtils.invokeMethod(service, "copyPeerFields", source, item, selected, patch));
        assertEquals("Trousers", patch.getNameEn());
        assertEquals("手洗", patch.getWashing());
        assertNull(patch.getDesignDescription());
        assertNull(patch.getCostPrice());
        // 写权检查必须逐列执行。
        verify(fields).requireEdit("productItem", "nameEn");
        verify(fields).requireEdit("productItem", "washing");
        // 相同值不触发写入，缺少字段列表时仍只同步设计说明。
        var next = new ProductItemEntity();
        assertEquals(Boolean.FALSE, ReflectionTestUtils.invokeMethod(service, "copyPeerFields", source, patch, selected, next));
        assertEquals(Boolean.TRUE, ReflectionTestUtils.invokeMethod(service, "copyPeerFields", source, item, null, next));
        assertEquals("直筒", next.getDesignDescription());
        assertNull(next.getWashing());
    }

    /** 执行流程：逐项传入不受支持、重复、隐藏或来源未填的列 -> 不触发任何数据库操作。 */
    @Test
    void peerCopyRejectsHiddenUnknownEmptyAndRepeatedFields() {
        // 即使有定价查看权，批量同步也没有定价语义。
        when(fields.canView("productItem", "costPrice")).thenReturn(true);
        when(fields.canView("productItem", "theme")).thenReturn(true);
        // 只有洗涤说明有值，但没有查看权限。
        var source = new ProductItemEntity();
        source.setWashing("不可见");
        for (var selection : List.of(List.of("costPrice"), List.of("theme", "theme"), List.of("washing"), List.of("theme"))) {
            // 逐项断言不能绕过白名单和可见字段限制。
            assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(
                    service, "copyPeerFields", source, item, selection, new ProductItemEntity()));
        }
        verifyNoInteractions(dao);
    }

    /** 执行流程：越过父档后拒绝 -> 有效归属允许进入 -> 父档已审时禁止操作。 */
    @Test
    void childMaterialRequiresItsVisibleUnlockedOwner() {
        // 准备有效子款与启用的套装主档。
        var child = new ProductItemEntity();
        child.setId(12L);
        child.setVersion(3);
        child.setOwnerSetId(item.getId());
        child.setSetFlag(false);
        child.setDisabledFlag(false);
        item.setDisabledFlag(false);
        when(fields.canView("productItem", "parts")).thenReturn(true);
        when(dao.lockItems(Set.of(12L), scope)).thenReturn(List.of(child));
        when(dao.lockItems(Set.of(7L, 12L), scope)).thenReturn(List.of(item, child));
        when(dao.readParts(7L, false, scope)).thenReturn(List.of(part));
        // 仅传子款和版本不能取得用料修改目标。
        var request = new ProductMaterialActionDTO();
        request.setId(12L);
        request.setVersion(3);
        assertThrows(BusinessException.class, () -> service.confirmMaterial(request));
        // 有效父子关系必须使用子款自己的版本。
        request.setOwnerSetId(7L);
        assertEquals(child, ReflectionTestUtils.invokeMethod(service, "lockMaterialTarget", request));
        // 锁定主档后禁止借用料行独立动作覆盖资料。
        item.setApprovedFlag(true);
        assertThrows(BusinessException.class, () -> service.reviewMaterial(request, true));
    }

    @Test
    void deleteRejectsAnItemGeneratedFromAnApplicationBeforeCheckingDownstreamUsage() {
        var applications = mock(ProductApplicationDao.class);
        ReflectionTestUtils.setField(service, "applicationDao", applications);
        when(dao.lockItems(Set.of(7L), scope)).thenReturn(List.of(item));
        when(applications.exists(any())).thenReturn(true);
        var request = new ProductItemActionDTO();
        request.setId(7L);
        request.setVersion(0);
        var error = assertThrows(BusinessException.class, () -> service.delete(request));
        assertEquals("款号已由申请生成，不允许删除", error.getMessage());
        verify(applications).exists(any());
        verify(dao, never()).usedByOrder(any());
        verify(dao, never()).lockSkus(any(), any());
    }

    @Test
    void volumeFiltersAndBatchEditsRequireVisibleVolumeAndUniqueTargets() {
        var query = new ProductItemQueryDTO();
        query.setHasVolume(false);
        assertThrows(BusinessException.class, () -> service.queryPage(query));
        assertThrows(BusinessException.class, () -> service.exportDetails(query));
        var input = new ProductVolumeDTO();
        var row = new ProductVolumeDTO.Row();
        row.setId(7L);
        row.setVersion(1);
        row.setVolume(BigDecimal.ZERO);
        input.setRows(List.of(row));
        assertThrows(BusinessException.class, () -> service.updateVolumes(input));
        when(fields.canView("productItem", "volume")).thenReturn(true);
        input.setRows(List.of(row, row));
        assertThrows(BusinessException.class, () -> service.updateVolumes(input));
        verifyNoInteractions(dao);
    }

    @Test
    void photoCannotBeReboundFromAnInaccessibleStyleOrUnrelatedUpload() {
        var files = mock(FileService.class);
        ReflectionTestUtils.setField(service, "fileService", files);
        ReflectionTestUtils.setField(service, "itemTech",
                mock(com.diluxue.diplus.boot.module.business.product.item.service.ProductItemTechService.class));
        var photo = new FileVO();
        photo.setId(100L);
        photo.setFileKey("common/photo.jpg");
        photo.setFolderType(FileFolderTypeEnum.COMMON.getValue());
        photo.setFileType("jpg");
        photo.setCreateBy(32L);
        when(files.getFileListByIds(List.of(100L))).thenReturn(List.of(photo));
        when(resolver.read(DataScopeTypeEnum.PRODUCT_ITEM)).thenReturn(scope);
        try (var auth = org.mockito.Mockito.mockStatic(StpAdminUtil.class)) {
            Runnable bind = () -> ReflectionTestUtils.invokeMethod(service, "verifyNewFiles", Set.of(100L), true);
            assertThrows(BusinessException.class, bind::run);
            auth.when(() -> StpAdminUtil.hasPermission("support:file:query")).thenReturn(true);
            when(dao.imageAccess(photo.getFileKey(), scope, false, false, false, false)).thenReturn(1, 0);
            assertThrows(BusinessException.class, bind::run);
            assertDoesNotThrow(bind::run);
            photo.setFileType("pdf");
            assertThrows(BusinessException.class, bind::run);
            photo.setFileType("jpg");
            photo.setFolderType(-1);
            assertThrows(BusinessException.class, bind::run);
        }
    }

    /** 已知父子主键仍须持有组成查看权、完整范围与有效组成关系。 */
    @Test
    void ownerAndChildMustBothBeVisible() {
        // 内建款必须受父款所属关系和自身行范围共同约束。
        ProductItemEntity child = new ProductItemEntity();
        child.setId(12L);
        child.setSetFlag(false);
        child.setOwnerSetId(7L);
        // 固定主键和父子范围，逐项切换字段与关联条件。
        Runnable access = () -> ReflectionTestUtils.invokeMethod(service, "target", Map.of(7L, item, 12L, child), 12L, 7L);
        // 缺少组成查看权或父子关联时不得访问。
        assertThrows(BusinessException.class, access::run);
        verifyNoInteractions(dao);
        // 允许读取组成后继续校验父款和组成关系。
        when(fields.canView("productItem", "parts")).thenReturn(true);
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "target", Map.of(12L, child), 12L, 7L));
        // 缺少组成查看权或父子关联时不得访问。
        assertThrows(BusinessException.class, access::run);
        // 设置有效组成，子款是否命中仍由独立范围决定。
        when(dao.readParts(7L, false, scope)).thenReturn(List.of(part));
        assertDoesNotThrow(access::run);
    }

    /** 套装有子款不可见时，启用和映射两条路径均在访问任何规格之前失败。 */
    @Test
    void cannotActivateOrRemapOnlyTheVisiblePartOfASet() {
        // 允许读取组成后继续校验父款和组成关系。
        when(fields.canView("productItem", "parts")).thenReturn(true);
        // 设置有效组成，子款是否命中仍由独立范围决定。
        when(dao.readParts(7L, false, scope)).thenReturn(List.of(part));
        when(dao.lockItems(Set.of(7L, 12L), scope)).thenReturn(List.of(item));
        // 验证两条不同写入路径均拒绝缺失关联的套装。
        action.setDisabledFlag(false);
        action.setMappings(List.of());
        assertThrows(BusinessException.class, () -> service.updateSkuStatus(action));
        assertThrows(BusinessException.class, () -> service.updateMappings(action));
        // 不能继续读取或写入被拒绝套装的子规格。
        verify(dao, never()).lockSkus(any(), eq(scope));
        verifyNoInteractions(skuDao);
    }

    /** 即使套装不在当前范围，反向依赖仍须阻止停用被其引用的子规格。 */
    @Test
    void referencedChildCannotBeDisabled() {
        // 已授权的普通不分品牌规格仍受套装反向引用约束。
        item.setSetFlag(false);
        item.setDisabledFlag(false);
        item.setSplitBrandFlag(false);
        when(fields.canView("productItem", "colors")).thenReturn(true);
        when(fields.canView("productItem", "sizes")).thenReturn(true);
        when(fields.canView("productBarcode", "itemColorId")).thenReturn(true);
        when(fields.canView("productBarcode", "itemSizeId")).thenReturn(true);
        // 构造一条当前启用的规格，确保拒绝依据为反向引用。
        ProductSkuEntity sku = new ProductSkuEntity();
        sku.setId(47L);
        sku.setItemId(7L);
        sku.setDisabledFlag(false);
        // 仅在当前范围提供本款，同时让全局引用检查命中。
        when(dao.lockItems(Set.of(7L), scope)).thenReturn(List.of(item));
        when(dao.lockSkus(Set.of(7L), scope)).thenReturn(List.of(sku));
        when(dao.inEnabledSet(47L)).thenReturn(true);
        // 必须命中反向引用，不能把权限不足或其他校验误判成已覆盖。
        action.setDisabledFlag(true);
        var error = assertThrows(BusinessException.class, () -> service.updateSkuStatus(action));
        assertEquals("仍有启用套装引用当前规格", error.getMessage());
        verify(dao).inEnabledSet(47L);
        verifyNoInteractions(skuDao);
    }

    /** 停用品牌跳过，范围外品牌则阻止部分生成，单条规格启用独立校验。 */
    @Test
    void missingBrandPermissionIsNotADisabledBrand() {
        // 分品牌模式需核对全部候选品牌。
        item.setSplitBrandFlag(true);
        // 第一条关系指向范围内可用品牌。
        ProductItemBrandEntity first = new ProductItemBrandEntity();
        first.setId(4L);
        first.setBrandId(21L);
        // 第二条关系依次模拟范围外和已停用场景。
        ProductItemBrandEntity second = new ProductItemBrandEntity();
        second.setId(5L);
        second.setBrandId(22L);
        // 品牌仅可见一个部门，不能继承款号的两个部门。
        ResolvedDataScope brandScope = new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, 8L, List.of(9L));
        // 按真实记录类型区分品牌停用和范围外未命中。
        when(resolver.resolve(DataScopeTypeEnum.PRODUCT_BRAND)).thenReturn(brandScope);
        when(fields.canView("productItem", "brands")).thenReturn(true);
        when(dao.readBrands(7L, false, scope)).thenReturn(List.of(second, first));
        when(dao.lockBrandDisabled(21L, brandScope)).thenReturn(false);
        when(dao.lockBrandDisabled(22L, brandScope)).thenReturn(null, null, true);
        // 区分批量生成与启用单条时需要覆盖的品牌范围。
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "availableBrands", item, true));
        assertEquals(List.of(4L), ReflectionTestUtils.invokeMethod(service, "availableBrands", item, false));
        assertEquals(List.of(4L), ReflectionTestUtils.invokeMethod(service, "availableBrands", item, true));
    }

    /** 即使外层款码允许编辑，伪造的无权价格变更也不会触发明细写入。 */
    @Test
    void cannotOverwriteHiddenSizePrice() {
        // 当前款码有独立出货价，其他业务属性保持原值。
        ProductItemSizeEntity old = new ProductItemSizeEntity();
        old.setId(20L);
        old.setItemId(7L);
        old.setCode("S");
        old.setName("小码");
        old.setSortOrder(0);
        old.setDisabledFlag(false);
        old.setOutPrice(BigDecimal.TEN);
        when(dao.readSizes(7L, false, scope)).thenReturn(List.of(old));
        // 提交相同款码，尝试越权将价格改为零。
        ProductItemSizeUpdateDTO forged = new ProductItemSizeUpdateDTO();
        forged.setId(20L);
        forged.setCode("S");
        forged.setName("小码");
        forged.setOutPrice(BigDecimal.ZERO);
        // 比较同步结果和原价，确保未触发任何价格变更。
        Boolean changed = ReflectionTestUtils.invokeMethod(service, "syncSizes", item, List.of(forged), List.of(), false);
        assertFalse(changed);
        assertEquals(BigDecimal.TEN, old.getOutPrice());
    }

    /** 真实序列化器仅放行已授权的关系和业务字段，标识保留可定位。 */
    @Test
    void visibleRowsDoNotImplyVisibleNestedPricesOrNames() throws IOException {
        // 规格的价格日期、条码及子款号引用独立页面字段，测试注册与服务相同的映射来源。
        FieldAccess access = new FieldAccess(ProductItemVO.class, ProductItemSizeVO.class, ProductSetPartVO.class,
                ProductSkuVO.class, ProductPriceVO.class, ProductBarcodeVO.class);
        // 以真实字段过滤模块进行嵌套对象序列化。
        ObjectMapper mapper = new ObjectMapper().registerModule(access.jacksonModule());
        // 只开放三个关系和编码查看权，名称及价格均未授权。
        UserPermission permission = new UserPermission();
        permission.setFieldPermissions(List.of(
                new UserPermission.FieldGrant("productItem", "skus", true, false),
                new UserPermission.FieldGrant("productBarcode", "barcode", true, false),
                new UserPermission.FieldGrant("productItem", "sizes", true, false),
                new UserPermission.FieldGrant("productItem", "parts", true, false),
                new UserPermission.FieldGrant("productItem", "code", true, false)));
        RequestUtil.setPermissionSource(() -> permission);
        // 构造同时包含授权和无权字段的嵌套响应。
        ProductItemVO out = new ProductItemVO();
        // 款码中包含独立出货价。
        ProductItemSizeVO size = new ProductItemSizeVO();
        size.setOutPrice(BigDecimal.ONE);
        out.setSizes(List.of(size));
        // 规格中条码可见，成本价未获授权。
        ProductSkuVO sku = new ProductSkuVO();
        sku.setBarcode("00037");
        sku.setSubItemCode("隐藏子款");
        sku.setBarcodeApprovedFlag(true);
        sku.setCostPrice(BigDecimal.TEN);
        out.setSkus(List.of(sku));
        // 编码和名称分别继承款号字段授权。
        ProductSetPartVO link = new ProductSetPartVO();
        link.setChildCode("A");
        link.setChildName("内建款");
        out.setParts(List.of(link));
        // 按 JSON 路径检查可见字段存在且隐藏字段完全省略。
        var tree = mapper.readTree(mapper.writeValueAsBytes(out));
        assertEquals("00037", tree.at("/skus/0/barcode").asText());
        assertEquals("A", tree.at("/parts/0/childCode").asText());
        assertFalse(tree.at("/parts/0").has("childName"));
        assertFalse(tree.at("/skus/0").has("costPrice"));
        assertFalse(tree.at("/skus/0").has("subItemCode"));
        assertFalse(tree.at("/skus/0").has("barcodeApprovedFlag"));
        assertFalse(tree.at("/sizes/0").has("outPrice"));
    }

    /** 无客户查询权时拒绝按客户筛选、导出与写入客户关系（含空集合），有查询权才放行。 */
    @Test
    void customerQueryGateBlocksFilterExportAndWrite() {
        UserPermission withoutCustomerQuery = new UserPermission();
        withoutCustomerQuery.setPermissionList(List.of("product:item:query", "product:item:update"));
        RequestUtil.setRequestUser(requestUser(8L, false));
        RequestUtil.setPermissionSource(() -> withoutCustomerQuery);
        when(fields.canView("productItem", "customers")).thenReturn(true);

        ProductItemQueryDTO query = new ProductItemQueryDTO();
        query.setCustomerId(101L);
        BusinessException pageDenied = assertThrows(BusinessException.class, () -> service.queryPage(query));
        assertEquals(UserErrorCode.NO_PERMISSION, pageDenied.getErrorCode());
        BusinessException exportDenied = assertThrows(BusinessException.class, () -> service.exportDetails(query));
        assertEquals(UserErrorCode.NO_PERMISSION, exportDenied.getErrorCode());
        // 写入空集合清空同样受客户查询权门禁拦截
        BusinessException writeClearDenied = assertThrows(BusinessException.class,
                () -> ReflectionTestUtils.invokeMethod(service, "syncCustomers", item, List.of()));
        assertEquals(UserErrorCode.NO_PERMISSION, writeClearDenied.getErrorCode());
        ProductItemCustomerUpdateDTO added = new ProductItemCustomerUpdateDTO();
        added.setCustomerId(101L);
        added.setPrimaryFlag(true);
        BusinessException writeAddDenied = assertThrows(BusinessException.class,
                () -> ReflectionTestUtils.invokeMethod(service, "syncCustomers", item, List.of(added)));
        assertEquals(UserErrorCode.NO_PERMISSION, writeAddDenied.getErrorCode());
        verifyNoInteractions(customerDao, customerArchives);
    }

    /** 嵌套客户行逐列权限与业务守卫：越权夹带不改写、禁止原地改配 customerId、停用客户保留/新增区分。 */
    @Test
    void customerNestedFieldPermissionsAndRebindGuards() {
        UserPermission withCustomerQuery = new UserPermission();
        withCustomerQuery.setPermissionList(List.of(CustomerStatusEnum.PERM_QUERY));
        RequestUtil.setRequestUser(requestUser(8L, false));
        RequestUtil.setPermissionSource(() -> withCustomerQuery);

        // 1. 嵌套行越权夹带：无 customerItemCode 与 primaryFlag 改权时保留原值，不触发明细写入
        ProductItemCustomerEntity existing = new ProductItemCustomerEntity();
        existing.setId(50L);
        existing.setItemId(7L);
        existing.setCustomerId(101L);
        existing.setCustomerItemCode("KEEP-CODE");
        existing.setCustomerItemName("KEEP-NAME");
        existing.setPrimaryFlag(true);
        existing.setVersion(2);
        existing.setDeleted(false);
        when(dao.readCustomers(7L, false, scope)).thenReturn(List.of(existing));
        when(dao.readCustomers(7L, true, scope)).thenReturn(List.of());
        // 已有客户即使已停用，保留未更换时仍放行
        CustomerArchiveEntity disabledExisting = new CustomerArchiveEntity();
        disabledExisting.setId(101L);
        disabledExisting.setStatus(CustomerStatusEnum.DISABLED.getValue());
        when(customerArchives.lockByIds(any())).thenReturn(List.of(disabledExisting));

        ProductItemCustomerUpdateDTO forged = new ProductItemCustomerUpdateDTO();
        forged.setId(50L);
        forged.setVersion(2);
        forged.setCustomerItemCode("HACKED");
        forged.setPrimaryFlag(false);
        Boolean changed = ReflectionTestUtils.invokeMethod(service, "syncCustomers", item, List.of(forged));
        assertFalse(changed);
        assertEquals("KEEP-CODE", existing.getCustomerItemCode());
        verify(dao, never()).updateCustomerRow(any(), eq(scope));

        // 2. 已有关系行禁止原地改配 customerId
        ProductItemCustomerUpdateDTO rebind = new ProductItemCustomerUpdateDTO();
        rebind.setId(50L);
        rebind.setVersion(2);
        rebind.setCustomerId(202L);
        BusinessException rebindError = assertThrows(BusinessException.class,
                () -> ReflectionTestUtils.invokeMethod(service, "syncCustomers", item, List.of(rebind)));
        assertEquals(UserErrorCode.PARAM_ERROR, rebindError.getErrorCode());

        // 3. 新增行缺少 productItemCustomer.customerId 修改权时拒绝
        ProductItemCustomerUpdateDTO newWithoutGrant = new ProductItemCustomerUpdateDTO();
        newWithoutGrant.setCustomerId(202L);
        newWithoutGrant.setPrimaryFlag(false);
        BusinessException noCustomerIdEdit = assertThrows(BusinessException.class,
                () -> ReflectionTestUtils.invokeMethod(service, "syncCustomers", item, List.of(forged, newWithoutGrant)));
        assertEquals(UserErrorCode.NO_PERMISSION, noCustomerIdEdit.getErrorCode());

        // 4. 新增绑定停用客户拒绝
        when(fields.canEdit("productItemCustomer", "customerId")).thenReturn(true);
        CustomerArchiveEntity disabledNew = new CustomerArchiveEntity();
        disabledNew.setId(202L);
        disabledNew.setStatus(CustomerStatusEnum.DISABLED.getValue());
        when(customerArchives.lockByIds(any())).thenReturn(List.of(disabledExisting, disabledNew));
        BusinessException disabledNewError = assertThrows(BusinessException.class,
                () -> ReflectionTestUtils.invokeMethod(service, "syncCustomers", item, List.of(forged, newWithoutGrant)));
        assertEquals(UserErrorCode.PARAM_ERROR, disabledNewError.getErrorCode());
    }

    /** 客户子资源序列化严格按字段权裁剪，跨资源码名沿用客户档案查看权。 */
    @Test
    void customerNestedSerializationRespectsColumnAndCrossResourceGrants() throws IOException {
        FieldAccess access = MvcConfig.fieldAccess();
        ObjectMapper mapper = new ObjectMapper().registerModule(access.jacksonModule());
        UserPermission permission = new UserPermission();
        permission.setFieldPermissions(List.of(
                new UserPermission.FieldGrant("productItem", "customers", true, false),
                new UserPermission.FieldGrant("productItemCustomer", "customerItemCode", true, false),
                new UserPermission.FieldGrant("customer", "name", true, false)));
        RequestUtil.setPermissionSource(() -> permission);

        ProductItemVO out = new ProductItemVO();
        ProductItemCustomerVO row = new ProductItemCustomerVO();
        row.setId(60L);
        row.setItemId(7L);
        row.setCustomerId(101L);
        row.setCustomerCode("CU001");
        row.setCustomerName("大客户甲");
        row.setCustomerItemCode("CUST-K1");
        row.setCustomerItemName("客户款名");
        row.setPrimaryFlag(true);
        row.setVersion(0);
        out.setCustomers(List.of(row));

        var tree = mapper.readTree(mapper.writeValueAsBytes(out));
        assertEquals("CUST-K1", tree.at("/customers/0/customerItemCode").asText());
        assertEquals("大客户甲", tree.at("/customers/0/customerName").asText());
        assertFalse(tree.at("/customers/0").has("customerId"));
        assertFalse(tree.at("/customers/0").has("customerCode"));
        assertFalse(tree.at("/customers/0").has("customerItemName"));
        assertFalse(tree.at("/customers/0").has("primaryFlag"));
    }

    /** 读取对照审计记录的权限随原组撤销，禁止只凭对照组权限读取其他来源。 */
    @Test
    void snapshotProviderRequiresMappingSources() {
        var access = MvcConfig.fieldAccess();
        var provider = new ProductItemSnapshotProvider(dao,null,resolver,access,new ObjectMapper());
        RequestUtil.setRequestUser(requestUser(8L,false));
        for (String missing : List.of("parts","skus","mappings","none")) {
            var permission = new UserPermission();
            permission.setFieldPermissions(List.of("parts","skus","mappings").stream()
                    .filter(key -> !key.equals(missing))
                    .map(key -> new UserPermission.FieldGrant("productItem",key,true,false)).toList());
            RequestUtil.setPermissionSource(()->permission);
            assertEquals("none".equals(missing),
                    Boolean.TRUE.equals(ReflectionTestUtils.invokeMethod(provider,"canViewChange","mappings")));
        }
    }

    /** 快照日志在缺少客户查询权时隐藏 customers 变更项。 */
    @Test
    void snapshotProviderMasksCustomersWithoutCustomerQueryPermission() {
        FieldAccess access = MvcConfig.fieldAccess();
        ProductItemSnapshotProvider provider = new ProductItemSnapshotProvider(dao, null, resolver, access, new ObjectMapper());
        // 核对私有门禁逻辑：无客户查询权时返回 false，有客户查询权时返回 true
        RequestUtil.setRequestUser(requestUser(8L, false));
        UserPermission deniedPerm = new UserPermission();
        deniedPerm.setPermissionList(List.of("product:item:query"));
        RequestUtil.setPermissionSource(() -> deniedPerm);
        assertFalse(Boolean.TRUE.equals(ReflectionTestUtils.invokeMethod(provider, "hasCustomerQueryPermission")));

        UserPermission grantedPerm = new UserPermission();
        grantedPerm.setPermissionList(List.of("product:item:query", CustomerStatusEnum.PERM_QUERY));
        RequestUtil.setPermissionSource(() -> grantedPerm);
        assertEquals(true, ReflectionTestUtils.invokeMethod(provider, "hasCustomerQueryPermission"));
        // 核对 RELATIONS 常量已纳入 customers，确保日志展示脱敏为条数摘要
        @SuppressWarnings("unchecked")
        Set<String> relations = (Set<String>) ReflectionTestUtils.getField(ProductItemSnapshotProvider.class, "RELATIONS");
        assertEquals(true, relations != null && relations.contains("customers"));
        assertEquals(true, access.definition("productItem", "customers") != null);
    }

    /** 执行流程：管理员移除已被单据引用的内建子款 -> 在解除映射前拦截，保留所有历史关系。 */
    @Test
    void referencedBuiltInStyleCannotBeRetiredThroughItsParent() {
        // 使用有删除权限的管理员，以验证业务引用约束本身。
        RequestUtil.setRequestUser(requestUser(8L, true));
        var child = new ProductItemEntity();
        child.setId(12L);
        child.setOwnerSetId(7L);
        // 只有子款被引用，套装本身不被引用。
        when(dao.usedByOrder(12L)).thenReturn(true);
        var error = assertThrows(BusinessException.class,
                () -> ReflectionTestUtils.invokeMethod(service, "detach", part, child));
        assertEquals("已有档案、技术资料或单据引用内建款，无法移除", error.getMessage());
        verify(dao, never()).listMappings(7L, scope);
    }

    /** 构造测试用请求身份。 */
    private static RequestUser requestUser(long userId, boolean administrator) {
        return new RequestUser() {
            @Override
            public Long getId() {
                return userId;
            }

            @Override
            public String getUserName() {
                return "tester";
            }

            @Override
            public UserTypeEnum getUserType() {
                return UserTypeEnum.ADMIN_USER;
            }

            @Override
            public String getIp() {
                return "127.0.0.1";
            }

            @Override
            public String getUserAgent() {
                return "junit";
            }

            @Override
            public Boolean getAdministratorFlag() {
                return administrator;
            }
        };
    }
}
