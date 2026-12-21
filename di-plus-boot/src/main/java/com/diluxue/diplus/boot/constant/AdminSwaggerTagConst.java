package com.diluxue.diplus.boot.constant;

import com.diluxue.diplus.base.constant.SwaggerTagConst;

/**
 * 管理端接口文档分组常量定义。
 *
 * @author lzl
 * @since 2026-08-19
 */
public class AdminSwaggerTagConst extends SwaggerTagConst {

    /**
     * 系统管理模块接口文档分组。
     */
    public static class System {

        /** 员工登录认证分组。 */
        public static final String SYSTEM_LOGIN = "系统-员工登录";

        /** 部门管理分组。 */
        public static final String SYSTEM_DEPARTMENT = "系统-部门管理";

        /** 用户账号管理分组。 */
        public static final String SYSTEM_USER = "系统-用户管理";

        /** 系统用户分组管理分组。 */
        public static final String SYSTEM_USER_GROUP = "系统-用户分组";

        /** 系统菜单管理分组。 */
        public static final String SYSTEM_MENU = "系统-菜单";

        /** 系统数据范围元数据分组。 */
        public static final String SYSTEM_DATA_SCOPE = "系统-数据范围";

        /** 系统角色管理分组。 */
        public static final String SYSTEM_ROLE = "系统-角色";

        /** 角色数据范围配置分组。 */
        public static final String SYSTEM_ROLE_DATA_SCOPE = "系统-角色-数据范围";

        /** 角色成员关系管理分组。 */
        public static final String SYSTEM_ROLE_USER = "系统-角色-用户";

        /** 角色菜单授权分组。 */
        public static final String SYSTEM_ROLE_MENU = "系统-角色-菜单";

        /** 职务岗位管理分组。 */
        public static final String SYSTEM_POSITION = "系统-职务管理";

        /** 系统消息管理分组。 */
        public static final String SYSTEM_MESSAGE = "系统-消息";
    }
}
