# 外部已办记录·BOM 版本

[返回分类](README.md) · [认证与错误处理](../开放平台接入指南.md)

以下是结构示例。按实际权限和环境替换示例值，应用密钥仅随请求头发送。文件上传使用 multipart/form-data。

## BOM 版本 · 分页查询外部已办记录

`GET /openapi/external-record/supplyBom/page`

允许只读或读写应用。需单独授权该接口，账号仍受字段及记录范围限制。业务权限为 supply:bom:query 和 system:externalRecord:query。指定代办人须已获应用授权，否则返回 403 DELEGATE_DENIED。独立保存外部已办记录，不生成本地审批、库存、资金或其他业务单据。写入使用正文中的 externalId 和递增 sourceVersion，同版本同内容同操作返回原记录，旧版本或同版冲突拒绝。更正时，回传详情 version 可只传有权修改的列。未传 version 须填写单号、标题和办结时间。localEdited 为 true 时，更正或撤销须先核对详情并回传 version，否则返回 30038。referenceNo 和 referenceLineNo 用于对照。referenceNo 与 lines 省略则保留，分别用空字符串与空数组清空。lines 最多 100 行，quantity 为十进制字符串。

`pageNum`（查询，必填）、`pageSize`（查询，必填）、`searchCount`（查询，选填）、`sortItemList`（查询，选填）、`headerFilters[0].field`（查询，选填）、`headerFilters[0].value`（查询，选填）、`headerSort.field`（查询，选填）、`headerSort.asc`（查询，选填）、`keyword`（查询，选填）、`appId`（查询，选填）、`externalId`（查询，选填）、`referenceNo`（查询，选填）、`withdrawn`（查询，选填）

### 请求示例

```json
{
  "headers": {
    "X-App-Id": "<APP_ID>",
    "X-App-Key": "<APP_KEY>",
    "X-Request-Id": "<UNIQUE_REQUEST_ID>"
  },
  "method": "GET",
  "query": {
    "pageNum": 1,
    "pageSize": 20
  },
  "url": "/openapi/external-record/supplyBom/page"
}
```

### 成功返回

```json
{
  "code": 0,
  "data": {
    "emptyFlag": false,
    "list": [
      {
        "completedAt": "2026-12-28 09:00:00",
        "docNo": "OA-2026-001",
        "externalId": "OA-2026-001",
        "id": "10001",
        "kind": "supplyBom",
        "referenceNo": "REF-001",
        "sourceVersion": "2",
        "title": "外部审批完成（已更正）",
        "withdrawn": false
      }
    ],
    "pageNum": 1,
    "pageSize": 20,
    "pages": 1,
    "total": 1
  },
  "dataType": 1,
  "msg": "操作成功",
  "ok": true
}
```

## BOM 版本 · 查询外部已办详情

`GET /openapi/external-record/supplyBom/{id}`

允许只读或读写应用。需单独授权该接口，账号仍受字段及记录范围限制。业务权限为 supply:bom:query 和 system:externalRecord:query。指定代办人须已获应用授权，否则返回 403 DELEGATE_DENIED。独立保存外部已办记录，不生成本地审批、库存、资金或其他业务单据。写入使用正文中的 externalId 和递增 sourceVersion，同版本同内容同操作返回原记录，旧版本或同版冲突拒绝。更正时，回传详情 version 可只传有权修改的列。未传 version 须填写单号、标题和办结时间。localEdited 为 true 时，更正或撤销须先核对详情并回传 version，否则返回 30038。referenceNo 和 referenceLineNo 用于对照。referenceNo 与 lines 省略则保留，分别用空字符串与空数组清空。lines 最多 100 行，quantity 为十进制字符串。

`id`（路径，必填）

### 请求示例

```json
{
  "headers": {
    "X-App-Id": "<APP_ID>",
    "X-App-Key": "<APP_KEY>",
    "X-Request-Id": "<UNIQUE_REQUEST_ID>"
  },
  "method": "GET",
  "url": "/openapi/external-record/supplyBom/10001"
}
```

### 成功返回

```json
{
  "code": 0,
  "data": {
    "completedAt": "2026-12-28 09:00:00",
    "docNo": "OA-2026-001",
    "externalId": "OA-2026-001",
    "id": "10001",
    "kind": "supplyBom",
    "lines": [
      {
        "itemCode": "DEMO-STYLE-01",
        "lineNo": "1",
        "quantity": "1.0000",
        "referenceLineNo": "1",
        "unit": "件"
      }
    ],
    "localEdited": false,
    "referenceNo": "REF-001",
    "sourceVersion": "2",
    "title": "外部审批完成（已更正）",
    "version": 1,
    "withdrawn": false
  },
  "dataType": 1,
  "msg": "操作成功",
  "ok": true
}
```

## BOM 版本 · 新增外部已办记录

`POST /openapi/external-record/supplyBom`

