package com.diluxue.diplus.boot.module.business.material.control;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.SystemEnvironment;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.SystemEnvironmentEnum;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.config.JsonConfig;
import com.diluxue.diplus.base.handler.GlobalExceptionHandler;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.boot.module.business.material.control.constant.MaterialOverageControlEnums;
import com.diluxue.diplus.boot.module.business.material.control.controller.admin.MaterialOverageControlController;
import com.diluxue.diplus.boot.module.business.material.control.domain.dto.MaterialOverageControlActionDTO;
import com.diluxue.diplus.boot.module.business.material.control.domain.dto.MaterialOverageControlBatchSaveDTO;
import com.diluxue.diplus.boot.module.business.material.control.domain.dto.MaterialOverageControlRowDTO;
import com.diluxue.diplus.boot.module.business.material.control.domain.dto.query.MaterialOverageControlQueryDTO;
import com.diluxue.diplus.boot.module.business.material.control.domain.dto.query.MaterialOverageSupplierQueryDTO;
import com.diluxue.diplus.boot.module.business.material.control.domain.vo.MaterialOverageControlExcelVO;
import com.diluxue.diplus.boot.module.business.material.control.domain.vo.MaterialOverageControlSupplierVO;
import com.diluxue.diplus.boot.module.business.material.control.domain.vo.MaterialOverageControlVO;
import com.diluxue.diplus.boot.module.business.material.control.service.MaterialOverageControlImporter;
import com.diluxue.diplus.boot.module.business.material.control.service.MaterialOverageControlService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 物料超数控制字段权限生产契约、JSON 字符串序列化、Jackson 行提交跟踪及控制器注解测试。
 *
 * @author lzl
 * @since 2026/12/24
 */
class MaterialOverageControlFieldContractTest {

    /** 生产字段权限注册表实例。 */
    private final FieldAccess fieldAccess = MvcConfig.fieldAccess();

    /** 每次测试结束后清理线程请求上下文。 */
    @AfterEach
    void tearDown() {
        RequestUtil.remove();
    }

    /**
     * 验证 materialControl 在 MvcConfig.fieldAccess() 注册零冲突且可改/只读字段目录精确对齐技术方案。
     *
     * <p>执行流程：步骤一 -> 过滤 materialControl 全部字段定义 ->
     * 步骤二 -> 断言总数 22 项（15 可改 + 7 只读）且 id/version 不入目录。</p>
     */
    @Test
    void registersMaterialControlResourceWithExactCatalogCounts() {
        List<FieldAccess.Definition> definitions = fieldAccess.catalog().stream()
                .filter(d -> MaterialOverageControlEnums.RESOURCE_MATERIAL_CONTROL.equals(d.resourceCode()))
                .toList();
        assertEquals(22, definitions.size(), "materialControl 应包含 15 可改 + 7 只读共 22 项字段");

        Set<String> editableFields = definitions.stream()
                .filter(FieldAccess.Definition::editable)
                .map(FieldAccess.Definition::fieldCode)
                .collect(Collectors.toSet());
        Set<String> readonlyFields = definitions.stream()
                .filter(d -> !d.editable())
                .map(FieldAccess.Definition::fieldCode)
                .collect(Collectors.toSet());

        assertEquals(Set.of(
                "billType", "providerId", "mateType", "materialId", "categoryId",
                "dataType", "superNumberType", "sortOrder", "minQty", "maxQty",
                "controlType", "overRate", "overQty", "overLimit", "remark"
        ), editableFields);
        assertEquals(Set.of(
                "checkState", "checkBy", "checkTime",
                "createBy", "createTime", "updateBy", "updateTime"
        ), readonlyFields);
        assertFalse(editableFields.contains("id"));
        assertFalse(editableFields.contains("version"));
    }

