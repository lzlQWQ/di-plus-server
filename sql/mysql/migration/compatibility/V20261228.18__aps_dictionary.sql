-- 排产档案字典增量（MySQL 8）。作者：lzl
-- 前置版本：V20261228.17（并依赖 V20261224.13 的 order_class 字典与 V20261225.08 的 sample_node 字典）。
-- 说明：
--   1. 新增 order_report_node（排产档案 · 订单上报节点）及 19 条原编码（001～020，排除 009，保留前导零）。
--   2. 复用现有 order_class、sample_node，保留原有 order_period、order_stage 不改不删。
--   3. 停写字典并备份后在同一数据库连接中顺序执行，遇错即停并回滚，禁止重复执行。

START TRANSACTION;

SET @order_class_dict = (SELECT id FROM dict WHERE dict_code = 'order_class' AND deleted = 0 AND disabled_flag = 0);
SET @sample_node_dict = (SELECT id FROM dict WHERE dict_code = 'sample_node' AND deleted = 0 AND disabled_flag = 0);

-- 前置字典缺失或 order_report_node 已存在时不分配主键，首次插入即报错回滚。
SET @dict_id = (
    SELECT COALESCE(MAX(id), 0) FROM dict
    HAVING @order_class_dict IS NOT NULL
       AND @sample_node_dict IS NOT NULL
       AND COUNT(CASE WHEN dict_code = 'order_report_node' THEN 1 END) = 0
);
SET @dict_id = @dict_id + 1;
SET @aps_order_report_dict_id = @dict_id;

INSERT INTO dict (id, dict_name, dict_code, remark, create_by, update_by)
VALUES (@aps_order_report_dict_id, '排产档案 · 订单上报节点', 'order_report_node', '生产节点订单进度上报编码（001～020，排除009，保留前导零）', 1, 1);

SET @dict_data_id = (SELECT COALESCE(MAX(id), 0) FROM dict_data);

SET @dict_data_id = @dict_data_id + 1;
INSERT INTO dict_data (id, dict_id, data_value, data_label, sort_order, create_by, update_by)
VALUES (@dict_data_id, @aps_order_report_dict_id, '001', '样衣', 1, 1, 1);

SET @dict_data_id = @dict_data_id + 1;
INSERT INTO dict_data (id, dict_id, data_value, data_label, sort_order, create_by, update_by)
VALUES (@dict_data_id, @aps_order_report_dict_id, '002', '面料', 2, 1, 1);

SET @dict_data_id = @dict_data_id + 1;
INSERT INTO dict_data (id, dict_id, data_value, data_label, sort_order, create_by, update_by)
VALUES (@dict_data_id, @aps_order_report_dict_id, '003', '辅料', 3, 1, 1);

SET @dict_data_id = @dict_data_id + 1;
INSERT INTO dict_data (id, dict_id, data_value, data_label, sort_order, create_by, update_by)
VALUES (@dict_data_id, @aps_order_report_dict_id, '004', '裁剪', 4, 1, 1);

SET @dict_data_id = @dict_data_id + 1;
INSERT INTO dict_data (id, dict_id, data_value, data_label, sort_order, create_by, update_by)
VALUES (@dict_data_id, @aps_order_report_dict_id, '005', '车缝上线', 5, 1, 1);

SET @dict_data_id = @dict_data_id + 1;
INSERT INTO dict_data (id, dict_id, data_value, data_label, sort_order, create_by, update_by)
VALUES (@dict_data_id, @aps_order_report_dict_id, '006', '车缝下线', 6, 1, 1);

SET @dict_data_id = @dict_data_id + 1;
INSERT INTO dict_data (id, dict_id, data_value, data_label, sort_order, create_by, update_by)
VALUES (@dict_data_id, @aps_order_report_dict_id, '007', '尾部', 7, 1, 1);

SET @dict_data_id = @dict_data_id + 1;
INSERT INTO dict_data (id, dict_id, data_value, data_label, sort_order, create_by, update_by)
VALUES (@dict_data_id, @aps_order_report_dict_id, '008', '出货', 8, 1, 1);

SET @dict_data_id = @dict_data_id + 1;
INSERT INTO dict_data (id, dict_id, data_value, data_label, sort_order, create_by, update_by)
VALUES (@dict_data_id, @aps_order_report_dict_id, '010', '印绣花', 9, 1, 1);

SET @dict_data_id = @dict_data_id + 1;
INSERT INTO dict_data (id, dict_id, data_value, data_label, sort_order, create_by, update_by)
VALUES (@dict_data_id, @aps_order_report_dict_id, '011', '水洗', 10, 1, 1);

SET @dict_data_id = @dict_data_id + 1;
INSERT INTO dict_data (id, dict_id, data_value, data_label, sort_order, create_by, update_by)
VALUES (@dict_data_id, @aps_order_report_dict_id, '012', '012', 11, 1, 1);

SET @dict_data_id = @dict_data_id + 1;
INSERT INTO dict_data (id, dict_id, data_value, data_label, sort_order, create_by, update_by)
VALUES (@dict_data_id, @aps_order_report_dict_id, '013', '013', 12, 1, 1);

SET @dict_data_id = @dict_data_id + 1;
INSERT INTO dict_data (id, dict_id, data_value, data_label, sort_order, create_by, update_by)
VALUES (@dict_data_id, @aps_order_report_dict_id, '014', '014', 13, 1, 1);

SET @dict_data_id = @dict_data_id + 1;
INSERT INTO dict_data (id, dict_id, data_value, data_label, sort_order, create_by, update_by)
VALUES (@dict_data_id, @aps_order_report_dict_id, '015', '015', 14, 1, 1);

SET @dict_data_id = @dict_data_id + 1;
INSERT INTO dict_data (id, dict_id, data_value, data_label, sort_order, create_by, update_by)
VALUES (@dict_data_id, @aps_order_report_dict_id, '016', '016', 15, 1, 1);

SET @dict_data_id = @dict_data_id + 1;
INSERT INTO dict_data (id, dict_id, data_value, data_label, sort_order, create_by, update_by)
VALUES (@dict_data_id, @aps_order_report_dict_id, '017', '017', 16, 1, 1);

SET @dict_data_id = @dict_data_id + 1;
INSERT INTO dict_data (id, dict_id, data_value, data_label, sort_order, create_by, update_by)
VALUES (@dict_data_id, @aps_order_report_dict_id, '018', '018', 17, 1, 1);

SET @dict_data_id = @dict_data_id + 1;
INSERT INTO dict_data (id, dict_id, data_value, data_label, sort_order, create_by, update_by)
VALUES (@dict_data_id, @aps_order_report_dict_id, '019', '019', 18, 1, 1);

SET @dict_data_id = @dict_data_id + 1;
INSERT INTO dict_data (id, dict_id, data_value, data_label, sort_order, create_by, update_by)
VALUES (@dict_data_id, @aps_order_report_dict_id, '020', '020', 19, 1, 1);

COMMIT;
