package com.diluxue.diplus.boot.module.business.product.imagesearch.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;

/** 跨档案只读投影，不返回对象键、文件名、原件地址或通用下载凭据。 */
@Data
public class ImageSearchVO {
    /** 以档案为批次，空图片批也可能有后续档案。 */
    @SerializeAsString
    private Long nextId;

    /** 只包含有图片组查看权的关联。 */
    private final List<Row> rows = new ArrayList<>();

    /** 主键仅用于原档案跳转及图片授权复核，编码额外检查来源查看权。 */
    public record Row(@SerializeAsString Long id, @SerializeAsString Long fileId, String code, String kind) { }
}
