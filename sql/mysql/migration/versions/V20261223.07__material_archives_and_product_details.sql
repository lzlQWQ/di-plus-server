-- 20261223.07 面辅料分档，既有记录按物料分类归属，不向普通账号新增授权
ALTER TABLE material_item ADD COLUMN accessory_flag tinyint unsigned NOT NULL DEFAULT 0 COMMENT '是否属于辅料档案',
  ADD KEY idx_archive (accessory_flag,deleted,department_id,create_by);
UPDATE material_item m JOIN material_category c ON c.id=m.category_id JOIN dict_data d ON d.id=c.kind_id
SET m.accessory_flag=(d.data_value NOT IN ('面料','纱线')) WHERE m.id>0;

ALTER TABLE product_item_material
  ADD COLUMN spec_name varchar(100) DEFAULT NULL COMMENT '选用规格',
  ADD COLUMN color_number varchar(160) DEFAULT NULL COMMENT '选用物料颜色色号',
  ADD COLUMN style_color varchar(80) DEFAULT NULL COMMENT '适用款色编码',
  ADD COLUMN style_size varchar(80) DEFAULT NULL COMMENT '适用款码编码',
  ADD COLUMN loss_rate decimal(12,8) DEFAULT NULL COMMENT '损耗百分比';
UPDATE product_item_material u JOIN material_item m ON m.id=u.material_id
SET u.snapshot=JSON_SET(u.snapshot,'$.accessory',IF(m.accessory_flag=1,CAST('true' AS JSON),CAST('false' AS JSON))),
    u.primary_flag=IF(m.accessory_flag=1,0,u.primary_flag) WHERE u.id>0;

CREATE TABLE `product_item_tech` (
  `id` bigint(20) unsigned NOT NULL COMMENT '所属款号主键',
  `measurements` json DEFAULT NULL COMMENT '尺寸表',
  `crafts` json DEFAULT NULL COMMENT '工艺说明',
  `operations` json DEFAULT NULL COMMENT '二次工艺',
  `attachments` json DEFAULT NULL COMMENT '资料文件管理编号',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='产品领域·款号技术资料，版本和审计由主档管理';

SET @old_page=(SELECT id FROM menu WHERE menu_no='MATERIAL_ITEM' AND deleted=0);
UPDATE menu SET menu_name='面料档案' WHERE id=@old_page;
SET @menu_id=(SELECT MAX(id) FROM menu);
SET @new_page=@menu_id+1;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,path,component,perms_type,icon,create_by,create_time)
SELECT @new_page,'MATERIAL_ACCESSORY','辅料档案',2,parent_id,sort+1,'/business/material/accessory/list','/business/material/accessory/list.vue',1,icon,1,CURRENT_TIMESTAMP
FROM menu WHERE id=@old_page;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,perms_type,api_perms,web_perms,context_menu_id,create_by,create_time)
SELECT @new_page+ROW_NUMBER() OVER(ORDER BY id),'',menu_name,3,@new_page,sort,perms_type,
 REPLACE(api_perms,'material:item:','material:accessory:'),REPLACE(web_perms,'material:item:','material:accessory:'),@new_page,1,CURRENT_TIMESTAMP
FROM menu WHERE parent_id=@old_page AND menu_type=3 AND api_perms LIKE 'material:item:%' AND deleted=0;
SET @biz_page=(SELECT id FROM menu WHERE menu_no='PRODUCT_ITEM' AND deleted=0);
SET @menu_id=(SELECT MAX(id) FROM menu);
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,perms_type,api_perms,web_perms,context_menu_id,create_by,create_time)
VALUES (@menu_id+1,'','批量移动分类',3,@biz_page,91,1,'product:item:move','product:item:move',@biz_page,1,CURRENT_TIMESTAMP);
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,perms_type,api_perms,web_perms,context_menu_id,create_by,create_time)
VALUES (@menu_id+2,'','导出',3,@biz_page,92,1,'product:item:export','product:item:export',@biz_page,1,CURRENT_TIMESTAMP);
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,perms_type,api_perms,web_perms,context_menu_id,create_by,create_time)
VALUES (@menu_id+3,'','批量导入图片',3,@biz_page,93,1,'product:item:pictures','product:item:pictures',@biz_page,1,CURRENT_TIMESTAMP);
