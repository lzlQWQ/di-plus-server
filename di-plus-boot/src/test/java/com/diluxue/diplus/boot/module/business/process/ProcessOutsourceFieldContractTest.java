package com.diluxue.diplus.boot.module.business.process;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.json.serializer.LongJsonSerializer;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldRequestAdvice;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.boot.module.business.partner.factory.constant.PartnerFactoryEnum;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.vo.PartnerFactoryExcelVO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.vo.PartnerFactoryVO;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import com.diluxue.diplus.boot.module.business.process.outsource.controller.admin.ProcessOutsourceController;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.dto.ProcessOutsourceAddDTO;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.dto.ProcessOutsourceUpdateDTO;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.vo.ProcessOutsourceExcelVO;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.vo.ProcessOutsourceLogVO;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.vo.ProcessOutsourceVO;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.module.SimpleModule;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 外发工序与加工厂 B06 字段级权限生产契约测试。
 *
 * <p>直接复用生产 {@link MvcConfig#fieldAccess()} 验证全量注册零冲突，
 * 覆盖 {@code processOutsource} 25 项字段目录、序列化裁剪、跨端字符串格式、请求体过滤、
 * 受控导出裁列以及 {@code partnerFactory.processIds} / {@code processNames} 跨资源授权契约。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
class ProcessOutsourceFieldContractTest {

    /** 测试操作人主键。 */
    private static final long OPERATOR_ID = 1001L;

    /** 超出 JS 安全整数边界的雪花主键样本。 */
    private static final long SNOWFLAKE_ID = 3933058779095908888L;

    /** 生产字段权限注册表实例，直接复用 MvcConfig.fieldAccess() 验证启动期零冲突装配。 */
    private final FieldAccess fieldAccess = MvcConfig.fieldAccess();

    /**
     * 清理当前线程上下文，防止用例间权限状态串扰。
     *
     * <p>执行流程：步骤一 -> 调用 RequestUtil.remove() 清理用户与权限上下文。</p>
     */
    @AfterEach
    void tearDown() {
        RequestUtil.remove();
    }

    /**
     * 验证 MvcConfig.fieldAccess() 零冲突注册全部 5 个外发工序受控模型及加工厂 B06 扩展字段目录。
     *
     * <p>执行流程：步骤一 -> 校验 5 个外发工序受控模型全部已注册 ->
     * 步骤二 -> 核对 processOutsource 共 25 项定义（21 可写 + 4 审计只读） ->
     * 步骤三 -> 核对 partnerFactory.processIds 已登记且允许授予修改权。</p>
     */
    @Test
    void registersAllOutsourceModelsAndPartnerFactoryProcessIdsWithoutConflict() {
        List<Class<?>> expectedModels = List.of(
                ProcessOutsourceVO.class,
                ProcessOutsourceAddDTO.class,
                ProcessOutsourceUpdateDTO.class,
                ProcessOutsourceExcelVO.class,
                ProcessOutsourceLogVO.class
        );
        for (Class<?> type : expectedModels) {
            assertTrue(fieldAccess.isRegistered(type), "缺少外发工序受控模型注册：" + type.getSimpleName());
        }

        List<FieldAccess.Definition> outsourceDefs = fieldAccess.catalog().stream()
                .filter(def -> ProcessEnums.RESOURCE_PROCESS_OUTSOURCE.equals(def.resourceCode()))
                .toList();
        // 21 项开放业务字段（editable=true）+ 4 项审计字段（editable=false）= 25 项
        assertEquals(25, outsourceDefs.size());

        Map<String, FieldAccess.Definition> byCode = outsourceDefs.stream()
                .collect(Collectors.toMap(FieldAccess.Definition::fieldCode, item -> item));
        List<String> editableFields = List.of(
                "outsourceType", "code", "name", "factoryTypeId", "sendType", "price",
                "businessType", "specialProcessType", "groupIds", "operationIds",
                "status", "isOutsourceCut", "isWholeSew", "isWholeOutsource",
                "backBySecondCard", "isOutsourcingIn", "isScanInFilter",
                "defaultQuote", "defaultItemQuote", "defaultOrderQuote", "remark"
        );
        for (String field : editableFields) {
            FieldAccess.Definition def = byCode.get(field);
            assertNotNull(def, "缺少外发工序可写字段定义：" + field);
            assertTrue(def.editable(), "字段应允许授改：" + field);
        }
        List<String> readOnlyFields = List.of("createBy", "createTime", "updateBy", "updateTime");
        for (String field : readOnlyFields) {
            FieldAccess.Definition def = byCode.get(field);
            assertNotNull(def, "缺少外发工序只读审计字段定义：" + field);
            assertFalse(def.editable(), "审计字段应只读：" + field);
        }

        // 核对加工厂 B06 扩展字段 processIds 已登记且可改
        FieldAccess.Definition factoryProcessDef = fieldAccess.definition(
                PartnerFactoryEnum.RESOURCE_FACTORY, "processIds");
        assertNotNull(factoryProcessDef);
        assertEquals("外发工序", factoryProcessDef.fieldName());
        assertTrue(factoryProcessDef.editable());
    }

    /**
     * 验证外发工序与加工厂 B06 在无权、只读、可改账号下的序列化省略、请求过滤与受控导出裁列。
     *
     * <p>执行流程：步骤一 -> 部分查看权账号序列化 ProcessOutsourceVO 与 PartnerFactoryVO，验证无权键彻底省略、长整型/金额转字符串 ->
     * 步骤二 -> FieldRequestAdvice 验证新增缺必填修改权报 30005、编辑越权夹带自动剥离 ->
     * 步骤三 -> ExcelUtil 验证 ProcessOutsourceExcelVO 与 PartnerFactoryExcelVO 按可见列裁剪，无可见列抛 30005。</p>
     */
    @Test
    void enforcesSerializationRequestFilteringAndControlledExportForOutsourceAndFactoryB06() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        SimpleModule customModule = new SimpleModule();
        customModule.addSerializer(Long.class, LongJsonSerializer.INSTANCE);
        customModule.addSerializer(BigDecimal.class, ToStringSerializer.instance);
        mapper.registerModule(customModule);
        mapper.registerModule(FieldAccess.jacksonModule(() -> fieldAccess));

        // 1. 外发工序序列化裁剪：仅授 code、name、price 查看权，省略 remark、status 与无权跨资源关联名称
        setCurrentUser(OPERATOR_ID, false, List.of(ProcessEnums.PERM_OUTSOURCE_QUERY), List.of(
                grant(ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, "code", true, false),
                grant(ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, "name", true, false),
                grant(ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, "price", true, false)
        ));
        ProcessOutsourceVO vo = new ProcessOutsourceVO();
        vo.setId(SNOWFLAKE_ID);
        vo.setVersion(2);
        vo.setCode("001");
        vo.setAutoCode(0);
        vo.setName("水洗加工");
        vo.setPrice(new BigDecimal("12.3450"));
        vo.setRemark("受控备注");
        vo.setStatus(1);
        vo.setGroupNames(List.of("裁剪组"));

        JsonNode outsourceTree = mapper.readTree(mapper.writeValueAsString(vo));
        assertEquals(String.valueOf(SNOWFLAKE_ID), outsourceTree.get("id").asText());
        assertEquals("001", outsourceTree.get("code").asText());
        assertEquals(0, outsourceTree.get("autoCode").asInt());
        assertEquals("水洗加工", outsourceTree.get("name").asText());
        assertEquals("12.3450", outsourceTree.get("price").asText());
        assertFalse(outsourceTree.has("remark"));
        assertFalse(outsourceTree.has("status"));
        assertFalse(outsourceTree.has("groupNames"));

        // 2. 加工厂 B06 序列化裁剪：有 partnerFactory.processIds 但无 processOutsource.name 时仅留 processIds、省略 processNames
        setCurrentUser(OPERATOR_ID, false, List.of("partner:factory:query"), List.of(
                grant(PartnerFactoryEnum.RESOURCE_FACTORY, "processIds", true, false)
        ));
        PartnerFactoryVO factoryVo = new PartnerFactoryVO();
        factoryVo.setId(SNOWFLAKE_ID);
        factoryVo.setVersion(1);
        factoryVo.setExtensionVersion(1);
        factoryVo.setProcessIds(List.of(SNOWFLAKE_ID));
        factoryVo.setProcessNames(List.of("水洗加工"));
        JsonNode factoryTree = mapper.readTree(mapper.writeValueAsString(factoryVo));
        assertTrue(factoryTree.has("processIds"));
        assertEquals(String.valueOf(SNOWFLAKE_ID), factoryTree.get("processIds").get(0).asText());
        assertFalse(factoryTree.has("processNames"));

        // 3. FieldRequestAdvice：新增缺必填 name 修改权报 30005；编辑越权夹带 price 被静默剥离
        setCurrentUser(OPERATOR_ID, false, List.of(ProcessEnums.PERM_OUTSOURCE_CREATE, ProcessEnums.PERM_OUTSOURCE_UPDATE),
                List.of(
                        grant(ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, "outsourceType", true, true),
                        grant(ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, "remark", true, true)
                ));
        FieldRequestAdvice advice = new FieldRequestAdvice(fieldAccess, mapper);
        Method createMethod = ProcessOutsourceController.class.getMethod("create", ProcessOutsourceAddDTO.class);
        MethodParameter createParam = new MethodParameter(createMethod, 0);
        String createPayload = "{\"outsourceType\":2,\"name\":\"缺权新建\"}";
        BusinessException createNoPermEx = assertThrows(BusinessException.class, () -> advice.beforeBodyRead(
                new SimpleHttpInputMessage(createPayload),
                createParam,
                ProcessOutsourceAddDTO.class,
                MappingJackson2HttpMessageConverter.class));
        assertEquals(UserErrorCode.NO_PERMISSION.getCode(), createNoPermEx.getErrorCode().getCode());

        Method updateMethod = ProcessOutsourceController.class.getMethod("update", ProcessOutsourceUpdateDTO.class);
        MethodParameter updateParam = new MethodParameter(updateMethod, 0);
        String updatePayload = "{\"id\":\"" + SNOWFLAKE_ID + "\",\"version\":1,\"remark\":\"新备注\",\"price\":\"9.99\"}";
        HttpInputMessage filteredUpdate = advice.beforeBodyRead(
                new SimpleHttpInputMessage(updatePayload),
                updateParam,
                ProcessOutsourceUpdateDTO.class,
                MappingJackson2HttpMessageConverter.class);
        JsonNode filteredTree = mapper.readTree(filteredUpdate.getBody());
        assertEquals("新备注", filteredTree.get("remark").asText());
        assertFalse(filteredTree.has("price"));

        // 4. 受控 Excel 导出裁剪：仅导出授权列，无可见列抛 30005
        setCurrentUser(OPERATOR_ID, false, List.of(ProcessEnums.PERM_OUTSOURCE_EXPORT), List.of(
                grant(ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, "code", true, false),
                grant(ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, "name", true, false)
        ));
        ProcessOutsourceExcelVO excelRow = new ProcessOutsourceExcelVO();
        excelRow.setCode("001");
        excelRow.setName("烫画");
        excelRow.setRemark("隐藏备注");
        MockHttpServletResponse response = new MockHttpServletResponse();
        try (FieldAccess.Scope ignored = fieldAccess.activate()) {
            ExcelUtil.exportExcelWithAutoWidth(response, "外发工序.xlsx", "外发工序",
                    ProcessOutsourceExcelVO.class, List.of(excelRow));
        }
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(response.getContentAsByteArray()))) {
            Row header = wb.getSheetAt(0).getRow(0);
            assertEquals(2, header.getLastCellNum());
            assertEquals("编码", header.getCell(0).getStringCellValue());
            assertEquals("名称", header.getCell(1).getStringCellValue());
        }

        // 加工厂导出包含 processNames 且具备 partnerFactory.processIds 查看权时正常保留列
        setCurrentUser(OPERATOR_ID, false, List.of("partner:factory:export"), List.of(
                grant(PartnerFactoryEnum.RESOURCE_FACTORY, "processIds", true, false)
        ));
        PartnerFactoryExcelVO factoryExcel = new PartnerFactoryExcelVO();
        factoryExcel.setProcessNames("烫画、激光");
        MockHttpServletResponse factoryResp = new MockHttpServletResponse();
        try (FieldAccess.Scope ignored = fieldAccess.activate()) {
            ExcelUtil.exportExcel(factoryResp, "加工厂.xlsx", PartnerFactoryExcelVO.class,
                    List.of(factoryExcel), List.of("processNames"));
        }
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(factoryResp.getContentAsByteArray()))) {
            Row header = wb.getSheetAt(0).getRow(0);
            assertEquals(1, header.getLastCellNum());
            assertEquals("外发工序", header.getCell(0).getStringCellValue());
            assertEquals("烫画、激光", wb.getSheetAt(0).getRow(1).getCell(0).getStringCellValue());
        }

        // 零可见列导出必须直接抛 30005
        setCurrentUser(OPERATOR_ID, false, List.of(ProcessEnums.PERM_OUTSOURCE_EXPORT), List.of());
        try (FieldAccess.Scope ignored = fieldAccess.activate()) {
            BusinessException zeroColEx = assertThrows(BusinessException.class, () ->
                    ExcelUtil.exportExcelWithAutoWidth(new MockHttpServletResponse(), "外发工序.xlsx", "外发工序",
                            ProcessOutsourceExcelVO.class, List.of(excelRow)));
            assertEquals(UserErrorCode.NO_PERMISSION.getCode(), zeroColEx.getErrorCode().getCode());
        }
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

    /** 构造请求体输入消息替身，供 FieldRequestAdvice 离线验证使用。 */
    private static final class SimpleHttpInputMessage implements HttpInputMessage {

        /** 原始请求 JSON 字节数组。 */
        private final byte[] body;

        /** 请求头对象。 */
        private final HttpHeaders headers = new HttpHeaders();

        private SimpleHttpInputMessage(String json) {
            this.body = json.getBytes(StandardCharsets.UTF_8);
        }

        @Override
        public InputStream getBody() {
            return new ByteArrayInputStream(body);
        }

        @Override
        public HttpHeaders getHeaders() {
            return headers;
        }
    }

    /** 测试认证用户替身。 */
    private record StubRequestUser(long userId, boolean admin) implements RequestUser {

        @Override
        public Long getId() {
            return userId;
        }

        @Override
        public String getUserName() {
            return "契约测试员";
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
