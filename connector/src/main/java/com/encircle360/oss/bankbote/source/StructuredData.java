package com.encircle360.oss.bankbote.source;

import java.util.Objects;
import java.util.Set;

/**
 * What the source states about a transaction in fields of their own, beside purpose and reference:
 * information for people only. None of it is part of the identifier of the transaction, and a
 * target that cannot store it gets the transaction without it. Every value is empty, never null,
 * when the source has none.
 *
 * <p>{@link #toString()} shows nothing: a mandate reference or a creditor identifier can name a
 * person.
 *
 * @param endToEndId the SEPA end-to-end reference
 * @param mandateReference the mandate reference of a SEPA direct debit
 * @param creditorId the creditor identifier of a SEPA direct debit
 * @param transactionCode the business transaction code of the bank (GVC)
 * @param transactionCodeAddition what the bank adds to the business transaction code
 * @param purposeCode the ISO 20022 purpose code
 * @param payPalBankReferenceId PayPal's reference of the bank for a deposit or withdrawal
 * @param payPalReferenceId the id of the PayPal transaction the record relates to
 * @param fromPurpose the identifiers the source read from the purpose text, not from a field of
 *     their own; a target gets them only where it can say so
 */
public record StructuredData(
    String endToEndId,
    String mandateReference,
    String creditorId,
    String transactionCode,
    String transactionCodeAddition,
    String purposeCode,
    String payPalBankReferenceId,
    String payPalReferenceId,
    Set<Reference> fromPurpose) {

  /**
   * The SEPA identifiers a source can read from the purpose text instead of a field of their own.
   */
  public enum Reference {
    END_TO_END_ID,
    MANDATE_REFERENCE,
    CREDITOR_ID
  }

  /** Nothing beyond the fields every source fills. */
  public static final StructuredData NONE = new StructuredData("", "", "", "", "", "", "", "");

  /** Structured data that the source holds in fields of their own only. */
  public StructuredData(
      String endToEndId,
      String mandateReference,
      String creditorId,
      String transactionCode,
      String transactionCodeAddition,
      String purposeCode,
      String payPalBankReferenceId,
      String payPalReferenceId) {
    this(
        endToEndId,
        mandateReference,
        creditorId,
        transactionCode,
        transactionCodeAddition,
        purposeCode,
        payPalBankReferenceId,
        payPalReferenceId,
        Set.of());
  }

  public StructuredData {
    fromPurpose = Set.copyOf(fromPurpose);
    Objects.requireNonNull(endToEndId);
    Objects.requireNonNull(mandateReference);
    Objects.requireNonNull(creditorId);
    Objects.requireNonNull(transactionCode);
    Objects.requireNonNull(transactionCodeAddition);
    Objects.requireNonNull(purposeCode);
    Objects.requireNonNull(payPalBankReferenceId);
    Objects.requireNonNull(payPalReferenceId);
  }

  /** SEPA data of a bank, as Hibiscus Server holds it in its columns. */
  public static StructuredData sepa(
      String endToEndId,
      String mandateReference,
      String creditorId,
      String transactionCode,
      String transactionCodeAddition,
      String purposeCode) {
    return sepa(
        endToEndId,
        mandateReference,
        creditorId,
        transactionCode,
        transactionCodeAddition,
        purposeCode,
        Set.of());
  }

  /**
   * SEPA data of a bank, the identifiers named in {@code fromPurpose} read from the purpose text
   * because their column was empty.
   */
  public static StructuredData sepa(
      String endToEndId,
      String mandateReference,
      String creditorId,
      String transactionCode,
      String transactionCodeAddition,
      String purposeCode,
      Set<Reference> fromPurpose) {
    return new StructuredData(
        endToEndId,
        mandateReference,
        creditorId,
        transactionCode,
        transactionCodeAddition,
        purposeCode,
        "",
        "",
        fromPurpose);
  }

  /** The references of a PayPal record. */
  public static StructuredData payPal(String bankReferenceId, String referenceId) {
    return new StructuredData("", "", "", "", "", "", bankReferenceId, referenceId);
  }

  @Override
  public String toString() {
    return "StructuredData[]";
  }
}
