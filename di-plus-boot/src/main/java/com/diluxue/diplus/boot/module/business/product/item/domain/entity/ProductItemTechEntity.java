package com.diluxue.diplus.boot.module.business.product.item.domain.entity;

import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductTechDTO;
import com.baomidou.mybatisplus.annotation.*;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import java.util.List;
import lombok.Data;

/** 仅随款号主档事务更新，复用款号主键及版本锁。 */
@Data
@TableName(value = "product_item_tech", autoResultMap = true)
public class ProductItemTechEntity {
    @TableId(type = IdType.INPUT)
    private Long id;
    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<ProductTechDTO.Measurement> measurements;
    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<ProductTechDTO.Craft> crafts;
    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<ProductTechDTO.Operation> operations;
    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<String> attachments;
}
