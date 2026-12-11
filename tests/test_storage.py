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

@pytest.mark.parametrize('failure_stage',['write','read'])
def test_failed_rollback_closes_and_discards_uncommitted_changes(tmp_path,failure_stage):
    """Помилка після INSERT та невдалий rollback: close має скасувати непідтверджене."""
    path=tmp_path/'rollback-failure.db'
    connection=sqlite3.connect(path,isolation_level=None)
    calls={'insert':0,'commit':0,'rollback':0,'close':0}
    armed=False

    class FaultConnection:
        def __getattr__(self,name):return getattr(connection,name)
        def execute(self,statement,*args):
            result=connection.execute(statement,*args)
            if armed and statement.startswith('INSERT INTO'):
                calls['insert']+=1
                if failure_stage=='write':raise sqlite3.OperationalError('Збій запису після INSERT')
            if armed and failure_stage=='read' and statement.startswith('SELECT id,') and connection.in_transaction:
                raise sqlite3.OperationalError('Збій читання після INSERT')
            return result
        def commit(self):calls['commit']+=1;connection.commit()
        def rollback(self):
            calls['rollback']+=1
            raise sqlite3.OperationalError('Rollback не виконався')
        def close(self):calls['close']+=1;connection.close()

    storage=SqliteCollateralItemStorage(FaultConnection());storage.initialize()
    storage.save_collateral_items(lambda:storage.insert_collateral_item(valid('KEEP')))
    model=LoanAgreement(storage);model.initialize_for_web('WEB-1',Borrower('B','Позичальник'))
    before=model.get_collateral_items()
    calls.update(dict.fromkeys(calls,0));armed=True
    result=model.add_collateral_item(CollateralItem.submitted('UNCOMMITTED','Річ','100'))
    assert result.reason==FailureReason.STORAGE_ERROR and not result.success
    assert model.get_collateral_items()==before
    assert storage.unusable and not storage.saving
    assert calls=={'insert':1,'commit':0,'rollback':1,'close':1}
    with pytest.raises(sqlite3.ProgrammingError):connection.execute('SELECT 1')
    with pytest.raises(RuntimeError):storage.find_all_collateral_items()
    assert model.add_collateral_item(CollateralItem.submitted('RETRY','Річ','1')).reason==FailureReason.STORAGE_ERROR
    assert calls=={'insert':1,'commit':0,'rollback':1,'close':1}
    with sqlite3.connect(path) as reopened:
        assert reopened.execute('SELECT id,appraised_value FROM collateral_items ORDER BY id').fetchall()==[('KEEP','10.50')]

def test_commit_raises_after_actual_confirmation_keeps_database_but_not_snapshot(tmp_path):
    """Commit уже записав дані, але його помилка не дозволяє повідомити успіх або повторити."""
    path=tmp_path/'confirmed-commit-failure.db'
    connection=sqlite3.connect(path,isolation_level=None)
    calls={'insert':0,'commit':0,'rollback':0,'close':0}
    armed=False

    class FaultConnection:
        def __getattr__(self,name):return getattr(connection,name)
        def execute(self,statement,*args):
            if armed and statement.startswith('INSERT INTO'):calls['insert']+=1
            return connection.execute(statement,*args)
        def commit(self):
            calls['commit']+=1;connection.commit()
            if armed:raise sqlite3.OperationalError('Збій після фактичного commit')
        def rollback(self):calls['rollback']+=1;connection.rollback()
        def close(self):calls['close']+=1;connection.close()

    storage=SqliteCollateralItemStorage(FaultConnection());storage.initialize()
    storage.save_collateral_items(lambda:storage.insert_collateral_item(valid('KEEP')))
    model=LoanAgreement(storage);model.initialize_for_web('WEB-1',Borrower('B','Позичальник'))
    before=model.get_collateral_items()
    calls.update(dict.fromkeys(calls,0));armed=True
    result=model.add_collateral_item(CollateralItem.submitted('CONFIRMED','Річ','100'))
    assert result.reason==FailureReason.STORAGE_ERROR and not result.success
    assert model.get_collateral_items()==before
    assert storage.unusable and not storage.saving
    assert calls=={'insert':1,'commit':1,'rollback':1,'close':1}
    with pytest.raises(sqlite3.ProgrammingError):connection.execute('SELECT 1')
    with pytest.raises(RuntimeError):storage.find_all_collateral_items()
    assert model.add_collateral_item(CollateralItem.submitted('RETRY','Річ','1')).reason==FailureReason.STORAGE_ERROR
    assert calls=={'insert':1,'commit':1,'rollback':1,'close':1}
    with sqlite3.connect(path) as reopened:
        assert reopened.execute('SELECT id,appraised_value FROM collateral_items ORDER BY id').fetchall()==[('CONFIRMED','100.00'),('KEEP','10.50')]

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
