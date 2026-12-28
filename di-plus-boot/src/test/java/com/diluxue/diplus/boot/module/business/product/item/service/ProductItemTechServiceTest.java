package com.diluxue.diplus.boot.module.business.product.item.service;

import static com.diluxue.diplus.boot.module.business.product.item.service.ProductItemTechRules.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.datachangelog.domain.DataChangeLogDetail;
import com.diluxue.diplus.base.module.support.datachangelog.domain.DataChangeLogFieldChange;
import com.diluxue.diplus.base.module.support.datachangelog.domain.vo.DataChangeLogVO;
import com.diluxue.diplus.boot.module.business.product.item.audit.ProductItemSnapshotProvider;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemTechLineDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemTechVersionDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemTechUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemTechLineEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemTechVersionEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemTechFields;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductMaterialVO;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** 款号技术资料的授权裁剪、并发、旧快照与整组替换边界。 */
class ProductItemTechServiceTest {
    private final FieldAccess fields = mock(FieldAccess.class);
    private final ProductItemDao items = mock(ProductItemDao.class);
    private final ProductItemTechLineDao lines = mock(ProductItemTechLineDao.class);
    private final ProductItemTechVersionDao versions = mock(ProductItemTechVersionDao.class);
    private final ProductItemTechService service = new ProductItemTechService(items, lines, versions, null, null,
            mock(DataScopeResolver.class), null, fields, null, mock(PageDesignService.class));

    @AfterEach
    void clear() {
        RequestUtil.remove();
    }

    private void allowTech() {
        var grants = new UserPermission();
        grants.setPermissionList(List.of("product:item:query", "product:item:techQuery", "product:item:update", "product:item:techSave"));
        RequestUtil.setOpenAccount(8L);
        RequestUtil.setPermissionSource(() -> grants);
        when(fields.canView("productItemTechFee", "name")).thenReturn(true);
        when(fields.canView("productItemTechFee", "approvedFlag")).thenReturn(true);
        when(items.canCopyMaterial(eq(15L), any())).thenReturn(true);
        when(items.lockItems(eq(List.of(15L)), any())).thenReturn(List.of(new ProductItemEntity()));
    }

    @Test
    void explicitUnitsAndPerColumnPermissionsProtectMeasurementHistory() {
        var input = new ProductItemTechUpdateDTO.Row();
        input.setName("后中长");
        input.setMeasureValue(new BigDecimal("39.3701"));
        input.setStyleSize("M");
        assertThrows(BusinessException.class, () -> merge(Group.GRADE, input, null, key -> true));
        input.setMeasureUnit("in");
        input.setStepBefore(new BigDecimal("-1"));
        input.setPositiveError(BigDecimal.ONE);
        var old = merge(Group.GRADE, input, null, key -> true);
        old.setId(11L);
        var patch = new ProductItemTechUpdateDTO.Row();
        patch.setId(11L);
        patch.setMeasureUnit("cm");
        patch.setMeasureValue(new BigDecimal("100"));
        assertThrows(BusinessException.class, () -> merge(Group.GRADE, patch, old, key -> !key.equals("positiveError")));
        assertThrows(BusinessException.class, () -> merge(Group.GRADE, patch, old, key -> true));
        patch.setStepBefore(new BigDecimal("-2.54"));
        patch.setPositiveError(new BigDecimal("2.54"));
        assertEquals("cm", merge(Group.GRADE, patch, old, key -> true).getMeasureUnit());
        patch.setStepBefore(null);
        patch.setPositiveError(null);
        patch.setMeasureUnit(null);
        patch.setMeasureValue(null);
        patch.setRemark("客户原样");
        var saved = merge(Group.GRADE, patch, old, key -> key.equals("remark"));
        assertEquals("in", saved.getMeasureUnit());
        assertEquals(new BigDecimal("39.3701"), saved.getMeasureValue());
        assertEquals(new BigDecimal("-1"), saved.getStepBefore());
    }

