from datetime import date
import json
from types import SimpleNamespace

from fastapi.testclient import TestClient

from app.config import Settings
from app.main import create_app
from app.planner import GeminiPlanner, PlanningOrchestrator, RulesPlanner, strip_json_fences
from app.schemas import PlanRequest, TaskContext


def _sample_request(available_minutes: int = 60) -> PlanRequest:
    return PlanRequest(
        available_minutes=available_minutes,
        tasks=[
            TaskContext(title="Low later", priority="LOW", due_date=date(2027, 1, 10), estimated_minutes=20, status="TODO"),
            TaskContext(title="Done task", priority="CRITICAL", due_date=date(2026, 12, 20), estimated_minutes=15, status="DONE"),
            TaskContext(title="Overdue high", priority="HIGH", due_date=date(2026, 12, 29), estimated_minutes=40, status="TODO"),
            TaskContext(title="Today critical", priority="CRITICAL", due_date=date(2026, 12, 30), estimated_minutes=20, status="TODO"),
        ],
    )


def test_rules_planner_orders_by_due_date_and_priority_and_skips_done():
    planner = RulesPlanner(today_provider=lambda: date(2026, 12, 30))
    plan = planner.plan(_sample_request(60))

    assert plan.provider == "rules"
    assert [s.title for s in plan.suggestions] == ["Overdue high", "Today critical"]
    assert "One or more tasks are overdue." in plan.warnings


def test_rules_planner_respects_supplied_today_date():
    planner = RulesPlanner(today_provider=lambda: date(2026, 12, 20))
    req = _sample_request(60).model_copy(update={"today_date": date(2026, 12, 30)})
    plan = planner.plan(req)
    assert "One or more tasks are overdue." in plan.warnings

    req_future = _sample_request(60).model_copy(update={"today_date": date(2026, 12, 28)})
    plan_future = planner.plan(req_future)
    assert "One or more tasks are overdue." not in plan_future.warnings


def test_rules_planner_warns_when_nothing_fits():
    planner = RulesPlanner(today_provider=lambda: date(2026, 12, 30))
    plan = planner.plan(_sample_request(5))

    assert plan.suggestions == []
    assert any("No remaining task fits" in w for w in plan.warnings)


def test_strip_json_fences_handles_markdown_block():
    fenced = '```json\n{"summary":"ok","suggestions":[],"warnings":[]}\n```'
    assert strip_json_fences(fenced) == '{"summary":"ok","suggestions":[],"warnings":[]}'


def test_gemini_planner_deduplicates_indices_and_respects_budget():
    fake_payload = {
        "summary": "Gemini plan",
        "suggestions": [
            {"task_index": 2, "title": "Overdue high", "minutes": 40},
            {"task_index": 2, "title": "Duplicate", "minutes": 10},
            {"task_index": 1, "title": "Done task", "minutes": 10},
            {"task_index": 3, "title": "Too long", "minutes": 30},
            {"task_index": 0, "title": "Fits", "minutes": 20},
        ],
        "warnings": [],
    }
    fake_client = SimpleNamespace(
        models=SimpleNamespace(
            generate_content=lambda **kwargs: SimpleNamespace(text=f"```json\n{json.dumps(fake_payload)}\n```")
        )
    )
    planner = GeminiPlanner(api_key="dummy", model="gemini-2.0-flash", client=fake_client)
    plan = planner.plan(_sample_request(60))

    assert plan.provider == "gemini"
    assert [(s.task_index, s.minutes) for s in plan.suggestions] == [(2, 40), (0, 20)]


def test_orchestrator_falls_back_when_primary_raises():
    class FailingPlanner:
        def plan(self, request):
            raise RuntimeError("boom")

    orchestrator = PlanningOrchestrator(
        primary=FailingPlanner(),
        fallback=RulesPlanner(today_provider=lambda: date(2026, 12, 30)),
    )
    plan = orchestrator.create_plan(_sample_request(60))

    assert plan.provider == "rules"
    assert any("unavailable" in w for w in plan.warnings)


def test_api_enforces_service_token_when_configured():
    settings = Settings(
        gemini_api_key="",
        gemini_model="gemini-2.0-flash",
        service_token="secret-token",
        cors_origins=("http://localhost:5173",),
    )
    client = TestClient(create_app(settings=settings))

    assert client.get("/health").json()["service_auth_enabled"] is True
    assert client.post("/plan", json={"available_minutes": 30, "tasks": []}).status_code == 401
    assert (
        client.post(
            "/plan",
            json={"available_minutes": 30, "tasks": []},
            headers={"X-Service-Token": "wrong"},
        ).status_code
        == 401
    )
    ok = client.post(
        "/plan",
        json={"available_minutes": 30, "tasks": []},
        headers={"X-Service-Token": "secret-token"},
    )
    assert ok.status_code == 200
    assert ok.json()["provider"] == "rules"
