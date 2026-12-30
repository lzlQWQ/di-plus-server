package com.diluxue.diplus.boot.module.business.product.item.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.query.ProductCustomerPriceQueryDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductCustomerPriceEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductBarcodeVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductCustomerPriceVO;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 价格管理按款号和规格联合查询；写入前持有所属款号及规格的锁。
 *
 * @author Codex
 * @since 2026/12/28
 */
@Mapper
public interface ProductCustomerPriceDao extends BaseMapper<ProductCustomerPriceEntity> {

    /**
     * 服务端解析的规格可见性，缺少子款号查看权时不得通过规格主键绕过。
     * @param brandScope 品牌主档范围
     * @param subItem 是否可读取有子款号的规格
     * @param poVisible 是否可读取按销售 PO 限定的客户价
     * @param requestedPo 已核权且规范化的销售明细 PO，仅报价时传入
     */
    record Visibility(ResolvedDataScope brandScope, boolean subItem, boolean poVisible, String requestedPo) {
        /**
         * 销售、仓储、定制单等仅做规格定位的入口不授予销售 PO 取价权。
         * @param brandScope 品牌主档范围
         * @param subItem 是否可读取有子款号的规格
         */
        public Visibility(ResolvedDataScope brandScope, boolean subItem) {
            this(brandScope, subItem, false, null);
        }
    }

    /**
     * 查询入库选择器使用的启用规格，不读取客户、价格或未授权的编码。
     *
     * @param style 已选独立款号，缺失或超出范围时返回空列表
     * @param scope 款号读取范围
     * @param visibility 品牌范围和子款号可见性
     * @param columns 经服务端确认可见的附加字段
     * @param keyword 去除首尾空白后的检索条件，仅对已授权的条码做精确命中优先排序
     * @return 指定款下的有效组合，完整标签匹配后再截取候选
     */
    List<ProductBarcodeVO> queryStockOptions(@Param("style") Long style,
            @Param("scope") ResolvedDataScope scope, @Param("visibility") Visibility visibility,
            @Param("columns") Set<String> columns, @Param("keyword") String keyword);

    /**
     * 在授权的款号及品牌范围内查询价格。
     * @param page 分页或导出上限
     * @param query 经校验的筛选条件
     * @param scope 款号范围
     * @param visibility 品牌授权及子款号可见性
     * @param id 详情主键，列表时为空
     * @return 可见价格
     */
    List<ProductCustomerPriceVO> queryPrices(@Param("page") Page<?> page,
            @Param("query") ProductCustomerPriceQueryDTO query, @Param("scope") ResolvedDataScope scope,
            @Param("visibility") Visibility visibility, @Param("id") Long id);

    /**
     * 查找有权使用的规格。停用组合只允许撤销已审价格。
     * @param page 规格选择分页
     * @param query 条件
     * @param scope 款号范围
     * @param visibility 品牌授权及子款号可见性
     * @param active 是否限制启用
     * @return 规格候选
     */
    List<ProductCustomerPriceVO> querySkus(@Param("page") Page<?> page,
            @Param("query") ProductCustomerPriceQueryDTO query, @Param("scope") ResolvedDataScope scope,
            @Param("visibility") Visibility visibility, @Param("active") boolean active);

    /**
     * 按条码查询已审规格，仅返回库存定位字段。
     * @param barcode 规格条码
     * @param scope 款号范围
     * @param visibility 品牌授权及子款号可见性
     * @return 全部合格的匹配规格
     */
    List<ProductCustomerPriceVO> queryBarcode(@Param("barcode") String barcode,
            @Param("scope") ResolvedDataScope scope, @Param("visibility") Visibility visibility);

    /**
     * 查询启用客户。
     * @param keyword 客户名称关键字
     * @return 最多一百个候选
     */
    List<ProductCustomerPriceVO> queryCustomers(@Param("keyword") String keyword);

    /**
     * 锁定并校验客户或价格类型。
     * @param row 选定的定价目标
     * @return 目标启用且有效
     */
    boolean validTarget(@Param("row") ProductCustomerPriceEntity row);

    /**
     * 获取与选定客户及日期匹配的最低优先级序号价格。
     * @param skuId 已校验的规格
     * @param customerId 目标客户
     * @param date 业务日期
     * @param scope 款号范围
     * @param visibility 品牌授权及子款号可见性
     * @return 客户、等级、常规价按优先顺序取首个有效单价
     */
    ProductCustomerPriceVO queryQuote(@Param("skuId") Long skuId, @Param("customerId") Long customerId,
            @Param("date") LocalDate date,
            @Param("scope") ResolvedDataScope scope, @Param("visibility") Visibility visibility);

    /**
     * 已审期间是否冲突。
     * @param row 当前已锁定的定价
     * @return 另一条已审价格覆盖相同期间时为真
     */
    boolean overlaps(@Param("row") ProductCustomerPriceEntity row);

    /**
     * 查询待改价记录的可见款号。按款号排序供加锁，空或缺行时由服务拒绝。
     * @param ids 定价记录
     * @param scope 款号写范围
     * @param visibility 品牌、子款及销售 PO 查看范围
     * @return 获授权且有效的所属款号集合
     */
    List<Long> batchOwners(@Param("ids") List<Long> ids, @Param("scope") ResolvedDataScope scope,
            @Param("visibility") Visibility visibility);

    /**
     * 锁款后再次核验可见规格、授权范围和有效目标，返回原始价格行，缺行时由服务拒绝。
     * @param ids 定价记录
     * @param owners 已锁款号
     * @param scope 款号写范围
     * @param visibility 品牌、子款及销售 PO 查看范围
     * @return 已锁定的有效定价行
     */
    List<ProductCustomerPriceEntity> lockPrices(@Param("ids") List<Long> ids, @Param("owners") List<Long> owners,
            @Param("scope") ResolvedDataScope scope, @Param("visibility") Visibility visibility);
}
