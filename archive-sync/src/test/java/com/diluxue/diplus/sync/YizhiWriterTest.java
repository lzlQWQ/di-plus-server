package com.diluxue.diplus.sync;

import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 模拟 JDBC 的提交、唯一键竞争和中断，不访问联调库。
 * @author lzl
 * @since 2026/12/29
 */
class YizhiWriterTest {
    private final Connection target = mock(Connection.class), source = mock(Connection.class);
    private final PreparedStatement receipt = mock(PreparedStatement.class);
    private final YizhiWriter writer = new YizhiWriter(new ArchiveCatalog(), source);

    YizhiWriterTest() throws Exception {
        when(target.prepareStatement(startsWith("INSERT INTO archive_sync_receipt"))).thenReturn(receipt);
        when(receipt.executeUpdate()).thenReturn(1);
        query(target, "SELECT id FROM sm_user", "7");
        empty("SELECT 1 FROM ba_customer WHERE tenant_id=171 AND ");
        empty("SELECT customer_id,operable FROM sm_user_customer");
        empty("SELECT v.data_id,v.operable FROM sm_role_user");
    }

    /** 并发事件由唯一回执串行化，冲突后必须查到已提交的同一事件。 */
    @Test
    void duplicateRequiresConfirmedReceipt() throws Exception {
        when(receipt.executeUpdate()).thenThrow(new SQLException("冲突", "23000", 1062));
        PreparedStatement probe = query(target, "SELECT 1 FROM archive_sync_receipt", "1");
        writer.write(target, "evt", List.of(customer()), "7");
        verify(probe).setString(1, "evt");
        verify(target).rollback();
        verify(target, never()).commit();
        verify(target, never()).prepareStatement(contains("nextval"));
        when(probe.executeQuery()).thenReturn(mock(ResultSet.class));
        assertThrows(IllegalStateException.class, () -> writer.write(target, "evt", List.of(customer()), "7"));
    }

    /** 同一事务内客户用共享序列、地址用自增键；首尾空格和前导零必须保留。 */
    @Test
    void writesBothLinksAndKeepsOriginalCode() throws Exception {
        query(target, "SELECT nextval", "101");
        PreparedStatement main = insertion("ba_customer ");
        PreparedStatement detail = insertion("ba_customer_address ");
        ResultSet generated = row("205");
        when(detail.getGeneratedKeys()).thenReturn(generated);
        PreparedStatement link = mock(PreparedStatement.class);
        when(target.prepareStatement(startsWith("INSERT INTO archive_sync_link"))).thenReturn(link);
        when(link.executeUpdate()).thenReturn(1);
        query(target, "SELECT local_key", "101");
        query(target, "SELECT id FROM ba_customer", "101");
        // 以查询列名回读两张表，避免依赖参数或集合的遍历顺序。
        Map<String, String> stored = Map.of("code", " 001 ", "name", "示例", "state", "1", "check_state", "0",
                "finance_state", "0", "customer_id", "101", "delivery_address", "地址", "is_default", "1");
        readBack(stored);
        ArchiveRow address = new ArchiveRow("customer_address", "INSERT", Map.of(),
                Map.of("id", "12", "customer_id", "11", "preferred", "1", "address", "地址", "deleted", "0"));
        writer.write(target, "evt", List.of(customer(), address), "7");
        verify(main).setString(anyInt(), eq(" 001 "));
        verify(detail).setString(anyInt(), eq("101"));
        verify(link).setString(3, "101");
        verify(link).setString(3, "205");
        verify(target).commit();
        verify(target, never()).rollback();
    }

    /** 衣智编码列允许空值，但来源缺列不能新建残缺档案。 */
    @Test
    void incompleteSnapshotCannotCreateCustomer() throws Exception {
        ArchiveRow row = customer();
        row.after().remove("code");
        assertThrows(IllegalStateException.class, () -> writer.write(target, "snapshot:1", List.of(row), "7"));
        verify(target, never()).prepareStatement(contains("nextval"));
        verify(target).rollback();
    }

    /** 审核人缺失时不能用作业账号代替。 */
    @Test
    void incompleteApprovalRollsBackReceipt() throws Exception {
        ArchiveRow customer = customer();
        customer.after().put("check_state", "1");
        assertThrows(IllegalStateException.class, () -> writer.write(target, "evt", List.of(customer), "7"));
        verify(receipt).executeUpdate();
        verify(target).rollback();
        verify(target, never()).commit();
    }

    /** 写档后登记失败也必须撤销已写数据和回执。 */
    @Test
    void interruptedLinkRollsBackBusinessAndReceipt() throws Exception {
        query(target, "SELECT nextval", "101");
        PreparedStatement main = insertion("ba_customer ");
        when(target.prepareStatement(startsWith("INSERT INTO archive_sync_link"))).thenThrow(new SQLException("中断"));
        assertThrows(SQLException.class, () -> writer.write(target, "evt", List.of(customer()), "7"));
        verify(main).executeUpdate();
        verify(target).rollback();
        verify(target, never()).commit();
    }