仅允许读写应用。需单独授权该接口，账号仍受字段及记录范围限制。业务权限为 supply:bom:query 和 system:externalRecord:query 和 system:externalRecord:add。指定代办人须已获应用授权，否则返回 403 DELEGATE_DENIED。独立保存外部已办记录，不生成本地审批、库存、资金或其他业务单据。写入使用正文中的 externalId 和递增 sourceVersion，同版本同内容同操作返回原记录，旧版本或同版冲突拒绝。更正时，回传详情 version 可只传有权修改的列。未传 version 须填写单号、标题和办结时间。localEdited 为 true 时，更正或撤销须先核对详情并回传 version，否则返回 30038。referenceNo 和 referenceLineNo 用于对照。referenceNo 与 lines 省略则保留，分别用空字符串与空数组清空。lines 最多 100 行，quantity 为十进制字符串。需在 Webhook 中订阅本操作并允许开放调用，另授 system:webhook:send，显式传 X-Webhook-Notify: 1 才可入队。接收方按独立授权回查，ids 可能为空。回写时不传 Notify，使用 X-Webhook-Origin 传原事件 requestId。

`X-Webhook-Notify`（请求头，选填）、`X-Webhook-Origin`（请求头，选填）

### 请求示例

```json
{
  "body": {
    "completedAt": "2026-12-28 08:00:00",
    "docNo": "OA-2026-001",
    "externalId": "OA-2026-001",
    "lines": [
      {
        "itemCode": "DEMO-STYLE-01",
        "lineNo": "1",
        "quantity": "1.0000",
        "referenceLineNo": "1",
        "unit": "件"
      }
    ],
    "referenceNo": "REF-001",
    "sourceVersion": "1",
    "title": "外部审批完成"
  },
  "contentType": "application/json",
  "headers": {
    "X-App-Id": "<APP_ID>",
    "X-App-Key": "<APP_KEY>",
    "X-Request-Id": "<UNIQUE_REQUEST_ID>"
  },
  "method": "POST",
  "url": "/openapi/external-record/supplyBom"
}
```

### 成功返回

```json
{
  "code": 0,
  "data": "10001",
  "dataType": 1,
  "msg": "操作成功",
  "ok": true
}
```

### 业务操作通知

```json
{
  "ids": [
    "10001"
  ],
  "occurredAt": "2026-12-30T00:00:00Z",
  "operation": "POST /openapi/external-record/supplyBom",
  "requestId": "demo-event-01"
}
```

## BOM 版本 · 更正外部已办记录

`PUT /openapi/external-record/supplyBom`

仅允许读写应用。需单独授权该接口，账号仍受字段及记录范围限制。业务权限为 supply:bom:query 和 system:externalRecord:query 和 system:externalRecord:edit。指定代办人须已获应用授权，否则返回 403 DELEGATE_DENIED。独立保存外部已办记录，不生成本地审批、库存、资金或其他业务单据。写入使用正文中的 externalId 和递增 sourceVersion，同版本同内容同操作返回原记录，旧版本或同版冲突拒绝。更正时，回传详情 version 可只传有权修改的列。未传 version 须填写单号、标题和办结时间。localEdited 为 true 时，更正或撤销须先核对详情并回传 version，否则返回 30038。referenceNo 和 referenceLineNo 用于对照。referenceNo 与 lines 省略则保留，分别用空字符串与空数组清空。lines 最多 100 行，quantity 为十进制字符串。更正已有明细的单列时传 version 和 linePatches，每项包含原详情的零基 index 和要改的列，不可与 lines 同传。version 和 index 只接受整数或十进制整数文本，不接受小数或指数形式。需在 Webhook 中订阅本操作并允许开放调用，另授 system:webhook:send，显式传 X-Webhook-Notify: 1 才可入队。接收方按独立授权回查，ids 可能为空。回写时不传 Notify，使用 X-Webhook-Origin 传原事件 requestId。

`X-Webhook-Notify`（请求头，选填）、`X-Webhook-Origin`（请求头，选填）

### 请求示例

```json
{
  "body": {
    "completedAt": "2026-12-28 09:00:00",
    "docNo": "OA-2026-001",
    "externalId": "OA-2026-001",
    "lines": [
      {
        "itemCode": "DEMO-STYLE-01",
        "lineNo": "1",
        "quantity": "1.0000",
        "referenceLineNo": "1",
        "unit": "件"
      }
    ],
    "referenceNo": "REF-001",
    "sourceVersion": "2",
    "title": "外部审批完成（已更正）"
  },
  "contentType": "application/json",
  "headers": {
    "X-App-Id": "<APP_ID>",
    "X-App-Key": "<APP_KEY>",
    "X-Request-Id": "<UNIQUE_REQUEST_ID>"
  },
  "method": "PUT",
  "url": "/openapi/external-record/supplyBom"
}
```

### 成功返回

```json
{
  "code": 0,
  "data": "10001",
  "dataType": 1,
  "msg": "操作成功",
  "ok": true
}
```

### 业务操作通知

```json
{
  "ids": [
    "10001"
  ],
  "occurredAt": "2026-12-30T00:00:00Z",
  "operation": "PUT /openapi/external-record/supplyBom",
  "requestId": "demo-event-01"
}
```

