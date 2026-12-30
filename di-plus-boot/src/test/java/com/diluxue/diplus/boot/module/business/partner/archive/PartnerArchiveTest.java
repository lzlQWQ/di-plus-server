package com.diluxue.diplus.boot.module.business.partner.archive;

import com.diluxue.diplus.boot.module.business.srm.profile.domain.vo.ProfileVO;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.entity.ProfileEntity;
import org.springframework.beans.factory.ObjectProvider;
import com.diluxue.diplus.boot.module.business.partner.accountchange.service.PartnerAccountChangeService;
import com.diluxue.diplus.boot.module.business.srm.profile.service.ProfileService;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.json.typehandler.LongJsonListTypeHandler;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.event.DataChangeAuditEventCommand;
import com.diluxue.diplus.base.module.support.config.ConfigService;
import com.diluxue.diplus.base.module.support.config.domain.ConfigVO;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.datachangelog.domain.entity.DataChangeLogEntity;
import com.diluxue.diplus.base.module.support.datachangelog.domain.vo.DataChangeLogVO;
import com.diluxue.diplus.base.module.support.datachangelog.service.impl.DataChangeLogServiceImpl;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.dao.FileDao;
import com.diluxue.diplus.base.module.support.file.domain.dto.query.FileQueryDTO;
import com.diluxue.diplus.base.module.support.file.domain.entity.FileEntity;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileDownloadVO;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileMetadataVO;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.boot.module.business.customer.service.CustomerArchiveService;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.dao.PartnerArchiveCategoryDao;
import com.diluxue.diplus.boot.module.business.partner.archive.dao.PartnerArchiveDao;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.bo.PartnerContactBO;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveCategoryEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.vo.PartnerConfigurationVO;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.vo.PartnerLogVO;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.partner.archive.service.impl.PartnerArchiveServiceImpl;
import com.diluxue.diplus.boot.module.business.partner.archive.service.impl.PartnerArchiveSnapshotProvider;
import com.diluxue.diplus.boot.module.business.partner.supplier.constant.ExternalSupplierMode;
import com.diluxue.diplus.boot.module.support.file.controller.admin.FileController;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemService;
import lombok.Data;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.ResultMap;
import org.apache.ibatis.mapping.ResultMapping;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 往来单位共用档案读写、编号、配置、日志、文件鉴权及 XML 映射单元测试。
 *
 * @author lzl
 * @since 2026/12/23
 */
class PartnerArchiveTest {

    /** 加工厂测试档案主键（超过 JS 安全整数边界，验证长整型精度无损）。 */
    private static final long FACTORY_ID = 1933058779095904256L;

    /** 供应商测试档案主键。 */
    private static final long SUPPLIER_ID = 1933058779095904257L;

    /** 私有文件主键标识。 */
    private static final long FILE_ID = 88001L;

    /** 当前操作用户主键标识。 */
    private static final long OPERATOR_ID = 1001L;

    /** 其他用户主键标识，用于验证越权绑定与临时文件隔离。 */
    private static final long OTHER_USER_ID = 2002L;

    /** 模拟往来单位档案主表 DAO。 */
    private PartnerArchiveDao partnerArchiveDao;

    /** 模拟档案分类关系 DAO。 */
    private PartnerArchiveCategoryDao partnerArchiveCategoryDao;

    /** 模拟平台统一单号生成工具。 */
    private BizNoUtil bizNoUtil;

    /** 模拟系统参数配置服务。 */
    private ConfigService configService;

    /** 模拟数据变更日志 DAO。 */
    private DataChangeLogDao dataChangeLogDao;

    /** 模拟公共文件 DAO。 */
    private FileDao fileDao;

    /** 模拟审计事件发布器。 */
    private AuditEventPublisher auditEventPublisher;

    /** 复用准入档案服务替身，检查本页主档只触发一次批量查询。 */
    private ProfileService profileService;

    /** 测试用字段权限注册表，覆盖工厂、供应商、准入、供应商附件与员工姓名定义。 */
    private FieldAccess fieldAccess;

    /** 被测往来单位共用档案服务实现。 */
    private PartnerArchiveServiceImpl service;

    /**
     * 初始化 MyBatis-Plus 实体元数据，支持离线单测构造 LambdaWrapper。
     *
     * <p>执行流程：步骤一 -> 使用独立 MybatisConfiguration 注册档案与分类关系实体 TableInfo。</p>
     */
    @BeforeAll
    static void initEntityMeta() {
        MybatisConfiguration config = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(config, "partner-archive-test");
        TableInfoHelper.initTableInfo(assistant, ProfileEntity.class);
        TableInfoHelper.initTableInfo(assistant, PartnerArchiveEntity.class);
        TableInfoHelper.initTableInfo(assistant, PartnerArchiveCategoryEntity.class);
    }

    /**
     * 初始化每个测试用例所需的依赖替身与被测服务实例。
     *
     * <p>执行流程：步骤一 -> 构造全部 Mock 依赖与测试字段权限注册表 ->
     * 步骤二 -> 装配被测 PartnerArchiveServiceImpl 并绑定父类 baseMapper。</p>
     */
    @BeforeEach
    void setUp() {
        partnerArchiveDao = mock(PartnerArchiveDao.class);
        partnerArchiveCategoryDao = mock(PartnerArchiveCategoryDao.class);
        bizNoUtil = mock(BizNoUtil.class);
        configService = mock(ConfigService.class);
        dataChangeLogDao = mock(DataChangeLogDao.class);
        fileDao = mock(FileDao.class);
        auditEventPublisher = mock(AuditEventPublisher.class);
        fieldAccess = new FieldAccess(
                ProfileVO.class,
                TestUserFieldsVO.class,
                TestFactoryFieldsVO.class,
                TestSupplierFieldsVO.class,
                TestSupplierAttachmentFieldsVO.class,
                PartnerLogVO.class
        );
        service = new PartnerArchiveServiceImpl(
                partnerArchiveCategoryDao,
                bizNoUtil,
                configService,
                dataChangeLogDao,
                fileDao,
                fieldAccess,
                auditEventPublisher
        );
        // 文件访问按业务归属分流，本组档案样本均未绑定变更凭据或准入证明。
        @SuppressWarnings("unchecked")
        ObjectProvider<PartnerAccountChangeService> reviews = mock(ObjectProvider.class);
        var accountService = mock(PartnerAccountChangeService.class);
        when(reviews.getObject()).thenReturn(accountService);
        ReflectionTestUtils.setField(service, "accountReviews", reviews);
        @SuppressWarnings("unchecked")
        ObjectProvider<ProfileService> profiles = mock(ObjectProvider.class);
        profileService = mock(ProfileService.class);
        when(profiles.getObject()).thenReturn(profileService);
        ReflectionTestUtils.setField(service, "profiles", profiles);
        ReflectionTestUtils.setField(service, "baseMapper", partnerArchiveDao);
        ReflectionTestUtils.setField(service, "entityClass", PartnerArchiveEntity.class);
        ReflectionTestUtils.setField(service, "mapperClass", PartnerArchiveDao.class);
        RequestUtil.setRequestUser(new StubRequestUser(OPERATOR_ID, false));
    }

    /**
     * 清理请求上下文与模拟事务同步状态，防止用例间污染。
     *
     * <p>执行流程：步骤一 -> 清理 RequestUtil 线程变量 -> 步骤二 -> 清理可能激活的事务同步管理器状态。</p>
     */
    @AfterEach
    void tearDown() {
        RequestUtil.remove();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
        TransactionSynchronizationManager.setActualTransactionActive(false);
    }

    /**
     * 外部供应商停用后简称被其他启用档案占用 -> 恢复时拒绝 -> 对方停用后允许单独恢复。
     */
    @Test
    void supplierEnableRechecksActiveNamesButIgnoresDisabledShortNames() {
        // 原档已停用，收到来源核准也不能抢占后来的同名档案。
        var target = baseArchive(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID, 1);
        target.setStatus(PartnerArchiveEnum.STATUS_DISABLED);
        target.setExternalMode("PURCHASE");
        target.setShortName(" 云锦 ");
        // 其他有效档案的简称与目标仅相差首尾空格。
        var existing = baseArchive(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID + 1, 1);
        existing.setName("另一供方");
        existing.setShortName("云锦");
        when(partnerArchiveDao.lockIdentityRange(PartnerArchiveEnum.SUPPLIER.getValue())).thenReturn(List.of(existing, target));
        // 关闭重名时检验其他已启用简称。
        assertEquals(UserErrorCode.ALREADY_EXIST, assertThrows(BusinessException.class,
                () -> service.validateSupplierEnable(Set.of(SUPPLIER_ID))).getErrorCode());
        // 未选中的停用档案不占用简称，自身不计作重名。
        existing.setStatus(PartnerArchiveEnum.STATUS_DISABLED);
        assertDoesNotThrow(() -> service.validateSupplierEnable(Set.of(SUPPLIER_ID)));
        // 名称仍按同身份有效档案查重，不受对方启停状态影响。
        existing.setName(target.getName());
        assertEquals(UserErrorCode.ALREADY_EXIST, assertThrows(BusinessException.class,
                () -> service.validateSupplierEnable(Set.of(SUPPLIER_ID))).getErrorCode());
    }

