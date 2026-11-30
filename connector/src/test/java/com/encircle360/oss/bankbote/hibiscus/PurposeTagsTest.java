package com.encircle360.oss.bankbote.hibiscus;

import static org.assertj.core.api.Assertions.assertThat;

import com.encircle360.oss.bankbote.hibiscus.PurposeTags.Found;
import org.junit.jupiter.api.Test;

/**
 * The SEPA identifiers in the purpose lines of a booking, read by the structure of field 86 of
 * MT940: every tag at the start of a line, in the order of the format, a value over more lines only
 * when every line but its last is full (docs/hibiscus.md, "SEPA tags in the purpose").
 */
class PurposeTagsTest {

  private static final String CREDITOR = "DE98ZZZ09999999999";

  private static Found read(String... lines) {
    return PurposeTags.read(
        lines.length > 0 ? lines[0] : null,
        lines.length > 1 ? lines[1] : null,
        lines.length > 2
            ? String.join("\n", java.util.Arrays.copyOfRange(lines, 2, lines.length))
            : null);
  }

  @Test
  void readsEveryIdentifierOfADirectDebitWithOneTagPerLine() {
    Found found =
        read(
            "EREF+987654123497",
            "MREF+10023",
            "CRED+" + CREDITOR,
            "SVWZ+Insurance premium 2026",
            "-11");

    assertThat(found).isEqualTo(new Found("987654123497", "10023", CREDITOR));
  }

  @Test
  void joinsAValueThatGoesOnInTheNextLineAfterAFullLine() {
    Found found =
        read(
            "EREF+ABCDEFGHIJKLMNOPQRSTUV",
            "WXYZ012345678",
            "MREF+MANDATE 0001/2026-ABCD",
            "EFGH-1",
            "CRED+DE51ZZZ12345678901",
            "SVWZ+Invoice 4711");

    assertThat(found)
        .isEqualTo(
            new Found(
                "ABCDEFGHIJKLMNOPQRSTUVWXYZ012345678",
                "MANDATE 0001/2026-ABCDEFGH-1",
                "DE51ZZZ12345678901"));
  }

  @Test
  void aValueThatGoesOnAfterALineShorterThanTheSubfieldIsNotReadButTheOthersAre() {
    Found found = read("EREF+ABC 123", "DEF", "MREF+MANDATE-0001", "CRED+" + CREDITOR);

    assertThat(found).isEqualTo(new Found("", "MANDATE-0001", CREDITOR));
  }

  @Test
  void readsTheLinesOfAllThreeColumnsStrippedAndWithoutBlankOnes() {
    Found found =
        PurposeTags.read(
            " EREF+E2E-0042 ", "\t", "MREF+MANDATE-0001\n\n  CRED+" + CREDITOR + "  \nSVWZ+Rent");

    assertThat(found).isEqualTo(new Found("E2E-0042", "MANDATE-0001", CREDITOR));
  }

  @Test
  void tagsOfTheFormatThatHibiscusDoesNotKnowEndTheValueBeforeThem() {
    Found found =
        read(
            "EREF+E2E-0042",
            "MREF+MANDATE-0001",
            "CRED+" + CREDITOR,
            "COAM+0,00",
            "OAMT+12,50",
            "SVWZ+RETURN AC04",
            "ABWA+Example Collector",
            "ABWE+Erika Example");

    assertThat(found).isEqualTo(new Found("E2E-0042", "MANDATE-0001", CREDITOR));
  }

  @Test
  void aTextWithoutTagsOrNothingAtAllNamesNothing() {
    assertThat(read("Invoice 4711", "Customer 0815")).isEqualTo(Found.NONE);
    assertThat(PurposeTags.read(null, null, null)).isEqualTo(Found.NONE);
    assertThat(PurposeTags.read("", " ", "\n")).isEqualTo(Found.NONE);
  }

  @Test
  void aPurposeThatDoesNotBeginWithATagNamesNothing() {
    assertThat(read("Invoice 4711", "EREF+E2E-0042", "MREF+MANDATE-0001")).isEqualTo(Found.NONE);
  }

  @Test
  void tagsOutOfTheOrderOfTheFormatOrTwiceNameNothing() {
    assertThat(read("MREF+MANDATE-0001", "EREF+E2E-0042")).isEqualTo(Found.NONE);
    assertThat(read("EREF+E2E-0042", "MREF+MANDATE-0001", "MREF+MANDATE-0002"))
        .isEqualTo(Found.NONE);
    assertThat(read("EREF+E2E-0042", "SVWZ+Rent", "CRED+" + CREDITOR)).isEqualTo(Found.NONE);
  }

