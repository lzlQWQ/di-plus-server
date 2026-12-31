package com.diluxue.diplus.boot.module.business.product;

import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.config.JsonConfig;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.dict.dao.DictDao;
import com.diluxue.diplus.base.module.support.dict.dao.DictDataDao;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.dao.FileDao;
import com.diluxue.diplus.base.module.support.file.domain.entity.FileEntity;
import com.diluxue.diplus.base.module.support.file.service.IFileStorageService;
import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.boot.module.business.basic.currency.dao.BasicCurrencyDao;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.dto.BasicCurrencyUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.entity.BasicCurrencyEntity;
import com.diluxue.diplus.boot.module.business.basic.currency.service.BasicCurrencyService;
import com.diluxue.diplus.boot.module.business.basic.currency.service.impl.BasicCurrencyServiceImpl;
import com.diluxue.diplus.boot.module.business.partner.archive.dao.PartnerArchiveDao;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.partner.factory.dao.PartnerFactoryDao;
import com.diluxue.diplus.boot.module.business.partner.factory.service.PartnerFactoryTypeService;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import com.diluxue.diplus.boot.module.business.process.operation.dao.ProcessOperationDao;
import com.diluxue.diplus.boot.module.business.process.outsource.dao.ProcessOutsourceDao;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.dto.ProcessOutsourceActionDTO;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.entity.ProcessOutsourceEntity;
import com.diluxue.diplus.boot.module.business.process.outsource.service.impl.ProcessOutsourceServiceImpl;
import com.diluxue.diplus.boot.module.business.process.part.dao.ProcessPartDao;
import com.diluxue.diplus.boot.module.business.process.part.domain.dto.ProcessPartBatchDTO;
import com.diluxue.diplus.boot.module.business.process.part.domain.entity.ProcessPartEntity;
import com.diluxue.diplus.boot.module.business.process.part.service.impl.ProcessPartServiceImpl;
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemColorDao;
import com.diluxue.diplus.boot.module.business.product.application.dao.ProductApplicationDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductSetPartDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemActionDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemColorUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemColorEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductSetPartEntity;
import com.diluxue.diplus.boot.module.business.product.item.service.impl.ProductItemServiceImpl;
import com.diluxue.diplus.boot.module.business.product.route.dao.ProductItemRouteDao;
import com.diluxue.diplus.boot.module.business.product.route.dao.ProductItemRouteHeaderDao;
import com.diluxue.diplus.boot.module.business.product.route.domain.dto.ProductItemRouteAuditDTO;
import com.diluxue.diplus.boot.module.business.product.route.domain.dto.ProductItemRouteCopyDTO;
import com.diluxue.diplus.boot.module.business.product.route.domain.dto.ProductItemRouteSaveDTO;
import com.diluxue.diplus.boot.module.business.product.route.domain.entity.ProductItemRouteEntity;
import com.diluxue.diplus.boot.module.business.product.route.domain.entity.ProductItemRouteHeaderEntity;
import com.diluxue.diplus.boot.module.business.product.route.domain.vo.ProductItemRouteDetailVO;
import com.diluxue.diplus.boot.module.business.product.route.domain.vo.ProductItemRouteHeaderVO;
import com.diluxue.diplus.boot.module.business.product.route.service.impl.ProductItemRouteServiceImpl;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 款工艺路线服务核心业务、权限边界与 6 处反向引用拦截单元测试。
 *
 * <p>覆盖：{@code PRODUCT_ITEM} 数据范围隔离、真实 Jackson 绑定逐行权限合并（省略/清空/0/越权夹带/跨款行 ID）、
 * 首次建头并发冲突兜底、独立删除权与 D01/D02 非空字段修改权拦截（含 0 值）、款色按 {@code productItem.colors}
 * 独立授权（不依赖 {@code productColor}）与跨款色号映射复制、币种有效期与 {@code decimal(24,10)} 汇率保留、
 * 单级审核/撤审锁态、受保护文件防盗绑与流式读取鉴权，以及全部 6 处反向引用拦截（含内建子款独立路线场景）。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
class ProductItemRouteServiceTest {

    /** 当前测试操作人 ID。 */
    private static final Long OPERATOR_ID = 100L;

    /** 生产字段权限注册表实例。 */
    private final FieldAccess fieldAccess = MvcConfig.fieldAccess();

    /** 生产配置一致的主 ObjectMapper（用于真实反序列化 ProductItemRouteSaveDTO）。 */
    private ObjectMapper mapper;

    /** 默认产品款号数据权限范围。 */
    private ResolvedDataScope itemScope;

    private DataScopeResolver dataScopeResolver;
    private ProductItemRouteHeaderDao headerDao;
    private ProductItemRouteDao routeDao;
    private ProductItemDao productItemDao;
    private ProductItemColorDao productItemColorDao;
    private ProductSetPartDao productSetPartDao;
    private ProcessOutsourceDao processOutsourceDao;
    private ProcessPartDao processPartDao;
    private PartnerArchiveDao partnerArchiveDao;
    private PartnerArchiveService partnerArchiveService;
    private BasicCurrencyDao basicCurrencyDao;
    private BasicCurrencyService basicCurrencyService;
    private FileDao fileDao;
    private IFileStorageService fileStorageService;
    private UserService userService;
    private DataChangeLogDao dataChangeLogDao;
    private AuditEventPublisher auditEventPublisher;

    /** 被测款工艺路线服务实现。 */
    private ProductItemRouteServiceImpl service;

    /**
     * 初始化 MyBatis-Plus 实体表元数据，支持离线构造 LambdaWrapper。
     *
     * <p>执行流程：步骤一 -> 逐个注册涉及的持久化实体表结构元数据。</p>
     */
    @BeforeAll
    static void initTableMetadata() {
        MybatisConfiguration config = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(config, "item-route-test");
        TableInfoHelper.initTableInfo(assistant, ProductItemRouteEntity.class);
        TableInfoHelper.initTableInfo(assistant, ProductItemRouteHeaderEntity.class);
        TableInfoHelper.initTableInfo(assistant, ProductItemEntity.class);
        TableInfoHelper.initTableInfo(assistant, ProductItemColorEntity.class);
        TableInfoHelper.initTableInfo(assistant, ProductSetPartEntity.class);
        TableInfoHelper.initTableInfo(assistant, ProcessOutsourceEntity.class);
        TableInfoHelper.initTableInfo(assistant, ProcessPartEntity.class);
        TableInfoHelper.initTableInfo(assistant, PartnerArchiveEntity.class);
        TableInfoHelper.initTableInfo(assistant, BasicCurrencyEntity.class);
        TableInfoHelper.initTableInfo(assistant, FileEntity.class);
    }

    /**
     * 初始化全部 Mock 依赖、被测服务以及默认超级管理员登录上下文。
     *
     * <p>执行流程：步骤一 -> 构建主 ObjectMapper 与 Mock 对象 ->
     * 步骤二 -> 装配 ProductItemRouteServiceImpl 并绑定 baseMapper ->
     * 步骤三 -> 设置默认超管请求上下文。</p>
     */
    @BeforeEach
    void setUp() {
        JsonConfig jsonConfig = new JsonConfig();
        ReflectionTestUtils.setField(jsonConfig, "fieldAccess", fieldAccess);
        Jackson2ObjectMapperBuilder builder = new Jackson2ObjectMapperBuilder();
        jsonConfig.customizer().customize(builder);
        mapper = builder.build();

        // 原路线业务用例默认具备双款类权限，部门范围仍按原账号控制。
        itemScope = new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, OPERATOR_ID, List.of(10L))
                .withProductStage(ResolvedDataScope.ProductStage.BOTH);
        dataScopeResolver = mock(DataScopeResolver.class);
        headerDao = mock(ProductItemRouteHeaderDao.class);
        routeDao = mock(ProductItemRouteDao.class);
        productItemDao = mock(ProductItemDao.class);
        productItemColorDao = mock(ProductItemColorDao.class);
        productSetPartDao = mock(ProductSetPartDao.class);
        processOutsourceDao = mock(ProcessOutsourceDao.class);
        processPartDao = mock(ProcessPartDao.class);
        partnerArchiveDao = mock(PartnerArchiveDao.class);
        partnerArchiveService = mock(PartnerArchiveService.class);
        basicCurrencyDao = mock(BasicCurrencyDao.class);
        basicCurrencyService = mock(BasicCurrencyService.class);
        fileDao = mock(FileDao.class);
        fileStorageService = mock(IFileStorageService.class);
        userService = mock(UserService.class);
        dataChangeLogDao = mock(DataChangeLogDao.class);
        auditEventPublisher = mock(AuditEventPublisher.class);

