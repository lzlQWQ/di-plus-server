-- 基础档案：员工等级与技能目录。按字典编码补缺，不调整已有目录、员工资料和授权。
-- 与其他字典初始化脚本串行执行，使用同一会话。若同码目录停用或已删除，先由管理员核实。
START TRANSACTION;
SET @dict_id = (SELECT COALESCE(MAX(id), 0) FROM dict);

SET @dict_id = @dict_id + 1;
INSERT INTO dict (id, dict_name, dict_code, remark, create_time, update_time)
SELECT @dict_id, '业务员工·员工等级', 'personnel_grade',
       '填写等级名称，最多32个字。选取后保存当时的名称，改名不回刷历史。',
       CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM dict WHERE dict_code = 'personnel_grade');

SET @dict_id = @dict_id + 1;
INSERT INTO dict (id, dict_name, dict_code, remark, create_time, update_time)
SELECT @dict_id, '业务员工·技能分类', 'personnel_skill',
       '显示名称用斜线分层，例如车缝/平车/上领。每项不含顿号。员工档案保留选取时的路径。',
       CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM dict WHERE dict_code = 'personnel_skill');
COMMIT;
