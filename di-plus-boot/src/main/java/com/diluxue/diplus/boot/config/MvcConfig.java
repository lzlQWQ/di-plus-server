package com.diluxue.diplus.boot.config;

import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.config.SwaggerConfig;
import com.diluxue.diplus.boot.interceptor.AuthInterceptor;
import com.diluxue.diplus.boot.module.system.department.domain.vo.DepartmentTreeVO;
import com.diluxue.diplus.boot.module.system.department.domain.vo.DepartmentVO;
import com.diluxue.diplus.boot.module.system.role.domain.vo.RoleSelectedVO;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserAddDTO;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserUpdateDTO;
import com.diluxue.diplus.boot.module.system.user.domain.vo.UserVO;
import com.diluxue.diplus.boot.module.system.usergroup.domain.vo.UserGroupMemberVO;
import jakarta.annotation.Resource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * web相关配置
 *
 * @author lzl
 * @date 2026-08-19
 */
@Configuration
public class MvcConfig implements WebMvcConfigurer {

    @Resource
    private AuthInterceptor authInterceptor;

    /**
     * 注册并启动校验全部接入字段级权限的业务模型类型，建立只读字段映射注册表。
     *
     * <p>执行流程：步骤一 -> 传入员工展示、新增/编辑输入与关联展示类型构造 FieldAccess（启动校验不通过立即阻断启动） ->
     * 步骤二 -> 将注册表绑定为静态默认实例供 ExcelUtil 与无参 JsonConfig 共享 -> 步骤三 -> 返回容器单例。</p>
     *
     * @return 启动校验通过的只读字段权限注册表
     */
    @Bean
    public static FieldAccess fieldAccess() {
        // 统一登记用户管理主视图、输入契约及关联展示视图，任何漏分类、别名冲突或只读写入均阻止启动。
        FieldAccess access = new FieldAccess(
                UserVO.class,
                UserAddDTO.class,
                UserUpdateDTO.class,
                UserGroupMemberVO.class,
                RoleSelectedVO.class,
                DepartmentVO.class,
                DepartmentTreeVO.class
        );
        // 同步绑定静态默认注册表，使静态导出入口与主 JSON 配置复用同一份只读映射。
        FieldAccess.setDefault(access);
        return access;
    }



    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authInterceptor)
                .excludePathPatterns(SwaggerConfig.SWAGGER_WHITELIST)
                .addPathPatterns("/**");
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("doc.html").addResourceLocations("classpath:/META-INF/resources/");
        registry.addResourceHandler("/webjars/**").addResourceLocations("classpath:/META-INF/resources/webjars/");
    }

}
