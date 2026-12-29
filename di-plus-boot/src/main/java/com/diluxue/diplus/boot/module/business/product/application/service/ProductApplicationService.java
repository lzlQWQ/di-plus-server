package com.diluxue.diplus.boot.module.business.product.application.service;

import com.diluxue.diplus.boot.module.business.product.application.domain.dto.ProductApplicationAddDTO;
import com.diluxue.diplus.boot.module.business.product.application.domain.dto.ProductApplicationUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.application.domain.dto.query.ProductApplicationQueryDTO;
import com.diluxue.diplus.boot.module.business.product.application.domain.vo.ProductApplicationVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductBatchDTO;
import com.diluxue.diplus.base.common.domain.PageResult;
import java.util.List;

/**
 * 独立保存申请并按当前用户的款号权限生成主档。
 * @author Codex
 * @since 2026/12/29
 */
public interface ProductApplicationService {

    /**
     * 查询款号申请。越权、状态或版本不符时抛业务异常。
     * @param input 本次查询款号申请的受控参数
     * @return 查询款号申请结果
     */
    PageResult<ProductApplicationVO> queryPage(ProductApplicationQueryDTO input);

    /**
     * 读取款号申请。越权、状态或版本不符时抛业务异常。
     * @param id 本次读取款号申请的受控参数
     * @return 读取款号申请结果
     */
    ProductApplicationVO queryDetail(Long id);

    /**
     * 提交款号申请。越权、状态或版本不符时抛业务异常。
     * @param input 本次提交款号申请的受控参数
     * @return 提交款号申请结果
     */
    String create(ProductApplicationAddDTO input);

    /**
     * 修改或重新提交申请。越权、状态或版本不符时抛业务异常。
     * @param input 本次修改或重新提交申请的受控参数
     */
    void update(ProductApplicationUpdateDTO input);

    /**
     * 撤回款号申请。越权、状态或版本不符时抛业务异常。
     * @param input 本次撤回款号申请的受控参数
     */
    void withdraw(ProductBatchDTO.Row input);

    /**
     * 删除已撤回申请。越权、状态或版本不符时抛业务异常。
     * @param input 本次删除已撤回申请的受控参数
     */
    void delete(ProductBatchDTO.Row input);

    /**
     * 生成款号。越权、状态或版本不符时抛业务异常。
     * @param input 本次生成款号的受控参数
     * @return 生成款号结果
     */
    List<String> generate(ProductBatchDTO input);

    /**
     * 事务内转款。越权、状态或版本不符时抛业务异常。
     * @param input 本次事务内转款的受控参数
     * @param categoryId 生成时选定的款号分类
     * @return 事务内转款结果
     */
    String generateOne(ProductBatchDTO.Row input,Long categoryId);

    /**
     * 在款号送审或撤回事务内维护唯一报价关联，缺权、状态冲突或计价失败时抛业务异常。
     * @param id 原申请主键
     * @param itemId 已锁定并完成状态更新的款号
     * @param customerId 本次核对通过的关联客户
     * @param submit 送审时新建草稿，撤回时仅解除已作废报价
     */
    void linkQuotation(Long id, Long itemId, Long customerId, boolean submit);
}
