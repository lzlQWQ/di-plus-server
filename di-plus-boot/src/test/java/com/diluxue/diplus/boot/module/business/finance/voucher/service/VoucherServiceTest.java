package com.diluxue.diplus.boot.module.business.finance.voucher.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.finance.voucher.dao.VoucherDao;
import com.diluxue.diplus.boot.module.business.finance.voucher.domain.dto.VoucherUpdateDTO;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import java.io.IOException;
import java.util.Map;
import static org.mockito.Mockito.*;
import com.diluxue.diplus.boot.module.business.finance.voucher.domain.entity.VoucherLine;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static com.diluxue.diplus.boot.module.business.finance.voucher.service.VoucherKind.*;
import static com.diluxue.diplus.boot.module.business.finance.voucher.service.VoucherKind.State.*;

/** 纯业务测试，不访问服务和外部财务软件。 */
class VoucherServiceTest {
    /** 配置和模板锁按公司共享；凭证锁必须收敛创建人范围，缺失范围拒绝。 */
    @Test void voucherLockRespectsScope() throws IOException {
        var configuration = new Configuration();
        for (var file : List.of("FinanceDocumentDao","VoucherDao")) {
            var path = "mapper/business/finance/" + file + ".xml";
            try (var input = Resources.getResourceAsStream(path)) {
                new XMLMapperBuilder(input,configuration,path,configuration.getSqlFragments()).parse();
            }
        }
        var sql = configuration.getMappedStatement(VoucherDao.class.getName()+".lock");
        var self = new ResolvedDataScope(ResolvedDataScope.Kind.SELF,5L,List.of());
        assertTrue(sql.getBoundSql(Map.of("id",1L,"kind","voucher","dataScope",self)).getSql().contains("d.create_by"));
        assertTrue(sql.getBoundSql(Map.of("id",1L,"kind","voucher")).getSql().contains("1 = 0"));
        assertFalse(sql.getBoundSql(Map.of("id",1L,"kind","book")).getSql().contains("1 = 0"));
    }

    /** 开关关闭不产生访问；开关开启、缺制证权和无单项审核权均在锁单前拒绝。 */
    @Test void automationAndReviewCannotBorrowPermissions() {
        var config = mock(AutomationService.class);
        var dao = mock(VoucherDao.class);
        var service = new VoucherService(dao,null,config,null,null,null,null,null,null,null,null);
        var grants = new UserPermission();
        grants.setPermissionList(List.of("finance:voucher:query","finance:voucher:batchApprove"));
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> grants);
        try {
            when(config.get(VoucherPolicies.AUTO)).thenReturn(false,true);
            service.afterStatementApproval(18L,1);
            assertThrows(BusinessException.class,() -> service.afterStatementApproval(18L,1));
            var batch = new VoucherUpdateDTO.Batch(List.of(new VoucherUpdateDTO.Action(18L,1,null)));
            assertThrows(BusinessException.class,() -> service.batch("batchApprove",batch));
            verifyNoInteractions(dao);
        } finally {
            RequestUtil.remove();
        }
    }

    /** 公司初次配置不允许自动制证，拒绝数字替代布尔开关。 */
    @Test void automationStartsDisabled() {
        var key = VoucherPolicies.AUTO;
        assertEquals("false",key.defaultValue());
        assertEquals("accountCheckAutoWmsOutVoucher",key.code());
        assertEquals("ext_accountCheckAutoWmsOutVoucher",key.field());
        assertThrows(IllegalArgumentException.class,() -> key.parser().apply("1"));
    }

    /** 借贷两侧独立赋值，保持原始十进制精度。 */
    private VoucherLine line(String debit, String credit) {
        var row = new VoucherLine();
        row.subjectId = 1L;
        row.debit = new BigDecimal(debit);
        row.credit = new BigDecimal(credit);
        return row;
    }

    /** 多行精确求和 -> 借贷一致，可超过 JS 安全整数。 */
    @Test void exactBalance() {
        assertEquals(new BigDecimal("9007199254740993.30"),VoucherService.balance(List.of(
                line("9007199254740993.10","0"),line("0.20","0"),line("0","9007199254740993.30"))));
    }

    /** 非法方向或差一分 -> 拒绝整张凭证。 */
    @Test void rejectsUnbalancedOrInvalidLines() {
        for (var row : List.of(line("1","1"),line("0","0"),line("-1","0"),line("1.01","0"))) {
            assertThrows(BusinessException.class,() -> VoucherService.balance(List.of(row,line("0","1"))));
        }
    }

    /** 模拟拒绝 -> 重试 -> 撤回 -> 反审核 -> 作废。 */
    @Test void uploadIsReversibleAndRetryRequiresFailure() {
        assertEquals(FAILED,VoucherService.next(voucher,"APPROVED","upload",true));
        assertEquals(UPLOADED,VoucherService.next(voucher,"FAILED","retry",false));
        assertEquals(APPROVED,VoucherService.next(voucher,"UPLOADED","withdraw",false));
        assertEquals(DRAFT,VoucherService.next(voucher,"APPROVED","batchUnapprove",false));
        assertEquals(VOID,VoucherService.next(voucher,"DRAFT","void",false));
        for (var action : List.of("upload","retry","unapprove","void","batchApprove","disable")) {
            assertThrows(BusinessException.class,() -> VoucherService.next(voucher,"UPLOADED",action,false));
        }
        assertThrows(BusinessException.class,() -> VoucherService.next(book,"DRAFT","approve",false));
    }
}
