package com.diluxue.diplus.base.handler;

import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.util.RequestUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * MyBatis-Plus 插入或更新时的公共字段填充处理器。
 *
 * @author lzl
 */
@Component
@Slf4j
public class MybatisPlusFillHandler implements MetaObjectHandler {

    /** 创建时间属性名。 */
    public static final String CREATE_TIME = "createTime";

    /** 创建人属性名。 */
    public static final String CREATE_BY = "createBy";

    /** 更新人属性名。 */
    public static final String UPDATE_BY = "updateBy";

    /** 更新时间属性名。 */
    public static final String UPDATE_TIME = "updateTime";

    /** 逻辑删除属性名。 */
    public static final String DELETED = "deleted";

    /**
     * 插入数据时填充公共审计字段和逻辑删除初始值。
     *
     * 执行流程：读取当前请求用户 -> 按实体可写属性填充审计字段 ->
     * 实体存在 deleted 属性时按其类型填充未删除值；属性已有值时沿用调用方设置。
     *
     * @param metaObject 待插入实体的 MyBatis 元对象
     */
    @Override
    public void insertFill(MetaObject metaObject) {
        // 获取当前请求用户标识，用于初始化创建人和更新人字段。
        Long requestUserId = getRequestUserId();
        if (metaObject.hasSetter(CREATE_BY)) {
            // 在创建人尚未赋值时填入当前请求用户，保留调用方显式设置的值。
            this.fillStrategy(metaObject, CREATE_BY, requestUserId);
        }
        if (metaObject.hasSetter(CREATE_TIME)) {
            // 在创建时间尚未赋值时填入当前时间，作为数据创建时间。
            this.fillStrategy(metaObject, CREATE_TIME, LocalDateTime.now());
        }
        if (metaObject.hasSetter(UPDATE_BY)) {
            // 在更新人尚未赋值时同步填入当前请求用户，初始化审计信息。
            this.fillStrategy(metaObject, UPDATE_BY, requestUserId);
        }
        if (metaObject.hasSetter(UPDATE_TIME)) {
            // 在更新时间尚未赋值时填入当前时间，初始化审计信息。
            this.fillStrategy(metaObject, UPDATE_TIME, LocalDateTime.now());
        }
        if (metaObject.hasSetter(DELETED)) {
            // 读取 setter 类型，以兼容仓库中 Boolean 和 Integer 两种逻辑删除属性。
            Class<?> deletedType = metaObject.getSetterType(DELETED);
            // 从逻辑删除枚举取得对应类型的未删除值，避免魔法值及 setter 类型不匹配。
            Object notDeletedValue = Boolean.class.equals(deletedType) || boolean.class.equals(deletedType)
                    ? DeletedEnum.NOT_DELETED.isDeleted() : DeletedEnum.NOT_DELETED.getValue();
            // 仅在逻辑删除属性尚未赋值时填入未删除值，避免覆盖调用方显式状态。
            this.fillStrategy(metaObject, DELETED, notDeletedValue);
        }
    }

    /**
     * 更新数据时刷新公共审计字段。
     *
     * 执行流程：实体存在更新人属性时写入当前请求用户 ->
     * 实体存在更新时间属性时在空值场景填入当前时间。
     *
     * @param metaObject 待更新实体的 MyBatis 元对象
     */
    @Override
    public void updateFill(MetaObject metaObject) {
        if (metaObject.hasSetter(UPDATE_BY)) {
            // 强制刷新更新人，确保审计信息反映本次请求用户。
            this.setFieldValByName(UPDATE_BY, getRequestUserId(), metaObject);
        }
        if (metaObject.hasSetter(UPDATE_TIME)) {
            // 在更新时间尚未赋值时填入当前时间。
            this.fillStrategy(metaObject, UPDATE_TIME, LocalDateTime.now());
        }
    }

    /**
     * 获取当前请求用户标识，无请求上下文时返回系统用户标识 0。
     *
     * 执行流程：读取请求线程中的用户标识 -> 存在时直接返回 -> 不存在时返回 0。
     *
     * @return 当前请求用户标识，非请求线程中返回 0
     */
    private Long getRequestUserId() {
        // 从请求上下文读取用户标识，用于公共审计字段填充。
        Long userId = RequestUtil.getRequestUserId();
        return userId == null ? 0L : userId;
    }

}