## BOM 版本 · 恢复外部已办记录

`PUT /openapi/external-record/supplyBom/restoration`

仅允许读写应用。需单独授权该接口，账号仍受字段及记录范围限制。业务权限为 supply:bom:query 和 system:externalRecord:query 和 system:externalRecord:restore。指定代办人须已获应用授权，否则返回 403 DELEGATE_DENIED。独立保存外部已办记录，不生成本地审批、库存、资金或其他业务单据。写入使用正文中的 externalId 和递增 sourceVersion，同版本同内容同操作返回原记录，旧版本或同版冲突拒绝。更正时，回传详情 version 可只传有权修改的列。未传 version 须填写单号、标题和办结时间。localEdited 为 true 时，更正或撤销须先核对详情并回传 version，否则返回 30038。referenceNo 和 referenceLineNo 用于对照。referenceNo 与 lines 省略则保留，分别用空字符串与空数组清空。lines 最多 100 行，quantity 为十进制字符串。更正已有明细的单列时传 version 和 linePatches，每项包含原详情的零基 index 和要改的列，不可与 lines 同传。version 和 index 只接受整数或十进制整数文本，不接受小数或指数形式。需在 Webhook 中订阅本操作并允许开放调用，另授 system:webhook:send，显式传 X-Webhook-Notify: 1 才可入队。接收方按独立授权回查，ids 可能为空。回写时不传 Notify，使用 X-Webhook-Origin 传原事件 requestId。

`X-Webhook-Notify`（请求头，选填）、`X-Webhook-Origin`（请求头，选填）

### 请求示例

```json
{
  "body": {
    "externalId": "OA-2026-001",
    "reason": "来源恢复",
    "sourceVersion": "4"
  },
  "contentType": "application/json",
  "headers": {
    "X-App-Id": "<APP_ID>",
    "X-App-Key": "<APP_KEY>",
    "X-Request-Id": "<UNIQUE_REQUEST_ID>"
  },
  "method": "PUT",
  "url": "/openapi/external-record/supplyBom/restoration"
}
```

### 成功返回

```json
{
  "code": 0,
  "data": "10001",
  "dataType": 1,
  "msg": "操作成功",
  "ok": true
}
```

### 业务操作通知

```json
{
  "ids": [
    "10001"
  ],
  "occurredAt": "2026-12-30T00:00:00Z",
  "operation": "PUT /openapi/external-record/supplyBom/restoration",
  "requestId": "demo-event-01"
}
```

## BOM 版本 · 撤销外部已办记录

`PUT /openapi/external-record/supplyBom/withdrawal`

仅允许读写应用。需单独授权该接口，账号仍受字段及记录范围限制。业务权限为 supply:bom:query 和 system:externalRecord:query 和 system:externalRecord:withdraw。指定代办人须已获应用授权，否则返回 403 DELEGATE_DENIED。独立保存外部已办记录，不生成本地审批、库存、资金或其他业务单据。写入使用正文中的 externalId 和递增 sourceVersion，同版本同内容同操作返回原记录，旧版本或同版冲突拒绝。更正时，回传详情 version 可只传有权修改的列。未传 version 须填写单号、标题和办结时间。localEdited 为 true 时，更正或撤销须先核对详情并回传 version，否则返回 30038。referenceNo 和 referenceLineNo 用于对照。referenceNo 与 lines 省略则保留，分别用空字符串与空数组清空。lines 最多 100 行，quantity 为十进制字符串。更正已有明细的单列时传 version 和 linePatches，每项包含原详情的零基 index 和要改的列，不可与 lines 同传。version 和 index 只接受整数或十进制整数文本，不接受小数或指数形式。需在 Webhook 中订阅本操作并允许开放调用，另授 system:webhook:send，显式传 X-Webhook-Notify: 1 才可入队。接收方按独立授权回查，ids 可能为空。回写时不传 Notify，使用 X-Webhook-Origin 传原事件 requestId。

`X-Webhook-Notify`（请求头，选填）、`X-Webhook-Origin`（请求头，选填）

### 请求示例

```json
{
  "body": {
    "externalId": "OA-2026-001",
    "reason": "来源撤销",
    "sourceVersion": "3"
  },
  "contentType": "application/json",
  "headers": {
    "X-App-Id": "<APP_ID>",
    "X-App-Key": "<APP_KEY>",
    "X-Request-Id": "<UNIQUE_REQUEST_ID>"
  },
  "method": "PUT",
  "url": "/openapi/external-record/supplyBom/withdrawal"
}
```

### 成功返回

```json
{
  "code": 0,
  "data": "10001",
  "dataType": 1,
  "msg": "操作成功",
  "ok": true
}
```

### 业务操作通知

```json
{
  "ids": [
    "10001"
  ],
  "occurredAt": "2026-12-30T00:00:00Z",
  "operation": "PUT /openapi/external-record/supplyBom/withdrawal",
  "requestId": "demo-event-01"
}
```
