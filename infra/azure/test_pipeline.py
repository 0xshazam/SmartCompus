"""Offline checks for the pipeline's build and power decisions."""
import importlib.util
from contextlib import redirect_stdout
from io import StringIO
import os
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch
from urllib.error import HTTPError

import vm

spec = importlib.util.spec_from_file_location("registry", Path(__file__).with_name("registry-digests.py"))
registry = importlib.util.module_from_spec(spec)
with patch.dict(os.environ, IMAGE_REPO="docker.io/dgexter/smartcampus"):
    spec.loader.exec_module(registry)


class PipelineTests(unittest.TestCase):
    def test_independent_image_selection(self):
        with tempfile.TemporaryDirectory() as folder, redirect_stdout(StringIO()):
            previous = os.getcwd()
            try:
                os.chdir(folder)
                for changed in ([], ["backend"], ["frontend"], ["backend", "frontend"]):
                    trees = ["f" * 40 if name in changed else tree for name, tree in registry.baseline.items()]
                    def lookup(token, tag):
                        return None if "-tree-" in tag else "sha256:" + "a" * 64
                    with patch.object(registry.subprocess, "check_output", side_effect=trees), \
                            patch.object(registry, "digest", side_effect=lookup):
                        registry.plan("token", True)
                    self.assertEqual(Path("build.txt").read_text().split(), changed)
                    self.assertEqual(Path("promote.txt").read_text().split(), changed)
            finally:
                os.chdir(previous)

    def test_registry_failure_is_not_a_cache_miss(self):
        for code in (401, 429, 503):
            with patch.object(registry, "fetch", side_effect=HTTPError("", code, "", {}, None)):
                with self.assertRaises(HTTPError):
                    registry.digest("token", "tag")

    def test_power_operations(self):
        for action, initial, target, post in [
            ("START", "deallocated", "running", "start"),
            ("PAUSE", "running", "deallocated", "deallocate"),
            ("START", "running", "running", None),
            ("PAUSE", "deallocated", "deallocated", None),
            ("STATUS", "running", "running", None),
        ]:
            calls = []
            def request(url, fields, token):
                if fields is not None:
                    calls.append(url.split("?")[0].split("/")[-1])
                state = target if calls else initial
                return 200, {}, {"statuses": [{"code": "PowerState/" + state}]}
            with patch.object(vm, "request", side_effect=request), patch.object(vm.time, "sleep"), redirect_stdout(StringIO()):
                vm.control(action, "/vm", "token")
            self.assertEqual(calls, [post] if post else [])
