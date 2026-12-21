package com.diluxue.diplus.boot.module.system.datascope.service;

import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.baomidou.mybatisplus.core.conditions.ISqlSegment;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.LambdaUtils;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.baomidou.mybatisplus.extension.conditions.update.LambdaUpdateChainWrapper;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * MyBatis-Plus Lambda Wrapper 数据权限操作入口（基于部门与本人维度）。
 *
 * @author lzl
 * @since 2026/12/18
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DataScopeOperations {

    private static final DataScopeCreateByColumnRegistry DEFAULT_SELF_COLUMN_REGISTRY =
            new DataScopeCreateByColumnRegistry();
    private static final long MIN_VALID_USER_ID = 1L;

    private final DataScopeResolver dataScopeResolver;

    public <T> LambdaQueryWrapper<T> query(LambdaQueryWrapper<T> wrapper, DataScopeTypeEnum dataScopeType,
                                            SFunction<T, Long> departmentGetter) {
        return query(wrapper, dataScopeType, departmentGetter, (SFunction<T, Long>) null);
    }

    public <T> LambdaQueryWrapper<T> query(LambdaQueryWrapper<T> wrapper, DataScopeTypeEnum dataScopeType,
                                            SFunction<T, Long> departmentGetter, SFunction<T, Long> selfGetter) {
        Class<T> entityClass = requireEntityClass(wrapper, dataScopeType);
        validateArguments(dataScopeType, departmentGetter);
        SFunction<T, Long> resolvedSelfGetter = resolveSelfGetter(entityClass, selfGetter);
        validateCommon(wrapper, dataScopeType);
        ResolvedDataScope resolvedScope = resolveScope(dataScopeType);
        applyScope(wrapper, resolvedScope, departmentGetter, resolvedSelfGetter);
        log.info("#数据权限包装器 - #查询条件组合完成, #dataScopeType: {}", dataScopeType);
        return wrapper;
    }

    public <T> LambdaQueryChainWrapper<T> query(LambdaQueryChainWrapper<T> chainWrapper,
                                                 DataScopeTypeEnum dataScopeType,
                                                 SFunction<T, Long> departmentGetter) {
        return query(chainWrapper, dataScopeType, departmentGetter, (SFunction<T, Long>) null);
    }

    @SuppressWarnings("unchecked")
    public <T> LambdaQueryChainWrapper<T> query(LambdaQueryChainWrapper<T> chainWrapper,
                                                 DataScopeTypeEnum dataScopeType,
                                                 SFunction<T, Long> departmentGetter,
                                                 SFunction<T, Long> selfGetter) {
        if (chainWrapper == null) {
            throw invalid(dataScopeType, "链式查询 Wrapper 不能为空");
        }
        LambdaQueryWrapper<T> wrapper = (LambdaQueryWrapper<T>) chainWrapper.getWrapper();
        query(wrapper, dataScopeType, departmentGetter, selfGetter);
        return chainWrapper;
    }

    public <T> LambdaUpdateWrapper<T> update(LambdaUpdateWrapper<T> wrapper, DataScopeTypeEnum dataScopeType,
                                              SFunction<T, Long> departmentGetter) {
        return update(wrapper, dataScopeType, departmentGetter, (SFunction<T, Long>) null);
    }

    public <T> LambdaUpdateWrapper<T> update(LambdaUpdateWrapper<T> wrapper, DataScopeTypeEnum dataScopeType,
                                              SFunction<T, Long> departmentGetter, SFunction<T, Long> selfGetter) {
        Class<T> entityClass = requireEntityClass(wrapper, dataScopeType);
        validateArguments(dataScopeType, departmentGetter);
        SFunction<T, Long> resolvedSelfGetter = resolveSelfGetter(entityClass, selfGetter);
        validateCommon(wrapper, dataScopeType);
        ResolvedDataScope resolvedScope = resolveScope(dataScopeType);
        applyScope(wrapper, resolvedScope, departmentGetter, resolvedSelfGetter);
        log.info("#数据权限包装器 - #更新条件组合完成, #dataScopeType: {}", dataScopeType);
        return wrapper;
    }

    public <T> LambdaUpdateChainWrapper<T> update(LambdaUpdateChainWrapper<T> chainWrapper,
                                                   DataScopeTypeEnum dataScopeType,
                                                   SFunction<T, Long> departmentGetter) {
        return update(chainWrapper, dataScopeType, departmentGetter, (SFunction<T, Long>) null);
    }

    @SuppressWarnings("unchecked")
    public <T> LambdaUpdateChainWrapper<T> update(LambdaUpdateChainWrapper<T> chainWrapper,
                                                   DataScopeTypeEnum dataScopeType,
                                                   SFunction<T, Long> departmentGetter,
                                                   SFunction<T, Long> selfGetter) {
        if (chainWrapper == null) {
            throw invalid(dataScopeType, "链式更新 Wrapper 不能为空");
        }
        LambdaUpdateWrapper<T> wrapper = (LambdaUpdateWrapper<T>) chainWrapper.getWrapper();
        if (wrapper.getEntityClass() == null) {
            if (departmentGetter == null) {
                throw invalid(dataScopeType, "部门字段引用不能为空");
            }
            Class<T> entityClass = (Class<T>) LambdaUtils.extract(departmentGetter).getInstantiatedClass();
            wrapper.setEntityClass(entityClass);
        }
        update(wrapper, dataScopeType, departmentGetter, selfGetter);
        return chainWrapper;
    }

    public <T> LambdaQueryWrapper<T> query(LambdaQueryWrapper<T> wrapper, DataScopeTypeEnum type,
                                           SFunction<T, Long> departmentGetter, Consumer<LambdaQueryWrapper<T>> business) {
        business.accept(wrapper);
        return query(wrapper, type, departmentGetter);
    }

    public <T> LambdaUpdateWrapper<T> update(LambdaUpdateWrapper<T> wrapper, DataScopeTypeEnum type,
                                             SFunction<T, Long> departmentGetter, Consumer<LambdaUpdateWrapper<T>> business) {
        business.accept(wrapper);
        return update(wrapper, type, departmentGetter);
    }

    private <T, W extends AbstractWrapper<T, SFunction<T, ?>, W>> void validateCommon(
            W wrapper, DataScopeTypeEnum dataScopeType) {
        if (wrapper.getEntity() != null) {
            throw invalid(dataScopeType, "数据权限 Wrapper 不能携带实体对象");
        }
        if (hasText(wrapper.getSqlFirst()) || hasText(wrapper.getSqlComment())
                || !Objects.equals(wrapper.getSqlSegment(), wrapper.getExpression().getSqlSegment())) {
            throw invalid(dataScopeType, "数据权限 Wrapper 不能包含原始 SQL 片段");
        }
    }

    private <T> void validateArguments(DataScopeTypeEnum dataScopeType, SFunction<T, Long> departmentGetter) {
        if (dataScopeType == null) {
            throw invalid(null, "数据权限业务类型不能为空");
        }
        if (departmentGetter == null) {
            throw invalid(dataScopeType, "部门字段引用不能为空");
        }
    }

    private <T> SFunction<T, Long> resolveSelfGetter(Class<T> entityClass, SFunction<T, Long> selfGetter) {
        if (selfGetter != null) {
            return selfGetter;
        }
        return DEFAULT_SELF_COLUMN_REGISTRY.resolve(entityClass);
    }

    private <T> Class<T> requireEntityClass(AbstractWrapper<T, ?, ?> wrapper, DataScopeTypeEnum dataScopeType) {
        if (wrapper == null) {
            throw invalid(dataScopeType, "数据权限 Wrapper 不能为空");
        }
        Class<T> entityClass = wrapper.getEntityClass();
        if (entityClass == null) {
            throw invalid(dataScopeType, "普通数据权限 Wrapper 必须显式设置实体类型");
        }
        return entityClass;
    }

    private ResolvedDataScope resolveScope(DataScopeTypeEnum dataScopeType) {
        ResolvedDataScope resolvedScope = dataScopeResolver.resolve(dataScopeType);
        if (resolvedScope == null || resolvedScope.kind() == null) {
            throw invalid(dataScopeType, "数据权限解析结果不能为空");
        }
        if (ResolvedDataScope.Kind.SELF == resolvedScope.kind()
                && (resolvedScope.userId() == null || resolvedScope.userId() < MIN_VALID_USER_ID)) {
            throw invalid(dataScopeType, "本人数据权限缺少有效用户标识");
        }
        if (ResolvedDataScope.Kind.DEPARTMENTS == resolvedScope.kind()
                && (resolvedScope.departmentIds() == null || resolvedScope.departmentIds().isEmpty())) {
            throw invalid(dataScopeType, "部门数据权限缺少有效部门集合");
        }
        return resolvedScope;
    }

    private <T, W extends AbstractWrapper<T, SFunction<T, ?>, W>> void applyScope(
            W wrapper, ResolvedDataScope resolvedScope, SFunction<T, Long> departmentGetter, SFunction<T, Long> selfGetter) {
        groupBusinessConditions(wrapper);
        if (ResolvedDataScope.Kind.ALL == resolvedScope.kind()) {
            return;
        }
        boolean hasBusinessConditions = !wrapper.getExpression().getNormal().isEmpty();
        Consumer<W> permission = permissionConsumer(resolvedScope, departmentGetter, selfGetter);
        if (hasBusinessConditions) {
            wrapper.and(permission);
            return;
        }
        permission.accept(wrapper);
    }

    private <T, W extends AbstractWrapper<T, SFunction<T, ?>, W>> void groupBusinessConditions(W wrapper) {
        List<ISqlSegment> normalSegments = wrapper.getExpression().getNormal();
        if (normalSegments.isEmpty()) {
            return;
        }
        ISqlSegment[] businessSegments = normalSegments.toArray(ISqlSegment[]::new);
        normalSegments.clear();
        wrapper.and(nested -> nested.getExpression().add(businessSegments));
    }

    private <T, W extends AbstractWrapper<T, SFunction<T, ?>, W>> Consumer<W> permissionConsumer(
            ResolvedDataScope resolvedScope, SFunction<T, Long> departmentGetter, SFunction<T, Long> selfGetter) {
        if (ResolvedDataScope.Kind.NONE == resolvedScope.kind()) {
            return scopeWrapper -> scopeWrapper.isNull(departmentGetter).isNotNull(departmentGetter);
        }
        if (ResolvedDataScope.Kind.SELF == resolvedScope.kind()) {
            return scopeWrapper -> scopeWrapper.eq(selfGetter, resolvedScope.userId());
        }
        if (ResolvedDataScope.Kind.DEPARTMENTS == resolvedScope.kind()) {
            return scopeWrapper -> scopeWrapper.in(departmentGetter, resolvedScope.departmentIds());
        }
        return scopeWrapper -> {
        };
    }

    private boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private BusinessException invalid(DataScopeTypeEnum dataScopeType, String message) {
        BusinessException exception = new BusinessException(UserErrorCode.NO_PERMISSION, message);
        log.error("#数据权限包装器 - #参数校验失败, #dataScopeType: {}", dataScopeType, exception);
        return exception;
    }
}
