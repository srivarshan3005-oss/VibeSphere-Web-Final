#!/usr/bin/env python3
"""Static cross-check: every @Entity field maps to an existing column (and nullable=false fields to NOT NULL columns)
in the migrated PostgreSQL schema. Approximates (does NOT replace) Hibernate ddl-auto=validate / SchemaValidationTest.
Usage: PGHOST=.. PGUSER=.. PGPASSWORD=.. PGDATABASE=.. python3 scripts/check_entities_vs_schema.py [package-subdir ...]
"""
import os, re, subprocess, sys, pathlib

root = pathlib.Path(__file__).resolve().parent.parent / "backend/src/main/java"
only = sys.argv[1:]

def snake(n): return re.sub(r'(?<=[a-z0-9])([A-Z])', r'_\1', n).lower()

def schema():
    q = "select table_name||'.'||column_name||'|'||is_nullable from information_schema.columns where table_schema='public'"
    out = subprocess.run(["psql", "-Atc", q], capture_output=True, text=True, check=True).stdout.split("\n")
    return {l.split("|")[0]: l.split("|")[1] for l in out if l}

cols = schema()
problems, checked = [], 0
for f in sorted(root.rglob("*.java")):
    if only and not any(o in str(f) for o in only): continue
    src = f.read_text()
    if not re.search(r"@Entity\b(?!Graph)", src): continue
    m = re.search(r'@Table\(name\s*=\s*"([^"]+)"', src)
    if not m: problems.append(f"{f.name}: @Entity without @Table name"); continue
    table = m.group(1)
    # field declarations: optional annotations then type then name [= ...];
    for fm in re.finditer(r'((?:@\w+(?:\([^)]*\))?\s*)+)(?:(?:private|protected|public)\s+)?([\w<>.]+)\s+(\w+)\s*(?:=[^;]*)?;', src):
        ann, typ, name = fm.groups()
        if "@Transient" in ann or "static" in src[max(0, fm.start()-20):fm.start()+len(ann)+20].split("\n")[0]: continue
        if not re.search(r'@(Id|Column|Version|Enumerated|Lob|Embedded)\b', ann): continue
        colm = re.search(r'@Column\(([^)]*)\)', ann)
        cm = re.search(r'name\s*=\s*"([^"]+)"', colm.group(1)) if colm else None
        col = cm.group(1) if cm else snake(name)
        checked += 1
        key = f"{table}.{col}"
        if key not in cols: problems.append(f"{f.name}: field '{name}' -> {key} does not exist"); continue
        nn = re.search(r'nullable\s*=\s*false', ann) or "@Id" in ann
        if nn and cols[key] == "YES": problems.append(f"{f.name}: {key} is nullable in the database but nullable=false in the entity")
print(f"checked {checked} mapped fields")
if problems:
    print("PROBLEMS:"); [print(" -", p) for p in problems]; sys.exit(1)
print("OK: all mapped fields exist in the schema")
