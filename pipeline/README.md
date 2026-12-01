# pipeline/

The ThoughtLog AI pipeline and evaluation. In task set 1 it runs fully
offline: no real model is called. A fake provider stands in for the AI,
so the pipeline can be tested before Azure OpenAI is connected in M2.

Owner: Sriranjini.

## Decisions

- **uv** manages dependencies, the same as `backend/`. `uv.lock` is committed.
- **Poe the Poet** is the one task runner. Its tasks are in `pyproject.toml`,
  so the commands below are the same ones CI runs.
- **mypy** (strict) checks types; **ruff** lints.
- **No network in tests.** pytest-socket blocks all network access in every
  test (`--disable-socket` in `pyproject.toml`).
- **The segmenter is its own package** in `segmenter/`, with no third-party
  dependencies, so the backend can install it without the rest of the pipeline.

## Install

You need Python 3.12 and [uv](https://docs.astral.sh/uv/).

```bash
cd pipeline
uv sync
```

## Commands

Run each one from `pipeline/`.

| Command | What it does |
| --- | --- |
| `uv run python -m poethepoet lint` | Lints with ruff |
| `uv run python -m poethepoet typecheck` | Checks types with mypy |
| `uv run python -m poethepoet test` | Runs the tests (network blocked) |
| `uv run python -m poethepoet validate-corpus` | Checks the fake-patient files (not built yet, task B1) |
| `uv run python -m poethepoet eval` | Runs the evaluation scorecard (not built yet, task D5) |

## Layout

| Path | What it holds |
| --- | --- |
| `segmenter/` | The span segmenter package, `thoughtlog_segmenter` (placeholder until task C1) |
| `thoughtlog_pipeline/corpus/` | Reading and checking the synthetic corpus |
| `thoughtlog_pipeline/schema/` | Models for the AI output (spec Appendix A) |
| `thoughtlog_pipeline/providers/` | The fake provider now; the Azure OpenAI provider in M2 |
| `thoughtlog_pipeline/stages/` | The pipeline stages, in order (spec section 10) |
| `thoughtlog_pipeline/eval/` | The evaluation harness and its reports |
| `prompts/` | Versioned prompt files (task D6) |
| `tests/` | Tests |

The synthetic test data itself lives in the top-level `corpus/` folder.