    /** 已审核、超精度、夹带条码变更均不得更新对应行。 */
    @Test
    void refusesUnrepresentableOrMixedPriceChanges() throws Exception {
        query(target, "SELECT local_key", "81");
        query(source, "SELECT source_key", "82");
        query(target, "SELECT id FROM ba_item", "82");
        for (String extra : List.of("price_approved_flag", "barcode", "tag_price")) {
            Map<String, Object> before = sku();
            if (extra.equals("price_approved_flag")) {
                before.put(extra, "1");
            }
            Map<String, Object> after = new LinkedHashMap<>(before);
            after.put("tag_price", extra.equals("tag_price") ? "80.00001" : "90");
            if (extra.equals("barcode")) {
                after.put(extra, "B");
            }
            ArchiveRow update = new ArchiveRow("product_sku", "UPDATE", before, after);
            assertThrows(IllegalStateException.class, () -> writer.write(target, "evt", List.of(update), "7"));
        }
        verify(target, times(3)).rollback();
        verify(target, never()).prepareStatement(startsWith("UPDATE ba_sku"));
    }

    /** 规格主键和所属款号分别换号，已审核的目标行不能被来源的未审状态覆盖。 */
    @Test
    void changesPriceOnlyAfterLockingMappedItemAndSku() throws Exception {
        PreparedStatement skuLink = query(target, "SELECT local_key", "81");
        PreparedStatement itemLink = query(source, "SELECT source_key", "82");
        PreparedStatement item = query(target, "SELECT id FROM ba_item", "82");
        PreparedStatement before = mock(PreparedStatement.class), after = mock(PreparedStatement.class);
        when(target.prepareStatement(startsWith("SELECT `price_state`"))).thenReturn(before);
        when(target.prepareStatement(startsWith("SELECT `tag_price`"))).thenReturn(after);
        ResultSet valid = row("0", "82", "0", "80"), approved = row("1", "82", "0", "80");
        ResultSetMetaData columns = mock(ResultSetMetaData.class);
        when(columns.getColumnType(1)).thenReturn(java.sql.Types.INTEGER);
        when(approved.getMetaData()).thenReturn(columns);
        when(before.executeQuery()).thenReturn(valid, approved);
        when(after.executeQuery()).thenAnswer(call -> row("90.0001"));
        PreparedStatement update = mock(PreparedStatement.class);
        when(target.prepareStatement(startsWith("UPDATE ba_sku SET tag_price=?"))).thenReturn(update);
        when(update.executeUpdate()).thenReturn(1);
        Map<String, Object> next = sku();
        next.put("tag_price", "90.0001");
        ArchiveRow change = new ArchiveRow("product_sku", "UPDATE", sku(), next);
        writer.write(target, "price1", List.of(change), "7");
        verify(skuLink).setString(1, "product_sku");
        verify(itemLink).setString(1, "product_item");
        verify(item).setString(1, "82");
        verify(update).setString(1, "90.0001");
        verify(update).setString(3, "81");
        verify(update).setString(4, "82");
        verify(target).commit();
        assertThrows(IllegalStateException.class, () -> writer.write(target, "price2", List.of(change), "7"));
        verify(target).rollback();
        verify(update, times(1)).executeUpdate();
    }

    /** 单独删除地址只允许删除同一租户、同一客户、同一条地址，原来源登记保留。 */
    @Test
    void logicalAddressRemovalChecksOwnership() throws Exception {
        PreparedStatement links = query(target, "SELECT local_key", "101");
        when(links.executeQuery()).thenAnswer(call -> row("101")).thenAnswer(call -> row("205"));
        query(target, "SELECT id FROM ba_customer", "101");
        PreparedStatement lock = mock(PreparedStatement.class);
        when(target.prepareStatement(startsWith("SELECT `customer_id`"))).thenReturn(lock);
        when(lock.executeQuery()).thenAnswer(call -> row("101"));
        PreparedStatement delete = mock(PreparedStatement.class);
        when(target.prepareStatement("DELETE FROM ba_customer_address WHERE tenant_id=171 AND id=? AND customer_id=?")).thenReturn(delete);
        when(delete.executeUpdate()).thenReturn(1);
        Map<String, Object> before = Map.of("id", "12", "customer_id", "11", "deleted", "0");
        Map<String, Object> after = new LinkedHashMap<>(before);
        after.put("deleted", "1");
        writer.write(target, "delete", List.of(new ArchiveRow("customer_address", "UPDATE", before, after)), "7");
        verify(delete).setString(1, "205");
        verify(delete).setString(2, "101");
        verify(target, never()).prepareStatement(startsWith("DELETE FROM archive_sync_link"));
        verify(target).commit();
    }

    /** 旧系统会将去首尾空格及制表符后的客户编码判重，但不能把整理后的编码写回。 */
    @Test
    void normalizedCodeAndNameConflictsStopBeforeAllocation() throws Exception {
        for (String predicate : List.of("name=?", "REPLACE(TRIM(code)")) {
            query(target, "SELECT 1 FROM ba_customer WHERE tenant_id=171 AND " + predicate, "1");
            assertThrows(IllegalStateException.class, () -> writer.write(target, "event", List.of(customer()), "7"));
        }
        verify(target, never()).prepareStatement(contains("nextval"));
        verify(target, times(2)).rollback();
    }

