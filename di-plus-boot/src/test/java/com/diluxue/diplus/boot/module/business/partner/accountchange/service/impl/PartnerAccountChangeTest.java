package com.diluxue.diplus.boot.module.business.partner.accountchange.service.impl;

import java.math.BigDecimal;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.partner.account.domain.entity.PartnerAccountEntity;
import com.diluxue.diplus.boot.module.business.partner.accountchange.domain.entity.PartnerAccountChangeEntity;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.boot.module.business.partner.accountchange.dao.PartnerAccountChangeDao;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.Set;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.boot.module.business.partner.account.dao.PartnerAccountDao;
import com.diluxue.diplus.boot.module.business.partner.account.constant.PartnerAccountEnum;
import com.diluxue.diplus.boot.module.business.partner.account.domain.dto.PartnerAccountUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.account.service.PartnerAccountService;
import com.diluxue.diplus.boot.module.business.partner.accountchange.domain.dto.PartnerAccountChangeAddDTO;
import com.diluxue.diplus.boot.module.business.partner.accountchange.domain.dto.PartnerAccountChangeUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.partner.supplier.constant.ExternalSupplierMode;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.util.List;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

/** 账户变更审核与撤审的方向和归一化校验。 */
class PartnerAccountChangeTest {
    /** 拒绝缺少账户权限的空键请求，批量读取沿用原档与账户关联、只读范围，禁止查询账户内容。 */
    @Test
    @SuppressWarnings("unchecked")
    void referenceChecksAccountIdentityAndReadScopeWithoutLoadingAccountData() {
        // 只使用 MP 包装器和测试替身，不访问实际申请和账户。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "reference-account"),
                PartnerAccountChangeEntity.class);
        var resolver = mock(DataScopeResolver.class);
        when(resolver.read(DataScopeTypeEnum.PARTNER_ACCOUNT_CHANGE))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 35L, List.of()));
        var archives = mock(PartnerArchiveService.class);
        when(archives.canReference(PartnerArchiveEnum.SUPPLIER)).thenReturn(true);
        var dao = mock(PartnerAccountChangeDao.class);
        var service = new PartnerAccountChangeServiceImpl(null, null, null, null, null,
                new DataScopeOperations(resolver), archives, null, null, null);
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        // 真实范围组件确保请求只查当前用户权限内的供应商申请。
        var request = new PartnerAccountChangeEntity();
        request.setId(37L);
        when(dao.selectList(any(Wrapper.class))).thenAnswer(call -> {
            // 同时匹配供应商、账户归属与申请键，不允许读取账户号、户名等列。
            LambdaQueryWrapper<?> query = call.getArgument(0);
            assertEquals("id", query.getSqlSelect());
            var where = query.getSqlSegment();
            assertTrue(where.contains("create_by") && where.contains("supplier") && where.contains("b.deleted = 0")
                    && where.contains("a.deleted = 0") && where.contains("b.id = partner_account_change.account_id")
                    && where.contains("a.id = partner_account_change.archive_id"));
            assertEquals(Set.of(true, 35L, 37L, 38L), Set.copyOf(query.getParamNameValuePairs().values()));
            return List.of(request);
        });
        // 同一账号先缺账户权，补齐后只允许查询申请。
        var permission = new UserPermission();
        permission.setPermissionList(List.of("partner:accountChange:query"));
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> permission);
        try {
            assertEquals(Set.of(PageModule.partnerAccountChange), service.referenceModules());
            assertThrows(BusinessException.class, () -> service.referenceIds(PageModule.partnerAccountChange, List.of()));
            permission.setPermissionList(List.of("partner:accountChange:query", "partner:supplier:accountQuery"));
            assertTrue(service.referenceIds(PageModule.partnerAccountChange, List.of()).isEmpty());
            verifyNoInteractions(resolver, dao);
            // 只读授权一批一查，严禁降级成查账户或逐行读取申请。
            assertEquals(List.of(37L), service.referenceIds(PageModule.partnerAccountChange, List.of(37L, 38L)));
            verify(dao).selectList(any(Wrapper.class));
            verify(resolver).read(DataScopeTypeEnum.PARTNER_ACCOUNT_CHANGE);
        } finally {
            // 释放本次读取上下文。
            RequestUtil.remove();
        }
    }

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

    /**
     * 执行流程：启用的外部主档 -> 普通应用经账户或主档均不可代写 -> 本地缺权、停用和旧版本拦截 -> 仅建待审申请。
     */
    @Test
    void importedAccountRequiresValidScopeVersionAndReview() {
        // 给演练用户完整操作权以隔离来源、字段和状态校验。
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        when(user.getUserId()).thenReturn(42L);
        when(user.getDepartmentId()).thenReturn(41L);
        // 初始可读户名和账号，后面单独检查账号撤权。
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        // 档案获准维护物料，但没有采购资格。
        var archive = new PartnerArchiveEntity();
        archive.setExternalMode(ExternalSupplierMode.MATERIAL.getValue());
        archive.setStatus(PartnerArchiveEnum.STATUS_ENABLED);
        var archives = mock(PartnerArchiveService.class);
        when(archives.canReference(PartnerArchiveEnum.SUPPLIER)).thenReturn(true);
        when(archives.lock(PartnerArchiveEnum.SUPPLIER, 9L, null)).thenReturn(archive);
        // 账户及版本始终来自持久化行，创建申请不可直接覆盖。
        var account = new PartnerAccountEntity();
        account.setExternalSync(PartnerAccountEnum.EXTERNAL_SYNC_REMOTE);
        account.setPayee("变更前");
        account.setBankAccount("0001");
        account.setStatus(PartnerAccountEnum.STATUS_DISABLED);
        account.setBankName("示例银行");
        account.setAccountType(PartnerAccountEnum.ACCOUNT_TYPE_PUBLIC);
        account.setVersion(3);
        var dao = mock(PartnerAccountDao.class);
        when(dao.lockRows(9L, List.of(7L))).thenReturn(List.of(account));
        // 仅拟修改户名并附上传证明。
        var input = new PartnerAccountChangeAddDTO();
        input.setSupplier(true);
        input.setArchiveId(9L);
        input.setAccountId(7L);
        input.setAccountVersion(3);
        input.setPayee("变更后");
        input.setImageId(5L);
        input.setRemark("演练");
        when(fields.submitted(input, "payee")).thenReturn(true);
        // 凭据采用业务要求的私有文件类型。
        var image = new FileVO();
        image.setFolderType(FileFolderTypeEnum.PARTNER_ARCHIVE.getValue());
        image.setFileType("png");
        var files = mock(FileService.class);
        when(files.getFileListByIds(List.of(5L))).thenReturn(List.of(image));
        // 模拟持久化边界，核对批准前只创建申请，不直接写回原账号。
        var accounts = mock(PartnerAccountService.class);
        var service = spy(new PartnerAccountChangeServiceImpl(fields, mock(PageDesignService.class), null, mock(BizNoUtil.class),
                null, null, archives, accounts, dao, files));
        doAnswer(call -> {
            // 记录变更前后的必要值，未提交的账号必须保持不变。
            var row = call.getArgument(0, PartnerAccountChangeEntity.class);
            assertEquals("变更前", row.getBeforePayee());
            assertEquals("变更后", row.getPayee());
            assertEquals("0001", row.getBankAccount());
            assertEquals(3, row.getSourceVersion());
            assertFalse(row.getApproved());
            row.setId(17L);
            return true;
        }).when(service).save(any(PartnerAccountChangeEntity.class));
        // 在同一权限集合验证普通应用及本地管理端的差异。
        RequestUtil.setRequestUser(user);
        try {
            // 已通过路径授权的应用也不得对外部主档或外部账户创建申请。
            RequestUtil.setOpenRouteVerifier(key -> assertTrue(key.startsWith("GET /openapi/partner/supplier/")));
            RequestUtil.setOpenAccount(401L);
            assertThrows(BusinessException.class, () -> service.create(input));
            verifyNoInteractions(dao);
            archive.setExternalMode(null);
            assertThrows(BusinessException.class, () -> service.create(input));
            verify(dao).lockRows(9L, List.of(7L));
            // 切回本地，依次校验停用、敏感字段不可见和版本冲突。
            RequestUtil.setOpenAccount(null);
            archive.setExternalMode(ExternalSupplierMode.MATERIAL.getValue());
            archive.setStatus(PartnerArchiveEnum.STATUS_DISABLED);
            assertThrows(BusinessException.class, () -> service.create(input));
            archive.setStatus(PartnerArchiveEnum.STATUS_ENABLED);
            when(fields.canView("partnerAccount", "bankAccount")).thenReturn(false);
            assertThrows(BusinessException.class, () -> service.create(input));
            when(fields.canView("partnerAccount", "bankAccount")).thenReturn(true);
            input.setAccountVersion(2);
            assertThrows(BusinessException.class, () -> service.create(input));
            verify(service, never()).save(any(PartnerAccountChangeEntity.class));
            // 合法本地变更只保存待财务复核单，不能走新建采购单的资格校验。
            input.setAccountVersion(3);
            assertEquals("17", service.create(input));
            verify(archives, never()).referenceName(any(), anyLong());
            verify(archives).verifyBinding(5L, null, PartnerArchiveService.FIELD_IMAGE_FILE_ID_1);
            verifyNoInteractions(accounts);
        } finally {
            // 释放应用与操作人上下文。
            RequestUtil.remove();
        }
    }

    /**
     * 执行流程：分别锁定本地、外部账户 -> 拦截反向操作和自审 -> 审核只改差异，撤审还原原值。
     * @param approve 审核或撤审方向
     * @param imported 是否为外部来源的父档和账户
     */
    @ParameterizedTest
    @CsvSource({"true,false", "false,false", "true,true", "false,true"})
    @SuppressWarnings("unchecked")
    void verifyPostingAndReversal(boolean approve, boolean imported) {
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
        // 仅物料资格应允许本地维护已启用档案下的账户。
        archive.setStatus(PartnerArchiveEnum.STATUS_ENABLED);
        if (imported) archive.setExternalMode(ExternalSupplierMode.MATERIAL.getValue());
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
        // 比较两类来源的审批和撤审条件。
        current.setExternalSync(imported ? PartnerAccountEnum.EXTERNAL_SYNC_REMOTE : PartnerAccountEnum.EXTERNAL_SYNC_LOCAL);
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
        when(user.getUserId()).thenReturn(42L);
        RequestUtil.setRequestUser(user);
        try {
            // 状态方向颠倒时不得触达原账户更新。
            if (approve) assertThrows(BusinessException.class, () -> service.revoke(action));
            else assertThrows(BusinessException.class, () -> service.approve(action));
            verifyNoInteractions(accounts);
            if (approve) {
                row.setCreateBy(42L);
                assertThrows(BusinessException.class, () -> service.approve(action));
                verifyNoInteractions(accounts);
                row.setCreateBy(100L);
            }
            // 已有页面发起的外部账户申请，开放应用即使有下游路径授权也不能删除或代为复核。
            if (imported) {
                RequestUtil.setOpenRouteVerifier(key -> assertTrue(key.contains("/openapi/partner/")));
                RequestUtil.setOpenAccount(401L);
                if (approve) {
                    assertTrue(assertThrows(BusinessException.class, () -> service.delete(action)).getMessage().contains("开放应用"));
                    assertTrue(assertThrows(BusinessException.class, () -> service.approve(action)).getMessage().contains("开放应用"));
                } else {
                    assertTrue(assertThrows(BusinessException.class, () -> service.revoke(action)).getMessage().contains("开放应用"));
                }
                // 不得触碰账户更新或申请状态，切回本地后原版本仍可办理。
                verifyNoInteractions(accounts);
                verify(service, never()).update(any(PartnerAccountChangeEntity.class), any(Wrapper.class));
                RequestUtil.setOpenAccount(null);
            }
            if (approve) service.approve(action);
            else service.revoke(action);
            var saved = ArgumentCaptor.forClass(PartnerAccountUpdateDTO.class);
            verify(accounts).applyReview(eq(PartnerArchiveEnum.SUPPLIER), saved.capture(), isNull());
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

    /** 仅改税率 -> 保留户名和账号 -> 拦截源资料漂移、遮罩及非法票种。 */
    @Test
    void checkTaxOnlyRequest() {
        var row = new PartnerAccountChangeEntity();
        row.setSourceVersion(0);
        row.setBeforeBankName("甲行");
        row.setBankName("甲行");
        row.setBeforePayee("甲");
        row.setPayee("甲");
        row.setBeforeStatus(0);
        row.setStatus(0);
        row.setBeforeAccountType(1);
        row.setAccountType(1);
        row.setBeforeBankAccount("00012345");
        row.setBankAccount("00012345");
        row.setBeforeActualTaxRate(BigDecimal.ZERO);
        row.setActualTaxRate(new BigDecimal("0.0000"));
        assertThrows(BusinessException.class, () -> PartnerAccountChangeServiceImpl.normalize(row));
        row.setActualTaxRate(BigDecimal.TEN);
        PartnerAccountChangeServiceImpl.normalize(row);
        var current = new PartnerAccountEntity();
        current.setBankName("甲行");
        current.setPayee("甲");
        current.setStatus(0);
        current.setAccountType(1);
        current.setBankAccount("00012345");
        current.setActualTaxRate(new BigDecimal("0.00"));
        assertTrue(PartnerAccountChangeServiceImpl.matchesSource(row, current, true));
        current.setBankName("乙行");
        assertFalse(PartnerAccountChangeServiceImpl.matchesSource(row, current, true));
        row.setBankAccount("****2345");
        assertThrows(BusinessException.class, () -> PartnerAccountChangeServiceImpl.normalize(row));
        row.setBankAccount("00012345");
        row.setInvoiceType("OTHER");
        assertThrows(BusinessException.class, () -> PartnerAccountChangeServiceImpl.normalize(row));
    }
}
