package com.diluxue.diplus.boot.module.business.archivesync;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.boot.module.business.archivesync.dao.ArchiveSyncDao;
import com.diluxue.diplus.boot.module.business.archivesync.domain.dto.ArchiveSyncAddDTO;
import com.diluxue.diplus.boot.module.business.archivesync.domain.vo.ArchiveSyncVO;
import com.diluxue.diplus.boot.module.business.archivesync.service.ArchiveSyncService;
import com.diluxue.diplus.boot.module.business.archivesync.service.MaterialSyncService;
import com.diluxue.diplus.boot.module.business.customer.dao.CustomerAddressDao;
import com.diluxue.diplus.boot.module.business.customer.dao.CustomerArchiveDao;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.CustomerArchiveUpdateDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerAddressEntity;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerBrandEntity;
import com.diluxue.diplus.boot.module.business.customer.service.CustomerArchiveService;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductSkuService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 用真实的请求反序列化、客户约束和 Spring 事务代理核对接收边界，数据库只用替身。
 * @author lzl
 */
class ArchiveSyncServiceTest {
    private static final ValidatorFactory VALIDATORS = Validation.buildDefaultValidatorFactory();
    private static final LocalDateTime TIME = LocalDateTime.of(2026, 12, 29, 9, 10);
    private static final String INSERT = """
            {"kind":"customer_archive","sourceKey":"38","operation":"INSERT","after":{"code":"001","name":"示例"}}
            """;
    private final ArchiveSyncDao sync = mock(ArchiveSyncDao.class);
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    private final CustomerArchiveDao customers = mock(CustomerArchiveDao.class);
    private final CustomerAddressDao addresses = mock(CustomerAddressDao.class);
    private final CustomerArchiveService service = mock(CustomerArchiveService.class);
    private final ProductSkuService sku = mock(ProductSkuService.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    private final PlatformTransactionManager tx = mock(PlatformTransactionManager.class);
    private final TransactionStatus transaction = mock(TransactionStatus.class);
    private final List<String> grants = new ArrayList<>();
    private ArchiveSyncService receiver;

    @BeforeEach
    void bind() {
        var user = mock(RequestUser.class);
        when(user.getUserId()).thenReturn(10L);
        RequestUtil.setRequestUser(user);
        UserPermission rights = new UserPermission();
        rights.setPermissionList(List.of("customer:archive:query", "product:item:query", "product:price:query"));
        RequestUtil.setPermissionSource(() -> rights);
        RequestUtil.setOpenAccount(10L);
        RequestUtil.setOpenRouteVerifier(grants::add);
        when(sync.currentDatabase()).thenReturn("di_plus_coop_qa");
        when(sync.findReceipt("event")).thenReturn(TIME);
        when(tx.getTransaction(any())).thenReturn(transaction);
        var ids = mock(SnowflakeIdGenerator.class);
        when(ids.nextLongId()).thenReturn(11L, 12L, 13L);
        var factory = new ProxyFactory(new ArchiveSyncService(sync, customers, addresses, service, sku,
                mock(MaterialSyncService.class), fields, ids, VALIDATORS.getValidator(), new ObjectMapper(), resolver));
        factory.addAdvice(new TransactionInterceptor(tx, new AnnotationTransactionAttributeSource()));
        receiver = (ArchiveSyncService) factory.getProxy();
    }

    @AfterEach
    void clear() {
        RequestUtil.remove();
    }

    @AfterAll
    static void close() {
        VALIDATORS.close();
    }

    private ArchiveSyncAddDTO request(String... changes) throws Exception {
        return new ObjectMapper().readValue("""
                {"eventKey":"event","mode":"INCREMENTAL","changes":[%s],"actions":[]}
                """.formatted(String.join(",", changes)), ArchiveSyncAddDTO.class);
    }

    private CustomerArchiveEntity customer(String code) {
        var entity = new CustomerArchiveEntity();
        entity.setName("示例");
        entity.setCode(code);
        entity.setId(90L);
        entity.setStatus(1);
        entity.setVersion(2);
        return entity;
    }

    private CustomerAddressEntity address(long id, String address, int order, boolean preferred) {
        var entity = new CustomerAddressEntity();
        entity.setCustomerId(90L);
        entity.setAddress(address);
        entity.setPreferred(preferred);
        entity.setId(id);
        entity.setSortOrder(order);
        return entity;
    }

    @Test
    void preservesCodeAndCreatesTwoAddressLinksInOneTransaction() throws Exception {
        String code = "0".repeat(254) + "1";
        var input = request(INSERT.replace("001", code), """
                {"kind":"customer_address","sourceKey":"5","operation":"INSERT",
                 "after":{"customer_id":"38","address":"一号","preferred":"0"}}
                """, """
                {"kind":"customer_address","sourceKey":"6","operation":"INSERT",
                 "after":{"customer_id":"38","address":"二号","preferred":"1"}}
                """);
        when(service.create(any())).thenReturn(90L);
        when(customers.selectForUpdate(90L)).thenReturn(customer(code));
        when(addresses.selectList(any())).thenReturn(List.of(address(50, "一号", 1, false), address(51, "二号", 2, true)));
        assertEquals("APPLIED", receiver.apply(input).getStatus());
        verify(service).create(argThat(dto -> code.equals(dto.getCode()) && dto.getAddresses().size() == 2));
        verify(sync).insertLink(11L, "customer_archive", "38", "90");
        verify(sync).insertLink(12L, "customer_address", "5", "50");
        verify(sync).insertLink(13L, "customer_address", "6", "51");
        verify(fields).requireEdit("customerCreate", "shippingPreferred");
        assertEquals(List.of("POST /openapi/customer"), grants);
        verify(tx).commit(transaction);
    }

    @ParameterizedTest
    @ValueSource(strings = {" 001", "001 ", "LONG"})
    void rejectsCodeLoss(String value) throws Exception {
        var input = request(INSERT.replace("001", "LONG".equals(value) ? "0".repeat(256) : value));
        assertThrows(BusinessException.class, () -> receiver.apply(input));
        verifyNoInteractions(service);
        verify(tx).rollback(transaction);
    }

    @Test
    void rollsBackEarlierCreateAndReceiptWhenNextObjectHasNoLink() throws Exception {
        var input = request(INSERT, """
                {"kind":"customer_archive","sourceKey":"39","operation":"UPDATE","before":{"name":"旧"},"after":{"name":"新"}}
                """);
        when(service.create(any())).thenReturn(90L);
        when(customers.selectForUpdate(90L)).thenReturn(customer("001"));
        var failure = assertThrows(BusinessException.class, () -> receiver.apply(input));
        var result = (ArchiveSyncVO) failure.getData();
        assertEquals("REJECTED", result.getStatus());
        assertEquals("39", result.getObjectKey());
        assertTrue(result.getReason().contains("缺少客户"));
        verify(sync).insertReceipt("event");
        verify(sync).insertLink(11L, "customer_archive", "38", "90");
        verify(tx).rollback(transaction);
        verify(tx, never()).commit(any());
    }

    @Test
    void replaysWithoutRepeatingCreateAndQueriesCommittedReceipt() throws Exception {
        doThrow(new DuplicateKeyException("重复事件")).when(sync).insertReceipt("event");
        assertEquals("ALREADY_APPLIED", receiver.apply(request(INSERT)).getStatus());
        assertEquals(TIME, receiver.receipt("event").getAppliedAt());
        assertEquals("NOT_FOUND", receiver.receipt("unknown").getStatus());
        verifyNoInteractions(service, customers, addresses);
    }

    @Test
    void doesNotMistakeMissingReceiptOrBusinessCollisionForSuccess() throws Exception {
        var input = request(INSERT);
        when(service.create(any())).thenThrow(new DuplicateKeyException("客户重复"));
        assertThrows(BusinessException.class, () -> receiver.apply(input));
        doThrow(new DuplicateKeyException("事件冲突")).when(sync).insertReceipt("event");
        when(sync.findReceipt("event")).thenReturn(null);
        assertThrows(DuplicateKeyException.class, () -> receiver.apply(input));
        verify(tx, times(2)).rollback(transaction);
    }

    @Test
    void checksAccountAndDatabaseBeforeReceiptAccess() throws Exception {
        var input = request(INSERT);
        when(sync.currentDatabase()).thenReturn("di_plus");
        assertThrows(BusinessException.class, () -> receiver.apply(input));
        verify(sync, never()).insertReceipt(any());
        assertThrows(BusinessException.class, () -> receiver.receipt("event"));
        when(sync.currentDatabase()).thenReturn("di_plus_coop_qa");
        RequestUtil.setOpenAccount(11L);
        assertThrows(BusinessException.class, () -> receiver.receipt("event"));
        RequestUtil.remove();
        assertThrows(BusinessException.class, () -> receiver.receipt("event"));
        verify(sync, never()).findReceipt(any());
    }

    @Test
    void refusesUnknownColumnsNumbersAndMissingReferences() throws Exception {
        for (String column : List.of("\"id\":\"1\"", "\"credit_limit\":123.45", "\"salesman_user_id\":\"9\"")) {
            var input = request(INSERT.replace("\"code\"", column + ",\"code\""));
            assertThrows(BusinessException.class, () -> receiver.apply(input));
        }
        verifyNoInteractions(service);
    }

    @Test
    void refusesFieldOrDownstreamRouteDenial() throws Exception {
        var input = request(INSERT);
        RequestUtil.setOpenRouteVerifier(route -> { throw new BusinessException("受限"); });
        assertThrows(BusinessException.class, () -> receiver.apply(input));
        RequestUtil.setOpenRouteVerifier(grants::add);
        doThrow(new BusinessException("受限")).when(fields).requireEdit("customer", "code");
        assertThrows(BusinessException.class, () -> receiver.apply(input));
        verifyNoInteractions(service);
    }

    @Test
    void updatesChangedColumnsAndUsesLocalParentId() throws Exception {
        var input = request("""
                {"kind":"customer_archive","sourceKey":"38","operation":"UPDATE",
                 "before":{"credit_limit":"1.00","parent_company_id":null,"address":"旧址"},
                 "after":{"credit_limit":"1234567890.01","parent_company_id":"40","address":null}}
                """);
        when(sync.findLocalKey("customer_archive", "38")).thenReturn("90");
        when(sync.findLocalKey("customer_archive", "40")).thenReturn("91");
        var before = customer("001");
        before.setCreditLimit(BigDecimal.ONE);
        before.setAddress("旧址");
        var after = customer("001");
        after.setCreditLimit(new BigDecimal("1234567890.01"));
        after.setParentCompanyId(91L);
        when(customers.selectForUpdate(90L)).thenReturn(before, after);
        receiver.apply(input);
        verify(service).update(argThat((CustomerArchiveUpdateDTO dto) -> dto.getVersion() == 2 && dto.getParentCompanyId() == 91L
                && dto.getCreditLimit().equals(after.getCreditLimit()) && dto.getAddress() == null));
        assertEquals(List.of("PUT /openapi/customer"), grants);
    }

    @Test
    void rejectsConcurrentChangesBeforeWriting() throws Exception {
        var input = request("""
                {"kind":"customer_archive","sourceKey":"38","operation":"UPDATE",
                 "before":{"name":"旧"},"after":{"name":"新"}}
                """);
        when(sync.findLocalKey("customer_archive", "38")).thenReturn("90");
        when(customers.selectForUpdate(90L)).thenReturn(customer("001"));
        assertThrows(BusinessException.class, () -> receiver.apply(input));
        verifyNoInteractions(service);
    }

    @Test
    void deletesOnlyMatchedSourceAndPreservesLink() throws Exception {
        var input = request("""
                {"kind":"customer_archive","sourceKey":"38","operation":"DELETE",
                 "before":{"code":"001","name":"示例","status":"1"}}
                """);
        assertThrows(BusinessException.class, () -> receiver.apply(input));
        verifyNoInteractions(service);
        when(sync.findLocalKey("customer_archive", "38")).thenReturn("90");
        when(customers.selectForUpdate(90L)).thenReturn(customer("001"));
        assertEquals("APPLIED", receiver.apply(input).getStatus());
        verify(service).deleteSourceCustomer("38", 90L, 2);
        verify(sync, never()).insertLink(any(), any(), any(), any());
    }

    @Test
    void mapsSeriesBySourceKeyAndVerifiesReadonlyHistory() throws Exception {
        var input = request(INSERT.replace("\"code\"", """
                "main_categories":"[\\"85\\",\\"84\\"]","factory_certification_require":"[\\"C01\\"]",
                "historical_name":"示例","code"
                """));
        var first = new com.diluxue.diplus.base.module.support.dict.domain.entity.DictDataEntity();
        first.setId(84L);
        first.setDataValue("第一类");
        var second = new com.diluxue.diplus.base.module.support.dict.domain.entity.DictDataEntity();
        second.setId(87L);
        second.setDataValue("第二类");
        when(addresses.categoryLabels("product_series")).thenReturn(List.of(first, second));
        var certification = new com.diluxue.diplus.base.module.support.dict.domain.entity.DictDataEntity();
        certification.setDataLabel("C01");
        certification.setDataValue("cert1");
        when(addresses.categoryLabels("partner_factory_cert_require")).thenReturn(List.of(certification));
        when(addresses.lockCategories("partner_factory_cert_require", List.of("cert1"))).thenReturn(List.of("cert1"));
        when(sync.findLocalKey("product_series", "85")).thenReturn("87");
        when(sync.findLocalKey("product_series", "84")).thenReturn("84");
        when(fields.canView("customer", "historicalName")).thenReturn(true);
        var saved = customer("001");
        saved.setHistoricalName("示例");
        saved.setMainCategories(List.of("第二类", "第一类"));
        saved.setFactoryCertificationRequire(List.of("cert1"));
        when(service.create(any())).thenReturn(90L);
        when(customers.selectForUpdate(90L)).thenReturn(saved);
        receiver.apply(input);
        verify(service).create(argThat(dto -> dto.getMainCategories().equals(saved.getMainCategories())
                && dto.getFactoryCertificationRequire().equals(saved.getFactoryCertificationRequire())));
        saved.setHistoricalName("不同名称");
        assertThrows(BusinessException.class, () -> receiver.apply(input));
        verify(tx).rollback(transaction);
    }

    @Test
    void updatesOnlyMappedBrandsKeepingLocalPositionsAndRestoringOriginalKeys() throws Exception {
        var input = request("""
                {"kind":"customer_archive","sourceKey":"38","operation":"UPDATE",
                 "before":{"brand_ids":"[\\"1\\",\\"2\\"]"},"after":{"brand_ids":"[\\"2\\",\\"3\\",\\"4\\"]"}}
                """);
        when(sync.findLocalKey("customer_archive", "38")).thenReturn("90");
        when(customers.selectForUpdate(90L)).thenReturn(customer("001"));
        for (int i = 1; i <= 4; i++) {
            when(sync.findLocalKey("product_brand", String.valueOf(i))).thenReturn("10" + i);
            if (i < 4) {
                when(sync.findLocalKey("customer_brand", "38:" + i)).thenReturn("20" + i);
                when(sync.findSourceKey("customer_brand", "20" + i)).thenReturn("38:" + i);
            }
        }
        when(service.querySourceBrands(90L)).thenReturn(
                List.of(brand(1, 0), brand(9, 0), brand(2, 0), brand(3, 1)),
                List.of(brand(2, 0), brand(9, 0), brand(3, 0), brand(4, 0), brand(1, 1)));
        receiver.apply(input);
        verify(service).update(argThat((CustomerArchiveUpdateDTO dto) ->
                dto.getBrandIds().equals(List.of(102L, 109L, 103L, 104L))));
        verify(sync).insertLink(11L, "customer_brand", "38:4", "204");
        verify(sync, times(1)).insertLink(any(), any(), any(), any());
        verify(fields).requireEdit("customer", "brandIds");
    }

    private CustomerBrandEntity brand(int index, int deleted) {
        var row = new CustomerBrandEntity();
        row.setId(200L + index);
        row.setBrandId(100L + index);
        row.setDeleted(deleted);
        return row;
    }

    /** 原价格服务也会复核这些查看权，接收端必须先获授权再解析来源对照。 */
    private ResolvedDataScope permitPriceSource(ResolvedDataScope.ProductStage stage) {
        var scope = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 10L, List.of()).withProductStage(stage);
        when(resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM)).thenReturn(scope);
        when(fields.canView(eq("productItem"), anyString())).thenReturn(true);
        when(fields.canView(eq("productPrice"), anyString())).thenReturn(true);
        return scope;
    }

    /** 款号及规格映射均按真实主档约束，上游对照先锁，后续业务服务仍按原次序锁业务行。 */
    @Test
    void mappedProductAndSkuKeysCheckPairOwnershipAndStageBeforePriceChanges() throws Exception {
        var config = new MybatisConfiguration();
        for (String path : List.of("mapper/system/design/PageRecordDao.xml", "mapper/business/product/item/ProductItemDao.xml",
                "mapper/business/archivesync/ArchiveSyncDao.xml")) {
            try (var input = Resources.getResourceAsStream(path)) {
                new XMLMapperBuilder(input, config, path, config.getSqlFragments()).parse();
            }
        }
        for (String method : List.of("findProductKey", "findSkuKey")) {
            var statement = config.getMappedStatement(ArchiveSyncDao.class.getName() + "." + method, false);
            for (var stage : ResolvedDataScope.ProductStage.values()) {
                var scope = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 10L, List.of()).withProductStage(stage);
                String sql = statement.getBoundSql(Map.of("sourceKey", "20", "itemId", 42L, "scope", scope))
                        .getSql().replaceAll("\\s+", " ");
                assertTrue(sql.contains("source_scope = '171'") && sql.contains("local_scope = 'di_plus'"), sql);
                assertTrue(sql.contains("p.deleted = 0") && sql.contains("p.owner_set_id IS NULL"), sql);
                assertTrue(sql.contains("p.create_by = ?") && sql.contains("FOR UPDATE OF l"), sql);
                if ("findSkuKey".equals(method)) {
                    assertTrue(sql.contains("s.item_id = ?") && sql.contains("p.id = s.item_id") && sql.contains("s.deleted = 0"), sql);
                }
                String condition = switch (stage) {
                    case FORMAL -> "p.design_flag = 0";
                    case DESIGN -> "p.design_flag = 1";
                    case BOTH -> "p.design_flag IN (0, 1)";
                    default -> "AND 1 = 0";
                };
                assertTrue(sql.contains(condition), sql);
            }
        }
    }

    /** 无权查看的款号和跨款规格不得通过不同的返回值透露真实映射是否存在。 */
    @Test
    void hiddenItemAndForeignSkuBothRejectBeforePriceService() throws Exception {
        var input = request("""
                {"kind":"product_sku","sourceKey":"7","operation":"UPDATE",
                 "before":{"item_id":"20","out_price":"80"},"after":{"item_id":"20","out_price":"90"}}
                """);
        var scope = permitPriceSource(ResolvedDataScope.ProductStage.DESIGN);
        when(sync.findProductKey("20", scope)).thenReturn(null);
        var hidden = assertThrows(BusinessException.class, () -> receiver.apply(input));
        verify(sync).findProductKey("20", scope);
        verify(sync, never()).findSkuKey(any(), any(), any());
        when(sync.findProductKey("20", scope)).thenReturn(42L);
        when(sync.findSkuKey("7", 42L, scope)).thenReturn(null);
        var foreign = assertThrows(BusinessException.class, () -> receiver.apply(input));
        verify(sync).findSkuKey("7", 42L, scope);
        assertEquals(((ArchiveSyncVO) hidden.getData()).getReason(), ((ArchiveSyncVO) foreign.getData()).getReason());
        verify(sync, never()).findLocalKey(any(), any());
        verifyNoInteractions(sku);
        verify(tx, times(2)).rollback(transaction);
    }

    @Test
    void resolvesItemAndSkuWithoutPassingSourceKeysAsPrices() throws Exception {
        var input = request("""
                {"kind":"product_sku","sourceKey":"7","operation":"UPDATE",
                 "before":{"item_id":"20","tag_price":"80.00","cost_price":"25.456"},
                 "after":{"item_id":"20","tag_price":"90.00","cost_price":null}}
                """);
        var scope = permitPriceSource(ResolvedDataScope.ProductStage.FORMAL);
        when(sync.findProductKey("20", scope)).thenReturn(42L);
        when(sync.findSkuKey("7", 42L, scope)).thenReturn(78L);
        receiver.apply(input);
        verify(sku).applySourcePrice(eq(42L), eq(78L), eq(Map.of("tag_price", "80.00", "cost_price", "25.456")),
                argThat(values -> values.size() == 2 && values.containsKey("cost_price")
                        && values.get("cost_price") == null && "90.00".equals(values.get("tag_price"))));
        // 首次定价不能被额外的修改权限拦截，由价格服务按原状态选择操作授权。
        assertTrue(grants.isEmpty());
        verifyNoInteractions(service);
    }

    @Test
    void rejectsChangedItemMissingLinkAndUnmappedPriceColumns() throws Exception {
        permitPriceSource(ResolvedDataScope.ProductStage.BOTH);
        String row = """
                {"kind":"product_sku","sourceKey":"7","operation":"UPDATE",
                 "before":{"item_id":"20","out_price":"80"},"after":{"item_id":"20","out_price":"90"}}
                """;
        for (String invalid : List.of(row, row.replaceFirst("20", "21"), row.replace("out_price", "version"))) {
            var input = request(invalid);
            assertThrows(BusinessException.class, () -> receiver.apply(input));
        }
        verifyNoInteractions(sku);
        verify(tx, times(3)).rollback(transaction);
    }

    @Test
    void rejectsCustomerWriteWithOnlyProductQuery() throws Exception {
        UserPermission rights = new UserPermission();
        rights.setPermissionList(List.of("product:price:query"));
        RequestUtil.setPermissionSource(() -> rights);
        var input = request(INSERT);
        assertThrows(BusinessException.class, () -> receiver.apply(input));
        verifyNoInteractions(service);
    }

    @Test
    void preservesLocalAddressOrderOnUpdateAndRemoval() throws Exception {
        var input = request("""
                {"kind":"customer_address","sourceKey":"6","operation":"UPDATE",
                 "before":{"customer_id":"38","address":"二号","preferred":"0"},
                 "after":{"customer_id":"38","address":"新址","preferred":"1"}}
                """, """
                {"kind":"customer_address","sourceKey":"5","operation":"DELETE",
                 "before":{"customer_id":"38","address":"一号","preferred":"1"}}
                """);
        when(fields.canView(eq("customer"), anyString())).thenReturn(true);
        when(sync.findLocalKey("customer_archive", "38")).thenReturn("90");
        when(sync.findLocalKey("customer_address", "5")).thenReturn("50");
        when(sync.findLocalKey("customer_address", "6")).thenReturn("51");
        when(customers.selectForUpdate(90L)).thenReturn(customer("001"));
        when(addresses.selectList(any())).thenReturn(
                List.of(address(50, "一号", 1, true), address(52, "本地", 2, false), address(51, "二号", 3, false)),
                List.of(address(52, "本地", 1, false), address(51, "新址", 2, true)));
        receiver.apply(input);
        verify(service).update(argThat((CustomerArchiveUpdateDTO dto) -> dto.getAddresses().size() == 2
                && dto.getAddresses().getFirst().getId() == 52L && dto.getAddresses().getLast().getId() == 51L
                && "新址".equals(dto.getAddresses().getLast().getShippingAddress())));
        verify(sync, never()).insertLink(any(), any(), any(), any());
    }

    @Test
    void bindsSourceReviewerAndKeepsOriginalTime() throws Exception {
        var input = request("""
                {"kind":"customer_archive","sourceKey":"38","operation":"UPDATE",
                 "before":{"check_state":"0","check_time":null,"check_by":null},
                 "after":{"check_state":"1","check_time":"2026-12-29 09:10:00","check_by":"14"}}
                """);
        when(fields.canView(eq("customer"), anyString())).thenReturn(true);
        when(sync.findLocalKey("customer_archive", "38")).thenReturn("90");
        when(sync.findLocalKey("user", "14")).thenReturn("555");
        var before = customer("001");
        before.setCheckState(0);
        var after = customer("001");
        after.setCheckState(1);
        after.setCheckBy(555L);
        after.setCheckTime(TIME);
        when(customers.selectForUpdate(90L)).thenReturn(before, before, after);
        receiver.apply(input);
        verify(service).applySourceApproval(argThat(action -> action.getApproved()), eq(false), eq(555L), eq(TIME), isNull());
        verify(service, never()).update(any(CustomerArchiveUpdateDTO.class));
    }
}
