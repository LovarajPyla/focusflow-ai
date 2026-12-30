from datetime import date
from typing import Literal
from pydantic import BaseModel, Field

PriorityLevel = Literal["LOW", "MEDIUM", "HIGH", "CRITICAL"]


class TaskContext(BaseModel):
    title: str = Field(min_length=1, max_length=180)
    priority: PriorityLevel = "MEDIUM"
    due_date: date | None = None
    estimated_minutes: int = Field(default=25, ge=1, le=1440)
    status: str = Field(default="TODO", max_length=32)


class PlanRequest(BaseModel):
    available_minutes: int = Field(ge=1, le=1440)
    tasks: list[TaskContext] = Field(default_factory=list, max_length=100)
    user_goal: str | None = Field(default=None, max_length=500)
    today_date: date | None = None


class PlanSuggestion(BaseModel):
    task_index: int = Field(ge=0)
    title: str
    minutes: int = Field(ge=1)


class PlanResponse(BaseModel):
    summary: str
    suggestions: list[PlanSuggestion]
    warnings: list[str]
    requires_approval: bool = True
    provider: Literal["rules", "gemini"]
