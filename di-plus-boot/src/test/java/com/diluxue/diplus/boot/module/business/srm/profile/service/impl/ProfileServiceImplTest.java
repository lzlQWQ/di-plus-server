package com.diluxue.diplus.boot.module.business.srm.profile.service.impl;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.vo.RelationVO;
import com.diluxue.diplus.boot.module.business.srm.relation.service.RelationService;
import com.diluxue.diplus.boot.module.business.srm.profile.constant.ProfileEnum.Action;
import com.diluxue.diplus.boot.module.business.srm.profile.constant.ProfileEnum.Stage;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.bo.ProfileSnapshot;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.dto.ProfileAddDTO;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.dto.ProfileAdmissionDTO;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.dto.ProfileUpdateDTO;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.entity.ProfileChangeEntity;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.vo.ProfileVO;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.vo.ProfileChangeVO;
import com.diluxue.diplus.boot.module.business.srm.rules.service.SrmRuleService;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.entity.PartnerSupplierEntity;
import com.diluxue.diplus.boot.module.business.partner.supplier.service.PartnerSupplierService;
import com.diluxue.diplus.boot.module.business.srm.profile.dao.ProfileDao;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.entity.ProfileEntity;
import com.diluxue.diplus.boot.module.business.srm.score.service.SrmScoreService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verifyNoInteractions;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

/**
 * 档案准入校验、字段授权隔离及真实节点路由。
 * @author DiPlus
 * @since 2026/12/29
 */
@ExtendWith(MockitoExtension.class)
class ProfileServiceImplTest {
    @Mock private SrmRuleService rules;
    @Mock private ProfileDao dao;
    @Mock private PartnerArchiveService archives;
    @Mock private PartnerSupplierService suppliers;
    @Mock private PageDesignService designs;
    @Mock private SrmScoreService scores;
    @Mock private RelationService relations;
    @Mock private FieldAccess fields;
    @Mock private UserService users;
    @InjectMocks private ProfileServiceImpl service;

    /** 构造同档或其他档案的组合，模拟分类调整及已解除的历史主项。 */
    private RelationVO category(long archiveId, long categoryId, String path, boolean enabled, boolean primary) {
        var row = new RelationVO();
        row.setArchiveId(archiveId);
        row.setCategoryId(categoryId);
        row.setCategoryPath(path);
        row.setEnabled(enabled);
        row.setPrimaryFlag(primary);
        return row;
    }

    /** 只展示有效同档组合，换主项后重新取数，路径顺序与主键对齐。 */
    @Test
    void detailUsesCurrentRelationsWithoutChangingAdmissionSnapshot() {
        var actor = mock(RequestUser.class);
        when(actor.getAdministratorFlag()).thenReturn(true);
        when(archives.canReference(PartnerArchiveEnum.SUPPLIER)).thenReturn(true);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var previous = category(44, 2, "B", true, true);
        var first = category(44, 1, "A", true, false);
        var rows = List.of(previous, first, category(44, 3, "C", false, true), category(45, 4, "D", true, true));
        when(relations.queryArchive(44L)).thenReturn(rows);
        RequestUtil.setRequestUser(actor);
        try {
            var snapshot = new ProfileVO();
            snapshot.setArchiveId(44L);
            ReflectionTestUtils.invokeMethod(service, "currentCategories", PartnerArchiveEnum.SUPPLIER, snapshot);
            assertEquals(List.of(1L, 2L), snapshot.getCategoryIds());
            assertEquals(List.of("A", "B"), snapshot.getCategoryPaths());
            assertEquals(2L, snapshot.getPrimaryCategoryId());
            assertEquals("B", snapshot.getPrimaryCategoryPath());
            previous.setPrimaryFlag(false);
            first.setPrimaryFlag(true);
            var detail = new ProfileVO();
            detail.setArchiveId(44L);
            ReflectionTestUtils.invokeMethod(service, "currentCategories", PartnerArchiveEnum.SUPPLIER, detail);
            assertEquals(1L, detail.getPrimaryCategoryId());
            assertEquals("A", detail.getPrimaryCategoryPath());
            assertEquals(2L, snapshot.getPrimaryCategoryId());
        } finally {
            RequestUtil.remove();
        }
    }

