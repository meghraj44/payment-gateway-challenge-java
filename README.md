# Payment Gateway — Java solution

A payment gateway API that lets a merchant process a card payment through an acquiring bank and
retrieve the payment's details afterwards.

## Running it

Requirements: JDK 17 and Docker.

```bash
docker compose up -d        # starts the bank simulator on localhost:8080
./gradlew bootRun           # starts the gateway on localhost:8090
./gradlew test              # runs all tests (the end-to-end tests need the simulator running)
./gradlew check             # tests + Checkstyle + coverage rules: what a CI pipeline would run
```

Reports after `./gradlew check`:
- Tests: `build/reports/tests/test/index.html`
- Coverage: `build/reports/jacoco/test/html/index.html`
- Style: `build/reports/checkstyle/main.html`

## Code quality

The build enforces these rules itself, so they do not depend on reviewers noticing:

| Rule | How |
|---|---|
| Google Java Style (2-space indent, 100 columns, import order, naming, Javadoc) | Checkstyle, `maxWarnings = 0` |
| No compiler warnings | `-Xlint:all -Werror` |
| Compiles against the Java 17 API, whatever JDK runs the build | `options.release = 17` |
| At least 90% line and 80% branch coverage | JaCoCo `jacocoTestCoverageVerification` |

API documentation (OpenAPI/Swagger): http://localhost:8090/swagger-ui/index.html

## API

### `POST /payments` — process a payment

```json
{
  "card_number": "2222405343248877",
  "expiry_month": 4,
  "expiry_year": 2027,
  "currency": "GBP",
  "amount": 1050,
  "cvv": "123"
}
```

| Outcome | HTTP status | Body |
|---|---|---|
| Authorized by the bank | `201 Created` + `Location` header | payment, `status: "Authorized"` |
| Declined by the bank | `201 Created` + `Location` header | payment, `status: "Declined"` |
| Invalid request (bank not called) | `400 Bad Request` | `{"status": "Rejected", "errors": [{"field": "card_number", "message": "must be 14-19 digits"}]}` |
| Bank unavailable / failed | `502 Bad Gateway` | `{"message": "..."}` |

The payment body is:

```json
{
  "id": "15877729-3b33-4404-a9e9-f0bce3ab4661",
  "status": "Authorized",
  "card_number_last_four": "8877",
  "expiry_month": 4,
  "expiry_year": 2027,
  "currency": "GBP",
  "amount": 1050
}
```

### `GET /payments/{id}` — retrieve a payment

Returns `200` with the same body as above, `404` if the id is unknown, or `400` if the id is not
a UUID.

## Design

Detailed diagrams are in [`docs/`](docs/README.md): the [container](docs/container-diagram.md), [component](docs/component-diagram.md) and [sequence](docs/sequence-diagrams.md) diagrams.

```
Controller (@Valid) ──> PaymentGatewayService ──> AcquiringBankClient ──> bank (HTTP)
                                  │
                                  └──> PaymentsRepository (in memory)
```

- **`PaymentGatewayController`**: HTTP only. `@Valid` runs the validation before the service is
  reached, so an invalid request never gets near the bank.
- **`PostPaymentRequest`**: the validation rules are declared on its fields with Jakarta Bean
  Validation (`@NotNull`, `@Pattern`, `@Min`/`@Max`, `@Positive`), next to the data they describe.
- **`@ValidExpiryDate` / `ExpiryDateValidator`**: the one rule that needs two fields and the
  current date. "Now" comes from an injected `Clock`, so the expiry rule is tested
  deterministically.
- **`PaymentGatewayService`**: the flow. Call the bank, then store and return. It receives only
  requests that are already valid.
- **`AcquiringBankClient`**: the only class that knows the bank's API (snake_case fields,
  `MM/YYYY` expiry). It turns every failure (5xx, 4xx, timeout, refused connection) into an
  `AcquiringBankException`.
- **`CommonExceptionHandler`**: maps exceptions to HTTP responses in one place.
- **`Payment`** (domain) vs **`PaymentResponse`** (API): what is stored is kept separate from what
  is returned, so either can change without the other.

## Key decisions and assumptions

