"""Перетворення предметного результату на код і дані відповіді."""
from dataclasses import dataclass
from pawnshop.model.operation_result import FailureReason

@dataclass(frozen=True)
class ApiResponse:
    status:int
    body:dict

class PawnshopWebView:
    def list(self,result):
        if not result.success:return self._message(result,200)
        items=[{'id':i.id,'description':i.description,'appraisedValue':format(i.appraised_value,'f')} for i in result.items]
        return ApiResponse(200,{'success':True,'items':items,'message':result.message})
    def added(self,result):return self._message(result,201)
    def updated(self,result):return self._message(result,200)
    def deleted(self,result):return self._message(result,200)
    def _message(self,result,success_status):
        statuses={FailureReason.VALIDATION:400,FailureReason.NOT_FOUND:404,FailureReason.FORBIDDEN:409,FailureReason.STORAGE_ERROR:500}
        return ApiResponse(success_status if result.success else statuses[result.reason],{'success':result.success,'message':result.message})
