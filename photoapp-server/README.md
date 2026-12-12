# PhotoApp Server

REST API для резервного копіювання фотографій мобільного додатка PhotoApp.

## Запуск локально
    python -m venv venv && . venv/bin/activate
    pip install -r requirements-dev.txt
    uvicorn app.main:app --host 0.0.0.0 --port 8000 --reload
Документація API: http://localhost:8000/docs

## Тести
    pytest -v

## Docker
    cp .env.example .env   # змінити PHOTOAPP_API_KEY
    docker compose up -d --build
