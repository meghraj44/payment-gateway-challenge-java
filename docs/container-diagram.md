# Container diagram

A container is a separately running thing: an application, a database, an external system. This
diagram shows the containers involved in a card payment and how they communicate.

```mermaid
flowchart LR
    shopper(["<b>Shopper</b><br/><i>Person</i><br/>Buys a product online"])
    merchant["<b>Merchant</b><br/><i>External system</i><br/>Online shop that takes the<br/>shopper's card details"]

    subgraph gateway_boundary["Payment Gateway (this solution)"]
        gateway["<b>Payment Gateway API</b><br/><i>Java 17, Spring Boot 3</i><br/>Validates payments, calls the bank,<br/>stores results. Port 8090"]
        store[("<b>Payment store</b><br/><i>In-memory ConcurrentHashMap</i><br/>Payments with only the<br/>last four card digits")]
    end

    bank["<b>Acquiring Bank Simulator</b><br/><i>Mountebank 2.8.1 in Docker</i><br/>Authorizes or declines payments.<br/>Port 8080"]

    shopper -- "Enters card details" --> merchant
    merchant -- "POST /payments<br/>GET /payments/{id}<br/><i>JSON over HTTP</i>" --> gateway
    gateway -- "Reads / writes" --> store
    gateway -- "POST /payments<br/><i>JSON over HTTP,<br/>2s connect / 10s read timeout</i>" --> bank

    classDef person fill:#08427b,stroke:#052e56,color:#fff
    classDef system fill:#1168bd,stroke:#0b4884,color:#fff
    classDef external fill:#999999,stroke:#6b6b6b,color:#fff
    classDef database fill:#1168bd,stroke:#0b4884,color:#fff
    class shopper person
    class gateway system
    class store database
    class merchant,bank external
```

## Containers

| Container | Technology | Responsibility |
|---|---|---|
| **Merchant** | External | Sends payment requests on behalf of the shopper and retrieves payments for reconciliation. |
| **Payment Gateway API** | Java 17, Spring Boot 3.1, port 8090 | Validates requests, forwards valid ones to the bank, stores the outcome and returns it. The only container built in this solution. |
| **Payment store** | In-memory `ConcurrentHashMap` | Holds Authorized and Declined payments. Never holds the full card number or the CVV. Lost when the application restarts. |
| **Acquiring Bank Simulator** | Mountebank in Docker (`docker compose up`), port 8080 | Stands in for the real acquiring bank. The last digit of the card number decides the result: odd authorizes, even declines, 0 returns 503. |

## Data crossing each boundary

| Connection | Sensitive data |
|---|---|
| Merchant → Gateway | Full card number and CVV (inbound only) |
| Gateway → Bank | Full card number and CVV, needed for authorization |
| Gateway → Store | **None**: only the last four digits |
| Gateway → Merchant | **None**: only the last four digits |

## In production

| Today | In production |
|---|---|
| In-memory map | A database (e.g. PostgreSQL), with an idempotency key under a unique constraint |
| Bank simulator | The real acquiring bank, behind a circuit breaker |
| No authentication | Merchant API keys / OAuth, with payments scoped to their merchant |
| Card number passed through | Tokenised in a card vault, to reduce PCI DSS scope |
