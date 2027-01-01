package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService.Field;
import com.diluxue.diplus.boot.module.system.design.PageDesignService.Kind;
import com.diluxue.diplus.boot.module.system.design.PageDesignService.Schema;
import com.diluxue.diplus.boot.module.system.design.PageDesignService.Visible;
import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.Map;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 合成两条已保存品牌记录，实际解析工作簿并走批改事务模板。仅观察事务委托，不连接数据库。
 * @author DiPlus
 * @since 2027/01/01
 */
class PageWorkbookRollbackTest {
    /** 模拟布局目录和逐行写入服务，保留实际的工作簿与批改实现。 */
    private final PageDesignService design = mock(PageDesignService.class);
    /** 布局在进入事务后按当前版本重读。 */
    private final PageDesignDao layouts = mock(PageDesignDao.class);
    /** 锁定、复查与推进业务版本的模拟持久层。 */
    private final PageRecordDao dao = mock(PageRecordDao.class);
    /** 仅给合成当前人授予当前模块的记录范围。 */
    private final DataScopeResolver scopes = mock(DataScopeResolver.class);
    /** 提供与真实服务一致的字段协作对象。 */
    private final FieldAccess fields = mock(FieldAccess.class);
    /** 记录 Spring 事务模板的最终决定。 */
    private final PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
    /** 一批只允许使用这一份事务上下文。 */
    private final TransactionStatus status = mock(TransactionStatus.class);
    /** 品牌主表没有原单来源专属处理器，不构造其他模块的业务服务。 */
    private final PageRecords records = new PageRecords(design, layouts, dao, fields, scopes,
            null, null, null, null, null, null, null, null, null, null, null, null, null, transactions);
    /** 使用正式解析、权限检查、主键排序及事务路径。 */
    private final PageWorkbook service = new PageWorkbook(records, fields);
    /** 两条合成行动态值不同，捕获错行映射。 */
    private final Map<String, List<String>> first = Map.of("ext_3", List.of("首行"));
    /** 第二行在失败用例中不得提交。 */
    private final Map<String, List<String>> second = Map.of("ext_3", List.of("次行"));

