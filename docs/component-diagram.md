# Component diagram

The inside of the **Payment Gateway API** container: its main classes and how a request moves
between them. Package names are relative to `com.checkout.payment.gateway`.

```mermaid
flowchart TB
    merchant["<b>Merchant</b><br/><i>External system</i>"]
    bank["<b>Acquiring Bank Simulator</b><br/><i>External system, port 8080</i>"]

    subgraph api["Payment Gateway API (Spring Boot)"]
        direction TB

        subgraph web["Web layer"]
            controller["<b>PaymentGatewayController</b><br/><i>controller</i><br/>POST /payments, GET /payments/{id}.<br/>HTTP only: maps requests and status codes"]
            validation["<b>Bean Validation</b><br/><i>PostPaymentRequest annotations,<br/>ValidExpiryDate + ExpiryDateValidator</i><br/>Runs on @Valid, before the controller method"]
            handler["<b>CommonExceptionHandler</b><br/><i>exception</i><br/>Turns exceptions into<br/>400 / 404 / 502 responses"]
        end

        subgraph core["Business layer"]
            service["<b>PaymentGatewayService</b><br/><i>service</i><br/>Calls the bank, builds the Payment<br/>with the last four digits, stores it"]
        end

        subgraph infra["Integration and storage"]
            client["<b>AcquiringBankClient</b><br/><i>client</i><br/>Maps to the bank's format (MM/YYYY expiry).<br/>Wraps every failure in AcquiringBankException"]
            repo["<b>PaymentsRepository</b><br/><i>repository, interface</i><br/>InMemoryPaymentsRepository:<br/>ConcurrentHashMap keyed by payment id"]
        end

        config["<b>ApplicationConfiguration + BankProperties</b><br/><i>configuration</i><br/>Typed bank.* settings,<br/>RestTemplate with timeouts, Clock"]
    end

    merchant -- "JSON / HTTP" --> controller
    controller -. "@Valid" .-> validation
    validation -. "invalid: MethodArgumentNotValidException" .-> handler
    controller -- "processPayment / getPaymentById" --> service
    service -- "authorize(request)" --> client
    service -- "add / get" --> repo
    client -- "POST /payments" --> bank
    service -. "PaymentNotFoundException" .-> handler
    client -. "AcquiringBankException" .-> handler
    config -. "RestTemplate" .-> client
    config -. "Clock" .-> validation

    classDef external fill:#999999,stroke:#6b6b6b,color:#fff
    classDef component fill:#85bbf0,stroke:#5d82a8,color:#000
    classDef support fill:#dbe9f7,stroke:#5d82a8,color:#000
    class merchant,bank external
    class controller,service,client,repo component
    class validation,handler,config support
```

Solid arrows are calls on the normal path. Dotted arrows are exceptions, validation and wiring.

## Components

| Component | Package | Responsibility | Depends on |
|---|---|---|---|
| `PaymentGatewayController` | `controller` | HTTP endpoints. Returns `201` + `Location` for a processed payment and `200` for a lookup. No business logic. | Service |
| Bean Validation (`PostPaymentRequest`, `@ValidExpiryDate`, `ExpiryDateValidator`) | `model`, `validation` | Field rules declared as annotations. One class-level rule checks that month + year is not in the past, using the injected `Clock`. | `Clock` |
| `CommonExceptionHandler` | `exception` | One place mapping exceptions to responses: invalid → 400 Rejected, unknown id → 404, wrong method → 405, wrong content type → 415, bank failure → 502, anything unexpected → 500 without internal details. | — |
| `PaymentGatewayService` | `service` | The payment flow: bank call → `Payment` with last four digits → store. Only ever receives valid requests. | Bank client, repository |
| `AcquiringBankClient` | `client` | The only class that knows the bank's API. Translates the request (snake_case, zero-padded `MM/YYYY`) and wraps every failure (5xx, 4xx, timeout, refused connection). | `RestTemplate` |
| `PaymentsRepository` / `InMemoryPaymentsRepository` | `repository` | Interface the service depends on, and its thread-safe in-memory implementation. | — |
| `ApplicationConfiguration`, `BankProperties` | `configuration` | Typed, validated `bank.*` settings; `RestTemplate` with connect/read timeouts; a `Clock`. | Properties |

## Data models

```mermaid
classDiagram
    direction LR
    class PostPaymentRequest {
        <<API input>>
        String cardNumber
        Integer expiryMonth
        Integer expiryYear
        String currency
        Long amount
        String cvv
    }
    class BankPaymentRequest {
        <<bank input>>
        String card_number
        String expiry_date
        String currency
        long amount
        String cvv
    }
    class Payment {
        <<stored>>
        UUID id
        PaymentStatus status
        String cardNumberLastFour
        int expiryMonth
        int expiryYear
        String currency
        long amount
    }
    class PaymentResponse {
        <<API output>>
        UUID id
        PaymentStatus status
        String cardNumberLastFour
        int expiryMonth
        int expiryYear
        String currency
        long amount
    }
    class PaymentStatus {
        <<enum>>
        AUTHORIZED
        DECLINED
        REJECTED
    }

    PostPaymentRequest ..> BankPaymentRequest : AcquiringBankClient maps
    PostPaymentRequest ..> Payment : service keeps last four digits only
    Payment ..> PaymentResponse : PaymentResponse.from()
    Payment --> PaymentStatus
```

The full card number and the CVV exist only in `PostPaymentRequest` and `BankPaymentRequest`, for
the length of one request. Neither `Payment` (stored) nor `PaymentResponse` (returned) can hold
them.

## Design rules this structure enforces

- **Dependencies point one way:** web → business → integration/storage. The service does not
  know about HTTP, and the controller does not know about the bank.
- **Validation happens at the boundary:** an invalid request is stopped before it reaches the
  service, so the bank is never called for it.
- **The bank's format is contained:** only `AcquiringBankClient` and its package-private DTOs
  know it. Changing banks changes one package.
- **Errors are mapped in one place:** components throw meaningful exceptions, and
  `CommonExceptionHandler` decides the HTTP response.
