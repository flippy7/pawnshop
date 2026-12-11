package pawnshop.infrastructure;

import pawnshop.controller.PawnshopController;
import pawnshop.view.ApiResponse;
import io.javalin.Javalin;
import io.javalin.http.Context;
import io.javalin.http.staticfiles.Location;
import io.javalin.json.JavalinJackson;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.DeserializationFeature;
import java.util.concurrent.CountDownLatch;

/** Єдиний адаптер Javalin/JSON: маршрути та транспорт, без предметних правил. */
public final class JavalinWebServer implements WebServer {
    public static final class ItemRequest {
        public String id;
        public String description;
        public String appraisedValue;
    }
    private Javalin app;
    private final CountDownLatch stopped=new CountDownLatch(1);
    @Override public synchronized void start(PawnshopController controller,int port) {
        if(app!=null) throw new IllegalStateException("Вебсервер уже запущено");
        try {
            var mapper=new ObjectMapper().configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES,false);
            app=Javalin.create(config->{
                config.showJavalinBanner=false;
                config.staticFiles.add("/public",Location.CLASSPATH);
                config.jsonMapper(new JavalinJackson(mapper,false));
            });
            app.get("/api/pawnshop",ctx->respond(ctx,controller.list()));
            app.post("/api/pawnshop",ctx->{
                var request=read(ctx);respond(ctx,controller.add(request.id,request.description,request.appraisedValue));
            });
            app.put("/api/pawnshop/{id}",ctx->{
                var request=read(ctx);respond(ctx,controller.update(ctx.pathParam("id"),request.id,request.description,request.appraisedValue));
            });
            app.delete("/api/pawnshop/{id}",ctx->respond(ctx,controller.delete(ctx.pathParam("id"))));
            app.start("127.0.0.1",port);
        } catch(RuntimeException e) {
            close();throw e;
        }
    }
    private ItemRequest read(Context ctx) {
        try {var request=ctx.bodyAsClass(ItemRequest.class);return request==null?new ItemRequest():request;}
        catch(Exception e) {return new ItemRequest();}
    }
    private void respond(Context ctx,ApiResponse response) {ctx.status(response.status()).json(response.body());}
    @Override public void awaitTermination() throws InterruptedException {stopped.await();}
    @Override public synchronized int port() {return app==null?-1:app.port();}
    @Override public synchronized void close() {
        try {if(app!=null){var current=app;app=null;current.stop();}}
        finally {stopped.countDown();}
    }
}
