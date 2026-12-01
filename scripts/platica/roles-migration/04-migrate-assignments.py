#!/usr/bin/env python3
"""
04-migrate-assignments.py: replace built-in role assignments with the PLATICA roles, using Dataverse's API.

    admin -> Admin_PLATICA ("Admin PLATICA")   (on collections)

'contributor' is NOT migrated (option D, see doc/platica/roles.md): it stays as the role dataset creators get on their
own dataset, while "Investigador PLATICA" keeps only AddDataset.

For each assignment listed in the backup CSV (01-backup.sql), it assigns the new role to the same user on the same
object and then revokes the old assignment. Going through the API keeps the action log and reindexes permissions
in Solr. It is idempotent: an assignment whose new role already exists is not assigned twice, and an old assignment
that no longer exists is skipped.

Dry run by default (nothing is written). Usage:

    export SERVER_URL=https://platica-repo-pre.rediris.es
    export API_TOKEN=xxxxxxxx-...            # API token of a superuser (never commit it)
    ./04-migrate-assignments.py assignments-backup.csv --only admin               # dry run, offline
    ./04-migrate-assignments.py assignments-backup.csv --only admin --check       # dry run, compares with the API
    ./04-migrate-assignments.py assignments-backup.csv --only admin --execute     # writes
    ./04-migrate-assignments.py assignments-backup.csv --only admin --rollback --execute   # undo a run

Writes a report CSV (report-<only>-<timestamp>.csv) with one row per assignment and its outcome.
"""
import argparse
import csv
import json
import os
import sys
import time
import urllib.error
import urllib.request

MAPPING = {"admin": "Admin_PLATICA"}
ENDPOINT = {"Dataset": "datasets", "Dataverse": "dataverses"}


def api(method, path, body=None):
    """Calls the Dataverse API; returns (http status, parsed JSON or None)."""
    url = os.environ["SERVER_URL"].rstrip("/") + "/api/" + path
    data = json.dumps(body).encode() if body is not None else None
    req = urllib.request.Request(url, data=data, method=method)
    req.add_header("X-Dataverse-key", os.environ["API_TOKEN"])
    if data is not None:
        req.add_header("Content-Type", "application/json")
    try:
        with urllib.request.urlopen(req, timeout=60) as resp:
            return resp.status, json.loads(resp.read() or b"null")
    except urllib.error.HTTPError as e:
        try:
            return e.code, json.loads(e.read() or b"null")
        except ValueError:
            return e.code, None


def current_assignments(kind, object_id):
    status, payload = api("GET", f"{kind}/{object_id}/assignments")
    if status != 200:
        raise RuntimeError(f"GET {kind}/{object_id}/assignments -> {status}: {payload}")
    return payload["data"]


def rollback(row, new_alias, execute, check):
    """Undoes migrate(): gives back the original role and revokes the PLATICA one."""
    kind = ENDPOINT.get(row["definitionpoint_type"])
    if kind is None:
        return "skipped: unsupported definition point type " + row["definitionpoint_type"]
    object_id, assignee, old_alias = row["definitionpoint_id"], row["assignee"], row["role_alias"]
    if not (execute or check):
        return f"planned: {kind}/{object_id} {assignee}: {new_alias} -> {old_alias}"

    existing = current_assignments(kind, object_id)
    old_exists = any(a["assignee"] == assignee and a["_roleAlias"] == old_alias for a in existing)
    new_ids = [a["id"] for a in existing if a["assignee"] == assignee and a["_roleAlias"] == new_alias]
    if not execute:
        return f"checked: {old_alias} {'present' if old_exists else 'absent'}, {new_alias} {'present' if new_ids else 'absent'}"

    if not old_exists:
        status, payload = api("POST", f"{kind}/{object_id}/assignments", {"assignee": assignee, "role": old_alias})
        if status != 200:
            return f"ERROR assigning {old_alias}: {status} {payload}"
    for new_id in new_ids:
        status, payload = api("DELETE", f"{kind}/{object_id}/assignments/{new_id}")
        if status != 200:
            return f"ERROR revoking {new_alias} ({old_alias} kept): {status} {payload}"
    return "rolled back" if new_ids else "already rolled back"


def migrate(row, new_alias, execute, check):
    kind = ENDPOINT.get(row["definitionpoint_type"])
    if kind is None:
        return "skipped: unsupported definition point type " + row["definitionpoint_type"]
    if row.get("privateurltoken"):
        return "skipped: preview URL assignment"
    object_id, assignee, old_id = row["definitionpoint_id"], row["assignee"], int(row["assignment_id"])
    if not (execute or check):
        return f"planned: {kind}/{object_id} {assignee}: {row['role_alias']} -> {new_alias}"

    existing = current_assignments(kind, object_id)
    old_exists = any(a["id"] == old_id for a in existing)
    new_exists = any(a["assignee"] == assignee and a["_roleAlias"] == new_alias for a in existing)
    if not execute:
        return f"checked: old {'present' if old_exists else 'absent'}, new {'present' if new_exists else 'absent'}"

    if not new_exists:
        status, payload = api("POST", f"{kind}/{object_id}/assignments", {"assignee": assignee, "role": new_alias})
        if status != 200:
            return f"ERROR assigning {new_alias}: {status} {payload}"
    if old_exists:
        status, payload = api("DELETE", f"{kind}/{object_id}/assignments/{old_id}")
        if status != 200:
            return f"ERROR revoking {row['role_alias']} (new role kept): {status} {payload}"
    return "migrated" if old_exists else "already migrated"


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("backup_csv", help="assignments-backup.csv produced by 01-backup.sql")
    parser.add_argument("--only", choices=sorted(MAPPING), required=True, help="role to migrate in this run")
    parser.add_argument("--check", action="store_true", help="dry run that also reads the current state from the API")
    parser.add_argument("--execute", action="store_true", help="really assign and revoke")
    parser.add_argument("--rollback", action="store_true", help="undo: restore the original role, revoke the PLATICA one")
    args = parser.parse_args()

    if (args.check or args.execute) and not (os.environ.get("SERVER_URL") and os.environ.get("API_TOKEN")):
        sys.exit("SERVER_URL and API_TOKEN must be set for --check / --execute")

    with open(args.backup_csv, newline="", encoding="utf-8") as f:
        rows = [r for r in csv.DictReader(f) if r["role_alias"] == args.only]

    new_alias = MAPPING[args.only]
    mode = "EXECUTE" if args.execute else ("CHECK (dry run)" if args.check else "DRY RUN (offline)")
    action = rollback if args.rollback else migrate
    direction = f"'{new_alias}' -> '{args.only}' (ROLLBACK)" if args.rollback else f"'{args.only}' -> '{new_alias}'"
    print(f"{mode}: {len(rows)} assignments, {direction}")

    report = f"report-{args.only}{'-rollback' if args.rollback else ''}-{time.strftime('%Y%m%d-%H%M%S')}.csv"
    errors = 0
    with open(report, "w", newline="", encoding="utf-8") as out:
        writer = csv.DictWriter(out, fieldnames=list(rows[0].keys()) + ["result"] if rows else ["result"])
        writer.writeheader()
        for row in rows:
            try:
                result = action(row, new_alias, args.execute, args.check)
            except Exception as e:  # keep going; every row is reported
                result = f"ERROR: {e}"
            errors += result.startswith("ERROR")
            print(f"  [{row['assignment_id']}] {result}")
            writer.writerow({**row, "result": result})
    print(f"Report: {report}  ({errors} errors)")
    sys.exit(1 if errors else 0)


if __name__ == "__main__":
    main()