    @Test
    void fittingRequiresNameAndDisallowsGradeOrFillFields() {
        var input = new ProductItemTechUpdateDTO.Row();
        input.setName("袖长");
        input.setMeasureValue(BigDecimal.TEN);
        input.setMeasureUnit("cm");
        assertThrows(BusinessException.class, () -> merge(Group.FITTING, input, null, key -> true));
        input.setPersonName("示例");
        assertEquals("示例", merge(Group.FITTING, input, null, key -> true).getPersonName());
        input.setStyleSize("M");
        assertThrows(BusinessException.class, () -> merge(Group.FITTING, input, null, key -> true));
        input.setStyleSize(null);
        input.setFillRate(BigDecimal.ONE);
        assertThrows(BusinessException.class, () -> merge(Group.FITTING, input, null, key -> true));
        assertFalse(ProductItemTechService.reviewable("fitting"));
        for (var key : List.of("grade", "fill", "box")) assertTrue(ProductItemTechService.reviewable(key));
    }

    @Test
    void fillWeightRequiresResultAndBothInputsInDetailAndWebhook() {
        allowTech();
        var input = new ProductItemTechUpdateDTO.Row();
        input.setName("后片");
        input.setStyleSize("M");
        input.setFillArea(new BigDecimal("0.0001"));
        assertThrows(BusinessException.class, () -> merge(Group.FILL, input, null, key -> true));
        input.setFillRate(new BigDecimal("0.0001"));
        var row = merge(Group.FILL, input, null, key -> true);
        row.setId(11L);
        when(lines.rows(15L, "fill")).thenReturn(List.of(row));
        var key = "productItemTechFill";
        when(fields.canView(key, "fillArea")).thenReturn(true);
        when(fields.canView(key, "fillWeight")).thenReturn(true);
        assertNull(service.queryDetail(15L, "fill").getRows().getFirst().getFillWeight());
        assertThrows(BusinessException.class, () -> service.queryWebhook(15L, "fill", Set.of("fillWeight")));
        when(fields.canView(key, "fillRate")).thenReturn(true);
        var visible = service.queryWebhook(15L, "fill", Set.of("fillWeight"));
        assertEquals(new BigDecimal("0.00000001"), visible.getRows().getFirst().getFillWeight());
        when(fields.canView(key, "fillWeight")).thenReturn(false);
        assertNull(service.queryDetail(15L, "fill").getRows().getFirst().getFillWeight());
        assertThrows(BusinessException.class, () -> service.queryWebhook(15L, "fill", Set.of("fillWeight")));
    }

    @Test
    void decimalTextPreservesSmallAndLargeValues() throws Exception {
        var row = new ProductItemTechUpdateDTO.Row();
        row.setQuantity(new BigDecimal("0.00000011"));
        row.setPrice(new BigDecimal("99999999999999.9999"));
        row.setLossRate(new BigDecimal("3.00000000"));
        var json = new ObjectMapper().valueToTree(row);
        assertEquals("0.00000011", json.get("quantity").textValue());
        assertEquals("99999999999999.9999", json.get("price").textValue());
        assertEquals("3", json.get("lossRate").textValue());
    }

    @Test
    void newPicturesRequireCommonFolderUploadRightAndOwnershipOrFileQuery() {
        var uploader = mock(RequestUser.class);
        when(uploader.getUserId()).thenReturn(8L);
        RequestUtil.setRequestUser(uploader);
        RequestUtil.setOpenAccount(8L);
        var grants = new UserPermission();
        grants.setPermissionList(List.of());
        RequestUtil.setPermissionSource(() -> grants);
        var file = new FileVO();
        file.setFolderType(1);
        file.setFileType("JPEG");
        file.setCreateBy(8L);
        assertTrue(ProductItemTechService.usableImage(file, false));
        assertFalse(ProductItemTechService.usableImage(file, true));
        grants.setPermissionList(List.of("support:file:upload"));
        assertTrue(ProductItemTechService.usableImage(file, true));
        file.setCreateBy(9L);
        assertFalse(ProductItemTechService.usableImage(file, true));
        grants.setPermissionList(List.of("support:file:upload", "support:file:query"));
        assertTrue(ProductItemTechService.usableImage(file, true));
        file.setFolderType(14);
        assertFalse(ProductItemTechService.usableImage(file, true));
        assertFalse(ProductItemTechService.usableImage(file, false));
        file.setFolderType(1);
        file.setFileType("svg");
        assertFalse(ProductItemTechService.usableImage(file, true));
    }

