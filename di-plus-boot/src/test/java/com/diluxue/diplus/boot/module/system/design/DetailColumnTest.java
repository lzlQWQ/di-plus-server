package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.finance.voucher.domain.entity.VoucherEntity;
import com.diluxue.diplus.boot.module.business.finance.voucher.domain.entity.VoucherLine;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.cooperation.domain.bo.CooperationAdjustmentBO.Fee;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.sample.service.SampleKind;
import com.diluxue.diplus.boot.module.business.sample.service.SampleService;
import com.diluxue.diplus.boot.module.business.sales.service.SalesService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;

import static com.diluxue.diplus.boot.module.system.design.PageDesignService.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** 以原单实际行键验证工作簿与通知目录，禁止按行号或跨组回填。 */
class DetailColumnTest {
    @Test void technicalGroupsStayOnProductAndSamplesMatchBusinessSections() {
        var groups=Map.of("techStandard","standard","techCustoms","customs","techPattern","pattern",
                "techPaper","paper","techCustomer","customer");
        groups.forEach((section,group) -> {
            assertTrue(DetailColumn.sections("productItem").containsKey(section));
            assertEquals(group,DetailColumn.technicalGroup("productItem",section));
            assertNull(DetailColumn.technicalGroup("sampleOrder",section));
        });
        assertNull(DetailColumn.technicalGroup("productItem","techUnknown"));
        for (var kind:SampleKind.values()) {
            assertTrue(DetailColumn.sections(kind.resource).keySet().containsAll(kind.sections().keySet()));
        }
        assertFalse(DetailColumn.sections("sampleOrder").containsKey("schemes"));
        assertFalse(DetailColumn.sections("sampleQuote").containsKey("experiments"));
    }

    @Test void feeWorkbookRequiresApprovedParentCurrentRevisionAndWritableField() throws Exception {
        assertEquals("feeName",DetailColumn.permission("adjustmentFees"));
        var records=mock(PageRecords.class);
        var workbook=new PageWorkbook(records,mock(FieldAccess.class));
        var module=PageModule.cooperationProcess;
        var field=new Field("ext_1","费用说明",Kind.TEXT,null,"rows.adjustmentFees",true,true,true,false,true);
        var schema=new Schema(3,List.of(new Visible(field,true,true,List.of())),List.of(),null);
        when(records.excel(module,false)).thenReturn(schema);
        when(records.excel(module,true)).thenReturn(schema);
        var doc=new CooperationDocument();
        doc.setId(12L);
        doc.status="APPROVED";
        var values=Map.of("ext_1",List.of("说明"));
        doc.adjustmentFees=List.of(new Fee("运输",BigDecimal.ONE,null,9007199254740993L,values));
        var response=new MockHttpServletResponse();
        workbook.exportRows(module,"adjustmentFees",doc,4,response);
        var file=new MockMultipartFile("file",response.getContentAsByteArray());
        assertEquals(Map.of("9007199254740993",values),workbook.previewRows(module,"adjustmentFees",doc,4,file));
        assertThrows(BusinessException.class,()->workbook.previewRows(module,"adjustmentFees",doc,5,file));
        doc.status="DRAFT";
        assertThrows(BusinessException.class,()->workbook.previewRows(module,"adjustmentFees",doc,4,file));
        doc.status="APPROVED";
        when(records.excel(module,true)).thenReturn(new Schema(3,List.of(new Visible(field,true,false,List.of())),List.of(),null));
        assertThrows(BusinessException.class,()->workbook.previewRows(module,"adjustmentFees",doc,4,file));
    }

