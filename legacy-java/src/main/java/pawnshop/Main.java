package pawnshop;

import com.google.inject.Guice;
import pawnshop.model.*;
import pawnshop.infrastructure.*;
import pawnshop.controller.PawnshopController;
import pawnshop.view.PawnshopWebView;

/** Складання MVC та запуск локального сервера без консольних бізнес-сценаріїв. */
public final class Main {
    public static void main(String[] args) {
        try (PawnshopModule module=new PawnshopModule()) {
            if (args.length != 0) throw new IllegalArgumentException("Вебзастосунок запускається без консольних режимів");
            var injector=Guice.createInjector(module);
            injector.getInstance(ICollateralItemStorage.class).initialize();
            LoanAgreement model=injector.getInstance(LoanAgreement.class);
            model.initializeForWeb("WEB-1",new Borrower("WEB-B","Навчальний позичальник"));
            var controller=new PawnshopController(model,new PawnshopWebView());
            try (WebServer server=injector.getInstance(WebServer.class)) {
                Thread shutdown=new Thread(() -> {
                    server.close();
                    try {module.close();} catch (Exception e) {System.err.println("Закриття SQLite: "+e.getMessage());}
                },"pawnshop-shutdown");
                Runtime.getRuntime().addShutdownHook(shutdown);
                try {
                    server.start(controller,8080);
                    System.out.println("Вебсервер «Ломбард» запущено: http://localhost:8080/");
                    server.awaitTermination();
                } finally {
                    try {Runtime.getRuntime().removeShutdownHook(shutdown);} catch (IllegalStateException ignored) { /* JVM завершується. */ }
                }
            }
        } catch (Exception e) {
            System.err.println("Не вдалося запустити вебсервер: перевірте базу даних і доступність порту 8080. "+e.getMessage());
            System.exit(1);
        }
    }
}
