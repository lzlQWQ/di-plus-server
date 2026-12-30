package com.diluxue.diplus.boot.module.business.basic.currency;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.basic.currency.dao.BasicCurrencyDao;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.entity.BasicCurrencyEntity;
import com.diluxue.diplus.boot.module.business.basic.currency.service.BasicCurrencyService.MonthResult;
import com.diluxue.diplus.boot.module.business.basic.currency.service.BasicCurrencyService.Source;
import com.diluxue.diplus.boot.module.business.basic.currency.service.impl.BasicCurrencyServiceImpl;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 复制预览按原汇率的版本和主键展示不同期间，不凭同一币种编码合并来源。
 *
 * @author Codex
 * @since 2026/12/30
 */
class BasicCurrencyReferenceTest {
    private final BasicCurrencyDao dao = mock(BasicCurrencyDao.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    private final BasicCurrencyServiceImpl service = new BasicCurrencyServiceImpl(fields, null, null);
    /** 选择顺序特意与原业务重读后的排序相反，后一主键大于浏览器安全整数。 */
    private final List<Source> selected = List.of(new Source("23", 2), new Source("9007199254741003", 4));

    /** 设置同币种两条汇率 -> 通过映射替身按原业务重读顺序返回。 */
    @BeforeEach
    void setUp() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "currency-reference"),
                BasicCurrencyEntity.class);
        // 模拟 DAO 没有 MyBatis 代理泛型，显式绑定生产实体和接口以执行原查询链。
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        ReflectionTestUtils.setField(service, "entityClass", BasicCurrencyEntity.class);
        ReflectionTestUtils.setField(service, "mapperClass", BasicCurrencyDao.class);
        when(fields.canView(eq("basicCurrency"), anyString())).thenReturn(true);
        // 预览以已核实版本的原币种为准，即使同码、期间冲突也不能重用第一条键。
        when(dao.selectList(any())).thenReturn(List.of(rate(9007199254741003L, 4), rate(23L, 2)));
    }

    /** 为本轮预览构造原档键 -> 保留相同代码验证定位依据。 */
    private BasicCurrencyEntity rate(Long id, int version) {
        var source = new BasicCurrencyEntity();
        source.setId(id);
        source.setVersion(version);
        source.setCode("CNY");
        source.setName("人民币");
        source.setBaseFlag(true);
        return source;
    }

    /** 清除开放接口标识 -> 清除应用账号和路由校验。 */
    @AfterEach
    void clearContext() {
        RequestUtil.setInterfaceEntry(null);
        RequestUtil.setRequestUser(null);
    }

    /** 保留原业务排序 -> 检查大整数字符串和跳过行关联 -> 重读版本变化时拒绝。 */
    @Test
    void previewUsesTheLockedRowsNotTheSelectionOrder() {
        var report = service.copyMonth(selected, true);
        assertEquals(List.of("9007199254741003", "23"), report.stream().map(MonthResult::sourceId).toList());
        assertTrue(report.getFirst().ready());
        assertFalse(report.get(1).ready());
        // 版本已变化时不能以旧的选择键继续返回关联。
        when(dao.selectList(any())).thenReturn(List.of(rate(9007199254741003L, 5), rate(23L, 2)));
        assertThrows(BusinessException.class, () -> service.copyMonth(selected, true));
    }

    /** 撤回原记录字段权时拒绝 -> 授权的外部应用仍只获得原字段。 */
    @Test
    void sourceIsOmittedFromOpenResponses() {
        when(fields.canView("basicCurrency", "code")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.copyMonth(selected, true));
        when(fields.canView("basicCurrency", "code")).thenReturn(true);
        RequestUtil.setInterfaceEntry(ApiEntryEnum.OPEN_API);
        RequestUtil.setOpenAccount(81L);
        var report = service.copyMonth(selected, true);
        // 不允许返回空值占位或泄漏源行键。
        var mapper = new ObjectMapper();
        for (var row : report) {
            assertNull(row.sourceId());
            assertFalse(mapper.valueToTree(row).has("sourceId"));
        }
    }
}
