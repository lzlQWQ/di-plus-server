-- 款号管理测试数据 | 作者：lzl | MySQL 8
-- 在独立连接中一次性执行，执行期间暂停相关表的并发写入。
-- 客户端须开启遇错即停；如有错误，请在当前连接执行 ROLLBACK，勿继续提交。
USE di_plus;
SET NAMES utf8mb4;
START TRANSACTION;
SET @operator_id = 1;
SET @department_id = 1;
SET @created_at = CURRENT_TIMESTAMP;

-- 款号分类
SET @product_category_id = (SELECT COALESCE(MAX(id), 0) FROM product_category);
SET @product_category_id = @product_category_id + 1;
INSERT INTO product_category (id, parent_id, code, name, sort_order, department_id, create_by, create_time, update_by, update_time)
VALUES (@product_category_id, NULL, 'AD', '成人装', 10, @department_id, @operator_id, @created_at, @operator_id, @created_at);
SET @cat_AD = @product_category_id;
SET @product_category_id = @product_category_id + 1;
INSERT INTO product_category (id, parent_id, code, name, sort_order, department_id, create_by, create_time, update_by, update_time)
VALUES (@product_category_id, NULL, 'KD', '童装', 20, @department_id, @operator_id, @created_at, @operator_id, @created_at);
SET @cat_KD = @product_category_id;
SET @product_category_id = @product_category_id + 1;
INSERT INTO product_category (id, parent_id, code, name, sort_order, department_id, create_by, create_time, update_by, update_time)
VALUES (@product_category_id, @cat_AD, 'AD01', '成人卫衣', 10, @department_id, @operator_id, @created_at, @operator_id, @created_at);
SET @cat_AD01 = @product_category_id;
SET @product_category_id = @product_category_id + 1;
INSERT INTO product_category (id, parent_id, code, name, sort_order, department_id, create_by, create_time, update_by, update_time)
VALUES (@product_category_id, @cat_AD, 'AD02', '成人休闲裤', 20, @department_id, @operator_id, @created_at, @operator_id, @created_at);
SET @cat_AD02 = @product_category_id;
SET @product_category_id = @product_category_id + 1;
INSERT INTO product_category (id, parent_id, code, name, sort_order, department_id, create_by, create_time, update_by, update_time)
VALUES (@product_category_id, @cat_KD, 'KD01', '儿童卫衣', 10, @department_id, @operator_id, @created_at, @operator_id, @created_at);
SET @cat_KD01 = @product_category_id;

-- 款式风格
SET @product_style_id = (SELECT COALESCE(MAX(id), 0) FROM product_style);
SET @product_style_id = @product_style_id + 1;
INSERT INTO product_style (id, name, work_minutes, remark, department_id, create_by, create_time, update_by, update_time)
VALUES (@product_style_id, '落肩圆领卫衣', 28, '宽松版型，罗纹领口及袖口', @department_id, @operator_id, @created_at, @operator_id, @created_at);
SET @style_crew = @product_style_id;
SET @product_style_id = @product_style_id + 1;
INSERT INTO product_style (id, name, work_minutes, remark, department_id, create_by, create_time, update_by, update_time)
VALUES (@product_style_id, '松紧腰束脚裤', 32, '松紧腰头，双侧插袋', @department_id, @operator_id, @created_at, @operator_id, @created_at);
SET @style_pants = @product_style_id;
SET @product_style_id = @product_style_id + 1;
INSERT INTO product_style (id, name, work_minutes, remark, department_id, create_by, create_time, update_by, update_time)
VALUES (@product_style_id, '童款插肩卫衣', 24, '撞色插肩袖，圆领设计', @department_id, @operator_id, @created_at, @operator_id, @created_at);
SET @style_raglan = @product_style_id;

-- 品牌档案
SET @product_brand_id = (SELECT COALESCE(MAX(id), 0) FROM product_brand);
SET @product_brand_id = @product_brand_id + 1;
INSERT INTO product_brand (id, code, name, tianxin_code, gross_margin_rate, remark, department_id, create_by, create_time, update_by, update_time)
VALUES (@product_brand_id, 'YS', '云杉日常', 'YS01', 55, '成人休闲服饰品牌', @department_id, @operator_id, @created_at, @operator_id, @created_at);
SET @brand_YS = @product_brand_id;
SET @product_brand_id = @product_brand_id + 1;
INSERT INTO product_brand (id, code, name, tianxin_code, gross_margin_rate, remark, department_id, create_by, create_time, update_by, update_time)
VALUES (@product_brand_id, 'XZ', '小栀童装', 'XZ01', 50, '儿童日常服饰品牌', @department_id, @operator_id, @created_at, @operator_id, @created_at);
SET @brand_XZ = @product_brand_id;

