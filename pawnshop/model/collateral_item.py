"""Дані речі та точні Java-сумісні правила чисел і пробільних символів."""
from dataclasses import dataclass
from decimal import Decimal, localcontext, Inexact, InvalidOperation
import unicodedata

def java_whitespace(char):
    """Character.isWhitespace: Unicode-роздільники, крім нерозривних пробілів."""
    return char in '\t\n\x0b\x0c\r\x1c\x1d\x1e\x1f' or (
        unicodedata.category(char) in ('Zs','Zl','Zp') and char not in '\u00a0\u2007\u202f')

def java_blank(value):
    return isinstance(value,str) and all(java_whitespace(char) for char in value)

def invalid_identifier(value):
    return not isinstance(value,str) or not value or any(java_whitespace(c) or unicodedata.category(c) in ('Zs','Zl','Zp') for c in value)

def money(value):
    """setScale(2, UNNECESSARY) без межі точності стандартного Decimal-context."""
    if not isinstance(value,Decimal) or not value.is_finite():raise ValueError('Некоректне число')
    try:
        with localcontext() as context:
            context.prec=max(len(value.as_tuple().digits),value.adjusted()+3,2)+4
            context.traps[Inexact]=True
            return value.quantize(Decimal('0.01'))
    except (Inexact,InvalidOperation) as error:raise ValueError('Частки копійки') from error

def shown_amount(value):
    if value is None:return 'не задано'
    try:return format(money(value),'f')+' грн'
    except ValueError:return format(value,'f')+' грн (недопустима точність)'

def java_text(value):return 'null' if value is None else str(value)

@dataclass(init=False)
class CollateralItem:
    id:str
    description:str
    appraised_value:Decimal|None=None
    submitted_value:str|None=None

    def __init__(self,id,description):
        if invalid_identifier(id):raise ValueError(f'Створення речі; id {java_text(id)}; Некоректний ідентифікатор')
        if description is None or java_blank(description):raise ValueError(f'Річ {id}: подання; Опис не задано')
        self.id=id;self.description=description;self.appraised_value=None;self.submitted_value=None

    @classmethod
    def submitted(cls,id,description,value):
        """Сирий вхід без перевірок; предметні правила застосує клас-ціле."""
        result=object.__new__(cls)
        result.id=id;result.description=description;result.appraised_value=None;result.submitted_value=value
        return result

    def get_submitted_value(self):
        return self.submitted_value if self.submitted_value is not None else (None if self.appraised_value is None else format(self.appraised_value,'f'))

    def set_appraised_value(self,value):
        context=f'Річ {self.id}: оцінювання; запропоновано {shown_amount(value)}; '
        if value is None or value<=0:raise ValueError(context+'Оцінка має бути додатною')
        try:self.appraised_value=money(value)
        except ValueError as error:raise ValueError(context+'Частки копійки заборонені') from error
