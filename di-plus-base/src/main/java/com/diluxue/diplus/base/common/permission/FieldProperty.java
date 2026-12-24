package com.diluxue.diplus.base.common.permission;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 声明受控模型上单个属性的字段权限分类，区分字段定义、字段映射与普通属性。
 *
 * <p>已接入 {@link FieldResource} 的模型中，每个实例属性都必须通过本注解或
 * {@link FieldResource#plain()} 明确分类，漏分类将在启动阶段阻止注册。</p>
 *
 * @author lzl
 * @since 2026/12/21
 */
@Documented
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
public @interface FieldProperty {

    /**
     * 属性的分类方式，默认为映射至已有业务字段。
     *
     * @return 属性分类枚举
     */
    Kind kind() default Kind.MAP;

    /**
     * 对应的业务字段稳定标识（1～64 个字符，区分大小写）；为空时默认取当前 Java 属性名。
     *
     * @return 业务字段标识
     */
    String value() default "";

    /**
     * 所属业务资源标识；为空时默认继承类级 {@link FieldResource#value()}。
     *
     * @return 业务资源标识
     */
    String resource() default "";

    /**
     * 字段中文展示名称；仅 {@link Kind#DEFINE} 必填，用于组装后台字段权限配置目录。
     *
     * @return 字段中文名称
     */
    String name() default "";

    /**
     * 业务规则是否允许对该字段授予修改权限；仅 {@link Kind#DEFINE} 有效。
     *
     * @return 允许修改返回 {@code true}，仅可查看返回 {@code false}
     */
    boolean editable() default false;

    /**
     * 新增输入中是否属于系统无法自动赋值的必填受控项；仅 {@link FieldResource.Purpose#CREATE} 有效。
     *
     * @return 新增前必须具备修改权返回 {@code true}
     */
    boolean requiredOnCreate() default false;

    /**
     * 显式提交指定布尔值表示发起业务动作，无修改权时拒绝整次请求，不能忽略后继续保存。
     * @return 触发动作的布尔值，默认不改变普通表单的越权忽略规则
     */
    boolean[] requireEditWhen() default {};

    /**
     * 字段在授权目录中的排序号，数值越小越靠前；仅 {@link Kind#DEFINE} 有效。
     *
     * @return 目录排序号
     */
    int order() default Integer.MAX_VALUE;

    /**
     * 模型属性的字段权限分类。
     *
     * @author lzl
     * @since 2026/12/21
     */
    enum Kind {

        /**
         * 定义一个业务字段并将其与当前属性绑定，同时进入后台授权目录。
         */
        DEFINE,

        /**
         * 将当前属性映射到已定义的业务字段（如名称派生字段、输入属性、关联展示别名）。
         */
        MAP,

        /**
         * 明确按原用途处理的普通属性（如主键定位 ID、入组时间、子部门列表），不受字段权限过滤。
         */
        PLAIN
    }
}
