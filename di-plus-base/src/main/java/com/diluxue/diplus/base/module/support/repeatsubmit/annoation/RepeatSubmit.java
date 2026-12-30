package com.diluxue.diplus.base.module.support.repeatsubmit.annoation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 标记 需要防止重复提交 的注解<br>
 * 单位：毫秒<br>
 * -------------------------<br>
 * 着重说明：<br>
 * 注解属性 intervalMilliSecond 是指 一段时间内只允许有一次请求；<br>
 * intervalMilliSecond = 0: 表示只有上个请求执行完以后才可以执行<br>
 * intervalMilliSecond > 0: 表示指定时间内只才能执行，特别提醒<br>
 * ------------------------<br>
 * 特殊说明 intervalMilliSecond > 0 <br>
 * 若假设 方法执行时间为 100ms，若 intervalMilliSecond = 50，则 同一时间内可能会有2个请求同时在执行！<br>
 * 若假设 方法执行时间为 100ms，若 intervalMilliSecond = 200，则 同一时间内只能有1请求执行，且执行完后100ms，才会执行下一次请求<br>
 *
 * @author lzl
 * @date 2026-08-19
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface RepeatSubmit {

    /**
     * 间隔时间/毫秒
     */
    int intervalMilliSecond() default 0;

    /**
     * 显式按单条修改目标防连点的请求。仅用于入口校验后主键确定、业务按该主键锁定的单参数更新。
     *
     * @author DiPlus
     * @since 2026/12/30
     */
    interface SingleRecord {
        /**
         * 读取绑定后的唯一修改目标，不接受请求头或显示编号替代。
         *
         * @return 业务实际使用的记录主键，缺失时保留整条路径的防重范围
         */
        Long getId();
    }

}
