package com.diluxue.diplus.base.module.support.table;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.module.support.table.domain.TableColumnEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 表格自定义列（前端用户自定义表格列，并保存到数据库里）
 *
 * @author lzl
 * @date 2026-08-19
 */
@Mapper
public interface TableColumnDao extends BaseMapper<TableColumnEntity> {

    TableColumnEntity selectByUserIdAndTableId(@Param("userId") Long userId, @Param("userType") Integer userType, @Param("tableId") Integer tableId);

    void deleteTableColumn(@Param("userId") Long userId, @Param("userType") Integer userType, @Param("tableId") Integer tableId);

    /**
     * 按用户与表格唯一键写入自定义列；已逻辑删除的设置恢复为有效状态。
     *
     * 执行流程：尝试插入用户表格设置 -> 唯一键冲突时覆盖列配置并恢复删除标记 -> 返回数据库影响结果。
     *
     * @param tableColumnEntity 待新增或恢复的表格列配置
     */
    void insertOrRestore(TableColumnEntity tableColumnEntity);
}
