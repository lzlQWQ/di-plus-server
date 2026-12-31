package com.diluxue.diplus.boot.module.business.supply.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationStock;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 领料选批应先核来源后计数，同秒分页必须按原始批次继续。
 *
 * @author DiPlus
 * @since 2026/12/31
 */
class CooperationLotPageTest {
    /** 只读候选的持久层。 */
    private final SupplyDao dao = mock(SupplyDao.class);
    /** 查询条件按调用顺序留给断言。 */
    private final List<LambdaQueryWrapper<SupplyRecord>> queries = new ArrayList<>();
    /** 原台账字段权限。 */
    private final FieldAccess fields = mock(FieldAccess.class);
    /** 使用实际的分页和访问控制逻辑。 */
    private SupplyService supply;
    /** 同一秒有多于一段的批次。 */
    private static final LocalDateTime CREATED = LocalDateTime.of(2026, 12, 31, 9, 0);

    /** 释放当前用户身份。 */
    @AfterEach
    void clearSession() {
        RequestUtil.remove();
    }

    /** 执行流程：准备已授权物料 -> 建立分页映射 -> 使用真实领料查询和模拟持久层。 */
    @BeforeEach
    void initialize() {
        var mapper = new MapperBuilderAssistant(new MybatisConfiguration(), "cooperation-lots");
        TableInfoHelper.initTableInfo(mapper, SupplyRecord.class);
        TableInfoHelper.initTableInfo(mapper, MaterialItemEntity.class);
        var resolver = mock(DataScopeResolver.class);
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of()));
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canView("materialAccessory", "code")).thenReturn(false);
        // 同一面料可从当前仓库分批领用，测试不需要真实物料资料。
        var items = mock(MaterialItemDao.class);
        var item = new MaterialItemEntity();
        item.setId(41L);
        item.setAccessoryFlag(false);
        doReturn(new Page<MaterialItemEntity>().setRecords(List.of(item))).when(items).selectPage(any(), any());
        supply = new SupplyService(dao, null, fields, null, new DataScopeOperations(resolver), resolver,
                null, null, null, null, null, items, null, null, null);
    }

    /**
     * 执行流程：按同一创建时间和主键倒序构造批次 -> 限定每段读取量 -> 保存实际查询条件。
     * @param size 仓库内同物料的原始候选数
     */
    private void warehouse(int size) {
        var rows = IntStream.range(0, size).mapToObj(i -> {
            var row = new SupplyRecord();
            row.id = 500L - i;
            row.kind = "Inbound";
            row.materialId = 41L;
            row.purchaseId = i < 100 ? 71L : null;
            row.batch = "J-" + row.id;
            row.setCreateTime(CREATED);
            return row;
        }).toList();
        doAnswer(call -> {
            Page<SupplyRecord> page = call.getArgument(0);
            assertEquals(1, page.getCurrent());
            assertEquals(100, page.getSize());
            assertFalse(page.searchCount());
            int start = queries.size() * 100;
            queries.add(call.getArgument(1));
            return page.setRecords(rows.subList(start, Math.min(start + 100, size)));
        }).when(dao).selectPage(any(), any());
    }

    /** 前一百批专供其他原料时，应继续读取同秒下一条可用批次。 */
    @Test
    void firstHundredBelongToAnotherMaterialOrder() {
        warehouse(101);
        var documents = mock(CooperationDocumentDao.class);
        var bound = new OrderLineEntity();
        bound.setId(71L);
        bound.setProcessingLineId(9L);
        when(documents.boundPurchases(Set.of(71L))).thenReturn(List.of(bound));
        when(fields.canView("supplyInbound", "available")).thenReturn(false);
        var stock = new CooperationStock(documents, null, supply, dao, fields, null, null, null);
        var options = stock.options(CooperationKind.fabricissue, "J-", 31L, 41L, 8L, 77L);
        assertEquals(List.of(Map.of("value", "400", "label", "J-400")), options);
        assertEquals(2, queries.size());
        // 以最后一个未入选的真实批次续读，时间相同时使用严格小于的主键条件。
        var second = queries.getLast();
        var sql = second.getSqlSegment();
        assertTrue(sql.contains("warehouse_id") && sql.contains("material_id") && sql.contains("ORDER BY"));
        assertTrue(sql.contains("create_time <") && sql.contains("id <") && sql.contains(" OR "));
        assertTrue(second.getParamNameValuePairs().containsValue(CREATED));
        assertTrue(second.getParamNameValuePairs().containsValue(401L));
        verify(documents).boundPurchases(Set.of(71L));
    }

    /** 第一段只剔除一条，第二段只计算一条，达到上限后不再往后读。 */
    @Test
    void stopsAtHundredOptionsAndDoesNotProjectExtraRows() {
        warehouse(300);
        var projected = new ArrayList<Long>();
        var options = supply.cooperationLots(MaterialArchive.FABRIC, 31L, 41L, null,
                rows -> rows.stream().filter(row -> row.id != 500L).map(row -> {
                    projected.add(row.id);
                    return Map.of("value", row.id.toString());
                }));
        assertEquals(100, options.size());
        assertEquals(100, projected.size());
        assertEquals("499", options.getFirst().get("value"));
        assertEquals("400", options.getLast().get("value"));
        assertEquals(2, queries.size());
    }

    /** 恰好一整段但无可用批次时只追加一次空查询，撤权后不再查批次或来源。 */
    @Test
    void exhaustedAndDeniedRequestsCannotExpandScope() {
        warehouse(100);
        assertTrue(supply.cooperationLots(MaterialArchive.FABRIC, 31L, 41L, null, rows -> Stream.empty()).isEmpty());
        assertEquals(2, queries.size());
        when(fields.canView("supplyInbound", "batch")).thenReturn(false);
        assertTrue(supply.cooperationLots(MaterialArchive.FABRIC, 31L, 41L, null, rows -> {
            throw new AssertionError("失权后不得计算选项");
        }).isEmpty());
        assertEquals(2, queries.size());
    }
}