    /** 业务审核后不能直接改姓名，审核人也不能在状态不变时被替换。 */
    @Test
    void reviewedEditsCannotBypassApprovalTransitions() throws Exception {
        Map<String, Object> before = customer().after();
        before.put("check_state", "1");
        before.put("check_by", "21");
        before.put("check_time", "2026-12-29 10:20:30");
        for (String field : List.of("name", "check_by")) {
            Map<String, Object> after = new LinkedHashMap<>(before);
            after.put(field, "23");
            ArchiveRow update = new ArchiveRow("customer_archive", "UPDATE", before, after);
            assertThrows(IllegalStateException.class, () -> writer.write(target, "review", List.of(update), "7"));
        }
        verify(target, never()).prepareStatement(startsWith("UPDATE ba_customer "));
        verify(target, times(2)).rollback();
    }

    /** 工厂生成记录和所有已被引用的客户均不能删除，衣智专有资料同样受到保护。 */
    @Test
    void deletionLocksAllReferencesAndRefusesUnownedDetails() throws Exception {
        ArchiveRow created = customer();
        Map<String, Object> after = new LinkedHashMap<>(created.after());
        after.put("deleted", "1");
        ArchiveRow deletion = new ArchiveRow("customer_archive", "UPDATE", created.after(), after);
        query(target, "SELECT local_key", "101");
        PreparedStatement factory = query(target, "SELECT IFNULL(is_factory_gen_customer", "1");
        assertThrows(IllegalStateException.class, () -> writer.write(target, "factory", List.of(deletion), "7"));
        when(factory.executeQuery()).thenAnswer(call -> row("0"));
        readBack(Map.of("state", "1", "check_state", "0", "finance_state", "0"));
        for (String table : List.of("aps_order", "aps_mps", "ims_order", "ims_out", "ba_warehouse",
                "ims_advance_receive", "ba_pdf_color_compare", "ba_pdf_size_compare",
                "ba_customer_link", "ba_customer_delivery_address")) {
            String sql = "SELECT 1 FROM " + table + " WHERE tenant_id=171 AND customer_id=? LIMIT 1 FOR UPDATE";
            PreparedStatement used = query(target, sql, "1");
            IllegalStateException error = assertThrows(IllegalStateException.class,
                    () -> writer.write(target, "delete", List.of(deletion), "7"));
            assertTrue(error.getMessage().contains(table));
            verify(used).setString(1, "101");
            empty(sql);
        }
        empty("SELECT id FROM ba_customer_address WHERE tenant_id=171 AND customer_id=? FOR UPDATE");
        empty("SELECT id FROM ba_customer_ml_set");
        query(target, "SELECT id FROM ba_customer_picture", "77");
        empty("SELECT source_key FROM archive_sync_link");
        assertThrows(IllegalStateException.class, () -> writer.write(target, "delete", List.of(deletion), "7"));
        verify(target, never()).prepareStatement(startsWith("DELETE FROM"));
        verify(target, never()).commit();
    }

    /** 先设新默认再取消旧默认可以提交，最终仍有两个默认则撤销整笔。 */
    @Test
    void validatesDefaultAddressAfterAllChanges() throws Exception {
        PreparedStatement links = query(target, "SELECT local_key", "101");
        when(links.executeQuery()).thenAnswer(call -> row("101")).thenAnswer(call -> row("205"))
                .thenAnswer(call -> row("101")).thenAnswer(call -> row("206"))
                .thenAnswer(call -> row("101")).thenAnswer(call -> row("205"));
        query(target, "SELECT id FROM ba_customer WHERE", "101");
        PreparedStatement defaults = query(target, "SELECT id FROM ba_customer_address", "205");
        PreparedStatement read = mock(PreparedStatement.class), update = mock(PreparedStatement.class);
        when(target.prepareStatement(startsWith("SELECT `is_default`,`customer_id`"))).thenReturn(read);
        when(read.executeQuery()).thenAnswer(call -> row("0", "101")).thenAnswer(call -> row("1", "101"))
                .thenAnswer(call -> row("1", "101")).thenAnswer(call -> row("0", "101"))
                .thenAnswer(call -> row("0", "101")).thenAnswer(call -> row("1", "101"));
        when(target.prepareStatement(startsWith("UPDATE ba_customer_address SET"))).thenReturn(update);
        when(update.executeUpdate()).thenReturn(1);
        ArchiveRow set = address("12", "0", "1");
        writer.write(target, "defaults", List.of(set, address("13", "1", "0")), "7");
        verify(defaults, times(1)).executeQuery();
        verify(target).commit();
        ResultSet duplicate = mock(ResultSet.class);
        when(duplicate.next()).thenReturn(true, true);
        when(defaults.executeQuery()).thenReturn(duplicate);
        assertThrows(IllegalStateException.class, () -> writer.write(target, "defaults2", List.of(set), "7"));
        verify(target).rollback();
    }

    private static ArchiveRow address(String id, String oldFlag, String newFlag) {
        Map<String, Object> previous = Map.of("id", id, "customer_id", "11", "preferred", oldFlag, "deleted", "0");
        Map<String, Object> updated = new LinkedHashMap<>(previous);
        updated.put("preferred", newFlag);
        return new ArchiveRow("customer_address", "UPDATE", previous, updated);
    }

