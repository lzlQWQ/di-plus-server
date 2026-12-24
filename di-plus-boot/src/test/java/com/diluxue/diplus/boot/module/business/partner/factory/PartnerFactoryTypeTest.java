package com.diluxue.diplus.boot.module.business.partner.factory;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.base.module.support.dict.dao.DictDao;
import com.diluxue.diplus.base.module.support.dict.dao.DictDataDao;
import com.diluxue.diplus.base.module.support.dict.domain.dto.DictAddDTO;
import com.diluxue.diplus.base.module.support.dict.domain.dto.DictDataAddDTO;
import com.diluxue.diplus.base.module.support.dict.domain.dto.DictDataUpdateDTO;
import com.diluxue.diplus.base.module.support.dict.domain.dto.DictUpdateDTO;
import com.diluxue.diplus.base.module.support.dict.domain.dto.query.DictQueryDTO;
import com.diluxue.diplus.base.module.support.dict.domain.entity.DictDataEntity;
import com.diluxue.diplus.base.module.support.dict.domain.entity.DictEntity;
import com.diluxue.diplus.base.module.support.dict.domain.vo.DictDataVO;
import com.diluxue.diplus.base.module.support.dict.domain.vo.DictVO;
import com.diluxue.diplus.base.module.support.dict.manager.DictManager;
import com.diluxue.diplus.base.module.support.dict.service.impl.DictServiceImpl;
import com.diluxue.diplus.boot.module.business.partner.archive.dao.PartnerArchiveDao;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.partner.factory.dao.PartnerFactoryTypeDao;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryTypeAddDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryTypeUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.entity.PartnerFactoryTypeEntity;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.vo.PartnerFactoryTypeVO;
import com.diluxue.diplus.boot.module.business.partner.factory.service.impl.PartnerFactoryTypeServiceImpl;
import com.diluxue.diplus.boot.module.business.process.outsource.dao.ProcessOutsourceDao;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 加工厂专管加工类型服务与通用字典彻底隔离单元测试。
 *
 * @author lzl
 * @since 2026/12/23
 */
class PartnerFactoryTypeTest {

    /** 专管加工类型字典目录主键。 */
    private static final long MANAGED_DICT_ID = 9001L;

    /** 普通业务字典目录主键。 */
    private static final long NORMAL_DICT_ID = 9002L;

    /** 加工类型字典项主键（超过 JS 安全整数边界）。 */
    private static final long TYPE_ITEM_ID = 1933058779095907001L;

    /** 普通字典项主键。 */
    private static final long NORMAL_ITEM_ID = 1933058779095907002L;

    /** 模拟操作人主键标识。 */
    private static final long OPERATOR_ID = 1001L;

    /** 模拟字典目录 DAO。 */
    private DictDao dictDao;

    /** 模拟字典项 DAO。 */
    private DictDataDao dictDataDao;

    /** 模拟加工厂与加工类型关联 DAO。 */
    private PartnerFactoryTypeDao partnerFactoryTypeDao;

    /** 模拟往来单位主档 DAO。 */
    private PartnerArchiveDao partnerArchiveDao;

    /** 模拟外发工序 DAO（验证删前外发工序引用拦截）。 */
    private ProcessOutsourceDao processOutsourceDao;

    /** 模拟缓存管理器。 */
    private CacheManager cacheManager;

    /** 模拟缓存实例。 */
    private Cache dictCache;

    /** 字段权限注册表。 */
    private FieldAccess fieldAccess;

    /** 被测加工类型专管服务实现。 */
    private PartnerFactoryTypeServiceImpl factoryTypeService;

    /** 被测通用字典服务实现（用于隔离回归验证）。 */
    private DictServiceImpl dictService;

    /** 被测通用字典缓存管理器（用于隔离回归验证）。 */
    private DictManager dictManager;

