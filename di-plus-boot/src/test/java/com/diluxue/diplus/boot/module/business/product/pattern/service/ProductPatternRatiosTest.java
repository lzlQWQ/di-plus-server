package com.diluxue.diplus.boot.module.business.product.pattern.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemSizeEntity;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.dto.ProductPatternRatioDTO;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.entity.ProductPatternEntity;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.entity.ProductPatternRatioEntity;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.boot.module.business.product.pattern.dao.ProductPatternDao;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.dto.ProductPatternRatioImportDTO;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 单版尺码比原键、精度、显式删除和公共导入校验。
 * @author Codex
 * @since 2027/01/01
 */
class ProductPatternRatiosTest {

    /** 款码主键超出浏览器安全整数范围，所有校验均使用原键。 */
    static final long FIRST = 9007199254740997L;
    /** 同名款码用于防止按名称选择。 */
    static final long SECOND = FIRST + 1;

    /** 版号、版次和版本分别保留。 */
    static ProductPatternEntity pattern() {
        // 对照当前读写的真实版单结构。
        var value = new ProductPatternEntity();
        value.setKind("PATTERN");
        value.setId(2L);
        value.setVersion(3);
        value.setItemId(4L);
        value.setPatternCode("002");
        value.setRevision("03");
        value.setApproved(false);
        value.setIeApproved(false);
        return value;
    }

    /** 本款取独立款号，无所属套装。 */
    static ProductItemEntity item() {
        // 前导零不允许被导入数字转换去掉。
        var value = new ProductItemEntity();
        value.setId(4L);
        value.setCode("001");
        value.setVersion(5);
        value.setDisabledFlag(false);
        return value;
    }

    /** 以本款真实行键和当前版本标明身份。 */
    static ProductItemSizeEntity size(long id, String code, boolean disabled) {
        // 两个尺码可以同名，仅编码及原键不同。
        var value = new ProductItemSizeEntity();
        value.setId(id);
        value.setItemId(4L);
        value.setVersion(6);
        value.setCode(code);
        value.setName("同名");
        value.setDeleted(false);
        value.setDisabledFlag(disabled);
        return value;
    }

    /** 已登记的历史名称不随着款号改名。 */
    static ProductPatternRatioEntity stored(boolean deleted) {
        // 逻辑清除后仍保留原版本与原主键。
        var value = new ProductPatternRatioEntity();
        value.setId(11L);
        value.setPatternId(2L);
        value.setItemSizeId(FIRST);
        value.setVersion(7);
        value.setCoefficient(new BigDecimal("1.2500"));
        value.setSizeCode("01");
        value.setSizeName("原名");
        value.setSortOrder(1);
        value.setDeleted(deleted);
        return value;
    }

    /** 普通写入不附动态列。 */
    static ProductPatternRatioDTO.Row line(long key, String amount) {
        return new ProductPatternRatioDTO.Row(key, 6, amount, false, null);
    }

    /** 只以显式清除为删除依据。 */
    static ProductPatternRatioDTO.Row clear(long key) {
        return new ProductPatternRatioDTO.Row(key, 6, null, true, null);
    }

    /** 用两行本款尺码和一个已存值验证新增、编辑、停用与恢复。 */
    static ProductPatternRatios book(boolean deleted, boolean disabled) {
        return new ProductPatternRatios(pattern(), item(), List.of(size(FIRST, "01", disabled), size(SECOND, "02", false)),
                List.of(stored(deleted)));
    }

    /** 原系数只允许按本款原键定位，停用仍可回看历史，不提供空白停用候选。 */
    @Test
    void readsOnlyRealSizesAndFiltersTotal() throws Exception {
        // 动态值回填使用已保存的系数键。
        var design = mock(PageDesignService.class);
        // 末项是停用且没有存值的记录，不可参与编辑。
        var state = new ProductPatternRatios(pattern(), item(),
                List.of(size(FIRST, "01", true), size(SECOND, "02", false), size(12L, "03", true)), List.of(stored(false)));
        // 已存值保留原名称，未填写候选没有行键、版本快照或虚拟零值。
        var result = state.view(design, true);
        assertEquals("1.2500", result.total());
        assertNull(state.view(design, false).total());
        assertEquals(2, result.rows().size());
        assertEquals("原名", result.rows().getFirst().getSizeName());
        assertTrue(result.rows().getFirst().getDisabled());
        assertNull(result.rows().getLast().getId());
        assertNull(result.rows().getLast().getCoefficient());
        // 序列化时长主键需要是文本。
        var tree = new ObjectMapper().valueToTree(result);
        assertTrue(tree.path("itemId").isTextual());
        assertEquals(Long.toString(FIRST), tree.path("rows").get(0).path("itemSizeId").textValue());
        assertTrue(tree.path("rows").get(0).path("id").isTextual());
    }