    /**
     * 验证主 ObjectMapper 下的字段整键省略、Long/BigDecimal 字符串序列化及跨资源查看权隔离。
     *
     * <p>执行流程：步骤一 -> 构造生产主 ObjectMapper 并绑定受限普通用户 ->
     * 步骤二 -> 序列化规则主视图与供应商摘要视图，断言无权字段整键省略、数值以字符串输出。</p>
     *
     * @throws Exception JSON 序列化失败时抛出
     */
    @Test
    void enforcesFieldOmissionStringSerializationAndCrossResourceIsolation() throws Exception {
        ObjectMapper mapper = buildPrimaryMapper(fieldAccess);
        bindNormalUser(List.of(
                grant("partnerSupplier", "code", true, false),
                grant("materialCategory", "name", true, false),
                grant(MaterialOverageControlEnums.RESOURCE_MATERIAL_CONTROL, "billType", true, false),
                grant(MaterialOverageControlEnums.RESOURCE_MATERIAL_CONTROL, "providerId", true, false),
                grant(MaterialOverageControlEnums.RESOURCE_MATERIAL_CONTROL, "minQty", true, false),
                grant(MaterialOverageControlEnums.RESOURCE_MATERIAL_CONTROL, "maxQty", true, false),
                grant(MaterialOverageControlEnums.RESOURCE_MATERIAL_CONTROL, "overQty", true, false),
                grant(MaterialOverageControlEnums.RESOURCE_MATERIAL_CONTROL, "checkState", true, false),
                grant(MaterialOverageControlEnums.RESOURCE_MATERIAL_CONTROL, "checkBy", true, false)
        ));

        MaterialOverageControlVO vo = new MaterialOverageControlVO();
        vo.setId(9007199254740993L);
        vo.setVersion(2);
        vo.setBillType(1);
        vo.setProviderId(9007199254740995L);
        vo.setProviderCode("SUP001");
        vo.setProviderName("应被省略的供应商名");
        vo.setMaterialId(8001L);
        vo.setMaterialCode("FAB001");
        vo.setCategoryId(7001L);
        vo.setCategoryCode("CAT001");
        vo.setCategoryName("棉布分类");
        vo.setMinQty(new BigDecimal("10.5000"));
        vo.setMaxQty(new BigDecimal("100.0000"));
        vo.setOverQty(new BigDecimal("5.2500"));
        vo.setOverLimit(new BigDecimal("20.0000"));
        vo.setRemark("隐藏备注");
        vo.setCheckState(1);
        vo.setCheckBy(null);
        vo.setCheckByName("审核员甲");
        vo.setCheckTime(LocalDateTime.of(2026, 12, 24, 10, 0, 0));

        JsonNode node = mapper.readTree(mapper.writeValueAsString(vo));
        assertEquals("9007199254740993", node.get("id").asText());
        assertEquals("9007199254740995", node.get("providerId").asText());
        assertEquals("SUP001", node.get("providerCode").asText());
        assertFalse(node.has("providerName"), "未授 partnerSupplier.name 时应整键省略");
        assertFalse(node.has("materialId"), "未授 materialControl.materialId 时应整键省略");
        assertFalse(node.has("materialCode"), "未授 materialControl.materialId 时应整键省略");
        assertFalse(node.has("categoryCode"), "未授 materialCategory.code 时应整键省略");
        assertEquals("棉布分类", node.get("categoryName").asText());
        assertTrue(node.get("minQty").isTextual(), "BigDecimal 必须序列化为字符串");
        assertEquals("10.5000", node.get("minQty").asText());
        assertEquals("100.0000", node.get("maxQty").asText());
        assertEquals("5.2500", node.get("overQty").asText());
        assertFalse(node.has("overLimit"), "未授 overLimit 查看权时应整键省略");
        assertFalse(node.has("remark"), "未授 remark 查看权时应整键省略");
        assertEquals(1, node.get("checkState").asInt());
        assertEquals("审核员甲", node.get("checkByName").asText());
        assertFalse(node.has("checkBy"), "列表清空 checkBy 后应整键省略");
        assertFalse(node.has("checkTime"), "未授 checkTime 查看权时应整键省略");

        MaterialOverageControlSupplierVO supplierVO = new MaterialOverageControlSupplierVO();
        supplierVO.setId(9007199254740995L);
        supplierVO.setCode("SUP001");
        supplierVO.setName("应被省略的供应商名");
        supplierVO.setStatus(1);
        JsonNode supplierNode = mapper.readTree(mapper.writeValueAsString(supplierVO));
        assertEquals("9007199254740995", supplierNode.get("id").asText());
        assertEquals("SUP001", supplierNode.get("code").asText());
        assertFalse(supplierNode.has("name"));
        assertFalse(supplierNode.has("status"));
    }

