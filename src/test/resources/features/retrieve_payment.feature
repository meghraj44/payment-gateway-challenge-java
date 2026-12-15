Feature: Retrieve a payment
  As a merchant
  I want to look up a payment I made earlier
  So that I can reconcile my orders

  Background:
    Given the bank simulator is running

  Scenario: A processed payment can be retrieved with the same details
    Given a merchant has paid 2500 USD with card "2222405343248877" expiring 6 next year
    When the merchant retrieves that payment
    Then the response status is 200
    And the payment status is "Authorized"
    And the retrieved payment matches the processed payment

  Scenario: A declined payment can be retrieved too
    Given a merchant has paid 700 EUR with card "2222405343248112" expiring 6 next year
    When the merchant retrieves that payment
    Then the response status is 200
    And the payment status is "Declined"

  Scenario: An unknown payment is not found
    When the merchant retrieves payment "00000000-0000-0000-0000-000000000000"
    Then the response status is 404
