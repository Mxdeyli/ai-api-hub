import {state as s,api,tip,fmt} from './ui.js'
const {ref,onMounted,onBeforeUnmount,computed,watch,nextTick}=Vue
export default {
 setup(){
   const keys=ref([]),key=ref(null),model=ref(''),system=ref(''),temp=ref(0.7)
   const input=ref(''),messages=ref([]),busy=ref(false),box=ref(null),elapsed=ref(0),bill=ref(null),error=ref('')
   let stop,timer
   const options=computed(()=>s.models.filter(m=>m.enabled && key.value && (!key.value.models||key.value.models.split(',').includes(m.code))))
   watch(options,models=>{
     model.value=models.find(m=>m.code===s.selected)?.code||models[0]?.code||''
   })
   onMounted(async()=>{
     keys.value=(await api('keys')).filter(k=>k.enabled&&(!k.expiresAt||new Date(k.expiresAt)>new Date())&&(!k.quota||k.quota>k.spent))
     key.value=keys.value.find(k=>!k.models||k.models.split(',').includes(s.selected))||keys.value[0]
   })
   function reset(){messages.value=[];bill.value=null;elapsed.value=0;error.value=''}
   function scroll(){nextTick(()=>{if(box.value)box.value.scrollTop=box.value.scrollHeight})}
   async function send(){
     if(!input.value.trim()||!model.value||busy.value)return
     const start=performance.now()
     busy.value=true;error.value='';bill.value=null;elapsed.value=0
     stop=new AbortController()
     timer=setInterval(()=>elapsed.value=Math.round(performance.now()-start),100)
     messages.value.push({role:'user',content:input.value.trim()})
     input.value=''
     const history=messages.value.filter(m=>m.content&&!m.failed).map(({role,content})=>({role,content}))
     if(system.value)history.unshift({role:'system',content:system.value})
     messages.value.push({role:'assistant',content:''})
     const reply=messages.value.at(-1)
     scroll()
     try{
       const sk=await api('keys/'+key.value.id+'/reveal','POST')
       const res=await fetch('/v1/chat/completions',{method:'POST',signal:stop.signal,
         headers:{Authorization:'Bearer '+sk,'Content-Type':'application/json'},
         body:JSON.stringify({model:model.value,messages:history,temperature:temp.value,stream:true,stream_options:{include_usage:true}})})
       if(!res.ok)throw new Error((await res.json()).error.message)
       const reader=res.body.pipeThrough(new TextDecoderStream()).getReader()
       let buffer=''
       while(true){
         const {value,done}=await reader.read()
         if(done)break
         const lines=(buffer+value).split('\n')
         buffer=lines.pop()
         for(const line of lines){
           const payload=line.slice(5).trim()
           if(!line.startsWith('data:')||payload==='[DONE]')continue
           const chunk=JSON.parse(payload)
           if(chunk.error)throw new Error(chunk.error.message)
           if(chunk.hub)bill.value={...chunk.hub,...chunk.usage}
           reply.content+=chunk.choices?.[0]?.delta?.content||''
           scroll()
         }
       }
       if(!bill.value)throw new Error('未收到结算结果，请查看调用日志')
     }catch(e){
       reply.failed=true
       error.value=e.name==='AbortError'?'已停止接收，请在调用日志确认结算状态':e.message
     }finally{
       clearInterval(timer)
       elapsed.value=bill.value?.latency_ms??Math.round(performance.now()-start)
       busy.value=false;scroll()
     }
   }
   onBeforeUnmount(()=>{stop?.abort();clearInterval(timer)})
   return {keys,key,model,options,system,temp,input,messages,busy,send,box,elapsed,bill,error,reset,cancel:()=>stop?.abort()}
 },
 template:`<div class="play">
  <div class="card settings">
   <h3>请求参数</h3>
   <fieldset :disabled="busy">
    <label>API 令牌<select v-model="key" @change="reset"><option v-for="k in keys" :value="k">{{k.name}} · {{k.masked}}</option></select></label>
    <a v-if="!keys.length" class="link" href="#keys">创建可用令牌 →</a>
    <label>模型<select v-model="model" @change="reset"><option v-for="m in options" :value="m.code">{{m.name}}</option></select></label>
    <small v-if="key&&!model">该令牌暂无可用模型</small>
    <label>系统提示词<textarea v-model="system" rows="4" placeholder="你是一名编程助手…"></textarea></label>
    <label>Temperature · {{temp}}<input type="range" min="0" max="2" step=".1" v-model.number="temp"></label>
   </fieldset>
   <small>流式响应 · 仿真渠道不执行真实推理</small>
  </div>
  <div class="card conversation">
   <div class="between"><h3>{{model||'新对话'}}</h3><button class="link" :disabled="busy" @click="reset">清空对话</button></div>
   <div class="messages" ref="box"><empty v-if="!messages.length" label="选择令牌和模型，发送第一条消息"/>
    <div v-for="m in messages" :class="['bubble',m.role]">{{m.content||(busy?'正在生成…':'未收到内容')}}</div>
    <p v-if="error" class="danger">{{error}}</p>
   </div>
   <small>本次耗时 {{elapsed}} ms · {{bill?bill.total_tokens+' Tokens · 消耗 '+bill.cost+' 点'+(bill.estimated?'（估算）':''):'等待结算'}}</small>
   <div class="row"><textarea v-model="input" :disabled="busy" rows="2" placeholder="输入消息，Enter 发送" @keydown.enter.exact.prevent="!$event.isComposing && send()"></textarea>
   <button v-if="busy" @click="cancel">停止</button><button v-else class="primary" aria-label="发送" :disabled="!model||!input.trim()" @click="send"><i-con n="send"/></button></div>
  </div></div>`
}