    /** 品牌排序从衣智已提交的关系位置还原，保留中间未对应的本地品牌。 */
    @Test
    void brandSwapPreservesLocalSlotAndNeverReadsFutureRelations() throws Exception {
        PreparedStatement links = query(target, "SELECT local_key", "101");
        when(links.executeQuery()).thenAnswer(call -> row("101")).thenAnswer(call -> row("101:501"))
                .thenAnswer(call -> row("101:502"));
        query(target, "SELECT id FROM ba_customer WHERE", "101");
        PreparedStatement existing = mock(PreparedStatement.class);
        when(target.prepareStatement(startsWith("SELECT brand_ids,brands"))).thenReturn(existing);
        when(existing.executeQuery()).thenAnswer(call -> row("501,700,502", "甲,本地,乙"));
        PreparedStatement owned = query(target, "SELECT source_key FROM archive_sync_link", "41");
        when(owned.executeQuery()).thenAnswer(call -> row("41")).thenAnswer(call -> mock(ResultSet.class))
                .thenAnswer(call -> row("42"));
        PreparedStatement references = query(source, "SELECT source_key", "501");
        when(references.executeQuery()).thenAnswer(call -> row("501")).thenAnswer(call -> row("502"));
        PreparedStatement labels = query(target, "SELECT name FROM ba_brand", "甲");
        when(labels.executeQuery()).thenAnswer(call -> row("甲")).thenAnswer(call -> row("乙"));
        PreparedStatement update = mock(PreparedStatement.class);
        when(target.prepareStatement(startsWith("UPDATE ba_customer SET brand_ids="))).thenReturn(update);
        when(update.executeUpdate()).thenReturn(1);
        readBack(Map.of("brand_ids", "502,700,501", "brands", "乙,本地,甲"));
        writer.write(target, "brands", List.of(brand("41", "31", "1", "2"), brand("42", "32", "2", "1")), "7");
        verify(update).setString(1, "502,700,501");
        verify(update).setString(2, "乙,本地,甲");
        verify(source, never()).prepareStatement(contains("FROM customer_brand"));
        verify(target).commit();
    }

    private static ArchiveRow brand(String id, String brand, String oldOrder, String newOrder) {
        Map<String, Object> previous = Map.of("id", id, "customer_id", "11", "brand_id", brand,
                "sort_order", oldOrder, "deleted", "0");
        Map<String, Object> updated = new LinkedHashMap<>(previous);
        updated.put("sort_order", newOrder);
        return new ArchiveRow("customer_brand", "UPDATE", previous, updated);
    }

    private void readBack(Map<String, String> stored) throws SQLException {
        when(target.prepareStatement(startsWith("SELECT `"))).thenAnswer(call -> {
            String sql = call.getArgument(0);
            assertTrue(sql.endsWith("WHERE tenant_id=171 AND id=? FOR UPDATE"));
            String[] fields = sql.substring(7, sql.indexOf(" FROM")).replace("`", "").split(",");
            PreparedStatement statement = mock(PreparedStatement.class);
            ResultSet result = row(Arrays.stream(fields).map(stored::get).toArray(String[]::new));
            when(statement.executeQuery()).thenReturn(result);
            return statement;
        });
    }

    /** 只给可查看范围，既不能借作业改地址，也不为操作账号补授权。 */
    @Test
    void readOnlyCustomerScopeCannotWriteChildren() throws Exception {
        query(target, "SELECT local_key", "101");
        query(target, "SELECT customer_id,operable", "101");
        assertThrows(IllegalStateException.class,
                () -> writer.write(target, "restricted", List.of(address("3", "0", "1")), "7"));
        verify(target, never()).prepareStatement(startsWith("UPDATE"));
        verify(target, never()).prepareStatement(startsWith("INSERT INTO sm_"));
        verify(target).rollback();
    }

    /** 客户移除时仅清理由本端创建、有明确登记且仍属于该客户的明细。 */
    @Test
    void removesOnlyMappedChildrenOfTheLockedTenantCustomer() throws Exception {
        ArchiveRow created = customer();
        Map<String, Object> after = new LinkedHashMap<>(created.after());
        after.put("deleted", "1");
        query(target, "SELECT local_key", "101");
        query(target, "SELECT IFNULL(is_factory_gen_customer", "0");
        readBack(Map.of("state", "1", "check_state", "0", "finance_state", "0"));
        empty("SELECT 1 FROM ");
        query(target, "SELECT id FROM ba_customer_address", "222");
        empty("SELECT id FROM ba_customer_ml_set");
        empty("SELECT id FROM ba_customer_picture");
        PreparedStatement mapped = query(target, "SELECT source_key FROM archive_sync_link", "5222");
        PreparedStatement detail = mock(PreparedStatement.class), main = mock(PreparedStatement.class);
        when(target.prepareStatement("DELETE FROM ba_customer_address WHERE tenant_id=171 AND customer_id=? AND id=?")).thenReturn(detail);
        when(target.prepareStatement("DELETE FROM ba_customer WHERE tenant_id=171 AND id=?")).thenReturn(main);
        when(detail.executeUpdate()).thenReturn(1);
        when(main.executeUpdate()).thenReturn(1);
        ArchiveRow removal = new ArchiveRow("customer_archive", "UPDATE", created.after(), after);
        writer.write(target, "cleanup", List.of(removal), "7");
        verify(mapped).setString(1, "customer_address");
        verify(mapped).setString(2, "222");
        verify(detail).setString(1, "101");
        verify(detail).setString(2, "222");
        verify(main).setString(1, "101");
        verify(target).commit();
    }

