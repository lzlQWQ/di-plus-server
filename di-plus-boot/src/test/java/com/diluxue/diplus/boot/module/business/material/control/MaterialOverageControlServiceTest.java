package com.diluxue.diplus.boot.module.business.material.control;

import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.config.JsonConfig;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.dict.dao.DictDataDao;
import com.diluxue.diplus.base.module.support.dict.domain.entity.DictDataEntity;
import com.diluxue.diplus.base.module.support.excelimport.enumeration.ExcelImportStatusEnum;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.vo.ExcelImportResultVO;
import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.material.category.dao.MaterialCategoryDao;
import com.diluxue.diplus.boot.module.business.material.category.domain.dto.MaterialCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.category.domain.entity.MaterialCategoryEntity;
import com.diluxue.diplus.boot.module.business.material.category.service.impl.MaterialCategoryServiceImpl;
import com.diluxue.diplus.boot.module.business.material.control.constant.MaterialOverageControlEnums;
import com.diluxue.diplus.boot.module.business.material.control.dao.MaterialOverageControlDao;
import com.diluxue.diplus.boot.module.business.material.control.domain.dto.MaterialOverageControlActionDTO;
import com.diluxue.diplus.boot.module.business.material.control.domain.dto.MaterialOverageControlBatchSaveDTO;
import com.diluxue.diplus.boot.module.business.material.control.domain.dto.MaterialOverageControlImportDTO;
import com.diluxue.diplus.boot.module.business.material.control.domain.dto.MaterialOverageControlRowDTO;
import com.diluxue.diplus.boot.module.business.material.control.domain.dto.query.MaterialOverageControlQueryDTO;
import com.diluxue.diplus.boot.module.business.material.control.domain.dto.query.MaterialOverageSupplierQueryDTO;
import com.diluxue.diplus.boot.module.business.material.control.domain.entity.MaterialOverageControlEntity;
import com.diluxue.diplus.boot.module.business.material.control.domain.vo.MaterialOverageControlSupplierVO;
import com.diluxue.diplus.boot.module.business.material.control.domain.vo.MaterialOverageControlVO;
import com.diluxue.diplus.boot.module.business.material.control.service.MaterialOverageControlImporter;
import com.diluxue.diplus.boot.module.business.material.control.service.MaterialOverageControlService;
import com.diluxue.diplus.boot.module.business.material.control.service.impl.MaterialOverageControlServiceImpl;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialItemUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.material.item.service.impl.MaterialItemServiceImpl;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.dao.PartnerArchiveDao;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.MappedStatement;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DeadlockLoserDataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.InputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 物料超数控制核心业务规则、并发锁序、15 列同步导入及面辅料/分类反向引用拦截单元测试。
 *
 * @author lzl
 * @since 2026/12/24
 */
class MaterialOverageControlServiceTest {

    private final FieldAccess fieldAccess = MvcConfig.fieldAccess();
    private final ObjectMapper objectMapper = buildMapper(fieldAccess);
    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private MaterialOverageControlDao controlDao;
    private DataScopeResolver dataScopeResolver;
    private PartnerArchiveDao partnerArchiveDao;
    private MaterialItemDao materialItemDao;
    private MaterialCategoryDao materialCategoryDao;
    private DictDataDao dictDataDao;
    private UserService userService;
    private DataChangeLogDao dataChangeLogDao;
    private AuditEventPublisher auditEventPublisher;
    private MaterialOverageControlServiceImpl service;

    @BeforeAll
    static void initTableInfo() {
        MybatisConfiguration config = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(config, "");
        TableInfoHelper.initTableInfo(assistant, MaterialOverageControlEntity.class);
        TableInfoHelper.initTableInfo(assistant, MaterialItemEntity.class);
        TableInfoHelper.initTableInfo(assistant, MaterialCategoryEntity.class);
        TableInfoHelper.initTableInfo(assistant, PartnerArchiveEntity.class);
        TableInfoHelper.initTableInfo(assistant, DictDataEntity.class);
    }

