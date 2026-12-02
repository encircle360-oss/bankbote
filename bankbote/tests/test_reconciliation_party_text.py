"""How the page writes a party, run with Node (format.js imports nothing, so its source runs as it is): its kind,
then the name with the id behind it as the server labels it, or the id alone where the server gives no label.
Where Node is missing the tests are skipped."""

from unittest import TestCase, skipUnless

from bankbote.tests.test_reconciliation_capture_form import NODE, run

DESK = "globalThis.__ = (text) => `[${text}]`"


def party_text(*args: str) -> str:
	arguments = ", ".join(f"{argument!r}" for argument in args)
	return run("format.js", f"({DESK}, party_text({arguments}))")


@skipUnless(NODE, "Node is not installed")
class PartyTextTest(TestCase):
	def test_the_kind_and_the_name_with_the_id_behind_it(self):
		self.assertEqual(
			party_text("Supplier", "70404", "Example Parcel Ltd (70404)"),
			"[Supplier] Example Parcel Ltd (70404)",
		)

	def test_the_id_alone_where_the_server_gives_no_label(self):
		self.assertEqual(party_text("Supplier", "70404", ""), "[Supplier] 70404")

	def test_without_a_kind_only_the_label(self):
		self.assertEqual(party_text("", "70404", "Example Parcel Ltd (70404)"), "Example Parcel Ltd (70404)")

	def test_no_party_no_text(self):
		self.assertEqual(party_text("Supplier", "", ""), "")
