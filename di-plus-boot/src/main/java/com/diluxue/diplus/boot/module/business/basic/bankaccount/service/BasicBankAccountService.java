package com.diluxue.diplus.boot.module.business.basic.bankaccount.service;

import com.diluxue.diplus.boot.module.business.basic.bankaccount.domain.vo.BasicBankAccountExcelVO;
import java.util.List;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.domain.dto.BasicBankAccountAddDTO;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.domain.dto.BasicBankAccountUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.domain.dto.query.BasicBankAccountQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.domain.entity.BasicBankAccountEntity;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.domain.vo.BasicBankAccountVO;

/**
 * 银行账号档案服务契约。
 *
 * @author Codex
 * @since 2026/12/24
 */
public interface BasicBankAccountService extends IService<BasicBankAccountEntity> {

    /**
     * 分页查询银行账号档案。
     *
     * @param query 分页与筛选条件
     * @return 仅返回授权范围内的记录及其总数
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    PageResult<BasicBankAccountVO> queryPage(BasicBankAccountQueryDTO query);

    /**
     * 查询银行账号档案详情。
     *
     * @param id 待查询主键
     * @return 范围内的档案
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    BasicBankAccountVO queryDetail(Long id);

    /**
     * 新增银行账号档案。
     *
     * @param input 新增资料
     * @return 新增的档案主键
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    String create(BasicBankAccountAddDTO input);

    /**
     * 编辑银行账号档案。
     *
     * @param input 原版本及本次提交字段
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void update(BasicBankAccountUpdateDTO input);

    /**
     * 删除银行账号档案。
     *
     * @param input 档案标识及原版本
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void delete(BasicBankAccountUpdateDTO input);

    /**
     * 银行账号档案启停。
     *
     * @param input 档案标识、版本及目标停用状态
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void updateStatus(BasicBankAccountUpdateDTO.Status input);

    /** 查询下拉选项，仅返回当前可见内容。 */
    List<SelectOptionVO> queryOptions();

    List<BasicBankAccountExcelVO> exportRows(BasicBankAccountQueryDTO query);

    void saveImported(List<BasicBankAccountAddDTO> prepared);
}
