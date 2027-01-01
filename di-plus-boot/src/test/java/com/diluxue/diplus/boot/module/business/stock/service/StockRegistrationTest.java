package com.diluxue.diplus.boot.module.business.stock.service;

import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 检查库存业务白名单与服务启动后可见的权限目录，避免新增类别误继承同类单据授权。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
class StockRegistrationTest {
    /** 执行流程：加载真实目录 -> 按类别比对读写项 -> 排除主键、版本和计算列写入。 */
    @Test
    void fieldCatalogMatchesEveryDocumentAndOperation() {
        // 读取启动时注册的目录，覆盖来自父类的共用字段。
        var catalog = MvcConfig.fieldAccess().catalog().stream()
                .collect(Collectors.groupingBy(FieldAccess.Definition::resourceCode,
                        Collectors.toMap(FieldAccess.Definition::fieldCode, FieldAccess.Definition::editable)));
        // 审计、计算和状态列只能出现在查看目录。
        var readonly = Set.of("number", "status", "totalQuantity",
                "createByName", "updateByName", "createTime", "updateTime");
        for (var kind : StockKind.values()) {
            // 单头、行列和明细组逐项声明，检查必填项是否全部可授权。
            var writable = new HashSet<>(kind.headers);
            // 明细组和各列均需为可写配置，必填列缺一会导致无法制单。
            writable.addAll(kind.columns);
            writable.add("lines");
            assertTrue(writable.containsAll(kind.required), kind.title);
            // 新增资源只能包含表单可写项。
            var expected = writable.stream().collect(Collectors.toMap(key -> key, key -> true));
            assertEquals(expected, catalog.get(kind.resource + "Create"), kind.title);
            // 查询和修改共用主资源，计算列不得授权修改。
            readonly.forEach(key -> expected.put(key, false));
            // 配比是专用草稿动作，仅在原配货资源授权，不能随普通新增或明细导入写入。
            if (kind == StockKind.allocate) expected.put("ratios", true);
            // 自制入库的财审通过独立动作处理。
            if (kind == StockKind.selfin) expected.put("financeApproved", false);
            // 条码启停仅由原入库单的独立动作写入，普通新建不可指定。
            if (kind == StockKind.roll || kind == StockKind.otherin) expected.put("barcodeState", true);
            // 单独的出库复核操作不开放普通新增和编辑。
            if (kind == StockKind.sale) {
                expected.put("priceApproved", false);
                expected.put("financeApproved", false);
                expected.put("received", false);
            }
            // 客户退货按原销售单价计价，价格和金额都不能授权写入。
            if (writable.contains("price") || kind.derived.contains("price")) {
                expected.put("totalAmount", false);
            }
            // 对应批次的派生值只能由服务端决定，版本号不参与授权。
            kind.derived.forEach(key -> expected.put(key, false));
            if (kind == StockKind.sale) {
                Set.of("settlementStatus", "settlementNumber", "settlementAmount")
                        .forEach(key -> expected.put(key, false));
            }
            assertFalse(expected.containsKey("eventMark"));
            assertEquals(expected, catalog.get(kind.resource), kind.title);
        }
    }

    /** 核对成品入库单正式名称 -> 确认历史授权键与单号场景稳定 -> 只读预览原前缀。 */
    @Test
    void finishedReceiptKeepsNumberAndAccessKeys() {
        // 名称统一后仍沿用原库存类别、数据范围与授权资源。
        assertEquals("成品入库单", StockKind.selfin.title);
        assertEquals("stock:selfin:", StockKind.selfin.permission);
        assertEquals("stockSelfin", StockKind.selfin.resource);
        assertEquals(729, StockKind.selfin.scope.getValue());
        // 通用单号预览不占用编号，仍按 KZ、十二位时间和四位示例尾号展示。
        assertEquals(BizOrderTypeEnum.STOCK_SELFIN, StockKind.selfin.number);
        assertTrue(BizNoUtil.example(StockKind.selfin.number).matches("KZ[0-9]{12}0000"));
    }

    /** 执行流程：检查编号和范围唯一 -> 核对批次依赖及安全库存例外。 */
    @Test
    void registerIndependentNumbersScopesAndActions() {
        // 原十二项、辅料装框及工具和易耗品八项分别注册数据范围和单号。
        assertEquals(21, StockKind.values().length);
        for (var kind : StockKind.values()) {
            // 既有范围编号不变，新类别使用独立登记的范围，不跟随枚举位置变动。
            assertEquals(DataScopeTypeEnum.valueOf("STOCK_" + kind.name().toUpperCase(Locale.ROOT)), kind.scope);
            if (kind.dedicatedLedger() == null && kind != StockKind.frame) {
                assertEquals(721 + List.of("transfer", "count", "adjust", "otherin", "otherout", "sale",
                        "roll", "safety", "selfin", "factoryreject", "allocate", "salereturn").indexOf(kind.name()),
                        kind.scope.getValue());
            }
            assertEquals(kind.title, kind.scope.getName());
            assertEquals(kind.title, kind.number.getLabel());
            // 任何重名编号或数据范围都可能导致单据混淆。
            assertEquals(1, Arrays.stream(DataScopeTypeEnum.values())
                    .filter(scope -> scope.getValue().equals(kind.scope.getValue())).count());
            assertEquals(1, Arrays.stream(BizOrderTypeEnum.values())
                    .filter(type -> type.getPrefix().equals(kind.number.getPrefix())).count());
            // 直接入库和安全库存不依附库存批次，安全设置不允许过账及冲销。
            assertEquals(!kind.receipt() && kind != StockKind.safety, kind.lot());
            assertEquals(kind != StockKind.safety, kind.posting);
            assertEquals(kind.posting, kind.transitions().contains("post"));
            assertEquals(kind.posting, kind.transitions().contains("reverse"));
        }
    }

    /** 执行流程：反序列化长整型版本与实盘零数 -> 核对字符串精度和显式清空语义。 */
    @Test
    void countPreservesVersionAndExplicitZero() throws Exception {
        // 模拟前端提交空备注、超出 JavaScript 安全整数位数的标识和零实盘。
        var input = new ObjectMapper().readValue("""
                {"remark":null,"lines":[{"lotId":"9007199254740993","eventMark":"9007199254740995","quantity":0}]}
                """, StockUpdateDTO.class);
        // 显式清空和未提交需要不同处理，不能在反序列化时合并。
        assertTrue(input.getValues().containsKey("remark"));
        assertFalse(input.getValues().containsKey("reason"));
        // 取出首条变更明细，比对未转换的十进制原文。
        var line = input.getLines().get(0).getValues();
        // 标识保持完整且零仍为有效盘点数量。
        assertEquals("9007199254740993", line.get("lotId"));
        assertEquals("9007199254740995", line.get("eventMark"));
        assertEquals("0", line.get("quantity"));
    }
}
