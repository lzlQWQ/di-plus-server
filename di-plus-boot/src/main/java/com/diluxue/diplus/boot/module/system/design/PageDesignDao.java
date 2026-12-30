package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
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
    List<Choice> staff(@Param("scope") com.diluxue.diplus.base.common.domain.ResolvedDataScope scope);
    List<Choice> dictionaries();
    List<Choice> choices(@Param("code") String code, @Param("lock") boolean lock);
    /**
     * 按当前行使用的人员主键和系统员工范围批量解析姓名。
     * @param scope 员工姓名的读取范围
     * @param ids 原档可见字段中的人员主键，非空
     * @return 仅在范围内且启用的员工姓名，不包含账号
     */
    List<Choice> referenceStaff(@Param("scope") ResolvedDataScope scope, @Param("ids") List<String> ids);
    /**
     * 按实际使用的选项主键批量解析字典显示名称。
     * @param ids 原档可见字段中的选项主键，非空
     * @return 有效选项及其所属字典编码，供原字段再次核对字典归属
     */
    List<Choice> referenceChoices(@Param("ids") List<String> ids);
    List<Cell> cells(@Param("resource") String resource, @Param("ids") Collection<Long> ids,
                     @Param("codes") Collection<String> codes);
    /**
     * 已授权来源按映射列汇总人员主键，供外发前与可见名单比较。主表字段和非选中分组读取全部涉及记录。
     * @param resource 已授权的来源单据类型
     * @param ids 已通过记录范围校验的单头主键
     * @param codes 映射到正文的动态人员列
     * @param selectedCodes 仅限选中行的人员列，无指定分组时为空
     * @param rows 业务回读已核对的明细行键
     * @return 去重后的人员主键；调用方必须在存在不可见人员时拒发整批，不输出主键
     */
    List<String> mappedPeople(@Param("resource") String resource, @Param("ids") Collection<Long> ids,
                              @Param("codes") Collection<String> codes, @Param("selectedCodes") Collection<String> selectedCodes,
                              @Param("rows") Collection<String> rows);
    boolean used(@Param("resource") String resource, @Param("code") String code, @Param("value") String value);
    int clear(@Param("resource") String resource, @Param("record") Long record, @Param("code") String code);
    int store(@Param("id") long id, @Param("resource") String resource, @Param("record") Long record,
              @Param("code") String code, @Param("position") int position,
              @Param("value") String value, @Param("user") Long user);
    record DetailInsert(Long id, Long rowId, String fieldCode, int position, String storedValue) {}
    /** 已授权的调整历史分批回读。行主键在多次申请间沿用，必须和申请主键一起定位。 */
    record SnapshotCell(Long recordId, Long rowId, String fieldCode, int position, String storedValue) {}
    List<SnapshotCell> snapshotCells(@Param("resource") String resource, @Param("parents") Collection<Long> parents,
                                     @Param("codes") Collection<String> codes);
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
