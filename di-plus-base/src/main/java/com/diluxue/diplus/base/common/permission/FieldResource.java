package com.diluxue.diplus.base.common.permission;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 声明接入字段级权限控制的模型所属业务资源、使用用途及继承普通属性清单。
 *
 * <p>配合 {@link FieldProperty} 与 {@link FieldAccess} 使用，确保请求绑定、JSON 序列化、
 * 授权目录及 Excel 导出共用同一份服务端元数据声明。</p>
 *
 * @author lzl
 * @since 2026/12/21
 */
@Documented
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface FieldResource {

    /**
     * 默认业务资源标识（1～64 个字符，区分大小写），如 {@code systemUser}。
     *
     * @return 默认业务资源标识；跨多资源模型可在属性级显式覆盖
     */
    String value() default "";

    /**
     * 业务资源中文展示名称，如“用户管理”；仅在定义资源字段的模型上提供。
     *
     * @return 业务资源中文名称
     */
    String name() default "";

    /**
     * 当前模型在字段权限体系中的用途，用于区分只读展示、新增输入、编辑输入与导出模型。
     *
     * @return 模型用途枚举
     */
    Purpose purpose();

    /**
     * 同一明细数组既可编辑已有行又可追加新行时，声明无主键行使用的新增输入模型。
     * 默认按原模型检查，避免从类名或资源后缀猜测业务授权。
     * @return 新增行字段权限模型
     */
    Class<?> newRow() default Void.class;

    /**
     * 显式声明按普通属性处理的字段名列表，主要用于子类继承自未改动父类的非受控属性。
     *
     * @return 明确不纳入字段权限控制的普通属性名数组
     */
    String[] plain() default {};

    /**
     * 受控模型的用途分类。
     *
     * @author lzl
     * @since 2026/12/21
     */
    enum Purpose {

        /**
         * 展示输出视图，仅受查看权限过滤，不作为写入口绑定。
         */
        OUTPUT,

        /**
         * 新增请求输入，绑定前校验必填字段写权限并剔除其余无权字段。
         */
        CREATE,

        /**
         * 编辑请求输入，绑定前剔除无权字段并记录合法已提交属性供合并原值。
         */
        UPDATE,

        /**
         * Excel 导出模型，导出前按查看权限裁剪表头与单元格并复核会话。
         */
        EXPORT
    }
}
