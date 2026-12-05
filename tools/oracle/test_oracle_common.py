#!/usr/bin/env python3
"""Tests of the process handling in oracle_common.py (stdlib unittest). They never run PlantUML: the child is a
Python sleep.

    python3 tools/oracle/test_oracle_common.py
"""
import os
import subprocess
import sys
import time
import unittest
from unittest import mock

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import oracle_common as oc  # noqa: E402


class Processes(unittest.TestCase):
    def test_a_child_that_finishes_returns_its_output(self):
        rc, out, err, timed_out = oc.run_process([sys.executable, "-c", "print('ok')"], 30)
        self.assertEqual((0, "ok", False), (rc, out.strip(), timed_out))

    def test_a_child_that_overruns_is_killed_with_what_it_started(self):
        # the child starts a grandchild that would outlive a kill of the child alone
        script = ("import subprocess, sys, time; "
                  "subprocess.Popen([sys.executable, '-c', 'import time; time.sleep(60)']); "
                  "print('started', flush=True); time.sleep(60)")
        t0 = time.time()
        rc, out, _, timed_out = oc.run_process([sys.executable, "-c", script], 2)
        self.assertTrue(timed_out)
        self.assertIsNone(rc)
        self.assertIn("started", out)
        self.assertLess(time.time() - t0, 30, "communicate() returned: the whole group was killed")

    def test_windows_uses_a_process_group_and_taskkill(self):
        """Decision 1397: os.killpg and signal.SIGKILL do not exist on Windows."""
        with mock.patch.object(oc.os, "name", "nt"), \
                mock.patch.object(oc.subprocess, "CREATE_NEW_PROCESS_GROUP", 0x200, create=True):
            self.assertEqual({"creationflags": 0x200}, oc.group_options())
            p = mock.Mock(pid=4242)
            with mock.patch.object(oc.subprocess, "run") as run, \
                    mock.patch.object(oc.os, "killpg", side_effect=AssertionError("POSIX only"), create=True):
                oc.kill_group(p)
            run.assert_called_once()
            self.assertEqual(["taskkill", "/T", "/F", "/PID", "4242"], run.call_args[0][0])
            p.kill.assert_called_once()
        if os.name != "nt":
            self.assertEqual({"start_new_session": True}, oc.group_options())


if __name__ == "__main__":
    unittest.main()
