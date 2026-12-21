package com.diluxue.diplus.boot;

import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.role.service.RoleDataScopeService;
import com.diluxue.diplus.boot.acceptance.MysqlInitializationResources;
import com.diluxue.diplus.boot.module.system.user.service.impl.UserServiceImpl;
import com.diluxue.diplus.base.module.support.securityprotect.service.SecurityPasswordService;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import java.sql.ResultSet;
import static org.junit.jupiter.api.Assertions.*;

/** 正式初始化结构、模板账号摘要及菜单关联的真实 MySQL 验收源码。 @author Codex @since 2026/10/21 */
@Tag("integration")
class InitializationMysqlIntegrationTest {
    /** 初始化后核对域组合索引、超管和所有权限关系；结果保留供复核。 */
    @Test
    void formalSchemaAndSeedCreateUsableAdminAndPermissionRelations() throws Exception {
        try (var connection = MysqlInitializationResources.open(); var statement = connection.createStatement()) {
            // 正式初始化包括系统、公共支撑与产品分类，共 34 张表。
            try (ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE() AND table_type='BASE TABLE' AND table_name NOT LIKE 'auth_t2_relation_%'")) {
                // 首行计数必须与正式 schema 的领域边界一致。
                assertTrue(result.next());
                assertEquals(34, result.getInt(1));
            }
            // 商城菜单、权限和专用字典不在首次初始化种子内。
            try (ResultSet result = statement.executeQuery("SELECT (SELECT COUNT(*) FROM menu WHERE menu_no IN ('MALL','MALL_GOODS','MALL_CATEGORY') OR api_perms REGEXP '(^|,)[[:space:]]*mall:' OR web_perms REGEXP '(^|,)[[:space:]]*mall:') + (SELECT COUNT(*) FROM dict WHERE dict_code='GOODS_PLACE')")) {
                // 核对种子边界，不修改线上原有字典。
                assertTrue(result.next());
                assertEquals(0, result.getInt(1));
            }
            // 产品分类完整字段、生成列和三个业务索引与正式方案一致。
            try (ResultSet result = statement.executeQuery("SELECT COUNT(*),SUM(COLUMN_NAME='active_category_name' AND EXTRA='STORED GENERATED') FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='product_category'")) {
                assertTrue(result.next()); assertEquals(14, result.getInt(1)); assertEquals(1, result.getInt(2));
            }
            try (ResultSet result = statement.executeQuery("SELECT COUNT(DISTINCT INDEX_NAME) FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='product_category' AND INDEX_NAME IN ('uk_category_live_name','idx_business_parent_live','idx_business_live_sort')")) {
                assertTrue(result.next()); assertEquals(3, result.getInt(1));
            }
            // 分类菜单使用产品目录，五项权限均关联同一个菜单并授予平台管理员。
            try (ResultSet result = statement.executeQuery("SELECT COUNT(DISTINCT m.api_perms) FROM menu m JOIN menu c ON c.id=m.parent_id AND c.id=m.context_menu_id AND c.deleted=0 JOIN menu p ON p.id=c.parent_id AND p.deleted=0 JOIN role_menu rm ON rm.menu_id=m.id AND rm.deleted=0 JOIN role r ON r.id=rm.role_id AND r.deleted=0 WHERE m.deleted=0 AND p.menu_no='PRODUCT_ROOT' AND c.menu_no='PRODUCT_CATEGORY' AND c.component='/business/product/product-category/list.vue' AND c.path='/product/category/list' AND r.role_code='PLATFORM_ADMIN' AND m.api_perms=m.web_perms AND m.api_perms IN ('product:category:list','product:category:add','product:category:update','product:category:status','product:category:delete')")) {
                assertTrue(result.next()); assertEquals(5, result.getInt(1));
            }
            try (ResultSet result = statement.executeQuery("SELECT user_uid,password,active_username,administrator_flag,disabled_flag,deleted FROM user WHERE account_domain='ADMIN' AND username='admin'")) {
                assertTrue(result.next());
                assertTrue(SecurityPasswordService.matchesPwd(new UserServiceImpl().generateSaltPassword("DiPlus@2026_Admin", result.getString(1)), result.getString(2)));
                assertEquals("admin", result.getString(3));
                assertEquals(1, result.getInt(4));
                assertEquals(0, result.getInt(5));
                assertEquals(0, result.getInt(6));
            }
            try (ResultSet result = statement.executeQuery("SELECT COUNT(DISTINCT index_name) FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='user' AND index_name IN ('uk_user_domain_phone','uk_user_domain_username','uk_user_domain_wx_openid')")) {
                assertTrue(result.next()); assertEquals(3, result.getInt(1));
            }
            try (ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM menu m LEFT JOIN menu p ON p.id=m.parent_id AND p.deleted=0 WHERE m.deleted=0 AND m.parent_id<>0 AND p.id IS NULL")) {
                assertTrue(result.next()); assertEquals(0, result.getInt(1));
            }
            try (ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM menu m LEFT JOIN role_menu rm ON rm.menu_id=m.id AND rm.deleted=0 LEFT JOIN role r ON r.id=rm.role_id AND r.deleted=0 AND r.role_code='PLATFORM_ADMIN' WHERE m.deleted=0 AND r.id IS NULL")) {
                assertTrue(result.next()); assertEquals(0, result.getInt(1));
            }
            try (ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM config WHERE config_key='level3_protect_config' AND deleted=0 AND JSON_VALID(config_value)=1")) {
                assertTrue(result.next()); assertEquals(1, result.getInt(1));
            }
            try (ResultSet result = statement.executeQuery("SELECT COUNT(DISTINCT m.api_perms) FROM menu m JOIN menu p ON p.id=m.parent_id AND p.deleted=0 JOIN role_menu rm ON rm.menu_id=m.id AND rm.deleted=0 JOIN role r ON r.id=rm.role_id AND r.deleted=0 AND r.role_code='PLATFORM_ADMIN' WHERE m.deleted=0 AND ((m.api_perms='support:dataChangeLog:raw' AND p.menu_no='SUPPORT_DATA_CHANGE_LOG') OR (m.api_perms='support:errorLog:stack' AND p.menu_no='SUPPORT_ERROR_LOG'))")) {
                assertTrue(result.next()); assertEquals(2, result.getInt(1));
            }
        }
    }
}
