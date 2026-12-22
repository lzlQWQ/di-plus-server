package com.diluxue.diplus.boot.module.system.support;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.support.helpdoc.controller.admin.AdminHelpDocController;
import com.diluxue.diplus.boot.module.system.datascope.controller.admin.DataScopeController;
import com.diluxue.diplus.boot.module.system.position.controller.admin.PositionController;
import com.diluxue.diplus.boot.module.system.menu.controller.admin.MenuController;
import com.diluxue.diplus.boot.module.system.menu.domain.dto.MenuUpdateDTO;
import com.diluxue.diplus.boot.module.system.role.controller.admin.RoleController;
import com.diluxue.diplus.boot.module.system.role.controller.admin.RoleDataScopeController;
import com.diluxue.diplus.boot.module.system.role.controller.admin.RoleFieldPermissionController;
import com.diluxue.diplus.boot.module.system.role.controller.admin.RoleMenuController;
import com.diluxue.diplus.boot.module.system.role.controller.admin.UserRoleController;
import com.diluxue.diplus.boot.module.system.role.domain.dto.RoleDataScopeUpdateDTO;
import com.diluxue.diplus.boot.module.system.role.domain.dto.RoleFieldPermissionUpdateDTO;
import com.diluxue.diplus.boot.module.system.role.domain.dto.RoleMenuUpdateDTO;
import com.diluxue.diplus.boot.module.system.user.controller.admin.UserDirectPermissionController;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserDirectPermissionUpdateDTO;
import com.diluxue.diplus.base.common.domain.ValidateList;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 验证菜单中已有的编辑权限可以读取编辑所需的数据。
 *
 * @author Codex
 * @since 2026/11/10
 */
class MenuReadPermissionContractTest {

    /**
     * 职务操作必须检查对应权限，单条和批量删除使用同一权限。
     * 执行流程：步骤一 -> 定义操作与权限关系 -> 步骤二 -> 读取真实端点 -> 步骤三 -> 检查权限域和权限编码。
     */
    @Test
    void positionOperationsRequireTheirOwnPermissions() {
        // 标准操作与授权点的对应关系，删除的两个入口保持一致。
        Map<String, String> permissions = Map.of("queryPage", "system:position:query", "add", "system:position:add",
                "update", "system:position:update", "delete", "system:position:delete", "batchDelete", "system:position:delete");
        // 逐项核对真实控制器，避免漏掉某个写入入口。
        for (Method method : PositionController.class.getDeclaredMethods()) {
            // 列表供员工表单共用，单独检查其授权规则。
            if (!permissions.containsKey(method.getName())) {
                continue;
            }
            // 读取端点实际使用的权限注解。
            SaCheckPermission permission = method.getAnnotation(SaCheckPermission.class);
            // 缺少权限声明必须使测试失败。
            assertNotNull(permission, method.getName());
            // 后台操作只接受后台权限域。
            assertEquals("admin", permission.type());
            // 查询、新增、修改与删除不能互相代替。
            assertArrayEquals(new String[]{permissions.get(method.getName())}, permission.value());
        }
    }

    /**
     * 员工维护者可以读取职务选项，不需要另配职务管理权限。
     * 执行流程：步骤一 -> 读取既有列表端点 -> 步骤二 -> 检查任一权限通过规则 -> 步骤三 -> 检查允许的权限和后台权限域。
     *
     * @throws NoSuchMethodException 既有端点不存在时使测试失败
     */
    @Test
    void userEditorCanReadPositionsWithoutPositionManagementPermission() throws NoSuchMethodException {
        // 使用 PositionSelect 原有调用的真实列表端点。
        SaCheckPermission permission = PositionController.class.getMethod("queryList").getAnnotation(SaCheckPermission.class);
        // 读取选项需要明确授权。
        assertNotNull(permission);
        // 员工新增与编辑权限均可独立读取选项。
        assertEquals(SaMode.OR, permission.mode());
        // 保留职务查询和员工维护用途，不接受作业角色权限。
        assertArrayEquals(new String[]{"system:position:query", "system:user:add", "system:user:update"}, permission.value());
        // 工作人员端凭证不能满足后台权限域。
        assertEquals("admin", permission.type());
    }

