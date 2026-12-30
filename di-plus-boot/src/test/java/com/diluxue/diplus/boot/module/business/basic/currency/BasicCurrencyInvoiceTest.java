package com.diluxue.diplus.boot.module.business.basic.currency;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.basic.currency.dao.BasicCurrencyDao;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.dto.BasicCurrencyUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.entity.BasicCurrencyEntity;
import com.diluxue.diplus.boot.module.business.basic.currency.service.impl.BasicCurrencyServiceImpl;
import com.diluxue.diplus.boot.module.business.finance.tradefee.dao.TradeFeeDao;
import com.diluxue.diplus.boot.module.business.product.route.dao.ProductItemRouteDao;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Map;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.jdbc.UncategorizedSQLException;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 出口分行票的历史本位币保护，验证服务写入口与跨域查询契约。
 * @author DiPlus
 * @since 2026/12/30
 */
class BasicCurrencyInvoiceTest {
    /** 以已锁定币种作为本次所有更正的起点。 */
    private final BasicCurrencyEntity current = new BasicCurrencyEntity();
    /** 仅模拟现有档案读写和并发版本，不连接数据库。 */
    private final BasicCurrencyDao currencies = mock(BasicCurrencyDao.class);
    /** 财务侧只返回引用判定。 */
    private final TradeFeeDao invoices = mock(TradeFeeDao.class);
    /** 模拟权限裁剪完成的表单合并结果。 */
    private final FieldAccess fields = mock(FieldAccess.class);
    /** 使用真实的币种编辑、删除和差异保存链。 */
    private final BasicCurrencyServiceImpl service =
            new BasicCurrencyServiceImpl(fields, null, mock(ProductItemRouteDao.class));

