package com.diluxue.diplus.boot.module.system.datascope.service;

import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.exception.BusinessException;
import lombok.extern.slf4j.Slf4j;

/**
 * 数据权限默认创建人列注册表。
 *
 * <p>仅在业务 Service 未显式传入本人字段时，为 BaseEntity 后代提供 createBy 回退。</p>
 *
 * @author Codex
 * @since 2026/09/08
 */
@Slf4j
public class DataScopeCreateByColumnRegistry {

    /**
     * 获取指定实体的数据权限创建人列。
     *
     * 执行流程：校验实体类型 -> BaseEntity 后代复用公共 createBy 字段 ->
     * 其他实体记录错误并拒绝，由调用方改为显式传入本人字段。
     *
     * @param entityClass 数据权限 Wrapper 对应的实体类型
     * @param <T> 实体类型
     * @return 可供 MyBatis-Plus Lambda Wrapper 使用的创建人字段引用
     * @throws BusinessException 实体类型为空或未登记创建人字段时抛出
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public <T> SFunction<T, Long> resolve(Class<T> entityClass) {
        // 记录创建人字段解析入口，便于定位不受支持的实体接入。
        log.info("#数据权限包装器 - #解析创建人列, #entityClass: {}", entityClass);
        // 实体类型缺失时无法证明本人范围应绑定哪一个数据库列。
        if (entityClass == null) {
            throw unsupported(entityClass, "数据权限实体类型不能为空");
        }
        // BaseEntity 的全部后代共享公共 createBy 映射，由 Wrapper 的实体类型解析实际表字段。
        if (BaseEntity.class.isAssignableFrom(entityClass)) {
            return (SFunction) (SFunction<BaseEntity, Long>) BaseEntity::getCreateBy;
        }
        // 未登记实体不能猜测创建人字段，避免本人范围被错误应用到其他业务列。
        throw unsupported(entityClass, "当前实体未登记数据权限创建人列");
    }

    /**
     * 构造并记录创建人列解析异常。
     *
     * 执行流程：创建参数异常 -> 记录实体类型和异常堆栈 -> 返回异常供调用点抛出。
     *
     * @param entityClass 无法解析创建人列的实体类型，可为空
     * @param message 不包含敏感数据的失败原因
     * @return 已记录日志的参数异常
     */
    private BusinessException unsupported(Class<?> entityClass, String message) {
        // 创建统一参数异常，阻止不受支持实体继续生成权限 SQL。
        BusinessException exception = new BusinessException(UserErrorCode.NO_PERMISSION, message);
        // 记录实体类型及完整异常，满足数据权限接入失败的排障需要。
        log.error("#数据权限包装器 - #创建人列解析失败, #entityClass: {}", entityClass, exception);
        return exception;
    }
}
