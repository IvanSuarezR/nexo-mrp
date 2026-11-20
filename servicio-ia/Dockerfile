# Servicio de IA de NexoMRP (Sprint 3). Imagen chica: Python puro + FastAPI.
FROM python:3.12-slim
WORKDIR /app
ENV PYTHONDONTWRITEBYTECODE=1 PYTHONUNBUFFERED=1
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt
COPY algoritmos.py main.py ./
RUN useradd --create-home ia
USER ia
# Cloud Run indica el puerto en PORT.
CMD ["sh", "-c", "uvicorn main:app --host 0.0.0.0 --port ${PORT:-8000}"]
