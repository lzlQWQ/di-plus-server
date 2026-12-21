package com.diluxue.diplus.base.module.support.changelog.dao;

import java.util.List;

import com.diluxue.diplus.base.module.support.changelog.domain.dto.query.ChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.changelog.domain.vo.ChangeLogVO;
import com.diluxue.diplus.base.module.support.changelog.domain.entity.ChangeLogEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Component;

/**
 * 系统更新日志 Dao
 *
 * @author lzl
 * @date 2026-08-19
 */

@Mapper
public interface ChangeLogDao extends BaseMapper<ChangeLogEntity> {

    /**
     * 分页 查询
     *
     */
    List<ChangeLogVO> queryPage(Page page, @Param("queryDTO") ChangeLogQueryDTO queryDTO);

    /**
     * 根据版本查询 ChangeLog
     *
     */
    ChangeLogEntity selectByVersion(@Param("version") String version);


    /**
     * 按版本唯一键写入更新日志；已逻辑删除的同版本记录恢复为有效状态并覆盖业务内容。
     *
     * 执行流程：尝试插入版本日志 -> 唯一键冲突时更新既有记录的业务字段与删除标记 -> 返回数据库影响结果。
     *
     * @param changeLogEntity 待新增或恢复的更新日志实体
     */
    void insertOrRestore(ChangeLogEntity changeLogEntity);

}