-- 颜色分类
SET @product_color_category_id = (SELECT COALESCE(MAX(id), 0) FROM product_color_category);
SET @product_color_category_id = @product_color_category_id + 1;
INSERT INTO product_color_category (id, parent_id, code, name, thread_flag, sort_order, department_id, create_by, create_time, update_by, update_time)
VALUES (@product_color_category_id, NULL, 'NE', '中性色', 0, 10, @department_id, @operator_id, @created_at, @operator_id, @created_at);
SET @cc_NE = @product_color_category_id;
SET @product_color_category_id = @product_color_category_id + 1;
INSERT INTO product_color_category (id, parent_id, code, name, thread_flag, sort_order, department_id, create_by, create_time, update_by, update_time)
VALUES (@product_color_category_id, NULL, 'BL', '蓝色系', 0, 20, @department_id, @operator_id, @created_at, @operator_id, @created_at);
SET @cc_BL = @product_color_category_id;
SET @product_color_category_id = @product_color_category_id + 1;
INSERT INTO product_color_category (id, parent_id, code, name, thread_flag, sort_order, department_id, create_by, create_time, update_by, update_time)
VALUES (@product_color_category_id, NULL, 'GN', '绿色系', 0, 30, @department_id, @operator_id, @created_at, @operator_id, @created_at);
SET @cc_GN = @product_color_category_id;

-- 颜色档案：已审核、启用
SET @product_color_id = (SELECT COALESCE(MAX(id), 0) FROM product_color);
SET @product_color_id = @product_color_id + 1;
INSERT INTO product_color (id, category_id, code, name, customer_color_code, customer_color_name, common_flag, sort_order, approved_flag, approved_by, approved_time, department_id, create_by, create_time, update_by, update_time)
VALUES (@product_color_id, @cc_NE, 'NE01', '燕麦白', 'C001', '燕麦', 1, 10, 1, @operator_id, @created_at, @department_id, @operator_id, @created_at, @operator_id, @created_at);
SET @color_NE01 = @product_color_id;
SET @product_color_id = @product_color_id + 1;
INSERT INTO product_color (id, category_id, code, name, customer_color_code, customer_color_name, common_flag, sort_order, approved_flag, approved_by, approved_time, department_id, create_by, create_time, update_by, update_time)
VALUES (@product_color_id, @cc_NE, 'NE02', '炭灰', 'C002', '深炭灰', 1, 20, 1, @operator_id, @created_at, @department_id, @operator_id, @created_at, @operator_id, @created_at);
SET @color_NE02 = @product_color_id;
SET @product_color_id = @product_color_id + 1;
INSERT INTO product_color (id, category_id, code, name, customer_color_code, customer_color_name, common_flag, sort_order, approved_flag, approved_by, approved_time, department_id, create_by, create_time, update_by, update_time)
VALUES (@product_color_id, @cc_BL, 'BL01', '雾霾蓝', 'C003', '雾蓝', 1, 30, 1, @operator_id, @created_at, @department_id, @operator_id, @created_at, @operator_id, @created_at);
SET @color_BL01 = @product_color_id;
SET @product_color_id = @product_color_id + 1;
INSERT INTO product_color (id, category_id, code, name, customer_color_code, customer_color_name, common_flag, sort_order, approved_flag, approved_by, approved_time, department_id, create_by, create_time, update_by, update_time)
VALUES (@product_color_id, @cc_GN, 'GN01', '鼠尾草绿', 'C004', '浅草绿', 0, 40, 1, @operator_id, @created_at, @department_id, @operator_id, @created_at, @operator_id, @created_at);
SET @color_GN01 = @product_color_id;

-- 尺码组档案
SET @product_size_group_id = (SELECT COALESCE(MAX(id), 0) FROM product_size_group);
SET @product_size_group_id = @product_size_group_id + 1;
INSERT INTO product_size_group (id, code, name, sort_order, department_id, create_by, create_time, update_by, update_time)
VALUES (@product_size_group_id, 'ADULT', '成人通用码', 10, @department_id, @operator_id, @created_at, @operator_id, @created_at);
SET @sg_ADULT = @product_size_group_id;
SET @product_size_group_id = @product_size_group_id + 1;
INSERT INTO product_size_group (id, code, name, sort_order, department_id, create_by, create_time, update_by, update_time)
VALUES (@product_size_group_id, 'KIDS', '儿童身高码', 20, @department_id, @operator_id, @created_at, @operator_id, @created_at);
SET @sg_KIDS = @product_size_group_id;

