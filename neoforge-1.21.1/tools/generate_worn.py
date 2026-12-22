#!/usr/bin/env python3
"""NeoForge entry point for the shared worn-material export."""
from __future__ import annotations
import os
import runpy
from pathlib import Path

os.environ["IJ_WORN_ROOT"] = str(Path(__file__).resolve().parents[1])
runpy.run_path(str(Path(__file__).resolve().parents[2] / "tools/generate_worn.py"), run_name="__main__")
