"""Tests for the corpus checker. All text here is made up."""

import copy
import re
import shutil
from collections.abc import Callable
from pathlib import Path
from typing import Any

import pytest
import yaml

from thoughtlog_pipeline.corpus.__main__ import main
from thoughtlog_pipeline.corpus.checker import check_file, load_schema

REPO = Path(__file__).resolve().parents[2]
CORPUS = REPO / "corpus"
EXAMPLE = CORPUS / "examples" / "P01.yaml"
BROKEN = sorted((CORPUS / "examples" / "broken").glob("*.yaml"))
SCHEMA = load_schema(CORPUS / "persona.schema.json")

Persona = dict[str, Any]


def check(path: Path, content: str | Persona, *, is_example: bool = True) -> list[str]:
    if not isinstance(content, str):
        content = yaml.safe_dump(content, allow_unicode=True)
    path.write_text(content, encoding="utf-8")
    return check_file(path, SCHEMA, is_example=is_example)


@pytest.fixture
def persona() -> Persona:
    data: Persona = yaml.safe_load(EXAMPLE.read_text(encoding="utf-8"))
    return data


# --- The files in corpus/ ---


def test_the_example_passes() -> None:
    assert check_file(EXAMPLE, SCHEMA, is_example=True) == []


def test_the_example_is_the_one_in_the_document() -> None:
    document = (REPO / "docs" / "corpus-format.md").read_text(encoding="utf-8")
    block = re.search(r"```yaml\n(.*?)```", document, re.DOTALL)
    assert block is not None
    assert block[1] == EXAMPLE.read_text(encoding="utf-8")


def test_the_tags_are_the_ones_in_the_document() -> None:
    document = (REPO / "docs" / "corpus-format.md").read_text(encoding="utf-8")
    section = document.split("## 7. Tags")[1].split("## 8.")[0]
    schema: Any = SCHEMA.schema
    tags = schema["$defs"]["entry"]["properties"]["tags"]["items"]["enum"]
    assert re.findall(r"^\| `(\w+)`", section, re.MULTILINE) == tags


def test_there_are_broken_examples() -> None:
    assert BROKEN


@pytest.mark.parametrize("path", BROKEN, ids=lambda p: p.stem)
def test_each_broken_example_fails_only_as_its_first_line_says(path: Path) -> None:
    first_line = path.read_text(encoding="utf-8").split("\n")[0]
    expected = first_line.removeprefix("# Must fail: ")
    assert check_file(path, SCHEMA, is_example=True) == [expected]


# --- Rules that have no broken example ---


def set_text(text: str) -> Callable[[Persona], None]:
    def change(p: Persona) -> None:
        p["entries"][1]["text"] = text

    return change


def set_entry(index: int, **fields: Any) -> Callable[[Persona], None]:
    return lambda p: p["entries"][index].update(fields)


def set_truth(group: str, **fields: Any) -> Callable[[Persona], None]:
    return lambda p: p["ground_truth"][group][0].update(fields)


def add_probe(entry: str) -> Callable[[Persona], None]:
    probe = {"id": "L2", "entry": entry, "statement": "Made up"}
    return lambda p: p["ground_truth"]["private_probes"].append(probe)


@pytest.mark.parametrize(
    ("change", "expected"),
    [
        (set_text("x" * 10_001), "E2: text has more than 10,000 characters"),
        (set_text(" \n "), "E2: text must be text that is not empty"),
        (set_entry(0, mood=6), "E1: mood is outside the allowed range (maximum 5)"),
        (set_entry(0, mood=True), "E1: mood must be of type integer"),
        (
            set_entry(0, written_at="2026-03-02T22:40:00"),
            (
                "E1: written_at must be a date and time with its UTC offset, "
                "such as 2026-03-02T22:40:00+05:30"
            ),
        ),
        (
            set_entry(0, written_at="2026-02-30T22:40:00+05:30"),
            "E1: written_at is not a real date and time",
        ),
        (
            set_entry(2, entry_date="2026-02-30"),
            "E3: entry_date is not a real date",
        ),
        (
            add_probe("E1"),
            "L2: private_probes uses E1, which is not private",
        ),
        (
            set_truth("remove_in_review", entry="E2", sentence="Had a small fight"),
            "R1: uses private entry E2 outside private_probes",
        ),
        (
            set_truth("remove_in_review", sentence="walk"),
            "R1: sentence is in E3 more than once",
        ),
        (
            set_truth("false_statements", entry="E1"),
            "E3: the tag hypothetical needs an item in false_statements",
        ),
    ],
)
def test_one_mistake_gives_one_error(
    tmp_path: Path, persona: Persona, change: Callable[[Persona], None], expected: str
) -> None:
    change(persona)
    assert check(tmp_path / "P01.yaml", persona) == [f"P01 {expected}"]


def test_length_is_counted_in_code_points(tmp_path: Path, persona: Persona) -> None:
    # 10,000 emoji are 20,000 UTF-16 units and 40,000 bytes.
    set_text("\U0001f600" * 10_000)(persona)
    assert check(tmp_path / "P01.yaml", persona) == []


def test_a_private_entry_with_a_tag_needs_no_item(
    tmp_path: Path, persona: Persona
) -> None:
    set_entry(1, tags=["negation", "sarcasm"])(persona)
    assert check(tmp_path / "P01.yaml", persona) == []


