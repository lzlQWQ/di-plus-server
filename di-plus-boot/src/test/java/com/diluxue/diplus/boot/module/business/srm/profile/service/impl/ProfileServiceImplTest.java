package com.diluxue.diplus.boot.module.business.srm.profile.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.boot.module.business.srm.directory.dao.SrmDirectoryNodeDao;
import com.diluxue.diplus.boot.module.business.srm.directory.domain.entity.SrmDirectoryNodeEntity;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.vo.RelationVO;
import com.diluxue.diplus.boot.module.business.srm.relation.service.RelationService;
import com.diluxue.diplus.boot.module.business.srm.profile.constant.ProfileEnum.Action;
import com.diluxue.diplus.boot.module.business.srm.profile.constant.ProfileEnum.Stage;
import com.diluxue.diplus.boot.module.business.srm.profile.constant.ProfileEnum.State;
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
    @Mock private SrmDirectoryNodeDao directoryNodes;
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
        // 组合版本允许从零开始，已解除的组合仍保留版本。
        row.setVersion(0);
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
            // 版本包含已解除的 C，不包含另一档的 D。
            assertEquals(Map.of(1L, 0, 2L, 0, 3L, 0), snapshot.getCategoryVersions());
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
            // 未授权主次标记时不提供全量编辑基线。
            assertNull(detail.getCategoryVersions());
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

    /** 现有加工厂按身份带出类型 -> 无工艺关联时保留补录值，无票清除曾录入的税点。 */
    @Test
    void factoryAdmissionUsesSourceIdentityAndZeroesNoInvoiceRates() {
        // 供货目录子表的 Lambda 列投影需使用真实字段元数据。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "factory-admission"),
                SrmDirectoryNodeEntity.class);
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        // 已存在的加工厂档案，尚未准入。
        var original = new ProfileSnapshot();
        original.setAdmitted(false);
        original.setStatus(PartnerArchiveEnum.STATUS_ENABLED);
        original.setSupplyType("FACTORY");
        var row = new ProfileChangeEntity();
        row.setPrevious(original);
        // 模拟切换为无票后仍夹带旧税点且不提交隐藏的供货类型。
        var input = new ProfileAddDTO();
        input.setInvoiceKind("NONE");
        input.setInvoiceRate(BigDecimal.ONE);
        input.setActualRate(BigDecimal.TEN);
        input.setProcessCraft("绣花");
        input.setCategoryIds(List.of(3L));
        input.setPrimaryCategoryId(3L);
        // 只有本分类的关联工艺列表为空，才使用手工补录。
        var actor = mock(RequestUser.class);
        when(actor.getAdministratorFlag()).thenReturn(true);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(dao.categories(List.of(3L))).thenReturn(List.of(new ProfileDao.Category(3L, "加工厂", "加工厂 / 绣花")));
        when(directoryNodes.selectList(any())).thenReturn(List.of());
        RequestUtil.setRequestUser(actor);
        try {
            // 验证归档前资料只采用原身份和规范税点。
            ReflectionTestUtils.invokeMethod(service, "prepareAdmission", PartnerArchiveEnum.FACTORY, row, input);
            assertEquals("FACTORY", row.getProposed().getSupplyType());
            assertEquals("绣花", row.getProposed().getProcessCraft());
            assertEquals(BigDecimal.ZERO, row.getProposed().getInvoiceRate());
            assertEquals(BigDecimal.ZERO, row.getProposed().getActualRate());
        } finally {
            // 清理线程会话。
            RequestUtil.remove();
        }
    }

    /** 对照 04 和 05 -> 无需审批配置，直接归档且没有待办。 */
    @Test
    void admissionAndChangeArchiveWithoutReviewers() {
        // 两种归档都不能依赖是否已设置总监、财务或管理员演练模式。
        for (var action : List.of(Action.ADMIT, Action.CHANGE)) {
            // 仿照提交时初始状态，核实最终状态及不产生待办。
            var row = new ProfileChangeEntity();
            row.setAction(action);
            row.setStatus(State.PENDING);
            ReflectionTestUtils.invokeMethod(service, "route", row, 9L);
            assertEquals(Stage.ARCHIVE, row.getStage());
            assertEquals(State.APPROVED, row.getStatus());
            assertNull(row.getApproverId());
            assertNull(row.getFinanceId());
            assertNull(row.getFirstDirector());
            assertNull(row.getSecondDirector());
        }
        verifyNoInteractions(rules);
    }

    /** 对照 08 -> 正常申请按供应链总监和设计总监分派，重复及自审配置拦截。 */
    @Test
    void statusRequiresIndependentDirectors() {
        // 配置轮流模拟正常、同人和申请人兼任。
        when(rules.statusDirectors(8L)).thenReturn(List.of(1L, 2L), List.of(1L, 1L), List.of(8L, 2L));
        var exit = new ProfileChangeEntity();
        exit.setProposed(new ProfileSnapshot());
        exit.setAction(Action.EXIT);
        ReflectionTestUtils.invokeMethod(service, "route", exit, 8L);
        assertEquals(Stage.DIRECTOR1, exit.getStage());
        assertEquals(1L, exit.getApproverId());
        assertEquals(2L, exit.getSecondDirector());
        assertNull(exit.getFinanceId());
        // 正式申请不会因缺少不同的节点人员而静默跳审。
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "route", exit, 8L));
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "route", exit, 8L));
    }

    /** 开发演练分派本人 -> 复核两个节点、他人及撤权后的办理边界。 */
    @Test
    void trialUsesOnlyApplicantAndRequiresLiveAuthority() {
        // 模拟系统管理员在开发环境登录。
        var actor = mock(RequestUser.class);
        when(actor.getUserId()).thenReturn(8L);
        when(rules.adminTrial()).thenReturn(true);
        RequestUtil.setRequestUser(actor);
        try {
            // 两个节点均派给本人，保留原节点顺序。
            var row = new ProfileChangeEntity();
            row.setCreateBy(8L);
            row.setProposed(new ProfileSnapshot());
            row.setAction(Action.DISABLE);
            ReflectionTestUtils.invokeMethod(service, "route", row, 8L);
            assertEquals(8L, row.getApproverId());
            assertEquals(Stage.DIRECTOR1, row.getStage());
            assertEquals(Boolean.TRUE, ReflectionTestUtils.invokeMethod(service, "assigned", row, 8L));
            // 申请中途撤销演练权限时，第二步不得继续自审。
            row.setStage(Stage.DIRECTOR2);
            assertEquals(Boolean.TRUE, ReflectionTestUtils.invokeMethod(service, "assigned", row, 8L));
            assertEquals(Boolean.FALSE, ReflectionTestUtils.invokeMethod(service, "assigned", row, 9L));
            when(rules.adminTrial()).thenReturn(false);
            assertEquals(Boolean.FALSE, ReflectionTestUtils.invokeMethod(service, "assigned", row, 8L));
        } finally {
            // 清理线程会话，避免影响后续用例。
            RequestUtil.remove();
        }
    }

    /** 同岗两人可并行处理 -> 已签者不可再签 -> 全员通过才派给设计总监。 */
    @Test
    void allSupplyDirectorsMustSignBeforeDesign() {
        // 第三个成员为指定设计总监，其他两人均需在第一节点签署。
        when(rules.statusDirectors(8L)).thenReturn(List.of(1L, 2L, 3L), List.of(1L, 3L));
        var row = new ProfileChangeEntity();
        row.setAction(Action.ENABLE);
        row.setCreateBy(8L);
        row.setProposed(new ProfileSnapshot());
        ReflectionTestUtils.invokeMethod(service, "route", row, 8L);
        assertNull(row.getApproverId());
        assertEquals(List.of(1L, 2L), row.getProposed().getPendingSupplyDirectors());
        assertEquals(Boolean.TRUE, ReflectionTestUtils.invokeMethod(service, "assigned", row, 2L));
        assertEquals(Boolean.FALSE, ReflectionTestUtils.invokeMethod(service, "assigned", row, 3L));
        // 第二人先签署后仍停留在第一节点，防止跳签或重复签署。
        ReflectionTestUtils.invokeMethod(service, "signSupply", row, 2L);
        assertEquals(Stage.DIRECTOR1, row.getStage());
        assertEquals(Boolean.FALSE, ReflectionTestUtils.invokeMethod(service, "assigned", row, 2L));
        assertEquals(Boolean.TRUE, ReflectionTestUtils.invokeMethod(service, "assigned", row, 1L));
        // 发生岗位变动时不能直接缩短处理名单。
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "checkStatusDirectors", row));
        // 验证原名单全部签完时才能进入指定人的节点。
        ReflectionTestUtils.invokeMethod(service, "signSupply", row, 1L);
        assertEquals(Stage.DIRECTOR2, row.getStage());
        assertEquals(3L, row.getApproverId());
        assertTrue(row.getProposed().getPendingSupplyDirectors().isEmpty());
        assertEquals(Boolean.TRUE, ReflectionTestUtils.invokeMethod(service, "assigned", row, 3L));
    }

    /** 保留旧分派 -> 财务只能处理自己的在途节点，不能错派给申请人。 */
    @Test
    void legacyFinanceKeepsItsAssignedReviewer() {
        // 历史申请的财务节点仍由原人办理。
        var row = new ProfileChangeEntity();
        row.setCreateBy(8L);
        row.setAction(Action.CHANGE);
        row.setStage(Stage.FINANCE);
        row.setApproverId(3L);
        row.setFinanceId(3L);
        assertEquals(Boolean.TRUE, ReflectionTestUtils.invokeMethod(service, "assigned", row, 3L));
        // 当前待办人与节点不一致时，即使申请人为管理员也拒绝。
        row.setApproverId(8L);
        assertEquals(Boolean.FALSE, ReflectionTestUtils.invokeMethod(service, "assigned", row, 8L));
        verifyNoInteractions(rules);
    }

    /** 类型映射不接受空值或加工厂，缩小范围时不能包含其他主类。 */
    @Test
    void supplierTypeChangeChecksMaterialScope() {
        for (int code : List.of(1, 2, 3)) {
            assertEquals(code, ProfileServiceImpl.supplierType(ProfileServiceImpl.supply(1, code)));
        }
        assertThrows(BusinessException.class, () -> ProfileServiceImpl.supplierType(null));
        assertThrows(BusinessException.class, () -> ProfileServiceImpl.supplierType("FACTORY"));
        assertTrue(ProfileServiceImpl.matchesSupply("BOTH", "面料"));
        assertTrue(ProfileServiceImpl.matchesSupply("BOTH", "辅料"));
        assertFalse(ProfileServiceImpl.matchesSupply("BOTH", "加工厂"));
        assertFalse(ProfileServiceImpl.matchesSupply("FABRIC", "辅料"));
        assertFalse(ProfileServiceImpl.matchesSupply("TRIM", "面料"));
    }

    /** 审核或供应商版本变化时禁止写入，成功只更新对应供应商的类型和扩展版本。 */
    @Test
    void supplierTypeChangeRespectsAuditLockAndSupplierVersion() {
        var row = new ProfileChangeEntity();
        row.setArchiveId(44L);
        row.setExtensionVersion(7);
        row.setPrevious(new ProfileSnapshot());
        row.getPrevious().setSupplyType("FABRIC");
        row.setProposed(new ProfileSnapshot());
        row.getProposed().setSupplyType("BOTH");
        var supplier = new PartnerSupplierEntity();
        supplier.setId(44L);
        supplier.setVersion(6);
        supplier.setSupplierType(1);
        supplier.setCheckState(0);
        when(suppliers.getById(44L)).thenReturn(supplier);
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "changeSupplierType", row));
        supplier.setVersion(7);
        supplier.setCheckState(1);
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "changeSupplierType", row));
        verifyNoInteractions(archives);
        supplier.setCheckState(0);
        when(suppliers.updateById(any(PartnerSupplierEntity.class))).thenReturn(true);
        ReflectionTestUtils.invokeMethod(service, "changeSupplierType", row);
        var patch = org.mockito.ArgumentCaptor.forClass(PartnerSupplierEntity.class);
        verify(suppliers).updateById(patch.capture());
        assertEquals(44L, patch.getValue().getId());
        assertEquals(7, patch.getValue().getVersion());
        assertEquals(3, patch.getValue().getSupplierType());
        assertNull(patch.getValue().getCheckState());
    }

    /** 资料变更调整主次和分类 -> 先拒绝遗漏解除项的版本，再保留完整原路径和新路径。 */
    @Test
    void categoryChangeRequiresFullVersionAndCapturesBothPaths() {
        // 模拟有组合和分类查看权的编辑者及一条有效、一条已解除的组合。
        var actor = mock(RequestUser.class);
        when(actor.getAdministratorFlag()).thenReturn(true);
        when(archives.canReference(PartnerArchiveEnum.SUPPLIER)).thenReturn(true);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(relations.queryArchive(44L)).thenReturn(List.of(category(44, 1, "原分类", true, true),
                category(44, 2, "恢复项", false, false)));
        // 变更后的目录路径由服务器校验并回填。
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        when(dao.categories(List.of(2L))).thenReturn(List.of(new ProfileDao.Category(2L, "面料", "恢复项")));
        RequestUtil.setRequestUser(actor);
        try {
            // 原始资料未包含组合，由服务在核验版本后补齐。
            var before = new ProfileSnapshot();
            before.setArchiveId(44L);
            var next = new ProfileSnapshot();
            next.setSupplyType("FABRIC");
            next.setCategoryIds(List.of(2L));
            next.setPrimaryCategoryId(2L);
            // 忽略解除项的过期请求不能恢复历史。
            assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "prepareCategories",
                    PartnerArchiveEnum.SUPPLIER, before, next, Map.of(1L, 0)));
            // 全量版本一致时前后均保留归档时的主要分类和完整路径。
            ReflectionTestUtils.invokeMethod(service, "prepareCategories", PartnerArchiveEnum.SUPPLIER,
                    before, next, Map.of(1L, 0, 2L, 0));
            assertEquals(List.of(1L), before.getCategoryIds());
            assertEquals("原分类", before.getPrimaryCategoryPath());
            assertEquals(List.of("恢复项"), next.getCategoryPaths());
            assertEquals("恢复项", next.getPrimaryCategoryPath());
        } finally {
            // 清理线程会话。
            RequestUtil.remove();
        }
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
