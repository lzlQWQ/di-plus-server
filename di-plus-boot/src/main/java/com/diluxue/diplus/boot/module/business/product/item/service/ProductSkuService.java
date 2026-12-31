package com.diluxue.diplus.boot.module.business.product.item.service;

import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductBarcodeAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductBarcodeUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductPriceAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductPriceUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.query.ProductSkuQueryDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductBarcodeExcelVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductBarcodeVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductPriceExcelVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductPriceVO;
import java.util.List;
import java.util.Map;
import java.math.BigDecimal;

/**
 * 款内规格的独立页面操作，在原款号聚合内复用现有版本、套装和状态校验。
 *
 * @author Codex
 * @since 2026/12/28
 */
public interface ProductSkuService {

    /** 授权报价服务锁单后生成的内部定价指令。 */
    record QuotedPrice(Long skuId, Integer version, String color, String size, BigDecimal price, boolean replace) {}

    /** 逐规格复核权限、版本与款色码，按款记录变更前后值。 */
    void applyQuotedPrices(Long itemId, List<QuotedPrice> prices);

    /**
     * 将原建端的规格调价应用到已经核对的本地规格，保留未改动的金额和有效期。
     * @param itemId 已按对照解析的本地款号主键
     * @param id 已按对照解析的本地规格主键
     * @param before 来源变更前的各项金额原文
     * @param after 与原值同名的变动金额，显式空值用于清除
     * @throws com.diluxue.diplus.base.common.exception.BusinessException 无权、归属不符、已审或原值冲突
     */
    void applySourcePrice(Long itemId, Long id, Map<String, String> before, Map<String, String> after);

    /**
     * 分页查询条码管理及相应状态分支，越权或版本异常时拒绝。
     *
     * @param query 筛选与分页条件
     * @param candidates 仅列出可新建的来源
     * @return 分页查询条码管理结果
     */
    PageResult<ProductBarcodeVO> queryBarcodes(ProductSkuQueryDTO query, boolean candidates);

    /**
     * 读取条码管理详情，越权或版本异常时拒绝。
     *
     * @param id 规格标识
     * @return 读取条码管理详情结果
     */
    ProductBarcodeVO queryBarcode(Long id);

    /**
     * 导出条码管理，越权或版本异常时拒绝。
     *
     * @param query 完整筛选条件
     * @return 完整筛选后的授权导出行
     */
    List<ProductBarcodeExcelVO> exportBarcodes(ProductSkuQueryDTO query);

    /**
     * 新增规格条码，越权或版本异常时拒绝。
     *
     * @param input 本次业务字段
     * @return 精确规格主键
     */
    String createBarcode(ProductBarcodeAddDTO input);

    /**
     * 修改规格条码，越权或版本异常时拒绝。
     *
     * @param input 本次业务字段
     */
    void updateBarcode(ProductBarcodeUpdateDTO input);

    /**
     * 切换规格条码启停状态，越权或版本异常时拒绝。
     *
     * @param input 目标规格、版本和状态
     */
    void changeBarcodeStatus(ProductBarcodeUpdateDTO.Status input);

    /**
     * 分页查询价格管理及相应状态分支，越权或版本异常时拒绝。
     *
     * @param query 筛选与分页条件
     * @param candidates 仅列出可新建的来源
     * @return 分页查询价格管理结果
     */
    PageResult<ProductPriceVO> queryPrices(ProductSkuQueryDTO.Price query, boolean candidates);

    /**
     * 读取价格管理详情，越权或版本异常时拒绝。
     *
     * @param id 规格标识
     * @return 读取价格管理详情结果
     */
    ProductPriceVO queryPrice(Long id);

    /**
     * 导出价格管理，越权或版本异常时拒绝。
     *
     * @param query 完整筛选条件
     * @return 完整筛选后的授权导出行
     */
    List<ProductPriceExcelVO> exportPrices(ProductSkuQueryDTO.Price query);

    /**
     * 新增规格价格，越权或版本异常时拒绝。
     *
     * @param input 本次业务字段
     * @return 精确规格主键
     */
    String createPrice(ProductPriceAddDTO input);

    /**
     * 修改规格价格，越权或版本异常时拒绝。
     *
     * @param input 本次业务字段
     */
    void updatePrice(ProductPriceUpdateDTO input);

    /**
     * 按指定金额批量调整同款已定价的未审核规格，任一行无权、重复或版本冲突整批拒绝。
     * @param input 本次选中规格和要替换的价格
     */
    void updateBatchPrices(ProductPriceUpdateDTO.Batch input);

    /**
     * 审核规格价格及相应状态分支，越权或版本异常时拒绝。
     *
     * @param input 目标规格及版本
     * @param approved 审核时为真，撤审时为假
     */
    void reviewPrice(ProductPriceUpdateDTO.Approval input, boolean approved);

    /**
     * 审核条码及相应状态分支，越权或版本异常时拒绝。
     *
     * @param input 目标规格及版本
     * @param approved 审核时为真，撤审时为假
     */
    void reviewBarcode(ProductBarcodeUpdateDTO.Review input, boolean approved);

    /** 接收已审核条码，保留来源实际审核人和审核时间。 */
    void reviewSourceBarcode(ProductBarcodeUpdateDTO.Review input, Long reviewer, java.time.LocalDateTime time);
}