  @Test
  void aLineWithATagOnlyHibiscusKnowsNamesNothingSinceTheTwoReadTheValueBeforeItDifferently() {
    assertThat(read("EREF+E2E-0042", "MREF+MANDATE-0001", "IBAN+DE02123456780000000001"))
        .isEqualTo(Found.NONE);
    assertThat(read("EREF+E2E-0042", "BIC+EXAMPLEXXXXX")).isEqualTo(Found.NONE);
    assertThat(read("EREF+E2E-0042", "DBET+X")).isEqualTo(Found.NONE);
    assertThat(read("EREF+E2E-0042", "TAN1+123456")).isEqualTo(Found.NONE);
    assertThat(read("EREF+E2E-0042", "TAN+123456")).isEqualTo(Found.NONE);
  }

  @Test
  void aTagThatAppearsAgainInsideTheTextIsAmbiguous() {
    assertThat(read("EREF+E2E-0042", "MREF+MANDATE-0001", "SVWZ+old MREF+MANDATE-0000"))
        .isEqualTo(new Found("E2E-0042", "", ""));
    assertThat(read("EREF+E2E-0042", "MREF+MANDATE-0001", "SVWZ+see MREF:MANDATE-0000"))
        .isEqualTo(new Found("E2E-0042", "", ""));
  }

  @Test
  void aValueThatHoldsAnotherTagIsAmbiguous() {
    assertThat(read("EREF+E2E-0042 MREF+MANDATE-0001 SVWZ+Rent")).isEqualTo(Found.NONE);
    assertThat(read("EREF+E2E-0042", "MREF+MANDATE-0001XBIC+1"))
        .isEqualTo(new Found("E2E-0042", "", ""));
  }

  @Test
  void aValueOutsideTheRulesOfSepaIsNotRead() {
    assertThat(read("EREF+NOTPROVIDED", "MREF+nonref", "CRED+" + CREDITOR))
        .isEqualTo(new Found("", "", CREDITOR));
    assertThat(read("EREF+", "MREF+  ")).isEqualTo(Found.NONE);
    assertThat(read("EREF+ABCDEFGHIJKLMNOPQRSTUV", "WXYZ0123456789", "MREF+MÜLLER-0001"))
        .isEqualTo(Found.NONE);
    assertThat(read("EREF+E2E_0042", "MREF+MANDATE;0001")).isEqualTo(Found.NONE);
  }

  @Test
  void aLineLongerThanTheSubfieldOfTheFormatIsNotRead() {
    assertThat(read("EREF+ABCDEFGHIJKLMNOPQRSTUVW", "MREF+MANDATE-0001"))
        .isEqualTo(new Found("", "MANDATE-0001", ""));
    assertThat(read("EREF+ABCDEFGHIJKLMNOPQRSTUV", "WXYZ0123456789ABCDEFGHIJKLMN"))
        .isEqualTo(Found.NONE);
  }

  @Test
  void aValueOfThirtyFiveCharactersIsTheLongestRead() {
    assertThat(read("EREF+ABCDEFGHIJKLMNOPQRSTUV", "WXYZ012345678").endToEndId()).hasSize(35);
    assertThat(read("EREF+ABCDEFGHIJKLMNOPQRSTUV", "WXYZ0123456789").endToEndId()).isEmpty();
  }

  @Test
  void aCreditorIdentifierIsReadOnlyInItsFormatAndWithItsCheckDigits() {
    assertThat(read("CRED+DE51ABC12345678901").creditorId()).isEqualTo("DE51ABC12345678901");
    assertThat(read("CRED+DE54ZZZ09999999999").creditorId()).isEmpty();
    assertThat(read("CRED+de98zzz09999999999").creditorId()).isEmpty();
    assertThat(read("CRED+DE98ZZZ").creditorId()).isEmpty();
    assertThat(read("CRED+DE98ZZZ0999999999-9").creditorId()).isEmpty();
    assertThat(read("CRED+D198ZZZ09999999999").creditorId()).isEmpty();
  }

  @Test
  void showsNothingOfWhatItFound() {
    assertThat(new Found("E2E-0042", "MANDATE-0001", CREDITOR).toString()).isEqualTo("Found[]");
  }
}
