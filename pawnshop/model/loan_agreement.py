"""Договір, фінансові стани та серверні правила CRUD; сховище — лише абстракція."""
from datetime import date
from decimal import Decimal
from threading import RLock
from functools import wraps
import re
from .contracts import ICollateralItemStorage
from .collateral_item import CollateralItem,invalid_identifier,java_blank,money,shown_amount
from .operation_result import OperationResult,FailureReason

_UNSET=object()
def _synchronized(method):
    @wraps(method)
    def locked(self,*args,**kwargs):
        with self._lock:return method(self,*args,**kwargs)
    return locked

class _RuleFailure(RuntimeError):
    """Внутрішня предметна відмова, відповідник вкладеного RuleFailure Java."""
    def __init__(self,reason,message):super().__init__(message);self.reason=reason

class LoanAgreement:
    def __init__(self,storage:ICollateralItemStorage,*,id=_UNSET,borrower=None,item=None,principal=None,repayment_amount=None,due_date=None,check_service=None):
        self._lock=RLock();self.collateral_items=();self.status='Draft'
        self.id=None;self.borrower=None;self.item=None;self.check_service=None
        self.principal=None;self.repayment_amount=None;self.due_date=None
        if id is _UNSET:
            if storage is None:raise ValueError('Сховище не задано')
            self.storage=storage;return
        context=f'Договір {"не задано" if id is None else id}; Річ {"не задано" if item is None else item.id}; створення; позика {shown_amount(principal)}; належна сума {shown_amount(repayment_amount)}; строк {"не задано" if due_date is None else due_date}; '
        if invalid_identifier(id):raise ValueError(context+'Некоректний ідентифікатор')
        if any(x is None for x in (borrower,item,check_service,storage)):raise ValueError(context+'Залежності договору не задано')
        if principal is None or repayment_amount is None or item.appraised_value is None:raise ValueError(context+'Суми або оцінку не задано')
        try:principal=money(principal);repayment_amount=money(repayment_amount)
        except ValueError as error:raise ValueError(context+'Частки копійки заборонені') from error
        if principal<=0 or principal>item.appraised_value or repayment_amount<principal:raise ValueError(context+'Некоректні суми договору')
        if due_date is None or due_date<=date(2026,11,15):raise ValueError(context+'Некоректний початковий строк')
        self.id=id;self.borrower=borrower;self.item=item;self.check_service=check_service
        self.principal=principal;self.repayment_amount=repayment_amount;self.due_date=due_date;self.storage=storage

    def save_collateral_item(self):
        if self.item is None:raise RuntimeError('Основну річ фінансового договору не задано')
        self.storage.save_collateral_item(self.item)
    def prepare(self):
        if self.status!='Draft':raise RuntimeError(f'Договір {self.id}: оформлення; стан {self.status}; Оформлення дозволено лише з Draft')
        if self.item is None or self.check_service is None:raise RuntimeError('Фінансовий договір ще не має основної речі та перевірки')
        stolen=self.check_service.is_stolen(self.item);self.status='Rejected' if stolen else 'Ready'
        if stolen:raise RuntimeError(f'Річ викрадена; договір Rejected; Договір {self.id}; Річ {self.item.id}; оформлення; стан {self.status}')
    def activate(self):
        if self.status!='Ready':raise RuntimeError(f'Договір {self.id}: видача; стан {self.status}; позика {self.principal} грн; Видача дозволена лише з Ready')
        self.status='Active'
    def redeem(self,payment):
        context=f'Договір {self.id}: викуп; стан {self.status}; платіж {shown_amount(payment)}; належить {self.repayment_amount} грн; '
        if self.status!='Active':raise RuntimeError(context+'Викуп дозволено лише з Active')
        if payment is None or payment<=0:raise ValueError(context+'Платіж має бути додатним')
        try:payment=money(payment)
        except ValueError as error:raise ValueError(context+'Частки копійки заборонені') from error
        if payment<self.repayment_amount:raise ValueError(context+'Платіж менше належної суми')
        self.status='Redeemed'
    def extend(self,new_due_date):
        context=f'Договір {self.id}: продовження; стан {self.status}; запитано {"не задано" if new_due_date is None else new_due_date}; поточний строк {self.due_date}; '
        if self.status!='Active':raise RuntimeError(context+'Продовження дозволено лише з Active')
        if new_due_date is None or new_due_date<=self.due_date:raise ValueError(context+'Новий строк має бути пізнішим')
        self.due_date=new_due_date

    @_synchronized
    def initialize_for_web(self,id,borrower):
        if id is None or java_blank(id) or borrower is None:raise ValueError('Контекст договору не задано')
        saved=self.storage.find_all_collateral_items()
        self.id=id;self.borrower=borrower;self.status='Draft';self.collateral_items=tuple(saved)
    @_synchronized
    def get_collateral_items(self):return tuple(self.collateral_items)
    @_synchronized
    def list_collateral_items(self):
        try:
            self.collateral_items=tuple(self.storage.find_all_collateral_items())
            return OperationResult.ok('Список заставних речей отримано.',self.collateral_items)
        except Exception:return self._storage_failure()
    @_synchronized
    def add_collateral_item(self,input):
        def validate():
            item=self._validate(input)
            def action():
                if self.storage.exists_by_id(item.id):raise _RuleFailure(FailureReason.VALIDATION,f'Річ з ідентифікатором «{item.id}» уже існує. Вкажіть інший ID.')
                self.storage.insert_collateral_item(item)
            return action
        return self._change(validate,'Заставну річ успішно додано.')
    @_synchronized
    def update_collateral_item(self,path_id,input):
        def validate():
            self._validate_id(path_id);item=self._validate(input)
            if path_id!=item.id:raise _RuleFailure(FailureReason.VALIDATION,'Ідентифікатор речі не можна змінювати: ID у запиті має збігатися з обраним рядком.')
            def action():
                if not self.storage.exists_by_id(path_id) or not self.storage.update_collateral_item(item):raise self._not_found(path_id)
            return action
        return self._change(validate,'Дані заставної речі успішно змінено.')
    @_synchronized
    def delete_collateral_item(self,id):
        def validate():
            self._validate_id(id)
            def action():
                if not self.storage.delete_collateral_item(id):raise self._not_found(id)
            return action
        return self._change(validate,'Заставну річ успішно видалено.')
    def _change(self,validated_action,message):
        try:
            if self.id is None or self.borrower is None or self.status in ('Rejected','Redeemed'):
                raise _RuleFailure(FailureReason.FORBIDDEN,'Зміни заборонені: договір не налаштований, відхилений або завершений.')
            action=validated_action();next_items=[]
            def save():
                action();next_items.extend(self.storage.find_all_collateral_items())
            self.storage.save_collateral_items(save)
            self.collateral_items=tuple(next_items)
            return OperationResult.ok(message,self.collateral_items)
        except _RuleFailure as error:return OperationResult.failed(error.reason,str(error))
        except Exception:return self._storage_failure()
    def _validate(self,input):
        if input is None:raise _RuleFailure(FailureReason.VALIDATION,'Заповніть ID, опис та оцінку заставної речі.')
        self._validate_id(input.id)
        if input.description is None or java_blank(input.description):raise _RuleFailure(FailureReason.VALIDATION,'Опис заставної речі є обов’язковим.')
        value=input.get_submitted_value()
        message='Оцінка має бути додатним числом із максимум двома знаками після крапки.'
        if not isinstance(value,str) or not re.fullmatch(r'[0-9]+(\.[0-9]{1,2})?',value):raise _RuleFailure(FailureReason.VALIDATION,message)
        amount=Decimal(value)
        if amount<=0:raise _RuleFailure(FailureReason.VALIDATION,message)
        valid=CollateralItem(input.id,input.description);valid.set_appraised_value(amount)
        return valid
    def _validate_id(self,id):
        if invalid_identifier(id) or '/' in id or '\\' in id:
            raise _RuleFailure(FailureReason.VALIDATION,'ID є обов’язковим і не може містити пробілів або роздільників шляху.')
    def _not_found(self,id):return _RuleFailure(FailureReason.NOT_FOUND,f'Заставну річ «{id}» не знайдено.')
    def _storage_failure(self):
        return OperationResult.failed(FailureReason.STORAGE_ERROR,'Помилка сховища. Операцію не підтверджено; перевірте стан бази даних.')
