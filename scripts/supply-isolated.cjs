const assert=require('node:assert/strict');
(async()=>{
// 仅用于可丢弃的本机隔离库。此用例会真实占用演示订单额度和生成库存流水。
const token = process.env.DI_PLUS_QA_TOKEN;
assert.ok(token && process.env.DI_PLUS_QA_ISOLATED==='YES','请确认隔离库并提供临时会话');
const a=async (method,uri,data)=>{
 const response=await fetch("http://127.0.0.1:18492/admin"+uri,{method,redirect:"error",
   headers:{Authorization:"Bearer "+token,"Content-Type":"application/json"},body:data?JSON.stringify(data):undefined});
 const body=await response.json();
 if(body.code!==0)throw Error(method+" "+uri+" "+body.code+" "+body.msg);
 return body.data;
};
const get=u=>a("GET","/supply/"+u), post=(u,data)=>a("POST","/supply/"+u,data),options=(k,f,p="")=>get(k+"/options/"+f+(p?"?parent="+p:""));
const run=String(Date.now()).slice(-7);
const add=async(k,values)=>{const id=await post(k,{values:{bizDate:"2026-12-24",...values}});return get(k+'/'+id)}
const act=async(k,{id,version},action)=>{await post(k+'/transitions/'+action,{id,version});return get(k+'/'+id)};
const make=async(k,data,book=false)=>{let r=await add(k,data);assert.equal(r.status,'DRAFT');r=await act(k,r,'approve');assert.equal(r.status,'APPROVED');if(book){r=await act(k,r,'post');assert.equal(r.status,'POSTED')}console.log(k,r.status,r.balance??'',r.amount??'');return r};
const fail=async(p,s)=>{try{await p}catch(e){assert.ok(e.message.includes(s),e.message);console.log('blocked',s);return}throw Error("should fail "+s)};
assert.ok((await options('Receipt','purchaseId')).some(v=>v.value==='860724000002051'&&v.label.includes('DEMO-AC-01')));
const operation=(await options('Rate','processId'))[0];
assert.ok(operation,'请在隔离库预置一个启用的外发工序');
const root=(await a('GET','/basic/warehouse/tree')).find(row=>row.root);
assert.ok(root,'缺少仓库档案根节点');
const warehouseId=await a('POST','/basic/warehouse',{parentId:root.id,code:'WH-'+run,name:'原料试验仓'+run,type:9,warehouseType:1,enabled:true});
assert.ok(warehouseId,'新仓不在账号查询范围，请检查仓库授权');
const binId=await a('POST','/basic/location',{warehouseId,code:'A-01-'+run,name:'原料区一号架',enabled:true});
assert.ok(binId,'未取得新库位编号');
const purchaseId='860724000002051',productionId='860724000002401',batch='QA'+run;
const receipt=await make('Receipt',{warehouseId,purchaseId,batch,quantity:'25'});
await fail(add('Receipt',{warehouseId,purchaseId,batch,quantity:'1001'}),'收货超过');
const quality=await make('Quality',{sourceId:receipt.id,quantity:'25',rejected:'3',defect:'缺边'});
await make('Reject',{sourceId:quality.id,quantity:'3'});
await fail(add('Inbound',{sourceId:quality.id,binId,quantity:'23'}),'超过来源');
const lot=await make('Inbound',{sourceId:quality.id,binId,quantity:'22'},true),sourceId=lot.id;
assert.equal(lot.balance,'22');
await make('Return',{sourceId,quantity:'2'},true);
const extra=await make('Extra',{sourceId,productionId,reason:'破损',quantity:'2'},true);
await fail(add('Refund',{sourceId:extra.id,quantity:'3'}),'退料超过');
await make('Refund',{sourceId:extra.id,quantity:'1'},true);
assert.equal((await get('Inbound/'+sourceId)).balance,'19');
const subjectId=(await make('Subject',{name:'应付'+run,category:'负债'})).id;
const st=await make('Settlement',{sourceId,subjectId,quantity:'10'},true);
const accountId=(await options('Payment','accountId'))[0].value;
const py=await make('Payment',{sourceId:st.id,accountId,amount:'1'},true);
await fail(add('Payment',{sourceId:st.id,accountId,amount:st.amount}),'未付余额');
await act('Payment',py,'reverse');
await act('Settlement',st,'reverse');
await fail(act('Inbound',lot,'reverse'),'下游');
const styleId='860723000000303',bom=await make('Bom',{styleId,name:'R'+run});
assert.ok(bom.revision.length>0);
const originalId=bom.revision[0].materialId,materialId=(await options('Substitute','materialId')).find(v=>v.value!==originalId).value;
await make('Substitute',{sourceId:bom.id,originalId,materialId,quantity:'1.2'});
const factoryId='860723000000611', lineId=(await options('Schedule','lineId',factoryId))[0].value;
const rate=await make('Rate',{processId:operation.value,factoryId,price:'5.21'});
// 与 demo.sql 缝制一组的日容量一致。若同日已排演示 80 件，仍可排本次 2 件。
const schedule=await make('Schedule',{factoryId,lineId,productionId,capacity:'120',quantity:'2'});
await make('Progress',{sourceId:schedule.id,quantity:'2',rejected:'0'});
const os=await make('Outsource',{sourceId:rate.id,productionId,quantity:'2',dueDate:'2027-01-01'});
const ok=await make('Accept',{sourceId:os.id,quantity:'2',rejected:'1'});
assert.equal(ok.amount,'5.21');
const demand='860724000002400/860724000002412/860724000002402';
const hold=await make('Hold',{sourceId,demand,quantity:'2'});
await make('Issue',{sourceId,demand,reservationId:hold.id,quantity:'1'},true);
await make('Transit',{purchaseId,demand,quantity:'2'});
const stock=await get('Inbound/inventory?pageNum=1&pageSize=10&id='+sourceId);
assert.equal(stock.list[0].balance,'18');
assert.ok(stock.list[0].movements.length>=5);
const snapshot=await get('Bom/'+bom.id+'/snapshot?styleId='+styleId);
assert.ok(snapshot.length>0);
console.log('分批收货、库存、BOM、生产和结算联调通过');
})().catch(e=>{console.error(e.stack);process.exitCode=1})