-- 组内尺码
SET @product_size_id = (SELECT COALESCE(MAX(id), 0) FROM product_size);
SET @product_size_id = @product_size_id + 1;
INSERT INTO product_size (id, group_id, code, name, alias_name, sort_order, department_id, create_by, create_time, update_by, update_time)
VALUES (@product_size_id, @sg_ADULT, 'S', 'S', '小码', 10, @department_id, @operator_id, @created_at, @operator_id, @created_at);
SET @size_S = @product_size_id;
SET @product_size_id = @product_size_id + 1;
INSERT INTO product_size (id, group_id, code, name, alias_name, sort_order, department_id, create_by, create_time, update_by, update_time)
VALUES (@product_size_id, @sg_ADULT, 'M', 'M', '中码', 20, @department_id, @operator_id, @created_at, @operator_id, @created_at);
SET @size_M = @product_size_id;
SET @product_size_id = @product_size_id + 1;
INSERT INTO product_size (id, group_id, code, name, alias_name, sort_order, department_id, create_by, create_time, update_by, update_time)
VALUES (@product_size_id, @sg_ADULT, 'L', 'L', '大码', 30, @department_id, @operator_id, @created_at, @operator_id, @created_at);
SET @size_L = @product_size_id;
SET @product_size_id = @product_size_id + 1;
INSERT INTO product_size (id, group_id, code, name, alias_name, sort_order, department_id, create_by, create_time, update_by, update_time)
VALUES (@product_size_id, @sg_ADULT, 'XL', 'XL', '加大码', 40, @department_id, @operator_id, @created_at, @operator_id, @created_at);
SET @size_XL = @product_size_id;
SET @product_size_id = @product_size_id + 1;
INSERT INTO product_size (id, group_id, code, name, alias_name, sort_order, department_id, create_by, create_time, update_by, update_time)
VALUES (@product_size_id, @sg_KIDS, '110', '110', '110厘米', 10, @department_id, @operator_id, @created_at, @operator_id, @created_at);
SET @size_110 = @product_size_id;
SET @product_size_id = @product_size_id + 1;
INSERT INTO product_size (id, group_id, code, name, alias_name, sort_order, department_id, create_by, create_time, update_by, update_time)
VALUES (@product_size_id, @sg_KIDS, '120', '120', '120厘米', 20, @department_id, @operator_id, @created_at, @operator_id, @created_at);
SET @size_120 = @product_size_id;
SET @product_size_id = @product_size_id + 1;
INSERT INTO product_size (id, group_id, code, name, alias_name, sort_order, department_id, create_by, create_time, update_by, update_time)
VALUES (@product_size_id, @sg_KIDS, '130', '130', '130厘米', 30, @department_id, @operator_id, @created_at, @operator_id, @created_at);
SET @size_130 = @product_size_id;
SET @product_size_id = @product_size_id + 1;
INSERT INTO product_size (id, group_id, code, name, alias_name, sort_order, department_id, create_by, create_time, update_by, update_time)
VALUES (@product_size_id, @sg_KIDS, '140', '140', '140厘米', 40, @department_id, @operator_id, @created_at, @operator_id, @created_at);
SET @size_140 = @product_size_id;

-- 款号档案：普通款
SET @product_item_id = (SELECT COALESCE(MAX(id), 0) FROM product_item);
SET @product_item_id = @product_item_id + 1;
INSERT INTO product_item (id, code, name, set_flag, split_brand_flag, category_id, style_id, product_year, size_group_id, production_type, production_minutes, tag_price, out_price, cost_price, processing_price, development_price, bulk_price, version, department_id, create_by, create_time, update_by, update_time)
VALUES (@product_item_id, 'YS27001', '云杉毛圈圆领卫衣', 0, 0, @cat_AD01, @style_crew, 2027, @sg_ADULT, 1, 28, 299, 158, 68, 18, 72, 68, 1, @department_id, @operator_id, @created_at, @operator_id, @created_at);
SET @item_YS27001 = @product_item_id;
SET @product_item_id = @product_item_id + 1;
INSERT INTO product_item (id, code, name, set_flag, split_brand_flag, category_id, style_id, product_year, size_group_id, production_type, production_minutes, tag_price, out_price, cost_price, processing_price, development_price, bulk_price, version, department_id, create_by, create_time, update_by, update_time)
VALUES (@product_item_id, 'YS27002', '云杉毛圈束脚休闲裤', 0, 0, @cat_AD02, @style_pants, 2027, @sg_ADULT, 2, 32, 259, 138, 59, 22, 63, 59, 1, @department_id, @operator_id, @created_at, @operator_id, @created_at);
SET @item_YS27002 = @product_item_id;
SET @product_item_id = @product_item_id + 1;
INSERT INTO product_item (id, code, name, set_flag, split_brand_flag, category_id, style_id, product_year, size_group_id, production_type, production_minutes, tag_price, out_price, cost_price, processing_price, development_price, bulk_price, version, department_id, create_by, create_time, update_by, update_time)
VALUES (@product_item_id, 'XZ27001', '小栀拼袖儿童卫衣', 0, 1, @cat_KD01, @style_raglan, 2027, @sg_KIDS, 3, 24, 199, 108, 52, NULL, 55, 52, 1, @department_id, @operator_id, @created_at, @operator_id, @created_at);
SET @item_XZ27001 = @product_item_id;

