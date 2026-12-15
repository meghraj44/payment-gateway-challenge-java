Feature: Process a card payment
  As a merchant
  I want to send my shopper's card payment through the gateway
  So that I know whether the payment was authorized, declined or rejected

  These scenarios run against the real bank simulator. It decides by the card number's
  last digit: odd authorizes, even declines, 0 makes the bank unavailable.

  Background:
    Given the bank simulator is running

  Scenario: The bank authorizes a payment
    When a merchant pays 1050 GBP with card "2222405343248877" expiring 4 next year
    Then the response status is 201
    And the payment status is "Authorized"
    And the response shows only the last four card digits "8877"
    And the response contains no full card number or CVV
    And the response has a Location header for the payment

  Scenario: The bank declines a payment
    When a merchant pays 1050 GBP with card "2222405343248112" expiring 4 next year
    Then the response status is 201
    And the payment status is "Declined"

  Scenario Outline: The simulator's decision follows the card's last digit
    When a merchant pays <amount> <currency> with card "<card>" expiring 12 next year
    Then the response status is 201
    And the payment status is "<status>"

    Examples:
      | card             | amount | currency | status     |
      | 2222405343248871 | 100    | USD      | Authorized |
      | 2222405343248873 | 99999  | EUR      | Authorized |
      | 2222405343248114 | 1      | GBP      | Declined   |
      | 2222405343248116 | 500    | USD      | Declined   |

  Scenario: The bank is unavailable
    When a merchant pays 1050 GBP with card "2222405343248870" expiring 4 next year
    Then the response status is 502
    And the error message says the bank is unavailable

  Scenario: Invalid details are rejected before reaching the bank
    When a merchant pays 1050 JPY with card "1234" expiring 13 next year
    Then the response status is 400
    And the payment status is "Rejected"
    And the errors include:
      | field        | message                       |
      | card_number  | must be 14-19 digits          |
      | currency     | must be one of GBP, USD, EUR  |
      | expiry_month | must be between 1 and 12      |

  Scenario: An expired card is rejected
    When a merchant pays 1050 GBP with card "2222405343248877" expiring 1 in 2020
    Then the response status is 400
    And the payment status is "Rejected"
    And the errors include:
      | field       | message          |
      | expiry_year | card has expired |
