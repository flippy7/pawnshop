"""Предметний результат, незалежний від вебпротоколу."""
from dataclasses import dataclass
from enum import Enum

class FailureReason(Enum):
    VALIDATION='VALIDATION'
    NOT_FOUND='NOT_FOUND'
    FORBIDDEN='FORBIDDEN'
    STORAGE_ERROR='STORAGE_ERROR'

@dataclass(frozen=True)
class OperationResult:
    success:bool
    reason:FailureReason|None
    message:str
    items:tuple=()

    @classmethod
    def ok(cls,message,items):return cls(True,None,message,tuple(items))
    @classmethod
    def failed(cls,reason,message):return cls(False,reason,message)
