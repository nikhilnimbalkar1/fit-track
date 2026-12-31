#!/usr/bin/env python3
"""fetch.py RUN [part of a job's name] [folder]: unpacks what the checks on emulators found.

Takes the logs of a run's finished jobs with the gh command, and puts each in its own folder (/tmp/qa/RUN/JOB unless
another folder is named): log.txt, which ends with one line for each check, and its screenshots. Jobs that were fetched
before are left as they are, so it can be run again while others are still going.
"""
import base64
import json
import os
import re
import subprocess
import sys


def gh(path):
    return subprocess.run(["gh", "api", path], capture_output=True)


def unpack(text, folder):
    """The log without times, its pictures saved next to it. How many there were."""
    lines, name, data, count = [], None, [], 0
    for line in text.splitlines():
        line = re.sub(r"^\ufeff?\d{4}-\d\d-\d\dT[\d:.]+Z ", "", line)
        if line.startswith("@@IMG "):
            name, data = os.path.basename(line[6:].strip()), []
        elif line.startswith("@@B "):
            data.append(line[4:].strip())
        elif line.startswith("@@END"):
            if name:
                with open(os.path.join(folder, name), "wb") as f:
                    f.write(base64.b64decode("".join(data)))
                lines.append(f"<image {name}>")
                count += 1
            name = None
        else:
            lines.append(line)
    with open(os.path.join(folder, "log.txt"), "w") as f:
        f.write("\n".join(lines))
    return count, lines


def main(run, only="", top="/tmp/qa"):
    origin = subprocess.run(["git", "remote", "get-url", "origin"], capture_output=True, text=True, check=True).stdout
    repo = "/".join(re.sub(r"\.git$", "", origin.strip()).replace(":", "/").split("/")[-2:])
    jobs, page = [], 1
    while True:
        r = gh(f"repos/{repo}/actions/runs/{run}/jobs?per_page=100&page={page}")
        if r.returncode:
            sys.exit(r.stderr.decode())
        some = json.loads(r.stdout)["jobs"]
        jobs += some
        page += 1
        if len(some) < 100:
            break
    for j in sorted(jobs, key=lambda j: j["id"]):
        name = re.sub(r"[^\w.]+", "-", j["name"]).strip("-")
        if name == "jobs" or only not in name:
            continue
        folder = os.path.join(top, run, name)
        if j["status"] != "completed":
            print(f"{name}: {j['status']}")
        elif os.path.exists(os.path.join(folder, "log.txt")):
            print(f"{name}: {j['conclusion']} (have it)")
        else:
            r = gh(f"repos/{repo}/actions/jobs/{j['id']}/logs")
            if r.returncode:
                print(f"{name}: no log")
                continue
            os.makedirs(folder, exist_ok=True)
            count, lines = unpack(r.stdout.decode("utf-8", "replace"), folder)
            end = [l for l in lines if l.startswith("==== END: ")]
            print(f"{name}: {end[-1][10:-5] if end else j['conclusion']}, {count} pictures -> {folder}")


if __name__ == "__main__":
    main(*sys.argv[1:])