-- 款号主品牌
SET @product_item_brand_id = (SELECT COALESCE(MAX(id), 0) FROM product_item_brand);
SET @product_item_brand_id = @product_item_brand_id + 1;
INSERT INTO product_item_brand (id, item_id, brand_id, primary_flag, create_by, create_time, update_by, update_time)
VALUES (@product_item_brand_id, @item_YS27001, @brand_YS, 1, @operator_id, @created_at, @operator_id, @created_at);
SET @product_item_brand_id = @product_item_brand_id + 1;
INSERT INTO product_item_brand (id, item_id, brand_id, primary_flag, create_by, create_time, update_by, update_time)
VALUES (@product_item_brand_id, @item_YS27002, @brand_YS, 1, @operator_id, @created_at, @operator_id, @created_at);
SET @product_item_brand_id = @product_item_brand_id + 1;
INSERT INTO product_item_brand (id, item_id, brand_id, primary_flag, create_by, create_time, update_by, update_time)
VALUES (@product_item_brand_id, @item_XZ27001, @brand_XZ, 1, @operator_id, @created_at, @operator_id, @created_at);
SET @ib_XZ27001 = @product_item_brand_id;

-- 款色
SET @product_item_color_id = (SELECT COALESCE(MAX(id), 0) FROM product_item_color);
SET @product_item_color_id = @product_item_color_id + 1;
INSERT INTO product_item_color (id, item_id, color_id, code, name, customer_color_code, customer_color_name, sort_order, create_by, create_time, update_by, update_time)
VALUES (@product_item_color_id, @item_YS27001, @color_NE01, 'NE01', '燕麦白', 'C001', '燕麦', 10, @operator_id, @created_at, @operator_id, @created_at);
SET @YS27001_NE01 = @product_item_color_id;
SET @product_item_color_id = @product_item_color_id + 1;
INSERT INTO product_item_color (id, item_id, color_id, code, name, customer_color_code, customer_color_name, sort_order, create_by, create_time, update_by, update_time)
VALUES (@product_item_color_id, @item_YS27001, @color_NE02, 'NE02', '炭灰', 'C002', '深炭灰', 20, @operator_id, @created_at, @operator_id, @created_at);
SET @YS27001_NE02 = @product_item_color_id;
SET @product_item_color_id = @product_item_color_id + 1;
INSERT INTO product_item_color (id, item_id, color_id, code, name, customer_color_code, customer_color_name, sort_order, create_by, create_time, update_by, update_time)
VALUES (@product_item_color_id, @item_YS27001, @color_BL01, 'BL01', '雾霾蓝', 'C003', '雾蓝', 30, @operator_id, @created_at, @operator_id, @created_at);
SET @YS27001_BL01 = @product_item_color_id;
SET @product_item_color_id = @product_item_color_id + 1;
INSERT INTO product_item_color (id, item_id, color_id, code, name, customer_color_code, customer_color_name, sort_order, create_by, create_time, update_by, update_time)
VALUES (@product_item_color_id, @item_YS27002, @color_NE02, 'NE02', '炭灰', 'C002', '深炭灰', 20, @operator_id, @created_at, @operator_id, @created_at);
SET @YS27002_NE02 = @product_item_color_id;
SET @product_item_color_id = @product_item_color_id + 1;
INSERT INTO product_item_color (id, item_id, color_id, code, name, customer_color_code, customer_color_name, sort_order, create_by, create_time, update_by, update_time)
VALUES (@product_item_color_id, @item_YS27002, @color_BL01, 'BL01', '雾霾蓝', 'C003', '雾蓝', 30, @operator_id, @created_at, @operator_id, @created_at);
SET @YS27002_BL01 = @product_item_color_id;
SET @product_item_color_id = @product_item_color_id + 1;
INSERT INTO product_item_color (id, item_id, color_id, code, name, customer_color_code, customer_color_name, sort_order, create_by, create_time, update_by, update_time)
VALUES (@product_item_color_id, @item_XZ27001, @color_NE01, 'NE01', '燕麦白', 'C001', '燕麦', 10, @operator_id, @created_at, @operator_id, @created_at);
SET @XZ27001_NE01 = @product_item_color_id;
SET @product_item_color_id = @product_item_color_id + 1;
INSERT INTO product_item_color (id, item_id, color_id, code, name, customer_color_code, customer_color_name, sort_order, create_by, create_time, update_by, update_time)
VALUES (@product_item_color_id, @item_XZ27001, @color_GN01, 'GN01', '鼠尾草绿', 'C004', '浅草绿', 40, @operator_id, @created_at, @operator_id, @created_at);
SET @XZ27001_GN01 = @product_item_color_id;

