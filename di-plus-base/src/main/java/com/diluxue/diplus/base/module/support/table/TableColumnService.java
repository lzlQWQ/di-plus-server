package com.diluxue.diplus.base.module.support.table;

import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.util.JsonUtil;
import com.diluxue.diplus.base.module.support.table.domain.TableColumnEntity;
import com.diluxue.diplus.base.module.support.table.domain.dto.TableColumnUpdateDTO;
import org.apache.commons.collections4.CollectionUtils;

/**
 * 表格自定义列（前端用户自定义表格列，并保存到数据库里）
 *
 * @author lzl
 * @date 2026-08-19
 */
public interface TableColumnService extends IService<TableColumnEntity> {

    String getTableColumns(RequestUser requestUser, Integer tableId);

    String updateTableColumns(RequestUser requestUser, TableColumnUpdateDTO updateDTO);

    String deleteTableColumn(RequestUser requestUser, Integer tableId);
}
