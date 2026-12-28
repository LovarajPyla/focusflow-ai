import json, os
from datetime import date
from typing import Literal
from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel, Field
from google import genai

app = FastAPI(title="FocusFlow AI Agent Service", version="0.2.0")
app.add_middleware(CORSMiddleware, allow_origins=["http://localhost:5173"], allow_credentials=False, allow_methods=["GET", "POST", "OPTIONS"], allow_headers=["Content-Type", "Authorization"])

class TaskContext(BaseModel):
    title: str
    priority: Literal["LOW", "MEDIUM", "HIGH", "CRITICAL"] = "MEDIUM"
    due_date: date | None = None
    estimated_minutes: int = Field(default=25, ge=1, le=1440)
    status: str = "TODO"

class PlanRequest(BaseModel):
    available_minutes: int = Field(ge=1, le=1440)
    tasks: list[TaskContext]
    user_goal: str | None = None

def deterministic_plan(request: PlanRequest):
    ranked = sorted(enumerate(request.tasks), key=lambda x: (x[1].due_date or date.max, {"CRITICAL":0,"HIGH":1,"MEDIUM":2,"LOW":3}[x[1].priority]))
    suggestions, left = [], request.available_minutes
    for index, task in ranked:
        if task.status != "DONE" and task.estimated_minutes <= left:
            suggestions.append({"task_index":index,"title":task.title,"minutes":task.estimated_minutes})
            left -= task.estimated_minutes
    warnings=[]
    if any(t.due_date and t.due_date < date.today() and t.status != "DONE" for t in request.tasks):
        warnings.append("One or more tasks are overdue.")
    if not suggestions:
        warnings.append("No remaining task fits this time window. Consider splitting work.")
    return {"summary":f"Suggested plan for {request.available_minutes} available minutes.","suggestions":suggestions,"warnings":warnings,"requires_approval":True,"provider":"rules"}

@app.get("/health")
def health():
    return {"status":"ok","llm_configured":bool(os.getenv("GEMINI_API_KEY"))}

@app.post("/plan")
def create_plan(request: PlanRequest):
    api_key=os.getenv("GEMINI_API_KEY")
    if not api_key:
        return deterministic_plan(request)
    try:
        client=genai.Client(api_key=api_key)
        payload=[{"index":i,"title":t.title,"priority":t.priority,"due_date":str(t.due_date) if t.due_date else None,"estimated_minutes":t.estimated_minutes,"status":t.status} for i,t in enumerate(request.tasks)]
        prompt=("You are FocusFlow's planning agent. Create a realistic schedule within the user's available minutes. "
                "Prioritize urgent deadlines and importance; never schedule completed tasks. Return only valid JSON with keys "
                "summary, suggestions (array of task_index/title/minutes), warnings (array of strings). Do not exceed available minutes. "
                "Do not invent tasks. User goal: "+str(request.user_goal or "Not supplied")+
                ". Available minutes: "+str(request.available_minutes)+". Tasks: "+json.dumps(payload))
        response=client.models.generate_content(model=os.getenv("GEMINI_MODEL","gemini-2.0-flash"),contents=prompt)
        result=json.loads((response.text or "").strip())
        valid=[];used=0
        for item in result.get("suggestions",[]):
            idx=int(item["task_index"])
            if idx<0 or idx>=len(request.tasks): continue
            task=request.tasks[idx];mins=int(item["minutes"])
            if task.status=="DONE" or mins<1 or used+mins>request.available_minutes: continue
            valid.append({"task_index":idx,"title":task.title,"minutes":mins});used+=mins
        return {"summary":str(result.get("summary","Plan prepared for review.")),"suggestions":valid,"warnings":[str(w) for w in result.get("warnings",[])],"requires_approval":True,"provider":"gemini"}
    except Exception:
        fallback=deterministic_plan(request)
        fallback["warnings"].append("AI provider was unavailable; a rules-based plan is shown.")
        return fallback
