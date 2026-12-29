package com.diluxue.diplus.boot.module.business.notice.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.notice.domain.dto.NoticeUpdateDTO.Allocation;
import com.diluxue.diplus.boot.module.business.notice.domain.entity.NoticeDocument;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import org.springframework.test.util.ReflectionTestUtils;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 领料申请拆批、强制复核、余料盘点及出库图片边界。
 *
 * @author DiPlus
 * @since 2026/12/29
 */
class NoticeIssuePlanTest {
    /** 原框有权 -> 复核批次身份 -> 切换来源或字段撤权时整框拒绝。 */
    @Test
    void validatesFrames() {
        var user=mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            var fields=mock(FieldAccess.class);
            when(fields.canView(anyString(),anyString())).thenReturn(true);
            var service=new NoticeService(null,null,null,null,null,null,fields,null,null,null,null,null,null);
            var stock=mock(StockService.class);
            ReflectionTestUtils.setField(service,"inventory",stock);
            var doc=new NoticeDocument();
            doc.warehouseId=2L;
            var picks=List.of(new Allocation(11L,22L,BigDecimal.ONE,null,null,null,null,"A001",null));
            when(stock.frameLots(StockKind.frame,2L,"A001")).thenReturn(List.of(Map.of("value","22")));
            ReflectionTestUtils.invokeMethod(service,"checkFrames",NoticeKind.accessory,doc,picks);
            // 同仓换框后原批次不再属于该框。
            when(stock.frameLots(StockKind.frame,2L,"A001")).thenReturn(List.of(Map.of("value","23")));
            assertThrows(BusinessException.class,()->ReflectionTestUtils.invokeMethod(service,"checkFrames",NoticeKind.accessory,doc,picks));
            assertThrows(BusinessException.class,()->ReflectionTestUtils.invokeMethod(service,"checkFrames",NoticeKind.fabric,doc,picks));
            when(fields.canView("stockFrame","barcode")).thenReturn(false);
            assertFalse(service.authorized(NoticeKind.accessory,"frameCode"));
        } finally {
            RequestUtil.remove();
        }
    }
    /** 两次拆批 -> 剩余加子单量仍等于原始申请量。 */
    @Test
    void conservesQuantity() {
        // 跨过浮点数安全精度边界，八位小数应保持原值。
        var original=new BigDecimal("9999999999999999.99999999");
        var first=new BigDecimal("0.00000001");
        var next=new BigDecimal("100.45");
        var left=NoticeService.remainder(NoticeService.remainder(original,first),next);
        assertEquals(original,left.add(first).add(next));
        // 最后一批不允许将原记录数量改为零。
        for (var invalid:List.of(BigDecimal.ZERO,BigDecimal.ONE.negate(),original,original.add(first))) {
            assertThrows(BusinessException.class,()->NoticeService.remainder(original,invalid));
        }
    }

    /** 逐步检查允许的起始状态 -> 不允许跳过审核配库或提前盘点。 */
    @Test
    void checksStage() {
        assertEquals("DRAFT",NoticeService.next("DRAFT","split"));
        assertEquals("VOID",NoticeService.next("APPROVED","undoSplit"));
        assertEquals("TRANSFERRED",NoticeService.next("APPROVED","autoIssue"));
        assertEquals("ALLOCATED",NoticeService.next("ALLOCATED","forceOut"));
        assertEquals("ALLOCATED",NoticeService.next("ALLOCATED","undoForce"));
        assertEquals("TRANSFERRED",NoticeService.next("ALLOCATED","forceReview"));
        assertEquals("TRANSFERRED",NoticeService.next("TRANSFERRED","countResidue"));
        assertThrows(BusinessException.class,()->NoticeService.next("ALLOCATED","undoSplit"));
        assertThrows(BusinessException.class,()->NoticeService.next("DRAFT","autoIssue"));
        assertThrows(BusinessException.class,()->NoticeService.next("APPROVED","forceReview"));
        assertThrows(BusinessException.class,()->NoticeService.next("ALLOCATED","countResidue"));
    }

    /** 验证文件边界 -> 拒绝重复、任意地址、超范围主键和超量。 */
    @Test
    void protectsImages() {
        assertEquals(List.of(1L,Long.MAX_VALUE),NoticeService.imageIds("1,9223372036854775807"));
        assertTrue(NoticeService.imageIds(null).isEmpty());
        for (var invalid:List.of("1,1","https://example.org","9223372036854775808","01","1,2,3,4,5,6,7,8,9,10")) {
            assertThrows(BusinessException.class,()->NoticeService.imageIds(invalid));
        }
    }
}
