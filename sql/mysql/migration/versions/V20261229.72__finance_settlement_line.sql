-- 结算明细继承已过账的销售出库或外协结算单部门及创建人。只新增一张空表，无历史回填与授权。
-- 执行前核对同名对象。中断或重入时先核对实际结构，不能用同名表跳过不兼容结构。
CREATE TABLE finance_settlement_line (
    id bigint(20) unsigned NOT NULL COMMENT '主键',
    source_type varchar(8) NOT NULL COMMENT '来源类型',
    document_id bigint(20) unsigned NOT NULL COMMENT '来源单据',
    line_id bigint(20) unsigned NOT NULL COMMENT '来源明细',
    number varchar(32) NULL COMMENT '独立结算号或原外协结算号',
    status varchar(16) NOT NULL COMMENT '结算状态',
    action_code varchar(32) NOT NULL COMMENT '本次结算操作',
    consumption_id bigint(20) unsigned NULL COMMENT '扣费核销单',
    fee decimal(20,2) unsigned NOT NULL COMMENT '按原领料价计算的实耗扣费',
    delta decimal(20,2) NOT NULL COMMENT '有符号结算调整额',
    amount decimal(20,2) unsigned NOT NULL COMMENT '结算净额',
    payment decimal(20,2) unsigned NOT NULL COMMENT '内部支付登记额',
    current_flag tinyint unsigned NULL COMMENT '当前版本标记，历史行为空',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '并发版本',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '修改人',
    update_time datetime DEFAULT NULL COMMENT '修改时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_settlement_source (source_type,line_id,current_flag),
    UNIQUE KEY uk_settlement_consume (consumption_id,current_flag),
    KEY idx_settlement_document (source_type,document_id,current_flag)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='财务往来：成品出货及外协结算逐次快照';
-- source_type: SALE 销售出库、COOP 外协结算。current_flag: 1 当前，NULL 历史。
-- status: OPEN 待结、CLOSED 关闭、PENDING 待财审、REVIEWED 已财审、PAID 内部已登记。
-- action_code: closeSettlement/reopenSettlement 关开待结、transferSettlement 批转、reviewSettlement/unreviewSettlement 财审及撤审、
-- generateFee 扣费、adjustSettlement 调整、paySettlement/reversePayment 内部支付及冲销、cancelSettlement 取消。
