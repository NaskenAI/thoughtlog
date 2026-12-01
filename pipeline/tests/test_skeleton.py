"""Skeleton tests for milestone A.

They prove the project installs, the segmenter package can be imported,
and network access is blocked in every test.
"""

import socket

import pytest
from hypothesis import given
from hypothesis import strategies as st
from thoughtlog_segmenter import segment


@given(st.text())
def test_segment_pieces_join_back_to_the_input(text: str) -> None:
    assert "".join(segment(text)) == text


def test_segment_of_empty_text_is_empty() -> None:
    assert segment("") == []


@pytest.mark.filterwarnings("ignore:A test tried to use socket")
def test_network_is_blocked_in_tests() -> None:
    # pytest-socket raises an error (a RuntimeError) when any test opens a socket.
    with pytest.raises(RuntimeError):
        socket.socket()
