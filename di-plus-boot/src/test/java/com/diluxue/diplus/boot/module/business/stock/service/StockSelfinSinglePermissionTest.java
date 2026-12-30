package com.diluxue.diplus.boot.module.business.stock.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.boot.module.business.stock.dao.StockLineDao;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockLine;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockVO;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.context.request.RequestContextHolder;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.diluxue.diplus.boot.module.business.stock.service.StockKind.selfin;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 无需数据库。固定一行有规格且附图的入库单，逐项收窄实际投影权限。 */
class StockSelfinSinglePermissionTest {
    private static final String PREVIEW = "/demo-inert/receipt-preview.png";

    private static Map<String, Object> read(StockService service, StockDocument doc, boolean detail) {
        List<StockVO> data = ReflectionTestUtils.invokeMethod(service, "project", selfin, List.of(doc), detail, false);
        assertNotNull(data);
        assertEquals(1, data.size());
        return data.getFirst().fields();
    }

    private static Map<?, ?> line(Map<String, Object> data) {
        var rows = assertInstanceOf(List.class, data.get("lines"));
        assertEquals(1, rows.size());
        return assertInstanceOf(Map.class, rows.getFirst());
    }

    private static void hidden(Map<String, Object> data) {
        assertEquals("RK-DEMO", data.get("number"));
        assertEquals(List.of(), data.get("lines"));
        assertFalse(data.containsKey("totalQuantity"));
        assertFalse(data.containsKey("totalAmount"));
        for (String secret : List.of("DEMO-BATCH", "DEMO-SKU", "DEMO-PROGRESS", "DEMO-STYLE")) {
            assertFalse(data.toString().contains(secret));
        }
    }

