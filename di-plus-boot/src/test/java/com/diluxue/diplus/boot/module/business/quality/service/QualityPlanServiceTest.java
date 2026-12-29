package com.diluxue.diplus.boot.module.business.quality.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import com.diluxue.diplus.boot.module.business.customer.service.CustomerArchiveService;
import com.diluxue.diplus.boot.module.business.product.brand.dao.ProductBrandDao;
import com.diluxue.diplus.boot.module.business.product.brand.domain.entity.ProductBrandEntity;
import com.diluxue.diplus.boot.module.business.product.brand.service.ProductBrandService;
import com.diluxue.diplus.boot.module.business.product.category.domain.entity.ProductCategoryEntity;
import com.diluxue.diplus.boot.module.business.quality.controller.admin.QualityPlanController;
import com.diluxue.diplus.boot.module.business.quality.dao.QualityPlanDao;
import com.diluxue.diplus.boot.module.business.quality.domain.dto.QualityPlanDTO;
import com.diluxue.diplus.boot.module.business.quality.domain.dto.QualityPlanQueryDTO;
import com.diluxue.diplus.boot.module.business.quality.domain.entity.QualityPlanEntity;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.*;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 草稿补丁、客户来源、版本选择、发布冲突及工作簿保护。
 * @author Codex
 * @since 2026/12/28
 */
class QualityPlanServiceTest {
    private final QualityPlanDao dao = mock(QualityPlanDao.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    private final PageDesignService design = mock(PageDesignService.class);
    private final CustomerArchiveService customers = mock(CustomerArchiveService.class);
    private final QualityPlanService service = spy(new QualityPlanService(dao, fields, design,
            customers, mock(UserService.class), mock(DataChangeLogDao.class), null, null, null, null, null, null, null));

    /** 为隔离的条件查询初始化列元数据。 */
    @BeforeAll
    static void metadata() {
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "quality");
        assistant.setCurrentNamespace(QualityPlanDao.class.getName());
        TableInfoHelper.initTableInfo(assistant, QualityPlanEntity.class);
        TableInfoHelper.initTableInfo(assistant, ProductBrandEntity.class);
    }

    /** 授予菜单，字段按用例单独撤销。 */
    @BeforeEach
    void login() {
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        doNothing().when(service).restrictSources(any());
        when(fields.canEdit(anyString(), anyString())).thenReturn(true);
    }

    /** 清除线程绑定。 */
    @AfterEach
    void close() {
        RequestUtil.remove();
    }

    /** 构造未发布的全局检验要求。 */
    private static QualityPlanEntity plan() {
        var row = new QualityPlanEntity();
        row.setId(3L);
        row.setVersion(1);
        row.setPublished(false);
        row.setKind("FABRIC");
        row.setName("面料验收");
        row.setRequirement("核对色差");
        row.setTolerance(BigDecimal.ONE);
        row.setEffectiveDate(LocalDate.of(2026, 12, 28));
        return row;
    }

    /** 构造恰好达到允许上限的档位。 */
    private static QualityPlanEntity tier() {
        var row = plan();
        row.setKind("AQL");
        row.setTolerance(null);
        row.setSamplingLevel("II");
        row.setQualityLevel("2.5");
        row.setFirstQty(2);
        row.setLastQty(8);
        row.setSampleQty(2);
        row.setAcceptLimit(1);
        row.setRejectLimit(2);
        return row;
    }

    @Test
    void customerThenBrandThenNearestCategoryThenEffectiveDate() {
        var fallback = plan();
        var customer = plan();
        customer.setCustomerId(19L);
        var brand = plan();
        brand.setBrandId(12L);
        brand.setCategoryId(32L);
        var ancestor = plan();
        ancestor.setCustomerId(19L);
        ancestor.setCategoryId(31L);
        var matched = plan();
        matched.setCustomerId(19L);
        matched.setCategoryId(32L);
        matched.setEffectiveDate(LocalDate.of(2026, 1, 1));
        var versions = List.of(fallback, customer, ancestor, brand, matched);
        assertSame(matched, QualityPlanService.best(versions, List.of(32L, 31L)));
        assertSame(ancestor, QualityPlanService.best(versions, List.of(33L, 31L)));
        assertSame(customer, QualityPlanService.best(versions, List.of()));
        brand.setCustomerId(19L);
        assertSame(brand, QualityPlanService.best(versions, List.of(32L, 31L)));
        matched.setBrandId(12L);
        assertSame(brand, QualityPlanService.best(versions, List.of(32L, 31L)));
        assertNull(QualityPlanService.best(List.of(brand), List.of(31L)));
    }

