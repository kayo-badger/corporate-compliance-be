import pytest

from src.base.names import title_case_name


@pytest.mark.parametrize(
    ("value", "business", "expected"),
    [
        ("asha-thapa O'NEILL", False, "Asha-Thapa O'Neill"),
        ("A.B. McDonald", False, "A.B. McDonald"),
        ("राम बहादुर", False, "राम बहादुर"),
        ("pan kumar", False, "Pan Kumar"),
        ("UNESCO and eSewa", True, "UNESCO and eSewa"),
        ("tax filing for the D01 return", True, "Tax Filing for the D01 Return"),
        ("VAT REGISTRATION", True, "VAT Registration"),
    ],
)
def test_name_formatting_preserves_meaning_and_is_stable(value, business, expected):
    assert title_case_name(value, business=business) == expected
    assert title_case_name(expected, business=business) == expected
