# =============================================================================
# Python FastAPI — Multi-stage Dockerfile
# =============================================================================

FROM python:3.11-slim AS runtime
WORKDIR /app

# Install curl for the Docker healthcheck
RUN apt-get update && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*

# Create non-root user
RUN useradd -m -r storymaker && chown storymaker:storymaker /app

# Install dependencies first (cached unless requirements.txt changes)
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

# Copy application code
COPY app/ ./app/

# Create output directory for generated videos
RUN mkdir -p outputs/videos && chown -R storymaker:storymaker outputs/

USER storymaker

EXPOSE 8000

# --workers 2: 2 processes to handle concurrent generation requests
# In production scale this based on CPU cores: 2 * cores + 1
CMD ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8000", "--workers", "2"]
