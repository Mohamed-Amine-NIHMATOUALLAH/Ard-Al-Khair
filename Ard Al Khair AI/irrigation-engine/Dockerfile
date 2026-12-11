FROM python:3.12-slim-bookworm

ENV PYTHONDONTWRITEBYTECODE=1 \
    PYTHONUNBUFFERED=1 \
    PYTHONPATH=/app/src \
    OMP_NUM_THREADS=2 \
    OPENBLAS_NUM_THREADS=2 \
    MKL_NUM_THREADS=2 \
    NUMEXPR_NUM_THREADS=2 \
    HF_HOME=/tmp/huggingface

WORKDIR /app

RUN apt-get update \
    && apt-get install -y --no-install-recommends libgomp1 \
    && rm -rf /var/lib/apt/lists/*

COPY requirements-torch-cpu.txt requirements-runtime.txt requirements-amqp.txt ./
RUN python -m pip install --no-cache-dir --no-deps -r requirements-torch-cpu.txt \
    && python -m pip install --no-cache-dir -r requirements-runtime.txt \
    && python -m pip install --no-cache-dir --no-deps -r requirements-amqp.txt

COPY . /app
RUN useradd --system --uid 10001 --create-home app \
    && install -d -o app -g app /var/lib/ard-irrigation \
    && chown -R app:app /app

USER 10001:10001
EXPOSE 8001

HEALTHCHECK --interval=30s --timeout=5s --start-period=30s --retries=3 \
    CMD python -c "import urllib.request; urllib.request.urlopen('http://127.0.0.1:8001/irrigation/health', timeout=3).close()"

CMD ["python", "-m", "uvicorn", "ard_irrigation.api:app", "--host", "0.0.0.0", "--port", "8001", "--workers", "1"]
