package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryLineUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo.PartnerSupplierPayTypeVO;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.vo.PartnerFactoryLineVO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo.PartnerSupplierAttachmentVO;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PartnerRowsTest {
    @Test
    void attachmentListAndDynamicCreateAndUpdateAreIndependent() {
        var grants = new UserPermission();
        RequestUtil.setPermissionSource(() -> grants);
        try {
            String resource = "partnerSupplier";
            var dao = mock(PageDesignDao.class);
            var access = mock(FieldAccess.class);
            var pages = new PageDesignService(dao, access, mock(SnowflakeIdGenerator.class), mock(PageNotifications.class));
            when(dao.current(resource)).thenReturn(new PageDesignDao.Page(resource, 1, """
                    {"fields":[{"code":"ext_12","name":"批次","kind":"TEXT","anchor":"rows.attachments",
                    "active":true,"required":true,"serverValidate":true}],"actions":[]}
                    """));
            var row = new PartnerSupplierAttachmentVO();
            var rows = List.of(row);
            var newKey = List.of(11L);
            when(access.canView(resource, "ext_12")).thenReturn(true);
            when(access.canEdit(resource, "ext_12_new")).thenReturn(true);
            grants.setPermissionList(List.of("partner:supplier:query", "partner:supplier:attachmentQuery",
                    "partner:supplier:attachmentUpdate"));
            row.setRowExtensions(Map.of("ext_12", List.of("A")));
            assertThrows(BusinessException.class, () -> PartnerRows.ATTACHMENTS.add(pages, 2L, rows, newKey));
            grants.setPermissionList(List.of("partner:supplier:query", "partner:supplier:attachmentQuery",
                    "partner:supplier:attachmentList", "partner:supplier:attachmentUpdate"));
            PartnerRows.ATTACHMENTS.add(pages, 2L, rows, newKey);
            verify(dao).clearDetails(resource, 2L, List.of("ext_12"));
            assertThrows(BusinessException.class, () -> PartnerRows.ATTACHMENTS.save(pages, 2L, rows, newKey, List.of()));
            row.setRowExtensions(null);
            assertThrows(BusinessException.class, () -> PartnerRows.ATTACHMENTS.add(pages, 2L, rows, newKey));
            when(dao.detailCells(resource, 2L, List.of("ext_12"))).thenReturn(
                    List.of(new PageDesignDao.DetailCell(11L, "ext_12", 0, "A")));
            assertThrows(BusinessException.class, () -> PartnerRows.ATTACHMENTS.remove(pages, 2L, Set.of(11L)));
        } finally {
            RequestUtil.remove();
        }
    }

    @Test
    void mixedRowsUseInsertedKeysAndKeepExistingIdentity() {
        var pages = mock(PageDesignService.class);
        var first = new PartnerFactoryLineUpdateDTO.Row();
        var existing = new PartnerFactoryLineUpdateDTO.Row();
        existing.setId(88L);
        var last = new PartnerFactoryLineUpdateDTO.Row();
        var rows = List.of(first, existing, last);
        List<Long> old = Arrays.asList(null, 88L, null);
        PartnerRows.LINES.save(pages, 23L, rows, old, List.of(201L, 202L));
        verify(pages).saveRowChanges("partnerFactory", 23L, "lines", rows, old, List.of(201L, 88L, 202L), Set.of());
        PartnerRows.LINES.remove(pages, 23L, Set.of(88L));
        verify(pages).saveRowChanges("partnerFactory", 23L, "lines", List.of(), List.of(), List.of(), Set.of(88L));
    }

    @Test
    void sameNameRowsKeepDistinctVersionsAndRejectStaleOrForeignPatches() {
        var one = payType(81L, 1);
        var two = payType(82L, 3);
        var sheet = new PartnerRows.Sheet(11L, 7, 9, List.of(two, one));
        var patch = Map.of("ext_1", List.of("银行"));
        var access = mock(FieldAccess.class);
        var label = new java.util.StringJoiner(" · ").add("1");
        sheet.getPayTypes().get(0).appendLabel(label, access);
        assertEquals("1", label.toString());
        when(access.canView("partnerSupplierPayType", "name")).thenReturn(true);
        sheet.getPayTypes().get(0).appendLabel(label, access);
        assertEquals("1 · 月结", label.toString());
        assertEquals("82:3:9", sheet.getPayTypes().get(0).getId());
        assertEquals(Map.of("82", patch), sheet.patches(Map.of("82:3:9", patch)));
        for (var key : List.of("82:2:9", "82:3:8", "83:3:9")) {
            assertThrows(BusinessException.class, () -> sheet.patches(Map.of(key, patch)));
        }
        assertNull(PartnerRows.find("partnerSupplier", "lines"));
        assertNull(PartnerRows.find("partnerFactory", "attachments"));
        assertEquals(PartnerRows.ATTACHMENTS, PartnerRows.find("partnerSupplier", "attachments"));
    }

    @Test
    void realWorkbookChecksSectionParentAndChildVersions() throws Exception {
        var line = new PartnerFactoryLineVO();
        line.setId(9007199254740993L);
        line.setVersion(2);
        var attachment = new PartnerSupplierAttachmentVO();
        attachment.setId(71L);
        attachment.setVersion(4);
        roundTrip(PageModule.partnerFactory, "lines", line);
        roundTrip(PageModule.partnerSupplier, "attachments", attachment);
        roundTrip(PageModule.partnerSupplier, "payTypes", payType(72L, 6));
    }

    private void roundTrip(PageModule module, String section, PartnerRows.Item item) throws Exception {
        var records = mock(PageRecords.class);
        var workbook = new PageWorkbook(records, mock(FieldAccess.class));
        var config = new PageDesignService.Field("ext_2", "交付说明", PageDesignService.Kind.TEXT, null,
                "rows." + section, true, true, true, false, true);
        var visible = new PageDesignService.Visible(config, true, true, List.of());
        var schema = new PageDesignService.Schema(7, List.of(visible), List.of(), null);
        when(records.excel(module, false)).thenReturn(schema);
        when(records.excel(module, true)).thenReturn(schema);
        item.setRowExtensions(Map.of("ext_2", List.of("每月核对")));
        var sheet = new PartnerRows.Sheet(41L, 3, 8, List.of(item));
        var response = new MockHttpServletResponse();
        workbook.exportRows(module, section, sheet, 3, response);
        var file = new MockMultipartFile("file", response.getContentAsByteArray());
        var result = sheet.patches(workbook.previewRows(module, section, sheet, 3, file));
        assertEquals(Map.of(item.getId().toString(), item.getRowExtensions()), result);
        var updated = new PartnerRows.Sheet(41L, 3, 9, List.of(item));
        assertThrows(BusinessException.class, () -> workbook.previewRows(module, section, updated, 3, file));
        assertThrows(BusinessException.class, () -> workbook.previewRows(module, section, sheet, 4, file));
        assertThrows(BusinessException.class, () -> workbook.previewRows(module, "invalid", sheet, 3, file));
    }

    private PartnerSupplierPayTypeVO payType(Long id, int version) {
        var row = new PartnerSupplierPayTypeVO();
        row.setId(id);
        row.setVersion(version);
        row.setName("月结");
        return row;
    }
}
