import re

import nepali_datetime
from django.core.exceptions import ValidationError
from django.utils import timezone


def validate_bs_date(value):
    if not value:
        return
    try:
        if not re.fullmatch(r"\d{4}-\d{2}-\d{2}", value):
            raise ValueError
        nepali_datetime.date(*(int(part) for part in value.split("-")))
    except (ValueError, TypeError, OverflowError) as exc:
        raise ValidationError("Enter a valid Bikram Sambat date as YYYY-MM-DD.") from exc


def validate_past_date(value):
    if value and value > timezone.localdate():
        raise ValidationError("This date cannot be in the future.")


def validate_brand_colors(value):
    if (
        not isinstance(value, list)
        or len(value) > 8
        or any(
            not isinstance(color, str) or not re.fullmatch(r"#[0-9a-fA-F]{6}", color)
            for color in value
        )
    ):
        raise ValidationError("Use up to eight hexadecimal colors, such as #256341.")
