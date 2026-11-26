from fastapi import FastAPI
from api.routes import router

app = FastAPI(
    title="Voice Magic AI Backend",
    version="1.0.0",
    description="Provider-independent AI voice conversion, credits, and billing verification backend.",
)

app.include_router(router)
