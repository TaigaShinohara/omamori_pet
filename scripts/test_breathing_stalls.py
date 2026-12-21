import unittest

from breathing_stalls import MS, PENDING, frame_rows, intervals, stages, summarize


def frame(actual, ready):
    return f"0 {actual * MS} {ready * MS}"


class StallReportTest(unittest.TestCase):
    def test_thresholds_and_unknown_ready_time(self):
        rows = ["16666666", frame(5, 1), frame(55, 40), frame(155, 99),
                frame(256, 145), frame(365, 304), frame(490, 0)]
        result = summarize(list(intervals(rows)))
        self.assertEqual(result["intervals"], 5)
        self.assertEqual(result["over_50ms"], 4)
        self.assertEqual(result["over_100ms"], 3)
        self.assertEqual(result["of_those_ready_over_100ms_before_present"], 1)
        self.assertEqual(result["of_those_missing_ready_time"], 1)

    def test_missing_frames_break_continuity(self):
        for missing in ("0 0 0", f"0 {PENDING} 0"):
            self.assertEqual(list(intervals([frame(1, 1), missing, frame(950, 930)])), [])

    def test_separate_captures_do_not_create_fake_stalls(self):
        first = list(intervals([frame(1, 1), frame(17, 10)]))
        second = list(intervals([frame(1001, 980), frame(1018, 1005)]))
        self.assertEqual(summarize(first + second)["max_ms"], 17)
        with self.assertRaises(ValueError):
            summarize([])


if __name__ == "__main__":
    unittest.main()


class StageTest(unittest.TestCase):
    def setUp(self):
        self.rows = list(frame_rows([
            "---PROFILEDATA---",
            "Flags,HandleInputStart,DrawStart,SyncQueued,SyncStart,SwapBuffers,",
            "1,3000000,4000000,6000000,9000000,13000000,",
            "0,3000000,4000000,6000000,9000000,13000000,",
        ]))

    def test_only_one_swap_in_ready_window(self):
        lines = [frame(10, 2), frame(112, 13)]
        self.assertEqual(list(stages(lines, self.rows)), [(1, 2, 3, 4)])
        self.assertEqual(list(stages(lines, self.rows * 2)), [None])
        self.assertEqual(list(stages(lines, [])), [None])

    def test_unknown_start_and_previous_swap_are_unmatched(self):
        for start in (0, 13):
            lines = [frame(15, start), frame(125, 50)]
            self.assertEqual(list(stages(lines, self.rows)), [None])

    def test_skip_short_gaps_and_long_post_ready_waits(self):
        lines = [frame(10, 1), frame(110, 13), frame(230, 120)]
        self.assertEqual(list(stages(lines, self.rows)), [])