    /** 只赋予本次动态字段导入所需权限。 */
    @BeforeEach
    void setup() {
        // 使用临时请求对象调用真实动态字段权限入口。
        var user = mock(RequestUser.class);
        when(user.getUserId()).thenReturn(77L);
        RequestUtil.setRequestUser(user);
        // 当前人为普通用户，无管理员豁免。
        var grants = new UserPermission();
        grants.setPermissionList(List.of("product:brand:query", "product:brand:update", "product:brand:import"));
        RequestUtil.setPermissionSource(() -> grants);
        // 单列允许编辑，两个版本分别为业务版本 2 和布局版本 7。
        var field = new Visible(new Field("ext_3", "备注", Kind.TEXT, null, "record",
                true, true, true, false, true), true, true, List.of());
        when(design.schema("productBrand")).thenReturn(new Schema(7, List.of(field), List.of(), null));
        when(layouts.current("productBrand")).thenReturn(new PageDesignDao.Page("productBrand", 7, "{}"));
        when(scopes.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 77L, List.of()));
        when(transactions.getTransaction(any())).thenReturn(status);
        // 行键 11 总是先锁定和推进，行键 22 在不同测试中模拟记录冲突或持久层拒绝。
        when(dao.rows(any())).thenAnswer(invocation -> {
            // 真实批改查询必须按原模块范围加锁，每次精确读取一条。
            PageRecords.Query query = invocation.getArgument(0);
            assertTrue(query.lock());
            assertEquals("productBrand", query.module());
            // 读取到的当前业务版本和权限由锁后结果给出。
            var row = new PageRecords.Entry();
            row.setId(query.id());
            row.setVersion(2);
            row.setEditable(true);
            return List.of(row);
        });
        when(design.save("productBrand", 11L, first, false)).thenReturn(true);
        when(design.save("productBrand", 22L, second, false)).thenReturn(true);
        when(dao.touch(any(), eq(2), eq(77L))).thenReturn(1);
    }

    /** 创建真实单表 xlsx，按反主键顺序放入两行以验证服务端的锁顺序。 */
    private MockMultipartFile file(String id, String version, String revision) throws Exception {
        // 所有内容仅在内存中构造与解析。
        try (var book = new XSSFWorkbook(); var output = new ByteArrayOutputStream()) {
            // 保持导出模板固定列及动态列标题。
            var sheet = book.createSheet("维护");
            // 先写高主键行，服务排序后该行必须最后检查。
            var lines = List.of(
                    List.of("模块", "页面版本", "记录主键", "记录版本", "编码或单号", "名称", "备注 [ext_3]"),
                    List.of("productBrand", revision, id, version, "", "", "次行"),
                    List.of("productBrand", "7", "11", "2", "", "", "首行"));
            // 所有主键和版本均以文本写入，复用页面的工作簿格式。
            for (int index = 0; index < lines.size(); index++) {
                // 每行使用独立的单元格，防止重复引用。
                var row = sheet.createRow(index);
                for (int column = 0; column < lines.get(index).size(); column++) {
                    row.createCell(column).setCellValue(lines.get(index).get(column));
                }
            }
            book.write(output);
            return new MockMultipartFile("file", "demo.xlsx",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", output.toByteArray());
        }
    }

    /** 第一行已保存并推进版本，第二行记录过期时必须回滚同一事务。 */
    @Test
    void staleSecondRowRollsBackFirst() {
        assertThrows(BusinessException.class, () -> service.upload(PageModule.productBrand, file("22", "1", "7")));
        // 核对实际调用顺序而非只检查异常类型。
        var order = inOrder(transactions, dao, design);
        order.verify(transactions).getTransaction(any());
        order.verify(dao).rows(argThat(query -> query.id() == 11L));
        order.verify(design).save("productBrand", 11L, first, false);
        order.verify(dao).touch(argThat(query -> query.id() == 11L), eq(2), eq(77L));
        order.verify(dao).rows(argThat(query -> query.id() == 22L));
        order.verify(transactions).rollback(status);
        verify(design, never()).save(eq("productBrand"), eq(22L), any(), anyBoolean());
        verify(transactions, never()).commit(any());
    }

    /** 第二行动态值写过后才出现乐观锁冲突，同样必须整批回滚。 */
    @Test
    void failedSecondTouchRollsBackBoth() {
        // 使用 doReturn 避免配置模拟时与先前的宽匹配规则发生交叉调用。
        doReturn(0).when(dao).touch(argThat(query -> query.id() == 22L), eq(2), eq(77L));
        assertThrows(BusinessException.class, () -> service.upload(PageModule.productBrand, file("22", "2", "7")));
        // 第二行完成写值后才失败，能区分预检查与真正的中途回滚。
        var order = inOrder(design, dao, transactions);
        order.verify(design).save("productBrand", 11L, first, false);
        order.verify(dao).touch(argThat(query -> query.id() == 11L), eq(2), eq(77L));
        order.verify(design).save("productBrand", 22L, second, false);
        order.verify(dao).touch(argThat(query -> query.id() == 22L), eq(2), eq(77L));
        order.verify(transactions).rollback(status);
        verify(transactions, never()).commit(any());
    }

    /** 版本失效或重复业务行在第一次写值前拒绝。 */
    @Test
    void staleLayoutAndDuplicateStopBeforeWrites() {
        assertThrows(BusinessException.class, () -> service.upload(PageModule.productBrand, file("22", "2", "6")));
        assertThrows(BusinessException.class, () -> service.upload(PageModule.productBrand, file("11", "2", "7")));
        verifyNoInteractions(dao);
        verify(design, never()).save(anyString(), anyLong(), any(), anyBoolean());
        verify(transactions, times(2)).rollback(status);
        verify(transactions, never()).commit(any());
    }

    /** 功能对照证明合法的两条动态值仍各自写入且只提交一次。 */
    @Test
    void validRowsCommitOnce() throws Exception {
        assertEquals(2, service.upload(PageModule.productBrand, file("22", "2", "7")));
        verify(design).save("productBrand", 11L, first, false);
        verify(design).save("productBrand", 22L, second, false);
        verify(dao, times(2)).touch(any(), eq(2), eq(77L));
        verify(transactions).getTransaction(any());
        verify(transactions).commit(status);
        verify(transactions, never()).rollback(any());
    }

    /** 释放本测试使用的线程内用户与权限。 */
    @AfterEach
    void release() {
        RequestUtil.remove();
    }
}
