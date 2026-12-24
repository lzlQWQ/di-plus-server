-- 仅限本机开发和测试。依赖 V20261224.25。无密钥、无权限、禁用账号。
DROP PROCEDURE IF EXISTS demo_open_1224;
DELIMITER $$
CREATE PROCEDURE demo_open_1224()
BEGIN
    DECLARE EXIT HANDLER FOR SQLEXCEPTION BEGIN ROLLBACK; RESIGNAL; END;
    START TRANSACTION;
    IF NOT EXISTS(SELECT 1 FROM open_app WHERE id=860724000004001 AND app_id='demo_fabric_sync' AND account_id=860724000004002) THEN
        INSERT INTO user(id,user_uid,department_id,username,active_username,password,real_name,disabled_flag,administrator_flag,create_by,update_by)
        SELECT 860724000004002,'open:demo_fabric_sync',department_id,'demo_fabric_sync','demo_fabric_sync','!','DEMO · 采购同步（API）',1,0,1,1 FROM user WHERE id=1;
        IF ROW_COUNT()<>1 THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Missing demo department'; END IF;
        INSERT INTO open_app(id,app_id,name,account_id,enabled,create_by,update_by)
        VALUES(860724000004001,'demo_fabric_sync','DEMO · 采购同步',860724000004002,0,1,1);
        INSERT INTO open_call(id,app_id,request_id,route,result_code,http_status,duration_ms,success) VALUES
        (860724000004003,860724000004001,'DEMO-OPEN-001','GET /openapi/supply/Warehouse/page','INVALID_APP',401,3,0);
    END IF;
    COMMIT;
END$$
DELIMITER ;
CALL demo_open_1224();
DROP PROCEDURE demo_open_1224;