**Card data / compliance**
- The full card number and the CVV are never stored, returned or logged. Only the last four digits
  are kept. `toString()` on request objects masks them, and the handler for unreadable bodies logs
  only the exception type, because Jackson's messages can echo the request body.
- `card_number_last_four` is a **string**, so that a card ending `0123` is not returned as `123`.
  The CVV is also a string, so a leading zero is kept.

**Validation**
- The currencies supported are **GBP, USD and EUR**. The brief asks for no more than 3. They must be
  uppercase ISO codes.
- **Amount** is a `long` in the minor unit and must be **positive**. The brief only says "integer",
  so I assumed that a zero or negative payment makes no sense. Decimals such as `10.5` are rejected
  instead of silently truncated (`accept-float-as-int=false`).
- **Expiry**: a card is valid until the end of its expiry month, so a card expiring in the
  **current month is accepted**. Earlier months are rejected.
- Every invalid field is reported at once, as `{field, message}` using the JSON field names, so
  a merchant can fix them in one round trip.
- Malformed JSON, or a field of the wrong type, is also treated as **Rejected**, because it is
  invalid information supplied to the gateway. For a wrong type, the error names the field.

**Statuses and HTTP codes**
- Authorized and Declined both return `201`. In both cases a payment was created and processed by
  the bank, and a decline is a normal business outcome, not a client error.
- **Rejected** payments return `400` and are **not stored**. The brief says "no payment could be
  created", so there is nothing to retrieve.
- If the bank fails (the simulator's `503`), the gateway returns **`502 Bad Gateway`** and **stores
  nothing**: the outcome is unknown, so it is neither Authorized nor Declined. The merchant can
  retry.

**API shape**
- The JSON uses snake_case throughout, matching the starter request and the bank's API.
- I moved the starter's `GET /payment/{id}` to `GET /payments/{id}`, so both endpoints share the
  same plural resource path.

**Storage**
- The in-memory repository is kept, as allowed, but uses a `ConcurrentHashMap` instead of a
  `HashMap` because the gateway handles requests concurrently.

## Testing

| Test | Type | Covers |
|---|---|---|
| `PostPaymentRequestValidationTest` | Unit (real Jakarta validator, fixed clock) | Every validation rule and its boundaries |
| `PaymentGatewayServiceTest` | Unit (mocked bank) | Authorized / Declined flows, nothing stored on bank failure, last-four handling |
| `AcquiringBankClientTest` | Slice (`MockRestServiceServer`) | Exact JSON sent to the bank, zero-padded expiry, handling of 200/400/503 |
| `PaymentGatewayControllerTest` | Integration (`MockMvc`, mocked bank) | HTTP contract: status codes, JSON fields, no card data in responses, error handling |
| `BankSimulatorEndToEndTest` | End-to-end (real simulator) | Odd → Authorized, even → Declined, 0 → 502, then retrieve. **Skipped automatically if the simulator is not running.** |
| `features/*.feature` + `AcceptanceTestSuite` | Acceptance (Cucumber, real simulator) | Business-readable Given/When/Then scenarios for every outcome: authorized, declined, the last-digit rule as a table, bank unavailable, rejected, expired, retrieve, not found. Nothing mocked. HTML report: `build/reports/cucumber/report.html`. **Skipped automatically if the simulator is not running.** |

## What I would add for production

These are left out on purpose, to keep the solution focused on the requirements:

- **Idempotency keys** (an `Idempotency-Key` header) so a merchant retrying after a timeout cannot
  charge a shopper twice. This is the most important gap for a real payment API.
- **Merchant authentication** (API keys / OAuth), with payments scoped to the merchant that
  created them, so one merchant cannot read another's payments.
- **A real database**, and storing the bank's `authorization_code` for reconciliation.
- **Handling of unknown outcomes**: on a timeout the bank may still have authorized the payment.
  The fix is to record a "pending" payment before calling the bank and reconcile it afterwards.
- **Resilience**: retries with backoff for safe cases, and a circuit breaker around the bank.
- **Observability**: metrics (authorization rate, bank latency), tracing, and structured logs with
  correlation ids.
- Tokenising card numbers (vault) rather than passing PANs through the service, as part of PCI DSS
  scope reduction.
