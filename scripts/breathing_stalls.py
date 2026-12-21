"""Summarize separate Android 11 SurfaceFlinger --latency captures (one layer per file)."""

import argparse
import statistics
from pathlib import Path

MS = 1_000_000
PENDING = (1 << 63) - 1


def windows(lines):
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
        if previous is not None and actual > previous[0]:
            wait = actual - ready if 0 < ready <= actual else None
            yield actual - previous[0], wait, previous[1], ready
        previous = actual, ready if 0 < ready <= actual else None


def intervals(lines):
    """Yield (actual interval, time ready before presentation) in nanoseconds."""
    for gap, wait, _, _ in windows(lines):
        yield gap, wait


def frame_rows(lines):
    header = None
    for line in lines:
        fields = line.strip().rstrip(",").split(",")
        if fields[0] == "---PROFILEDATA---":
            header = None
        elif fields[0] == "Flags":
            header = fields
        elif header and fields[0] == "0" and len(fields) == len(header):
            yield dict(zip(header, map(int, fields)))


def stages(lines, rows):
    """Temporal candidates only. Android 11 provides no shared frame ID here."""
    for gap, wait, start, end in windows(lines):
        if gap <= 100 * MS or wait is None or wait > 100 * MS:
            continue
        matches = [r for r in rows if start and start < r["SwapBuffers"] <= end]
        if len(matches) != 1:
            yield None
            continue
        r = matches[0]
        points = [r[k] for k in ("HandleInputStart", "DrawStart", "SyncQueued",
                                  "SyncStart", "SwapBuffers")]
        if points[0] <= 0 or points != sorted(points):
            yield None
            continue
        yield tuple(round((b - a) / MS, 2) for a, b in zip(points, points[1:]))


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
    parser.add_argument("--stages", action="store_true",
                        help="compare each capture with its sibling gfxinfo .stats file")
    args = parser.parse_args()
    if args.stages:
        print("candidate ms: input_to_draw draw_to_sync_queue sync_wait sync_to_swap")
    samples = []
    for path in args.captures:
        lines = path.read_text().splitlines()
        window = list(intervals(lines))
        if args.stages:
            with path.with_suffix(".stats").open() as stats:
                rows = list(frame_rows(stats))
            for result in stages(lines, rows):
                print(path.name, result if result is not None else "unmatched")
        if not window:
            parser.error(f"{path}: no consecutive presentation timestamps")
        samples.extend(window)
    for key, value in summarize(samples).items():
        print(key, value)
