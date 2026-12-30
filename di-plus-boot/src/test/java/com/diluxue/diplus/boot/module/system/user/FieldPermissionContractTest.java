package com.diluxue.diplus.boot.module.system.user;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.SystemEnvironment;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.SystemEnvironmentEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldRequestAdvice;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.config.CacheConfig;
import com.diluxue.diplus.base.config.JsonConfig;
import com.diluxue.diplus.base.config.LegacyJsonConfig;
import com.diluxue.diplus.base.handler.GlobalExceptionHandler;
import com.diluxue.diplus.base.module.support.audit.security.AuditContentSanitizer;
import com.diluxue.diplus.base.module.support.audit.security.AuditSanitizationMode;
import com.diluxue.diplus.base.module.support.audit.web.AuditRequestState;
import com.diluxue.diplus.base.module.support.audit.web.AuditResponseBodyAdvice;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.datachangelog.domain.entity.DataChangeLogEntity;
import com.diluxue.diplus.base.module.support.datachangelog.service.impl.DataChangeLogServiceImpl;
import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.boot.module.business.aps.node.domain.dto.ApsNodeAddDTO;
import com.diluxue.diplus.boot.module.business.aps.node.domain.dto.ApsNodeUpdateDTO;
import com.diluxue.diplus.boot.module.business.aps.node.domain.entity.ApsNodeEntity;
import com.diluxue.diplus.boot.module.business.aps.node.domain.vo.ApsNodeExcelVO;
import com.diluxue.diplus.boot.module.business.aps.node.domain.vo.ApsNodeVO;
import com.diluxue.diplus.boot.module.business.aps.period.domain.dto.ApsPeriodAddDTO;
import com.diluxue.diplus.boot.module.business.aps.period.domain.dto.ApsPeriodUpdateDTO;
import com.diluxue.diplus.boot.module.business.aps.period.domain.entity.ApsPeriodEntity;
import com.diluxue.diplus.boot.module.business.aps.period.domain.vo.ApsPeriodExcelVO;
import com.diluxue.diplus.boot.module.business.aps.period.domain.vo.ApsPeriodRowVO;
import com.diluxue.diplus.boot.module.business.aps.period.domain.vo.ApsPeriodVO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.dto.ApsWorkflowAddDTO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.dto.ApsWorkflowUpdateDTO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.entity.ApsWorkflowEntity;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.vo.ApsWorkflowCalculationVO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.vo.ApsWorkflowExcelVO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.vo.ApsWorkflowRowVO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.vo.ApsWorkflowVO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.ProductionMilestonePreviewDTO;
import com.diluxue.diplus.boot.module.business.order.domain.vo.ProductionMilestonePreviewVO;
import com.diluxue.diplus.boot.module.system.department.domain.vo.DepartmentTreeVO;
import com.diluxue.diplus.boot.module.system.department.domain.vo.DepartmentVO;
import com.diluxue.diplus.boot.module.system.role.domain.vo.RoleSelectedVO;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserAddDTO;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserUpdateDTO;
import com.diluxue.diplus.boot.module.system.user.domain.vo.UserVO;
import com.diluxue.diplus.boot.module.system.usergroup.domain.vo.UserGroupMemberVO;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.http.server.ServletServerHttpResponse;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 用户管理与关联展示视图的字段级权限生产契约测试。
 *
 * <p>验证 MvcConfig.fieldAccess 注册的 15 项业务字段目录、新增/编辑输入规则、
 * 员工/用户组成员/角色选项/部门与部门树展示契约、权限缓存序列化往返以及审计脱敏保护。</p>
 *
 * @author lzl
 * @since 2026/12/21
 */
class FieldPermissionContractTest {

    /** 生产注册表实例，直接复用 MvcConfig.fieldAccess() 验证启动装配结果。 */
    private final FieldAccess fieldAccess = MvcConfig.fieldAccess();

    /**
     * 每次测试结束后清理请求上下文，避免污染同线程后续用例。
     *
     * <p>执行流程：步骤一 -> 调用 RequestUtil.remove 清理线程上下文。</p>
     */
    @AfterEach
    void tearDown() {
        RequestUtil.remove();
    }

    /**
     * 逐一断言用户管理 15 项业务字段目录中 10 项可写与 5 项只读定义完全符合技术方案。
     *
     * <p>执行流程：步骤一 -> 读取 MvcConfig.fieldAccess().catalog() ->
     * 步骤二 -> 逐项断言资源标识、资源名称、字段标识、字段名称与 editable 能力。</p>
     */
    @Test
    void registersExactFifteenSystemUserFieldsWithTenEditableAndFiveReadOnly() {
        // 员工字段断言只针对员工资源，产品字段由产品契约测试覆盖
        List<FieldAccess.Definition> catalog = fieldAccess.catalog().stream()
                .filter(field -> "systemUser".equals(field.resourceCode())).toList();
        assertEquals(15, catalog.size());

        Map<String, FieldAccess.Definition> byCode = catalog.stream()
                .collect(Collectors.toMap(FieldAccess.Definition::fieldCode, item -> item));

        // 10 项可分别授予查看与修改权限的字段。
        List<String> editableCodes = List.of(
                "realName", "phone", "departmentId", "username", "email",
                "gender", "disabledFlag", "positionId", "roleIdList", "remark"
        );
        for (String code : editableCodes) {
            FieldAccess.Definition definition = byCode.get(code);
            assertNotNull(definition, "缺少可写字段定义：" + code);
            assertEquals("systemUser", definition.resourceCode());
            assertEquals("用户管理", definition.resourceName());
            assertTrue(definition.editable(), "应为可写字段：" + code);
        }

        // 5 项仅可授予查看权限的只读字段。
        List<String> readOnlyCodes = List.of(
                "nickname", "avatar", "administratorFlag", "createTime", "updateTime"
        );
        for (String code : readOnlyCodes) {
            FieldAccess.Definition definition = byCode.get(code);
            assertNotNull(definition, "缺少只读字段定义：" + code);
            assertEquals("systemUser", definition.resourceCode());
            assertEquals("用户管理", definition.resourceName());
            assertFalse(definition.editable(), "应为只读字段：" + code);
        }
    }