    @Test
    void finishedResolvesRealItemAndDeniesFallbackOnRestrictedScope() {
        var row = plan();
        row.setKind("FINISHED");
        row.setBrandId(7L);
        row.setCategoryId(91L);
        row.setPublished(true);
        when(dao.selectList(any())).thenReturn(List.of(row, plan()));
        when(dao.selectById(3L)).thenReturn(row);
        doReturn(92L).when(service).itemCategory(71L);
        doReturn(List.of(92L, 91L)).when(service).lineage(92L);
        doNothing().when(service).verifyBrand(7L, true);
        doNothing().when(service).fillSources(any());
        assertEquals(91L, service.matchFinished(null, 7L, 71L, row.getEffectiveDate()).getCategoryId());
        verify(service).verifyBrand(7L, true);
        when(fields.canView("productionOrder", "brandId")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.matchFinished(null, 7L, 71L, row.getEffectiveDate()));
        when(fields.canView("qualityPlan", "categoryId")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.matchFinished(null, null, 71L, row.getEffectiveDate()));
        verify(dao, times(1)).selectById(3L);
    }

    @Test
    void explicitNullClearsSourceAndOtherKindsCannotSetIt() {
        var row = plan();
        row.setBrandId(7L);
        row.setCategoryId(31L);
        assertThrows(BusinessException.class, () -> QualityPlanService.validate(row));
        row.setKind("FINISHED");
        QualityPlanService.validate(row);
        var patch = new QualityPlanDTO();
        patch.setBrandId(null);
        var changed = QualityPlanService.merged(patch, row);
        assertNull(changed.getBrandId());
        assertEquals(31L, changed.getCategoryId());
        assertThrows(BusinessException.class, () -> service.preview(
                new QualityPlanDTO.Match("ACCESSORY", null, null, 31L, row.getEffectiveDate(), null, null, null)));
    }

    @Test
    void hiddenBrandAndCategoryConstrainBeforePageAndForbidExplicitNull() {
        doCallRealMethod().when(service).restrictSources(any());
        when(fields.canView("productBrand", "name")).thenReturn(false);
        when(fields.canView("qualityPlan", "categoryId")).thenReturn(false);
        var query = Wrappers.lambdaQuery(QualityPlanEntity.class);
        service.restrictSources(query);
        assertTrue(query.getSqlSegment().contains("brand_id IS NULL"));
        assertTrue(query.getSqlSegment().contains("category_id IS NULL"));
        var input = new QualityPlanDTO();
        input.setBrandId(null);
        assertThrows(BusinessException.class, () -> service.create(input));
        verifyNoInteractions(dao);
    }

    @Test
    void categoryPathChecksParentScopeAndRejectsCycles() {
        var actual = service;
        when(fields.canView("productCategory", "parentId")).thenReturn(false);
        assertThrows(BusinessException.class, () -> actual.lineage(3L));
        var child = new ProductCategoryEntity();
        child.setParentId(2L);
        var parent = new ProductCategoryEntity();
        doReturn(child).when(actual).verifyCategory(3L, true);
        doReturn(parent).when(actual).verifyCategory(2L, true);
        assertEquals(List.of(3L, 2L), actual.lineage(3L));
        parent.setParentId(3L);
        assertThrows(BusinessException.class, () -> actual.lineage(3L));
    }

