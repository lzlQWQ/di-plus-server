package com.diluxue.diplus.boot.module.business.basic.currency.service;

import com.diluxue.diplus.boot.module.business.basic.currency.domain.vo.BasicCurrencyExcelVO;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.dto.BasicCurrencyAddDTO;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.dto.BasicCurrencyUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.dto.query.BasicCurrencyQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.entity.BasicCurrencyEntity;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.vo.BasicCurrencyVO;

/**
 * 币种档案服务契约。
 *
 * @author Codex
 * @since 2026/12/23
 */
public interface BasicCurrencyService extends IService<BasicCurrencyEntity> {

    /**
     * 分页查询币种档案。
     *
     * @param query 分页与筛选条件
     * @return 仅返回授权范围内的记录及其总数
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    PageResult<BasicCurrencyVO> queryPage(BasicCurrencyQueryDTO query);

    /**
     * 查询币种档案详情。
     *
     * @param id 待查询主键
     * @return 范围内的档案
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    BasicCurrencyVO queryDetail(Long id);

    /**
     * 新增币种档案。
     *
     * @param input 新增资料
     * @return 新增的档案主键
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    String create(BasicCurrencyAddDTO input);

    /**
     * 编辑币种档案。
     *
     * @param input 原版本及本次提交字段
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void update(BasicCurrencyUpdateDTO input);

    /**
     * 删除币种档案。
     *
     * @param input 档案标识及原版本
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void delete(BasicCurrencyUpdateDTO input);

    /** 查询下拉选项，仅返回当前可见内容。 */
    List<SelectOptionVO> queryOptions();

    /** 根据查询与字段权批量读取关联标签，回显历史记录不受生效日期限制。 */
    java.util.Map<Long, String> referenceLabels(java.util.Set<Long> ids);

    /** 公司变更关联前加共享锁并复核来源授权及有效期。 */
    void verifyReference(Long id);

    /** 选中的版本固定在预览时，过期后必须重新确认。 */
    record Source(String id, Integer version) {}
    /**
     * 当月复制逐行结果。手工预览仅使用已按主键和版本复核的原汇率定位来源动态列。
     *
     * @param sourceId 页面预览中原币种档案的主键，非新建的当期记录，其他入口不返回
     */
    record MonthResult(String code, String beginDate, String endDate, boolean ready, String message,
                       @Schema(hidden = true) @JsonInclude(JsonInclude.Include.NON_NULL) String sourceId) {}

    List<MonthResult> copyMonth(List<Source> sources, boolean preview);
    List<MonthResult> carryForward(java.time.YearMonth month);
    String insertPeriod(BasicCurrencyEntity period);
    void unsetDefault(BasicCurrencyEntity previous);
    List<SelectOptionVO> standards();
    BasicCurrencyVO defaultCurrency();

    List<BasicCurrencyExcelVO> exportRows(BasicCurrencyQueryDTO query);

    List<BasicCurrencyVO> effectiveRates();

    List<SelectOptionVO> importOptions();
}