    /**
     * 同批两条待启用档案简称相同 -> 整批拒绝且原值不变 -> 允许重名或两者简称均为空时放行。
     */
    @Test
    void supplierEnableChecksBatchOnceAndHonorsDuplicateConfiguration() {
        // 本次两条记录均为待启用状态，查库时尚无任何启用中的简称。
        var first = baseArchive(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID, 1);
        first.setStatus(PartnerArchiveEnum.STATUS_DISABLED);
        var second = baseArchive(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID + 1, 1);
        second.setStatus(PartnerArchiveEnum.STATUS_DISABLED);
        second.setName("第二供方");
        second.setShortName(" " + first.getShortName());
        when(partnerArchiveDao.lockIdentityRange(PartnerArchiveEnum.SUPPLIER.getValue())).thenReturn(List.of(first, second));
        // 只有两家一起恢复才会造成冲突，整批查重只锁一次同身份范围。
        Set<Long> batch = Set.of(first.getId(), second.getId());
        assertEquals(UserErrorCode.ALREADY_EXIST, assertThrows(BusinessException.class,
                () -> service.validateSupplierEnable(batch)).getErrorCode());
        assertEquals(PartnerArchiveEnum.STATUS_DISABLED, first.getStatus());
        assertEquals(PartnerArchiveEnum.STATUS_DISABLED, second.getStatus());
        // 企业暂时允许重名时无需范围查询，改回关闭后再次使用当前配置。
        var config = new ConfigVO();
        config.setConfigValue("1");
        when(configService.getConfig(PartnerArchiveService.CONFIG_KEY_SUPPLIER_ALLOW_DUPLICATE_NAME)).thenReturn(config);
        assertDoesNotThrow(() -> service.validateSupplierEnable(batch));
        verify(partnerArchiveDao).lockIdentityRange(PartnerArchiveEnum.SUPPLIER.getValue());
        // 空串和空白均不占用简称。
        config.setConfigValue("0");
        first.setShortName(null);
        second.setShortName("  ");
        assertDoesNotThrow(() -> service.validateSupplierEnable(batch));
        verify(partnerArchiveDao, times(2)).lockIdentityRange(PartnerArchiveEnum.SUPPLIER.getValue());
    }

    /**
     * 本地仅凭来源不拦截 -> 模拟代办时保留应用写入隔离 -> 仅有开放入口时仍拒绝改写同步档。
     */
    @Test
    void externalOriginSeparatesLocalMaintenanceFromOrdinaryOpenWrites() {
        // 同一受控主档先由管理端维护，再切换为应用代办，测试不依赖可伪造的客户端标记。
        PartnerArchiveEntity archive = baseArchive(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID, 1);
        // 单独设置外部接入状态，来源键缺失也必须阻止普通应用改写。
        archive.setExternalMode(ExternalSupplierMode.DISPLAY.name());
        RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
        // 本地对外部接入、历史下发、账户同步标志均不额外拦截。
        assertFalse(PartnerArchiveService.blocksOpenWrite(archive));
        assertFalse(PartnerArchiveService.blocksOpenWrite("公司", "来源"));
        assertFalse(PartnerArchiveService.blocksOpenWrite(true));

        // 应用身份优先，代办不因管理员入口而降级。
        RequestUtil.setOpenAccount(OTHER_USER_ID);
        assertTrue(PartnerArchiveService.blocksOpenWrite(archive));
        assertTrue(PartnerArchiveService.blocksOpenWrite("公司", null));
        assertTrue(PartnerArchiveService.blocksOpenWrite(null, "来源"));
        assertTrue(PartnerArchiveService.blocksOpenWrite(true));
        assertFalse(PartnerArchiveService.blocksOpenWrite(null, " "));
        assertFalse(PartnerArchiveService.blocksOpenWrite(false));

        // 网关入口存在但尚未绑定身份，仍应识别旧下发档案。
        RequestUtil.setOpenAccount(null);
        RequestUtil.setInterfaceEntry(ApiEntryEnum.OPEN_API);
        archive.setExternalMode(null);
        archive.setSourceId("来源");
        assertTrue(PartnerArchiveService.blocksOpenWrite(archive));
        // 同一入口处理普通本地档案，继续按原有权限判断。
        archive.setSourceId(null);
        assertFalse(PartnerArchiveService.blocksOpenWrite(archive));
    }

    /**
     * 本地档不写额外限制 -> 核准档允许解除本地停用 -> 其余来源状态禁止本地提升业务资格。
     */
    @Test
    void localDisableAndExternalEligibilityAreIndependent() {
        // 本地档案只维护 status，不额外写同步限制。
        PartnerArchiveEntity archive = baseArchive(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID, 1);
        assertTrue(PartnerArchiveService.allowsEnable(archive));
        assertNull(PartnerArchiveService.localDisabled(archive, PartnerArchiveEnum.STATUS_DISABLED));
        // 本地曾停用，但来源仍允许关联时可以重新走本地启用流程。
        archive.setLocalDisabled(PartnerArchiveEnum.FLAG_YES);
        for (ExternalSupplierMode mode : ExternalSupplierMode.values()) {
            // 对照同一来源状态的物料资格，保证启用和同步对每种模式一致。
            archive.setExternalMode(mode.name());
            assertEquals(mode.allowsMaterial(), PartnerArchiveService.allowsEnable(archive));
            assertEquals(PartnerArchiveEnum.FLAG_YES, PartnerArchiveService.localDisabled(archive, PartnerArchiveEnum.STATUS_DISABLED));
            if (mode.allowsMaterial()) {
                // 本地启用成功后方能清除本地停用，不能反向改写外部来源状态。
                assertEquals(PartnerArchiveEnum.FLAG_NO, PartnerArchiveService.localDisabled(archive, PartnerArchiveEnum.STATUS_ENABLED));
                assertEquals(mode.name(), archive.getExternalMode());
            }
        }
        // 未知来源模式也不能被本地主档启用绕过。
        archive.setExternalMode("UNKNOWN");
        assertFalse(PartnerArchiveService.allowsEnable(archive));
    }

    /**
     * 准备已绑定的旧档 -> 模拟更新时遗漏来源和夹带新绑定 -> 只改变来源或停用标记不能触发主档写入。
     */
    @Test
    void ordinaryArchiveUpdatesNeverReplaceOriginOrLocalDisableDecision() {
        // 用锁定的主档模拟历史同步，普通更新未复制来源键时不能将原键清空。
        PartnerArchiveEntity before = baseArchive(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID, 5);
        before.setSourceTenantId("openapi:10");
        before.setSourceId("DEMO-01");
        before.setExternalMode(ExternalSupplierMode.PURCHASE.name());
        before.setStatus(PartnerArchiveEnum.STATUS_DISABLED);
        before.setLocalDisabled(PartnerArchiveEnum.FLAG_YES);
        // 普通资料变更未携带内部控制信息，其他业务值未变化。
        PartnerArchiveEntity after = baseArchive(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID, 5);
        after.setExternalMode(before.getExternalMode());
        after.setStatus(before.getStatus());
        service.update(before, after, null);
        // 即使调用方误带其他来源和启用意图，通用资料更新仍无权修改这些内部字段。
        after.setSourceTenantId("openapi:20");
        after.setSourceId("DEMO-02");
        after.setLocalDisabled(PartnerArchiveEnum.FLAG_NO);
        service.update(before, after, null);
        // 两次操作都没有真实业务差异，禁止写入和空转版本。
        verify(partnerArchiveDao, never()).update(any(), any());
        verify(partnerArchiveDao, never()).bumpVersion(anyInt(), anyLong(), anyInt(), any(), any());
    }

