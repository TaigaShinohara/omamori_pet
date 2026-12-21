"""Summarize separate Android 11 SurfaceFlinger --latency captures (one layer per file)."""

import argparse
import statistics
from pathlib import Path

MS = 1_000_000
PENDING = (1 << 63) - 1


def intervals(lines):
    """Yield (actual interval, time ready before presentation) in nanoseconds."""
    previous = None
    for line in lines:
        fields = line.split()
        if len(fields) != 3:  # refresh period or a blank line
            continue
        _, actual, ready = map(int, fields)
        if not 0 < actual < PENDING:
            # Never infer a stall across a missing or still-pending frame.
            previous = None
            continue
        if previous is not None and actual > previous:
            wait = actual - ready if 0 < ready <= actual else None
            yield actual - previous, wait
        previous = actual


def summarize(samples):
    gaps = [gap for gap, _ in samples]
    if not gaps:
        raise ValueError("No consecutive presentation timestamps")
    stalls = [wait for gap, wait in samples if gap > 100 * MS]
    return {
        "intervals": len(gaps),
        "median_ms": round(statistics.median(gaps) / MS, 2),
        "max_ms": round(max(gaps) / MS, 2),
        "over_50ms": sum(gap > 50 * MS for gap in gaps),
        "over_100ms": len(stalls),
        "of_those_ready_over_100ms_before_present": sum(
            wait is not None and wait > 100 * MS for wait in stalls
        ),
        "of_those_missing_ready_time": stalls.count(None),
    }


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("captures", type=Path, nargs="+")
    args = parser.parse_args()
    samples = []
    for path in args.captures:
        with path.open() as lines:
            window = list(intervals(lines))
        if not window:
            parser.error(f"{path}: no consecutive presentation timestamps")
        samples.extend(window)
    for key, value in summarize(samples).items():
        print(key, value)
