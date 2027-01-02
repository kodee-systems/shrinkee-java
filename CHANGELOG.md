# Changelog

## 1.0.1 — 2027-01-02

- The README says that 100 API images a month are free without a card, and what they cost after that
- The error table names `API_FREE_LIMIT_REACHED` and `API_EMAIL_NOT_CONFIRMED`
- No change in behaviour

## 1.0.0 — 2026-12-30, first public release

- One image per request: `process`, `optimize`, `resize` and `whoami`
- `processMany` with a concurrency limit from 1 to 16, a lazily read input list, and a stop on fatal errors
- WebP, AVIF, JPEG, PNG and JPEG XL
- Retries on HTTP 429, HTTP 503 and network errors, with the same `Idempotency-Key`; `Retry-After` in seconds or as an HTTP date
- The key never appears in an error, a log line or a text form of the client
