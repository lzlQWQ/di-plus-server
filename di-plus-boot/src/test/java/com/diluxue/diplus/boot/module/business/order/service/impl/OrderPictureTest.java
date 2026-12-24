package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** 三类单据共用图片约束，验证物理文件、变更顺序和隔离授权。
 * @author DiPlus
 * @since 2026/12/24
 */
class OrderPictureTest {
    @Test
    void pictureFieldsHaveSeparateCreateAndUpdateResources() {
        var access = MvcConfig.fieldAccess();
        for (var kind : List.of("fabricPurchase","accessoryPurchase","productionOrder")) {
            for (var field : List.of("attachmentIds","orderPictures","orderPictureNotes","orderPictureSort")) {
                assertTrue(access.definition(kind,field).editable());
                assertTrue(access.definition(kind + "Create",field).editable());
            }
        }
    }

    @Test
    void retainedNotesAndHiddenOrderFollowFileIds() {
        var old = new TradeOrderEntity();
        old.setOrderPictures(List.of("3","7","9"));
        old.setOrderPictureNotes(List.of("前","后","侧"));
        old.setOrderPictureSort(List.of("9","7","3"));
        var row = new TradeOrderEntity();
        row.setOrderPictures(List.of("3","9","11"));
        TradeOrderServiceImpl.alignPictures(row,old,false,false);
        assertEquals(List.of("前","侧",""),row.getOrderPictureNotes());
        assertEquals(List.of("9","3","11"),row.getOrderPictureSort());
        assertEquals(List.of("3","7","9"),old.getOrderPictures());
    }

    @Test
    void invalidFileIdsAndMappingsAreRejected() {
        var row = new TradeOrderEntity();
        for (var input : List.of(List.of("0"),List.of("1","1"),List.of("9223372036854775808"),List.of("01"))) {
            row.setOrderPictures(input);
            assertThrows(BusinessException.class,()->TradeOrderServiceImpl.alignPictures(row,null,false,false));
        }
        row.setOrderPictures(List.of("10","20"));
        row.setOrderPictureSort(List.of("10","30"));
        assertThrows(BusinessException.class,()->TradeOrderServiceImpl.alignPictures(row,null,false,true));
        row.setOrderPictureNotes(List.of("单行错位"));
        assertThrows(BusinessException.class,()->TradeOrderServiceImpl.alignPictures(row,null,true,false));
        var old = new TradeOrderEntity();
        old.setOrderPictures(List.of("20","10"));
        assertThrows(BusinessException.class,()->TradeOrderServiceImpl.alignPictures(row,old,false,false));
    }

    @Test
    void pictureMimeCheckExcludesPrivateBusinessFolders() {
        var file = new FileVO();
        file.setFolderType(1);
        file.setFileType("JPG");
        assertTrue(TradeOrderServiceImpl.imageFile(file));
        file.setFolderType(13);
        assertFalse(TradeOrderServiceImpl.imageFile(file));
        file.setFolderType(1);
        file.setFileType("pdf");
        assertFalse(TradeOrderServiceImpl.imageFile(file));
    }
}
