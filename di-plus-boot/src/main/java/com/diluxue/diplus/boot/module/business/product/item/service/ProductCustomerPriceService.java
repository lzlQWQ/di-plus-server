package com.diluxue.diplus.boot.module.business.product.item.service;

import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductCustomerPriceAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductCustomerPriceUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.query.ProductCustomerPriceQueryDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductCustomerPriceExcelVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductCustomerPriceVO;
import java.time.LocalDate;
import java.util.List;

/**
 * 客户定价及销售主动取价，按原款号和关联资料范围复核。
 *
 * @author Codex
 * @since 2026/12/28
 */
public interface ProductCustomerPriceService {

    /**
     * 分页查询。先核验来源及筛选字段，再按范围读取并裁剪。
     * @param query 筛选条件
     * @param candidates 仅查规格候选
     * @return 价格或规格
     */
    PageResult<ProductCustomerPriceVO> queryPrices(ProductCustomerPriceQueryDTO query, boolean candidates);

    /**
     * 查询价格详情，范围外与不存在均拒绝。
     * @param id 价格主键
     * @return 授权价格
     */
    ProductCustomerPriceVO queryPrice(Long id);

    /**
     * 按筛选条件导出，与列表共享授权。
     * @param query 筛选条件
     * @return 价格表
     */
    List<ProductCustomerPriceExcelVO> exportPrices(ProductCustomerPriceQueryDTO query);

    /**
     * 锁定规格及定价目标后创建未审价。
     * @param input 首次定价
     * @return 记录主键
     */
    String createPrice(ProductCustomerPriceAddDTO input);

    /**
     * 仅合并授权提交的定价字段，已审核拒绝。
     * @param input 修改内容
     */
    void updatePrice(ProductCustomerPriceUpdateDTO input);

    /**
     * 同类别多行改价，任一关联、权限、版本或状态不满足时整批回滚。
     * @param input 已选定价行和目标单价
     */
    void updateBatch(ProductCustomerPriceUpdateDTO.Batch input);

    /**
     * 校验版本、原状态和期间后审核或撤审。
     * @param input 目标
     * @param approved 是否审核
     */
    void reviewPrice(ProductCustomerPriceUpdateDTO.Approval input, boolean approved);

    /**
     * 查询启用的客户选项。
     * @param keyword 名称关键字
     * @return 有权选择的客户
     */
    List<ProductCustomerPriceVO> queryOptions(String keyword);

    /**
     * 主动选择规格后查询销售价格，不回写任何历史单据。
     * @param skuId 货品规格
     * @param skuVersion 所选规格的版本
     * @param customerId 客户
     * @param date 业务日期
     * @param po 仅匹配当前销售 PO 或通用价
     * @return 可用价格及来源
     */
    ProductCustomerPriceVO queryQuote(Long skuId, Integer skuVersion, Long customerId, LocalDate date, String po);

    /**
     * 库存扫码时仅复核款号及条码授权，不读价格。
     * @param barcode 精确条码
     * @return 全部已审核且可用的款色码
     */
    List<ProductCustomerPriceVO> queryBarcode(String barcode);
}
