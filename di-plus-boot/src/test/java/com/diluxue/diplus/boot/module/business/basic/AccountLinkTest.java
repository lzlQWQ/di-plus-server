package com.diluxue.diplus.boot.module.business.basic;

import com.diluxue.diplus.boot.module.business.basic.bankaccount.domain.dto.query.BasicBankAccountQueryDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.service.PartnerSupplierImporter;
import java.util.Set;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.domain.entity.BasicBankAccountEntity;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.service.impl.BasicBankAccountServiceImpl;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.dto.query.PartnerSupplierAddressQueryDTO;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.entity.PartnerSupplierAddressEntity;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyReferences;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 关联档案与历史名称并存时，权限、导入和筛选须使用同一口径。 */
class AccountLinkTest {

    /** 按实际注册表检查新增与编辑权限分开，兼容字段复用原权限。 */
    @Test
    void linkPermissionsUseBusinessFields() {
        var access = MvcConfig.fieldAccess();
        Map.of("partnerSupplier", List.of("voucherSubjectId"),
                "partnerSupplierAddress", List.of("voucherSubjectName", "covenantName"),
                "basicBankAccount", List.of("voucherSubjectName")).forEach((resource, keys) -> {
            for (String key : keys) {
                assertTrue(access.definition(resource, key).editable());
                assertTrue(access.definition(resource + "Create", key).editable());
            }
        });
    }

    /** 新增科目列后仍接受各历史版本的完整前缀，不能误收缺少任意一列的表。 */
    @Test
    void supplierAcceptsCurrentAndFormerTemplatePrefixes() {
        var importer = mock(PartnerSupplierImporter.class, CALLS_REAL_METHODS);
        assertEquals(Set.of(25, 29, 30), ReflectionTestUtils.invokeMethod(importer, "legacyColumnCounts"));
        List<?> columns = ReflectionTestUtils.invokeMethod(importer, "columns");
        assertNotNull(columns);
        assertEquals(31, columns.size());
    }

    /** 旧值不按同名自动绑定，保留前缀可往返，重名时拒绝猜测。 */
    @Test
    void importUsesExplicitReferencesAndPreservesLegacyText() {
        var index = SupplyReferences.optionIndex(List.of(new SelectOptionVO(1L, "面料采购单 · 月结"),
                new SelectOptionVO(2L, "辅料采购单 · 月结"), new SelectOptionVO(3L, "外协 · 现结")));
        assertNull(SupplyReferences.resolve(index, "月结", false));
        assertNull(SupplyReferences.resolve(index, "现结", true));
        assertNull(SupplyReferences.resolve(index, "档案:月结", true));
        assertEquals(3L, SupplyReferences.resolve(index, "现结", false));
        assertEquals(1L, SupplyReferences.resolve(index, SupplyReferences.exportCell(1L, "面料采购单 · 月结"), true));
        for (String raw : List.of("月结", "档案:现结", "文字:账期")) {
            String cell = SupplyReferences.exportCell(null, raw);
            assertFalse(SupplyReferences.linked(cell));
            assertEquals(raw, SupplyReferences.legacyText(cell));
        }
    }

    /** 停用不影响编辑旧数据，替换和解除时必须复核来源，关联不存客户端标签。 */
    @Test
    void verifyChangedReferencesOnly() {
        var service = new BasicBankAccountServiceImpl(mock(FieldAccess.class));
        var supply = mock(SupplyReferences.class);
        ReflectionTestUtils.setField(service, "supply", supply);
        var row = new BasicBankAccountEntity();
        row.setBankAccount("10002");
        row.setVoucherSubjectId(21L);
        row.setVoucherSubjectName("客户端文字");
        var old = new BasicBankAccountEntity();
        old.setVoucherSubjectId(21L);
        ReflectionTestUtils.invokeMethod(service, "validate", row, old);
        verifyNoInteractions(supply);
        assertNull(row.getVoucherSubjectName());
        row.setVoucherSubjectId(22L);
        ReflectionTestUtils.invokeMethod(service, "validate", row, old);
        verify(supply).verify(SupplyKind.Subject, 22L);
        row.setVoucherSubjectId(null);
        doThrow(new BusinessException("无权操作")).when(supply).verify(SupplyKind.Subject, null);
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "validate", row, old));
    }

    /** 无来源权限时不按真实标签计数或排序，仍保留历史文字筛选。 */
    @Test
    void headerUsesOnlyAuthorizedExpressions() {
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "account-links");
        TableInfoHelper.initTableInfo(assistant, PartnerSupplierAddressEntity.class);
        TableInfoHelper.initTableInfo(assistant, BasicBankAccountEntity.class);
        var fields = mock(FieldAccess.class);
        when(fields.activate()).thenCallRealMethod();
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        try (var ignored = fields.activate()) {
            var query = new PartnerSupplierAddressQueryDTO();
            var filter = new PageParam.HeaderFilter();
            filter.setField("voucherSubjectName");
            filter.setValue("应付_01%");
            query.setHeaderFilters(List.of(filter));
            var sort = new PageParam.HeaderSort();
            sort.setField("covenantName");
            sort.setAsc(true);
            query.setHeaderSort(sort);
            var hidden = query.toWrapper(false, false).getSqlSegment();
            assertFalse(hidden.contains("supply_record"));
            assertFalse(hidden.contains("basic_covenant"));
            assertTrue(hidden.contains("voucher_subject_id IS NULL"));
            assertTrue(hidden.contains("covenant_id IS NULL"));
            var visible = query.toWrapper(true, true).getSqlSegment();
            assertTrue(visible.contains("supply_record"));
            assertTrue(visible.contains("basic_covenant"));
            assertFalse(visible.contains(filter.getValue()));
            // 不同建表默认规则在 LIKE 比较时必须使用统一字符序。
            assertTrue(visible.contains("covenant_name COLLATE utf8mb4_0900_as_cs"));
            assertTrue(visible.contains("r.name) COLLATE utf8mb4_0900_as_cs"));
            var bank = new BasicBankAccountQueryDTO();
            bank.setKeyword("应付账款");
            String keyword = bank.toWrapper(true).getSqlSegment();
            assertTrue(keyword.contains("voucher_subject_name COLLATE utf8mb4_0900_as_cs"));
            assertTrue(keyword.contains("r.name) COLLATE utf8mb4_0900_as_cs"));
            assertFalse(keyword.contains(bank.getKeyword()));
            assertFalse(bank.toWrapper(false).getSqlSegment().contains("supply_record"));
        }
    }
}
