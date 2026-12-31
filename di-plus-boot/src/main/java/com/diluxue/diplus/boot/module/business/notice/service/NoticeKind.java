package com.diluxue.diplus.boot.module.business.notice.service;

import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * 领料通知单入口。两个入口的数据表相同，但字段、单号和记录范围均独立授权。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
public enum NoticeKind {
    /** 面料及纱线。 */
    fabric("面料领料通知单", "noticeFabric", DataScopeTypeEnum.NOTICE_FABRIC, BizOrderTypeEnum.NOTICE_FABRIC),
    /** 辅料。 */
    accessory("辅料领料通知单", "noticeAccessory", DataScopeTypeEnum.NOTICE_ACCESSORY, BizOrderTypeEnum.NOTICE_ACCESSORY);

    /** 菜单和审计摘要使用的中文名称。 */
    public final String title;
    /** 查看与修改字段资源，新增填写使用同名加 Create 的资源。 */
    public final String resource;
    /** 当前入口的操作权限前缀，末尾带冒号。 */
    public final String permission;
    /** 按建档部门和创建人计算的记录范围，见 {@link DataScopeTypeEnum}。 */
    public final DataScopeTypeEnum scope;
    /** 创建时交由通用单号工具发号的业务类别，见 {@link BizOrderTypeEnum}。 */
    public final BizOrderTypeEnum number;
    /** 可提交的单头标量字段，明细组 lines 和动态字段另行校验。 */
    public final List<String> headers = List.of("date", "sourceType", "sourceId", "mpsId", "warehouseId", "dueDate", "remark");
    /** 明细只接收来源键、通知数量和备注，物料信息从有权来源推导。 */
    public final List<String> columns = List.of("demand", "quantity", "lineRemark");
    /** 不得通过页面设计取消的单头和行级必填字段。 */
    public final List<String> required = List.of("date", "sourceType", "sourceId", "warehouseId", "lines", "demand", "quantity");

    /** 区分业务入口 -> 绑定独立的权限与编号 -> 固定菜单操作前缀。 */
    NoticeKind(String title, String resource, DataScopeTypeEnum scope, BizOrderTypeEnum number) {
        this.title = title;
        this.resource = resource;
        this.scope = scope;
        this.number = number;
        // 与服务端路由枚举完全一致，不接受表单自选授权资源。
        permission = "notice:" + name() + ":";
    }

    /** 限定状态动作 -> 供操作鉴权和开放接口共同使用。 */
    public List<String> transitions() {
        // 实存过账与冲销仍由下游领料单负责。
        return List.of("autoAllot", "approve", "unapprove", "allocate", "release", "transfer", "void", "delete",
                "split", "undoSplit", "autoIssue", "forceOut", "forceReview", "undoForce", "countResidue");
    }

    /**
     * 已转领料后由下游单据接管预占，通知不再自行过账。
     *
     * @author DiPlus
     * @since 2026/12/28
     */
    @RequiredArgsConstructor
    public enum Status {
        /** 开单后可修改。 */
        DRAFT("草稿"),
        /** 已通过审核，允许分配批次。 */
        APPROVED("已审核"),
        /** 批次已锁定，未生成领料单。 */
        ALLOCATED("已配库"),
        /** 预占由领料单接管。 */
        TRANSFERRED("已转领料"),
        /** 已释放对应额度。 */
        VOID("已作废");

        /** 通知状态的中文展示文案。 */
        public final String title;
    }

    /**
     * 用料来源决定通知明细的唯一键与下游领料入口。
     *
     * @author DiPlus
     * @since 2026/12/28
     */
    @RequiredArgsConstructor
    public enum Source {
        /** 已审生产订单，可继续限定制单。 */
        plan("生产订单"),
        /** 外协加工单的用料行。 */
        process("外协加工"),
        /** 物料加工单的用料行。 */
        material("物料加工"),
        /** 先选发料仓，再绑定该仓可领的原物料批次。 */
        stock("库存物料"),
        /** 选款后按款号用料行确定物料和规格，不占生产订单需求。 */
        style("款号 BOM");

        /** 独立领用只转其他出库，不占用生产、加工或制单的需求。 */
        public static boolean independent(String type) {
            return stock.name().equals(type) || style.name().equals(type);
        }

        /** 来源中文展示文案。 */
        public final String title;
    }
}
