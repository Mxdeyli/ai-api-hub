import {state as s,copy,fmt,api,tip} from './ui.js'
import {examples} from './examples.js'
const {ref,computed}=Vue

export const Portal={
 setup(){
   const search=ref(''),status=ref(''),vendor=ref(''),lang=ref('curl')
   const available=computed(()=>s.models.filter(m=>m.enabled))
   const vendors=computed(()=>[...new Set(s.models.map(m=>m.vendor))])
   const list=computed(()=>s.page==='home'?available.value.slice(0,4):s.models.filter(m=>
     (!vendor.value||m.vendor===vendor.value)&&(!status.value||String(m.enabled)===status.value)&&
     (m.name+m.code+m.vendor+m.tags).toLowerCase().includes(search.value.trim().toLowerCase())))
   function play(m){s.selected=m.code;location.hash='play'}
   const features=[
     ['code','统一接口','沿用 OpenAI SDK，切换模型只需更改模型名称。'],
     ['layers','灵活路由','按优先级和权重分配请求，支持仿真与真实渠道。'],
     ['shield','精细权限','为每个令牌独立设置模型白名单、有效期与消费上限。'],
     ['chart','用量可查','按模型分析调用趋势，追踪每一次请求的耗时与费用。']]
   return {s,copy,fmt,examples,lang,list,available,vendors,search,status,vendor,play,features,base:location.origin+'/v1'}
 },
 template:`
 <div v-if="s.page==='home'" class="sky">
   <div class="wrap hero">
    <div class="intro">
     <span class="eyebrow"><span class="led"></span>兼容 OpenAI API</span>
     <h1>一个接口，<br>连接<span class="gradient">全球 AI 模型</span></h1>
     <p>统一接入 GPT、Claude、Gemini、DeepSeek 等主流模型。<br>灵活路由、按量计费，让 AI 应用开发更简单。</p>
     <div class="row actions">
       <a class="btn primary" href="#dashboard">开始使用 <i-con n="arrow"/></a>
       <a class="btn" href="#docs"><i-con n="book"/>接入文档</a>
     </div>
    </div>
    <img class="gateway" src="/img/gateway.svg" alt="智联中转网关连接六家模型厂商">
   </div>
   <div class="wrap stats">
    <div v-for="item in [['layers',available.length,'可用模型'],['globe',vendors.length,'模型厂商'],['bolt',s.channels,'已启用渠道'],['chart',fmt(s.calls),'累计请求']]">
      <span class="glyph"><i-con :n="item[0]"/></span><div><strong>{{item[1]}}</strong><small>{{item[2]}}</small></div>
    </div>
   </div>
 </div>
 <div class="wrap portal">
  <section v-if="s.page!=='docs'">
   <div class="between">
    <h2>{{s.page==='home'?'热门模型':'模型广场'}}</h2>
    <a v-if="s.page==='home'" class="link" href="#models">查看全部模型 <i-con n="arrow"/></a>
   </div>
   <template v-if="s.page==='models'">
    <p>按 Token 计费 · 1× 表示每 Token 1 点。能力标签为模型参考信息，仿真渠道只返回演示文本。</p>
    <div class="row filters">
     <input placeholder="搜索名称、厂商或能力" v-model="search">
     <select v-model="vendor"><option value="">全部厂商</option><option v-for="v in vendors">{{v}}</option></select>
     <select v-model="status"><option value="">全部状态</option><option value="true">可用</option><option value="false">不可用</option></select>
    </div>
   </template>
   <div class="tiles">
    <article v-for="m in list" class="card model" :key="m.id">
     <div class="row"><img class="vendor" :src="'/img/'+m.vendor+'.svg'" alt=""><div><h3>{{m.name}}</h3><small>{{m.vendor}}</small></div></div>
     <div class="tags"><span v-for="tag in m.tags.split(',')">{{tag}}</span></div>
     <div class="between"><small>上下文 {{m.contextSize}}K</small><span class="status" :class="{off:!m.enabled}">{{m.enabled?'可用':'不可用'}}</span></div>
     <div class="between rates">输入 {{m.inputRate}}× · 输出 {{m.outputRate}}×
       <button v-if="m.enabled" class="link" @click="play(m)">调试 <i-con n="arrow"/></button>
     </div>
     <button v-if="s.page==='models'" class="subtle code" @click="copy(m.code)">{{m.code}} <i-con n="copy"/></button>
    </article>
   </div>
   <empty v-if="!list.length" label="没有匹配的模型"/>
   <p class="hint">扣费点数 = 输入 Token × 输入倍率 + 输出 Token × 输出倍率，均为实验模拟额度。</p>
  </section>
  <section v-if="s.page==='home'">
   <h2>平台特性</h2>
   <div class="tiles"><article v-for="f in features" class="card"><span class="glyph"><i-con :n="f[0]"/></span><h3>{{f[1]}}</h3><p>{{f[2]}}</p></article></div>
  </section>
  <section v-if="s.page!=='models'">
   <h2>{{s.page==='docs'?'接入文档':'快速接入'}}</h2>
   <p>在 <a class="link" href="#keys">API 令牌</a> 中创建密钥，将其保存为环境变量 HUB_KEY。Base URL 为 <button class="link" @click="copy(base)">{{base}} <i-con n="copy"/></button></p>
   <div class="snippet"><div class="between"><div class="row"><button v-for="(_,k) in examples" :class="{selected:k===lang}" @click="lang=k">{{k}}</button></div>
    <button @click="copy(examples[lang])"><i-con n="copy"/>复制</button></div><pre>{{examples[lang]}}</pre></div>
   <div v-if="s.page==='docs'" class="card prose">
    <h3>调用方式</h3><p>curl 示例适用于 Bash，Python 示例需安装 openai，Java 示例使用 JDK 17。请求头使用 Authorization: Bearer sk-…，JSON 请求使用 Content-Type: application/json。</p>
    <h3>GET /v1/models</h3><p>列出当前令牌可用的模型。可在模型广场点击模型标识复制。</p>
    <h3>POST /v1/chat/completions</h3><p>必填 model、messages。设置 "stream": true 开启 SSE，读取 choices[0].delta.content，直到 [DONE]。追加 "stream_options": {"include_usage":true} 在末尾获取 usage 与 hub.cost。上游缺少用量时按字符数估算。流中出现 error 表示请求未成功结算。</p>
    <h3>常见错误</h3><p>401 令牌无效或过期 · 402 余额不足 · 403 无权调用 · 404 模型不存在 · 429 超出令牌上限 · 502 上游请求失败 · 503 无渠道。</p>
   </div>
  </section>
  <section v-if="s.notices.length&&s.page==='home'"><h2>平台公告</h2><article v-for="a in s.notices" class="card notice"><h3>{{a.title}}</h3><p>{{a.body}}</p></article></section>
  <footer>智联中转 · AI API Hub</footer>
 </div>`
}

