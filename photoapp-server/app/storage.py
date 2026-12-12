"""Файлове сховище зображень на сервері."""
import hashlib
import uuid
from pathlib import Path

from .config import settings

EXTENSIONS = {"image/jpeg": ".jpg", "image/png": ".png", "image/webp": ".webp"}


def save_file(device_id: str, data: bytes, mime_type: str) -> tuple[str, str]:
    """Зберігає байти у папку пристрою, повертає (відносний шлях, sha256)."""
    folder = settings.storage_dir / device_id
    folder.mkdir(parents=True, exist_ok=True)
    name = f"{uuid.uuid4().hex}{EXTENSIONS[mime_type]}"
    (folder / name).write_bytes(data)
    return f"{device_id}/{name}", hashlib.sha256(data).hexdigest()


def absolute(rel_path: str) -> Path:
    return settings.storage_dir / rel_path


def remove_file(rel_path: str) -> None:
    absolute(rel_path).unlink(missing_ok=True)