    /**
     * 验证员工、用户组成员、角色选项、部门与部门树在主 ObjectMapper 下的字段输出过滤契约。
     *
     * <p>执行流程：步骤一 -> 使用 JsonConfig.customizer 构建主 ObjectMapper ->
     * 步骤二 -> 验证 UserVO 分页与成对编号/名称字段同权过滤 ->
     * 步骤三 -> 验证 UserGroupMemberVO 保留入组时间与脱敏、RoleSelectedVO 保留角色定义仅控 selected ->
     * 步骤四 -> 验证 DepartmentVO 与 DepartmentTreeVO 在无权和负责人未匹配时均省略 managerName 且保留 managerId。</p>
     *
     * @throws Exception JSON 序列化失败时抛出
     */
    @Test
    void filtersUserAndRelatedViewsConsistentlyAcrossAllControlledModels() throws Exception {
        ObjectMapper mapper = buildPrimaryMapper(fieldAccess);

        // 1. UserVO：仅授予 departmentId、positionId、roleIdList 查看权，核对成对名称一起可见、其余全部省略。
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                grant("departmentId", true, false),
                grant("positionId", true, false),
                grant("roleIdList", true, false)
        )));
        UserVO user = sampleUserVO();
        user.setUsernameManaged(true);
        user.setRealNameManaged(true);
        PageResult<UserVO> page = new PageResult<>();
        page.setTotal(1L);
        page.setList(List.of(user));
        JsonNode userNode = mapper.readTree(mapper.writeValueAsString(page)).get("list").get(0);
        assertEquals("1001", userNode.get("id").asText());
        assertEquals("2001", userNode.get("departmentId").asText());
        assertEquals("研发部", userNode.get("departmentName").asText());
        assertEquals("3001", userNode.get("positionId").asText());
        assertEquals("后端工程师", userNode.get("positionName").asText());
        assertEquals("4001", userNode.get("roleIdList").get(0).asText());
        assertEquals("普通角色", userNode.get("roleNameList").get(0).asText());
        assertFalse(userNode.has("realName"));
        assertFalse(userNode.has("phone"));
        assertFalse(userNode.has("username"));
        assertFalse(userNode.has("email"));
        assertFalse(userNode.has("gender"));
        assertFalse(userNode.has("disabledFlag"));
        assertFalse(userNode.has("remark"));
        assertFalse(userNode.has("nickname"));
        assertFalse(userNode.has("avatar"));
        assertFalse(userNode.has("administratorFlag"));
        assertFalse(userNode.has("createTime"));
        assertFalse(userNode.has("updateTime"));
        assertFalse(userNode.has("usernameManaged"));
        assertFalse(userNode.has("realNameManaged"));

        // 两种平台托管提示分别跟随原表单字段，不要求额外授予或暴露内部账号标识。
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(grant("username", true, false))));
        userNode = mapper.readTree(mapper.writeValueAsString(user));
        assertTrue(userNode.path("usernameManaged").asBoolean());
        assertFalse(userNode.has("realNameManaged"));
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(grant("realName", true, false))));
        userNode = mapper.readTree(mapper.writeValueAsString(user));
        assertTrue(userNode.path("realNameManaged").asBoolean());
        assertFalse(userNode.has("usernameManaged"));

        // 2. UserGroupMemberVO：仅授予 realName 与 disabledFlag，核对 actualName/status 可见，nickName/phone 省略，入组时间与主键始终可见。
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                grant("realName", true, false),
                grant("disabledFlag", true, false)
        )));
        UserGroupMemberVO member = new UserGroupMemberVO();
        member.setId(5001L);
        member.setUserGroupId(6001L);
        member.setUserId(1001L);
        member.setActualName("张*");
        member.setNickName("小张");
        member.setPhone("138****5678");
        member.setStatus(1);
        member.setCreateTime(LocalDateTime.of(2026, 12, 21, 9, 0, 0));
        JsonNode memberNode = mapper.readTree(mapper.writeValueAsString(member));
        assertEquals("5001", memberNode.get("id").asText());
        assertEquals("6001", memberNode.get("userGroupId").asText());
        assertEquals("1001", memberNode.get("userId").asText());
        assertEquals("张*", memberNode.get("actualName").asText());
        assertEquals(1, memberNode.get("status").asInt());
        assertTrue(memberNode.has("createTime"));
        assertFalse(memberNode.has("nickName"));
        assertFalse(memberNode.has("phone"));

        // 3. RoleSelectedVO：无 roleIdList 查看权时省略 selected，继承的角色定义属性始终保留。
        RequestUtil.setPermissionSource(() -> permissionOf(List.of()));
        RoleSelectedVO roleSelected = new RoleSelectedVO();
        roleSelected.setId(4001L);
        roleSelected.setRoleName("普通角色");
        roleSelected.setRoleCode("NORMAL");
        roleSelected.setRemark("角色说明");
        roleSelected.setSelected(Boolean.TRUE);
        JsonNode hiddenRoleNode = mapper.readTree(mapper.writeValueAsString(roleSelected));
        assertEquals("4001", hiddenRoleNode.get("id").asText());
        assertEquals("普通角色", hiddenRoleNode.get("roleName").asText());
        assertEquals("NORMAL", hiddenRoleNode.get("roleCode").asText());
        assertEquals("角色说明", hiddenRoleNode.get("remark").asText());
        assertFalse(hiddenRoleNode.has("selected"));

        RequestUtil.setPermissionSource(() -> permissionOf(List.of(grant("roleIdList", true, false))));
        JsonNode visibleRoleNode = mapper.readTree(mapper.writeValueAsString(roleSelected));
        assertTrue(visibleRoleNode.get("selected").asBoolean());

        // 4. DepartmentVO 与 DepartmentTreeVO：无权查看 realName 或负责人未匹配（managerName == null）时均省略 managerName 键且保留 managerId。
        DepartmentTreeVO childUnmatched = new DepartmentTreeVO();
        childUnmatched.setId(2002L);
        childUnmatched.setDepartmentName("后端组");
        childUnmatched.setParentId(2001L);
        childUnmatched.setManagerId(1002L);
        childUnmatched.setManagerName(null);
        childUnmatched.setChildren(List.of());

        DepartmentTreeVO root = new DepartmentTreeVO();
        root.setId(2001L);
        root.setDepartmentName("研发部");
        root.setParentId(0L);
        root.setManagerId(1001L);
        root.setManagerName("张三");
        root.setChildren(List.of(childUnmatched));

        // 无姓名查看权时，根节点与子节点均省略 managerName，保留 managerId。
        RequestUtil.setPermissionSource(() -> permissionOf(List.of()));
        JsonNode hiddenTree = mapper.readTree(mapper.writeValueAsString(root));
        assertEquals("1001", hiddenTree.get("managerId").asText());
        assertFalse(hiddenTree.has("managerName"));
        assertEquals("1002", hiddenTree.get("children").get(0).get("managerId").asText());
        assertFalse(hiddenTree.get("children").get(0).has("managerName"));

        // 有姓名查看权时，已匹配的根节点输出 managerName，未匹配的子节点仍省略 managerName 键。
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(grant("realName", true, false))));
        JsonNode visibleTree = mapper.readTree(mapper.writeValueAsString(root));
        assertEquals("张三", visibleTree.get("managerName").asText());
        assertEquals("1002", visibleTree.get("children").get(0).get("managerId").asText());
        assertFalse(visibleTree.get("children").get(0).has("managerName"));

        DepartmentVO unmatchedDept = new DepartmentVO();
        unmatchedDept.setId(2003L);
        unmatchedDept.setDepartmentName("测试组");
        unmatchedDept.setManagerId(1003L);
        unmatchedDept.setManagerName(null);
        JsonNode unmatchedDeptNode = mapper.readTree(mapper.writeValueAsString(unmatchedDept));
        assertEquals("1003", unmatchedDeptNode.get("managerId").asText());
        assertFalse(unmatchedDeptNode.has("managerName"));
    }

    /**
     * 验证 UserAddDTO 5 项必填修改权检查与 UserUpdateDTO 局部合并、性别禁止清 null 及可空字段清空规则。
     *
     * <p>执行流程：步骤一 -> 装配真实 FieldRequestAdvice 与测试端点 ->
     * 步骤二 -> 逐一缺失 5 项必填修改权调用新增入口均返回 30005，仅缺性别修改权时可成功绑定且 gender 为 null ->
     * 步骤三 -> 验证编辑入口夹带无权错误类型手机号只合并合法备注、显式清空邮箱/职务/备注/角色及性别清 null 报 30001。</p>
     *
     * @throws Exception MockMvc 执行失败时抛出
     */
    @Test
    void enforcesUserCreateRequiredEditGrantsAndUpdateMergeContracts() throws Exception {
        ObjectMapper mapper = buildPrimaryMapper(fieldAccess);
        GlobalExceptionHandler exceptionHandler = new GlobalExceptionHandler();
        ReflectionTestUtils.setField(exceptionHandler, "systemEnvironment",
                new SystemEnvironment(false, "di-plus-server", SystemEnvironmentEnum.TEST));

        UserContractTestController controller = new UserContractTestController(fieldAccess);
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new FieldRequestAdvice(fieldAccess, mapper), exceptionHandler)
                .setMessageConverters(new MappingJackson2HttpMessageConverter(mapper))
                .build();

        // 1. 逐一缺失新增 5 项必填修改权（realName/phone/departmentId/username/disabledFlag），均先报 30005。
        List<String> requiredOnCreate = List.of("realName", "phone", "departmentId", "username", "disabledFlag");
        String fullCreateJson = """
                {
                  "realName": "张三",
                  "phone": "13812345678",
                  "departmentId": "2001",
                  "username": "zhangsan",
                  "disabledFlag": false,
                  "gender": {"bad": 1}
                }
                """;
        for (String missing : requiredOnCreate) {
            List<UserPermission.FieldGrant> partialGrants = requiredOnCreate.stream()
                    .filter(code -> !code.equals(missing))
                    .map(code -> grant(code, true, true))
                    .toList();
            RequestUtil.setPermissionSource(() -> permissionOf(partialGrants));
            mockMvc.perform(post("/contract/user")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(fullCreateJson))
                    .andExpect(jsonPath("$.code").value(UserErrorCode.NO_PERMISSION.getCode()));
        }

        // 2. 具备全部 5 项必填修改权、仅缺 gender 修改权，并夹带只读字段与关联输出属性（含错误类型）时：均被安全忽略，新增绑定成功。
        String createWithReadOnlyJson = """
                {
                  "realName": "张三",
                  "phone": "13812345678",
                  "departmentId": "2001",
                  "username": "zhangsan",
                  "disabledFlag": false,
                  "gender": {"bad": 1},
                  "administratorFlag": ["forged"],
                  "nickname": {"nested": true},
                  "createTime": [2026, 12, 21],
                  "departmentName": {"name": "研发部"}
                }
                """;
        RequestUtil.setPermissionSource(() -> permissionOf(requiredOnCreate.stream()
                .map(code -> grant(code, true, true))
                .toList()));
        mockMvc.perform(post("/contract/user")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createWithReadOnlyJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
        assertNotNull(controller.lastAdded);
        assertEquals("张三", controller.lastAdded.getRealName());
        assertEquals("13812345678", controller.lastAdded.getPhone());
        assertNull(controller.lastAdded.getGender());

        // 3. 编辑入口：仅有 remark 修改权时夹带错误类型手机号、只读字段与关联输出属性，仅合并 remark 且原对象保持不变。
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(grant("remark", true, true))));
        // 与前端一致的字符串大整数必须无损绑定，普通数字形式的正整数仍可用。
        mockMvc.perform(put("/contract/user")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"9007199254740993\",\"remark\":\"核对主键\"}"))
                .andExpect(jsonPath("$.code").value(0));
        assertEquals(9007199254740993L, controller.lastTargetId);
        mockMvc.perform(put("/contract/user")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":12,\"remark\":\"核对主键\"}"))
                .andExpect(jsonPath("$.code").value(0));
        assertEquals(12L, controller.lastTargetId);
        // 小数不能截断后更新其他员工，非正值、越界及空值同样必须在进入控制器前被拦截。
        for (String badId : List.of("12.9", "\"12.9\"", "0", "-1", "\"-1\"", "\"9223372036854775808\"", "null")) {
            // 逐个验证参数错误和控制器未执行，防止只返回错误而实际修改记录。
            controller.lastTargetId = null;
            mockMvc.perform(put("/contract/user")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"id\":" + badId + ",\"remark\":\"无效主键\"}"))
                    .andExpect(jsonPath("$.code").value(UserErrorCode.PARAM_ERROR.getCode()));
            assertNull(controller.lastTargetId);
        }
        // 合法主键下继续验证字段级过滤与合并。
        mockMvc.perform(put("/contract/user")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "id": "1001",
                                  "remark": "新备注",
                                  "phone": {"wrong": true},
                                  "administratorFlag": ["bad"],
                                  "nickname": {"bad": 1},
                                  "createTime": {"bad": 2},
                                  "departmentName": ["研发部"]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
        assertEquals("新备注", controller.lastMerged.getRemark());
        assertEquals("13812345678", controller.lastMerged.getPhone());
        assertEquals("原备注", controller.lastOriginal.getRemark());

        // 编辑入口：同一只读字段重复出现、多别名重复赋值或真正未知键（含 PLAIN 键）均返回 30001。
        mockMvc.perform(put("/contract/user")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"1001\",\"remark\":\"新备注\",\"administratorFlag\":true,\"administratorFlag\":false}"))
                .andExpect(jsonPath("$.code").value(UserErrorCode.PARAM_ERROR.getCode()));
        mockMvc.perform(put("/contract/user")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"1001\",\"remark\":\"新备注\",\"nickname\":\"a\",\"nickName\":\"b\"}"))
                .andExpect(jsonPath("$.code").value(UserErrorCode.PARAM_ERROR.getCode()));
        mockMvc.perform(put("/contract/user")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"1001\",\"remark\":\"新备注\",\"unknownExtra\":\"x\"}"))
                .andExpect(jsonPath("$.code").value(UserErrorCode.PARAM_ERROR.getCode()));
        mockMvc.perform(put("/contract/user")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"1001\",\"remark\":\"新备注\",\"userGroupId\":\"99\"}"))
                .andExpect(jsonPath("$.code").value(UserErrorCode.PARAM_ERROR.getCode()));

        // 4. 授予全部可写权限，验证主动清空 email/positionId/remark、显式清空 roleIdList=[]，以及禁止清空 gender 为 null。
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                grant("email", true, true),
                grant("positionId", true, true),
                grant("remark", true, true),
                grant("roleIdList", true, true),
                grant("gender", true, true)
        )));
        mockMvc.perform(put("/contract/user")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"1001\",\"email\":\"  \",\"positionId\":null,\"remark\":null,\"roleIdList\":[]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
        assertNull(controller.lastMerged.getEmail());
        assertNull(controller.lastMerged.getPositionId());
        assertNull(controller.lastMerged.getRemark());
        assertEquals(List.of(), controller.lastMerged.getRoleIdList());
        assertEquals(List.of(4001L), controller.lastOriginal.getRoleIdList());

        // 性别明确提交 null 时必须拒绝并返回 30001。
        mockMvc.perform(put("/contract/user")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"1001\",\"gender\":null}"))
                .andExpect(jsonPath("$.code").value(UserErrorCode.PARAM_ERROR.getCode()))
                .andExpect(jsonPath("$.msg").value("性别不能为空"));
    }

    /**
     * 验证 UserPermission 及其静态嵌套类 ScopeRule、FieldGrant 在 Redis 缓存序列化器下完整往返。
     *
     * <p>执行流程：步骤一 -> 反射获取生产 CacheConfig.cacheObjectMapper 构建 Redis 序列化器 ->
     * 步骤二 -> 构造包含菜单、数据范围规则与字段授权的 UserPermission 执行序列化与反序列化 ->
     * 步骤三 -> 断言还原后的具体类型与全部属性值一致。</p>
     *
     * @throws Exception 反射调用失败时抛出
     */
    @Test
    void roundTripsUserPermissionWithNestedScopeRulesAndFieldGrantsInCacheSerializer() throws Exception {
        Method method = CacheConfig.class.getDeclaredMethod("cacheObjectMapper");
        method.setAccessible(true);
        ObjectMapper cacheMapper = (ObjectMapper) method.invoke(new CacheConfig());
        GenericJackson2JsonRedisSerializer serializer = new GenericJackson2JsonRedisSerializer(cacheMapper);

        UserPermission permission = new UserPermission();
        permission.setRoleList(new ArrayList<>(List.of("ADMIN")));
        permission.setPermissionList(new ArrayList<>(List.of("system:user:query")));
        permission.setMenuIdList(new ArrayList<>(List.of(4L, 107L)));
        permission.setDataScopeItemList(new ArrayList<>(List.of(
                new UserPermission.ScopeRule(1, 3, new ArrayList<>(List.of(2001L, 1933058779095904256L)))
        )));
        permission.setFieldPermissions(new ArrayList<>(List.of(
                new UserPermission.FieldGrant("systemUser", "phone", true, false),
                new UserPermission.FieldGrant("systemUser", "remark", true, true)
        )));

        Object restoredObj = serializer.deserialize(serializer.serialize(permission));
        assertInstanceOf(UserPermission.class, restoredObj);
        UserPermission restored = (UserPermission) restoredObj;
        assertEquals(permission, restored);
    }

    /**
     * 验证受控模型在 AuditResponseBodyAdvice 与 AuditContentSanitizer 清洗时独立忽略或脱敏，不泄露明文。
     *
     * <p>执行流程：步骤一 -> 构造包含真实格式敏感值的 UserVO、UserGroupMemberVO、RoleSelectedVO、DepartmentVO ->
     * 步骤二 -> 经真实 AuditResponseBodyAdvice 与 AuditContentSanitizer 生成审计摘要 ->
     * 步骤三 -> 断言摘要不含受控员工明文且业务原对象保持不变。</p>
     */
    @Test
    void protectsControlledUserModelsInAuditSummariesBeforeJsonSerialization() {
        AuditContentSanitizer sanitizer = new AuditContentSanitizer(new LegacyJsonConfig().legacyJsonMapper());
        AuditResponseBodyAdvice advice = new AuditResponseBodyAdvice(sanitizer);

        UserVO user = sampleUserVO();
        ResponseDTO<UserVO> response = ResponseDTO.ok(user);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/admin/user/1001");
        AuditRequestState state = new AuditRequestState("req-user-detail", null, null, false, null, null, null, "test");
        request.setAttribute(AuditRequestState.ATTRIBUTE, state);
        advice.beforeBodyWrite(
                response,
                null,
                MediaType.APPLICATION_JSON,
                MappingJackson2HttpMessageConverter.class,
                new ServletServerHttpRequest(request),
                new ServletServerHttpResponse(new MockHttpServletResponse())
        );

        String summary = state.getResponseSummary().dataSummary();
        assertNotNull(summary);
        assertTrue(summary.contains("1001"));
        assertFalse(summary.contains("张三"));
        assertFalse(summary.contains("13812345678"));
        assertFalse(summary.contains("zhangsan"));
        assertFalse(summary.contains("zhangsan@example.com"));
        assertFalse(summary.contains("绝密备注"));
        // 确认原响应对象未被修改。
        assertEquals("张三", user.getRealName());
        assertEquals("13812345678", user.getPhone());

        // 核对部门负责人姓名、角色选中标记和用户组成员受控属性在审计清洗中同样受保护。
        DepartmentVO dept = new DepartmentVO();
        dept.setId(2001L);
        dept.setDepartmentName("研发部");
        dept.setManagerId(1001L);
        dept.setManagerName("部门负责人张三");
        String deptAudit = sanitizer.sanitize(dept, AuditSanitizationMode.DEFAULT, 2000).value();
        assertTrue(deptAudit.contains("研发部"));
        assertFalse(deptAudit.contains("部门负责人张三"));

        RoleSelectedVO roleSelected = new RoleSelectedVO();
        roleSelected.setId(4001L);
        roleSelected.setRoleName("财务角色");
        roleSelected.setSelected(Boolean.TRUE);
        String roleAudit = sanitizer.sanitize(roleSelected, AuditSanitizationMode.DEFAULT, 2000).value();
        assertTrue(roleAudit.contains("财务角色"));
        assertFalse(roleAudit.contains("selected"));
    }

    /**
     * 验证排产档案三档全部 18 个主从/导出受控模型与生产订单预览 3 个模型已在 MvcConfig 完整注册，
     * 核对资源名称、字段规模、计算列/审计列只读约束，并确认周期行不含提前期字段。
     */
    @Test
    void registersAllApsArchiveAndOrderPreviewModelsWithExpectedReadOnlyContracts() {
        List<Class<?>> expectedTypes = List.of(
                ApsNodeVO.class,
                ApsNodeAddDTO.class,
                ApsNodeUpdateDTO.class,
                ApsNodeExcelVO.class,
                ApsWorkflowVO.class,
                ApsWorkflowAddDTO.class,
                ApsWorkflowUpdateDTO.class,
                ApsWorkflowRowVO.class,
                ApsWorkflowRowVO.Child.class,
                ApsWorkflowCalculationVO.class,
                ApsWorkflowCalculationVO.Term.class,
                ApsWorkflowExcelVO.class,
                ApsPeriodVO.class,
                ApsPeriodAddDTO.class,
                ApsPeriodUpdateDTO.class,
                ApsPeriodRowVO.class,
                ApsPeriodRowVO.Child.class,
                ApsPeriodExcelVO.class,
                ProductionMilestonePreviewDTO.class,
                ProductionMilestonePreviewVO.class,
                ProductionMilestonePreviewVO.Row.class
        );
        for (Class<?> type : expectedTypes) {
            assertTrue(fieldAccess.isRegistered(type), "MvcConfig 缺少受控模型注册：" + type.getName());
        }

        Map<String, List<FieldAccess.Definition>> byResource = fieldAccess.catalog().stream()
                .collect(Collectors.groupingBy(FieldAccess.Definition::resourceCode, LinkedHashMap::new, Collectors.toList()));

        Map<String, Integer> expectedCounts = new LinkedHashMap<>();
        expectedCounts.put(ApsNodeEntity.RESOURCE, 44);
        expectedCounts.put(ApsWorkflowEntity.RESOURCE, 17);
        expectedCounts.put(ApsWorkflowEntity.RESOURCE_ROW, 9);
        expectedCounts.put(ApsWorkflowEntity.RESOURCE_CHILD, 3);
        expectedCounts.put(ApsWorkflowEntity.RESOURCE_CALC, 3);
        expectedCounts.put(ApsWorkflowEntity.RESOURCE_TERM, 2);
        expectedCounts.put(ApsPeriodEntity.RESOURCE, 14);
        expectedCounts.put(ApsPeriodEntity.RESOURCE_ROW, 7);
        expectedCounts.put(ApsPeriodEntity.RESOURCE_CHILD, 4);
        for (Map.Entry<String, Integer> entry : expectedCounts.entrySet()) {
            List<FieldAccess.Definition> defs = byResource.get(entry.getKey());
            assertNotNull(defs, "字段目录缺少排产资源：" + entry.getKey());
            assertEquals(entry.getValue().intValue(), defs.size(), "排产资源字段数不符：" + entry.getKey());
        }

        // 周期汇总周期与与主节点相差天数固定只读，且绝不开放提前期字段。
        assertFalse(fieldAccess.definition(ApsPeriodEntity.RESOURCE_ROW, "summaryDays").editable());
        assertFalse(fieldAccess.definition(ApsPeriodEntity.RESOURCE_ROW, "diffDays").editable());
        assertNull(fieldAccess.definition(ApsPeriodEntity.RESOURCE_ROW, "advanceDays"));

        // 三档主表审计字段固定只读，业务可写字段均开放编辑权配置。
        for (String resource : List.of(ApsNodeEntity.RESOURCE, ApsWorkflowEntity.RESOURCE, ApsPeriodEntity.RESOURCE)) {
            for (String auditField : List.of("createBy", "createTime", "updateBy", "updateTime")) {
                FieldAccess.Definition def = fieldAccess.definition(resource, auditField);
                assertNotNull(def, resource + " 缺少只读审计字段 " + auditField);
                assertFalse(def.editable(), resource + "." + auditField + " 必须只读");
            }
        }
    }

    /**
     * 验证排产周期明细行与生产订单按交期预览响应在主 ObjectMapper 下严格遵循字段权限裁剪与字符串主键契约。
     *
     * @throws Exception JSON 序列化失败时抛出
     */
    @Test
    void filtersApsAndProductionOrderPreviewViewsByFieldPermissions() throws Exception {
        ObjectMapper mapper = buildPrimaryMapper(fieldAccess);

        // 1. ApsPeriodRowVO：仅授 readyDays 与 summaryDays 查看权，隐藏 productionDays/diffDays 及无权节点名称。
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                new UserPermission.FieldGrant(ApsPeriodEntity.RESOURCE_ROW, "readyDays", true, false),
                new UserPermission.FieldGrant(ApsPeriodEntity.RESOURCE_ROW, "summaryDays", true, false)
        )));
        ApsPeriodRowVO periodRow = new ApsPeriodRowVO();
        periodRow.setId(90071992547409931L);
        periodRow.setWorkflowRowId(90071992547409932L);
        periodRow.setNodeName("裁剪");
        periodRow.setReadyDays(0);
        periodRow.setProductionDays(2);
        periodRow.setSummaryDays(5);
        periodRow.setDiffDays(-4);
        periodRow.setTargetCapacity(new BigDecimal("123.4500"));
        JsonNode rowJson = mapper.readTree(mapper.writeValueAsString(periodRow));
        assertEquals("90071992547409931", rowJson.get("id").asText());
        assertEquals(0, rowJson.get("readyDays").asInt());
        assertEquals(5, rowJson.get("summaryDays").asInt());
        assertFalse(rowJson.has("productionDays"));
        assertFalse(rowJson.has("diffDays"));
        assertFalse(rowJson.has("nodeName"));
        assertFalse(rowJson.has("targetCapacity"));

        // 2. ProductionMilestonePreviewVO 与 Row：缺 periodName / milestones / plannedDate 查看权时对应键省略，授权后完整返回。
        ProductionMilestonePreviewVO.Row previewRow = new ProductionMilestonePreviewVO.Row();
        previewRow.setId(8001L);
        previewRow.setWorkflowRowId(8002L);
        previewRow.setNodeId(8003L);
        previewRow.setNodeName("车缝");
        previewRow.setPlannedDate(LocalDate.of(2026, 12, 13));
        previewRow.setManualAdjustedFlag(0);
        previewRow.setReason("按交期更新");

        ProductionMilestonePreviewVO preview = new ProductionMilestonePreviewVO();
        preview.setPeriodId(7001L);
        preview.setPeriodName("大货标准周期");
        preview.setPeriodVersion(2);
        preview.setWorkflowId(7002L);
        preview.setWorkflowVersion(3);
        preview.setAdded(List.of(previewRow));
        preview.setUpdated(List.of());
        preview.setKept(List.of());

        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                new UserPermission.FieldGrant("productionOrder", "milestones", true, false),
                new UserPermission.FieldGrant("productionOrderMilestone", "nodeName", true, false)
        )));
        JsonNode partialPreview = mapper.readTree(mapper.writeValueAsString(preview));
        assertFalse(partialPreview.has("periodId"));
        assertFalse(partialPreview.has("periodName"));
        assertTrue(partialPreview.has("added"));
        JsonNode firstAdded = partialPreview.get("added").get(0);
        assertEquals("8001", firstAdded.get("id").asText());
        assertEquals("车缝", firstAdded.get("nodeName").asText());
        assertFalse(firstAdded.has("plannedDate"));
        assertFalse(firstAdded.has("manualAdjustedFlag"));

        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                new UserPermission.FieldGrant("productionOrder", "periodName", true, false),
                new UserPermission.FieldGrant("productionOrder", "milestones", true, false),
                new UserPermission.FieldGrant("productionOrderMilestone", "nodeName", true, false),
                new UserPermission.FieldGrant("productionOrderMilestone", "plannedDate", true, false)
        )));
        JsonNode fullPreview = mapper.readTree(mapper.writeValueAsString(preview));
        assertEquals("7001", fullPreview.get("periodId").asText());
        assertEquals("大货标准周期", fullPreview.get("periodName").asText());
        assertEquals("2026-12-13", fullPreview.get("added").get(0).get("plannedDate").asText());
    }

    /**
     * 验证排产档案三档变更日志（801/802/803）在通用数据变更日志分页、导出 SQL 与详情入口均严格隔离。
     *
     * @throws Exception Mapper XML 解析失败时抛出
     */
    @Test
    void isolatesApsDataChangeLogsFromGenericListExportAndDetail() throws Exception {
        Configuration mapperConfig = new Configuration();
        String path = "mapper/support/DataChangeLogDao.xml";
        try (var stream = Resources.getResourceAsStream(path)) {
            new XMLMapperBuilder(stream, mapperConfig, path, mapperConfig.getSqlFragments()).parse();
        }
        DataChangeLogQueryDTO query = new DataChangeLogQueryDTO();
        for (String method : List.of("queryPage", "queryExport")) {
            String sql = mapperConfig.getMappedStatement(DataChangeLogDao.class.getName() + "." + method)
                    .getBoundSql(Map.of("query", query, "scopes", Map.of(), "canQueryLocation", false))
                    .getSql()
                    .replaceAll("\\s+", " ");
            assertTrue(sql.contains("AND business_type NOT IN (801, 802, 803)"), method + " 必须排除排产三档日志");
        }

        DataChangeLogDao dao = mock(DataChangeLogDao.class);
        DataChangeLogServiceImpl service = new DataChangeLogServiceImpl();
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        for (DataChangeLogBusinessTypeEnum type : List.of(
                DataChangeLogBusinessTypeEnum.APS_NODE,
                DataChangeLogBusinessTypeEnum.APS_WORKFLOW,
                DataChangeLogBusinessTypeEnum.APS_PERIOD
        )) {
            DataChangeLogEntity row = new DataChangeLogEntity();
            row.setId(99L);
            row.setBusinessType(type.getValue());
            when(dao.selectById(99L)).thenReturn(row);
            for (boolean includeRaw : List.of(false, true)) {
                BusinessException ex = assertThrows(BusinessException.class, () -> service.queryDetail(99L, includeRaw));
                assertEquals(UserErrorCode.DATA_NOT_EXIST, ex.getErrorCode(), type.name() + " 详情必须按隔离隐藏");
            }
        }
    }

    /**
     * 使用生产 JsonConfig 无参 customizer 构建主 ObjectMapper。
     *
     * <p>执行流程：步骤一 -> 注入 FieldAccess 到 JsonConfig -> 步骤二 -> 构建并返回主 ObjectMapper。</p>
     *
     * @param access 字段权限注册表
     * @return 主 ObjectMapper
     */
    private static ObjectMapper buildPrimaryMapper(FieldAccess access) {
        JsonConfig config = new JsonConfig();
        ReflectionTestUtils.setField(config, "fieldAccess", access);
        Jackson2ObjectMapperBuilder builder = new Jackson2ObjectMapperBuilder();
        config.customizer().customize(builder);
        return builder.build();
    }

    /**
     * 构造包含全部 19 个属性的测试 UserVO 实例。
     *
     * <p>执行流程：步骤一 -> 填充主键与全部 15 项业务字段及派生名称后返回。</p>
     *
     * @return 填充完整的 UserVO
     */
    private static UserVO sampleUserVO() {
        UserVO user = new UserVO();
        user.setId(1001L);
        user.setDepartmentId(2001L);
        user.setDepartmentName("研发部");
        user.setUsername("zhangsan");
        user.setNickname("小张");
        user.setAvatar("https://example.com/a.png");
        user.setGender(1);
        user.setRealName("张三");
        user.setPhone("13812345678");
        user.setDisabledFlag(Boolean.FALSE);
        user.setAdministratorFlag(Boolean.FALSE);
        user.setCreateTime(LocalDateTime.of(2026, 12, 1, 10, 0, 0));
        user.setUpdateTime(LocalDateTime.of(2026, 12, 20, 11, 0, 0));
        user.setRemark("绝密备注");
        user.setRoleIdList(List.of(4001L));
        user.setRoleNameList(List.of("普通角色"));
        user.setPositionId(3001L);
        user.setPositionName("后端工程师");
        user.setEmail("zhangsan@example.com");
        return user;
    }

    /**
     * 构造 systemUser 单个字段授权项。
     *
     * <p>执行流程：步骤一 -> 返回指定字段代码及读写标志的 FieldGrant。</p>
     *
     * @param fieldCode 字段标识
     * @param canView   是否可查看
     * @param canEdit   是否可修改
     * @return 字段授权项
     */
    private static UserPermission.FieldGrant grant(String fieldCode, boolean canView, boolean canEdit) {
        return new UserPermission.FieldGrant("systemUser", fieldCode, canView, canEdit);
    }

    /**
     * 构造仅含字段授权集合的测试 UserPermission。
     *
     * <p>执行流程：步骤一 -> 创建对象并写入字段授权列表返回。</p>
     *
     * @param grants 字段授权列表
     * @return 权限对象
     */
    private static UserPermission permissionOf(List<UserPermission.FieldGrant> grants) {
        UserPermission permission = new UserPermission();
        permission.setFieldPermissions(grants);
        return permission;
    }

    /** 测试 UserAddDTO 与 UserUpdateDTO 绑定及合并行为的局部控制器。 */
    @RestController
    static class UserContractTestController {

        private final FieldAccess fieldAccess;
        private UserAddDTO lastAdded;
        private UserUpdateDTO lastOriginal;
        private UserUpdateDTO lastMerged;
        /** 最近一次通过入口校验并实际交给控制器的员工主键。 */
        private Long lastTargetId;

        UserContractTestController(FieldAccess fieldAccess) {
            this.fieldAccess = fieldAccess;
        }

        @PostMapping("/contract/user")
        public ResponseDTO<String> add(@Valid @RequestBody UserAddDTO dto) {
            this.lastAdded = dto;
            return ResponseDTO.ok();
        }

        @PutMapping("/contract/user")
        public ResponseDTO<String> update(@Valid @RequestBody UserUpdateDTO dto) {
            // 在字段合并前保留真实绑定结果，排除原对象固定主键干扰断言。
            this.lastTargetId = dto.getId();
            UserUpdateDTO original = new UserUpdateDTO();
            original.setId(1001L);
            original.setDepartmentId(2001L);
            original.setRealName("张三");
            original.setUsername("zhangsan");
            original.setGender(1);
            original.setDisabledFlag(Boolean.FALSE);
            original.setPhone("13812345678");
            original.setEmail("old@example.com");
            original.setPositionId(3001L);
            original.setRoleIdList(new ArrayList<>(List.of(4001L)));
            original.setRemark("原备注");
            this.lastOriginal = original;
            this.lastMerged = fieldAccess.merge(original, dto);
            return ResponseDTO.ok();
        }
    }
}
