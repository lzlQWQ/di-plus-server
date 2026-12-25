-- 复用原页面的按钮管理权限所在菜单，独立授权，不写入角色授权表。
CREATE TEMPORARY TABLE tmp_hook_modules (
  resource_code varchar(64) PRIMARY KEY, caption varchar(64) NOT NULL
) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_as_cs;
INSERT INTO tmp_hook_modules VALUES
  ('productCategory','调用 Webhook'),
  ('productStyle','调用 Webhook'),
  ('productBrand','调用 Webhook'),
  ('productColor','颜色档案 · 调用 Webhook'),
  ('productColorCategory','颜色分类 · 调用 Webhook'),
  ('productSizeGroup','尺码组档案 · 调用 Webhook'),
  ('productSize','尺码档案 · 调用 Webhook'),
  ('materialCategory','调用 Webhook'),
  ('materialConversion','调用 Webhook'),
  ('partnerFactoryCategory','调用 Webhook'),
  ('partnerSupplierCategory','调用 Webhook'),
  ('partnerFactory','调用 Webhook'),
  ('partnerSupplier','调用 Webhook'),
  ('basicCurrency','调用 Webhook'),
  ('basicCountry','调用 Webhook'),
  ('basicCompany','调用 Webhook'),
  ('basicTransport','调用 Webhook'),
  ('basicDeliveryAddress','调用 Webhook'),
  ('basicDeliveryCategory','调用 Webhook'),
  ('basicDeliveryCompany','调用 Webhook'),
  ('partnerSupplierAddress','调用 Webhook'),
  ('customer','调用 Webhook'),
  ('basicCovenant','调用 Webhook'),
  ('basicBankAccount','调用 Webhook'),
  ('productStandard','调用 Webhook'),
  ('fabricPurchase','调用 Webhook'),
  ('accessoryPurchase','调用 Webhook'),
  ('productionOrder','调用 Webhook'),
  ('fabricRequisition','调用 Webhook'),
  ('accessoryRequisition','调用 Webhook'),
  ('processGroup','调用 Webhook'),
  ('processOperation','工序档案 · 调用 Webhook'),
  ('processCategory','工序分类 · 调用 Webhook'),
  ('processOutsource','调用 Webhook'),
  ('processPart','调用 Webhook'),
  ('supplySubject','调用 Webhook'),
  ('supplyReceipt','调用 Webhook'),
  ('supplyQuality','调用 Webhook'),
  ('supplyInbound','调用 Webhook'),
  ('supplyReject','调用 Webhook'),
  ('supplyReturn','调用 Webhook'),
  ('supplyHold','调用 Webhook'),
  ('supplyTransit','调用 Webhook'),
  ('supplyIssue','调用 Webhook'),
  ('supplyExtra','调用 Webhook'),
  ('supplyRefund','调用 Webhook'),
  ('supplyBom','调用 Webhook'),
  ('supplySubstitute','调用 Webhook'),
  ('supplyRate','调用 Webhook'),
  ('supplySchedule','调用 Webhook'),
  ('supplyProgress','调用 Webhook'),
  ('supplyOutsource','调用 Webhook'),
  ('supplyAccept','调用 Webhook'),
  ('supplySettlement','调用 Webhook'),
  ('supplyPayment','调用 Webhook'),
  ('basicWarehouse','仓库档案 · 调用 Webhook'),
  ('basicLocation','货位档案 · 调用 Webhook'),
  ('productSuitPart','调用 Webhook'),
  ('productSizePart','尺寸部位档案 · 调用 Webhook'),
  ('productSizePartCategory','尺寸部位分类 · 调用 Webhook'),
  ('productCraft','工艺说明 · 调用 Webhook'),
  ('productCraftCategory','工艺说明分类 · 调用 Webhook'),
  ('productItemRoute','调用 Webhook'),
  ('materialControl','调用 Webhook');
CREATE TEMPORARY TABLE tmp_hook_check (valid_count int NOT NULL CHECK (valid_count=64));
START TRANSACTION;
SET @hook_start=(SELECT COALESCE(MAX(id),0) FROM menu);
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,perms_type,api_perms,web_perms,context_menu_id,create_by,update_by)
SELECT @hook_start+ROW_NUMBER() OVER(ORDER BY m.id),'',d.caption,3,m.parent_id,m.sort+4,1,
       CONCAT('design:',d.resource_code,':webhook'),CONCAT('design:',d.resource_code,':webhook'),m.parent_id,1,1
FROM tmp_hook_modules d JOIN menu m ON m.api_perms=CONCAT('design:',d.resource_code,':buttons') AND m.deleted=0 AND m.menu_type=3
WHERE NOT EXISTS (SELECT 1 FROM menu e WHERE e.api_perms=CONCAT('design:',d.resource_code,':webhook') AND e.deleted=0);
INSERT INTO tmp_hook_check
SELECT COUNT(DISTINCT d.resource_code) FROM tmp_hook_modules d
JOIN menu m ON m.api_perms=CONCAT('design:',d.resource_code,':webhook') AND m.api_perms=m.web_perms AND m.deleted=0
JOIN menu b ON b.api_perms=CONCAT('design:',d.resource_code,':buttons') AND b.parent_id=m.parent_id AND b.deleted=0;
COMMIT;
DROP TEMPORARY TABLE tmp_hook_modules,tmp_hook_check;
