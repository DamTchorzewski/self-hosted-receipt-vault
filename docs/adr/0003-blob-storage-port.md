# Store files behind a BlobStore port, on the local file system by default

Status: accepted
Date: 2026-12-14

## Context

OwnLedger keeps original photos and PDFs, thumbnails and exports. Most users run it on one machine and back up
a folder; some want their files in an object store they already pay for. MinIO, once the default self-hosted S3,
moved its community edition to source-only distribution and maintenance mode in 2025 (no more published images
or binaries), so it is no longer a safe default dependency.

## Decision

- A `BlobStore` port in the documents module (put, get, delete, exists by a content-addressed key) with two
  adapters, chosen by configuration:
  - **file system** (default): files under `/data/blobs` in the `data` volume, written atomically (temporary file,
    then rename);
  - **S3-compatible** (AWS S3, Backblaze B2, Garage, SeaweedFS, Cloudflare R2) through the AWS SDK.
- Keys are derived from the SHA-256 of the content, so the same file uploaded twice is stored once.
- The S3 adapter is tested with Testcontainers against an S3-compatible server.
- MinIO is not shipped, recommended or required; it still works if a user points the S3 adapter at it.

## Consequences

- The default install needs no extra container and is backed up with the `data` volume and `pg_dump`.
- The S3 adapter adds the AWS SDK to the image; it stays unused unless configured.

## Alternatives considered

- **MinIO in the default compose file**: an unmaintained image as a core dependency.
- **Files in PostgreSQL (`bytea`)**: one backup, but a bloated database and slow dumps for gigabytes of photos.
- **File system only**: simplest, but leaves users with remote storage nowhere to go.
