# corpus/

The synthetic test data: made-up patients (personas), their journal entries,
and an answer key for each. Nothing here is real, and nothing real may be added.

The format, the content rules and the steps for adding a persona are in
[`docs/corpus-format.md`](../docs/corpus-format.md).

Owner: Sriranjini.

| Path | What it holds |
| --- | --- |
| `personas/` | One file per persona, for example `P01.yaml` (none yet, task C2) |
| `persona.schema.json` | The JSON Schema every persona file must match |
| `examples/P01.yaml` | A small persona that passes. Copy it to start a new one. |
| `examples/broken/` | Files that must fail. The first line of each gives the exact error. |
| `VERSION` | The corpus version |
| `CHANGELOG.md` | What changed in each version |

## Check the files

From `pipeline/`:

```bash
uv sync
uv run python -m poethepoet validate-corpus
```

It checks `personas/` and `examples/P01.yaml`. The tests check that every file
in `examples/broken/` fails. Error messages never show entry text, only the
file, the ID or line, and the rule.
