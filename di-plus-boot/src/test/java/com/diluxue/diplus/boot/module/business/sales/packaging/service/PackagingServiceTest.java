package com.diluxue.diplus.boot.module.business.sales.packaging.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.sales.packaging.domain.entity.PackagingEntity;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.diluxue.diplus.boot.module.business.sales.packaging.domain.vo.PackagingVO;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.sales.packaging.domain.dto.PackagingAddDTO;
import com.diluxue.diplus.boot.module.business.sales.packaging.domain.dto.PackagingUpdateDTO;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 复核旧箱价占位符、短溢边界和缺权时的派生值。
 * @author DiPlus
 * @since 2026/12/29
 */
class PackagingServiceTest {
    /** 同一注册表加载新增和修改模型 -> 检查主键、专用状态与只读输出。 */
    @Test
    void registerCreateAndUpdateFieldsIndependently() {
        // 使用实际注册类型，漏字段和未知映射应在此直接报错。
        var fields = new FieldAccess(PackagingVO.class, PackagingVO.Create.class, PackagingVO.Line.class, PackagingAddDTO.class, PackagingUpdateDTO.class);
        assertTrue(fields.definition("salesPackagingCreate", "basePrice").editable());
        assertTrue(fields.definition("salesPackaging", "basePrice").editable());
        assertFalse(fields.definition("salesPackaging", "boxPrice").editable());
        assertTrue(fields.definition("salesPackagingCreate", "materialId").editable());
        assertTrue(fields.definition("salesPackaging", "usageQty").editable());
        assertFalse(fields.definition("salesPackaging", "lineAmount").editable());
        assertFalse(fields.definition("salesPackaging", "unitPrice").editable());
        assertNull(fields.definition("salesPackagingCreate", "unitPrice"));
        assertNull(fields.definition("salesPackagingCreate", "disabledFlag"));
        assertNull(fields.definition("salesPackaging", "id"));
    }

    /** 两种包装物按每箱用量分别取价 -> 先按行舍入再汇总，零用量不增加费用。 */
    @Test
    void sumsFrozenCostsByMaterial() {
        var bag = new PackagingEntity.Part();
        bag.setUsageQty(new BigDecimal("20"));
        bag.setUnitPrice(new BigDecimal("0.075"));
        var tape = new PackagingEntity.Part();
        tape.setUsageQty(new BigDecimal("1.25"));
        tape.setUnitPrice(new BigDecimal("0.15"));
        assertEquals("1.687500", PackagingService.cost(List.of(bag, tape)).toPlainString());
        tape.setUsageQty(BigDecimal.ZERO);
        assertEquals("1.500000", PackagingService.cost(List.of(bag, tape)).toPlainString());
        // 两个半分位分别舍入，不能在汇总后统一取整。
        bag.setUsageQty(new BigDecimal("0.000001"));
        bag.setUnitPrice(new BigDecimal("0.5"));
        tape.setUsageQty(bag.getUsageQty());
        tape.setUnitPrice(bag.getUnitPrice());
        assertEquals("0.000002", PackagingService.cost(List.of(bag, tape)).toPlainString());
    }

    /** 两种 JSON 列的真实类型处理器 -> 原方案后续变价时已启用的价格和大整数键仍保持原值。 */
    @Test
    void roundTripsPartsAndActivationHistory() throws NoSuchFieldException {
        var row = fixture("BasePrice");
        var part = new PackagingEntity.Part();
        part.setId(902345678912345678L);
        part.setMaterialId(902345678912345679L);
        part.setMaterialName("标签");
        part.setUsageQty(new BigDecimal("1.25"));
        part.setUnitPrice(new BigDecimal("0.125679"));
        row.setParts(List.of(part));
        // 按实体字段泛型读取包装物数组，避免出现未类型化的 Map。
        var parts = new JacksonTypeHandler(List.class, PackagingEntity.class.getDeclaredField("parts"));
        var saved = (List<?>) parts.parse(parts.toJson(row.getParts()));
        assertEquals(part.getMaterialId(), assertInstanceOf(PackagingEntity.Part.class, saved.getFirst()).getMaterialId());
        var history = new JacksonTypeHandler(PackagingEntity.class);
        var content = history.toJson(row);
        part.setUnitPrice(BigDecimal.TEN);
        row.setBasePrice(BigDecimal.TEN);
        var frozen = (PackagingEntity) history.parse(content);
        assertEquals("标签", frozen.getParts().getFirst().getMaterialName());
        assertEquals("3.407099", PackagingService.price(frozen).add(PackagingService.cost(frozen.getParts())).toPlainString());
    }

