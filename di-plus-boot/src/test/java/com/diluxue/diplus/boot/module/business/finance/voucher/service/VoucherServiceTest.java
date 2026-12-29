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
import java.util.Collections;
import static org.mockito.Mockito.*;
import com.diluxue.diplus.boot.module.business.finance.voucher.domain.entity.VoucherLine;
import com.diluxue.diplus.boot.module.business.finance.voucher.domain.entity.VoucherSourceEntity;
import com.diluxue.diplus.boot.module.business.finance.voucher.domain.entity.VoucherEntity;
import com.diluxue.diplus.boot.module.business.finance.voucher.dao.VoucherSourceDao;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.Test;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceDocument;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceKind;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceService;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import org.springframework.test.util.ReflectionTestUtils;
import java.time.LocalDate;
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
        var service = new VoucherService(dao,null,null,config,null,null,null,null,null,null,null,null);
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

    /** 将有向本币原价与调价后金额传入模板生成。 */
    private VoucherSourceEntity source(String amount, String before) {
        var row = new VoucherSourceEntity();
        row.amount = new BigDecimal(amount);
        row.originalAmount = before == null ? null : new BigDecimal(before);
        return row;
    }

    /** 两张原单折扣与涨价方向不同 -> 每组自平 -> 不净额相抵，保留大额精度。 */
    @Test void derivesSignedAdjustmentsForEveryOrigin() {
        var config = new VoucherEntity();
        config.debitId = 1L;
        config.creditId = 2L;
        config.adjustmentId = 3L;
        var rows = VoucherService.entries(config,List.of(
                source("9007199254740993.01","9007199254740993.02"),source("5.00","4.80")));
        assertEquals(List.of(1L,3L,2L,1L,3L,2L),rows.stream().map(VoucherUpdateDTO.Line::subjectId).toList());
        assertEquals(new BigDecimal("0.01"),rows.get(1).credit());
        assertEquals(new BigDecimal("0.20"),rows.get(4).debit());
        assertEquals(new BigDecimal("9007199254740993.01"),rows.get(2).credit());
        assertEquals(new BigDecimal("5.00"),rows.getLast().credit());
        var negative = VoucherService.entries(config,List.of(source("-3.60",null),source("2.00","2.00")));
        assertEquals(List.of(2L,1L,1L,2L),negative.stream().map(VoucherUpdateDTO.Line::subjectId).toList());
        assertEquals(new BigDecimal("3.60"),negative.getFirst().debit());
        assertThrows(BusinessException.class,() -> VoucherService.entries(config,
                Collections.nCopies(67,source("2.10","2.00"))));
    }

    /** 构造只包含选单定位字段的制证请求，不模拟记录类的空值。 */
    private VoucherUpdateDTO select(Long id, Integer version, List<VoucherUpdateDTO.Source> sources) {
        return new VoucherUpdateDTO(null,null,null,null,null,null,null,1L,0,id,version,
                null,null,null,null,null,sources,null);
    }

    /** 兼容原接口并确保锁序 -> 单选多选混用、重复主键一律拒绝。 */
    @Test void selectsSourcesInDeterministicOrder() {
        var first = new VoucherUpdateDTO.Source(2L,0);
        var second = new VoucherUpdateDTO.Source(5L,3);
        assertEquals(List.of(first,second),VoucherService.orderedSources(select(null,null,List.of(second,first))));
        assertThrows(BusinessException.class,() -> VoucherService.orderedSources(select(null,null,List.of(first,first))));
        assertThrows(BusinessException.class,() -> VoucherService.orderedSources(select(5L,3,List.of(first))));
        assertEquals(List.of(second),VoucherService.orderedSources(select(5L,3,null)));
    }

    /** 在不连接数据库时登记 MyBatis-Plus 查询所需的列信息 -> 避免覆盖应用已有映射。 */
    private void ensureColumns() {
        var builder = new MapperBuilderAssistant(new MybatisConfiguration(),"voucher");
        for (var type : List.of(VoucherEntity.class,VoucherSourceEntity.class,SupplyRecord.class)) {
            if (TableInfoHelper.getTableInfo(type) == null) TableInfoHelper.initTableInfo(builder,type);
        }
    }

    /** 多选按稳定顺序锁定 -> 第二张来源跨日、过期或失权时整张拒绝，不能先发号写入第一张。 */
    @Test void secondOriginMustBeVisibleCurrentAndOnTheSameDay() {
        ensureColumns();
        // 用实际的制证入口，模拟受控的科目、模板及来源服务。
        var dao = mock(VoucherDao.class);
        var links = mock(VoucherSourceDao.class);
        var supply = mock(SupplyDao.class);
        var fields = mock(FieldAccess.class);
        var scope = mock(DataScopeResolver.class);
        var numbers = mock(BizNoUtil.class);
        var service = new VoucherService(dao,null,links,null,supply,fields,scope,null,numbers,null,null,null);
        var finance = mock(FinanceService.class);
        ReflectionTestUtils.setField(service,"finance",finance);
        var actor = mock(RequestUser.class);
        when(actor.getAdministratorFlag()).thenReturn(true);
        when(actor.getDepartmentId()).thenReturn(5L);
        when(scope.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL,5L,List.of()));
        when(fields.canView(anyString(),anyString())).thenReturn(true);
        when(fields.canEdit(anyString(),anyString())).thenReturn(true);
        // 已启用的应付模板依赖有效账套和两项审核科目。
        var config = new VoucherEntity();
        config.id = 1L;
        config.status = ENABLED.name();
        config.version = 0;
        config.sourceType = FinanceKind.payablestatement.name();
        config.bookId = 4L;
        config.debitId = 10L;
        config.creditId = 11L;
        var account = new VoucherEntity();
        account.status = ENABLED.name();
        when(dao.lock(anyString(),anyLong(),isNull())).thenReturn(1L);
        when(dao.selectOne(any())).thenReturn(config,account,config,account,config,account);
        var debit = new SupplyRecord();
        debit.id = 10L;
        var credit = new SupplyRecord();
        credit.id = 11L;
        when(supply.lock(anyLong())).thenReturn(1L);
        when(supply.selectList(any())).thenReturn(List.of(debit,credit));
        // 刻意反向选单，确保先锁定主键较小的原单。
        var request = select(null,null,List.of(new VoucherUpdateDTO.Source(5L,3),new VoucherUpdateDTO.Source(2L,0)));
        var first = new FinanceDocument();
        first.version = 0;
        first.date = LocalDate.of(2026,12,29);
        first.baseAmount = BigDecimal.ONE;
        var last = new FinanceDocument();
        last.version = 3;
        last.date = first.date.plusDays(1);
        last.baseAmount = BigDecimal.TEN;
        when(finance.voucherSource(FinanceKind.payablestatement,2L,true,false,false)).thenReturn(first);
        when(finance.voucherSource(FinanceKind.payablestatement,5L,true,false,false))
                .thenReturn(last,last).thenThrow(new BusinessException(UserErrorCode.NO_PERMISSION));
        RequestUtil.setRequestUser(actor);
        RequestUtil.setPermissionSource(UserPermission::new);
        try {
            assertThrows(BusinessException.class,() -> service.save(voucher,"generate",request));
            last.date = first.date;
            last.version = 4;
            assertThrows(BusinessException.class,() -> service.save(voucher,"generate",request));
            assertThrows(BusinessException.class,() -> service.save(voucher,"generate",request));
            var order = inOrder(finance);
            for (int attempt = 0; attempt < 3; attempt++) {
                order.verify(finance).voucherSource(FinanceKind.payablestatement,2L,true,false,false);
                order.verify(finance).voucherSource(FinanceKind.payablestatement,5L,true,false,false);
            }
            verifyNoInteractions(links,numbers);
            verify(dao,never()).insert(any(VoucherEntity.class));
        } finally {
            RequestUtil.remove();
        }
    }

    /** 表头没有命中时仍拦截其他合并来源 -> 释放后允许原单冲销。 */
    @Test void reverseRequiresAllSourceReservationsReleased() {
        ensureColumns();
        var dao = mock(VoucherDao.class);
        var links = mock(VoucherSourceDao.class);
        var service = new VoucherService(dao,null,links,null,null,null,null,null,null,null,null,null);
        when(links.exists(any(Wrapper.class))).thenReturn(true,false);
        assertThrows(BusinessException.class,() -> service.requireReleased(77L));
        assertDoesNotThrow(() -> service.requireReleased(77L));
        verify(links,times(2)).exists(any(Wrapper.class));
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
