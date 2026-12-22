package com.diluxue.diplus.base.common.code;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 用户级别的错误码（用户引起的错误返回码，可以不用关注）
 *
 * @author lzl
 * @date 2026-08-19
 */
@Getter
@AllArgsConstructor
public enum UserErrorCode implements ErrorCode {

    PARAM_ERROR(30001, "参数错误"),

    DATA_NOT_EXIST(30002, "左翻右翻，数据竟然找不到了~"),

    ALREADY_EXIST(30003, "数据已存在了呀~"),

    REPEAT_SUBMIT(30004, "亲~您操作的太快了，请稍等下再操作~"),

    NO_PERMISSION(30005, "对不起，您没有权限访问此内容哦~"),

    DEVELOPING(30006, "系統正在紧急开发中，敬请期待~"),

    LOGIN_STATE_INVALID(30007, "您还未登录或登录失效，请重新登录！"),

    USER_STATUS_ERROR(30008, "用户状态异常"),

    FORM_REPEAT_SUBMIT(30009, "请勿重复提交"),

    LOGIN_FAIL_LOCK(30010, "登录连续失败已经被锁定，无法登录"),
    LOGIN_FAIL_WILL_LOCK(30011, "登录连续失败将会锁定提醒"),

    LOGIN_ACTIVE_TIMEOUT(30012, "长时间未操作系统，需要重新登录"),

    /** 商品下单时服务端重算报价与客户端确认报价不一致。 */
    PRODUCT_ORDER_QUOTE_CHANGED(30013, "商品报价已变化，请重新确认"),

    /** 当前业务订单已有正在处理中的支付尝试。 */
    PAY_ORDER_PROCESSING(30015, "当前订单有支付正在处理中，请稍候"),

    /** 用户尚未设置支付密码即发起需要验证密码的操作。 */
    PAY_PASSWORD_NOT_SET(30016, "未设置支付密码"),

    /** 用户输入的支付密码校验未通过。 */
    PAY_PASSWORD_INCORRECT(30017, "支付密码错误"),

    /** 支付密码连续输错达到上限而被暂时锁定。 */
    PAY_PASSWORD_LOCKED(30018, "支付密码错误次数过多，已暂时锁定"),

    /** 支付密码密文无法解密或明文不是 6 位数字。 */
    PAY_PASSWORD_FORMAT_INVALID(30019, "支付密码必须为6位数字"),

    /** 用户映币钱包可用余额不足以完成本次扣款。 */
    PAY_BALANCE_INSUFFICIENT(30020, "账户余额不足"),

    /** 用户有效健康金批次可用额度变化，与收银台确认额不一致。 */
    PAY_HEALTH_CREDIT_CHANGED(30021, "可用健康金金额已变化，请刷新后重试"),

    /** 业务订单当前状态或截止时间不允许发起或继续支付。 */
    PAY_ORDER_NOT_PAYABLE(30022, "当前订单不可支付"),

    /** 线下实体门店至少开启到店服务或商品自取一项能力。 */
    MERCHANT_SHOP_CAPABILITY_CONFLICT(30023, "请至少选择一项门店能力"),

    /** 门店人员授权对象不是同商户启用管理端工作人员。 */
    MERCHANT_SHOP_STAFF_MERCHANT_MISMATCH(30024, "仅允许绑定同商户的启用管理端工作人员"),

    /** 同一门店与工作人员已存在启用中的授权关系。 */
    MERCHANT_SHOP_STAFF_DUPLICATE(30025, "该员工已授权当前门店，请勿重复绑定"),

    /** 到店服务选择的门店不属于所属商户、未启用或未开启到店服务能力。 */
    PRODUCT_SERVICE_SHOP_INVALID(30026, "到店服务仅允许选择本商户启用的服务门店"),

    /** 非到店服务未配置有效覆盖城市。 */
    PRODUCT_SERVICE_CITY_REQUIRED(30027, "非到店服务必须配置覆盖城市"),

    /** 工作端所见订单、任务版本或当前安排已变化，须重新读取后人工核对。 */
    PRODUCT_SERVICE_TASK_CHANGED(30028, "订单安排或状态已变化，请刷新后重新核对"),

    /** 用户分组名称与其他分组重复。 */
    USER_GROUP_NAME_DUPLICATE(30029, "分组名称已存在，请更换名称"),

    /** 用户分组仍包含成员时尝试删除。 */
    USER_GROUP_NOT_EMPTY(30030, "该分组下仍有成员，请先移出成员或停用分组"),

    /** 目标用户分组不存在或处于停用状态。 */
    USER_GROUP_DISABLED(30031, "所选用户分组不存在或已停用"),

    /** 待加入分组的目标账号不是启用未删除的用户端顾客账号。 */
    USER_GROUP_MEMBER_INVALID(30032, "仅允许添加正常启用的用户端顾客账号"),

    /** 券模板已被发放引用过，禁止删除。 */
    COUPON_TEMPLATE_REFERENCED(30033, "该券模板已发放过卡券，不允许删除，仅允许停用"),

    /** 券模板不存在、已停用或已过固定有效期，无法发放。 */
    COUPON_TEMPLATE_UNAVAILABLE(30034, "券模板不存在、已停用或已过固定有效期"),

    /** 单次批量发券总张数超过系统单批上限。 */
    COUPON_GRANT_LIMIT_EXCEEDED(30035, "单次批量发券总数不能超过5000张"),

    /** 持券正处于订单使用中状态，禁止冻结或作废。 */
    COUPON_USER_IN_USE(30036, "该券正在订单使用中，请稍后再试"),

    /** 持券当前状态不允许执行目标流转操作。 */
    COUPON_USER_STATUS_INVALID(30037, "当前持券状态不支持该操作"),

    /** 授权配置原值已变化，或当前请求处理期间权限代次已过期。 */
    AUTHORIZATION_CONFLICT(30038, "授权配置或权限状态已变化，请刷新后重新核对"),

    /** 业务写入已提交生效，但部分受影响账号的下线或缓存清理未完成。 */
    SESSION_CLEANUP_INCOMPLETE(30039, "修改已保存，但部分账号下线或缓存清理未完成");

    private final int code;

    private final String msg;

    private final String level;

    UserErrorCode(int code, String msg) {
        this.code = code;
        this.msg = msg;
        this.level = LEVEL_USER;
    }
}
