"""Схема SQLite, атомарність, збої й конкурентний доступ."""
import sqlite3
from concurrent.futures import ThreadPoolExecutor
from decimal import Decimal
import pytest
from pawnshop.infrastructure.sqlite_collateral_item_storage import SqliteCollateralItemStorage
from pawnshop.model.collateral_item import CollateralItem
from pawnshop.model.loan_agreement import LoanAgreement
from pawnshop.model.participants import Borrower
from pawnshop.model.operation_result import FailureReason

@pytest.fixture
def real(tmp_path):
    c=sqlite3.connect(tmp_path/'storage.db',isolation_level=None,check_same_thread=False)
    s=SqliteCollateralItemStorage(c);s.initialize()
    yield s
    c.close()

def valid(id='A'):
    item=CollateralItem(id,'Річ');item.set_appraised_value(Decimal('10.50'));return item

def test_transaction_read_and_rollback(real):
    def fail():
        real.insert_collateral_item(valid());assert len(real.find_all_collateral_items())==1
        raise RuntimeError('Контроль rollback')
    with pytest.raises(RuntimeError):real.save_collateral_items(fail)
    assert real.find_all_collateral_items()==()
    real.save_collateral_items(lambda:real.insert_collateral_item(valid()))
    assert len(real.find_all_collateral_items())==1

def test_snapshot_failure_rolls_back(real,monkeypatch):
    model=LoanAgreement(real);model.initialize_for_web('WEB-1',Borrower('B','Позичальник'))
    def fail():raise RuntimeError('Контроль читання')
    monkeypatch.setattr(real,'find_all_collateral_items',fail)
    assert model.add_collateral_item(CollateralItem.submitted('X','Річ','100')).reason==FailureReason.STORAGE_ERROR
    assert not real.exists_by_id('X') and model.get_collateral_items()==()

def test_uncertain_commit_closes_connection(tmp_path):
    connection=sqlite3.connect(tmp_path/'fault.db',isolation_level=None)
    class FaultConnection:
        def __getattr__(self,name):return getattr(connection,name)
        def commit(self):raise sqlite3.OperationalError('Контроль commit')
    storage=SqliteCollateralItemStorage(FaultConnection());storage.initialize()
    model=LoanAgreement(storage);model.initialize_for_web('WEB-1',Borrower('B','Позичальник'))
    assert model.add_collateral_item(CollateralItem.submitted('X','Річ','10')).reason==FailureReason.STORAGE_ERROR
    with pytest.raises(sqlite3.ProgrammingError):connection.execute('SELECT 1')
    assert model.get_collateral_items()==()

def test_concurrent_duplicate(model):
    with ThreadPoolExecutor(max_workers=2) as executor:
        results=list(executor.map(lambda _:model.add_collateral_item(CollateralItem.submitted('RACE','Річ','10')),range(2)))
    assert sum(r.success for r in results)==1
    assert len(model.list_collateral_items().items)==1

@pytest.mark.parametrize('schema',[
    'CREATE TABLE collateral_items(id TEXT PRIMARY KEY,description TEXT,appraised_value TEXT)',
    'CREATE TABLE collateral_items(id TEXT NOT NULL PRIMARY KEY COLLATE NOCASE,description TEXT NOT NULL,appraised_value TEXT NOT NULL)',
    'CREATE TABLE collateral_items(id INTEGER NOT NULL PRIMARY KEY,description TEXT NOT NULL,appraised_value TEXT NOT NULL)',
    'CREATE VIEW collateral_items AS SELECT 1 id',
])
def test_incompatible_schema_unchanged(tmp_path,schema):
    path=tmp_path/'bad.db'
    with sqlite3.connect(path,isolation_level=None) as c:c.execute(schema)
    before=path.read_bytes()
    with sqlite3.connect(path,isolation_level=None) as c:
        with pytest.raises(RuntimeError):SqliteCollateralItemStorage(c).initialize()
    assert path.read_bytes()==before

def test_corrupt_database_not_repaired(tmp_path):
    path=tmp_path/'corrupt.db';path.write_bytes(b'not a sqlite database')
    with sqlite3.connect(path,isolation_level=None) as c:
        with pytest.raises(RuntimeError):SqliteCollateralItemStorage(c).initialize()
    assert path.read_bytes()==b'not a sqlite database'

def test_write_requires_transaction_and_nested_refused(real):
    with pytest.raises(RuntimeError):real.insert_collateral_item(valid())
    with pytest.raises(RuntimeError):real.save_collateral_items(lambda:real.save_collateral_items(lambda:None))
    assert real.find_all_collateral_items()==()
