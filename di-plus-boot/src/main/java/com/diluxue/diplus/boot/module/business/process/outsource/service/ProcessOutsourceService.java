package com.diluxue.diplus.boot.module.business.process.outsource.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.dto.ProcessOutsourceActionDTO;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.dto.ProcessOutsourceAddDTO;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.dto.ProcessOutsourceSwitchDTO;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.dto.ProcessOutsourceUpdateDTO;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.dto.query.ProcessOutsourceQueryDTO;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.entity.ProcessOutsourceEntity;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.vo.ProcessOutsourceExcelVO;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.vo.ProcessOutsourceLogVO;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.vo.ProcessOutsourceVO;

import java.util.List;

/**
 * 外发工序档案业务服务接口。
 *
 * <p>封装 3 类固定加工类型外发工序的分页查询、详情读取、新建/编辑事务写入、列表行内白名单快捷开关、
 * 批量删前加工厂引用拦截、全量受控导出、受控变更摘要日志及下拉选项查询能力。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
public interface ProcessOutsourceService extends IService<ProcessOutsourceEntity> {

    /**
     * 按加工类型、查询区条件、表头筛选与排序分页查询外发工序列表，并按字段查看权批量组装关联名称与明细。
     *
     * @param query 分页与筛选参数
     * @return 外发工序受控分页结果
     */
    PageResult<ProcessOutsourceVO> queryPage(ProcessOutsourceQueryDTO query);

    /**
     * 按主键查询单个未删除外发工序详情，按字段查看权补齐加工厂分类名称、有序工序组与工序明细及审计人姓名。
     *
     * @param id 外发工序主键 ID
     * @return 外发工序详情视图对象；不存在时抛出业务异常
     */
    ProcessOutsourceVO queryDetail(Long id);

    /**
     * 新建外发工序档案（留空自动发 OW 码并锁定，按加工类型执行交接点、特殊工艺及关联有效项校验）。
     *
     * @param input 经过字段权限过滤的新增请求参数
     * @return 新建外发工序雪花主键 ID
     */
    Long create(ProcessOutsourceAddDTO input);

    /**
     * 编辑外发工序档案（禁止修改加工类型与自动编码，锁行合并差异并保留历史已停用工序关联）。
     *
     * @param input 含主键、乐观锁版本号与变更字段的编辑请求参数
     */
    void update(ProcessOutsourceUpdateDTO input);

    /**
     * 切换列表行内白名单 4 项开关之一（带乐观锁、单字段修改权与加工类型边界校验）。
     *
     * @param input 含主键、版本号、目标白名单字段名与目标 0/1 取值的开关参数
     * @return 更新后的最新乐观锁版本号（无变化时返回原版本号）
     */
    Integer switchField(ProcessOutsourceSwitchDTO input);

    /**
     * 批量逻辑删除外发工序，事务锁内全量校验版本一致且未被任何有效加工厂引用，任一冲突整批拒绝。
     *
     * @param input 含目标定位与版本号列表的批量删除参数
     */
    void deleteBatch(ProcessOutsourceActionDTO input);

    /**
     * 按当前完整筛选条件与排序跨页全量查询待导出数据（上限 10,000 行，空集或超限抛业务异常）。
     *
     * @param query 外发工序筛选与表头排序参数
     * @return 服务端转换文字后的受控导出视图列表
     */
    List<ProcessOutsourceExcelVO> queryExport(ProcessOutsourceQueryDTO query);

    /**
     * 查询外发工序下拉选项（仅拼接当前账号有权查看的编码与名称，均无查看权时回退主键 ID）。
     *
     * @param outsourceType 可选加工类型（2/4/6）；为空时跨类型返回并在有权时拼接加工类型标签
     * @param onlyEnabled   是否仅返回启用态记录（默认 {@code true}）
     * @return 受控下拉选项列表
     */
    List<SelectOptionVO> queryOptions(Integer outsourceType, Boolean onlyEnabled);

    /**
     * 按加工类型、启用态及可选交接点集合查询外发工序下拉选项（交接点过滤另校验 {@code sendType} 查看权）。
     *
     * @param outsourceType  可选加工类型（2/4/6）
     * @param onlyEnabled    是否仅返回启用态记录（默认 {@code true}）
     * @param handoverPoints 可选交接点编码集合（1–6，与加工类型独立筛选不混用）
     * @return 受控下拉选项列表
     */
    List<SelectOptionVO> queryOptions(Integer outsourceType, Boolean onlyEnabled, List<Integer> handoverPoints);

    /**
     * 只读查询专管字典 {@code partner_factory_type} 启用项，供外发工序筛选与表单选择加工厂分类。
     *
     * @return 加工厂分类下拉选项列表；无 {@code processOutsource.factoryTypeId} 查看权时抛出无权异常
     */
    List<SelectOptionVO> queryFactoryTypeOptions();

    /**
     * 分页查询指定外发工序的受控变更摘要日志（强制绑定业务类型 405 与路径主键）。
     *
     * @param id    外发工序主键 ID
     * @param query 分页与日志筛选参数
     * @return 受控变更摘要日志分页结果
     */
    PageResult<ProcessOutsourceLogVO> queryLogs(Long id, DataChangeLogQueryDTO query);
}
