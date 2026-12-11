package pawnshop.view;

/** Відповідь вигляду: адаптер застосовує код і серіалізує тіло. */
public record ApiResponse(int status,Object body) {}
