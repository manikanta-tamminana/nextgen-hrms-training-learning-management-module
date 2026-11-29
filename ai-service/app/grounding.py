"""Cheap checks that model-written text stays with the supplied facts.

They catch invented numbers and links, and the callers check identifiers. They
cannot show that a sentence is sensible: results are labelled and reviewable.
The backend repeats these checks.
"""

import re
from decimal import Decimal

_NUMBER = re.compile(r"\d+(?:\.\d+)?")
_LINK = re.compile(r"https?://|www\.", re.IGNORECASE)


def numbers_in(text: str) -> set[Decimal]:
    return {Decimal(match).normalize() for match in _NUMBER.findall(text)}


def accepts(text: str | None, allowed: set[Decimal], maximum_length: int) -> bool:
    """True when text is present, short enough, link free and uses only supplied numbers."""
    if not text or not text.strip() or len(text) > maximum_length or _LINK.search(text):
        return False
    return numbers_in(text) <= allowed
