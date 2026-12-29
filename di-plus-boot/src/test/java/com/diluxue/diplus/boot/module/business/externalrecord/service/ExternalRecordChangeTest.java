package com.diluxue.diplus.boot.module.business.externalrecord.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.dto.ExternalRecordActionDTO;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.dto.ExternalRecordAddDTO;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.dto.ExternalRecordEditDTO;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.model.ExternalRecordLine;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.vo.ExternalRecordCreation;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.vo.ExternalRecordLineVO;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.vo.ExternalRecordVO;
import com.diluxue.diplus.boot.module.business.externalrecord.service.ExternalRecordChange.Action;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 外部已办记录状态、版本、字段权限注册和明细协议回归验证。
 *
 * @author lzl
 * @since 2026/12/30
 */
class ExternalRecordChangeTest {

    /** 固定时间避免本地时区和日期漂移影响比较。 */
    private static final LocalDateTime DATE = LocalDateTime.of(2026, 1, 2, 3, 4, 5);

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

    /** 字段目录在独立上下文内加载，新增与更正权限不能串用。 */
    @Test
    void declaresSeparateCreationAndOutputFields() {
        var fields = new FieldAccess(ExternalRecordVO.class, ExternalRecordLineVO.class, ExternalRecordCreation.class,
                ExternalRecordAddDTO.class, ExternalRecordEditDTO.class, ExternalRecordActionDTO.class);
        for (var key : List.of("externalId", "sourceVersion", "docNo", "title", "completedAt", "referenceNo",
                "lines", "lineNo", "itemCode", "quantity", "unit", "referenceLineNo")) {
            assertTrue(fields.definition("externalRecordCreate", key).editable());
            assertTrue(fields.definition("externalRecord", key).editable());
        }
        assertFalse(fields.definition("externalRecord", "appId").editable());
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
