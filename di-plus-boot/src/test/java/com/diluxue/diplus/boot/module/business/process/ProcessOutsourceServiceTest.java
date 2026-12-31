package com.diluxue.diplus.boot.module.business.process;

import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.datachangelog.domain.vo.DataChangeLogVO;
import com.diluxue.diplus.base.module.support.dict.dao.DictDao;
import com.diluxue.diplus.base.module.support.dict.dao.DictDataDao;
import com.diluxue.diplus.base.module.support.dict.domain.entity.DictDataEntity;
import com.diluxue.diplus.base.module.support.dict.domain.entity.DictEntity;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.aps.node.dao.ApsNodeDao;
import com.diluxue.diplus.boot.module.business.aps.node.domain.entity.ApsNodeEntity;
import com.diluxue.diplus.boot.module.business.partner.factory.dao.PartnerFactoryDao;
import com.diluxue.diplus.boot.module.business.partner.factory.service.PartnerFactoryTypeService;
import com.diluxue.diplus.boot.module.business.product.route.dao.ProductItemRouteDao;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import com.diluxue.diplus.boot.module.business.process.outsource.controller.admin.ProcessOutsourceController;
import com.diluxue.diplus.boot.module.business.process.outsource.dao.ProcessOutsourceDao;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.dto.ProcessOutsourceActionDTO;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.dto.ProcessOutsourceAddDTO;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.dto.ProcessOutsourceSwitchDTO;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.dto.ProcessOutsourceUpdateDTO;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.dto.query.ProcessOutsourceQueryDTO;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.entity.ProcessOutsourceEntity;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.vo.ProcessOutsourceExcelVO;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.vo.ProcessOutsourceLogVO;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.vo.ProcessOutsourceVO;
import com.diluxue.diplus.boot.module.business.process.outsource.service.impl.ProcessOutsourceServiceImpl;
import com.diluxue.diplus.boot.module.business.process.outsource.service.impl.ProcessOutsourceSnapshotProvider;
import com.diluxue.diplus.boot.module.system.user.domain.vo.UserVO;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;

import java.io.InputStream;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 外发工序档案核心业务、行内白名单开关、删前加工厂引用拦截、受控日志、XML SQL 与控制器契约单元测试。
 *
 * @author lzl
 * @since 2026/12/24
 */
class ProcessOutsourceServiceTest {

    /** 模拟操作人主键。 */
    private static final long OPERATOR_ID = 1001L;

    /** 外发工序测试主键一（超过 JS 安全整数边界）。 */
    private static final long OUTSOURCE_ID_1 = 3933058779095901001L;

    /** 外发工序测试主键二。 */
    private static final long OUTSOURCE_ID_2 = 3933058779095901002L;

    /** 专管加工厂分类字典项测试主键。 */
    private static final long FACTORY_TYPE_ID = 2933058779095902001L;

    /** 工序组测试主键一。 */
    private static final long GROUP_ID_1 = 2933058779095903001L;

    /** 工序组测试主键二。 */
    private static final long GROUP_ID_2 = 2933058779095903002L;

    /** 启用态工序测试主键。 */
    private static final long OP_ENABLED_ID = 2933058779095904001L;

    /** 停用态工序测试主键。 */
    private static final long OP_DISABLED_ID = 2933058779095904002L;

    /** 模拟外发工序 DAO。 */
    private ProcessOutsourceDao processOutsourceDao;

    /** 模拟平台发号器。 */
    private BizNoUtil bizNoUtil;

    /** 真实构造的外发工序字段权限注册表。 */
    private FieldAccess fieldAccess;

    /** 模拟字典目录 DAO。 */
    private DictDao dictDao;

    /** 模拟字典项 DAO。 */
    private DictDataDao dictDataDao;

    /** 模拟专管加工厂类型服务。 */
    private PartnerFactoryTypeService partnerFactoryTypeService;

    /** 模拟加工厂 DAO。 */
    private PartnerFactoryDao partnerFactoryDao;

    /** 模拟数据变更日志 DAO。 */
    private DataChangeLogDao dataChangeLogDao;

    /** 模拟审计事件发布器。 */
    private AuditEventPublisher auditEventPublisher;

    /** 模拟审计人姓名装配服务。 */
    private UserService auditUsers;

    /** 模拟款工艺路线 DAO（用于删前反向引用锁检）。 */
    private ProductItemRouteDao productItemRouteDao;

    /** 模拟生产节点 DAO（用于删前及交接点不兼容变更反查）。 */
    private ApsNodeDao apsNodeDao;

    /** 被测外发工序服务实现。 */
    private ProcessOutsourceServiceImpl service;

    /**
     * 初始化 MyBatis-Plus 实体元数据，支持离线构造 LambdaWrapper。
     *
     * <p>执行流程：步骤一 -> 注册 ProcessOutsourceEntity、DictEntity 与 DictDataEntity 表元数据。</p>
     */
    @BeforeAll
    static void initMeta() {
        MybatisConfiguration config = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(config, "process-outsource-test");
        TableInfoHelper.initTableInfo(assistant, ProcessOutsourceEntity.class);
        TableInfoHelper.initTableInfo(assistant, DictEntity.class);
        TableInfoHelper.initTableInfo(assistant, DictDataEntity.class);
    }

    /**
     * 为每个测试用例初始化依赖替身、字段权限注册表与被测服务。
     *
     * <p>执行流程：步骤一 -> 创建全部 Mock 依赖 ->
     * 步骤二 -> 注册外发工序及最小桩模型到 FieldAccess ->
     * 步骤三 -> 装配 ProcessOutsourceServiceImpl 并设置默认超级管理员上下文。</p>
     */
    @BeforeEach
    void setUp() {
        processOutsourceDao = mock(ProcessOutsourceDao.class);
        bizNoUtil = mock(BizNoUtil.class);
        dictDao = mock(DictDao.class);
        dictDataDao = mock(DictDataDao.class);
        partnerFactoryTypeService = mock(PartnerFactoryTypeService.class);
        partnerFactoryDao = mock(PartnerFactoryDao.class);
        dataChangeLogDao = mock(DataChangeLogDao.class);
        auditEventPublisher = mock(AuditEventPublisher.class);
        auditUsers = mock(UserService.class);
        productItemRouteDao = mock(ProductItemRouteDao.class);
        apsNodeDao = mock(ApsNodeDao.class);

        fieldAccess = new FieldAccess(
                UserVO.class,
                StubProcessGroupVO.class,
                StubProcessOperationVO.class,
                ProcessOutsourceVO.class,
                ProcessOutsourceAddDTO.class,
                ProcessOutsourceUpdateDTO.class,
                ProcessOutsourceExcelVO.class,
                ProcessOutsourceLogVO.class
        );

        service = new ProcessOutsourceServiceImpl(
                bizNoUtil,
                fieldAccess,
                dictDao,
                dictDataDao,
                partnerFactoryTypeService,
                partnerFactoryDao,
                dataChangeLogDao,
                auditEventPublisher,
                auditUsers,
                productItemRouteDao,
                mock(DataScopeResolver.class)
        );
        ReflectionTestUtils.setField(service, "pageFields", org.mockito.Mockito.mock(PageDesignService.class));
        ReflectionTestUtils.setField(service, "apsNodeDao", apsNodeDao);
        ReflectionTestUtils.setField(service, "baseMapper", processOutsourceDao);
        ReflectionTestUtils.setField(service, "entityClass", ProcessOutsourceEntity.class);
        ReflectionTestUtils.setField(service, "mapperClass", ProcessOutsourceDao.class);

        setCurrentUser(OPERATOR_ID, true, List.of(), List.of());
    }

