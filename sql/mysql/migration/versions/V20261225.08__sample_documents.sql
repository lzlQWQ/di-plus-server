-- 样衣管理。仅在已完成 20261225.07 的开发库按顺序执行。
CREATE TABLE sample_document (
  id bigint(20) unsigned NOT NULL COMMENT '主键',
  number varchar(32) NOT NULL COMMENT '单号',
  kind varchar(32) NOT NULL COMMENT '业务类别',
  status varchar(32) NOT NULL COMMENT '状态',
  department_id bigint(20) unsigned NOT NULL COMMENT '建档部门',
  biz_date date NOT NULL COMMENT '业务日期',
  style_id bigint(20) unsigned NULL COMMENT '款号',
  customer_id bigint(20) unsigned NULL COMMENT '客户',
  labor_cost decimal(26,8) unsigned NULL COMMENT '加工费',
  other_cost decimal(26,8) unsigned NULL COMMENT '其他费用',
  profit_rate decimal(26,8) unsigned NULL COMMENT '利润率（%）',
  due_date date NULL COMMENT '到期日',
  sample_type varchar(120) NULL COMMENT '样品类型',
  source_id bigint(20) unsigned NULL COMMENT '样品订单',
  employee_id bigint(20) unsigned NULL COMMENT '员工',
  biz_result varchar(120) NULL COMMENT '评审结论',
  remark varchar(500) NULL COMMENT '备注',
  amount decimal(26,8) unsigned NULL COMMENT '金额',
  return_date date NULL COMMENT '归还日期',
  version int unsigned NOT NULL DEFAULT 1 COMMENT '版本',
  deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除标识',
  create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
  create_time datetime NOT NULL COMMENT '创建时间',
  update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
  update_time datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY(id),
  UNIQUE KEY uk_sample_number(number),
  KEY idx_sample_page(kind,deleted,status,create_time),
  KEY idx_sample_order(source_id,kind,deleted,status),
  KEY idx_sample_style(style_id,deleted),
  KEY idx_sample_customer(customer_id,deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='样衣管理 · 业务单据';
-- kind：quote 报价单、order 样品订单、schedule 样板排期、review 样衣评审、loan 样衣借还、progress 样板生产进度、capacity 样衣产能登记、wage 样衣工工资。status：DRAFT 草稿，APPROVED 已审核，VOID 已作废，RETURNED 已归还。
-- deleted：0 有效，1 已移除。

CREATE TABLE sample_line (
  id bigint(20) unsigned NOT NULL COMMENT '主键',
  document_id bigint(20) unsigned NOT NULL COMMENT '样衣单据主键',
  biz_seq int unsigned NOT NULL COMMENT '行位置',
  material_id bigint(20) unsigned NULL COMMENT '面辅料',
  spec varchar(120) NULL COMMENT '规格',
  quantity decimal(26,8) unsigned NULL COMMENT '数量',
  price decimal(26,8) unsigned NULL COMMENT '单价',
  color varchar(120) NULL COMMENT '颜色',
  biz_size varchar(120) NULL COMMENT '尺码',
  employee_id bigint(20) unsigned NULL COMMENT '员工',
  node_id bigint(20) unsigned NULL COMMENT '样板节点',
  start_date date NULL COMMENT '开始日期',
  end_date date NULL COMMENT '结束日期',
  part varchar(120) NULL COMMENT '部位',
  issue varchar(500) NULL COMMENT '问题',
  suggestion varchar(500) NULL COMMENT '建议',
  progress decimal(26,8) unsigned NULL COMMENT '进度（%）',
  hours decimal(26,8) unsigned NULL COMMENT '工时',
  source_id bigint(20) unsigned NULL COMMENT '样品订单',
  work_name varchar(120) NULL COMMENT '工作内容',
  line_remark varchar(500) NULL COMMENT '明细备注',
  line_amount decimal(26,8) unsigned NULL COMMENT '行金额',
  version int unsigned NOT NULL DEFAULT 1 COMMENT '版本',
  deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除标识',
  create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
  create_time datetime NOT NULL COMMENT '创建时间',
  update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
  update_time datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY(id),
  KEY idx_sample_lines(document_id,deleted,biz_seq),
  KEY idx_sample_material(material_id,deleted),
  KEY idx_sample_link(source_id,deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='样衣管理 · 单据明细';
-- deleted：0 有效，1 已移除。

START TRANSACTION;
SET @sample_dict=(SELECT COALESCE(MAX(id),0) FROM dict);
SET @sample_dict=@sample_dict+1;
INSERT INTO dict(id,dict_name,dict_code,remark) VALUES (@sample_dict,'样板生产节点','sample_node','样板排期、生产进度共用');
SET @sample_node=(SELECT COALESCE(MAX(id),0) FROM dict_data);
SET @sample_node=@sample_node+1;
INSERT INTO dict_data(id,dict_id,data_value,data_label,sort_order) VALUES (@sample_node,@sample_dict,'1','打版',1);
SET @sample_node=@sample_node+1;
INSERT INTO dict_data(id,dict_id,data_value,data_label,sort_order) VALUES (@sample_node,@sample_dict,'2','裁剪',2);
SET @sample_node=@sample_node+1;
INSERT INTO dict_data(id,dict_id,data_value,data_label,sort_order) VALUES (@sample_node,@sample_dict,'3','车缝',3);
SET @sample_node=@sample_node+1;
INSERT INTO dict_data(id,dict_id,data_value,data_label,sort_order) VALUES (@sample_node,@sample_dict,'4','整烫',4);
SET @sample_node=@sample_node+1;
INSERT INTO dict_data(id,dict_id,data_value,data_label,sort_order) VALUES (@sample_node,@sample_dict,'5','检验',5);
SET @sample_node=@sample_node+1;
INSERT INTO dict_data(id,dict_id,data_value,data_label,sort_order) VALUES (@sample_node,@sample_dict,'6','交样',6);
COMMIT;
