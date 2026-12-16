"""Consumes LikeCreatedEvents from RabbitMQ and sends a notification via ntfy.sh.

Runs independently from the Instakill backend.
"""
import json
import logging
import os
import time

import pika
import requests

RABBITMQ_HOST = os.getenv("RABBITMQ_HOST", "localhost")
RABBITMQ_PORT = int(os.getenv("RABBITMQ_PORT", "5672"))
RABBITMQ_USER = os.getenv("RABBITMQ_USER", "guest")
RABBITMQ_PASSWORD = os.getenv("RABBITMQ_PASSWORD", "guest")
QUEUE = os.getenv("QUEUE", "like_events")
NTFY_URL = os.getenv("NTFY_URL", "https://ntfy.sh")
NTFY_TOPIC = os.getenv("NTFY_TOPIC", "instakill-demo")
RECONNECT_DELAY = 5

logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(message)s")
log = logging.getLogger("notification-consumer")


def send_notification(event: dict) -> None:
    text = f"User {event['userId']} liked post {event['postId']} (at {event.get('occurredAt', '?')})"
    response = requests.post(
        f"{NTFY_URL}/{NTFY_TOPIC}",
        data=text.encode("utf-8"),
        headers={"Title": "Instakill: new like"},
        timeout=5,
    )
    response.raise_for_status()


def on_message(channel, method, properties, body):
    try:
        event = json.loads(body)
        if "postId" not in event or "userId" not in event:
            raise ValueError("missing postId/userId")
    except ValueError as e:
        log.warning("Dropping malformed message %r: %s", body, e)
        channel.basic_nack(method.delivery_tag, requeue=False)
        return
    try:
        send_notification(event)
    except requests.RequestException as e:
        log.warning("ntfy failed (%s), requeueing", e)
        time.sleep(2)  # avoid a hot redelivery loop
        channel.basic_nack(method.delivery_tag, requeue=True)
        return
    log.info("Notified for like: %s", event)
    channel.basic_ack(method.delivery_tag)


def run() -> None:
    credentials = pika.PlainCredentials(RABBITMQ_USER, RABBITMQ_PASSWORD)
    params = pika.ConnectionParameters(RABBITMQ_HOST, RABBITMQ_PORT, credentials=credentials)
    connection = pika.BlockingConnection(params)
    channel = connection.channel()
    channel.queue_declare(queue=QUEUE, durable=True)
    channel.basic_qos(prefetch_count=1)
    channel.basic_consume(queue=QUEUE, on_message_callback=on_message)
    log.info("Waiting for messages on '%s' ...", QUEUE)
    try:
        channel.start_consuming()
    finally:
        if connection.is_open:
            connection.close()


def main() -> None:
    while True:
        try:
            run()
        except pika.exceptions.AMQPError as e:
            log.warning("RabbitMQ unavailable (%s), retrying in %ss", e, RECONNECT_DELAY)
            time.sleep(RECONNECT_DELAY)
        except KeyboardInterrupt:
            log.info("Stopped")
            break


if __name__ == "__main__":
    main()
