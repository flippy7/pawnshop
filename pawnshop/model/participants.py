"""Учасники та локальні фінансові імітації з Java-версії004."""
from abc import ABC, abstractmethod
from decimal import Decimal
from .contracts import ICollateralAppraisal, IStolenItemCheck
from .collateral_item import invalid_identifier, java_blank, java_text, money

class PawnshopParticipant(ABC):
    def __init__(self,id,name):
        if invalid_identifier(id):raise ValueError(f'Створення учасника; id {java_text(id)}; Некоректний ідентифікатор')
        if name is None or java_blank(name):raise ValueError(f'Учасник {id}: створення; Ім’я не задано')
        self.id=id;self.name=name
    @abstractmethod
    def get_role(self):...

class Borrower(PawnshopParticipant):
    def get_role(self):return 'Позичальник'
    def submit_item(self,item):
        if item is None:raise ValueError(f'Позичальник {self.id}: подання; Річ не задано')
        print(f'Позичальник {self.id}: подано річ {item.id}')
    def request_redemption(self,cashier,agreement,payment):
        if cashier is None:raise ValueError(f'Позичальник {self.id}: запит викупу; договір {"не задано" if agreement is None else agreement.id}; Касира не задано')
        cashier.redeem_item(agreement,payment)
    def request_extension(self,cashier,agreement,new_due_date):
        if cashier is None:raise ValueError(f'Позичальник {self.id}: запит продовження; договір {"не задано" if agreement is None else agreement.id}; Касира не задано')
        cashier.extend_agreement(agreement,new_due_date)

class Appraiser(PawnshopParticipant,ICollateralAppraisal):
    def get_role(self):return 'Оцінювач'
    def appraise(self,item,proposed_value=Decimal('1000')):
        if item is None:raise ValueError('Оцінювання: Річ не задано')
        item.set_appraised_value(proposed_value)
        print(f'Оцінювання речі {item.id}: {item.appraised_value} грн')
        return item.appraised_value

class Cashier(PawnshopParticipant):
    def __init__(self,id,name,appraisal):
        super().__init__(id,name)
        if appraisal is None:raise ValueError(f'Касир {id}: створення; Оцінювання не задано')
        self.appraisal=appraisal
    def get_role(self):return 'Касир'
    def appraise_item(self,item):return self.appraisal.appraise(item)
    def prepare_agreement(self,agreement):
        if agreement is None:raise ValueError(f'Касир {self.id}: оформлення; Договір не задано')
        agreement.prepare();print(f'Договір {agreement.id}: оформлено, Ready')
    def issue_funds(self,agreement):
        if agreement is None:raise ValueError(f'Касир {self.id}: видача; Договір не задано')
        agreement.activate();print(f'Договір {agreement.id}: видано {agreement.principal} грн, Active')
    def redeem_item(self,agreement,payment):
        if agreement is None:raise ValueError(f'Касир {self.id}: викуп; Договір не задано')
        agreement.redeem(payment)
        print(f'Договір {agreement.id}: запропоновано {money(payment)} грн, належить {agreement.repayment_amount} грн; погашення виконано')
        print(f'Договір {agreement.id}: повернено річ, Redeemed')
    def extend_agreement(self,agreement,new_due_date):
        if agreement is None:raise ValueError(f'Касир {self.id}: продовження; Договір не задано')
        agreement.extend(new_due_date);print(f'Договір {agreement.id}: продовжено до {agreement.due_date}')

class StolenItemCheckService(IStolenItemCheck):
    def __init__(self,stolen_item_ids):
        if stolen_item_ids is None:raise ValueError('Локальна перевірка: Набір перевірки не задано')
        self.stolen_item_ids=set(stolen_item_ids)
    def is_stolen(self,item):
        if item is None:raise ValueError('Локальна перевірка: Річ не задано')
        result=item.id in self.stolen_item_ids
        print(f'Локальна перевірка речі {item.id}: викрадення '+('виявлено' if result else 'не виявлено'))
        return result
