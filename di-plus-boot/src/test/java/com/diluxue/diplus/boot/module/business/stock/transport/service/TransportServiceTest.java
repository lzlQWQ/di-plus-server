package com.diluxue.diplus.boot.module.business.stock.transport.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.stock.transport.controller.admin.TransportController;
import com.diluxue.diplus.boot.module.business.stock.transport.dao.TransportLineDao;
import com.diluxue.diplus.boot.module.business.stock.transport.domain.entity.TransportLine;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import com.diluxue.diplus.boot.module.business.stock.transport.service.TransportService.Kind;
import com.diluxue.diplus.boot.module.business.stock.transport.service.TransportService.State;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import cn.dev33.satoken.annotation.SaCheckPermission;
import java.math.BigDecimal;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.GetMapping;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 装运业务不调用仓库及外部设备的定向回归。
 * @author DiPlus
 * @since 2026/12/29
 */
class TransportServiceTest {
    /** 逻辑删除后重加必须按同单、同源、同版本恢复，禁止覆盖历史创建信息。 */
    @Test
    void restoreDeletedSourceOnly() throws Exception {
        var config = new Configuration();
        var path = "/mapper/business/stock/transport/TransportLineDao.xml";
        try (var stream = getClass().getResourceAsStream(path)) {
            assertNotNull(stream);
            new XMLMapperBuilder(stream, config, path, config.getSqlFragments()).parse();
        }
        var statement = config.getMappedStatement(TransportLineDao.class.getName() + ".restore");
        var sql = statement.getBoundSql(java.util.Map.of("row", new TransportLine())).getSql();
        for (var key : java.util.List.of("transport_id", "source_type", "source_id", "version")) {
            assertTrue(sql.contains("AND " + key + " = ?"));
        }
        assertTrue(sql.contains("AND deleted = 1"));
        assertTrue(sql.contains("version = version + 1"));
        assertFalse(sql.contains("create_by"));
        assertFalse(sql.contains("create_time"));
    }

    /** 同一行逐箱取整 -> 检查尾箱、非法容量、分数和超限。 */
    @Test
    void wholePiecesOnly() {
        assertEquals(3, TransportService.boxes(new BigDecimal("21.000000"), 10));
        assertEquals(2, TransportService.boxes(BigDecimal.TEN, 5));
        assertNull(TransportService.boxes(new BigDecimal("0.5"), null));
        assertThrows(BusinessException.class, () -> TransportService.boxes(BigDecimal.ONE, 0));
        assertThrows(BusinessException.class, () -> TransportService.boxes(new BigDecimal("1.00001"), 10));
        assertThrows(BusinessException.class, () -> TransportService.boxes(new BigDecimal("3000000000"), 1));
    }

    /** 任务来源互斥 -> 提交、派工、完结及逆向只能逐级进行。 */
    @Test
    void dispatchRequiresApprovalAndAssignment() {
        assertEquals(State.SUBMITTED, TransportService.next(Kind.DISPATCH, State.DRAFT, "submit"));
        assertEquals(State.APPROVED, TransportService.next(Kind.DISPATCH, State.SUBMITTED, "approve"));
        assertEquals(State.ASSIGNED, TransportService.next(Kind.DISPATCH, State.APPROVED, "dispatch"));
        assertEquals(State.FINISHED, TransportService.next(Kind.DISPATCH, State.ASSIGNED, "finish"));
        assertEquals(State.ASSIGNED, TransportService.next(Kind.DISPATCH, State.FINISHED, "reopen"));
        assertEquals(State.APPROVED, TransportService.next(Kind.DISPATCH, State.ASSIGNED, "recall"));
        assertThrows(BusinessException.class, () -> TransportService.next(Kind.DISPATCH, State.APPROVED, "finish"));
        assertThrows(BusinessException.class, () -> TransportService.next(Kind.CABINET, State.APPROVED, "dispatch"));
    }

    /** 转单后不能重复转或直接撤审 -> 先撤转再撤审。 */
    @Test
    void receiptConversionCannotReplay() {
        assertEquals(State.CONVERTED, TransportService.next(Kind.INBOUND, State.APPROVED, "convert"));
        assertThrows(BusinessException.class, () -> TransportService.next(Kind.INBOUND, State.CONVERTED, "convert"));
        assertThrows(BusinessException.class, () -> TransportService.next(Kind.INBOUND, State.CONVERTED, "unapprove"));
        assertEquals(State.APPROVED, TransportService.next(Kind.INBOUND, State.CONVERTED, "cancelConversion"));
        assertEquals(State.SUBMITTED, TransportService.next(Kind.INBOUND, State.APPROVED, "unapprove"));
        assertEquals(State.DRAFT, TransportService.next(Kind.INBOUND, State.SUBMITTED, "withdraw"));
        assertEquals(State.VOID, TransportService.next(Kind.INBOUND, State.DRAFT, "void"));
        assertThrows(BusinessException.class, () -> TransportService.next(Kind.AIR, State.VOID, "submit"));
        assertThrows(BusinessException.class, () -> TransportService.next(Kind.BOOKING, State.APPROVED, "convert"));
    }

    /** 数量精度及标识长度在绑定前保持文本 -> 按白名单转换。 */
    @Test
    void numbersRemainExact() {
        assertEquals(9007199254740993L, TransportService.parse("sourceId", "9007199254740993"));
        assertEquals(new BigDecimal("123456789123.000001"), TransportService.parse("quantity", "123456789123.000001"));
        assertThrows(BusinessException.class, () -> TransportService.parse("quantity", "1.1234567"));
        assertThrows(BusinessException.class, () -> TransportService.parse("sourceId", "0"));
        assertThrows(BusinessException.class, () -> TransportService.parse("kind", "PURCHASE"));
        assertThrows(BusinessException.class, () -> TransportService.parse("date", "2026-02-29"));
    }

    /** 反射核查所有入口受查询授权保护 -> 任何写入必须具有独立权限及防重复提交。 */
    @Test
    void controllerDoesNotInheritWriteFromQuery() {
        for (var method : TransportController.class.getDeclaredMethods()) {
            var permissions = method.getAnnotation(SaCheckPermission.class);
            assertNotNull(permissions, method.getName());
            assertTrue(Arrays.asList(permissions.value()).contains("stock:transport:query"));
            if (method.isAnnotationPresent(GetMapping.class)) continue;
            assertTrue(permissions.value().length >= 2);
            assertTrue(method.isAnnotationPresent(RepeatSubmit.class));
        }
    }
}
