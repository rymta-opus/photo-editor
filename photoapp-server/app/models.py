"""ORM-моделі серверної бази даних."""
from datetime import datetime, timezone

from sqlalchemy import Boolean, DateTime, Integer, String, UniqueConstraint
from sqlalchemy.orm import Mapped, mapped_column

from .database import Base


def utcnow() -> datetime:
    return datetime.now(timezone.utc)


class CloudPhoto(Base):
    """Копія фотографії, завантажена з пристрою користувача."""

    __tablename__ = "photos"
    __table_args__ = (UniqueConstraint("device_id", "media_id", name="uq_device_media"),)

    id: Mapped[int] = mapped_column(Integer, primary_key=True)
    device_id: Mapped[str] = mapped_column(String(64), index=True)
    media_id: Mapped[int] = mapped_column(Integer)            # _ID із MediaStore
    name: Mapped[str] = mapped_column(String(255))            # DISPLAY_NAME
    date_added: Mapped[int] = mapped_column(Integer)          # DATE_ADDED, секунди
    mime_type: Mapped[str] = mapped_column(String(32))
    size_bytes: Mapped[int] = mapped_column(Integer)
    sha256: Mapped[str] = mapped_column(String(64))
    file_path: Mapped[str] = mapped_column(String(255))
    is_favorite: Mapped[bool] = mapped_column(Boolean, default=False)
    description: Mapped[str] = mapped_column(String(500), default="")
    uploaded_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utcnow)
    updated_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utcnow, onupdate=utcnow)
