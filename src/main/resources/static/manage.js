import {state as s,api,tip,copy,refresh,clearSession,fmt,date,catalog} from './ui.js'
const {ref,reactive,computed,onMounted}=Vue
const labels={keys:'令牌',channels:'渠道',vouchers:'兑换码',notices:'公告',users:'用户额度',logs:'请求详情'}
const heads={
 keys:['令牌名称','密钥','已用 / 上限（点）','过期时间','状态','操作'],
 channels:['渠道名称','类型','支持模型','优先级 / 权重','状态','操作'],
 users:['ID','用户名','角色','剩余额度','已消费','状态','操作'],
 vouchers:['兑换码','点数','生成时间','核销状态','核销用户','核销时间'],
 notices:['标题','内容','更新时间','状态','操作'],
 credits:['流水 ID','变动点数','来源','时间'],
 logs:['时间','模型','令牌','状态','Token','点数','耗时','操作']
}
export default {
 setup(){
   const p=s.page,base=['channels','users','notices','vouchers'].includes(p)?'admin/'+p:p
   const rows=ref([]),keys=ref([]),total=ref(0),page=ref(1),busy=ref(false),loading=ref(true)
   const form=ref({}),dialog=ref(''),redeem=ref(''),pass=reactive({oldPassword:'',password:''})
   const query=reactive({model:'',keyId:'',status:'',from:'',to:''})
   const title=labels[p],head=heads[p],name=id=>keys.value.find(k=>k.id===id)?.name||'#'+id
   async function load(){
     loading.value=true
     try{
       if(p==='credits'||p==='profile')await refresh()
       if(p==='logs'){
         const params=new URLSearchParams({page:page.value})
         for(const [k,v] of Object.entries(query))if(v)params.set(k,v)
         const result=await api('logs?'+params)
         rows.value=result.items;total.value=result.total
       }else if(p!=='profile')rows.value=await api(base)
     }finally{loading.value=false}
   }
   onMounted(async()=>{
     if(p==='logs')keys.value=await api('keys')
     await load()
   })
   async function search(n){page.value=n;await load()}
   function open(row){
     form.value={name:'',quota:0,expiresAt:'',models:'',kind:'MOCK_DEMO',priority:1,weight:100,baseUrl:'',enabled:true,
       published:true,title:'',body:'',count:1,amount:p==='users'?0:10000,...row}
     if(['keys','channels'].includes(p)){
       form.value.list=form.value.models?form.value.models.split(','):[]
       form.value.expiresAt=form.value.expiresAt?.slice(0,16)||''
     }
     dialog.value=p==='logs'?title:p==='users'?'调整额度':p==='vouchers'?'批量生成兑换码':(row?'编辑':'新增')+title
   }
   async function action(fn,message){
     if(busy.value)return
     busy.value=true
     try{
       await fn()
       dialog.value=''
       tip(message||'保存成功')
       await load()
       if(['channels','notices'].includes(p))await catalog()
     }finally{busy.value=false}
   }
   function save(){
     const f={...form.value}
     if(f.list) f.models=f.list.join(',')
     f.expiresAt=f.expiresAt||null
     if(p==='channels'&&!f.models){tip('至少选择一个模型');return}
     const path=base+(f.id?'/'+f.id:'')+(p==='users'?'/adjust':'')
     return action(()=>api(path,p==='keys'&&f.id?'PUT':'POST',f))
   }
   function toggle(r){
     const user=p==='users'
     return action(()=>api(base+'/'+r.id+(user?'/status':''),p==='channels'?'POST':'PUT',
       user?{enabled:!r.enabled}:{...r,enabled:!r.enabled}),'状态已更新')
   }
   function remove(r){
     if(confirm('确定删除令牌「'+r.name+'」？此操作无法撤销。'))return action(()=>api('keys/'+r.id,'DELETE'),'已删除')
   }
   async function stats(r){
     form.value={...r,...await api('keys/'+r.id+'/stats')}
     dialog.value='令牌统计'
   }
   async function test(r){
     if(r.kind==='REAL_OPENAI'&&!confirm('将向上游实际发送一次测试请求，可能产生费用。继续吗？'))return
     busy.value=true
     try{tip(await api(base+'/'+r.id+'/test','POST'))}finally{busy.value=false}
   }
   async function reveal(r){await copy(await api('keys/'+r.id+'/reveal','POST'))}
   function charge(){return action(async()=>{await api('redeem','POST',{code:redeem.value});redeem.value=''},'兑换成功')}
   async function change(){
     await api('password','PUT',pass)
     clearSession();tip('密码已更新，请重新登录')
   }
   function status(r){
     if(!r.enabled)return '已停用'
     if(r.expiresAt&&new Date(r.expiresAt)<=new Date())return '已过期'
     if(r.quota&&r.spent>=r.quota)return '已耗尽'
     return '已启用'
   }
   return {p,s,title,head,rows,keys,total,page,busy,loading,form,dialog,redeem,pass,query,name,search,open,save,toggle,remove,stats,test,reveal,charge,change,status,fmt,date,copy}
 },
 template:`
 <form class="card profile" v-if="p==='profile'" @submit.prevent="change">
  <h3>{{s.user.username}} · {{s.user.role}}</h3><p>注册时间 {{date(s.user.createdAt)}}</p>
  <h3>修改登录密码</h3>
  <label>当前密码<input required type="password" autocomplete="current-password" v-model="pass.oldPassword"></label>
  <label>新密码<input type="password" required autocomplete="new-password" minlength="8" maxlength="64" placeholder="8–64 位密码" v-model="pass.password"></label>
  <button class="primary">更新密码</button>
 </form>
 <template v-else>
  <form v-if="p==='credits'" @submit.prevent="charge" class="card charge">
   <h3>当前余额 · {{fmt(s.user.balance)}} 点</h3>
   <div class="row"><input required v-model.trim="redeem" placeholder="输入管理员发放的兑换码"><button class="primary" :disabled="busy">立即兑换</button></div>
  </form>
  <form v-if="p==='logs'" class="card row filters" @submit.prevent="search(1)">
   <select v-model="query.model"><option value="">全部模型</option><option v-for="m in s.models" :value="m.code">{{m.name}}</option></select>
   <select v-model="query.keyId"><option value="">全部令牌</option><option v-for="k in keys" :value="k.id">{{k.name}}</option></select>
   <input type="number" min="100" max="599" placeholder="状态码" v-model="query.status">
   <input aria-label="起始日期" type="date" v-model="query.from">至<input aria-label="结束日期" type="date" v-model="query.to">
   <button class="primary">查询</button>
  </form>
  <section class="card data">
   <div class="between"><h3>{{p==='credits'?'额度流水':p==='logs'?'请求记录':p==='users'?'全部用户':title+'列表'}}</h3>
    <button v-if="['keys','notices','channels','vouchers'].includes(p)" class="primary" @click="open()"><i-con n="plus"/>{{p==='vouchers'?'批量生成':'新增'+title}}</button>
   </div>
   <div class="scroll" v-if="rows.length">
    <table><thead><tr><th v-for="h in head">{{h}}</th></tr></thead>
     <tbody><tr v-for="r in rows" :key="r.id">
      <template v-if="p==='keys'">
       <td>{{r.name}}<small>#{{r.id}}</small></td>
       <td><button class="link code" @click="reveal(r)" title="复制完整令牌">{{r.masked}}<i-con n="copy"/></button></td>
       <td>{{fmt(r.spent)}} / {{r.quota?fmt(r.quota):'不限'}}</td><td>{{date(r.expiresAt)}}</td>
      </template>
      <template v-if="p==='channels'">
       <td>{{r.name}}<small>{{r.masked}}</small></td><td>{{r.kind}}<small>{{r.baseUrl}}</small></td>
       <td class="cell">{{r.models.split(',').join(' · ')}}</td><td>{{r.priority}} / {{r.weight}}</td>
      </template>
      <template v-if="p==='users'">
       <td>#{{r.id}}</td><td>{{r.username}}</td><td>{{r.role}}</td><td>{{fmt(r.balance)}}</td><td>{{fmt(r.spent)}}</td>
      </template>
      <template v-if="['keys','channels','users'].includes(p)">
       <td><span class="status" :class="{off:status(r)!=='已启用'}">{{status(r)}}</span></td>
       <td><div class="row ops">
        <button class="link" @click="open(r)">{{p==='users'?'调额':'编辑'}}</button>
        <button v-if="p!=='users'||r.id!==s.user.id" class="link" :disabled="busy" @click="toggle(r)">{{r.enabled?'停用':'启用'}}</button>
        <button class="link" v-if="p==='channels'" :disabled="busy" @click="test(r)">测试</button>
        <template v-if="p==='keys'"><button class="link" @click="stats(r)">统计</button><button class="link danger" @click="remove(r)">删除</button></template>
       </div></td>
      </template>
      <template v-if="p==='credits'"><td>#{{r.id}}</td><td>{{r.amount>0?'+':''}}{{fmt(r.amount)}}</td><td>{{r.reason}}</td><td>{{date(r.createdAt)}}</td></template>
      <template v-if="p==='vouchers'">
       <td><button class="link code" @click="copy(r.code)">{{r.code}} <i-con n="copy"/></button></td><td>{{fmt(r.amount)}}</td>
       <td>{{date(r.createdAt)}}</td><td>{{r.usedBy?'已核销':'未使用'}}</td><td>{{r.usedBy?'#'+r.usedBy:'—'}}</td><td>{{r.usedAt?date(r.usedAt):'—'}}</td>
      </template>
      <template v-if="p==='notices'">
       <td>{{r.title}}</td><td class="cell">{{r.body}}</td><td>{{date(r.updatedAt)}}</td><td>{{r.published?'已发布':'草稿'}}</td><td><button class="link" @click="open(r)">编辑</button></td>
      </template>
      <template v-if="p==='logs'">
       <td>{{date(r.createdAt)}}</td><td>{{r.model}}</td><td>{{name(r.keyId)}}</td><td :class="{danger:r.status!==200}">{{r.status}}</td>
       <td>{{fmt(r.promptTokens+r.completionTokens)}}</td><td>{{fmt(r.cost)}}</td><td>{{r.latency}} ms</td><td><button class="link" @click="open(r)">详情</button></td>
      </template>
     </tr></tbody>
    </table>
   </div>
   <empty v-else :label="loading?'读取中…':'暂无记录'"/>
   <div class="row pager" v-if="p==='logs'">共 {{total}} 条 <button :disabled="page<=1" @click="search(page-1)">上一页</button>{{page}}<button :disabled="page*10>=total" @click="search(page+1)">下一页</button></div>
  </section>
 </template>

 <div v-if="dialog" class="mask" @click.self="dialog=''" @keydown.esc="dialog=''">
  <form class="card sheet" @submit.prevent="save" role="dialog" aria-modal="true">
   <div class="between"><h3>{{dialog}}</h3><button type="button" class="subtle" aria-label="关闭" @click="dialog=''"><i-con n="close"/></button></div>
   <template v-if="dialog==='令牌统计'">
    <p>{{form.name}} · {{fmt(form.requests)}} 次请求</p><p>累计消耗 {{fmt(form.spent)}} 点 · 剩余 {{form.quota?fmt(form.quota-form.spent)+' 点':'不限'}}</p>
    <p>模型权限 {{form.models||'全部模型'}}</p>
   </template>
   <template v-else-if="p==='logs'">
    <p class="code">{{form.trace}}</p><p>{{date(form.createdAt)}} · HTTP {{form.status}}</p>
    <p>{{form.model}} · 令牌 {{name(form.keyId)}} · 渠道 {{form.channelId||'—'}}</p>
    <p>输入 {{form.promptTokens}} / 输出 {{form.completionTokens}} Tokens</p>
    <p>耗时 {{form.latency}} ms · 消耗 {{form.cost}} 点</p><p>{{form.detail}}</p>
   </template>
   <template v-else>
    <template v-if="['channels','keys'].includes(p)">
     <label>{{title}}名称<input required v-model.trim="form.name" maxlength="60"></label>
     <template v-if="p==='keys'">
      <label>过期时间（留空为永久）<input type="datetime-local" v-model="form.expiresAt"></label>
      <label>额度上限（0 为不限）<input required type="number" min="0" max="9000000000000" v-model.number="form.quota"></label>
     </template>
     <template v-else>
      <label>渠道类型<select v-model="form.kind"><option>MOCK_DEMO</option><option>REAL_OPENAI</option></select></label>
      <template v-if="form.kind==='REAL_OPENAI'">
       <label>Base URL<input type="url" required placeholder="https://api.openai.com/v1" v-model.trim="form.baseUrl"></label>
       <label>API Key<input type="password" autocomplete="off" :required="!form.masked" :placeholder="form.masked?'留空以保留 '+form.masked:'sk-…'" v-model.trim="form.apiKey"></label>
      </template>
      <div class="row"><label>优先级（高优先）<input type="number" min="0" max="9999" required v-model.number="form.priority"></label>
       <label>权重<input type="number" min="1" max="10000" required v-model.number="form.weight"></label></div>
     </template>
     <p>{{p==='keys'?'模型白名单（不选为全部）':'支持模型（至少一项）'}}</p>
     <div class="checks"><label v-for="m in s.models"><input type="checkbox" :value="m.code" v-model="form.list">{{m.name}}</label></div>
     <label class="row"><input type="checkbox" v-model="form.enabled">启用{{title}}</label>
    </template>
    <template v-if="p==='notices'">
     <label>标题<input maxlength="80" required v-model.trim="form.title"></label>
     <label>正文<textarea maxlength="2000" rows="6" required v-model.trim="form.body"></textarea></label>
     <label class="row"><input type="checkbox" v-model="form.published">立即发布</label>
    </template>
    <template v-if="p==='vouchers'">
     <label>数量<input type="number" min="1" max="100" required v-model.number="form.count"></label>
     <label>每张点数<input type="number" min="1" max="1000000000" required v-model.number="form.amount"></label>
    </template>
    <template v-if="p==='users'">
     <p>{{form.username}} · 余额 {{fmt(form.balance)}} 点</p>
     <label>增减点数（负数扣减）<input type="number" required v-model.number="form.amount"></label>
    </template>
    <div class="row footer"><button type="button" @click="dialog=''">取消</button><button class="primary" :disabled="busy">{{p==='vouchers'?'生成':'保存'}}</button></div>
   </template>
  </form>
 </div>`
}
