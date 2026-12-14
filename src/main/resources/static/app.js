import {state as s,toast,api,tip,refresh,clearSession,catalog,Icon,Empty} from './ui.js'
import {Portal,Login} from './portal.js'
import Dashboard from './dashboard.js'
import Manage from './manage.js'
import Playground from './play.js'

const {ref,computed,onMounted,watch}=Vue
const main={home:['首页','home'],models:['模型广场','layers'],docs:['接入文档','book'],play:['在线调试','chat']}
const consolePages={dashboard:['数据概览','grid'],keys:['API 令牌','key'],play:main.play,logs:['调用日志','logs'],credits:['额度充值','wallet'],profile:['个人中心','user']}
const admin={channels:['上游渠道','layers'],users:['用户管理','users'],vouchers:['兑换码管理','gift'],notices:['系统公告','bell']}
const pages={...main,...consolePages,...admin,login:['登录'],register:['注册']}
const app=Vue.createApp({
 components:{Portal,Login,Dashboard,Manage,Playground},
 setup(){
   const menu=ref(false),open=ref(false),ready=ref(false)
   const isAdmin=computed(()=>s.user?.role==='ADMIN')
   const panel=computed(()=>Object.hasOwn(consolePages,s.page)||Object.hasOwn(admin,s.page))
   function route(){
     menu.value=open.value=false
     let next=location.hash.slice(1)
     if(!Object.hasOwn(pages,next)) next='home'
     if(!s.user&&(Object.hasOwn(consolePages,next)||Object.hasOwn(admin,next))){
       s.target=next
       next='login'
     }else if(s.user&&(['login','register'].includes(next)||(!isAdmin.value&&Object.hasOwn(admin,next)))) next='dashboard'
     if(next!==location.hash.slice(1)&&next!=='home') history.replaceState(null,'','#'+next)
     if(s.user) s.target='dashboard'
     s.page=next
     document.title=pages[next][0]+' · 智联中转 AI API Hub'
     window.scrollTo(0,0)
     if(ready.value) catalog().catch(e=>tip(e.message))
   }
   async function logout(){
     try{await api('logout','POST')}finally{s.target='dashboard';clearSession();route()}
   }
   watch(()=>s.theme,v=>{localStorage.theme=v;document.documentElement.dataset.theme=v},{immediate:true})
   onMounted(async()=>{
     try{
       await catalog()
       if(sessionStorage.jwt) await refresh()
     }finally{
       route()
       ready.value=true
       addEventListener('hashchange',route)
     }
   })
   return {s,main,pages,consolePages,admin,toast,panel,isAdmin,menu,open,logout,ready}
 },
 template:`
 <header><div class="wrap top">
   <a href="#home" class="brand"><img src="/img/logo.svg" width="37" height="37" alt="">智联中转</a>
   <nav :class="{open}"><a v-for="(v,k) in main" :href="'#'+k" :class="{active:s.page===k}" @click="open=false">{{v[0]}}</a></nav>
   <div class="row tools">
     <button class="subtle round" aria-label="切换主题" @click="s.theme=s.theme==='light'?'dark':'light'"><i-con :n="s.theme==='light'?'moon':'sun'"/></button>
     <template v-if="!s.user"><a class="login" href="#login" @click="s.target='dashboard'">登录</a><a class="btn primary" href="#register">免费注册 <i-con n="arrow"/></a></template>
     <template v-else><a class="btn primary" href="#dashboard"><i-con n="grid"/>控制台</a><button class="subtle" title="退出登录" aria-label="退出登录" @click="logout"><i-con n="logout"/></button></template>
     <button class="mobile subtle" aria-label="导航" @click="open=!open"><i-con n="menu"/></button>
   </div>
 </div></header>
 <template v-if="ready">
 <portal v-if="!panel&&!['login','register'].includes(s.page)" :key="s.page"/>
 <login v-else-if="!panel" :key="s.page"/>
 <div v-else-if="s.user" class="workspace">
   <aside :class="{visible:menu}">
    <div class="identity"><b>{{s.user.username.slice(0,1).toUpperCase()}}</b><div>{{s.user.username}}<small>{{isAdmin?'管理员':'普通用户'}}</small></div></div>
    <template v-for="(group,i) in (isAdmin?[consolePages,admin]:[consolePages])">
     <small>{{i===0?'工作空间':'管理后台'}}</small>
     <a v-for="(v,k) in group" :href="'#'+k" @click="menu=false" :class="{active:s.page===k}"><i-con :n="v[1]"/>{{v[0]}}</a>
    </template>
   </aside>
   <main>
    <div class="row title"><button class="mobile" @click="menu=!menu">菜单 <i-con n="menu"/></button><h2>{{pages[s.page][0]}}</h2></div>
    <dashboard v-if="s.page==='dashboard'"/>
    <playground v-else-if="s.page==='play'"/>
    <manage v-else :key="s.page"/>
   </main>
 </div>
 </template>
 <div class="toast" role="status" v-if="toast">{{toast}}</div>`
})
app.component('i-con',Icon).component('empty',Empty)
app.config.errorHandler=(err)=>{tip(err.message||'操作失败');console.error(err)}
app.mount('#app')
