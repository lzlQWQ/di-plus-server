package com.diluxue.diplus.boot.module.business.partner.supplier.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.system.design.PartnerRows;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.vo.PartnerConfigurationVO;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.vo.PartnerLogVO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierActionDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierAddDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierExternalAddDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierExternalUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierAttachmentAddDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierAttachmentUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierExportDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierImportDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierPayTypeAddDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierPayTypeUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerTranslationImportDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.query.PartnerSupplierQueryDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.entity.PartnerSupplierEntity;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo.PartnerSupplierAttachmentVO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo.PartnerSupplierExcelVO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo.PartnerSupplierPayTypeVO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo.PartnerSupplierVO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo.PartnerTranslationExcelVO;

import java.util.List;

/**
 * 往来单位供应商档案核心业务服务接口。
 *
 * <p>封装供应商主档与扩展资料读写、行内批量编辑、本页调序、启停、备用字段 1 快捷修改、
 * 普通/财务/附件三类审核状态机、付款方式明细维护与默认回写、附件列表维护、当前页投影导出、
 * 多语言跨页导出以及普通/多语言整批事务导入。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
public interface PartnerSupplierService extends IService<PartnerSupplierEntity> {

    /** 供应商主档案字段权限资源标识。 */
    String RESOURCE_SUPPLIER = "partnerSupplier";

    /** 供应商付款方式字段权限资源标识。 */
    String RESOURCE_PAY_TYPE = "partnerSupplierPayType";

    /** 供应商附件列表字段权限资源标识。 */
    String RESOURCE_ATTACHMENT = "partnerSupplierAttachment";

    /** 字典编码：付款方式。 */
    String DICT_PAY_TYPE = "partner_pay_type";

    /** 字典编码：发票类型。 */
    String DICT_INVOICE_TYPE = "partner_invoice_type";

    /** 字典编码：税率。 */
    String DICT_TAX_RATE = "partner_tax_rate";

    /** 字典编码：贸易条件。 */
    String DICT_TRADE = "partner_trade";

    /** 字典编码：纳税类型。 */
    String DICT_PAY_TAX_TYPE = "partner_pay_tax_type";

    /** 字典编码：供应商分类。 */
    String DICT_SUPPLIER_CATEGORY = "partner_supplier_category";

    /** 字典编码：交货方式。 */
    String DICT_DELIVERY_TYPE = "partner_delivery_type";

    /** 字典编码：供应商是否指定评估。 */
    String DICT_IS_SPECIFY = "partner_supplier_is_specify";

    /** 字典编码：供应商开发能力。 */
    String DICT_DEV_CAP = "partner_supplier_dev_cap";

    /** 字典编码：供应商配合度。 */
    String DICT_COOP_DEGREE = "partner_supplier_coop_degree";

    /** 字典编码：供应商品质等级。 */
    String DICT_QUALITY_GRADE = "partner_supplier_quality_grade";

    /** 字典编码：供应商价格档位。 */
    String DICT_PRICE_TIER = "partner_supplier_price_tier";

    /** 字典编码：供应商等级。 */
    String DICT_GRADE = "partner_supplier_grade";

    /** 操作权限码：供应商新建。 */
    String PERM_CREATE = "partner:supplier:create";

    /** 操作权限码：供应商编辑。 */
    String PERM_UPDATE = "partner:supplier:update";

    /** 操作权限码：供应商改名（改名称、简称或四语译名时附加校验）。 */
    String PERM_RENAME = "partner:supplier:rename";

    /** 操作权限码：供应商启用。 */
    String PERM_ENABLE = "partner:supplier:enable";

    /** 操作权限码：供应商停用。 */
    String PERM_DISABLE = "partner:supplier:disable";

    /** 操作权限码：供应商上移。 */
    String PERM_UP = "partner:supplier:up";

    /** 操作权限码：供应商下移。 */
    String PERM_DOWN = "partner:supplier:down";

    /** 操作权限码：供应商普通审核。 */
    String PERM_APPROVE = "partner:supplier:approve";

    /** 操作权限码：供应商撤审。 */
    String PERM_REVOKE = "partner:supplier:revoke";

    /** 操作权限码：供应商财务审核。 */
    String PERM_FINANCE_APPROVE = "partner:supplier:financeApprove";

    /** 操作权限码：供应商撤销财务审核。 */
    String PERM_FINANCE_REVOKE = "partner:supplier:financeRevoke";

    /** 操作权限码：供应商附件审核。 */
    String PERM_ATTACHMENT_APPROVE = "partner:supplier:attachmentApprove";

    /** 操作权限码：供应商撤销附件审核。 */
    String PERM_ATTACHMENT_REVOKE = "partner:supplier:attachmentRevoke";

    /** 多语言跨页导出最大允许记录数上限（10,000 行可导，10,001 及以上拒绝）。 */
    int MAX_TRANSLATION_EXPORT_ROWS = 10_000;

    /**
     * 读取供应商档案页面生效配置与已确认导入模板契约。
     *
     * @return 页面生效配置视图
     */
    PartnerConfigurationVO queryConfiguration();

    /**
     * 按统一筛选、分类子树、表头条件及稳定排序分页查询供应商列表。
     *
     * @param query 分页与筛选参数
     * @return 供应商分页视图结果
     */
    PageResult<PartnerSupplierVO> queryPage(PartnerSupplierQueryDTO query);

    /**
     * 按主键查询单个有效供应商完整受控详情。
     *
     * @param id 供应商档案主键 ID
     * @return 供应商详情视图
     */
    PartnerSupplierVO queryDetail(Long id);

    /**
     * 检查分组权限 -> 获取主档状态 -> 导入前校验实际调用端和分组审核锁 -> 按保存版本返回明细。
     *
     * @param id 供应商档案编号
     * @param section 付款方式或附件分组
     * @param writing 为真时预览导入
     * @return 已授权的当前分组数据
     * @throws BusinessException 分组无权限、应用越界或明细已审核时拒绝预览
     */
    PartnerRows.Sheet queryRowSheet(Long id, String section, boolean writing);

    /**
     * 在可重复读本地事务中新建供应商主档、扩展资料及多选分类关系。
     *
     * @param input 经过字段权限过滤的新增请求参数
     * @return 新建供应商档案主键 ID
     */
    Long create(PartnerSupplierAddDTO input);

    /** 仅接受已绑定来源应用的外部接入，自动生成本地编码。 */
    Long createExternal(PartnerSupplierExternalAddDTO input);

    /** 按应用、来源键、双版本和逐字段权限同步已有外部档案。 */
    void updateExternal(PartnerSupplierExternalUpdateDTO input);

    /**
     * 在可重复读本地事务中更新供应商主档、扩展资料及多选分类关系差异。
     *
     * @param input 经过字段权限过滤的编辑请求参数
     */
    void update(PartnerSupplierUpdateDTO input);

    /**
     * 批量启停供应商档案（仅允许 0→1 或 1→0，不改变三组审核状态）。
     *
     * @param input 仅包含 {@code targets} 与 {@code status} 的启停请求体
     */
    void changeStatus(PartnerSupplierActionDTO input);

    /**
     * 批量快捷修改供应商备用字段 1（校验来源、审核锁与 {@code extendStr1} 修改权）。
     *
     * @param input 仅包含 {@code targets} 与 {@code extendStr1} 的请求体
     */
    void changeExtension(PartnerSupplierActionDTO input);

    /**
     * 在未按供货类型与字典分类筛选的前提下，交换当前页相邻两行供应商的 {@code sortOrder}。
     *
     * @param input 仅包含相邻两行双版本定位、方向与查询分页条件的请求体
     */
    void changeOrder(PartnerSupplierActionDTO input);

    /**
     * 批量办理供应商普通审核或撤销普通审核（00 ↔ 10）。
     *
     * @param input 仅包含 {@code targets} 与 {@code approved} 的审核请求体
     */
    void changeApproval(PartnerSupplierActionDTO input);

    /**
     * 批量办理供应商财务审核或撤销财务审核（10 ↔ 11）。
     *
     * @param input 仅包含 {@code targets} 与 {@code approved} 的财审请求体
     */
    void changeFinanceApproval(PartnerSupplierActionDTO input);

    /**
     * 批量办理供应商附件列表独立审核或撤销附件审核（0 ↔ 1）。
     *
     * @param input 仅包含 {@code targets} 与 {@code approved} 的附件审核请求体
     */
    void changeAttachmentApproval(PartnerSupplierActionDTO input);

    /**
     * 查询指定供应商全部有效付款方式明细。
     *
     * @param id 供应商档案主键 ID
     * @return 按序号升序排列的付款方式明细列表
     */
    List<PartnerSupplierPayTypeVO> queryPayTypes(Long id);

    /**
     * 批量新增供应商付款方式明细并按默认项回写主档付款方式。
     *
     * @param input 付款方式明细新增请求体
     */
    void createPayTypes(PartnerSupplierPayTypeAddDTO input);

    /**
     * 批量保存（更新或混合新增）供应商付款方式明细并按默认项回写主档付款方式。
     *
     * @param input 付款方式明细保存请求体
     */
    void updatePayTypes(PartnerSupplierPayTypeUpdateDTO input);

    /**
     * 批量逻辑删除供应商付款方式明细。
     *
     * @param input 仅包含定位信息的付款方式明细删除请求体
     */
    void deletePayTypes(PartnerSupplierPayTypeUpdateDTO input);

    /**
     * 查询指定供应商附件列表（仅 {@code file_type = 2} 且非协议/变更附件）。
     *
     * @param id 供应商档案主键 ID
     * @return 按序号升序排列的供应商附件视图列表
     */
    List<PartnerSupplierAttachmentVO> queryAttachments(Long id);

    /**
     * 批量新增供应商附件列表行（锁定父档复核 {@code filesState == 0} 并验文件绑定）。
     *
     * @param input 供应商附件新增请求体
     */
    void createAttachments(PartnerSupplierAttachmentAddDTO input);

    /**
     * 批量保存（更新或混合新增）供应商附件列表行。
     *
     * @param input 供应商附件保存请求体
     */
    void updateAttachments(PartnerSupplierAttachmentUpdateDTO input);

    /**
     * 批量逻辑删除供应商附件列表行。
     *
     * @param input 仅包含定位信息的供应商附件删除请求体
     */
    void deleteAttachments(PartnerSupplierAttachmentUpdateDTO input);

    /**
     * 分页查询指定供应商的受控操作摘要日志。
     *
     * @param id    供应商档案主键 ID
     * @param query 分页与筛选参数
     * @return 受控操作日志分页结果
     */
    PageResult<PartnerLogVO> queryLogs(Long id, DataChangeLogQueryDTO query);

    /**
     * 按当前页查询条件重查本页并按请求 {@code rowIds} 顺序投影组装普通导出数据。
     *
     * @param input 当前页查询条件、有序行 ID 与有序可见列键
     * @return 已在服务端完成文字转换的有序导出数据列表
     */
    List<PartnerSupplierExcelVO> queryExport(PartnerSupplierExportDTO input);

    /**
     * 按筛选条件跨页查询供应商多语言导出数据（校验 {@code useIntl} 开启与 10,000 行上限）。
     *
     * @param query 列表筛选与表头条件
     * @return 固定 6 列多语言导出数据列表
     */
    List<PartnerTranslationExcelVO> queryTranslations(PartnerSupplierQueryDTO query);

    /**
     * 在单次可重复读本地事务中整批保存已预检通过的 31 列普通导入供应商数据及完整三级分类路径。
     *
     * @param rows 已通过整批预检的原始导入行列表
     */
    void saveImported(List<PartnerSupplierImportDTO> rows);

    /**
     * 在单次本地事务中整批保存已预检通过的 6 列多语言译名更新数据。
     *
     * @param rows 已通过整批预检的多语言导入行列表
     */
    void saveTranslations(List<PartnerTranslationImportDTO> rows);
}
