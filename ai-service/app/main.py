from datetime import date
from typing import Literal
from fastapi import FastAPI
from pydantic import BaseModel, Field
app=FastAPI(title="FocusFlow Agent Service",version="0.1.0")
class TaskContext(BaseModel):
 title:str
 priority:Literal['LOW','MEDIUM','HIGH','CRITICAL']='MEDIUM'
 due_date:date|None=None
 estimated_minutes:int=Field(default=25,ge=1,le=1440)
 status:str='TODO'
class PlanRequest(BaseModel):
 available_minutes:int=Field(ge=1,le=1440)
 tasks:list[TaskContext]
 user_goal:str|None=None
@app.get('/health')
def health(): return {'status':'ok'}
@app.post('/plan')
def plan(r:PlanRequest):
 ranked=sorted(enumerate(r.tasks),key=lambda x:(x[1].due_date or date.max,{'CRITICAL':0,'HIGH':1,'MEDIUM':2,'LOW':3}[x[1].priority]))
 chosen=[];left=r.available_minutes
 for i,t in ranked:
  if t.status!='DONE' and t.estimated_minutes<=left: chosen.append({'task_index':i,'title':t.title,'minutes':t.estimated_minutes});left-=t.estimated_minutes
 warnings=[]
 if any(t.due_date and t.due_date<date.today() and t.status!='DONE' for t in r.tasks): warnings.append('One or more tasks are overdue.')
 if not chosen: warnings.append('No remaining task fits this time window. Consider splitting work.')
 return {'summary':f'Suggested plan for {r.available_minutes} available minutes.','suggestions':chosen,'warnings':warnings,'requires_approval':True}
