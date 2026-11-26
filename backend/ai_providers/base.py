from abc import ABC, abstractmethod
from dataclasses import dataclass
from typing import Optional
import os
import httpx


@dataclass
class ProviderResult:
    success: bool
    provider_name: str
    audio_bytes: Optional[bytes] = None
    message: str = ""


class BaseAIProvider(ABC):
    @property
    @abstractmethod
    def name(self) -> str:
        ...

    @property
    @abstractmethod
    def is_configured(self) -> bool:
        ...

    @abstractmethod
    async def convert_voice(self, audio_bytes: bytes, target_profile: str) -> ProviderResult:
        ...


class UnconfiguredAIProvider(BaseAIProvider):
    """Honest default when no external AI API key or endpoint is configured."""

    @property
    def name(self) -> str:
        return "unconfigured"

    @property
    def is_configured(self) -> bool:
        return False

    async def convert_voice(self, audio_bytes: bytes, target_profile: str) -> ProviderResult:
        return ProviderResult(
            success=False,
            provider_name=self.name,
            message="Cloud AI provider is not configured. Set AI_PROVIDER and API keys on the backend.",
        )


class CustomHttpAIProvider(BaseAIProvider):
    def __init__(self, endpoint: str, api_key: str):
        self._endpoint = endpoint.strip()
        self._api_key = api_key.strip()

    @property
    def name(self) -> str:
        return "custom_http"

    @property
    def is_configured(self) -> bool:
        return bool(self._endpoint and self._api_key)

    async def convert_voice(self, audio_bytes: bytes, target_profile: str) -> ProviderResult:
        if not self.is_configured:
            return ProviderResult(
                success=False,
                provider_name=self.name,
                message="CUSTOM_AI_ENDPOINT or CUSTOM_AI_API_KEY is missing.",
            )
        async with httpx.AsyncClient(timeout=30.0) as client:
            resp = await client.post(
                self._endpoint,
                headers={"Authorization": f"Bearer {self._api_key}"},
                data={"target_profile": target_profile},
                files={"file": ("input.wav", audio_bytes, "audio/wav")},
            )
            if resp.status_code != 200:
                return ProviderResult(
                    success=False,
                    provider_name=self.name,
                    message=f"Provider returned HTTP {resp.status_code}",
                )
            return ProviderResult(
                success=True,
                provider_name=self.name,
                audio_bytes=resp.content,
                message="Converted via custom HTTP AI provider.",
            )


def get_ai_provider() -> BaseAIProvider:
    mode = os.getenv("AI_PROVIDER", "unconfigured").lower()
    if mode == "custom_http":
        return CustomHttpAIProvider(
            endpoint=os.getenv("CUSTOM_AI_ENDPOINT", ""),
            api_key=os.getenv("CUSTOM_AI_API_KEY", ""),
        )
    return UnconfiguredAIProvider()
