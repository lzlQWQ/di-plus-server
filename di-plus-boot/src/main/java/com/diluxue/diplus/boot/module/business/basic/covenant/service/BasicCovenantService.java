package com.diluxue.diplus.boot.module.business.basic.covenant.service;

import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.basic.covenant.domain.vo.BasicCovenantExcelVO;
import java.util.List;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.basic.covenant.domain.dto.BasicCovenantAddDTO;
import com.diluxue.diplus.boot.module.business.basic.covenant.domain.dto.BasicCovenantUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.covenant.domain.dto.query.BasicCovenantQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.covenant.domain.entity.BasicCovenantEntity;
import com.diluxue.diplus.boot.module.business.basic.covenant.domain.vo.BasicCovenantVO;

/**
 * 合同条款档案服务契约。
 *
 * @author Codex
 * @since 2026/12/24
 */
public interface BasicCovenantService extends IService<BasicCovenantEntity> {

    /** 旧版预付款单仍可使用原条款，尚不依赖新的付款流程。 */
    String PREPAYMENT = "预付款单";

    /** 只允许三类外协根单使用合同，子单不能另设条款。 */
    List<String> DOCUMENT_TYPES = List.of(OrderKind.FABRIC_PURCHASE.title, OrderKind.ACCESSORY_PURCHASE.title,
            PREPAYMENT, CooperationKind.process.title, CooperationKind.buy.title, CooperationKind.material.title);

    /**
     * 执行流程：清理空白 -> 按原有编号换算，其他输入按中文单据名校验 -> 返回统一名称。
     *
     * @param raw 用户填写的名称或历史编号
     * @return 规范中文名称，空值及未知类型返回 null，由表单或导入统一提示
     */
    static String importType(String raw) {
        if (raw == null) return null;
        // 保持原来的四个编号，新增类型只接受名称，不按列表下标猜测历史值。
        String type = raw.strip();
        // 中文名称与导入模板共用同一个允许列表。
        return switch (type) {
            case "1" -> OrderKind.FABRIC_PURCHASE.title;
            case "2" -> OrderKind.ACCESSORY_PURCHASE.title;
            case "3" -> PREPAYMENT;
            case "4" -> CooperationKind.process.title;
            default -> DOCUMENT_TYPES.contains(type) ? type : null;
        };
    }

    /**
     * 分页查询合同条款档案。
     *
     * @param query 分页与筛选条件
     * @return 仅返回授权范围内的记录及其总数
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    PageResult<BasicCovenantVO> queryPage(BasicCovenantQueryDTO query);

    /**
     * 查询合同条款档案详情。
     *
     * @param id 待查询主键
     * @return 范围内的档案
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    BasicCovenantVO queryDetail(Long id);

    /**
     * 新增合同条款档案。
     *
     * @param input 新增资料
     * @return 新增的档案主键
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    String create(BasicCovenantAddDTO input);

    /**
     * 编辑合同条款档案。
     *
     * @param input 原版本及本次提交字段
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void update(BasicCovenantUpdateDTO input);

    /**
     * 删除合同条款档案。
     *
     * @param input 档案标识及原版本
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void delete(BasicCovenantUpdateDTO input);

    /**
     * 合同条款档案启停。
     *
     * @param input 档案标识、版本及目标停用状态
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void updateStatus(BasicCovenantUpdateDTO.Status input);

    /** 查询下拉选项，仅返回当前可见内容。 */
    List<SelectOptionVO> queryOptions();

    /** 返回供应商地址可选的合同类型与名称。 */
    SelectOptionVO queryReference(Long id);

    List<BasicCovenantExcelVO> exportRows(BasicCovenantQueryDTO query);

    void saveImported(List<BasicCovenantAddDTO> prepared);
}
