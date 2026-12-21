package com.diluxue.diplus.base.common.controller;

import com.diluxue.diplus.base.constant.SwaggerTagConst;
import org.springframework.web.bind.annotation.RequestMapping;


/**
 * 支撑类业务路由基类。
 *
 * <p>具体支撑 Controller 必须在自身类级 {@code @RequestMapping} 中显式写出
 * {@code /admin/support/<resource>}。Spring MVC 对子类与父类同类型映射只采用子类映射，
 * 不会自动拼接本类的 {@code /admin/support}，此处注解仅作为未声明子类路径时的兜底约束。</p>
 *
 * @author lzl
 * @date 2026-08-19
 */
@RequestMapping(SwaggerTagConst.Support.URL_PREFIX)
public class SupportBaseController {
}
