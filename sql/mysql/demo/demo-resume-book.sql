-- 仅限获准的开发库和隔离副本，依赖 .69 及停用演示设计员。首次新增一个停用账套，重跑零行。
-- 不启用财务配置，不新增制证模板、分录、凭证或原单占用。同一连接执行，遇错立即回滚并断开。
SET NAMES utf8mb4 COLLATE utf8mb4_0900_as_cs;
CREATE TEMPORARY TABLE demo_book_guard (
    ok tinyint unsigned NOT NULL CHECK (ok=1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
START TRANSACTION;
SET @demo_book_id=860729000175001;
SET @demo_book_no='DEMO-F175-B01';
SET @demo_book_name='DEMO · 工装采购试算账套';
SET @demo_book_maker=860723000000030;
INSERT INTO demo_book_guard (ok)
SELECT DATABASE() IN ('di_plus','di_plus_rehearsal')
    AND EXISTS (SELECT 1 FROM `user` WHERE id=@demo_book_maker AND username='demo.archive.1'
        AND disabled_flag=1 AND administrator_flag=0 AND deleted=0)
    AND NOT EXISTS (SELECT 1 FROM finance_voucher WHERE book_id=@demo_book_id);
INSERT INTO finance_voucher (id,kind,number,status,name,remark,attempts,version,deleted,create_by,create_time)
SELECT @demo_book_id,'book',@demo_book_no,'DISABLED',@demo_book_name,
       '开发演示，未启用，不连接外部账务系统',0,0,0,@demo_book_maker,CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM finance_voucher WHERE id=@demo_book_id OR number=@demo_book_no
    OR (kind='book' AND name=@demo_book_name));
INSERT INTO demo_book_guard (ok)
SELECT COUNT(*)=1 FROM finance_voucher WHERE id=@demo_book_id AND number=@demo_book_no AND kind='book'
    AND name=@demo_book_name AND create_by=@demo_book_maker AND version=0 AND deleted=0 AND status='DISABLED';
COMMIT;
DROP TEMPORARY TABLE demo_book_guard;
