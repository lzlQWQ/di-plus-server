package com.diluxue.diplus.boot.module.business.basic;

import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.basic.currency.service.BasicCurrencyService;
import com.diluxue.diplus.boot.module.business.basic.freight.domain.dto.BasicFreightAddDTO;
import com.diluxue.diplus.boot.module.business.basic.freight.domain.dto.BasicFreightUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.freight.domain.vo.BasicFreightExcelVO;
import com.diluxue.diplus.boot.module.business.basic.freight.domain.vo.BasicFreightVO;
import com.diluxue.diplus.boot.module.business.basic.trade.constant.BasicTradeKindEnum;
import com.diluxue.diplus.boot.module.business.basic.trade.domain.dto.BasicTradeAddDTO;
import com.diluxue.diplus.boot.module.business.basic.trade.domain.dto.BasicTradeUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.trade.domain.vo.BasicTradeExcelVO;
import com.diluxue.diplus.boot.module.business.basic.trade.domain.vo.BasicTradeVO;
import com.diluxue.diplus.boot.module.business.basic.deliveryaddress.domain.dto.BasicDeliveryAddressAddDTO;
import com.diluxue.diplus.boot.module.business.basic.deliveryaddress.domain.dto.BasicDeliveryAddressUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.deliveryaddress.domain.vo.BasicDeliveryAddressVO;
import com.diluxue.diplus.boot.module.business.basic.deliveryaddress.domain.vo.BasicDeliveryAddressExcelVO;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import java.io.IOException;
import java.util.Map;
import java.util.List;
import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import com.diluxue.diplus.boot.module.business.basic.freight.service.impl.BasicFreightServiceImpl;
import com.diluxue.diplus.boot.module.business.basic.trade.service.impl.BasicTradeServiceImpl;
import com.diluxue.diplus.boot.module.system.design.PageDesignDao.Choice;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageDesignService.Appearance;
import com.diluxue.diplus.boot.module.system.design.PageDesignService.Field;
import com.diluxue.diplus.boot.module.system.design.PageDesignService.Kind;
import com.diluxue.diplus.boot.module.system.design.PageDesignService.Schema;
import com.diluxue.diplus.boot.module.system.design.PageDesignService.Visible;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import org.springframework.test.util.ReflectionTestUtils;

import static org.mockito.Mockito.*;
import jakarta.validation.Validation;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** 运价及费用目录在独立权限目录下的字段边界和校验测试。 */
class FreightTradeTest {
    @Test
    void creationAndApprovalAreIsolated() {
        var access = new FieldAccess(BasicFreightVO.class, BasicFreightVO.Creation.class, BasicFreightExcelVO.class,
                BasicFreightAddDTO.class, BasicFreightUpdateDTO.class, BasicTradeVO.class, BasicTradeVO.Creation.class,
                BasicTradeExcelVO.class, BasicTradeAddDTO.class, BasicTradeUpdateDTO.class);
        assertTrue(access.definition("basicFreightCreate", "price").editable());
        assertTrue(access.definition("basicFreight", "price").editable());
        assertTrue(access.definition("basicFreightCreate", "currencyId").editable());
        assertTrue(access.definition("basicFreight", "currencyId").editable());
        assertNull(access.definition("basicFreightCreate", "approvedFlag"));
        assertFalse(access.definition("basicFreight", "approvedFlag").editable());
        assertFalse(access.definition("basicTrade", "createTime").editable());
        assertTrue(access.definition("basicTradeCreate", "transportId").editable());
        assertNull(access.definition("basicTrade", "id"));
    }

