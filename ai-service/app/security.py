import hmac
from fastapi import Header, HTTPException, status


def make_service_token_verifier(expected_token: str):
    """Return a FastAPI dependency that enforces X-Service-Token when configured."""

    def verify_service_token(x_service_token: str | None = Header(default=None)) -> None:
        if not expected_token:
            return
        if not x_service_token or not hmac.compare_digest(x_service_token, expected_token):
            raise HTTPException(
                status_code=status.HTTP_401_UNAUTHORIZED,
                detail="Invalid or missing service token.",
            )

    return verify_service_token
