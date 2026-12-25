-- 仅登记公司级设计操作。已有角色、个人授权、个人列偏好不变。
-- 临时表的主键和 CHECK 约束在业务菜单缺失、重号或冲突时阻止写入。出错须停止并回滚。
CREATE TEMPORARY TABLE tmp_design_resources (
  resource_code varchar(64) PRIMARY KEY, query_code varchar(128), caption varchar(64), has_rows tinyint, seq int
) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_as_cs;
INSERT INTO tmp_design_resources VALUES
  ('productCategory','product:category:query','',0,0),
  ('productStyle','product:style:query','',0,1),
  ('productBrand','product:brand:query','',0,2),
  ('productColor','product:color:query','颜色档案 · ',0,3),
  ('productColorCategory','product:color:query','颜色分类 · ',0,4),
  ('productSizeGroup','product:sizeGroup:query','尺码组档案 · ',0,5),
  ('productSize','product:sizeGroup:query','尺码档案 · ',0,6),
  ('productItem','product:item:query','',1,7),
  ('materialCategory','material:category:query','',0,8),
  ('materialConversion','material:conversion:query','',0,9),
  ('materialItem','material:item:query','',1,10),
  ('materialAccessory','material:accessory:query','',1,11),
  ('partnerFactoryCategory','partner:factoryCategory:query','',0,12),
  ('partnerSupplierCategory','partner:supplierCategory:query','',0,13),
  ('partnerFactory','partner:factory:query','',0,14),
  ('partnerSupplier','partner:supplier:query','',0,15),
  ('basicCurrency','basic:currency:query','',0,16),
  ('basicCountry','basic:country:query','',0,17),
  ('basicCompany','basic:company:query','',0,18),
  ('basicTransport','basic:transport:query','',0,19),
  ('basicDeliveryAddress','basic:deliveryaddress:query','',0,20),
  ('basicDeliveryCategory','basic:deliverycategory:query','',0,21),
  ('basicDeliveryCompany','basic:deliverycompany:query','',0,22),
  ('partnerSupplierAddress','partner:supplieraddress:query','',0,23),
  ('customer','customer:archive:query','',0,24),
  ('basicCovenant','basic:covenant:query','',0,25),
  ('basicBankAccount','basic:bankaccount:query','',0,26),
  ('productStandard','product:standard:query','',0,27),
  ('fabricPurchase','order:fabricpurchase:query','',1,28),
  ('accessoryPurchase','order:accessorypurchase:query','',1,29),
  ('productionOrder','order:productionorder:query','',1,30),
  ('fabricRequisition','order:fabricrequisition:query','',1,31),
  ('accessoryRequisition','order:accessoryrequisition:query','',1,32),
  ('processGroup','process:group:query','',0,33),
  ('processOperation','process:operation:query','工序档案 · ',0,34),
  ('processCategory','process:category:query','工序分类 · ',0,35),
  ('processOutsource','process:outsource:query','',0,36),
  ('processPart','process:part:query','',0,37),
  ('supplySubject','supply:subject:query','',0,38),
  ('supplyReceipt','supply:receipt:query','',0,39),
  ('supplyQuality','supply:quality:query','',0,40),
  ('supplyInbound','supply:inbound:query','',0,41),
  ('supplyReject','supply:reject:query','',0,42),
  ('supplyReturn','supply:return:query','',0,43),
  ('supplyHold','supply:hold:query','',0,44),
  ('supplyTransit','supply:transit:query','',0,45),
  ('supplyIssue','supply:issue:query','',0,46),
  ('supplyExtra','supply:extra:query','',0,47),
  ('supplyRefund','supply:refund:query','',0,48),
  ('supplyBom','supply:bom:query','',0,49),
  ('supplySubstitute','supply:substitute:query','',0,50),
  ('supplyRate','supply:rate:query','',0,51),
  ('supplySchedule','supply:schedule:query','',0,52),
  ('supplyProgress','supply:progress:query','',0,53),
  ('supplyOutsource','supply:outsource:query','',0,54),
  ('supplyAccept','supply:accept:query','',0,55),
  ('supplySettlement','supply:settlement:query','',0,56),
  ('supplyPayment','supply:payment:query','',0,57),
  ('basicWarehouse','basic:warehouse:query','仓库档案 · ',0,58),
  ('basicLocation','basic:location:query','货位档案 · ',0,59),
  ('productSuitPart','product:suitPart:query','',0,60),
  ('productSizePart','product:sizePart:query','尺寸部位档案 · ',0,61),
  ('productSizePartCategory','product:sizePartCategory:query','尺寸部位分类 · ',0,62),
  ('productCraft','product:craft:query','工艺说明 · ',0,63),
  ('productCraftCategory','product:craftCategory:query','工艺说明分类 · ',0,64),
  ('productItemRoute','product:route:query','',1,65),
  ('materialControl','material:control:query','',0,66);
CREATE TEMPORARY TABLE tmp_design_ops (
  op varchar(32) PRIMARY KEY, caption varchar(32), seq int
) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_as_cs;
INSERT INTO tmp_design_ops VALUES
  ('edit','编辑页面',0),
  ('fields','字段管理',1),
  ('layout','布局管理',2),
  ('required','必填管理',3),
  ('buttons','按钮管理',4),
  ('rows','明细列管理',5),
  ('remove','删除动态字段',6),
  ('publish','发布页面',7);
CREATE TEMPORARY TABLE tmp_design_points (
  code varchar(128) PRIMARY KEY, caption varchar(100), pid bigint unsigned NOT NULL, sort_no int
) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_as_cs;
CREATE TEMPORARY TABLE tmp_design_check (valid_count int NOT NULL CHECK (valid_count = 478));
START TRANSACTION;
INSERT INTO tmp_design_points
SELECT CONCAT('design:',r.resource_code,':',o.op),CONCAT(r.caption,o.caption),p.id,200+r.seq*10+o.seq
FROM tmp_design_resources r
JOIN menu q ON q.api_perms=r.query_code AND q.menu_type=3 AND q.deleted=0
JOIN menu p ON p.id=q.parent_id AND p.menu_type=2 AND p.deleted=0
JOIN tmp_design_ops o ON o.op<>'rows' OR r.has_rows=1;
INSERT INTO tmp_design_check SELECT COUNT(*) FROM tmp_design_points;
SET @design_start=(SELECT MAX(id) FROM menu);
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,perms_type,api_perms,web_perms,context_menu_id,create_by,update_by)
SELECT @design_start+ROW_NUMBER() OVER(ORDER BY d.sort_no),'',d.caption,3,d.pid,d.sort_no,1,d.code,d.code,d.pid,1,1
FROM tmp_design_points d
WHERE NOT EXISTS (SELECT 1 FROM menu m WHERE m.deleted=0 AND (m.api_perms=d.code OR m.web_perms=d.code));
INSERT INTO tmp_design_check
SELECT COUNT(*) FROM tmp_design_points d JOIN menu m ON m.api_perms=d.code AND m.web_perms=d.code
 AND m.parent_id=d.pid AND m.menu_type=3 AND m.deleted=0;
COMMIT;
DROP TEMPORARY TABLE tmp_design_check,tmp_design_points,tmp_design_ops,tmp_design_resources;
