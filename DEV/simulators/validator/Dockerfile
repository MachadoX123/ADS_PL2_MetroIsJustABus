# Validator Simulator — generates validation requests (RF-032)
FROM python:3.12-alpine
WORKDIR /app
RUN pip install --no-cache-dir httpx
COPY main.py .
CMD ["python", "main.py"]
