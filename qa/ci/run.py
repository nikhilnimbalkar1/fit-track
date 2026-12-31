"""Runs one script on the emulator that is connected: python3 qa/ci/run.py n_widgets [args]"""
import importlib, os, sys, traceback
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import lib

name = sys.argv[1]
lib.start(name)
ok = True
try:
    mod = importlib.import_module(name)
    if hasattr(mod, "main"):
        mod.main(*sys.argv[2:])
    else:
        lib.only = sys.argv[2:]
        mod.parts()
except Exception:
    ok = False
    traceback.print_exc()
    try:
        lib.shot("stopped-here")
        lib.dump("where it stopped")
        lib.stalls()
    except Exception:
        traceback.print_exc()
lib.crashes("at the end")
ok = lib.summary() and ok
sys.exit(0 if ok else 1)