    @Test
    void sourceLocksApplyDepartmentFilterBeforeShareLock() {
        var resolver = mock(DataScopeResolver.class);
        when(resolver.resolve(DataScopeTypeEnum.PRODUCT_BRAND))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, 8L, List.of(77L)));
        var brands = mock(ProductBrandService.class);
        var brandDao = mock(ProductBrandDao.class);
        var brand = new ProductBrandEntity();
        brand.setId(81L);
        when(brandDao.selectOne(any())).thenReturn(brand);
        when(brandDao.selectList(any())).thenReturn(List.of(brand));
        when(brands.lambdaQuery()).thenAnswer(call -> new LambdaQueryChainWrapper<>(brandDao, ProductBrandEntity.class));
        var actual = new QualityPlanService(dao, fields, design, customers, null, null,
                new DataScopeOperations(resolver), brands, null, null, null, null, null);
        actual.verifyBrand(81L, true);
        verify(brandDao).selectOne(argThat(wrapper -> wrapper.getSqlSegment().contains("department_id")
                && wrapper.getSqlSegment().endsWith("FOR SHARE")));
        when(fields.canView("qualityPlan", "categoryId")).thenReturn(false);
        var query = Wrappers.lambdaQuery(QualityPlanEntity.class);
        actual.restrictSources(query);
        assertTrue(query.getSqlSegment().contains("brand_id IN"));
        assertTrue(query.getSqlSegment().contains("category_id IS NULL"));
    }

    @Test
    void categoryDeleteGuardsIncludeAllUndeletedPlans() throws Exception {
        var config = new MybatisConfiguration();
        for (var mapper : List.of("quality/QualityPlanDao", "material/MaterialCategoryDao")) {
            var file = "mapper/business/" + mapper + ".xml";
            try (var stream = getClass().getClassLoader().getResourceAsStream(file)) {
                assertNotNull(stream);
                new org.apache.ibatis.builder.xml.XMLMapperBuilder(stream, config, file, config.getSqlFragments()).parse();
            }
        }
        var name = "com.diluxue.diplus.boot.module.business.material.category.dao.MaterialCategoryDao.referenced";
        var sql = config.getMappedStatement(name).getBoundSql(Map.of("id", 91L)).getSql();
        assertTrue(sql.contains("quality_plan WHERE material_category_id = ? AND deleted = 0 FOR SHARE"));
    }

    @Test
    void materialRateIntervalsUseSpecificCategoryAndGreatestApplicableRate() {
        var fallback = plan();
        var specific = plan();
        specific.setMaterialCategoryId(5L);
        specific.setInspectionMethod("RATE");
        specific.setMinQty(BigDecimal.ZERO);
        specific.setInspectionRate(BigDecimal.TEN);
        QualityPlanService.validate(specific);
        var other = plan();
        other.setMaterialCategoryId(5L);
        other.setInspectionMethod("RATE");
        other.setInspectionRate(BigDecimal.ONE);
        other.setMinQty(BigDecimal.TWO);
        assertSame(specific, QualityPlanService.bestMaterial(List.of(fallback, specific, other), 5L));
        assertSame(fallback, QualityPlanService.bestMaterial(List.of(fallback, specific, other), 4L));
        specific.setInspectionRate(BigDecimal.valueOf(101));
        assertThrows(BusinessException.class, () -> QualityPlanService.validate(specific));
        specific.setInspectionMethod("FIXED");
        specific.setFixedQty(BigDecimal.ONE);
        assertThrows(BusinessException.class, () -> QualityPlanService.validate(specific));
        specific.setInspectionRate(null);
        QualityPlanService.validate(specific);
    }

    @Test
    @SuppressWarnings("unchecked")
    void batchCopyRequiresOriginalVersionAndAllSourceWriteRights() {
        var self = mock(org.springframework.beans.factory.ObjectProvider.class);
        var proxy = mock(QualityPlanService.class);
        when(self.getObject()).thenReturn(proxy);
        when(proxy.create(any())).thenReturn(123L);
        var actual = spy(new QualityPlanService(dao, fields, design, customers, null, null,
                null, null, null, null, null, null, self));
        doNothing().when(actual).restrictSources(any());
        var row = plan();
        row.setPublished(true);
        row.setInspectionMethod("RATE");
        row.setInspectionRate(BigDecimal.TEN);
        when(dao.selectList(any())).thenReturn(List.of(row));
        LambdaQueryChainWrapper<CustomerArchiveEntity> chain = mock(LambdaQueryChainWrapper.class, RETURNS_SELF);
        when(customers.lambdaQuery()).thenReturn(chain);
        when(chain.eq(any(), any())).thenReturn(chain);
        when(chain.eq(anyBoolean(), any(), any())).thenReturn(chain);
        when(chain.last(anyString())).thenReturn(chain);
        when(chain.one()).thenReturn(new CustomerArchiveEntity());
        var date = LocalDate.of(2027, 1, 1);
        var request = new QualityPlanDTO.Copies(List.of(new QualityPlanDTO.Publish(3L, 1)), 33L, date);
        when(fields.canEdit("qualityPlanCreate", "inspectionRate")).thenReturn(false);
        assertThrows(BusinessException.class, () -> actual.copies(request));
        when(fields.canEdit("qualityPlanCreate", "inspectionRate")).thenReturn(true);
        row.setVersion(2);
        assertThrows(BusinessException.class, () -> actual.copies(request));
        verifyNoInteractions(proxy);
        row.setVersion(1);
        assertEquals(List.of("123"), actual.copies(request));
        verify(proxy).create(argThat(copy -> copy.getId() == null && copy.getVersion() == null
                && copy.getCustomerId().equals(33L) && copy.getEffectiveDate().equals(date)
                && copy.getInspectionRate().equals(BigDecimal.TEN) && copy.supplied().contains("inspectionRate")));
    }

    @Test
    void rejectFractionalJsonQuantitiesBeforeIntegerBinding() throws Exception {
        var mapper = org.springframework.http.converter.json.Jackson2ObjectMapperBuilder.json().build();
        for (String key : List.of("firstQty", "lastQty", "sampleQty", "acceptLimit", "rejectLimit")) {
            String json = "{\"" + key + "\":13.9}";
            assertThrows(com.fasterxml.jackson.databind.exc.MismatchedInputException.class,
                    () -> mapper.readValue(json, QualityPlanDTO.class));
        }
        var dto = mapper.readValue("{\"sampleQty\":13,\"firstQty\":\"51\"}", QualityPlanDTO.class);
        assertEquals(13, dto.getSampleQty());
        assertEquals(51, dto.getFirstQty());
    }

    @Test
    void validateQuantityAndAcceptanceBoundaries() {
        var row = tier();
        QualityPlanService.validate(row);
        row.setLastQty(1);
        assertThrows(BusinessException.class, () -> QualityPlanService.validate(row));
        row.setLastQty(8);
        row.setSampleQty(3);
        assertThrows(BusinessException.class, () -> QualityPlanService.validate(row));
        row.setSampleQty(2);
        row.setRejectLimit(1);
        assertThrows(BusinessException.class, () -> QualityPlanService.validate(row));
        row.setRejectLimit(2);
        row.setCustomerId(9L);
        assertThrows(BusinessException.class, () -> QualityPlanService.validate(row));
    }

    @Test
    void patchDistinguishesNullFromMissingAndDeniesHiddenClear() throws Exception {
        var patch = new ObjectMapper().readValue("""
                {"id":"3","version":1,"tolerance":null}
                """, QualityPlanDTO.class);
        var old = plan();
        var merged = QualityPlanService.merged(patch, old);
        assertNull(merged.getTolerance());
        assertEquals("核对色差", merged.getRequirement());
        assertEquals(BigDecimal.ONE, old.getTolerance());
        when(dao.selectOne(any())).thenReturn(old);
        when(fields.canEdit("qualityPlan", "tolerance")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.update(patch));
        verify(dao, never()).updateById(any(QualityPlanEntity.class));
    }

    @Test
    void sameDecimalAndTrimmedTextCannotBumpVersionWithoutAnExtensionChange() {
        var row = plan();
        when(dao.selectOne(any())).thenReturn(row);
        var input = new QualityPlanDTO();
        input.setId(3L);
        input.setVersion(1);
        input.setTolerance(new BigDecimal("1.000000"));
        input.setRequirement(" 核对色差 ");
        assertThrows(BusinessException.class, () -> service.update(input));
        verify(dao, never()).updateById(any(QualityPlanEntity.class));
        input.setExtensions(Map.of("lab", List.of("A")));
        when(design.save("qualityPlan", 3L, input.getExtensions(), false)).thenReturn(true);
        when(dao.updateById(any(QualityPlanEntity.class))).thenReturn(1);
        assertEquals(3L, service.update(input));
    }

    @Test
    void separateCreatePermissionAndSourceReadRequired() {
        var input = new QualityPlanDTO();
        input.setKind("FINISHED");
        when(fields.canEdit("qualityPlanCreate", "kind")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.create(input));
        when(fields.canView("customer", "name")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.match("FINISHED", 21L, LocalDate.now()));
        assertNull(service.customerName(21L));
        verifyNoInteractions(dao);
    }

    @Test
    @SuppressWarnings("unchecked")
    void mayUnbindDisabledCustomerButCannotPublishWithThatCustomer() {
        var row = plan();
        row.setCustomerId(12L);
        when(dao.selectOne(any())).thenReturn(row);
        when(dao.updateById(any(QualityPlanEntity.class))).thenReturn(1);
        LambdaQueryChainWrapper<CustomerArchiveEntity> chain = mock(LambdaQueryChainWrapper.class, RETURNS_SELF);
        when(customers.lambdaQuery()).thenReturn(chain);
        when(chain.eq(any(), any())).thenReturn(chain);
        when(chain.eq(anyBoolean(), any(), any())).thenReturn(chain);
        when(chain.last(anyString())).thenReturn(chain);
        when(chain.one()).thenReturn(null, new CustomerArchiveEntity());
        assertThrows(BusinessException.class, () -> service.publish(new QualityPlanDTO.Publish(3L, 1)));
        var input = new QualityPlanDTO();
        input.setId(3L);
        input.setVersion(1);
        input.setCustomerId(null);
        assertEquals(3L, service.update(input));
        verify(chain).eq(eq(true), any(), eq(1));
        verify(chain).eq(eq(false), any(), eq(1));
        verify(dao).updateById(argThat((QualityPlanEntity value) -> value.getCustomerId() == null));
    }

    @Test
    void rejectStaleOrAlreadyPublishedIncludingWorkbook() {
        var row = plan();
        when(dao.selectOne(any())).thenReturn(row);
        assertThrows(BusinessException.class, () -> service.publish(new QualityPlanDTO.Publish(3L, 0)));
        row.setPublished(true);
        assertThrows(BusinessException.class, () -> service.publish(new QualityPlanDTO.Publish(3L, 1)));
        assertThrows(BusinessException.class, () -> service.updateExtensions(3L, 1, Map.of()));
        verifyNoInteractions(design);
        verify(dao, never()).updateById(any(QualityPlanEntity.class));
    }

    @Test
    void staleSessionAfterWaitingForDraftLockCannotPublish() {
        when(dao.selectOne(any())).thenAnswer(call -> {
            RequestUtil.setSessionVerifier(() -> { throw new IllegalStateException("会话已变更"); });
            return plan();
        });
        assertThrows(IllegalStateException.class, () -> service.publish(new QualityPlanDTO.Publish(3L, 1)));
        verify(dao, never()).updateById(any(QualityPlanEntity.class));
    }

    @Test
    void publishLocksFixedLevelBeforeCheckingOverlap() {
        var row = tier();
        when(dao.selectOne(any())).thenReturn(row, tier());
        when(dao.lockLevel("II")).thenReturn(8L);
        assertThrows(BusinessException.class, () -> service.publish(new QualityPlanDTO.Publish(3L, 1)));
        var order = inOrder(dao);
        order.verify(dao).selectOne(any());
        order.verify(dao).lockLevel("II");
        order.verify(dao).selectOne(any());
        verify(dao, never()).updateById(any(QualityPlanEntity.class));
    }

    @Test
    void publishAndRedactSourceBeforeCrossModuleCalls() {
        var row = plan();
        when(dao.selectOne(any())).thenReturn(row);
        when(dao.updateById(any(QualityPlanEntity.class))).thenReturn(1);
        assertEquals(3L, service.publish(new QualityPlanDTO.Publish(3L, 1)));
        assertTrue(row.getPublished());
        when(fields.canView("qualityPlan", "requirement")).thenReturn(false);
        assertNull(service.history(3L).getRequirement());
        assertEquals(BigDecimal.ONE, service.history(3L).getTolerance());
        when(fields.canView("qualityPlan", "effectiveDate")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.match("FABRIC", null, row.getEffectiveDate()));
        RequestUtil.remove();
        assertNull(service.history(3L));
    }

    @Test
    void noExpansionOfEmptySubsetOrHiddenSearch() {
        assertEquals(List.of(), service.extensionIds(List.of()));
        var query = new QualityPlanQueryDTO();
        query.setKeyword("受限");
        when(fields.canView("qualityPlan", "name")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.exportRows(query));
        verifyNoInteractions(dao);
    }

    @Test
    void previewParametersMustNotAppearInAuditLogs() throws Exception {
        for (var type : List.of(QualityPlanDTO.Match.class, QualityPlanDTO.Baseline.class)) {
            for (var parameter : type.getRecordComponents()) {
                var field = type.getDeclaredField(parameter.getName());
                assertEquals(AuditFieldPolicy.IGNORE, field.getAnnotation(AuditField.class).policy());
            }
        }
    }

    @Test
    void previewBindsDateAndAqlCodes() throws Exception {
        var mockService = mock(QualityPlanService.class);
        var mvc = MockMvcBuilders.standaloneSetup(new QualityPlanController(mockService)).build();
        mvc.perform(get("/admin/quality/plan/matches").param("kind", "FABRIC")
                .param("inspectionDate", "2026-12-28")).andExpect(status().isOk());
        verify(mockService).preview(new QualityPlanDTO.Match("FABRIC", null, null, null, LocalDate.of(2026, 12, 28), null, null, null));
        mvc.perform(get("/admin/quality/plan/matches").param("kind", "FINISHED")
                .param("brandId", "17").param("categoryId", "22").param("inspectionDate", "2026-12-28"))
                .andExpect(status().isOk());
        verify(mockService).preview(new QualityPlanDTO.Match("FINISHED", null, 17L, 22L, LocalDate.of(2026, 12, 28), null, null, null));
        mvc.perform(get("/admin/quality/plan/baselines").param("samplingLevel", "III")
                .param("qualityLevel", "1.0")).andExpect(status().isOk());
        verify(mockService).baselines(new QualityPlanDTO.Baseline("III", "1.0"));
    }
}
