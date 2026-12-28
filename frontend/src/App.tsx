import {useEffect,useState} from 'react';
import {Activity,AlertTriangle,ArrowRight,Bot,Check,Circle,Plus,ShieldCheck,Sparkles,Target,Timer,Zap,LogIn,LogOut} from 'lucide-react';
type Task={id:string;title:string;priority:string;status:string;dueDate?:string;estimatedMinutes:number};
type Goal={id:string;title:string;outcome?:string;targetDate?:string;progressPercent:number};
type Approval={id:string;title:string;actionType:string;payloadPreview:string;status:string;expiresAt:string};
type AlertItem={id:string;title:string;severity:string;createdAt:string};
const API=import.meta.env.VITE_API_URL||'http://localhost:8080/api';
export default function App(){
 const[token,setToken]=useState('');const[username,setUsername]=useState('');const[password,setPassword]=useState('');const[confirmPassword,setConfirmPassword]=useState('');const[authMode,setAuthMode]=useState<'login'|'register'>('login');const[authMessage,setAuthMessage]=useState('');const[authBusy,setAuthBusy]=useState(false);
 const[tasks,setTasks]=useState<Task[]>([]);const[goals,setGoals]=useState<Goal[]>([]);const[approvals,setApprovals]=useState<Approval[]>([]);const[alerts,setAlerts]=useState<AlertItem[]>([]);const[title,setTitle]=useState('');const[goalTitle,setGoalTitle]=useState('');const[minutes,setMinutes]=useState(60);const[plan,setPlan]=useState<any>(null);const[message,setMessage]=useState('Sign in to load your private workspace');
 const headers=()=>({'Content-Type':'application/json',Authorization:'Bearer '+token});
 async function load(){const [t,g,a,n]=await Promise.all([fetch(API+'/tasks',{headers:headers()}),fetch(API+'/goals',{headers:headers()}),fetch(API+'/approvals',{headers:headers()}),fetch(API+'/notifications',{headers:headers()})]);if(t.ok)setTasks(await t.json());if(g.ok)setGoals(await g.json());if(a.ok)setApprovals(await a.json());if(n.ok)setAlerts(await n.json());setMessage('Connected · your private workspace');}
 useEffect(()=>{if(token)load().catch(()=>setMessage('Could not load workspace. Please sign in again.'));},[token]);
 async function auth(){
  if(authBusy)return;
  setAuthMessage('');
  const normalizedUsername=username.trim().toLowerCase();
  if(!normalizedUsername){setAuthMessage('Please enter your username.');return;}
  if(authMode==='register'&&!/^[a-z0-9._-]{3,30}$/.test(normalizedUsername)){setAuthMessage('Username must be 3–30 characters using letters, numbers, dots, underscores or hyphens.');return;}if(authMode==='login'&&normalizedUsername.length>254){setAuthMessage('Username is too long.');return;}
  if(!password){setAuthMessage('Please enter your password.');return;}
  if(authMode==='register'){
   if(password.length<8){setAuthMessage('Password must contain at least 8 characters.');return;}
   if(password.length>72){setAuthMessage('Password must be 72 characters or fewer.');return;}
   if(password!==confirmPassword){setAuthMessage('Passwords do not match. Please check both fields.');return;}
  }
  setAuthBusy(true);
  try{
   const endpoint=authMode==='register'?'/auth/register':'/auth/login';
   const body=authMode==='register'?{username:normalizedUsername,password,confirmPassword}:{username:normalizedUsername,password};
   const response=await fetch(API+endpoint,{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify(body)});
   const responseText=await response.text();
   let serverMessage=responseText;
   try{const parsed=JSON.parse(responseText);serverMessage=parsed.message||parsed.detail||parsed.error||responseText;}catch{}
   if(!response.ok)throw new Error(serverMessage||'Request failed ('+response.status+').');
   if(authMode==='login'){
    const data=JSON.parse(responseText);
    if(!data.accessToken)throw new Error('The server response did not contain an access token.');
    setToken(data.accessToken);setAuthMessage('');
   }else{
    setAuthMode('login');setPassword('');setConfirmPassword('');
    setAuthMessage(serverMessage||'Account created successfully. Please sign in.');
   }
  }catch(error){
   const detail=error instanceof Error?error.message:'Unexpected error. Please try again.';
   setAuthMessage(detail.includes('Failed to fetch')?'Cannot reach the FocusFlow backend. Check that the backend container is running.':detail);
  }finally{setAuthBusy(false);}
 }
 async function addTask(){if(!title.trim())return;const r=await fetch(API+'/tasks',{method:'POST',headers:headers(),body:JSON.stringify({title:title.trim(),priority:'MEDIUM',estimatedMinutes:25})});if(r.ok){const saved=await r.json();setTasks(x=>[...x,saved]);}setTitle('');}
 async function complete(t:Task){const r=await fetch(API+'/tasks/'+t.id+'/status',{method:'PATCH',headers:headers(),body:JSON.stringify({status:'DONE'})});if(r.ok)setTasks(x=>x.map(a=>a.id===t.id?{...a,status:'DONE'}:a));}
 async function addGoal(){if(!goalTitle.trim())return;const r=await fetch(API+'/goals',{method:'POST',headers:headers(),body:JSON.stringify({title:goalTitle})});if(r.ok){const saved=await r.json();setGoals(x=>[...x,saved]);}setGoalTitle('');}
 async function decide(a:Approval,decision:'APPROVED'|'REJECTED'){const r=await fetch(API+'/approvals/'+a.id+'/decision',{method:'POST',headers:headers(),body:JSON.stringify({decision})});if(r.ok){const updated=await r.json();setApprovals(x=>x.map(v=>v.id===a.id?updated:v));}}
 async function buildPlan(){try{const r=await fetch('http://localhost:8000/plan',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({available_minutes:minutes,tasks:tasks.map(t=>({title:t.title,priority:t.priority,due_date:t.dueDate||null,estimated_minutes:t.estimatedMinutes,status:t.status}))})});setPlan(await r.json());}catch{setPlan({warnings:['Agent service unavailable. Start Docker Compose.'],suggestions:[]});}}
 const done=tasks.filter(t=>t.status==='DONE').length;const overdue=tasks.filter(t=>t.status!=='DONE'&&t.dueDate&&t.dueDate<new Date().toISOString().slice(0,10)).length;const score=Math.round(done/Math.max(1,tasks.length)*100);
 if(!token)return <main className="auth-shell"><section className="auth-card">
  <div className="auth-brand"><span className="auth-logo"><Sparkles size={22}/></span><div><strong>FocusFlow AI</strong><small>Personal productivity command center</small></div></div>
  <div className="auth-heading"><span className="auth-eyebrow">{authMode==='login'?'WELCOME BACK':'GET STARTED'}</span><h1>{authMode==='login'?'Sign in':'Create account'}</h1><p>{authMode==='login'?'Enter your username and password to continue.':'Choose a username and create a password for your account.'}</p></div>
  <form className="auth-form" onSubmit={e=>{e.preventDefault();auth();}}>
   <label htmlFor="auth-username">Username</label>
   <input id="auth-username" name="username" type="text" autoComplete="username" autoCapitalize="none" spellCheck={false} minLength={3} maxLength={30} placeholder="Enter your username" value={username} onChange={e=>setUsername(e.target.value)} required/>
   <label htmlFor="auth-password">Password</label>
   <input id="auth-password" name="password" type="password" autoComplete={authMode==='login'?'current-password':'new-password'} minLength={authMode==='register'?8:1} maxLength={72} placeholder={authMode==='login'?'Enter your password':'At least 8 characters'} value={password} onChange={e=>setPassword(e.target.value)} required/>
   {authMode==='register'&&<><label htmlFor="auth-confirm-password">Confirm password</label><input id="auth-confirm-password" name="confirmPassword" type="password" autoComplete="new-password" minLength={8} maxLength={72} placeholder="Re-enter your password" value={confirmPassword} onChange={e=>setConfirmPassword(e.target.value)} required/><p className="auth-hint">Use at least 8 characters. Your password is securely hashed before storage.</p></>}
   <button className="auth-submit" type="submit" disabled={authBusy}>{authBusy?'Please wait…':authMode==='login'?'Sign in':'Create account'} <ArrowRight size={18}/></button>
   <p className="auth-message" role="alert" aria-live="polite">{authMessage}</p>
  </form>
  <div className="auth-switch">{authMode==='login'?<>New to FocusFlow? <button type="button" onClick={()=>{setAuthMessage('');setPassword('');setConfirmPassword('');setAuthMode('register');}}>Create an account</button></>:<>Already have an account? <button type="button" onClick={()=>{setAuthMessage('');setPassword('');setConfirmPassword('');setAuthMode('login');}}>Sign in</button></>}</div>
  <p className="auth-footer">Secure access to your goals, tasks and approvals.</p>
 </section></main>;
 return <main className="wrap"><header><div className="brand"><span className="logo"><Sparkles/></span><div><b>FocusFlow AI</b><small>Personal productivity command center</small></div></div><button className="link-button" onClick={()=>{setToken('');setTasks([]);setGoals([]);setAlerts([]);}}><LogOut size={16}/> Sign out</button></header><section className="hero"><div><label>YOUR GOALS. YOUR TIME. YOUR AGENTS.</label><h1>Make room for<br/><em>what matters.</em></h1><p>Set meaningful goals. Stay ahead of deadlines. Delegate the busywork — without giving up control.</p></div><div className="hero-card"><Sparkles/><small>WORKSPACE</small><b>{message}</b><span>Agents prepare. You approve.</span></div></section><section className="metrics"><article><Target/><small>Open tasks</small><strong>{tasks.length-done}</strong></article><article><Check/><small>Completed</small><strong>{done}</strong></article><article><AlertTriangle/><small>Overdue</small><strong>{overdue}</strong></article><article><Activity/><small>Progress indicator</small><strong>{score}<sub>/100</sub></strong></article></section><section className="grid"><article className="panel"><div className="heading"><div><label>EXECUTION</label><h2>Tasks & priorities</h2></div><span>{tasks.length-done} remaining</span></div><div className="add"><input value={title} onChange={e=>setTitle(e.target.value)} onKeyDown={e=>e.key==='Enter'&&addTask()} placeholder="What needs to get done?"/><button onClick={addTask}><Plus/></button></div>{tasks.map(t=><div className="task" key={t.id}><button className="tick" onClick={()=>complete(t)}>{t.status==='DONE'?<Check/>:<Circle/>}</button><div><b className={t.status==='DONE'?'strike':''}>{t.title}</b><small>{t.priority} · {t.estimatedMinutes} min {t.dueDate?'· Due '+t.dueDate:''}</small></div><span className={'tag '+t.priority.toLowerCase()}>{t.status==='DONE'?'DONE':t.priority}</span></div>)}</article><article className="panel agent"><div className="agent-head"><span className="bot"><Bot/></span><div><label>PLANNING AGENT</label><h2>Short on time?</h2></div></div><p>Tell your agent how much time you have. It proposes a plan for your review.</p><label>AVAILABLE TIME (MINUTES)</label><input className="minutes" type="number" min="1" max="1440" value={minutes} onChange={e=>setMinutes(+e.target.value)}/><button className="cta" onClick={buildPlan}>Prepare my plan <ArrowRight/></button>{plan&&<div className="proposal"><b><ShieldCheck/> Proposed plan · review required</b>{(plan.suggestions||[]).map((s:any)=><p key={s.task_index}>{s.title} · {s.minutes} min</p>)}{(plan.warnings||[]).map((w:string)=><p className="warn" key={w}>{w}</p>)}<button onClick={()=>setPlan(null)}>Dismiss proposal</button></div>}</article></section><section className="grid lower"><article className="panel"><Target/><div><label>GOAL TRACKER</label><h3>What are you working towards?</h3><div className="add"><input value={goalTitle} onChange={e=>setGoalTitle(e.target.value)} placeholder="Add a goal"/><button onClick={addGoal}><Plus/></button></div>{goals.map(g=><p key={g.id}>{g.title} · {g.progressPercent}%</p>)}</div></article><article className="panel"><ShieldCheck/><div><label>APPROVAL CENTER</label><h3>Actions waiting for you</h3>{approvals.filter(a=>a.status==='PENDING_APPROVAL').map(a=><div className="proposal" key={a.id}><b>{a.title}</b><p>{a.actionType}</p><p>{a.payloadPreview}</p><button onClick={()=>decide(a,'APPROVED')}>Approve</button> <button onClick={()=>decide(a,'REJECTED')}>Reject</button></div>)}{!approvals.some(a=>a.status==='PENDING_APPROVAL')&&<p>No pending approvals.</p>}</div></article><article className="panel"><AlertTriangle/><div><label>DEADLINE GUARDIAN</label><h3>Proactive alerts</h3>{alerts.slice(0,5).map(a=><p className="warn" key={a.id}>{a.severity}: {a.title}</p>)}{alerts.length===0&&<p>No deadline alerts right now.</p>}</div></article></section><footer><span>FOCUSFLOW AI</span><span>Agents suggest · You decide · External actions require approval</span></footer></main>;
}