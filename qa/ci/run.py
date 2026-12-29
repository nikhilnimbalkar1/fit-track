"""Runs one QA script on the emulator: python3 qa/ci/run.py t_widget [args]"""
import importlib, os, sys, traceback
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import lib

name = sys.argv[1]
lib.start(name)
ok = True
try:
    importlib.import_module(name).main(*sys.argv[2:])
except Exception:
    ok = False
    traceback.print_exc()
    try:
        lib.shot("stopped-here")
        lib.dump("where it stopped")
    except Exception:
        traceback.print_exc()
lib.crashes("at the end")
lib.summary()
sys.exit(0 if ok else 1)
