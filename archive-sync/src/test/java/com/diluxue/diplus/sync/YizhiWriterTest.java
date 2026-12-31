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
        empty("SELECT item_id,operable FROM sm_user_ba_item");
        empty("SELECT user_members_id,operable FROM sm_user_members");
        query(target, "SELECT create_user_id FROM ba_item", "7");
        empty("SELECT item_catgory_id,operable FROM sm_user_item_catgory");
        query(target, "SELECT category_id FROM ba_item", "100");
        query(target, "SELECT p.code FROM sm_user u", "edit");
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
        PreparedStatement item = query(target, "SELECT category_id FROM ba_item", "100");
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

    /** 建档时使用目标分类和本地编号；后续同码新档不得认领先前写入。 */
    @Test
    void productInsertChecksCategoryAndCreatesLink() throws Exception {
        query(source, "SELECT source_key FROM archive_sync_link", "22");
        query(target, "SELECT id FROM ba_item_catgory", "22");
        empty("SELECT 1 FROM ba_item WHERE");
        query(target, "SELECT nextval('ba_item')", "1001");
        PreparedStatement main = insertion("ba_item ");
        PreparedStatement link = mock(PreparedStatement.class);
        when(target.prepareStatement(startsWith("INSERT INTO archive_sync_link"))).thenReturn(link);
        when(link.executeUpdate()).thenReturn(1);
        readBack(Map.of("code", " 001 ", "category_id", "22", "name", "夹克", "state", "1"));
        ArchiveRow item = new ArchiveRow("product_item", "INSERT", Map.of(), Map.of("id", "33", "category_id", "21",
                "code", " 001 ", "name", "夹克", "disabled_flag", "0", "deleted", "0"));
        writer.write(target, "item-new", List.of(item), "7");
        verify(main).setString(anyInt(), eq("22"));
        verify(main).setString(anyInt(), eq(" 001 "));
        verify(link).setString(1, "product_item");
        verify(link).setString(2, "33");
        verify(link).setString(3, "1001");
        verify(target).commit();
        query(target, "SELECT 1 FROM ba_item WHERE", "1");
        assertThrows(IllegalStateException.class, () -> writer.write(target, "item-conflict", List.of(item), "7"));
        verify(main, times(1)).executeUpdate();
        verify(target).rollback();
    }

    /** 只读分类权限不能借子表写入绕过，整笔不保留回执。 */
    @Test
    void itemScopeRestrictsPriceUpdate() throws Exception {
        query(target, "SELECT local_key", "81");
        query(source, "SELECT source_key", "82");
        query(target, "SELECT item_catgory_id,operable FROM sm_user_item_catgory", "100");
        Map<String, Object> next = sku();
        next.put("tag_price", "90");
        ArchiveRow change = new ArchiveRow("product_sku", "UPDATE", sku(), next);
        assertThrows(IllegalStateException.class, () -> writer.write(target, "sku-price", List.of(change), "7"));
        verify(target).rollback();
        verify(target, never()).prepareStatement(startsWith("UPDATE ba_sku"));
    }

    /** 仅在测试中适配两库锁语法、发号函数和唯一键错误码；所有业务查询、权限和事务均由 H2 实际执行。 */
    private static Connection mysqlDialect(Connection db) throws SQLException {
        Connection connection = mock(Connection.class, org.mockito.AdditionalAnswers.delegatesTo(db));
        doAnswer(call -> {
            String sql = call.getArgument(0);
            PreparedStatement statement = db.prepareStatement(sql.replace(" FOR SHARE", " FOR UPDATE")
                    .replace("UUID_SHORT()", "NEXT VALUE FOR link_seq"));
            if (!sql.startsWith("INSERT INTO archive_sync_receipt")) return statement;
            PreparedStatement insert = mock(PreparedStatement.class, org.mockito.AdditionalAnswers.delegatesTo(statement));
            doAnswer(write -> {
                try {
                    return statement.executeUpdate();
                } catch (SQLException failure) {
                    if (failure.getErrorCode() != 23505) throw failure;
                    throw new SQLException("重复回执", "23000", 1062, failure);
                }
            }).when(insert).executeUpdate();
            return insert;
        }).when(connection).prepareStatement(anyString());
        return connection;
    }

    /** 真实隔离表：无生成规格权限回滚已改的款名；修复授权后原事件可补送，重放不重复发号。 */
    @Test
    void itemAndSkuTransactionOnIsolatedTables() throws Exception {
        try (var db = java.sql.DriverManager.getConnection("jdbc:h2:mem:;MODE=MySQL;DATABASE_TO_LOWER=TRUE;NON_KEYWORDS=VALUE");
             var di = java.sql.DriverManager.getConnection("jdbc:h2:mem:;MODE=MySQL");
             var sql = db.createStatement(); var src = di.createStatement()) {
            src.execute("CREATE TABLE archive_sync_link(source_system VARCHAR,source_scope VARCHAR,local_scope VARCHAR,"
                    + "kind VARCHAR,local_key VARCHAR,source_key VARCHAR)");
            src.execute("INSERT INTO archive_sync_link VALUES('YIZHI','171','di_plus','product_category','71','81')");
            sql.execute("""
                    CREATE SEQUENCE link_seq;
                    CREATE SEQUENCE ba_item START WITH 101;
                    CREATE SEQUENCE ba_sku START WITH 201;
                    CREATE TABLE archive_sync_receipt(source_system VARCHAR,source_scope VARCHAR,local_scope VARCHAR,
                        event_key VARCHAR UNIQUE);
                    CREATE TABLE archive_sync_link(id INT PRIMARY KEY,source_system VARCHAR,source_scope VARCHAR,
                        local_scope VARCHAR,kind VARCHAR,source_key VARCHAR,local_key VARCHAR,
                        UNIQUE(kind,source_key),UNIQUE(kind,local_key));
                    CREATE TABLE sm_user(id INT PRIMARY KEY,tenant_id INT,state INT,is_mobile INT,depot_id INT);
                    INSERT INTO sm_user VALUES(7,171,1,0,8);
                    CREATE TABLE sm_role_user(user_id INT,role_id INT);
                    CREATE TABLE sm_role(id INT,tenant_id INT);
                    CREATE TABLE sm_role_module(id INT,role_id INT,type INT,module_id INT);
                    CREATE TABLE sm_module(id INT,code VARCHAR);
                    CREATE TABLE sm_role_permission(role_module_id INT,grant_code VARCHAR);
                    CREATE TABLE sm_module_permission(module_code VARCHAR,grant_code VARCHAR,code VARCHAR);
                    CREATE TABLE sm_tenant_module_exclude(tenant_id INT,module_id INT);
                    CREATE TABLE sm_role_data(id INT,role_id INT,data_code VARCHAR);
                    CREATE TABLE sm_role_data_value(data_id INT,role_data_id INT,operable INT,queryable INT);
                    CREATE TABLE sm_user_item_catgory(tenant_id INT,user_id INT,item_catgory_id INT,operable INT,queryable INT);
                    CREATE TABLE sm_user_ba_item(tenant_id INT,user_id INT,item_id INT,operable INT,queryable INT);
                    CREATE TABLE sm_user_members(tenant_id INT,user_id INT,user_members_id INT,operable INT,queryable INT,type INT,bill_type VARCHAR);
                    INSERT INTO sm_role_module VALUES(9,8,2,10);
                    INSERT INTO sm_module VALUES(10,'baItem');
                    INSERT INTO sm_role_permission VALUES(9,'edit'),(9,'newItem'),(9,'editName'),(9,'colorAdd'),(9,'sizeAdd');
                    INSERT INTO sm_module_permission VALUES('baItem','edit','save'),('baItem','newItem','create'),
                        ('baItem','editName','rename'),('baItem','genSKU','generate'),
                        ('baItem','colorAdd','addColor'),('baItem','sizeAdd','addSize');
                    CREATE TABLE ba_item_catgory(tenant_id INT,id INT);
                    INSERT INTO ba_item_catgory VALUES(171,81);
                    CREATE TABLE ba_item(id INT PRIMARY KEY,tenant_id INT,code VARCHAR(50),name VARCHAR(50),category_id INT,
                        name_en VARCHAR(500),name_tw VARCHAR(500),name_vi VARCHAR(500),name_ja VARCHAR(500),
                        item_type_id INT,design_no VARCHAR(50),designer VARCHAR(50),unit VARCHAR(20),`year` VARCHAR(20),
                        season VARCHAR(20),wave VARCHAR(20),sex VARCHAR(10),theme VARCHAR(50),sample_stage VARCHAR(50),
                        size_id INT,produce_type INT,crafts_man_id INT,compositor_id INT,type_setter_id INT,drafts_man_id INT,
                        fabric VARCHAR(50),element1 VARCHAR(200),element2 VARCHAR(200),element3 VARCHAR(200),
                        washing VARCHAR(50),standard VARCHAR(50),safe VARCHAR(50),des VARCHAR(650),link VARCHAR(450),remark TEXT,
                        picture_state INT DEFAULT 0,files_state INT DEFAULT 0,is_design INT DEFAULT 0,check_state INT DEFAULT 0,
                        tag_price DECIMAL(10,4),out_price DECIMAL(10,4),cost_price DECIMAL(10,2),seq VARCHAR(50),wp_price DECIMAL(10,4),
                        state INT,modify_user_id INT,create_user_id INT,out_tenant_id INT,is_gen_sku INT DEFAULT 0,
                        color_codes VARCHAR,color_names VARCHAR,size_names VARCHAR,models VARCHAR,work_hours DECIMAL(10,4),
                        to_quote_customer_id INT NOT NULL DEFAULT 0);
                    CREATE TABLE ba_item_colors(id INT AUTO_INCREMENT PRIMARY KEY,tenant_id INT,item_id INT,
                        color_code VARCHAR,color_name VARCHAR,modify_user_id INT,order_id INT,is_gen_sku INT DEFAULT 0);
                    ALTER TABLE ba_item_colors ALTER COLUMN id RESTART WITH 401;
                    CREATE TABLE ba_item_sizes(id INT AUTO_INCREMENT PRIMARY KEY,tenant_id INT,item_id INT,
                        size_code VARCHAR,size_name VARCHAR,order_id INT,model VARCHAR,is_gen_sku INT DEFAULT 0);
                    ALTER TABLE ba_item_sizes ALTER COLUMN id RESTART WITH 501;
                    CREATE TABLE ba_sku(id INT PRIMARY KEY,tenant_id INT,item_id INT,barcode VARCHAR,item_code VARCHAR,
                        color_id INT,size_id INT,color_code VARCHAR,color_name VARCHAR,size_code VARCHAR,size_name VARCHAR,
                        is_delete INT,tag_price DECIMAL(10,4),price_state INT,item_check_state INT,stoped INT);
                    """);
            YizhiWriter real = new YizhiWriter(new ArchiveCatalog(), di);
            Connection destination = mysqlDialect(db);
            var form = new LinkedHashMap<String, Object>(Map.of("id", "11", "category_id", "71", "name", "夹克",
                    "code", " 001 ", "disabled_flag", "0", "deleted", "0", "production_minutes", "1.2500"));
            // 覆盖 product_item 订阅的整张行图，含零值、未填的可选关联和只保留在迪加的字段。
            for (String column : ("owner_set_id name_en name_tw name_vi name_ja style_id design_no designer design_description "
                    + "unit_id product_year season_id series_id wave_id gender_id theme sample_stage_id size_group_id "
                    + "production_type technologist_id marker_maker_id pattern_maker_id draftsman_id fabric_series_id "
                    + "composition_1 composition_2 composition_3 washing execution_standard safety_category description "
                    + "reference_url remark volume quote_customer_id tag_price out_price cost_price processing_price "
                    + "development_price bulk_price").split(" ")) form.put(column, null);
            for (String column : List.of("set_flag", "split_brand_flag", "images_approved_flag", "attachments_approved_flag",
                    "parts_approved_flag", "design_flag", "approved_flag")) form.put(column, "0");
            form.put("department_id", "9002");
            form.put("product_year", "2026");
            ArchiveRow item = new ArchiveRow("product_item", "INSERT", Map.of(), form);
            ArchiveRow color = new ArchiveRow("product_item_color", "INSERT", Map.of(), Map.of("id", "41",
                    "item_id", "11", "code", "B", "name", "蓝", "sort_order", "1", "deleted", "0"));
            ArchiveRow size = new ArchiveRow("product_item_size", "INSERT", Map.of(), Map.of("id", "51",
                    "item_id", "11", "code", "M", "name", "中号", "sort_order", "1", "deleted", "0"));
            real.write(destination, "item-1", List.of(item, color, size), "7");
            real.write(destination, "item-1", List.of(item, color, size), "7");
            var edit = new LinkedHashMap<>(item.after());
            edit.put("name", "短夹克");
            ArchiveRow change = new ArchiveRow("product_item", "UPDATE", item.after(), edit);
            ArchiveRow sku = new ArchiveRow("product_sku", "INSERT", Map.of(), Map.of("id", "12", "item_id", "11",
                    "barcode", "000A", "item_color_id", "41", "item_size_id", "51", "tag_price", "99.0123",
                    "price_approved_flag", "0", "barcode_approved_flag", "0", "disabled_flag", "0", "deleted", "0"));
            var batch = List.of(change, sku);
            IllegalStateException denied = assertThrows(IllegalStateException.class,
                    () -> real.write(destination, "item-2", batch, "7"));
            assertTrue(denied.getMessage().contains("genSKU"));
            try (ResultSet result = sql.executeQuery("SELECT name,(SELECT COUNT(*) FROM archive_sync_receipt) FROM ba_item")) {
                assertTrue(result.next());
                assertEquals("夹克", result.getString(1));
                assertEquals(1, result.getInt(2));
                assertFalse(result.next());
            }
            sql.execute("INSERT INTO sm_role_permission VALUES(9,'genSKU')");
            db.commit();
            real.write(destination, "item-2", batch, "7");
            real.write(destination, "item-2", batch, "7");
            try (ResultSet result = sql.executeQuery("SELECT i.name,i.code,s.barcode,s.tag_price,l.source_key"
                    + " FROM ba_item i JOIN ba_sku s ON s.item_id=i.id JOIN archive_sync_link l ON l.local_key=CAST(s.id AS VARCHAR)"
                    + " WHERE i.is_gen_sku=1 AND s.color_id=401 AND s.size_id=501 AND l.kind='product_sku'"
                    + " AND i.color_codes='B' AND i.size_names='中号' AND i.work_hours=75 AND i.to_quote_customer_id=0"
                    + " AND i.`year`='2026' AND i.state=1 AND i.check_state=0 AND i.files_state=0 AND i.picture_state=0")) {
                assertTrue(result.next());
                assertEquals("短夹克", result.getString(1));
                assertEquals(" 001 ", result.getString(2));
                assertEquals("000A", result.getString(3));
                assertEquals("99.0123", result.getString(4));
                assertEquals("12", result.getString(5));
                assertFalse(result.next());
            }
            sql.execute("""
                    ALTER TABLE ba_item ADD suit_qty INT;
                    CREATE TABLE ba_item_suit(id INT AUTO_INCREMENT PRIMARY KEY,tenant_id INT,item_id INT,sub_item_id INT,
                        code VARCHAR,name VARCHAR,idx INT,qty INT,is_main INT,modify_user_id INT,is_gen_sku INT,
                        next_item_id INT,out_tenant_id INT);
                    CREATE TABLE ba_item_suit_color(id INT AUTO_INCREMENT PRIMARY KEY,tenant_id INT,item_id INT,suit_id INT,
                        item_color_id INT,color_code VARCHAR,color_name VARCHAR,modify_user_id INT);
                    CREATE TABLE ba_item_suit_size(id INT AUTO_INCREMENT PRIMARY KEY,tenant_id INT,item_id INT,suit_id INT,
                        item_size_id INT,size_code VARCHAR,size_name VARCHAR,modify_user_id INT);
                    INSERT INTO sm_role_permission VALUES(9,'suitEdit'),(9,'delete'),(9,'editCode'),(9,'partSizeEdit');
                    INSERT INTO sm_module_permission VALUES('baItem','suitEdit','suit'),('baItem','delete','del'),
                        ('baItem','editCode','editCode'),('baItem','partSizeEdit','partSizeEdit');
                    """);
            db.commit();
            ArchiveRow member = new ArchiveRow("product_item", "INSERT", Map.of(), Map.of("id", "13",
                    "owner_set_id", "11", "code", "T", "name", "内衬", "deleted", "0"));
            ArchiveRow part = new ArchiveRow("product_set_part", "INSERT", Map.of(), Map.of("id", "14",
                    "set_item_id", "11", "child_item_id", "13", "quantity", "1", "primary_flag", "0",
                    "sort_order", "1", "deleted", "0"));
            real.write(destination, "part-1", List.of(part, member), "7");
            real.write(destination, "part-1", List.of(part, member), "7");
            real.write(destination, "snapshot:embedded", List.of(part, member), "7");
            var renamed = new LinkedHashMap<>(member.after());
            renamed.put("name", "外套");
            real.write(destination, "part-2", List.of(new ArchiveRow("product_item", "UPDATE", member.after(), renamed)), "7");
            try (ResultSet result = sql.executeQuery("SELECT s.name FROM ba_item_suit s JOIN ba_item i ON i.id=s.item_id"
                    + " WHERE i.suit_qty=1 AND s.sub_item_id IS NULL AND (SELECT COUNT(*) FROM ba_item)=1")) {
                assertTrue(result.next());
                assertEquals("外套", result.getString(1));
                assertFalse(result.next());
            }
            var dropPart = List.of(new ArchiveRow("product_item", "DELETE", renamed, Map.of()),
                    new ArchiveRow("product_set_part", "DELETE", part.after(), Map.of()));
            sql.execute("INSERT INTO ba_item_suit_color(tenant_id,suit_id) VALUES(171,1)");
            db.commit();
            var referenced = assertThrows(IllegalStateException.class, () -> real.write(destination, "part-3", dropPart, "7"));
            assertTrue(referenced.getMessage().contains("ba_item_suit_color"), referenced::getMessage);
            sql.execute("DELETE FROM ba_item_suit_color");
            db.commit();
            real.write(destination, "part-3", dropPart, "7");
            real.write(destination, "part-3", dropPart, "7");
            try (ResultSet result = sql.executeQuery("SELECT suit_qty FROM ba_item WHERE NOT EXISTS (SELECT 1 FROM ba_item_suit)")) {
                assertTrue(result.next());
                assertEquals(0, result.getInt(1));
            }
            sql.execute("""
                    INSERT INTO sm_module VALUES(11,'baItemStyle');
                    INSERT INTO sm_role_module VALUES(19,8,2,11);
                    INSERT INTO sm_role_permission VALUES(19,'delete');
                    INSERT INTO sm_module_permission VALUES('baItemStyle','delete','del');
                    CREATE TABLE ba_item_style(id INT,tenant_id INT,name VARCHAR,work_hours DECIMAL(10,2));
                    INSERT INTO ba_item_style VALUES(501,171,'通勤',1.25);
                    INSERT INTO archive_sync_link VALUES(500,'DIPLUS','di_plus','171','product_style','91','501');
                    UPDATE ba_item SET item_type_id=501;
                    """);
            db.commit();
            var style = Map.<String,Object>of("id","91","name","通勤","work_minutes","75","deleted","0");
            var removed = new LinkedHashMap<>(style);
            removed.put("deleted","1");
            var dropStyle = List.of(new ArchiveRow("product_style","UPDATE",style,removed));
            assertTrue(assertThrows(IllegalStateException.class, () -> real.write(destination, "style-1", dropStyle, "7"))
                    .getMessage().contains("ba_item.item_type_id"));
            sql.execute("UPDATE ba_item SET item_type_id=NULL");
            db.commit();
            real.write(destination, "style-1", dropStyle, "7");
            try (ResultSet result = sql.executeQuery("SELECT id FROM ba_item_style")) {
                assertFalse(result.next());
            }
            sql.execute("""
                    INSERT INTO ba_item(id,tenant_id,category_id,create_user_id) VALUES(102,171,81,7);
                    INSERT INTO ba_item_suit(id,tenant_id,item_id,sub_item_id) VALUES(15,171,101,102);
                    INSERT INTO ba_sku(id,tenant_id,item_id,color_id,size_id,color_code,color_name,size_code,size_name,is_delete)
                        VALUES(202,171,101,401,502,'B','蓝','L','大',0),(203,171,102,601,701,'R','红','S','小',0),
                        (204,171,102,601,702,'R','红','L','大',0),(205,171,102,602,702,'W','白','L','大',0);
                    INSERT INTO archive_sync_link VALUES(501,'DIPLUS','di_plus','171','product_set_part','15','15'),
                        (502,'DIPLUS','di_plus','171','product_sku','22','202'),(503,'DIPLUS','di_plus','171','product_sku','23','203'),
                        (504,'DIPLUS','di_plus','171','product_sku','24','204'),(505,'DIPLUS','di_plus','171','product_sku','25','205');
                    """);
            db.commit();
            var first = Map.<String,Object>of("id","30","set_sku_id","12","part_id","15","child_sku_id","23","deleted","0");
            var second = Map.<String,Object>of("id","31","set_sku_id","22","part_id","15","child_sku_id","24","deleted","0");
            real.write(destination, "mapping-1", List.of(new ArchiveRow("product_set_sku","INSERT",Map.of(),first),
                    new ArchiveRow("product_set_sku","INSERT",Map.of(),second)), "7");
            var white = new LinkedHashMap<>(second);
            white.put("child_sku_id","25");
            var update = List.of(new ArchiveRow("product_set_sku","UPDATE",second,white));
            assertTrue(assertThrows(IllegalStateException.class, () -> real.write(destination, "mapping-2", update, "7"))
                    .getMessage().contains("共用"));
            var drop = List.of(new ArchiveRow("product_set_sku","DELETE",first,Map.of()));
            real.write(destination, "mapping-3", drop, "7");
            real.write(destination, "mapping-3", drop, "7");
            real.write(destination, "mapping-2", update, "7");
            try (ResultSet result = sql.executeQuery("SELECT color_code,size_code FROM ba_item_suit_color CROSS JOIN ba_item_suit_size")) {
                assertTrue(result.next());
                assertEquals("W", result.getString(1));
                assertEquals("L", result.getString(2));
                assertFalse(result.next());
            }
            sql.execute("""
                    ALTER TABLE ba_item ADD size_unit VARCHAR;
                    ALTER TABLE ba_item ADD size_state INT DEFAULT 0;
                    CREATE TABLE ba_item_part_size(id INT,tenant_id INT,item_id INT,part_name VARCHAR,measure VARCHAR);
                    INSERT INTO ba_item_part_size VALUES(99,171,101,'胸围','平量');
                    CREATE SEQUENCE ba_item_customer_size START WITH 801;
                    CREATE TABLE ba_item_customer_size(id INT PRIMARY KEY,tenant_id INT,item_id INT,idx INT,name VARCHAR,
                        employee_code VARCHAR,match_no VARCHAR,dept_no VARCHAR,cut_no VARCHAR,sex VARCHAR,deploy VARCHAR,remark VARCHAR);
                    CREATE TABLE ba_item_customer_size_list(id INT AUTO_INCREMENT PRIMARY KEY,tenant_id INT,item_id INT,
                        customer_size_id INT,part_size_id INT,size_value VARCHAR);
                    """);
            db.commit();
            var fitting = Map.<String,Object>of("id","40","item_id","11","group_code","fitting","person_name","陈",
                    "name","胸围","measure_unit","cm","measure_value","90","sort_order","1","deleted","0");
            real.write(destination, "fit-1", List.of(new ArchiveRow("product_item_tech_line","INSERT",Map.of(),fitting)), "7");
            var inches = new LinkedHashMap<>(fitting);
            inches.put("id","41");
            inches.put("group_code","grade");
            inches.put("measure_unit","in");
            var mismatch = assertThrows(IllegalStateException.class, () -> real.write(destination, "fit-2",
                    List.of(new ArchiveRow("product_item_tech_line","INSERT",Map.of(),inches)), "7"));
            assertTrue(mismatch.getMessage().contains("全款尺寸单位"), mismatch::getMessage);
            try (ResultSet result = sql.executeQuery("SELECT size_unit,measure,size_value FROM ba_item i"
                    + " JOIN ba_item_part_size p ON p.item_id=i.id JOIN ba_item_customer_size_list c ON c.part_size_id=p.id")) {
                assertTrue(result.next());
                assertEquals("cm", result.getString(1));
                assertEquals("平量", result.getString(2));
                assertEquals("90", result.getString(3));
                assertFalse(result.next());
            }
            var existing = new ArchiveRow("product_item", "INSERT", Map.of(), edit);
            real.write(destination, "snapshot:known", List.of(existing, color, size, sku), "7");
            assertThrows(IllegalStateException.class, () -> real.write(destination, "snapshot:stale", List.of(item), "7"));
            var tombstone = Map.<String,Object>of("id","92","name","已删","deleted","1");
            real.write(destination, "snapshot:gone", List.of(new ArchiveRow("product_style","INSERT",Map.of(),tombstone)), "7");
            real.write(destination, "snapshot:removed", List.of(new ArchiveRow("product_style","INSERT",Map.of(),removed)), "7");
            sql.execute("INSERT INTO ba_item_style VALUES(900,171,'已删',1.25)");
            sql.execute("INSERT INTO sm_role_permission VALUES(9,'check'),(9,'fabricBomEdit')");
            sql.execute("INSERT INTO sm_module_permission VALUES('baItem','check','check'),('baItem','fabricBomEdit','bom')");
            db.commit();
            assertThrows(IllegalStateException.class, () -> real.write(destination, "snapshot:orphan",
                    List.of(new ArchiveRow("product_style","INSERT",Map.of(),tombstone)), "7"));
            var version = new ArchiveRow("product_item_tech_version","INSERT",Map.of(),
                    Map.of("id","44","item_id","11","group_code","grade","approved_flag","1"));
            var rename = new ArchiveRow("product_item","UPDATE",edit,item.after());
            var deniedGrade = assertThrows(IllegalStateException.class, () -> real.write(destination, "grade-check",
                    List.of(rename,version), "7"));
            assertTrue(deniedGrade.getMessage().contains("partSizeCheck"), deniedGrade::getMessage);
            for (String field : List.of("images_approved_flag", "attachments_approved_flag")) {
                var approved = new LinkedHashMap<>(edit);
                approved.put(field, "1");
                var deny = assertThrows(IllegalStateException.class, () -> real.write(destination, field,
                        List.of(new ArchiveRow("product_item","UPDATE",edit,approved)), "7"));
                assertTrue(deny.getMessage().contains(field.startsWith("images") ? "pictureCheck" : "fileCheck"), deny::getMessage);
            }
            sql.execute("""
                    CREATE TABLE sm_user_mate_catgory(tenant_id INT,user_id INT,catgory_id INT,operable INT,queryable INT);
                    CREATE TABLE ba_mate_category(id INT,tenant_id INT,treeid VARCHAR,mate_type INT);
                    INSERT INTO ba_mate_category VALUES(701,171,'101',1);
                    CREATE TABLE ba_mate(id INT,tenant_id INT,category_id INT,weight DECIMAL(10,4),element VARCHAR);
                    INSERT INTO ba_mate VALUES(702,171,701,999,'当前');
                    INSERT INTO archive_sync_link VALUES(600,'DIPLUS','di_plus','171','material_item','70','702');
                    CREATE SEQUENCE ba_item_mate START WITH 800;
                    CREATE TABLE ba_item_mate(id INT PRIMARY KEY,tenant_id INT,item_id INT,mate_id INT,mate_type INT,
                        weight DECIMAL(10,4),element VARCHAR,modify_user_id INT,create_user_id INT,confirm_state INT,state INT,check_time VARCHAR);
                    """);
            db.commit();
            var usage = Map.<String,Object>of("id","71","item_id","11","material_id","70","snapshot",
                    Map.of("gramWeight","88.125","composition","原始"),"deleted","0");
            real.write(destination, "usage-1", List.of(new ArchiveRow("product_item_material","INSERT",Map.of(),usage)), "7");
            var audited = new LinkedHashMap<>(usage);
            audited.put("approved_at","2026-12-01 12:00:00");
            var rejected = assertThrows(IllegalStateException.class, () -> real.write(destination, "usage-2",
                    List.of(rename,new ArchiveRow("product_item_material","INSERT",Map.of(),audited)), "7"));
            assertTrue(rejected.getMessage().contains("fabricBomCheck"), rejected::getMessage);
            try (ResultSet result = sql.executeQuery("SELECT i.name,m.weight,m.element FROM ba_item i JOIN ba_item_mate m ON m.item_id=i.id")) {
                assertTrue(result.next());
                assertEquals("短夹克", result.getString(1));
                assertEquals("88.1250", result.getString(2));
                assertEquals("原始", result.getString(3));
                assertFalse(result.next());
            }
            var stale = new LinkedHashMap<>(usage);
            stale.put("snapshot", Map.of("gramWeight","91","composition","不一致"));
            var lost = assertThrows(IllegalStateException.class, () -> real.write(destination, "usage-3",
                    List.of(new ArchiveRow("product_item_material","UPDATE",stale,usage)), "7"));
            assertTrue(lost.getMessage().contains("ba_item_mate.weight"), lost::getMessage);
            sql.execute("""
                    ALTER TABLE ba_item ADD brands VARCHAR;
                    ALTER TABLE ba_item ADD brand_codes VARCHAR;
                    ALTER TABLE ba_item ADD brand_item_codes VARCHAR;
                    ALTER TABLE ba_sku ADD brand VARCHAR;
                    ALTER TABLE ba_sku ADD brand_code VARCHAR;
                    ALTER SEQUENCE ba_sku RESTART WITH 801;
                    CREATE TABLE sm_user_brand(tenant_id INT,user_id INT,brand INT,operable INT,queryable INT);
                    CREATE TABLE ba_brand(id INT,tenant_id INT,code VARCHAR,name VARCHAR);
                    CREATE TABLE ba_item_brand(id INT,tenant_id INT,item_id INT,brand_id INT,brand_item_code VARCHAR,modify_user_id INT);
                    INSERT INTO ba_brand VALUES(91,171,'DD','迪迪');
                    INSERT INTO ba_item_brand VALUES(92,171,101,91,NULL,7);
                    INSERT INTO archive_sync_link VALUES(601,'DIPLUS','di_plus','171','product_item_brand','93','92');
                    """);
            db.commit();
            var branded = new LinkedHashMap<>(sku.after());
            branded.put("id","94");
            branded.put("barcode","000B");
            branded.put("item_brand_id","93");
            branded.put("brand_item_code","DD001");
            real.write(destination, "brand-1", List.of(new ArchiveRow("product_sku","INSERT",Map.of(),branded)), "7");
            var conflict = new LinkedHashMap<>(branded);
            conflict.put("id","95");
            conflict.put("barcode","000C");
            conflict.put("brand_item_code","DD002");
            var brandError = assertThrows(IllegalStateException.class, () -> real.write(destination, "brand-2",
                    List.of(new ArchiveRow("product_sku","INSERT",Map.of(),conflict)), "7"));
            assertTrue(brandError.getMessage().contains("品牌款号"), brandError::getMessage);
            try (ResultSet result = sql.executeQuery("SELECT i.brand_item_codes,b.brand_item_code FROM ba_item i JOIN ba_item_brand b ON b.item_id=i.id")) {
                assertTrue(result.next());
                assertEquals("DD001", result.getString(1));
                assertEquals("DD001", result.getString(2));
            }
            var corrected = new LinkedHashMap<>(branded);
            corrected.put("brand_item_code","DD003");
            var single = new ArchiveRow("product_sku","UPDATE",branded,corrected);
            sql.execute("INSERT INTO sm_user_brand VALUES(171,7,91,0,1)");
            db.commit();
            var scopeDenied = assertThrows(IllegalStateException.class,
                    () -> real.write(destination, "brand-change", List.of(single), "7"));
            assertTrue(scopeDenied.getMessage().contains("brand"), scopeDenied::getMessage);
            try (ResultSet result = sql.executeQuery("SELECT brand_item_code FROM ba_item_brand WHERE NOT EXISTS"
                    + " (SELECT 1 FROM archive_sync_receipt WHERE event_key='brand-change')")) {
                assertTrue(result.next());
                assertEquals("DD001", result.getString(1));
            }
            sql.execute("UPDATE sm_user_brand SET operable=1 WHERE brand=91");
            db.commit();
            real.write(destination, "brand-change", List.of(single), "7");
            real.write(destination, "brand-change", List.of(single), "7");
            var shared = new LinkedHashMap<>(conflict);
            shared.put("brand_item_code","DD003");
            real.write(destination, "brand-add", List.of(new ArchiveRow("product_sku","INSERT",Map.of(),shared)), "7");
            var a = new ArchiveRow("product_sku","UPDATE",corrected,branded);
            var b = new ArchiveRow("product_sku","UPDATE",shared,conflict);
            var partial = assertThrows(IllegalStateException.class,
                    () -> real.write(destination, "brand-partial", List.of(a), "7"));
            assertTrue(partial.getMessage().contains("共享规格"), partial::getMessage);
            var disagree = assertThrows(IllegalStateException.class,
                    () -> real.write(destination, "brand-disagree", List.of(a,b), "7"));
            assertTrue(disagree.getMessage().contains("品牌款号不一致"), disagree::getMessage);
            var both = new LinkedHashMap<>(shared);
            both.put("brand_item_code","DD001");
            real.write(destination, "brand-agree", List.of(a,new ArchiveRow("product_sku","UPDATE",shared,both)), "7");
            try (ResultSet result = sql.executeQuery("SELECT i.brand_item_codes,b.brand_item_code FROM ba_item i"
                    + " JOIN ba_item_brand b ON b.item_id=i.id WHERE NOT EXISTS"
                    + " (SELECT 1 FROM archive_sync_receipt WHERE event_key IN ('brand-partial','brand-disagree'))")) {
                assertTrue(result.next());
                assertEquals("DD001", result.getString(1));
                assertEquals("DD001", result.getString(2));
            }
            src.execute("CREATE TABLE partner_archive(id INT,archive_type INT,deleted INT)");
            src.execute("INSERT INTO partner_archive VALUES(43,2,0)");
            sql.execute("""
                    ALTER TABLE ba_item ADD customer_id INT;
                    ALTER TABLE ba_item ADD customer_ids VARCHAR;
                    ALTER TABLE ba_item ADD customer_item VARCHAR;
                    ALTER TABLE ba_item ADD customer_item_name VARCHAR;
                    ALTER TABLE ba_item ADD factory_id VARCHAR;
                    ALTER TABLE ba_item ADD factory_item_code VARCHAR;
                    UPDATE ba_item SET customer_id=901,customer_item='B1',factory_id='902',factory_item_code='C2' WHERE id=101;
                    CREATE TABLE ba_customer(id INT,tenant_id INT);
                    INSERT INTO ba_customer VALUES(901,171);
                    CREATE TABLE ba_depot(id INT,tenant_id INT,is_outer INT);
                    INSERT INTO ba_depot VALUES(902,171,1);
                    CREATE TABLE sm_user_customer(tenant_id INT,user_id INT,customer_id INT,operable INT,queryable INT);
                    CREATE TABLE sm_user_depot(tenant_id INT,user_id INT,depot_id INT,operable INT,queryable INT,type INT,bill_type VARCHAR);
                    INSERT INTO archive_sync_link VALUES(610,'DIPLUS','di_plus','171','customer_archive','42','901'),
                        (611,'DIPLUS','di_plus','171','partner_archive','43','902'),
                        (612,'DIPLUS','di_plus','171','product_item_customer','51','101:901'),
                        (613,'DIPLUS','di_plus','171','product_item_factory','52','101:902');
                    """);
            db.commit();
            var customerLine = new ArchiveRow("product_item_customer","INSERT",Map.of(),Map.of("id","51","item_id","11",
                    "customer_id","42","primary_flag","1","customer_item_code","B1","deleted","0"));
            var factoryLine = new ArchiveRow("product_item_factory","INSERT",Map.of(),Map.of("id","52","item_id","11",
                    "factory_id","43","factory_item_code","C2","deleted","0"));
            var aggregate = List.of(existing,customerLine,factoryLine,
                    new ArchiveRow("product_item_material","INSERT",Map.of(),usage),
                    new ArchiveRow("product_item_tech_line","INSERT",Map.of(),fitting));
            real.write(destination, "snapshot:whole", aggregate, "7");
            real.write(destination, "snapshot:whole-next", aggregate, "7");
            sql.execute("UPDATE ba_item SET factory_item_code='C3' WHERE id=101");
            db.commit();
            var mismatchFactory = assertThrows(IllegalStateException.class,
                    () -> real.write(destination, "snapshot:whole-bad", aggregate, "7"));
            assertTrue(mismatchFactory.getMessage().contains("工厂款号"), mismatchFactory::getMessage);
            sql.execute("UPDATE ba_item SET factory_id='',factory_item_code=NULL WHERE id=101");
            db.commit();
            var deletedFactory = new LinkedHashMap<>(factoryLine.after());
            deletedFactory.put("deleted","1");
            real.write(destination, "snapshot:factory-gone", List.of(
                    new ArchiveRow("product_item_factory","INSERT",Map.of(),deletedFactory)), "7");
            // 两个来源最终都是同一规格的价格行；只验证落库后的行事件，不构造报价业务单。
            sql.execute("""
                    ALTER TABLE ba_sku ADD out_price DECIMAL(10,4);
                    ALTER TABLE ba_sku ADD cost_price DECIMAL(10,4);
                    ALTER TABLE ba_sku ADD modify_time TIMESTAMP;
                    ALTER TABLE ba_sku ADD modify_name VARCHAR;
                    ALTER TABLE sm_user ADD code VARCHAR;
                    ALTER TABLE sm_user ADD name VARCHAR;
                    CREATE TABLE sm_parameter_value(tenant_id INT,module_code VARCHAR,code VARCHAR,`value` VARCHAR);
                    CREATE TABLE sm_role_price(role_id INT,price_type INT);
                    INSERT INTO sm_role_permission VALUES(9,'displayPriceAmount'),(9,'costPriceEdit');
                    INSERT INTO sm_module_permission VALUES('baItem','displayPriceAmount','viewCost'),('baItem','costPriceEdit','cost');
                    """);
            db.commit();
            var initial = new LinkedHashMap<>(sku.after());
            initial.put("out_price", null);
            initial.put("cost_price", null);
            var refreshed = new LinkedHashMap<>(initial);
            refreshed.putAll(Map.of("tag_price","101.0001","out_price","71.1234","cost_price","40.0000"));
            var quoted = new LinkedHashMap<>(refreshed);
            quoted.putAll(Map.of("tag_price","102.0002","out_price","75.1234","cost_price","41.0001"));
            var refresh = List.of(new ArchiveRow("product_sku","UPDATE",initial,refreshed));
            var quote = List.of(new ArchiveRow("product_sku","UPDATE",refreshed,quoted));
            real.write(destination, "refresh", refresh, "7");
            real.write(destination, "quote", quote, "7");
            real.write(destination, "refresh", refresh, "7");
            try (var result = sql.executeQuery("SELECT tag_price,out_price,cost_price FROM ba_sku WHERE id=201")) {
                assertTrue(result.next());
                for (var key : List.of("tag_price","out_price","cost_price")) assertEquals(quoted.get(key), result.getString(key));
            }
        }
    }

    /** 独立 BANK 须使用已核实的专用分类；版单及无真实动作的已审资料不能写入。 */
    @Test
    void bankRequiresRealActionsAndExplicitCategory() throws Exception {
        var fields = new LinkedHashMap<String, Object>(Map.of("id", "45", "kind", "BANK", "name", "领口",
                "category", "领口分类", "approved", "1", "actions", "[]", "deleted", "0"));
        ArchiveRow row = new ArchiveRow("product_pattern", "INSERT", Map.of(), fields);
        assertThrows(IllegalStateException.class, () -> writer.write(target, "bank", List.of(row), "7"));
        fields.put("kind", "PATTERN");
        fields.put("approved", "0");
        assertThrows(IllegalStateException.class, () -> writer.write(target, "pattern", List.of(row), "7"));
        fields.put("kind", "BANK");
        empty("SELECT local_key FROM archive_sync_link");
        assertThrows(IllegalStateException.class, () -> writer.write(target, "draft", List.of(row), "7"));
        verify(target, times(3)).rollback();
        PreparedStatement mapping = query(target, "SELECT local_key FROM archive_sync_link", "82");
        query(target, "SELECT id FROM ba_craft_catgory", "82");
        PreparedStatement bank = insertion("ba_craft_bank ");
        when(bank.getGeneratedKeys()).thenAnswer(call -> row("810"));
        PreparedStatement link = mock(PreparedStatement.class);
        when(target.prepareStatement(startsWith("INSERT INTO archive_sync_link"))).thenReturn(link);
        when(link.executeUpdate()).thenReturn(1);
        readBack(Map.of("catgory_id", "82", "state", "0", "wp_name", "领口"));
        writer.write(target, "draft", List.of(row), "7");
        verify(mapping).setString(1, "product_pattern_category");
        verify(mapping).setString(2, "领口分类");
        verify(bank).setString(anyInt(), eq("82"));
        verify(link).setString(3, "810");
        verify(target).commit();
    }

    /** 款式风格按小时保留两位；无法精确转换时不舍入。 */
    @Test
    void styleHoursAreExact() throws Exception {
        var fields = new LinkedHashMap<String, Object>(Map.of("id", "15", "name", "风衣",
                "work_minutes", "1", "deleted", "0"));
        ArchiveRow row = new ArchiveRow("product_style", "INSERT", Map.of(), fields);
        assertThrows(ArithmeticException.class, () -> writer.write(target, "style", List.of(row), "7"));
        verify(target).rollback();
        fields.put("work_minutes", "90");
        query(target, "SELECT nextval('ba_item_style')", "900");
        PreparedStatement style = insertion("ba_item_style ");
        PreparedStatement link = mock(PreparedStatement.class);
        when(target.prepareStatement(startsWith("INSERT INTO archive_sync_link"))).thenReturn(link);
        when(link.executeUpdate()).thenReturn(1);
        readBack(Map.of("name", "风衣", "work_hours", "1.50"));
        writer.write(target, "style", List.of(row), "7");
        verify(style).setString(anyInt(), eq("1.50"));
        verify(target).commit();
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
