package com.diluxue.diplus.boot.module.business.partner.accountchange.service.impl;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.partner.account.domain.entity.PartnerAccountEntity;
import com.diluxue.diplus.boot.module.business.partner.accountchange.domain.entity.PartnerAccountChangeEntity;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.boot.module.business.partner.account.dao.PartnerAccountDao;
import com.diluxue.diplus.boot.module.business.partner.account.domain.dto.PartnerAccountUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.account.service.PartnerAccountService;
import com.diluxue.diplus.boot.module.business.partner.accountchange.domain.dto.PartnerAccountChangeUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import java.util.List;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

/** 账户变更审核与撤审的方向和归一化校验。 */
class PartnerAccountChangeTest {
    /** 账号移除分隔符，保留前导零。 */
    @Test
    void rejectCosmeticOrEmptyChange() {
        var row = new PartnerAccountChangeEntity();
        row.setBeforePayee("示例");
        row.setPayee(" 示例 ");
        row.setBeforeBankAccount("001");
        row.setBankAccount(" 0 0-1 ");
        assertThrows(BusinessException.class, () -> PartnerAccountChangeServiceImpl.normalize(row));
        row.setBankAccount(" - ");
        assertThrows(BusinessException.class, () -> PartnerAccountChangeServiceImpl.normalize(row));
        row.setBankAccount(" 0-02 ");
        PartnerAccountChangeServiceImpl.normalize(row);
        assertEquals("002", row.getBankAccount());
    }

    /** 账户必须和对应方向的两项原值完全一致。 */
    @Test
    void rejectReverseAfterExternalChange() {
        var row = new PartnerAccountChangeEntity();
        row.setBeforePayee("甲");
        row.setBeforeBankAccount("001");
        row.setPayee("乙");
        row.setBankAccount("002");
        var current = new PartnerAccountEntity();
        current.setPayee("甲");
        current.setBankAccount("001");
        assertTrue(PartnerAccountChangeServiceImpl.matchesSource(row, current, true));
        assertFalse(PartnerAccountChangeServiceImpl.matchesSource(row, current, false));
        current.setPayee("乙");
        current.setBankAccount("002");
        assertFalse(PartnerAccountChangeServiceImpl.matchesSource(row, current, true));
        assertTrue(PartnerAccountChangeServiceImpl.matchesSource(row, current, false));
        current.setBankAccount("003");
        assertFalse(PartnerAccountChangeServiceImpl.matchesSource(row, current, false));
    }

    /** 模拟真实账户服务边界，正向仅改新值，逆向恢复原值。 */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @SuppressWarnings("unchecked")
    void verifyPostingAndReversal(boolean approve) {
        // 仅初始化 MP 列缓存，不创建数据库连接。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "test"), PartnerAccountChangeEntity.class);
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        // 走真实范围组件，确保加锁时仍保留创建人条件。
        var resolver = mock(DataScopeResolver.class);
        when(resolver.resolve(DataScopeTypeEnum.PARTNER_ACCOUNT_CHANGE))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 42L, List.of()));
        var scopes = new DataScopeOperations(resolver);
        var archives = mock(PartnerArchiveService.class);
        when(archives.canReference(PartnerArchiveEnum.SUPPLIER)).thenReturn(true);
        var archive = new PartnerArchiveEntity();
        archive.setVersion(5);
        when(archives.lock(PartnerArchiveEnum.SUPPLIER, 9L, null)).thenReturn(archive);
        when(archives.lockExtensionVersion(PartnerArchiveEnum.SUPPLIER, 9L, null)).thenReturn(11);
        var accounts = mock(PartnerAccountService.class);
        var dao = mock(PartnerAccountDao.class);
        var files = mock(FileService.class);
        var image = new FileVO();
        image.setFolderType(FileFolderTypeEnum.COMMON.getValue());
        image.setFileType("png");
        when(files.getFileListByIds(List.of(4L))).thenReturn(List.of(image));
        // 绑定定位及版本，模拟账户服务内部版本递增。
        var row = new PartnerAccountChangeEntity();
        row.setId(8L);
        row.setArchiveId(9L);
        row.setSupplier(true);
        row.setApproved(!approve);
        row.setImageId(4L);
        row.setVersion(2);
        row.setAccountId(7L);
        row.setAccountVersion(3);
        row.setBeforePayee("甲");
        row.setBeforeBankAccount("001");
        row.setPayee("乙");
        row.setBankAccount("002");
        var current = new PartnerAccountEntity();
        current.setId(7L);
        current.setVersion(3);
        current.setExternalSync(0);
        current.setPayee(approve ? "甲" : "乙");
        current.setBankAccount(approve ? "001" : "002");
        var result = new PartnerAccountEntity();
        result.setVersion(4);
        result.setPayee(approve ? "乙" : "甲");
        result.setBankAccount(approve ? "002" : "001");
        when(dao.lockRows(9L, List.of(7L))).thenReturn(List.of(current), List.of(result));
        var service = spy(new PartnerAccountChangeServiceImpl(fields, null, null, null, null, scopes, archives, accounts, dao, files));
        // 检验送达查询执行边界的受控账户条件和写锁。
        doAnswer(call -> {
            var sql = call.getArgument(0, Wrapper.class).getCustomSqlSegment();
            assertTrue(sql.contains("create_by") && sql.contains("partner_account") && sql.endsWith("FOR UPDATE"), sql);
            return row;
        }).when(service).getOne(any(Wrapper.class));
        doReturn(true).when(service).update(any(PartnerAccountChangeEntity.class), any(Wrapper.class));
        var action = new PartnerAccountChangeUpdateDTO.Action();
        action.setId(8L);
        action.setVersion(2);
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            // 状态方向颠倒时不得触达原账户更新。
            if (approve) assertThrows(BusinessException.class, () -> service.revoke(action));
            else assertThrows(BusinessException.class, () -> service.approve(action));
            verifyNoInteractions(accounts);
            if (approve) service.approve(action);
            else service.revoke(action);
            var saved = ArgumentCaptor.forClass(PartnerAccountUpdateDTO.class);
            verify(accounts).update(eq(PartnerArchiveEnum.SUPPLIER), saved.capture());
            assertEquals(5, saved.getValue().getVersion());
            assertEquals(11, saved.getValue().getExtensionVersion());
            var target = saved.getValue().getRows().get(0);
            assertEquals(7L, target.getId());
            assertEquals(3, target.getVersion());
            assertEquals(result.getPayee(), target.getPayee());
            assertEquals(result.getBankAccount(), target.getBankAccount());
            verify(fields).requireEdit("partnerAccount", "payee");
            verify(fields).requireEdit("partnerAccount", "bankAccount");
        } finally {
            RequestUtil.remove();
        }
    }
}
