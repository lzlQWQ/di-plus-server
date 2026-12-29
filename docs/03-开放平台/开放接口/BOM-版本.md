# BOM 版本

[返回分类](README.md) · [认证与错误处理](../开放平台接入指南.md)

以下是结构示例。按实际权限和环境替换示例值，应用密钥仅随请求头发送。文件上传使用 multipart/form-data。

## 导出动态字段或维护模板

`GET /openapi/pageFields/supplyBom/export`

允许只读或读写应用。需单独授权该接口，账号仍受字段及记录范围限制。业务权限为 supply:bom:query 和 supply:bom:export

`keyword`（查询，选填）、`extensionFilter`（查询，选填）、`template`（查询，选填）

### 请求示例

```json
{
  "headers": {
    "X-App-Id": "<APP_ID>",
    "X-App-Key": "<APP_KEY>",
    "X-Request-Id": "<UNIQUE_REQUEST_ID>"
  },
  "method": "GET",
  "url": "/openapi/pageFields/supplyBom/export"
}
```

### 成功返回

```json
"HTTP 200 · Content-Disposition: attachment; filename=demo.xlsx · 二进制文件"
```

## 读取动态字段与布局

`GET /openapi/pageFields/supplyBom/extensions`

允许只读或读写应用。需单独授权该接口，账号仍受字段及记录范围限制。业务权限为 supply:bom:query

### 请求示例

```json
{
  "headers": {
    "X-App-Id": "<APP_ID>",
    "X-App-Key": "<APP_KEY>",
    "X-Request-Id": "<UNIQUE_REQUEST_ID>"
  },
  "method": "GET",
  "url": "/openapi/pageFields/supplyBom/extensions"
}
```

### 成功返回

```json
{
  "code": 0,
  "data": {
    "buttons": [
      "示例"
    ],
    "fields": [
      {
        "create": true,
        "edit": true,
        "options": [
          {
            "code": "DEMO-01",
            "id": "10001"
          }
        ]
      }
    ],
    "revision": 1,
    "staffFilters": [
      {
        "create": true,
        "edit": true,
        "options": [
          {
            "code": "DEMO-01",
            "id": "10001"
          }
        ]
      }
    ]
  },
  "dataType": 1,
  "msg": "操作成功",
  "ok": true
}
```

## 筛选动态字段记录

`GET /openapi/pageFields/supplyBom/page`

允许只读或读写应用。需单独授权该接口，账号仍受字段及记录范围限制。业务权限为 supply:bom:query

`keyword`（查询，选填）、`extensionFilter`（查询，选填）、`page`（查询，选填）、`size`（查询，选填）、`ids`（查询，选填）

### 请求示例

```json
{
  "headers": {
    "X-App-Id": "<APP_ID>",
    "X-App-Key": "<APP_KEY>",
    "X-Request-Id": "<UNIQUE_REQUEST_ID>"
  },
  "method": "GET",
  "url": "/openapi/pageFields/supplyBom/page"
}
```

### 成功返回

```json
{
  "code": 0,
  "data": {
    "rows": [
      {
        "code": "DEMO-01",
        "editable": true,
        "extensions": {},
        "id": "10001",
        "label": "示例",
        "version": 1
      }
    ],
    "total": 1
  },
  "dataType": 1,
  "msg": "操作成功",
  "ok": true
}
```

## BOM 版本打印预览

`GET /openapi/pageFields/supplyBom/print-preview`

允许只读或读写应用。需单独授权该接口，账号仍受字段及记录范围限制。业务权限为 supply:bom:query 和 supply:bom:print。ids 传 1 至 20 个不同的已保存记录主键。仅返回有权查看的打印列，任一越权整批拒绝。