    @Test
    void oneRevokedSourceRemovesRowsAndTotalsButNotIndependentImage() {
        var fields = mock(FieldAccess.class);
        var off = new HashSet<String>();
        when(fields.canView(anyString(), anyString())).thenAnswer(call ->
                !off.contains(call.getArgument(0, String.class) + "." + call.getArgument(1, String.class)));
        var refs = spy(new StockReferences(fields, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null, null, null));
        // 保留实际来源功能与字段判定。只替换下游的档案、报工和规格持久层返回值。
        var skus = spy(new StockSkuCatalog(null, fields, null, null));
        ReflectionTestUtils.setField(refs, "skus", skus);
        doReturn(Map.of(17L, new StockSkuCatalog.Entry(17L, 11L, null, "DEMO-SKU", null, "红", "M")))
                .when(skus).labels(Set.of(17L));
        doAnswer(c -> refs.visible(selfin, "styleId") ? "DEMO-STYLE" : null)
                .when(refs).label(selfin, "styleId", 11L);
        doAnswer(c -> refs.visible(selfin, "progressId") ? "DEMO-PROGRESS" : null)
                .when(refs).label(selfin, "progressId", 12L);
        var mapper = mock(StockLineDao.class);
        var service = new StockService(null, mapper, fields, mock(PageDesignService.class),
                null, null, null, refs, null, null, null, null);
        var file = new FileVO();
        file.setFolderType(1);
        file.setFileType("png");
        file.setFileUrl(PREVIEW);
        var files = mock(FileService.class);
        when(files.getFileListByIds(List.of(18L))).thenReturn(List.of(file));
        ReflectionTestUtils.setField(service, "receipts", new ReceiptService(null, files, null, null, null));

        var doc = new StockDocument();
        doc.id = 8L;
        doc.number = "RK-DEMO";
        doc.receiptImage = 18L;
        doc.totalQuantity = new BigDecimal("8");
        var stored = new StockLine();
        stored.id = 9L;
        stored.documentId = doc.id;
        stored.progressId = 12L;
        stored.styleId = 11L;
        stored.skuId = 17L;
        stored.batch = "DEMO-BATCH";
        stored.quantity = new BigDecimal("8");
        stored.unit = "件";
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "selfin-access"), StockLine.class);
        when(mapper.selectList(any())).thenReturn(List.of(stored));

        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(false);
        var allowed = new HashSet<>(Set.of("stock:selfin:query", "supply:progress:query", "supply:schedule:query",
                "order:productionorder:query", "product:item:query", "product:barcode:query"));
        var policy = new UserPermission();
        var previous = RequestContextHolder.getRequestAttributes();
        RequestContextHolder.resetRequestAttributes();
        try (var auth = mockStatic(RequestUtil.class); var menu = mockStatic(StpAdminUtil.class)) {
            auth.when(RequestUtil::getRequestUser).thenReturn(user);
            auth.when(RequestUtil::getUserPermission).thenAnswer(invocation -> {
                policy.setPermissionList(List.copyOf(allowed));
                return policy;
            });
            menu.when(() -> StpAdminUtil.hasPermission("product:item:query"))
                    .thenAnswer(invocation -> allowed.contains("product:item:query"));
            menu.when(() -> StpAdminUtil.hasPermission("product:barcode:query"))
                    .thenAnswer(invocation -> allowed.contains("product:barcode:query"));

            var granted = read(service, doc, true);
            assertEquals("8", granted.get("totalQuantity"));
            assertEquals("8", line(granted).get("quantity"));
            assertEquals("17", line(granted).get("skuId"));
            assertEquals("DEMO-SKU · 红 · M", line(granted).get("skuName"));
            assertEquals("18", granted.get("receiptImage"));
            assertEquals(PREVIEW, granted.get("receiptPreview"));
            verify(files).getFileListByIds(List.of(18L));
            clearInvocations(files);
            var list = read(service, doc, false);
            assertEquals("8", list.get("totalQuantity"));
            assertFalse(list.containsKey("receiptPreview"));
            verifyNoInteractions(files);

            for (var denied : List.of("product:barcode:query", "supply:progress:query",
                    "supply:schedule:query", "order:productionorder:query", "product:item:query")) {
                assertTrue(allowed.remove(denied));
                clearInvocations(skus);
                var limited = read(service, doc, true);
                hidden(limited);
                assertEquals(PREVIEW, limited.get("receiptPreview"));
                assertFalse(read(service, doc, false).containsKey("totalQuantity"));
                if ("product:barcode:query".equals(denied)) verify(skus, never()).labels(any());
                assertTrue(allowed.add(denied));
                assertEquals("17", line(read(service, doc, true)).get("skuId"));
            }
            for (var key : List.of("stockSelfin.progressId", "supplyProgress.rejected", "stockSelfin.skuId",
                    "productBarcode.itemColorId", "productBarcode.itemSizeId", "productItem.skus")) {
                off.add(key);
                hidden(read(service, doc, true));
                assertFalse(read(service, doc, false).containsKey("totalQuantity"));
                off.clear();
                assertEquals("8", read(service, doc, true).get("totalQuantity"));
            }

            off.add("stockSelfin.quantity");
            var noQuantity = read(service, doc, true);
            assertEquals("DEMO-BATCH", line(noQuantity).get("batch"));
            assertFalse(line(noQuantity).containsKey("quantity"));
            assertFalse(noQuantity.containsKey("totalQuantity"));
            off.clear();
            clearInvocations(files);
            off.add("stockSelfin.receiptImage");
            for (boolean detail : List.of(false, true)) {
                var disabled = read(service, doc, detail);
                assertFalse(disabled.containsKey("receiptImage"));
                assertFalse(disabled.containsKey("receiptPreview"));
                assertEquals("8", disabled.get("totalQuantity"));
            }
            verifyNoInteractions(files);
            off.clear();
            assertEquals(PREVIEW, read(service, doc, true).get("receiptPreview"));
            verify(files).getFileListByIds(List.of(18L));
            file.setFileType("pdf");
            assertFalse(read(service, doc, true).containsKey("receiptPreview"));
        } finally {
            RequestContextHolder.setRequestAttributes(previous);
        }
    }
}
