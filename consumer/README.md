# Like notification consumer

Listens on the RabbitMQ queue `like_events` and sends an ntfy.sh notification per `LikeCreatedEvent`.

```bash
pip install -r consumer/requirements.txt
python consumer/notification_consumer.py
```

Environment variables (defaults): `RABBITMQ_HOST=localhost`, `RABBITMQ_PORT=5672`, `RABBITMQ_USER=guest`, `RABBITMQ_PASSWORD=guest`, `NTFY_URL=https://ntfy.sh`, `NTFY_TOPIC=instakill-demo`.