    /**
     * 验证真实 Jackson + MockMvc 绑定 MaterialOverageControlBatchSaveDTO 时的 submittedFields 精确跟踪能力。
     *
     * <p>执行流程：步骤一 -> 经真实 MockMvc 发送包含省略字段、显式 null 与有效 0 值的 JSON 请求 ->
     * 步骤二 -> 断言反序列化后的行对象准确区分未提交、显式清空与 0 值。</p>
     *
     * @throws Exception MockMvc 执行失败时抛出
     */
    @Test
    void tracksSubmittedFieldsAccuratelyThroughRealJacksonBinding() throws Exception {
        ObjectMapper mapper = buildPrimaryMapper(fieldAccess);
        AtomicReference<MaterialOverageControlBatchSaveDTO> captured = new AtomicReference<>();
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new CaptureController(captured))
                .setMessageConverters(new MappingJackson2HttpMessageConverter(mapper))
                .build();

        String payload = """
                {
                  "billType": 1,
                  "mateType": 1,
                  "providerId": "1001",
                  "rows": [
                    {
                      "id": "5001",
                      "version": 3,
                      "minQty": "0",
                      "maxQty": null,
                      "overLimit": null,
                      "remark": ""
                    }
                  ]
                }
                """;
        mockMvc.perform(put("/test/capture-overage")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk());

