package com.diluxue.diplus.boot.module.business.product.item.service;

import static com.diluxue.diplus.boot.module.business.product.item.service.ProductItemTechRules.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.Mockito.*;

import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemTechLineDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemTechVersionDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemTechUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemTechLineEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemTechVersionEntity;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** 箱规按款保存。跨款读取只提供带入草稿所需的可见、可新增值。 */
class ProductItemPackingTest {
    private final ProductItemDao styles = mock(ProductItemDao.class);
    private final ProductItemTechLineDao lines = mock(ProductItemTechLineDao.class);
    private final ProductItemTechVersionDao versions = mock(ProductItemTechVersionDao.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    private final ProductItemTechService service = new ProductItemTechService(styles, lines, versions, null, null,
            mock(DataScopeResolver.class), mock(DataScopeOperations.class, returnsFirstArg()), fields,
            null, mock(PageDesignService.class));

    @AfterEach
    void clear() {
        RequestUtil.remove();
    }

    private static ProductItemTechUpdateDTO.Row sample(String size) {
        var row = new ProductItemTechUpdateDTO.Row();
        row.setSchemeName("春季");
        row.setName("一号箱");
        row.setStyleSize(size);
        row.setPieces(20);
        row.setBoxLength(new BigDecimal("60.000"));
        row.setBoxWidth(new BigDecimal("40.000"));
        row.setBoxHeight(new BigDecimal("30.000"));
        row.setBoxWeight(new BigDecimal("1.2000"));
        row.setRemark("示例");
        return row;
    }

    private static ProductItemTechLineEntity saved(String size) {
        var row = merge(Group.BOX, sample(size), null, key -> true);
        row.setId(19L);
        return row;
    }

    private void authorize() {
        var grants = new UserPermission();
        grants.setPermissionList(List.of("product:item:query", "product:item:techQuery", "product:item:update",
                "product:item:techSave", "product:item:boxCopy"));
        RequestUtil.setOpenAccount(8L);
        RequestUtil.setPermissionSource(() -> grants);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canEdit(anyString(), anyString())).thenReturn(true);
        when(styles.canCopyMaterial(eq(15L), any())).thenReturn(true);
        when(styles.selectCount(any())).thenReturn(1L);
        when(lines.rows(15L, "box")).thenReturn(List.of(saved("M")));
    }

    @Test
    void universalAndSizedRowsMustBeSeparateBoxTypes() {
        assertDoesNotThrow(() -> checkBoxes(List.of(saved("M"), saved("L"))));
        assertThrows(BusinessException.class, () -> checkBoxes(List.of(saved("M"), saved("M"))));
        assertThrows(BusinessException.class, () -> checkBoxes(List.of(saved(null), saved("M"))));
        assertThrows(BusinessException.class, () -> checkBoxes(List.of(saved("M"), saved(null))));
        var other = saved(null);
        other.setName("二号箱");
        assertDoesNotThrow(() -> checkBoxes(List.of(saved("M"), other)));
    }

    @Test
    void cannotClearRequiredFieldOrInjectIntoOtherGroup() {
        var patch = new ProductItemTechUpdateDTO.Row();
        patch.setId(19L);
        for (String key : List.of("schemeName", "name", "pieces", "boxLength", "boxWidth", "boxHeight")) {
            patch.setClearFields(List.of(key));
            assertThrows(BusinessException.class, () -> merge(Group.BOX, patch, saved(null), k -> true));
        }
        assertThrows(BusinessException.class, () -> merge(Group.PACK, sample(null), null, k -> true));
        patch.setClearFields(List.of("boxWeight"));
        assertThrows(BusinessException.class, () -> merge(Group.BOX, patch, saved(null), k -> false));
        var updated = merge(Group.BOX, patch, saved(null), "boxWeight"::equals);
        assertNull(updated.getBoxWeight());
        assertEquals(20, updated.getPieces());
    }

    @Test
    void cannotSilentlyTruncateFractionalPieces() throws Exception {
        var mapper = new ObjectMapper();
        assertEquals(5, mapper.readValue("{\"pieces\":\"5\"}", ProductItemTechUpdateDTO.Row.class).getPieces());
        assertThrows(com.fasterxml.jackson.databind.JsonMappingException.class,
                () -> mapper.readValue("{\"pieces\":5.6}", ProductItemTechUpdateDTO.Row.class));
    }

    @Test
    void rejectsNonPositiveDimensionsAndExcessPrecisionBeforeSql() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            var row = sample(null);
            assertTrue(validator.validate(row).isEmpty());
            row.setPieces(0);
            row.setBoxLength(BigDecimal.ZERO);
            row.setBoxWidth(new BigDecimal("10.0001"));
            row.setBoxHeight(new BigDecimal("1000000"));
            row.setBoxWeight(new BigDecimal("-0.001"));
            row.setNetWeight(new BigDecimal("0.00001"));
            assertEquals(6, validator.validate(row).size());
        }
    }

    @Test
    void volumeIsExactAndDoesNotLeakHiddenDimensions() {
        authorize();
        var box = service.queryDetail(15L, "box").getRows().getFirst();
        assertEquals("0.072", new ObjectMapper().valueToTree(box).get("volume").textValue());
        when(fields.canView("productItemTechBox", "boxLength")).thenReturn(false);
        var hidden = service.queryDetail(15L, "box").getRows().getFirst();
        assertNull(hidden.getBoxLength());
        assertNull(hidden.getVolume());
        assertThrows(BusinessException.class, () -> service.queryWebhook(15L, "box", Set.of("volume")));
    }

    @Test
    void templatesDoNotCarryIdsOrForbiddenColumnsAndNeverSaveAutomatically() {
        authorize();
        var source = new ProductItemTechVersionEntity();
        source.setApprovedFlag(true);
        source.setVersion(9);
        when(versions.selectOne(any())).thenReturn(null, source);
        when(fields.canView("productItemTechBox", "boxWeight")).thenReturn(false);
        when(fields.canEdit("productItemTechBoxCreate", "remark")).thenReturn(false);
        var output = service.queryTemplates(18L, 15L);
        var copy = output.getRows().getFirst();
        assertEquals(0, output.getVersion());
        assertFalse(output.getApprovedFlag());
        assertNull(copy.getId());
        assertNull(copy.getBoxWeight());
        assertNull(copy.getRemark());
        assertEquals("M", copy.getStyleSize());
        verify(styles, times(2)).selectCount(any());
        verify(lines).rows(15L, "box");
        verifyNoMoreInteractions(lines);
    }

    @Test
    void templatesFailClosedForDraftScopeOrMissingSizeRights() {
        authorize();
        assertThrows(BusinessException.class, () -> service.queryTemplates(15L, 15L));
        assertThrows(BusinessException.class, () -> service.queryTemplates(18L, 15L));
        when(styles.selectCount(any())).thenReturn(1L, 0L);
        assertThrows(BusinessException.class, () -> service.queryTemplates(18L, 15L));
        when(fields.canView("productItem", "sizes")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.queryTemplates(18L, 15L));
        verify(styles, times(4)).selectCount(any());
        verify(versions, times(2)).selectOne(any());
        verifyNoInteractions(lines);
    }
}
