package com.diluxue.diplus.base.module.support.table.impl;

import jakarta.annotation.Resource;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.util.JsonUtil;
import com.diluxue.diplus.base.module.support.table.domain.TableColumnEntity;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.base.module.support.table.domain.dto.TableColumnUpdateDTO;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.stereotype.Service;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.module.support.table.TableColumnService;
import com.diluxue.diplus.base.module.support.table.TableColumnDao;

/**
 * 表格自定义列（前端用户自定义表格列，并保存到数据库里）
 *
 * @author lzl
 * @date 2026-08-19
 */
@Service
public class TableColumnServiceImpl extends ServiceImpl<TableColumnDao, TableColumnEntity> implements TableColumnService {
    @Resource
    private JsonUtil jsonUtil;

    /** 为手写表格列配置插入 SQL 生成符合工程配置的 Snowflake 主键。 */
    @Resource
    private SnowflakeIdGenerator snowflakeIdGenerator;

    /**
     * 获取 - 表格列
     *
     * @return
     */
    public String getTableColumns(RequestUser requestUser, Integer tableId) {
        TableColumnEntity tableColumnEntity = super.baseMapper.selectByUserIdAndTableId(requestUser.getUserId(), requestUser.getUserType().getValue(), tableId);
        return tableColumnEntity == null ? null : tableColumnEntity.getColumns();
    }

    /**
     * 更新当前用户指定表格的自定义列，并恢复此前逻辑删除的同一设置。
     *
     * 执行流程：校验列配置非空 -> 查询当前有效设置 -> 不存在时写入或恢复同一唯一键记录；存在时更新列配置 -> 返回空响应数据。
     *
     * @param requestUser 当前操作用户，用于限定设置归属
     * @param updateDTO 包含表格标识与列配置的更新参数
     * @return 固定返回空值，保持既有接口契约
     */
    public String updateTableColumns(RequestUser requestUser, TableColumnUpdateDTO updateDTO) {
        if (CollectionUtils.isEmpty(updateDTO.getColumnList())) {
            return null;
        }
        Integer tableId = updateDTO.getTableId();
        TableColumnEntity tableColumnEntity = super.baseMapper.selectByUserIdAndTableId(requestUser.getUserId(), requestUser.getUserType().getValue(), tableId);
        if (tableColumnEntity == null) {
            tableColumnEntity = new TableColumnEntity();
            tableColumnEntity.setTableId(tableId);
            tableColumnEntity.setUserId(requestUser.getUserId());
            tableColumnEntity.setUserType(requestUser.getUserType().getValue());

            tableColumnEntity.setColumns(jsonUtil.toJson(updateDTO.getColumnList()));
            // 为手写插入 SQL 显式生成主键，恢复旧设置时数据库忽略该新主键。
            tableColumnEntity.setId(snowflakeIdGenerator.nextLongId());
            // 按用户与表格唯一键写入设置，并恢复此前逻辑删除的同一设置。
            super.baseMapper.insertOrRestore(tableColumnEntity);
        } else {
            tableColumnEntity.setColumns(jsonUtil.toJson(updateDTO.getColumnList()));
            super.baseMapper.updateById(tableColumnEntity);
        }
        return null;
    }

    /**
     * 删除表格列
     *
     * @return
     */
    public String deleteTableColumn(RequestUser requestUser, Integer tableId) {
        super.baseMapper.deleteTableColumn(requestUser.getUserId(), requestUser.getUserType().getValue(), tableId);
        return null;
    }
}
