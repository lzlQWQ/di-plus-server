package com.diluxue.diplus.boot.module.business.process;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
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
import com.diluxue.diplus.base.handler.GlobalExceptionHandler;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.boot.module.business.process.category.domain.dto.ProcessCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.process.category.domain.dto.ProcessCategoryMoveDTO;
import com.diluxue.diplus.boot.module.business.process.category.domain.dto.ProcessCategoryOrderMoveDTO;
import com.diluxue.diplus.boot.module.business.process.category.domain.dto.ProcessCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.process.category.service.impl.ProcessCategoryServiceImpl;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import com.diluxue.diplus.boot.module.business.process.group.dao.ProcessGroupDao;
import com.diluxue.diplus.boot.module.business.process.group.domain.dto.ProcessGroupAddDTO;
import com.diluxue.diplus.boot.module.business.process.group.domain.dto.ProcessGroupOrderMoveDTO;
import com.diluxue.diplus.boot.module.business.process.group.domain.dto.ProcessGroupUpdateDTO;
import com.diluxue.diplus.boot.module.business.process.group.domain.entity.ProcessGroupEntity;
import com.diluxue.diplus.boot.module.business.process.group.domain.vo.ProcessGroupExcelVO;
import com.diluxue.diplus.boot.module.business.process.group.domain.vo.ProcessGroupLogVO;
import com.diluxue.diplus.boot.module.business.process.group.domain.vo.ProcessGroupVO;
import com.diluxue.diplus.boot.module.business.process.group.service.impl.ProcessGroupServiceImpl;
import com.diluxue.diplus.boot.module.business.process.operation.domain.dto.ProcessOperationAddDTO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.dto.ProcessOperationBatchDTO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.dto.ProcessOperationImportDTO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.dto.ProcessOperationOrderMoveDTO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.dto.ProcessOperationUpdateDTO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.vo.ProcessOperationExcelVO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.vo.ProcessOperationPartItemVO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.vo.ProcessOperationVO;
import com.diluxue.diplus.boot.module.business.process.operation.service.impl.ProcessOperationServiceImpl;
import com.diluxue.diplus.boot.module.business.process.part.domain.dto.ProcessPartAddDTO;
import com.diluxue.diplus.boot.module.business.process.part.domain.dto.ProcessPartBatchDTO;
import com.diluxue.diplus.boot.module.business.process.part.domain.dto.ProcessPartImportDTO;
import com.diluxue.diplus.boot.module.business.process.part.domain.dto.ProcessPartMoveDTO;
import com.diluxue.diplus.boot.module.business.process.part.domain.dto.ProcessPartOrderMoveDTO;
import com.diluxue.diplus.boot.module.business.process.part.domain.dto.ProcessPartUpdateDTO;
import com.diluxue.diplus.boot.module.business.process.part.domain.vo.ProcessPartExcelVO;
import com.diluxue.diplus.boot.module.business.process.part.domain.vo.ProcessPartVO;
import com.diluxue.diplus.boot.module.business.process.part.service.impl.ProcessPartServiceImpl;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 工序组、工序分类、工序档案与部位档案全字段权限生产契约测试。
 *
 * <p>直接复用生产 {@link MvcConfig#fieldAccess()}、主 {@link ObjectMapper}、{@link FieldRequestAdvice}
 * 与 {@link ExcelUtil}，验证四套资源注册零冲突、目录计数准确、无权/只读/可改序列化省略、
 * 写过滤与未知字段拦截、专用动作缺字段改权拒绝、选项防泄露回退 ID 及受控导出列裁剪。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
class ProcessCoreFieldContractTest {

    /** 生产字段权限注册表实例。 */
    private final FieldAccess fieldAccess = MvcConfig.fieldAccess();

    /**
     * 预先初始化 MyBatis-Plus 实体 Lambda 缓存，供单测中的 lambdaQuery 调用使用。
     *
     * <p>执行流程：步骤一 -> 注册 ProcessGroupEntity TableInfo。</p>
     */
    @BeforeAll
    static void initTableInfo() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), ProcessGroupEntity.class);
    }

    /**
     * 每次测试结束后清理线程上下文，防止权限源串扰。
     *
     * <p>执行流程：步骤一 -> 调用 RequestUtil.remove 清理线程变量。</p>
     */
    @AfterEach
    void tearDown() {
        RequestUtil.remove();
    }

    /**
     * 验证四套工序领域资源在 MvcConfig.fieldAccess() 注册零冲突且可改/只读字段目录精确对齐设计。
     *
     * <p>执行流程：步骤一 -> 分别检索四套资源目录并断言总数及可改/只读计数 ->
     * 步骤二 -> 核对只读字段集合与 autoCode 不独立占目录项。</p>
     */
    @Test
    void registersFourProcessResourcesWithExactEditableAndReadOnlyCatalogs() {
        // 1. 工序组档案：17 项（13 可改 + 4 只读审计）
        assertCatalogCounts(ProcessEnums.RESOURCE_PROCESS_GROUP, 17, 13, 4,
                Set.of("createBy", "createTime", "updateBy", "updateTime"));
        // 2. 工序分类：14 项（10 可改 + 4 只读审计）
        assertCatalogCounts(ProcessEnums.RESOURCE_PROCESS_CATEGORY, 14, 10, 4,
                Set.of("createBy", "createTime", "updateBy", "updateTime"));
        // 3. 工序档案：55 项（47 可改 + 8 只读：operationPrice、审核 3 项、审计 4 项）
        assertCatalogCounts(ProcessEnums.RESOURCE_PROCESS_OPERATION, 55, 47, 8,
                Set.of("operationPrice", "checkState", "checkBy", "checkTime",
                        "createBy", "createTime", "updateBy", "updateTime"));
        // 4. 部位档案：19 项（15 可改 + 4 只读审计）
        assertCatalogCounts(ProcessEnums.RESOURCE_PROCESS_PART, 19, 15, 4,
                Set.of("createBy", "createTime", "updateBy", "updateTime"));
    }

    /**
     * 验证 19 列工序导入与 11 列部位导入 DTO 字段顺序严格匹配业务规则契约。
     *
     * <p>执行流程：步骤一 -> 反射按声明顺序读取两个导入 DTO 全部实例字段 -> 步骤二 -> 逐位断言一致。</p>
     */
    @Test
    void matchesImportColumnFieldOrderWithContract() {
        List<String> opFields = Arrays.stream(ProcessOperationImportDTO.class.getDeclaredFields())
                .filter(f -> !Modifier.isStatic(f.getModifiers()))
                .map(Field::getName)
                .toList();
        assertEquals(List.of(
                "categoryCode", "groupCode", "code", "name", "nameEn", "nameTw", "nameVi", "nameJa",
                "operationMark", "benchmarkPrice", "price", "dozenPrice", "workHours",
                "partCodes", "preOperationCode", "craft", "craftEn", "processDesc", "remark"
        ), opFields);

        List<String> partFields = Arrays.stream(ProcessPartImportDTO.class.getDeclaredFields())
                .filter(f -> !Modifier.isStatic(f.getModifiers()))
                .map(Field::getName)
                .toList();
        assertEquals(List.of(
                "partType", "parentCode", "code", "shortCode", "name",
                "nameEn", "nameTw", "nameVi", "nameJa", "isAccessoryBomPart", "remark"
        ), partFields);
    }

    /**
     * 验证无权/只读/跨资源授权下的 JSON 输出省略、autoCode 跟随 code、Long/BigDecimal 字符串契约与日志裁剪。
     *
     * <p>执行流程：步骤一 -> 构造生产主 ObjectMapper ->
     * 步骤二 -> 为普通用户仅授予部分字段查看权，序列化 ProcessOperationVO、ProcessPartVO 与 ProcessGroupLogVO ->
     * 步骤三 -> 断言有权键按字符串契约输出、无权键彻底省略。</p>
     *
     * @throws Exception JSON 序列化失败时抛出
     */
    @Test
    void filtersViewsByFieldPermissionsAndPreservesStringSerializationContract() throws Exception {
        ObjectMapper mapper = buildPrimaryMapper(fieldAccess);
        RequestUtil.setRequestUser(stubUser(200L, false));
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                grant(ProcessEnums.RESOURCE_PROCESS_OPERATION, "code", true, false),
                grant(ProcessEnums.RESOURCE_PROCESS_OPERATION, "operationPrice", true, false),
                grant(ProcessEnums.RESOURCE_PROCESS_OPERATION, "partIds", true, false),
                grant(ProcessEnums.RESOURCE_PROCESS_CATEGORY, "name", true, false),
                grant(ProcessEnums.RESOURCE_PROCESS_PART, "name", true, false)
        )));

        ProcessOperationPartItemVO partItem = new ProcessOperationPartItemVO();
        partItem.setId(90001L);
        partItem.setCode("PT001");
        partItem.setName("前片");
        partItem.setStatus(1);

        ProcessOperationVO opVO = new ProcessOperationVO();
        opVO.setId(1933058779095904256L);
        opVO.setVersion(3);
        opVO.setCode("PO2612240001");
        opVO.setAutoCode(1);
        opVO.setName("无权工序名");
        opVO.setCategoryName("上衣分类");
        opVO.setGroupName("无权工序组名");
        opVO.setOperationPrice(new BigDecimal("12.3456"));
        opVO.setPrice(new BigDecimal("9.5000"));
        opVO.setPartIds(List.of(90001L));
        opVO.setPartItems(List.of(partItem));

        JsonNode opNode = mapper.readTree(mapper.writeValueAsString(opVO));
        assertEquals("1933058779095904256", opNode.get("id").asText());
        assertEquals(3, opNode.get("version").asInt());
        assertEquals("PO2612240001", opNode.get("code").asText());
        assertEquals(1, opNode.get("autoCode").asInt());
        assertTrue(opNode.get("operationPrice").isTextual());
        assertEquals("12.3456", opNode.get("operationPrice").asText());
        assertEquals("上衣分类", opNode.get("categoryName").asText());
        assertEquals("90001", opNode.get("partIds").get(0).asText());
        // partItems 中仅授予了 processPart.name，无 processPart.code/status 权时子属性省略
        assertEquals("90001", opNode.get("partItems").get(0).get("id").asText());
        assertEquals("前片", opNode.get("partItems").get(0).get("name").asText());
        assertFalse(opNode.get("partItems").get(0).has("code"));
        assertFalse(opNode.get("partItems").get(0).has("status"));
        // 无权键彻底省略
        assertFalse(opNode.has("name"));
        assertFalse(opNode.has("groupName"));
        assertFalse(opNode.has("price"));

        // 部位视图跨资源映射默认工序名：未授 processOperation.name 权时省略 defaultOperationName
        ProcessPartVO partVO = new ProcessPartVO();
        partVO.setId(90001L);
        partVO.setVersion(1);
        partVO.setName("前片");
        partVO.setDefaultOperationCode("PO2612240001");
        partVO.setDefaultOperationName("隐秘工序");
        JsonNode partNode = mapper.readTree(mapper.writeValueAsString(partVO));
        assertEquals("前片", partNode.get("name").asText());
        assertEquals("PO2612240001", partNode.get("defaultOperationCode").asText());
        assertFalse(partNode.has("defaultOperationName"));

        // 日志视图无 systemUser.realName 权时省略 operatorUserName
        ProcessGroupLogVO logVO = new ProcessGroupLogVO();
        logVO.setId(88L);
        logVO.setTargetDataId(11L);
        logVO.setBusinessType(DataChangeLogBusinessTypeEnum.PROCESS_GROUP_VALUE);
        logVO.setOperation("新建工序组档案");
        logVO.setOperatorUserName("张三");
        JsonNode logNode = mapper.readTree(mapper.writeValueAsString(logVO));
        assertEquals("88", logNode.get("id").asText());
        assertEquals(406, logNode.get("businessType").asInt());
        assertFalse(logNode.has("operatorUserName"));
    }

    /**
     * 验证 FieldRequestAdvice 对新增缺必填改权（30005）、留空编码放行、越权夹带忽略与提交禁止字段（30001）的拦截。
     *
     * <p>执行流程：步骤一 -> 装配 MockMvc 与 FieldRequestAdvice ->
     * 步骤二 -> 验证工序组/工序/部位新增缺必填改权返回 30005 ->
     * 步骤三 -> 验证留空编码新增无需 code 改权，编辑越权夹带无权列被忽略，提交只读/禁改字段（operationPrice、partType、status）返回 30001。</p>
     *
     * @throws Exception MockMvc 执行失败时抛出
     */
    @Test
    void enforcesRequestFilteringForCreateUpdateAndProhibitedFields() throws Exception {
        ObjectMapper mapper = buildPrimaryMapper(fieldAccess);
        AtomicReference<ProcessGroupAddDTO> capturedGroupAdd = new AtomicReference<>();
        AtomicReference<ProcessGroupUpdateDTO> capturedGroupUpdate = new AtomicReference<>();
        AtomicReference<ProcessOperationUpdateDTO> capturedOpUpdate = new AtomicReference<>();
        AtomicReference<ProcessPartUpdateDTO> capturedPartUpdate = new AtomicReference<>();

        GlobalExceptionHandler exceptionHandler = new GlobalExceptionHandler();
        ReflectionTestUtils.setField(exceptionHandler, "systemEnvironment",
                new SystemEnvironment(false, "di-plus-server", SystemEnvironmentEnum.TEST));

        MockMvc mockMvc = MockMvcBuilders
                .standaloneSetup(new TestProcessController(capturedGroupAdd, capturedGroupUpdate, capturedOpUpdate, capturedPartUpdate))
                .setControllerAdvice(new FieldRequestAdvice(fieldAccess, mapper), exceptionHandler)
                .setMessageConverters(new MappingJackson2HttpMessageConverter(mapper))
                .build();

        RequestUtil.setRequestUser(stubUser(201L, false));
        // 1. 工序组新增缺 name 修改权返回 30005
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                grant(ProcessEnums.RESOURCE_PROCESS_GROUP, "name", true, false)
        )));
        mockMvc.perform(post("/test/process/group")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"车缝组\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(UserErrorCode.NO_PERMISSION.getCode()));

        // 2. 仅有 name 修改权、无 code/remark 修改权：留空 code 新增放行且忽略无权 remark
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                grant(ProcessEnums.RESOURCE_PROCESS_GROUP, "name", true, true)
        )));
        mockMvc.perform(post("/test/process/group")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"车缝组\",\"remark\":\"越权备注\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true));
        assertNotNull(capturedGroupAdd.get());
        assertEquals("车缝组", capturedGroupAdd.get().getName());
        assertNull(capturedGroupAdd.get().getRemark());

        // 3. 工序编辑提交同资源只读/本操作禁改字段（operationPrice、status）被 FieldRequestAdvice 安全剥离忽略，
        //    提交未知/非法字段（unknownField）直接返回 30001
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                grant(ProcessEnums.RESOURCE_PROCESS_OPERATION, "name", true, true)
        )));
        mockMvc.perform(put("/test/process/operation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"10\",\"version\":0,\"name\":\"平车\",\"operationPrice\":\"99.0000\",\"status\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true));
        assertNotNull(capturedOpUpdate.get());
        assertEquals("平车", capturedOpUpdate.get().getName());

        mockMvc.perform(put("/test/process/operation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"10\",\"version\":0,\"unknownField\":\"bad\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(UserErrorCode.PARAM_ERROR.getCode()));

        // 4. 部位编辑提交同资源禁改字段 partType 被安全剥离忽略，提交未知字段返回 30001
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                grant(ProcessEnums.RESOURCE_PROCESS_PART, "name", true, true)
        )));
        mockMvc.perform(put("/test/process/part")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"20\",\"version\":0,\"partType\":2,\"name\":\"新部位\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true));
        assertNotNull(capturedPartUpdate.get());
        assertEquals("新部位", capturedPartUpdate.get().getName());

        mockMvc.perform(put("/test/process/part")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"20\",\"version\":0,\"unknownPartAttr\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(UserErrorCode.PARAM_ERROR.getCode()));

        // 6. 工序组编辑越权夹带无改权字段被静默忽略，仅保留授权字段
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                grant(ProcessEnums.RESOURCE_PROCESS_GROUP, "name", true, true)
        )));
        mockMvc.perform(put("/test/process/group")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"30\",\"version\":1,\"name\":\"新组名\",\"remark\":\"越权\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true));
        assertNotNull(capturedGroupUpdate.get());
        assertEquals("新组名", capturedGroupUpdate.get().getName());
        assertNull(capturedGroupUpdate.get().getRemark());
    }

    /**
     * 验证专用动作（调序、移动、启停、移动分类、前置工序生成）缺少对应字段修改权时立即拒绝（30005）。
     *
     * <p>执行流程：步骤一 -> 给普通用户授予零字段权限 ->
     * 步骤二 -> 依次调用四模块的专用动作入口，全部断言抛出 NO_PERMISSION。</p>
     */
    @Test
    void rejectsDedicatedActionsWhenTargetFieldEditPermissionIsMissing() {
        RequestUtil.setRequestUser(stubUser(202L, false));
        RequestUtil.setPermissionSource(() -> permissionOf(List.of()));

        ProcessGroupServiceImpl groupService = new ProcessGroupServiceImpl(
                fieldAccess, null, null, null, null);
        ProcessGroupOrderMoveDTO groupOrder = new ProcessGroupOrderMoveDTO();
        groupOrder.setId(1L);
        groupOrder.setVersion(0);
        groupOrder.setDirection("UP");
        assertNoPermission(() -> groupService.moveOrder(groupOrder));

        ProcessCategoryServiceImpl categoryService = new ProcessCategoryServiceImpl(
                fieldAccess, null, null, null, null, null, null, null, null);
        ProcessCategoryOrderMoveDTO catOrder = new ProcessCategoryOrderMoveDTO();
        catOrder.setId(1L);
        catOrder.setVersion(0);
        catOrder.setDirection("UP");
        assertNoPermission(() -> categoryService.moveOrder(catOrder));

        ProcessCategoryMoveDTO catMove = new ProcessCategoryMoveDTO();
        catMove.setId(1L);
        catMove.setVersion(0);
        catMove.setTargetParentId(0L);
        assertNoPermission(() -> categoryService.move(catMove));

        ProcessOperationServiceImpl opService = new ProcessOperationServiceImpl(
                fieldAccess, null, null, null, null, null, null, null, null, null, null);
        ProcessOperationBatchDTO opBatch = new ProcessOperationBatchDTO();
        assertNoPermission(() -> opService.changeStatus(opBatch, 0));
        assertNoPermission(() -> opService.moveCategory(opBatch));
        assertNoPermission(() -> opService.generatePre(opBatch));
        ProcessOperationOrderMoveDTO opOrder = new ProcessOperationOrderMoveDTO();
        opOrder.setCategoryId(1L);
        opOrder.setId(2L);
        opOrder.setVersion(0);
        opOrder.setDirection("UP");
        assertNoPermission(() -> opService.moveOrder(opOrder));

        ProcessPartServiceImpl partService = new ProcessPartServiceImpl(
                fieldAccess, null, null, null, null, null, null, null);
        ProcessPartBatchDTO partBatch = new ProcessPartBatchDTO();
        assertNoPermission(() -> partService.changeStatus(partBatch, 0));
        ProcessPartOrderMoveDTO partOrder = new ProcessPartOrderMoveDTO();
        partOrder.setId(1L);
        partOrder.setVersion(0);
        partOrder.setDirection("UP");
        assertNoPermission(() -> partService.moveOrder(partOrder));
        ProcessPartMoveDTO partMove = new ProcessPartMoveDTO();
        partMove.setId(1L);
        partMove.setVersion(0);
        partMove.setTargetParentId(0L);
        assertNoPermission(() -> partService.move(partMove));
    }

    /**
     * 验证 /options 选项接口在无编码/名称查看权时回退主键 ID，不泄露受限文本。
     *
     * <p>执行流程：步骤一 -> 模拟工序组返回记录 ->
     * 步骤二 -> 无权时仅回退主键 ID 字符串；仅授 name 时仅输出名称；双授时输出 code - name。</p>
     */
    @Test
    void fallsBackOptionLabelToIdWhenCodeAndNameAreHidden() {
        ProcessGroupDao groupDao = mock(ProcessGroupDao.class);
        ProcessGroupServiceImpl groupService = new ProcessGroupServiceImpl(
                fieldAccess, null, null, null, null);
        ReflectionTestUtils.setField(groupService, "baseMapper", groupDao);
        ReflectionTestUtils.setField(groupService, "entityClass", ProcessGroupEntity.class);
        ReflectionTestUtils.setField(groupService, "mapperClass", ProcessGroupDao.class);

        ProcessGroupEntity row = new ProcessGroupEntity();
        row.setId(888001L);
        row.setCode("PG001");
        row.setName("机密工序组");
        when(groupDao.selectList(any())).thenReturn(List.of(row));

        RequestUtil.setRequestUser(stubUser(203L, false));
        // 1. 均无查看权：回退主键 ID
        RequestUtil.setPermissionSource(() -> permissionOf(List.of()));
        List<SelectOptionVO> none = groupService.queryOptions();
        assertEquals("888001", none.get(0).getLabel());

        // 2. 仅授名称查看权：仅返回名称，不拼编码
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                grant(ProcessEnums.RESOURCE_PROCESS_GROUP, "name", true, false)
        )));
        List<SelectOptionVO> nameOnly = groupService.queryOptions();
        assertEquals("机密工序组", nameOnly.get(0).getLabel());

        // 3. 同时授编码和名称查看权：输出 code - name
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                grant(ProcessEnums.RESOURCE_PROCESS_GROUP, "code", true, false),
                grant(ProcessEnums.RESOURCE_PROCESS_GROUP, "name", true, false)
        )));
        List<SelectOptionVO> both = groupService.queryOptions();
        assertEquals("PG001 - 机密工序组", both.get(0).getLabel());
    }

    /**
     * 验证三套受控导出模型按字段查看权裁剪表头，无可见列时直接抛出 30005。
     *
     * <p>执行流程：步骤一 -> 分别测试工序组/工序/部位导出仅授部分列时工作簿只包含对应表头 ->
     * 步骤二 -> 零字段权限时导出立即抛出 NO_PERMISSION（30005）。</p>
     *
     * @throws Exception 导出或工作簿解析失败时抛出
     */
    @Test
    void trimsExportColumnsByViewPermissionAndRejectsWhenNoColumnVisible() throws Exception {
        RequestUtil.setRequestUser(stubUser(204L, false));
        // 1. 工序组导出：仅授 processGroup.code/name
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                grant(ProcessEnums.RESOURCE_PROCESS_GROUP, "code", true, false),
                grant(ProcessEnums.RESOURCE_PROCESS_GROUP, "name", true, false)
        )));
        ProcessGroupExcelVO groupRow = new ProcessGroupExcelVO();
        groupRow.setCode("PG001");
        groupRow.setName("车缝组");
        groupRow.setRemark("隐藏备注");
        assertEquals(List.of("工序组编码", "工序组名称"), exportHeaders(ProcessGroupExcelVO.class, List.of(groupRow)));

        // 2. 工序档案导出：仅授 processOperation.code/operationPrice（不授跨资源 processGroup/processPart）
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                grant(ProcessEnums.RESOURCE_PROCESS_OPERATION, "code", true, false),
                grant(ProcessEnums.RESOURCE_PROCESS_OPERATION, "operationPrice", true, false)
        )));
        ProcessOperationExcelVO opRow = new ProcessOperationExcelVO();
        opRow.setCode("PO001");
        opRow.setOperationPrice("10.5000");
        opRow.setName("隐藏工序名");
        assertEquals(List.of("工序编码", "工序单价"), exportHeaders(ProcessOperationExcelVO.class, List.of(opRow)));

        // 3. 部位档案导出：仅授 processPart.name
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                grant(ProcessEnums.RESOURCE_PROCESS_PART, "name", true, false)
        )));
        ProcessPartExcelVO partRow = new ProcessPartExcelVO();
        partRow.setName("前片");
        partRow.setCode("隐藏编码");
        assertEquals(List.of("部位名称"), exportHeaders(ProcessPartExcelVO.class, List.of(partRow)));

        // 无任何可见列时抛出 NO_PERMISSION（30005）
        RequestUtil.setPermissionSource(() -> permissionOf(List.of()));
        MockHttpServletResponse emptyResp = new MockHttpServletResponse();
        BusinessException ex = assertThrows(BusinessException.class, () ->
                ExcelUtil.exportExcelWithAutoWidth(emptyResp, "test.xlsx", "sheet", ProcessGroupExcelVO.class, List.of(groupRow)));
        assertEquals(UserErrorCode.NO_PERMISSION.getCode(), ex.getErrorCode().getCode());
    }

    /** 断言指定资源目录的总数、可改数、只读数、只读键集合及无独立 autoCode。 */
    private void assertCatalogCounts(String resource, int total, int expectedEditable, int expectedReadOnly,
                                     Set<String> expectedReadOnlyCodes) {
        List<FieldAccess.Definition> catalog = fieldAccess.catalog().stream()
                .filter(d -> resource.equals(d.resourceCode()))
                .toList();
        assertEquals(total, catalog.size(), resource + " 总字段数不符");
        Map<String, FieldAccess.Definition> byCode = catalog.stream()
                .collect(Collectors.toMap(FieldAccess.Definition::fieldCode, d -> d));
        long editable = catalog.stream().filter(FieldAccess.Definition::editable).count();
        long readOnly = catalog.stream().filter(d -> !d.editable()).count();
        assertEquals(expectedEditable, editable, resource + " 可改字段数不符");
        assertEquals(expectedReadOnly, readOnly, resource + " 只读字段数不符");
        for (String code : expectedReadOnlyCodes) {
            FieldAccess.Definition def = byCode.get(code);
            assertNotNull(def, resource + " 缺少只读字段：" + code);
            assertFalse(def.editable(), resource + " 字段应为只读：" + code);
        }
        assertNull(byCode.get("autoCode"), resource + " 不得独立定义 autoCode");
        assertNull(byCode.get("id"), resource + " id 应为 PLAIN 不入目录");
        assertNull(byCode.get("version"), resource + " version 应为 PLAIN 不入目录");
    }

    /** 导出并读取首行表头列表。 */
    private <T> List<String> exportHeaders(Class<T> clazz, List<T> rows) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        ExcelUtil.exportExcelWithAutoWidth(response, "test.xlsx", "sheet", clazz, rows);
        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(response.getContentAsByteArray()))) {
            Sheet sheet = workbook.getSheetAt(0);
            Row header = sheet.getRow(0);
            List<String> headers = new ArrayList<>();
            for (int i = 0; i < header.getLastCellNum(); i++) {
                headers.add(header.getCell(i).getStringCellValue());
            }
            return headers;
        }
    }

    /** 断言执行体抛出 NO_PERMISSION（30005）。 */
    private void assertNoPermission(Runnable action) {
        BusinessException ex = assertThrows(BusinessException.class, action::run);
        assertEquals(UserErrorCode.NO_PERMISSION.getCode(), ex.getErrorCode().getCode());
    }

    /** 构建与生产一致的主 ObjectMapper（含 FieldAccess 模块与 Long/BigDecimal 字符串序列化）。 */
    private ObjectMapper buildPrimaryMapper(FieldAccess access) {
        JsonConfig jsonConfig = new JsonConfig();
        ReflectionTestUtils.setField(jsonConfig, "fieldAccess", access);
        Jackson2ObjectMapperBuilder builder = new Jackson2ObjectMapperBuilder();
        jsonConfig.customizer().customize(builder);
        return builder.build();
    }

    /** 构造测试用户上下文。 */
    private RequestUser stubUser(Long userId, boolean admin) {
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
                return "tester";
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

    /** 构造测试字段授权集合。 */
    private UserPermission permissionOf(List<UserPermission.FieldGrant> grants) {
        UserPermission permission = new UserPermission();
        permission.setFieldPermissions(grants);
        return permission;
    }

    /** 构造单条字段授权。 */
    private UserPermission.FieldGrant grant(String resource, String field, boolean canView, boolean canEdit) {
        return new UserPermission.FieldGrant(resource, field, canView, canEdit);
    }

    /** 仅供 MockMvc 测试 FieldRequestAdvice 的轻量桩控制器。 */
    @RestController
    static class TestProcessController {

        private final AtomicReference<ProcessGroupAddDTO> groupAddRef;
        private final AtomicReference<ProcessGroupUpdateDTO> groupUpdateRef;
        private final AtomicReference<ProcessOperationUpdateDTO> opUpdateRef;
        private final AtomicReference<ProcessPartUpdateDTO> partUpdateRef;

        TestProcessController(AtomicReference<ProcessGroupAddDTO> groupAddRef,
                              AtomicReference<ProcessGroupUpdateDTO> groupUpdateRef,
                              AtomicReference<ProcessOperationUpdateDTO> opUpdateRef,
                              AtomicReference<ProcessPartUpdateDTO> partUpdateRef) {
            this.groupAddRef = groupAddRef;
            this.groupUpdateRef = groupUpdateRef;
            this.opUpdateRef = opUpdateRef;
            this.partUpdateRef = partUpdateRef;
        }

        @PostMapping("/test/process/group")
        ResponseDTO<Void> createGroup(@Valid @RequestBody ProcessGroupAddDTO dto) {
            groupAddRef.set(dto);
            return ResponseDTO.ok();
        }

        @PutMapping("/test/process/group")
        ResponseDTO<Void> updateGroup(@Valid @RequestBody ProcessGroupUpdateDTO dto) {
            groupUpdateRef.set(dto);
            return ResponseDTO.ok();
        }

        @PutMapping("/test/process/operation")
        ResponseDTO<Void> updateOperation(@Valid @RequestBody ProcessOperationUpdateDTO dto) {
            opUpdateRef.set(dto);
            return ResponseDTO.ok();
        }

        @PutMapping("/test/process/part")
        ResponseDTO<Void> updatePart(@Valid @RequestBody ProcessPartUpdateDTO dto) {
            partUpdateRef.set(dto);
            return ResponseDTO.ok();
        }
    }
}