-- 款码
SET @product_item_size_id = (SELECT COALESCE(MAX(id), 0) FROM product_item_size);
SET @product_item_size_id = @product_item_size_id + 1;
INSERT INTO product_item_size (id, item_id, size_id, code, name, sort_order, create_by, create_time, update_by, update_time)
VALUES (@product_item_size_id, @item_YS27001, @size_S, 'S', 'S', 10, @operator_id, @created_at, @operator_id, @created_at);
SET @YS27001_S = @product_item_size_id;
SET @product_item_size_id = @product_item_size_id + 1;
INSERT INTO product_item_size (id, item_id, size_id, code, name, sort_order, create_by, create_time, update_by, update_time)
VALUES (@product_item_size_id, @item_YS27001, @size_M, 'M', 'M', 20, @operator_id, @created_at, @operator_id, @created_at);
SET @YS27001_M = @product_item_size_id;
SET @product_item_size_id = @product_item_size_id + 1;
INSERT INTO product_item_size (id, item_id, size_id, code, name, sort_order, create_by, create_time, update_by, update_time)
VALUES (@product_item_size_id, @item_YS27001, @size_L, 'L', 'L', 30, @operator_id, @created_at, @operator_id, @created_at);
SET @YS27001_L = @product_item_size_id;
SET @product_item_size_id = @product_item_size_id + 1;
INSERT INTO product_item_size (id, item_id, size_id, code, name, sort_order, create_by, create_time, update_by, update_time)
VALUES (@product_item_size_id, @item_YS27001, @size_XL, 'XL', 'XL', 40, @operator_id, @created_at, @operator_id, @created_at);
SET @YS27001_XL = @product_item_size_id;
SET @product_item_size_id = @product_item_size_id + 1;
INSERT INTO product_item_size (id, item_id, size_id, code, name, sort_order, create_by, create_time, update_by, update_time)
VALUES (@product_item_size_id, @item_YS27002, @size_M, 'M', 'M', 20, @operator_id, @created_at, @operator_id, @created_at);
SET @YS27002_M = @product_item_size_id;
SET @product_item_size_id = @product_item_size_id + 1;
INSERT INTO product_item_size (id, item_id, size_id, code, name, sort_order, create_by, create_time, update_by, update_time)
VALUES (@product_item_size_id, @item_YS27002, @size_L, 'L', 'L', 30, @operator_id, @created_at, @operator_id, @created_at);
SET @YS27002_L = @product_item_size_id;
SET @product_item_size_id = @product_item_size_id + 1;
INSERT INTO product_item_size (id, item_id, size_id, code, name, sort_order, create_by, create_time, update_by, update_time)
VALUES (@product_item_size_id, @item_XZ27001, @size_110, '110', '110', 10, @operator_id, @created_at, @operator_id, @created_at);
SET @XZ27001_110 = @product_item_size_id;
SET @product_item_size_id = @product_item_size_id + 1;
INSERT INTO product_item_size (id, item_id, size_id, code, name, sort_order, create_by, create_time, update_by, update_time)
VALUES (@product_item_size_id, @item_XZ27001, @size_120, '120', '120', 20, @operator_id, @created_at, @operator_id, @created_at);
SET @XZ27001_120 = @product_item_size_id;
SET @product_item_size_id = @product_item_size_id + 1;
INSERT INTO product_item_size (id, item_id, size_id, code, name, sort_order, create_by, create_time, update_by, update_time)
VALUES (@product_item_size_id, @item_XZ27001, @size_130, '130', '130', 30, @operator_id, @created_at, @operator_id, @created_at);
SET @XZ27001_130 = @product_item_size_id;
SET @product_item_size_id = @product_item_size_id + 1;
INSERT INTO product_item_size (id, item_id, size_id, code, name, sort_order, create_by, create_time, update_by, update_time)
VALUES (@product_item_size_id, @item_XZ27001, @size_140, '140', '140', 40, @operator_id, @created_at, @operator_id, @created_at);
SET @XZ27001_140 = @product_item_size_id;