        MaterialOverageControlBatchSaveDTO dto = captured.get();
        assertNotNull(dto);
        assertEquals(1, dto.getRows().size());
        MaterialOverageControlRowDTO row = dto.getRows().get(0);
        assertEquals(5001L, row.getId());
        assertEquals(3, row.getVersion());
        assertTrue(row.isSubmitted("minQty"));
        assertEquals(0, BigDecimal.ZERO.compareTo(row.getMinQty()));
        assertTrue(row.isSubmitted("maxQty"));
        assertNull(row.getMaxQty());
        assertTrue(row.isSubmitted("overLimit"));
        assertNull(row.getOverLimit());
        assertTrue(row.isSubmitted("remark"));
        assertEquals("", row.getRemark());
        assertFalse(row.isSubmitted("controlType"));
        assertFalse(row.isSubmitted("overQty"));
        assertFalse(row.isSubmitted("overRate"));
    }

    /**
     * 验证 MaterialOverageControlController 全部 11 端点的权限码、防重复提交与操作审计注解契约。
     *
     * <p>执行流程：步骤一 -> 反射检查类级 @OperateLog 与全部 11 方法的 @SaCheckPermission / @RepeatSubmit 注解。</p>
     *
     * @throws NoSuchMethodException 控制器方法缺失时失败
     */
    @Test
    void controllerEndpointsEnforcePermissionsRepeatSubmitAndOperateLog() throws NoSuchMethodException {
        assertNotNull(MaterialOverageControlController.class.getAnnotation(OperateLog.class));

        Method supplierPage = MaterialOverageControlController.class
                .getMethod("querySupplierPage", MaterialOverageSupplierQueryDTO.class);
        SaCheckPermission supplierPerm = supplierPage.getAnnotation(SaCheckPermission.class);
        assertNotNull(supplierPerm);
        assertEquals(SaMode.AND, supplierPerm.mode());
        assertArrayEquals(new String[]{MaterialOverageControlEnums.PERM_QUERY, "partner:supplier:query"}, supplierPerm.value());

        Method page = MaterialOverageControlController.class
                .getMethod("queryPage", MaterialOverageControlQueryDTO.class);
        assertArrayEquals(new String[]{MaterialOverageControlEnums.PERM_QUERY},
                page.getAnnotation(SaCheckPermission.class).value());

        Method batchSave = MaterialOverageControlController.class
                .getMethod("batchSave", MaterialOverageControlBatchSaveDTO.class);
        SaCheckPermission batchPerm = batchSave.getAnnotation(SaCheckPermission.class);
        assertEquals(SaMode.OR, batchPerm.mode());
        assertArrayEquals(new String[]{MaterialOverageControlEnums.PERM_CREATE, MaterialOverageControlEnums.PERM_UPDATE},
                batchPerm.value());
        assertNotNull(batchSave.getAnnotation(RepeatSubmit.class));

        Method delete = MaterialOverageControlController.class
                .getMethod("delete", MaterialOverageControlActionDTO.class);
        assertArrayEquals(new String[]{MaterialOverageControlEnums.PERM_DELETE},
                delete.getAnnotation(SaCheckPermission.class).value());
        assertNotNull(delete.getAnnotation(RepeatSubmit.class));

        Method audit = MaterialOverageControlController.class
                .getMethod("updateAudit", MaterialOverageControlActionDTO.class);
        assertArrayEquals(new String[]{MaterialOverageControlEnums.PERM_AUDIT},
                audit.getAnnotation(SaCheckPermission.class).value());
        assertNotNull(audit.getAnnotation(RepeatSubmit.class));

        Method unaudit = MaterialOverageControlController.class
                .getMethod("updateUnaudit", MaterialOverageControlActionDTO.class);
        assertArrayEquals(new String[]{MaterialOverageControlEnums.PERM_UNAUDIT},
                unaudit.getAnnotation(SaCheckPermission.class).value());
        assertNotNull(unaudit.getAnnotation(RepeatSubmit.class));

        Method template = MaterialOverageControlController.class
                .getMethod("downloadImportTemplate", HttpServletResponse.class);
        assertArrayEquals(new String[]{MaterialOverageControlEnums.PERM_IMPORT},
                template.getAnnotation(SaCheckPermission.class).value());

        Method importExcel = MaterialOverageControlController.class
                .getMethod("importExcel", MultipartFile.class);
        assertArrayEquals(new String[]{MaterialOverageControlEnums.PERM_IMPORT},
                importExcel.getAnnotation(SaCheckPermission.class).value());
        assertNotNull(importExcel.getAnnotation(RepeatSubmit.class));

        Method importRows = MaterialOverageControlController.class
                .getMethod("importRows", ExcelImportRequestDTO.class);
        assertArrayEquals(new String[]{MaterialOverageControlEnums.PERM_IMPORT},
                importRows.getAnnotation(SaCheckPermission.class).value());
        assertNotNull(importRows.getAnnotation(RepeatSubmit.class));

        Method exportExcel = MaterialOverageControlController.class
                .getMethod("exportExcel", MaterialOverageControlQueryDTO.class, HttpServletResponse.class);
        assertArrayEquals(new String[]{MaterialOverageControlEnums.PERM_EXPORT},
                exportExcel.getAnnotation(SaCheckPermission.class).value());

        Method logs = MaterialOverageControlController.class
                .getMethod("queryLogs", Long.class, DataChangeLogQueryDTO.class);
        assertArrayEquals(new String[]{MaterialOverageControlEnums.PERM_LOG_QUERY},
                logs.getAnnotation(SaCheckPermission.class).value());
    }

    /**
     * 验证物料超数控制导出端点不传分页参数可通过校验并导出，同时保留必填控制主体、枚举/边界筛选及分页端点的默认分页校验。
     *
     * <p>执行流程：步骤一 -> 装配含真实 MaterialOverageControlController、全局异常处理与 Bean 校验器的 MockMvc ->
     * 步骤二 -> 验证 GET /admin/material/overage-control/exports?billType=2 不传分页参数成功导出工作簿 ->
     * 步骤三 -> 验证缺 billType、非法枚举、负数 providerId、超长 keyword 与非法 headerFilters 均返回 30001 ->
     * 步骤四 -> 验证 GET /admin/material/overage-control/page 缺分页参数仍返回 30001。</p>
     *
     * @throws Exception MockMvc 执行或响应校验失败时抛出
     */
    @Test
    void allowsExportWithoutPaginationWhileKeepingFilterAndPageValidation() throws Exception {
        // 构造生产一致的主序列化器与 Bean Validation 校验器
        ObjectMapper mapper = buildPrimaryMapper(fieldAccess);
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        // 模拟服务与导入器并返回单行导出样本，覆盖控制器校验与 ExcelUtil 输出主链路
        MaterialOverageControlService service = mock(MaterialOverageControlService.class);
        MaterialOverageControlImporter importer = mock(MaterialOverageControlImporter.class);
        MaterialOverageControlExcelVO excelRow = new MaterialOverageControlExcelVO();
        excelRow.setBillType("物料");
        excelRow.setRemark("常规超数规则");
        when(service.queryExportData(any())).thenReturn(List.of(excelRow));

        // 装配生产全局异常处理器，验证 30001 参数错误结构
        GlobalExceptionHandler exceptionHandler = new GlobalExceptionHandler();
        ReflectionTestUtils.setField(exceptionHandler, "systemEnvironment",
                new SystemEnvironment(false, "di-plus", SystemEnvironmentEnum.TEST));

        // 构建覆盖真实控制器的独立 MockMvc
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new MaterialOverageControlController(service, importer))
                .setControllerAdvice(exceptionHandler)
                .setMessageConverters(new MappingJackson2HttpMessageConverter(mapper))
                .setValidator(validator)
                .build();

        // 绑定具备基础可见列查看权的普通测试账号，避免 ExcelUtil 裁剪后无可见列
        bindNormalUser(List.of(
                grant(MaterialOverageControlEnums.RESOURCE_MATERIAL_CONTROL, "billType", true, false),
                grant(MaterialOverageControlEnums.RESOURCE_MATERIAL_CONTROL, "remark", true, false)
        ));

        // 1. 不传 pageNum / pageSize 调用 /exports 成功通过校验并输出 Excel 工作簿
        MvcResult exportResult = mockMvc.perform(get("/admin/material/overage-control/exports")
                        .param("billType", "2"))
                .andExpect(status().isOk())
                .andReturn();
        assertTrue(exportResult.getResponse().getContentAsByteArray().length > 0);
        verify(service).queryExportData(any());

        // 2. 验证导出端点在 PageParam.Filter 分组下未丢失必填与合法性校验
        mockMvc.perform(get("/admin/material/overage-control/exports"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(UserErrorCode.PARAM_ERROR.getCode()))
                .andExpect(jsonPath("$.msg", containsString("控制主体不能为空")));
        mockMvc.perform(get("/admin/material/overage-control/exports")
                        .param("billType", "9"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(UserErrorCode.PARAM_ERROR.getCode()))
                .andExpect(jsonPath("$.msg", containsString("控制主体取值不合法")));
        mockMvc.perform(get("/admin/material/overage-control/exports")
                        .param("billType", "1")
                        .param("providerId", "-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(UserErrorCode.PARAM_ERROR.getCode()))
                .andExpect(jsonPath("$.msg", containsString("供应商 ID 不能为负数")));
        mockMvc.perform(get("/admin/material/overage-control/exports")
                        .param("billType", "2")
                        .param("keyword", "K".repeat(101)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(UserErrorCode.PARAM_ERROR.getCode()))
                .andExpect(jsonPath("$.msg", containsString("关键词最多 100 字符")));
        mockMvc.perform(get("/admin/material/overage-control/exports")
                        .param("billType", "2")
                        .param("headerFilters[0].field", "")
                        .param("headerFilters[0].value", "abc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(UserErrorCode.PARAM_ERROR.getCode()));

        // 3. 验证分页端点 /page 不传分页参数依然强制触发 PageParam 默认非空校验
        mockMvc.perform(get("/admin/material/overage-control/page")
                        .param("billType", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(UserErrorCode.PARAM_ERROR.getCode()));

        // 释放校验器底层工厂资源
        validator.destroy();
    }

    /** 构造复用生产 JsonConfig 的主 ObjectMapper。 */
    private static ObjectMapper buildPrimaryMapper(FieldAccess access) {
        JsonConfig jsonConfig = new JsonConfig();
        ReflectionTestUtils.setField(jsonConfig, "fieldAccess", access);
        Jackson2ObjectMapperBuilder builder = new Jackson2ObjectMapperBuilder();
        jsonConfig.customizer().customize(builder);
        return builder.build();
    }

    /** 绑定普通测试账号与指定字段授权列表。 */
    private static void bindNormalUser(List<UserPermission.FieldGrant> grants) {
        RequestUtil.setRequestUser(new RequestUser() {
            @Override
            public Long getId() {
                return 100L;
            }

            @Override
            public UserTypeEnum getUserType() {
                return UserTypeEnum.ADMIN_USER;
            }

            @Override
            public String getUserName() {
                return "overage_tester";
            }

            @Override
            public Boolean getAdministratorFlag() {
                return false;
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
        UserPermission perm = new UserPermission();
        perm.setPermissionList(List.of());
        perm.setFieldPermissions(grants);
        RequestUtil.setPermissionSource(() -> perm);
        RequestUtil.setSessionVerifier(() -> { });
    }

    /** 构造单条字段授权项。 */
    private static UserPermission.FieldGrant grant(String resource, String field, boolean view, boolean edit) {
        return new UserPermission.FieldGrant(resource, field, view, edit);
    }

    /** 仅用于捕获真实 Jackson 绑定结果的轻量测试端点。 */
    @RestController
    static class CaptureController {
        private final AtomicReference<MaterialOverageControlBatchSaveDTO> captured;

        CaptureController(AtomicReference<MaterialOverageControlBatchSaveDTO> captured) {
            this.captured = captured;
        }

        @PutMapping("/test/capture-overage")
        ResponseDTO<Void> capture(@Valid @RequestBody MaterialOverageControlBatchSaveDTO body) {
            captured.set(body);
            return ResponseDTO.ok();
        }
    }
}
