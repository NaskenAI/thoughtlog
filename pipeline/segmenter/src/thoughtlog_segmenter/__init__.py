"""Span segmenter for ThoughtLog entries.

Placeholder for milestone A. Task C1 replaces this with the real
segmenter (spec FR-B-10 to FR-B-13). It must keep zero third-party
dependencies, so the backend can install it on its own.
"""

__all__ = ["segment"]


def segment(text: str) -> list[str]:
    """Placeholder: returns the whole text as one span, or nothing if empty."""
    return [text] if text else []