    /** 衣智单选显示名称必须能唯一还原 DiPlus 字典值，多项整笔拒绝。 */
    @Test
    void certificationPreservesOneLabelButNeverTruncatesASelection() throws Exception {
        query(source, "SELECT d.data_label", "认证甲");
        query(source, "SELECT d.data_value", "A");
        query(target, "SELECT nextval", "101");
        PreparedStatement insert = insertion("ba_customer ");
        PreparedStatement link = mock(PreparedStatement.class);
        when(target.prepareStatement(startsWith("INSERT INTO archive_sync_link"))).thenReturn(link);
        when(link.executeUpdate()).thenReturn(1);
        readBack(Map.of("code", " 001 ", "name", "示例", "state", "1", "check_state", "0",
                "finance_state", "0", "factory_certification_require", "认证甲"));
        ArchiveRow input = customer();
        input.after().put("factory_certification_require", "[\"A\"]");
        writer.write(target, "single", List.of(input), "7");
        verify(insert).setString(anyInt(), eq("认证甲"));
        input.after().put("factory_certification_require", "[\"A\",\"B\"]");
        assertThrows(IllegalStateException.class, () -> writer.write(target, "multiple", List.of(input), "7"));
        verify(insert, times(1)).executeUpdate();
        verify(target).rollback();
    }

    /** 软删后相同关系按历史键恢复；恢复消息再次投递不能重复追加。 */
    @Test
    void restoresBrandByOriginalKeyAndSkipsCommittedReplay() throws Exception {
        PreparedStatement links = query(target, "SELECT local_key", "101");
        when(links.executeQuery()).thenAnswer(call -> row("101")).thenAnswer(call -> row("101:501"));
        query(target, "SELECT id FROM ba_customer WHERE", "101");
        PreparedStatement existing = mock(PreparedStatement.class);
        when(target.prepareStatement(startsWith("SELECT brand_ids,brands"))).thenReturn(existing);
        when(existing.executeQuery()).thenAnswer(call -> row("700", "本地"));
        empty("SELECT source_key FROM archive_sync_link");
        query(source, "SELECT source_key", "501");
        query(target, "SELECT name FROM ba_brand", "甲");
        PreparedStatement update = mock(PreparedStatement.class);
        when(target.prepareStatement(startsWith("UPDATE ba_customer SET brand_ids="))).thenReturn(update);
        when(update.executeUpdate()).thenReturn(1);
        readBack(Map.of("brand_ids", "700,501", "brands", "本地,甲"));
        ArchiveRow active = brand("41", "31", "1", "1");
        Map<String, Object> deleted = new LinkedHashMap<>(active.before());
        deleted.put("deleted", "1");
        ArchiveRow restore = new ArchiveRow("customer_brand", "UPDATE", deleted, active.after());
        writer.write(target, "restore", List.of(restore), "7");
        when(receipt.executeUpdate()).thenThrow(new SQLException("冲突", "23000", 1062));
        query(target, "SELECT 1 FROM archive_sync_receipt", "1");
        writer.write(target, "restore", List.of(restore), "7");
        verify(update).setString(1, "700,501");
        verify(update).setString(2, "本地,甲");
        verify(update, times(1)).executeUpdate();
        verify(target, never()).prepareStatement(startsWith("INSERT INTO archive_sync_link"));
        verify(target, times(1)).commit();
    }

    /** 同一事务先用共享序列建面料，再以真实自增键写工艺单位、默认规格及其汇总。 */
    @Test
    void createsMaterialAndSpecificationWithTenantKeys() throws Exception {
        materialLookups();
        query(target, "SELECT nextval('ba_mate')", "911");
        PreparedStatement main = insertion("ba_mate ");
        PreparedStatement unit = insertion("ba_mate_units "), model = insertion("ba_mate_models ");
        when(unit.getGeneratedKeys()).thenAnswer(call -> row("812"));
        when(model.getGeneratedKeys()).thenAnswer(call -> row("713"));
        PreparedStatement link = mock(PreparedStatement.class), summary = mock(PreparedStatement.class);
        when(target.prepareStatement(startsWith("INSERT INTO archive_sync_link"))).thenReturn(link);
        when(link.executeUpdate()).thenReturn(1);
        when(target.prepareStatement(startsWith("UPDATE ba_mate SET"))).thenReturn(summary);
        when(summary.executeUpdate()).thenReturn(1);
        query(target, "SELECT local_key FROM archive_sync_link", "911");
        query(target, "SELECT category_id FROM ba_mate", "821");
        query(target, "SELECT id FROM ba_mate_category", "821");
        empty("SELECT 1 FROM ba_mate_models");
        PreparedStatement read = mock(PreparedStatement.class);
        when(target.prepareStatement(startsWith("SELECT model,models_code,default_model,state"))).thenReturn(read);
        when(read.executeQuery()).thenAnswer(call -> {
            ResultSet result = row("54英寸", "S1");
            when(result.getInt(3)).thenReturn(1);
            when(result.getInt(4)).thenReturn(1);
            return result;
        });
        readBack(Map.ofEntries(Map.entry("code", " 0017 "), Map.entry("name", "面料"), Map.entry("unit", "米"),
                Map.entry("craft_unit", "米"), Map.entry("rate", "1"), Map.entry("unit_rate", "1"),
                Map.entry("mode", "1"), Map.entry("state", "1"), Map.entry("category_id", "821"),
                Map.entry("is_default", "1"), Map.entry("mate_id", "911"), Map.entry("order_id", "1"),
                Map.entry("craft_unit_id", "812"), Map.entry("model", "54英寸"), Map.entry("default_model", "1"),
                Map.entry("models_code", "S1"), Map.entry("models_codes", "S1"), Map.entry("model_count", "1")));
        ArchiveRow item = material();
        item.after().put("specifications", "[\"54英寸\"]");
        ArchiveRow spec = new ArchiveRow("material_item_spec", "INSERT", Map.of(),
                Map.of("id", "31", "item_id", "11", "name", "54英寸", "sort_order", "1",
                        "code", "S1", "default_spec", "1", "deleted", "0"));
        writer.write(target, "material", List.of(item, spec), "7");
        verify(main).setString(anyInt(), eq(" 0017 "));
        verify(unit).setString(anyInt(), eq("911"));
        verify(model).setString(anyInt(), eq("911"));
        verify(link).setString(3, "911");
        verify(link).setString(3, "812");
        verify(link).setString(3, "713");
        verify(summary).setString(anyInt(), eq("812"));
        verify(target).commit();
    }

