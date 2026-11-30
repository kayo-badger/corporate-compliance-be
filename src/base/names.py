"""Capitalization rules for human-entered names."""

import re

_WORD = re.compile(r"[^\W_]+(?:['\u2019][^\W_]+)*")
_CONNECTORS = {
    "a",
    "an",
    "and",
    "as",
    "at",
    "by",
    "for",
    "from",
    "in",
    "into",
    "is",
    "of",
    "on",
    "or",
    "the",
    "to",
    "with",
}
_BUSINESS_ACRONYMS = {
    "AGM",
    "DAO",
    "DCSI",
    "DOI",
    "INGO",
    "IRD",
    "IT",
    "KYC",
    "LLC",
    "LLP",
    "NGO",
    "OCR",
    "PAN",
    "SSF",
    "TDS",
    "VAT",
}


def title_case_name(value: str, *, business: bool = False) -> str:
    value = value.strip()
    # An uppercase token alongside ordinary cased words can be a brand or initialism.
    has_cased_business_word = business and any(
        len(word) > 1
        and word != word.upper()
        and word.upper() not in _BUSINESS_ACRONYMS
        and word.lower() not in _CONNECTORS
        for word in _WORD.findall(value)
    )
    first_word = True

    def format_word(match):
        nonlocal first_word
        word = match[0]
        initial, first_word = first_word, False
        # Respect explicit internal capitals, code-like tokens and uncased scripts.
        if not word.isalpha() and "'" not in word and "\u2019" not in word:
            return word
        if not (word.islower() or word.isupper() or word.istitle()):
            return word
        lower = word.lower()
        if not initial and lower in _CONNECTORS:
            return lower
        if business:
            if word.upper() in _BUSINESS_ACRONYMS:
                return word.upper()
            # Keep short initialisms in registered names, including "ABC Trading".
            if (
                word.isupper()
                and lower not in {"pvt", "ltd", "tax"}
                and (len(word) <= 3 or has_cased_business_word)
            ):
                return word
        # Irish and French surname prefixes, while keeping possessives like Nepal's.
        if lower.startswith(("o'", "o\u2019", "d'", "d\u2019")):
            return word[:2].capitalize() + word[2:].capitalize()
        return word.capitalize()

    return _WORD.sub(format_word, value)