    /** 执行流程：核对历史报价 -> 验证实际单据币种 -> 拦截跨币种及撤权试算。 */
    @Test
    void checksQuoteCurrencyBeforeUsingItAsExpense() {
        // 分开模拟报价字段授权和币种档案授权。
        var fields = mock(FieldAccess.class);
        var currencies = mock(BasicCurrencyService.class);
        var service = new BasicFreightServiceImpl(null, null, fields, null, currencies);
        // 无币种的旧报价在原入口仍可试算。
        ReflectionTestUtils.invokeMethod(service, "verifyCurrency", null, null);
        verifyNoInteractions(currencies);
        // 缺少报价币种查看权时不能通过试算探测其档案。
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "verifyCurrency", 4L, 4L));
        verifyNoInteractions(currencies);
        // 有权时核实单据传入币种的当期有效性，不允许用另一个币种的金额。
        when(fields.canView("basicFreight", "currencyId")).thenReturn(true);
        ReflectionTestUtils.invokeMethod(service, "verifyCurrency", null, 4L);
        ReflectionTestUtils.invokeMethod(service, "verifyCurrency", 4L, 4L);
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "verifyCurrency", 5L, 4L));
        verify(currencies, times(3)).verifyReference(4L);
        // 纯报价试算也拒绝失效档案。
        doThrow(mock(BusinessException.class)).when(currencies).verifyReference(5L);
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "verifyCurrency", 5L, null));
    }

    @Test
    void tradeKindsSeparatePortsOwnersAndCostTrees() {
        assertTrue(BasicTradeKindEnum.PORT_FEE.accepts("港口"));
        assertFalse(BasicTradeKindEnum.PORT_FEE.accepts(null));
        assertFalse(BasicTradeKindEnum.OWNER.accepts("船东"));
        assertFalse(BasicTradeKindEnum.INBOUND.accepts("出口费用"));
        assertTrue(BasicTradeKindEnum.INBOUND.accepts("进口费用"));
        assertTrue(BasicTradeKindEnum.OUTBOUND.accepts(null));
        assertNull(BasicTradeKindEnum.parse("自定义"));
    }

    @Test
    void datesQuantitiesAndAmountsKeepEndpoints() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var row = new BasicFreightAddDTO();
            row.setName("单箱");
            row.setSupplierId(1L);
            row.setTransportId(2L);
            row.setDepart("甲");
            row.setDestination("乙");
            row.setUnit("箱");
            row.setBeginDate(LocalDate.of(2026, 1, 1));
            row.setEndDate(row.getBeginDate());
            row.setMinQty(1);
            row.setMaxQty(1);
            row.setPrice(new BigDecimal("9.1234"));
            row.setArrivalDays(0);
            var validator = factory.getValidator();
            assertTrue(validator.validate(row).isEmpty());
            row.setMinQty(0);
            row.setPrice(new BigDecimal("9.12345"));
            row.setArrivalDays(-1);
            assertEquals(3, validator.validate(row).size());
        }
    }

    @Test
    void addressDefaultIsSeparateFromCreateAndOrdinaryEdit() throws NoSuchFieldException {
        var fields = new FieldAccess(BasicDeliveryAddressVO.class, BasicDeliveryAddressVO.Creation.class,
                BasicDeliveryAddressAddDTO.class, BasicDeliveryAddressUpdateDTO.class, BasicDeliveryAddressExcelVO.class);
        assertTrue(fields.definition("basicDeliveryAddress", "defaultFlag").editable());
        assertNull(fields.definition("basicDeliveryAddressCreate", "defaultFlag"));
        assertThrows(NoSuchFieldException.class, () -> BasicDeliveryAddressUpdateDTO.class.getDeclaredField("defaultFlag"));
        assertNotNull(BasicDeliveryAddressExcelVO.class.getDeclaredField("defaultFlag"));
    }

    @Test
    void mapperUsesClosedIntervalsAndPreservesHistoricVersions() throws IOException {
        var configuration = new Configuration();
        for (String name : new String[]{"BasicFreightDao", "BasicTradeDao", "BasicTransportDao"}) {
            String path = "mapper/business/basic/" + name + ".xml";
            try (var input = getClass().getClassLoader().getResourceAsStream(path)) {
                assertNotNull(input);
                new XMLMapperBuilder(input, configuration, path, configuration.getSqlFragments()).parse();
            }
        }
        String base = "com.diluxue.diplus.boot.module.business.basic.";
        String overlap = configuration.getMappedStatement(base + "freight.dao.BasicFreightDao.overlaps")
                .getBoundSql(Map.of()).getSql();
        assertTrue(overlap.contains("min_qty <=") && overlap.contains("max_qty >="));
        assertTrue(overlap.contains("begin_date <=") && overlap.contains("end_date >="));
        assertTrue(overlap.contains("disabled_flag=0") && overlap.contains("approved_flag=1"));
        String snapshot = configuration.getMappedStatement(base + "freight.dao.BasicFreightDao.freeze")
                .getBoundSql(Map.of("id", 1L)).getSql();
        assertTrue(snapshot.contains("INSERT INTO basic_freight_history") && snapshot.contains("approved_flag=1"));
        assertEquals(2, snapshot.split("currency_id", -1).length - 1);
        String reference = configuration.getMappedStatement(base + "trade.dao.BasicTradeDao.referenced")
                .getBoundSql(Map.of("id", 2L)).getSql();
        assertTrue(reference.contains("f.deleted=0") && reference.contains("f.status <> '已作废'"));
    }

    @Test
    void bothExportsRespectVisibleColumnsAndBusinessOrder() {
        var design = mock(PageDesignService.class);
        var layout = new Appearance(List.of(), List.of("hidden"), List.of(), List.of(), List.of(), List.of(),
                Map.of(), Map.of(), Map.of());
        var schema = new Schema(3, List.of(
                new Visible(new Field("note", "备注", Kind.TEXT, null, null, true, true, true, false, false), false, false, List.of()),
                new Visible(new Field("staff", "负责人", Kind.USER, null, null, true, true, true, false, false),
                        false, false, List.of(new Choice("201", "甲", "A"))),
                new Visible(new Field("hidden", "隐藏", Kind.TEXT, null, null, true, true, true, false, false), false, false, List.of()),
                new Visible(new Field("detail", "明细", Kind.TEXT, null, "rows.lines", true, true, true, false, false), false, false, List.of()),
                new Visible(new Field("inactive", "停用", Kind.TEXT, null, null, true, true, false, false, false), false, false, List.of()),
                new Visible(new Field("form", "仅表单", Kind.TEXT, null, null, true, false, true, false, false), false, false, List.of())),
                List.of(), layout);
        var ids = List.of(28L, 4L, 11L);
        for (String resource : List.of("basicFreight", "basicTrade")) {
            Object service = resource.equals("basicFreight") ? new BasicFreightServiceImpl(design, null, null, null, null)
                    : new BasicTradeServiceImpl(design, null, null);
            when(design.schema(resource)).thenReturn(schema);
            doAnswer(call -> {
                List<PageRecords.Entry> entries = call.getArgument(1);
                assertEquals(ids, entries.stream().map(PageRecords.Entry::getId).toList());
                entries.get(0).setExtensions(Map.of("note", List.of("#首行"), "staff", List.of("201"), "secret", List.of("无权")));
                entries.get(2).setExtensions(Map.of("note", List.of("末行"), "staff", List.of("202")));
                return null;
            }).when(design).fill(eq(resource), anyList());
            List<DynamicColumn> columns = ReflectionTestUtils.invokeMethod(service, "dynamicColumns", ids);
            assertNotNull(columns);
            assertEquals(List.of("备注 [note]", "负责人 [staff]"), columns.stream().map(DynamicColumn::title).toList());
            assertEquals(List.of("#首行", "", "末行"), columns.getFirst().values());
            assertEquals(List.of("甲", "", "不可见"), columns.getLast().values());
            when(design.schema(resource)).thenReturn(new Schema(4, List.of(), List.of(), null));
            assertEquals(List.of(), ReflectionTestUtils.invokeMethod(service, "dynamicColumns", ids));
            verify(design, times(1)).fill(eq(resource), anyList());
        }
    }
}