    @Test
    void eachGroupAndCreateResourceExactlyMatchPermittedKeys() {
        for (Group group : Group.values()) {
            for (String suffix : List.of("", "Create")) {
                var model = java.util.Arrays.stream(ProductItemTechFields.class.getDeclaredClasses())
                        .filter(c -> group.resource.concat(suffix).equals("productItemTech" + c.getSimpleName())).findFirst().orElseThrow();
                var expected = new java.util.HashSet<>(group.keys);
                if (suffix.isEmpty() && group.reviewable()) expected.add("approvedFlag");
                if (suffix.isEmpty() && group == Group.FILL) expected.add("fillWeight");
                if (suffix.isEmpty() && group == Group.BOX) expected.add("volume");
                assertEquals(expected, java.util.Arrays.stream(model.getDeclaredFields())
                        .map(java.lang.reflect.Field::getName).collect(java.util.stream.Collectors.toSet()));
            }
        }
        assertThrows(BusinessException.class, () -> Group.of("other"));
    }

    @Test
    void conditionallyClearOnlyEditableValuesAndPreserveOtherFields() {
        var old = new ProductItemTechLineEntity();
        old.setId(10L);
        old.setName("附加费用");
        old.setPrice(BigDecimal.TEN);
        old.setRemark("说明");
        var patch = new ProductItemTechUpdateDTO.Row();
        patch.setId(10L);
        patch.setClearFields(List.of("price"));
        assertThrows(BusinessException.class, () -> merge(Group.FEE, patch, old, "remark"::equals));
        patch.setClearFields(List.of("remark"));
        var merged = merge(Group.FEE, patch, old, "remark"::equals);
        assertNull(merged.getRemark());
        assertEquals(BigDecimal.TEN, merged.getPrice());
        patch.setRemark("冲突");
        assertThrows(BusinessException.class, () -> merge(Group.FEE, patch, old, k -> true));
    }

    @Test
    void foreignIdsCrossGroupKeysAndMissingRequiredFieldsAreRejected() {
        var row = new ProductItemTechUpdateDTO.Row();
        row.setName("测试");
        row.setId(3L);
        assertThrows(BusinessException.class, () -> merge(Group.PACK, row, null, k -> true));
        row.setId(null);
        row.setCountry("中国");
        assertThrows(BusinessException.class, () -> merge(Group.PACK, row, null, k -> true));
        assertEquals("中国", merge(Group.WASH, row, null, k -> true).getCountry());
        row.setCountry(null);
        assertThrows(BusinessException.class, () -> merge(Group.FEE, row, null, k -> true));
        row.setName(" ");
        assertThrows(BusinessException.class, () -> merge(Group.PACK, row, null, k -> true));
    }

    @Test
    void validateMaterialAndStyleReferencesAgainstSavedSnapshot() {
        var row = new ProductItemTechUpdateDTO.Row();
        row.setMaterialLineId(3L);
        assertThrows(BusinessException.class, () -> merge(Group.CONSUMPTION, row, null, k -> true));
        row.setStyleColor("A");
        row.setStyleSize("L");
        row.setColorNumber("藏青 (01)");
        var merged = merge(Group.CONSUMPTION, row, null, k -> true);
        var snapshot = new ProductMaterialVO.Snapshot();
        assertThrows(BusinessException.class, () -> checkSnapshot(merged, snapshot));
        snapshot.setColors(List.of("藏青 (01)"));
        checkSnapshot(merged, snapshot);
        checkVariant(merged, List.of("A"), List.of("L"));
        assertThrows(BusinessException.class, () -> checkVariant(merged, List.of("B"), List.of("L")));
        assertThrows(BusinessException.class, () -> checkVariant(merged, List.of("A"), List.of("M")));
        merged.setSpecName("160cm");
        assertThrows(BusinessException.class, () -> checkSnapshot(merged, snapshot));
    }

