package pawnshop;

import pawnshop.model.*;
import pawnshop.infrastructure.*;
import pawnshop.controller.PawnshopController;
import pawnshop.view.PawnshopWebView;
import java.math.BigDecimal;
import java.nio.file.*;
import java.sql.*;
import java.net.URI;
import java.net.http.*;
import java.util.*;
import java.util.concurrent.*;

/** Приймання 004: справжні SQLite й HTTP; дані лише в тимчасовій теці. */
public final class MvcVerification {
    private static int checks;
    private static void check(boolean ok,String label) {
        if(!ok) throw new AssertionError(label);
        System.out.println("PASS "+(++checks)+": "+label);
    }
    private static CollateralItem input(String id,String description,String amount) {
        return CollateralItem.submitted(id,description,amount);
    }
    public static void main(String[] args) throws Exception {
        Path temp=Files.createTempDirectory("pawnshop-mvc-check-");
        try(Connection c=DriverManager.getConnection("jdbc:sqlite:"+temp.resolve("checks.db"))) {
            var storage=new SqliteCollateralItemStorage(c);storage.initialize();
            var model=new LoanAgreement(storage);
            check(!model.addCollateralItem(input("A1","Річ","10")).success(),"До налаштування зміни заборонені");
            model.initializeForWeb("WEB-1",new Borrower("WEB-B","Навчальний позичальник"));
            check(model.listCollateralItems().items().isEmpty(),"Перша база порожня, автозаписів немає");
            check(model.addCollateralItem(input("A1","Годинник","1000.00")).success(),"Додавання через модель");
            check(!model.addCollateralItem(input("A1","Дубль","1")).success(),"Дубль відхилено");
            check(model.listCollateralItems().items().size()==1,"Дубль не змінив кількість");
            for(String value:List.of("","0","-1","abc","1.001","1e3","NaN"))
                check(!model.addCollateralItem(input("BAD","Річ",value)).success(),"Некоректна оцінка: "+value);
            check(!model.addCollateralItem(input("SPACE ID","Річ","1")).success(),"Пробіли в ID заборонені");
            check(!model.addCollateralItem(input("A/B","Річ","1")).success(),"Роздільник шляху в ID заборонений");
            check(!model.addCollateralItem(input("B"," ","1")).success(),"Порожній опис відхилено моделлю");
            check(model.updateCollateralItem("A1",input("A1","Оновлений годинник","1250.50")).success(),"Виправлення");
            check(!model.updateCollateralItem("A1",input("OTHER","Річ","1")).success(),"ID незмінний");
            check(model.updateCollateralItem("MISSING",input("MISSING","Річ","1")).reason()==FailureReason.NOT_FOUND,"Невідомий ID виправлення");
            check(model.deleteCollateralItem("MISSING").reason()==FailureReason.NOT_FOUND,"Невідомий ID видалення");
            check(model.listCollateralItems().items().get(0).getAppraisedValue().equals(new BigDecimal("1250.50")),"Точна оцінка в БД");
            check(model.getCollateralItems().size()==storage.findAllCollateralItems().size(),"Колекція синхронізована");
            for(String status:List.of("Rejected","Redeemed")) {
                var field=LoanAgreement.class.getDeclaredField("status");field.setAccessible(true);field.set(model,status);
                check(model.addCollateralItem(input("X","Річ","1")).reason()==FailureReason.FORBIDDEN,"Заборона додавання "+status);
                check(model.updateCollateralItem("A1",input("A1","Річ","1")).reason()==FailureReason.FORBIDDEN,"Заборона виправлення "+status);
                check(model.deleteCollateralItem("A1").reason()==FailureReason.FORBIDDEN,"Заборона видалення "+status);
                check(model.listCollateralItems().success(),"Читання доступне "+status);
                check(new PawnshopController(model,new PawnshopWebView()).add("X","Річ","1").status()==409,"Вигляд повертає409 для "+status);
            }
            model.initializeForWeb("WEB-1",new Borrower("WEB-B","Навчальний позичальник"));
            var controller=new PawnshopController(model,new PawnshopWebView());
            var modelField=PawnshopController.class.getDeclaredField("model");modelField.setAccessible(true);
            check(modelField.get(controller)==model,"Контролер отримав саме налаштовану модель");
            check(controller.add(null,null,null).status()==400,"Порожній вхід передано моделі");
            check(controller.update("A1","OTHER","Річ","1").status()==400,"400 при зміні ID");
            check(controller.delete("MISSING").status()==404,"404 від вигляду");
            check(controller.list().status()==200,"200 читання");
            var ctor=LoanAgreement.class.getConstructor(ICollateralItemStorage.class);
            check(ctor.isAnnotationPresent(com.google.inject.Inject.class),"Inject на класі-цілому");
            var injector=com.google.inject.Guice.createInjector(new com.google.inject.AbstractModule(){
                protected void configure(){bind(ICollateralItemStorage.class).toInstance(storage);}
            });
            check(injector.getInstance(LoanAgreement.class)!=injector.getInstance(LoanAgreement.class),"Модель не Singleton");
            var binding=injector.getBinding(LoanAgreement.class);
            check(binding instanceof com.google.inject.spi.ConstructorBinding<?> cb && cb.getConstructor().getMember().equals(ctor),"Guice реально викликає Inject");
            try(var executor=Executors.newVirtualThreadPerTaskExecutor()) {
                var one=executor.submit(()->model.addCollateralItem(input("RACE","Перша","10")));
                var two=executor.submit(()->model.addCollateralItem(input("RACE","Друга","20")));
                check(one.get().success()!=two.get().success(),"Конкурентний дубль: один успіх");
            }
            int before=storage.findAllCollateralItems().size();
            try {storage.saveCollateralItems(()->storage.insertCollateralItem(new CollateralItem("ROLLBACK","Річ")));}
            catch(RuntimeException expected) { /* Неоцінена річ не зберігається. */ }
            check(storage.findAllCollateralItems().size()==before,"Помилка транзакції не додає рядків");
            String special="<script>alert(1)</script> & \"Ломбард\"";
            check(controller.add("SPECIAL",special,"9223372036854775808.01").status()==201,"Велика точна сума та спецсимволи");
            http(controller);
            check(controller.delete("SPECIAL").status()==200,"Видалення через модель/вигляд");
            check(model.deleteCollateralItem("A1").success(),"Видалення наявного запису");
            check(model.getCollateralItems().size()==storage.findAllCollateralItems().size(),"Колекція після видалення");
            financial(storage);
            failures(storage,temp);
        }
        try(Connection c=DriverManager.getConnection("jdbc:sqlite:"+temp.resolve("checks.db"))) {
            var storage=new SqliteCollateralItemStorage(c);storage.initialize();
            check(!storage.findAllCollateralItems().isEmpty(),"Дані збережено після нового з’єднання");
        }
        System.out.println("Усі перевірки MVC успішні: "+checks);
    }
    private static void http(PawnshopController controller) throws Exception {
        HttpClient client=HttpClient.newHttpClient();
        try(WebServer server=new JavalinWebServer()) {
            server.start(controller,0);String base="http://127.0.0.1:"+server.port();
            var get=request(client,base,"GET","/api/pawnshop",null);
            check(get.statusCode()==200,"HTTP GET 200");
            check(get.headers().firstValue("content-type").orElse("").contains("application/json"),"JSON-відповідь");
            var home=request(client,base,"GET","/",null);
            check(home.statusCode()==200 && home.body().contains("Ломбард"),"Справжня HTML-сторінка");
            check(request(client,base,"GET","/style.css",null).statusCode()==200,"CSS доступний");
            check(request(client,base,"GET","/script.js",null).statusCode()==200,"JavaScript доступний");
            String data="{\"id\":\"HTTP-1\",\"description\":\"Ноутбук\",\"appraisedValue\":\"3500.00\"}";
            var add=request(client,base,"POST","/api/pawnshop",data);
            check(add.statusCode()==201 && add.body().contains("успішно"),"HTTP POST 201 і українське повідомлення");
            check(request(client,base,"POST","/api/pawnshop",data).statusCode()==400,"HTTP дубль 400");
            for(String invalid:List.of("{","[]","null",""))
                check(request(client,base,"POST","/api/pawnshop",invalid).statusCode()==400,"Некоректне JSON-тіло 400: "+invalid);
            String edit=data.replace("Ноутбук","Ігровий ноутбук").replace("3500.00","4000.50");
            check(request(client,base,"PUT","/api/pawnshop/HTTP-1",edit).statusCode()==200,"HTTP PUT 200");
            var list=request(client,base,"GET","/api/pawnshop",null);
            check(list.body().contains("4000.50") && list.body().contains("Ігровий ноутбук"),"GET показує оновлену БД");
            check(request(client,base,"PUT","/api/pawnshop/HTTP-1",edit.replace("HTTP-1","OTHER")).statusCode()==400,"HTTP незмінний ID");
            check(request(client,base,"PUT","/api/pawnshop/MISSING",edit.replace("HTTP-1","MISSING")).statusCode()==404,"HTTP PUT невідомого 404");
            check(request(client,base,"DELETE","/api/pawnshop/HTTP-1",null).statusCode()==200,"HTTP DELETE 200");
            check(request(client,base,"DELETE","/api/pawnshop/HTTP-1",null).statusCode()==404,"Повторний HTTP DELETE 404");
            check(!request(client,base,"GET","/api/pawnshop",null).body().contains("HTTP-1"),"GET після DELETE не має видаленого");
            try(WebServer duplicate=new JavalinWebServer()) {
                boolean failed=false;try{duplicate.start(controller,server.port());}catch(RuntimeException e){failed=true;}
                check(failed,"Зайнятий порт не запускає другий сервер");
            }
        }
        try(WebServer restarted=new JavalinWebServer()) {
            restarted.start(controller,0);
            check(request(client,"http://127.0.0.1:"+restarted.port(),"GET","/api/pawnshop",null).body().contains("SPECIAL"),"Перезапуск HTTP не стирає дані");
        }
    }
    private static HttpResponse<String> request(HttpClient client,String base,String method,String path,String body) throws Exception {
        var builder=HttpRequest.newBuilder(URI.create(base+path)).header("Content-Type","application/json").timeout(java.time.Duration.ofSeconds(10));
        builder.method(method,body==null?HttpRequest.BodyPublishers.noBody():HttpRequest.BodyPublishers.ofString(body));
        return client.send(builder.build(),HttpResponse.BodyHandlers.ofString());
    }
    private static void financial(ICollateralItemStorage storage) {
        var borrower=new Borrower("B","Олена");var item=new CollateralItem("FIN","Годинник");item.setAppraisedValue(new BigDecimal("1000"));
        var a=new LoanAgreement("L-FIN",borrower,item,new BigDecimal("800"),new BigDecimal("840"),java.time.LocalDate.of(2026,12,15),x->false,storage);
        a.prepare();a.activate();boolean refused=false;
        try{a.redeem(new BigDecimal("839"));}catch(IllegalArgumentException e){refused=true;}
        check(refused,"Неповний викуп відхилено");
        a.extend(java.time.LocalDate.of(2027,1,15));a.redeem(new BigDecimal("840"));boolean closed=false;
        try{a.extend(java.time.LocalDate.of(2027,2,15));}catch(IllegalStateException e){closed=true;}
        check(closed,"Фінансові стани й правила збережено");
    }
    private static void failures(ICollateralItemStorage real,Path temp) throws Exception {
        var failRead=new java.util.concurrent.atomic.AtomicBoolean(false);
        ICollateralItemStorage faulty=(ICollateralItemStorage)java.lang.reflect.Proxy.newProxyInstance(
                ICollateralItemStorage.class.getClassLoader(),new Class<?>[]{ICollateralItemStorage.class},(proxy,method,args)->{
                    if(failRead.get() && method.getName().equals("findAllCollateralItems")) throw new IllegalStateException("Контроль читання");
                    try{return method.invoke(real,args);}catch(java.lang.reflect.InvocationTargetException e){throw e.getCause();}
                });
        var model=new LoanAgreement(faulty);model.initializeForWeb("FAULT",new Borrower("B","Олена"));
        int count=model.getCollateralItems().size();failRead.set(true);
        var controller=new PawnshopController(model,new PawnshopWebView());
        check(controller.add("FAIL-READ","Річ","100").status()==500,"Збій читання після INSERT дає500");
        check(!real.existsById("FAIL-READ"),"INSERT відкочено через помилку знімка");
        check(model.getCollateralItems().size()==count,"Непідтверджений знімок не опубліковано");
        check(controller.list().status()==500,"Збій GET не підмінено успішним порожнім списком");
        failRead.set(false);
        check(model.listCollateralItems().success(),"Ручний повтор після усунення збою читання");
        Path path=temp.resolve("commit-failure.db");
        try(Connection connection=DriverManager.getConnection("jdbc:sqlite:"+path)) {
            Connection proxy=(Connection)java.lang.reflect.Proxy.newProxyInstance(Connection.class.getClassLoader(),new Class<?>[]{Connection.class},(object,method,args)->{
                if(method.getName().equals("commit")) throw new SQLException("Контроль невизначеного commit");
                try{return method.invoke(connection,args);}catch(java.lang.reflect.InvocationTargetException e){throw e.getCause();}
            });
            var storage=new SqliteCollateralItemStorage(proxy);storage.initialize();
            var uncertain=new LoanAgreement(storage);uncertain.initializeForWeb("COMMIT",new Borrower("B","Олена"));
            check(uncertain.addCollateralItem(input("UNCERTAIN","Річ","100")).reason()==FailureReason.STORAGE_ERROR,"Невизначений commit не видається за успіх");
            check(connection.isClosed(),"Після невизначеного commit з’єднання закрито");
            check(uncertain.getCollateralItems().isEmpty(),"Невизначений commit не змінює колекцію");
        }
    }
}
