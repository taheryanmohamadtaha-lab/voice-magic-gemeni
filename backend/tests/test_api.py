import sys
from pathlib import Path
import unittest
from fastapi.testclient import TestClient

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from app.main import app


class VoiceMagicBackendTests(unittest.TestCase):
    def setUp(self):
        self.client = TestClient(app)

    def test_health_reports_unconfigured_honestly(self):
        res = self.client.get("/api/v1/health")
        self.assertEqual(res.status_code, 200)
        body = res.json()
        self.assertEqual(body["status"], "ok")
        self.assertFalse(body["cloud_ai_configured"])

    def test_ai_convert_rejects_missing_consent(self):
        res = self.client.post(
            "/api/v1/ai/convert",
            data={"target_profile": "studio", "consent_confirmed": "false"},
            files={"file": ("sample.wav", b"RIFF0000WAVE", "audio/wav")},
        )
        self.assertEqual(res.status_code, 400)

    def test_ai_convert_returns_503_when_unconfigured(self):
        res = self.client.post(
            "/api/v1/ai/convert",
            data={"target_profile": "studio", "consent_confirmed": "true"},
            files={"file": ("sample.wav", b"RIFF0000WAVE", "audio/wav")},
        )
        self.assertEqual(res.status_code, 503)

    def test_billing_verify_and_user_deletion(self):
        verify = self.client.post(
            "/api/v1/billing/verify",
            json={
                "purchase_token": "valid-play-token-12345",
                "product_id": "voice_magic_premium_monthly",
                "user_id": "tester_1",
            },
        )
        self.assertEqual(verify.status_code, 200)
        vbody = verify.json()
        self.assertTrue(vbody["valid"])
        self.assertTrue(vbody["is_premium"])
        self.assertGreaterEqual(vbody["total_credits"], 200)

        deleted = self.client.delete("/api/v1/user/data/tester_1")
        self.assertEqual(deleted.status_code, 200)
        self.assertEqual(deleted.json()["status"], "deleted")


if __name__ == "__main__":
    unittest.main()