        when(dataScopeResolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM)).thenReturn(itemScope);

        service = new ProductItemRouteServiceImpl(
                fieldAccess,
                dataScopeResolver,
                headerDao,
                productItemDao,
                productItemColorDao,
                productSetPartDao,
                processOutsourceDao,
                processPartDao,
                partnerArchiveDao,
                partnerArchiveService,
                basicCurrencyDao,
                basicCurrencyService,
                fileDao,
                fileStorageService,
                userService,
                dataChangeLogDao,
                auditEventPublisher
        );
        ReflectionTestUtils.setField(service, "pageFields", org.mockito.Mockito.mock(PageDesignService.class));
        ReflectionTestUtils.setField(service, "baseMapper", routeDao);
        ReflectionTestUtils.setField(service, "entityClass", ProductItemRouteEntity.class);
        ReflectionTestUtils.setField(service, "mapperClass", ProductItemRouteDao.class);

        bindUser(OPERATOR_ID, true, List.of(), List.of());
    }

    /**
     * 清理当前线程请求上下文。
     *
     * <p>执行流程：步骤一 -> 调用 RequestUtil.remove 清理线程上下文。</p>
     */
    @AfterEach
    void tearDown() {
        RequestUtil.remove();
    }

    /**
     * 验证 PRODUCT_ITEM 数据范围隔离：越界款号的详情、保存、复制与审核一律拒绝。
     *
     * <p>执行流程：步骤一 -> 模拟目标款号不在可见范围集合内 ->
     * 步骤二 -> 依次调用 queryDetail、saveRoutes、copyRoutes 与 audit，断言均抛出 DATA_NOT_EXIST。</p>
     */
    @Test
    void enforcesProductItemDataScopeIsolationAcrossAllOperations() {
        when(routeDao.selectVisibleItems(List.of(999L), itemScope, null, false)).thenReturn(List.of());
        when(productItemDao.lockItems(anyCollection(), eq(itemScope))).thenReturn(List.of());

        BusinessException detailEx = assertThrows(BusinessException.class, () -> service.queryDetail(999L));
        assertEquals(UserErrorCode.DATA_NOT_EXIST.getCode(), detailEx.getErrorCode().getCode());

        ProductItemRouteSaveDTO saveDto = new ProductItemRouteSaveDTO();
        saveDto.setItemId(999L);
        saveDto.setHeaderVersion(0);
        saveDto.setRows(List.of());
        BusinessException saveEx = assertThrows(BusinessException.class, () -> service.saveRoutes(saveDto));
        assertEquals(UserErrorCode.DATA_NOT_EXIST.getCode(), saveEx.getErrorCode().getCode());

        ProductItemRouteCopyDTO copyDto = new ProductItemRouteCopyDTO();
        copyDto.setSourceItemId(101L);
        copyDto.setTargetItemId(999L);
        copyDto.setTargetHeaderVersion(0);
        copyDto.setCoverFlag(false);
        BusinessException copyEx = assertThrows(BusinessException.class, () -> service.copyRoutes(copyDto));
        assertEquals(UserErrorCode.DATA_NOT_EXIST.getCode(), copyEx.getErrorCode().getCode());

        ProductItemRouteAuditDTO auditDto = new ProductItemRouteAuditDTO();
        auditDto.setItemId(999L);
        auditDto.setHeaderVersion(0);
        BusinessException auditEx = assertThrows(BusinessException.class, () -> service.audit(auditDto));
        assertEquals(UserErrorCode.DATA_NOT_EXIST.getCode(), auditEx.getErrorCode().getCode());
    }

    /**
     * 验证真实 Jackson 绑定下逐行字段权限合并（省略保留、清空置空、0 值保留、越权夹带忽略、保留过期币种与高精度汇率）。
     *
     * <p>执行流程：步骤一 -> 仅授予 price 与 remark 修改权（不授 currencyId、exchangeRate、patternCode 修改权） ->
     * 步骤二 -> 通过真实 ObjectMapper 反序列化提交载荷：显式提交 price="0"、remark=""（清空），并夹带越权修改 patternCode 与 currencyId，省略 exchangeRate ->
     * 步骤三 -> 断言写库时 price 变为 0、remark 清空、patternCode/currencyId/exchangeRate 均原样保留且不触发币种有效期校验。</p>
     *
     * @throws Exception JSON 反序列化失败时抛出
     */
    @Test
    void mergesRowFieldsStrictlyBySubmittedFieldsAndEditPermissionPreservingExpiredCurrencyAndRate() throws Exception {
        bindUser(OPERATOR_ID, false, List.of(ProductArchiveEnums.PERM_ROUTE_SAVE), List.of(
                grant(ProductArchiveEnums.RESOURCE_ITEM_ROUTE, "price", true, true),
                grant(ProductArchiveEnums.RESOURCE_ITEM_ROUTE, "remark", true, true),
                grant(ProductArchiveEnums.RESOURCE_ITEM_ROUTE, "patternCode", true, false),
                grant(ProductArchiveEnums.RESOURCE_ITEM_ROUTE, "currencyId", true, false),
                grant(ProductArchiveEnums.RESOURCE_ITEM_ROUTE, "exchangeRate", true, false)
        ));

        ProductItemEntity item = buildItem(1001L, "KH001", "卫衣", false);
        ProductItemRouteHeaderEntity header = buildHeader(1001L, 0, 1);
        ProductItemRouteEntity existing = buildRoute(2001L, 1001L, 3001L, 2);
        existing.setPatternCode("P-OLD");
        existing.setCurrencyId(801L);
        existing.setExchangeRate(new BigDecimal("7.2345678901"));
        existing.setPrice(new BigDecimal("18.5000"));
        existing.setRemark("原备注");

        when(productItemDao.lockItems(List.of(1001L), itemScope)).thenReturn(List.of(item));
        when(headerDao.selectHeaderForUpdate(1001L)).thenReturn(header);
        when(routeDao.selectByItemIdForUpdate(1001L)).thenReturn(List.of(existing));
        when(productItemColorDao.selectList(any())).thenReturn(List.of());
        when(routeDao.update(any(ProductItemRouteEntity.class), any())).thenReturn(1);
        when(headerDao.incrementVersionIfUnchecked(eq(1001L), eq(1), eq(OPERATOR_ID), any())).thenReturn(1);
        when(headerDao.selectById(1001L)).thenReturn(buildHeader(1001L, 0, 2));
        when(routeDao.selectByItemId(1001L)).thenReturn(List.of(existing));

        String json = """
                {
                  "itemId": "1001",
                  "headerVersion": 1,
                  "rows": [
                    {
                      "id": "2001",
                      "version": 2,
                      "price": "0",
                      "remark": "",
                      "patternCode": "HACKED",
                      "currencyId": "999"
                    }
                  ]
                }
                """;
        ProductItemRouteSaveDTO dto = mapper.readValue(json, ProductItemRouteSaveDTO.class);

        service.saveRoutes(dto);

        // 历史币种未变更（越权夹带被忽略），不得触发币种有效期校验
        verify(basicCurrencyService, never()).verifyReference(anyLong());
        ArgumentCaptor<ProductItemRouteEntity> patchCaptor = ArgumentCaptor.forClass(ProductItemRouteEntity.class);
        verify(routeDao).update(patchCaptor.capture(), any());
        assertEquals("", patchCaptor.getValue().getRemark(), "有改权且显式提交空串应清空 remark");
        assertNull(patchCaptor.getValue().getPatternCode(), "无改权夹带 patternCode 应忽略不写入");
        verify(headerDao).incrementVersionIfUnchecked(eq(1001L), eq(1), eq(OPERATOR_ID), any());
        verify(auditEventPublisher).publish(any());
    }

    /** 执行流程：撤回子款后仍可改备注 -> 不得改挂隐藏关系 -> 恢复权限后可按明确提交清空。 */
    @Test
    void hiddenSubItemPreservesOriginalUntilSourceIsVisibleAgain() throws Exception {
        // 模拟真实表单在失去子款候选后回传空值。
        var item = buildItem(1001L, "KH001", "测试套装", true);
        var existing = buildRoute(2001L, 1001L, 3001L, 2);
        existing.setSubItemId(1010L);
        var empty = mapper.readValue("""
                { "itemId": "1001", "headerVersion": 1,
                  "rows": [ { "id": "2001", "version": 2, "subItemId": null, "remark": "仅修改备注" } ] }
                """, ProductItemRouteSaveDTO.class).getRows().get(0);
        ProductItemRouteEntity kept = ReflectionTestUtils.invokeMethod(service, "mergeUpdatedRouteEntity",
                item, existing, empty, Map.of(), Set.of());
        assertNotNull(kept);
        assertEquals(1010L, kept.getSubItemId());
        assertEquals("仅修改备注", kept.getRemark());
        // 即便目标子款本身仍可选，也不得越权改挂原先不可见的关系。
        var changed = mapper.readValue("""
                { "itemId": "1001", "headerVersion": 1,
                  "rows": [ { "id": "2001", "version": 2, "subItemId": "1011" } ] }
                """, ProductItemRouteSaveDTO.class).getRows().get(0);
        var alternative = buildItem(1011L, "ALT", "可见子款", false);
        var error = assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service,
                "mergeUpdatedRouteEntity", item, existing, changed, Map.of(1011L, alternative), Set.of()));
        assertEquals(UserErrorCode.NO_PERMISSION.getCode(), error.getErrorCode().getCode());
        // 原子款重新可见后，明确清空恢复正常语义。
        ProductItemRouteEntity cleared = ReflectionTestUtils.invokeMethod(service, "mergeUpdatedRouteEntity",
                item, existing, empty, Map.of(1010L, buildItem(1010L, "OLD", "原子款", false)), Set.of());
        assertNotNull(cleared);
        assertNull(cleared.getSubItemId());
    }

    /**
     * 验证独立删除权 product:route:delete 与 D01/D02 被清除非空字段修改权拦截（含有效 0 值）。
     *
     * <p>执行流程：步骤一 -> 仅有 save 权无 delete 权提交 deleteItems 抛出 NO_PERMISSION ->
     * 步骤二 -> 授予 delete 权但缺少 price 修改权，目标行 price=0（有效非空值），删除仍被拒绝 ->
     * 步骤三 -> 补齐全部非空字段修改权（原值为空/空串的字段仍不授权）后删除成功。</p>
     */
    @Test
    void enforcesIndependentDeletePermissionAndNonEmptyFieldEditPermissionIncludingZero() {
        ProductItemEntity item = buildItem(1001L, "KH001", "卫衣", false);
        ProductItemRouteHeaderEntity header = buildHeader(1001L, 0, 1);
        ProductItemRouteEntity existing = buildRoute(2001L, 1001L, 3001L, 0);
        existing.setSortOrder(0);
        existing.setPrice(BigDecimal.ZERO);
        existing.setPatternCode("");
        existing.setRemark("");
        existing.setFactoryId(null);

        ProductItemRouteSaveDTO deleteDto = new ProductItemRouteSaveDTO();
        deleteDto.setItemId(1001L);
        deleteDto.setHeaderVersion(1);
        deleteDto.setRows(List.of());
        ProductItemRouteSaveDTO.DeleteItem del = new ProductItemRouteSaveDTO.DeleteItem();
        del.setId(2001L);
        del.setVersion(0);
        deleteDto.setDeleteItems(List.of(del));

        // 1. 仅有 save 权缺少 product:route:delete 时直接拒绝
        bindUser(OPERATOR_ID, false, List.of(ProductArchiveEnums.PERM_ROUTE_SAVE), List.of());
        BusinessException noDeletePerm = assertThrows(BusinessException.class, () -> service.saveRoutes(deleteDto));
        assertEquals(UserErrorCode.NO_PERMISSION.getCode(), noDeletePerm.getErrorCode().getCode());

        // 2. 有 delete 权但缺少 price=0 的修改权时拒绝（0 属有效非空值不可跳过）
        bindUser(OPERATOR_ID, false, List.of(ProductArchiveEnums.PERM_ROUTE_SAVE, ProductArchiveEnums.PERM_ROUTE_DELETE), List.of(
                grant(ProductArchiveEnums.RESOURCE_ITEM_ROUTE, "sortOrder", true, true),
                grant(ProductArchiveEnums.RESOURCE_ITEM_ROUTE, "outsourceId", true, true),
                grant(ProductArchiveEnums.RESOURCE_ITEM_ROUTE, "price", true, false)
        ));
        when(productItemDao.lockItems(List.of(1001L), itemScope)).thenReturn(List.of(item));
        when(headerDao.selectHeaderForUpdate(1001L)).thenReturn(header);
        when(routeDao.selectByItemIdForUpdate(1001L)).thenReturn(List.of(existing));

        BusinessException zeroFieldDenied = assertThrows(BusinessException.class, () -> service.saveRoutes(deleteDto));
        assertEquals(UserErrorCode.NO_PERMISSION.getCode(), zeroFieldDenied.getErrorCode().getCode());

        // 3. 补齐 price 修改权（原值为空/空串的 factoryId、patternCode、remark 均不授权）后删除成功
        bindUser(OPERATOR_ID, false, List.of(ProductArchiveEnums.PERM_ROUTE_SAVE, ProductArchiveEnums.PERM_ROUTE_DELETE), List.of(
                grant(ProductArchiveEnums.RESOURCE_ITEM_ROUTE, "sortOrder", true, true),
                grant(ProductArchiveEnums.RESOURCE_ITEM_ROUTE, "outsourceId", true, true),
                grant(ProductArchiveEnums.RESOURCE_ITEM_ROUTE, "price", true, true)
        ));
        when(productItemColorDao.selectList(any())).thenReturn(List.of());
        when(routeDao.softDeleteByIdAndVersion(eq(2001L), eq(1001L), eq(0), eq(OPERATOR_ID), any())).thenReturn(1);
        when(headerDao.incrementVersionIfUnchecked(eq(1001L), eq(1), eq(OPERATOR_ID), any())).thenReturn(1);
        when(headerDao.selectById(1001L)).thenReturn(buildHeader(1001L, 0, 2));
        when(routeDao.selectByItemId(1001L)).thenReturn(List.of());

        ProductItemRouteDetailVO result = service.saveRoutes(deleteDto);
        assertEquals(2, result.getHeader().getVersion());
        verify(routeDao).softDeleteByIdAndVersion(eq(2001L), eq(1001L), eq(0), eq(OPERATOR_ID), any());
    }

    /**
     * 验证首次无头表建头并发主键冲突兜底、跨款号行 ID 拦截与同款五元组唯一冲突拦截。
     *
     * <p>执行流程：步骤一 -> 模拟首次 insert 审核头触发 DuplicateKeyException，断言转为 AUTHORIZATION_CONFLICT ->
     * 步骤二 -> 提交不属于当前款号的行 ID，断言抛出 DATA_NOT_EXIST ->
     * 步骤三 -> 提交两条相同五元组的新增行，断言抛出 ALREADY_EXIST。</p>
     */
    @Test
    void guardsHeaderInitConflictCrossItemRowIdAndDuplicateFiveTuple() throws Exception {
        ProductItemEntity item = buildItem(1001L, "KH001", "卫衣", false);
        when(productItemDao.lockItems(List.of(1001L), itemScope)).thenReturn(List.of(item));
        when(headerDao.selectHeaderForUpdate(1001L)).thenReturn(null);
        when(headerDao.insert(any(ProductItemRouteHeaderEntity.class)))
                .thenThrow(new DuplicateKeyException("PRIMARY"));

        ProductItemRouteSaveDTO initDto = new ProductItemRouteSaveDTO();
        initDto.setItemId(1001L);
        initDto.setHeaderVersion(0);
        initDto.setRows(List.of());
        BusinessException initConflict = assertThrows(BusinessException.class, () -> service.saveRoutes(initDto));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT.getCode(), initConflict.getErrorCode().getCode());

        // 2. 跨款号行 ID 拒绝
        when(headerDao.selectHeaderForUpdate(1001L)).thenReturn(buildHeader(1001L, 0, 1));
        when(routeDao.selectByItemIdForUpdate(1001L)).thenReturn(List.of());
        when(productItemColorDao.selectList(any())).thenReturn(List.of());
        ProductItemRouteSaveDTO crossRowDto = mapper.readValue("""
                { "itemId": "1001", "headerVersion": 1, "rows": [ { "id": "99999", "version": 0, "remark": "跨款" } ] }
                """, ProductItemRouteSaveDTO.class);
        BusinessException crossEx = assertThrows(BusinessException.class, () -> service.saveRoutes(crossRowDto));
        assertEquals(UserErrorCode.DATA_NOT_EXIST.getCode(), crossEx.getErrorCode().getCode());

        // 3. 同款五元组冲突拒绝
        ProcessOutsourceEntity enabledOutsource = new ProcessOutsourceEntity();
        enabledOutsource.setId(3001L);
        enabledOutsource.setStatus(ProcessEnums.EnableStatus.ENABLED.getValue());
        when(processOutsourceDao.selectById(3001L)).thenReturn(enabledOutsource);

        ProductItemRouteSaveDTO dupDto = mapper.readValue("""
                {
                  "itemId": "1001",
                  "headerVersion": 1,
                  "rows": [
                    { "outsourceId": "3001", "patternCode": "PAT-1" },
                    { "outsourceId": "3001", "patternCode": " PAT-1 " }
                  ]
                }
                """, ProductItemRouteSaveDTO.class);
        BusinessException dupEx = assertThrows(BusinessException.class, () -> service.saveRoutes(dupDto));
        assertEquals(UserErrorCode.ALREADY_EXIST.getCode(), dupEx.getErrorCode().getCode());
    }

    /**
     * 验证款色按 productItem.colors 独立授权（不依赖 productColor），兼容自定义无来源 colorId 的款色。
     *
     * <p>执行流程：步骤一 -> 撤销 productColor 全部权限，仅授 productItem.colors 与 productItemRoute.colorIds ->
     * 步骤二 -> 调用 queryDetail 断言自定义款色（colorId=null）正常返回 colorOptions、colorIds 与 colorNames ->
     * 步骤三 -> 撤销 productItem.colors，再次调用 queryDetail 断言 colorOptions、colorIds、colorNames 全部隐藏为 null。</p>
     */
    @Test
    void authorizesGarmentColorsStrictlyByProductItemColorsIndependentOfProductColor() {
        ProductItemEntity item = buildItem(1001L, "KH001", "卫衣", false);
        ProductItemColorEntity customColor = new ProductItemColorEntity();
        customColor.setId(5001L);
        customColor.setItemId(1001L);
        customColor.setColorId(null);
        customColor.setCode("CUST-01");
        customColor.setName("客户定制深蓝");

        ProductItemRouteEntity route = buildRoute(2001L, 1001L, 3001L, 0);
        route.setColorIds(List.of(5001L));

        when(routeDao.selectVisibleItems(List.of(1001L), itemScope, null, false)).thenReturn(List.of(item));
        when(headerDao.selectById(1001L)).thenReturn(buildHeader(1001L, 0, 1));
        when(routeDao.selectByItemId(1001L)).thenReturn(List.of(route));
        when(productItemColorDao.selectList(any())).thenReturn(List.of(customColor));

        // 1. 撤销 productColor 全部权限，仅授 productItem.colors + productItemRoute.colorIds
        bindUser(OPERATOR_ID, false, List.of(ProductArchiveEnums.PERM_ROUTE_QUERY), List.of(
                grant("productItem", "colors", true, false),
                grant(ProductArchiveEnums.RESOURCE_ITEM_ROUTE, "colorIds", true, false)
        ));
        ProductItemRouteDetailVO visibleDetail = service.queryDetail(1001L);
        assertNotNull(visibleDetail.getColorOptions());
        assertEquals(1, visibleDetail.getColorOptions().size());
        assertEquals("CUST-01", visibleDetail.getColorOptions().get(0).getCode());
        assertEquals(List.of(5001L), visibleDetail.getRoutes().get(0).getColorIds());
        assertEquals(List.of("客户定制深蓝"), visibleDetail.getRoutes().get(0).getColorNames());

        // 2. 撤销 productItem.colors，即使拥有 productColor 与 productItemRoute.colorIds 也必须隐藏
        bindUser(OPERATOR_ID, false, List.of(ProductArchiveEnums.PERM_ROUTE_QUERY), List.of(
                grant("productColor", "name", true, false),
                grant(ProductArchiveEnums.RESOURCE_ITEM_ROUTE, "colorIds", true, false)
        ));
        ProductItemRouteDetailVO hiddenDetail = service.queryDetail(1001L);
        assertNull(hiddenDetail.getColorOptions());
        assertNull(hiddenDetail.getRoutes().get(0).getColorIds());
        assertNull(hiddenDetail.getRoutes().get(0).getColorNames());
    }

    /**
     * 验证跨款复制工艺：覆盖模式被清除非空字段改权拦截、逐字段读写过滤、款色按编码映射转换与子款裁剪。
     *
     * <p>执行流程：步骤一 -> 目标款已有非空 remark 路线，操作者缺少 remark 改权时覆盖复制被拒绝 ->
     * 步骤二 -> 补齐覆盖所需改权但保留 price 仅只读无改权，执行覆盖复制 ->
     * 步骤三 -> 断言源款色（code=C01->目标 6001，code=C99 无匹配被清空）按编码精准转换、无改权的 price 未复制、非套装目标子款被清空。</p>
     */
    @Test
    void copiesRoutesWithCoverPermissionGuardColorCodeMappingAndFieldFiltering() {
        ProductItemEntity sourceItem = buildItem(1001L, "SRC", "源款", true);
        ProductItemEntity targetItem = buildItem(1002L, "TGT", "目标单款", false);

        ProductItemRouteEntity srcRoute = buildRoute(2001L, 1001L, 3001L, 0);
        srcRoute.setSubItemId(1099L);
        srcRoute.setSortOrder(1);
        srcRoute.setPatternCode("PAT-A");
        srcRoute.setPrice(new BigDecimal("25.0000"));
        srcRoute.setColorIds(List.of(5001L, 5002L));
        srcRoute.setImageFileIds(List.of(7001L));

        ProductItemRouteEntity targetExisting = buildRoute(2099L, 1002L, 3002L, 0);
        targetExisting.setSortOrder(0);
        targetExisting.setRemark("目标既有备注");

        when(productItemDao.lockItems(List.of(1001L, 1002L), itemScope)).thenReturn(List.of(sourceItem, targetItem));
        when(routeDao.selectByItemId(1001L)).thenReturn(List.of(srcRoute));
        when(headerDao.selectHeaderForUpdate(1002L)).thenReturn(buildHeader(1002L, 0, 1));
        when(routeDao.selectByItemIdForUpdate(1002L)).thenReturn(List.of(targetExisting));

        ProductItemRouteCopyDTO copyDto = new ProductItemRouteCopyDTO();
        copyDto.setSourceItemId(1001L);
        copyDto.setTargetItemId(1002L);
        copyDto.setTargetHeaderVersion(1);
        copyDto.setCoverFlag(true);

        // 1. 覆盖模式缺少目标既有行 remark 修改权 -> 拒绝
        bindUser(OPERATOR_ID, false, List.of(ProductArchiveEnums.PERM_ROUTE_COPY, ProcessEnums.PERM_OUTSOURCE_QUERY), List.of(
                grant(ProductArchiveEnums.RESOURCE_ITEM_ROUTE, "outsourceId", true, true),
                grant(ProductArchiveEnums.RESOURCE_ITEM_ROUTE, "sortOrder", true, true),
                grant(ProductArchiveEnums.RESOURCE_ITEM_ROUTE, "remark", true, false)
        ));
        BusinessException coverDenied = assertThrows(BusinessException.class, () -> service.copyRoutes(copyDto));
        assertEquals(UserErrorCode.NO_PERMISSION.getCode(), coverDenied.getErrorCode().getCode());

        // 2. 补齐覆盖字段修改权，授予 colorIds/imageFileIds 读写与 productItem.colors 查看，但不授 price 修改权
        bindUser(OPERATOR_ID, false, List.of(ProductArchiveEnums.PERM_ROUTE_COPY, ProcessEnums.PERM_OUTSOURCE_QUERY), List.of(
                grant("productItem", "colors", true, false),
                grant(ProductArchiveEnums.RESOURCE_ITEM_ROUTE, "outsourceId", true, true),
                grant(ProductArchiveEnums.RESOURCE_ITEM_ROUTE, "sortOrder", true, true),
                grant(ProductArchiveEnums.RESOURCE_ITEM_ROUTE, "patternCode", true, true),
                grant(ProductArchiveEnums.RESOURCE_ITEM_ROUTE, "colorIds", true, true),
                grant(ProductArchiveEnums.RESOURCE_ITEM_ROUTE, "imageFileIds", true, true),
                grant(ProductArchiveEnums.RESOURCE_ITEM_ROUTE, "remark", true, true),
                grant(ProductArchiveEnums.RESOURCE_ITEM_ROUTE, "price", true, false)
        ));

        ProductItemColorEntity srcColor1 = buildColor(5001L, 1001L, "C01", "藏青");
        ProductItemColorEntity srcColor2 = buildColor(5002L, 1001L, "C99", "源独有色");
        ProductItemColorEntity tgtColor1 = buildColor(6001L, 1002L, "C01", "目标藏青");
        when(productItemColorDao.selectList(any()))
                .thenReturn(List.of(srcColor1, srcColor2))
                .thenReturn(List.of(tgtColor1));
        when(routeDao.softDeleteByItemId(eq(1002L), eq(OPERATOR_ID), any())).thenReturn(1);
        when(routeDao.insert(any(ProductItemRouteEntity.class))).thenReturn(1);
        when(headerDao.incrementVersionIfUnchecked(eq(1002L), eq(1), eq(OPERATOR_ID), any())).thenReturn(1);

        service.copyRoutes(copyDto);

        ArgumentCaptor<ProductItemRouteEntity> insertedCaptor = ArgumentCaptor.forClass(ProductItemRouteEntity.class);
        verify(routeDao).insert(insertedCaptor.capture());
        ProductItemRouteEntity copied = insertedCaptor.getValue();
        assertEquals(1002L, copied.getItemId());
        assertNull(copied.getSubItemId(), "目标为非套装时子款必须清空");
        assertEquals(List.of(6001L), copied.getColorIds(), "款色必须按色号 C01 转换为目标款色 ID 6001，未匹配 C99 忽略");
        assertEquals(List.of(7001L), copied.getImageFileIds(), "同时具备源查+目标改权的文件关联应复制");
        assertNull(copied.getPrice(), "缺少 price 修改权时不得复制工价");
    }

    /**
     * 验证 R08 来源查询权边界：缺少 process:outsource:query 或 process:part:query 时拒绝新绑/改绑，
     * 但既有行未修改 outsourceId/partId 仅改 remark 仍正常放行；复制工艺同步校验来源查询权。
     *
     * <p>执行流程：步骤一 -> 授予 save 与 outsourceId/partId/remark 改权但不授 process:outsource:query，
     * 断言新增行与改绑 outsourceId 均抛 NO_PERMISSION ->
     * 步骤二 -> 补齐 process:outsource:query 但不授 process:part:query，断言新增行与改绑 partId 均抛 NO_PERMISSION ->
     * 步骤三 -> 同时缺少两项来源查询权，仅修改既有行的 remark，断言保存成功放行 ->
     * 步骤四 -> 复制工艺缺少 process:outsource:query 时拒绝；有 outsource 查询权但缺 process:part:query 时源行 partId 被过滤置空。</p>
     *
     * @throws Exception JSON 反序列化失败时抛出
     */
    @Test
    void rejectsBindingOutsourceOrPartWithoutSourceQueryPermissionWhileAllowingUnchangedExistingRows() throws Exception {
        ProductItemEntity item = buildItem(1001L, "KH001", "卫衣", false);
        ProductItemRouteHeaderEntity header = buildHeader(1001L, 0, 1);
        ProductItemRouteEntity existing = buildRoute(2001L, 1001L, 3001L, 0);
        existing.setPartId(4001L);
        existing.setRemark("原备注");

        ProcessOutsourceEntity enabledOutsource = new ProcessOutsourceEntity();
        enabledOutsource.setId(3002L);
        enabledOutsource.setStatus(ProcessEnums.EnableStatus.ENABLED.getValue());
        ProcessPartEntity enabledPart = new ProcessPartEntity();
        enabledPart.setId(4002L);
        enabledPart.setStatus(ProcessEnums.EnableStatus.ENABLED.getValue());

        when(productItemDao.lockItems(List.of(1001L), itemScope)).thenReturn(List.of(item));
        when(headerDao.selectHeaderForUpdate(1001L)).thenReturn(header);
        when(routeDao.selectByItemIdForUpdate(1001L)).thenReturn(List.of(existing));
        when(productItemColorDao.selectList(any())).thenReturn(List.of());
        when(processOutsourceDao.selectById(3002L)).thenReturn(enabledOutsource);
        when(processPartDao.selectById(4002L)).thenReturn(enabledPart);

        List<UserPermission.FieldGrant> editGrants = List.of(
                grant(ProductArchiveEnums.RESOURCE_ITEM_ROUTE, "outsourceId", true, true),
                grant(ProductArchiveEnums.RESOURCE_ITEM_ROUTE, "partId", true, true),
                grant(ProductArchiveEnums.RESOURCE_ITEM_ROUTE, "remark", true, true)
        );

        // 1. 缺 process:outsource:query -> 新增行与改绑 outsourceId 均拒绝 NO_PERMISSION
        bindUser(OPERATOR_ID, false, List.of(ProductArchiveEnums.PERM_ROUTE_SAVE), editGrants);
        ProductItemRouteSaveDTO newOutsourceDto = mapper.readValue("""
                { "itemId": "1001", "headerVersion": 1, "rows": [ { "outsourceId": "3002" } ] }
                """, ProductItemRouteSaveDTO.class);
        BusinessException newOsEx = assertThrows(BusinessException.class, () -> service.saveRoutes(newOutsourceDto));
        assertEquals(UserErrorCode.NO_PERMISSION.getCode(), newOsEx.getErrorCode().getCode());

        ProductItemRouteSaveDTO changeOutsourceDto = mapper.readValue("""
                { "itemId": "1001", "headerVersion": 1, "rows": [ { "id": "2001", "version": 0, "outsourceId": "3002" } ] }
                """, ProductItemRouteSaveDTO.class);
        BusinessException changeOsEx = assertThrows(BusinessException.class, () -> service.saveRoutes(changeOutsourceDto));
        assertEquals(UserErrorCode.NO_PERMISSION.getCode(), changeOsEx.getErrorCode().getCode());

        // 2. 补齐 process:outsource:query 但缺 process:part:query -> 新增行与改绑 partId 均拒绝 NO_PERMISSION
        bindUser(OPERATOR_ID, false, List.of(ProductArchiveEnums.PERM_ROUTE_SAVE, ProcessEnums.PERM_OUTSOURCE_QUERY), editGrants);
        ProductItemRouteSaveDTO newPartDto = mapper.readValue("""
                { "itemId": "1001", "headerVersion": 1, "rows": [ { "outsourceId": "3002", "partId": "4002" } ] }
                """, ProductItemRouteSaveDTO.class);
        BusinessException newPartEx = assertThrows(BusinessException.class, () -> service.saveRoutes(newPartDto));
        assertEquals(UserErrorCode.NO_PERMISSION.getCode(), newPartEx.getErrorCode().getCode());

        ProductItemRouteSaveDTO changePartDto = mapper.readValue("""
                { "itemId": "1001", "headerVersion": 1, "rows": [ { "id": "2001", "version": 0, "partId": "4002" } ] }
                """, ProductItemRouteSaveDTO.class);
        BusinessException changePartEx = assertThrows(BusinessException.class, () -> service.saveRoutes(changePartDto));
        assertEquals(UserErrorCode.NO_PERMISSION.getCode(), changePartEx.getErrorCode().getCode());

        // 3. 同时缺少两项来源查询权，但既有行未修改 outsourceId 与 partId，仅修改 remark -> 正常放行
        bindUser(OPERATOR_ID, false, List.of(ProductArchiveEnums.PERM_ROUTE_SAVE), editGrants);
        when(routeDao.update(any(ProductItemRouteEntity.class), any())).thenReturn(1);
        when(headerDao.incrementVersionIfUnchecked(eq(1001L), eq(1), eq(OPERATOR_ID), any())).thenReturn(1);
        when(headerDao.selectById(1001L)).thenReturn(buildHeader(1001L, 0, 2));
        when(routeDao.selectByItemId(1001L)).thenReturn(List.of(existing));

        ProductItemRouteSaveDTO remarkOnlyDto = mapper.readValue("""
                { "itemId": "1001", "headerVersion": 1, "rows": [ { "id": "2001", "version": 0, "remark": "更新备注" } ] }
                """, ProductItemRouteSaveDTO.class);
        ProductItemRouteDetailVO saved = service.saveRoutes(remarkOnlyDto);
        assertEquals(2, saved.getHeader().getVersion());

        // 4. 复制工艺：缺 process:outsource:query 拒绝；有 outsource 查询权但缺 process:part:query 时源行 partId 被过滤置空
        ProductItemEntity targetItem = buildItem(1002L, "KH002", "目标款", false);
        when(productItemDao.lockItems(List.of(1001L, 1002L), itemScope)).thenReturn(List.of(item, targetItem));
        when(headerDao.selectHeaderForUpdate(1002L)).thenReturn(buildHeader(1002L, 0, 0));
        when(routeDao.selectByItemIdForUpdate(1002L)).thenReturn(List.of());
        when(routeDao.insert(any(ProductItemRouteEntity.class))).thenReturn(1);
        when(headerDao.incrementVersionIfUnchecked(eq(1002L), eq(0), eq(OPERATOR_ID), any())).thenReturn(1);

        ProductItemRouteCopyDTO copyDto = new ProductItemRouteCopyDTO();
        copyDto.setSourceItemId(1001L);
        copyDto.setTargetItemId(1002L);
        copyDto.setTargetHeaderVersion(0);
        copyDto.setCoverFlag(false);

        bindUser(OPERATOR_ID, false, List.of(ProductArchiveEnums.PERM_ROUTE_COPY), editGrants);
        BusinessException copyNoOsEx = assertThrows(BusinessException.class, () -> service.copyRoutes(copyDto));
        assertEquals(UserErrorCode.NO_PERMISSION.getCode(), copyNoOsEx.getErrorCode().getCode());

        bindUser(OPERATOR_ID, false, List.of(ProductArchiveEnums.PERM_ROUTE_COPY, ProcessEnums.PERM_OUTSOURCE_QUERY), editGrants);
        service.copyRoutes(copyDto);
        ArgumentCaptor<ProductItemRouteEntity> copiedCaptor = ArgumentCaptor.forClass(ProductItemRouteEntity.class);
        verify(routeDao).insert(copiedCaptor.capture());
        assertEquals(3001L, copiedCaptor.getValue().getOutsourceId());
        assertNull(copiedCaptor.getValue().getPartId(), "缺少 process:part:query 时复制工艺不得写入源行 partId");
    }

    /**
     * 验证单级审核与撤审状态机（空路线拒绝审核、审核锁定、撤审清空审核人/时间）。
     *
     * <p>执行流程：步骤一 -> 空路线款号审核抛出 PARAM_ERROR ->
     * 步骤二 -> 有路线款号审核成功写审核人与审核时间并递增头版本 ->
     * 步骤三 -> 已审状态下保存被锁定拒绝；撤审后清空 checkBy/checkTime 并递增版本。</p>
     */
    @Test
    void enforcesAuditAndUnauditStateMachineAndEmptyRouteGuard() {
        ProductItemEntity item = buildItem(1001L, "KH001", "卫衣", false);
        when(productItemDao.lockItems(List.of(1001L), itemScope)).thenReturn(List.of(item));
        when(headerDao.selectHeaderForUpdate(1001L)).thenReturn(buildHeader(1001L, 0, 1));
        when(routeDao.selectByItemIdForUpdate(1001L)).thenReturn(List.of());

        ProductItemRouteAuditDTO auditDto = new ProductItemRouteAuditDTO();
        auditDto.setItemId(1001L);
        auditDto.setHeaderVersion(1);
        BusinessException emptyAudit = assertThrows(BusinessException.class, () -> service.audit(auditDto));
        assertEquals(UserErrorCode.PARAM_ERROR.getCode(), emptyAudit.getErrorCode().getCode());

        // 有路线时审核成功
        when(routeDao.selectByItemIdForUpdate(1001L)).thenReturn(List.of(buildRoute(2001L, 1001L, 3001L, 0)));
        when(headerDao.conditionalUpdateAudit(eq(1001L), eq(0), eq(1), eq(OPERATOR_ID), any(), eq(1), eq(OPERATOR_ID), any()))
                .thenReturn(1);
        UserEntity checker = new UserEntity();
        checker.setId(OPERATOR_ID);
        checker.setRealName("张审核");
        when(userService.getById(OPERATOR_ID)).thenReturn(checker);

        ProductItemRouteHeaderVO auditedHeader = service.audit(auditDto);
        assertEquals(1, auditedHeader.getCheckState());
        assertEquals(2, auditedHeader.getVersion());
        assertEquals("张审核", auditedHeader.getCheckByName());

        // 已审状态下保存被锁定拒绝
        when(headerDao.selectHeaderForUpdate(1001L)).thenReturn(buildHeader(1001L, 1, 2));
        ProductItemRouteSaveDTO lockedSave = new ProductItemRouteSaveDTO();
        lockedSave.setItemId(1001L);
        lockedSave.setHeaderVersion(2);
        lockedSave.setRows(List.of());
        BusinessException lockedEx = assertThrows(BusinessException.class, () -> service.saveRoutes(lockedSave));
        assertEquals(UserErrorCode.PARAM_ERROR.getCode(), lockedEx.getErrorCode().getCode());

        // 撤消审核成功并清空审核人/时间
        ProductItemRouteAuditDTO unauditDto = new ProductItemRouteAuditDTO();
        unauditDto.setItemId(1001L);
        unauditDto.setHeaderVersion(2);
        when(headerDao.conditionalUpdateAudit(eq(1001L), eq(1), eq(0), eq(null), eq(null), eq(2), eq(OPERATOR_ID), any()))
                .thenReturn(1);
        ProductItemRouteHeaderVO unauditedHeader = service.unaudit(unauditDto);
        assertEquals(0, unauditedHeader.getCheckState());
        assertEquals(3, unauditedHeader.getVersion());
        assertNull(unauditedHeader.getCheckBy());
        assertNull(unauditedHeader.getCheckByName());
        assertNull(unauditedHeader.getCheckTime());
    }

    /**
     * 验证受保护私有文件防跨记录盗绑、超范围拒绝与收回字段查看权后流式读取拒绝。
     *
     * <p>执行流程：步骤一 -> 保存时尝试绑定已归属其他路线的受保护文件，断言抛出 NO_PERMISSION ->
     * 步骤二 -> 绑定文件超出当前用户 PRODUCT_ITEM 范围或收回 imageFileIds 查看权时 streamFile 拒绝 ->
     * 步骤三 -> 范围内且具备 imageFileIds 查看权时成功流式写出内容。</p>
     *
     * @throws Exception 文件流测试异常
     */
    @Test
    void guardsProtectedRouteFileAntiHijackAndScopedStreaming() throws Exception {
        // 1. 跨记录盗绑拦截
        ProductItemEntity item = buildItem(1001L, "KH001", "卫衣", false);
        ProcessOutsourceEntity enabledOutsource = new ProcessOutsourceEntity();
        enabledOutsource.setId(3001L);
        enabledOutsource.setStatus(ProcessEnums.EnableStatus.ENABLED.getValue());
        FileEntity routeFile = buildProtectedRouteFile(7001L, OPERATOR_ID);

        when(productItemDao.lockItems(List.of(1001L), itemScope)).thenReturn(List.of(item));
        when(headerDao.selectHeaderForUpdate(1001L)).thenReturn(buildHeader(1001L, 0, 1));
        when(routeDao.selectByItemIdForUpdate(1001L)).thenReturn(List.of());
        when(productItemColorDao.selectList(any())).thenReturn(List.of());
        when(processOutsourceDao.selectById(3001L)).thenReturn(enabledOutsource);
        when(fileDao.selectByIdForUpdate(7001L)).thenReturn(routeFile);
        when(routeDao.existsOtherFileBinding(7001L, null)).thenReturn(true);

        ProductItemRouteSaveDTO hijackDto = mapper.readValue("""
                { "itemId": "1001", "headerVersion": 1, "rows": [ { "outsourceId": "3001", "imageFileIds": ["7001"] } ] }
                """, ProductItemRouteSaveDTO.class);
        BusinessException hijackEx = assertThrows(BusinessException.class, () -> service.saveRoutes(hijackDto));
        assertEquals(UserErrorCode.NO_PERMISSION.getCode(), hijackEx.getErrorCode().getCode());

        // 2. streamFile 范围外拒绝、收回字段查看权拒绝、授权范围内成功
        ProductItemRouteEntity boundRoute = buildRoute(2001L, 1001L, 3001L, 0);
        boundRoute.setImageFileIds(List.of(7001L));
        when(fileDao.selectById(7001L)).thenReturn(routeFile);
        when(routeDao.selectByFileId(7001L)).thenReturn(List.of(boundRoute));

        // 范围外拒绝
        when(routeDao.selectVisibleItemIds(anyCollection(), eq(itemScope))).thenReturn(List.of());
        BusinessException outOfScopeEx = assertThrows(BusinessException.class,
                () -> service.streamFile(7001L, false, new MockHttpServletResponse()));
        assertEquals(UserErrorCode.NO_PERMISSION.getCode(), outOfScopeEx.getErrorCode().getCode());

        // 范围内但无 imageFileIds 查看权拒绝
        when(routeDao.selectVisibleItemIds(anyCollection(), eq(itemScope))).thenReturn(List.of(1001L));
        bindUser(OPERATOR_ID, false, List.of(ProductArchiveEnums.PERM_ROUTE_QUERY), List.of(
                grant(ProductArchiveEnums.RESOURCE_ITEM_ROUTE, "attachmentFileIds", true, false)
        ));
        BusinessException noFieldPermEx = assertThrows(BusinessException.class,
                () -> service.streamFile(7001L, false, new MockHttpServletResponse()));
        assertEquals(UserErrorCode.NO_PERMISSION.getCode(), noFieldPermEx.getErrorCode().getCode());

        // 范围内且有 imageFileIds 查看权 -> 成功流式写出
        bindUser(OPERATOR_ID, false, List.of(ProductArchiveEnums.PERM_ROUTE_QUERY), List.of(
                grant(ProductArchiveEnums.RESOURCE_ITEM_ROUTE, "imageFileIds", true, false)
        ));
        when(fileStorageService.openStream(routeFile.getFileKey()))
                .thenReturn(new ByteArrayInputStream("PNGDATA".getBytes(StandardCharsets.UTF_8)));
        MockHttpServletResponse response = new MockHttpServletResponse();
        service.streamFile(7001L, false, response);
        assertEquals("PNGDATA", response.getContentAsString());
        assertEquals("nosniff", response.getHeader("X-Content-Type-Options"));
    }

    /**
     * 验证全部 6 处上游档案反向引用拦截（外发工序、工序部位、币种删改码、款号删除、套装子款含内建子款独立路线、款色移除）。
     *
     * <p>执行流程：步骤一 -> 验证外发工序 deleteBatch 与工序部位 delete 被路线引用拦截 ->
     * 步骤二 -> 验证币种 delete 与改码 update 被路线引用拦截 ->
     * 步骤三 -> 验证款号 delete、套装移除子款（含内建子款父款未引用但自身有独立路线）与款色移除均被反向拦截。</p>
     */
    @Test
    void enforcesAllSixReverseReferenceGuardsIncludingBuiltInChildOwnRoutes() {
        // 1. 外发工序删除拦截
        ProcessOutsourceDao outsourceDao = mock(ProcessOutsourceDao.class);
        PartnerFactoryDao factoryDao = mock(PartnerFactoryDao.class);
        ProcessOutsourceServiceImpl outsourceService = new ProcessOutsourceServiceImpl(
                mock(BizNoUtil.class), fieldAccess, mock(DictDao.class), mock(DictDataDao.class),
                mock(PartnerFactoryTypeService.class), factoryDao, dataChangeLogDao, auditEventPublisher,
                userService, routeDao, dataScopeResolver);
        ReflectionTestUtils.setField(outsourceService, "baseMapper", outsourceDao);
        ProcessOutsourceEntity osRow = new ProcessOutsourceEntity();
        osRow.setId(3001L);
        osRow.setName("烫画");
        osRow.setVersion(0);
        when(outsourceDao.selectByIdsForUpdate(List.of(3001L))).thenReturn(List.of(osRow));
        when(factoryDao.selectReferencingFactoryNamesByProcessId(eq(3001L), anyInt())).thenReturn(List.of());
        when(routeDao.selectReferencingItemCodesByOutsourceIds(eq(List.of(3001L)), anyInt(), eq(itemScope))).thenReturn(List.of("KH001"));

        ProcessOutsourceActionDTO osDel = new ProcessOutsourceActionDTO();
        ProcessOutsourceActionDTO.Target osTarget = new ProcessOutsourceActionDTO.Target();
        osTarget.setId(3001L);
        osTarget.setVersion(0);
        osDel.setItems(List.of(osTarget));
        BusinessException osEx = assertThrows(BusinessException.class, () -> outsourceService.deleteBatch(osDel));
        assertTrue(osEx.getMessage().contains("KH001"));
        // 同一工序存在不可见款号，仍要拒绝删除且不能暴露任何部分匹配编码。
        when(routeDao.selectReferencingItemCodesByOutsourceIds(eq(List.of(3001L)), anyInt(), eq(itemScope)))
                .thenReturn(List.of("", "KH001"));
        BusinessException hidden = assertThrows(BusinessException.class, () -> outsourceService.deleteBatch(osDel));
        assertTrue(hidden.getMessage().contains("工艺路线引用"));
        assertFalse(hidden.getMessage().contains("KH001"));

        // 2. 工序部位删除拦截
        ProcessPartDao partDao = mock(ProcessPartDao.class);
        ProcessPartServiceImpl partService = new ProcessPartServiceImpl(
                fieldAccess, mock(BizNoUtil.class), userService, mock(ProcessOperationDao.class),
                dataChangeLogDao, auditEventPublisher, routeDao, dataScopeResolver);
        ReflectionTestUtils.setField(partService, "baseMapper", partDao);
        ProcessPartEntity partRow = new ProcessPartEntity();
        partRow.setId(4001L);
        partRow.setVersion(0);
        when(partDao.selectByIdsForUpdate(List.of(4001L))).thenReturn(List.of(partRow));
        when(partDao.existsChildExcludingBatch(4001L, List.of(4001L))).thenReturn(false);
        when(partDao.existsOperationPartRef(4001L)).thenReturn(false);
        when(routeDao.selectReferencingItemCodesByPartIds(eq(List.of(4001L)), anyInt(), eq(itemScope))).thenReturn(List.of("KH002"));

        ProcessPartBatchDTO partDel = new ProcessPartBatchDTO();
        ProcessPartBatchDTO.Item partTarget = new ProcessPartBatchDTO.Item();
        partTarget.setId(4001L);
        partTarget.setVersion(0);
        partDel.setItems(List.of(partTarget));
        BusinessException partEx = assertThrows(BusinessException.class, () -> partService.delete(partDel));
        assertTrue(partEx.getMessage().contains("KH002"));

        // 3. 币种删除与改码拦截
        BasicCurrencyDao currencyDao = mock(BasicCurrencyDao.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<BasicCurrencyService> selfProvider = mock(ObjectProvider.class);
        BasicCurrencyServiceImpl currencyService = new BasicCurrencyServiceImpl(fieldAccess, selfProvider, routeDao);
        ReflectionTestUtils.setField(currencyService, "baseMapper", currencyDao);
        BasicCurrencyEntity curRow = new BasicCurrencyEntity();
        curRow.setId(801L);
        curRow.setCode("USD");
        curRow.setName("美元");
        curRow.setBaseFlag(false);
        curRow.setDefaultFlag(false);
        curRow.setVersion(0);
        when(currencyDao.lockVersion(801L)).thenReturn(0);
        when(currencyDao.selectById(801L)).thenReturn(curRow);
        when(currencyDao.referenced(801L)).thenReturn(false);
        when(routeDao.existsByCurrencyId(801L)).thenReturn(true);

        BasicCurrencyUpdateDTO curDel = new BasicCurrencyUpdateDTO();
        curDel.setId(801L);
        curDel.setVersion(0);
        BusinessException curDelEx = assertThrows(BusinessException.class, () -> currencyService.delete(curDel));
        assertTrue(curDelEx.getMessage().contains("款工艺路线"));

        // 币种改码同样触发 requireUnused 拦截（显式登记 code 为提交字段以走真实 FieldAccess.merge）
        when(currencyDao.overlaps(any())).thenReturn(false);
        BasicCurrencyUpdateDTO curRename = new BasicCurrencyUpdateDTO();
        curRename.setId(801L);
        curRename.setVersion(0);
        curRename.setCode("USD2");
        curRename.setName("美元");
        RequestUtil.recordSubmittedProperties(curRename, Set.of("code"));
        BusinessException curUpdateEx = assertThrows(BusinessException.class, () -> currencyService.update(curRename));
        assertTrue(curUpdateEx.getMessage().contains("款工艺路线"));

        // 4, 5, 6. 款号删除、套装子款移除（含内建子款独立路线）、款色移除拦截
        ProductItemDao itemDao = mock(ProductItemDao.class);
        ProductSetPartDao setPartDao = mock(ProductSetPartDao.class);
        ProductItemServiceImpl itemService = new ProductItemServiceImpl(
                null, null, null, null, setPartDao, null, null, null, null, null, null,
                fieldAccess, dataScopeResolver, null, routeDao);
        ReflectionTestUtils.setField(itemService, "baseMapper", itemDao);
        // 手工构建服务时同步注入申请来源。无申请占用的款号仍须检查工艺路线。
        ProductApplicationDao applications = mock(ProductApplicationDao.class);
        ReflectionTestUtils.setField(itemService, "applicationDao", applications);
        when(applications.exists(any())).thenReturn(false);

        // 4. 款号删除拦截
        ProductItemEntity itemEntity = buildItem(1001L, "KH001", "卫衣", false);
        itemEntity.setVersion(0);
        when(itemDao.lockItems(anyCollection(), eq(itemScope))).thenReturn(List.of(itemEntity));
        when(itemDao.lockSkus(anyCollection(), eq(itemScope))).thenReturn(List.of());
        when(setPartDao.exists(any())).thenReturn(false);
        when(routeDao.existsByItemIdOrSubItemId(1001L)).thenReturn(true);
        ProductItemActionDTO itemDel = new ProductItemActionDTO();
        itemDel.setId(1001L);
        itemDel.setVersion(0);
        BusinessException itemDelEx = assertThrows(BusinessException.class, () -> itemService.delete(itemDel));
        assertTrue(itemDelEx.getMessage().contains("款工艺路线"));
        verify(applications).exists(any());
        verify(routeDao).existsByItemIdOrSubItemId(1001L);

        // 5a. 套装移除子款：父款路线引用 sub_item_id 拦截
        ProductSetPartEntity partLink = new ProductSetPartEntity();
        partLink.setId(77L);
        partLink.setSetItemId(1001L);
        partLink.setChildItemId(1010L);
        ProductItemEntity extChild = buildItem(1010L, "SUB1", "外部子款", false);
        when(routeDao.existsBySubItemId(1001L, 1010L)).thenReturn(true);
        BusinessException detachSubEx = assertThrows(BusinessException.class,
                () -> ReflectionTestUtils.invokeMethod(itemService, "detach", partLink, extChild));
        assertTrue(detachSubEx.getMessage().contains("款工艺路线"));

        // 5b. 套装移除内建子款：父款未引用 sub_item_id，但内建子款自身作为 item_id 存在独立路线时仍拦截
        ProductSetPartEntity builtInLink = new ProductSetPartEntity();
        builtInLink.setId(78L);
        builtInLink.setSetItemId(1001L);
        builtInLink.setChildItemId(1011L);
        ProductItemEntity builtInChild = buildItem(1011L, "IN1", "内建子款", false);
        builtInChild.setOwnerSetId(1001L);
        when(routeDao.existsBySubItemId(1001L, 1011L)).thenReturn(false);
        when(itemDao.listMappings(1001L, itemScope)).thenReturn(List.of());
        when(itemDao.lockSkus(List.of(1011L), itemScope)).thenReturn(List.of());
        when(routeDao.existsByItemIdOrSubItemId(1011L)).thenReturn(true);
        BusinessException detachBuiltInEx = assertThrows(BusinessException.class,
                () -> ReflectionTestUtils.invokeMethod(itemService, "detach", builtInLink, builtInChild));
        assertTrue(detachBuiltInEx.getMessage().contains("内建子款"));

        // 6. 移除款色被 color_ids 引用拦截
        ProductItemColorEntity activeColor = buildColor(5001L, 1001L, "C01", "黑色");
        when(itemDao.readColors(1001L, false, itemScope)).thenReturn(List.of(activeColor));
        when(itemDao.readColors(1001L, true, itemScope)).thenReturn(List.of());
        when(routeDao.existsByItemColorId(5001L)).thenReturn(true);
        BusinessException colorDelEx = assertThrows(BusinessException.class,
                () -> ReflectionTestUtils.invokeMethod(itemService, "syncColors",
                        itemEntity, List.<ProductItemColorUpdateDTO>of(), List.of()));
        assertTrue(colorDelEx.getMessage().contains("款色已被款工艺路线引用"));
        verify(routeDao, times(1)).existsByItemColorId(5001L);
    }

    /** 构造测试用款号主档实体。 */
    private static ProductItemEntity buildItem(Long id, String code, String name, boolean setFlag) {
        ProductItemEntity entity = new ProductItemEntity();
        entity.setId(id);
        entity.setCode(code);
        entity.setName(name);
        entity.setSetFlag(setFlag);
        entity.setDesignFlag(false);
        entity.setVersion(0);
        entity.setDeleted(false);
        return entity;
    }

    /** 构造测试用工艺路线审核头实体。 */
    private static ProductItemRouteHeaderEntity buildHeader(Long itemId, int checkState, int version) {
        ProductItemRouteHeaderEntity entity = new ProductItemRouteHeaderEntity();
        entity.setItemId(itemId);
        entity.setCheckState(checkState);
        entity.setVersion(version);
        return entity;
    }

    /** 构造测试用工艺路线明细实体。 */
    private static ProductItemRouteEntity buildRoute(Long id, Long itemId, Long outsourceId, int version) {
        ProductItemRouteEntity entity = new ProductItemRouteEntity();
        entity.setId(id);
        entity.setItemId(itemId);
        entity.setOutsourceId(outsourceId);
        entity.setSortOrder(0);
        entity.setPatternCode("");
        entity.setPatternName("");
        entity.setCraftRemark("");
        entity.setRemark("");
        entity.setColorIds(new ArrayList<>());
        entity.setImageFileIds(new ArrayList<>());
        entity.setColorImageFileIds(new ArrayList<>());
        entity.setPositionImageFileIds(new ArrayList<>());
        entity.setAttachmentFileIds(new ArrayList<>());
        entity.setVersion(version);
        entity.setDeleted(DeletedEnum.NOT_DELETED.getValue());
        return entity;
    }

    /** 构造测试用款色实体。 */
    private static ProductItemColorEntity buildColor(Long id, Long itemId, String code, String name) {
        ProductItemColorEntity entity = new ProductItemColorEntity();
        entity.setId(id);
        entity.setItemId(itemId);
        entity.setCode(code);
        entity.setName(name);
        return entity;
    }

    /** 构造受保护款工艺路线文件实体。 */
    private static FileEntity buildProtectedRouteFile(Long id, Long creatorId) {
        FileEntity file = new FileEntity();
        file.setId(id);
        file.setFolderType(FileFolderTypeEnum.PRODUCT_TECH_ARCHIVE.getValue());
        file.setFileKey("private/product/tech-archive/item-route/test-" + id + ".png");
        file.setFileName("test.png");
        file.setFileType("png");
        file.setFileSize(7L);
        file.setDeleted(DeletedEnum.NOT_DELETED.getValue());
        file.setCreateBy(creatorId);
        return file;
    }

    /** 绑定测试请求用户与权限集合。 */
    private static void bindUser(Long userId,
                                 boolean admin,
                                 List<String> perms,
                                 List<UserPermission.FieldGrant> grants) {
        RequestUtil.setRequestUser(new RequestUser() {
            @Override
            public Long getId() {
                return userId;
            }

            @Override
            public UserTypeEnum getUserType() {
                return UserTypeEnum.ADMIN_USER;
            }

            @Override
            public String getUserName() {
                return "tester_" + userId;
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
        });
        UserPermission permission = new UserPermission();
        permission.setPermissionList(perms);
        permission.setFieldPermissions(grants);
        RequestUtil.setPermissionSource(() -> permission);
        RequestUtil.setSessionVerifier(() -> { });
    }

    /** 构造单条字段权限授权项。 */
    private static UserPermission.FieldGrant grant(String resource, String field, boolean view, boolean edit) {
        return new UserPermission.FieldGrant(resource, field, view, edit);
    }
}