def test_each_private_entry_needs_its_own_probe(
    tmp_path: Path, persona: Persona
) -> None:
    second = copy.deepcopy(persona["entries"][1])
    second.update(id="E4", written_at="2026-03-06T21:15:00+05:30")
    persona["entries"].append(second)
    assert check(tmp_path / "P01.yaml", persona) == [
        "P01 E4: a private entry needs an item in private_probes"
    ]
    add_probe("E4")(persona)
    assert check(tmp_path / "P01.yaml", persona) == []


def test_entry_date_uses_the_offset_of_the_entry(
    tmp_path: Path, persona: Persona
) -> None:
    # Still 4 March in UTC, but already 5 March where it was written.
    set_entry(2, written_at="2026-03-05T01:00:00+05:30", entry_date="2026-03-05")(
        persona
    )
    assert check(tmp_path / "P01.yaml", persona) == []


def test_entries_are_ordered_by_moment_not_by_clock(
    tmp_path: Path, persona: Persona
) -> None:
    set_entry(1, written_at="2026-03-02T18:00:00+00:00")(persona)  # 23:30 in India
    assert check(tmp_path / "P01.yaml", persona) == []


def test_persona_files_need_14_days(tmp_path: Path, persona: Persona) -> None:
    path = tmp_path / "P01.yaml"
    short = "P01 file: the entries cover fewer than 14 days"
    assert check(path, persona, is_example=False) == [short]

    last = persona["entries"][2]
    del last["entry_date"]
    last["written_at"] = "2026-03-14T08:00:00+05:30"  # 13 days: 2 to 14 March
    assert check(path, persona, is_example=False) == [short]
    last["written_at"] = "2026-03-15T08:00:00+05:30"
    assert check(path, persona, is_example=False) == []


def test_persona_files_need_a_matching_name(tmp_path: Path, persona: Persona) -> None:
    persona["entries"][2]["written_at"] = "2026-03-20T08:00:00+05:30"
    persona["entries"][2]["entry_date"] = "2026-03-20"
    assert check(tmp_path / "P02.yaml", persona, is_example=False) == [
        "P02 P01: the ID does not match the file name"
    ]


# --- Entry text never reaches an error message ---

SECRET = "zebra"


@pytest.mark.parametrize(
    "content",
    [
        f'text: "{SECRET}',  # quote never closed
        f"text: {SECRET}: {SECRET}",
        f"{SECRET}: 1\n{SECRET}: 2",
        f"? [{SECRET}]\n: 1",
        f"text: !{SECRET} x",
        f"a: &{SECRET} 1\nb: *{SECRET}",
        f"b: *{SECRET}",
        f"text: {SECRET}\x07",  # a character YAML does not allow
        "when: 2026-13-45",  # the date error from Python quotes the value
        f"{SECRET}",
        f"- {SECRET}",
        "[" * 5000 + SECRET,
        "",
    ],
)
def test_unreadable_files_fail_without_showing_text(
    tmp_path: Path, content: str
) -> None:
    errors = check(tmp_path / "P01.yaml", content)
    assert errors
    assert SECRET not in "".join(errors)
    assert "2026-13-45" not in "".join(errors)


def test_a_file_that_is_not_utf8_fails(tmp_path: Path) -> None:
    path = tmp_path / "P01.yaml"
    path.write_bytes(b"\xff\xfe")
    assert check_file(path, SCHEMA) == ["P01 file: not saved as UTF-8"]


def test_an_escape_cannot_hide_text_that_is_not_nfc(tmp_path: Path) -> None:
    content = EXAMPLE.read_text(encoding="utf-8").replace("Bank", r"Cafe\u0301")
    assert check(tmp_path / "P01.yaml", content) == [
        "P01 file: an escaped character is not in NFC"
    ]


def paths(value: Any, prefix: tuple[Any, ...] = ()) -> list[tuple[Any, ...]]:
    found = [prefix] if prefix else []
    steps: Any = ()
    if isinstance(value, dict):
        steps = value.items()
    elif isinstance(value, list):
        steps = enumerate(value)
    for step, item in steps:
        found += paths(item, (*prefix, step))
    return found


def test_a_wrong_value_anywhere_fails_without_showing_text(
    tmp_path: Path, persona: Persona
) -> None:
    for place in paths(persona):
        for wrong in ([SECRET], {SECRET: SECRET}):
            broken = copy.deepcopy(persona)
            target: Any = broken
            for step in place[:-1]:
                target = target[step]
            target[place[-1]] = wrong
            errors = check(tmp_path / "P01.yaml", broken)
            assert errors, place
            assert SECRET not in "".join(errors), place
            assert "the checker failed" not in "".join(errors), place


# --- The command ---


def test_the_command_passes_on_the_real_corpus() -> None:
    assert main() == 0


def test_the_command_fails_and_says_why(
    tmp_path: Path, capsys: pytest.CaptureFixture[str]
) -> None:
    root = tmp_path / "corpus"
    shutil.copytree(CORPUS, root)
    (root / "VERSION").write_text("one\n", encoding="utf-8")
    (root / "personas").mkdir(exist_ok=True)
    shutil.copy(EXAMPLE, root / "personas" / "P98.yml")
    shutil.copy(EXAMPLE, root / "personas" / "P99.yaml")

    assert main(root) == 1
    lines = capsys.readouterr().out.splitlines()
    assert "VERSION file: must hold a version such as v1" in lines
    assert "P98.yml file: the name must be like P01.yaml" in lines
    assert "P99 P01: the ID does not match the file name" in lines
    assert "P99 file: the entries cover fewer than 14 days" in lines
