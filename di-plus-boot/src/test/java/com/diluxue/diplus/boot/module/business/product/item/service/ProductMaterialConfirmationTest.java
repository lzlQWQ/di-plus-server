package com.diluxue.diplus.boot.module.business.product.item.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleDetail;
import com.diluxue.diplus.boot.module.business.sample.service.SampleService;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductSampleMaterialDTO;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemMaterialDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductMaterialDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemMaterialEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductMaterialVO;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/** 对照用料行的动作、身份、快照和来源权限边界。 */
class ProductMaterialConfirmationTest {
    private final ProductItemMaterialDao links = mock(ProductItemMaterialDao.class);
    private final ProductItemDao styles = mock(ProductItemDao.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    private final ProductItemPolicyService policy = mock(ProductItemPolicyService.class);
    private final SampleService samples = mock(SampleService.class);
    private final MaterialItemDao sources = mock(MaterialItemDao.class);
    private final ProductMaterialService service = new ProductMaterialService(links, styles, null, null, sources,
            null, mock(DataScopeResolver.class), fields, policy, samples);
    private final ProductItemMaterialEntity row = new ProductItemMaterialEntity();

    ProductMaterialConfirmationTest() {
        ReflectionTestUtils.setField(service, "pageFields", mock(PageDesignService.class));
        row.setId(20L);
        row.setItemId(10L);
        row.setMaterialId(30L);
        row.setSourceVersion(2);
        row.setPrimaryFlag(false);
        row.setSortOrder(0);
        row.setQuantity(BigDecimal.ONE);
        row.setSnapshot(new ProductMaterialVO.Snapshot());
        row.getSnapshot().setName("面料");
        row.getSnapshot().setPurchasePrice("80");
        when(links.selectList(any())).thenReturn(List.of(row));
        when(links.updateById(row)).thenReturn(1);
        when(fields.canView("productItem", "materials")).thenReturn(true);
        when(fields.canView("materialItem", "name")).thenReturn(true);
        when(fields.canView("productMaterialConfirmation", "confirmed")).thenReturn(true);
        when(styles.materialSources(any(), eq(false), any(), anyBoolean(), anyBoolean())).thenReturn(List.of(30L));
    }

    @Test
    void sourceSnapshotKeepsHistoricalValuesAndRefreshesOnlyExplicitVisibleFields() throws Exception {
        row.getSnapshot().setGramWeight("190");
        row.getSnapshot().setComposition("棉");
        var form = new ProductMaterialDTO();
        form.setId(20L);
        form.setMaterialId(30L);
        form.setSourceVersion(2);
        form.setQuantity(BigDecimal.ONE);
        var values = new java.util.LinkedHashMap<String,String>();
        values.put("gramWeight", "190");
        values.put("composition", "棉");
        form.setArchiveValues(values);
        try (var auth = mockStatic(StpAdminUtil.class)) {
            auth.when(() -> StpAdminUtil.hasPermission("material:item:query")).thenReturn(true);
            when(fields.canView("materialItem", "gramWeight")).thenReturn(true);
            assertThrows(BusinessException.class, () -> service.save(10L, List.of(form), new ArrayList<>()));
            when(fields.canView("materialItem", "composition")).thenReturn(true);
            assertFalse(service.save(10L, List.of(form), new ArrayList<>()));
            values.put("gramWeight", "180");
            values.put("composition", null);
            when(links.updateById(any(ProductItemMaterialEntity.class))).thenReturn(1);
            assertTrue(service.save(10L, List.of(form), new ArrayList<>()));
            verify(links).updateById(argThat((ProductItemMaterialEntity saved) -> "180".equals(saved.getSnapshot().getGramWeight())
                    && saved.getSnapshot().getComposition() == null && "80".equals(saved.getSnapshot().getPurchasePrice())));
            verifyNoInteractions(sources);
            assertEquals("190", row.getSnapshot().getGramWeight());
            assertEquals("棉", row.getSnapshot().getComposition());
            var publicInput = new com.fasterxml.jackson.databind.ObjectMapper().readValue(
                    "{\"archiveValues\":{\"gramWeight\":\"900\"}}", ProductMaterialDTO.class);
            assertNull(publicInput.getArchiveValues());
        }
    }

    @Test
    void sourceConfirmationKeepsReviewerTimeAndRejectsConflictingOriginal() {
        try (var auth = mockStatic(StpAdminUtil.class)) {
            auth.when(() -> StpAdminUtil.hasPermission("product:item:query")).thenReturn(true);
            auth.when(() -> StpAdminUtil.hasPermission("material:item:query")).thenReturn(true);
            var before = new ProductItemMaterialEntity();
            var after = new ProductItemMaterialEntity();
            after.setConfirmedBy(99L);
            after.setConfirmedByName("来源确认人");
            after.setConfirmedAt(LocalDateTime.of(2026,12,30,13,20));
            assertThrows(BusinessException.class, () -> service.syncState(10L,20L,false,before,after));
            auth.when(() -> StpAdminUtil.hasPermission("product:item:confirmMaterial")).thenReturn(true);
            when(links.update(eq(row), any())).thenReturn(1);
            service.syncState(10L,20L,false,before,after);
            assertEquals(99L, row.getConfirmedBy());
            assertEquals("来源确认人", row.getConfirmedByName());
            assertEquals(after.getConfirmedAt(), row.getConfirmedAt());
            assertThrows(BusinessException.class, () -> service.syncState(10L,20L,false,before,after));
            verify(links).update(eq(row), any());
        }
    }

    @Test
    void batchIsScopedAndIdempotentAndRevokeRequiresOwnPermission() {
        try (var auth = mockStatic(StpAdminUtil.class); var request = mockStatic(RequestUtil.class)) {
            auth.when(() -> StpAdminUtil.hasPermission("product:item:query")).thenReturn(true);
            auth.when(() -> StpAdminUtil.hasPermission("product:item:confirmMaterial")).thenReturn(true);
            var operator = mock(RequestUser.class);
            request.when(RequestUtil::getRequestUser).thenReturn(operator);
            request.when(RequestUtil::getRequestUserId).thenReturn(5L);
            when(operator.getUserName()).thenReturn("测试人员");
            assertThrows(BusinessException.class, () -> service.confirm(10L, List.of(20L, 21L), true));
            assertThrows(BusinessException.class, () -> service.confirm(10L, List.of(20L, 20L), true));
            assertThrows(BusinessException.class, () -> service.confirm(10L, List.of(20L), true));
            verify(links, never()).updateById(any(ProductItemMaterialEntity.class));
            auth.when(() -> StpAdminUtil.hasPermission("material:item:query")).thenReturn(true);
            assertTrue(service.confirm(10L, List.of(20L), true));
            assertFalse(service.confirm(10L, List.of(20L), true));
            assertEquals(5L, row.getConfirmedBy());
            assertEquals("测试人员", row.getConfirmedByName());
            assertNotNull(row.getConfirmedAt());
            assertThrows(BusinessException.class, () -> service.confirm(10L, List.of(20L), false));
            auth.when(() -> StpAdminUtil.hasPermission("product:item:unconfirmMaterial")).thenReturn(true);
            assertTrue(service.confirm(10L, List.of(20L), false));
            assertNull(row.getConfirmedBy());
            assertNull(row.getConfirmedByName());
            assertNull(row.getConfirmedAt());
            verify(links, times(2)).updateById(row);
        }
    }

    @Test
    void detailsHideOutOfScopeSourceAndIndependentlyMaskConfirmationAndPrice() {
        row.setConfirmedAt(LocalDateTime.now());
        row.setConfirmedByName("不可见人员");
        try (var auth = mockStatic(StpAdminUtil.class)) {
            assertNull(service.read(10L).getFirst().getSnapshot());
            auth.when(() -> StpAdminUtil.hasPermission("material:item:query")).thenReturn(true);
            var result = service.read(10L).getFirst();
            assertTrue(result.getConfirmation().getConfirmed());
            assertNull(result.getConfirmation().getConfirmedAt());
            assertNull(result.getConfirmation().getConfirmedByName());
            assertEquals("面料", result.getSnapshot().getName());
            assertNull(result.getSnapshot().getPurchasePrice());
        }
    }

    @Test
    void confirmedRowsRejectRemovalFixedColumnAndDynamicColumnChanges() {
        row.setConfirmedAt(LocalDateTime.now());
        var input = new ProductMaterialDTO();
        input.setId(20L);
        input.setMaterialId(30L);
        input.setSourceVersion(2);
        input.setQuantity(BigDecimal.TEN);
        try (var auth = mockStatic(StpAdminUtil.class)) {
            auth.when(() -> StpAdminUtil.hasPermission("material:item:query")).thenReturn(true);
            assertThrows(BusinessException.class, () -> service.save(10L, List.of(), new ArrayList<>()));
            assertThrows(BusinessException.class, () -> service.save(10L, List.of(input), new ArrayList<>()));
            input.setQuantity(BigDecimal.ONE);
            input.setRowExtensions(Map.of("ext_100", List.of("修改")));
            assertThrows(BusinessException.class, () -> service.save(10L, List.of(input), new ArrayList<>()));
            verify(links, never()).updateById(any(ProductItemMaterialEntity.class));
        }
    }

    /** 为排序验证建立同款号、同种面料的独立历史行。 */
    private ProductItemMaterialEntity line(long id, int position) {
        var result = new ProductItemMaterialEntity();
        result.setId(id);
        result.setItemId(row.getItemId());
        result.setMaterialId(row.getMaterialId());
        result.setSourceVersion(row.getSourceVersion());
        result.setPrimaryFlag(false);
        result.setSortOrder(position);
        result.setQuantity(row.getQuantity());
        result.setSnapshot(row.getSnapshot());
        return result;
    }

    /** 保留正文，仅由列表位置表达本次排序。 */
    private ProductMaterialDTO original(ProductItemMaterialEntity source) {
        var result = new ProductMaterialDTO();
        result.setId(source.getId());
        result.setMaterialId(source.getMaterialId());
        result.setSourceVersion(source.getSourceVersion());
        result.setQuantity(source.getQuantity());
        return result;
    }

    @Test
    void lockedMaterialOrderCannotBeChangedByWholeItemOrChildSaves() {
        var next = line(21L, 1);
        var last = line(22L, 2);
        when(links.selectList(any())).thenReturn(List.of(row, next, last));
        var exchanged = List.of(original(next), original(row), original(last));
        var across = List.of(original(last), original(next), original(row));
        try (var auth = mockStatic(StpAdminUtil.class)) {
            auth.when(() -> StpAdminUtil.hasPermission("material:item:query")).thenReturn(true);
            row.setApprovedAt(LocalDateTime.now());
            next.setConfirmedAt(LocalDateTime.now());
            assertThrows(BusinessException.class, () -> service.save(10L, exchanged, new ArrayList<>()));
            // 单个已确认行的绝对位置未变，但两侧的旧行不能跨过它。
            row.setApprovedAt(null);
            assertThrows(BusinessException.class, () -> service.saveChild(10L, across));
            next.setConfirmedAt(null);
            auth.when(() -> StpAdminUtil.hasPermission("material:item:query")).thenReturn(false);
            assertThrows(BusinessException.class, () -> service.save(10L, exchanged, new ArrayList<>()));
            verify(links, never()).updateById(any(ProductItemMaterialEntity.class));
        }
    }

    @Test
    void insertionRemovalAndLocalReorderingKeepExistingMaterialApprovals() {
        var locked = line(21L, 1);
        var first = line(22L, 2);
        var second = line(23L, 3);
        locked.setApprovedAt(LocalDateTime.of(2026, 12, 31, 8, 0));
        locked.setApprovedBy(5L);
        locked.setConfirmedAt(LocalDateTime.of(2026, 12, 30, 9, 0));
        locked.setConfirmedBy(6L);
        var before = List.of(row, locked, first, second);
        when(links.selectList(any())).thenReturn(before);
        when(links.updateById(any(ProductItemMaterialEntity.class))).thenReturn(1);
        when(links.deleteById(20L)).thenReturn(1);
        try (var auth = mockStatic(StpAdminUtil.class)) {
            auth.when(() -> StpAdminUtil.hasPermission("material:item:query")).thenReturn(true);
            // 新增行不参与既有顺序比较，锁定行后的两条可编辑行可以互换。
            var inserted = List.of(original(row), new ProductMaterialDTO(), original(locked), original(second), original(first));
            ReflectionTestUtils.invokeMethod(service, "verifyLockedOrder", before, inserted, java.util.Set.of(30L));
            assertTrue(service.save(10L, List.of(original(locked), original(second), original(first)), new ArrayList<>()));
            verify(links).deleteById(20L);
            var changed = org.mockito.ArgumentCaptor.forClass(ProductItemMaterialEntity.class);
            verify(links, times(2)).updateById(changed.capture());
            var moved = changed.getAllValues().getFirst();
            assertEquals(locked.getId(), moved.getId());
            assertEquals(0, moved.getSortOrder());
            assertEquals(locked.getApprovedAt(), moved.getApprovedAt());
            assertEquals(locked.getApprovedBy(), moved.getApprovedBy());
            assertEquals(locked.getConfirmedAt(), moved.getConfirmedAt());
            assertEquals(locked.getConfirmedBy(), moved.getConfirmedBy());
        }
    }

    @Test
    void approvedLineCannotBeUnconfirmedUntilSeparatelyRevoked() {
        when(fields.canView("productMaterialConfirmation", "approved")).thenReturn(true);
        row.setConfirmedAt(LocalDateTime.now());
        try (var auth = mockStatic(StpAdminUtil.class); var request = mockStatic(RequestUtil.class)) {
            auth.when(() -> StpAdminUtil.hasPermission("product:item:query")).thenReturn(true);
            auth.when(() -> StpAdminUtil.hasPermission("material:item:query")).thenReturn(true);
            auth.when(() -> StpAdminUtil.hasPermission("product:item:materialApprove")).thenReturn(true);
            auth.when(() -> StpAdminUtil.hasPermission("product:item:unconfirmMaterial")).thenReturn(true);
            var operator = mock(RequestUser.class);
            request.when(RequestUtil::getRequestUser).thenReturn(operator);
            request.when(RequestUtil::getRequestUserId).thenReturn(7L);
            when(operator.getUserName()).thenReturn("审核人");
            assertTrue(service.review(10L, List.of(20L), true));
            assertFalse(service.review(10L, List.of(20L), true));
            assertEquals(7L, row.getApprovedBy());
            assertEquals("审核人", row.getApprovedByName());
            assertNotNull(row.getApprovedAt());
            assertThrows(BusinessException.class, () -> service.confirm(10L, List.of(20L), false));
            assertThrows(BusinessException.class, () -> service.review(10L, List.of(20L), false));
            auth.when(() -> StpAdminUtil.hasPermission("product:item:materialRevoke")).thenReturn(true);
            assertTrue(service.review(10L, List.of(20L), false));
            assertNull(row.getApprovedBy());
            assertNull(row.getApprovedByName());
            assertNull(row.getApprovedAt());
            assertNotNull(row.getConfirmedAt());
            assertTrue(service.confirm(10L, List.of(20L), false));
            verify(links, times(3)).updateById(any(ProductItemMaterialEntity.class));
        }
    }

    @Test
    void sampleCopyRequiresExplicitReplacementAndPreservesTheExistingLine() {
        var input = new ProductSampleMaterialDTO();
        input.setId(10L);
        input.setSampleId(90L);
        input.setSampleVersion(5);
        input.setLineIds(List.of(91L));
        var source = new SampleDetail();
        source.id = 91L;
        source.materialId = 30L;
        source.quantity = BigDecimal.TEN;
        source.lossRate = BigDecimal.ONE;
        source.lineRemark = "样单备注";
        when(samples.approvedMaterials(90L, 5, 10L, java.util.Set.of(91L))).thenReturn(List.of(source));
        when(sources.lockVersion(eq(30L), any())).thenReturn(3);
        when(links.updateById(any(ProductItemMaterialEntity.class))).thenReturn(1);
        try (var auth = mockStatic(StpAdminUtil.class)) {
            auth.when(() -> StpAdminUtil.hasPermission("material:item:query")).thenReturn(true);
            assertThrows(BusinessException.class, () -> service.copySample(input, new ArrayList<>()));
            input.setReplaceExisting(true);
            input.setClearLoss(true);
            row.setConfirmedAt(LocalDateTime.now());
            assertThrows(BusinessException.class, () -> service.copySample(input, new ArrayList<>()));
            verify(links, never()).updateById(any(ProductItemMaterialEntity.class));
            row.setConfirmedAt(null);
            assertTrue(service.copySample(input, new ArrayList<>()));
            var updated = org.mockito.ArgumentCaptor.forClass(ProductItemMaterialEntity.class);
            verify(links).updateById(updated.capture());
            assertEquals(20L, updated.getValue().getId());
            assertEquals(2, updated.getValue().getSourceVersion());
            assertEquals(BigDecimal.TEN, updated.getValue().getQuantity());
            assertNull(updated.getValue().getLossRate());
            assertEquals("样单备注", updated.getValue().getRemark());
            verify(policy).checkMutable(10L);
        }
    }

    @Test
    void enablingAutomationWithoutUserPermissionRejectsInsertBeforeCopy() {
        when(policy.confirmNewMaterials()).thenReturn(true);
        try (var auth = mockStatic(StpAdminUtil.class)) {
            auth.when(() -> StpAdminUtil.hasPermission("product:item:query")).thenReturn(true);
            assertThrows(BusinessException.class, () -> service.save(10L, List.of(new ProductMaterialDTO()), new ArrayList<>()));
            verifyNoInteractions(links);
        }
    }
}