    /** 原分类权限、辅料身份、缺失供应商和编码冲突必须在发号之前被拒绝。 */
    @Test
    void materialConstraintsRejectWholeTransaction() throws Exception {
        materialLookups();
        ArchiveRow item = material();
        item.after().put("accessory_flag", "1");
        assertThrows(IllegalStateException.class, () -> writer.write(target, "kind", List.of(item), "7"));
        ArchiveRow missing = material();
        missing.after().put("supplier_id", "922");
        query(source, "SELECT id FROM partner_archive WHERE id=? AND archive_type=1", "922");
        empty("SELECT name FROM ba_provider");
        assertThrows(IllegalStateException.class, () -> writer.write(target, "supplier", List.of(missing), "7"));
        query(target, "SELECT 1 FROM ba_mate WHERE tenant_id=171 AND REPLACE", "1");
        assertThrows(IllegalStateException.class, () -> writer.write(target, "code", List.of(material()), "7"));
        query(target, "SELECT catgory_id,operable", "821");
        IllegalStateException denied = assertThrows(IllegalStateException.class,
                () -> writer.write(target, "permission", List.of(material()), "7"));
        assertTrue(denied.getMessage().contains("分类权限"));
        verify(target, times(4)).rollback();
        verify(target, never()).prepareStatement(contains("nextval"));
    }

    /** 仅变更辅料成分时不改动衣智规格、工艺单位、外部供方和幅宽。 */
    @Test
    void materialEditOnlyChangesSuppliedBusinessColumns() throws Exception {
        materialLookups();
        query(target, "SELECT CASE WHEN treeid", "1");
        query(target, "SELECT local_key FROM archive_sync_link", "911");
        query(target, "SELECT category_id FROM ba_mate", "821");
        PreparedStatement view = mock(PreparedStatement.class), update = mock(PreparedStatement.class);
        when(target.prepareStatement(startsWith("SELECT `element`,`state` FROM ba_mate"))).thenReturn(view);
        when(view.executeQuery()).thenAnswer(call -> row("甲", "1")).thenAnswer(call -> row("乙", "1"));
        when(target.prepareStatement("UPDATE ba_mate SET `element`=?,`state`=?,modify_user_id=?,modify_time=NOW()"
                + " WHERE tenant_id=171 AND id=?")).thenReturn(update);
        when(update.executeUpdate()).thenReturn(1);
        Map<String, Object> before = material().after();
        before.put("composition", "甲");
        before.put("accessory_flag", "1");
        Map<String, Object> after = new LinkedHashMap<>(before);
        after.put("composition", "乙");
        writer.write(target, "accessory", List.of(new ArchiveRow("material_item", "UPDATE", before, after)), "7");
        verify(update).setString(1, "乙");
        verify(target, never()).prepareStatement(contains("ba_mate_units"));
        verify(target, never()).prepareStatement(contains("ba_mate_models"));
        verify(target).commit();
    }

    /** 不允许把现役物料的已有独立幅宽当作默认规格覆盖。 */
    @Test
    void legacyWidthBlocksSpecificationSummaryOverwrite() throws Exception {
        materialLookups();
        query(target, "SELECT local_key FROM archive_sync_link", "911");
        query(target, "SELECT category_id FROM ba_mate", "821");
        query(target, "SELECT id FROM ba_mate_category", "821");
        query(target, "SELECT model FROM ba_mate WHERE", "120cm");
        empty("SELECT model FROM ba_mate_models WHERE");
        ArchiveRow spec = new ArchiveRow("material_item_spec", "INSERT", Map.of(),
                Map.of("id", "31", "item_id", "11", "name", "54英寸", "sort_order", "1", "default_spec", "1", "deleted", "0"));
        assertThrows(IllegalStateException.class, () -> writer.write(target, "width", List.of(spec), "7"));
        verify(target, never()).prepareStatement(startsWith("UPDATE ba_mate SET"));
        verify(target).rollback();
    }

