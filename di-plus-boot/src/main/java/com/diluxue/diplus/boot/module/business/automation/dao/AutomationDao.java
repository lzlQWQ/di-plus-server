package com.diluxue.diplus.boot.module.business.automation.dao;

import com.diluxue.diplus.boot.module.business.automation.domain.entity.AutomationEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 公司策略并发控制，仅维护安装时建立的一行。
 * @author Codex
 * @since 2026/12/28
 */
@Mapper
public interface AutomationDao {
    /** 业务事务共享读时阻止并发修改，管理端更新前持排他锁。 */
    AutomationEntity current(@Param("write") boolean write, @Param("share") boolean share);

    /** 带原版本写入 -> 由调用方核实受影响行数。 */
    int save(@Param("row") AutomationEntity row);
}