-- 货品规格：停用、未审价
SET @product_sku_id = (SELECT COALESCE(MAX(id), 0) FROM product_sku);

-- YS27001：3 色 × 4 码
SET @product_sku_id = @product_sku_id + 1;
INSERT INTO product_sku (id, item_id, item_color_id, item_size_id, item_brand_id, barcode, tag_price, out_price, cost_price, disabled_flag, price_approved_flag, create_by, create_time, update_by, update_time)
VALUES (@product_sku_id, @item_YS27001, @YS27001_NE01, @YS27001_S, NULL, 'YS27001-NE01-S', 299, 158, 68, 1, 0, @operator_id, @created_at, @operator_id, @created_at);
SET @product_sku_id = @product_sku_id + 1;
INSERT INTO product_sku (id, item_id, item_color_id, item_size_id, item_brand_id, barcode, tag_price, out_price, cost_price, disabled_flag, price_approved_flag, create_by, create_time, update_by, update_time)
VALUES (@product_sku_id, @item_YS27001, @YS27001_NE01, @YS27001_M, NULL, 'YS27001-NE01-M', 299, 158, 68, 1, 0, @operator_id, @created_at, @operator_id, @created_at);
SET @product_sku_id = @product_sku_id + 1;
INSERT INTO product_sku (id, item_id, item_color_id, item_size_id, item_brand_id, barcode, tag_price, out_price, cost_price, disabled_flag, price_approved_flag, create_by, create_time, update_by, update_time)
VALUES (@product_sku_id, @item_YS27001, @YS27001_NE01, @YS27001_L, NULL, 'YS27001-NE01-L', 299, 158, 68, 1, 0, @operator_id, @created_at, @operator_id, @created_at);
SET @product_sku_id = @product_sku_id + 1;
INSERT INTO product_sku (id, item_id, item_color_id, item_size_id, item_brand_id, barcode, tag_price, out_price, cost_price, disabled_flag, price_approved_flag, create_by, create_time, update_by, update_time)
VALUES (@product_sku_id, @item_YS27001, @YS27001_NE01, @YS27001_XL, NULL, 'YS27001-NE01-XL', 299, 158, 68, 1, 0, @operator_id, @created_at, @operator_id, @created_at);
SET @product_sku_id = @product_sku_id + 1;
INSERT INTO product_sku (id, item_id, item_color_id, item_size_id, item_brand_id, barcode, tag_price, out_price, cost_price, disabled_flag, price_approved_flag, create_by, create_time, update_by, update_time)
VALUES (@product_sku_id, @item_YS27001, @YS27001_NE02, @YS27001_S, NULL, 'YS27001-NE02-S', 299, 158, 68, 1, 0, @operator_id, @created_at, @operator_id, @created_at);
SET @product_sku_id = @product_sku_id + 1;
INSERT INTO product_sku (id, item_id, item_color_id, item_size_id, item_brand_id, barcode, tag_price, out_price, cost_price, disabled_flag, price_approved_flag, create_by, create_time, update_by, update_time)
VALUES (@product_sku_id, @item_YS27001, @YS27001_NE02, @YS27001_M, NULL, 'YS27001-NE02-M', 299, 158, 68, 1, 0, @operator_id, @created_at, @operator_id, @created_at);
SET @product_sku_id = @product_sku_id + 1;
INSERT INTO product_sku (id, item_id, item_color_id, item_size_id, item_brand_id, barcode, tag_price, out_price, cost_price, disabled_flag, price_approved_flag, create_by, create_time, update_by, update_time)
VALUES (@product_sku_id, @item_YS27001, @YS27001_NE02, @YS27001_L, NULL, 'YS27001-NE02-L', 299, 158, 68, 1, 0, @operator_id, @created_at, @operator_id, @created_at);
SET @product_sku_id = @product_sku_id + 1;
INSERT INTO product_sku (id, item_id, item_color_id, item_size_id, item_brand_id, barcode, tag_price, out_price, cost_price, disabled_flag, price_approved_flag, create_by, create_time, update_by, update_time)
VALUES (@product_sku_id, @item_YS27001, @YS27001_NE02, @YS27001_XL, NULL, 'YS27001-NE02-XL', 299, 158, 68, 1, 0, @operator_id, @created_at, @operator_id, @created_at);
SET @product_sku_id = @product_sku_id + 1;
INSERT INTO product_sku (id, item_id, item_color_id, item_size_id, item_brand_id, barcode, tag_price, out_price, cost_price, disabled_flag, price_approved_flag, create_by, create_time, update_by, update_time)
VALUES (@product_sku_id, @item_YS27001, @YS27001_BL01, @YS27001_S, NULL, 'YS27001-BL01-S', 299, 158, 68, 1, 0, @operator_id, @created_at, @operator_id, @created_at);
SET @product_sku_id = @product_sku_id + 1;
INSERT INTO product_sku (id, item_id, item_color_id, item_size_id, item_brand_id, barcode, tag_price, out_price, cost_price, disabled_flag, price_approved_flag, create_by, create_time, update_by, update_time)
VALUES (@product_sku_id, @item_YS27001, @YS27001_BL01, @YS27001_M, NULL, 'YS27001-BL01-M', 299, 158, 68, 1, 0, @operator_id, @created_at, @operator_id, @created_at);
SET @product_sku_id = @product_sku_id + 1;
INSERT INTO product_sku (id, item_id, item_color_id, item_size_id, item_brand_id, barcode, tag_price, out_price, cost_price, disabled_flag, price_approved_flag, create_by, create_time, update_by, update_time)
VALUES (@product_sku_id, @item_YS27001, @YS27001_BL01, @YS27001_L, NULL, 'YS27001-BL01-L', 299, 158, 68, 1, 0, @operator_id, @created_at, @operator_id, @created_at);
SET @product_sku_id = @product_sku_id + 1;
INSERT INTO product_sku (id, item_id, item_color_id, item_size_id, item_brand_id, barcode, tag_price, out_price, cost_price, disabled_flag, price_approved_flag, create_by, create_time, update_by, update_time)
VALUES (@product_sku_id, @item_YS27001, @YS27001_BL01, @YS27001_XL, NULL, 'YS27001-BL01-XL', 299, 158, 68, 1, 0, @operator_id, @created_at, @operator_id, @created_at);