    /** 不接受外款、错版、重复编码、原行失联及数据错配。 */
    @Test
    void rejectsDetachedAndAmbiguousSources() {
        // 指向另款的版单不可误用当前款码。
        var wrong = pattern();
        wrong.setItemId(14L);
        assertThrows(BusinessException.class, () -> new ProductPatternRatios(wrong, item(), List.of(), List.of()));
        wrong.setKind("BANK");
        wrong.setItemId(4L);
        assertThrows(BusinessException.class, () -> new ProductPatternRatios(wrong, item(), List.of(), List.of()));
        // 资料来自导入输入之外，正常名称不能代替实际归属。
        var foreign = size(FIRST, "01", false);
        foreign.setItemId(20L);
        assertThrows(BusinessException.class, () -> new ProductPatternRatios(pattern(), item(), List.of(foreign), List.of()));
        // 一款同码两行不能猜测业务目标。
        var sizes = List.of(size(FIRST, "01", false), size(SECOND, "01", false));
        assertThrows(BusinessException.class, () -> new ProductPatternRatios(pattern(), item(), sizes, List.of()));
        assertThrows(BusinessException.class, () -> new ProductPatternRatios(pattern(), item(), List.of(), List.of(stored(false))));
        // 已清除的历史项不拦截款号的后续变更。
        assertTrue(new ProductPatternRatios(pattern(), item(), List.of(), List.of(stored(true))).sizes.isEmpty());
    }

    /** 仅接受非负十进制原文，保留零与边界，不截断、不累积误差。 */
    @Test
    void validatesPrecisionAndBatchKeysBeforeWrites() {
        assertEquals(new BigDecimal("0.0000"), ProductPatternRatios.number("0", false));
        assertEquals(new BigDecimal("999999999999.9999"), ProductPatternRatios.number("999999999999.9999", false));
        assertNotNull(ProductPatternRatios.number("999999999999999.9000", true));
        for (String value : List.of("", " ", ".1", "3.", "-1", "2e2", "+0", "1.23456", "1000000000000")) {
            assertNull(ProductPatternRatios.number(value, false));
        }
        // 保持第一行合法，末行任一失败均应使整批在 DML 前终止。
        var state = book(false, false);
        // 两个依赖不应收到任何修改调用。
        var dao = mock(ProductPatternDao.class);
        // 动态列同样不允许先保存一部分。
        var design = mock(PageDesignService.class);
        for (var bad : List.of(line(FIRST, "1"), line(444L, "3"), line(SECOND, "1.12345"),
                new ProductPatternRatioDTO.Row(SECOND, 5, "0", false, null), clear(SECOND))) {
            assertThrows(BusinessException.class, () -> state.apply(dao, design, List.of(line(FIRST, "2"), bad)));
        }
        verifyNoInteractions(dao, design);
    }

    /** 清除和恢复严格共享原系数键，未修改原行不写库。 */
    @Test
    void handlesDisabledClearAndRestorationWithoutSilentReplacement() {
        // 停用行只能显式清除，整行替换或借删除清空动态值均不允许。
        var disabled = book(false, true);
        assertThrows(BusinessException.class, () -> disabled.prepare(List.of(line(FIRST, "0")), () -> 0L));
        assertThrows(BusinessException.class, () -> disabled.prepare(
                List.of(new ProductPatternRatioDTO.Row(FIRST, 6, null, true, Map.of("ext_a", List.of("x")))), () -> 0L));
        // 清除的副本保留原系数。
        var removed = disabled.prepare(List.of(clear(FIRST)), () -> 0L).getFirst();
        assertTrue(removed.value().getDeleted());
        assertFalse(removed.old().getDeleted());
        assertEquals(11L, removed.value().getId());
        // 恢复按新增动态列权限及当前名称，仍用原键和旧行乐观版本。
        var restored = book(true, false).prepare(List.of(line(FIRST, "0")), () -> 0L).getFirst();
        assertTrue(restored.created());
        assertEquals(11L, restored.value().getId());
        assertEquals(7, restored.value().getVersion());
        assertEquals("同名", restored.value().getSizeName());
        assertFalse(restored.value().getDeleted());
        // 新增第二个同名尺码时保留原来行，且采用新键。
        var changes = book(false, false).prepare(List.of(line(SECOND, "0"), line(FIRST, "1.25")), () -> 19L);
        assertEquals(19L, changes.getFirst().value().getId());
        assertEquals(SECOND, changes.getFirst().value().getItemSizeId());
        assertEquals(2, changes.getFirst().value().getSortOrder());
        assertFalse(changes.getLast().changed());
    }