    @Test
    void sourcePermissionMustAlsoBeVisible() {
        when(fields.canView("productItemTechConsumption", "styleSize")).thenReturn(true);
        assertFalse(ProductItemTechService.canViewGroup(fields, "consumption"));
        when(fields.canView("productItem", "materials")).thenReturn(true);
        assertFalse(ProductItemTechService.canViewGroup(fields, "consumption"));
        when(fields.canView("productItem", "sizes")).thenReturn(true);
        assertTrue(ProductItemTechService.canViewGroup(fields, "consumption"));
    }

    @Test
    void hidePriceOnReadAndRefuseWholeWebhookWhenItIsMapped() {
        allowTech();
        var row = new ProductItemTechLineEntity();
        row.setId(1L);
        row.setName("检测");
        row.setPrice(BigDecimal.TEN);
        when(lines.rows(15L, "fee")).thenReturn(List.of(row));
        var visible = service.queryDetail(15L, "fee").getRows().getFirst();
        assertEquals("检测", visible.getName());
        assertNull(visible.getPrice());
        assertThrows(BusinessException.class, () -> service.queryWebhook(15L, "fee", Set.of("name", "price")));
        assertThrows(BusinessException.class, () -> service.queryDetail(16L, "fee"));
    }

    @Test
    void approvalsUseSeparatePermissionsAndBlockEditsUntilReversed() {
        allowTech();
        var actor = mock(RequestUser.class);
        when(actor.getUserId()).thenReturn(8L);
        RequestUtil.setRequestUser(actor);
        var grants = new UserPermission();
        var codes = new java.util.ArrayList<>(List.of("product:item:query", "product:item:techQuery",
                "product:item:update", "product:item:techSave", "product:item:packApprove"));
        grants.setPermissionList(codes);
        RequestUtil.setPermissionSource(() -> grants);
        when(fields.canView(eq("productItemTechFee"), anyString())).thenReturn(true);
        var version = new ProductItemTechVersionEntity();
        version.setId(5L);
        version.setItemId(15L);
        version.setGroupCode("fee");
        version.setVersion(1);
        version.setApprovedFlag(false);
        when(versions.selectOne(any())).thenReturn(version);
        when(versions.update(any(ProductItemTechVersionEntity.class), any())).thenAnswer(call -> {
            var current = call.getArgument(0, ProductItemTechVersionEntity.class);
            current.setVersion(current.getVersion() + 1);
            return 1;
        });
        var current = new ProductItemTechLineEntity();
        current.setId(11L);
        current.setName("运费");
        current.setPrice(BigDecimal.TEN);
        when(lines.rows(15L, "fee")).thenReturn(List.of(current));
        assertThrows(BusinessException.class, () -> service.review(15L, "fee", 1, true));
        codes.add("product:item:feeApprove");
        assertThrows(BusinessException.class, () -> service.review(15L, "fee", 2, true));
        assertTrue(service.review(15L, "fee", 1, true).getApprovedFlag());
        assertEquals(8L, version.getApproverId());
        assertNotNull(version.getApproveTime());
        assertThrows(BusinessException.class, () -> service.review(15L, "fee", 2, true));
        var change = new ProductItemTechUpdateDTO();
        change.setRows(List.of());
        change.setVersion(2);
        assertThrows(BusinessException.class, () -> service.update(15L, "fee", change));
        assertThrows(BusinessException.class, () -> service.review(15L, "fee", 2, false));
        codes.add("product:item:feeRevoke");
        assertFalse(service.review(15L, "fee", 2, false).getApprovedFlag());
        assertNull(version.getApproverId());
        assertNull(version.getApproveTime());
        assertEquals(3, version.getVersion());
    }

    @Test
    void stateIsIndependentlyProtectedAndCannotBeInferredFromEdits() {
        allowTech();
        when(fields.canView("productItemTechFee", "approvedFlag")).thenReturn(false);
        assertNull(service.queryDetail(15L, "fee").getApprovedFlag());
        assertThrows(BusinessException.class, () -> service.update(15L, "fee", new ProductItemTechUpdateDTO()));
        verify(items, never()).lockItems(any(), any());
    }

