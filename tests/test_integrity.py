"""Побайтовий захист еталона, незмінна статика й межі архітектури."""
from pathlib import Path
import hashlib,json,ast

ROOT=Path(__file__).resolve().parents[1]
def test_legacy_hashes():
    manifest=json.loads((ROOT/'specs/005-pawnshop-python/legacy-hashes.json').read_text(encoding='utf-8'))
    for path,digest in manifest.items():assert hashlib.sha256((ROOT/'legacy-java'/path).read_bytes()).hexdigest()==digest,path

def test_frontend_unchanged():
    for name in ['index.html','script.js','style.css']:
        assert (ROOT/'pawnshop/public'/name).read_bytes()==(ROOT/'legacy-java/src/main/resources/public'/name).read_bytes()

def test_framework_and_json_only_in_adapter():
    for path in (ROOT/'pawnshop').rglob('*.py'):
        tree=ast.parse(path.read_text(encoding='utf-8'))
        for node in ast.walk(tree):
            imported=[]
            if isinstance(node,ast.Import):imported=[n.name.split('.')[0] for n in node.names]
            if isinstance(node,ast.ImportFrom):imported=[(node.module or '').split('.')[0]]
            if {'flask','werkzeug','json'} & set(imported):assert path.name=='flask_web_server.py'
        if path.parent.name=='model':
            assert not any(s in path.read_text(encoding='utf-8') for s in ['from flask','import sqlite3','from pawnshop.infrastructure','from pawnshop.view','from pawnshop.controller'])

def test_sql_only_in_storage():
    import re
    for path in (ROOT/'pawnshop').rglob('*.py'):
        for node in ast.walk(ast.parse(path.read_text(encoding='utf-8'))):
            if isinstance(node,ast.Constant) and isinstance(node.value,str) and re.match(r'^(SELECT |INSERT |UPDATE |DELETE |CREATE TABLE|PRAGMA |BEGIN$)',node.value):
                assert path.name=='sqlite_collateral_item_storage.py'

def test_all_classes_have_crc_and_diagram():
    crc=(ROOT/'docs/crc.md').read_text(encoding='utf-8')
    uml=(ROOT/'docs/class.mmd').read_text(encoding='utf-8')
    for path in (ROOT/'pawnshop').rglob('*.py'):
        for node in ast.parse(path.read_text(encoding='utf-8')).body:
            if isinstance(node,ast.ClassDef) and not node.name.startswith('_'):
                assert node.name in crc and 'class '+node.name in uml
