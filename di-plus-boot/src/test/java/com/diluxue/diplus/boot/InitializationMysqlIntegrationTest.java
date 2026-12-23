package com.diluxue.diplus.boot;

import com.diluxue.diplus.base.module.support.securityprotect.service.SecurityPasswordService;
import com.diluxue.diplus.boot.acceptance.MysqlInitializationResources;
import com.diluxue.diplus.boot.module.system.user.service.impl.UserServiceImpl;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.sql.ResultSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 正式初始化结构、超级管理员种子及授权表基线的真实 MySQL 只读验收测试。
 *
 * @author lzl
 * @since 2026/12/21
 */
@Tag("integration")
class InitializationMysqlIntegrationTest {

    /**
     * 只读核对已导入正式新库的 66 张表、默认管理员与 ADMIN 角色关系、新增授权表索引及未预授操作基线。
     *
     * 执行流程：步骤一 -> 通过受控数据源建立只读连接（不触发旧样本初始化） ->
     * 步骤二 -> 校验 66 张正式表与用户表活跃唯一索引 ->
     * 步骤三 -> 校验默认管理员密码、ADMIN 角色关系、数据范围与根部门种子 ->
     * 步骤四 -> 校验新增两张授权表结构、四条唯一索引与空表基线 ->
     * 步骤五 -> 校验两项新增操作登记且未预授，同时保留菜单层级、安全配置与审计权限检查。
     *
     * @throws Exception 数据库连接或查询异常时抛出
     */
    @Test
    void formalSchemaAndSeedCreateUsableAdminAndPermissionRelations() throws Exception {
        // 使用受控数据源直接打开只读连接，避免调用会初始化旧样本脚本的 open() 入口
        try (var connection = MysqlInitializationResources.dataSource().getConnection();
             var statement = connection.createStatement()) {
            // 将验收会话固定为只读模式，确保不修改用户已导入的新库状态
            connection.setReadOnly(true);

            // 正式初始化包括 12 张系统管理表、25 张公共支撑表、19 张产品表与 10 张物料表，共计 66 张基础表
            try (ResultSet result = statement.executeQuery(
                    "SELECT COUNT(*) FROM information_schema.tables "
                            + "WHERE table_schema = DATABASE() AND table_type = 'BASE TABLE'")) {
                assertTrue(result.next());
                assertEquals(66, result.getInt(1));
            }

            // 核对默认根部门种子存在且未删除
            try (ResultSet result = statement.executeQuery(
                    "SELECT COUNT(*) FROM department WHERE id = 1 AND parent_id = 0 AND deleted = 0")) {
                assertTrue(result.next());
                assertEquals(1, result.getInt(1));
            }

            // 核对默认超级管理员账号、密码哈希及有效状态
            try (ResultSet result = statement.executeQuery(
                    "SELECT user_uid, password, active_username, administrator_flag, disabled_flag, deleted "
                            + "FROM `user` WHERE username = 'admin'")) {
                assertTrue(result.next());
                // 用盐值密码校验函数核实初始化密码摘要可用
                assertTrue(SecurityPasswordService.matchesPwd(
                        new UserServiceImpl().generateSaltPassword("DiPlus@2026_Admin", result.getString(1)),
                        result.getString(2)));
                assertEquals("admin", result.getString(3));
                assertEquals(1, result.getInt(4));
                assertEquals(0, result.getInt(5));
                assertEquals(0, result.getInt(6));
            }

            // 核对默认超级管理员已关联 ADMIN 角色，且 ADMIN 角色具备用户管理全量范围
            try (ResultSet result = statement.executeQuery(
                    "SELECT COUNT(*) FROM user_role ur "
                            + "JOIN `user` u ON u.id = ur.user_id AND u.deleted = 0 "
                            + "JOIN role r ON r.id = ur.role_id AND r.deleted = 0 "
                            + "JOIN role_data_scope rds ON rds.role_id = r.id AND rds.deleted = 0 "
                            + "WHERE ur.deleted = 0 AND u.username = 'admin' AND r.role_code = 'ADMIN' "
                            + "AND rds.data_scope_type = 1 AND rds.view_type = 10")) {
                assertTrue(result.next());
                assertEquals(1, result.getInt(1));
            }

            // 核对用户表两条活跃唯一索引存在
            try (ResultSet result = statement.executeQuery(
                    "SELECT COUNT(DISTINCT index_name) FROM information_schema.statistics "
                            + "WHERE table_schema = DATABASE() AND table_name = 'user' AND non_unique = 0 "
                            + "AND index_name IN ('uk_user_username', 'uk_user_phone')")) {
                assertTrue(result.next());
                assertEquals(2, result.getInt(1));
            }

            // 核对两张新增授权表存在且使用平台统一排序规则 utf8mb4_0900_as_cs
            try (ResultSet result = statement.executeQuery(
                    "SELECT COUNT(*) FROM information_schema.tables "
                            + "WHERE table_schema = DATABASE() AND table_type = 'BASE TABLE' "
                            + "AND table_collation = 'utf8mb4_0900_as_cs' "
                            + "AND table_name IN ('user_direct_permission', 'role_field_permission')")) {
                assertTrue(result.next());
                assertEquals(2, result.getInt(1));
            }

            // 核对用户直接授权表的三条唯一索引均已建立且为唯一索引
            try (ResultSet result = statement.executeQuery(
                    "SELECT COUNT(DISTINCT index_name) FROM information_schema.statistics "
                            + "WHERE table_schema = DATABASE() AND table_name = 'user_direct_permission' AND non_unique = 0 "
                            + "AND index_name IN ('uk_user_direct_permission_menu', "
                            + "'uk_user_direct_permission_scope', 'uk_user_direct_permission_field')")) {
                assertTrue(result.next());
                assertEquals(3, result.getInt(1));
            }

            // 核对角色字段授权表的唯一索引已建立且为唯一索引
            try (ResultSet result = statement.executeQuery(
                    "SELECT COUNT(DISTINCT index_name) FROM information_schema.statistics "
                            + "WHERE table_schema = DATABASE() AND table_name = 'role_field_permission' AND non_unique = 0 "
                            + "AND index_name = 'uk_role_field_permission'")) {
                assertTrue(result.next());
                assertEquals(1, result.getInt(1));
            }

            // 核对两张新增授权表在新库未手工配置前均为空
            try (ResultSet result = statement.executeQuery(
                    "SELECT (SELECT COUNT(*) FROM user_direct_permission) "
                            + "+ (SELECT COUNT(*) FROM role_field_permission)")) {
                assertTrue(result.next());
                assertEquals(0, result.getInt(1));
            }

            // 核对两项新增操作已分别挂载在 USER 与 ROLE 页面下，且前后端权限码一致
            try (ResultSet result = statement.executeQuery(
                    "SELECT COUNT(DISTINCT m.api_perms) FROM menu m "
                            + "JOIN menu p ON p.id = m.parent_id AND p.id = m.context_menu_id AND p.deleted = 0 "
                            + "WHERE m.deleted = 0 AND m.menu_type = 3 AND m.api_perms = m.web_perms "
                            + "AND ((m.api_perms = 'system:user:permission:update' AND p.menu_no = 'USER') "
                            + "OR (m.api_perms = 'system:role:field:update' AND p.menu_no = 'ROLE'))")) {
                assertTrue(result.next());
                assertEquals(2, result.getInt(1));
            }

            // 核对两项新增操作未预授给任何角色，必须由管理员后续手工配置
            try (ResultSet result = statement.executeQuery(
                    "SELECT COUNT(*) FROM role_menu rm "
                            + "JOIN menu m ON m.id = rm.menu_id AND m.deleted = 0 "
                            + "WHERE rm.deleted = 0 "
                            + "AND m.api_perms IN ('system:user:permission:update', 'system:role:field:update')")) {
                assertTrue(result.next());
                assertEquals(0, result.getInt(1));
            }

            // 核对所有有效菜单的父节点层级完整，不存在悬空父引用
            try (ResultSet result = statement.executeQuery(
                    "SELECT COUNT(*) FROM menu m "
                            + "LEFT JOIN menu p ON p.id = m.parent_id AND p.deleted = 0 "
                            + "WHERE m.deleted = 0 AND m.parent_id <> 0 AND p.id IS NULL")) {
                assertTrue(result.next());
                assertEquals(0, result.getInt(1));
            }

            // 核对底座授权，产品及物料菜单由管理员后续分配
            try (ResultSet result = statement.executeQuery(
                    "SELECT COUNT(*) FROM menu m "
                            + "LEFT JOIN role_menu rm ON rm.menu_id = m.id AND rm.deleted = 0 "
                            + "LEFT JOIN role r ON r.id = rm.role_id AND r.deleted = 0 AND r.role_code = 'ADMIN' "
                            + "WHERE m.deleted = 0 "
                            + "AND COALESCE(m.api_perms, '') NOT IN ('system:user:permission:update', 'system:role:field:update') "
                            + "AND LEFT(COALESCE(m.menu_no,''),8) <> 'PRODUCT_' AND LEFT(COALESCE(m.api_perms,''),8) <> 'product:' "
                            + "AND LEFT(COALESCE(m.menu_no,''),9) <> 'MATERIAL_' AND LEFT(COALESCE(m.api_perms,''),9) <> 'material:' "
                            + "AND COALESCE(m.menu_no,'') <> 'SUPPORT_BIZ_NO' AND COALESCE(m.api_perms,'') <> 'support:bizNo:query' "
                            + "AND r.id IS NULL")) {
                assertTrue(result.next());
                assertEquals(0, result.getInt(1));
            }

            // 通用单号归属系统支撑，原序列号隐藏且保留定义。
            try (ResultSet result = statement.executeQuery(
                    "SELECT COUNT(*) FROM menu m JOIN menu p ON p.id=m.parent_id WHERE m.deleted=0 AND p.menu_no='SUPPORT_ROOT' "
                            + "AND ((m.menu_no='SUPPORT_BIZ_NO' AND m.visible_flag=1) OR (m.menu_no='SUPPORT_SERIAL_NUMBER' AND m.visible_flag=0))")) {
                assertTrue(result.next());
                assertEquals(2, result.getInt(1));
            }

            // 全量新库要包含完整物料目录、页面和操作，禁止默认预授。
            try (ResultSet result = statement.executeQuery(
                    "SELECT COUNT(*), COUNT(rm.id) FROM menu m LEFT JOIN role_menu rm ON rm.menu_id=m.id AND rm.deleted=0 "
                            + "WHERE m.deleted=0 AND (LEFT(m.menu_no,9)='MATERIAL_' OR LEFT(m.api_perms,9)='material:')")) {
                assertTrue(result.next());
                assertEquals(32, result.getInt(1));
                assertEquals(0, result.getInt(2));
            }

            // 核对三级等保配置种子有效且为合法 JSON
            try (ResultSet result = statement.executeQuery(
                    "SELECT COUNT(*) FROM config "
                            + "WHERE config_key = 'level3_protect_config' AND deleted = 0 AND JSON_VALID(config_value) = 1")) {
                assertTrue(result.next());
                assertEquals(1, result.getInt(1));
            }

            // 核对数据变更原始快照与异常堆栈两项审计权限挂接正确并已授予 ADMIN 角色
            try (ResultSet result = statement.executeQuery(
                    "SELECT COUNT(DISTINCT m.api_perms) FROM menu m "
                            + "JOIN menu p ON p.id = m.parent_id AND p.deleted = 0 "
                            + "JOIN role_menu rm ON rm.menu_id = m.id AND rm.deleted = 0 "
                            + "JOIN role r ON r.id = rm.role_id AND r.deleted = 0 AND r.role_code = 'ADMIN' "
                            + "WHERE m.deleted = 0 "
                            + "AND ((m.api_perms = 'support:dataChangeLog:raw' AND p.menu_no = 'SUPPORT_DATA_CHANGE_LOG') "
                            + "OR (m.api_perms = 'support:errorLog:stack' AND p.menu_no = 'SUPPORT_ERROR_LOG'))")) {
                assertTrue(result.next());
                assertEquals(2, result.getInt(1));
            }
        }
    }
}
