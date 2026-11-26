from dataclasses import dataclass, field
from typing import Dict, List


@dataclass
class UserWallet:
    credits: int = 25
    is_premium: bool = False
    history: List[dict] = field(default_factory=list)


class CreditsService:
    def __init__(self) -> None:
        self._wallets: Dict[str, UserWallet] = {}

    def get_wallet(self, user_id: str) -> UserWallet:
        if user_id not in self._wallets:
            self._wallets[user_id] = UserWallet()
        return self._wallets[user_id]

    def deduct(self, user_id: str, amount: int, reason: str) -> bool:
        wallet = self.get_wallet(user_id)
        if wallet.credits < amount:
            return False
        wallet.credits -= amount
        wallet.history.append({"action": reason, "delta": -amount})
        return True

    def verify_and_grant_purchase(self, user_id: str, product_id: str, purchase_token: str) -> dict:
        if not purchase_token or len(purchase_token.strip()) < 8:
            return {"valid": False, "is_premium": False, "credits_added": 0, "total_credits": self.get_wallet(user_id).credits}

        wallet = self.get_wallet(user_id)
        credits_added = 0
        if "premium" in product_id:
            wallet.is_premium = True
            credits_added = 200
        elif "credits_100" in product_id:
            credits_added = 100
        else:
            credits_added = 50

        wallet.credits += credits_added
        wallet.history.append({"action": f"Purchase {product_id}", "delta": credits_added})
        return {
            "valid": True,
            "is_premium": wallet.is_premium,
            "credits_added": credits_added,
            "total_credits": wallet.credits,
        }

    def delete_user(self, user_id: str) -> None:
        self._wallets.pop(user_id, None)


credits_service = CreditsService()