    /** 模拟纸箱规格 -> 写入待测试公式。 */
    private PackagingEntity fixture(String formula) {
        // 长宽高使用同一单位，公式自行决定换算系数。
        var row = new PackagingEntity();
        row.setLength(new BigDecimal("40"));
        row.setWidth(new BigDecimal("30"));
        row.setHeight(new BigDecimal("20"));
        row.setBasePrice(new BigDecimal("3.25"));
        row.setFormula(formula);
        return row;
    }

    /** 逐项对照旧端数量和上下限关系 -> 等值边界通过，倒置或溢装率过大时拒绝。 */
    @Test
    void respectsLegacyRanges() {
        // 两个数量端点相同时只适用一个订单量。
        var row = fixture("BasePrice");
        row.setQtyStart(BigDecimal.TEN);
        row.setQtyEnd(BigDecimal.TEN);
        row.setLowLimit(BigDecimal.ONE);
        row.setUpLimit(BigDecimal.ONE);
        PackagingService.validateRange(row);
        // 溢装率大于短装率时保存失败。
        row.setUpLimit(BigDecimal.TEN);
        assertThrows(BusinessException.class, () -> PackagingService.validateRange(row));
        // 下限归位后反向数量区间仍须独立拒绝。
        row.setUpLimit(BigDecimal.ZERO);
        row.setQtyEnd(BigDecimal.ONE);
        assertThrows(BusinessException.class, () -> PackagingService.validateRange(row));
    }

    /** 替换旧公式变量 -> 核对优先级及金额精度。 */
    @Test
    void legacyVariablesAndDecimalRates() {
        // 面积以平方厘米换算成平方米。
        assertEquals(new BigDecimal("2.275000"), PackagingService.price(fixture(
                "(【Length】+【Wide】)*2*(【Wide】+【High】)/10000*【BasePrice】")));
        assertEquals(new BigDecimal("1.083333"), PackagingService.price(fixture("BasePrice / 3")));
    }

    /** 非算术输入及异常金额 -> 整体拒绝，不能按前缀求值。 */
    @ParameterizedTest
    @ValueSource(strings = {"", "1+2x", "【Unknown】", "2 BasePrice", "3/0", "(1+2", "1)", "2**3",
            "BasePrice-8", "Math.random()", "Length;", "1000000000000"})
    void invalidFormula(String formula) {
        // 业务校验失败由调用方事务回滚。
        assertThrows(BusinessException.class, () -> PackagingService.price(fixture(formula)));
    }

    /** 整件界限与尾箱 -> 核对差量、箱数和总价。 */
    @Test
    void roundsInwardsAndChargesPartialCartons() {
        // 101 件，双侧 3%，实装 104 件，需要 6 箱。
        var view = new PackagingVO();
        view.setLowLimit(new BigDecimal("3"));
        view.setUpLimit(new BigDecimal("3"));
        view.setCapacity(20);
        view.setBoxPrice(new BigDecimal("1.25"));
        PackagingService.estimate(view, new BigDecimal("101"), new BigDecimal("104"));
        assertEquals("98", view.getMinimumQty().toPlainString());
        assertEquals("104", view.getMaximumQty().toPlainString());
        assertEquals("3", view.getDifference().toPlainString());
        assertEquals("6", view.getBoxCount().toPlainString());
        assertEquals("7.50", view.getTotalPrice().toPlainString());
    }

    /** 未填试装数量及缺少成本查看权 -> 不生成差量与总价。 */
    @Test
    void incompleteInputsNeverFabricateValues() {
        // 预估箱数可用时仍不能推出无权查看的价格。
        var view = new PackagingVO();
        view.setCapacity(20);
        PackagingService.estimate(view, BigDecimal.TEN, null);
        assertEquals(BigDecimal.ONE, view.getBoxCount());
        assertNull(view.getDifference());
        assertNull(view.getMinimumQty());
        assertNull(view.getTotalPrice());
    }
}
