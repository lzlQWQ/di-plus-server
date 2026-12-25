package com.diluxue.diplus.boot.module.system.design;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.Collection;
import java.util.List;

/** 设计和扩展值分开持久化。所有查询仅接收已授权的资源与主键集合。 */
@Mapper
public interface PageDesignDao {
    record Page(String resource, int revision, String layout) {}
    record Choice(String id, String label, String code) {}
    record Cell(Long recordId, String fieldCode, String storedValue) {}
    record Event(Long id, String resource, String action, String target, String ids) {}

    List<Page> pages();
    Page current(@Param("resource") String resource);
    int publish(@Param("resource") String resource, @Param("revision") int revision,
                @Param("layout") String layout, @Param("user") Long user);
    List<String> usedFields(@Param("resource") String resource);
    String firstUsed(@Param("resource") String resource, @Param("codes") Collection<String> codes);
    void retireRoleFields(@Param("resource") String resource, @Param("codes") Collection<String> codes, @Param("user") Long user);
    void retireDirectFields(@Param("resource") String resource, @Param("codes") Collection<String> codes, @Param("user") Long user);
    List<Choice> dictionaries();
    List<Choice> choices(@Param("code") String code, @Param("lock") boolean lock);
    List<Cell> cells(@Param("resource") String resource, @Param("ids") Collection<Long> ids,
                     @Param("codes") Collection<String> codes);
    boolean used(@Param("resource") String resource, @Param("code") String code, @Param("value") String value);
    int clear(@Param("resource") String resource, @Param("record") Long record, @Param("code") String code);
    int store(@Param("id") long id, @Param("resource") String resource, @Param("record") Long record,
              @Param("code") String code, @Param("position") int position,
              @Param("value") String value, @Param("user") Long user);
    record DetailInsert(Long id, Long rowId, String fieldCode, int position, String storedValue) {}
    record DetailCell(Long rowId, String fieldCode, int position, String storedValue) {}
    List<DetailCell> detailCells(@Param("resource") String resource, @Param("parent") Long parent,
                                 @Param("codes") Collection<String> codes);
    int clearDetails(@Param("resource") String resource, @Param("parent") Long parent,
                     @Param("codes") Collection<String> codes);
    int insertDetails(@Param("resource") String resource, @Param("parent") Long parent,
                      @Param("values") List<DetailInsert> values, @Param("user") Long user);
    int enqueue(@Param("e") Event event, @Param("user") Long user);
    List<Event> pending();
    int transition(@Param("id") long id, @Param("before") String before, @Param("after") String after);
    int expire();
    List<java.util.Map<String,Object>> recent(@Param("resource") String resource);
}
