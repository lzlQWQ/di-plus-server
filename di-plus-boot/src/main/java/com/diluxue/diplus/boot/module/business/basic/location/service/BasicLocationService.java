package com.diluxue.diplus.boot.module.business.basic.location.service;

import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.boot.module.business.basic.location.domain.dto.BasicLocationAddDTO;
import com.diluxue.diplus.boot.module.business.basic.location.domain.dto.BasicLocationUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.location.domain.dto.query.BasicLocationQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.location.domain.entity.BasicLocationEntity;
import com.diluxue.diplus.boot.module.business.basic.location.domain.vo.BasicLocationVO;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;

/**
 * 库位档案事务与查询边界。
 * @author lzl
 */
public interface BasicLocationService {

    /**
     * 分页查询直属库位。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param query 本次筛选与用途
     * @return 授权范围内的处理结果
     */
    PageResult<BasicLocationVO> queryPage(BasicLocationQueryDTO query);

    /**
     * 查询库位详情。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param id 记录标识
     * @return 授权范围内的处理结果
     */
    BasicLocationVO queryDetail(Long id);

    /**
     * 新建库位。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param input 本次提交的定位或业务字段
     * @return 用于事务内引用及审计的真实主键
     */
    Long create(BasicLocationAddDTO input);

    /**
     * 修改库位。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param input 本次提交的定位或业务字段
     */
    void update(BasicLocationUpdateDTO input);

    /**
     * 移动库位。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param input 本次提交的定位或业务字段
     */
    void move(BasicLocationUpdateDTO input);

    /**
     * 批量启停库位。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param input 本次提交的定位或业务字段
     */
    void updateStatus(BasicLocationUpdateDTO input);

    /**
     * 批量设置空箱。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param input 本次提交的定位或业务字段
     */
    void updateEmptyBox(BasicLocationUpdateDTO input);

    /**
     * 删除库位。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param input 本次提交的定位或业务字段
     */
    void delete(BasicLocationUpdateDTO input);

    /**
     * 导出库位。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param query 本次筛选与用途
     * @param response 下载响应
     */
    void export(BasicLocationQueryDTO query, HttpServletResponse response) throws IOException;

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
    void saveImported(List<BasicLocationEntity> rows);

    /**
     * 按预检结果新建并记录真实审计主键。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param row 已锁定并校验的目标
     * @return 新建主键
     */
    Long insertPrepared(BasicLocationEntity row);

    /**
     * 按已锁定版本写入单条变更。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param row 已锁定并校验的目标
     */
    void updatePrepared(BasicLocationEntity row);

    /**
     * 解除本库位关系并逐项记录删除审计。执行流程：核实权限和参数 -> 按当前范围处理，失败交由统一异常处理。
     * @param row 已锁定并校验的目标
     */
    void deletePrepared(BasicLocationEntity row);
}
