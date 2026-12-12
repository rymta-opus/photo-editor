"""REST-ендпоінти для роботи з фотографіями."""
from fastapi import APIRouter, Depends, File, Form, Header, HTTPException, Query, Response, UploadFile, status
from fastapi.responses import FileResponse
from sqlalchemy import func, select
from sqlalchemy.orm import Session

from .. import storage
from ..config import settings
from ..database import get_db
from ..models import CloudPhoto
from ..schemas import PhotoOut, PhotoPage, PhotoUpdate


def require_api_key(x_api_key: str = Header(...)) -> None:
    if x_api_key != settings.api_key:
        raise HTTPException(status.HTTP_401_UNAUTHORIZED, "Невірний API-ключ")


def device_id(x_device_id: str = Header(..., min_length=4, max_length=64)) -> str:
    return x_device_id


router = APIRouter(prefix="/api/photos", tags=["photos"], dependencies=[Depends(require_api_key)])


def get_owned(photo_id: int, device: str, db: Session) -> CloudPhoto:
    """Повертає фото лише власнику; чужі записи виглядають як відсутні."""
    photo = db.get(CloudPhoto, photo_id)
    if photo is None or photo.device_id != device:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "Фото не знайдено")
    return photo


@router.post("", response_model=PhotoOut, status_code=status.HTTP_201_CREATED)
async def upload_photo(
    response: Response,
    file: UploadFile = File(...),
    media_id: int = Form(...),
    name: str = Form(..., max_length=255),
    date_added: int = Form(...),
    device: str = Depends(device_id),
    db: Session = Depends(get_db),
):
    if file.content_type not in settings.allowed_types:
        raise HTTPException(status.HTTP_415_UNSUPPORTED_MEDIA_TYPE, "Дозволено лише JPEG, PNG, WebP")

    existing = db.scalar(
        select(CloudPhoto).where(CloudPhoto.device_id == device, CloudPhoto.media_id == media_id)
    )
    if existing is not None:                      # повторне завантаження: ідемпотентно
        response.status_code = status.HTTP_200_OK
        return existing

    data = await file.read()
    if len(data) == 0:
        raise HTTPException(status.HTTP_400_BAD_REQUEST, "Порожній файл")
    if len(data) > settings.max_upload_mb * 1024 * 1024:
        raise HTTPException(status.HTTP_413_CONTENT_TOO_LARGE, "Файл завеликий")

    rel_path, digest = storage.save_file(device, data, file.content_type)
    photo = CloudPhoto(
        device_id=device, media_id=media_id, name=name, date_added=date_added,
        mime_type=file.content_type, size_bytes=len(data), sha256=digest, file_path=rel_path,
    )
    db.add(photo)
    db.commit()
    db.refresh(photo)
    return photo


@router.get("", response_model=PhotoPage)
def list_photos(
    favorite: bool | None = None,
    limit: int = Query(50, ge=1, le=200),
    offset: int = Query(0, ge=0),
    device: str = Depends(device_id),
    db: Session = Depends(get_db),
):
    query = select(CloudPhoto).where(CloudPhoto.device_id == device)
    if favorite is not None:
        query = query.where(CloudPhoto.is_favorite == favorite)
    total = db.scalar(select(func.count()).select_from(query.subquery()))
    items = db.scalars(query.order_by(CloudPhoto.date_added.desc()).limit(limit).offset(offset)).all()
    return PhotoPage(total=total, items=items)


@router.get("/{photo_id}", response_model=PhotoOut)
def get_photo(photo_id: int, device: str = Depends(device_id), db: Session = Depends(get_db)):
    return get_owned(photo_id, device, db)


@router.get("/{photo_id}/file")
def download_photo(photo_id: int, device: str = Depends(device_id), db: Session = Depends(get_db)):
    photo = get_owned(photo_id, device, db)
    path = storage.absolute(photo.file_path)
    if not path.exists():
        raise HTTPException(status.HTTP_410_GONE, "Файл відсутній у сховищі")
    return FileResponse(path, media_type=photo.mime_type, filename=photo.name)


@router.patch("/{photo_id}", response_model=PhotoOut)
def update_photo(
    photo_id: int, body: PhotoUpdate, device: str = Depends(device_id), db: Session = Depends(get_db)
):
    photo = get_owned(photo_id, device, db)
    for field, value in body.model_dump(exclude_unset=True).items():
        setattr(photo, field, value)
    db.commit()
    db.refresh(photo)
    return photo


@router.delete("/{photo_id}", status_code=status.HTTP_204_NO_CONTENT)
def delete_photo(photo_id: int, device: str = Depends(device_id), db: Session = Depends(get_db)):
    photo = get_owned(photo_id, device, db)
    db.delete(photo)
    db.commit()
    storage.remove_file(photo.file_path)
    return Response(status_code=status.HTTP_204_NO_CONTENT)