    @Test
    void auditHidesRawSnapshotsAndStripsGroupVersionAfterPermissionCheck() {
        var grants = new UserPermission();
        grants.setPermissionList(List.of("product:item:query", "product:item:techQuery", "support:dataChangeLog:detail"));
        RequestUtil.setOpenAccount(8L);
        RequestUtil.setPermissionSource(() -> grants);
        when(fields.canView("productItemTechPack", "name")).thenReturn(true);
        when(fields.canView("productItemTechFee", "name")).thenReturn(true);
        when(fields.canView("productItemTechFee", "approvedFlag")).thenReturn(true);
        var provider = new ProductItemSnapshotProvider(items, null, null, fields, new ObjectMapper());
        var row = new DataChangeLogVO();
        row.setBeforeData("原始快照");
        row.setAfterData("原始快照");
        var change = DataChangeLogFieldChange.builder().field("techFee").before("未审核#1").after("已审核#2").build();
        var denied = DataChangeLogFieldChange.builder().field("techPack").before("原始值").after("原始值").build();
        row.setChangeDetail(DataChangeLogDetail.builder().fields(List.of(change, denied)).build());
        provider.filter(row);
        assertNull(row.getAfterData());
        assertNull(row.getBeforeData());
        assertEquals(List.of(change), row.getChangeDetail().getFields());
        assertEquals("其他费用", change.getLabel());
        assertEquals("未审核", change.getBefore());
        assertEquals("已审核（已更新）", change.getAfter());
        grants.setPermissionList(List.of("product:item:query", "support:dataChangeLog:detail"));
        provider.filter(row);
        assertTrue(row.getChangeDetail().getFields().isEmpty());
    }

    @Test
    void unchangedValuesAndDecimalPaddingAreNotChanges() {
        var previous = new ProductItemTechLineEntity();
        previous.setId(11L);
        previous.setName("检测");
        previous.setPrice(BigDecimal.TEN);
        var input = new ProductItemTechUpdateDTO.Row();
        input.setId(11L);
        input.setPrice(new BigDecimal("10.0000"));
        var same = merge(Group.FEE, input, previous, k -> true);
        assertFalse(changed(Group.FEE, previous, same));
        same.setPrice(new BigDecimal("10.0001"));
        assertTrue(changed(Group.FEE, previous, same));
    }

    @Test
    void staleGroupDoesNotReachDataWrites() {
        allowTech();
        var previous = new ProductItemTechVersionEntity();
        previous.setVersion(2);
        when(versions.selectOne(any())).thenReturn(previous);
        var input = new ProductItemTechUpdateDTO();
        input.setVersion(1);
        input.setRows(List.of());
        assertThrows(BusinessException.class, () -> service.update(15L, "fee", input));
        verifyNoInteractions(lines);
    }

    @Test
    void createNeedsSeparateWriteGrantAndNotOnlyEdit() {
        allowTech();
        when(versions.insert(any(ProductItemTechVersionEntity.class))).thenReturn(1);
        when(fields.canView("productItemTechFee", "price")).thenReturn(true);
        when(fields.canEdit(eq("productItemTechFee"), anyString())).thenReturn(true);
        var row = new ProductItemTechUpdateDTO.Row();
        row.setName("测试");
        row.setPrice(BigDecimal.TEN);
        var input = new ProductItemTechUpdateDTO();
        input.setVersion(0);
        input.setRows(List.of(row));
        assertThrows(BusinessException.class, () -> service.update(15L, "fee", input));
        verify(lines, never()).insert(any(ProductItemTechLineEntity.class));
        when(fields.canEdit(eq("productItemTechFeeCreate"), anyString())).thenReturn(true);
        when(lines.insert(any(ProductItemTechLineEntity.class))).thenAnswer(call -> {
            call.getArgument(0, ProductItemTechLineEntity.class).setId(22L);
            return 1;
        });
        var result = service.update(15L, "fee", input);
        assertEquals(1, result.getVersion());
        assertEquals(22L, result.getRows().getFirst().getId());
    }
}