    /** 注册列映射 -> 准备一个不限日期的本位币 -> 将数据库调用收敛到本测试的映射替身。 */
    @BeforeEach
    void prepare() {
        // 内置差异更新依赖实体的 Lambda 列元数据。
        if (TableInfoHelper.getTableInfo(BasicCurrencyEntity.class) == null) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "currency"), BasicCurrencyEntity.class);
        }
        // 以公司共享币种档案模拟新旧资料，保留空起止日期。
        current.setId(71L);
        current.setVersion(2);
        current.setCode("CNY");
        current.setName("人民币");
        current.setBaseFlag(true);
        current.setDefaultFlag(false);
        current.setExchangeRate(BigDecimal.ONE);
        // 服务持有的 DAO 与断言使用同一实例。
        ReflectionTestUtils.setField(service, "baseMapper", currencies);
        ReflectionTestUtils.setField(service, "tradeFeeDao", invoices);
        // 当作已完成请求字段裁剪，个别用例另行模拟被忽略的无权属性。
        when(fields.merge(any(BasicCurrencyUpdateDTO.class), any(BasicCurrencyUpdateDTO.class)))
                .thenAnswer(call -> call.getArgument(1));
        // 同一版本可见，默认写入成功，用例单独指定反向引用结果。
        when(currencies.lockVersion(71L)).thenReturn(2);
        when(currencies.selectById(71L)).thenReturn(current);
        when(currencies.update(any(BasicCurrencyEntity.class), any())).thenReturn(1);
    }

    /**
     * 读取原对象 -> 复制为本次授权合并结果。
     * @return 独立的提交对象
     */
    private BasicCurrencyUpdateDTO edit() {
        // 每次操作重新生成，避免不同分支共用可变字段。
        var input = new BasicCurrencyUpdateDTO();
        BeanUtils.copyProperties(current, input);
        return input;
    }

    /** 任意历史分行引用 -> 变更身份、清空名称、删除均拒绝 -> 不回显任何财务数据。 */
    @Test
    void preventsRemovingOrReidentifyingReferencedCurrency() {
        // 两个边界都为空时按记录主键核对任何历史行。
        when(invoices.blocksCurrencyChange(71L, null, null)).thenReturn(true);
        var deleted = assertThrows(BusinessException.class, () -> service.delete(edit()));
        assertEquals(UserErrorCode.PARAM_ERROR, deleted.getErrorCode());
        assertNull(deleted.getData());
        assertEquals("币种已被引用，不能删除、变更本位币身份或排除已使用的日期", deleted.getMessage());
        // 这些改动会使来源身份或非空名称约束失效。
        var input = edit();
        input.setCode("USD");
        assertThrows(BusinessException.class, () -> service.update(input));
        input.setCode(current.getCode());
        input.setBaseFlag(false);
        assertThrows(BusinessException.class, () -> service.update(input));
        input.setBaseFlag(true);
        input.setStandardId(13L);
        assertThrows(BusinessException.class, () -> service.update(input));
        input.setStandardId(null);
        input.setName("  ");
        assertThrows(BusinessException.class, () -> service.update(input));
        // 所有保护都在更新前执行。
        verify(invoices, times(5)).blocksCurrencyChange(71L, null, null);
        verify(currencies, never()).update(any(BasicCurrencyEntity.class), any());
    }

    /** 从无限期收窄 -> 存在被排除的业务日则拒绝 -> 覆盖所有旧行时允许保存。 */
    @Test
    void allowsShorterPeriodWhenItStillCoversAllUsedDays() {
        // 真实查询返回值分别代表边界外存在及不存在旧行。
        var input = edit();
        input.setBeginDate(LocalDate.of(2026, 7, 1));
        input.setEndDate(LocalDate.of(2026, 12, 31));
        when(invoices.blocksCurrencyChange(71L, input.getBeginDate(), input.getEndDate())).thenReturn(true, false);
        assertThrows(BusinessException.class, () -> service.update(input));
        service.update(input);
        // 单侧收窄只查询该侧，另一侧延长不能触发错误拒绝。
        current.setBeginDate(input.getBeginDate());
        current.setEndDate(input.getEndDate());
        input.setBeginDate(null);
        input.setEndDate(LocalDate.of(2026, 12, 30));
        service.update(input);
        verify(invoices).blocksCurrencyChange(71L, null, input.getEndDate());
        input.setBeginDate(LocalDate.of(2026, 7, 2));
        input.setEndDate(null);
        service.update(input);
        verify(invoices).blocksCurrencyChange(71L, input.getBeginDate(), null);
        verify(currencies, times(3)).update(any(BasicCurrencyEntity.class), any());
    }

    /** 无引用改码放行 -> 未使用本位币也沿用原删除保护。 */
    @Test
    void leavesUnreferencedCurrencyEditable() {
        // 保留原有档案和工艺路线引用检查。
        var input = edit();
        input.setCode("RMB");
        service.update(input);
        service.delete(edit());
        verify(invoices, times(2)).blocksCurrencyChange(71L, null, null);
        verify(currencies, times(2)).referenced(71L);
        verify(currencies, times(2)).update(any(BasicCurrencyEntity.class), any());
    }

    /** 非空改名、符号、倍率、放宽期间 -> 不查询财务表 -> 无权提交的身份变更不形成新引用探测。 */
    @Test
    void skipsInvoiceReadsForSafeOrUnauthorizedChanges() {
        // 将原有限期间扩展为不限期，不影响已用出库日。
        current.setBeginDate(LocalDate.of(2026, 7, 1));
        current.setEndDate(LocalDate.of(2026, 12, 31));
        var input = edit();
        input.setName("人民币现汇");
        input.setSymbol("¥");
        input.setExchangeRate(new BigDecimal("1.25"));
        input.setBeginDate(null);
        input.setEndDate(null);
        service.update(input);
        // 更改身份的字段未获授权，实际合并结果仅含原有值及授权的名称。
        var filtered = edit();
        filtered.setName("人民币本位币");
        input.setCode("USD");
        input.setBaseFlag(false);
        when(fields.merge(any(BasicCurrencyUpdateDTO.class), same(input))).thenReturn(filtered);
        service.update(input);
        // 普通外币不会被未标币种的销售出库匹配。
        current.setBaseFlag(false);
        service.delete(edit());
        verifyNoInteractions(invoices);
        verify(currencies, times(3)).update(any(BasicCurrencyEntity.class), any());
    }

    /** 原始 NOWAIT 错误或已翻译的锁争用 -> 通用并发提示 -> 其他故障保持原错误。 */
    @Test
    void mapsOnlyLockContentionToConflict() {
        // 覆盖不同 JDBC 翻译方式及无法继续查询的连接异常。
        var offline = new DataAccessResourceFailureException("测试连接异常");
        when(invoices.blocksCurrencyChange(71L, null, null))
                .thenThrow(new UncategorizedSQLException("查询", null, new SQLException("NOWAIT", "HY000", 3572)))
                .thenThrow(new PessimisticLockingFailureException("测试锁竞争"))
                .thenThrow(offline);
        for (int i = 0; i < 2; i++) {
            // 不回传持锁票据或数据库错误原文。
            var error = assertThrows(BusinessException.class, () -> service.delete(edit()));
            assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, error.getErrorCode());
            assertEquals("币种关联资料正在办理，请刷新后重试", error.getMessage());
        }
        assertSame(offline, assertThrows(DataAccessResourceFailureException.class, () -> service.delete(edit())));
        verify(currencies, never()).update(any(BasicCurrencyEntity.class), any());
    }

    /**
     * 在无数据库条件下绑定实际 Mapper -> 校验非首行、作废票、索引、日期边界及非阻塞锁。
     * @throws IOException 无法读取对应映射文件时测试失败
     */
    @Test
    void currentReadUsesEachInvoiceItemAndInclusiveBoundaries() throws IOException {
        // 完整加载财务侧映射，避免仅校验 SQL 字符串片段而漏掉动态条件。
        var configuration = new Configuration();
        var path = "mapper/business/finance/TradeFeeDao.xml";
        try (var stream = Resources.getResourceAsStream(path)) {
            new XMLMapperBuilder(stream, configuration, path, configuration.getSqlFragments()).parse();
        }
        var statement = configuration.getMappedStatement(TradeFeeDao.class.getName() + ".blocksCurrencyChange");
        assertTrue(statement.isFlushCacheRequired());
        assertFalse(statement.isUseCache());
        // 删除或换码时，任意出库日和任意票据状态都必须参与判断。
        var all = statement.getBoundSql(Map.of("currencyId", 71L)).getSql().replaceAll("\\s+", " ");
        assertTrue(all.contains("FORCE INDEX (idx_trade_fee_source)"));
        assertTrue(all.contains("f.kind = '出口发票' AND f.deleted = 0 AND f.invoice_items IS NOT NULL"));
        assertFalse(all.contains("f.status"));
        assertFalse(all.contains("claim_key"));
        assertTrue(all.contains("'$[*]'") && all.contains("'$.currencyId'") && all.contains("'$.sourceDate'"));
        assertTrue(all.contains("item.currency_id = ?") && all.contains("FOR SHARE NOWAIT"));
        assertFalse(all.contains("item.source_day"));
        // 只有落在新闭区间之外的日期才阻止保存。
        var day = LocalDate.of(2026, 12, 30);
        var both = statement.getBoundSql(Map.of("currencyId", 71L, "beginDate", day, "endDate", day)).getSql();
        assertTrue(both.contains("item.source_day < ?") && both.contains("item.source_day > ?"));
        var lower = statement.getBoundSql(Map.of("currencyId", 71L, "beginDate", day)).getSql();
        assertTrue(lower.contains("item.source_day < ?") && !lower.contains("item.source_day > ?"));
        var upper = statement.getBoundSql(Map.of("currencyId", 71L, "endDate", day)).getSql();
        assertTrue(!upper.contains("item.source_day < ?") && upper.contains("item.source_day > ?"));
    }
}