-- YS27002：2 色 × 2 码
SET @product_sku_id = @product_sku_id + 1;
INSERT INTO product_sku (id, item_id, item_color_id, item_size_id, item_brand_id, barcode, tag_price, out_price, cost_price, disabled_flag, price_approved_flag, create_by, create_time, update_by, update_time)
VALUES (@product_sku_id, @item_YS27002, @YS27002_NE02, @YS27002_M, NULL, 'YS27002-NE02-M', 259, 138, 59, 1, 0, @operator_id, @created_at, @operator_id, @created_at);
SET @product_sku_id = @product_sku_id + 1;
INSERT INTO product_sku (id, item_id, item_color_id, item_size_id, item_brand_id, barcode, tag_price, out_price, cost_price, disabled_flag, price_approved_flag, create_by, create_time, update_by, update_time)
VALUES (@product_sku_id, @item_YS27002, @YS27002_NE02, @YS27002_L, NULL, 'YS27002-NE02-L', 259, 138, 59, 1, 0, @operator_id, @created_at, @operator_id, @created_at);
SET @product_sku_id = @product_sku_id + 1;
INSERT INTO product_sku (id, item_id, item_color_id, item_size_id, item_brand_id, barcode, tag_price, out_price, cost_price, disabled_flag, price_approved_flag, create_by, create_time, update_by, update_time)
VALUES (@product_sku_id, @item_YS27002, @YS27002_BL01, @YS27002_M, NULL, 'YS27002-BL01-M', 259, 138, 59, 1, 0, @operator_id, @created_at, @operator_id, @created_at);
SET @product_sku_id = @product_sku_id + 1;
INSERT INTO product_sku (id, item_id, item_color_id, item_size_id, item_brand_id, barcode, tag_price, out_price, cost_price, disabled_flag, price_approved_flag, create_by, create_time, update_by, update_time)
VALUES (@product_sku_id, @item_YS27002, @YS27002_BL01, @YS27002_L, NULL, 'YS27002-BL01-L', 259, 138, 59, 1, 0, @operator_id, @created_at, @operator_id, @created_at);

