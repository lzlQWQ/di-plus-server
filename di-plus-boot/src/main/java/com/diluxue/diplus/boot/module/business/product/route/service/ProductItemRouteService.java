package com.diluxue.diplus.boot.module.business.product.route.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.boot.module.business.product.route.domain.dto.ProductItemRouteAuditDTO;
import com.diluxue.diplus.boot.module.business.product.route.domain.dto.ProductItemRouteCopyDTO;
import com.diluxue.diplus.boot.module.business.product.route.domain.dto.ProductItemRouteSaveDTO;
import com.diluxue.diplus.boot.module.business.product.route.domain.dto.query.ProductItemRouteItemQueryDTO;
import com.diluxue.diplus.boot.module.business.product.route.domain.entity.ProductItemRouteEntity;
import com.diluxue.diplus.boot.module.business.product.route.domain.vo.ProductItemRouteDetailVO;
import com.diluxue.diplus.boot.module.business.product.route.domain.vo.ProductItemRouteHeaderVO;
import com.diluxue.diplus.boot.module.business.product.route.domain.vo.ProductItemRouteItemSummaryVO;
import com.diluxue.diplus.boot.module.business.product.route.domain.vo.ProductItemRouteLogVO;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * 款工艺路线业务服务接口。
 *
 * <p>继承款号档案 {@code PRODUCT_ITEM} 数据范围，提供左侧款号摘要分页、整款路线详情及授权候选、
 * 整款原子保存（逐行字段权限合并与独立删除权）、跨款复制（按款色编码映射与覆盖清理权限校验）、
 * 独立审核头单级审核/撤审、受保护私有文件流式鉴权读取与受控变更记录查询能力。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
public interface ProductItemRouteService extends IService<ProductItemRouteEntity> {

    /**
     * 分页查询当前用户 {@code PRODUCT_ITEM} 数据范围内的款号摘要列表（附路线条数与审核状态）。
     *
     * @param query 款号筛选条件与表头筛选排序参数
     * @return 款号摘要分页视图结果
     */
    PageResult<ProductItemRouteItemSummaryVO> queryItemPage(ProductItemRouteItemQueryDTO query);

    /**
     * 查询指定款号的完整工艺路线、审核头信息及授权裁剪后的本款子款与款色候选。
     *
     * @param itemId 款号主键 ID
     * @return 款工艺路线整款详情视图
     */
    ProductItemRouteDetailVO queryDetail(Long itemId);

    /**
     * 在单事务内原子保存整款工艺路线（首次建头兜底、逐行字段权限合并、独立删除权与五元组唯一校验）。
     *
     * @param input 整款工艺路线保存请求体
     * @return 保存后的最新整款工艺路线详情视图
     */
    ProductItemRouteDetailVO saveRoutes(ProductItemRouteSaveDTO input);

    /**
     * 从另一源款号复制工艺路线到目标款号（支持追加或覆盖，按字段读写权、款色编码与套装子款规则映射）。
     *
     * @param input 复制工艺路线请求体
     */
    void copyRoutes(ProductItemRouteCopyDTO input);

    /**
     * 审核指定款号的工艺路线并锁定编辑（要求至少存在 1 条未删除路线）。
     *
     * @param input 审核定位参数（款号 ID 与期望审核头版本）
     * @return 最新聚合审核头视图
     */
    ProductItemRouteHeaderVO audit(ProductItemRouteAuditDTO input);

    /**
     * 撤消审核指定款号的工艺路线并解锁编辑（清空审核人与审核时间）。
     *
     * @param input 撤审定位参数（款号 ID 与期望审核头版本）
     * @return 最新聚合审核头视图
     */
    ProductItemRouteHeaderVO unaudit(ProductItemRouteAuditDTO input);

    /**
     * 经业务鉴权后流式读取款工艺路线受保护图片或附件内容（支持 {@code download=true} 附件下载）。
     *
     * @param fileId   公共文件主键 ID
     * @param download 是否以附件下载方式输出
     * @param response HTTP 响应对象
     * @throws IOException 读取存储流或写出响应失败时抛出
     */
    void streamFile(Long fileId, boolean download, HttpServletResponse response) throws IOException;

    /**
     * 分页查询指定款号工艺路线的受控变更摘要日志（强制绑定业务类型 107 并核验 {@code PRODUCT_ITEM} 范围）。
     *
     * @param itemId 所属款号主键 ID
     * @param query  日志分页与筛选参数
     * @return 受控变更摘要日志分页结果
     */
    PageResult<ProductItemRouteLogVO> queryLogs(Long itemId, DataChangeLogQueryDTO query);
}