    /** 主要分类、组合来源和外部应用各自独立，不因有档案详情权而开放。 */
    @Test
    void currentCategoriesRespectSourceAndPrimaryPermissions() {
        var actor = mock(RequestUser.class);
        when(actor.getAdministratorFlag()).thenReturn(true);
        when(archives.canReference(PartnerArchiveEnum.FACTORY)).thenReturn(true);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canView("srmRelation", "primaryFlag")).thenReturn(false);
        when(relations.queryArchive(44L)).thenReturn(List.of(category(44, 5, "加工厂 / 印花", true, true)));
        RequestUtil.setRequestUser(actor);
        try {
            var detail = new ProfileVO();
            detail.setArchiveId(44L);
            ReflectionTestUtils.invokeMethod(service, "currentCategories", PartnerArchiveEnum.FACTORY, detail);
            assertEquals(List.of(5L), detail.getCategoryIds());
            assertNull(detail.getPrimaryCategoryId());
            assertNull(detail.getPrimaryCategoryPath());
            var hidden = new ProfileVO();
            hidden.setArchiveId(44L);
            RequestUtil.setOpenAccount(8L);
            ReflectionTestUtils.invokeMethod(service, "currentCategories", PartnerArchiveEnum.FACTORY, hidden);
            RequestUtil.setOpenAccount(null);
            when(fields.canView("srmRelation", "enabled")).thenReturn(false);
            ReflectionTestUtils.invokeMethod(service, "currentCategories", PartnerArchiveEnum.FACTORY, hidden);
            assertNull(hidden.getCategoryIds());
            assertNull(hidden.getCategoryPaths());
            verify(relations, times(1)).queryArchive(44L);
        } finally {
            RequestUtil.remove();
        }
    }

    /** 注册输入和输出 -> 验证创建、变更、审批分离。 */
    @Test
    void registerFields() {
        var access = new FieldAccess(ProfileVO.class, ProfileChangeVO.class, ProfileVO.CreateFields.class,
                ProfileChangeVO.CreateFields.class, ProfileAdmissionDTO.class, ProfileAddDTO.class, ProfileUpdateDTO.class);
        assertTrue(access.definition("srmProfileCreate", "invoiceAbility").editable());
        assertTrue(access.definition("srmProfile", "invoiceAbility").editable());
        assertTrue(access.definition("srmProfileChange", "opinion").editable());
        assertFalse(access.definition("srmProfileChange", "number").editable());
        assertFalse(access.definition("srmProfile", "transitCount").editable());
    }

    /** 旧档保留不改码 -> 新码检查长度、空白和禁用符号。 */
    @Test
    void admissionCode() {
        assertDoesNotThrow(() -> ProfileServiceImpl.validateCode("A".repeat(60)));
        assertDoesNotThrow(() -> ProfileServiceImpl.validateCode(null));
        for (var code : List.of("a".repeat(61), " abc", "a ", "a/b", "a*", "a?", "~a")) {
            assertThrows(BusinessException.class, () -> ProfileServiceImpl.validateCode(code));
        }
    }

    /** 先核角色 -> 原材料类型按原始持久化编码解释。 */
    @Test
    void supplierKinds() {
        assertEquals("FABRIC", ProfileServiceImpl.supply(1, 1));
        assertEquals("TRIM", ProfileServiceImpl.supply(1, 2));
        assertEquals("BOTH", ProfileServiceImpl.supply(1, 3));
        assertEquals("FACTORY", ProfileServiceImpl.supply(2, null));
        assertNull(ProfileServiceImpl.supply(1, 0));
    }

    /** 三态逐一通过 -> 历史默认 0 与未知取值均不得直接落档。 */
    @Test
    void invoiceStates() {
        var data = new ProfileSnapshot();
        data.setSupplyType("BOTH");
        for (var state : List.of("UNKNOWN", "NO", "YES")) {
            data.setInvoiceAbility(state);
            assertDoesNotThrow(() -> ProfileServiceImpl.validateProfile(data));
        }
        data.setInvoiceAbility("0");
        assertThrows(BusinessException.class, () -> ProfileServiceImpl.validateProfile(data));
    }

    /** 百分点边界含零和一百 -> 超出及小数位过长拒绝。 */
    @Test
    void taxes() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var request = new ProfileAdmissionDTO();
            request.setAction(Action.ADMIT);
            request.setArchiveType(1);
            request.setReason("开拓供货分类");
            request.setActualRate(BigDecimal.ZERO);
            request.setInvoiceRate(new BigDecimal("100.0000"));
            assertTrue(factory.getValidator().validate(request).isEmpty());
            request.setActualRate(new BigDecimal("-0.1"));
            request.setInvoiceRate(new BigDecimal("100.1"));
            assertEquals(2, factory.getValidator().validate(request).size());
        }
    }

    /** 网址凭证、协议和空主机 -> 仅有效 HTTP(S) 网站可用。 */
    @Test
    void websiteAndFactoryCraft() {
        var data = new ProfileSnapshot();
        data.setInvoiceAbility("UNKNOWN");
        data.setSupplyType("FACTORY");
        assertThrows(BusinessException.class, () -> ProfileServiceImpl.validateProfile(data));
        data.setProcessCraft("绣花");
        data.setProcessType("外协");
        data.setWebsite("https://example.org/厂商");
        assertDoesNotThrow(() -> ProfileServiceImpl.validateProfile(data));
        for (var url : List.of("javascript:alert(1)", "//example.org", "https:///path", "https://person@example.org")) {
            data.setWebsite(url);
            assertThrows(BusinessException.class, () -> ProfileServiceImpl.validateProfile(data));
        }
    }

    /** 双总监和财务 -> 任何自审或重复节点都须阻断。 */
    @Test
    void directorAndFinanceRouting() {
        var row = new ProfileChangeEntity();
        row.setAction(Action.ADMIT);
        when(rules.directors(9L)).thenReturn(List.of(1L, 2L));
        when(rules.finance(9L)).thenReturn(3L, 9L, 1L);
        ReflectionTestUtils.invokeMethod(service, "route", row, 9L);
        assertEquals(Stage.DIRECTOR1, row.getStage());
        assertEquals(1L, row.getApproverId());
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "route", row, 9L));
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "route", row, 9L));
    }

    /** 资料变更只走财务 -> 启停只走两位总监。 */
    @Test
    void independentRoutes() {
        var row = new ProfileChangeEntity();
        row.setAction(Action.CHANGE);
        when(rules.finance(8L)).thenReturn(3L);
        ReflectionTestUtils.invokeMethod(service, "route", row, 8L);
        assertEquals(Stage.FINANCE, row.getStage());
        assertEquals(3L, row.getApproverId());
        var exit = new ProfileChangeEntity();
        exit.setAction(Action.EXIT);
        when(rules.directors(8L)).thenReturn(List.of(1L, 2L));
        ReflectionTestUtils.invokeMethod(service, "route", exit, 8L);
        assertEquals(Stage.DIRECTOR1, exit.getStage());
        assertNull(exit.getFinanceId());
    }

    /** 伪造审批动作 -> 提交服务在访问原档前拒绝。 */
    @Test
    void rejectMismatchedApplicationAction() {
        var input = new ProfileAddDTO();
        input.setAction(Action.ADMIT);
        assertThrows(BusinessException.class, () -> service.createChange(input));
        assertThrows(BusinessException.class, () -> service.createStatus(input));
    }
    /** 发票能力和票种、税点相矛盾 -> 拦截财务生效，零税率合法。 */
    @Test
    void invoiceConflict() {
        var data = new ProfileSnapshot();
        data.setInvoiceAbility("NO");
        data.setInvoiceKind("NONE");
        data.setInvoiceRate(BigDecimal.ZERO);
        assertDoesNotThrow(() -> ProfileServiceImpl.validateInvoice(data));
        data.setActualRate(BigDecimal.ONE);
        assertThrows(BusinessException.class, () -> ProfileServiceImpl.validateInvoice(data));
        data.setInvoiceAbility("YES");
        assertThrows(BusinessException.class, () -> ProfileServiceImpl.validateInvoice(data));
    }

    /** T03，三次切换 -> 逐次核实同一主档重算，未修改开票能力时不触发。 */
    @Test
    void regradeOnEveryEffectiveInvoiceTransition() {
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        var archive = new PartnerArchiveEntity();
        archive.setId(44L);
        archive.setArchiveType(1);
        var supplier = new PartnerSupplierEntity();
        supplier.setSupplierType(3);
        var existing = new ProfileEntity();
        existing.setVersion(4);
        when(archives.lock(PartnerArchiveEnum.SUPPLIER, 44L, 9)).thenReturn(archive);
        when(suppliers.getById(44L)).thenReturn(supplier);
        when(dao.selectOne(any(), eq(true))).thenReturn(existing);
        when(dao.impacts(List.of(44L))).thenReturn(List.of(new ProfileDao.Impact(44L, 2)));
        when(dao.updateById(any(ProfileEntity.class))).thenReturn(1);
        when(fields.canView(eq("srmProfile"), anyString())).thenReturn(true);
        when(users.count(any())).thenReturn(1L);
        var row = new ProfileChangeEntity();
        row.setArchiveId(44L);
        row.setProfileVersion(4);
        row.setArchiveVersion(9);
        row.setAction(Action.CHANGE);
        row.setProfileExtensions(new ProfileChangeEntity.ExtensionPatch(Map.of()));
        var before = new ProfileSnapshot();
        before.setRelationCount(2);
        before.setInvoiceAbility("UNKNOWN");
        row.setPrevious(before);
        var next = new ProfileSnapshot();
        next.setOwnerId(1L);
        next.setIntroducerId(1L);
        next.setSupplyType("BOTH");
        row.setProposed(next);
        for (var ability : List.of("YES", "NO", "UNKNOWN", "UNKNOWN")) {
            next.setInvoiceAbility(ability);
            ReflectionTestUtils.invokeMethod(service, "apply", PartnerArchiveEnum.SUPPLIER, row);
            before.setInvoiceAbility(ability);
        }
        verify(scores, times(3)).regradeArchive(44L);
    }

    /** 来源版本过期 -> 禁止产生评分重算副作用。 */
    @Test
    void staleProfileDoesNotOverwriteScores() {
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        var archive = new PartnerArchiveEntity();
        archive.setId(44L);
        when(archives.lock(PartnerArchiveEnum.SUPPLIER, 44L, 9)).thenReturn(archive);
        var existing = new ProfileEntity();
        existing.setVersion(5);
        when(dao.selectOne(any(), eq(true))).thenReturn(existing);
        var row = new ProfileChangeEntity();
        row.setArchiveId(44L);
        row.setProfileVersion(4);
        row.setArchiveVersion(9);
        row.setAction(Action.CHANGE);
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "apply", PartnerArchiveEnum.SUPPLIER, row));
        verifyNoInteractions(scores);
    }
    /** 申请必须可由本人回查和撤回，仅授权其他部门或无范围时直接拒绝。 */
    @Test
    void applicantMustBeInScope() {
        var none = new ResolvedDataScope(ResolvedDataScope.Kind.NONE, 8L, List.of());
        var departments = new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, 8L, List.of(12L));
        var self = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 8L, List.of());
        var mixed = new ResolvedDataScope(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 8L, List.of(12L));
        assertThrows(BusinessException.class, () -> ProfileServiceImpl.requireApplicant(none, 3L));
        assertThrows(BusinessException.class, () -> ProfileServiceImpl.requireApplicant(departments, 3L));
        assertThrows(BusinessException.class, () -> ProfileServiceImpl.requireApplicant(self, null));
        assertDoesNotThrow(() -> ProfileServiceImpl.requireApplicant(departments, 12L));
        assertDoesNotThrow(() -> ProfileServiceImpl.requireApplicant(self, 3L));
        assertDoesNotThrow(() -> ProfileServiceImpl.requireApplicant(mixed, 3L));
    }
    /** 财审缺失税点查看权 -> 禁止绕过审批页面直接批准。 */
    @Test
    void financeCannotApproveHiddenRate() {
        var row = new ProfileChangeEntity();
        row.setProposed(new ProfileSnapshot());
        row.setStage(Stage.FINANCE);
        row.setAction(Action.CHANGE);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canView("srmProfile", "actualRate")).thenReturn(false, true);
        assertEquals(Boolean.FALSE, ReflectionTestUtils.invokeMethod(service, "canApprove", row, PartnerArchiveEnum.SUPPLIER));
        assertEquals(Boolean.TRUE, ReflectionTestUtils.invokeMethod(service, "canApprove", row, PartnerArchiveEnum.SUPPLIER));
    }
}
