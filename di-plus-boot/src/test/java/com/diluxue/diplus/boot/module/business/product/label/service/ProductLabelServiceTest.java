package com.diluxue.diplus.boot.module.business.product.label.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.product.label.domain.dto.ProductLabelUpdateDTO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import static org.mockito.Mockito.*;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.product.label.dao.ProductLabelLineDao;
import java.io.IOException;
import java.util.Map;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.product.label.domain.entity.ProductLabelEntity;
import com.diluxue.diplus.boot.module.business.product.label.domain.entity.ProductLabelLineEntity;
import com.diluxue.diplus.boot.module.business.product.label.service.ProductLabelService.Action;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Assertions;

/**
 * 无设备的打印单状态与数量测试。
 *
 * @author Codex
 * @since 2026/12/29
 */
class ProductLabelServiceTest {
    private final ProductLabelEntity doc = new ProductLabelEntity();
    private final ProductLabelLineEntity row = new ProductLabelLineEntity();

    ProductLabelServiceTest() {
        doc.setApproved(false);
        doc.setPrinted(false);
        doc.setPrintCount(0);
        row.setQuantity(3);
        row.setId(501L);
    }

    private void change(Action action) {
        ProductLabelService.transition(doc, action, List.of(row));
    }

    @Test
    void separateFirstAndRepeatedSimulation() {
        Assertions.assertThrows(BusinessException.class, () -> change(Action.PRINT));
        change(Action.APPROVE);
        Assertions.assertThrows(BusinessException.class, () -> change(Action.REPRINT));
        change(Action.PRINT);
        Assertions.assertThrows(BusinessException.class, () -> change(Action.PRINT));
        change(Action.REPRINT);
        Assertions.assertEquals(2, doc.getPrintCount());
        Assertions.assertEquals(3, row.getQuantity());
        Assertions.assertThrows(BusinessException.class, () -> change(Action.CLEAR));
        Assertions.assertThrows(BusinessException.class, () -> change(Action.REMOVE));
        change(Action.REVOKE);
        Assertions.assertFalse(doc.getPrinted());
        change(Action.APPROVE);
        change(Action.PRINT);
        Assertions.assertEquals(3, doc.getPrintCount());
    }

    /** 清空数量 -> 保留原行键 -> 验证审核被参数错误拒绝 -> 再次清量失败后仍可删除草稿。 */
    @Test
    void zeroKeepsIdentityAndBlocksApproval() {
        // 清量只更新打印份数，动态明细的关联行保持不变。
        change(Action.CLEAR);
        Assertions.assertEquals(501L, row.getId());
        Assertions.assertEquals(0, row.getQuantity());
        // 捕获真实业务校验异常，确保保留操作提示并明确返回参数错误码。
        var rejected = Assertions.assertThrows(BusinessException.class, () -> change(Action.APPROVE));
        Assertions.assertSame(UserErrorCode.PARAM_ERROR, rejected.getErrorCode());
        Assertions.assertEquals("没有需要打印的数量", rejected.getMessage());
        // 校验失败不改变审核状态，草稿仍允许删除。
        Assertions.assertThrows(BusinessException.class, () -> change(Action.CLEAR));
        change(Action.REMOVE);
        Assertions.assertTrue(doc.getDeleted());
    }

    /** 审核请求 -> 仅在写入范围内锁单 -> 旧版本拒绝进入标签明细。 */
    @Test
    @SuppressWarnings("unchecked")
    void lockLabelWithinOwnerScopeBeforeCheckingVersion() {
        // 使用真实 MP 列名及本人范围。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "label-lock"), ProductLabelEntity.class);
        var resolver = mock(DataScopeResolver.class);
        when(resolver.resolve(DataScopeTypeEnum.PRODUCT_LABEL))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 42L, List.of()));
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var service = spy(new ProductLabelService(null, new DataScopeOperations(resolver), resolver, fields, null, null, null, null));
        // 锁内读到更新版本时，动作不得继续。
        doc.setVersion(3);
        doReturn(doc).when(service).getOne(any(Wrapper.class));
        var input = new ProductLabelUpdateDTO();
        input.setId(1L);
        input.setVersion(2);
        Assertions.assertThrows(BusinessException.class, () -> service.change(input, Action.APPROVE));
        // 程序必须真正到达受控查询，不能仅因提前拒绝而使测试通过。
        verify(service).getOne(argThat(query -> query.getCustomSqlSegment().contains("create_by")
                && query.getCustomSqlSegment().endsWith("FOR UPDATE")));
    }

    /** 用正式映射离线绑定来源与品牌两个范围，确认未授权品牌不进入可打印集。 */
    @Test
    void boundSourceQuerySeparatesScopeAndBrand() throws IOException {
        var configuration = new MybatisConfiguration();
        for (var path : List.of("mapper/system/design/PageRecordDao.xml", "mapper/business/product/item/ProductItemDao.xml",
                "mapper/business/product/item/ProductSkuDao.xml", "mapper/business/product/label/ProductLabelLineDao.xml")) {
            try (var input = Resources.getResourceAsStream(path)) {
                new XMLMapperBuilder(input, configuration, path, configuration.getSqlFragments()).parse();
            }
        }
        var query = configuration.getMappedStatement(ProductLabelLineDao.class.getName() + ".sources", false);
        var own = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 42L, List.of())
                .withProductStage(ResolvedDataScope.ProductStage.DESIGN);
        var sql = query.getBoundSql(Map.of("ids", List.of(2L), "scope", own, "active", true, "lock", true))
                .getSql().replaceAll("\\s+", " ");
        Assertions.assertTrue(sql.contains("p.create_by = ?"));
        Assertions.assertTrue(sql.contains("p.design_flag = 1"), sql);
        Assertions.assertTrue(sql.contains("AND 1 = 0"));
        Assertions.assertTrue(sql.contains("barcode_approved_flag = 1"));
        Assertions.assertTrue(sql.contains("b.disabled_flag = 0"));
        Assertions.assertTrue(sql.contains("FOR SHARE"));
        var read = query.getBoundSql(Map.of("ids", List.of(2L), "scope", own, "active", false, "lock", false)).getSql();
        Assertions.assertFalse(read.contains("FOR SHARE"));
        Assertions.assertFalse(read.contains("product_brand"));
    }
}
