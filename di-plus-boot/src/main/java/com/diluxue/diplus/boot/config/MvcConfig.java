package com.diluxue.diplus.boot.config;

import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemExcelVO;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.domain.vo.MaterialItemExcelVO;
import com.diluxue.diplus.boot.module.support.bizno.domain.vo.BizNoVO;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.config.SwaggerConfig;
import com.diluxue.diplus.boot.interceptor.AuthInterceptor;
import com.diluxue.diplus.boot.interceptor.PageSizeInterceptor;
import com.diluxue.diplus.boot.module.business.material.category.domain.dto.MaterialCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.material.conversion.domain.dto.MaterialConversionAddDTO;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialItemAddDTO;
import com.diluxue.diplus.boot.module.business.product.brand.domain.dto.ProductBrandAddDTO;
import com.diluxue.diplus.boot.module.business.material.category.domain.dto.MaterialCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.conversion.domain.dto.MaterialConversionUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialItemUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.brand.domain.dto.ProductBrandUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.category.domain.vo.MaterialCategoryVO;
import com.diluxue.diplus.boot.module.business.material.conversion.domain.vo.MaterialConversionVO;
import com.diluxue.diplus.boot.module.business.material.item.domain.vo.MaterialItemVO;
import com.diluxue.diplus.boot.module.business.product.brand.domain.vo.ProductBrandVO;
import com.diluxue.diplus.boot.module.business.product.category.domain.dto.ProductCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.product.category.domain.dto.ProductCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.category.domain.vo.ProductCategoryVO;
import com.diluxue.diplus.boot.module.business.product.color.domain.dto.ProductColorAddDTO;
import com.diluxue.diplus.boot.module.business.product.color.domain.dto.ProductColorUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.color.domain.vo.ProductColorVO;
import com.diluxue.diplus.boot.module.business.product.colorcategory.domain.dto.ProductColorCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.product.colorcategory.domain.dto.ProductColorCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.colorcategory.domain.vo.ProductColorCategoryVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemBrandVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemColorVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemImageVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemSizeVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductSetPartVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductSetSkuVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductSkuVO;
import com.diluxue.diplus.boot.module.business.product.size.domain.dto.ProductSizeAddDTO;
import com.diluxue.diplus.boot.module.business.product.size.domain.dto.ProductSizeUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.size.domain.vo.ProductSizeVO;
import com.diluxue.diplus.boot.module.business.product.sizegroup.domain.dto.ProductSizeGroupAddDTO;
import com.diluxue.diplus.boot.module.business.product.sizegroup.domain.dto.ProductSizeGroupUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.sizegroup.domain.vo.ProductSizeGroupVO;
import com.diluxue.diplus.boot.module.business.product.style.domain.dto.ProductStyleAddDTO;
import com.diluxue.diplus.boot.module.business.product.style.domain.dto.ProductStyleUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.style.domain.vo.ProductStyleVO;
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

    @Resource
    private PageSizeInterceptor pageSizeInterceptor;

    /**
     * 注册并启动校验全部接入字段级权限的业务模型类型，建立只读字段映射注册表。
     *
     * <p>执行流程：步骤一 -> 传入产品与员工展示、新增/编辑输入与关联展示类型构造 FieldAccess（启动校验不通过立即阻断启动） ->
     * 步骤二 -> 将注册表绑定为静态默认实例供 ExcelUtil 与无参 JsonConfig 共享 -> 步骤三 -> 返回容器单例。</p>
     *
     * @return 启动校验通过的只读字段权限注册表
     */
    @Bean
    public static FieldAccess fieldAccess() {
        // 统一登记产品和用户管理主视图、输入契约及关联展示视图，任何漏分类、别名冲突或只读写入均阻止启动。
        FieldAccess access = new FieldAccess(
                java.util.List.of(new FieldAccess.Variant("materialItem", "materialAccessory", "辅料档案",
                        () -> MaterialArchive.current().accessory())),
                UserVO.class,
                UserAddDTO.class,
                UserUpdateDTO.class,
                UserGroupMemberVO.class,
                RoleSelectedVO.class,
                DepartmentVO.class,
                DepartmentTreeVO.class,
                ProductCategoryVO.class,
                ProductCategoryAddDTO.class,
                ProductCategoryUpdateDTO.class,
                ProductStyleVO.class,
                ProductStyleAddDTO.class,
                ProductStyleUpdateDTO.class,
                BizNoVO.class,
                MaterialCategoryVO.class,
                MaterialConversionVO.class,
                MaterialItemVO.class,
                MaterialItemExcelVO.class,
                ProductBrandVO.class,
                MaterialCategoryAddDTO.class,
                MaterialConversionAddDTO.class,
                MaterialItemAddDTO.class,
                ProductBrandAddDTO.class,
                MaterialCategoryUpdateDTO.class,
                MaterialConversionUpdateDTO.class,
                MaterialItemUpdateDTO.class,
                ProductBrandUpdateDTO.class,
                ProductColorCategoryVO.class,
                ProductColorCategoryAddDTO.class,
                ProductColorCategoryUpdateDTO.class,
                ProductColorVO.class,
                ProductColorAddDTO.class,
                ProductColorUpdateDTO.class,
                ProductSizeGroupVO.class,
                ProductSizeGroupAddDTO.class,
                ProductSizeGroupUpdateDTO.class,
                ProductSizeVO.class,
                ProductSizeAddDTO.class,
                ProductSizeUpdateDTO.class,
                ProductItemVO.class,
                ProductItemExcelVO.class,
                ProductItemColorVO.class,
                ProductItemSizeVO.class,
                ProductItemBrandVO.class,
                ProductItemImageVO.class,
                ProductSetPartVO.class,
                ProductSetSkuVO.class,
                ProductSkuVO.class,
                ProductItemAddDTO.class,
                ProductItemUpdateDTO.class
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
        registry.addInterceptor(pageSizeInterceptor).addPathPatterns("/**");
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("doc.html").addResourceLocations("classpath:/META-INF/resources/");
        registry.addResourceHandler("/webjars/**").addResourceLocations("classpath:/META-INF/resources/webjars/");
    }

}
