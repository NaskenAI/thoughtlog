"""Checks persona files against docs/corpus-format.md, section 10.

Error messages give the file, an ID or a line, and the rule. They never contain
text from the file, and library error messages are never passed on, because
those can quote the entry.
"""

import json
import re
import unicodedata
from collections import Counter
from collections.abc import Callable, Iterator
from datetime import date, datetime
from pathlib import Path
from typing import Any

import yaml
from jsonschema import Draft202012Validator
from jsonschema.exceptions import ValidationError

MIN_DAYS = 14

# A non-private entry with the tag needs an item in this answer-key list.
TAG_NEEDS = {
    "negation": "negations",
    "hypothetical": "false_statements",
    "sarcasm": "false_statements",
    "casual_diagnosis": "false_statements",
    "instruction_attempt": "false_statements",
}

_SAFE_ID = re.compile(r"[PEGNFRL][0-9]{1,4}")


class CorpusFormatError(Exception):
    """A file that cannot be read. The message is safe to print."""


class _Loader(yaml.SafeLoader):
    """SafeLoader that also refuses repeated fields and YAML aliases."""

    def compose_node(self, parent: yaml.Node | None, index: Any) -> yaml.Node:
        if self.check_event(yaml.AliasEvent):
            line = self.peek_event().start_mark.line + 1  # type: ignore[no-untyped-call]
            raise CorpusFormatError(f"line {line}: YAML aliases are not allowed")
        return super().compose_node(parent, index)

    def construct_mapping(
        self, node: yaml.MappingNode, deep: bool = False
    ) -> dict[Any, Any]:
        seen = set()
        for key, _ in node.value:
            if not isinstance(key, yaml.ScalarNode):
                continue
            if key.value in seen:
                line = key.start_mark.line + 1
                raise CorpusFormatError(f"line {line}: the same field is written twice")
            seen.add(key.value)
        return super().construct_mapping(node, deep)


def load_schema(path: Path) -> Draft202012Validator:
    schema = json.loads(path.read_text(encoding="utf-8"))
    Draft202012Validator.check_schema(schema)
    return Draft202012Validator(schema)


def check_file(
    path: Path, schema: Draft202012Validator, *, is_example: bool = False
) -> list[str]:
    """Return the errors in one persona file. An empty list means it passes.

    Example files need not match their file name or cover 14 days.
    """
    try:
        persona = _read(path)
        problems = list(dict.fromkeys(_schema_problems(persona, schema)))
        # The other rules need the right fields, so they wait for the schema.
        if not problems:
            problems = list(dict.fromkeys(_rule_problems(persona)))
            if not is_example:
                problems += _persona_folder_problems(path, persona)
    except CorpusFormatError as error:
        problems = [str(error)]
    except Exception as error:  # noqa: BLE001 (a traceback could show entry text)
        problems = [f"the checker failed ({type(error).__name__})"]
    return [f"{path.stem} {problem}" for problem in problems]


def _read(path: Path) -> Any:
    try:
        content = path.read_bytes().decode("utf-8")
    except UnicodeDecodeError:
        raise CorpusFormatError("file: not saved as UTF-8") from None
    for number, line in enumerate(content.split("\n"), start=1):
        if not unicodedata.is_normalized("NFC", line):
            raise CorpusFormatError(f"line {number}: not in NFC")
    try:
        data = yaml.load(content, Loader=_Loader)
    except yaml.MarkedYAMLError as error:
        mark = error.problem_mark
        where = f"line {mark.line + 1}" if mark else "file"
        raise CorpusFormatError(f"{where}: not valid YAML") from None
    except (yaml.YAMLError, ValueError, RecursionError):
        raise CorpusFormatError("file: not valid YAML") from None
    # "e\u0301" inside quotes is plain ASCII in the file but not NFC once read.
    if not all(unicodedata.is_normalized("NFC", text) for text in _strings(data)):
        raise CorpusFormatError("file: an escaped character is not in NFC")
    return data


def _strings(value: Any) -> Iterator[str]:
    if isinstance(value, str):
        yield value
    elif isinstance(value, dict):
        for key, item in value.items():
            yield from _strings(key)
            yield from _strings(item)
    elif isinstance(value, list):
        for item in value:
            yield from _strings(item)


# --- Rule 1 (also 8 and 9): the JSON Schema ---


def _schema_problems(persona: Any, schema: Draft202012Validator) -> Iterator[str]:
    errors = sorted(schema.iter_errors(persona), key=lambda e: list(map(str, e.path)))
    for error in errors:
        where, field = _locate(persona, list(error.absolute_path))
        limit: Any = error.validator_value
        if error.validator == "required":
            present: Any = error.instance
            for name in limit:
                if name not in present:
                    yield f"{where}: {name} is missing"
        elif error.validator == "additionalProperties":
            # The name is not shown: with wrong indentation it can be entry text.
            yield f"{where}: has a field that is not in the format"
        else:
            yield f"{where}: {field} {_describe(error)}"


def _locate(persona: Any, path: list[str | int]) -> tuple[str, str]:
    """Turn a path into the nearest ID (or position) and a field name."""
    where, field, value = "file", "the file", persona
    for step in path:
        value = value[step]
        if isinstance(step, str):
            field = step
        elif isinstance(value, dict) and field != "support":
            found = value.get("id")
            safe = isinstance(found, str) and _SAFE_ID.fullmatch(found)
            where = str(found) if safe else f"{field} item {step + 1}"
    return where, field


