package com.diluxue.diplus.base.module.support.datachangelog.annotation;

import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 声明业务方法的统一数据变更审计元数据。
 *
 * <p>表达式使用 Spring SpEL，可从 {@code #args}、{@code #result} 读取方法参数和返回值。
 * 审计投递由切面在事务提交后完成，业务方法无需显式调用日志服务。</p>
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface DataChangeAudit {

    /** 业务类型持久化值。 */
    int businessType();

    /** 快照业务类型；不填写时与日志业务类型一致。 */
    int snapshotBusinessType() default -1;

    /** 变更动作。 */
    DataChangeLogActionEnum action();

    /** 目标数据 ID 的 SpEL 表达式。 */
    String targetDataId() default "";

    /** 快照主键 SpEL；不填写时与目标数据 ID 表达式一致。 */
    String snapshotDataId() default "";

    /** 目标数据名称的 SpEL 表达式。 */
    String targetDataName() default "";

    /** 业务操作名称。 */
    String operation() default "";

    /** 仅解析注解中固定的服务端表达式，结果为空时使用静态操作名。 */
    String operationExpression() default "";
}
