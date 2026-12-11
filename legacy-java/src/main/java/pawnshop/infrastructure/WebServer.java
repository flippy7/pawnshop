package pawnshop.infrastructure;

import pawnshop.controller.PawnshopController;

/** Межа локального сервера, без типів вебфреймворку. */
public interface WebServer extends AutoCloseable {
    void start(PawnshopController controller,int port);
    void awaitTermination() throws InterruptedException;
    int port();
    void close();
}
