package com.diluxue.diplus.base.module.support.datachangelog.constant;


import lombok.AllArgsConstructor;
import lombok.Getter;
import com.diluxue.diplus.base.common.enumeration.BaseEnum;

/**
 * 数据业务类型
 *
 * @author lzl
 * @date 2026-08-19
 */
@AllArgsConstructor
@Getter
public enum DataChangeLogBusinessTypeEnum implements BaseEnum {

    /**
     * 用户个人资料。
     */
    USER_PROFILE(DataChangeLogBusinessTypeEnum.USER_PROFILE_VALUE, "用户个人资料"),

    /**
     * 系统管理用户分组审计。
     */
    USER_GROUP(DataChangeLogBusinessTypeEnum.USER_GROUP_VALUE, "用户分组"),

    /**
     * 系统管理部门审计。
     */
    DEPARTMENT(DataChangeLogBusinessTypeEnum.DEPARTMENT_VALUE, "部门"),

    /**
     * 加工厂档案审计。
     */
    PARTNER_FACTORY(DataChangeLogBusinessTypeEnum.PARTNER_FACTORY_VALUE, "加工厂档案"),

    /**
     * 供应商档案审计。
     */
    PARTNER_SUPPLIER(DataChangeLogBusinessTypeEnum.PARTNER_SUPPLIER_VALUE, "供应商档案"),
    ;

    /**
     * 用户个人资料审计编译期编码。
     */
    public static final int USER_PROFILE_VALUE = 1;

    /**
     * 系统管理用户分组审计编译期编码。
     */
    public static final int USER_GROUP_VALUE = 2;

    /**
     * 系统管理部门审计编译期编码。
     */
    public static final int DEPARTMENT_VALUE = 3;

    /**
     * 加工厂档案审计编译期编码。
     */
    public static final int PARTNER_FACTORY_VALUE = 4;

    /**
     * 供应商档案审计编译期编码。
     */
    public static final int PARTNER_SUPPLIER_VALUE = 5;

    /** 审计业务类型编码。 */
    private final Integer value;

    /** 审计业务类型中文描述。 */
    private final String desc;
}