    /**
     * 清理当前线程上下文，避免测试间状态泄漏。
     *
     * <p>执行流程：步骤一 -> 调用 RequestUtil.remove() 释放线程变量。</p>
     */
    @AfterEach
    void tearDown() {
        RequestUtil.remove();
    }

    /**
     * 验证 3 种固定加工类型同码 001 及历史码 cost-01 兼容、留空自动发 OW 码、交接点与特殊工艺联动规则。
     *
     * <p>执行流程：步骤一 -> 裁片加工留空交接点默认 2 且留空编码自动发 OW 码、isOutsourcingIn 默认 1 ->
     * 步骤二 -> 面料加工固定交接点 6 且拒绝其他交接点，允许三类共存编码 001 及 cost-01 ->
     * 步骤三 -> 外发加工缺 sendType 修改权报 30005、空交接点拒建、businessType 非 4 拒非空特殊工艺、编辑切非 4 自动清空并支持改码。</p>
     */
    @Test
    void createAndUpdateCodeSendTypeAndSpecialProcessRules() {
        // 1. 裁片加工：留空编码自动发 OW 码、留空交接点默认 2、默认启用与外协入库 1
        when(bizNoUtil.generateOrderNo(BizOrderTypeEnum.PROCESS_OUTSOURCE)).thenReturn("OW2612241000010001");
        when(processOutsourceDao.selectCount(any())).thenReturn(0L);
        when(processOutsourceDao.insert(any(ProcessOutsourceEntity.class))).thenAnswer(inv -> {
            ProcessOutsourceEntity row = inv.getArgument(0);
            row.setId(OUTSOURCE_ID_1);
            return 1;
        });

        ProcessOutsourceAddDTO cutPieceDto = new ProcessOutsourceAddDTO();
        cutPieceDto.setOutsourceType(ProcessEnums.OutsourceType.CUT_PIECE.getValue());
        cutPieceDto.setName("激光裁片");
        cutPieceDto.setFactoryTypeId(FACTORY_TYPE_ID);
        cutPieceDto.setPrice(new BigDecimal("1.2500"));
        assertEquals(OUTSOURCE_ID_1, service.create(cutPieceDto));

        ArgumentCaptor<ProcessOutsourceEntity> insertCaptor = ArgumentCaptor.forClass(ProcessOutsourceEntity.class);
        verify(processOutsourceDao).insert(insertCaptor.capture());
        verify(partnerFactoryTypeService).lockAndValidateTypeIds(List.of(FACTORY_TYPE_ID));
        ProcessOutsourceEntity savedCut = insertCaptor.getValue();
        assertEquals("OW2612241000010001", savedCut.getCode());
        assertEquals(ProcessEnums.FLAG_YES, savedCut.getAutoCode());
        assertEquals(ProcessEnums.OutsourceSendType.CUT_PIECE.getValue(), savedCut.getSendType());
        assertEquals(ProcessEnums.EnableStatus.ENABLED.getValue(), savedCut.getStatus());
        assertEquals(ProcessEnums.FLAG_YES, savedCut.getIsOutsourcingIn());
        assertEquals(ProcessEnums.FLAG_NO, savedCut.getIsOutsourceCut());

        // 2. 面料加工：固定交接点 6，显式提交其他交接点拒绝；允许手工码 001 与 cost-01
        ProcessOutsourceAddDTO fabricWrongSend = new ProcessOutsourceAddDTO();
        fabricWrongSend.setOutsourceType(ProcessEnums.OutsourceType.FABRIC.getValue());
        fabricWrongSend.setCode("001");
        fabricWrongSend.setName("面料复合");
        fabricWrongSend.setSendType(ProcessEnums.OutsourceSendType.SEWING.getValue());
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.create(fabricWrongSend)).getErrorCode());

        ProcessOutsourceAddDTO fabricValid = new ProcessOutsourceAddDTO();
        fabricValid.setOutsourceType(ProcessEnums.OutsourceType.FABRIC.getValue());
        fabricValid.setCode("  cost-01  ");
        fabricValid.setName("面料压褶");
        service.create(fabricValid);
        verify(processOutsourceDao, times(2)).insert(insertCaptor.capture());
        ProcessOutsourceEntity savedFabric = insertCaptor.getValue();
        assertEquals("cost-01", savedFabric.getCode());
        assertEquals(ProcessEnums.FLAG_NO, savedFabric.getAutoCode());
        assertEquals(ProcessEnums.OutsourceSendType.FABRIC.getValue(), savedFabric.getSendType());

        // 3. 外发加工：无 sendType 修改权直接拒建（30005）
        setCurrentUser(OPERATOR_ID, false, List.of(ProcessEnums.PERM_OUTSOURCE_CREATE), List.of(
                grant(ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, "outsourceType", true, true),
                grant(ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, "name", true, true),
                grant(ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, "sendType", true, false)
        ));
        ProcessOutsourceAddDTO outsourceNoSendEdit = new ProcessOutsourceAddDTO();
        outsourceNoSendEdit.setOutsourceType(ProcessEnums.OutsourceType.OUTSOURCE.getValue());
        outsourceNoSendEdit.setName("外发整件");
        outsourceNoSendEdit.setSendType(ProcessEnums.OutsourceSendType.OUTSOURCE.getValue());
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> service.create(outsourceNoSendEdit)).getErrorCode());

        // 4. 恢复超管：businessType != 4 拒绝非空 specialProcessType；非外发加工拒绝开启 isOutsourceCut
        setCurrentUser(OPERATOR_ID, true, List.of(), List.of());
        ProcessOutsourceAddDTO badSpecial = new ProcessOutsourceAddDTO();
        badSpecial.setOutsourceType(ProcessEnums.OutsourceType.OUTSOURCE.getValue());
        badSpecial.setName("印花外发");
        badSpecial.setSendType(ProcessEnums.OutsourceSendType.OUTSOURCE.getValue());
        badSpecial.setBusinessType(ProcessEnums.OutsourceBusinessType.PRINTING.getValue());
        badSpecial.setSpecialProcessType(ProcessEnums.SpecialProcessType.PRINTING_ARCHIVE.getValue());
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.create(badSpecial)).getErrorCode());

        ProcessOutsourceAddDTO badCutFlag = new ProcessOutsourceAddDTO();
        badCutFlag.setOutsourceType(ProcessEnums.OutsourceType.CUT_PIECE.getValue());
        badCutFlag.setName("裁片禁开外厂裁剪");
        badCutFlag.setIsOutsourceCut(ProcessEnums.FLAG_YES);
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.create(badCutFlag)).getErrorCode());

        // 5. 编辑约束：禁改 outsourceType、改码后标记手填、businessType 从 4 切为 1 自动清空 specialProcessType
        ProcessOutsourceEntity existing = buildEntity(OUTSOURCE_ID_1,
                ProcessEnums.OutsourceType.OUTSOURCE.getValue(), "OW2612241000010001", ProcessEnums.FLAG_YES, 2);
        existing.setBusinessType(ProcessEnums.OutsourceBusinessType.SPECIAL_PROCESS.getValue());
        existing.setSpecialProcessType(ProcessEnums.SpecialProcessType.EMBROIDERY_ARCHIVE.getValue());
        existing.setOperationIds(List.of(OP_DISABLED_ID));
        when(processOutsourceDao.selectForUpdate(OUTSOURCE_ID_1)).thenReturn(existing);

        ProcessOutsourceUpdateDTO changeType = new ProcessOutsourceUpdateDTO();
        changeType.setId(OUTSOURCE_ID_1);
        changeType.setVersion(2);
        changeType.setOutsourceType(ProcessEnums.OutsourceType.FABRIC.getValue());
        RequestUtil.recordSubmittedProperties(changeType, Set.of("id", "version", "outsourceType"));
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.update(changeType)).getErrorCode());

        ProcessOutsourceUpdateDTO changeAutoCode = new ProcessOutsourceUpdateDTO();
        changeAutoCode.setId(OUTSOURCE_ID_1);
        changeAutoCode.setVersion(2);
        changeAutoCode.setCode("MANUAL-01");
        RequestUtil.recordSubmittedProperties(changeAutoCode, Set.of("id", "version", "code"));
        when(processOutsourceDao.update(any(ProcessOutsourceEntity.class), any())).thenReturn(1);
        service.update(changeAutoCode);
        ArgumentCaptor<ProcessOutsourceEntity> recoded = ArgumentCaptor.forClass(ProcessOutsourceEntity.class);
        verify(processOutsourceDao).update(recoded.capture(), any());
        assertEquals("MANUAL-01", recoded.getValue().getCode());
        assertEquals(ProcessEnums.FLAG_NO, recoded.getValue().getAutoCode());

        ProcessOutsourceUpdateDTO switchBizType = new ProcessOutsourceUpdateDTO();
        switchBizType.setId(OUTSOURCE_ID_1);
        switchBizType.setVersion(2);
        switchBizType.setBusinessType(ProcessEnums.OutsourceBusinessType.PRINTING.getValue());
        RequestUtil.recordSubmittedProperties(switchBizType, Set.of("id", "version", "businessType"));
        service.update(switchBizType);
        verify(processOutsourceDao, times(2)).update(recoded.capture(), any());
        assertNull(recoded.getValue().getAutoCode());
    }

    /**
     * 验证关联工序组与关联工序的有序去重、启用态校验以及编辑其他字段保留历史停用关联。
     *
     * <p>执行流程：步骤一 -> 新建提交重复工序组 ID 与启用工序验证去重保序，新选停用工序被拒 ->
     * 步骤二 -> 编辑其他字段省略 operationIds 时完整保留历史停用工序；显式保留旧停用工序并新增启用工序放行。</p>
     */
    @Test
    void groupAndOperationOrderedDeduplicationAndLegacyDisabledRetention() {
        ProcessOutsourceDao.RefBasicRow g1 = refRow(GROUP_ID_1, "PG01", "裁剪组", null);
        ProcessOutsourceDao.RefBasicRow g2 = refRow(GROUP_ID_2, "PG02", "车缝组", null);
        ProcessOutsourceDao.RefBasicRow opEnabled = refRow(OP_ENABLED_ID, "PO01", "锁边", 1);
        ProcessOutsourceDao.RefBasicRow opDisabled = refRow(OP_DISABLED_ID, "PO02", "旧手工锁边", 0);

        when(processOutsourceDao.selectGroupsByIds(anyCollection())).thenReturn(List.of(g1, g2));
        when(processOutsourceDao.selectOperationsByIds(anyCollection())).thenReturn(List.of(opEnabled, opDisabled));
        when(processOutsourceDao.selectCount(any())).thenReturn(0L);
        when(processOutsourceDao.insert(any(ProcessOutsourceEntity.class))).thenAnswer(inv -> {
            ProcessOutsourceEntity row = inv.getArgument(0);
            row.setId(OUTSOURCE_ID_2);
            return 1;
        });

        ProcessOutsourceAddDTO addDto = new ProcessOutsourceAddDTO();
        addDto.setOutsourceType(ProcessEnums.OutsourceType.CUT_PIECE.getValue());
        addDto.setCode("001");
        addDto.setName("裁片关联测试");
        addDto.setGroupIds(List.of(GROUP_ID_2, GROUP_ID_1, GROUP_ID_2));
        addDto.setOperationIds(List.of(OP_ENABLED_ID, OP_ENABLED_ID));
        service.create(addDto);

        ArgumentCaptor<ProcessOutsourceEntity> captor = ArgumentCaptor.forClass(ProcessOutsourceEntity.class);
        verify(processOutsourceDao).insert(captor.capture());
        assertEquals(List.of(GROUP_ID_2, GROUP_ID_1), captor.getValue().getGroupIds());
        assertEquals(List.of(OP_ENABLED_ID), captor.getValue().getOperationIds());

        // 新建关联已停用工序必须拒绝
        ProcessOutsourceAddDTO addDisabledOp = new ProcessOutsourceAddDTO();
        addDisabledOp.setOutsourceType(ProcessEnums.OutsourceType.CUT_PIECE.getValue());
        addDisabledOp.setCode("002");
        addDisabledOp.setName("停用工序拦截");
        addDisabledOp.setOperationIds(List.of(OP_DISABLED_ID));
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.create(addDisabledOp)).getErrorCode());

        // 编辑时原记录含历史停用工序：保留旧停用工序并新增启用工序放行
        ProcessOutsourceEntity existing = buildEntity(OUTSOURCE_ID_2,
                ProcessEnums.OutsourceType.CUT_PIECE.getValue(), "001", ProcessEnums.FLAG_NO, 1);
        existing.setOperationIds(List.of(OP_DISABLED_ID));
        when(processOutsourceDao.selectForUpdate(OUTSOURCE_ID_2)).thenReturn(existing);
        when(processOutsourceDao.update(any(ProcessOutsourceEntity.class), any())).thenReturn(1);

        ProcessOutsourceUpdateDTO retainUpdate = new ProcessOutsourceUpdateDTO();
        retainUpdate.setId(OUTSOURCE_ID_2);
        retainUpdate.setVersion(1);
        retainUpdate.setOperationIds(List.of(OP_DISABLED_ID, OP_ENABLED_ID));
        RequestUtil.recordSubmittedProperties(retainUpdate, Set.of("id", "version", "operationIds"));
        service.update(retainUpdate);
        ArgumentCaptor<ProcessOutsourceEntity> patchCaptor = ArgumentCaptor.forClass(ProcessOutsourceEntity.class);
        verify(processOutsourceDao).update(patchCaptor.capture(), any());
        assertEquals(List.of(OP_DISABLED_ID, OP_ENABLED_ID), patchCaptor.getValue().getOperationIds());
    }

    /**
     * 验证列表行内白名单 4 项开关的字段白名单、单字段修改权、加工类型边界、乐观锁冲突与返回新版本号。
     *
     * <p>执行流程：步骤一 -> 非白名单字段拒绝 ->
     * 步骤二 -> 缺目标单字段修改权抛 30005 ->
     * 步骤三 -> 非外发加工切换 isOutsourceCut 拒绝、版本号不一致抛 30038 ->
     * 步骤四 -> 正常切换返回 version+1，目标值与原值一致直接返回原 version 且不写库。</p>
     */
    @Test
    void switchFieldWhitelistPermissionTypeGuardAndOptimisticLock() {
        // 1. 非白名单字段（如 defaultQuote）拒绝
        ProcessOutsourceSwitchDTO nonWhitelist = new ProcessOutsourceSwitchDTO();
        nonWhitelist.setId(OUTSOURCE_ID_1);
        nonWhitelist.setVersion(1);
        nonWhitelist.setField("defaultQuote");
        nonWhitelist.setValue(1);
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.switchField(nonWhitelist)).getErrorCode());

        // 2. 缺少 isWholeSew 修改权时直接抛 30005（即使具备 status 修改权）
        setCurrentUser(OPERATOR_ID, false, List.of(ProcessEnums.PERM_OUTSOURCE_UPDATE), List.of(
                grant(ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, "status", true, true),
                grant(ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, "isWholeSew", true, false)
        ));
        ProcessOutsourceSwitchDTO noEditPerm = new ProcessOutsourceSwitchDTO();
        noEditPerm.setId(OUTSOURCE_ID_1);
        noEditPerm.setVersion(1);
        noEditPerm.setField("isWholeSew");
        noEditPerm.setValue(1);
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> service.switchField(noEditPerm)).getErrorCode());

        // 3. 裁片加工拒绝切换 isOutsourceCut
        setCurrentUser(OPERATOR_ID, true, List.of(), List.of());
        ProcessOutsourceEntity cutEntity = buildEntity(OUTSOURCE_ID_1,
                ProcessEnums.OutsourceType.CUT_PIECE.getValue(), "001", ProcessEnums.FLAG_NO, 3);
        when(processOutsourceDao.selectForUpdate(OUTSOURCE_ID_1)).thenReturn(cutEntity);
        ProcessOutsourceSwitchDTO cutSwitch = new ProcessOutsourceSwitchDTO();
        cutSwitch.setId(OUTSOURCE_ID_1);
        cutSwitch.setVersion(3);
        cutSwitch.setField("isOutsourceCut");
        cutSwitch.setValue(1);
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.switchField(cutSwitch)).getErrorCode());

        // 4. 版本号冲突抛 30038
        ProcessOutsourceSwitchDTO staleVersion = new ProcessOutsourceSwitchDTO();
        staleVersion.setId(OUTSOURCE_ID_1);
        staleVersion.setVersion(2);
        staleVersion.setField("status");
        staleVersion.setValue(0);
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT,
                assertThrows(BusinessException.class, () -> service.switchField(staleVersion)).getErrorCode());

        // 5. 外发加工切换 isOutsourceCut 成功并返回最新版本号 4；同值重复切换不写库直接返回原版本 3
        ProcessOutsourceEntity outsourceEntity = buildEntity(OUTSOURCE_ID_2,
                ProcessEnums.OutsourceType.OUTSOURCE.getValue(), "002", ProcessEnums.FLAG_NO, 3);
        outsourceEntity.setIsOutsourceCut(0);
        when(processOutsourceDao.selectForUpdate(OUTSOURCE_ID_2)).thenReturn(outsourceEntity);
        when(processOutsourceDao.update(any(ProcessOutsourceEntity.class), any())).thenReturn(1);

        ProcessOutsourceSwitchDTO validSwitch = new ProcessOutsourceSwitchDTO();
        validSwitch.setId(OUTSOURCE_ID_2);
        validSwitch.setVersion(3);
        validSwitch.setField("isOutsourceCut");
        validSwitch.setValue(1);
        assertEquals(4, service.switchField(validSwitch));

        ProcessOutsourceSwitchDTO noopSwitch = new ProcessOutsourceSwitchDTO();
        noopSwitch.setId(OUTSOURCE_ID_2);
        noopSwitch.setVersion(3);
        noopSwitch.setField("isOutsourceCut");
        noopSwitch.setValue(0);
        assertEquals(3, service.switchField(noopSwitch));
        verify(processOutsourceDao, times(1)).update(any(ProcessOutsourceEntity.class), any());
    }

    /**
     * 验证批量删除的加工厂引用整批拦截、版本冲突拦截及无引用成功逻辑删除与审计投递。
     *
     * <p>执行流程：步骤一 -> 存在未删除加工厂引用时整批拒绝并提示加工厂名称 ->
     * 步骤二 -> 无引用且版本一致时全部逻辑删除并投递删除审计事件。</p>
     */
    @Test
    void deleteBatchBlocksPartnerFactoryReferencesAndDeletesCleanRows() {
        ProcessOutsourceEntity r1 = buildEntity(OUTSOURCE_ID_1,
                ProcessEnums.OutsourceType.OUTSOURCE.getValue(), "001", ProcessEnums.FLAG_NO, 1);
        r1.setName("整件外发A");
        ProcessOutsourceEntity r2 = buildEntity(OUTSOURCE_ID_2,
                ProcessEnums.OutsourceType.OUTSOURCE.getValue(), "002", ProcessEnums.FLAG_NO, 2);
        r2.setName("整件外发B");

        ProcessOutsourceActionDTO action = new ProcessOutsourceActionDTO();
        action.setItems(List.of(target(OUTSOURCE_ID_2, 2), target(OUTSOURCE_ID_1, 1)));
        when(processOutsourceDao.selectByIdsForUpdate(List.of(OUTSOURCE_ID_1, OUTSOURCE_ID_2)))
                .thenReturn(List.of(r1, r2));
        when(partnerFactoryDao.selectReferencingFactoryNamesByProcessId(eq(OUTSOURCE_ID_1), anyInt()))
                .thenReturn(List.of());
        when(partnerFactoryDao.selectReferencingFactoryNamesByProcessId(eq(OUTSOURCE_ID_2), anyInt()))
                .thenReturn(List.of("顺德制衣厂"));

        BusinessException refEx = assertThrows(BusinessException.class, () -> service.deleteBatch(action));
        assertEquals(UserErrorCode.PARAM_ERROR, refEx.getErrorCode());
        assertTrue(refEx.getMessage().contains("顺德制衣厂"));
        verify(processOutsourceDao, never()).logicDeleteByIdAndVersion(anyLong(), anyInt(), anyLong(), any());

        // 解除引用后整批逻辑删除成功并发布两条删除审计事件
        when(partnerFactoryDao.selectReferencingFactoryNamesByProcessId(eq(OUTSOURCE_ID_2), anyInt()))
                .thenReturn(List.of());
        when(processOutsourceDao.logicDeleteByIdAndVersion(anyLong(), anyInt(), anyLong(), any())).thenReturn(1);
        service.deleteBatch(action);
        verify(processOutsourceDao, times(2)).logicDeleteByIdAndVersion(anyLong(), anyInt(), anyLong(), any());
        verify(auditEventPublisher, times(2)).publish(any());
    }

    /**
     * 验证下拉选项防泄露回退 ID、加工厂分类选项权限拦截、全量导出 10,000 行判界、受控日志及快照提供器。
     *
     * <p>执行流程：步骤一 -> 验证 /options 在全权、仅码权、均无权（回退 ID）三种场景下的防泄露标签 ->
     * 步骤二 -> 验证 /factory-type-options 无 factoryTypeId 查看权抛 30005，有权返回启用字典项 ->
     * 步骤三 -> 验证导出空集报 DATA_NOT_EXIST、超 10,000 行报 PARAM_ERROR，受控日志强绑 405 且普通用户隐匿操作人 ID ->
     * 步骤四 -> 验证 ProcessOutsourceSnapshotProvider 仅支持 405 并返回完整快照。</p>
     */
    @Test
    void optionsFactoryTypeOptionsExportLimitsLogsAndSnapshotProvider() {
        ProcessOutsourceEntity item = buildEntity(OUTSOURCE_ID_1,
                ProcessEnums.OutsourceType.OUTSOURCE.getValue(), "001", ProcessEnums.FLAG_NO, 1);
        item.setName("外发车缝");
        when(processOutsourceDao.selectList(any())).thenReturn(List.of(item));

        // 1. 跨类型全权选项：含加工类型标签 + 码 - 名
        List<SelectOptionVO> adminOptions = service.queryOptions(null, true);
        assertEquals(1, adminOptions.size());
        assertEquals("[外发加工] 001 - 外发车缝", adminOptions.get(0).getLabel());

        // 无编码与名称查看权：回退为主键 ID，绝不泄露名称或类型文本
        setCurrentUser(OPERATOR_ID, false, List.of(ProcessEnums.PERM_OUTSOURCE_QUERY), List.of(
                grant(ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, "outsourceType", true, false)
        ));
        List<SelectOptionVO> maskedOptions = service.queryOptions(null, true);
        assertEquals(String.valueOf(OUTSOURCE_ID_1), maskedOptions.get(0).getLabel());

        // 2. /factory-type-options 无 factoryTypeId 查看权抛 30005；有权返回启用字典项
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> service.queryFactoryTypeOptions()).getErrorCode());

        setCurrentUser(OPERATOR_ID, false, List.of(ProcessEnums.PERM_OUTSOURCE_QUERY), List.of(
                grant(ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, "factoryTypeId", true, false)
        ));
        DictEntity managedDict = new DictEntity();
        managedDict.setId(9001L);
        managedDict.setDictCode(ProcessEnums.DICT_PARTNER_FACTORY_TYPE);
        managedDict.setDisabledFlag(false);
        DictDataEntity dictItem = new DictDataEntity();
        dictItem.setId(FACTORY_TYPE_ID);
        dictItem.setDataLabel("印花厂");
        when(dictDao.selectByCode(ProcessEnums.DICT_PARTNER_FACTORY_TYPE)).thenReturn(managedDict);
        when(dictDataDao.selectList(any())).thenReturn(List.of(dictItem));
        List<SelectOptionVO> factoryTypes = service.queryFactoryTypeOptions();
        assertEquals(1, factoryTypes.size());
        assertEquals("印花厂", factoryTypes.get(0).getLabel());

        // 3. 导出判界：空集抛 DATA_NOT_EXIST，10,001 行抛 PARAM_ERROR
        setCurrentUser(OPERATOR_ID, true, List.of(), List.of());
        when(processOutsourceDao.queryExportList(any(), eq(ProcessEnums.MAX_EXPORT_ROWS + 1)))
                .thenReturn(List.of());
        assertEquals(UserErrorCode.DATA_NOT_EXIST,
                assertThrows(BusinessException.class, () -> service.queryExport(new ProcessOutsourceQueryDTO())).getErrorCode());

        List<ProcessOutsourceVO> oversized = new ArrayList<>(ProcessEnums.MAX_EXPORT_ROWS + 1);
        for (int i = 0; i < ProcessEnums.MAX_EXPORT_ROWS + 1; i++) {
            oversized.add(new ProcessOutsourceVO());
        }
        when(processOutsourceDao.queryExportList(any(), eq(ProcessEnums.MAX_EXPORT_ROWS + 1)))
                .thenReturn(oversized);
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.queryExport(new ProcessOutsourceQueryDTO())).getErrorCode());

        // 4. 受控变更日志：强绑业务类型 405，普通用户置空 operatorUserId
        when(processOutsourceDao.selectCount(any())).thenReturn(1L);
        when(processOutsourceDao.exists(any())).thenReturn(true);
        DataChangeLogVO rawLog = new DataChangeLogVO();
        rawLog.setId(8001L);
        rawLog.setTargetDataId(OUTSOURCE_ID_1);
        rawLog.setBusinessType(DataChangeLogBusinessTypeEnum.PROCESS_OUTSOURCE_VALUE);
        rawLog.setOperation("切换外发工序开关");
        rawLog.setOperatorUserId(OPERATOR_ID);
        rawLog.setOperatorUserName("张三");
        rawLog.setCreateTime(LocalDateTime.of(2026, 12, 24, 10, 0));
        when(dataChangeLogDao.queryByTarget(any(Page.class), any(DataChangeLogQueryDTO.class)))
                .thenReturn(List.of(rawLog));

        setCurrentUser(OPERATOR_ID, false, List.of(ProcessEnums.PERM_OUTSOURCE_LOG_QUERY), List.of(
                grant(ProcessOutsourceLogVO.RESOURCE_SYSTEM_USER, "realName", true, false)
        ));
        DataChangeLogQueryDTO logQuery = new DataChangeLogQueryDTO();
        logQuery.setPageNum(1L);
        logQuery.setPageSize(10L);
        PageResult<ProcessOutsourceLogVO> logResult = service.queryLogs(OUTSOURCE_ID_1, logQuery);
        assertEquals(1, logResult.getList().size());
        assertNull(logResult.getList().get(0).getOperatorUserId());
        assertEquals("张三", logResult.getList().get(0).getOperatorUserName());

        // 5. 快照提供器支持 405 并返回只读快照
        ProcessOutsourceSnapshotProvider provider = new ProcessOutsourceSnapshotProvider(processOutsourceDao);
        assertTrue(provider.supports(DataChangeLogBusinessTypeEnum.PROCESS_OUTSOURCE_VALUE));
        assertFalse(provider.supports(DataChangeLogBusinessTypeEnum.PROCESS_GROUP_VALUE));
        when(processOutsourceDao.selectOne(any())).thenReturn(item);
        assertNotNull(provider.snapshot(OUTSOURCE_ID_1));
    }

    /**
     * 离线解析真实 {@code ProcessOutsourceDao.xml} 并反射校验 {@link ProcessOutsourceController} 全部端点与权限契约。
     *
     * <p>执行流程：步骤一 -> 使用 MyBatis XMLMapperBuilder 解析 ProcessOutsourceDao.xml 并渲染全部核心 SQL ->
     * 步骤二 -> 核对逻辑删除条件、FOR UPDATE 与乐观锁条件 ->
     * 步骤三 -> 反射校验控制器 10 个端点的映射路径、权限码与防重注解。</p>
     */
    @Test
    void mapperXmlDynamicSqlAndControllerEndpointsContract() throws Exception {
        Configuration config = new Configuration();
        String resource = "mapper/business/process/ProcessOutsourceDao.xml";
        try (InputStream inputStream = Resources.getResourceAsStream(resource)) {
            com.diluxue.diplus.boot.module.business.ExtensionSqlFixture.register(config);
            XMLMapperBuilder builder = new XMLMapperBuilder(inputStream, config, resource, config.getSqlFragments());
            builder.parse();
        }

        ProcessOutsourceQueryDTO query = new ProcessOutsourceQueryDTO();
        query.setOutsourceType(ProcessEnums.OutsourceType.OUTSOURCE.getValue());
        query.setKeyword("印花");
        query.setFactoryTypeId(FACTORY_TYPE_ID);
        query.setStatus(1);
        BoundSql pageSql = config.getMappedStatement(ProcessOutsourceDao.class.getName() + ".queryPage")
                .getBoundSql(Map.of("query", query));
        String normalizedPage = normalizeSql(pageSql.getSql());
        assertTrue(normalizedPage.contains("o.deleted = 0"));
        assertTrue(normalizedPage.contains("o.outsource_type = ?"));
        assertTrue(normalizedPage.contains("ORDER BY o.create_time DESC, o.id DESC"));

        BoundSql lockSql = config.getMappedStatement(ProcessOutsourceDao.class.getName() + ".selectForUpdate")
                .getBoundSql(Map.of("id", OUTSOURCE_ID_1));
        assertTrue(normalizeSql(lockSql.getSql()).contains("o.deleted = 0 FOR UPDATE"));

        BoundSql batchLockSql = config.getMappedStatement(ProcessOutsourceDao.class.getName() + ".selectByIdsForUpdate")
                .getBoundSql(Map.of("ids", List.of(OUTSOURCE_ID_1, OUTSOURCE_ID_2)));
        assertTrue(normalizeSql(batchLockSql.getSql()).contains("ORDER BY o.id ASC FOR UPDATE"));

        BoundSql delSql = config.getMappedStatement(ProcessOutsourceDao.class.getName() + ".logicDeleteByIdAndVersion")
                .getBoundSql(Map.of("id", OUTSOURCE_ID_1, "expectedVersion", 1,
                        "updateBy", OPERATOR_ID, "updateTime", LocalDateTime.now()));
        String normalizedDel = normalizeSql(delSql.getSql());
        assertTrue(normalizedDel.contains("deleted = 1"));
        assertTrue(normalizedDel.contains("version = version + 1"));
        assertTrue(normalizedDel.contains("AND version = ?"));

        BoundSql factoryTypeRefSql = config.getMappedStatement(ProcessOutsourceDao.class.getName() + ".existsByFactoryTypeId")
                .getBoundSql(Map.of("factoryTypeId", FACTORY_TYPE_ID));
        assertTrue(normalizeSql(factoryTypeRefSql.getSql()).contains("o.deleted = 0 AND o.factory_type_id = ?"));

        // 反射校验控制器 10 个 REST 端点、权限码与 @RepeatSubmit
        Method pageMethod = ProcessOutsourceController.class.getMethod("queryPage", ProcessOutsourceQueryDTO.class);
        assertArrayEquals(new String[]{"/page"}, pageMethod.getAnnotation(GetMapping.class).value());
        assertArrayEquals(new String[]{ProcessEnums.PERM_OUTSOURCE_QUERY}, pageMethod.getAnnotation(SaCheckPermission.class).value());

        Method detailMethod = ProcessOutsourceController.class.getMethod("queryDetail", Long.class);
        assertArrayEquals(new String[]{"/{id}"}, detailMethod.getAnnotation(GetMapping.class).value());
        assertArrayEquals(new String[]{ProcessEnums.PERM_OUTSOURCE_QUERY}, detailMethod.getAnnotation(SaCheckPermission.class).value());

        Method createMethod = ProcessOutsourceController.class.getMethod("create", ProcessOutsourceAddDTO.class);
        assertNotNull(createMethod.getAnnotation(PostMapping.class));
        assertNotNull(createMethod.getAnnotation(RepeatSubmit.class));
        assertArrayEquals(new String[]{ProcessEnums.PERM_OUTSOURCE_CREATE}, createMethod.getAnnotation(SaCheckPermission.class).value());

        Method updateMethod = ProcessOutsourceController.class.getMethod("update", ProcessOutsourceUpdateDTO.class);
        assertNotNull(updateMethod.getAnnotation(PutMapping.class));
        assertNotNull(updateMethod.getAnnotation(RepeatSubmit.class));
        assertArrayEquals(new String[]{ProcessEnums.PERM_OUTSOURCE_UPDATE}, updateMethod.getAnnotation(SaCheckPermission.class).value());

        Method switchMethod = ProcessOutsourceController.class.getMethod("updateSwitchField", ProcessOutsourceSwitchDTO.class);
        assertArrayEquals(new String[]{"/switch"}, switchMethod.getAnnotation(PutMapping.class).value());
        assertNotNull(switchMethod.getAnnotation(RepeatSubmit.class));
        assertArrayEquals(new String[]{ProcessEnums.PERM_OUTSOURCE_UPDATE}, switchMethod.getAnnotation(SaCheckPermission.class).value());

        Method deleteMethod = ProcessOutsourceController.class.getMethod("delete", ProcessOutsourceActionDTO.class);
        assertNotNull(deleteMethod.getAnnotation(DeleteMapping.class));
        assertNotNull(deleteMethod.getAnnotation(RepeatSubmit.class));
        assertArrayEquals(new String[]{ProcessEnums.PERM_OUTSOURCE_DELETE}, deleteMethod.getAnnotation(SaCheckPermission.class).value());

        Method exportMethod = ProcessOutsourceController.class.getMethod(
                "exportExcel", ProcessOutsourceQueryDTO.class, HttpServletResponse.class);
        assertArrayEquals(new String[]{"/exports"}, exportMethod.getAnnotation(GetMapping.class).value());
        assertArrayEquals(new String[]{ProcessEnums.PERM_OUTSOURCE_EXPORT}, exportMethod.getAnnotation(SaCheckPermission.class).value());

        Method optionsMethod = ProcessOutsourceController.class.getMethod("queryOptions", Integer.class, Boolean.class, List.class);
        assertArrayEquals(new String[]{"/options"}, optionsMethod.getAnnotation(GetMapping.class).value());
        assertArrayEquals(new String[]{ProcessEnums.PERM_OUTSOURCE_QUERY}, optionsMethod.getAnnotation(SaCheckPermission.class).value());

        Method factoryTypeOptionsMethod = ProcessOutsourceController.class.getMethod("queryFactoryTypeOptions");
        assertArrayEquals(new String[]{"/factory-type-options"}, factoryTypeOptionsMethod.getAnnotation(GetMapping.class).value());
        assertArrayEquals(new String[]{ProcessEnums.PERM_OUTSOURCE_QUERY}, factoryTypeOptionsMethod.getAnnotation(SaCheckPermission.class).value());

        Method logsMethod = ProcessOutsourceController.class.getMethod("queryLogs", Long.class, DataChangeLogQueryDTO.class);
        assertArrayEquals(new String[]{"/{id}/logs"}, logsMethod.getAnnotation(GetMapping.class).value());
        assertArrayEquals(new String[]{ProcessEnums.PERM_OUTSOURCE_LOG_QUERY}, logsMethod.getAnnotation(SaCheckPermission.class).value());
    }

    /**
     * 验证外发工序下拉按交接点过滤、sendType 查看权校验以及生产节点删改反向引用拦截。
     *
     * <p>执行流程：步骤一 -> 校验 handoverPoints=[2,4] 过滤、非法值拒绝与缺少 sendType 查看权抛 30005 ->
     * 步骤二 -> 校验交接点 2->3 被来源 3/4 节点引用时拒绝、2->4 允许、无 3/4 引用时 2->3 允许 ->
     * 步骤三 -> 校验批量删除被生产节点单选或多选引用时整批拒绝且不写库。</p>
     */
    @Test
    void queryOptionsHandoverPointsAndApsNodeReverseGuards() {
        ProcessOutsourceEntity cutOutsource = buildEntity(OUTSOURCE_ID_1,
                ProcessEnums.OutsourceType.CUT_PIECE.getValue(), "001", ProcessEnums.FLAG_NO, 1);
        cutOutsource.setName("激光裁片外发");
        cutOutsource.setSendType(ProcessEnums.OutsourceSendType.CUT_PIECE.getValue());
        when(processOutsourceDao.selectList(any())).thenReturn(List.of(cutOutsource));

        // 1. 传入合法交接点 [2, 4] 放行；传入非法交接点 [99] 拒绝
        List<SelectOptionVO> filtered = service.queryOptions(null, true, List.of(2, 4));
        assertEquals(1, filtered.size());
        assertEquals("[裁片加工] 001 - 激光裁片外发", filtered.get(0).getLabel());

        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.queryOptions(null, true, List.of(99))).getErrorCode());

        // 2. 缺少 processOutsource.sendType 查看权时，按交接点过滤必须抛 30005；省略交接点仍允许
        setCurrentUser(OPERATOR_ID, false, List.of(ProcessEnums.PERM_OUTSOURCE_QUERY), List.of(
                grant(ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, "name", true, false)
        ));
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> service.queryOptions(null, true, List.of(2, 4))).getErrorCode());
        assertEquals(1, service.queryOptions(null, true, null).size());

        // 3. 恢复超管：交接点 2 -> 3 被来源 3/4 生产节点引用时拒绝；2 -> 4 允许；无 3/4 引用时 2 -> 3 允许
        setCurrentUser(OPERATOR_ID, true, List.of(), List.of());
        ProcessOutsourceEntity existing = buildEntity(OUTSOURCE_ID_1,
                ProcessEnums.OutsourceType.OUTSOURCE.getValue(), "001", ProcessEnums.FLAG_NO, 1);
        existing.setSendType(2);
        when(processOutsourceDao.selectForUpdate(OUTSOURCE_ID_1)).thenReturn(existing);
        when(processOutsourceDao.update(any(ProcessOutsourceEntity.class), any())).thenReturn(1);
        when(apsNodeDao.existsByExternalProcessInSources(
                eq(OUTSOURCE_ID_1),
                eq(List.of(ApsNodeEntity.SourceType.PRODUCE_RECORD.getValue(),
                        ApsNodeEntity.SourceType.WORKSHOP_HANDOVER.getValue()))))
                .thenReturn(true);

        ProcessOutsourceUpdateDTO toThree = new ProcessOutsourceUpdateDTO();
        toThree.setId(OUTSOURCE_ID_1);
        toThree.setVersion(1);
        toThree.setSendType(3);
        RequestUtil.recordSubmittedProperties(toThree, Set.of("id", "version", "sendType"));
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.update(toThree)).getErrorCode());

        // 2 -> 4 仍在允许交接点集合内，放行更新
        ProcessOutsourceUpdateDTO toFour = new ProcessOutsourceUpdateDTO();
        toFour.setId(OUTSOURCE_ID_1);
        toFour.setVersion(1);
        toFour.setSendType(4);
        RequestUtil.recordSubmittedProperties(toFour, Set.of("id", "version", "sendType"));
        service.update(toFour);
        verify(processOutsourceDao, times(1)).update(any(ProcessOutsourceEntity.class), any());

        // 无来源 3/4 引用时允许 2 -> 3
        when(apsNodeDao.existsByExternalProcessInSources(
                eq(OUTSOURCE_ID_1),
                eq(List.of(ApsNodeEntity.SourceType.PRODUCE_RECORD.getValue(),
                        ApsNodeEntity.SourceType.WORKSHOP_HANDOVER.getValue()))))
                .thenReturn(false);
        service.update(toThree);
        verify(processOutsourceDao, times(2)).update(any(ProcessOutsourceEntity.class), any());

        // 4. 批量删除被生产节点单选或多选引用时整批拒绝
        ProcessOutsourceEntity r1 = buildEntity(OUTSOURCE_ID_1,
                ProcessEnums.OutsourceType.OUTSOURCE.getValue(), "001", ProcessEnums.FLAG_NO, 1);
        ProcessOutsourceEntity r2 = buildEntity(OUTSOURCE_ID_2,
                ProcessEnums.OutsourceType.OUTSOURCE.getValue(), "002", ProcessEnums.FLAG_NO, 2);
        ProcessOutsourceActionDTO action = new ProcessOutsourceActionDTO();
        action.setItems(List.of(target(OUTSOURCE_ID_1, 1), target(OUTSOURCE_ID_2, 2)));
        when(processOutsourceDao.selectByIdsForUpdate(List.of(OUTSOURCE_ID_1, OUTSOURCE_ID_2)))
                .thenReturn(List.of(r1, r2));
        when(partnerFactoryDao.selectReferencingFactoryNamesByProcessId(anyLong(), anyInt())).thenReturn(List.of());
        when(productItemRouteDao.selectReferencingItemCodesByOutsourceIds(anyCollection(), anyInt(), any())).thenReturn(List.of());
        when(apsNodeDao.existsByExternalProcessIds(List.of(OUTSOURCE_ID_1, OUTSOURCE_ID_2))).thenReturn(true);

        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.deleteBatch(action)).getErrorCode());
        verify(processOutsourceDao, never()).logicDeleteByIdAndVersion(anyLong(), anyInt(), anyLong(), any());
    }

    /** 构造基础外发工序实体测试样本。 */
    private ProcessOutsourceEntity buildEntity(long id, int outsourceType, String code, int autoCode, int version) {
        ProcessOutsourceEntity entity = new ProcessOutsourceEntity();
        entity.setId(id);
        entity.setOutsourceType(outsourceType);
        entity.setCode(code);
        entity.setAutoCode(autoCode);
        entity.setName("测试外发工序");
        entity.setSendType(outsourceType == ProcessEnums.OutsourceType.FABRIC.getValue() ? 6 : 2);
        entity.setGroupIds(List.of());
        entity.setOperationIds(List.of());
        entity.setStatus(ProcessEnums.EnableStatus.ENABLED.getValue());
        entity.setIsOutsourceCut(0);
        entity.setIsWholeSew(0);
        entity.setIsWholeOutsource(0);
        entity.setBackBySecondCard(0);
        entity.setIsOutsourcingIn(1);
        entity.setIsScanInFilter(0);
        entity.setDefaultQuote(0);
        entity.setDefaultItemQuote(0);
        entity.setDefaultOrderQuote(0);
        entity.setVersion(version);
        entity.setDeleted(0);
        return entity;
    }

    /** 构造批量删除定位项。 */
    private ProcessOutsourceActionDTO.Target target(long id, int version) {
        ProcessOutsourceActionDTO.Target target = new ProcessOutsourceActionDTO.Target();
        target.setId(id);
        target.setVersion(version);
        return target;
    }

    /** 构造工序组或工序基础投影样本。 */
    private ProcessOutsourceDao.RefBasicRow refRow(long id, String code, String name, Integer status) {
        ProcessOutsourceDao.RefBasicRow row = new ProcessOutsourceDao.RefBasicRow();
        row.setId(id);
        row.setCode(code);
        row.setName(name);
        row.setStatus(status);
        return row;
    }

    /** 设置当前线程请求用户与权限上下文。 */
    private void setCurrentUser(long userId, boolean admin, List<String> perms,
                                List<UserPermission.FieldGrant> fieldGrants) {
        RequestUtil.remove();
        RequestUser user = new StubRequestUser(userId, admin);
        UserPermission permission = new UserPermission();
        permission.setPermissionList(perms);
        permission.setFieldPermissions(fieldGrants);
        RequestUtil.setRequestUser(user);
        RequestUtil.setPermissionSource(() -> permission);
        RequestUtil.setSessionVerifier(() -> {
        });
    }

    /** 构造字段权限授予项。 */
    private UserPermission.FieldGrant grant(String resource, String field, boolean view, boolean edit) {
        return new UserPermission.FieldGrant(resource, field, view, edit);
    }

    /** 折叠空白以便稳定断言动态 SQL 结构。 */
    private String normalizeSql(String sql) {
        return sql.replaceAll("\\s+", " ").trim();
    }

    /** 测试用工序组最小字段权限桩类（避免与 T2 编译耦合）。 */
    @FieldResource(value = ProcessEnums.RESOURCE_PROCESS_GROUP, name = "工序组档案", purpose = FieldResource.Purpose.OUTPUT)
    private static final class StubProcessGroupVO {

        /** 工序组编码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编码", editable = true, order = 1)
        private String code;

        /** 工序组名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true, order = 2)
        private String name;
    }

    /** 测试用工序档案最小字段权限桩类（避免与 T2 编译耦合）。 */
    @FieldResource(value = ProcessEnums.RESOURCE_PROCESS_OPERATION, name = "工序档案", purpose = FieldResource.Purpose.OUTPUT)
    private static final class StubProcessOperationVO {

        /** 工序编码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编码", editable = true, order = 1)
        private String code;

        /** 工序名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true, order = 2)
        private String name;

        /** 工序启停状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "启停状态", editable = true, order = 3)
        private Integer status;
    }

    /** 测试认证用户替身。 */
    private record StubRequestUser(long userId, boolean admin) implements RequestUser {

        @Override
        public Long getId() {
            return userId;
        }

        @Override
        public String getUserName() {
            return "外发工序测试员";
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
            return admin;
        }
    }
}
