package com.diluxue.diplus.boot.module.business.customer;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.SystemEnvironment;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.SystemEnvironmentEnum;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldRequestAdvice;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.config.JsonConfig;
import com.diluxue.diplus.base.config.LegacyJsonConfig;
import com.diluxue.diplus.base.module.support.audit.security.AuditContentSanitizer;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.CustomerAddressUpdateDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.vo.CustomerAddressVO;
import com.diluxue.diplus.base.handler.GlobalExceptionHandler;
import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.boot.module.business.customer.constant.CustomerStatusEnum;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.CustomerArchiveAddDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.CustomerArchiveUpdateDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.CustomerImportDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.vo.CustomerArchiveVO;
import com.diluxue.diplus.boot.module.business.customer.domain.vo.CustomerExcelVO;
import com.diluxue.diplus.boot.module.business.customer.domain.vo.CustomerLogVO;
import com.diluxue.diplus.boot.module.business.customer.domain.vo.CustomerTranslationExcelVO;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.io.ByteArrayInputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 客户档案字段级权限生产契约测试。
 *
 * <p>直接复用生产 {@link MvcConfig#fieldAccess()}、主 {@link ObjectMapper}、{@link FieldRequestAdvice}
 * 与 {@link ExcelUtil}，验证 6 个受控模型注册完整、94 项字段目录（77 可改 + 17 只读）、
 * 1 个暂缓字段绝对排除、无权/只读/可改输出裁剪、直接请求写过滤与受控导出裁剪。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
class CustomerFieldContractTest {

    /** 生产字段权限注册表实例。 */
    private final FieldAccess fieldAccess = MvcConfig.fieldAccess();

    /**
     * 每次测试结束后清理线程上下文，防止权限源串扰。
     *
     * <p>执行流程：步骤一 -> 调用 RequestUtil.remove 释放线程变量。</p>
     */
    @AfterEach
    void tearDown() {
        RequestUtil.remove();
    }

    /**
     * 验证 6 个客户受控模型全部已注册，99 项目录分类准确。
     *
     * <p>执行流程：步骤一 -> 过滤 customer 资源目录并校验总数 99（82 可改 + 17 只读） ->
     * 步骤二 -> 核对 17 项只读字段与四项来源字段。</p>
     */
    @Test
    void registersSixControlledModelsWithAllFourReferences() {
        List<FieldAccess.Definition> customerCatalog = fieldAccess.catalog().stream()
                .filter(item -> CustomerStatusEnum.RESOURCE_CUSTOMER.equals(item.resourceCode()))
                .toList();
        assertEquals(99, customerCatalog.size());

        Map<String, FieldAccess.Definition> byCode = customerCatalog.stream()
                .collect(Collectors.toMap(FieldAccess.Definition::fieldCode, item -> item));
        long editableCount = customerCatalog.stream().filter(FieldAccess.Definition::editable).count();
        long readOnlyCount = customerCatalog.stream().filter(item -> !item.editable()).count();
        assertEquals(82, editableCount);
        assertEquals(17, readOnlyCount);

        // 校验全部 17 项仅可授予查看的只读字段
        Set<String> expectedReadOnly = Set.of(
                "historicalName", "salesmanDepartmentId", "profileCode",
                "isFactoryGenCustomer", "factoryId", "sourceTenantId", "sourceId",
                "checkState", "checkBy", "checkTime",
                "financeState", "financeBy", "financeTime",
                "createBy", "createTime", "updateBy", "updateTime"
        );
        for (String code : expectedReadOnly) {
            FieldAccess.Definition def = byCode.get(code);
            assertNotNull(def, "缺少只读字段定义：" + code);
            assertFalse(def.editable(), "字段应为只读：" + code);
        }

        // 核对四个来源字段和自动编码
        assertTrue(byCode.get("warehouseId").editable());
        assertTrue(byCode.get("createWarehouse").editable());
        assertTrue(byCode.get("countryId").editable());
        assertTrue(byCode.get("voucherSubjectId").editable());
        assertTrue(byCode.get("defaultCurrencyId").editable());
        assertEquals(Set.of("defaultCurrencyId", "countryId", "voucherSubjectId",
                "mainCategories", "addresses", "shippingAddress", "shippingPreferred"), fieldAccess.catalog().stream()
                .filter(d -> "customerCreate".equals(d.resourceCode()) && d.editable())
                .map(FieldAccess.Definition::fieldCode).collect(Collectors.toSet()));
        assertNull(byCode.get("autoCode"));
    }

    /**
     * 验证 29 列普通导入 DTO 属性名顺序与模板逐列一致。
     *
     * <p>执行流程：步骤一 -> 通过反射按声明顺序读取 CustomerImportDTO 全部实例字段名 ->
     * 步骤二 -> 与契约表固定 29 列属性名列表逐位断言相等。</p>
     */
    @Test
    void matchesCustomerImportColumnFieldNamesWithContract() {
        List<String> actualFields = Arrays.stream(CustomerImportDTO.class.getDeclaredFields())
                .filter(f -> !Modifier.isStatic(f.getModifiers()))
                .map(Field::getName)
                .toList();
        List<String> expectedFields = List.of(
                "code", "shortName", "salesmanName", "name", "contactName",
                "delayDays", "contactPhone", "address", "parentCompanyName", "creditLimit",
                "brandNames", "customerGrade", "payType", "email", "englishAddress",
                "remark", "taxRate", "fabricWasteRate", "accessoryWasteRate", "receivableRate",
                "receivableDays", "isSubGenMps", "countryName", "defaultCurrencyName", "warehouseName", "voucherSubjectName",
                "mainCategories", "shippingAddress", "shippingPreferred"
        );
        assertEquals(29, actualFields.size());
        assertEquals(expectedFields, actualFields);
    }

    /**
     * 验证无权、只读、跨资源授权下 CustomerArchiveVO 与 CustomerLogVO 的 JSON 输出裁剪及 Long/BigDecimal 字符串契约。
     *
     * <p>执行流程：步骤一 -> 构建生产主 ObjectMapper ->
     * 步骤二 -> 仅授 code、creditLimit、createBy 与 systemUser.realName 查看权，核对 autoCode/createByName/salesmanName 可见，
     * 其余无权键彻底省略，同时验证雪花 ID 与 BigDecimal 输出为字符串 ->
     * 步骤三 -> 验证 CustomerLogVO 按 systemUser.realName 裁剪操作人姓名。</p>
     *
     * @throws Exception JSON 序列化失败时抛出
     */
    @Test
    void filtersCustomerViewsAndPreservesStringSerializationContract() throws Exception {
        ObjectMapper mapper = buildPrimaryMapper(fieldAccess);
        RequestUtil.setRequestUser(stubUser(100L, false));
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                grant(CustomerStatusEnum.RESOURCE_CUSTOMER, "code", true, false),
                grant(CustomerStatusEnum.RESOURCE_CUSTOMER, "creditLimit", true, false),
                grant(CustomerStatusEnum.RESOURCE_CUSTOMER, "createBy", true, false),
                grant(CustomerStatusEnum.RESOURCE_SYSTEM_USER, "realName", true, false)
        )));

        CustomerArchiveVO vo = new CustomerArchiveVO();
        vo.setId(1933058779095904256L);
        vo.setVersion(2);
        vo.setCode("CU2612230001");
        vo.setAutoCode(1);
        vo.setName("测试客户");
        vo.setCreditLimit(new BigDecimal("12345.60"));
        vo.setSalesmanName("张三");
        vo.setFactoryCode("PF001");
        vo.setFactoryName("华东加工厂");
        vo.setCreateByName("管理员");
        vo.setCheckByName("审核员");
        vo.setBrandIds(List.of(1933058779095904257L, 1933058779095904258L));
        vo.setDisabledBrandIds(List.of(1933058779095904258L));

        JsonNode node = mapper.readTree(mapper.writeValueAsString(vo));
        assertEquals("1933058779095904256", node.get("id").asText());
        assertEquals(2, node.get("version").asInt());
        assertEquals("CU2612230001", node.get("code").asText());
        assertEquals(1, node.get("autoCode").asInt());
        assertTrue(node.get("creditLimit").isTextual());
        assertEquals("12345.60", node.get("creditLimit").asText());
        assertEquals("张三", node.get("salesmanName").asText());
        assertEquals("管理员", node.get("createByName").asText());
        // 无权键彻底省略（含 brandIds 映射的 disabledBrandIds）
        assertFalse(node.has("name"));
        assertFalse(node.has("factoryCode"));
        assertFalse(node.has("factoryName"));
        assertFalse(node.has("checkByName"));
        assertFalse(node.has("brandIds"));
        assertFalse(node.has("disabledBrandIds"));

        // 授予 brandIds 查看权时 disabledBrandIds 按字符串数组输出
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                grant(CustomerStatusEnum.RESOURCE_CUSTOMER, "brandIds", true, false)
        )));
        JsonNode brandNode = mapper.readTree(mapper.writeValueAsString(vo));
        assertTrue(brandNode.get("disabledBrandIds").isArray());
        assertEquals("1933058779095904258", brandNode.get("disabledBrandIds").get(0).asText());

        // 无 systemUser.realName 查看权且 operatorUserId 为空时，CustomerLogVO 省略 operatorUserId 与 operatorUserName
        RequestUtil.setPermissionSource(() -> permissionOf(List.of()));
        CustomerLogVO logVO = new CustomerLogVO();
        logVO.setId(9001L);
        logVO.setTargetDataId(1933058779095904256L);
        logVO.setBusinessType(6);
        logVO.setOperation("新增客户档案");
        logVO.setOperatorUserId(null);
        logVO.setOperatorUserName("管理员");
        JsonNode logNode = mapper.readTree(mapper.writeValueAsString(logVO));
        assertEquals("9001", logNode.get("id").asText());
        assertEquals("新增客户档案", logNode.get("operation").asText());
        assertFalse(logNode.has("operatorUserId"));
        assertFalse(logNode.has("operatorUserName"));
    }

    /**
     * 验证 FieldRequestAdvice 在新增缺权、新增留空编码无码改权、编辑越权夹带与未知属性时的拦截行为。
     *
     * <p>执行流程：步骤一 -> 装配带 FieldRequestAdvice 与 GlobalExceptionHandler 的 MockMvc ->
     * 步骤二 -> 无 name 改权新增返回 30005；仅有 name 改权留空 code 新增允许通过 ->
     * 步骤三 -> 编辑时夹带无权字段被忽略，夹带未知属性返回 30001。</p>
     *
     * @throws Exception MockMvc 执行失败时抛出
     */
    @Test
    void enforcesRequestFilteringForCreateAndUpdateDirectRequests() throws Exception {
        ObjectMapper mapper = buildPrimaryMapper(fieldAccess);
        AtomicReference<CustomerArchiveAddDTO> capturedAdd = new AtomicReference<>();
        AtomicReference<CustomerArchiveUpdateDTO> capturedUpdate = new AtomicReference<>();

        GlobalExceptionHandler exceptionHandler = new GlobalExceptionHandler();
        ReflectionTestUtils.setField(exceptionHandler, "systemEnvironment",
                new SystemEnvironment(false, "di-plus-server", SystemEnvironmentEnum.TEST));

        MockMvc mockMvc = MockMvcBuilders
                .standaloneSetup(new TestCustomerController(capturedAdd, capturedUpdate))
                .setControllerAdvice(new FieldRequestAdvice(fieldAccess, mapper), exceptionHandler)
                .setMessageConverters(new MappingJackson2HttpMessageConverter(mapper))
                .build();

        RequestUtil.setRequestUser(stubUser(101L, false));
        // 1. 缺少 name 修改权时新增直接返回 30005
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                grant(CustomerStatusEnum.RESOURCE_CUSTOMER, "name", true, false)
        )));
        mockMvc.perform(post("/test/customer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"新客户\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(UserErrorCode.NO_PERMISSION.getCode()));

        // 2. 仅有 name 改权、无 code 改权时留空 code 新建放行（自动发号无需 code 修改权）
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                grant(CustomerStatusEnum.RESOURCE_CUSTOMER, "name", true, true)
        )));
        mockMvc.perform(post("/test/customer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"新客户\",\"remark\":\"越权备注\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true));
        assertNotNull(capturedAdd.get());
        assertEquals("新客户", capturedAdd.get().getName());
        assertNull(capturedAdd.get().getRemark());

        // 3. 编辑越权夹带无改权字段被忽略，仅保留有改权字段与 PLAIN 定位字段
        mockMvc.perform(put("/test/customer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"1001\",\"version\":1,\"name\":\"改名\",\"shortName\":\"无权简称\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true));
        assertNotNull(capturedUpdate.get());
        assertEquals(1001L, capturedUpdate.get().getId());
        assertEquals(1, capturedUpdate.get().getVersion());
        assertEquals("改名", capturedUpdate.get().getName());
        assertNull(capturedUpdate.get().getShortName());

        // 自动建仓为显式指令：无权勾选直接拒绝，授权后与默认仓分别接收。
        mockMvc.perform(put("/test/customer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"1001\",\"version\":1,\"createWarehouse\":true}"))
                .andExpect(jsonPath("$.code").value(UserErrorCode.NO_PERMISSION.getCode()));
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                grant("customer", "warehouseId", true, true),
                grant("customer", "createWarehouse", true, true)
        )));
        mockMvc.perform(put("/test/customer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"1001\",\"version\":1,\"warehouseId\":\"88\",\"createWarehouse\":true}"))
                .andExpect(jsonPath("$.ok").value(true));
        assertEquals(88L, capturedUpdate.get().getWarehouseId());
        assertTrue(capturedUpdate.get().getCreateWarehouse());
        // 来源关联的新增、修改分别授权，不允许使用另一种操作的授权代替。
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                grant("customer", "name", true, true),
                grant("customer", "defaultCurrencyId", true, true),
                grant("customerCreate", "countryId", true, true)
        )));
        mockMvc.perform(post("/test/customer").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"国家权限\",\"countryId\":\"2\",\"defaultCurrencyId\":\"5\"}"))
                .andExpect(jsonPath("$.ok").value(true));
        assertEquals(2L, capturedAdd.get().getCountryId());
        assertNull(capturedAdd.get().getDefaultCurrencyId());
        mockMvc.perform(put("/test/customer").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"1001\",\"version\":1,\"countryId\":\"2\",\"defaultCurrencyId\":\"5\"}"))
                .andExpect(jsonPath("$.ok").value(true));
        assertNull(capturedUpdate.get().getCountryId());
        assertEquals(5L, capturedUpdate.get().getDefaultCurrencyId());

        // 新增、编辑按资源独立授权，地址行的内容和默认标志另由业务事务逐列核验。
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                grant("customer", "name", true, true),
                grant("customer", "mainCategories", true, true),
                grant("customerCreate", "addresses", true, true),
                grant("customerCreate", "shippingAddress", true, true)
        )));
        mockMvc.perform(post("/test/customer").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"地址权限","addresses":[{"shippingAddress":"西门"}],"mainCategories":["A"]}
                                """))
                .andExpect(jsonPath("$.ok").value(true));
        assertNull(capturedAdd.get().getMainCategories());
        assertEquals("西门", capturedAdd.get().getAddresses().get(0).getShippingAddress());
        mockMvc.perform(put("/test/customer").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"id":"1001","version":1,"addresses":[],"mainCategories":["A"]}
                                """))
                .andExpect(jsonPath("$.ok").value(true));
        assertNull(capturedUpdate.get().getAddresses());
        assertEquals(List.of("A"), capturedUpdate.get().getMainCategories());

        // 4. 编辑提交未知或暂缓字段返回 30001
        mockMvc.perform(put("/test/customer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"1001\",\"version\":1,\"unknownWarehouseId\":\"88\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(UserErrorCode.PARAM_ERROR.getCode()));
    }

    /**
     * 验证普通导出与多语言导出按字段查看权裁剪表头与单元格，无可见列时返回 30005 且不写响应流。
     *
     * <p>执行流程：步骤一 -> 无任何字段查看权时导出抛 30005 ->
     * 步骤二 -> 仅授 code 与 nameTw 查看权导出多语言，核验工作簿仅含 2 列。</p>
     *
     * @throws Exception 导出或读取工作簿失败时抛出
     */
    @Test
    void prunesExportColumnsByFieldViewPermissionAndRejectsZeroVisibleColumns() throws Exception {
        RequestUtil.setRequestUser(stubUser(102L, false));
        RequestUtil.setSessionVerifier(() -> { });

        CustomerExcelVO excelRow = new CustomerExcelVO();
        excelRow.setCode("CU001");
        excelRow.setName("演示客户");

        // 1. 无可见列直接返回 30005 且未写入响应内容
        RequestUtil.setPermissionSource(() -> permissionOf(List.of()));
        MockHttpServletResponse deniedResp = new MockHttpServletResponse();
        BusinessException ex = assertThrows(BusinessException.class,
                () -> ExcelUtil.exportExcelWithAutoWidth(deniedResp, "customer.xlsx", "客户档案",
                        CustomerExcelVO.class, List.of(excelRow)));
        assertEquals(UserErrorCode.NO_PERMISSION, ex.getErrorCode());
        assertEquals(0, deniedResp.getContentAsByteArray().length);

        // 只可读仓库名称时，按列导出的表头和内容均不含编码。
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(grant("customer", "warehouseId", true, false))));
        excelRow.setWarehouseName("华东成品仓");
        excelRow.setWarehouseCode("WH001");
        MockHttpServletResponse warehouseResp = new MockHttpServletResponse();
        ExcelUtil.exportExcelWithAutoWidth(warehouseResp, "customer.xlsx", "客户档案",
                CustomerExcelVO.class, List.of(excelRow), List.of("warehouseName"));
        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(warehouseResp.getContentAsByteArray()))) {
            Sheet sheet = workbook.getSheetAt(0);
            assertEquals(1, sheet.getRow(0).getPhysicalNumberOfCells());
            assertEquals("仓库名称", sheet.getRow(0).getCell(0).getStringCellValue());
            assertEquals("华东成品仓", sheet.getRow(1).getCell(0).getStringCellValue());
        }

        // 2. 仅授 code 与 nameTw 查看权时多语言导出工作簿精确只含 2 列
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                grant(CustomerStatusEnum.RESOURCE_CUSTOMER, "code", true, false),
                grant(CustomerStatusEnum.RESOURCE_CUSTOMER, "nameTw", true, false)
        )));
        CustomerTranslationExcelVO transRow = new CustomerTranslationExcelVO();
        transRow.setCode("CU001");
        transRow.setName("演示客户");
        transRow.setNameTw("演示客戶");
        transRow.setNameEn("Demo");

        MockHttpServletResponse okResp = new MockHttpServletResponse();
        ExcelUtil.exportExcelWithAutoWidth(okResp, "customer_i18n.xlsx", "客户多语言",
                CustomerTranslationExcelVO.class, List.of(transRow));
        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(okResp.getContentAsByteArray()))) {
            Sheet sheet = workbook.getSheetAt(0);
            Row header = sheet.getRow(0);
            List<String> headers = new ArrayList<>();
            header.forEach(cell -> headers.add(cell.getStringCellValue()));
            assertEquals(List.of("编码", "繁体中文"), headers);
            assertEquals("CU001", sheet.getRow(1).getCell(0).getStringCellValue());
            assertEquals("演示客戶", sheet.getRow(1).getCell(1).getStringCellValue());
        }
    }

    /** 构造挂载生产 FieldAccess 的主 ObjectMapper。 */
    private static ObjectMapper buildPrimaryMapper(FieldAccess access) {
        JsonConfig config = new JsonConfig();
        ReflectionTestUtils.setField(config, "fieldAccess", access);
        Jackson2ObjectMapperBuilder builder = new Jackson2ObjectMapperBuilder();
        config.customizer().customize(builder);
        return builder.build();
    }

    /** 构造单条字段授权项。 */
    private static UserPermission.FieldGrant grant(String resource, String field, boolean view, boolean edit) {
        return new UserPermission.FieldGrant(resource, field, view, edit);
    }

    /** 构造包含指定字段权限列表的权限载体。 */
    private static UserPermission permissionOf(List<UserPermission.FieldGrant> fields) {
        UserPermission permission = new UserPermission();
        permission.setFieldPermissions(fields);
        return permission;
    }

    /** 构造轻量测试登录用户。 */
    private static RequestUser stubUser(Long userId, boolean admin) {
        return new RequestUser() {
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
                return "tester-" + userId;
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

    @Test
    void shippingAddressVisibilityRequiresBothParentAndChildGrants() throws Exception {
        ObjectMapper mapper = buildPrimaryMapper(fieldAccess);
        RequestUtil.setRequestUser(stubUser(100L, false));
        var detail = new CustomerArchiveVO();
        var item = new com.diluxue.diplus.boot.module.business.customer.domain.vo.CustomerAddressVO();
        item.setId(1933058779095904256L);
        item.setShippingAddress("西门");
        item.setPreferred(true);
        detail.setAddresses(List.of(item));
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(grant("customer", "shippingAddress", true, false))));
        assertFalse(mapper.readTree(mapper.writeValueAsBytes(detail)).has("addresses"));
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                grant("customer", "addresses", true, false),
                grant("customer", "shippingAddress", true, false))));
        var row = mapper.readTree(mapper.writeValueAsBytes(detail)).get("addresses").get(0);
        assertEquals("1933058779095904256", row.get("id").asText());
        assertEquals("西门", row.get("shippingAddress").asText());
        assertFalse(row.has("preferred"));
    }

    @Test
    void auditExcludesShippingAddressesAndRowValuesWithoutChangingBusinessData() {
        var sanitizer = new AuditContentSanitizer(new LegacyJsonConfig().legacyJsonMapper());
        var privateAddress = "测试地址不可记录";
        var dynamic = java.util.Map.of("shipping", List.of("测试动态值不可记录"));
        var row = new CustomerAddressUpdateDTO();
        row.setShippingAddress(privateAddress);
        row.setRowExtensions(dynamic);
        var add = new CustomerArchiveAddDTO();
        add.setCode("CU-LOG");
        add.setAddresses(List.of(row));
        var update = new CustomerArchiveUpdateDTO();
        update.setCode("CU-LOG");
        update.setAddresses(List.of(row));
        var item = new CustomerAddressVO();
        item.setShippingAddress(privateAddress);
        item.setRowExtensions(dynamic);
        var detail = new CustomerArchiveVO();
        detail.setCode("CU-LOG");
        detail.setAddresses(List.of(item));
        detail.setExtensions(dynamic);
        var imported = new CustomerImportDTO();
        imported.setShippingAddress(privateAddress);
        var export = new CustomerExcelVO();
        export.setShippingAddress(privateAddress);
        export.setDeliveryAddress(privateAddress);

        for (Object parent : List.of(add, update, detail)) {
            String log = sanitizer.sanitize(parent);
            assertTrue(log.contains("CU-LOG"));
            assertFalse(log.contains("addresses"));
            assertFalse(log.contains("不可记录"));
        }
        for (Object nested : List.of(row, item, imported, export)) {
            String log = sanitizer.sanitize(nested);
            assertFalse(log.contains("shippingAddress"));
            assertFalse(log.contains("rowExtensions"));
            assertFalse(log.contains("不可记录"));
        }
        assertEquals(privateAddress, row.getShippingAddress());
        assertEquals(dynamic, item.getRowExtensions());
    }

    /** MockMvc 专用测试控制器，仅承接参数绑定结果校验。 */
    @RestController
    private static final class TestCustomerController {

        private final AtomicReference<CustomerArchiveAddDTO> capturedAdd;
        private final AtomicReference<CustomerArchiveUpdateDTO> capturedUpdate;

        private TestCustomerController(AtomicReference<CustomerArchiveAddDTO> capturedAdd,
                                       AtomicReference<CustomerArchiveUpdateDTO> capturedUpdate) {
            this.capturedAdd = capturedAdd;
            this.capturedUpdate = capturedUpdate;
        }

        @PostMapping("/test/customer")
        public ResponseDTO<Void> add(@Valid @RequestBody CustomerArchiveAddDTO dto) {
            capturedAdd.set(dto);
            return ResponseDTO.ok();
        }

        @PutMapping("/test/customer")
        public ResponseDTO<Void> update(@Valid @RequestBody CustomerArchiveUpdateDTO dto) {
            capturedUpdate.set(dto);
            return ResponseDTO.ok();
        }
    }

    @Test
    void customerImportConfigurationMatchesTheExtendedTemplate() {
        var columns = com.diluxue.diplus.boot.module.business.customer.service.impl.CustomerArchiveServiceImpl.IMPORT_COLUMNS;
        assertEquals(29, columns.size());
        assertEquals(List.of("所属国家地区", "默认币种", "默认仓库", "凭证科目", "主营分类", "收货地址明细", "默认收货行号"),
                columns.subList(22, 29));
    }
}
