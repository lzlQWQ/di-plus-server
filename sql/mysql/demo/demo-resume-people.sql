-- 仅供获准开发库。依赖 .135、.136、.139。单连接，遇错立即回滚并断开，首次 18 行，重复 0 行。
-- 仅员工等级和技能字典项可选，使用独立演示值。不创建系统账号、排班、工资、绩效核算和付款。
SET NAMES utf8mb4 COLLATE utf8mb4_0900_as_cs;
CREATE TEMPORARY TABLE demo_people_guard (
    ok tinyint unsigned NOT NULL CHECK (ok=1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
START TRANSACTION;
SET @maker=860723000000030;
SET @dept=860723000000011;
INSERT INTO demo_people_guard (ok)
SELECT DATABASE() IN ('di_plus','di_plus_rehearsal')
    AND EXISTS (SELECT 1 FROM `user` WHERE id=@maker AND username='demo.archive.1'
        AND department_id=@dept AND deleted=0 AND disabled_flag=1 AND administrator_flag=0)
    AND EXISTS (SELECT 1 FROM department WHERE id=@dept AND deleted=0);
-- 两个目录使用虚构示例，重复执行不修改已有选项。
SET @personnel_grade_id = (SELECT id FROM dict WHERE dict_code='personnel_grade' AND deleted=0 AND disabled_flag=0);
SET @personnel_skill_id = (SELECT id FROM dict WHERE dict_code='personnel_skill' AND deleted=0 AND disabled_flag=0);
SET @people_existing=(SELECT COUNT(*) FROM dict_data WHERE id BETWEEN 76122901350001 AND 76122901350007)
    +(SELECT COUNT(*) FROM personnel_team WHERE id=860729000135010)
    +(SELECT COUNT(*) FROM personnel_employee WHERE id IN (860729000135011,860729000135012))
    +(SELECT COUNT(*) FROM personnel_capacity WHERE id IN (860729000135021,860729000135022))
    +(SELECT COUNT(*) FROM attendance_rule WHERE id BETWEEN 76122901360001 AND 76122901360004)
    +(SELECT COUNT(*) FROM performance_rule WHERE id IN (76122901390001,76122901390002));
INSERT INTO demo_people_guard (ok)
SELECT @personnel_grade_id IS NOT NULL AND @personnel_skill_id IS NOT NULL AND @people_existing IN (0,18);
SET @seed=@people_existing=0;
INSERT INTO dict_data (id, dict_id, data_value, data_label, sort_order, remark, create_by, create_time)
SELECT s.id, s.dict_id, s.data_value, s.data_label, s.sort_order, 'DEMO 业务员工目录', @maker, NOW()
FROM (
    SELECT 76122901350001 AS id, @personnel_grade_id AS dict_id, 'DEMO_G1' AS data_value, '初级' AS data_label, 30 AS sort_order
    UNION ALL SELECT 76122901350002, @personnel_grade_id, 'DEMO_G2', '中级', 20
    UNION ALL SELECT 76122901350003, @personnel_grade_id, 'DEMO_G3', '高级', 10
    UNION ALL SELECT 76122901350004, @personnel_skill_id, 'DEMO_S1', '车缝/平车/上领', 40
    UNION ALL SELECT 76122901350005, @personnel_skill_id, 'DEMO_S2', '车缝/平车/装袋', 30
    UNION ALL SELECT 76122901350006, @personnel_skill_id, 'DEMO_S3', '车缝/包缝/锁边', 20
    UNION ALL SELECT 76122901350007, @personnel_skill_id, 'DEMO_S4', '后整/整烫', 10
) s
WHERE @seed AND s.dict_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM dict_data d WHERE d.id=s.id
             OR (d.dict_id=s.dict_id AND (d.data_value=s.data_value OR d.data_label=s.data_label)));

-- 保留历史班组人力和评分示例。两名虚构员工均已离职，不加入在职名单，演示班组停用且不参与排程。
INSERT INTO personnel_team
    (id,department_id,code,name,people,hours,specialty,production,outsourced,scheduled,disabled,remark,create_by,create_time)
SELECT 860729000135010,@dept,'DEMO-T135','DEMO · 夹克车缝班',2,8,'领口、口袋',1,0,0,1,
       'DEMO · 历史人力核对，不参与排程',@maker,'2026-10-01 09:00:00' WHERE @seed;
INSERT INTO personnel_employee
    (id,department_id,code,name,team_id,position_name,hire_date,leave_date,grade,skills,quality_score,speed_score,skill_score,
     total_score,remark,create_by,create_time)
SELECT 860729000135011,@dept,'DEMO-E135A','DEMO · 车缝甲',860729000135010,'DEMO 车缝示例岗','2026-10-05','2026-11-01','中级',
       '车缝/平车/上领、车缝/平车/装袋',90,85,80,255,'DEMO · 历史评分，已离职',@maker,'2026-10-05 08:00:00' WHERE @seed
UNION ALL
SELECT 860729000135012,@dept,'DEMO-E135B','DEMO · 包缝乙',860729000135010,'DEMO 包缝示例岗','2026-10-08','2026-11-01','高级',
       '车缝/包缝/锁边、后整/整烫',88,91,96,275,'DEMO · 历史评分，已离职',@maker,'2026-10-08 08:00:00' WHERE @seed;
INSERT INTO personnel_capacity
    (id,department_id,team_id,work_date,people,hours,extra_people,extra_hours,target_qty,person_hours,remark,create_by,create_time)
SELECT 860729000135021,@dept,860729000135010,'2026-10-12',2,8,0,0,80,16,'DEMO · 正常工时',@maker,'2026-10-12 08:00:00' WHERE @seed
UNION ALL
SELECT 860729000135022,@dept,860729000135010,'2026-10-13',2,8,1,0.5,120,25.5,'DEMO · 增员和加时',@maker,'2026-10-13 08:00:00' WHERE @seed;

-- 依赖 V20261229.136。只新增停用的虚构规则，不改既有记录，不产生排班和工资。
INSERT INTO attendance_rule (id, kind, name, start_minute, end_minute, second_start_minute,
    second_end_minute, third_start_minute, third_end_minute, break_minutes, tolerance,
    paid, disabled_flag, remark, create_by, create_time)
SELECT sample.id, sample.kind, sample.name, sample.start_minute, sample.end_minute,
       sample.second_start_minute, sample.second_end_minute, sample.third_start_minute,
       sample.third_end_minute, sample.break_minutes, sample.tolerance, sample.paid, 1,
       'DEMO 演示规则，启用后方可用于新单', @maker, CURRENT_TIMESTAMP
FROM (
    SELECT 76122901360001 AS id, 'SHIFT' AS kind, 'DEMO 车缝两段班' AS name, 540 AS start_minute,
           720 AS end_minute, 780 AS second_start_minute, 1020 AS second_end_minute,
           NULL AS third_start_minute, NULL AS third_end_minute, 0 AS break_minutes, 5 AS tolerance, NULL AS paid
    UNION ALL SELECT 76122901360002, 'SHIFT', 'DEMO 后整三段跨夜班', 1200, 1380, 1440, 1560, 1590, 1800, 0, 5, NULL
    UNION ALL SELECT 76122901360003, 'LEAVE', 'DEMO 带薪调休', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 1
    UNION ALL SELECT 76122901360004, 'ROLL_CALL', 'DEMO 班前点名', 530, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL
) sample
WHERE @seed AND NOT EXISTS (
    SELECT 1 FROM attendance_rule r
    WHERE r.id = sample.id OR (r.kind = sample.kind AND r.name = sample.name)
);

-- 依赖 V20261229.44，兼容 .139。仅供开发库和隔离副本。最多登记两条停用草稿。
-- 不关联真实员工，不生成核算单、工资或付款。专用主键或同岗位业务键冲突时回滚，不覆盖原数据。
INSERT INTO performance_rule (id, kind, `position`, grade, min_hours, max_hours, base_amount,
                              first_money, next_money, enabled, remark, status, create_by, create_time)
SELECT s.id, s.kind, s.job_name, s.grade, s.min_hours, s.max_hours, s.base_amount,
       s.first_money, s.next_money, 0, 'DEMO 虚构岗位，仅供查看，未启用且未审核', 'DRAFT', @maker, CURRENT_TIMESTAMP
FROM (
    SELECT 76122901390001 AS id, 'POSITION' AS kind, 'DEMO 车缝示例岗' AS job_name,
           '一级' AS grade, 0.0000 AS min_hours, 1.5000 AS max_hours, 120.50 AS base_amount,
           NULL AS first_money, NULL AS next_money
    UNION ALL
    SELECT 76122901390002, 'TENURE', 'DEMO 车缝示例岗', NULL, NULL, NULL, NULL, 20.00, 5.00
) s
WHERE @seed AND NOT EXISTS (
    SELECT 1 FROM performance_rule r
    WHERE r.id = s.id
       OR (r.`position` = s.job_name AND r.kind = s.kind AND (s.kind = 'TENURE' OR r.grade = s.grade))
);

INSERT INTO demo_people_guard (ok)
SELECT (SELECT COUNT(*) FROM dict_data WHERE id BETWEEN 76122901350001 AND 76122901350007 AND deleted=0
        AND dict_id IN (@personnel_grade_id,@personnel_skill_id) AND remark='DEMO 业务员工目录')=7
    AND EXISTS (SELECT 1 FROM personnel_team WHERE id=860729000135010 AND code='DEMO-T135' AND disabled=1 AND scheduled=0 AND deleted=0)
    AND (SELECT COUNT(*) FROM personnel_employee WHERE id IN (860729000135011,860729000135012) AND team_id=860729000135010
        AND total_score=quality_score+speed_score+skill_score AND deleted=0 AND leave_date='2026-11-01')=2
    AND (SELECT COUNT(*) FROM personnel_capacity WHERE id IN (860729000135021,860729000135022)
        AND team_id=860729000135010 AND person_hours=(people+extra_people)*(hours+extra_hours) AND deleted=0)=2
    AND (SELECT COUNT(*) FROM attendance_rule WHERE id BETWEEN 76122901360001 AND 76122901360004
        AND disabled_flag=1 AND deleted=0 AND name LIKE 'DEMO %')=4
    AND (SELECT COUNT(*) FROM performance_rule WHERE id IN (76122901390001,76122901390002)
        AND enabled=0 AND status='DRAFT' AND `position`='DEMO 车缝示例岗')=2;
COMMIT;
DROP TEMPORARY TABLE demo_people_guard;
