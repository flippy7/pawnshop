"""Єдиний власник SQL, перевірки сумісності та меж транзакції."""
import sqlite3
from decimal import Decimal
from pawnshop.model.contracts import ICollateralItemStorage
from pawnshop.model.collateral_item import CollateralItem

class SqliteCollateralItemStorage(ICollateralItemStorage):
    def __init__(self,connection):
        if connection is None:raise ValueError('З’єднання не задано')
        self.connection=connection;self.initialized=False;self.saving=False;self.unusable=False
    def _idle(self):
        if self.saving or self.unusable:raise RuntimeError('Операція сховища недоступна під час кроку або після непідтвердженого результату')
    def _ready(self):
        if not self.initialized or self.unusable:raise RuntimeError('Сховище не ініціалізоване або закрите після збою')
    def initialize(self):
        self._idle();self.initialized=False
        try:
            if self.connection.in_transaction:raise sqlite3.DatabaseError('Ініціалізація потребує auto-commit')
            if self.connection.execute('PRAGMA integrity_check').fetchall()!=[('ok',)]:raise sqlite3.DatabaseError('Порушено фізичну цілісність SQLite')
            row=self.connection.execute("SELECT type FROM sqlite_schema WHERE name='collateral_items' COLLATE NOCASE").fetchone()
            if row:
                if row[0]!='table':raise sqlite3.DatabaseError('collateral_items не є таблицею')
                self._validate_schema()
            else:self.connection.execute('CREATE TABLE collateral_items(id TEXT NOT NULL PRIMARY KEY COLLATE BINARY, description TEXT NOT NULL, appraised_value TEXT NOT NULL)')
            self.initialized=True
        except sqlite3.Error as error:raise RuntimeError('Ініціалізація SQLite: пошкоджене або несумісне сховище; автоматичний ремонт не виконується') from error
    def _validate_schema(self):
        names=set()
        for row in self.connection.execute("PRAGMA table_xinfo('collateral_items')"):
            _,name,type_,notnull,_,pk,hidden=row;names.add(name)
            if name not in ('id','description','appraised_value') or type_.upper()!='TEXT' or notnull!=1 or hidden!=0 or pk!=(1 if name=='id' else 0):raise sqlite3.DatabaseError('Несумісні колонки collateral_items')
        if len(names)!=3:raise sqlite3.DatabaseError('Неповна схема collateral_items')
        indexes=[r[1] for r in self.connection.execute("PRAGMA index_list('collateral_items')") if r[3]=='pk']
        if not indexes:raise sqlite3.DatabaseError('Відсутній PRIMARY KEY')
        name=indexes[-1].replace("'","''")
        keys=[r for r in self.connection.execute("PRAGMA index_xinfo('"+name+"')") if r[5]==1]
        if len(keys)!=1 or keys[0][2]!='id' or keys[0][4].upper()!='BINARY':raise sqlite3.DatabaseError('PRIMARY KEY потребує точного BINARY id')
    def save_collateral_items(self,save_actions):
        self._ready();self._idle()
        if save_actions is None:raise ValueError('Дії збереження не задано')
        started=committing=confirmed=False;self.saving=True
        try:
            if self.connection.in_transaction:raise RuntimeError("З'єднання вже має сторонню транзакцію")
            self.connection.execute('BEGIN');started=True
            save_actions();committing=True;self.connection.commit();confirmed=True
        except BaseException as primary:
            uncertain=committing
            if started and not confirmed:
                try:self.connection.rollback()
                except sqlite3.Error as rollback:primary.add_note(str(rollback));uncertain=True
            if uncertain:
                self.unusable=True
                try:self.connection.close()
                except sqlite3.Error as close:primary.add_note(str(close))
                stage='commit' if committing else 'збереження/rollback'
                raise RuntimeError(f'Етап {stage}: непідтверджений результат збереження/скасування; потрібна окрема перевірка БД перед ручним повтором') from primary
            raise
        finally:self.saving=False
    def _writing(self):
        self._ready()
        if not self.saving:raise RuntimeError('Запис дозволений лише у транзакційному кроці')
    def save_collateral_item(self,item):
        self._writing()
        if item is None:raise ValueError('Річ не задано')
        valid=CollateralItem(item.id,item.description);valid.set_appraised_value(item.appraised_value)
        try:self.connection.execute('INSERT INTO collateral_items(id,description,appraised_value) VALUES(?,?,?) ON CONFLICT(id) DO UPDATE SET description=excluded.description,appraised_value=excluded.appraised_value',(valid.id,valid.description,format(valid.appraised_value,'f')))
        except sqlite3.Error as error:raise RuntimeError(f'Запис заставної речі {item.id} не вдався') from error
    def find_all_collateral_items(self):
        self._ready();items=[]
        try:
            for key,description,value in self.connection.execute('SELECT id,description,appraised_value FROM collateral_items ORDER BY id COLLATE BINARY'):
                item=CollateralItem(key,description);item.set_appraised_value(Decimal(value));items.append(item)
            return tuple(items)
        except (sqlite3.Error,ValueError,TypeError,ArithmeticError) as error:raise RuntimeError('Повне читання заставних речей SQLite не вдалося; підтверджені дані не скасовано') from error
    def exists_by_id(self,key):
        self._ready()
        try:return self.connection.execute('SELECT 1 FROM collateral_items WHERE id=?',(key,)).fetchone() is not None
        except sqlite3.Error as error:raise RuntimeError('Перевірка наявності застави не вдалася') from error
    def insert_collateral_item(self,item):
        self._writing()
        try:self.connection.execute('INSERT INTO collateral_items(id,description,appraised_value) VALUES(?,?,?)',(item.id,item.description,format(item.appraised_value,'f') if item.appraised_value is not None else None))
        except sqlite3.Error as error:raise RuntimeError('Додавання заставної речі не вдалося') from error
    def update_collateral_item(self,item):
        self._writing()
        try:return self.connection.execute('UPDATE collateral_items SET description=?,appraised_value=? WHERE id=?',(item.description,format(item.appraised_value,'f'),item.id)).rowcount==1
        except sqlite3.Error as error:raise RuntimeError('Виправлення заставної речі не вдалося') from error
    def delete_collateral_item(self,key):
        self._writing()
        try:return self.connection.execute('DELETE FROM collateral_items WHERE id=?',(key,)).rowcount==1
        except sqlite3.Error as error:raise RuntimeError('Видалення заставної речі не вдалося') from error