    /**
     * 菜单和角色数据不能只凭登录就读取。
     * 执行流程：步骤一 -> 遍历真实控制器 -> 步骤二 -> 找到查询端点 -> 步骤三 -> 检查后台功能权限声明。
     */
    @Test
    void menuAndRoleReadsRequireBusinessPermission() {
        // 本次核实有独立业务读取入口的系统控制器。
        Class<?>[] controllers = {MenuController.class, RoleController.class, RoleMenuController.class,
                RoleDataScopeController.class, RoleFieldPermissionController.class, UserRoleController.class,
                UserDirectPermissionController.class};
        // 逐个检查详情、列表和树等真实读取方法。
        for (Class<?> controller : controllers) {
            // 避免在测试中另造一套与真实端点脱节的权限定义。
            for (Method method : controller.getDeclaredMethods()) {
                // 本用例限定读取端点，不涉及原有写入契约。
                if (!method.getName().startsWith("query")) {
                    continue;
                }
                // 每项业务读取必须有权限声明。
                SaCheckPermission permission = method.getAnnotation(SaCheckPermission.class);
                // 遗漏端点时给出具体控制器和方法。
                assertNotNull(permission, controller.getSimpleName() + "." + method.getName());
                // 后台业务读取不接受工作人员端权限域。
                assertEquals("admin", permission.type());
            }
        }
    }

    /**
     * 数据范围编辑者可以读取可选范围，原角色查询权限继续可用。
     * 执行流程：读取真实端点注解 -> 检查管理端权限域 -> 检查任一权限通过的规则及允许的权限清单。
     *
     * @throws NoSuchMethodException 真实端点方法不存在时使测试失败
     */
    @Test
    void dataScopeEditorCanReadAvailableScopes() throws NoSuchMethodException {
        // 直接检查真实 Controller，避免另建一套与实际端点脱节的权限定义。
        SaCheckPermission permission = DataScopeController.class.getMethod("queryList").getAnnotation(SaCheckPermission.class);
        // 读取端点必须保留权限校验。
        assertNotNull(permission);
        // 只能使用管理员权限域。
        assertEquals("admin", permission.type());
        // 菜单中的数据范围编辑权限不依赖额外的角色查询授权。
        assertEquals(SaMode.OR, permission.mode());
        // 保留原授权，只补上读取编辑选项所需的既有功能权限。
        assertArrayEquals(new String[]{"system:role:query", "system:role:dataScope:update"}, permission.value());
    }

    /**
     * 帮助编辑者可以读取详情，新增入口原有权限继续可用。
     * 执行流程：读取详情端点注解 -> 检查管理端权限域 -> 检查新增与更新权限按任一通过规则生效。
     *
     * @throws NoSuchMethodException 真实端点方法不存在时使测试失败
     */
    @Test
    void helpDocEditorCanReadFormDetails() throws NoSuchMethodException {
        // 直接读取实际编辑表单调用的详情端点。
        SaCheckPermission permission = AdminHelpDocController.class.getMethod("queryDetail", Long.class).getAnnotation(SaCheckPermission.class);
        // 详情读取仍需要明确授权。
        assertNotNull(permission);
        // 用户端登录不能满足管理员权限域。
        assertEquals("admin", permission.type());
        // 编辑不应要求同时具备新增权限。
        assertEquals(SaMode.OR, permission.mode());
        // 只接受新增与更新权限，不扩大到删除或列表查询权限。
        assertArrayEquals(new String[]{"support:helpDoc:add", "support:helpDoc:update"}, permission.value());
    }