-- XZ27001：2 色 × 4 码
SET @product_sku_id = @product_sku_id + 1;
INSERT INTO product_sku (id, item_id, item_color_id, item_size_id, item_brand_id, barcode, tag_price, out_price, cost_price, disabled_flag, price_approved_flag, create_by, create_time, update_by, update_time)
VALUES (@product_sku_id, @item_XZ27001, @XZ27001_NE01, @XZ27001_110, @ib_XZ27001, 'XZ27001-NE01-110-XZ', 199, 108, 52, 1, 0, @operator_id, @created_at, @operator_id, @created_at);
SET @product_sku_id = @product_sku_id + 1;
INSERT INTO product_sku (id, item_id, item_color_id, item_size_id, item_brand_id, barcode, tag_price, out_price, cost_price, disabled_flag, price_approved_flag, create_by, create_time, update_by, update_time)
VALUES (@product_sku_id, @item_XZ27001, @XZ27001_NE01, @XZ27001_120, @ib_XZ27001, 'XZ27001-NE01-120-XZ', 199, 108, 52, 1, 0, @operator_id, @created_at, @operator_id, @created_at);
SET @product_sku_id = @product_sku_id + 1;
INSERT INTO product_sku (id, item_id, item_color_id, item_size_id, item_brand_id, barcode, tag_price, out_price, cost_price, disabled_flag, price_approved_flag, create_by, create_time, update_by, update_time)
VALUES (@product_sku_id, @item_XZ27001, @XZ27001_NE01, @XZ27001_130, @ib_XZ27001, 'XZ27001-NE01-130-XZ', 199, 108, 52, 1, 0, @operator_id, @created_at, @operator_id, @created_at);
SET @product_sku_id = @product_sku_id + 1;
INSERT INTO product_sku (id, item_id, item_color_id, item_size_id, item_brand_id, barcode, tag_price, out_price, cost_price, disabled_flag, price_approved_flag, create_by, create_time, update_by, update_time)
VALUES (@product_sku_id, @item_XZ27001, @XZ27001_NE01, @XZ27001_140, @ib_XZ27001, 'XZ27001-NE01-140-XZ', 199, 108, 52, 1, 0, @operator_id, @created_at, @operator_id, @created_at);
SET @product_sku_id = @product_sku_id + 1;
INSERT INTO product_sku (id, item_id, item_color_id, item_size_id, item_brand_id, barcode, tag_price, out_price, cost_price, disabled_flag, price_approved_flag, create_by, create_time, update_by, update_time)
VALUES (@product_sku_id, @item_XZ27001, @XZ27001_GN01, @XZ27001_110, @ib_XZ27001, 'XZ27001-GN01-110-XZ', 199, 108, 52, 1, 0, @operator_id, @created_at, @operator_id, @created_at);
SET @product_sku_id = @product_sku_id + 1;
INSERT INTO product_sku (id, item_id, item_color_id, item_size_id, item_brand_id, barcode, tag_price, out_price, cost_price, disabled_flag, price_approved_flag, create_by, create_time, update_by, update_time)
VALUES (@product_sku_id, @item_XZ27001, @XZ27001_GN01, @XZ27001_120, @ib_XZ27001, 'XZ27001-GN01-120-XZ', 199, 108, 52, 1, 0, @operator_id, @created_at, @operator_id, @created_at);
SET @product_sku_id = @product_sku_id + 1;
INSERT INTO product_sku (id, item_id, item_color_id, item_size_id, item_brand_id, barcode, tag_price, out_price, cost_price, disabled_flag, price_approved_flag, create_by, create_time, update_by, update_time)
VALUES (@product_sku_id, @item_XZ27001, @XZ27001_GN01, @XZ27001_130, @ib_XZ27001, 'XZ27001-GN01-130-XZ', 199, 108, 52, 1, 0, @operator_id, @created_at, @operator_id, @created_at);
SET @product_sku_id = @product_sku_id + 1;
INSERT INTO product_sku (id, item_id, item_color_id, item_size_id, item_brand_id, barcode, tag_price, out_price, cost_price, disabled_flag, price_approved_flag, create_by, create_time, update_by, update_time)
VALUES (@product_sku_id, @item_XZ27001, @XZ27001_GN01, @XZ27001_140, @ib_XZ27001, 'XZ27001-GN01-140-XZ', 199, 108, 52, 1, 0, @operator_id, @created_at, @operator_id, @created_at);

COMMIT;

-- 预期：XZ27001 为 8 条，YS27001 为 12 条，YS27002 为 4 条，全部停用、未审价。
SELECT i.code AS 款号, COUNT(s.id) AS 规格数, SUM(s.disabled_flag = 1 AND s.price_approved_flag = 0) AS 停用未审价数
FROM product_item i
LEFT JOIN product_sku s ON s.item_id = i.id AND s.deleted = 0
WHERE i.id IN (@item_YS27001, @item_YS27002, @item_XZ27001) AND i.deleted = 0
GROUP BY i.id, i.code ORDER BY i.code;