    /** 不从逗号汇总猜测行；同号异名可新增，本地未关联颜色仍占原位置。 */
    @Test
    void insertsAndReordersMaterialColorsByStableId() throws Exception {
        PreparedStatement colors = colorLookups();
        when(colors.executeQuery()).thenAnswer(call -> colorRows("44", null, "原", "本地", "71", "51", "01", "红"))
                .thenAnswer(call -> colorRows("44", null, "原", "本地", "72", "52", "01", "蓝,深", "71", "51", "01", "红"));
        PreparedStatement insert = insertion("ba_mate_colors ");
        when(insert.getGeneratedKeys()).thenAnswer(call -> row("72"));
        PreparedStatement link = mock(PreparedStatement.class), update = mock(PreparedStatement.class);
        when(target.prepareStatement(startsWith("INSERT INTO archive_sync_link"))).thenReturn(link);
        when(link.executeUpdate()).thenReturn(1);
        when(target.prepareStatement(startsWith("UPDATE ba_mate_colors SET `order_id`=?,modify_user_id="))).thenReturn(update);
        when(update.executeUpdate()).thenReturn(1);
        colorSummary("01,原", "本地,红,蓝,深", "原", "本地");
        var red = Map.of("id", "51", "code", "01", "name", "红", "sortOrder", 25);
        var blue = Map.of("id", "52", "code", "01", "name", "蓝,深", "sortOrder", 39);
        writer.write(target, "colors", List.of(colorChange(List.of(red), List.of(blue, red))), "7");
        verify(insert).setString(1, "2");
        verify(insert).setString(2, "01");
        verify(insert).setString(3, "蓝,深");
        verify(link).setString(1, "material_item_color");
        verify(link).setString(2, "52");
        verify(link).setString(3, "72");
        verify(update).setString(1, "3");
        verify(update).setString(3, "71");
        verify(update).setString(4, "911");
        verify(target).commit();
    }

    /** 缺失对照、错误原值、已引用的改名及删除，都不能连带变更物料。 */
    @Test
    void rejectsWrongOwnerStaleOrReferencedColor() throws Exception {
        PreparedStatement colors = colorLookups();
        var before = List.of(Map.of("id", "51", "code", "", "name", "红"));
        var after = List.of(Map.of("id", "51", "code", "", "name", "蓝"));
        when(colors.executeQuery()).thenAnswer(call -> colorRows("71", null, "", "红"))
                .thenAnswer(call -> colorRows("71", "51", "", "蓝"))
                .thenAnswer(call -> colorRows("71", "51", "", "红"));
        query(target, "SELECT 1 FROM wms_in_list", "1");
        for (String reason : List.of("属于本物料", "原值", "wms_in_list")) {
            ArchiveRow change = colorChange(before, after);
            IllegalStateException e = assertThrows(IllegalStateException.class,
                    () -> writer.write(target, "color", List.of(change), "7"));
            assertTrue(e.getMessage().contains(reason), e.getMessage());
        }
        assertThrows(IllegalStateException.class,
                () -> writer.write(target, "remove", List.of(colorChange(before, List.of())), "7"));
        verify(target, never()).prepareStatement(startsWith("DELETE FROM"));
        verify(target, never()).prepareStatement(startsWith("UPDATE ba_mate"));
        verify(target, times(4)).rollback();
    }

    /** 最后一行删除时，原系统独有资料会使删除影响行数为零，必须整笔回滚。 */
    @Test
    void removesOnlyUnreferencedColorAndClearsSummary() throws Exception {
        PreparedStatement colors = colorLookups();
        when(colors.executeQuery()).thenAnswer(call -> colorRows("71", "51", "03", ""))
                .thenAnswer(call -> colorRows("71", "51", "03", "")).thenAnswer(call -> mock(ResultSet.class));
        PreparedStatement remove = mock(PreparedStatement.class);
        when(target.prepareStatement(startsWith("DELETE FROM ba_mate_colors WHERE tenant_id=171 AND mate_id=? AND id=?"
                + " AND state=1 AND default_color=0 AND is_common_color=0 AND price IS NULL"))).thenReturn(remove);
        when(remove.executeUpdate()).thenReturn(0, 1);
        colorSummary(null, null, null, null);
        ArchiveRow change = colorChange(List.of(Map.of("id", "51", "code", "03", "name", "")), List.of());
        assertThrows(IllegalStateException.class, () -> writer.write(target, "remove", List.of(change), "7"));
        verify(target).rollback();
        writer.write(target, "remove", List.of(change), "7");
        verify(remove, times(2)).setString(1, "911");
        verify(remove, times(2)).setString(2, "71");
        verify(target).commit();
    }

    private PreparedStatement colorLookups() throws SQLException {
        materialLookups();
        query(target, "SELECT local_key FROM archive_sync_link", "911");
        query(target, "SELECT category_id FROM ba_mate", "821");
        query(target, "SELECT id FROM ba_mate_category", "821");
        query(target, "SELECT id FROM ba_mate WHERE", "911");
        query(target, "SELECT id FROM ba_mate_colors WHERE", "71");
        PreparedStatement incoming = mock(PreparedStatement.class);
        when(source.prepareStatement(startsWith("SELECT 1 FROM archive_sync_link"))).thenReturn(incoming);
        when(incoming.executeQuery()).thenAnswer(call -> mock(ResultSet.class));
        for (String table : List.of("sm_parameter_value", "ba_mate_colors a", "wms_barcode", "ipt_wms_process_register",
                "ba_item_mate", "aps_order_mate", "aps_mps_mate", "wms_pur_list", "wms_in_list")) {
            empty("SELECT 1 FROM " + table);
        }
        return empty("SELECT c.id,c.color_code,c.color_name");
    }

