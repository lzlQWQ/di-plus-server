package com.diluxue.diplus.boot.module.system.datascope.service;

import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.baomidou.mybatisplus.core.conditions.ISqlSegment;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.enums.WrapperKeyword;
import com.baomidou.mybatisplus.core.toolkit.LambdaUtils;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.baomidou.mybatisplus.extension.conditions.update.LambdaUpdateChainWrapper;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.entity.ExternalRecordEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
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
    /** 业务只读范围。关联部分与原范围同组，禁止用于更新、删除、锁定或变更前置检查。 */
    public <T> LambdaQueryWrapper<T> read(LambdaQueryWrapper<T> wrapper, DataScopeTypeEnum type, SFunction<T,Long> dept) {
        return read(wrapper,type,dept,null);
    }
    public <T> LambdaQueryWrapper<T> read(LambdaQueryWrapper<T> wrapper, DataScopeTypeEnum type,
                                         SFunction<T,Long> dept, SFunction<T,Long> self) {
        var entity=requireEntityClass(wrapper,type);
        if (entity == ExternalRecordEntity.class && type == DataScopeTypeEnum.PRODUCT_ITEM) {
            throw invalid(type, "外部已办记录不能使用款号关联只读范围");
        }
        validateArguments(type,dept);
        validateCommon(wrapper,type);
        var base=dataScopeResolver.read(type);
        var owner=resolveSelfGetter(entity,self);
        if(base.links()==null) {
            applyScope(wrapper,base,dept,owner);
            applyProductStage(wrapper, type, base);
            return wrapper;
        }
        groupBusinessConditions(wrapper);
        Consumer<LambdaQueryWrapper<T>> normal=permissionConsumer(base,dept,owner);
        wrapper.and(group->{
            normal.accept(group);
            for(String key:base.links().fields()) group.or().apply(personCondition(key,"{0}"),base.userId());
            var dynamic=base.links().dynamic();
            if(!dynamic.isEmpty()) {
                var args=new java.util.ArrayList<Object>(java.util.List.of(base.links().resource(),base.userId().toString()));
                var slots=new java.util.StringJoiner(",");
                for(String key:dynamic) {slots.add("{"+args.size()+"}");args.add(key);}
                group.or().apply("id IN (SELECT pv.record_id FROM support_page_value pv WHERE pv.resource_code={0} "
                        +"AND pv.stored_value={1} AND pv.field_code IN ("+slots+"))",args.toArray());
            }
        });
        applyProductStage(wrapper, type, base);
        return wrapper;
    }

    /** 仅接受服务端登记的人员列，不允许来自请求的 SQL 标识符。 */
    public static String personCondition(String key,String placeholders) {
        if ("lineEmployee".equals(key)) return "id IN (SELECT document_id FROM sample_line WHERE deleted=0 AND employee_id IN ("+placeholders+"))";
        String column=switch (key) {
            case "ownerId" -> "owner_id";
            case "merchandiserId" -> "merchandiser_id";
            case "salesmanId" -> "salesman_id";
            case "technologistId" -> "technologist_id";
            case "markerMakerId" -> "marker_maker_id";
            case "patternMakerId" -> "pattern_maker_id";
            case "draftsmanId" -> "draftsman_id";
            case "employeeId" -> "employee_id";
            // 面辅料检验单人员筛选及本人关联只读范围使用同一固定列。
            case "inspectorId" -> "inspector_id";
            case "assigneeId" -> "assignee_id";
            default -> throw new IllegalArgumentException("人员字段未登记");
        };
        return column+" IN ("+placeholders+")";
    }

    public <T> LambdaQueryChainWrapper<T> read(LambdaQueryChainWrapper<T> chain, DataScopeTypeEnum type, SFunction<T,Long> dept) {
        read((LambdaQueryWrapper<T>)chain.getWrapper(),type,dept);
        return chain;
    }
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
        applyProductStage(wrapper, dataScopeType, resolvedScope);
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
        applyProductStage(wrapper, dataScopeType, resolvedScope);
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
        // 外部已办只借用业务模块的归属范围，记录没有款号主键，不能套用款号表字段。
        if (entityClass != ExternalRecordEntity.class
                && (entityClass == ProductItemEntity.class) != (dataScopeType == DataScopeTypeEnum.PRODUCT_ITEM)) {
            throw invalid(dataScopeType, "款号实体与范围类型不匹配");
        }
        return entityClass;
    }

    /** 业务条件和归属或关联条件均已分组，款类始终在外层求交，ALL 也不例外。 */
    private <T, W extends AbstractWrapper<T, SFunction<T, ?>, W>> void applyProductStage(
            W wrapper, DataScopeTypeEnum type, ResolvedDataScope scope) {
        if (type != DataScopeTypeEnum.PRODUCT_ITEM || wrapper.getEntityClass() == ExternalRecordEntity.class) return;
        switch (scope.productStage()) {
            case FORMAL -> wrapper.apply("design_flag = {0}", false);
            case DESIGN -> wrapper.apply("design_flag = {0}", true);
            case BOTH -> wrapper.apply("design_flag IN (0, 1)");
            default -> wrapper.apply("1 = 0");
        }
    }

    /**
     * 解析并校验当前请求在指定业务类型下的数据权限范围。
     *
     * 执行流程：步骤一 -> 调用 dataScopeResolver.resolve 获取范围对象 ->
     * 步骤二 -> 核对 SELF、DEPARTMENTS 与 SELF_OR_DEPARTMENTS 各自必需的用户标识与部门集合 ->
     * 步骤三 -> 返回已校验的范围对象。
     *
     * @param dataScopeType 业务数据范围类型枚举
     * @return 已校验的不可变数据权限范围
     */
    private ResolvedDataScope resolveScope(DataScopeTypeEnum dataScopeType) {
        // 调用范围解析服务获取当前请求有效范围
        ResolvedDataScope resolvedScope = dataScopeResolver.resolve(dataScopeType);
        if (resolvedScope == null || resolvedScope.kind() == null) {
            throw invalid(dataScopeType, "数据权限解析结果不能为空");
        }
        // 本人与组合范围均依赖有效用户标识匹配本人记录
        boolean needsSelf = ResolvedDataScope.Kind.SELF == resolvedScope.kind()
                || ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS == resolvedScope.kind();
        if (needsSelf && (resolvedScope.userId() == null || resolvedScope.userId() < MIN_VALID_USER_ID)) {
            throw invalid(dataScopeType, "本人数据权限缺少有效用户标识");
        }
        // 部门与组合范围均依赖非空授权部门集合
        boolean needsDepartments = ResolvedDataScope.Kind.DEPARTMENTS == resolvedScope.kind()
                || ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS == resolvedScope.kind();
        if (needsDepartments && (resolvedScope.departmentIds() == null || resolvedScope.departmentIds().isEmpty())) {
            throw invalid(dataScopeType, "部门数据权限缺少有效部门集合");
        }
        return resolvedScope;
    }

    /**
     * 将原业务条件分组后追加数据权限条件，保证组合 OR 范围始终带独立括号分组。
     *
     * 执行流程：步骤一 -> 将已有业务条件整体包裹为独立分组 ->
     * 步骤二 -> ALL 范围直接返回不追加条件 ->
     * 步骤三 -> 存在业务条件或范围为 SELF_OR_DEPARTMENTS 时使用 wrapper.and(permission) 成组追加，
     * 防止 OR 条件穿透原筛选或自动附加的逻辑删除条件；其余单条件直接应用。
     *
     * @param wrapper          目标查询或更新 Wrapper
     * @param resolvedScope    已解析范围对象
     * @param departmentGetter 部门列引用
     * @param selfGetter       本人列引用
     * @param <T>              实体类型
     * @param <W>              Wrapper 具体类型
     */
    private <T, W extends AbstractWrapper<T, SFunction<T, ?>, W>> void applyScope(
            W wrapper, ResolvedDataScope resolvedScope, SFunction<T, Long> departmentGetter, SFunction<T, Long> selfGetter) {
        // 先将原业务筛选条件打包成独立括号分组，防止与后续权限条件优先级串扰
        groupBusinessConditions(wrapper);
        if (ResolvedDataScope.Kind.ALL == resolvedScope.kind()) {
            return;
        }
        boolean hasBusinessConditions = !wrapper.getExpression().getNormal().isEmpty();
        // 构造对应范围类型的 SQL 条件消费者
        Consumer<W> permission = permissionConsumer(resolvedScope, departmentGetter, selfGetter);
        // 存在业务条件或需要输出 (self = ? OR dept IN (...)) 组合条件时，强制用括号包裹整个权限片段
        if (hasBusinessConditions || ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS == resolvedScope.kind()) {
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
        // 单个嵌套 Wrapper 已自带括号，再作为单独片段 add 会被 MyBatis-Plus 丢弃并生成空括号。
        if (normalSegments.size() == 1 && normalSegments.get(0) instanceof AbstractWrapper<?, ?, ?>) {
            return;
        }
        // MP 会把单个片段当成连接词丢弃。还原 apply 标记后再分组，保留参数绑定及片段内的 OR 边界。
        ISqlSegment[] businessSegments = normalSegments.size() == 1
                ? new ISqlSegment[]{WrapperKeyword.APPLY, normalSegments.get(0)}
                : normalSegments.toArray(ISqlSegment[]::new);
        normalSegments.clear();
        wrapper.and(nested -> nested.getExpression().add(businessSegments));
    }

    /**
     * 按范围类型构造对应的 MyBatis-Plus 条件写入逻辑。
     *
     * 执行流程：步骤一 -> NONE 写入恒假条件 ->
     * 步骤二 -> SELF 匹配本人列 ->
     * 步骤三 -> DEPARTMENTS 匹配授权部门集合 ->
     * 步骤四 -> SELF_OR_DEPARTMENTS 写入本人列 OR 授权部门集合组合条件 ->
     * 步骤五 -> 未识别范围默认失败关闭写入恒假条件。
     *
     * @param resolvedScope    已解析范围对象
     * @param departmentGetter 部门列引用
     * @param selfGetter       本人列引用
     * @param <T>              实体类型
     * @param <W>              Wrapper 具体类型
     * @return 条件写入消费者
     */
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
        if (ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS == resolvedScope.kind()) {
            // 在外层 and(...) 括号内生成 (self_col = ? OR dept_col IN (?, ...))
            return scopeWrapper -> scopeWrapper.eq(selfGetter, resolvedScope.userId())
                    .or()
                    .in(departmentGetter, resolvedScope.departmentIds());
        }
        // 未识别范围类型按失败关闭处理，绝不退化为全量访问
        return scopeWrapper -> scopeWrapper.isNull(departmentGetter).isNotNull(departmentGetter);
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
