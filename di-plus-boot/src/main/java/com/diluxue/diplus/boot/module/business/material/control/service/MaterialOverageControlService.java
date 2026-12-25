package com.diluxue.diplus.boot.module.business.material.control.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.boot.module.business.material.control.domain.bo.MaterialOverageControlPreparedBO;
import com.diluxue.diplus.boot.module.business.material.control.domain.dto.MaterialOverageControlActionDTO;
import com.diluxue.diplus.boot.module.business.material.control.domain.dto.MaterialOverageControlBatchSaveDTO;
import com.diluxue.diplus.boot.module.business.material.control.domain.dto.query.MaterialOverageControlQueryDTO;
import com.diluxue.diplus.boot.module.business.material.control.domain.dto.query.MaterialOverageSupplierQueryDTO;
import com.diluxue.diplus.boot.module.business.material.control.domain.entity.MaterialOverageControlEntity;
import com.diluxue.diplus.boot.module.business.material.control.domain.vo.MaterialOverageControlExcelVO;
import com.diluxue.diplus.boot.module.business.material.control.domain.vo.MaterialOverageControlLogVO;
import com.diluxue.diplus.boot.module.business.material.control.domain.vo.MaterialOverageControlSupplierVO;
import com.diluxue.diplus.boot.module.business.material.control.domain.vo.MaterialOverageControlVO;

import java.util.List;

/**
 * 物料超数控制核心业务服务接口。
 *
 * <p>提供供应商侧分页列表、规则分页列表、REPEATABLE_READ 并发防重叠批量保存（仅增改）、
 * 独立带版本批量逻辑删除、单条/批量条件审核与撤消审核、15 列同步导入事务落库、
 * 受控跨页全量导出与单条变更记录查询。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
public interface MaterialOverageControlService extends IService<MaterialOverageControlEntity> {

    /**
     * 查询单条物料超数控制已保存记录，用于授权页面按钮。
     * @param id 主记录标识
     * @return 物料超数控制视图
     */
    MaterialOverageControlVO queryDetail(Long id);

    /**
     * 分页查询「供应商」模式下的左侧供应商摘要列表。
     *
     * @param query 分页与供应商编码/名称筛选参数
     * @return 供应商摘要分页结果
     */
    PageResult<MaterialOverageControlSupplierVO> querySupplierPage(MaterialOverageSupplierQueryDTO query);

    /**
     * 分页查询物料超数控制规则列表（按 201/202 数据范围与字段权保护受限面辅料行）。
     *
     * @param query 控制主体、物料维度、供应商、审核状态及表头筛选排序参数
     * @return 规则分页视图结果
     */
    PageResult<MaterialOverageControlVO> queryPage(MaterialOverageControlQueryDTO query);

    /**
     * 在 REPEATABLE_READ 事务内批量保存物料超数控制规则（仅新增与修改，不含删除）。
     *
     * @param input 维度上下文及待新增/修改规则行列表
     */
    void saveBatch(MaterialOverageControlBatchSaveDTO input);

    /**
     * 独立批量逻辑删除待审核规则（按 ID 升序锁行校验待审与版本，任一不符整批拒绝）。
     *
     * @param input 带版本号的目标规则定位列表
     */
    void delete(MaterialOverageControlActionDTO input);

    /**
     * 单条或批量审核待审核规则（锁行并执行带前置状态与版本的条件更新，任一不符整批拒绝）。
     *
     * @param input 带版本号的目标规则定位列表
     */
    void audit(MaterialOverageControlActionDTO input);

    /**
     * 单条或批量撤消审核已审核规则（锁行并执行带前置状态与版本的条件更新，任一不符整批拒绝）。
     *
     * @param input 带版本号的目标规则定位列表
     */
    void unaudit(MaterialOverageControlActionDTO input);

    /**
     * 在 REPEATABLE_READ 事务内整批保存经导入器校验通过的超数控制规则（仅新增、默认待审核）。
     *
     * @param prepared 校验并转换后的准备对象列表
     */
    void saveImported(List<MaterialOverageControlPreparedBO> prepared);

    /**
     * 按当前筛选排序查询跨页全量导出数据（上限 10,000 行，服务端枚举转中文并裁剪受限面辅料）。
     *
     * @param query 规则筛选与表头排序参数
     * @return 受控 Excel 导出视图列表
     */
    List<MaterialOverageControlExcelVO> queryExportData(MaterialOverageControlQueryDTO query);

    /**
     * 分页查询指定规则的受控变更摘要日志（强制绑定业务类型 202）。
     *
     * @param id    规则主键 ID
     * @param query 日志分页与筛选参数
     * @return 受控变更摘要日志分页结果
     */
    PageResult<MaterialOverageControlLogVO> queryLogs(Long id, DataChangeLogQueryDTO query);
}
