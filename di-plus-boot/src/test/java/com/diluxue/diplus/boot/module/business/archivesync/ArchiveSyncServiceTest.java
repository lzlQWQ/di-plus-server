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
import com.diluxue.diplus.boot.module.business.archivesync.service.ProductSyncService;
import com.diluxue.diplus.boot.module.business.customer.dao.CustomerAddressDao;
import com.diluxue.diplus.boot.module.business.customer.dao.CustomerArchiveDao;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.CustomerArchiveUpdateDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerAddressEntity;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerBrandEntity;
import com.diluxue.diplus.boot.module.business.customer.service.CustomerArchiveService;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductSkuService;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemService;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductBarcodeUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemBrandEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemCustomerEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductSkuEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemColorEntity;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.entity.ProductPatternEntity;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.vo.ProductCraftBankVO;
import com.diluxue.diplus.boot.module.business.product.pattern.service.ProductPatternService;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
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
    private final ProductItemService items = mock(ProductItemService.class);
    private final ProductItemDao products = mock(ProductItemDao.class);
    private final ProductPatternService bank = mock(ProductPatternService.class);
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
        bindReceiver(tx);
    }

    private void bindReceiver(PlatformTransactionManager manager) {
        var ids = mock(SnowflakeIdGenerator.class);
        when(ids.nextLongId()).thenReturn(11L, 12L, 13L);
        var factory = new ProxyFactory(new ArchiveSyncService(sync, customers, addresses, service, sku,
                mock(MaterialSyncService.class), new ProductSyncService(sync, items, products, sku, bank, resolver, ids, fields,
                VALIDATORS.getValidator(), null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null),
                fields, ids, VALIDATORS.getValidator(), new ObjectMapper(), resolver));
        factory.addAdvice(new TransactionInterceptor(manager, new AnnotationTransactionAttributeSource()));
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

    /** 真实发送端报文和 Spring 事务；用内存表代替业务持久层，观察第二条失败时首条、对照和回执一起撤回。 */
    @Test
    @org.junit.jupiter.api.condition.EnabledIfSystemProperty(named = "skuReviews", matches = ".+")
    void receivesExportedSkuReviewsAtomically() throws Exception {
        var samples = new ObjectMapper().readTree(new java.io.File(System.getProperty("skuReviews")));
        var source = new DriverManagerDataSource("jdbc:h2:mem:" + java.util.UUID.randomUUID() + ";MODE=MySQL");
        try (var keepAlive = source.getConnection()) {
            var db = new JdbcTemplate(source);
            bindReceiver(new DataSourceTransactionManager(source));
            db.execute("create table receipt(event_key varchar primary key, applied timestamp default current_timestamp)");
            db.execute("create table pairing(source_id varchar primary key, target_id varchar unique)");
            db.execute("create table variant(id bigint primary key, barcode varchar(150) unique)");
            doAnswer(c -> db.update("insert into receipt(event_key) values(?)", c.getArgument(0, String.class)))
                    .when(sync).insertReceipt(anyString());
            doAnswer(c -> db.queryForObject("select applied from receipt where event_key=?", LocalDateTime.class,
                    c.getArgument(0, String.class))).when(sync).findReceipt(anyString());
            doAnswer(c -> db.update("insert into pairing values(?,?)", c.getArgument(2, String.class), c.getArgument(3, String.class)))
                    .when(sync).insertLink(anyLong(), eq("product_sku"), anyString(), anyString());
            rights("product:item:query","product:barcode:query","product:barcode:add","product:barcode:approve",
                    "product:price:query");
            when(sync.findLocalKey("product_item", "7")).thenReturn("91");
            when(sync.findLocalKey("product_item_color", "21")).thenReturn("101");
            when(sync.findLocalKey("product_item_size", "22")).thenReturn("102");
            when(sync.findLocalKey("product_item_size", "23")).thenReturn("103");
            when(sync.findLocalKey("user", "31")).thenReturn("501");
            var item = new ProductItemEntity();
            item.setId(91L);
            item.setVersion(8);
            when(products.lockItems(eq(List.of(91L)), any())).thenReturn(List.of(item));
            when(sku.createBarcode(any())).thenAnswer(c -> {
                com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductBarcodeAddDTO input = c.getArgument(0);
                long id = input.getItemSizeId() + 100;
                db.update("insert into variant values(?,?)", id, input.getBarcode());
                return Long.toString(id);
            });
            when(products.lockSkus(eq(List.of(91L)), any())).thenAnswer(c -> db.query("select * from variant", (rs, i) -> {
                var row = new ProductSkuEntity();
                row.setId(rs.getLong("id"));
                row.setItemId(91L);
                row.setItemColorId(101L);
                row.setItemSizeId(row.getId() - 100);
                row.setBarcode(rs.getString("barcode"));
                row.setPriceApprovedFlag(false);
                row.setBarcodeApprovedFlag(false);
                return row;
            }));
            var invalid = request(samples.get(0).get(0).toString(), samples.get(0).get(1).toString());
            invalid.setEventKey("missing-review");
            var error = assertThrows(BusinessException.class, () -> receiver.apply(invalid));
            assertTrue(error.getMessage().contains("缺少关联"), error.getMessage());
            verify(sku, times(2)).createBarcode(any());
            verify(sync, times(2)).insertLink(anyLong(), anyString(), anyString(), anyString());
            for (String table : List.of("receipt", "pairing", "variant")) {
                assertEquals(0, db.queryForObject("select count(*) from " + table, Integer.class));
            }
            var valid = request(samples.get(1).get(0).toString(), samples.get(1).get(1).toString());
            assertEquals("APPLIED", receiver.apply(valid).getStatus());
            assertEquals("ALREADY_APPLIED", receiver.apply(valid).getStatus());
            verify(sku).reviewSourceBarcode(argThat(r -> r.getId() == 203L), eq(501L),
                    eq(LocalDateTime.of(2026,12,30,12,0)));
            assertEquals(List.of("0".repeat(149)+"1", "0".repeat(66)+"2"), db.queryForList(
                    "select barcode from pairing join variant on target_id=id order by source_id", String.class));
            assertEquals(1, db.queryForObject("select count(*) from receipt", Integer.class));
        }
    }

    private ArchiveSyncAddDTO request(String... changes) throws Exception {
        return new ObjectMapper().readValue("""
                {"eventKey":"event","mode":"INCREMENTAL","changes":[%s],"actions":[]}
                """.formatted(String.join(",", changes)), ArchiveSyncAddDTO.class);
    }

    private void rights(String... permissions) {
        UserPermission granted = new UserPermission();
        granted.setPermissionList(List.of(permissions));
        RequestUtil.setPermissionSource(() -> granted);
    }

    @Test
    void approvedBankRequiresVerifiedDraftBeforeReplay() throws Exception {
        var input = request("""
                {"kind":"product_pattern","sourceKey":"89","operation":"INSERT",
                "after":{"name":"锁边","category":"8","approved":"1"}}
                """);
        rights("product:craftBank:query", "product:craftBank:approve");
        assertThrows(BusinessException.class, () -> receiver.apply(input));
        verifyNoInteractions(bank);
        when(sync.findLocalKey("product_pattern", "89")).thenReturn("222");
        assertThrows(BusinessException.class, () -> receiver.apply(input));
        when(sync.findLocalKey("product_pattern_category", "8")).thenReturn("车缝");
        var draft = new ProductCraftBankVO();
        draft.setName("锁边");
        draft.setCategory("车缝");
        draft.setApproved(false);
        draft.setVersion(4);
        when(bank.detailCraftBank(222L)).thenReturn(draft);
        assertThrows(BusinessException.class, () -> receiver.apply(input));
        verify(tx, times(3)).rollback(transaction);
        verify(bank, never()).approveCraftBank(any());
        draft.setActions(List.of(mock(ProductPatternEntity.Line.class)));
        rights("product:craftBank:query");
        assertThrows(BusinessException.class, () -> receiver.apply(input));
        verify(tx, times(4)).rollback(transaction);
        verify(bank, never()).approveCraftBank(any());
        rights("product:craftBank:query", "product:craftBank:approve");
        receiver.apply(input);
        doThrow(new DuplicateKeyException("event")).when(sync).insertReceipt("event");
        receiver.apply(input);
        verify(bank, times(1)).approveCraftBank(argThat(action -> action.id() == 222L && action.version() == 4));
        verify(bank, never()).createCraftBank(any());
    }

    @Test
    void mappedSnapshotChecksOwnerAndBusinessValuesWithoutRewritingOrRelaxingInsert() throws Exception {
        var input = request("""
                {"kind":"product_item","sourceKey":"7","operation":"INSERT",
                 "after":{"code":"07","name":"青衣","approved_flag":"1"}}
                """, """
                {"kind":"product_item_color","sourceKey":"20","operation":"INSERT",
                 "after":{"item_id":"7","code":"02","name":"青"}}
                """);
        rights("product:item:query");
        when(sync.findLocalKey("product_item", "7")).thenReturn("91");
        when(sync.findLocalKey("product_item_color", "20")).thenReturn("35");
        var item = new ProductItemEntity();
        item.setId(91L);
        item.setCode("07");
        item.setName("青衣");
        item.setApprovedFlag(true);
        when(products.lockItems(eq(List.of(91L)), any())).thenReturn(List.of(item));
        var color = new ProductItemColorEntity();
        color.setId(35L);
        color.setCode("02");
        color.setName("青");
        when(products.readColors(eq(91L), eq(false), any())).thenReturn(List.of(color));
        assertThrows(BusinessException.class, () -> receiver.apply(input));
        input.setMode("SNAPSHOT");
        receiver.apply(input);
        item.setName("其他");
        assertThrows(BusinessException.class, () -> receiver.apply(input));
        item.setName("青衣");
        color.setId(99L);
        assertThrows(BusinessException.class, () -> receiver.apply(input));
        verify(tx).commit(transaction);
        verify(tx, times(3)).rollback(transaction);
        verifyNoInteractions(items);
        verify(sync, never()).insertLink(anyLong(), anyString(), anyString(), anyString());
    }

    @Test
    void itemCreatesLinkAndRejectsLaterConflict() throws Exception {
        var input = request("""
                {"kind":"product_item","sourceKey":"7","operation":"INSERT",
                "after":{"code":" 001 ","name":"云纹","category_id":"36","tag_price":"0.0000"}}
                """);
        rights("product:item:query", "product:item:add", "product:item:update");
        assertThrows(BusinessException.class, () -> receiver.apply(input));
        verifyNoInteractions(items);
        when(sync.findLocalKey("product_category", "36")).thenReturn("88");
        when(items.createFromArchive(any())).thenReturn("101");
        var item = new ProductItemEntity();
        item.setId(101L);
        item.setCode(" 001 ");
        item.setCategoryId(88L);
        item.setName("云纹");
        item.setVersion(0);
        item.setTagPrice(BigDecimal.ZERO);
        when(products.lockItems(eq(List.of(101L)), any())).thenReturn(List.of(item));
        receiver.apply(input);
        verify(sync).insertLink(anyLong(), eq("product_item"), eq("7"), eq("101"));
        verify(items).createFromArchive(argThat(dto -> " 001 ".equals(dto.getCode()) && dto.getCategoryId() == 88L));
        when(sync.findLocalKey("product_item", "7")).thenReturn("101");
        var edit = request("""
                {"kind":"product_item","sourceKey":"7","operation":"UPDATE",
                "before":{"name":"云纹"},"after":{"name":"云纹上衣"}}
                """);
        doAnswer(call -> {
            item.setName("云纹上衣");
            return null;
        }).when(items).updateFromArchive(any(ProductItemUpdateDTO.class));
        receiver.apply(edit);
        assertThrows(BusinessException.class, () -> receiver.apply(edit));
        verify(items).updateFromArchive(argThat(dto -> "云纹上衣".equals(dto.getName()) && dto.getVersion() == 0));
        verify(tx, times(2)).rollback(transaction);
    }

    @Test
    void checksCustomerOriginalBeforeApplyingMultipleFactories() throws Exception {
        var input = request("""
                {"kind":"product_item","sourceKey":"7","operation":"UPDATE",
                 "before":{"factory_id":null,"factory_item_code":null,"customer_id":"8","customer_item":"C1","customer_item_name":null},
                 "after":{"factory_id":"1,2","factory_item_code":"F","customer_id":"8","customer_item":"C2","customer_item_name":null}}
                """);
        rights("product:item:query", "product:item:update");
        when(sync.findLocalKey("product_item", "7")).thenReturn("101");
        when(sync.findLocalKey("customer_archive", "8")).thenReturn("18");
        when(sync.findLocalKey("partner_archive", "1")).thenReturn("31");
        when(sync.findLocalKey("partner_archive", "2")).thenReturn("32");
        var item = new ProductItemEntity();
        item.setId(101L);
        item.setVersion(0);
        when(products.lockItems(eq(List.of(101L)), any())).thenReturn(List.of(item));
        var main = new ProductItemCustomerEntity();
        main.setCustomerId(18L);
        main.setPrimaryFlag(true);
        main.setCustomerItemCode("LOCAL");
        when(products.readCustomers(eq(101L), eq(false), any())).thenReturn(List.of(main));
        assertThrows(BusinessException.class, () -> receiver.apply(input));
        verifyNoInteractions(items);
        main.setCustomerItemCode("C1");
        receiver.apply(input);
        verify(items).updateFromArchive(argThat(dto -> dto.getFactories().size() == 2
                && dto.getFactories().get(0).getFactoryId() == 31L && dto.getFactories().get(1).getFactoryId() == 32L
                && "C2".equals(dto.getCustomers().get(0).getCustomerItemCode())));
    }

    @Test
    void createsSkuByResolvedVariantAndPricesWithinOneReceipt() throws Exception {
        var input = request("""
                {"kind":"product_sku","sourceKey":"72","operation":"INSERT","after":{
                  "item_id":"7","item_color_id":"21","item_size_id":"22","barcode":"0000123",
                  "disabled_flag":"1","tag_price":"29.9900","cost_price":"0.0000"}}
                """);
        rights("product:item:query","product:barcode:query","product:barcode:add","product:price:query");
        when(sync.findLocalKey("product_item", "7")).thenReturn("91");
        when(sync.findLocalKey("product_item_color", "21")).thenReturn("101");
        var item = new ProductItemEntity();
        item.setId(91L);
        item.setVersion(8);
        when(products.lockItems(eq(List.of(91L)), any())).thenReturn(List.of(item));
        assertThrows(BusinessException.class, () -> receiver.apply(input));
        verifyNoInteractions(sku);
        when(sync.findLocalKey("product_item_size", "22")).thenReturn("102");
        when(sku.createBarcode(any())).thenReturn("201");
        var created = new ProductSkuEntity();
        created.setId(201L);
        created.setItemId(91L);
        created.setItemColorId(101L);
        created.setItemSizeId(102L);
        created.setBarcode("0000123");
        created.setDisabledFlag(true);
        when(products.lockSkus(eq(List.of(91L)), any())).thenReturn(List.of(created));
        receiver.apply(input);
        verify(sku).createBarcode(argThat(dto -> dto.getItemId() == 91L && dto.getItemVersion() == 8
                && dto.getItemColorId() == 101L && dto.getItemSizeId() == 102L));
        verify(sync).insertLink(anyLong(), eq("product_sku"), eq("72"), eq("201"));
        verify(sku).applySourcePrice(eq(91L), eq(201L), argThat(v -> v.size() == 2 && v.values().stream().allMatch(java.util.Objects::isNull)),
                eq(Map.of("tag_price", "29.9900", "cost_price", "0.0000")));
        verify(tx).rollback(transaction);
        verify(tx).commit(transaction);
    }

    @Test
    void changesBrandCodeOnlyOnCurrentPairedSkusBeforeLaterInsert() throws Exception {
        var input = request("""
                {"kind":"product_item_brand","sourceKey":"31","operation":"UPDATE",
                 "before":{"item_id":"7","brand_item_code":"A"},"after":{"item_id":"7","brand_item_code":"B"}}
                """);
        rights("product:item:query", "product:barcode:query", "product:barcode:update", "product:barcode:add");
        when(fields.canView("productItem", "brands")).thenReturn(true);
        when(fields.canView("productItem", "splitBrandFlag")).thenReturn(true);
        when(fields.canView("productBarcode", "itemBrandId")).thenReturn(true);
        when(fields.canView("productBarcode", "brandItemCode")).thenReturn(true);
        when(sync.findLocalKey("product_item", "7")).thenReturn("91");
        when(sync.findLocalKey("product_item_brand", "31")).thenReturn("131");
        when(sync.findSourceKey("product_sku", "201")).thenReturn("71");
        when(sync.findSourceKey("product_sku", "202")).thenReturn("72");
        var item = new ProductItemEntity();
        item.setId(91L);
        item.setVersion(1);
        item.setSplitBrandFlag(true);
        when(products.lockItems(eq(List.of(91L)), any())).thenReturn(List.of(item));
        var brand = new ProductItemBrandEntity();
        brand.setId(131L);
        brand.setPrimaryFlag(true);
        when(products.readBrands(eq(91L), eq(false), any())).thenReturn(List.of(brand));
        var current = new ArrayList<ProductSkuEntity>();
        when(products.lockSkus(eq(List.of(91L)), any())).thenReturn(current);
        receiver.apply(input);
        verifyNoInteractions(sku);
        for (long id : List.of(201L, 202L, 203L, 204L)) {
            var variant = new ProductSkuEntity();
            variant.setItemId(91L);
            variant.setId(id);
            variant.setVersion(1);
            variant.setItemBrandId(id == 204L ? 132L : 131L);
            variant.setBrandItemCode(id == 201L ? "A" : "本地值");
            current.add(variant);
        }
        input.setEventKey("brand-update");
        when(sync.findReceipt("brand-update")).thenReturn(TIME);
        assertThrows(BusinessException.class, () -> receiver.apply(input));
        verifyNoInteractions(sku);
        current.get(1).setBrandItemCode("A");
        doAnswer(call -> {
            ProductBarcodeUpdateDTO form = call.getArgument(0);
            current.stream().filter(v -> form.getId().equals(v.getId())).findFirst().orElseThrow().setBrandItemCode(form.getBrandItemCode());
            return null;
        }).when(sku).updateBarcode(any());
        receiver.apply(input);
        verify(sku, times(2)).updateBarcode(any());
        verify(sku, never()).createBarcode(any());
        verifyNoInteractions(items);
        assertEquals(List.of("B", "B", "本地值", "本地值"), current.stream().map(ProductSkuEntity::getBrandItemCode).toList());
        var next = request("""
                {"kind":"product_sku","sourceKey":"75","operation":"INSERT","after":{"item_id":"7",
                 "item_color_id":"21","item_size_id":"22","item_brand_id":"31","barcode":"005","brand_item_code":"B"}}
                """);
        next.setEventKey("later-sku");
        when(sync.findReceipt("later-sku")).thenReturn(TIME);
        when(sync.findLocalKey("product_item_color", "21")).thenReturn("101");
        when(sync.findLocalKey("product_item_size", "22")).thenReturn("102");
        when(sku.createBarcode(any())).thenAnswer(call -> {
            var inserted = new ProductSkuEntity();
            inserted.setId(205L);
            inserted.setItemId(91L);
            inserted.setItemBrandId(131L);
            inserted.setItemColorId(101L);
            inserted.setItemSizeId(102L);
            inserted.setBarcode("005");
            inserted.setBrandItemCode("B");
            current.add(inserted);
            return "205";
        });
        receiver.apply(next);
        verify(sku).createBarcode(argThat(form -> "B".equals(form.getBrandItemCode())));
        verify(sync).insertLink(anyLong(), eq("product_sku"), eq("75"), eq("205"));
    }

    @Test
    void enablesBrandSplitOnlyForVerifiedBrandsAndKeepsSameColorSizeDistinct() throws Exception {
        String change = """
                {"kind":"product_sku","sourceKey":"%s","operation":"INSERT","after":{"item_id":"7",
                 "item_color_id":"21","item_size_id":"22","item_brand_id":"%s","barcode":"%s","brand_item_code":"%s"}}
                """;
        var input = request(change.formatted("71", "31", "001", "A"), change.formatted("72", "32", "002", "B"));
        rights("product:item:query", "product:barcode:query", "product:barcode:add");
        when(sync.findLocalKey("product_item", "7")).thenReturn("91");
        when(sync.findLocalKey("product_item_color", "21")).thenReturn("101");
        when(sync.findLocalKey("product_item_size", "22")).thenReturn("102");
        when(sync.findLocalKey("product_item_brand", "31")).thenReturn("131");
        when(sync.findLocalKey("product_item_brand", "32")).thenReturn("132");
        var item = new ProductItemEntity();
        item.setId(91L);
        item.setVersion(1);
        item.setSplitBrandFlag(false);
        when(products.lockItems(eq(List.of(91L)), any())).thenReturn(List.of(item));
        when(fields.canView("productItem", "brands")).thenReturn(true);
        when(fields.canView("productItem", "splitBrandFlag")).thenReturn(true);
        var first = new ProductItemBrandEntity();
        first.setId(131L);
        var second = new ProductItemBrandEntity();
        second.setId(132L);
        rights("product:item:query", "product:item:update", "product:barcode:query", "product:barcode:add");
        when(products.readBrands(eq(91L), eq(false), any())).thenReturn(List.of(first, second));
        assertThrows(BusinessException.class, () -> receiver.apply(input));
        second.setPrimaryFlag(true);
        first.setId(999L);
        assertThrows(BusinessException.class, () -> receiver.apply(input));
        first.setId(131L);
        rights("product:item:query", "product:barcode:query", "product:barcode:add");
        assertThrows(BusinessException.class, () -> receiver.apply(input));
        verifyNoInteractions(items, sku);
        rights("product:item:query", "product:item:update", "product:barcode:query", "product:barcode:add");
        doAnswer(call -> {
            item.setSplitBrandFlag(true);
            item.setVersion(2);
            return null;
        }).when(items).updateFromArchive(any());
        var a = new ProductSkuEntity();
        var b = new ProductSkuEntity();
        for (var variant : List.of(a, b)) {
            variant.setItemId(91L);
            variant.setItemColorId(101L);
            variant.setItemSizeId(102L);
        }
        a.setId(201L);
        a.setBarcode("001");
        a.setBrandItemCode("A");
        a.setItemBrandId(131L);
        b.setId(202L);
        b.setBarcode("002");
        b.setBrandItemCode("B");
        b.setItemBrandId(132L);
        when(sku.createBarcode(any())).thenReturn("201", "202");
        when(products.lockSkus(eq(List.of(91L)), any())).thenReturn(List.of(a), List.of(a, b));
        receiver.apply(input);
        verify(fields).requireEdit("productItem", "splitBrandFlag");
        verify(items).updateFromArchive(argThat(form -> Boolean.TRUE.equals(form.getSplitBrandFlag())));
        verify(sku).createBarcode(argThat(form -> form.getItemBrandId() == 131L && "A".equals(form.getBrandItemCode())));
        verify(sku).createBarcode(argThat(form -> form.getItemBrandId() == 132L && "B".equals(form.getBrandItemCode())));
        verify(sync).insertLink(anyLong(), eq("product_sku"), eq("71"), eq("201"));
        verify(sync).insertLink(anyLong(), eq("product_sku"), eq("72"), eq("202"));
    }

    @Test
    void approvesInsertedItemOnlyAfterItsNewColors() throws Exception {
        var input = request("""
                {"kind":"product_item","sourceKey":"7","operation":"INSERT",
                 "after":{"code":"07","name":"青衣","design_flag":"1","approved_flag":"1"}}
                """, """
                {"kind":"product_item_color","sourceKey":"20","operation":"INSERT",
                 "after":{"item_id":"7","code":"02","name":"青"}}
                """);
        rights("product:item:query", "product:item:add", "product:item:update", "product:item:batchApprove");
        when(fields.canView("productItem","approvedFlag")).thenReturn(true);
        when(fields.canView("productItem","designFlag")).thenReturn(true);
        when(items.createFromArchive(any())).thenReturn("91");
        when(sync.findLocalKey("product_item", "7")).thenReturn(null, "91");
        var item = new ProductItemEntity();
        item.setId(91L);
        item.setCode("07");
        item.setName("青衣");
        item.setDesignFlag(true);
        item.setVersion(0);
        item.setApprovedFlag(false);
        when(products.lockItems(eq(List.of(91L)), any())).thenReturn(List.of(item));
        var saved = new ProductItemColorEntity();
        saved.setId(35L);
        saved.setCode("02");
        saved.setName("青");
        when(products.readColors(eq(91L), eq(false), any())).thenReturn(List.of(), List.of(saved));
        receiver.apply(input);
        var writes = inOrder(items);
        writes.verify(items).createFromArchive(argThat(dto -> Boolean.TRUE.equals(dto.getInitialDesignFlag())));
        writes.verify(items).updateFromArchive(any());
        writes.verify(items).applyFlow(any(), any());
    }

    @Test
    void colorDetailPreservesOtherRowsAndRefusesMissingFieldGrant() throws Exception {
        var input = request("""
                {"kind":"product_item_color","sourceKey":"20","operation":"INSERT",
                "after":{"item_id":"7","code":"02","name":"青"}}
                """);
        rights("product:item:query","product:item:update");
        when(sync.findLocalKey("product_item", "7")).thenReturn("91");
        var item = new ProductItemEntity();
        item.setId(91L);
        item.setVersion(3);
        when(products.lockItems(eq(List.of(91L)), any())).thenReturn(List.of(item));
        var other = new ProductItemColorEntity();
        other.setId(34L);
        other.setCode("01");
        other.setName("白");
        other.setVersion(2);
        var saved = new ProductItemColorEntity();
        saved.setId(35L);
        saved.setCode("02");
        saved.setName("青");
        when(products.readColors(eq(91L), eq(false), any())).thenReturn(List.of(other), List.of(other), List.of(other, saved));
        doThrow(new BusinessException(com.diluxue.diplus.base.common.code.UserErrorCode.NO_PERMISSION))
                .doNothing().when(fields).requireEdit("productItem", "colors");
        assertThrows(BusinessException.class, () -> receiver.apply(input));
        verifyNoInteractions(items);
        receiver.apply(input);
        verify(items).updateFromArchive(argThat(dto -> dto.getColors().size() == 2 && dto.getColors().getFirst().getId() == 34L));
        verify(sync).insertLink(anyLong(), eq("product_item_color"), eq("20"), eq("35"));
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
