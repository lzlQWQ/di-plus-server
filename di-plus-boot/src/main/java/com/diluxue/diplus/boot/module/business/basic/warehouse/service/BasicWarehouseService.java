package com.diluxue.diplus.boot.module.business.basic.warehouse.service;

import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.dto.BasicWarehouseAddDTO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.dto.BasicWarehouseUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.dto.query.BasicWarehouseQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.vo.BasicWarehouseVO;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;

/**
 * 仓库档案事务与查询边界。
 * @author lzl
 */
public interface BasicWarehouseService {

    /**
     * 查询仓库树或按用途选仓。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param query 本次筛选与用途
     * @return 授权范围内的处理结果
     */
    List<BasicWarehouseVO> queryTree(BasicWarehouseQueryDTO query);

    /**
     * 查询仓库详情。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param id 记录标识
     * @return 授权范围内的处理结果
     */
    BasicWarehouseVO queryDetail(Long id);

    /**
     * 新建仓库。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param input 本次提交的定位或业务字段
     * @return 用于事务内引用及审计的真实主键
     */
    Long create(BasicWarehouseAddDTO input);

    /**
     * 客户保存事务已锁定根和客户并确认不存在关联仓时，按客户真实信息建立成品仓。
     * @param lockedCustomer 本次保存的已锁定客户
     * @return 新建成品仓的真实主键
     */
    Long create(CustomerArchiveEntity lockedCustomer);

    /**
     * 修改仓库。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param input 本次提交的定位或业务字段
     */
    void update(BasicWarehouseUpdateDTO input);

    /**
     * 移动仓库。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param input 本次提交的定位或业务字段
     */
    void move(BasicWarehouseUpdateDTO input);

    /**
     * 调换相邻仓库顺序。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param input 本次提交的定位或业务字段
     */
    void order(BasicWarehouseUpdateDTO input);

    /**
     * 删除仓库。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param input 本次提交的定位或业务字段
     */
    void delete(BasicWarehouseUpdateDTO input);

    /**
     * 导出仓库。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param query 本次筛选与用途
     * @param response 下载响应
     */
    void export(BasicWarehouseQueryDTO query, HttpServletResponse response) throws IOException;

    /**
     * 仅在新档案可见时返回主键。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param id 记录标识
     * @return 可见主键或空
     */
    Long visibleId(Long id);

    /**
     * 在一个事务中复核并写入全部导入行。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param rows 整批预检结果
     */
    void saveImported(List<BasicWarehouseEntity> rows);

    /**
     * 按预检结果新建并记录真实审计主键。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param row 已锁定并校验的目标
     * @return 新建主键
     */
    Long insertPrepared(BasicWarehouseEntity row);

    /**
     * 按已锁定版本写入单条变更。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param row 已锁定并校验的目标
     */
    void updatePrepared(BasicWarehouseEntity row);
}
