# Warranties, dates to watch and reminders

Status: accepted
Date: 2026-12-15

## Context

The plan's third killer feature: warranty, statutory warranty (rękojmia), insurance, inspection and service
dates on one calendar, and a reminder before any of them passes, to e-mail, Telegram, Discord, Gotify, ntfy or a
webhook. A homelab runs one instance that may be off for a night; a reminder must come at the person's own time
of day across daylight saving changes, never twice, and never in the middle of the night.

## Decision

- **Coverage**: one table for every kind of date (`WARRANTY`, `STATUTORY`, `INSURANCE`, `INSPECTION`,
  `SERVICE`) with a start and an end, an optional item, document, provider and notes, scoped to the space (ADR
  0006). Inspections and service may repeat every _n_ months: marking one done moves it to the next period.
- **From a receipt**: a confirmed document with a warranty period and a date becomes a warranty (the
  `warranties` module listens to `ExtractionConfirmed`). Confirming again updates it unless a member changed it
  by hand; one receipt makes at most one such warranty (a partial unique index).
- **Sending through Apprise**: the compose stack runs the Apprise API sidecar in stateless mode; each person keeps
  their own channels as Apprise URLs (one API for 90+ services instead of a client per service). The web app
  builds the URL for Telegram, Discord, e-mail (SMTP) and ntfy from the few fields a person knows; any other
  service takes its Apprise URL. URLs hold tokens: the API shows back only the scheme.
- **Rules per person**: on or off, time zone, time of day, days before (up to six, e.g. 30, 7, 1), the kinds
  wanted, optional quiet hours (may run over midnight). A reminder goes to every member of the coverage's space
  who has a channel.
- **When**: `daysBefore` calendar days before the end at the person's time in their zone (`ReminderTimes`, pure
  and unit-tested across the change to and from summer time), then moved to the end of quiet hours. A recurring
  db-scheduler job (ADR 0002) runs every few minutes on one instance; per coverage and channel it sends the
  latest reminder whose time has come. One missed by more than two days (the server was off) is skipped
  rather than sent late.
- **Once**: every attempt is a row in `notification_delivery` with a unique key (person, channel, coverage, end
  date, days before). It is the log the person sees and the guard against sending twice; a failure is retried
  on later runs outside quiet hours, three attempts in all, then marked "not delivered".

## Consequences

- No delivery code per service in OwnLedger, and no credentials of a mail server in its configuration; the
  sidecar is the only part that talks to the outside world, and it is off when `OWNLEDGER_APPRISE_URL` is empty.
- Channel URLs are stored in PostgreSQL as they are; the database volume and its backups must be protected like
  the documents (docs/privacy.md).
- Changing an end date makes a fresh set of reminders for the new date; the old log stays.

## Alternatives

- **Spring Mail plus a client per messenger**: more code and secrets in the app for fewer channels.
- **Apprise in stateful mode (configurations kept by Apprise)**: a second place for each person's data and
  backups, and no per-person isolation in Apprise itself.
- **Quartz or `@Scheduled`**: runs on every instance or needs its own tables; db-scheduler is already there.
