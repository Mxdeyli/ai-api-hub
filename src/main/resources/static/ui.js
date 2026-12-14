const {ref,reactive}=Vue
export const state=reactive({user:null,models:[],notices:[],channels:0,calls:0,page:'home',target:'dashboard',theme:localStorage.theme||'light',selected:''})
export const toast=ref('')
let timer
export function tip(text){
  toast.value=text
  clearTimeout(timer)
  timer=setTimeout(()=>toast.value='',3200)
}
export function clearSession(){
  sessionStorage.removeItem('jwt')
  state.user=null
  location.hash='login'
}
export async function api(path,method='GET',data){
  const res=await fetch('/api/'+path,{method,headers:{'Content-Type':'application/json',Authorization:'Bearer '+(sessionStorage.jwt||'')},body:JSON.stringify(data)})
  const body=await res.json()
  if(res.status===401&&!path.startsWith('public/')) clearSession()
  if(!res.ok) throw new Error(body.message||'请求失败')
  return body.data
}
export async function refresh(){state.user=await api('me')}
export async function catalog(){Object.assign(state,await api('public/catalog'))}
export const fmt=n=>Number(n||0).toLocaleString('zh-CN')
export const date=s=>s?s.replace('T',' ').slice(0,19):'永久'
export async function copy(s){
  try{await navigator.clipboard.writeText(s);tip('已复制到剪贴板')}
  catch{window.prompt('请手动复制',s)}
}
export const icons={
  home:'M3 10 12 3l9 7v10H3Z M9 20v-7h6v7',
  arrow:'M4 12h16m-6-6 6 6-6 6',
  book:'M12 6Q7 3 2 5v14q5-2 10 1 5-3 10-1V5q-5-2-10 1v14',
  grid:'M3 3h7v7H3zm11 0h7v7h-7zM3 14h7v7H3zm11 0h7v7h-7z',
  chat:'M3 4h18v13H9l-6 4z M8 9h8M8 13h5',
  chart:'M4 3v17h17M8 15v-4m5 4V5m5 10V8',
  key:'M14 14a6 6 0 1 0-4-4l-8 8v4h5v-3h3v-2z M16 8h.2',
  wallet:'M20 8V6H5a2 2 0 0 1 0-4h12v4M3 4v15a2 2 0 0 0 2 2h15V9h-6a3 3 0 0 0 0 6h6M15 12h.2',
  user:'M5 21v-2a7 5 0 0 1 14 0v2 M12 3a4 4 0 1 0 .01 0',
  users:'M3 20a6 5 0 0 1 12 0 M9 4a4 4 0 1 0 .01 0 M16 5a4 4 0 0 1 0 7m2 3q4 1 4 5',
  gift:'M4 10h16v11H4zm-2-4h20v4H2zm10 0v15M12 6Q8-2 5 3q-1 3 7 3 8 0 7-3-3-5-7 3',
  layers:'m2 8 10-5 10 5-10 5zm0 4 10 5 10-5M2 16l10 5 10-5',
  bell:'M4 17h16l-2-4V9A6 6 0 0 0 6 9v4zM10 21h4',
  plus:'M4 12h16M12 4v16', close:'M5 5l14 14M19 5 5 19',
  logs:'M5 3h14v18H5zM9 8h6m-6 4h6m-6 4h3',
  copy:'M9 8h12v13H9zM5 16H3V3h12v2',
  code:'m7 7-5 5 5 5m10-10 5 5-5 5m-3-13-4 16',
  shield:'M12 2 3 6v5q0 7 9 11 9-4 9-11V6zM8 12l3 3 5-6',
  bolt:'M14 2 4 14h7l-1 8 10-12h-7z',
  sun:'M12 7a5 5 0 1 0 .01 0M12 2v1m0 18v1M2 12h1m18 0h1M5 5l1 1m12 12 1 1M5 19l1-1M18 6l1-1',
  moon:'M20 15A9 9 0 0 1 9 3a9 9 0 1 0 11 12Z',
  send:'M2 3 22 12 2 21l4-9zM6 12h15', menu:'M3 6h18M3 12h18M3 18h18',
  logout:'M10 3H4v18h6M9 12h12m-4-4 4 4-4 4',
  time:'M12 3a9 9 0 1 0 .01 0M12 7v5l3 2',
  globe:'M12 2a10 10 0 1 0 .01 0M2 12h20M12 2q-9 10 0 20 9-10 0-20'
}
export const Icon={props:['n'],setup:()=>({icons}),template:'<svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round" stroke-linecap="round" aria-hidden="true"><path :d="icons[n]"/></svg>'}
export const Empty={props:['label'],template:'<div class="empty"><img src="/img/empty.svg" alt=""><div>{{label||"暂无数据"}}</div><slot/></div>'}
