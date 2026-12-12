FROM python:3.13-slim
WORKDIR /srv/photoapp
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt
COPY app ./app
ENV PHOTOAPP_DB_URL=sqlite:////srv/photoapp/data/photoapp_server.db \
    PHOTOAPP_STORAGE_DIR=/srv/photoapp/data/photos
EXPOSE 8000
CMD ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8000", "--workers", "2"]