    @BeforeEach
    void setUp() {
        controlDao = mock(MaterialOverageControlDao.class);
        dataScopeResolver = mock(DataScopeResolver.class);
        partnerArchiveDao = mock(PartnerArchiveDao.class);
        materialItemDao = mock(MaterialItemDao.class);
        materialCategoryDao = mock(MaterialCategoryDao.class);
        dictDataDao = mock(DictDataDao.class);
        userService = mock(UserService.class);
        dataChangeLogDao = mock(DataChangeLogDao.class);
        auditEventPublisher = mock(AuditEventPublisher.class);

        service = new MaterialOverageControlServiceImpl(
                fieldAccess, dataScopeResolver, partnerArchiveDao, materialItemDao,
                materialCategoryDao, dictDataDao, userService, dataChangeLogDao, auditEventPublisher);
        ReflectionTestUtils.setField(service, "pageFields", org.mockito.Mockito.mock(PageDesignService.class));
        ReflectionTestUtils.setField(service, "baseMapper", controlDao);
        ReflectionTestUtils.setField(service, "entityClass", MaterialOverageControlEntity.class);

        when(dataScopeResolver.resolve(DataScopeTypeEnum.MATERIAL_ITEM))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of(), null, List.of()));
        when(dataScopeResolver.resolve(DataScopeTypeEnum.MATERIAL_ACCESSORY))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of(), null, List.of()));
        when(controlDao.selectByDimensionForUpdate(anyInt(), anyLong(), anyInt(), anyLong(), anyLong(), anyInt()))
                .thenReturn(List.of());
        when(controlDao.insert(any(MaterialOverageControlEntity.class))).thenAnswer(inv -> {
            MaterialOverageControlEntity e = inv.getArgument(0);
            if (e.getId() == null) {
                e.setId(99001L);
            }
            return 1;
        });
        when(controlDao.update(any(MaterialOverageControlEntity.class), any())).thenReturn(1);
    }

    @AfterEach
    void tearDown() {
        RequestUtil.remove();
    }

    /** 供应商表头与关键词同时进入数据库分页，拒绝无权字段及未登记的排序。 */
    @Test
    void appliesSupplierHeadersBeforePagingAndRechecksSourcePermissions() {
        bindAdmin();
        MaterialOverageSupplierQueryDTO query = new MaterialOverageSupplierQueryDTO();
        query.setPageNum(2L);
        query.setPageSize(20L);
        query.setKeyword("华纺");
        PageParam.HeaderFilter filter = new PageParam.HeaderFilter();
        filter.setField("code");
        filter.setValue("S_1%");
        query.setHeaderFilters(List.of(filter));
        PageParam.HeaderSort sort = new PageParam.HeaderSort();
        sort.setField("name");
        sort.setAsc(true);
        query.setHeaderSort(sort);
        when(partnerArchiveDao.selectPage(any(Page.class), any())).thenAnswer(inv -> {
            Page<PartnerArchiveEntity> page = inv.getArgument(0);
            LambdaQueryWrapper<PartnerArchiveEntity> wrapper = inv.getArgument(1);
            String sql = wrapper.getSqlSegment().replace("`", "").replaceAll("\\s+", " ");
            assertTrue(sql.contains("archive_type =") && sql.contains("code LIKE") && sql.contains("name LIKE"));
            assertTrue(sql.replace(", ", ",").contains("ORDER BY name ASC,create_time DESC,id DESC"), sql);
            assertTrue(wrapper.getParamNameValuePairs().containsValue("%S\\_1\\%%"));
            assertEquals(2L, page.getCurrent());
            page.setTotal(24L);
            return page;
        });
        assertEquals(24L, service.querySupplierPage(query).getTotal());
        sort.setField("status");
        assertThrows(BusinessException.class, () -> service.querySupplierPage(query));
        sort.setField("name");
        bindUser(Set.of(MaterialOverageControlEnums.PERM_QUERY, "partner:supplier:query"),
                List.of(grantField("partnerSupplier", "code", true, false)));
        assertThrows(BusinessException.class, () -> service.querySupplierPage(query));
        filter.setField("name");
        query.setHeaderSort(null);
        assertThrows(BusinessException.class, () -> service.querySupplierPage(query));
        verify(partnerArchiveDao, times(1)).selectPage(any(), any());
    }

    /** 场景 1：按供应商控制禁止出库/领料 6 类单据，且 overLimit=0 拒绝。 */
    @Test
    void rejectsSupplierOutboundDataTypesAndZeroOverLimit() {
        bindAdmin();
        stubActiveSupplier(1001L);

        // 供应商主体禁用 5..10（出库/领料类）
        for (int blockedType : List.of(5, 6, 7, 8, 9, 10)) {
            MaterialOverageControlBatchSaveDTO dto = newBatch(1, 1, 1001L,
                    newRow(blockedType, 1, new BigDecimal("0"), new BigDecimal("100"),
                            new BigDecimal("5"), null, null));
            BusinessException ex = assertThrows(BusinessException.class, () -> service.saveBatch(dto));
            assertEquals(UserErrorCode.PARAM_ERROR, ex.getErrorCode());
        }

        // overLimit = 0 必须拒绝
        MaterialOverageControlBatchSaveDTO zeroLimit = newBatch(1, 1, 1001L,
                newRow(1, 1, new BigDecimal("0"), new BigDecimal("100"),
                        new BigDecimal("5"), null, BigDecimal.ZERO));
        BusinessException limitEx = assertThrows(BusinessException.class, () -> service.saveBatch(zeroLimit));
        assertEquals(UserErrorCode.PARAM_ERROR, limitEx.getErrorCode());
        assertTrue(limitEx.getMessage().contains("超数上限"));
    }

    /** 场景 2：具体物料与物料分类的品类一致校验（面料单据不可绑定辅料/辅料分类）。 */
    @Test
    void enforcesMaterialAndCategoryFabricAccessoryConsistency() {
        bindAdmin();
        stubActiveMaterial(2001L, true, 10L, 1L);
        MaterialOverageControlRowDTO row = newRow(1, 1, new BigDecimal("0"), new BigDecimal("50"),
                new BigDecimal("2"), null, null);
        row.setMaterialId(2001L);
        MaterialOverageControlBatchSaveDTO dto = newBatch(2, 1, 0L, row);
        BusinessException ex = assertThrows(BusinessException.class, () -> service.saveBatch(dto));
        assertEquals(UserErrorCode.PARAM_ERROR, ex.getErrorCode());
        assertTrue(ex.getMessage().contains("品类不匹配"));

        // 按物料分类：辅料分类（字典值 '拉链'）不可配面料采购单（dataType=1）
        MaterialCategoryEntity cat = new MaterialCategoryEntity();
        cat.setId(3001L);
        cat.setKindId(88L);
        cat.setDisabledFlag(false);
        when(materialCategoryDao.selectList(any())).thenReturn(List.of(cat));
        DictDataEntity dict = new DictDataEntity();
        dict.setId(88L);
        dict.setDataValue("拉链");
        when(dictDataDao.selectList(any())).thenReturn(List.of(dict));

        MaterialOverageControlRowDTO catRow = newRow(1, 2, null, new BigDecimal("100"),
                null, new BigDecimal("5"), null);
        catRow.setCategoryId(3001L);
        MaterialOverageControlBatchSaveDTO catDto = newBatch(2, 2, 0L, catRow);
        BusinessException catEx = assertThrows(BusinessException.class, () -> service.saveBatch(catDto));
        assertEquals(UserErrorCode.PARAM_ERROR, catEx.getErrorCode());
        assertTrue(catEx.getMessage().contains("品类不匹配"));
    }

    /** 场景 3：D01 切换 controlType 清空原有非空 overQty/overRate（含 0 值）必须具备被清空字段修改权。 */
    @Test
    void enforcesD01ClearPermissionWhenSwitchingControlTypeIncludingZeroValue() throws Exception {
        // 原记录 controlType=1, overQty=0（0 是有效非空值！）
        MaterialOverageControlEntity old = existingEntity(5001L, 0, 2, 0L, 1, 0L, 0L, 1,
                1, null, BigDecimal.ZERO, new BigDecimal("10"), new BigDecimal("100"));
        when(controlDao.selectByIdsForUpdate(List.of(5001L))).thenReturn(List.of(old));

        // 授予 controlType 与 overRate 修改权，刻意不授 overQty 修改权
        bindUser(Set.of(MaterialOverageControlEnums.PERM_UPDATE), List.of(
                grant("controlType", true, true),
                grant("overRate", true, true),
                grant("overQty", true, false)
        ));

        MaterialOverageControlBatchSaveDTO dto = objectMapper.readValue("""
                {
                  "billType": 2,
                  "mateType": 1,
                  "providerId": "0",
                  "rows": [
                    {
                      "id": "5001",
                      "version": 0,
                      "controlType": 2,
                      "overRate": "5"
                    }
                  ]
                }
                """, MaterialOverageControlBatchSaveDTO.class);

        BusinessException ex = assertThrows(BusinessException.class, () -> service.saveBatch(dto));
        assertEquals(UserErrorCode.NO_PERMISSION, ex.getErrorCode());
        assertTrue(ex.getMessage().contains("超数值"));

        // 补授 overQty 修改权后切换成功，并显式清空 overQty
        bindUser(Set.of(MaterialOverageControlEnums.PERM_UPDATE), List.of(
                grant("controlType", true, true),
                grant("overRate", true, true),
                grant("overQty", true, true)
        ));
        service.saveBatch(dto);
        verify(controlDao, times(1)).update(any(MaterialOverageControlEntity.class), any());
    }

    /** 编辑行仅修改动态字段也必须使用原规则主键和版本，不能被静态差异检查吞掉。 */
    @Test
    void extensionOnlyBatchRowUsesExistingRecordAndAdvancesVersion() throws Exception {
        bindAdmin();
        var old = existingEntity(5001L, 0, 2, 0L, 1, 0L, 0L, 1,
                1, null, BigDecimal.ZERO, new BigDecimal("10"), new BigDecimal("100"));
        when(controlDao.selectByIdsForUpdate(List.of(5001L))).thenReturn(List.of(old));
        var dto = objectMapper.readValue("""
                {"billType":2,"mateType":1,"providerId":"0",
                 "rows":[{"id":"5001","version":0,"extensions":{"ext_1":["春季"]}}]}
                """, MaterialOverageControlBatchSaveDTO.class);
        var design = mock(PageDesignService.class);
        ReflectionTestUtils.setField(service, "pageFields", design);
        when(design.save("materialControl", 5001L, java.util.Map.of("ext_1", List.of("春季")), false)).thenReturn(true);
        service.saveBatch(dto);
        verify(design).save("materialControl", 5001L, java.util.Map.of("ext_1", List.of("春季")), false);
        verify(controlDao).update(any(MaterialOverageControlEntity.class), any());
    }

    /** 场景 4：同维度区间重叠拦截（部分重叠与双无界）与相邻不重叠 (0,100] + (100,200] 放行。 */
    @Test
    void blocksOverlappingIntervalsAndAllowsAdjacentNonOverlapping() {
        bindAdmin();
        MaterialOverageControlRowDTO r1 = newRow(1, 1, new BigDecimal("0"), new BigDecimal("100"),
                new BigDecimal("2"), null, null);
        MaterialOverageControlRowDTO r2 = newRow(1, 1, new BigDecimal("100"), new BigDecimal("200"),
                new BigDecimal("3"), null, null);
        // 首尾相接允许通过
        service.saveBatch(newBatch(2, 1, 0L, r1, r2));
        verify(controlDao, times(2)).insert(any(MaterialOverageControlEntity.class));

        // 部分重叠 (0, 100] 与 (50, 150] 必须拒绝
        MaterialOverageControlRowDTO overlap = newRow(1, 1, new BigDecimal("50"), new BigDecimal("150"),
                new BigDecimal("4"), null, null);
        BusinessException ex1 = assertThrows(BusinessException.class,
                () -> service.saveBatch(newBatch(2, 1, 0L, r1, overlap)));
        assertEquals(UserErrorCode.PARAM_ERROR, ex1.getErrorCode());
        assertTrue(ex1.getMessage().contains("重叠"));

        // 双无界与库内已有区间重叠必须拒绝
        MaterialOverageControlEntity dbExisting = existingEntity(6001L, 0, 2, 0L, 1, 0L, 0L, 1,
                1, null, new BigDecimal("5"), null, null);
        when(controlDao.selectByDimensionForUpdate(2, 0L, 1, 0L, 0L, 1)).thenReturn(List.of(dbExisting));
        MaterialOverageControlRowDTO unbounded = newRow(1, 1, null, null, new BigDecimal("1"), null, null);
        BusinessException ex2 = assertThrows(BusinessException.class,
                () -> service.saveBatch(newBatch(2, 1, 0L, unbounded)));
        assertEquals(UserErrorCode.PARAM_ERROR, ex2.getErrorCode());
        assertTrue(ex2.getMessage().contains("重叠"));
    }

    /** 场景 5：编辑规则切换维度时按字典序锁定全部旧维度与新维度，并将死锁/唯一冲突转译为 30038。 */
    @Test
    void locksOldAndNewDimensionsInLexicographicalOrderAndTranslatesConcurrencyErrors() throws Exception {
        bindAdmin();
        // 旧记录在 dataType=3，修改后迁至 dataType=1；字典序应先锁 dataType=1 再锁 dataType=3
        MaterialOverageControlEntity old = existingEntity(7001L, 1, 2, 0L, 1, 0L, 0L, 3,
                1, null, new BigDecimal("5"), new BigDecimal("0"), new BigDecimal("100"));
        when(controlDao.selectByIdsForUpdate(List.of(7001L))).thenReturn(List.of(old));

        MaterialOverageControlBatchSaveDTO dto = objectMapper.readValue("""
                {
                  "billType": 2,
                  "mateType": 1,
                  "providerId": "0",
                  "rows": [
                    { "id": "7001", "version": 1, "dataType": 1 }
                  ]
                }
                """, MaterialOverageControlBatchSaveDTO.class);

        service.saveBatch(dto);
        InOrder order = inOrder(controlDao);
        order.verify(controlDao).selectByDimensionForUpdate(2, 0L, 1, 0L, 0L, 1);
        order.verify(controlDao).selectByDimensionForUpdate(2, 0L, 1, 0L, 0L, 3);

        // 模拟 InnoDB 死锁与唯一键冲突，必须转为 AUTHORIZATION_CONFLICT (30038)
        doThrow(new DeadlockLoserDataAccessException("deadlock", new RuntimeException()))
                .when(controlDao).selectByDimensionForUpdate(2, 0L, 1, 0L, 0L, 1);
        BusinessException dlEx = assertThrows(BusinessException.class, () -> service.saveBatch(dto));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, dlEx.getErrorCode());

        doReturn(List.of()).when(controlDao).selectByDimensionForUpdate(2, 0L, 1, 0L, 0L, 1);
        doThrow(new DuplicateKeyException("uk_active_exact_range"))
                .when(controlDao).update(any(MaterialOverageControlEntity.class), any());
        BusinessException dupEx = assertThrows(BusinessException.class, () -> service.saveBatch(dto));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, dupEx.getErrorCode());
    }

    /** 场景 6：批量审核、撤审与独立删除在前置状态不符或版本冲突时整批拒绝。 */
    @Test
    void auditUnauditAndDeleteRejectWholeBatchOnStateOrVersionMismatch() {
        bindAdmin();
        MaterialOverageControlEntity pending = existingEntity(8001L, 0, 2, 0L, 1, 0L, 0L, 1,
                1, null, new BigDecimal("2"), null, null);
        MaterialOverageControlEntity approved = existingEntity(8002L, 0, 2, 0L, 1, 0L, 0L, 2,
                1, null, new BigDecimal("2"), null, null);
        approved.setCheckState(MaterialOverageControlEnums.CheckState.APPROVED.getValue());

        when(controlDao.selectByIdsForUpdate(List.of(8001L, 8002L))).thenReturn(List.of(pending, approved));

        MaterialOverageControlActionDTO action = actionOf(8001L, 0, 8002L, 0);
        // 含已审核行时，批量审核与批量删除均整批拒绝且不写库
        assertThrows(BusinessException.class, () -> service.audit(action));
        assertThrows(BusinessException.class, () -> service.delete(action));
        assertThrows(BusinessException.class, () -> service.unaudit(action));
        verify(controlDao, never()).conditionalUpdateAudit(any(), any(), any(), any(), any(), any(), any(), any());
        verify(controlDao, never()).softDeleteByIdAndVersion(any(), any(), any(), any());

        // 全部待审核且版本一致时，批量审核成功
        approved.setCheckState(MaterialOverageControlEnums.CheckState.PENDING.getValue());
        when(controlDao.conditionalUpdateAudit(any(), eq(0), eq(1), any(), any(), eq(0), any(), any())).thenReturn(1);
        service.audit(action);
        verify(controlDao, times(2)).conditionalUpdateAudit(any(), eq(0), eq(1), any(), any(), eq(0), any(), any());
    }

    /** 场景 7：面辅料 201/202 越界行在列表隐藏码名并标记 materialReadonly，编辑其他字段不误清、改物料关联被拒绝。 */
    @Test
    void protectsOutOfScopeMaterialRowsInPageAndBatchUpdate() throws Exception {
        // 普通用户：面料 201 仅本人(userId=100)，辅料 202 全量
        bindUser(Set.of(MaterialOverageControlEnums.PERM_QUERY, MaterialOverageControlEnums.PERM_UPDATE,
                "material:item:query", "material:accessory:query"), List.of(
                grant("materialId", true, true),
                grant("remark", true, true),
                grantField("materialItem", "code", true, false),
                grantField("materialItem", "name", true, false),
                grantField("materialAccessory", "code", true, false),
                grantField("materialAccessory", "name", true, false)
        ));
        when(dataScopeResolver.resolve(DataScopeTypeEnum.MATERIAL_ITEM))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 100L, List.of(), null, List.of()));
        when(dataScopeResolver.resolve(DataScopeTypeEnum.MATERIAL_ACCESSORY))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 100L, List.of(), null, List.of()));

        // 面料 2001 归他人创建（createBy=999），超出 201 范围
        MaterialItemEntity outOfScopeFabric = new MaterialItemEntity();
        outOfScopeFabric.setId(2001L);
        outOfScopeFabric.setAccessoryFlag(false);
        outOfScopeFabric.setDisabledFlag(false);
        outOfScopeFabric.setCreateBy(999L);
        outOfScopeFabric.setDepartmentId(20L);
        when(materialItemDao.selectList(any())).thenReturn(List.of(outOfScopeFabric));

        MaterialOverageControlVO vo = new MaterialOverageControlVO();
        vo.setId(9001L);
        vo.setMaterialId(2001L);
        vo.setMaterialCode("SECRET-FAB");
        vo.setMaterialName("机密面料");
        vo.setAccessoryFlag(0);
        when(controlDao.queryPage(any(Page.class), any(), any())).thenReturn(List.of(vo));

        MaterialOverageControlQueryDTO query = new MaterialOverageControlQueryDTO();
        query.setPageNum(1L);
        query.setPageSize(10L);
        query.setBillType(2);
        query.setMateType(1);
        PageResult<MaterialOverageControlVO> page = service.queryPage(query);
        MaterialOverageControlVO row = page.getList().get(0);
        assertNull(row.getMaterialCode(), "超 201 范围面料编码必须隐藏");
        assertNull(row.getMaterialName(), "超 201 范围面料名称必须隐藏");
        assertNull(row.getAccessoryFlag(), "超范围品类标志置空防推算");
        assertTrue(Boolean.TRUE.equals(row.getMaterialReadonly()));

        // 编辑该行：试图改动 materialId 必须拒绝
        MaterialOverageControlEntity old = existingEntity(9001L, 0, 2, 0L, 1, 2001L, 0L, 1,
                1, null, new BigDecimal("5"), null, null);
        when(controlDao.selectByIdsForUpdate(List.of(9001L))).thenReturn(List.of(old));

        MaterialOverageControlBatchSaveDTO tamperMat = objectMapper.readValue("""
                {
                  "billType": 2, "mateType": 1, "providerId": "0",
                  "rows": [{ "id": "9001", "version": 0, "materialId": "0" }]
                }
                """, MaterialOverageControlBatchSaveDTO.class);
        BusinessException ex = assertThrows(BusinessException.class, () -> service.saveBatch(tamperMat));
        assertEquals(UserErrorCode.NO_PERMISSION, ex.getErrorCode());

        // 编辑该行其他字段（remark）：放行且不误清原 materialId=2001L
        MaterialOverageControlBatchSaveDTO editRemark = objectMapper.readValue("""
                {
                  "billType": 2, "mateType": 1, "providerId": "0",
                  "rows": [{ "id": "9001", "version": 0, "remark": "更新备注" }]
                }
                """, MaterialOverageControlBatchSaveDTO.class);
        service.saveBatch(editRemark);
        ArgumentCaptor<MaterialOverageControlEntity> patchCap = ArgumentCaptor.forClass(MaterialOverageControlEntity.class);
        verify(controlDao).update(patchCap.capture(), any());
        assertEquals(2001L, patchCap.getValue().getMaterialId());
        assertEquals("更新备注", patchCap.getValue().getRemark());
    }

    /** 场景 8：15 列同步导入整批校验（含错误不落库、批内重叠拦截、全对一次调用 saveImported）。 */
    @Test
    void importerValidatesAllRowsAndDelegatesSaveOnceWhenValid() {
        bindAdmin();
        MaterialOverageControlService delegateService = mock(MaterialOverageControlService.class);
        MaterialOverageControlImporter importer = new MaterialOverageControlImporter(
                validator, fieldAccess, dataScopeResolver, delegateService,
                controlDao, partnerArchiveDao, materialItemDao, materialCategoryDao, dictDataDao);
        when(controlDao.selectList(any())).thenReturn(List.of());

        // 1. 批内两行重叠区间 -> 返回 VALIDATION_FAILED 且绝不调用 saveImported
        ExcelImportRequestDTO<MaterialOverageControlImportDTO> invalidReq = new ExcelImportRequestDTO<>();
        invalidReq.setRows(List.of(
                importRow(2, "物料", "", "按物料", "", "", "面料采购", "", "0", "100", "物料数量", "", "5", "", "1", "行1"),
                importRow(3, "物料", "", "按物料", "", "", "面料采购", "", "50", "150", "物料数量", "", "8", "0", "2", "行2")
        ));
        ExcelImportResultVO<MaterialOverageControlImportDTO> failed = importer.importRows(invalidReq);
        assertEquals(ExcelImportStatusEnum.VALIDATION_FAILED, failed.getStatus());
        assertEquals(0, failed.getSavedCount());
        assertEquals(2, failed.getInvalidCount());
        verify(delegateService, never()).saveImported(anyList());

        // 2. 修正后不重叠且合法 -> 返回 SUCCESS 且仅调用一次 saveImported
        ExcelImportRequestDTO<MaterialOverageControlImportDTO> validReq = new ExcelImportRequestDTO<>();
        validReq.setRows(List.of(
                importRow(2, "物料", "", "按物料", "", "", "面料采购", "", "0", "100", "物料数量", "", "5", "20", "1", "行1"),
                importRow(3, "物料", "", "按物料", "", "", "面料采购", "", "100", "200", "比例", "10", "", "30", "2", "行2")
        ));
        ExcelImportResultVO<MaterialOverageControlImportDTO> ok = importer.importRows(validReq);
        assertEquals(ExcelImportStatusEnum.SUCCESS, ok.getStatus());
        assertEquals(2, ok.getSavedCount());
        verify(delegateService, times(1)).saveImported(anyList());
    }

    /** 场景 9：面辅料删除与物料分类删停反向引用拦截。 */
    @Test
    void blocksMaterialItemDeleteAndCategoryDeleteOrDisableWhenReferencedByOverageControl() {
        bindAdmin();
        // 1. 面辅料删除反向拦截
        BasicWarehouseDao warehouseDao = mock(BasicWarehouseDao.class);
        when(warehouseDao.lockRoot()).thenReturn(1L);
        DataScopeOperations scopes = mock(DataScopeOperations.class);
        MaterialItemServiceImpl itemService = new MaterialItemServiceImpl(
                fieldAccess, null, null, null, null, null, null, scopes, dataScopeResolver, controlDao);
        ReflectionTestUtils.setField(itemService, "baseMapper", materialItemDao);
        ReflectionTestUtils.setField(itemService, "entityClass", MaterialItemEntity.class);
        ReflectionTestUtils.setField(itemService, "warehouses", warehouseDao);

        MaterialItemEntity lockedItem = new MaterialItemEntity();
        lockedItem.setId(2001L);
        lockedItem.setVersion(1);
        when(materialItemDao.lockVersion(eq(2001L), any())).thenReturn(1);
        when(materialItemDao.accessory(2001L)).thenReturn(false);
        when(materialItemDao.selectOne(any())).thenReturn(lockedItem);
        when(materialItemDao.selectOne(any(), eq(true))).thenReturn(lockedItem);
        when(scopes.query(any(com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper.class), any(), any()))
                .thenAnswer(inv -> inv.getArgument(0));
        when(materialItemDao.referencedByLocation(2001L)).thenReturn(false);
        when(controlDao.existsByMaterialIds(List.of(2001L))).thenReturn(true);

        MaterialItemUpdateDTO deleteItemInput = new MaterialItemUpdateDTO();
        deleteItemInput.setId(2001L);
        deleteItemInput.setVersion(1);
        try (var archive = mockStatic(MaterialArchive.class)) {
            archive.when(MaterialArchive::current).thenReturn(MaterialArchive.FABRIC);
            BusinessException itemEx = assertThrows(BusinessException.class, () -> itemService.delete(deleteItemInput));
            assertEquals(UserErrorCode.PARAM_ERROR, itemEx.getErrorCode());
            assertTrue(itemEx.getMessage().contains("物料超数控制"));
        }

        // 2. 物料分类删除与停用反向拦截
        MaterialCategoryServiceImpl categoryService = new MaterialCategoryServiceImpl(
                fieldAccess, dictDataDao, mock(BizNoUtil.class), controlDao);
        ReflectionTestUtils.setField(categoryService, "baseMapper", materialCategoryDao);
        ReflectionTestUtils.setField(categoryService, "entityClass", MaterialCategoryEntity.class);

        MaterialCategoryEntity lockedCat = new MaterialCategoryEntity();
        lockedCat.setId(3001L);
        lockedCat.setVersion(2);
        lockedCat.setDisabledFlag(false);
        when(materialCategoryDao.lockVersion(3001L)).thenReturn(2);
        when(materialCategoryDao.selectById(3001L)).thenReturn(lockedCat);
        when(materialCategoryDao.referenced(3001L)).thenReturn(false);
        when(controlDao.existsByCategoryId(3001L)).thenReturn(true);

        MaterialCategoryUpdateDTO deleteCatInput = new MaterialCategoryUpdateDTO();
        deleteCatInput.setId(3001L);
        deleteCatInput.setVersion(2);
        BusinessException catDelEx = assertThrows(BusinessException.class, () -> categoryService.delete(deleteCatInput));
        assertEquals(UserErrorCode.PARAM_ERROR, catDelEx.getErrorCode());
        assertTrue(catDelEx.getMessage().contains("物料超数控制"));

        MaterialCategoryUpdateDTO.Status disableCatInput = new MaterialCategoryUpdateDTO.Status();
        disableCatInput.setId(3001L);
        disableCatInput.setVersion(2);
        disableCatInput.setDisabledFlag(true);
        BusinessException catDisEx = assertThrows(BusinessException.class, () -> categoryService.updateStatus(disableCatInput));
        assertEquals(UserErrorCode.PARAM_ERROR, catDisEx.getErrorCode());
        assertTrue(catDisEx.getMessage().contains("物料超数控制"));
    }

    /** 场景 10（R06）：库内大区间 (0,100] 包裹批内多小区间 (10,20] 与 (30,50] 时，全部小区间行均报重叠错误不漏报。 */
    @Test
    void importerReportsAllNestedSubIntervalsOverlappingWideDbRange() {
        bindAdmin();
        MaterialOverageControlService delegateService = mock(MaterialOverageControlService.class);
        MaterialOverageControlImporter importer = new MaterialOverageControlImporter(
                validator, fieldAccess, dataScopeResolver, delegateService,
                controlDao, partnerArchiveDao, materialItemDao, materialCategoryDao, dictDataDao);

        // 库内已有宽区间 (0, 100]
        MaterialOverageControlEntity dbWide = existingEntity(6100L, 0, 2, 0L, 1, 0L, 0L, 1,
                1, null, new BigDecimal("5"), new BigDecimal("0"), new BigDecimal("100"));
        when(controlDao.selectList(any())).thenReturn(List.of(dbWide));

        ExcelImportRequestDTO<MaterialOverageControlImportDTO> nestedReq = new ExcelImportRequestDTO<>();
        nestedReq.setRows(List.of(
                importRow(2, "物料", "", "按物料", "", "", "面料采购", "", "10", "20", "物料数量", "", "2", "", "1", "小区间1"),
                importRow(3, "物料", "", "按物料", "", "", "面料采购", "", "30", "50", "物料数量", "", "3", "", "2", "小区间2")
        ));
        ExcelImportResultVO<MaterialOverageControlImportDTO> res = importer.importRows(nestedReq);
        assertEquals(ExcelImportStatusEnum.VALIDATION_FAILED, res.getStatus());
        assertEquals(0, res.getSavedCount());
        assertEquals(2, res.getInvalidCount(), "被宽区间包裹的两条小区间必须全部报错，不得漏报第二条");
        assertEquals(Boolean.FALSE, res.getRows().get(0).getValid());
        assertEquals(Boolean.FALSE, res.getRows().get(1).getValid());
        verify(delegateService, never()).saveImported(anyList());
    }

    /** 场景 11（R08 + 空导出 DATA_NOT_EXIST）：列表/供应商搜索严格按查看权与 201/202 范围防侧信道，空导出报 DATA_NOT_EXIST。 */
    @Test
    void guardsSearchSideChannelByScopesAndFieldPermissionsAndUsesDataNotExistForEmptyExport() {
        // 1. 普通用户：仅具面料 201(SELF) 查询权与编码查看权；无辅料查询权、无供应商/分类/备注查看权
        ResolvedDataScope selfFabricScope = new ResolvedDataScope(
                ResolvedDataScope.Kind.SELF, 100L, List.of(), null, List.of());
        ResolvedDataScope noneAccessoryScope = new ResolvedDataScope(
                ResolvedDataScope.Kind.NONE, 100L, List.of(), null, List.of());
        when(dataScopeResolver.resolve(DataScopeTypeEnum.MATERIAL_ITEM)).thenReturn(selfFabricScope);
        when(dataScopeResolver.resolve(DataScopeTypeEnum.MATERIAL_ACCESSORY)).thenReturn(noneAccessoryScope);

        bindUser(Set.of(MaterialOverageControlEnums.PERM_QUERY, "material:item:query"), List.of(
                grant("materialId", true, false),
                grantField("materialItem", "code", true, false)
        ));
        when(controlDao.queryPage(any(Page.class), any(), any())).thenReturn(List.of());

        MaterialOverageControlQueryDTO query = new MaterialOverageControlQueryDTO();
        query.setPageNum(1L);
        query.setPageSize(10L);
        query.setBillType(2);
        query.setMateType(1);
        query.setKeyword("SECRET");
        PageParam.HeaderFilter matCodeFilter = new PageParam.HeaderFilter();
        matCodeFilter.setField("materialCode");
        matCodeFilter.setValue("FAB");
        query.setHeaderFilters(List.of(matCodeFilter));

        service.queryPage(query);

        ArgumentCaptor<MaterialOverageControlDao.QueryFilterScope> scopeCap =
                ArgumentCaptor.forClass(MaterialOverageControlDao.QueryFilterScope.class);
        verify(controlDao).queryPage(any(Page.class), any(), scopeCap.capture());
        MaterialOverageControlDao.QueryFilterScope captured = scopeCap.getValue();
        assertTrue(captured.canSearchFabricCode());
        assertFalse(captured.canSearchFabricName());
        assertEquals(selfFabricScope, captured.fabricScope());
        assertFalse(captured.canSearchAccessoryCode());
        assertFalse(captured.canSearchAccessoryName());
        assertEquals(noneAccessoryScope, captured.accessoryScope());
        assertFalse(captured.canSearchSupplierCode());
        assertFalse(captured.canSearchSupplierName());
        assertFalse(captured.canSearchCategoryCode());
        assertFalse(captured.canSearchCategoryName());
        assertFalse(captured.canSearchRemark());

        // 2. 撤销面料来源查询权后，使用 materialCode 表头筛选必须被拒绝
        bindUser(Set.of(MaterialOverageControlEnums.PERM_QUERY), List.of(
                grant("materialId", true, false),
                grantField("materialItem", "code", true, false)
        ));
        BusinessException headerEx = assertThrows(BusinessException.class, () -> service.queryPage(query));
        assertEquals(UserErrorCode.NO_PERMISSION, headerEx.getErrorCode());

        // 3. 左侧供应商列表：无 code/name 查看权传 keyword 时直接返回空页，不触发数据库匹配
        MaterialOverageSupplierQueryDTO supplierQuery = new MaterialOverageSupplierQueryDTO();
        supplierQuery.setPageNum(1L);
        supplierQuery.setPageSize(10L);
        supplierQuery.setKeyword("SUP-SECRET");
        PageResult<MaterialOverageControlSupplierVO> blockedSuppliers = service.querySupplierPage(supplierQuery);
        assertTrue(blockedSuppliers.getList().isEmpty());
        verify(partnerArchiveDao, never()).selectPage(any(), any());

        // 4. 空导出统一返回 DATA_NOT_EXIST
        bindAdmin();
        when(controlDao.queryExportList(any(), any(), anyInt())).thenReturn(List.of());
        MaterialOverageControlQueryDTO exportQuery = new MaterialOverageControlQueryDTO();
        exportQuery.setBillType(2);
        exportQuery.setMateType(1);
        BusinessException exportEx = assertThrows(BusinessException.class, () -> service.queryExportData(exportQuery));
        assertEquals(UserErrorCode.DATA_NOT_EXIST, exportEx.getErrorCode());
    }

    /** 场景 12（R09）：真实加载 MaterialOverageControlDao.xml 验证 OGNL 对 QueryFilterScope 全部分支求值与 SQL 裁剪正确。 */
    @Test
    void evaluatesDaoXmlOgnlWithoutErrorAcrossAllScopesAndPermissionCombinations() throws Exception {
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        ClassPathResource xml = new ClassPathResource("mapper/business/material/MaterialOverageControlDao.xml");
        try (InputStream in = xml.getInputStream()) {
            com.diluxue.diplus.boot.module.business.ExtensionSqlFixture.register(configuration);
            new XMLMapperBuilder(in, configuration, xml.getPath(), configuration.getSqlFragments()).parse();
        }
        String ns = MaterialOverageControlDao.class.getName();
        MappedStatement pageMs = configuration.getMappedStatement(ns + ".queryPage");
        MappedStatement exportMs = configuration.getMappedStatement(ns + ".queryExportList");

        // 1. 受限组合：仅面料编码可搜（SELF 范围）、辅料/供应商/分类/备注均不可搜（NONE 范围）
        MaterialOverageControlQueryDTO restrictedQuery = new MaterialOverageControlQueryDTO();
        restrictedQuery.setBillType(2);
        restrictedQuery.setMateType(1);
        restrictedQuery.setKeyword("FAB");
        PageParam.HeaderFilter codeFilter = new PageParam.HeaderFilter();
        codeFilter.setField("materialCode");
        codeFilter.setValue("FAB");
        PageParam.HeaderFilter nameFilter = new PageParam.HeaderFilter();
        nameFilter.setField("materialName");
        nameFilter.setValue("棉");
        restrictedQuery.setHeaderFilters(List.of(codeFilter, nameFilter));
        PageParam.HeaderSort codeSort = new PageParam.HeaderSort();
        codeSort.setField("materialCode");
        codeSort.setAsc(true);
        restrictedQuery.setHeaderSort(codeSort);

        MaterialOverageControlDao.QueryFilterScope restrictedScope = new MaterialOverageControlDao.QueryFilterScope(
                false, false,
                true, false, new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 100L, List.of(), null, List.of()),
                false, false, new ResolvedDataScope(ResolvedDataScope.Kind.NONE, 100L, List.of(), null, List.of()),
                false, false, false
        );
        Map<String, Object> restrictedParams = new HashMap<>();
        restrictedParams.put("query", restrictedQuery);
        restrictedParams.put("filterScope", restrictedScope);
        restrictedParams.put("limit", 10001);

        BoundSql restrictedPageSql = pageMs.getBoundSql(restrictedParams);
        String sql1 = restrictedPageSql.getSql();
        String whereAndOrderSql = sql1.substring(sql1.indexOf("WHERE"));
        assertTrue(whereAndOrderSql.contains("mi.accessory_flag = 0"), "面料有编码查看权时应包含面料分支");
        assertTrue(whereAndOrderSql.contains("mi.create_by = ?"), "SELF 范围必须落到 mi.create_by 过滤");
        assertFalse(whereAndOrderSql.contains("mi.accessory_flag = 1"), "辅料无查看权时 WHERE/ORDER BY 不得生成辅料分支");
        assertFalse(whereAndOrderSql.contains("pa.code LIKE"), "无供应商编码查看权时不得生成供应商编码匹配");
        assertFalse(whereAndOrderSql.contains("mc.code LIKE"), "无分类编码查看权时不得生成分类编码匹配");
        assertFalse(whereAndOrderSql.contains("moc.remark LIKE"), "无备注查看权时不得生成备注匹配");

        // 2. 遍历全部五种 ResolvedDataScope.Kind 与全开权限，覆盖 queryPage、queryExportList 与 materialName 排序
        PageParam.HeaderSort nameSort = new PageParam.HeaderSort();
        nameSort.setField("materialName");
        nameSort.setAsc(false);
        restrictedQuery.setHeaderSort(nameSort);

        List<ResolvedDataScope> allKinds = List.of(
                new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of(), null, List.of()),
                new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 100L, List.of(), null, List.of()),
                new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, 100L, List.of(10L, 20L), null, List.of()),
                new ResolvedDataScope(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 100L, List.of(10L, 20L), null, List.of()),
                new ResolvedDataScope(ResolvedDataScope.Kind.NONE, 100L, List.of(), null, List.of())
        );
        for (ResolvedDataScope scope : allKinds) {
            MaterialOverageControlDao.QueryFilterScope fullScope = new MaterialOverageControlDao.QueryFilterScope(
                    true, true,
                    true, true, scope,
                    true, true, scope,
                    true, true, true
            );
            Map<String, Object> params = new HashMap<>();
            params.put("query", restrictedQuery);
            params.put("filterScope", fullScope);
            params.put("limit", 10001);

            String pageSql = pageMs.getBoundSql(params).getSql();
            String exportSql = exportMs.getBoundSql(params).getSql();
            assertTrue(pageSql.contains("pa.code LIKE") && pageSql.contains("mc.name LIKE") && pageSql.contains("moc.remark LIKE"));
            assertTrue(exportSql.contains("LIMIT ?"));
            if (scope.kind() == ResolvedDataScope.Kind.DEPARTMENTS) {
                assertTrue(pageSql.contains("mi.department_id IN"));
            } else if (scope.kind() == ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS) {
                assertTrue(pageSql.contains("mi.create_by = ? OR mi.department_id IN"));
            } else if (scope.kind() == ResolvedDataScope.Kind.NONE) {
                assertTrue(pageSql.contains("AND 1 = 0"));
            }
        }
    }

    private static ObjectMapper buildMapper(FieldAccess access) {
        JsonConfig jsonConfig = new JsonConfig();
        ReflectionTestUtils.setField(jsonConfig, "fieldAccess", access);
        Jackson2ObjectMapperBuilder builder = new Jackson2ObjectMapperBuilder();
        jsonConfig.customizer().customize(builder);
        return builder.build();
    }

    private void bindAdmin() {
        RequestUtil.setRequestUser(testUser(1L, true));
        UserPermission permission = new UserPermission();
        permission.setPermissionList(List.of());
        permission.setFieldPermissions(List.of());
        RequestUtil.setPermissionSource(() -> permission);
        RequestUtil.setSessionVerifier(() -> { });
    }

    private void bindUser(Set<String> perms, List<UserPermission.FieldGrant> grants) {
        RequestUtil.setRequestUser(testUser(100L, false));
        UserPermission permission = new UserPermission();
        permission.setPermissionList(new ArrayList<>(perms));
        permission.setFieldPermissions(grants);
        RequestUtil.setPermissionSource(() -> permission);
        RequestUtil.setSessionVerifier(() -> { });
    }

    private RequestUser testUser(long id, boolean admin) {
        return new RequestUser() {
            @Override
            public Long getId() {
                return id;
            }

            @Override
            public UserTypeEnum getUserType() {
                return UserTypeEnum.ADMIN_USER;
            }

            @Override
            public String getUserName() {
                return admin ? "admin" : "user_" + id;
            }

            @Override
            public Boolean getAdministratorFlag() {
                return admin;
            }

            @Override
            public String getIp() {
                return "127.0.0.1";
            }

            @Override
            public String getUserAgent() {
                return "JUnit";
            }
        };
    }

    private UserPermission.FieldGrant grant(String field, boolean view, boolean edit) {
        return grantField(MaterialOverageControlEnums.RESOURCE_MATERIAL_CONTROL, field, view, edit);
    }

    private UserPermission.FieldGrant grantField(String resource, String field, boolean view, boolean edit) {
        return new UserPermission.FieldGrant(resource, field, view, edit);
    }

    private void stubActiveSupplier(Long id) {
        PartnerArchiveEntity supplier = new PartnerArchiveEntity();
        supplier.setId(id);
        supplier.setArchiveType(PartnerArchiveEnum.SUPPLIER_VALUE);
        supplier.setStatus(PartnerArchiveEnum.STATUS_ENABLED);
        when(partnerArchiveDao.selectList(any())).thenReturn(List.of(supplier));
    }

    private void stubActiveMaterial(Long id, boolean accessory, Long deptId, Long createBy) {
        MaterialItemEntity mat = new MaterialItemEntity();
        mat.setId(id);
        mat.setAccessoryFlag(accessory);
        mat.setDisabledFlag(false);
        mat.setDepartmentId(deptId);
        mat.setCreateBy(createBy);
        when(materialItemDao.selectList(any())).thenReturn(List.of(mat));
    }

    private MaterialOverageControlBatchSaveDTO newBatch(int billType, int mateType, long providerId,
                                                        MaterialOverageControlRowDTO... rows) {
        MaterialOverageControlBatchSaveDTO dto = new MaterialOverageControlBatchSaveDTO();
        dto.setBillType(billType);
        dto.setMateType(mateType);
        dto.setProviderId(providerId);
        dto.setRows(List.of(rows));
        return dto;
    }

    private MaterialOverageControlRowDTO newRow(int dataType, int controlType, BigDecimal minQty, BigDecimal maxQty,
                                                BigDecimal overQty, BigDecimal overRate, BigDecimal overLimit) {
        MaterialOverageControlRowDTO row = new MaterialOverageControlRowDTO();
        row.setDataType(dataType);
        row.setControlType(controlType);
        row.setMinQty(minQty);
        row.setMaxQty(maxQty);
        if (overQty != null) {
            row.setOverQty(overQty);
        }
        if (overRate != null) {
            row.setOverRate(overRate);
        }
        if (overLimit != null) {
            row.setOverLimit(overLimit);
        }
        return row;
    }

    private MaterialOverageControlEntity existingEntity(Long id, int version, int billType, long providerId,
                                                        int mateType, long materialId, long categoryId, int dataType,
                                                        int controlType, BigDecimal overRate, BigDecimal overQty,
                                                        BigDecimal minQty, BigDecimal maxQty) {
        MaterialOverageControlEntity e = new MaterialOverageControlEntity();
        e.setId(id);
        e.setVersion(version);
        e.setBillType(billType);
        e.setProviderId(providerId);
        e.setMateType(mateType);
        e.setMaterialId(materialId);
        e.setCategoryId(categoryId);
        e.setDataType(dataType);
        e.setSuperNumberType(1);
        e.setSortOrder(0);
        e.setControlType(controlType);
        e.setOverRate(overRate);
        e.setOverQty(overQty);
        e.setMinQty(minQty);
        e.setMaxQty(maxQty);
        e.setRemark("");
        e.setCheckState(MaterialOverageControlEnums.CheckState.PENDING.getValue());
        return e;
    }

    private MaterialOverageControlActionDTO actionOf(Long id1, int ver1, Long id2, int ver2) {
        MaterialOverageControlActionDTO.Item i1 = new MaterialOverageControlActionDTO.Item();
        i1.setId(id1);
        i1.setVersion(ver1);
        MaterialOverageControlActionDTO.Item i2 = new MaterialOverageControlActionDTO.Item();
        i2.setId(id2);
        i2.setVersion(ver2);
        MaterialOverageControlActionDTO dto = new MaterialOverageControlActionDTO();
        dto.setItems(List.of(i1, i2));
        return dto;
    }

    private ExcelImportRowDTO<MaterialOverageControlImportDTO> importRow(
            int rowNo, String billType, String providerCode, String mateType, String materialCode,
            String categoryCode, String dataType, String superNumberType, String minQty, String maxQty,
            String controlType, String overRate, String overQty, String overLimit, String sortOrder, String remark) {
        MaterialOverageControlImportDTO data = new MaterialOverageControlImportDTO();
        data.setBillType(billType);
        data.setProviderCode(providerCode);
        data.setMateType(mateType);
        data.setMaterialCode(materialCode);
        data.setCategoryCode(categoryCode);
        data.setDataType(dataType);
        data.setSuperNumberType(superNumberType);
        data.setMinQty(minQty);
        data.setMaxQty(maxQty);
        data.setControlType(controlType);
        data.setOverRate(overRate);
        data.setOverQty(overQty);
        data.setOverLimit(overLimit);
        data.setSortOrder(sortOrder);
        data.setRemark(remark);
        ExcelImportRowDTO<MaterialOverageControlImportDTO> row = new ExcelImportRowDTO<>();
        row.setRowNumber(rowNo);
        row.setData(data);
        return row;
    }
}