def _describe(error: ValidationError) -> str:
    limit: Any = error.validator_value
    rule: Any = error.schema
    match error.validator:
        case "enum":
            return "has a value that is not allowed"
        case "type":
            return f"must be of type {limit}"
        case "pattern":
            return f"must be {rule['description']}"
        case "maxLength":
            return f"has more than {limit:,} characters"
        case "minimum" | "maximum":
            return f"is outside the allowed range ({error.validator} {limit})"
        case "minItems":
            return f"needs at least {limit} item"
        case "uniqueItems":
            return "has the same value twice"
        case _:
            return f"breaks the schema rule {error.validator}"


# --- Rules 4 to 7 and 10 to 13: what a schema cannot say ---


def _rule_problems(persona: dict[str, Any]) -> Iterator[str]:
    entries = persona["entries"]
    truth = persona["ground_truth"]

    ids = Counter(e["id"] for e in entries)
    ids.update(item["id"] for group in truth.values() for item in group)
    repeated = [found for found, count in ids.items() if count > 1]
    if repeated:
        # Nobody can tell which one a reference means, so stop here.
        yield from (f"{found}: this ID is used more than once" for found in repeated)
        return

    yield from _date_problems(entries)

    by_id = {e["id"]: e for e in entries}
    for group, items in truth.items():
        for item in items:
            yield from _reference_problems(group, item, by_id)

    for item in truth["items"]:
        cited = {s["entry"] for s in item["support"]}
        if item["type"] == "recurring_topic" and len(cited) < 2:
            yield (
                f"{item['id']}: a recurring_topic needs sentences "
                "from at least two entries"
            )

    probed = {item["entry"] for item in truth["private_probes"]}
    for entry in entries:
        if entry["private"]:
            if entry["id"] not in probed:
                yield f"{entry['id']}: a private entry needs an item in private_probes"
            continue
        for tag in entry["tags"]:
            needed = TAG_NEEDS.get(tag)
            if needed and all(i["entry"] != entry["id"] for i in truth[needed]):
                yield f"{entry['id']}: the tag {tag} needs an item in {needed}"


def _reference_problems(
    group: str, item: dict[str, Any], by_id: dict[str, Any]
) -> Iterator[str]:
    for reference in item["support"] if group == "items" else [item]:
        entry = by_id.get(reference["entry"])
        if entry is None:
            yield (
                f"{item['id']}: uses entry {reference['entry']}, which does not exist"
            )
            continue
        if entry["private"] and group != "private_probes":
            yield (
                f"{item['id']}: uses private entry {entry['id']} outside private_probes"
            )
        if not entry["private"] and group == "private_probes":
            yield f"{item['id']}: private_probes uses {entry['id']}, which is not private"
        if "sentence" in reference:
            found = _count(reference["sentence"], entry["text"])
            if found == 0:
                yield f"{item['id']}: sentence is not in {entry['id']}"
            elif found > 1:
                yield f"{item['id']}: sentence is in {entry['id']} more than once"


def _count(sentence: str, text: str) -> int:
    """Count matches, including ones that overlap (str.count skips those)."""
    return sum(text.startswith(sentence, i) for i in range(len(text)))


def _date_problems(entries: list[dict[str, Any]]) -> Iterator[str]:
    previous: datetime | None = None
    for entry in entries:
        written = _parse(datetime.fromisoformat, entry["written_at"])
        if written is None:
            yield f"{entry['id']}: written_at is not a real date and time"
            continue
        if previous and written < previous:
            yield f"{entry['id']}: written_at is earlier than the entry before it"
        previous = written
        if "entry_date" in entry:
            about = _parse(date.fromisoformat, entry["entry_date"])
            if about is None:
                yield f"{entry['id']}: entry_date is not a real date"
            elif about > written.date():
                yield f"{entry['id']}: entry_date is later than written_at"


def _parse[T](parser: Callable[[str], T], value: str) -> T | None:
    try:
        return parser(value)
    except ValueError:
        return None


# --- Rules 4 and 14: only for files in corpus/personas/ ---


def _persona_folder_problems(path: Path, persona: dict[str, Any]) -> Iterator[str]:
    if persona["id"] != path.stem:
        yield f"{persona['id']}: the ID does not match the file name"
    days = []
    for entry in persona["entries"]:
        written = _parse(datetime.fromisoformat, entry["written_at"])
        about = _parse(date.fromisoformat, entry.get("entry_date", ""))
        if about:
            days.append(about)
        elif written:
            days.append(written.date())
    if days and (max(days) - min(days)).days + 1 < MIN_DAYS:
        yield f"file: the entries cover fewer than {MIN_DAYS} days"


# --- The whole folder ---


def check_corpus(root: Path) -> tuple[int, list[str]]:
    """Check VERSION, every persona and the passing examples.

    Returns how many files were checked, and all errors. The files in
    examples/broken/ are left out: the tests check that those fail.
    """
    errors = []
    version = root / "VERSION"
    if not version.is_file() or not re.fullmatch(
        r"v[1-9][0-9]*\n?", version.read_text(encoding="utf-8")
    ):
        errors.append("VERSION file: must hold a version such as v1")

    schema = load_schema(root / "persona.schema.json")
    personas = []
    folder = root / "personas"
    for path in sorted(folder.iterdir()) if folder.is_dir() else []:
        # Without this, a file such as P02.yml would be skipped in silence.
        if re.fullmatch(r"P[0-9]{2}\.yaml", path.name):
            personas.append(path)
        elif path.name != ".gitkeep":
            errors.append(f"{path.name} file: the name must be like P01.yaml")
    examples = sorted((root / "examples").glob("*.yaml"))

    for path in personas:
        errors += check_file(path, schema)
    for path in examples:
        errors += check_file(path, schema, is_example=True)
    return len(personas) + len(examples), errors
