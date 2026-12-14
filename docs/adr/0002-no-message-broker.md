# Run asynchronous work without a message broker

Status: accepted
Date: 2026-12-14

## Context

OCR, LLM extraction, thumbnails, embeddings and notifications are slow or unreliable and must not block a
request. They must survive a restart: a receipt uploaded just before an update must still be read. The default
stack should stay at three containers (app, PostgreSQL, Apprise), because every extra service is something a
homelab user has to run, update and back up.

## Decision

- Modules publish **Spring Modulith application events**; asynchronous listeners
  (`@ApplicationModuleListener`) run them in their own transaction. The **event publication registry** is
  persisted in PostgreSQL (`event_publication`, migration `V1`), and outstanding events are republished on
  restart.
- Scheduled and retried jobs (OCR runs, reminders) use a **job table in PostgreSQL** read with
  `FOR UPDATE SKIP LOCKED` (db-scheduler), added with the first job in M2.
- Retries with back-off wrap the calls to OCR, the LLM and Apprise.
- No RabbitMQ or Kafka in v1. The publishing side is a port, so an external broker can be added later
  (Spring Modulith can externalize events) without touching the modules.

## Consequences

- One database holds the data and the work queue: one backup covers both, and a job and the data it changes
  commit together.
- Throughput is bounded by PostgreSQL, which is far beyond what a household produces.
- Work is not distributed across several app instances; multi-instance clustering is out of scope for v1.

## Alternatives considered

- **RabbitMQ or Kafka**: proven, but one more stateful container (memory, upgrades, backups) for a few
  thousand events a year; rejected for v1.
- **In-memory `@Async` only**: loses work on every restart or crash.
- **Redis queues**: another stateful service with weaker durability than the database we already run.