    /**
     * 初始化 MyBatis-Plus 实体元数据，支持离线构造 LambdaWrapper。
     *
     * <p>执行流程：步骤一 -> 注册 DictEntity、DictDataEntity、PartnerFactoryTypeEntity 与 PartnerArchiveEntity。</p>
     */
    @BeforeAll
    static void initEntityMeta() {
        MybatisConfiguration config = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(config, "partner-factory-type-test");
        TableInfoHelper.initTableInfo(assistant, DictEntity.class);
        TableInfoHelper.initTableInfo(assistant, DictDataEntity.class);
        TableInfoHelper.initTableInfo(assistant, PartnerFactoryTypeEntity.class);
        TableInfoHelper.initTableInfo(assistant, PartnerArchiveEntity.class);
    }

    /**
     * 初始化各用例依赖替身、专管服务与通用字典服务实例。
     *
     * <p>执行流程：步骤一 -> 构造 Mock DAO 与缓存管理器 ->
     * 步骤二 -> 注册 PartnerFactoryType 字段权限模型并装配服务 ->
     * 步骤三 -> 默认设置专管目录与超级管理员登录上下文。</p>
     */
    @BeforeEach
    void setUp() {
        dictDao = mock(DictDao.class);
        dictDataDao = mock(DictDataDao.class);
        partnerFactoryTypeDao = mock(PartnerFactoryTypeDao.class);
        partnerArchiveDao = mock(PartnerArchiveDao.class);
        processOutsourceDao = mock(ProcessOutsourceDao.class);
        cacheManager = mock(CacheManager.class);
        dictCache = mock(Cache.class);
        when(cacheManager.getCache(any())).thenReturn(dictCache);

        fieldAccess = new FieldAccess(
                PartnerFactoryTypeVO.class,
                PartnerFactoryTypeAddDTO.class,
                PartnerFactoryTypeUpdateDTO.class
        );
        factoryTypeService = new PartnerFactoryTypeServiceImpl(
                dictDao, dictDataDao, partnerFactoryTypeDao, partnerArchiveDao, processOutsourceDao,
                fieldAccess, cacheManager, org.mockito.Mockito.mock(com.diluxue.diplus.boot.module.system.user.service.UserService.class));

        dictManager = new DictManager();
        ReflectionTestUtils.setField(dictManager, "dictDao", dictDao);
        ReflectionTestUtils.setField(dictManager, "dictDataDao", dictDataDao);

        dictService = new DictServiceImpl();
        ReflectionTestUtils.setField(dictService, "baseMapper", dictDao);
        ReflectionTestUtils.setField(dictService, "entityClass", DictEntity.class);
        ReflectionTestUtils.setField(dictService, "mapperClass", DictDao.class);
        ReflectionTestUtils.setField(dictService, "dictDataDao", dictDataDao);
        ReflectionTestUtils.setField(dictService, "cacheManager", cacheManager);
        ReflectionTestUtils.setField(dictService, "dictManager", dictManager);
        SnowflakeIdGenerator idGenerator = mock(SnowflakeIdGenerator.class);
        when(idGenerator.nextLongId()).thenReturn(8888L);
        ReflectionTestUtils.setField(dictService, "snowflakeIdGenerator", idGenerator);

        DictEntity managed = dictEntity(MANAGED_DICT_ID, DictManager.PARTNER_FACTORY_TYPE_DICT_CODE, "往来单位·加工类型");
        DictEntity normal = dictEntity(NORMAL_DICT_ID, "partner_pay_type", "往来单位·付款方式");
        when(dictDao.selectByCode(DictManager.PARTNER_FACTORY_TYPE_DICT_CODE)).thenReturn(managed);
        when(dictDao.selectByCode("partner_pay_type")).thenReturn(normal);
        when(dictDao.selectById(MANAGED_DICT_ID)).thenReturn(managed);
        when(dictDao.selectById(NORMAL_DICT_ID)).thenReturn(normal);

        setUser(true, List.of());
    }

