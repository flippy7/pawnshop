import pawnshop.model.*;
import pawnshop.infrastructure.*;
import pawnshop.controller.PawnshopController;
import pawnshop.view.PawnshopWebView;
import com.fasterxml.jackson.databind.*;
import java.nio.file.*;
import java.sql.*;
import java.net.URI;
import java.net.http.*;
import java.util.*;

/** Одноразова фіксація відповідей незмінного Java-еталона; не є кодом Python-проєкту. */
public class ReferenceFixture {
 public static void main(String[] args) throws Exception {
  var json=new ObjectMapper();var cases=json.readTree(Files.readString(Path.of(args[0])));var results=json.createArrayNode();
  var path=Files.createTempDirectory("pawnshop-reference-").resolve("reference.db");
  try(var c=DriverManager.getConnection("jdbc:sqlite:"+path);WebServer server=new JavalinWebServer()) {
   var storage=new SqliteCollateralItemStorage(c);storage.initialize();var model=new LoanAgreement(storage);
   model.initializeForWeb("WEB-1",new Borrower("WEB-B","Навчальний позичальник"));
   server.start(new PawnshopController(model,new PawnshopWebView()),0);var client=HttpClient.newHttpClient();
   for(var test:cases) {
    var method=test.path("method").asText();var target=test.path("path").asText();
    var body=test.path("body").isMissingNode()?null:test.path("body").asText();
    var req=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+server.port()+target)).header("Content-Type","application/json")
     .method(method,body==null?HttpRequest.BodyPublishers.noBody():HttpRequest.BodyPublishers.ofString(body)).build();
    var response=client.send(req,HttpResponse.BodyHandlers.ofString());
    var result=json.createObjectNode();result.set("request",test);result.put("status",response.statusCode());result.set("body",json.readTree(response.body()));results.add(result);
   }
  }
  Files.writeString(Path.of(args[1]),json.writerWithDefaultPrettyPrinter().writeValueAsString(results));
  System.out.println("Java reference responses captured: "+results.size());
 }
}