`ids`（查询，必填）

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
    "ids": "10001,10002"
  },
  "url": "/openapi/pageFields/supplyBom/print-preview"
}
```

### 成功返回

```json
{
  "code": 0,
  "data": {
    "documents": [
      {
        "fields": [
          {
            "label": "编号",
            "value": "DEMO-01"
          }
        ],
        "sections": []
      }
    ],
    "title": "BOM 版本"
  },
  "dataType": 1,
  "msg": "操作成功",
  "ok": true
}
```

## 关联字段选项

`GET /openapi/supply/Bom/options/{field}`

允许只读或读写应用。需单独授权该接口，账号仍受字段及记录范围限制。业务权限为 supply:bom:query

`field`（路径，必填）、`parent`（查询，选填）、`keyword`（查询，选填）

### 请求示例

```json
{
  "headers": {
    "X-App-Id": "<APP_ID>",
    "X-App-Key": "<APP_KEY>",
    "X-Request-Id": "<UNIQUE_REQUEST_ID>"
  },
  "method": "GET",
  "url": "/openapi/supply/Bom/options/styleId"
}
```

### 成功返回

```json
{
  "code": 0,
  "data": [
    {
      "batch": "LOT-01",
      "label": "示例",
      "remaining": "示例",
      "value": "示例"
    }
  ],
  "dataType": 1,
  "msg": "操作成功",
  "ok": true
}
```

## 列表

`GET /openapi/supply/Bom/page`

允许只读或读写应用。需单独授权该接口，账号仍受字段及记录范围限制。业务权限为 supply:bom:query

`pageNum`（查询，必填）、`pageSize`（查询，必填）、`headerFilters[0].field`（查询，选填）、`headerFilters[0].value`（查询，选填）、`headerSort.field`（查询，选填）、`headerSort.asc`（查询，选填）、`extensionFilter`（查询，选填）、`keyword`（查询，选填）、`status`（查询，选填）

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
  "url": "/openapi/supply/Bom/page"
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
        "bizDate": "2026-12-25",
        "id": "10001",
        "name": "示例",
        "status": "DRAFT",
        "styleId": "10001",
        "version": 1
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

## 可选版本

`GET /openapi/supply/Bom/versions`

允许只读或读写应用。需单独授权该接口，账号仍受字段及记录范围限制。业务权限为 supply:bom:transfer 和 supply:bom:query 和 order:productionorder:query 和 product:item:query

`styleId`（查询，必填）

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
    "styleId": "10001"
  },
  "url": "/openapi/supply/Bom/versions"
}
```

### 成功返回

```json
{
  "code": 0,
  "data": [
    {
      "batch": "LOT-01",
      "label": "示例",
      "remaining": "示例",
      "value": "示例"
    }
  ],
  "dataType": 1,
  "msg": "操作成功",
  "ok": true
}
```

## 详情

`GET /openapi/supply/Bom/{id}`

允许只读或读写应用。需单独授权该接口，账号仍受字段及记录范围限制。业务权限为 supply:bom:query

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
  "url": "/openapi/supply/Bom/10001"
}
```

### 成功返回

```json
{
  "code": 0,
  "data": {
    "bizDate": "2026-12-25",
    "id": "10001",
    "name": "示例",
    "status": "DRAFT",
    "styleId": "10001",
    "version": 1
  },
  "dataType": 1,
  "msg": "操作成功",
  "ok": true
}
```

## 版本快照

`GET /openapi/supply/Bom/{id}/snapshot`

允许只读或读写应用。需单独授权该接口，账号仍受字段及记录范围限制。业务权限为 supply:bom:transfer 和 supply:bom:query 和 order:productionorder:query 和 product:item:query

`id`（路径，必填）、`styleId`（查询，必填）、`substitute`（查询，选填）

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
    "styleId": "10001"
  },
  "url": "/openapi/supply/Bom/10001/snapshot"
}
```

### 成功返回

```json
{
  "code": 0,
  "data": [
    {
      "accessoryFlag": "false",
      "materialId": "10001",
      "quantity": "1.2"
    }
  ],
  "dataType": 1,
  "msg": "操作成功",
  "ok": true
}
```

## 导入动态字段更新

`POST /openapi/pageFields/supplyBom/import`

仅允许读写应用。需单独授权该接口，账号仍受字段及记录范围限制。业务权限为 supply:bom:query 和 supply:bom:update 和 supply:bom:import

### 请求示例

```json
{
  "body": {
    "file": "@demo.xlsx"
  },
  "contentType": "multipart/form-data",
  "headers": {
    "X-App-Id": "<APP_ID>",
    "X-App-Key": "<APP_KEY>",
    "X-Request-Id": "<UNIQUE_REQUEST_ID>"
  },
  "method": "POST",
  "url": "/openapi/pageFields/supplyBom/import"
}
```

### 成功返回

```json
{
  "code": 0,
  "data": 1,
  "dataType": 1,
  "msg": "操作成功",
  "ok": true
}
```

## BOM 版本按钮通知

`POST /openapi/pageFields/supplyBom/webhook-events`

仅允许读写应用。需单独授权该接口，账号仍受字段及记录范围限制。业务权限为 supply:bom:query 和 design:supplyBom:webhook 和 system:webhook:send

### 请求示例

