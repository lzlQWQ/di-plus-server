-- 可选示例。仅建立独立的 IP 字典，不自动发布页面、不授权、不设置外发地址。
START TRANSACTION;
SET @dict_id=(SELECT COALESCE(MAX(id),0)+1 FROM dict);
INSERT INTO dict(id,dict_code,dict_name,remark)
SELECT @dict_id,'demo_dynamic_ip','DEMO · IP','页面设计示例'
WHERE NOT EXISTS(SELECT 1 FROM dict WHERE dict_code='demo_dynamic_ip');
SET @dict_id=(SELECT id FROM dict WHERE dict_code='demo_dynamic_ip' AND remark='页面设计示例' AND deleted=0);
SET @data_id=(SELECT COALESCE(MAX(id),0) FROM dict_data);
INSERT INTO dict_data(id,dict_id,data_value,data_label,sort_order)
WITH RECURSIVE seq(n) AS (SELECT 1 UNION ALL SELECT n+1 FROM seq WHERE n<100)
SELECT @data_id+n,@dict_id,CONCAT('IP-',LPAD(n,3,'0')),CONCAT('示例 IP ',LPAD(n,3,'0')),101-n
FROM seq WHERE @dict_id IS NOT NULL AND NOT EXISTS(
    SELECT 1 FROM dict_data WHERE dict_id=@dict_id AND data_value=CONCAT('IP-',LPAD(n,3,'0')) AND deleted=0
);
COMMIT;
