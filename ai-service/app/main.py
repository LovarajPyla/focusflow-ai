from fastapi import Depends, FastAPI
from fastapi.middleware.cors import CORSMiddleware

from .config import Settings
from .planner import GeminiPlanner, PlannerProvider, PlanningOrchestrator, RulesPlanner
from .schemas import PlanRequest, PlanResponse
from .security import make_service_token_verifier


def create_app(
    settings: Settings | None = None,
    primary_planner: PlannerProvider | None = None,
) -> FastAPI:
    cfg = settings or Settings.from_env()
    rules = RulesPlanner()
    primary = primary_planner
    if primary is None and cfg.gemini_api_key:
        primary = GeminiPlanner(api_key=cfg.gemini_api_key, model=cfg.gemini_model)

    orchestrator = PlanningOrchestrator(primary=primary, fallback=rules)
    verify_token = make_service_token_verifier(cfg.service_token)

    application = FastAPI(title="FocusFlow AI Agent Service", version="0.3.0")
    application.add_middleware(
        CORSMiddleware,
        allow_origins=list(cfg.cors_origins),
        allow_credentials=False,
        allow_methods=["GET", "POST", "OPTIONS"],
        allow_headers=["Content-Type", "Authorization", "X-Service-Token"],
    )

    @application.get("/health")
    def health():
        return {
            "status": "ok",
            "llm_configured": bool(cfg.gemini_api_key or primary_planner is not None),
            "service_auth_enabled": bool(cfg.service_token),
        }

    @application.post("/plan", response_model=PlanResponse, dependencies=[Depends(verify_token)])
    def create_plan(request: PlanRequest) -> PlanResponse:
        return orchestrator.create_plan(request)

    return application


app = create_app()