```json
{
  "body": {
    "button": "列表·独立发送",
    "ids": [
      "10001",
      "10002"
    ],
    "revision": 5
  },
  "contentType": "application/json",
  "headers": {
    "X-App-Id": "<APP_ID>",
    "X-App-Key": "<APP_KEY>",
    "X-Request-Id": "<UNIQUE_REQUEST_ID>"
  },
  "method": "POST",
  "url": "/openapi/pageFields/supplyBom/webhook-events"
}
```

### 成功返回

```json
{
  "code": 0,
  "data": "ff3ab671-41af-4833-81c0-5a801c9c3332",
  "dataType": 1,
  "msg": "操作成功",
  "ok": true
}
```

## 新建

`POST /openapi/supply/Bom`

仅允许读写应用。需单独授权该接口，账号仍受字段及记录范围限制。业务权限为 supply:bom:add 和 supply:bom:query

### 请求示例

```json
{
  "body": {
    "values": {
      "bizDate": "2026-12-25",
      "name": "示例",
      "styleId": "10001"
    }
  },
  "contentType": "application/json",
  "headers": {
    "X-App-Id": "<APP_ID>",
    "X-App-Key": "<APP_KEY>",
    "X-Request-Id": "<UNIQUE_REQUEST_ID>"
  },
  "method": "POST",
  "url": "/openapi/supply/Bom"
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

## 审核

`POST /openapi/supply/Bom/transitions/approve`

仅允许读写应用。需单独授权该接口，账号仍受字段及记录范围限制。业务权限为 supply:bom:approve 和 supply:bom:query

### 请求示例

```json
{
  "body": {
    "id": "10001",
    "version": 1
  },
  "contentType": "application/json",
  "headers": {
    "X-App-Id": "<APP_ID>",
    "X-App-Key": "<APP_KEY>",
    "X-Request-Id": "<UNIQUE_REQUEST_ID>"
  },
  "method": "POST",
  "url": "/openapi/supply/Bom/transitions/approve"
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

## 冲销

`POST /openapi/supply/Bom/transitions/reverse`

仅允许读写应用。需单独授权该接口，账号仍受字段及记录范围限制。业务权限为 supply:bom:reverse 和 supply:bom:query

### 请求示例

```json
{
  "body": {
    "id": "10001",
    "version": 1
  },
  "contentType": "application/json",
  "headers": {
    "X-App-Id": "<APP_ID>",
    "X-App-Key": "<APP_KEY>",
    "X-Request-Id": "<UNIQUE_REQUEST_ID>"
  },
  "method": "POST",
  "url": "/openapi/supply/Bom/transitions/reverse"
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

## 作废

`POST /openapi/supply/Bom/transitions/void`

仅允许读写应用。需单独授权该接口，账号仍受字段及记录范围限制。业务权限为 supply:bom:void 和 supply:bom:query

### 请求示例

```json
{
  "body": {
    "id": "10001",
    "version": 1
  },
  "contentType": "application/json",
  "headers": {
    "X-App-Id": "<APP_ID>",
    "X-App-Key": "<APP_KEY>",
    "X-Request-Id": "<UNIQUE_REQUEST_ID>"
  },
  "method": "POST",
  "url": "/openapi/supply/Bom/transitions/void"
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

## 修改记录动态字段

`PUT /openapi/pageFields/supplyBom/values`

仅允许读写应用。需单独授权该接口，账号仍受字段及记录范围限制。业务权限为 supply:bom:query 和 supply:bom:update

### 请求示例

```json
{
  "body": {
    "id": "10001",
    "revision": 1,
    "values": {},
    "version": 1
  },
  "contentType": "application/json",
  "headers": {
    "X-App-Id": "<APP_ID>",
    "X-App-Key": "<APP_KEY>",
    "X-Request-Id": "<UNIQUE_REQUEST_ID>"
  },
  "method": "PUT",
  "url": "/openapi/pageFields/supplyBom/values"
}
```

### 成功返回

```json
{
  "code": 0,
  "data": 1,
  "dataType": 1,
  "msg": "操作成功",
  "ok": true
}
```

## 修改

`PUT /openapi/supply/Bom`

仅允许读写应用。需单独授权该接口，账号仍受字段及记录范围限制。业务权限为 supply:bom:update 和 supply:bom:query

### 请求示例

```json
{
  "body": {
    "id": "10001",
    "values": {
      "bizDate": "2026-12-25",
      "name": "示例",
      "styleId": "10001"
    },
    "version": 1
  },
  "contentType": "application/json",
  "headers": {
    "X-App-Id": "<APP_ID>",
    "X-App-Key": "<APP_KEY>",
    "X-Request-Id": "<UNIQUE_REQUEST_ID>"
  },
  "method": "PUT",
  "url": "/openapi/supply/Bom"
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