    /** 物理行号与字符串原文始终交由公共组件校验。 */
    private static ExcelImportRowDTO<ProductPatternRatioImportDTO> excel(int index, String code, String amount, String total) {
        // 真实六列内容均保持字符串。
        var data = new ProductPatternRatioImportDTO();
        data.setItemCode("001");
        data.setPatternCode("002");
        data.setRevision("03");
        data.setSizeCode(code);
        data.setCoefficient(amount);
        data.setTotal(total);
        // 允许空白行造成原始行号不连续。
        var row = new ExcelImportRowDTO<ProductPatternRatioImportDTO>();
        row.setRowNumber(index);
        row.setData(data);
        return row;
    }

    /** 通过公共组件真实重验每一行，含重复首项、后来重复项、外版和跨页正确行。 */
    @Test
    void rejectsWholeWorkbookThenImportsCorrectedRowsOnce() {
        // 模拟受保护的业务服务，不写入数据库。
        var service = mock(ProductPatternRatioService.class);
        when(service.importSource(2L, 3, 5)).thenReturn(book(false, false));
        try (var validators = Validation.buildDefaultValidatorFactory()) {
            // 实际导入器复核本轮来源和模板键。
            var importer = new ProductPatternRatioImporter(validators.getValidator(), service).forPattern(2L, 3, 5);
            assertEquals(List.of("itemCode", "patternCode", "revision", "sizeCode", "coefficient", "total"),
                    importer.columns().stream().map(column -> column.getFieldName()).toList());
            // 两个同码行以及错误版次和错误合计。
            var request = new ExcelImportRequestDTO<ProductPatternRatioImportDTO>();
            // 首行的合计故意多万分之一。
            var first = excel(3, "01", "0.1", "0.3001");
            // 后一页保留重复首码和原始行号。
            var last = excel(27, "01", "0.2", "");
            last.getData().setRevision("3");
            request.setRows(List.of(first, last));
            // 合计差一万分之一也必须指出，不能采用历史容差。
            var failed = importer.importRows(request);
            assertEquals(2, failed.getInvalidCount());
            assertEquals(0, failed.getSavedCount());
            assertTrue(failed.getRows().getFirst().getInvalidFields().containsAll(List.of("sizeCode", "total")));
            assertTrue(failed.getRows().getLast().getInvalidFields().containsAll(List.of("sizeCode", "revision")));
            assertEquals(27, failed.getRows().getLast().getRowNumber());
            verify(service, never()).saveImported(anyLong(), anyInt(), anyInt(), anyList());
            // 修正第二行的编码、版次与第一行合计后，整批仅提交一次真实款码键。
            first.getData().setTotal("0.3");
            last.getData().setSizeCode("02");
            last.getData().setRevision("03");
            // 模拟第二个独立请求，禁止依赖上轮有效状态。
            var corrected = new ProductPatternRatioImporter(validators.getValidator(), service).forPattern(2L, 3, 5);
            assertEquals(2, corrected.importRows(request).getSavedCount());
            verify(service, times(2)).importSource(2L, 3, 5);
            verify(service).saveImported(2L, 3, 5, List.of(line(FIRST, "0.1000"), line(SECOND, "0.2000")));
        }
    }

    /** 错款、错版、停用、名称代替编码及非法系数均不得触发保存。 */
    @Test
    void rejectsOtherPatternAndDisabledCodes() {
        // 首码已停用，第二码仍有效。
        var service = mock(ProductPatternRatioService.class);
        when(service.importSource(2L, 3, 5)).thenReturn(book(false, true));
        try (var validators = Validation.buildDefaultValidatorFactory()) {
            // 前端仅能修改最近一轮校验失败的列。
            var importer = new ProductPatternRatioImporter(validators.getValidator(), service).forPattern(2L, 3, 5);
            // 同一次检查中标出所有错误，不重复写有效末行。
            var request = new ExcelImportRequestDTO<ProductPatternRatioImportDTO>();
            // 首行同时包含停用码、错误款号和版号。
            var wrong = excel(3, "01", "0", null);
            wrong.getData().setItemCode("1");
            wrong.getData().setPatternCode("2");
            request.setRows(List.of(wrong, excel(8, "同名", "-1", null), excel(99, "02", "0", null)));
            // 始终返回包括正确行在内的原始输入。
            var result = importer.importRows(request);
            assertEquals(2, result.getInvalidCount());
            assertEquals(1, result.getValidCount());
            assertEquals(3, result.getRows().size());
            assertTrue(result.getRows().getFirst().getInvalidFields().containsAll(List.of("itemCode", "patternCode", "sizeCode")));
            assertTrue(result.getRows().get(1).getInvalidFields().containsAll(List.of("sizeCode", "coefficient")));
            verify(service, never()).saveImported(anyLong(), anyInt(), anyInt(), anyList());
        }
    }
}
