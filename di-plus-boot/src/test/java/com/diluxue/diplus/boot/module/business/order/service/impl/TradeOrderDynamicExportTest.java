package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.boot.module.business.order.domain.vo.OrderLineVO;
import com.diluxue.diplus.boot.module.business.order.domain.vo.TradeOrderExcelVO;
import com.diluxue.diplus.boot.module.business.order.domain.vo.TradeOrderVO;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.system.design.PageDesignDao;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageNotifications;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

/**
 * 通过真实页面设计读取和工作表组装验证五个入口的动态列与固定列对齐。
 * @author DiPlus
 * @since 2026/12/29
 */
class TradeOrderDynamicExportTest {
    /** 模拟发布后的公司布局，包含未上表、隐藏、停用、撤权、跨分组与同名列。 */
    private static final String LAYOUT = """
            {"fields":[
             {"code":"ext_1","name":"测试","anchor":"record","kind":"NUMBER","active":true,"inList":true},
             {"code":"ext_2","name":"订单跟进组","anchor":"record","kind":"TEXT","active":true,"inList":true},
             {"code":"ext_3","name":"数量","anchor":"rows.lines","kind":"TEXT","active":true},
             {"code":"ext_4","name":"配码备注","anchor":"rows.poRows","kind":"TEXT","active":true},
             {"code":"ext_5","name":"已隐藏","anchor":"record","kind":"TEXT","active":true,"inList":true},
             {"code":"ext_6","name":"未上表","anchor":"record","kind":"TEXT","active":true},
             {"code":"ext_7","name":"已停用","anchor":"rows.lines","kind":"TEXT","active":false},
             {"code":"ext_8","name":"已撤权","anchor":"rows.lines","kind":"TEXT","active":true},
             {"code":"ext_9","name":"其他分组","anchor":"rows.expenses","kind":"TEXT","active":true}
             ],"actions":[],"appearance":{"order":["ext_2","ext_1"],"hidden":["ext_5"],"formHidden":[],"buttons":[]}}
            """;

