package com.diluxue.diplus.boot.module.business.product.pattern.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.dto.ProductPatternQueryDTO;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.dto.ProductPatternDTO;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.entity.ProductPatternEntity;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.entity.ProductPatternEntity.Line;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.vo.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 版型比例、工时费率与独立授权目录。
 * @author Codex
 * @since 2026/12/29
 */
class ProductPatternServiceTest {
    /** 先按显示文本和款号过滤 -> 按数值排序 -> 相同结果由主键决定次序。 */
    @Test
    void headerSqlBeforePagination() {
        // 仅初始化 MP 表元数据，不连接数据库。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "pattern-test"), ProductPatternEntity.class);
        var query = new ProductPatternQueryDTO();
        var code = new PageParam.HeaderFilter();
        code.setField("itemId");
        code.setValue("A%_");
        var state = new PageParam.HeaderFilter();
        state.setField("approved");
        state.setValue("未审");
        query.setHeaderFilters(List.of(code, state));
        var sort = new PageParam.HeaderSort();
        sort.setField("totalPrice");
        sort.setAsc(true);
        query.setHeaderSort(sort);
        var wrapper = Wrappers.lambdaQuery(ProductPatternEntity.class);
        ProductPatternService.applyHeaders(query, wrapper, true, key -> true);
        var sql = wrapper.orderByDesc(ProductPatternEntity::getId).getSqlSegment();
        assertTrue(sql.contains("SELECT pi.code"), sql);
        assertTrue(sql.contains("CASE WHEN approved=1"), sql);
        assertTrue(sql.contains("ORDER BY total_price ASC,id DESC"), sql);
        assertFalse(sql.contains("A%_"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue("%A\\%\\_%"));
    }

    /** 工艺库不得探查版号 -> 失权和未知列拒绝 -> 历史任意列排序也须拦截。 */
    @Test
    void rejectForeignAndHiddenHeaders() {
        var query = new ProductPatternQueryDTO();
        var wrapper = Wrappers.lambdaQuery(ProductPatternEntity.class);
        var sort = new PageParam.HeaderSort();
        sort.setAsc(false);
        sort.setField("patternCode");
        query.setHeaderSort(sort);
        assertThrows(BusinessException.class, () -> ProductPatternService.applyHeaders(query, wrapper, false, key -> true));
        sort.setField("totalPrice");
        assertThrows(BusinessException.class, () -> ProductPatternService.applyHeaders(query, wrapper, true, key -> false));
        sort.setField("department_id");
        assertThrows(BusinessException.class, () -> ProductPatternService.applyHeaders(query, wrapper, true, key -> true));
        query.setHeaderSort(null);
        query.setSortItemList(List.of(new PageParam.SortItem()));
        assertThrows(BusinessException.class, () -> ProductPatternService.applyHeaders(query, wrapper, true, key -> true));
    }
    /** 原明细删行、换序、插入 -> 动态值只能跟随原主键。 */
    @Test
    void keepColumnsOnSameLine() {
        var a = new Line();
        a.setId(1L);
        var b = new Line();
        b.setId(2L);
        var added = new Line();
        added.setId(3L);
        assertEquals(java.util.Arrays.asList(2L, null, 1L),
                ProductPatternService.priorKeys(List.of(b, added, a), List.of(a, b)));
        assertEquals(List.of(2L), ProductPatternService.priorKeys(List.of(b), List.of(a, b)));
    }
    /** 载入两组字段映射 -> 重复、缺失或只读列错误应立即失败。 */
    @Test
    void fields() {
        assertDoesNotThrow(() -> new FieldAccess(ProductPatternVO.class, ProductPatternVO.Create.class,
                ProductPatternExcelVO.class, ProductCraftBankVO.class, ProductCraftBankVO.Create.class, ProductCraftBankExcelVO.class));
    }

    /** 显式空值参与验权 -> 未提交的列不应被合并。 */
    @Test
    void explicitNull() throws Exception {
        var input = new ObjectMapper().readValue("{\"remark\":null,\"actions\":[{\"id\":\"19\",\"rate\":\"0\"}]}", ProductPatternDTO.class);
        assertEquals(Set.of("remark", "actions"), input.supplied());
        assertEquals(Set.of("rate"), input.getActions().getFirst().supplied());
    }

    /** 组装动作 -> 按分钟和小时费率分别定价。 */
    private Line step(String unit) {
        var line = new Line();
        line.setSequence("1");
        line.setNode("裁剪");
        line.setOperation("剪切");
        line.setMotion("取片");
        line.setRateUnit(unit);
        line.setRate(new BigDecimal("12"));
        line.setSeconds(new BigDecimal("2.505"));
        line.setFrequency(BigDecimal.valueOf(3));
        return line;
    }

    /** 同名非连续动作一起审核 -> 保留独立节点 -> 拦截漏审、重复、跨单行和已审修改。 */
    @Test
    void nodeReviewUsesOnlyStoredMembers() {
        // 两个裁剪动作中间穿插一个车缝动作。
        var doc = new ProductPatternEntity();
        doc.setApproved(false);
        doc.setIeApproved(false);
        doc.setActions(List.of(step("SECOND"), step("MINUTE"), step("HOUR")));
        doc.getActions().get(0).setId(1L);
        doc.getActions().get(1).setId(2L);
        doc.getActions().get(1).setNode("车缝");
        doc.getActions().get(2).setId(3L);
        // 历史未审数据兼容原流程，强制审组策略下不能越过审批。
        ProductPatternService.verifyNodeCompletion(doc.getActions(), false);
        assertThrows(BusinessException.class, () -> ProductPatternService.verifyNodeCompletion(doc.getActions(), true));
        assertThrows(BusinessException.class, () -> ProductPatternService.changeNode(doc, 9L, true));
        // 审核裁剪组，原单保持不变。
        var changed = ProductPatternService.changeNode(doc, 1L, true);
        assertNull(doc.getActions().getFirst().getNodeApproved());
        assertTrue(changed.getFirst().getNodeApproved());
        assertTrue(changed.getLast().getNodeApproved());
        assertNull(changed.get(1).getNodeApproved());
        doc.setActions(changed);
        // 部分审核后即使没有强制策略也不可越级整审，未审组可改，已审组禁止删行或追加。
        assertThrows(BusinessException.class, () -> ProductPatternService.verifyNodeCompletion(changed, false));
        assertThrows(BusinessException.class, () -> ProductPatternService.changeNode(doc, 3L, true));
        ProductPatternService.verifyFrozenNodes(changed, List.of(changed.getFirst(), changed.getLast()));
        assertThrows(BusinessException.class, () -> ProductPatternService.verifyFrozenNodes(changed, changed.subList(0, 2)));
        assertThrows(BusinessException.class, () -> ProductPatternService.verifyFrozenNodes(changed,
                List.of(changed.getFirst(), changed.getLast(), step("HOUR"))));
        // 审完第二组后可整审；工时一旦审核，不允许直接撤销节点。
        doc.setActions(ProductPatternService.changeNode(doc, 2L, true));
        ProductPatternService.verifyNodeCompletion(doc.getActions(), true);
        doc.setIeApproved(true);
        assertThrows(BusinessException.class, () -> ProductPatternService.changeNode(doc, 1L, false));
        doc.setIeApproved(false);
        assertFalse(ProductPatternService.changeNode(doc, 3L, false).getFirst().getNodeApproved());
    }

    /** 先锁定已审组 -> 修改公司工时精度 -> 按同款双审版单的既有节点价格取价。 */
    @Test
    void wageUsesReviewedPriceOnly() {
        // 两行动作共享同一个计件节点。
        var doc = new ProductPatternEntity();
        doc.setItemId(9L);
        doc.setApproved(false);
        doc.setIeApproved(false);
        doc.setActions(List.of(step("SECOND"), step("MINUTE")));
        doc.getActions().getFirst().setId(1L);
        doc.getActions().getLast().setId(2L);
        ProductPatternService.calculate(doc, 2, false);
        // 已审动作不能按新精度回刷。
        doc.setActions(ProductPatternService.changeNode(doc, 1L, true));
        ProductPatternService.calculate(doc, 0, false);
        assertEquals(new BigDecimal("15.04"), doc.getTotalSeconds());
        doc.setApproved(true);
        assertThrows(BusinessException.class, () -> ProductPatternService.nodePrices(doc, 9L));
        doc.setIeApproved(true);
        assertThrows(BusinessException.class, () -> ProductPatternService.nodePrices(doc, 8L));
        assertEquals(doc.getTotalPrice(), ProductPatternService.nodePrices(doc, 9L).get("裁剪"));
    }

    /** 动作先舍入 -> 分别按秒、分钟、小时计算并相加。 */
    @Test
    void totals() {
        var doc = new ProductPatternEntity();
        doc.setActions(List.of(step("SECOND"), step("MINUTE"), step("HOUR")));
        ProductPatternService.calculate(doc, 2, false);
        assertEquals(new BigDecimal("22.56"), doc.getTotalSeconds());
        assertEquals(new BigDecimal("91.76900"), doc.getTotalPrice());
    }

    /** 开启唯一性 -> 重复序号中止；未知单位不能按秒兜底。 */
    @Test
    void badMotion() {
        var doc = new ProductPatternEntity();
        doc.setActions(List.of(step("SECOND"), step("MINUTE")));
        assertThrows(BusinessException.class, () -> ProductPatternService.calculate(doc, 2, true));
        doc.setActions(List.of(step("UNKNOWN")));
        assertThrows(BusinessException.class, () -> ProductPatternService.calculate(doc, 2, false));
    }

    /** 同码不同部位共享一个比例 -> 部位重复或比例冲突不能保存。 */
    @Test
    void sizes() {
        var first = new Line();
        first.setPartName("肩");
        first.setSizeName("S");
        first.setRatio(BigDecimal.ONE);
        first.setMeasurement(BigDecimal.TEN);
        var second = new Line();
        second.setPartName("领");
        second.setSizeName("S");
        second.setRatio(new BigDecimal("1.0"));
        second.setMeasurement(BigDecimal.ONE);
        ProductPatternService.validateSizes(List.of(first, second));
        assertThrows(BusinessException.class, () -> ProductPatternService.validateSizes(List.of(first, first)));
        second.setRatio(BigDecimal.TEN);
        assertThrows(BusinessException.class, () -> ProductPatternService.validateSizes(List.of(first, second)));
    }
}