    /**
     * 清理请求上下文，防止用例间污染。
     *
     * <p>执行流程：步骤一 -> 清理 RequestUtil 线程状态。</p>
     */
    @AfterEach
    void tearDown() {
        RequestUtil.remove();
    }

    /**
     * 验证专管加工类型的列表查询、新建查重、可见原值并发比对与隐藏字段防探测。
     *
     * <p>执行流程：步骤一 -> 查询有序加工类型并新建加工类型，校验重名拦截 ->
     * 步骤二 -> 编辑时原值不一致报 30038；无查看权提交原值报 30005；原值一致按差异更新成功。</p>
     */
    @Test
    void managesFactoryTypesWithVisibleOriginalComparisonAndDuplicateGuard() {
        DictDataEntity existing = dictDataEntity(TYPE_ITEM_ID, MANAGED_DICT_ID, "外发车缝", 1, "旧备注");
        when(dictDataDao.selectList(any())).thenReturn(List.of(existing));

        List<PartnerFactoryTypeVO> list = factoryTypeService.queryList();
        assertEquals(1, list.size());
        assertEquals("外发车缝", list.get(0).getName());

        // 新增与重名拦截
        PartnerFactoryTypeAddDTO add = new PartnerFactoryTypeAddDTO();
        add.setName("洗水加工");
        add.setSortOrder(2);
        when(dictDataDao.selectCount(any())).thenReturn(0L, 1L);
        when(dictDataDao.insert(any(DictDataEntity.class))).thenAnswer(inv -> {
            DictDataEntity row = inv.getArgument(0);
            row.setId(777L);
            return 1;
        });
        assertEquals(777L, factoryTypeService.create(add));
        assertEquals(UserErrorCode.ALREADY_EXIST,
                assertThrows(BusinessException.class, () -> factoryTypeService.create(add)).getErrorCode());

        // 编辑时锁行比对原值：原值过期报 30038
        when(dictDataDao.lockItem(MANAGED_DICT_ID, TYPE_ITEM_ID)).thenReturn(existing);
        PartnerFactoryTypeUpdateDTO stale = new PartnerFactoryTypeUpdateDTO();
        stale.setId(TYPE_ITEM_ID);
        stale.setOriginalName("已被他人修改前的名称");
        stale.setOriginalSortOrder(1);
        stale.setOriginalRemark("旧备注");
        stale.setName("新名称");
        RequestUtil.recordSubmittedProperties(stale, Set.of("id", "originalName", "originalSortOrder", "originalRemark", "name"));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT,
                assertThrows(BusinessException.class, () -> factoryTypeService.update(stale)).getErrorCode());

