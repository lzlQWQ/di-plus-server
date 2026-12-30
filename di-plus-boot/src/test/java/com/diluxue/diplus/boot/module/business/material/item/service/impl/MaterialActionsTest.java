package com.diluxue.diplus.boot.module.business.material.item.service.impl;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialBatchDTO;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.material.item.domain.vo.MaterialItemVO;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialItemAddDTO;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialItemUpdateDTO;
import java.util.List;
import com.diluxue.diplus.boot.module.business.material.item.domain.bo.MaterialItemParts;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.beans.factory.ObjectProvider;
import com.diluxue.diplus.boot.module.business.material.item.service.MaterialItemService;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductMaterialService;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemPolicyService;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemMaterialDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemTechLineDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemMaterialEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductMaterialVO;
import static org.mockito.Mockito.*;

import static org.junit.jupiter.api.Assertions.*;

/** 纯内存回归，覆盖组合维度、历史引用和申请状态。 */
class MaterialActionsTest {
    /** 合并不得把目标混入追加来源，逐条审计应按主键顺序且保留独立版本。 */
    @Test
    @SuppressWarnings("unchecked")
    void mergeBatch() {
        ObjectProvider<MaterialItemService> proxy = mock(ObjectProvider.class);
        var delegate = mock(MaterialItemService.class);
        when(proxy.getObject()).thenReturn(delegate);
        var service = new MaterialItemServiceImpl(mock(FieldAccess.class), null, proxy, null, null, null, null, null, null, null);
        var input = new MaterialBatchDTO.Merge();
        input.setId(21L);
        input.setVersion(4);
        input.setTargetId(42L);
        input.setTargetVersion(6);
        var extra = new MaterialBatchDTO.Target();
        extra.setId(42L);
        extra.setVersion(7);
        input.setAdditionalSources(List.of(extra));
        assertThrows(BusinessException.class, () -> service.mergeMaterial(input));
        verifyNoInteractions(delegate);
        extra.setId(10L);
        service.mergeMaterial(input);
        var ordered = inOrder(delegate);
        ordered.verify(delegate).mergeSingle(argThat(line -> line.getId() == 10L && line.getVersion() == 7));
        ordered.verify(delegate).mergeSingle(argThat(line -> line.getId() == 21L && line.getVersion() == 4));
    }