    /**
     * 验证同码不同身份独立锁定、过期版本拒绝，以及 PF/PS 自动编码碰撞重试。
     *
     * <p>执行流程：步骤一 -> 分别锁定同编码不同身份的工厂与供应商记录并校验身份隔离 ->
     * 步骤二 -> 验证错误身份报 DATA_NOT_EXIST、过期版本报 AUTHORIZATION_CONFLICT ->
     * 步骤三 -> 验证工厂 PF 与供应商 PS 自动编号在首号碰撞时重试返回可用编号。</p>
     */
    @Test
    void separatesIdentitiesRejectsStaleVersionAndGeneratesCollisionFreeCodes() {
        // 构造同编码但不同身份的两条主档记录
        PartnerArchiveEntity factoryRow = new PartnerArchiveEntity();
        factoryRow.setId(FACTORY_ID);
        factoryRow.setArchiveType(PartnerArchiveEnum.FACTORY.getValue());
        factoryRow.setCode("SAME-001");
        factoryRow.setName("甲加工厂");
        factoryRow.setVersion(3);
        factoryRow.setOtherContacts(List.of());

        PartnerArchiveEntity supplierRow = new PartnerArchiveEntity();
        supplierRow.setId(SUPPLIER_ID);
        supplierRow.setArchiveType(PartnerArchiveEnum.SUPPLIER.getValue());
        supplierRow.setCode("SAME-001");
        supplierRow.setName("甲供应商");
        supplierRow.setVersion(1);
        supplierRow.setOtherContacts(List.of());

        when(partnerArchiveDao.selectForUpdate(PartnerArchiveEnum.FACTORY.getValue(), FACTORY_ID)).thenReturn(factoryRow);
        when(partnerArchiveDao.selectForUpdate(PartnerArchiveEnum.SUPPLIER.getValue(), SUPPLIER_ID)).thenReturn(supplierRow);
        when(partnerArchiveDao.selectForUpdate(PartnerArchiveEnum.SUPPLIER.getValue(), FACTORY_ID)).thenReturn(null);

        // 同码不同身份各自按可信身份独立查锁
        assertEquals("甲加工厂", service.lock(PartnerArchiveEnum.FACTORY, FACTORY_ID, 3).getName());
        assertEquals("甲供应商", service.lock(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID, 1).getName());

        // 用供应商身份锁加工厂主键立即报 DATA_NOT_EXIST
        BusinessException crossIdentityError = assertThrows(BusinessException.class,
                () -> service.lock(PartnerArchiveEnum.SUPPLIER, FACTORY_ID, 3));
        assertEquals(UserErrorCode.DATA_NOT_EXIST, crossIdentityError.getErrorCode());

        // 过期版本报 AUTHORIZATION_CONFLICT(30038)
        BusinessException staleVersionError = assertThrows(BusinessException.class,
                () -> service.lock(PartnerArchiveEnum.FACTORY, FACTORY_ID, 2));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, staleVersionError.getErrorCode());

        // 工厂 PF 与供应商 PS 自动编号：首次碰撞时自动重试获取新号
        when(bizNoUtil.generateOrderNo(BizOrderTypeEnum.PARTNER_FACTORY))
                .thenReturn("PF2612231015000001", "PF2612231015000002");
        when(bizNoUtil.generateOrderNo(BizOrderTypeEnum.PARTNER_SUPPLIER))
                .thenReturn("PS2612231015000001");
        when(partnerArchiveDao.selectCount(any())).thenReturn(1L, 0L, 0L);

