-- 作者：lzl。仅限衣智测试库 192.168.1.243:3308/cy、租户 171。用于区分网页保存与日志同步问题。
-- 先核对两端编码和名称均未占用、操作员、客户序号及 Flink 保存点。只执行一次，影响应为 1 行。
-- 沿用衣智发号函数，随客户新增更新发号记录。保留样本和接收记录，结果不明时按编码核对，不重发。
INSERT INTO cy.ba_customer
    (id, tenant_id, idx, code, name, historical_customer_name, name_tw, name_en, name_vi, name_ja,
     create_user_id, modify_user_id, create_time, modify_time, state)
SELECT cy.nextval('ba_customer'), 171, 6, '00Qa12301820171', '宁波深蓝雅韵服饰有限公司',
       '宁波深蓝雅韵服饰有限公司', '宁波深蓝雅韵服饰有限公司', '宁波深蓝雅韵服饰有限公司',
       '宁波深蓝雅韵服饰有限公司', '宁波深蓝雅韵服饰有限公司', u.id, u.id, NOW(), NOW(), 1
FROM cy.sm_user u
LEFT JOIN cy.ba_customer c ON c.tenant_id = u.tenant_id
    AND (c.code = '00Qa12301820171' OR c.name = '宁波深蓝雅韵服饰有限公司' OR c.idx >= 6)
WHERE DATABASE() = 'cy' AND @@server_id = 2433308 AND u.tenant_id = 171
  AND u.id = 462088 AND u.state = 1 AND u.is_mobile = 0 AND c.id IS NULL;