        // 无 remark 查看权却提交 originalRemark 企图探测原值必须拒绝 30005
        setUser(false, List.of(
                grant("partnerFactoryType", "name", true, true),
                grant("partnerFactoryType", "sortOrder", true, true)));
        PartnerFactoryTypeUpdateDTO probe = new PartnerFactoryTypeUpdateDTO();
        probe.setId(TYPE_ITEM_ID);
        probe.setOriginalName("外发车缝");
        probe.setOriginalSortOrder(1);
        probe.setOriginalRemark("猜备注");
        probe.setName("外发车缝新");
        RequestUtil.recordSubmittedProperties(probe, Set.of("id", "originalName", "originalSortOrder", "originalRemark", "name"));
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> factoryTypeService.update(probe)).getErrorCode());

        // 仅传有权查看的原值且一致时正常更新
        PartnerFactoryTypeUpdateDTO valid = new PartnerFactoryTypeUpdateDTO();
        valid.setId(TYPE_ITEM_ID);
        valid.setOriginalName("外发车缝");
        valid.setOriginalSortOrder(1);
        valid.setName("外发车缝升级");
        RequestUtil.recordSubmittedProperties(valid, Set.of("id", "originalName", "originalSortOrder", "name"));
        when(dictDataDao.selectCount(any())).thenReturn(0L);
        when(dictDataDao.update(any(DictDataEntity.class), any())).thenReturn(1);
        factoryTypeService.update(valid);
        verify(dictDataDao, times(1)).update(any(DictDataEntity.class), any());
    }

    /**
     * 验证删除加工类型时检查全部有效加工厂引用（含停用工厂与多选非首位），以及无引用正常删除。
     *
     * <p>执行流程：步骤一 -> 构造加工厂多选第二项（sortOrder=2）引用该类型且工厂仍有效（即便停用） ->
     * 步骤二 -> 验证删除被拒绝 ->
     * 步骤三 -> 无有效工厂引用时校验原值一致后成功删除。</p>
     */
    @Test
    void blocksFactoryTypeDeleteWhenReferencedByDisabledOrSecondarySelection() {
        DictDataEntity existing = dictDataEntity(TYPE_ITEM_ID, MANAGED_DICT_ID, "印花加工", 3, null);
        when(dictDataDao.lockItem(MANAGED_DICT_ID, TYPE_ITEM_ID)).thenReturn(existing);

        PartnerFactoryTypeUpdateDTO deleteInput = new PartnerFactoryTypeUpdateDTO();
        deleteInput.setId(TYPE_ITEM_ID);
        deleteInput.setOriginalName("印花加工");
        deleteInput.setOriginalSortOrder(3);
        RequestUtil.recordSubmittedProperties(deleteInput, Set.of("id", "originalName", "originalSortOrder"));

        // 停用工厂的多选第二项（sortOrder=2）引用必须阻止删除
        PartnerFactoryTypeEntity secondaryRef = new PartnerFactoryTypeEntity();
        secondaryRef.setId(5001L);
        secondaryRef.setFactoryId(6001L);
        secondaryRef.setTypeId(TYPE_ITEM_ID);
        secondaryRef.setSortOrder(2);
        when(partnerFactoryTypeDao.selectList(any())).thenReturn(List.of(secondaryRef));
        when(partnerArchiveDao.selectCount(any())).thenReturn(1L);

        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> factoryTypeService.delete(deleteInput)).getErrorCode());
        verify(dictDataDao, never()).delete(any());

        // 无有效工厂引用但存在未删除外发工序引用时同样必须阻止删除
        when(partnerFactoryTypeDao.selectList(any())).thenReturn(List.of());
        when(processOutsourceDao.existsByFactoryTypeId(TYPE_ITEM_ID)).thenReturn(true);
        BusinessException outsourceRefEx = assertThrows(BusinessException.class,
                () -> factoryTypeService.delete(deleteInput));
        assertEquals(UserErrorCode.PARAM_ERROR, outsourceRefEx.getErrorCode());
        assertTrue(outsourceRefEx.getMessage().contains("外发工序"));
        verify(dictDataDao, never()).delete(any());

        // 无有效工厂及外发工序引用时正常删除
        when(processOutsourceDao.existsByFactoryTypeId(TYPE_ITEM_ID)).thenReturn(false);
        when(dictDataDao.delete(any())).thenReturn(1);
        factoryTypeService.delete(deleteInput);
        verify(dictDataDao, times(1)).delete(any());
    }

    /**
     * 验证通用字典读、查、缓存及全部写入口彻底隔离 partner_factory_type，同时普通字典行为完全不变。
     *
     * <p>执行流程：步骤一 -> 验证 DictManager 与 DictService 的读入口（getDictData/getAll/getAllDict/queryPage/queryDictData）隔离专管目录 ->
     * 步骤二 -> 验证目录增改停删批量及字典项增改停删批量（含跨目录偷挪）全部拦截 ->
     * 步骤三 -> 验证普通字典增删改查照常放行。</p>
     */
    @Test
    void isolatesPartnerFactoryTypeFromGenericDictApisWithoutBreakingNormalDicts() {
        DictEntity managed = dictEntity(MANAGED_DICT_ID, DictManager.PARTNER_FACTORY_TYPE_DICT_CODE, "往来单位·加工类型");
        DictEntity normal = dictEntity(NORMAL_DICT_ID, "partner_pay_type", "往来单位·付款方式");
        DictDataEntity managedItem = dictDataEntity(TYPE_ITEM_ID, MANAGED_DICT_ID, "外发", 1, null);
        DictDataEntity normalItem = dictDataEntity(NORMAL_ITEM_ID, NORMAL_DICT_ID, "月结30天", 1, null);

        // 1. 读与缓存入口隔离
        assertNull(dictManager.getDictData(DictManager.PARTNER_FACTORY_TYPE_DICT_CODE, "外发"));
        assertNull(dictService.getDictData(DictManager.PARTNER_FACTORY_TYPE_DICT_CODE, "外发"));
        assertEquals("", dictService.getDictDataLabel(DictManager.PARTNER_FACTORY_TYPE_DICT_CODE, "外发"));

        DictDataVO managedVo = new DictDataVO();
        managedVo.setId(TYPE_ITEM_ID);
        managedVo.setDictId(MANAGED_DICT_ID);
        managedVo.setDictCode(DictManager.PARTNER_FACTORY_TYPE_DICT_CODE);
        managedVo.setDataValue("外发");
        DictDataVO normalVo = new DictDataVO();
        normalVo.setId(NORMAL_ITEM_ID);
        normalVo.setDictId(NORMAL_DICT_ID);
        normalVo.setDictCode("partner_pay_type");
        normalVo.setDataValue("月结30天");
        when(dictDataDao.getAll()).thenReturn(List.of(managedVo, normalVo));
        List<DictDataVO> allData = dictService.getAll();
        assertEquals(1, allData.size());
        assertEquals("partner_pay_type", allData.get(0).getDictCode());

        when(dictDao.selectList(null)).thenReturn(List.of(managed, normal));
        List<DictVO> allDicts = dictService.getAllDict();
        assertEquals(1, allDicts.size());
        assertEquals("partner_pay_type", allDicts.get(0).getDictCode());

        // queryDictData 按专管目录 ID 拒绝，普通目录 ID 放行
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> dictService.queryDictData(MANAGED_DICT_ID)).getErrorCode());
        when(dictDataDao.queryByDictId(NORMAL_DICT_ID)).thenReturn(List.of(normalVo));
        assertEquals(1, dictService.queryDictData(NORMAL_DICT_ID).size());

        // queryPage 走隔离查询并正常返回普通字典
        Page<DictEntity> pageResultData = new Page<>(1, 10, 1);
        pageResultData.setRecords(List.of(normal));
        when(dictDao.selectPage(any(), any())).thenReturn(pageResultData);
        DictQueryDTO pageQuery = new DictQueryDTO();
        pageQuery.setPageNum(1L);
        pageQuery.setPageSize(10L);
        PageResult<DictVO> pageResult = dictService.queryPage(pageQuery);
        assertEquals(1L, pageResult.getTotal());
        assertEquals("partner_pay_type", pageResult.getList().get(0).getDictCode());

        // 2. 字典目录写入口拦截（新增、改名原属、改码目标、停用、单删、批删混入）
        DictAddDTO addIsolated = new DictAddDTO();
        addIsolated.setDictCode(DictManager.PARTNER_FACTORY_TYPE_DICT_CODE);
        addIsolated.setDictName("试图新建");
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> dictService.add(addIsolated)).getErrorCode());

        // 编辑时通过加锁查询读取原目录。
        when(dictDao.selectOne(any())).thenReturn(managed);
        DictUpdateDTO renameIsolated = new DictUpdateDTO();
        renameIsolated.setId(MANAGED_DICT_ID);
        renameIsolated.setDictCode("other_code");
        renameIsolated.setDictName("试图改码");
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> dictService.update(renameIsolated)).getErrorCode());

        DictUpdateDTO hijackCode = new DictUpdateDTO();
        hijackCode.setId(NORMAL_DICT_ID);
        hijackCode.setDictCode(DictManager.PARTNER_FACTORY_TYPE_DICT_CODE);
        hijackCode.setDictName("试图冒充");
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> dictService.update(hijackCode)).getErrorCode());

        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> dictService.updateDisabled(MANAGED_DICT_ID)).getErrorCode());
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> dictService.delete(MANAGED_DICT_ID)).getErrorCode());

        when(dictDao.selectBatchIds(List.of(NORMAL_DICT_ID, MANAGED_DICT_ID))).thenReturn(List.of(normal, managed));
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class,
                        () -> dictService.batchDelete(List.of(NORMAL_DICT_ID, MANAGED_DICT_ID))).getErrorCode());
        verify(dictDao, never()).deleteBatchIds(any());

        // 3. 字典项写入口拦截（新增、目标专管更新、原属专管偷挪到普通目录、停用、单删、批删混入）
        DictDataAddDTO addItemIsolated = new DictDataAddDTO();
        addItemIsolated.setDictId(MANAGED_DICT_ID);
        addItemIsolated.setDataValue("偷加");
        addItemIsolated.setDataLabel("偷加");
        addItemIsolated.setSortOrder(1);
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> dictService.addDictData(addItemIsolated)).getErrorCode());

        // 原属专管字典项试图把 dictId 改为普通目录 ID 绕过拦截
        when(dictDataDao.selectById(TYPE_ITEM_ID)).thenReturn(managedItem);
        DictDataUpdateDTO moveItemOut = new DictDataUpdateDTO();
        moveItemOut.setId(TYPE_ITEM_ID);
        moveItemOut.setDictId(NORMAL_DICT_ID);
        moveItemOut.setDictCode("partner_pay_type");
        moveItemOut.setDataValue("偷改");
        moveItemOut.setDataLabel("偷改");
        moveItemOut.setSortOrder(1);
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> dictService.updateDictData(moveItemOut)).getErrorCode());

        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> dictService.updateDictDataDisabled(TYPE_ITEM_ID)).getErrorCode());

        when(dictDataDao.selectBatchIds(List.of(TYPE_ITEM_ID))).thenReturn(List.of(managedItem));
        when(dictDao.selectBatchIds(Set.of(MANAGED_DICT_ID))).thenReturn(List.of(managed));
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> dictService.deleteDictData(TYPE_ITEM_ID)).getErrorCode());

        when(dictDataDao.selectBatchIds(List.of(NORMAL_ITEM_ID, TYPE_ITEM_ID))).thenReturn(List.of(normalItem, managedItem));
        when(dictDao.selectBatchIds(Set.of(NORMAL_DICT_ID, MANAGED_DICT_ID))).thenReturn(List.of(normal, managed));
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class,
                        () -> dictService.batchDeleteDictData(List.of(NORMAL_ITEM_ID, TYPE_ITEM_ID))).getErrorCode());
        verify(dictDataDao, never()).deleteBatchIds(any());

        // 4. 普通字典项读写与删除保持正常不受影响
        when(dictDataDao.selectByDictIdAndValue(NORMAL_DICT_ID, "月结30天")).thenReturn(normalItem);
        DictDataVO normalLookup = dictService.getDictData("partner_pay_type", "月结30天");
        assertNotNull(normalLookup);
        assertEquals("月结30天", normalLookup.getDataLabel());

        when(dictDataDao.selectBatchIds(List.of(NORMAL_ITEM_ID))).thenReturn(List.of(normalItem));
        when(dictDao.selectBatchIds(Set.of(NORMAL_DICT_ID))).thenReturn(List.of(normal));
        when(dictDataDao.selectByDictDataIds(List.of(NORMAL_ITEM_ID))).thenReturn(List.of(normalVo));
        dictService.deleteDictData(NORMAL_ITEM_ID);
        verify(dictDataDao, times(1)).deleteById(NORMAL_ITEM_ID);
    }

    /**
     * 验证 DictDataDao.xml 中的 lockItem 与 getAll 隔离 SQL 解析合法。
     *
     * <p>执行流程：步骤一 -> 解析 DictDataDao.xml ->
     * 步骤二 -> 验证 lockItem 含 dict_id、id、deleted = 0 与 FOR UPDATE，getAll 含专管字典排除子句。</p>
     */
    @Test
    void parsesDictDataMapperXmlWithLockItemAndIsolationFilter() throws Exception {
        Configuration configuration = new Configuration();
        String resource = "mapper/support/DictDataDao.xml";
        try (InputStream stream = Resources.getResourceAsStream(resource)) {
            assertNotNull(stream);
            XMLMapperBuilder builder = new XMLMapperBuilder(stream, configuration, resource, configuration.getSqlFragments());
            builder.parse();
        }
        String ns = DictDataDao.class.getName();
        BoundSql lockSql = configuration.getMappedStatement(ns + ".lockItem")
                .getBoundSql(Map.of("dictId", MANAGED_DICT_ID, "id", TYPE_ITEM_ID));
        String sqlText = lockSql.getSql().toLowerCase();
        assertTrue(sqlText.contains("dict_id"));
        assertTrue(sqlText.contains("deleted = 0"));
        assertTrue(sqlText.contains("for update"));

        BoundSql getAllSql = configuration.getMappedStatement(ns + ".getAll").getBoundSql(Map.of());
        assertTrue(getAllSql.getSql().contains(DictManager.PARTNER_FACTORY_TYPE_DICT_CODE));
    }

    /**
     * 构造字典目录实体。
     */
    private DictEntity dictEntity(Long id, String code, String name) {
        DictEntity entity = new DictEntity();
        entity.setId(id);
        entity.setDictCode(code);
        entity.setDictName(name);
        entity.setDisabledFlag(false);
        entity.setDeleted(0);
        return entity;
    }

    /**
     * 构造字典项实体。
     */
    private DictDataEntity dictDataEntity(Long id, Long dictId, String label, int sortOrder, String remark) {
        DictDataEntity entity = new DictDataEntity();
        entity.setId(id);
        entity.setDictId(dictId);
        entity.setDataValue(label);
        entity.setDataLabel(label);
        entity.setSortOrder(sortOrder);
        entity.setRemark(remark);
        entity.setDisabledFlag(false);
        entity.setDeleted(0);
        return entity;
    }

    /**
     * 绑定测试请求用户与字段权限上下文。
     */
    private void setUser(boolean admin, List<UserPermission.FieldGrant> fieldGrants) {
        RequestUtil.setRequestUser(new StubRequestUser(OPERATOR_ID, admin));
        UserPermission permission = new UserPermission();
        permission.setFieldPermissions(fieldGrants);
        RequestUtil.setPermissionSource(() -> permission);
    }

    /**
     * 构造字段权限授权项。
     */
    private UserPermission.FieldGrant grant(String resource, String field, boolean canView, boolean canEdit) {
        UserPermission.FieldGrant grant = new UserPermission.FieldGrant();
        grant.setResourceCode(resource);
        grant.setFieldCode(field);
        grant.setCanView(canView);
        grant.setCanEdit(canEdit);
        return grant;
    }

    /**
     * 测试用请求用户实现。
     */
    private record StubRequestUser(Long id, boolean admin) implements RequestUser {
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
            return "test-operator";
        }

        @Override
        public String getIp() {
            return "127.0.0.1";
        }

        @Override
        public String getUserAgent() {
            return "junit";
        }

        @Override
        public Boolean getAdministratorFlag() {
            return admin;
        }
    }
}
