package com.diluxue.diplus.boot.module.business.dispatch.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 独立操作与授权后缀。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@RequiredArgsConstructor
public enum DispatchAction implements BaseEnum {
    /** 派工审核。 */
    APPROVE("approve", "派工审核", "approval"),
    /** 撤销审核。 */
    REVOKE("revoke", "撤销审核", "revocation"),
    /** 主管确认。 */
    CONFIRM("confirm", "主管确认", "confirmation"),
    /** 撤销主管确认。 */
    UNCONFIRM("unconfirm", "撤销主管确认", "withdrawal"),
    /** 扫码上线。 */
    ONLINE("online", "扫码上线", "start"),
    /** 扫码下线。 */
    OFFLINE("offline", "扫码下线", "completion"),
    /** 补录上下线。 */
    SUPPLEMENT("supplement", "补录上下线", "supplement"),
    /** 数量调整。 */
    ADJUST("adjust", "数量调整", "adjustment"),
    /** 交接送出。 */
    HANDOVER("handover", "交接送出", "handover"),
    /** 待收签收。 */
    RECEIVE("receive", "待收签收", "receipt"),
    /** 发起返工。 */
    REWORK("rework", "发起返工", "rework"),
    /** 完成返工。 */
    REPAIR("repair", "完成返工", "repair"),
    /** 冲销。 */
    REVERSE("reverse", "冲销", "reversal"),
    /** 取消派工。 */
    CANCEL("cancel", "取消派工", "cancellation");

    /** 操作授权后缀。 */
    private final String value;
    /** 界面及审计中文名称。 */
    private final String desc;
    /** 开放平台固定路径后缀。 */
    private final String path;
}
