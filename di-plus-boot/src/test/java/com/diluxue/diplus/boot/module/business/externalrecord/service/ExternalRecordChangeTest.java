package com.diluxue.diplus.boot.module.business.externalrecord.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.dto.ExternalRecordActionDTO;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.dto.ExternalRecordAddDTO;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.dto.ExternalRecordEditDTO;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.dto.ExternalRecordLinePatchDTO;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.dto.ExternalRecordUpdateDTO;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.dto.query.ExternalRecordQueryDTO;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.model.ExternalRecordLine;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.vo.ExternalRecordCreation;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.vo.ExternalRecordLineVO;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.vo.ExternalRecordVO;
import com.diluxue.diplus.boot.module.business.externalrecord.service.ExternalRecordChange.Action;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

/**
 * 外部已办记录状态、版本、字段权限注册和明细协议回归验证。
 *
 * @author lzl
 * @since 2026/12/30
 */
class ExternalRecordChangeTest {

    /** 固定时间避免本地时区和日期漂移影响比较。 */
    private static final LocalDateTime DATE = LocalDateTime.of(2026, 1, 2, 3, 4, 5);

    /** 校验表头和状态动作中的必填、长度、版本及格式提示均包含业务字段名。 */
    @Test
    void validationReportsChineseFieldNames() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            var input = new ExternalRecordAddDTO();
            input.setExternalId("");
            var missing = validator.validate(input).stream().map(ConstraintViolation::getMessage).toList();
            assertTrue(missing.containsAll(List.of("外部记录键不能为空", "来源标题不能为空", "来源单号不能为空",
                    "请填写来源版本，版本号必须是正整数", "办结时间不能为空")));
            assertEquals(5, missing.size());
            var correction = new ExternalRecordEditDTO();
            correction.setSourceVersion(0L);
            correction.setExternalId("OA 1");
            correction.setTitle("长".repeat(121));
            correction.setDocNo("不合法\n单号");
            correction.setCompletedAt(LocalDateTime.now().plusDays(2));
            var messages = validator.validate(correction).stream().map(ConstraintViolation::getMessage).toList();
            assertTrue(messages.containsAll(List.of("外部记录键不能含空格或不可见字符", "来源版本必须是正整数",
                    "来源标题最多 120 个字符", "来源单号不能含换行或控制字符", "办结时间不能晚于当前时间")));
            assertTrue(validator.validate(new ExternalRecordActionDTO()).stream()
                    .anyMatch(error -> error.getMessage().equals("撤销或恢复原因不能为空")));
            assertTrue(validator.validateValue(ExternalRecordQueryDTO.class, "keyword", "长".repeat(121)).stream()
                    .anyMatch(error -> error.getMessage().equals("查询关键词最多 120 个字符")));
        }
    }

    /** 明细格式错误应告知用户如何修正，禁止把约束名或正则表达式直接显示在页面上。 */
    @Test
    void validationDescribesNestedLineErrors() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            var input = new ExternalRecordAddDTO();
            var invalid = line("错误 行");
            invalid.setUnit("");
            invalid.setQuantity("1.0000001");
            invalid.setItemCode("长".repeat(101));
            input.setLines(Arrays.asList(invalid, null));
            var messages = validator.validate(input).stream().map(ConstraintViolation::getMessage).toList();
            assertTrue(messages.containsAll(List.of("来源明细中不能有空行", "来源行号不能含空格或不可见字符",
                    "来源单位不能为空", "项目编码或款号最多 100 个字符",
                    "来源数量须为非负数，整数部分最多 12 位，小数部分最多 6 位")));
            var edit = new ExternalRecordEditDTO();
            edit.setLines(Collections.nCopies(101, line("1")));
            assertTrue(validator.validate(edit).stream()
                    .anyMatch(error -> error.getMessage().equals("来源明细最多 100 行")));
        }
    }

    /** 模块标识必须唯一，未登记页面设计的业务也必须逐个复合授权。 */
    @Test
    void registryPreservesNativePermissionsAndIncludesStandaloneRecords() {
        Map<String, ExternalRecordModule> modules = ExternalRecordModule.values().stream()
                .collect(Collectors.toMap(ExternalRecordModule::name, Function.identity()));
        for (var page : PageModule.values()) {
            var module = modules.get(page.name());
            assertTrue(module.queryPermissions().contains(page.queryPermission()));
            assertEquals(page.scope(), module.scope());
        }
        assertTrue(modules.keySet().containsAll(List.of("partnerBank", "partnerFactoryType", "productCustomerPrice",
                "attendanceSummary", "srmEvidence", "srmIncident", "srmSelection", "stockConsume",
                "stockDeliveryMonth", "stockMovement", "stockTool", "partnerFactoryAccount", "partnerSupplierAccount")));
        assertEquals(List.of("product:item:query", "product:price:query", "customer:archive:query",
                "product:customerPrice:query"), modules.get("productCustomerPrice").queryPermissions());
        assertTrue(modules.get("stockTransfer").queryPermissions().contains("basic:warehouse:query"));
        assertTrue(modules.get("mpsOrder").queryPermissions().contains("order:productionorder:query"));
        assertEquals(List.of("srm:selection:query"), modules.get("srmSelection").queryPermissions());
    }

    /** 收款账户只登记固定文案的短编号回执，不接收数字账号、明细、关联号和任意原因。 */
    @Test
    void receiptsAllowOnlyFixedContent() {
        var receipts = ExternalRecordModule.values().stream().filter(ExternalRecordModule::accountReceipt).toList();
        assertEquals(2, receipts.size());
        for (var module : receipts) {
            new ExternalRecordChange(Action.ADD, "OA-1", 1L, "DOC-1", module.title(), DATE, "", List.of(), null)
                    .validateReceipt(module);
            state(Action.WITHDRAW, 2L, "来源撤销").validateReceipt(module);
            state(Action.RESTORE, 3L, "来源恢复").validateReceipt(module);
            assertThrows(BusinessException.class, () -> new ExternalRecordChange(Action.ADD, "OA-1234-56789",
                    1L, "DOC-1", module.title(), DATE, "", List.of(), null).validateReceipt(module));
            assertThrows(BusinessException.class, () -> new ExternalRecordChange(Action.ADD, "OA-1",
                    1L, "DOC-1", module.title(), DATE, "REF", List.of(), null).validateReceipt(module));
            assertThrows(BusinessException.class, () -> new ExternalRecordChange(Action.ADD, "OA-1",
                    1L, "DOC-1", module.title(), DATE, "", List.of(line("1")), null).validateReceipt(module));
            assertThrows(BusinessException.class, () -> state(Action.WITHDRAW, 2L, "其他").validateReceipt(module));
        }
    }

    /** 验证同一动作和版本完全一致才算重放，首次接收时明细也必须相同。 */
    @Test
    void sameVersionRequiresSameActionAndContents() {
        var line = line("1");
        var received = document(Action.ADD, 1L, List.of(line));
        var row = received.values();
        assertTrue(received.replay(row));
        assertThrows(BusinessException.class, () -> document(Action.ADD, 1L, List.of()).replay(row));
        assertThrows(BusinessException.class, () -> document(Action.EDIT, 1L, List.of(line)).replay(row));
        assertThrows(BusinessException.class, () -> document(Action.ADD, 2L, List.of(line)).replay(row));
        assertFalse(document(Action.EDIT, 2L, List.of(line)).replay(row));
        // 同一编号的行内容也应被比较。
        var changed = line("1");
        changed.setQuantity("2");
        assertThrows(BusinessException.class, () -> document(Action.ADD, 1L, List.of(changed)).replay(row));
    }

    /** 验证撤回和恢复互为前置，旧版不能覆盖新状态或悄悄更正已撤回内容。 */
    @Test
    void withdrawalRequiresExplicitRestore() {
        var active = document(Action.EDIT, 2L, List.of()).values();
        var withdraw = state(Action.WITHDRAW, 3L, "来源撤回");
        assertFalse(withdraw.replay(active));
        assertThrows(BusinessException.class, () -> state(Action.RESTORE, 3L, "来源恢复").replay(active));
        var withdrawn = withdraw.values();
        assertTrue(withdraw.replay(withdrawn));
        assertThrows(BusinessException.class, () -> state(Action.WITHDRAW, 3L, "其他原因").replay(withdrawn));
        assertThrows(BusinessException.class, () -> state(Action.WITHDRAW, 4L, "来源撤回").replay(withdrawn));
        assertThrows(BusinessException.class, () -> document(Action.EDIT, 4L, List.of()).replay(withdrawn));
        var restore = state(Action.RESTORE, 4L, "来源恢复");
        assertFalse(restore.replay(withdrawn));
        var restored = restore.values();
        assertTrue(restore.replay(restored));
        assertFalse(document(Action.EDIT, 5L, List.of()).replay(restored));
        assertThrows(BusinessException.class, () -> withdraw.replay(restored));
    }

    /** 验证明细仅接收固定格式、同一张单行号唯一，不存储任意字段。 */
    @Test
    void rejectsDuplicateLineNumbersAndUnknownLineFields() {
        assertThrows(BusinessException.class, () -> document(Action.ADD, 1L, List.of(line("1"), line("1"))));
        var mapper = new ObjectMapper().disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
        assertThrows(JsonProcessingException.class, () ->
                mapper.readValue("{\"lineNo\":\"1\",\"unknown\":true}", ExternalRecordLine.class));
    }

    /** 已经本地更正的记录不接受未回读、过期或重放的旧来源内容。 */
    @Test
    void localCorrectionRequiresSourceAcknowledgement() {
        var first = document(Action.ADD, 1L, List.of());
        var row = first.values();
        row.setVersion(0);
        // 老应用未发生本地更正时可不传本地版本，显式版本仍须有效。
        ExternalRecordChange.checkVersion(row, null);
        ExternalRecordChange.checkVersion(row, 0);
        assertThrows(BusinessException.class, () -> ExternalRecordChange.checkVersion(row, 1));
        row.setLastAction(ExternalRecordChange.LOCAL_EDIT);
        row.setVersion(1);
        assertThrows(BusinessException.class, () -> first.replay(row));
        assertThrows(BusinessException.class, () -> ExternalRecordChange.checkVersion(row, null));
        assertThrows(BusinessException.class, () -> ExternalRecordChange.checkVersion(row, 0));
        ExternalRecordChange.checkVersion(row, 1);
        assertFalse(document(Action.EDIT, 2L, List.of()).replay(row));
        assertFalse(state(Action.WITHDRAW, 2L, "来源撤回").replay(row));
        assertEquals(1L, row.getSourceVersion());
    }

    /** 本地部分更新不接收来源键或来源版本，单列修改不依赖其他字段的提交权。 */
    @Test
    void localCorrectionValidatesOnlyItsWritableFieldsAndLineContract() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            var input = new ExternalRecordUpdateDTO();
            assertEquals(2, validator.validate(input).size());
            input.setId(1L);
            input.setVersion(0);
            input.setTitle("更新资料");
            assertTrue(validator.validate(input).isEmpty());
            assertFalse(validator.validateValue(ExternalRecordUpdateDTO.class, "title", " ", FieldAccess.Update.class).isEmpty());
            assertFalse(validator.validateValue(ExternalRecordUpdateDTO.class, "lines", null, FieldAccess.Update.class).isEmpty());
            input.setLines(List.of(line("无效 行")));
            assertFalse(validator.validate(input).isEmpty());
            assertEquals(java.util.Set.of("id", "version", "docNo", "title", "completedAt", "referenceNo", "lines", "linePatches"),
                    Arrays.stream(ExternalRecordUpdateDTO.class.getDeclaredFields()).map(java.lang.reflect.Field::getName)
                            .collect(Collectors.toSet()));
        }
    }

    /** 字段目录在独立上下文内加载，新增与更正权限不能串用。 */
    @Test
    void declaresSeparateCreationAndOutputFields() {
        var fields = new FieldAccess(ExternalRecordVO.class, ExternalRecordLineVO.class, ExternalRecordCreation.class,
                ExternalRecordAddDTO.class, ExternalRecordEditDTO.class, ExternalRecordActionDTO.class, ExternalRecordUpdateDTO.class);
        for (var key : List.of("externalId", "sourceVersion", "docNo", "title", "completedAt", "referenceNo",
                "lines", "lineNo", "itemCode", "quantity", "unit", "referenceLineNo")) {
            assertTrue(fields.definition("externalRecordCreate", key).editable());
            assertTrue(fields.definition("externalRecord", key).editable());
        }
        assertFalse(fields.definition("externalRecord", "appId").editable());
    }

    /** 按旧序号只改数量，验证未授权列不必回传、原值不变且不能夹带其他列。 */
    @Test
    void narrowLineCorrectionKeepsHiddenColumnsAndRequiresEachSubmittedPermission() throws JsonProcessingException {
        var mapper = new ObjectMapper().disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
        var patch = mapper.readValue("{\"index\":1,\"quantity\":\"12.340001\"}", ExternalRecordLinePatchDTO.class);
        var original = List.of(line("A"), line("B"));
        original.get(1).setReferenceLineNo("隐藏的参照");
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var fields = mock(FieldAccess.class);
            var service = new ExternalRecordService(null, fields, factory.getValidator());
            var actual = service.patchLines(original, null, List.of(patch));
            assertEquals(original.getFirst(), actual.getFirst());
            assertEquals("1", original.get(1).getQuantity());
            assertEquals("12.340001", actual.get(1).getQuantity());
            assertEquals("隐藏的参照", actual.get(1).getReferenceLineNo());
            assertEquals("B", actual.get(1).getLineNo());
            verify(fields).requireEdit("externalRecord", "lines");
            verify(fields).requireEdit("externalRecord", "quantity");
            verifyNoMoreInteractions(fields);
            doThrow(new IllegalStateException("被拒绝")).when(fields).requireEdit("externalRecord", "unit");
            patch.setUnit("箱");
            assertThrows(IllegalStateException.class, () -> service.patchLines(original, null, List.of(patch)));
            assertEquals("件", original.get(1).getUnit());
            // 显式空串只清空可选关联号，未知键及显式空值均不会被默默接纳。
            patch.setUnit(null);
            patch.setReferenceLineNo("");
            assertEquals("", service.patchLines(original, null, List.of(patch)).get(1).getReferenceLineNo());
            assertThrows(JsonProcessingException.class, () -> mapper.readValue("{\"amount\":2}", ExternalRecordLinePatchDTO.class));
            assertThrows(JsonProcessingException.class, () -> mapper.readValue("{\"unit\":null}", ExternalRecordLinePatchDTO.class));
        }
    }

    /** 只更正已有行，拒绝模糊定位、超精度、重号和与整组删改混用。 */
    @Test
    void partialRowsRejectInvalidIndexesAndOverwrites() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var service = new ExternalRecordService(null, mock(FieldAccess.class), factory.getValidator());
            var lines = List.of(line("A"), line("B"));
            var patch = new ExternalRecordLinePatchDTO();
            patch.setIndex(0);
            assertThrows(BusinessException.class, () -> service.patchLines(lines, null, List.of(patch)));
            patch.setQuantity("0.1234567");
            assertThrows(BusinessException.class, () -> service.patchLines(lines, null, List.of(patch)));
            patch.setQuantity("0");
            assertThrows(BusinessException.class, () -> service.patchLines(lines, null, List.of(patch, patch)));
            assertThrows(BusinessException.class, () -> service.patchLines(lines, List.of(), List.of(patch)));
            patch.setIndex(2);
            assertThrows(BusinessException.class, () -> service.patchLines(lines, null, List.of(patch)));
            patch.setIndex(0);
            patch.setLineNo("B");
            var edited = service.patchLines(lines, null, List.of(patch));
            assertThrows(BusinessException.class, () -> document(Action.EDIT, 2L, edited));
        }
    }

    /** 来源按列改动必须带本地版本，保持原协议必填、原值合并和相同版本内容重放。 */
    @Test
    void sourceCorrectionMayOmitHeadersOnlyAfterReadingLocalVersion() {
        var row = document(Action.ADD, 1L, List.of(line("A"))).values();
        var input = new ExternalRecordEditDTO();
        input.setSourceVersion(2L);
        input.setExternalId("source");
        input.setTitle("改过的标题");
        assertThrows(BusinessException.class, () -> ExternalRecordChange.correction(input, row, null));
        input.setVersion(0);
        var change = ExternalRecordChange.correction(input, row, null);
        assertEquals("DOC-1", change.docNo());
        assertEquals(DATE, change.completedAt());
        assertEquals("改过的标题", change.title());
        assertTrue(change.replay(change.values()));
        input.setTitle(null);
        assertThrows(BusinessException.class, () -> ExternalRecordChange.correction(input, row, null));
        input.setDocNo(" ");
        assertThrows(BusinessException.class, () -> ExternalRecordChange.correction(input, row, null));
        input.setDocNo("DOC-2");
        input.setCompletedAt(DATE);
        input.setTitle("完整更正");
        input.setVersion(null);
        assertEquals("DOC-2", ExternalRecordChange.correction(input, row, null).docNo());
        input.setLinePatches(List.of(new ExternalRecordLinePatchDTO()));
        assertThrows(BusinessException.class, () -> ExternalRecordChange.correction(input, row, List.of(line("A"))));
    }

    /** 生成一行独立的对照数据，避免多个动作共用可变对象。 */
    private static ExternalRecordLine line(String id) {
        var line = new ExternalRecordLine();
        line.setLineNo(id);
        line.setItemCode("STYLE-1");
        line.setUnit("件");
        line.setQuantity("1");
        return line;
    }

    /** 组装内容类动作。 */
    private static ExternalRecordChange document(Action action, Long version, List<ExternalRecordLine> lines) {
        return new ExternalRecordChange(action, "source", version, "DOC-1", "办结", DATE, "", lines, null);
    }

    /** 组装状态类动作。 */
    private static ExternalRecordChange state(Action action, Long version, String reason) {
        return new ExternalRecordChange(action, "source", version, null, null, null, null, null, reason);
    }
}
