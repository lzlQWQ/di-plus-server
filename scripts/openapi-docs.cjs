// 用授权的本地测试会话逐模块核对接口。只读目录，不实际提交示例业务请求。
const { mkdir, readFile, writeFile } = require('node:fs/promises');
const { join } = require('node:path');
const assert = require('node:assert/strict');

async function publish(query, directory) {
  const catalog = '/open-platform/catalog';
  const groups = await query('GET', catalog);
  assert(groups.length && groups.every(g => g.category && g.name && g.count && !g.key));
  const seen = new Set();
  const files = new Map();
  const index = ['# 开放平台分组接口手册', '',
    '从[接入指南](../开放平台接入指南.md)了解认证、授权和错误处理。所有示例只使用合成值，实际调用时请替换主键、版本和业务字段，按单据状态及关联权限准备数据。每次请求都要使用新的 X-Request-Id。', '',
    '在「系统管理 → 开放平台 → 接入文档」选择模块和操作可查看参数、必填项、字段模型、错误响应和下载单接口 OpenAPI 文件。', '',
    '档案互通的接收与回执查询仅限应用自己的账号调用，携带 X-Act-As 会返回 403 ENDPOINT_DENIED。其他接口显式指定 X-Act-As 时必须先授权该代办人，否则返回 403 DELEGATE_DENIED。示例中的来源标识按资源绑定，X-Source-Version 与本地业务版本分别维护。外部已办记录使用正文中的来源标识和版本。', '',
    '业务操作通知仅在明确订阅、允许开放触发、具备发送权并传入 X-Webhook-Notify 时可入队。回调只含元数据，回写请传 X-Webhook-Origin 并省略通知头。', ''];
  let category;
  for(const group of groups) {
    if(category !== group.category) {
      category = group.category;
      index.push('## '+category,'');
    }
    const routes = await query('GET',catalog+'/routes?group='+encodeURIComponent(group.name));
    assert.equal(routes.length, Number(group.count),group.name);
    const file = group.name.replace(/[<>:"/\\|?* ]/g,'-')+'.md';
    assert(!files.has(file));
    index.push('- ['+group.name+']('+file+') · '+routes.length+' 项');
    const archiveSync = group.name === '档案互通';
    const guide = '../开放平台接入指南.md' + (archiveSync ? '#档案互通' : '');
    const intro = archiveSync ? '以下示例只使用合成值，应用密钥仅随请求头发送。' :
      '以下是结构示例。按实际权限和环境替换示例值，应用密钥仅随请求头发送。文件上传使用 multipart/form-data。';
    const lines = ['# '+group.name, '', '[返回分类](README.md) · [认证与错误处理]('+guide+')', '', intro,''];
    for(const item of routes) {
      const {key}=item;
      assert.equal(item.group,group.name);
      assert(!seen.has(key) && item.title.trim() && item.permissions.length,key);
      seen.add(key);
      const [verb,path]=key.split(' ');
      assert(path.startsWith('/openapi/'),key);
      const doc=await query('GET',catalog+'/document?key='+encodeURIComponent(key));
      assert.deepEqual(Object.keys(doc.paths),[path]);
      const op=doc.paths[path][verb.toLowerCase()];
      // 同一控制器展开的不同单据和动作必须拥有独立路径与权限，避免文档和实际授权错位。
      assert.deepEqual(op['x-open-grants'],[item],key+' 文档与授权不一致');
      assert(!/\{(?:kind|transition|matchAction)\}/.test(path),key+' 未按业务动作展开');
      for (const status of [400,401,403,409,429]) {
        const error=op.responses[status]?.content?.['application/json']?.example;
        assert(error?.ok===false && error.code===status && error.msg,key+' 缺少错误示例 '+status);
      }
      const input=op['x-request-example'], output=op['x-response-example'];
      assert(input && input.method===verb && input.url.startsWith('/openapi/') && !input.url.includes('{'),key);
      assert(input.headers['X-App-Id'] && input.headers['X-App-Key'] && input.headers['X-Request-Id'],key);
      assert(op.responses['200'] && output && op.description && op.summary,key);
      if (op.requestBody?.required) assert(input.body && Object.keys(input.body).length,key);
      const headers=new Map(op.parameters.filter(p=>p.in==='header').map(p=>[p.name,p]));
      const ownAccountOnly = key==='POST /openapi/archive-sync/apply' || key==='GET /openapi/archive-sync/receipt';
      assert.equal(archiveSync,ownAccountOnly,key+' 档案互通分组与专用账号规则不一致');
      if (ownAccountOnly) {
        assert(!headers.has('X-Act-As') && !Object.hasOwn(input.headers,'X-Act-As'),key);
        assert(op.description.includes('仅限应用自己的账号调用，禁止代办。'),key);
      } else {
        assert(headers.get('X-Act-As')?.description?.includes('403 DELEGATE_DENIED'),key);
      }
      for (const p of op.parameters) {
        if(p.in==='query' && p.required) assert(Object.hasOwn(input.query,p.name),key);
        if(p.in==='header' && p.required) assert(input.headers[p.name],key+' 缺少请求头示例 '+p.name);
      }
      const lookup=op['x-source-lookup-example'];
      if(headers.has('X-Source-Id')) {
        assert(input.headers['X-Source-Id'] && input.headers['X-Source-Version'] && input.body,key);
        assert.equal(Boolean(lookup),verb==='POST',key);
        assert(!path.startsWith('/openapi/external-record/'),key);
      }
      if(lookup) {
        assert.equal(lookup.request.method,'POST',key);
        assert.equal(lookup.request.url,path,key);
        assert.equal(lookup.request.headers['X-Source-Lookup'],'true',key);
        assert.equal(lookup.request.headers['X-Source-Id'],input.headers['X-Source-Id'],key);
        assert(!Object.hasOwn(lookup.request,'body') && !Object.hasOwn(lookup.request.headers,'X-Source-Version'),key);
        assert(lookup.response.data.id && lookup.response.data.version && op.responses[404],key);
      }
      const event=op['x-webhook-example'];
      if(event) {
        assert(headers.has('X-Webhook-Notify') && headers.has('X-Webhook-Origin'),key);
        assert.equal(event.operation,key);
        assert.deepEqual(Object.keys(event).sort(),['ids','occurredAt','operation','requestId'],key);
      }
      for(const m of JSON.stringify(doc).matchAll(/"#\/components\/schemas\/([^"]+)"/g)) {
        assert(doc.components.schemas[m[1]],key+' 缺失模型 '+m[1]);
      }
      const example=v=>JSON.stringify(v,(k,x)=>x && typeof x==='object' && !Array.isArray(x)?
          Object.fromEntries(Object.entries(x).sort(([a],[b])=>a<b?-1:a>b?1:0)):x,2);
      lines.push('## '+item.title,'','`'+key+'`','',op.description,'');
      const params=op.parameters.filter(p=>p.in!=='header' || p.name.startsWith('X-Source-') || p.name.startsWith('X-Webhook-'));
      if(params.length)lines.push(params.map(p=>'`'+p.name+'`（'+({path:'路径',query:'查询',header:'请求头'})[p.in]+'，'
        +(p.required?'必填':p.name==='X-Source-Version'?'来源写入必填':'选填')+'）').join('、'),'');
      const resultTitle = op.deprecated && output.ok === false ? '### 停用后的拒绝示例' : '### 成功返回';
      lines.push('### 请求示例','','```json',example(input),'```','',resultTitle,'','```json',example(output),'```','');
      if(lookup) lines.push('### 按来源回查','','```json',example(lookup),'```','');
      if(event) lines.push('### 业务操作通知','','```json',example(event),'```','');
    }
    files.set(file,lines.join('\n'));
  }
  files.set('README.md',index.join('\n')+'\n');
  if(directory) {
    await mkdir(directory,{recursive:true});
    for (const [file,contents] of files) {
      // 全量核对后只写入内容变更的手册，保留其他模块的换行格式与修改时间。
      const path=join(directory,file);
      const previous=await readFile(path,'utf8').catch(error=>{
        if(error.code!=='ENOENT') throw error;
        return '';
      });
      if(previous.replaceAll('\r\n','\n')!==contents) await writeFile(path,contents,'utf8');
    }
  }
  console.log('已校验 '+groups.length+' 个模块、'+seen.size+' 项接口，逐项核对授权键、参数、示例和模型引用。');
}
module.exports = {publish};
if(require.main===module) {
  const base = new URL(process.env.DIPLUS_DOC_ORIGIN || 'http://127.0.0.1:8300');
  assert(['localhost','127.0.0.1'].includes(base.hostname) && process.env.DIPLUS_DOC_TOKEN,'请设置本机开发会话环境变量');
  publish(async(method,path)=>{
    const response=await fetch(base.origin+'/admin'+path,{method,redirect:'error',headers:{Authorization:'Bearer '+process.env.DIPLUS_DOC_TOKEN}});
    const result=await response.json();
    assert(response.ok && result.code===0,'请核对会话和接口文档查看权限');
    return result.data;
  },process.argv.includes('--write')?join(__dirname,'../docs/03-开放平台/开放接口'):undefined)
    .catch(error=>{ console.error(error.message); process.exitCode=1; });
}
