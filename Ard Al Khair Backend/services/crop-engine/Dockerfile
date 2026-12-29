FROM python:3.12-slim
WORKDIR /app
COPY run.py server.py ./
COPY model model
USER 10001:10001
EXPOSE 8010
CMD ["python", "-B", "server.py"]