    @Test void businessOnlyRowsUseOriginalRecordAndRequireImportAndGroupEdit() throws Exception {
        var module=PageModule.financeVoucher;
        var records=mock(PageRecords.class);
        var access=mock(FieldAccess.class);
        var workbook=new PageWorkbook(records,access);
        var field=new Field("ext_2","分录说明",Kind.TEXT,null,"rows.lines",true,true,true,false,true);
        var schema=new Schema(3,List.of(new Visible(field,true,true,List.of())),List.of(),null);
        when(records.schema(module)).thenReturn(schema);
        when(access.canView(module.source,"lines")).thenReturn(true);
        var doc=new VoucherEntity();
        doc.setId(5L);
        doc.status="DRAFT";
        var line=new VoucherLine();
        line.setId(21L);
        line.rowExtensions=Map.of("ext_2",List.of("审核前说明"));
        doc.lines=List.of(line);
        var permissions=new UserPermission();
        permissions.setPermissionList(List.of("finance:voucher:query","finance:voucher:export","finance:voucher:update"));
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> permissions);
        try {
            var response=new MockHttpServletResponse();
            workbook.exportRows(module,"lines",doc,3,response);
            var file=new MockMultipartFile("file",response.getContentAsByteArray());
            assertThrows(BusinessException.class,()->workbook.previewRows(module,"lines",doc,3,file));
            permissions.setPermissionList(List.of("finance:voucher:query","finance:voucher:import","finance:voucher:update"));
            assertThrows(BusinessException.class,()->workbook.previewRows(module,"lines",doc,3,file));
            when(access.canEdit(module.source,"lines")).thenReturn(true);
            assertEquals(Map.of("21",line.rowExtensions),workbook.previewRows(module,"lines",doc,3,file));
            verify(records,never()).excel(any(),anyBoolean());
        } finally {
            RequestUtil.setPermissionSource(null);
            RequestUtil.remove();
        }
    }

    @Test @SuppressWarnings("unchecked")
    void webhookDoesNotExposeHiddenGroupsOrFlattenTheirFields() {
        ObjectProvider<SampleService> samples=mock(ObjectProvider.class);
        ObjectProvider<SalesService> sales=mock(ObjectProvider.class);
        var sample=mock(SampleService.class);
        var sale=mock(SalesService.class);
        when(samples.getObject()).thenReturn(sample);
        when(sales.getObject()).thenReturn(sale);
        when(sample.authorized(any(),anyString())).thenReturn(true);
        when(sale.authorized(anyString())).thenReturn(true);
        var payload=new WebhookPayload(new ObjectMapper(),null,null,null,samples,null,null,null,sales,null,null,null);
        var schema=new Schema(3,List.of(),List.of(),null);
        var fields=payload.catalog("sampleQuote",schema);
        assertEquals("ARRAY",fields.get("schemes").type());
        assertTrue(fields.containsKey("schemes.schemePrice"));
        assertTrue(fields.containsKey("crafts.price"));
        assertTrue(fields.containsKey("crafts.quantity"));
        assertTrue(fields.containsKey("crafts.lineAmount"));
        assertTrue(fields.containsKey("lines.lineAmount"));
        assertTrue(fields.containsKey("lines.price"));
        assertFalse(fields.containsKey("schemePrice"));
        assertFalse(fields.containsKey("pictures.photoId"));
        when(sample.authorized(SampleKind.quote,"crafts")).thenReturn(false);
        fields=payload.catalog("sampleQuote",schema);
        assertFalse(fields.containsKey("crafts.lineAmount"));
        assertFalse(fields.containsKey("crafts.quantity"));
        assertTrue(fields.containsKey("lines.quantity"));
        assertFalse(fields.containsKey("operationName"));
        assertFalse(fields.containsKey("crafts.id"));
        assertTrue(fields.containsKey("lines.price"));
        fields=payload.catalog("salesOrder",schema);
        assertTrue(fields.containsKey("costs.costItem"));
        assertFalse(fields.containsKey("costItem"));
        when(sale.authorized("costs")).thenReturn(false);
        assertFalse(payload.catalog("salesOrder",schema).containsKey("costs.costItem"));
    }

    @Test void technicalNotificationRequiresSourceVisibilityAndOmitsPaperFiles() {
        var user=mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            var access=mock(FieldAccess.class);
            when(access.canView(anyString(),anyString())).thenReturn(true);
            var payload=new WebhookPayload(new ObjectMapper(),access,null,null,null,null,null,null,null,null,null,null);
            var schema=new Schema(1,List.of(),List.of(),null);
            var fields=payload.catalog("productItem",schema);
            assertTrue(fields.containsKey("techPaperApprovedFlag"));
            assertTrue(fields.containsKey("techCustomerApprovedFlag"));
            assertTrue(fields.containsKey("techCustomer.name"));
            assertFalse(fields.containsKey("techPaper.paperFile"));
            assertFalse(fields.containsKey("techPattern.paperId"));
            when(access.canView("productItem","measurements")).thenReturn(false);
            when(access.canView("productItem","colors")).thenReturn(false);
            fields=payload.catalog("productItem",schema);
            assertFalse(fields.containsKey("techCustomer"));
            assertFalse(fields.containsKey("techCustoms.styleColor"));
            assertTrue(fields.containsKey("techCustoms.country"));
            var pricing=payload.catalog("materialPricing",schema);
            assertTrue(pricing.containsKey("parts.quantity"));
            assertFalse(pricing.containsKey("quantity"));
            assertTrue(pricing.containsKey("parts.amount"));
            when(access.canView("materialPricingPart","price")).thenReturn(false);
            when(access.canView("partnerFactory","code")).thenReturn(false);
            pricing=payload.catalog("materialPricing",schema);
            assertFalse(pricing.containsKey("parts.amount"));
            assertFalse(pricing.containsKey("parts.factoryId"));
            when(access.canView("materialPricing","price")).thenReturn(false);
            assertFalse(payload.catalog("materialPricing",schema).containsKey("parts"));
        } finally {
            RequestUtil.remove();
        }
    }
}
