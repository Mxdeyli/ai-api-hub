import {state as s,api,refresh,fmt} from './ui.js'
const {ref,onMounted,onBeforeUnmount,watch,nextTick}=Vue
let loaded
function loadCharts(){
 return loaded ||= new Promise((resolve,reject)=>{
   const script=document.createElement('script')
   script.src='/vendor/echarts.min.js'
   script.onload=resolve
   script.onerror=()=>reject(new Error('图表资源加载失败'))
   document.head.append(script)
 })
}
export default {
 setup(){
  const stats=ref([]),trend=ref(null),pie=ref(null)
  let chart,donut,data,observer
  function render(){
    if(!data||!trend.value)return
    const textStyle={color:s.theme==='light'?'#67738a':'#bccae3'}
    const colors=['#386aff','#20bca3','#9b7cff','#ffae49','#f17789','#62c4fa']
    chart.setOption({color:colors,tooltip:{trigger:'axis'},legend:{textStyle},textStyle,
      grid:{left:12,right:12,top:52,bottom:8,containLabel:true},
      xAxis:{type:'category',data:data.dates,boundaryGap:true},
      yAxis:[{type:'value',minInterval:1,splitLine:{lineStyle:{opacity:.18}}},{type:'value',splitLine:{show:false}}],
      series:[{name:'调用次数',type:'bar',barMaxWidth:22,data:data.counts,itemStyle:{borderRadius:[5,5,0,0]}},
      {name:'Token',type:'line',yAxisIndex:1,smooth:true,data:data.usage}]})
    donut.setOption({color:colors,textStyle,tooltip:{trigger:'item'},legend:{bottom:0,type:'scroll',textStyle},
     series:[{type:'pie',radius:['49%','71%'],center:['50%','43%'],label:{show:false},data:Object.entries(data.models).map(([name,value])=>({name,value}))}],
     title:{text:Object.keys(data.models).length?'':'暂无调用',left:'center',top:'39%',textStyle:{...textStyle,fontSize:14}}})
  }
  onMounted(async()=>{
   const [d]=await Promise.all([api('dashboard'),refresh(),loadCharts()])
   if(!trend.value)return
   data=d
   stats.value=[['剩余额度',fmt(s.user.balance)+' 点','wallet'],['累计消耗',fmt(s.user.spent)+' 点','bolt'],['今日请求数',fmt(d.counts[6]),'chart'],['7 日平均响应',fmt(d.average)+' ms','time']]
   chart=echarts.init(trend.value)
   donut=echarts.init(pie.value)
   observer=new ResizeObserver(()=>{chart.resize();donut.resize()})
   observer.observe(trend.value);observer.observe(pie.value)
   render()
  })
  watch(()=>s.theme,render)
  onBeforeUnmount(()=>{observer?.disconnect();chart?.dispose();donut?.dispose()})
  return {stats,s,trend,pie}
 },
 template:`<div class="tiles summary"><div class="card" v-for="[key,value,icon] in stats">
  <div class="between">{{key}} <i-con :n="icon"/></div><strong>{{value}}</strong></div></div>
  <div class="charts">
   <section class="card"><h3>近 7 日调用与 Token 用量</h3><div class="chart" ref="trend"></div></section>
   <section class="card"><h3>模型调用占比</h3><div class="chart" ref="pie"></div></section>
  </div>
  <div class="card"><div class="between"><h3>平台公告</h3><a class="link" href="#keys">管理令牌 →</a></div>
   <article v-for="a in s.notices" class="notice"><b>{{a.title}}</b><p>{{a.body}}</p></article><empty v-if="!s.notices.length"/></div>`
}
