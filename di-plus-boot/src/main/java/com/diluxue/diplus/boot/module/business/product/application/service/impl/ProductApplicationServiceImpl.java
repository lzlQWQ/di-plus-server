package com.diluxue.diplus.boot.module.business.product.application.service.impl;

import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.product.application.dao.ProductApplicationDao;
import com.diluxue.diplus.boot.module.business.product.application.domain.dto.ProductApplicationAddDTO;
import com.diluxue.diplus.boot.module.business.product.application.domain.dto.ProductApplicationUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.application.domain.dto.query.ProductApplicationQueryDTO;
import com.diluxue.diplus.boot.module.business.product.application.domain.entity.ProductApplicationEntity;
import com.diluxue.diplus.boot.module.business.product.application.domain.vo.ProductApplicationVO;
import com.diluxue.diplus.boot.module.business.product.application.service.ProductApplicationService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.boot.module.business.product.item.constant.ProductItemDictionaries;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductBatchDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemService;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductMaterialService;
import com.diluxue.diplus.boot.module.business.sample.service.SampleService;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import java.util.Comparator;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 申请和转款共用部门与当前申请人范围。批量转款在单一事务内按申请主键顺序生成。
 * @author Codex
 * @since 2026/12/29
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class ProductApplicationServiceImpl extends ServiceImpl<ProductApplicationDao, ProductApplicationEntity>
        implements ProductApplicationService, PageRecords.ReferenceSource {
    /** 公司字段与设计的唯一资源键。 */
    private static final String KEY = "productApplication";
    /** 本人和部门授权仅按申请单解析。 */
    private static final DataScopeTypeEnum RANGE = DataScopeTypeEnum.PRODUCT_APPLICATION;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final FieldAccess fields;
    private final ProductItemDao items;
    private final ProductItemService itemService;
    private final BizNoUtil numbers;
    private final UserService users;
    private final PageDesignService design;
    private final ObjectProvider<ProductApplicationService> audited;
    private final ProductMaterialService materials;
    private final SampleService samples;

    /** 执行流程：检查业务约束 -> 失败只记录固定原因并回滚。 */
    private static void check(boolean ok, String reason) {
        if (!ok) {
            // 不打印申请正文或客户信息。
            log.error("款号申请 - 校验失败, reason: {}", reason);
            throw new BusinessException(UserErrorCode.PARAM_ERROR,reason);
        }
    }

    /** 执行流程：逐项复核操作依赖的申请字段 -> 缺权中断。 */
    private void readable(String... keys) {
        for (String key : keys) {
            // 对动作和查询使用相同的可见性约束。
            check(fields.canView(KEY,key),"缺少款号申请字段查看权");
        }
    }

    /** 执行流程：验证筛选列 -> 应用动态条件和数据范围 -> 返回裁剪后的分页。 */
    @Override
    public PageResult<ProductApplicationVO> queryPage(ProductApplicationQueryDTO input) {
        // 原文不进入业务日志。
        log.info("款号申请 - 分页查询, page: {}",input.getPageNum());
        if (input.getNumber()!=null) readable("number");
        if (input.getName()!=null) readable("name");
        // 只接受固定的分页模式与表头排序白名单。
        check(input.getPageNum()>0 && input.getPageSize()>0,"请设置有效页码和页大小");
        input.setSortItemList(null);
        // 附加设计筛选和申请范围后执行。
        var query=design.restrict(input.toWrapper(),KEY,input.getExtensionFilter());
        Page<ProductApplicationEntity> page=super.page(PageUtil.convert2PageQuery(input),
                scopes.read(query,RANGE,ProductApplicationEntity::getDepartmentId));
        // 分页计数与实际授权行保持一致。
        return PageUtil.convert2PageResult(page,views(page.getRecords(),false));
    }

    /** 执行流程：按主键和读范围定位 -> 无权时隐藏存在性 -> 返回申请。 */
    @Override
    public ProductApplicationVO queryDetail(Long id) {
        // 详情允许独立授权的关联查看。
        log.info("款号申请 - 读取, id: {}",id);
        var row=scopes.read(super.lambdaQuery().eq(ProductApplicationEntity::getId,id),
                RANGE,ProductApplicationEntity::getDepartmentId).one();
        check(row!=null,"款号申请不存在或不可见");
        return views(List.of(row),true).getFirst();
    }

    /** 执行流程：投影申请 -> 批量复核生成款号的权限与范围 -> 按权限填充审计姓名。 */
    private List<ProductApplicationVO> views(List<ProductApplicationEntity> rows,boolean detail) {
        // 不使用申请范围代替款号范围。
        var result=BeanUtil.copyList(rows,ProductApplicationVO.class);
        var ids=rows.stream().map(ProductApplicationEntity::getItemId).filter(Objects::nonNull).toList();
        Set<Long> visible=Set.of();
        if (!ids.isEmpty() && fields.canView(KEY,"itemId") && fields.canView("productItem","code")
                && StpAdminUtil.hasPermission("product:item:query")) {
            // 仅交付可跳转的有效款号键。
            var query=Wrappers.lambdaQuery(ProductItemEntity.class).select(ProductItemEntity::getId)
                    .in(ProductItemEntity::getId,ids);
            visible=items.selectList(scopes.read(query,DataScopeTypeEnum.PRODUCT_ITEM,ProductItemEntity::getDepartmentId))
                    .stream().map(ProductItemEntity::getId).collect(Collectors.toSet());
        }
        for (var row : result) {
            // 办理状态无需暴露目标款号标识。
            row.setGeneratedFlag(row.getItemId()!=null);
            if (row.getItemId()!=null && !visible.contains(row.getItemId())) row.setItemId(null);
        }
        // 申请和款号均可见后，仍须按报价自己的范围批量裁剪单号。
        if (fields.canView(KEY,"quoteNumber")) {
            // 仅为可跳转的款号收集关联，禁止从不可见款号定位报价。
            var links=rows.stream().filter(row -> row.getQuoteId()!=null && row.getItemId()!=null)
                    .collect(Collectors.toMap(ProductApplicationEntity::getItemId, ProductApplicationEntity::getQuoteId));
            // 取交集后一次读取，防止按行查询其他模块。
            links.keySet().retainAll(visible);
            if (!links.isEmpty()) {
                // 报价未授权时不返回单号或内部主键。
                var quoteNumbers=samples.applicationQuoteNumbers(Set.copyOf(links.values()));
                for (var row:result) {
                    // 无授权或已解除的关联均保持为空。
                    Long quoteId=links.get(row.getItemId());
                    if (quoteId!=null) row.setQuoteNumber(quoteNumbers.get(quoteId));
                }
            }
        }
        // 原单是动态字段唯一可读入口，使用已通过范围核验的主键一次回填。
        design.fill(KEY,result);
        users.fillAuditNames(result,KEY,detail);
        return result;
    }

    /** 执行流程：读取目标申请 -> 拒绝已生成、版本不符或范围外的写入。 */
    private ProductApplicationEntity current(Long id,Integer version) {
        // 写入只接受标准范围，不使用本人关联扩展。
        readable("generatedFlag","withdrawnFlag");
        var row=scopes.query(super.lambdaQuery().eq(ProductApplicationEntity::getId,id),RANGE,
                ProductApplicationEntity::getDepartmentId).one();
        check(row!=null && version.equals(row.getVersion()) && row.getItemId()==null,
                "申请已处理、已变更或不可操作，请刷新");
        return row;
    }

    /** 执行流程：去除输入两端空白 -> 校验有效计量单位 -> 校验公司动态规则。 */
    private void validate(ProductApplicationEntity row,ProductApplicationEntity old) {
        // 只保存能被款号主档接收的值。
        row.setName(row.getName().strip());
        row.setDesignDescription(row.getDesignDescription().strip());
        if (old==null || !Objects.equals(old.getUnitId(),row.getUnitId())) {
            // 按款号的真实字典核验，拒绝其他字典项或停用项。
            check(items.optionRows(Set.of(ProductItemDictionaries.DICTIONARIES.get("unitId"))).stream()
                    .anyMatch(option -> row.getUnitId().equals(option.getId()) && Boolean.FALSE.equals(option.getDisabledFlag())
                            && Boolean.FALSE.equals(option.getDictDisabledFlag())),"请选择有效的款号计量单位");
        }
        design.validateRequired(KEY,row,old);
    }

    /** 执行流程：核实建档范围 -> 自动编号 -> 保存主档与同事务扩展值。 */
    @Override
    @Transactional(rollbackFor=Exception.class)
    @DataChangeAudit(businessType=DataChangeLogBusinessTypeEnum.PRODUCT_APPLICATION_VALUE,
            action=DataChangeLogActionEnum.INSERT,targetDataId="#result",operation="提交款号申请")
    public String create(ProductApplicationAddDTO input) {
        // 公司归属仅取当前员工，部门受申请授权约束。
        var department=RequestUtil.getRequestUser().getDepartmentId();
        var scope=resolver.resolve(RANGE);
        check(department!=null && department>0 && scope.kind()!=ResolvedDataScope.Kind.NONE
                && (scope.kind()!=ResolvedDataScope.Kind.DEPARTMENTS || scope.departmentIds().contains(department)),
                "当前部门不可提交申请");
        // 使用已按新增权裁剪的参数，不允许客户端传状态与编号。
        readable("name","designDescription","unitId","estimateQty");
        var row=BeanUtil.copy(input,ProductApplicationEntity.class);
        row.setDepartmentId(department);
        row.setVersion(0);
        row.setWithdrawnFlag(false);
        validate(row,null);
        RequestUtil.verifyCurrentSession();
        row.setNumber(numbers.generateOrderNo(BizOrderTypeEnum.PRODUCT_APPLICATION));
        check(super.save(row),"款号申请保存失败");
        design.save(KEY,row.getId(),input.getExtensions(),true);
        log.info("款号申请 - 创建, id: {}",row.getId());
        return row.getId().toString();
    }

    /** 执行流程：限定原状态与主键 -> 使用框架校验版本、审计人及写范围 -> 失败整批回滚。 */
    private void persist(ProductApplicationEntity old,ProductApplicationEntity patch,boolean remove) {
        // 申请与撤回、生成并发时只允许一方生效。
        var update=Wrappers.lambdaUpdate(ProductApplicationEntity.class).eq(ProductApplicationEntity::getId,old.getId())
                .eq(ProductApplicationEntity::getWithdrawnFlag,old.getWithdrawnFlag()).isNull(ProductApplicationEntity::getItemId);
        if (remove) update.set(ProductApplicationEntity::getDeleted,true);
        patch.setVersion(old.getVersion());
        RequestUtil.verifyCurrentSession();
        check(super.update(patch,scopes.update(update,RANGE,ProductApplicationEntity::getDepartmentId)),
                "申请已变更，请刷新");
        log.info("款号申请 - 变更, id: {}",old.getId());
    }

    /** 执行流程：合并已授权字段 -> 验证并重提 -> 同事务更新动态字段。 */
    @Override
    @Transactional(rollbackFor=Exception.class)
    @DataChangeAudit(businessType=DataChangeLogBusinessTypeEnum.PRODUCT_APPLICATION_VALUE,
            action=DataChangeLogActionEnum.UPDATE,targetDataId="#args[0].id",operation="修改或重提申请")
    public void update(ProductApplicationUpdateDTO input) {
        // 无权和省略项保留原值。
        var old=current(input.getId(),input.getVersion());
        var merged=fields.merge(BeanUtil.copy(old,ProductApplicationUpdateDTO.class),input);
        var patch=BeanUtil.copy(merged,ProductApplicationEntity.class);
        patch.setId(null);
        patch.setWithdrawnFlag(false);
        validate(patch,old);
        persist(old,patch,false);
        design.save(KEY,old.getId(),input.getExtensions(),false);
    }

    /** 执行流程：读取未处理申请 -> 仅待处理允许撤回 -> 条件写入。 */
    @Override
    @Transactional(rollbackFor=Exception.class)
    @DataChangeAudit(businessType=DataChangeLogBusinessTypeEnum.PRODUCT_APPLICATION_VALUE,
            action=DataChangeLogActionEnum.UPDATE,targetDataId="#args[0].id",operation="撤回款号申请")
    public void withdraw(ProductBatchDTO.Row input) {
        // 不撤回已经生成真实款号的申请。
        var old=current(input.getId(),input.getVersion());
        check(!old.getWithdrawnFlag(),"申请已撤回");
        var patch=new ProductApplicationEntity();
        patch.setWithdrawnFlag(true);
        persist(old,patch,false);
    }

    /** 执行流程：核实已撤回 -> 只做逻辑删除。 */
    @Override
    @Transactional(rollbackFor=Exception.class)
    @DataChangeAudit(businessType=DataChangeLogBusinessTypeEnum.PRODUCT_APPLICATION_VALUE,
            action=DataChangeLogActionEnum.DELETE,targetDataId="#args[0].id",operation="删除款号申请")
    public void delete(ProductBatchDTO.Row input) {
        // 防止误删待办理记录。
        var old=current(input.getId(),input.getVersion());
        check(old.getWithdrawnFlag(),"请先撤回申请");
        persist(old,new ProductApplicationEntity(),true);
    }

    /** 执行流程：去重 -> 按申请主键顺序逐条经代理审计 -> 整批提交或回滚。 */
    @Override
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public List<String> generate(ProductBatchDTO input) {
        // 显式授权目标创建接口，不允许仅凭转单操作绕过应用白名单。
        RequestUtil.requireOpenRoute("POST /openapi/product/item");
        check(input.getRows().stream().map(ProductBatchDTO.Row::getId).distinct().count()==input.getRows().size(),
                "请勿重复选择申请");
        return input.getRows().stream().sorted(Comparator.comparing(ProductBatchDTO.Row::getId))
                .map(row -> audited.getObject().generateOne(row,input.getCategoryId())).toList();
    }

    /** 执行流程：核对申请状态与双方字段 -> 调用原款号创建 -> 申请条件回写，竞争失败回滚新款。 */
    @Override
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType=DataChangeLogBusinessTypeEnum.PRODUCT_APPLICATION_VALUE,
            action=DataChangeLogActionEnum.UPDATE,targetDataId="#args[0].id",operation="申请生成款号")
    public String generateOne(ProductBatchDTO.Row input,Long categoryId) {
        // 生成时避免通过来源申请看到无权的目标记录。
        var row=current(input.getId(),input.getVersion());
        check(!row.getWithdrawnFlag(),"申请已撤回，请重新提交");
        readable("itemId","name","unitId","designDescription");
        for (String field : List.of("name","unitId","designDescription")) {
            // 按目标新增授权检查每个复制的值。
            check(fields.canView("productItem",field),"缺少款号字段查看权限");
            fields.requireEdit("productItem",field);
        }
        // 只转入三个同义字段，不复制申请状态、主键或扩展值。
        var create=new ProductItemAddDTO();
        create.setName(row.getName());
        create.setDesignDescription(row.getDesignDescription());
        create.setUnitId(row.getUnitId());
        // 管理员开启末级分类必选时，按操作者指定的分类执行原款号校验。
        if (categoryId!=null) {
            check(StpAdminUtil.hasPermission("product:category:query") && fields.canView("productCategory","name")
                    && fields.canView("productItem","categoryId"),"缺少分类或款号字段权限");
            fields.requireEdit("productItem","categoryId");
            RequestUtil.requireOpenRoute("GET /openapi/product/category/list");
            create.setCategoryId(categoryId);
        }
        RequestUtil.recordSubmittedProperties(create,categoryId==null ? Set.of("name","unitId","designDescription")
                : Set.of("name","unitId","designDescription","categoryId"));
        var id=itemService.create(create);
        // 关联只允许首次建立，旧版本竞争失败会同时回滚目标。
        var patch=new ProductApplicationEntity();
        patch.setItemId(Long.valueOf(id));
        persist(row,patch,false);
        return id;
    }

    /** 执行流程：核实申请与款号归属 -> 送审按用料创建报价或撤回核对作废 -> 按原版本和关联状态回写，失败整批回滚。 */
    @Override
    @Transactional(rollbackFor=Exception.class, propagation=Propagation.MANDATORY)
    @DataChangeAudit(businessType=DataChangeLogBusinessTypeEnum.PRODUCT_APPLICATION_VALUE,
            action=DataChangeLogActionEnum.UPDATE,targetDataId="#args[0]",operation="维护申请款送审报价关联")
    public void linkQuotation(Long id, Long itemId, Long customerId, boolean submit) {
        // 从款号进入也要具备申请操作权和完整来源链的应用授权。
        StpAdminUtil.checkPermission("product:application:query");
        StpAdminUtil.checkPermission("product:application:quote");
        RequestUtil.requireOpenRoute("GET /openapi/product/application/{id}");
        RequestUtil.requireOpenRoute("GET /openapi/product/item/{id}");
        // 不能借用本人关联的只读范围变更申请。
        readable("itemId", "generatedFlag", "withdrawnFlag", "quoteNumber");
        var current=scopes.query(super.lambdaQuery().eq(ProductApplicationEntity::getId,id)
                .eq(ProductApplicationEntity::getItemId,itemId).eq(ProductApplicationEntity::getWithdrawnFlag,false),
                RANGE,ProductApplicationEntity::getDepartmentId).one();
        // 引用校验不对外区分越权与申请已失效。
        check(current!=null && (current.getQuoteId()==null)==submit,"请核对款号申请范围和当前报价关联");
        // 只有本次关联、版本、款号及办理状态都未变时才允许写入。
        var condition=Wrappers.lambdaUpdate(ProductApplicationEntity.class).eq(ProductApplicationEntity::getId,id)
                .eq(ProductApplicationEntity::getItemId,itemId).eq(ProductApplicationEntity::getWithdrawnFlag,false);
        // 版本由插件推进，避免新报价与旧关联同时生效。
        var patch=new ProductApplicationEntity();
        patch.setVersion(current.getVersion());
        if (submit) {
            // 原报价服务完成目标权限、公司必填、金额及业务审计检查。
            RequestUtil.requireOpenRoute("POST /openapi/sample/quote");
            condition.isNull(ProductApplicationEntity::getQuoteId);
            patch.setQuoteId(materials.createApplicationQuote(itemId,customerId));
        } else {
            // 不隐式作废报价，持锁确认历史报价已作废后才解除。
            RequestUtil.requireOpenRoute("GET /openapi/sample/quote/{id}");
            samples.requireVoidedApplicationQuote(current.getQuoteId(),itemId,customerId);
            condition.eq(ProductApplicationEntity::getQuoteId,current.getQuoteId()).set(ProductApplicationEntity::getQuoteId,null);
        }
        // 会话或记录在制单期间发生变化，回滚报价及原款号状态。
        RequestUtil.verifyCurrentSession();
        check(super.update(patch,scopes.update(condition,RANGE,ProductApplicationEntity::getDepartmentId)),
                "申请或关联报价已变化，请刷新");
    }

    /** 仅公开款号申请对应的主档服务 -> 由公共层校验来源与查询权。 */
    @Override
    public Set<PageModule> referenceModules() {
        // 映射固定在业务端，不允许通过请求选择实际表名或服务。
        return Set.of(PageModule.productApplication);
    }

    /**
     * 复核款号申请的原档入口 -> 空集合仅检查权限，非空集合按本批条件过滤 -> 只输出可见主键。
     *
     * @param module 公共层已核验查询权的来源
     * @param ids 已去重、限量的本地档案主键
     * @return 原档范围与本批主键的交集
     * @throws BusinessException 来源不匹配或缺少必要授权时拒绝
     */
    @Override
    public List<Long> referenceIds(PageModule module, List<Long> ids) {
        // 日志只保留请求规模，禁止记录具体档案和来源值。
        log.info("款号申请 - 复核引用范围, size: {}", ids.size());
        // 不得把申请关联的产品档案键当成申请单键。
        if (module != PageModule.productApplication) {
            log.error("款号申请 - 引用来源未登记, module: {}", module);
            throw new BusinessException(UserErrorCode.NO_PERMISSION);
        }
        if (ids.isEmpty()) return List.of();
        // 使用申请单本身的原档只读范围，保留该业务授权的本人关联查看。
        var query = Wrappers.lambdaQuery(ProductApplicationEntity.class)
                .select(ProductApplicationEntity::getId).in(ProductApplicationEntity::getId, ids);
        // 条件和读范围合并在一条按申请单主键限定的查询内。
        return super.list(scopes.read(query, RANGE, ProductApplicationEntity::getDepartmentId))
                .stream().map(ProductApplicationEntity::getId).toList();
    }
}
