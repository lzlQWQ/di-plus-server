package com.diluxue.diplus.boot.module.business.basic.warehouse.service;

import com.diluxue.diplus.base.module.support.excelimport.service.ExcelImportErrors;
import com.diluxue.diplus.boot.module.system.design.PageDesignDao.Choice;
import com.diluxue.diplus.boot.module.system.design.PageDesignService.Field;
import com.diluxue.diplus.boot.module.system.design.PageDesignService.Kind;
import com.diluxue.diplus.boot.module.system.design.PageDesignService.Visible;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** 动态值沿用整单导入格式与可见候选，不可绕过新建必填或通过内部 ID 选人。 */
class WarehouseRuleImportTest {
    private static final Visible NUMBER = new Visible(
            new Field("qty", "上限", Kind.NUMBER, null, "name", true, true, true, true, true),
            true, false, List.of());
    private static final Visible PEOPLE = new Visible(
            new Field("owner", "责任人", Kind.USERS, null, "name", true, true, true, false, true),
            true, false, List.of(new Choice("11", "甲", ""), new Choice("22", "乙", "")));

    @Test
    void multiplePeopleAndNumbersUseCommonDisplayRules() {
        var errors = new ExcelImportErrors(List.of("extensions"));
        var parsed = BasicWarehouseRuleImporter.parseDynamic("上限|0.0000001100\nowner|甲\\n乙",
                List.of(NUMBER, PEOPLE), 2, errors);
        assertTrue(errors.reasons(2).isEmpty());
        assertEquals(List.of("0.00000011"), parsed.get("qty"));
        assertEquals(List.of("11", "22"), parsed.get("owner"));
        assertEquals("甲\n乙", PageWorkbook.display(PEOPLE, parsed.get("owner")));
    }

    @Test
    void absentRequiredUnknownPersonDuplicateFieldAndRevokedColumnsAreRejected() {
        for (var text : List.of("", "qty|1\nowner|11", "qty|1\n上限|2", "qty|1\n已撤权|敏感值", "qty|非数字")) {
            var errors = new ExcelImportErrors(List.of("extensions"));
            BasicWarehouseRuleImporter.parseDynamic(text, List.of(NUMBER, PEOPLE), 4, errors);
            assertEquals(List.of("extensions"), errors.invalidFields(4));
            assertFalse(errors.reasons(4).toString().contains("敏感值"));
        }
    }
}