    /** 检查父子双键、空明细、页签隔离、原始文本、零值和撤销明细组查看权。 */
    @ParameterizedTest
    @EnumSource(OrderKind.class)
    void exportsOnlyAuthorizedColumnsInDocumentAndLineOrder(OrderKind kind) throws IOException {
        // 仅模拟存储和请求边界，使用真实的字段裁剪与批量回填。
        var dao = mock(PageDesignDao.class);
        var fields = mock(FieldAccess.class);
        var service = mock(TradeOrderServiceImpl.class, CALLS_REAL_METHODS);
        ReflectionTestUtils.setField(service, "fields", fields);
        ReflectionTestUtils.setField(service, "pageFields", new PageDesignService(dao, fields,
                mock(SnowflakeIdGenerator.class), mock(PageNotifications.class)));
        // 只授权当前入口的测试列，动态列撤权后不允许退回其他单据类型。
        var resource = kind.resource;
        when(dao.pages()).thenReturn(List.of(new PageDesignDao.Page(resource, 1, LAYOUT)));
        when(fields.canView(eq(resource), anyString())).thenReturn(true);
        when(fields.canView(resource, "ext_8")).thenReturn(false);
        // 固定列沿用订单模型的授权别名。
        when(fields.canView("fabricPurchase", "lines")).thenReturn(true);
        // 同一明细键跨两张单据，各单的动态值不可串行。
        var first = document(1L, 12L, 11L);
        var second = document(2L, 11L);
        var empty = document(3L);
        var documents = List.of(first, second, empty);
        // 填入未上表和公司隐藏的值，验证工作表不会透出其标题或原值。
        when(dao.cells(eq(resource), eq(List.of(1L, 2L, 3L)), any())).thenReturn(List.of(
                new PageDesignDao.Cell(1L, "ext_1", "0"), new PageDesignDao.Cell(1L, "ext_2", "#原文"),
                new PageDesignDao.Cell(1L, "ext_5", "隐藏"), new PageDesignDao.Cell(2L, "ext_6", "未上表")));
        // DAO 的顺序与导出顺序不同，不能按下标回填。
        when(dao.snapshotCells(eq(resource), eq(Set.of(1L, 2L)), any())).thenReturn(List.of(
                new PageDesignDao.SnapshotCell(1L, 11L, "ext_3", 1, "甲"),
                new PageDesignDao.SnapshotCell(1L, 12L, "ext_4", 1, "蓝色"),
                new PageDesignDao.SnapshotCell(2L, 11L, "ext_3", 1, "乙")));
        // 复核当前入口查询权，无其他模块授权。
        var rights = mock(UserPermission.class);
        when(rights.getPermissionList()).thenReturn(List.of("order:" + resource.toLowerCase(Locale.ROOT) + ":query"));
        try (var request = mockStatic(RequestUtil.class)) {
            request.when(RequestUtil::getUserPermission).thenReturn(rights);
            // 通过当前业务上下文读取公司设计，单头随所属明细重复。
            var sheet = kind.withTarget(() -> service.exportSheet(documents));
            assertEquals(4, sheet.rows().size());
            assertEquals(List.of("#原文", "#原文", "", ""), sheet.columns().get(0).values());
            assertEquals(List.of("0", "0", "", ""), sheet.columns().get(1).values());
            assertEquals(List.of("", "甲", "乙", ""), sheet.columns().get(2).values());
            // 同名固定列仍保留原名，配码列仅生产订单可用。
            var names = sheet.columns().stream().map(DynamicColumn::title).toList();
            if (kind == OrderKind.PRODUCTION_ORDER) {
                assertEquals(List.of("订单跟进组", "测试", "数量 [ext_3]", "配码备注"), names);
                assertEquals(List.of("蓝色", "", "", ""), sheet.columns().get(3).values());
            } else {
                assertEquals(List.of("订单跟进组", "测试", "数量 [ext_3]"), names);
            }
            // 即使对象已加载明细，组权限撤销后也不能从导出推断明细数量。
            when(fields.canView(resource, "lines")).thenReturn(false);
            when(fields.canView("fabricPurchase", "lines")).thenReturn(false);
            var restricted = kind.withTarget(() -> service.exportSheet(documents));
            assertEquals(3, restricted.rows().size());
            assertEquals(List.of("订单跟进组", "测试"), restricted.columns().stream().map(DynamicColumn::title).toList());
            // 两次导出只允许第一次批量读取明细。
            verify(dao, times(1)).snapshotCells(eq(resource), eq(Set.of(1L, 2L)), any());
            // 用实际导出工具执行受控模型裁剪，除授权单号外，不应出现其他固定列。
            when(rights.getFieldPermissions()).thenReturn(List.of(
                    new UserPermission.FieldGrant("fabricPurchase", "orderNo", true, false)));
            var access = new FieldAccess(TradeOrderVO.class, OrderLineVO.class, TradeOrderExcelVO.class);
            try (var ignored = access.activate()) {
                // 使用每个入口的原固定列顺序和受限状态对应的动态列。
                var response = new MockHttpServletResponse();
                ExcelUtil.exportExcelWithDynamicColumns(response, kind.title + ".xlsx", TradeOrderExcelVO.class,
                        restricted.rows(), kind.withTarget(TradeOrderExcelVO::columnKeys), restricted.columns());
                // 再次打开实际 XLSX，确认授权固定列与中文动态列相邻，单头零值和原文未变。
                try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(response.getContentAsByteArray()))) {
                    var table = workbook.getSheetAt(0);
                    assertEquals(3, table.getLastRowNum());
                    assertEquals(3, table.getRow(0).getLastCellNum());
                    assertEquals("单据编号", table.getRow(0).getCell(0).getStringCellValue());
                    assertEquals("订单跟进组", table.getRow(0).getCell(1).getStringCellValue());
                    assertEquals("测试", table.getRow(0).getCell(2).getStringCellValue());
                    assertEquals("DOC-1", table.getRow(1).getCell(0).getStringCellValue());
                    assertEquals("#原文", table.getRow(1).getCell(1).getStringCellValue());
                    assertEquals("0", table.getRow(1).getCell(2).getStringCellValue());
                }
            }
        }
    }

    /** 使用传入顺序构造真实归属的测试单据和明细。 */
    private static TradeOrderVO document(Long id, Long... lines) {
        // 主键仅用于关联，单号独立赋值。
        var order = new TradeOrderVO();
        order.setId(id);
        order.setOrderNo("DOC-" + id);
        // 保留非升序的展示位置用于检查错位。
        order.setLines(java.util.Arrays.stream(lines).map(key -> {
            // 每张单据独立创建行对象。
            var line = new OrderLineVO();
            line.setId(key);
            return line;
        }).toList());
        return order;
    }
}