    /**
     * 核对角色字段权限、个人授权、角色列表及关键授权写入端点的准入权限、防重与审计注解契约。
     *
     * <p>执行流程：步骤一 -> 核对仅角色查询与仅字段配置对角色字段 GET/PUT 及角色列表的准入 ->
     * 步骤二 -> 核对个人授权读写严格限定 system:user:permission:update（不可被员工编辑权替代） ->
     * 步骤三 -> 核对角色字段、个人授权、角色菜单、角色范围、角色删除及菜单更新/删除的 @RepeatSubmit 与 @OperateLog。</p>
     *
     * @throws NoSuchMethodException 真实控制器端点不存在时使测试失败
     */
    @Test
    void fieldAndDirectPermissionEndpointsEnforceAccessControlRepeatSubmitAndAudit() throws NoSuchMethodException {
        // 1. 角色字段权限 GET 允许角色查询或字段配置，PUT 只允许字段配置且具备防重与审计
        Method roleFieldQuery = RoleFieldPermissionController.class.getMethod("queryDetail", Long.class);
        SaCheckPermission roleFieldQueryPerm = roleFieldQuery.getAnnotation(SaCheckPermission.class);
        assertNotNull(roleFieldQueryPerm);
        assertEquals("admin", roleFieldQueryPerm.type());
        assertEquals(SaMode.OR, roleFieldQueryPerm.mode());
        assertArrayEquals(new String[]{"system:role:query", "system:role:field:update"}, roleFieldQueryPerm.value());

        Method roleFieldUpdate = RoleFieldPermissionController.class.getMethod("update", RoleFieldPermissionUpdateDTO.class);
        SaCheckPermission roleFieldUpdatePerm = roleFieldUpdate.getAnnotation(SaCheckPermission.class);
        assertNotNull(roleFieldUpdatePerm);
        assertEquals("admin", roleFieldUpdatePerm.type());
        assertArrayEquals(new String[]{"system:role:field:update"}, roleFieldUpdatePerm.value());
        assertNotNull(roleFieldUpdate.getAnnotation(RepeatSubmit.class));
        assertNotNull(RoleFieldPermissionController.class.getAnnotation(OperateLog.class));

        // 2. 角色列表新增允许 system:role:field:update，保留原有角色和员工表单权限
        SaCheckPermission roleListPerm = RoleController.class.getMethod("queryList").getAnnotation(SaCheckPermission.class);
        assertNotNull(roleListPerm);
        assertEquals(SaMode.OR, roleListPerm.mode());
        Set<String> roleListValues = Set.of(roleListPerm.value());
        assertTrue(roleListValues.contains("system:role:field:update"));
        assertTrue(roleListValues.contains("system:role:query"));
        assertTrue(roleListValues.contains("system:user:add"));
        assertTrue(roleListValues.contains("system:user:update"));

        // 3. 个人授权 GET 与 PUT 均严格限定 system:user:permission:update，员工编辑权不能代替
        Method directQuery = UserDirectPermissionController.class.getMethod("queryDetail", Long.class);
        SaCheckPermission directQueryPerm = directQuery.getAnnotation(SaCheckPermission.class);
        assertNotNull(directQueryPerm);
        assertEquals("admin", directQueryPerm.type());
        assertArrayEquals(new String[]{"system:user:permission:update"}, directQueryPerm.value());
        assertFalse(Arrays.asList(directQueryPerm.value()).contains("system:user:update"));

        Method directUpdate = UserDirectPermissionController.class.getMethod("update", UserDirectPermissionUpdateDTO.class);
        SaCheckPermission directUpdatePerm = directUpdate.getAnnotation(SaCheckPermission.class);
        assertNotNull(directUpdatePerm);
        assertEquals("admin", directUpdatePerm.type());
        assertArrayEquals(new String[]{"system:user:permission:update"}, directUpdatePerm.value());
        assertNotNull(directUpdate.getAnnotation(RepeatSubmit.class));
        assertNotNull(UserDirectPermissionController.class.getAnnotation(OperateLog.class));

        // 4. 角色菜单、角色范围、角色删除及菜单编辑/批量删除均补齐防重与审计
        assertNotNull(RoleMenuController.class.getAnnotation(OperateLog.class));
        assertNotNull(RoleMenuController.class.getMethod("update", RoleMenuUpdateDTO.class).getAnnotation(RepeatSubmit.class));
        assertNotNull(RoleDataScopeController.class.getAnnotation(OperateLog.class));
        assertNotNull(RoleDataScopeController.class.getMethod("update", RoleDataScopeUpdateDTO.class).getAnnotation(RepeatSubmit.class));

        Method roleDelete = RoleController.class.getMethod("delete", Long.class);
        assertNotNull(roleDelete.getAnnotation(RepeatSubmit.class));
        assertNotNull(roleDelete.getAnnotation(OperateLog.class));

        Method menuUpdate = MenuController.class.getMethod("update", MenuUpdateDTO.class);
        assertNotNull(menuUpdate.getAnnotation(RepeatSubmit.class));
        assertNotNull(menuUpdate.getAnnotation(OperateLog.class));

        Method menuDelete = MenuController.class.getMethod("batchDelete", ValidateList.class);
        assertNotNull(menuDelete.getAnnotation(RepeatSubmit.class));
        assertNotNull(menuDelete.getAnnotation(OperateLog.class));
    }
}
