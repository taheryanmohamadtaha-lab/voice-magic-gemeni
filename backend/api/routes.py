import base64
from fastapi import APIRouter, File, Form, HTTPException, UploadFile
from pydantic import BaseModel

from ai_providers.base import get_ai_provider
from services.credits_service import credits_service

router = APIRouter(prefix="/api/v1")


class PurchaseVerifyRequest(BaseModel):
    purchase_token: str
    product_id: str
    user_id: str = "default_user"


@router.get("/health")
async def health():
    provider = get_ai_provider()
    return {
        "status": "ok",
        "ai_provider": provider.name,
        "cloud_ai_configured": provider.is_configured,
    }


@router.post("/ai/convert")
async def convert_voice(
    file: UploadFile = File(...),
    target_profile: str = Form(...),
    consent_confirmed: bool = Form(False),
    user_id: str = Form("default_user"),
):
    if not consent_confirmed:
        raise HTTPException(
            status_code=400,
            detail="Explicit user consent is required before cloud AI voice processing.",
        )

    provider = get_ai_provider()
    if not provider.is_configured:
        raise HTTPException(
            status_code=503,
            detail="Cloud AI provider is not configured on this backend.",
        )

    if not credits_service.deduct(user_id, 2, f"AI convert: {target_profile}"):
        raise HTTPException(status_code=402, detail="Insufficient credits.")

    audio_bytes = await file.read()
    result = await provider.convert_voice(audio_bytes, target_profile)
    if not result.success or not result.audio_bytes:
        raise HTTPException(status_code=502, detail=result.message)

    wallet = credits_service.get_wallet(user_id)
    return {
        "status": "completed",
        "provider": result.provider_name,
        "credits_remaining": wallet.credits,
        "is_ai_generated": True,
        "message": result.message,
        "audio_base64": base64.b64encode(result.audio_bytes).decode("ascii"),
    }


@router.get("/credits/balance/{user_id}")
async def get_balance(user_id: str):
    w = credits_service.get_wallet(user_id)
    return {"user_id": user_id, "credits": w.credits, "is_premium": w.is_premium, "history": w.history}


@router.post("/billing/verify")
async def verify_purchase(req: PurchaseVerifyRequest):
    return credits_service.verify_and_grant_purchase(req.user_id, req.product_id, req.purchase_token)


@router.delete("/user/data/{user_id}")
async def delete_user_data(user_id: str):
    credits_service.delete_user(user_id)
    return {"status": "deleted", "user_id": user_id}