    /** 已确认的款号用料不能重定向。未确认行保留原用量和主键，即使目标版本较低也允许新来源。 */
    @Test
    void redirectPreservesUsage() {
        var links = mock(ProductItemMaterialDao.class);
        var service = new ProductMaterialService(links, null, null, null, null, null, null, null, mock(ProductItemPolicyService.class), null);
        ReflectionTestUtils.setField(service, "techLines", mock(ProductItemTechLineDao.class));
        var row = new ProductItemMaterialEntity();
        row.setId(12L);
        row.setMaterialId(101L);
        row.setSourceVersion(9);
        row.setQuantity(java.math.BigDecimal.TEN);
        row.setConfirmedAt(java.time.LocalDateTime.of(2026, 12, 1, 0, 0));
        var snapshot = new ProductMaterialVO.Snapshot();
        when(links.selectList(any())).thenReturn(List.of(row));
        when(links.updateById(row)).thenReturn(1);
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "refreshRows", 99L, 101L, 102L, 1, snapshot));
        verify(links, never()).updateById(row);
        row.setConfirmedAt(null);
        ReflectionTestUtils.invokeMethod(service, "refreshRows", 99L, 101L, 102L, 1, snapshot);
        verify(links).updateById(row);
        assertEquals(12L, row.getId());
        assertEquals(102L, row.getMaterialId());
        assertEquals(1, row.getSourceVersion());
        assertEquals(java.math.BigDecimal.TEN, row.getQuantity());
        assertSame(snapshot, row.getSnapshot());
    }

    private MaterialItemParts.Color color(String code, String name) {
        var color = new MaterialItemParts.Color();
        color.setCode(code);
        color.setName(name);
        return color;
    }

    @Test
    void ambiguousColorsCannotIdentifyBarcodes() {
        var row = new MaterialItemEntity();
        row.setColors(List.of(color("01", "浅黄")));
        var issued = MaterialItemServiceImpl.missingCodes(row, List.of());
        row.setColors(List.of(color("01", "浅黄"), color("01", "金黄")));
        assertThrows(BusinessException.class, () -> MaterialItemServiceImpl.missingCodes(row, List.of()));
        assertThrows(BusinessException.class, () -> MaterialItemServiceImpl.verifyIssuedCodes(row, issued));
        row.setColors(List.of(color("", "金黄")));
        assertThrows(BusinessException.class, () -> MaterialItemServiceImpl.missingCodes(row, List.of()));
    }

    /** 生成后可补齐新组合，已发码的旧组合不允许丢失。 */
    @Test
    void stableDimensions() {
        var row = new MaterialItemEntity();
        row.setId(12L);
        row.setColors(List.of(color("A", ""), color("A|B", "")));
        row.setSpecifications(List.of("B|C", "C"));
        var codes = MaterialItemServiceImpl.missingCodes(row, List.of());
        assertEquals(4, codes.size());
        assertTrue(codes.stream().allMatch(code -> row.getId().equals(code.getMaterialId())));
        assertTrue(MaterialItemServiceImpl.missingCodes(row, codes).isEmpty());
        row.setSpecifications(List.of("C", "B|C", "D"));
        assertEquals(2, MaterialItemServiceImpl.missingCodes(row, codes).size());
        MaterialItemServiceImpl.verifyIssuedCodes(row, codes);
        row.setColors(List.of(color("A", "")));
        assertThrows(BusinessException.class, () -> MaterialItemServiceImpl.verifyIssuedCodes(row, codes));
    }

    /** 未指定维度时只发一个条码，后续不可用新色号改写原码。 */
    @Test
    void missingDimension() {
        var row = new MaterialItemEntity();
        var codes = MaterialItemServiceImpl.missingCodes(row, List.of());
        assertEquals(1, codes.size());
        assertEquals("", codes.getFirst().getSpec());
        assertEquals("", codes.getFirst().getColorCode());
        row.setColors(List.of(color("01", "")));
        assertThrows(BusinessException.class, () -> MaterialItemServiceImpl.verifyIssuedCodes(row, codes));
    }

    /** 审核后出现其他写入不能反向覆盖，未提交的申请不可审。 */
    @Test
    void staleApprovalAndMerge() {
        var service = new MaterialItemServiceImpl(mock(FieldAccess.class), null, null, null, null, null, null, null, null, null);
        var row = new MaterialItemEntity();
        row.setDisabledFlag(false);
        row.setChangeState("APPROVED");
        row.setApprovalVersion(3);
        row.setVersion(4);
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "finalizeChange", row, false));
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "finalizeChange", row, true));
        row.setChangeState("PENDING");
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(MaterialItemServiceImpl.class, "requireMutable", row));
        var input = new MaterialBatchDTO.Merge();
        input.setId(12L);
        input.setTargetId(12L);
        assertThrows(BusinessException.class, () -> service.mergeMaterial(input));
    }

    /** 只按更新分组检查改码 -> 允许真实旧码 -> 拒绝空白及超长编码。 */
    @Test
    void validatesArchiveCodeOnlyOnExplicitUpdate() {
        try (var factory = jakarta.validation.Validation.buildDefaultValidatorFactory()) {
            // 和字段权限合并阶段一致，只校验明确提交的字段。
            var validator = factory.getValidator();
            assertTrue(validator.validateValue(MaterialItemUpdateDTO.class, "code", "0001-原码", FieldAccess.Update.class).isEmpty());
            assertTrue(validator.validateValue(MaterialItemUpdateDTO.class, "code", "0".repeat(80), FieldAccess.Update.class).isEmpty());
            assertFalse(validator.validateValue(MaterialItemUpdateDTO.class, "code", "0".repeat(81), FieldAccess.Update.class).isEmpty());
            assertFalse(validator.validateValue(MaterialItemUpdateDTO.class, "code", "  ", FieldAccess.Update.class).isEmpty());
            assertFalse(validator.validateValue(MaterialItemUpdateDTO.class, "code", null, FieldAccess.Update.class).isEmpty());
        }
    }

    /** 主档和新增字段独立登记，派生状态与条码只读。 */
    @Test
    void registration() {
        var registry = new FieldAccess(MaterialItemVO.class, MaterialItemVO.CreateFields.class,
                MaterialItemAddDTO.class, MaterialItemUpdateDTO.class);
        assertTrue(registry.definition("materialItem", "code").editable());
        assertFalse(registry.definition("materialItem", "barcodes").editable());
        assertFalse(registry.definition("materialItem", "changeState").editable());
        assertTrue(registry.definition("materialItemCreate", "changeReason").editable());
    }
}
