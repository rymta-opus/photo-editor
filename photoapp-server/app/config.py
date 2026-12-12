"""Налаштування сервера PhotoApp. Значення читаються зі змінних середовища."""
import os
from pathlib import Path


class Settings:
    def __init__(self) -> None:
        self.database_url: str = os.getenv("PHOTOAPP_DB_URL", "sqlite:///./data/photoapp_server.db")
        self.storage_dir: Path = Path(os.getenv("PHOTOAPP_STORAGE_DIR", "./data/photos"))
        self.api_key: str = os.getenv("PHOTOAPP_API_KEY", "dev-key")
        self.max_upload_mb: int = int(os.getenv("PHOTOAPP_MAX_UPLOAD_MB", "15"))
        self.allowed_types: set[str] = {"image/jpeg", "image/png", "image/webp"}


settings = Settings()
