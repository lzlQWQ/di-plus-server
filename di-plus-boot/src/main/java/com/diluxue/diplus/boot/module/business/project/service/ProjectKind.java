package com.diluxue.diplus.boot.module.business.project.service;

import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.sample.service.SampleKind;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import java.util.List;

/** 两个独立的研发入口，共用物理主从表，各自校验字段、状态与记录范围。
 * @author DiPlus
 * @since 2026/12/29
 */
public enum ProjectKind {
    /** 企划设计流转至样品。 */
    design("DESIGN_TASK","designTask",SampleKind.order,"itemName styleId quantity color size lineRemark"),
    /** 立项流转至报价。 */
    bid("BID_PROJECT","bidProject",SampleKind.quote,"itemName styleId quantity materialId consumption price bidPrice lineRemark");

    /** 主资源。 */
    public final String resource;
    /** 权限码前缀。 */
    public final String permission;
    /** 下游类型。 */
    public final SampleKind target;
    /** 单据记录范围。 */
    public final DataScopeTypeEnum scope;
    /** 单号生成规则。 */
    public final BizOrderTypeEnum number;
    /** 变更审计类别。 */
    public final int audit;
    /** 行白名单。 */
    public final List<String> columns;
    /** 两个入口均可写入的头字段。 */
    public final List<String> headers=List.of("name","dueDate","employeeId","customerId","fileId","remark");

    /** 绑定固定的注册名称 -> 校验权限目录、编号与范围存在。 */
    ProjectKind(String key,String resource,SampleKind target,String columns) {
        this.resource=resource;
        this.target=target;
        this.columns=List.of(columns.split(" "));
        permission="project:"+name()+":";
        scope=DataScopeTypeEnum.valueOf(key);
        number=BizOrderTypeEnum.valueOf(key);
        audit=DataChangeLogBusinessTypeEnum.valueOf(key).getValue();
    }

    /** 审批前可撤回，审批后先处理下游，评审和投标不能跨入口办理。 */
    public enum Stage {
        DRAFT("草稿"), PENDING("待审核"), APPROVED("已审核"), TRANSFERRED("已转单"),
        FINISHED("已打样"), REVIEWED("已评审"), SUBMITTED("已投标"), AWARDED("已登记结果"),
        ARCHIVED("已归档"), CANCELLED("已作废");
        /** 表格筛选及导出采用统一中文值。 */
        public final String label;
        /** 对应业务状态。 */
        Stage(String label) { this.label=label; }
    }
}