export const Login={
 setup(){
   const username=ref(''),password=ref(''),busy=ref(false)
   async function submit(){
     busy.value=true
     try{
       const data=await api('public/'+s.page,'POST',{username:username.value,password:password.value})
       sessionStorage.jwt=data.jwt
       s.user=data.user
       location.hash=s.target||'dashboard'
     } finally{busy.value=false}
   }
   return {s,submit,username,password,busy}
 },
 template:`<div class="auth"><form class="card" @submit.prevent="submit">
  <img src="/img/logo.svg" width="48" alt=""><h2>{{s.page==='login'?'登录智联中转':'创建账号'}}</h2>
  <label>用户名<input required v-model.trim="username" pattern="[a-zA-Z0-9_]{3,32}" placeholder="3–32 位字母、数字或下划线" autocomplete="username"></label>
  <label>密码<input required type="password" v-model="password" minlength="8" maxlength="64" placeholder="8–64 位密码" :autocomplete="s.page==='login'?'current-password':'new-password'"></label>
  <button class="primary" :disabled="busy">{{s.page==='login'?'登录':'注册并登录'}}</button>
  <p v-if="s.page==='login'">没有账号？ <a class="link" href="#register">免费注册</a></p>
  <p v-else>已有账号？ <a class="link" href="#login">返回登录</a></p>
 </form></div>`
}
