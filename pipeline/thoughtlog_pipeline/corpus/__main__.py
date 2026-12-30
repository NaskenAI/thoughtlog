"""The validate-corpus command."""

import sys
from pathlib import Path

from thoughtlog_pipeline.corpus.checker import check_corpus

CORPUS = Path(__file__).resolve().parents[3] / "corpus"


def main(root: Path = CORPUS) -> int:
    checked, errors = check_corpus(root)
    for error in errors:
        print(error)
    print(f"validate-corpus: {checked} file(s) checked, {len(errors)} error(s)")
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main())
