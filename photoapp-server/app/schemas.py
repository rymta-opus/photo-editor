"""Схеми запитів і відповідей (Pydantic)."""
from datetime import datetime

from pydantic import BaseModel, ConfigDict, Field


class PhotoOut(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    device_id: str
    media_id: int
    name: str
    date_added: int
    mime_type: str
    size_bytes: int
    is_favorite: bool
    description: str
    uploaded_at: datetime
    updated_at: datetime


class PhotoUpdate(BaseModel):
    is_favorite: bool | None = None
    description: str | None = Field(default=None, max_length=500)


class PhotoPage(BaseModel):
    total: int
    items: list[PhotoOut]
