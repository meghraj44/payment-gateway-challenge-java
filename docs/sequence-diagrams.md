# Sequence diagrams

Step by step, what happens for each request and outcome.

1. [Process a payment: Authorized or Declined](#1-process-a-payment-authorized-or-declined)
2. [Process a payment: Rejected](#2-process-a-payment-rejected)
3. [Process a payment: bank failure](#3-process-a-payment-bank-failure)
4. [Retrieve a payment](#4-retrieve-a-payment)

---

## 1. Process a payment: Authorized or Declined

The bank decides from the card number's last digit: odd authorizes, even declines.

```mermaid
sequenceDiagram
    autonumber
    actor M as Merchant
    participant C as PaymentGatewayController
    participant V as Bean Validation
    participant S as PaymentGatewayService
    participant B as AcquiringBankClient
    participant Bank as Bank Simulator
    participant R as PaymentsRepository

    M->>C: POST /payments<br/>{card_number, expiry_month, expiry_year, currency, amount, cvv}
    C->>V: @Valid PostPaymentRequest
    V-->>C: valid
    C->>S: processPayment(request)
    S->>B: authorize(request)
    B->>Bank: POST /payments<br/>{card_number, expiry_date: "04/2027", currency, amount, cvv}
    alt card ends in odd digit
        Bank-->>B: 200 {authorized: true, authorization_code}
        B-->>S: true
        Note over S: status = Authorized
    else card ends in even digit
        Bank-->>B: 200 {authorized: false}
        B-->>S: false
        Note over S: status = Declined
    end
    Note over S: new Payment(UUID, status, last four digits, ...)<br/>full card number and CVV are dropped here
    S->>R: add(payment)
    S-->>C: payment
    C-->>M: 201 Created<br/>Location: /payments/{id}<br/>{id, status, card_number_last_four, ...}
```

**Points to notice**
- Authorized and Declined both return **201**: the bank processed the payment either way, and a
  decline is a normal business outcome.
- The expiry is combined and zero-padded into the bank's `MM/YYYY` format (step 6).
- Only the last four digits reach the repository and the response.

---

## 2. Process a payment: Rejected

```mermaid
sequenceDiagram
    autonumber
    actor M as Merchant
    participant C as PaymentGatewayController
    participant V as Bean Validation
    participant H as CommonExceptionHandler
    participant S as PaymentGatewayService
    participant Bank as Bank Simulator

    M->>C: POST /payments<br/>{card_number: "1234", currency: "JPY", ...}
    C->>V: @Valid PostPaymentRequest
    Note over V: field constraints (@NotNull, @Pattern, @Min/@Max, @Positive)<br/>and @ValidExpiryDate collect every error
    V-->>H: MethodArgumentNotValidException
    Note over H: field names translated to JSON names<br/>(cardNumber becomes card_number), sorted
    H-->>M: 400 Bad Request<br/>{status: "Rejected", errors: [{field, message}, ...]}
    Note over S,Bank: never called, nothing stored
```

The same response, with one error, is returned if the body cannot be parsed:
- malformed JSON → `{"message": "request body is not valid JSON"}`
- a wrong type such as `"amount": 10.5` → `{"field": "amount", "message": "has the wrong type"}`

In that case Spring throws `HttpMessageNotReadableException` before validation runs, and
`CommonExceptionHandler` maps it to the same Rejected shape.

---

## 3. Process a payment: bank failure

The simulator returns `503` when the card number ends in 0. A timeout, a refused connection or a
`4xx` from the bank follows the same path.

```mermaid
sequenceDiagram
    autonumber
    actor M as Merchant
    participant C as PaymentGatewayController
    participant S as PaymentGatewayService
    participant B as AcquiringBankClient
    participant Bank as Bank Simulator
    participant R as PaymentsRepository
    participant H as CommonExceptionHandler

    M->>C: POST /payments {card_number: "...0", ...}
    Note over C: validation passes (omitted)
    C->>S: processPayment(request)
    S->>B: authorize(request)
    B->>Bank: POST /payments
    Bank-->>B: 503 Service Unavailable
    Note over B: RestClientException caught,<br/>logged without card data
    B-->>S: throws AcquiringBankException
    Note over S,R: exception exits before add():<br/>nothing is stored
    S-->>H: AcquiringBankException
    H-->>M: 502 Bad Gateway<br/>{message: "The acquiring bank is unavailable, please try again later"}
```

**Why nothing is stored:** without an answer from the bank, the outcome is unknown. Recording it as
Authorized or Declined would be wrong. In production this is where a *Pending* status and later
reconciliation would come in, because after a timeout the bank may still have authorized the
payment.

**Why 502:** the gateway itself is healthy, but its upstream failed. That is what 502 Bad Gateway
means.

---

## 4. Retrieve a payment

```mermaid
sequenceDiagram
    autonumber
    actor M as Merchant
    participant C as PaymentGatewayController
    participant S as PaymentGatewayService
    participant R as PaymentsRepository
    participant H as CommonExceptionHandler

    M->>C: GET /payments/{id}
    alt id is not a UUID
        C-->>H: MethodArgumentTypeMismatchException
        H-->>M: 400 {message: "Payment id must be a valid UUID"}
    else id is a UUID
        C->>S: getPaymentById(id)
        S->>R: get(id)
        alt payment exists
            R-->>S: Optional[payment]
            S-->>C: payment
            C-->>M: 200 OK<br/>{id, status, card_number_last_four, expiry_month, expiry_year, currency, amount}
        else unknown id
            R-->>S: Optional.empty
            S-->>H: PaymentNotFoundException
            H-->>M: 404 {message: "Payment not found"}
        end
    end
```

The bank is not involved: retrieval reads only what the gateway stored.