    private static ArchiveRow colorChange(Object before, Object after) {
        Map<String, Object> previous = material().after(), updated = material().after();
        previous.put("colors", before);
        updated.put("colors", after);
        return new ArchiveRow("material_item", "UPDATE", previous, updated);
    }

    private static ResultSet colorRows(String... data) throws SQLException {
        ResultSet rows = mock(ResultSet.class);
        int[] offset = {-4};
        when(rows.next()).thenAnswer(call -> (offset[0] += 4) < data.length);
        when(rows.getString(1)).thenAnswer(call -> data[offset[0]]);
        when(rows.getString(5)).thenAnswer(call -> data[offset[0] + 1]);
        when(rows.getString(2)).thenAnswer(call -> data[offset[0] + 2]);
        when(rows.getString(3)).thenAnswer(call -> data[offset[0] + 3]);
        when(rows.getInt(4)).thenAnswer(call -> offset[0] / 4 + 1);
        when(rows.getInt(6)).thenReturn(1);
        return rows;
    }

    private void colorSummary(String codes, String names, String code, String name) throws SQLException {
        PreparedStatement all = empty("SELECT LEFT(GROUP_CONCAT");
        when(all.executeQuery()).thenAnswer(call -> row(codes, names));
        PreparedStatement first = empty("SELECT color_code,color_name FROM ba_mate_colors");
        if (code != null) {
            when(first.executeQuery()).thenAnswer(call -> row(code, name));
        }
        PreparedStatement summary = mock(PreparedStatement.class);
        when(target.prepareStatement(startsWith("UPDATE ba_mate SET `color_codes`"))).thenReturn(summary);
        when(summary.executeUpdate()).thenReturn(1);
        readBack(code == null ? Map.of() : Map.of("color_codes", codes, "color_names", names, "color_code", code, "color_name", name));
    }

    private void materialLookups() throws SQLException {
        empty("SELECT catgory_id,operable");
        empty("SELECT 1 FROM ba_mate WHERE");
        query(source, "SELECT source_key FROM archive_sync_link", "821");
        query(target, "SELECT CASE WHEN treeid", "0");
        query(target, "SELECT dict_display FROM ba_dict_value", "米");
        query(target, "SELECT id FROM ba_dict_value", "821");
    }

    private static ArchiveRow material() {
        Map<String, Object> values = new LinkedHashMap<>(Map.of("id", "11", "category_id", "21",
                "code", " 0017 ", "name", "面料", "accessory_flag", "0", "purchase_unit_id", "31",
                "process_unit_id", "31", "disabled_flag", "0", "deleted", "0"));
        return new ArchiveRow("material_item", "INSERT", Map.of(), values);
    }

    private static Map<String, Object> sku() {
        return new LinkedHashMap<>(Map.of("id", "31", "item_id", "32", "price_approved_flag", "0",
                "deleted", "0", "barcode", "A", "tag_price", "80", "out_price", "70", "cost_price", "60"));
    }

    private static ArchiveRow customer() {
        Map<String, Object> image = new LinkedHashMap<>(Map.of("id", "11", "code", " 001 ", "name", "示例",
                "status", "1", "deleted", "0", "check_state", "0", "finance_state", "0"));
        for (String key : List.of("check_by", "check_time", "finance_by", "finance_name", "finance_time")) {
            image.put(key, null);
        }
        return new ArchiveRow("customer_archive", "INSERT", Map.of(), image);
    }

    /** 模拟没有满足条件的引用或授权行。 */
    private PreparedStatement empty(String prefix) throws SQLException {
        PreparedStatement statement = mock(PreparedStatement.class);
        when(target.prepareStatement(startsWith(prefix))).thenReturn(statement);
        when(statement.executeQuery()).thenAnswer(call -> mock(ResultSet.class));
        return statement;
    }

    private PreparedStatement insertion(String name) throws SQLException {
        PreparedStatement statement = mock(PreparedStatement.class);
        when(target.prepareStatement(startsWith("INSERT INTO " + name), eq(Statement.RETURN_GENERATED_KEYS))).thenReturn(statement);
        when(statement.executeUpdate()).thenReturn(1);
        return statement;
    }

    private static PreparedStatement query(Connection db, String prefix, String value) throws SQLException {
        PreparedStatement statement = mock(PreparedStatement.class);
        when(db.prepareStatement(startsWith(prefix))).thenReturn(statement);
        when(statement.executeQuery()).thenAnswer(call -> row(value));
        return statement;
    }

    private static ResultSet row(String... fields) throws SQLException {
        ResultSet result = mock(ResultSet.class);
        when(result.next()).thenReturn(true, false);
        for (int i = 0; i < fields.length; i++) {
            when(result.getString(i + 1)).thenReturn(fields[i]);
        }
        return result;
    }
}
