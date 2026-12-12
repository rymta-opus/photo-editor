"""Точка входу сервера PhotoApp."""
import logging
import time
from contextlib import asynccontextmanager

from fastapi import FastAPI, Request

from .config import settings
from .database import Base, engine
from .routers import photos

logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(message)s")
log = logging.getLogger("photoapp")


@asynccontextmanager
async def lifespan(app: FastAPI):
    Base.metadata.create_all(engine)              # створення таблиць під час старту
    settings.storage_dir.mkdir(parents=True, exist_ok=True)
    log.info("PhotoApp server started, storage=%s", settings.storage_dir)
    yield


app = FastAPI(title="PhotoApp Server", version="1.0.0", lifespan=lifespan)
app.include_router(photos.router)


@app.middleware("http")
async def access_log(request: Request, call_next):
    start = time.perf_counter()
    response = await call_next(request)
    ms = (time.perf_counter() - start) * 1000
    log.info("%s %s -> %d (%.1f ms)", request.method, request.url.path, response.status_code, ms)
    return response


@app.get("/api/health", tags=["service"])
def health():
    return {"status": "ok", "version": app.version}