        assertEquals("PF2612231015000002", service.generateCode(PartnerArchiveEnum.FACTORY));
        assertEquals("PS2612231015000001", service.generateCode(PartnerArchiveEnum.SUPPLIER));
        verify(bizNoUtil, times(2)).generateOrderNo(BizOrderTypeEnum.PARTNER_FACTORY);
        verify(bizNoUtil, times(1)).generateOrderNo(BizOrderTypeEnum.PARTNER_SUPPLIER);
    }

    /**
     * 验证未提交与显式清空、仅分类关系变动推进主版本、软删分类原键恢复不插冲突及无变化不写库。
     *
     * <p>执行流程：步骤一 -> 构造原值并测试无变化更新零写库 ->
     * 步骤二 -> 仅变更分类关系且恢复软删原键，验证调用 bumpVersion 与 restoreArchiveCategory 而非 insert ->
     * 步骤三 -> 显式清空可空字段与不提交分类（null），验证带旧版本更新且不触碰分类关系。</p>
     */
    @Test
    void handlesExplicitClearRelationOnlyVersionBumpAndSoftDeletedCategoryRestore() {
        PartnerArchiveEntity before = baseArchive(PartnerArchiveEnum.FACTORY, FACTORY_ID, 5);
        PartnerArchiveEntity sameAfter = baseArchive(PartnerArchiveEnum.FACTORY, FACTORY_ID, 5);

        // 1. 主表与未提交分类均无变化时零写库
        service.update(before, sameAfter, null);
        verify(partnerArchiveDao, never()).update(any(), any());
        verify(partnerArchiveDao, never()).bumpVersion(anyInt(), anyLong(), anyInt(), any(), any());

        // 2. 仅分类关系变动：原有效分类 10 被移除，已软删分类 20 重新选中（恢复原键而非重新插入）
        PartnerArchiveCategoryEntity activeRel = new PartnerArchiveCategoryEntity();
        activeRel.setId(501L);
        activeRel.setArchiveId(FACTORY_ID);
        activeRel.setCategoryId(10L);
        activeRel.setSortOrder(1);
        activeRel.setVersion(1);
        activeRel.setDeleted(DeletedEnum.NOT_DELETED.getValue());

        PartnerArchiveCategoryEntity deletedRel = new PartnerArchiveCategoryEntity();
        deletedRel.setId(502L);
        deletedRel.setArchiveId(FACTORY_ID);
        deletedRel.setCategoryId(20L);
        deletedRel.setSortOrder(2);
        deletedRel.setVersion(2);
        deletedRel.setDeleted(DeletedEnum.DELETED.getValue());

        when(partnerArchiveDao.lockValidCategoryIds(PartnerArchiveEnum.FACTORY.getValue(), List.of(20L)))
                .thenReturn(List.of(20L));
        when(partnerArchiveDao.selectAllCategoriesForUpdate(FACTORY_ID))
                .thenReturn(List.of(activeRel, deletedRel));
        when(partnerArchiveDao.bumpVersion(eq(PartnerArchiveEnum.FACTORY.getValue()), eq(FACTORY_ID), eq(5), eq(OPERATOR_ID), any()))
                .thenReturn(1);
        when(partnerArchiveCategoryDao.deleteById(501L)).thenReturn(1);
        when(partnerArchiveDao.restoreArchiveCategory(eq(502L), eq(1), eq(2), eq(OPERATOR_ID), any())).thenReturn(1);

        service.update(before, sameAfter, List.of(20L, 20L));

        verify(partnerArchiveDao).bumpVersion(eq(PartnerArchiveEnum.FACTORY.getValue()), eq(FACTORY_ID), eq(5), eq(OPERATOR_ID), any());
        verify(partnerArchiveCategoryDao).deleteById(501L);
        verify(partnerArchiveDao).restoreArchiveCategory(eq(502L), eq(1), eq(2), eq(OPERATOR_ID), any());
        verify(partnerArchiveCategoryDao, never()).insert(any(PartnerArchiveCategoryEntity.class));

        // 3. 显式清空可空字段（shortName/discountRate 置 null），分类传 null 保留原关系
        PartnerArchiveEntity cleared = baseArchive(PartnerArchiveEnum.FACTORY, FACTORY_ID, 5);
        cleared.setShortName(null);
        cleared.setDiscountRate(null);
        when(partnerArchiveDao.update(any(PartnerArchiveEntity.class), any(Wrapper.class))).thenReturn(1);

        service.update(before, cleared, null);

        ArgumentCaptor<PartnerArchiveEntity> entityCaptor = ArgumentCaptor.forClass(PartnerArchiveEntity.class);
        ArgumentCaptor<Wrapper<PartnerArchiveEntity>> wrapperCaptor = ArgumentCaptor.forClass(Wrapper.class);
        verify(partnerArchiveDao).update(entityCaptor.capture(), wrapperCaptor.capture());
        assertNull(entityCaptor.getValue().getId());
        assertEquals(5, entityCaptor.getValue().getVersion());
        String sqlSet = wrapperCaptor.getValue().getSqlSet();
        assertNotNull(sqlSet);
        assertTrue(sqlSet.contains("short_name"));
        assertTrue(sqlSet.contains("discount_rate"));
    }

    /**
     * 验证其他联系人按槽位保留空位不压缩、逐项核权以及未提交与显式清空语义。
     *
     * <p>执行流程：步骤一 -> 构造仅有 slot=2 的历史联系人并授予 slot 只读 + name/email 可改（phone 不可改） ->
     * 步骤二 -> 提交 slot=2 改名、显式清 email、夹带无权 phone、省略 remark ->
     * 步骤三 -> 验证保留 slot=2、name 更新、email 清空、phone 与 remark 均保留原值 ->
     * 步骤四 -> 验证无 slot 修改权时尝试新增 slot=3 拒绝，撤回 slot 查看权时完全拒绝。</p>
     */
    @Test
    void mergesContactsBySlotPreservingGapsAndFieldPermissions() {
        PartnerContactBO existingSlot2 = new PartnerContactBO();
        existingSlot2.setSlot(2);
        existingSlot2.setName("原二号");
        existingSlot2.setPhone("13800002222");
        existingSlot2.setEmail("old@example.com");
        existingSlot2.setRemark("原备注");

        // 授予 slot 查看权（不可改槽位）、name/email 修改权、phone 仅查看权
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(), List.of(
                new UserPermission.FieldGrant("partnerFactory", PartnerArchiveService.FIELD_OTHER_CONTACT_SLOT, true, false),
                new UserPermission.FieldGrant("partnerFactory", PartnerArchiveService.FIELD_OTHER_CONTACT_NAME, true, true),
                new UserPermission.FieldGrant("partnerFactory", PartnerArchiveService.FIELD_OTHER_CONTACT_PHONE, true, false),
                new UserPermission.FieldGrant("partnerFactory", PartnerArchiveService.FIELD_OTHER_CONTACT_EMAIL, true, true)
        )));

        PartnerContactBO incoming = new PartnerContactBO();
        incoming.setSlot(2);
        incoming.setName("新二号");
        incoming.setEmail(null);
        incoming.setPhone("13999999999");

        List<PartnerContactBO> merged = service.mergeContacts(
                PartnerArchiveEnum.FACTORY, List.of(existingSlot2), List.of(incoming), false);
        assertEquals(1, merged.size());
        // 历史空位 slot=1 绝不前移压缩，仍保留 slot=2
        assertEquals(2, merged.get(0).getSlot());
        assertEquals("新二号", merged.get(0).getName());
        assertNull(merged.get(0).getEmail());
        assertEquals("13800002222", merged.get(0).getPhone());
        assertEquals("原备注", merged.get(0).getRemark());

        // 过滤可见联系人不修改原对象且隐藏无查看权的 remark
        List<PartnerContactBO> visible = service.filterVisibleContacts(PartnerArchiveEnum.FACTORY, merged);
        assertEquals(1, visible.size());
        assertEquals("13800002222", visible.get(0).getPhone());
        assertNull(visible.get(0).getRemark());
        assertEquals("原备注", merged.get(0).getRemark());

        // 无 slot 修改权时新增 slot=3 拒绝
        PartnerContactBO newSlot3 = new PartnerContactBO();
        newSlot3.setSlot(3);
        newSlot3.setName("三号");
        BusinessException addSlotDenied = assertThrows(BusinessException.class, () -> service.mergeContacts(
                PartnerArchiveEnum.FACTORY, List.of(existingSlot2), List.of(incoming, newSlot3), false));
        assertEquals(UserErrorCode.NO_PERMISSION, addSlotDenied.getErrorCode());

        // 撤销 slot 查看权后禁止提交且 filterVisibleContacts 返回 null
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(), List.of()));
        assertNull(service.filterVisibleContacts(PartnerArchiveEnum.FACTORY, merged));
        BusinessException noViewDenied = assertThrows(BusinessException.class, () -> service.mergeContacts(
                PartnerArchiveEnum.FACTORY, List.of(existingSlot2), List.of(incoming), false));
        assertEquals(UserErrorCode.NO_PERMISSION, noViewDenied.getErrorCode());
    }

    /**
     * 验证私有文件访问控制、多键混入受限键拒绝、撤权后旧链接拒绝、临时文件仅限本人、防越权绑定与普通文件照常。
     *
     * <p>执行流程：步骤一 -> 校验普通文件键直接通过 ->
     * 步骤二 -> 校验已绑定工厂图片在有权时放行、撤权后拒绝、混入普通键+受限键整体拒绝 ->
     * 步骤三 -> 校验未绑定临时文件仅限上传人本人，已删历史绑定文件拒绝 ->
     * 步骤四 -> 校验 verifyBinding 放行本人临时文件与本档同字段，拦截他人文件与跨档文件 ->
     * 步骤五 -> 校验 FileController.queryUrl 与 download 在普通文件与受限文件上的联动行为。</p>
     */
    @Test
    void enforcesPrivateFileAccessRevocationMultiKeyRejectionAndBindingGuards() throws Exception {
        String commonKey = "private/common/demo.png";
        String partnerKey = FileFolderTypeEnum.PARTNER_ARCHIVE.getFolder() + "factory-img1.png";

        // 1. 普通文件不受影响
        assertDoesNotThrow(() -> service.checkFileAccess(commonKey));

        FileVO partnerFileVo = new FileVO();
        partnerFileVo.setId(FILE_ID);
        partnerFileVo.setFolderType(FileFolderTypeEnum.PARTNER_ARCHIVE.getValue());
        partnerFileVo.setFileKey(partnerKey);
        when(fileDao.getByFileKey(partnerKey)).thenReturn(partnerFileVo);

        PartnerArchiveEntity owner = new PartnerArchiveEntity();
        owner.setId(FACTORY_ID);
        owner.setArchiveType(PartnerArchiveEnum.FACTORY.getValue());
        owner.setImageFileId1(FILE_ID);
        when(partnerArchiveDao.findFileOwners(FILE_ID)).thenReturn(List.of(owner));
        when(partnerArchiveDao.findSupplierMainAttachmentOwners(FILE_ID)).thenReturn(List.of());
        when(partnerArchiveDao.findSupplierAttachmentListOwners(FILE_ID)).thenReturn(List.of());

        // 2. 具备工厂查询权与 imageFileId1 查看权时放行
        RequestUtil.setPermissionSource(() -> permissionOf(
                List.of(PartnerArchiveEnum.FACTORY.getQueryPermission()),
                List.of(new UserPermission.FieldGrant("partnerFactory", PartnerArchiveService.FIELD_IMAGE_FILE_ID_1, true, false))
        ));
        assertDoesNotThrow(() -> service.checkFileAccess(partnerKey));

        // 3. 撤权后（撤销 imageFileId1 查看权）访问旧链接立即拒绝，混入普通键的多键请求整体拒绝
        RequestUtil.setPermissionSource(() -> permissionOf(
                List.of(PartnerArchiveEnum.FACTORY.getQueryPermission()),
                List.of()
        ));
        BusinessException revokedError = assertThrows(BusinessException.class,
                () -> service.checkFileAccess(partnerKey));
        assertEquals(UserErrorCode.NO_PERMISSION, revokedError.getErrorCode());

        BusinessException mixedMultiKeyError = assertThrows(BusinessException.class,
                () -> service.checkFileAccess(commonKey + "," + partnerKey));
        assertEquals(UserErrorCode.NO_PERMISSION, mixedMultiKeyError.getErrorCode());

        // 4. 临时文件仅限上传人本人访问；曾绑定已删档案的文件不再按临时文件放行
        long tempFileId = 88002L;
        String tempKey = FileFolderTypeEnum.PARTNER_ARCHIVE.getFolder() + "temp.png";
        FileVO tempVo = new FileVO();
        tempVo.setId(tempFileId);
        tempVo.setFolderType(FileFolderTypeEnum.PARTNER_ARCHIVE.getValue());
        tempVo.setFileKey(tempKey);
        FileEntity tempEntity = new FileEntity();
        tempEntity.setId(tempFileId);
        tempEntity.setFolderType(FileFolderTypeEnum.PARTNER_ARCHIVE.getValue());
        tempEntity.setFileKey(tempKey);
        tempEntity.setDeleted(DeletedEnum.NOT_DELETED.getValue());
        tempEntity.setCreateBy(OPERATOR_ID);

        when(fileDao.getByFileKey(tempKey)).thenReturn(tempVo);
        when(fileDao.selectById(tempFileId)).thenReturn(tempEntity);
        when(fileDao.selectByIdForUpdate(tempFileId)).thenReturn(tempEntity);
        when(partnerArchiveDao.findFileOwners(tempFileId)).thenReturn(List.of());
        when(partnerArchiveDao.hasAnyFileBinding(tempFileId)).thenReturn(false);

        assertDoesNotThrow(() -> service.checkFileAccess(tempKey));
        assertDoesNotThrow(() -> service.verifyBinding(tempFileId, null, PartnerArchiveService.FIELD_IMAGE_FILE_ID_1));

        // 他人访问或绑定该临时文件均拒绝
        RequestUtil.setRequestUser(new StubRequestUser(OTHER_USER_ID, false));
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> service.checkFileAccess(tempKey)).getErrorCode());
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class,
                        () -> service.verifyBinding(tempFileId, null, PartnerArchiveService.FIELD_IMAGE_FILE_ID_1)).getErrorCode());

        // 回到原上传人，但文件已被其他记录绑定过：拒绝再次当作临时文件访问或跨档绑定
        RequestUtil.setRequestUser(new StubRequestUser(OPERATOR_ID, false));
        when(partnerArchiveDao.hasAnyFileBinding(tempFileId)).thenReturn(true);
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> service.checkFileAccess(tempKey)).getErrorCode());
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class,
                        () -> service.verifyBinding(tempFileId, SUPPLIER_ID, PartnerArchiveService.FIELD_IMAGE_FILE_ID_1)).getErrorCode());
        // 验证三次 verifyBinding 均在校验前先走 selectByIdForUpdate 锁文件行
        verify(fileDao, times(3)).selectByIdForUpdate(tempFileId);

        // 5. FileController 入口联动验证：普通文件照常返回，无权档案文件在进入 FileService 前拦截
        FileService fileService = mock(FileService.class);
        when(fileService.getUrl(commonKey)).thenReturn(ResponseDTO.ok("https://cdn.example.com/" + commonKey));
        FileDownloadVO downloadVO = new FileDownloadVO();
        FileMetadataVO metadataVO = new FileMetadataVO();
        metadataVO.setFileName("demo.png");
        metadataVO.setFileSize(3L);
        downloadVO.setMetadata(metadataVO);
        downloadVO.setData(new byte[]{1, 2, 3});
        when(fileService.download(eq(commonKey), any())).thenReturn(ResponseDTO.ok(downloadVO));

        FileController fileController = new FileController();
        ReflectionTestUtils.setField(fileController, "productItemService", mock(ProductItemService.class));
        ReflectionTestUtils.setField(fileController, "fileService", fileService);
        ReflectionTestUtils.setField(fileController, "partnerArchiveService", service);
        ReflectionTestUtils.setField(fileController, "customerArchiveService", mock(CustomerArchiveService.class));

        assertTrue(fileController.queryUrl("/" + commonKey).getOk());
        MockHttpServletResponse commonDownloadResp = new MockHttpServletResponse();
        fileController.download(commonKey, new MockHttpServletRequest(), commonDownloadResp);
        assertEquals(3, commonDownloadResp.getContentAsByteArray().length);

        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> fileController.queryUrl("/" + partnerKey)).getErrorCode());
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class,
                        () -> fileController.download(partnerKey, new MockHttpServletRequest(), new MockHttpServletResponse())).getErrorCode());
        verify(fileService, never()).getUrl(partnerKey);
        verify(fileService, never()).download(eq(partnerKey), any());
    }

    /**
     * 验证企业运行配置、受控日志隔离与摘要读取、快照提供器及事务回滚不投递审计日志。
     *
     * <p>执行流程：步骤一 -> 核对默认与开启配置下的工厂/供应商/分类配置输出（证书恒关闭、分类无导入） ->
     * 步骤二 -> 验证通用日志详情隔离档案类型，档案日志强制覆盖目标并按 systemUser.realName 隐藏操作人姓名 ->
     * 步骤三 -> 验证快照提供器支持范围，以及批量审计在事务回滚时不投递、提交后投递一次。</p>
     */
    @Test
    void isolatesLogsReadsDynamicConfigurationAndPublishesBatchAuditOnlyAfterCommit() {
        // 1. 默认未配置参数时：重名关闭、多语言关闭、证书固定关闭；分类无导入，工厂 26 列，供应商 30 列
        PartnerConfigurationVO factoryCfg = service.queryConfiguration(PartnerArchiveEnum.FACTORY, false);
        assertTrue(factoryCfg.getAutoCodeEnabled());
        assertFalse(factoryCfg.getAllowDuplicateName());
        assertFalse(factoryCfg.getUseIntl());
        assertFalse(factoryCfg.getCertificateEnabled());
        assertTrue(factoryCfg.getImportEnabled());
        assertFalse(factoryCfg.getTranslationImportEnabled());
        assertEquals(26, factoryCfg.getImportColumns().size());

        PartnerConfigurationVO categoryCfg = service.queryConfiguration(PartnerArchiveEnum.SUPPLIER, true);
        assertFalse(categoryCfg.getImportEnabled());
        assertFalse(categoryCfg.getTranslationImportEnabled());
        assertTrue(categoryCfg.getImportColumns().isEmpty());

        // 开启多语言与供应商重名配置后验证供应商 30 列 + 6 列多语言，证书依然为 false
        ConfigVO dupConfig = new ConfigVO();
        dupConfig.setConfigValue("1");
        ConfigVO intlConfig = new ConfigVO();
        intlConfig.setConfigValue("1");
        when(configService.getConfig(PartnerArchiveService.CONFIG_KEY_SUPPLIER_ALLOW_DUPLICATE_NAME)).thenReturn(dupConfig);
        when(configService.getConfig(PartnerArchiveService.CONFIG_KEY_USE_INTL)).thenReturn(intlConfig);

        PartnerConfigurationVO supplierCfg = service.queryConfiguration(PartnerArchiveEnum.SUPPLIER, false);
        assertTrue(supplierCfg.getAllowDuplicateName());
        assertTrue(supplierCfg.getUseIntl());
        assertFalse(supplierCfg.getCertificateEnabled());
        assertEquals(30, supplierCfg.getImportColumns().size());
        assertTrue(supplierCfg.getTranslationImportEnabled());
        assertEquals(6, supplierCfg.getTranslationColumns().size());

        // 2. 通用 DataChangeLogServiceImpl.queryDetail 隔离加工厂与供应商档案日志，其他业务照常
        DataChangeLogServiceImpl logService = new DataChangeLogServiceImpl();
        ReflectionTestUtils.setField(logService, "baseMapper", dataChangeLogDao);
        DataChangeLogEntity factoryLog = new DataChangeLogEntity();
        factoryLog.setId(901L);
        factoryLog.setBusinessType(DataChangeLogBusinessTypeEnum.PARTNER_FACTORY_VALUE);
        when(dataChangeLogDao.selectById(901L)).thenReturn(factoryLog);
        assertEquals(UserErrorCode.DATA_NOT_EXIST,
                assertThrows(BusinessException.class, () -> logService.queryDetail(901L, true)).getErrorCode());

        DataChangeLogEntity deptLog = new DataChangeLogEntity();
        deptLog.setId(902L);
        deptLog.setBusinessType(DataChangeLogBusinessTypeEnum.DEPARTMENT_VALUE);
        deptLog.setOperation("修改部门");
        when(dataChangeLogDao.selectById(902L)).thenReturn(deptLog);
        assertEquals("修改部门", logService.queryDetail(902L).getOperation());

        // 3. 档案受控日志强制覆盖篡改参数，且无 systemUser.realName 查看权时隐藏操作人姓名
        when(partnerArchiveDao.selectCount(any())).thenReturn(1L);
        DataChangeLogVO summaryRow = new DataChangeLogVO();
        summaryRow.setId(701L);
        summaryRow.setTargetDataId(SUPPLIER_ID);
        summaryRow.setBusinessType(DataChangeLogBusinessTypeEnum.PARTNER_SUPPLIER_VALUE);
        summaryRow.setOperation("修改供应商档案");
        summaryRow.setChangeSummary("修改供应商档案，变更字段 2 个");
        summaryRow.setOperatorUserId(OPERATOR_ID);
        summaryRow.setOperatorUserName("张三");
        summaryRow.setCreateTime(LocalDateTime.of(2026, 12, 23, 10, 0));
        when(dataChangeLogDao.queryByTarget(any(Page.class), any(DataChangeLogQueryDTO.class)))
                .thenReturn(List.of(summaryRow));
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(), List.of()));

        DataChangeLogQueryDTO tampered = new DataChangeLogQueryDTO();
        tampered.setPageNum(1L);
        tampered.setPageSize(20L);
        tampered.setBusinessType(DataChangeLogBusinessTypeEnum.DEPARTMENT_VALUE);
        tampered.setTargetDataId(999999L);

        PageResult<PartnerLogVO> pageResult = service.queryLogs(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID, tampered);
        ArgumentCaptor<DataChangeLogQueryDTO> queryCaptor = ArgumentCaptor.forClass(DataChangeLogQueryDTO.class);
        verify(dataChangeLogDao).queryByTarget(any(Page.class), queryCaptor.capture());
        assertEquals(DataChangeLogBusinessTypeEnum.PARTNER_SUPPLIER_VALUE, queryCaptor.getValue().getBusinessType());
        assertEquals(SUPPLIER_ID, queryCaptor.getValue().getTargetDataId());
        assertEquals(1, pageResult.getList().size());
        assertEquals("修改供应商档案，变更字段 2 个", pageResult.getList().get(0).getChangeSummary());
        assertNull(pageResult.getList().get(0).getOperatorUserName());

        // 4. 快照提供器只承接加工厂与供应商两类业务
        PartnerArchiveSnapshotProvider provider = new PartnerArchiveSnapshotProvider(partnerArchiveDao);
        assertTrue(provider.supports(DataChangeLogBusinessTypeEnum.PARTNER_FACTORY_VALUE));
        assertTrue(provider.supports(DataChangeLogBusinessTypeEnum.PARTNER_SUPPLIER_VALUE));
        assertFalse(provider.supports(DataChangeLogBusinessTypeEnum.DEPARTMENT_VALUE));

        // 5. 事务回滚不记成功日志，事务提交后精确投递 1 次
        TransactionSynchronizationManager.initSynchronization();
        TransactionSynchronizationManager.setActualTransactionActive(true);
        service.publishBatchAuditEvent(PartnerArchiveEnum.FACTORY, FACTORY_ID,
                DataChangeLogActionEnum.UPDATE, "批量停用加工厂", List.of());
        // 模拟事务回滚：不调用 afterCommit，直接清空同步器
        TransactionSynchronizationManager.clearSynchronization();
        verify(auditEventPublisher, never()).publish(any());

        // 模拟事务提交：触发 afterCommit 后精确投递一次
        TransactionSynchronizationManager.initSynchronization();
        TransactionSynchronizationManager.setActualTransactionActive(true);
        service.publishBatchAuditEvent(PartnerArchiveEnum.FACTORY, FACTORY_ID,
                DataChangeLogActionEnum.UPDATE, "批量停用加工厂", List.of());
        for (TransactionSynchronization sync : TransactionSynchronizationManager.getSynchronizations()) {
            sync.afterCommit();
        }
        TransactionSynchronizationManager.clearSynchronization();
        ArgumentCaptor<DataChangeAuditEventCommand> eventCaptor = ArgumentCaptor.forClass(DataChangeAuditEventCommand.class);
        verify(auditEventPublisher, times(1)).publish(eventCaptor.capture());
        assertEquals(DataChangeLogBusinessTypeEnum.PARTNER_FACTORY_VALUE, eventCaptor.getValue().businessType());
        assertEquals(FACTORY_ID, eventCaptor.getValue().targetDataId());
        assertNull(eventCaptor.getValue().beforeData());
        assertNull(eventCaptor.getValue().afterData());
    }

    /**
     * 验证双重身份扩展拦截、父扩展版本锁及 lock 补读联系人时不重复追加 FOR UPDATE。
     *
     * <p>执行流程：步骤一 -> 校验存在对侧扩展时 assertSingleExtension、lock 与 lockExtensionVersion 均抛出 AUTHORIZATION_CONFLICT ->
     * 步骤二 -> 校验 lockExtensionVersion 在正常匹配与跳过版本号时返回扩展版本，扩展缺失报 DATA_NOT_EXIST、版本过期报 AUTHORIZATION_CONFLICT ->
     * 步骤三 -> 校验 lock 补读 otherContacts 时不再重复拼接 FOR UPDATE。</p>
     */
    @Test
    void rejectsOppositeExtensionLocksExtensionVersionAndAvoidsDuplicateContactsForUpdate() {
        // 1. 存在对侧扩展时：assertSingleExtension 与 lock 均报 AUTHORIZATION_CONFLICT(30038)
        PartnerArchiveEntity factoryRow = baseArchive(PartnerArchiveEnum.FACTORY, FACTORY_ID, 3);
        when(partnerArchiveDao.selectForUpdate(PartnerArchiveEnum.FACTORY.getValue(), FACTORY_ID)).thenReturn(factoryRow);
        when(partnerArchiveDao.existsOppositeExtension(PartnerArchiveEnum.FACTORY.getValue(), FACTORY_ID)).thenReturn(true);

        BusinessException singleErr = assertThrows(BusinessException.class,
                () -> service.assertSingleExtension(PartnerArchiveEnum.FACTORY, FACTORY_ID));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, singleErr.getErrorCode());

        BusinessException lockConflictErr = assertThrows(BusinessException.class,
                () -> service.lock(PartnerArchiveEnum.FACTORY, FACTORY_ID, 3));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, lockConflictErr.getErrorCode());

        // lockExtensionVersion 检测到对侧扩展时直接拒绝且不查询本侧扩展版本
        BusinessException extDualErr = assertThrows(BusinessException.class,
                () -> service.lockExtensionVersion(PartnerArchiveEnum.FACTORY, FACTORY_ID, 1));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, extDualErr.getErrorCode());
        verify(partnerArchiveDao, never()).selectExtensionVersionForUpdate(PartnerArchiveEnum.FACTORY.getValue(), FACTORY_ID);

        // 2. 供应商单侧扩展正常、缺失与版本过期分支验证
        when(partnerArchiveDao.existsOppositeExtension(PartnerArchiveEnum.SUPPLIER.getValue(), SUPPLIER_ID)).thenReturn(false);
        when(partnerArchiveDao.selectExtensionVersionForUpdate(PartnerArchiveEnum.SUPPLIER.getValue(), SUPPLIER_ID))
                .thenReturn(4, 4, null, 4);

        assertEquals(4, service.lockExtensionVersion(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID, 4));
        assertEquals(4, service.lockExtensionVersion(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID, null));

        BusinessException missingExtErr = assertThrows(BusinessException.class,
                () -> service.lockExtensionVersion(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID, 4));
        assertEquals(UserErrorCode.DATA_NOT_EXIST, missingExtErr.getErrorCode());

        BusinessException staleExtErr = assertThrows(BusinessException.class,
                () -> service.lockExtensionVersion(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID, 3));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, staleExtErr.getErrorCode());

        // 3. 主档已锁定后补读 otherContacts 不应重复追加 FOR UPDATE
        PartnerArchiveEntity rowWithoutContacts = baseArchive(PartnerArchiveEnum.FACTORY, FACTORY_ID, 3);
        rowWithoutContacts.setOtherContacts(null);
        PartnerArchiveEntity contactsOnly = new PartnerArchiveEntity();
        contactsOnly.setId(FACTORY_ID);
        contactsOnly.setOtherContacts(List.of());
        when(partnerArchiveDao.selectForUpdate(PartnerArchiveEnum.FACTORY.getValue(), FACTORY_ID)).thenReturn(rowWithoutContacts);
        when(partnerArchiveDao.existsOppositeExtension(PartnerArchiveEnum.FACTORY.getValue(), FACTORY_ID)).thenReturn(false);
        when(partnerArchiveDao.selectOne(any(Wrapper.class))).thenReturn(contactsOnly);

        PartnerArchiveEntity loaded = service.lock(PartnerArchiveEnum.FACTORY, FACTORY_ID, 3);
        assertNotNull(loaded.getOtherContacts());
        ArgumentCaptor<Wrapper<PartnerArchiveEntity>> contactsWrapperCaptor = ArgumentCaptor.forClass(Wrapper.class);
        verify(partnerArchiveDao).selectOne(contactsWrapperCaptor.capture());
        String customSqlSegment = contactsWrapperCaptor.getValue().getCustomSqlSegment();
        assertFalse(customSqlSegment != null && customSqlSegment.toUpperCase().contains("FOR UPDATE"));
    }

    /**
     * 验证生产 XML 映射规则：档案 XML 绑定 Long 数组处理器、附件反查限 file_type=2、扩展锁与文件行锁 SQL 正确。
     *
     * <p>执行流程：步骤一 -> 解析 PartnerArchiveDao.xml 校验 resultMap、附件 file_type=2 过滤、双重扩展与扩展版本锁 SQL ->
     * 步骤二 -> 解析 FileDao.xml 校验 queryPage 排除 folder_type=13、getByFileKey 不排除且 selectByIdForUpdate 含 deleted=0 与 FOR UPDATE ->
     * 步骤三 -> 解析 DataChangeLogDao.xml 校验 filteredLogs 隔离 4/5 且 queryByTarget 仅查摘要列。</p>
     *
     * @throws Exception XML 加载解析失败时抛出
     */
    @Test
    void validatesMapperXmlIsolationAndJsonTypeHandlerMappings() throws Exception {
        // 1. PartnerArchiveDao.xml 映射检查
        Configuration partnerConfig = parseXml("mapper/business/partner/PartnerArchiveDao.xml");
        ResultMap resultMap = partnerConfig.getResultMap(PartnerArchiveDao.class.getName() + ".partnerArchiveBaseMap");
        for (String longListProp : List.of("orderCompanyIds", "pcRoleIds", "mobileRoleIds")) {
            ResultMapping mapping = resultMap.getResultMappings().stream()
                    .filter(item -> longListProp.equals(item.getProperty()))
                    .findFirst()
                    .orElseThrow();
            assertEquals(LongJsonListTypeHandler.class, mapping.getTypeHandler().getClass());
        }
        assertTrue(resultMap.getResultMappings().stream().noneMatch(item -> "otherContacts".equals(item.getProperty())));

        String selectForUpdateSql = partnerConfig.getMappedStatement(PartnerArchiveDao.class.getName() + ".selectForUpdate")
                .getBoundSql(Map.of("archiveType", 2, "id", FACTORY_ID)).getSql();
        assertFalse(selectForUpdateSql.contains("other_contacts"));
        // 外部同步和本地启停共用同一把档案锁，并且必须在锁内读取两个独立状态。
        assertTrue(selectForUpdateSql.contains("external_mode"));
        assertTrue(selectForUpdateSql.contains("local_disabled"));
        assertTrue(selectForUpdateSql.contains("FOR UPDATE"));

        // 两处附件表反查均须限定 att.file_type = 2，避免把图片行误判为附件列表归属
        String findFileOwnersSql = partnerConfig.getMappedStatement(PartnerArchiveDao.class.getName() + ".findFileOwners")
                .getBoundSql(Map.of("fileId", FILE_ID)).getSql();
        assertTrue(findFileOwnersSql.contains("att.file_type = 2"));
        String findSupplierAttOwnersSql = partnerConfig.getMappedStatement(
                PartnerArchiveDao.class.getName() + ".findSupplierAttachmentListOwners")
                .getBoundSql(Map.of("fileId", FILE_ID)).getSql();
        assertTrue(findSupplierAttOwnersSql.contains("att.file_type = 2"));

        // 双重扩展检测与本侧扩展版本锁按固定 archiveType 路由对应扩展表
        String oppositeForSupplierSql = partnerConfig.getMappedStatement(
                PartnerArchiveDao.class.getName() + ".existsOppositeExtension")
                .getBoundSql(Map.of("archiveType", PartnerArchiveEnum.SUPPLIER_VALUE, "id", SUPPLIER_ID)).getSql();
        assertTrue(oppositeForSupplierSql.contains("partner_factory"));
        assertTrue(oppositeForSupplierSql.contains("deleted = 0"));
        String oppositeForFactorySql = partnerConfig.getMappedStatement(
                PartnerArchiveDao.class.getName() + ".existsOppositeExtension")
                .getBoundSql(Map.of("archiveType", PartnerArchiveEnum.FACTORY_VALUE, "id", FACTORY_ID)).getSql();
        assertTrue(oppositeForFactorySql.contains("partner_supplier"));
        assertTrue(oppositeForFactorySql.contains("deleted = 0"));

        String lockSupplierExtSql = partnerConfig.getMappedStatement(
                PartnerArchiveDao.class.getName() + ".selectExtensionVersionForUpdate")
                .getBoundSql(Map.of("archiveType", PartnerArchiveEnum.SUPPLIER_VALUE, "id", SUPPLIER_ID)).getSql();
        assertTrue(lockSupplierExtSql.contains("partner_supplier"));
        assertTrue(lockSupplierExtSql.contains("deleted = 0"));
        assertTrue(lockSupplierExtSql.contains("FOR UPDATE"));
        String lockFactoryExtSql = partnerConfig.getMappedStatement(
                PartnerArchiveDao.class.getName() + ".selectExtensionVersionForUpdate")
                .getBoundSql(Map.of("archiveType", PartnerArchiveEnum.FACTORY_VALUE, "id", FACTORY_ID)).getSql();
        assertTrue(lockFactoryExtSql.contains("partner_factory"));
        assertTrue(lockFactoryExtSql.contains("deleted = 0"));
        assertTrue(lockFactoryExtSql.contains("FOR UPDATE"));

        // 2. FileDao.xml 分页排除往来单位与客户档案私有目录，按 key 读取保持原样，绑定前锁行限定未删除与 FOR UPDATE
        Configuration fileConfig = parseXml("mapper/support/FileDao.xml");
        BoundSql filePageSql = fileConfig.getMappedStatement(FileDao.class.getName() + ".queryPage")
                .getBoundSql(Map.of("queryDTO", new FileQueryDTO()));
        assertTrue(filePageSql.getSql().contains("folder_type NOT IN (13, 14)"));
        BoundSql fileKeySql = fileConfig.getMappedStatement(FileDao.class.getName() + ".getByFileKey")
                .getBoundSql(Map.of("fileKey", "private/partner/archive/demo.png"));
        assertFalse(fileKeySql.getSql().contains("folder_type NOT IN (13, 14)"));
        String fileLockSql = fileConfig.getMappedStatement(FileDao.class.getName() + ".selectByIdForUpdate")
                .getBoundSql(Map.of("fileId", FILE_ID)).getSql();
        assertTrue(fileLockSql.contains("file.deleted = 0"));
        assertTrue(fileLockSql.contains("FOR UPDATE"));

        // 3. DataChangeLogDao.xml 隔离 4/5/6 且 queryByTarget 仅取摘要列
        Configuration logConfig = parseXml("mapper/support/DataChangeLogDao.xml");
        DataChangeLogQueryDTO logQuery = new DataChangeLogQueryDTO();
        logQuery.setBusinessType(DataChangeLogBusinessTypeEnum.PARTNER_SUPPLIER_VALUE);
        logQuery.setTargetDataId(SUPPLIER_ID);
        String pageSql = logConfig.getMappedStatement(DataChangeLogDao.class.getName() + ".queryPage")
                .getBoundSql(Map.of("query", logQuery)).getSql();
        assertTrue(pageSql.contains("business_type NOT IN (4, 5, 6)"));
        String targetSql = logConfig.getMappedStatement(DataChangeLogDao.class.getName() + ".queryByTarget")
                .getBoundSql(Map.of("query", logQuery)).getSql();
        assertFalse(targetSql.contains("before_data"));
        assertFalse(targetSql.contains("after_data"));
        assertFalse(targetSql.contains("change_detail"));
    }

    /**
     * 解析指定类路径下的 MyBatis Mapper XML。
     *
     * <p>执行流程：步骤一 -> 打开类路径资源流 -> 步骤二 -> 使用 XMLMapperBuilder 解析并返回 Configuration。</p>
     *
     * @param resource 类路径下 XML 资源路径
     * @return 解析后的 MyBatis 配置对象
     * @throws Exception 文件读取或 XML 解析失败时抛出
     */
    private static Configuration parseXml(String resource) throws Exception {
        Configuration configuration = new Configuration();
        try (InputStream inputStream = Resources.getResourceAsStream(resource)) {
            assertNotNull(inputStream, "未找到 XML 资源：" + resource);
            XMLMapperBuilder builder = new XMLMapperBuilder(inputStream, configuration, resource, configuration.getSqlFragments());
            builder.parse();
        }
        return configuration;
    }

    /**
     * 构造带默认有效字段的测试档案实体。
     *
     * <p>执行流程：步骤一 -> 创建并填充主档基础列与集合默认值 -> 步骤二 -> 返回实体。</p>
     *
     * @param type    身份枚举
     * @param id      主键标识
     * @param version 版本号
     * @return 测试主档实体
     */
    private static PartnerArchiveEntity baseArchive(PartnerArchiveEnum type, long id, int version) {
        PartnerArchiveEntity entity = new PartnerArchiveEntity();
        entity.setId(id);
        entity.setArchiveType(type.getValue());
        entity.setCode("PF-001");
        entity.setName("顺风加工厂");
        entity.setShortName("顺风");
        entity.setDiscountRate(new BigDecimal("10.0000"));
        entity.setIsInvoice(PartnerArchiveEnum.FLAG_NO);
        entity.setStatus(PartnerArchiveEnum.STATUS_ENABLED);
        entity.setVersion(version);
        entity.setDeleted(DeletedEnum.NOT_DELETED.getValue());
        entity.setOtherContacts(List.of());
        entity.setOrderCompanyIds(List.of());
        entity.setPcRoleIds(List.of());
        entity.setMobileRoleIds(List.of());
        return entity;
    }

    /**
     * 构造测试用有效权限快照。
     *
     * <p>执行流程：步骤一 -> 组装操作权限码集合与字段授权列表并返回。</p>
     *
     * @param permissions 操作权限码列表
     * @param grants      字段授权项列表
     * @return 权限快照对象
     */
    private static UserPermission permissionOf(List<String> permissions, List<UserPermission.FieldGrant> grants) {
        UserPermission permission = new UserPermission();
        permission.setPermissionList(permissions);
        permission.setFieldPermissions(grants);
        return permission;
    }

    /** 测试用请求用户实现。 */
    record StubRequestUser(Long id, Boolean administratorFlag) implements RequestUser {

        @Override
        public Long getId() {
            return id;
        }

        @Override
        public String getUserName() {
            return "测试用户";
        }

        @Override
        public UserTypeEnum getUserType() {
            return UserTypeEnum.ADMIN_USER;
        }

        @Override
        public String getIp() {
            return "127.0.0.1";
        }

        @Override
        public String getUserAgent() {
            return "JUnit";
        }

        @Override
        public Boolean getAdministratorFlag() {
            return administratorFlag;
        }
    }

    /** 测试字段权限注册：员工姓名来源字段。 */
    @Data
    @FieldResource(value = "systemUser", name = "用户管理", purpose = FieldResource.Purpose.OUTPUT)
    static class TestUserFieldsVO {

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "姓名", editable = true)
        private String realName;
    }

    /** 测试字段权限注册：加工厂图片与联系人字段定义。 */
    @Data
    @FieldResource(value = "partnerFactory", name = "加工厂档案", purpose = FieldResource.Purpose.OUTPUT)
    static class TestFactoryFieldsVO {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true)
        private String name;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编码", editable = true)
        private String code;


        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "图片一", editable = true)
        private Long imageFileId1;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "其他联系人位置", editable = true)
        private Integer otherContactSlot;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "其他联系人姓名", editable = true)
        private String otherContactName;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "其他联系人电话", editable = true)
        private String otherContactPhone;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "其他联系人邮箱", editable = true)
        private String otherContactEmail;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "其他联系人职务", editable = true)
        private String otherContactPosition;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "其他联系人备注", editable = true)
        private String otherContactRemark;
    }

    /** 测试字段权限注册：供应商主附件字段定义。 */
    @Data
    @FieldResource(value = "partnerSupplier", name = "供应商档案", purpose = FieldResource.Purpose.OUTPUT)
    static class TestSupplierFieldsVO {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true)
        private String name;


        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "基本信息附件", editable = true)
        private Long attachmentFileId;
    }

    /** 测试字段权限注册：供应商附件列表文件字段定义。 */
    @Data
    @FieldResource(value = "partnerSupplierAttachment", name = "供应商附件", purpose = FieldResource.Purpose.OUTPUT)
    static class TestSupplierAttachmentFieldsVO {

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "附件文件", editable = true)
        private Long fileId;
    }

    /** 未授权不能推断准入状态，完整授权才执行一次限定本页的批量查询。 */
    @Test
    void admissionStatesRespectBothPagesAndProfileFields() {
        // 供应商列表授权只能读取本身份的准入状态，不能顺带访问加工厂。
        var type = PartnerArchiveEnum.SUPPLIER;
        var ids = List.of(SUPPLIER_ID, SUPPLIER_ID + 1);
        var permissions = List.of(type.getQueryPermission(), "srm:profile:query");
        var identity = new UserPermission.FieldGrant("srmProfile", "archiveType", true, false);
        var status = new UserPermission.FieldGrant("srmProfile", "admitted", true, false);
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(type.getQueryPermission()), List.of(identity, status)));
        assertTrue(service.admissionStates(type, ids).isEmpty());
        RequestUtil.setPermissionSource(() -> permissionOf(permissions, List.of(identity)));
        assertTrue(service.admissionStates(type, ids).isEmpty());
        RequestUtil.setPermissionSource(() -> permissionOf(permissions, List.of(status)));
        assertTrue(service.admissionStates(type, ids).isEmpty());
        RequestUtil.setPermissionSource(() -> permissionOf(permissions, List.of(identity, status)));
        assertTrue(service.admissionStates(PartnerArchiveEnum.FACTORY, ids).isEmpty());
        assertTrue(service.admissionStates(type, List.of()).isEmpty());
        verify(profileService, never()).list(any(Wrapper.class));
        // 两份主档仅一份已准入，返回状态必须区分未准入与不可见。
        var admitted = new ProfileEntity();
        admitted.setArchiveId(SUPPLIER_ID);
        when(profileService.list(any(Wrapper.class))).thenReturn(List.of(admitted));
        assertEquals(Map.of(SUPPLIER_ID, true, SUPPLIER_ID + 1, false), service.admissionStates(type, ids));
        verify(profileService).list(any(Wrapper.class));
    }

    /** 详情资格只读内部办理状态，既不放开状态查询权，也不申请保存行锁。 */
    @Test
    void identityEditUsesInternalAdmissionWithoutGrantingStatus() {
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(), List.of()));
        when(profileService.exists(any(Wrapper.class))).thenReturn(true, false);
        assertFalse(service.allowsIdentityEdit(SUPPLIER_ID));
        assertTrue(service.allowsIdentityEdit(SUPPLIER_ID));
        assertFalse(service.allowsIdentityEdit(null));
        assertTrue(service.admissionStates(PartnerArchiveEnum.SUPPLIER, List.of(SUPPLIER_ID)).isEmpty());
        verify(profileService, times(2)).exists(any(Wrapper.class));
        verify(profileService, never()).list(any(Wrapper.class));
        verify(partnerArchiveDao, never()).admitted(SUPPLIER_ID);
    }

    /** 引用必须同时具备页面查询权、名称权，加工厂还需要编码权。 */
    @Test
    void referenceChecksIdentityFieldsAndActiveExtension() {
        // 外部供方按使用场景授权，即便启停字段意外失配也不能越级引用。
        var grant = new UserPermission.FieldGrant("partnerSupplier", "name", true, false);
        var type = PartnerArchiveEnum.SUPPLIER;
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(type.getQueryPermission()), List.of(grant)));
        var external = new PartnerArchiveEntity();
        external.setId(SUPPLIER_ID);
        external.setName("外部供方");
        external.setOtherContacts(List.of());
        external.setStatus(PartnerArchiveEnum.STATUS_ENABLED);
        when(partnerArchiveDao.selectForUpdate(type.getValue(), SUPPLIER_ID)).thenReturn(external);
        when(partnerArchiveDao.selectExtensionVersionForUpdate(type.getValue(), SUPPLIER_ID)).thenReturn(1);
        for (String mode : List.of("DISPLAY", "REVOKED", "SUSPENDED", "INVALID")) {
            external.setExternalMode(mode);
            assertThrows(BusinessException.class, () -> service.referenceMaterialSupplier(SUPPLIER_ID));
            assertThrows(BusinessException.class, () -> service.referenceName(type, SUPPLIER_ID));
        }
        external.setExternalMode("MATERIAL");
        assertEquals("外部供方", service.referenceMaterialSupplier(SUPPLIER_ID));
        assertThrows(BusinessException.class, () -> service.referenceName(type, SUPPLIER_ID));
        external.setExternalMode("PURCHASE");
        assertEquals("外部供方", service.referenceMaterialSupplier(SUPPLIER_ID));
        assertEquals("外部供方", service.referenceName(type, SUPPLIER_ID));
        external.setStatus(PartnerArchiveEnum.STATUS_DISABLED);
        assertThrows(BusinessException.class, () -> service.referenceMaterialSupplier(SUPPLIER_ID));
        assertThrows(BusinessException.class, () -> service.referenceName(type, SUPPLIER_ID));

        var factory = PartnerArchiveEnum.FACTORY;
        var supplier = PartnerArchiveEnum.SUPPLIER;
        var code = new UserPermission.FieldGrant("partnerFactory", "code", true, false);
        var name = new UserPermission.FieldGrant("partnerFactory", "name", true, false);
        var supplierName = new UserPermission.FieldGrant("partnerSupplier", "name", true, false);
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(), List.of(code, name)));
        assertFalse(service.canReference(factory));
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(factory.getQueryPermission()), List.of(name)));
        assertFalse(service.canReference(factory));
        assertThrows(BusinessException.class, () -> service.referenceName(factory, FACTORY_ID));
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(factory.getQueryPermission(), supplier.getQueryPermission()),
                List.of(name, code, supplierName)));
        assertTrue(service.canReference(factory));
        assertTrue(service.canReference(supplier));
        var row = new PartnerArchiveEntity();
        row.setId(FACTORY_ID);
        row.setName("制衣厂");
        row.setOtherContacts(List.of());
        row.setStatus(PartnerArchiveEnum.STATUS_ENABLED);
        when(partnerArchiveDao.selectForUpdate(factory.getValue(), FACTORY_ID)).thenReturn(row);
        assertThrows(BusinessException.class, () -> service.referenceName(supplier, FACTORY_ID));
        when(partnerArchiveDao.selectExtensionVersionForUpdate(factory.getValue(), FACTORY_ID)).thenReturn(null, 1, 1);
        assertThrows(BusinessException.class, () -> service.referenceName(factory, FACTORY_ID));
        assertEquals("制衣厂", service.referenceName(factory, FACTORY_ID));
        row.setStatus(PartnerArchiveEnum.STATUS_DISABLED);
        assertThrows(BusinessException.class, () -> service.referenceName(factory, FACTORY_ID));
    }
}
